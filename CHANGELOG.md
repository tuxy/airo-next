# Changelog

## 2.0.0 — rewrite

A complete Kotlin/Compose rewrite of Airo 1. Not a store release; versioned for
the repository and the local `dist/` builds.

### Added

- Material 3 Expressive theme, adaptive phone/tablet/foldable layouts and a
  custom Horizon palette with light, dark and true-black variants.
- Battery-aware refresh: one self-rescheduling WorkManager chain that tightens
  near departure and stops when nothing is upcoming.
- Offline airport directory (7,918 IATA airports) with coordinates and time
  zones.
- Current METAR weather with an on-demand detail dialog and Room cache.
- Journey journal with distance, time, countries, airports, airlines, routes,
  yearly summaries and a transparent CO₂e estimate.
- Jet-lag/body-clock plan.
- `.ics` calendar export, itinerary sharing/copying.
- Versioned JSON backup/restore and an importer for the old Airo Room database.
- Palette-matched MapLibre styles, amber airport markers and a live aircraft
  marker.
- Notification deep link into the affected flight.
- Local flight search and a journey teaser on the flights list.
- Wallet vertical short-pull carousel for loyalty cards, memberships and other
  barcodes, with scanning, inferred formats, a single program-name field,
  full-screen codes and local Room storage.
- Swipeable section pager (Flights / Journey / Wallet / Settings). Upcoming/Past
  return to segmented tabs.
- Airport departures/arrivals board preview, plus an AiroAPI caching proposal.
- Aircraft card placeholder so the section is complete when no photo exists.
- Carbon impact index (Low/Medium/High) next to the estimate; the long caveat
  paragraph was removed to keep the card calm.
- Copy-itinerary now uses the two-plate copy icon.
- Unified FAB and navigation accent; wallet carousel peeks are no longer clipped.
- Wallet add form reduced to type + program name + scanned/typed code, with
  automatic format inference and no duplicate add buttons.
- Long-press actions now appear in the top bar for flights and wallet cards;
  wallet cards can be moved or deleted, flights can be deleted.
- Flight details: airport board is a full section, the separator is gone, the
  route map stays composed while scrolling, and gesture-back keeps the detail
  alive through its exit animation.
- Search opens focused with the keyboard; airline marks are inset inside their
  circle; the same Airo logo is used by the launcher, rail and empty states.
- Settings clean-up: no clipped switch, aligned weather-cache row, simplified
  About sources, and removed navigation experiment.
- Airport board is opened by tapping the Flight details card, has airport and
  direction tabs, swipes across all four boards, and has no airport search.
- Aircraft photo uses a 4:3 Fit frame so the whole image is visible.
- Upcoming/Past pill slides without fading the labels.
- Android 16+ live update for airborne flights.
- Airport board is a true root-level screen with working system back and swipe
  containment; the aircraft photo opens its source.
- Flights and wallet cards support multi-select, distinct selected styling and
  multi-delete; delete copy no longer asks a question.
- Airport board uses a native slide/fade screen transition and is fully
  swipeable across both airports and both directions.
- Journey has an interactive all-flights MapLibre map.
- Restored the original Airo wing mark with a recolored background across the
  app and adaptive launcher icon.
- Wallet cards sit next to each other with focused scaling/opacity and edge
  fades instead of a paged carousel with background peeks.

### Changed

- Flights, boarding passes, weather and settings are separated into domain,
  data and feature layers; DTOs, Room rows and the domain model are distinct.
- Boarding-pass parsing follows IATA BCBP positions and infers the travel year.
- Change notifications are structured per flight rather than refresh counts.
- The details footer is a compact data/attribution card.
- Both airport map markers are amber, and the map style uses the app palette.
- Removed decorative taglines; empty states only carry functional guidance.

### Fixed

- R8/Moshi release crash caused by stripped Kotlin metadata and DTOs.
- MapLibre vector markers are converted to bitmaps before use.
- Daily-overlapping connection grouping now uses `JourneyGrouper`; connections
  across midnight display a layover chip.
- Boarding-pass display name for surname-only records.
- Exact-alarm fallback is idempotent and reminder rescheduling happens after
  backup/legacy import.

### Known limitations

- English strings only; the old partial Vietnamese translation was not ported.
- Legacy import was not exercised against a real device with Airo 1 installed.
- Live position and weather depend on provider coverage; weather is current
  conditions, not a forecast.

- Airport board now states the local-time window explicitly, has column headers and an expected/scheduled legend.
- Details map is retained when switching flights instead of rebuilding for each flight.
- Photo sources open in an in-app WebView; tapping the aircraft opens a larger aircraft overlay.
- Root pager swiping is disabled on rail layouts; the add FAB moves into the navigation rail on foldables/tablets.
- Next-up is now a swipeable flight-stages card (check-in, boarding, take-off, landing).
- Calendar adds use the system insert flow directly instead of sharing an .ics file.
- Added light and dark original-wing launcher/in-app icons.

- Fixed the flight-board crash caused by duplicate LazyColumn keys and filtered stale FIDS rows / implausible multi-hour revisions.
- Board header now shows only the local window; removed the ambiguous terminal/gate line.
- Reverted the logo asset and fixed the in-app container clipping/centering instead.
- Journey map is intentionally static so root pager swiping works reliably.
- Wallet cards mask every code and hide numeric subtitles; optional device-auth lock added in Settings.
- Flight stages card no longer has a title or Swipe hint.
