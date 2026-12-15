<!--
DRAFT for the first Play release. Not published. Prepared by the owner proxy (ADR-0001) on
2026-12-15 against m8/slice-1 (gateway 0.4.0 as deployed); updated the same day for the owner's
decisions (no server error log, capped gateway log, in-app erasure). Every statement below was
checked against the code; the code references and open findings are in the "Notes for the
owner" section at the end, which is removed before publishing (the page generator drops it).
Placeholders: {{OPERATOR_EMAIL}} (added at release time, owner decision), {{DEVELOPER_NAME}}
and {{EFFECTIVE_DATE}} (owner to fill: public identity, ADR-0001 rule 4). The HTML page is
generated from this file (tools/build_privacy_page.py) into docs/pages/privacy/index.html and is
not published until the release switch in .github/workflows/pages.yml is turned on.
Per STD-COMPLIANCE rule 4 this policy states facts only and makes no claim of legal compliance.
-->

# Kairos privacy policy

**App:** Kairos (Android), package `io.github.vedantjoshi23.kairos`
**Developer:** {{DEVELOPER_NAME}}
**Contact:** {{OPERATOR_EMAIL}}
**Effective date:** {{EFFECTIVE_DATE}}

Kairos is a free map app with arrival alarms: you pick a destination (or several errand
stops), start a trip, and Kairos wakes you when you get close. It has no accounts, no ads, no
analytics and no tracking. This policy explains what data the app uses, where it goes, and
for how long it is kept.

## 1. The short version

- Your trips, stops, notes, checklists and alarms are stored **only on your phone**.
- Kairos uses your location **only while you are using the app, or while a trip you started is
  running**. It never asks for "background location" (the "Allow all the time" permission).
- When you **search for a place**, or ask for a **road route, an errand order or turn-by-turn
  guidance**, your search text and the positions needed for that request are sent through
  Kairos's server to an OpenStreetMap search or routing service, only to answer that request.
  Kairos's server does not store them with anything that identifies you.
- The **map itself** is downloaded from OpenFreeMap, and the terrain shading from a public
  elevation-tile service. Your phone contacts those services directly.
- There is **no account, no advertising, no analytics SDK, and no sale of data**.

## 2. Data that stays on your phone

Kairos keeps the following in the app's private storage on your device. It is never sent to
Kairos's server or anyone else:

| Data | Why |
| --- | --- |
| Your trips: destination or stops (name and position), stop notes and checklist items, the order of stops, and each stop's state | To run the trip and its alarms |
| Your alarms: distance, name, description, tone and vibration | To ring the alarm you set |
| A small trip record that lets an armed trip resume after a restart (stop names and alarm states, no positions) | So an alarm is not lost if your phone restarts |
| Your settings (map style, travel mode, alarm defaults, lock-screen privacy) | To remember your choices |
| Your location consent: whether you agreed to the location notice, when, and whether you withdrew it | To respect your choice |
| The last crash report, if the app crashed (a technical stack trace and the app version, no location) | So you can see it, and share it if you choose |
| Map tiles the map has already shown (a cache kept by the map library) | So the map loads faster |

Your current location is used in memory while the app or a trip needs it. Kairos does not
keep a log of where you have been.

Kairos turns off Android's cloud backup and the transfer of its data to a new phone, so this
data is not copied to your Google account backup and does not move with you when you set up
another phone. You start fresh there.

**How long it is kept:** until you delete it or remove the app. A finished trip's stops and
alarms stay on your phone until you delete them. You can delete them yourself, inside Kairos,
at any time (Settings › Privacy):

- **Delete trip history** removes your past trips, with their stops, notes, checklists and
  alarms, and the last trip summary.
- **Erase all data** removes everything in the table above: your trips and their history, the
  small trip record used to resume after a restart, your settings, your location consent (the
  location notice is shown again), the crash report, the map tiles the app saved and its
  temporary files.

Both ask you to confirm first. Neither is available while a trip is running or waiting to resume
after a restart: end the trip first, so that an alarm you set is never lost. If something cannot
be removed at once, Kairos says so and tries again the next time it starts. Erasing does not
change Android's own location permission; you can turn that off in your phone's settings. You can
also clear the app's storage (Android Settings › Apps › Kairos › Storage › Clear storage) or
uninstall Kairos. A crash report can also be deleted alone in Settings › Diagnostics › Crash
reports.

A crash report leaves your phone only if you choose to share it yourself, through Android's
share menu, with an app and a recipient you pick.

## 3. Location

**What and when.** Kairos asks for location permission (precise, or approximate if you prefer)
only after showing a notice that explains which features use location. It uses your location:

- while the app is open on screen, to show where you are, and to bias place search to your area;
- during a trip you start, to measure the straight-line distance to your stops and wake you
  when you are near. During a trip Kairos keeps working when the screen is off or you switch
  apps, shown by an ongoing "trip" notification. Location use stops when the trip ends;
- during a trip with turn-by-turn guidance on, to follow your progress along the route.

Kairos never requests background location ("Allow all the time"), and never collects location
when no trip is running and the app is not in use.

**Your choice.** You can say "Not now" to the notice, deny the permission, or withdraw your
consent later in Settings › Privacy › Location consent (after ending any running trip). Without
location you can still browse the map, change map styles and search for places.

The arrival alarm itself is worked out on your phone. Your position during a trip is not sent
anywhere for the alarm to work.

## 4. Data that leaves your phone, and who receives it

All of these connections use encrypted HTTPS.

### 4.1 Kairos's server (the "gateway")

Kairos runs one small server, at `whisperingorion.duckdns.org`, hosted on a rented cloud
server (Oracle Cloud Infrastructure, Mumbai region, India). The app sends it requests only when
you use these features:

| Feature | What the app sends | Where the server forwards it |
| --- | --- | --- |
| Place search | The text you typed; if your location is known, your area rounded to about 1 km; your language; the travel mode as a category (for example "rail") | Photon, a search service run by komoot (photon.komoot.io) |
| Road route preview | The start and end points | The OpenStreetMap routing service run by FOSSGIS e.V. (OSRM, routing.openstreetmap.de) |
| Errand order and road line | Your current position (if known) and your stops' positions, and the travel mode | FOSSGIS's OSRM routing service |
| Turn-by-turn guidance (walking, cycling or driving) | Your current position, your remaining stops' positions, and the travel mode | FOSSGIS's Valhalla routing service (valhalla1.openstreetmap.de), or its OSRM service as a fallback |

The app never sends stop names, notes, checklists, alarm details, a trip ID, an account or a
device identifier. Requests carry positions in the request body, never in the web address.

**What the server does with them.** Before anything is cached or forwarded, the server rounds
positions: route and guidance points to 4 decimal places (about 11 m), the search area to 2
decimal places (about 1 km). It forwards the rounded request from its own address, so the
search and routing services do not see your IP address. They receive only the request itself.

**What the server keeps.**

- *Answers cache:* to avoid repeating identical requests to the free services, the server keeps
  recent answers in memory, keyed by the rounded positions or the search text, for up to 10
  minutes (search, routes, errand orders, guidance) or 60 minutes (looking up an address for a
  point, a function the current app does not use). The cache is not linked to you or your
  device and is lost when the server restarts.
- *Rate limits:* to share the free services fairly, the server counts requests per sender for
  one minute (and one hour for guidance). It keeps only a scrambled one-way hash of the sender's
  IP address, in memory, with a random key that changes whenever the server restarts.
- *Server logs:* the gateway's log lines record the request type, the result code and how long
  it took. They contain no positions, no search text and no IP address. The log is capped at
  three files of 10 MB each (about 30 MB at most), and the oldest lines are overwritten. The web
  server in front of the gateway keeps no access log and no error log, so a sender who is refused
  for sending too many requests, or whose connection fails, is not recorded. No IP address is
  written to any log.

### 4.2 The search and routing services

Photon (komoot) and FOSSGIS's routing servers are independent, free OpenStreetMap services,
each with its own terms and privacy practices. They receive only the rounded request from
Kairos's server, as described above, and may keep it in their own server logs. See
[komoot's privacy policy](https://www.komoot.com/privacy) and
[FOSSGIS's routing server information](https://routing.openstreetmap.de/about.html).

### 4.3 Map, terrain and configuration downloads (direct from your phone)

Like any web request, these reveal your IP address and the request to the service you contact:

| Service | What your phone requests | Notes |
| --- | --- | --- |
| OpenFreeMap (tiles.openfreemap.org) | The map tiles for the area shown on screen | Its [privacy policy](https://openfreemap.org/privacy/) says its access logs do not contain IP addresses and are deleted after 7 days |
| Terrain Tiles on Amazon Web Services (elevation-tiles-prod.s3.amazonaws.com) | Elevation tiles for the area shown, for the hillshade in some map styles | A public open-data bucket ([AWS Open Data](https://registry.opendata.aws/terrain-tiles/)) |
| GitHub Pages (vedantjoshi23.github.io) | A small configuration file that tells the app which server and map addresses to use | No personal data is sent; GitHub sees the request as for any web page |

Because the map shows the area you are looking at, these services can infer which area is on
screen from the tiles requested.

### 4.4 Your phone's own services

Kairos gets location fixes through Google Play services' location provider on your phone, and
speaks guidance with your phone's text-to-speech engine. Those are parts of your phone's
system, governed by your phone's settings and Google's terms, not by Kairos.

## 5. What Kairos does not do

- No accounts or sign-in. There is nothing to register.
- No advertising, no advertising SDKs, no analytics or tracking SDKs, no crash-reporting
  service.
- No selling, renting or trading of any data.
- No use of your data to build profiles.

## 6. Children

Kairos is not directed at children. Its Play target audience is adults (18 and over). It does
not knowingly collect data from children.

## 7. Security

Data stored by Kairos stays in the app's private storage, which other apps cannot read, and is
excluded from cloud backup and from transfer to a new phone. Every network connection the app makes uses HTTPS; the app refuses
plain HTTP. Kairos's server keeps no positions and no IP addresses in its logs, and no
user-linked records.

## 8. Your choices and rights

- **Location:** decline, deny the permission, or withdraw consent in Settings › Privacy.
- **Delete your data:** in Kairos, Settings › Privacy › Delete trip history or Erase all data
  (section 2), or clear the app's storage, or uninstall the app. Kairos's server holds no data
  linked to you; its short-lived caches and rate-limit counters expire by themselves within the
  times given above, and its logs hold no IP address.
- **Questions or requests:** e-mail {{OPERATOR_EMAIL}}.

## 9. Changes to this policy

If what Kairos does with data changes, this page is updated before the app version that makes
the change is released, and the effective date above changes. A change that uses location for
a new purpose is also shown in the app before it applies.

---

## Notes for the owner (remove before publishing)

Code references for each claim (m8/slice-1, 2026-12-15):

- On-device data: `feature/trip/data/.../TripDatabase.kt` (trip, stop, checklist_item, alarm;
  ended trips are deactivated, never deleted), `bootrecord/BootRecordStore.kt` (labels only, no
  coordinates), DataStores in `MapSettings.kt`, `AlarmDefaultsStore.kt`, `CommuteModeStore.kt`,
  `ConsentStore.kt`, `CrashGuard.kt` (`last_crash.txt`, shared only via the share sheet).
  In-app deletion (FEAT-LOCAL-ERASURE): `app/.../erasure/LocalErasure.kt` (persisted request,
  per-part confirmation, resume on start, refused while a trip is armed), the parts in
  `AndroidErasure.kt`, `feature/trip/data/TripErasure.kt`, `ConsentStore.eraseAll`,
  `feature/map/platform/MapCaches.kt`, and the rows in `settings/ErasureSettings.kt`.
  `android:allowBackup="false"`, `dataExtractionRules` (cloud backup and device transfer exclude
  every domain) and `fullBackupContent="false"` in `app/src/main/AndroidManifest.xml`; the
  databases delete with `secure_delete` and a truncating checkpoint. No LocationFix log exists.
- Location: manifest removes `ACCESS_BACKGROUND_LOCATION`; `TripService` is
  `foregroundServiceType="location"`, started from the user's Start action;
  `DisclosureScreen.kt` (v1.1.0 wording, KC-242); withdrawal in `settings/SettingsScreen.kt`.
- Requests: `core/config/GatewayTransport.kt` (HTTPS only, no query string), `GatewayPlaces.kt`
  (bias coarsened on device to 2 decimals in `PlaceSearch.kt`), `GatewayRoutePort.kt`,
  `GatewayGuidancePort.kt`; gateway `Model.kt`/`GuidanceModel.kt` (strict bodies, points and
  profile only).
- Gateway: `Cache.kt` (`Coarse`: 2 and 4 decimals), `Providers.kt` (search, boost, route, trip
  caches 10 min; reverse 60 min), `Guidance.kt` (10 min), `Limits.kt` (`ClientKeys`: salted
  SHA-256, per-process salt), `Server.kt` (`AccessLog`: method, known path, status, duration),
  `logback.xml`, `Config.kt` (providers, User-Agent). Deployment checked on the VM: nginx vhost
  `access_log off`; since the owner's decision of 2026-12-15 the Kairos nginx site writes no
  error log either (KC-262, superseding KC-258's finding), and the gateway container runs with
  `--log-opt max-size=10m --log-opt max-file=3` (json-file, 30 MB at most, no IP or
  coordinates); host is OCI `ap-mumbai-1`.
- Third parties: `docs/pages/bootstrap.json`, `Bootstrap.kt` (bootstrap URL).

Open findings are listed in EVD-093 (KC-256 to KC-261) and EVD-094. The in-app "Privacy policy"
link now points to `https://vedantjoshi23.github.io/kairos/privacy/` (`Links.PRIVACY_POLICY`;
it is a 404 until the page is published at release: docs/release/RELEASE-CHECKLIST.md, Part C);
that URL goes into Play Console too.
