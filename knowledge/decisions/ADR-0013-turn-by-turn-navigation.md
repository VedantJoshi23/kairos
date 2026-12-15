---
id: ADR-0013
title: "Turn-by-Turn Navigation Enters Scope, on a Free Stack"
version: 0.2.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-10
updated: 2026-12-15
milestone: M8
category: Decision
priority: High
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - ADR-0004
  - ADR-0005
  - ADR-0011
  - ADR-0012
required_by: []
related_documents:
  - DISC-TECHNICAL-DEBT
  - DISC-RECOMMENDATIONS
  - DISC-FEATURE-INVENTORY
related_domains:
  - DOM-ROUTING
  - DOM-GATEWAY
  - DOM-MAP
  - DOM-LOCATION
related_features:
  - FEAT-TURN-BY-TURN
  - FEAT-ERRAND-TRIP
related_decisions:
  - ADR-0001
  - ADR-0003
tags:
  - technology
  - routing
  - scope
risk: High
complexity: High
---

# ADR-0013: Turn-by-Turn Navigation Enters Scope, on a Free Stack

Scope reversal and technology decision under Oriveda `OV-004`.
Lifecycle: **Frozen** v0.2.0 (2026-12-15): the guidance engine is
in-house, behind `GuidanceApi`, because navigation-core cannot be compiled
with the project's toolchain (KC-252, KC-253; DIV-019). v0.1.0 was Frozen
2026-12-10, after owner-proxy review
(ADR-0001) with edits C1–C7 (KC-200). The reversal itself is the **owner's decision** (KC-190), so
it needs no escalation. The stack below is the drafting agent's
recommendation, which the proxy approved (KC-200).

## Context

Turn-by-turn navigation was deferred out of the MVP, because the
reference app's navigation was its most fragile area (KC-035). The
deferral is recorded in TD10 (DISC-TECHNICAL-DEBT), in
DISC-FEATURE-INVENTORY's out-of-scope list, in DISC-RECOMMENDATIONS
"Remove", and in DOM-ROUTING's "Does NOT own". On 2026-12-10 the owner
decided: "navigation pathway if we can use any available tools for free
to develop the turn-by-turn navigation, proceed to achieve that" (KC-190).
Constraints:
- Law 2: navigation never touches the alarm trigger.
- Law 3: no new location scope.
- Law 5: transient coordinates.
- Law 7: zero spend.
- Law 8: no telemetry.
- Law 9: offline degradation.
- Law 10: provider limits.
- Law 13: only BC2 touches location APIs.
- Law 14.
Evidence: KC-195–KC-199.

## Options Considered

**Guidance SDK**
- **maplibre-navigation-android `navigation-core`** (chosen in v0.1.0;
  *(v0.2.0)* **not adopted for now**). MIT, free and maintained, and it
  works with MapLibre Android 11 (KC-197, KC-251). It provides route
  progress, off-route detection, instruction timing and leg arrival.
  *(v0.2.0)* Every 5.0.x release needs a newer Kotlin than the project's
  2.0.21: 5.0.0 and 5.0.1 are built on Kotlin 2.4 (metadata 2.4.0,
  KC-252), pre11 to pre14 on 2.2 to 2.3. Only 5.0.0-pre0 to pre10 (Kotlin
  2.1.0, January to August 2025) could be read by Kotlin 2.0.21, and those
  are superseded pre-releases with no fixes. 4.0.0 (Kotlin 2.0.0) is
  served only by JitPack, uses the older Java model, and its build
  declares Play Services location. None is a production dependency
  (KC-253). It stays on STD-CODE's allowed list (v1.1.0) and is the first
  revisit option once the toolchain moves.
- **Its `navigation-ui-android` module.** It brings its own map view and
  camera. That would bypass DOM-MAP's skins, the boundary-layer guard and
  the attribution control (DOM-MAP Invariants 1, 2 and 4). **Not
  adopted.** The banner and controls are built in `feature/routing/ui`
  with the design system.
- **Its `navigation-location-gms-android` module.** It calls the fused
  location provider directly, which breaks Law 13. **Not adopted.**
  Fixes reach the SDK through a LocationEngine adapter in BC7. The
  adapter wraps `LocationApi.fixes(trip scope)` from BC2's `api/`.
- **Ferrostar, or a custom engine.** Ferrostar is a younger cross-platform
  stack. A custom engine repeats the fragility of KC-035. Both are kept as
  revisit options.
- *(v0.2.0)* **A small in-house engine (chosen).** It follows the route the
  gateway already returns (point 5): it decodes the polyline, snaps each
  fix to the route, tracks the step and the leg, and times the banner and
  voice text the gateway sends. The KC-035 risk is narrowed rather than
  repeated: the engine is pure Kotlin with no platform, map or location
  code, it is JVM-tested at each boundary, and it sits behind a narrow
  `GuidanceApi`, so the SDK can replace it without touching the trip, the
  map or the gateway (KC-253).
- *(v0.2.0)* **Upgrade the whole toolchain now** (Kotlin 2.4, KSP2, AGP,
  Compose, Hilt, Room, detekt 2) to use the SDK. Not now: it moves every
  module, including the trip database and the safety path, for one
  feature, and detekt 1.x (the custom LocationInterpolation rule) does
  not support it. It is planned as its own slice; guidance then reconsiders
  the SDK on evidence.

**Directions provider** (all through BC10, Law 10)
- **FOSSGIS public Valhalla.** It emits voice and banner instructions in
  an OSRM-compatible format. Its terms are unverified (KC-198).
  **Preferred, once the terms are verified.**
- **OSRM demo, `route` with `steps=true`.** The terms are known (KC-195).
  It has maneuvers but no voice or banner text, so the gateway generates
  the English instruction text. **The fallback, and the default until
  KC-198 is verified.**
- **Paid or self-hosted routing.** Spend, or VM capacity beyond TD2.
  **Owner-reserved** (Law 7; ADR-0001 rule 2). Not decided here.

**Voice:** on-device Android `TextToSpeech`. It is free and works
offline once the voice data is present. No cloud TTS.

## Decision

1. **Scope.** Turn-by-turn guidance is in scope as FEAT-TURN-BY-TURN,
   owned by DOM-ROUTING (BC7). It covers a single-stop trip and each leg
   of an errand trip, in the trip's current order. TD10 is closed by this
   ADR. The out-of-scope lines are revised (Frozen with this ADR, KC-200) and cite it:
   DISC-TECHNICAL-DEBT v1.2.0, DISC-RECOMMENDATIONS v1.1.0,
   DISC-FEATURE-INVENTORY v1.1.0 and DOM-ROUTING v1.1.0.
2. **Only inside a trip.** Guidance runs only while a user-started trip
   session is active. It is started by the user from the active trip
   card, and it stops on TripEnded. It never starts a service and never
   requests location itself. It consumes BC2's trip-scope fixes (Law 3;
   KC-101 already names "navigation session" inside the logging scope).
   Guidance without an armed trip is not offered.
3. **Law 2 is absolute.** Guidance never feeds, delays, suppresses,
   dismisses or replaces an alarm. Its leg arrival is informational only.
   The trip engine (BC1) does not depend on BC7 (DOM-TRIP §7 unchanged).
   A guidance failure or crash is isolated from the trip service and the
   safety path.
4. **Stack.** *(v0.2.0)*
   - An in-house engine in `feature/routing/domain` behind
     `GuidanceApi` (`feature/routing/api`), a sibling of `RoutingApi`.
     It reads only the gateway's route (point 5) and the fixes `app/`
     hands it. Off the route means more than max(50 m, the fix's
     accuracy) from the line on two fixes in a row, with fixes worse than
     100 m never counting; the leg's stop is reached within 30 m of its
     end. It has no dead reckoning.
   - `org.maplibre.navigation:navigation-core` 5.x stays on STD-CODE's
     explicitly allowed list (STD-CODE v1.1.0), on the same two
     conditions: no `navigation-location-gms-android`, and no telemetry
     or analytics in the resolved dependency tree (Law 8; checked in CI
     by the denylist). Adopting it later replaces the engine behind
     `GuidanceApi` only.
   - Android `TextToSpeech` for voice.
5. **Gateway.** A new `POST /v1/route/guidance` takes the origin, the
   remaining stops in order and the mode. It returns one directions
   response in the SDK's route schema, with maneuvers, banner and voice
   text, and attribution. The gateway normalises the provider's response
   (the anticorruption layer, DOM-GATEWAY Invariant 4), so Valhalla, the
   OSRM demo or a later provider can be swapped server-side with no app
   release.
6. **Fair use and reroutes.**
   - The provider aggregate stays at ≤1 request/s (DOM-GATEWAY
     Invariant 1).
   - The guidance endpoint has a per-client cap of **4 requests per
     minute and 30 per hour**.
   - The client reroutes only on the SDK's confirmed off-route signal, at
     most once every **30 s**, and it honours `Retry-After`.
   - When throttled or offline, the client keeps the last route and its
     maneuvers and shows "No reroute while offline" or "Reroute paused".
     Alarms are unaffected (Law 9).
7. **Law 5.** The guidance and reroute requests carry only coordinates
   and the mode. They are transient route queries, like ADR-0012 point 4.
   Because trip-time positions now reach the gateway during guidance, the
   prominent disclosure names "turn-by-turn guidance"
   (FEAT-LOCATION-CONSENT v1.1.0), and the Data safety form is updated
   (R12).
8. **Audio.** Voice uses `USAGE_ASSISTANCE_NAVIGATION_GUIDANCE` with
   transient, ducking audio focus. While any trip alert is ringing, voice
   prompts are muted and queued prompts are dropped. The alarm is never
   masked (Law 1).

## Consequences

- TD10 is closed. *(v0.2.0)* KC-035's fragility risk is carried by a
  small, tested in-house engine rather than a maintained SDK, and the
  alarm is isolated from it (GuidanceLawTest).
- New exposure to volunteer routing services under reroute load. The
  provider can be swapped server-side. Scaling past fair use is the
  owner's call (KC-199).
- DOM-MAP gains a camera "follow with bearing" mode, and BC7 gains a
  declared dependency on BC2's `api/` (ARCH-SYSTEM v1.3.0).

## Revisit Criteria

- Provider throttling, or a terms change (TD1, TD2).
- The pre-adoption check (KC-197 notes) finds telemetry or a licence
  problem in the SDK.
- The owner approves a paid or self-hosted provider (Law 7).
- *(v0.2.0)* The toolchain slice lands (Kotlin 2.4 or later): compare
  navigation-core with the in-house engine on the same real-road runs
  before any swap.
- *(v0.2.0)* Real-road runs show the engine's snapping, off-route or
  timing to be unreliable.

*Revision 0.2.0 (2026-12-15): the guidance engine is in-house behind
`GuidanceApi`; navigation-core stays allowed but is not used, because no
production release of it compiles with Kotlin 2.0.21 (DIV-019; KC-252,
KC-253). Points 1–3 and 5–8 are unchanged. Approved by the owner proxy and
Frozen (KC-253, EVD-091).*
