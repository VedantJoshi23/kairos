# Errand, Alarm-Customisation, Turn-by-Turn and Commute-Mode Slice Plan

A planning note, not a specification. It carries no ID, binds nothing,
and is skipped by the validator. It orders the work for FEAT-ERRAND-TRIP,
FEAT-ALARM-CUSTOMISATION and FEAT-TURN-BY-TURN (approved 2026-12-10, EVD-058, EVD-060; FEAT-ALARM-CUSTOMISATION
was Frozen on 2026-12-10 when E1a code-fixed DIV-006, KC-218). **No step starts before two things happen:** the owner proxy
approves the Drafts, and the go-ahead given in EVD-058 (KC-190; M8 approval KC-168) covers
them, under the scope in EVD-060 (ADR-0001 rule 6).

## Depends on

| Prerequisite | State on `m8/slice-1` | Needed by |
| --- | --- | --- |
| Slice 1: FEAT-ARRIVAL-ALARM, FEAT-LOCATION-CONSENT, FEAT-SKINNED-MAP | Built and field-tested (KC-184, KC-185) | Everything |
| UX increment 1 (`docs/ux/UX-BRIEF.md`) | Built | E3, E4 (sheets, alarm screen) |
| DIV-002: safety-path instrumented tests and the trip-domain coverage gate | **Closed** (code-fixed 2026-12-10, KC-220) | Close **before E2**, because E2 rewrites the alarm engine |
| DIV-001: ktlint, detekt, module-boundary and denylist CI checks | **Closed** (code-fixed 2026-12-11, KC-225) | **Close before E5** (E5's done-when uses the module-boundary check) and before T0 |
| DIV-003 (bootstrap fetch, last-known-good) | **Closed** (code-fixed 2026-12-11, KC-226) | Close before R1 (the app must reach the gateway through `core/config`) |
| Slice 3: FEAT-PROVIDER-GATEWAY deployed | Built and green in CI (EVD-079, KC-236); deployed on the VM, with R1's /v1/route/multi (gateway 0.2.0, EVD-082) | R1, S1, N1 |
| Slice 3: FEAT-PLACE-SEARCH, FEAT-ROUTE-PREVIEW v1.0.1 | Built and green in CI (EVD-079, KC-236); offline search source open as DIV-011 | S1, R1 |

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
| E2 | **Multi-stop domain.** `TripSession` over stops; R27 (per-stop R17, R3 nearest stop, R24 any-stop progress); concurrent alerts (Invariant 15); stop states; Room migration v2→v3 (one destination → one Stop; E1 took trip.db v1→v2 for the alarm content columns); TripBootRecord stop labels (new proto numbers). Pure JVM, with one-stop parity tests that re-run every slice-1 test unchanged | DOM-TRIP v1.2.0; ADR-0011 | L | ≥90% trip-domain branch coverage; the order-shuffle test passes |
| E3 | **Plan and trip UI.** Stop list sheet; add by long-press (planning and during a trip); stop editor (name, note, checklist, 1–3 alarms); reorder by drag and by Move up / Move down; numbered markers; trip card "next stop"; FGS notification text | FEAT-ERRAND-TRIP §3 | L | Compose semantics tests pass for TalkBack labels and 200% font |
| E4 | **Alarm screen for errands.** One card per ringing alarm; checklist ticking over the lock screen; the lock-screen details setting; the R25 text with stop labels; the end-of-trip summary card | FEAT-ERRAND-TRIP §3 (Law 14) | M | A device check of two close stops ringing together; the manual Law 14 pass is queued |
| E5 | **Offline order.** The `feature/routing` module with the straight-line nearest-neighbour `suggestOrder` (no network yet); "Suggest order" wired through `app/`; straight overview segments | DOM-ROUTING v1.1.0; ADR-0012 point 3 | S | A unit test of the ordering heuristic; the boundary check confirms that trip never imports routing |
| — | *Slice 3 (existing plan):* gateway, place search, single-leg route preview. **Built 2026-12-14 (EVD-079)**; deployment pending | FEAT-PROVIDER-GATEWAY, FEAT-PLACE-SEARCH, FEAT-ROUTE-PREVIEW | — | Deployed |
| R1 | **Road order and line.** `/v1/route/multi` (OSRM trip and route, caps, coarsened cache, Law 5 log tests); `suggestOrder` online with fallback; leg list with ETA; disclosure v1.1.0 shown before the first request | FEAT-PROVIDER-GATEWAY v1.1.0; FEAT-ROUTE-PREVIEW v1.1.0; FEAT-LOCATION-CONSENT v1.1.0 | M | Testcontainers route tests; a throttling test shows the client falls back. **Built 2026-12-14 (EVD-082, KC-240)**, gateway 0.2.0 deployed and checked live; the active-trip line (single destination too) follows the roads. Route tests use mocked providers (DIV-013); no per-leg "No road route" (DIV-014) |
| S1 | **Search stops.** "Add as stop" from the place card and the Codex through `app/` | FEAT-ERRAND-TRIP §2 | S | UI test. **Built 2026-12-14 (EVD-088, KC-248)**: search works during a trip; a picked result's place card adds it as a stop of the running trip (or of the plan) through the new-stop editor, with a Law 1 check that the stop and its alarms reached the trip. The Codex half and 'Route' on the mid-trip card are open as DIV-018 |
| T0 | **Research and allowlist.** EVD entries for the FOSSGIS Valhalla terms (KC-198; settled by EVD-089, KC-249) and a re-check of the SDK version, licence and telemetry (KC-197). Add `navigation-core` to the STD-CODE v1.1.0 allowlist check in CI (no `navigation-location-gms-android`, no `navigation-ui-android`, denylist clean) | ADR-0013; STD-CODE v1.1.0 | S | The CI dependency check is green **Built 2026-12-15 (EVD-090, KC-251)**: navigation-core allowed, gms and ui forbidden, self-test in CI |
| N1 | **Guidance endpoint.** `/v1/route/guidance` with normalisation (Valhalla if KC-198 allows, otherwise OSRM `steps=true` plus generated English text); per-client caps of 4/min and 30/h | DOM-GATEWAY v1.1.0; ADR-0013 | M | Schema contract tests for both adapters; a server-side provider-swap test. **Built 2026-12-14 (EVD-089, KC-249, KC-250)**: KC-198 settled for Valhalla (the FOSSGIS terms cover it like the OSRM demo); Valhalla first, OSRM `steps=true` with gateway English as the server-side fallback, both normalised into navigation-core 5.0.1's DirectionsRoute; gateway 0.4.0 deployed and checked live. Tests use mocked providers (DIV-013) |
| N2 | **Guidance in the app.** navigation-core wrapper; LocationEngine adapter over `LocationApi.fixes(trip scope)`; maneuver banner (live region); TTS with mute and alarm-mutes-voice; DOM-MAP follow mode; reroute throttle; offline keep-last-route; the Law 2 equivalence test (guidance on or off gives identical AlarmFired) | FEAT-TURN-BY-TURN; DOM-MAP v1.1.0 | L | A real-road device run with a forced reroute and an offline segment **Built 2026-12-15 (EVD-090, KC-252), DIV-019**: in-house engine behind GuidanceApi; the real-road device run is pending the owner (QA-PLAN section 14). **Ruled 2026-12-15 (KC-253)**: engine ratified (ADR-0013 v0.2.0); open code work in DIV-020 (trip-scope fixes with the GUIDANCE hint, audio focus, banner semantics test) |

## Owner-reserved (not decided here)

- The go-ahead to implement these slices (ADR-0001 rule 6).
- A paid or self-hosted routing provider, if fair use cannot carry
  reroute load (KC-199; Law 7; ADR-0001 rule 2).
- Any store-listing copy that advertises errands or navigation
  (ADR-0001 rule 4; STD-COMPLIANCE rule 8).

## Commute mode (FEAT-COMMUTE-MODE, Draft, EVD-062)

Approved by the owner proxy with edits K1–K6 (KC-217). M0, M1a and M1b
may start; M2–M4 follow their gates. FEAT-COMMUTE-MODE was Frozen on
2026-12-10 when M1a code-fixed DIV-007 (KC-219).

E2 was built on 2026-12-10 (KC-221): the multi-stop domain and trip.db
v3. Stop.arrivalDefaultM and Trip.r3SpeedCapMps are not in v3; M1b adds
them in the next migration (v3→v4). E3 code-fixes DIV-008 (the arm form
allows more than 3 alarms).

M1b was built on 2026-12-10 (EVD-068, KC-222): `changeTripMode` with
Invariant 18 and the K1 behaviours, trip.db v4 (Trip.r3SpeedCapMps,
Stop.arrivalDefaultM), the trip card's mode change and "Switch to walking".
DIV-009 (an 'Arm anyway' alarm rings at once, not at the arrival distance)
was found there and is open for the owner proxy.

E3 was built on 2026-12-11 (EVD-073, KC-228): the plan sheet, the stop and
checklist editors, the errand trip card and stop list, the service's plan start
and stop edits, and the errand notification text. DIV-008 is code-fixed. Left
for E4: the errand alarm screen with checklist cards, ticking over the lock
screen, the lock-screen details setting and the end-of-trip summary. Not in E3:
changing a stop's alarms during a trip (the editor shows them read-only).

E4 was built on 2026-12-11 (EVD-074, KC-229): the errand alarm screen with
one card per ringing alarm, newest first, and pinned Dismiss and Snooze; the
checklist ticked over the lock screen; "Show stop details on the lock screen"
in Settings › Alarms; the R25 text with stop labels; the end-of-trip summary
card. The device check of two close stops ringing together is pending, and
the manual Law 14 pass is queued. Not in E4: "Done here" on the alarm screen.

E5 was built on 2026-12-11 (EVD-078, KC-234): the `feature/routing` api and
domain modules (BC7) with `RoutingApi.suggestOrder` and `multiRoute`, offline on
every mode (straight-line nearest neighbour from the held fix, or from the first
stop with none; ties go to the stop listed first; no improvement pass); "Suggest
order" in the plan sheet and in the trip's stop list, wired through `app/` and
applied by the existing reorder path, labelled "Straight-line order (offline)"
with no ETA; and the straight-line path on the map (dashed amber with an Ink
casing, under the markers, from "You" through the stops still to visit), with each
leg's distance and the total in the sheets. Done-when: the ordering unit tests
pass, and the module-boundary check now also checks imports (rule R1i), so trip
never imports routing. DIV-010 records two readings of the Frozen text (the Rail
label for the order, and where done stops go mid-trip) for the owner proxy.

Slice 3 was built on 2026-12-14 (EVD-079, KC-236): `backend/gateway` (Ktor, JVM 21)
with /health, /metrics, /v1/search, /v1/reverse and /v1/route, its CI job and the
`kairos-gateway` artifact (fat jar plus Dockerfile); `core/config`'s HTTPS gateway
transport; `feature/places` (api, domain, platform) and `feature/routing/platform`;
the search sheet and "Preview route" on the pin card; and the Pages workflow for
`bootstrap.json`. Open: DIV-011 (offline search has no pack index or Codex yet) and
DIV-012 (/v1/crash, Play Integrity, the generated OpenAPI). Pending: the lead's
deployment on 127.0.0.1:8787 and the Pages deploy from main. M2 and M3 may start
after deployment; R1 adds /v1/route/multi to the same gateway.

M0 was done on 2026-12-14 (EVD-080, KC-238). Photon returns one OSM key and value per
result, and repeated `osm_tag` includes are OR'ed, so one boost query per mode works.
Tier A is confirmed for every mode. Tier B is partly dead: `public_transport=*` never
comes back, and railway=platform, railway=stop and railway=train_station_entrance come
back in no tier. The owner proxy approved the corrected table as FEAT-PLACE-SEARCH v1.2.0
(Frozen 2026-12-14, KC-241, EVD-083), with building=train_station added to Rail tier B, an
offline mapping note and an edge case for unboosted stations such as Ahmedabad BRTS;
FEAT-PROVIDER-GATEWAY v1.2.1 cites it. Follow-up: `ModeRanker`'s tables and
`ModeRankerTest` move to v1.2.0, and M3's boost query uses the v1.2.0 filters.

M2 was built on 2026-12-14 (EVD-081, KC-239; CI run 49245708816 green on c52a2ef): `ModeRanker` in `feature/places/domain` applies
the v1.1.0 tier tables to every search answer, online and offline. Tiers are A, then B,
then the rest, stable within a tier, at most 10 rows, never a filter, and at least
min(3, n) non-boosted rows survive the cap. Walk boosts places within 2 km of the held
fix, else of the viewport centre. `app/` maps the commute mode to `SearchBoost` (none
before the first choice), and a boosted row shows the mode's icon labelled for TalkBack.
The offline half (`places.db` osmKey and osmValue at index time) waits for the pack
index, which is recorded under DIV-011. M3 can start: it adds the boost query's extras
through `ModeRanker.rank(extras = …)`.

M3 was built on 2026-12-14 (EVD-086, KC-245; CI runs 49279094948 and 49280111467 green,
on eb5d032 and f1521c0). `ModeRanker` and its tests follow FEAT-PLACE-SEARCH v1.2.0, and
boost-query extras that repeat a station (its stop rows) are dropped. Gateway 0.3.0 adds
`boost` to `/v1/search`: one `osm_tag` Photon query (tier A and B, limit 5) for Rail, Road
and Cycle, paced and cached with the primary query, skipped after a Photon 429 or 5xx or
with a queue, and falling back to the primary results on any failure; it is deployed on
the VM and checked live. The app sends the boost, ranks the extras, shows the mode as an
icon button inside the search field (DIV-017) with the mode's placeholder, and re-ranks
in place on a mode change. Tests use mocked providers (DIV-013). Next: S1, N1, N2.

**Build order:** E1 → M1a → E2 → M1b → E3 → E4 → E5 (DIV-001 closed
before E5) → slice 3 (DIV-003 closed first) → M2 → M3 → R1 with M4 →
S1 → N1 → N2 with M4. M0 runs in parallel and must finish before M2.

| # | Step | Specs | Size | After | Done when |
| --- | --- | --- | --- | --- | --- |
| M0 | **Research.** Verify KC-216: Photon `osm_tag` include semantics and the returned key and value; pack POI class and subclass values for stations, stops and bike places. Record as EVD | ADR-0014 | S | any time (parallel, like T0) | EVD entry recorded; tier tables confirmed or corrected through a Draft revision |
| M1a | **Mode first, offline (no stops needed).** The `commuteMode` setting; the first-planning inline chooser; the top-row mode button; the arm-form preselect (remove the hard-coded Rail); the three hint lines. **Resolves DIV-007** | FEAT-COMMUTE-MODE; R22 | M | E1 | Compose semantics tests pass; a device screenshot shows the mode button and the preselected arm form; DIV-007 is code-fixed |
| M1b | **Mid-trip mode change.** `changeTripMode` with Invariant 18; `Stop.arrivalDefaultM` and `Trip.r3SpeedCapMps` with the migration; "Switch to walking"; the K1 behaviours | FEAT-COMMUTE-MODE; DOM-TRIP v1.3.0; R29 | M | E2 (in the same Room migration step or the next) | The Rail→Walk and Walk→Rail tests and the K1 tests pass; the shuffle and equivalence tests are still green |
| M2 | **Ranker and offline boost.** The pure DOM-PLACES ranker with tier tables; `places.db` osmKey and osmValue at index time; offline search ranks by mode | FEAT-PLACE-SEARCH v1.2.0; DOM-PLACES v1.1.0 | M | slice 3 place search, M0 | Table-driven ranker tests, including never-a-filter and the minimum-3 rule |
| M3 | **Online boost.** Gateway `boost` parameter, the osm_tag boost query, key and value in responses; the search-field mode icon and placeholder | FEAT-PROVIDER-GATEWAY v1.2.1; DOM-GATEWAY v1.2.0 | S | M2, gateway deployed | Testcontainers test; a boost-query failure falls back to primary results |
| M4 | **Profiles per mode.** RouteMode mapping in `app/`; Rail makes no request (a straight line, straight-line order); the car label on Road. Folded into R1 (preview and order) and N2 (guidance: none on Rail) | FEAT-ROUTE-PREVIEW v1.2.0; DOM-ROUTING v1.2.0; FEAT-TURN-BY-TURN v0.2.0 | S | with R1 and N2 | A test asserts zero network calls on Rail **Built 2026-12-15 with N2**: GuidanceRailTest asserts zero transport calls on Rail |

**Owner-reserved:** a transit or rail router (OpenTripPlanner or GTFS
hosting) would be spend or VM capacity (Law 7; ADR-0001 rule 2).
