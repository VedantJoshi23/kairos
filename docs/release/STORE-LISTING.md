<!--
DRAFT store listing for the first Play release. Prepared by the owner proxy (ADR-0001) on
2026-12-15 against m8/slice-1. ALL listing copy goes to the owner before publication
(STD-COMPLIANCE rule 8; ADR-0001 rule 4). Every feature claim below was checked against the
code; claims the code does not meet were left out (see "Not claimed"). Evidence: EVD-093.
-->

# Kairos: Play store listing (draft)

## App details

| Field | Draft | Limit / note |
| --- | --- | --- |
| App name | **Kairos: Arrival Alarm & Maps** (**decided by the owner, 2026-12-15**) | ≤ 30 characters; this is 28. Putting "Arrival Alarm" in the name supports the full-screen-intent "alarm core function" claim (PERMISSIONS-DECLARATIONS F2). This is the store listing name only: the launcher label stays "Kairos". |
| Short description | **Wakes you before your stop. Arrival alarms, errand trips, map styles. No ads.** | ≤ 80 characters; this is 77 |
| Category | **Maps & Navigation** | Alternative: Travel & Local. Maps & Navigation matches the FGS "Navigation" use case. |
| Tags | Navigation; Travel; Maps; Commute; Transit (pick up to 5 from Play's list on the day; Play's tag list changes) | |
| Contact e-mail | `{{OPERATOR_EMAIL}}` | Required by Play, and by the FOSSGIS terms for apps using their routing servers (KC-249) |
| Website | Owner to choose; the FOSSGIS terms also want the operator e-mail on the app's website (KC-249). The GitHub Pages site that hosts the privacy policy can carry it. | |
| Privacy policy URL | The hosted `PRIVACY-POLICY.md` | Not yet published (F4) |
| Price | Free; no in-app purchases; contains no ads | Law 8 |

## Full description (≤ 4000 characters)

```text
Fall asleep on the bus or train and still get off at the right stop. Kairos is an arrival alarm on a map: pick where you're going, start a trip, and Kairos wakes you when you get close.

ARRIVAL ALARMS THAT DON'T DEPEND ON THE ROUTE
• Set an alarm by distance from your stop. Kairos measures the straight-line distance on your phone, so it works whichever way the bus, train or driver goes.
• Once a trip is running, the alarm needs no internet connection.
• Up to three alarms per stop, for example 2 km to wake up and 300 m to get ready.
• Name each alarm, add a note, and choose its tone and vibration.
• The alarm rings on the lock screen like a clock alarm, with Snooze and Dismiss.
• Before a trip starts, Kairos checks what could stop the alarm (notifications off, alarm volume at zero, location off) and tells you.
• If your phone restarts or the trip is interrupted while an alarm is set, Kairos tells you loudly instead of failing silently.

ERRAND TRIPS
• Plan up to 10 stops in one trip, each with its own alarms, a note and a checklist.
• Ask Kairos to suggest an order for your stops, or keep your own.
• See the road route through your stops for walking, cycling or driving.
• Lock-screen privacy: choose whether stop details show on the lock screen. Notes and checklists never appear in notifications.

TURN-BY-TURN GUIDANCE
• Optional spoken, turn-by-turn directions for walking, cycling and driving (English).
• Guidance never changes when your alarm rings: the alarm always follows the distance to your stop.

A MAP THAT LOOKS LIKE A GAME
• Four original, game-inspired map styles: Terrain Sepia, Vertical Night, Cube 3D and Tactical Grid.
• Search places worldwide with OpenStreetMap data.
• Choose how you travel (walk, cycle, road or rail) and search results favour what suits it, like stations when you travel by rail.

PRIVATE BY DESIGN
• No account, no sign-in.
• No ads, no analytics, no tracking.
• Your trips, stops, notes and alarms stay on your phone, and you can delete them in Settings.
• Location is used only while you use the app or during a trip you start. Kairos never asks for "Allow all the time" location.
• When you search or ask for a route, the request goes through Kairos's server to an OpenStreetMap service and is not stored with anything that identifies you.

ACCESSIBLE
• Arming a trip, the alarm, and dismissing or snoozing it work with TalkBack and large text, and the alarm can be noticed without sound (vibration and a full-screen alert).

Kairos is free and open source.

Map data © OpenStreetMap contributors, available under the Open Database License (ODbL). Map tiles by OpenFreeMap, schema by OpenMapTiles. Place search by Photon (komoot). Routes and guidance by OSRM and Valhalla on the FOSSGIS e.V. OpenStreetMap routing servers. Terrain: Terrain Tiles (Mapzen / AWS Open Data).
```

Length: 2,800 characters (counted 2026-12-15), under the 4,000 limit.

### Attribution lines (also in-app, STD-COMPLIANCE rule 6)

- Map data © OpenStreetMap contributors, ODbL (openstreetmap.org/copyright)
- Map tiles by OpenFreeMap; schema by OpenMapTiles
- Search by Photon (komoot), © OpenStreetMap contributors
- Routes and guidance by OSRM and Valhalla on the FOSSGIS e.V. routing servers, © OpenStreetMap
  contributors (with the "Fix the map" link in the app)
- Terrain: Terrain Tiles (Mapzen / AWS Open Data) and their providers

In the app these appear on the map ("© OpenStreetMap" and MapLibre's "i"), on the route preview,
errand path and guidance panels (the gateway's attribution strings and "Fix the map"), and in
Settings › About › Map data and credits (`SettingsPages.kt`). Finding: that About list has no
Photon or FOSSGIS line; they show only beside their results. Recommended (not a blocker): add
them to the About list.

### MapShifter credit

The About screen carries "Concept inspired by MapShifter" (Law 11, R11). The listing does **not**
mention MapShifter: Play's metadata policy discourages naming other apps, and R14 allows a
concept credit only, which the About screen already gives. Owner may decide otherwise.

### Not claimed (the code does not do these yet)

Offline map downloads and offline search (FEAT-OFFLINE-PACKS), parking and saved places (Codex),
the exploration map, accounts and sync, languages other than English, Android Auto or Wear.

## Content rating (IARC questionnaire)

Category to choose: **"All other app types"** (it is not a game, social or communication app).

| Question | Answer | Reason |
| --- | --- | --- |
| Violence, fear, sexuality, nudity, language, crude humour | No | None in the app or map styles |
| Controlled substances (drugs, alcohol, tobacco) | No | Search can return OpenStreetMap places such as bars or shops; that is map data, not content the app promotes |
| Gambling, simulated gambling | No | |
| Users can interact or exchange content with each other | No | No accounts, chat or sharing between users |
| Shares the user's current physical location with other users | No | Location goes only to the search and routing services through Kairos's server |
| Allows users to purchase digital goods | No | |
| Unrestricted web access | No | Links open in the browser (privacy, source, licences, "Fix the map"); the app has no browser |
| Contains ads | No | |

Expected result: Everyone / PEGI 3 / USK 0 / IARC 3+.

## Target audience and content

- **Target age groups: 18 and over only** (R23; STD-COMPLIANCE rule 1). This keeps the app out of
  the Families policy. Note: the app suits all ages, and a rating of "Everyone" with an 18+ target
  audience is allowed.
- Appeals to children: **No**.
- Ads: **No**.

## Screenshot plan

Phone screenshots, 1080×2400 portrait (Play accepts 16:9 to 9:16; minimum 320 px, maximum
3840 px per side), 4 to 8 images. Captured on the owner's phone from a **release** build with
no debug or developer rows visible. Real places in public areas only; no home address.

| # | Screen | Caption (≤ 1 line) |
| --- | --- | --- |
| 1 | Alarm ringing on the lock screen (arrival, with stop name and Dismiss / Snooze) | "Wakes you before your stop" |
| 2 | Arm-trip sheet: distance, three alarms, tone | "Up to 3 alarms per stop" |
| 3 | A running trip: collapsed trip widget on the map, the live distance | "Works whichever way you travel" |
| 4 | Errand plan with 3–4 stops, suggested order and road line | "Plan errands with up to 10 stops" |
| 5 | Turn-by-turn guidance banner on a walking route | "Spoken turn-by-turn directions" |
| 6 | Style picker with the four styles | "Four game-inspired map styles" |
| 7 | Search results with the travel-mode boost (rail) | "Find stations and places fast" |
| 8 | The location notice (disclosure) | "Private: no account, no ads, no tracking" |

Rules for every image (Law 12, STD-COMPLIANCE rule 7): **no administrative boundary lines** on
any map in any image (the shipped styles draw none; check zoomed-out views anyway); the
OpenStreetMap attribution visible on map screenshots; no MapShifter imagery or names (Law 11);
no device frames showing other brands' apps. Feature graphic (1024×500): the app icon and the
name on a plain background, no map crop with borders.

## Escalated to the owner

- All listing copy above. (The app name, "Kairos: Arrival Alarm & Maps", is decided; 2026-12-15.)
- The developer name, address and contact e-mail shown publicly on the listing (Play shows the
  developer's name and, for some account types, the address).
- The website URL.
