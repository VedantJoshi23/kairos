#!/usr/bin/env bash
# Runs instrumented tests on the CI emulator and always captures logcat for diagnosis.
set -u
adb logcat -c || true
# Plugin and dependency resolution has failed transiently on this job (KSP marker not found
# while the Android build job resolved it); retry resolution before running the tests.
for attempt in 1 2 3; do
  ./gradlew help --console=plain -q && break
  echo "Gradle resolution attempt $attempt failed; retrying in 20 s"
  sleep 20
done
# The safety-path instrumented tests (STD-TESTING rule 2 (a)-(i)) run in every module.
./gradlew connectedDebugAndroidTest --console=plain --continue
status=$?
adb logcat -d > ../logcat.txt 2>/dev/null || true
echo "---- crash excerpts ----"
grep -E "FATAL EXCEPTION|AndroidRuntime|KairosTrip|KairosWatchdog|MapLibre|libc" -A 30 ../logcat.txt | head -300 || true
exit $status
