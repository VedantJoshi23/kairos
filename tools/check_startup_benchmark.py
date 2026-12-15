#!/usr/bin/env python3
"""Reads the Macrobenchmark output and gates cold start (STD-PERFORMANCE; UX-BRIEF 2.3).

    python3 tools/check_startup_benchmark.py android/benchmark/build [--bound-ms 5000]

STD-PERFORMANCE: cold start to interactive map <= 2.0 s on a mid-range device, <= 3.5 s on the
low-end one. The CI emulator (x86_64, KVM, shared runner) is neither: its timings are relative
numbers, not device numbers (STD-PERFORMANCE Enforcement). So the numbers are recorded for every
run and the gate is only a generous bound that catches a gross regression, such as a hang or a
startup that does a blocking network call. The device run per release is the real gate
(docs/release/RELEASE-CHECKLIST.md).

Prints the table, appends it to $GITHUB_STEP_SUMMARY when set, and exits 1 when no result is
found or the median time to initial display exceeds the bound.
"""
from __future__ import annotations

import json
import os
import sys
from pathlib import Path

DEVICE_TARGET_MS = 2000
SPLASH_CAP_MS = 1000
DEFAULT_BOUND_MS = 5000


def main(argv: list[str]) -> int:
    args = [a for a in argv[1:] if not a.startswith("--")]
    bound = DEFAULT_BOUND_MS
    if "--bound-ms" in argv:
        bound = int(argv[argv.index("--bound-ms") + 1])
        args = [a for a in args if a != str(bound)]
    root = Path(args[0]) if args else Path(".")
    files = sorted(root.rglob("*benchmarkData.json"))
    if not files:
        print(f"no *benchmarkData.json under {root}: the benchmark did not run", file=sys.stderr)
        return 1
    rows: list[str] = []
    failed = False
    for f in files:
        for b in json.loads(f.read_text()).get("benchmarks", []):
            for metric, stats in b.get("metrics", {}).items():
                runs = ", ".join(f"{r:.0f}" for r in stats.get("runs", []))
                rows.append(f"| {b.get('name')} | {metric} | {stats['minimum']:.0f} | {stats['median']:.0f} | {stats['maximum']:.0f} | {runs} |")
                if metric == "timeToInitialDisplayMs" and stats["median"] > bound:
                    failed = True
    table = [
        "### Cold start (minified release build, CI emulator)",
        "",
        "| benchmark | metric | min ms | median ms | max ms | runs |",
        "|---|---|---|---|---|---|",
        *rows,
        "",
        f"Gate: median timeToInitialDisplayMs <= {bound} ms. Device targets (not measurable here): "
        f"cold start <= {DEVICE_TARGET_MS} ms mid-range, splash ends by {SPLASH_CAP_MS} ms. "
        "Emulator timings are relative, not device numbers.",
    ]
    text = "\n".join(table)
    print(text)
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a") as out:
            out.write(text + "\n")
    if not rows:
        print("benchmark data had no metrics", file=sys.stderr)
        return 1
    if failed:
        print(f"cold start median is above the {bound} ms bound", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
