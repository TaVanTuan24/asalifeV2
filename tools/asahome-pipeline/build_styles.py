#!/usr/bin/env python3
"""Floor + wallpaper styles (own procedural art, CC0 / AsaLife project).
Output (cache): <out>/floor_<id>.png (128x64 diamond), <out>/wallL_<id>.png, <out>/wallR_<id>.png (64 x 32+H).
Geometry: floor sprite anchor = tile top vertex (64,0). Left wall (x=0 edge, NW) anchor (64,H); right wall (y=0 edge, NE) anchor (0,H)."""
import json, math, random, sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

TW, TH = 128, 64
WALL_H = 176                    # px = 1.347 Blender units at 130.64 px/unit (see blender_common)
S = 256                         # texture px per tile edge
WT_H = round(S * (WALL_H / 130.64) / 0.6)  # wall texture height keeping real-world aspect

def hx(h): h = h.lstrip('#'); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))
def shade(c, f): return tuple(max(0, min(255, round(v * f))) for v in c)

FLOORS = {
 "floor_wood_cream":   ("Sàn gỗ kem", "planks", ["#F1DFC4", "#EBD5B5", "#F5E6CF"], "#D9BF9C"),
 "floor_wood_honey":   ("Sàn gỗ mật ong", "planks", ["#E6C49A", "#DDB98D", "#EBCCA6"], "#C79F74"),
 "floor_tile_mint":    ("Sàn gạch bạc hà", "checker", ["#D6F1E5", "#FFFFFF"], "#B9E0CF"),
 "floor_carpet_pink":  ("Thảm trải sàn hồng", "carpet", ["#F9D3DD"], "#F1BCCB"),
 "floor_marble_lavender": ("Sàn đá oải hương", "marble", ["#EEE8FA", "#F7F3FD"], "#D7CBEF"),
 "floor_tatami_butter": ("Sàn chiếu vàng bơ", "tatami", ["#EFE3B2", "#E8DAA2"], "#B9C48E"),
}
WALLS = {
 "wall_plain_cream":   ("Tường kem trơn", "plain", ["#FFF5EA"], "#E9D3BE"),
 "wall_dots_pink":     ("Giấy dán chấm bi hồng", "dots", ["#FDE7EC", "#F7BCCB"], "#E7A9B9"),
 "wall_stripe_mint":   ("Giấy dán sọc bạc hà", "stripes", ["#EAF8F1", "#CDEEDF"], "#A9D9C3"),
 "wall_wainscot_sky":  ("Ốp gỗ xanh trời", "wainscot", ["#E6F2FC", "#FFF9F2"], "#BCD9F0"),
 "wall_stars_lavender": ("Giấy dán sao oải hương", "stars", ["#EFE8FB", "#FFF6CC"], "#CDBDEB"),
 "wall_brick_peach":   ("Tường gạch đào", "brick", ["#FFE4D3", "#FFF3EA"], "#F0C2A6"),
}
HOUSE_STYLES = {
 "starter_room": ("floor_wood_cream", "wall_dots_pink"),
 "cozy_studio": ("floor_tatami_butter", "wall_plain_cream"),
 "modern_apartment": ("floor_tile_mint", "wall_wainscot_sky"),
 "townhouse": ("floor_wood_honey", "wall_brick_peach"),
 "dream_villa": ("floor_marble_lavender", "wall_stars_lavender"),
}

def floor_tex(kind, cols, line, seed=1):
    rnd = random.Random(seed)
    im = Image.new("RGB", (S, S), hx(cols[0])); d = ImageDraw.Draw(im)
    L = hx(line)
    if kind == "planks":
        n = 4; w = S // n
        for i in range(n):
            c = hx(cols[i % len(cols)]); d.rectangle([0, i * w, S, (i + 1) * w], fill=c)
            off = (i * 97) % S
            for x in (off, (off + S // 2) % S):
                d.line([(x, i * w), (x, (i + 1) * w)], fill=L, width=3)
            d.line([(0, i * w), (S, i * w)], fill=L, width=3)
            for _ in range(3):   # faint grain
                y = i * w + rnd.randint(8, w - 8); x0 = rnd.randint(0, S)
                d.line([(x0, y), (x0 + rnd.randint(30, 80), y)], fill=shade(c, 0.97), width=2)
    elif kind == "checker":
        h = S // 2
        for a in range(2):
            for b in range(2):
                d.rectangle([a * h, b * h, (a + 1) * h, (b + 1) * h], fill=hx(cols[(a + b) % 2]))
        for k in range(3): d.line([(k * h, 0), (k * h, S)], fill=L, width=3); d.line([(0, k * h), (S, k * h)], fill=L, width=3)
    elif kind == "carpet":
        c = hx(cols[0])
        for _ in range(2600):
            x, y = rnd.randrange(S), rnd.randrange(S); f = rnd.uniform(0.96, 1.03)
            d.point((x, y), fill=shade(c, f))
        im = im.filter(ImageFilter.GaussianBlur(0.6))
    elif kind == "marble":
        h = S // 2
        for a in range(2):
            for b in range(2):
                d.rectangle([a * h, b * h, (a + 1) * h, (b + 1) * h], fill=hx(cols[(a + b) % 2]))
        for _ in range(6):
            x, y = rnd.randrange(S), rnd.randrange(S)
            pts = [(x, y)]
            for _ in range(6):
                x += rnd.randint(-30, 30); y += rnd.randint(10, 40); pts.append((x, y))
            d.line(pts, fill=hx(line), width=2)
        im = im.filter(ImageFilter.GaussianBlur(0.8)); d = ImageDraw.Draw(im)
        for k in range(3): d.line([(k * h, 0), (k * h, S)], fill=shade(hx(line), 0.95), width=2); d.line([(0, k * h), (S, k * h)], fill=shade(hx(line), 0.95), width=2)
    elif kind == "tatami":
        h = S // 2
        for a in range(2):
            d.rectangle([0, a * h, S, (a + 1) * h], fill=hx(cols[a % 2]))
            for y in range(a * h, (a + 1) * h, 6): d.line([(0, y), (S, y)], fill=shade(hx(cols[a % 2]), 0.975), width=1)
            d.rectangle([0, a * h, S, a * h + 9], fill=L)
        d.rectangle([0, 0, 9, S], fill=L)
    return im

def wall_tex(kind, cols, line, seed=2):
    rnd = random.Random(seed)
    W, H = S, WT_H
    im = Image.new("RGB", (W, H), hx(cols[0])); d = ImageDraw.Draw(im)
    if kind == "dots":
        step = S // 4
        for j, y in enumerate(range(step // 2, H, step)):
            for x in range((step // 2) * (j % 2), W + step, step):
                d.ellipse([x - 11, y - 11, x + 11, y + 11], fill=hx(cols[1]))
    elif kind == "stripes":
        step = S // 4
        for x in range(0, W, step): d.rectangle([x, 0, x + step // 2 - 1, H], fill=hx(cols[1]))
    elif kind == "stars":
        step = S // 3
        for j, y in enumerate(range(step // 2, H, step)):
            for x in range((step // 2) * (j % 2), W + step, step):
                pts = []
                for k in range(10):
                    r = 16 if k % 2 == 0 else 7; a = -math.pi / 2 + k * math.pi / 5
                    pts.append((x + r * math.cos(a), y + r * math.sin(a)))
                d.polygon(pts, fill=hx(cols[1]))
    elif kind == "brick":
        bh = 40; bw = S // 2
        d.rectangle([0, 0, W, H], fill=shade(hx(line), 1.08))
        for j, y in enumerate(range(0, H, bh)):
            for x in range(-bw + (bw // 2) * (j % 2), W + bw, bw):
                d.rectangle([x + 3, y + 3, x + bw - 3, y + bh - 3], fill=hx(cols[1]) if (x // bw + j) % 3 == 0 else hx(cols[0]))
    elif kind == "wainscot":
        top = int(H * 0.62)
        d.rectangle([0, 0, W, top], fill=hx(cols[0]))
        d.rectangle([0, top, W, H], fill=hx(cols[1]))
        for x in range(0, W, S // 2): d.rectangle([x + 18, top + 26, x + S // 2 - 18, H - 46], outline=hx(line), width=4)
        d.rectangle([0, top - 6, W, top + 8], fill=hx("#FFFFFF")); d.line([(0, top + 8), (W, top + 8)], fill=hx(line), width=3)
    # baseboard + top cap (all styles)
    d.rectangle([0, H - 26, W, H], fill=hx("#FFFFFF")); d.line([(0, H - 26), (W, H - 26)], fill=hx(line), width=3)
    d.rectangle([0, 0, W, 8], fill=shade(hx(line), 0.92))
    return im

def tiled(im, n=3):
    W, H = im.size; out = Image.new("RGB", (W * n, H * n))
    for a in range(n):
        for b in range(n): out.paste(im, (a * W, b * H))
    return out

def diamond_mask(w=TW, h=TH):
    m = Image.new("L", (w, h), 0); px = m.load()
    for y in range(h):
        for x in range(w):
            if abs(x + 0.5 - w / 2) / (w / 2) + abs(y + 0.5 - h / 2) / (h / 2) <= 1: px[x, y] = 255
    return m

def render_floor(tex):
    SSF = 4
    big = tiled(tex)
    # output (X,Y) in 4x space -> texture (col,row), centred on the middle copy (offset S)
    k = SSF
    a, b, c = S / (128 * k), S / (64 * k), -S / 2 + S
    d_, e, f = -S / (128 * k), S / (64 * k), S / 2 + S
    out = big.transform((TW * k, TH * k), Image.AFFINE, (a, b, c, d_, e, f), resample=Image.BICUBIC)
    out = out.resize((TW, TH), Image.LANCZOS).convert("RGBA")
    out.putalpha(diamond_mask())
    return out

def render_wall(tex, side, light):
    SSF = 4; k = SSF
    big = tiled(tex, 3); W, H = tex.size
    w, h = 64, 32 + WALL_H
    if side == "L":   # col = W - (W/64) x ; row = (H/WALL_H)(y - 32 + x/2)
        coeff = (-W / (64 * k), 0, W + W, (H / WALL_H) / (2 * k), (H / WALL_H) / k, -32 * H / WALL_H + H)
    else:             # col = (W/64) x ; row = (H/WALL_H)(y - x/2)
        coeff = (W / (64 * k), 0, W, -(H / WALL_H) / (2 * k), (H / WALL_H) / k, H)
    out = big.transform((w * k, h * k), Image.AFFINE, coeff, resample=Image.BICUBIC).resize((w, h), Image.LANCZOS)
    out = Image.eval(out, lambda v: round(v * light)).convert("RGBA")
    m = Image.new("L", (w, h), 0); px = m.load()
    for y in range(h):
        for x in range(w):
            xc, yc = x + 0.5, y + 0.5
            yt = (32 - xc / 2) if side == "L" else (xc / 2)   # top edge
            if yt <= yc <= yt + WALL_H: px[x, y] = 255
    out.putalpha(m)
    return out

def main(out):
    out = Path(out); out.mkdir(parents=True, exist_ok=True)
    meta = {"floors": {}, "walls": {}, "houseStyles": HOUSE_STYLES, "wallHeightPx": WALL_H}
    for i, (sid, (name, kind, cols, line)) in enumerate(FLOORS.items()):
        render_floor(floor_tex(kind, cols, line, seed=i)).save(out / f"{sid}.png")
        meta["floors"][sid] = {"nameVi": name, "anchor": [64, 0]}
    for i, (sid, (name, kind, cols, line)) in enumerate(WALLS.items()):
        tex = wall_tex(kind, cols, line, seed=i)
        render_wall(tex, "L", 0.98).save(out / f"{sid}_L.png")
        render_wall(tex, "R", 0.90).save(out / f"{sid}_R.png")
        meta["walls"][sid] = {"nameVi": name, "anchorL": [64, WALL_H], "anchorR": [0, WALL_H]}
    (out / "styles.json").write_text(json.dumps(meta, ensure_ascii=False, indent=1))
    print("styles ->", out)

if __name__ == "__main__":
    main(sys.argv[1])
