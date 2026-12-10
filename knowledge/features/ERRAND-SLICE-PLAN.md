# Errand, Alarm-Customisation and Turn-by-Turn Slice Plan

A planning note, not a specification. It carries no ID, binds nothing,
and is skipped by the validator. It orders the work for FEAT-ERRAND-TRIP,
FEAT-ALARM-CUSTOMISATION and FEAT-TURN-BY-TURN (approved 2026-12-10, EVD-058, EVD-060; FEAT-ALARM-CUSTOMISATION is
Approved and freezes once DIV-006 is code-fixed). **No step starts before two things happen:** the owner proxy
approves the Drafts, and the go-ahead given in EVD-058 (KC-190; M8 approval KC-168) covers
them, under the scope in EVD-060 (ADR-0001 rule 6).

## Depends on

| Prerequisite | State on `m8/slice-1` | Needed by |
| --- | --- | --- |
| Slice 1: FEAT-ARRIVAL-ALARM, FEAT-LOCATION-CONSENT, FEAT-SKINNED-MAP | Built and field-tested (KC-184, KC-185) | Everything |
| UX increment 1 (`docs/ux/UX-BRIEF.md`) | Built | E3, E4 (sheets, alarm screen) |
| DIV-002: safety-path instrumented tests and the trip-domain coverage gate | **Open, overdue** | Close **before E2**, because E2 rewrites the alarm engine |
| DIV-001: ktlint, detekt, module-boundary and denylist CI checks | **Open, overdue** | **Close before E5** (E5's done-when uses the module-boundary check) and before T0 |
| DIV-003 (bootstrap fetch, last-known-good) | Open, overdue | Close before R1 (the app must reach the gateway through `core/config`) |
| Slice 3: FEAT-PROVIDER-GATEWAY deployed | Not started | R1, S1, N1 |
| Slice 3: FEAT-PLACE-SEARCH, FEAT-ROUTE-PREVIEW v1.0.1 | Not started | S1, R1 |

## Ships without the gateway (fully offline, Law 9)

Multi-pin errand trips, per-stop alarms, names and notes, checklists on
the alarm and lock screen, custom tones and vibration, the order of
visit (set by the user or suggested by straight-line nearest neighbour),
and the straight-segment overview line. This is the owner's worked
example (KC-188), without road routing and search.

## Needs the gateway

- Search-sourced stops (S1).
- The road-optimised order and the road line with leg ETAs (R1).
- Turn-by-turn guidance and reroutes (N1, N2).

## Ordered steps

Each step is one PR, green in CI before the next starts. Each must pass:
- the JVM tests;
- the emulator launch smoke test;
- the spec validator;
- where it touches the alarm path, the instrumented safety-path tests
  (STD-TESTING rule 2).

Device checks go to the owner's phone over the ADB tunnel when a step
says so.

| # | Step | Specs | Size | Done when |
| --- | --- | --- | --- | --- |
| E0 | Close DIV-002 (instrumented safety tests a–i and the coverage gate) | STD-TESTING | M | The gate is in CI |
| E1 | **E1a first:** the bundled fallback tone in `AlarmSound` (DOM-TRIP Invariant 16). It code-fixes DIV-006, so FEAT-ALARM-CUSTOMISATION (Approved) can then freeze. **Then alarm customisation.** AlarmSpec name, description, tone and vibration fields; the bundled original tones; the fallback chain and its 2 s switch; the picker with no silent option; vibration patterns; pre-flight tone check. **Resolves DIV-006** | FEAT-ALARM-CUSTOMISATION; R28 | M | The bad-URI fallback test passes on emulator and device |
| E2 | **Multi-stop domain.** `TripSession` over stops; R27 (per-stop R17, R3 nearest stop, R24 any-stop progress); concurrent alerts (Invariant 15); stop states; Room migration v1→v2 (one destination → one Stop); TripBootRecord stop labels (new proto numbers). Pure JVM, with one-stop parity tests that re-run every slice-1 test unchanged | DOM-TRIP v1.2.0; ADR-0011 | L | ≥90% trip-domain branch coverage; the order-shuffle test passes |
| E3 | **Plan and trip UI.** Stop list sheet; add by long-press (planning and during a trip); stop editor (name, note, checklist, 1–3 alarms); reorder by drag and by Move up / Move down; numbered markers; trip card "next stop"; FGS notification text | FEAT-ERRAND-TRIP §3 | L | Compose semantics tests pass for TalkBack labels and 200% font |
| E4 | **Alarm screen for errands.** One card per ringing alarm; checklist ticking over the lock screen; the lock-screen details setting; the R25 text with stop labels; the end-of-trip summary card | FEAT-ERRAND-TRIP §3 (Law 14) | M | A device check of two close stops ringing together; the manual Law 14 pass is queued |
| E5 | **Offline order.** The `feature/routing` module with the straight-line nearest-neighbour `suggestOrder` (no network yet); "Suggest order" wired through `app/`; straight overview segments | DOM-ROUTING v1.1.0; ADR-0012 point 3 | S | A unit test of the ordering heuristic; the boundary check confirms that trip never imports routing |
| — | *Slice 3 (existing plan):* gateway, place search, single-leg route preview | FEAT-PROVIDER-GATEWAY, FEAT-PLACE-SEARCH, FEAT-ROUTE-PREVIEW | — | Deployed |
| R1 | **Road order and line.** `/v1/route/multi` (OSRM trip and route, caps, coarsened cache, Law 5 log tests); `suggestOrder` online with fallback; leg list with ETA; disclosure v1.1.0 shown before the first request | FEAT-PROVIDER-GATEWAY v1.1.0; FEAT-ROUTE-PREVIEW v1.1.0; FEAT-LOCATION-CONSENT v1.1.0 | M | Testcontainers route tests; a throttling test shows the client falls back |
| S1 | **Search stops.** "Add as stop" from the place card and the Codex through `app/` | FEAT-ERRAND-TRIP §2 | S | UI test |
| T0 | **Research and allowlist.** EVD entries for the FOSSGIS Valhalla terms (KC-198) and a re-check of the SDK version, licence and telemetry (KC-197). Add `navigation-core` to the STD-CODE v1.1.0 allowlist check in CI (no `navigation-location-gms-android`, no `navigation-ui-android`, denylist clean) | ADR-0013; STD-CODE v1.1.0 | S | The CI dependency check is green |
| N1 | **Guidance endpoint.** `/v1/route/guidance` with normalisation (Valhalla if KC-198 allows, otherwise OSRM `steps=true` plus generated English text); per-client caps of 4/min and 30/h | DOM-GATEWAY v1.1.0; ADR-0013 | M | Schema contract tests for both adapters; a server-side provider-swap test |
| N2 | **Guidance in the app.** navigation-core wrapper; LocationEngine adapter over `LocationApi.fixes(trip scope)`; maneuver banner (live region); TTS with mute and alarm-mutes-voice; DOM-MAP follow mode; reroute throttle; offline keep-last-route; the Law 2 equivalence test (guidance on or off gives identical AlarmFired) | FEAT-TURN-BY-TURN; DOM-MAP v1.1.0 | L | A real-road device run with a forced reroute and an offline segment |

## Owner-reserved (not decided here)

- The go-ahead to implement these slices (ADR-0001 rule 6).
- A paid or self-hosted routing provider, if fair use cannot carry
  reroute load (KC-199; Law 7; ADR-0001 rule 2).
- Any store-listing copy that advertises errands or navigation
  (ADR-0001 rule 4; STD-COMPLIANCE rule 8).
