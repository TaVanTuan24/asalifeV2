#!/usr/bin/env python3
"""Fail if an APK packages master art, WAV, previews, or non-launcher PNGs.

APK size is printed and never fails the check (decision D4).
"""

from __future__ import annotations

import sys
import zipfile
from pathlib import Path

FORBIDDEN_SNIPPETS = (
    "master/",
    "previews/",
    "ic_launcher_face_cutout_master",
)


def _androidx_notification_png(lower: str) -> bool:
    if not lower.endswith(".png"):
        return False
    slash = lower.rfind("/")
    folder = lower[: slash + 1] if slash >= 0 else ""
    filename = lower[slash + 1 :]
    in_drawable = folder.startswith("res/drawable") or "/res/drawable" in ("/" + folder)
    if not in_drawable:
        return False
    return filename.startswith("notification_") or filename.startswith("notify_panel_")


RULE_FILE = Path(__file__).with_name("apk-ignore-assets.txt")


def ignore_tokens(path: Path = RULE_FILE) -> list[str]:
    tokens = []
    for raw in path.read_text(encoding="utf-8").splitlines():
        token = raw.split("#", 1)[0].strip()
        if token:
            tokens.append(token)
    if any(token == "!*_1024*" for token in tokens):
        raise ValueError("!*_1024* is not a contains-match and is not part of the shared rule")
    return tokens


def _token_matches(token: str, filename: str) -> bool:
    body = token[1:] if token.startswith("!") else token
    if body.startswith("*") and body.endswith("*"):
        return False
    lowered = filename.lower()
    if body.startswith("*"):
        return lowered.endswith(body[1:].lower())
    if body.endswith("*"):
        return lowered.startswith(body[:-1].lower())
    return lowered == body.lower()


def violations(names: list[str], tokens: list[str] | None = None) -> list[str]:
    active = ignore_tokens() if tokens is None else tokens
    problems = []
    for name in names:
        lower = name.replace("\\", "/").lower()
        filename = lower.rsplit("/", 1)[-1]
        for token in active:
            if _token_matches(token, filename):
                kind = "wav" if token == "!*.wav" else "1024"
                problems.append(f"{kind}: {name}")
        if any(snippet in lower for snippet in FORBIDDEN_SNIPPETS):
            problems.append(f"forbidden path: {name}")
        if lower.endswith(".png") and "/mipmap-" not in lower and not lower.startswith("res/mipmap-"):
            if _androidx_notification_png(lower):
                continue
            problems.append(f"png outside mipmap: {name}")
    return problems


# These files live in composeResources and must be dropped by ignoreAssetsPattern.
PROBE_FILES = (
    "shared/src/commonMain/composeResources/files/asalife_probe_drop.wav",
    "shared/src/commonMain/composeResources/files/asalife_probe_1024.bin",
)


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: check-apk-contents.py <apk>", file=sys.stderr)
        return 2
    apk = Path(sys.argv[1])
    if not apk.is_file():
        print(f"missing apk {apk}", file=sys.stderr)
        return 1
    repo = Path(__file__).resolve().parents[1]
    missing_probes = [name for name in PROBE_FILES if not (repo / name).is_file()]
    if missing_probes:
        print("composeResources probes missing; cannot prove ignoreAssetsPattern:", file=sys.stderr)
        for name in missing_probes:
            print(f"  {name}", file=sys.stderr)
        return 1
    with zipfile.ZipFile(apk) as archive:
        names = archive.namelist()
    print(f"APK {apk.name} bytes={apk.stat().st_size}")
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
