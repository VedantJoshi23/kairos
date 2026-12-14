---
id: FEAT-COMMUTE-MODE
title: "Kairos — Feature: Commute Mode First, Visible Everywhere"
version: 0.1.1
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-10
updated: 2026-12-14
milestone: M6
category: Features
priority: High
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-USER-JOURNEYS
  - DISC-DATA-MODEL
  - ADR-0014
  - DOM-TRIP
  - FEAT-ARRIVAL-ALARM
  - STD-ACCESSIBILITY
  - STD-TESTING
required_by: []
related_documents: []
related_domains:
  - DOM-TRIP
  - DOM-PLACES
  - DOM-ROUTING
  - DOM-MAP
related_features:
  - FEAT-PLACE-SEARCH
  - FEAT-ROUTE-PREVIEW
  - FEAT-TURN-BY-TURN
  - FEAT-ERRAND-TRIP
related_decisions:
  - ADR-0014
tags:
  - feature
risk: High
complexity: Medium
---

## Feature: Commute Mode First, Visible Everywhere

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE` (Draft).
Lifecycle: **Frozen** v0.1.1 (2026-12-14). v0.1.0 was approved by the
owner proxy (ADR-0001) with edits K1–K6 (KC-217), then Frozen once slice
M1a code-fixed DIV-007 (KC-219; Oriveda ADR-0005 rule 4). v0.1.1 moves the
mode button to the owner's 2026-12-14 layout (DIV-015, DIV-017; KC-246). Source: KC-210 to KC-212, read as KC-213 to KC-215.

**Context.**
- **Binds (Frozen):** CONST-CORE v1.0.1, STD-* v1.0.0, DOM-LOCATION
  v1.1.0, DOM-MAP v1.1.0.
- **Binds (Frozen 2026-12-10, KC-217; revised in the same change):**
  - ADR-0014;
  - DOM-TRIP v1.3.0, FEAT-ARRIVAL-ALARM v1.2.0, FEAT-ERRAND-TRIP v0.2.0;
  - DISC-HIDDEN-BUSINESS-RULES v1.3.0 (R22, R29), DISC-DATA-MODEL v1.5.0,
    DISC-USER-JOURNEYS v1.1.0;
  - DOM-PLACES v1.1.0, FEAT-PLACE-SEARCH v1.1.0;
  - DOM-ROUTING v1.2.0, FEAT-ROUTE-PREVIEW v1.2.0, FEAT-TURN-BY-TURN
    v0.2.0;
  - DOM-GATEWAY v1.2.0, FEAT-PROVIDER-GATEWAY v1.2.0.

**Tier:** **High.** It changes R22's default and adds a mid-trip mode
change, which touches R3 and R17 on the alarm path (Laws 1, 2).

**Slice:** **M1** (offline: the selector, hints and mid-trip change).
Search ranking is M2–M3, and the routing profiles come with R1 and N2
(`ERRAND-SLICE-PLAN.md`).

### 1. Overview

The commute mode (Walk, Cycle, Road, Rail) is chosen first, with one tap,
remembered, and always visible on the home map. It visibly shapes:
- search ranking (FEAT-PLACE-SEARCH);
- the radius suggestion and arrival distance, each with a plain hint;
- the location-loss behaviour;
- the routing profile, errand order and turn-by-turn (ADR-0014).
It never delays an alarm (Law 2).

### 2. Owning Domain

**Owning domain:** `DOM-TRIP`, exactly one. It owns the travel mode
(R22) and the Settings field `commuteMode`. The selector is in
`feature/trip/ui`. `app/` places it on the home map.

**Cross-domain calls.** All go through `app/`, with no module
dependency.
- `app/` maps the mode to DOM-PLACES' own `SearchBoost`
  (RAIL/ROAD/CYCLE/WALK) for `PlacesApi.search`.
- `app/` maps the mode to DOM-ROUTING's `RouteMode` (WALK/CYCLE/DRIVE/
  RAIL) for the preview, order and guidance.
- DOM-PLACES and DOM-ROUTING never import DOM-TRIP (their §7 is
  unchanged).

### 3. Acceptance Criteria

**Mode first (J1 respected)**
- [ ] **No onboarding wall.** The app still opens straight onto the map
  (J1).
- [ ] **First planning action.** If `commuteMode` was never chosen, the
  first planning action shows an inline row, "How are you travelling?",
  with four 48 dp chips (Walk, Cycle, Road, Rail; icon plus label). The
  planning actions are: focusing search, a long-press, 'Wake me', or
  'Add stop'. The row sits at the top of the search panel or the
  destination sheet. One tap chooses and remembers. Nothing is
  preselected. Browsing, skins and the demo never ask.
- [ ] **Search before choosing.** Search works before a mode is chosen
  (no boost), and the row stays above the results until a chip is
  tapped.
- [ ] **Home map placement (UX-BRIEF §3.2).** *(v0.1.1, owner layout
  of 2026-12-14; DIV-015, DIV-017)*
  - **Home map:** a 48 dp **mode button** at the top of the right rail,
    above 2D/3D and locate-me. It shows the current mode's icon with a
    10 sp label, in the same style as the 2D/3D toggle. It is shown
    whenever the map's chrome is, during a trip too (it changes the
    running trip's mode, R29), in portrait and landscape.
  - **Search:** the top row is the search bar. Its placeholder follows
    the mode: "Search stations and places" (Rail), "Search stops and
    places" (Road), "Search places" (Cycle, Walk). In the full-screen
    search panel, whose leading icon is the back arrow "Close search",
    the mode is a 48 dp **icon button inside the search field**, at the
    trailing end before ✕ "Clear search". While the panel covers the map,
    this button is the visible mode.
  - In every place, a tap opens an anchored menu of the four modes. One
    tap selects. Every place reads and writes the same `commuteMode`.
  - TalkBack: "Travel mode: Rail. Double-tap to change." Before the first
    choice: "Travel mode: not chosen. Double-tap to choose."
- [ ] **Arm form (R22).** The arm form's mode control is preselected with
  `commuteMode` and stays editable. Changing it there updates
  `commuteMode`. The hard-coded "Rail" default is removed.

**Visible effects (each with a one-line hint, bodySmall, under the
control it explains)**
- [ ] **Radius suggestion.** "Suggested 8 km for rail: trains cover
  ground fast and stations are spread out." The equivalents are:
  - Road: "buses and cars cover ground fast";
  - Cycle: "suggestions stay within 0.5–3 km";
  - Walk: "suggestions stay within 0.2–1 km".
  The numbers come from RadiusPolicy, which is unchanged.
- [ ] **Arrival distance (R17).** "Counts as arrived within 500 m on rail
  and road, because stops are rarely at the exact pin" or "…within 100 m
  walking or cycling". The value comes from ArrivalPolicy and is shown in
  the arm form and the R4 dialog.
- [ ] **Location loss (R3).** It appears behind an info icon in the arm
  form: "If GPS drops (tunnels), Kairos assumes you could be moving up to
  180 km/h by rail and warns you early." The speeds are Road 130, Cycle
  32 and Walk 9 km/h, from TravelMode.maxSpeedMps, which is unchanged.
- [ ] **Search, route, order and guidance:** per ADR-0014 point 2 and
  the revised feature specs. A Rail trip card shows "Rail: no road route
  or turn-by-turn. Your alarms will wake you."
- [ ] No time or ETA appears in any mode hint (Law 2; UX-BRIEF's
  rejected-ideas table).

**Mid-trip mode change (Law 2, Law 1; DOM-TRIP Invariant 18)**
- [ ] A running trip's mode can be changed from the trip card. On Rail,
  this appears as "Switch to walking".
- [ ] After a change, each armed stop's arrival default is the **larger**
  of its old and new values. The R3 speed cap is the **largest** of all
  modes used in the trip. A change can only make R4 arrivals and R3
  alerts earlier, never later. Radius alarms are unaffected.
- [ ] The change reruns pre-flight (R26). It publishes no new event:
  TripState carries the mode.
- [ ] Mid-trip, the pre-flight rerun is advisory: its findings show as
  warnings on the trip card, and a finding that would block arming
  **never disarms, pauses or ends a running trip**; the mode change is
  applied regardless, because it only makes behaviour earlier (Law 1).
- [ ] Tests:
  - a Rail→Walk change never delays an R4-armed arrival or an R3 alert;
  - a Walk→Rail change makes both earlier;
  - the shuffle and equivalence tests of FEAT-ERRAND-TRIP and
    FEAT-TURN-BY-TURN still pass.

**Accessibility (Law 14; STD-ACCESSIBILITY)**
- [ ] The chips, the mode button and the menu items are ≥48 dp and
  labelled. The chips reflow to a 2×2 grid at font scale ≥1.5 (as in
  UX-BRIEF §3.5). Hints are read after their control.

### 4. API Surface

- `TripApi.commuteMode: StateFlow<TravelMode?>`, `setCommuteMode(mode)`
- `TripApi.changeTripMode(mode)` (mid-trip)

### 5. Events

#### Publishes

- None new.

#### Consumes

- None.

### 6. Data Changes

- Settings: `commuteMode` (nullable until first chosen).
- `trip.db`: Trip gains `r3SpeedCapMps`, and Stop gains
  `arrivalDefaultM` (captured at arming and raised on a mode change), as
  in DISC-DATA-MODEL v1.5.0. There is a tested migration.

### 7. Edge Cases & Validations

- The user never chooses a mode and arms through 'Wake me': the arm form
  requires a mode (R22), and that choice becomes `commuteMode`.
- The mode changes while a search is open: the results re-rank in place,
  and the query is not re-sent unless the boost query is needed.
- The mode changes during guidance to Rail: guidance stops with "No
  turn-by-turn on rail".
- A demo trip: it uses its scripted mode and never writes `commuteMode`.
- A change that raises a stop's arrival distance above the user's
  current distance makes that stop's R4-armed ('Arm anyway') alarm fire
  on the next fix. This is intended (earlier, never later). Radius alarms
  are evaluated as before.

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-TESTING | Yes | Rule 1: R3, R17 and R22 with mode changes; hint text snapshot tests. |
| STD-ACCESSIBILITY | Yes | Rules 1–2 (the arm flow is a Law 14 flow). |
| STD-CODE | Yes | Rules 1–2 (mapping only in `app/`). |
| STD-DATABASE | Yes | Rule 3 (migration). |
| STD-PERFORMANCE | No |  |
| STD-API | No | Search boost is FEAT-PLACE-SEARCH's. |
| STD-COMPLIANCE | No |  |
| STD-SECURITY | No |  |
| STD-SKINS | No |  |
| STD-OBSERVABILITY | No |  |
| STD-CICD | Yes |  |

### 9. Definition of Done

- [ ] Criteria pass, including the mid-trip mode tests.
- [ ] DOM-TRIP v1.3.0, FEAT-ARRIVAL-ALARM v1.2.0, DISC-HIDDEN-BUSINESS-RULES
  v1.3.0, DISC-DATA-MODEL v1.5.0 and ADR-0014 are Frozen.
- [ ] The owner's go-ahead covers the slice (ADR-0001 rule 6).

*Revision 0.1.0 (2026-12-10): Frozen, with no content change. DIV-007 was code-fixed in slice M1a: the `commuteMode` setting, the first-planning chooser, the top-row mode button, the arm-form preselect with the hard-coded Rail removed, and the three hint lines, with Compose semantics tests (EVD-065, KC-219). M1b (mid-trip change) and M2+ are still to build against it.*

*Revision 0.1.1 (2026-12-14, patch): "Home map placement" follows the owner's layout requests of 2026-12-14 (EVD-084, EVD-085, EVD-086). The mode button moves from the top row to the top of the right rail (DIV-015), and inside the full-screen search panel it is the trailing icon button of the field, because the owner's back arrow holds the leading slot (DIV-017). The mode stays visible on the home map and in search; labels, 48 dp targets, the anchored menu and the single `commuteMode` are unchanged. Approved by the owner proxy and Frozen (KC-246, EVD-087).*
