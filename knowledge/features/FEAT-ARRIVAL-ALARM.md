---
id: FEAT-ARRIVAL-ALARM
title: "Kairos — Feature: Arrival Alarm"
version: 1.2.4
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-11-02
updated: 2026-12-17
milestone: M6
category: Features
priority: Critical
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-DATA-MODEL
  - ADR-0005
  - ADR-0006
  - DOM-TRIP
  - DOM-LOCATION
  - STD-TESTING
  - STD-ACCESSIBILITY
  - STD-COMPLIANCE
required_by: []
related_documents: []
related_domains:
  - DOM-TRIP
  - DOM-LOCATION
  - DOM-MAP
related_features:
  - FEAT-ERRAND-TRIP
  - FEAT-ALARM-CUSTOMISATION
related_decisions:
  - ADR-0011
tags:
  - feature
risk: High
complexity: High
---

## Feature: Arrival Alarm

> **v1.2.4 is Frozen** (2026-12-17, DIV-031, KC-315): a crash in the trip's process raises R25 at once, and every start of the app offers to resume an interrupted trip.
>
> **v1.2.2 is Frozen** (2026-12-16, DIV-028, KC-304): the first alarm's starting distance before a fix, and one R4 dialog for several stops.
>
> **v1.2.1 was Frozen** (2026-12-15, DIV-026, KC-282): a low alarm volume now warns. Pre-approved by the owner proxy in EVD-101.
>
> **v1.2.0 is Frozen** (2026-12-10, EVD-062, ADR-0014,
> FEAT-COMMUTE-MODE), after owner-proxy approval with edits K1–K6 (KC-217).

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE`.
Lifecycle: **Frozen** v1.0.0 (2026-11-02, KC-166), after owner-proxy
rounds 1–2 (ADR-0001). Freezing does not start implementation (KC-107).
**v1.1.0 is Frozen** (2026-12-10, EVD-058, ADR-0011), after owner-proxy approval with edits C1–C7 (KC-200).

**Context.** Binds: CONST-CORE v1.0.0, ARCH-SYSTEM v1.1.0, ADR-0002..0009
v1.0.0, DISC-HIDDEN-BUSINESS-RULES v1.1.0 and DISC-DATA-MODEL v1.2.0;
its owning `DOM-TRIP` v1.0.0 and `DOM-LOCATION` v1.0.0, `DOM-MAP` v1.0.0. STD-* v1.0.0 (all Frozen). The revisions it relied on (DOM-TRIP v1) are now applied and Frozen (KC-165).1.0 (snooze semantics, the safety debug log), which blocks this feature's freeze.

**Tier:** **High.** The headline utility (Laws 1, 2, 3, 14), and it relies on DOM-TRIP v1.1.0 additions. *Tier rule (proxy ruling):* a feature "touches" a
High-tier spec only when it adds to or changes that spec or its
enforcement path. Using frozen, already-declared APIs does not count.

**Slice:** **1** (walking skeleton). In slice 1 the destination comes **from a map long-press only**. The search and Codex sources arrive with their features (slices 2–3). **Slice 1 persists no LocationFix and no safety-debug-log entries**: those start in slice 2 together with FEAT-LOCAL-ERASURE (Law 6, R21).

### 1. Overview

Lets a traveller pick a destination and arm one or more distance-based alarms that wake them, loudly and reliably, as they approach. It does not depend on the route, works offline, and survives restarts and service death with a loud alert (KC-079).

### 2. Owning Domain

**Owning domain:** `DOM-TRIP`, exactly one.

**Cross-domain calls.** Each call matches the Allowed list of the domain
that initiates it. `app/` handoffs go through the composition root and
add no module dependency.

- DOM-TRIP → DOM-LOCATION (Allowed, `api/`): `LocationApi.fixes(trip scope)`, `access`; consumes LocationFixAcquired, LocationAccessChanged, DisclosureRecorded.
- `feature/trip/ui` → DOM-MAP (Allowed, ui only): consumes SkinChanged for quest-marker styling.
- **via app/** (composition root, no module dependency): the destination (kernel `LatLng` plus label) reaches `TripApi.arm` from a map long-press (slice 1), and later from a place card or Codex entry.
- **via app/**: the quest-marker overlay is passed into the DOM-MAP Composable.

### 3. Acceptance Criteria

- [ ] Setup requires a radius and a travel mode (R22). *(v1.2.0)* The mode is preselected from `commuteMode` (R22 as revised), and a mid-trip mode change follows DOM-TRIP Invariant 18. The suggestion, arrival distance and R3 speed are each shown with a one-line mode hint (FEAT-COMMUTE-MODE). The radius is user-set, with an allowed range of **0.2–50 km**, so the owner's 10 km example (KC-079) is included. An editable suggestion scales with trip length. *(v1.2.2)* Until the trip distance is known (no fix yet), the first alarm starts at the low end of the mode's suggestion band (FEAT-COMMUTE-MODE §3; 0.2 km with no mode), shown on the form, never a fixed 10 km. While the user has not touched it, it follows the suggestion once the distance is known or the mode changes; once typed, slid or removed, it never moves (KC-295).
- [ ] Several alarms per trip can be added, edited and removed before and during the trip. Pre-flight reruns on every edit.
- [ ] *(v1.1.0)* A trip may hold **1–10 stops**, each with 1–3 alarms. Every criterion in this section applies **per stop**: the radius is measured to the alarm's own stop, R4 runs per alarm, R17 is per stop, and R3 names the nearest armed stop (ADR-0011, R27). Stops, checklists, ordering and concurrent alarms are specified in FEAT-ERRAND-TRIP. A one-stop trip is exactly this spec.
- [ ] *(v1.1.0)* Each alarm carries a name, an optional description, a tone and a vibration pattern. The alarm screen shows them, and the stop's items when it has any. Tone fallback and the no-silent rule are in FEAT-ALARM-CUSTOMISATION (R28).
- [ ] **Pre-flight (R26)** on every Start trip, each item **blocking** or **degrading with a warning**:
- [ ]   - location permission missing, or the disclosure not recorded: **block**;
- [ ]   - system location off: **block**;
- [ ]   - Play services missing or outdated without the LocationManager fallback: **block** (a trip never starts without fixes);
- [ ]   - approximate-only accuracy: **block** any radius below the reported accuracy (R26);
- [ ]   - notifications denied: **block**, because there is no reliable alert channel;
- [ ]   - alarm volume 0, or below a quarter of the alarm stream's maximum *(v1.2.1)*: **degrade with a warning**, never a block, because vibration and visual still fire (Law 14). The warning names the level ("Alarm volume is low (1 of 16)") and its Fix opens sound settings;
- [ ]   - full-screen intent unavailable: **degrade with a warning** to a heads-up notification with looping audio and vibration.
- [ ] Starting inside a radius shows the R4 dialog. 'Arm anyway' fires at the arrival distance (R17), which is shown. *(v1.2.2)* The check runs per alarm, per stop. When one arming covers several stops (FEAT-ERRAND-TRIP), one dialog lists every stop already inside a radius, each with how far inside it is and its own arrival distance; one 'Arm anyway' applies to every listed stop, and 'Change distance' arms nothing.
- [ ] **Arrival:** the foreground service rings on USAGE_ALARM, **looping until dismissed**, with the Law 14 vibration **repeating until dismissal** and a full-screen or heads-up visual.
- [ ] **R3 (location lost near destination):** a distinct alert with the same looping audio, repeating vibration and visual. Never the arrival ring.
- [ ] **R25 (restart):** with a trip armed, a **FLAG_INSISTENT** 'Trip alarm interrupted' notification (naming up to 5 armed stops from TripBootRecord, v1.1.0) rings **before unlock**, looping, with repeating vibration and a visual, including under DND set to 'alarms allowed' and on the lock screen.
- [ ] **R25 (service death):** a stale heartbeat (DISC-DATA-MODEL v1.2.0 fail-safe reading; *(v1.2.3)* the two readings of v1.5.3) raises the same alert within the S3-measured bound. *(v1.2.2, DIV-030)* Until S3 reports, the bound is provisional: **within 3 minutes of the last heartbeat** with the device awake or in light Doze, and **within 10 minutes** in deep Doze or battery saver (S3's acceptance criterion). This covers a crash anywhere in the app's process (map, UI or service) while the service shares it. *(v1.2.4, DIV-031)* When that process ends on an uncaught JVM exception while it runs the trip service, the crash handler raises the same alert at once, before the process ends, and re-sets the watchdog to the repeat period, so the alert keeps repeating until the trip is resumed or ended. The step reads only the device-protected TripBootRecord, runs at most once per process, never throws, and is bounded (at most 1 s to read the record, plus the existing wait for the app's other notifications to clear; about 3 s in all). It comes before the crash report is written. The stale-heartbeat watchdog stays the backstop for every crash it cannot cover (a native crash, a kill, a hang).
- [ ] **Resume:** resuming after R25 always takes a user action in the foreground. There is no automatic restart (R5). TripResumed is published then. *(v1.2.4, DIV-031)* Besides 'Open Kairos to resume' on the R25 alert, every start of the app while the TripBootRecord is armed, no trip service runs and the stored trip still has a stop with an active alarm (what a resume would restore) shows a **'Resume your trip?'** dialog, ahead of the crash-report sheet. It names the destination or the armed stops and says the alarms are off until the trip resumes. 'Resume trip' resumes it; 'Not now' leaves it interrupted (R25 keeps repeating) and the offer returns at the next start. A relaunch from Recents or an activity recreation never resumes by itself; only a fresh launch from the R25 alert's own button, or a tap on the offer, does.
- [ ] **Snooze** (DOM-TRIP Invariant 12): a fixed **2 minutes**, not user-extendable in the MVP. The same alert re-rings when it ends, regardless of distance. A snoozed alarm stays armed for R2, R24 and R25. A restart during snooze raises R25.
- [ ] Dismissing one alarm leaves the others armed. The session ends only after the last one is dismissed or the user ends the trip (R2).
- [ ] 3 hours without progress raises a notification prompt. It never auto-ends a trip with an armed alarm (R24).
- [ ] Arm, dismiss and snooze, **including from the lock screen**, work with TalkBack and 200% font (Law 14).
- [ ] The merged manifest contains no ACCESS_BACKGROUND_LOCATION (Law 3; CI check).

### 4. API Surface

- `TripApi.arm/end/editAlarms`, `state` (DOM-TRIP §4)
- `AlertPort` phone adapter: FGS audio loop, the FLAG_INSISTENT notification, repeating vibration

### 5. Events

#### Publishes

- TripStarted, TripEnded, TripResumed
- AlarmFired, AlarmDismissed, AlarmSnoozed, ArrivalReached
- LocationLostNearDestination, StaleTripDetected, TripInterrupted

#### Consumes

- LocationFixAcquired, LocationAccessChanged, DisclosureRecorded
- SkinChanged (ui only)

*(a subset of `DOM-TRIP`'s declared events)*

### 6. Data Changes

- `trip.db`: Trip, Alarm (`snoozeUntil`); *(v1.1.0)* Stop, ChecklistItem, and the Alarm content fields (DISC-DATA-MODEL v1.4.0)
- DP Proto DataStore: TripBootRecord with heartbeat fields (DISC-DATA-MODEL v1.2.0)
- SafetyLogEntry (DOM-TRIP v1.1.0). It is **not persisted in slice 1**.

### 7. Edge Cases & Validations

- Nested radii: dismissing the outer alarm keeps the inner one armed.
- *(v1.1.0)* Two stops ringing together: one screen, each alarm dismissed separately (DOM-TRIP Invariant 15).
- A tunnel near the radius: R3 path.
- Overnight OS update: R25 before unlock.
- Precise permission revoked mid-trip: R25.
- *(v1.2.3)* The map or UI crashes during a trip (DIV-030): the process and the trip service stop with it; R25 rings within the R25 (service death) bound, and resuming takes a user action (R5). On API 30+ the next start records the exit reason in the safety log (STD-OBSERVABILITY rule 5).
- *(v1.2.4)* A JVM exception during a trip (DIV-031, bug 14: a map style used after a newer one began loading): R25 is raised from the crash handler at once; reopening the app by its icon offers 'Resume your trip?' before the crash report.
- A restart during snooze: R25.
- Force-stop: a known limit (TD6). The next launch reports the interrupted trip.
- Starting a real trip during a demo ends the demo first (FEAT-DEMO-TRIP).

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-TESTING | Yes | Rules 1, 2(a)–(i), 3 and 8. |
| STD-PERFORMANCE | Yes | Fix→decision ≤1 s; decision→ring ≤2 s; battery ≤3% per hour; R25 is a measured bound *(v1.2.3: provisional 3 min awake, 10 min deep Doze, STD-PERFORMANCE v1.1.1)*. |
| STD-ACCESSIBILITY | Yes | Rules 1, 2, 3 (the quest marker is distinguished by shape and label) and 5. |
| STD-COMPLIANCE | Yes | Rule 1: FGS type location, a real-trip declaration video, full-screen intent, POST_NOTIFICATIONS. |
| STD-CODE | Yes | Rules 3 and 5. |
| STD-DATABASE | Yes | Rule 2 (DP); rule 1. |
| STD-OBSERVABILITY | Yes | Rule 5 (from slice 2). |
| STD-SKINS | No | The quest marker uses design-system colours, not skin colours. |
| STD-SECURITY | No | No network or auth on this path. |
| STD-API | No | No backend calls. |
| STD-CICD | Yes | Rule 1 gates, including the manifest permission check. |

### 9. Definition of Done

- [ ] All criteria pass, including the STD-TESTING rule 2 instrumented tests on the device matrix (rule 8).
- [ ] S3 is done and its thresholds recorded. **S3 and all code wait for the owner's M8 approval (ADR-0001 rule 6).**
- [ ] DOM-TRIP v1.1.0 is Frozen.
- [ ] The FGS declaration is ready, with a real-trip video.
- [ ] No open DIV- entries.

### Architecture Review (2026-11-02)

Checked against the owning domain's Frozen spec: one owner; every cross-domain
call matches the initiator's Allowed list or goes through an `app/` handoff;
events and data stay within the domain; §8 cites the relevant Standards.
Result: passes (KC-166).

*Revision 1.0.1 (2026-11-02): app renamed from Etak to Kairos per ADR-0010 (identity text only, non-semantic).*

*Revision 1.1.0 (2026-12-10): multiple stops per trip and alarm content (EVD-058; ADR-0011; FEAT-ERRAND-TRIP; FEAT-ALARM-CUSTOMISATION). Additive: a one-stop trip behaves exactly as v1.0.1. Approved by the owner proxy with edits C1–C7 and Frozen (KC-200).*

*Revision 1.2.0 (2026-12-10): the mode is preselected from the commute mode, the hints are visible, and mid-trip mode changes follow DOM-TRIP Invariant 18 (EVD-062; ADR-0014; FEAT-COMMUTE-MODE). Approved by the owner proxy with edits K1–K6 and Frozen (KC-217).*

*Revision 1.2.1 (2026-12-15): the pre-flight volume warning covers a low alarm volume, below a quarter of the maximum, and not only 0 (DIV-026; KC-282). Wording and threshold only; nothing blocks. Pre-approved by the owner proxy (EVD-101).*

*Revision 1.2.2 (2026-12-16, patch): from the release 1.0.0 bug bash (DIV-028, KC-295). The first alarm starts at the low end of the mode's band before a fix and follows the suggestion until touched (R22: no hidden default); a multi-stop arming asks R4 once, listing each stop with its own arrival distance. The per-alarm check, R17 and the 0.2–50 km range are unchanged. Approved by the owner proxy and Frozen (KC-304, EVD-106).*
*Revision 1.2.3 (2026-12-16): R25 (service death) gains a provisional bound and an edge case for a map or UI crash taking the trip service down (DIV-030; ADR-0005 v1.1.0; DISC-DATA-MODEL v1.5.3). No automatic restart; R5 unchanged. Approved by the owner proxy (ADR-0001) and Frozen (KC-309).*

*Revision 1.2.4 (2026-12-17, patch): from the foldable QA (bug 14, DIV-031). R25 (service death) is also raised at once from the crash handler when the trip's process dies on a JVM exception, and every start of the app offers to resume an interrupted trip ahead of the crash report. Both only make the alert earlier and the resume easier to reach; resuming is still the user's tap (R5) and the watchdog stays the backstop. Approved by the owner proxy (ADR-0001) and Frozen (KC-315, EVD-111).*
