<!--
DRAFT. Answers for Play Console › App content › Data safety, for the first release built from
m8/slice-1 (2026-12-15). Prepared by the owner proxy (ADR-0001); the owner enters them in Play
Console. Definitions quoted from Play's Data safety help (answer 10787469, read 2026-12-15,
change log last dated 2023-12-05). Evidence: EVD-093.
Updated 2026-12-15 for the owner's decisions: in-app local erasure is built (the deletion answer
is now "Yes"), and the server keeps no IP address in any log.
Rule used throughout: where a reading of Play's definitions is uncertain, declare more, not
less. Over-declaring costs a line on the listing; under-declaring is a policy violation.
-->

# Kairos: Data safety form answers

## Definitions used (Play, answer 10787469)

- **Collect:** "transmitting data from your app off a user's device". This includes data sent to
  the developer's own server (Kairos's gateway) and data sent by libraries in the app.
- **Share:** "transferring user data collected from your app to a third party". Exemptions:
  service providers processing "on behalf of the developer", legal purposes, user-initiated
  transfers the user expects, and fully anonymised data.
- **Ephemeral:** "accessing and using it while the data is only stored in memory and retained
  for no longer than necessary" to serve the request.
- **Precise location:** an area under 3 km². **Approximate location:** 3 km² or more.
- **Optional:** every user can choose not to provide the data and still use the app.

## Section 1: Data collection and security

| Question | Answer | Reason (code) |
| --- | --- | --- |
| Does your app collect or share any of the required user data types? | **Yes** | Location and search text are sent to the gateway (`GatewayPlaces.kt`, `GatewayRoutePort.kt`, `GatewayGuidancePort.kt`) |
| Is all of the user data collected by your app encrypted in transit? | **Yes** | `GatewayTransport.kt` refuses any non-HTTPS URL and any query string; `HttpsBootstrapFetcher.kt` is HTTPS only; `BootstrapConfig` accepts only `https` tile and DEM URLs; nginx serves the gateway on 443 only (port 80 redirects); the gateway calls every provider over HTTPS (`Config.kt`) |
| Which account creation methods does your app support? | **My app does not allow users to create an account** | No sign-in is built; FEAT-ACCOUNT-SYNC is not in this release (DIV-012) |
| Do you provide a way for users to request that their data is deleted? | **Yes**: in the app. Settings › Privacy › "Delete trip history" and "Erase all data" (each with a confirmation). Enter the privacy policy URL as the page that describes it (policy §2 and §8). The form also asks for a web link for deletion requests: Kairos has no accounts, so use the same policy page, which says the server holds nothing linked to a person | In-app erasure is built (FEAT-LOCAL-ERASURE; `LocalErasure`, EVD-094, KC-263): it removes trips, stops, notes, checklists and alarms, the trip summary, the device-protected restart record, settings, location consent, the crash report, the saved map tiles and temporary files, confirming each part, resuming after a crash, and refusing while a trip is running (Law 1). The gateway holds nothing linked to a user: answers caches expire in 10 min (60 min for reverse lookups, not used by the app) and rate-limit counters hold a salted hash of the IP for 1 min or 1 h, in memory (`Cache.kt`, `Providers.kt`, `Guidance.kt`, `Limits.kt`); its logs hold no IP address (below). There is nothing to look up and delete for a person. |

Note for the owner: Play's deletion questions are written for apps with accounts. Kairos has
none, so the in-app erasure is the honest "Yes". If the console insists on an account-deletion
web URL, say that the app has no accounts and point at the policy page.

## Section 2: Data types

### Location › Precise location: **Collected: Yes. Shared: Yes.**

| Question | Answer | Reason |
| --- | --- | --- |
| Collected? | **Yes** | The app sends full-precision positions to the gateway for route preview (`/v1/route`), errand order and road line (`/v1/route/multi`) and guidance (`/v1/route/guidance`). The gateway rounds them only after receipt (`Cache.kt` `Coarse.point`, 4 decimals, about 11 m). The search bias is rounded on the device to 2 decimals (`PlaceSearch.kt`), a cell of about 1.2 km² at the equator, which is still under Play's 3 km² line, so it is "precise" too. |
| Shared? | **Yes** | The gateway forwards rounded points to FOSSGIS (OSRM, Valhalla) and the rounded search area to komoot (Photon). These are independent public services with their own terms, not service providers under contract acting on Kairos's instructions, so the service-provider exemption is not claimed. The anonymous-data exemption is not claimed either: a route from a rounded origin is not "fully anonymized" (a home-to-work pair can identify a person). |
| Processed ephemerally? | **No** | The gateway keeps answers in memory for up to 10 minutes keyed by the rounded points (`Providers.kt` route and trip caches, `Guidance.kt`). That is longer than "no longer than necessary" for one request. If the owner prefers "Yes", the cache must first stop keying on positions or be cut to the request's lifetime; until then "No" is the accurate answer. |
| Required or optional? | **Optional** | Location needs the in-app disclosure and the runtime permission; "Not now" and a denial leave the app usable for browsing, map styles and search (FEAT-LOCATION-CONSENT §3, J1). Route and guidance requests are made only when the user asks for them. |
| Purposes | **App functionality** only | Search ranking, routes, errand order, guidance. Not analytics, ads, personalisation, fraud prevention or account management. |

### Location › Approximate location: **Collected: Yes. Shared: Yes.**

Declared as well, same answers and purpose as precise location. Reason: a user may grant only
approximate location (the app accepts it and warns in trip pre-flight; `FusedLocationSource.kt`),
in which case what is sent is approximate. Declaring both is the conservative reading.

### App activity › In-app search history: **Collected: Yes. Shared: Yes.**

| Question | Answer | Reason |
| --- | --- | --- |
| Collected? | **Yes** | The search text (3 to 200 characters) is sent to `/v1/search` (`GatewayPlaces.kt`). It can be an address. |
| Shared? | **Yes** | Forwarded to Photon (komoot), same reasoning as location. |
| Processed ephemerally? | **No** | Cached up to 10 minutes keyed by the query (`Providers.kt` `searchCache`, `boostCache`). |
| Required or optional? | **Optional** | Search is user-initiated; the map, alarms (a destination dropped by long-pressing the map) and styles work without it. |
| Purposes | **App functionality** | |

### Every other data type: **Not collected, not shared**

| Category | Answer | Reason |
| --- | --- | --- |
| Personal info (name, e-mail, IDs, address, phone…) | Not collected | No account; stop names, notes and checklists stay on the device (`TripDatabase.kt`); request bodies carry points and mode only (`Model.kt` strict JSON, unknown fields rejected) |
| Financial info, Health and fitness, Messages, Photos and videos, Audio, Files and docs, Calendar, Contacts | Not collected | Not accessed |
| App activity › App interactions, Installed apps, Other user-generated content, Other actions | Not collected | No analytics; user text stays on the device |
| Web browsing | Not collected | |
| App info and performance › Crash logs, Diagnostics | Not collected | `CrashGuard.kt` writes the report to app storage only. It leaves the device only if the user shares it through Android's share sheet, a user-initiated transfer to a recipient the user picks. ACRA (ADR-0009) is not built (DIV-012). |
| Device or other IDs | Not collected | No advertising ID, Android ID or install ID is read or sent. The gateway uses the connection's IP address only as a salted, in-memory hash for one-minute and one-hour rate limits (`Limits.kt`); Play has no IP data type, and the IP is not used to derive location. |

### Libraries

- **MapLibre Android 11.8.8**: fetches tiles from the URLs the app gives it (OpenFreeMap, Terrain
  Tiles); no telemetry in MapLibre. Tile requests reveal the viewed area to OpenFreeMap and AWS.
  That is not the user's location as such, and is covered in any case by the location
  declarations above and named in the privacy policy (§4.3).
- **Server logs (owner decision 2026-12-15; KC-262):** the nginx site keeps no access log and no
  error log, and the gateway container's log is capped at 3 files of 10 MB (about 30 MB at most,
  no IP address, no positions, no search text). Nothing in a log is user data, so no log needs a
  retention answer beyond the cap, and the IP is still used only as a salted in-memory hash for
  rate limits.
- **Google Play services location 21.3.0**: delivers fixes from the system's fused provider. No
  Play disclosure page for this library was found on 2026-12-15 (Google's page covers only the
  base, basement, oss-licenses and tasks SDKs, which "don't collect any end-user data"). Owner
  action before submitting: check the library's entry in Play's SDK Index or Google's
  dependency table; if Google says it collects data for the app, add it here.
- No ads, analytics, crash-reporting or attribution SDK (Law 8; CI dependency denylist
  `tools/check_dependency_denylist.py`).

## Section 3: Security practices shown on the listing

| Item | Answer |
| --- | --- |
| Data is encrypted in transit | Yes |
| You can request that data be deleted | Yes (Section 1: in-app erasure) |
| Committed to follow the Play Families Policy | No (not a children's app; target audience 18+, R23) |
| Independently validated against a global security standard | No |

## What the listing will say

"This app may share these data types with third parties: Location, App activity" and "This
app may collect these data types: Location, App activity", both for App functionality,
optional, encrypted in transit.

## Release gate

Re-check this form whenever a release adds: accounts or sync (account identifier, Play
Integrity and Credential Manager device-integrity data to Google, ADR-0008), ACRA crash upload
(crash logs), a LocationFix log, or any new endpoint or provider (STD-COMPLIANCE rule 3).
