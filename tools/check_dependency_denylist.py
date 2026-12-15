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
  - STD-CODE v1.1.0 C4, an allowlist for the navigation SDK: of every org.maplibre.navigation
    artifact only navigation-core (and the navigation-core-android and -jvm artifacts its Gradle
    module metadata resolves to) may appear, and only in feature/routing modules and :app through
    them; navigation-location-gms-android and navigation-ui-android never (slice T0).
    `--self-test` runs the checks on sample trees (CI runs it before the Gradle graph is read).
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
    # The allowlist: any other artifact of the SDK's group is refused until STD-CODE names it.
    (r"org\.maplibre\.navigation:(?!navigation-core(-android|-jvm)?$)[A-Za-z0-9_.\-]+", "not on the STD-CODE C4 allowlist (only navigation-core)"),
]
# Declared (a direct dependency) only by feature/routing modules; :app reaches it through them.
ROUTING_ONLY = {
    "org.maplibre.navigation:navigation-core": "allowed only in feature/routing (STD-CODE C4)",
    "org.maplibre.navigation:navigation-core-android": "allowed only in feature/routing (STD-CODE C4)",
    "org.maplibre.navigation:navigation-core-jvm": "allowed only in feature/routing (STD-CODE C4)",
}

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


def tree(project: str, *lines: str) -> str:
    return f"Project '{project}'\nreleaseRuntimeClasspath - Runtime classpath.\n" + "\n".join(lines) + "\n"


def self_test() -> int:
    """The allowlist on sample trees: what must pass, and what must fail and why."""
    core = "org.maplibre.navigation:navigation-core:5.0.1"
    cases = [
        ("navigation-core in a routing module", tree(":feature:routing:guidance", f"+--- {core}", "\\--- org.jetbrains.kotlin:kotlin-stdlib:2.0.21"), 0),
        ("navigation-core through a routing module in :app", tree(":app", "+--- project :feature:routing:guidance", f"|    \\--- {core}"), 0),
        ("navigation-core declared by :app", tree(":app", f"+--- {core}"), 1),
        ("navigation-core-android declared by :feature:trip:ui", tree(":feature:trip:ui", "+--- org.maplibre.navigation:navigation-core-android:5.0.1"), 1),
        ("the gms location module", tree(":feature:routing:guidance", "+--- org.maplibre.navigation:navigation-location-gms-android:5.0.1"), 1),
        ("the SDK's own UI", tree(":app", "+--- org.maplibre.navigation:navigation-ui-android:5.0.1"), 1),
        ("an unlisted artifact of the group", tree(":feature:routing:guidance", "+--- org.maplibre.navigation:navigation-extras:1.0.0"), 1),
        ("analytics", tree(":app", "+--- com.google.firebase:firebase-analytics:21.0.0"), 1),
        ("the MapLibre map SDK is not the navigation group", tree(":feature:map:platform", "+--- org.maplibre.gl:android-sdk:11.8.0"), 0),
        ("nothing resolved", "", 1),
    ]
    failed = 0
    for name, text, expected in cases:
        got = len(check(text))
        if (got > 0) != (expected > 0):
            failed += 1
            print(f"SELF-TEST FAILED: {name}: expected {'errors' if expected else 'clean'}, got {got}")
    print(f"dependency denylist self-test: {len(cases)} cases, {failed} failed", file=sys.stderr)
    return 1 if failed else 0


def main(argv: list[str]) -> int:
    if len(argv) == 2 and argv[1] == "--self-test":
        return self_test()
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
