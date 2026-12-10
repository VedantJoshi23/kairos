---
id: DOM-TRIP
title: "Domain: Trip & Alarms"
version: 1.3.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-11-02
updated: 2026-12-10
milestone: M5
category: Domains
priority: Critical
depends_on:
  - ARCH-SYSTEM
  - CONST-CORE
required_by: []
related_documents:
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-DATA-MODEL
related_domains: [DOM-KERNEL, DOM-LOCATION, DOM-MAP]
related_features: [FEAT-ARRIVAL-ALARM, FEAT-ERRAND-TRIP, FEAT-ALARM-CUSTOMISATION]
related_decisions: [ADR-0005, ADR-0006, ADR-0011]
tags:
  - domain
risk: High
complexity: High
---

# Domain: Trip & Alarms (BC1)

> **v1.3.0 is Frozen** (2026-12-10, EVD-062, ADR-0014,
> FEAT-COMMUTE-MODE), after owner-proxy approval with edits K1–K6 (KC-217).

**Tier:** Full

Authored under Oriveda `OV-006` (Frozen) through `PRM-DOMAIN`.
Lifecycle: **Frozen** v1.0.0 (2026-11-02, KC-164), after owner-proxy
review (ADR-0001). **v1.2.0 is Frozen** (2026-12-10, ADR-0011;
EVD-058), after owner-proxy approval with edits C1–C7 (KC-200). It binds to CONST-CORE and ARCH-SYSTEM (both
Frozen). Ownership is restated from
ARCH-SYSTEM §1, not re-derived.

## 1. Overview

The headline utility: user-started trips that hold one or more **stops** *(v1.2.0)*, each with one or more arrival alarms, and raise loud alerts on arrival, location loss, staleness and interruption. It is UI-independent (Law 13) and owns the AlertPort contract.

## 2. Ownership

### Owns

- Trip, Alarm, TripBootRecord (DP)
- *(v1.3.0)* The travel mode (R22) and the Settings field `commuteMode`, the remembered commute mode chosen first (FEAT-COMMUTE-MODE)
- *(v1.2.0)* **Stop** (a destination with a name, note and state) and **ChecklistItem**; the stop order as set by the user or accepted from a suggestion (it does not compute the order, ADR-0012)
- *(v1.2.0)* Alarm content: name, description, tone reference and vibration pattern, and their resolution and fallback (R28)
- Arming, pre-flight (R26) and the arm-inside-radius dialog logic (R4)
- Arrival evaluation (R1, R17), location-loss estimation (R3), stale-trip detection (R24)
- Interrupted-trip detection: the direct-boot receiver plus the heartbeat watchdog, both in `feature/trip/platform/boot` (R25, ADR-0005)
- The AlertPort contract and alert semantics (insistent audio, non-audio channel)
- The trip foreground service (type `location`)
- The demo sandbox mode (J12)
- **The on-device safety debug log** *(v1.1.0)*: heartbeat, watchdog and alert events; distances and timestamps only, **no coordinates**; kept for 7 days in CE storage (never DP; the boot path does not write it); cleared through `TripApi.clearSafetyLog(): ErasureConfirmation` (STD-OBSERVABILITY rule 5)

### Explicitly Does NOT Own

- Platform location APIs (DOM-LOCATION)
- ConsentRecord (DOM-LOCATION)
- Rendering the map. `app/` composition passes TRIP's public state to DOM-MAP as an overlay

## 3. Invariants

### Invariant 1

> An arrival alarm fires on straight-line distance to **its own stop** (the destination, read per stop) and never depends on the route; a route-aware refinement may only make it fire earlier.

**Source:** Law 2; R1; KC-080; ADR-0011 *(v1.2.0 wording)*

### Invariant 2

> One trip session holds every armed alarm **of every stop**. Dismissing one alarm disarms only that alarm. The session ends only when every alarm has fired and been dismissed, or the user ends the trip. Removing a stop or marking it done is a confirmed user edit of that stop's alarms *(v1.2.0)*.

**Source:** Law 2; R2

### Invariant 3

> Arrival distance **per stop** = min(the mode default: 500 m road/rail, 100 m walk/cycle; the smallest armed radius at that stop). Reaching it never ends a session with an armed alarm.

**Source:** R17, R22, R27 *(v1.2.0)*

### Invariant 4

> An alarm is never armed silently inside its radius. The R4 dialog is mandatory.

**Source:** R4

### Invariant 5

> Pre-flight (R26) runs on every trip start, and a trip never starts if fixes cannot be obtained (including missing Play services without the fallback).

**Source:** R26; ADR-0005

### Invariant 6

> Location loss raises the distinct 'location lost near destination' alert, never an arrival alarm. With several stops it is judged against every stop with an armed alarm, and names the nearest *(v1.2.0, R27)*.

**Source:** R3; Law 1

### Invariant 7

> Any detectable session death while an alarm is armed raises a loud 'Trip alarm interrupted' alert, including before unlock.

**Source:** R25; Law 1; ADR-0005

### Invariant 8

> Alerts raised by the running foreground service (arrival, R3) loop on USAGE_ALARM until dismissed. Alerts raised with no service running (R25) use a FLAG_INSISTENT notification. In both cases the Law 14 vibration repeats until dismissal, with a visual.

**Source:** ADR-0005; Law 14

### Invariant 9

> The boot path reads only TripBootRecord (DP) and touches no CE storage, bus or network.

**Source:** ARCH-SYSTEM §1 direct-boot constraint; Law 1

### Invariant 10

> Demo mode never starts the foreground service, persists nothing, and publishes **no BC1 lifecycle or alarm events on the bus** (TripStarted and the rest), so DOM-LOCATION never opens trip scope (Law 3).

**Source:** J12; DISC-DOMAIN-DISCOVERY demo rule

### Invariant 11

> Trip, Stop, ChecklistItem, Alarm (with its name, description and tone) and TripBootRecord never leave the device. Only bare coordinates may be sent, in a route query composed by `app/` (Law 5; ADR-0012) *(v1.2.0)*.

**Source:** Law 5; R8

### Invariant 12 *(v1.1.0)*

> Snooze never disarms. A snoozed alarm re-rings the same alert when the fixed **2-minute** snooze interval ends (not user-extendable in the MVP), regardless of distance. It counts as **armed** for R2, R24 and R25 and in TripBootRecord.alarmStates. A restart during snooze raises R25.

**Source:** Law 1; R2; R25 (owner-proxy ruling, adds safety)

### Invariant 13 *(v1.1.0)*

> The safety debug log holds no coordinates, keeps entries for at most 7 days, and is erased by `clearSafetyLog()`, which DOM-EXPLORATION's EraseLocalHistory calls over the declared BC4→BC1 edge.

**Source:** Law 5; Law 6; STD-OBSERVABILITY rule 5

### Invariant 14 *(v1.2.0)*

> The stop order never gates an alarm. Every armed alarm of every stop is evaluated on every fix, whatever the order.

**Source:** Law 2; ADR-0011

### Invariant 15 *(v1.2.0)*

> Alarms that ring at the same time are all presented and all keep ringing until each is dismissed or snoozed. No alarm suppresses, merges away or delays another.

**Source:** Law 2 ("never not at all"); Law 1; R2

### Invariant 16 *(v1.2.0)*

> An arrival alarm always has a playable tone. No silent option exists. An unplayable chosen tone falls back to the bundled tone within the decision→ring budget. Vibration cannot be turned off. R3 and R25 alerts keep fixed, distinct tones.

**Source:** Law 1; Law 14; R3; R28

### Invariant 18 *(v1.3.0)*

> A mid-trip mode change can only make safety behaviour earlier. Each armed stop's arrival default becomes the larger of its old and new values, and the R3 speed cap is the largest of all modes used in the trip. Radius alarms are unaffected.

**Source:** Law 2; Law 1; R29; ADR-0014

*Note (K1):* the mid-trip pre-flight rerun is advisory and never disarms, pauses or ends a running trip; a raised arrival distance can make an R4-armed alarm fire on the next fix, which is intended (FEAT-COMMUTE-MODE §3, §7).

### Invariant 17 *(v1.2.0)*

> Stop notes, checklist items and alarm names never enter DP storage. TripBootRecord holds at most the armed stops' labels.

**Source:** ARCH-SYSTEM §1 direct-boot constraint; Law 5; DISC-DATA-MODEL v1.4.0

## 4. API Surface

- `TripApi.arm(destination, mode, alarms)`, `end()`, `editAlarms()`, `state: StateFlow<TripState>`
- *(v1.3.0)* `TripApi.commuteMode`, `setCommuteMode`, `changeTripMode` (FEAT-COMMUTE-MODE)
- *(v1.2.0)* `TripApi.arm(plan)`, `addStop`, `editStop`, `removeStop`, `reorderStops`, `markStopDone`, `setItemChecked`, `setAlarmDefaults` (FEAT-ERRAND-TRIP, FEAT-ALARM-CUSTOMISATION)
- `AlertPort` (implemented by adapters: phone notification/FGS audio now, BC11 later)
- `DemoTripApi.play()`
- `TripApi.clearSafetyLog(): ErasureConfirmation` (v1.1.0)

## 5. Events

### Publishes

- TripStarted / TripEnded / TripResumed
- AlarmFired / AlarmDismissed / AlarmSnoozed (with `stopId`, v1.2.0)
- ArrivalReached (with `stopId`, v1.2.0)
- StopAdded / StopRemoved / StopDone *(v1.2.0)*
- LocationLostNearDestination
- StaleTripDetected
- TripInterrupted

### Consumes

- LocationFixAcquired, LocationAccessChanged, DisclosureRecorded (DOM-LOCATION)
- SkinChanged (DOM-MAP), consumed by `feature/trip/ui` only, for quest-marker styling

## 6. Data Ownership

- Room `trip.db` (CE): Trip, Stop, ChecklistItem (v1.2.0), Alarm, SafetyLogEntry (v1.1.0)
- Proto DataStore in DP storage: TripBootRecord {tripId, armed, destinationLabel, alarmStates, heartbeatAt, heartbeatElapsedMs, heartbeatBootCount, armedStopLabels, armedStopCount} (DISC-DATA-MODEL v1.4.0; the last two are new field numbers, v1.2.0)

## 7. Dependencies

### Allowed

- `DOM-KERNEL`
- `DOM-LOCATION`
- `DOM-MAP`

### Forbidden

- `DOM-EXPLORATION`
- `DOM-CODEX`
- `DOM-PLACES`
- `DOM-ROUTING`
- `DOM-OFFLINE`
- `DOM-ACCOUNT`
- `DOM-GATEWAY`
- DOM-MAP is allowed **only** from `feature/trip/ui` (SkinChanged). `feature/trip/domain` depends on DOM-KERNEL alone (ARCH-SYSTEM §4 rule 2).
- The boot path imports only its allowlist (ARCH-SYSTEM §4 rule 4).

### Machine-checkable boundary

```yaml oriveda-boundary
domain: DOM-TRIP
paths:
  - "android/feature/trip/**"
  - "android/demo/**"
allowed_dependencies:
  - "DOM-KERNEL"
  - "DOM-LOCATION"
  - "DOM-MAP"
forbidden_dependencies:
  - "DOM-EXPLORATION"
  - "DOM-CODEX"
  - "DOM-PLACES"
  - "DOM-ROUTING"
  - "DOM-OFFLINE"
  - "DOM-ACCOUNT"
  - "DOM-GATEWAY"
```

## 8. Edge Cases & Validations

- Set an alarm while already inside the radius (R4 dialog).
- Multiple alarms with nested radii, then dismissing the outer one (R2).
- GPS lost in a tunnel near the radius: network fallback, then dead reckoning capped by mode, then the R3 alert.
- A phone restart overnight with the phone locked: the R25 alert before unlock.
- An OEM kill: the watchdog's heartbeat goes stale and raises R25 within the S3 bound. Force-stop is a known limit (TD6), and the next launch tells the user.
- Precise location revoked mid-trip: LocationAccessChanged, then R25.
- Stale trip: 3 h without progress raises a prompt that never auto-ends a trip with an armed alarm (R24).
- Alarm volume 0 or DND: pre-flight warns; S3 verifies 'alarms allowed'.
- Starting the demo while a real trip runs is refused.
- *(v1.2.0)* Two stops' alarms ring together (Invariant 15); a stop is removed while ringing; stop C is reached before B (Invariant 14); a chosen tone is unplayable (Invariant 16).

## 9. Open Questions

- S3 thresholds (watchdog period, heartbeat staleness) are set by the spike (ADR-0005).

## Architecture Review (2026-11-02)

Checked against ARCH-SYSTEM v1.1.0, CONST-CORE and the DISC-DOMAIN-DISCOVERY
event catalogue: §5 and §7 match the declared api-level dependencies, and
the boundary block matches the prose. Divergences: none. Result: passes.

Spike clause: open questions are settled by S3. A failure revises this spec through a reviewed draft.

## Revision History

- **v1.1.0 (2026-11-02):** adds snooze semantics (Invariant 12), the
  safety debug log with its clear API (Invariant 13), and the demo
  bus-silence wording. Additive. Reviewed as a draft and approved by the owner proxy (KC-165).

## Architecture Review: revision re-review (2026-11-02)

The additions use only edges that are already declared (BC4→BC1, BC9→BC5, BC9→BC4).
No owner decision is narrowed. Consistent with CONST-CORE, ARCH-SYSTEM and DISC-DATA-MODEL v1.3.0.
Result: passes (KC-165).

## Revision History (continued)

- **v1.2.0 (2026-12-10):** one destination becomes 1–10 stops
  (ADR-0011): Stop and ChecklistItem; per-stop wording of Invariants 1,
  2, 3, 6 and 11; new Invariants 14–17; stop events; TripBootRecord stop
  labels; alarm content (FEAT-ALARM-CUSTOMISATION). §7 dependencies are
  unchanged: the order arrives through `app/`, never from DOM-ROUTING.
  Approved by the owner proxy with edits C1–C7 and Frozen (KC-200; EVD-058).

*Revision 1.3.0 (2026-12-10): adds the commute mode as a BC1-owned setting and Invariant 18 (mid-trip mode changes only make safety behaviour earlier) (EVD-062; ADR-0014; FEAT-COMMUTE-MODE). Approved by the owner proxy with edits K1–K6 and Frozen (KC-217).*
