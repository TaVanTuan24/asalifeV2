#!/usr/bin/env python3
"""Copy the AsaLife v3 runtime assets into source sets and check the whitelist.

Runtime copies WebP and OGG only. Launcher PNGs are the single exception taken
from master/ui/android_res (decision D6). Master strips, WAVs, previews, and
1024px exports stay out of the APK.
"""

from __future__ import annotations

import argparse
import json
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / "art" / "asalife_assets_v3"
DRAWABLE = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "drawable"
AUDIO = ROOT / "shared" / "src" / "commonMain" / "composeResources" / "files" / "audio"
RES = ROOT / "androidApp" / "src" / "main" / "res"
WHITELIST = ROOT / "scripts" / "asset-whitelist.txt"
REGISTRY = ROOT / "shared" / "src" / "commonMain" / "kotlin" / "io" / "github" / "tavantuan24" / "asalife" / "art" / "AsaSpriteRegistry.kt"
DRAWABLES = ROOT / "shared" / "src" / "commonMain" / "kotlin" / "io" / "github" / "tavantuan24" / "asalife" / "art" / "ArtDrawables.kt"

LAUNCHER_DENSITIES = ("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi")
LAUNCHER_NAMES = (
    "ic_launcher.png",
    "ic_launcher_round.png",
    "ic_launcher_foreground.png",
    "ic_launcher_background.png",
    "ic_launcher_monochrome.png",
)
LAUNCHER_XML = ("ic_launcher.xml", "ic_launcher_round.xml")

RENAMES = {
    "accessories/icon_beret_1024_256.webp": "icon_beret_256.webp",
    "accessories/icon_glasses_1024_256.webp": "icon_glasses_256.webp",
}

ITEM_FILES = (
    "items/item_bento_256.webp",
    "items/item_desk_lamp_256.webp",
    "items/item_latte_256.webp",
    "items/item_sakura_notebook_256.webp",
    "items/item_sakura_pillow_256.webp",
    "items/item_sakura_vase_256.webp",
    "items/item_strawberry_cake_256.webp",
    "items/item_teddy_bear_256.webp",
    "items/item_xanhsm_uniform_256.webp",
    "items/item_outfit_beret_glasses_256.webp",
    "items/item_outfit_christmas_256.webp",
    "items/item_outfit_hoodie_256.webp",
    "items/item_outfit_school_256.webp",
    "items/item_outfit_sport_256.webp",
    "items/item_outfit_tet_256.webp",
    "items/item_outfit_yukata_256.webp",
)

UI_FILES = (
    "ui/icon_alarm_256.webp",
    "ui/icon_asa_coin_256.webp",
    "ui/icon_settings_256.webp",
    "ui/icon_tab_chat_256.webp",
    "ui/icon_tab_home_256.webp",
    "ui/icon_tab_quests_256.webp",
    "ui/icon_tab_shop_256.webp",
)

FX_FILES = (
    "fx/fx_coins_8f_256.webp",
    "fx/fx_hearts_8f_256.webp",
    "fx/fx_sparkle_9f_256.webp",
)

FORBIDDEN_PARTS = ("master", "previews", "1024", ".wav")


def drawable_name(relative: str) -> str:
    if relative in RENAMES:
        return RENAMES[relative]
    return Path(relative).name


def runtime_webp_sources() -> list[tuple[str, str]]:
    """Return (pack-relative source, drawable filename)."""
    pairs: list[tuple[str, str]] = []
    anim = PACK / "webp" / "anim"
    for path in sorted(anim.glob("*.webp")):
        pairs.append((f"webp/anim/{path.name}", path.name))
    accessories = PACK / "webp" / "accessories"
    for path in sorted(accessories.glob("overlay_glasses_*.webp")):
        pairs.append((f"webp/accessories/{path.name}", path.name))
    for relative in ("webp/" + item for item in (*ITEM_FILES, *UI_FILES, *FX_FILES)):
        pairs.append((relative, drawable_name(relative.removeprefix("webp/"))))
    pairs.append(("webp/accessories/icon_beret_1024_256.webp", "icon_beret_256.webp"))
    pairs.append(("webp/accessories/icon_glasses_1024_256.webp", "icon_glasses_256.webp"))
    pairs.append(("webp/room/room_bedroom_empty.webp", "room_bedroom_empty.webp"))
    return pairs


def audio_sources() -> list[str]:
    return sorted(path.name for path in (PACK / "audio").glob("*.ogg"))


def launcher_sources() -> list[tuple[str, str]]:
    pairs = []
    for density in LAUNCHER_DENSITIES:
        for name in LAUNCHER_NAMES:
            src = f"master/ui/android_res/mipmap-{density}/{name}"
            dest = f"mipmap-{density}/{name}"
            pairs.append((src, dest))
    for name in LAUNCHER_XML:
        src = f"master/ui/android_res/mipmap-anydpi-v26/{name}"
        dest = f"mipmap-anydpi-v26/{name}"
        pairs.append((src, dest))
    return pairs


def planned_copies() -> list[tuple[Path, Path, str]]:
    """(source, dest, whitelist key relative to repo)."""
    copies: list[tuple[Path, Path, str]] = []
    for src_rel, filename in runtime_webp_sources():
        source = PACK / src_rel
        dest = DRAWABLE / filename
        key = f"shared/src/commonMain/composeResources/drawable/{filename}"
        copies.append((source, dest, key))
    for name in audio_sources():
        source = PACK / "audio" / name
        dest = AUDIO / name
        key = f"shared/src/commonMain/composeResources/files/audio/{name}"
        copies.append((source, dest, key))
    for src_rel, dest_rel in launcher_sources():
        source = PACK / src_rel
        dest = RES / dest_rel
        key = f"androidApp/src/main/res/{dest_rel}"
        copies.append((source, dest, key))
    return copies


def assert_allowed(source: Path, dest: Path) -> None:
    rel = source.relative_to(PACK).as_posix()
    if "previews" in rel or rel.endswith(".wav") or "1024" in dest.name:
        raise SystemExit(f"refusing forbidden asset {rel} -> {dest.name}")
    if "master/" in rel and "master/ui/android_res/" not in rel:
        raise SystemExit(f"refusing master asset outside the launcher whitelist: {rel}")
    if dest.suffix.lower() == ".png" and "mipmap-" not in dest.as_posix():
        raise SystemExit(f"png is only allowed in mipmap launcher resources: {dest}")
    if "face_cutout" in rel or "playstore" in rel:
        raise SystemExit(f"refusing launcher master that is not a density resource: {rel}")


def write_whitelist(copies: list[tuple[Path, Path, str]]) -> None:
    lines = []
    for source, _dest, key in copies:
        rel = source.relative_to(ROOT).as_posix()
        lines.append(f"{key} <= {rel}")
    WHITELIST.write_text("\n".join(lines) + "\n", encoding="utf-8")


def sync(check: bool) -> int:
    copies = planned_copies()
    missing = [src for src, _dest, _key in copies if not src.is_file()]
    if missing:
        print("missing pack files:", file=sys.stderr)
        for path in missing:
            print(f"  {path}", file=sys.stderr)
        return 1
    for source, dest, _key in copies:
        assert_allowed(source, dest)
    if not check:
        DRAWABLE.mkdir(parents=True, exist_ok=True)
        AUDIO.mkdir(parents=True, exist_ok=True)
        for source, dest, _key in copies:
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source, dest)
        write_whitelist(copies)
        write_registry()
    problems = []
    expected_dest = {dest.resolve() for _src, dest, _key in copies}
    for source, dest, key in copies:
        if not dest.is_file():
            problems.append(f"missing {key}")
            continue
        if source.read_bytes() != dest.read_bytes():
            problems.append(f"out of date {key}")
    for folder in (DRAWABLE, AUDIO):
        if not folder.is_dir():
            problems.append(f"missing directory {folder}")
            continue
        for path in folder.rglob("*"):
            if path.is_file() and path.resolve() not in expected_dest:
                problems.append(f"unexpected resource {path.relative_to(ROOT)}")
    for density in LAUNCHER_DENSITIES:
        folder = RES / f"mipmap-{density}"
        if folder.is_dir():
            for path in folder.iterdir():
                if path.resolve() not in expected_dest:
                    problems.append(f"unexpected launcher file {path.relative_to(ROOT)}")
    if problems:
        print("asset sync check failed:", file=sys.stderr)
        for problem in problems:
            print(f"  {problem}", file=sys.stderr)
        return 1
    print(f"asset sync {'check' if check else 'copy'}: {len(copies)} files")
    return 0


def frame_size(value) -> tuple[int, int]:
    if isinstance(value, list):
        return int(value[0]), int(value[1])
    size = int(value)
    return size, size


def kotlin_bools(flags: list[bool]) -> str:
    return "listOf(" + ", ".join("true" if flag else "false" for flag in flags) + ")"


def write_registry() -> None:
    manifest = json.loads((PACK / "manifest.json").read_text(encoding="utf-8"))
    animations = manifest["animations"]
    strips = []
    for name, anim in animations.items():
        width, height = frame_size(anim["frame_size"])
        anchors = anim.get("accessory_anchors_per_frame")
        if anchors is None:
            base_name = anim.get("base_animation")
            anchors = animations[base_name]["accessory_anchors_per_frame"]
        flags = [bool(frame["glasses_visible"]) for frame in anchors]
        if len(flags) != int(anim["frames"]):
            raise SystemExit(f"{name} glasses flags {len(flags)} != frames {anim['frames']}")
        resource = Path(anim["webp"]).name.removesuffix(".webp")
        feet = int(anim.get("feet_baseline_y") or (405 if height == 448 else 341))
        strips.append(
            {
                "id": name,
                "resource": resource,
                "frames": int(anim["frames"]),
                "width": width,
                "height": height,
                "fps": int(anim["fps_suggest"]),
                "loop": bool(anim["loop"]),
                "feet": feet,
                "beret": name.endswith("_beret"),
                "flags": flags,
                "columns": int(anim.get("grid_columns") or anim["frames"]),
                "timeline": [(int(cell), int(ms)) for cell, ms in anim.get("timeline_ms", [])],
            }
        )
        timeline = strips[-1]["timeline"]
        if any(cell < 0 or cell >= int(anim["frames"]) or ms <= 0 for cell, ms in timeline):
            raise SystemExit(f"{name} timeline points outside its {anim['frames']} cells")
    if len(strips) != 48:
        raise SystemExit(f"expected 48 strips, found {len(strips)}")
    body = []
    body.append("package io.github.tavantuan24.asalife.art")
    body.append("")
    body.append("// Generated from art/asalife_assets_v3/manifest.json by scripts/sync-assets.py.")
    body.append("// Do not edit by hand. Re-run the sync script when the pack changes.")
    body.append("")
    body.append("enum class AsaOutfitId { DEFAULT, PAJAMA, OFFICE }")
    body.append("")
    body.append("enum class AsaStripState { IDLE, BLINK, TALKING, WAVE, CELEBRATE, WALK, SLEEPY, TYPING, EATING, SLEEPING, NAP, DRINKING, DRAG, LAND }")
    body.append("")
    body.append("data class SpriteStrip(")
    body.append("    val id: String,")
    body.append("    val resourceName: String,")
    body.append("    val frames: Int,")
    body.append("    val frameWidth: Int,")
    body.append("    val frameHeight: Int,")
    body.append("    val fps: Int,")
    body.append("    val loop: Boolean,")
    body.append("    val feetBaselineY: Int,")
    body.append("    val beret: Boolean,")
    body.append("    val glassesVisible: List<Boolean>,")
    body.append("    /** Cells per row. Strips without a timeline are one row. */")
    body.append("    val columns: Int = frames,")
    body.append("    /** Play order as cell indices, each with its own duration. Empty plays every cell at [fps]. */")
    body.append("    val timelineCells: List<Int> = emptyList(),")
    body.append("    val timelineMs: List<Int> = emptyList(),")
    body.append(")")
    body.append("")
    body.append("object AsaSpriteRegistry {")
    body.append("    const val FRAME_WIDTH = 384")
    body.append("    const val BODY_HEIGHT = 384")
    body.append("    const val BERET_HEIGHT = 448")
    body.append("    const val BODY_FEET_Y = 341")
    body.append("    const val BERET_FEET_Y = 405")
    body.append("    const val BERET_GLASSES_OFFSET_Y = BERET_HEIGHT - BODY_HEIGHT")
    body.append("    // TEMP mapping (D5): talking visemes closed=0, A=1, E=2, O=3.")
    body.append("    val TALKING_VISEMES = mapOf(\"closed\" to 0, \"A\" to 1, \"E\" to 2, \"O\" to 3)")
    body.append("")
    body.append("    val strips: List<SpriteStrip> = listOf(")
    for strip in strips:
        flags = kotlin_bools(strip["flags"])
        if strip["timeline"]:
            cells = ", ".join(str(cell) for cell, _ms in strip["timeline"])
            durations = ", ".join(str(ms) for _cell, ms in strip["timeline"])
            body.append(
                "        SpriteStrip(\"{id}\", \"{resource}\", {frames}, {width}, {height}, {fps}, {loop}, {feet}, {beret}, {flags}, {columns}, listOf({cells}), listOf({durations})),".format(
                    id=strip["id"],
                    resource=strip["resource"],
                    frames=strip["frames"],
                    width=strip["width"],
                    height=strip["height"],
                    fps=strip["fps"],
                    loop="true" if strip["loop"] else "false",
                    feet=strip["feet"],
                    beret="true" if strip["beret"] else "false",
                    flags=flags,
                    columns=strip["columns"],
                    cells=cells,
                    durations=durations,
                )
            )
            continue
        body.append(
            "        SpriteStrip(\"{id}\", \"{resource}\", {frames}, {width}, {height}, {fps}, {loop}, {feet}, {beret}, {flags}),".format(
                id=strip["id"],
                resource=strip["resource"],
                frames=strip["frames"],
                width=strip["width"],
                height=strip["height"],
                fps=strip["fps"],
                loop="true" if strip["loop"] else "false",
                feet=strip["feet"],
                beret="true" if strip["beret"] else "false",
                flags=flags,
            )
        )
    body.append("    )")
    body.append("")
    body.append("    private val byId = strips.associateBy { it.id }")
    body.append("")
    body.append("    /**")
    body.append("     * A beret request falls back to the plain strip when the pack has no beret")
    body.append("     * variant (the approved floating schedule motions are drawn without one).")
    body.append("     */")
    body.append("    fun strip(outfit: AsaOutfitId, state: AsaStripState, beret: Boolean): SpriteStrip {")
    body.append("        val id = buildString {")
    body.append("            append(\"chibi_\")")
    body.append("            append(outfit.name.lowercase())")
    body.append("            append('_')")
    body.append("            append(state.name.lowercase())")
    body.append("        }")
    body.append("        if (beret) byId[id + \"_beret\"]?.let { return it }")
    body.append("        return byId.getValue(id)")
    body.append("    }")
    body.append("")
    body.append("    fun glassesOverlay(outfit: AsaOutfitId, state: AsaStripState): SpriteStrip {")
    body.append("        val body = strip(outfit, state, beret = false)")
    body.append("        val resource = \"overlay_glasses_${outfit.name.lowercase()}_${state.name.lowercase()}_${body.frames}f_384\"")
    body.append("        return body.copy(id = resource, resourceName = resource, frameHeight = BODY_HEIGHT, feetBaselineY = BODY_FEET_Y, beret = false)")
    body.append("    }")
    body.append("}")
    body.append("")
    REGISTRY.parent.mkdir(parents=True, exist_ok=True)
    REGISTRY.write_text("\n".join(body), encoding="utf-8")
    write_drawables()


def write_drawables() -> None:
    names = sorted({filename.removesuffix(".webp") for _src, filename in runtime_webp_sources()})
    lines = [
        "package io.github.tavantuan24.asalife.art",
        "",
        "// Generated from the asset whitelist by scripts/sync-assets.py.",
        "",
        "import io.github.tavantuan24.asalife.resources.*",
        "import io.github.tavantuan24.asalife.resources.Res",
        "import org.jetbrains.compose.resources.DrawableResource",
        "",
        "fun artDrawable(name: String): DrawableResource = when (name) {",
    ]
    for name in names:
        lines.append(f"    \"{name}\" -> Res.drawable.{name}")
    lines.append("    else -> error(\"Unknown art resource $name\")")
    lines.append("}")
    lines.append("")
    DRAWABLES.write_text("\n".join(lines), encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()
    return sync(check=args.check)


if __name__ == "__main__":
    raise SystemExit(main())
