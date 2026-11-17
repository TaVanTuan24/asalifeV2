#!/usr/bin/env python3
"""Pack painted batches onto furniture_painted_b/c/d atlases."""
from __future__ import annotations

import json, subprocess, sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
import paint_key as pk
import pack_painted_pilot as pilot
import pack_painted_batch as b1

ROOT = b1.ROOT
WORK, GEN, KEYED, PLACED, PREVIEW, ASSETS = b1.WORK, b1.GEN, b1.KEYED, b1.PLACED, b1.PREVIEW, b1.ASSETS

# Honest aliases: only when the object is rotationally symmetric (or 180° symmetric).
BATCH2 = {
    "stool_bar_mint": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 85, "max_h": 120},
        "alias": {0: 0, 1: 0, 2: 0, 3: 0},
        "license_name": "Ghế quầy bạc hà (hand-painted)",
    },
    "bench_cushion_butter": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 100, "max_h": 120},
        "license_name": "Băng ghế đệm vàng bơ (hand-painted)",
    },
    "table_round_wood": {
        "footprint": (2, 2), "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.90, "max_h": 130},
        "alias": {0: 0, 1: 0, 2: 0, 3: 0},
        "license_name": "Bàn tròn gỗ (hand-painted)",
    },
    "table_cloth_pink": {
        "footprint": (1, 2), "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.90, "max_h": 120},
        "alias": {0: 0, 1: 1, 2: 0, 3: 1},
        "license_name": "Bàn khăn hồng (hand-painted)",
    },
    "table_coffee_wood": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 100, "max_h": 90},
        "alias": {0: 0, 1: 1, 2: 0, 3: 1},
        "license_name": "Bàn trà gỗ (hand-painted)",
    },
    "table_coffee_glass": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 100, "max_h": 90},
        "alias": {0: 0, 1: 0, 2: 0, 3: 0},
        "license_name": "Bàn trà kính (hand-painted)",
    },
    "side_table_drawers": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 100, "max_h": 110},
        "license_name": "Tủ đầu giường (hand-painted)",
    },
    "bookshelf_wide": {
        "footprint": (1, 2), "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.88, "max_h": 200},
        "license_name": "Kệ sách rộng (hand-painted)",
    },
    "bookshelf_low": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 100, "max_h": 120},
        "license_name": "Kệ sách thấp (hand-painted)",
    },
    "cabinet_tv": {
        "footprint": (1, 2), "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.90, "max_h": 120},
        "license_name": "Kệ TV (hand-painted)",
    },
}



BATCH3 = {
    "kitchen_fridge": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 95, "max_h": 196},
        "license_name": "Tủ lạnh (hand-painted)",
    },
    "kitchen_stove": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 100, "max_h": 128},
        "license_name": "Bếp nấu (hand-painted)",
    },
    "kitchen_cabinet": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 100, "max_h": 120},
        "license_name": "Tủ bếp (hand-painted)",
    },
    "kitchen_sink": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 100, "max_h": 136},
        "license_name": "Bồn rửa (hand-painted)",
    },
    "coffee_machine": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 64, "max_h": 76},
        "license_name": "Máy pha cà phê (hand-painted)",
    },
    "lamp_round_floor": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 40, "max_h": 196},
        "alias": {0: 0, 1: 0, 2: 0, 3: 0},
        "license_name": "Đèn cây tròn (hand-painted)",
    },
    "lamp_square_floor": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 36, "max_h": 196},
        "alias": {0: 0, 1: 0, 2: 0, 3: 0},
        "license_name": "Đèn cây vuông (hand-painted)",
    },
    "lamp_round_table": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 40, "max_h": 82},
        "alias": {0: 0, 1: 0, 2: 0, 3: 0},
        "license_name": "Đèn bàn (hand-painted)",
    },
    "lamp_wall": {
        "footprint": (1, 1), "rotations": 3,
        "place": {"mode": "wall", "max_w": 88, "max_h": 72, "gap": 6, "hang": 72},
        "license_name": "Đèn tường (hand-painted)",
    },
    "plant_small_a": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 36, "max_h": 58},
        "alias": {0: 0, 1: 0, 2: 0, 3: 0},
        "license_name": "Chậu cây nhỏ (hand-painted)",
    },
    "plant_small_b": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 36, "max_h": 54},
        "alias": {0: 0, 1: 0, 2: 0, 3: 0},
        "license_name": "Chậu sen đá (hand-painted)",
    },
}




BATCH4 = {
    "rug_rect_mint": {
        "footprint": (2, 3), "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.86, "max_h": 150},
        "alias": {0: 0, 1: 1, 2: 0, 3: 1},
        "license_name": "Thảm chữ nhật bạc hà (hand-painted)",
    },
    "rug_rounded_lavender": {
        "footprint": (2, 3), "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.72, "max_h": 130},
        "alias": {0: 0, 1: 1, 2: 0, 3: 1},
        "license_name": "Thảm bo góc oải hương (hand-painted)",
    },
    "rug_doormat": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.60, "max_h": 50},
        "alias": {0: 0, 1: 1, 2: 0, 3: 1},
        "license_name": "Thảm chùi chân (hand-painted)",
    },
    "teddy_bear": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 70, "max_h": 100},
        "license_name": "Gấu bông (hand-painted)",
    },
    "books_stack": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 48, "max_h": 50},
        "license_name": "Chồng sách (hand-painted)",
    },
    "radio_retro": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 56, "max_h": 72},
        "license_name": "Radio cổ (hand-painted)",
    },
    "tv_modern": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 92, "max_h": 110},
        "license_name": "TV (hand-painted)",
    },
    "laptop": {
        "footprint": (1, 1), "rotations": 15,
        "place": {"mode": "base", "base_w": 68, "max_h": 72},
        "license_name": "Laptop (hand-painted)",
    },
    "window_curtain_pink": {
        "footprint": (2, 1), "rotations": 3,
        "place": {"mode": "wall", "kind": "hung", "max_w": 154, "max_h": 204, "inset": 18, "below": -28},
        "license_name": "Cửa sổ rèm hồng (hand-painted)",
    },
    "window_small_mint": {
        "footprint": (1, 1), "rotations": 3,
        "place": {"mode": "wall", "kind": "hung", "max_w": 84, "max_h": 150, "inset": 12, "below": 19},
        "license_name": "Cửa sổ nhỏ bạc hà (hand-painted)",
    },
    "painting_sakura": {
        "footprint": (1, 1), "rotations": 3,
        "place": {"mode": "wall", "kind": "hung", "max_w": 72, "max_h": 96, "inset": 0, "below": 48},
        "license_name": "Tranh hoa anh đào (hand-painted)",
    },
    "clock_round": {
        "footprint": (1, 1), "rotations": 3,
        "place": {"mode": "wall", "kind": "hung", "max_w": 58, "max_h": 68, "inset": -5, "below": 68},
        "license_name": "Đồng hồ tròn (hand-painted)",
    },
    "mirror_wall": {
        "footprint": (1, 1), "rotations": 3,
        "place": {"mode": "wall", "kind": "hung", "max_w": 66, "max_h": 96, "inset": 3, "below": 39},
        "license_name": "Gương treo tường (hand-painted)",
    },
}


def place_on_wall(im: Image.Image, r: int, cfg: dict) -> tuple[Image.Image, list[float]]:
    """Scale a WALL item and set an ADR-014 anchor.

    Position is still P(pos) (top of the origin floor tile). r0 hangs on the
    y==0 back wall (origin side = left of the sprite); r1 hangs on the x==0
    wall (origin side = right of the sprite).

    kind=sconce: P sits just outside the sprite, `hang` px below the mount.
    kind=hung (windows, paintings, clocks, mirrors): `inset` is how far P is
    from the origin-side edge (negative = outside the sprite). `below` is how
    many pixels P sits below the sprite's bottom (negative = P is inside the
    sprite, near a sill). These are world pixels and are not scaled, so a
    larger painted window keeps the same sill height as Kenney.
    """
    im = pk.tight_crop(im, pad=2)
    max_w, max_h = cfg.get("max_w", 88), cfg.get("max_h", 72)
    scale = min(max_w / max(1, im.width), max_h / max(1, im.height))
    spr = im.resize((max(1, int(round(im.width * scale))),
                     max(1, int(round(im.height * scale)))), Image.Resampling.LANCZOS)
    spr = pilot.apply_gouache(spr, 0.10)
    kind = cfg.get("kind", "sconce")
    if kind == "sconce":
        gap = float(cfg.get("gap", 6))
        hang = float(cfg.get("hang", 72))
        mount_y = spr.height * 0.45
        ax = -gap if r == 0 else spr.width + gap
        ay = mount_y + hang
    else:
        inset = float(cfg.get("inset", 0))
        below = float(cfg.get("below", 48))
        ax = inset if r == 0 else spr.width - inset
        ay = spr.height + below
    return spr, [round(ax, 1), round(ay, 1)]


def load_source(fid: str, r: int, meta: dict) -> Image.Image:
    src_r = int((meta.get("alias") or {}).get(r, r))
    kpath = KEYED / f"{fid}_r{src_r}.png"
    if kpath.exists():
        return pk.tight_crop(Image.open(kpath).convert("RGBA"), pad=2)
    src = GEN / f"{fid}_r{src_r}.jpg"
    if not src.exists():
        raise SystemExit(f"missing {src}")
    im = pk.tight_crop(pk.chroma_key_connected(Image.open(src)))
    KEYED.mkdir(parents=True, exist_ok=True)
    im.save(kpath)
    return im


def contact_sheet(items: dict, frames: dict, path: Path, title: str):
    ids = list(items)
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


def patch_licenses(items: dict, atlas_file: str, note: str):
    lpath = ASSETS / "licenses.json"
    L = json.loads(lpath.read_text())
    L["verifiedOn"] = "2026-11-17"
    src_url = "https://github.com/TaVanTuan24/asalifeV2/tree/agent/02c-painted"
    for s in L.get("sources", []):
        if s.get("id") == "asalife-own-painted-ai":
            s["used"] = True
            if note and note not in (s.get("modifications") or ""):
                s["modifications"] = (s.get("modifications") or "") + " " + note
    ids = list(items)
    L["assets"] = [a for a in L["assets"] if a.get("assetId") not in set(ids)]
    for fid in ids:
        L["assets"].append({
            "assetId": fid, "kind": "furniture",
            "sourceId": "asalife-own-painted-ai",
            "originalAsset": "GenerateImage painted isometric, owned by project",
            "originalUrl": src_url,
            "author": "AsaLife project (AI-generated, owned by project)",
            "license": "CC0-1.0", "commercialUse": True, "attributionRequired": False,
            "localPath": f"asahome/assets/manifest.json#sprites.{fid} ({atlas_file})",
        })
    lpath.write_text(json.dumps(L, ensure_ascii=False, indent=1) + "\n")

    md = (ASSETS / "LICENSES.md").read_text()
    replacements = {}
    for fid in ids:
        replacements[f"`{fid}`"] = (
            f"| `{fid}` | furniture | GenerateImage painted isometric (style B) | "
            "AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | "
            f"asahome/assets/manifest.json#sprites.{fid} ({atlas_file}) |"
        )
    out = []
    for line in md.splitlines():
        replaced = False
        for needle, newrow in replacements.items():
            if line.startswith("|") and needle in (line.split("|")[1] if "|" in line else ""):
                out.append(newrow); replaced = True; break
        if not replaced:
            out.append(line)
    text = "\n".join(out) + "\n"
    if f"<!-- painted-{note[:24]} -->" not in text and note:
        text += f"\n<!-- painted-note -->\n{note}\n"
    (ASSETS / "LICENSES.md").write_text(text)
    print("licenses patched")


def pack_items(items: dict, atlas_key: str, atlas_file: str, title: str, sheet_name: str, license_note: str):
    KEYED.mkdir(parents=True, exist_ok=True)
    PLACED.mkdir(parents=True, exist_ok=True)
    frames = {}
    cache = {}  # (fid, src_r, fw, fh) -> (placed, anc)
    for fid, meta in items.items():
        frames[fid] = {}
        alias = {int(k): int(v) for k, v in (meta.get("alias") or {}).items()}
        for r in range(4):
            if not (meta["rotations"] & (1 << r)):
                continue
            src_r = alias.get(r, r)
            fw, fh = meta["footprint"]
            if r % 2:
                fw, fh = fh, fw
            key = (fid, src_r, fw, fh)
            if key in cache:
                placed, anc = cache[key]
            else:
                im = load_source(fid, r, meta)
                if meta["place"].get("mode") == "wall":
                    placed, anc = place_on_wall(im, r, meta["place"])
                else:
                    placed, anc = pilot.place_on_footprint(im, fw, fh, meta["place"])
                cache[key] = (placed, anc)
            placed.save(PLACED / f"{fid}_r{r}.png")
            frames[fid][r] = (placed, anc)
            print(f"placed {fid} r{r} {placed.size} anchor={anc} src=r{src_r}")

    atl, boxes = pilot.pack_atlas(frames)
    atl_path = ASSETS / atlas_file
    atl_path.parent.mkdir(parents=True, exist_ok=True)
    atl.save(atl_path, "WEBP", lossless=True, quality=100, method=6)
    print("atlas", atl.size, atl_path, "bytes", atl_path.stat().st_size)

    mpath = ASSETS / "manifest.json"
    m = json.loads(mpath.read_text())
    m["atlases"] = [a for a in m["atlases"] if a.get("key") != atlas_key]
    m["atlases"].append({"key": atlas_key, "file": atlas_file, "size": [atl.size[0], atl.size[1]]})
    for fid, meta in items.items():
        spr = {"atlas": atlas_key, "frames": {}, "anchors": {}}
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
                # do not touch nameVi, footprint, surfaceHeightPx, spots, layer, etc.
    mpath.write_text(json.dumps(m, ensure_ascii=False, indent=1) + "\n")
    print("manifest patched")
    patch_licenses(items, atlas_file, license_note)
    contact_sheet(items, frames, PREVIEW / sheet_name, title)
    return frames


def validate():
    r = subprocess.run(
        [sys.executable, str(Path(__file__).resolve().parent / "validate_manifest.py"),
         "--assets", str(ASSETS)],
        cwd=str(ROOT),
    )
    print("validator exit", r.returncode)
    if r.returncode != 0:
        sys.exit(r.returncode)


def main():
    # Rebuild batch 1 (includes chair r2 true back + bunk r2/r3 ladders) then pack batch 2.
    pack_items(
        b1.ITEMS, "furniture_painted_b", "atlases/asahome_furniture_painted_b.webp",
        "AsaHome painted batch 1 — beds, sofas, armchairs, cushion chair (r2/r3 fixes)",
        "contact_sheet_batch1.png",
        "Batch 1 rebuild 2026-11-17: chair_cushion_pink r2 is a true isometric back; bed_bunk_sky r2/r3 now have ladders.",
    )
    pack_items(
        BATCH2, "furniture_painted_c", "atlases/asahome_furniture_painted_c.webp",
        "AsaHome painted batch 2 — stools, benches, tables, shelves, TV cabinet",
        "contact_sheet_batch2.png",
        "Batch 2 (2026-11-17): ten more catalogue items packed to asahome_furniture_painted_c.webp. "
        "Round/symmetric pieces (stool, round table, glass coffee table) honestly alias all four yaws; "
        "table_cloth_pink and table_coffee_wood honestly alias 180° (r0=r2, r1=r3).",
    )
    validate()


if __name__ == "__main__":
    main()
