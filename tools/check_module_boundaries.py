#!/usr/bin/env python3
"""Module-boundary checks for the Android build (STD-CODE rules 1-3; ARCH-SYSTEM §4 rules 1-4).

Run from the repository root:  python3 tools/check_module_boundaries.py android

Checks, each failing the build with a file and line:
  R1  feature/* depends only on core/*, its own context's modules, and other features'
      api/ along a declared api-level edge (ARCH-SYSTEM §4 rule 1). feature/*/api depends
      only on core/*. core/* depends only on core/*. No module depends on :app.
  R2  feature/trip/domain depends only on core/kernel (ARCH-SYSTEM §4 rule 2).
  D   Domain purity (STD-CODE rule 2): feature/*/domain applies no Android plugin and its
      sources import no Android framework (android.*, androidx.*, com.google.android.*).
  R3  Only feature/location/platform uses platform location APIs (ARCH-SYSTEM §4 rule 3;
      Law 13). STD-CODE v1.1.0 C4: feature/routing may use the android.location.Location
      value type only, never LocationManager, FusedLocationProviderClient or a request API.
  R1i Imports follow the same rule as the module graph: a feature source imports another
      context only through that context's api package, along a declared edge. So, for
      example, feature/trip never imports feature/routing (ARCH-SYSTEM v1.3.0 §4: BC1 never
      depends on BC7; the order passes through app/).
  R4  The direct-boot path, feature/trip/platform/boot, imports only trip/domain,
      trip/data/bootrecord and trip/platform/alert (ARCH-SYSTEM §4 rule 4), and every
      direct-boot-aware receiver lives in that package (STD-CODE rule 3).

Dependencies are read from build.gradle.kts project(...) references. Only production
configurations count (implementation, api, compileOnly, runtimeOnly): test and androidTest
sources never ship, so a cross-context instrumented test is not a module dependency.
The resolved third-party graph is checked separately (tools/check_dependency_denylist.py).
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

PKG = "io.github.vedantjoshi23.kairos"
PRODUCTION_CONFIGS = {"implementation", "api", "compileOnly", "runtimeOnly"}

# ARCH-SYSTEM §4 (ctx -> bounded context).
BC = {
    "trip": 1, "location": 2, "map": 3, "exploration": 4, "codex": 5,
    "places": 6, "routing": 7, "offline": 8, "account": 9,
}
# Declared api-level dependencies (ARCH-SYSTEM v1.3.0 §4 rule 1). A value of
# (bc, layer) restricts the edge to one layer of the depending context.
DECLARED = {
    (1, 2): None,
    (1, 3): "ui",  # BC1 ui/ -> BC3
    (2, 1): None, (2, 4): None,
    (3, 2): None, (3, 8): None,
    (4, 1): None, (4, 2): None, (4, 9): None,
    (5, 9): None,
    (6, 3): None, (6, 5): None, (6, 8): None,
    (7, 2): None,
    (9, 2): None, (9, 4): None, (9, 5): None,
}

ANDROID_IMPORT = re.compile(r"^\s*import\s+(android|androidx|com\.google\.android)\.", re.M)
# Platform location APIs (Law 13). Matched in imports and in fully qualified code.
LOCATION_API = re.compile(
    r"\b(android\.location\.[A-Za-z_.]+|com\.google\.android\.gms\.location\b[A-Za-z_.]*"
    r"|org\.maplibre\.android\.location\b[A-Za-z_.]*)"
)
LOCATION_CALLS = re.compile(r"\b(LocationManager|FusedLocationProviderClient|LocationServices|LocationRequest)\b")
BOOT_ALLOWED = (
    f"{PKG}.feature.trip.domain.",
    f"{PKG}.feature.trip.data.bootrecord.",
    f"{PKG}.feature.trip.platform.alert.",
    f"{PKG}.feature.trip.platform.boot.",
)
BOOT_THIRD_PARTY = ("android.", "androidx.", "kotlin.", "kotlinx.", "java.")


def _blank(m: re.Match) -> str:
    return re.sub(r"[^\n]", " ", m.group(0))


def strip_comments(src: str, strings: bool = True) -> str:
    """Blank out comments (and string contents unless strings=False), keeping offsets."""
    src = re.sub(r"/\*.*?\*/", _blank, src, flags=re.S)
    src = re.sub(r"(?<!:)//[^\n]*", _blank, src)
    return re.sub(r'"(?:\\.|[^"\\\n])*"', _blank, src) if strings else src


def line_of(src: str, pos: int) -> int:
    return src.count("\n", 0, pos) + 1


class Checker:
    def __init__(self, root: Path):
        self.root = root
        self.errors: list[str] = []

    def error(self, path: Path, line: int, rule: str, msg: str) -> None:
        self.errors.append(f"{path.relative_to(self.root.parent)}:{line}: [{rule}] {msg}")

    # ---- module graph -------------------------------------------------------------
    def projects(self) -> list[str]:
        settings = (self.root / "settings.gradle.kts").read_text()
        return sorted(set(re.findall(r'"(:[a-z0-9:_-]+)"', settings)))

    def build_file(self, project: str) -> Path:
        return self.root / project.strip(":").replace(":", "/") / "build.gradle.kts"

    def check_graph(self) -> None:
        for p in self.projects():
            bf = self.build_file(p)
            if not bf.exists():
                self.error(self.root / "settings.gradle.kts", 1, "R1", f"{p} has no build.gradle.kts")
                continue
            src = bf.read_text()
            code = strip_comments(src, strings=False)
            parts = p.strip(":").split(":")
            for m in re.finditer(r'\b(\w+)\(\s*(?:platform\()?project\(\s*"(:[^"]+)"\s*\)', code):
                config, dep = m.group(1), m.group(2)
                if config not in PRODUCTION_CONFIGS:
                    continue
                self.check_edge(bf, line_of(src, m.start()), parts, dep.strip(":").split(":"))
            if p == ":feature:trip:domain":
                self.check_trip_domain(bf, src, code)
            if len(parts) == 3 and parts[0] == "feature" and parts[2] == "domain":
                for plugin in re.findall(r"libs\.plugins\.(android\.[a-z]+|kotlin\.android)", code):
                    self.error(bf, 1, "D", f"{p} applies an Android plugin ({plugin}); domain modules are pure Kotlin")

    def check_edge(self, bf: Path, line: int, src: list[str], dep: list[str]) -> None:
        name, target = ":" + ":".join(src), ":" + ":".join(dep)
        if dep[0] == "app":
            self.error(bf, line, "R1", f"{name} depends on :app (the composition root)")
            return
        if src[0] == "app":
            return
        if src[0] == "core":
            if dep[0] != "core":
                self.error(bf, line, "R1", f"{name} is core/* and may depend only on core/*, not {target}")
            return
        if src[0] != "feature" or len(src) < 3:
            return
        ctx, layer = src[1], src[2]
        if dep[0] == "core":
            return
        if dep[0] != "feature" or len(dep) < 3:
            self.error(bf, line, "R1", f"{name} depends on {target}, which is neither core/* nor a feature module")
            return
        if layer == "api":
            self.error(bf, line, "R1", f"{name}: feature/*/api depends only on core/*, not {target}")
            return
        if dep[1] == ctx:
            return  # the context's own modules
        if dep[2] != "api":
            self.error(bf, line, "R1", f"{name} depends on another context's internals ({target}); only its api/ is allowed")
            return
        a, b = BC.get(ctx), BC.get(dep[1])
        if a is None or b is None:
            self.error(bf, line, "R1", f"{name} -> {target}: unknown context (ARCH-SYSTEM §4 lists the contexts)")
            return
        if (a, b) not in DECLARED:
            self.error(bf, line, "R1", f"{name} -> {target}: BC{a} -> BC{b} is not a declared api-level dependency")
        elif DECLARED[(a, b)] is not None and DECLARED[(a, b)] != layer:
            self.error(bf, line, "R1", f"{name} -> {target}: BC{a} -> BC{b} is declared for {DECLARED[(a, b)]}/ only")

    def check_trip_domain(self, bf: Path, src: str, code: str) -> None:
        block = re.search(r"dependencies\s*\{(.*?)\n\}", code, re.S)
        if not block:
            return
        start = block.start(1)
        for m in re.finditer(r"\b(\w+)\((.*)\)", block.group(1)):
            config, arg = m.group(1), m.group(2)
            if config in PRODUCTION_CONFIGS and 'project(":core:kernel")' not in arg:
                self.error(bf, line_of(src, start + m.start()), "R2",
                           f"feature/trip/domain depends only on core/kernel, not {arg.strip()}")

    # ---- sources -----------------------------------------------------------------
    def kotlin_files(self):
        for f in sorted(self.root.rglob("*.kt")):
            if "/build/" in f.as_posix():
                continue
            yield f

    def check_sources(self) -> None:
        for f in self.kotlin_files():
            rel = f.relative_to(self.root).as_posix()
            parts = rel.split("/")
            src = f.read_text()
            code = strip_comments(src)
            is_feature = parts[0] == "feature" and len(parts) > 3
            ctx = parts[1] if is_feature else None
            layer = parts[2] if is_feature else None
            source_set = parts[4] if is_feature and parts[3] == "src" else None

            if is_feature and source_set == "main":
                self.check_imports(f, src, code, ctx, layer)

            if is_feature and layer == "domain" and source_set == "main":
                for m in ANDROID_IMPORT.finditer(code):
                    self.error(f, line_of(src, m.start()), "D", "domain sources import no Android framework (STD-CODE rule 2)")

            if not (ctx == "location" and layer == "platform"):
                for m in LOCATION_API.finditer(code):
                    api = m.group(1)
                    if ctx == "routing" and api == "android.location.Location":
                        continue  # C4: the LocationEngine adapter may build Location value objects
                    self.error(f, line_of(src, m.start()), "R3",
                               f"{api}: only feature/location/platform uses platform location APIs (Law 13)")
                for m in LOCATION_CALLS.finditer(code):
                    self.error(f, line_of(src, m.start()), "R3",
                               f"{m.group(1)}: only feature/location/platform requests location (Law 13; STD-CODE C4)")

            if rel.startswith("feature/trip/platform/src/main/") and "/feature/trip/platform/boot/" in rel:
                self.check_boot_file(f, src, code)

    def check_imports(self, f: Path, src: str, code: str, ctx: str, layer: str) -> None:
        for m in re.finditer(r"^\s*import\s+" + re.escape(PKG) + r"\.feature\.(\w+)\.(\w+)", code, re.M):
            dep_ctx, dep_layer = m.group(1), m.group(2)
            if dep_ctx == ctx:
                continue
            a, b = BC.get(ctx), BC.get(dep_ctx)
            where = f"feature/{ctx}/{layer} imports feature/{dep_ctx}/{dep_layer}"
            if dep_layer != "api":
                self.error(f, line_of(src, m.start()), "R1i", f"{where}: another context's internals; only its api/ is allowed")
            elif layer == "api" or a is None or b is None or (a, b) not in DECLARED:
                self.error(f, line_of(src, m.start()), "R1i", f"{where}: BC{a} -> BC{b} is not a declared api-level dependency")
            elif DECLARED[(a, b)] is not None and DECLARED[(a, b)] != layer:
                self.error(f, line_of(src, m.start()), "R1i", f"{where}: BC{a} -> BC{b} is declared for {DECLARED[(a, b)]}/ only")

    def check_boot_file(self, f: Path, src: str, code: str) -> None:
        for m in re.finditer(r"^\s*import\s+([\w.]+)", code, re.M):
            imp = m.group(1) + "."
            if imp.startswith(PKG + "."):
                if not imp.startswith(BOOT_ALLOWED):
                    self.error(f, line_of(src, m.start()), "R4",
                               f"the boot path imports only trip/domain, trip/data/bootrecord and trip/platform/alert, not {m.group(1)}")
            elif not imp.startswith(BOOT_THIRD_PARTY):
                self.error(f, line_of(src, m.start()), "R4", f"the boot path imports no third-party library ({m.group(1)})")
        for m in re.finditer(re.escape(PKG) + r"\.[\w.]+", code):
            if not re.match(r"\s*import\b", code[code.rfind("\n", 0, m.start()) + 1:m.start()]):
                ref = m.group(0) + "."
                if not ref.startswith(BOOT_ALLOWED):
                    self.error(f, line_of(src, m.start()), "R4", f"the boot path references {m.group(0)}")

    def check_manifests(self) -> None:
        boot_pkg = f"{PKG}.feature.trip.platform.boot."
        for mf in sorted(self.root.rglob("AndroidManifest.xml")):
            if "/build/" in mf.as_posix() or "/src/main/" not in mf.as_posix():
                continue
            xml = mf.read_text()
            module = mf.relative_to(self.root).as_posix().split("/src/")[0]
            namespace = self.namespace(module)
            for m in re.finditer(r"<receiver\b(.*?)(/>|</receiver>)", xml, re.S):
                body = m.group(0)
                direct = re.search(r'android:directBootAware\s*=\s*"true"', body)
                boot = re.search(r"BOOT_COMPLETED", body)
                if not (direct or boot):
                    continue
                name = re.search(r'android:name\s*=\s*"([^"]+)"', body)
                cls = name.group(1) if name else ""
                if cls.startswith(".") and namespace:
                    cls = namespace + cls
                if not cls.startswith(boot_pkg):
                    self.error(mf, line_of(xml, m.start()), "R4",
                               f"direct-boot receiver {cls} must live in feature/trip/platform/boot (STD-CODE rule 3)")

    def namespace(self, module: str) -> str | None:
        bf = self.root / module / "build.gradle.kts"
        if not bf.exists():
            return None
        m = re.search(r'namespace\s*=\s*"([^"]+)"', bf.read_text())
        return m.group(1) if m else None

    def run(self) -> int:
        self.check_graph()
        self.check_sources()
        self.check_manifests()
        for e in self.errors:
            print(e)
        print(f"module boundaries: {len(self.projects())} modules checked, {len(self.errors)} error(s)")
        return 1 if self.errors else 0


if __name__ == "__main__":
    sys.exit(Checker(Path(sys.argv[1] if len(sys.argv) > 1 else "android").resolve()).run())
