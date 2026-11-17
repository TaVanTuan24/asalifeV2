#!/usr/bin/env python3
"""Pack a batch of style-B painted furniture onto a new painted atlas,
patch the manifest and licenses, write a contact sheet, and validate.

Reuses placement / gouache / packing from pack_painted_pilot.py.
Does not rewrite the starter-room preview or the six pilot atlas slots.
"""
from __future__ import annotations

import json, sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
import paint_key as pk
import pack_painted_pilot as pilot

ROOT = Path(__file__).resolve().parents[2]
WORK = Path("/workspace/asahome-painted")
GEN = WORK / "gen"
KEYED = WORK / "keyed"
PLACED = WORK / "placed"
PREVIEW = WORK / "preview"
ASSETS = ROOT / "asahome" / "assets"

ATLAS_KEY = "furniture_painted_b"
ATLAS_FILE = "atlases/asahome_furniture_painted_b.webp"

# Batch 1: beds, sofas, armchairs, cushion chair (10 items, all rotations 15)
ITEMS = {
    "bed_single_mint": {
        "footprint": (2, 1),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.92, "max_h": 200},
        "license_name": "Giường đơn bạc hà (hand-painted)",
    },
    "bed_double_lavender": {
        "footprint": (2, 2),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.92, "max_h": 200},
        "license_name": "Giường đôi oải hương (hand-painted)",
    },
    "bed_bunk_sky": {
        "footprint": (2, 1),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.88, "max_h": 280},
        "license_name": "Giường tầng xanh trời (hand-painted)",
    },
    "sofa_pink": {
        "footprint": (1, 2),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.90, "max_h": 150},
        "license_name": "Sofa hồng (hand-painted)",
    },
    "sofa_mint": {
        "footprint": (1, 2),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.90, "max_h": 150},
        "license_name": "Sofa bạc hà (hand-painted)",
    },
    "sofa_long_lavender": {
        "footprint": (2, 2),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.90, "max_h": 170},
        "license_name": "Sofa dài oải hương (hand-painted)",
    },
    "sofa_corner_peach": {
        "footprint": (2, 2),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.90, "max_h": 170},
        "license_name": "Sofa góc đào (hand-painted)",
    },
    "armchair_peach": {
        "footprint": (1, 1),
        "rotations": 15,
        "place": {"mode": "base", "base_w": 100, "max_h": 130},
        "license_name": "Ghế bành đào (hand-painted)",
    },
    "armchair_relax_sky": {
        "footprint": (1, 1),
        "rotations": 15,
        "place": {"mode": "base", "base_w": 110, "max_h": 130},
        "license_name": "Ghế thư giãn xanh trời (hand-painted)",
    },
    "chair_cushion_pink": {
        "footprint": (1, 1),
        "rotations": 15,
        "place": {"mode": "base", "base_w": 80, "max_h": 110},
        "license_name": "Ghế đệm hồng (hand-painted)",
    },
}


def load_source(fid: str, r: int) -> Image.Image:
    kpath = KEYED / f"{fid}_r{r}.png"
    if kpath.exists():
        return pk.tight_crop(Image.open(kpath).convert("RGBA"), pad=2)
    src = GEN / f"{fid}_r{r}.jpg"
    if not src.exists():
        raise SystemExit(f"missing {src}")
    im = pk.tight_crop(pk.chroma_key_connected(Image.open(src)))
    KEYED.mkdir(parents=True, exist_ok=True)
    im.save(kpath)
    return im


def contact_sheet(frames: dict, path: Path, title: str):
    ids = list(ITEMS)
    cols, rows = 4, len(ids)
    cell, pad, header = 260, 16, 48
    W = cols * cell + pad * 2
    H = rows * cell + pad * 2 + header
    sheet = Image.new("RGB", (W, H), (250, 244, 232))
    d = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 14)
        font_s = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 12)
    except Exception:
        font = font_s = ImageFont.load_default()
    d.text((pad, 14), title, font=font, fill=(90, 70, 60))
    for i, fid in enumerate(ids):
        for r in range(4):
            if r not in frames[fid]:
                continue
            im, _ = frames[fid][r]
            s = min((cell - 36) / im.width, (cell - 52) / im.height)
            nw, nh = max(1, int(im.width * s)), max(1, int(im.height * s))
            spr = im.resize((nw, nh), Image.Resampling.LANCZOS)
            x = pad + r * cell + (cell - nw) // 2
            y = pad + header + i * cell + (cell - 28 - nh) // 2
            bg = Image.new("RGBA", (nw, nh), (250, 244, 232, 255))
            bg.alpha_composite(spr)
            sheet.paste(bg.convert("RGB"), (x, y))
            d.text((pad + r * cell + 8, pad + header + (i + 1) * cell - 22),
                   f"{fid} r{r}", font=font_s, fill=(110, 90, 70))
    PREVIEW.mkdir(parents=True, exist_ok=True)
    sheet.save(path)
    print("contact", path, sheet.size)


def patch_licenses(ids):
    lpath = ASSETS / "licenses.json"
    L = json.loads(lpath.read_text())
    L["verifiedOn"] = "2026-11-17"
    src_url = "https://github.com/TaVanTuan24/asalifeV2/tree/agent/02c-painted"
    # keep the existing painted-ai source; just mark used
    for s in L.get("sources", []):
        if s.get("id") == "asalife-own-painted-ai":
            s["used"] = True
            if "batch 1" not in (s.get("modifications") or ""):
                s["modifications"] = (s.get("modifications") or "") + (
                    " Batch 1 (2026-11-17): ten more catalogue items (beds, sofas, armchairs,"
                    " cushion chair) painted in the same style-B set and packed to"
                    " asahome_furniture_painted_b.webp. armchair_relax_sky uses a border-connected"
                    " chroma key so sky-blue upholstery is not despilled to magenta."
                )
    painted = set(ids)
    L["assets"] = [a for a in L["assets"] if a.get("assetId") not in painted]
    for fid in ids:
        L["assets"].append({
            "assetId": fid,
            "kind": "furniture",
            "sourceId": "asalife-own-painted-ai",
            "originalAsset": "GenerateImage painted isometric, owned by project",
            "originalUrl": src_url,
            "author": "AsaLife project (AI-generated, owned by project)",
            "license": "CC0-1.0",
            "commercialUse": True,
            "attributionRequired": False,
            "localPath": f"asahome/assets/manifest.json#sprites.{fid} (atlases/asahome_furniture_painted_b.webp)",
        })
    lpath.write_text(json.dumps(L, ensure_ascii=False, indent=1) + "\n")

    md = (ASSETS / "LICENSES.md").read_text()
    # Collapse duplicated pilot banners into one current note + batch-1 sentence.
    banner = (
        "# AsaHome asset licenses\n\n"
        "> Updated 2026-11-17 (Asia/Bangkok) for style-B hand-painted art on branch `agent/02c-painted`.\n"
        "> The six starter-catalogue items plus starter floor/wall, and batch-1 furniture "
        f"({', '.join('`'+i+'`' for i in ids)}), were replaced with AI-generated art owned by "
        "the project (CC0-1.0, source `asalife-own-painted-ai`). Desk r0/r2 are painted 1×2 iso "
        "views constructed from the r1 wood palette. Remaining furniture "
        "is still Kenney CC0 as below. Catalog `nameVi` values were kept.\n\n"
    )
    # drop leading H1 and consecutive blockquote banners
    lines = md.splitlines()
    i = 0
    if lines and lines[0].startswith("# AsaHome"):
        i = 1
    while i < len(lines) and (lines[i].startswith(">") or lines[i].strip() == ""):
        i += 1
    rest = "\n".join(lines[i:])
    replacements = {}
    for fid in ids:
        replacements[f"`{fid}`"] = (
            f"| `{fid}` | furniture | GenerateImage painted isometric (style B) | "
            "AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | "
            f"asahome/assets/manifest.json#sprites.{fid} (atlases/asahome_furniture_painted_b.webp) |"
        )
    out = []
    for line in rest.splitlines():
        replaced = False
        for needle, newrow in replacements.items():
            if needle in line and line.startswith("|") and needle in (line.split("|")[1] if "|" in line else ""):
                out.append(newrow)
                replaced = True
                break
        if not replaced:
            out.append(line)
    text = banner + "\n".join(out) + "\n"
    sources_part = text.split("## Sources")[-1] if "## Sources" in text else ""
    if "| asalife-own-painted-ai |" not in sources_part:
        row = (
            "| asalife-own-painted-ai | [AsaHome hand-painted furniture (style B, GenerateImage)]"
            "(https://github.com/TaVanTuan24/asalifeV2/tree/agent/02c-painted) | AsaLife project "
            "(AI-generated, owned by project) | CC0-1.0 | yes | not required — Own AI-generated work. | "
            "Generated 2026-11-17 with GenerateImage from the approved style-B mockup |"
        )
        text = text.replace(
            "| asalife-own-procedural |",
            row + "\n| asalife-own-procedural |",
        )
    (ASSETS / "LICENSES.md").write_text(text)
    print("licenses patched")


def main():
    KEYED.mkdir(parents=True, exist_ok=True)
    PLACED.mkdir(parents=True, exist_ok=True)
    frames = {}
    for fid, meta in ITEMS.items():
        frames[fid] = {}
        for r in range(4):
            if not (meta["rotations"] & (1 << r)):
                continue
            im = load_source(fid, r)
            fw, fh = meta["footprint"]
            if r % 2:
                fw, fh = fh, fw
            placed, anc = pilot.place_on_footprint(im, fw, fh, meta["place"])
            placed.save(PLACED / f"{fid}_r{r}.png")
            frames[fid][r] = (placed, anc)
            print(f"placed {fid} r{r} {placed.size} anchor={anc}")

    atl, boxes = pilot.pack_atlas(frames)
    atl_path = ASSETS / ATLAS_FILE
    atl_path.parent.mkdir(parents=True, exist_ok=True)
    atl.save(atl_path, "WEBP", lossless=True, quality=100, method=6)
    print("atlas", atl.size, atl_path, "bytes", atl_path.stat().st_size)

    mpath = ASSETS / "manifest.json"
    m = json.loads(mpath.read_text())
    m["atlases"] = [a for a in m["atlases"] if a.get("key") != ATLAS_KEY]
    m["atlases"].append({
        "key": ATLAS_KEY,
        "file": ATLAS_FILE,
        "size": [atl.size[0], atl.size[1]],
    })
    for fid, meta in ITEMS.items():
        spr = {
            "atlas": ATLAS_KEY,
            "frames": {},
            "anchors": {},
        }
        for r, (im, anc) in frames[fid].items():
            spr["frames"][str(r)] = boxes[(fid, r)]
            spr["anchors"][str(r)] = anc
        first = next(iter(frames[fid]))
        spr["anchor"] = spr["anchors"][str(first)]
        m["sprites"][fid] = spr
        for f in m["furniture"]:
            if f["id"] == fid:
                f["rotations"] = meta["rotations"]
                f["license"] = "CC0-1.0"
                f["source"] = "AI-generated, owned by project"
                f["sourceAsset"] = "painted-style-B"
                f["licenseSourceId"] = "asalife-own-painted-ai"
    mpath.write_text(json.dumps(m, ensure_ascii=False, indent=1) + "\n")
    print("manifest patched")

    patch_licenses(list(ITEMS))
    contact_sheet(
        frames,
        PREVIEW / "contact_sheet_batch1.png",
        "AsaHome painted batch 1 — beds, sofas, armchairs, cushion chair",
    )

    import subprocess
    r = subprocess.run(
        [sys.executable, str(Path(__file__).resolve().parent / "validate_manifest.py"),
         "--assets", str(ASSETS)],
        cwd=str(ROOT),
    )
    print("validator exit", r.returncode)
    if r.returncode != 0:
        sys.exit(r.returncode)


if __name__ == "__main__":
    main()
