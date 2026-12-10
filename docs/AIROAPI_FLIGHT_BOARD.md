# Airport board endpoint — proposal

## Status in Airo 2

The app is **not using placeholder data**. `FlightApi.getBoard` calls the existing
public AiroAPI generic proxy with real AeroDataBox FIDS responses:

```
GET /flights/Airports/iata/{IATA}/{fromLocal}/{toLocal}?direction=Departure&withCancelled=true
```

That works, but it is four independent, uncached, unnormalised calls for one
board screen (departure airport × arrival airport × departures × arrivals).
The proposal below adds a dedicated, cached board contract.

## Why

Airo 2's details screen now has an **Airport board (preview)** for departures and
arrivals. It works today through the existing generic proxy:

```
GET /flights/Airports/iata/{IATA}/{fromLocal}/{toLocal}?direction=Departure&withCancelled=true
```

That route is useful, but for a board it has three problems:

1. **Every page load is a billable upstream call.** `/flights/Airports/*path`
   goes straight to `fetch_no_cache`.
2. **No validation.** The caller can ask for any window; AeroDataBox rejects
   periods longer than 12 hours, but the worker only forwards the error.
3. **The app consumes AeroDataBox's full FIDS shape.** A board only needs time,
   flight, counterpart airport, status, gate/terminal and aircraft. A smaller,
   stable contract makes caching and future providers easier.

## Contract

Preferred high-level endpoint for the current UI:

```
GET /board?airports=SIN,LHR&from=YYYY-MM-DDTHH:mm&to=YYYY-MM-DDTHH:mm
```

This returns both airports and both directions in one cached payload, which is
what the four-page board consumes. A single-airport endpoint is also useful:

```
GET /board/{iata}?direction=departures|arrivals&from=YYYY-MM-DDTHH:mm&to=YYYY-MM-DDTHH:mm
```

- `iata`: exactly three ASCII letters. Reject anything else with `400`.
- `direction`: `departures` (default) or `arrivals`.
- `from` / `to`: **airport-local** times, matching AeroDataBox. If omitted,
  default to the next 6 hours in UTC; the app always sends explicit local times.
- Window must be positive and `<= 12 h`, otherwise `400` with
  `{"error":"window must be between 1 minute and 12 hours"}`.
- Cache key is the full normalized URL. TTL `120 s` (a board is live data).
  Set `Cache-Control: public, s-maxage=120, stale-while-revalidate=60`.
- Keep `/flights/Airports/*path` unchanged for the current app/releases.

Response for `/board?airports=SIN,LHR`:

```json
{
  "airports": {
    "SIN": {
      "name": "Singapore Changi",
      "timeZone": "Asia/Singapore",
      "departures": [ /* flights */ ],
      "arrivals": [ /* flights */ ]
    },
    "LHR": {
      "name": "London Heathrow",
      "timeZone": "Europe/London",
      "departures": [ /* flights */ ],
      "arrivals": [ /* flights */ ]
    }
  },
  "window": { "from": "2026-12-09T19:44", "to": "2026-12-10T01:44" },
  "updatedAt": "2026-12-09T19:44:10Z"
}
```

A single flight object:

```json
{
    {
      "number": "SQ 318",
      "airline": { "name": "Singapore Airlines", "iata": "SQ" },
      "counterpart": { "iata": "LHR", "name": "London Heathrow", "city": "London" },
      "scheduled": { "utc": "2026-12-10T04:45:00Z", "local": "2026-12-10T12:45:00+08:00" },
      "estimated": { "utc": "2026-12-10T04:50:00Z", "local": "2026-12-10T12:50:00+08:00" },
      "status": "Expected",
      "terminal": "3",
      "gate": "A12",
      "checkInDesk": "5",
      "aircraft": { "model": "Boeing 777-300ER", "reg": "9V-SWQ" },
      "isCargo": false,
      "codeshareStatus": "IsOperator"
    }
  ]
}
```

The current app consumes the AeroDataBox shape directly; the compact shape
above is the recommended contract for the dedicated endpoint because it keeps
the four-page board to one request and hides provider-specific fields.

## Minimal Rust change

Add a cached, validated board route next to the existing routes. The current
`fetch_and_cache` already does the cache work; the new part is validation and a
stable path.

```rust
use chrono::{Duration, NaiveDateTime};

const BOARD_WINDOW_MAX_MINUTES: i64 = 12 * 60;
const BOARD_TTL_SECONDS: u32 = 120;

router
    .get_async("/board", |req, ctx| async move {
        let url = req.url()?;
        let params: std::collections::HashMap<_, _> = url.query_pairs().into_owned().collect();
        let airports = params.get("airports").cloned().unwrap_or_default();
        let codes: Vec<&str> = airports.split(',').filter(|s| s.len() == 3).collect();
        if codes.is_empty() || codes.len() > 4 {
            return Response::error("airports must be 1-4 IATA codes", 400);
        }
        // Prefer this batch route for the four-page board: one upstream call
        // per airport, one normalised cached response.
        let mut flights = Vec::new();
        for code in codes {
            let api_path = format!("/flights/airports/iata/{code}/{from}/{to}");
            flights.push(fetch_and_cache(req.clone(), &ctx.env, api_path, BOARD_TTL_SECONDS).await?);
        }
        // Normalise/merge here; cache the merged body for 120 s.
        Response::from_json(&serde_json::json!({ "airports": flights }))
    })
    .get_async("/board/:iata", |req, ctx| async move {
        let iata = ctx.param("iata").map(|s| s.to_uppercase()).unwrap_or_default();
        if iata.len() != 3 || !iata.chars().all(|c| c.is_ascii_alphabetic()) {
            return Response::error("invalid IATA code", 400);
        }

        let url = req.url()?;
        let params: std::collections::HashMap<_, _> = url.query_pairs().into_owned().collect();
        let direction = match params.get("direction").map(String::as_str) {
            Some("arrivals") | Some("Arrival") => "Arrival",
            _ => "Departure",
        };

        let (from, to) = match (params.get("from"), params.get("to")) {
            (Some(from), Some(to)) => (from.clone(), to.clone()),
            _ => {
                let now = chrono::Utc::now().naive_utc();
                (
                    now.format("%Y-%m-%dT%H:%M").to_string(),
                    (now + Duration::hours(6)).format("%Y-%m-%dT%H:%M").to_string(),
                )
            }
        };

        let parse = |s: &str| NaiveDateTime::parse_from_str(s, "%Y-%m-%dT%H:%M").ok();
        let (Some(from_dt), Some(to_dt)) = (parse(&from), parse(&to)) else {
            return Response::error("from/to must be YYYY-MM-DDTHH:mm", 400);
        };
        let minutes = (to_dt - from_dt).num_minutes();
        if minutes <= 0 || minutes > BOARD_WINDOW_MAX_MINUTES {
            return Response::error("window must be between 1 minute and 12 hours", 400);
        }

        let api_path = format!("/flights/airports/iata/{iata}/{from}/{to}");
        let mut response = fetch_and_cache(
            req,
            &ctx.env,
            api_path,
            BOARD_TTL_SECONDS,
        ).await?;

        // Optional: normalise to the compact contract above instead of
        // passing AeroDataBox through. Keeping the upstream body initially is
        // fine; the app's DTOs already read it.
        let headers = response.headers().clone();
        headers.set("Cache-Control", "public, s-maxage=120, stale-while-revalidate=60")?;
        headers.set("Access-Control-Allow-Origin", "*")?;
        Ok(Response::from_body(response.body().clone())?.with_headers(headers))
    })
```

Notes:

- `req` is moved into `fetch_and_cache`; clone the URL/query before that if
  normalisation needs it.
- `fetch_and_cache` currently copies `resp.headers()` and sets `s-maxage`; it
  does not add `public`/`stale-while-revalidate` or CORS. Add those in the
  helper or override after.
- If you normalise, parse `departures`/`arrivals`, map only the fields above,
  and cache the normalised JSON rather than the upstream body. That keeps the
  app independent of AeroDataBox field changes and cuts payload size.
- Filter `isCargo` / `codeshareStatus` only if the UI has a toggle; today the
  prototype shows all rows and labels cargo/codeshare.

## App migration

1. Deploy `/board/{iata}`.
2. In `FlightApi.buildBoardUrl`, use `board/{iata}` with `from`/`to` and
   `direction=departures|arrivals`.
3. Add a `BoardResponseDto` matching the compact contract (the current DTO
   already accepts the AeroDataBox shape, so both can coexist behind a
   `boardContractVersion` flag).
4. Remove the "Preview" label once the endpoint is deployed and cached.

## Verification

```bash
curl -sS "https://airoapi.tuxy.stream/board/SIN?direction=departures&from=2026-12-09T19:00&to=2026-12-10T01:00" | jq '.flights[0]'
curl -sS -o /dev/null -w '%{http_code}\n' "https://airoapi.tuxy.stream/board/SIN?direction=departures&from=2026-12-09T00:00&to=2026-12-10T00:01"  # 400
curl -sSI "https://airoapi.tuxy.stream/board/SIN?direction=departures&from=2026-12-09T19:00&to=2026-12-10T01:00" | grep -i cache-control
```

Expected: `200` on the valid window, `400` on the 24-hour window, and
`Cache-Control: ... s-maxage=120 ...`.
