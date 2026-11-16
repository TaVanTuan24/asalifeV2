#!/usr/bin/env python3
"""Own-work textures (CC0, AsaLife project): painting art used on procedural wall items."""
import math, sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

def sakura_painting(path, W=390, H=290):
    im = Image.new("RGB", (W, H), "#DDEFFB")
    d = ImageDraw.Draw(im)
    for y in range(H):  # soft sky gradient
        t = y / H
        d.line([(0, y), (W, y)], fill=(int(221 + 30 * t), int(239 - 6 * t), int(251 - 20 * t)))
    d.ellipse([-60, H * 0.70, W + 60, H * 1.4], fill="#BFE7C9")            # hill
    d.line([(W * 0.30, H), (W * 0.36, H * 0.55), (W * 0.30, H * 0.30)], fill="#9C7A6A", width=14)  # trunk
    d.line([(W * 0.36, H * 0.55), (W * 0.58, H * 0.38)], fill="#9C7A6A", width=10)
    import random
    rnd = random.Random(7)
    for _ in range(140):
        cx = rnd.gauss(W * 0.40, W * 0.15); cy = rnd.gauss(H * 0.35, H * 0.13); r = rnd.uniform(8, 20)
        col = rnd.choice(["#F7BCCB", "#FAD0DA", "#F3A6BC", "#FFE3EA"])
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col)
    for _ in range(18):
        x = rnd.uniform(0, W); y = rnd.uniform(H * 0.5, H)
        d.ellipse([x - 4, y - 3, x + 4, y + 3], fill="#F7BCCB")
    d.ellipse([W * 0.78, H * 0.10, W * 0.90, H * 0.26], fill="#FFF4C9")      # sun
    im.save(path)

if __name__ == "__main__":
    out = Path(sys.argv[1]); out.mkdir(parents=True, exist_ok=True)
    sakura_painting(out / "painting_sakura.png")
    print("textures ->", out)
