#!/usr/bin/env python3
"""AsaHome AI-to-pixel pipeline (Agent 02b).

Convert a single-object isometric illustration (flat magenta/rose background)
into a true pixel-art sprite: chroma-key, de-fringe, downscale to a logical
pixel grid, quantise to a shared limited palette, harden alpha, optional 1 px
outline, then integer-scale into the 128×64 engine atlas space.

Logical tile is 64×32 (exactly half of ADR-014's 128×64). Packed sprites are
nearest-neighbour ×2 so one logical pixel = 2×2 screen px. Documented in
PIXEL_ART.md.

    python3 pixelize.py key      --input foo.jpg --output foo_keyed.png
    python3 pixelize.py convert  --input foo_keyed.png --footprint 2,1 --out foo.png
    python3 pixelize.py place    --input foo.png --footprint 2,1 --out-dir qa/
    python3 pixelize.py palette  --json palette_pixel.json
"""
from __future__ import annotations

import argparse, json, math, sys
from collections import deque
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageChops

HERE = Path(__file__).resolve().parent
# engine / ADR-014
TILE_W, TILE_H, WALL_H = 128, 64, 176
# logical working grid (half-res)
LOG_SCALE = 2                          # atlas_px = logical_px * LOG_SCALE
LOG_TW, LOG_TH, LOG_WALL = TILE_W // LOG_SCALE, TILE_H // LOG_SCALE, WALL_H // LOG_SCALE
OUTLINE_DEFAULT = (42, 26, 16, 255)


def load_palette(path: Path | None = None) -> list[tuple[int, int, int]]:
    path = path or HERE / "palette_pixel.json"
    if not path.exists():
        path = Path("/workspace/asahome-pixel/palette/palette_pixel.json")
    data = json.loads(path.read_text())
    cols = []
    for c in data["colors"]:
        h = c["hex"].lstrip("#")
        cols.append((int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)))
    return cols


def nearest_color(rgb: tuple[int, int, int], pal: list[tuple[int, int, int]]) -> tuple[int, int, int]:
    r, g, b = rgb
    best, best_d = pal[0], 10**9
    for p in pal:
        d = (r - p[0]) ** 2 + (g - p[1]) ** 2 + (b - p[2]) ** 2
        if d < best_d:
            best, best_d = p, d
    return best


# ---------- chroma key -------------------------------------------------------

def is_magenta_bg(r: int, g: int, b: int) -> bool:
    """True for the JPEG-compressed magenta/rose flat backgrounds used in gens.

    Object colours (dusty pink blanket ~234,162,149; wood; leaves) all have
    G well above 40. Background clusters around (220, 0–15, 90–140) or neon
    (250, 0–40, 180–255).
    """
    if g > 48:
        return False
    if r < 170:
        return False
    # R dominates G, B is mid-to-high (magenta / rose, not orange)
    if (r - g) >= 130 and b >= 60:
        return True
    if r >= 200 and b >= 80 and g <= 40:
        return True
    return False


def chroma_key(im: Image.Image, dilate: int = 1) -> Image.Image:
    """Key every magenta/rose background pixel (not just those reachable
    from the border — otherwise holes under chair seats stay magenta),
    eat JPEG ringing, drop shadow-islands, then de-fringe."""
    im = im.convert("RGBA")
    w, h = im.size
    ip = im.load()
    bg = [[False] * w for _ in range(h)]
    for y in range(h):
        for x in range(w):
            r, g, b, a = ip[x, y]
            if a == 0 or is_magenta_bg(r, g, b):
                bg[y][x] = True

    # also treat near-black / dark-purple contact shadows as background
    # when they sit next to already-keyed pixels (baked shadows on magenta)
    def is_shadow(r, g, b):
        # dark magenta/purple cast only (B >= G). Brown wood legs have G > B.
        return (r + g + b) < 250 and b >= g and r >= 20 and g < 70

    changed = True
    while changed:
        changed = False
        for y in range(h):
            for x in range(w):
                if bg[y][x]:
                    continue
                r, g, b, a = ip[x, y]
                if not is_shadow(r, g, b):
                    continue
                for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < w and 0 <= yy < h and bg[yy][xx]:
                        bg[y][x] = True
                        changed = True
                        break

    if dilate:
        extra = []
        for y in range(h):
            for x in range(w):
                if bg[y][x]:
                    continue
                r, g, b, a = ip[x, y]
                if not (g < 90 and (r - g) > 80 and b > 50):
                    continue
                for dy in range(-dilate, dilate + 1):
                    for dx in range(-dilate, dilate + 1):
                        xx, yy = x + dx, y + dy
                        if 0 <= xx < w and 0 <= yy < h and bg[yy][xx]:
                            extra.append((x, y))
                            break
        for x, y in extra:
            bg[y][x] = True

    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    opx = out.load()
    for y in range(h):
        for x in range(w):
            if not bg[y][x]:
                r, g, b, a = ip[x, y]
                opx[x, y] = (r, g, b, 255)
    out = keep_largest_component(out)
    return defringe(out)


def keep_largest_component(im: Image.Image) -> Image.Image:
    """Drop disconnected leftover blobs (baked shadows, JPEG crumbs)."""
    w, h = im.size
    px = im.load()
    seen = [[False] * w for _ in range(h)]
    best = []
    for y in range(h):
        for x in range(w):
            if seen[y][x] or px[x, y][3] == 0:
                continue
            stack = [(x, y)]
            seen[y][x] = True
            comp = []
            while stack:
                cx, cy = stack.pop()
                comp.append((cx, cy))
                for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    xx, yy = cx + dx, cy + dy
                    if 0 <= xx < w and 0 <= yy < h and not seen[yy][xx] and px[xx, yy][3] != 0:
                        seen[yy][xx] = True
                        stack.append((xx, yy))
            if len(comp) > len(best):
                best = comp
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    op = out.load()
    for x, y in best:
        op[x, y] = px[x, y]
    return out


def defringe(im: Image.Image, passes: int = 2) -> Image.Image:
    """Replace edge pixels that still carry a magenta/rose tint with the
    average of their non-background neighbours (kills JPEG halo)."""
    w, h = im.size
    out = im.copy()
    for _ in range(passes):
        px = out.load()
        src = out.copy()
        sp = src.load()
        for y in range(h):
            for x in range(w):
                r, g, b, a = sp[x, y]
                if a == 0:
                    continue
                # edge?
                edge = False
                for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                    xx, yy = x + dx, y + dy
                    if not (0 <= xx < w and 0 <= yy < h) or sp[xx, yy][3] == 0:
                        edge = True
                        break
                if not edge:
                    continue
                if g < 110 and (r - g) > 60 and b > 70:
                    # sample opaque neighbours that are not themselves tinted
                    rs = gs = bs = n = 0
                    for dy in range(-1, 2):
                        for dx in range(-1, 2):
                            if dx == 0 and dy == 0:
                                continue
                            xx, yy = x + dx, y + dy
                            if 0 <= xx < w and 0 <= yy < h:
                                rr, gg, bb, aa = sp[xx, yy]
                                if aa and not (gg < 110 and (rr - gg) > 60 and bb > 70):
                                    rs += rr; gs += gg; bs += bb; n += 1
                    if n:
                        px[x, y] = (rs // n, gs // n, bs // n, 255)
                    else:
                        px[x, y] = (0, 0, 0, 0)
    return out


# ---------- downscale / quantise / outline -----------------------------------

def harden_alpha(im: Image.Image, threshold: int = 128) -> Image.Image:
    im = im.convert("RGBA")
    r, g, b, a = im.split()
    a = a.point(lambda v: 255 if v >= threshold else 0)
    im.putalpha(a)
    return im


def quantize_to_palette(im: Image.Image, pal: list[tuple[int, int, int]]) -> Image.Image:
    """Nearest-colour, no dither, preserve hard alpha."""
    im = im.convert("RGBA")
    w, h = im.size
    px = im.load()
    # cache
    cache: dict[tuple[int, int, int], tuple[int, int, int]] = {}
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a == 0:
                px[x, y] = (0, 0, 0, 0)
                continue
            key = (r, g, b)
            if key not in cache:
                cache[key] = nearest_color(key, pal)
            rr, gg, bb = cache[key]
            px[x, y] = (rr, gg, bb, 255)
    return im


def outline(im: Image.Image, color: tuple[int, int, int, int] = OUTLINE_DEFAULT) -> Image.Image:
    """1 px dark outline in transparent neighbours of opaque pixels."""
    w, h = im.size
    src = im.copy()
    sp = src.load()
    out = im.copy()
    op = out.load()
    for y in range(h):
        for x in range(w):
            if sp[x, y][3] != 0:
                continue
            hit = False
            for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                xx, yy = x + dx, y + dy
                if 0 <= xx < w and 0 <= yy < h and sp[xx, yy][3] != 0:
                    hit = True
                    break
            if hit:
                op[x, y] = color
    return out


def downscale_logical(im: Image.Image, target_w: int) -> Image.Image:
    """Area-average downscale so the opaque bbox width becomes target_w logical px."""
    im = im.convert("RGBA")
    bbox = im.getchannel("A").point(lambda a: 255 if a else 0).getbbox()
    if not bbox:
        raise ValueError("empty sprite after chroma key")
    # pad 2 px so BOX filter has a little context
    x0, y0, x1, y1 = bbox
    x0, y0 = max(0, x0 - 2), max(0, y0 - 2)
    x1, y1 = min(im.width, x1 + 2), min(im.height, y1 + 2)
    crop = im.crop((x0, y0, x1, y1))
    src_w = crop.width
    if src_w <= 0:
        raise ValueError("empty crop")
    scale = target_w / src_w
    tw = max(1, target_w)
    th = max(1, round(crop.height * scale))
    # BOX (= area) is the right filter when shrinking illustrations into pixels
    small = crop.resize((tw, th), Image.BOX)
    return harden_alpha(small, threshold=120)


def convert_sprite(
    keyed: Image.Image,
    footprint: tuple[int, int],
    pal: list[tuple[int, int, int]],
    do_outline: bool = True,
    width_slack: float = 1.08,
) -> Image.Image:
    """keyed RGBA → logical-pixel sprite (not yet ×2)."""
    fw, fh = footprint
    # footprint diamond width in logical px, plus a little for overhang
    diamond_w = (fw + fh) * (LOG_TW // 2)   # 1x1=64, 2x1=96, 2x2=128
    target_w = max(8, round(diamond_w * width_slack))
    small = downscale_logical(keyed, target_w)
    small = quantize_to_palette(small, pal)
    small = harden_alpha(small, 128)
    if do_outline:
        small = outline(small)
        small = quantize_to_palette(small, pal + [OUTLINE_DEFAULT[:3]])
        small = harden_alpha(small, 128)
    return small


def integer_scale(im: Image.Image, n: int = LOG_SCALE) -> Image.Image:
    if n == 1:
        return im
    return im.resize((im.width * n, im.height * n), Image.NEAREST)


# ---------- footprint placement / anchors (ADR-014) --------------------------

def P_log(x: float, y: float) -> tuple[float, float]:
    """Logical-pixel projection. Origin = top vertex of tile (0,0)."""
    return ((x - y) * (LOG_TW / 2), (x + y) * (LOG_TH / 2))


def footprint_corners(fw: int, fh: int) -> list[tuple[float, float]]:
    return [P_log(0, 0), P_log(fw, 0), P_log(fw, fh), P_log(0, fh)]


def place_on_footprint(
    spr: Image.Image,
    fw: int,
    fh: int,
    bottom_inset: int = 2,
    nudge: tuple[int, int] = (0, 0),
) -> tuple[Image.Image, tuple[float, float], Image.Image]:
    """Sit a logical-pixel sprite on its footprint diamond.

    The lowest opaque pixels are aligned to the bottom vertex, minus
    `bottom_inset` logical px (the front of a pot/leg sits slightly inside
    the diamond, not on the point). Horizontal centre of the lower band is
    aligned to the bottom vertex's x. `nudge` is (dx, dy) in logical px
    (positive x moves the sprite right).

    Returns (trimmed_sprite, anchor_logical, debug_image).
    Anchor is the position of P(0,0) inside the trimmed sprite, ADR-014.
    """
    corners = footprint_corners(fw, fh)
    xs = [p[0] for p in corners]; ys = [p[1] for p in corners]
    # canvas large enough for diamond + sprite height
    pad = 8
    minx, miny = math.floor(min(xs)) - pad, math.floor(min(ys)) - spr.height - pad
    maxx, maxy = math.ceil(max(xs)) + pad, math.ceil(max(ys)) + pad
    # we'll place diamond with origin at (-minx, -miny + extra_top)
    # actually allocate a tall canvas
    extra_top = spr.height + 16
    origin = (-minx, -miny + extra_top)
    cw = int(maxx - minx) + 4
    ch = int(maxy - miny) + extra_top + 4
    canvas = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))

    # lowest opaque band
    a = spr.getchannel("A")
    bbox = a.point(lambda v: 255 if v else 0).getbbox()
    if not bbox:
        raise ValueError("empty sprite")
    x0, y0, x1, y1 = bbox
    # average x of opaque pixels in the bottom 3 rows of the bbox
    band_y0 = max(y0, y1 - 3)
    sp = spr.load()
    xs_b = []
    for y in range(band_y0, y1):
        for x in range(x0, x1):
            if sp[x, y][3]:
                xs_b.append(x)
    foot_x = sum(xs_b) / len(xs_b) if xs_b else (x0 + x1) / 2
    foot_y = y1 - 1  # lowest opaque row (inclusive end is y1)

    Bx, By = P_log(fw, fh) if False else corners[2]  # bottom vertex
    # we want (foot_x, foot_y) to land on (origin + bottom - inset)
    # sprite pastes at (paste_x, paste_y) so sprite local (foot_x, foot_y)
    # -> canvas (paste_x + foot_x, paste_y + foot_y)
    target_x = origin[0] + Bx + nudge[0]
    target_y = origin[1] + By - bottom_inset + nudge[1]
    paste_x = round(target_x - foot_x)
    paste_y = round(target_y - foot_y)
    canvas.alpha_composite(spr, (paste_x, paste_y))

    # trim
    bbox2 = canvas.getchannel("A").point(lambda v: 255 if v else 0).getbbox()
    if not bbox2:
        raise ValueError("empty after place")
    tx0, ty0, tx1, ty1 = bbox2
    # 1 px pad for outline
    tx0, ty0 = max(0, tx0 - 1), max(0, ty0 - 1)
    tx1, ty1 = min(cw, tx1 + 1), min(ch, ty1 + 1)
    trimmed = canvas.crop((tx0, ty0, tx1, ty1))
    # P(0,0) in canvas is `origin`; in trimmed it's origin - (tx0, ty0)
    anchor = (round(origin[0] - tx0, 1), round(origin[1] - ty0, 1))

    # debug: diamond + origin + sprite
    dbg = Image.new("RGBA", canvas.size, (40, 30, 28, 255))
    # faint grid? just diamond
    d = ImageDraw.Draw(dbg)
    dpts = [(origin[0] + p[0], origin[1] + p[1]) for p in corners]
    d.polygon(dpts, outline=(0, 220, 220, 255))
    for p in dpts:
        d.ellipse((p[0] - 1, p[1] - 1, p[0] + 1, p[1] + 1), fill=(255, 255, 0, 255))
    # origin
    ox, oy = origin
    d.line((ox - 4, oy, ox + 4, oy), fill=(255, 80, 80, 255))
    d.line((ox, oy - 4, ox, oy + 4), fill=(255, 80, 80, 255))
    dbg.alpha_composite(canvas)
    # crop debug around content
    dbg = dbg.crop((max(0, tx0 - 20), max(0, ty0 - 20), min(cw, tx1 + 20), min(ch, ty1 + 20)))
    return trimmed, anchor, dbg


# ---------- CLI --------------------------------------------------------------

def cmd_key(a):
    im = chroma_key(Image.open(a.input))
    Path(a.output).parent.mkdir(parents=True, exist_ok=True)
    im.save(a.output)
    print("keyed", a.output, im.size, "opaque", sum(1 for v in im.getchannel("A").getdata() if v))


def cmd_convert(a):
    pal = load_palette(Path(a.palette) if a.palette else None)
    fw, fh = (int(x) for x in a.footprint.split(","))
    keyed = Image.open(a.input).convert("RGBA")
    if keyed.getchannel("A").getbbox() is None or max(keyed.getextrema()[3] or (0, 0)) < 255:
        # maybe not yet keyed
        keyed = chroma_key(Image.open(a.input))
    spr = convert_sprite(keyed, (fw, fh), pal, do_outline=not a.no_outline, width_slack=a.slack)
    Path(a.out).parent.mkdir(parents=True, exist_ok=True)
    spr.save(a.out)
    print("logical sprite", a.out, spr.size)


def cmd_place(a):
    fw, fh = (int(x) for x in a.footprint.split(","))
    spr = Image.open(a.input).convert("RGBA")
    nudge = (0, 0)
    if a.nudge:
        nudge = tuple(int(x) for x in a.nudge.split(","))
    trimmed, anchor, dbg = place_on_footprint(spr, fw, fh, bottom_inset=a.inset, nudge=nudge)
    out = Path(a.out_dir); out.mkdir(parents=True, exist_ok=True)
    stem = Path(a.input).stem
    trimmed.save(out / f"{stem}_placed.png")
    integer_scale(trimmed).save(out / f"{stem}_x2.png")
    dbg_x = integer_scale(dbg)
    dbg_x.save(out / f"{stem}_debug.png")
    print("placed", stem, "logical", trimmed.size, "anchor_log", anchor, "anchor_atlas", (anchor[0] * LOG_SCALE, anchor[1] * LOG_SCALE))


def cmd_palette(a):
    pal = load_palette(Path(a.json) if a.json else None)
    sw = 24
    cols = 12
    rows = math.ceil(len(pal) / cols)
    im = Image.new("RGB", (cols * sw, rows * sw), (20, 16, 14))
    d = ImageDraw.Draw(im)
    for i, c in enumerate(pal):
        x, y = (i % cols) * sw, (i // cols) * sw
        d.rectangle((x, y, x + sw - 1, y + sw - 1), fill=c)
    out = Path(a.out or "/workspace/asahome-pixel/preview/palette_swatch.png")
    out.parent.mkdir(parents=True, exist_ok=True)
    im.save(out)
    print("palette", len(pal), "->", out)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    k = sub.add_parser("key"); k.add_argument("--input", required=True); k.add_argument("--output", required=True)
    k.set_defaults(func=cmd_key)
    c = sub.add_parser("convert")
    c.add_argument("--input", required=True); c.add_argument("--footprint", required=True)
    c.add_argument("--out", required=True); c.add_argument("--palette"); c.add_argument("--no-outline", action="store_true")
    c.add_argument("--slack", type=float, default=1.08)
    c.set_defaults(func=cmd_convert)
    p = sub.add_parser("place")
    p.add_argument("--input", required=True); p.add_argument("--footprint", required=True)
    p.add_argument("--out-dir", required=True); p.add_argument("--nudge", default=None)
    p.add_argument("--inset", type=int, default=2)
    p.set_defaults(func=cmd_place)
    pal = sub.add_parser("palette"); pal.add_argument("--json"); pal.add_argument("--out")
    pal.set_defaults(func=cmd_palette)
    a = ap.parse_args(); a.func(a)


if __name__ == "__main__":
    main()
