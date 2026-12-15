---
id: DOM-ROUTING
title: "Domain: Routing"
version: 1.3.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-11-02
updated: 2026-12-15
milestone: M5
category: Domains
priority: Low
depends_on:
  - ARCH-SYSTEM
  - CONST-CORE
required_by: []
related_documents:
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-DATA-MODEL
related_domains: [DOM-KERNEL, DOM-LOCATION, DOM-MAP]
related_features: [FEAT-ROUTE-PREVIEW, FEAT-TURN-BY-TURN, FEAT-ERRAND-TRIP]
related_decisions: [ADR-0004, ADR-0012, ADR-0013]
tags:
  - domain
risk: Low
complexity: Low
---

# Domain: Routing (BC7)

> **v1.2.0 is Frozen** (2026-12-10, EVD-062, ADR-0014,
> FEAT-COMMUTE-MODE), after owner-proxy approval with edits K1–K6 (KC-217).

**Tier:** Thin in v1.0.0. **Full from v1.1.0**: it gains the stop-order rules and turn-by-turn guidance, which sit next to the alarm and consume trip-scope location (ADR-0012, ADR-0013).

Authored under Oriveda `OV-006` (Frozen) through `PRM-DOMAIN`.
Lifecycle: **Frozen** v1.0.0 (2026-11-02, KC-164), after owner-proxy
review (ADR-0001). **v1.1.0 is Frozen** (2026-12-10,
EVD-058, ADR-0012, ADR-0013), after owner-proxy approval with edits C1–C7 (KC-200). It binds to CONST-CORE and ARCH-SYSTEM (both
Frozen). Ownership is restated from
ARCH-SYSTEM §1, not re-derived.

## 1. Overview

An online route preview (line, distance, ETA) for walk, cycle and drive. *(v1.1.0)* Also the multi-stop line with per-leg distance and ETA, the stop-order suggestion with an offline straight-line fallback, and turn-by-turn guidance inside an active trip.

## 2. Ownership

### Owns

- The route-preview client
- *(v1.1.0)* The multi-stop route client and the **stop-order suggestion**, including the on-device nearest-neighbour fallback (ADR-0012)
- *(v1.1.0)* **Turn-by-turn guidance**: *(v1.3.0)* the in-house guidance engine (route following, off-route, leg arrival) behind `GuidanceApi`, the gateway guidance port, the banner and voice content, and reroute throttling (ADR-0013 v0.2.0). Fixes reach it from `app/`, which relays BC2's trip-scope stream; it reads no location itself

### Explicitly Does NOT Own

- Provider policy (DOM-GATEWAY)
- ~~Turn-by-turn navigation (out of the MVP, TD10)~~: moved into scope by the owner (KC-190; ADR-0013, v1.1.0)
- Alarms, stops and their order as stored (DOM-TRIP)
- The camera and map rendering (DOM-MAP)
- Platform location APIs (DOM-LOCATION; Law 13)

## 3. Invariants

v1.0.0: N/A, derived from DOM-GATEWAY's routing endpoint. The preview shows 'unavailable' offline or on failure (ADR-0004).

*(v1.1.0)*

### Invariant 1

> Nothing in this domain feeds, delays, suppresses or dismisses a trip alarm. Its output reaches DOM-TRIP only as an order the user accepts through `app/`.

**Source:** Law 2; ADR-0011; ADR-0013

### Invariant 2

> An order suggestion always returns. When offline, throttled or failing, it falls back to straight-line nearest-neighbour on the device, labelled as such and without an ETA.

**Source:** Law 9; ADR-0012

### Invariant 3

> Guidance runs only on trip-scope fixes from BC2's `api/`, starts no service and requests no location itself.

**Source:** Law 3; Law 13; ADR-0013

### Invariant 4

> Reroutes go out only on a confirmed off-route signal, at most once every 30 s and 30 times an hour per client, honouring Retry-After. Offline, the last route is kept.

**Source:** R10; Law 10; Law 9; ADR-0013

### Invariant 5

> Route, order and guidance requests carry only coordinates and the mode, in POST bodies, to the gateway only.

**Source:** Law 5; Law 10; STD-API 4

## 4. API Surface

- `RoutingApi.preview(from, to, mode)`
- *(v1.2.0)* `RouteMode` = WALK | CYCLE | DRIVE | **RAIL**. For RAIL, every call answers on the device (a straight line, straight-line nearest-neighbour order, guidance unavailable) and **sends no request** (ADR-0014)
- *(v1.1.0)* `RoutingApi.suggestOrder(origin, stops, mode, fixedLast?)`, `multiRoute(origin, orderedStops, mode)`, and *(v1.3.0)* `GuidanceApi`, a sibling interface: `startGuidance`, `onFix`, `updateStops`, `changeMode`, `nextStop`, `stopGuidance`, `setVoice`, `setAlarmRinging`, `guidance` (FEAT-TURN-BY-TURN v0.3.0)

## 5. Events

### Publishes

- None.

### Consumes

- None in v1.0.0. *(v1.1.0)* LocationFixAcquired, through `LocationApi.fixes(trip scope)`, for guidance only.

## 6. Data Ownership

- None (in-memory only). *(v1.1.0)* Settings field `guidanceVoiceOn`.

## 7. Dependencies

### Allowed

- `DOM-KERNEL`
- `DOM-LOCATION` (`api/` only, for guidance fixes; declared in ARCH-SYSTEM v1.3.0, v1.1.0)

### Forbidden

- `DOM-TRIP`
- `DOM-MAP` (the line and camera go through `app/`)
- `DOM-EXPLORATION`
- `DOM-CODEX`
- `DOM-PLACES`
- `DOM-OFFLINE`
- `DOM-ACCOUNT`
- DOM-GATEWAY is reached only over HTTP.

### Machine-checkable boundary

```yaml oriveda-boundary
domain: DOM-ROUTING
paths:
  - "android/feature/routing/**"
allowed_dependencies:
  - "DOM-KERNEL"
  - "DOM-LOCATION"
forbidden_dependencies:
  - "DOM-TRIP"
  - "DOM-MAP"
  - "DOM-EXPLORATION"
  - "DOM-CODEX"
  - "DOM-PLACES"
  - "DOM-OFFLINE"
  - "DOM-ACCOUNT"
```

## 8. Edge Cases & Validations

N/A in v1.0.0: failure means 'unavailable'. *(v1.1.0)* Offline order: the straight-line fallback. Offline guidance: keep the last route, 'No reroute while offline'. An alarm rings during guidance: voice muted (FEAT-TURN-BY-TURN). Provider NoTrips or NoRoute: the straight line.

## 9. Open Questions

- *(v1.1.0)* The FOSSGIS Valhalla terms (KC-198) decide whether Valhalla is the guidance provider (ADR-0013).
- *(v1.1.0, owner-reserved)* A paid or self-hosted routing provider if fair use cannot carry the load (KC-199; Law 7).

## Architecture Review (2026-11-02)

Checked against ARCH-SYSTEM v1.1.0, CONST-CORE and the DISC-DOMAIN-DISCOVERY
event catalogue: §5 and §7 match the declared api-level dependencies, and
the boundary block matches the prose. Divergences: none. Result: passes.

## Revision History

- **v1.1.0 (2026-12-10):** adds the multi-stop route, the
  stop-order suggestion (ADR-0012) and turn-by-turn guidance (ADR-0013;
  the owner's decision KC-190 reverses the TD10 deferral). The tier rises
  to Full, and a dependency on DOM-LOCATION's `api/` is declared. Approved by the owner proxy with edits C1–C7 and Frozen (KC-200).

*Revision 1.2.0 (2026-12-10): adds RAIL as a mode with no network routing (EVD-062; ADR-0014). Approved by the owner proxy with edits K1–K6 and Frozen (KC-217).*

*Revision 1.3.0 (2026-12-15): guidance is an in-house engine behind a sibling `GuidanceApi` instead of a navigation-core wrapper on `RoutingApi` (ADR-0013 v0.2.0; DIV-019). Invariants, dependencies and events are unchanged. Approved by the owner proxy and Frozen (KC-253, EVD-091).*
