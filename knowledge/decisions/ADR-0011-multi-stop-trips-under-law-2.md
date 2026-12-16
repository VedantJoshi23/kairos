---
id: ADR-0011
title: "Multi-Stop Trips: Law 2 Applies Per Stop"
version: 0.1.1
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-10
updated: 2026-12-16
milestone: M8
category: Decision
priority: Critical
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - DOM-TRIP
required_by: []
related_documents:
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-DATA-MODEL
related_domains:
  - DOM-TRIP
related_features:
  - FEAT-ERRAND-TRIP
  - FEAT-ARRIVAL-ALARM
related_decisions:
  - ADR-0001
  - ADR-0005
tags:
  - constitution
  - trip
risk: High
complexity: Medium
---

# ADR-0011: Multi-Stop Trips: Law 2 Applies Per Stop

Lifecycle: **Frozen** v0.1.0 (2026-12-10; v0.1.1 patch 2026-12-16, DIV-028), after owner-proxy review
(ADR-0001) with edits C1–C7 (KC-200). It records how CONST-CORE Law 2 reads when one trip has
several destinations. **It changes no Law's wording** and is not a
Constitution amendment (`OV-002`). If the proxy decides the wording must
change, this ADR becomes the amendment record and the change escalates
under ADR-0001 rule 3.

## Context

The owner asked for several pins per trip, each with its own alarms and
its own item list (KC-186, KC-188). Law 2 speaks of "the destination"
and of "one trip session" holding "every armed alarm". DOM-TRIP
Invariants 1–3, R2, R3, R17 and R24 were written for one destination.
DISC-FEATURE-INVENTORY lists "checkpoint alarms on intermediate points"
as out of scope because they are route-dependent (KC-095). An errand stop
must not turn into one of those.

## Options Considered

- **Several concurrent trips, one per pin.** Each would need its own
  foreground service and its own R25 path, and would break "one trip
  session" (Law 2, R2). Rejected.
- **Stops armed in sequence: only the next stop's alarms are live.** This
  makes the order, which is a route-derived suggestion, gate whether an
  alarm can fire. Reaching stop C before stop B would be silent: a
  route-dependent "never at all" under Law 2. Rejected.
- **One session, many stops, every stop's alarms armed at once (chosen).**

## Decision

1. **A stop is a destination.** In Law 2, "the destination" of an alarm
   is the stop that alarm belongs to. Every alarm fires on the
   straight-line distance from the device to its own stop and on nothing
   else.
2. **Order never gates an alarm.** All armed alarms of all stops are
   evaluated on every fix, whatever the suggested or chosen order. The
   order and the route line are display aids (ADR-0012). A route-aware
   refinement may only make an alarm fire earlier (Law 2). None is
   specified now.
3. **One session holds every stop.** One foreground service holds every
   armed alarm of every stop (R2). The session ends when every alarm has
   fired and been dismissed, or the user ends the trip. Marking a stop
   done, or removing it, is an explicit user edit of that stop's alarms.
   It is the same kind of edit as removing an alarm during a trip, which
   FEAT-ARRIVAL-ALARM §3 already allows. It needs a confirmation while
   any of that stop's alarms is still armed.
4. **Per-stop reading of the rules:**
   - R17: each stop has its own arrival distance, min(the mode default;
     the smallest armed radius at that stop).
   - R3: location loss is judged against every stop that still has an
     armed alarm. The alert names the nearest such stop.
   - R4: the inside-radius check runs per alarm, per stop. *(v0.1.1)*
     When one arming covers several stops, the user is asked once, in
     one dialog that lists each affected stop with its own arrival
     distance (DIV-028).
   - R24: progress means getting closer to any stop that still has an
     armed alarm, or any stop changing state.
   These are recorded as R27 in DISC-HIDDEN-BUSINESS-RULES v1.2.0.
5. **Not a checkpoint alarm.** A stop is a place the user chose to go.
   Its alarm does not depend on the route. Route-dependent checkpoint
   alarms stay out of scope (KC-095).
6. A one-stop trip is the degenerate case, and it behaves exactly as
   FEAT-ARRIVAL-ALARM v1.0.1 does today.

## Consequences

- DOM-TRIP v1.2.0, FEAT-ARRIVAL-ALARM v1.1.0, DISC-DATA-MODEL v1.4.0 and
  DISC-HIDDEN-BUSINESS-RULES v1.2.0 are revised (approved and Frozen with this ADR, KC-200) and cite this
  ADR.
- Two stops close together can ring at once. FEAT-ERRAND-TRIP §3 defines
  how one alarm screen presents both. Neither alarm is suppressed.
- More armed alarms mean more R3 candidates. The R3 rule picks the
  nearest stop, so the alert stays one alert.

## Revisit Criteria

- The proxy or owner reads Law 2's wording as one destination only. The
  wording then needs an amendment, escalated under ADR-0001 rule 3.
- A route-aware early-firing refinement is proposed. It needs its own
  review against Law 2's "only earlier" clause.

*Revision 0.1.1 (2026-12-16, patch): point 4's R4 line separates the per-alarm check from the asking, which is one dialog per arming (DIV-028). Law 2's reading is unchanged. Approved by the owner proxy and Frozen (KC-304, EVD-106).*
