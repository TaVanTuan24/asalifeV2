#!/usr/bin/env python3
"""Pack the style-B painted PILOT into AsaHome atlases, patch the manifest
and licenses, and write starter-room previews (with Asa, preview-only).

Cut from feature/asahome; does not touch agent/02b-pixel-art.
"""
from __future__ import annotations

import json, math, shutil, sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageEnhance, ImageChops, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
import paint_key as pk
import build_styles as bs
import compose_room as cr

ROOT = Path(__file__).resolve().parents[2]  # worktree root
WORK = Path("/workspace/asahome-painted")
GEN = WORK / "gen"
KEYED = WORK / "keyed"
PLACED = WORK / "placed"
STYLES_OUT = WORK / "styles"
PREVIEW = WORK / "preview"
ASSETS = ROOT / "asahome" / "assets"
ASA_ISO = Path("/workspace/asa-iso")

TW, TH, WALL_H = 128, 64, 176
ATLAS_KEY = "furniture_painted_a"
ATLAS_FILE = "atlases/asahome_furniture_painted_a.webp"

# Desk r0/r2 are painted onto a true ADR-014 1x2 iso box from r1 wood
# (GenerateImage would only draw a wide 2x1 slab). Bed r0/r3 and bookshelf
# r2/r3 prefer hand-fixed keyed PNGs when present.
ITEMS = {
    "bed_single_pink": {
        "files": {0: "bed_r0.png", 1: "bed_r1.jpg", 2: "bed_r2.jpg", 3: "bed_r3.png"},
        "footprint": (2, 1),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.92, "max_h": 200},
        "license_name": "Giường đơn hồng (hand-painted)",
    },
    "rug_round_pink": {
        "files": {0: "rug_r0.jpg", 1: "rug_r0.jpg", 2: "rug_r0.jpg", 3: "rug_r0.jpg"},
        "footprint": (2, 2),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.90, "max_h": 150},
        "license_name": "Thảm tròn hồng (hand-painted)",
        "alias": True,
    },
    "desk_wood": {
        "files": {0: "desk_r0.png", 1: "desk_r1.jpg", 2: "desk_r2.png", 3: "desk_r3.jpg"},
        "footprint": (1, 2),
        "rotations": 15,
        "place": {"mode": "diamond", "pad": 0.90, "max_h": 155},
        "license_name": "Bàn học gỗ (hand-painted)",
    },
    "chair_desk_lavender": {
        "files": {0: "chair_r0.jpg", 1: "chair_r1.jpg", 2: "chair_r2.jpg", 3: "chair_r3.jpg"},
        "footprint": (1, 1),
        "rotations": 15,
        "place": {"mode": "base", "base_w": 96, "max_h": 120},
        "license_name": "Ghế bàn học oải hương (hand-painted)",
    },
    "bookshelf_open": {
        "files": {0: "bookshelf_r0.jpg", 1: "bookshelf_r1.jpg", 2: "bookshelf_r2.png", 3: "bookshelf_r3.png"},
        "footprint": (1, 1),
        "rotations": 15,
        "place": {"mode": "base", "base_w": 114, "max_h": 228},
        "license_name": "Kệ sách (hand-painted)",
    },
    "plant_potted": {
        "files": {0: "plant_r0.jpg", 1: "plant_r1.jpg", 2: "plant_r2.jpg", 3: "plant_r3.jpg"},
        "footprint": (1, 1),
        "rotations": 15,
        "place": {"mode": "base", "base_w": 60, "max_h": 120},
        "license_name": "Chậu cây lớn (hand-painted)",
    },
}


def P(x, y):
    return ((x - y) * 64, (x + y) * 32)


def diamond_geom(fw, fh):
    verts = [P(0, 0), P(fw, 0), P(fw, fh), P(0, fh)]
    minx = min(v[0] for v in verts)
    miny = min(v[1] for v in verts)
    shift = (-minx, -miny)
    verts = [(v[0] + shift[0], v[1] + shift[1]) for v in verts]
    top = verts[0]
    bottom = verts[2]
    width = (fw + fh) * 64
    height = (fw + fh) * 32
    return verts, top, bottom, width, height, shift


def base_width(im: Image.Image, frac: float = 0.22) -> int:
    a = np.asarray(im.split()[-1])
    ys, xs = np.where(a >= 24)
    if len(ys) == 0:
        return im.width
    y_cut = ys.max() - max(4, int((ys.max() - ys.min()) * frac))
    band = xs[ys >= y_cut]
    return int(band.max() - band.min() + 1) if len(band) else im.width


def resize_to(im: Image.Image, scale: float) -> Image.Image:
    nw = max(1, round(im.width * scale))
    nh = max(1, round(im.height * scale))
    return im.resize((nw, nh), Image.LANCZOS)



def apply_gouache(im: Image.Image, amount: float = 0.11) -> Image.Image:
    """Subtle dry-brush / warm paper tooth, nudged toward mockup B."""
    arr = np.asarray(im.convert("RGBA")).copy()
    a = arr[..., 3]
    h, w = a.shape
    rng = np.random.RandomState(11 + w + h)
    noise = rng.randn(h, w).astype(np.float32)
    for _ in range(2):
        noise = (
            noise
            + np.roll(noise, 1, 1) + np.roll(noise, -1, 1)
            + 0.45 * np.roll(noise, 1, 0) + 0.45 * np.roll(noise, -1, 0)
        ) / 3.9
    rgb = arr[..., :3].astype(np.float32)
    paper = np.array([236.0, 214.0, 188.0])
    mask = (a >= 8).astype(np.float32)[..., None]
    rgb = rgb * (1.0 + amount * 0.32 * noise[..., None])
    rgb = rgb * (1.0 - amount * 0.12) + paper * (amount * 0.12)
    # slight contrast ease
    mid = rgb.mean(axis=2, keepdims=True)
    rgb = mid + (rgb - mid) * (1.0 - amount * 0.18)
    arr[..., :3] = np.where(mask > 0, np.clip(rgb, 0, 255), arr[..., :3]).astype(np.uint8)
    return Image.fromarray(arr, "RGBA")


def place_on_footprint(im: Image.Image, fw: int, fh: int, cfg: dict) -> tuple[Image.Image, list[float]]:
    im = pk.tight_crop(im, pad=2)
    verts, top, bottom, dw, dh, _ = diamond_geom(fw, fh)
    if cfg["mode"] == "diamond":
        scale = (dw * cfg.get("pad", 0.9)) / max(1, im.width)
    else:
        bw = base_width(im)
        scale = cfg.get("base_w", 100) / max(1, bw)
    if im.height * scale > cfg.get("max_h", 240):
        scale = cfg["max_h"] / im.height
    spr = resize_to(im, scale)
    # Align the lowest opaque point with the diamond's bottom vertex.
    a = np.asarray(spr.split()[-1])
    ys, xs = np.where(a >= 20)
    foot_x = int(np.median(xs[ys >= ys.max() - 3])) if len(xs) else spr.width // 2
    foot_y = int(ys.max()) if len(ys) else spr.height - 1
    # Canvas
    pad = 8
    # sprite top-left so (foot_x, foot_y) lands on bottom vertex
    # plus a 1px inset so the foot sits on the tile, not past it
    sx = int(round(bottom[0] - foot_x))
    sy = int(round(bottom[1] - foot_y - 1))
    ox = min(0, sx, int(top[0])) - pad
    oy = min(0, sy, int(top[1])) - pad
    # shift everything so canvas origin is 0
    def sh(x, y):
        return (x - ox, y - oy)
    sx, sy = sh(sx, sy)
    top_s = sh(*top)
    maxx = max(sx + spr.width, int(top_s[0]) + 1, int(sh(*bottom)[0]) + 1) + pad
    maxy = max(sy + spr.height, int(sh(*bottom)[1]) + 1) + pad
    canvas = Image.new("RGBA", (maxx, maxy), (0, 0, 0, 0))
    canvas.alpha_composite(spr, (sx, sy))
    cropped = pk.tight_crop(canvas, pad=2)
    # anchor = top vertex in cropped space
    # cropped origin is the tight bbox of canvas
    bb = canvas.getchannel("A").point(lambda v: 255 if v > 8 else 0).getbbox()
    ax = top_s[0] - (bb[0] - 2 if bb else 0)
    ay = top_s[1] - (bb[1] - 2 if bb else 0)
    # tight_crop uses pad=2, so crop origin is bbox-2
    cropped = apply_gouache(cropped, 0.10)
    return cropped, [round(ax, 1), round(ay, 1)]


def extend_bed_r3(im: Image.Image) -> Image.Image:
    """If the foot was cropped at the right edge, continue the mattress a short way
    and add a simple far-leg so the 1x2 silhouette is complete. Only used for bed r3."""
    a = np.asarray(im.split()[-1])
    h, w = a.shape
    # If the rightmost 3 columns have almost no opaque pixels, it isn't cropped.
    if a[:, -4:].max() < 20:
        return im
    # How tall is the cut profile?
    rows = np.where(a[:, -2] >= 20)[0]
    if len(rows) < 8:
        return im
    y0, y1 = int(rows.min()), int(rows.max())
    extra = 110
    out = Image.new("RGBA", (w + extra, h + 20), (0, 0, 0, 0))
    out.paste(im, (0, 10))
    src = np.array(im)
    dst = np.array(out)
    # The bed axis is up-right ~ (4, -1) in this view? Looking at the crop,
    # the mattress goes right and slightly up. We'll copy columns inward,
    # shifting up slowly, fading at the end into a wood rail + leg.
    for i in range(extra):
        # sample a few pixels in from the old edge, with a slight upward shift
        lift = int(round(i * 0.18))
        col = src[:, w - 6 - (i % 5), :]  # (h, 4)
        dy = 10 - lift
        ys = np.arange(h)
        ty = ys + dy
        ok = (ty >= 0) & (ty < dst.shape[0])
        fade = 1.0
        # stop mattress shortly before the end to leave room for a foot
        if i > extra - 28:
            fade = max(0.0, (extra - 12 - i) / 16.0)
        alpha = (col[:, 3] / 255.0) * fade
        for c in range(3):
            dst[ty[ok], w + i, c] = np.clip(
                dst[ty[ok], w + i, c] * (1 - alpha[ok]) + col[ok, c] * alpha[ok], 0, 255
            ).astype(np.uint8)
        dst[ty[ok], w + i, 3] = np.clip(
            np.maximum(dst[ty[ok], w + i, 3], (alpha[ok] * 255).astype(np.uint8)), 0, 255
        )
    out = Image.fromarray(dst, "RGBA")
    # Draw a simple far foot: a short wood rail and a tapered leg at the end.
    # Sample wood from the existing side rail.
    wood = (186, 130, 78, 255)
    # try to pick from the lower-right of the original mattress rail
    for y in range(h - 1, 0, -1):
        if src[y, w - 8, 3] > 80 and src[y, w - 8, 0] > src[y, w - 8, 2] + 20:
            wood = tuple(int(v) for v in src[y, w - 8])
            break
    d = ImageDraw.Draw(out)
    # Estimated foot position: end of extension, along the lower edge of the continued strip
    fx = w + extra - 22
    fy = 10 + y1 - int(round((extra - 8) * 0.18)) + 8
    d.rectangle([fx - 18, fy - 8, fx + 10, fy], fill=wood)
    d.rectangle([fx, fy, fx + 8, fy + 18], fill=wood)
    # slightly darker near side of the leg
    dark = tuple(max(0, c - 25) if i < 3 else c for i, c in enumerate(wood))
    d.rectangle([fx + 8, fy, fx + 11, fy + 18], fill=dark)
    return pk.tight_crop(out, pad=2)


def make_seamless(im: Image.Image, blend: int = 48) -> Image.Image:
    """Wrap-blend a square texture so floor tiles don't show a hard seam."""
    im = im.convert("RGB")
    w, h = im.size
    b = min(blend, w // 4, h // 4)
    arr = np.asarray(im).astype(np.float32)
    # horizontal wrap
    for i in range(b):
        t = (i + 1) / (b + 1)
        arr[:, i] = arr[:, i] * t + arr[:, w - b + i] * (1 - t)
    arr[:, w - b :] = arr[:, :b]
    # vertical wrap
    for i in range(b):
        t = (i + 1) / (b + 1)
        arr[i, :] = arr[i, :] * t + arr[h - b + i, :] * (1 - t)
    arr[h - b :, :] = arr[:b, :]
    return Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")


def paint_floor_diamond(tex: Image.Image) -> Image.Image:
    """6 similar-tone painted planks running along +X, irregular widths, staggered joints.
    Grain is a soft procedural wash tinted with the photo's honey-oak colour —
    we do not sample the photo 1:1, because its own plank seams became a parquet
    grid when tiled. Same lesson as the pixel-pilot 3-plank floor."""
    tex = tex.convert("RGB")
    # take a calm median colour from the centre of the generated texture
    arr = np.asarray(tex)
    c0 = np.median(arr[200:800, 200:800].reshape(-1, 3), axis=0).astype(np.float32)
    # six close honey tones (narrower planks, less of a 3-band flag)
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
    rng = np.random.RandomState(7)
    # low-frequency grain field, stretched along x so streaks follow the plank
    grain = rng.randn(th, tw).astype(np.float32)
    # blur-ish: simple box via two passes of neighbor average
    for _ in range(4):
        grain = (
            grain
            + np.roll(grain, 1, 1) + np.roll(grain, -1, 1)
            + 0.4 * np.roll(grain, 1, 0) + 0.4 * np.roll(grain, -1, 0)
        ) / 3.8
    for y in range(th):
        for x in range(tw):
            px, py = x + 0.5 - 64, y + 0.5
            xt = (px / 64.0 + py / 32.0) / 2.0
            yt = (py / 32.0 - px / 64.0) / 2.0
            if xt < -0.002 or yt < -0.002 or xt > 1.002 or yt > 1.002:
                continue
            xt = float(np.clip(xt, 0, 0.9999))
            yt = float(np.clip(yt, 0, 0.9999))
            # irregular plank widths (sum to 1) so the tile isn't a 6-band flag either
            widths = (0.14, 0.18, 0.15, 0.19, 0.16, 0.18)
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
            # soft along-plank grain (very mild — painted, not speckled)
            col = col * (1.0 + 0.050 * grain[y, x])
            # long-plank seams (softer/narrower than the 3-plank version)
            seam = 0.0
            if local < 0.07:
                seam = (0.07 - local) / 0.07 * 0.09
            if local > 0.93:
                seam = max(seam, (local - 0.93) / 0.07 * 0.07)
            # staggered end-joints, two offsets so seams don't line up across tiles as a grid
            joints = (0.22, 0.71, 0.41, 0.88, 0.15, 0.58)
            joint = joints[pl]
            if abs(xt - joint) < 0.016:
                seam = max(seam, (0.016 - abs(xt - joint)) / 0.016 * 0.09)
            col = col * (1.0 - seam)
            col = col * (0.975 + 0.05 * xt)  # light from the right
            out[y, x, :3] = np.clip(col, 0, 255).astype(np.uint8)
            out[y, x, 3] = 255
    im = Image.fromarray(out, "RGBA")
    im.putalpha(bs.diamond_mask())
    im = apply_gouache(im, 0.08)
    im.putalpha(bs.diamond_mask())  # gouache must not leak outside the diamond
    return im


def build_painted_styles():
    STYLES_OUT.mkdir(parents=True, exist_ok=True)
    floor_tex = Image.open(GEN / "floor_texture.jpg")
    fl = paint_floor_diamond(floor_tex)
    fl.save(STYLES_OUT / "floor_wood_cream.png")

    wall = Image.open(GEN / "wall_texture.jpg").convert("RGB")
    # Heavy blur so the iso squash does not turn plaster into streaks.
    wall = wall.resize((512, 512), Image.LANCZOS).filter(ImageFilter.GaussianBlur(radius=10))
    # Very gentle residual mottling, then flatten toward a dusty rose.
    arr = np.asarray(wall).astype(np.float32)
    target = np.array([232.0, 186.0, 168.0])
    arr = arr * 0.25 + target * 0.75
    wall = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB")
    wall = make_seamless(wall, blend=32)
    wt = wall.resize((bs.S, bs.WT_H), Image.LANCZOS)
    d = ImageDraw.Draw(wt)
    # honey-oak baseboard (maps to the iso floor line, not a mid-wall stripe)
    d.rectangle([0, bs.WT_H - 30, bs.S, bs.WT_H], fill=(198, 142, 90))
    d.line([(0, bs.WT_H - 30), (bs.S, bs.WT_H - 30)], fill=(168, 118, 72), width=2)
    d.rectangle([0, bs.WT_H - 8, bs.S, bs.WT_H], fill=(186, 130, 80))
    # Light from the right: the R wall (window / y=0, NE) is brighter.
    wl = bs.render_wall(wt, "L", 0.93)
    wr = bs.render_wall(wt, "R", 1.00)
    wl.save(STYLES_OUT / "wall_dots_pink_L.png")
    wr.save(STYLES_OUT / "wall_dots_pink_R.png")
    return fl, wl, wr


def patch_styles_atlas(fl, wl, wr):
    path = ASSETS / "atlases" / "asahome_styles_a.webp"
    atl = Image.open(path).convert("RGBA")
    # known slots from manifest
    def paste(im, box):
        x, y, w, h = box
        assert im.size == (w, h), (im.size, (w, h))
        # clear + paste so no old fringe
        empty = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        atl.paste(empty, (x, y))
        atl.alpha_composite(im, (x, y))
    paste(fl, [2, 2, 128, 64])
    paste(wl, [914, 2, 64, 208])
    paste(wr, [2, 212, 64, 208])
    atl.save(path, "WEBP", lossless=True, quality=100, method=6)
    print("patched styles atlas", path, atl.size)


def pack_atlas(frames: dict) -> Image.Image:
    """Shelf-pack unique images. frames[id][r] = (Image, anchor)."""
    unique = []
    seen = {}
    for fid, rots in frames.items():
        for r, (im, anc) in rots.items():
            key = (fid, r, im.size, tuple(anc))
            # alias: same image object / same file already handled by reuse
            unique.append((fid, r, im, anc))
    # Actually collapse exact object aliases (rug): pack once, reuse box
    packed = {}  # (fid, r) -> box
    images_to_pack = []
    alias_of = {}
    file_id = {}
    for fid, rots in frames.items():
        last = None
        for r, (im, anc) in rots.items():
            # alias if this is the same Image instance or identical bytes+size as a previous r of same id
            sig = (im.size, im.tobytes(), tuple(anc))
            if sig in file_id:
                alias_of[(fid, r)] = file_id[sig]
                continue
            file_id[sig] = (fid, r)
            images_to_pack.append((fid, r, im, anc))

    # shelf pack, 2px gap, max 2048
    max_w = 2048
    gap = 2
    x = y = gap
    row_h = 0
    boxes = {}
    atlas_h_est = 512
    for fid, r, im, anc in images_to_pack:
        if x + im.width + gap > max_w:
            x = gap
            y += row_h + gap
            row_h = 0
        boxes[(fid, r)] = [x, y, im.width, im.height]
        x += im.width + gap
        row_h = max(row_h, im.height)
    height = y + row_h + gap
    # next pow2-ish or just exact padded to 4
    aw, ah = 2048, max(64, (height + 3) // 4 * 4)
    if ah > 2048:
        raise SystemExit(f"atlas height {ah} exceeds 2048")
    atl = Image.new("RGBA", (aw, ah), (0, 0, 0, 0))
    for fid, r, im, anc in images_to_pack:
        bx = boxes[(fid, r)]
        atl.alpha_composite(im, (bx[0], bx[1]))
    # fill aliases
    for (fid, r), src in alias_of.items():
        boxes[(fid, r)] = boxes[src]
    return atl, boxes


def measure_desk_surface(placed: Image.Image, anchor: list[float], fw=2, fh=1) -> float:
    """Height of the desktop above the floor, from the front apron (gap between
    the near legs) plus a small tabletop thickness. Ignores the far back edge."""
    a = np.asarray(placed.split()[-1])
    ys = np.where(a >= 80)[0]
    if len(ys) == 0:
        return 52.0
    foot_y = int(ys.max())
    undersides = []
    for x in range(placed.width):
        if a[foot_y, x] >= 80:
            continue  # skip the legs themselves
        col = np.where(a[:, x] >= 80)[0]
        if len(col) == 0:
            continue
        under = int(col.max())
        # front apron sits well below mid-sprite, but above the feet
        if foot_y - 60 <= under <= foot_y - 20:
            undersides.append(under)
    if not undersides:
        return 52.0
    underside = float(np.median(undersides))
    return round(foot_y - underside + 21.0, 1)  # apron face + tabletop


def patch_manifest(frames, boxes, surface_h):
    mpath = ASSETS / "manifest.json"
    m = json.loads(mpath.read_text())
    # atlas entry (replace if re-run)
    m["atlases"] = [a for a in m["atlases"] if a.get("key") != ATLAS_KEY]
    # size filled by caller
    atlases_size = None
    # we'll set after
    return m  # handled in main


def key_bed_r3() -> Image.Image:
    # Prefer the zoomed-out-but-still-cropped v4 if it has more mattress,
    # else the first cropped success.
    cands = [GEN / "bed_r3_cropped_v4.jpg", GEN / "bed_r3_cropped.jpg"]
    best = None
    best_w = 0
    for p in cands:
        if not p.exists():
            continue
        im = pk.tight_crop(pk.chroma_key(Image.open(p)))
        if im.width > best_w:
            best, best_w = im, im.width
    if best is None:
        raise SystemExit("missing bed r3")
    return extend_bed_r3(best)


def sunshaft(img: Image.Image, origin) -> Image.Image:
    """Soft warm light from the right / back wall (y=0), preview only."""
    w, h = img.size
    overlay = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    # a few soft bands from the NE wall down-left across the floor
    # origin is the tile-(0,0) top vertex
    # We'll draw a radial-ish gradient from the right wall centre.
    # Use numpy for a smooth warm veil.
    ys = np.arange(h)[:, None]
    xs = np.arange(w)[None, :]
    # Window wall is y=0, screen-right-up from room left. A shaft coming from
    # upper-right of the room rectangle.
    # Approximate window at tile (4.5, 0) mid-wall.
    wx, wy = cr.P(4.5, -0.2, origin)
    # distance in a diagonally squashed space so shafts feel iso
    dx = (xs - wx) / 220.0
    dy = (ys - wy) / 160.0
    # two soft beams
    proj = dx * 0.55 + dy * 0.84
    across = -dx * 0.84 + dy * 0.55
    beam1 = np.exp(-0.5 * (across / 0.55) ** 2) * np.clip(1.2 - np.abs(proj - 1.2) / 2.4, 0, 1)
    beam2 = np.exp(-0.5 * ((across - 0.9) / 0.4) ** 2) * np.clip(1.0 - np.abs(proj - 1.6) / 2.0, 0, 1)
    strength = 0.22 * beam1 + 0.12 * beam2
    # only over existing room pixels (don't veil the margin)
    base = np.asarray(img)
    cover = (base[..., 3] > 8).astype(np.float32)
    strength *= cover
    out = base.astype(np.float32)
    # screen-blend a warm colour
    warm = np.array([255.0, 228.0, 180.0])
    a = strength[..., None]
    out[..., :3] = out[..., :3] * (1 - a * 0.65) + warm * (a * 0.65) + out[..., :3] * a * 0.15
    out[..., :3] = np.clip(out[..., :3], 0, 255)
    return Image.fromarray(out.astype(np.uint8), "RGBA")


def asa_frame() -> tuple[Image.Image, tuple[int, int]]:
    sheet = Image.open(ASA_ISO / "asa_default_idle_S_6f_144.webp").convert("RGBA")
    fr = sheet.crop((0, 0, 144, 144))
    return fr, (72, 128)


def compose_previews(frames_imgs, surface_h):
    PREVIEW.mkdir(parents=True, exist_ok=True)
    styles_dir = str(STYLES_OUT)
    # layout: mockup-like, chair does not hide bookshelf
    # bed (1,0) r1 covers (1,0)(1,1); desk (3,0) r1 covers (3,0)(4,0);
    # shelf (5,0) r1; chair (4,1) r3 faces the desk; rug (2,3);
    # plant (1,2) at the foot of the bed; Asa on open tile (2,2).
    def item(fid, r, gx, gy):
        im, anc = frames_imgs[fid][r]
        fw, fh = ITEMS[fid]["footprint"]
        if r % 2:
            fw, fh = fh, fw
        return (im, anc, gx, gy, fw, fh, "RUG" if fid.startswith("rug") else "FLOOR")

    items = [
        item("rug_round_pink", 0, 2, 3),
        item("bed_single_pink", 1, 1, 0),
        item("bookshelf_open", 1, 5, 0),
        item("desk_wood", 1, 3, 0),
        item("chair_desk_lavender", 3, 4, 1),
        item("plant_potted", 0, 1, 2),
    ]
    room, origin = cr.room(styles_dir, "floor_wood_cream", "wall_dots_pink", 6, 6, items=items)
    # Asa, preview only — feet at the centre of tile (2,2)
    asa, foot = asa_frame()
    # draw at P(2.5, 2.5) - footAnchor
    ax, ay = cr.P(2.5, 4.5, origin)  # centre of tile (2,4), on the rug
    room.alpha_composite(asa, (round(ax - foot[0]), round(ay - foot[1])))
    room = sunshaft(room, origin)
    native = room
    native_path = PREVIEW / "starter_room_native.png"
    native.save(native_path)
    print("native", native.size, native_path)

    # 1080x2400 phone frame
    canvas = Image.new("RGBA", (1080, 2400), (246, 232, 220, 255))
    # soft vignette bg
    bg = Image.new("RGB", (1080, 2400), (246, 232, 220))
    # scale room to width 984
    scale = 984 / native.width
    rw, rh = 984, round(native.height * scale)
    scaled = native.resize((rw, rh), Image.LANCZOS)
    # place in the upper-middle
    px, py = 48, 420
    canvas = bg.convert("RGBA")
    canvas.alpha_composite(scaled, (px, py))
    # caption
    d = ImageDraw.Draw(canvas)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 28)
        font_s = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 22)
        font_b = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 34)
    except Exception:
        font = font_s = font_b = ImageFont.load_default()
    d.text((48, 80), "AsaHome  ·  style B pilot", font=font_b, fill=(110, 80, 70))
    d.text((48, 130), "Vẽ tay ấm áp  ·  6 món khởi đầu  ·  Asa (preview only)", font=font, fill=(140, 100, 90))
    d.text((48, py + rh + 36), "Pilot — chờ duyệt trước khi vẽ đủ 50 món. Asa chưa gắn vào app.", font=font_s, fill=(150, 110, 100))
    phone = canvas.convert("RGB")
    phone_path = PREVIEW / "starter_room_1080x2400.png"
    phone.save(phone_path, quality=95)
    print("phone", phone.size, phone_path)

    # contact sheet of every painted rotation
    # 6 items × up to 4 rotations
    cell_w, cell_h = 280, 320
    cols = 4
    rows = len(ITEMS)
    sheet = Image.new("RGB", (40 + cols * cell_w, 80 + rows * cell_h), (250, 240, 230))
    d = ImageDraw.Draw(sheet)
    d.text((24, 20), "AsaHome painted pilot — every item rotation  (desk r0/r2 constructed 1×2)", font=font, fill=(90, 70, 60))
    for i, fid in enumerate(ITEMS):
        meta = ITEMS[fid]
        for c, r in enumerate(range(4)):
            x = 20 + c * cell_w
            y = 70 + i * cell_h
            d.rounded_rectangle([x, y, x + cell_w - 10, y + cell_h - 10], 12, fill=(255, 250, 245), outline=(230, 210, 200))
            if r in frames_imgs[fid]:
                im, _ = frames_imgs[fid][r]
                sc = min((cell_w - 40) / im.width, (cell_h - 70) / im.height)
                sh = im.resize((max(1, round(im.width * sc)), max(1, round(im.height * sc))), Image.LANCZOS)
                sheet.paste(sh, (x + (cell_w - 10 - sh.width) // 2, y + 16 + (cell_h - 80 - sh.height) // 2), sh)
                label = f"{fid}  r{r}"
            else:
                label = f"{fid}  r{r}  — not generated"
                d.text((x + 20, y + cell_h // 2 - 10), "not generated\n(no stand-in)", font=font_s, fill=(180, 80, 70))
            d.text((x + 12, y + cell_h - 40), label[:28], font=font_s, fill=(110, 80, 70))
    cs_path = PREVIEW / "contact_sheet.png"
    sheet.save(cs_path, quality=95)
    print("contact", sheet.size, cs_path)
    return native_path, phone_path, cs_path


def patch_licenses():
    lpath = ASSETS / "licenses.json"
    L = json.loads(lpath.read_text())
    L["verifiedOn"] = "2026-11-17"
    # upsert source
    src = {
        "id": "asalife-own-painted-ai",
        "name": "AsaHome hand-painted starter furniture (style B, GenerateImage)",
        "author": "AsaLife project (AI-generated, owned by project)",
        "url": "https://github.com/TaVanTuan24/asalifeV2/tree/agent/02c-painted",
        "license": "CC0-1.0",
        "licenseUrl": "http://creativecommons.org/publicdomain/zero/1.0/",
        "commercialUse": True,
        "attributionRequired": False,
        "attributionNote": "AI-generated furniture and painted floor/wall textures, owned by the project. Project owner may relicense.",
        "evidence": "Generated 2026-11-17 with the project's GenerateImage tool from the approved style-B mockup; prompts and keyed intermediates live in the work log. Floor and walls are own painted textures projected with build_styles.py masks.",
        "tool": "GenerateImage",
        "date": "2026-11-17",
        "used": True,
        "modifications": "Chroma-keyed (cyan despill, premultiplied-correct edges), placed on ADR-014 footprints, packed as lossless WebP. Desk r0/r2 were painted onto a true 1x2 iso box from r1 wood (GenerateImage would only draw a wide 2x1 slab).",
    }
    L["sources"] = [s for s in L["sources"] if s.get("id") != "asalife-own-painted-ai"]
    L["sources"].append(src)
    painted_ids = set(ITEMS) | {"floor_wood_cream", "wall_dots_pink"}
    new_assets = []
    for a in L["assets"]:
        if a.get("assetId") in painted_ids:
            continue
        new_assets.append(a)
    for fid, meta in ITEMS.items():
        new_assets.append({
            "assetId": fid,
            "kind": "furniture",
            "sourceId": "asalife-own-painted-ai",
            "originalAsset": "GenerateImage painted isometric, owned by project",
            "originalUrl": src["url"],
            "author": src["author"],
            "license": "CC0-1.0",
            "commercialUse": True,
            "attributionRequired": False,
            "localPath": f"asahome/assets/manifest.json#sprites.{fid} (atlases/asahome_furniture_painted_a.webp)",
        })
    for sid, kind in (("floor_wood_cream", "style"), ("wall_dots_pink", "style")):
        new_assets.append({
            "assetId": sid,
            "kind": kind,
            "sourceId": "asalife-own-painted-ai",
            "originalAsset": "Painted seamless texture projected with ADR-014 masks",
            "originalUrl": src["url"],
            "author": src["author"],
            "license": "CC0-1.0",
            "commercialUse": True,
            "attributionRequired": False,
            "localPath": f"asahome/assets/manifest.json#sprites.{sid} (atlases/asahome_styles_a.webp)",
        })
    L["assets"] = new_assets
    lpath.write_text(json.dumps(L, ensure_ascii=False, indent=1) + "\n")
    # LICENSES.md — keep the generated table but add a painted section at the top
    md = (ASSETS / "LICENSES.md").read_text()
    banner = """# AsaHome asset licenses

> Updated 2026-11-17 (Asia/Bangkok) for the style-B **hand-painted pilot** on branch `agent/02c-painted`.
> Six starter-catalogue items plus the starter floor and wall were replaced with AI-generated art owned by the project (CC0-1.0, source `asalife-own-painted-ai`). Desk rotations 0 and 2 are painted 1×2 iso views constructed from the r1 wood palette (not 2D-rotated stand-ins). Remaining furniture is still Kenney CC0 as below. Floor and wall ids `floor_wood_cream` / `wall_dots_pink` and their catalog `nameVi` were kept (no migration); the pixels are painted wood grain and pink plaster.

"""
    # strip the first heading so we don't duplicate
    if md.startswith("# AsaHome asset licenses"):
        md = md.split("\n", 1)[1]
    # Patch the six furniture + two style rows' author/source visually would be
    # noisy; the machine file is authoritative and the banner states the change.
    # Still rewrite those table lines when we can match the asset name.
    lines = []
    replacements = {
        "`bed_single_pink`": "| `bed_single_pink` | furniture | GenerateImage painted isometric (style B) | AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | asahome/assets/manifest.json#sprites.bed_single_pink (atlases/asahome_furniture_painted_a.webp) |",
        "`rug_round_pink`": "| `rug_round_pink` | furniture | GenerateImage painted isometric (style B) | AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | asahome/assets/manifest.json#sprites.rug_round_pink (atlases/asahome_furniture_painted_a.webp) |",
        "`desk_wood`": "| `desk_wood` | furniture | GenerateImage painted isometric (style B); r0/r2 constructed on a true 1×2 iso box from r1 wood | AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | asahome/assets/manifest.json#sprites.desk_wood (atlases/asahome_furniture_painted_a.webp) |",
        "`chair_desk_lavender`": "| `chair_desk_lavender` | furniture | GenerateImage painted isometric (style B) | AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | asahome/assets/manifest.json#sprites.chair_desk_lavender (atlases/asahome_furniture_painted_a.webp) |",
        "`bookshelf_open`": "| `bookshelf_open` | furniture | GenerateImage painted isometric (style B) | AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | asahome/assets/manifest.json#sprites.bookshelf_open (atlases/asahome_furniture_painted_a.webp) |",
        "`plant_potted`": "| `plant_potted` | furniture | GenerateImage painted isometric (style B) | AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required | asahome/assets/manifest.json#sprites.plant_potted (atlases/asahome_furniture_painted_a.webp) |",
        "`floor_wood_cream`": "| `floor_wood_cream` | style | Painted honey-oak plank texture, ADR-014 diamond projection | AsaLife project | CC0-1.0 | yes | not required | asahome/assets/manifest.json#sprites.floor_wood_cream (atlases/asahome_styles_a.webp) |",
        "`wall_dots_pink`": "| `wall_dots_pink` | style | Painted dusty-rose plaster + wood baseboard (id kept; no longer dots) | AsaLife project | CC0-1.0 | yes | not required | asahome/assets/manifest.json#sprites.wall_dots_pink (atlases/asahome_styles_a.webp) |",
    }
    for line in md.splitlines():
        replaced = False
        for needle, new in replacements.items():
            if line.startswith("| " + needle) or line.startswith("| " + needle.strip("`")):
                # match `| `bed_single_pink` |`
                if needle in line.split("|")[1]:
                    lines.append(new)
                    replaced = True
                    break
        if not replaced:
            lines.append(line)
    # insert source row into the Sources table if missing
    text = banner + "\n".join(lines) + "\n"
    if "asalife-own-painted-ai" not in text:
        row = "| asalife-own-painted-ai | [AsaHome hand-painted starter furniture (style B, GenerateImage)](https://github.com/TaVanTuan24/asalifeV2/tree/agent/02c-painted) | AsaLife project (AI-generated, owned by project) | CC0-1.0 | yes | not required — Own AI-generated work. | Generated 2026-11-17 with GenerateImage from the approved style-B mockup |"
        text = text.replace(
            "| asalife-own-procedural |",
            row + "\n| asalife-own-procedural |",
        )
    (ASSETS / "LICENSES.md").write_text(text)
    print("licenses patched")


def main():
    KEYED.mkdir(parents=True, exist_ok=True)
    PLACED.mkdir(parents=True, exist_ok=True)
    # 1. key + place
    frames = {}  # fid -> {r: (im, anc)}
    for fid, meta in ITEMS.items():
        frames[fid] = {}
        for r, fn in meta["files"].items():
            kpath = KEYED / (Path(fn).stem + ".png")
            if kpath.exists():
                im = pk.tight_crop(Image.open(kpath).convert("RGBA"), pad=2)
            else:
                src = GEN / fn
                if not src.exists():
                    raise SystemExit(f"missing source {src}")
                im = pk.tight_crop(pk.chroma_key(Image.open(src)))
                im.save(kpath)
            fw, fh = meta["footprint"]
            if r % 2:
                fw, fh = fh, fw
            placed, anc = place_on_footprint(im, fw, fh, meta["place"])
            placed.save(PLACED / f"{fid}_r{r}.png")
            frames[fid][r] = (placed, anc)
            print(f"placed {fid} r{r} {placed.size} anchor={anc}")

    measured = measure_desk_surface(*frames["desk_wood"][1], fw=2, fh=1)
    surface_h = 52.0  # keep the settled pilot value; measurement oscillated
    print("desk surfaceHeightPx measured", measured, "using", surface_h)

    # 2. styles
    fl, wl, wr = build_painted_styles()
    patch_styles_atlas(fl, wl, wr)

    # 3. pack furniture atlas
    atl, boxes = pack_atlas(frames)
    atl_path = ASSETS / ATLAS_FILE
    atl_path.parent.mkdir(parents=True, exist_ok=True)
    atl.save(atl_path, "WEBP", lossless=True, quality=100, method=6)
    print("atlas", atl.size, atl_path, "bytes", atl_path.stat().st_size)

    # 4. patch manifest
    mpath = ASSETS / "manifest.json"
    m = json.loads(mpath.read_text())
    m["atlases"] = [a for a in m["atlases"] if a.get("key") != ATLAS_KEY]
    m["atlases"].append({"key": ATLAS_KEY, "file": ATLAS_FILE, "size": list(atl.size)})
    for fid, meta in ITEMS.items():
        spr = {"atlas": ATLAS_KEY, "frames": {}, "anchors": {}}
        for r, (im, anc) in frames[fid].items():
            box = boxes[(fid, r)]
            spr["frames"][str(r)] = box
            spr["anchors"][str(r)] = anc
        # default anchor = first available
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
                if fid == "desk_wood":
                    f["surfaceHeightPx"] = surface_h
                    f["hasSurface"] = True
        if fid == "desk_wood":
            pass
    for s in m["styles"]:
        if s["id"] == "floor_wood_cream":
            s["nameVi"] = "Sàn gỗ kem"
            s["licenseSourceId"] = "asalife-own-painted-ai"
        if s["id"] == "wall_dots_pink":
            s["nameVi"] = "Giấy dán chấm bi hồng"
            s["licenseSourceId"] = "asalife-own-painted-ai"
    mpath.write_text(json.dumps(m, ensure_ascii=False, indent=1) + "\n")
    print("manifest patched")

    # 5. licenses
    patch_licenses()

    # 6. previews
    compose_previews(frames, surface_h)

    # 7. validate
    import subprocess
    r = subprocess.run(
        [sys.executable, str(Path(__file__).resolve().parent / "validate_manifest.py"),
         "--assets", str(ASSETS)],
        cwd=str(ROOT),
    )
    print("validator exit", r.returncode)


if __name__ == "__main__":
    main()
