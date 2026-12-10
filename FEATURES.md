# Airo feature reference

## Feature parity checklist

| Airo 1 feature | Airo 2 implementation | Status |
|---|---|---|
| Add/remove flights by number and date | `AddFlightDialog` → repository → AeroDataBox | ✅ |
| Schedules up to eight months ahead | Date picker limited to ±8 months | ✅ |
| Past flights / archive | Past tab, import, local database retained | ✅ |
| Public AiroAPI cache | Default provider `https://airoapi.tuxy.stream/` | ✅ |
| Self-hosted AiroAPI | Provider + endpoint field | ✅ |
| AeroDataBox direct / RapidAPI | Provider + endpoint + key; RapidAPI headers detected | ✅ |
| Automatic refresh | Adaptive WorkManager chain | ✅ |
| Notification on refresh changes | Per-flight grouped change notifications | ✅ |
| Upcoming / past tabs | Segmented tabs with a sliding indicator | ✅ |
| Grouping by date | Origin-local date headers (Today/Tomorrow/date) | ✅ |
| Flight grouping / layovers | `JourneyGrouper` groups connecting legs across dates; layover chips flag short/impossible connections | ✅ |
| Route map and progress | MapLibre, great-circle, antimeridian-safe, live marker; palette-matched custom light/dark styles | ✅ |
| Aircraft information and photo | Always-visible aircraft card with model/registration, photo when available, and a palette placeholder otherwise | ✅ |
| Flights organised by date | Date headers and local times | ✅ |
| Boarding-pass scanning | ZXing embedded, IATA BCBP parser, secure render | ✅ |
| Boarding / ticket screen | Paper ticket, barcode, PNR, seat, class | ✅ |
| Notifications six hours before | Configurable 1–48 h lead, default 6 h | ✅ |
| Backup/restore flights | Versioned JSON backup, merge/replace | ✅ |
| Old Room database | Legacy importer (app DB + file picker) | ✅ |
| API settings | Public / self-hosted / direct + test | ✅ |
| Update interval | Adaptive or fixed 1–48 h | ✅ |
| 24-hour time | Setting | ✅ |
| Celsius / Fahrenheit | Setting | ✅ |
| Dynamic colour / dark theme | Settings + AMOLED | ✅ |
| Foldable/adaptive layout | Window size classes + list-detail scaffold | ✅ |
| Battery optimisation prompt | Settings → Battery | ✅ |
| Locale strings | English complete; resource structure ready | ⚠️ partial (old Vietnamese not ported) |

## New, FOSS-only features

### 1. Offline airport directory

7,918 IATA airports from OurAirports (public domain) with time-zone metadata
from mwgg/Airports. Used to fill missing coordinates/name/time zone from the API,
and to search locally. Asset size ≈1.2 MB, parsed once off the main thread.

### 2. METAR weather

aviationweather.gov's public API supplies current conditions (temperature, dew
point, wind, visibility, pressure, cloud cover, flight category). Cached in Room
for 25 minutes and for two days of history. A stale cache is preferred to an
empty card when offline. The UI only shows weather within roughly ±30 hours of
the flight, because a METAR is not a forecast.

### 3. Journey journal

Derived entirely on-device from flown flights:

- flights flown, total distance, time in air;
- countries, airports and airlines;
- top airlines/airports and favourite routes;
- yearly summaries;
- an indicative CO₂e estimate;
- an interactive all-flights map with pan/zoom and every flown route.

No account, no cloud sync, no analytics.

### 4. CO₂e estimate

Transparent factors in `CarbonEstimator`:

| Cabin | kg CO₂e / passenger-km |
|---|---|
| Economy | 0.115 |
| Premium economy | 0.170 |
| Business | 0.230 |
| First | 0.290 |

Short flights receive a load-factor uplift (1.30 below 800 km, 1.18 below
1,500 km); long-haul receives a 0.92 efficiency credit above 8,000 km. The figure
is based on great-circle distance or the provider's distance, not actual track
or aircraft type. A simple Low (<150 kg), Medium (<600 kg) or High index sits
next to the figure; the details card deliberately omits the long caveat so the
body-clock guidance stays readable.

### 5. Body-clock plan

Normalises the time-zone difference to the shortest shift in (−12, +12] hours,
identifies eastbound/westbound, and suggests a nightly shift of 15–90 minutes
over 2–5 nights. General travel guidance, explicitly not medical advice.

### 6. Calendar export and itinerary sharing

- `.ics` export for one flight or all flights, with UTC start/end, UID, location
  and status; any FOSS calendar app can import it.
- Share/copy a plain-text itinerary with local times, terminal, gate and status.
- FileProvider-backed sharing; no cloud service.

### 7. Wallet carousel

Loyalty cards, memberships and other barcode-backed cards live in a local Room
table (`wallet_cards`, schema v2). Cards can be scanned with ZXing or entered
manually, then pulled up/down in a vertical short-stack carousel, opened
full-screen, copied or deleted. The form is deliberately short: card type, one
program/membership name, and the barcode content (typed or scanned). The format
is inferred automatically. Formats: QR, Code 128, Aztec, PDF417 and Data
Matrix. Nothing leaves the device and no account is required.

### 8. Airport board preview

A departure/arrival board for an airport, opened from an Airport board section in flight details. It is a dedicated full-screen view.
It supports departures/arrivals, 6- or 12-hour windows, airport-code entry,
scheduled vs revised times, status, gate/terminal and aircraft. It uses **real AeroDataBox FIDS data** through the
existing AiroAPI generic proxy today (no placeholder data). The four-page board
currently makes four calls; a cached, normalised `/board` contract for
`airoapi` is specified in `docs/AIROAPI_FLIGHT_BOARD.md`.

### 9. Multi-select and deletion

Long-pressing a flight or wallet card starts a selection. Selected cards use a
distinct tint/border and check mark. The top bar shows the count plus delete;
a single selected wallet card can also be moved up/down. System back and the
board back button close the airport board.

### 10. Android 16 live flight update

On Android 16+ (API 36), an airborne flight gets a promoted ongoing progress
notification with the route, status and arrival countdown. It is built with
`Notification.ProgressStyle` and `FLAG_PROMOTED_ONGOING`; on Android 15 and
older the code path is skipped entirely and no channel/notification is created.
It is refreshed by the background worker and on app launch, and removed when the
flight lands or is deleted.

### 11. Legacy import

On release builds with the same `applicationId`, the app can read the old
`flight_database` SQLite file, map the v4 columns, preserve ticket barcodes and
insert through the normal DAO. Missing columns (older schema versions) are
tolerated. User-picked `.db` files are also accepted.

## Battery and refresh

Airo schedules exactly one refresh chain. `RefreshPolicy` is pure and tested:

```
No upcoming flights  → no work, chain stops
> 7 days             → 24 h
3–7 days             → 8 h
1–3 days             → 4 h
6–24 h               → 2 h
1–6 h                → 30 min
< 1 h                → 15 min
Airborne             → 30 min
Fixed mode           → 1–48 h user choice
```

- Constraints: network connected, battery not low, storage not low.
- The chain is a unique one-time WorkManager request, appended from inside the
  worker (`APPEND_OR_REPLACE`); replacing it would cancel the running worker.
- It survives reboots; `BootReceiver` rebuilds exact alarms and maintenance.
- Requests are sequential with 450 ms spacing for entry API plans.
- OkHttp cache: 8 MB; 304 responses avoid billable calls.
- App launch does **not** reset the chain.
- No foreground service, no wake lock.
- Exact alarms are only used for the reminder; if unavailable, an idle-safe
  inexact alarm (then WorkManager) is used.

## Notifications

- `airo_flight_alerts` (high importance) — departure reminders.
- `airo_flight_changes` (default) — status/gate/terminal/time changes.
- Change notifications are grouped per flight, with a summary for multiple.
- Quiet hours (22:00–07:00 by default) suppress non-urgent change alerts, not
  reminders.
- Change detection ignores the first refresh and identical update timestamps.
- Deleting a flight cancels its reminder and change notification.

## Data & privacy

- No analytics, ads, crash reporting, accounts or trackers.
- No Google Play Services, Firebase, or Maps SDK.
- Cleartext traffic disabled in `network_security_config.xml`.
- `allowBackup=false`; cloud/device-transfer extraction excludes the database.
- Boarding pass screen uses `FLAG_SECURE`.
- Backups are explicit, user-created files; tickets are excluded by default.
- Only the flight number and date are sent to the configured flight service.
- Weather requests contain only the airport ICAO code.

## Diagnostics

Settings shows last successful refresh, next scheduled check, scheduler reason,
weather cache size and connection test. This makes background behaviour
observable without logs or a hidden debug menu.
