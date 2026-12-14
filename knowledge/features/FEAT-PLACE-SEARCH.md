---
id: FEAT-PLACE-SEARCH
title: "Kairos — Feature: Place Search (Online + Offline)"
version: 1.2.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-11-02
updated: 2026-12-14
milestone: M6
category: Features
priority: Medium
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-DATA-MODEL
  - ADR-0004
  - DOM-PLACES
  - FEAT-PROVIDER-GATEWAY
required_by: []
related_documents: []
related_domains:
  - DOM-PLACES
  - DOM-MAP
  - DOM-CODEX
  - DOM-OFFLINE
related_features: []
related_decisions:
  - ADR-0014
tags:
  - feature
risk: Medium
complexity: Medium
---

## Feature: Place Search (Online + Offline)

> **v1.2.0 is Frozen** (2026-12-14, EVD-080, EVD-083), after owner-proxy
> approval with edits P1–P3 (KC-241): the tier B table follows the tags
> Photon and the pack actually return (KC-238).
> **v1.1.0 was Frozen** (2026-12-10, EVD-062, ADR-0014,
> FEAT-COMMUTE-MODE), after owner-proxy approval with edits K1–K6 (KC-217).

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE`.
Lifecycle: **Frozen** v1.0.0 (2026-11-02, KC-166), after owner-proxy
rounds 1–2 (ADR-0001). Freezing does not start implementation (KC-107).

**Context.** Binds: CONST-CORE v1.0.0, ARCH-SYSTEM v1.1.0, ADR-0002..0009
v1.0.0, DISC-HIDDEN-BUSINESS-RULES v1.1.0 and DISC-DATA-MODEL v1.2.0;
its owning `DOM-PLACES` v1.0.0 and `DOM-MAP` v1.0.0, `DOM-CODEX` v1.0.0, `DOM-OFFLINE` v1.0.0. STD-* v1.0.0 (all Frozen).

**Tier:** **Medium.** *Tier rule (proxy ruling):* a feature "touches" a
High-tier spec only when it adds to or changes that spec or its
enforcement path. Using frozen, already-declared APIs does not count.

**Slice:** **3**, after FEAT-PROVIDER-GATEWAY.

### 1. Overview

Find destinations with typeahead online through the gateway, or from downloaded packs and the Codex offline.

### 2. Owning Domain

**Owning domain:** `DOM-PLACES`, exactly one.

**Cross-domain calls.** Each call matches the Allowed list of the domain
that initiates it. `app/` handoffs go through the composition root and
add no module dependency.

- DOM-PLACES consumes SkinChanged (DOM-MAP), CodexEntryChanged (DOM-CODEX) and the OfflinePack events (DOM-OFFLINE), all Allowed.
- DOM-PLACES → DOM-CODEX (Allowed): 'Mark as…'.
- **via app/**: 'Wake me' (→ TripApi.arm) and 'Route' (→ RoutingApi), passing a kernel LatLng plus label.
- **via app/**: the location bias (the viewport centre) is supplied by the caller and coarsened before it leaves the module.
- → DOM-GATEWAY over HTTP only.

### 3. Acceptance Criteria

- [ ] Typeahead is debounced (≥300 ms, ≥3 characters), with a coarsened bias, in POST bodies.
- [ ] Results use skin typography and show provider attribution (R11).
- [ ] Offline or throttled: results come from the pack index and the Codex.
- [ ] The place card offers 'Wake me', 'Mark as…' and 'Route' (handoffs via app/).
- [ ] *(v1.1.0)* **Mode boost** (ADR-0014). `app/` passes the commute mode as `SearchBoost`. The ranker sorts the merged results into tiers by OSM key and value:

  | Boost | Tier A | Tier B |
  | --- | --- | --- |
  | RAIL | railway=station, railway=halt, railway=tram_stop | *(v1.2.0)* railway=subway_entrance, railway=train_station_entrance, railway=platform, railway=stop, building=train_station |
  | ROAD | amenity=bus_station, highway=bus_stop | *(v1.2.0)* amenity=parking, amenity=fuel, amenity=taxi |
  | CYCLE | amenity=bicycle_rental, amenity=bicycle_parking | shop=bicycle, amenity=bicycle_repair_station |
  | WALK | results within 2 km straight-line of the **last fix already held** in the current in-use or trip scope; if none, the viewport centre. The ranker never requests a fix and never triggers the disclosure (Law 3; FEAT-LOCATION-CONSENT §3). | none |
  | NONE | none | none |

  Then everything else. Rules:
  - the order is stable within each tier: provider order first, then boost-query extras;
  - **never a filter:** the rules of DOM-PLACES Invariant 4 apply;
  - at most 10 rows are shown;
  - each boosted row carries a small mode icon, labelled for TalkBack ("Railway station").
  - *(v1.2.0)* no `public_transport=*` entry: Photon reports the railway,
    highway or amenity tag instead, and the pack's POI layer does not
    export the key (KC-238). railway=stop sits in tier B because its rows
    repeat the station (often several per station), so they never rank
    above it.
- [ ] *(v1.1.0)* **Online:** the gateway adds the boost query for RAIL, ROAD and CYCLE (FEAT-PROVIDER-GATEWAY v1.2.0; v1.2.1 cites the v1.2.0 tiers). If that query fails, the primary results are ranked alone.
- [ ] *(v1.1.0)* **Offline:** `places.db` stores osmKey and osmValue per entry, mapped at index time from the pack's POI class and subclass (for example railway/station → railway=station; bus/bus_stop → highway=bus_stop; KC-216). The same ranker runs. Codex entries are in no tier. *(v1.2.0)* entrance/subway_entrance → railway=subway_entrance and entrance/train_station_entrance → railway=train_station_entrance; railway=platform, railway=stop, building=train_station and amenity=bicycle_repair_station are not in the pack's POI layer, so they are boosted online only; taxi is not mapped, because its key is ambiguous (KC-238).
- [ ] *(v1.1.0)* **Tests (JVM, table-driven):**
  - per boost, the tier order on a fixed fixture;
  - stability within a tier;
  - the never-a-filter set equality and minimum-3 rule;
  - WALK distance tiering with a fake clock and position;
  - online and offline parity on the same fixture.

### 4. API Surface

- `PlacesApi.search`, `reverse`; *(v1.1.0)* with `SearchBoost`

### 5. Events

#### Publishes

- None.

#### Consumes

- SkinChanged, CodexEntryChanged, OfflinePackInstalled, OfflinePackRemoved

*(a subset of `DOM-PLACES`'s declared events)*

### 6. Data Changes

- `places.db`: offline index; *(v1.1.0)* plus osmKey and osmValue columns (migration)

### 7. Edge Cases & Validations

- A 429 from the gateway: degrade to offline results.
- *(v1.2.0)* **Stations mapped without a station tag** (for example
  Ahmedabad BRTS, which Photon returns as `highway=service` ways only;
  EVD-080): no table entry, because boosting `highway=service` would lift
  every service road. They still appear in their provider position, never
  filtered (DOM-PLACES Invariant 4). Revisit if a later check finds them
  tagged as stations or stops.

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-API | Yes | Rule 4. |
| STD-SECURITY | Yes | Rules 4 and 7. |
| STD-COMPLIANCE | Yes | Rules 3 and 6. |
| STD-SKINS | Yes | Rule 6 (result typography). |
| STD-PERFORMANCE | Yes | Typeahead p95. |
| STD-ACCESSIBILITY | Yes | Rules 2 and 5. |
| STD-TESTING | Yes |  |
| STD-CODE | Yes |  |
| STD-CICD | Yes |  |
| STD-DATABASE | Yes | Rule 1. |
| STD-OBSERVABILITY | No | Gateway-side. |

### 9. Definition of Done

- [ ] Criteria pass.
- [ ] FEAT-PROVIDER-GATEWAY is deployed.

### Architecture Review (2026-11-02)

Checked against the owning domain's Frozen spec: one owner; every cross-domain
call matches the initiator's Allowed list or goes through an `app/` handoff;
events and data stay within the domain; §8 cites the relevant Standards.
Result: passes (KC-166).

*Revision 1.0.1 (2026-11-02): app renamed from Etak to Kairos per ADR-0010 (identity text only, non-semantic).*

*Revision 1.1.0 (2026-12-10): commute-mode boost tiers, online and offline, with tests (EVD-062; ADR-0014). Approved by the owner proxy with edits K1–K6 and Frozen (KC-217).*

*Revision 1.2.0 (2026-12-14): tier-table correction from live Photon and pack evidence (EVD-080, KC-238). Rail tier B drops public_transport=station and public_transport=platform and adds railway=train_station_entrance, railway=platform, railway=stop and building=train_station; Road tier B drops public_transport=station; tier A, Cycle and Walk are unchanged. Adds the offline mapping note and the unboosted-station edge case (Ahmedabad BRTS). Approved by the owner proxy with edits P1 (building=train_station in Rail tier B), P2 (offline mapping note) and P3 (BRTS edge case), and Frozen (KC-241, EVD-083).*
