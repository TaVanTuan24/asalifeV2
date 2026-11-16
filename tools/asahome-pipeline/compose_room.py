#!/usr/bin/env python3
"""Reference iso compositor (preview only; the real renderer is Godot). Uses the SAME anchor math the
engine must use: tile top vertex P(gx,gy) = (ox + (gx-gy)*64, oy + (gx+gy)*32); sprite drawn at P - anchor."""
from PIL import Image

def P(gx, gy, o):
    return (o[0] + (gx - gy) * 64, o[1] + (gx + gy) * 32)

def room(styles_dir, floor_id, wall_id, w, h, items=(), canvas=None, origin=None, sprites=None, wall_h=176):
    """items: list of (sprite_img, anchor, gx, gy, fw, fh) drawn back-to-front by (gx+gy)."""
    W = (w + h) * 64 + 8; H = (w + h) * 32 + wall_h + 8
    img = canvas or Image.new("RGBA", (W, H), (0, 0, 0, 0))
    o = origin or (h * 64 + 4, wall_h + 4)
    fl = Image.open(f"{styles_dir}/{floor_id}.png")
    wl = Image.open(f"{styles_dir}/{wall_id}_L.png"); wr = Image.open(f"{styles_dir}/{wall_id}_R.png")
    for gy in range(h):   # left (NW) wall along x=0
        x, y = P(0, gy, o); img.alpha_composite(wl, (x - 64, y - wall_h))
    for gx in range(w):   # right (NE) wall along y=0
        x, y = P(gx, 0, o); img.alpha_composite(wr, (x, y - wall_h))
    for gy in range(h):
        for gx in range(w):
            x, y = P(gx, gy, o); img.alpha_composite(fl, (x - 64, y))
    # depth (preview heuristic): walls/rugs first, then by footprint centre gx+fw/2+gy+fh/2
    for spr, anc, gx, gy, fw, fh, layer in sorted(items, key=lambda t: ({"RUG": 0, "WALL": 1}.get(t[6], 2), t[2] + t[4] / 2 + t[3] + t[5] / 2)):
        x, y = P(gx, gy, o); img.alpha_composite(spr, (round(x - anc[0]), round(y - anc[1])))
    return img, o
