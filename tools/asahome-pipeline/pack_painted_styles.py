#!/usr/bin/usr/bin/env python3
"""Paint the remaining 10 floor/wall styles and the 5 house thumbnails.

Textures come from GenerateImage (style B). Floors and walls are projected
with the existing ADR-014 masks in build_styles.py and patched in place in
asahome_styles_a.webp / asahome_houses_a.webp. Catalog nameVi, sprite keys,
frame boxes, and anchors are not changed.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_styles as bs
import compose_room as cr
import pack_painted_pilot as pilot

ROOT = Path("/workspace/asahome-painted-wt")
ASSETS = ROOT / "asahome/assets"
GEN = Path("/workspace/asahome-painted/gen")
STYLES_OUT = Path("/workspace/asahome-painted/styles")
QA = Path("/workspace/asahome-painted/qa")
PREVIEW = Path("/workspace/asahome-painted/preview")

FLOOR_TEX = {
    "floor_wood_honey": "tex_floor_wood_honey.jpg",
    "floor_tile_mint": "tex_floor_tile_mint.jpg",
    "floor_carpet_pink": "tex_floor_carpet_pink.jpg",
    "floor_marble_lavender": "tex_floor_marble_lavender.jpg",
    "floor_tatami_butter": "tex_floor_tatami_butter.jpg",
}
WALL_TEX = {
    "wall_plain_cream": "tex_wall_plain_cream.jpg",
    "wall_stripe_mint": "tex_wall_stripe_mint.jpg",
    "wall_wainscot_sky": "tex_wall_wainscot_sky.jpg",
    "wall_stars_lavender": "tex_wall_stars_lavender.jpg",
    "wall_brick_peach": "tex_wall_brick_peach.jpg",
}

# Same 4x4 shop-card layouts as build_assets.py
HOUSE_CARDS = {
    "starter_room": [("bed_single_pink", 1, 0, 0), ("plant_small_a", 0, 3, 0), ("rug_round_pink", 1, 2, 0)],
    "cozy_studio": [("sofa_mint", 0, 1, 0), ("table_coffee_wood", 2, 1, 1), ("lamp_round_floor", 3, 0, 0)],
    "modern_apartment": [("sofa_long_lavender", 0, 1, 0), ("cabinet_tv", 3, 1, 2), ("plant_potted", 3, 0, 0)],
    "townhouse": [("bookshelf_wide", 0, 0, 0), ("armchair_peach", 2, 1, 0), ("lamp_square_floor", 0, 3, 0)],
    "dream_villa": [("bed_double_lavender", 0, 0, 0), ("window_curtain_pink", 0, 0, 0), ("plant_potted", 3, 3, 0)],
}

# Existing atlas slots (do not move)
STYLE_BOXES = {
    "floor_wood_honey": {"0": [132, 2, 128, 64]},
    "floor_tile_mint": {"0": [262, 2, 128, 64]},
    "floor_carpet_pink": {"0": [392, 2, 128, 64]},
    "floor_marble_lavender": {"0": [522, 2, 128, 64]},
    "floor_tatami_butter": {"0": [652, 2, 128, 64]},
    "wall_plain_cream": {"L": [782, 2, 64, 208], "R": [848, 2, 64, 208]},
    "wall_stripe_mint": {"L": [68, 212, 64, 208], "R": [134, 212, 64, 208]},
    "wall_wainscot_sky": {"L": [200, 212, 64, 208], "R": [266, 212, 64, 208]},
    "wall_stars_lavender": {"L": [332, 212, 64, 208], "R": [398, 212, 64, 208]},
    "wall_brick_peach": {"L": [464, 212, 64, 208], "R": [530, 212, 64, 208]},
}
HOUSE_BOXES = {
    "house_starter_room": [2, 2, 256, 216],
    "house_cozy_studio": [260, 2, 256, 216],
    "house_modern_apartment": [518, 2, 256, 216],
    "house_townhouse": [776, 2, 256, 216],
    "house_dream_villa": [1034, 2, 256, 216],
}


def finish_floor(im: Image.Image) -> Image.Image:
    im = im.convert("RGBA")
    im.putalpha(bs.diamond_mask())
    im = pilot.apply_gouache(im, 0.08)
    im.putalpha(bs.diamond_mask())
    return im


def paint_wood_diamond(tex: Image.Image, seed: int = 11) -> Image.Image:
    """Same irregular-plank projector as the cream floor, tinted from this texture."""
    tex = tex.convert("RGB")
    arr = np.asarray(tex)
    h, w = arr.shape[:2]
    c0 = np.median(arr[h // 5: 4 * h // 5, w // 5: 4 * w // 5].reshape(-1, 3), axis=0).astype(np.float32)
    plank_tints = [
        np.array([1.000, 0.995, 0.980]),
        np.array([0.986, 0.978, 0.962]),
        np.array([1.010, 1.000, 0.985]),
        np.array([0.992, 0.984, 0.968]),
        np.array([1.006, 0.998, 0.978]),
        np.array([0.978, 0.972, 0.955]),
    ]
    plank_cols = [c0 * t for t in plank_tints]
    tw, th = 128, 64
    out = np.zeros((th, tw, 4), dtype=np.uint8)
    rng = np.random.RandomState(seed)
    grain = rng.randn(th, tw).astype(np.float32)
    for _ in range(4):
        grain = (
            grain
            + np.roll(grain, 1, 1) + np.roll(grain, -1, 1)
            + 0.4 * np.roll(grain, 1, 0) + 0.4 * np.roll(grain, -1, 0)
        ) / 3.8
    widths = (0.14, 0.18, 0.15, 0.19, 0.16, 0.18)
    joints = (0.22, 0.71, 0.41, 0.88, 0.15, 0.58)
    for y in range(th):
        for x in range(tw):
            px, py = x + 0.5 - 64, y + 0.5
            xt = (px / 64.0 + py / 32.0) / 2.0
            yt = (py / 32.0 - px / 64.0) / 2.0
            if xt < -0.002 or yt < -0.002 or xt > 1.002 or yt > 1.002:
                continue
            xt = float(np.clip(xt, 0, 0.9999))
            yt = float(np.clip(yt, 0, 0.9999))
            acc = 0.0
            pl = 0
            local = 0.0
            for i, wi in enumerate(widths):
                if yt < acc + wi or i == len(widths) - 1:
                    pl = i
                    local = (yt - acc) / wi
                    break
                acc += wi
            col = plank_cols[pl].copy()
            col = col * (1.0 + 0.050 * grain[y, x])
            seam = 0.0
            if local < 0.07:
                seam = (0.07 - local) / 0.07 * 0.09
            if local > 0.93:
                seam = max(seam, (local - 0.93) / 0.07 * 0.07)
            joint = joints[pl]
            if abs(xt - joint) < 0.016:
                seam = max(seam, (0.016 - abs(xt - joint)) / 0.016 * 0.09)
            col = col * (1.0 - seam)
            col = col * (0.975 + 0.05 * xt)
            out[y, x, :3] = np.clip(col, 0, 255).astype(np.uint8)
            out[y, x, 3] = 255
    return finish_floor(Image.fromarray(out, "RGBA"))


def clean_checker(tex: Image.Image) -> Image.Image:
    """Rebuild a seamless 2x2 mint/cream tile from the painted swatch."""
    tex = tex.convert("RGB").resize((512, 512), Image.Resampling.LANCZOS)
    # sample tile faces (inset past the grout) and grout colour
    faces = [
        tex.crop((16, 16, 240, 240)),
        tex.crop((272, 16, 496, 240)),
        tex.crop((16, 272, 240, 496)),
        tex.crop((272, 272, 496, 496)),
    ]
    grout = tuple(int(v) for v in np.median(np.asarray(tex)[250:262, 0:512].reshape(-1, 3), axis=0))
    out = Image.new("RGB", (bs.S, bs.S), grout)
    cell = bs.S // 2
    inset = 3
    for i, face in enumerate(faces):
        r, c = divmod(i, 2)
        tile = face.resize((cell - 2 * inset, cell - 2 * inset), Image.Resampling.LANCZOS)
        out.paste(tile, (c * cell + inset, r * cell + inset))
    return out


def tint_carpet(tex: Image.Image) -> Image.Image:
    """Keep the painted pile, nudge a little toward dusty pink so it reads as hồng."""
    arr = np.asarray(tex.convert("RGB")).astype(np.float32)
    target = np.array([249.0, 211.0, 221.0], dtype=np.float32)
    arr = arr * 0.72 + target * 0.28
    im = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    im = im.filter(ImageFilter.GaussianBlur(radius=0.8))
    return pilot.make_seamless(im, blend=64)


def marble_tex(tex: Image.Image) -> Image.Image:
    im = pilot.make_seamless(tex.convert("RGB").resize((512, 512), Image.Resampling.LANCZOS), blend=80)
    im = im.resize((bs.S, bs.S), Image.Resampling.LANCZOS)
    # very faint 2x2 slab seams, like Kenney but painted-soft
    d = ImageDraw.Draw(im, "RGBA")
    mid = bs.S // 2
    seam = (210, 200, 220, 50)
    d.line([(mid, 0), (mid, bs.S)], fill=seam, width=1)
    d.line([(0, mid), (bs.S, mid)], fill=seam, width=1)
    return im.convert("RGB")


def tatami_tex(tex: Image.Image) -> Image.Image:
    im = tex.convert("RGB").resize((bs.S, bs.S), Image.Resampling.LANCZOS)
    # keep the two-mat layout; a light wrap blend only on the outer cloth edge
    return pilot.make_seamless(im, blend=8)


def build_floor(sid: str) -> Image.Image:
    tex = Image.open(GEN / FLOOR_TEX[sid])
    if sid == "floor_wood_honey":
        return paint_wood_diamond(tex, seed=11)
    if sid == "floor_tile_mint":
        return finish_floor(bs.render_floor(clean_checker(tex)))
    if sid == "floor_carpet_pink":
        return finish_floor(bs.render_floor(tint_carpet(tex).resize((bs.S, bs.S), Image.Resampling.LANCZOS)))
    if sid == "floor_marble_lavender":
        return finish_floor(bs.render_floor(marble_tex(tex)))
    if sid == "floor_tatami_butter":
        return finish_floor(bs.render_floor(tatami_tex(tex)))
    raise KeyError(sid)


def add_baseboard(wt: Image.Image, kind: str) -> Image.Image:
    wt = wt.copy()
    d = ImageDraw.Draw(wt)
    H = wt.height
    if kind == "wainscot":
        return wt  # the painted rail already sits at the floor line
    if kind == "brick":
        d.rectangle([0, H - 16, bs.S, H], fill=(245, 236, 224))
        d.line([(0, H - 16), (bs.S, H - 16)], fill=(220, 200, 185), width=1)
        return wt
    # wallpaper / plain: honey-oak baseboard, same family as wall_dots_pink
    d.rectangle([0, H - 30, bs.S, H], fill=(198, 142, 90))
    d.line([(0, H - 30), (bs.S, H - 30)], fill=(168, 118, 72), width=2)
    d.rectangle([0, H - 8, bs.S, H], fill=(186, 130, 80))
    return wt


def square_to_wall(im: Image.Image, blur: float = 0.0, flatten: float = 0.0) -> Image.Image:
    """Tile a square painted swatch into an (S, WT_H) wall texture without stretching stars/bricks."""
    im = im.convert("RGB")
    if blur > 0:
        im = im.resize((512, 512), Image.Resampling.LANCZOS).filter(ImageFilter.GaussianBlur(radius=blur))
    if flatten > 0:
        arr = np.asarray(im).astype(np.float32)
        target = np.median(arr.reshape(-1, 3), axis=0)
        arr = arr * (1.0 - flatten) + target * flatten
        im = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    im = pilot.make_seamless(im, blend=32)
    im = im.resize((bs.S, bs.S), Image.Resampling.LANCZOS)
    canvas = Image.new("RGB", (bs.S, bs.WT_H))
    y = 0
    while y < bs.WT_H:
        canvas.paste(im, (0, y))
        y += bs.S
    return canvas


def wainscot_tex(im: Image.Image) -> Image.Image:
    im = im.convert("RGB")
    w, h = im.size
    # sky plaster is the upper ~62% of the square
    plaster = im.crop((0, 0, w, int(h * 0.58)))
    plaster = plaster.resize((512, 256), Image.Resampling.LANCZOS).filter(ImageFilter.GaussianBlur(radius=2))
    plaster = pilot.make_seamless(plaster, blend=24)
    plaster = plaster.resize((bs.S, bs.S), Image.Resampling.LANCZOS)
    canvas = Image.new("RGB", (bs.S, bs.WT_H))
    y = 0
    while y < bs.WT_H:
        canvas.paste(plaster, (0, y))
        y += plaster.height
    # wainscot band: chair-rail to the bottom. Use two of the three painted
    # panels so a single wall tile shows large panels (Kenney uses two per tile)
    # rather than three skinny ones.
    rail_y = int(h * 0.64)
    two = int(round(w * 2 / 3))
    band = im.crop((0, rail_y, two, h))
    band_h = int(bs.WT_H * 0.38)
    band = band.resize((bs.S, band_h), Image.Resampling.LANCZOS)
    canvas.paste(band, (0, bs.WT_H - band_h))
    return canvas


def build_wall_tex(sid: str) -> Image.Image:
    kind = {
        "wall_plain_cream": "plain",
        "wall_stripe_mint": "stripes",
        "wall_wainscot_sky": "wainscot",
        "wall_stars_lavender": "stars",
        "wall_brick_peach": "brick",
    }[sid]
    im = Image.open(GEN / WALL_TEX[sid])
    if kind == "plain":
        wt = square_to_wall(im, blur=8, flatten=0.55)
    elif kind == "stripes":
        wt = square_to_wall(im, blur=0, flatten=0.0)
    elif kind == "wainscot":
        wt = wainscot_tex(im)
    elif kind == "stars":
        wt = square_to_wall(im, blur=0, flatten=0.0)
    else:
        wt = square_to_wall(im, blur=0, flatten=0.0)
    return add_baseboard(wt, kind)


def build_wall(sid: str) -> tuple[Image.Image, Image.Image]:
    wt = build_wall_tex(sid)
    (STYLES_OUT / f"{sid}_tex.png").parent.mkdir(parents=True, exist_ok=True)
    wt.save(STYLES_OUT / f"{sid}_tex.png")
    # Light from the right: R wall (y=0, NE) is brighter, same as wall_dots_pink.
    wl = bs.render_wall(wt, "L", 0.93)
    wr = bs.render_wall(wt, "R", 1.00)
    wl = pilot.apply_gouache(wl, 0.08)
    wr = pilot.apply_gouache(wr, 0.08)
    # restore wall masks after gouache
    wl.putalpha(bs.render_wall(wt, "L", 0.93).getchannel("A"))
    wr.putalpha(bs.render_wall(wt, "R", 1.00).getchannel("A"))
    return wl, wr


def paste_slot(atl: Image.Image, im: Image.Image, box: list[int]) -> None:
    x, y, w, h = box
    assert im.size == (w, h), (im.size, (w, h))
    empty = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    atl.paste(empty, (x, y))
    atl.alpha_composite(im.convert("RGBA"), (x, y))


def style_contact(floors: dict, walls: dict) -> Image.Image:
    # 2x3 floors on top, then 5 wall pairs (plus keep cream/pink for comparison)
    cream = Image.open(STYLES_OUT / "floor_wood_cream.png").convert("RGBA")
    dots_l = Image.open(STYLES_OUT / "wall_dots_pink_L.png").convert("RGBA")
    dots_r = Image.open(STYLES_OUT / "wall_dots_pink_R.png").convert("RGBA")
    cells = [("floor_wood_cream", cream)] + [(k, floors[k]) for k in FLOOR_TEX]
    col_w, row1_h, row2_h = 150, 90, 240
    sheet = Image.new("RGB", (6 * col_w, row1_h + 2 * row2_h + 20), (255, 250, 246))
    d = ImageDraw.Draw(sheet)
    font = ImageFont.load_default()
    for i, (lab, im) in enumerate(cells):
        x, y = i * col_w + 10, 8
        sheet.paste(im, (x, y), im)
        d.text((x, y + 66), lab.replace("floor_", ""), fill=(40, 40, 40), font=font)
    wall_items = [("wall_dots_pink", dots_l, dots_r)] + [
        (k, walls[k][0], walls[k][1]) for k in WALL_TEX
    ]
    for i, (lab, wl, wr) in enumerate(wall_items):
        r, c = divmod(i, 6)
        x, y = c * col_w + 8, row1_h + 16 + r * row2_h
        sheet.paste(wl, (x, y), wl)
        sheet.paste(wr, (x + 70, y), wr)
        d.text((x, y + 212), lab.replace("wall_", ""), fill=(40, 40, 40), font=font)
    return sheet


def floor_seam_preview(floors: dict) -> Image.Image:
    """3x3 iso diamonds so tiling seams are visible."""
    out = Image.new("RGBA", (128 * 4 + 16, 64 * 5 + 40), (255, 0, 255, 255))
    # actually stack each floor's 3x3 separately in a column strip
    strips = []
    for sid, fl in [("floor_wood_cream", Image.open(STYLES_OUT / "floor_wood_cream.png").convert("RGBA"))] + list(floors.items()):
        w, h = 3, 3
        canvas = Image.new("RGBA", ((w + h) * 64, (w + h) * 32 + 8), (255, 0, 255, 255))
        o = (h * 64, 4)
        for gy in range(h):
            for gx in range(w):
                x = o[0] + (gx - gy) * 64
                y = o[1] + (gx + gy) * 32
                canvas.alpha_composite(fl, (x - 64, y))
        strips.append((sid, canvas))
    H = max(s.height for _, s in strips)
    sheet = Image.new("RGB", (sum(s.width + 8 for _, s in strips), H + 20), (255, 0, 255))
    d = ImageDraw.Draw(sheet)
    font = ImageFont.load_default()
    x = 4
    for sid, s in strips:
        sheet.paste(s.convert("RGB"), (x, 0))
        d.text((x, H + 4), sid.replace("floor_", ""), fill=(20, 20, 20), font=font)
        x += s.width + 8
    return sheet


def load_furniture_sprite(manifest, atlases, fid, r):
    item = next(x for x in manifest["furniture"] if x["id"] == fid)
    spr = manifest["sprites"][item["sprite"]]
    box = spr["frames"][str(r)]
    x, y, w, h = box
    im = atlases[spr["atlas"]].crop((x, y, x + w, y + h))
    anc = spr["anchors"][str(r)]
    fw, fh = item["footprint"]
    if r % 2 == 1:
        fw, fh = fh, fw
    layer = "RUG" if item["category"] == "RUG" else item["layer"]
    return im, anc, fw, fh, layer


def compose_house_card(manifest, atlases, hid: str) -> Image.Image:
    floor_id, wall_id = bs.HOUSE_STYLES[hid]
    items = []
    for fid, gx, gy, r in HOUSE_CARDS[hid]:
        spr, anc, fw, fh, layer = load_furniture_sprite(manifest, atlases, fid, r)
        items.append((spr, anc, gx, gy, fw, fh, layer))
    img, _ = cr.room(str(STYLES_OUT), floor_id, wall_id, 4, 4, items=items)
    bbox = img.getchannel("A").getbbox()
    img = img.crop(bbox)
    img = img.resize((img.width // 2, img.height // 2), Image.Resampling.LANCZOS)
    # Fit the existing 256x216 atlas slot, keeping the floor's bottom centre.
    card = Image.new("RGBA", (256, 216), (0, 0, 0, 0))
    # Prefer bottom-centre alignment (anchor [128, 216])
    px = 128 - img.width // 2
    py = 216 - img.height
    # If the source came out slightly larger, centre-crop to 256x216
    if img.width > 256 or img.height > 216:
        left = max(0, (img.width - 256) // 2)
        top = max(0, img.height - 216)  # keep the bottom
        img = img.crop((left, top, left + min(256, img.width - left), top + min(216, img.height - top)))
        px = 128 - img.width // 2
        py = 216 - img.height
    card.alpha_composite(img, (px, py))
    return card


def patch_atlases(floors, walls, houses):
    spath = ASSETS / "atlases" / "asahome_styles_a.webp"
    atl = Image.open(spath).convert("RGBA")
    for sid, im in floors.items():
        paste_slot(atl, im, STYLE_BOXES[sid]["0"])
    for sid, (wl, wr) in walls.items():
        paste_slot(atl, wl, STYLE_BOXES[sid]["L"])
        paste_slot(atl, wr, STYLE_BOXES[sid]["R"])
    atl.save(spath, "WEBP", lossless=True, quality=100, method=6)
    print("patched", spath, atl.size)

    hpath = ASSETS / "atlases" / "asahome_houses_a.webp"
    hatl = Image.open(hpath).convert("RGBA")
    for key, im in houses.items():
        paste_slot(hatl, im, HOUSE_BOXES[key])
    hatl.save(hpath, "WEBP", lossless=True, quality=100, method=6)
    print("patched", hpath, hatl.size)


def patch_manifest_and_licenses():
    mpath = ASSETS / "manifest.json"
    m = json.loads(mpath.read_text())
    painted = set(FLOOR_TEX) | set(WALL_TEX)
    # license only — nameVi / sprite keys / default styles stay
    for s in m["styles"]:
        if s["id"] in painted:
            s["license"] = "CC0-1.0"
            s["licenseSourceId"] = "asalife-own-painted-ai"
    mpath.write_text(json.dumps(m, ensure_ascii=False, indent=1) + "\n")

    lpath = ASSETS / "licenses.json"
    L = json.loads(lpath.read_text())
    L["verifiedOn"] = "2026-11-17"
    note = (
        "Remaining 10 floor/wall styles and the five house shop thumbnails were "
        "replaced with GenerateImage style-B painted textures, ADR-014 projected."
    )
    for s in L.get("sources", []):
        if s.get("id") == "asalife-own-painted-ai":
            s["used"] = True
            if note not in (s.get("modifications") or ""):
                s["modifications"] = ((s.get("modifications") or "") + " " + note).strip()
    ids = list(painted)
    L["assets"] = [a for a in L["assets"] if a.get("assetId") not in set(ids)]
    src_url = "https://github.com/TaVanTuan24/asalifeV2/tree/agent/02c-painted"
    atlas_file = "atlases/asahome_styles_a.webp"
    for sid in ids:
        L["assets"].append({
            "assetId": sid, "kind": "style",
            "sourceId": "asalife-own-painted-ai",
            "originalAsset": "GenerateImage painted texture, ADR-014 projected, owned by project",
            "originalUrl": src_url,
            "author": "AsaLife project (AI-generated, owned by project)",
            "license": "CC0-1.0", "commercialUse": True, "attributionRequired": False,
            "localPath": f"asahome/assets/manifest.json#sprites.{sid} ({atlas_file})",
        })
    # house thumbs: add/replace if present, otherwise append
    house_ids = list(HOUSE_BOXES)
    L["assets"] = [a for a in L["assets"] if a.get("assetId") not in set(house_ids)]
    for hid in house_ids:
        L["assets"].append({
            "assetId": hid, "kind": "house",
            "sourceId": "asalife-own-painted-ai",
            "originalAsset": "Composed 4x4 shop card from painted styles + furniture",
            "originalUrl": src_url,
            "author": "AsaLife project (AI-generated, owned by project)",
            "license": "CC0-1.0", "commercialUse": True, "attributionRequired": False,
            "localPath": f"asahome/assets/manifest.json#sprites.{hid} (atlases/asahome_houses_a.webp)",
        })
    lpath.write_text(json.dumps(L, ensure_ascii=False, indent=1) + "\n")

    md = (ASSETS / "LICENSES.md").read_text()
    replacements = {}
    for sid in ids:
        replacements[f"`{sid}`"] = (
            f"| `{sid}` | style | GenerateImage painted texture (style B), ADR-014 projection | "
            "AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | "
            f"asahome/assets/manifest.json#sprites.{sid} (atlases/asahome_styles_a.webp) |"
        )
    for hid in house_ids:
        replacements[f"`{hid}`"] = (
            f"| `{hid}` | house | Painted 4x4 shop card (style B styles + furniture) | "
            "AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | "
            f"asahome/assets/manifest.json#sprites.{hid} (atlases/asahome_houses_a.webp) |"
        )
    out = []
    seen = set()
    for line in md.splitlines():
        replaced = False
        if line.startswith("|"):
            cell = line.split("|")[1] if "|" in line else ""
            for needle, newrow in replacements.items():
                if needle in cell:
                    out.append(newrow)
                    seen.add(needle)
                    replaced = True
                    break
        if not replaced:
            out.append(line)
    # append any house rows that were not already in the table
    text = "\n".join(out) + "\n"
    for needle, newrow in replacements.items():
        if needle not in seen:
            text += newrow + "\n"
    (ASSETS / "LICENSES.md").write_text(text)
    print("manifest + licenses patched")


def validate():
    import subprocess
    r = subprocess.run(
        [sys.executable, str(ROOT / "tools/asahome-pipeline/validate_manifest.py"),
         "--assets", str(ASSETS)],
        cwd=str(ROOT),
    )
    print("validator exit", r.returncode)
    if r.returncode != 0:
        raise SystemExit(r.returncode)


def main(patch: bool = True):
    STYLES_OUT.mkdir(parents=True, exist_ok=True)
    QA.mkdir(parents=True, exist_ok=True)
    PREVIEW.mkdir(parents=True, exist_ok=True)
    floors = {}
    for sid in FLOOR_TEX:
        im = build_floor(sid)
        im.save(STYLES_OUT / f"{sid}.png")
        floors[sid] = im
        print("floor", sid, im.size)
    walls = {}
    for sid in WALL_TEX:
        wl, wr = build_wall(sid)
        wl.save(STYLES_OUT / f"{sid}_L.png")
        wr.save(STYLES_OUT / f"{sid}_R.png")
        walls[sid] = (wl, wr)
        print("wall", sid, wl.size, wr.size)

    sheet = style_contact(floors, walls)
    sheet.save(QA / "styles_painted.png")
    sheet.save(PREVIEW / "contact_sheet_styles.png")
    print("style contact", QA / "styles_painted.png")
    seams = floor_seam_preview(floors)
    seams.save(QA / "styles_floor_seams.png")
    print("seam preview", QA / "styles_floor_seams.png")

    manifest = json.loads((ASSETS / "manifest.json").read_text())
    atlases = {a["key"]: Image.open(ASSETS / a["file"]).convert("RGBA") for a in manifest["atlases"]}
    houses = {}
    for hid in HOUSE_CARDS:
        card = compose_house_card(manifest, atlases, hid)
        key = f"house_{hid}"
        card.save(STYLES_OUT / f"{key}.png")
        houses[key] = card
        print("house", key, card.size, "opaque_bbox", card.getchannel("A").getbbox())
    hstrip = Image.new("RGB", (5 * 264 + 8, 236), (20, 20, 20))
    for i, (key, im) in enumerate(houses.items()):
        hstrip.paste(im.convert("RGB"), (4 + i * 264, 10))
    hstrip.save(QA / "houses_painted.png")
    hstrip.save(PREVIEW / "contact_sheet_houses.png")
    print("house strip", QA / "houses_painted.png")

    if patch:
        patch_atlases(floors, walls, houses)
        patch_manifest_and_licenses()
        validate()


if __name__ == "__main__":
    patch = "--preview" not in sys.argv
    main(patch=patch)
