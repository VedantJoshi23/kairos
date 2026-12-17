---
id: FEAT-PROVIDER-GATEWAY
title: "Kairos — Feature: Provider Gateway"
version: 1.4.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-11-02
updated: 2026-12-17
milestone: M6
category: Features
priority: High
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-DATA-MODEL
  - ADR-0004
  - ADR-0007
  - ADR-0008
  - DOM-GATEWAY
  - STD-API
  - STD-SECURITY
required_by: []
related_documents: []
related_domains:
  - DOM-GATEWAY
related_features:
  - FEAT-ROUTE-PREVIEW
  - FEAT-TURN-BY-TURN
related_decisions:
  - ADR-0012
  - ADR-0013
tags:
  - feature
risk: High
complexity: Medium
---

## Feature: Provider Gateway

> **v1.4.0 is Frozen** (2026-12-17, DIV-033, KC-328): with a bias, boost-query
> extras beyond 100 km are dropped when the primary answer has a nearby result.
>
> **v1.3.0 was Frozen** (2026-12-16, DIV-028, KC-304): the open-path trip call and
> the nearby-first primary search.
>
> **v1.2.0 was Frozen** (2026-12-10, EVD-062, ADR-0014,
> FEAT-COMMUTE-MODE), after owner-proxy approval with edits K1–K6 (KC-217).

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE`.
Lifecycle: **Frozen** v1.0.0 (2026-11-02, KC-166), after owner-proxy
rounds 1–2 (ADR-0001). Freezing does not start implementation (KC-107).
**v1.1.0 is Frozen** (2026-12-10, EVD-058, ADR-0012, ADR-0013), after owner-proxy approval with edits C1–C7 (KC-200).

**Context.** Binds: CONST-CORE v1.0.0, ARCH-SYSTEM v1.1.0, ADR-0002..0009
v1.0.0, DISC-HIDDEN-BUSINESS-RULES v1.1.0 and DISC-DATA-MODEL v1.2.0;
its owning `DOM-GATEWAY` v1.0.0. STD-* v1.0.0 (all Frozen).

**Tier:** **High.** Security-bearing (Laws 5, 7, 10). *Tier rule (proxy ruling):* a feature "touches" a
High-tier spec only when it adds to or changes that spec or its
enforcement path. Using frozen, already-declared APIs does not count.

**Slice:** **3**, before any online search or route. It waits for the owner's M8 approval.

### 1. Overview

The backend anticorruption layer that every online geo call passes through. It enforces provider policy, coordinate privacy and abuse protection, and hosts ACRA ingest.

### 2. Owning Domain

**Owning domain:** `DOM-GATEWAY`, exactly one.

**Cross-domain calls.** Each call matches the Allowed list of the domain
that initiates it. `app/` handoffs go through the composition root and
add no module dependency.

- None initiated. Clients reach it over HTTP only.

### 3. Acceptance Criteria

- [ ] Aggregate rates never exceed each provider's limit: Nominatim and OSRM ≤1 request per second; Photon fair use. An identifying User-Agent is sent (R10).
- [ ] There is no client-side Nominatim autocomplete. Typeahead goes to Photon only.
- [ ] Coordinates are accepted **in POST bodies only**. Cache keys use coarsened coordinates. Nothing is stored linked to a client (Law 5).
- [ ] The API vhost's nginx access log omits query strings, and application logs contain no coordinates (STD-SECURITY 7). Tested.
- [ ] Responses carry provider attribution (R11).
- [ ] Per-client and global limits, plus nginx `limit_req`. Responses use 429 with Retry-After.
- [ ] Play Integrity on gateway sessions within its free quota (**flagged**). When the quota is exhausted, rate-limit-only.
- [ ] ACRA ingest `/v1/crash`: rate-limited; payloads with location fields are rejected; reports kept 90 days.
- [ ] Provider error rates are exported as metrics (STD-OBSERVABILITY 3).
- [ ] *(v1.1.0)* `POST /v1/route/multi` (ADR-0012): 1–10 stops plus origin. OSRM `trip` (optimise) or `route` (fixed order). *(v1.3.0)* Without a fixed last stop the trip call is an open path, `source=first&roundtrip=false&destination=any` (ADR-0012 v0.2.0, KC-303). It returns the order, per-leg distance and duration, the geometry and attribution. Per-client cap **6/min**. OSRM aggregate ≤1 request/s.
- [ ] *(v1.1.0)* `POST /v1/route/guidance` (ADR-0013): returns one normalised directions response with maneuvers, banner and voice text, from Valhalla (FOSSGIS, once KC-198 is verified) or the OSRM demo with gateway-generated English text. Per-client caps **4/min and 30/h**. The provider is swappable server-side.
- [ ] *(v1.2.0)* `POST /v1/search` takes `boost` (RAIL/ROAD/CYCLE/WALK/NONE). For RAIL, ROAD and CYCLE it runs the primary Photon query plus one `osm_tag` boost query (limit 5, tiers per FEAT-PLACE-SEARCH v1.2.0), both cached with coarsened keys and counted against the Photon aggregate. It returns OSM key and value per result. A boost-query failure returns the primary results with `boostApplied: false`. The boost query is sent only for a settled query (after the client debounce) of ≥ 3 characters, counts as part of the same client request against the per-client search cap, and the gateway **skips** it when Photon has returned 429 or 5xx in the last 60 s or its Photon queue is non-empty, returning `boostApplied: false`; the client then ranks primary results alone, with no user-facing error. Tested.
- [ ] *(v1.3.0)* With a bias, the primary `/v1/search` Photon query asks for 3× the client's `limit` (at most 30) and returns the results within 100 km of the coarse bias first, with the last min(2, count) places of the limit kept for results beyond 100 km, each group in Photon's order, cut to `limit` (FEAT-PLACE-SEARCH v1.3.0). Still one Photon request per search; the cache key and the per-client cap are unchanged. Without a bias nothing changes. Tested.
- [ ] *(v1.4.0)* **Nearby boost extras.** With a bias, after the extras that repeat a primary result are dropped: if any primary result (after the nearby-first order) lies within 100 km of the coarse bias, every boost-query extra beyond 100 km of it is dropped too; if none does (the user searched for somewhere far), the extras stand. Without a bias nothing changes. `primaryCount` is unchanged and `boostApplied` is still true when the boost query ran, even if every extra was dropped. The boost cache keeps Photon's answer as before; the rule applies when the response is built. Still at most one boost request per search; zero spend. Needs a gateway redeploy (FEAT-PLACE-SEARCH v1.4.0; DIV-033). Tested: nearby primary drops far extras and keeps near ones; an all-far primary keeps far extras; no bias keeps every extra.
- [ ] *(v1.1.0)* Neither endpoint accepts labels, notes, items or trip IDs. Unknown fields are rejected (Law 5).

### 4. API Surface

- `POST /v1/search`, `POST /v1/reverse`, `POST /v1/route`, `POST /v1/crash`
- *(v1.1.0)* `POST /v1/route/multi`, `POST /v1/route/guidance`

### 5. Events

#### Publishes

- None (HTTP only).

#### Consumes

- None.

*(a subset of `DOM-GATEWAY`'s declared events)*

### 6. Data Changes

- Short-TTL cache with coarsened keys; `crash_report`; `gateway_session` (no user identity, TTL ≤24 h)

### 7. Edge Cases & Validations

- Provider down or throttled: 503 or 429.
- Abuse burst: 429 plus limit_req.

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-API | Yes | Rules 1–6. |
| STD-SECURITY | Yes | Rules 6–8. |
| STD-OBSERVABILITY | Yes | Rules 2–4. |
| STD-TESTING | Yes | Rule 5. |
| STD-DATABASE | Yes | Rule 5. |
| STD-COMPLIANCE | Yes | Rule 3. |
| STD-CICD | Yes | Rules 1 and 5. |
| STD-CODE | Yes |  |
| STD-PERFORMANCE | Yes | Typeahead p95 ≤800 ms. |
| STD-ACCESSIBILITY | No | No UI. |
| STD-SKINS | No |  |

### 9. Definition of Done

- [ ] Criteria pass, including the log tests.
- [ ] The FOSSGIS Valhalla terms are researched (ADR-0004). *(v1.1.0)* This also gates the guidance provider choice (KC-198).
- [ ] Deployed after the owner's M8 approval.

### Architecture Review (2026-11-02)

Checked against the owning domain's Frozen spec: one owner; every cross-domain
call matches the initiator's Allowed list or goes through an `app/` handoff;
events and data stay within the domain; §8 cites the relevant Standards.
Result: passes (KC-166).

*Revision 1.0.1 (2026-11-02): app renamed from Etak to Kairos per ADR-0010 (identity text only, non-semantic).*

*Revision 1.1.0 (2026-12-10): adds the multi-stop and guidance endpoints (EVD-058; ADR-0012; ADR-0013). Zero spend: same providers as ADR-0004. A paid or self-hosted provider stays owner-reserved (Law 7). Approved by the owner proxy with edits C1–C7 and Frozen (KC-200).*

*Revision 1.2.0 (2026-12-10): search boost query (EVD-062; ADR-0014). Approved by the owner proxy with edits K1–K6 and Frozen (KC-217).*

*Revision 1.2.1 (2026-12-14): the boost query's tiers now cite FEAT-PLACE-SEARCH v1.2.0, whose corrected tier B drops the `public_transport` filters that match nothing (KC-238). No other change; approved by the owner proxy with that revision (KC-241).*

*Revision 1.3.0 (2026-12-16): the open-path trip call and the nearby-first primary search, from the release 1.0.0 bug bash (DIV-028). Same providers, same request count; zero spend. Needs a gateway redeploy. Approved by the owner proxy and Frozen (KC-304, EVD-106).*

*Revision 1.4.0 (2026-12-17): from the QA bug bash (bug 21, KC-324; DIV-033). With a bias and a nearby primary result, boost-query extras beyond 100 km of the coarse bias are dropped, so a far bus stop or station that matches the words can no longer be ranked into tier A above local results. Additions only (KC-213 holds: the unboosted results are never filtered, DOM-PLACES Invariant 4). Same providers, same request count; zero spend. Needs a gateway redeploy. Approved by the owner proxy and Frozen (KC-328, EVD-114).*
