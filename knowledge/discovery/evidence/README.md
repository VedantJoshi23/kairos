# Evidence Log

This project's evidence log, per Oriveda `OV-000` (Frozen). Entries follow
`.oriveda-framework/.oriveda/schemas/evidence.schema.yaml`. The log is
append-only: new evidence takes the next `EVD-NNN`, new claims the next
`KC-NNN`. Nothing is renumbered or deleted. A revised claim is marked
`superseded_by`.

**Subject of this project.** The owner is building an original Android app
based on the *concept* of an existing iOS app, *MapShifter: Stylized Game
Map* by Filipp Bazun (the "reference app"), which MapShifter is credited
for. The concept is real-world maps reskinned in video-game-inspired
styles. The owner first framed this as a replica (EVD-001) and narrowed it
to concept-only in EVD-010. Most evidence below observes the reference app
directly. A claim about what the reference app does can be a `fact`. Those
claims are concept and market evidence for this project, not its
requirements (KC-063).

**Source of web evidence.** `EVD-008` and `EVD-009` were read on
2026-10-30 with a fetch tool. That tool returns a model-extracted digest of
the page, not the raw HTML. Claims from these two items are therefore
capped at 90.

---

## EVD-001

```yaml
id: EVD-001
type: conversation
source: Owner message in the Oriveda setup session, 2026-10-30
received: 2026-10-30
summary: >
  The owner's statement of intent: replicate the reference app's iOS
  behaviour on Android as a personal portfolio project, with no spending,
  crediting the original throughout. Also identifies reference/ as the
  evidence set and describes what each item is.
pipeline: vision
processed: true
claims:
  - id: KC-001
    statement: >
      The project's goal is an Android app that replicates the iOS behaviour
      of MapShifter, built as a personal portfolio project.
    status: fact
    confidence: 100
    evidence_ids: [EVD-001]
    investigation: business-vision
    superseded_by: KC-056
  - id: KC-002
    statement: >
      The project must not cost money ("without spending any money").
    status: fact
    confidence: 100
    evidence_ids: [EVD-001]
    investigation: business-vision
    notes: >
      Q-03 asked whether this rules out the one-time Google Play
      registration fee. Resolved by KC-058: the fee is already paid.
  - id: KC-003
    statement: >
      MapShifter's work is to be credited and acknowledged wherever
      necessary, throughout the process.
    status: fact
    confidence: 100
    evidence_ids: [EVD-001]
    investigation: business-vision
  - id: KC-004
    statement: >
      The aim is to replicate the reference app "as much as possible".
    status: fact
    confidence: 100
    evidence_ids: [EVD-001]
    investigation: business-vision
    superseded_by: KC-057
    notes: >
      Q-01 asked how far "as much as possible" extends to visual assets,
      names and logos. Resolved by KC-057: concept only.
  - id: KC-005
    statement: >
      The reference app is iOS-only today, with an Android version
      announced as coming soon.
    status: fact
    confidence: 95
    evidence_ids: [EVD-001, EVD-009]
    investigation: business-vision
  - id: KC-006
    statement: >
      The owner labels image-1.png as "red dead redemption", i.e. the owner
      reads the Old Wild Frontier II skin as evoking that game.
    status: fact
    confidence: 100
    evidence_ids: [EVD-001]
    investigation: hidden-business-rules
    notes: Source is reference/info.md, the owner's index of the evidence.
```

---

## EVD-002

```yaml
id: EVD-002
type: repository
source: This repository (github.com/VedantJoshi23/mpbMap), as of 2026-10-30
received: 2026-10-30
summary: >
  The project's own repository. It holds only the Oriveda submodule, the
  CLAUDE.md bootstrap, an empty knowledge/ layout and the reference/
  evidence folder. There is no application code.
pipeline: repository
processed: true
claims:
  - id: KC-007
    statement: >
      The project is greenfield: no application code, build files or
      platform scaffolding exist yet.
    status: fact
    confidence: 100
    evidence_ids: [EVD-002]
    investigation: repo-structure
  - id: KC-008
    statement: >
      No source code of the reference app is available. Every behaviour
      claim about it comes from screenshots, the store listing and the
      marketing site.
    status: fact
    confidence: 100
    evidence_ids: [EVD-002, EVD-001]
    investigation: repo-structure
```

---

## EVD-003

```yaml
id: EVD-003
type: screenshot
source: reference/image.png (464x612, App Store / marketing image, iPad)
received: 2026-10-30
summary: >
  An iPad marketing image. Headline copy sits above an iPad showing a city
  map in the Wild Frontier skin, with floating skin chips.
pipeline: screenshots
processed: true
claims:
  - id: KC-009
    statement: >
      The marketing copy reads "Your city, but reskinned by video games." /
      "A full-screen canvas. Twelve worlds to walk through. Same streets
      underneath.", with a "Runs on iPad" badge and the footer
      "MapShifter · Built for iPad".
    status: fact
    confidence: 95
    evidence_ids: [EVD-003]
    investigation: business-vision
  - id: KC-010
    statement: >
      The Wild Frontier skin renders land in sepia/beige, water in dark
      navy, buildings in tan/brown blocks and POIs as small dark round
      icons, with a search field across the top of the map.
    status: fact
    confidence: 90
    evidence_ids: [EVD-003]
    investigation: feature-inventory
  - id: KC-011
    statement: >
      Skins are shown as pill-shaped chips holding a round icon and an
      uppercase name ("WILD FRONTIER", "NEON CITY").
    status: fact
    confidence: 90
    evidence_ids: [EVD-003]
    investigation: feature-inventory
```

---

## EVD-004

```yaml
id: EVD-004
type: screenshot
source: reference/image-1.png (248x537, in-app iPhone screenshot, Manhattan)
received: 2026-10-30
summary: >
  The main map screen on iPhone, showing Manhattan in the Old Wild Frontier
  II skin with the full control chrome visible.
pipeline: screenshots
processed: true
claims:
  - id: KC-012
    statement: >
      Main-screen chrome observed: top-left, a skin selector showing the
      current skin's logo ("Old Wild Frontier II"), a dropdown chevron and
      a small orange badge; top-right, a speech-bubble button and a
      character-portrait avatar button; below them, a "Search places..."
      field and a weather chip ("8°" / "Weather"); on the right edge, a
      vertical stack of compass, zoom +, zoom −, locate-me and settings
      (gear); bottom-right, an "i" info button.
    status: fact
    confidence: 90
    evidence_ids: [EVD-004]
    investigation: feature-inventory
  - id: KC-013
    statement: >
      POIs are drawn as white round markers with dark category glyphs
      (e.g. food/drink, pharmacy, landmark), each carrying a small coloured
      corner badge (orange, yellow, purple).
    status: fact
    confidence: 85
    evidence_ids: [EVD-004]
    investigation: feature-inventory
    notes: What the badge colours mean is unknown (Q-06).
  - id: KC-014
    statement: >
      The map shows a blue round marker with a house glyph (a saved "home"
      place) and a separate, stylised location marker for the user.
    status: inference
    confidence: 65
    evidence_ids: [EVD-004]
    investigation: feature-inventory
  - id: KC-015
    statement: >
      Area labels use a skin-specific spaced uppercase serif face (e.g.
      "MANHATTAN ISLAND", "ROOSEVELT ISLAND"). Some label text may be
      reworded in-theme, not just restyled.
    status: assumption
    confidence: 45
    evidence_ids: [EVD-004, EVD-009]
    investigation: hidden-business-rules
    notes: >
      The restyled typography is observed. The rewording is not confirmed:
      EVD-009 says labels are "relabeled in each skin's typography".
  - id: KC-016
    statement: >
      The map is full-bleed under the status bar, with the controls
      floating over it. The reference app has no tab bar or bottom
      navigation on the main screen.
    status: fact
    confidence: 90
    evidence_ids: [EVD-004]
    investigation: user-journeys
```

---

## EVD-005

```yaml
id: EVD-005
type: screenshot
source: reference/image-2.png (230x498, App Store screenshot "Pick a world")
received: 2026-10-30
summary: >
  A store screenshot titled "The Skin Collection", with two phones: a dark
  neon skin and a grey 3D city with trees.
pipeline: screenshots
processed: true
claims:
  - id: KC-017
    statement: >
      The copy reads "THE SKIN COLLECTION" / "Pick a world. Walk inside it."
      / "Four hand-crafted styles. More dropping monthly."
    status: fact
    confidence: 95
    evidence_ids: [EVD-005]
    investigation: business-vision
  - id: KC-018
    statement: >
      One skin renders a pitched (tilted) camera with 3D-extruded grey
      buildings and green tree clusters ("MANHATTAN").
    status: fact
    confidence: 90
    evidence_ids: [EVD-005]
    investigation: feature-inventory
  - id: KC-019
    statement: >
      One skin uses a dark navy/indigo palette with bright accents and a
      white arrow-style location marker, consistent with the "Cybershock
      2099" (neon/grid) skin.
    status: inference
    confidence: 65
    evidence_ids: [EVD-005, EVD-009]
    investigation: feature-inventory
```

---

## EVD-006

```yaml
id: EVD-006
type: screenshot
source: reference/image-3.png (230x498, App Store screenshot "One swipe")
received: 2026-10-30
summary: >
  A store screenshot showing the same street in four horizontal bands, one
  skin per band, each labelled.
pipeline: screenshots
processed: true
claims:
  - id: KC-020
    statement: >
      The copy reads "SAME STREET, FOUR REALITIES." / "One swipe. Whole new
      world." The four bands are labelled WILD FRONTIER, BLOCKY WORLD,
      WASTELAND and STREET LIFE.
    status: fact
    confidence: 95
    evidence_ids: [EVD-006]
    investigation: feature-inventory
  - id: KC-021
    statement: >
      Observed skin palettes: Wild Frontier is sepia; Blocky World is
      saturated green with pixel texture; Wasteland is monochrome green on
      black with glow; Street Life is light grey and white with blue water
      and bold black label plates.
    status: fact
    confidence: 85
    evidence_ids: [EVD-006]
    investigation: feature-inventory
  - id: KC-022
    statement: >
      Skins can be switched with a swipe gesture on the map, as well as
      through the skin selector (KC-012).
    status: inference
    confidence: 60
    evidence_ids: [EVD-006, EVD-004]
    investigation: user-journeys
    notes: >
      "One swipe" may be marketing language for switching quickly, not a
      literal gesture. Unconfirmed (Q-05).
  - id: KC-023
    statement: >
      Skin names change over time. Marketing names (Wild Frontier,
      Wasteland, Blocky World, Street Life, Neon City) differ from current
      in-app and listing names (Old Wild Frontier II, Wastefield 4, Voxel
      Realm, Great Street Empire..., Cybershock 2099).
    status: inference
    confidence: 75
    evidence_ids: [EVD-003, EVD-004, EVD-006, EVD-008, EVD-009]
    investigation: hidden-business-rules
```

---

## EVD-007

```yaml
id: EVD-007
type: screenshot
source: reference/image-4.png (1047x673, App Store page, Accessibility and Information sections)
received: 2026-10-30
summary: >
  A capture of the App Store listing's Accessibility and Information
  panels.
pipeline: screenshots
processed: true
claims:
  - id: KC-024
    statement: >
      The reference app declares these accessibility features: VoiceOver,
      Larger Text, Dark Interface, Differentiate Without Color Alone,
      Sufficient Contrast, Reduced Motion.
    status: fact
    confidence: 100
    evidence_ids: [EVD-007, EVD-008]
    investigation: business-vision
    notes: >
      This is a non-functional requirement. It also matters for
      technical-architecture, because skins must stay legible and
      colour-independent.
  - id: KC-025
    statement: >
      Store facts: seller Filipp Bazun; category Navigation; size 121.9 MB;
      requires iOS 18.0 or later; English plus 9 more languages; age rating
      4+; © 2026 Filipp Bazun.
    status: fact
    confidence: 100
    evidence_ids: [EVD-007]
    investigation: business-vision
```

---

## EVD-008

```yaml
id: EVD-008
type: competitor
source: https://apps.apple.com/us/app/mapshifter-stylized-game-map/id6762314031 (read 2026-10-30)
received: 2026-10-30
summary: >
  The App Store listing: description, feature list, version history
  1.0 (2026-04-23) to 1.0.34 (2026-10), privacy labels, ratings.
pipeline: competitor
processed: true
claims:
  - id: KC-026
    statement: >
      The listing is "MapShifter: Stylized Game Map", subtitle "Aesthetic
      minimap GPS, retro". The app is free, and the listing shows no in-app
      purchases.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008]
    investigation: business-vision
  - id: KC-027
    statement: >
      The app has no accounts ("No accounts. Install, open, go."), no ads,
      and no server of its own that logs user location.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008, EVD-009]
    investigation: hidden-business-rules
  - id: KC-028
    statement: >
      The app states it is not affiliated with, endorsed by, or sponsored
      by any game studio, publisher or franchise referenced.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008, EVD-009]
    investigation: hidden-business-rules
  - id: KC-029
    statement: >
      Listed features: live skin switching without losing the active route;
      turn-by-turn navigation for driving, walking and cycling; place
      search over OpenStreetMap data; offline map downloads; a journey
      tracker (visited countries, history, streaks, achievements); Apple
      Watch companion; CarPlay with themed map, route, search and guidance;
      Home Screen widgets showing a themed mini-map.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008]
    investigation: feature-inventory
  - id: KC-030
    statement: >
      Features added after launch, per version history: voice guidance,
      route choices (alternatives), Fog of War mode, a driving camera with
      map following, "Zoom with Speed" and "Navigation Zoom" settings,
      automatic arrival detection, faster rerouting, an End Route button,
      a miles/feet units setting, Now Playing, iCloud sync, offline map
      persistence and deletion, and trip sharing from CarPlay.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008]
    investigation: feature-inventory
  - id: KC-031
    statement: >
      Skins listed at 1.0.3: Old Wild Frontier II, Great Street Empire: SA,
      Great Street Empire V, Voxel Realm, Cybershock 2099, Wastefield 4.
      Velocity Rush: Neon Heat was added in 1.0.25 and Maze Muncher in
      1.0.31. Great Street Empire V became the default for new installs in
      1.0.30. A skin named "Web-Slinger: Symbiote" appears in the 1.0.2
      notes and not afterwards.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008]
    investigation: feature-inventory
  - id: KC-032
    statement: >
      Privacy labels: usage data (product interaction) for analytics, and
      diagnostics (crash, performance) for app functionality. Neither is
      linked to the user.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008]
    investigation: hidden-business-rules
  - id: KC-033
    statement: >
      The app ships in 10 languages: English, French, German, Italian,
      Japanese, Korean, Portuguese, Russian, Simplified Chinese, Spanish.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008, EVD-007]
    investigation: business-vision
  - id: KC-034
    statement: >
      The listing rates the app 4.9/5 from 15 ratings. Reviews praise the
      free price, CarPlay and map smoothness.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008]
    investigation: business-vision
  - id: KC-035
    statement: >
      The navigation session is the most fragile area of the reference app.
      Release notes repeatedly fix arrival detection, turn banners,
      rerouting, zoom behaviour during navigation, and offline-map deletion
      and persistence.
    status: inference
    confidence: 70
    evidence_ids: [EVD-008]
    investigation: technical-debt
  - id: KC-036
    statement: >
      The reference app ships very frequently (about 34 patch releases in
      six months, 1.0 to 1.0.34), and new skins are a recurring release
      driver.
    status: fact
    confidence: 90
    evidence_ids: [EVD-008]
    investigation: business-vision
```

---

## EVD-009

```yaml
id: EVD-009
type: competitor
source: https://mapshifter.com/ (read 2026-10-30)
received: 2026-10-30
summary: >
  The reference app's marketing site: pitch, skin list with taglines,
  features, privacy stance, tech stack attribution, platform status.
pipeline: competitor
processed: true
claims:
  - id: KC-037
    statement: >
      Pitch: "Your city, but rewritten by video games." / "Same streets.
      Same GPS. Whole different vibe." The skins are described as cosmetic,
      layered on a working maps engine.
    status: fact
    confidence: 90
    evidence_ids: [EVD-009]
    investigation: business-vision
  - id: KC-038
    statement: >
      The reference app is built on OpenStreetMap (data), MapLibre (map
      rendering) and OSRM (routing).
    status: fact
    confidence: 90
    evidence_ids: [EVD-009]
    investigation: technical-architecture
  - id: KC-039
    statement: >
      Skin taglines: Original (default mascot style); Old Wild Frontier II
      "sepia · serif · dust"; Great Street Empire V "neon noir · slick ·
      sun"; Cybershock 2099 "neon · grid · rain"; Voxel Realm "pixel ·
      cubed · lush"; Wastefield 4 "pip · glow · radiation"; Great Street
      Empire: SA "graffiti · bass · 90s".
    status: fact
    confidence: 90
    evidence_ids: [EVD-009]
    investigation: feature-inventory
  - id: KC-040
    statement: >
      Each skin has its own navigation "vehicle" arrow (e.g. horse,
      minecart, sedan), and search results are shown in the skin's
      typography.
    status: fact
    confidence: 90
    evidence_ids: [EVD-009]
    investigation: feature-inventory
  - id: KC-041
    statement: >
      Offline downloads are per city and include the skins, so a skin can
      be switched while offline.
    status: fact
    confidence: 85
    evidence_ids: [EVD-009, EVD-008]
    investigation: hidden-business-rules
  - id: KC-042
    statement: >
      Location stays on-device. It is sent to OSM-based search and routing
      services only when the user uses them. Analytics exclude search text,
      destinations, routes and precise location.
    status: fact
    confidence: 90
    evidence_ids: [EVD-009]
    investigation: hidden-business-rules
  - id: KC-043
    statement: >
      The site states the skins are original art and typography, not copies
      of game maps.
    status: fact
    confidence: 90
    evidence_ids: [EVD-009]
    investigation: hidden-business-rules
  - id: KC-044
    statement: The site gives iOS 17 or later as the minimum OS.
    status: fact
    confidence: 60
    evidence_ids: [EVD-009]
    investigation: business-vision
    superseded_by: KC-025
    notes: >
      Conflicts with the store's "iOS 18.0 or later" (EVD-007). The store
      is authoritative for install requirements. Kept per OV-000.
  - id: KC-045
    statement: >
      The site lists Android as "Android Soon", with no date.
    status: fact
    confidence: 90
    evidence_ids: [EVD-009]
    investigation: business-vision
  - id: KC-046
    statement: >
      The site does not mention the weather chip seen in-app (KC-012).
      Weather's data source is unknown.
    status: fact
    confidence: 85
    evidence_ids: [EVD-009, EVD-004]
    investigation: technical-architecture
```

---

## Synthesis claims (inferences across evidence)

These claims are drawn from the evidence items above by reasoning, so none
can be a `fact` (`OV-000` §4). They are attached to the evidence they rest
on. They belong to the evidence items cited, but are grouped here so that
inference stays visibly separate from observation.

```yaml
claims:
  - id: KC-047
    statement: >
      The reference app is client-only, with no backend of its own. It
      relies on third-party OSM-ecosystem services for tiles, search and
      routing, plus an analytics/crash SDK.
    status: inference
    confidence: 75
    evidence_ids: [EVD-008, EVD-009]
    investigation: technical-architecture
    notes: The tile source and the search/geocoding service are not named (Q-04).
  - id: KC-048
    statement: >
      A skin is a bundle of: a vector map style (colours, layers, 3D
      extrusion on/off), fonts, a POI icon set, a location/vehicle marker,
      a logo/chip icon and UI accent colours. Switching skins swaps the
      style without touching map position or navigation state.
    status: inference
    confidence: 70
    evidence_ids: [EVD-004, EVD-005, EVD-006, EVD-008, EVD-009]
    investigation: data-model
    superseded_by: KC-121
  - id: KC-049
    statement: >
      Candidate core entities: Skin; Place (OSM POI / search result);
      SavedPlace (e.g. home); Route (mode, alternatives, steps);
      NavigationSession; OfflineRegion; Trip / journey history;
      VisitedCountry; Achievement / streak; Settings (units, navigation
      zoom, zoom with speed, fog of war, voice).
    status: inference
    confidence: 65
    evidence_ids: [EVD-004, EVD-008, EVD-009]
    investigation: data-model
    superseded_by: KC-121
  - id: KC-050
    statement: >
      Candidate bounded contexts: Map & Skins (rendering, styling);
      Search (places, geocoding); Routing & Navigation (route planning,
      guidance, voice, rerouting, arrival); Offline (region download and
      storage); Journey (trips, visited countries, streaks, achievements,
      fog of war); Platform Surfaces (widget, watch, car).
    status: inference
    confidence: 65
    evidence_ids: [EVD-008, EVD-009]
    investigation: domain-discovery
    superseded_by: KC-126
  - id: KC-051
    statement: >
      Candidate domain events: SkinChanged (consumed by Map, Navigation
      marker, widget); RouteStarted / RerouteRequested /
      ArrivalDetected / RouteEnded (produced by Navigation, consumed by
      Journey); LocationUpdated (consumed by Navigation, Journey, Fog of
      War); OfflineRegionDownloaded / Deleted.
    status: inference
    confidence: 60
    evidence_ids: [EVD-008, EVD-009]
    investigation: domain-discovery
    superseded_by: KC-126
    notes: >
      This is the OV-001 cross-cutting check for events. No event catalogue
      exists in the evidence, so these are inferred from features only.
  - id: KC-052
    statement: >
      "Fog of War" mode obscures map areas the user has not visited, built
      from journey history.
    status: assumption
    confidence: 50
    evidence_ids: [EVD-008]
    investigation: hidden-business-rules
    notes: Inferred from the name alone. Behaviour is unobserved (Q-07).
  - id: KC-053
    statement: >
      Of the reference app's iOS-only surfaces, these map to Android:
      CarPlay to Android Auto, Apple Watch to Wear OS, Home Screen widget
      to an Android app widget, iCloud sync to an Android equivalent.
      Each is a separate scope decision for this project.
    status: inference
    confidence: 80
    evidence_ids: [EVD-008, EVD-001]
    investigation: recommendations
  - id: KC-054
    statement: >
      Free public instances of OSM services are typically governed by
      fair-use policies, so the zero-spend constraint (KC-002) makes the
      choice of tile, search and routing providers a load-bearing
      architecture decision, not an implementation detail.
    status: inference
    confidence: 70
    evidence_ids: [EVD-001, EVD-009]
    investigation: technical-architecture
    notes: >
      The provider-policy part rests on general knowledge, not on logged
      evidence. It needs verifying against each provider's current terms
      in M3 (OV-004).
  - id: KC-055
    statement: >
      Replicating the reference app's behaviour, layout and feature set is
      a different thing from copying its assets. Its skin names and logos
      (e.g. the "Old Wild Frontier II" lockup) are MapShifter's own work,
      and they deliberately evoke third-party game franchises (KC-006,
      KC-028, KC-043). A portfolio replica is safest as a credited,
      clearly separate app: its own name, its own skin names and art, and
      a visible "inspired by MapShifter" attribution. It should not ship
      MapShifter's logos, screenshots, store copy or name.
    status: inference
    confidence: 70
    evidence_ids: [EVD-001, EVD-004, EVD-008, EVD-009]
    investigation: recommendations
    notes: >
      Surfaced as Q-01. The owner accepted it and went further, to concept
      only (KC-057).
```

---

## EVD-010

```yaml
id: EVD-010
type: conversation
source: Owner answers to Q-01–Q-03 in the Oriveda setup session, 2026-10-30
received: 2026-10-30
summary: >
  The owner narrows the project from replicating MapShifter to building an
  original app on its concept alone. Initial scope is the phone app,
  extendable later to Wear OS and Android Auto. Distribution is through
  the owner's existing, already-paid Google Play developer account.
pipeline: vision
processed: true
claims:
  - id: KC-056
    statement: >
      The project builds an original Android app on MapShifter's concept
      (real-world maps reskinned in video-game-inspired styles). It is not
      a replica of MapShifter.
    status: fact
    confidence: 100
    evidence_ids: [EVD-010]
    investigation: business-vision
  - id: KC-057
    statement: >
      Everything beyond the concept is the project's own: the app name,
      skins, art, UI layout, features and flows. MapShifter is credited as
      the inspiration for the concept.
    status: fact
    confidence: 100
    evidence_ids: [EVD-010, EVD-001]
    investigation: business-vision
  - id: KC-058
    statement: >
      The app is published on Google Play through the owner's existing
      developer account. The one-time registration fee is already paid, so
      Play distribution adds no cost under KC-002.
    status: fact
    confidence: 100
    evidence_ids: [EVD-010]
    investigation: business-vision
  - id: KC-059
    statement: >
      The initial scope is the Android phone app only.
    status: fact
    confidence: 100
    evidence_ids: [EVD-010]
    investigation: business-vision
  - id: KC-060
    statement: >
      The design must stay extendable to Wear OS and Android Auto, which
      may be planned later but are not built now.
    status: fact
    confidence: 100
    evidence_ids: [EVD-010]
    investigation: technical-architecture
  - id: KC-061
    statement: >
      No preview video or iOS screen recording of the reference app can be
      obtained. Its user journeys will remain unobserved.
    status: fact
    confidence: 100
    evidence_ids: [EVD-010]
    investigation: user-journeys
  - id: KC-062
    statement: >
      Because the project's UI and flows are its own (KC-057), user
      journeys are designed, not discovered. They will be authored in this
      project's Domain and Feature specifications (M5/M6). The unobserved
      reference journeys (KC-061) therefore no longer block Discovery.
    status: inference
    confidence: 85
    evidence_ids: [EVD-010]
    investigation: user-journeys
  - id: KC-063
    statement: >
      Claims about the reference app (EVD-003–EVD-009) now serve as concept
      and market evidence, not requirements. They show what the concept
      looks like in a shipped product, that it can be built on a free open
      stack (KC-038), and which areas proved fragile (KC-035). None of them
      binds this project's design unless adopted explicitly.
    status: inference
    confidence: 85
    evidence_ids: [EVD-010, EVD-008, EVD-009]
    investigation: recommendations
  - id: KC-064
    statement: >
      Publishing on Google Play brings obligations that a sideloaded
      portfolio build would not. These include a privacy policy and Data
      safety declaration, a content rating, Play's target-API-level rules,
      map-data attribution in the app (e.g. OpenStreetMap's ODbL credit),
      and a store listing that does not use MapShifter's name or
      game-franchise trademarks in a way that implies affiliation.
    status: inference
    confidence: 75
    evidence_ids: [EVD-010, EVD-009]
    investigation: business-vision
    notes: >
      Rests on general knowledge of Play and OSM policy, not on logged
      evidence. To verify against current policy text in M3/M4.
  - id: KC-065
    statement: >
      MapShifter has announced its own Android version (KC-045). This app
      will therefore be published on Play in a category where the concept's
      originator is expected to arrive. That makes a distinct name,
      identity and listing, plus clear credit, more important.
    status: inference
    confidence: 80
    evidence_ids: [EVD-010, EVD-009]
    investigation: recommendations
```

---

## EVD-011

```yaml
id: EVD-011
type: conversation
source: Owner's Discussion reply on DISC-BUSINESS-VISION v0.1.0, 2026-11-02
received: 2026-11-02
summary: >
  The owner confirms the investigation's interpretations, then sets the
  budget horizon, success measure, product posture, NFRs, skin rules,
  personal-data storage options and the server, and introduces the app's
  utility feature: a location-based arrival alarm.
pipeline: vision
processed: true
claims:
  - id: KC-066
    statement: >
      The primary audience is people reviewing the owner's portfolio. Play
      Store users are secondary. The owner confirms the other
      interpretations in DISC-BUSINESS-VISION v0.1.0 as correct.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: business-vision
  - id: KC-067
    statement: >
      After the MVP, the app is maintained, publicly available and usable.
      It is not a frozen demo.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: business-vision
  - id: KC-068
    statement: >
      The app stays free of cost to run until it passes 300 downloads.
      Tech stack and methodology choices must defer any spending until
      then. The budget is revisited after that, and no budget is presumed
      before it.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: business-vision
    notes: Refines KC-002 by adding a horizon to the zero-spend rule.
  - id: KC-069
    statement: >
      Success means a published app that works correctly, complies with
      Play's rules and provides real utility.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: business-vision
  - id: KC-070
    statement: >
      Skinned maps must feel as smooth as native Google Maps or Apple Maps.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: business-vision
    notes: >
      This is a non-functional requirement with no number attached. It
      needs measurable targets in Standards (M4), such as frame rate while
      panning and zooming, and time to first render.
  - id: KC-071
    statement: >
      A game inspiration whose map is 3D is used only if 3D rendering is
      feasible for it. Otherwise that inspiration is dropped.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: feature-inventory
  - id: KC-072
    statement: >
      Explore-to-reveal is an opt-in toggle available on every skin. When
      it is on, parts of the map are revealed as the user explores them.
      When it is off, the whole map is visible.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: feature-inventory
  - id: KC-073
    statement: >
      The record of visited and explored places may be stored locally as
      GeoJSON or in a server database. The choice is open.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: data-model
  - id: KC-074
    statement: >
      Wanted features: accessibility options; offline support comparable to
      Google Maps; saved parking spots; and marked locations named in
      gaming terminology (e.g. waypoint, quest marker), with the terms
      sourced from common gaming usage.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: feature-inventory
  - id: KC-075
    statement: >
      Product posture: free, no ads, user accounts, a backend of the
      project's own, and location logging.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: hidden-business-rules
    notes: >
      This differs from the reference app on accounts, backend and
      location logging (KC-027, KC-042). Allowed by KC-063.
  - id: KC-076
    statement: >
      Offline maps are a goal. The app is English-only.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: business-vision
  - id: KC-077
    statement: >
      Accessibility options are in scope, even though the answer to the
      NFR question named only offline maps. The owner listed accessibility
      options earlier in the same message.
    status: inference
    confidence: 75
    evidence_ids: [EVD-011]
    investigation: business-vision
    superseded_by: KC-103
    notes: To confirm with the owner.
  - id: KC-078
    statement: >
      No franchise-referencing names or marks appear in the project's
      identity: the app name, skin names, logos, store listing or in-app
      text. The games listed in EVD-012 are design references only.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011, EVD-012]
    investigation: business-vision
  - id: KC-079
    statement: >
      Utility feature, the arrival alarm: it alerts the user by location as
      they approach a destination, instead of at an estimated time. Its
      purpose is to let the user sleep through overnight travel despite
      delays. The user sets the trigger distance manually (the example
      given is 10 km). Multiple alarms are possible.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: feature-inventory
  - id: KC-080
    statement: >
      The alarm must not depend on the route actually taken. The owner's
      example: on a trip from A to B via either C or D, an alarm set at C
      never fires if the vehicle goes via D. The alarm must account for
      both location and distance.
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: hidden-business-rules
  - id: KC-081
    statement: >
      The backend runs on the owner's current VM (see EVD-013).
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: technical-architecture
  - id: KC-082
    statement: >
      Research of free data providers is delegated to the agent (Q-04).
    status: fact
    confidence: 100
    evidence_ids: [EVD-011]
    investigation: technical-architecture
```

---

## EVD-012

```yaml
id: EVD-012
type: other
source: reference/image-5.png (625x413, owner-supplied table of game inspirations)
received: 2026-11-02
summary: >
  The owner's list of ten games that inspire the map skins, each paired
  with its most distinctive geographic feature.
pipeline: vision
processed: true
claims:
  - id: KC-083
    statement: >
      Skin inspirations and their distinctive features: Red Dead Redemption
      2 (natural geography); Cyberpunk 2077 (vertical urban design); Zelda:
      BOTW (exploration-driven geography); GTA San Andreas (regional
      diversity); Death Stranding (terrain and infrastructure); Subnautica
      (3D underwater geography); Assassin's Creed Odyssey (archipelago
      geography); Minecraft (procedural world generation); Hollow Knight
      (interconnected underground topology); PUBG (large-scale tactical
      geography).
    status: fact
    confidence: 100
    evidence_ids: [EVD-012]
    investigation: feature-inventory
  - id: KC-084
    statement: >
      Some inspirations rest on data that is weak or missing in
      OpenStreetMap-derived vector tiles. Subnautica's underwater 3D needs
      bathymetry. Hollow Knight's underground topology has only 2D
      tunnel/subway flags. Under KC-071, these two are the likeliest to
      drop or to be reinterpreted in 2D. 3D buildings (Cyberpunk 2077,
      Minecraft) and terrain (Death Stranding, RDR2) look feasible.
    status: inference
    confidence: 65
    evidence_ids: [EVD-012, EVD-011, EVD-014]
    investigation: technical-architecture
    notes: >
      Rests on general knowledge of the OpenMapTiles schema and MapLibre's
      building-extrusion and terrain features. To be verified by a
      rendering spike in M3.
```

---

## EVD-013

```yaml
id: EVD-013
type: other
source: Inspection of the owner's VM (uname, free, df, OCI instance metadata, listening ports), 2026-11-02
received: 2026-11-02
summary: >
  Resources and existing services on the VM that KC-081 names as the
  server.
pipeline: repository
processed: true
claims:
  - id: KC-085
    statement: >
      The VM is an Oracle Cloud VM.Standard.A1.Flex (ARM64, aarch64) in
      ap-mumbai-1, with 2 OCPUs and 12 GB RAM. About 9.2 GB of the RAM is
      in use, and about 2.4 GB is available. Its 96 GB disk has 31 GB
      free. It runs Ubuntu 24.04, and Docker, PostgreSQL (localhost:5432)
      and nginx (ports 80/443) are already running alongside other
      services.
    status: fact
    confidence: 95
    evidence_ids: [EVD-013]
    investigation: technical-architecture
  - id: KC-086
    statement: >
      The VM is shared with other workloads. It can host a small API, a
      database and static region map files. It cannot host a world-scale
      tile set (the planet build is about 120 GB, KC-094), a global
      geocoder, or a global routing engine within about 2.4 GB of free RAM.
    status: inference
    confidence: 80
    evidence_ids: [EVD-013, EVD-021]
    investigation: technical-architecture
```

---

## EVD-014 to EVD-021: free data-provider research (Q-04)

All were read on 2026-11-02 with the fetch tool (model-extracted digest),
so claims are capped at 90. Each policy can change and must be re-checked
before launch.

```yaml
- id: EVD-014
  type: other
  source: https://openfreemap.org/
  pipeline: other
  claims:
    - id: KC-087
      statement: >
        OpenFreeMap: free vector tiles with no API key and no stated
        request limits. Commercial use is allowed. The schema is
        OpenMapTiles. Offline app downloads are allowed up to 3,000 tiles
        or 50 MB per download, with at most 4 parallel requests and a
        unique User-Agent. Attribution is required. There is no SLA. It
        can be self-hosted.
      status: fact
      confidence: 90
      evidence_ids: [EVD-014]
      investigation: technical-architecture
- id: EVD-015
  type: other
  source: https://operations.osmfoundation.org/policies/nominatim/
  pipeline: other
  claims:
    - id: KC-088
      statement: >
        Nominatim public API: at most 1 request per second, counted across
        all of an app's users combined. Client-side autocomplete is
        forbidden. An identifying User-Agent is required, results must be
        cached, and a caching proxy is recommended.
      status: fact
      confidence: 90
      evidence_ids: [EVD-015]
      investigation: technical-architecture
- id: EVD-016
  type: other
  source: https://github.com/Project-OSRM/osrm-backend/wiki/Demo-server
  pipeline: other
  claims:
    - id: KC-089
      statement: >
        OSRM demo server: reasonable, non-commercial use only, at most 1
        request per second. It offers car, foot and bike profiles, with no
        uptime or update guarantees.
      status: fact
      confidence: 90
      evidence_ids: [EVD-016]
      investigation: technical-architecture
- id: EVD-017
  type: other
  source: https://photon.komoot.io/
  pipeline: other
  claims:
    - id: KC-090
      statement: >
        Photon public API: supports search-as-you-type. It is fair use,
        with heavy use throttled, no availability guarantee, and terms that
        may change. It is open source and can be self-hosted.
      status: fact
      confidence: 90
      evidence_ids: [EVD-017]
      investigation: technical-architecture
- id: EVD-018
  type: other
  source: https://open-meteo.com/en/terms
  pipeline: other
  claims:
    - id: KC-091
      statement: >
        Open-Meteo free API: non-commercial use only, at 10,000 calls a
        day, 5,000 an hour and 600 a minute, under a CC-BY 4.0
        attribution licence. Apps without ads or subscriptions count as
        non-commercial.
      status: fact
      confidence: 90
      evidence_ids: [EVD-018]
      investigation: technical-architecture
- id: EVD-019
  type: other
  source: https://support.google.com/googleplay/android-developer/answer/9799150
  pipeline: other
  claims:
    - id: KC-092
      statement: >
        Play background-location policy: background location is allowed
        only for core functionality. An app declares exactly one
        location-based feature, and declaring several leads to rejection.
        The declaration needs a video of 30 seconds or less and an in-app
        prominent disclosure shown before the permission prompt. Foreground
        use is preferred; a foreground service must start from a user
        action and end right after it.
      status: fact
      confidence: 90
      evidence_ids: [EVD-019]
      investigation: hidden-business-rules
- id: EVD-020
  type: other
  source: https://support.google.com/googleplay/android-developer/answer/13327111
  pipeline: other
  claims:
    - id: KC-093
      statement: >
        Play account-deletion policy: an app that lets users create
        accounts must offer an in-app path to delete the account and its
        data, plus a web link where deletion can be requested without the
        app. The link goes in the Data safety form.
      status: fact
      confidence: 90
      evidence_ids: [EVD-020]
      investigation: hidden-business-rules
- id: EVD-021
  type: other
  source: https://docs.protomaps.com/basemaps/downloads
  pipeline: other
  claims:
    - id: KC-094
      statement: >
        Protomaps: a planet PMTiles basemap of about 120 GB (zoom 0–15)
        under ODbL. `pmtiles extract` cuts a region, and each extra zoom
        level roughly doubles the file size. Hotlinking the download URLs
        is discouraged.
      status: fact
      confidence: 85
      evidence_ids: [EVD-021]
      investigation: technical-architecture
```

## Synthesis claims, round 2 (2026-11-02)

```yaml
claims:
  - id: KC-095
    statement: >
      The arrival alarm is route-agnostic if it fires on the device's
      distance to the destination (a radius around B), not on passing a
      point along the way (C). Straight-line distance needs no routing and
      no network, so it keeps working through low-coverage stretches at
      night. An alarm on an intermediate point (C) is inherently
      route-dependent. If offered at all, it should be labelled that way,
      or allow "any of these points".
    status: inference
    confidence: 85
    evidence_ids: [EVD-011]
    investigation: hidden-business-rules
  - id: KC-096
    statement: >
      Play allows one declared background-location feature (KC-092). The
      arrival alarm is this app's strongest candidate for core
      functionality. If it runs as a foreground service that the user
      starts (persistent notification, ending on arrival), it may not need
      background location at all. Location logging or explore-to-reveal
      while the app is closed would then have no declared feature to rest
      on. So "location logging" (KC-075) should record only while the app
      is in use or an alarm or navigation session is active.
    status: inference
    confidence: 80
    evidence_ids: [EVD-019, EVD-011]
    investigation: hidden-business-rules
    superseded_by: KC-101
    notes: >
      This is High-tier under ADR-0005, because it is security- and
      policy-bearing. It needs the owner's agreement and a Constitution Law.
  - id: KC-097
    statement: >
      Accounts plus a backend plus location logging (KC-075) add these
      obligations: in-app and web account deletion (KC-093), Data safety
      disclosure of location collection, a privacy policy URL, and TLS on
      the API. Free hosting exists for the static pages (e.g. GitHub
      Pages).
    status: inference
    confidence: 80
    evidence_ids: [EVD-011, EVD-019, EVD-020]
    investigation: hidden-business-rules
  - id: KC-098
    statement: >
      Because the publisher and VM are in India, India's Digital Personal
      Data Protection Act 2023 likely applies to stored location data. It
      requires consent, purpose limitation and erasure on request. Its
      rules on map boundaries may also constrain how the app depicts
      India's borders.
    status: assumption
    confidence: 50
    evidence_ids: [EVD-013, EVD-011]
    investigation: hidden-business-rules
    notes: General knowledge only, not legal advice. To check before launch.
  - id: KC-099
    statement: >
      Zero-spend provider set that fits KC-068 at the ~300-download scale:
      OpenFreeMap tiles for online maps and city-sized offline packs
      (KC-087); Photon for typeahead search (KC-090), with Nominatim for
      reverse geocoding at ≤1 req/s (KC-088); the OSRM demo server for
      routing (KC-089); Open-Meteo for weather (KC-091). Search, routing
      and weather calls pass through a caching, rate-limiting proxy on the
      VM. That keeps aggregate traffic within each policy and lets a
      provider be swapped without an app release. The arrival alarm needs
      none of these services at run time (KC-095).
    status: inference
    confidence: 75
    evidence_ids: [EVD-014, EVD-015, EVD-016, EVD-017, EVD-018, EVD-013]
    investigation: technical-architecture
    notes: >
      This is a recommendation for M3/OV-004, not a decision. The weakest
      links are the OSRM demo's "non-commercial, reasonable" clause and
      Photon's throttling. The fallback once a budget exists (KC-068) is
      self-hosting region extracts on a larger machine. Offline packs
      larger than 50 MB (e.g. a whole region) need a self-hosted region
      PMTiles file on the VM (KC-094, about 31 GB free).
  - id: KC-100
    statement: >
      A mandatory sign-up wall would cost the primary audience (KC-066):
      reviewers who install to try the app. Accounts should be optional,
      with a guest mode that keeps data on-device and syncs once the user
      signs in.
    status: inference
    confidence: 70
    evidence_ids: [EVD-011]
    investigation: user-journeys
    superseded_by: KC-102
    notes: To confirm with the owner.
```

---

## EVD-022

```yaml
id: EVD-022
type: conversation
source: Owner decisions on Q-10–Q-12, the availability target and the freeze, 2026-11-02
received: 2026-11-02
summary: >
  The owner approves freezing DISC-BUSINESS-VISION and tells the agent to
  proceed with its recommendations on the open questions. The owner also
  accepts the proposed backend availability target.
pipeline: vision
processed: true
claims:
  - id: KC-101
    statement: >
      Location logging is limited to while the app is in use or a
      user-started arrival-alarm or navigation session is running. Nothing
      is logged while the app is closed and idle.
    status: fact
    confidence: 95
    evidence_ids: [EVD-022, EVD-019]
    investigation: hidden-business-rules
    notes: >
      The owner adopted the KC-096 recommendation in general terms ("proceed
      with your recommendations"), not word for word, hence 95.
  - id: KC-102
    statement: >
      Accounts are optional. A guest mode keeps data on-device, and signing
      in syncs it to the backend.
    status: fact
    confidence: 95
    evidence_ids: [EVD-022]
    investigation: user-journeys
    notes: Adopts KC-100 through the owner's general approval.
  - id: KC-103
    statement: >
      Accessibility options are in scope.
    status: fact
    confidence: 95
    evidence_ids: [EVD-022, EVD-011]
    investigation: business-vision
    notes: >
      Adopts KC-077 through the owner's general approval. KC-077 was the
      only position the agent had put forward on this question.
  - id: KC-104
    statement: >
      Backend availability target: best effort. The arrival alarm, offline
      maps and saved places must all work while the backend is
      unreachable.
    status: fact
    confidence: 100
    evidence_ids: [EVD-022]
    investigation: technical-architecture
  - id: KC-105
    statement: >
      The owner approved freezing DISC-BUSINESS-VISION at v0.2.0 content,
      released as v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-022]
    investigation: business-vision
```

---

## EVD-023

```yaml
id: EVD-023
type: conversation
source: Owner instruction on the review workflow, 2026-11-02
received: 2026-11-02
summary: >
  The owner delegates review and approval of Oriveda artifacts to an owner
  proxy agent. The proxy runs on Opus 5.5, argues with the drafting agent
  over multiple rounds until they agree, and pings the owner only for
  critical matters. Implementation is paused until the owner explicitly
  approves it. A comprehensive summary artifact is due once the Oriveda
  steps are done.
pipeline: vision
processed: true
claims:
  - id: KC-106
    statement: >
      An owner proxy agent (Opus 5.5) reviews and approves specifications
      on the owner's behalf, in rounds with the drafting agent until they
      agree. It escalates to the owner only for critical matters. The
      mechanism and escalation rules are set out in ADR-0001.
    status: fact
    confidence: 100
    evidence_ids: [EVD-023]
    investigation: recommendations
  - id: KC-107
    statement: >
      Implementation (M8) does not begin without the owner's explicit
      approval.
    status: fact
    confidence: 100
    evidence_ids: [EVD-023]
    investigation: recommendations
  - id: KC-108
    statement: >
      Once all Oriveda steps before implementation are done, the owner
      receives one comprehensive artifact summarising everything.
    status: fact
    confidence: 100
    evidence_ids: [EVD-023]
    investigation: recommendations
```

---

## EVD-024

```yaml
id: EVD-024
type: conversation
source: Owner-proxy review of DISC-FEATURE-INVENTORY, rounds 1–3, 2026-11-02 (ADR-0001)
received: 2026-11-02
summary: >
  The owner proxy reviewed DISC-FEATURE-INVENTORY over three rounds. It
  requested 6 + 2 MUST changes and 17 SHOULD changes, all applied, and
  approved v0.3.0, frozen as v1.0.0. There were no escalations. Main
  changes it drove: checkpoint alarms removed from the MVP (they
  reintroduce route dependence); neutral codenames; offline search;
  alarm Play/platform compliance; a distinct "location lost" alert in
  place of a false arrival; and the one-trip-session rule for multiple
  alarms.
pipeline: vision
processed: true
claims:
  - id: KC-109
    statement: >
      DISC-FEATURE-INVENTORY v1.0.0 is approved by the owner proxy on the
      owner's behalf (ADR-0001), with no escalations.
    status: fact
    confidence: 100
    evidence_ids: [EVD-024]
    investigation: feature-inventory
  - id: KC-110
    statement: >
      Open for hidden-business-rules: (1) the arrival distance used when
      an alarm is armed inside its radius; (2) whether location collected
      by the trip-session foreground service may also grow explored cells
      and the journal (secondary use under Play's foreground-service and
      prominent-disclosure rules).
    status: fact
    confidence: 100
    evidence_ids: [EVD-024]
    investigation: hidden-business-rules
  - id: KC-111
    statement: >
      Open for technical-architecture: a free elevation (DEM) source
      without a billing account for hillshade and 3D terrain. If none
      exists, terrain-sepia ships without hillshade and topo-mono is
      dropped.
    status: fact
    confidence: 100
    evidence_ids: [EVD-024]
    investigation: technical-architecture
```

---

## EVD-025

```yaml
id: EVD-025
type: repository
source: This repository and the GitHub API (repos/VedantJoshi23/mpbMap), observed 2026-11-02
received: 2026-11-02
summary: >
  A second observation of the repository after M1 work began. knowledge/
  is no longer empty; this supersedes that part of EVD-002's summary
  (EVD-002 itself is not edited).
pipeline: repository
processed: true
claims:
  - id: KC-112
    statement: >
      The GitHub repository VedantJoshi23/mpbMap is public.
    status: fact
    confidence: 100
    evidence_ids: [EVD-025]
    investigation: repo-structure
  - id: KC-113
    statement: >
      The Oriveda submodule at .oriveda-framework/ is pinned at commit
      a62b657.
    status: fact
    confidence: 100
    evidence_ids: [EVD-025]
    investigation: repo-structure
  - id: KC-114
    statement: >
      knowledge/ holds the evidence log, the frozen DISC- investigations,
      ADR-0001 and manifest.yaml. Oriveda's validator passes in target
      mode (--root) with 0 errors.
    status: fact
    confidence: 100
    evidence_ids: [EVD-025]
    investigation: repo-structure
  - id: KC-115
    statement: >
      reference/ holds five MapShifter store and in-app images (copyright
      Filipp Bazun, KC-025), the owner's inspiration table and info.md. As
      of 2026-11-02 it also has a credit and ownership notice
      (reference/README.md). The repository has no LICENSE file.
    status: fact
    confidence: 100
    evidence_ids: [EVD-025]
    investigation: repo-structure
```

---

## EVD-026

```yaml
id: EVD-026
type: conversation
source: Owner-proxy reviews, 2026-11-02 (ADR-0001). DISC-REPO-STRUCTURE rounds 1-2; DISC-HIDDEN-BUSINESS-RULES round 1
received: 2026-11-02
summary: >
  The proxy approved DISC-REPO-STRUCTURE for freezing, with its Q1 (the
  public third-party images and the project licence) escalated to the
  owner. In round 1 of DISC-HIDDEN-BUSINESS-RULES it escalated the map
  boundaries and the applicability of DPDP right away, because they
  constrain the M3 tile source and the M2 Laws. It answered that
  hidden-business-rules Q2 keeps R18 as an opt-in.
pipeline: vision
processed: true
claims:
  - id: KC-116
    statement: >
      DISC-REPO-STRUCTURE v1.0.0 is approved by the owner proxy (ADR-0001).
      Q1a (third-party images in the public reference/) and Q1b (the
      project licence) are escalated to the owner and pending.
    status: fact
    confidence: 100
    evidence_ids: [EVD-026]
    investigation: repo-structure
  - id: KC-117
    statement: >
      Escalated to the owner and pending: (a) how map boundaries are drawn
      (OSM as-is, an India-compliant layer, or no country boundary lines
      at all; the proxy recommends none); (b) whether the app is designed
      as if India's DPDP Act applies (the proxy recommends yes).
    status: fact
    confidence: 100
    evidence_ids: [EVD-026]
    investigation: hidden-business-rules
  - id: KC-118
    statement: >
      A disclosed, double opt-in secondary use of trip-session location for
      reveal is acceptable under Play's foreground-service and
      prominent-disclosure rules.
    status: assumption
    confidence: 55
    evidence_ids: [EVD-019, EVD-026]
    investigation: hidden-business-rules
    notes: >
      Play's text (KC-092) does not address secondary use of
      foreground-service location directly. Fallback if Play objects:
      reveal grows only while the app is in use.
```

---

## EVD-027

```yaml
id: EVD-027
type: conversation
source: Owner-proxy review of DISC-HIDDEN-BUSINESS-RULES round 2, 2026-11-02 (ADR-0001)
received: 2026-11-02
summary: >
  The proxy approved DISC-HIDDEN-BUSINESS-RULES for freezing with its Q1
  (KC-117) open, on condition that the downstream dependency is recorded
  and DISC-FEATURE-INVENTORY C12 is revised to match R18. It added a
  non-blocking stale-trip safeguard (R24).
pipeline: vision
processed: true
claims:
  - id: KC-119
    statement: >
      DISC-HIDDEN-BUSINESS-RULES v1.0.0 and DISC-FEATURE-INVENTORY v1.0.1
      (C12 narrowed: the journal uses in-use location only) are approved
      by the owner proxy (ADR-0001). KC-117 blocks the freeze of the M2
      Constitution and the M3 tile-provider decision.
    status: fact
    confidence: 100
    evidence_ids: [EVD-027]
    investigation: hidden-business-rules
```

---

## EVD-028

```yaml
id: EVD-028
type: conversation
source: Owner-proxy reviews, 2026-11-02 (ADR-0001). DISC-USER-JOURNEYS rounds 1-3; DISC-HIDDEN-BUSINESS-RULES v1.1.0; DISC-DATA-MODEL round 1
received: 2026-11-02
summary: >
  The proxy approved DISC-USER-JOURNEYS (freeze v1.0.0) and the
  DISC-HIDDEN-BUSINESS-RULES v1.1.0 revision. Both required a
  direct-boot-aware interrupted-trip alert, because an overnight restart
  leaves the phone locked. v1.1.0 also extends R21 erasure to the raw
  location log. Process note: a revision to a Frozen spec is reviewed as a
  draft before it is marked Frozen. The proxy answered the data model's
  Q1: a 30-day, on-device, clearable raw location log.
pipeline: vision
processed: true
claims:
  - id: KC-120
    statement: >
      DISC-USER-JOURNEYS v1.0.0 and DISC-HIDDEN-BUSINESS-RULES v1.1.0
      (R25 with direct boot, R26, R21 extended to raw location) are
      approved by the owner proxy (ADR-0001).
    status: fact
    confidence: 100
    evidence_ids: [EVD-028]
    investigation: user-journeys
  - id: KC-121
    statement: >
      The project's own data model (DISC-DATA-MODEL) replaces the
      reference-app entity inferences: Trip and Alarm live on the device
      only, in device-protected storage; the raw LocationFix log is a
      30-day on-device rolling log; Codex and explored cells sync; the
      server holds only the synced entities and Account.
    status: inference
    confidence: 70
    evidence_ids: [EVD-028, EVD-024, EVD-027]
    investigation: data-model
```

---

## EVD-029 to EVD-031: elevation, renderer and TLS research (KC-111)

```yaml
- id: EVD-029
  type: other
  source: https://registry.opendata.aws/terrain-tiles/ (read 2026-11-02, fetch digest)
  pipeline: other
  claims:
    - id: KC-122
      statement: >
        AWS Terrain Tiles (Mapzen/Tilezen) is a global bare-earth elevation
        tile set in the public S3 bucket elevation-tiles-prod, accessible
        with no AWS account. Attribution follows the tilezen/joerd
        attribution document.
      status: fact
      confidence: 85
      evidence_ids: [EVD-029]
      investigation: technical-architecture
      notes: >
        The tile encodings (e.g. terrarium) and the URL pattern were not
        shown on the fetched page. To be confirmed in the M3 spike.
- id: EVD-030
  type: other
  source: MapLibre style spec terrain page; MapLibre newsletters Dec 2025 and Feb 2026 (web search 2026-11-02)
  pipeline: other
  claims:
    - id: KC-123
      statement: >
        3D terrain is listed as unsupported on MapLibre Native Android and
        is still in progress (roadmap issue #252, December 2025). Hillshade
        from raster-dem sources is supported, with extra hillshade
        algorithms merged by February 2026. MapLibre Android 13 defaults to
        a Vulkan renderer, with an OpenGL ES variant available.
      status: fact
      confidence: 75
      evidence_ids: [EVD-030]
      investigation: technical-architecture
      notes: Search digest. The current release must be checked in M3.
- id: EVD-031
  type: other
  source: Read-only inspection of the VM's nginx configuration, 2026-11-02
  pipeline: repository
  claims:
    - id: KC-124
      statement: >
        nginx on the VM already terminates TLS with Let's Encrypt
        certificates for several of the owner's existing domains and
        subdomains. The hostnames are deliberately not recorded in this
        public repository (DISC-REPO-STRUCTURE hygiene rule).
      status: fact
      confidence: 95
      evidence_ids: [EVD-031]
      investigation: technical-architecture
```

---

## EVD-032

```yaml
id: EVD-032
type: conversation
source: Owner-proxy reviews, 2026-11-02 (ADR-0001). DISC-DATA-MODEL round 2; DISC-DOMAIN-DISCOVERY round 1
received: 2026-11-02
summary: >
  The proxy approved DISC-DATA-MODEL, which is frozen with a minimal DP
  record (TripBootRecord, no coordinates). It requested changes to
  DISC-DOMAIN-DISCOVERY: the demo trip runs in a sandbox, BC1 owns
  alerting, erasure crosses into BC2, five events were missing, a
  Platform Surfaces context is reserved, and the reference-app context
  claims are superseded.
pipeline: vision
processed: true
claims:
  - id: KC-125
    statement: >
      DISC-DATA-MODEL v1.0.0 is approved by the owner proxy (ADR-0001).
    status: fact
    confidence: 100
    evidence_ids: [EVD-032]
    investigation: data-model
  - id: KC-126
    statement: >
      The project's own bounded contexts and domain events
      (DISC-DOMAIN-DISCOVERY) replace the reference-app inferences:
      BC1 Trip & Alarms (core, UI-independent, owns alerting) through
      BC10 Provider Gateway, with a reserved Platform Surfaces context.
    status: inference
    confidence: 65
    evidence_ids: [EVD-032, EVD-028]
    investigation: domain-discovery
```

---

## EVD-033

```yaml
id: EVD-033
type: conversation
source: Owner-proxy reviews, 2026-11-02 (ADR-0001). DISC-DOMAIN-DISCOVERY round 2; DISC-TECHNICAL-ARCHITECTURE round 1
received: 2026-11-02
summary: >
  The proxy approved DISC-DOMAIN-DISCOVERY for freeze. On
  DISC-TECHNICAL-ARCHITECTURE it required: the device-store row to match
  the Frozen data model, and abuse protection for the gateway, with Play
  Integrity flagged as a commercial free tier. It reframed the domain
  question as owner input batched with Q-08, not a rule-4 escalation.
pipeline: vision
processed: true
claims:
  - id: KC-127
    statement: >
      DISC-DOMAIN-DISCOVERY v1.0.0 is approved by the owner proxy
      (ADR-0001).
    status: fact
    confidence: 100
    evidence_ids: [EVD-033]
    investigation: domain-discovery
  - id: KC-128
    statement: >
      Pending owner input, to be asked together with Q-08 (the app name
      and package): which of the owner's existing domains hosts the API
      subdomain. Interim default: GitHub Pages for the static pages.
    status: fact
    confidence: 100
    evidence_ids: [EVD-033]
    investigation: technical-architecture
```

---

## EVD-034

```yaml
id: EVD-034
type: conversation
source: Owner-proxy (successor #2) reviews, 2026-11-02 (ADR-0001); the agent's owner batch sent the same day
received: 2026-11-02
summary: >
  The proxy approved DISC-TECHNICAL-ARCHITECTURE, DISC-TECHNICAL-DEBT and
  DISC-RECOMMENDATIONS, which completes the ten M1 investigations. Its key
  finding: a force-stop or OEM deep clean is a residual silent-failure
  path, recorded honestly as a known limit (TD6), with a late-detection
  safeguard proposed for M3.
pipeline: vision
processed: true
claims:
  - id: KC-129
    statement: >
      DISC-TECHNICAL-ARCHITECTURE v1.0.0, DISC-TECHNICAL-DEBT v1.0.0 and
      DISC-RECOMMENDATIONS v1.0.0 are approved by the owner proxy
      (ADR-0001). All ten M1 investigations are Frozen.
    status: fact
    confidence: 100
    evidence_ids: [EVD-034]
    investigation: recommendations
  - id: KC-130
    statement: >
      On 2026-11-02 the agent sent the owner one batch of pending decisions:
      KC-116 (the reference images and the licence), KC-117 (boundaries and
      DPDP), Q-08 (the app name and Play package), KC-128 (the API domain)
      and OV-002's three owner-only Constitution choices (rigor level, AI
      collaboration mode, architecture ambition), each with a
      recommendation.
    status: fact
    confidence: 100
    evidence_ids: [EVD-034]
    investigation: recommendations
```

---

## EVD-035

```yaml
id: EVD-035
type: conversation
source: Owner-proxy (successor #2) review of CONST-CORE rounds 1-2, 2026-11-02 (ADR-0001)
received: 2026-11-02
summary: >
  The proxy approved CONST-CORE v0.2.0 in substance: the philosophy and
  Laws 1-14. Changes it drove: Law 5 narrowed to raw location logs, with
  the transient provider-query clause; route-aware refinement may only
  fire an alarm earlier; new Law 13 (core boundaries) and Law 14 (the
  alarm is accessible); Law 12 reduced to whatever the owner's KC-117
  answer adds.
pipeline: vision
processed: true
claims:
  - id: KC-131
    statement: >
      CONST-CORE Laws 1-14 are approved in substance by the owner proxy
      (ADR-0001). The freeze is pending: the owner's answers to the
      sections 2-4 choices (KC-130), KC-116 and KC-117, and the owner's
      own sign-off (ADR-0001 rule 3).
    status: fact
    confidence: 100
    evidence_ids: [EVD-035]
    investigation: recommendations
```

---

## EVD-036

```yaml
id: EVD-036
type: conversation
source: Owner answers to the KC-130 decision batch, 2026-11-02
received: 2026-11-02
summary: >
  The owner settles the reference images, the licence, DPDP, rigor level,
  AI collaboration mode and architecture ambition. The owner leans toward
  OSM's own borders but asks why the agent recommended none before
  confirming. The owner proposes the name "Orimap". The owner has no
  domain, and asks whether the package name refers to the Play account
  name.
pipeline: vision
processed: true
claims:
  - id: KC-132
    statement: >
      The MapShifter images stay in the public reference/, with the credit
      notice, because they show the concept inspiration (KC-116 Q1a: option
      (a)).
    status: fact
    confidence: 100
    evidence_ids: [EVD-036]
    investigation: repo-structure
  - id: KC-133
    statement: >
      The project's own code and art are licensed under Apache-2.0
      (KC-116 Q1b). The reference images are excluded through NOTICE.
    status: fact
    confidence: 100
    evidence_ids: [EVD-036]
    investigation: repo-structure
  - id: KC-134
    statement: >
      Design as if India's DPDP Act 2023 applies (KC-117 b: yes).
    status: fact
    confidence: 100
    evidence_ids: [EVD-036]
    investigation: hidden-business-rules
  - id: KC-135
    statement: >
      Constitution owner choices (OV-002): rigor level Production-grade; AI
      collaboration mode Principal Engineer; architecture ambition Modular
      Monolith.
    status: fact
    confidence: 100
    evidence_ids: [EVD-036]
    investigation: recommendations
  - id: KC-136
    statement: >
      The owner has no domain (KC-128). The API host must be domain-free
      or use a free subdomain service.
    status: fact
    confidence: 100
    evidence_ids: [EVD-036]
    investigation: technical-architecture
  - id: KC-137
    statement: >
      Pending owner confirmation: map borders (the owner leans toward OSM
      as-is, KC-117 a); the app name "Orimap" (Q-08); the Play package
      name.
    status: fact
    confidence: 100
    evidence_ids: [EVD-036]
    investigation: business-vision
```

---

## EVD-037 to EVD-038: naming and boundary-data checks (2026-11-02)

```yaml
- id: EVD-037
  type: other
  source: Web search for "Orimap" app (2026-11-02)
  pipeline: competitor
  claims:
    - id: KC-138
      statement: >
        An existing iOS/iPad App Store app is named "OriMap: Your Map
        Diary": a map-based memory journal, free with in-app purchases,
        whose policies are hosted at lineash.github.io. The search did not
        cover Play Store availability.
      status: fact
      confidence: 80
      evidence_ids: [EVD-037]
      investigation: business-vision
- id: EVD-038
  type: other
  source: https://openmaptiles.org/schema/ boundary layer (2026-11-02, fetch digest)
  pipeline: other
  claims:
    - id: KC-139
      statement: >
        The OpenMapTiles boundary layer carries `disputed` (0/1),
        `disputed_name` (e.g. IndianClaim-North,
        IndianClaimwesternKashmir, PakistaniClaim, ChineseClaim, Demchok)
        and `claimed_by` (the ISO2 code of the country that wants to see
        the line) for country boundaries (admin_level 2). A map style can
        therefore hide disputed lines, or show a specific country's
        claimed view, at no extra cost.
      status: fact
      confidence: 85
      evidence_ids: [EVD-038]
      investigation: technical-architecture
      notes: >
        Whether OpenFreeMap's tiles carry these fields unchanged (KC-087
        says "unmodified OpenMapTiles") is to be verified in M3 spike S2
        or S4.
```

---

## EVD-039

```yaml
id: EVD-039
type: conversation
source: Owner-proxy (successor #2) review, 2026-11-02 (ADR-0001). CONST-CORE v0.4.0; draft revisions to Frozen DISC-DATA-MODEL, DISC-TECHNICAL-ARCHITECTURE and DISC-TECHNICAL-DEBT
received: 2026-11-02
summary: >
  The proxy approved CONST-CORE v0.4.0. The freeze still waits on the
  owner's boundary answer and sign-off. It also approved, as drafts before
  application, the v1.1.0 revisions of DISC-DATA-MODEL (wider consent),
  DISC-TECHNICAL-ARCHITECTURE (no-domain hosting with a GitHub Pages
  bootstrap file) and DISC-TECHNICAL-DEBT (TD16, DDNS hostname risk).
pipeline: vision
processed: true
claims:
  - id: KC-140
    statement: >
      CONST-CORE v0.4.0 is approved by the owner proxy. The freeze is
      pending the owner's boundary answer (KC-137), then a short proxy
      confirmation and the owner's sign-off (ADR-0001 rule 3).
    status: fact
    confidence: 100
    evidence_ids: [EVD-039]
    investigation: recommendations
  - id: KC-141
    statement: >
      DISC-DATA-MODEL v1.1.0, DISC-TECHNICAL-ARCHITECTURE v1.1.0 and
      DISC-TECHNICAL-DEBT v1.1.0 are approved by the owner proxy as
      reviewed draft revisions of Frozen specs (ADR-0001).
    status: fact
    confidence: 100
    evidence_ids: [EVD-039]
    investigation: technical-architecture
```

---

## EVD-040

```yaml
id: EVD-040
type: conversation
source: Owner answers on borders, name and package, 2026-11-02
received: 2026-11-02
summary: >
  The owner chooses no border drawing. The owner asks for name suggestions
  rooted in a historic phenomenon, person or ritual, and will pick one.
  The package is io.github.vedantjoshi23.<name>, once the name is
  confirmed.
pipeline: vision
processed: true
claims:
  - id: KC-142
    statement: >
      Map boundaries: no boundary lines are drawn (KC-117 a: option iii).
      The agent applies it to administrative boundaries at every level,
      because disputed areas also affect sub-national lines. Coastlines and
      land use are unaffected.
    status: fact
    confidence: 95
    evidence_ids: [EVD-040]
    investigation: hidden-business-rules
    superseded_by: KC-144
    notes: >
      The owner said "no borders drawing". Applying it to every admin level
      is the agent's reading and is surfaced for confirmation.
  - id: KC-143
    statement: >
      The app name will be chosen by the owner from suggestions rooted in a
      historic phenomenon, person or ritual. The Play package is
      io.github.vedantjoshi23.<name>. "Orimap" is dropped because of the
      KC-138 collision.
    status: fact
    confidence: 95
    evidence_ids: [EVD-040]
    investigation: business-vision
```

---

## EVD-041

```yaml
id: EVD-041
type: conversation
source: Owner-proxy (successor #2) Law 12 confirmation round, 2026-11-02 (ADR-0001)
received: 2026-11-02
summary: >
  The proxy split KC-142 into the owner's fact and the agent's reading,
  widened the boundary clause to every map surface, and found no
  remaining substantive blocker to freezing CONST-CORE apart from the
  owner's sign-off, which must include confirming the every-level reading.
pipeline: vision
processed: true
claims:
  - id: KC-144
    statement: >
      The owner chose "no borders drawing" (KC-117 a: option iii).
    status: fact
    confidence: 100
    evidence_ids: [EVD-040]
    investigation: hidden-business-rules
  - id: KC-145
    statement: >
      KC-144 applies to administrative boundaries at every level, maritime
      included, on every map the app renders and every store-listing
      image, because disputed areas also affect sub-national lines.
    status: inference
    confidence: 90
    evidence_ids: [EVD-040, EVD-041, EVD-038]
    investigation: hidden-business-rules
    superseded_by: KC-149
    notes: Confirmed by the owner's rule-3 sign-off on CONST-CORE (pending).
  - id: KC-146
    statement: >
      CONST-CORE v0.5.0 (Laws 1-14, Architecture Review) is approved by the
      owner proxy. The only remaining freeze condition is the owner's own
      sign-off, including confirmation of KC-145 (ADR-0001 rule 3).
    status: fact
    confidence: 100
    evidence_ids: [EVD-041]
    investigation: recommendations
```

---

## EVD-042

```yaml
id: EVD-042
type: conversation
source: Owner decision and Constitution sign-off, 2026-11-02
received: 2026-11-02
summary: >
  The owner names the app Etak and instructs the agent to freeze the
  Constitution (ADR-0001 rule 3 sign-off).
pipeline: vision
processed: true
claims:
  - id: KC-147
    statement: >
      The app is named "Etak", after the Micronesian navigation technique
      (and the 1985 Etak Navigator). The Play package is
      io.github.vedantjoshi23.etak, which is permanent once published.
    status: fact
    confidence: 100
    evidence_ids: [EVD-042]
    investigation: business-vision
    superseded_by: KC-167
    notes: >
      Flagged to the owner before the choice: the historic Etak company's
      assets passed into the TomTom group, so a trademark may still be
      live. No Android app named Etak was found (search only).
  - id: KC-148
    statement: >
      The owner signs off CONST-CORE and instructs it to be frozen (v1.0.0).
    status: fact
    confidence: 100
    evidence_ids: [EVD-042]
    investigation: recommendations
  - id: KC-149
    statement: >
      No administrative boundary lines, at any level, maritime included,
      are drawn on any map the app renders or the store listing shows.
      Accepted by the owner through sign-off of CONST-CORE's Law 12 text,
      which states this scope.
    status: fact
    confidence: 95
    evidence_ids: [EVD-042, EVD-041]
    investigation: hidden-business-rules
    notes: >
      The owner did not restate the scope separately; it was accepted as
      part of the Law 12 text they signed off. It can be revisited by an
      amendment ADR.
```

---

## EVD-043

```yaml
id: EVD-043
type: conversation
source: Owner-proxy (successor #2) review of ARCH-SYSTEM rounds 1-2, 2026-11-02 (ADR-0001)
received: 2026-11-02
summary: >
  The proxy approved ARCH-SYSTEM. Changes it drove: single ownership of
  ConsentRecord (BC2); a direct-boot constraint so a cold process cannot
  crash before the R25 alert; feature api/ boundaries checkable in CI;
  per-context UI; one backend deployable; the L1-L14 conformance table.
pipeline: vision
processed: true
claims:
  - id: KC-150
    statement: >
      ARCH-SYSTEM v1.0.0 is approved by the owner proxy (ADR-0001). All
      sections are Frozen. Implementation still needs the owner's explicit
      approval (KC-107).
    status: fact
    confidence: 100
    evidence_ids: [EVD-043]
    investigation: technical-architecture
```

---

## EVD-044

```yaml
id: EVD-044
type: conversation
source: Owner answer to the OV-004 stack-freedom question, 2026-11-02
received: 2026-11-02
summary: >
  The owner chooses Hybrid stack freedom and delegates each per-layer
  approval to the owner proxy "after careful considerations". The owner
  accepts the constraint preferences the agent listed.
pipeline: vision
processed: true
claims:
  - id: KC-151
    statement: >
      OV-004 stack freedom: Hybrid. For each layer the agent compares 2-3
      production-grade options and recommends one, and the owner proxy
      approves it on the owner's behalf after careful review (ADR-0001).
      Constraint preferences: free and open-source first, well maintained,
      industry-standard with active communities, avoid vendor lock-in
      where practical, prefer self-hostable when mature, zero spend until
      300+ downloads (KC-068).
    status: fact
    confidence: 100
    evidence_ids: [EVD-044]
    investigation: technical-architecture
```

---

## EVD-045

```yaml
id: EVD-045
type: conversation
source: Owner-proxy (successor #2) technology decisions, ADR-0002 to ADR-0009, 2026-11-02 (ADR-0001, KC-151)
received: 2026-11-02
summary: >
  The proxy decided all eight technology ADRs and froze them now, with
  spike-confirmation clauses (a spike can only choose among named
  fallbacks). Key changes: insistent looping alarm audio (the FGS on the
  alarm stream, or FLAG_INSISTENT); a heartbeat-based watchdog; remote
  config limited to source endpoints, with bundled linted styles and a
  runtime boundary guard; persisted idempotent erasure; Keystore-wrapped
  refresh tokens. All choices are zero-spend. Flagged free tiers: Play
  Integrity, Oracle object storage, DuckDNS.
pipeline: vision
processed: true
claims:
  - id: KC-152
    statement: >
      ADR-0002 is decided and approved by the owner proxy under KC-151
      (Hybrid stack freedom) and Frozen at v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-045]
    investigation: technical-architecture
  - id: KC-153
    statement: >
      ADR-0003 is decided and approved by the owner proxy under KC-151
      (Hybrid stack freedom) and Frozen at v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-045]
    investigation: technical-architecture
  - id: KC-154
    statement: >
      ADR-0004 is decided and approved by the owner proxy under KC-151
      (Hybrid stack freedom) and Frozen at v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-045]
    investigation: technical-architecture
  - id: KC-155
    statement: >
      ADR-0005 is decided and approved by the owner proxy under KC-151
      (Hybrid stack freedom) and Frozen at v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-045]
    investigation: technical-architecture
  - id: KC-156
    statement: >
      ADR-0006 is decided and approved by the owner proxy under KC-151
      (Hybrid stack freedom) and Frozen at v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-045]
    investigation: technical-architecture
  - id: KC-157
    statement: >
      ADR-0007 is decided and approved by the owner proxy under KC-151
      (Hybrid stack freedom) and Frozen at v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-045]
    investigation: technical-architecture
  - id: KC-158
    statement: >
      ADR-0008 is decided and approved by the owner proxy under KC-151
      (Hybrid stack freedom) and Frozen at v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-045]
    investigation: technical-architecture
  - id: KC-159
    statement: >
      ADR-0009 is decided and approved by the owner proxy under KC-151
      (Hybrid stack freedom) and Frozen at v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-045]
    investigation: technical-architecture
```

---

## EVD-046

```yaml
id: EVD-046
type: conversation
source: Owner-proxy (successor #3) rounds 1-2, 2026-11-02 (ADR-0001). DISC-DATA-MODEL v1.2.0; the repair of commit b482fe8; M4 Standards
received: 2026-11-02
summary: >
  The proxy approved DISC-DATA-MODEL v1.2.0 (TripBootRecord heartbeat with
  a fail-safe reading). It found that the agent's revision script in
  commit b482fe8 had written a literal "\\1" over five lines of three
  Frozen files, deleting the TD15 row among them, and required a verbatim
  restoration as non-semantic patches. It also approved all twelve M4
  Standards after two rounds.
pipeline: vision
processed: true
claims:
  - id: KC-160
    statement: >
      DISC-DATA-MODEL v1.2.0 is approved by the owner proxy. The watchdog
      receiver lives in feature/trip/platform/boot; ARCH-SYSTEM §2 cites
      v1.1.0 and will be updated at its next revision.
    status: fact
    confidence: 100
    evidence_ids: [EVD-046]
    investigation: data-model
  - id: KC-161
    statement: >
      Lines lost in commit b482fe8 (a regex callback that inserted a
      literal backreference) were restored verbatim from b482fe8^:
      DISC-DATA-MODEL (2 lines, inside v1.2.0), DISC-TECHNICAL-ARCHITECTURE
      v1.1.1 (1 heading) and DISC-TECHNICAL-DEBT v1.1.1 (the TD15 row and
      1 heading). A repository-wide grep for backreferences is clean. The
      one-off script lived only in the scratchpad and is not reused.
    status: fact
    confidence: 100
    evidence_ids: [EVD-046]
    investigation: technical-debt
  - id: KC-162
    statement: >
      All twelve M4 Standards (STD-INDEX and STD-CODE through STD-SKINS)
      are approved by the owner proxy and Frozen at v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-046]
    investigation: recommendations
```

---

## EVD-047

```yaml
id: EVD-047
type: conversation
source: Owner-proxy (successor #3) round 3, 2026-11-02 (ADR-0001). ARCH-SYSTEM v1.1.0 draft; M5 domain specs
received: 2026-11-02
summary: >
  The proxy approved the ARCH-SYSTEM v1.1.0 revision, after reviewing it as
  a draft, and the twelve domain specs, allowing whole-spec freezes with
  spike clauses for TRIP (S3), MAP (S1) and OFFLINE (S4).
pipeline: vision
processed: true
claims:
  - id: KC-163
    statement: >
      ARCH-SYSTEM v1.1.0 is approved by the owner proxy and Frozen: core/config
      in the kernel with a non-user cache; ACRA ingest in BC10; app/ as the
      composition root, holding the port adapters; the erasure mechanism;
      the declared api-level dependencies.
    status: fact
    confidence: 100
    evidence_ids: [EVD-047]
    investigation: technical-architecture
  - id: KC-164
    statement: >
      All twelve M5 domain specifications (DOM-KERNEL through
      DOM-PLATFORM-SURFACES) are approved by the owner proxy and Frozen at
      v1.0.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-047]
    investigation: domain-discovery
```

---

## EVD-048

```yaml
id: EVD-048
type: conversation
source: Owner-proxy (successor #4) M6 review, rounds 1-2, 2026-11-02 (ADR-0001)
received: 2026-11-02
summary: >
  The proxy approved the twelve M6 features and four draft revisions of
  Frozen specs, after two rounds. Main changes it drove: both spec cards
  converted to full specs; FEAT-LOCAL-ERASURE and FEAT-PROVIDER-GATEWAY
  split out; snooze defined (a fixed 2 minutes, stays armed); the safety
  debug log given an owner; sync applied by the owning contexts;
  epoch-then-union for cells; the demo publishes no BC1 events; slices
  1-4 planned.
pipeline: vision
processed: true
claims:
  - id: KC-165
    statement: >
      Approved by the owner proxy, after review as drafts:
      DOM-TRIP v1.1.0 (snooze, the safety debug log, demo bus-silence);
      DOM-EXPLORATION v1.1.0 (applyRemote, the safety-log erasure part);
      DOM-CODEX v1.1.0 (applyRemote); ARCH-SYSTEM v1.2.0; DISC-DATA-MODEL
      v1.3.0 (SafetyLogEntry); STD-DATABASE v1.0.1 (7-day log retention).
    status: fact
    confidence: 100
    evidence_ids: [EVD-048]
    investigation: technical-architecture
  - id: KC-166
    statement: >
      All twelve M6 feature specifications are approved by the owner proxy
      and Frozen at v1.0.0. M6 Definition of Done: met. The Oriveda
      examples/ worked-example item is not applicable to the target
      project, because it is the framework's own deliverable (Oriveda
      ADR-0002) and the project cannot write into the submodule.
      Implementation, including spikes, still needs the owner's explicit
      M8 approval (KC-107).
    status: fact
    confidence: 100
    evidence_ids: [EVD-048]
    investigation: recommendations
```

---

## EVD-049

```yaml
id: EVD-049
type: conversation
source: Owner instruction, 2026-11-02 ("Let's rename the project to kairos. As Etak trademarks may cause trouble later")
received: 2026-11-02
summary: >
  The owner renames the app from Etak to Kairos because of the Etak
  trademark risk. Recorded as ADR-0010, which also serves as the
  CONST-CORE amendment record.
pipeline: vision
processed: true
claims:
  - id: KC-167
    statement: >
      The app is named "Kairos" (Greek: the opportune moment). The Play
      package is io.github.vedantjoshi23.kairos. Supersedes KC-147.
    status: fact
    confidence: 100
    evidence_ids: [EVD-049]
    investigation: business-vision
    notes: >
      A web search on 2026-11-02 found no Android maps or navigation app
      named Kairos. There is an F-Droid task planner "Kairos"
      (com.skohscripts.kairos) in a different category. A formal
      trademark check is still due before the Play listing.
```

---

## EVD-050

```yaml
id: EVD-050
type: conversation
source: Owner instruction "Proceed for M8.", 2026-11-02
received: 2026-11-02
summary: >
  The owner explicitly approves starting M8 implementation (ADR-0001 rule
  6; KC-107).
pipeline: vision
processed: true
claims:
  - id: KC-168
    statement: >
      The owner explicitly approved M8 implementation on 2026-11-02. The
      spikes and slices run in the order set by the Frozen features:
      spikes first, then slices 1 to 4.
    status: fact
    confidence: 100
    evidence_ids: [EVD-050]
    investigation: recommendations
```

---

## EVD-051 to EVD-052: M8 build environment and data spikes (2026-11-02)

```yaml
- id: EVD-051
  type: repository
  source: Inspection of the VM toolchain, 2026-11-02
  pipeline: repository
  claims:
    - id: KC-169
      statement: >
        The VM (aarch64) has OpenJDK 17, Docker and an authenticated gh
        CLI, but no Android SDK; the ANDROID_HOME path is stale. Android's
        aapt2 ships only as x86_64 for Linux, so APKs cannot be packaged
        on this VM. Pure-Kotlin modules build and test on the VM. Android
        modules build in GitHub Actions (ADR-0009). Spikes S1 and S3 need
        the owner's physical phone.
      status: fact
      confidence: 90
      evidence_ids: [EVD-051]
      investigation: technical-architecture
    - id: KC-170
      statement: >
        The VM's Docker and PostgreSQL (container jwel-data-postgres-1)
        belong to the owner's other project. Any Kairos database or role
        must be created only with care and the owner's awareness at slice 3
        or 4. Nothing is touched in slices 1 and 2.
      status: fact
      confidence: 95
      evidence_ids: [EVD-051]
      investigation: technical-architecture
- id: EVD-052
  type: other
  source: Live checks of the OpenFreeMap planet TileJSON, AWS Terrain Tiles and the Maven h3 4.5.1 jar, 2026-11-02
  pipeline: other
  claims:
    - id: KC-171
      statement: >
        Spike S2 and S4 data checks:
        - The OpenFreeMap planet TileJSON serves z0-14 vector tiles. Its
          `boundary` layer carries admin_level, disputed, claimed_by and
          maritime; its `building` layer carries render_height and
          render_min_height; attribution is OpenFreeMap, OpenMapTiles and
          OSM.
        - AWS Terrain Tiles serve 256-pixel terrarium PNGs at
          elevation-tiles-prod.s3.amazonaws.com/terrarium/{z}/{x}/{y}.png,
          with no account needed.
      status: fact
      confidence: 95
      evidence_ids: [EVD-052]
      investigation: technical-architecture
      notes: Verifies KC-139 and the URL/encoding gap in KC-122.
    - id: KC-172
      statement: >
        Spike S5 partial: h3-java 4.5.1 bundles native libraries for
        android-arm and android-arm64, but not android-x86/x86_64. Physical
        phones are covered; emulators need the ADR-0006 pure-JVM fallback,
        with golden-ID parity.
      status: fact
      confidence: 95
      evidence_ids: [EVD-052]
      investigation: technical-architecture
```

---

## EVD-053

```yaml
id: EVD-053
type: repository
source: GitHub Actions run 41430378886 on branch m8/slice-1, 2026-11-02
received: 2026-11-02
summary: >
  Slice 1 builds green in CI: the spec validator, the skin lint, 57 JVM
  domain tests, an Android debug APK build with unit tests and the Law 3
  manifest check, and the gitleaks secret scan. Five known gaps against
  Frozen Standards are logged as DIV-001 to DIV-005.
pipeline: repository
processed: true
claims:
  - id: KC-173
    statement: >
      Slice 1 (FEAT-ARRIVAL-ALARM, FEAT-LOCATION-CONSENT, FEAT-SKINNED-MAP
      with one 2D skin) compiles into a debug APK in CI, with all JVM
      domain tests passing and no ACCESS_BACKGROUND_LOCATION in the merged
      manifest. It is not yet verified on a device (spikes S1 and S3,
      docs/spikes/DEVICE-CHECKLIST.md).
    status: fact
    confidence: 95
    evidence_ids: [EVD-053]
    investigation: technical-architecture
```

---

## EVD-054

```yaml
id: EVD-054
type: repository
source: Owner report "The android app kept crashing without any warnings" (2026-11-02); CI emulator runs 41433288754 and 41434763589
received: 2026-11-02
summary: >
  The slice-1 APK crashed on every launch. A new emulator smoke test
  reproduced it: a PatternSyntaxException from the unescaped "}" in
  ConfigResolver's placeholder regex. Desktop Java accepts it; Android's
  ICU regex rejects it. It ran during Hilt injection, before any UI.
  Fixed and covered by a regression test. At the owner's request, error
  boundaries were added: a crash report shown on the next launch, map
  and style error cards, lazy config injection, and safety-path failures
  converted to a loud R25 alert.
pipeline: repository
processed: true
claims:
  - id: KC-174
    statement: >
      The launch crash is fixed. The emulator smoke test (API 34) launches
      MainActivity, which stays resumed for 10 s with no recorded error,
      and logcat shows no MapLibre errors (run 41434763589). JVM-only tests
      cannot catch Android-runtime differences, so the emulator job is now
      a permanent CI gate.
    status: fact
    confidence: 95
    evidence_ids: [EVD-054]
    investigation: technical-debt
  - id: KC-175
    statement: >
      The owner asked that crashes never be silent (error boundaries). This
      is consistent with Law 1 and STD-CODE rule 5. Crash reports are kept
      on the device without location (Law 8) until ACRA-to-backend ships in
      slice 3.
    status: fact
    confidence: 100
    evidence_ids: [EVD-054]
    investigation: hidden-business-rules
```

---

## EVD-055

```yaml
id: EVD-055
type: conversation
source: Owner messages "We can build on the different skins and UI" and "Or we can simulate moving for dev mode", 2026-11-02; CI run 41437944430
received: 2026-11-02
summary: >
  The owner directed work toward the skins and UI before testing on the
  device, and proposed a dev-mode movement simulator. Built: three more
  original MVP skins (vertical-night and cube-3d in 3D, tactical-grid with
  a live grid), live skin switching that keeps the camera, a derived 2D
  fallback (low-RAM default plus a toggle), labelled shape markers, a
  trip banner, and a debug-only simulator. All CI jobs are green,
  including the emulator launch.
pipeline: vision
processed: true
claims:
  - id: KC-176
    statement: >
      A debug-build-only movement simulator lives in BC2 (Law 13). It feeds
      synthetic fixes along a straight line to the trip destination at 30,
      100 or 300 km/h into the real fix stream, and is inert in release
      builds (BuildConfig.DEBUG). It is not the J12 demo trip and is never
      used as Play FGS declaration evidence (STD-COMPLIANCE rule 1).
    status: fact
    confidence: 100
    evidence_ids: [EVD-055]
    investigation: hidden-business-rules
  - id: KC-177
    statement: >
      The four MVP skins (terrain-sepia, vertical-night, cube-3d,
      tactical-grid) are bundled, CI-linted and boundary-free. The 3D skins
      fall back to a derived flat style. Display names are working
      codenames until the owner chooses public names (ADR-0001 rule 4).
      The 3D roster and fps thresholds still await spike S1 on a device.
    status: fact
    confidence: 95
    evidence_ids: [EVD-055]
    investigation: feature-inventory
```

---

## EVD-056

```yaml
id: EVD-056
type: conversation
source: Owner device reports on a Nothing A142 (Android 16), 2026-12-09, including an Ahmedabad to Ankleshwar trip; adb over an SSH tunnel to the device (boot reason, rollback state, saved crash report); tile fetches from tiles.openfreemap.org
received: 2026-12-09
summary: >
  First field use of slice 1. The trip alarm worked over a real journey,
  and killing the app raised the "Trip alarm interrupted" alert as
  designed. The owner saw a phone reboot; the device's only reboot since
  2026-11-07 is reason "reboot,rollback_staged_install" on 2026-11-24, a
  Google Play system update rollback, not Kairos. Three bugs were found
  and fixed: a false "followFixes" crash report, the map going blank
  beyond z14, and a 2D/3D toggle that never moved the camera. The tile
  endpoint was pinned to a dated planet version; it now uses TileJSON.
pipeline: repository
processed: true
claims:
  - id: KC-178
    statement: >
      Kairos holds only normal app permissions and cannot reboot the
      device. The reboot the owner saw matches the 2026-11-24 Play system
      update rollback (persist.sys.boot.reason.history), which Android
      triggers only on failures of updated system modules.
    status: fact
    confidence: 90
    evidence_ids: [EVD-056]
    investigation: technical-debt
  - id: KC-179
    statement: >
      Catching a coroutine CancellationException is a defect: runCatching
      around a Compose effect recorded LeftCompositionCancellationException
      (a normal cancel) as a crash. Error boundaries must rethrow
      cancellation.
    status: fact
    confidence: 100
    evidence_ids: [EVD-056]
    investigation: technical-debt
  - id: KC-180
    statement: >
      OpenFreeMap returns empty tiles above z14. A substituted tile
      template must declare maxzoom 14 so the renderer overzooms; without
      it the map is blank from z15. The dated planet path is retired as
      new versions ship, so the built-in endpoint is the TileJSON URL
      https://tiles.openfreemap.org/planet, which names the current
      version and zoom range. StyleGuard accepts either form.
    status: fact
    confidence: 95
    evidence_ids: [EVD-056]
    investigation: technical-architecture
  - id: KC-181
    statement: >
      For 3D skins the toggle drives the camera: 3D tilts to 55 degrees
      and zooms to at least 15.5 so the buildings show; 2D sets tilt 0 and
      disables tilt gestures. App start never moves the camera.
    status: fact
    confidence: 90
    evidence_ids: [EVD-056]
    investigation: feature-inventory
```

---

## EVD-057

```yaml
id: EVD-057
type: repository
source: UI overhaul increment 1 (docs/ux/UX-BRIEF.md) on the owner's Nothing A142 over adb, 2026-12-09; CI runs 48291163250 and 48291608756
received: 2026-12-09
summary: >
  The production UI overhaul (UX-01 to UX-13 and UX-16) builds and runs on the
  device. Device checks found four defects, all fixed: the splash exit animation
  crashed when the app started without a launcher icon (null icon view); the
  location disclosure opened behind the arm-trip sheet's window; a skin switch
  zoomed the camera in (FEAT-SKINNED-MAP keeps the camera); and the status-bar
  icons stayed light over light skins. CI debug builds now share a fixed debug
  key, so each build installs over the last.
pipeline: repository
processed: true
claims:
  - id: KC-182
    statement: >
      The prominent location disclosure must render in its own top-level window
      (a full-screen dialog). Drawn in the activity window it can sit under a
      bottom sheet, unseen, which would break STD-COMPLIANCE rule 2.
    status: fact
    confidence: 100
    evidence_ids: [EVD-057]
    investigation: hidden-business-rules
  - id: KC-183
    statement: >
      A skin switch keeps the camera centre and zoom and only changes tilt; the
      2D/3D button alone zooms in to 15.5 so 3D buildings show. Status-bar icon
      colour follows the skin's land luminance (cut-off 0.179) and is re-applied
      on every composition, because sheets reset it.
    status: fact
    confidence: 90
    evidence_ids: [EVD-057]
    investigation: feature-inventory
  - id: KC-184
    statement: >
      On the device (2026-12-09), a 600 m simulated trip with a 0.3 km alarm
      rang on the alarm stream and posted the arrival alert. With the phone in
      use, Android showed it as a heads-up, not the full-screen activity; the
      full-screen alarm opens from it and on the lock screen. The alarm screen
      read "Within 300 m of Dropped pin", Dismiss stopped the sound, and the
      session ended once every alarm was dismissed. The Law 14 manual pass
      (TalkBack, lock screen, 200% font, tap guard) still needs a person and is
      a gate before any Play submission.
    status: fact
    confidence: 95
    evidence_ids: [EVD-057]
    investigation: technical-debt
```

---

## EVD-058

```yaml
id: EVD-058
type: conversation
source: >
  Owner messages, 2026-12-10, relayed verbatim by the coordinating session.
  (1) "The alarm worked perfectly. ... Afterwards I found some things. First
  there should be a navigation pathway, drop pin search features, multiple
  drop pins allowed with separate alarm system per pin, the alarms could be
  modified, from the sound to alarm description/name. For example, I'm going
  on grocery and goods shopping. I need x, y items from point A, z item from
  point B, and w, g items from point C. Then the map should find a way to
  cover all three points; whenever I'm about to reach any of the point (let's
  say point A), the alarm shows the list of items to get from there (here x
  and y)." (2) "navigation pathway if we can use any available tools for free
  to develop the turn-by-turn navigation, proceed to achieve that". Context:
  the owner had earlier said "do not expect any inputs from my end anymore";
  approvals go through the owner proxy (ADR-0001).
received: 2026-12-10
summary: >
  After field use of slice 1, the owner asks for multi-stop "errand" trips
  (several pins or searched places, each with its own alarms, name, sound
  and an item list shown when its alarm rings), an order that covers all
  stops, and a navigation pathway. In a second message the owner puts
  turn-by-turn navigation in scope, provided free tools are used. Drafted
  as FEAT-ERRAND-TRIP, FEAT-ALARM-CUSTOMISATION and FEAT-TURN-BY-TURN, with
  ADR-0011 to ADR-0013 and Draft revisions of the affected Frozen specs.
pipeline: vision
processed: true
claims:
  - id: KC-185
    statement: >
      The owner reports that the trip alarm "worked perfectly" in field use
      (consistent with KC-184 and EVD-056).
    status: fact
    confidence: 100
    evidence_ids: [EVD-058]
    investigation: technical-debt
  - id: KC-186
    statement: >
      The owner wants several dropped pins per trip, each with its own
      ("separate") alarm system.
    status: fact
    confidence: 100
    evidence_ids: [EVD-058]
    investigation: feature-inventory
  - id: KC-187
    statement: >
      The owner wants alarms to be modifiable, naming the sound and the
      alarm's description or name as examples.
    status: fact
    confidence: 100
    evidence_ids: [EVD-058]
    investigation: feature-inventory
  - id: KC-188
    statement: >
      The owner's worked example: items x and y to get at point A, z at B,
      w and g at C; the map should find a way to cover all three points;
      when the user is about to reach a point, its alarm shows the list of
      items to get there.
    status: fact
    confidence: 100
    evidence_ids: [EVD-058]
    investigation: user-journeys
  - id: KC-189
    statement: >
      The owner asks for "drop pin search features" and a "navigation
      pathway".
    status: fact
    confidence: 100
    evidence_ids: [EVD-058]
    investigation: feature-inventory
  - id: KC-190
    statement: >
      Owner decision (2026-12-10): turn-by-turn navigation is to be built
      if it can be done with tools that are available for free. This
      reverses the earlier deferral of turn-by-turn out of the MVP (TD10;
      DISC-FEATURE-INVENTORY out-of-scope list; DISC-RECOMMENDATIONS
      "Remove"). Recorded in ADR-0013.
    status: fact
    confidence: 100
    evidence_ids: [EVD-058]
    investigation: recommendations
  - id: KC-191
    statement: >
      Interpretation of KC-186 and KC-188: one trip session holds many
      stops, each a destination with its own straight-line alarms, label,
      note and item checklist. Every stop's alarms are armed together and
      ring in whatever order the user reaches the stops, so the suggested
      order never gates an alarm (Law 2, ADR-0011). It is not several
      concurrent trips.
    status: inference
    confidence: 85
    evidence_ids: [EVD-058]
    investigation: domain-discovery
  - id: KC-192
    statement: >
      Interpretation of "find a way to cover all three points": an
      order-of-visit suggestion (OSRM trip service through the gateway,
      with an on-device straight-line nearest-neighbour fallback) plus a
      route line through the stops with distance and ETA per leg. The user
      can always reorder (ADR-0012).
    status: inference
    confidence: 85
    evidence_ids: [EVD-058]
    investigation: feature-inventory
  - id: KC-193
    statement: >
      Interpretation of "drop pin search features": a stop can come from a
      long-press pin or from place search (FEAT-PLACE-SEARCH, which needs
      the gateway); the existing 'Wake me' handoffs become 'add as stop'
      when a plan or trip exists.
    status: inference
    confidence: 80
    evidence_ids: [EVD-058]
    investigation: feature-inventory
  - id: KC-194
    statement: >
      Interpretation of "the sound": the alarm tone is chosen per alarm (with
      a stop default and an app default) from the system alarm tones or
      bundled original tones. There is never a silent option, and a missing
      or unplayable tone falls back to a bundled tone (Law 1,
      FEAT-ALARM-CUSTOMISATION). Vibration patterns can be chosen but never
      turned off (Law 14).
    status: inference
    confidence: 85
    evidence_ids: [EVD-058]
    investigation: hidden-business-rules
```

---

## EVD-059

```yaml
id: EVD-059
type: other
source: >
  OSRM demo-server wiki (github.com/Project-OSRM/osrm-backend/wiki/Demo-server)
  and the OSRM v5.24 API docs (Trip service), read 2026-12-10 with a fetch
  tool (model-extracted, as for EVD-008/009, so capped at 90); and the
  coordinating session's check of the free navigation stack on 2026-12-10
  (maplibre-navigation-android on Maven Central), relayed, not re-verified here.
received: 2026-12-10
summary: >
  Terms and constraints of the routing services the errand and turn-by-turn
  drafts rely on, and the free navigation SDK candidate.
pipeline: other
processed: true
claims:
  - id: KC-195
    statement: >
      The OSRM demo server is for "reasonable, non-commercial use-cases",
      at no more than 1 request per second, with no uptime guarantee. Its
      wiki lists no restriction by service, so the trip service is not
      excluded. Car, foot and bike profiles run at router.project-osrm.org
      and routing.openstreetmap.de (FOSSGIS); the FOSSGIS usage policy was
      not read.
    status: fact
    confidence: 85
    evidence_ids: [EVD-059]
    investigation: technical-architecture
  - id: KC-196
    statement: >
      The OSRM trip service solves visit order heuristically (brute force
      under 10 waypoints, farthest insertion from 10). With roundtrip=false
      it supports only source=first&destination=last; an open-ended trip
      with a fixed start needs roundtrip=true&source=first with the closing
      leg dropped. All coordinates must be connected, or it returns NoTrips.
      No coordinate-count limit is documented.
    status: fact
    confidence: 85
    evidence_ids: [EVD-059]
    investigation: technical-architecture
    notes: >
      Revised 2026-12-16 by KC-296 and KC-303: the FOSSGIS car, bike and foot servers accept
      roundtrip=false&source=first&destination=any. ADR-0012 v0.2.0 uses it.
  - id: KC-197
    statement: >
      maplibre-navigation-android (MIT; Maven Central
      org.maplibre.navigation:navigation-core, navigation-ui-android,
      navigation-location-gms-android; 5.0.1 of 2026-10-19) is a free,
      maintained turn-by-turn SDK compatible with MapLibre Android 11. On
      Android, TextToSpeech is on-device and free.
    status: fact
    confidence: 80
    evidence_ids: [EVD-059]
    investigation: technical-architecture
    notes: >
      Relayed from the coordinating session; re-verify the version, the
      licence and the absence of telemetry in the dependency tree before
      adoption (ERRAND-SLICE-PLAN step T0; Law 8).
  - id: KC-198
    statement: >
      The FOSSGIS public Valhalla and OSRM instances can serve turn-by-turn
      routes with voice and banner instructions at zero cost under fair
      use. This is not yet checked against their published terms (the
      research item ADR-0004 already owes).
    status: assumption
    confidence: 50
    evidence_ids: [EVD-059]
    investigation: technical-architecture
    notes: >
      Verified on 2026-12-14 against the published FOSSGIS terms: KC-249
      (EVD-089). Valhalla serves guidance; OSRM is the fallback.
  - id: KC-199
    statement: >
      Public demo routing servers (non-commercial, fair use, about 1
      request per second) may not carry Play-scale turn-by-turn use with
      reroutes. Moving to a paid or self-hosted routing provider is an
      owner decision under Law 7 and ADR-0001 rule 2.
    status: inference
    confidence: 80
    evidence_ids: [EVD-059, EVD-058]
    investigation: technical-debt
```

---

## EVD-060

```yaml
id: EVD-060
type: conversation
source: Owner-proxy review of the errand, alarm-customisation and turn-by-turn drafts, relayed by the coordinating session, 2026-12-10
received: 2026-12-10
summary: >
  The owner proxy (ADR-0001) returned CHANGES REQUIRED with seven exact
  edits, C1 to C7, and approved the set once they were applied. The
  changes are: the guidance fix cadence (DOM-LOCATION v1.1.0); the
  guidance battery budget (STD-PERFORMANCE v1.1.0); crash isolation
  through R25; the location-API limits of the LocationEngine adapter
  (STD-CODE v1.1.0); the Play declaration and Data safety updates; the
  slice-plan gates; and the approval records. The proxy also confirmed
  the implementation scope.
pipeline: vision
processed: true
claims:
  - id: KC-200
    statement: >
      Owner proxy approved the errand, alarm-customisation and
      turn-by-turn set on 2026-12-10 with edits C1–C7, and confirmed the
      implementation scope: E0→E5 in order, one PR each, green CI, with
      safety-path tests on alarm-path steps; DIV-001 closed before E5
      merges; T0 may run in parallel; then slice 3 → R1 → S1 → N1 → N2,
      gated on DIV-003 closed, T0 green and KC-197 re-verified, with N1 on
      OSRM steps=true until KC-198 is confirmed; before any Play release
      with guidance: C5 Console updates and the Law 14 manual pass
      extended to errand alarm cards and guidance under an alarm.
    status: fact
    confidence: 100
    evidence_ids: [EVD-060]
    investigation: recommendations
    notes: >
      Freeze record: every spec in the set is Frozen at its drafted
      version, except FEAT-ALARM-CUSTOMISATION. It is Approved, not
      Frozen, while DIV-006 is open (Oriveda ADR-0005 rule 4). It freezes
      after slice E1a code-fixes DIV-006 (DIVERGENCE-LOG notes).
```

---

## EVD-061

```yaml
id: EVD-061
type: repository
source: Slice step E0 on branch m8/slice-1 (commits f53d6cb, e079759, 737d675, 1f69b26, e2b555c, 0177ab0, 2a1079c); CI runs 48486486878, 48487259210, 48488163866, 48491193662, 48492587559, 48549409857, 48550760520
received: 2026-12-10
summary: >
  Slice step E0 closes DIV-002 (STD-TESTING rules 2 and 7). Kover
  koverVerify gates branch coverage in the JVM CI job: at least 90% for
  feature/trip/domain and at least 70% for location and map domain.
  Instrumented tests for rule 2 (a)–(i) run on the CI API 34 emulator on
  every push. Production changes are test seams only: visibility, plus
  the same Play services check held in a var. The (i) test found a real
  defect, which was fixed in 10a81b9: TripBootRecord was in
  credential-encrypted storage.
pipeline: repository
processed: true
claims:
  - id: KC-201
    statement: >
      The Kover gate is enforced. Run 48486486878 failed it: map domain was
      at 59.6% branch coverage against the 70% bound. After edge-case
      tests (e079759), run 48487259210 passed: trip domain 97.1%, location
      domain 90.5%, map domain 80.9%. In run 48550760520, after E1 and E2,
      trip domain is at 95.6%.
    status: fact
    confidence: 100
    evidence_ids: [EVD-061]
    investigation: technical-architecture
  - id: KC-202
    statement: >
      The rule 2 cases map to these tests.
      (a) trip/platform AlarmRingTest: the PhoneAlertAdapter and
      AlarmSound used by TripService loop on USAGE_ALARM past the end of
      the tone, until dismissed.
      (b) InterruptedAlertTest: the R25 notification has FLAG_INSISTENT,
      and its system-played alarm-stream sound is still active past one
      tone length.
      (c) AlarmRingTest.vibrationRepeatsWithTheRing and
      InterruptedAlertTest.noServiceVibrationRepeatsWithTheSound: still
      vibrating after more than one full Law 14 pattern, read from dumpsys
      vibrator_manager.
      (d) DndAndLockScreenTest: both paths under DND priority with alarms
      allowed, and on the swipe keyguard, where AlarmActivity resumes over
      the lock screen.
      (e) WatchdogTest: three real broadcasts to WatchdogReceiver, each
      re-registering the alarm (read from dumpsys alarm); an alerting
      firing reschedules too, and a disarmed record stops it.
      (f) WatchdogTest: stale, missing, future and other-boot heartbeats
      raise R25; a fresh one does not.
      (g) app TripWatchdogLifecycleTest: the real TripService under Hilt
      schedules the watchdog and writes an armed record with a heartbeat;
      ACTION_END cancels the alarm and disarms the record.
      (h) location/platform PlayServicesPreflightTest: missing, outdated,
      updating, disabled and invalid Play services set fixSourceAvailable
      to false, and pre-flight blocks on FIX_SOURCE.
      (i) DirectBootTest: the manifest is direct-boot aware for
      LOCKED_BOOT_COMPLETED; a real broadcast to BootReceiver alerts and
      starts the watchdog; the evaluation run with a CE-recording context
      makes no CE access; and the record file is under /data/user_de, not
      /data/user.
      All pass in runs 48549409857 and 48550760520.
    status: fact
    confidence: 100
    evidence_ids: [EVD-061]
    investigation: technical-architecture
  - id: KC-203
    statement: >
      Defect found by (i), now fixed. BootRecordStore used DataStore's
      dataStoreFile() on a device-protected context. That helper resolves
      through applicationContext, which is the credential-encrypted
      context. So the record was written to
      /data/user/0/<pkg>/files/datastore/trip_boot.pb (runs 48488163866,
      48491193662 and 48492587559). Before the first unlock the boot
      receiver could not read it, and would have raised no R25 alert
      (Law 1). It was fixed in 10a81b9 with an explicit File under the DP
      filesDir, and (i) has been green since.
    status: fact
    confidence: 100
    evidence_ids: [EVD-061]
    investigation: technical-debt
  - id: KC-204
    statement: >
      What stays manual, on a real phone (docs/spikes/DEVICE-CHECKLIST.md
      S3):
      a real restart before the first unlock, with a PIN, for (i) (#6),
      since CI cannot reboot into the locked state and apps cannot send
      LOCKED_BOOT_COMPLETED;
      the 9-minute inexact watchdog actually elapsing under Doze and OEM
      killers, for (e) (#7);
      DND and the lock screen with a PIN, biometric or OEM DND, for (d)
      (#5);
      hearing and feeling the ring, for (a) and (c) (#2);
      a device without Play services, for (h), since CI simulates only the
      status code.
      One emulator finding: NotificationChannel.lockscreenVisibility is
      user-owned, so Android ignores the value Channels.ensure sets. The
      alerts set VISIBILITY_PUBLIC on the notification itself, which is
      what the tests check, so no alert is hidden.
    status: fact
    confidence: 95
    evidence_ids: [EVD-061]
    investigation: technical-debt
```

---

## EVD-062

```yaml
id: EVD-062
type: conversation
source: >
  Owner message, 2026-12-10, relayed verbatim by the coordinating session:
  "there are different ride options, such as road, rail, cycle and walk but
  nothing seems to affect the work flow any way. I was thinking that if the
  user selects rail then all the railway stations becomes priority in the
  search results. So, choosing the commute mode should come first. Based on
  this user story can ask the subagent to plan this into our app as well".
received: 2026-12-10
summary: >
  The owner sees no effect from the travel mode and asks that the commute
  mode be chosen first and that it shape the app, starting with search
  (rail puts railway stations first). Drafted as FEAT-COMMUTE-MODE and
  ADR-0014, with Draft revisions of the search, routing, trip and gateway
  specs.
pipeline: vision
processed: true
claims:
  - id: KC-210
    statement: >
      The owner perceives that choosing road, rail, cycle or walk does not
      affect the workflow in any way.
    status: fact
    confidence: 100
    evidence_ids: [EVD-062]
    investigation: user-journeys
    notes: >
      In code the mode already drives the radius suggestion (RadiusPolicy),
      the R17 arrival default and the R3 speed cap (TravelMode), but none
      of it is shown, so the perception is accurate at the UI level.
  - id: KC-211
    statement: >
      The owner wants railway stations to be prioritised in search results
      when the user has selected rail.
    status: fact
    confidence: 100
    evidence_ids: [EVD-062]
    investigation: feature-inventory
  - id: KC-212
    statement: >
      The owner wants choosing the commute mode to come first in the flow.
    status: fact
    confidence: 100
    evidence_ids: [EVD-062]
    investigation: user-journeys
  - id: KC-213
    statement: >
      Interpretation of KC-211: "priority" is a ranking boost, never a
      filter. Each mode has tag tiers (rail: railway stations, halts, tram
      stops; road: bus stations and stops, then parking and fuel; cycle:
      bike rental and parking; walk: nearby results first). Every
      unboosted result still appears, and the same ranker serves online and
      offline search.
    status: inference
    confidence: 85
    evidence_ids: [EVD-062]
    investigation: feature-inventory
  - id: KC-214
    statement: >
      Interpretation of KC-212: the mode is chosen with one tap at the first
      planning action (search, long-press or Wake me), inline and not as an
      onboarding wall (J1), then remembered and shown on the home map as a
      changeable control. It becomes the default for arming (R22).
    status: inference
    confidence: 85
    evidence_ids: [EVD-062]
    investigation: user-journeys
  - id: KC-215
    statement: >
      Interpretation of KC-210: the mode is made visible everywhere it
      already acts, and everywhere it can act at zero spend. That means the
      radius suggestion and arrival distance with a plain hint, the
      location-loss speed cap, the routing profile (foot, bike, car), the
      errand order, and turn-by-turn. Rail has no free rail router, so it
      shows straight lines, a straight-line order and no guidance, with
      "Switch to walking" for the walk at the end of a rail trip.
    status: inference
    confidence: 80
    evidence_ids: [EVD-062]
    investigation: feature-inventory
  - id: KC-216
    statement: >
      Photon results carry the OSM key and value of the matched object, and
      Photon accepts osm_tag include filters. A second, tag-filtered query
      can therefore fetch mode-relevant places the unfiltered top results
      miss. Offline packs (OpenMapTiles schema) carry POI class and
      subclass values, such as railway/station or bus/bus_stop, that map to
      the same vocabulary. Not yet verified against the current Photon API
      and the pack contents.
    status: assumption
    confidence: 55
    evidence_ids: [EVD-062]
    investigation: technical-architecture
    notes: Verified in ERRAND-SLICE-PLAN step M0 before M2 and M3 are built.
```

---

## EVD-063

```yaml
id: EVD-063
type: conversation
source: Owner-proxy review of the commute-mode set, relayed by the coordinating session, 2026-12-10
received: 2026-12-10
summary: >
  The owner proxy (ADR-0001) returned CHANGES REQUIRED with six exact
  edits, K1 to K6, and approved the set once they were applied. The edits
  cover mid-trip mode-change edge cases, Walk tiering without fix
  requests, a load valve on the Photon boost query, the top-row width, a
  split of slice M1 into M1a and M1b with a build order, and the records.
  Numbered EVD-063 and KC-217 because EVD-061 and KC-201..209 were
  reserved for the E0 work.
pipeline: vision
processed: true
claims:
  - id: KC-217
    statement: >
      Owner proxy approved the commute-mode set on 2026-12-10 with edits
      K1–K6; 'mode first' is read as first-in-planning plus always visible
      (KC-214), not a launch screen (J1); go-ahead scope extended: M0,
      M1a, M1b may start; M2–M4 follow their gates.
    status: fact
    confidence: 100
    evidence_ids: [EVD-063]
    investigation: recommendations
    notes: >
      Freeze record: every spec in the set is Frozen at its drafted
      version, and DISC-TECHNICAL-DEBT v1.3.0 is frozen with it for the
      K3 watch-list line. The exception is FEAT-COMMUTE-MODE, which is
      Approved, not Frozen, while DIV-007 is open (Oriveda ADR-0005 rule
      4). It freezes after slice M1a code-fixes DIV-007.
```

---

## EVD-064

```yaml
id: EVD-064
type: repository
source: Slice E1a on m8/slice-1 (commit 9532720); CI run 48496479044 (JVM tests and Kover gate green; ToneFallbackTest green on the API 34 emulator)
received: 2026-12-10
summary: >
  Slice E1a ships four original alarm tones, synthesised by
  tools/gen_alarm_tones.py with no third-party audio, and the R28 tone chain
  in AlarmSound. Every ring tries its tones in order and ends with the
  bundled Kairos tone, which is read from the APK. A silent, missing,
  revoked, unreadable or slow tone switches to it within 2 s of the fire
  decision. The instrumented fallback tests pass on the CI emulator. The
  emulator job's only failure in that run, DirectBootTest
  tripBootRecordLivesInDeviceProtectedStorageOnly, is E0's and predates E1a
  (run 48491193662).
pipeline: repository
processed: true
claims:
  - id: KC-218
    statement: >
      DIV-006 is code-fixed: an arrival alarm always has a playable tone, and
      an unplayable chosen tone falls back to the bundled tone within the
      decision-to-ring budget (DOM-TRIP Invariant 16; R28). With no open
      divergence left, FEAT-ALARM-CUSTOMISATION is Frozen at v0.1.0 (Oriveda
      ADR-0005 rule 4), before the rest of slice E1 is built on it.
    status: fact
    confidence: 95
    evidence_ids: [EVD-064]
    investigation: hidden-business-rules
    notes: >
      Confidence is 95, not 100, because the device check on the owner's phone
      (forced bad URI) is still queued: no device was attached over the ADB
      tunnel during E1.
```

---

## EVD-065

```yaml
id: EVD-065
type: repository
source: Slice M1a on m8/slice-1 (commits d004955, 66415b7); CI run 48503514820 (build, JVM tests, Kover gate, emulator instrumented tests and secret scan green; the specs job fails only on the pre-existing overdue DIV-001/002/003)
received: 2026-12-10
summary: >
  Slice M1a ships commute mode first, offline. Settings commuteMode is
  stored in BC1 and is null until first chosen. While it is null, the
  destination sheet opens with an inline "How are you travelling?" row:
  four 48 dp chips, none preselected, 2 x 2 at font scale 1.5 and above.
  The app still opens on the map (J1). The top row gains a 48 dp mode
  button after the skin pill ("Travel mode: <mode>. Double-tap to
  change.") with an anchored menu of the four modes, and the pill's max
  width is now screen width - 144 dp. The arm form no longer hard-codes
  Rail. It preselects commuteMode, stays editable (a change is
  remembered), and requires a mode when none was ever chosen. It shows
  three hints built by ModeHints from RadiusPolicy, ArrivalPolicy and
  TravelMode.maxSpeedMps: the radius reason, the arrival distance, and the
  location-loss speed (behind an info icon). No hint states a time or ETA.
  CommuteModeSemanticsTest (8 Compose tests) and CommuteModeStoreTest pass
  on the API 34 emulator, and ModeHintsTest passes on the JVM. The
  alarm-path safety tests are still green. Mid-trip mode change (M1b) is
  not built yet.
pipeline: repository
processed: true
claims:
  - id: KC-219
    statement: >
      DIV-007 is code-fixed. The arm form preselects the remembered commute
      mode, and before the first choice it has no hidden default (R22
      v1.3.0). With no open divergence left, FEAT-COMMUTE-MODE is Frozen at
      v0.1.0 (Oriveda ADR-0005 rule 4), before M1b is built on it.
    status: fact
    confidence: 100
    evidence_ids: [EVD-065]
    investigation: hidden-business-rules
    notes: >
      Device check on the owner's Nothing A142 (CI APK from run
      48503514820): the top row showed "Mode" ("Travel mode: not chosen")
      until a chip was tapped; a long-press opened the chooser with four
      unselected 48 dp chips (113 px at 375 dpi); one tap on Walk closed it
      and the button read "Travel mode: Walk. Double-tap to change."; the
      arm form opened with Walk preselected and showed the arrival and
      radius hints. The screenshots are kept off-repo.
```

---

## EVD-066

```yaml
id: EVD-066
type: repository
source: m8/slice-1 at 59841b4; CI run 48506457009 (build, JVM tests, Kover gate and emulator instrumented tests green; the specs job fails only on the overdue DIV-001/002/003 rows); commits f53d6cb, e079759, 1f69b26, e2b555c, 0177ab0, 2a1079c
received: 2026-12-10
summary: >
  The STD-TESTING rule 2 safety-path tests (a)-(i) exist as instrumented
  tests and run on the CI API 34 emulator on every push
  (ci/emulator-smoke.sh runs connectedDebugAndroidTest in every module):
  AlarmRingTest, InterruptedAlertTest, DndAndLockScreenTest, WatchdogTest,
  TripWatchdogLifecycleTest, PlayServicesPreflightTest and DirectBootTest.
  The rule 7 gate is Kover koverVerify with a branch-coverage minimum of
  90% on feature/trip/domain and 70% on the map and location domain
  modules; in run 48506457009 all three pass. DIV-002 still read "open"
  because the log was not updated when the tests landed.
pipeline: repository
processed: true
claims:
  - id: KC-220
    statement: >
      DIV-002 is code-fixed: the safety-path instrumented tests (a)-(i) and
      the domain branch-coverage gates run in CI and pass. The
      ERRAND-SLICE-PLAN precondition for E2 ("close DIV-002 before E2")
      is met.
    status: fact
    confidence: 95
    evidence_ids: [EVD-066]
    investigation: technical-debt
    notes: >
      Confidence is 95, not 100: the tests run on one emulator image. The
      device matrix (rule 8) is a separate requirement and is not part of
      DIV-002.
```

---

## EVD-067

```yaml
id: EVD-067
type: repository
source: Slice E2 on m8/slice-1 (commits e51f489, 4800b18, 4bab101); CI run 48513711073 (build, JVM tests, Kover gate, emulator instrumented tests and secret scan green; the specs job fails only on the overdue DIV-001 and DIV-003)
received: 2026-12-10
summary: >
  Slice E2 ships the multi-stop trip domain and trip.db v3. TripSession
  holds 1-10 stops, each with 1-3 alarms, a name, a note and a checklist
  (FEAT-ERRAND-TRIP §3 limits; text normalised by StopRules). Every alarm
  of every live stop is armed at once and fires on the straight-line
  distance to its own stop. The engine evaluates stops in the order they
  joined the trip, never the visit order, so reorderStops cannot change
  what fires (Invariant 14); alarms that fire together raise one alert
  each (Invariant 15). R27: per-stop R17 and ArrivalReached(stopId); R3
  against every stop with an armed alarm, one alert naming the nearest
  (null with no fix yet; a stop added since the last fix counts as
  uncertain and alerts); R24 progress toward any stop with an active
  alarm, plus, in an errand, stop state changes and user edits. Stop
  states pending/arrived/done/removed are display only; "done" follows
  FEAT-ERRAND-TRIP §3, removal and "Done here" dismiss that stop's alarms,
  and the trip ends per R2 with unticked items never keeping it alive.
  addStop, editStop, removeStop, reorderStops, setItemChecked,
  markStopDone and per-stop addAlarm work during a trip. Events and
  alerts carry stopId outside equality, so the old single-destination
  entry points and every slice-1 test run unchanged; OneStopEquivalenceTest
  compares the new engine with a frozen copy of the old one over 400
  seeded scenarios. trip.db v2->v3 adds stop, checklist_item and
  alarm.stopId; each existing trip becomes one stop (id stop-<tripId>)
  with its alarms unchanged. TripBootRecord gains proto fields 9 and 10
  (armed stop labels, at most 5, and count), filled only for errands, so a
  one-stop record is unchanged. Trip-domain branch coverage is 95.7%.
  Instrumented tests cover the migration, the stop and checklist round
  trip, resume of stops, order and ticks, and that device-protected
  storage holds stop labels but no notes, items or alarm names. No UI
  changed. Stop.arrivalDefaultM and Trip.r3SpeedCapMps are left to M1b.
pipeline: repository
processed: true
claims:
  - id: KC-221
    statement: >
      E2's done-when is met: the trip domain keeps at least 90% branch
      coverage (95.7%) and the order-shuffle test passes. Law 2 is read
      per stop as ADR-0011 requires: the order never gates an alarm,
      concurrent alarms are never merged away, and a one-stop trip fires
      exactly as the single-destination trip did. The arm form's
      unbounded alarm count is logged as DIV-008, for E3.
    status: fact
    confidence: 95
    evidence_ids: [EVD-067]
    investigation: hidden-business-rules
    notes: >
      Confidence is 95, not 100: E2 is domain and storage only. No path
      in the app starts a multi-stop trip until E3, so there is no device
      check yet; FEAT-ERRAND-TRIP's instrumented close-stops and
      lock-screen tests belong to E4.
```

---

## EVD-068

```yaml
id: EVD-068
type: repository
source: Slice M1b commits a623727, 0c0afb0, ef64e98 on m8/slice-1; CI run 48516712851 (build, JVM and Kover, emulator safety tests, secret scan green; specs job red only on overdue DIV-001/003)
received: 2026-12-10
summary: >
  M1b (mid-trip commute-mode change) is built: changeTripMode with DOM-TRIP
  Invariant 18 and the K1 behaviours, trip.db v3 to v4 (Trip.r3SpeedCapMps,
  Stop.arrivalDefaultM), a service action so the mode button changes the
  running trip's mode, and "Switch to walking" on Rail trips. Building it
  exposed DIV-009: an R4 "Arm anyway" alarm rings at once instead of at the
  arrival distance the dialog promises (safe direction, open for the owner
  proxy). Later CI runs failed only on a KSP Gradle-plugin resolution kept in
  the restored Gradle cache; CI now retries once with --refresh-dependencies.
pipeline: repository
processed: true
claims:
  - id: KC-222
    statement: >
      A mid-trip mode change only ever makes behaviour earlier: each armed stop
      keeps the larger of its old and new arrival defaults, location loss uses
      the highest speed cap of any mode used in the trip, radius alarms are
      untouched, and mid-trip pre-flight is advisory (never disarms, pauses or
      ends a trip). Covered by ModeChangeTest and the v3 to v4 migration test,
      with the E2 shuffle and equivalence tests still green.
    status: fact
    confidence: 95
    evidence_ids: [EVD-068]
    investigation: hidden-business-rules
```

---

## EVD-069

```yaml
id: EVD-069
type: repository
source: DIV-009 fix (owner-proxy decision, option (a)) on m8/slice-1, commits 737d46f, af640c0, ccfd0b1; CI run 48550760520 (build, JVM tests and Kover, emulator safety tests, secret scan green; the specs job red only on the overdue DIV-001 and DIV-003)
received: 2026-12-10
summary: >
  The owner proxy (ADR-0001) chose option (a) for DIV-009: code conforms to the
  Frozen FEAT-ARRIVAL-ALARM §3, R4 and R17, and the specs stay as written except
  a DISC-DATA-MODEL v1.5.1 field. An alarm armed through the R4 dialog's "Arm
  anyway" (only those the user is already inside) is Alarm.triggerMode ARRIVAL;
  every other alarm is RADIUS. An ARRIVAL alarm fires on the first fix within
  its stop's current R17 arrival distance, recomputed on every fix, so a mode
  change that raises it applies on the next fix (K1). A fix more than
  max(10% of the radius, 200 m) outside the radius makes it RADIUS for good,
  which only ever makes it earlier (Law 2). R3 dead reckoning uses the arrival
  distance for an ARRIVAL alarm and the radius for every other. Snooze,
  dismiss, R2, R24, Law 14 and the arrival alert's kind and sound are
  unchanged. trip.db v4 to v5 adds alarm.triggerMode (RADIUS for every
  existing row); TripBootRecord gains proto field 11 (each alarm's mode,
  written only when one is ARRIVAL, so other records are unchanged). The arm
  form passes the modes through TripService's start intent. ModeChangeTest,
  the E2 shuffle and equivalence tests pass unchanged; trip-domain branch
  coverage is 95.6%.
pipeline: repository
processed: true
claims:
  - id: KC-223
    statement: >
      DIV-009 is fixed by option (a): an "Arm anyway" alarm rings at the
      arrival distance the R4 dialog shows (500 m on rail, 100 m walking),
      not at once; a raised arrival distance fires it on the next fix; it
      reverts to a radius alarm past the hysteresis margin and then fires on
      re-entering the radius; R3 uses its arrival distance; an ARRIVAL alarm
      at one stop leaves another stop's radius alarms unchanged; and the mode
      survives a kill and R25 resume (instrumented ArmAnywayPersistenceTest),
      with the v4 to v5 migration tested on the emulator. DISC-DATA-MODEL
      v1.5.1 records the field and is Frozen.
    status: fact
    confidence: 95
    evidence_ids: [EVD-069]
    investigation: hidden-business-rules
    notes: >
      Confidence is 95, not 100: covered by JVM and emulator tests, with no
      field run on a device yet. The arm form's dialog wiring has no Compose
      test of its own; the trigger modes it passes come from
      ArrivalPolicy.triggerModesForArmAnyway, which is JVM-tested.
```

---

## EVD-070

```yaml
id: EVD-070
type: repository
source: Owner-proxy ruling (ADR-0001) on DIV-009's stale-fix edge, implemented on m8/slice-1 in commit 434f66e, then revised by a second ruling (points 3 and 8) in commits 1eeb06a and 8070f73; CI run 48555447598 (build, JVM tests and Kover, emulator safety tests, secret scan green; the specs job red only on the overdue DIV-001 and DIV-003)
received: 2026-12-10
summary: >
  EVD-069's fix armed an "Arm anyway" alarm as ARRIVAL from the arm form's
  distance. A stale arming fix while the user was in fact just outside the
  radius could then hold the alarm back past the radius. The owner proxy ruled
  for a pending-confirmation state: "Arm anyway" stores PENDING_ARRIVAL, which
  never fires. A trip fix confirms it as ARRIVAL only if it is at most 30 s old
  on elapsed realtime, its accuracy is at most max(100 m, 10% of the radius),
  and distance + accuracy is within the radius; the DIV-009 rules then apply
  (per-stop current arrival distance, K1, the max(10%, 200 m) revert, R3 on
  the arrival distance). As revised by the second ruling, the first fix
  always resolves it: any fix that does not confirm (outside the radius by any
  amount, or inside but stale, inaccurate or near the edge) makes it RADIUS
  at once, evaluated as RADIUS on that fix, so an inside one rings there. With
  no fix at all for 120 s after arming it becomes RADIUS and rings on the next
  fix inside. While pending, R3
  uses the radius. A pending alarm restored after a restart, R25 resume or
  service restart is RADIUS; a confirmed ARRIVAL alarm stays ARRIVAL. The
  clock is injected (ElapsedClock; TripService passes elapsed realtime); with
  no clock nothing confirms. PENDING_ARRIVAL is text in the existing
  alarm.triggerMode column and boot-record field 11, so trip.db stays v5 with
  no migration (DISC-DATA-MODEL v1.5.2). UI copy unchanged. Trip-domain branch
  coverage is 94.6%; ModeChangeTest, the shuffle and equivalence tests pass.
pipeline: repository
processed: true
claims:
  - id: KC-224
    statement: >
      The owner proxy's stale-fix ruling on DIV-009 is implemented, as revised
      (commits 1eeb06a and 8070f73, after 434f66e): "Arm anyway" is
      PENDING_ARRIVAL, and the first trip fix after arming always resolves it.
      A qualifying fix (age <= 30 s on elapsed realtime, accuracy <= max(100 m,
      10% of the radius), distance + accuracy <= radius) confirms it as
      ARRIVAL; any other fix makes it RADIUS on that same fix, so a stale,
      inaccurate or near-edge fix inside the radius rings there. With no fix,
      the 120 s timeout or a restart makes it RADIUS. Invariant (revised point
      8): for any sequence of fixes, an R4 alarm never fires later than a
      RADIUS alarm with the same radius fed the same fixes, except one
      confirmed as ARRIVAL by a qualifying fix; there is no pending window.
      Tested by ArmAnywayPendingTest (cases a-k with a fake elapsed clock, and
      property test l over 1 000 seeded fix sequences comparing fire times with
      a RADIUS twin) and the instrumented ArmAnywayPersistenceTest (restart
      while pending resumes as RADIUS).
    status: fact
    confidence: 95
    evidence_ids: [EVD-070]
    investigation: hidden-business-rules
```

---

## EVD-071

```yaml
id: EVD-071
type: repository
source: DIV-001 and DIV-003 fixes on m8/slice-1, commits 125cfcd, e3be8c4, 8a65924, c380098, 0f71e76, 982b0de, d96fe2a; CI runs 48557854739 (the checks: lint, boundaries, denylist green; Lint found three MissingPermission errors, fixed in c380098) and 48722098152 on d96fe2a (every job green except the specs job, red only on these two rows)
received: 2026-12-11
summary: >
  DIV-001: CI now runs every STD-CICD rule 1 check that DIV-001 listed. A new
  "Lint and boundaries" job runs tools/check_module_boundaries.py (ARCH-SYSTEM
  §4 rules 1-4 and STD-CODE rules 1-3: the module graph with the declared
  api-level edges, feature/trip/domain on core/kernel only, domain purity, platform
  location APIs only in feature/location/platform with the STD-CODE C4 exception
  for feature/routing, and the boot-path import allowlist plus a manifest check
  that every direct-boot receiver is in feature/trip/platform/boot); ktlint 1.5.0
  (pinned and sha256-checked; android/.editorconfig: the Kotlin official style,
  ktlint's intellij_idea, with wide lines kept and the function-signature rule
  off; one formatting-only commit, 40 files); and detekt 1.23.8 with the project
  rule set from android/detekt-rules. Its LocationInterpolation rule flags a
  location value in any string template, and a location value that reaches a
  log or exception message by concatenation, format arguments or toString (Law
  5; STD-CODE rules 5-6); it found nothing in the existing code. Older code's
  other detekt findings are in config/detekt/baseline.xml (65 entries, none for
  LocationInterpolation); new code has none (STD-CODE rule 6: zero warnings on
  new code). The Android build job runs the dependency denylist over every
  module's resolved graph (52 187 resolved edges: ads, analytics, Firebase
  Analytics, Crashlytics, other tracking or third-party crash SDKs and any
  analytics or telemetry artifact; navigation-core declared only in
  feature/routing; navigation-location-gms-android and navigation-ui-android
  never), and lintDebug in every Android module with the accessibility checks
  (ContentDescription, ClickableViewAccessibility, KeyboardInaccessibleWidget,
  LabelFor, GetContentDescriptionOverride) as errors and no lint baseline,
  because no standard allows one. Two code gaps the checks exposed were fixed,
  not baselined: the direct-boot receivers and watchdog were in
  feature/trip/platform, not feature/trip/platform/boot (STD-CODE rule 3), so
  they moved to platform.boot, the alert adapters to platform.alert and the DP
  boot-record store to data.bootrecord (package moves only; the emulator safety
  tests stayed green); and Lint's MissingPermission found three notify() calls
  whose runCatching it does not read as handling SecurityException, now in
  notifySafely(), which keeps the catch-all.
  DIV-003: core/config holds the bootstrap-config client (DOM-KERNEL; ADR-0009;
  STD-SECURITY rule 4). BootstrapCodec reads the version-1 file (apiBaseUrl,
  tileUrl, glyphUrl, demUrl; other keys, a style included, are never read; 16
  KiB cap). HttpsBootstrapFetcher is HTTPS only, with 5 s connect and read
  timeouts and no cache. BootstrapClient resolves fetched, then last-known-good,
  then built-in through ConfigResolver's exact-host allowlist, on the IO
  dispatcher with a 10 s bound; only an accepted file replaces last-known-good,
  held in a Preferences DataStore in CE storage that is reached only through
  dagger.Lazy (STD-CODE rule 3). MainActivity refreshes it in the background;
  the map starts on the endpoints known at launch and restyles only if the tile
  endpoint changes (Law 9). The alarm path never calls it. The URL is the
  ADR-0009 GitHub Pages location,
  https://vedantjoshi23.github.io/kairos/bootstrap.json. Pages is not enabled on
  the repository and no file is published yet, so today the fetch gets no file
  and the app uses last-known-good, then the built-in endpoints, exactly as it
  did before. Tests: 20 new JVM tests in core/config (codec, client with fakes
  and virtual time, DataStore persistence across reopening) and the
  instrumented BootstrapPersistenceTest on the CI emulator (the app's own
  wiring, a fake fetcher, the real DataStore).
pipeline: repository
processed: true
claims:
  - id: KC-225
    statement: >
      DIV-001 is code-fixed. Every push runs ktlint, detekt with the custom
      LocationInterpolation rule, the module-boundary checks (ARCH-SYSTEM §4
      rules 1-4, the boot-path allowlist, the C4 clause), the dependency
      denylist over the resolved graph and Android Lint with the accessibility
      checks as errors, and all pass in CI run 48722098152. No lint baseline is
      used; the detekt baseline holds only findings in code older than the
      check, as STD-CODE rule 6 ("zero warnings on new code") allows, and none
      for LocationInterpolation.
    status: fact
    confidence: 95
    evidence_ids: [EVD-071]
    investigation: technical-debt
    notes: >
      Confidence is 95: the LocationInterpolation rule runs without type
      resolution, so it decides by declared types in scope and by names. It
      can miss a location value reached through an untyped alias, which code
      review still has to catch. The detekt baseline is debt to pay down.
  - id: KC-226
    statement: >
      DIV-003 is code-fixed. The app fetches the bootstrap file over HTTPS in
      the background with a bounded timeout, ignores a host outside the
      exact-host allowlist (another *.duckdns.org name included) and any plain
      HTTP endpoint, keeps the last accepted file in a CE DataStore, and falls
      back fetched, then last-known-good, then built-in. Startup and the map
      never wait on the network, and the alarm path never uses it.
    status: fact
    confidence: 95
    evidence_ids: [EVD-071]
    investigation: technical-architecture
    notes: >
      Confidence is 95: covered by JVM and emulator tests with a fake fetcher.
      No bootstrap file is hosted yet (GitHub Pages is not enabled), so the
      real fetch has not succeeded on a device. Publishing the file is an owner
      action; until then the built-in endpoints are used, as before.
```

---

## EVD-072

```yaml
id: EVD-072
type: conversation
source: Owner device report, 2026-12-10, on the owner's Nothing A142 (Android 16), relayed in the session
received: 2026-12-10
summary: >
  The owner reported, verbatim: "Yes, the rings are audible and vibrations are
  also present." This is the phone half of STD-TESTING rule 2 items (a) and (c)
  that EVD-061 left manual (docs/spikes/DEVICE-CHECKLIST.md S3 #2): the alarm
  ring is heard and the vibration repeats with it on a real device.
pipeline: repository
processed: true
claims:
  - id: KC-227
    statement: >
      On the owner's Nothing A142, the trip alarm's ring is audible and
      vibration is present with it, which confirms STD-TESTING rule 2 manual
      items (a), a loud looping ring, and (c), repeated vibration, for
      DEVICE-CHECKLIST S3 #2.
    status: fact
    confidence: 90
    evidence_ids: [EVD-072]
    investigation: hidden-business-rules
    notes: >
      An owner fact, quoted as reported. It does not say how long the ring
      looped or how the vibration repeated, and it covers neither S3 #5, #6
      and #7 nor a device without Play services, which stay manual (EVD-061).
```

---

## EVD-073

```yaml
id: EVD-073
type: repository
source: Slice E3 on m8/slice-1, commits 65993bf, 3e5958a, 424f3be, 99e3bf8 and 6007192 (with the fix commits between them); CI run 48728433597 on 6007192 (every job green: specs, lint and boundaries, JVM tests and Kover, Android build with Lint and the denylist, emulator, secret scan)
received: 2026-12-11
summary: >
  Slice E3 ships the errand plan and trip UI (FEAT-ERRAND-TRIP §3). A dropped
  pin's card keeps "Wake me here", which opens the one-stop arm form as before,
  and adds "Add stop", which opens the stop editor and starts a plan; with a
  plan, the pin's main action is "Add as stop N". The stop editor has a name
  (blank means "Stop N"), a note, a checklist editor (up to 30 items, "Add item"
  disabled at the cap with the reason) and 1-3 alarms using the arm form's
  distance cards and the E1 name, sound and vibration editor. The plan sheet
  holds the trip's mode and the stops in visit order with numbers, reordered by
  drag or by Move up and Move down, edited and removed; "Add a stop" is disabled
  at 10 with "Up to 10 stops per trip". Start runs pre-flight (R26) over every
  alarm and then the R4 dialog per stop already inside a radius ("You're already
  within 500 m of B"); "Arm anyway" arms that stop's inside alarms as
  PENDING_ARRIVAL (DIV-009) and "Change distance" arms nothing. Planned stops are
  numbered markers on the map. TripService gains a plan start (TripSession.start
  over the plan) and errand edits during a trip (add, edit, remove, reorder,
  tick, done), each through the session; an edit the session refuses changes
  nothing and raises no alert, and the trip runs on. Status carries each live
  stop's state, items, armed radii and prompt (TripSession.promptFor: none,
  confirm, or END_TRIP for the last stop with an active alarm). The trip card of
  an errand shows "Next stop" with its straight-line distance and each stop's
  state and ticked items, and opens the stop list, where items are checkboxes
  ("x, not got"), "Done here" and "Remove" confirm while an alarm is active,
  removing the last armed stop uses the "End trip" dialog, and ticking every item
  shows "Everything here is ticked." without applying Done. During a trip a
  long-press asks "Add stop here?" and the new stop goes through the editor,
  pre-flight and R4. The notification of an errand reads "Errand · 3 stops ·
  next: A, 1.2 km". DIV-008 is code-fixed: the arm form's "Add another alarm" is
  disabled at three. No alarm logic changed: the order still never reaches
  evaluation (Invariant 14). Tests: ErrandPlanTest (JVM; caps, moves, prompts,
  words), ErrandPlanSemanticsTest (Compose, on the CI emulator; plan flow with
  A, B, C and items x, y / z / w, g, moves, removal, the three caps, R4 per stop,
  trip card, checkboxes, confirmations, 48 dp and 2x font) and ErrandServiceTest
  (the real TripService: plan start, notification text, boot-record labels, tick,
  edit, reorder, a refused reorder, done, remove, add mid-trip, end by removal).
  Trip-domain branch coverage is 95.1% (gate 90%).
pipeline: repository
processed: true
claims:
  - id: KC-228
    statement: >
      E3's done-when is met in CI: the Compose semantics tests for the plan
      flow, the stop and checklist editors, the caps and the TalkBack labels at
      48 dp and 2x font pass, with the JVM and instrumented service tests, and
      every job is green, Lint and boundaries included. A one-stop trip keeps
      today's flow (pin, "Wake me here", arm form); multi-stop is additive.
      Stop edits during a trip go through TripSession, keep every other alarm
      armed and evaluated (Law 2), and never turn into a failed trip (Law 1).
      DIV-008 is code-fixed.
    status: fact
    confidence: 90
    evidence_ids: [EVD-073]
    investigation: hidden-business-rules
    notes: >
      Confidence is 90: covered by emulator and JVM tests; the device check on the
      owner's phone is pending: the phone was not on the ADB tunnel during the
      session (only an emulator was attached), so no screenshots were taken. Not built here (E4): the errand alarm screen with
      checklist cards, ticking over the lock screen, the lock-screen details
      setting and the end-of-trip summary. Not built (E5, S1): Suggest order and
      search stops. Changing a stop's alarms during a trip (editAlarms) is not
      offered yet; the editor shows them read-only.
```

---

## EVD-074

```yaml
id: EVD-074
type: repository
source: Slice E4 on m8/slice-1, commits b23099a, 8e68f9f, 96e52db, d54ce7c and 0239328; CI run 48739738862 on 0239328 (every job green: specs, lint and boundaries, JVM tests and Kover, Android build with Lint and the denylist, emulator, secret scan). Run 48733558015 on d54ce7c failed in the emulator job on two test faults (a missing import, and ticks on items below the fold), fixed in 0239328
received: 2026-12-11
summary: >
  Slice E4 ships the errand alarm screen, the lock-screen checklist and the
  end-of-trip summary (FEAT-ERRAND-TRIP §3). The alarm screen shows one card per
  ringing alarm, newest first (TripSession.ringing; Invariant 15): each card
  has the stop name, the alarm's name and description, "Within 300 m of B",
  the note (3 lines, expandable) and the checklist. The content scrolls; the
  action area is pinned at the bottom and first in focus order (traversalIndex),
  holding the newest card's Dismiss (64 dp) and Snooze (72 dp); older cards
  carry their own Dismiss and Snooze above their checklist. One ringing alarm
  keeps the slice-1 layout, with its checklist added. Dismissing one alarm
  keeps the screen and the ring for the others; the screen closes with the
  last. An alarm that joins while others ring gets a fresh vibration burst,
  and the headline is a polite live region announcing "2 alarms ringing.
  Arriving at B. 1 item: z". Items are checkboxes ("x, not got") ticked
  through the service's tick action, over the keyguard too. Settings › Alarms
  has "Show stop details on the lock screen" (default on, CE DataStore); the
  service carries it in memory to the alarm screen, which reads no storage.
  Off and locked, a card shows the stop, the alarm and its radius line, plus
  "Unlock to see 2 items"; the description, note and items are hidden;
  Dismiss and Snooze work either way. The arrival notification is titled
  "<alarm name> · <stop name>" with "Within 300 m of <stop>" (or the
  description), and its public version shows the title and radius line only.
  The R25 alert names an errand's armed stops from the TripBootRecord labels
  only: "2 stops still armed: Grocer A, Pharmacy." (and "and N more" past five);
  the alarm screen gets the same line from the intent. When a trip ends, its
  summary (each live stop's state and unticked items) is written to CE storage
  off the service's scope and shown as a "Trip ended" card on the map until
  the user closes it; a one-stop trip without items writes none. Neither
  writing nor closing it starts or keeps anything running (Law 3). No alarm
  logic changed: firing, snooze and the end of the trip are as before. Tests:
  AlarmScreenTest (JVM: cards newest first, snooze re-ring order, detail lines,
  announcement, unlock hint, lock-screen rule, R25 text, summary);
  AlarmScreenSemanticsTest (Compose, CI emulator: two cards with their own
  buttons, checkboxes, ticks, 2x font with 30 items and pinned 64/72 dp
  buttons, 48 dp items, focus order, hidden details, R25 screen before
  unlock, the no-trip preview); DirectBootTest (R25 labels with no CE access);
  ErrandAlarmScreenTest (the real service with the debug simulator: two stops
  150 m apart ring as two cards, a tick from the alarm screen reaches the trip,
  dismissing one keeps the other ringing, the notification names alarm and
  stop, the summary lists y and z and closes; over the keyguard, items tick
  without unlocking, and with the setting off "Unlock to see 2 items" shows
  and Dismiss ends the trip). Trip-domain branch coverage is 95.2% (gate 90%).
pipeline: repository
processed: true
claims:
  - id: KC-229
    statement: >
      E4's done-when is met in CI: two close stops ring as two cards on one
      screen and keep ringing until each is dismissed (Invariant 15), items
      tick from the alarm screen, including over the keyguard, as TalkBack
      checkboxes, the lock-screen details setting hides the stop's details
      over the keyguard while Dismiss and Snooze still work, the R25 alert
      before unlock lists only the TripBootRecord stop labels, and the
      end-of-trip summary lists unticked items and keeps nothing alive (Law 3).
      Law 14 holds at 2x font: Dismiss and Snooze stay pinned at 64 and 72 dp
      over a 30-item list, with 48 dp items. Every job is green.
    status: fact
    confidence: 85
    evidence_ids: [EVD-074]
    investigation: hidden-business-rules
    notes: >
      Confidence is 85: covered by emulator and JVM tests only. The device check
      on the owner's phone (two close stops ringing together, a checklist card
      on the lock screen) is pending: the phone was away and the Mac emulator
      was in use by QA, so no adb was run; the coordinator does the phone check.
      The manual Law 14 pass (TalkBack, a PIN keyguard, 200% font on the device)
      stays queued. Not built here: "Done here" on the alarm screen (the stop
      list has it), and changing a stop's alarms during a trip (editAlarms).
      The summary is shown on the map's bottom slot only, not in a notification.
```

---

## EVD-075

```yaml
id: EVD-075
type: repository
source: >-
  Follow-up fixes from the owner's device test and a QA run on the emulator,
  on m8/slice-1, commits 2caafa4, 1f8baeb, 92276ff, 9a468e8, 744edfc, 54de1d1
  and a9cba0d, with the test fixes cec7a87 and 89650ac; CI run 48748878733 on
  89650ac (every job green: specs, lint and boundaries, JVM tests and Kover,
  Android build with Lint and the denylist, emulator, secret scan), and run
  48750971957 on c5b2944 with the QA fixes of EVD-076 on top. Run 48745006093
  on 92276ff hit the KSP plugin-resolution flake; run 48745523325 on a9cba0d
  failed in the emulator job on three faults fixed in cec7a87 and 89650ac: two
  alarms raised on one fix started AlarmActivity twice, stacking two screens
  (now one start per 2 s), setIntent on CONFIRM_END made ActivityScenario lose
  MainActivity (removed), and the one-row chip test assumed more than the CI
  screen's 320 dp
received: 2026-12-11
summary: >
  Four fixes. (1) The debug movement simulator (KC-176; inert in release) now
  drives through every remaining stop of the trip (live, not done) in the
  planned order, not only to the next stop: it waits at each stop at least
  5 s, then for as long as one of that stop's alarms rings, and once that
  alarm is dismissed drives on to the next; it stays at the last. The route
  logic is SimulatedRoute in feature/location/domain (JVM-tested), and every
  collector of the fixes shares one journey. The 30/100/300 km/h chips and
  Stop are unchanged. (2) When an alert rings while Kairos's map activity is
  resumed on an interactive, unlocked screen, Android shows the full-screen
  intent only as a heads-up; the phone alert adapter now also starts
  AlarmActivity itself after posting the same notification (a visible app may
  start its own activity), once for alerts raised within 2 s of each other,
  since the one screen lists every ringing alarm. MainActivity reports
  onResume and onPause to AppForeground; a failure to start is logged and leaves the notification and
  the ring as they are (Law 1). Locked and screen-off phones keep the
  full-screen intent path unchanged. (3) "End trip" in the trip notification
  no longer ends the trip from the shade while any stop has an armed or
  ringing alarm (TripSession.endNeedsConfirmation): it opens MainActivity
  (action CONFIRM_END, reordered to the front, so a ringing alarm screen is
  not closed) on the trip card's "End this trip?" dialog; with no active
  alarm left it still sends ACTION_END. This supersedes UX-BRIEF UX-16's
  "an End trip action that ends the trip" at the owner's request; no Frozen
  spec defines the action, so no divergence is logged. (4) QA polish: the
  mode chips measure their widest label and go 2 x 2 when one row would wrap
  it ("Cycl/e"), as well as at 1.5x font, with single-line labels in one row
  and 48 dp targets kept; the skin picker keeps staying open after a pick
  (UX-BRIEF §3.3) and gains a visible 48 dp "Done" beside Close; a dropped
  pin (and a pin added as a stop) asks the camera to reveal it, which eases
  it, at the same zoom and through the existing camera padding, into the
  space above the bottom slot only while it is hidden, following the slot's
  height for 1.5 s and jumping under reduced motion; the alarm editor lists
  "Phone alarm sound" right after Default, and the editor and the default
  sound and vibration dialogs fade the list's edge while more lies beyond.
  No alarm logic changed. Tests: SimulatedRouteTest (JVM: straight line at
  the speed, dwell, hold while ringing and drive on after dismissal, every
  stop in order, a stop at the start, one stop, shared journey, clock
  going backwards); ErrandTripTest.endTripAsksFirstWhileAnyStopHasAnActiveAlarm
  (JVM); ForegroundAlarmTest (CI emulator: with the full-screen intent denied
  and MainActivity resumed, an arrival brings AlarmActivity to the front);
  TripNotificationEndTest (CI emulator: the notification's End trip is an
  activity intent, opens "End this trip?", Keep trip keeps both alarms armed,
  End trip ends the trip); ErrandAlarmScreenTest now relies on the adapter
  opening exactly one alarm screen for two alarms; CommuteModeSemanticsTest
  (a 240 dp chooser goes 2 x 2 with every label on one line).
pipeline: repository
processed: true
claims:
  - id: KC-230
    statement: >
      The follow-up fixes are met in CI: the debug simulator follows every
      remaining stop in order and drives on after each stop's alarm is
      dismissed (JVM-tested route logic); an alert raised with Kairos in front
      brings AlarmActivity to the front without the full-screen intent, while
      the locked and screen-off paths and every existing safety test are
      unchanged and green (Law 1); the trip notification's End trip asks for
      confirmation while an alarm is armed or ringing; and the QA polish items
      (mode chip layout, skin picker Done, pin revealed above the bottom slot,
      alarm editor scroll hint) are in. Every job is green.
    status: fact
    confidence: 85
    evidence_ids: [EVD-075]
    investigation: hidden-business-rules
    notes: >
      Confidence is 85: covered by emulator and JVM tests only. No device was
      used: the Mac emulator was in use by QA and the phone is the owner's, so
      no adb was run; the coordinator does the device check (the simulator
      through stops A, B and C, the alarm screen over the open app, End trip
      from the shade, the four QA items). The pin reveal, the skin picker Done
      and the editor's scroll hint have no automated test. The no-active-alarm
      branch of the notification's End trip is reachable only in principle
      (a trip ends when its last alarm is dismissed), so it is covered by the
      JVM rule only.
```

---

## EVD-076

```yaml
id: EVD-076
type: repository
source: >-
  QA report on the Mac emulator (build 3943dbc, slice E3; Android 17, API 37)
  and its fixes on m8/slice-1, commits 28828d4 (F1), ce1bf2d (vibration),
  d0e828a (F2), 8526449 (F3), b7f4850 (F4), 8490e9d (F5), ae91667, b36845c
  abc0a8c and c5b2944; CI run 48750971957 on c5b2944 (every job green: specs,
  lint and boundaries, JVM tests and Kover, Android build with Lint and the
  denylist, emulator, secret scan). Run 48749556738 on abc0a8c failed to
  compile (CardAlarms internal in a public composable), fixed in c5b2944
received: 2026-12-11
summary: >
  QA found a Law 1 crash and smaller faults; each is fixed and, where it can
  be, tested. F1 (high): "Open Kairos to resume" after a process kill crashed
  with ForegroundServiceDidNotStartInTimeException and lost the trip:
  TripService.resume() launched a coroutine and returned, onStartCommand then
  saw no session and stopped the service before startForeground, and the
  empty-resume paths stopped without it too. The service now promotes itself
  synchronously (a "Resuming trip…" placeholder) for START, START_PLAN and
  RESUME before any async work, never stops while a resume restores, and a
  resume with nothing armed cancels the watchdog, disarms the boot record and
  clears the interrupted alert before leaving the foreground. A failed
  restore stays loud (Law 1). A new trip's begin() resets the watchdog and
  supersedes an old interrupted alert, so the stale watchdog that rang a
  false "Trip alarm interrupted" during a healthy trip cannot recur; an abrupt
  onDestroy no longer leaves the status claiming a running trip; End trip from
  the app uses startService. Vibration (Law 14): the ring's vibration played
  with usage UNKNOWN; it now uses VibrationAttributes USAGE_ALARM (API 33+)
  or the alarm AudioAttributes. F2: an errand alarm's detail lines named the
  trip's next stop; they now come from the ringing alarm's own card (an errand
  alarm without one names no stop). F3: the crash sheet came back on every
  return from Settings; its state belongs to the activity and survives
  recreation, a deleted report closes it, and it opens fully expanded so
  Dismiss needs no drag. F4: Settings' status-bar icons follow the app theme.
  F5: the bottom slot is capped (screen less about 300 dp, at most half the
  screen in landscape) and scrolls, so it and the rail clear the top row.
  Also: the trip card shows a snoozed alarm ("Snoozed · rings again soon")
  rather than "All alarms have rung", and "Rings near the stop (about X m)"
  while an armed alarm was armed inside its radius (R4, R17); the distance
  dialog keeps above the keyboard and its IME Done confirms. Snooze below the
  fold was seen before E4's pinned bar; a test now holds Dismiss and Snooze
  pinned and displayed on a short window. No alarm logic changed. Tests:
  ResumeAfterKillTest (CI emulator: the service stopped without ending its
  trip, as a kill leaves trip.db and the boot record; MainActivity with
  EXTRA_RESUME restores the trip in the foreground and is still running past
  the startForeground deadline; a resume with nothing stored stops, leaves no
  watchdog and disarms the record); AlarmRingTest (the vibration's usage is
  ALARM in dumpsys vibrator_manager); AlarmDetailTest (F2); CrashSheetTest
  (F3); AlarmScreenSemanticsTest (short window); TripCardTextTest (JVM).
pipeline: repository
processed: true
claims:
  - id: KC-231
    statement: >
      The QA findings are fixed in CI: resuming an interrupted trip no longer
      crashes or loses the trip, an empty resume leaves no watchdog or armed
      boot record, and a new trip resets the watchdog (Law 1); the alarm
      vibration plays as an alarm (Law 14); the alarm screen's detail names
      the ringing stop; the crash sheet stays dismissed; Settings' bar icons
      are legible; the landscape slot no longer covers the top row; the trip
      card words snoozed and "Arm anyway" alarms; the distance dialog's Done
      is reachable. Every job is green.
    status: fact
    confidence: 80
    evidence_ids: [EVD-076]
    investigation: hidden-business-rules
    notes: >
      Confidence is 80: emulator and JVM tests only, and the instrumented
      "kill" is the service stopped without ending its trip, not a real
      process kill (an instrumented app cannot kill its own process). QA should
      repeat the kill-and-resume scenario, the vibration in silent mode and DND,
      and the landscape layout on the Mac emulator; no adb was run here. F4,
      F5 and the distance dialog have no automated test. Not a DIV: no Frozen
      spec defined the faulty behaviour.
```

---

## EVD-077

```yaml
id: EVD-077
type: conversation
source: Owner's QA checklist (Google Sheet "Kairos_QA_Checklist.xlsx", docs/qa/QA-PLAN.md sections 0-13) and owner message, 2026-12-11
received: 2026-12-11
summary: >
  The owner ran the manual QA plan on build e9dace1: 41 pass, 0 fail, 25
  skipped (sections 0-5, 6.1-6.5, 9 (except 9.2), 11 and 13 passed; 6.6-6.10, 7,
  8, 9.2, 10 and 12 skipped, with section 12 planned on a real trip to
  Ankleshwar that night). The owner also reported, verbatim: "when the
  simulated trip ends then I cannot arm another trip with a farther location
  accurately as, as soon as I travel on map and zoom in, the auto focus feature
  brings me back to the simulated location as the center of the screen ...
  this can come in planning two consecutive trips in real world scenario as
  well." Cause: the debug simulator kept emitting fixes after the trip ended,
  and a pan only stopped camera-follow while a trip was active. Fixed: the
  simulator stops when the trip ends, the camera follows only during a trip,
  and any pan stops following (locate-me resumes it).
pipeline: vision
processed: true
claims:
  - id: KC-232
    statement: >
      Owner QA of build e9dace1 passed every check it ran (41 of 66, 0 fail),
      including launch, skins, mode first, disclosure, custom alarm, Arm anyway
      (PENDING_ARRIVAL), the errand start and per-stop alarm with checklist, and
      Settings. Remaining checks are lowest priority per the owner; section 12
      is the owner's real-world test.
    status: fact
    confidence: 100
    evidence_ids: [EVD-077]
    investigation: feature-inventory
  - id: KC-233
    statement: >
      Camera-follow must never trap the user: it runs only during a trip, any
      user pan hands the camera to the user, and a debug simulation stops when
      its trip ends. This keeps planning the next pin possible right after a
      trip, simulated or real.
    status: fact
    confidence: 95
    evidence_ids: [EVD-077]
    investigation: hidden-business-rules
```

---

## EVD-078

```yaml
id: EVD-078
type: repository
source: Slice E5 on m8/slice-1, commits 5066a59 and 3a98658; CI run 48789797369 on 3a98658, attempt 2 (every job green: specs, lint and boundaries, JVM tests and Kover, Android build with Lint and the denylist, emulator, secret scan). Attempt 1 failed only in Lint and boundaries on the known KSP "plugin not found" resolution flake; its other five jobs were green
received: 2026-12-11
summary: >
  Slice E5 ships the offline stop order and the straight-line path
  (FEAT-ERRAND-TRIP §3 "Order and line"; ADR-0012 point 3; DOM-ROUTING
  v1.2.0). New modules feature/routing/api (RoutingApi.suggestOrder and
  multiRoute, RouteMode with RAIL, OrderSuggestion, MultiRoute; core/kernel
  only) and feature/routing/domain (pure Kotlin). StraightLineOrder is nearest
  neighbour on straight-line distance from the held fix, or from the first stop
  with no fix. Exact ties go to the stop listed first, so it is deterministic.
  An optional fixed last stop is supported. There is no improvement pass,
  because the spec names nearest neighbour only. OfflineRouting answers every
  mode on the device with no request and nothing queued, labelled
  "Straight-line order (offline)"; the line is "Straight line (offline)", or
  "Rail: straight line (no rail routing)" on Rail, with straight legs and no
  ETA. app/ provides OfflineRouting through Hilt and maps TravelMode to RouteMode.
  "Suggest order" in the plan sheet reorders the plan only on that tap. In the
  trip's stop list it orders the stops not yet done and sends the result
  through the existing reorder intent, with done stops first. The label shows
  while the order is still the suggested one, and a manual move drops it. With
  fewer than 2 stops to order the button is disabled with "Add a second stop to
  get a suggested order." The sheets list each leg ("A → B · 1.2 km") and the
  total, announced as "From A to B, 1.2 km". On the map, the errand path is a
  dashed brand-amber line on an Ink casing under the markers. It runs from
  "You" when a fix is held through the stops still to visit, in order, and
  redraws on reorder, add, remove and done. It comes from its own GeoJSON source
  (no source-layer, so never `boundary`, Law 12), passed as PATH overlays, so
  KairosMap's signature, the skin guard and attribution are unchanged. It never
  moves the camera, which keeps EVD-077's follow behaviour. The module-boundary
  check gains rule R1i: feature sources import another context only through its
  api along a declared edge, so trip never imports routing. Tests:
  StraightLineOrderTest (JVM, 12: empty, one stop, no fix starts at the first
  stop, from a fix, ties, determinism, the nearest-first property for 1–10
  stops, fixed last, every mode including Rail, legs and totals with no ETA);
  ErrandPathTest (app JVM, 8: the plan reordered with its label, no fix, one
  stop, a stale suggestion dropped, mid-trip order with done stops, path legs
  and PATH overlay order, mode mapping); SuggestOrderSemanticsTest (Compose on
  the CI emulator, 5: the tap reorders, the label comes and goes, legs and total
  are announced, disabled with one stop, 48 dp at 1x and 2x font, trip stop
  list); PathLayerTest (instrumented on a real MapView, 3: coordinate order,
  casing under the line under the markers, own source with no source-layer,
  redrawn in place). Branch coverage: routing domain 100% (gate 70%), trip
  domain 95.2% (gate 90%). The order-shuffle and order-independence tests in
  ErrandTripTest are unchanged and green.
pipeline: repository
processed: true
claims:
  - id: KC-234
    statement: >
      E5's done-when is met in CI: a unit test of the ordering heuristic passes,
      and the boundary check confirms trip never depends on or imports routing.
      Suggest order works offline on every mode with no request, labelled
      "Straight-line order (offline)" with no ETA, and reaches the trip only as
      a reorder the user tapped (DOM-ROUTING Invariant 1). The straight-line path
      is drawn in the planned order on its own source, under the markers, and
      never moves the camera. Law 2 holds: alarm evaluation is untouched, and
      the shuffle tests still pass.
    status: fact
    confidence: 85
    evidence_ids: [EVD-078]
    investigation: hidden-business-rules
    notes: >
      Confidence is 85: covered by JVM, Compose and emulator tests only. The
      device check is pending. The owner's phone (00079344U000681) was listed
      with no TripService running, and the CI APK of 3a98658 was installed with
      adb install -r, but the phone was dozing behind its keyguard while the
      owner travelled. It was not woken or unlocked, so the Terrain Sepia and
      Vertical Night screenshots of A, B and C reordered are still to take.
      DIV-010 (open) records two readings of the Frozen text for the owner
      proxy: the order's label on Rail, and done stops kept first mid-trip.
      Not built: the gateway order and road line (R1), an undo for Suggest order
      (no spec asks for one), and a fixed-last control in the UI (the API has it).
  - id: KC-235
    statement: >
      DIV-010 is code-fixed per the owner-proxy ruling of 2026-12-11 (commit
      d478c3f; records ce0f396; CI run 48794832074 green on ce0f396, every
      job). The straight-line order is labelled by cause, with the same text
      for TalkBack: Rail "Straight-line order"; Walk, Cycle or Road with no
      network "Straight-line order (offline)"; online with the gateway
      throttled, failing or timed out "Straight-line order (road route
      unavailable)". The last is carried by StraightLineCause for R1 and tested
      now through the cause value in a table-driven test. Legs stay straight
      and carry no ETA. Mid-trip, Suggest order reorders only pending and
      arrived stops. It starts from the last held fix, else the most recently
      done stop (by doneAtElapsedMs, now on StopStatus), else the first stop
      left. Done stops stay first, in their relative order, dimmed with a check
      mark and read "Stop N, name, done". FEAT-ERRAND-TRIP v0.2.1 records the
      clarification as a patch note. The order-shuffle tests are unchanged and
      green.
    status: fact
    confidence: 85
    evidence_ids: [EVD-078]
    investigation: hidden-business-rules
    notes: >
      Covered by StraightLineOrderTest (13 JVM tests), ErrandPathTest (app JVM,
      including done stops in place, only pending and arrived stops permuted,
      and the starting-point chain) and SuggestOrderSemanticsTest (Compose on
      the CI emulator, the done-stop TalkBack text). Done stops go to the front
      even when one was listed after a pending stop, so its number then
      follows its new place. The device screenshots are still pending: the
      owner's phone was disconnected, and the owner's Mac emulator
      (emulator-5554) was not attached to the tunnel when checked.
```

---

## EVD-079

```yaml
id: EVD-079
type: repository
source: Slice 3 on m8/slice-1, commits fb54725, 581203e, 02ba9b7 and 0820cb9; CI run 49228749412 on 0820cb9 (every job green, the new gateway job included); artifact kairos-gateway (id 16724252151) with kairos-gateway.jar, its sha256 and the Dockerfile
received: 2026-12-14
summary: >
  Slice 3 ships FEAT-PROVIDER-GATEWAY's first endpoints and the app's online
  place search and single-leg route preview. backend/gateway is a separate
  Gradle build (Ktor 3.0.3 on CIO, JVM 21, kotlinx.serialization, logback; one
  shadow jar) per ADR-0007: GET /health and /metrics, POST /v1/search (Photon),
  /v1/reverse (Photon, then Nominatim) and /v1/route (the FOSSGIS-hosted OSRM
  demo, routed-foot, routed-bike and routed-car). Coordinates go in POST
  bodies only; a request with any query string gets 400 and reaches no
  provider. Unknown fields are rejected, so no label, note or trip id can ride
  along. The search bias is coarsened to 2 decimals before Photon sees it, and
  route and reverse points to 4 decimals for the query and the cache key alike.
  Caches are in memory with a short TTL and name no client. Per-client caps per
  minute (search 30, reverse 20, route 10) answer 429 with Retry-After, keyed
  by a salted hash of the address nginx forwards. Provider pacing holds
  Nominatim and OSRM to 1 request/s and Photon to 2 requests/s, refuses a
  request that would wait over 3 s (503), and cools a provider off for 60 s
  after it answers 429. Timeouts are 6 s. Errors are RFC 9457 problems that
  never echo the input. Every provider request carries the User-Agent
  "KairosGateway/0.1.0 (+https://github.com/VedantJoshi23/kairos)" and every
  answer carries the provider's attribution; routes also carry the "fix the
  map" link. The access log holds method, a known endpoint (else "(other)"),
  status and duration; provider failures log the provider and the exception
  class only. LogPrivacyTest drives every endpoint with a precise position in
  the body, the URL and the path, through success, provider 502, provider 429,
  network exceptions that quote the URL, and timeouts, with the shipped
  logback.xml and the gateway's loggers at TRACE, and finds no coordinate
  fragment in any log line. The CI job runs the tests, ktlint, the fat jar,
  then builds the Docker image (eclipse-temurin:21-jre, multi-arch, non-root,
  -Xmx256m) and checks /health and the query-string refusal on
  127.0.0.1:8787. On the app side, core/config gains HttpsGatewayTransport
  (HTTPS only, body only, 4 s connect and 8 s read timeouts, a 512 KB cap),
  reading the API base URL from the bootstrap client per request. The built-in
  API host and the exact-host allowlist are whisperingorion.duckdns.org. New
  modules feature/places/api, domain and platform (BC6) and
  feature/routing/platform (BC7) are pure JVM. PlaceSearch debounces typeahead
  to 300 ms and 3 characters, coarsens the viewport-centre bias (else the last
  held fix) to 2 decimals inside BC6, and falls back to the device with a
  notice when offline or throttled. GatewayRouting.preview asks /v1/route for
  foot, bike or car, answers Rail with a straight line and no request, and
  reports offline, busy or no-route as unavailable. The order of visit and the
  errand line stay on the device until R1. In the app, a search button in the
  map's top row opens the search sheet; a result becomes the pin, with its
  name carried into the arm form; the pin card's "Preview route" draws the
  line and shows distance, the estimate, the attribution and "Improve the
  map". docs/pages/bootstrap.json and .github/workflows/pages.yml publish only
  that file to GitHub Pages; the github-pages environment deploys from main
  only, so on m8/slice-1 the workflow checks and packages the file and skips
  the deploy.
pipeline: repository
processed: true
claims:
  - id: KC-236
    statement: >
      Slice 3's gateway, search and route preview are built and tested in CI:
      the gateway takes coordinates in POST bodies only, coarsens them for
      cache keys and the Photon bias, paces each provider within its published
      limit, caps each client with 429 and Retry-After, answers provider
      failures with 503 or 422, carries attribution and an identifying
      User-Agent, and logs no coordinates on any tested path. The app reaches it
      only through core/config's HTTPS transport and the bootstrap's allowlisted
      host. Search falls back to the device with a notice and route preview
      says unavailable offline, so Law 9 holds, and the alarm path never calls
      either (Law 2).
    status: fact
    confidence: 80
    evidence_ids: [EVD-079]
    investigation: technical-architecture
    notes: >
      Confidence is 80: covered by JVM tests with mocked providers and the
      image smoke test, not yet by a deployed gateway or a device. Not deployed
      (the lead deploys after CI). The Pages file is not live until the
      workflow runs on main or the github-pages environment allows this
      branch. Open: DIV-011 (no offline pack index or Codex, so offline search
      finds nothing yet) and DIV-012 (/v1/crash, Play Integrity and the
      generated OpenAPI). Left for later slices: M2 ranker, M3 boost, R1
      multi-stop route, N1 guidance.
  - id: KC-237
    statement: >
      The FOSSGIS-hosted OSRM demo serves car, bike and foot profiles under the
      usage policy "use a valid user agent", "one request per second max" and
      "no scraping, no heavy usage", with attribution and a "fix the map" link
      required. The gateway assumes the per-profile paths
      routing.openstreetmap.de/routed-{car,bike,foot}/route/v1/driving/; the
      demo-server wiki and the about page do not spell those paths out, so the
      template is configurable (KAIROS_OSRM_URL_TEMPLATE).
    status: inference
    confidence: 70
    evidence_ids: [EVD-079]
    investigation: technical-architecture
    notes: >
      Read on 2026-12-14 with a fetch tool from
      github.com/Project-OSRM/osrm-backend/wiki/Demo-server and
      routing.openstreetmap.de/about.html (model-extracted digests, so capped).
      The full German policy at fossgis.de was not read. The path template is
      to be confirmed by the first live route after deployment.
```

---

## EVD-080

```yaml
id: EVD-080
type: other
source: M0 research, 2026-12-14. Live queries to the deployed gateway (POST https://whisperingorion.duckdns.org/v1/search, 11 queries, 1.5 s apart) and to Photon directly (photon.komoot.io/api, 17 queries, 2 s apart, identifying User-Agent), plus the OpenMapTiles poi layer files poi.yaml, mapping.yaml and class.sql on master, read with a fetch tool
received: 2026-12-14
summary: >
  Checks KC-216 before M2 and M3. Queries: Ankleshwar, Andheri, Dadar, Kalupur,
  Mumbai Central, "Ahmedabad bus stand", "bus stand", Geeta Mandir, BRTS,
  "cycle", Alexanderplatz, Gare du Nord, Gare de Lyon and Velib, biased to
  Ankleshwar, Mumbai, Ahmedabad, Berlin and Paris. (1) Photon returns exactly
  one osm_key and osm_value per result, and the gateway passes them through as
  osmKey and osmValue. (2) osm_tag accepts key:value, a key alone
  (osm_tag=railway), a value alone (osm_tag=:station) and exclusion
  (osm_tag=!railway); repeated include parameters are OR'ed (railway:station
  plus highway:bus_stop for "Gare du Nord" returned both kinds and nothing
  else). (3) Observed values: stations railway=station (main-line and metro,
  e.g. Ankleshwar Junction, Kalupur, Andheri, Dadar, Gare du Nord) and
  railway=halt (Ankleshwar Udyog Nagar); stop positions railway=stop, often
  three to eight per station in Mumbai; railway=platform; railway=subway_entrance
  and railway=train_station_entrance; building=train_station; buses
  highway=bus_stop and amenity=bus_station (Gujarat "bus stand" names are mostly
  amenity=bus_station); bikes amenity=bicycle_rental (Vélib, Velibleu),
  amenity=bicycle_parking and shop=bicycle. Ahmedabad's BRTS "stations" came
  back as highway=service ways only. (4) No result in any query carried a
  public_transport key: osm_tag=public_transport (key only) returned 0 for
  "Gare du Nord" and public_transport:station and public_transport:platform
  returned 0 for Ankleshwar and Andheri, although these OSM objects carry
  public_transport tags. Photon reports the railway, highway or amenity tag
  instead. (5) OpenMapTiles poi layer: subclass is the raw OSM value and class
  a grouping, and the OSM key is not exported. railway=station, halt and
  tram_stop give class railway with subclass station, halt or tram_stop;
  railway=subway_entrance and train_station_entrance give class entrance;
  highway=bus_stop and amenity=bus_station give class bus with subclass
  bus_stop or bus_station; bicycle_rental, bicycle_parking, parking and fuel are
  their own class and subclass; shop=bicycle gives bicycle/bicycle;
  amenity=taxi gives subclass taxi, but office=taxi gives the same subclass.
  railway=platform, railway=stop, every public_transport value and
  amenity=bicycle_repair_station are not in the poi layer at all.
pipeline: other
processed: true
claims:
  - id: KC-238
    statement: >
      KC-216 holds in part. Photon gives one OSM key and value per result, and
      repeated osm_tag include filters OR together, so one tag-filtered boost
      query per mode works (ADR-0014 point 1). Every tier-A entry of
      FEAT-PLACE-SEARCH v1.1.0 is a value Photon returns and the OpenMapTiles
      pack can express, so tier A is confirmed for Rail, Road and Cycle. Tier B
      is partly dead: public_transport=station and public_transport=platform
      never come back from Photon or the pack, so they boost nothing online or
      offline. Rail places that do come back and sit in no tier are
      railway=platform, railway=stop, railway=train_station_entrance and
      building=train_station. amenity=bicycle_repair_station is online-only.
      Offline, class and subclass map to the same key and value (railway/station
      gives railway=station, bus/bus_stop gives highway=bus_stop,
      entrance/subway_entrance gives railway=subway_entrance), except taxi,
      whose key is ambiguous.
    status: fact
    confidence: 85
    evidence_ids: [EVD-080]
    investigation: technical-architecture
    notes: >
      Proposed FEAT-PLACE-SEARCH v1.2.0 tier table, a formal revision for the
      owner proxy (ADR-0001). The code follows the Frozen v1.1.0 table until it
      is approved. Rail tier B becomes railway=subway_entrance,
      railway=train_station_entrance, railway=platform and railway=stop, and
      drops public_transport=station and public_transport=platform. Road tier B
      becomes amenity=parking, amenity=fuel and amenity=taxi, and drops
      public_transport=station. Tier A and Cycle are unchanged. The
      railway=stop rows (Mumbai) are duplicates of the station, so they belong
      in tier B, behind the station. Dropping the public_transport entries is
      harmless either way, because nothing carries them; they are only dead
      osm_tag filters in M3's boost query. Confidence is 85 because these are
      28 queries in 5 cities, and the OpenMapTiles finding comes from a
      model-extracted digest of the yaml (poi.sql and the stop aggregation SQL
      were not read). The offline half (places.db osmKey and osmValue at index
      time) waits for the pack index (DIV-011); the mapping above is its input.
```

---

## EVD-081

```yaml
id: EVD-081
type: repository
source: Slice M2 on m8/slice-1, commits d46c8f1 and c52a2ef; CI run 49245708816 on c52a2ef (every job green), artifact kairos-debug-apk (id 16730779965)
received: 2026-12-14
summary: >
  M2 adds the commute-mode ranker (DOM-PLACES v1.1.0 §2, Invariants 4 and 5;
  FEAT-PLACE-SEARCH v1.1.0 §3; ADR-0014). feature/places/api gains SearchBoost
  (RAIL, ROAD, CYCLE, WALK, NONE), PlacesApi.search gains boost and walkFrom,
  and SearchOutcome carries the boost. ModeRanker in feature/places/domain is
  pure. It holds the Frozen v1.1.0 tier tables, sorts tier A, then B, then the
  rest, stable within a tier (provider order, then boost-query extras), drops
  extras that repeat a primary result, and shows at most 10 rows. Over the cap
  it cuts extras first, then non-boosted rows beyond a reserve of min(3, n),
  then boosted primaries, so no primary result is lost unless the primary list
  alone exceeds 10 (the gateway limit is 8). WALK boosts places within 2 km
  straight-line of the held fix, else of the caller's point, and never asks for
  a fix. The origin stays on the device; only the coarsened bias is sent.
  PlaceSearch ranks online and offline answers with the same call. app/ maps
  TravelMode to SearchBoost (NONE before the first choice), and the search
  sheet passes the commute mode and the held fix. A boosted row shows the
  mode's icon, labelled for TalkBack ("Railway station", "Bus stop", "Bike
  rental", "Within 2 km"). ModeRankerTest is table-driven. It covers per-boost
  tier order on a fixture shaped like M0's Ankleshwar answer, tiers per table
  entry, stability with extras, never-a-filter set equality for every boost,
  the minimum-3 rule (4, 2 and 0 others), duplicate extras, WALK distance from
  two origins and none, the labels, and online and offline parity.
pipeline: repository
processed: true
claims:
  - id: KC-239
    statement: >
      Search results are ranked by commute mode on the device, online and
      offline alike, by one pure ranker that re-orders and never removes
      (DOM-PLACES Invariants 4 and 5). The table-driven JVM tests and every CI
      job passed on c52a2ef. Rail lifts railway=station, halt and tram_stop.
      Road lifts bus stations and stops. Cycle lifts bike rental and parking.
      Walk lifts places within 2 km of the held fix.
    status: fact
    confidence: 85
    evidence_ids: [EVD-081, EVD-080]
    investigation: technical-architecture
    notes: >
      Not yet seen on a device. Open: the offline index, so that offline
      results carry osmKey and osmValue (DIV-011); the proposed v1.2.0 tier B
      table (KC-238), pending the owner proxy; and M3 (the gateway boost query,
      whose extras enter through ModeRanker.rank(extras = ...), plus the mode
      icon and placeholder in the search field).
```

## EVD-082

```yaml
id: EVD-082
type: repository
source: Slice R1 on m8/slice-1, commits 484f27a, ffa787d, 636c350, 0d7b747 and 71f538b; CI run 49251705392 on 71f538b (every job green), artifact kairos-debug-apk; gateway artifact from CI run 49250513696 (gateway job green on 636c350, gateway source unchanged since) deployed on the VM as kairos-gateway:636c350 and checked live over https://whisperingorion.duckdns.org on 2026-12-14
received: 2026-12-14
summary: >
  R1 adds the road order and line (ADR-0012; FEAT-PROVIDER-GATEWAY v1.1.0;
  FEAT-ROUTE-PREVIEW v1.1.0; FEAT-LOCATION-CONSENT v1.1.0). The gateway (0.2.0)
  gains POST /v1/route/multi: an optional origin and 1 to 10 stops, the
  profile, optimise and fixedLast, nothing else (unknown fields are refused).
  Points are coarsened to 4 decimals for the provider queries and the cache
  keys. Optimised, it asks the FOSSGIS OSRM trip service (source=first;
  roundtrip=true, or roundtrip=false&destination=last with a fixed last stop)
  for the order only, then the route service through the stops in that order
  for the legs and the line, so the round trip's closing leg is never drawn
  (KC-196). A fixed order asks route alone. Both answers are cached for 10
  minutes and count against OSRM's 1 request/s pace. NoTrips, NoRoute and
  provider failures are 503; the per-client cap is 6 a minute (429 with
  Retry-After). MultiRouteTest covers the trip and route URLs and parameters,
  fixed last, fixed order, no origin, one stop, NoTrips, failures, leg-count
  checks, the cache, the cap and strict bodies; LogPrivacyTest now drives the
  endpoint too. In the app, GatewayRoutePort posts /v1/route/multi through
  core/config's HttpsGatewayTransport (off the main thread, never throws).
  GatewayRouting.suggestOrder returns the road order for Walk, Cycle and Road,
  with the road line for that order kept in memory, so drawing it asks
  nothing more; multiRoute returns the road line, legs with road distance and
  duration, and the OSRM attribution. Rail never asks (ADR-0014). Offline the
  order and line are straight and labelled "(offline)"; throttled, failing,
  NoTrips, over the client's own pace, or before the v1.1.0 disclosure, they
  are straight and labelled "(road route unavailable)" (DIV-010 ruling). The
  client keeps to 5 requests a minute, waits out Retry-After (30 s when none
  is given) and keeps lines in memory for 10 minutes, matching the same mode
  and stops from an origin within 150 m. The line's origin is the fix held
  when the stops, their order, the mode or the consent last changed (or the
  first fix after that), so a walk along it sends nothing (ADR-0012 point 2:
  never polled); a stop marked done changes the stops, so the line is
  refetched from You through the stops still to visit. The active trip line,
  single-destination and errand alike, follows the roads in Walk, Cycle and
  Road (owner request on the device walkthrough, 2026-12-14). The map draws a
  road line solid and a straight line dashed, from one source (PathLayerTest).
  The path panel lists each leg with distance and road estimate, the total and
  the attribution; the trip card's next-stop distance stays straight-line
  (Law 2). location.db v2 adds disclosureVersion to ConsentRecord (existing rows
  are 1); the disclosure names errand routes and order and turn-by-turn
  guidance, which send positions to Kairos's server transiently during a trip,
  and records version 2. A user whose consent is on version 1 sees it once a
  session before the first route request; alarms keep working on version 1,
  and "Not now" records nothing. Live check: /health answers version 0.2.0;
  /v1/route (Mumbai, foot) 200 in 1.7 s; /v1/route/multi optimised (Colaba
  and three stops, foot) 200 in 1.2 s with order [1, 0, 2], three legs and a
  40-point line; fixed order (car) 200 with two legs; a labelled stop 400; the
  access log holds method, path, status and duration only.
pipeline: repository
processed: true
claims:
  - id: KC-240
    statement: >
      Errand orders and trip lines follow the roads in Walk, Cycle and Road:
      the gateway's /v1/route/multi answers the OSRM trip order and a route
      line with per-leg distance and duration, live on the deployed gateway,
      and the app draws it from You through the stops still to visit, for
      errands and single-destination trips. Offline, throttled or failing it
      falls back to the straight line with the DIV-010 labels, Rail stays
      straight with no request, requests wait for the v1.1.0 disclosure and
      are never polled, and alarms never read any of it (Law 2).
    status: fact
    confidence: 80
    evidence_ids: [EVD-082]
    investigation: technical-architecture
    notes: >
      Covered by JVM tests (gateway, routing domain and port, app), the
      instrumented map layer test and the live gateway check; not yet seen on
      the owner's phone. Open: DIV-013 (mocked providers, not Testcontainers),
      DIV-014 (no per-leg "No road route" on NoTrips), the owner-proxy review
      of the v1.1.0 disclosure lines against KC-092 (FEAT-LOCATION-CONSENT §9),
      and no refetch on a large move without a stop change, which ADR-0012
      point 2 does not allow (the line keeps its start until a stop changes).
```

---

## EVD-083

```yaml
id: EVD-083
type: conversation
source: Owner-proxy review (ADR-0001; PRM-REVIEW) of the FEAT-PLACE-SEARCH v1.2.0 tier-table proposal (KC-238) and of the FEAT-LOCATION-CONSENT v1.1.0 disclosure wording built in slice R1 (EVD-082), 2026-12-14
received: 2026-12-14
summary: >
  (1) Tier table. Checked against EVD-080, DOM-PLACES Invariants 4 and 5,
  ADR-0014 and Laws 2, 3, 5, 9 and 10: the change only re-orders rows and
  drops osm_tag filters that match nothing, so no Law, invariant or boundary
  moves. APPROVE with edits P1 to P3. P1: building=train_station, which
  EVD-080 saw come back in no tier, joins Rail tier B (it is the station
  itself, so it ranks with the entrances, behind tier A). P2: a note on the
  offline mapping (entrances map; platform, stop, building=train_station and
  bicycle_repair_station are online only; taxi is not mapped). P3: an edge
  case for stations mapped only as highway=service, such as Ahmedabad BRTS:
  no table entry, because boosting highway=service would lift every service
  road; they stay in provider position and are never filtered. Written as
  FEAT-PLACE-SEARCH v1.2.0, Frozen, with FEAT-PROVIDER-GATEWAY v1.2.1 citing
  it. DOM-PLACES holds no tier table and is unchanged. (2) Disclosure. Checked
  against KC-092, STD-COMPLIANCE rule 2, Play's prominent-disclosure rules
  (says "location", names each feature, states what is sent and to whom, shown
  before the request, an affirmative "Continue" and a "Not now") and Laws 3,
  5, 8 and 12. Two accuracy defects in the R1 line: it said positions are sent
  "during a trip", but the errand plan asks for the order and the road line
  before any trip starts; and it said they are sent to Kairos's server and
  "are not kept", but the gateway passes them to a third-party OpenStreetMap
  routing service (FOSSGIS OSRM, later possibly Valhalla) and caches answers
  for 10 minutes under coarsened keys, so "not kept" overstated Law 5, which
  promises only that nothing is stored linked to a user or client. APPROVE
  with the wording edit, applied in DisclosureScreen.kt (text only): the row
  is now "Road routes and turn-by-turn guidance, to draw routes along the
  roads, suggest an order for your errand stops and guide you. When you plan
  or follow a route, your position and your stops are sent through Kairos's
  server to an OpenStreetMap routing service, only to answer that request.
  Kairos doesn't store them with anything that identifies you." The rest of
  the screen (the trip-time and on-device lines, Continue, Not now) is the
  reviewed v1.0.0 copy and stands. "Not now" on the re-prompt recording
  nothing is accepted: no consent was given, the version-1 record stays in
  force for alarms, and a declined row would read as a withdrawal under the
  current ConsentRecord semantics.
pipeline: vision
processed: true
claims:
  - id: KC-241
    statement: >
      Owner proxy approved FEAT-PLACE-SEARCH v1.2.0 on 2026-12-14 with edits
      P1–P3 and froze it: Rail tier B is railway=subway_entrance,
      railway=train_station_entrance, railway=platform, railway=stop and
      building=train_station; Road tier B is amenity=parking, amenity=fuel
      and amenity=taxi; tier A, Cycle and Walk are unchanged; no
      public_transport entry remains. FEAT-PROVIDER-GATEWAY v1.2.1 cites it.
    status: fact
    confidence: 100
    evidence_ids: [EVD-083, EVD-080]
    investigation: recommendations
    notes: >
      Follow-up for the code: ModeRanker's tables and ModeRankerTest move to
      v1.2.0 (Frozen spec, so the code is what changes; Oriveda ADR-0005), and
      M3's boost query uses the v1.2.0 filters. Watch item, not a blocker:
      Mumbai returns three to eight railway=stop rows per station, which now
      sit in tier B and may fill rows under the 10-row cap; the minimum-3 rule
      still protects other results.
  - id: KC-242
    statement: >
      Owner proxy approved the FEAT-LOCATION-CONSENT v1.1.0 disclosure wording
      on 2026-12-14 with one wording edit (plan-time requests and the
      third-party routing service named; "not kept" replaced by the Law 5
      promise), applied in DisclosureScreen.kt. FEAT-LOCATION-CONSENT §9's
      KC-092 review item is met for v1.1.0.
    status: fact
    confidence: 100
    evidence_ids: [EVD-083, EVD-082, EVD-019]
    investigation: recommendations
    notes: >
      No escalation: the edit makes the copy more complete, not less, and no
      Law changes. For the owner's release checklist (STD-COMPLIANCE rule 3):
      the Data safety form must list location shared transiently with the
      routing provider, and the privacy policy must name that purpose. A
      follow-up patch to FEAT-LOCATION-CONSENT §3 may align "during a trip"
      with the plan-time requests the code already makes.
```

---

## EVD-084

```yaml
id: EVD-084
type: repository
source: Layout rework on m8/slice-1 (owner request relayed by the lead, 2026-12-14), commits 08ff170, c886fa3, 7536153 and 4955ca8; CI run 49273387155 on 4955ca8 (every job green), artifact kairos-debug-apk
received: 2026-12-14
summary: >
  The owner asked that a running trip shrink to a small widget instead of
  covering half the screen (landscape clipped End trip), that search stay
  pinned at the top, and that the travel mode move elsewhere. Built: during a
  trip, single-destination and errand, the bottom slot shows a collapsed
  widget (amber border and pulsing dot; the destination or "Next stop: name";
  the straight-line distance with the next alarm, or "stop N of M"; 48 dp
  "End trip", which opens the same confirm dialog, and "Show trip details").
  A tap expands it to the full trip card, which gains "Hide trip details";
  the state is kept across rotation and each new trip starts collapsed. The
  top bar is a persistent search bar (placeholder follows the mode; disabled
  with "Search is off during a trip", because S1 is not built), a 48 dp map
  style button (swipe and TalkBack actions kept) and Settings. The travel-mode
  button moves to the top of the right rail, above 2D/3D and locate-me
  (DIV-015). In landscape the bottom slot is at most 480 dp wide at the start
  edge beside the rail and scrolls in the measured height between the top bar
  and the bottom; the arm, search and errand sheets cap at 480 dp. Bugs from
  the lead's walkthrough: B1, the route preview now resets (and drops a late
  answer) on a new pin, a re-picked result or a mode change; B2, a straight
  (Rail) preview no longer repeats the pin card's distance; B3, search rows
  carry a category icon on the left (plain pin otherwise) and identical
  name-and-detail rows show once (DIV-016); B4, no lost tap was found: the
  second tap is the R26 warnings-first "Start anyway" (UX-BRIEF §3.5), and the
  form now says so beside the button. Tests: LayoutReworkTest (JVM) and
  TripWidgetSemanticsTest (Compose: one-line TalkBack reading, 48 dp actions,
  End trip one tap away with its dialog, expand and collapse, 200% font, the
  disabled search bar). MapScreen is split into MapTopChrome and
  MapBottomChrome, and its two stale detekt baseline entries are removed;
  MainActivity did not grow (the disclosure dialog moved to DialogWindows).
pipeline: repository
processed: true
claims:
  - id: KC-243
    statement: >
      During a trip the map shows a small collapsed trip widget with End trip
      one tap away, expandable to the full card; search is a bar pinned at the
      top; the travel mode sits in the right rail; in landscape cards and
      sheets are width-capped and scroll instead of clipping; and B1 to B3 are
      fixed, with B4 explained and clarified in the UI.
    status: fact
    confidence: 75
    evidence_ids: [EVD-084]
    investigation: technical-architecture
    notes: >
      Covered by JVM and Compose semantics tests and the green CI run; not yet
      seen on the owner's phone in portrait or landscape (QA-PLAN "Layout
      rework checks"). Open: DIV-015 and DIV-016 await owner-proxy patch
      revisions of FEAT-COMMUTE-MODE and FEAT-PLACE-SEARCH.
```

---

## EVD-085

```yaml
id: EVD-085
type: repository
source: Top search and the map style pill on m8/slice-1 (owner request relayed by the lead, 2026-12-14), commits 5855ecc and 83cdd42; CI run 49278043275 on 83cdd42 (every job green), artifact kairos-debug-apk
received: 2026-12-14
summary: >
  The owner: "When the search bar is pressed the input still opens just above
  the keyboard, I want that to stick to the top, and the terrain changing icon
  now complete circle instead of an rounded oval, it used to be, so swiping
  across does not feel intuitive". Built: tapping the search bar opens a
  full-screen search panel (PlaceSearchPanel) whose field is pinned at the
  top under the status bar (back arrow "Close search", the mode's
  placeholder, "Clear search"), with the hint, notice, results (category
  icons and dedupe, B3) and attribution listed top-down below it; the panel
  ends at the keyboard (imePadding) and the results scroll in the height
  left. System back or the arrow closes it, a pick drops the pin, the map's
  chrome is hidden from TalkBack while it is open, and the status-bar icons
  follow the theme. Field and results cap at 560 dp at the start edge in
  landscape. The bottom search sheet (PlaceSearchSheet) is removed. The map
  style control is a pill again (layers icon, style name ellipsised, 3D
  badge, expand mark; min 104 dp, at most 45% of the row and 220 dp) between
  the search bar and Settings; swipe left or right steps styles and the
  content follows the finger, tap opens the picker, TalkBack keeps Next and
  Previous map style. The search bar shows "Search" when its placeholder does
  not fit (TalkBack reads the full words). On rows under 320 dp or at 150%
  font and more the pill takes its own row under the search bar (TopRowFit).
  The fling threshold is now converted from 600 dp/s to pixels. Tests:
  TopSearchSemanticsTest (Compose: field focused at the top above the hint,
  results below the field, attribution, pick, system back and the arrow
  close, 48 dp arrow; the pill is 48 dp tall and at least 104 dp wide, swipes
  both ways, and offers the two TalkBack actions) and LayoutReworkTest (JVM:
  short search words, TopRowFit). MainActivity stays under detekt LargeClass.
pipeline: repository
processed: true
claims:
  - id: KC-244
    statement: >
      Search opens at the top: the field is pinned under the status bar with
      the results below it and the keyboard below them, in portrait and
      landscape; and the map style control is a swipeable pill with the style
      name in the top row (or its own row when narrow or at large fonts).
    status: fact
    confidence: 75
    evidence_ids: [EVD-085]
    investigation: technical-architecture
    notes: >
      Covered by Compose semantics and JVM tests and the green CI run; not
      yet seen on the owner's phone (QA-PLAN L.12 and L.13). DIV-015 gains a
      note (pill back, mode stays in the rail); no new divergence.
```

---

## EVD-086

```yaml
id: EVD-086
type: repository
source: Slice M3 on m8/slice-1, commits eb5d032, a9199a0 and f1521c0; CI runs 49279094948 on eb5d032 and 49280111467 on f1521c0 (every job green), artifacts kairos-gateway and kairos-debug-apk; gateway 0.3.0 from run 49279094948 deployed on the VM as kairos-gateway:eb5d032 and checked live over https://whisperingorion.duckdns.org on 2026-12-14
received: 2026-12-14
summary: >
  M3 adds the online mode boost (ADR-0014; FEAT-PROVIDER-GATEWAY v1.2.1;
  DOM-GATEWAY v1.2.0; FEAT-PLACE-SEARCH v1.2.0; FEAT-COMMUTE-MODE §3, §7).
  Ranker: ModeRanker's tables move to v1.2.0 (Rail tier B subway and train
  station entrances, platform, stop, building=train_station; Road tier B
  parking, fuel, taxi; no public_transport entry). Extras from the boost
  query that repeat a listed row are dropped: the same place, or, outside
  tier A, a row of the same name within 500 m, so a station's stop
  positions cannot fill the list (the KC-241 watch item; tested on an
  Andheri fixture with five stops, a platform and the station building, and
  on a 14-row list where min(3, n) others survive). Gateway 0.3.0:
  POST /v1/search takes boost (RAIL, ROAD, CYCLE, WALK, NONE; anything else
  400). For Rail, Road and Cycle one Photon query with the mode's tier A and
  B osm_tag filters (limit 5, the same coarse bias and language) runs beside
  the primary one, at the next Photon slot, both cached for 10 minutes under
  coarsened keys; extras that repeat a primary result are dropped and follow
  it, with primaryCount and boostApplied in the answer. The boost query is
  decided before the primary takes its slot and skipped when Photon said 429
  or 5xx in the last 60 s, is cooling off or has a queue; a failure, a
  timeout (3 s budget) or a skip returns the primary results with
  boostApplied false, never an error; the search counts once against the
  client cap. Metrics count skipped and failed boosts. BoostSearchTest (Ktor
  testApplication, MockEngine; DIV-013) covers the URL and filters per mode,
  merge and dedupe, Walk and none, the 400, a 5xx then the 60 s skip, slow
  and timed-out boosts, a primary failure, a 429, a Photon queue, the caches
  and the client cap; LogPrivacyTest drives boosted searches. App:
  GatewayPlaces sends the boost (a category; none for NONE) and splits the
  answer at primaryCount; PlaceSearch ranks primary plus extras and keeps
  the unranked answer. In the full-screen search panel the mode is a 48 dp
  icon button inside the field before Clear (DIV-017), with the rail
  button's TalkBack words and menu; the placeholder follows the mode
  ("Search stations and places", "Search stops and places", "Search
  places"). A mode change re-ranks the shown rows on the device, and the
  query goes out again only when the new mode has a boost query the answer
  lacks (SearchModeSemanticsTest). Live: /health 0.3.0; a plain search 200;
  Rail "Andheri" (Mumbai bias) boostApplied true with 8 primary rows
  (station, stops, platform, building, all named Andheri; the boost answer
  only repeated them); Rail "Ankleshwar" boostApplied true, two extra
  railway=platform rows named Ankleshwar Junction (which the ranker drops as
  repeats of the station); Road "Geeta Mandir" boostApplied true; boost
  "TRAIN" 400. Seven searches 2 s apart (9 Photon requests); the container
  log holds method, path, status and duration only, no decimal coordinate.
pipeline: repository
processed: true
claims:
  - id: KC-245
    statement: >
      Search boosts by travel mode online: the deployed gateway adds one
      tag-filtered Photon query for Rail, Road and Cycle under the Photon pace
      and caches and falls back to the primary results whenever it is
      skipped or fails, and the app ranks primary results plus extras with
      the v1.2.0 tiers, never dropping a primary result and never letting a
      station's repeated stop rows crowd the list. The mode can be changed
      inside the search field, which re-ranks in place.
    status: fact
    confidence: 80
    evidence_ids: [EVD-086, EVD-080, EVD-083]
    investigation: technical-architecture
    notes: >
      Covered by JVM, gateway and Compose tests, the green CI runs and the
      live check; not yet seen on the owner's phone (QA-PLAN M3.1-M3.5).
      Open: DIV-013 (mocked providers, not Testcontainers, also for M3),
      DIV-017 (mode button at the trailing end of the field), DIV-011
      (offline index without osmKey and osmValue). Photon request volume per
      settled query is 1-2 (TD1 watch item), with the boost answer reused
      across limits for 10 minutes.
```

---

## EVD-087

```yaml
id: EVD-087
type: conversation
source: Owner-proxy review (ADR-0001; PRM-REVIEW) of DIV-015, DIV-016 and DIV-017, which come from the owner's UI requests of 2026-12-14 (EVD-084, EVD-085, EVD-086; UX-BRIEF §3.2 amendments), 2026-12-14
received: 2026-12-14
summary: >
  All three gaps are layouts the owner asked for himself, so the specs follow
  the build. Checks, each against the code on m8/slice-1 and its tests:
  (1) FEAT-COMMUTE-MODE §1 "always visible": the right-rail mode button shows
  whenever the map chrome shows, during a trip too (R29 mid-trip change), and
  the full-screen search panel, which hides the map chrome, carries its own
  mode button inside the field; the placeholder still follows the mode; one
  `commuteMode` behind every control. Pass. (2) Law 14 and STD-ACCESSIBILITY
  rule 2: the rail and in-field mode buttons are 48 dp and read "Travel mode:
  <mode>. Double-tap to change." ("not chosen" before the first choice), with
  an anchored menu (CommuteModeSemanticsTest, SearchModeSemanticsTest); the
  chooser and arm form pass at 200% font (CommuteModeSemanticsTest); result
  rows are at least 48 dp and clickable with a label, boosted icons keep the
  TalkBack label and unboosted icons are decorative. Pass. The rail button is
  not under a 200% font test; its label is a 10 sp caption under an icon and
  its content description carries the mode, so this is a follow-up, not a
  blocker. (3) DOM-PLACES Invariant 4 and the minimum-3 rule: the identical-row
  collapse (PlaceRows.dedupe) runs on the display list after ranking and the
  10-row cap, so the ranker's output is unchanged; the M3 extras rule drops
  only boost-query extras, which are not unboosted results. Pass. Risk found:
  the collapse keys on name and detail only. Online, the gateway's detail line
  holds street, district, city, state and country, so only places on the same
  street merge; offline rows may have no detail line, which would merge
  same-named places far apart once the pack index ships (DIV-011). Laws 2, 3, 5
  and 9 are not touched (no timing, no location request, nothing sent or
  stored, the same pure ranker online and offline). Verdict: APPROVE DIV-015
  and DIV-017 as FEAT-COMMUTE-MODE v0.1.1 (mode at the top of the right rail;
  inside the search field at the trailing end before Clear), and DIV-016 as
  FEAT-PLACE-SEARCH v1.2.1 (category icons, the display-only collapse, the M3
  extras rule) with two edits: an edge case for two real places that look
  identical, and the condition that the offline index gives rows a detail line
  or the collapse also compares position. Both revisions are Frozen; the three
  DIVs close as spec-updated. UX-BRIEF §3.2 gains an M3 note.
pipeline: vision
processed: true
claims:
  - id: KC-246
    statement: >
      Owner proxy approved FEAT-COMMUTE-MODE v0.1.1 on 2026-12-14 and froze
      it: the 48 dp mode button sits at the top of the right rail on the home
      map, during a trip too, and in the full-screen search panel it is an
      icon button inside the field at the trailing end before Clear; the
      placeholder follows the mode; labels, menu and `commuteMode` unchanged.
      DIV-015 and DIV-017 are spec-updated.
    status: fact
    confidence: 100
    evidence_ids: [EVD-087, EVD-084, EVD-085, EVD-086]
    investigation: recommendations
    notes: >
      No escalation: owner-requested layout, no Law, spend, identity or store
      risk. Follow-up for a later slice: a Compose test of the rail mode
      button at 200% font (label not clipped, 48 dp kept).
  - id: KC-247
    statement: >
      Owner proxy approved FEAT-PLACE-SEARCH v1.2.1 on 2026-12-14 and froze
      it: every result row has a category icon (boosted rows tint it and keep
      the TalkBack label); rows with the same name and detail show once,
      display only, after ranking; a boost-query extra that repeats a listed
      row (same place, or outside tier A the same name within 500 m) is
      dropped. DOM-PLACES Invariant 4 is unchanged. DIV-016 is spec-updated.
    status: fact
    confidence: 100
    evidence_ids: [EVD-087, EVD-084, EVD-086, EVD-083]
    investigation: recommendations
    notes: >
      Binds the offline slice (DIV-011): offline rows carry a detail line, or
      the collapse also compares position, before the pack index ships.

---

## EVD-088

```yaml
id: EVD-088
type: repository
source: Slice S1 on m8/slice-1, commits d5e182c, bd85296 and 6ea176c; CI run 49287137923 on 6ea176c (every job green, the emulator job running the app's Compose semantics tests), artifact kairos-debug-apk; runs 49284535657 and 49285888631 failed only on the LocationInterpolation detekt rule, fixed in 6ea176c
received: 2026-12-14
summary: >
  S1 builds search stops through app/ (FEAT-ERRAND-TRIP v0.2.1 §2 "via
  app/" and §3 "Adding stops"; FEAT-PLACE-SEARCH v1.2.1). The search bar is
  no longer off during a trip: it opens the same full-screen panel, with the
  running trip's mode as its placeholder and boost (a change there changes
  the trip's mode, like the rail button). Opening it hands the camera to the
  user (EVD-077); locate-me resumes following. A result picked during a trip
  draws a labelled marker and opens a place card in the bottom slot: the
  name, the straight-line distance (Law 2), "Add as stop N" (off at 10 stops
  with "Up to 10 stops per trip") and Close; no 'Wake me here', which would
  replace the trip. "Add as stop" opens the existing new-stop editor
  (AddStopSheet) named after the place (60 characters at most) with one
  alarm, so pre-flight (R26), the R4 dialog and the 1-3 alarm cap apply as
  for the long-press "Add stop here?", which still works. The trip service
  arms the stop's alarms at once (TripSession.addStop). Law 1: the app waits
  up to 5 s for the stop to appear in the trip's status with every alarm;
  otherwise a dialog says "Couldn't add <name> to the trip. Its alarm is not
  set." While planning, a searched place's "Add stop" now keeps its name.
  The road line refreshes through the new stop because the line's request is
  keyed on the stops (rememberErrandPath, one request per edit, never
  polled); the applied-order label drops, so "Suggest order" is offered
  again; the trip widget and notification count the new stop from the
  status. The Codex half and 'Route' on the mid-trip card are open as
  DIV-018. Tests: SearchStopsTest (JVM: editor opened with the place's name,
  name cap, plan naming, overlays with and without a trip, the landed check,
  log-safe toString), SearchStopsSemanticsTest (Compose: Add as stop N with
  no Wake me, cap disabled with the reason, 48 dp Close, 200% font, the
  failure dialog), and TripWidgetSemanticsTest (the bar is enabled and
  opens search). No domain change; MainActivity shrank (overlays and the
  no-map trip card moved out).
pipeline: repository
processed: true
claims:
  - id: KC-248
    statement: >
      During a trip the user can search and add a searched place as a stop of
      the running trip; the new stop goes through the same pre-flight, R4 and
      alarm-cap path as a long-press stop, its alarms are armed by the trip
      service, and a stop that does not reach the trip is reported, never
      silent (Law 1). The road line, Suggest order and the trip widget follow
      the new stop without extra requests.
    status: fact
    confidence: 80
    evidence_ids: [EVD-088]
    investigation: technical-architecture
    notes: >
      Covered by JVM and Compose tests and the green CI run; not yet seen on
      the owner's phone (QA-PLAN S1.1-S1.9). Open: DIV-018 (Codex entries and
      'Route' on the mid-trip place card), DIV-011.

---

## EVD-089

```yaml
id: EVD-089
type: repository
source: FOSSGIS e.V. "Nutzungsbedingungen OSM-Server des FOSSGIS e.V." (https://fossgis.de/arbeitsgruppen/osm-server/nutzungsbedingungen/, German and English versions, read 2026-12-14), routing.openstreetmap.de/about.html, the valhalla1.openstreetmap.de service itself, and maplibre-navigation-android tag 5.0.1 (maplibre-navigation-core models); slice N1 on m8/slice-1, commit 72c2723 (CI run 49287969715, every job green) and its evidence commit (KC references in code comments only); gateway 0.4.0 deployed on the VM as kairos-gateway:72c2723 and checked live over https://whisperingorion.duckdns.org on 2026-12-14
received: 2026-12-14
summary: >
  KC-198 settled. The FOSSGIS terms name both routing servers in their
  scope ("die Routingserver des FOSSGIS e.V. (routing.openstreetmap.de,
  valhalla1.openstreetmap.de)"), so Valhalla is under exactly the terms the
  gateway already follows for the OSRM demo: clear OSM attribution plus a
  link to https://www.openstreetmap.org/fixthemap; a valid User-Agent that
  identifies the application (a library's is not enough); a referrer where
  technically possible; at most two downloading connections (scripts one);
  for the routing servers "Maximum one request per second". Prohibited:
  commercial use where the services are a substantial part of an online
  offering, high-traffic websites, mass downloading. For apps, an operator
  e-mail must be easy to find on the app's website and store entries, and
  the service URLs should not be hardcoded in the app (Kairos calls only its
  own gateway, so they are not). FOSSGIS may stop the services or withdraw
  permission at any time; each service runs on one server, with no
  availability guarantee. No fee, key or sign-up. The Valhalla instance
  answers format=osrm with banner and voice instructions in English (one
  research request each for a walk, a two-stop drive, a NoSegment and a
  DistanceExceeded case, about 2 s apart, with the gateway's User-Agent).
  N1 built: POST /v1/route/guidance takes origin, 1-10 stops in order and
  foot, bike or car (rail and anything else 400 "there is no guidance on
  Rail"; unknown fields, query strings and bad points 400, never echoed).
  It answers {profile, provider, route, attribution, attributionUrl,
  fixTheMapUrl}; route is the SDK's DirectionsRoute (navigation-core 5.0.1
  field names): geometry as a precision-6 polyline, distance, duration,
  weight, weight_name, voiceLocale en-US, one leg per stop, each step with
  geometry, distance, duration, name, mode, maneuver (location [lon, lat],
  bearings, instruction, type and modifier from the SDK's enums, exit),
  voiceInstructions (distanceAlongGeometry, announcement, ssmlAnnouncement),
  bannerInstructions (primary text, components, type, modifier), weight,
  driving_side and intersections; absent fields are left out. Valhalla
  (costing pedestrian, bicycle or auto; every point a break; format osrm;
  banner and voice on; kilometres) is tried first and its text kept; the
  OSRM demo (steps=true, polyline6, overview full) is the fallback when
  Valhalla is unavailable, or first with KAIROS_GUIDANCE_PROVIDER=osrm, and
  the gateway writes its English: "Head south on X", "Turn left onto X",
  "At the end of the road, turn left onto X", roundabout exits by ordinal,
  "You have arrived at your stop/destination", voice at the step start, an
  advance prompt (100/200/500 m for foot/bike/car) and at the maneuver
  (30/50/120 m), banners naming the next road. Both answers are read
  leniently and re-built field by field, so provider extras never pass
  through and unknown types or modifiers are mapped to SDK values; a wrong
  leg count or a bad polyline is unavailable. NoRoute and NoSegment are 422
  no-route (no fallback); a 429 is 503 provider-busy and cools the gate.
  Valhalla and OSRM share one pacing gate at 1 request/s (the terms set the
  limit for the routing servers together). Caps: 4 a minute and 30 an hour
  per client (salted hash), with Retry-After. Answers are cached 10 minutes
  by coarsened (4-decimal) points per provider. Logs: method, path, status,
  duration. GuidanceTest (Ktor testApplication, MockEngine, recorded
  Valhalla and OSRM answers from Colaba through two stops; DIV-013) checks
  the SDK contract on both adapters, the server-side swap and the fallback,
  the caps over an hour, NoRoute, 429, the cache, strict bodies and the
  English; LogPrivacyTest drives guidance. Live (0.4.0): /health 0.4.0; a
  Churchgate-to-Oval-Maidan walk from Valhalla, 8 steps ("Walk south on
  Scarsdale Street.", "Turn right onto Maharshi Karve Road.", "You have
  arrived at your destination."); a Colaba drive through two stops, 2 legs,
  rotary "Enter Wellington Circus and take the 2nd exit onto Esplanade
  Avenue."; rail 400; a query string 400; /v1/search with Rail boost
  (boostApplied true), /v1/route and /v1/route/multi 200. A short-lived
  second container on 127.0.0.1:8788 with KAIROS_GUIDANCE_PROVIDER=osrm
  (removed after) served the same walk and drive from OSRM with the
  gateway's English ("Head south on Platform 1", "Enter the roundabout and
  take the third exit onto Shahid Bhagat Singh Marg", "In 500 meters, turn
  right onto Nathalal M. Parikh Road."). Requests at most one every 1.5 s;
  the container log holds method, path, status and duration only, with no
  decimal coordinate.
pipeline: repository
processed: true
claims:
  - id: KC-249
    statement: >
      KC-198 verified: FOSSGIS Valhalla (valhalla1.openstreetmap.de) is
      covered by the same FOSSGIS terms as the OSRM demo and may serve
      Kairos's turn-by-turn routes at zero cost, with OSM attribution and the
      fixthemap link, an identifying User-Agent, at most one request per
      second for the routing servers (held together), no mass downloading,
      and no hardcoded service URL in the app. Valhalla is the guidance
      provider; OSRM steps=true with gateway English is the fallback.
    status: fact
    confidence: 90
    evidence_ids: [EVD-089]
    investigation: technical-architecture
    notes: >
      Watch items for the owner (KC-199, Law 7): the terms forbid
      high-traffic use and commercial use where the services are a
      substantial part of an online offering, and FOSSGIS may withdraw
      permission at any time; Play-scale guidance with reroutes may outgrow
      them. Before a Play release with guidance, the store listing and the
      app's website must show an operator e-mail (the terms' rule for apps).
      The gateway sends no Referer: there is no origin page for a
      server-to-server call.
  - id: KC-250
    statement: >
      The deployed gateway answers POST /v1/route/guidance with one
      provider-neutral directions route in maplibre-navigation-android core
      5.0.1's DirectionsRoute schema (polyline6, maneuvers, banner and voice
      text in English), from Valhalla or, server-side, from OSRM with
      generated text, under per-client caps of 4 a minute and 30 an hour and
      the FOSSGIS 1 request/s pace. Guidance is display and voice only and
      reaches no alarm (Law 2); Rail gets none.
    status: fact
    confidence: 85
    evidence_ids: [EVD-089, EVD-059]
    investigation: technical-architecture
    notes: >
      For N2: RouteOptions is not in the answer (it would echo coordinates);
      the app builds it when it wants the SDK's default milestones
      (voice_instructions and banner_instructions true), or turns those
      milestones off and reads the instructions itself. Open: DIV-013
      (mocked providers). Not yet driven by the app (N2).

## EVD-090

```yaml
id: EVD-090
type: repository
source: maplibre-navigation-android tag 5.0.1 (navigation-core and its POM and module metadata, re-read 2026-12-15); slice N2 and the remaining part of T0 on m8/slice-1, commits b4044b1 and the ktlint and test fixes after it (CI run 49473931324, APK in the run artifacts)
received: 2026-12-15
summary: >
  KC-197 re-checked: navigation-core 5.0.1 (2026-10-19) is MIT, carries no
  telemetry or analytics code and no Google Play Services dependency; its only
  network string is a default api.mapbox.com constant that Kairos never
  reaches (the app calls only its own gateway). Permissions it declares are
  coarse and fine location and network state. The artifact cannot be built
  with the project's Kotlin 2.0.21 (metadata 2.4.0), so N2 uses an in-house
  engine (DIV-019). The CI allowlist now admits the org.maplibre.navigation
  group's navigation-core only; navigation-location-gms-android and
  navigation-ui-android stay forbidden, with a ten-case self-test.
pipeline: [ingest, extract, verify]
processed: 2026-12-15
claims:
  - id: KC-251
    statement: >
      MapLibre navigation-core 5.0.1 is MIT licensed, has no telemetry and no
      Google Play Services location dependency (KC-197 holds).
    status: verified
    confidence: high
    evidence_ids: [EVD-090]
    investigation: INV-ROUTING
    notes: >
      CI dependency check is green with navigation-core allowed and the gms
      and ui artifacts forbidden (tools/check_dependency_denylist.py, run 49473931324).
  - id: KC-252
    statement: >
      navigation-core 5.0.1 ships Kotlin metadata 2.4.0 and cannot be compiled
      against Kotlin 2.0.21, so guidance in the app uses an in-house engine
      behind GuidanceApi until the toolchain moves.
    status: verified
    confidence: high
    evidence_ids: [EVD-090]
    investigation: INV-ROUTING
    notes: >
      DIV-019. Engine, controller and gateway port are covered by JVM tests;
      the Law 2 equivalence test (app) shows guidance on or off gives identical
      effects and AlarmFired events; the Rail test shows zero network calls.
      The real-road run is pending the owner (QA-PLAN section 14).

---

## EVD-091

```yaml
id: EVD-091
type: conversation
source: Owner-proxy review (ADR-0001; PRM-REVIEW) of DIV-018 and DIV-019 on m8/slice-1 at 6e75cda, 2026-12-15; the N2 code and tests (GuidanceApi, GuidanceEngine, GuidanceSession, GuidanceController, RerouteGate, GatewayGuidancePort, GuidanceWiring, GuidanceUi, GuidanceLawTest, GuidanceRailTest); Maven Central maven-metadata.xml and the navigation-core-android POMs for every 5.0.x release, the GitHub releases list of maplibre/maplibre-navigation-android, and its 4.0.0 gradle/dependencies.gradle, read 2026-12-15
received: 2026-12-15
summary: >
  Option check for DIV-019. Maven Central holds navigation-core 5.0.0-pre0 to
  pre14, 5.0.0 and 5.0.1 only. Their POMs depend on kotlin-stdlib 2.1.0
  (pre0 2025-01-29 to pre10 2025-08-22), 2.2.20 (pre11), 2.2.21 (pre12,
  pre13), 2.3.21 (pre14, 2026-06-19), 2.4.10 (5.0.0, 2026-08-26) and 2.4.21
  (5.0.1, 2026-10-19). Kotlin 2.0.21 reads metadata one version ahead, so
  only pre0 to pre10 could compile, and those are superseded pre-releases
  with no fixes. 4.0.0 (2024-11-09, Kotlin 2.0.0, MapLibre 11.6.1) is on
  JitPack only, uses the older Java and AutoValue model, and its build
  declares play-services-location. Code review of N2: the engine is pure
  Kotlin in feature/routing/domain with no platform or location code;
  off-route is more than max(50 m, accuracy) on two fixes in a row, never on
  a fix worse than 100 m; arrival is 30 m from the leg's end; prompts are
  marked said when due, so a muted or alarm-silenced prompt is dropped, not
  delayed; the RerouteGate enforces 30 s, 30 an hour and Retry-After; every
  exception becomes "Guidance stopped" with Restart. 61 JVM tests in
  feature/routing plus GuidanceLawTest (identical effects and AlarmFired with
  guidance off, on, and failing five ways) and GuidanceRailTest (no network on
  Rail). Gaps found: guidance gets fixes only from MainActivity's in-use
  collector (5 s, foreground only), so it is silent with the screen off; the
  GUIDANCE cadence hint is not built; TTS requests no audio focus (ADR-0013
  point 8); the banner has no Compose semantics test. DIV-018: the mid-trip
  place card offers 'Add as stop N' and Close; the Codex does not exist.
pipeline: vision
processed: true
claims:
  - id: KC-253
    statement: >
      Owner proxy ruled on DIV-019 on 2026-12-15: option (a), the in-house
      guidance engine behind a sibling GuidanceApi, is ratified as ADR-0013
      v0.2.0, FEAT-TURN-BY-TURN v0.3.0 and DOM-ROUTING v1.3.0, all Frozen.
      Option (c) is rejected (no production navigation-core release compiles
      with Kotlin 2.0.21); option (b), a whole-toolchain upgrade, is deferred
      to its own slice, after which navigation-core is compared with the
      engine on real-road runs before any swap. navigation-core stays on the
      STD-CODE allowlist. The fix-source departure (in-use fixes from the
      activity) is not ratified: DIV-020 (open, due 2027-01-31) requires
      trip-scope fixes relayed by app/ with the GUIDANCE hint, transient
      ducking audio focus, and a banner semantics test. DIV-019 is
      spec-updated.
    status: fact
    confidence: 95
    evidence_ids: [EVD-091, EVD-090, EVD-089]
    investigation: technical-architecture
    notes: >
      No escalation needed: no spend, no Law change, no identity or store
      risk, and the choice is reversible behind GuidanceApi. For the owner's
      information: ADR-0013 v0.1.0 had rejected a custom engine as repeating
      KC-035's fragility; v0.2.0 accepts a small, tested one for want of a
      compatible SDK. The real-road run (QA-PLAN section 14) is the test of
      that bet.
  - id: KC-254
    statement: >
      Owner proxy ruled on DIV-018 on 2026-12-15: spec patch. FEAT-PLACE-SEARCH
      v1.2.2 (Frozen) says that during a trip the place card offers 'Add as
      stop N' and Close, not 'Route'; the trip's own road line (or
      guidance's) shows the route once the stop is added. 'Add as stop' from
      a Codex entry is unchanged in FEAT-ERRAND-TRIP §3 and its gap moves to
      DIV-011 (the Codex is not built). DIV-018 is spec-updated.
    status: fact
    confidence: 95
    evidence_ids: [EVD-091, EVD-088]
    investigation: recommendations
    notes: >
      Reason: one road line on the map during a trip, and no gateway request
      for a preview the trip line already gives.

---

## EVD-092

```yaml
id: EVD-092
type: repository
source: m8/slice-1 at 624c7ca, CI run 49482379577 (every job green: specs, secret scan, Android build with Android Lint and denylist, lint and boundaries with ktlint 1.5.0 and detekt, domain tests with Kover, emulator tests); the DIV-020 code (TripService.fixes, GuidanceFixFeed, SamplingHints, Cadence, FusedLocationSource, FocusedGuidanceVoice, LocateState.RECENTRE) and its tests
received: 2026-12-15
summary: >
  DIV-020 implemented. Guidance now gets trip-scope fixes from the trip service's own
  collection (a one-way, lossy SharedFlow tap emitted after the trip engine has handled each
  fix), relayed by app/ in a process-scope coroutine while a trip runs and guidance is on, with
  duplicates from the in-use relay dropped by timestamp. The GUIDANCE cadence hint (1 s, trip
  scope only, reverting at once) is applied to the one live location request. Voice takes
  transient ducking audio focus per prompt. The banner has a Compose semantics test. Three
  rounds of CI fixes on the way: ktlint class-signature (supertypes on their own lines),
  detekt LongParameterList and MatchingDeclarationName, Android Lint
  StateFlowValueCalledInComposition in the test, and a width-overflow flag that the 200% font
  check could not rely on (the text was whole on one line). The real-road run with a screen-off
  stretch (QA-PLAN 14.9, 14.10) is pending the owner.
pipeline: vision
processed: true
claims:
  - id: KC-255
    statement: >
      DIV-020 items 1 to 4 are built and green in CI at run 49482379577. The row stays open
      (due 2027-01-31): its close rule also needs the real-road run with a screen-off stretch
      and voice prompts (QA-PLAN 14.9) and the music and alarm check (14.10).
    status: fact
    confidence: 95
    evidence_ids: [EVD-092, EVD-091]
    investigation: technical-architecture
    notes: >
      Law 1, 2 and 3 are structural, not procedural: the tap is emitted after the alarm path
      and cannot suspend; guidance has no input into the trip; no new stream or permission; the
      hint is trip scope only and only denser. What CI cannot show: whether the fused provider
      really delivers about 1 s fixes with the screen off on the owner's phone, and how the
      phone's music app responds to ducking.

---

## EVD-093

```yaml
id: EVD-093
type: other
source: >
  Owner-proxy review (ADR-0001; PRM-REVIEW) of m8/slice-1 at 9d4db3b for the first Play
  release's compliance documents (docs/release/PRIVACY-POLICY.md, DATA-SAFETY.md,
  STORE-LISTING.md, PERMISSIONS-DECLARATIONS.md), 2026-12-15. Code read: the merged manifests
  (app, feature/trip/platform), TripService, Alerts, Watchdog and its boot path, Policies
  (pre-flight), DisclosureScreen v1.1.0, SettingsScreen, SettingsGraph (Links), SettingsPages
  (credits), CrashGuard, TripDatabase, BootRecordStore, TripSummaryStore, LockScreenStore,
  GatewayTransport, HttpsBootstrapFetcher, GatewayPlaces, PlaceSearch, GatewayRoutePort,
  GatewayGuidancePort, docs/pages/bootstrap.json, and the gateway (Server, Gateway, Providers,
  Guidance, Cache, Limits, Config, Upstream, Model, logback.xml). Deployment read on the VM:
  nginx vhost kairos-gateway, /etc/logrotate.d/nginx, the kairos-gateway container's log
  driver, the instance metadata region (/health answered 0.4.0). Web sources read with a fetch
  tool (model-extracted digests, so claims from them are capped at 90): Play Console Help
  13392821 (FGS and full-screen intent), 16965181 (April 2026 policy preview), 9799150
  (location permissions), 10144311 (User Data), 10787469 (Data safety; change log last dated
  2023-12-05); Google's Play services data-disclosure page
  (developers.google.com/android/guides/play-data-disclosure); source.android.com
  fsi-limits; openfreemap.org/privacy (updated 2026-12-11); routing.openstreetmap.de/about.html;
  FOSSGIS terms as recorded in EVD-089. Play pages carry no last-updated date.
received: 2026-12-15
summary: >
  The four release documents were drafted from the code, not from the specs, and every claim
  was checked. Law checks: Law 3 holds (background location removed in the manifest; the FGS
  is user-started and ends with the trip); Law 5 holds in the gateway (coarsening before cache
  and provider, location-free logs, nginx access_log off) with one log gap (KC-258); Law 7
  holds (no paid service; FOSSGIS fair-use watch kept, KC-249); Law 8 holds (no ads, analytics
  or crash SDK; crash reports stay local); Law 9 is met for the alarm only (offline packs and
  saved places are not built, so the listing claims neither); Law 14 claimed only for the core
  alarm flows. STD-COMPLIANCE rule 3 and rule 4 items for accounts, Play Integrity, ACRA
  uploads, LocationFix and tombstones are not applicable: none is in this build (DIV-012),
  and the policy states facts only. Draft only: nothing is published and the Pages workflow is
  unchanged.
pipeline: vision
processed: true
claims:
  - id: KC-256
    statement: >
      Data safety answers for the first release: precise and approximate location collected
      and shared (FOSSGIS routing, komoot Photon), not ephemeral (answers cached up to 10
      minutes keyed by rounded points), optional, app functionality only; in-app search
      history collected and shared with Photon, not ephemeral, optional; nothing else
      collected (no account, no device IDs, crash reports local-only); all traffic HTTPS; no
      account creation; deletion: nothing user-linked is held server-side, on-device data is
      removed by clearing storage or uninstalling.
    status: fact
    confidence: 85
    evidence_ids: [EVD-093, EVD-083]
    investigation: hidden-business-rules
    notes: >
      Conservative readings, chosen by the proxy under Play's published definitions: the
      service-provider and anonymous-data sharing exemptions are not claimed, and the search
      bias (2 decimals, about 1.2 km^2) counts as precise under Play's 3 km^2 line. The owner
      may revisit "not ephemeral" only by changing the gateway cache first.
  - id: KC-257
    statement: >
      Play's April 2026 policy preview removes geofencing as an approved foreground-service
      use case, effective 2027-01-27, and lists only user-initiated location sharing and
      navigation for the location type. Kairos declares its trip FGS as Navigation; the
      arrival alarm risks being read as geofencing.
    status: fact
    confidence: 85
    evidence_ids: [EVD-093]
    investigation: hidden-business-rules
    notes: >
      Escalated to the owner (store-policy risk). The Geofence API cannot meet Law 1, so a
      forced move would be a product decision, not a code change. Re-read 16965181 before
      submission and again before 2027-01-27.
  - id: KC-258
    statement: >
      Deployed logging: the gateway's own log has method, known path, status and duration
      only, and nginx keeps no access log for the API vhost; but nginx limit_req rejections
      are written to /var/log/nginx/error.log with the client IP, time and request line
      (no coordinates; bodies are never logged), rotated daily and kept 14 rotations; the
      gateway container's json-file log has no size or age limit (it holds no IP or
      coordinates). The privacy policy discloses the error-log IP retention.
    status: fact
    confidence: 95
    evidence_ids: [EVD-093]
    investigation: technical-architecture
    superseded_by: KC-262
    notes: >
      Owner options: keep and disclose (as drafted), or set limit_req_log_level and the
      vhost error_log so rejections are not logged with IPs, and add max-size to the
      container's log options. Either is a server change for the owner, not made here.
  - id: KC-259
    statement: >
      Gaps between the code and what a release policy can say: (1) Links.PRIVACY_POLICY in
      settings/SettingsGraph.kt points to the repository, not a policy; (2) ended trips are
      deactivated, never deleted, so past stops, notes and checklists stay on the device
      until storage is cleared, and local erasure (FEAT-LOCAL-ERASURE, Law 6) is not built;
      (3) the v1.1.0 disclosure names parking and the exploration map, which are not built;
      (4) the reverse-geocoding cache is 60 minutes, not 10 (unused by the app); (5) Settings
      › About credits lack Photon and FOSSGIS (they show beside their results).
    status: fact
    confidence: 95
    evidence_ids: [EVD-093]
    investigation: technical-debt
    notes: >
      (1) blocks release (Play needs a live policy URL that the app links). (2) is disclosed
      truthfully in the drafted policy; an in-app "delete trip history" is the owner's call.
      (3) recommended: a FEAT-LOCATION-CONSENT patch removing the two rows for the release.
  - id: KC-260
    statement: >
      Full-screen intent: Kairos files the Play declaration as an alarm app (its core
      function is a user-set arrival alarm that must wake a locked phone); if Play does not
      auto-grant, the code already degrades gracefully (max-priority alarm-channel
      notification, pre-flight warning, deep link to the setting). Exact alarms are not used
      (the watchdog is setAndAllowWhileIdle), so no exact-alarm declaration applies.
    status: fact
    confidence: 85
    evidence_ids: [EVD-093]
    investigation: hidden-business-rules
    notes: >
      Escalated as a store-policy risk; the listing name "Kairos: Arrival Alarm & Maps"
      supports the claim and is the owner's decision (ADR-0001 rule 4).
  - id: KC-261
    statement: >
      Escalated to the owner, not decided by the proxy: the developer name, address and
      contact e-mail on the listing and the policy ({{OPERATOR_EMAIL}} filled at release, also
      required by the FOSSGIS terms on the listing and the app's website, KC-249); the app
      name and all listing copy; where the policy is hosted; FOSSGIS high-traffic and
      commercial-use limits as a watch item (KC-199, KC-249); and the two Play risks
      (KC-257, KC-260).
    status: fact
    confidence: 100
    evidence_ids: [EVD-093, EVD-089]
    investigation: recommendations
```

## EVD-094

```yaml
id: EVD-094
type: other
source: >
  Release preparation part C on m8/slice-1 (PRM-FEATURE), 2026-12-15, at the owner's decisions
  of the same day (listing name; server logs; local erasure before release; privacy page
  prepared, not published). Read: the owner's decisions as relayed by the lead, who changed the
  server (the Kairos nginx site no longer writes an error log; the gateway container runs with
  `--log-opt max-size=10m --log-opt max-file=3`); FEAT-LOCAL-ERASURE v1.0.1, CONST-CORE Law 6,
  ADR-0006, STD-DATABASE rule 7, STD-TESTING rule 4; the code of the trip, location, map and app
  modules named in DIV-021 and DIV-022. The server change itself was not re-read here: it is the
  lead's statement (the proxy checked the deployment in EVD-093 before the change).
received: 2026-12-15
summary: >
  The four release documents were updated to the owner's decisions, local erasure was built
  (DIV-022), the disclosure no longer names parking and the exploration map (DIV-021), About
  credits Photon and FOSSGIS, the in-app privacy link points at the future Pages URL, and the
  policy page is generated and held back behind a release switch. CI run 49496767511 green (all gating jobs; API 34 emulator runs ErasureSemanticsTest and TripErasureTest; the API 35/36 legs, informational under part A, fail only in the existing lock-screen alarm tests).
pipeline: vision
processed: true
claims:
  - id: KC-262
    statement: >
      Server logging after the owner's change of 2026-12-15: the Kairos nginx site writes no
      access log and no error log, so no client IP is recorded on rate-limit rejections or TLS
      errors; the gateway container's json-file log is capped at 3 files of 10 MB (about 30 MB)
      and holds no IP, position or search text. The privacy policy and the Data safety answers say
      so, and every documented `docker run` for the gateway carries the two log options (the only
      one in the repository is the CI image smoke test).
    status: fact
    confidence: 90
    evidence_ids: [EVD-094, EVD-093]
    investigation: technical-architecture
    notes: >
      Supersedes KC-258 (which found the error-log IP retention and the unbounded container log).
      Confidence 90: the change is the lead's statement; the proxy has not re-read the VM. Law 5
      holds on every log the deployment keeps.
  - id: KC-263
    statement: >
      Local erasure (Law 6; FEAT-LOCAL-ERASURE) is built as DIV-022 records: Settings › Privacy has
      "Delete trip history" and "Erase all data", each behind a confirmation, with TalkBack
      labels, 48 dp targets and a scrollable dialog for 200% font. The request is persisted
      before any deletion, each part (trip.db history, trip summary, device-protected
      TripBootRecord, the DataStores, ConsentRecord, the crash report, the map tile cache, app
      caches) confirms itself, a crash resumes on the next start after unlock, a re-run is a
      no-op, and "complete" is shown only when every part confirmed. Both actions are refused
      while a trip is running, armed, or waiting to resume, before anything is written (Law 1).
    status: fact
    confidence: 90
    evidence_ids: [EVD-094]
    investigation: technical-debt
    notes: >
      Tested by LocalErasureTest (JVM), ErasureSemanticsTest (Compose) and TripErasureTest
      (emulator); the CI run is in the summary. Not yet run on a real device. Free pages of
      trip.db are compacted best effort (WAL checkpoint, VACUUM). MapLibre's cache clearing is
      asynchronous and a map open at the time can refill it. Android's location permission is not
      revoked (the app cannot), and the policy says so.
  - id: KC-264
    statement: >
      F3, F4 and KC-259 items 1, 3 and 5 are closed in code: the disclosure no longer names
      parking or the exploration map (DIV-021, DisclosureVersion stays 2); Links.PRIVACY_POLICY is
      https://vedantjoshi23.github.io/kairos/privacy/, a 404 until the page is published at
      release; Settings › About credits Photon (komoot) and the FOSSGIS OSRM and Valhalla
      servers. The policy page docs/pages/privacy/index.html is generated from the policy and
      checked for drift in CI, and is not published: the Pages workflow stages only bootstrap.json
      unless the release switch (PUBLISH_PRIVACY_PAGE or the manual input) is on, in which case
      the placeholders come from Actions variables and the job fails if any {{...}} is left.
    status: fact
    confidence: 95
    evidence_ids: [EVD-094, EVD-093]
    investigation: technical-debt
    notes: >
      The store name "Kairos: Arrival Alarm & Maps" is decided (listing only; the launcher label
      stays Kairos). The owner still has to set the three KAIROS_* variables and the switch at
      release, choose the URL's final home if it moves, and enter the policy URL in Play Console.
```

---

## EVD-095

```yaml
id: EVD-095
type: repository
source: >
  Release preparation part A on m8/slice-1 (PRM-FEATURE), 2026-12-15. CI runs 49489357289,
  49490947895 and 49494829507 (jobs Android build, Lint and boundaries, Release build all green;
  the emulator jobs' failures there are the unrelated local-erasure tests landing in parallel and
  the API 35/36 findings below). Play Console Help, "Target API level requirements for Google Play
  apps" (https://support.google.com/googleplay/android-developer/answer/11926878), read on
  2026-12-15 with a fetch tool that returns a model-extracted digest of the page, so claims from it
  are capped at 90; a web search the same day agreed with it.
received: 2026-12-15
summary: >
  Play requires Android 16 (API 36) for new apps and for app updates of phones and tablets from
  2026-08-31 (a developer could request an extension to 2026-11-01; Wear OS and Automotive need
  API 35). The app is raised to compileSdk and targetSdk 36 (all modules; AGP 8.7.3 with
  android.suppressUnsupportedCompileSdk=36) and versionName 1.0.0. The behaviour changes for apps
  targeting 36 were read against the code: predictive back is default but every back handler is an
  androidx BackHandler or OnBackPressedDispatcher use (no onBackPressed override, no KEYCODE_BACK);
  the edge-to-edge opt-out is removed but the app already calls enableEdgeToEdge (target 35
  enforced it) and sets no opt-out attribute; orientation and resizability restrictions are
  ignored on large screens and the manifest sets none; the foreground service stays type
  location with FOREGROUND_SERVICE_LOCATION; the full-screen intent and POST_NOTIFICATIONS flows
  are unchanged at 36; the only alarm scheduling is the watchdog's setAndAllowWhileIdle (no exact-alarm permission), and there is no JobScheduler, WorkManager or ordered-broadcast use.
  The release variant builds with R8 and resource shrinking (rules in android/app/proguard-rules.pro
  for kotlinx.serialization, Room, DataStore protobuf, MapLibre and Gson; Hilt and Compose need
  none) and the minified build installs, launches and stays up on an API 34 emulator with no
  crash or R8 reflection failure in the app's logcat. The AAB is built unsigned when no upload key
  is configured (checked with jarsigner in CI); the native libraries pass Play's 16 KB page-size
  check. Macrobenchmark cold start (time to initial display, 8 runs, minified release, API 34
  x86_64 emulator on a shared runner): median 1108 ms, range 985 to 1607 ms in the first run
  and median 987 ms, range 658 to 1188 ms in the second; the gate is 5000 ms because emulator
  timings are not device timings (STD-PERFORMANCE Enforcement). The matrix of emulator jobs now
  has API 35 and 36 legs. Finding: on the API 36 emulator image six trip/platform tests fail
  (the no-service interrupted alert starts no sound or vibration, three lock-screen presentation
  tests, one Compose test), identically with the test APK's targetSdk 35 and 36 (an experiment
  branch, since deleted); on API 35 only the Compose test
  AlarmScreenSemanticsTest.theInterruptedAlertBeforeUnlockListsTheStopLabels fails; on API 34
  all pass. The service ring (ForegroundAlarmTest, AlarmRingTest, ErrandAlarmScreenTest) passes on
  34, 35 and 36. The 35 and 36 legs are informational until the cause is known.
pipeline: technical-architecture
processed: true
claims:
  - id: KC-265
    statement: >
      Google Play requires targetSdk 36 (Android 16) for new apps and updates from 2026-08-31;
      TD14 is repaid for the 2026 cycle (the next deadline is expected around 2027-08-31 for
      API 37 and is a recurring task).
    status: fact
    confidence: 90
    evidence_ids: [EVD-095]
    investigation: technical-debt
    notes: >
      Source is a fetch-tool digest of the Play Console Help page, so capped at 90. The
      expectation for 2027 is an inference from the yearly cadence, not read from the page.
  - id: KC-266
    statement: >
      The minified release build starts and stays up on an API 34 emulator, its native libraries
      are 16 KB aligned, its AAB is unsigned without the upload key, and cold start to first frame
      on the CI emulator is about 1.0 to 1.1 s median (a relative number, not a device number).
    status: fact
    confidence: 95
    evidence_ids: [EVD-095]
    investigation: technical-architecture
    notes: >
      CI cannot prove R8 on every screen: the launched app shows the first screen only, so the
      lead walks QA-PLAN sections 0 to 8 on the debug-signed release build on a real device
      (RELEASE-CHECKLIST section 2). Device cold start against the 2.0 s target is also a device
      run.
  - id: KC-267
    statement: >
      On the API 36 emulator image the trip/platform no-service interrupted-alert tests (sound,
      vibration, lock screen) fail at test targetSdk 35 and 36 alike while they pass on API 34 and
      the service-ring tests pass on 34, 35 and 36, so the cause is the OS image (or an Android 16
      behaviour independent of targetSdk), not the targetSdk bump.
    status: inference
    confidence: 70
    evidence_ids: [EVD-095]
    investigation: technical-architecture
    notes: >
      Not yet a Law 1 verdict. The API 36 logcat shows "AudioHardening background playback would
      be muted" for the test process; whether the real no-service alert (a notification posted by
      the boot or watchdog receiver, played by the system) is affected on a phone is untested.
      RELEASE-CHECKLIST section 2 asks the lead for QA-PLAN section 8 on an Android 16 device
      before release.
```

---

---

## EVD-096

```yaml
id: EVD-096
type: conversation
source: >
  Owner-proxy review (ADR-0001; PRM-REVIEW) of DIV-021, DIV-022 and DIV-023 on m8/slice-1 at
  d991a87, 2026-12-15. Read: CONST-CORE Laws 1, 5, 6, 13 and 14; FEAT-LOCATION-CONSENT v1.1.0;
  FEAT-LOCAL-ERASURE v1.0.1; STD-TESTING rules 2 and 4; Oriveda ADR-0007 rule 3; KC-092, KC-242,
  KC-259, KC-263, KC-267; docs/release (PERMISSIONS-DECLARATIONS, PRIVACY-POLICY, DATA-SAFETY,
  RELEASE-CHECKLIST) and QA-PLAN sections 8, 14 and 15. Code: DisclosureScreen.kt,
  LocationPorts.kt (DisclosureVersion), ConsentStore.kt, CollectionPolicy.kt; LocalErasure.kt,
  AndroidErasure.kt, FilePendingErasure.kt, ErasureSettings.kt, KairosApplication.kt,
  TripLocalData.kt, TripErasure.kt, LockScreenStore.kt, MapCaches.kt, MapSettings.kt,
  Bootstrap.kt, CrashGuard.kt, the app manifest, LocalErasureTest; Alerts.kt (Channels,
  Vibration, AlarmSound, InterruptedNotifier), the AlarmActivity manifest entry,
  DndAndLockScreenTest, InterruptedAlertTest, SafetyDevice, and the CI emulator matrix. No
  Gradle run, no device, and no web read: the Android platform behaviours named below
  (device-to-device transfer, notification cooldown, AudioHardening) are the proxy's knowledge,
  so the claims that rest on them are marked for verification.
received: 2026-12-15
summary: >
  Rulings on the three open release-preparation divergences. DIV-021 is approved as
  FEAT-LOCATION-CONSENT v1.2.0 with DisclosureVersion.CURRENT kept at 2. DIV-022 is approved as
  FEAT-LOCAL-ERASURE v1.1.0, with code follow-ups opened as DIV-024 (items 1 to 3 block release).
  For DIV-023 the interim is accepted for release gating only: investigation slice D1 comes
  before any new feature slice, QA-PLAN 15.2 is corrected (it used Force stop, which cannot
  raise the alert), and the exit rule is tightened.
pipeline: vision
processed: true
claims:
  - id: KC-268
    statement: >
      Owner proxy ruled on DIV-021 on 2026-12-15: the disclosure without the Parking and
      Exploration map lines is approved, and DisclosureVersion.CURRENT stays 2. It is written
      as FEAT-LOCATION-CONSENT v1.2.0 (Frozen), a normal revision because it rewrites an
      acceptance criterion: the disclosure names every built location feature and no other.
      It also adds a rule: a feature that adds a purpose adds its line and a new
      DisclosureVersion in the same change, and its gate requires a consent of at least that
      version; earlier consents, including v1, which named parking, never cover it.
      FEAT-LOCATION-CONSENT §9's KC-092 review is met for v1.2.0.
    status: fact
    confidence: 95
    evidence_ids: [EVD-096, EVD-093, EVD-019, EVD-083]
    investigation: recommendations
    notes: >
      Why no bump: versions follow purposes (v1.1.0 §3). Narrowing adds none. The app is
      unreleased, so no public v2 record was made with the wider text. Play's
      prominent-disclosure rules want an accurate description of the collection and its use,
      and naming unbuilt features would itself be inaccurate. Not escalated: no Law changes,
      the listing copy is unchanged, and the policy risk goes down. Follow-up: DIV-024 item 6
      (the DisclosureVersion KDoc says the opposite of the new rule).
  - id: KC-269
    statement: >
      Owner proxy ruled on DIV-022 on 2026-12-15: local erasure as built is approved as
      FEAT-LOCAL-ERASURE v1.1.0 (Frozen). It adds §10, the release build before slices 2 and 4
      (orchestrator in app/, request in no-backup storage, the parts that exist, the two
      Settings actions); the running-trip rule in §7; and three no-residue rules in §3 (secure
      deletion with a checked WAL checkpoint; exclusion from cloud backup and device-to-device
      transfer; a device check that no user file remains). §9 adds an instrumented test of the
      device wiring. Law 1 holds by construction: erasure is blocked before anything is written,
      and every delete keeps the armed trip's rows and boot record. Every on-device store found
      in the code is covered by a part. DIV-024 tracks the code: items 1 to 3 (secure_delete and
      checkpoint, dataExtractionRules, AppErasureTest) block release; items 4 to 6 (a testable
      after-unlock resume, a retry when the trip ends, the DisclosureVersion KDoc) are due
      2027-01-15.
    status: fact
    confidence: 90
    evidence_ids: [EVD-096, EVD-094]
    investigation: technical-debt
    notes: >
      Confidence 90: the store list comes from a code search, not a device listing.
      RELEASE-CHECKLIST section 6 adds that listing as a device check. The device-to-device
      finding rests on Android 12's documented behaviour change (allowBackup="false" no longer
      stops device-to-device transfer for apps targeting 31 or later) as the proxy knows it;
      the implementer confirms it against the current Android documentation while doing item 2.
      The MapLibre clear and the cache-directory confirmation become device checks, not
      blockers.
  - id: KC-270
    statement: >
      Owner proxy ruled on DIV-023 on 2026-12-15. Informational API 35 and 36 legs plus
      release-blocking QA-PLAN section 15 device checks are acceptable for release gating,
      because API 34 still gates every STD-TESTING rule 2 test. They are not enough to resume
      feature work. Investigation slice D1, time-boxed to one slice, is the next code slice
      before any new feature slice. It tests three hypotheses: H1, cross-test notification
      cooldown silencing the four no-service failures (sound and vibration fail together);
      H2, AudioHardening, judged a likely red herring; H3, a harness cause for the lock-screen
      alarm screen (the full-screen-intent appop grant, or the display state after
      KEYCODE_SLEEP). QA-PLAN 15.2 killed the app with Force stop, which can never raise the
      alert, and now uses a restart or the 8.3 method. The exit rule closes the row code-fixed
      either when the tests are green, or when a KC at confidence 85 or higher names the cause
      from an experiment that flips the result, the image-only skip cites that KC, and section 15
      passes on an Android 16 phone. "accepted" is not a log status.
    status: fact
    confidence: 90
    evidence_ids: [EVD-096, EVD-095]
    investigation: technical-architecture
    notes: >
      The hypotheses are inferences from the test code and the failure pattern, not observed
      causes. The cooldown setting's key and its default on the API 36 image are to be verified.
      If H2 turns out real (the system mutes the notification sound of a background uid), the
      R25 path fails silently on Android 16: a Law 1 defect to escalate to the owner at once.
```

---

## EVD-097

```yaml
id: EVD-097
type: documentation
source: >
  Android developer documentation, "Auto Backup for Apps"
  (https://developer.android.com/identity/data/autobackup), read 2026-12-15, sections "Enable and
  disable backup" and "Control backup on Android 12 or higher"; and CI run 49520081366 on
  m8/slice-1 at 8421f8c (commit e07ba79 failed to compile; 8421f8c fixed it).
received: 2026-12-15
summary: >
  DIV-024 implementation evidence: the device-to-device transfer behaviour confirmed against the
  current Android documentation, and the CI result of items 1 to 6.
pipeline: vision
processed: true
claims:
  - id: KC-271
    statement: >
      For apps targeting Android 12 (API 31) or later, android:allowBackup="false" disables
      cloud backup but, on devices from some manufacturers, does not disable device-to-device
      transfer. Data-extraction rules control both: a section with no rules (a missing
      <device-transfer>) leaves that mode fully enabled except no-backup and cache directories,
      and each of <cloud-backup> and <device-transfer> takes its own include and exclude rules.
      Kairos therefore declares android:dataExtractionRules with both sections excluding all nine
      domains (root, file, database, sharedpref, external, device_root, device_file,
      device_database, device_sharedpref), plus android:fullBackupContent="false" for API 30 and
      below, and keeps allowBackup="false". A CI check reads the merged release manifest and the
      rules file (tools/check_backup_manifest.py). The cross-platform-transfer section (Android 16
      QPR2, iOS only) is not declared and the check forbids it; with no such section the transfer
      has no rules to carry data.
    status: fact
    confidence: 92
    evidence_ids: [EVD-097, EVD-096]
    investigation: technical-debt
    notes: >
      Confirms the KC-269 finding. Not observed on a device: RELEASE-CHECKLIST section 6 keeps
      the device check. The documentation says no rules for cross-platform means that mode is
      not configured; the check makes sure no section can appear unreviewed.
  - id: KC-272
    statement: >
      DIV-024 items 1 to 6 are in CI and green on the gating jobs (run 49520081366): Android
      build (JVM tests including ErasureResumeTest), Lint and boundaries (ktlint, detekt, lint),
      the release build with the new merged-manifest backup check, and the API 34 emulator leg,
      which runs AppErasureTest (every part erased, Blocked with seeds intact for an active trip
      and for an armed boot record, a pending request finished by resumeWhenUnlocked) and
      TripErasureTest's marker test (an erased note's bytes are in neither trip.db nor
      trip.db-wal). The API 35 and 36 legs fail only in the DIV-023 tests plus the known
      location:data "0 tests" process-crash flake; they are informational.
    status: fact
    confidence: 88
    evidence_ids: [EVD-097]
    investigation: technical-debt
    notes: >
      Per-test pass lines are not printed for a green leg, so the passes rest on the API 34 job
      and its connectedDebugAndroidTest succeeding. The 35 and 36 failures were matched by name
      against DIV-023's list, not against a device. MAP_CACHE is not seeded (the tile cache needs
      the map engine); it stays a device check.
```

---

## EVD-098

```yaml
id: EVD-098
type: ci-run
source: >
  CI runs 49520081366 and 49521872858 (failing) and 49526043289 (scratch branch m8/c2-a at the
  C2 fix); job logs read with gh run view --log.
received: 2026-12-15
summary: >
  Slice C2: why :feature:location:data:connectedDebugAndroidTest crashed on API 35 and 36, and
  why four AlarmScreenSemanticsTest tests failed on API 35.
pipeline: vision
processed: true
claims:
  - id: KC-273
    statement: >
      The location:data "Process crashed" on API 35 and 36 was not a flake. The module declared
      no testInstrumentationRunner and no androidTest dependencies, so its test APK used the
      default android.test.InstrumentationTestRunner (run: "Starting 0 tests ... Instrumentation
      run failed due to Process crashed"). Every other module that runs instrumented tests sets
      androidx.test.runner.AndroidJUnitRunner. The module now sets it and declares the four
      androidTest dependencies; with that, API 35 passed (run 49526043289). The failure of
      run 49520081366 was seen on 35 and 36 only; API 34 tolerates the legacy runner.
    status: inference
    confidence: 80
    evidence_ids: [EVD-098]
    investigation: technical-debt
    notes: >
      The crash stack was not captured (0 tests, no logcat excerpt of the instrumentation
      process). The cause is inferred from the missing runner and the fix flipping the result on
      API 35 and, with the same test APK, API 36 (no location:data failure in run 49526043289).
  - id: KC-274
    statement: >
      The four AlarmScreenSemanticsTest failures on API 35 ("The component is not displayed")
      were assertIsDisplayed on a title that sits below the clock and the 200 dp ring in the
      scrolling content, outside the viewport once the host's safe-drawing insets shrink it. The
      content scrolls above the pinned actions and Dismiss and Snooze stay pinned, so this is
      not clipping. performScrollTo before assertIsDisplayed fixed all four on API 35 (run
      49526043289); API 36 shows none of them. The remaining API 36 failures in that run are
      DndAndLockScreenTest (3) and InterruptedAlertTest (2), owned by slice D1.
    status: fact
    confidence: 88
    evidence_ids: [EVD-098]
    investigation: technical-debt
    notes: >
      Whether a short phone should show the title without scrolling is a design question, not
      raised here; the 200 dp ring is unchanged.
```

---

## EVD-099

```yaml
id: EVD-099
type: ci-run
source: >
  Slice D1 (DIV-023), CI runs on scratch branch m8/d1-diag (deleted after): 49517962799,
  49519053600, 49521449931, 49523092949, 49524076054, 49525518575, 49526870127, 49527801027
  (API 36 emulator, image google/sdk_gphone64_x86_64 16 BE2A.250530.026.F3, diagnostic test
  classes logging dumpsys notification, audio, vibrator_manager, activity, power, window and
  trust); and run 49528785222 on m8/d1-fix at the fix, and 49531014079 and 49532258337 on m8/d1-fgs (the foreground-notification experiment, KC-279) (feature:trip:platform green on API 34,
  35 and 36; the one red task in that run is :app AlarmReadinessSemanticsTest, which also fails
  on API 34 and is not in this slice).
received: 2026-12-15
summary: >
  Slice D1: why the five tests failed on the API 36 emulator only, and the three hypotheses.
pipeline: vision
processed: true
claims:
  - id: KC-275
    statement: >
      The cause of all five API 36 failures is Android 16's forced notification grouping, not
      cooldown, not AudioHardening and not the harness's full-screen-intent grant. The image
      groups an app's posted notifications into a system group "Aggregate_AlertingSection" as
      soon as the app has two of them, and a notification that joins it gets no sound, no
      vibration and no full-screen intent. The test suite leaked one: AlarmRingTest.
      theStalePromptDoesNotRing posts the "still travelling?" prompt, and PhoneAlertAdapter.
      clearAll never cancels it (it is not in the ringing map). Every later test that posted a
      second notification from the package was silent. Flipping experiments: (1) alone, each
      of the five tests and each class passes (run 49517962799); AlarmRingTest followed by
      InterruptedAlertTest or DndAndLockScreenTest fails, the other class pairs pass (run
      49521449931); of AlarmRingTest's four tests only theStalePromptDoesNotRing leaves the
      state that silences the next alert (run 49524076054). (2) With one prompt posted, the
      interrupted alert is silent and its record's group key is the aggregate group; after
      cancelAll it sounds and vibrates (run 49526870127, S2 against S3). (3) An explicit
      setGroup, with or without GROUP_ALERT_ALL, does not escape the grouping and stays silent;
      cancelling the prompt first sounds (run 49527801027, V0 to V3). (4) The product fix, the
      R25 alert and the arrival alarm cancelling the other Kairos notifications first, turns
      the five tests green on API 36 with the leak untouched (run 49528785222).
    status: fact
    confidence: 92
    evidence_ids: [EVD-099, EVD-095, EVD-096]
    investigation: technical-debt
    notes: >
      The lock-screen test fails the same way: with the prompt posted the arrival alarm's
      notification is grouped and its full-screen intent does not launch AlarmActivity (the
      ring itself is a MediaPlayer and sounds). canUseFullScreenIntent() was true before and
      after the appops grant, so the grant was not the cause. The light-weight reading of how
      the system decides is AOSP's GroupHelper and the autogroup summary's group-alert
      behaviour; the exact rule was not read from source here.
  - id: KC-276
    statement: >
      H1, notification cooldown, is refuted. On the image Settings.System has no
      notification_cooldown_enabled, _all or _vibrate_unlocked key (all null) while the
      systemui flags polite_notifications and cross_app_polite_notifications are true; a second
      and a third alert posted within seconds of the first sounded and vibrated in a fresh
      process (run 49517962799), and setting the keys to 0 changed none of the failures in the
      full suite (run 49519053600, fullB against fullA). The cause is KC-275.
    status: fact
    confidence: 88
    evidence_ids: [EVD-099]
    investigation: technical-debt
    notes: >
      Whether cooldown exempts CATEGORY_ALARM or alarm-usage notifications on a phone was not
      researched, since the experiment shows cooldown was not what silenced these alerts.
  - id: KC-277
    statement: >
      H2, AudioHardening, is a red herring and the Law 1 stop condition did not trigger. The
      "background playback would be muted" lines appear in logcat for passing runs as well as
      failing ones (the single-test run of the service-ring lock-screen test passed with one),
      the notification sound is played by com.android.systemui (uid 10182 or 10183 requests
      USAGE_ALARM audio focus and its player is the one counted), not by the app's uid, and an
      alert posted from the instrumentation process, which is in the background, sounds and
      vibrates whenever it is the app's only notification (first raise, run 49517962799; S3,
      run 49526870127). Android 16 does not mute the R25 alert for a background app.
    status: fact
    confidence: 85
    evidence_ids: [EVD-099]
    investigation: technical-debt
    notes: >
      The test process is a stand-in for a killed app: the posting uid is the app's, no
      foreground service runs. A phone with the app really killed and a real receiver is the
      QA-PLAN 15.2 check.
  - id: KC-278
    statement: >
      A real Android 16 phone may be affected by KC-275 if it has forced grouping on, and then
      an R25 alert posted while another Kairos notification is posted (a stale-trip prompt, or
      an orphaned ring notification after the service died) rang silently, and an arrival
      alarm posted beside a stale prompt did not launch its alarm screen. The ring of a
      running service (MediaPlayer) is unaffected. The code now clears the other notifications
      first: the R25 alert clears every other non-foreground-service notification of the app,
      and an arrival alarm clears the prompt. Not covered: R25 posted while the trip service's
      own foreground notification exists (the watchdog firing with a hung but alive service),
      which the system will not let the app cancel; whether the system groups a
      foreground-service notification is not known, so QA-PLAN 15.2 adds that case.
    status: inference
    confidence: 70
    evidence_ids: [EVD-099]
    investigation: technical-architecture
    notes: >
      That the flag is on in real phones' Android 16 builds is not shown: only the API 36
      image was observed (systemui flags notification_avalanche_suppression and the polite
      ones true). Treated as real, since the cost of the fix is a cancel call and the failure
      is a silent alarm.
  - id: KC-288
    statement: >
      The trip service's foreground notification does not make Android 16 group the R25 alert or
      the arrival alarm, so neither loses sound, vibration or full-screen intent. With a
      foreground-service notification posted (a stub service, same channel, ongoing, silent
      and CATEGORY_SERVICE as TripService), on the API 36 image and on 34 and 35 as controls
      (run 49532258337): the R25 alert sounded and vibrated; an arrival alarm raised on the
      locked screen brought AlarmActivity to RESUMED; neither notification's group key was the
      system aggregate group. The foreground notification itself stays out of the aggregate
      group, and Notifications.clearOthers leaves it alone. No code change was needed;
      BesideForegroundNotificationTest pins both cases.
    status: fact
    confidence: 80
    evidence_ids: [EVD-099]
    investigation: technical-debt
    notes: >
      Confidence 80, not higher: the stub is type shortService because the real location type
      needs a granted location permission, and the notification has no "End trip" action. The
      system's grouping rule keys on the foreground-service flag, not the type or the actions,
      as far as the observed group keys show, but the real service was not run. The hung-but-alive
      service on a physical Android 16 phone stays in QA-PLAN 15.2. Not tested: two arrival
      alarms ringing beside the foreground notification (their ring is a MediaPlayer, and the
      first alarm's full-screen intent has already opened the screen that lists them all).
  - id: KC-289
    statement: >
      The first fix of KC-275 was racy and is corrected. Cancelling the other notifications and
      posting the R25 alert straight after left it silent in 3 of 15 tries on the API 36 image
      (stale prompt posted first, run 49535578464; the regression test failed once in run
      49533709144 and passed in 49528785222): the cancel is asynchronous and a post that
      overtakes it is still grouped with the notification being cancelled. Notifications.
      clearOthers now waits until the cancelled notifications are gone from the active list (at
      most 1.5 s) and then 200 ms more before the caller posts; 0 of 30 were silent with that
      (run 49536748309). The wait runs in the boot or watchdog receiver or the service, which
      can afford it; only when something had to be cancelled.
    status: fact
    confidence: 85
    evidence_ids: [EVD-099]
    investigation: technical-debt
    notes: >
      The 200 ms settle is empirical, not derived from the system's source; 30 of 30 is the
      evidence, not a proof. QA-PLAN 15.2's stale-prompt case repeats it on a phone.
```

---

## EVD-100

```yaml
id: EVD-100
type: ci-run
source: >
  CI run 49531316616 on m8/slice-1 (all gating jobs and the API 34, 35 and 36 emulator legs
  green) and earlier runs 49526883079, 49529136671, 49529926855; job logs read with gh.
received: 2026-12-15
summary: >
  UI increment 2: UX-15 to UX-20, P1-10 and the same-name station rows landed and were
  checked in CI. Two failures on the way were test or style faults, not product faults.
pipeline: vision
processed: true
claims:
  - id: KC-279
    statement: >
      UX-15 (Edit alarms), UX-17 to UX-20, P1-10 and the Rail same-name rows are in CI and green
      on every gating job in run 49531316616 (Android build with JVM tests, Lint and
      boundaries including detekt and ktlint, release build, and the API 34, 35 and 36
      emulators, which run EditAlarmsSemanticsTest, MapStatesSemanticsTest, RingLayerTest and
      AlarmReadinessSemanticsTest). Edit alarms is atomic in the session (TripSession.editAlarms
      refuses a list that would leave a stop unarmed or over three alarms, and changes
      nothing on a refusal), is rewritten whole in the trip database, and the app checks the
      trip status shows every alarm as sent (a dialog says so otherwise, Law 1).
    status: fact
    confidence: 85
    evidence_ids: [EVD-100]
    investigation: technical-debt
    notes: >
      Not seen on a device: QA-PLAN section 16 holds the device checks. The Rail locality
      rows need the gateway redeployed (the gateway change is in slice-1, not deployed).
      ACCESS_NETWORK_STATE was added for the offline pill (a normal permission, no prompt).
  - id: KC-280
    statement: >
      The AlarmReadinessSemanticsTest failure "expected NOTIFICATIONS but was PRECISION" on all
      three emulator legs was a test fault: the test composed ReadinessList straight into the
      root, where loose children are stacked on top of each other, so a click on the first Fix
      hit the last row's button. Wrapping the list in a Column, as Settings does, fixed it
      (run 49531316616). The readiness rows themselves were not at fault.
    status: inference
    confidence: 80
    evidence_ids: [EVD-100]
    investigation: technical-debt
    notes: >
      The stacking is inferred from the symptom and the fix flipping the result on all three
      API levels; the failing run's layout was not captured.
```

---

## EVD-101

```yaml
id: EVD-101
type: conversation
source: >
  Owner-proxy review (ADR-0001; PRM-REVIEW) of UI increment 2 on main at 62fdb79 (CI run
  49531316616: every job green, including the API 34, 35 and 36 emulator legs; checked with gh)
  and EVD-100, 2026-12-15. Commits e7fa857, 51aaa4f, 5f696e1, 68b9c0d, c469336, ff4270a,
  0b98f8d, d6a9ab1 and 62fdb79; slices D1 and C2 were read only for their interactions. Read:
  CONST-CORE; UX-BRIEF §1.8, §2.3, §3.2, §3.6, §3.9, §3.10 and §4 UX-13 to UX-20;
  FEAT-ARRIVAL-ALARM v1.2.0 §3; FEAT-ERRAND-TRIP §3; FEAT-ALARM-CUSTOMISATION §3;
  FEAT-LOCATION-CONSENT §3 and §7; DISC-USER-JOURNEYS J1 and J3; QA-PLAN §16. Code:
  TripSession.editAlarms, TripService (intent handling, persist, statusOf), TripStore.write,
  TripRecords.toStored, EditAlarmsSheet, AlarmEditCheck, ErrandFlow, LocationStates,
  OfflineIndicator, MapCircles, MapRings, GeoCircle, RadiusPreview, AlarmReadiness, AppActions
  (preflightInputOf, openPreflightFix), AppSplash, PlaceRows, the gateway's parsePhoton,
  Alerts.kt (AlarmSound, Notifications.clearOthers), LocationPorts (DisclosureVersion); and the
  tests AlarmEditTest, AlarmEditCheckTest, EditAlarmsSemanticsTest, MapStatesTest,
  MapStatesSemanticsTest, GeoCircleTest, RingLayerTest, AlarmReadinessTest,
  AlarmReadinessSemanticsTest and LayoutReworkTest. Also eleven screenshots taken on the owner's
  Nothing A142 (Android 16) running 62fdb79, with the owner's permission, by the lead. The images
  are not committed. None shows a location fix, and none holds personal data. The proxy did not
  drive the device.
received: 2026-12-15
summary: >
  Rulings on UI increment 2. UX-15 is approved with conditions. No edit path leaves a stop
  unarmed, but the failure signal must move into the trip service. UX-18, P1-10 and the
  same-name station rows are approved, with conditions for P1-10. UX-17, UX-19 and UX-20
  need changes. The screenshots show a 1-of-16 alarm volume passing readiness as "On", a
  declined disclosure with no location chip, and a radius preview hidden behind a full-height
  arm form at country zoom. Opens DIV-025, DIV-026 and DIV-027.
pipeline: vision
processed: true
claims:
  - id: KC-281
    statement: >
      Owner proxy ruled UX-15 (Edit alarms) approved with conditions on 2026-12-15. Law 1 holds
      for the alarm path. TripSession.editAlarms validates before it mutates: a missing stop, a
      done stop, a duplicate id, a radius out of range, an id that is neither an armed alarm of
      the stop nor new, or fewer than 1 or more than 3 active alarms each throw, and nothing
      changes. The service catches IllegalArgumentException, so a refused edit does not change
      the trip and raises no alert. Ringing, snoozed and dismissed alarms are kept as they are,
      and an unchanged alarm keeps its trigger mode. Edits run on the service's main thread with
      the fixes, so an edit cannot interleave with an evaluation. An alarm that rings between
      opening the sheet and saving makes its id non-armed, and the stop's edit is refused whole.
      Room writes delete-then-upsert in one transaction, so a crash during the write leaves the
      old alarms. If the process dies before the write, the boot record stays armed, R25 rings,
      and Resume restores the old alarms, so the stop is never unarmed. The edit path posts no
      notification, so D1's Notifications.clearOthers (PROMPT channel on an arrival, all others
      on R25) does not affect it. Remaining weaknesses: (a) the "Alarms not changed" check lives
      in the composition (ErrandUiState is held by remember), so an activity recreation or a
      process death within its 5 s window loses the dialog; the user is not told that a refused
      edit, such as a wider alarm they wanted, is not armed; (b) the check compares armed sets,
      so an alarm that rings within 5 s of a successful save shows a false "Alarms not changed";
      (c) each stop is a separate intent, so a multi-stop save can land partly while the dialog
      says nothing was saved; (d) the sheet's snapshot is not refreshed when the trip changes
      under it. These are required changes in DIV-025 (items 2 to 5). Distance-only editing is
      logged as DIV-025 item 1, not ratified as a spec change.
    status: fact
    confidence: 85
    evidence_ids: [EVD-101, EVD-100]
    investigation: technical-debt
    notes: >
      Code reading only; no Gradle run. Device checks QA-PLAN 16.1 to 16.3 are conditions.
  - id: KC-282
    statement: >
      Law 1 concern found on the owner's phone (UX-20 and pre-flight). The alarm stream's
      speaker volume was 1 of 16, and both readiness and pre-flight showed "Alarm volume: On".
      preflightInputOf tests only getStreamVolume(STREAM_ALARM) > 0, which matches
      FEAT-ARRIVAL-ALARM §3 ("alarm volume 0: degrade with a warning"). Nothing on the ring path
      raises the alarm stream: AlarmSound plays USAGE_ALARM at the stream's current volume. The
      repeating Law 14 vibration and the visual still fire, so the alarm is not silent, but at
      1/16 it can go unheard. This is a gap between the letter of a Frozen spec and Law 1, logged
      as DIV-026. The proxy pre-approves a FEAT-ARRIVAL-ALARM patch: pre-flight and readiness
      warn (degrade with a warning, never block) when the alarm volume is below a quarter of the
      stream maximum, as well as at 0. Raising the stream volume while an alarm rings is a
      product choice that overrides a device setting. It is an owner question, not built.
    status: fact
    confidence: 85
    evidence_ids: [EVD-101]
    investigation: hidden-business-rules
    notes: >
      The stream value is the lead's dumpsys reading; the "On" rows are in screenshots s03 and
      s11. A quarter is the proxy's pick; the implementer may round to whole steps.
  - id: KC-283
    statement: >
      Owner proxy ruled UX-17 (location states) changes required. After "Not now" on the
      disclosure (s10) no chip shows. When the OS permission is still granted, LocationStates.of
      returns OK, because it reads only the Android permission and precision, never the consent.
      The same commit changed the locate-me FAB's DENIED state from `declined` to the permission
      check, so the FAB no longer shows location_disabled after a decline. That is a regression
      against DISC-USER-JOURNEYS J1 step 3, UX-17 and UX-BRIEF §3.10 (DIV-027). The waiting and
      stale chips, and the approximate chip, are ratified as UX-BRIEF amendments.
      FEAT-LOCATION-CONSENT §3 says approximate-only is "detected and reported". The approximate
      chip must be dismissible ("Not now" until the access changes), so that a user who chose
      approximate is not nagged (UX-17's own story). The chips start no location request (Law 3).
      "Update" and "Enable" are user taps in the foreground, and the halo uses the fix already
      held.
    status: fact
    confidence: 85
    evidence_ids: [EVD-101]
    investigation: user-journeys
  - id: KC-284
    statement: >
      Owner proxy ruled UX-20 (alarm readiness) changes required, for two reasons: the volume
      threshold (KC-282, DIV-026), and consent. AlarmReadinessRows calls preflightInputOf with
      disclosed = true, so "Precise location: On" shows while Privacy says "Location consent: Not
      agreed" (s03, s11), and no trip can start. The location row must show the consent: "Not
      agreed. Alarms need location." with a Fix that opens the disclosure-then-permission flow.
      Otherwise the rows match the brief. They write nothing, every Fix is 48 dp and named, and
      the volume Fix now opens sound settings for the arm form too. Before, it fell through to
      the location request, so that change also fixes a latent bug.
    status: fact
    confidence: 85
    evidence_ids: [EVD-101]
    investigation: technical-debt
  - id: KC-285
    statement: >
      Owner proxy ruled UX-19 (radius preview) changes required. The geometry conforms: GeoCircle
      draws the true straight-line circle on the sphere with 72 points (Law 2). The circles are
      the app's own GeoJSON on their own source, so they never use the skin's boundary layer
      (Law 12). No position or radius reaches a toString or a log (Law 8). Dashed amber 2 dp, 70%
      on a form and 40% on a trip, with "1 · 10 km" labels, matches the brief. On the phone,
      though, the arm form opens at full height over the map (s07), dragging it down closes it
      back to the pin card (s08), and the camera stays at country zoom. So the user never sees a
      circle while choosing a distance, and the story's intent is not met. Required: while the
      arm or edit form is open, the camera fits the largest circle around its stop, re-fitting
      when a distance changes (moveCamera under Reduce motion), and the form opens at a height
      that leaves the circle visible (a partial sheet, or a peek with "Show on map"). KC-233 is
      respected: this is a one-shot camera move, not follow. The plan's stop editor and the
      mid-trip stop editor should report their radii too.
    status: fact
    confidence: 80
    evidence_ids: [EVD-101]
    investigation: user-journeys
  - id: KC-286
    statement: >
      Other increment-2 rulings, 2026-12-15:
      - UX-18 is approved. The pill follows the validated default network, shows at once and
        hides after 1 s, is a polite live region, and leaves the trip card alone.
        ACCESS_NETWORK_STATE is a normal permission. The proxy added it to
        PERMISSIONS-DECLARATIONS §0 in this change.
      - P1-10 is approved with conditions. The pin drop follows §1.8 and is skipped when motion is
        reduced. The halo draws from 8 m rather than the brief's 30 m; the proxy ratifies 8 m as a
        brief amendment. The splash reads Reduce motion from a DataStore collected after
        onCreate, so a fast style load can exit before the setting is read. Fix: keep the splash
        until the setting is read, within the 1 s cap.
      - The same-name station rows are approved (s05). The two rows that both read "Gaondevi
        Dongri, K/W Ward" differ by street, so they are told apart. Trimming the state and
        country that every same-name row shares is polish.
      - Picking a search result drops the pin, but the camera stays at country zoom (s06). This
        is required polish: a one-shot camera move to the pin, compatible with KC-233.
      - "Preview route" is present on the pin card (s06), and FEAT-ROUTE-PREVIEW stays Frozen.
        Nothing was dropped.
    status: fact
    confidence: 85
    evidence_ids: [EVD-101]
    investigation: technical-debt
  - id: KC-287
    statement: >
      The disclosure that re-appeared on the owner's phone after the update (s09) is not a
      DisclosureVersion bump. DisclosureVersion.CURRENT has been ROUTES (2) since slice R1, and
      KC-268 kept it at 2. The device's consent record was not in force (Settings: "Not agreed").
      Possible causes: "Erase all data" or "Withdraw" during the owner's checks, or a reinstall
      that cleared app data. If none of these happened, consent was lost across an update, which
      is a defect to investigate before release. The lead must establish which one applies
      (firstInstallTime from dumpsys package, and the owner's recollection).
    status: inference
    confidence: 70
    evidence_ids: [EVD-101]
    investigation: technical-debt
    notes: >
      No ADR-0001 rule requires escalation. Raising the alarm stream volume at ring time (KC-282)
      is offered to the owner as a product question.
```

---

## EVD-102

```yaml
id: EVD-102
type: code
source: >
  Implementation of the EVD-101 review fixes on branch m8/review2-fix, merged to slice-1
  2026-12-15: commits 80d48fc (DIV-026, FEAT-ARRIVAL-ALARM v1.2.1), 552ac9a (DIV-027), 95b32d0
  (DIV-025 items 2 to 4 and 6), ca039bb (erasure resume), 8df334c (UX-19), the item 5 commit,
  the polish commit and the lint and test fixes after them. CI run 49633987137 (every job green, including the API 34, 35 and 36 emulator legs) is the
  green run for the whole set. Two owner decisions of the same day were relayed by the lead.
claims:
  - id: KC-290
    statement: >
      The owner decided on 2026-12-15 that Kairos never changes the user's alarm volume. The
      proxy's optional idea of raising the alarm stream while an alarm rings is declined. The
      DIV-026 low-volume warning (pre-flight and Settings readiness, below a quarter of the
      maximum, naming the level, never blocking) is the whole response.
    status: fact
    confidence: 95
    evidence_ids: [EVD-102]
    investigation: user-journeys
  - id: KC-291
    statement: >
      The question in KC-287 is closed: consent was not lost across the update. The owner
      confirmed they used erase in Settings that afternoon, which explains the empty consent and
      trip history and the disclosure being shown again (s09). It is not a defect.
    status: fact
    confidence: 95
    evidence_ids: [EVD-102, EVD-101]
    investigation: technical-debt
  - id: KC-292
    statement: >
      Item 7 check. LocalErasure.resume() reads the pending request first and returns null when
      there is none, touching no part, whether or not a trip is armed; it is called at every
      start (after unlock) and every trip end, and writes no request itself. The only code that
      creates a request is LocalErasure.run, reached only from AppErasure.start, which only the
      confirmed "Erase" or "Delete" dialog in Settings calls. An unreadable request file reads
      as no request. No path erases without an explicit user request, so there is no Law 6
      defect. Tests: LocalErasureTest withNoPendingRequestResumeErasesNothingOnAnyStartOrTripEnd
      and anUnreadableOrAbsentRequestFileNeverCountsAsARequest.
    status: fact
    confidence: 90
    evidence_ids: [EVD-102]
    investigation: technical-debt
  - id: KC-293
    statement: >
      Fixes built, each with JVM or instrumented tests. DIV-026: PreflightInput carries the alarm
      volume and maximum; AlarmVolume.low is muted or level * 4 < max; the arm form and readiness
      name the level; Fix opens sound settings; boundaries 0, 1, 3, 4 of 16 tested. DIV-027:
      LocationStates.of takes consentInForce; ConsentApi.wasAsked (a record exists) keeps a
      withdrawn consent counted after a restart; readiness reads consent and its Fix sets
      DisclosureRequest and returns to the map, which shows the disclosure; the approximate chip
      has "Not now", stored in MapSettings. DIV-025 items 2 to 4: the service keeps
      lastAlarmEdit (request id, accepted, stop ids) in its status; one intent per save, applied
      by TripSession.editAlarms(changes) all or none; the app's armed-set comparison is gone; a
      refused save with the app out of sight posts "Alarm changes not saved" on the prompt
      channel (not while an alarm rings; a ringing alarm's clearOthers may clear it, as
      accepted in the ruling); Clear is called when the app shows the answer. Item 5: EditCarry
      reloads the sheet on a change of armed ids and keeps the user's distances; Edit alarms is
      hidden with nothing armed. Item 6: AlarmEditRequestTest (accepted, refused, malformed,
      database round trip). UX-19: the arm form, edit form and stop editors report circles;
      FitToFormCircles fits the largest circle once per change with the compact (half height,
      expandable) form's height reserved; a picked search result zooms to the pin once through
      Reveal(minZoom). Polish: the splash waits for Reduce motion; same-name rows drop the
      shared state and country.
    status: fact
    confidence: 85
    evidence_ids: [EVD-102]
    investigation: technical-debt
    notes: >
      Not seen on a device: QA-PLAN 16.1 to 16.4, 16.11 and 16.12 are the owner's checks. The
      half-height form and its camera reserve are untested on a phone, in landscape and at 200%
      font. Item 1 of DIV-025 (editing name, tone and vibration mid-trip) is not built and stays
      open, due 2027-03-31.
```

---

## Investigation Coverage (OV-000 exit criteria)

| Investigation | Best claims | Status |
| --- | --- | --- |
| `repo-structure` | KC-007, KC-008, KC-112–115 (fact) | **Frozen** as DISC-REPO-STRUCTURE v1.0.0 (KC-116). Q1 escalated. |
| `business-vision` | KC-002, KC-003, KC-056–059, KC-066–070, KC-076, KC-078, KC-103 (fact) | **Frozen** as DISC-BUSINESS-VISION v1.0.0 (KC-105). |
| `feature-inventory` | KC-071, KC-072, KC-074, KC-079, KC-083 (fact) | **Frozen** as DISC-FEATURE-INVENTORY v1.0.1 (KC-109, KC-119). |
| `user-journeys` | KC-061, KC-102 (fact), KC-062 (inference) | **Frozen** as DISC-USER-JOURNEYS v1.0.0 (KC-120). Designed, not observed (KC-062). |
| `data-model` | KC-073 (fact), KC-048, KC-049 (inference) | **Frozen** as DISC-DATA-MODEL v1.0.0 (KC-125). |
| `domain-discovery` | KC-050, KC-051 (inference) | **Frozen** as DISC-DOMAIN-DISCOVERY v1.0.0 (KC-127). |
| `technical-architecture` | KC-081, KC-085, KC-087–091, KC-104 (fact); KC-086, KC-099 (inference) | **Frozen** as DISC-TECHNICAL-ARCHITECTURE v1.0.0 (KC-129). |
| `hidden-business-rules` | KC-075, KC-080, KC-092, KC-093, KC-101 (fact); KC-095, KC-097 (inference) | **Frozen** as DISC-HIDDEN-BUSINESS-RULES v1.0.0 (KC-119). KC-117 escalated. |
| `technical-debt` | KC-035 (inference) | **Frozen** as DISC-TECHNICAL-DEBT v1.0.0 (KC-129). |
| `recommendations` | KC-106–108, KC-129, KC-130 (fact) | **Frozen** as DISC-RECOMMENDATIONS v1.0.0 (KC-129). **M1 complete.** |

## EVD-103

```yaml
id: EVD-103
type: decision
source: >
  Owner request of 2026-12-16 ("a user walkthrough for the first time users, to familiarize
  them with the app; like an animated tooltip, or decide and design it yourself"; then "plan it
  out, then develop it with the help of a lower model"), and the owner-proxy review of
  FEAT-GUIDED-TOUR v0.1.0 the same day.
claims:
  - id: KC-294
    statement: >
      The owner proxy approved FEAT-GUIDED-TOUR with edits 1 to 8 (step 5 copy, "N of M" count,
      slot ownership, tap consumption, reduced motion from LocalReducedMotion, the later demo
      button order, Settings-only re-entry, more edge cases), and it is Frozen at v1.0.0. An
      opt-in tour, started only from the welcome card or Settings, keeps DISC-USER-JOURNEYS J1,
      FEAT-LOCATION-CONSENT §3 and UX-14 intact, with no revision and no DIV entry. The owner's
      request is the ADR-0001 rule 6 go-ahead for this feature only; a sonnet subagent implements it.
    status: fact
    confidence: 90
    evidence_ids: [EVD-103]
    investigation: user-journeys
```

## EVD-104

```yaml
id: EVD-104
type: observation
source: >
  Store-screenshot QA of release build 1.0.0 (versionCode 213) on a Pixel_8 emulator (API 37), a
  7-inch tablet emulator (API 36) and a Nothing A142 (Android 17), reported 2026-12-16; the logic
  bugs (2, 3, 7, 8, 9 and the copy half of 13) fixed on m8/bugbash-logic. The route
  reproduction ran against the live gateway on localhost:8787 and the FOSSGIS OSRM demo with test
  coordinates only.
claims:
  - id: KC-295
    statement: >
      The arm form started the first alarm at a hidden 10 km while the trip distance was unknown
      (before the first fix) and never adopted the trip-scaled suggestion afterwards, against the
      mode's own band (Walk 0.2 to 1 km) and R22's "no hidden default". It now starts at the low
      end of the mode's band (0.2 km with no mode) and an untouched first alarm follows the
      suggestion once the distance is known; an edited one never changes.
    status: fact
    confidence: 95
    evidence_ids: [EVD-104]
    investigation: hidden-business-rules
  - id: KC-296
    statement: >
      Gateway "Suggest order" without a fixed last stop used OSRM trip with roundtrip=true, which
      optimises the closed loop; dropping the closing leg could leave a longer open path than the
      user's own order (test coordinates: suggested 9.27 km against 9.08 km as given and 7.76 km
      for the best order). The FOSSGIS routed-foot trip service does accept
      source=first&roundtrip=false&destination=any and returned a 6.62 km open path for the same
      pins. This revises KC-196, which said an open-ended trip needs roundtrip=true.
    status: fact
    confidence: 90
    evidence_ids: [EVD-104]
    investigation: technical-architecture
    notes: >
      A single reproduction on one demo server and one set of pins; the server's behaviour may
      change. The client guard does not rely on it.
  - id: KC-297
    statement: >
      Photon's location bias is too weak to put the user's region first (for "ISKCON" with a
      Mumbai bias, Toronto still ranked second); the opening map view is the country-wide default
      (22, 79), so the viewport centre is no bias until the user moves the map. The held fix is
      the fallback.
    status: fact
    confidence: 85
    evidence_ids: [EVD-104]
    investigation: technical-architecture
```

## EVD-105

```yaml
id: EVD-105
type: observation
source: >
  Store-screenshot QA of release 1.0.0 (versionCode 213) on a Pixel 8 emulator (API 37), a 7-inch tablet emulator
  (API 36) and a Nothing A142 phone, reported 2026-12-16, items 4, 5, 6, 10, 11, 12 and 13 (layout, insets, camera
  padding, styling). Fixed on branch m8/bugbash-layout.
claims:
  - id: KC-298
    statement: >
      A bottom sheet is its own window above the map, so it hid the "(c) OpenStreetMap" pill and MapLibre's "i" while part of
      the map was still visible (UX-BRIEF §3.2 Attribution: never leave it underneath a sheet). Each sheet's handle row now
      reports its top edge (SheetCover); the map lifts only the credit row above it, hiding the card, rail and chips that
      sat behind the sheet anyway. A sheet with under 44 dp of map above it (full height) lifts nothing.
    status: fact
    confidence: 80
    evidence_ids: [EVD-105]
    investigation: technical-architecture
  - id: KC-299
    statement: >
      The camera's top padding was a fixed 72 dp and a trip start fit was made before the trip card existed, so the
      guidance banner covered "You" and the trip card covered the destination pin. The top padding now follows the top bar
      including the banner, and a Fit with settle=true re-fits for 5 s as the top bar or bottom slot changes size.
    status: fact
    confidence: 80
    evidence_ids: [EVD-105]
    investigation: technical-architecture
  - id: KC-300
    statement: >
      Status-bar legibility: a scrim in the skin's land tone (white 72% or black 55%, fading out) sits behind the status bar,
      and a form sheet over the clear map sets its status-bar icons from the map, not the app theme (the tablet's white icons
      on a light map came from the sheet window following a dark theme).
    status: fact
    confidence: 75
    evidence_ids: [EVD-105]
    investigation: technical-architecture
  - id: KC-301
    statement: >
      Portrait bottom sheets and the home bottom slot share a 560 dp cap, centred (landscape stays 480 dp). The expand/show-map
      button moved into the handle row, which removes the row that floated above a gap. The errand plan opens half-height
      (partially expanded) and a drag down from there closes it, as every other sheet does.
    status: fact
    confidence: 80
    evidence_ids: [EVD-105]
    investigation: technical-architecture
  - id: KC-302
    statement: >
      The "water 2" label came from OpenMapTiles water_name features whose raw OSM name is a placeholder. All four skins now
      filter water_name labels whose name starts with "water " (expression slice), and tools/lint_skins.py requires it.
      The source name is inferred from the symptom: no on-device check of the tiles was possible from the build VM.
    status: assumption
    confidence: 60
    evidence_ids: [EVD-105]
    investigation: technical-architecture
```

## EVD-106

```yaml
id: EVD-106
type: decision
source: >
  Owner-proxy review (ADR-0001) of the release 1.0.0 bug-bash fixes on m8/bugbash (the logic
  and layout branches merged), 2026-12-16: DIV-028 and DIV-029, the diffs from a9e616a, the
  Frozen specs they touch, and one check of the FOSSGIS OSRM trip service with test
  coordinates in Berlin (no user data).
claims:
  - id: KC-303
    statement: >
      The FOSSGIS OSRM trip service at routing.openstreetmap.de answers
      source=first&roundtrip=false&destination=any with code Ok and an open path (three legs
      for four points) on all three profiles the gateway uses: routed-car, routed-bike and
      routed-foot. KC-296's single foot reproduction holds for car and bike too.
    status: fact
    confidence: 85
    evidence_ids: [EVD-106, EVD-104]
    investigation: technical-architecture
    notes: >
      One check per profile on one day. If the server later answers NotImplemented, the
      gateway returns 503 and the client falls back to the straight-line order (DOM-ROUTING
      Invariant 2); STD-OBSERVABILITY's provider error metric would show it.
  - id: KC-304
    statement: >
      DIV-028 ruled. Ratified with Frozen patches ADR-0012 v0.2.0, ADR-0011 v0.1.1,
      FEAT-ARRIVAL-ALARM v1.2.2, FEAT-ERRAND-TRIP v0.3.0, FEAT-ROUTE-PREVIEW v1.3.0,
      FEAT-PLACE-SEARCH v1.3.0 and FEAT-PROVIDER-GATEWAY v1.3.0, with four code changes
      ordered: (1) the plan's line re-anchors only while no trip runs, because re-anchoring on
      every 150 m during a trip sends the live position to the gateway on movement, which is
      the polling ADR-0012 point 2 forbids; (2) the kept-order label says "No shorter order
      found", because the solver is a heuristic and "already the shortest" can be false;
      (3) the merged R4 dialog shows each stop's own arrival distance, because R4 requires the
      arrival distance to be shown and one value cannot cover stops with different radii;
      (4) the gateway's nearby-first cut keeps two slots for results beyond 100 km, so a city
      searched by name is not pushed out by local namesakes. The 3x over-fetch is one Photon
      request per search, as before: Photon's fair-use terms (KC-090) and DOM-GATEWAY
      Invariant 1 are met, and ADR-0012's budget does not cover search. The 15 s fix refresh
      is on-device, foreground and only with a fix already held (Laws 3 and 5 met).
    status: fact
    confidence: 85
    evidence_ids: [EVD-106, EVD-104]
    investigation: technical-architecture
  - id: KC-305
    statement: >
      DIV-029 ruled. No Frozen spec says the errand plan is a full-height sheet: the quoted
      text is a KDoc in ErrandFlow.kt. The half-height plan and the 560 dp portrait cap are
      ratified as a UX-BRIEF §3.5 amendment and FEAT-ERRAND-TRIP v0.3.0. The credit rule is
      R11 (Law 10, STD-SKINS rule 4), not Law 11, which is about identity. A full-height sheet
      still leaves a strip of map under the status bar, so the credit must stay reachable:
      the sheet's handle row carries a "© OpenStreetMap" button that opens the attribution
      dialog while less than 44 dp of map shows above the sheet (code change ordered).
    status: fact
    confidence: 85
    evidence_ids: [EVD-106, EVD-105]
    investigation: technical-architecture
```

## EVD-107

```yaml
id: EVD-107
type: decision
source: >
  Implementation of the owner-proxy orders R1 to R4, L1 and L2 (DIV-028, DIV-029; EVD-106,
  KC-304, KC-305) on m8/bugbash, 2026-12-16: the diffs and their tests.
claims:
  - id: KC-306
    statement: >
      The order for R4 (keep min(2, far results) of the last places of the limit for results
      beyond 100 km) and its worked example disagree. The rule's formula keeps limit minus
      min(2, far.size) near results, so 30 near results plus one far city at limit 8 returns
      7 near results and then the city, not 6 near, the city and a near one (that would need
      two reserved places with one far result). The rule was followed. The existing ISKCON
      test, which expected Mumbai, Juhu, Toronto at limit 3, also disagrees with the rule
      (two far results hold two of three places, giving Mumbai, Toronto, Belagavi); it now
      asserts the rule at limit 3 and the near-first order at limit 4.
    status: fact
    confidence: 90
    evidence_ids: [EVD-107, EVD-106]
    investigation: technical-architecture
    notes: >
      If the owner proxy meant two reserved places whenever any far result exists, the change
      is one line (reserve = if (far.isEmpty()) 0 else 2) and the ParsersTest expectation.
  - id: KC-307
    statement: >
      The route origin is held during a trip in code: PathOrigin.of takes reanchor, and
      rememberErrandPath passes reanchor = !tripActive. The credit button is driven by one
      flag on SheetCover (creditLifted, written by the map from the same 44 dp rule that
      lifts its credit row), so the sheet and the map never show the credit twice or neither.
    status: fact
    confidence: 90
    evidence_ids: [EVD-107, EVD-106]
## EVD-108

Numbered EVD-108, KC-308 and KC-309 because parallel bug-bash branches add entries; the lead
renumbers on merge.

```yaml
id: EVD-108
type: decision
source: >
  Store-screenshot bug bash, bug 1 (High), release versionCode 213: SIGSEGV in MapLibre's render
  thread (MapRenderer::render, GL2Encoder::s_glDrawElements) on "Start guidance", Pixel_8
  emulator, host and software GPU; not reproduced on a Nothing A142. The implementer's DIV-030
  analysis on branch m8/bugbash-crash (commit 3cbc7b6), and the owner-proxy ruling of
  2026-12-16. Platform limits checked the same day against the Android AlarmManager reference
  and alarm-scheduling guide (developer.android.com) and AOSP AlarmManagerService (main).
claims:
  - id: KC-308
    statement: >
      The crash matches maplibre-native#2905 (a null buffer in the emulator's gfxstream GL
      encoder while the camera moves or rotates with symbol layers drawn; 11.5.0 to 11.8.0) and
      #2592. Upstream added an emulator workaround in 11.8.4 (#3310), and a third-party bisect
      found 11.8.4 and 11.8.8 survive. Kairos moves MapLibre from 11.8.0 to 11.8.8 with no camera
      or layer change. Not confirmed against the reporter's trace, which is not on the build VM;
      it must be verified by repeating the reporter's steps.
    status: inference
    confidence: 75
    evidence_ids: [EVD-108]
    investigation: technical-debt
  - id: KC-309
    statement: >
      Owner-proxy ruling on DIV-030. TripService shares one process with the map and UI, so any
      crash there stops the service; R25 then rang only after up to about 14 minutes (5 min stale
      plus a 9 min inexact watchdog), which can exceed S3's own 10-minute acceptance bound. For
      targetSdk 31 and higher, allow-while-idle alarms are limited by a quota of 72 per hour, not
      once per 9 minutes (now the pre-31 compat rule, 7 per hour), and an inexact alarm may be
      delivered up to 75 percent of its delay late (capped at one hour). Approved interim:
      heartbeat 30 s; each heartbeat re-sets the watchdog to fire 90 s later, so it never fires
      while the service lives; with no running service in the receiving process a heartbeat over
      90 s is stale, with a running service over 5 min; after raising R25 the watchdog returns to
      9 minutes. Provisional bound: R25 within 3 minutes awake or in light Doze, 10 minutes in deep
      Doze or battery saver. Exit reasons from ApplicationExitInfo are logged on device only.
      Exact alarms and automatic restart stay rejected. A trip-service process of its own is
      required, as its own ADR drafted before the Play release and built after it, unless a release
      gate in the DIV-030 note trips. Frozen with the ruling: FEAT-ARRIVAL-ALARM v1.2.3, ADR-0005
      v1.1.0, DISC-DATA-MODEL v1.5.3, STD-PERFORMANCE v1.1.1, STD-OBSERVABILITY v1.0.1.
    status: fact
    confidence: 85
    evidence_ids: [EVD-108]
    investigation: technical-architecture
```

## EVD-109

Numbered EVD-109 and KC-310 because parallel bug-bash branches add entries; the lead renumbers
on merge.

```yaml
id: EVD-109
type: implementation
source: >
  Implementation of the DIV-030 interim on branch m8/bugbash-crash: SafetyTiming, the
  heartbeat-pushed watchdog, HeartbeatPolicy.evaluate(serviceRunning), exit-reason logging, tests,
  QA-PLAN section 17 and the Draft ADR-0015. CI run recorded in the final report of the change.
claims:
  - id: KC-310
    statement: >
      The DIV-030 interim is in code: heartbeat 30 s; stale after 90 s with no service running
      (or unknown) and after 5 min with the service running; every heartbeat write re-sets the
      watchdog (setAndAllowWhileIdle, same PendingIntent) 90 s out; after R25 the watchdog repeats
      at 9 minutes. The receiver reads only device-protected storage. Exit reasons from
      ApplicationExitInfo are logged to logcat on API 30+ after unlock (no coordinates, no trace,
      no upload); there is no persisted safety log yet, so no `exit` entry is stored. The kill
      test (kill -11 with a trip armed, R25 within 3 minutes) is not automated: instrumentation
      runs in the app process, so the kill ends the runner; it is QA-PLAN 17.3. The isolation is
      drafted as ADR-0015 with release gates (a) to (d).
    status: fact
    confidence: 90
    evidence_ids: [EVD-109]
    investigation: technical-architecture
```

## EVD-110

Numbered EVD-110 and KC-311 to KC-314 because parallel bug-bash branches add entries; the lead
renumbers on merge.

```yaml
id: EVD-110
type: implementation
source: >
  Foldable QA bugs 14 to 17 (seen on a foldable emulator; the owner has no physical foldable, 2026-12-17, so ADR-0015 gate (b) has not tripped) on branch m8/bugbash: StyleGate and the pin-drop guard, CrashAlert and
  the launch resume offer, saved pin state, FitPadding. Tests: StyleSwitchTest, CrashDuringTripTest,
  PinRestorationTest (instrumented), ResumeOfferTest and FitPaddingTest (JVM). CI run in the final
  report of the change. The reporter's logs are not on the build VM.
claims:
  - id: KC-311
    statement: >
      Bug 14 crash: a MapLibre Style used after a newer style began loading throws
      IllegalStateException. PinDropAnimator held the old Style across frames and a skin switch or a
      fold did not stop it; the listener runs outside any runCatching, so the process died. Style
      generations (StyleGate), a per-frame isFullyLoaded check and cancellation at the switch, stop
      and destroy fix it. Inferred from the exception text and the code (about 80 percent).
    status: inference
    confidence: 80
    evidence_ids: [EVD-110]
    investigation: technical-architecture
  - id: KC-312
    statement: >
      A crash ends the trip service with the process; CrashGuard never ended or erased the trip. The
      boot record and watchdog survive, so R25 rings in about 90 to 120 s on this branch. The only
      resume path was the R25 notification, so reopening by icon showed the crash sheet only. Now
      CrashAlert raises R25 at crash time and ResumeOffer offers resume at every launch with an
      armed record and no service, before the crash sheet (DIV-031).
    status: fact
    confidence: 85
    evidence_ids: [EVD-110]
    investigation: technical-architecture
  - id: KC-313
    statement: >
      Bugs 15 and 16: the pin, its name and the arm form are rememberSaveable (pin through PinSaver),
      and a restored pin takes one fix once the disclosure is in force and brings itself into view.
      The route-preview fit padding is FitPadding: 8 percent of the visible area, 12 to 64 dp, shrunk
      so the box keeps 40 percent of the height; the old fixed 64 dp on all sides plus the chrome left
      a wide 4:3 viewport almost no box. No maxZoom was changed: newLatLngBounds has none.
    status: fact
    confidence: 85
    evidence_ids: [EVD-110]
    investigation: technical-architecture
  - id: KC-314
    statement: >
      Bug 17 is intended behaviour: RadiusPolicy.suggest gives Road 10 percent of the trip distance
      between 2 and 10 km and at most half the trip, so 10 km appears for trips of 100 km or more with
      the location known. With no fix the first alarm is the low end of the band (2 km in Road, never a
      hidden 10 km, R22), and "You" is drawn only from the held fix, so the arm form's distance is null
      exactly when no location is shown. No code change.
    status: fact
    confidence: 80
    evidence_ids: [EVD-110]
    investigation: technical-architecture
```

## EVD-111

Numbered EVD-111 and KC-315 to KC-317 because parallel bug-bash branches add entries; the lead
renumbers on merge.

```yaml
id: EVD-111
type: decision
source: >
  Owner-proxy review (ADR-0001) of DIV-031 on m8/bugbash, 2026-12-17: CrashAlert, CrashGuard,
  ResumeOfferState, MainActivity (onCreate, onStart), TripService (begin, resume, restore,
  finish), Watchdog, InterruptedNotifier and Notifications.clearOthers at 49147fa; FEAT-ARRIVAL-ALARM
  v1.2.3; ADR-0015 v0.1.0; STD-TESTING rule 8; QA-PLAN 17.5; RadiusPolicy (Policies.kt). The
  owner's statement of 2026-12-17 that bug 14 was seen on a foldable emulator and that no physical
  foldable is available.
claims:
  - id: KC-315
    statement: >
      DIV-031 ruled. Both additions are ratified as FEAT-ARRIVAL-ALARM v1.2.4 (Frozen); they only
      make the alert earlier and the resume easier to reach, and R5 holds. (a) CrashAlert is safe
      in a dying process: it runs only when this process holds the trip service, reads the
      device-protected TripBootRecord through DataStore (its own IO scope, so runBlocking on the
      main thread cannot deadlock and the 1 s timeout works), posts R25 with the same notification
      ID the watchdog uses (one notification, re-alerting, never two), and re-sets the same
      PendingIntent, which replaces the pending 90 s watchdog with the 9-minute repeat, so there
      is no second alert at 90 s. A posted notification outlives the process and the system plays
      it, so the alert does not depend on the app surviving. Two corrections: the bound is not
      1 s, because InterruptedNotifier.raise first waits for other notifications to clear (up to
      1.5 s plus 0.2 s), so about 3 s in all, still under the 5 s input timeout; and nothing stops
      it running twice when two threads crash together. (b) The launch offer meets R5 (only a tap
      resumes), the F1 flow (resume() clears R25 and begin() sets a fresh watchdog) and Law 1 (the
      alert is unchanged; the offer is extra). Two gaps: an offer can appear for a trip that has
      just ended, because finish() clears the boot record asynchronously after the service reports
      inactive, and Resume then silently finds nothing; and MainActivity honours EXTRA_RESUME on
      every onCreate, so a recreation or a Recents relaunch of an activity first opened from the
      R25 button resumes without a tap and suppresses the offer. Four code changes ordered (C1 to
      C4, DIV-031 Notes).
    status: fact
    confidence: 85
    evidence_ids: [EVD-111, EVD-110]
    investigation: technical-architecture
    notes: >
      Not verified on a device: whether Android blocks the watchdog's background broadcast after
      two crashes within a minute (the "bad process" rule). If it does, the crash-time R25 is what
      still reaches the user, which is a further reason for (a).
  - id: KC-316
    statement: >
      ADR-0015 release gate (b) has not tripped: it needs a process crash with a trip armed on a
      real device of the STD-TESTING rule 8 matrix, and bug 14 was seen only on a foldable
      emulator (owner, 2026-12-17). Correction to the record: a real device is available. The
      owner's Nothing A142 (Android 16) is a rule 8 device, and QA-PLAN 17.5 can run on it by
      resizing the display with adb shell wm size, so 17.5 is a check to run before the Play
      release, not one that waits for a foldable. A crash there trips gate (b).
    status: fact
    confidence: 90
    evidence_ids: [EVD-111, EVD-110]
    investigation: technical-architecture
  - id: KC-317
    statement: >
      Bug 17 confirmed as intended: RadiusPolicy.suggest gives Road 10 percent of the trip, kept
      between 2 and 10 km and at most half the trip, so 10 km with a known location means a trip of
      100 km or more; if the reporter's trip was shorter, the bug is reopened.
    status: fact
    confidence: 85
    evidence_ids: [EVD-111, EVD-110]
    investigation: technical-architecture
    superseded_by: KC-320
```

## EVD-112

```yaml
id: EVD-112
type: observation
source: >
  The lead's check of the redeployed gateway over HTTPS, 2026-12-17: image kairos-gateway:6a99f68,
  built in CI run 49820149256 from the backend tree at 6a99f68 (no backend change since on
  m8/bugbash; the open-path trip change, 77d8613, is in it). Test coordinates and a public place
  name only; no user data.
claims:
  - id: KC-318
    statement: >
      The redeployed gateway carries the DIV-028 changes and they work. GET /health returns 200. A
      4-pin foot POST /v1/route/multi with optimise returns the order [3,0,2,1] at 2,814 m, against
      3,073 m for the given order, so the open path is shorter and not longer than the user's
      order (ADR-0012 v0.2.0). A search for ISKCON biased to Mumbai lists the two Juhu results
      first (FEAT-PLACE-SEARCH v1.3.0, local-first with R4's far places).
    status: fact
    confidence: 90
    evidence_ids: [EVD-112]
    investigation: technical-architecture
    notes: >
      One check of each on one day, reported by the lead. The device checks of DIV-028 (QA-PLAN)
      remain.
  - id: KC-319
    statement: >
      DIV-028 is closed (status both). Its rule (items in CI, R1 to R4 in CI, and the gateway
      redeployed with R4 and the open-path trip change) is met by EVD-107 and KC-318; the specs
      were patched and Frozen with the ruling of 2026-12-16 (KC-304).
    status: fact
    confidence: 90
    evidence_ids: [EVD-112, EVD-107, EVD-106]
    investigation: technical-architecture
```

## EVD-113

```yaml
id: EVD-113
type: observation
source: >
  Implementer's reproduction on the emulator (2560x1600 at 320 dpi, Android emulator, build
  versionCode 245 at 55f3998) on m8/bugbash, 2026-12-17, with a mock location set through
  `cmd location providers` (the emulator console is not reachable over the adb tunnel); screenshots
  in the session scratchpad (b1 to b3 for bug 17, c2 for bug 19, d1 and e1 for bugs 20 and 21); a
  read of MainActivity, ArmTripSheet, RadiusPolicy, PlaceSearchPanel, PlaceSearch and the gateway's
  Providers and Gateway; a live POST to /v1/search with public test coordinates (Berlin) and the
  word "cafe". CI run 49994969543 (every job green, bugs 17, 19 to 21 and DIV-031 C1 to C4 at 468447b) and run 49995866255 (bug 18, 2aa7294).
claims:
  - id: KC-320
    statement: >
      Bug 17 is reopened and KC-317 is corrected (KC-317 stays as written). Owner fact, 2026-12-17:
      the reporter's trip was about 7.3 km in a straight line, far under 100 km, so the expected
      Road default is 2 km (10 percent of the trip is 730 m, raised to the band's 2 km, and at most
      half the trip, 3.65 km). A 10 km default there is a defect, not RadiusPolicy's intended output.
    status: fact
    confidence: 90
    evidence_ids: [EVD-113, EVD-111]
    investigation: technical-architecture
  - id: KC-321
    statement: >
      On build 245 bug 17 does not reproduce. With a fix and a dropped pin 7.5 km away, the arm form
      shows 2 km in Road and in Rail, whether the mode was remembered or switched after opening, and
      Walk and Cycle show a suggestion of 800 m inside their bands; no path I found gives 10 km
      (RadiusPolicy.initialFor, the adopt-suggestion effect keyed on the initial value, no
      remembered radius, AlarmDefaults carries only tone and vibration). The reporter's release 213
      built the first alarm once, before the trip distance was known. Tests now pin 7.3 km at 2 km
      for Road and Rail, for a switch of mode, and in the policy.
    status: inference
    confidence: 60
    evidence_ids: [EVD-113]
    investigation: technical-architecture
    notes: >
      Why 213 showed 10 km is inferred, not observed; the cause could not be checked on 213 itself.
  - id: KC-322
    statement: >
      Bug 19 reproduced on 245 (the tablet emulator, in landscape): after the trip starts the map
      is centred on "You" with the destination off-screen. Cause: MainActivity sets
      `following = tripActive` when the trip starts, and the first fix replaces the start
      `CameraRequest.Fit` (You and the destination) with `Center(You, minZoom 13)`. Fix: a trip
      started from the arm or plan form with a known position keeps the start framing until the
      user taps locate (DIV-032). The framing is a map-camera effect and has no unit test; it needs
      a device check on the CI build.
    status: fact
    confidence: 85
    evidence_ids: [EVD-113]
    investigation: technical-architecture
  - id: KC-323
    statement: >
      Bug 20 reproduced on 245: the search field and the results share one 560 dp column at the
      start edge, so on a 1219 dp-wide tablet the results use under half the width. Fix: the field
      keeps its 560 dp cap and the results span the panel, never narrower than the field. A test
      asserts it on a 1200 dp panel.
    status: fact
    confidence: 85
    evidence_ids: [EVD-113]
    investigation: technical-architecture
  - id: KC-324
    statement: >
      Bug 21 does not reproduce as a client defect. The app sends the same coarsened bias with
      no mode as in Rail (only `boost` is omitted), and the gateway's primary search and local-first
      ranking ignore the mode: a live search for "cafe" biased to Berlin returns the same eight
      results, Berlin first, for NONE and for RAIL. With a fix the no-mode search on the emulator
      listed Berlin cafes. Far places appear when there is no bias (no fix and an unmoved map,
      DIV-028 (c), by design) and, in Road, from the boost query's far extras that rank first
      (seen on the emulator: two bus stops in the Netherlands and England above Berlin results).
      A unit test pins the equal bias. No gateway change is made; a boost query that is restricted
      to the bias's region would be a gateway change for the lead to decide.
    status: assumption
    confidence: 55
    evidence_ids: [EVD-113]
    investigation: technical-architecture
    notes: >
      The reporter's own no-mode and Rail runs are unknown: whether a fix existed in each decides it.
  - id: KC-325
    statement: >
      DIV-031 C1 to C4 are implemented: CrashAlert runs once per process (AtomicBoolean, test-only
      reset) and its KDoc states the 3 s bound; the resume offer needs a resumable stored trip
      (ResumableTrip, shared with TripService.restore); EXTRA_RESUME is honoured only on a fresh
      launch (ResumeLaunch.honour) and only the first onStart skips the offer check.
    status: fact
    confidence: 85
    evidence_ids: [EVD-113, EVD-111]
    investigation: technical-architecture
  - id: KC-326
    statement: >
      Bug 18 reproduced on 245 in landscape (the tablet emulator, 2560x1600): with the arm form
      expanded to full height, the "Dropped pin" card stays on screen at the start edge beside the
      width-capped sheet. Cause: MapBottomChrome hid the card, rail and chips only while the credit
      was lifted above a half-height sheet (`!lifted`), and showed them again at full height. Fix:
      they are hidden whenever any sheet is open (`chromeHiddenBehindSheet`). In portrait at full
      height the card sits exactly behind the 560 dp sheet and was not visible on 245. The empty
      area below "Add another alarm" at full height is the form by design (the Start bar is pinned
      to the bottom, proxy review P0-1; the form opens half-height and wraps), not a gap bug.
    status: fact
    confidence: 80
    evidence_ids: [EVD-113]
    investigation: technical-architecture
```

## EVD-114

```yaml
id: EVD-114
type: decision
source: >
  Owner-proxy review (ADR-0001) on m8/bugbash, 2026-12-17, of DIV-032 (bug 19) and the bug 21
  finding (KC-324): MainActivity (holdStartFrame, the fix collector, locate-me, the trip-start
  sites), GuidanceUi (follow, rememberGuidanceUi), KairosMap and KairosMapFit (CameraRequest.Fit,
  fitPoints, the gesture-only pan callback), RouteLine (activeTripPathStops), the gateway's
  Gateway.search, Providers.searchBoost and localFirst, and the client's ModeRanker, at f1ead79;
  UX-BRIEF §3.5, §3.6 and UX-08; FEAT-TURN-BY-TURN v0.3.0; DOM-MAP v1.1.0; FEAT-PLACE-SEARCH v1.3.0;
  FEAT-PROVIDER-GATEWAY v1.3.0; DOM-PLACES Invariant 4; KC-213; KC-233; KC-317 and KC-320.
claims:
  - id: KC-327
    statement: >
      DIV-032 ruled: the start-frame hold is not ratified. While it holds, following is false and
      the guidance follow camera is never asked, so "Start guidance" right after a trip starts does
      not follow, against FEAT-TURN-BY-TURN v0.3.0 §3 (Frozen); a fixed start frame goes stale for a
      user who only glances, and locate-me's Center at zoom 15 loses the destination again on a
      tablet. Ruled instead: a trip follow-fit that keeps "You" and the next stop in view, moves only
      when a point would leave the visible area or the frame is more than one zoom level too wide,
      and never zooms past 16; it starts with the trip and on restore, any user gesture hands the
      camera over (KC-233), locate-me resumes it, and running guidance replaces it and turns
      following on. Recorded as UX-BRIEF amendments to §3.5, §3.6 and UX-08; code changes T1 to T5
      ordered (DIV-032 Notes).
    status: fact
    confidence: 85
    evidence_ids: [EVD-114, EVD-113]
    investigation: technical-architecture
  - id: KC-328
    statement: >
      DIV-033 ruled: with a bias, when any primary search result lies within 100 km of the coarse
      bias, the gateway drops boost-query extras beyond 100 km; when none does, or with no bias, the
      extras stand. The extras are additions, so KC-213 and DOM-PLACES Invariant 4 hold. Dropping
      is needed rather than re-ordering, because the client's ModeRanker puts tier A first whatever
      the gateway's order. Recorded as FEAT-PROVIDER-GATEWAY v1.4.0 and FEAT-PLACE-SEARCH v1.4.0
      (Frozen); gateway change G1 ordered; it needs a gateway redeploy at zero spend.
    status: fact
    confidence: 85
    evidence_ids: [EVD-114, EVD-113]
    investigation: technical-architecture
    notes: >
      Residual risk: a Rail search for a distant station whose words also match something within
      100 km now relies on the primary query's two far slots for the station. QA-PLAN 16.14 checks
      it.
  - id: KC-329
    statement: >
      Record tidy-up for bug 17: KC-317 is marked superseded by KC-320 (the 7.3 km owner fact); the
      DIV-031 Notes line on bug 17 is annotated; KC-321 and KC-324 used the status "hypothesis",
      which the evidence schema does not allow, and now read inference and assumption, by their
      confidence. Bug 17 is fixed on build 245 subject to the reporter's recheck (QA-PLAN 16.15).
    status: fact
    confidence: 95
    evidence_ids: [EVD-114, EVD-113]
    investigation: technical-architecture
```

## EVD-115

```yaml
id: EVD-115
type: implementation
source: >
  Implementation on m8/bugbash of the owner-proxy rulings DIV-032 (T1 to T5) and DIV-033 (G1), 2026-12-17:
  MainActivity, TripCamera (new), KairosMap (CameraRequest.Fit), KairosMapFit (fitPoints), FitNeed (new, map
  domain), the gateway's Gateway.search and Providers.nearbyExtras; JVM tests TripCameraTest, FitNeedTest,
  BoostSearchTest. CI run ids are in the DIV-032 and DIV-033 Notes.
claims:
  - id: KC-330
    statement: >
      DIV-032 T1 to T5 are implemented as ruled: holdStartFrame is removed and the trip-start effect sets
      following = tripActive; TripCamera.request returns the guidance camera, else a Fit of "You" and the next
      stop (maxZoom 16, onlyIfNeeded unless forced), else Center(You, 13); the fix collector calls it with
      force = false, the two trip-start sites and locate-me with force = true; CameraRequest.Fit gains maxZoom
      and onlyIfNeeded, fitPoints uses getCameraForLatLngBounds with the same FitPadding, caps the zoom and
      skips the move by the pure FitNeed.needed; followAfterGuidance turns following on when guidance starts
      during a trip. Checked on a device by QA-PLAN 16.13.
    status: fact
    confidence: 85
    evidence_ids: [EVD-115, EVD-114]
    investigation: technical-architecture
  - id: KC-331
    statement: >
      DIV-033 G1 is implemented as ruled: Providers.nearbyExtras drops boost extras beyond LOCAL_RADIUS_M when
      a bias is set and a primary result is near it, and Gateway.search applies it to the extras after the
      samePlace filter; primaryCount, boostApplied and the boost cache are unchanged. BoostSearchTest has the
      three fixtures (Berlin primary, all-far primary, no bias). The redeploy and the HTTPS check remain.
    status: fact
    confidence: 85
    evidence_ids: [EVD-115, EVD-114]
    investigation: technical-architecture
```

## EVD-116

```yaml
id: EVD-116
type: observation
source: >
  Lead's redeploy of the gateway on 2026-12-17 (owner-approved): image kairos-gateway:3a36c7e, built from the
  kairos-gateway artifact of CI run 50000659837 (jar sha256 verified; backend tree identical to m8/bugbash
  HEAD), same container flags as before; rollback image kairos-gateway:6a99f68 kept. Checked over HTTPS at
  whisperingorion.duckdns.org.
claims:
  - id: KC-332
    statement: >
      The redeployed gateway answers /health with 200, and a "cafe" search with boost ROAD biased to Berlin
      (52.52, 13.40), limit 8, returns primaryCount 8 and boostApplied true with every result, primary and
      boost extra, within 48 km of the bias: no extra beyond 100 km, so the Netherlands and England bus stops
      seen before (KC-324) are gone. DIV-033's closing rule is met; the device check stays QA-PLAN 16.14.
    status: fact
    confidence: 90
    evidence_ids: [EVD-116, EVD-115]
    investigation: technical-architecture
```

## EVD-117

```yaml
id: EVD-117
type: decision
source: >
  Owner message of 2026-12-17 setting the next phase ("fix the bugs and crashes reported by the
  testers" and "increase the map skins catalogue, as it was the primary objective of the project"),
  with a shared design note on game-inspired cartography (a semantic layer, a skin specification, a
  style compiler, seven design dimensions per skin, zoom rules, an MVP of three contrasting skins,
  and a skin studio later). The lead's feasibility answer the same day, and the owner's "start with
  the draft". OpenFreeMap TileJSON read on 2026-12-17 (https://tiles.openfreemap.org/planet).
  A repository check of skins/ against STD-SKINS rule 6 and STD-ACCESSIBILITY rule 3.
claims:
  - id: KC-333
    statement: >
      The owner makes growing and polishing the skin catalogue the primary objective of the next
      phase, alongside fixing tester-reported bugs, and asked for a draft revision of
      FEAT-SKINNED-MAP.
    status: fact
    confidence: 95
    evidence_ids: [EVD-117]
    investigation: feature-inventory
  - id: KC-338
    statement: >
      Lead's assessment, not owner-sourced: the shared design note is input, not a spec. About 80%
      of it fits the current stack (MapLibre, OpenMapTiles vector tiles, bundled JSON styles). Its
      game names and assets, district boundaries, runtime skin composition and depth or contour
      data conflict with Laws 7, 11 and 12 and ADR-0003, or lack data, and are out of scope
      (FEAT-SKINNED-MAP v1.1.0 section 10.8).
    status: inference
    confidence: 80
    evidence_ids: [EVD-117]
    investigation: feature-inventory
  - id: KC-334
    statement: >
      OpenFreeMap's planet TileJSON lists the vector layers aerodrome_label, aeroway, boundary,
      building, housenumber, landcover, landuse, mountain_peak, park, place, poi, transportation,
      transportation_name, water, water_name and waterway, with maxzoom 14. It serves no contour,
      hillshade or bathymetry layer.
    status: fact
    confidence: 95
    evidence_ids: [EVD-117]
    investigation: technical-architecture
  - id: KC-335
    statement: >
      None of the four bundled skins (terrain-sepia, vertical-night, cube-3d, tactical-grid) is a
      high-contrast variant, so STD-SKINS rule 6 and STD-ACCESSIBILITY
      rule 3 ("one high-contrast skin variant exists") are not met. Logged as DIV-034.
    status: fact
    confidence: 90
    evidence_ids: [EVD-117]
    investigation: feature-inventory
  - id: KC-336
    statement: >
      MapShifter's own skin names include "Wild Frontier" and "Neon City" (reference/image.png, its
      App Store artwork, which says twelve worlds; the rest are not visible in reference/). The
      design note's suggested names "Neon City" and "Frontier" therefore echo MapShifter and are
      barred (Law 11, STD-SKINS 1). The codenames high-contrast, wayfarer and abyssal match no
      visible MapShifter name; the full list stays unverified, so display names are checked again
      at the owner's naming step.
    status: fact
    confidence: 75
    evidence_ids: [EVD-117]
    investigation: feature-inventory
```

## EVD-118

```yaml
id: EVD-118
type: decision
source: >
  Owner-proxy review (ADR-0001) of FEAT-SKINNED-MAP v1.1.0, EVD-117 and DIV-034 on 2026-12-17.
claims:
  - id: KC-337
    statement: >
      The owner proxy approved FEAT-SKINNED-MAP v1.1.0 with edits 1 to 14 (sources moved under
      tools/; single-name merged glyph sets; Noto Sans Bold added; the APK budget measured against
      main; fully defined lint contrast rules; SVG-source distinctness for POI icons; one shared
      overlay palette with no per-skin overlay colours; glow dropped by StyleFlattener, not by an
      fps monitor; no new Settings section; picker collection semantics; both STD-PERFORMANCE
      device columns; high-contrast moved to step 3c; the tier reason; evidence fixes), and it is
      Frozen. Escalated to the owner: the Slice 3 implementation go-ahead (ADR-0001 rule 6) and
      the display names of high-contrast, wayfarer and abyssal (public identity).
    status: fact
    confidence: 90
    evidence_ids: [EVD-118]
    investigation: feature-inventory
```

## Open Questions and Gaps (per OV-000 gap detection)

Ranked by how much they block downstream work.

- **Q-01, Q-02, Q-03:** *Resolved* (KC-056–KC-060).
- **Q-09: Product posture.** *Resolved* by KC-075. Follow-ups are Q-10
  and Q-11.
- **Q-10: Scope of location logging.** *Resolved* by KC-101: only while
  the app is in use or an alarm or navigation session is running.
- **Q-11: Optional accounts.** *Resolved* by KC-102: guest mode, with
  sign-in optional.
- **Q-12: Accessibility.** *Resolved* by KC-103: in scope.
- **Q-13: Backend availability target.** *Resolved* by KC-104: best
  effort, with core features working offline.
- **Q-08: Identity.** The app name and its own skin names. Needed before
  the first store listing, not before Discovery.
- **Q-04: Data providers.** A recommendation exists (KC-099). The decision
  is made in M3/OV-004.
- **Q-05–Q-07:** *No longer needed* (KC-062).
