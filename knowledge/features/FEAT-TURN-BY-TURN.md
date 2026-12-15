---
id: FEAT-TURN-BY-TURN
title: "Kairos — Feature: Turn-by-Turn Guidance"
version: 0.3.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-10
updated: 2026-12-15
milestone: M6
category: Features
priority: High
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - ADR-0004
  - ADR-0012
  - ADR-0013
  - DOM-ROUTING
  - DOM-LOCATION
  - DOM-MAP
  - FEAT-PROVIDER-GATEWAY
  - FEAT-ROUTE-PREVIEW
  - FEAT-ERRAND-TRIP
  - STD-ACCESSIBILITY
  - STD-API
  - STD-CODE
  - STD-TESTING
required_by: []
related_documents:
  - DISC-TECHNICAL-DEBT
related_domains:
  - DOM-ROUTING
  - DOM-LOCATION
  - DOM-MAP
  - DOM-TRIP
  - DOM-GATEWAY
related_features:
  - FEAT-ARRIVAL-ALARM
  - FEAT-LOCATION-CONSENT
related_decisions:
  - ADR-0013
tags:
  - feature
risk: High
complexity: High
---

## Feature: Turn-by-Turn Guidance

> **v0.3.0 is Frozen** (2026-12-15, EVD-091), after owner-proxy approval
> (KC-253): the engine is in-house behind `GuidanceApi` (ADR-0013 v0.2.0;
> DIV-019); the open code gaps are DIV-020.
> **v0.2.0 was Frozen** (2026-12-10, EVD-062, ADR-0014,
> FEAT-COMMUTE-MODE), after owner-proxy approval with edits K1–K6 (KC-217).

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE` (Draft).
Lifecycle: **Frozen** v0.1.0 (2026-12-10), after owner-proxy review
(ADR-0001) with edits C1–C7 (KC-200). Approval does not start implementation (ADR-0001 rule 6).
Source: the owner's decision KC-190. Scope and stack are set in ADR-0013
(Frozen). TD10's "own Feature spec, with reroute and arrival rules" is
this document.

**Context.**
- **Binds (Frozen):** CONST-CORE v1.0.1, ADR-0003..0005, DOM-LOCATION
  v1.1.0, STD-* v1.0.0, STD-CODE v1.1.0 and STD-PERFORMANCE v1.1.0.
- **Binds (Frozen 2026-12-10, KC-200):** ADR-0012, ADR-0013, DOM-ROUTING v1.1.0, DOM-MAP
  v1.1.0, DOM-GATEWAY v1.1.0, ARCH-SYSTEM v1.3.0, FEAT-ERRAND-TRIP,
  FEAT-ROUTE-PREVIEW v1.1.0 and FEAT-LOCATION-CONSENT v1.1.0.

**Tier:** **High.**
- It adds a consumer of trip-scope location (Law 3).
- It sends trip-time positions to the gateway (Law 5).
- It adds a third-party SDK (Law 8). *(v0.3.0: not while the engine is
  in-house; the condition applies when the SDK is adopted.)*
- It sits beside the alarm (Laws 1 and 2).

**Slice:** **N1–N2** in `ERRAND-SLICE-PLAN.md`, after the gateway (slice
3), the route line (R1) and FEAT-ERRAND-TRIP.

### 1. Overview

Turn-by-turn guidance for the current leg of an active trip:
- a large maneuver banner;
- voice prompts;
- off-route detection with throttled reroutes;
- a leg-arrival hand-over to the next stop.

It is a guide, not an alarm. The trip's straight-line alarms stay the
only thing that wakes the user, and guidance can never delay or silence
them.

### 2. Owning Domain

**Owning domain:** `DOM-ROUTING` (v1.1.0), exactly one.

**Cross-domain calls.** Each call matches the Allowed list of the domain
that initiates it. `app/` handoffs go through the composition root and
add no module dependency.
- DOM-ROUTING → DOM-LOCATION (newly declared, `api/` only, ARCH-SYSTEM
  v1.3.0): `LocationApi.fixes(trip scope)` with the `GUIDANCE` cadence
  hint (DOM-LOCATION v1.1.0 §4). *(v0.3.0)* `app/` hands each trip-scope
  fix to `GuidanceApi.onFix`, in the process, so guidance follows the trip
  with the screen off; BC7 itself reads no location. While the app is in
  use the in-use fixes may also be handed to it. BC2's scope gate delivers
  nothing outside a trip.
- → DOM-GATEWAY over HTTP only: `POST /v1/route/guidance`.
- **via app/**: "Start guidance" on the active trip card passes the
  ordered remaining stops (coordinates plus labels for display) to
  `GuidanceApi.startGuidance` *(v0.3.0; was `RoutingApi`)*. TripEnded,
  stop edits, mode changes and ringing alerts are relayed one way by
  `app/` (`updateStops`, `changeMode`, `stopGuidance`, `setAlarmRinging`).
  DOM-TRIP never depends on DOM-ROUTING.
- **via app/**: the route line, the progress and the camera follow mode
  go to DOM-MAP (overlay plus `MapApi.followWithBearing`, DOM-MAP v1.1.0).
- **Is "trip active" a signal?** `app/` offers "Start guidance" only
  while `TripApi.state` is active. If BC7 receives fixes but no trip,
  nothing arrives, by the BC2 gate.

### 3. Acceptance Criteria

**Starting and stopping (Law 3)**
- [ ] *(v0.2.0)* Guidance uses the trip's mode profile (foot, bike, car).
  It is **not offered on Rail**: the trip card shows "Rail: no road route
  or turn-by-turn" and offers "Switch to walking" (DOM-TRIP Invariant 18),
  after which guidance is offered with the foot profile. Changing the
  mode to Rail during guidance stops it (ADR-0014).
- [ ] Guidance is offered only on an **active trip** (one stop or
  errand), from the trip card's "Start guidance". It is never auto-started
  and never offered without a trip.
- [ ] It starts no service, holds no wake lock of its own, and requests
  no location itself. Its process lifetime is the trip FGS's. TripEnded
  stops it within 1 s.
- [ ] Stopping guidance restores the trip's adaptive sampling (test).
- [ ] With GUIDANCE on, BC1 receives a superset of the NORMAL fixes
  (test; DOM-LOCATION v1.1.0).
- [ ] Before the first guidance, the **updated prominent disclosure**
  (FEAT-LOCATION-CONSENT v1.1.0) has been recorded. It names turn-by-turn
  guidance and route requests during trips.

**Guidance**
- [ ] The current leg runs from the user's position to the first stop in
  order that is not done or removed. With voice on, it speaks maneuvers in
  English (KC-076) through on-device `TextToSpeech`.
- [ ] **Maneuver banner** (top of the map, in the map's top column under
  the top bar; *(v0.3.0)*):
  - the maneuver icon (≥48 dp);
  - the distance to the maneuver (headline);
  - the street or instruction text;
  - "Then <next maneuver>".
  It is a TalkBack **polite live region** that announces each new
  maneuver once. At 200% font it wraps to at most 2 lines per field and
  never truncates the distance.
- [ ] **Leg arrival** *(v0.3.0)* (the engine's arrival: within 30 m of
  the leg's end along the route; ADR-0013 v0.2.0 point 4): "Arriving at
  Grocer A" is spoken and shown, and guidance advances to the next leg
  when that stop is done or removed, or on "Next stop". It **never
  dismisses, fires or replaces an alarm** (Law 2). An alarm that rings is
  BC1's, unchanged.
- [ ] Voice can be muted with one tap (a ≥48 dp button, labelled
  "Mute guidance voice"). Guidance voice is not an alarm, so muting it is
  allowed.

**Law 2 and Law 1, absolute**
- [ ] Guidance never feeds the alarm trigger. A test runs a trip with
  guidance on and off, under the same fixes, and asserts identical
  AlarmFired times.
- [ ] While any trip alert rings, guidance voice is muted and pending
  prompts are dropped. The banner stays visible under the alarm screen.
  Voice resumes after the last alert is dismissed or snoozed.
- [ ] A crash or exception in BC7 guidance is caught at the module
  boundary. It shows "Guidance stopped" with "Restart", and never reaches
  the trip service or the safety path (STD-CODE rule 5).
- [ ] An instrumented test kills the process during guidance and asserts
  the R25 alert (joins STD-TESTING rule 2's safety-path set).
- [ ] No route-aware early firing is built. If one is ever proposed, it
  may only make an alarm earlier (Law 2) and needs its own review.

**Off-route and reroute (fair use; ADR-0013 point 6)**
- [ ] A reroute is requested only on a confirmed off-route signal
  *(v0.3.0: more than max(50 m, the fix's accuracy) from the route on two
  fixes in a row; a fix worse than 100 m never counts)*, at most **once every 30 s**, and at most **30 per hour** per
  client. `Retry-After` is honoured.
- [ ] While waiting, throttled or failing: "Reroute paused. Follow the
  line or head to Grocer A (1.2 km straight-line)". The last route stays
  drawn.
- [ ] Reroute requests carry only the coordinates (position and remaining
  stops) and the mode, in the POST body (STD-API 4; Law 5).

**Offline (Law 9)**
- [ ] Without a network, the last route and its maneuvers stay in memory
  and guidance continues along it. Off-route shows "No reroute while
  offline". The straight-line distance to the next stop stays visible.
  Alarms are unaffected.
- [ ] Starting guidance with no route and no network: "Guidance needs a
  connection to start. Your alarms are still armed."

**Map**
- [ ] The camera follows with bearing and tilt, through DOM-MAP. Under
  reduced motion it jumps, with no fly-to (STD-ACCESSIBILITY rule 4).
  Panning pauses following, and "Re-centre" resumes it *(v0.3.0: the
  map's locate-me button is the Re-centre control during a trip; its
  TalkBack label says so)*.
- [ ] The skin, the boundary guard and attribution stay DOM-MAP's. No
  second map view is created (ADR-0013: no `navigation-ui-android`).

**Provider risk**
- [ ] The app depends only on Kairos's guidance endpoint schema. A
  provider swap is server-side (DOM-GATEWAY Invariant 4).
  Attribution from the response is shown (R11).

### 4. API Surface

- *(v0.3.0)* `GuidanceApi` (`feature/routing/api`), a sibling of
  `RoutingApi`: `startGuidance(origin, stops, mode)`, `onFix(position,
  accuracy)`, `updateStops(stops)`, `changeMode(mode)`, `nextStop()`,
  `stopGuidance()`, `setVoice(on)`, `setAlarmRinging(ringing)`,
  `guidance: StateFlow<GuidanceState>`. Labels never leave the device.
- Gateway: `POST /v1/route/guidance` (DOM-GATEWAY v1.1.0)

### 5. Events

#### Publishes

- None on the bus. The state flows to `app/` only.

#### Consumes

- LocationFixAcquired (DOM-LOCATION), through `fixes(trip scope)`

*(DOM-ROUTING v1.1.0)*

### 6. Data Changes

- None persisted. The route and maneuvers are in memory only. After a
  restart, guidance is restarted by the user.
- Settings: `guidanceVoiceOn` (default true).

### 7. Edge Cases & Validations

- An alarm rings mid-maneuver: the voice is muted and the alarm plays
  (Law 1).
- A tunnel: *(v0.3.0)* the engine has no dead reckoning, so the banner
  holds its last frame until fixes return; fixes worse than 100 m never
  trigger a reroute. The trip's R3 logic stays BC1's and is unaffected.
- The user reaches stop C before B (errand): C's alarm rings. Guidance
  keeps the order until the user marks C done or taps "Next stop".
- TTS voice data missing: guidance shows "Voice unavailable" and stays
  visual. Never an error dialog.
- Provider `NoRoute` (for example, an island stop): "No road route to
  Grocer A". The straight line stays.
- A 429 storm across clients: the per-client caps, nginx `limit_req`,
  and the provider aggregate ≤1 request/s.
- A native crash or OOM in the guidance SDK kills the app process
  including TripService; this is detectable and handled by the R25 path
  (watchdog, within the S3 bound), a known limit as in Law 1, never
  silent. *(v0.3.0: the in-house engine has no native code; an exception
  in it is caught as "Guidance stopped". An OOM still takes the R25
  path.)*

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-CODE | Yes | Rules 1, 2 and 5. The SDK is on the explicitly allowed list (v1.1.0), with no GMS location module; *(v0.3.0)* it is not used while the engine is in-house (ADR-0013 v0.2.0). |
| STD-API | Yes | Rules 4 and 5. |
| STD-SECURITY | Yes | Rule 7 (no coordinates in logs). |
| STD-ACCESSIBILITY | Yes | Rules 1, 2, 4 and 5. |
| STD-TESTING | Yes | The Law 2 equivalence test, reroute throttling, offline, and the alarm-mutes-voice test. |
| STD-PERFORMANCE | Yes | Battery: trip session with guidance active, per STD-PERFORMANCE v1.1.0. |
| STD-COMPLIANCE | Yes | Rule 1: the FGS `location` declaration text names "arrival alarms and turn-by-turn guidance during a user-started trip"; the declaration video still records a real trip and may show guidance. Rule 2: the disclosure. Rule 3: the Data safety form adds location sent to the routing provider during guidance (transient). Rule 6: attribution. |
| STD-OBSERVABILITY | Yes | Gateway provider error and reroute rates. |
| STD-SKINS | Yes | Rule 6 (route line and banner contrast). |
| STD-DATABASE | No | Nothing persisted. |
| STD-CICD | Yes | The dependency denylist runs over the SDK's tree. |

### 9. Definition of Done

- [ ] Criteria pass, including a real-road device run with a forced
  reroute and an offline segment.
- [ ] KC-197 is re-verified (version, MIT licence, no telemetry), and
  KC-198 is verified or OSRM-only is confirmed. *(Both done: KC-251,
  KC-249.)*
- [ ] *(v0.3.0)* DIV-020 is code-fixed: trip-scope fixes with the
  GUIDANCE hint reach guidance with the screen off, voice takes transient
  ducking audio focus (ADR-0013 point 8), and the banner has a Compose
  semantics test (live region once per maneuver, 48 dp labelled
  controls, 200% font without a truncated distance).
- [ ] ADR-0013, DOM-ROUTING v1.1.0, DOM-MAP v1.1.0, DOM-GATEWAY v1.1.0,
  ARCH-SYSTEM v1.3.0, STD-CODE v1.1.0 and FEAT-LOCATION-CONSENT v1.1.0 are
  Frozen.
- [ ] Play Console declarations updated before the first release
  containing guidance.
- [ ] The owner's go-ahead for the slice (ADR-0001 rule 6). Any paid or
  self-hosted provider stays the owner's decision (Law 7).

*Revision 0.2.0 (2026-12-10): profile per mode; none on Rail; Switch to walking (EVD-062; ADR-0014). Approved by the owner proxy with edits K1–K6 and Frozen (KC-217).*

*Revision 0.3.0 (2026-12-15): the guidance engine is in-house behind `GuidanceApi` (ADR-0013 v0.2.0; DIV-019; KC-252). Off-route, leg arrival and the tunnel case are defined by the engine, not the SDK; the API is `GuidanceApi`, a sibling of `RoutingApi`; the banner sits in the map's top column with "Next stop"; locate-me is the Re-centre control; `app/` relays trip-scope fixes. Laws, the Law 2 equivalence test, caps, Rail and offline rules are unchanged. Approved by the owner proxy and Frozen (KC-253, EVD-091).*
