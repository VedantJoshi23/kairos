---
id: FEAT-SKINNED-MAP
title: "Kairos — Feature: Skinned Map, Locate-me & Skin Switching"
version: 1.1.0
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
  - ADR-0003
  - ADR-0009
  - DOM-MAP
  - STD-SKINS
  - STD-SECURITY
  - STD-ACCESSIBILITY
  - STD-PERFORMANCE
required_by: []
related_documents: []
related_domains:
  - DOM-MAP
  - DOM-OFFLINE
  - DOM-LOCATION
  - DOM-KERNEL
related_features: []
related_decisions: []
tags:
  - feature
risk: Medium
complexity: High
---

## Feature: Skinned Map, Locate-me & Skin Switching

Authored under Oriveda `OV-007` (Frozen) through `PRM-FEATURE`.
Lifecycle: **Frozen** v1.0.0 (2026-11-02, KC-166), after owner-proxy
rounds 1–2 (ADR-0001). Freezing does not start implementation (KC-107).

> **v1.1.0 is Frozen** (2026-12-17, EVD-118, KC-337), approved by the
> owner proxy with edits 1–14 (ADR-0001). It adds **Slice 3, the skin
> catalogue v2**, at the owner's request (EVD-117, KC-333). Slices 1 and 2
> and every v1.0.1 criterion are unchanged. Additions are marked
> *(v1.1.0)*. Freezing does not start Slice 3: that needs the owner's
> go-ahead (ADR-0001 rule 6), and new display names need the owner's
> approval before testers see them.

**Context.** Binds: CONST-CORE v1.0.0, ARCH-SYSTEM v1.1.0, ADR-0002..0009
v1.0.0, DISC-HIDDEN-BUSINESS-RULES v1.1.0 and DISC-DATA-MODEL v1.2.0;
its owning `DOM-MAP` v1.1.0 and `DOM-OFFLINE` v1.0.0, `DOM-LOCATION` v1.0.0, `DOM-KERNEL` v1.0.0. STD-* (all Frozen).
*(v1.1.0)* Informs (not specs): `docs/ux/UX-BRIEF.md` §3.3 (skin picker),
the owner-shared design note summarised in EVD-117.

**Tier:** **Medium.** It introduces `core/config` (bootstrap) under STD-SECURITY 4. *Tier rule (proxy ruling):* a feature "touches" a
High-tier spec only when it adds to or changes that spec or its
enforcement path. Using frozen, already-declared APIs does not count.
*(v1.1.0)* Slice 3 stays Medium. The new lint checks enforce STD-SKINS
rule 6 (Medium). STD-ACCESSIBILITY's text and enforcement path are
unchanged, so no High-tier spec is touched. No existing lint check is
weakened.

**Slice:** **1:** one 2D skin (`terrain-sepia`), locate-me, `core/config`. **2:** the other three MVP skins (two 3D), S1, the 3D fallback.
*(v1.1.0)* **3:** the skin catalogue v2 (§10): a build-time skin compiler,
bundled sprites and a second font, the four existing skins polished, the
required high-contrast skin, and two new 2D skins.

### 1. Overview

Renders the real map in original game-inspired skins, switches between them live, shows the user's position, and loads source endpoints safely from the bootstrap file.

*(v1.1.0)* Growing the skin catalogue is the product's primary objective
for the next phase (KC-333). A skin is a **cartographic interpretation**
of unchanged geography: it may change colour, width, pattern, typography
and symbols, but never what is drawn where. A road stays the same road; a
building keeps its footprint.

### 2. Owning Domain

**Owning domain:** `DOM-MAP`, exactly one.

**Cross-domain calls.** Each call matches the Allowed list of the domain
that initiates it. `app/` handoffs go through the composition root and
add no module dependency.

- DOM-MAP consumes OfflinePackInstalled and OfflinePackRemoved (DOM-OFFLINE, Allowed).
- DOM-MAP → DOM-LOCATION (Allowed, `api/` only): consumes LocationFixAcquired for locate-me.
- DOM-MAP → DOM-KERNEL `core/config`: source endpoints.
- **via app/**: overlays are passed into the map Composable (quest marker, Codex, fog, route).

*(v1.1.0)* Slice 3 adds no cross-domain call. The compiler and lint are
CI tools under `tools/`, outside every domain boundary.

### 3. Acceptance Criteria

- [ ] The map opens straight away as a guest with the default skin (J1).
- [ ] **Locate-me** centres on the current fix. The first use triggers the disclosure (FEAT-LOCATION-CONSENT).
- [ ] **Bootstrap (`core/config`):**
- [ ]   - HTTPS only, and it carries no styles (DOM-MAP Invariant 5);
- [ ]   - an API host not on the bundled **exact-hostname** allowlist, including a different `*.duckdns.org` name, is ignored;
- [ ]   - when a host is rejected or unreachable, the app uses **last-known-good**, then the built-in default (STD-SECURITY 4).
- [ ] **No administrative boundary at any level, maritime included**, on any skin (Law 12, KC-149). Enforced by the CI lint and the runtime guard. The test fixture covers both a land and a maritime boundary layer.
- [ ] Attribution is visible on **every** map view, and the lint fails if it is hidden (DOM-MAP Invariant 2, STD-SKINS 4).
- [ ] The skin picker and swipe strip switch skins live, preserving camera, alarms and route (DOM-MAP Invariant 4).
- [ ] *(Slice 2)* 3D skins fall back to 2D below the low-end thresholds.
- [ ] Reduced motion and an animation scale of 0 disable transitions.

#### *(v1.1.0)* Slice 3 criteria

##### Compiler and lint

- [ ] Every skin's `style.json` is **generated** by `tools/skinc.py` from
  the shared semantic table and the skin's source file (§10.2). CI
  regenerates every skin and fails on any difference from the committed
  `style.json`. Hand edits to `style.json` are rejected.
- [ ] The generated style is still a bundled, CI-linted file (STD-SKINS 7,
  DOM-MAP Invariant 5). Nothing is composed at runtime.
- [ ] The lint gains these checks, each with a failing fixture:
  - every symbol layer with text has `text-halo-width` ≥ 1,
    `text-halo-blur` ≤ half the halo width, and no `text-opacity` below 1;
  - the `text-color`/`text-halo-color` ratio reaches **4.5:1** (STD-SKINS 6,
    STD-ACCESSIBILITY 5) for **every literal colour output** of each
    expression (zoom `interpolate`, `match`, `case`), taking the worst
    pair; a colour expression the lint cannot enumerate **fails**;
  - every `text-font` array has exactly one entry, and that name has a
    bundled glyph directory for each glyph range the app ships (§10.4), so
    labels work offline (Law 9);
  - `sprite` and `glyphs` URLs are `asset://` only (STD-SKINS 7);
  - every `icon-image` and `fill-pattern` names an image in the skin's
    sprite;
  - each POI class the semantic table maps uses a **distinct SVG source**
    in the shared icon set (unique outline path data, colour ignored)
    (STD-SKINS 6, STD-ACCESSIBILITY 3); visual distinctness is checked at
    art review;
  - `meta.json` `fontSet` and `iconSet` match what the style uses;
  - no source layer other than those named in §10.2 is referenced.
- [ ] The existing checks (boundary, attribution, `meta.json` keys,
  `LICENSES.md`) are unchanged.

##### Catalogue

- [ ] The catalogue holds **seven** skins: the four existing ones, polished
  (§10.3), plus `high-contrast`, `wayfarer` and `abyssal` (§10.5). Codenames
  of the existing four do not change, so a saved `defaultSkin` still
  resolves.
- [ ] Every skin renders the full road hierarchy of §10.2 so that motorway,
  trunk, primary, secondary, tertiary, minor, service and path are
  **visually distinct by width or casing**, not by colour alone.
- [ ] Every skin keeps the route line, stop markers, the "You" marker and
  the destination ring **at 3:1 or better against its land and major-road
  colours** (STD-ACCESSIBILITY 3; non-text contrast). The overlay palette
  lives in one file, `skins/overlay-palette.json`, read by both the Kotlin
  code and the lint. An overlay passes if its fill **or its outline**
  reaches 3:1. Overlay colours never vary per skin; a skin that fails is
  restyled.
- [ ] **`high-contrast`** meets §10.5's numeric rules, uses no pattern, blur or
  glow, and is reachable from the picker and from Settings › Map › Map
  style (the same grid). It closes DIV-034.
- [ ] Each skin's `LICENSES.md` lists every font, icon and pattern with its
  source and licence (STD-SKINS 1, DOM-MAP Invariant 6). No asset, codename
  or display name derives from a game or franchise, or echoes a MapShifter
  skin name; "Wild Frontier" and "Neon City" are known ones (KC-336)
  (Law 11, STD-SKINS 1).
- [ ] **Display names** of the new skins are approved by the owner before
  they ship to testers (public identity; ADR-0001 escalation; Q-08).

##### Picker and switching

- [ ] The picker lists all seven skins, scrolls, and stays usable at 200%
  font scale with TalkBack. Each card keeps today's description (name,
  flat or 3D map style, and its selected state), and the grid sets
  `collectionInfo` and `collectionItemInfo` so the position is announced.
  The count is never hard-coded.
- [ ] Rapid switching does not crash: an instrumented test swipes through
  all seven skins twice in under 5 s, with a route and an armed alarm on
  the map, and the style generation guard (`StyleGate`) holds (bug 14,
  DIV-031). Camera, alarms and route survive every switch (DOM-MAP
  Invariant 4).

##### Performance (STD-PERFORMANCE)

- [ ] Each 2D skin, at the dense-urban fixture (§10.6) at z13 and z16:
  pan and zoom at ≥ 55 fps median with jank < 5% on the mid-range device,
  and ≥ 45 fps median on the low-end device.
- [ ] Skin switch to any skin ≤ 500 ms (mid-range) and ≤ 900 ms
  (low-end), camera preserved.
- [ ] The CI emulator Macrobenchmark gives relative numbers only; it
  gates on STD-PERFORMANCE rule 2's 10% regression rule, and the absolute
  targets are measured on the devices.
- [ ] Slice 3 adds **at most 4 MB** (fonts, sprites and patterns together)
  over the release APK of `main` at the commit where step 3a starts,
  recorded in the spike doc. This is a feature-level budget, not a
  STD-PERFORMANCE metric.

### 4. API Surface

- `MapApi.setSkin`, `skins`, the map Composable with overlays
- `ConfigApi` (kernel)
- *(v1.1.0)* No API change. `SkinMeta` gains `highContrast: Boolean`,
  read from `meta.json`.

### 5. Events

#### Publishes

- SkinChanged

#### Consumes

- OfflinePackInstalled, OfflinePackRemoved
- LocationFixAcquired

*(a subset of `DOM-MAP`'s declared events)*

### 6. Data Changes

- Bundled `skins/`; Settings `defaultSkin`; the `core/config` last-known-good cache (CE)
- *(v1.1.0)* Bundled per skin: a source file (not shipped in the APK), the
  generated `style.json`, a sprite (`@1x` and `@2x` PNG plus JSON) and any
  patterns. Shared: glyph PBFs for each new font stack. No new user data,
  no migration: `defaultSkin` values from v1.0.1 still resolve, and an
  unknown saved value falls back to the default skin.

### 7. Edge Cases & Validations

- Offline with no pack: the cached area plus an 'offline' state (DOM-MAP §8).
- An injected boundary layer is stripped (test).
- *(v1.1.0)* **Missing data.** OSM is incomplete. A skin never draws a
  "missing" state: an untagged area is plain land, never a filled void.
- *(v1.1.0)* **Overzoom past z14.** OpenMapTiles stops at z14 (KC-171); at
  z15–z20 each skin scales widths and label sizes from z14 data, and
  adds house numbers at z17 or more. No skin promises detail the tiles
  lack.
- *(v1.1.0)* **Scripts the second font lacks.** A merged glyph set (§10.4)
  takes Noto Sans glyphs for every range the serif font does not cover.
  Devanagari place names on the dense-urban fixture are the test.
- *(v1.1.0)* **A bootstrap `glyphUrl`.** If the bootstrap ever sets one,
  the bundled merged sets stay `asset://`; only the built-in sans may be
  overridden (today `glyphUrl` is always null).
- *(v1.1.0)* **A POI class with no icon.** It draws the shared generic
  marker, which is its own shape, never a missing image.
- *(v1.1.0)* **A failed sprite load.** The map still renders with labels
  and no icons. The style is never discarded (Law 9 holds for the base map).
- *(v1.1.0)* **Ocean versus inland water.** `abyssal` separates them only by
  the OpenMapTiles `water` class (`ocean`, `lake`, `river` …). There is no
  depth data (KC-334), and the skin never implies a depth it does not have.
- *(v1.1.0)* **Glow and blur under load.** Glow is drawn only for motorway,
  trunk and primary, and only from z10. Glow layers carry
  `metadata.kairos:accent: "glow"`, and `StyleFlattener` drops them
  whenever the flat setting is on (`DeviceClass.prefers2D` or "Flat 2D").
  Spike V2 decides whether glow ships at all. There is no runtime fps
  monitor.

### 8. Non-Functional Considerations

| Standard | Relevant? | Notes |
| --- | --- | --- |
| STD-SKINS | Yes | All rules. *(v1.1.0)* Rule 6 gains lint checks; rule 7 covers sprites. |
| STD-PERFORMANCE | Yes | fps, cold start, skin switch. *(v1.1.0)* Both device columns; the APK budget in §3 is feature-level, not a STD-PERFORMANCE metric. |
| STD-ACCESSIBILITY | Yes | Rules 3–5. *(v1.1.0)* Rule 3's high-contrast skin (DIV-034). |
| STD-TESTING | Yes | Rule 6. |
| STD-COMPLIANCE | Yes | Rules 6–7. *(v1.1.0)* Font and icon licences. |
| STD-SECURITY | Yes | Rule 4 (bootstrap). |
| STD-CODE | Yes | Rule 1. |
| STD-CICD | Yes | Style lint. *(v1.1.0)* Compiler diff check, APK size report. |
| STD-API | No |  |
| STD-DATABASE | No |  |
| STD-OBSERVABILITY | No |  |

### 9. Definition of Done

- [ ] Slice 1: criteria pass for one 2D skin plus bootstrap and locate-me.
- [ ] Slice 2: S1 is done and the 3D roster confirmed, with original art and LICENSES.md.
- [ ] *(v1.1.0)* Slice 3, per step of §10.7: its §3 criteria pass in CI;
  spikes V1 and V2 are recorded in `docs/spikes/`; each new or polished
  skin passes the owner's art review on the phone at the §10.6 fixtures
  (STD-SKINS enforcement), recorded in QA-PLAN; DIV-034 is closed.

### 10. *(v1.1.0)* Slice 3: Skin Catalogue v2

#### 10.1 Principles

1. **Geography is invariant.** A skin changes how a feature looks, never
   its geometry, position or presence. Generalisation is the tiles' job.
2. **Navigation is above the skin.** The route, stops, "You", the
   destination ring and alarm radii are app overlays drawn above every
   skin layer and kept legible on every skin (§3).
3. **Accent, not wash.** Glow, pattern and texture are accents on a few
   feature classes. Most of the map stays flat and quiet.
4. **Original inspiration only.** A skin may take a *genre* as its brief
   (neon megacity, frontier survey, fantasy adventure, deep sea). It never
   copies a game's map, palette sheet, icons, fonts or name (Law 11).
5. **Only what the data has.** Every rule maps to a layer and class the
   tile schema actually serves (§10.2). Elevation and depth effects wait
   for data (§10.8).

#### 10.2 Semantic table and compiler

`tools/skinc.py` (Python standard library only, like the lint) reads:

- **`tools/skinc/semantics.json`**, shared by all skins: one entry per
  **semantic role**, naming its source layer, filter, layer order and
  default zoom range. Roles cover only the OpenFreeMap layers verified in
  KC-334, **never `boundary`**:

  | Group | Roles (OpenMapTiles layer → classes) |
  | --- | --- |
  | Ground | `background`; `landcover` wood, grass, farmland, sand, wetland, rock, ice; `landuse` residential, commercial/retail, industrial, cemetery, school/hospital; `park` |
  | Water | `water` ocean vs inland classes; `waterway` river, canal, stream; `water_name` |
  | Built | `building` (2D fill; extrusion on 3D skins only); `aeroway` |
  | Roads | `transportation` motorway, trunk, primary, secondary, tertiary, minor, service, track, path (footway and cycleway as one role); bridge and tunnel variants from `brunnel`; `transportation_name` |
  | Rail | `transportation` rail, transit; ferry |
  | Labels | `place` by class and rank; `poi` by class (icon plus label); `mountain_peak`; `aerodrome_label`; `housenumber` (z17+) |

- **`tools/skinc/skins/<codename>.src.json`**, one per skin: palette tokens, and
  per role an override of colour, width stops, casing, opacity, pattern,
  glow (line blur), minzoom, label font, case and letter spacing. A role a
  skin omits takes the table's default treatment in the skin's palette,
  so every skin covers every role.

Output is deterministic (stable key and layer order). Sources live
under `tools/`, outside the `skins/` asset directory, so they never ship
in the APK. The generated style keeps the OpenFreeMap source,
the `asset://` glyphs and attribution exactly as today, so `StyleGuard`
and the bootstrap endpoint swap work unchanged.

#### 10.3 Polishing the existing four

Each keeps its codename, its character and (for the two 3D skins) its
derived 2D fallback, and gains the full role coverage of §10.2:

| Skin | Direction for the polish |
| --- | --- |
| `terrain-sepia` | Old survey map: parchment ground, ink-brown road hierarchy, organic wood pattern, serif labels with wide spacing for places. |
| `vertical-night` | Night megacity: near-black ground, cyan and magenta accents on major roads only (glow from z10), graphite buildings, quiet minor streets. |
| `cube-3d` | Bright toy-block world: saturated flat ground, chunky extruded buildings, rounded road caps. |
| `tactical-grid` | Field map: olive and khaki, the app grid overlay (`meta.json` `grid`) kept, stencil-like uppercase labels in the bundled sans. |

#### 10.4 Fonts and sprites

- Two additional OFL fonts: **Noto Serif** (Regular and Bold), so the
  catalogue has a serif voice, and **Noto Sans Bold** for `high-contrast`
  and bold labels elsewhere. Glyph PBFs are
  generated at build time by an open-source glyph tool, not downloaded at
  runtime, for the **same ranges the app already ships** (Latin, Latin
  extended, Greek and Cyrillic, Devanagari, punctuation).
- Each label voice is bundled as **one merged glyph set with a single
  name free of commas and spaces** (e.g. `KairosSerif-Regular` = Noto Serif
  plus Noto Sans for the ranges Noto Serif lacks; `KairosSans-Bold`). Every
  `text-font` array has exactly one entry. `LICENSES.md` records each merge.
  At about 700 KB per set, the three new sets plus sprites fit the 4 MB
  budget.
- **One shared icon set**, original work, drawn as SVG: generic marker,
  food, cafe, shop, health, education, transport (bus, rail, air),
  worship, landmark/historic, park, viewpoint, peak, fuel, lodging,
  toilets. Each class has its own outline shape. The compiler recolours it
  per skin and rasterises `@1x` and `@2x` sprites at build time.
- **Patterns** (wood, wetland, sand) are small original seamless tiles,
  per skin where the skin uses them. CC0 sources are allowed if listed in
  `LICENSES.md`.

#### 10.5 New skins

| Codename | Brief | Notes |
| --- | --- | --- |
| `high-contrast` | Legibility first: white ground, black major roads, mid-grey minor roads, blue water. | Text ≥ **7:1**; each road class ≥ 3:1 against land; water ≥ 3:1 against land; bold labels (`KairosSans-Bold`); no pattern, blur or glow; overlays keep their default colours. 2D. |
| `wayfarer` | Bright fantasy-adventure: cream ground, sage land, turquoise water, warm brown roads, gold landmarks, serif labels. | Peaks and viewpoints are prominent; forests use a soft canopy pattern. 2D. |
| `abyssal` | Deep-sea expedition: navy ground, pale land, ocean darker than inland water, thin pale-cyan roads, bioluminescent parks, amber POIs. | Depth is suggested by ocean vs inland class only (§7). 2D. |

Codenames are internal. **Display names** are proposed to the owner with
the art review (§3).

#### 10.6 Review fixtures

Every skin is checked at the same cameras, by the owner on the phone and
by an optional, manually run screenshot test (not on every push, to keep
CI off the tile host): a **dense urban** centre with Devanagari labels, a
**rural** area with farmland, a **coast**, a **mountainous** area with
peaks, and a **river** crossing, each at z6, z10, z13, z16 and z18. The
exact coordinates are in QA-PLAN.

#### 10.7 Build order

Each step is CI-green and phone-checked before the next.

1. **3a Compiler and lint.** `skinc.py`, the semantic table, the new lint
   checks, and the four existing skins re-expressed as sources that
   **render identically at the §10.6 fixtures** (screenshot pairs in the
   PR).
2. **3b Fonts and sprites.** Spike **V1**: MapLibre Native Android loads
   an `asset://` sprite. Named fallback: the platform module adds the
   bundled sprite images to the style with `addImage` after each load,
   under `StyleGate`; using it logs a DIV against STD-SKINS rule 7's
   wording. Spike **V2**, on the **low-end** device: line blur on three
   road classes at the dense-urban fixture stays within the fps floor.
   Fallback: no glow. Then the merged glyph sets, the icon set and the APK
   budget check.
3. **3c `high-contrast`**, closing DIV-034. It comes first because it is
   the only item a standard requires.
4. **3d Polish the four** (§10.3), one skin per change.
5. **3e `wayfarer` and `abyssal`**, after the owner names them, with the
   UX-BRIEF §3.3 swatch recipes for the three new skins as a brief
   amendment (proxy-reviewed).

#### 10.8 Out of scope (and why)

| Idea | Why not now | Path |
| --- | --- | --- |
| Hillshade, shaded relief | Needs the DEM source of S4, which comes with offline packs (ADR-0003). | A later slice once packs ship. |
| Contour lines | OpenFreeMap serves no contour layer (KC-334); hosting one is a new data source. | ADR-0003 revision; Law 7 check. |
| Bathymetry, depth contours | No depth data in the tiles (KC-334); free global datasets would need hosting. | Same as contours. |
| Administrative or district boundaries | Law 12. | Never. |
| Runtime-composed or downloaded skins (a skin editor, import, community skins, blending skins) | Styles are bundled and linted and never fetched whole (ADR-0003, DOM-MAP Invariant 5). A runtime-composed style escapes the lint. | A new ADR first. The §10.2 source format is designed so it could feed one. |
| 3D terrain | Not supported by MapLibre Android (TD7). | ADR-0003 revisit criterion. |
| Game names, logos, map art | Law 11. | Never. |

### Architecture Review (2026-11-02)

Checked against the owning domain's Frozen spec: one owner; every cross-domain
call matches the initiator's Allowed list or goes through an `app/` handoff;
events and data stay within the domain; §8 cites the relevant Standards.
Result: passes (KC-166).

*(v1.1.0)* Review: Slice 3 stays inside
DOM-MAP's paths (`skins/**`, `android/feature/map/**`) plus CI tools; it
adds no event, API or dependency; Invariants 1, 2, 5 and 6 are enforced by
the extended lint, 3 and 4 by the existing fallback and the switching
test. *Approved by the owner proxy with edits 1–14 (EVD-118, KC-337).* CONST-CORE Laws 7 (OFL fonts, original or CC0 art, no paid data),
9 (bundled glyphs and sprites), 11 and 12 are satisfied. No Frozen spec
needs revision.

*Revision 1.0.1 (2026-11-02): app renamed from Etak to Kairos per ADR-0010 (identity text only, non-semantic).*

## Revision History

- **v1.1.0 (2026-12-17, Frozen):** adds Slice 3, the skin catalogue v2
  (§3 Slice 3 criteria, §10), at the owner's request (EVD-117, KC-333).
  Additive; slices 1 and 2 unchanged. Approved by the owner proxy with
  edits 1–14 (EVD-118, KC-337).
