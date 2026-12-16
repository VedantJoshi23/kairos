---
id: ADR-0015
title: "The Trip Service Runs in Its Own Process"
version: 0.1.0
status: Draft
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-16
updated: 2026-12-16
milestone: M8
category: Decision
priority: High
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - ADR-0005
  - ADR-0006
  - ADR-0013
required_by: []
related_documents:
  - DISC-DATA-MODEL
  - DISC-TECHNICAL-DEBT
related_domains:
  - DOM-TRIP
  - DOM-LOCATION
  - DOM-ROUTING
related_features:
  - FEAT-ARRIVAL-ALARM
  - FEAT-TURN-BY-TURN
related_decisions:
  - ADR-0001
tags:
  - technology
  - safety
  - process
risk: High
complexity: High
---

# ADR-0015: The Trip Service Runs in Its Own Process

Technology decision under Oriveda `OV-004`. Lifecycle: **Draft** v0.1.0
(2026-12-16). Drafting only: no code. It **amends** `ARCH-SYSTEM` §3 ("Safety
path: ... in a fresh process") without editing it, once approved. It
tracks option 1 of divergence DIV-050 (owner-proxy ruling 2026-12-16,
EVD-150, KC-341). The ruling requires this ADR as a Draft before the Play
release; the work is built as the first safety slice after the release,
unless a release gate below trips.

## Context

`TripService`, the map (MapLibre native render thread) and the UI share
one process. A native crash in the map, or any uncaught Kotlin exception
in Compose, kills the foreground service and its heartbeat with it.
The store-screenshot bug bash (versionCode 213) found a SIGSEGV in
`GL2Encoder::s_glDrawElements` on the Pixel_8 emulator when "Start
guidance" turned on follow mode. The interim (DIV-050; ADR-0005 v1.1.0)
makes R25 ring within a provisional 3 minutes awake, but the trip is
unarmed until then and the user must reopen the app. Law 1's letter holds
(the alert is raised); the structural fix is to keep the alarm armed
through a crash of the UI process.

## Options Considered

- **Keep one process, tighten the bound** (the interim). Done. Cheap,
  but the gap remains.
- **Automatic restart of the service after a crash.** Rejected (R5, and
  the foreground-service background-start rules).
- **Exact alarms to restart or alert.** Rejected: permission and Play
  declaration risk (ADR-0005 v1.1.0).
- **Trip service in its own process (`android:process=":trip"`)** (this
  ADR). The UI process can crash and the alarm path keeps running.
- **Catch crashes natively.** Not possible for a SIGSEGV in a native
  thread without the process dying.

## Decision (proposed)

The trip service declares `android:process=":trip"`. The map and UI stay
in the main process. Points the build must settle, each with the
direction proposed here:

1. **Hilt and Application run twice.** Each process creates its own
   `Application` and Hilt component. The `:trip` process must build only
   what the safety path needs (trip domain, location source, alert
   adapters, boot-record store); `KairosApplication.onCreate` must be
   process-aware (`Application.getProcessName`), so the main-process
   work (consent, erasure resume, crash guard, exit log) does not run
   twice, and nothing the map needs is created in `:trip`. Direct-boot
   rules (ADR-0002) apply to both.
2. **Room multi-instance invalidation with a single writer.** `trip.db`
   is opened in both processes. The `:trip` process is the only writer;
   the main process reads, through `enableMultiInstanceInvalidation()`,
   and sends changes (alarm edits, add stop, mode change) as commands
   to the service, which applies and persists them. WAL mode is kept.
3. **DataStore single ownership.** A DataStore file must not be opened by
   two processes. Each store used by the service is owned by `:trip`
   (the main process reads through the service or a read-only copy) or by
   the main process (the service gets values in the start intent or a
   command). The device-protected `TripBootRecord` store has one writer,
   the service; the receiver reads it. A list of every store with its
   owner is part of the build.
4. **Status over a binder or from the database.** `TripService.status`,
   `active`, `fixes` and `ringing` are in-memory flows today. They become
   either an AIDL/Messenger binder with a state snapshot plus updates, or
   rows the UI observes through multi-instance invalidation. Direction:
   the database for durable state (alarms, stops) and a small binder for
   transient state (ringing, last fix, card status). The UI shows
   "reconnecting" and never claims an alarm is armed it cannot confirm.
5. **The DIV-020 guidance relay.** Guidance (`GuidanceApi`) consumes the
   service's trip-scope fixes and takes GUIDANCE cadence hints and voice
   in the UI process. With the service in another process the relay (the
   `_fixes` copy that "never suspends or waits") crosses the process
   boundary: a bounded, lossy stream over the binder, dropped on a slow
   consumer, never blocking the alarm path. The GUIDANCE hint reaches the
   service as a command. Stopping guidance restores adaptive sampling
   (DIV-020's test) across the boundary.
6. **Two-process instrumented test harness.** Instrumentation runs in the
   app process, so it cannot kill or observe the other process today.
   The harness runs the test in the main process, and asserts the
   `:trip` process's behaviour through `dumpsys alarm`, `am`, `pidof`,
   notifications and the boot record. Cases: kill the main process with a
   trip armed (the trip and its alarm keep running, no R25); kill `:trip`
   (R25 within the bound); both processes' Hilt graphs build; Room
   invalidation reaches the UI; a command from the UI applies and
   persists once.
7. **Crash edge cases.** If `:trip` itself dies, the interim (heartbeat
   pushed watchdog, R25) stays as the backstop; the isolation does not
   replace it.

## Release gates (from the DIV-050 ruling)

Option 1 moves before the Play release if any of these holds:

- **(a)** the reporter's steps still crash on the Pixel_8 emulator with
  MapLibre 11.8.8 (host and software GPU, several minutes of follow
  mode);
- **(b)** any process crash during an armed trip reproduces on a real
  device of the STD-TESTING rule 8 matrix;
- **(c)** the interim bound is not met on the real-device run (R25 later
  than 3 minutes awake or 10 minutes in deep Doze);
- **(d)** closed testing shows a crash rate in Play vitals for a build
  with a trip running that the lead judges material.

QA-PLAN section 17 holds the steps for (a) to (c).

## Consequences

- The alarm survives UI and map crashes, and any Kotlin exception there.
- Costs: two Application starts, more memory, a binder surface and a
  stricter storage-ownership rule. It rewrites the safety path, which is
  why it follows the release.
- `ARCH-SYSTEM` §3 gains "the trip service is a separate process".
- DISC-DATA-MODEL, ADR-0005 and ADR-0006 need patches when this is
  approved.

## Revisit Criteria

- A release gate trips (above).
- The owner proxy approves or rejects this Draft.
- AndroidX or Room change their multi-process guidance.
