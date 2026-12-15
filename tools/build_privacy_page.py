#!/usr/bin/env python3
"""Builds the privacy policy page from docs/release/PRIVACY-POLICY.md (stdlib only).

  python3 tools/build_privacy_page.py            write docs/pages/privacy/index.html
  python3 tools/build_privacy_page.py --check    fail if the committed page differs from the policy
  python3 tools/build_privacy_page.py --release OUT_DIR
        fill {{OPERATOR_EMAIL}}, {{DEVELOPER_NAME}} and {{EFFECTIVE_DATE}} from the environment
        variables KAIROS_OPERATOR_EMAIL, KAIROS_DEVELOPER_NAME and KAIROS_EFFECTIVE_DATE (set as
        GitHub Actions variables, never committed), write OUT_DIR/index.html, and FAIL if any
        {{...}} placeholder is left. Used only by the release step of .github/workflows/pages.yml.

The "Notes for the owner" section and HTML comments are dropped. The page has no script and no
external resource. Only https links and relative links are kept.
"""
from __future__ import annotations

import html
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "docs" / "release" / "PRIVACY-POLICY.md"
PAGE = ROOT / "docs" / "pages" / "privacy" / "index.html"
PLACEHOLDER = re.compile(r"\{\{[^}]*\}\}")
FILL = {
    "{{OPERATOR_EMAIL}}": "KAIROS_OPERATOR_EMAIL",
    "{{DEVELOPER_NAME}}": "KAIROS_DEVELOPER_NAME",
    "{{EFFECTIVE_DATE}}": "KAIROS_EFFECTIVE_DATE",
}

CSS = """
:root{color-scheme:light dark}
body{font:1rem/1.6 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif;max-width:46rem;margin:0 auto;padding:1.5rem 1rem 4rem}
h1{font-size:1.9rem;line-height:1.25}h2{font-size:1.35rem;margin-top:2.2rem}h3{font-size:1.1rem;margin-top:1.6rem}
a{color:#0b57d0}@media (prefers-color-scheme:dark){a{color:#a8c7fa}}
table{border-collapse:collapse;width:100%;margin:1rem 0;font-size:.95rem}
th,td{border:1px solid #8884;padding:.5rem .6rem;text-align:left;vertical-align:top}
th{background:#8882}code{font-family:ui-monospace,Menlo,Consolas,monospace;font-size:.9em;overflow-wrap:anywhere}
td{overflow-wrap:anywhere}
"""


def inline(text: str) -> str:
    codes: list[str] = []

    def stash(m: re.Match) -> str:
        codes.append("<code>" + html.escape(m.group(1), quote=False) + "</code>")
        return f"\x00{len(codes) - 1}\x00"

    text = re.sub(r"`([^`]+)`", stash, text)
    text = html.escape(text, quote=False)

    def link(m: re.Match) -> str:
        url = m.group(2)
        if not (url.startswith("https://") or url.startswith("/") or url.startswith("#")):
            return m.group(0)
        return f'<a href="{html.escape(url, quote=True)}">{m.group(1)}</a>'

    text = re.sub(r"\[([^\]]+)\]\(([^)\s]+)\)", link, text)
    text = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text)
    text = re.sub(r"(?<![\*\w])\*(?!\s)(.+?)(?<!\s)\*(?![\*\w])", r"<em>\1</em>", text)
    return re.sub(r"\x00(\d+)\x00", lambda m: codes[int(m.group(1))], text)


def split_row(line: str) -> list[str]:
    return [c.strip() for c in line.strip().strip("|").split("|")]


def convert(markdown: str) -> tuple[str, str]:
    """Returns (title, body html)."""
    cut = markdown.find("## Notes for the owner")
    if cut != -1:
        markdown = markdown[:cut].rstrip()
        markdown = re.sub(r"\n---\s*$", "", markdown)
    markdown = re.sub(r"<!--.*?-->", "", markdown, flags=re.S)
    lines = markdown.splitlines()
    out: list[str] = []
    title = "Privacy policy"
    i = 0
    while i < len(lines):
        line = lines[i]
        if not line.strip():
            i += 1
        elif line.startswith("#"):
            level = len(line) - len(line.lstrip("#"))
            text = line[level:].strip()
            if level == 1:
                title = text
            out.append(f"<h{level}>{inline(text)}</h{level}>")
            i += 1
        elif line.strip() == "---":
            out.append("<hr>")
            i += 1
        elif line.startswith("|"):
            rows = []
            while i < len(lines) and lines[i].startswith("|"):
                rows.append(lines[i])
                i += 1
            head, body = split_row(rows[0]), [split_row(r) for r in rows[2:]]
            t = "<table><thead><tr>" + "".join(f"<th>{inline(c)}</th>" for c in head) + "</tr></thead><tbody>"
            for r in body:
                t += "<tr>" + "".join(f"<td>{inline(c)}</td>" for c in r) + "</tr>"
            out.append(t + "</tbody></table>")
        elif line.startswith("- "):
            items: list[str] = []
            while i < len(lines) and (lines[i].startswith("- ") or (lines[i].startswith("  ") and lines[i].strip())):
                if lines[i].startswith("- "):
                    items.append(lines[i][2:].strip())
                else:
                    items[-1] += " " + lines[i].strip()
                i += 1
            out.append("<ul>" + "".join(f"<li>{inline(x)}</li>" for x in items) + "</ul>")
        else:
            para: list[str] = []
            while i < len(lines) and lines[i].strip() and not re.match(r"(#|\||- |---$)", lines[i]):
                para.append(lines[i].strip())
                i += 1
            sep = "<br>\n" if all(p.startswith("**") for p in para) else " "
            out.append("<p>" + sep.join(inline(p) for p in para) + "</p>")
    return title, "\n".join(out)


def page(markdown: str) -> str:
    title, body = convert(markdown)
    return (
        '<!DOCTYPE html>\n<html lang="en">\n<head>\n<meta charset="utf-8">\n'
        '<meta name="viewport" content="width=device-width, initial-scale=1">\n'
        f"<title>{html.escape(title)}</title>\n<style>{CSS}</style>\n</head>\n<body>\n<main>\n{body}\n</main>\n</body>\n</html>\n"
    )


def main(argv: list[str]) -> int:
    built = page(SOURCE.read_text(encoding="utf-8"))
    if argv[:1] == ["--check"]:
        if not PAGE.exists() or PAGE.read_text(encoding="utf-8") != built:
            print("docs/pages/privacy/index.html is out of date: run python3 tools/build_privacy_page.py", file=sys.stderr)
            return 1
        print("privacy page is up to date")
        return 0
    if argv[:1] == ["--release"] and len(argv) == 2:
        for token, env in FILL.items():
            value = os.environ.get(env, "").strip()
            if value:
                built = built.replace(token, html.escape(value, quote=False))
        left = sorted(set(PLACEHOLDER.findall(built)))
        if left:
            print("Privacy page not released: unfilled placeholders " + ", ".join(left), file=sys.stderr)
            print("Set the Actions variables " + ", ".join(FILL.values()) + ".", file=sys.stderr)
            return 1
        out = Path(argv[1])
        out.mkdir(parents=True, exist_ok=True)
        (out / "index.html").write_text(built, encoding="utf-8")
        print("privacy page staged with every placeholder filled")
        return 0
    if argv:
        print(__doc__, file=sys.stderr)
        return 2
    PAGE.parent.mkdir(parents=True, exist_ok=True)
    PAGE.write_text(built, encoding="utf-8")
    print(f"wrote {PAGE.relative_to(ROOT)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
