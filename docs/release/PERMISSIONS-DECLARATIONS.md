<!--
DRAFT. Play Console declarations for every sensitive permission or API in the merged manifest
of the first release (m8/slice-1, 2026-12-15). Prepared by the owner proxy (ADR-0001); the
owner files them. Policy sources were read on 2026-12-15 and are listed at the end; Play's
help pages carry no last-updated date, so re-read each one on the day of submission.
Evidence: EVD-093.
-->

# Kairos: Play permission and API declarations

## 0. What the manifest actually declares

Merged from `android/app/src/main/AndroidManifest.xml` and
`android/feature/trip/platform/src/main/AndroidManifest.xml` (no other module declares
permissions):

| Permission / API | Protection | Play declaration needed? | Section |
| --- | --- | --- | --- |
| `INTERNET` | normal | No | |
| `ACCESS_NETWORK_STATE` (offline pill, UX-18; reads whether a validated network exists, nothing more) | normal | No | |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | runtime | No form, but the prominent-disclosure and Data safety rules apply | 3 |
| `ACCESS_BACKGROUND_LOCATION` | | **Not requested**: removed with `tools:node="remove"`, and CI fails the build if it appears (Law 3) | 3 |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`; `TripService` `foregroundServiceType="location"` | normal | **Yes: foreground service declaration** | 1 |
| `USE_FULL_SCREEN_INTENT` | special app access (Android 14+) | **Yes: full-screen intent declaration** | 2 |
| `POST_NOTIFICATIONS` | runtime (Android 13+) | No form | 4 |
| `RECEIVE_BOOT_COMPLETED` (`BootReceiver`, also `LOCKED_BOOT_COMPLETED`, direct-boot aware) | normal | No form | 5 |
| `VIBRATE`, `WAKE_LOCK` | normal | No | |
| Exact alarms (`SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`) | | **Not used.** The watchdog uses the inexact `AlarmManager.setAndAllowWhileIdle` (`boot/Watchdog.kt`); no exact-alarm permission is declared, so the exact-alarm policy does not apply | 6 |

Target SDK 35, min SDK 26 (`app/build.gradle.kts`).

## 1. Foreground service: type `location`

**Where:** Play Console › App content › Foreground service permissions.

**What Play asks** (Play help 13392821 and its April 2026 preview 16965181): for each type, a
description of the functionality, the user impact if the task is deferred or interrupted, a
link to a video showing how the user triggers the feature, and a use case from Play's list.
The location type's listed use cases are "User-initiated location sharing" and "Navigation
(for example, continuing driving navigation in maps, ride tracking for ride share)". Play's
location policy (9799150) also requires that the service "be initiated as a continuation of an
in-app, user-initiated action" and "be terminated immediately after the application completes
the intended use case".

**Use case to select:** **Navigation.**

**Functionality description (draft, ≤ 500 characters):**

> Kairos's trip session follows the user to a destination or a list of errand stops that the
> user chose, shows the live distance to the next stop, optionally gives turn-by-turn voice
> guidance, and sounds an alarm when the user gets close. The user starts it with "Start trip"
> and can end it at any time from the app or the notification. It ends by itself once every
> alarm has rung and been dismissed. The ongoing notification is shown the whole time.

**User impact if deferred or interrupted (draft):**

> The trip's alarm is the reason the user started the session, often while asleep on a bus or
> train. If location updates stop, the user is not woken at their stop and misses it. Kairos
> detects lost location and an interrupted session and raises a loud alert, but it cannot wake
> the user at the right place without location.

**How the code meets Play's conditions:**

- Started only from a user action: `MainActivity` calls `startForegroundService` from the
  Start trip action; `TripService` calls `startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)`
  at once (`TripService.kt` lines 157 and 354).
- Ended when the use case completes: `TripService.finish()` stops the service and removes the
  notification when the user ends the trip or the last alarm is dismissed (Law 2 session). After
  3 hours without progress the user is asked whether they are still travelling (R24,
  `TripSession.STALE_AFTER_MS`).
- After a reboot, `BootReceiver` raises an alert asking the user to resume; it does not restart
  location on its own (R25; see section 5).
- No background location permission (section 3).

**Video (≤ 30 s is a safe length; STD-COMPLIANCE rule 1: a real trip with the real service, never
the demo):**

1. Open Kairos on the map; search a place, or long-press the map, and choose it.
2. Set the alarm distance and tap Start trip. The "trip" notification appears.
3. Press Home: show the notification with the live distance, and guidance if on.
4. Move toward the stop (a real short walk or drive) until the alarm rings on the lock screen.
5. Dismiss the alarm: the trip ends and the notification disappears.

Record on a phone, upload as an unlisted YouTube video, paste the link. The owner records it
(real movement is needed; the movement simulator is a debug-only feature and must not appear).

**RISK F1 (high, dated): geofencing leaves the approved FGS use cases.** Play's April 2026
preview (16965181) says: "We're removing geofencing as an approved foreground services use
case. Developers can instead use the Geofence API for this use case", effective
**January 27, 2027**. An arrival alarm is, in function, a proximity trigger. A reviewer who
reads "wake me when I'm near" as geofencing could reject the declaration, and an app updated
after that date could be told to move to the Geofence API, which cannot meet Law 1 (Android
batches and delays geofence transitions, and nothing tells the app when one is missed).
*Mitigations:* (a) declare **Navigation**, which is what the session is: user-started, with a
live distance display, a route line and optional turn-by-turn guidance, ended when the trip
ends; (b) make the video show the navigation screen and guidance, not only the alarm; (c) never
describe the feature as a "geofence" in the listing, the declaration or the app; (d) if Play
still refuses, the fallback is an appeal arguing active trip tracking, and failing that an
owner decision on the product (no code path makes the Geofence API meet Law 1). **Escalated to
the owner.**

## 2. Full-screen intent (`USE_FULL_SCREEN_INTENT`)

**Where:** Play Console › App content › Full-screen intent.

**Policy** (13392821, 16965181): from January 22, 2025, for apps targeting Android 14+, "only
apps whose core functionality is a high-priority use case of setting an alarm or receiving
phone or video calls will be automatically granted" the permission. Others must ask the user
and "degrade gracefully" if denied. The declaration has been required since May 31, 2024.

**Declaration to file:** **Yes, the app's core functionality is setting an alarm.**

**Argument for eligibility:** Kairos's headline function, named first in the listing, is an
alarm the user sets: a location-triggered arrival alarm, with a tone, vibration, name, snooze
and dismiss, which must wake a sleeping user on a lock-screen phone (Law 1, Law 14). The full-
screen intent is used only for alarm alerts (arrival, location lost, trip interrupted;
`Alerts.kt` lines 417 and 496, `CATEGORY_ALARM`), never for promotions or other notices.
Without it, the app's main purpose fails: a heads-up notification does not wake a user whose
phone is locked in a pocket.

**RISK F2 (medium): Play may read "alarm" as clock alarms only.** Play's wording is "setting an
alarm"; it does not say clock-time alarms only, but anecdotal rejections exist for apps whose
main purpose a reviewer judged not to be an alarm. *Mitigations:* the listing's name, short
description and first screenshots lead with the alarm (STORE-LISTING.md); the declaration
text above. *Fallback already in the code:* if the permission is not granted, Kairos still
posts the alarm notification at maximum priority on the alarm channel with sound and vibration
(`Alerts.kt`: `setFullScreenIntent` only when available), trip pre-flight warns the user
(`Policies.kt` `PreflightItem.FULL_SCREEN_INTENT`, a warning, not a block), and a shortcut opens
Android's "Full-screen notifications" setting (`AppActions.kt`,
`ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`). This is the "degrade gracefully" Play asks for, so
a refusal of the automatic grant does not block release; it means users must turn the setting
on. **Escalated to the owner** as a store-policy risk.

## 3. Location (foreground only)

**No background location declaration is filed:** `ACCESS_BACKGROUND_LOCATION` is never
requested (Law 3), so the background-location form does not appear.

**Prominent disclosure** (User Data policy 10144311; location policy 9799150): shown in normal
use before the runtime prompt, uses the word "location", lists the features, needs an
affirmative action, and treats leaving the screen as "Not now". `DisclosureScreen.kt` (v1.1.0 wording
reviewed in KC-242, narrowed by FEAT-LOCATION-CONSENT v1.2.0, KC-268) says "Kairos uses your
location", lists arrival alarms, locate me, and road routes and turn-by-turn guidance (naming the
server and the OpenStreetMap routing service), states "During a trip you start, Kairos collects location even
when the app is closed or not in use, until the trip ends. It never collects location in the
background otherwise.", and has Continue and Not now (system back is Not now).

Why the trip-time wording matters: location reached through a foreground service started by
the user is "while in use" for Android, but Play's location policy says that if foreground-
service use "is equivalent to background location", the background rules apply. The
disclosure already uses Play's "when the app is closed" phrasing, so it meets the stricter
reading too.

**Finding F3 (low): the disclosure names two features this release does not have.** Parking
and the exploration map are not built (FEAT-CODEX-PARKING, FEAT-EXPLORE-REVEAL). Naming an
unbuilt feature does not under-disclose, but a reviewer could ask where they are. *Mitigation:*
before release, either remove those two rows (a text-only change to the Frozen v1.1.0 copy,
which needs a FEAT-LOCATION-CONSENT patch and the proxy's review) or leave them and never show
them in the listing. Recommended: remove them in the release build; the rows come back with
the features. Not escalated (no Law changes; the proxy can review the patch).
*Closed 2026-12-15:* the rows are removed (DIV-021) and the owner proxy ratified it as
FEAT-LOCATION-CONSENT v1.2.0 (KC-268); `DisclosureVersion.CURRENT` stays 2.

## 4. Notifications (`POST_NOTIFICATIONS`)

No Play form. Requested at runtime with the location permissions on Android 13+
(`AppActions.kt`). Trip pre-flight blocks a trip if notifications are off (`Policies.kt`,
`Severity.BLOCK`), because the alarm cannot be shown. Store listing and Data safety need no
entry.

## 5. Boot completed (`RECEIVE_BOOT_COMPLETED`)

No Play form. `BootReceiver` (direct-boot aware, `LOCKED_BOOT_COMPLETED` and `BOOT_COMPLETED`)
checks the device-protected trip record and, if a trip was armed when the phone shut down,
rings a "trip interrupted" alert so the user can resume (R25, Law 1). It does not start
location tracking by itself. No `FOREGROUND_SERVICE` start from boot is made without the user,
so Android 14's boot restrictions on location FGS starts are not engaged. Exported because the
system must reach it; it filters only the two boot actions.

## 6. Exact alarms

Not used; nothing to declare. If a future change needs exact timing, `USE_EXACT_ALARM` is
reserved by Play for clock/alarm-clock and calendar apps and `SCHEDULE_EXACT_ALARM` is denied
by default on Android 14+; that would need a new proxy review.

## 7. Other App content items (no permission, same page)

| Item | Answer |
| --- | --- |
| Privacy policy | The hosted URL of `PRIVACY-POLICY.md` (not yet published; see finding F4) |
| Ads | No ads |
| App access | All functionality is available without special access (no login) |
| Content rating | See STORE-LISTING.md |
| Target audience | 18 and over only (R23) |
| News app | No |
| Government app | No |
| Financial features | None |
| Health | None |
| Data safety | See DATA-SAFETY.md |

**Finding F4 (blocker): the in-app privacy link.** `settings/SettingsGraph.kt` sets
`Links.PRIVACY_POLICY = "https://github.com/VedantJoshi23/kairos"`, the repository, not a
policy. Play requires the policy at an active public URL linked in Play Console, and the in-app
link should open the same page. *Mitigation:* the owner chooses the hosting (GitHub Pages under
`vedantjoshi23.github.io/kairos/privacy` is the obvious fit, ADR-0009) and then the link
constant is changed in a code commit. Not done here: publishing to Pages is outside this task.

## 8. Rejection risks, ranked

| ID | Risk | Likelihood | Mitigation | Owner? |
| --- | --- | --- | --- | --- |
| F1 | FGS location declaration read as geofencing, and the 2027-01-27 removal | Medium now, higher after 2027-01-27 | Declare Navigation; video shows the navigation screen; never say "geofence" | Escalated |
| F2 | Full-screen intent not auto-granted | Medium | Listing leads with the alarm; graceful fallback already built | Escalated |
| F4 | Privacy policy link is the repo | Certain if unfixed | Host the policy; change `Links.PRIVACY_POLICY` | Escalated (hosting, identity) |
| F5 | Play requires the developer's public contact details on the listing; FOSSGIS terms require an operator e-mail on the store listing and the website (KC-249) | Certain | `{{OPERATOR_EMAIL}}` filled at release | Escalated |
| F3 | Disclosure names parking and exploration map | Closed | Rows removed (DIV-021); ratified as FEAT-LOCATION-CONSENT v1.2.0 (KC-268) | Proxy |
| F6 | FOSSGIS terms forbid high-traffic and commercial use, and FOSSGIS may withdraw permission; Play-scale guidance could exceed fair use | Low at launch | Caps already in the gateway (4/min, 30/h guidance; 1 req/s shared pace); watch `/metrics`; self-host or a paid router needs the owner (Law 7) | Escalated (watch item) |

## Sources (read 2026-12-15)

- Play Console Help 13392821, "Understanding foreground service and full-screen intent
  requirements": https://support.google.com/googleplay/android-developer/answer/13392821
- Play Console Help 16965181, "Preview: Understanding foreground service and full-screen intent
  requirements" (April 2026 policy updates): https://support.google.com/googleplay/android-developer/answer/16965181
- Play Console Help 9799150, location permissions policy:
  https://support.google.com/googleplay/android-developer/answer/9799150
- Play Console Help 10144311, User Data policy:
  https://support.google.com/googleplay/android-developer/answer/10144311
- Android Open Source Project, "Full-screen intent limits":
  https://source.android.com/docs/core/permissions/fsi-limits
- FOSSGIS terms (KC-249, EVD-089): https://fossgis.de/arbeitsgruppen/osm-server/nutzungsbedingungen/
