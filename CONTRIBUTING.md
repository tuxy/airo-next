# Contributing

Airo is intentionally small and explicit. Before opening a pull request:

1. Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`.
2. If you touch the API contract, add or update a pure unit test for the mapper
   or parser. Do not put network calls in tests.
3. If you touch the scheduler, keep `RefreshPolicy` pure and update
   `RefreshPolicyTest`. No new foreground services, wake locks or periodic
   polling.
4. Keep the domain model free of Android types. DTOs and Room rows stay in the
   data layer.
5. Use the existing `AiroCard`, `StatusPill`, `SegmentedTabs` and theme tokens
   before adding a new visual pattern.
6. Do not add analytics, ads, crash reporting, Play Services or trackers.

Translations are welcome via `app/src/main/res/values-<locale>/strings.xml`.
The English resource file is the source of truth. Boarding-pass parsing and the
carbon/jet-lag calculations are deliberately pure so they can be tested and
audited.

The project is GPL-3.0-or-later; contributions are accepted under the same
licence.
