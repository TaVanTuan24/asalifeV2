#!/usr/bin/env python3
"""Paint desk_wood r0 and r2 from the r1 wood palette, with a true 1x2 iso box.

GenerateImage would not draw this angle; this is a hand-painted correction of the
existing wood, not a reused r1/r3 stand-in.
"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

WORK = Path("/workspace/asahome-painted")
SCALE = 4
TW, TH = 128, 64
H, TOP_T, APRON = 52.0, 5.5, 13.0
LEG_W, LEG_IN = 0.12, 0.055


def P(x, y, z=0.0, s=SCALE):
    return ((x - y) * (TW / 2) * s, (x + y) * (TH / 2) * s - z * s)


def mul(c, f):
    return tuple(int(max(0, min(255, round(v * f)))) for v in c)


def sample_palette(desk: Image.Image):
    a = np.asarray(desk.convert("RGBA"))
    rgb, al = a[..., :3], a[..., 3]
    ys, xs = np.where(al >= 80)
    y0, y1, x0, x1 = int(ys.min()), int(ys.max()), int(xs.min()), int(xs.max())
    def med(crop, fallback):
        # crop may be RGB or RGBA; ignore transparent / near-black
        if crop.ndim != 3 or crop.size == 0:
            return fallback
        if crop.shape[-1] == 4:
            pix = crop[..., :3][crop[..., 3] >= 80]
        else:
            pix = crop.reshape(-1, 3)
        pix = pix[pix.mean(axis=1) > 20]
        if len(pix) < 20:
            return fallback
        return tuple(int(v) for v in np.median(pix, axis=0))

    top = a[y0 : y0 + int((y1 - y0) * 0.40), x0 + 10 : x1 - 10]
    top_c = med(top, (210, 150, 90))
    # apron/leg are darker honey, but stay in the same family as the top
    mid_c = mul(top_c, 0.88)
    leg_c = mul(top_c, 0.84)
    print("palette top/mid/leg", top_c, mid_c, leg_c)
    return top_c, mid_c, leg_c


LIGHT = {"top": 1.00, "+x": 1.07, "-x": 0.74, "+y": 0.88, "-y": 0.95}


def shade(c, face):
    return mul(c, LIGHT[face])


class Canvas:
    def __init__(self, pts):
        pad = 20
        self.minx = min(p[0] for p in pts) - pad
        self.miny = min(p[1] for p in pts) - pad
        self.w = int(np.ceil(max(p[0] for p in pts) - self.minx)) + pad
        self.h = int(np.ceil(max(p[1] for p in pts) - self.miny)) + pad
        self.im = Image.new("RGBA", (self.w, self.h), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.im)
        # grain field
        rng = np.random.RandomState(11)
        g = rng.randn(self.h, self.w).astype(np.float32)
        for _ in range(3):
            g = (g + np.roll(g, 1, 1) + np.roll(g, -1, 1) + 0.5 * np.roll(g, 1, 0) + 0.5 * np.roll(g, -1, 0)) / 4
        self.grain = g

    def xy(self, p):
        return (p[0] - self.minx, p[1] - self.miny)

    def quad(self, world_quad, color, grain=0.05):
        pts = [self.xy(P(*c)) for c in world_quad]
        outline = mul(color, 0.78)
        self.d.polygon(pts, fill=color + (255,), outline=outline + (255,))
        # clip grain to this polygon
        mask = Image.new("L", self.im.size, 0)
        ImageDraw.Draw(mask).polygon(pts, fill=255)
        m = np.asarray(mask) > 0
        arr = np.asarray(self.im).copy()
        g = self.grain
        adj = 1.0 + grain * g
        arr[..., :3] = np.clip(
            np.where(m[..., None], arr[..., :3].astype(np.float32) * adj[..., None], arr[..., :3]),
            0, 255,
        ).astype(np.uint8)
        self.im = Image.fromarray(arr, "RGBA")
        self.d = ImageDraw.Draw(self.im)

    def ellipse(self, world, r, color):
        x, y = self.xy(P(*world))
        self.d.ellipse((x - r, y - r, x + r, y + r), fill=color + (255,), outline=mul(color, 0.7) + (255,))


def box(x0, y0, x1, y1, z0, z1):
    return {
        "top": [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)],
        "+x":  [(x1, y0, z0), (x1, y1, z0), (x1, y1, z1), (x1, y0, z1)],
        "-x":  [(x0, y1, z0), (x0, y0, z0), (x0, y0, z1), (x0, y1, z1)],
        "+y":  [(x1, y1, z0), (x0, y1, z0), (x0, y1, z1), (x1, y1, z1)],
        "-y":  [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)],
    }


def sort_key(world_quad, z_bias=0.0):
    xs = [p[0] + p[1] + 0.03 * p[2] + z_bias for p in world_quad]
    return float(sum(xs) / len(xs))


def render(rot, pal) -> Image.Image:
    top_c, mid_c, leg_c = pal
    fw, fh = 1.0, 2.0
    tx0, ty0, tx1, ty1 = 0.05, 0.05, fw - 0.05, fh - 0.05
    faces = []  # (sort, world, color)

    def add_box(x0, y0, x1, y1, z0, z1, col, vis, bias=0.0):
        f = box(x0, y0, x1, y1, z0, z1)
        for name in vis:
            faces.append((sort_key(f[name], bias), f[name], shade(col, name)))

    # legs
    lw, inset = LEG_W, LEG_IN
    leg_h = H - TOP_T
    for (lx, ly) in (
        (inset, inset),
        (fw - inset - lw, inset),
        (fw - inset - lw, fh - inset - lw),
        (inset, fh - inset - lw),
    ):
        add_box(lx, ly, lx + lw, ly + lw, 0, leg_h, leg_c, ["-y", "-x", "+y", "+x", "top"], bias=-0.02)

    # apron frame
    az0, az1 = H - TOP_T - APRON, H - TOP_T
    t = 0.07
    add_box(tx1 - t, ty0, tx1, ty1, az0, az1, mid_c, ["+x", "+y", "-y", "top"])
    add_box(tx0, ty0, tx0 + t, ty1, az0, az1, mid_c, ["-x", "+y", "-y", "top"])
    add_box(tx0, ty1 - t, tx1, ty1, az0, az1, mid_c, ["+y", "+x", "-x", "top"])
    add_box(tx0, ty0, tx1, ty0 + t, az0, az1, mid_c, ["-y", "+x", "-x", "top"])

    # drawer on sitting side, slightly proud
    dw = 0.50
    d0 = ty0 + (ty1 - ty0) * (1 - dw) / 2
    d1 = d0 + (ty1 - ty0) * dw
    dz0, dz1 = az0 + 1.8, az1 - 0.8
    if rot == 0:
        add_box(tx1 - 0.01, d0, tx1 + 0.035, d1, dz0, dz1, mid_c, ["+x", "+y", "-y", "top"], bias=0.05)
        knob = (tx1 + 0.04, (d0 + d1) / 2, (dz0 + dz1) / 2)
    else:
        add_box(tx0 - 0.035, d0, tx0 + 0.01, d1, dz0, dz1, mid_c, ["-x", "+y", "-y", "top"], bias=0.05)
        knob = (tx0 - 0.04, (d0 + d1) / 2, (dz0 + dz1) / 2)

    # tabletop last (high bias)
    add_box(tx0 - 0.04, ty0 - 0.04, tx1 + 0.04, ty1 + 0.04, H - TOP_T, H, top_c,
            ["-y", "-x", "+y", "+x", "top"], bias=0.2)

    # collect all projected pts for canvas size
    all_pts = [P(*c) for _, q, _ in faces for c in q]
    cv = Canvas(all_pts)
    for _, q, col in sorted(faces, key=lambda t: t[0]):
        cv.quad(q, col, grain=0.07)
    if rot == 0:
        cv.ellipse(knob, 2.4 * SCALE, (72, 58, 48))
    # downscale
    im = cv.im
    im = im.resize((max(1, im.width // SCALE), max(1, im.height // SCALE)), Image.LANCZOS)
    # tight crop later in the packer
    return im


def main():
    desk = Image.open(WORK / "keyed" / "desk_r1.png")
    pal = sample_palette(desk)
    for rot in (0, 2):
        im = render(rot, pal)
        path = WORK / "keyed" / f"desk_r{rot}.png"
        im.save(path)
        print("wrote", path, im.size)


if __name__ == "__main__":
    main()
