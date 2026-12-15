#!/usr/bin/env bash
# SCRATCH
set -u
adb logcat -c || true
for attempt in 1 2 3; do ./gradlew help --console=plain -q && break; sleep 20; done
P=io.github.vedantjoshi23.kairos.feature.trip.platform
./gradlew :feature:trip:platform:connectedDebugAndroidTest --rerun --console=plain "-Pandroid.testInstrumentationRunnerArguments.class=$P.RepeatDiagTest" 2>&1 | grep -E "FAILED|BUILD|^e: " | head -20
adb logcat -d | grep D1DIAG | sed 's/^.*D1DIAG *: //' | cut -c1-200
exit 0
