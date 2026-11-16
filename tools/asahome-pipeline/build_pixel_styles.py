#!/usr/bin/env python3
"""Pixel-art floor tile + wall segments for the AsaHome starter room.

Logical grid is 64×32 / wall 88 px; output is integer-scaled ×2 to the ADR-014
contract (128×64 floor diamond, 64×208 wall segments, anchors unchanged).
Tiles are designed to tile exactly under the same diamond mask as build_styles.py.

    python3 build_pixel_styles.py --out /workspace/asahome-pixel/styles
"""
from __future__ import annotations

import argparse, json, random, sys
from pathlib import Path
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import build_styles as bs
import pixelize as px

# palette shortcuts
def H(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


# Wood planks (logical 32×32 texture, 2 planks per tile in y, runs along x)
PLANK = [
    H("#5A3018"), H("#6B3C19"), H("#7A4A24"), H("#8B5A30"),
    H("#9C6A3C"), H("#A87547"), H("#B88650"), H("#C49860"),
    H("#D4AA70"), H("#E0BC88"), H("#E8CFA0"),
]
SEAM = H("#3B2418")
GRAIN = H("#4A3020")

# Walls
CREAM = [H("#FBF3E6"), H("#F6E8D4"), H("#EDE0CC"), H("#E0D0B8")]
PINK = [H("#F8D8D4"), H("#F0C4C0"), H("#EAA295"), H("#E09088"), H("#D07870")]
RAIL = H("#FFFCF8")
RAIL_S = H("#E0D0B8")
CAP = H("#C8B498")


def plank_tex(s: int = 32, seed: int = 7) -> Image.Image:
    """Seamless top-down wood, planks run along x (horizontal). 3 long planks
    per tile, one staggered end-joint each, warm mid-tones, soft seams."""
    rnd = random.Random(seed)
    im = Image.new("RGBA", (s, s), PLANK[6])
    d = ImageDraw.Draw(im)
    n = 3
    # 3 planks; last one absorbs the remainder so we wrap cleanly
    edges = [round(i * s / n) for i in range(n)] + [s]
    mid = [6, 7, 8]  # warmer mid indices into PLANK
    for i in range(n):
        y0, y1 = edges[i], edges[i + 1]
        base_idx = mid[i % len(mid)]
        for y in range(y0, y1):
            # slight per-row drift
            idx = max(4, min(len(PLANK) - 2, base_idx + rnd.choice((0, 0, 0, 1, -1))))
            for x in range(s):
                c = PLANK[idx]
                if rnd.random() < 0.10:
                    c = PLANK[max(4, min(len(PLANK) - 1, idx + rnd.choice((-1, 1))))]
                im.putpixel((x, y), c)
        # ONE end joint, staggered so it doesn't form a grid
        off = (i * 11 + 5) % s
        joint = H("#8B5A30")
        d.line([(off, y0 + 1), (off, y1 - 1)], fill=joint)
        # soft seam between planks (not near-black)
        if y0 > 0:
            d.line([(0, y0), (s - 1, y0)], fill=H("#9C6A3C"))
        # a few grain ticks along x
        for _ in range(2):
            y = rnd.randint(y0 + 1, max(y0 + 1, y1 - 2))
            x0 = rnd.randint(0, s - 6)
            d.line([(x0, y), (x0 + rnd.randint(3, 8), y)], fill=H("#C49860"))
    return im


def wall_tex(w: int = 32, h: int = 88, seed: int = 3) -> Image.Image:
    """Front-facing wall, tileable in x. Cream upper, pink wainscot, rails.
    Logical: 32 wide (one tile edge's unprojected width is 32), 88 tall (= WALL_H/2)."""
    rnd = random.Random(seed)
    im = Image.new("RGBA", (w, h), CREAM[1])
    d = ImageDraw.Draw(im)
    # proportions from the style-C mockup: wainscot occupies ~38% from the floor,
    # with a white chair rail and a white baseboard.
    base_h = 5
    rail_h = 3
    wain = int(h * 0.38)
    top = h - wain
    # upper cream with very slight plaster noise
    for y in range(0, top):
        for x in range(w):
            c = CREAM[1 if rnd.random() > 0.07 else rnd.choice((0, 2))]
            im.putpixel((x, y), c)
    # chair rail
    d.rectangle([0, top - rail_h, w - 1, top], fill=RAIL)
    d.line([(0, top), (w - 1, top)], fill=RAIL_S)
    # pink wainscot
    for y in range(top, h - base_h):
        for x in range(w):
            c = PINK[2 if rnd.random() > 0.1 else rnd.choice((1, 3))]
            im.putpixel((x, y), c)
    # faint vertical panel every 16 px
    for x in range(0, w, 16):
        d.line([(x, top + 2), (x, h - base_h - 1)], fill=PINK[3])
    # baseboard
    d.rectangle([0, h - base_h, w - 1, h - 1], fill=RAIL)
    d.line([(0, h - base_h), (w - 1, h - base_h)], fill=RAIL_S)
    # ceiling cap
    d.rectangle([0, 0, w - 1, 2], fill=CAP)
    return im


def project_floor(tex: Image.Image) -> Image.Image:
    """Nearest-neighbour iso projection of a seamless texture onto a 64×32
    logical diamond, then ×2 to 128×64 with the exact build_styles mask."""
    # work at logical, then scale
    S = tex.width
    tw, th = px.LOG_TW, px.LOG_TH  # 64, 32
    # map output pixel -> texture, same affine as build_styles.render_floor
    # col = (S/128)*X + (S/64)*Y - S/2    (in 128-space)
    # For logical 64×32, X_eng = 2*X, so col = (S/64)*x + (S/32)*y - S/2
    out = Image.new("RGBA", (tw, th), (0, 0, 0, 0))
    # tile the texture so sampling can wrap
    big = Image.new("RGBA", (S * 3, S * 3))
    for a in range(3):
        for b in range(3):
            big.paste(tex, (a * S, b * S))
    bp = big.load()
    op = out.load()
    for y in range(th):
        for x in range(tw):
            # engine-space coords of this logical pixel centre
            X = x * 2 + 1  # 0..127
            Y = y * 2 + 1
            col = (S / 128.0) * X + (S / 64.0) * Y - S / 2 + S   # +S = middle copy
            row = -(S / 128.0) * X + (S / 64.0) * Y + S / 2 + S
            ci, ri = int(round(col)) % (S * 3), int(round(row)) % (S * 3)
            # keep in the 3×3
            ci = max(0, min(S * 3 - 1, ci)); ri = max(0, min(S * 3 - 1, ri))
            op[x, y] = bp[ci, ri]
    # ×2 then apply the exact engine diamond mask (hard edges, exact tiling)
    bigo = out.resize((px.TILE_W, px.TILE_H), Image.NEAREST)
    mask = bs.diamond_mask(px.TILE_W, px.TILE_H)
    bigo.putalpha(mask)
    return bigo


def project_wall(tex: Image.Image, side: str, light: float) -> Image.Image:
    """Nearest-neighbour project onto the 32×104 logical wall quad, then ×2
    to 64×208 with the exact build_styles wall mask."""
    W, H = tex.size
    # logical wall sprite
    lw, lh = 32, 16 + px.LOG_WALL  # 32 × 104
    out = Image.new("RGBA", (lw, lh), (0, 0, 0, 0))
    big = Image.new("RGBA", (W * 3, H * 3))
    for a in range(3):
        for b in range(3):
            big.paste(tex, (a * W, b * H))
    bp = big.load()
    op = out.load()
    # affine from build_styles.render_wall, expressed in engine px then halved
    # L: col = W - (W/64)*x_eng ; row = (H/WALL_H)*(y_eng - 32 + x_eng/2)
    # R: col = (W/64)*x_eng     ; row = (H/WALL_H)*(y_eng - x_eng/2)
    for y in range(lh):
        for x in range(lw):
            xe, ye = x * 2 + 0.5, y * 2 + 0.5
            if side == "L":
                col = W - (W / 64.0) * xe + W
                row = (H / px.WALL_H) * (ye - 32 + xe / 2.0) + H
            else:
                col = (W / 64.0) * xe + W
                row = (H / px.WALL_H) * (ye - xe / 2.0) + H
            ci = int(round(col)) % (W * 3)
            ri = int(round(row)) % (H * 3)
            r, g, b, a = bp[ci, ri]
            op[x, y] = (min(255, max(0, round(r * light))),
                        min(255, max(0, round(g * light))),
                        min(255, max(0, round(b * light))), a)
    bigo = out.resize((64, 32 + px.WALL_H), Image.NEAREST)  # 64×208
    # exact engine mask
    m = Image.new("L", bigo.size, 0)
    mp = m.load()
    ww, hh = bigo.size
    for y in range(hh):
        for x in range(ww):
            xc, yc = x + 0.5, y + 0.5
            yt = (32 - xc / 2) if side == "L" else (xc / 2)
            if yt <= yc <= yt + px.WALL_H:
                mp[x, y] = 255
    bigo.putalpha(m)
    return bigo


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="/workspace/asahome-pixel/styles")
    a = ap.parse_args()
    out = Path(a.out); out.mkdir(parents=True, exist_ok=True)
    pal = px.load_palette()

    tex = plank_tex(32, seed=7)
    tex.save(out / "tex_floor_wood.png")
    floor = project_floor(tex)
    # quantise (already palette colours, but lighting might have drifted — it hasn't)
    floor = px.quantize_to_palette(floor, pal)
    floor = px.harden_alpha(floor, 128)
    floor.save(out / "floor_wood_cream.png")

    wt = wall_tex(32, 88, seed=3)
    wt.save(out / "tex_wall.png")
    # L (NW, x=0) slightly cooler/dimmer; R (NE, y=0, window wall) slightly warmer
    wl = project_wall(wt, "L", 0.92)
    wr = project_wall(wt, "R", 1.02)
    wl = px.quantize_to_palette(wl, pal); wl = px.harden_alpha(wl, 128)
    wr = px.quantize_to_palette(wr, pal); wr = px.harden_alpha(wr, 128)
    wl.save(out / "wall_dots_pink_L.png")
    wr.save(out / "wall_dots_pink_R.png")

    # tiling proof (3×3 floor diamonds)
    proof = Image.new("RGBA", (128 * 2 + 8, 64 * 3 + 8), (40, 30, 28, 255))
    for gx, gy in ((0, 0), (1, 0), (0, 1), (1, 1), (2, 0), (0, 2), (2, 1), (1, 2), (2, 2)):
        x = 4 + 64 + (gx - gy) * 64
        y = 4 + (gx + gy) * 32
        proof.alpha_composite(floor, (x - 64, y))
    proof.save(out / "floor_tile_proof.png")
    print("styles ->", out, "floor", floor.size, "wall", wl.size)


if __name__ == "__main__":
    main()
