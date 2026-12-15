# Airo 2 — Design & Engineering Handoff

**Snapshot.** Repository `/home/tuxy/Documents/projects/airo-next`, branch `main`, HEAD
`4019038` ("Update ticket preview", 2026-12-15), 32 commits in total, starting
with the initial rewrite `7930290` ("Airo 2.0.0: complete Material 3 Expressive
rewrite"). Tag `v2.0.0` points at `7930290`, **not** at HEAD (31 commits behind).
This handoff also records the subsequent foldable/release work (`8eaf378`,
`7bc1023`, `3396b27`); the base hash/tag counts above describe the snapshot the
code analysis started from.
The tree was clean at initial inspection; subsequent foldable and release work
added release automation and rail/hinge changes. Sections 4 and 16 describe the
current state at handoff; base hash/tag/version references remain the earlier
snapshot unless stated. Single Gradle module `:app`, app id
`com.tuxy.airo` (debug id `com.tuxy.airo.debug`), versionName `2.0.0`, versionCode
`20000`, minSdk 26 / targetSdk 36 / compileSdk 37.

This document records the current implementation and the history that produced it.
It is based on a read-only inspection of the repository (source, manifest, Gradle,
resources, schemas, tests, git history, `docs/`, `dist/`, and the sibling original
Airo repository at `../airo`). No source file was changed.

**Source-of-truth warning.** `README.md`, `DESIGN.md`, `FEATURES.md`,
`CHANGELOG.md`, and `docs/AIROAPI_FLIGHT_BOARD.md` were written before the last
~20 commits and have drifted in several places. When they disagree with code, the
code described here wins. A consolidated drift list is in
[§17 Known P2 gaps](#17-known-p2-gaps-and-follow-ups). `design.md` (this file)
should be maintained as the handoff document; `DESIGN.md` remains useful for the
visual design rationale.

---

## Contents

1. [Product intent](#1-product-intent)
2. [Architecture at a glance](#2-architecture-at-a-glance)
3. [How the "loose structure" evolved](#3-how-the-loose-structure-evolved)
4. [Navigation architecture](#4-navigation-architecture)
5. [Flight data pipeline](#5-flight-data-pipeline)
6. [Notifications](#6-notifications)
7. [Widget layer](#7-widget-layer)
8. [Wallet](#8-wallet)
9. [Flight board and delay index](#9-flight-board-and-delay-index)
10. [Journey stats and design](#10-journey-stats-and-design)
11. [Maps and map lifecycle](#11-maps-and-map-lifecycle)
12. [Theming / Material 3 Expressive](#12-theming--material-3-expressive)
13. [Search, boarding-pass scan, history](#13-search-boarding-pass-scan-history)
14. [Connection demo](#14-connection-demo)
15. [Testing and Compose preview tooling](#15-testing-and-compose-preview-tooling)
16. [CI and release expectations](#16-ci-and-release-expectations)
17. [Known P2 gaps and follow-ups](#17-known-p2-gaps-and-follow-ups)
18. [Handoff quick start and invariants](#18-handoff-quick-start-and-invariants)

---

## 1. Product intent

Airo is a **local-first Android flight manager**: schedules, gates, live status,
weather, boarding passes, a wallet of non-flight barcodes and a personal flight
journal. It is the from-scratch Kotlin/Compose rewrite of the original Airo
(`../airo`), which it describes as "a quieter flight manager." The public identity
is calm, native and FOSS-only: no accounts, no cloud sync, no analytics, ads,
trackers, crash reporting, Firebase or Google Play Services. The only network
destinations are the user-configured AeroDataBox/AiroAPI endpoint, the public
METAR endpoint (`aviationweather.gov`), MapLibre/OpenFreeMap tiles and styles,
and runtime airline logos from the `Jxck-S/airline-logos` repository.

Intent, in priority order:

1. **Answer "what is next?" at a glance.** Upcoming departure, route, local times,
   status and progress dominate the UI; operational metadata (terminal, gate,
   baggage) is secondary; attribution is last.
2. **Keep working offline and without an account.** Room and the bundled 7,918-airport
   directory keep context available; weather and the API are opportunistic.
3. **Be a quiet departures board, not a dashboard.** One authored palette, two
   type families, generous cards, one strong hero and short, purposeful motion.
4. **Keep the original feature set and add only FOSS-safe capabilities.** Original
   parity is tracked in `FEATURES.md`: add/remove flights, past archive, public or
   self-hosted AiroAPI / direct AeroDataBox key, automatic refresh, change
   notifications, `.ics`/calendar, boarding passes, reminders, backup, adaptive
   layout and settings. New capabilities: Material 3 Expressive adaptive shell,
   battery-aware refresh, offline airport directory, METAR weather, journey
   journal, CO₂e/body-clock guidance, Android 16 live updates, widgets, wallet,
   airport board + delay index, local search and board-pass scan-to-add.
5. **Be explicit about limitations.** Current METAR is not a forecast; CO₂e is an
   estimate, not an offset; jet-lag guidance is general advice; airport board is
   labelled a preview; no release is store-published.

Non-goals: booking/ticketing, trip planning, social features, cloud accounts,
server push, store distribution, iOS, and cloud backup. GPL-3.0-or-later.

The app is installed from local builds (`dist/`); `applicationId` deliberately
matches Airo 1 so a release build can replace it and the legacy importer can read
the old `flight_database` on the same device. Debug builds use `.debug` and
therefore cannot read Airo 1's private database.

**Design contract** (from `DESIGN.md`, still broadly true):

- Airport codes and local times first; status second; operational detail third.
- Status is never colour alone: `StatusPill` always has text plus a dot.
- Card outline is a 1 dp `outlineVariant` at ~45% alpha, not heavy shadow; shadows
  are reserved for the ticket/FAB.
- The boarding-pass screen is `FLAG_SECURE`.
- Motion is short; cached/previous data stays visible during refresh; no
  full-screen spinner for background work.
- No second brand gradient or raw red/green status colours.
- No polling when there is no upcoming flight; no foreground service or wake lock.

---

## 2. Architecture at a glance

```mermaid
flowchart TB
  subgraph Entry
    APP[AiroApp] --> CONTAINER[AppContainer]
    MA[MainActivity] --> ROOT[AiroRoot shell]
  end

  subgraph UI["Compose UI"]
    ROOT --> F[Flights tab]
    ROOT --> S[Journey tab]
    ROOT --> W[Wallet tab]
    ROOT --> T[Settings tab]
    F --> SCAFFOLD[ListDetailPaneScaffold]
    SCAFFOLD --> LIST[FlightsScreen]
    SCAFFOLD --> DETAIL[FlightDetailsScreen]
    SCAFFOLD --> EXTRA[Ticket / Board / Aircraft extra pane]
    F --> ADD[AddFlightDialog bottom sheet]
  end

  subgraph Features["Feature ViewModels"]
    FVM[FlightsViewModel]
    DVM[DetailsViewModel per flight]
    AVM[AddFlightViewModel]
    SVM[StatsViewModel]
    WVM[WalletViewModel]
    TVM[SettingsViewModel]
    BVM[FlightBoardViewModel per page]
  end

  subgraph Domain["Domain / data"]
    REPO[FlightRepository]
    WREPO[WalletRepository]
    SET[SettingsRepository DataStore]
    WX[WeatherRepository]
    API[FlightApi OkHttp + Moshi]
    DB[(Room airo.db v4)]
    DIR[AirportDirectory asset]
  end

  subgraph Background
    WM[WorkManager chain RefreshScheduler]
    NOTIF[FlightNotifications / ReminderScheduler]
    WID[AiroWidgets RemoteViews]
  end

  F --> FVM
  DETAIL --> DVM
  F --> AVM
  S --> SVM
  W --> WVM
  T --> TVM
  EXTRA --> BVM

  FVM --> REPO
  DVM --> REPO
  DVM --> WX
  AVM --> REPO
  TVM --> REPO
  TVM --> SET
  BVM --> API
  BVM --> DIR

  REPO --> DB
  REPO --> API
  REPO --> SET
  REPO --> DIR
  REPO --> NOTIF
  WREPO --> DB
  WX --> DB
  WX --> METAR[aviationweather.gov METAR]

  WM --> REPO
  WM --> NOTIF
  WM --> WID
  APP --> WM
  APP --> WID
  CONTAINER --> REPO
  CONTAINER --> WM
```

### Package map

| Path | Responsibility |
|---|---|
| `app/src/main/java/com/tuxy/airo/AiroApp.kt` | `Application`, WorkManager configuration, channel creation, widget refresh, startup friend-flight cleanup |
| `MainActivity.kt` | Edge-to-edge Compose host, notification permission, demo seeding, incoming notification/widget intents, live-update sync |
| `di/AppContainer.kt` | One hand-written object graph; all lifetimes explicit |
| `di/DemoSeeder.kt` | Debug-only fixture (flight, wallet, connection, past flights) |
| `core/model/` | Pure domain: `Flight`, `Airport`, status/phase, `JourneyGrouper`, boarding pass, wallet, board, stats, carbon/jet lag |
| `core/time/` | Locale-aware time/date formatting, calendar insert |
| `data/local/` | Room entities, DAOs, database/migrations, legacy importer |
| `data/remote/` | OkHttp + Moshi AeroDataBox client, hand-written DTOs, mappers, API config |
| `data/prefs/` | Typed DataStore settings and diagnostics |
| `data/airport/` | Bundled 7,918-airport directory + 653-airline catalogue |
| `data/weather/` | aviationweather.gov METAR fetch + Room cache |
| `data/backup/`, `data/ics/` | Versioned JSON backup; iCalendar/itinerary export and sharing |
| `data/wallet/` | Wallet repository |
| `domain/` | `FlightRepository` (single flight write path), structured `FlightChange` |
| `background/` | Pure refresh policy, WorkManager scheduler/workers, notifications, reminders, boot maintenance |
| `feature/shell/` | Adaptive root, tab host, list-detail-extra scaffold, per-flight scope registry |
| `feature/flights/`, `details/`, `add/`, `board/`, `ticket/`, `wallet/`, `stats/`, `settings/` | Screen + ViewModel per feature |
| `ui/components/`, `ui/theme/`, `ui/text/` | Shared expressive components, palette/type/shapes, map composables, labels and change narration |
| `widget/` | RemoteViews widget providers and updater |
| `app/src/main/assets/` | `airports.json`, palette-matched `map_style_light.json` / `map_style_dark.json` |
| `app/src/test/` | 48 pure JVM tests (no `androidTest` source present) |

### AppContainer and lifetimes

`di/AppContainer.kt` builds, once per process in `Application.onCreate`:

- `AiroDatabase` singleton (`airo.db`), `FlightDao`, `WeatherDao`, `WalletDao`
- `SettingsRepository` (DataStore `airo_settings`)
- `AirportDirectory` (asset-backed, lazy, mutex-guarded)
- `FlightApi` (OkHttp cache in `cacheDir/flight-http`)
- `ReminderScheduler` (AlarmManager + WorkManager fallback)
- `LegacyImporter`, `WeatherRepository`, `IcsExporter`, `WalletRepository`,
  `DemoSeeder`, `BackupManager`
- `FlightRepository`, whose dependencies are wired manually
- `RefreshScheduler`

`FlightRepository.onFlightsChanged` is assigned in `init`:
it calls `refreshScheduler.reschedule()` and
`FlightNotifications.syncLiveFlights(...)` with the current flight list. It is
used for mutations (add, delete, clear, friend cleanup), not for ordinary refresh.

There is no Hilt/Koin, no generated DI, no service locator. ViewModels receive
repositories through explicit `ViewModelProvider.Factory` classes.

### Dependencies and build shape

`gradle/libs.versions.toml` + `app/build.gradle.kts`:

- Kotlin 2.4.10, AGP 9.2.1, KSP 2.3.11, Gradle wrapper 9.7.1, JDK 17 compile.
- Compose UI 1.11.3, Material 3 **1.5.0**, Activity 1.13.0, Lifecycle 2.11.1,
  Adaptive 1.2.0 (`adaptive`, `adaptive-layout`, `adaptive-navigation`).
- Room 2.8.5 (KSP, `room.schemaLocation=app/schemas`), WorkManager 2.11.2,
  DataStore 1.3.0, Coil 3.5.0, MapLibre 13.6.0, ZXing Android Embedded 4.3.0 +
  core 3.5.3, Moshi 1.15.2, OkHttp 5.4.0, coroutines 1.10.2.
- `androidx.navigation:navigation-compose` is declared but **not imported by
  application code** (the rewrite's navigation is state-driven Compose, not
  Navigation Compose). `androidx.browser` is used for Custom Tabs.
- No Hilt, Firebase, Play Services, analytics, OpenAPI generator, Retrofit, or
  Paging. No build-time code generation except Room/KSP.
- Compose compiler opts in to `ExperimentalMaterial3ExpressiveApi`,
  `ExperimentalMaterial3Api`, `ExperimentalFoundationApi`.

Data flows one way: **Compose → ViewModel → repository → Room/API**, while
WorkManager calls the same repository. API DTOs, Room rows and the domain model
are distinct types; `FlightMapper` is the only place that knows the AeroDataBox
contract.

---

## 3. How the "loose structure" evolved

### 3.1 Airo 1: functionally broad, explicitly unstructured

The original Airo (sibling `../airo`, last commit 2026-10-27) described itself in
`Contributing.md`:

> "This project never followed specific structure."

Its own package list is the best description of the "loose" phase:
`data/background`, `data/flightdata`, `data/database`, `screens`, `viewmodel`,
`motion`, `NavGraph.kt`, `Screen.kt` and `Alarm.kt`. Navigation was a
`NavHost` with sealed `Screen` routes (`flights_screen`, `date_picker_screen`, plus
older screens), the primary route rendered `FoldableFlightScreen`, and screens
owned their own ViewModels. The data layer mixed a Room v4 database, a network
client originally generated from `openapi/openapi-apimarket-v1.yaml` (a
`openApiGenerate` Gradle task and generated source directory), preferences via
ComposePrefs/DataStore, and the Android alarm/WorkManager code. Early scheduling
had multiple independent refresh triggers (startup alarm, repeating alarm,
network callback/foreground service and WorkManager reminders).

A `refactor/phase-0-2` branch (documented in `../airo/docs/refactor-plan.md`,
landed October 2026) made the first real separation without changing the UI
system:

- typed `AppPreferences`; one `ApiConfig`/`FlightApi`; network hardening
  (`ApiResult`, bounded retries, OkHttp cache, `HttpUrl` building);
- one `FlightRepository` with per-flight error isolation, duplicate handling and
  change detection; mapper extracted from the Room entity;
- **WorkManager only** (unique periodic refresh, startup/network one-time
  refreshes, reminder rescheduling); the foreground refresh service and
  AlarmManager refresh were removed;
- Room v4 migration with committed schema and `exportSchema=true`, no destructive
  fallback; R8/resource shrinking, release signing from `RELEASE_*` env vars;
- hand-written `AppContainer`, no DI framework; unit tests; **GitHub Actions CI**
  (build + lint + release workflow).

Deferred in that plan were the full domain split (`FlightEntity` / `Flight` / DTO),
immutable UI state, feature roadmap items (FIDS board, `.ics`, trip grouping,
stats, widgets, offline airports), and a release keystore.

### 3.2 Airo 2: an intentional from-scratch rewrite

`7930290` created a new directory with a new package layout, not a refactor of
Airo 1. It preserved the feature set and the same `applicationId` but replaced:

- DTOs with hand-written Moshi classes (no OpenAPI generator, no generated
  dependencies); DTO ↔ Room ↔ domain mapping;
- a new Room schema (v1 = flights + weather), no legacy migration;
- a **single self-rescheduling WorkManager chain** with a pure, tested
  `RefreshPolicy`; exact alarms only for reminders;
- DI remains explicit and hand-written, but dependencies are now mostly
  **constructor-injected**;
- Material 3 Expressive (`MaterialExpressiveTheme`, `MotionScheme.expressive`),
  Horizon palette, Manrope, adaptive `ListDetailPaneScaffold`;
- initial shell: **three tabs** (Flights, Journey, Settings), `AnimatedContent`
  root switch, `NavigationBar` under 600 dp / `NavigationRail` at ≥600 dp, add
  flight as a dialog, ticket as a dialog, **no wallet, board, widgets, Android 16
  live updates, friend flights, or journey bento**.

### 3.3 The 31 commits after the initial rewrite

The working architecture was then shaped incrementally:

| Commit(s) | Change | What remains today |
|---|---|---|
| `98b03b7`, `beba3f5` | Wallet added as the fourth tab; root section pager; airport board preview; carbon index | `Wallet*`, `FlightBoard*`, root `HorizontalPager` |
| `bdf305d` … `562d5d5` | Board tabs/swipe, aircraft photo/panel, maps, adaptive chrome, board crash fixes, wallet privacy | Board four-page pager, aircraft panel, map shared view, board revision guards |
| `e9477d8`, `fcc90b5` | Widgets; Android 16 live updates; adsb.lol live-aircraft lookup; wallet device-auth lock; removed live aircraft code | Widgets and live update survive; adsb.lol / live aircraft dialog were removed |
| `07b8f9d`, `18ae6a0`, `6a65973` | Board and aircraft moved to the scaffold **extra pane**; pane transitions unified; predictive-back/shared-map fixes | Extra pane now hosts ticket, board and aircraft |
| `20613a2`, `8b4455e` | Promoted live update with status chip; flight-list gesture guard | Live update design in `FlightNotifications` |
| `761557f`, `9b4ea38`, `70f241f` | Root navigation stabilization; per-flight detail scope registry; restore root pager; remove map live marker and live-aircraft UI | `DetailScopeRegistry`, root pager, static maps |
| `6428076` | Friend/family flights (schema v4) + 2 h cleanup; landed-flight refresh; journey metrics; delay index; scan-to-add; connection fixture; map polish | Schema v4, cleanup worker, `AwaitingLanding`, `AirportDelayIndex`, add-sheet history/scan, connection demo |
| `0f0b0f9` … `4019038` | Add sheet/history refinements; wallet carousel; Journey redesign/bento; ticket moved to extra pane; previews; seat-map removal; ticket barcode/copy/persistence fixes | Current Journey bento, current ticket screen, Compose preview files, `design.md` evidence |

### 3.4 What "loose structure" means now

Airo 2 is **layered but not modularized**: it is one Gradle module with clear
package boundaries, no feature modules, no dependency injection framework, and
navigation expressed as Compose state rather than a graph. The shell owns
cross-feature state (root tab, root pager, deep-link target, add signals,
per-flight scope registry, list-detail navigator, extra-pane target). Features
own their own `rememberSaveable`/ViewModel state and screens. Background work
is a separate layer that calls the same repository.

This is deliberate: the rewrite's README says "Airo is intentionally small and
explicit," and `CONTRIBUTING.md` asks contributors to keep the domain free of
Android types, keep `RefreshPolicy` pure, use existing components, and add no
trackers/Play Services. The trade-offs to preserve awareness of:

- no compile-time navigation/type safety between tabs and panes; pane/extra
  state is coordinated by hand in `AiroRoot`;
- no process-death persistence guarantee for every pane; only `rememberSaveable`
  state and explicit registries survive;
- a large `AiroRoot` (930 lines) is the integration point for the shell;
- some code from removed experiments remains (see P2 gaps).

---

## 4. Navigation architecture

### 4.1 Shell

`feature/shell/AiroRoot.kt` is the single adaptive shell. It wraps everything in
`AiroTheme` using the collected `Settings`, then:

```mermaid
flowchart TB
  Root[AiroRoot] --> BP[BoxWithConstraints: compact <600dp, expanded >=840dp]
  BP --> SCAFFOLD[Scaffold]
  SCAFFOLD --> BottomBar[NavigationBar only if compact]
  SCAFFOLD --> Row[Row content]
  Row --> Rail[NavigationRail if not compact, labels if expanded]
  Row --> Pager[HorizontalPager: 4 root tabs]
  Pager --> Tab0[Flights]
  Pager --> Tab1[Journey]
  Pager --> Tab2[Wallet]
  Pager --> Tab3[Settings]
  Tab0 --> FlightsScaffold[NavigableListDetailPaneScaffold<Long>]
  FlightsScaffold --> ListPane[List pane: FlightsScreen]
  FlightsScaffold --> DetailPane[Detail pane: FlightDetailsScreen]
  FlightsScaffold --> ExtraPane[Extra pane: Ticket / FlightBoard / AircraftPanel]
  Root --> Fab[RootAddFab / rail FAB]
```

`AiroRoot` (`AiroRoot.kt:128-311`) sets:

- `compact = maxWidth < 600.dp`, `expanded = maxWidth >= 840.dp`.
  Medium (`600–839 dp`) has a rail without labels; compact has the bottom bar.
- `tab` via `rememberSaveable` and `initialTab` (intent-controlled). Root pager
  `rememberPagerState(initialPage = tab, pageCount = 4)`.
- Two-way sync: `LaunchedEffect(tab)` animates the pager; a
  `snapshotFlow { rootPager.settledPage }` updates `tab` only when not scrolling.
- `userScrollEnabled = compact`: **swiping between root tabs only works on
  compact**. On rail layouts tabs change only via rail clicks (this avoids the
  horizontal gestures fighting the map and list panes). `beyondViewportPageCount
  = 0`, so only the current root page is composed.
- Each root page is wrapped in `tabStateHolder.SaveableStateProvider(index)` to
  retain `rememberSaveable` state when the page leaves composition.
- `BackHandler(enabled = tab != 0) { selectTab(0) }`: system back on any non-
  Flights root tab returns to Flights. Search and the detail navigator have
  their own handlers and take precedence while active.
- Tabs: `Flights`, `Journey`, `Wallet`, `Settings` (`RootTab` order fixed by
  enum; tab indices 0–3 are also the `EXTRA_ROOT_TAB` contract).
- Bottom navigation: `NavigationBar` with Material icons and labels, using
  `primaryContainer` for the selected indicator.
- Rail: `NavigationRail` with a fixed 80 dp width and the Airo wing logo at top;
  labels appear only at ≥840 dp. On Flights and Wallet tabs the rail header swaps
  a FloatingActionButton in/out with `AnimatedVisibility` inside a fixed 66 dp
  slot; this is the add affordance on non-compact layouts and the fixed slot
  keeps tab items from shifting. The item column is centered over the full rail
  height; the logo and fixed FAB slot are overlaid at the top so the navigation
  buttons keep one vertical position whether the FAB is shown or hidden. (The
  80 dp width, fixed FAB slot, and full-height centered layout were added during
  foldable hardening.)
- Compact add FAB: `RootAddFab` is an extended FAB over the content, visible on
  Flights when no detail/extra pane is open (`flightsDetailOpen` is tracked by
  the Flights tab) and always on Wallet. It increments `addSignal`.
- `addSignal` is shared by the tabs; only `isSelected` tabs consume it and reset
  it to 0. Flights opens `AddFlightDialog`; Wallet opens `WalletAddDialog`.
- `Journey` and `Settings` are centered with `widthIn(max = 1040.dp)`;
  `Flights` and `Wallet` are full-width responsive.

There is no top-level navigation bar on expanded widths; the rail is the only
persistent navigation. Window insets are handled by edge-to-edge Activity plus
`Scaffold` padding; screens own their top bars (`AiroTopBar`) and bottom padding
(e.g. LazyColumn bottom padding 104–110 dp).

### 4.2 Flights tab — list, detail, extra

`FlightsTab` (`AiroRoot.kt:477-831`) creates an activity-scoped
`FlightsViewModel` and `AddFlightViewModel`, computes
`currentWindowAdaptiveInfo()` with
`calculatePaneScaffoldDirective(adaptiveInfo, HingePolicy.AlwaysAvoid)`, and
passes that directive to `rememberListDetailPaneScaffoldNavigator<Long>()`
(added during foldable hardening). The scaffold is
`NavigableListDetailPaneScaffold` with list, detail and **extra** panes, each
wrapped in `AnimatedPane`; content keys are flight IDs (`Long`).

Behaviours:

- **List pane** renders `FlightsScreen`; tapping a card calls
  `navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, flight.id)`.
- **Detail pane** resolves `currentId = currentDestination.contentKey ?: fallback
  ?: lastDetailId`. It obtains a per-flight `DetailsViewModel` from an explicit
  `DetailScopeRegistry` owner and a shared `ScrollState` from the same registry.
  `FlightDetailsScreen` receives refresh/delete/share/copy/calendar/ticket/board/
  aircraft callbacks.
- **Expanded auto-select**: if the navigator has >1 horizontal partition and
  there is no current destination (and no pending deep link), the next upcoming
  flight (or the last flight if none is upcoming) is selected automatically, so
  the right pane is never empty. `showHero` is true only on single-pane widths, so
  the list does not duplicate the hero when both panes are visible. On compact
  widths the list stays in front until the user taps.
- **`lastDetailId`** is retained briefly (320 ms on compact) after `navigateBack`
  so the exit animation does not flash the placeholder.
- **Detail placeholder** ("Select a flight to see the journey") is shown when no
  flight can be resolved.
- **Top-bar back**: provided to details only when `navigator.canNavigateBack()`;
  system/predictive back is handled by the adaptive scaffold and `BackHandler`s.
- **Delete**: list multi-delete / details delete call the repository; if the
  deleted flight is the current detail, the navigator backs out.
- **Ticket** (`onShowTicket`): sets `ticketFlightId`, clears `boardRoute` and
  `aircraftFlightId`, then `navigateTo(Extra, current key or 0L)`.
- **Board** (`onOpenBoard(origin, destination)`): sets `boardRoute = origin to
  destination`, clears the others, navigates to Extra.
- **Aircraft** (`onOpenAircraft`): sets saveable `aircraftFlightId`, clears the
  others, navigates to Extra.

**Extra-pane precedence** (`extraPane` in `AiroRoot.kt:749-803`) is simple and
mutually exclusive in practice:

1. `ticketFlightId` resolves to a current `Flight` in the list → `TicketScreen`
   (`onSave`/`onRemove` write directly through `FlightRepository.updateTicket`;
   dismiss navigates back and clears the ID).
2. `boardRoute != null` → `FlightBoardScreen(initialCode, destinationCode)`.
3. `aircraftFlightId` resolves to a flight whose `aircraft != null` →
   `AircraftPanel`.
4. otherwise `DetailPlaceholder`.

`ticketFlightId`, `boardRoute` and `aircraftFlightId` are `rememberSaveable` and
are **not** cleared in a `DisposableEffect` (this was fixed in `e2031ba` so the
extra pane survives recomposition/process state restoration). Dismiss and
delete/back paths clear them explicitly. The `AircraftPanel` and board use their
own top bars; the ticket screen applies `FLAG_SECURE` to the whole Activity window
while composed and clears it on dispose.

### 4.3 Add Flight bottom sheet

`feature/add/AddFlightScreen.kt` names its top-level function `AddFlightDialog`,
but its implementation is a `ModalBottomSheet`
(`rememberModalBottomSheetState(skipPartiallyExpanded = true)`) containing a
Surface sized to 94% of available height, at most 720×920 dp, with a fake drag
handle and its own close/back handling. It is a **two-step flow**, not a new
screen:

1. **Search step** — circular flight-number field (auto-focused, keyboard shown),
   "Scan boarding pass" button (JourneyApps/ZXing, all code types), history list
   of the 8 most recently flown flights (tap opens that existing flight directly,
   bypassing the network), airline suggestions from the bundled catalogue (2+
   characters; an IATA code match or name prefix/contains, max 6), and a blank/
   no-suggestion hint.
2. **Date step** — flight-number summary card opens the Material date picker,
   quick chips Today/+1 day/+7 days/+14 days, scanned-boarding-pass confirmation
   card, and the **Friend or family** switch. The date picker limits selection to
   ±8 months (`FlightSelectableDates`).

A scan parses IATA BCBP, sets the query to carrier + flight number, uses the
boarding pass travel date when available, and attaches the pass after the flight
is added. Editing the query after a scan invalidates that pass. The bottom action
advances step 0 → 1 and then calls `AddFlightViewModel.add(query, date,
isFriendOrFamily)`. States are `Idle`, `Loading`, `Success`, `Duplicate`,
`NoFlight`, `Error(FailureKind, detail)`, rendered as an inline error surface.
On success `onAdded` closes the sheet, resets the VM and navigates to the new
flight's detail pane. Activity-scoped `AddFlightViewModel` means query/state
survive sheet dismissal only until `reset()`; `addOpen` is saveable in the
Flights tab.

### 4.4 Breakpoints and adaptive behaviour

| Window width | Navigation | Root content | Flights content |
|---|---|---|---|
| `< 600 dp` | Bottom `NavigationBar` | Root pager swipes horizontally | Single pane; details/extra replace the list; hero shown; FAB visible unless detail open |
| `600–839 dp` | `NavigationRail` (logo only, no labels) | Pager present but **not** user-swipeable | `ListDetailPaneScaffold`; one pane; details full-screen |
| `≥ 840 dp` | `NavigationRail` with labels | Pager present but not user-swipeable | List + detail side-by-side; next upcoming auto-selected; extra pane (if open) gets scaffold space |

`ListDetailPaneScaffold` is window/foldable-aware (adaptive library). The
current code explicitly supplies `HingePolicy.AlwaysAvoid` via
`calculatePaneScaffoldDirective(currentWindowAdaptiveInfo(), ...)`, so panes
avoid the fold hinge rather than drawing across it. README reports validation at
411 dp, 673 dp (foldable inner), 800 dp, 1000 dp and an 840×600 dp half-screen.
Those screenshots are in `docs/screenshots/`; the code's actual breakpoints are
the two constants above.

### 4.5 Tab and state retention

| State | Holder | Lifetime / caveat |
|---|---|---|
| Root tab, pager | `rememberSaveable` + `rememberPagerState` | Activity/process-saveable; pager `initialPage = tab` |
| Root page `rememberSaveable` state | `rememberSaveableStateHolder` keyed by tab index | Survives the page leaving composition |
| Flights list search open/query | `rememberSaveable` inside `FlightsScreen` | Restored when returning to the tab |
| Flights selection / wallet selection | plain `remember` (`Set<Long>`) | **Not** saved; lost if the tab page is disposed/recreated |
| Flights multi-select confirmation (`pendingDelete`) | plain `remember` | ephemeral |
| Flight list VM, stats/wallet/settings VMs, add VM | `viewModel()` on the Activity `ViewModelStoreOwner` | Survive tab switches; created lazily when a tab first composes |
| Per-flight details VM | `DetailScopeRegistry.ownerFor(id)` + key `details-$id` | Activity-scoped; registry retains at most 8 stores, drops the **oldest inserted** store and clears it; new request re-creates |
| Per-flight detail scroll | `DetailScopeRegistry.scrollFor(id)` | One `ScrollState` per flight; map is never evicted while Activity lives |
| Detail navigator stack | `rememberListDetailPaneScaffoldNavigator<Long>()` | Held by the adaptive navigator (not explicitly re-implemented) |
| `pendingDeepLinkId`, `deepLinkNonce` | `rememberSaveable` at root | Consumed by Flights tab |
| `ticketFlightId`, `boardRoute`, `aircraftFlightId` | `rememberSaveable` in Flights tab | Extra-pane persistence; page/tab disposal loses plain state, not these |
| `addOpen` | `rememberSaveable` in Flights tab | Re-opens the sheet when returning if still true |
| `flightsDetailOpen` (FAB visibility) | plain `remember` at root | Recomputed by Flights tab effects; resets on process death |
| Board page ViewModels | custom `ViewModelStoreOwner` inside `FlightBoardScreen`, keyed by airport+direction, cleared on screen dispose | Not retained after leaving board |
| `selectedYear` in Journey | `StatsViewModel` activity-scoped `MutableStateFlow` | Not persisted across process death |

`DetailScopeRegistry` has no access-order semantics despite using a
`linkedMapOf`; it evicts the earliest-inserted owner. The scroll map is
unbounded (bounded in practice by flights viewed). Detail ViewModels are scoped
per flight so switching between two flights keeps both weather loads, refresh
state and scroll position.

### 4.6 Deep links

There are **no external URL/deep-link intent filters** in the manifest. "Deep
links" are internal extras delivered by notifications and widgets:

- `MainActivity.EXTRA_FLIGHT_ID = "flight_id"` (positive long)
- `MainActivity.EXTRA_ROOT_TAB = "root_tab"` (0 Flights, 1 Journey, 2 Wallet,
  3 Settings)

Producers: reminder/change/live notifications and the flight widget set
`flight_id`; the three widget providers set `root_tab` (0, 1 or 2); live
notifications set only `flight_id`. Notification/widget PendingIntents use
`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP` and `FLAG_UPDATE_CURRENT |
FLAG_IMMUTABLE`. Activity is `singleTop`, so a tap while running reaches
`onNewIntent`.

```mermaid
sequenceDiagram
  participant N as Notification/Widget
  participant MA as MainActivity
  participant Root as AiroRoot
  participant FT as FlightsTab
  N->>MA: PendingIntent(EXTRA_FLIGHT_ID=42)
  alt cold start
    MA->>Root: initialFlightId=42, initialTab from extra
  else already running
    MA->>MA: onNewIntent → setIntent; deepLinkChannel.trySend (CONFLATED)
    MA->>Root: deepLinkIntents Flow emits
    Root->>Root: pendingDeepLinkId=42, deepLinkNonce++; select tab
  end
  Root->>FT: initialFlightId=42, deepLinkNonce
  FT->>FT: LaunchedEffect navigates to Detail(42) if not already there
  FT->>Root: onDeepLinkConsumed() clears pending ID
```

Rules in `AiroRoot`/`FlightsTab`:

- A `root_tab` extra selects that tab (if in 0..3). If only `flight_id` is
  present, Flights is selected. A notification tap therefore always lands on the
  flight (unless the current tab is already Flights, in which case the detail is
  navigated).
- The collection is `Channel(CONFLATED).receiveAsFlow()`: rapid repeated intents
  collapse to the latest.
- `deepLinkNonce` forces re-navigation when the same flight ID is delivered
  again; `pendingDeepLinkId` is `rememberSaveable`, so a not-yet-consumed target
  survives state restoration.
- `initialFlightId` is consumed once by FlightsTab; if the initial intent carries
  a non-Flights `root_tab` and a flight ID, only tabs that compose Flights consume
  it (the initial root effect does not synthesize a new intent). Current
  producers do not rely on that combination.
- Back on the detail/extra pane remains pane navigation; root back from a
  non-Flights tab returns to Flights.

### 4.7 ViewModel scoping summary

| ViewModel | Owner | Key / construction |
|---|---|---|
| `FlightsViewModel` | Activity (default `viewModel()` in Flights tab) | factory: repository, settings, scheduler |
| `AddFlightViewModel` | Activity (Flights tab) | factory: repository, settings |
| `DetailsViewModel` | `DetailScopeRegistry` per-flight store | key `details-$id`; repository, weather, settings |
| `StatsViewModel` | Activity (Journey tab) | repository, settings |
| `WalletViewModel` | Activity (Wallet tab) | wallet repository |
| `SettingsViewModel` | Activity (Settings tab) | 8 dependencies incl. backup/ICS/weather/legacy/scheduler/reminders |
| `FlightBoardViewModel` | Board's local `ViewModelStoreOwner` | key `board-$airport-$direction`; API, settings, directory |
| `DetailScopeRegistry` | Activity (`viewModel()` in `AiroRoot`) | cleared when Activity finishes |

Screens use `collectAsStateWithLifecycle()`. Repository-backed flows in
`FlightsViewModel`, `DetailsViewModel`, `StatsViewModel`, `WalletViewModel` and
`SettingsViewModel` use `stateIn(..., SharingStarted.WhileSubscribed(5_000))`;
`FlightBoardViewModel` uses its own `MutableStateFlow`; refresh flags and notices
are `MutableStateFlow`.

---

## 5. Flight data pipeline

```mermaid
flowchart LR
  A[AddFlightViewModel / Settings refresh / Worker] --> R[FlightRepository]
  R -->|add/refresh one/refresh all| API[FlightApi]
  API -->|AeroDataBox DTO| FM[FlightMapper]
  FM --> DIR[AirportDirectory enrich]
  FM --> DTOmap[toEntity]
  DTOmap --> MERGE[mapsInto: id, ticket, createdAt, friend flag]
  MERGE --> DB[(flights)]
  R --> CH[detectChange → FlightChange]
  R --> REM[ReminderScheduler]
  R --> OBS[onFlightsChanged → scheduler + live sync]
  DB --> FLOW[FlightDao.observeAll → domain Flight]
  FLOW --> UI[Flights / Details / Stats / Widgets]
  Worker --> R
  Worker --> NOTIFY[notifyChanges + syncLiveFlights]
  Worker --> WIDGET[AiroWidgets]
```

### 5.1 API configuration

`data/prefs/SettingsRepository.kt` defines three providers (`ApiProvider`):

| Provider | Base URL | Auth header |
|---|---|---|
| `Public` (default) | `BuildConfig.DEFAULT_API_BASE_URL` = `https://airoapi.tuxy.stream/` | none |
| `SelfHosted` | user-entered `selfHostedUrl` (defaults to public URL) | none |
| `Direct` | user-entered `directUrl` (default `https://aerodatabox.p.rapidapi.com/`) | key; if the URL contains `rapidapi.com`, sends `x-rapidapi-key` + `x-rapidapi-host`; otherwise `x-magicapi-key` + `x-api-key` |

`ApiConfig.isConfigured` requires `https://` or `http://`; the network security
config forbids cleartext, so HTTPS is effectively required. `withTrailingSlash()`
normalises. A direct key is a secret stored in plain DataStore; it is not sent to
the public provider.

### 5.2 Client and request contract

`data/remote/FlightApi.kt` (OkHttp + Moshi, no Retrofit):

- Flight lookup: `GET {base}/flights/Number/{normalizedNumber}/{yyyy-MM-dd}?dateLocalRole=Departure&withAircraftImage=true&withLocation=true`. If the base URL's last path segment isn't `flights`, `/flights` is appended, so either a host-only or `/flights`-suffixed base works. Flight numbers are normalised by stripping spaces/hyphens and uppercasing (`SQ 318` → `SQ318`).
- Board lookup: `GET {base}/flights/Airports/iata/{IATA}/{fromLocal}/{toLocal}?direction=Departure|Arrival&withCancelled=true`, with airport-local `yyyy-MM-dd'T'HH:mm` bounds. This is the existing generic proxy path; the dedicated `/board` contract is only proposed/migrated in `docs/AIROAPI_FLIGHT_BOARD.md` (see §9).
- `testConnection`: GET the base URL and treat any response except 401/403 as success.
- HTTP client: 15 s connect/20 s read/15 s write, retry on connection failure,
  8 MB cache at `cacheDir/flight-http`. Requests set `Accept: application/json`
  and a `Airo/2.0 (FOSS; +https://github.com/tuxy/airo)` User-Agent.
- Responses: up to 3 attempts; retry HTTP 429/5xx and network failures with
  700 ms and 1,600 ms delays. Error mapping: 401 Unauthorized, 403 Forbidden,
  404 NotFound, 429 RateLimited, 5xx Server, others Unknown; body is parsed for
  an error message. Empty list body is valid. Parse failures become `Parse`.
- `bestFlight()` filters to entries with both airports and picks the highest
  "completeness" score (departure/arrival airport, coords, scheduled times,
  airline name, number), so stub responses do not win.
- Board DTOs support the AeroDataBox FIDS shape (`departures`/`arrivals`, each with
  `movement`, `number`, `status`, `airline`, `aircraft`, `isCargo`,
  `codeshareStatus`). Board parsing currently ignores `withCancelled` filtering
  in the app (the param is sent).

### 5.3 Mapping (`FlightMapper`)

`FlightMapper.toEntity(dto, directory, now, existing)`:

- Requires departure/arrival airports and usable IATA codes; requires a
  non-blank flight number (falls back to `callSign`). Otherwise returns null
  (half-rows are never stored).
- Airports are enriched from `AirportDirectory` only for missing fields; display
  IATA is used, falling back to ICAO only if IATA is blank. Missing time zone
  defaults to UTC (the API's zone wins when present).
- `scheduledDeparture` is required from departure's UTC or local timestamp
  (local is interpreted in the origin's zone); if arrival is missing it becomes
  departure + 1 hour. Revised/predicted/runway times are parsed for both ends.
  Timestamp parsing accepts ISO instant, offset/zoned date-times, legacy
  `yyyy-MM-dd HH:mmXXXXX`, and handles space-vs-T separators.
- Status is normalised through `FlightStatus.fromApi`: tolerant of
  `Canceled`/`Cancelled`, `canceleduncertain`, `enroute`/`en route`, case and
  spaces.
- Airline name/code fall back to the bundled `AirlineCatalog`; distance uses the
  provider `greatCircleDistance.km`, else `Geo.distanceKm`; if neither, null.
  `mapsInto` later falls back to great-circle distance too.
- Aircraft photo/licence/author fields are mapped; `htmlAttributions.firstOrNull()`
  or `license` becomes the licence. Live position fields are mapped when finite
  (altitude, ground speed, track, report time).
- Existing rows preserve ticket, ticket format, creation time and friend flag;
  `lastRefreshedUtc` is `now`.
- A new row has no ticket, `isFriendOrFamily=false` unless supplied by the add
  call (the repository copies the flag after mapping).

`FlightEntity.toDomain()` reconstructs `Flight`, including a parsed
`BoardingPass` from the stored raw BCBP string (the raw string is the only
persisted ticket data). Times are epoch milliseconds in Room; airport zones
reconstruct local wall time.

### 5.4 Room schema and migrations

`data/local/AiroDatabase.kt`, schema version **4**, exported to
`app/schemas/com.tuxy.airo.data.local.AiroDatabase/1..4.json`. No
`fallbackToDestructiveMigration`; every upgrade path is explicit.

| Version | Change | Migration |
|---|---|---|
| 1 | `flights` (56 columns in v1 schema), `weather_cache` (ICAO primary key) | initial rewrite schema |
| 2 | `wallet_cards` table added | `MIGRATION_1_2`: `CREATE TABLE IF NOT EXISTS wallet_cards (...)` |
| 3 | `wallet_cards.sortOrder` | `MIGRATION_2_3`: `ALTER TABLE wallet_cards ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0`, then backfill order from `createdAtUtc`/`id` |
| 4 | `flights.isFriendOrFamily` | `MIGRATION_3_4`: `ALTER TABLE flights ADD COLUMN isFriendOrFamily INTEGER NOT NULL DEFAULT 0` |

Schema facts:

- `flights` has unique index `(callSign, scheduledDepartureUtc)` (deduplication
  key) and index on `scheduledDepartureUtc`. Ordering is by scheduled departure.
- Flight fields cover airline identity; full origin/destination identity,
  coordinates and time zones; scheduled/revised/predicted/runway times in epoch
  millis; status + status timestamp; terminals/gates/check-in/baggage/runways;
  aircraft model/reg/photo attribution; live lat/lon/altitude/ground speed/track/
  report time; `distanceKm`; `ticketRaw` + `ticketFormat`; created/last-refreshed;
  friend flag.
- Weather fields are a flattened METAR snapshot keyed by ICAO (station, raw,
  temperature/dew point, wind direction/speed, visibility, pressure, flight
  category, clouds, observed/fetched times).
- Wallet row: id, type, title, subtitle, code, format, createdAtUtc, sortOrder.
- `FlightDao`: observe all/by id, suspend getAll/getById, find by
  `(callSign, scheduledDepartureUtc)`, insert IGNORE, insertAll IGNORE, update,
  delete, update ticket, deleteAll, count. `WalletDao.moveCard` recomputes all
  sort orders in a transaction. `WeatherDao` supports get/put/delete-older/clear/
  count.

### 5.5 Repository (`domain/FlightRepository.kt`)

This is the single write path for flight data used by UI, background and import.

- **`observeFlights` / `observeFlight`** map Room flows to domain.
- **`addFlight(rawNumber, date, isFriendOrFamily)`** normalises, ensures the
  airport directory is loaded, calls `api.getFlight` at `date`, picks
  `bestFlight()`, maps with `FlightMapper.toEntity`, rejects duplicate
  `(callSign, scheduledDepartureUtc)`, inserts with friend flag, updates recent
  flights, schedules a reminder (which also schedules friend cleanup if
  applicable), invokes `onFlightsChanged`, and returns `Added(flight)` /
  `Duplicate` / `NoFlight` / `Failure`.
- **`refreshAll()`** gets all rows, config and `now`; refreshes candidates only:
  - `status != Cancelled` (diverted/arrived are not explicitly excluded, but
    the arrival/departure window filters them out after 2 days / horizon),
  - either `effectiveArrival > now`, or a "recently stale" flight with status
    `Departed`, `EnRoute` or `Approaching` whose effective arrival is within the
    last 2 days,
  - `effectiveDeparture < now + 8 days` (`REFRESH_HORIZON_DAYS`, ~8 days).
  Requests are sequential with 450 ms (`REQUEST_SPACING_MS`) between calls for
  entry-level AeroDataBox quotas. Mapping uses `existing` and `mapsInto` in a
  Room transaction. Updated flights are re-scheduled for reminders and changes are
  collected by `detectChange`. `settings.markRefreshed` is called at the end even
  if nothing was updated/when all fail. Failures are isolated per flight and
  counted; a flight with no usable DTO counts as failed. Returns `RefreshSummary`
  with total/updated/failed/skipped/changes.
- **`refreshFlight(id)`** refreshes one flight with the same mapping/merge,
  schedules its reminder, returns `Updated(flight, change?)` / `NoData` /
  `Failure`. It does **not** call `onFlightsChanged` or reschedule the chain.
- **`deleteFlight`** cancels its reminder/notification/friend cleanup, deletes
  the row, invokes `onFlightsChanged`.
- **`updateTicket`** writes `(raw, format.name)`; **`clearAll`** cancels all
  reminders and deletes all flights; both (clear) can trigger
  `onFlightsChanged`.
- **`getAllFlights`**, **`getFlight`**, **`testConnection`** for settings/tests.
- **`mapsInto`** always preserves the existing row id, ticket raw/format,
  creation time and friend flag; distance falls back to great-circle.
- **`detectChange(old, new)`**: returns null when `old.statusUpdatedAt != null`
  and equals `new.statusUpdatedAt` (provider timestamp gate). Otherwise builds
  ordered items: status change if new has a known status and differs; gate,
  terminal, baggage, check-in desk value changes (new blank/`—`/`---` ignored);
  departure time change if ≥5 minutes; arrival time change if ≥10 minutes.
  `FlightChange` carries flight id, call sign, origin/destination IATA and zone
  ids plus the items for grouped notification text.

`onFlightsChanged` is a mutable suspend callback set by `AppContainer` after
construction; the domain layer therefore knows about refresh/live sync. Note
that ordinary refresh paths explicitly schedule reminders and let WorkManager
and the worker perform notification/live/widget work; direct UI refresh only
reschedules the chain via the ViewModel in some paths (see §17).

### 5.6 Refresh policy and landed auto-refresh

`background/RefreshPolicy.plan` is pure and tested. Evaluation order matters:

1. **Awaiting landing** (checked before "no upcoming" and before fixed mode):
   flights with status `Departed`/`EnRoute`/`Approaching` whose effective
   arrival is at or before `now` but after `now - 2 days` force a **15-minute**
   check (`ActiveFlight`). This is the "landed auto-refresh": the app keeps
   checking after scheduled/estimated arrival until the provider returns a
   terminal state, because landing/runway times are what remove the live update
   and finalize the journey. This applies even in Fixed mode.
2. **No upcoming flights** → delay `null` (chain cancelled; zero background work).
3. **Fixed mode** → user interval, clamped 1–168 h (default 12 h; settings slider
   offers 1–48 h), reason `FixedInterval`.
4. **Adaptive mode while an upcoming flight is airborne** → 30 min.
5. **Adaptive mode otherwise** based on the nearest upcoming departure:
   ≤1 h → 15 min; ≤6 h → 30 min; ≤24 h → 2 h; ≤72 h → 4 h; ≤7 days → 8 h;
   otherwise 24 h. Reasons: `DepartureWithinHour`, `DepartureToday`,
   `DepartureThisWeek`, `DepartureLater`.

`upcoming` excludes cancelled flights; `awaitingLanding` does not explicitly
exclude cancelled, but the status set does.

`RefreshScheduler` owns a **single unique one-time chain**:

- `reschedule()`: computes a plan from settings + all flights; if no delay,
  `cancelUniqueWork` and mark status `paused`; else enqueues
  `OneTimeWorkRequest<FlightRefreshWorker>` with `ExistingWorkPolicy.REPLACE`
  (safe outside the worker), constraints `NETWORK_CONNECTED`,
  `BATTERY_NOT_LOW`, `STORAGE_NOT_LOW`, exponential backoff (30 min), tag
  `flight-refresh`, unique name `airo-refresh-chain`. It records next-refresh
  epoch (`nextRefresh`) and worker reason (`workerStatus`).
- `rescheduleFromWorker()`: computes the next plan **inside** the worker and uses
  `APPEND_OR_REPLACE` (using `REPLACE` there would cancel the running request).
  The appended request is built by `buildRequest`, so it again carries all three
  constraints (network, battery not low, storage not low).
- `refreshNow()`: unique one-time `FlightRefreshWorker` with `KEY_FORCE=true`,
  unique name `airo-refresh-now`, network+battery constraints, no storage
  constraint, no backoff.
- `cancelAll()` cancels both unique names.

`FlightRefreshWorker`:

- If not forced and the last refresh is <5 minutes old, it only appends the next
  chain link and succeeds.
- Runs `repository.refreshAll()`; if `summary.changes` non-empty, calls
  `FlightNotifications.notifyChanges`; calls `syncLiveFlights`; calls
  `AiroWidgets.updateAll`; determines retry if there were failures and zero
  updates.
- `finally` reschedules the next link unless retrying. On an unexpected
  exception it returns `Result.retry()` (with the chain reschedule deferred to
  the retry's success path).
- WorkManager persists the chain across process death/reboots. The app launch
  intentionally does **not** re-arm/replace the chain; `AiroApp` only creates
  channels, updates widgets, and cleans expired friend flights. The next chain
  link is appended by the worker, or `reschedule()` is called by
  settings/data changes.

`MaintenanceWorker` runs from `BootReceiver` on `BOOT_COMPLETED`,
`MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`. It reschedules reminders
for upcoming flights (or cancels reminders if alerts are off), always schedules
friend flights (cleanup + reminder if alerts are on), calls
`refreshScheduler.reschedule()`, and if there has been no refresh in >6 h (or
never), enqueues `refreshNow(45 s)`.

Diagnostics surfaces `lastRefresh`, `nextRefresh` and a human-readable
`workerStatus` in Settings; statuses include paused, in-flight, departs-soon,
departure-today/this-week/later, fixed interval, idle.

### 5.7 Friend/family flights and cleanup

- Added via the date step switch; `AddFlightViewModel.add` passes
  `isFriendOrFamily`; repository inserts with that flag. Existing flags are
  preserved on refresh and backup.
- Shown with an "Friend or family" `InfoChip` on cards, hero, details and add
  history.
- **Excluded** from `TravelStatsCalculator` (`eligible` filters friend flights)
  and from the Journey map (`StatsScreen` filters them). They still refresh, can
  have reminders, still appear in Flights, contribute to the session refresh
  horizon, and participate in change alerts.
- Cleanup: when scheduling a friend flight, `ReminderScheduler.schedule` also
  enqueues a unique `FriendFlightCleanupWorker` at `effectiveArrival + 2 h`
  (unique name `airo-friend-cleanup-$id`, tag `airo-reminders`).
  `FlightRepository.cleanupExpiredFriendFlights` deletes friend flights whose
  arrival + 2 h has passed (cancelling alarm, reminder worker, notifications via
  `cancelFlightFromCleanup`), then re-arms cleanup for remaining friend flights
  whose arrival moved. It invokes `onFlightsChanged` if anything was deleted.
- Cleanup is also run at every app start (`AiroApp` IO coroutine) and friend
  cleanup is re-armed by `MaintenanceWorker`; `deleteFlight` cancels the
  per-flight cleanup work. Successful cleanup triggers widget/chain/live sync via
  the callback; the cleanup worker itself also calls `AiroWidgets.updateAll`.
- A friend flight is not otherwise special-cased in the list or notifications;
  "friend or family" is an exclusion flag for personal statistics, not a
  separate flight type.

### 5.8 Weather pipeline (used by details)

`WeatherRepository.get(icao)` returns cached Room METAR if fetched <25 minutes
ago; otherwise fetches
`https://aviationweather.gov/api/data/metar?ids={icao}&format=json&hours=2`
(no API key), parses with `org.json`, stores the snapshot, and deletes cache
entries older than 2 days. On network failure it returns the stale cache rather
than nothing. The details VM only requests weather when the flight is within 30 h
of departure, 12 h of arrival, or currently airborne; otherwise it clears the
weather state. The UI shows origin/destination cards and a detail dialog with
dew point, pressure, clouds, observation time and raw METAR. This is current
conditions, not a forecast. The fetch uses origin ICAO (falling back to IATA)
when ≥3 characters.

### 5.9 Backup, legacy import, calendar

- **JSON backup** (`BackupManager`): `BackupFile(schema=2, app="Airo",
  exportedAt, flights: List<FlightEntity>)` via Moshi; 24 MB cap. Export
  optionally blanks `ticketRaw`/`ticketFormat` unless "include tickets" is on.
  Import supports merge and replace; replace cancels reminders then deletes all
  rows in a transaction. Rows are inserted with id=0 (unique index resolves
  duplicates); only friend flights are re-scheduled inside the manager, while
  `SettingsViewModel.importBackup` then reschedules all reminders and the refresh
  chain. Wallet cards, weather, and settings are **not** included. The schema
  field is still 2 although `FlightEntity` gained `isFriendOrFamily`; Moshi's
  default handles older files. The import checks for a newer schema (>2) and
  rejects empty files.
- **Legacy import** (`LegacyImporter`): reads the old app's
  `databases/flight_database` (`flight_table`, column names such as `callSign`,
  `from`, `to`, `scheduledDepartDate`, etc.) through a plain read-only
  `SQLiteDatabase` cursor, after copying the DB plus `-wal`/`-shm` into a cache
  snapshot. It tolerates missing columns, validates coordinates (rejects 1,1
  sentinel and out-of-range), maps coordinates/name/city from the airport
  directory, maps boarding-pass data and sets **`ticketFormat = Aztec`**
  unconditionally, and inserts via the DAO. The old ticket raw string is
  preserved. There is an `importFromUri(uri)` method for user-picked `.db` files
  but **no current UI wiring**; Settings only offers `importFromAppDatabase()`.
  The feature was not validated against a real Airo 1 device database.
- **Calendar/ICS**: `CalendarSync.add` opens the system calendar insert screen
  directly (`ACTION_INSERT`, effective times, origin zone, title/location/
  description). `IcsExporter` builds standards-compliant `.ics` with CRLF, UTC
  DTSTART/DTEND, UID `airo-{id}-{scheduledEpoch}@tuxy.stream`, escaped text, and
  can export to a URI or share a file through FileProvider (`shared` cache path);
  it also builds a plain-text itinerary from local times, terminal/gate and
  status. The details top-bar menu offers Share itinerary, Copy itinerary and
  Add to calendar; Settings can export all flights to `.ics`. Tickets are not
  included in `.ics`.

---

## 6. Notifications

`background/FlightNotifications.kt`, `ReminderScheduler.kt`,
`Workers.kt`, `AiroApp.kt`, `MainActivity.kt`, `feature/settings/SettingsScreen.kt`.

### 6.1 Channels and notification IDs

| Channel | Importance | Created | Notes |
|---|---|---|---|
| `airo_flight_alerts` ("Flight alerts") | HIGH, vibration | always (`ensureChannels` in Application and before posts) | departure reminders |
| `airo_flight_changes` ("Flight changes") | DEFAULT | always | grouped status/gate/terminal/time changes |
| `airo_live_flight_v2` ("Live flight") | DEFAULT, no sound/vibration/badge | only API 36+ (`BAKLAVA`) | Android 16 promoted ongoing progress |

Legacy `airo_live_flight` channel IDs are also cancelled by the live sync.
Notification IDs are computed from flight IDs:

- reminder: `10_000 + flightId`
- change: `20_000 + flightId`
- live: `30_000 + flightId`
- change summary: `1_000_000`
- group: `airo_changes`

All `post` calls check `POST_NOTIFICATIONS` on API 33+ and silently skip if not
granted. Content PendingIntents target `MainActivity` and carry
`EXTRA_FLIGHT_ID` (except a summary). `baseBuilder` uses a private visibility,
`onlyAlertOnce`, the notification icon and the splash-sun colour.

### 6.2 Departure reminders

`ReminderScheduler.schedule(flight)`:

- If friend/family, schedules cleanup (independent of alert setting).
- Does nothing (cancels the reminder) if alerts are disabled, id is 0, departure
  is not in the future, or the trigger time (`departure - leadHours`) is already
  in the past. **There is no immediate reminder for a flight added inside the
  lead window**; the in-app "Next up" card covers that per the code comment.
- Alerts are enabled by default; `leadHours` default 6, persisted range 1–72;
  the Settings chips offer 1, 2, 4, 6, 12, 24, 48 h (the UI chip descriptions/the
  FEATURES doc say "1–48 h", the repository accepts 72).
- Schedules one `AlarmManager.RTC_WAKEUP` alarm per flight with
  `setExactAndAllowWhileIdle` when exact alarms are allowed (pre-Android 12 or
  `canScheduleExactAlarms` true), otherwise `setAndAllowWhileIdle`. If
  scheduling throws or no AlarmManager exists, it enqueues a unique
  `ReminderNotificationWorker` (name `airo-reminder-$id`) with the title/body.
- The alarm PendingIntent targets the non-exported `ReminderReceiver`
  (`com.tuxy.airo.action.FLIGHT_REMINDER`, request code = flight id). The
  receiver calls `notifyReminder`, a high-importance BigText status notification.
- Title/body currently use `notification_reminder_simple`:
  "Departs in %1$d h: %2$s to %3$s". The legacy title strings are unused.
- `cancelReminder` cancels the alarm, the reminder worker and the notification;
  `cancel` also cancels the friend cleanup unique work and all three notification
  categories.
- `MaintenanceWorker` rebuilds alarms after boot/time changes; `BootReceiver`
  triggers it via a unique `airo-maintenance` WorkManager request.
- Exact alarms are used **only** for the user-visible departure reminder. The
  refresh chain never uses exact alarms; there is no foreground service or
  wake lock.

### 6.3 Change notifications

`FlightRepository.detectChange` creates structured items only for changes the
user cares about. `FlightNotifications.notifyChanges` then:

- returns immediately if `changeAlerts` is off or (if enabled) local time is
  inside quiet hours (`quietStartHour` inclusive to `quietEndHour` exclusive,
  wrap-around supported). Quiet hours do **not** suppress reminders.
- For each flight, narrates the items with `ChangeNarrator` in the configured
  12/24 h format and zones, builds a BigText notification in the changes channel
  titled `"%s from %s to %s has been updated"`, groups them under `airo_changes`,
  and posts per-flight with the change ID.
- When more than one flight changed, also posts a `CHANGE_SUMMARY_ID` group
  summary with an InboxStyle list and a "N flights changed" line; when exactly
  one changed, it cancels any old summary.
- Change detection skips everything when the provider's `statusUpdatedAt` is
  identical to the old one, treats a status change only if the new status is
  known, ignores clearing values, and uses thresholds of 5 minutes (departure)
  and 10 minutes (arrival). Time changes are reported in the local zone of the
  relevant airport.
- **Only `FlightRefreshWorker` calls `notifyChanges`.** Manual refresh in
  Flights/Details computes `changes` but does not post notifications (see §17).
- Quiet hours are disabled by default (`quietHoursEnabled=false`) and the
  Settings UI only toggles them at the code's fixed 22:00–07:00 range; the range
  is not editable, although `SettingsRepository.setQuietHours` accepts hours.

### 6.4 Android 16 live updates

`FlightNotifications.syncLiveFlights(context, flights, now)` is a no-op below
API 36 and returns early if `canPostPromotedNotifications()` is false. On API 36+:

1. It cancels every active notification on `airo_live_flight_v2` or the legacy
   live channel, then reposts qualifying flights.
2. A flight qualifies when it is explicitly airborne (status `Departed`,
   `EnRoute`, `Approaching`, or has a non-null live position), its derived phase
   is `EnRoute`, `Landing` or `Departed`, arrival is still in the future, and
   departure is not more than 15 minutes in the future. This lets the live card
   appear around/after departure but not for flights merely scheduled soon.
3. It builds a `NotificationCompat.Builder` on `airo_live_flight_v2` with:
   - title `LiveUpdateText.title` = `"SQ 318: SIN to LHR"`,
   - body `"Lands HH:mm: {remaining} remaining"`, with landing time in the
     destination zone and remaining time from `LiveUpdateText.chipText`,
   - `setWhen(arrival)` + `setShowWhen(true)`,
   - `NotificationCompat.ProgressStyle` progress percentage (elapsed / total,
     clamped), styled by progress, not indeterminate,
   - `setOngoing(true)`, `setOnlyAlertOnce(true)`,
   - `setShortCriticalText(chipText)` (the status-chip text: `45m`, `1h 53m`, or
     "Landing" at/past arrival),
   - `setRequestPromotedOngoing(true)`, category `PROGRESS`, and a PendingIntent
     deep-linking to the flight.
4. `LiveUpdateText` is a pure, separately tested formatting object
   (`LiveUpdateTextTest`).

Triggers for `syncLiveFlights`: app launch (`MainActivity`), POST_NOTIFICATIONS
grant, repository `onFlightsChanged`, `FlightRefreshWorker` after each refresh,
and `MainActivity`'s permission callback. There is no minute-by-minute ticker;
accuracy follows the refresh cadence (15 min while awaiting landing, 30 min
airborne) and app/worker events. On landing/deletion the next sync removes the
notification. The manifest declares both `POST_NOTIFICATIONS` and
`POST_PROMOTED_NOTIFICATIONS`.

### 6.5 Permission flow and settings affordances

- `MainActivity.onCreate`: on API 33+, if `POST_NOTIFICATIONS` is not granted, it
  launches the system permission request immediately. On grant, it calls
  `syncLiveFlights`. This happens on every launch until granted.
- Settings → Notifications shows a warning row when notifications are denied. It
  offers "Allow" via the permission launcher; if the app thinks permission is
  permanently denied (asked before and `shouldShowRequestPermissionRationale`
  false), it opens the system `ACTION_APP_NOTIFICATION_SETTINGS` screen.
- Settings also shows an exact-alarm warning with an
  `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` button when API 31+ and exact alarms are
  not allowed. State is refreshed on resume. Battery optimization state is
  checked on resume and offers `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; a
  note explains that Airo never uses a foreground service/wake lock. `SCHEDULE_EXACT_ALARM`
  and `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` are declared.
- `POST_NOTIFICATIONS` is requested before any explanation UI; Settings is the
  recovery path after denial. Quiet-hours time-of-day is not editable in UI.

---

## 7. Widget layer

Three classic `AppWidgetProvider`s use XML `RemoteViews`, not Glance. All are
declared `exported=true` with `APPWIDGET_UPDATE` and have
`updatePeriodMillis="0"`; each info XML is 4×2 cells, min 250×110 dp, resizable
horizontally/vertically, home-screen category.

- **`FlightWidgetProvider` (`widget_flight.xml`)** — one "next flight" card:
  - picks the upcoming flight with earliest `effectiveDeparture`, else the most
    recent flight by effective departure; if none, shows "NEXT FLIGHT" + "—" +
    "Add a flight to see it here."
  - shows title "NEXT FLIGHT", route `ORIGIN → DEST`, detail
    `callsign · departure time · status label`, and a horizontal progress bar
    (`flight.progress(now)`; hidden when empty). Click opens Flights (tab 0) and
    passes `flight_id`.
- **`JourneyWidgetProvider` (`widget_journey.xml`)** — all-time totals from
  `TravelStatsCalculator.calculate(allFlights)`: flights count, distance km,
  countries and airports. Click opens Journey (tab 1).
- **`WalletWidgetProvider` (`widget_wallet.xml`)** — first card by sort order:
  title, card count and a **masked** code (last 4 chars, or bullets). Empty state
  "No cards yet". Click opens Wallet (tab 2). It does not reveal full codes even
  if wallet lock is on.

`AiroWidgets.updateAll(context)` launches an internal `SupervisorJob +
Dispatchers.IO` coroutine and updates all three providers. It is called from:

- `AiroApp.onCreate` (every app process launch),
- `FlightRefreshWorker` after a refresh,
- `FriendFlightCleanupWorker` after cleanup,
- each provider's `onUpdate` (widget added/system request).

Widgets do **not** update on manual refresh, ticket change, or on a timer; since
`updatePeriodMillis=0` there is no system periodic refresh. Layouts use a fixed
dark palette (`widget_background` and hard-coded hex colors), English labels, and
a hard-coded 12-hour time in the flight widget. The flight widget
`PendingIntent` request code is the tab index (`0`), which is distinct from others
in that updater; widget click extras are the same `root_tab`/`flight_id` contract
as notifications.

Known limitations are captured in §17 (static content, no per-user 24-hour
setting, no periodic tick, English-only, last-4 exposure on home screen).

---

## 8. Wallet

A local-only barcode wallet for loyalty cards, memberships and any other code.

- **Model:** `WalletCard(id, type=Loyalty|Membership|Other, title, subtitle, code,
  format=QrCode|Code128|Aztec|Pdf417|DataMatrix|Unknown, createdAtUtc, sortOrder)`.
  `WalletEntity` mirrors the v3/v4 Room table; `WalletRepository` maps and adds
  with `sortOrder = max+1`, deletes, counts and delegates moves to
  `WalletDao.moveCard` (transactional reindex).
- **UI (`WalletScreen`, root tab):**
  - Header is a normal `AiroTopBar` ("Wallet", card count) or, during selection,
    a multi-select bar with move-up, move-down (only when exactly one selected and
    in range), delete and clear. Long-press enters multi-select; selected cards
    get a primary border and check mark. Selection is plain `remember`.
  - `VerticalPager` "short-stack" carousel: page height = card height + 16 dp,
    card width capped at 420 dp, height = width / 1.55, only adjacent area
    visible; focused card is full scale/opacity, neighbours shrink by 5.5% and
    fade by 45%; top and bottom 80/130 dp gradients fade the stack into bars.
    `beyondViewportPageCount=1`. Focused-card ID is saveable and preserved when
    cards change/reorder; list changes scroll to the preserved card.
  - Cards are gradient tonal surfaces per type (loyalty: primary→tertiary;
    membership: secondary→primary; other: surface container), type label, format
    label, title, sanitized subtitle (numeric-only `·` segments removed), and a
    **masked code** (`•••• last4`). The barcode preview is shown only when
    `requireAuth` is false; otherwise a lock icon is shown. "Tap to show" hint.
  - `WalletCardDialog` (after tap and optional auth) shows the barcode at full
    size (Code128 gets 150 dp height, others 230 dp), the plaintext code in
    monospace, Copy, Delete with confirmation. The dialog is not `FLAG_SECURE`;
    the barcode is rendered locally by `WalletBarcode` with ZXing on
    `Dispatchers.Default` (square formats 640×640, linear 900×360), white
    background. `WalletBarcode` is also used for previews.
  - `WalletAddDialog` is a full-size centered Dialog (not a bottom sheet): type
    segmented control, "Scan barcode" (ZXing all formats), name/program field,
    multiline barcode content field, auto-detected format label, an Advanced
    expander with format chips, Save (enabled when name+code nonblank). The
    supplied `subtitle` is currently saved as empty (the field/API remains).
    Scanned format wins if known, else inference; manual typing re-infers until
    the user picks a format manually.
  - `inferFormat`: URLs/newlines/>80 chars → QR; ≤48 chars all digits/`- `/space
    → Code128; otherwise >24 chars → QR else Code128.
- **Privacy / lock:** `Settings.walletBiometricLock` (default false) is toggled
  in Settings only after the device's secure keyguard confirms. Wallet cards are
  always masked in the carousel/preview; opening a card goes through
  `KeyguardManager.createConfirmDeviceCredentialIntent` (title/body strings) when
  the device is secure. Despite the "biometric" naming, this is **device
  credential** confirmation, not a BiometricPrompt flow. If the device has no
  secure lock, Settings refuses to enable wallet lock and Wallet opens without
  auth if the flag is true. Codes are stored plaintext in Room; the activity
  window is not made secure for wallet cards.
- **Widget:** see §7; first card title + count + masked last 4.
- **Backup/legacy:** wallet cards are not in JSON backup and not imported from
  Airo 1; no cloud storage.
- **Empty state:** "Your wallet is empty" with an explanatory body; no account.
- **Persistence:** Room v3 adds `sortOrder`; v2 adds the table. Sort order
  survives reorder and is recomputed transactionally. The `wallet` tab's data
  flow is `WalletViewModel.cards` (`WhileSubscribed`).

Known gaps: no backup/export of wallet, no screenshot protection, no encryption,
no expiry/notes/photo, no subtitle entry in the add dialog, `WalletStackPeek` is
unused code, and labels in the type/format chooser are hard-coded English.

---

## 9. Flight board and delay index

### 9.1 Entry and layout

The board opens from the **Flight details card** (`FlightBoardCard` in details),
not from a menu. It is hosted in the Flights tab's scaffold extra pane (and
survives recomposition as described in §4). `FlightBoardScreen`:

- Header: top bar "Airport board" with a back arrow and a `StatusPill("Preview",
  Info)`. No airport search is exposed (strings and VM `setCode` exist).
- Two primary axis segments: the flight's origin and destination airports.
- Two secondary segments: Departures and Arrivals.
- A `HorizontalPager` with 4 pages = (origin, destination) × (departures,
  arrivals), `beyondViewportPageCount=1`. Both segment controls animate the pager;
  swiping the pager updates the current page, and the controls rederive
  `primary = page/2`, `secondary = page%2`. So two airports × two directions are
  live on one surface.
- Each page has its own `FlightBoardViewModel`, created with a custom
  `ViewModelStoreOwner` (`boardOwner`) keyed `board-$airport-$direction`; the
  owner is cleared when the board screen leaves composition. Initial airport
  code/destination come from the flight details, each uppercased/truncated to 3
  characters; blank fallbacks are `SIN`/original.
- Page header: airport code · city (from directory), local window `HH:mm – HH:mm`
  derived from the board result (or now), delay-index badge, refresh button.
  Column headers TIME, FLIGHT, STATUS; rows show local time (scheduled struck
  through and revised in primary colour, or scheduled alone), flight number +
  airline, counterpart airport/city, and a status pill. `BoardRow` maps the
  status to tones. A "Preview · AeroDataBox airport FIDS…" footnote is always at
  the end.
- Empty, loading and error states are centered; error has a Retry button. Error
  messages are VM-local English strings keyed by `FailureKind`.

### 9.2 Request and mapping

- `FlightBoardViewModel.load()` uses `AirportDirectory.ensureLoaded` and
  `find(code)`; requires a 3-letter known airport. Window = **now to now + 6 h in
  the airport's zone**; local bounds are formatted `yyyy-MM-dd'T'HH:mm` and sent
  alongside instants. `windowHours` exists in state and `setWindow(hours)` can
  reload for 12 h, but **no UI calls it**; current UI is always 6 h despite
  strings `board_next_6h`/`board_next_12h` and older docs saying 6 or 12.
- It calls `FlightApi.getBoard` for one airport/direction at a time. A four-page
  view can therefore issue up to four independent FIDS requests. There is no
  client cache beyond the HTTP cache; each page loads on VM creation and reloads
  on direction/window changes.
- `BoardMapper.toDomain`:
  - uses the direction-appropriate list, filters `codeshareStatus ==
    "IsCodeshared"` (same metal duplication), requires movement+airport;
  - prefers the offset-bearing local scheduled timestamp, falls back to UTC;
    drops rows scheduled more than 2 h before the window start (stale provider
    rows);
  - parses revised time; ignores revisions with absolute delta >6 h as data
    artefacts, retaining both `revisedAt=null` and `ignoredRevisedAt` for the
    grey secondary display; sorts by scheduled time;
  - maps terminal/gate/check-in/aircraft/cargo/codeshare into `BoardFlight`
    (terminal/gate/check-in are in the model but not currently rendered in
    `BoardRow`; cargo/codeshare flags are mapped but not used by the UI).
- No board data is stored in Room. The page shows only current in-memory state.
  The loaded window/direction is not persisted across process death; the
  extra-pane route/IDs (not the board's scroll/data state) are the saveable part.

### 9.3 Delay index

`core/model/AirportDelayIndex.kt` is pure and unit-tested. For the **current
page's flights**:

- Only flights with `scheduledAt` contribute. A missing revision counts as 0
  delay; an early revision is clamped to 0; otherwise delay = positive minutes
  between scheduled and revised.
- `score = round(averageDelayMinutes / 3.0).coerceIn(0, 10)`; thresholds:
  `≤3 → Low`, `≤6 → Moderate`, `>6 → High`. `DELAY_THRESHOLD_MINUTES = 5` counts
  a flight as delayed for the detail line; `assessedFlights`,
  `delayedFlights`, `averageDelayMinutes` are surfaced.
- `DelayIndexBadge` shows "Delay index N/10", the level word with tonal
  container, and "Avg +N min · X of Y delayed" or "On schedule · X of Y
  delayed". Null/hasData false when no scheduled flights. This is a
  single-board/single-window heuristic, not an official airport metric or
  historical average.

The board's "Preview" status is historical: `docs/AIROAPI_FLIGHT_BOARD.md`
state is that `/board` and `/board/{iata}` are implemented server-side with
`SHORT_CACHE` (default 900 s) and that `/flights/Airports/*path` is now cached;
the app still uses the generic FIDS route and still labels itself Preview. The
contract/migration steps are in that document. This is the main board follow-up.

---

## 10. Journey stats and design

### 10.1 Computation

`TravelStatsCalculator.calculate(allFlights, now, year)` in
`core/model/TravelStats.kt`:

- "Flown" eligibility excludes not-yet-arrived flights, cancelled flights and
  `isFriendOrFamily`; diverted flights are not explicitly excluded (they may be
  `isFlown` depending on times/status), `isFlown` itself returns false for
  cancelled only.
- Year selection filters by origin-local departure date year. `byYear` is built
  from all eligible flights; `byMonth` is 12 zero-filled months for a selected
  year (empty when all-time).
- Totals: flights, distance (provider distance if >0 else great-circle),
  duration (effective duration), CO₂e (cabin from boarding pass, else economy),
  unique airports/countries/airlines, top 5 airlines/airports/routes,
  longest flight, domestic vs international counts, busiest year/month.
- `TravelStats` also exposes averages (flight duration, distance, CO₂ per
  flight), `mostFlownRoute/Airline`. Note that `byMonth`, top routes/airports/
  airlines, domestic/international and busiest-month values are computed but the
  **current Journey UI does not render all of them** (see §10.2).

### 10.2 Current UI

`StatsScreen` is the Journey tab. Layout (scrollable `LazyColumn`):

1. `AiroTopBar` "Travel stats" / "Flights you have flown."
2. A `FlowRow` of year `FilterChip`s: All time + each year from `byYear`.
3. If stats are empty: centered EmptyState ("Your journey starts here").
4. Otherwise, in order:
   - **Journey map** card (300 dp) only when there are qualifying flights:
     `flights.filter { !isUpcoming && !isFriendOrFamily && year matches &&
     hasCoordinates }`. This is the all-flights route map (see §11).
   - **JourneySummaryCard**: a big primary→tertiary gradient "passport" card
     (36 dp corners) with a flight icon, "FLIGHTS FLOWN", year/all-time pill,
     huge flight count, distance and time in air, a divider, then
     countries/airports/airlines counts. It uses `onPrimary` ink and white-alpha
     details; no watermark/background drawings.
   - **JourneyNumbersSection** — "By the numbers": a custom `Layout` bento of
     five ticket-cornered cards (28/28/8/28 dp corner mix): average flight,
     busiest year (with a 7-bar sparkline of yearly flight counts), average
     distance, total CO₂e, longest flight. The first four rest as two half rows;
     the last (longest flight) closes at full width. Tapping a card expands it to
     full width at the top, moves the others beneath in pairs, grows its shape to
     extraLarge, shows detail rows, rotates the chevron and uses a springy
     `animateBounds` (low-bouncy, medium-low stiffness) around a `LookaheadScope`
     `Layout`; only one card can be open. Expanded state is
     `rememberSaveable(stats.selectedYear)`.
   - Carbon footnote: "Estimates use great-circle distance for economy travel.
     They are indicative, not a carbon offset calculation." (the total CO₂e uses
     the flight's actual cabin when a boarding pass exists; the note says
     economy, a simplification).
- No timeline charts, top lists, month chart, domestic/international split, or
  highlights are currently displayed; those strings/fields (`stats_timeline`,
  `stats_highlights`, etc.) are remnants.
- The year filter affects the map, summary, numbers and (via calculator) values.
- Design rationale: "not a leaderboard": large count/distance as identity, then
  quiet proportional data; CO₂ note always visible; no account/cloud.

Previews: `feature/stats/JourneyPreviews.kt` creates a fixed 42-flight sample
`TravelStats` and previews `JourneySummaryCard` and `JourneyNumbersSection` with
`PreviewLightDark`/`PreviewScreenSizes`/custom dimensions. Rendered evidence is
in `docs/screenshots/preview-summary.png`, `preview-numbers.png`,
`journey-*.png`, and `journey-carousel*.png`.

---

## 11. Maps and map lifecycle

MapLibre Native 13.6.0, bundled light/dark style JSONs (palette-modified
OpenFreeMap derivatives) in assets, fallback remote OpenFreeMap styles if the
asset is unavailable. No Google Maps, no location permission (MapLibre's
location/Wi-Fi permissions are removed with manifest `tools:node`), no live
traffic or crowd data. Both maps use `MapView` through Compose `AndroidView`,
observe the host lifecycle for start/resume/pause/stop, and disable gestures and
attribution/logo UI settings. The map UI is static in the current build.

### 11.1 Flight details route map (`ui/components/FlightRouteMap.kt`)

- Shown in the details vertical scroll only when `flight.hasCoordinates`, inside
  a fixed-height (230 dp) card. It is a **static** map: no pan/zoom/tilt/rotate,
  no clicks.
- **Shared MapView:** `private object SharedFlightMap { view, map, styleKey, ready }`
  keeps one MapView/MapLibreMap across detail pane navigation and flight
  switches. In the `AndroidView` factory, if the shared view's context is the
  same it is reused; if the context differs, the old view is paused/stopped/
  destroyed and a new one is created. It is only destroyed when a different
  context creates a map, not on details disposal. This keeps the map from
  rebuilding/loading tiles each time the user switches flights and was the fix
  for the details map being recreated. It also means the shared view retains the
  context until another map is created or the process dies.
- **Style loading:** a style JSON is read per dark/light choice. The first load
  calls `setStyle(Style.Builder().fromJson(json))`; a style-loaded callback sets
  `ready` and draws. `styleKey` caches the ready style across flight changes;
  `LaunchedEffect(dark, styleJson)` switches style only when the key changes. If
  no asset style, it uses the OpenFreeMap dark/positron styles.
- **Drawing:** `drawRoute` clears annotations, computes a great-circle polyline
  with 64 segments and antimeridian unwrapping (`lon` adjusted to stay within
  ±180 of the previous point), draws it in amber (`#FF8A5A`), adds origin and
  destination markers using `ic_map_origin` (both ends are the same amber
  marker now; separate origin/destination/aircraft drawables exist but are not
  used here), and fits camera bounds with 90/120 dp padding. It is redrawn on
  `styleReady`, `flight.id` and `flight.lastRefreshedAt`. The aircraft live
  marker was **removed**; live positions are still fetched/stored but no longer
  drawn.
- **Scroll/focus guard:** `mapBringIntoViewResponder` swallows
  `bringChildIntoView` and the map is made non-focusable/clickable/non-
  long-clickable with `FOCUS_BLOCK_DESCENDANTS`. This prevents the MapLibre view
  from asking the parent scroll to scroll to it when the pane opens. The map's
  `AndroidView` uses that responder.
- **Lifecycle:** a `LifecycleEventObserver` calls `onStart/onResume/onPause/onStop`
  on the MapView according to host events; a `LaunchedEffect` starts/resumes when
  the view first appears. `onRelease` clears local references but not the shared
  MapView. There is no `FLAG_SECURE` on maps.

### 11.2 Journey map (`ui/components/JourneyMap.kt`)

- Own MapView per composition (not shared); disposed in `onRelease` with
  `onStop/onDestroy`. Same lifecycle observer and style selection logic as the
  route map, plus `appliedDark` to avoid redundant style switches.
- Draws every supplied flight (already filtered by the caller): each route a
  great-circle polyline in a 4-colour rotating palette (amber, ocean, dusk,
  sand), amber markers at all airports, camera fit to all points. Redraws when
  `flights` or dark theme changes. `drawJourney` clears annotations first.
- **Static:** all gesture settings are disabled (scroll/zoom/double-tap/tilt/
  rotate) despite the comment calling it an "interactive journey map" and the
  README/FEATURES saying pan/zoom. The changelog explicitly says the journey map
  is intentionally static so root pager swiping is reliable. Attribution UI is
  disabled (`isAttributionEnabled=false`, logo off); the details footer lists
  map sources, and the Journey screen does not show an inline attribution.
- Selection: `StatsScreen` filters to flown, non-friend, selected year,
  coordinates before passing to the map; the map never shows upcoming flights.

### 11.3 Map gaps

- No live aircraft marker/live position display anywhere in the current UI
  even though fields are still fetched, mapped and stored; the live update uses
  live data only to decide whether to post. The README's "live aircraft marker"
  claim is stale.
- Attribution is hidden in the MapLibre UI; NOTICE/DESIGN's "attribution remains
  visible on every map" claim is stale (only the details footer and Settings →
  About list data sources; the Journey map has no local attribution).
- Route map's shared static MapView retention is a deliberate trade-off but
  worth revisiting for Activity lifecycle/leaks.
- No map labels/marker titles visible; no route layer styling beyond a single
  polyline; no dark/light mismatch handling when settings change while the map
  is off-screen (style is keyed by luminance at composition).

---

## 12. Theming / Material 3 Expressive

- **Theme:** `AiroTheme` (`ui/theme/Theme.kt`) uses
  `MaterialExpressiveTheme(colorScheme, motionScheme = MotionScheme.expressive(),
  shapes = AiroShapes, typography = AiroTypography)`. It is called once at the
  root and recomposes on settings changes.
- **Colour:** authored **Horizon** palette in `Color.kt`, built into explicit
  light/dark Material 3 schemes (primary ocean, secondary sand, tertiary dusk,
  cool neutrals, error red). Default dynamic colour is **off**; on Android 12+,
  "dynamic colour" opt-in switches to `dynamicLight/DarkColorScheme(context)`.
  "AMOLED/true black" is a separate opt-in that remaps
  background/surface/containers in dark mode via `ColorScheme.amoled()`. Settings
  expose theme System/Light/Dark, dynamic colour (API 31+), AMOLED, 24-hour
  clock, Celsius/Fahrenheit; date order exists in the repository/VM but has no
  current Settings UI.
- **Type:** Manrope 400–800 bundled as static font files for display, headlines,
  titles and airport codes; body/labels use the system font. Display sizes are
  intentionally larger than Material defaults (displayLarge 54 sp, displayMedium
  44 sp, displaySmall 36 sp). `Typography.tabularTime` adds `tnum` for ticking
  times; `airportCode` is ExtraBold. This keeps long text native and respects
  system font scale.
- **Shapes:** extraSmall 8 dp, small 12, medium 20, large 28, extraLarge 36 dp.
  Cards use large (28) and a 1 dp outline at 45% instead of elevation; hero
  surfaces use 36.
- **Edition/motion:** Compose Material 3 1.5 expressive motion. Visible expressive
  pieces: animated `SegmentedTabs` indicator, spring/animateBounds in Journey
  bento, `AnimatedContent` for add steps, `AnimatedPane` for scaffold panes,
  `AnimatedVisibility` for rail FAB and compact FAB, animated progress line,
  vertical wallet scale/fade, ticket-corner spotlight shapes. No long decorative
  animations. No custom `motion` package (removed in the rewrite); there are
  `AiroComponents` helpers and platform Compose animations.
- **Edge-to-edge:** `MainActivity.enableEdgeToEdge()`; `Theme` uses
  `WindowCompat.getInsetsController` in a `SideEffect` to set light/dark status
  and navigation icon appearance from the in-app `darkTheme` (not only system
  bars). XML `Theme.Airo` uses a Material no-action-bar base with transparent
  bars and splash background; Compose draws content behind bars. Barcode scanner
  CaptureActivity has its own `Theme.Airo.Capture` (fullscreen) override.
- **Components:** `AiroCard` (clickable/long-clickable, 1 dp border, tonal
  elevation 1), `AiroTopBar`, `StatusPill` (text + dot), `PhasePill`,
  `SegmentedTabs`, `AirlineMark` (runtime logo with letter fallback),
  `InfoChip`, `FlightProgressLine`, `EmptyState`, `LayoverChip`, `WeatherCard`,
  `rememberNow` (one lifecycle-aware ticker paused when not STARTED),
  `formatShortDuration`, etc. `ConnectionBadge`, `SectionHeader`, `HeroGradient`
  and `WalletStackPeek` are currently unused.
- **Accessibility:** icon buttons have content descriptions where meaningful;
  status never colour-only; `FLAG_SECURE` on ticket; map is non-interactive so
  no hover/focus issue; system font scale respected. Remaining gaps: collapsed
  rail icons have `contentDescription=null` and no label (600–839 dp has no
  accessible names for nav items); map attribution hidden; some hard-coded
  English strings.
- **Design docs:** `DESIGN.md` has the Horizon table and typography/spacing
  rationale. It still says cards are 28/36 dp, uses the old "dialog" wording for
  add/ticket flows, and is behind the current extra-pane/Journey design. Use this
  document for current behaviour.

---

## 13. Search, boarding-pass scan, history

### 13.1 Flight list search

`FlightsScreen` has a top-bar search icon that reveals an `OutlinedTextField`
inside the list (focus requested, keyboard shown). It filters **already-loaded**
upcoming/past flights client-side on call sign, origin IATA, destination IATA,
origin/destination city and airline display name (case-insensitive). Search
results disable the hero, show a plural result count and the normal journey-
grouped/date-grouped list. Back while search is active closes search and clears
selection; the top bar icon toggles. No API search and no airport search are
performed. Search/past tabs remain independent (`HorizontalPager` for
Upcoming/Past with `userScrollEnabled=false`; segmented control drives it).

### 13.2 Add flow lookup and history

- `AddFlightViewModel.query` flows into airline suggestions via
  `AirlineCatalog.search(query, 6)`: exact IATA, name starts-with, IATA prefix,
  name contains (653 airlines in `AirlinesData.kt`); requires 2+ characters.
  Suggestions are shown as rows with airline mark, name and code; tapping fills
  the query with the IATA code. The date step displays the uppercase query and
  chosen date.
- **History list** (on the search step when the query is blank) is the 8 most
  recently *flown* (arrived) flights sorted by descending effective arrival.
  Tapping one calls `onAdded(existingFlight)` directly — no network, no duplicate
  check — closing the sheet and opening its detail. This is local history, not
  server history.
- `Settings.recentFlights` stores the last 6 added normalised flight numbers
  (`recent_flights`, pipe-separated). `AddFlightViewModel.recent` is collected and
  passed to `SearchStep`, but the current `SearchStep` never renders it. So
  recently-added flight-number chips are effectively dead; history of flown
  flights is the visible affordance.
- The date step's quick chips are also labelled "History" in the UI (a second
  use of the same string); the chips are Today, Tomorrow, +7d, +14d.
- The date picker is constrained to `today.minusMonths(8)..today.plusMonths(8)`
  in `FlightSelectableDates`; this is a UI constraint only (the repository does
  not validate the range).
- Airport directory `search()` exists but is **not used** by the add flow or any
  screen; there is no airport-code entry in the add flow or board.

### 13.3 Boarding-pass scanning and tickets

- Scanner: `com.journeyapps:zxing-android-embedded` 4.3.0 with `ScanContract` and
  `ScanOptions().setDesiredBarcodeFormats(ALL_CODE_TYPES)` (Aztec, PDF417, QR,
  Data Matrix, etc.), no beep, orientation not locked. The `CaptureActivity` is
  declared in the manifest with a fullscreen theme. Camera permission is
  optional (`uses-feature required=false`).
- Parser: `BoardingPassParser.parse(rawInput, format, today)` follows IATA BCBP
  fixed positions: minimum 60 chars, starts `M`, one-digit leg count 1..9,
  passenger name chars 2–22, e-ticket flag at 22, 7-char PNR 23–30, from/to
  30–36, carrier 36–38, flight number 38–43 (leading zeros trimmed), Julian day
  43–46, cabin char 46, seat 47–51, sequence 51–56; validates from/to length,
  carrier length and Julian day, and converts day-of-year to the year among the
  previous/current/next that is closest to today. Pure JVM tests cover standard,
  malformed, surname-only and travel-year edge cases.
- A parsed pass is `isUsable` when raw nonblank and both airports are 3 chars.
  Only `raw` and the barcode `format` are persisted (`ticketRaw`,
  `ticketFormat`); fields are re-derived on read, so parser fixes need no
  migration.
- **Ticket screen** (`TicketScreen`, Flights tab extra pane): applies
  `FLAG_SECURE` to the Activity window while shown; top bar with back, call
  sign subtitle and a delete/remove action when a pass exists; no-pass state is a
  centered EmptyState with "Scan boarding pass"; with a pass it renders a
  "paper" surface (white in light, `#101619` in dark), airline mark, flight
  number, cabin, large from/to codes, local times, passenger/seat/PNR/date/class
  fields, a perforation line, the ZXing-rendered barcode from the stored raw
  string (square formats 640×640, linear 900×360; paper-white barcode area),
  raw string preview, an e-ticket warning if not electronic, a "Replace boarding
  pass" button and a note that screenshots/Recents are blocked. PNR has an
  inline copy button. Barcode aspect/placement and extra-pane persistence were
  fixed in the last commits.
- **Scan-to-add** (in AddFlight search step): scanning sets the query to
  `carrier + flightNumber`, uses `travelDate` as the selected date if present,
  shows a boarding-pass confirmation in the date step and attaches the pass to
  the newly added flight via `repository.updateTicket`. Changing the query
  invalidates the pending pass.
- Wallet scanning uses the same scanner but infers/uses the barcode symbology
  for wallet cards (not BCBP).

---

## 14. Connection demo

Connection grouping is a pure domain feature (`core/model/Journey.kt`):

- `JourneyGrouper.group(flights)` sorts by effective departure and groups
  consecutive flights when the previous destination IATA equals the next origin
  IATA and the layover (`next.departure - previous.arrival`) is between 20
  minutes and 36 hours. Groups can cross midnight/date boundaries; independent
  same-day flights are deliberately not grouped. `Journey` exposes first/last,
  total duration, distance sum, and layovers with negative/short (<60 min)/
  tight (<45 min)/long (>8 h) flags.
- The Flights UI groups journeys under the **first journey flight's origin-local
  departure date**, renders a `LayoverChip` between grouped cards
  (`"IATA · 2h 20m"`; negative connections show "Connection impossible"; short
  layovers use the warning tone), and uses journey grouping to decide the hero
  (the first group is shown as hero only if it is a single flight).
- **Demo fixture:** `MainActivity` checks
  `BuildConfig.DEBUG && intent.getBooleanExtra("demo", false)` at launch, runs
  `DemoSeeder.seed()`, marks refreshed and reschedules. It is never invoked on a
  normal launch and is ignored in release builds. The seeder inserts (idempotently
  by `callSign` + scheduled departure):
  - `SQ 318` SIN→LHR tomorrow 12:45–19:10 Singapore/London local, Airbus
    Boeing 777-300ER, gate A12, terminal 3, an Aztec boarding pass for DOE/JOHN;
  - `BA 117` LHR→JFK the same evening departing 21:30 London, arriving +8 h New
    York local (a visible ~2h20 connection from SQ 318's 19:10 LHR arrival);
  - wallet cards only if the wallet is empty: KrisFlyer (QR) and Priority Pass
    (Code128);
  - two past flights `QF 1` SYD→SIN 70 days ago and `VN 780` SGN→SIN 130 days
    ago with runway times/arrived status, to populate Journey stats.
- The intended demo is the **connection view** in Flights (screenshot
  `docs/screenshots/connection-flight.png`): two consecutive cards grouped under
  one date with a layover chip. There is no separate connection screen or
  dedicated connection demo route; debug launch is:
  `adb shell am start -n com.tuxy.airo.debug/com.tuxy.airo.MainActivity --ez demo true`.
- The demo seed is persistent local data once inserted; there is no automatic
  cleanup except the normal delete/friend cleanup paths.

---

## 15. Testing and Compose preview tooling

### 15.1 Unit tests

`app/src/test/java/com/tuxy/airo` has **13 Kotlin files, 48 `@Test` methods**,
all pure JVM/JUnit4 (`testImplementation` includes kotlinx-coroutines-test and
MockWebServer, but the current tests do not exercise network calls):

| File | Tests | Focus |
|---|---:|---|
| `background/LiveUpdateTextTest.kt` | 3 | live title/body/chip formatting |
| `background/RefreshPolicyTest.kt` | 4 | no upcoming, cadence table, active flights, fixed mode |
| `core/AiroTimeTest.kt` | 4 | 12/24 h, durations, zone offsets, countdowns |
| `core/AirportDelayIndexTest.kt` | 9 | empty, threshold, score bands, early/ignored revisions |
| `core/BoardingPassTest.kt` | 4 | BCBP parse/reject/display name/year |
| `core/CarbonJetLagTest.kt` | 5 | CO₂ factors, uplift/credit, impact bands, east/west plan |
| `core/FlightTest.kt` | 6 | phase timeline, cancellation, progress, effective times, etc. |
| `core/JourneyStatsTest.kt` | 3 | connection grouping, layover, year stats |
| `core/TravelStatsMetricsTest.kt` | 4 | yearly/monthly/domestic/airport metrics |
| `core/TestFlights.kt` | 0 | shared SIN/LHR/SFO fixture |
| `data/BackupSerializationTest.kt` | 1 | JSON round-trip/schema |
| `data/FlightMapperTest.kt` | 4 | timestamps, local-zone parsing, number normalisation, mapping |

Commands: `./gradlew :app:testDebugUnitTest`; README also claims
`lintDebug` passes with zero errors and that debug/release assembly and
R8 release launch were manually exercised. There is **no `app/src/androidTest`**
source despite the configured instrumentation runner and androidx test deps; no
Compose UI/instrumented tests, no screenshot tests, no macrobenchmark/baseline
profile module. `testOptions.unitTests.isReturnDefaultValues = true` and JVM
args enable dynamic agent loading.

### 15.2 Compose previews and rendered evidence

- Dependencies: `implementation(ui-tooling-preview)` and
  `debugImplementation(ui-tooling)`; previews use `@PreviewLightDark`,
  `@PreviewScreenSizes` and explicit `@Preview(name, widthDp, heightDp)`.
- `feature/stats/JourneyPreviews.kt`: `JourneySummaryPreview` (42-flight
  fixture; preview light/dark + screen sizes + 390×420 compact) and
  `JourneyNumbersPreview` (390×760 expanded numbers).
- `feature/ticket/TicketPreview.kt`: `TicketScreenPreview` (empty pass,
  light/dark/screen sizes) and `TicketScreenWithPassPreview` (390×840, sample
  BCBP/Aztec pass).
- No previews for Flights list/details/wallet/settings/board; those require
  ViewModels/repository and have been verified via the debug demo fixture and
  emulator/Waydroid screenshots. `docs/screenshots/` contains 28 PNGs covering
  phone, tablet, foldable, light/dark, wallet, board, journey, connection and
  rendered preview captures (`preview-summary.png`, `preview-numbers.png`,
  `preview-ticket.png`, `preview-ticket-pass.png`).
- Verification notes in README: unit tests + lint + assembleDebug/Release,
  manual Waydroid at 411/673/800/1000 dp and 840×600 half-screen, ticket
  `adb screencap` blocked by `FLAG_SECURE`. These are historical verification
  claims, not automated CI gates in this repo.

---

## 16. CI and release expectations

### 16.1 Current repository state

- **CI is release-only as of final review.** The initial rewrite had no CI.
  Recent work added `.github/workflows/release.yml` and
  `docs/RELEASING.md`; there is still no push/PR build, lint or test workflow.
  The original Airo had Android Build, Android Release and airline-data update
  workflows; only the release half has been recreated here.
  `CONTRIBUTING.md` still asks contributors to run
  `./gradlew :app:testDebugUnitTest :app:assembleDebug` and keep pure tests.
- **Release workflow:** triggered by pushing a `v*` tag or manual
  `workflow_dispatch` with a tag. It resolves/validates the version, checks out
  the tag with `actions/checkout@v7`, verifies the tag equals `versionName` in
  `app/build.gradle.kts`, requires all release-signing secrets, sets up JDK 21
  and Android platform/build-tools 37, runs `:app:testDebugUnitTest` and
  `:app:lintDebug`, builds signed `:app:assembleRelease :app:bundleRelease` with
  `--no-configuration-cache -PrequireReleaseSigning=true`, deletes the decoded
  keystore, stages APK + AAB + gzipped R8 mapping + `SHA256SUMS`, uploads them
  to the run and creates/updates a GitHub Release (`contents: write`).
- **Signing inputs:** preferred secrets/env vars are
  `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
  `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`; legacy `RELEASE_STORE_FILE`,
  `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` are
  still supported. The base64 keystore is decoded during configuration to
  `build/signing/airo-release.keystore` (owner-only, git-ignored), which is why
  the build needs `--no-configuration-cache`. Local builds without any signing
  input still fall back to the debug key; `-PrequireReleaseSigning=true` fails
  instead of publishing a debug-signed build. CI supplies real secrets.
  `.gitignore` now excludes `*.jks`, `*.keystore`, `*.p12`, `*.jks.b64` and
  `.secrets`.
- **The workflow verifies the APK signature with `apksigner verify`, but there
  is no instrumented test job, no dependency audit, no certificate-fingerprint
  assertion, and no Play/store publishing.** `docs/RELEASING.md` documents keystore generation, secret setup,
  tag/version rules, local builds and `act` validation.
- Local build requirements: `local.properties` with `sdk.dir` (example in
  `local.properties.example`), JDK 17+ (CI uses JDK 21), Android SDK platform
  37/build-tools 37, Gradle wrapper downloads 9.7.1. Commands:
  `./gradlew :app:assembleDebug`, `./gradlew --no-configuration-cache
  :app:assembleRelease`, `./gradlew :app:testDebugUnitTest`,
  `./gradlew :app:lintDebug`. README documents the signing variables and points
  to `docs/RELEASING.md`; it still claims 31 tests (current is 48).
- `dist/` holds locally built artifacts (APKs/mappings are git-ignored and not
  committed). Current files: `airo-2.0.0-debug.apk` (debug package),
  `airo-2.0.0-release-debugkey.apk` (R8/minified, signature = Android debug
  key), `airo-2.0.0-release-mapping.txt.gz`, `README.md`, `SHA256SUMS`.
  `dist/README.md` warns the release-debugkey build is **not** store-ready and
  documents the debug demo launch. Its release certificate is the Android debug
  certificate `C=US, O=Android, CN=Android Debug`, SHA-256
  `482109b0cb4368ea6b61bd3b34b84cc47e6ab1ccfec200bc42da7a44657dd452`.
- `app/build.gradle.kts` fixed values: `versionCode = 20000`, `versionName =
  "2.0.0"` (unlike Airo 1, which read Gradle properties for versioning); bump
  them and update the tag to release. Release is minified + resource-shrunk with
  `proguard-rules.pro`; debug has `applicationIdSuffix=".debug"` and
  `versionNameSuffix="-debug"`.
- **Tag/version mismatch still applies:** `v2.0.0` points at the initial rewrite
  commit, not HEAD; no new tag has been created for the 31 subsequent commits.
  The release workflow checks tag == versionName, so building `v2.0.0` now would
  publish the original rewrite state, not current HEAD. Release notes/test counts
  are stale (README says 31 tests; current is 48).

### 16.2 Build/privacy configuration that must be preserved

- `minSdk 26`, `targetSdk 36`, `compileSdk 37`, Java/Kotlin target 17.
- Room KSP schema export to `app/schemas`; keep migrations explicit.
- `packaging` excludes META-INF licences/dependencies; `proguard-rules.pro` keeps
  Moshi/Kotlin metadata, Room generated classes, MapLibre, ZXing, WorkManager
  workers, `FlightEntity`, `WeatherEntity`, `BackupFile`, DTOs and Moshi
  qualifiers. Release R8 reflection regressions are the known risk.
- `allowBackup=false`, `fullBackupContent=false`, `data_extraction_rules.xml`
  excludes database/shared prefs from cloud/device transfer;
  `network_security_config.xml` sets `cleartextTrafficPermitted=false`.
- Manifest removes MapLibre's location/Wi-Fi permissions; WorkManager's default
  initializer is removed and replaced by `AiroApp`'s `Configuration.Provider`;
  `enableOnBackInvokedCallback=true`; launcher `MainActivity` is singleTop and
  resizeable; scanner CaptureActivity is overridden; three widget receivers,
  BootReceiver and ReminderReceiver (non-exported) are declared; FileProvider
  `${applicationId}.fileprovider` for sharing.
- Permissions declared: INTERNET, ACCESS_NETWORK_STATE, CAMERA (optional
  feature), POST_NOTIFICATIONS, POST_PROMOTED_NOTIFICATIONS,
  RECEIVE_BOOT_COMPLETED, SCHEDULE_EXACT_ALARM,
  REQUEST_IGNORE_BATTERY_OPTIMIZATIONS.
- Debug demo is guarded by `BuildConfig.DEBUG`; release should not execute it.

### 16.3 Remaining CI/release expectations

The release workflow above now covers tag validation, required secrets, tests +
lint, signed APK/AAB, mapping/SHA and GitHub Release upload. Remaining work:

1. Add a **push/PR build workflow** like Airo 1's: run
   `:app:testDebugUnitTest`, `:app:lintDebug`, then `:app:assembleDebug`, and
   upload reports/APK. Today tests/lint only run on release tags/manual runs.
2. Add an explicit **certificate fingerprint assertion** to the release
   workflow (the workflow already calls `apksigner verify --print-certs`), and
   decide whether to sign/verify the AAB path as well.
3. Keep versionCode/versionName intentionally bumped and tag the **correct
   commit**; if a version changes, update `CHANGELOG.md`, `dist/`/`dist/README.md`
   and the README verification claims. Never move an already-published tag.
4. Preserve the privacy/security checks (no cleartext, no analytics/Play
   Services, no accidental location/Wi-Fi permissions) and the Room migration
   review for schema bumps.
5. Add instrumented/Compose/screenshot coverage where feasible; at minimum keep
   the pure policy/parser/mapper tests green and extend them to repository
   refresh/change detection, backup, legacy import, notifications and widget
   updates.

---

## 17. Known P2 gaps and follow-ups

These are observed at HEAD. "P2" is used as **lower-priority follow-up**, not an
external issue-tracker label. Each item includes current evidence and a suggested
direction.

| # | Gap | Evidence / impact | Suggested fix |
|---|---|---|---|
| 1 | **Docs drift** | README/FEATURES claim interactive journey map, live aircraft marker, 6/12 h board windows, four-page board with cached endpoint, airport-code entry, 31 tests, etc. Current code: static journey map, no live marker, no window/airport-code UI, preview generic calls, 48 tests. | Treat this `design.md` as source of truth; update README/FEATURES/DESIGN or automate claims. |
| 2 | **Board still Preview, four generic FIDS calls** | `FlightApi.buildBoardUrl` always uses `/flights/Airports/iata/...`; each of the four pages loads separately; `docs/AIROAPI_FLIGHT_BOARD.md` says `/board` exists and is cached. UI is still labelled "Preview". | Migrate `FlightBoardViewModel` to the cached `/board` contract, one request per two-airport/two-direction surface; validate 1–12 h windows; remove Preview once verified. |
| 3 | **Board window/search plumbing unused** | `BoardUiState.windowHours` default 6, `setWindow()` exists, but no UI invokes it; `setCode`/`board_airport_code` unused; current window always 6 h. Old docs claim 6/12 h and airport-code entry. | Add 6/12 h control or delete dead state/strings; decide whether board input is flight-derived only. |
| 4 | **Maps static and attribution hidden** | `FlightRouteMap`/`JourneyMap` set all gesture settings false and `isAttributionEnabled=false`; README/DESIGN/NOTICE claim interactive/live/visible attribution. Journey has no local attribution. | Re-enable gestures when root pager conflicts are solved (e.g. disable root pager or add gesture nesting) and show attribution per map (OSM/OpenFreeMap requirement). |
| 5 | **Live position fetched but not displayed** | `withLocation=true`, live fields mapped/stored, `Flight.hasLivePosition`, but no UI map marker/card and no ADS-B client (removed in `fcc90b5`/`70f241f`). | Either render live marker/position with provider attribution or stop requesting/persisting live fields to save quota. |
| 6 | **Android 16 live update is event-driven, not minute-accurate** | `syncLiveFlights` runs on launch/permission/repo-change/worker refresh; refresh cadence airborne 30 min and awaiting-landing 15 min. There is no ticking worker solely for the chip. | Add a short-lived in-flight update worker/alarm while a promoted live card exists, or accept/document cadence; verify on API 36 hardware. |
| 7 | **Manual refresh bypasses change notifications, live sync and widgets** | `FlightRefreshWorker` is the only caller of `notifyChanges` and `AiroWidgets.updateAll`; `FlightsViewModel.refreshAll` discards `summary.changes`; `DetailsViewModel.refresh` returns change but does not post; manual paths also don't call `syncLiveFlights`. | Extract a shared "after flights refreshed" handler (notify changes/live/widgets) used by UI and worker, with an explicit manual-notification policy. |
| 8 | **Quiet hours defaults/UI mismatch** | `Settings.quietHoursEnabled` default false; FEATURES says 22:00–07:00 by default; Settings only toggles fixed 22–07 and ignores `setQuietHours` hours; quiet suppresses all change alerts, not "non-urgent" as docs say. | Decide default; expose hour pickers or remove them from `setQuietHours`; align docs and naming. |
| 9 | **Selection state and scoping limits** | Flights/wallet selection is plain `remember`; tab page disposal loses it. `DetailScopeRegistry` evicts earliest-inserted (not LRU) at 8 owners and never bounds scroll states. `flightsDetailOpen` is not saveable. | Use `rememberSaveable` for selected IDs if multi-select must survive tab switches; make registry LRU or bump/bound; consider a `SavedStateHandle` for detail-pane state. |
| 10 | **Add-flow recent flights are dead** | `AddFlightViewModel.recent` is collected/passed but not rendered; `Settings.recentFlights` is still written on add (up to 6). `AirportDirectory.search` unused. | Render Recent chips/section or remove collection/param; expose airport search only if desired. |
| 11 | **Date format preference dormant** | `DateOrder` in repository/VM/strings; no Settings UI and no formatting code uses it (`AiroTime` ignores it). | Wire it into date formatting (`formatDateShort/Long`) and Settings, or remove it. |
| 12 | **Legacy file picker not exposed** | `LegacyImporter.importFromUri` exists; Settings only calls `importFromAppDatabase`. Old FEATURES says file picker is supported. | Add a Settings file-picker action or drop the method/docs; test against a real Airo 1 database. |
| 13 | **Backup omits wallet/settings/weather; schema not bumped** | `BackupFile` only has flights; schema remains 2 despite `isFriendOrFamily` addition (defaults hide it); friend schedule only after import; wallet loss on reinstall. | Decide whether wallet belongs in backup (with explicit code-exclusion warning), bump schema, and include a version/field manifest. |
| 14 | **Wallet security/data model gaps** | "Biometric lock" is device-credential via `KeyguardManager`, not biometrics; codes stored plaintext; no `FLAG_SECURE`; widget exposes last 4; wallet not backed up; no encryption. | Rename copy to device authentication or implement BiometricPrompt; mark wallet screens secure; evaluate encrypted storage/export with explicit user consent. |
| 15 | **Widgets are static and hardcoded** | `updatePeriodMillis=0`; updated only at app launch, refresh worker, friend cleanup and onUpdate; English labels and 12-hour time hard-coded; Journey widget doesn't follow selected year; no Glance/theming. | Add a scheduled WorkManager updater or periodic provider, read settings for time format/locale, and decide whether a home-screen masked code is acceptable with lock enabled. |
| 16 | **Change-detection blind spots** | Entire change event is skipped when `old.statusUpdatedAt == new.statusUpdatedAt`; cleared values are ignored; thresholds 5/10 min; status only reported if new is known. Manual refresh doesn't report at all (see #7). | Re-evaluate timestamp gate per field or fall back to field comparisons; document provider timestamp semantics; add tests for unchanged-timestamp changes. |
| 17 | **Accessibility regressions** | Collapsed rail items (600–839 dp) have `Icon(contentDescription=null)` and `label=null`, so no accessible name; map attribution hidden; some strings hard-coded. | Add content descriptions/labels for rail icons, audit TalkBack for panes and widgets, extract remaining strings. |
| 18 | **Localization incomplete** | Only `values/strings.xml`; old Vietnamese was not ported; hard-coded English in shell snackbars, add errors/duplicate messages, wallet type/format labels, board errors, widget labels, and some ticket copy. | Move hard-coded strings to resources, establish a translation workflow; keep English source of truth. |
| 19 | **CI is release-only; stale release metadata** | New `.github/workflows/release.yml` handles signed releases, but there is no push/PR build-lint-test workflow, no instrumented tests, no certificate-fingerprint assertion; versionName/Code remain 2.0.0/20000; tag v2.0.0 is at the initial commit; local release can still fall back to debug signing; README says 31 tests. | Add a PR/push build workflow, bump/version/tag the current release state, add certificate-fingerprint assertion and coverage, refresh docs/counts. |
| 20 | **Journey UI does not use computed metrics** | Calculator computes `byMonth`, top routes/airlines/airports, domestic/international, busiest month; current screen shows year chips, map, summary, five number cards; legacy strings remain. | Either render timeline/top lists/highlights (with compact design) or remove unused strings/fields to avoid drift; note CO₂ note's economy wording vs cabin-aware total. |
| 21 | **Map/static MapView lifecycle** | `SharedFlightMap` static holds a `MapView`/context; no destruction on details disposal, only on a different context; JourneyMap is destroyed onRelease. | Scope the shared view to a lifecycle owner or Activity/ViewModel with explicit destroy, or accept and document; test configuration changes. |
| 22 | **Board model fields not shown** | `BoardFlight.terminal`, `gate`, `checkInDesk`, `aircraftModel/registration`, cargo/codeshare mapped but `BoardRow` renders only time, flight, counterpart and status. Delay index only on one page's window. | Show gate/terminal where useful (details says dense board); decide cargo display; expose window/aggregation; test canceled/diverted rows. |
| 23 | **Root/deep-link edge cases** | Deep link targets only Flights detail; with an initial `root_tab != 0` + `flight_id`, the ID is consumed only once Flights eventually composes (not at initial composition); extra-pane state is not explicitly cleared by deep-link navigation; root pager only swipes compact. | Formalize deep-link contract (tab + destination), clear/queue extra state on navigation, and test notification/widget/deep-link sequences. |
| 24 | **Tests/build tooling gaps** | No androidTest/Compose UI tests; previews only for Journey/Ticket; no screenshot tests/Paparazzi/Roborazzi; unit tests don't cover notifications, repository refresh, backup import, legacy importer, settings, wallet or widget updates. | Add targeted JVM tests for repository/change detection/backup/legacy and instrumented tests for shell/notification permission; evaluate screenshot testing. |
| 25 | **Unused declarations/dependencies** | `navigation-compose` declared but unused; `WalletStackPeek`, `ConnectionBadge`, `HeroGradient`, `SectionHeader`, `DetailsViewModel.saveTicket/removeTicket/carbonKg/jetLag`, board `setCode`/`setWindow`, stale strings and old metrics remain. | Remove dead code/deps or wire them; keep the package map honest. |

---

## 18. Handoff quick start and invariants

### First hour

1. Read this file, then `README.md`/`DESIGN.md` with the drift caveats in mind.
2. Read `feature/shell/AiroRoot.kt` end to end; it is the integration point.
3. Read `domain/FlightRepository.kt`, `background/RefreshPolicy.kt` +
   `RefreshScheduler.kt` + `Workers.kt`, and `data/local/AiroDatabase.kt`.
4. Read `feature/add/AddFlightScreen.kt`, `feature/details/FlightDetailsScreen.kt`,
   `feature/board/FlightBoardDialog.kt`, `feature/ticket/TicketScreen.kt` and
   `feature/wallet/WalletScreen.kt` for the current UI contracts.
5. Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` (needs SDK/platform
   37, JDK 17+). For screenshots, use the debug demo flag and the preview files.

### Invariants not to break

- **One write path** for flight data: UI, worker, import, backup and ticket updates
  go through `FlightRepository`/DAO; do not add a second API-to-DB path.
- **Room migrations are explicit and exported**; never add destructive fallback.
  Bump the version and add a migration + `schemas/N.json` for any column/table
  change. `applicationId` stays `com.tuxy.airo` for Airo 1 upgrade compatibility.
- **Domain models stay Android-free**; DTOs stay in `data/remote`; Room rows stay
  in `data/local`; `FlightMapper` is the only API-contract boundary.
- **Refresh cadence stays pure/testable** (`RefreshPolicy`); the chain is unique
  and self-appending from inside the worker (`APPEND_OR_REPLACE`); `REPLACE` only
  outside the worker. No foreground service/wake lock; exact alarms only for
  reminders. App launch intentionally does not reset the chain.
- **Friend/family** flights are excluded from personal stats/journey map but
  still refresh/notify, and are deleted 2 h after arrival by the cleanup
  pathway. Do not accidentally drop the flag in mapping/backup/refresh merges.
- **Tickets**: only raw BCBP + format are persisted; the ticket screen must keep
  `FLAG_SECURE`; barcode must be re-rendered from raw, not cached as an image.
- **Privacy**: no analytics/ads/Play Services/cleartext; do not add permissions
  back (MapLibre location/Wi-Fi are removed); backup excludes tickets by default;
  network requests send only flight number/date/ICAO to configured services.
- **Navigation**: root tab index constants are part of the notification/widget
  contract (`EXTRA_ROOT_TAB` 0–3); extra pane is scaffold Extra role, not a
  separate route; detail/extra state uses IDs/`rememberSaveable`; keep the
  `AiroTheme` root and settings collection lifecycle-aware.
- **Material**: use existing `AiroCard`, `StatusPill`, `SegmentedTabs`, shapes,
  palette tokens and system/Manrope typography; no new raw status colours or
  decorative animation.

### Immediate follow-up order

1. Resolve documentation drift (#1) and finish CI/release hygiene (#19): add a
   PR/push build workflow, add certificate-fingerprint assertion, and bump/tag the release
   correctly — cheapest way to prevent regressions and misleading handoffs.
2. Migrate board to the cached `/board` contract and remove Preview (#2/#3);
   coordinate with the AiroAPI worker (`../airoapi`) using
   `docs/AIROAPI_FLIGHT_BOARD.md`.
3. Fix manual-refresh notification/widget/live sync (#7) and map gesture/
   attribution/live-position decisions (#4/#5) — these are user-visible
   correctness/legal issues.
4. Decide the persistence/backup/security story for wallet (#13/#14) and
   state-scoping details (#9/#11/#12).
5. Fill test coverage for repository refresh/change detection, backup,
   legacy import, notifications and shell; add Compose/instrumented coverage
   before relying on releases.

### Key constants and entry points

| Thing | Value / location |
|---|---|
| DB name/version | `airo.db`, version 4 (`data/local/AiroDatabase.kt`) |
| Flight duplicate key | `(callSign, scheduledDepartureUtc)`, unique index |
| Refresh chain names | `airo-refresh-chain`, `airo-refresh-now`, tag `flight-refresh` |
| Refresh horizon / spacing / min age | 8 days; 450 ms; 5 min |
| Reminder IDs / lead | `10_000 + id`; default 6 h (persist 1–72, UI 1–48) |
| Change IDs / group | `20_000 + id`; summary `1_000_000`; group `airo_changes` |
| Live ID / channel | `30_000 + id`; `airo_live_flight_v2`; API 36+ only |
| Root tabs | Flights 0, Journey 1, Wallet 2, Settings 3 |
| Activity extras | `flight_id`, `root_tab` |
| FileProvider authority | `${applicationId}.fileprovider` |
| Version | `2.0.0` / `20000`; tag `v2.0.0` at `7930290`, HEAD `4019038` |

*End of document.*
