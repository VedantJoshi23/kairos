# Kairos UX Brief: production-grade UI for the Play launch

- **Author:** Owner proxy (ADR-0001), on the owner's instruction of 2026-12-09: "production-grade user interface design, splash screens, animation, user experience overall … Do not expect any inputs from my end anymore."
- **Status:** Approved by the owner proxy for implementation on `m8/slice-1` (and later slices). This is a design brief, **not a spec**. It changes looks, layout, copy and motion. It changes **no behaviour** that a Frozen spec defines. Where a good UX idea would need a behaviour change, it is marked **needs spec revision** and is **not** built.
- **Applies with:** `PRM-FEATURE` for each story. Any gap between the code and a Frozen spec that this work finds is logged in `knowledge/decisions/DIVERGENCE-LOG.md`, not fixed silently.
- **Reference device:** Nothing A142, 1084 × 2412 px, 375 dpi at the phone's display-size setting, about 2.34 px per dp (about 463 × 1031 dp; measured with `adb shell wm density`). Acceptance criteria give dp; multiply by 2.34 to check px bounds in a `uiautomator dump`.

### Binding guardrails (cited, not restated)

Read these before you touch any screen. Each must still hold after every story:

| Guardrail | Source | What it means for UI work |
| --- | --- | --- |
| No silent alarm failure | CONST-CORE Law 1 | No UI path may hide, delay or swallow an alert. Toasts are never used for failures. |
| No background location | Law 3; FEAT-LOCATION-CONSENT §3 | The disclosure comes before every permission prompt. Nothing in onboarding requests location. |
| Guest first, no onboarding wall | Law 4; DISC-USER-JOURNEYS J1 (Frozen) | The app opens straight onto the map. The welcome card never blocks the map. |
| Crash reports carry no location | Law 8; STD-CODE rule 5 | The crash screen shows only what CrashGuard records. |
| No boundary lines anywhere | Law 12; STD-SKINS rule 2; STD-COMPLIANCE rule 7 | Skin previews are abstract swatches, never map renders. The icon and splash contain no map art. |
| The alarm is accessible | Law 14; STD-ACCESSIBILITY rule 1 | Arm, alarm, dismiss and snooze work with TalkBack, at 200% font and on the lock screen. |
| Attribution visible on every map view | STD-SKINS rule 4; STD-COMPLIANCE rule 6; FEAT-SKINNED-MAP §3 | The MapLibre attribution control stays enabled. It is repositioned, never hidden or covered. |
| Reduced motion | STD-ACCESSIBILITY rule 4; FEAT-SKINNED-MAP §3 | The in-app toggle **or** a system animator scale of 0 turns off every animation and camera fly-to. |
| Original identity | Law 11; STD-SKINS rule 1 | The icon, splash, fonts and icons are original or OFL/Apache. No franchise marks. |
| Performance | STD-PERFORMANCE | Cold start ≤ 2.0 s (mid-range). The splash must not add time. Skin switch ≤ 500 ms with the camera kept. |

---

## 1. Design direction

### 1.1 Personality

**Calm, precise, nocturnal.** Kairos is the quiet companion on an overnight train: it stays out of the way, speaks in short plain sentences, and when the moment comes it is unmistakable. The map skins are the playful part, and the chrome around them is restrained and serious, so the skins can shine and the alarm is trusted.

Voice rules for all copy: second person, sentence case, at most about 12 words per line of UI text, no exclamation marks, no jargon ("FGS", "fix", "radius" only where unavoidable: prefer "distance"). Never show an exception class name as primary text. Technical detail goes behind "Details".

### 1.2 Colour tokens

The brand palette has three named colours:

- **Ink** `#0E1A24`: the night sky behind the icon and splash.
- **Dawn amber** `#FFB547`: "the moment". Used for the alarm, the destination marker and the active-trip state. Never decorative.
- **Tide teal** `#14A3AD`: the traveller, meaning "You" and primary actions.

Material 3 colour scheme. Replace `core/designsystem/Theme.kt` entirely. **Dynamic colour (Material You) is off**: the brand colours stay stable over the skins.

| Token | Light | Dark |
| --- | --- | --- |
| primary | `#0B5C63` | `#7DD3D8` |
| onPrimary | `#FFFFFF` | `#00363B` |
| primaryContainer | `#CDEBEC` | `#0B4F55` |
| onPrimaryContainer | `#00363B` | `#CDEBEC` |
| secondary | `#8A5300` | `#FFB547` |
| onSecondary | `#FFFFFF` | `#452B00` |
| secondaryContainer | `#FFDDB0` | `#5C3A00` |
| onSecondaryContainer | `#2C1700` | `#FFDDB0` |
| tertiary | `#4A5A8A` | `#B7C4F5` |
| background / surface | `#FBFAF7` | `#10151C` |
| surfaceContainerLow | `#F6F5F1` | `#141A22` |
| surfaceContainer | `#F2F1EC` | `#182029` |
| surfaceContainerHigh | `#ECEBE5` | `#212A35` |
| surfaceContainerHighest | `#E5E4DE` | `#2A3440` |
| onSurface | `#161B22` | `#E6E9EE` |
| onSurfaceVariant | `#4A5260` | `#B4BCC8` |
| outline | `#757D8A` | `#8B94A1` |
| outlineVariant | `#C9CDD3` | `#343D49` |
| error | `#B3261E` | `#FFB4AB` |
| onError | `#FFFFFF` | `#690005` |
| errorContainer | `#F9DEDC` | `#93000A` |
| onErrorContainer | `#410E0B` | `#FFDAD6` |
| scrim | `#000000` | `#000000` |

**Fixed colours** are the same in both themes. They are never taken from the skin (FEAT-ARRIVAL-ALARM §8: the quest marker uses design-system colours):

| Token | Hex | Use |
| --- | --- | --- |
| `brandInk` | `#0E1A24` | icon background, splash, marker outlines |
| `brandAmber` | `#FFB547` | destination marker, arrival alarm accent, the trip-active dot |
| `brandTeal` | `#14A3AD` | "You" marker fill |
| `alarmBg` | `#0A0F16` | alarm screen background (always dark) |
| `alarmOn` | `#FFFFFF` | alarm screen text |
| `alarmMuted` | `#C9D1DC` | alarm screen secondary text |
| `alertCoral` | `#FF8A75` | location-lost and interrupted accents |
| `onAlertCoral` | `#1A0500` | text on coral buttons |

**Contrast (WCAG, computed):**

- Light: onSurface on surface 16.6:1. onSurfaceVariant on surface 7.5:1, and on surfaceContainerHigh 6.6:1. primary on surface 7.4:1. white on primary 7.7:1. secondary on surface 6.1:1. error on surface 6.3:1. outline on surface 4.0:1 (non-text, ≥ 3:1).
- Dark: onSurface on surface 15.1:1. onSurfaceVariant on surface 9.6:1, and on surfaceContainerHigh 7.6:1. primary on surface 10.6:1. amber on surface 10.4:1. outline on surface 6.0:1.
- Alarm: white on alarmBg 19.2:1. alarmMuted 12.5:1. amber 10.9:1. Ink on amber 10.9:1. coral on alarmBg 8.4:1. onAlertCoral on coral 8.6:1.

All pairs pass STD-ACCESSIBILITY rule 5 (4.5:1 body, 3:1 large and non-text).

### 1.3 Chrome over four very different maps

The skins range from pale sepia (`#E9DCC0`) and bright green (`#7CB342`) to near-black night (`#0B1020`) and olive grid (`#C8C2A3`). One rule keeps all chrome legible over any of them:

1. **All chrome sits on opaque surfaces.** There is no translucency, no blur and no `alpha < 1` on any surface that carries text or icons. The current `alpha = 0.92f` surfaces are removed. Text is never drawn directly on the map canvas; only the renderer's own haloed labels are (STD-SKINS rule 6).
2. **Every floating element gets a separation edge:** a 1 dp `outlineVariant` border plus a shadow at elevation level 2 (below). On a dark skin in dark theme the border carries the edge. On a light skin in light theme the shadow carries it.
3. **The chrome theme follows the app theme, not the skin.** It follows System, Light or Dark from Settings (UX-11). Predictability beats per-skin tinting.
4. **Status-bar icons follow the skin.** The app is edge-to-edge and the map draws under the status bar. If the relative luminance of the skin's `accents.land` is above 0.4, use dark status-bar icons, otherwise light ones. Sepia, cube and tactical get dark icons. Night gets light icons. The navigation bar is transparent with the same rule. The gesture handle needs no scrim.
5. **Markers use fixed brand colours with an Ink outline.** Amber on sepia is only about 1.6:1, so the 2 dp `brandInk` outline carries the 3:1 non-text contrast on every skin.

### 1.4 Typography

Both fonts are bundled under the **SIL Open Font License 1.1**. Ship them as static TTFs in `core/designsystem/src/main/res/font/`, Latin subset only (the app is English-only, KC-076), and add them to the app's licence list (UX-11). Do not use downloadable fonts (Law 9: offline).

- **Space Grotesk** (Medium 500, SemiBold 600): display and headlines, and the large numbers for distance and time.
- **Inter** (Regular 400, Medium 500, SemiBold 600): everything else.

Turn on tabular figures (`fontFeatureSettings = "tnum"`) for every distance, time and coordinate, so numbers don't jitter as they update.

| M3 role | Font / weight | Size / line height (sp) | Tracking | Used for |
| --- | --- | --- | --- | --- |
| displayLarge | Space Grotesk 500 | 64 / 72 | −0.5 | alarm clock time |
| displaySmall | Space Grotesk 500 | 40 / 48 | 0 | trip distance remaining |
| headlineLarge | Space Grotesk 600 | 32 / 40 | 0 | alarm title |
| headlineMedium | Space Grotesk 600 | 28 / 36 | 0 | disclosure title, large top bar |
| headlineSmall | Space Grotesk 600 | 24 / 32 | 0 | alarm distance value in arm form |
| titleLarge | Inter 600 | 22 / 28 | 0 | sheet titles |
| titleMedium | Inter 600 | 16 / 24 | 0.1 | card titles, list headlines |
| titleSmall | Inter 500 | 14 / 20 | 0.1 | skin names in picker |
| bodyLarge | Inter 400 | 16 / 24 | 0.15 | body copy |
| bodyMedium | Inter 400 | 14 / 20 | 0.15 | secondary copy |
| bodySmall | Inter 400 | 12 / 16 | 0.2 | captions, coordinates |
| labelLarge | Inter 600 | 14 / 20 | 0.1 | buttons, skin pill |
| labelMedium | Inter 500 | 12 / 16 | 0.3 | chips, badges |
| labelSmall | Inter 500 | 11 / 16 | 0.3 | attribution text |

Text containers never have a fixed height. At 200% font scale everything wraps or scrolls (Law 14).

### 1.5 Shape

| Token | Radius | Used for |
| --- | --- | --- |
| extraSmall | 4 dp | badges ("3D") |
| small | 8 dp | chips, text fields, snackbars |
| medium | 12 dp | list cards, preflight items, skin swatches |
| large | 20 dp | floating map cards (home card, trip card), alarm buttons |
| extraLarge | 28 dp | bottom-sheet top corners, dialogs |
| full | 50% | skin pill, circular map buttons, the "You" dot |

### 1.6 Elevation

| Level | Shadow elevation | Tonal | Used for |
| --- | --- | --- | --- |
| 0 | 0 dp | surface | full screens (Settings, disclosure) |
| 1 | 1 dp | surfaceContainerLow | bottom sheets (plus a top shadow) |
| 2 | 3 dp, plus 1 dp `outlineVariant` border | surface | all floating map chrome |
| 3 | 6 dp | primaryContainer | locate-me FAB |

### 1.7 Spacing and layout grid

- 4 dp base unit. Allowed steps: 4, 8, 12, 16, 24, 32, 48.
- Screen edge margin is **16 dp**. Sheet content padding is 24 dp horizontally and 16 dp vertically.
- Minimum touch target is **48 × 48 dp** (STD-ACCESSIBILITY rule 2), and alarm buttons are at least **64 dp** tall.
- Insets: `enableEdgeToEdge()`. Top chrome sits at `statusBars + 8 dp`. Bottom chrome sits at `navigationBars + 12 dp`. Use `WindowInsets.safeDrawing` everywhere; never hard-code a bar height.
- **Thumb zone:** every action used more than once a session (locate, 2D/3D, wake me, end trip, dismiss, snooze) sits in the bottom 45% of the screen. Only glanceable or rare controls go at the top (current skin, settings, compass).

### 1.8 Motion

Use Material 3 easing:

- emphasized decelerate `cubic-bezier(0.05, 0.7, 0.1, 1.0)` for enter;
- emphasized accelerate `(0.3, 0.0, 0.8, 0.15)` for exit;
- standard `(0.2, 0.0, 0.0, 1.0)` for state changes.

| Moment | Duration | Easing | Detail |
| --- | --- | --- | --- |
| Splash exit | 200 ms | emph. accelerate | icon scale 1.0 → 0.9 and fade out; the map fades in over 250 ms |
| Pin drop | 220 ms | emph. decelerate | marker translateY −24 → 0 dp and scale 0.6 → 1.0; one 400 ms ring ripple (radius 0 → 32 dp, alpha 0.6 → 0) |
| Sheet expand / collapse | 300 / 250 ms | emph. decel / accel | M3 bottom-sheet defaults |
| Trip card enter / exit | 250 / 200 ms | emph. decel / accel | slide 24 dp and fade |
| Skin pill label change | 150 ms | standard | crossfade |
| Locate-me camera | 600 ms | MapLibre `easeCamera` | zoom to at least 15 |
| 2D ↔ 3D camera | 500 ms | MapLibre `easeCamera` | tilt 0 ↔ 55°, keeping the KC-181 zoom rule |
| Settings push / pop | 300 ms | emph. decel | shared-axis X, 30 dp shift and fade |
| Trip-active dot pulse | 1600 ms loop | ease in-out | scale 1.0 ↔ 1.6 with fade |
| Alarm ring pulse | 1200 ms loop | ease in-out | scale 1.0 ↔ 1.06 |

**Reduced motion** (`LocalReducedMotion`, true when the in-app toggle is on **or** `Settings.Global.ANIMATOR_DURATION_SCALE == 0`) sets every duration above to 0 and replaces `easeCamera` with `moveCamera`. Loops stop on their first frame. Skin switches are never animated in any mode (STD-PERFORMANCE, skin switch ≤ 500 ms).

**Haptics:** `LongPress` on pin drop; `Confirm` (API 30+, otherwise `LongPress`) on a successful Start trip; `Reject` on a blocked pre-flight. There are no haptics on the alarm screen: the alarm's own vibration pattern is owned by AlertPort.

### 1.9 Iconography

**Material Symbols Rounded** (Apache-2.0): weight 400, grade 0, optical size 24, fill 0 by default and fill 1 for the selected or active state. Import only the icons used as vector drawables. Do not bundle the icon font.

The set: `layers` (skin), `settings`, `my_location`, `location_searching`, `location_disabled`, `navigation` (compass), `view_in_ar` (3D), `map` (2D), `alarm_add`, `alarm_on`, `alarm_off`, `snooze`, `edit`, `close`, `add`, `delete`, `arrow_back`, `directions_walk`, `directions_bike`, `directions_car`, `train`, `check_circle`, `error`, `warning`, `location_off`, `restart_alt`, `schedule`, `local_parking`, `explore`, `info`, `open_in_new`, `content_copy`, `share`, `policy`, `code`, `bug_report`, `dark_mode`, `motion_photos_off`, `cloud_off`.

Every icon-only button has a `contentDescription` that names the action (for example "Open map styles", not "Layers").

---

## 2. App icon and splash

### 2.1 Concept: "the moment ring"

A destination dot sits inside an open amber ring: the alarm distance drawn around a place. The ring has one gap, and in that gap sits a small teal dot: the traveller crossing into the ring at exactly the right moment. It reads as a dial, a target and a radius at once. It is original geometry, with no pin teardrop borrowed from any maps brand and no map art (Law 11, Law 12).

### 2.2 Adaptive icon layers

Use a 108 × 108 dp viewport, centre (54, 54). The safe zone is a circle of radius 33 dp, and all foreground art stays inside radius 30.

- **Background layer** `ic_launcher_background.xml`: solid `#0E1A24` (Ink). No gradient.
- **Foreground layer** `ic_launcher_foreground.xml`:
  - **Ring:** stroke `#FFB547`, width 6, round caps, no fill. A 300° arc of radius 24 with a 60° gap centred at 45° (upper right). Path: `M60.21,30.82 A24,24 0 1,0 77.18,47.79`.
  - **Destination dot:** a filled circle, `#FFB547`, centre (54, 54), radius 7.
  - **Traveller dot:** a filled circle, `#7DD3D8`, centre (70.97, 37.03), radius 5. This is the centre of the gap, on the ring's circle.
- **Monochrome layer** `ic_launcher_monochrome.xml` (Android 13 themed icons): the same three shapes, all `#FFFFFF` (the system tints them). The traveller dot becomes radius 4 so it separates from the ring caps.
- `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml` reference the three layers. minSdk 26 means no legacy PNG mipmaps are needed.
- **Notification small icon** `ic_stat_kairos.xml` (24 dp): the ring and the destination dot only, white, stroke 2.5. Set the notification colour to `#FFB547`. Use it for the trip FGS notification and every alert notification.
- **Play hi-res icon** (512 × 512 PNG): export the same layers flattened with a full-bleed Ink background. Play applies its own mask.
- `AndroidManifest.xml`: `android:icon="@mipmap/ic_launcher"` and `android:roundIcon="@mipmap/ic_launcher_round"`. The stock `@android:drawable/ic_dialog_map` is removed.

### 2.3 Splash (Android 12+ SplashScreen API via `androidx.core:core-splashscreen`)

- Starting theme `Theme.Kairos.Starting` (parent `Theme.SplashScreen`):
  - `windowSplashScreenBackground` is `#0E1A24` in **both** light and dark;
  - `windowSplashScreenAnimatedIcon` is `@drawable/ic_launcher_foreground`;
  - `windowSplashScreenIconBackgroundColor` is `#0E1A24`;
  - `postSplashScreenTheme` is `@style/Theme.Kairos`.
- `Theme.Kairos` has parent `Theme.Material3.DayNight.NoActionBar`. It has transparent system bars and `windowBackground` set to surface. It replaces `@android:style/Theme.Material.NoActionBar` on the application and is also set on `AlarmActivity`, which uses its own always-dark Compose scheme.
- **The icon is static.** There is no animated vector, because an animated vector would add start-up time and hurt the cold-start budget.
- **Keep-on-screen condition:** keep the splash until the first map style string has been produced (success or failure), **capped at 1000 ms** after `onCreate`. The cap protects STD-PERFORMANCE cold start.
- **Exit animation:** as in §1.8 (200 ms), or none under reduced motion.
- No branding image or wordmark on the splash.
- The alarm activity never shows a splash (it is not a launcher entry).

---

## 3. Information architecture and screens

```
Launcher → [Splash] → Map (home, guest, default skin)  ← no wall (J1)
   Map ├─ Skin pill ──▶ Skin picker sheet (non-modal)
       ├─ Settings ───▶ Settings ─┬▶ Map style (picker, full screen)
       │                          ├▶ Privacy ▶ Location consent
       │                          ├▶ About ▶ Attributions · Licences
       │                          └▶ Crash reports
       ├─ Long-press ─▶ Destination sheet ─▶ Arm form ─▶ Active trip card
       ├─ Locate-me / Wake me (first time) ─▶ Disclosure ─▶ System prompt
       └─ First run only: Welcome card (non-blocking)
AlarmActivity (separate task, over the lock screen): Arrival · Location lost · Interrupted · Still travelling
```

Navigation uses one activity, a Compose `NavHost` with routes `map`, `settings`, `settings/style`, `settings/privacy`, `settings/about`, `settings/licences` and `settings/crash`, plus the disclosure as a full-screen route `disclosure`. System back always works: it collapses a sheet first, then pops a route.

### 3.1 First run: the welcome card (no onboarding wall)

DISC-USER-JOURNEYS J1 (Frozen) says the app "opens straight onto the map … no onboarding wall", and its Recommendations say "Remove: any onboarding wall". FEAT-LOCATION-CONSENT §3 triggers the disclosure on the **first location-dependent action**. So:

- **There is no carousel, no pager and no up-front disclosure.** A multi-page onboarding or a disclosure at launch would be a behaviour change to J1 and FEAT-LOCATION-CONSENT §3: **needs spec revision**. It is not built.
- On the first launch only (pref `welcomeSeen = false`), a **welcome card** floats at the bottom, in the home-card slot (§3.2):
  - leading: the brand ring glyph, 40 dp;
  - title (titleMedium): "Never miss your stop";
  - body (bodyMedium, at most 3 lines): "Drop a pin, choose a distance, and rest. Kairos rings when you're close, whatever the route or delays.";
  - actions (right-aligned): "Got it" (TextButton). Once FEAT-DEMO-TRIP ships, add "Watch a demo" (FilledTonalButton), which runs `DemoTripApi.play()`.
- The map stays fully interactive behind it, with no scrim. Long-pressing the map dismisses the card and proceeds as normal. Dismissing sets `welcomeSeen = true`.
- *(2026-12-16, FEAT-GUIDED-TOUR v1.0.0)* The welcome card also offers **"Show me around"**, an opt-in spotlight tour; Settings › About has "Show the tour". It is not an onboarding wall (KC-294).
- After the welcome card, the **pin hint** (§3.2) takes the slot until the first trip is armed.

### 3.2 Home map

> **Amended by the layout rework (owner request, 2026-12-14; DIV-015).** The top row is now a persistent **search bar** (48 dp, full shape, search icon and the mode's placeholder, at most 560 dp wide; disabled with "Search is off during a trip" while a trip runs), then a 48 dp **map style** button (layers icon; tap opens the picker; the swipe and the "Next/Previous map style" actions move here from the skin pill), then Settings. The **travel mode** button moves to the top of the right rail, above 2D/3D and locate-me. In **landscape** the bottom slot is at most 480 dp wide, anchored to the start edge beside the rail, and scrolls within the height between the top bar and the bottom; bottom sheets are capped at 480 dp. The text below describes the original layout.

> **Amended again (owner request, 2026-12-14, second round).** (1) The map style control is the **skin pill** described below again (layers icon, name with ellipsis, 3D badge, `expand_more`; swipe, tap and TalkBack actions unchanged), min width 104 dp, at most 45% of the row (220 dp cap), between the search bar and Settings. The search bar gives way: when its placeholder does not fit it shows "Search" ("Search is off" during a trip; TalkBack reads the full words). On rows under 320 dp, or at a font scale of 150% and more, the pill takes its own row under the search bar (up to 70% wide). (2) Tapping the search bar opens a **full-screen search panel** (not a bottom sheet): the field (back arrow "Close search", placeholder of the mode, ✕ "Clear search") is pinned at the top under the status bar; the hint, notice, results (category icons, dedupe) and attribution list top-down below it; the panel ends at the keyboard (imePadding) and the results scroll in the height left. System back or the arrow closes it; picking a result drops the pin. Field and results are at most 560 dp wide, at the start edge in landscape. Status-bar icons follow the app theme while it is open.

> **M3 (2026-12-14; DIV-017).** The search panel's field also holds the travel mode: a 48 dp icon button at the trailing end, before ✕ "Clear search" (the back arrow keeps the leading slot), with the rail button's TalkBack words and menu. FEAT-COMMUTE-MODE v0.1.1 §3 records the rail and in-field placement (KC-246).

> **S1 (2026-12-14; FEAT-ERRAND-TRIP §2–3; DIV-018).** Search is no longer off during a trip: the bar is the same as before a trip (the running trip's mode sets its placeholder and the mode in the field, which changes the trip's mode like the rail button). Opening it hands the camera to the user; locate-me resumes following. A result picked during a trip opens a **place card** in the bottom slot (in place of the trip widget until closed): the name, the straight-line distance, "It joins this trip with its own alarm." and one main action, **"Add as stop N"** (off at 10 stops, with "Up to 10 stops per trip"); ✕ "Close place" or back closes it. There is no 'Wake me here' (it would replace the trip) and no 'Route' (DIV-018). "Add as stop" opens the same new-stop editor as the long-press "Add stop here?", named after the place. If the stop does not reach the trip with all its alarms, a dialog "Stop not added" says its alarm is not set.

The map is full-bleed and edge-to-edge. Layout, top to bottom:

**Top row** (y = `statusBars + 8 dp`, height 48 dp, side margins 16 dp):

- **Skin pill**, left-aligned. It is a `Surface` with shape full, level-2 elevation, height 48 dp, horizontal padding 16 dp leading and 12 dp trailing, min width 120 dp, max width 60% of the screen width. Content:
  - `layers` icon, 20 dp;
  - 8 dp gap;
  - the skin display name in labelLarge, one line with ellipsis;
  - 4 dp gap;
  - a "3D" badge (labelMedium, extraSmall shape, secondaryContainer) only for 3D skins with 3D active;
  - `expand_more`, 18 dp.

  Tap opens the skin picker (§3.3). A **horizontal swipe** on the pill (fling of more than 48 dp, or velocity above 600 dp/s) switches to the next or previous skin in catalogue order. This is the "swipe strip" that FEAT-SKINNED-MAP §3 requires. Semantics:
  - contentDescription: "Map style: <name>. Double-tap to open map styles.";
  - custom accessibility actions: "Next map style" and "Previous map style".
- **Settings button**, right-aligned: a circular `Surface`, 48 dp, level 2, `settings` icon, contentDescription "Settings".
- The current "Kairos" title, the inline 2D switch, the chip row and the "Tilt with two fingers…" hint are **removed**. The camera tilts automatically (KC-181).

**Compass:** a circular 48 dp level-2 button, right-aligned, at `top row bottom + 12 dp`. It appears (150 ms fade) only when the bearing is not 0, and shows the `navigation` icon rotated to −bearing. Tap resets the bearing to 0; in 2D it also resets the tilt to 0. contentDescription: "Reset map to north". MapLibre's built-in compass is disabled.

**Right rail** (right margin 16 dp, stacked upwards from the bottom chrome with 16 dp clearance, 12 dp between items):

- **Locate-me FAB**, 56 dp, M3 `FloatingActionButton`, level 3, primaryContainer. Icon states:
  - `location_searching` while waiting (with a 2 dp circular progress ring around the icon, 15 s timeout);
  - `my_location` with fill 0 normally;
  - `my_location` with fill 1 while the camera follows "You" (trip mode);
  - `location_disabled` when access is denied.

  contentDescription: "Show my location". During a trip it reads "Follow my location" or "Stop following".
- **2D/3D toggle**, 48 dp, circular level-2 surface. It shows **only for 3D skins**. Icon `view_in_ar` when 3D is active and `map` when flat, with a 10 sp label below the icon ("3D" or "2D"). Tap toggles `MapSettings.flat` and drives the camera per KC-181. contentDescription: "Switch to flat 2D view" or "Switch to 3D view".

**Bottom slot** (bottom = `navigationBars + 12 dp`, side margins 16 dp). Exactly one occupant at a time, in this priority order:

1. the active trip card (§3.6);
2. the destination sheet (§3.4, a bottom sheet rather than a card);
3. the welcome card (§3.1);
4. the **pin hint card**: shape large, level 2, min height 64 dp, padding 16 dp, with:
   - leading: `alarm_add` in a 40 dp secondaryContainer circle;
   - text (bodyMedium): "Long-press the map where you want to be woken.";
   - trailing: a `close` icon button, 48 dp, contentDescription "Hide tip".

   It shows until the first trip is ever armed **or** it is closed (pref `pinHintDone`). After that the slot is empty.

**Attribution:** the MapLibre attribution control stays **enabled** (STD-SKINS rule 4). It is positioned bottom-start with left margin 16 dp and bottom margin equal to the top edge of the current bottom-slot occupant plus 8 dp (or `navigationBars + 8 dp` when the slot is empty). It is tinted onSurfaceVariant. Next to it, at 4 dp, a level-2 opaque pill (height 24 dp, horizontal padding 8 dp) shows "© OpenStreetMap" in labelSmall. Tapping either opens the attribution dialog. The MapLibre logo stays off. **The attribution must move whenever a sheet or card changes height.** Update the margins from the measured height of the bottom-slot occupant; never leave it underneath one.

**Map content padding:** set MapLibre padding (top 72 dp, bottom equal to the bottom-slot height plus 16 dp) so that locate-me and the destination centre in the visible area.

**Markers** (fixed colours, §1.3):

- **"You":** an 18 dp `brandTeal` dot with a 3 dp white ring and a 1 dp Ink outer outline. A translucent teal (20%) accuracy halo is drawn when the accuracy is above 30 m. Label chip "You".
- **Destination (quest marker):** the brand ring motif. A 28 dp open amber ring (stroke 4 dp, with a 2 dp Ink outline on both edges) around a 10 dp amber dot. Label chip "Destination", or the destination label. The shape (ring versus dot) distinguishes it from "You", not the colour alone (STD-ACCESSIBILITY rule 3; DIV-004 stays satisfied).
- **Label chips:** opaque surface, small shape, labelMedium, 1 dp outlineVariant border, 6 dp below the marker.

### 3.3 Skin picker sheet

A **non-modal** bottom sheet (`BottomSheetScaffold` sheet, no scrim), so the map stays visible and the attribution rides above it. It opens to wrap content (about 360 dp). Top corners 28 dp, with a drag handle of 32 × 4 dp.

- Header row: title "Map style" (titleLarge), and a trailing `close` icon button (contentDescription "Close map styles").
- **A two-column grid** of preview cards, 12 dp gutters, 24 dp side padding. Each card:
  - **Swatch:** a 4:3 aspect ratio, medium shape. It is an **abstract preview drawn in Compose from `meta.json` accents**. It is never a map render or a screenshot, so it carries no boundary or attribution risk (Law 12, STD-COMPLIANCE 6). Recipes:
    - *Terrain Sepia:* land `#E9DCC0` fill, a water blob `#1F3A4D` in the lower-left third, and three curved road strokes `#7A5C3A` (2 dp, 1.5 dp and 1 dp).
    - *Vertical Night:* `#0B1020` fill, five isometric extruded rectangles outlined in `#22E3F2` (1 dp), and one magenta `#FF3EA5` road stroke (2 dp).
    - *Cube 3D:* `#7CB342` fill, four isometric cubes in `#5D8C2B` with lighter top faces, and a water strip `#3F76E4`.
    - *Tactical Grid:* `#C8C2A3` fill, grid lines `#3B3B30` at 20% alpha every 12 dp, and one road stroke `#C2A23A` (2 dp).
  - A "3D" badge at the top-right of the swatch (8 dp inset) for 3D skins.
  - The name below the swatch in titleSmall, 8 dp gap, at most 2 lines.
  - **Selected state:** a 3 dp primary border on the swatch, plus a `check_circle` icon (fill 1, primary, 20 dp) at the top-left. The semantics are `selected = true` with role `RadioButton`, and contentDescription "<name>, 3D map style" or "<name>, flat map style".
- Tapping a card **applies the skin live** and keeps the sheet open, so the user can compare. The camera, the alarms and the pin are preserved (FEAT-SKINNED-MAP §3; DOM-MAP Invariant 4). Settings `defaultSkin` is written.
- **Order** (DISC-FEATURE-INVENTORY C2): Terrain Sepia, Vertical Night, Cube 3D, Tactical Grid.
- **Display names** come from a single `SkinNames` table in `feature/map/ui` (working names; the owner may rename, §5): `terrain-sepia` → "Terrain Sepia", `vertical-night` → "Vertical Night", `cube-3d` → "Cube 3D", `tactical-grid` → "Tactical Grid". The 3D-ness is shown by the badge, never by a " · 3D" suffix. The `skinWorkingName()` title-casing helper (which produced "Cube 3d") is deleted.

### 3.4 Destination pin and sheet

- **Long-press** anywhere when no trip is active: `LongPress` haptic, the pin-drop animation, and the **destination sheet** opens in its collapsed state (non-modal, wrap content, about 220 dp). Long-pressing again moves the pin, and the sheet stays open. During a trip, long-press does nothing (as today).
- **Collapsed content** (24 dp side padding):
  - Row: the brand-ring glyph (24 dp); title "Dropped pin" (titleLarge; later slices put the place name here); a trailing `close` icon button, contentDescription "Remove pin".
  - Distance line (bodyMedium, onSurfaceVariant):
    - "12.4 km away in a straight line" when a fix is known;
    - otherwise a TextButton "Show distance from me". This is a location-dependent action, so the disclosure appears the first time (FEAT-LOCATION-CONSENT §3).
  - Coordinates (bodySmall, tabular): "23.02341° N, 72.57136° E". Display only, never logged (STD-CODE rule 5).
  - **Primary button:** "Wake me here", full width, 56 dp, filled, leading `alarm_add`. contentDescription: "Set arrival alarm for Dropped pin" (the STD-ACCESSIBILITY example). Tap expands the sheet into the arm form (§3.5).

### 3.5 Arm-trip form (inside the expanded destination sheet)

> **Amended by the owner proxy (2026-12-16, release 1.0.0 bug bash; DIV-029, KC-305).** (1) **Width:** in portrait, every bottom sheet and the home bottom slot are capped at **560 dp**, centred (landscape stays 480 dp at the start edge, §3.2). (2) **Errand plan:** the plan sheet opens half-height like the arm form (UX-19), with the expand button in the handle row; a drag down from half height closes it (FEAT-ERRAND-TRIP v0.3.0). (3) **Credit at full height:** while a sheet leaves at least 44 dp of map above it, the "i" control and the "© OpenStreetMap" pill ride above the sheet's top edge (§3.2 Attribution). When a sheet is at full height and leaves less than that, the sheet's handle row shows a "© OpenStreetMap" text button (labelSmall, onSurfaceVariant, 48 dp target, TalkBack "Map credits") at the start edge; it opens the same attribution dialog. The credit is never absent while any map shows (R11; STD-SKINS rule 4). (4) **Copy:** the order label when the user's order stays is "No shorter order found by road" (ADR-0012 v0.2.0); the R4 dialog for several stops is titled "You're already within range of N stops", lists one line per stop ("Stop 2 · Pharmacy: within 500 m, rings at about 150 m"), and ends "Change the distance, or arm anyway. Each stop will then ring at the distance shown."

The sheet expands to fill the screen up to `statusBars + 24 dp`. The body scrolls, and the bottom action bar is sticky. Behaviour is exactly FEAT-ARRIVAL-ALARM §3 (R22, R26, R4, the 0.2–50 km range). This section restyles it only.

- **Header:** an `arrow_back` icon button (contentDescription "Back to pin"), then the title "Wake me near Dropped pin" (titleLarge, wraps).
- **"How are you travelling?"** (titleMedium), then a M3 `SingleChoiceSegmentedButtonRow` with four segments, each icon plus label: Walk (`directions_walk`), Cycle (`directions_bike`), Road (`directions_car`) and Rail (`train`). The default stays **Rail**, as in the current code. At a font scale of 1.5 or more it becomes a 2 × 2 grid of `FilterChip`s, each 48 dp tall.
- **"Alarms"** (titleMedium), with the helper text (bodySmall): "Each alarm rings once when you're within its distance of the destination."
- **Alarm card**, one per alarm. surfaceContainer, medium shape, 16 dp padding, 12 dp between cards.
  - Row:
    - a 28 dp circular badge with the index (labelLarge, secondaryContainer);
    - 12 dp gap;
    - the value in headlineSmall, tabular: "10 km", "2.5 km" or "800 m";
    - spacer;
    - an `edit` icon button (contentDescription "Type a distance for alarm 1"), which opens a dialog with a decimal `OutlinedTextField` in km and the supporting text "Between 0.2 and 50 km";
    - a `delete` icon button, only when there are 2 or more alarms (contentDescription "Remove alarm 1").
  - A **log-scale slider** from 0.2 to 50 km. Snap to 0.1 km below 1 km, 0.5 km from 1 to 10 km, and 1 km above 10 km. Semantics: the `stateDescription` is the formatted value. TalkBack increments by one snap step.
  - Under the first card only, when a suggestion exists: "Suggested for this trip: 8 km" (bodySmall), with a "Use" TextButton.
  - Invalid value: the card border turns error, with supporting text "Choose between 0.2 and 50 km".
- **"Add another alarm"**: an `OutlinedButton` with a leading `add` icon. The new alarm defaults to the smaller of 2 km and half the current smallest, with a minimum of 0.2 km. There is no UI cap on the count (the spec sets none).
- **Pre-flight results**: shown only after Start is pressed and a check failed. The section title is "Before you go" (titleMedium). Each finding is a `ListItem` on surfaceContainer:
  - BLOCK: leading `error` (fill 1, error colour).
  - Warning: leading `warning` (fill 1, secondary).
  - headline: the sentence from `PreflightText`, capitalised, ending with a full stop.
  - trailing: a "Fix" TextButton when a fix intent exists.
  - Pressing Start again reruns every check (R26).
- **Warnings-only result:** the trip must not start silently past a warning the user never saw. When only warnings remain, the findings show and the primary button label becomes **"Start anyway"**. A second tap starts the trip. This shows the "degrade with a warning" text that FEAT-ARRIVAL-ALARM §3 already requires; the outcome is unchanged.
- **Sticky action bar** (surface, a top 1 dp outlineVariant divider, padding 16 dp, plus the navigationBars inset): "Start trip", full width, 56 dp, filled, leading `alarm_on`. contentDescription: "Start trip with alarms at 10 km and 2 km". It is disabled while any value is invalid.
- **R4 dialog** (unchanged behaviour, new copy):
  - title: "You're already within 10 km";
  - text: "Change the distance, or arm anyway. It will then ring when you're about 0.5 km away.";
  - confirm: "Arm anyway";
  - dismiss: "Change distance".
- **On success:** the sheet closes, the `Confirm` haptic fires, the trip card enters, and the camera fits "You" and the destination with 64 dp padding (or jumps, under reduced motion).
  > **Amended by the owner proxy (2026-12-17, bug 19; DIV-032, KC-327).** The start framing is the trip follow-fit of §3.6: "You" and the **next stop** (the destination, or an errand's next stop), with the proportional fit padding (bug 16) and at most zoom 16. With no fix yet it centres the stop at zoom 12, and the first fix brings in the follow-fit.
- **Failure to start the service:** replace the `Toast` with an error-coloured snackbar, "Couldn't start the trip. Try again.", with a "Details" action that shows the recorded text.

### 3.6 Active-trip state

> **Amended by the layout rework (owner request, 2026-12-14).** Once a trip runs, the bottom slot shows a **collapsed trip widget**: the amber border and pulsing dot, the destination (or "Next stop: <name>"), the straight-line distance with the next alarm (or "stop N of M"), and two 48 dp actions, "End trip" (the same confirm dialog) and "Show trip details". A tap expands it to the full card below, which gains "Hide trip details". It starts collapsed for each new trip and keeps its state across rotation. The card below is otherwise unchanged.

**The trip card** occupies the bottom slot. Shape large, level 2, with a **1.5 dp `brandAmber` border** in place of the outlineVariant (the one place chrome uses amber, so the armed state is visible at a glance). The card is not draggable or dismissable. Padding 16 dp.

- **Row 1:**
  - a "Trip active" pill: labelMedium, secondaryContainer, with an 8 dp `brandAmber` dot that pulses (§1.8);
  - spacer;
  - the destination label (labelLarge, ellipsis).
- **Row 2:** the distance in displaySmall, tabular: "12.4 km". Then "to destination" (bodyMedium, onSurfaceVariant) on the baseline.
  - This is the **straight-line** distance from the latest fix (Law 2).
  - Format: under 1 km in whole metres rounded to 10 ("850 m"); 1–10 km with one decimal; 10 km and over in whole km.
  - With no fix yet: "Waiting for location…" in titleMedium, plus a 16 dp progress ring.
- **Row 3** (bodyMedium): "Next alarm at 10 km · rings in about 2.4 km". After the next alarm has rung and been dismissed: "Next alarm at 2 km". When every alarm has rung: "All alarms have rung".
- **There is no ETA or time estimate.** The alarm is distance-based by Law 2, and a time estimate would imply a promise the app does not make. Adding one needs a spec revision of FEAT-ARRIVAL-ALARM. **Not built.**
- **Row 4** (12 dp gap):
  - "Edit alarms": FilledTonalButton, leading `edit`. Shown once UX-15 is built.
  - "End trip": OutlinedButton, error-coloured text and border, leading `close`.
  - **End-trip confirm dialog:** title "End this trip?"; text "Your armed alarms will be turned off."; confirm "End trip"; dismiss "Keep trip".
- **Debug builds only** (`BuildConfig.DEBUG`): a 32 dp row below, "Developer · simulate", which expands to `AssistChip`s for 30, 100 and 300 km/h and "Stop". This is the KC-176 simulator, unchanged. **Release builds show nothing.**
- **Camera:** during a trip the map follows "You" until the user pans. The locate-me FAB then shows fill 0, and tapping it resumes following.
  > **Amended by the owner proxy (2026-12-17, bug 19; DIV-032, KC-327).** "Follows You" means a **follow-fit**: the camera keeps "You" and the next stop in view together and moves only when one of them would leave the visible area, or when the frame is more than one zoom level wider than the fit (so it closes in as you approach), never past zoom 16. A glance always shows where you are against where you are going, for a walker or a rail passenger alike, with no tap. Following starts with the trip, from the start frame (no hold), and for a restored trip. Any pan, pinch or search hands the camera to the user (KC-233); locate-me ("Follow my location") resumes the follow-fit at once. While turn-by-turn guidance runs, its bearing-and-tilt follow camera replaces the follow-fit (FEAT-TURN-BY-TURN §3, DOM-MAP v1.1.0), and "Start guidance" turns following on even after a pan. When guidance stops, the follow-fit returns. Under reduced motion every move jumps.
- **The FGS notification** (TripService) stays the reliable surface when the app is closed. Restyle it:
  - small icon `ic_stat_kairos`, colour amber;
  - title "Trip to <label>";
  - text "12.4 km to go · next alarm at 10 km" (J3 step 6: live distance and next alarm);
  - an action "End trip";
  - `setOnlyAlertOnce(true)` and `setSilent(true)` on updates, at most one update per fix.

### 3.7 Alarm screen (AlarmActivity)

The screen is always dark (`alarmBg`), whatever the app theme. It is full-screen and edge-to-edge, with content inside the safeDrawing insets and 24 dp margins. It keeps `showWhenLocked` and `turnScreenOn` (already in the manifest). The screen stays on while it is showing. Behaviour, sound and vibration belong to AlertPort and are unchanged (FEAT-ARRIVAL-ALARM §3; STD-ACCESSIBILITY rule 1).

Layout, top to bottom:

1. **Clock** (top 20%): the current time in displayLarge, `alarmOn`, tabular, 12/24 h per the system. Below it the date in labelLarge, `alarmMuted`: "Wed, 9 Dec".
2. **Moment ring** (centred, 200 dp): the brand ring motif drawn large.
   - Stroke 10 dp, in the kind's accent colour.
   - It pulses per §1.8, or stays static under reduced motion.
   - A 56 dp icon sits inside.
   - **Kinds differ by shape, not colour alone:**
     - Arrival: a solid amber ring with an `alarm` icon.
     - Location lost: a **dashed** coral ring (12 dp dashes, 8 dp gaps) with a `location_off` icon.
     - Interrupted: a coral ring with a 90° gap at the top and a `restart_alt` icon.
     - Still travelling: a teal (`#7DD3D8`) ring with a `schedule` icon.
3. **Title** (headlineLarge, centred, `alarmOn`): from `AlertText.title`. The semantics include `heading()` and a polite `liveRegion`.
4. **Detail** (bodyLarge, `alarmMuted`, centred, at most 3 lines):
   - Arrival: "Within 10 km of Dropped pin". Add "Now 9.6 km away" when known. Add "1 more alarm armed (2 km)" when others remain (R2).
   - Other kinds: from `AlertText.body`, unchanged.
5. **Actions** (bottom, thumb zone, 12 dp apart, full width, shape large):

| Kind | Upper button | Lower (bottom-most) button |
| --- | --- | --- |
| Arrival | **Dismiss**, filled `brandAmber`, Ink text, 64 dp, icon `alarm_off`, cd "Dismiss arrival alarm" | **Snooze 2 min**, tonal `#212A35`, white text, **72 dp**, icon `snooze`, cd "Snooze arrival alarm for 2 minutes" |
| Location lost | (none) | **I'm awake**, filled `alertCoral`, `onAlertCoral` text, 72 dp |
| Interrupted | (none) | **Open Kairos to resume**, filled `alertCoral`, 72 dp. Before unlock, the label is "Unlock to resume" and the action opens after unlock (as today) |
| Still travelling | **End trip**, outlined white, 64 dp | **Keep trip**, filled teal `#7DD3D8`, Ink text, 72 dp |

- **Why Snooze is bottom-most and biggest on Arrival:** a half-asleep thumb mash should cost two minutes, never the stop. Dismiss stays one deliberate tap away. The snooze length stays the fixed 2 minutes (FEAT-ARRIVAL-ALARM §3, DOM-TRIP Invariant 12). A user-set length **needs spec revision** and is not built.
- **"End trip" on Still travelling** sends the existing `ACTION_END`. The user can end a trip at any time (R2), so this is no behaviour change, and the app still never auto-ends a trip (R24).
- **Input guard:** taps are ignored for 500 ms after the screen is first drawn, to prevent pocket and wake-up mis-taps. TalkBack actions are not delayed.
- **At 200% font scale** the column scrolls. Buttons keep their minimum heights, and the clock drops to displaySmall when the height is under 640 dp.
- No swipe-to-dismiss and no slide gestures: plain buttons work with TalkBack and when half asleep.

### 3.8 Prominent location disclosure

This is a full-screen route. It is not a dialog, and tapping outside or using the back gesture means **Not now**. It is shown before **any** system location prompt (Law 3; STD-COMPLIANCE rule 2; FEAT-LOCATION-CONSENT §3).

- Top inset plus 32 dp: a 96 dp illustration of the brand ring with the teal traveller dot (static).
- Title (headlineMedium, `heading()`): **"Kairos uses your location"**.
- Lead (bodyLarge): "Kairos collects location data for these features:"
- A list of four rows, each a 24 dp icon (primary) plus bodyLarge text. The spec requires all four to be named:
  - `alarm`: "**Arrival alarms**, to wake you when you're near your destination."
  - `my_location`: "**Locate me**, to show where you are on the map."
  - `local_parking`: "**Parking**, to remember where you parked, when you use it."
  - `explore`: "**Exploration map**, to reveal places you visit, if you turn it on."
- **Callout card** (secondaryContainer, medium shape, 16 dp padding, bodyMedium, leading `info`): "During a trip you start, Kairos collects location even when the app is closed or not in use, until the trip ends. It never collects location in the background otherwise."
- bodyMedium, onSurfaceVariant: "Your location history stays on this device. You can withdraw this consent at any time in Settings › Privacy."
- **Sticky bottom:**
  - "Continue": filled, full width, 56 dp.
  - "Not now": a TextButton, full width, 48 dp.
- Content scrolls at large font sizes. The buttons never scroll off.
- **Copy rule:** the word "location", all four feature names and the trip sentence must stay. The DoD review against KC-092 is done by this proxy for the copy above. Later edits need a new proxy review.

### 3.9 Settings

This is a full screen with a M3 `LargeTopAppBar`, titled "Settings", with a back arrow. List items are 56 dp minimum, with section headers in labelLarge (primary) and 24 dp above each header.

1. **Map**
   - "Map style": supporting text is the current name. It opens `settings/style`, the same grid as §3.3 rendered full-screen.
   - "Flat 2D for 3D styles": a `Switch` (`MapSettings.flat`). Supporting text: "Smoother on older phones." When `DeviceClass.prefers2D` is true, also show "Recommended for this phone".
2. **Appearance**
   - "Theme": a segmented control with System (default), Light and Dark.
   - "Reduce motion": a `Switch`. Supporting text: "Turns off map and screen animations. Always on when system animations are off." When the system scale is 0, the switch shows on and is disabled.
3. **Alarms**
   - "Snooze": a read-only row, "2 minutes".
   - "Alarm readiness" (UX-20): one row each for Notifications, Full-screen alarms, Alarm volume and Precise location. Each shows its status (`check_circle` or `warning`) and a "Fix" action. It reads the same inputs as pre-flight; it changes nothing.
4. **Privacy**
   - "Location consent": supporting text "Agreed on 9 Dec 2026" or "Not agreed", from `ConsentApi.current`.
     - Trailing: a "Withdraw" TextButton when the consent is in force.
     - Confirm dialog: title "Withdraw location consent?"; text "Kairos will stop collecting location. You'll see this notice again the next time you use a location feature. To also remove Android's permission, open system settings."; confirm "Withdraw"; a neutral "Open system settings" (app details intent); dismiss "Cancel".
     - The effect is exactly FEAT-LOCATION-CONSENT §3: acquisition stops, and a ConsentRecord with `withdrawnAt` is written. This closes **DIV-005**.
     - **While a trip is active**, "Withdraw" is disabled, with the supporting text "End your trip to withdraw". FEAT-LOCATION-CONSENT §3 does not define in-app withdrawal mid-trip. Blocking it avoids an undefined state on the alarm path (Law 1). The implementer records this as an open question in the PR and in DIV-005's resolution note, for the spec owner. Withdrawal effects are not changed.
   - "Privacy policy": opens the GitHub Pages policy (`open_in_new`).
5. **About**
   - "Version": "1.0.0 (code)". Long-pressing it copies the text.
   - "Map data and credits": opens `settings/about`, which lists:
     - "Map data © OpenStreetMap contributors, ODbL", with a link;
     - "Tiles by OpenFreeMap" and "Schema by OpenMapTiles";
     - "Terrain: Terrain Tiles (Mapzen / AWS Open Data) and their providers";
     - "Concept inspired by MapShifter" (STD-COMPLIANCE rule 6; Law 11);
     - "Fonts: Inter and Space Grotesk, SIL Open Font License 1.1";
     - "Icons: Material Symbols, Apache License 2.0".
   - "Open-source licences": a generated list (the AboutLibraries Gradle plugin, Apache-2.0). The implementer confirms it against the STD-CODE dependency denylist first.
   - "Source code and specs": the public repository (KC-112), `open_in_new`.
6. **Diagnostics**
   - "Crash reports": supporting text "1 saved report" or "None". It opens `settings/crash`, with the report in monospace bodySmall (horizontal scroll) and the actions "Copy", "Share" (`ACTION_SEND` text/plain, user-initiated) and "Delete". Empty state: a `check_circle` icon and "No crash reports".
7. **Developer** (debug builds only): the simulator and debug toggles. It is absent from release builds.

### 3.10 Error, empty and transient states

- **Toasts are banned.** Every transient message is an M3 `Snackbar` anchored 8 dp above the bottom slot. Small shape; it uses inverseSurface.
- **The map couldn't load** (style failure): a full-screen state on surface, vertically centred, 24 dp margins:
  - a 64 dp `map` icon in onSurfaceVariant;
  - title (titleLarge) "The map couldn't load";
  - body (bodyMedium) "Check your connection and try again. Your trip and alarms are not affected.";
  - "Try again" (filled);
  - a "Details" TextButton that expands the technical string (monospace) with "Copy".

  If a trip is active, the trip card **still renders** over this state, so "End trip" stays reachable (Law 1).
- **Crash on the previous run:** no longer a full-screen takeover. The map loads, and a **modal** bottom sheet (with scrim) shows:
  - a `bug_report` icon;
  - "Kairos closed unexpectedly last time";
  - "The report contains no location or personal data.";
  - "Share report" (filled), "View" (opens `settings/crash`) and "Dismiss".

  Dismissing keeps the report under Settings › Crash reports until it is deleted. It is still never silent (KC-175).
- **Locating:** the FAB shows a progress ring. After the 15 s timeout, a snackbar says "Couldn't find your location. Is location on?" with the action "Settings" (`ACTION_LOCATION_SOURCE_SETTINGS`).
- **Location denied** (J1 step 3): an `AssistChip` 8 dp above the bottom slot, left-aligned: `location_disabled`, "Location off · Enable". Tap runs the disclosure-then-permission flow. Browsing, skins and the pin all stay usable.
- **Permanently denied** (FEAT-LOCATION-CONSENT §7): a dialog with title "Location permission is off", text "Turn it on for Kairos in Android settings to use alarms and locate me.", confirm "Open settings" (app details), dismiss "Not now".
- **Offline** (UX-18; DOM-MAP §8): a pill under the top row, centred: `cloud_off`, "Offline · showing saved map areas", level 2. It shows while `ConnectivityManager` reports no validated network, and hides 1 s after the network returns.
- **Approximate location only:** this is handled in pre-flight (R26). There is no extra home UI.

> **Amended by the owner proxy (2026-12-15, EVD-101, KC-283, KC-286).** UX-17 also shows an "Approximate location · Make precise" chip (with "Not now", which hides it until access changes), "Finding your location…" while waiting for a fix, and "Location is out of date" when the fix is older than 60 s on a trip or 10 min off one ("Update" only off a trip). A declined or withdrawn consent counts as "Location off" (DIV-027). The accuracy halo (§3.2) draws from 8 m. While the arm form or edit form is open, the camera frames the largest alarm circle, and the form leaves it visible (UX-19; KC-285).

---

## 4. User stories

Priority:

- **P0:** must ship before the Play launch.
- **P1:** strongly wanted for launch, and may follow in the next update.
- **P2:** polish.

"**Spec touch**" marks a story that touches a Frozen spec's behaviour path. Every such story here is a looks-only change on top of unchanged behaviour, unless it says **needs spec revision**. In that case only the compliant part is built.

Verification uses a device screenshot and/or `adb shell uiautomator dump` on the A142 (px = dp × 2.34). TalkBack checks are manual.

### UX-01 · Design system and theme (P0)

As a user, I want a consistent, polished look across every screen, so that Kairos feels trustworthy enough to run my alarm.

- `Theme.kt` defines §1.2 light and dark schemes, the §1.4 typography with bundled Inter and Space Grotesk, and the §1.5 shapes. Dynamic colour is off.
- The manifest application theme is `Theme.Kairos`. No screen shows the platform default dialog or button styling (checked by screenshot of each route).
- No surface carrying text uses alpha below 1.0 (code search for `.copy(alpha` on surfaces finds none).
- The theme follows the system dark setting by default. In Settings, Light and Dark override it (screenshots in both).
- Every floating map element shows a 1 dp border and a shadow: a screenshot over Vertical Night in dark theme shows a visible edge on the skin pill and the cards.

### UX-02 · Adaptive app icon (P0)

As a Play user, I want a distinctive icon on my home screen, so that I can find Kairos and it looks like a real product.

- The launcher shows the §2.2 moment-ring icon. `ic_dialog_map` appears nowhere in the merged manifest.
- `mipmap-anydpi-v26/ic_launcher.xml` declares the background, foreground and monochrome layers. On Android 13+ with themed icons on, the icon is tinted (screenshot).
- The foreground art lies within a 30 dp radius of the centre of the 108 dp viewport. It is not clipped under the circle, squircle or square masks (screenshots with two launcher shapes, or the Android Studio preview exported).
- The trip notification and alert notifications use `ic_stat_kairos` (screenshot of the shade).
- A 512 × 512 PNG export exists in `docs/ux/assets/` for the store listing.

### UX-03 · Splash screen (P0)

As a user opening the app, I want a clean branded launch with no white flash, so that the first second feels intentional.

- A cold start shows the Ink (`#0E1A24`) background with the centred moment-ring icon in both system themes (screen recording frames).
- The splash dismisses when the style is ready or at 1000 ms, whichever comes first. A Macrobenchmark cold start stays ≤ 2.0 s on mid-range (STD-PERFORMANCE; no regression of more than 10%).
- With system animations off, the splash exits with no animation.
- No white or default-theme frame appears between the splash and the map (frame-by-frame recording).

### UX-04 · Home map layout and chrome (P0)

As a traveller, I want the map clear and the controls where my thumb is, so that I can use Kairos one-handed on a bus.

- The top row matches §3.2: the skin pill is at the left and the Settings button at the right. Both are 48 dp tall, with top = status-bar inset + 8 dp. The "Kairos" title, the inline 2D switch, the chip row and the "Tilt with two fingers…" text are gone. A UI dump finds no text "Tilt with two fingers".
- The locate-me FAB is 56 dp, its right edge 16 dp from the screen edge, in the bottom 45% of the screen (dump bounds: top > 0.55 × 2412 px).
- The 2D/3D button appears only on Vertical Night and Cube 3D, and tapping it changes the camera tilt (KC-181). It is absent on Terrain Sepia and Tactical Grid (dumps).
- The compass appears only when the bearing is not 0, and tapping it restores north.
- The status-bar icons are dark on Terrain Sepia and light on Vertical Night (screenshots).
- The attribution "i" control and the "© OpenStreetMap" pill are visible above the bottom slot in **every** state: idle, pin sheet collapsed, skin picker open and trip active (four screenshots, never overlapped).
- Every icon-only control has a contentDescription (dump), and every touch target is at least 48 × 48 dp (≥ 126 px in the dump bounds).

### UX-05 · Skin picker sheet and swipe (P0) · Spec touch: FEAT-SKINNED-MAP §3 (looks only)

As a portfolio reviewer, I want to see and switch between the map styles instantly, so that I get the point of Kairos in seconds.

- Tapping the skin pill opens a non-modal sheet titled "Map style" with four preview cards in a two-column grid, in the order Terrain Sepia, Vertical Night, Cube 3D, Tactical Grid. The names are exactly these. No "3d" lower case and no "· 3D" suffix appear anywhere (dump).
- The 3D skins show a "3D" badge on the swatch. The selected card shows a primary border and a check, and the dump shows `selected=true` on exactly one card.
- Tapping a card switches the map live and keeps the sheet open. The camera centre and zoom are unchanged before and after (screenshot pair; the STD-PERFORMANCE switch is ≤ 500 ms).
- A horizontal swipe on the skin pill switches to the next or previous skin. TalkBack exposes the "Next map style" and "Previous map style" actions.
- The swatches are Compose drawings. No bitmap of a map render ships in the APK for previews (APK content check). With reduced motion on, switching shows no transition.

### UX-06 · Destination pin and sheet (P0)

As a traveller, I want dropping a destination to feel precise and obvious, so that I trust where the alarm will ring.

- Long-press drops the brand-ring destination marker with its label, a haptic, and the §1.8 animation (or none under reduced motion).
- The sheet shows "Dropped pin", the straight-line distance or a "Show distance from me" button, the coordinates, and "Wake me here" (56 dp, with cd "Set arrival alarm for Dropped pin").
- Long-pressing elsewhere moves the pin and updates the distance. The close button removes the pin and the sheet.
- The "You" dot (filled) and the destination (ring) differ in shape on all four skins (screenshots; STD-ACCESSIBILITY rule 3).

### UX-07 · Arm-trip form (P0) · Spec touch: FEAT-ARRIVAL-ALARM §3 (looks only; R22, R26, R4 logic unchanged)

As a sleepy traveller, I want setting distances to be quick and hard to get wrong, so that I arm the alarm correctly the first time.

- There are four travel-mode segments with icons, and Rail is preselected. At font scale 2.0 they wrap to a 2 × 2 grid with no truncated label (screenshot).
- Each alarm card shows a large tabular value, a log slider limited to the 0.2–50 km range, an edit dialog, and Remove when there are 2 or more alarms. Values outside the range show the error state, and Start trip is disabled.
- "Add another alarm" adds a card. Several alarms can be armed (FEAT-ARRIVAL-ALARM §3).
- A failed pre-flight lists "Before you go" items with error or warning icons and "Fix" buttons. Re-pressing Start reruns every check. The unit tests for `Preflight` stay unchanged and green.
- With only warnings, the button reads "Start anyway" and needs a second tap. Blocking items still block.
- The R4 dialog shows the new copy, with "Arm anyway" and "Change distance".
- A start failure shows a snackbar, never a Toast (code search: no `Toast.` in `app/`).
- The whole flow is completable with TalkBack at 200% font. The slider announces its value, and the Start trip cd lists the distances (manual pass, Law 14).

### UX-08 · Active-trip card (P0)

As a traveller on a trip, I want to see at a glance that I'm protected and how far I have to go, so that I can relax.

- While a trip is active, the bottom slot shows the trip card with an amber border, the "Trip active" pill, the destination label, the straight-line distance in large numerals, and the next-alarm line (screenshot).
- With no fix, it shows "Waiting for location…".
- The distance format follows §3.6 ("850 m", "4.3 km", "24 km").
- No ETA or time estimate appears anywhere (dump: no "min" or "ETA" text).
- "End trip" opens the confirm dialog. "Keep trip" leaves the trip running; "End trip" ends it and removes the card.
- The developer simulator row exists only in debug builds. A dump of a release build has no "Developer" or "km/h" text.
- The map follows "You" until the user pans, and the FAB resumes following. *(DIV-032)* At trip start and on every later glance "You" and the next stop are both on screen, on a phone and on a 2560 x 1600 tablet in both orientations; "Start guidance" switches to the guidance follow camera.

### UX-09 · Alarm screen (P0) · Spec touch: FEAT-ARRIVAL-ALARM §3, STD-ACCESSIBILITY rule 1 (looks only)

As a deeply asleep traveller, I want an alarm screen I can understand and act on in one second, so that I wake up and get off at the right stop.

- On the lock screen, an arrival alarm shows the clock, the solid amber ring, "You're nearly there", the radius and destination line, Dismiss (64 dp) and Snooze 2 min (72 dp, bottom-most) (lock-screen screenshot).
- Location lost shows the **dashed** coral ring and "I'm awake". Interrupted shows the gapped coral ring and "Open Kairos to resume". Still travelling shows the teal ring with Keep trip and End trip. All four kinds differ by icon and ring shape, not colour alone (four screenshots).
- The background is `#0A0F16` regardless of the app theme.
- With TalkBack, the title is announced. Dismiss and Snooze are reachable and operable from the lock screen. At 200% font, no button falls below 64 dp and nothing is clipped (manual pass, Law 14).
- Taps within 500 ms of display are ignored (a test that taps at 100 ms sees the alarm still showing).
- Sound and vibration are unchanged: the existing STD-TESTING alarm tests pass with no edits to AlertPort.

### UX-10 · Prominent location disclosure (P0) · Spec touch: FEAT-LOCATION-CONSENT §3, STD-COMPLIANCE rule 2 (copy and layout; the trigger is unchanged)

As a privacy-conscious user, I want a clear explanation before Android asks for location, so that I know exactly why and when Kairos uses it.

- The first locate-me, "Show distance from me" or Start trip opens the full-screen disclosure **before** any system dialog. The dump shows the disclosure root and no `com.android.permissioncontroller` package.
- The text contains "location" and names Arrival alarms, Locate me, Parking and Exploration map. The callout states trip-time collection while the app is closed (dump text match).
- "Continue" records the consent and then shows the system prompt. "Not now" and system back record the decline, and the map stays usable.
- At 200% font the content scrolls, and both buttons stay visible (screenshot).
- Nothing at app launch or in the welcome card triggers the disclosure or a permission prompt (cold-start recording with fresh data).

### UX-11 · Settings, privacy and About (P0) · Spec touch: FEAT-LOCATION-CONSENT §3 (withdrawal UI; closes DIV-005)

As a user, I want one place to change my preferences, withdraw consent and see credits, so that I stay in control and the app meets Play's rules.

- The Settings button opens Settings with the Map, Appearance, Alarms, Privacy, About and Diagnostics sections of §3.9.
- "Withdraw" writes a ConsentRecord with `withdrawnAt`. The next locate-me shows the disclosure again. The row then reads "Not agreed" (dump plus a ConsentApi test). It is disabled with "End your trip to withdraw" while a trip is active. **Open question logged** (§3.9). DIV-005 is moved to `code-fixed` in the divergence log.
- The About screen shows the OSM/ODbL, OpenFreeMap, OpenMapTiles and Terrain Tiles credits, "Concept inspired by MapShifter", and the font and icon licences (dump text match; STD-COMPLIANCE rule 6).
- "Open-source licences" lists every runtime dependency, and "Source code and specs" opens the repo.
- Theme (System/Light/Dark), Reduce motion and Flat 2D persist across a restart.
- The crash-report screen offers Copy, Share and Delete, and shows "No crash reports" when empty.

### UX-12 · Errors, crash sheet and snackbars (P0)

As a user, I want failures explained in plain words without losing my trip, so that nothing goes wrong silently (Law 1).

- The map-load failure shows the §3.10 state. The primary text contains no exception class name (dump), and "Details" reveals it.
- With a trip active and a style failure, the trip card and "End trip" are still present (forced-failure debug toggle, screenshot).
- After a recorded crash, the next launch shows the map with the crash sheet over it, not a full-screen report. Dismissing keeps the report in Settings › Crash reports.
- There are no `Toast` calls in `app/` or `feature/*/ui` (code search). Transient messages use a Snackbar above the bottom slot.

### UX-13 · Motion and reduced motion (P0) · Spec touch: STD-ACCESSIBILITY rule 4, FEAT-SKINNED-MAP §3 (already required)

As a motion-sensitive user, I want animations to respect my settings, so that the app is comfortable to use.

- Every animation in §1.8 reads `LocalReducedMotion`.
- With the system animator scale at 0, **or** the in-app toggle on:
  - locate-me jumps instead of flying;
  - the 2D/3D toggle jumps;
  - the pin drop, sheet and card transitions are instant;
  - the alarm ring and trip dot are static.

  Checked by a screen recording: no intermediate frames.
- With both off, the durations match §1.8 within ±50 ms.

### UX-14 · Welcome card, no wall (P1) · Spec touch: DISC-USER-JOURNEYS J1 (respected; a multi-page onboarding **needs spec revision** and is not built)

As a first-time user, I want a one-line idea of what Kairos does without a tutorial in my way, so that I can start using it immediately.

- On a fresh install, the map is interactive behind the welcome card. A long-press works while the card shows. There is no scrim, pager or permission prompt (recording).
- "Got it" hides it forever (it stays hidden after a restart).
- Once FEAT-DEMO-TRIP ships, "Watch a demo" starts the demo.
- The pin hint card then shows until the first trip is armed or it is closed.

### UX-15 · Edit alarms during a trip (P1) · Spec touch: FEAT-ARRIVAL-ALARM §3 (existing Frozen behaviour, not yet built)

As a traveller mid-trip, I want to add, change or remove an alarm without ending the trip, so that I can adapt when plans change.

- "Edit alarms" on the trip card opens the §3.5 form in edit mode: the title "Edit alarms" and the primary button "Save alarms".
- Saving reruns pre-flight (R26) and calls `TripApi.editAlarms`.
- Removing the last remaining alarm is not offered. End trip is the way to do that.
- The trip card updates its next-alarm line within one fix.

### UX-16 · Live trip notification (P1) · Spec touch: DISC-USER-JOURNEYS J3 step 6 (existing behaviour)

As a traveller with the screen off, I want the notification to show my distance and next alarm, so that I can check progress without opening the app.

- The FGS notification shows the brand small icon in amber, "Trip to <label>", and "<distance> to go · next alarm at <radius>". It updates at most once per fix, with no sound or vibration on update.
- It has an "End trip" action that ends the trip (shade screenshot).

### UX-17 · Location states on the map (P1) · Spec touch: DISC-USER-JOURNEYS J1 step 3, FEAT-LOCATION-CONSENT §7 (existing behaviour)

As a user who declined location, I want a quiet way to turn it on later, so that I'm not nagged but not stuck.

- After a decline or denial, the "Location off · Enable" chip shows above the bottom slot. Tapping it runs the disclosure-then-permission flow.
- When permission is permanently denied, it shows the dialog with "Open settings".
- The locate timeout shows the snackbar with a "Settings" action.
- The FAB icon shows `location_disabled` while access is missing.

### UX-18 · Offline indicator (P2)

As a traveller in a tunnel, I want to know the map may be incomplete, so that I'm not confused by blank areas.

- In airplane mode, the "Offline · showing saved map areas" pill appears within 2 s under the top row. It hides about 1 s after the network returns.
- The trip card is unaffected.

### UX-19 · Radius preview on the map (P2)

As a traveller setting distances, I want to see the alarm circles on the map, so that I can judge whether 10 km is too early.

- While the arm form or edit form is open, each alarm draws a dashed `brandAmber` circle (2 dp, 70% alpha) around the destination, labelled "1 · 10 km".
- While a trip is active, the circles show at 40% alpha.
- These are geometric overlays, not administrative boundaries. They use no `boundary` source data (Law 12).

### UX-20 · Alarm readiness in Settings (P2)

As a careful user, I want to check before bedtime that alarms can ring, so that I'm not surprised by a blocked notification.

- Settings › Alarms lists Notifications, Full-screen alarms, Alarm volume and Precise location, each with an OK or warning status matching the `Preflight` evaluation for a 1 km radius.
- Each "Fix" opens the same intent as the arm-form fix.
- Nothing is written or changed by viewing it.

**P0 set for the Play launch:** UX-01, UX-02, UX-03, UX-04, UX-05, UX-06, UX-07, UX-08, UX-09, UX-10, UX-11, UX-12, UX-13.

**Suggested build order:** UX-01 → 02 → 03 → 04 → 05 → 06 → 07 → 08 → 09 → 10 → 12 → 13 → 11, then the P1s and P2s. The theme must land first, because every other story consumes it.

### Ideas rejected or parked because they would change Frozen behaviour

| Idea | Blocked by | Status |
| --- | --- | --- |
| Multi-page onboarding, or the disclosure at first launch | DISC-USER-JOURNEYS J1; FEAT-LOCATION-CONSENT §3 trigger | needs spec revision. Not built |
| ETA or time-to-arrival on the trip card | Law 2 (distance-based); FEAT-ARRIVAL-ALARM has no time output | needs spec revision. Not built |
| User-set snooze length | FEAT-ARRIVAL-ALARM §3; DOM-TRIP Invariant 12 | needs spec revision. Not built |
| Auto-ending a stale trip from the prompt | R24 | not allowed. The user-tapped "End trip" only |
| Per-skin chrome colours | FEAT-ARRIVAL-ALARM §8 (design-system colours); STD-ACCESSIBILITY 5 | rejected |

---

## 5. Out of scope, and deferred to the real owner

These are only the items ADR-0001 rule 4 or rule 5 reserves for the owner. Everything else in this brief is decided.

1. **Public skin names.** The four working names in §3.3 ship until the owner picks public ones. They live in one `SkinNames` table, so a rename is a one-file change.
2. **Store listing:** the copy, screenshots and feature graphic (STD-COMPLIANCE rule 8). Store screenshots must also show no boundary lines (Law 12). This brief supplies only the 512 px icon export.
3. **Trademark check on "Kairos"** before the listing (KC-167 notes it is still due). The icon concept does not depend on the name.
4. **Privacy-policy text** beyond the facts-only template (STD-COMPLIANCE rule 4; ADR-0001 rule 5). Settings links to it but does not author it.

**Not covered by this brief** (remaining spec obligations, tracked elsewhere): the high-contrast skin variant (STD-ACCESSIBILITY rule 3, STD-SKINS rule 6), place search UI (FEAT-PLACE-SEARCH), and Codex, parking, reveal and offline-pack screens. Those screens adopt this design system when their slices start: when search ships, the top row becomes a 56 dp search field, with Settings as its trailing icon and the skin pill directly below, left-aligned.
