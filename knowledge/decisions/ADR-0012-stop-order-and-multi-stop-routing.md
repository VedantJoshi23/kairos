---
id: ADR-0012
title: "Stop Order Suggestion and Multi-Stop Route Line"
version: 0.2.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-10
updated: 2026-12-16
milestone: M8
category: Decision
priority: High
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - ADR-0004
  - ADR-0011
required_by: []
related_documents:
  - DISC-HIDDEN-BUSINESS-RULES
related_domains:
  - DOM-ROUTING
  - DOM-GATEWAY
related_features:
  - FEAT-ERRAND-TRIP
  - FEAT-ROUTE-PREVIEW
  - FEAT-PROVIDER-GATEWAY
related_decisions:
  - ADR-0001
  - ADR-0007
  - ADR-0008
tags:
  - technology
  - routing
risk: Medium
complexity: Medium
---

# ADR-0012: Stop Order Suggestion and Multi-Stop Route Line

Technology decision under Oriveda `OV-004`. It extends ADR-0004
(Frozen), which named the OSRM demo for single-leg route preview. It does
not change ADR-0004's decisions. Lifecycle: **Frozen** v0.1.0 (2026-12-10), after owner-proxy review
(ADR-0001) with edits C1–C7 (KC-200). **v0.2.0 Frozen** (2026-12-16, DIV-028, KC-296,
KC-303, KC-304): the open path, the never-longer guard and the pre-trip re-anchor.

## Context

The owner wants the map to "find a way to cover all three points"
(KC-188). An errand trip needs an order of visit and a line through the
stops, with distance and ETA per leg (KC-192). Constraints: zero spend
(Law 7), provider fair use (R10, Law 10), transient coordinates (Law 5),
and an offline core (Law 9). Alarms never depend on the order
(ADR-0011). Evidence: KC-089, KC-195, KC-196.

## Options Considered

- **OSRM `trip` service through the gateway (chosen for order).** The
  same provider and terms as ADR-0004 (KC-195). It returns the order and
  the leg geometry in one call (KC-196).
- **OSRM `table` (a duration matrix) through the gateway, with the solver
  on the device.** Same cost. It moves the solver into the app, and still
  needs a `route` call for the line. Kept as a server-side swap option.
- **A pure on-device heuristic only.** Works offline. It orders by
  straight line, which ignores rivers and one-way systems. Chosen as the
  **fallback**, not the default.
- **Valhalla `optimized_route` (FOSSGIS).** The terms are unverified
  (ADR-0004's open research item). A possible server-side swap.

## Decision

1. **New gateway endpoint** `POST /v1/route/multi`. It takes the origin
   (the user's position, or the first stop if there is no fix), 1–10
   stops, the travel mode, `optimise: true|false`, and an optional fixed
   last stop. Coordinates go in the POST body only (STD-API 4).
   - `optimise: true` → OSRM `trip` with `source=first`. With a fixed last
     stop: `roundtrip=false&destination=last`. Without one:
     *(v0.2.0)* `roundtrip=false&destination=any`, an open path that ends
     wherever is shortest (KC-296, KC-303; this replaces v0.1.0's
     `roundtrip=true` with the closing leg dropped, which optimised the
     loop and could return a longer open path than the user's order).
   - *(v0.2.0)* **Never longer.** The client applies a suggested order
     only when it is strictly shorter than the user's current order: by
     road when the current order's road line is already held (the plan
     draws it, so no extra request), otherwise by straight line. When it
     is not shorter, the user's order stays and the label reads "No
     shorter order found by road" (or the straight-line cause label
     followed by ": no shorter order found"). The label never claims the
     user's order is the shortest: the solver is a heuristic. A fixed
     last stop that is not already last has no order to keep and is
     not guarded.
   - `optimise: false` → OSRM `route` through the stops in the given
     order.
   - The response holds the order (when optimised), per-leg distance and
     duration, the leg geometry and provider attribution (R11).
   - `NoTrips` or any provider failure → `503`; throttling → `429` with
     `Retry-After`. The client degrades (point 3).
2. **Rate and cache.** This counts against OSRM's aggregate ≤1 request/s
   (DOM-GATEWAY Invariant 1). There is a per-client cap of **6 requests
   per minute** on this endpoint, and the client only calls it on a user
   action: open the plan, "Suggest order", or an edit to the stops in the
   plan. It never polls during a trip. *(v0.2.0)* One more trigger,
   before a trip only: while the plan is open and no trip runs, the
   line's origin moves to the user's fix once the fix is more than
   150 m from it, so the line starts at "You" (DIV-028 item 4); the
   client budget bounds it. During a trip the origin moves only when the
   stops, the mode or the consent change, never with the fix. Cache keys use coarsened
   coordinates (Law 5), with a short TTL.
3. **Fallback on the device** (in DOM-ROUTING, no network): order by
   **nearest neighbour on straight-line distance**, starting from the
   origin. This is used when the client is offline, the gateway is
   unavailable, or the request is throttled. The line is drawn as
   straight segments, labelled "Straight-line order (offline)", with
   straight-line distances and **no ETA**. The user's own order is
   always kept if they set one.
4. **Law 5 reading.** The request carries only coordinates and the mode.
   It carries no stop labels, notes, items, alarm data or trip ID. It is
   a route query under Law 5's transient-coordinates clause, not trip
   state leaving the device. The gateway stores nothing linked to the
   client and logs no coordinates (DOM-GATEWAY Invariant 2).
5. **Not turn-by-turn.** This ADR covers the order and the overview line.
   Guidance is ADR-0013.

## Consequences

- One more endpoint under the same zero-spend provider. Its exposure to
  the volunteer service is the same as ADR-0004's (TD1, TD2).
- With 10 stops, OSRM uses its farthest-insertion heuristic (KC-196). The
  order is a suggestion, and the user can reorder.
- The order and the line never feed alarm evaluation (Law 2, ADR-0011).

## Revisit Criteria

- OSRM throttling, a policy change, or `NoTrips` rates above about 5%
  (STD-OBSERVABILITY provider error metrics).
- The FOSSGIS terms are verified (KC-198). Valhalla may then replace
  OSRM server-side, with no app release (DOM-GATEWAY Invariant 4).

*Revision 0.2.0 (2026-12-16): point 1 uses the open path (`roundtrip=false&destination=any`, verified on the FOSSGIS car, bike and foot servers, KC-296, KC-303) and adds the never-longer guard with an honest label; point 2 adds the pre-trip re-anchor of the line's origin, never during a trip. From the release 1.0.0 bug bash (DIV-028). Approved by the owner proxy and Frozen (KC-304, EVD-106).*
