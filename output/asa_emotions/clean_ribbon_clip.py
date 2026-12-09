"""Remove the baked-in hair square behind Asa's ribbon and hair clip in every atlas.

Used by rebuild_textures.py, which runs every texture fix from the untouched v13 atlases.

The ribbon (17_ribbon) and blossom clip (19_blossom_clip) pieces were cut as rectangles that still carry the
old v10 hair painted around them. Over the v13 hair, and whenever the hair sways, those squares show as boxes.
This keeps only the ribbon pink, the flower and the gold bar, and clears the brown hair, in place: the pieces
sit at the same atlas spot in all eleven atlases (checked). The key works on painted texels only (transparent
texels carry no colour). The ribbon's shaded folds are the same dusky red as the hair, so the key alone
pocks them; the kept pixels are closed into a silhouette (gaps under CLOSE_RADIUS, enclosed pockets) and
everything inside it stays.
"""
from collections import deque

import numpy as np
from PIL import Image

RIBBON = (887, 1172, 926, 1229)
CLIP = (942, 1172, 972, 1214)


def hsv(rgb):
    mx, mn = rgb.max(-1), rgb.min(-1)
    d = np.maximum(mx - mn, 1e-6)
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    h = np.where(mx == r, (60 * (g - b) / d) % 360, np.where(mx == g, 60 * (b - r) / d + 120, 60 * (r - g) / d + 240))
    return h, np.where(mx > 0, (mx - mn) / np.maximum(mx, 1e-6), 0), mx


def blobs(mask):
    """4-connected components of a boolean mask, as lists of (y, x)."""
    seen = np.zeros_like(mask, bool)
    out = []
    for y, x in zip(*np.nonzero(mask)):
        if seen[y, x]:
            continue
        blob, queue = [], deque([(y, x)])
        seen[y, x] = True
        while queue:
            cy, cx = queue.popleft()
            blob.append((cy, cx))
            for ny, nx in ((cy + 1, cx), (cy - 1, cx), (cy, cx + 1), (cy, cx - 1)):
                if 0 <= ny < mask.shape[0] and 0 <= nx < mask.shape[1] and mask[ny, nx] and not seen[ny, nx]:
                    seen[ny, nx] = True
                    queue.append((ny, nx))
        out.append(blob)
    return out


CLOSE_RADIUS = 3  # px: shaded folds and their dark line art are thinner than this, hair gaps are wider


def shift_or(mask, r):
    """Dilation by a disk of radius r."""
    out = mask.copy()
    rows, cols = mask.shape
    for dy in range(-r, r + 1):
        for dx in range(-r, r + 1):
            if dy * dy + dx * dx > r * r:
                continue
            src = mask[max(0, -dy):rows - max(0, dy), max(0, -dx):cols - max(0, dx)]
            out[max(0, dy):rows - max(0, -dy), max(0, dx):cols - max(0, -dx)] |= src
    return out


def matte(solid, painted):
    """The accessory's silhouette: the key's solid pixels closed by CLOSE_RADIUS, enclosed pockets filled."""
    closed = ~shift_or(~shift_or(solid, CLOSE_RADIUS), CLOSE_RADIUS) & painted
    rows, cols = closed.shape
    for blob in blobs(~closed):
        ys, xs = np.array(blob).T
        edge = ys.min() == 0 or xs.min() == 0 or ys.max() == rows - 1 or xs.max() == cols - 1
        if not edge and painted[ys, xs].all():
            closed[ys, xs] = True
    return closed


def accessory_alpha(piece, pale_only):
    """0-1 weight per pixel: 1 on ribbon/flower/gold, 0 on hair.

    Hair is a saturated red-brown (hue < 25). The ribbon's shaded folds are a mid pink, so the ribbon keeps
    pixels down to V 0.74; the flower is far paler, so the clip keeps only pale pixels and the gold bar.
    """
    painted = piece[..., 3] > 0
    h, s, v = hsv(piece[..., :3] / 255.0)
    red = (h < 25) | (h > 330)  # hue wraps: the darkest hair shadows sit just below 360
    v_cut, s_cut = (0.84, 0.26) if pale_only else (0.76, 0.36)
    hair = np.clip((v_cut + 0.02 - v) / 0.06, 0, 1) * np.clip((s - s_cut + 0.02) / 0.06, 0, 1) * red
    hair = np.maximum(hair, (v < 0.45) * red)  # dark hair shadow, never part of either piece
    gold = ((h > 25) & (h < 65) & (s > 0.25) & (v > 0.3)).astype(np.float32)
    weight = np.where(painted, np.maximum(1.0 - hair, gold), 0.0)
    min_size = 12 if pale_only else 60  # stray hair highlights are small blobs
    solid = np.zeros_like(painted)
    for blob in blobs(weight > 0.5):
        if len(blob) >= min_size:
            solid[tuple(np.array(blob).T)] = True
    grown = solid.copy()  # keep the soft edge next to kept pixels only
    grown[1:] |= solid[:-1]
    grown[:-1] |= solid[1:]
    grown[:, 1:] |= solid[:, :-1]
    grown[:, :-1] |= solid[:, 1:]
    # Inside the silhouette the fabric keeps full alpha; the key's soft weight only shapes the outer edge.
    return np.where(matte(solid, painted), 1.0, np.where(grown, weight, 0.0))


def prepare(atlas):
    """Per-piece alpha weights, keyed on one atlas (all eleven share these pixels)."""
    return {box: accessory_alpha(atlas[box[1]:box[3], box[0]:box[2]].astype(np.float32), pale_only=box == CLIP)
            for box in (RIBBON, CLIP)}


def apply(atlas, reference, weights, label):
    """Clears the baked hair in one RGBA atlas array, in place."""
    for box, w in weights.items():
        x0, y0, x1, y1 = box
        region = atlas[y0:y1, x0:x1]
        if not np.array_equal(region, reference[y0:y1, x0:x1]):
            raise ValueError(label + ": ribbon/clip pixels differ from the other atlases")
        region[..., 3] = np.round(region[..., 3] * w).astype(np.uint8)


def preview(reference, weights):
    """Before/after of both pieces over green and over dark, 6x, as an image."""
    tiles = []
    for box, w in weights.items():
        x0, y0, x1, y1 = box
        before = reference[y0:y1, x0:x1].copy()
        after = before.copy()
        after[..., 3] = np.round(after[..., 3] * w).astype(np.uint8)
        for p in (before, after):
            for colour in ((40, 200, 40, 255), (30, 30, 40, 255)):
                bg = Image.new("RGBA", (x1 - x0, y1 - y0), colour)
                bg.alpha_composite(Image.fromarray(p))
                tiles.append(bg.resize(((x1 - x0) * 6, (y1 - y0) * 6), Image.NEAREST))
    sheet = Image.new("RGB", (sum(t.width for t in tiles) + 10 * len(tiles), max(t.height for t in tiles)), "white")
    x = 0
    for t in tiles:
        sheet.paste(t.convert("RGB"), (x, 0))
        x += t.width + 10
    return sheet
