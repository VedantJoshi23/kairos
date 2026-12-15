#!/usr/bin/env bash
# SCRATCH (D1 follow-up).
set -u
adb logcat -c || true
for attempt in 1 2 3; do ./gradlew help --console=plain -q && break; sleep 20; done
P=io.github.vedantjoshi23.kairos.feature.trip.platform
./gradlew :feature:trip:platform:connectedDebugAndroidTest --rerun --console=plain "-Pandroid.testInstrumentationRunnerArguments.class=$P.EDiagTest" 2>&1 | grep -E "FAILED|BUILD|^e: " | head -20
adb logcat -d > ../logcat.txt 2>/dev/null || true
grep "D1DIAG" ../logcat.txt | sed 's/^.*D1DIAG *: //' | cut -c1-260
exit 0
