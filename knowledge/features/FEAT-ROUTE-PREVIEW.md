---
id: FEAT-ROUTE-PREVIEW
title: "Kairos — Feature: Route Preview"
version: 1.3.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-11-02
updated: 2026-12-16
milestone: M6
category: Features
priority: Medium
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-DATA-MODEL
  - ADR-0004
  - DOM-ROUTING
  - FEAT-PROVIDER-GATEWAY
required_by: []
related_documents: []
related_domains:
  - DOM-ROUTING
  - DOM-MAP
  - DOM-LOCATION
related_features:
  - FEAT-ERRAND-TRIP
  - FEAT-TURN-BY-TURN
related_decisions:
  - ADR-0012
  - ADR-0013
tags:
  - feature
risk: Medium
complexity: Low
---

## Feature: Route Preview

> **v1.3.0 is Frozen** (2026-12-16, DIV-028, KC-304): a line that starts at "You"
> before a trip, and a suggested order that is never longer.
>
> **v1.2.0 was Frozen** (2026-12-10, EVD-062, ADR-0014,
> FEAT-COMMUTE-MODE), after owner-proxy approval with edits K1–K6 (KC-217).

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE`.
Lifecycle: **Frozen** v1.0.0 (2026-11-02, KC-166), after owner-proxy
rounds 1–2 (ADR-0001). Freezing does not start implementation (KC-107).
**v1.1.0 is Frozen** (2026-12-10, EVD-058, ADR-0012), after owner-proxy approval with edits C1–C7 (KC-200).

**Context.** Binds: CONST-CORE v1.0.0, ARCH-SYSTEM v1.1.0, ADR-0002..0009
v1.0.0, DISC-HIDDEN-BUSINESS-RULES v1.1.0 and DISC-DATA-MODEL v1.2.0;
its owning `DOM-ROUTING` v1.0.0 and `DOM-MAP` v1.0.0, `DOM-LOCATION` v1.0.0. STD-* v1.0.0 (all Frozen).

**Tier:** **Medium.** It was converted from a spec card, because it crosses domains through app/ and the gateway. *Tier rule (proxy ruling):* a feature "touches" a
High-tier spec only when it adds to or changes that spec or its
enforcement path. Using frozen, already-declared APIs does not count.

**Slice:** **3.**

### 1. Overview

Shows line, distance and ETA for walk, cycle and drive between the user's position and a chosen place. *(v1.1.0)* For an errand trip it shows one line through all stops in the current order, with distance and ETA per leg, and a 'Suggest order' action (ADR-0012). Live guidance is FEAT-TURN-BY-TURN.

### 2. Owning Domain

**Owning domain:** `DOM-ROUTING`, exactly one.

**Cross-domain calls.** Each call matches the Allowed list of the domain
that initiates it. `app/` handoffs go through the composition root and
add no module dependency.

- → DOM-GATEWAY over HTTP only.
- **via app/**: the 'from' point (from DOM-LOCATION's api); the line as a DOM-MAP overlay; 'Wake me' → TripApi.arm.

### 3. Acceptance Criteria

- [ ] Online: the route is drawn and distance and ETA are shown. Coordinates go in **POST bodies** (STD-API 4), as transient queries (Law 5).
- [ ] The route survives a skin switch (DOM-MAP Invariant 4).
- [ ] The route's mode becomes the default travel mode when arming (R22). *(v1.2.0)* The preview uses the commute mode: foot, bike, or car (labelled "by road (car estimate)"). On **Rail** it draws a straight line labelled "Rail: straight line (no rail routing)", with straight-line distance, no ETA and no request (ADR-0014).
- [ ] The preview **never feeds the alarm trigger** (Law 2).
- [ ] Offline or on failure: 'unavailable', with 'Wake me' offered.
- [ ] *(v1.1.0)* **Multi-stop:** with 2–10 stops, `multiRoute` draws one line in the current order. A leg list shows 'You → Grocer A · 1.2 km · 6 min', and so on, plus totals. The ETA is labelled as a road estimate and never appears as an alarm promise (Law 2).
- [ ] *(v1.1.0)* **Suggest order:** `suggestOrder` returns the OSRM trip order online. Offline, throttled or failing, it returns the straight-line nearest-neighbour order, labelled 'Straight-line order (offline)', with straight segments and no ETA. Accepting it calls `TripApi.reorderStops` through `app/`. A user order is never replaced without a tap. *(v1.3.0)* A suggestion is offered only when it is strictly shorter than the current order (ADR-0012 v0.2.0 point 1); otherwise the current order stays, labelled "No shorter order found by road" or "<straight-line cause label>: no shorter order found".
- [ ] *(v1.1.0)* Requests are sent only on a user action or a stop edit, never polled, and carry only coordinates and the mode (Law 5; ADR-0012).
- [ ] *(v1.3.0)* **The line starts at "You" before a trip** (DIV-028 item 4). With no trip running, while a pin or the arm form is open and the app is on screen, the held fix is refreshed every 15 s, only when a fix was already taken (no new prompt, no request to the gateway; Law 3). A single-destination preview drawn from more than 150 m behind the current fix is dropped, and the user taps Route again. The plan's line re-anchors to the fix once it is more than 150 m from the line's origin (ADR-0012 v0.2.0 point 2), within the client budget. **During a trip** the line's origin moves only when the stops, the mode or the consent change, never with the fix.
- [ ] *(v1.1.0)* Stop markers are numbered in order and differ by shape and label (STD-ACCESSIBILITY rule 3).

### 4. API Surface

- `RoutingApi.preview(from, to, mode)`
- *(v1.1.0)* `RoutingApi.suggestOrder`, `multiRoute`

### 5. Events

#### Publishes

- None.

#### Consumes

- None.

*(a subset of `DOM-ROUTING`'s declared events)*

### 6. Data Changes

- None (in-memory).

### 7. Edge Cases & Validations

- A gateway 429 or 503: 'unavailable'. *(v1.1.0)* For order: the straight-line fallback.
- *(v1.1.0)* OSRM `NoTrips` (a stop on an unconnected island): the straight-line order, and the affected leg says 'No road route'.

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-API | Yes | Rule 4. |
| STD-SECURITY | Yes | Rule 7. |
| STD-COMPLIANCE | Yes | Rules 3 and 6. |
| STD-ACCESSIBILITY | Yes | Rule 2. |
| STD-TESTING | Yes |  |
| STD-PERFORMANCE | No |  |
| STD-CODE | Yes |  |
| STD-CICD | Yes |  |
| STD-DATABASE | No |  |
| STD-OBSERVABILITY | No |  |
| STD-SKINS | Yes | Rule 6 (route line contrast). |

### 9. Definition of Done

- [ ] Criteria pass.
- [ ] FEAT-PROVIDER-GATEWAY is deployed.

### Architecture Review (2026-11-02)

Checked against the owning domain's Frozen spec: one owner; every cross-domain
call matches the initiator's Allowed list or goes through an `app/` handoff;
events and data stay within the domain; §8 cites the relevant Standards.
Result: passes (KC-166).

*Revision 1.0.1 (2026-11-02): app renamed from Etak to Kairos per ADR-0010 (identity text only, non-semantic).*

*Revision 1.1.0 (2026-12-10): multi-stop line, per-leg distance and ETA, and order suggestion with an offline fallback (EVD-058; ADR-0012). Still no guidance here: that is FEAT-TURN-BY-TURN (ADR-0013). Approved by the owner proxy with edits C1–C7 and Frozen (KC-200).*

*Revision 1.2.0 (2026-12-10): profile per commute mode; Rail is a straight line with no request (EVD-062; ADR-0014). Approved by the owner proxy with edits K1–K6 and Frozen (KC-217).*

*Revision 1.3.0 (2026-12-16): from the release 1.0.0 bug bash (DIV-028 items 3 and 4). The never-longer order rule, the 15 s fix refresh while a pin or the arm form is open, the dropped stale preview and the pre-trip re-anchor of the plan's line; during a trip the origin never follows the fix. Approved by the owner proxy and Frozen (KC-304, EVD-106).*
