#!/usr/bin/env python3
"""Print the GitHub release description of a version, made from CHANGELOG.md.

Usage: tools/release_notes.py VERSION SHA256SUMS REPO_URL

SHA256SUMS lists the release files, which are expected next to it. GitHub shows every line break
of a release description, so the wrapped lines of the changelog are joined here. Text above the
first "###" of the section becomes the summary at the top.
"""

import math
import re
import sys
from pathlib import Path

CHANGELOG = Path(__file__).resolve().parent.parent / "CHANGELOG.md"
HEADING = re.compile(r"^## \[v([^\]]+)\]")
# Lines that start something of their own: headings, list items, quotes, tables, HTML, rules.
BLOCK_START = re.compile(r"\s*(#{1,6} |[-*+] |\d+[.)] |>|\||<|(-{3,}|\*{3,})\s*$)")
CLOSED_LINE = re.compile(r"\s*(#{1,6} |\||(-{3,}|\*{3,})\s*$)")


def join_wrapped_lines(text):
    lines = []
    in_code = False
    for line in text.splitlines():
        fence = line.lstrip().startswith("```")
        previous = lines[-1] if lines else ""
        wrapped = (
            not in_code
            and not fence
            and line.strip()
            and previous.strip()
            and not previous.lstrip().startswith("```")
            and not previous.endswith(("  ", "\\"))
            and not BLOCK_START.match(line)
            and not CLOSED_LINE.match(previous)
        )
        if wrapped:
            lines[-1] = f"{previous} {line.lstrip()}"
        else:
            lines.append(line)
        if fence:
            in_code = not in_code
    return "\n".join(lines)


def read_section(changelog, version):
    """The text of a version's section, and the version before it (None for the first one)."""
    lines = changelog.splitlines()
    headings = [(i, m[1]) for i, line in enumerate(lines) if (m := HEADING.match(line))]
    for n, (start, name) in enumerate(headings):
        if name == version:
            end, older = headings[n + 1] if n + 1 < len(headings) else (len(lines), None)
            return "\n".join(lines[start + 1 : end]).strip(), older
    raise SystemExit(f"CHANGELOG.md has no '## [v{version}]' section")


def release_notes(changelog, version, sums, repo_url):
    section, older = read_section(changelog, version)
    section = join_wrapped_lines(section)
    summary, changes = "", section
    if match := re.search(r"^### ", section, re.M):
        summary, changes = section[: match.start()].strip(), section[match.start() :]

    apks = []
    for line in sums.read_text().splitlines():
        sha, name = line.split()
        if name.endswith(".apk"):
            size = math.ceil((sums.parent / name).stat().st_size / 2**20)
            apks.append(f"- `{name}` ({size}M)\n  sha256: `{sha}`")

    links = f"[CHANGELOG.md]({repo_url}/blob/main/CHANGELOG.md)"
    if older:
        links = f"**Full changelog:** {repo_url}/compare/v{older}...v{version} | {links}"
    parts = [
        summary,
        "## What's new",
        changes,
        "## Download",
        "For 64-bit ARM phones with Android 8.0 or newer: "
        f"**`Kazetsumi-arm64-v8a-v{version}.apk`**.",
        "\n".join(apks),
        f"`gallery-dl-source-v{version}.zip` is not needed to use the app: it is the source of "
        "gallery-dl (GPL-2.0) and the Python libraries bundled in the APK, as published on PyPI.",
        links,
    ]
    return "\n\n".join(part for part in parts if part)


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    print(release_notes(CHANGELOG.read_text(), sys.argv[1], Path(sys.argv[2]), sys.argv[3]))
