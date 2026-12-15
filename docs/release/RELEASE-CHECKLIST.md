# Kairos first Play release: checklist

Who does each step: **CI** (automated on every app push, job `release` and friends), **Lead**
(the engineering agent: it can do it from the repository and CI), **Owner** (only the account
holder can: it needs your Google account, your key, your hosting or your legal word).
Release preparation part A (the build) is done; part B (the compliance documents) is written by the
owner proxy under `docs/release/`.

## 0. State of the build

| Item | Value |
|---|---|
| Version | `versionName` `1.0.0` |
| versionCode | `KAIROS_VERSION_CODE` or `-Pkairos.versionCode`; CI sets it to the workflow run number, so it only increases (a local build is 1). Never reuse a number Play has seen. If the workflow file is ever renamed or recreated the run number restarts: then set a floor above the last uploaded code by editing the `KAIROS_VERSION_CODE` expression in `.github/workflows/ci.yml`. |
| compileSdk, targetSdk | 36 (Play requires API 36 for new apps and updates from 2026-08-31; EVD-093) |
| minSdk | 26 |
| Release build | R8 minify and resource shrinking on; rules in `android/app/proguard-rules.pro` |
| Signing | Env-driven upload key; unsigned when absent (`docs/release/SIGNING.md`) |

## 1. Automated by CI (nothing to do; check the run is green)

- [x] Specs and skins validator; gitleaks secret scan.
- [x] ktlint 1.5.0, detekt, module boundaries, the dependency denylist (Law 8: no ads, analytics or tracking SDK), Android Lint with the accessibility checks as errors.
- [x] Unit tests, Kover coverage gates.
- [x] Instrumented tests (alarm path, Compose semantics incl. the 200% font checks, reduced motion) on API 34 and API 36 emulators.
- [x] `bundleRelease` with R8: the AAB `kairos-release-aab` (unsigned until the upload key exists), R8 `kairos-r8-mapping`.
- [x] The AAB is checked: unsigned without the key, never signed with the debug key.
- [x] The minified build (debug-signed copy, test only: `kairos-release-apk-testsigned`) installs and stays up on an emulator with no crash or R8 reflection failure in logcat.
- [x] Cold-start Macrobenchmark on the minified build; numbers in the job summary and `release-emulator-results`. Gate: median time to initial display at most 5000 ms (a gross-regression bound only: emulator timings are not device timings).
- [x] 16 KB page-size check of the native libraries (Play requirement for targetSdk 35+).
- [x] Law 3: no background location in the merged manifest.

## 2. The lead does

- [ ] Run the cold-start benchmark on the mid-range and low-end reference devices when you name them (STD-PERFORMANCE: at most 2.0 s mid-range, 3.5 s low-end; UX-BRIEF 2.3: splash ends by 1000 ms) and record the numbers (a regression above 10% blocks release unless recorded with a reason).
- [ ] Install the `kairos-release-apk-testsigned` build on a real device and walk QA-PLAN sections 0 to 8 on it: R8 can only be proven on the screens it ran. Anything reflective that fails is a keep-rule fix in `proguard-rules.pro`.
- [ ] **RELEASE-BLOCKING, Android 15 and 16 alarm device checks (DIV-023; EVD-095, KC-267).** QA-PLAN section 15: 15.1 the lock-screen alarm, 15.2 the no-service alert under Do Not Disturb, 15.3 the interrupted alert before unlock. The CI emulator for API 36 fails five tests on these paths at test targetSdk 35 and 36 alike (API 35 is green since run 49497100434), while API 34 passes; the cause may be the emulator image or Android itself. Investigation slice D1 (DIV-023 notes, KC-270) is the next code slice, before any new feature slice. No release (not even internal testing for others) until all three pass on a real Android 16 phone (and Android 15 if available), or the CI legs go green. Until then the API 35 and 36 legs are informational (`continue-on-error`); remove that when DIV-023 closes.
- [ ] Release checkpoint (STD-CICD rule 3): every spec covering shipped behaviour Frozen or deferred with a dated entry; DIV-020 closed after the device run (QA-PLAN 14.9, 14.10).
- [ ] Changelog for 1.0.0 (STD-CICD rule 6) and the git tag `v1.0.0` on the exact commit built.
- [ ] Wire Gradle Play Publisher (STD-CICD rule 4; ADR-0009) once the Play service-account key exists. The very first upload is by hand in the Play Console (the API cannot create the app).
- [ ] Re-run the dependency, licence and attribution checks (OSM ODbL, OpenFreeMap, Terrain Tiles, MapShifter concept credit on About) against the release build.
- [ ] Record the real-trip declaration video recipe for the owner (see 3, foreground service), using the real foreground service, never the demo trip (Law 10).

## 3. Only the owner can do

Signing and account:
- [ ] Create the upload key, back it up, add the four GitHub secrets, enrol in Play App Signing: `docs/release/SIGNING.md`.
- [ ] Play Console developer account in good standing (the registration fee is paid, KC-058); complete the account verification Play asks of new personal accounts (identity, contact details, and the testing requirement for new personal accounts, if it applies to yours).
- [ ] Create the app in the Play Console: name, default language, app or game, free, the declarations.

Listing and policy (the documents are written by the owner proxy; you paste and submit):
- [ ] Store listing: `docs/release/STORE-LISTING.md` (copy goes to you before publication, ADR-0001 rule 4; copy mentioning MapShifter follows R14). Graphics and screenshots with no boundary lines (Law 12).
- [ ] Privacy policy URL: publish `docs/release/PRIVACY-POLICY.md` on the project's GitHub Pages site and enter its URL in the Play Console and in the app's About screen (the lead can place the page; publishing Pages and the URL are yours).
- [ ] Data safety form: `docs/release/DATA-SAFETY.md`.
- [ ] Content rating questionnaire (IARC) and the target audience declaration (not for children, R23).
- [ ] Permission and policy declarations: `docs/release/PERMISSIONS-DECLARATIONS.md` (foreground service type location with the declaration video, full-screen intent as the alarm's core function, notifications, location use and the prominent disclosure).
- [ ] News, government and health declarations as Play asks them (none apply, answer no).

Operations (needed before the public release, not before internal testing):
- [ ] Operator e-mail: put a real contact address on the GitHub Pages site and in the gateway User-Agent (`DEFAULT_USER_AGENT` in the gateway `Config.kt`, R10) at release time. The Pages page and the VM deployment are yours.
- [ ] Gateway reachable on its HTTPS hostname: the DuckDNS name, port 443 and the nginx site (ADR-0009; TD16), and the bootstrap file published at the Pages URL the app reads. Take a database backup and do the restore drill first (TD13).
- [ ] A Play service-account key as a GitHub secret, release-manager permission only, if you want CI to upload (STD-SECURITY rule 2).

Release path:
- [ ] Upload `kairos-release-<versionCode>.aab` (from a green CI run signed with the upload key) to **Internal testing**; add yourself as a tester; install from Play and run QA-PLAN on that install (the Play-signed build is the one users get).
- [ ] Check the pre-launch report and Play's warnings (target API, 16 KB, permissions, deobfuscation file: the AAB carries the mapping).
- [ ] Closed testing if Play requires it for your account type, then a **staged rollout** to production starting small (STD-CICD rule 4; never straight to 100%). To stop a bad release: halt the staged rollout and ship a higher versionCode.

## 4. Manual checks that stay manual (Law 14, STD-ACCESSIBILITY)

CI proves the structure (semantics, 48 dp targets, 200% font scale and reduced motion on the composables it covers). A person must still do:
- [ ] QA-PLAN section 10: TalkBack on a real device (arm a trip, the alarm on the lock screen), the largest font and display size on real screens, the Developer options animator scale off.
- [ ] QA-PLAN section 8 (alarm reliability, 30 to 45 min) and section 12 (a real trip) on the release build, the most important checks for Law 1.
- [ ] Colour and contrast check on the final store graphics and in both themes.

## 5. Upkeep (TD14)

Play raises the target API every year (the next deadline is expected around 2027-08-31 for API 37). TD14 repaid for the 2026 cycle (EVD-093); re-run the target-SDK review on each deadline: bump compileSdk and targetSdk, read the new behaviour changes against the foreground service, full-screen intent, alarm, edge-to-edge and back handling, and run the emulator matrix on the new API.

## 6. Part C: privacy page, in-app erasure and the compliance fixes (EVD-094)

State: the policy page is prepared and **not published**; in-app local erasure is built; the
store name is decided ("Kairos: Arrival Alarm & Maps", listing only; the launcher label stays
"Kairos").

Only the owner can do, at release:
- [ ] Set the GitHub Actions **variables** (Settings > Secrets and variables > Actions > Variables) `KAIROS_DEVELOPER_NAME`, `KAIROS_OPERATOR_EMAIL` and `KAIROS_EFFECTIVE_DATE`. They fill the `{{...}}` placeholders at publish time; nothing personal is committed.
- [ ] Publish the page: set the variable `PUBLISH_PRIVACY_PAGE` to `true` and push to `main`, or run the **pages** workflow by hand with "publish_privacy" ticked. The job runs `tools/build_privacy_page.py --release` and **fails** if any `{{...}}` remains, so an incomplete page cannot go live. Then open `https://vedantjoshi23.github.io/kairos/privacy/` and check it.
- [ ] Put that URL in Play Console (privacy policy and, if asked, the data-deletion web link; Kairos has no accounts, the policy page explains the in-app deletion).
- [ ] The in-app "Privacy policy" link (`Links.PRIVACY_POLICY` in `settings/SettingsGraph.kt`) already points at that URL. It is a **404 until the page is published**, which is acceptable for test builds only: do not ship a release build before the page is live.
- [x] Ratify DIV-021 (disclosure wording) and DIV-022 (local erasure as built) through the owner proxy (ADR-0001). Done 2026-12-15: FEAT-LOCATION-CONSENT v1.2.0 and FEAT-LOCAL-ERASURE v1.1.0 (KC-268, KC-269); code follow-ups in DIV-024, whose items 1 to 3 (secure deletion, no backup or device transfer, `AppErasureTest`) block release.
- [ ] Gateway: confirm the lead's server change is live (the nginx site has no error log; the container runs with `--log-opt max-size=10m --log-opt max-file=3`), since the policy now states it.

The lead does:
- [ ] Walk QA-PLAN on a real device for erasure: (1) with an ended trip saved, Settings › Privacy › Delete trip history, confirm, check it is gone; (2) start a trip, check both rows are disabled with "End your trip first"; (3) end the trip, Erase all data, confirm, check the app starts fresh and shows the location notice; (4) TalkBack reads both rows and the dialogs; (5) at 200% font both dialogs keep their buttons; (6) on the debug build, after Erase all completes, `adb shell run-as <package> find . -type f` and the same under `/data/user_de/0/<package>` list no file holding user data (empty DataStores, MapLibre's database, profile files are fine; report the list); (7) browse the map, then Erase all with the map behind Settings: the result is "All data erased", and the map loads tiles again afterwards; (8) Erase all twice in a row: the second also ends "All data erased", never "Not finished yet".
- [ ] Before the policy changes again, regenerate the page: `python3 tools/build_privacy_page.py` (CI fails on drift).
