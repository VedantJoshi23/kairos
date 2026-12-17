---
id: FEAT-GUIDED-TOUR
title: "Kairos — Feature: Guided Tour (Opt-in First-Run Walkthrough)"
version: 1.0.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-16
updated: 2026-12-16
milestone: M6
category: Features
priority: Medium
depends_on:
  - CONST-CORE
  - DISC-USER-JOURNEYS
  - FEAT-LOCATION-CONSENT
  - DOM-MAP
  - STD-ACCESSIBILITY
  - STD-TESTING
required_by: []
related_documents: []
related_domains:
  - DOM-MAP
  - DOM-TRIP
related_features:
  - FEAT-DEMO-TRIP
  - FEAT-COMMUTE-MODE
  - FEAT-PLACE-SEARCH
related_decisions:
  - ADR-0001
tags:
  - feature
risk: Low
complexity: Medium
---

## Feature: Guided Tour (Opt-in First-Run Walkthrough)

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE` (Draft).
Lifecycle: **Frozen** v1.0.0 (2026-12-16), approved by the owner proxy
(ADR-0001) with edits 1–8 (KC-294, EVD-103). v0.1.0 was the draft. Source: owner request of
2026-12-16 ("a user walkthrough for first-time users, to familiarise them
with the app, like an animated tooltip, or decide and design it yourself").

**Context.**
- **Binds (Frozen):** CONST-CORE (Laws 3, 4, 8, 14), DISC-USER-JOURNEYS
  J1 ("no onboarding wall"), FEAT-LOCATION-CONSENT §3 (the disclosure
  comes only on the first location-dependent *action*), DOM-MAP, STD-*.
- **Informs (doc, not a spec):** UX-BRIEF §3.1 and UX-14 (welcome card;
  "a multi-page onboarding needs spec revision").

**Tier:** **Low–Medium.** It is pure presentation over the home map. It
touches no alarm path, stores one boolean, and makes no network call.
Medium only because it overlays the Law 14 arm flow's entry points and
must stay accessible.

**Why J1 needs no revision.** J1 forbids a *wall*: something shown at
launch that stands between the user and the map. This tour is never shown
unprompted. It starts only when the user taps **"Show me around"** on the
existing non-blocking welcome card, or **"Show the tour"** in Settings.
Launch still opens straight onto the interactive map with the welcome
card (UX-14 unchanged). The UX-BRIEF note targets a pager or carousel at
launch, and this is neither. The proxy is asked to confirm this reading
(review question Q1). **Confirmed** by the proxy: J1, FEAT-LOCATION-CONSENT §3
and UX-14 hold, with no revision and no DIV entry (KC-294).

### 1. Overview

An opt-in **spotlight tour**, six short steps. Each step dims the map,
cuts a rounded spotlight around one real control with a soft pulsing
ring, and shows a tooltip bubble with an arrow pointing at it. The
spotlight glides from control to control. One step shows a short animated
finger demonstrating the long-press. The tour teaches the controls the
user actually sees. It never performs an action for them and never asks
for a permission.

### 2. Owning Domain

**Owning domain:** `DOM-MAP` (the home map surface and its chrome).
- `core/designsystem`: a generic, domain-free `Spotlight` overlay
  (scrim with cut-out, pulse ring, tooltip bubble, step dots) and a
  `Modifier.tourTarget(key)` that reports a control's bounds to a
  `TourTargets` registry through a CompositionLocal.
- `feature/map/ui`: tags its own controls (map-style pill, locate-me,
  Settings). `app/` tags the search bar and the travel-mode button where
  it builds them. No new dependency.
- `app/`: owns the step list, the copy, the entry points (welcome card,
  Settings) and the `MapSettings` flag. DOM-TRIP is not called.

### 3. Acceptance Criteria

**Entry (J1 respected)**
- [ ] A fresh install opens on the interactive map with the welcome card
  and no scrim (UX-14 unchanged). The tour does not start by itself.
- [ ] The welcome card gains a second action, **"Show me around"**
  (FilledTonalButton) beside "Got it" (TextButton). Either one sets
  `welcomeSeen = true`.
- [ ] Settings › About gains a row **"Show the tour"**. It returns to the
  map and starts the tour from step 1. Users whose welcome card is
  already dismissed reach the tour only from Settings.
- [ ] The tour cannot start while a trip is armed: the Settings row is
  disabled with the supporting text "Available when no trip is running".
  The welcome card is never shown during a trip anyway.
- [ ] When FEAT-DEMO-TRIP ships, 'Watch a demo' takes the
  FilledTonalButton and 'Show me around' becomes a TextButton, in the
  order Got it, Show me around, Watch a demo (UX-BRIEF §3.1).

**Steps** (copy is final as amended by the owner proxy (step 5); titles are titleSmall, bodies bodyMedium)

| # | Spotlight on | Title | Body |
| --- | --- | --- | --- |
| 1 | Search bar | Find where you're going | Search for a station, stop or address. |
| 2 | Map centre (no control) | Or drop a pin | Long-press anywhere on the map to set where Kairos should wake you. |
| 3 | Map-style pill | Make the map yours | Tap for map styles, or swipe the pill to flick through them. |
| 4 | Travel-mode button (rail top) | How are you travelling? | Your mode tunes search and the suggested alarm distance. |
| 5 | Locate-me | Find yourself | Tap to see where you are. Kairos asks before it uses your location. |
| 6 | Settings | Alarm sounds and privacy | Check alarm readiness, sounds and your data here. |

- [ ] Each tooltip shows "N of M" dots (M is the number of steps this
  run will show, worked out at start from the targets that are laid out;
  if a target goes away during the tour, M drops and the dots update), **Back** (hidden on step 1),
  **Next** ("Done" on step 6) and **"Skip tour"**. Done or Skip ends the
  tour and returns the map exactly as it was (camera, skin, sheet state).
- [ ] Step 2 animates a finger: it presses at the map centre, a ring
  fills for about 600 ms, then a pin drops with a small bounce. It loops
  every 2.4 s. It is a drawing. No pin, stop or state is created.
- [ ] A step whose target is not laid out (for example it is off-screen
  at a large font scale) is skipped, and the count is the number of steps
  actually shown (M above).

**Behaviour**
- [ ] Taps anywhere, on the scrim or inside the spotlight, advance to the
  next step and are consumed. Taps on the spotlighted control do **not**
  reach it, and the map cannot be panned, zoomed or long-pressed while
  the tour runs: no location request, disclosure, search or
  menu can be opened by the tour (Law 3; FEAT-LOCATION-CONSENT §3).
- [ ] System back goes to the previous step, and on step 1 ends the tour.
- [ ] The tooltip sits below its target when there is room, else above.
  It is at most 320 dp wide, has 16 dp screen margins, and its arrow
  points at the target's centre. In landscape it follows the same rule
  within the visible area.
- [ ] The step index survives rotation and configuration change
  (rememberSaveable). After process death the tour is simply gone.

**Motion**
- [ ] Spotlight moves between targets with a 350 ms emphasised easing
  (bounds and corner radius animate together). Tooltip: 200 ms fade plus
  8 dp slide. Pulse ring: 1.2 s, scale 1.0→1.25, alpha 0.6→0.
- [ ] With the in-app **Reduce motion** setting on, or the system
  animator scale at 0: the spotlight jumps, there is no pulse, and step 2
  shows a static finger-and-pin drawing (C10).

**Accessibility (STD-ACCESSIBILITY; Law 14 spirit)**
- [ ] On each step, TalkBack focus moves to the tooltip, which reads
  "Step N of M. Title. Body." The scrim is hidden from accessibility, and
  the map underneath is not focusable while the tour runs.
- [ ] Every tooltip button is at least 48 dp. At 200% font the tooltip
  wraps and scrolls inside its bubble, and no text is cut off.
- [ ] Scrim contrast: black at 60% (light) or 70% (dark). Tooltip uses
  `surfaceContainerHigh` with `onSurface` text, meeting AA (4.5:1).

### 4. API Surface

- `core/designsystem`: `TourTargets` (a registry of bounds by key),
  `LocalTourTargets`, `Modifier.tourTarget(key: String)`, and
  `@Composable Spotlight(steps, index, onNext, onBack, onSkip)`.
  These are internal app UI, not a cross-domain contract.
- Reduced motion is read from `LocalReducedMotion` (both the in-app and
  the system setting, STD-ACCESSIBILITY rule 4). Durations go through
  `motionMs`.

### 5. Events

#### Publishes
- None (no analytics; Law 8).

#### Consumes
- None.

### 6. Data Changes

- None. It reuses `welcomeSeen`. The tour keeps no persistent state, and
  re-entry is from Settings. Erasure (FEAT-LOCAL-ERASURE) is unaffected.

### 7. Edge Cases & Validations

- A trip gets armed by another path while the tour runs (for example a
  restored trip after process restart, or a notification action): the
  tour ends at once.
- The skin picker, search panel, destination sheet or a dialog opening
  during the tour ends it.
- The skin picker or search panel is open when "Show the tour" is
  pressed: it is closed first. Settings always returns to a plain map.
- The pill is on its own row (narrow screen or font ≥ 150%): its real
  bounds are used, and the layout is not special-cased.
- RTL: the tooltip arrow and placement mirror. The copy has no
  direction words.
- The demo trip (FEAT-DEMO-TRIP) is unbuilt. When it ships, a seventh
  step or a final "Watch a demo" action may be added by a patch revision.

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-ACCESSIBILITY | Yes | TalkBack order, 48 dp targets, 200% font, reduced motion. |
| STD-TESTING | Yes | Compose UI tests: entry, next/back/skip/back-press, tap on target does not act, skipped step when no bounds, reduced motion has no infinite animation, and starting the tour causes no `ConsentRecord` write and no location request (Law 3 evidence). |
| STD-CODE | Yes | Detekt clean, and no domain imports in `core/designsystem`. |
| STD-PERFORMANCE | Yes | The overlay draws only while active. No cost on the home map when off. |
| STD-SECURITY, STD-COMPLIANCE, STD-API, STD-DATABASE, STD-SKINS, STD-OBSERVABILITY | No |  |
| STD-CICD | Yes | CI green. |

### 9. Definition of Done

- [x] Criteria pass, with the tests above in CI (run 49808894836 on a9e616a, every job green).
- [ ] Screenshots of each step (light, dark, 200% font) and a
  reduced-motion recording on the owner's device.
- [ ] The UX-BRIEF §3.1 and UX-14 notes point to this spec.
- [x] Approved by the owner proxy (KC-294). The owner's go-ahead for this feature
  is the request of 2026-12-16 (ADR-0001 rule 6).

*Revision 1.0.0 (2026-12-16): Frozen. Owner-proxy edits 1–8 applied: step 5 copy, "N of M" count, slot ownership, tap consumption, reduced motion from LocalReducedMotion, the later demo button order, Settings-only re-entry, and more edge cases (KC-294, EVD-103).*
