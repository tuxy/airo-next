# Airo design notes

## Intent

Airo should feel like a quiet departures board, not a dashboard. The content is
time-critical, so hierarchy is ruthlessly clear: airport codes and local times
first, status second, operational detail third, metadata last. Everything else
gets out of the way.

The original Airo was functionally rich but visually improvised. This rewrite
starts from a small system: one palette, two typefaces, a shape scale, a motion
language, and a handful of reusable components. Screens are assembled from those
pieces rather than one-off cards.

## Material 3 Expressive

Material 3 1.5 is used through `MaterialExpressiveTheme` and
`MotionScheme.expressive()`. Expressive character comes from:

- **Large, soft geometry** — 28 dp cards, 36 dp hero surfaces and pill controls.
- **Type contrast** — Manrope Semibold/ExtraBold display type against system
  body text. Airport codes can be 54 sp; metadata is 11–12 sp.
- **Colour as altitude** — a deep ocean primary, sunrise amber secondary and
  dusk violet tertiary. Status uses tonal containers, never raw red/green alone.
- **Springy, short motion** — expressive spatial specs, animated segmented
  controls, animated progress and `AnimatedContent` for step transitions. There
  are no long decorative animations that delay information.
- **Edge-to-edge** — the map, hero gradients and navigation rail bleed to the
  window edges; system bar icon appearance follows the in-app theme, not only the
  system setting.

Dynamic colour is available as an opt-in, but the authored Horizon palette is
the default so the app has an identity on every device. Pure black is a separate
OLED option.

## Horizon palette

| Token | Light | Dark | Use |
|---|---|---|---|
| Primary | `#006580` | `#7FD3F0` | route lines, times, active controls |
| Primary container | `#C2E8F7` | `#004D61` | hero, selected rows |
| Secondary | `#7A5900` | `#F0C048` | boarding pass, warnings, sunrise |
| Secondary container | `#FFDF9B` | `#5D4200` | layover/warning surfaces |
| Tertiary | `#5B5B8F` | `#C5C3F5` | body-clock and secondary insights |
| Background | `#F7FAFC` | `#0B1114` | app canvas |
| Surface container | `#EBF1F3` | `#151B1E` | cards |
| Outline variant | `#DCE4E8` | `#40484C` | hairlines, map chrome |

The neutrals are slightly cool so large surfaces read as overcast sky rather than
paper. Amber is reserved for things that need attention: boarding passes, short
layovers, the selected navigation destination, and the sunrise accent.

## Typography

- **Manrope** (SIL OFL 1.1) for display, headlines, titles and airport codes.
  Weights 400–800 are bundled as static instances, so no variable-font support is
  required.
- **System sans** for body copy and labels. This keeps long text native and
  readable, and follows the user's font settings.
- Numeric styles use tabular figures where times tick or align.
- Display sizes deliberately exceed Material defaults for airport codes and
  hero times; those are the two things a traveller looks for first.

## Shape and spacing

- Extra small 8 dp · small 12 dp · medium 20 dp · large 28 dp · extra large 36 dp.
- A 4 dp base grid; screen gutters are 16 dp on compact and 20 dp on expanded.
- Cards use a 1 dp outline at 45% opacity instead of heavy elevation. Shadows are
  reserved for the boarding pass (paper) and the FAB.
- Chips are pills; data tables are not. Rounded geometry is consistent between
  cards, sheets and images.

## Responsive rules

Breakpoints follow Material window size classes:

| Width | Navigation | Content |
|---|---|---|
| `< 600 dp` | `NavigationBar` | one pane; detail replaces list; add flow is a near-full-screen dialog |
| `600–839 dp` | `NavigationRail` | one pane with a back stack |
| `≥ 840 dp` | `NavigationRail` with labels | list (≈40%) + detail (≈60%) |

The flights area uses `NavigableListDetailPaneScaffold`, which consults the
window layout info and is foldable-aware. On an expanded window the next flight
is selected automatically; on compact the list stays in front until tapped.

Stats and Settings are constrained to 1040 dp and centred on large tablets, so
line length and control width stay comfortable. Lists inside a single pane cap
their content at 760 dp on medium windows.

The layout was validated at 411 dp (phone), 673 dp (foldable inner), 800 dp
(medium tablet) and 1000 dp (expanded tablet), plus an 840 × 600 dp half-screen
window on Waydroid. The tablet two-pane screenshot is in
`docs/screenshots/tablet-expanded.png`; the half-screen and light-theme captures
are beside it.

## Screen language

### Flights

The four sections are one horizontal pager, synchronised with the bottom
bar/rail. Upcoming/Past remain a segmented control with a sliding pill.

A single hero answers “what is next?”: route, local times, countdown, status and
progress. The list below is grouped by origin-local date. The hero flight is not
repeated in the list; when it is the only flight, a quiet “No other flights in
this list” explains the space and a Journey teaser opens the journal. Connecting
legs are grouped into one journey, including across midnight, with a layover
chip between the cards.

Cards show airline identity, flight number, route, local times, duration, status
and the operational chips that matter now (terminal, gate, baggage, boarding
pass). Delayed times keep the scheduled time visible with a strike-through, so a
change is legible without opening details.

### Details

The detail pane is a journey, in reading order:

1. Route hero with phase, local times and a progress line.
2. “Next up” — departure countdown or arrival countdown, with the gate and the
   boarding time.
3. Route map (MapLibre, no gestures) and live position when available. The
   bundled light/dark styles use the Horizon palette rather than stock map
   colours, and both airports use the same amber marker.
4. Current METAR for both ends, only near the flight. The card is a summary; a
   chevron opens a detail dialog with dew point, pressure, cloud cover,
   observation time and the raw METAR.
5. Flight board: departure/arrival times, terminals, gates, check-in, baggage,
   duration and aircraft.
6. Aircraft photo and attribution.
7. Boarding pass entry point.
8. Carbon estimate and body-clock plan.
9. A compact data & attribution card: last update, flight data, weather and map
   sources, each on its own line rather than one long sentence.

### Boarding pass

The ticket is the one place that intentionally breaks the dark theme: it is a
paper-white surface with a dark barcode module, perforation dots and large
route codes. The screen is `FLAG_SECURE`, so it never appears in Recents or
screenshots. The barcode is re-rendered with ZXing from the stored BCBP string;
all fields are re-derivable, so parser improvements do not need a migration.

### Journey

The journal is deliberately not a leaderboard. A large count and distance sit on
a soft gradient; countries, airports, airlines and CO₂e follow as small tiles.
Top airlines/airports use quiet proportional bars; routes are a short list. The
carbon note is always visible and explicitly not an offset.

### Wallet

A wallet is not a boarding pass, so it gets its own, softer surface: a vertical
short-pull stack of tonal cards. The previous/next card sits just behind the
current one, its edge visible above or below; dragging pulls the next card into
focus. Each card has a barcode preview and page dots. Tapping opens a
paper-white code surface for scanning at a till. The carousel is deliberately
the only playful gesture in the app; the rest stays quiet. Adding is one sheet: pick a type, scan or paste
the code, name the program, save.

### Airport board (preview)

The carbon card is now two compact rows: estimate + Low/Medium/High index, then
the body-clock plan. The explanatory paragraph is gone; the number is an
estimate, not an offset, and the index makes that readable at a glance.

The board is opened from the Flight details card itself, not a menu. Airport is
the primary axis, board direction the secondary axis; both are visible as
separate segmented controls and the whole surface swipes between the four
combinations. The aircraft photo uses a 4:3 Fit frame so the whole image is
visible.

A dense, glanceable departure/arrival list: local time on the left, flight and
counterpart airport in the middle, status and gate/terminal on the right.
Scheduled times stay visible when revised, with the revised time in the primary
colour. The dialog is explicitly marked **Preview** until the cached AiroAPI
board endpoint ships.

### Add flow

Two steps only: find the number, then choose the day. Recent flights and a few
examples fill the first step; airline suggestions accept a two-letter code. The
date step uses quick chips plus a full Material date picker limited to eight
months either side. This mirrors the real shape of the task and avoids a long
form.

## Accessibility

- All icon buttons have content descriptions; decorative icons are `null`.
- Status is shown with text and a dot, never colour alone.
- Touch targets follow Material minimums; the segmented control and chips are
  at least 40–48 dp tall.
- The app respects system font scale; long text uses ellipsis rather than
  clipping where appropriate.
- `FLAG_SECURE` protects sensitive ticket content.
- Motion is short and non-essential; information is present without animation.
- MapLibre attribution remains visible.

## What not to do

- Do not add a second gradient or another brand colour; use the tonal containers.
- Do not use raw red/green for status; use the error/secondary containers.
- Do not put more than three chips on a flight card; move the rest into details.
- Do not add a full-screen loading spinner for a background refresh; use the
  inline progress and let cached data stay visible.
- Do not poll on a timer when there is no upcoming flight.
