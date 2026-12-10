#!/usr/bin/env python3
"""Dependency denylist over the resolved Gradle graph (STD-CODE Enforcement; ARCH-SYSTEM §4
rule 5; Laws 8 and 13).

CI writes the resolved trees of every module, then runs this script on them:

    ./gradlew $(python3 tools/check_dependency_denylist.py --tasks android) > deps.txt
    python3 tools/check_dependency_denylist.py deps.txt

Every configuration counts (main, test and androidTest), so nothing on the list can reach
any build. It fails on:
  - ads, analytics, Firebase Analytics, Crashlytics and other tracking or third-party crash
    SDKs (Law 8; ADR-0009 chose ACRA to our own backend), and any artifact whose name says
    analytics, telemetry or tracking;
  - STD-CODE v1.1.0 C4: org.maplibre.navigation:navigation-location-gms-android and
    navigation-ui-android anywhere, and navigation-core outside feature/routing.
Play Integrity (com.google.android.play:integrity) and Credential Manager
(androidx.credentials) are explicitly allowed by STD-CODE and match no pattern here.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

DENY = [
    (r"com\.google\.firebase:firebase-analytics.*", "Firebase Analytics (Law 8)"),
    (r"com\.google\.firebase:firebase-crashlytics.*", "Crashlytics (Law 8)"),
    (r"com\.google\.firebase:firebase-perf.*", "Firebase Performance telemetry (Law 8)"),
    (r"com\.google\.firebase:firebase-inappmessaging.*", "Firebase In-App Messaging needs Analytics (Law 8)"),
    (r"com\.crashlytics\..*|io\.fabric\..*", "Crashlytics/Fabric (Law 8)"),
    (r"com\.google\.android\.gms:play-services-ads.*", "ads (Law 8)"),
    (r"com\.google\.android\.gms:play-services-analytics.*", "analytics (Law 8)"),
    (r"com\.google\.android\.gms:play-services-measurement.*", "Google Analytics measurement (Law 8)"),
    (r"com\.google\.android\.gms:play-services-tagmanager.*", "Tag Manager (Law 8)"),
    (r"com\.google\.android\.ump:.*", "ads consent SDK (Law 8)"),
    (r"com\.google\.ads\..*:.*|com\.google\.android\.ads\..*:.*", "ads (Law 8)"),
    (r"com\.facebook\.android:.*", "Facebook SDK (Law 8)"),
    (r"(com\.mixpanel|com\.amplitude|com\.segment|com\.appsflyer|com\.adjust|com\.flurry|com\.applovin|com\.unity3d\.ads|com\.ironsource|com\.mopub|com\.chartboost|com\.inmobi|com\.startapp|io\.branch|com\.onesignal|com\.newrelic|com\.datadoghq|com\.instabug|io\.sentry|com\.bugsnag|com\.microsoft\.appcenter|com\.yandex\.android|com\.heapanalytics|com\.posthog|io\.embrace)\b.*", "tracking, ads or third-party crash SDK (Law 8; ADR-0009)"),
    (r"com\.mapbox\.mapboxsdk:mapbox-android-telemetry.*", "Mapbox telemetry (Law 8)"),
    (r"[^:]*:[^:]*(analytics|telemetry|tracking)[^:]*", "analytics/telemetry artifact (Law 8)"),
    (r"[^:]*(analytics|telemetry|tracking)[^:]*:[^:]+", "analytics/telemetry group (Law 8)"),
    (r"org\.maplibre\.navigation:navigation-location-gms-android", "never on the classpath (STD-CODE C4; Law 13)"),
    (r"org\.maplibre\.navigation:navigation-ui-android", "not allowed (STD-CODE C4; DOM-MAP Invariants 1, 2, 4)"),
]
# Declared (a direct dependency) only by feature/routing modules; :app reaches it through them.
ROUTING_ONLY = {"org.maplibre.navigation:navigation-core": "allowed only in feature/routing (STD-CODE C4)"}

PROJECT = re.compile(r"^(?:Root project|Project) '([^']+)'", re.M)
CONFIG = re.compile(r"^([A-Za-z0-9]+)(?: - .*)?$")
DEP = re.compile(r"^[| ]*[+\\]--- ([A-Za-z0-9_.\-]+):([A-Za-z0-9_.\-]+)(?::|\s|$)")


def projects(root: Path) -> list[str]:
    settings = (root / "settings.gradle.kts").read_text()
    return sorted(set(re.findall(r'"(:[a-z0-9:_-]+)"', settings)))


def check(text: str) -> list[str]:
    errors: list[str] = []
    seen: set[tuple[str, str]] = set()
    project, config = "?", "?"
    deps = 0
    for line in text.splitlines():
        m = PROJECT.match(line)
        if m:
            project, config = m.group(1), "?"
            continue
        m = CONFIG.match(line)
        if m and not line.startswith(("+", "\\", "|", " ")):
            config = m.group(1)
            continue
        m = DEP.match(line)
        if not m:
            continue
        deps += 1
        coord = f"{m.group(1)}:{m.group(2)}"
        for pattern, why in DENY:
            if re.fullmatch(pattern, coord) and (project, coord) not in seen:
                seen.add((project, coord))
                errors.append(f"{project} ({config}): {coord} is denied: {why}")
        direct = line[:1] in "+\\"  # declared by this module, not reached through another module
        if coord in ROUTING_ONLY and direct and not project.startswith(":feature:routing") and (project, coord) not in seen:
            seen.add((project, coord))
            errors.append(f"{project} ({config}): {coord} is {ROUTING_ONLY[coord]}")
    if deps == 0:
        errors.append("no resolved dependencies found in the input: did the Gradle step run?")
    print(f"dependency denylist: {deps} resolved edges checked, {len(errors)} error(s)", file=sys.stderr)
    return errors


def main(argv: list[str]) -> int:
    if len(argv) == 3 and argv[1] == "--tasks":
        print(" ".join(f"{p}:dependencies" for p in projects(Path(argv[2]))))
        return 0
    text = Path(argv[1]).read_text() if len(argv) > 1 else sys.stdin.read()
    errors = check(text)
    for e in errors:
        print(e)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
