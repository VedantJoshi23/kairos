---
id: FEAT-ERRAND-TRIP
title: "Kairos — Feature: Errand Trip (Multi-Stop, Per-Stop Alarms and Checklists)"
version: 0.3.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-10
updated: 2026-12-16
milestone: M6
category: Features
priority: High
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-DATA-MODEL
  - ADR-0005
  - ADR-0006
  - ADR-0011
  - ADR-0012
  - DOM-TRIP
  - DOM-LOCATION
  - FEAT-ARRIVAL-ALARM
  - STD-TESTING
  - STD-ACCESSIBILITY
  - STD-COMPLIANCE
required_by: []
related_documents: []
related_domains:
  - DOM-TRIP
  - DOM-LOCATION
  - DOM-MAP
  - DOM-ROUTING
  - DOM-PLACES
related_features:
  - FEAT-ALARM-CUSTOMISATION
  - FEAT-ROUTE-PREVIEW
  - FEAT-TURN-BY-TURN
  - FEAT-PLACE-SEARCH
related_decisions:
  - ADR-0011
  - ADR-0012
tags:
  - feature
risk: High
complexity: High
---

## Feature: Errand Trip (Multi-Stop, Per-Stop Alarms and Checklists)

> **v0.3.0 is Frozen** (2026-12-16, DIV-028, DIV-029, KC-304, KC-305): one R4
> dialog per arming, a suggested order that is never longer, and the plan
> sheet opening half-height.
>
> **v0.2.0 was Frozen** (2026-12-10, EVD-062, ADR-0014,
> FEAT-COMMUTE-MODE), after owner-proxy approval with edits K1–K6 (KC-217).

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE` (Draft).
Lifecycle: **Frozen** v0.1.0 (2026-12-10), after owner-proxy review
(ADR-0001) with edits C1–C7 (KC-200). Approval does not start implementation (ADR-0001 rule 6).
Source: the owner's request (EVD-058; KC-186, KC-188, KC-189), read as
KC-191–KC-193.

**Context.**
- **Binds (Frozen):** CONST-CORE v1.0.1, ADR-0002..0010 v1.0.0, STD-*
  v1.0.0, DOM-LOCATION v1.0.0 and DOM-MAP v1.0.0.
- **Binds (Frozen 2026-12-10, KC-200; revised in the same change):** DOM-TRIP v1.2.0,
  FEAT-ARRIVAL-ALARM v1.1.0, DISC-DATA-MODEL v1.4.0,
  DISC-HIDDEN-BUSINESS-RULES v1.2.0 (R27), ARCH-SYSTEM v1.3.0, ADR-0011
  and ADR-0012.

**Tier:** **High.** It changes DOM-TRIP's aggregate, invariants and
TripBootRecord, which sit on the alarm's enforcement path (Laws 1, 2,
14). *Tier rule (proxy ruling):* a feature "touches" a High-tier spec
only when it adds to or changes that spec or its enforcement path.

**Slice:** **E1–E3** in `ERRAND-SLICE-PLAN.md`. The trip, stops, alarms
and checklists are fully offline. Search-sourced stops and the optimised
order need the gateway (slice 3).

### 1. Overview

A trip with several stops. Each stop is a pin, a searched place or a
Codex entry, and it has:
- a name;
- one or more straight-line alarms;
- an optional note;
- an item checklist ("x, y at A").

When a stop's alarm rings, the alarm screen shows that stop's name and
items, and the items can be ticked there. Stops can be added, edited,
removed and reordered before and during the trip. An order of visit is
suggested. It never gates an alarm.

### 2. Owning Domain

**Owning domain:** `DOM-TRIP`, exactly one.

**Cross-domain calls.** Each call matches the Allowed list of the domain
that initiates it. `app/` handoffs go through the composition root and
add no module dependency.
- DOM-TRIP → DOM-LOCATION (Allowed, `api/`): `fixes(trip scope)`,
  `access`, as in FEAT-ARRIVAL-ALARM.
- `feature/trip/ui` → DOM-MAP (Allowed, ui only): SkinChanged.
- **via app/**: stop sources. A map long-press, a place card or a Codex
  entry passes a kernel `LatLng` plus a label. The existing 'Wake me'
  handoff calls `TripApi.addStop` when a plan or trip exists, and starts
  a plan otherwise. FEAT-PLACE-SEARCH and FEAT-CODEX-PARKING need no
  revision.
- **via app/**: the order. `app/` passes the stop positions (coordinates
  only) to `RoutingApi.suggestOrder` (DOM-ROUTING v1.1.0) and passes the
  result back with `TripApi.reorderStops`. DOM-TRIP never depends on
  DOM-ROUTING (DOM-TRIP §7).
- **via app/**: the stop markers, numbered in order, and the route line
  go into the DOM-MAP Composable as overlays.

### 3. Acceptance Criteria

**Plan and stops**
- [ ] A trip holds **1–10 stops**. A one-stop trip behaves exactly as
  FEAT-ARRIVAL-ALARM does (ADR-0011 point 6).
- [ ] **Adding stops:**
  - a long-press while planning adds a stop;
  - during a trip, a long-press opens "Add stop here?" rather than doing
    nothing (UX-BRIEF §3.4 is revised by this);
  - a place card or Codex entry offers 'Add as stop';
  - a stop needs no prior save.
- [ ] **Stop fields:**
  - name: required, 1–60 characters, defaulting to the place name or
    "Stop N";
  - note: optional, ≤500 characters;
  - checklist: 0–30 items, each 1–80 characters, ticked or unticked, in
    user order;
  - alarms: 1–3 alarms, each with a radius of 0.2–50 km (R22 range), a
    name and a sound (FEAT-ALARM-CUSTOMISATION).
- [ ] The travel mode is per trip, not per stop (R22). R17's mode default
  applies to every stop. *(v0.2.0)* A mid-trip mode change raises each
  armed stop's arrival default to the larger value (DOM-TRIP Invariant
  18).
- [ ] Stops can be **added, edited, removed and reordered** before and
  during the trip. Every edit that adds or changes an alarm reruns
  pre-flight (R26) and the R4 dialog for that alarm.
- [ ] *(v0.3.0)* **Arming several stops at once** (the plan's Start):
  R26 pre-flight runs over every alarm, then R4 is checked per alarm, per
  stop, and asked **once**: one dialog lists every stop already inside
  one of its radii, each line with the stop's name, how far inside it is
  and its own arrival distance ("Stop 2 · Pharmacy: within 500 m, rings at
  about 150 m"). One 'Arm anyway' arms each listed stop's inside alarms
  as PENDING_ARRIVAL (DIV-009); 'Change distance' arms nothing and returns
  to the plan. With one affected stop the dialog reads as FEAT-ARRIVAL-ALARM's.
- [ ] *(v0.3.0)* **The plan sheet** opens half-height (partially
  expanded) over the map and expands on drag or with its expand button;
  a drag down from half height closes it, as every other sheet does
  (UX-BRIEF §3.5 amendment, DIV-029).
- [ ] **Removing a stop** with an armed or snoozed alarm needs a confirm
  dialog: "Remove <name>? Its alarms will be turned off." Removal is the
  user editing alarms (ADR-0011 point 3). Removing the last stop with an
  active alarm is the same as "End trip" and uses its dialog.

**Alarms (Law 2 per stop, ADR-0011)**
- [ ] Every alarm fires on the straight-line distance to **its own
  stop**. All active alarms of all stops are evaluated on every fix,
  whatever the order. Reaching stop C before stop B rings C.
- [ ] **Arrival distance per stop** (R27): min(the mode default; the
  smallest armed radius at that stop). Reaching it publishes
  `ArrivalReached(stopId)` once.
- [ ] **R3 across stops:** the dead-reckoning check runs against every
  stop with an armed alarm. The single distinct alert names the nearest
  such stop.
- [ ] **R24 progress across stops:** getting at least 100 m closer to any
  stop with an armed alarm, any stop changing state, or any user edit
  resets the 3-hour timer.
- [ ] **Stops close together.** When alarms of two or more stops are
  ringing at once:
  - one alarm screen shows one card per ringing alarm, newest first,
    each with its own Dismiss and Snooze;
  - the audio loop and vibration continue until **every** ringing alarm
    is dismissed or snoozed;
  - an alarm that fires while the screen is showing joins the list, with
    a TalkBack announcement and a fresh vibration burst;
  - no alarm is suppressed, merged away or delayed by another (Law 2's
    "never not at all").
- [ ] Snooze is per alarm, unchanged (DOM-TRIP Invariant 12).

**Arrived, done, and the end of the trip**
- [ ] **Stop states:** `pending` → `arrived` → `done`, or `removed`.
  - `arrived`: the first fix within the stop's arrival distance, or the
    first of its alarms to fire, whichever comes first.
  - `done`: the user taps "Done here" (alarm screen, stop card or plan
    list), or the stop's last active alarm is dismissed while it has no
    unticked items. "Done here" with an alarm still armed asks for
    confirmation and then dismisses the stop's alarms. Ticking the last
    item offers "Done here" but does not apply it.
  - `done` and `arrived` are display states. They never arm or fire
    anything.
- [ ] **The trip ends** exactly as R2 says: when every alarm of every
  stop has fired and been dismissed (or been removed by the user), or the
  user ends the trip. Unticked items never keep a session, its
  foreground service or its location collection alive (Law 3).
- [ ] **After the end**, a summary card lists each stop's state and any
  unticked items until the user closes it. It is read-only and needs no
  location.

**Checklist on the alarm screen and lock screen (Law 14)**
- [ ] The arrival card shows, in this order:
  - the stop name;
  - the alarm's name and radius ("Within 300 m of Grocer A");
  - the note (at most 3 lines, expandable);
  - the checklist.
- [ ] Items are ticked on the alarm screen, **including over the lock
  screen**, without unlocking. Ticks are written to `trip.db` (CE). A trip
  only runs after the user has unlocked the device since boot, so CE
  storage is available on the lock screen; a trip interrupted by a reboot
  is in R25, which shows labels only and no checklist.
- [ ] **TalkBack:**
  - each item is a checkbox (role, state and label "x, not got");
  - the arrival announcement reads "Arriving at Grocer A. 2 items: x, y";
  - Dismiss and Snooze stay reachable in the sticky action area, above
    the list in focus order, so a long list never hides them;
  - every target is ≥48 dp (STD-ACCESSIBILITY rules 1–2).
- [ ] **200% font:** the card scrolls while Dismiss and Snooze stay
  pinned. Item text wraps and is never truncated.
- [ ] **Without sound:** the repeating vibration and the visual are
  unchanged (DOM-TRIP Invariant 8). The checklist adds no audio
  dependency.
- [ ] **Lock-screen privacy:** a setting, "Show stop details on the lock
  screen", defaults to on. When it is off, the alarm over the lock screen
  shows the stop name and alarm only, plus "Unlock to see 2 items".
  Dismiss and Snooze work either way. The notification's public version
  never shows items.
- [ ] The **R25 interrupted alert** before unlock shows only the
  TripBootRecord labels: "Trip alarm interrupted. 2 stops still armed:
  Grocer A, Pharmacy". Items and notes are never in DP storage.

**Order and line (ADR-0012)**
- [ ] *(v0.2.0)* The order follows the mode (ADR-0014): foot, bike or car
  through the gateway. On **Rail**, it always uses the straight-line
  nearest-neighbour order on the device, with no request.
- [ ] With 2 or more stops, "Suggest order" calls
  `RoutingApi.suggestOrder`:
  - online, it uses the OSRM trip order through the gateway, with a
    line, distance and ETA per leg;
  - offline, throttled or failing, it uses the straight-line
    nearest-neighbour order, labelled "Straight-line order (offline)",
    with no ETA.
- [ ] *(v0.2.1, clarified per DIV-010 ruling)* The straight-line order's
  label follows its cause, and the visible and TalkBack text are the same:
  - Rail: "Straight-line order";
  - Walk, Cycle or Road with no network: "Straight-line order (offline)";
  - Walk, Cycle or Road online, with the gateway throttled (429), failing
    (5xx or NoTrips) or timed out: "Straight-line order (road route
    unavailable)".

  Legs stay straight-line distances, with no ETA.
- [ ] *(v0.3.0)* **A suggestion is never longer** (ADR-0012 v0.2.0 point
  1). Without a fixed last stop the gateway asks for an open path. The
  suggested order replaces the user's only when it is strictly shorter,
  by road when the current order's road line is held, otherwise by
  straight line. Otherwise the user's order stays, labelled "No shorter
  order found by road", or the straight-line cause label followed by
  ": no shorter order found" (visible and TalkBack text the same).
- [ ] *(v0.2.1, clarified per DIV-010 ruling)* "Suggest order" during a
  trip reorders only pending and arrived stops. Removed stops aren't listed.
  Done stops stay at the front, in their relative order, keep their numbers,
  and are drawn dimmed with a check mark ("Stop 1, Grocer A, done"). The
  order starts from the last held trip fix; with none, from the most
  recently done stop; with neither, from the first remaining stop in the
  current order.
- [ ] The user can always reorder by drag or by "Move up" and "Move down"
  actions (the TalkBack-friendly path). A user order is never
  overwritten without a tap.
- [ ] Markers are numbered in the current order and keep the label and
  shape rules (STD-ACCESSIBILITY rule 3). "Next stop" on the trip card is
  the first stop in order that is not done or removed. The distance shown
  is straight-line (Law 2). A route ETA appears only in the route panel,
  labelled as a road estimate.
- [ ] The order and the line never reach alarm evaluation (verified by a
  test that shuffles the order and asserts identical firing).

**Platform**
- [ ] The foreground-service notification reads "Errand · 3 stops · next:
  Grocer A, 1.2 km". One FGS serves the whole trip (R2).
- [ ] The merged manifest still has no ACCESS_BACKGROUND_LOCATION
  (Law 3).

### 4. API Surface

- `TripApi.arm(plan: TripPlan)`, where `TripPlan` = mode plus stops, each
  stop with name, position, note, items and alarms. `arm(destination,
  mode, alarms)` stays as the one-stop shorthand.
- `TripApi.addStop`, `editStop`, `removeStop`, `reorderStops(order)`,
  `markStopDone(stopId)`, `setItemChecked(stopId, itemId, checked)`,
  `editAlarms(stopId, …)`, `end()`, `state`.
- `AlertPort`: an arrival alert carries `stopId` and `alarmId`.
  Rendering several concurrent arrival alerts is the adapter's job.

### 5. Events

#### Publishes

- TripStarted, TripEnded, TripResumed
- AlarmFired, AlarmDismissed, AlarmSnoozed (now with `stopId`)
- ArrivalReached (now with `stopId`)
- StopAdded, StopRemoved, StopDone *(new, DOM-TRIP v1.2.0)*
- LocationLostNearDestination (with the nearest `stopId`),
  StaleTripDetected, TripInterrupted

#### Consumes

- LocationFixAcquired, LocationAccessChanged, DisclosureRecorded
- SkinChanged (ui only)

*(a subset of `DOM-TRIP`'s declared events, v1.2.0)*

### 6. Data Changes

- `trip.db` (CE), with a tested Room migration and no destructive
  fallback (STD-DATABASE rule 3):
  - **Stop** {id, tripId, ordinal, name, lat, lon, note, state,
    arrivedAt, doneAt};
  - **ChecklistItem** {id, stopId, ordinal, text, checked};
  - Alarm gains `stopId`.
  - An existing one-destination trip migrates to one Stop.
- TripBootRecord (DP): adds `armedStopLabels` (at most 5 names, armed
  stops only) and `armedStopCount`, using new proto field numbers. Field 3
  `destinationLabel` keeps its meaning as the summary label. No
  coordinates, items or notes (DISC-DATA-MODEL v1.4.0).
- Settings: `showStopDetailsOnLockScreen` (default true).
- All device-only (Law 5). Stops, items and notes never sync and never
  reach the gateway. Only coordinates go, in route queries (ADR-0012
  point 4).

### 7. Edge Cases & Validations

- Two stops 150 m apart with 300 m alarms: both ring together on one
  screen, and each is dismissed separately.
- A stop is removed while its alarm is ringing: the alert for it clears,
  and the others keep ringing.
- The user reaches stop C first: C rings. The order is not changed
  automatically, and "Suggest order" is offered again.
- A stop is added inside its radius during the trip: the R4 dialog, per
  alarm.
- All alarms are dismissed, but a stop still has unticked items: the trip
  ends (R2, Law 3), and the summary shows the items.
- A restart with 3 stops armed: R25 names them from TripBootRecord, and
  Resume restores stops, ticks and snoozes as fired (FEAT-ARRIVAL-ALARM).
- There are 11 stops: "Add stop" is disabled with "Up to 10 stops per
  trip".
- An order request while offline: the straight-line order, with no
  network call queued for later.
- The demo trip stays single-stop (FEAT-DEMO-TRIP is unchanged).

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-TESTING | Yes | Rules 1, 2 and 7. R27 cases are exhaustive: per-stop R17, R3 nearest stop, R24 any-stop progress, order shuffling, close stops, removal while ringing, migration. |
| STD-ACCESSIBILITY | Yes | Rules 1–5. The checklist on the alarm screen is part of the Law 14 alarm flow. |
| STD-PERFORMANCE | Yes | Fix→decision ≤1 s with 10 stops × 3 alarms. |
| STD-DATABASE | Yes | Rules 1–3. |
| STD-COMPLIANCE | Yes | Rule 1 (the FGS declaration video may show an errand trip). |
| STD-CODE | Yes | Rules 1, 2 and 5 (no names or coordinates in logs). |
| STD-OBSERVABILITY | Yes | Rule 5: the safety log records stop IDs and distances only. |
| STD-SKINS | No | Markers use design-system colours. |
| STD-API | No | The order is DOM-ROUTING's call. |
| STD-SECURITY | No | No network on this path. |
| STD-CICD | Yes | Rule 1 gates. |

### 9. Definition of Done

- [ ] All criteria pass, including the instrumented close-stops and
  lock-screen checklist tests on the device matrix.
- [ ] DOM-TRIP v1.2.0, FEAT-ARRIVAL-ALARM v1.1.0, DISC-DATA-MODEL v1.4.0,
  DISC-HIDDEN-BUSINESS-RULES v1.2.0 and ADR-0011 are approved and Frozen.
- [ ] The Law 14 manual pass (TalkBack, lock screen, 200% font) covers
  the checklist.
- [ ] No open DIV- entries against this spec.
- [ ] The owner's go-ahead for these slices (ADR-0001 rule 6).

*Revision 0.2.0 (2026-12-10): the order per mode (Rail uses straight-line nearest neighbour), and mode changes raise the per-stop arrival defaults (EVD-062; ADR-0014; FEAT-COMMUTE-MODE). Approved by the owner proxy with edits K1–K6 and Frozen (KC-217).*

*Revision 0.2.1 (2026-12-11, patch): clarified per DIV-010 ruling. Adds the three order labels by cause and the mid-trip handling of done stops for "Suggest order". No other change (EVD-078, KC-235).*

*Revision 0.3.0 (2026-12-16): from the release 1.0.0 bug bash. R4 is asked once per arming of several stops, each stop listed with its own arrival distance (DIV-028 item 2); a suggested order is applied only when it is shorter than the user's (DIV-028 item 3, ADR-0012 v0.2.0); the plan sheet opens half-height (DIV-029). Alarm evaluation is unchanged. Approved by the owner proxy and Frozen (KC-304, KC-305, EVD-106).*
