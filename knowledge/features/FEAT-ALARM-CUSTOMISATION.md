---
id: FEAT-ALARM-CUSTOMISATION
title: "Kairos — Feature: Alarm Customisation (Name, Description, Sound, Vibration)"
version: 0.1.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-10
updated: 2026-12-10
milestone: M6
category: Features
priority: High
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - DISC-DATA-MODEL
  - ADR-0005
  - DOM-TRIP
  - FEAT-ARRIVAL-ALARM
  - STD-ACCESSIBILITY
  - STD-TESTING
  - STD-SKINS
required_by: []
related_documents:
  - DISC-FEATURE-INVENTORY
related_domains:
  - DOM-TRIP
related_features:
  - FEAT-ERRAND-TRIP
related_decisions:
  - ADR-0011
tags:
  - feature
risk: High
complexity: Medium
---

## Feature: Alarm Customisation (Name, Description, Sound, Vibration)

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE` (Draft).
Lifecycle: **Frozen** v0.1.0 (2026-12-10). Approved by the owner proxy
(ADR-0001; KC-200), then Frozen once DIV-006 was code-fixed in slice E1a
(KC-218; Oriveda ADR-0005 rule 4). Approval does not start implementation (ADR-0001 rule 6).
Source: KC-187, read as KC-194. It fills in DISC-FEATURE-INVENTORY C14's
"alarm defaults (sound, vibration)".

**Context.**
- **Binds (Frozen):** CONST-CORE v1.0.1, ADR-0005, STD-* v1.0.0.
- **Binds (Frozen 2026-12-10, KC-200):** DOM-TRIP v1.2.0, FEAT-ARRIVAL-ALARM v1.1.0,
  DISC-DATA-MODEL v1.4.0 and DISC-HIDDEN-BUSINESS-RULES v1.2.0 (R28).

**Tier:** **High.** It changes what the AlertPort plays, which is on the
Law 1 enforcement path.

**Slice:** **E1**, fully offline. It ships with or before
FEAT-ERRAND-TRIP and works for one-stop trips too.

### 1. Overview

Each alarm can have a name, a short description, a tone and a vibration
pattern. There are defaults per stop and per app. Customisation can
never make an alarm silent, unperceivable without sound, or fail to
ring.

### 2. Owning Domain

**Owning domain:** `DOM-TRIP`, exactly one. The tone picker and playback
live in `feature/trip/ui` and `feature/trip/platform`. The domain holds
only an opaque `ToneRef` and a `VibrationPatternId`.

**Cross-domain calls.** None new. The Settings screen in `app/` edits
the app defaults through `TripApi`.

### 3. Acceptance Criteria

**Name and description**
- [ ] Each alarm has an optional **name** (≤40 characters; the default is
  "<radius> alarm", for example "2 km alarm") and an optional
  **description** (≤140 characters).
- [ ] The alarm screen title reads "<alarm name> · <stop name>". The
  description shows under it. The FGS notification and TalkBack use the
  same text.
- [ ] Names and descriptions are device-only (Law 5), are never logged
  (STD-CODE rule 5), and never enter TripBootRecord. The R25 alert shows
  only the stop labels.

**Sound (Law 1 guards; R28)**
- [ ] Tone sources:
  - (a) the system alarm tones, through `RingtoneManager`'s picker with
    `TYPE_ALARM` and **`EXTRA_RINGTONE_SHOW_SILENT=false`**;
  - (b) **bundled original tones** (≥3, original or CC0/CC-BY with
    credit, Law 11; held to the same licence bar as STD-SKINS rule 1).
  There is no "None" or "Silent" option anywhere.
- [ ] The tone is resolved in this order: the alarm's tone, then the
  stop's default, then the app default, then the bundled
  **fallback tone**. The bundled fallback is always present and is
  covered by a test.
- [ ] **Validation on arm and edit:** pre-flight (R26) tries to open each
  chosen tone. A missing, revoked or unreadable URI is a
  **degrade-with-warning**: "Grocer A's tone can't be played. The
  Kairos tone will ring instead." It never blocks.
- [ ] **At fire time:** if the player fails to prepare or start, or
  reports an error within 2 s, the adapter switches to the bundled
  fallback tone **within 2 s of the fire decision**
  (FEAT-ARRIVAL-ALARM's decision→ring budget). It records a safety-log
  entry (no coordinates). If that also fails, the repeating vibration and
  the visual continue, and the alarm screen shows "Sound failed: alarm
  still active". It is never silent and dismissed.
- [ ] Every tone plays on `USAGE_ALARM` and **loops until dismissed**
  (DOM-TRIP Invariant 8). A tone file is looped even if it is short.
- [ ] **Volume 0** keeps the existing pre-flight warning, unchanged
  (FEAT-ARRIVAL-ALARM §3). Choosing a tone changes nothing about it.
- [ ] "Preview" in the picker plays at alarm volume for at most 5 s, and
  stops when the picker closes.
- [ ] **R25 and R3:** the interrupted alert (FLAG_INSISTENT, often before
  unlock) and the location-lost alert keep their **fixed, distinct**
  tones. They are not customisable, so they stay distinguishable (R3) and
  never depend on CE-stored content URIs before unlock (Law 1).

**Vibration (Law 14)**
- [ ] Patterns: "Strong pulse" (the current pattern, and the default),
  "Long buzz" and "Heartbeat". All of them repeat until dismissal. **There
  is no "off" option** (Law 14; STD-ACCESSIBILITY rule 1).
- [ ] Patterns can be previewed, with a content description of each.

**Defaults**
- [ ] Settings › Alarms: the default tone and vibration for new alarms,
  and the lock-screen details toggle (FEAT-ERRAND-TRIP).
- [ ] The stop editor has "Use for all alarms at this stop".

**Accessibility**
- [ ] The picker, the name and description fields and the vibration
  choice work with TalkBack and at 200% font. Every option has a label
  and a ≥48 dp target (STD-ACCESSIBILITY rules 1–2).

### 4. API Surface

- `AlarmSpec` gains `name`, `description`, `tone: ToneRef?` and
  `vibration: VibrationPatternId`.
- `TripApi.setAlarmDefaults(tone, vibration)`.
- The `AlertPort` arrival alert carries the resolved alarm content. The
  platform adapter owns playback and the fallback.

### 5. Events

#### Publishes

- None new. AlarmFired is unchanged.

#### Consumes

- None.

*(a subset of `DOM-TRIP`'s declared events)*

### 6. Data Changes

- `trip.db`: Alarm gains `name`, `description`, `toneRef`
  (`system:<uri>` | `bundled:<id>` | null) and `vibrationPattern`. Stop
  gains `defaultToneRef` and `defaultVibrationPattern`. There is a tested
  migration.
- Settings: `alarmDefaultTone` and `alarmDefaultVibration`
  (DISC-DATA-MODEL "alarm defaults").
- `app/` raw resources: the bundled tones, with their licence entries in
  About.

### 7. Edge Cases & Validations

- The chosen system tone is deleted, or the OEM ringtone provider
  changes, mid-trip: the bundled fallback within 2 s, plus a safety-log
  entry.
- A tone stored on removable storage that is ejected: same as above.
- The user picks a tone that is very short: it loops.
- Two stops with different tones ring at once: the newest alarm's tone
  plays. The loop continues until all are dismissed (FEAT-ERRAND-TRIP).
- Restore after R25: tones re-resolve at resume, after unlock.

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-TESTING | Yes | Rules 1, 2 and 6: an unplayable-URI fallback test, a no-silent-option test, and a vibration-never-off test. |
| STD-ACCESSIBILITY | Yes | Rules 1–2. |
| STD-PERFORMANCE | Yes | Decision→ring ≤2 s, including the fallback. |
| STD-SKINS | Yes | Rule 1's licence bar, applied by analogy to the bundled audio. |
| STD-CODE | Yes | Rule 5. |
| STD-DATABASE | Yes | Rules 1 and 3. |
| STD-COMPLIANCE | No | No new permission: the picker needs no storage permission. |
| STD-API | No |  |
| STD-SECURITY | No |  |
| STD-OBSERVABILITY | Yes | Rule 5 (fallback events). |
| STD-CICD | Yes |  |

### 9. Definition of Done

- [ ] Criteria pass on the device matrix, including a forced bad URI.
- [ ] The bundled tones' licences are recorded (NOTICE, About).
- [ ] DOM-TRIP v1.2.0 and FEAT-ARRIVAL-ALARM v1.1.0 are Frozen.
- [ ] DIV-006 is resolved (the bundled fallback replaces today's
  ringtone fallback).
- [ ] The owner's go-ahead for the slice (ADR-0001 rule 6).

*Revision 0.1.0 (2026-12-10): Frozen, with no content change. DIV-006 was code-fixed in slice E1a: the bundled original fallback tone and the R28 chain, with the fallback tests (EVD-064, KC-218).*
