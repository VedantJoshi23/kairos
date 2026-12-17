---
id: FEAT-PLACE-SEARCH
title: "Kairos — Feature: Place Search (Online + Offline)"
version: 1.4.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-11-02
updated: 2026-12-17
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

> **v1.4.0 is Frozen** (2026-12-17, DIV-033, KC-328): with a bias, boost-query
> extras far from it are dropped when the search found something nearby.
> **v1.3.0 was Frozen** (2026-12-16, DIV-028, KC-297, KC-304): the bias is the
> moved map or the held fix, the gateway puts nearby results first, and
> same-named places of one kind within 500 m show once.
> **v1.2.2 was Frozen** (2026-12-15, EVD-091), after owner-proxy approval
> (KC-254): during a trip the place card offers 'Add as stop N', not
> 'Route' (DIV-018).
> **v1.2.1 was Frozen** (2026-12-14, EVD-087), after owner-proxy approval
> (KC-247): result rows carry a category icon, identical rows show once
> (DIV-016), and boost-query extras that repeat a listed row are dropped.
> **v1.2.0 was Frozen** (2026-12-14, EVD-080, EVD-083), after owner-proxy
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
- **via app/**: the location bias is supplied by the caller and coarsened before it leaves the module. *(v1.3.0)* It is the viewport centre once the user has moved the map away from the opening country view; otherwise the last fix already held in the current scope; otherwise no bias. No position is stored for later use as a bias, and the bias never requests a fix or triggers the disclosure (Laws 3 and 5; KC-297).
- → DOM-GATEWAY over HTTP only.

### 3. Acceptance Criteria

- [ ] Typeahead is debounced (≥300 ms, ≥3 characters), with a coarsened bias, in POST bodies.
- [ ] Results use skin typography and show provider attribution (R11).
- [ ] Offline or throttled: results come from the pack index and the Codex.
- [ ] The place card offers 'Wake me', 'Mark as…' and 'Route' (handoffs via app/).
  *(v1.2.2)* That is the card with no trip running. **During a trip** the
  card offers 'Add as stop N' (FEAT-ERRAND-TRIP §3 "Adding stops"; off at
  10 stops) and Close, and no 'Route': the map keeps one road line, the
  trip's own (or guidance's), which redraws through the stop once it is
  added; a stop added by mistake is removed from the trip card. 'Mark as…'
  waits for the Codex (DIV-011).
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
  - *(v1.2.1)* a boost-query extra that repeats a row already listed is
    dropped before ranking: the same place (same name and tag within
    25 m), or, outside tier A, a row of the same name (case and outer
    spaces ignored) within 500 m, so a station's stop positions,
    platforms and entrances cannot fill the list (KC-241 watch item).
    Extras are not results of the unboosted query, so Invariant 4 is
    untouched;
  - **never a filter:** the rules of DOM-PLACES Invariant 4 apply;
  - at most 10 rows are shown;
  - *(v1.2.1)* every row has a **category icon** on the left, from its
    OSM key and value (train, tram, subway, bus, parking, fuel, taxi,
    bike, shop; a plain pin otherwise). A boosted row tints its icon and
    labels it for TalkBack with what the place is ("Railway station");
    an unboosted row's icon is decorative. A boosted row with no
    category shows the mode's icon. Rows stay at least 48 dp tall.
  - *(v1.2.1)* **identical rows show once:** rows with the same name and
    the same detail line (case and outer spaces ignored) are one row,
    in the best-ranked position. This is display only, after ranking
    and the 10-row cap; the ranker's output, and the Invariant 4 and
    minimum-3 checks on it, are unchanged. Rows the user cannot tell
    apart count as one place.
  - *(v1.3.0)* **one place, several rows:** a row with the same name
    (case and outer spaces ignored) and the same category (the icon's
    category, or both plain pins) as a row already kept, within 500 m of
    it, also shows once, whatever its detail line (a station's stop
    positions, platforms and entrances). Display only, after ranking,
    like the identical-row rule above.
  - *(v1.2.0)* no `public_transport=*` entry: Photon reports the railway,
    highway or amenity tag instead, and the pack's POI layer does not
    export the key (KC-238). railway=stop sits in tier B because its rows
    repeat the station (often several per station), so they never rank
    above it.
- [ ] *(v1.3.0)* **Nearby first (online):** with a bias, the gateway asks Photon for 3× the client's limit (at most 30) in the same single request, puts results within 100 km of the coarse bias first and the rest after, each group in Photon's order, and cuts to the limit. When Photon returned any result beyond 100 km, the last min(2, their count) places of the limit go to those far results in Photon's order, so a well-known distant place (a city searched by name) is never pushed out by local namesakes. With no bias, Photon's order and the limit stand. This is the primary query's order before the client's ranker; DOM-PLACES Invariant 4 applies to the ranker unchanged (FEAT-PROVIDER-GATEWAY v1.3.0).
- [ ] *(v1.4.0)* **Nearby boost extras (online).** The nearby-first rule reaches the boost query's extras: with a bias, when any primary result lies within 100 km of the coarse bias, the gateway drops the extras beyond 100 km; when none does, the extras stand, so a Rail search for a distant city's station still lifts its stations. With no bias nothing changes (DIV-028 (c)). The ranker, its tiers and DOM-PLACES Invariant 4 are unchanged: the extras are additions, never results of the unboosted query (FEAT-PROVIDER-GATEWAY v1.4.0; DIV-033).
- [ ] *(v1.1.0)* **Online:** the gateway adds the boost query for RAIL, ROAD and CYCLE (FEAT-PROVIDER-GATEWAY v1.2.0; v1.2.1 cites the v1.2.0 tiers). If that query fails, the primary results are ranked alone.
- [ ] *(v1.1.0)* **Offline:** `places.db` stores osmKey and osmValue per entry, mapped at index time from the pack's POI class and subclass (for example railway/station → railway=station; bus/bus_stop → highway=bus_stop; KC-216). The same ranker runs. Codex entries are in no tier. *(v1.2.0)* entrance/subway_entrance → railway=subway_entrance and entrance/train_station_entrance → railway=train_station_entrance; railway=platform, railway=stop, building=train_station and amenity=bicycle_repair_station are not in the pack's POI layer, so they are boosted online only; taxi is not mapped, because its key is ambiguous (KC-238).
- [ ] *(v1.1.0)* **Tests (JVM, table-driven):**
  - per boost, the tier order on a fixed fixture;
  - stability within a tier;
  - the never-a-filter set equality and minimum-3 rule;
  - *(v1.2.1)* extras that repeat a listed row are dropped, and the
    minimum-3 rule still holds with them (a station with several stops);
  - *(v1.2.1)* the category of each tag, and the identical-row collapse;
  - *(v1.3.0)* the 500 m same-name, same-category collapse (merged at
    400 m, kept apart at 600 m and across categories); the bias choice
    (moved map, held fix, none); the gateway's nearby-first order with
    the two far slots, and no reorder without a bias;
  - *(v1.4.0)* in the gateway, far boost extras dropped beside a nearby
    primary result, kept beside an all-far one, and kept without a bias;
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
- *(v1.2.1)* **Two places that look identical** (for example a bus stop
  on each side of one road, with the same name and street): they show
  as one row and the pick drops the pin on the best-ranked one; the
  long-press pin remains for the other. *(v1.3.0)* The same holds for two
  same-named places of one category within 500 m. Before the offline index ships
  (DIV-011), its rows must carry a detail line (a locality), or the
  collapse must also compare position, so that same-named offline
  places far apart are not merged.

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

*Revision 1.2.1 (2026-12-14, patch): ratifies the result rows built at the owner's request (B3, EVD-084, EVD-085) and the M3 extras rule (EVD-086). Every row carries a category icon, boosted rows tint it and keep the TalkBack label; rows with the same name and detail show once, display only, after ranking (DIV-016); a boost-query extra that repeats a listed row (same place, or outside tier A the same name within 500 m) is dropped. Adds the identical-places edge case and the offline condition for DIV-011. Tiers, the ranker's order, the cap and DOM-PLACES Invariant 4 are unchanged. Approved by the owner proxy and Frozen (KC-247, EVD-087).*

*Revision 1.2.2 (2026-12-15, patch): during a trip the place card offers 'Add as stop N' and Close instead of 'Route', so the map never shows a second road line beside the trip's own (DIV-018). The card with no trip running is unchanged. Approved by the owner proxy and Frozen (KC-254, EVD-091).*

*Revision 1.3.0 (2026-12-16): from the release 1.0.0 bug bash (DIV-028 item 5; KC-297). The bias is the moved map's centre, else the held fix, else none; the gateway over-fetches 3× (at most 30) in one Photon request and puts results within 100 km first, keeping two slots for distant results; same-named rows of one category within 500 m show once. Tiers, the ranker, the 10-row cap and DOM-PLACES Invariant 4 are unchanged. Approved by the owner proxy and Frozen (KC-304, EVD-106).*

*Revision 1.4.0 (2026-12-17): from the QA bug bash (bug 21, KC-324; DIV-033). With a bias and a nearby primary result, the gateway drops boost-query extras beyond 100 km, so far stops that match the words no longer rank above local results (two bus stops in the Netherlands and England above Berlin results in Road). Tiers, the ranker, the 10-row cap and DOM-PLACES Invariant 4 are unchanged. Approved by the owner proxy and Frozen (KC-328, EVD-114).*
