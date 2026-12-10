---
id: DOM-PLACES
title: "Domain: Places"
version: 1.1.0
status: Frozen
owner: Vedant Joshi
reviewers:
  - Owner proxy (ADR-0001)
created: 2026-11-02
updated: 2026-12-10
milestone: M5
category: Domains
priority: Medium
depends_on:
  - ARCH-SYSTEM
  - CONST-CORE
required_by: []
related_documents:
  - DISC-HIDDEN-BUSINESS-RULES
  - DISC-DATA-MODEL
related_domains: [DOM-KERNEL, DOM-MAP, DOM-CODEX, DOM-OFFLINE]
related_features: []
related_decisions: [ADR-0004, ADR-0014]
tags:
  - domain
risk: Medium
complexity: Medium
---

# Domain: Places (BC6)

> **v1.1.0 is Frozen** (2026-12-10, EVD-062, ADR-0014,
> FEAT-COMMUTE-MODE), after owner-proxy approval with edits K1–K6 (KC-217).

**Tier:** Full

Authored under Oriveda `OV-006` (Frozen) through `PRM-DOMAIN`.
Lifecycle: **Frozen** v1.0.0 (2026-11-02, KC-164), after owner-proxy
review (ADR-0001). It binds to CONST-CORE and ARCH-SYSTEM (both
Frozen). Ownership is restated from
ARCH-SYSTEM §1, not re-derived.

## 1. Overview

Finding destinations: online typeahead and reverse geocoding through the gateway, and an offline index over pack names and the Codex.

## 2. Ownership

### Owns

- The online search **and reverse-geocoding** client (through the gateway HTTP API)
- `PlacesApi.reverse()`, which `app/` wraps as DOM-EXPLORATION's `CityResolver` (the adapter lives in `app/`, ARCH-SYSTEM v1.1.0)
- The offline search index (pack place names plus Codex entries)
- *(v1.1.0)* The **mode-boost ranker** and its `SearchBoost` enum (RAIL/ROAD/CYCLE/WALK/NONE), shared by online and offline results (ADR-0014)

### Explicitly Does NOT Own

- Provider HTTP, policy and caching (DOM-GATEWAY)
- Pack files (DOM-OFFLINE)

## 3. Invariants

### Invariant 1

> The client never calls a provider directly. All online calls go to the gateway.

**Source:** Law 10; ADR-0004

### Invariant 2

> Typeahead is debounced (≥300 ms, ≥3 characters), and the location bias is coarsened.

**Source:** ADR-0004; Law 5

### Invariant 3

> When the gateway is unavailable or throttled, search falls back to the offline index.

**Source:** ADR-0004; Law 9

### Invariant 4 *(v1.1.0)*

> The mode boost re-orders and never removes. Every result of the unboosted query is still returned, and when there are non-boosted results, at least min(3, their count) of them appear in the shown list.

**Source:** KC-213; ADR-0014

### Invariant 5 *(v1.1.0)*

> Online and offline results are ranked by the same pure ranker over the same OSM key and value vocabulary.

**Source:** Law 9; ADR-0014

## 4. API Surface

- `PlacesApi.search(query, bias)`, `reverse(latLng)`; *(v1.1.0)* `search(query, bias, boost: SearchBoost)`

## 5. Events

### Publishes

- None.

### Consumes

- SkinChanged (DOM-MAP), for result typography in `ui/`
- CodexEntryChanged (DOM-CODEX)
- OfflinePackInstalled / OfflinePackRemoved (DOM-OFFLINE)

## 6. Data Ownership

- Room `places.db` (CE): offline index

## 7. Dependencies

### Allowed

- `DOM-KERNEL`
- `DOM-MAP`
- `DOM-CODEX`
- `DOM-OFFLINE`

### Forbidden

- `DOM-TRIP`
- `DOM-LOCATION`
- `DOM-EXPLORATION`
- `DOM-ACCOUNT`
- `DOM-ROUTING`
- DOM-GATEWAY is reached only over HTTP (STD-API), never as a code dependency.

### Machine-checkable boundary

```yaml oriveda-boundary
domain: DOM-PLACES
paths:
  - "android/feature/places/**"
allowed_dependencies:
  - "DOM-KERNEL"
  - "DOM-MAP"
  - "DOM-CODEX"
  - "DOM-OFFLINE"
forbidden_dependencies:
  - "DOM-TRIP"
  - "DOM-LOCATION"
  - "DOM-EXPLORATION"
  - "DOM-ACCOUNT"
  - "DOM-ROUTING"
```

## 8. Edge Cases & Validations

- A provider returns 429: show cached and offline results.
- An empty query, or fewer than 3 characters: no request.

## 9. Open Questions

- None.

## Architecture Review (2026-11-02)

Checked against ARCH-SYSTEM v1.1.0, CONST-CORE and the DISC-DOMAIN-DISCOVERY
event catalogue: §5 and §7 match the declared api-level dependencies, and
the boundary block matches the prose. Divergences: none. Result: passes.

*Revision 1.1.0 (2026-12-10): adds the mode-boost ranker and Invariants 4–5 (EVD-062; ADR-0014). Approved by the owner proxy with edits K1–K6 and Frozen (KC-217).*
