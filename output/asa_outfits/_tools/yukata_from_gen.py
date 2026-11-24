"""Cut the AI-repainted robe and feet (Codex gpt-6.2-sol image edit of the neutral render) into yukata textures.

  py _tools/yukata_from_gen.py _gen/robe_feet_v1.png

The edit was made on _gen/yukata_neutral_in.png (864x1152 render on #B4E6B4, padded to 864x1296). The result is scaled
back to that size and aligned on the parts the edit had to leave alone (face and hair), then:
  31_yukata_robe.png        everything of the figure between the obi and the hem, columns of the robe only; the strip
                            hidden behind the obi is continued from the fabric just below it (the torso moves over it)
  02_legs_socks_shoes.png   the painted feet and geta pasted under the hem, kept inside the old leg mesh coverage
Run make_yukata.py first (it writes every other asset and the trimmed legs this script builds on).
"""
import math
import os
import sys

from PIL import Image, ImageChops, ImageFilter

import make_outfits as mo
import make_yukata as yk

m = mo.m
W, H = m.W, m.H
ROOT = mo.ROOT
IN = os.path.join(ROOT, "_gen", "yukata_neutral_in.png")
BG = (180, 230, 180)
ROBE_X = (296, 566)        # robe columns (hands, sleeves and fan lie outside)
OBI_BOT = yk.OBI_BOT        # 436 on the centre line


def lum(p):
    return 0.3 * p[0] + 0.59 * p[1] + 0.11 * p[2]


def align(gen, ref):
    """Integer shift (dx, dy) of gen that best matches ref on the face and hair (SSD, coarse to fine)."""
    box = (300, 10, 560, 330)
    a = ref.convert("L").crop(box)
    best = None
    for dy in range(-14, 15, 2):
        for dx in range(-14, 15, 2):
            b = gen.convert("L").crop((box[0] + dx, box[1] + dy, box[2] + dx, box[3] + dy))
            s = sum(ImageChops.difference(a, b).point(lambda v: v * v // 64).getdata())
            if best is None or s < best[0]:
                best = (s, dx, dy)
    _, bx, by = best
    for dy in range(by - 2, by + 3):
        for dx in range(bx - 2, bx + 3):
            b = gen.convert("L").crop((box[0] + dx, box[1] + dy, box[2] + dx, box[3] + dy))
            s = sum(ImageChops.difference(a, b).point(lambda v: v * v // 64).getdata())
            if s < best[0]:
                best = (s, dx, dy)
    return best[1], best[2], best[0] / ((box[2] - box[0]) * (box[3] - box[1]))


def figure_alpha(img):
    """Soft alpha from the distance to the flat background colour."""
    out = Image.new("L", img.size, 0)
    op, ip = out.load(), img.load()
    for y in range(img.size[1]):
        for x in range(img.size[0]):
            r, g, b = ip[x, y][:3]
            dist = abs(r - BG[0]) + abs(g - BG[1]) + abs(b - BG[2])
            op[x, y] = max(0, min(255, (dist - 24) * 255 // 40))
    return out


def is_navy(p):
    r, g, b = p[:3]
    return b > r + 8 and lum(p) < 150


FOLD_H = 32  # ohashori: the robe's tuck folded down over the waist under the obi


def fold_y(x):
    """Slightly uneven lower edge of the ohashori."""
    return OBI_BOT + FOLD_H + 1.8 * math.sin(x / 23.0) + 1.0 * math.sin(x / 9.0 + 1.0)


def ohashori(robe):
    """A second layer of the same cotton just under the obi: its pattern is offset from the robe below (it is a
    separate fold), shaded darker under the obi and lighter on the rolled edge, with a dark edge line and a soft
    contact shadow on the skirt below. It lives on the robe texture, so it moves with the robe."""
    src = robe.copy()
    sp, rp = src.load(), robe.load()
    x0, _, x1, _ = robe.getchannel("A").getbbox()
    for x in range(x0, x1):
        yb = fold_y(x)
        for y in range(OBI_BOT - 6, int(yb) + 1):
            if not rp[x, y][3]:
                continue
            q = sp[min(x1 - 1, x + 6), min(H - 1, y + 15)]
            if not q[3]:
                q = rp[x, y]
            t = (y - (OBI_BOT - 6)) / max(1.0, yb - (OBI_BOT - 6))
            f = 0.72 + 0.26 * t + 0.22 * math.exp(-((yb - y) / 3.0) ** 2)  # obi shadow -> rolled lit edge
            rp[x, y] = tuple(min(255, int(c * f)) for c in q[:3]) + (rp[x, y][3],)
        for d in range(1, 8):  # contact shadow under the fold
            y = int(yb) + d
            if y < H and rp[x, y][3]:
                k = 1.0 - 0.45 * (1 - d / 8.0) ** 1.4
                p = rp[x, y]
                rp[x, y] = (int(p[0] * k), int(p[1] * k), int(p[2] * k), p[3])
    clip = robe.getchannel("A")
    edge = [(x, fold_y(x)) for x in range(x0, x1, 3)]
    m.stroke(robe, edge, 2.0, yk.YK[0], alpha=255, clip=clip)
    m.stroke(robe, [(x, y - 2.4) for x, y in edge], 1.4, yk.YK[2], alpha=150, clip=clip)


GRIP_IN = os.path.join(ROOT, "_gen", "grip", "grip_v1.png")   # Codex edit of _gen/grip/hand_in.png
GRIP_CROP = (150, 455, 330, 725)                                 # canvas box hand_in.png was cut from (4x)
GRIP_BOX = (205, 486, 276, 553)                                  # where the fist is


def grip():
    """The gripping hand: skin and line art of the repainted fist only (the bamboo handle, the sleeve and the
    background stay out; the fan mesh shows its own handle behind the fingers). Trimmed to start under the sleeve's
    open end, largest blob only."""
    g = Image.open(GRIP_IN).convert("RGB").resize((GRIP_CROP[2] - GRIP_CROP[0], GRIP_CROP[3] - GRIP_CROP[1]), Image.LANCZOS)
    canvas = Image.new("RGB", (W, H), BG)
    canvas.paste(g, GRIP_CROP[:2])
    fa = figure_alpha(canvas)
    cp, fp = canvas.load(), fa.load()
    keep = set()
    x0, y0, x1, y1 = GRIP_BOX
    for y in range(y0, y1):
        for x in range(x0, x1):
            q = cp[x, y]
            if fp[x, y] < 40 or is_navy(q):
                continue
            h, s, v = m.hsv(q)
            if 0.075 <= h < 0.17 and s > 0.3 and v > 0.5:  # bamboo handle
                continue
            keep.add((x, y))
    # Largest 4-connected blob (stray handle-edge or fan-rim pixels drop out).
    best, seen = set(), set()
    for start in keep:
        if start in seen:
            continue
        blob, stack = set(), [start]
        while stack:
            pt = stack.pop()
            if pt in seen or pt not in keep:
                continue
            seen.add(pt)
            blob.add(pt)
            x, y = pt
            stack += [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)]
        if len(blob) > len(best):
            best = blob
    sleeve_end = m.ARMS["04_arm_R"]["bottom"]
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    op = out.load()
    for x, y in best:
        under = y - m.interp_y(sleeve_end, x)
        if under < -1:
            continue
        a = int(fp[x, y] * max(0.0, min(1.0, (under + 2) / 3.0)))   # 2 px fade into the sleeve's dark opening
        op[x, y] = cp[x, y] + (a,)
    out.save(os.path.join(yk.OUT, "33_fan_grip.png"))
    print("grip pixels", len(best), "bbox", out.getbbox())


def main(path):
    ref = Image.open(IN).convert("RGB").crop((0, 0, W, H))
    gen = Image.open(path).convert("RGB")
    if gen.size != (864, 1296):
        gen = gen.resize((864, 1296), Image.LANCZOS)
    dx, dy, err = align(gen, Image.open(IN).convert("RGB"))
    print("align dx=%d dy=%d face residual=%.1f" % (dx, dy, err))
    gen = gen.crop((dx, dy, dx + W, dy + H))
    fa = figure_alpha(gen)
    gp, fp = gen.load(), fa.load()

    # Hem per robe column: the lowest navy pixel above the feet.
    hem = {}
    for x in range(ROBE_X[0], ROBE_X[1]):
        ys = [y for y in range(900, 1115) if fp[x, y] > 128 and is_navy(gp[x, y])]
        if ys:
            hem[x] = max(ys)
    xs = sorted(hem)
    for x in xs:  # smooth isolated dips/spikes (a dark toe gap is not hem)
        near = sorted(hem[k] for k in range(x - 4, x + 5) if k in hem)
        hem[x] = near[len(near) // 2]
    print("hem y range %d..%d over x %d..%d" % (min(hem.values()), max(hem.values()), xs[0], xs[-1]))

    robe = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    rp = robe.load()
    top = OBI_BOT + 6
    for x in xs:
        for y in range(top, hem[x] + 2):
            a = fp[x, y]
            if a:
                rp[x, y] = gp[x, y] + (a,)
        for y in range(400, top):  # behind the obi: continue the fabric upward (mirror of the rows below)
            src = top + (top - y)
            a = fp[x, src]
            if a:
                rp[x, y] = gp[x, src] + (a,)
    # Trim stray background-coloured fringe and soften the hem edge by a pixel.
    ra = robe.getchannel("A").filter(ImageFilter.MinFilter(3)).filter(ImageFilter.MaxFilter(3))
    robe.putalpha(ImageChops.multiply(robe.getchannel("A"), ra.point(lambda v: 255 if v > 0 else 0)))
    ohashori(robe)
    robe.save(os.path.join(yk.OUT, "31_yukata_robe.png"))

    # Feet: figure pixels under the hem that are not robe, pasted into the trimmed legs texture.
    legs = m.load(os.path.join(yk.OUT, "02_legs_socks_shoes.png"))
    cover = m.load(os.path.join(mo.SRC, "src_02_legs_socks_shoes.png")).getchannel("A")
    cp = cover.load()
    feet = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ftp = feet.load()
    hem_default = max(hem.values())
    for y in range(1030, H):
        for x in range(340, 520):
            h = hem.get(x, hem_default)
            if y <= h + 1 or not fp[x, y]:
                continue
            if is_navy(gp[x, y]) or (y <= h + 5 and lum(gp[x, y]) < 120):  # hem edge and its shadow are robe, not foot
                continue
            ftp[x, y] = gp[x, y] + (min(fp[x, y], cp[x, y]),)
    # Under the hem the painted ankle continues straight up for 16 px (the hem only lifts ~2 px and swings sideways),
    # so no step between the old leg and the new foot can show; the old pixels below that are dropped.
    lp, ftp = legs.load(), feet.load()
    for x in range(340, 520):
        h = hem.get(x, hem_default)
        row = h + 6
        p = ftp[x, row] if row < H else (0, 0, 0, 0)
        for y in range(h - 16, H):
            if y > h + 1:
                lp[x, y] = (0, 0, 0, 0)
            elif p[3] > 0 and cp[x, y]:
                lp[x, y] = p[:3] + (min(p[3], cp[x, y]),)
        for y in range(h + 2, row):
            if p[3] > 0 and not ftp[x, y][3]:
                ftp[x, y] = p[:3] + (min(p[3], cp[x, y]),)
    legs.alpha_composite(feet)
    legs.save(os.path.join(yk.OUT, "02_legs_socks_shoes.png"))
    grip()
    yk.preview(os.path.join(ROOT, "yukata", "qa", "preview.png"))
    print("wrote 31_yukata_robe.png, 02_legs_socks_shoes.png, qa/preview.png")


if __name__ == "__main__":
    main(sys.argv[1])
