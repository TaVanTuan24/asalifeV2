#!/usr/bin/env python3
"""Fail if a debug APK packages master art, WAV, previews, or non-launcher PNGs.

APK size is printed and never fails the check (decision D4).
"""

from __future__ import annotations

import sys
import zipfile
from pathlib import Path

FORBIDDEN_SNIPPETS = (
    "/master/",
    "master/",
    "/previews/",
    "previews/",
    "ic_launcher_face_cutout_master",
)


def violations(names: list[str]) -> list[str]:
    problems = []
    for name in names:
        lower = name.lower()
        if lower.endswith(".wav"):
            problems.append(f"wav: {name}")
        if "_1024" in lower or lower.endswith("1024.png") or lower.endswith("1024.webp"):
            problems.append(f"1024: {name}")
        if any(snippet in lower for snippet in ("/master/", "/previews/", "face_cutout_master")):
            problems.append(f"forbidden path: {name}")
        if lower.endswith(".png") and "/mipmap-" not in lower and not lower.startswith("res/mipmap-"):
            # AndroidX core ships notification 9-patches. They are not app art.
            if "notification_" in lower or "notify_panel_" in lower:
                continue
            problems.append(f"png outside mipmap: {name}")
    return problems


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: check-apk-contents.py <apk>", file=sys.stderr)
        return 2
    apk = Path(sys.argv[1])
    if not apk.is_file():
        print(f"missing apk {apk}", file=sys.stderr)
        return 1
    with zipfile.ZipFile(apk) as archive:
        names = archive.namelist()
        size = apk.stat().st_size
    print(f"APK {apk.name} bytes={size}")
    groups = {"webp": 0, "ogg": 0, "png": 0, "wav": 0}
    for name in names:
        lower = name.lower()
        for suffix in groups:
            if lower.endswith("." + suffix):
                groups[suffix] += 1
    print("counts " + " ".join(f"{key}={value}" for key, value in groups.items()))
    found = violations(names)
    if found:
        print("APK content check failed:", file=sys.stderr)
        for problem in found:
            print(f"  {problem}", file=sys.stderr)
        return 1
    print("APK content check: PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
