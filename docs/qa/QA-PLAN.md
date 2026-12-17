# Kairos manual QA plan

For the owner to run by hand on the phone (Nothing A142) or an emulator, with no agent involved.

**Build under test:** commit `e9dace1` (CI run 48752912280, all jobs green). This build fixes the issues found in the earlier `7144518` build. Install it before running this plan.

**After a newer build:** re-run the sections its changes touch, plus §0 and §13.

**How to report:** for each check, mark **P** (pass), **F** (fail) or **S** (skipped). For every F, write one line: what you did, what you expected, what happened, plus a screenshot.

**Crash reports:** if a crash happens, Settings › Diagnostics › Crash reports › Copy. Paste the text into the issue or message.

## Fixed in this build: please confirm

| ID | Was | Now (check it) | Where |
|---|---|---|---|
| F1 | "Open Kairos to resume" after a kill crashed, and the trip was lost; a false "interrupted" alarm followed | Resume restores the trip; no false alarm afterwards | §8.3 |
| V1 | Alarm vibration was not marked as an alarm | Vibrates in silent mode and DND | §8.5, §8.6 |
| F2 | Out-of-order stop: the detail named the wrong stop | "Within … of C" when C rings | §6.6 |
| F3 | The crash sheet reappeared after Dismiss | Stays dismissed | §0.4, §9.6 |
| F4 | Settings status-bar icons were invisible in light theme | Readable | §9.1 |
| F5 | Landscape trip layout overlapped | Cards scroll within half the screen | §11.3, now testable in landscape |
| K1 | The simulator stopped at the first stop | Drives A, then B, then C, waiting while each alarm rings | §6 |
| K2 | With Kairos open, the alarm was only a banner | The alarm screen opens by itself | §4.4 with the phone unlocked |
| K3 | The notification's End trip ended at once | Asks "End this trip?" while alarms are armed | §6 |
| K4 | After a snooze, the card said "All alarms have rung" | "Snoozed · rings again soon"; after Arm anyway, "Rings near the stop (about X m)" | §4.6, §5 |
| | Mode chips: "Cycle" wrapped | Switches to 2×2 instead | §2.1 |
| | Skin picker | Has a Done button and stays open to compare | §1.1 |
| | Pin hidden behind its card | Map eases so the pin shows | §4.1 |
| | Alarm editor | "Phone alarm sound" is second in the list | §4.2 |
| | Distance dialog | The keyboard no longer covers Done | §4.3 |

## Still known in this build

- **Force stop gives no alert** (Android limit, TD6), as §8.11 says.
- **Not built yet:** "Done here" on the alarm screen (it's in the stop list), editing a stop's alarms mid-trip, adding a stop from the Codex (the Codex isn't built, DIV-018), turn-by-turn.

## Before you start

1. Battery above 30%. Settings › Apps › Kairos › Battery: note whether it's "Unrestricted" or "Optimised" (record it; test both if you can).
2. Alarm volume above 0. Note the ringer mode (sound, vibrate or silent).
3. For trips without travelling, use **Developer · simulate** on the trip card, at 30, 100 or 300 km/h. It's debug-build only.
4. Use pins near you, a few hundred metres apart. You don't need to move for simulated trips.

## 0. Launch (2 min)

- [ ] 0.1 Cold start: the Ink splash with the ring icon appears, then the map within about 2 s. No white flash.
- [ ] 0.2 No onboarding wall: the map is usable at once.
- [ ] 0.3 Top row: skin pill, mode button, Settings. Nothing overlaps.
- [ ] 0.4 No crash sheet appears (unless a crash really happened).

## 1. Map and skins (5 min)

- [ ] 1.1 Skin pill › picker shows 4 cards; each one switches the map live without moving the camera.
- [ ] 1.2 Swipe the skin pill left and right: it cycles skins.
- [ ] 1.3 Cube 3D and Vertical Night: the 2D/3D button tilts and flattens the map. Terrain Sepia and Tactical Grid have no 2D/3D button.
- [ ] 1.4 Zoom in as far as possible in a city: the map never goes blank.
- [ ] 1.5 No country or state border lines at any zoom.
- [ ] 1.6 The "i" plus "© OpenStreetMap" are visible at the bottom left in every state (idle, pin card, trip, picker).
- [ ] 1.7 Rotate the map: a compass appears; tapping it returns to north.

## 2. Travel mode (3 min)

- [ ] 2.1 If no mode was ever chosen, the first long-press shows "How are you travelling?" with 4 chips, none preselected.
- [ ] 2.2 After choosing, the mode button shows that mode, and its menu changes it.
- [ ] 2.3 The arm form opens on your mode, with hints: "Suggested … for rail …", "Counts as arrived within 500 m …" (100 m for Walk and Cycle), and an info icon explaining GPS-loss speeds.

## 3. Location notice and permissions (2 min)

Withdraw consent first: Settings › Privacy › Location consent › Withdraw.

- [ ] 3.1 Locate-me shows the full-screen "Kairos uses your location" notice, which names arrival alarms, locate me, parking and exploration. Continue and Not now are both visible without scrolling.
- [ ] 3.2 Not now: the map stays usable and the "Location off · Enable" chip appears.
- [ ] 3.3 Continue: Android's permission prompt appears next, then notifications. Grant both.

## 4. Single-stop trip with a custom alarm (5 min)

- [ ] 4.1 Long-press a spot about 600 m away; the pin card shows distance and coordinates.
- [ ] 4.2 Wake me here › the alarm card's details row: set a name ("Home station") and a note ("Grab the bag"), pick Beacon, and preview it. The preview plays and stops by itself.
- [ ] 4.3 Choose an alarm distance of 300 m, then Start. The trip card shows distance and next alarm. The notification reads "Trip to …" with the distance.
- [ ] 4.4 Simulate at 30 km/h and lock the phone: the full-screen alarm turns the screen on with "Home station · …", the note, and the Beacon tone looping.
- [ ] 4.5 Dismiss: the sound stops, and the trip ends (it was the last alarm).
- [ ] 4.6 Repeat, choosing Snooze: silence, then it re-rings about 2 min later.

## 5. "Arm anyway" (3 min)

- [ ] 5.1 Walk mode: pin about 300 m away with a 1 km alarm. The "You're already within 1 km" dialog appears; choose **Arm anyway**.
- [ ] 5.2 It does **not** ring straight away while you're standing still.
- [ ] 5.3 Simulate toward the pin: it rings at about 100 m (about 500 m in Road or Rail mode).

## 6. Your shopping errand (10 min)

- [ ] 6.1 Long-press A › **Add stop**: name "A", items x and y, one 300 m alarm. Repeat for B (z) and C (w, g), with the stops about 400–800 m apart.
- [ ] 6.2 Plan sheet: numbered stops (also numbered on the map). Reorder works, edit works, and remove asks to confirm when the stop has items.
- [ ] 6.3 Start: the notification reads "Errand · 3 stops · next: A, …".
- [ ] 6.4 Simulate to A, locked or screen off. The alarm screen shows A's name, "Within 300 m of A", and x and y as checkboxes. Tick x on the alarm screen.
- [ ] 6.5 Dismiss A: **the trip continues** and B is still armed (trip card and notification).
- [ ] 6.6 Simulate again (K1) toward the next stop. Go to C before B if you can, by long-pressing to move or by simulating from a different side: C rings while B stays armed.
- [ ] 6.7 Two stops about 150 m apart, both 300 m alarms: standing between them shows "2 alarms ringing" with a card each. Dismissing one keeps the other ringing.
- [ ] 6.8 Stops and checklists (trip card): ticking items and "Done here" (with its confirmation) work during the trip.
- [ ] 6.9 Long-press the map during a trip: "Add stop here?" adds a stop.
- [ ] 6.10 When the last alarm is dismissed, the trip ends and a "Trip ended" card lists anything still to get. Close removes it.

## 7. Mid-trip mode change (2 min)

- [ ] 7.1 During a Rail trip, the trip card shows "Switch to walking". Tapping it changes the mode, and the trip continues.
- [ ] 7.2 The mode button during a trip changes the running trip's mode, and no alarm is lost.

## E5 checks: suggested order and path (5 min)

New in build `3a98658` (slice E5; CI run 48789797369, all jobs green). Plan in a place far from you if you'd rather not show your location.

- [ ] E5.1 Plan 3 stops A, B and C out of order, e.g. A far, B near, C in between. The map draws a dashed amber line through them in the planned order, under the numbered markers. It reads on all 4 skins.
- [ ] E5.2 Plan sheet › **Order and path** › **Suggest order**. The stops reorder (nearest first, from "You" if located, otherwise from the first stop). "Straight-line order (offline)" shows, and the line redraws. The camera doesn't move.
- [ ] E5.3 The sheet lists each leg ("A → B · 1.2 km") and the total, with no time estimate.
- [ ] E5.4 Move a stop by hand: the label goes, and your order stays until you tap Suggest order again.
- [ ] E5.5 With one stop, Suggest order is greyed out with "Add a second stop to get a suggested order."
- [ ] E5.6 Start the trip. The line runs from "You" through the stops still to visit. "Done here" on a stop takes it off the line, and in Stops and checklists it stays in its place, dimmed with a check mark. Suggest order there reorders only the stops left (done stops stay first); the alarms are unchanged.
- [ ] E5.7 Rail mode: the same straight line, labelled "Rail: straight line (no rail routing)". Suggest order says "Straight-line order", without "(offline)".

## Layout rework checks (5 min)

New in the layout-rework build (see EVD-084 for the commit and CI run). Do each in portrait and in landscape.

- [ ] L.1 Top: a search bar across the top ("Search places", or "Search stations and places" in Rail, "Search stops and places" in Road), then the map style pill and Settings (see L.13). Tapping the bar opens search at the top (L.12).
- [ ] L.2 The travel-mode button is at the top of the right rail, above 2D/3D and locate-me; its menu changes the mode. The top row has no mode button.
- [ ] L.3 Search a station: each row has an icon on the left (train, bus, …, or a pin); no row appears twice.
- [ ] L.4 Rail: drop a pin, Preview route ("Rail: straight line …", the distance shown once). Switch the mode to Road: the preview clears and "Preview route" is back. Re-pick the same search result: it starts fresh too.
- [ ] L.5 Start a trip: the bottom shows a small widget (dot, destination, distance and next alarm, a red ✕ and an expand arrow), not the big card. In landscape it sits at the bottom left and leaves the map visible.
- [ ] L.6 Tap the widget: the full card opens (stops, checklists, path, End trip, developer simulate) with a collapse arrow; collapse it again. Rotate while expanded: it stays expanded. In landscape, End trip is visible or reachable by scrolling the card, never cut off.
- [ ] L.7 The ✕ on the collapsed widget opens "End this trip?"; Keep trip keeps it.
- [ ] L.8 During the trip the search bar works (see the S1 checks). Long-press still offers "Add stop here?".
- [ ] L.9 Landscape: the pin card, the arm form and the errand plan sheet are no wider than about half the screen, and their buttons (Wake me here, Start trip, Start plan) are reachable.
- [ ] L.10 With TalkBack: the collapsed widget reads as one line ("Trip active. …"), then "End trip", then "Show trip details". At 200% font size both actions stay on screen.
- [ ] L.11 Arm form with a warning (e.g. battery optimisation on): the first Start shows the warnings and "Check the warnings above, then tap Start anyway."; the second tap starts.
- [ ] L.12 Top search (second round): tap the search bar. The field opens at the very top under the status bar, focused, with the keyboard up; type a station: results list down from the field, the last one reachable by scrolling above the keyboard, the attribution line under them. Pick one: the pin card opens. Open again; system back (or the arrow) closes it. Repeat in landscape: the field and results stay at the left, about half the width.
- [ ] L.13 Map style pill: the top row shows the search bar ("Search" when short), a pill with the layers icon and the style name ("Terrain Sepia ⌄"), and Settings. Swipe left/right across the pill: the style changes (the content nudges with the finger); tap opens the picker. At 200% font the pill sits on its own row under the search bar; in landscape it sits beside Settings. TalkBack: "Map style: …", with Next/Previous map style actions.

## M3 checks: search by travel mode (5 min, needs a connection)

- [ ] M3.1 Mode in the field: open search. Right of the field, before ✕, a mode icon (train, car, bike, walker; a compass before any choice). TalkBack: "Travel mode: Rail. Double-tap to change." Tap it: the four modes; pick Road. The placeholder becomes "Search stops and places", and the rail button on the map shows Road too.
- [ ] M3.2 Rail: type "Andheri" (or a station near you). The station is first, with a tinted train icon; stop and platform rows named like the station come after it, never above it, and other places (the area, the suburbs) are still listed. "Ankleshwar": Ankleshwar Junction first, Udyog Nagar (halt) next.
- [ ] M3.3 Re-rank in place: with Rail results showing, switch to Walk in the field. The same rows reorder at once, with no "Searching…". Switch to Road: bus stops and stations move to the top (a short search may run for Road's extra results).
- [ ] M3.4 Never a filter: in Rail, search a shop or a street. It is still found; only the order changes.
- [ ] M3.5 Flaky network: with mobile data weak, searching in Rail still answers (the extra station query is skipped silently, no error).

## S1 checks: search stops (5 min, needs a connection)

- [ ] S1.1 Plan: search a shop, pick it, tap "Add stop" on its pin card. The stop editor opens with the shop's name filled in (not "Stop 1"). Save; the plan lists it by name.
- [ ] S1.2 Start a trip (one destination or an errand). The search bar is not greyed; tap it: search opens, and the map stops following you.
- [ ] S1.3 Pick a result during the trip: the map moves to it, a marker with its name appears, and the bottom shows its card with "Add as stop N" (N = stops so far + 1) and ✕. There is no "Wake me here" and the trip is still running.
- [ ] S1.4 Tap "Add as stop N": the stop editor opens with the place's name and one alarm. Set the alarm (try 2 alarms), tap Add stop. If you are already inside its distance, "Arm anyway" is asked first. The stop list shows the new stop with its alarms; the trip widget says "stop … of N"; the notification says "N stops".
- [ ] S1.5 The line on the map now goes through the new stop (along roads in Walk, Cycle or Road; straight in Rail), within a few seconds online; "Suggest order" in the stop list offers to reorder with it.
- [ ] S1.6 Walk or simulate to the new stop: its alarm rings like any other stop's.
- [ ] S1.7 Tap locate-me: the map follows you again. Pick a result and tap ✕ (or back) on its card: the card and its marker go, the trip widget is back, nothing was added.
- [ ] S1.8 With 10 stops in the trip: the card's "Add as stop 11" is greyed with "Up to 10 stops per trip".
- [ ] S1.9 TalkBack on the card: "Add <name> to this trip as stop N", then "Close place". At 200% font the add button stays reachable.

## 8. Alarm reliability (the most important section, 30–45 min)

Use real settings: PIN lock on, battery as normal.

- [ ] 8.1 **Background:** start a trip with simulation, then press Home. The alarm still rings (full screen or banner, record which).
- [ ] 8.2 **Swiped away:** start a trip, swipe Kairos from Recents, then simulate before you swipe, or travel for real. The trip notification stays, and the alarm still rings.
- [ ] 8.3 **Killed by Android:** start a trip, then Settings › Developer options › "Background process limit" = "No background processes" and open other apps, or restart the phone. Within about 15 min, "Trip alarm interrupted" rings and repeats. Record the minutes it took. Then tap **Open Kairos to resume**: the trip comes back, and no second "interrupted" alarm follows within 20 min (F1).
- [ ] 8.4 **Restart before unlock:** start a trip, restart the phone, and don't unlock. "Trip alarm interrupted" rings before unlock, listing the stop names.
- [ ] 8.5 **Silent mode:** with the ringer set to silent, an arrival alarm still sounds on the alarm stream. Record whether it **vibrates** (V1).
- [ ] 8.6 **Do Not Disturb** (with alarms allowed): the alarm rings and vibrates. Record the vibration (V1).
- [ ] 8.7 **Lock screen:** with the screen off and PIN-locked, the alarm turns the screen on over the lock screen. Checklist items can be ticked without unlocking. Dismiss and Snooze work.
- [ ] 8.8 **Lock-screen privacy:** turn off Settings › Alarms › "Show stop details on the lock screen". While locked, only the stop, alarm and "Unlock to see N items" show; no note and no items.
- [ ] 8.9 **Alarm volume 0:** Start shows a warning, but the trip still starts. Vibration and the screen still fire.
- [ ] 8.10 **Notifications off for Kairos:** Start is blocked with a "Fix" button.
- [ ] 8.11 **Force stop** (Settings › Apps › Kairos › Force stop) during a trip: there is no alert. This is a known Android limit (TD6); just confirm and note it.

## 9. Settings (5 min)

- [ ] 9.1 Theme System, Light and Dark each apply everywhere (note F4 on Settings in light).
- [ ] 9.2 Reduce motion: camera moves jump instead of flying, and nothing animates.
- [ ] 9.3 Default alarm sound and vibration apply to new alarms.
- [ ] 9.4 Location consent: Withdraw shows a dialog and the row reads "Not agreed". It is disabled during a trip ("End your trip to withdraw").
- [ ] 9.5 Map data and credits: OSM/ODbL, OpenFreeMap, OpenMapTiles, Terrain Tiles, "Concept inspired by MapShifter", fonts and icons.
- [ ] 9.6 Open-source licences, Version, and Crash reports (Copy, Share, Delete) all work.

## 10. Accessibility (Law 14, needs you, 15 min)

- [ ] 10.1 With TalkBack on, arm a trip by touch exploration only. Every control is announced with a useful name.
- [ ] 10.2 With TalkBack on, the alarm on the lock screen: Dismiss and Snooze are reachable and work, and checklist items read "x, not got" and toggle.
- [ ] 10.3 At the largest font and display size, the arm form, alarm screen and Settings scroll, nothing is cut off, and Dismiss and Snooze stay visible.
- [ ] 10.4 Developer options › Animator duration scale = off: no animations anywhere, and camera moves jump.

## 11. Robustness (5 min)

- [ ] 11.1 Airplane mode with an area browsed earlier: the cached map shows, and the trip and alarm still work.
- [ ] 11.2 Switch skin mid-trip: the trip and pins stay.
- [ ] 11.3 Portrait only is fine (F5 covers landscape).

## 12. Real-world trip (when you next travel)

- [ ] 12.1 A real bus or train ride with a 2 km and a 500 m alarm: both ring at sensible points. Note how early or late they felt.
- [ ] 12.2 A real errand with 2–3 shops: each shop's list shows when you arrive.

## 13. End of session

- [ ] 13.1 Settings › Crash reports: "No crash reports" (or copy any you find).
- [ ] 13.2 No trip left running (no "Trip to…" or "Errand…" notification).

## 14. Turn-by-turn guidance (N2, needs you, pending)

Status: pending. Not yet run on a real road; the automated parts are the Law 2 equivalence test, the Rail test, the trip-fix relay and cadence tests, the audio-focus test and the banner semantics test. DIV-020 closes when 14.9 and 14.10 pass.

- [ ] 14.1 Start a trip with a road stop on Foot, Bike or Car; tap Start guidance (accept the route disclosure if asked). The banner shows the next manoeuvre and distance, the map follows you, and the attribution and "Fix the map" link show.
- [ ] 14.2 Voice speaks each manoeuvre once; the mute control silences it and tapping again resumes it. With no voice data the app says so and the banner still works.
- [ ] 14.3 Leave the route on purpose: guidance reroutes, no more than once per 30 s; if "Reroute paused" shows, it recovers by itself.
- [ ] 14.4 Go offline (airplane mode) mid-route: the last route stays and the banner keeps working; back online it carries on.
- [ ] 14.5 Let an alarm ring while guidance is speaking: speech stops at once and guidance never talks over the alarm. The alarm rings at the same point as with guidance off.
- [ ] 14.6 Stop guidance, and end the trip: guidance and speech stop; the trip is unaffected by either.
- [ ] 14.7 Rail mode: no Start guidance, no network traffic from guidance.
- [ ] 14.8 TalkBack announces each new manoeuvre; targets are 48 dp; 200% font and landscape keep End trip reachable. During a trip the locate-me button reads "Re-centre on my location" after you pan the map, and tapping it brings the camera back.
- [ ] 14.9 **Screen off (DIV-020).** Start guidance, then lock the phone and put it in a pocket for a stretch with at least two turns (walking is enough). With the screen off the voice still speaks each manoeuvre once, at about the right place, and nothing else changes. Unlock: the banner shows the current manoeuvre, not a stale one, and the map follows you again. Note how many turns were spoken with the screen off and whether any was late or missing.
- [ ] 14.10 **Music (DIV-020).** Play music or a podcast, then take a stretch with voice on: the music lowers for each prompt and comes back to full volume after it; nothing pauses. Then let an alarm ring: the alarm is clearly louder than any prompt, no prompt is spoken while it rings, and the music is not left lowered afterwards.

## 15. Android 15 and Android 16 alarm checks (DIV-023, release-blocking, needs you)

Why: the API 36 emulator failed tests about these exact paths because Android 16 groups an app's second notification and plays nothing for it (DIV-023, KC-275); the code now clears the other Kairos notifications first, and only a real phone shows whether it holds there (KC-278). Run each on a real **Android 16** phone (the owner's) and, if you
have one, an **Android 15** phone, with the release-signed-for-test build (RELEASE-CHECKLIST section 2). A pass
or fail with the Android version and phone model goes in the report.

- [ ] 15.1 **Lock-screen alarm.** Arm a trip to a stop a few minutes away (or use the demo-free "test alarm" path you used in section 8). Lock the phone with a swipe lock and a PIN lock in turn. When the alarm fires the alarm screen shows over the lock screen, rings and vibrates, and Dismiss and Snooze work without unlocking.
- [ ] 15.2 **No-service alert under Do Not Disturb.** Arm a trip, turn Do Not Disturb on with "alarms allowed", then end the service **without Force stop**: restart the phone (Do Not Disturb stays on), or use the 8.3 method. Do not use Force stop: it cancels the watchdog and is the known silent limit (8.11), so it cannot pass (owner-proxy ruling on DIV-023). The "Trip alarm interrupted" alert appears, rings on the alarm stream at full alarm volume and vibrates, repeating until you act, with the screen locked and unlocked. Record how long it took. Do it twice: once with a "Still travelling?" prompt posted first (leave a trip without progress for 3 hours, or use Settings, Preview still-travelling prompt, and do not dismiss it), and once with the trip service alive but hung (the watchdog case, the trip's own notification still showing): the alert must still ring and vibrate in both. CI shows the trip notification does not silence it (KC-288), but only with a stand-in service, so this is the real-phone confirmation.
- [ ] 15.3 **Interrupted alert before unlock.** Arm a trip, restart the phone and do not unlock it. Before the first unlock the "Trip alarm interrupted" screen or notification shows the headline and the stop names, rings, and says "Unlock to resume"; after unlock it says "Open Kairos to resume" and resumes the trip.

## 16. UI increment 2 checks (needs you, 15 min)

Needs the gateway redeployed for 16.9 (the other items work without it).

- [ ] 16.1 **Edit alarms (UX-15).** Start a trip with two alarms and open the expanded trip card: "Edit alarms" shows above "End trip". Change the far alarm's distance, remove the near one, add a third, then Save. The card and the map circles show the new distances, and nothing rings early or is lost. Try to remove the only alarm of a stop: Remove is off and the note says to end the trip. With a trip running, kill and reopen the app: the edited alarms are still the armed ones.
- [ ] 16.2 **Edit alarms, inside a distance (R4).** In the sheet give an alarm a distance larger than how far you are from the stop and Save: it asks "You're already within ...". "Change distance" saves nothing; "Save anyway" saves it and it rings when you are about the arrival distance away.
- [ ] 16.3 **Edit alarms, pre-flight and TalkBack.** Turn notifications off in system settings, open Edit alarms and Save: the pre-flight finding shows with Fix and nothing is saved. With TalkBack each row reads "Alarm 1", "Rings within ...", and the Change and Remove buttons name the alarm and the stop. At 200% font the Save bar stays reachable.
- [ ] 16.4 **Location states (UX-17).** On the map with no trip: (a) deny location, the chip offers "Turn on location"; (b) grant "Approximate" only, the chip says "Approximate location" with "Make precise"; (c) a fresh start with no fix says "Finding your location..." until a fix lands; (d) in a basement or with GPS off for ten minutes the chip says the location is out of date with "Update". During a trip it turns stale after one minute without a fix and has no Update button. Each chip is announced by TalkBack and reachable at 200% font. (e) With the Android permission already granted, tap "Not now" on the disclosure: the chip says "Location off · Enable" and locate-me shows the crossed-out icon (DIV-027).
- [ ] 16.5 **Accuracy halo (P1-10).** Outdoors the blue "you" dot has a soft circle that is wider when the fix is poor (indoors) and tight in the open.
- [ ] 16.6 **Offline pill (UX-18).** Turn on airplane mode: "Offline · showing saved map areas" appears under the top row and stays. Turn it off: the pill goes away about a second after the network is back. TalkBack reads it once when it appears.
- [ ] 16.7 **Radius preview (UX-19).** Drop a pin and open the arm form: a dashed amber circle shows the alarm distance and moves as you change the distance or add an alarm; it is a plain circle around the pin, not a route. Close the form: the circle goes. During a trip the circles stay faint behind the stop.
- [ ] 16.8 **Pin drop and Reduce motion (P1-10).** Drop a pin: it drops in with a small ripple. Turn on Reduce motion in Kairos settings (or remove animations in system settings): the pin appears at once with no ripple, and the launch splash does not animate either.
- [ ] 16.9 **Alarm readiness (UX-20).** Open Settings: "Alarm readiness" lists notifications, full-screen alarms, alarm volume and precise location, each with a status. Turn one off in system settings and come back: it shows a warning with "Fix", and Fix opens the right system page (alarm volume opens the sound settings). Nothing is changed by only viewing it.
- [ ] 16.10 **Same-name stations (needs the gateway redeploy).** Search a rail station name that exists in several places: each row says "Railway station" and where it is (area, city); two rows that still look alike also say how far away each is.
- [ ] 16.11 **Low alarm volume (DIV-026).** Set the alarm volume to its lowest step above 0. Settings › Alarm readiness and Start trip both warn that the alarm volume is low (the trip still starts).
- [ ] 16.12 **Radius preview in view (UX-19, after the fix).** Opening the arm form frames the alarm circle around the pin, the circle stays visible while you change the distance, and picking a search result moves the map to the pin. The form opens at half height with an "Expand form" button ("Show map" returns); the same holds for the edit-alarms form and a stop editor, and Save stays reachable at 200% font and in landscape. Tapping "Not now" on the approximate-location chip hides it until the access changes.
- [ ] 16.13 **Trip camera keeps the stop in view (bug 19; DIV-032, after T1 to T5).** On the phone and on a 10-inch tablet (or `adb shell wm size 2560x1600`), in both orientations: start a trip from a pin a few km away. "You" and the stop are both on screen at the start and stay so as you move, without a tap; near the stop the map has closed in. Pan: following stops. Tap "Follow my location": both are framed again. Start a trip and at once tap "Start guidance" (Walk or Road): the map follows with heading. Stop guidance: both are framed again.
- [ ] 16.14 **Road search stays local (DIV-033; needs the gateway redeploy with G1).** With your location known in your city, choose Road and search "cafe": no bus stop or other place from another country appears above the local results. Choose Rail and search a station in a distant city by name: its station is listed.
- [ ] 16.15 **Default alarm distance for a short trip (bug 17).** With your location known, drop a pin about 7 km away and open the arm form in Road and then in Rail: the first alarm is 2 km, not 10 km.

## 17. Trip-service crash checks (DIV-030, release gates, needs you)

These are the release gates (a) to (c) of ADR-0015 (draft). Record what you see; any failure
moves the process-isolation work before the Play release.

- [ ] 17.1 **Start guidance on the Pixel_8 emulator (gate a).** Build 1.0.0 with MapLibre 11.8.8. Start a Walk trip, open the trip details, tap "Start guidance", and stay in follow mode for several minutes. Do it once with the host GPU and once with the software GPU (AVD Graphics: Hardware, then Software). The app must not crash and the trip must keep running. If it crashes, save the logcat (SIGSEGV in `GL2Encoder::s_glDrawElements`) and note the GPU mode.
- [ ] 17.2 **Start guidance on a real device (gate b).** On a device of the rule 8 matrix, repeat 17.1 for at least 10 minutes, moving or with the simulated route. Any process crash with a trip armed is a gate trip: note the device, Android version and logcat.
- [ ] 17.3 **Kill with a trip armed, time R25 (gate c).** Start a trip with the screen on and awake. Find the app pid (`adb shell pidof io.github.vedantjoshi23.kairos`) and run `adb shell kill -11 <pid>`. Time until "Trip alarm interrupted" rings. Target: within 3 minutes awake. Then repeat with the screen off and the device in deep Doze (`adb shell dumpsys deviceidle force-idle`): target within 10 minutes. Tap "Open Kairos to resume": the trip returns and no second alert follows within 20 min. Record both times. (Not automated: the kill takes the instrumentation process with it.)
- [ ] 17.4 **Exit log.** After 17.3 and an unlock, `adb logcat -s KairosExit` shows one line per exit with reason, status, time and `tripArmed`, and no coordinates.
- [ ] 17.5 **Style switch, then fold, with a trip armed (bug 14; gate b).** Bug 14 was seen on a foldable emulator, so no real-device reproduction exists yet. Start a trip, switch the map style, and within a few seconds fold or unfold (or resize: `adb shell wm size 1200x1600`, then `adb shell wm size reset`). Repeat about 20 times on a real device of the rule 8 matrix; the owner's Nothing A142 with `wm size` will do, and this runs before the Play release (KC-316). The app must not crash and the trip must keep running. If it crashes, a trip with no service must ring "Trip alarm interrupted" at once, and reopening the app by its icon must show "Resume your trip?" before the crash report. Note the device and logcat.

## Reporting back

Send:
- the list of F items, with one line each;
- the section 8 answers: the minutes for 8.3, the vibration result for 8.5 and 8.6, and the 8.4 result;
- your phone's battery setting for Kairos.

That's all an agent needs to fix the issues without re-running QA.
