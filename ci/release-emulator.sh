#!/usr/bin/env bash
# Runs the MINIFIED release build on the CI emulator (docs/release/RELEASE-CHECKLIST.md):
#   1. install the debug-signed test build of the release variant and launch it with the
#      permissions granted, check it stays up and logs no crash or R8 reflection failure;
#   2. run the cold-start Macrobenchmark against it and gate on a generous bound.
# The debug key is for this run only (-Pkairos.testSign=true); the AAB is built separately and
# is never signed with it. Run from android/ inside the emulator job.
set -u
PKG=io.github.vedantjoshi23.kairos
status=0
fail() { echo "FAIL: $1"; status=1; }

adb logcat -c || true
for attempt in 1 2 3; do
  ./gradlew help --console=plain -q && break
  echo "Gradle resolution attempt $attempt failed; retrying in 20 s"
  sleep 20
done

APK=$(ls app/build/outputs/apk/release/*.apk | head -1)
echo "Installing $APK"
adb install -r "$APK" || fail "install"
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard

adb shell am start -W -n "$PKG/.MainActivity" | tee ../release-launch.txt
sleep 20
adb shell pidof "$PKG" > /dev/null || fail "the minified app is not running 20 s after launch"
adb shell uiautomator dump /sdcard/window.xml > /dev/null 2>&1 && adb shell cat /sdcard/window.xml > ../release-window.xml
grep -q "package=\"$PKG\"" ../release-window.xml 2>/dev/null || echo "NOTE: the app's window is not in the UI dump (a system dialog may be on top)"
adb logcat -d > ../release-logcat.txt 2>/dev/null || true
if grep -E "FATAL EXCEPTION|ClassNotFoundException|NoSuchMethodException|NoSuchFieldException|SerializationException|MissingMethodException|ANR in $PKG" ../release-logcat.txt; then
  fail "a crash or an R8 reflection failure in the logcat"
fi
adb uninstall "$PKG" > /dev/null || true

# The cold-start benchmark installs the same variant itself.
./gradlew :benchmark:connectedBenchmarkAndroidTest -Pkairos.testSign=true \
  -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR,LOW-BATTERY,UNLOCKED \
  --console=plain || fail "the cold-start benchmark did not run"
adb logcat -d > ../release-logcat-benchmark.txt 2>/dev/null || true
python3 ../tools/check_startup_benchmark.py benchmark/build/outputs || status=1
exit $status
