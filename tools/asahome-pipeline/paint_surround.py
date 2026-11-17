#!/usr/bin/env python3
"""Paint the AsaHome outdoor surround atlas (style-B, warm, soft, not noisy).

Project-owned procedural painting (PIL). Deterministic (fixed seed). Writes
asahome/engine/surround/surround_atlas.webp plus a labeled contact sheet.
"""
from __future__ import annotations

import hashlib
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "asahome" / "assets" / "surround"
SEED = 21_25_07

# Atlas regions (x, y, w, h) — kept in sync with room_garden.gd / room_sky.gd
REGIONS = {
    "grass": (0, 0, 256, 256),
    "dirt": (256, 0, 128, 128),
    "stone": (384, 0, 128, 128),
    "tree_a": (512, 0, 256, 320),
    "tree_b": (768, 0, 256, 360),
    "bush_a": (0, 256, 160, 120),
    "bush_b": (160, 256, 160, 120),
    "hedge": (320, 128, 192, 100),
    "flowers_a": (0, 384, 128, 80),
    "flowers_b": (128, 384, 128, 80),
    "pot": (256, 384, 72, 96),
    "fence": (328, 384, 160, 80),
    "cloud_a": (0, 480, 256, 110),
    "cloud_b": (256, 480, 256, 110),
    "moon": (512, 360, 80, 80),
    "leaf": (600, 360, 24, 24),
}

ATLAS = (1024, 640)


def rng(seed: int) -> np.random.Generator:
    return np.random.default_rng(seed)


def rgba(w: int, h: int, color=(0, 0, 0, 0)) -> Image.Image:
    return Image.new("RGBA", (w, h), color)


def to_arr(im: Image.Image) -> np.ndarray:
    return np.array(im, dtype=np.float32)


def from_arr(a: np.ndarray) -> Image.Image:
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")


def gauss_kernel(radius: int) -> np.ndarray:
    s = radius * 2 + 1
    ax = np.arange(-radius, radius + 1, dtype=np.float32)
    xx, yy = np.meshgrid(ax, ax)
    sig = max(0.6, radius / 2.2)
    k = np.exp(-(xx * xx + yy * yy) / (2 * sig * sig))
    return k


def stamp(canvas: np.ndarray, cx: float, cy: float, rx: float, ry: float, color, alpha=1.0, softness=1.0):
    """Additive soft ellipse stamp. color is RGB 0-255 or RGBA."""
    h, w = canvas.shape[:2]
    col = np.array(color[:3], dtype=np.float32)
    a0 = (color[3] / 255.0 if len(color) > 3 else 1.0) * alpha
    rx = max(1.0, rx)
    ry = max(1.0, ry)
    x0 = max(0, int(cx - rx * 2))
    x1 = min(w, int(cx + rx * 2) + 1)
    y0 = max(0, int(cy - ry * 2))
    y1 = min(h, int(cy + ry * 2) + 1)
    if x1 <= x0 or y1 <= y0:
        return
    ys, xs = np.ogrid[y0:y1, x0:x1]
    dx = (xs - cx) / rx
    dy = (ys - cy) / ry
    d = dx * dx + dy * dy
    fall = np.clip(1.0 - d / (2.0 * softness + 1e-6), 0, 1)
    # smoother than linear: smoothstep-ish
    fall = fall * fall * (3.0 - 2.0 * fall)
    a = fall * a0
    sl = canvas[y0:y1, x0:x1]
    src_a = a[..., None]
    out_a = src_a + sl[..., 3:4] / 255.0 * (1.0 - src_a)
    rgb = sl[..., :3] * (1.0 - src_a) + col * src_a
    # where out_a==0 keep 0
    sl[..., :3] = rgb
    sl[..., 3] = np.clip(out_a[..., 0] * 255.0, 0, 255)
    canvas[y0:y1, x0:x1] = sl


def stamp_wrap(canvas, cx, cy, rx, ry, color, alpha=1.0, softness=1.0):
    h, w = canvas.shape[:2]
    for ox in (-w, 0, w):
        for oy in (-h, 0, h):
            stamp(canvas, cx + ox, cy + oy, rx, ry, color, alpha=alpha, softness=softness)


def paper_grain(w: int, h: int, gen: np.random.Generator, amp=4.0, scale=8) -> np.ndarray:
    """Low-frequency luminance grain, very quiet (not noisy sand)."""
    sw, sh = max(4, w // scale), max(4, h // scale)
    small = gen.normal(0, 1, (sh, sw)).astype(np.float32)
    im = Image.fromarray((small * 32 + 128).clip(0, 255).astype(np.uint8), "L")
    im = im.resize((w, h), Image.Resampling.BICUBIC)
    g = (np.array(im, dtype=np.float32) - 128.0) / 32.0
    return g * amp


def paint_grass(gen: np.random.Generator) -> Image.Image:
    w = h = 256
    base = np.zeros((h, w, 4), np.float32)
    base[..., 0] = 138
    base[..., 1] = 156
    base[..., 2] = 104
    base[..., 3] = 255
    patches = [
        (40, 50, 90, 70, (156, 170, 114), 0.40),
        (180, 40, 80, 60, (122, 142, 92), 0.36),
        (80, 180, 100, 80, (164, 176, 118), 0.36),
        (200, 190, 70, 60, (116, 134, 88), 0.32),
        (120, 100, 110, 90, (148, 164, 110), 0.28),
        (20, 200, 60, 50, (130, 148, 98), 0.28),
    ]
    for x, y, rx, ry, c, a in patches:
        stamp_wrap(base, x, y, rx, ry, c, alpha=a, softness=1.5)
    for _ in range(16):
        x, y = float(gen.uniform(0, w)), float(gen.uniform(0, h))
        rx, ry = float(gen.uniform(14, 32)), float(gen.uniform(10, 24))
        if gen.random() < 0.5:
            stamp_wrap(base, x, y, rx, ry, (172, 184, 126), alpha=0.16, softness=1.6)
        else:
            stamp_wrap(base, x, y, rx, ry, (108, 126, 84), alpha=0.14, softness=1.6)
    grain = paper_grain(w, h, gen, amp=2.4, scale=10)
    # wrap grain too
    base[..., :3] += grain[..., None]
    base[..., 3] = 255
    return from_arr(base)



def paint_dirt(gen: np.random.Generator, stone=False) -> Image.Image:
    w = h = 128
    if stone:
        base_c = (186, 178, 168)
        alt = [(168, 160, 152), (200, 194, 186), (176, 170, 164)]
    else:
        base_c = (196, 166, 124)
        alt = [(184, 150, 108), (210, 180, 136), (172, 140, 102)]
    base = np.zeros((h, w, 4), np.float32)
    base[..., 0], base[..., 1], base[..., 2], base[..., 3] = *base_c, 255
    for c in alt:
        for _ in range(8):
            stamp(base, float(gen.uniform(0, w)), float(gen.uniform(0, h)),
                  float(gen.uniform(12, 28)), float(gen.uniform(8, 20)), c, alpha=0.28, softness=1.7)
    grain = paper_grain(w, h, gen, amp=2.5, scale=8)
    base[..., :3] += grain[..., None]
    base[..., 3] = 255
    return from_arr(base)


def _fill_tapered_trunk(a: np.ndarray, cx: float, top: float, base_y: float, r_top: float, r_base: float, mid, dark, lite):
    h, w = a.shape[:2]
    y0, y1 = int(top), min(h, int(base_y) + 1)
    for y in range(max(0, y0), y1):
        t = 0.0 if base_y == top else (y - top) / (base_y - top)
        r = r_top * (1 - t) + r_base * t
        # slight left shade / right light
        for x in range(max(0, int(cx - r - 2)), min(w, int(cx + r + 3))):
            d = abs(x - cx) / max(1.0, r)
            if d > 1.15:
                continue
            edge = 1.0 if d < 0.85 else max(0.0, 1.0 - (d - 0.85) / 0.30)
            if edge <= 0:
                continue
            side = (x - cx) / max(1.0, r)
            if side < -0.15:
                col = dark
            elif side > 0.35:
                col = lite
            else:
                col = mid
            src = edge
            sl = a[y, x]
            oa = src + sl[3] / 255.0 * (1 - src)
            sl[:3] = sl[:3] * (1 - src) + np.array(col, np.float32) * src
            sl[3] = oa * 255.0
            a[y, x] = sl


def paint_tree(gen: np.random.Generator, kind="a") -> Image.Image:
    W, H = (512, 640) if kind == "a" else (512, 720)
    a = np.zeros((H, W, 4), np.float32)
    cx = W * 0.5
    trunk = (124, 86, 60)
    trunk_d = (94, 64, 46)
    trunk_l = (150, 108, 78)
    top = H * 0.50 if kind == "a" else H * 0.48
    base_y = H - 10
    r_top, r_base = (9, 16) if kind == "a" else (11, 18)
    _fill_tapered_trunk(a, cx, top, base_y, r_top, r_base, trunk, trunk_d, trunk_l)
    # root flare
    stamp(a, cx, base_y - 3, r_base + 6, 8, trunk_d, alpha=0.75, softness=1.0)
    if kind == "a":
        shadow, mid, lite = (74, 108, 66), (108, 142, 86), (150, 176, 108)
        clusters = [
            (cx, H * 0.32, 92, 72),
            (cx - 74, H * 0.38, 72, 58),
            (cx + 78, H * 0.38, 70, 56),
            (cx - 38, H * 0.24, 66, 54),
            (cx + 42, H * 0.23, 68, 54),
            (cx, H * 0.18, 60, 48),
            (cx - 22, H * 0.44, 52, 40),
            (cx + 30, H * 0.45, 50, 38),
        ]
        blush = (198, 132, 144)
    else:
        shadow, mid, lite = (58, 104, 74), (94, 146, 98), (144, 186, 122)
        clusters = [
            (cx, H * 0.30, 100, 78),
            (cx - 84, H * 0.36, 80, 62),
            (cx + 88, H * 0.35, 82, 64),
            (cx - 44, H * 0.20, 74, 58),
            (cx + 50, H * 0.19, 76, 58),
            (cx, H * 0.14, 66, 52),
            (cx - 30, H * 0.46, 58, 44),
            (cx + 38, H * 0.46, 60, 44),
            (cx - 94, H * 0.26, 52, 40),
            (cx + 100, H * 0.27, 50, 38),
        ]
        blush = (232, 176, 196)
    for i, (x, y, rx, ry) in enumerate(clusters):
        stamp(a, x + 5, y + 10, rx, ry, shadow, alpha=0.88, softness=0.95)
        stamp(a, x - rx * 0.10, y - ry * 0.12, rx * 0.82, ry * 0.80, mid, alpha=0.84, softness=1.0)
        stamp(a, x - rx * 0.26, y - ry * 0.28, rx * 0.42, ry * 0.38, lite, alpha=0.50, softness=1.1)
        if i in (3, 4, 5):
            for _ in range(2 if kind == "a" else 3):
                bx = x + float(gen.uniform(-rx * 0.35, rx * 0.35))
                by = y + float(gen.uniform(-ry * 0.35, ry * 0.25))
                stamp(a, bx, by, float(gen.uniform(3.2, 5.5)), float(gen.uniform(2.8, 5.0)), blush, alpha=0.40, softness=0.95)
    im = from_arr(a)
    dest = (256, 320) if kind == "a" else (256, 360)
    return im.resize(dest, Image.Resampling.LANCZOS)



def paint_bush(gen: np.random.Generator, kind="a") -> Image.Image:
    W, H = 320, 240
    a = np.zeros((H, W, 4), np.float32)
    if kind == "a":
        shadow, mid, lite = (82, 118, 72), (118, 152, 92), (156, 182, 116)
    else:
        shadow, mid, lite = (90, 114, 64), (128, 148, 86), (168, 178, 114)
    cx, cy = W / 2, H * 0.58
    blobs = [(0, 0, 90, 58), (-70, 10, 64, 46), (72, 12, 62, 44), (-20, -28, 56, 40), (28, -30, 54, 38)]
    for dx, dy, rx, ry in blobs:
        stamp(a, cx + dx, cy + dy + 8, rx, ry, shadow, alpha=0.85, softness=1.15)
        stamp(a, cx + dx - 8, cy + dy - 6, rx * 0.8, ry * 0.78, mid, alpha=0.8, softness=1.2)
        stamp(a, cx + dx - 16, cy + dy - 16, rx * 0.4, ry * 0.38, lite, alpha=0.5, softness=1.3)
    # a couple of tiny flowers
    flower_cols = [(214, 126, 132), (236, 196, 140), (186, 154, 200)]
    for _ in range(4):
        c = flower_cols[int(gen.integers(0, 3))]
        stamp(a, float(gen.uniform(W * 0.25, W * 0.75)), float(gen.uniform(H * 0.35, H * 0.65)),
              float(gen.uniform(4, 7)), float(gen.uniform(3.5, 6)), c, alpha=0.55, softness=1.0)
    im = from_arr(a)
    return im.resize((160, 120), Image.Resampling.LANCZOS)


def paint_hedge(gen: np.random.Generator) -> Image.Image:
    W, H = 384, 200
    a = np.zeros((H, W, 4), np.float32)
    shadow, mid, lite = (70, 108, 80), (102, 140, 104), (140, 176, 128)
    cy = H * 0.58
    for i, x in enumerate(np.linspace(40, W - 40, 7)):
        rx = 48 + (i % 3) * 4
        stamp(a, x, cy + 6, rx, 46, shadow, alpha=0.88, softness=1.1)
        stamp(a, x - 8, cy - 6, rx * 0.8, 36, mid, alpha=0.8, softness=1.2)
        stamp(a, x - 14, cy - 16, rx * 0.4, 20, lite, alpha=0.45, softness=1.25)
    im = from_arr(a)
    return im.resize((192, 100), Image.Resampling.LANCZOS)


def paint_flowers(gen: np.random.Generator, kind="a") -> Image.Image:
    W, H = 256, 160
    a = np.zeros((H, W, 4), np.float32)
    # foliage base
    for _ in range(8):
        stamp(a, float(gen.uniform(40, W - 40)), float(gen.uniform(70, 130)),
              float(gen.uniform(16, 28)), float(gen.uniform(10, 18)), (96, 132, 80), alpha=0.55, softness=1.2)
    cols = [(220, 120, 128), (240, 186, 150), (198, 140, 176)] if kind == "a" else [(232, 168, 96), (186, 150, 210), (240, 210, 150)]
    for _ in range(10):
        c = cols[int(gen.integers(0, 3))]
        x, y = float(gen.uniform(30, W - 30)), float(gen.uniform(40, 120))
        r = float(gen.uniform(5, 9))
        stamp(a, x, y, r, r * 0.85, c, alpha=0.7, softness=1.0)
        stamp(a, x - 1.5, y - 1.5, r * 0.4, r * 0.35, (255, 240, 220), alpha=0.35, softness=1.1)
    im = from_arr(a)
    return im.resize((128, 80), Image.Resampling.LANCZOS)


def paint_pot() -> Image.Image:
    W, H = 144, 192
    a = np.zeros((H, W, 4), np.float32)
    cx = W / 2
    # terracotta pot
    pot = (180, 112, 90)
    pot_d = (148, 88, 70)
    pot_l = (208, 140, 112)
    stamp(a, cx, 150, 28, 34, pot_d, alpha=0.95, softness=0.85)
    stamp(a, cx, 140, 30, 32, pot, alpha=0.9, softness=0.9)
    stamp(a, cx - 8, 132, 14, 16, pot_l, alpha=0.35, softness=1.1)
    stamp(a, cx, 112, 34, 10, pot_d, alpha=0.9, softness=0.9)  # rim
    stamp(a, cx, 108, 30, 7, pot_l, alpha=0.45, softness=1.0)
    # small plant
    stamp(a, cx, 78, 28, 32, (86, 128, 78), alpha=0.85, softness=1.15)
    stamp(a, cx - 16, 86, 18, 20, (74, 116, 70), alpha=0.7, softness=1.15)
    stamp(a, cx + 16, 88, 17, 18, (100, 142, 90), alpha=0.7, softness=1.15)
    stamp(a, cx - 6, 64, 14, 14, (136, 168, 108), alpha=0.5, softness=1.2)
    im = from_arr(a)
    return im.resize((72, 96), Image.Resampling.LANCZOS)


def paint_fence() -> Image.Image:
    W, H = 320, 160
    a = np.zeros((H, W, 4), np.float32)
    wood, wood_d, wood_l = (150, 108, 78), (118, 82, 58), (176, 132, 96)
    # two rails
    for y, ry in ((88, 9), (128, 9)):
        stamp(a, 160, y, 148, ry, wood, alpha=0.95, softness=0.7)
        stamp(a, 80, y - 2, 40, ry * 0.6, wood_l, alpha=0.25, softness=1.0)
    # posts
    for x in (30, 110, 190, 270):
        stamp(a, x, 100, 8, 50, wood_d, alpha=0.95, softness=0.7)
        stamp(a, x - 2, 70, 5, 20, wood_l, alpha=0.3, softness=1.0)
        stamp(a, x, 48, 10, 8, wood, alpha=0.95, softness=0.8)  # cap
    im = from_arr(a)
    return im.resize((160, 80), Image.Resampling.LANCZOS)


def paint_cloud(gen: np.random.Generator, kind="a") -> Image.Image:
    W, H = 512, 220
    a = np.zeros((H, W, 4), np.float32)
    col = (255, 248, 242) if kind == "a" else (255, 236, 228)
    sh = (226, 210, 214) if kind == "a" else (228, 196, 200)
    cx, cy = W * 0.5, H * 0.55
    if kind == "a":
        blobs = [(0, 0, 130, 50), (-90, 8, 80, 40), (95, 10, 84, 42), (-20, -22, 70, 36), (40, -18, 64, 32)]
    else:
        blobs = [(0, 4, 110, 44), (-100, 12, 90, 40), (100, 8, 86, 38), (0, -16, 74, 34)]
    for dx, dy, rx, ry in blobs:
        stamp(a, cx + dx, cy + dy + 6, rx, ry, sh, alpha=0.35, softness=1.4)
        stamp(a, cx + dx, cy + dy - 4, rx * 0.92, ry * 0.85, col, alpha=0.42, softness=1.45)
    im = from_arr(a).filter(ImageFilter.GaussianBlur(1.2))
    return im.resize((256, 110), Image.Resampling.LANCZOS)


def paint_moon() -> Image.Image:
    W = H = 160
    a = np.zeros((H, W, 4), np.float32)
    stamp(a, 80, 80, 48, 48, (255, 236, 196), alpha=0.95, softness=0.7)
    stamp(a, 68, 68, 22, 22, (255, 248, 230), alpha=0.45, softness=1.1)
    # a couple of very soft maria, not craters-noisy
    stamp(a, 92, 88, 10, 8, (230, 210, 170), alpha=0.25, softness=1.2)
    stamp(a, 74, 96, 7, 6, (230, 210, 170), alpha=0.2, softness=1.2)
    im = from_arr(a)
    return im.resize((80, 80), Image.Resampling.LANCZOS)


def paint_leaf() -> Image.Image:
    W = H = 48
    a = np.zeros((H, W, 4), np.float32)
    stamp(a, 24, 26, 12, 8, (126, 150, 86), alpha=0.9, softness=0.9)
    stamp(a, 20, 24, 6, 4, (166, 186, 116), alpha=0.45, softness=1.0)
    return from_arr(a).resize((24, 24), Image.Resampling.LANCZOS)


def paste(atlas: Image.Image, im: Image.Image, key: str) -> None:
    x, y, w, h = REGIONS[key]
    if im.size != (w, h):
        im = im.resize((w, h), Image.Resampling.LANCZOS)
    atlas.alpha_composite(im, (x, y))


def contact_sheet(atlas: Image.Image) -> Image.Image:
    sheet = Image.new("RGBA", (1100, 860), (40, 36, 42, 255))
    draw = ImageDraw.Draw(sheet)
    draw.text((16, 8), "AsaHome surround atlas (style B procedural)", fill=(240, 228, 220, 255))
    # paste atlas
    sheet.alpha_composite(atlas, (16, 32))
    # labels
    y = 32 + ATLAS[1] + 12
    for i, (k, (x, yy, w, h)) in enumerate(REGIONS.items()):
        draw.text((16 + (i % 4) * 260, y + (i // 4) * 18), k, fill=(220, 210, 200, 255))
    return sheet


def main() -> None:
    OUT.mkdir(parents=True, exist_ok=True)
    gen = rng(SEED)
    atlas = rgba(*ATLAS)
    paste(atlas, paint_grass(gen), "grass")
    paste(atlas, paint_dirt(gen, stone=False), "dirt")
    paste(atlas, paint_dirt(gen, stone=True), "stone")
    paste(atlas, paint_tree(gen, "a"), "tree_a")
    paste(atlas, paint_tree(gen, "b"), "tree_b")
    paste(atlas, paint_bush(gen, "a"), "bush_a")
    paste(atlas, paint_bush(gen, "b"), "bush_b")
    paste(atlas, paint_hedge(gen), "hedge")
    paste(atlas, paint_flowers(gen, "a"), "flowers_a")
    paste(atlas, paint_flowers(gen, "b"), "flowers_b")
    paste(atlas, paint_pot(), "pot")
    paste(atlas, paint_fence(), "fence")
    paste(atlas, paint_cloud(gen, "a"), "cloud_a")
    paste(atlas, paint_cloud(gen, "b"), "cloud_b")
    paste(atlas, paint_moon(), "moon")
    paste(atlas, paint_leaf(), "leaf")
    webp = OUT / "surround_atlas.webp"
    png = OUT / "surround_atlas.png"
    sheet = OUT / "surround_atlas_sheet.png"
    atlas.save(png)
    atlas.save(webp, "WEBP", lossless=True, quality=80, method=6)
    contact_sheet(atlas).save(sheet)
    digest = hashlib.md5(webp.read_bytes()).hexdigest()
    (OUT / "MD5SUMS.txt").write_text(f"{digest}  surround_atlas.webp\n")
    print(f"wrote {webp} {webp.stat().st_size} bytes md5={digest}")
    print(f"wrote {png} and {sheet}")


if __name__ == "__main__":
    main()
