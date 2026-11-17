#!/usr/bin/env python3
"""Chroma-key a painted GenerateImage JPEG (cyan bg) to a soft, despilled RGBA.

Per-image background is sampled from the corners (JPEG cyan is never #00FFFF and
varies from pale sky-blue to saturated cyan). Baked contact shadows that are
still cyan-family are keyed out. Green foliage is protected (G >> B).
RGB is despilled with the standard un-composite formula so edges have no
cyan fringe when composited with straight alpha.
"""
from __future__ import annotations
import numpy as np
from PIL import Image, ImageFilter


def sample_bg(rgb: np.ndarray, border: int = 16) -> np.ndarray:
    h, w, _ = rgb.shape
    b = min(border, h // 8, w // 8)
    patches = (
        rgb[:b, :b], rgb[:b, -b:], rgb[-b:, :b], rgb[-b:, -b:],
        rgb[:b, w // 2 - b : w // 2 + b],
        rgb[-b:, w // 2 - b : w // 2 + b],
        rgb[h // 2 - b : h // 2 + b, :b],
        rgb[h // 2 - b : h // 2 + b, -b:],
    )
    corners = np.concatenate([p.reshape(-1, 3) for p in patches], axis=0)
    return np.median(corners, axis=0).astype(np.float32)


def chroma_key(im: Image.Image) -> Image.Image:
    """Return a straight-alpha RGBA with despilled RGB and soft non-haloed edges."""
    src = im.convert("RGB")
    rgb = np.asarray(src).astype(np.float32)
    bg = sample_bg(rgb)
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    br, bgc, bb = float(bg[0]), float(bg[1]), float(bg[2])

    # Excess cyan vs red: strongly positive on the backdrop and its shadows,
    # negative on warm wood / pink / cream, moderate on leaves (then excluded
    # by the G>>B guard).
    excess = (g + b) / 2.0 - r
    # "Same family as the backdrop": blue is not far behind green (cyan/sky),
    # unlike foliage where green leads blue by a wide margin.
    cyan_family = (b >= g - 18) & (b >= 70)

    # Soft thresholds scale a little with how cyan the backdrop itself is.
    bg_excess = (bgc + bb) / 2.0 - br
    t_lo = max(18.0, bg_excess * 0.22)
    t_hi = max(48.0, bg_excess * 0.55)

    # 1 = definitely background (after guards), 0 = definitely foreground
    raw = np.clip((excess - t_lo) / max(8.0, t_hi - t_lo), 0.0, 1.0)
    raw = np.where(cyan_family, raw, 0.0)

    # Also treat very close colour-distance to the sampled bg as background,
    # which catches JPEG banding around the corners.
    dist = np.sqrt(((rgb - bg) ** 2).sum(axis=2))
    close = np.clip(1.0 - (dist - 8.0) / 28.0, 0.0, 1.0)
    # Don't let colour-distance eat warm pixels that failed the cyan test.
    close = np.where(cyan_family | (dist < 18), close, 0.0)

    bg_amt = np.maximum(raw, close)

    # Protect foliage: strong green lead over blue is never backdrop.
    foliage = (g > b + 22) & (g > r + 8)
    bg_amt = np.where(foliage, 0.0, bg_amt)

    alpha = 1.0 - bg_amt

    # Despill / un-composite: rgb = a*fg + (1-a)*bg  =>  fg = (rgb-(1-a)*bg)/a
    a = np.maximum(alpha, 1e-5)
    fg = (rgb - (1.0 - alpha)[..., None] * bg) / a[..., None]
    fg = np.clip(fg, 0, 255)

    # Where almost transparent, zero RGB so any leftover encoder noise vanishes.
    fg[alpha < 0.02] = 0

    out = np.zeros((rgb.shape[0], rgb.shape[1], 4), dtype=np.uint8)
    out[..., :3] = np.round(fg).astype(np.uint8)
    out[..., 3] = np.round(np.clip(alpha, 0, 1) * 255).astype(np.uint8)

    # Largest connected component (8-way) of roughly-opaque pixels, plus a
    # small dilate so soft edge pixels around the object are kept.
    keep = _largest_component(out[..., 3] >= 24)
    if keep is not None:
        from PIL import ImageFilter as _F
        mask = Image.fromarray(keep.astype(np.uint8) * 255).filter(_F.MaxFilter(5))
        keep2 = np.asarray(mask) > 0
        out[..., 3] = np.where(keep2, out[..., 3], 0)
        out[..., :3] = np.where(keep2[..., None], out[..., :3], 0)

    # Tiny isolated specks
    out = _drop_specks(out, min_area=40)
    return Image.fromarray(out, "RGBA")


def _largest_component(binary: np.ndarray) -> np.ndarray | None:
    h, w = binary.shape
    seen = np.zeros_like(binary, dtype=np.uint8)
    best = None
    best_n = 0
    ys, xs = np.where(binary)
    # Union-find via flood would be slow in pure py on 1024^2 if we iterate all;
    # use scipy if present, else a chunked numpy label.
    try:
        from scipy import ndimage
        labels, n = ndimage.label(binary, structure=np.ones((3, 3), dtype=np.int8))
        if n == 0:
            return None
        counts = np.bincount(labels.ravel())
        counts[0] = 0
        return labels == counts.argmax()
    except Exception:
        pass
    # Fallback BFS
    from collections import deque
    ids = np.zeros((h, w), dtype=np.int32)
    lid = 0
    best_id = 0
    for y, x in zip(ys, xs):
        if ids[y, x] or not binary[y, x]:
            continue
        lid += 1
        q = deque([(int(y), int(x))])
        ids[y, x] = lid
        n = 0
        while q:
            cy, cx = q.popleft()
            n += 1
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    ny, nx = cy + dy, cx + dx
                    if 0 <= ny < h and 0 <= nx < w and not ids[ny, nx] and binary[ny, nx]:
                        ids[ny, nx] = lid
                        q.append((ny, nx))
        if n > best_n:
            best_n = n
            best_id = lid
    if best_id == 0:
        return None
    return ids == best_id


def _drop_specks(rgba: np.ndarray, min_area: int = 40) -> np.ndarray:
    try:
        from scipy import ndimage
        binary = rgba[..., 3] >= 24
        labels, n = ndimage.label(binary, structure=np.ones((3, 3), dtype=np.int8))
        if n == 0:
            return rgba
        counts = np.bincount(labels.ravel())
        keep = np.isin(labels, np.where(counts >= min_area)[0])
        keep[labels == 0] = False
        rgba[..., 3] = np.where(keep, rgba[..., 3], 0)
        rgba[..., :3] = np.where(keep[..., None], rgba[..., :3], 0)
        return rgba
    except Exception:
        return rgba


def tight_crop(im: Image.Image, pad: int = 4) -> Image.Image:
    a = im.getchannel("A")
    bb = a.point(lambda v: 255 if v > 8 else 0).getbbox()
    if not bb:
        return im
    x0, y0, x1, y1 = bb
    x0, y0 = max(0, x0 - pad), max(0, y0 - pad)
    x1, y1 = min(im.width, x1 + pad), min(im.height, y1 + pad)
    return im.crop((x0, y0, x1, y1))



def chroma_key_connected(im: Image.Image) -> Image.Image:
    """Key cyan backdrop by flood-filling from the image border.

    Unlike chroma_key(), interior pixels that happen to be cyan-family
    (light sky-blue upholstery, mint fabric) are kept. Only pixels
    colour-close to the corner-sampled backdrop *and* connected to the
    border are removed. Soft despill is limited to the edge.
    """
    src = im.convert("RGB")
    rgb = np.asarray(src).astype(np.float32)
    bg = sample_bg(rgb)
    h, w, _ = rgb.shape
    dist = np.sqrt(((rgb - bg) ** 2).sum(axis=2))

    # Hard bg gate. Backdrop JPEG lives well under 20; painted sky-blue
    # fabric is typically 100+ from the neon cyan. Key *all* close pixels,
    # including pockets enclosed by furniture legs (bunk under-bed).
    t_hard = 28.0
    t_flood = 62.0

    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    cyan_family = (b >= g - 18) & (b >= 70)
    luma = 0.299 * r + 0.587 * g + 0.114 * b
    bg_luma = float(0.299 * bg[0] + 0.587 * bg[1] + 0.114 * bg[2])

    try:
        from scipy import ndimage
        structure = np.ones((3, 3), dtype=np.int8)
        flooded = dist < t_flood
        # Contact shadows / darkened cyan pads under furniture. Very low
        # red (unlike painted sky-blue fabric) and connected to the backdrop,
        # including enclosed pads between legs.
        shadow = cyan_family & (r < 20) & (g > 100) & (b > 120) & (luma < bg_luma - 8)
        walk2 = flooded | shadow
        lab2, _ = ndimage.label(walk2, structure=structure)
        ids2 = set(np.unique(lab2[flooded]))
        ids2.discard(0)
        if ids2:
            flooded = np.isin(lab2, list(ids2))
    except Exception:
        flooded = dist < t_hard

    # Soft alpha: 0 on flooded; ramp on a narrow distance band around t_flood
    # for pixels adjacent to the flood only.
    alpha = np.ones((h, w), dtype=np.float32)
    alpha[flooded] = 0.0
    # soft edge: pixels not flooded but close in colour, next to flood
    try:
        from scipy import ndimage as _nd
        edge = _nd.binary_dilation(flooded, iterations=2) & (~flooded)
    except Exception:
        edge = np.zeros_like(flooded)
    # ramp by colour distance for those edge pixels
    ramp = np.clip((dist - 14.0) / 36.0, 0.0, 1.0)
    alpha = np.where(edge, np.minimum(alpha, ramp), alpha)

    # Despill only where we are partially transparent (the fringe).
    a = np.maximum(alpha, 1e-5)
    fg = rgb.copy()
    fringe = alpha < 0.97
    fg[fringe] = (rgb[fringe] - (1.0 - alpha[fringe])[..., None] * bg) / a[fringe][..., None]
    fg = np.clip(fg, 0, 255)
    fg[alpha < 0.02] = 0

    out = np.zeros((h, w, 4), dtype=np.uint8)
    out[..., :3] = np.round(fg).astype(np.uint8)
    out[..., 3] = np.round(np.clip(alpha, 0, 1) * 255).astype(np.uint8)

    keep = _largest_component(out[..., 3] >= 24)
    if keep is not None:
        from PIL import ImageFilter as _F
        mask = Image.fromarray(keep.astype(np.uint8) * 255).filter(_F.MaxFilter(5))
        keep2 = np.asarray(mask) > 0
        out[..., 3] = np.where(keep2, out[..., 3], 0)
        out[..., :3] = np.where(keep2[..., None], out[..., :3], 0)
    out = _drop_specks(out, min_area=40)
    return Image.fromarray(out, "RGBA")


if __name__ == "__main__":
    import sys
    src, dst = sys.argv[1], sys.argv[2]
    chroma_key(Image.open(src)).save(dst)
