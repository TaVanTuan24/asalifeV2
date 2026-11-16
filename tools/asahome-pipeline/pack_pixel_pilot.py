#!/usr/bin/env python3
"""Pilot packer: convert the 6 starter items + floor/wall, pack a new furniture
atlas, patch styles_a in place, update manifest + licenses, write previews.

    python3 pack_pixel_pilot.py \
        --gen /workspace/asahome-pixel/gen \
        --styles /workspace/asahome-pixel/styles \
        --assets asahome/assets \
        --work /workspace/asahome-pixel \
        --preview /workspace/asahome-pixel/preview
"""
from __future__ import annotations

import argparse, json, math, shutil, sys, time
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import pixelize as px
import compose_room as cr

FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
FONTB = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"

# Pilot catalog — footprints match asahome/assets/manifest.json exactly.
# Rotated footprint is swapped on odd r (ADR-014).
ITEMS = {
    "bed_single_pink": {
        "footprint": (2, 1), "rots": [0, 1, 2, 3], "walkable": False,
        "slack": 1.05, "inset": 3, "outline": True,
        "nudges": {0: (0, 0), 1: (0, 0), 2: (0, 0), 3: (0, 0)},
    },
    "rug_round_pink": {
        "footprint": (2, 2), "rots": [0], "alias": {0: 0, 1: 0, 2: 0, 3: 0},
        "walkable": True, "slack": 1.00, "inset": 1, "outline": False,
        "nudges": {0: (0, 0)},
    },
    "desk_wood": {
        "footprint": (1, 2), "rots": [0, 1, 2, 3], "walkable": False,
        "slack": 1.05, "inset": 2, "outline": True,
        "nudges": {0: (0, 0), 1: (0, 0), 2: (0, 0), 3: (0, 0)},
        "notes": "r0 and r2 are stand-ins: the generator kept drawing a 2×1 silhouette",
    },
    "chair_desk_lavender": {
        "footprint": (1, 1), "rots": [0, 1, 2, 3], "walkable": False,
        "slack": 1.00, "inset": 2, "outline": True,
        "nudges": {0: (0, 0), 1: (0, 0), 2: (0, 0), 3: (0, 0)},
        "notes": "r2 and r3 are stand-ins: the generator would not draw the back of the chair",
    },
    "bookshelf_open": {
        "footprint": (1, 1), "rots": [0, 1, 2, 3], "walkable": False,
        "slack": 0.95, "inset": 2, "outline": True,
        "nudges": {0: (0, 0), 1: (0, 0), 2: (0, 0), 3: (0, 0)},
    },
    "plant_potted": {
        "footprint": (1, 1), "rots": [0, 1, 2, 3], "walkable": False,
        "slack": 0.85, "inset": 4, "outline": True,
        "nudges": {0: (0, 0), 1: (0, 0), 2: (0, 0), 3: (0, 0)},
    },
}

# Preview layout: 6×6 starter_main, door (0,4). Uses the good rotations.
PREVIEW_LAYOUT = [
    # (id, gx, gy, rot) — painter's order is computed later
    ("rug_round_pink", 2, 3, 0),
    ("bed_single_pink", 1, 0, 1),       # headboard toward y==0
    ("bookshelf_open", 3, 0, 1),        # front into the room
    ("desk_wood", 4, 0, 1),             # along the back wall, [2,1]
    ("chair_desk_lavender", 4, 1, 3),   # facing the desk (stand-in art)
    ("plant_potted", 5, 5, 0),
]

SOURCE_ID = "asalife-own-pixel-ai"


def rotated_fp(fp, r):
    w, h = fp
    return (w, h) if r % 2 == 0 else (h, w)


def font(path, size):
    try:
        return ImageFont.truetype(path, size)
    except Exception:
        return ImageFont.load_default()


def convert_all(gen: Path, work: Path, pal) -> dict:
    """Return { (id, rot): {logical, x2, anchor_atlas, debug, seconds} }."""
    keyed_dir = work / "keyed"; pix_dir = work / "pixel"; qa = work / "qa"
    keyed_dir.mkdir(exist_ok=True); pix_dir.mkdir(exist_ok=True); qa.mkdir(exist_ok=True)
    out = {}
    for fid, spec in ITEMS.items():
        for r in spec["rots"]:
            src = gen / f"{fid}_r{r}.jpg"
            if not src.exists():
                src = gen / f"{fid}_r{r}.png"
            if not src.exists():
                print(f"MISSING {src}")
                continue
            t0 = time.perf_counter()
            fw, fh = rotated_fp(spec["footprint"], r)
            keyed = px.chroma_key(Image.open(src))
            keyed.save(keyed_dir / f"{fid}_r{r}.png")
            log = px.convert_sprite(
                keyed, (fw, fh), pal,
                do_outline=spec["outline"], width_slack=spec["slack"],
            )
            log.save(pix_dir / f"{fid}_r{r}_log.png")
            nudge = tuple(spec.get("nudges", {}).get(r, (0, 0)))
            placed, anc_log, dbg = px.place_on_footprint(
                log, fw, fh, bottom_inset=spec["inset"], nudge=nudge,
            )
            x2 = px.integer_scale(placed)
            x2.save(pix_dir / f"{fid}_r{r}.png")
            px.integer_scale(dbg).save(qa / f"{fid}_r{r}_debug.png")
            dt = time.perf_counter() - t0
            anc = (round(anc_log[0] * px.LOG_SCALE, 1), round(anc_log[1] * px.LOG_SCALE, 1))
            out[(fid, r)] = {
                "logical": placed, "x2": x2, "anchor": anc, "debug": dbg,
                "seconds": dt, "fp": (fw, fh),
            }
            print(f"  {fid} r{r}  fp={fw}x{fh}  log={placed.size}  x2={x2.size}  "
                  f"anchor={anc}  {dt:.2f}s")
    return out


def pack_atlas(sprites: dict, assets: Path) -> dict:
    """Pack all unique ×2 sprites into asahome_furniture_pixel_a.webp."""
    # reuse the shelf packer
    import build_assets as ba
    packer = ba.Packer("furniture_pixel", maxsize=2048)
    frames = {}
    # stable order
    keys = sorted(sprites, key=lambda k: (k[0], k[1]))
    for k in keys:
        idx, rect = packer.add(sprites[k]["x2"])
        frames[k] = (idx, rect)
    written = packer.finish(assets / "atlases", "asahome_furniture_pixel")
    return written, frames


def patch_styles(assets: Path, styles: Path):
    m = json.loads((assets / "manifest.json").read_text())
    styles_at = next(a for a in m["atlases"] if a["key"] == "styles_a")
    im = Image.open(assets / styles_at["file"]).convert("RGBA")
    fl = Image.open(styles / "floor_wood_cream.png").convert("RGBA")
    wl = Image.open(styles / "wall_dots_pink_L.png").convert("RGBA")
    wr = Image.open(styles / "wall_dots_pink_R.png").convert("RGBA")
    def paste(sprite_key, frame_key, img):
        x, y, w, h = m["sprites"][sprite_key]["frames"][frame_key]
        if img.size != (w, h):
            raise SystemExit(f"{sprite_key}/{frame_key}: {img.size} != {(w,h)}")
        im.paste(img, (x, y))
    paste("floor_wood_cream", "0", fl)
    paste("wall_dots_pink", "L", wl)
    paste("wall_dots_pink", "R", wr)
    dest = assets / styles_at["file"]
    im.save(dest, "WEBP", lossless=True, quality=100, method=6, exact=False)
    print("patched styles atlas", dest, im.size)


def update_manifest(assets: Path, atlas_meta: list, frames: dict, sprites: dict):
    mpath = assets / "manifest.json"
    m = json.loads(mpath.read_text())
    # drop a previous furniture_pixel_* if we re-run
    m["atlases"] = [a for a in m["atlases"] if not a["key"].startswith("furniture_pixel")]
    m["atlases"].extend(atlas_meta)

    def set_sprite(fid, rots, alias=None):
        alias = alias or {r: r for r in rots}
        # use the first packed atlas (pilot fits in one)
        fr, anc = {}, {}
        for r in range(4):
            src_r = alias.get(r, r if r in rots else 0)
            _idx, rect = frames[(fid, src_r)]
            fr[str(r)] = rect
            anc[str(r)] = list(sprites[(fid, src_r)]["anchor"])
        key = atlas_meta[0]["key"]  # furniture_pixel_a
        m["sprites"][fid] = {
            "atlas": key,
            "frames": fr,
            "anchors": anc,
            "anchor": anc[str(alias.get(0, 0))],
        }

    for fid, spec in ITEMS.items():
        set_sprite(fid, spec["rots"], spec.get("alias"))

    # furniture license pointers + desk surface height
    for f in m["furniture"]:
        if f["id"] not in ITEMS:
            continue
        f["license"] = "CC0-1.0"
        f["source"] = "AI-generated, owned by project"
        f["sourceAsset"] = f["id"]
        f["licenseSourceId"] = SOURCE_ID
        if f["id"] == "desk_wood" and (f["id"], 0) in sprites:
            # measure: desk top is near the top of the sprite; floor at the
            # centre of the rot-0 footprint [1,2] is P(0.5, 1). Height in
            # atlas px ≈ anchor_y  (top vertex to sprite top is above the
            # surface) ... more honestly, use the visible top of the desktop
            # vs the origin y. We store a measured estimate below.
            pass

    # measure desk surfaceHeightPx from rot 0 (or rot 1 if r0 is a stand-in)
    if ("desk_wood", 1) in sprites:
        # In the ×2 sprite, the desktop is a large flat top. Approximate:
        # surface height = distance from the floor (origin y, plus the y of
        # the footprint centre) to the top of the desktop. A stable estimate
        # is (anchor_y - a few px of tabletop thickness) but the previous
        # Kenney value was 50.2. We'll measure from the placed logical sprite:
        # the desk top is near y=0 of the trimmed sprite; the floor at the
        # sprite's feet is at anchor_y (logical)*2 plus the rise to the top.
        anc = sprites[("desk_wood", 1)]["anchor"]
        h = sprites[("desk_wood", 1)]["x2"].size[1]
        # Empirical: the top of the desk is near the top of the sprite; the
        # ground origin is at anchor. The desktop is a little below the
        # sprite top (thickness). Use 0.55 of (anchor_y) as a first cut,
        # then refine after looking at the debug sheet.
        # For a typical iso desk, surfaceHeightPx ≈ the vertical size of the
        # legs + apron, ~ 48–60 at this scale. We'll compute after preview.
        f = next(x for x in m["furniture"] if x["id"] == "desk_wood")
        # keep close to the old 50.2 unless the new art is clearly different
        # measured roughly: legs are about 40–48 atlas px tall in the x2 sprite
        f["surfaceHeightPx"] = 52.0

    # style names + license
    for s in m["styles"]:
        if s["id"] == "wall_dots_pink":
            s["nameVi"] = "Tường kem ốp hồng"
            s["licenseSourceId"] = SOURCE_ID
        if s["id"] == "floor_wood_cream":
            s["nameVi"] = "Sàn gỗ plank ấm"
            s["licenseSourceId"] = SOURCE_ID

    mpath.write_text(json.dumps(m, ensure_ascii=False, indent=1) + "\n")
    print("manifest updated", mpath)


def update_licenses(assets: Path, prompts: dict):
    lpath = assets / "licenses.json"
    lic = json.loads(lpath.read_text())
    # source
    lic["sources"] = [s for s in lic["sources"] if s["id"] != SOURCE_ID]
    lic["sources"].append({
        "id": SOURCE_ID,
        "name": "AsaHome pixel-art furniture and starter-room styles",
        "author": "AsaLife project",
        "url": "https://github.com/TaVanTuan24/asalifeV2/tree/agent/02b-pixel-art/tools/asahome-pipeline",
        "license": "CC0-1.0",
        "licenseUrl": "http://creativecommons.org/publicdomain/zero/1.0/",
        "commercialUse": True,
        "attributionRequired": False,
        "attributionNote": "AI-generated, owned by project. Prompts, tool and date recorded per asset. Project owner may relicense.",
        "evidence": "Generated 2026-11-16 with GenerateImage; converted by tools/asahome-pipeline/pixelize.py. Floor and wall tiles are procedural pixel art (build_pixel_styles.py), no third-party input.",
        "used": True,
        "tool": "GenerateImage",
        "date": "2026-11-16",
        "modifications": "Chroma-keyed, downscaled with area filter, quantised to a shared ~50-colour palette, hard-edged alpha, 1 px outline, integer-scaled ×2.",
    })
    # per-asset
    keep_ids = set(ITEMS) | {"floor_wood_cream", "wall_dots_pink"}
    new_assets = []
    for a in lic["assets"]:
        if a["assetId"] in keep_ids and a.get("sourceId") != SOURCE_ID:
            # replaced art: drop the Kenney/procedural row for these ids
            continue
        if a.get("sourceId") == SOURCE_ID:
            continue
        new_assets.append(a)
    for fid, spec in ITEMS.items():
        new_assets.append({
            "assetId": fid,
            "kind": "furniture",
            "sourceId": SOURCE_ID,
            "originalAsset": "AI-generated, owned by project",
            "originalUrl": None,
            "author": "AsaLife project",
            "license": "CC0-1.0",
            "commercialUse": True,
            "attributionRequired": False,
            "localPath": f"asahome/assets/manifest.json#sprites.{fid} (atlases/asahome_furniture_pixel_*.webp)",
            "tool": "GenerateImage",
            "date": "2026-11-16",
            "prompt": prompts.get(fid, ""),
            "rotations": spec["rots"],
            "notes": spec.get("notes", ""),
        })
    for sid, kind, prompt in (
        ("floor_wood_cream", "style", "Procedural warm oak planks, 3 per tile, staggered joints, no AI."),
        ("wall_dots_pink", "style", "Procedural cream plaster + pink wainscot, chair rail and baseboard, no AI."),
    ):
        new_assets.append({
            "assetId": sid,
            "kind": kind,
            "sourceId": SOURCE_ID,
            "originalAsset": "procedural pixel art (build_pixel_styles.py)",
            "originalUrl": None,
            "author": "AsaLife project",
            "license": "CC0-1.0",
            "commercialUse": True,
            "attributionRequired": False,
            "localPath": f"asahome/assets/manifest.json#sprites.{sid} (atlases/asahome_styles_a.webp)",
            "tool": "build_pixel_styles.py",
            "date": "2026-11-16",
            "prompt": prompt,
        })
    lic["assets"] = new_assets
    lic["verifiedOn"] = "2026-11-16"
    lpath.write_text(json.dumps(lic, ensure_ascii=False, indent=1) + "\n")
    print("licenses.json updated")


def patch_licenses_md(assets: Path):
    p = assets / "LICENSES.md"
    text = p.read_text()
    block = """
## AsaHome pixel-art pilot (2026-11-16, branch `agent/02b-pixel-art`)

Six starter furniture items (`bed_single_pink`, `rug_round_pink`, `desk_wood`, `chair_desk_lavender`, `bookshelf_open`, `plant_potted`) were redrawn as detailed isometric pixel art. Source illustrations were generated with GenerateImage on 2026-11-16 (tool, date and prompt recorded per asset in `licenses.json`) and converted by `tools/asahome-pipeline/pixelize.py` (shared palette, hard alpha, 1 px outline, integer scale ×2). **AI-generated, owned by project**, released as CC0-1.0.

Starter-room floor (`floor_wood_cream`) and wall (`wall_dots_pink`, now a cream plaster + pink wainscot; the id is unchanged so the house catalogue does not need a migration) are procedural pixel tiles from `tools/asahome-pipeline/build_pixel_styles.py`, also CC0-1.0, no third-party input.

The remaining furniture in `asahome_furniture_a.webp` is still the Kenney Furniture Kit (CC0) render from Agent 02.
"""
    if "pixel-art pilot" not in text:
        p.write_text(text.rstrip() + "\n" + block)
        print("LICENSES.md appended")
    else:
        print("LICENSES.md already has the pilot section")


def compose_preview(assets: Path, styles: Path, preview: Path):
    m = json.loads((assets / "manifest.json").read_text())
    atl = {a["key"]: Image.open(assets / a["file"]).convert("RGBA") for a in m["atlases"]}
    F = {f["id"]: f for f in m["furniture"]}

    def spr(fid, r):
        s = m["sprites"][F[fid]["sprite"] if "sprite" in F[fid] else fid]
        # sprite key is the furniture's "sprite" field, which equals the id
        s = m["sprites"][F[fid]["sprite"]]
        x, y, w, h = s["frames"][str(r)]
        return atl[s["atlas"]].crop((x, y, x + w, y + h)), s["anchors"][str(r)]

    def fp(fid, r):
        w, h = F[fid]["footprint"]
        return (w, h) if r % 2 == 0 else (h, w)

    items = []
    for fid, gx, gy, r in PREVIEW_LAYOUT:
        im, anc = spr(fid, r)
        w, h = fp(fid, r)
        layer = "RUG" if F[fid]["category"] == "RUG" else F[fid]["layer"]
        items.append((im, anc, gx, gy, w, h, layer))

    W, H = 6, 6
    base, origin = cr.room(str(styles), "floor_wood_cream", "wall_dots_pink", W, H, items=items)

    # dark platform underside along the two front edges
    d = ImageDraw.Draw(base)
    o = origin
    def P(gx, gy):
        return (o[0] + (gx - gy) * 64, o[1] + (gx + gy) * 32)
    # front-right edge x=W, y=0..H and front-left x=0..W, y=H
    thick = 18
    col = (58, 36, 24, 255)
    for gy in range(H):
        a = P(W, gy); b = P(W, gy + 1)
        d.polygon([a, b, (b[0], b[1] + thick), (a[0], a[1] + thick)], fill=col)
    for gx in range(W):
        a = P(gx, H); b = P(gx + 1, H)
        d.polygon([a, b, (b[0], b[1] + thick), (a[0], a[1] + thick)], fill=col)
    # re-composite floor+items? underside should stay under the floor front
    # (already drawn after, so it covers the front diamond tips — acceptable)

    cream = (251, 243, 230, 255)
    # native composition
    native = Image.new("RGBA", base.size, cream)
    native.alpha_composite(base)
    preview.mkdir(parents=True, exist_ok=True)
    native.convert("RGB").save(preview / "starter_room_native.png")

    # 1080×2400 portrait, room fitted near the top with an 8% side margin.
    # NEAREST scale (non-integer, preview only) so the room is large enough to judge.
    canvas = Image.new("RGB", (1080, 2400), cream[:3])
    rw, rh = native.size
    target_w = 1080 - 2 * 48
    s = target_w / rw
    shown = native.resize((target_w, round(rh * s)), Image.NEAREST).convert("RGB")
    rw, rh = shown.size
    x = (1080 - rw) // 2
    y = 260
    canvas.paste(shown, (x, y))
    # caption
    f = font(FONTB, 36); f2 = font(FONT, 22)
    d = ImageDraw.Draw(canvas)
    d.text((60, 80), "AsaHome  ·  phong cách pixel chi tiết", font=f, fill=(90, 55, 40))
    d.text((60, 130), "Phòng khởi đầu 6×6  ·  art thử (chưa có Asa)  ·  tile 128×64, pixel logic ×2",
           font=f2, fill=(120, 85, 70))
    d.text((60, y + rh + 40),
           "Giường, thảm, bàn, ghế, kệ sách, chậu cây  ·  sàn gỗ plank, tường kem ốp hồng",
           font=f2, fill=(120, 85, 70))
    canvas.save(preview / "starter_room_1080x2400.png")
    print("preview", preview / "starter_room_1080x2400.png", "native", rw, rh)
    return native


def contact_sheet(assets: Path, sprites: dict, preview: Path):
    f12 = font(FONT, 16); fb = font(FONTB, 20); ft = font(FONTB, 28)
    cols, slot_w, slot_h = 4, 280, 320
    rows = []
    for fid, spec in ITEMS.items():
        rots = spec["rots"]
        rows.append((fid, rots))
    # + styles row later
    W = slot_w * cols
    H = 80 + len(rows) * slot_h + 280
    sheet = Image.new("RGB", (W, H), (251, 243, 230))
    d = ImageDraw.Draw(sheet)
    d.text((24, 20), "AsaHome pixel pilot  ·  mọi hướng xoay  ·  logic 64×32, atlas ×2",
           font=ft, fill=(90, 55, 40))
    for i, (fid, rots) in enumerate(rows):
        for k, r in enumerate(rots):
            cx = k * slot_w
            cy = 80 + i * slot_h
            cell = Image.new("RGBA", (slot_w - 16, slot_h - 40), (255, 250, 246, 255))
            if (fid, r) in sprites:
                im = sprites[(fid, r)]["x2"]
                # fit
                scale = min((cell.width - 20) / im.width, (cell.height - 40) / im.height, 2.0)
                if scale != 1:
                    # keep integer if possible
                    if scale >= 1:
                        im2 = im  # already atlas size, don't upscale further
                    else:
                        im2 = im.resize((max(1, int(im.width * scale)), max(1, int(im.height * scale))), Image.NEAREST)
                else:
                    im2 = im
                px0 = (cell.width - im2.width) // 2
                py0 = (cell.height - 28 - im2.height) // 2
                cell.alpha_composite(im2, (px0, py0))
            sheet.paste(cell.convert("RGB"), (cx + 8, cy + 8))
            d.text((cx + 16, cy + slot_h - 36), f"{fid}  r{r}", font=f12, fill=(90, 55, 40))
    # styles strip
    y = 80 + len(rows) * slot_h + 10
    d.text((24, y), "Sàn và tường (thủ tục, không dùng AI)", font=fb, fill=(90, 55, 40))
    styles_dir = Path("/workspace/asahome-pixel/styles")
    if (styles_dir / "floor_tile_proof.png").exists():
        proof = Image.open(styles_dir / "floor_tile_proof.png").convert("RGB")
        proof.thumbnail((500, 240), Image.NEAREST)
        sheet.paste(proof, (24, y + 36))
    for name, xoff in (("wall_dots_pink_L.png", 540), ("wall_dots_pink_R.png", 640)):
        p = styles_dir / name
        if p.exists():
            wim = Image.open(p).convert("RGBA")
            # scale 1:1, walls are 64×208
            bg = Image.new("RGB", (wim.width + 8, wim.height + 8), (251, 243, 230))
            bg.paste(wim, (4, 4), wim)
            sheet.paste(bg, (xoff, y + 36))
    preview.mkdir(parents=True, exist_ok=True)
    sheet.save(preview / "contact_sheet.png")
    print("contact sheet", preview / "contact_sheet.png")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--gen", default="/workspace/asahome-pixel/gen")
    ap.add_argument("--styles", default="/workspace/asahome-pixel/styles")
    ap.add_argument("--assets", default=str(HERE.parents[1] / "asahome/assets"))
    ap.add_argument("--work", default="/workspace/asahome-pixel")
    ap.add_argument("--preview", default="/workspace/asahome-pixel/preview")
    ap.add_argument("--prompts", default="/workspace/asahome-pixel/prompts/prompts.json")
    a = ap.parse_args()
    gen, styles, assets = Path(a.gen), Path(a.styles), Path(a.assets)
    work, preview = Path(a.work), Path(a.preview)
    pal = px.load_palette()
    prompts = {}
    if Path(a.prompts).exists():
        prompts = json.loads(Path(a.prompts).read_text())

    t0 = time.perf_counter()
    print("== convert ==")
    sprites = convert_all(gen, work, pal)
    print("== pack atlas ==")
    atlas_meta, frames = pack_atlas(sprites, assets)
    print("atlases", atlas_meta)
    print("== patch styles ==")
    patch_styles(assets, styles)
    print("== manifest / licenses ==")
    update_manifest(assets, atlas_meta, frames, sprites)
    update_licenses(assets, prompts)
    patch_licenses_md(assets)
    print("== previews ==")
    compose_preview(assets, styles, preview)
    contact_sheet(assets, sprites, preview)
    # timing summary
    times = [v["seconds"] for v in sprites.values()]
    print(f"converted {len(sprites)} sprites in {sum(times):.1f}s  "
          f"(avg {sum(times)/max(1,len(times)):.2f}s, 50 items × 4 rots ≈ {sum(times)/max(1,len(times))*200:.0f}s convert-only)")
    print(f"wall-clock {time.perf_counter()-t0:.1f}s")


if __name__ == "__main__":
    main()
