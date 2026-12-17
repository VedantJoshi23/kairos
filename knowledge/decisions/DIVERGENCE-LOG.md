---
id: DIVERGENCE-LOG
title: "Kairos — Divergence Log"
version: 0.1.0
status: Draft
owner: Vedant Joshi
reviewers: []
created: 2026-11-02
updated: 2026-12-17
milestone: M8
category: Decision
priority: High
depends_on: []
required_by: []
related_documents: []
related_domains: []
related_features: []
related_decisions:
  - ADR-0005
  - ADR-0007
tags:
  - divergence
risk: Medium
complexity: Low
---

# Divergence Log

Save this file as `knowledge/decisions/DIVERGENCE-LOG.md`. A project
has exactly one log, and `DIV-NNN` numbers are per project
(`ADR-0007` rule 5).

A divergence is a recorded disagreement between code and a
specification that is **not yet Frozen** (`ADR-0005` rule 1). A
disagreement with a Frozen specification is not a divergence: the code
is wrong, and it is fixed or the spec is formally revised.

**Adoption entries** are the one exception (`ADR-0007` rule 2). When an
Oriveda upgrade brings a rule that existing work already breaks, the
upgrade change logs each case here as an `open` row with a **Due** date.
Such a row may name a Frozen spec. It records a known gap; it does not
make the code right. Leave Due empty for ordinary divergences.

Rules (`ADR-0005` rule 4):

- A change that introduces a divergence logs it **in the same change**.
  An unlogged divergence counts as a defect.
- A specification cannot be Frozen while it has `open` entries here.
- An `open` row against a Frozen spec needs a Due date, and no `open`
  row may pass its Due date. `scripts/validate.py --root` checks both.
- Entries are never deleted. A resolved entry keeps its history.

This is a living log, never Frozen. Its own `status` stays `Draft`.

## Entries

Slice 1 code (branch `m8/slice-1`) against Frozen specs. Each row is a
known gap with a Due date. The code is wrong until it is fixed (ADR-0005
rule 1).

| ID | Spec § | Spec says | Code does | Found in | Status | Due | Resolved |
| --- | --- | --- | --- | --- | --- | --- | --- |
| DIV-001 | `STD-CICD` rule 1; `STD-CODE` rules 1, 6 | CI runs ktlint, detekt (with the location-interpolation rule), module-boundary checks, the dependency denylist and Android Lint accessibility checks | Was: CI ran the build, unit tests, the spec validator, the skin lint, the manifest Law 3 check and gitleaks only. Now: the "Lint and boundaries" job runs the module-boundary checks (`tools/check_module_boundaries.py`), ktlint and detekt with the custom LocationInterpolation rule; the Android build job runs the dependency denylist over the resolved graph and Android Lint with the accessibility checks as errors, without a lint baseline. See Notes | `m8/slice-1` | code-fixed | 2026-11-30 | 2026-12-11 |
| DIV-002 | `STD-TESTING` rules 2, 7 | Instrumented safety-path tests (a)–(i) and coverage gates (≥90% trip domain) | Was: JVM unit tests (58) plus one emulator launch smoke test, with no safety-path instrumented tests and no coverage gate. Now: (a)–(i) run as instrumented tests on the CI API 34 emulator in every push, and Kover `koverVerify` gates branch coverage at ≥90% for `feature/trip/domain` and ≥70% for the other domain modules. See Notes | `m8/slice-1` | code-fixed | 2026-11-30 | 2026-12-10 |
| DIV-003 | `FEAT-SKINNED-MAP` §3 (bootstrap) | Fetch the bootstrap file, enforce the allowlist, keep last-known-good | Was: `ConfigResolver` implemented and tested, but the app used only the built-in config. Now: `BootstrapClient` (`core/config`) fetches the bootstrap file over HTTPS in the background with a bounded timeout, applies the exact-host allowlist, keeps last-known-good in a CE DataStore and falls back fetched, then last-known-good, then built-in. See Notes | `m8/slice-1` | code-fixed | 2026-11-30 | 2026-12-11 |
| DIV-004 | `STD-ACCESSIBILITY` rule 3; `FEAT-ARRIVAL-ALARM` §3 | The quest marker is distinguished by shape and label, not colour alone | Was: circles differing only by colour. Now: a filled dot labelled "You" and a hollow ring labelled "Destination" | `m8/slice-1` | code-fixed |  | 2026-11-02 |
| DIV-005 | `FEAT-LOCATION-CONSENT` §3 (withdrawal) | Consent can be withdrawn in Settings, with defined effects per kind | Was: withdrawal supported by `ConsentApi` but no Settings screen. Now: Settings › Privacy › Location consent has "Withdraw" (confirm dialog), calling `ConsentApi.withdraw(LOCATION_DISCLOSURE)`; effects unchanged (UX-11). See Notes | `m8/slice-1` | code-fixed | 2026-11-30 | 2026-12-09 |
| DIV-006 | `FEAT-ALARM-CUSTOMISATION` §3 (Approved, not Frozen; R28) | An unplayable or missing tone falls back to a bundled tone within 2 s; there is never a silent path | Was: `AlarmSound` played the system default alarm URI, or else the default ringtone URI, with no bundled fallback and no handling if the player failed to prepare or start. Now: every ring is a tone chain ending with the bundled original Kairos tone (APK resource, no provider); a silent, missing, unreadable, slow (1.2 s) or erroring tone switches to it within 2 s; if even that fails, vibration and the visual continue with "Sound failed: alarm still active" (slice E1a). See Notes | `m8/slice-1` | code-fixed |  | 2026-12-10 |
| DIV-007 | `FEAT-COMMUTE-MODE` §3 (Approved, not Frozen; R22 v1.3.0) | The arm form preselects the remembered commute mode; there is no hidden default before the first choice | Was: `ArmTripSheet` started every arm form with `TravelMode.RAIL` and remembered nothing. Now: it preselects the remembered `commuteMode`, stays editable (a change is remembered), and with no mode ever chosen selects nothing and requires one before Start (slice M1a). See Notes | `m8/slice-1` | code-fixed |  | 2026-12-10 |
| DIV-008 | `FEAT-ARRIVAL-ALARM` §3 (v1.2.0); `FEAT-ERRAND-TRIP` §3 (Stop fields) | A stop has 1–3 alarms | Was: `ArmTripSheet` ("Add another alarm") had no upper limit, so a single-destination trip could be armed with more than three alarms. Now: the arm form and the E3 stop editor disable "Add another alarm" at three, with "Up to 3 alarms per stop" (`PlanRules.canAddAlarm`), so neither path can exceed the cap the engine enforces on `arm(plan)` and `addAlarm` (slice E3). See Notes | `m8/slice-1` | code-fixed | 2026-12-17 | 2026-12-11 |
| DIV-009 | `FEAT-ARRIVAL-ALARM` §3 (R4); `FEAT-COMMUTE-MODE` §7 (K1) | 'Arm anyway' (R4) fires at the arrival distance (R17), which the dialog shows; a mid-trip mode change that raises that distance makes it fire on the next fix | Was: the engine had no R4-armed state, so an alarm armed inside its radius fired on the first fix, which the arm form's dialog does not say ("It will then ring when you're about X away"). Now: "Arm anyway" arms the alarms already inside as `triggerMode = ARRIVAL`, which fire at the stop's current R17 arrival distance (recomputed per fix, so K1 holds), revert to RADIUS for good past max(10% of the radius, 200 m) outside it, and use the arrival distance for R3; trip.db v5 and TripBootRecord field 11 keep the mode (EVD-069). See Notes | `m8/slice-1` | code-fixed | 2026-12-24 | 2026-12-10 |

| ID | Spec § | Spec says | Code does | Found in | Status | Due | Resolved |
| --- | --- | --- | --- | --- | --- | --- | --- |
| DIV-010 | `FEAT-ERRAND-TRIP` §3 "Order and line", §7; `FEAT-ROUTE-PREVIEW` v1.2.0 §3; `ADR-0012` point 3 | The order on Rail is always the straight-line nearest neighbour (v0.2.0), and the only order label given is "Straight-line order (offline)". A mid-trip "Suggest order" is offered again (§7), with no rule for stops already done | Was: every mode labelled the order "Straight-line order (offline)", and the mid-trip handling of done stops was unstated. Now, per the owner-proxy ruling 2026-12-11: three order labels by cause (`StraightLineCause`: Rail "Straight-line order"; no network "(offline)"; gateway 429, 5xx, NoTrips or timeout "(road route unavailable)", wired for R1); done stops stay first, in place, dimmed with a check mark and read "Stop N, name, done"; only pending and arrived stops are ordered, from the fix, else the most recently done stop, else the first stop left. FEAT-ERRAND-TRIP v0.2.1 records it. See Notes | `m8/slice-1` (E5) | code-fixed | 2027-01-15 | 2026-12-11 |
| DIV-011 | `FEAT-PLACE-SEARCH` §3 (offline results; place card; v1.1.0 offline boost), §6; `FEAT-ERRAND-TRIP` §3 "Adding stops" (Codex entry; from DIV-018) | Offline or throttled, results come from the pack index and the Codex; the place card offers 'Wake me', 'Mark as…' and 'Route'; `places.db` stores osmKey and osmValue so offline search ranks by mode | Slice 3: online search through the gateway with the coarsened viewport bias; offline or throttled it falls back through `OfflinePlaces`, which finds nothing yet because the pack index (FEAT-OFFLINE-PACKS) and the Codex (FEAT-CODEX-PARKING) are not built, and shows a notice pointing to the long-press pin. The picked place opens the pin card with 'Wake me' and 'Preview route'; 'Mark as…' waits for the Codex. M2: the mode ranker runs on offline results too, but `places.db` and its osmKey and osmValue columns wait for the pack index. 'Add as stop' from a Codex entry also waits for the Codex (moved here from DIV-018, 2026-12-15). See Notes | `m8/slice-1` | open | 2027-03-31 |  |
| DIV-012 | `FEAT-PROVIDER-GATEWAY` §3, §4; `STD-API` rules 5, 6 | `/v1/crash` (ACRA ingest), Play Integrity on gateway sessions (flagged), an OpenAPI spec generated from code with a CI diff | Slice 3 ships `/health`, `/metrics`, `/v1/search`, `/v1/reverse` and `/v1/route` with caps, coarsened caches, pacing and log tests. Not yet: `/v1/crash`, Play Integrity sessions (rate-limit-only, which the spec allows on quota exhaustion), and the generated OpenAPI with its CI diff; each endpoint's limit is documented in `backend/gateway` `ClientLimits` and the Notes. See Notes | `m8/slice-1` | open | 2027-03-31 |  |
| DIV-013 | `STD-TESTING` rule 5; `ERRAND-SLICE-PLAN` R1 done-when | Backend route tests for BC10 run against Testcontainers | Slices 3 and R1 test every gateway route end to end through the Ktor module (`testApplication`) with the providers mocked by Ktor's `MockEngine`, not in containers: no OSRM, Photon or Nominatim container with map data exists for CI, and the public providers must not be hit from tests (R10). CI then builds the Docker image and checks `/health` and the query-string refusal on it. See Notes | `m8/slice-1` (R1) | open | 2027-03-31 |  |
| DIV-014 | `FEAT-ROUTE-PREVIEW` v1.1.0 §7 | OSRM `NoTrips`: the straight-line order, and the affected leg says 'No road route' | `/v1/route/multi` answers `NoTrips` or `NoRoute` with 503 (`ADR-0012` point 1) and does not say which leg failed, so the app shows the straight-line order and line labelled "(road route unavailable)" (DIV-010 ruling) with no per-leg 'No road route'. See Notes | `m8/slice-1` (R1) | open | 2027-03-31 |  |
| DIV-015 | `FEAT-COMMUTE-MODE` §3 "Home map placement" (Frozen v0.1.0); UX-BRIEF §3.2 | Before search ships the mode button sits in the top row after the skin pill; once search ships it is the leading icon button inside the search field | Owner request 2026-12-14 (layout rework): the top bar is a persistent search bar (its placeholder still follows the mode), a 48 dp map style button (swipe and TalkBack actions kept) and Settings; the mode button itself (48 dp, anchored menu, "Travel mode: <mode>. Double-tap to change.") moves to the right rail above 2D/3D and locate-me, out of the top row. Single source of truth unchanged (`commuteMode`); first-planning chooser, arm-form preselect and hints unchanged. Resolved by owner-proxy ruling 2026-12-14: FEAT-COMMUTE-MODE v0.1.1 §3 places the mode button at the top of the right rail (KC-246). See Notes | `m8/slice-1` (layout rework) | spec-updated | 2027-01-15 | 2026-12-14 |
| DIV-016 | `FEAT-PLACE-SEARCH` §3 (Frozen v1.2.0): never a filter; each boosted row carries a small mode icon | Every unboosted result stays in the list (DOM-PLACES Invariant 4); boosted rows carry the mode icon | B3 (lead's walkthrough 2026-12-14): every row now has a category icon on the left (train, tram, subway, bus, parking, fuel, taxi, bike, shop; a plain pin otherwise); boosted rows tint it and keep the TalkBack label ("Railway station"). Rows with the same name and detail (case and outer spaces ignored) show once, in their best-ranked position; the ranker itself is unchanged. Resolved by owner-proxy ruling 2026-12-14: FEAT-PLACE-SEARCH v1.2.1 §3 adds the category icons, the display-only collapse and the M3 extras rule (KC-247). See Notes | `m8/slice-1` (layout rework) | spec-updated | 2027-01-15 | 2026-12-14 |
| DIV-017 | `FEAT-COMMUTE-MODE` §3 "Home map placement" (Frozen v0.1.0): once search ships, the mode is the leading icon button inside the search field | The mode is the leading icon button inside the search field | M3: the full-screen search panel (owner request, second round; DIV-015) keeps its back arrow "Close search" as the leading icon, so the mode is a 48 dp icon button at the trailing end of the field, before ✕ "Clear search", with the same TalkBack words and menu as the rail button; the rail button stays (DIV-015). A change there re-ranks in place (§7). Resolved by owner-proxy ruling 2026-12-14: FEAT-COMMUTE-MODE v0.1.1 §3 puts the mode inside the field at the trailing end (KC-246). See Notes | `m8/slice-1` (M3) | spec-updated | 2027-01-15 | 2026-12-14 |
| DIV-018 | `FEAT-ERRAND-TRIP` §3 "Adding stops" (a place card or Codex entry offers 'Add as stop'), §2 "via app/"; `FEAT-PLACE-SEARCH` §3 (the place card offers 'Wake me', 'Mark as…' and 'Route') | A Codex entry offers 'Add as stop'; the place card offers 'Route' | S1: the place card offers 'Add as stop' while planning and during a trip (the 'Wake me' handoff adds a stop when a trip exists, §2). Not built: 'Add as stop' from a Codex entry, because the Codex (FEAT-CODEX-PARKING) does not exist (DIV-011). During a trip the place card offers 'Add as stop N' and Close, with no 'Route': the single-leg preview is drawn only with no trip running, and once added the stop joins the trip's own line. Resolved by owner-proxy ruling 2026-12-15: FEAT-PLACE-SEARCH v1.2.2 §3 drops 'Route' from the mid-trip card; the Codex half moved to DIV-011 (KC-254). See Notes | `m8/slice-1` (S1) | spec-updated | 2027-03-31 | 2026-12-15 |
| DIV-019 | `ADR-0013` point 4 and Options; `FEAT-TURN-BY-TURN` §2, §3, §4, §7 (v0.2.0); `DOM-ROUTING` §2, §4 (v1.2.0) | Guidance wraps MapLibre `navigation-core` 5.x (its route progress, off-route, leg arrival, dead reckoning) behind `RoutingApi.startGuidance` and friends | N2: an in-house engine in `feature/routing/domain` behind a sibling `GuidanceApi` (navigation-core 5.0.1 needs Kotlin 2.4, KC-252); the banner sits in the map's top column with "Next stop"; banner, follow and TTS wiring in `app/`. Resolved by owner-proxy ruling 2026-12-15: ADR-0013 v0.2.0, FEAT-TURN-BY-TURN v0.3.0 and DOM-ROUTING v1.3.0 ratify the engine; the fix-source part (item 3) is not ratified and moves to DIV-020 (KC-253). See Notes | `m8/slice-1` (N2) | spec-updated | 2027-01-31 | 2026-12-15 |
| DIV-020 | `FEAT-TURN-BY-TURN` v0.3.0 §2, §3 (Starting and stopping; Map), §9; `DOM-LOCATION` v1.1.0 §4 (GUIDANCE hint); `ADR-0013` point 8 | Guidance consumes trip-scope fixes with the GUIDANCE cadence hint for the trip's lifetime; stopping it restores adaptive sampling (test); BC1 gets a superset of NORMAL fixes (test); voice takes transient ducking audio focus | Was: N2 handed guidance only the in-use fixes collected in `MainActivity`'s composition (5 s), so with the screen off or the app in the background guidance got no fixes and went silent; the GUIDANCE hint was not built; the voice set navigation-guidance audio attributes but requested no audio focus; the banner had no Compose semantics test. Now (run 49482379577, EVD-092): items 1 to 4 are built and green in CI; the device check is pending, so the row stays open. See Notes | `m8/slice-1` (N2) | open | 2027-01-31 |  |
| DIV-021 | `FEAT-LOCATION-CONSENT` v1.1.0 §3 (acceptance criterion: the disclosure "names alarms, locate-me, parking and the exploration map") | The prominent disclosure names parking and the exploration map | The disclosure names alarms, locate-me and road routes and guidance only. Parking (FEAT-CODEX-PARKING) and the exploration map (FEAT-EXPLORE-REVEAL) are not built, and a disclosure that names a collection the app does not make is inaccurate (EVD-093, KC-259 item 3). `DisclosureVersion.CURRENT` stays 2: the change narrows the wording and adds no purpose, so no one is re-asked. Proposed patch (owner proxy to ratify): FEAT-LOCATION-CONSENT v1.1.1 says the disclosure names the features that are built, and a feature that collects location for a new purpose adds its line with a new `DisclosureVersion` before its first use. Resolved by owner-proxy ruling 2026-12-15: FEAT-LOCATION-CONSENT v1.2.0 (a normal revision, not a patch: it changes an acceptance criterion and adds the new-purpose rule) names only built features; `CURRENT` stays 2 (KC-268). The DisclosureVersion KDoc follow-up is DIV-024 item 6. See Notes | `m8/slice-1` (release prep part C) | spec-updated | 2027-01-31 | 2026-12-15 |
| DIV-022 | `FEAT-LOCAL-ERASURE` v1.0.1 §2, §3, §6, §7 (command persisted in `exploration.db`; owned by DOM-EXPLORATION; calls `LocationApi.eraseFixes()` and `TripApi.clearSafetyLog()`; publishes ExplorationCleared; silent on a running trip); `STD-DATABASE` rule 7 | EraseLocalHistory is a persisted, idempotent command in `exploration.db`, retried on start; "complete" only after every part confirms | Exploration, the LocationFix log and the safety debug log are not built, so there is no `exploration.db`. Built for what exists (Law 6, before the first release): the request is a small file in no-backup storage (the scope name only), the orchestrator `LocalErasure` lives in `app/` and reaches BC1, BC2 and BC3 through their platform APIs (no new module edge), and the parts are trip history (trip.db), the trip summary, the device-protected TripBootRecord, DataStores, ConsentRecord, the crash report and caches. Two actions in Settings › Privacy (Delete trip history, Erase all data); both are refused while a trip is running or armed (spec silent; Law 1). Persist-first, per-part confirmation, resume on start, no-op re-run and "complete only when confirmed" are as specified. Resolved by owner-proxy ruling 2026-12-15: FEAT-LOCAL-ERASURE v1.1.0 ratifies the build (§10) and the running-trip rule (§7) and adds no-residue, backup and device-transfer rules; the code they need is DIV-024 (KC-269). See Notes | `m8/slice-1` (release prep part C) | spec-updated | 2027-01-31 | 2026-12-15 |
| DIV-023 | `STD-TESTING` rule 2 (the safety-path instrumented tests run on every supported API); `STD-CICD` rule 2 (merge only when green) | The CI emulator legs for API 35 and API 36 are informational (`continue-on-error`), not gating; API 34 gates | Run 49494829507 and 49493154387 (EVD-095, KC-267): on the API 36 emulator image six `feature/trip/platform` tests failed, on API 35 one; after the scroll fix (run 49497100434) five fail on API 36 only (no-service alert sound and vibration, lock-screen alarm screen). The cause is not yet known to be the image rather than Android 16 behaviour, so the legs report but do not block until it is. Owner-proxy ruling 2026-12-15 (KC-270): the interim is accepted only with investigation slice D1 as the next code slice, before any new feature slice; QA-PLAN 15.2 corrected (it used Force stop); exit rule tightened. Slice D1 (EVD-099, KC-275 to KC-278): the cause is Android 16's forced notification grouping, which silences the second posted notification of an app (leaked stale prompt in the suite; a real hazard), fixed in code (R25 alert and arrival alarm clear the other Kairos notifications first), five tests green on API 36, 35 and 34; the legs gate again. See Notes | `m8/slice-1` | code-fixed | 2027-01-15 | KC-275 |
| DIV-024 | `FEAT-LOCAL-ERASURE` v1.1.0 §3, §7, §9; `FEAT-LOCATION-CONSENT` v1.2.0 §3; CONST-CORE Laws 5, 6 | Erasable databases delete securely and checkpoint; app data is excluded from cloud backup and device-to-device transfer; an instrumented test covers the device wiring; earlier consents never cover a new purpose | From the DIV-021 and DIV-022 ruling (KC-269): `trip.db` and `location.db` delete without `secure_delete` and compact best effort only; the manifest sets `allowBackup="false"` but no `dataExtractionRules`, so Android 12+ still copies the app's data in a device-to-device transfer; `AppErasure`, `AndroidErasureTargets` and the after-unlock resume have no automated test; a request blocked at start waits for the next cold start; the `DisclosureVersion` KDoc says earlier consents cover parking and reveal. Items 1 to 3 block release. See Notes | owner-proxy review of DIV-021, DIV-022 | code-fixed | 2027-01-15 | 2026-12-15 |
| DIV-025 | `FEAT-ARRIVAL-ALARM` v1.2.0 §3 (alarms "added, edited and removed ... during the trip"; R4 per alarm); `FEAT-ALARM-CUSTOMISATION` §3 (each alarm's name, description, tone, vibration; validation on arm and edit); UX-BRIEF UX-15 (the §3.5 form in edit mode) | Mid-trip editing covers every alarm field, and a save's outcome reaches the user | UX-15 edits distances only; an added alarm takes the default content; the "Alarms not changed" check lives in the composition (lost on activity recreation or process death), can report a false failure when an alarm rings within 5 s, and judges a multi-stop save that the service applies stop by stop. No path leaves a stop unarmed (KC-281). Items 2 to 6 fixed 2026-12-15 (EVD-102); item 1 stays open. See Notes | owner-proxy review of UI increment 2 (EVD-101) | open | 2027-03-31 |  |
| DIV-026 | `FEAT-ARRIVAL-ALARM` v1.2.0 §3 pre-flight ("alarm volume 0: degrade with a warning"); CONST-CORE Law 1 | An alarm the user relies on can be heard | Pre-flight and Settings › Alarm readiness warn only at volume 0, and the ring path never raises the alarm stream: on the owner's phone 1/16 read "Alarm volume: On" (KC-282). The spec's letter is met; Law 1's intent is not. Release-blocking. See Notes | owner-proxy review of UI increment 2 (EVD-101) | both | 2027-01-15 | 2026-12-15 |
| DIV-027 | `DISC-USER-JOURNEYS` J1 step 3; `FEAT-LOCATION-CONSENT` §3, §7; UX-BRIEF §3.10 and UX-17 | After a decline the map shows "Location off · Enable" and the FAB shows location_disabled; readiness reflects what a trip needs | LocationStates and the FAB's DENIED state read only the Android permission, so a declined or missing consent with the permission still granted shows no chip and a normal FAB (s10); readiness passes `disclosed = true` and shows "Precise location: On" while consent is "Not agreed" (KC-283, KC-284). Release-blocking. See Notes | owner-proxy review of UI increment 2 (EVD-101) | code-fixed | 2027-01-15 | 2026-12-15 |
| DIV-028 | `FEAT-ARRIVAL-ALARM` v1.2.1 §3 (R4 "per alarm", R22 no hidden default); `FEAT-ERRAND-TRIP` §3 (R4 for each stop); `FEAT-ROUTE-PREVIEW` v1.1.0 §3 (Suggest order, route origin); `ADR-0012` point 1 and `KC-196` (open-ended trip needs `roundtrip=true`); `FEAT-PLACE-SEARCH` v1.2.1 §2, §3 (bias is the viewport centre; identical rows collapse); `DOM-ROUTING` Invariant 2 | The arm form starts at a trip-scaled suggestion; R4 asks once per stop; a suggested order is a better order; the line starts at "You"; search is biased to where the user is | Bugs from release 1.0.0 QA (EVD-104, KC-295 to KC-297): (1) the form started at 10 km with no fix and never adopted the suggestion; (2) the errand R4 dialog came once per stop; (3) "Suggest order" could lengthen the path (gateway round trip); (4) the drawn line and pin-card distance kept the first fix; (5) search was unbiased at start and Photon's bias is weak; same-named station rows were not merged; (6) guidance "Then Turn left." and "this phone" copy. Proposed spec patches (owner proxy to ratify): ADR-0012 point 1 and KC-196 revised to the open path (`roundtrip=false&destination=any`), plus a "never longer than the user's order" rule with the label "Your order is already the shortest by road"; FEAT-ERRAND-TRIP states that R4 is checked per alarm and asked once for all affected stops; FEAT-PLACE-SEARCH adds a local-first gateway order and the merge of same-named, same-kind rows within 500 m. The gateway change needs a redeploy. **Owner-proxy ruling 2026-12-16 (KC-304):** ratified with Frozen patches ADR-0012 v0.2.0, ADR-0011 v0.1.1, FEAT-ARRIVAL-ALARM v1.2.2, FEAT-ERRAND-TRIP v0.3.0, FEAT-ROUTE-PREVIEW v1.3.0, FEAT-PLACE-SEARCH v1.3.0 and FEAT-PROVIDER-GATEWAY v1.3.0; four code changes ordered (R1 to R4 in Notes), R1 to R4 are in CI (EVD-107, run 49824530087); the row stays open until the gateway is redeployed with R4 and the open-path trip change. **Closed 2026-12-17 (KC-319, EVD-112):** gateway image `kairos-gateway:6a99f68` (CI run 49820149256) verified over HTTPS; the device checks remain in QA-PLAN. See Notes | `m8/bugbash-logic` | both | 2027-01-31 |  |
| DIV-029 | As filed: `FEAT-ERRAND-TRIP` §3 ("Each is a full-height modal sheet like the arm form"); `UX-BRIEF` §3.2 (landscape sheets 480 dp, portrait unstated), §3.5. Corrected by the proxy: the quoted sentence is a KDoc in `ErrandFlow.kt`, not FEAT-ERRAND-TRIP; the credit rule is R11 (`DISC-HIDDEN-BUSINESS-RULES`, Law 10) and `STD-SKINS` rule 4 | The errand plan is a full-height modal sheet; portrait sheet width is the Material default (640 dp) | The plan opens half-height (partially expanded) so the map and its credit stay in view (bug-bash item 12); portrait sheets and the home bottom slot share a 560 dp cap so a tablet shows one width (item 11). Numbered from 040 to avoid collisions with a parallel agent. **Owner-proxy ruling 2026-12-16 (KC-305):** both ratified (UX-BRIEF §3.5 amendment, FEAT-ERRAND-TRIP v0.3.0); the credit must stay reachable at full height, so one code change is ordered (L1 in Notes) and the row stays open until it is in CI. See Notes | `m8/bugbash-layout` | code-fixed | 2027-01-15 | 2026-12-16 |
| DIV-030 | `CONST-CORE` Law 1 (service death raises a loud, distinct alert); `FEAT-ARRIVAL-ALARM` v1.2.1 §3 (R25 service death: stale heartbeat raises the alert within the S3-measured bound; no automatic restart, R5); `ARCH-SYSTEM` §3 (safety path in a fresh process); `ADR-0005` | The trip service survives a crash of the map or UI, or a crash is caught and re-armed within a stated bound | `TripService`, the map and the UI share one process, so a native crash in MapLibre's render thread (SIGSEGV in `GL2Encoder::s_glDrawElements`, found in the store-screenshot bug bash, Pixel_8 emulator, versionCode 213) kills the foreground service and its heartbeat with it. The armed trip is unprotected until the 5-minute stale threshold and the next 9-minute inexact watchdog fire, then R25 rings; the user must open the app to resume (`START_NOT_STICKY`, no auto-restart). The alert is raised, so the Law's letter holds; the gap is up to about 14 minutes with no alarm armed. Part (a), the MapLibre trigger, is mitigated by a bump to 11.8.8 (KC-308); part (b), process isolation or a faster restart, is proposed and needs the owner proxy's ruling. Ruled 2026-12-16 (EVD-108, KC-309): interim approved (heartbeat-pushed watchdog, 30 s / 90 s / 5 min) with exit-reason logging; FEAT-ARRIVAL-ALARM v1.2.3, ADR-0005 v1.1.0, DISC-DATA-MODEL v1.5.3, STD-PERFORMANCE v1.1.1, STD-OBSERVABILITY v1.0.1; process isolation required, in its own ADR, after release unless a release gate trips. Code and tests landed (EVD-109, KC-310); isolation ADR-0015 is a Draft. See Notes | bug bash `m8/bugbash-crash` | both | 2027-01-31 |  |
| DIV-031 | `FEAT-ARRIVAL-ALARM` v1.2.3 §3 (R25: a stale heartbeat raises the alert; "Open Kairos to resume" from the alert is the resume path); `CONST-CORE` Law 1 | After a crash during an armed trip the alert is immediate and the app offers to resume however it is reopened | A JVM exception on the main thread (bug 14, `IllegalStateException: Calling getLayer when a newer style is loading`) ended the process and the trip service with it. R25 waited for the watchdog (90 s in this branch, 9 to 14 minutes in the reporter's older build); reopening the app by its icon showed only the crash-report sheet, because the one resume path was the R25 notification's `EXTRA_RESUME`. Interim code, proposed for the owner proxy's ruling: the uncaught-exception handler raises R25 at once when the service runs in the crashing process (`CrashAlert`), and every launch offers "Resume your trip?" when a boot record is armed and no service runs (`ResumeOffer`), ahead of the crash sheet; nothing starts without the user's tap (R5). The map cause is fixed separately (style generations, `StyleGate`). **Owner-proxy ruling 2026-12-17 (KC-315, EVD-111):** both additions ratified as FEAT-ARRIVAL-ALARM v1.2.4 (Frozen); code changes C1 to C4 ordered; ADR-0015 gate (b) not tripped (emulator only), QA-PLAN 17.5 to run on the owner's phone before release (KC-316). Becomes `both` when C1 to C4 are in CI. See Notes | bug bash `m8/bugbash` (QA, foldable) | both | 2027-01-31 | 2026-12-17 |
| DIV-032 | `UX-BRIEF` trip-card camera rule ("during a trip the map follows 'You' until the user pans"; locate-me resumes following) | At trip start the follow camera is on from the first fix | Bug 19 (QA, tablet; reproduced on the 2560x1600 emulator, versionCode 245): `MainActivity` sets `following = tripActive` as the trip starts, and the first fix replaces the start `CameraRequest.Fit` ("You" and the destination) with `Center(You, minZoom 13)`, so the destination is off-screen and the user must pan. Code change: a trip started from the arm or plan form with a known position keeps the start framing (`holdStartFrame`); following begins when the user taps the locate button (it reads "Follow my location"). A restored trip still follows from the start. Proposed for the owner proxy: UX-BRIEF's camera rule gains "at trip start both ends are framed and following waits for locate-me". **Owner-proxy ruling 2026-12-17 (KC-327, EVD-114):** the hold is not ratified; it also breaks FEAT-TURN-BY-TURN v0.3.0 (Frozen), because "Start guidance" right after the start does not follow. UX-BRIEF §3.5, §3.6 and UX-08 amended to a **follow-fit** ("You" and the next stop kept in view, moving only when needed); code changes T1 to T5 ordered (Notes). T1 to T5 are in CI (run 50002476900 green; EVD-115, KC-330); QA-PLAN 16.13 on a device | `m8/bugbash` (QA, tablet) | both | 2027-01-31 |  |
| DIV-033 | `FEAT-PLACE-SEARCH` v1.3.0 §3 (nearby first, two far slots); `FEAT-PROVIDER-GATEWAY` v1.3.0 §3 (boost query) | With a bias, results near the user come first; a far place keeps at most the two far slots | Bug 21 finding (KC-324): the boost query's extras are not under the nearby-first rule, and the client's ranker lifts them into tier A, so a Berlin-biased Road search listed two bus stops in the Netherlands and England above the Berlin results. **Owner-proxy ruling 2026-12-17 (KC-328, EVD-114):** with a bias and a nearby primary result, far extras are dropped; FEAT-PROVIDER-GATEWAY v1.4.0 and FEAT-PLACE-SEARCH v1.4.0 (Frozen); gateway change G1 ordered (Notes). G1 is in CI (Gateway job green in run 50000659837; EVD-115, KC-331); becomes `both` when the gateway is redeployed with it and the HTTPS check passes | `m8/bugbash` (QA) | both | 2027-01-31 | 2026-12-17 |
| DIV-034 | `STD-ACCESSIBILITY` rule 3; `STD-SKINS` rule 6 | One high-contrast skin variant exists and is maintained | The catalogue has four skins and none is high-contrast (KC-335). Found while drafting FEAT-SKINNED-MAP v1.1.0, which specifies `high-contrast` as Slice 3 step 3c (section 10.5). See Notes | `main` (spec review) | open | 2027-03-31 |  |

**Status values:** `open` · `spec-updated` · `code-fixed` · `both`.
**Due:** `YYYY-MM-DD`; required for adoption entries, empty otherwise.

### Notes

Use this section only when a one-line row can't explain a resolution
(for example a divergence that led to an ADR). Head each note with its
`DIV-NNN` ID.

#### DIV-015

Owner request (verbatim, relayed by the lead, 2026-12-14): "keep [the search
bar] stick on the top and the mode of transport you can bring somewhere else".
Implemented as the owner asked, per CLAUDE.md (an owner request overrides the
Frozen placement). FEAT-COMMUTE-MODE §1 "always visible on the home map" still
holds: the rail button is always shown, during a trip too (it changes the
running trip's mode, R29). Proposed patch revision for the owner proxy:
FEAT-COMMUTE-MODE v0.1.1 §3 "Home map placement" becomes "a 48 dp mode button at
the top of the right rail; the search bar's placeholder follows the mode", and
UX-BRIEF §3.2 records the new top bar. Closes as spec-updated on approval.

Update (owner request, 2026-12-14, second round): the map style control is a
swipeable pill again (layers icon and style name) between a compact search bar
and Settings, and the search field opens at the top in a full-screen panel
whose leading icon is the back arrow. The mode button stays in the right rail;
the proposed patch above is unchanged.

Resolution (owner proxy, ADR-0001, 2026-12-14; EVD-087, KC-246): APPROVE.
The owner asked for this layout himself, so the spec follows the build.
FEAT-COMMUTE-MODE §1 "always visible on the home map" still holds: the rail
button shows whenever the map chrome shows, during a trip too, and the search
panel carries its own mode button. Law 14 and STD-ACCESSIBILITY rule 2: 48 dp,
labelled, anchored menu (CommuteModeSemanticsTest, SearchModeSemanticsTest).
Written as FEAT-COMMUTE-MODE v0.1.1, Frozen. Status: spec-updated.

#### DIV-017

Found in M3. The leading slot of the search field holds the back arrow the
owner's second-round layout asked for (UX-BRIEF §3.2 amendment), so the mode
button takes the trailing slot. Everything else in FEAT-COMMUTE-MODE §3 holds:
the mode's icon, "Travel mode: <mode>. Double-tap to change.", an anchored menu
of the four modes, one tap selects, and the placeholder follows the mode.
Proposed patch revision, with DIV-015's: FEAT-COMMUTE-MODE v0.1.1 §3 says "an
icon button inside the search field" without "leading". Closes as
spec-updated on approval.

Resolution (owner proxy, ADR-0001, 2026-12-14; EVD-087, KC-246): APPROVE,
with DIV-015, in FEAT-COMMUTE-MODE v0.1.1 §3 ("inside the search field, at
the trailing end before Clear"). Status: spec-updated.

#### DIV-016

The duplicates seen on the device ("Ankleshwar GIDC Road" twice) are separate
OSM ways the provider returns with the same name and the same detail line; to
the user they are one row. The collapse is display-only, in `app/`
(`PlaceRows.dedupe`), after ranking and the 10-row cap, so the ranker, its
tests and Invariant 4's count over distinct places are unchanged. Proposed
patch revision: FEAT-PLACE-SEARCH v1.2.1 §3 adds "rows identical in name and
detail show once" and "every row has a category icon, boosted rows tint it and
carry the TalkBack label". Closes as spec-updated on approval.

Resolution (owner proxy, ADR-0001, 2026-12-14; EVD-087, KC-247): APPROVE
with two edits written into the spec: an edge case for two real places that
look identical (one row; the long-press pin remains), and a condition on the
offline index (DIV-011): its rows carry a detail line, or the collapse also
compares position, so same-named offline places far apart are never merged.
DOM-PLACES Invariant 4 is unchanged: it holds on the ranker's output, and the
dropped M3 extras are not unboosted results. Written as FEAT-PLACE-SEARCH
v1.2.1, Frozen. Status: spec-updated.

#### DIV-011

Found in slice 3 (KC-236). The online half of FEAT-PLACE-SEARCH v1.0.1 is built:
typeahead debounced to 300 ms and 3 characters, the viewport centre (else the
last held fix) coarsened to 2 decimals inside BC6 before it leaves the module,
POST bodies only, results with the provider's attribution. The offline half
needs the pack index and the Codex, which belong to later features, so
`OfflinePlaces.None` answers with no results and the notice "You're offline.
Search needs a connection; long-press the map to drop a pin." The alarm, the
long-press pin and the errand plan all still work offline (Law 9). Closes when
FEAT-OFFLINE-PACKS and FEAT-CODEX-PARKING supply `OfflinePlaces` and the place
card gains 'Mark as…'. The commute-mode ranker is M2, the online boost M3.

M2 (2026-12-14, KC-238) adds the second half of this gap. FEAT-PLACE-SEARCH v1.1.0 §3
"Offline" and §6 ask for `places.db` to store osmKey and osmValue per entry, mapped at
index time from the pack's POI class and subclass, with the same ranker over offline
results. With no pack index there is no `places.db` to extend, so M2 builds only the
ranker (`ModeRanker` in `feature/places/domain`). `PlaceSearch` already passes
`OfflinePlaces` results through it, so a future index that returns `Place` with osmKey and
osmValue is ranked by mode with no further change, and the parity test checks this on
one fixture. The index-time mapping (class railway with subclass station gives
railway=station; bus/bus_stop gives highway=bus_stop; entrance/subway_entrance gives
railway=subway_entrance; taxi is ambiguous) is recorded in EVD-080 for FEAT-OFFLINE-PACKS.
This row also closes when `places.db` has the columns, with its migration, and offline
search ranks by mode.

#### DIV-012

Found in slice 3 (KC-236). Per-client caps per minute: search 30, reverse 20,
route 10, with 429 and Retry-After; nginx `limit_req` (2 r/s, burst 10) in front.
Provider pacing: Nominatim and OSRM 1 request/s, Photon 2 requests/s, a request
that would wait over 3 s is refused with 503, and a provider 429 starts a 60 s
cool-off. `/v1/crash` and Play Integrity need the app's ACRA and session work;
the OpenAPI generation and diff need a release to diff against. Closes when
those land (with the account-sync backend at the latest).

#### DIV-013

Found in R1 (EVD-082). The gateway's route, cap, cache and log-privacy tests
(`GatewayRoutesTest`, `MultiRouteTest`, `LogPrivacyTest`) run the real Ktor
module, routing, limiter and caches; only the provider HTTP is mocked, so the
URLs, parameters and coarsening sent to OSRM, Photon and Nominatim are asserted
exactly. Testcontainers would add a container for the gateway itself, which the
CI image smoke test already starts. Closes with a Testcontainers suite that runs
the built image against stub provider containers, or a STD-TESTING revision that
accepts mocked providers for BC10.
N1 (EVD-089) follows the same pattern: `GuidanceTest` drives `/v1/route/guidance`
through the module with recorded Valhalla and OSRM answers as the mocked bodies,
so the ERRAND-SLICE-PLAN N1 contract and provider-swap tests are met without
containers.

#### DIV-014

Found in R1 (EVD-082). OSRM `trip` reports `NoTrips` for the whole request
and `route` reports `NoRoute` without naming a leg. Closes when the gateway
probes the legs (one `route` call each, under the 1 request/s pace) or the
spec drops the per-leg wording; the owner proxy chooses.

#### DIV-010

Found in E5 (EVD-078). The Frozen specs are ambiguous on two points, so the
code follows their text and this row asks the owner proxy to decide:
- On Rail the order is not a fallback, so "(offline)" may mislead once the
  gateway exists. The options are to keep the one label, or to add a Rail
  wording such as "Straight-line order (no rail routing)" in a revision of
  FEAT-ERRAND-TRIP and FEAT-ROUTE-PREVIEW.
- Mid-trip, the specs don't say where done stops go when an order is
  suggested. E5 keeps them at the front, in their order. Alarms never
  depend on the order (Law 2), so this changes only the numbering and the
  line.
The ordering itself follows the specs as written: nearest neighbour only, with
no improvement pass (ADR-0012 point 3; DOM-ROUTING Invariant 2).

*Update 2026-12-11.* Owner-proxy ruling 2026-12-11: three order labels by cause; done stops stay first, in place.
Code-fixed in d478c3f. The labels come from `StraightLineCause` (a
table-driven test, `StraightLineOrderTest.theOrderLabelFollowsItsCause`, covers
all three, including ROAD_UNAVAILABLE ahead of the gateway). The mid-trip rules
are covered by `ErrandPathTest` (done stops in place, only pending and arrived
stops permuted, the starting-point chain), and the done-stop TalkBack text by
`SuggestOrderSemanticsTest`. FEAT-ERRAND-TRIP v0.2.1 adds the clarification
note (KC-235).

#### DIV-005

Resolved by UX-11 (`docs/ux/UX-BRIEF.md` §3.9): Settings › Privacy ›
Location consent shows "Agreed on <date>" or "Not agreed" and a
"Withdraw" action with a confirm dialog. Withdrawal calls
`ConsentApi.withdraw(ConsentKind.LOCATION_DISCLOSURE)`, which writes
`withdrawnAt` on the record; its effects are exactly what the existing
implementation does under FEAT-LOCATION-CONSENT §3, unchanged. A
read-only `ConsentApi.recordedAtMillis` was added for the date shown.

**Open question for the spec owner.** FEAT-LOCATION-CONSENT §3 does not
define in-app withdrawal of the location consent while a trip is
active. To avoid an undefined state on the alarm path (Law 1), the UI
disables "Withdraw" while a trip runs, with the supporting text "End
your trip to withdraw". This is a UI guard only, not a change to
withdrawal effects. The spec owner should decide whether mid-trip
withdrawal is allowed and, if so, what it does to the running trip;
the guard stays until then.

#### DIV-006

Logged with the Draft FEAT-ALARM-CUSTOMISATION (2026-12-10, EVD-058).
Today's code meets the Frozen FEAT-ARRIVAL-ALARM v1.0.1, which names no
tone fallback. It disagrees only with the Draft R28 guard. It is resolved
by slice E1 (`ERRAND-SLICE-PLAN.md`) when the bundled tone ships.

*Update 2026-12-10 (KC-200).* The proxy approved the set, and DIV-006
stays open. Oriveda ADR-0005 rule 4 says a spec cannot be Frozen while
it has open divergences. The ADR-0007 rule 2 exception (a dated row
against a Frozen spec) is for upgrade adoption only, so it does not
apply. FEAT-ALARM-CUSTOMISATION is therefore **Approved, not Frozen**.
This does not deadlock E1. E1 starts with step E1a: the bundled fallback
tone in `AlarmSound`. That step is required by DOM-TRIP v1.2.0 Invariant
16, which is Frozen, so it needs no Frozen FEAT-ALARM-CUSTOMISATION. E1a
sets this row to `code-fixed`. FEAT-ALARM-CUSTOMISATION then freezes at
v0.1.0, before the rest of E1 (the picker, names, patterns) starts, as
ADR-0005 rule 2 requires for High tier. DISC-HIDDEN-BUSINESS-RULES R28 is
Frozen: this row names the feature spec, and the discovery rule binds
code only through the feature and DOM-TRIP.

*Update 2026-12-10 (E1a, EVD-064).* Code-fixed. `AlarmSound` plays a
`RingSpec` (`TonePolicy`, `feature/trip/domain`) whose tones are tried in
order and always end with the bundled fallback tone, which is read from the
APK. The fallback is covered by JVM tests (`AlarmContentTest`) and by the
instrumented `ToneFallbackTest` (a missing URI, a revoked provider, an
unplayable file and a silent tone each reach the bundled tone within 2 s, on
`USAGE_ALARM`, looping). FEAT-ALARM-CUSTOMISATION is therefore Frozen at
v0.1.0 (ADR-0005 rule 4 is met).

#### DIV-007

Logged with the Draft FEAT-COMMUTE-MODE (2026-12-10, EVD-062). The proxy
approved the set (KC-217), and DIV-007 stays open. It is handled the same
way as DIV-006: FEAT-COMMUTE-MODE is **Approved, not Frozen** (Oriveda
ADR-0005 rule 4). Slice M1a (`ERRAND-SLICE-PLAN.md`) removes the
hard-coded Rail and preselects `commuteMode`, which sets this row to
`code-fixed`, and the spec then freezes at v0.1.0. M1a's arm-form change
is required by R22 v1.3.0 (DISC-HIDDEN-BUSINESS-RULES, Frozen), which this
row does not name, so it needs no Frozen FEAT-COMMUTE-MODE to start. The
spec is High tier, so it freezes before M1b starts (ADR-0005 rule 2).

*Update 2026-12-10 (M1a, EVD-065).* Code-fixed. `commuteMode` is stored in
BC1 (`CommuteModeStore`, null until first chosen) and read by `app/`
through `TripCommuteMode`. `ArmTripSheet` takes it as `initialMode`; with
null it selects no mode and keeps Start disabled until one is chosen. The
behaviour is covered by `CommuteModeSemanticsTest` (Compose, on the CI
emulator) and `ModeHintsTest` (JVM). FEAT-COMMUTE-MODE is therefore Frozen
at v0.1.0 (ADR-0005 rule 4 is met).

#### DIV-001

*Update 2026-12-11 (EVD-071, KC-225).* Code-fixed. CI runs every check the row
lists, all green in run 48722098152:
- module boundaries: ARCH-SYSTEM §4 rules 1-4 and STD-CODE rules 1-3 (the
  module graph and declared api-level edges, `feature/trip/domain` on
  `core/kernel` only, domain purity, platform location APIs only in
  `feature/location/platform` with the STD-CODE C4 exception, and the boot-path
  allowlist with a manifest check on direct-boot receivers);
- ktlint 1.5.0 (`android/.editorconfig`, Kotlin official style with wide lines;
  one formatting-only commit, 125cfcd);
- detekt 1.23.8 with `android/detekt-rules` (LocationInterpolation: Law 5,
  STD-CODE rules 5-6). Findings in older code are in
  `config/detekt/baseline.xml` (65, none for LocationInterpolation), which
  rule 6's "zero warnings on new code" allows;
- the dependency denylist over every module's resolved graph, including the
  C4 navigation-SDK conditions;
- Android Lint with the accessibility checks as errors and no lint baseline,
  which no standard allows.
Two gaps the checks exposed were fixed in code: the boot and watchdog
receivers moved to `feature/trip/platform/boot` (STD-CODE rule 3; e3be8c4,
package moves only), and three `notify()` calls now handle SecurityException
explicitly for Lint's MissingPermission (c380098).

#### DIV-003

*Update 2026-12-11 (EVD-071, KC-226).* Code-fixed in 0f71e76. The client is
`BootstrapClient` with `HttpsBootstrapFetcher`, `BootstrapCodec` and
`DataStoreLastKnownGood` in `core/config`, wired in `app/` (`Bootstrap`) and
reached only through `dagger.Lazy` (CE storage, STD-CODE rule 3). MainActivity
refreshes it in the background; the map never waits on it (Law 9) and the alarm
path never uses it. The URL is the ADR-0009 GitHub Pages location,
`https://vedantjoshi23.github.io/kairos/bootstrap.json`. Pages is not enabled
yet, so until the owner publishes the file the fetch fails quietly and the
built-in endpoints are used, as before. Tests: JVM tests in `core/config` and
the instrumented `BootstrapPersistenceTest`.

#### DIV-002

*Update 2026-12-10 (before E2, EVD-066).* Code-fixed. The work landed in
commits f53d6cb and e079759 (the Kover gate) and 1f69b26 with its
follow-ups (the instrumented tests); this row was not updated then. The
rule 2 items map to tests as follows:
- (a) `AlarmRingTest.ringLoopsOnTheAlarmStreamUntilDismissed`;
- (b) `InterruptedAlertTest.noServiceAlertIsInsistentAndLoopsUntilCleared`;
- (c) `AlarmRingTest.vibrationRepeatsWithTheRing` and
  `InterruptedAlertTest.noServiceVibrationRepeatsWithTheSound`;
- (d) the four tests in `DndAndLockScreenTest`;
- (e) `WatchdogTest.watchdogReschedulesItselfOnEveryFiring`;
- (f) the stale, missing, future and other-boot heartbeat tests in
  `WatchdogTest`;
- (g) `TripWatchdogLifecycleTest.endingATripCancelsTheWatchdog`;
- (h) `PlayServicesPreflightTest`;
- (i) `DirectBootTest`, including
  `bootEvaluationMakesNoCredentialEncryptedAccess`.
The CI emulator job runs `connectedDebugAndroidTest` in every module.
ERRAND-SLICE-PLAN requires this row closed before E2, because E2 rewrites
the alarm engine.
Evidence: EVD-061 (KC-201..204) holds the CI runs and the coverage figures.
It also records the defect that (i) found: the boot record was stored in
CE storage, fixed in 10a81b9. It lists what stays manual on a phone:
DEVICE-CHECKLIST S3 #2, #5, #6, #7, and a device without Play services.

#### DIV-008

Found in E2 (EVD-067). The one-stop shorthand `TripSession.start(destination,
mode, alarms)` deliberately accepts any number of alarms: rejecting a fourth
in the engine would turn a form that the UI allows into a failed start, which
the service reports as "Trip alarm interrupted". The fix belongs in the
form: E3 replaces the arm form's alarm list with the stop editor
(FEAT-ERRAND-TRIP §3, 1–3 alarms), which code-fixes this row.

*Update 2026-12-11 (E3, EVD-073, KC-228).* Code-fixed. The one-stop arm form
keeps its flow (pin, "Wake me here", arm form); its "Add another alarm" button
is now `AddAlarmButton`, shared with the errand stop editor, and is disabled at
three alarms with the reason "Up to 3 alarms per stop". The stop editor also
keeps at least one alarm (no remove on the last). Covered by the Compose tests
`ErrandPlanSemanticsTest.armFormCapsAlarmsAtThree` and
`stopEditorCapsAlarmsAtThree`, and by `ErrandPlanTest.capsMatchTheEngine` (JVM).
The engine's one-stop shorthand still accepts any count, so a stored pre-E3 trip
with more than three alarms resumes unchanged (Law 1).

#### DIV-009

Found in M1b (EVD-068). FEAT-ARRIVAL-ALARM §3 and R4 say an 'Arm anyway'
alarm fires at the arrival distance (R17), and the arm form's dialog
promises "It will then ring when you're about X away". The engine arms the
alarm with its radius unchanged, so it fires on the first fix while the user
is still inside it, which is at once rather than at X. The direction is
safe (earlier, never later; Laws 1 and 2), so M1b did not change it: doing
so means giving the engine an R4-armed state (an alarm that waits for R17
instead of its radius), which is alarm-path behaviour outside M1b's scope.
FEAT-COMMUTE-MODE §7's K1 case (a raised arrival distance makes an 'Arm
anyway' alarm fire on the next fix) holds today and is tested in
`ModeChangeTest`; it must keep holding when this row is fixed. The owner
proxy should choose between a code fix (the R4-armed state) and a spec
update (the dialog and §3 say "rings straight away").

Resolved by option (a) (owner-proxy decision, EVD-068): code conforms to Frozen FEAT-ARRIVAL-ALARM §3/R4/R17; specs unchanged except DISC-DATA-MODEL v1.5.1 field.
The fix is recorded as EVD-069 (KC-223), with CI run 48550760520.

Resolution note: stale-fix refinement: pending confirmation (EVD-069 follow-up).
The owner proxy ruled on the stale-arming-fix edge: "Arm anyway" stores
`PENDING_ARRIVAL` until a qualifying fix confirms it (EVD-070, KC-224;
DISC-DATA-MODEL v1.5.2).

Resolution note: pending state resolves on the first fix; R4 never later than RADIUS except once confirmed (owner-proxy ruling, EVD-070 follow-up).

#### DIV-018

Found in S1 (search stops). FEAT-ERRAND-TRIP §3 asks for 'Add as stop' on a place card
and on a Codex entry. The place-card half is built: while planning, a searched place's pin
card adds it as the next stop under its own name; during a trip the search bar works, and a
picked result opens a place card whose main action is "Add as stop N" (off at 10 stops with
"Up to 10 stops per trip"). That action opens the same new-stop editor as the long-press
"Add stop here?" path, so pre-flight, the R4 dialog and the 1–3 alarm cap apply unchanged,
and the stop's alarms are armed by the trip service at once (Law 2 per stop). The app checks
that the stop reached the running trip with all its alarms within 5 s, and if not it says so
in a dialog ("Couldn't add … Its alarm is not set"), so no failure is silent (Law 1).

Not built: the Codex half, because FEAT-CODEX-PARKING is not built (the same gap as DIV-011's
'Mark as…'); it closes when Codex entries exist and offer 'Add as stop' through `app/`.
Also open: the mid-trip place card has no 'Route' (FEAT-PLACE-SEARCH §3). The single-leg
preview (FEAT-ROUTE-PREVIEW) is drawn only with no trip running; during a trip the road line
is the trip's own, which redraws through the new stop once it is added. The owner proxy may
rule for a spec patch (no 'Route' during a trip) or a code fix (a preview that replaces the
trip line while the card is open).

Resolution (owner proxy, ADR-0001, 2026-12-15; EVD-091, KC-254): **spec patch.** During a
trip the card's job is to add the place to the running trip; the stop editor and the trip's own
road line show the route once it is added, and a mistaken stop is removed from the trip card. A
preview that swaps out the trip line (or guidance's) would put a second road line on a map whose
line the user follows mid-trip, and would spend a gateway request under the guidance caps for a
view the trip line gives anyway. Written as FEAT-PLACE-SEARCH v1.2.2 §3, Frozen. The Codex half
is not a spec error: FEAT-ERRAND-TRIP §3 stays, and the gap moves to DIV-011 (same cause, the
Codex is not built, same Due). Status: spec-updated.

#### DIV-019

Found in N2 (guidance in the app). ADR-0013 and FEAT-TURN-BY-TURN name MapLibre
`navigation-core` 5.0.1 as the guidance engine. Five departures, all behind the gateway
contract of N1 and none touching a Law:

1. The SDK is not used. navigation-core 5.0.1 is a Kotlin Multiplatform artifact whose
   metadata is 2.4.0; the project builds with Kotlin 2.0.21 and cannot read it (KC-252).
   Guidance is an in-house engine in `feature/routing/domain` (polyline6 decoding, snapping
   to the route, step and leg tracking, off-route at 50 m, banner and voice prompts keyed by
   the distance along the step) that reads the same DirectionsRoute the gateway returns.
   `navigation-core` is still on the CI allowlist (T0), so adopting it later, once the
   toolchain moves, replaces the engine only.
2. Guidance is a sibling `GuidanceApi` in `feature/routing/api`, not new methods on
   `RoutingApi`, so the trip and map contexts see one narrow state flow.
3. Guidance reuses the in-use fix collector in `MainActivity` (one location stream, only
   while the app is in use); there is no separate guidance cadence hint (Law 3).
4. The manoeuvre banner sits in the map's top column (below the stacked pill) and a "Next
   stop" control skips to the following leg.
5. The banner, the follow-mode wiring and the text-to-speech adapter live in `app/`
   (`GuidanceUi.kt`, `GuidanceWiring.kt`), as app wiring does for the other contexts.

Resolution: close or amend when the toolchain can read navigation-core (then reconsider 1).

Resolution (owner proxy, ADR-0001, 2026-12-15; EVD-091, KC-253): **APPROVE items 1, 2, 4
and 5; item 3 not ratified** (moved to DIV-020). Option (a), ratify the in-house engine, over
(b) a whole-toolchain upgrade now and (c) pinning an older navigation-core. (c) checked on
Maven Central and GitHub: 5.0.0 (2026-08-26) and 5.0.1 (2026-10-19) depend on kotlin-stdlib
2.4.10 and 2.4.21, pre11 to pre14 on 2.2.20 to 2.3.21; only 5.0.0-pre0 to pre10 (January to
August 2025, stdlib 2.1.0) are readable by Kotlin 2.0.21, and those are superseded
pre-releases with no fixes; 4.0.0 (Kotlin 2.0.0) is served only by JitPack, uses the older Java
model and declares Play Services location in its build. None is fit for a Play release. (b)
moves every module (Kotlin 2.4 with KSP2, Hilt, Room, Compose, AGP, and detekt 2 for the custom
LocationInterpolation rule) and the safety path for one feature: right as its own toolchain
slice, wrong as a prerequisite for guidance. The engine (about 600 lines of pure Kotlin) is
sound: snapping with a backtrack window, off-route at max(50 m, accuracy) confirmed on two
fixes and never on a fix worse than 100 m, arrival at 30 m, prompts said once and dropped (not
delayed) while muted or ringing, reroutes gated at 30 s and 30 an hour with Retry-After, every
failure caught as "Guidance stopped". 61 JVM tests cover the engine, controller, support code
and gateway port; GuidanceLawTest runs one trip with guidance off, on, and failing five ways (four ports, a throwing voice) and
asserts identical effects and AlarmFired; GuidanceRailTest asserts no network on Rail. Law 2
holds by structure too: `TripSession` takes no input from BC7. Reversible: navigation-core
stays allowlisted and would replace the engine behind `GuidanceApi` only. Items 2, 4 and 5
follow the existing patterns (sibling narrow API; app wiring; banner in the top column, 48 dp
labelled controls, polite live region). Item 3 is not accepted: fixes from the activity's
composition stop when the screen is off, which leaves a walking user with guidance silent in a
pocket, and FEAT-TURN-BY-TURN §3's cadence tests are unmet. Written as ADR-0013 v0.2.0,
FEAT-TURN-BY-TURN v0.3.0 and DOM-ROUTING v1.3.0, Frozen. Status: spec-updated.

#### DIV-020

Found in the owner-proxy review of DIV-019 (2026-12-15, KC-253). Code work for an implementer;
no spec change:

1. **Trip-scope fixes to guidance.** Feed `GuidanceApi.onFix` from the trip-scope stream the trip
   service already collects (`locationSource.fixes(tripActive = true)` in `TripService`), relayed
   by `app/` in a process-scope coroutine that lives while `TripService.active` is true and
   guidance is running, not from `MainActivity`'s `LaunchedEffect`. Guidance stays one-way (no
   path from BC7 into the trip) and BC7 still reads no location (Laws 2, 3, 13). The in-use
   relay may stay for the foreground; drop duplicate fixes by timestamp.
2. **GUIDANCE cadence hint** (DOM-LOCATION v1.1.0 §4): `fixes(trip scope)` accepts NORMAL or
   GUIDANCE; GUIDANCE asks high accuracy at about 1 s, only inside trip scope, only ever denser
   than the adaptive sampling, every fix still reaches BC1, and it reverts within 1 s of
   stopGuidance or TripEnded. Tests: BC1 receives a superset of the NORMAL fixes with GUIDANCE
   on; stopping guidance restores the adaptive sampling.
3. **Audio focus** (ADR-0013 point 8): each prompt requests
   `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` with the navigation-guidance attributes and abandons it
   when the utterance ends; a ringing alert still silences voice at once and its own focus wins
   (Law 1). Test with a fake focus port.
4. **Banner semantics test** (Law 14; STD-ACCESSIBILITY): a Compose test asserts one polite
   announcement per maneuver (not per distance tick), 48 dp targets with labels for Mute,
   Next stop, Stop guidance and Restart, the locate-me button's "Re-centre" label during a trip,
   and at 200% font the distance is never truncated.

Closes code-fixed when 1–4 are in CI and the real-road run (QA-PLAN section 14) includes a
screen-off stretch with voice prompts.

Implementation (2026-12-15, CI run 49482379577 green on every job; EVD-092, KC-255). The code
half of the close rule is met; the device half is not, so the status stays `open` (due
2027-01-31) until the owner runs QA-PLAN 14.9 (screen off) and 14.10 (music, alarm):

1. `TripService.fixes` is a one-way, lossy tap (`SharedFlow`, 16 buffered, drop oldest,
   `tryEmit`) of the trip-scope fixes the service already collects; it is emitted after the trip
   engine has handled the fix and never suspends, so no reader can delay an alarm. No new
   location stream and no new permission. `app/GuidanceFixFeed.kt` relays it in the guidance
   process-scope coroutine (`wireGuidanceFixes`) while a trip runs and guidance is on, not from
   `MainActivity`'s `LaunchedEffect`. `GuidanceFixFeed.offer` drops any fix not newer than the
   last by `elapsedMs`, so the in-use relay (kept for the foreground) and the trip stream do not
   double-feed. `GuidanceLawTest` gained a run where every fix arrives twice through the feed:
   identical effects and `AlarmFired`. `GuidanceFixFeedTest` covers dedupe, relay only while
   trip and guidance run, and the hint following them.
2. `SamplingHint` and `SamplingHints` in `feature/location/api`; `Cadence` and
   `CadenceController` (pure, `feature/location/domain`) and `FusedLocationSource` (the only
   platform code) apply them to the one live request through the same callback, so no fix is
   lost on a change. GUIDANCE is 1 s, trip scope only (an in-use collector ignores it), and
   because 1 s divides the 15 s trip and 5 s in-use intervals, every NORMAL fix is also a
   GUIDANCE fix (`CadenceTest`: superset; stopping guidance restores NORMAL at once, with no
   delay but the callback). The hint is GUIDANCE only while the trip is active and guidance
   running, and is NORMAL again the moment either ends.
3. `FocusedGuidanceVoice` takes `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK` (navigation-guidance
   attributes) for each prompt and abandons it when the utterance ends, fails or is stopped; a
   prompt flushed by the next one cannot drop the next one's focus. An alarm still cuts the voice
   through `GuidanceSpeaker` (stop, which abandons focus) and holds it mute (prompts dropped, no
   focus taken). If focus is denied the prompt is still spoken (a courtesy request, not a gate);
   the owner confirmed this on 2026-12-15 ("keep speaking it over other audio, that's fine").
   `GuidanceVoiceTest` uses a fake focus port.
4. `GuidanceBannerSemanticsTest` (emulator): one polite live region per maneuver, unchanged by
   a distance tick; Mute/Unmute, Next stop, Stop guidance and Restart are labelled and at least
   48 dp; the distance has one line and no ellipsis at 200% font. To make the "Re-centre"
   requirement testable, `LocateState.RECENTRE` (a trip, after a pan) reads "Re-centre on my
   location" and `LocateFab` is public.

Finding: at 200% font the first version of the width check (`didOverflowWidth`) failed on the
emulator although the text sat whole on one line, so it asserts the distance is displayed, on
one line and not clipped vertically, instead of that flag.

#### DIV-021

Found by the owner-proxy compliance review (EVD-093, KC-259 item 3) and fixed in release
preparation part C (2026-12-15). `DisclosureScreen` no longer shows the "Parking" and
"Exploration map" lines. Consent versioning follows FEAT-LOCATION-CONSENT v1.1.0 §3: a version
is bumped when the disclosure gains a purpose that needs a fresh agreement; removing two lines
for features that do not exist narrows the text and collects nothing new, so `CURRENT` stays 2
and no recorded consent is invalidated. When FEAT-CODEX-PARKING or FEAT-EXPLORE-REVEAL is built
its line returns with `DisclosureVersion` 3 and is shown before the first parking or reveal use.
Request to the owner proxy: ratify the patch (FEAT-LOCATION-CONSENT v1.1.1: the disclosure names
the built features; the acceptance criterion is reworded), then close this row as `spec-updated`.

Resolution (owner proxy, ADR-0001, 2026-12-15; EVD-096, KC-268): **APPROVE; `CURRENT` stays
2.** FEAT-LOCATION-CONSENT v1.1.0 §3 versions the disclosure by purpose: a user whose consent
predates a purpose sees the new version before that purpose is used. Removing the Parking and
Exploration map lines adds no purpose and collects nothing new, so nothing triggers a bump, and
bumping would re-ask every user for a narrower text, which the spec does not require. The only
v2 records made with the wider text are on the owner's and test phones (the app is not yet
released), so a public v2 record always means the narrowed wording. Play's prominent-disclosure
rules (KC-092; User Data policy) want the disclosure to describe the data collected and its use
accurately, in normal use, before the runtime prompt and with an affirmative action. The screen
still says "location", lists the three built features and states trip-time collection "even when
the app is closed or not in use", and naming features that do not exist would itself be
inaccurate, so the change improves compliance. KC-242's wording for the guidance line is
unchanged. Written as FEAT-LOCATION-CONSENT **v1.2.0**, not v1.1.1: ADR-0007 rule 3 (Oriveda)
reserves patch versions for revisions that add no decision, and this one rewrites an acceptance
criterion and adds a rule. The rule: a feature that adds a purpose (parking, reveal) adds its line
and a new `DisclosureVersion` in the same change, and its gate requires a consent of at least that
version; a v1 consent, whose text named parking and the exploration map, does not count. Code
follow-up: the `DisclosureVersion` KDoc in `LocationPorts.kt` says the opposite (DIV-024 item 6).
`docs/release/PERMISSIONS-DECLARATIONS.md` (F3) is updated to the shipped text. Status:
spec-updated.

#### DIV-022

Built in release preparation part C (2026-12-15), at the owner's instruction that Law 6 local
erasure ships before release. Mapping from the spec to what exists:

1. **The persisted command.** Spec: a row in `exploration.db`. Built: `erasure_pending` in
   `noBackupFilesDir`, written whole (temp file, rename) before any deletion and removed after the
   last confirmation; it holds `TRIP_HISTORY` or `ALL_DATA` and no user data. No erasure part
   deletes it, so it survives a crash. A larger pending request is not shrunk by a smaller one.
2. **Retry on start.** `KairosApplication` calls `AppErasure.resumeWhenUnlocked`: at once when the
   user is unlocked, otherwise on `ACTION_USER_UNLOCKED` (credential-encrypted storage is
   unreadable before). It finishes a pending request; a re-run is a no-op.
3. **Parts and confirmations** (each true only when the part is confirmed empty): ended trips with
   their stops, notes, checklists and alarms in `trip.db` (rows deleted in one transaction naming
   the armed trip's rows to keep, then a WAL checkpoint and VACUUM, best effort), the trip summary
   store, the device-protected `trip_boot.pb` (cleared only if not armed), the DataStores
   (`settings`, `alarm_defaults`, `trip_settings`), every ConsentRecord (`ConsentApi.eraseAll`),
   `last_crash.txt`, MapLibre's ambient tile cache, and the app and bootstrap caches. The raw
   location log, the journal, explored cells and the safety debug log do not exist yet, so those
   parts are absent; slice 2 and slice 4 add them to `ErasurePart`.
4. **A running trip.** The spec is silent. Both actions are refused while `TripService.active`, an
   active trip row or an armed boot record exists (an interrupted trip waiting to resume counts):
   the rows are disabled with "End your trip first", and `LocalErasure` returns `Blocked` before it
   writes a request or deletes anything, so an armed trip is never half-deleted (Law 1). This is
   the same rule as consent withdrawal (DIV-005). A pending request waits at start while a trip is
   armed.
5. **No ExplorationCleared event** (nothing consumes it yet).

Proposed spec patch for the owner proxy (FEAT-LOCAL-ERASURE v1.1.0): add the running-trip rule
to §7; state that until slices 2 and 4 the orchestrator is in `app/` with the request stored in
no-backup storage, and that it moves into DOM-EXPLORATION's `exploration.db` command when that
database exists; list the parts above; keep the two Settings actions. Close as `spec-updated` when
ratified. Tests: `LocalErasureTest` (JVM: persist-first, confirmation, crash-resume, no-op re-run,
blocked while armed, partial failure), `ErasureSemanticsTest` (Compose: labels, 48 dp, confirm,
disabled while a trip runs, 200% font), `TripErasureTest` (emulator: an armed trip and its boot
record survive a history delete).

Resolution (owner proxy, ADR-0001, 2026-12-15; EVD-096, KC-269): **APPROVE the build as
FEAT-LOCAL-ERASURE v1.1.0, with code follow-ups in DIV-024.** Checked against Laws 1, 5, 6 and 13,
STD-TESTING rule 4 and STD-DATABASE rule 7:

- *Law 1.* Sound by construction. `LocalErasure` returns `Blocked` before writing the request
  when `TripService.active`, an `active = 1` trip row or an armed boot record exists, and every
  delete in `TripErasureDao` names the active trip's rows to keep, while `clearBootRecord` leaves
  an armed record unchanged and reports "not confirmed". A trip armed during a running erasure is
  therefore left whole. The remaining parts a newly armed trip could see (settings reset, consent
  erased) change no alarm: the trip reads its alarms from its rows, the lock-screen detail switch
  defaults on, and nothing observes consent after the trip starts. The running-trip rule matches
  consent withdrawal (DIV-005) and is written into §7.
- *Law 6, every on-device store.* Enumerated from the code: Room `trip.db` and `location.db`; the
  Preferences DataStores `settings`, `alarm_defaults`, `trip_settings` (which also holds the
  lock-screen switch) and `bootstrap_last_known_good`; the proto DataStores `trip_summary.pb` and
  the device-protected `trip_boot.pb`; `last_crash.txt` and `erasure_pending` in no-backup
  storage; MapLibre's ambient cache; `cacheDir` and `externalCacheDir`. Every one is covered by a
  part (`erasure_pending` by its own removal). There are no SharedPreferences, other databases,
  external files or persisted URI grants. Found: (1) deleted rows can survive in SQLite free pages
  and WAL frames, because compaction is best effort and `secure_delete` is off. "Every copy" (Law
  6) needs these gone, so secure deletion is a release-blocking follow-up. (2) `allowBackup="false"`
  does not stop Android 12+ device-to-device transfer without `dataExtractionRules`. That would
  copy trip state to another device, against Law 5 ("never leave the device"), and put a copy out
  of the erasure's reach (Law 6). It might also carry an armed device-protected boot record to
  the new phone. Release-blocking.
- *Law 13.* The orchestrator in `app/` reaches BC1, BC2 and BC3 through their API and platform
  objects. That is a composition-root handoff with no new module edge, and it is interim (§10).
- *The listed gaps.* (a) No automated test of `AppErasure` and the real targets: the JVM tests
  cover the logic and `TripErasureTest` covers BC1 only. An instrumented test of the device wiring
  is required before release (DIV-024 item 3). (b) The after-unlock receiver is untested.
  Its failure mode is a request finished at the next cold start instead of after unlock, and the UI
  has already said "Not finished yet". It is not release-blocking: it gets a refactor and test
  (item 4). (c) Best-effort `trip.db` compaction is superseded by item 1. (d) The asynchronous
  MapLibre clear confirms only on the library's success callback within 15 s, which is right.
  Tiles cached by a map drawn afterwards are new data, not residue. It becomes a device check
  (RELEASE-CHECKLIST section 6), not a blocker.

Status: spec-updated (the code half is DIV-024).

#### DIV-023

Failing tests on the informational legs (run 49493154387; the same six on API 36 in runs
49489357289 and 49491706040):

| Test | API 35 | API 36 |
| --- | --- | --- |
| `AlarmScreenSemanticsTest.theInterruptedAlertBeforeUnlockListsTheStopLabels` ("The component is not displayed!") | fails | fails |
| `DndAndLockScreenTest.serviceRingWorksOnTheLockScreen` ("The alarm screen did not show over the keyguard") | passes | fails |
| `DndAndLockScreenTest.noServiceAlertWorksOnTheLockScreenUnderDnd` ("No interrupted alert sound on the lock screen") | passes | fails |
| `DndAndLockScreenTest.noServiceAlertWorksUnderDndAlarmsAllowed` | passes | fails |
| `InterruptedAlertTest.noServiceVibrationRepeatsWithTheSound` ("No vibration for the interrupted alert") | passes | fails |
| `InterruptedAlertTest.noServiceAlertIsInsistentAndLoopsUntilCleared` ("The system did not start the alarm-stream sound") | passes | fails |

Evidence that the six API 36 failures are not the targetSdk bump: an experiment branch ran the
`feature/trip/platform` suite on the API 36 image with the test APK at targetSdk 35 and at 36
and got the same six failures both times; the same suite passes on API 34, the service-ring
tests (`ForegroundAlarmTest`, `AlarmRingTest`, `ErrandAlarmScreenTest`) pass on 34, 35 and 36,
and API 36's logcat shows `AudioHardening background playback would be muted` for the test
process. That is evidence about the emulator image or the OS, not proof that a phone is fine:
the no-service alert (a notification the system plays, posted by the boot or watchdog receiver)
is the R25 backup path, so Law 1 is not closed by these legs being informational.

The API 35 failure is probably the test host, not the screen: the content is a vertical scroll
above the pinned actions inside `windowInsetsPadding(safeDrawing)`, and from API 35 the test
activity's insets shrink the viewport so the headline or the long detail can sit below the fold
on the emulator. The test now scrolls to each line before asserting (same commit as this entry);
if it still fails on 35, the screen layout is at fault and is fixed in code.
Result (run 49497100434, c001d3a): the test passes on API 35 and API 36 after the scroll, so the Compose test was the host's
insets and is closed; five tests remain failing on API 36 only (the DND, lock-screen and no-service alert
ones above); API 35 shows no failing test.

Exit rule. The API 35 and 36 legs become gating again (remove `continue-on-error`) when either
(a) all of the above pass in CI, or (b) the failing behaviours are proven fine on a physical
Android 15 and Android 16 phone by the QA-PLAN section 15 checks and the cause in the image is
recorded as a KC. Until then those three device checks are release-blocking
(`docs/release/RELEASE-CHECKLIST.md` section 2). Close as `code-fixed` for (a), `spec-updated`
or `accepted` with the KC for (b). Due 2027-01-15.

Result of slice D1 (EVD-099, KC-275 to KC-278): exit (a). Cause: forced notification grouping on the Android 16 image, not cooldown (KC-276) or AudioHardening (KC-277). `AlarmRingTest.theStalePromptDoesNotRing` leaves the prompt posted (`PhoneAlertAdapter.clearAll` does not cancel it), so every later second notification was grouped and silent; the alarm screen test failed through the same grouping (its full-screen intent). The code fix, `Notifications.clearOthers` in the R25 alert and the arrival alarm, is real-phone relevant (KC-278) and `InterruptedAlertTest.noServiceAlertRingsEvenWhenAStalePromptIsStillPosted` is its regression test. `continue-on-error` is removed from the emulator job. QA-PLAN 15 stays release-blocking for the owner's Android 16 phone (one added case: 15.2 with a stale prompt posted, and with the service alive but hung).

Ruling (owner proxy, ADR-0001, 2026-12-15; EVD-096, KC-270): **the interim is accepted, with
conditions; something stronger is required before further feature work.** API 34 still gates
every STD-TESTING rule 2 test, so no path lost its gate entirely. Informational legs plus
release-blocking device checks are acceptable for *release* under Law 1 and STD-TESTING. They
are not enough to carry on building features. The failing paths are the R25 backup alert (sound
and vibration both missing) and the lock-screen alarm screen. Android 16 is Play's target, every
new user's likely OS and the owner's own phone. The owner's report covers the service ring over
the lock screen, not the no-service alert. Conditions:

1. **Investigation slice D1 is the next code slice**, before any new feature slice (release-prep
   documents and the DIV-020 and DIV-024 code may proceed). It is time-boxed to one slice and
   ends with a KC naming the cause, the experiment that flips the result, and a fix.
   Starting hypotheses, in order:
   - *H1, cross-test notification cooldown (most likely for the four no-service failures).*
     Sound **and** vibration fail together, which an audio-only mechanism cannot explain, while
     the app's own `MediaPlayer` ring in the same test process passes on API 36. Android 15
     added notification cooldown ("polite notifications"), which lowers and then silences the
     sound and vibration of successive alerting notifications from one app. It may be on by
     default on the API 36 image. The suite posts `InterruptedNotifier` and other alerting
     notifications from one package within seconds. Run each failing test **alone** on a fresh
     API 36 emulator, then the class, then the suite. Read the setting
     (`adb shell settings list system | grep -i cooldown`; the key is expected to be
     `notification_cooldown_enabled`, to verify on the image), set it off in `@Before` and
     restore it in `@After`, and re-run. Also check `dumpsys notification` for the record's
     attenuation. If confirmed, the test fix closes the CI half. The product question is then
     whether cooldown exempts `CATEGORY_ALARM`, `USAGE_ALARM` or DND-bypassing channels. If not, an
     R25 alert that follows another Kairos alerting notification within the window (the PROMPT
     channel's stale-trip prompt, the watchdog re-raising the interrupted alert) could ring
     quietly on an Android 16 phone. That gets a device check and, if real, a code change.
   - *H2, `AudioHardening`.* The logcat line ("background playback would be muted", for the
     test process) is probably a red herring. "Would be" is the enforcer's log-only mode, the
     same process's `AlarmSound` ring passes, and the insistent notification's sound is played
     by the system's ringtone player, not by the app. Confirm from `dumpsys audio` during a
     failing run: the player's uid, and whether the line's timestamps match the failing tests or
     passing ones. If the system attributes the notification sound to the posting uid and mutes
     uids without a foreground state, that is a real Android 16 Law 1 defect: the R25 alert is
     posted by a receiver with no foreground service. Then stop and escalate.
   - *H3, lock-screen alarm screen (`serviceRingWorksOnTheLockScreen`; the FSI part of
     `noServiceAlertWorksOnTheLockScreenUnderDnd`).* The sound passes and `AlarmActivity` never
     reaches RESUMED. Log `NotificationManager.canUseFullScreenIntent()` in `setUp` after the
     `appops` grant, which may not take on 36. On failure dump `dumpsys activity activities`
     (does `AlarmActivity` exist, and in what state), `dumpsys power` (wakefulness after
     `KEYCODE_SLEEP`) and the keyguard state. The prior is the harness, because the owner's
     Android 16 alarms have shown over the lock screen in real use.
2. **QA-PLAN 15.2 is corrected.** It killed the app with Force stop, which cancels the watchdog
   and is the known silent limit (8.11), so it could never pass. It now uses a restart with DND
   on, or the 8.3 method.
3. **Exit rule (replaces the one above).** The legs gate again (remove `continue-on-error`) and
   the row closes `code-fixed` when either (a) all five pass in CI after a test or code fix, or
   (b) the cause is recorded as a KC at confidence 85 or higher from an experiment that flips
   the result, the test is skipped **only** on the named image by an explicit, commented filter
   citing that KC, every other test gates on 35 and 36, and QA-PLAN section 15 passes on a real
   Android 16 phone (and Android 15 if available). "accepted" is not a status value. Section 15
   stays release-blocking either way. Due 2027-01-15.

Slice C2 note (2026-12-15, EVD-098, KC-273, KC-274; run 49526043289): the four
AlarmScreenSemanticsTest failures on API 35 were titles below the fold, fixed by scrolling to
them first (the screen is not clipped). The location:data instrumentation crash on API 35 and 36
was a missing AndroidJUnitRunner, now set. Status and exit rule are unchanged; the API 36 failures
left are the DndAndLockScreenTest and InterruptedAlertTest ones.

#### DIV-024

Opened by the owner-proxy ruling on DIV-021 and DIV-022 (2026-12-15, KC-269). Code work for an
implementer; the specs are Frozen (FEAT-LOCAL-ERASURE v1.1.0, FEAT-LOCATION-CONSENT v1.2.0).
Items 1 to 3 block release.

1. **Secure deletion** (FEAT-LOCAL-ERASURE §3). In a `RoomDatabase.Callback.onOpen` for
   `trip.db` and `location.db`, run `PRAGMA secure_delete = ON`. Erasure deletes on the writer
   connection, so freed pages are zeroed. After the deletes, `PRAGMA wal_checkpoint(TRUNCATE)`
   and read its result row. If `busy` is not 0, retry up to 3 times, 200 ms apart, and if it
   never completes the part returns false (not confirmed). `VACUUM` stays best effort, and its
   failure is logged by part name only (Law 5). Test (emulator): erase an ended trip whose note
   holds a unique marker string, then assert the marker's bytes are in neither `trip.db` nor
   `trip.db-wal`.
2. **No backup or device transfer** (Laws 5, 6). Add
   `android:dataExtractionRules="@xml/data_extraction_rules"`. Its `<cloud-backup>` and
   `<device-transfer>` each exclude every domain (`root`, `file`, `database`, `sharedpref`,
   `external`, `device_root`, `device_file`, `device_database`, `device_sharedpref`). Keep
   `allowBackup="false"` and add `android:fullBackupContent="false"` for API 30 and below. Add a
   CI check on the merged manifest, beside the Law 3 check. Then the privacy policy (§2, "cloud
   backup") says "cloud backup or transfer to a new phone", and the page is regenerated.
3. **`AppErasureTest`** (`app/src/androidTest`; FEAT-LOCAL-ERASURE §9). Seed every part: an
   ended trip with a note, the summary, an unarmed boot record, a key in each of the three
   DataStores, a consent record, `last_crash.txt`, a file in `cacheDir` and `externalCacheDir`,
   and the bootstrap last-known-good. Run `AppErasure.start(ALL_DATA).await()` and assert `Done`,
   every part empty and no `erasure_pending`. Armed variant: an active trip row, or an armed
   boot record. Assert `Blocked`, every seed intact and no `erasure_pending`. Pending variant:
   write `erasure_pending` = `ALL_DATA`, call `resumeWhenUnlocked` on the unlocked emulator and
   assert it finishes.
4. **After-unlock resume, testable.** Give `resumeWhenUnlocked` an `isUnlocked: () -> Boolean`
   and a registration function, defaulting to the real ones. Test that while locked nothing runs
   until the receiver fires, that it then runs once and unregisters, and that an unlocked start
   runs at once.
5. **Retry when the trip ends.** A request left `Blocked` at start is resumed when the trip ends
   (`TripService.active` turns false and no armed record is left), not only at the next cold
   start. JVM test with the fakes in `LocalErasureTest`.
6. **`DisclosureVersion` KDoc** (`feature/location/api/LocationPorts.kt`): per
   FEAT-LOCATION-CONSENT v1.2.0, earlier consents cover alarms, locate-me and (from v2) routes
   and guidance. Parking and reveal will need the version that adds their lines, and the reveal
   gate's `disclosureListsExploration` must come from `inForceVersion` at least that version.
   Comment only; no behaviour exists yet.

Closes `code-fixed` when items 1 to 6 are in CI and the
erasure device checks in RELEASE-CHECKLIST section 6 pass.

Result (2026-12-15, EVD-097, KC-271, KC-272; CI run 49520081366): items 1 to 6 are in CI and
green on the gating jobs. Item 1: `SecureDelete` (`secure_delete = ON` in a Room `onOpen`
callback for trip.db and location.db; `wal_checkpoint(TRUNCATE)` checked on `busy`, 3 tries 200
ms apart, "not confirmed" otherwise; VACUUM best effort, part name only in the log); marker test
in `TripErasureTest`. Item 2: `data_extraction_rules.xml`, `fullBackupContent="false"`,
`tools/check_backup_manifest.py` on the merged release manifest, privacy policy and page
updated; the device-transfer behaviour is confirmed in KC-271. Item 3: `AppErasureTest`
(MAP_CACHE is not seeded: it needs the map engine). Item 4: `ErasureResume.whenUnlocked` with
injected unlock check and registration (`ErasureResumeTest`). Item 5: `ErasureResume.whenTripEnds`
on `TripService.active`, resuming through `LocalErasure.resume`, which still refuses while a
trip is armed. Item 6: KDoc corrected. The row's last clause stays open as a release step: the
erasure device checks in RELEASE-CHECKLIST section 6 are the owner's, on a real phone.

#### DIV-025

Opened by the owner-proxy review of UI increment 2 (2026-12-15, EVD-101, KC-281). UX-15 is approved
with conditions. Items 2 to 4 block release. Items 1, 5 and 6 are due by the row's date.

1. **Content editing mid-trip.** The sheet edits distances only. Give each alarm row the same
   name, tone and vibration controls as the arm form, with the tone validation of
   FEAT-ALARM-CUSTOMISATION §3. An added alarm starts from Settings' defaults, as now. The
   session's `AlarmEdit` already carries `content`, but the intent drops it, so carry it. This is
   a gap in the build, not a spec change: the proxy does not narrow the Frozen criterion.
2. **The outcome belongs to the service.** Give each save a request id. The service records
   `lastAlarmEdit = (requestId, accepted | refused, stopIds)` in `TripService.status` and keeps it
   until the next edit. The app shows "Alarms not changed" from that field, so the dialog
   survives an activity recreation, and a process death leaves R25 and the restored old alarms as
   the signal. A refused edit with the app in the background also posts a PROMPT-channel
   notification, "Alarm changes not saved". D1's `clearOthers` may clear that notice when an
   arrival rings. That is acceptable, because the ringing alarm is the louder signal.
3. **No false failure.** With item 2, the armed-set comparison goes. Until then, a sent alarm that
   is RINGING or SNOOZED counts as landed.
4. **One save, one decision.** Send every changed stop in one intent. `TripSession` applies the
   whole list or none of it, as it does for one stop. Alternatively, the dialog names the stops
   that were not saved and says the others were.
5. **A stale sheet.** Key the sheet's state on the trip's armed ids. When they change while the
   sheet is open, say "This trip changed. Check the alarms and save again." and reload, keeping
   the user's distance changes for alarms that are still armed. Hide "Edit alarms" when no stop
   has an armed alarm.
6. **Tests.** Add a `TripStore` round trip in which a removed alarm does not come back, and a
   service test of `ACTION_EDIT_ALARMS` that covers accepted, refused and malformed intents.

Closes `code-fixed` when items 1 to 6 are in CI and QA-PLAN 16.1 to 16.3 pass on the owner's phone.

**Status 2026-12-15 (EVD-102, KC-293).** Items 2, 3, 4, 5 and 6 are built and in CI (the service's
`lastAlarmEdit`, one intent per save applied all or none, the armed-set comparison removed, the stale
sheet reload with `EditCarry`, "Edit alarms" hidden with nothing armed, `AlarmEditRequestTest`). The
row stays `open` for **item 1 only** (editing name, tone and vibration mid-trip), due 2027-03-31; it
is no longer release-blocking. QA-PLAN 16.1 to 16.3 still need the owner's phone.

#### DIV-026

Opened by the owner-proxy review of UI increment 2 (2026-12-15, EVD-101, KC-282). The proxy
pre-approves this patch, so the implementer drafts it and the code in one change:
**FEAT-ARRIVAL-ALARM v1.2.1** §3 pre-flight reads "alarm volume 0, or below a quarter of the
alarm stream's maximum: **degrade with a warning**, because vibration and visual still fire (Law
14)". The volume never blocks. Code changes:

1. `PreflightInput` carries the alarm volume and its maximum, not a boolean. `Preflight` warns
   when `volume * 4 < max`. The wording at 0 stays "Muted"; above 0 it reads "Alarm volume is
   low. You may not hear the alarm. Vibration and the screen will still wake you."
2. Settings › Alarm readiness shows the same warning, with Fix (sound settings).
3. JVM tests at 0, 1/16, 3/16, 4/16 and the maximum.

Not built, and decided: raising the alarm stream while an alarm rings, and restoring it afterwards,
changes a device setting the user chose. **The owner declined it on 2026-12-15 (EVD-102, KC-290):
Kairos never changes the user's alarm volume, and the low-volume warning is the whole response.** Closes `both` when the spec patch is
Frozen, the code is in CI, and the owner's phone at 1/16 shows the warning in readiness and on
Start trip.

**Closed 2026-12-15 (EVD-102, KC-293):** FEAT-ARRIVAL-ALARM v1.2.1 is Frozen (proxy pre-approved), the
code and its boundary tests are in CI. The owner's check of QA-PLAN 16.11 on the phone remains.

#### DIV-027

Opened by the owner-proxy review of UI increment 2 (2026-12-15, EVD-101, KC-283, KC-284).

1. `LocationStates.of` takes the consent: no consent in force after the user was asked (declined
   or withdrawn) is `NO_PERMISSION`. The chip reads "Location off · Enable" and runs the
   disclosure, then the permission flow. A first-time user who was never asked stays `OK`, with no
   nagging.
2. The locate-me FAB shows `location_disabled` in that state again. The 68b9c0d change dropped
   `declined`.
3. Readiness: with no consent in force, the location row reads "Location: Not agreed. Alarms need
   location." as a warning. Fix returns to the map and starts the disclosure. It never opens a
   system permission screen before the disclosure.
4. The approximate chip gets "Not now", which hides it until the access changes. Store this in
   the UI settings, not in the consent record.
5. Tests: `MapStatesTest` cases for permission granted with consent declined, and for consent
   withdrawn; and a readiness case for consent not in force.

**Closed 2026-12-15 (EVD-102, KC-293):** items 1 to 5 are in CI. The owner's check of QA-PLAN 16.4(e) remains.

Closes `code-fixed` when items 1 to 5 are in CI and QA-PLAN 16.4 passes, including (e): decline
the disclosure with the Android permission already granted, and the chip shows.

#### DIV-028

Opened by the release 1.0.0 QA bug bash (2026-12-16, EVD-104). Items and their fixes:

1. **Arm form default (R22).** `RadiusPolicy.initialFor` gives the mode's band floor with no fix
   (0.2 km with no mode chosen), never 10 km. The form keeps a "touched" flag for the first alarm:
   untouched, it follows the suggestion when the distance or mode changes; touched (typed, slider,
   removed), it never moves. Tests: `PoliciesTest`, `CommuteModeSemanticsTest`.
2. **R4 for an errand.** The check stays per alarm and per stop (FEAT-ARRIVAL-ALARM §3, FEAT-ERRAND-TRIP
   §3); only the asking is merged. `ArmFlow` collects every stop already inside a radius and
   `InsideDialog` shows them once, with one "Arm anyway" (each listed stop's inside alarms become
   PENDING_ARRIVAL, DIV-009) or one "Change distance". One stop reads as before. Test:
   `ErrandPlanSemanticsTest`. If the owner proxy rules that each stop must be confirmed on its own,
   revert to the queue (the previous behaviour is in git history).
3. **Suggest order.** Cause: the gateway's trip call optimised a closed loop and dropped the
   closing leg (KC-296), so the open path could be longer than the user's order; the straight-line
   fallback could do the same. Fixes: (a) gateway uses `roundtrip=false&destination=any` when no
   stop is fixed last (REDEPLOY NEEDED); (b) the client keeps the user's order, labelled "Your order is
   already the shortest by road" (or "..., your order is already the shortest" for the straight-line
   fallback), unless the suggestion is shorter: by road when the current order's line is in the
   memo (the plan draws it, so no extra request), else by straight line; a fixed last stop that
   is not already last is not guarded. Tests: `MultiRoutingTest`, `MultiRouteTest`. Not reproduced:
   the reported 2 to 5 km legs between pins a few hundred metres apart; the gateway's foot legs
   for such pins are 490 to 922 m, so that part may be a car-profile run or far-off origin, and is
   not explained by this change.
4. **Stale origin.** `PathOrigin` re-anchors when the fix is more than 150 m from the held origin
   (RouteMemo's tolerance; the client budget still bounds requests); a preview drawn from further
   back than that is dropped (`RouteRunner.movedTo`); with a fix already taken, the fix is refreshed
   every 15 s while a pin or the arm form is open, the app is on screen and no trip is running, so the pin card's
   distance and the trip's start read the live position. No new prompt (Law 3).
5. **Search.** Client: the bias is the moved map's centre, else the held fix; the opening country view
   is no bias (`searchBias`). Gateway: a biased search asks Photon for 3x the limit (max 30), puts results
   within 100 km of the coarse bias first (Photon's order within each group) and cuts to the limit
   (REDEPLOY NEEDED). Rows of the same name and kind within 500 m collapse whatever their detail
   (`PlaceRows.dedupe`). Not done: a persisted last-known location as a bias before the first fix
   (Law 5 stores nothing the user did not choose); with neither a moved map nor a fix, search is unbiased.
6. **Copy.** "Then" is followed by the instruction with its first letter lowercased; the disclosure
   says "stays on this device" (UX-BRIEF §3.5 text updated; `DisclosureVersion` unchanged, no purpose changed).

Closes `code-fixed` when the items are in CI and the gateway is redeployed; the device checks remain.

**Owner-proxy ruling, 2026-12-16 (Opus 5.5 owner proxy under ADR-0001; EVD-106, KC-303, KC-304).**

- **(a) Open path and never-longer guard: ratified**, as ADR-0012 v0.2.0 points 1 and 2,
  FEAT-ERRAND-TRIP v0.3.0, FEAT-ROUTE-PREVIEW v1.3.0 and FEAT-PROVIDER-GATEWAY v1.3.0. KC-196 is
  revised by KC-296 and KC-303: the FOSSGIS car, bike and foot servers all accept
  `source=first&roundtrip=false&destination=any`. The guard is correct; the label is not (R2).
- **(b) One R4 dialog: ratified**, as FEAT-ARRIVAL-ALARM v1.2.2, FEAT-ERRAND-TRIP v0.3.0 and
  ADR-0011 v0.1.1 (the check stays per alarm, per stop; the asking is once per arming). R4
  requires the dialog to show the arrival distance, so the merged dialog needs R3.
- **(c) Search: ratified** as FEAT-PLACE-SEARCH v1.3.0 and FEAT-PROVIDER-GATEWAY v1.3.0, with R4.
  The 3x over-fetch (at most 30) is still one Photon request per search, under the same per-client
  cap and gateway pacing, so Photon's fair-use terms (KC-090) and DOM-GATEWAY Invariant 1 are met.
  ADR-0012's request budget covers `/v1/route/multi`, not search, so it is not touched. The bias
  rule (moved map, else the held fix, else none; nothing persisted) meets Laws 3 and 5.
- **Bug 7 (item 4): ratified for the time before a trip; one change ordered (R1).** The 15 s
  refresh runs only on screen, with no trip, with a fix already held; it asks the device, not the
  gateway, and stores nothing (Laws 3 and 5 met). The stale single-destination preview is dropped,
  not re-requested. But `rememberErrandPath` also draws the running trip's line, so the 150 m
  re-anchor sends the live position to `/v1/route/multi` about every 150 m of travel during a trip
  (every 9 s by car, held only by the 5/min budget). That is the polling ADR-0012 point 2 forbids,
  and it puts trip-time positions on the gateway outside guidance (ADR-0013 point 7).
- **Item 1 (arm form default) and item 6 (copy): accepted** as within R22 and the UX-BRIEF; item 1
  is written into FEAT-ARRIVAL-ALARM v1.2.2.

**Code changes ordered (each with a test):**

- **R1.** `PathOrigin.of` re-anchors after 150 m only when no trip is running: pass
  `reanchor = !tripActive` (or equivalent) from `rememberErrandPath`. During a trip the origin is
  held as before and moves only when the stops, the mode or the consent change. JVM test: with
  `reanchor = false`, a fix 300 m away returns the held origin; with `true`, it returns the fix.
- **R2.** `GatewayRouting.KEPT_ORDER_LABEL` = "No shorter order found by road";
  `StraightLineOrder.KEPT_SUFFIX` = "no shorter order found" (giving "<cause label>: no shorter
  order found"). Visible and TalkBack text the same. Update `MultiRoutingTest` and `MultiRouteTest`.
- **R3.** `InsideDialog` with two or more stops: one line per stop, "Stop N · <name>: within
  <withinM>, rings at about <ArrivalPolicy.forRadii(mode, radiiM)>", then "Change the distance, or
  arm anyway. Each stop will then ring at the distance shown." Drop the single shared `arrival`
  value for that case; the one-stop text is unchanged. Extend `ErrandPlanSemanticsTest` with two
  stops of different radii.
- **R4.** Gateway `localFirst(places, bias, limit)`: when `far` is not empty, at most
  `limit - min(2, far.size)` near results are kept first, then far results in Photon's order fill
  the rest; if fewer far results exist than slots, near results fill the remainder; with no bias,
  unchanged. `ParsersTest`: 30 near results plus one far city with limit 8 returns 6 near, then the
  far city, then the next near (or the next far, if any); the existing ISKCON case still passes.

**Gateway redeploy:** allowed once R4 is merged and the gateway tests are green; the open-path trip
change may go with it. No new provider, no spend (Law 7).

**Closed, 2026-12-17 (KC-318, KC-319; EVD-112).** The gateway was redeployed as
`kairos-gateway:6a99f68`, built in CI run 49820149256 from the backend tree at 6a99f68, which holds R4
and the open-path trip change (77d8613); the backend has not changed since. The lead checked it over
HTTPS: `/health` returns 200; a 4-pin foot `/v1/route/multi` with optimise reorders to [3,0,2,1] at
2,814 m against 3,073 m for the given order; an ISKCON search biased to Mumbai lists the two Juhu
results first. The closing rule is met. Status `both`: the specs were patched with the 2026-12-16
ruling and the code is in CI and deployed. The device checks stay in QA-PLAN.

Closes `code-fixed` when R1 to R4 are in CI and the gateway is redeployed; the device checks of
items 1 to 5 (QA-PLAN) remain the owner's.

**Implemented 2026-12-16 (EVD-107, KC-306, KC-307; CI run 49824530087 green).** R1 to R4 are in
(R3 per stop; R4's formula and its worked example disagree, the formula was followed, KC-306). The
row stays `open` until the gateway is redeployed (not done by the implementer, per the order).

#### DIV-029

Opened by the release 1.0.0 QA bug bash, layout branch (2026-12-16, EVD-105, KC-298 to KC-302;
renumbered from DIV-040). The plan sheet opens half-height; portrait sheets and the home bottom
slot share a 560 dp cap, centred; the credit row lifts above a sheet that leaves 44 dp or more of
map, and nothing is lifted at full height.

**Owner-proxy ruling, 2026-12-16 (Opus 5.5 owner proxy under ADR-0001; EVD-106, KC-305).**

- **Citation corrected.** No Frozen spec says the plan is full height: "Each is a full-height
  modal sheet like the arm form" is the KDoc of `ErrandSheets` in `ErrandFlow.kt`. The bug report's
  "Law 11" is R11 (attribution always visible, under Law 10) with STD-SKINS rule 4; Law 11 is about
  identity.
- **Half-height plan: ratified** (FEAT-ERRAND-TRIP v0.3.0; UX-BRIEF §3.5 amendment item 2). It
  matches the arm form (UX-19) and keeps the map and its credit in view.
- **560 dp portrait cap, centred: ratified** (UX-BRIEF §3.5 amendment item 1). The brief left
  portrait width open; one width on a tablet is better than the 640 dp default.
- **Credit at full height: not sufficient as built.** A full-height sheet stops 24 dp below the
  status bar (§3.5), so a strip of map still shows with no credit, and the brief says the credit
  is never left underneath a sheet. Ordered:
  - **L1.** While `SheetCover` reports less than 44 dp of map above a sheet, the sheet's handle row
    shows a "© OpenStreetMap" text button at the start edge (labelSmall, onSurfaceVariant, 48 dp
    target, TalkBack "Map credits") that opens the same attribution dialog as the map's pill. It
    hides again once the map's credit row is lifted. Applies to the arm form, the stop editor and
    the errand plan. Compose test: at full height the button is shown and opens the dialog; at half
    height it is absent and the map's pill is above the sheet.
  - **L2.** Correct the `ErrandSheets` KDoc in `ErrandFlow.kt` to say the sheets open half-height
    and expand.

Closes `code-fixed` when L1 and L2 are in CI; the tablet and phone screenshots of the full-height
sheet with the credit are the owner's device check.

**Implemented 2026-12-16 (EVD-107, KC-306, KC-307; CI run 49824530087 green).** L1 (the credit
button in the sheet handle row, driven by `SheetCover.creditLifted`) and L2 (the `ErrandSheets`
KDoc) are in. Status `code-fixed`; the tablet and phone screenshots remain the owner's device check.
#### DIV-030

Found in the store-screenshot bug bash (bug 1, High). Numbered from DIV-030 and KC-308 because
parallel agents add entries; the lead renumbers on merge.

**Evidence and part (a), the trigger (KC-308).** The reporter's logs are not on the build VM, so
the cause rests on matching the signature. Start guidance turns on follow mode: every fix sends
`CameraRequest.Follow` (`GuidanceUi.kt`), which rotates the map to the heading, tilts to 55 degrees
on a 3D skin (`KairosMap.kt`, `TILT_3D`), zooms to 16 and pads the viewport, while symbol layers
(labels, stop markers, "You") and the route line are redrawn each frame. The crash is a null
dereference in the emulator's guest GL encoder (`libGLESv2_enc.so`, `GL2Encoder::s_glDrawElements`:
gfxstream's buffer lookup returns null and the encoder reads it unchecked). It is a known upstream
emulator problem, not a Kairos draw call that is wrong in itself:
- maplibre-native#2905 (open): same frame, affected 11.5.0, 11.6.1 and 11.8.0; triggered by a
  moving or rotating camera with symbol layers visible (the report that "removing all symbols
  stopped the crash"; "rotating with symbols on screen"); also seen once on a Galaxy A23.
- maplibre-native#2592: same crash in the drawable renderer introduced in 11.0.
- Upstream added an emulator (Goldfish) workaround in 11.8.4 (maplibre-native#3310). The Detour
  app bisected 11.8.0 crash, 11.8.3 crash, 11.8.4 and 11.8.8 survive on a GPS replay with the map
  following (Detour-app/Detour PR 618). Its caveats apply: one run per version, 60-second windows.
Confidence: about 75 percent that this is the same bug and that 11.8.8 removes the emulator crash;
the follow-mode trigger fits the rotation-plus-symbols pattern but cannot be confirmed without the
trace. The Nothing A142 not crashing fits an emulator-only encoder fault, though #2905 shows the
class is not strictly emulator-only.
**Change:** `maplibre` 11.8.0 to 11.8.8 (a patch bump in the same 11.8 line; no API change used by
Kairos), plus the three places that print the version (Settings licences, DATA-SAFETY).
No camera or layer change: nothing in follow mode is wrong, and flattening it would degrade
real devices. Verify by repeating the reporter's steps on the Pixel_8 emulator (host and software
GPU) for several minutes of fixes, and on a real device; the CI debug build is the compiler.
If it still crashes on 11.8.8, the next steps are 11.13.x (needs a regression check of the skins)
or detecting an emulator and not tilting or rotating there (a dev-only measure).

**Part (b), the safety issue (needs the owner proxy's ruling).** Today: one process holds the
map, the UI and `TripService` (the manifest declares no `android:process`). A native fault anywhere
(here the render thread) kills the service and the heartbeat. Recovery today is passive:
`START_NOT_STICKY`, the DP `TripBootRecord` stays armed, `WatchdogReceiver` (inexact, every 9 min)
sees a heartbeat older than 5 minutes and raises R25 "Trip alarm interrupted"; resuming needs the
user in the foreground (FEAT-ARRIVAL-ALARM, R5). So the Law 1 alert exists but the armed alarm is
off for up to about 14 minutes, which for a walker can be the whole trip.

Options:
1. **Own process for `TripService`** (`android:process=":trip"`). A map or UI crash then no longer
   stops the heartbeat, location or alarm. Costs: `Application.onCreate` and Hilt run once per
   process, so the graph and `KairosApplication` (`CrashGuard`, `AppErasure`) run twice; Room
   `trip.db` needs `enableMultiInstanceInvalidation` and exactly one writer (the service) with the
   UI observing; DataStore (the settings, UI and DP boot-record stores) must not be opened by two
   processes (it throws), so everything the service writes needs a single owner or a move to a
   ContentProvider or bound-service API; the in-memory `TripService.active` and `status` flows
   and the EventBus no longer reach the UI, so they become a bound service (Messenger or AIDL)
   or a DB-backed state the UI observes; the DIV-020 guidance relay (a process-scope coroutine in
   `app/` collecting trip-scope fixes) moves or splits: the service must forward fixes to the UI
   process, or guidance (UI-side, voice, banner) subscribes through the same binder; the
   androidTest harness and the Hilt test rules assume one process, so the instrumented safety
   tests need a second-process variant (STD-TESTING rule 2). It is the strongest isolation and
   also isolates an OOM or a Compose crash. It is the most invasive change, a regression risk to
   the safety path, and it changes ARCH-SYSTEM section 3 ("in-process event bus").
2. **Faster passive detection, no restructure.** Shorten the heartbeat to a stale threshold of
   about 90 seconds and add an `AlarmManager` allow-while-idle alarm at about 2 minutes while
   armed, so R25 rings in a bounded 2 to 3 minutes. Cheap, no process change, but the alarm is
   still off in that window, battery cost rises, and Doze can stretch inexact alarms (an exact
   alarm needs the permission the project avoided).
3. **Automatic restart of the service.** `START_STICKY` or a relaunch from the watchdog: from
   Android 12 a foreground service cannot start from the background, with exemptions that do not
   fit here. A location FGS also needs the "while in use" access that a dead process may no
   longer hold in the background, and Android 14+ and 16 tighten FGS type and timeout rules.
   R5 and FEAT-ARRIVAL-ALARM say there is no automatic restart and resuming takes a foreground
   user action. Not viable without a spec change, and it may be impossible under the platform
   rules; not recommended.
4. **Keep the map crash-proof instead.** The recommended root fix is part (a). Beyond it, run
   the map's heavy parts so a native crash is rarer (the 11.8.8 bump), and add telemetry-free
   crash reporting through the existing `CrashGuard` (it cannot see native crashes; a
   `ApplicationExitInfo` read on next start would record `REASON_CRASH_NATIVE`).

**Recommendation:** ship part (a) now. Take option 2 together with `ApplicationExitInfo`
logging as the interim (small, within Law 1, no spec change beyond the R25 bound in
FEAT-ARRIVAL-ALARM and ADR-0005's thresholds, which S3 said are provisional). Put option 1
to the owner proxy as a separate ADR and slice (a service-process spike with the Room and
DataStore ownership rules above, the DIV-020 relay redesign and a two-process instrumented
test) before release if the proxy judges Law 1's gap unacceptable; it is the only option that
keeps the alarm armed through a UI crash. Option 3 is rejected. No code for (b) is written.
Status: open until the proxy rules.

**Resolution (owner proxy, ADR-0001, 2026-12-16; EVD-108, KC-309): APPROVE the interim with
changes; process isolation REQUIRED, after the Play release, behind release gates.**

*Why the interim is not optional.* DISC-TECHNICAL-ARCHITECTURE's S3 acceptance criterion is a
detection delay of at most 10 minutes under Doze. Today's timing (5 min stale plus a 9 min
inexact watchdog, which may itself fire late) can exceed it, so this is a Law 1 defect against
the project's own bound, not only a slow path. The "9 min" in `SafetyTiming` is also out of date:
for apps targeting API 31 and higher, allow-while-idle alarms are limited by a quota of 72 per
hour in Doze and battery saver (AOSP `AlarmManagerService`, `DEFAULT_ALLOW_WHILE_IDLE_QUOTA`,
1-hour window); the once-per-9-minutes rule now applies only to apps targeting below API 31
(compat quota 7 per hour). Kairos targets 36, so a short watchdog is not quota-bound.

*(1) The interim, with changes to the proposal.* A 2-minute watchdog that always runs while a
trip is armed would wake the device about 30 times an hour for nothing, and a 90 s threshold read
alone would raise false R25 alerts whenever the heartbeat coroutine is held by CPU sleep (no
fixes in a tunnel or underground on a train), which is exactly when a rail user is relying on the
alarm. So:
- **Heartbeat 30 s** (was 60 s). The service still also writes one on every persisted session
  change.
- **The service pushes the watchdog forward.** Every heartbeat write re-sets the watchdog
  (`setAndAllowWhileIdle`, `ELAPSED_REALTIME_WAKEUP`, the same `PendingIntent`) to now + **90 s**.
  While the service lives the watchdog never fires, so the steady-state cost is one AlarmManager
  call per 30 s and no wake-ups. When the process dies, the last alarm set fires 90 to 158 s after
  the last heartbeat (an inexact alarm may be delivered up to 75% of its delay late when awake).
- **Two readings** (DISC-DATA-MODEL v1.5.3). With **no running trip service in the receiver's
  process** (the crash case: the receiver starts a fresh process), a heartbeat older than **90 s**
  is STALE. With the **service running**, it is STALE only past **5 min** (a wedged service; the
  old threshold, so that case is no worse than today). Missing, future and different-boot
  heartbeats stay STALE in both. If the reader cannot tell, it uses 90 s.
- **After firing:** if R25 was raised, reschedule at the 9-minute period, as today; otherwise
  reschedule at 90 s. STD-TESTING rule 2(e) still holds.
- **No exact alarms.** `SCHEDULE_EXACT_ALARM` is denied by default on fresh installs from
  Android 13, and Play limits `USE_EXACT_ALARM` to alarm-clock and calendar apps; neither is
  needed for this bound, and ADR-0005 already rejected both.
- **Bound (provisional until S3):** R25 within **3 minutes** of the last heartbeat with the device
  awake or in light Doze; within **10 minutes** in deep Doze or battery saver. A walker or a
  moving train is rarely in deep Doze (motion exits it).
- **Option 4 is approved as logging only.** On API 30+ the first start after unlock reads
  `ActivityManager.getHistoricalProcessExitReasons` entries newer than the last one recorded and
  logs reason, signal or status, time and whether a trip was armed (no coordinates, no tombstone,
  never uploaded: Laws 5 and 8, STD-OBSERVABILITY v1.0.1 rule 5). It changes no alert and no copy.
- **Option 3 stays rejected** (R5; the FGS background-start rules).

*(2) Process isolation (option 1): required, after the Play release, not before, unless a gate
trips.* It is the only option that keeps the alarm armed through a map or UI crash, and the
exposure is wider than this bug: any uncaught Kotlin exception in Compose or the map also takes
the service down. But it rewrites the safety path (two Hilt graphs, Room multi-instance
invalidation, DataStore single ownership, a binder or DB-backed status, the DIV-020 guidance
relay, a two-process instrumented harness) and changes ARCH-SYSTEM §3. Doing that just before the
first release is a larger risk to Law 1 than a 3-minute bound that still rings. Conditions:
- It is drafted as its own ADR (next free ADR number; it amends ARCH-SYSTEM §3) before the Play
  release (it is a Draft until the proxy approves it), and built as the first safety slice
  after the release. That ADR tracks option 1 from then on.
- **Release gates.** Option 1 moves before the release if any of these holds: (a) the reporter's
  steps still crash on the Pixel_8 emulator with MapLibre 11.8.8 (host and software GPU, several
  minutes of follow mode); (b) any process crash during an armed trip reproduces on a real
  device of the STD-TESTING rule 8 matrix; (c) the interim bound is not met on the real-device
  run (R25 later than 3 minutes awake or 10 minutes in deep Doze); (d) closed testing shows a
  crash rate in Play vitals for a build with a trip running that the lead judges material.
- Until then the gap is a recorded known bound, not a silent path: Law 1 holds.

*(3) Spec patches, written and Frozen with this ruling:* FEAT-ARRIVAL-ALARM v1.2.3 (R25 service
death bound, crash edge case), ADR-0005 v1.1.0 (DIV-030 amendment: watchdog pushed by the
heartbeat, verified platform limits), DISC-DATA-MODEL v1.5.3 (provisional thresholds, two
readings, SafetyLogEntry kind `exit`), STD-PERFORMANCE v1.1.1 (R25 latency row), STD-OBSERVABILITY
v1.0.1 (rule 5 process exits). ARCH-SYSTEM is unchanged until the isolation ADR.

*Authorised work (within the owner's bug-bash go-ahead):* the items in KC-309. Part (a), the
11.8.8 bump, is approved as is, subject to its own verification. Status: `both` (2026-12-16, EVD-109, KC-310):
the interim code and tests landed and ADR-0015 exists as a Draft. The isolation build itself and
the release gates remain open work under ADR-0015; the due date (2027-01-31) applies to it.

#### DIV-031

Found by the QA reporter on a foldable (bug 14, Critical). Numbered DIV-031, EVD-110 and KC-311 on.
The reporter's log and screenshot are not on the build VM, so the cause rests on the exception text
and the code.

**Cause of the crash (KC-311).** MapLibre's `Style` throws `IllegalStateException` ("Calling
getLayer when a newer style is loading") when an old `Style` is used after `setStyle` has begun a
newer one. Kairos held an old `Style` across frames in `PinDropAnimator` (`MapRings.kt`): its two
`ValueAnimator` update listeners call `style.getLayer(...)` every frame for 220 and 400 ms, and a
skin switch (`LaunchedEffect(styleJson)` in `KairosMap.kt`) neither stopped them nor checked the
style. An animator listener runs from the Choreographer, outside every `runCatching` in the file, so
the exception is uncaught and ends the process. A fold is the same race with more time: the activity
is recreated, the old map is stopped and destroyed while the animator still holds its style. Fix:
`StyleGate` generations (a switch starts a new generation; the animator checks it and
`style.isFullyLoaded` each frame and cancels itself), the animator is cancelled at the switch, at
ON_STOP and at ON_DESTROY, the load callback draws only if it is still the current generation, and
`drawOverlays` and `drawGrid` return when their style is not fully loaded. Overlays and the grid are
re-applied from the new style's own load callback, as before. This is inferred from the exception
text and the code, not from the log: confidence about 80 percent that the animator is the escaping
access (the other accesses are inside `runCatching`, which only reports).

**Why the trip was lost and nothing was offered (KC-312).** The trip service runs in the app
process, so the crash ended it (ADR-0015 is the isolation; `START_NOT_STICKY`, R5). The boot record
stays armed and the heartbeat watchdog survives a crash (it is an AlarmManager alarm, not process
state), so on this branch R25 rings within about 90 to 120 seconds of the last heartbeat; the
reporter's build had the 5-minute and 9-minute thresholds, which fits "no notification appeared"
within a short test. `CrashGuard` only wrote the report and passed the exception on: it neither
ended nor erased the trip. The resume path existed only in the R25 notification
(`AlarmActivity.EXTRA_RESUME` to `MainActivity`), so a user who reopened the app by its icon saw the
crash sheet and no offer. Fix: `CrashAlert.onProcessCrash` raises R25 from the crashing thread at
once and reschedules the watchdog; `ResumeOffer` and `ResumeOfferDialog` offer to resume on every
start when a trip record is armed and no service runs, before the crash sheet.

**Decision needed.** The immediate R25 at crash time and the launch offer go beyond FEAT-ARRIVAL-ALARM
v1.2.3 §3, which names the notification as the resume path. They are additions that make the alert
earlier and the resume reachable, never later or silent. Proposed: the owner proxy rules and the
feature spec records both (FEAT-ARRIVAL-ALARM v1.2.4). Status: `code-fixed`, spec change proposed.

**ADR-0015 release gate (b).** Not tripped. The owner confirmed (2026-12-17) that bug 14 was seen on a
foldable emulator and that no physical foldable is available; gate (b) needs a crash on a real device.
The cause is a Kairos UI-thread bug, now fixed. QA-PLAN 17.5 repeats the style-switch-then-fold
sequence on a real device (for example a phone with `adb shell wm size`). *Corrected by the owner proxy
(KC-316):* a real device is available now, the owner's Nothing A142 (Android 16, a STD-TESTING rule 8
device), so 17.5 runs on it before the Play release; it does not wait for a foldable. A crash there
trips gate (b).

**Owner-proxy ruling, 2026-12-17 (Opus 5.5 owner proxy under ADR-0001; EVD-111, KC-315 to KC-317).**

- **(a) Crash-time R25 (`CrashAlert.onProcessCrash`): ratified, with C1 and C2.** Checked for a dying
  process: it acts only when this process holds the trip service, so a crash loop at launch with no
  trip raises nothing. It reads only the device-protected `TripBootRecord` (direct boot is fine; the CE
  crash report is written after it and may fail before unlock without effect). DataStore reads on its
  own IO scope, so `runBlocking` on the main thread cannot deadlock and the 1 s timeout works. Every
  step is in `runCatching`. A posted notification outlives the process and the system plays it, so
  posting from the handler is sound. No double alert: R25 uses `InterruptedNotifier.ID`, the same as
  the watchdog's (one notification), and `Watchdog.schedule` re-sets the same `PendingIntent`, which
  replaces the pending 90 s alarm with the 9-minute repeat. Two faults: the stated bound is wrong
  (`raise` waits up to 1.7 s in `Notifications.clearOthers` after the 1 s read, so about 3 s; still
  under the 5 s input timeout, and the wait is what makes the alert audible on API 36, DIV-023, so it
  stays), and two threads crashing together run it twice (a second insistent post re-alerts).
- **(b) Launch offer ("Resume your trip?"): ratified, with C3 and C4.** R5 holds: only "Resume trip"
  starts the service, through the same `ACTION_RESUME` as the alert. F1 holds: `resume()` clears R25
  and `begin()` sets a fresh watchdog. Law 1 holds: the offer adds a path and removes none. UX: it
  comes before the crash sheet, names the trip and says its alarms are off; "Not now" leaving the
  trip interrupted, with R25 repeating and the offer back at the next start, is the safe side of
  Law 1 and is kept. Two faults: `finish()` sets the service inactive before its asynchronous
  `BootRecordStore.clear` lands, so returning to the map just after the last alarm is dismissed can
  offer to resume an ended trip, and Resume then finds nothing and says nothing; and `onCreate`
  honours `EXTRA_RESUME` on every creation of an activity whose launch intent carries it, so a
  recreation or a Recents relaunch resumes without a tap and `onStart` suppresses the offer.
- **Recorded as FEAT-ARRIVAL-ALARM v1.2.4 (Frozen):** §3 R25 (service death) and Resume, §7 edge case,
  revision note. No other spec changes: ADR-0015 and its gates stand (the interim stays the interim).
- **Bug 17:** confirmed as intended (KC-317). *Superseded (2026-12-17, KC-320, KC-321): the owner gave the trip as about 7.3 km, so 10 km was a defect; it does not reproduce on build 245 (2 km in Road and Rail), and tests pin it. Bug 17 is fixed on 245, to be confirmed by the reporter (QA-PLAN 16.15). KC-317 is marked superseded by KC-320.*

**Code changes ordered (each with a test):**

- **C1.** `CrashAlert.onProcessCrash` runs once per process: a private `AtomicBoolean` checked with
  `compareAndSet(false, true)` before anything else; a later call returns false and calls neither
  `readRecord` nor `raise` nor `Watchdog.schedule`. Test (in `CrashDuringTripTest` or a new
  instrumented test): two calls with a fake `raise`; it is called once. The flag must be resettable
  for tests only (`@VisibleForTesting internal fun resetForTest()`).
- **C2.** `CrashAlert` KDoc and the PR text state the real bound: "at most 1 s to read the record,
  plus up to 1.7 s for `Notifications.clearOthers`; about 3 s in all". No behaviour change.
- **C3.** The offer appears only when a resume would restore a trip: `ResumeOffer.shouldOffer(record,
  serviceRunning, resumable)` with `resumable` true when `TripStore.activeTrip` exists and
  `TripRecords.toStops(...)` has a stop with `isLive && hasActiveAlarm`, the same predicate as
  `TripService.restore()` (move it into one shared function in `feature/trip/platform` and call it from
  both). `InterruptedTrip.pending` returns the record only then. It changes nothing in the boot record
  or the watchdog. JVM test in `ResumeOfferTest`: armed record, no service, `resumable = false` gives no
  offer; `true` gives the offer.
- **C4.** `EXTRA_RESUME` is honoured only on a fresh launch: in `onCreate`, compute
  `resumeLaunch = savedInstanceState == null && intent.getBooleanExtra(EXTRA_RESUME, false) &&
  (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0`; send `ACTION_RESUME` only when it
  is true; in `onStart`, skip the offer check only on the first `onStart` after such a launch (clear the
  flag there). As a pure function (`ResumeLaunch.honour(hasExtra, restored, fromHistory)`) with a JVM
  truth-table test.

Status `spec-updated`; `both` when C1 to C4 are in CI (they are: run 49994969543, every job green, 2026-12-17; EVD-113, KC-325). QA-PLAN 17.5 on the owner's phone is still
required before the Play release.

#### DIV-032

Found by the QA reporter on a 10-inch tablet (bug 19). Evidence EVD-113 (KC-322).

**Owner-proxy ruling, 2026-12-17 (Opus 5.5 owner proxy under ADR-0001; EVD-114, KC-327).**

The cause is right: `following = tripActive` turned the follow camera on at the start, and the first
fix replaced the start `Fit` with `Center(You, minZoom 13)`. The fix (`holdStartFrame`) is not
ratified, for three reasons.

- **It breaks a Frozen spec.** While `holdStartFrame` holds, `following` is false and
  `guide.follow(...)` is never asked, so "Start guidance" right after the start (the usual order)
  shows the banner but the camera does not follow until locate-me is tapped. FEAT-TURN-BY-TURN v0.3.0
  §3 (Map) requires the guidance camera to follow; panning, not the start, pauses it.
- **The held frame goes stale for the user it is meant for.** A walker or a rail passenger glances at
  the phone and taps nothing. A fixed frame of the start point and the stop is right at the start
  and wrong later: a road or rail line that bends leaves the box, and near the stop the frame is still
  the whole trip, so the user never sees the approach.
- **Locate-me brings bug 19 back.** Tapping it gives `Center(You, 15)`, which loses the destination
  again on a tablet.

A follow-fit keeps the UX-BRIEF promise ("the map follows You") and fixes the bug: the camera frames
"You" and the next stop together and moves only when needed. KC-233 holds (any pan hands the camera
to the user). UX-BRIEF §3.5, §3.6 and UX-08 are amended. No Frozen spec changes: DOM-MAP's follow mode
is the guidance camera and stays so.

**Code changes ordered (each with a test):**

- **T1. Remove `holdStartFrame`.** The trip-start `LaunchedEffect` sets `following = tripActive` as
  before, for a started and a restored trip.
- **T2. Trip follow-fit as a pure function.** `TripCamera.request(you: LatLng, nextStop: LatLng?,
  guidance: CameraRequest?, force: Boolean): CameraRequest` in `app/` returns `guidance` when it is not
  null; else, with a next stop, `CameraRequest.Fit(listOf(you, nextStop), maxZoom = 16.0, onlyIfNeeded =
  !force)`; else `Center(you, minZoom = 13.0)`. The next stop is `activeTripPathStops(trip).firstOrNull()`,
  the stop the trip widget names. The fix collector calls it with `guide.follow(fix.position)` and
  `force = false`. The two trip-start sites (arm form and plan form) use the same `Fit` (You and the
  next stop, `settle = true`, `force = true`); with no fix they keep `Center(stop, 12.0)`. JVM test:
  guidance wins; with a stop it is a `Fit` of the two points with the cap; without one it is the
  `Center`; `force` clears `onlyIfNeeded`.
- **T3. `CameraRequest.Fit` gains `maxZoom: Double? = null` and `onlyIfNeeded: Boolean = false`.**
  In `fitPoints`, compute the target with `map.getCameraForLatLngBounds(bounds, padding)` (the same
  `FitPadding`); cap its zoom at `maxZoom` (same target point). With `onlyIfNeeded`, skip the move when
  every point projects inside the padded visible rectangle and the current zoom is at least the target
  zoom minus 1.0. Put the skip test in a pure function, `FitNeed.needed(allInside: Boolean,
  currentZoom: Double, targetZoom: Double): Boolean`, with a JVM table test (inside and close: skip;
  a point outside: move; frame more than one level too wide: move). Reduced motion jumps, as now.
- **T4. Locate-me during a trip.** When not following, it sets `following = true` and requests
  `TripCamera.request(you, nextStop, guide.follow(you), force = true)` in place of `Center(you, 15.0)`.
  Its labels stay "Follow my location" and "Stop following".
- **T5. "Start guidance" follows.** A `LaunchedEffect(guide.state.running)` in `MainActivity` sets
  `following = true` when guidance starts running during a trip, so the guidance camera takes over
  even after a pan. Stopping guidance leaves `following` as it is (the follow-fit returns on the next
  fix). Covered by a pure helper (`followAfterGuidance(running, tripActive, following)`) with a JVM
  test.

The framing on a tablet is checked on a device: QA-PLAN 16.13. **Implemented (EVD-115, KC-330):** T1 to T5
are in CI, run 50002476900 green (code at 40212a0). Status `both`.

#### DIV-033

Found from bug 21 (KC-324, EVD-113). The reporter's own no-mode and Rail runs are unknown, so bug 21
as filed stays unconfirmed (KC-324 is an assumption); this row is the Road boost finding.

**Cause.** `Gateway.search` returns `primary + fresh`, where `fresh` is the boost query's extras less
those that repeat a primary result. The nearby-first rule (`localFirst`, FEAT-PLACE-SEARCH v1.3.0)
orders only the primary answer. Photon's bias is weak, so a boost query for a word such as "cafe"
with an `osm_tag` filter for bus stops returns matching stops anywhere, and `ModeRanker` puts tier A
first, ahead of every local result of the unboosted query.

**Owner-proxy ruling, 2026-12-17 (Opus 5.5 owner proxy under ADR-0001; EVD-114, KC-328).** The boost
exists to lift the mode's places near the user, so the extras follow the primary answer's locality:
with a bias, when any primary result lies within 100 km of the coarse bias, extras beyond 100 km are
dropped; when none does, the user searched for somewhere far, and the extras stand (a Rail search for
a distant city keeps its stations). Without a bias nothing changes (DIV-028 (c)). Re-ranking the
extras by the nearby-first order would not help, because the client's tiers re-sort them; dropping is
the change that works. KC-213 (boost, not filter) and DOM-PLACES Invariant 4 hold: the unboosted
results are never removed, and the primary's two far slots still carry a distant match. Recorded as
FEAT-PROVIDER-GATEWAY v1.4.0 and FEAT-PLACE-SEARCH v1.4.0 (Frozen). No app change.

**Gateway change ordered:**

- **G1.** In `Providers.kt`, beside `localFirst`, add
  `internal fun nearbyExtras(primary: List<PlaceDto>, extras: List<PlaceDto>, bias: Point?): List<PlaceDto>`:
  with `bias == null`, or with no primary place within `LOCAL_RADIUS_M` of `bias`, it returns `extras`
  unchanged; otherwise it returns the extras within `LOCAL_RADIUS_M`, in their order. In
  `Gateway.search`, apply it to `fresh` (after the `samePlace` filter) with the coarse `bias`:
  `val fresh = nearbyExtras(o.value, (extra as? BoostOutcome.Applied)?.places.orEmpty().filter { e -> o.value.none { it.samePlace(e) } }, bias)`. `primaryCount` stays `o.value.size`; `boostApplied`
  stays `extra is BoostOutcome.Applied`; the boost cache is untouched. Tests in `BoostSearchTest`
  (fixtures, no network): a Berlin bias with Berlin primary results and extras in Berlin, the
  Netherlands and England returns only the Berlin extra; an all-far primary (Hamburg from a Berlin
  bias) keeps the far station extras; no bias keeps every extra; `primaryCount` and `boostApplied`
  are unchanged in each.
- **Deploy.** The gateway must be rebuilt and redeployed with G1 (a new `kairos-gateway` image), and
  checked over HTTPS as in EVD-112: "cafe" in Road biased to Berlin lists no extra beyond 100 km.
  Same providers and request count; zero spend (Law 7).

The device check is QA-PLAN 16.14. **G1 implemented (EVD-115, KC-331):** `nearbyExtras` and three
BoostSearchTest fixtures; the Gateway job ran and passed in run 50000659837 (commit 3a36c7e; later runs skip it
by path gating). Status stays `spec-updated`: only the redeploy and the HTTPS check remain (the lead does the
redeploy); then `both`.

**Closed 2026-12-17 (EVD-116, KC-332), status `both`:** the lead redeployed the gateway as
`kairos-gateway:3a36c7e` (artifact of run 50000659837) and checked it over HTTPS: "cafe" in Road biased
to Berlin lists every result within 48 km, with no extra beyond 100 km. The device check remains QA-PLAN 16.14.

#### DIV-034

Found 2026-12-17 (EVD-117, KC-335) while drafting FEAT-SKINNED-MAP v1.1.0. STD-ACCESSIBILITY rule 3
and STD-SKINS rule 6 (both Frozen) require one high-contrast skin; none of the four bundled skins is
one. The code is wrong, not the standard. Fix: the `high-contrast` skin of FEAT-SKINNED-MAP v1.1.0
section 10.5 (Slice 3 step 3c), reachable from the picker and from Settings › Map › Map style. Closes
`code-fixed` when it is in CI with the lint's contrast checks and passes the owner's art review.
Not release-blocking for Play internal testing; **blocks promotion to closed, open or production
tracks**. Due 2027-03-31.
