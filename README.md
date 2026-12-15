# Airo 2 — a quieter flight manager

**Airo is a local-first Android flight manager: schedules, gates, live status,
weather, boarding passes and a flight journal in one calm, native Material 3
Expressive interface.**

This repository is a from-scratch rewrite of [Airo](https://github.com/tuxy/airo).
It lives at [tuxy/airo-next](https://github.com/tuxy/airo-next) (see
[Releases](https://github.com/tuxy/airo-next/releases)), keeps every
feature of the original app, replaces the plumbing with a testable Kotlin/Compose
architecture, and adds a small set of genuinely useful, FOSS-only capabilities.

<p align="center">
  <img src="docs/screenshots/phone-home.png" width="260" alt="Phone home" />
  <img src="docs/screenshots/phone-details.png" width="260" alt="Phone details" />
  <img src="docs/screenshots/wallet.png" width="260" alt="Wallet carousel" />
  <img src="docs/screenshots/journey.png" width="260" alt="Journey journal" />
  <img src="docs/screenshots/tablet-expanded.png" width="430" alt="Tablet two-pane layout" />
</p>

<p align="center">
  <img src="docs/screenshots/light-theme.png" width="260" alt="Light theme" />
  <img src="docs/screenshots/foldable-inner.png" width="240" alt="Foldable inner screen" />
  <img src="docs/screenshots/foldable-half.png" width="420" alt="Half-screen foldable layout" />
</p>

<p align="center">
  <img src="docs/screenshots/phone-past.png" width="260" alt="Past flights page" />
  <img src="docs/screenshots/wallet-card.png" width="260" alt="Wallet card detail" />
  <img src="docs/screenshots/airport-board.png" width="260" alt="Airport board preview" />
</p>

## What is new

| | |
|---|---|
| **Material 3 Expressive** | Adaptive layout, expressive motion, large shapes, Manrope display type, dynamic colour and true-black mode. |
| **Battery-aware scheduling** | One self-rescheduling WorkManager chain instead of a global poll. It slows down when the next flight is far away and stops entirely when nothing is upcoming. |
| **Offline airport intelligence** | 7,918 IATA airports bundled from open data, with coordinates, city and Olson time zone. No network needed for airport context. |
| **METAR weather** | Current conditions for both airports from aviationweather.gov (public domain), cached in Room. Tap a card for the observation time, dew point, pressure and raw METAR. |
| **Journey journal** | Flights flown, distance, time in air, countries, airports, airlines, favourite routes, an interactive all-flights map and a transparent CO₂e estimate. A compact teaser on the flights list opens it. |
| **Multi-select** | Long-press flights or wallet cards to select several; selected cards get a distinct border/tint, with delete in the top bar (and move up/down for one wallet card). |
| **Wallet stack** | Adjacent cards in a snapping vertical stack. The focused card is full size/opacity; neighbours are smaller and dimmer, fading into the top and bottom bars. |
| **Wallet carousel** | Scan or enter a program name and code; pull the vertical stack up/down, enlarge, copy or delete. The barcode format is inferred automatically. Local Room storage only. |
| **Swipeable sections** | Swipe between Flights, Journey, Wallet and Settings; Upcoming/Past stay as a segmented control. |
| **Airport board** | Tap the Flight details card to open a full-screen board for both airports. Primary tabs switch departure/arrival airport, secondary tabs switch departures/arrivals; swipe between all four. Live AeroDataBox FIDS data via AiroAPI, not mock data. No airport search. |
| **Android 16 live update** | While a flight is airborne, a promoted ongoing progress notification shows the route and arrival countdown. It is never created on Android 15 or older. |
| **Body-clock plan** | A calm, deterministic jet-lag suggestion based on the actual time-zone shift. |
| **Calendar & sharing** | Export any flight (or all flights) as standards-compliant `.ics`, or share/copy a plain-text itinerary. |
| **Legacy import** | Reads the previous Airo Room database and imports flights and boarding passes into the new schema. |
| **Privacy** | No analytics, ads, trackers, Google Play Services, or cleartext traffic. Boarding-pass screens are `FLAG_SECURE`. |

## Feature parity with Airo 1

- Add and remove flights through AeroDataBox / AiroAPI, up to eight months in
  the past and eight months ahead.
- Public AiroAPI, self-hosted AiroAPI, or a direct AeroDataBox/RapidAPI key.
- Automatic refresh with notification support.
- Swipeable root sections, date grouping, connection grouping and layover chips.
- Route map with great-circle path, antimeridian handling and live aircraft
  marker (MapLibre + OpenFreeMap/OpenStreetMap), using a palette-matched map
  style and amber airport markers.
- Aircraft model, registration and photo with attribution.
- Flights organised by date, with local times at both ends.
- Boarding-pass barcode scanning (IATA BCBP, Aztec/PDF417/QR), secure display,
  seat/class/PNR parsing and barcode re-rendering.
- Departure reminders (default 6 hours, configurable) and change alerts for
  status, gate, terminal, baggage and times.
- JSON backup/restore and full-database import from the old app.
- 24-hour time, Celsius/Fahrenheit, dynamic colour, dark theme.
- Adaptive phone / tablet / foldable layout.

## Responsive design

Airo uses Material window-size classes and the adaptive list–detail scaffold:

| Width | Layout |
|---|---|
| `< 600 dp` | Bottom navigation, single pane; details are a full-screen destination. |
| `600–839 dp` | Navigation rail, single pane with a back stack. |
| `≥ 840 dp` | Navigation rail + list–detail two-pane layout. The list selects the next flight automatically; details stay beside the list. |
| Short half-screen | The same two-pane layout scrolls independently in a 600 dp-high window; no content is pinned under the system bars. |

`ListDetailPaneScaffold` is foldable/window aware, so a real foldable can split
across the hinge instead of putting content underneath it. The UI was checked on
Waydroid at **411 dp, 673 dp (foldable inner), 800 dp and 1000 dp** widths, plus
an **840 × 600 dp half-screen** window (screenshots above).

## Battery behaviour

There is exactly one background refresh chain, and it is allowed to stop.

| Situation | Next check |
|---|---|
| No upcoming flights | *paused*, no work |
| Next departure > 7 days | 24 h |
| 3–7 days | 8 h |
| 1–3 days | 4 h |
| 6–24 hours | 2 h |
| 1–6 hours | 30 min |
| < 1 hour | 15 min |
| Airborne | 30 min |
| Fixed-interval mode | user choice, 1–48 h |

Constraints are `NETWORK_CONNECTED`, `BATTERY_NOT_LOW` and `STORAGE_NOT_LOW`.
The worker is a unique one-time request chain, persisted by WorkManager across
reboots; it is appended from inside the worker (not replaced, which would cancel
itself). Refresh requests are sequential with a small gap for entry-level
AeroDataBox quotas, and responses go through an 8 MB OkHttp cache.

Airo never starts a foreground service and never holds a wake lock. Exact alarms
are used **only** for the user-visible departure reminder; if the platform denies
exact scheduling, an idle-safe inexact alarm is used and then WorkManager as a
last resort. Removing a flight cancels its alarm and notification.

## Build

Requirements: JDK 17+, Android SDK with platform 37 and build-tools 37, Gradle
9.7 (the wrapper downloads it).

```bash
cp local.properties.example local.properties   # set sdk.dir
./gradlew :app:assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

For a minified, signed release APK, provide a base64-encoded keystore through
`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and
`ANDROID_KEY_PASSWORD` (or the legacy `RELEASE_STORE_FILE`,
`RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` file
path variables):

```bash
./gradlew --no-configuration-cache :app:assembleRelease
```

Without a release keystore the release build falls back to the debug key, which
is convenient for testing but **not** suitable for distribution. See
[docs/RELEASING.md](docs/RELEASING.md) for generating the JKS, encoding it, and
GitHub release automation.

Versioning lives in [`version.properties`](version.properties) only:

```properties
VERSION_NAME=2.0.0
VERSION_CODE=20000
```

- `dev` is the working branch. Pushes and pull requests run the standard CI
  (`testDebugUnitTest` + `lintDebug`); there are no release builds on `dev`.
- `main` is the release branch. Every push rebuilds the signed APK/AAB and
  publishes a GitHub Release when `v<VERSION_NAME>` has not been released yet.
  Bump both values in `version.properties` to publish another release.
- Stale or existing release versions are rebuilt as workflow artifacts but are
  not overwritten. See [docs/RELEASING.md](docs/RELEASING.md) for secrets,
  signing, and the full release rules.

Run the unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

The app has no build-time code generation beyond Room/KSP. No OpenAPI generator,
Hilt, Firebase or Play Services is required.

## Architecture

```
app/
  AiroApp.kt                 Application + WorkManager configuration
  MainActivity.kt            Edge-to-edge Compose host
  di/AppContainer.kt         One explicit object graph
  core/
    model/                   Flight, Airport, status/phase, boarding pass, stats
    time/                    Locale-aware time and duration formatting
    design/                  Theme, palette, type, shapes
  data/
    local/                   Room entities/DAO/database, legacy importer
    remote/                  OkHttp + Moshi AeroDataBox client and mapper
    prefs/                   Typed DataStore settings
    airport/                 Offline airport directory + airline catalogue
    weather/                 aviationweather.gov METAR cache
    backup/                  Versioned JSON backup
    ics/                     iCalendar export and itinerary sharing
  domain/
    FlightRepository.kt      Single write path, duplicate handling, change detection
    FlightChange.kt          Structured change events
  background/
    RefreshPolicy.kt         Pure, testable cadence
    RefreshScheduler.kt      Unique WorkManager chain
    Workers.kt               Refresh, maintenance and reminder fallbacks
    ReminderScheduler.kt     Exact/inexact alarms + notification channels
  feature/
    flights/ details/ add/   Screens and ViewModels
    ticket/ settings/ stats/
    shell/AiroRoot.kt        Adaptive navigation and list–detail shell
  ui/
    components/              Reusable expressive components + MapLibre view
    theme/                   Material 3 Expressive theme
```

Data flows one way: **Compose → ViewModel → repository → Room/API**, with
WorkManager calling the same repository. DTOs, Room rows and the domain model are
separate types; `FlightMapper` is the only place that knows the API contract.

## Data sources & licensing

Airo is GPL-3.0-or-later, matching the original project. See [`NOTICE.md`](NOTICE.md)
for the full dependency and data-source list.

- Flight schedules/status: [AeroDataBox](https://aerodatabox.com/) through the
  public AiroAPI cache, a self-hosted AiroAPI, or a direct key. The API is a
  commercial service; the app is not.
- Airports: [OurAirports](https://ourairports.com/) public-domain data and
  [mwgg/Airports](https://github.com/mwgg/Airports) for time-zone metadata.
- Weather: [aviationweather.gov](https://aviationweather.gov/) METAR (US
  Government public domain).
- Maps: [MapLibre Native](https://maplibre.org/), [OpenFreeMap](https://openfreemap.org/)
  styles and [OpenStreetMap](https://www.openstreetmap.org/copyright) data.
- Airline logos: [Jxck-S/airline-logos](https://github.com/Jxck-S/airline-logos)
  (used with attribution).
- Type: [Manrope](https://github.com/googlefonts/manrope) (SIL OFL 1.1).

## Notes and limitations

- This is a rewrite in a separate directory; it is not published to a store and
  has no release keystore. `applicationId` remains `com.tuxy.airo` so a release
  build can replace the old app and import its database.
- The debug build uses `com.tuxy.airo.debug`, so it cannot read the old app's
  private database on the same device. Use a release build for a real upgrade,
  or export/import through Settings.
- Live position depends on the provider's coverage. Weather is a **current
  METAR**, not a forecast; Airo deliberately hides it more than ~30 hours from
  the flight.
- The CO₂e figure is an indicative economy-class estimate, not an offset.
- English strings are complete; the previous partial Vietnamese translation was
  not carried over. The resource structure is ready for translations.
- The legacy importer is exercised by build and by the shared schema mapping, but
  a device with the old app's database was not available in this environment.

## Verification

- 48 JVM unit tests: time/zone parsing, phases, progress, BCBP parsing, carbon bands, legacy
  change grouping, stats, CO₂e, jet lag, refresh cadence, JSON backup round-trip,
  and the foldable hinge/crease directive check.
- `lintDebug` passes with zero errors.
- `assembleDebug` and `assembleRelease` (R8 + resource shrinking), including a
  release launch and add-flight test to catch reflection regressions.
- Manual UI pass on Waydroid at phone, medium-tablet and expanded-tablet widths,
  in both light and dark themes.
- Ticket screen verified to block `adb screencap` (FLAG_SECURE), then visually
  inspected with the flag temporarily disabled during development.
