---
id: ADR-0014
title: "Commute Mode Drives Search Ranking and Routing Profiles"
version: 0.1.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-12-10
updated: 2026-12-10
milestone: M8
category: Decision
priority: High
depends_on:
  - CONST-CORE
  - ARCH-SYSTEM
  - ADR-0004
  - ADR-0011
  - ADR-0012
  - ADR-0013
required_by: []
related_documents:
  - DISC-HIDDEN-BUSINESS-RULES
related_domains:
  - DOM-TRIP
  - DOM-PLACES
  - DOM-ROUTING
  - DOM-GATEWAY
related_features:
  - FEAT-COMMUTE-MODE
  - FEAT-PLACE-SEARCH
  - FEAT-ROUTE-PREVIEW
  - FEAT-TURN-BY-TURN
  - FEAT-ERRAND-TRIP
related_decisions:
  - ADR-0001
tags:
  - technology
  - search
  - routing
risk: Medium
complexity: Medium
---

# ADR-0014: Commute Mode Drives Search Ranking and Routing Profiles

Technology decision under Oriveda `OV-004`. Lifecycle: **Frozen** v0.1.0
(2026-12-10), after owner-proxy review (ADR-0001) with edits K1–K6
(KC-217). It **amends** three
Frozen ADRs without editing them:
- ADR-0004: how Photon is queried;
- ADR-0012: the order per mode;
- ADR-0013: guidance per mode.
Where they differ, this ADR wins for the points below.

## Context

The owner sees no effect from the travel mode and wants rail to put
railway stations first in search, and the mode chosen first (KC-210 to
KC-212). The mode already sets the R17 arrival default, the R3 speed cap
and the radius suggestion, but none of that is visible (KC-210 notes).
Constraints:
- zero spend (Law 7);
- provider fair use (R10, Law 10);
- transient coordinates (Law 5);
- offline search (Law 9);
- route-agnostic alarms (Law 2).
Free routers (OSRM demo, FOSSGIS Valhalla) offer car, bike and foot
profiles, and no rail profile (KC-195).

## Options Considered

**Search priority**
- **Filter by tag.** It hides the result the user typed if it isn't a
  station. Rejected (KC-213: boost, not filter).
- **Re-rank the unfiltered results only.** Cheap, but a station outside
  Photon's top results never appears.
- **Re-rank plus one tag-filtered boost query (chosen).** The gateway
  sends a second Photon query restricted to the mode's tier tags, only
  for rail, road and cycle, and merges the results. One shared ranker in
  DOM-PLACES ranks online and offline results the same way.

**Rail routing**
- **A rail or transit router (OpenTripPlanner, GTFS feeds).** Needs
  hosting and data beyond the VM (TD2), so it is owner-reserved under
  Law 7. Not adopted.
- **Car profile as a stand-in.** It draws a road that the train doesn't
  take. Misleading. Rejected.
- **Straight line, no guidance, with "Switch to walking" (chosen).**

## Decision

1. **Search boost.**
   - `POST /v1/search` gains `boost: RAIL | ROAD | CYCLE | WALK | NONE`.
     This is a category, not a coordinate (Law 5).
   - For RAIL, ROAD and CYCLE, the gateway runs the normal Photon query
     plus one boost query with the mode's tier-A and tier-B `osm_tag`
     filters (limit 5). Both share the Photon aggregate limit and the
     coarsened cache.
   - Results return their OSM `key`/`value`.
   - Ranking happens on the device (DOM-PLACES; FEAT-PLACE-SEARCH v1.1.0
     defines the tiers and tests).
   - If the boost query fails or is throttled, the primary results are
     ranked alone. Search never fails because of the boost.
   - The boost query is sent only for a settled query (after the client debounce) of ≥ 3 characters, counts as part of the same client request against the per-client search cap, and the gateway **skips** it when Photon has returned 429 or 5xx in the last 60 s or its Photon queue is non-empty, returning `boostApplied: false`; the client then ranks primary results alone, with no user-facing error.
   - TD1's watch list gains "Photon request volume per settled query
     (1–2)" (DISC-TECHNICAL-DEBT v1.3.0).
2. **Routing profile per mode** (amends ADR-0012 and ADR-0013):

   | Mode | Preview and line | Order | Guidance |
   | --- | --- | --- | --- |
   | Walk | foot | foot | foot |
   | Cycle | bike | bike | bike |
   | Road | car, labelled "by road (car estimate)" | car | car |
   | Rail | straight line, straight-line distance, no ETA | straight-line nearest neighbour, on the device | not offered; "Switch to walking" |

   Rail makes no routing request at all.
3. **"Switch to walking"** on a rail trip changes the trip's mode to
   Walk (DOM-TRIP v1.3.0 Invariant 18). Mode changes during a trip only
   make safety behaviour earlier.
4. **No new spend.** A transit router stays owner-reserved (Law 7;
   ADR-0001 rule 2).

## Consequences

- Rail, road and cycle typeahead costs up to two Photon requests per
  settled query. Mitigations: debounce, cache, and the per-provider
  aggregate limit. Photon fair use is watched (TD1).
- Rail trips get honest straight lines instead of a fake road route.
- One ranker, so online and offline search agree. It is JVM-testable.

## Revisit Criteria

- Photon throttling or a policy change, or the osm_tag behaviour differs
  from KC-216 (the M0 check).
- The owner approves a transit router (Law 7).
