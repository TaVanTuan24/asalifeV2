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
    return filename.startswith(
        (
            "notification_",
            "notify_panel_",
            # play-services-base (pulled in by Firebase in release)
            "common_google_signin_btn_",
            "common_full_open_on_phone",
            "googleg_",
        )
    )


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


def when_token(token: str) -> str:
    if token == "!*.wav":
        return "wav"
    if token.lower().endswith("readme.md"):
        return "readme"
    return "1024"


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
                kind = when_token(token)
                problems.append(f"{kind}: {name}")
        if any(snippet in lower for snippet in FORBIDDEN_SNIPPETS):
            problems.append(f"forbidden path: {name}")
        if lower.endswith(".png") and "/mipmap-" not in lower and not lower.startswith("res/mipmap-"):
            if _androidx_notification_png(lower):
                continue
            if _live2d_texture_png(lower):
                continue
            problems.append(f"png outside mipmap: {name}")
    return problems


def _live2d_texture_png(lower: str) -> bool:
    return lower.startswith("assets/live2d/") and lower.endswith(".png")


# Name inside Live2DCubismCore.aar (not libLive2DCubismCore.so).
CORE_LIBS = (
    "lib/arm64-v8a/libLive2DCubismCoreJNI.so",
    "lib/x86_64/libLive2DCubismCoreJNI.so",
)
HIYORI_MODEL = "assets/live2d/hiyori/hiyori.model3.json"


def core_requirements(names: list[str]) -> list[str]:
    lowered = {name.replace("\\", "/").lower() for name in names}
    problems = []
    for required in CORE_LIBS:
        if required.lower() not in lowered:
            problems.append(f"missing cubism core library: {required}")
    if HIYORI_MODEL not in lowered:
        problems.append(f"missing hiyori model: {HIYORI_MODEL}")
    return problems


def elf64_load_alignments(data: bytes) -> list[int]:
    if len(data) < 64 or data[:4] != b"\x7fELF":
        raise ValueError("not an ELF file")
    if data[4] != 2 or data[5] != 1:
        raise ValueError("expected ELF64 little-endian")
    import struct

    e_phoff = struct.unpack_from("<Q", data, 32)[0]
    e_phentsize = struct.unpack_from("<H", data, 54)[0]
    e_phnum = struct.unpack_from("<H", data, 56)[0]
    aligns = []
    for index in range(e_phnum):
        off = e_phoff + index * e_phentsize
        p_type, p_align = struct.unpack_from("<I", data, off)[0], struct.unpack_from("<Q", data, off + 48)[0]
        if p_type == 1:
            aligns.append(p_align)
    return aligns


def zip_payload_offset(apk_bytes: bytes, header_offset: int) -> int:
    import struct

    local = apk_bytes[header_offset : header_offset + 30]
    if local[:4] != b"PK\x03\x04":
        raise ValueError("missing zip local header")
    name_len, extra_len = struct.unpack_from("<HH", local, 26)
    return header_offset + 30 + name_len + extra_len


# These files live in composeResources and must be dropped by ignoreAssetsPattern.
PROBE_FILES = (
    "shared/src/commonMain/composeResources/files/asalife_probe_drop.wav",
    "shared/src/commonMain/composeResources/files/asalife_probe_1024.bin",
)


def main() -> int:
    args = sys.argv[1:]
    require_core = "--require-core" in args
    positional = [arg for arg in args if not arg.startswith("--")]
    if len(positional) != 1:
        print("usage: check-apk-contents.py <apk> [--require-core]", file=sys.stderr)
        return 2
    apk = Path(positional[0])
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
    if require_core:
        found.extend(core_requirements(names))
        apk_bytes = apk.read_bytes()
        with zipfile.ZipFile(apk) as archive:
            for info in archive.infolist():
                lowered = info.filename.replace("\\", "/").lower()
                if lowered not in {name.lower() for name in CORE_LIBS}:
                    continue
                payload = archive.read(info)
                try:
                    aligns = elf64_load_alignments(payload)
                except ValueError as error:
                    found.append(f"cubism core elf: {info.filename}: {error}")
                    continue
                print(f"{info.filename} elf_load_align={aligns}")
                if not aligns or any(align < 16384 for align in aligns):
                    found.append(f"cubism core is not 16 KB ELF-aligned: {info.filename} {aligns}")
                if info.compress_type != zipfile.ZIP_STORED:
                    found.append(f"cubism core so must be stored uncompressed: {info.filename}")
                    continue
                offset = zip_payload_offset(apk_bytes, info.header_offset)
                print(f"{info.filename} zip_payload_offset={offset}")
                if offset % 16384 != 0:
                    found.append(f"cubism core zip offset is not 16 KB aligned: {info.filename} {offset}")
    if found:
        print("APK content check failed:", file=sys.stderr)
        for problem in found:
            print(f"  {problem}", file=sys.stderr)
        return 1
    print("APK content check: PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
