#!/usr/bin/env python3
"""Paint the AsaHome outdoor surround atlas (style-B, crisp, furniture-adjacent).

Project-owned procedural painting (PIL). Deterministic (fixed seed). Aims for the
approved furniture look: light from top-left, soft painted shading, visible leaf
clusters, a thin dark-warm outline, no Gaussian-blur "out of focus" masses.
Writes asahome/assets/surround/surround_atlas.webp.
"""
from __future__ import annotations

import hashlib
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "asahome" / "assets" / "surround"
SEED = 21_25_08

# Packed into one atlas. Keep in sync with room_garden.gd / room_sky.gd.
REGIONS = {
    "tree_a": (0, 0, 300, 400),
    "tree_b": (300, 0, 300, 420),
    "grass": (600, 0, 256, 256),
    "dirt": (856, 0, 128, 128),
    "soil": (856, 128, 128, 128),
    "bush_a": (600, 256, 200, 150),
    "bush_b": (800, 256, 200, 164),
    "fence_se": (0, 420, 200, 110),
    "fence_sw": (200, 420, 200, 110),
    "hedge": (400, 420, 240, 120),
    "flowers_a": (640, 420, 160, 110),
    "flowers_b": (800, 420, 160, 110),
    "pot": (912, 530, 112, 150),
    "cloud_a": (0, 540, 340, 160),
    "cloud_b": (340, 540, 320, 150),
    "moon": (660, 540, 80, 80),
    "leaf": (740, 540, 32, 32),
    "stone_a": (0, 710, 96, 58),
    "stone_b": (96, 710, 88, 54),
    "stone_c": (184, 710, 80, 50),
    "pebble": (264, 710, 44, 32),
}

ATLAS = (1024, 780)

# Furniture-adjacent palette. Light comes from the top-left.
OUTLINE = (58, 42, 32)
WOOD = (132, 90, 62)
WOOD_L = (168, 122, 84)
WOOD_D = (92, 60, 40)
LEAF_M = (92, 130, 62)
LEAF_L = (148, 176, 92)
LEAF_D = (50, 78, 38)
LEAF_VEIN = (62, 92, 46)
GRASS_M = (130, 148, 86)
GRASS_L = (164, 180, 112)
GRASS_D = (96, 116, 68)
SOIL = (150, 112, 78)
SOIL_L = (176, 136, 96)
SOIL_D = (112, 80, 54)
STONE_M = (176, 168, 156)
STONE_L = (206, 200, 190)
STONE_D = (132, 124, 114)


def rng(seed: int) -> np.random.Generator:
    return np.random.default_rng(seed)


def rgba(w: int, h: int) -> np.ndarray:
    return np.zeros((h, w, 4), np.float32)


def from_arr(a: np.ndarray) -> Image.Image:
    a = np.nan_to_num(a, nan=0.0, posinf=255.0, neginf=0.0)
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")


def blend_px(sl, src, col):
    src = np.clip(np.asarray(src, dtype=np.float32), 0, 1)
    if src.ndim == 2:
        src = src[..., None]
    col = np.asarray(col, dtype=np.float32)
    out_a = src + sl[..., 3:4] / 255.0 * (1.0 - src)
    rgb = sl[..., :3] * (1.0 - src) + col * src
    sl[..., :3] = rgb
    sl[..., 3] = np.clip(out_a[..., 0] * 255.0, 0, 255)


def blend_rgb(sl, src, rgb):
    """Per-pixel RGB (h,w,3) with coverage src (h,w)."""
    src = np.clip(np.asarray(src, dtype=np.float32), 0, 1)[..., None]
    rgb = np.asarray(rgb, dtype=np.float32)
    out_a = src + sl[..., 3:4] / 255.0 * (1.0 - src)
    sl[..., :3] = sl[..., :3] * (1.0 - src) + rgb * src
    sl[..., 3] = np.clip(out_a[..., 0] * 255.0, 0, 255)


def stamp(canvas, cx, cy, rx, ry, color, alpha=1.0, softness=0.4):
    """softness is the edge width in radii. 0.35–0.45 reads painted, not out of focus."""
    h, w = canvas.shape[:2]
    col = np.array(color[:3], dtype=np.float32)
    a0 = (color[3] / 255.0 if len(color) > 3 else 1.0) * alpha
    rx, ry = max(1.0, float(rx)), max(1.0, float(ry))
    pad = 1.2
    x0, x1 = max(0, int(cx - rx * pad)), min(w, int(cx + rx * pad) + 1)
    y0, y1 = max(0, int(cy - ry * pad)), min(h, int(cy + ry * pad) + 1)
    if x1 <= x0 or y1 <= y0:
        return
    ys, xs = np.ogrid[y0:y1, x0:x1]
    d = np.sqrt(np.clip(((xs - cx) / rx) ** 2 + ((ys - cy) / ry) ** 2, 0, 16))
    inner, outer = max(0.0, 1.0 - softness), 1.0
    fall = np.clip((outer - d) / max(1e-4, (outer - inner)), 0, 1)
    fall = fall * fall * (3 - 2 * fall)
    blend_px(canvas[y0:y1, x0:x1], fall * a0, col)


def stamp_wrap(canvas, cx, cy, rx, ry, color, alpha=1.0, softness=0.45):
    h, w = canvas.shape[:2]
    for ox in (-w, 0, w):
        for oy in (-h, 0, h):
            stamp(canvas, cx + ox, cy + oy, rx, ry, color, alpha=alpha, softness=softness)


def apply_outline(a: np.ndarray, color=OUTLINE, width=2, ink_rim=True) -> None:
    alpha = Image.fromarray(np.clip(np.nan_to_num(a[:, :, 3]), 0, 255).astype(np.uint8), "L")
    dil = alpha
    for _ in range(max(1, width)):
        dil = dil.filter(ImageFilter.MaxFilter(3))
    ring = np.clip(np.array(dil, dtype=np.float32) - np.array(alpha, dtype=np.float32), 0, 255)
    ink = ring
    if ink_rim:
        erode = alpha.filter(ImageFilter.MinFilter(3))
        rim = np.clip(np.array(alpha, dtype=np.float32) - np.array(erode, dtype=np.float32), 0, 255)
        ink = np.maximum(ring, rim * 0.55)
    # only draw into the new ring + a thin outer rim; keep interiors painted
    src = (ink / 255.0) * np.clip(1.2 - a[:, :, 3] / 255.0 * 0.55, 0, 1)
    blend_px(a, src, color)



def harden_alpha(a: np.ndarray, lo=0.28, hi=0.62) -> None:
    """Cut the faint airbrush halo so edges read like painted furniture, not a blur."""
    al = a[:, :, 3] / 255.0
    a[:, :, 3] = np.clip((al - lo) / max(1e-4, (hi - lo)), 0, 1) * 255.0


def raster_leaf(a, cx, cy, length, width, angle, mid=LEAF_M, lite=LEAF_L, dark=LEAF_D):
    """A single pointed leaf, light from top-left, thin midrib."""
    h, w = a.shape[:2]
    length, width = max(4.0, float(length)), max(2.5, float(width))
    along_x, along_y = math.sin(angle), -math.cos(angle)
    perp_x, perp_y = math.cos(angle), math.sin(angle)
    rad = max(length, width) * 0.75
    x0, x1 = max(0, int(cx - rad)), min(w, int(cx + rad) + 1)
    y0, y1 = max(0, int(cy - rad)), min(h, int(cy + rad) + 1)
    if x1 <= x0 or y1 <= y0:
        return
    ys, xs = np.ogrid[y0:y1, x0:x1]
    dx, dy = xs.astype(np.float32) - cx, ys.astype(np.float32) - cy
    u = dx * along_x + dy * along_y  # -len/2 base .. +len/2 tip
    v = dx * perp_x + dy * perp_y
    half_l = length * 0.5
    t = (u + half_l) / length
    sine = np.maximum(np.sin(np.clip(t, 0, 1) * math.pi), 0.0)
    half_w = width * 0.5 * (sine ** 0.85)
    half_w = np.where(t < 0.08, width * 0.16, half_w)
    dist = np.abs(v) - half_w
    cover = np.clip(1.0 - dist, 0, 1)
    cover *= np.clip((t + 0.04) * 14, 0, 1) * np.clip((1.06 - t) * 14, 0, 1)
    # top-left lighting
    shade = np.clip(0.5 - 0.45 * (dx / length) - 0.40 * (dy / length), 0, 1)
    col = (
        np.array(dark, np.float32) * np.clip(1 - shade * 2, 0, 1)[..., None]
        + np.array(mid, np.float32) * (1 - np.abs(shade - 0.5) * 2).clip(0, 1)[..., None]
        + np.array(lite, np.float32) * np.clip(shade * 2 - 1, 0, 1)[..., None]
    )
    rib = (np.abs(v) < 0.65 + 0.35 * (1 - t)) & (t > 0.12) & (t < 0.88)
    col = np.where(rib[..., None], np.array(LEAF_VEIN, np.float32), col)
    cover = np.nan_to_num(cover, nan=0.0)
    col = np.nan_to_num(col, nan=0.0)
    blend_rgb(a[y0:y1, x0:x1], cover, col)


def cluster(a, cx, cy, n, scale, gen, back=False):
    mid, lite, dark = (LEAF_M, LEAF_L, LEAF_D)
    if back:
        mid, lite, dark = (64, 96, 48), (108, 138, 78), (40, 64, 32)
    for _i in range(n):
        ang = float(gen.uniform(-math.pi, math.pi))
        spread = float(gen.uniform(0.15, 0.95))
        ox = math.sin(ang) * scale * spread
        oy = -abs(math.cos(ang)) * scale * spread * 0.75 + float(gen.uniform(-0.15, 0.35)) * scale
        length = scale * float(gen.uniform(0.55, 0.95))
        width = length * float(gen.uniform(0.40, 0.58))
        raster_leaf(a, cx + ox, cy + oy, length, width, ang, mid, lite, dark)


def canopy_mass(a, cx, cy, rx, ry, lobes):
    """Filled irregular mound. Highlights are a single UL wash — not per-lobe circles
    (those read as a plastic balloon)."""
    stamp(a, cx + rx * 0.08, cy + ry * 0.14, rx * 1.02, ry * 0.98, LEAF_D, alpha=0.97, softness=0.12)
    for dx, dy, sx, sy in lobes:
        stamp(a, cx + dx * rx, cy + dy * ry, rx * sx, ry * sy, LEAF_M, alpha=0.97, softness=0.12)
    # subtle directional shade, one wash each
    stamp(a, cx - rx * 0.22, cy - ry * 0.28, rx * 0.48, ry * 0.40, LEAF_L, alpha=0.28, softness=0.22)
    stamp(a, cx + rx * 0.22, cy + ry * 0.28, rx * 0.42, ry * 0.36, LEAF_D, alpha=0.28, softness=0.22)


def paint_trunk(a, cx, top, base, r_top, r_base):
    h, w = a.shape[:2]
    top, base = int(top), int(base)
    for y in range(max(0, top), min(h, base)):
        t = (y - top) / max(1, base - top)
        r = r_top + (r_base - r_top) * t
        x0, x1 = max(0, int(cx - r - 3)), min(w, int(cx + r + 4))
        xs = np.arange(x0, x1, dtype=np.float32)
        d = (xs - cx) / max(1.0, r)
        edge = np.clip(1.0 - (np.abs(d) - 0.88) / 0.16, 0, 1)
        col = np.where(
            d[:, None] < -0.2,
            np.array(WOOD_L, np.float32),
            np.where(d[:, None] > 0.35, np.array(WOOD_D, np.float32), np.array(WOOD, np.float32)),
        )
        if int(y / 8) % 5 == 0:
            col = col * 0.92
        blend_rgb(a[y, x0:x1], edge, col)
    stamp(a, cx, base - 4, r_base + 6, 8, WOOD_D, alpha=0.9, softness=0.45)
    stamp(a, cx - r_base * 0.4, base - 2, r_base * 0.55, 6, WOOD, alpha=0.75, softness=0.45)
    stamp(a, cx + r_base * 0.35, base - 2, r_base * 0.45, 5, WOOD_D, alpha=0.7, softness=0.45)


def paint_tree(gen, kind="a") -> Image.Image:
    W, H = (900, 1200) if kind == "a" else (900, 1260)
    a = rgba(W, H)
    cx = W * 0.52
    # Short thick trunk tucked under a large, low canopy (~22-26% visible trunk).
    base_y = H - 22
    trunk_top = H * 0.70
    r_top, r_base = (36, 58) if kind == "a" else (40, 66)
    paint_trunk(a, cx, trunk_top, base_y, r_top, r_base)
    if kind == "a":
        cx_c, cy_c, rx, ry = cx - 4, H * 0.48, 290, 360
        lobes = [
            (0.00, 0.00, 0.92, 0.88),
            (-0.50, 0.06, 0.62, 0.58),
            (0.52, 0.08, 0.60, 0.56),
            (-0.22, -0.42, 0.58, 0.48),
            (0.26, -0.40, 0.55, 0.46),
            (0.00, 0.46, 0.72, 0.42),
            (-0.62, 0.22, 0.42, 0.40),
            (0.64, 0.24, 0.42, 0.40),
            (-0.38, 0.32, 0.48, 0.36),
            (0.40, 0.34, 0.48, 0.36),
            (-0.12, -0.58, 0.42, 0.36),
            (0.18, -0.56, 0.40, 0.34),
        ]
    else:
        cx_c, cy_c, rx, ry = cx - 2, H * 0.46, 330, 380
        lobes = [
            (0.00, 0.00, 0.92, 0.86),
            (-0.54, 0.04, 0.64, 0.58),
            (0.56, 0.06, 0.62, 0.56),
            (-0.24, -0.44, 0.58, 0.48),
            (0.28, -0.42, 0.56, 0.46),
            (0.00, 0.48, 0.76, 0.44),
            (-0.70, 0.18, 0.44, 0.40),
            (0.72, 0.20, 0.44, 0.40),
            (-0.40, 0.32, 0.50, 0.36),
            (0.42, 0.34, 0.50, 0.36),
            (-0.10, -0.60, 0.44, 0.36),
            (0.20, -0.58, 0.42, 0.34),
            (0.08, -0.20, 0.50, 0.46),
        ]
    canopy_mass(a, cx_c, cy_c, rx, ry, lobes)
    # small tight clumps that break the balloon silhouette
    for i in range(14 if kind == "a" else 16):
        ang = -0.4 + i * (2.2 * math.pi / 15)
        spread = 0.80 + 0.10 * math.sin(i * 2.3 + 0.4)
        px = cx_c + math.cos(ang) * rx * spread
        py = cy_c + math.sin(ang) * ry * spread * 0.92
        stamp(a, px, py, 42, 34, LEAF_M, alpha=0.96, softness=0.12)
        cluster(a, px, py, 7, 40, gen, back=py < cy_c - 10)
    # leaves sit on the mass — especially around the silhouette, none floating off it
    for i in range(16 if kind == "a" else 18):
        ang = -math.pi * 0.15 + i * (1.3 * math.pi / 15)
        spread = 0.72 + 0.12 * math.sin(i * 1.7)
        px = cx_c + math.cos(ang) * rx * spread
        py = cy_c + math.sin(ang) * ry * spread * 0.9
        cluster(a, px, py, 8, 46, gen, back=py < cy_c - 20)
    for _ in range(30 if kind == "a" else 36):
        px = cx_c + float(gen.uniform(-rx * 0.7, rx * 0.7))
        py = cy_c + float(gen.uniform(-ry * 0.65, ry * 0.5))
        cluster(a, px, py, 5, float(gen.uniform(34, 50)), gen, back=py < cy_c - 10)
    blush = (214, 130, 140) if kind == "a" else (232, 176, 196)
    for _ in range(6 if kind == "a" else 9):
        stamp(
            a,
            cx_c + float(gen.uniform(-rx * 0.45, rx * 0.2)),
            cy_c + float(gen.uniform(-ry * 0.45, 0)),
            float(gen.uniform(3.0, 5.0)),
            float(gen.uniform(2.6, 4.4)),
            blush,
            alpha=0.8,
            softness=0.28,
        )
    harden_alpha(a, lo=0.30, hi=0.64)
    apply_outline(a, OUTLINE, width=3)
    dest = (300, 400) if kind == "a" else (300, 420)
    return from_arr(a).resize(dest, Image.Resampling.LANCZOS)


def paint_bush(gen, kind="a") -> Image.Image:
    W, H = 500, 375
    a = rgba(W, H)
    cx, cy, rx, ry = W * 0.5, H * 0.58, 170, 110
    lobes = [
        (0.00, 0.00, 1.00, 0.95),
        (-0.55, 0.08, 0.62, 0.70),
        (0.55, 0.10, 0.60, 0.68),
        (-0.15, -0.35, 0.58, 0.62),
        (0.22, -0.32, 0.55, 0.58),
        (0.00, 0.35, 0.80, 0.55),
    ]
    canopy_mass(a, cx, cy, rx, ry, lobes)
    for i in range(10):
        ang = i * (2 * math.pi / 10)
        px = cx + math.cos(ang) * rx * 0.72
        py = cy + math.sin(ang) * ry * 0.72
        stamp(a, px, py, 32, 24, LEAF_M, alpha=0.95, softness=0.12)
        cluster(a, px, py, 6, 34, gen, back=py < cy - 8)
    for dx, dy, n, sc in [
        (-90, 0, 8, 40), (90, 4, 8, 40), (0, -36, 8, 44),
        (-40, -12, 7, 38), (48, -8, 7, 38), (0, 20, 8, 40),
        (-70, 18, 6, 34), (75, 20, 6, 34),
    ]:
        cluster(a, cx + dx, cy + dy, n, sc, gen, back=dy < -10)
    cols = (
        [(214, 120, 126), (236, 196, 140), (186, 150, 198)]
        if kind == "a"
        else [(232, 168, 96), (186, 150, 210), (240, 214, 150)]
    )
    for _ in range(7):
        c = cols[int(gen.integers(0, 3))]
        _flower(a, cx + float(gen.uniform(-90, 90)), cy + float(gen.uniform(-36, 28)), float(gen.uniform(6.0, 9.0)), c)
    harden_alpha(a, lo=0.30, hi=0.64)
    apply_outline(a, OUTLINE, width=2)
    return from_arr(a).resize((200, 150) if kind == "a" else (200, 164), Image.Resampling.LANCZOS)


def _flower(a, cx, cy, r, col):
    for k in range(5):
        ang = k * (2 * math.pi / 5) - 0.3
        stamp(
            a,
            cx + math.sin(ang) * r * 0.55,
            cy - math.cos(ang) * r * 0.55,
            r * 0.42,
            r * 0.36,
            col,
            alpha=0.92,
            softness=0.38,
        )
    stamp(a, cx, cy, r * 0.28, r * 0.28, (240, 214, 110), alpha=0.95, softness=0.35)


def paint_hedge(gen) -> Image.Image:
    W, H = 600, 300
    a = rgba(W, H)
    cy = H * 0.62
    for i, x in enumerate(np.linspace(70, W - 70, 7)):
        wob = (i % 2) * 8
        canopy_mass(
            a,
            float(x),
            cy + wob,
            70,
            55,
            [(0, 0, 1, 0.95), (-0.4, 0.1, 0.6, 0.7), (0.4, 0.1, 0.6, 0.7), (0, -0.35, 0.55, 0.6)],
        )
        cluster(a, float(x), cy + wob - 8, 7, 32, gen, back=False)
    harden_alpha(a, lo=0.30, hi=0.64)
    apply_outline(a, OUTLINE, width=2)
    return from_arr(a).resize((240, 120), Image.Resampling.LANCZOS)


def paint_flowers(gen, kind="a") -> Image.Image:
    W, H = 400, 275
    a = rgba(W, H)
    for i in range(4):
        canopy_mass(
            a,
            90 + i * 70 + float(gen.uniform(-8, 8)),
            160 + (i % 2) * 12,
            48,
            36,
            [(0, 0, 1, 0.95), (-0.4, 0.15, 0.6, 0.7), (0.4, 0.1, 0.55, 0.65)],
        )
        cluster(a, 90 + i * 70, 155, 5, 22, gen, back=False)
    cols = (
        [(214, 120, 126), (236, 196, 140), (186, 150, 198)]
        if kind == "a"
        else [(232, 168, 96), (186, 150, 210), (240, 214, 150)]
    )
    for _ in range(10):
        _flower(
            a,
            float(gen.uniform(60, W - 60)),
            float(gen.uniform(100, 195)),
            float(gen.uniform(7.0, 10.0)),
            cols[int(gen.integers(0, 3))],
        )
    harden_alpha(a, lo=0.30, hi=0.64)
    apply_outline(a, OUTLINE, width=2)
    return from_arr(a).resize((160, 110), Image.Resampling.LANCZOS)


def paint_pot() -> Image.Image:
    W, H = 280, 375
    a = rgba(W, H)
    cx = W / 2
    # stems
    for sx, ang in ((-6, 0.08), (4, -0.12), (0, 0.02)):
        _wood_thin(a, cx + sx, 175, 95, ang)
    # leaves, furniture-like, overlapping the rim
    for ang, sc, ox, oy in (
        (-0.95, 52, -22, 108),
        (-0.60, 58, -14, 88),
        (-0.25, 62, -4, 78),
        (0.10, 64, 8, 74),
        (0.45, 58, 20, 86),
        (0.80, 52, 28, 104),
        (1.10, 44, 30, 122),
        (-1.20, 44, -30, 124),
        (-0.40, 46, -18, 118),
        (0.30, 46, 16, 116),
        (0.00, 50, 2, 96),
        (-0.75, 40, -26, 136),
        (0.70, 40, 24, 136),
        (0.15, 36, -6, 128),
    ):
        raster_leaf(a, cx + ox, oy, sc, sc * 0.50, ang)
    pot, pot_l, pot_d = (196, 118, 86), (224, 150, 112), (150, 84, 60)
    for y in range(175, 340):
        t = (y - 175) / 165
        r = 58 - 8 * t + 6 * math.sin(t * math.pi)
        x0, x1 = int(cx - r - 3), int(cx + r + 4)
        xs = np.arange(x0, x1, dtype=np.float32)
        d = (xs - cx) / r
        edge = np.clip(1.0 - (np.abs(d) - 0.9) / 0.14, 0, 1)
        col = np.where(
            d[:, None] < -0.25,
            np.array(pot_l, np.float32),
            np.where(d[:, None] > 0.4, np.array(pot_d, np.float32), np.array(pot, np.float32)),
        )
        blend_rgb(a[y, x0:x1], edge, col)
    stamp(a, cx, 178, 66, 16, pot_d, alpha=1.0, softness=0.35)
    stamp(a, cx, 172, 64, 14, pot, alpha=1.0, softness=0.35)
    stamp(a, cx - 16, 168, 28, 8, pot_l, alpha=0.55, softness=0.4)
    stamp(a, cx, 172, 50, 10, (48, 32, 22), alpha=1.0, softness=0.35)
    stamp(a, cx, 174, 48, 9, (62, 42, 28), alpha=1.0, softness=0.35)
    # a couple of leaves drooping over the rim, drawn after so they sit on top
    raster_leaf(a, cx - 22, 168, 28, 14, -1.15)
    raster_leaf(a, cx + 20, 170, 26, 13, 1.15)
    apply_outline(a, OUTLINE, width=2)
    return from_arr(a).resize((112, 150), Image.Resampling.LANCZOS)


def _wood_thin(a, x, y_bot, length, ang):
    for i in range(int(length)):
        t = i / max(1, length)
        px = x + math.sin(ang) * i * 0.15
        py = y_bot - i
        stamp(a, px, py, 2.4 - t * 0.6, 2.0, WOOD if t < 0.85 else WOOD_D, alpha=0.9, softness=0.4)


def _wood_post(a, x, y0, y1, r=7):
    h, w = a.shape[:2]
    for y in range(int(y0), int(y1)):
        if y < 0 or y >= h:
            continue
        x0, x1 = max(0, int(x - r - 2)), min(w, int(x + r + 3))
        xs = np.arange(x0, x1, dtype=np.float32)
        d = (xs - x) / r
        edge = np.clip(1.0 - (np.abs(d) - 0.85) / 0.22, 0, 1)
        col = np.where(
            d[:, None] < -0.2,
            np.array(WOOD_L, np.float32),
            np.where(d[:, None] > 0.35, np.array(WOOD_D, np.float32), np.array(WOOD, np.float32)),
        )
        blend_rgb(a[y, x0:x1], edge, col)
    stamp(a, x, y0 + 2, r + 1, 4, WOOD, alpha=1.0, softness=0.35)


def _wood_rail(a, x0, y0, x1, y1, thick=6):
    steps = int(max(abs(x1 - x0), abs(y1 - y0)) + 2)
    for i in range(steps + 1):
        t = i / max(1, steps)
        x = x0 + (x1 - x0) * t
        y = y0 + (y1 - y0) * t
        stamp(a, x, y, thick, thick * 0.65, WOOD, alpha=1.0, softness=0.35)
        stamp(a, x - 1.2, y - 0.8, thick * 0.5, thick * 0.4, WOOD_L, alpha=0.4, softness=0.4)


def paint_fence(kind="se") -> Image.Image:
    W, H = 500, 275
    a = rgba(W, H)
    # Keep posts inside the canvas (previous pass clipped the last post).
    if kind == "se":
        posts = [(70, 48, 178), (190, 78, 208), (310, 108, 238), (430, 138, 268)]
    else:
        posts = [(430, 48, 178), (310, 78, 208), (190, 108, 238), (70, 138, 268)]
    for rail_off in (0.40, 0.68):
        for i in range(len(posts) - 1):
            x0, t0, b0 = posts[i]
            x1, t1, b1 = posts[i + 1]
            _wood_rail(a, x0, t0 + (b0 - t0) * rail_off, x1, t1 + (b1 - t1) * rail_off, thick=6)
    for x, top, bot in posts:
        _wood_post(a, x, top, bot, r=7)
    apply_outline(a, OUTLINE, width=2)
    return from_arr(a).resize((200, 110), Image.Resampling.LANCZOS)


def paint_stone(w=96, h=58, seed=0) -> Image.Image:
    W, H = w * 3, h * 3
    a = rgba(W, H)
    cx, cy = W / 2, H / 2 + 4
    rw, rh = W * 0.42, H * 0.36
    ys, xs = np.ogrid[0:H, 0:W]
    dx, dy = (xs - cx) / rw, (ys - cy) / rh
    m = np.abs(dx) + np.abs(dy)
    cover = np.clip(1.0 - (m - 0.92) / 0.20, 0, 1)
    shade = np.clip(0.5 - 0.45 * dx - 0.55 * dy, 0, 1)
    col = (
        np.array(STONE_D, np.float32) * np.clip(1 - shade * 2, 0, 1)[..., None]
        + np.array(STONE_M, np.float32) * (1 - np.abs(shade - 0.5) * 2).clip(0, 1)[..., None]
        + np.array(STONE_L, np.float32) * np.clip(shade * 2 - 1, 0, 1)[..., None]
    )
    blend_rgb(a, cover, col)
    g = rng(SEED + 40 + seed)
    for _ in range(4):
        stamp(
            a,
            float(g.uniform(W * 0.3, W * 0.7)),
            float(g.uniform(H * 0.35, H * 0.65)),
            float(g.uniform(3, 7)),
            float(g.uniform(2, 4)),
            (140, 150, 100),
            alpha=0.22,
            softness=0.45,
        )
    apply_outline(a, (70, 60, 52), width=2)
    return from_arr(a).resize((w, h), Image.Resampling.LANCZOS)


def paint_pebble() -> Image.Image:
    a = rgba(120, 90)
    stamp(a, 60, 48, 28, 16, STONE_M, alpha=1, softness=0.35)
    stamp(a, 50, 44, 12, 8, STONE_L, alpha=0.5, softness=0.4)
    stamp(a, 72, 54, 10, 6, STONE_D, alpha=0.4, softness=0.4)
    apply_outline(a, (70, 60, 52), width=2)
    return from_arr(a).resize((44, 32), Image.Resampling.LANCZOS)


def paint_grass(gen) -> Image.Image:
    w = h = 256
    a = rgba(w, h)
    a[..., 0], a[..., 1], a[..., 2], a[..., 3] = *GRASS_M, 255
    patches = [
        (50, 40, 70, 50, GRASS_L, 0.42),
        (180, 60, 60, 45, GRASS_D, 0.36),
        (90, 170, 80, 55, GRASS_L, 0.34),
        (200, 190, 55, 40, GRASS_D, 0.32),
        (30, 200, 50, 40, GRASS_L, 0.26),
        (140, 100, 70, 50, (148, 164, 96), 0.24),
    ]
    for x, y, rx, ry, c, al in patches:
        stamp_wrap(a, x, y, rx, ry, c, alpha=al, softness=0.55)
    for _ in range(90):
        x, y = float(gen.uniform(0, w)), float(gen.uniform(0, h))
        col = GRASS_D if gen.random() < 0.45 else GRASS_L
        for k in range(3):
            stamp_wrap(a, x + k * 1.1 - 1.1, y - k * 1.5, 1.0, 3.0, col, alpha=0.38, softness=0.4)
    fcols = [(214, 126, 132), (236, 200, 150), (200, 160, 200)]
    for _ in range(14):
        x, y = float(gen.uniform(0, w)), float(gen.uniform(0, h))
        c = fcols[int(gen.integers(0, 3))]
        stamp_wrap(a, x, y, 2.0, 2.0, c, alpha=0.8, softness=0.35)
        stamp_wrap(a, x, y, 0.8, 0.8, (240, 214, 110), alpha=0.85, softness=0.35)
    a[..., 3] = 255
    return from_arr(a)


def paint_dirt(gen, soil=False) -> Image.Image:
    w = h = 128
    a = rgba(w, h)
    mid, lite, dark = (SOIL, SOIL_L, SOIL_D) if soil else ((186, 152, 112), (210, 178, 136), (150, 114, 80))
    a[..., 0], a[..., 1], a[..., 2], a[..., 3] = *mid, 255
    for _ in range(16):
        c = lite if gen.random() < 0.5 else dark
        stamp_wrap(
            a,
            float(gen.uniform(0, w)),
            float(gen.uniform(0, h)),
            float(gen.uniform(10, 24)),
            float(gen.uniform(7, 16)),
            c,
            alpha=0.28,
            softness=0.55,
        )
    a[..., 3] = 255
    return from_arr(a)


def paint_cloud(kind="a") -> Image.Image:
    W, H = (850, 400) if kind == "a" else (800, 375)
    a = rgba(W, H)
    cx, cy = W * 0.5, H * 0.58
    if kind == "a":
        puffs = [(0, 0, 145, 68), (-128, 14, 105, 54), (136, 16, 110, 56),
                 (-42, -34, 86, 48), (52, -30, 84, 46), (16, 26, 76, 38)]
    else:
        puffs = [(0, 6, 125, 58), (-136, 18, 114, 54), (130, 14, 104, 50),
                 (0, -26, 90, 46), (-58, 6, 76, 40)]
    body, lite, shade = (255, 250, 244), (255, 255, 255), (214, 196, 190)
    # tighter edges so lobes stay readable after downsample
    for dx, dy, rx, ry in puffs:
        stamp(a, cx + dx + 5, cy + dy + 8, rx * 0.98, ry * 0.95, shade, alpha=0.85, softness=0.14)
        stamp(a, cx + dx, cy + dy, rx * 0.94, ry * 0.90, body, alpha=0.98, softness=0.12)
        stamp(a, cx + dx - rx * 0.22, cy + dy - ry * 0.32, rx * 0.40, ry * 0.34, lite, alpha=0.75, softness=0.16)
    harden_alpha(a, lo=0.22, hi=0.55)
    apply_outline(a, (186, 168, 160), width=2, ink_rim=False)
    dest = (340, 160) if kind == "a" else (320, 150)
    return from_arr(a).resize(dest, Image.Resampling.LANCZOS)


def paint_moon() -> Image.Image:
    a = rgba(200, 200)
    stamp(a, 100, 100, 62, 62, (255, 236, 196), alpha=1.0, softness=0.28)
    stamp(a, 84, 84, 28, 28, (255, 248, 230), alpha=0.5, softness=0.4)
    stamp(a, 118, 112, 14, 11, (230, 210, 170), alpha=0.3, softness=0.4)
    apply_outline(a, (200, 170, 130), width=2, ink_rim=False)
    return from_arr(a).resize((80, 80), Image.Resampling.LANCZOS)


def paint_leaf_sprite() -> Image.Image:
    a = rgba(96, 96)
    raster_leaf(a, 48, 50, 42, 20, 0.6)
    apply_outline(a, OUTLINE, width=2)
    return from_arr(a).resize((32, 32), Image.Resampling.LANCZOS)


def _assert_pack():
    used = np.zeros(ATLAS[::-1], dtype=np.int32)
    for k, (x, y, w, h) in REGIONS.items():
        if x + w > ATLAS[0] or y + h > ATLAS[1] or x < 0 or y < 0:
            raise SystemExit(f"{k} out of atlas: {(x, y, w, h)}")
        sl = used[y:y + h, x:x + w]
        if sl.any():
            raise SystemExit(f"{k} overlaps another region")
        sl[:, :] = 1


def paste(atlas: Image.Image, im: Image.Image, key: str) -> None:
    x, y, w, h = REGIONS[key]
    if im.size != (w, h):
        im = im.resize((w, h), Image.Resampling.LANCZOS)
    atlas.alpha_composite(im, (x, y))


def main() -> None:
    _assert_pack()
    OUT.mkdir(parents=True, exist_ok=True)
    gen = rng(SEED)
    atlas = Image.new("RGBA", ATLAS, (0, 0, 0, 0))
    paste(atlas, paint_tree(gen, "a"), "tree_a")
    paste(atlas, paint_tree(gen, "b"), "tree_b")
    paste(atlas, paint_grass(gen), "grass")
    paste(atlas, paint_dirt(gen, soil=False), "dirt")
    paste(atlas, paint_dirt(gen, soil=True), "soil")
    paste(atlas, paint_bush(gen, "a"), "bush_a")
    paste(atlas, paint_bush(gen, "b"), "bush_b")
    paste(atlas, paint_fence("se"), "fence_se")
    paste(atlas, paint_fence("sw"), "fence_sw")
    paste(atlas, paint_hedge(gen), "hedge")
    paste(atlas, paint_flowers(gen, "a"), "flowers_a")
    paste(atlas, paint_flowers(gen, "b"), "flowers_b")
    paste(atlas, paint_pot(), "pot")
    paste(atlas, paint_cloud("a"), "cloud_a")
    paste(atlas, paint_cloud("b"), "cloud_b")
    paste(atlas, paint_moon(), "moon")
    paste(atlas, paint_leaf_sprite(), "leaf")
    paste(atlas, paint_stone(96, 58, 1), "stone_a")
    paste(atlas, paint_stone(88, 54, 2), "stone_b")
    paste(atlas, paint_stone(80, 50, 3), "stone_c")
    paste(atlas, paint_pebble(), "pebble")
    webp = OUT / "surround_atlas.webp"
    png = OUT / "surround_atlas.png"
    atlas.save(png)
    atlas.save(webp, "WEBP", lossless=True, quality=80, method=6)
    digest = hashlib.md5(webp.read_bytes()).hexdigest()
    (OUT / "MD5SUMS.txt").write_text(f"{digest}  surround_atlas.webp\n")
    sheet = Image.new("RGBA", (ATLAS[0] + 16, ATLAS[1] + 40), (36, 32, 36, 255))
    sheet.alpha_composite(atlas, (8, 28))
    ImageDraw.Draw(sheet).text((8, 6), "surround atlas v2 (crisp / furniture-adjacent)", fill=(240, 228, 220, 255))
    sheet.save(OUT / "surround_atlas_sheet.png")
    print(f"wrote {webp} {webp.stat().st_size} bytes md5={digest}")


if __name__ == "__main__":
    main()
