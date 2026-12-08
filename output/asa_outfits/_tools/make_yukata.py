"""Paint the yukata outfit model (output/asa_outfits/yukata) and write its outfit.tsv.

Indigo yukata with sakura on flowing water (ryusui); collar crossed left over right (the long stroke of the "y" runs
from the screen-right shoulder down to screen-left); pink obi with an obijime cord and a sakura obidome; an
ankle-length robe (new mesh) with the okumi overlap edge and a lifted front corner; bare feet in geta; an uchiwa fan
with red goldfish held in the screen-left hand (new mesh that follows the hand through every arm keyform).

The pattern is one canvas-space layer clipped onto every mesh, so flowers line up across sleeves, body and robe and
stay put when the open-palm sleeve swaps in. Fabric on the old meshes keeps the v10 folds (make_outfits / v12 method);
the robe is shaded procedurally (cylinder, leg valley, knee light).

Usage: py _tools/make_yukata.py
"""
import math
import os
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

import make_outfits as mo

m = mo.m
W, H, SS = m.W, m.H, m.SS
NAME = "yukata"
OUT = os.path.join(mo.ROOT, NAME, "source", "assets")
SRC = mo.SRC
CX = m.NECK_CENTER  # 429

# ---------------------------------------------------------------- palette (dark at s=0.6, mid at 1.0, light at 1.3)
YK = ((12, 18, 46), (32, 46, 100), (90, 114, 182))         # indigo
YK_IN = ((6, 9, 24), (18, 25, 58), (52, 66, 118))          # inside the sleeve opening
YK_COLLAR = ((18, 26, 60), (42, 58, 120), (104, 128, 196))  # collar band catches more light
OBI = ((176, 80, 106), (234, 150, 172), (252, 212, 224))
OBI_REV = ((104, 22, 48), (170, 46, 84), (222, 110, 142))   # reverse side shown along the top fold
SKIN = ((214, 158, 144), (250, 216, 204), (255, 238, 230))
WOOD = ((140, 100, 62), (212, 172, 122), (240, 214, 176))
HANAO = ((120, 18, 38), (196, 46, 72), (240, 120, 140))
WATER = (108, 132, 200)
PINK = dict(fill=(248, 190, 206), edge=(212, 108, 138), centre=(220, 84, 118))
WHITE = dict(fill=(253, 247, 249), edge=(200, 166, 184), centre=(234, 128, 158))
CREAM = (246, 236, 222)

# ---------------------------------------------------------------- geometry (canvas px, v10 neutral pose)
OBI_TOP, OBI_BOT = 390, 474  # on the natural waist (centre line); the edges rise a little toward the sides
OBI_L = [(335, 380), (331, 482)]  # straight sides at the waist: the obi must not follow the old cardigan's flare
OBI_R = [(514, 380), (522, 482)]


def obi_y(yc, x):
    return yc - 4.0 * ((x - CX) / 100.0) ** 2


def obi_poly():
    """Soft mask of the obi: curved top/bottom edges, straight sides, slightly rounded lower corners."""
    xl0, xr0 = x_at(OBI_L, OBI_TOP), x_at(OBI_R, OBI_TOP)
    xl1, xr1 = x_at(OBI_L, OBI_BOT), x_at(OBI_R, OBI_BOT)
    top = [(x, obi_y(OBI_TOP, x)) for x in range(int(xl0), int(xr0) + 1, 4)]
    bot = [(x, obi_y(OBI_BOT, x)) for x in range(int(xr1) - 4, int(xl1) + 4, -4)]
    return m.poly_mask([top + [(xr0, obi_y(OBI_TOP, xr0)), (xr1, obi_y(OBI_BOT, xr1) - 4)] + bot
                        + [(xl1, obi_y(OBI_BOT, xl1) - 4)]], blur=0.6)


# Collar bands, V side edge. Top band = wearer's left panel, on top; under band slips under it at the crossing.
TOP_IN = [(451, 204), (449, 222), (441, 246), (431, 270), (420, 296), (410, 322), (402, 350), (398, 368), (395, 384), (392, 402)]
TOP_OUT = [(x + 14, y) for x, y in TOP_IN]
UNDER_IN = [(407, 204), (409, 222), (417, 246), (427, 270)]
UNDER_OUT = [(x - 14, y) for x, y in UNDER_IN]
CROSS_Y = 268

# Robe outline: from under the obi (hidden there) to just above the ankles; legs gap and knees from the v10 legs.
ROBE_L = [(332, 400), (328, 440), (324, 490), (322, 540), (324, 610), (328, 690), (333, 790), (338, 890), (343, 990), (348, 1062)]
ROBE_R = [(521, 400), (528, 440), (532, 490), (533, 540), (531, 610), (527, 690), (521, 790), (514, 890), (506, 990), (498, 1066)]
OKUMI = [(404, OBI_BOT - 6)] + [(404 - 18 * ((y - OBI_BOT) / 616.0) ** 1.2, y) for y in range(OBI_BOT + 20, 1053, 20)] + [(386, 1052)]
HEM_UNDER = [(348, 1062), (370, 1060), (386, 1057)]     # under panel hem, rising a little toward the front
HEM_TOP = [(386, 1052), (420, 1058), (460, 1063), (498, 1066)]  # top panel hem, front corner lifted (tsumaage)

# Feet in geta (ankle span, toe span, big toe on the screen-right side), inside the old shoe coverage.
FEET = (((375, 408), (368, 418), True), ((443, 476), (440, 490), False))

# Fan: grip between the thumb and fingers of the screen-left hand, hanging down-left like the fingers.
GRIP = (241.0, 525.0)  # on the handle line of the Codex grip (_gen/grip)
FAN_TILT = math.radians(13)
HAND_BOX = "215,505,265,565"


def lerp(a, b, t):
    return tuple(int(a[k] + (b[k] - a[k]) * t + 0.5) for k in range(3))


def smooth(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3 - 2 * x)


def x_at(poly, y):
    return m.interp_x(poly, y)


# ---------------------------------------------------------------- pattern

def petal(cx, cy, r, a):
    """One notched sakura petal pointing along angle a, as canvas points."""
    pts = []
    for k in range(10):
        s = 0.06 + 0.89 * k / 9
        w = r * 0.42 * math.sin(math.pi * s * 0.95) ** 0.8
        pts.append((s * r, w))
    side = pts + [(r, 0.13 * r), (0.84 * r, 0.0), (r, -0.13 * r)] + [(x, -y) for x, y in reversed(pts)]
    ca, sa = math.cos(a), math.sin(a)
    return [(cx + x * ca - y * sa, cy + x * sa + y * ca) for x, y in side]


def sakura(d, cx, cy, r, rot, col):
    for i in range(5):
        d.polygon([(x * SS, y * SS) for x, y in petal(cx, cy, r, rot + i * 2 * math.pi / 5)],
                  fill=col["fill"] + (255,), outline=col["edge"] + (255,))
    rc = r * 0.2
    d.ellipse([(cx - rc) * SS, (cy - rc) * SS, (cx + rc) * SS, (cy + rc) * SS], fill=col["centre"] + (255,))
    for i in range(5):
        a = rot + (i + 0.5) * 2 * math.pi / 5
        px, py = cx + math.cos(a) * r * 0.34, cy + math.sin(a) * r * 0.34
        rs = max(0.6, r * 0.06)
        d.ellipse([(px - rs) * SS, (py - rs) * SS, (px + rs) * SS, (py + rs) * SS], fill=(236, 170, 70, 255))


def streams():
    """Flowing-water lines: (list of polylines). Gentle diagonal waves, two strands each."""
    out = []
    for i, y0 in enumerate(range(-200, 1300, 96)):
        ph = i * 1.7
        for off in (0, 5):
            out.append([(x, y0 + 0.32 * x + 11 * math.sin(2 * math.pi * x / 130 + ph) + off) for x in range(100, 780, 4)])
    return out


def pattern(seed=11):
    """Canvas-sized RGBA: water lines and sakura (denser toward the hem), drawn at SS and reduced."""
    random.seed(seed)
    big = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    lines = streams()
    for pts in lines:
        d.line([(x * SS, y * SS) for x, y in pts], fill=WATER + (130,), width=int(1.5 * SS), joint="curve")

    def near_stream(x, y):  # distance to the straight carrier of each stream (the wave is small)
        best = min(abs(y - (pts[0][1] + (x - pts[0][0]) * 0.32)) for pts in lines[::2])
        return math.exp(-(best / 26.0) ** 2)

    placed = []
    tries = 0
    while tries < 26000:
        tries += 1
        x, y = random.uniform(150, 720), random.uniform(150, 1100)
        dens = 0.55 + 0.85 * smooth((y - 640) / 380.0)
        if random.random() > 0.35 * dens * (1.0 + 1.6 * near_stream(x, y)):
            continue
        u = random.random()
        r = random.uniform(11, 14) if u < 0.2 else random.uniform(8, 10.5) if u < 0.65 else random.uniform(5, 7)
        if any((x - a) ** 2 + (y - b) ** 2 < ((r + c) * 1.3) ** 2 for a, b, c, _ in placed):
            continue
        placed.append((x, y, r, "flower"))
    for x, y, r, _ in placed:
        sakura(d, x, y, r, random.uniform(0, 2 * math.pi), PINK if random.random() < 0.55 else WHITE)
    for _ in range(len(placed) // 2):  # loose petals drifting on the water
        x, y = random.uniform(150, 720), random.uniform(150, 1100)
        if any((x - a) ** 2 + (y - b) ** 2 < (c + 6) ** 2 for a, b, c, _ in placed):
            continue
        col = PINK if random.random() < 0.6 else WHITE
        d.polygon([(px * SS, py * SS) for px, py in petal(x, y, random.uniform(4, 6), random.uniform(0, 2 * math.pi))],
                  fill=col["fill"] + (255,), outline=col["edge"] + (255,))
    return big.resize((W, H), Image.LANCZOS)


def shaded(pat, fabric_layer, clip):
    """Pattern clipped to `clip`, darkened in the fabric's folds (fabric luminance relative to its median)."""
    lum = fabric_layer.convert("L")
    vals = sorted(v for v, c in zip(lum.getdata(), clip.getdata()) if c > 200)
    mid = max(8, vals[len(vals) // 2]) if vals else 50
    s = lum.point(lambda v: max(140, min(255, int(v * 235.0 / mid))))
    rgb = ImageChops.multiply(pat.convert("RGB"), Image.merge("RGB", (s, s, s)))
    out = rgb.convert("RGBA")
    out.putalpha(mo.mul(pat.getchannel("A"), clip))
    return out


def composite_keep_alpha(base, layer):
    keep = base.getchannel("A")
    base.alpha_composite(layer)
    base.putalpha(keep)


# ---------------------------------------------------------------- torso: navy top, V of skin, obi

def torso(pat):
    mo.torso(OUT, dict(panels=("smooth", YK), facings=("smooth", YK), opening=("closed",), necklace=False))
    path = os.path.join(OUT, "06_torso_cardigan.png")
    out = m.load(path)
    alpha = out.getchannel("A")
    # The old cardigan facings leave faint vertical folds near the centre: soften them under the collar area.
    # (the lower obi leaves more of the chest open, down to its top edge)
    soft = m.poly_mask([[(356, 230), (502, 230), (506, OBI_TOP + 8), (352, OBI_TOP + 8)]], blur=8)
    blurred = out.filter(ImageFilter.GaussianBlur(3.5))
    out = Image.composite(blurred, out, soft)
    out.putalpha(alpha)

    above_obi = m.poly_mask([[(0, 0), (W, 0)] + [(x, obi_y(OBI_TOP, x) + 2) for x in range(W, -1, -8)]])
    v_skin = m.poly_mask([[(398, 212), (412, 240), (429, 280), (446, 240), (460, 212)]])
    composite_keep_alpha(out, shaded(pat, out, mo.sub(mo.mul(alpha, above_obi), v_skin)))

    # V of skin between the collar bands, continuing the neck's bottom row (the neck mesh covers it above y~235).
    neck = m.load(os.path.join(OUT, "07_face_neck.png")).load()
    row = {x: neck[x, 233][:3] for x in range(380, 480) if neck[x, 233][3] > 200}
    xs = sorted(row)
    skin = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sp = skin.load()
    vp = v_skin.load()
    for y in range(205, 284):
        for x in range(392, 468):
            k = vp[x, y]
            if k:
                base = row[min(max(x, xs[0]), xs[-1])]
                f = 1.0 - 0.06 * smooth((y - 236) / 44.0)
                sp[x, y] = tuple(int(c * f) for c in base) + (k,)
    composite_keep_alpha(out, skin)

    # Obi: hanhaba folded so a deep-rose strip of the reverse shows on top, gold line, tatewaku waves on the pink,
    # round shading toward the sides, cord and obidome.
    obi_shape = obi_poly()
    obi_mask = mo.mul(alpha, obi_shape)
    rev_h = 15
    obi = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    op, mp = obi.load(), obi_mask.load()
    x0, y0, x1, y1 = obi_mask.getbbox()
    for y in range(y0, y1):
        for x in range(x0, x1):
            k = mp[x, y]
            if not k:
                continue
            top = obi_y(OBI_TOP, x)
            v = (y - top) / (OBI_BOT - OBI_TOP)       # 0 top .. 1 bottom
            across = min(1.0, max(0.0, (x - 330) / (530 - 330)))
            s = 0.8 + 0.3 * math.sin(math.pi * across) ** 0.55 - 0.2 * smooth((v - 0.8) / 0.2)
            if y - top < rev_h:
                s += 0.08 * smooth(1 - (y - top) / 4.0)          # lit fold on the very top
                op[x, y] = m.ramp(OBI_REV, s) + (k,)
            else:
                s -= 0.1 * smooth(1 - (y - top - rev_h) / 5.0)   # the fold shades the pink just below it
                op[x, y] = m.ramp(OBI, s) + (k,)
    waves = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    wd = ImageDraw.Draw(waves)
    for i, xc in enumerate(range(312, 548, 15)):
        for side in (-1, 1):
            pts = [((xc + side * (3.2 + 2.6 * math.sin((yy - OBI_TOP) / 9.0 + i))) * SS, yy * SS) for yy in range(OBI_TOP + rev_h + 2, OBI_BOT, 2)]
            wd.line(pts, fill=(255, 236, 242, 70), width=SS)
    waves = waves.resize((W, H), Image.LANCZOS)
    waves.putalpha(mo.mul(waves.getchannel("A"), obi_mask))
    obi.alpha_composite(waves)
    m.stroke(obi, [(x, obi_y(OBI_TOP + rev_h, x)) for x in range(320, 540, 6)], 1.3, (226, 178, 84), alpha=230, clip=obi_mask)
    m.stroke(obi, [(x, obi_y(OBI_BOT - 4, x)) for x in range(320, 540, 6)], 1.0, CREAM, alpha=120, clip=obi_mask)
    for yy in (OBI_TOP, OBI_BOT):
        m.stroke(obi, [(x, obi_y(yy, x)) for x in range(320, 540, 6)], 1.4, OBI_REV[0], alpha=230, clip=obi_mask)
    cord_y = OBI_TOP + 46
    cord = [(x, obi_y(cord_y, x)) for x in range(320, 540, 4)]
    m.stroke(obi, [(x, y + 1.5) for x, y in cord], 6.0, (60, 20, 40), alpha=90, clip=obi_mask)   # shadow
    m.stroke(obi, cord, 5.0, (176, 44, 84), clip=obi_mask)
    ticks = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    td = ImageDraw.Draw(ticks)
    for x in range(322, 538, 4):
        y = obi_y(cord_y, x)
        td.line([((x - 1.5) * SS, (y + 2) * SS), ((x + 1.5) * SS, (y - 2) * SS)], fill=(246, 172, 192, 210), width=SS)
    ticks = ticks.resize((W, H), Image.LANCZOS)
    ticks.putalpha(mo.mul(ticks.getchannel("A"), obi_mask))
    obi.alpha_composite(ticks)
    dome = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    dd = ImageDraw.Draw(dome)
    sakura(dd, CX, obi_y(cord_y, CX), 9.5, -math.pi / 2, dict(fill=(250, 214, 224), edge=(150, 156, 170), centre=(232, 188, 80)))
    dd.ellipse([(CX - 4.5) * SS, (cord_y - 8.5) * SS, (CX - 1.5) * SS, (cord_y - 5.5) * SS], fill=(255, 255, 255, 200))
    obi.alpha_composite(dome.resize((W, H), Image.LANCZOS))
    out.alpha_composite(obi)

    # Nothing of the old cardigan below the obi; a soft obi shadow falls on the robe there.
    above = m.poly_mask([[(0, 0), (W, 0)] + [(x, obi_y(OBI_TOP + 6, x)) for x in range(W, -1, -8)]])
    keep = mo.mul(alpha, ImageChops.lighter(above, obi_shape))
    xl, xr = OBI_L[1][0] + 4, OBI_R[1][0] - 4
    shadow_band = m.poly_mask([[(x, obi_y(OBI_BOT, x)) for x in range(xl, xr + 1, 4)]
                               + [(x, obi_y(OBI_BOT, x) + 8) for x in range(xr, xl - 1, -4)]], blur=1.5)
    sb = shadow_band.load()
    fade = Image.new("L", (W, H), 0)
    fp = fade.load()
    for x in range(W):
        yb = obi_y(OBI_BOT, x)
        for y in range(int(yb), int(yb) + 9):
            if 0 <= y < H and sb[x, y]:
                fp[x, y] = int(95 * (1 - (y - yb) / 8.0) * sb[x, y] / 255)
    shadow = Image.new("RGBA", (W, H), (8, 10, 26, 255))
    final_alpha = ImageChops.lighter(keep, mo.mul(fade, alpha))
    shadow.putalpha(mo.mul(fade, alpha))
    base = out.copy()
    base.putalpha(keep)
    base = Image.alpha_composite(shadow, base)
    base.putalpha(final_alpha)
    base.save(path)


# ---------------------------------------------------------------- sleeves

def is_skin(p):
    h, s, v = m.hsv(p)
    return p[3] > 100 and 0.018 <= h < 0.11 and 0.08 < s < 0.42 and v > 0.6  # the rose knit sits at h ~0.0


def arms(pat):
    """Yukata sleeves reach the wrist: the old ribbed cuff becomes the sleeve's wide open end, with the dark inside
    showing along its lower edge, so no bare forearm shows. The fan hand (04) loses its open hand: the gripping hand
    mesh 33_fan_grip takes its place. In the open-palm meshes (22/23) the sleeve end covers the palm's wrist, as the
    cuff did in v10, and the skin seen inside the old cuff turns into the dark inside of the sleeve."""
    mo.arms(OUT, dict(sleeve=("smooth", YK), cuff=("smooth", YK), cuff_line=YK[1]))
    for name, cfg in m.ARMS.items():
        path = os.path.join(OUT, name + ".png")
        out = m.load(path)
        src = m.load(os.path.join(SRC, "src_%s.png" % name))
        alpha = out.getchannel("A")
        x0, y0, x1, y1 = alpha.getbbox()

        def above(line):
            return m.poly_mask([[(x0 - 20, y0 - 20), (x1 + 20, y0 - 20), (x1 + 20, line[-1][1])] + line[::-1] + [(x0 - 20, line[0][1])]])
        sleeve = mo.mul(alpha, above(cfg["bottom"]))
        band = mo.mul(alpha, mo.sub(above(cfg["bottom"]), above(cfg["top"])))
        composite_keep_alpha(out, shaded(pat, out, sleeve.filter(ImageFilter.MinFilter(3))))
        op, sp, bp = out.load(), src.load(), band.load()
        bx = band.getbbox()
        if bx:
            for y in range(bx[1], bx[3]):
                for x in range(bx[0], bx[2]):
                    if bp[x, y] > 128 and is_skin(sp[x, y]):
                        op[x, y] = YK_IN[0] + (op[x, y][3],)
        edge = cfg["bottom"] if cfg["bottom"][0][1] != cfg["bottom"][-1][1] or cfg["bottom"][0][1] < y1 else None
        if edge:  # the open end: dark inside along the lower edge, a lit rim just above it
            # 5 px of inside: with the forearm raised the end faces the viewer and a thinner lip read as a flat cut
            m.stroke(out, [(x, y - 2.5) for x, y in edge], 5.0, YK_IN[0], alpha=235, clip=sleeve)
            m.stroke(out, [(x, y - 6.0) for x, y in edge], 1.3, YK[2], alpha=140, clip=sleeve)
        if name == "04_arm_R":  # the open hand goes; the gripping hand mesh replaces it
            # The 3 px kept below the sleeve line held the old hand's wrist skin: hidden by the fist at rest, but a
            # salmon fringe along the opening once the raised fist is drawn in front. Paint it the sleeve's inside.
            lip = mo.mul(alpha, mo.sub(above([(x, y + 3) for x, y in cfg["bottom"]]), above(cfg["bottom"])))
            lp, op = lip.load(), out.load()
            lx = lip.getbbox()
            for y in range(lx[1], lx[3]):
                for x in range(lx[0], lx[2]):
                    if lp[x, y]:
                        op[x, y] = YK_IN[0] + (op[x, y][3],)
            out.putalpha(mo.mul(alpha, above([(x, y + 3) for x, y in cfg["bottom"]])))
        out.save(path)
    path = os.path.join(OUT, "26_shoulder_fill.png")
    out = m.load(path)
    composite_keep_alpha(out, shaded(pat, out, out.getchannel("A")))
    out.save(path)


# Tamoto: the hanging part of each sleeve, a panel behind the forearm reaching below the wrist (seen edge-on from the
# front it is only a little wider than the arm). New meshes that follow the forearm, hang by gravity, sway by physics.
# The top edge tucks 8 px up under the forearm, with rounded corners: square ones poked out behind the elbow as a tab
# when the panel counter-rotates against a raised arm. The hem is ~10 px narrower than the middle, so the panel tapers
# like cloth hanging from the elbow instead of reading as a stiff board.
TAMOTO = {
    # The fan side's outer hem corner sits ~6 px higher and rounder than the other sleeve's: two identical level hems
    # looked stamped.
    "34_tamoto_R": [(270, 392), (310, 392), (326, 406), (331, 470), (332, 540), (327, 582), (318, 594), (298, 597),
                    (272, 596), (250, 592), (238, 585), (232, 575), (230, 520), (240, 452), (252, 405)],
    "35_tamoto_L": [(532, 392), (572, 392), (590, 405), (602, 452), (612, 520), (611, 582), (605, 592), (592, 597),
                    (544, 597), (524, 594), (515, 582), (510, 540), (511, 470), (515, 406)],
}
TAMOTO_TOP, TAMOTO_HEM = 392, 597
# The left arm swaps to the open-palm sleeve (23) from ParamPalmL 0.5, and the original arm's deformer hides its whole
# subtree there: a twin tamoto follows the open-palm sleeve, so exactly one of the two is visible.
TAMOTO["36_tamoto_L_open"] = TAMOTO["35_tamoto_L"]
TAMOTO_BOX = {"34_tamoto_R": "236,400,330,505", "35_tamoto_L": "512,400,612,505", "36_tamoto_L_open": "512,400,612,505"}


def tamoto(pat):
    for name, poly in TAMOTO.items():
        mask = m.poly_mask([poly])
        out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        op, mp = out.load(), mask.load()
        x0, y0, x1, y1 = mask.getbbox()
        right = name.endswith("R")
        inner = max(x for x, _ in poly) if right else min(x for x, _ in poly)   # the side toward the body
        out_dir = -1 if right else 1                     # toward the outer edge
        # Two folds start in the elbow overlap and open out toward the hem, fading as they go (top x, hem x).
        folds = [(inner + out_dir * 31, inner + out_dir * 46), (inner + out_dir * 56, inner + out_dir * 81)]
        hem = {x: max((y for y in range(y0, y1) if mp[x, y]), default=y1) for x in range(x0, x1)}  # per column
        for y in range(y0, y1):
            t = (y - TAMOTO_TOP) / float(TAMOTO_HEM - TAMOTO_TOP)
            for x in range(x0, x1):
                k = mp[x, y]
                if not k:
                    continue
                s = 0.98 - 0.22 * (1 - smooth((y - TAMOTO_TOP) / 100.0))             # in the arm's shadow up top
                s -= 0.12 * math.exp(-((x - inner) / 14.0) ** 2)                      # the fold toward the body
                s += 0.03 * math.sin(x / 6.5 + y / 90.0) * smooth((y - 470) / 80.0)    # soft vertical folds
                s += 0.06 * math.exp(-((y - (hem[x] - 9)) / 5.0) ** 2)                 # rolled lower edge
                for xt, xb in folds:
                    dx = (x - (xt + (xb - xt) * t)) * out_dir
                    amp = (1.0 - 0.5 * t) * smooth((y - TAMOTO_TOP - 8) / 24.0)
                    s += amp * (-0.2 * math.exp(-(dx / 2.8) ** 2) + 0.1 * math.exp(-((dx - 4.5) / 3.4) ** 2))
                op[x, y] = m.ramp(YK, s) + (k,)
        composite_keep_alpha(out, shaded(pat, out, mask.filter(ImageFilter.MinFilter(3))))
        bottom = [(x, y) for x, y in poly if y >= TAMOTO_HEM - 17]  # the hem with its rounded corners
        m.stroke(out, sorted(bottom), 1.6, YK[0], alpha=220, clip=mask)
        m.outline(out, 0.6)
        out.save(os.path.join(OUT, name + ".png"))


# ---------------------------------------------------------------- robe (new mesh)

def robe(pat):
    hem = HEM_UNDER + HEM_TOP[:1] + HEM_TOP[1:]
    outline = ROBE_L + hem[1:-1] + ROBE_R[::-1]
    mask = m.poly_mask([outline])
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    op, mp = out.load(), mask.load()
    x0, y0, x1, y1 = mask.getbbox()
    shade = Image.new("L", (W, H), 0)
    shp = shade.load()
    for y in range(y0, y1):
        lx, rx = x_at(ROBE_L, y), x_at(ROBE_R, y)
        xg = 418 + (y - 640) * 0.025                  # gap between the legs
        gap_w = smooth((y - 610) / 160.0)
        for x in range(x0, x1):
            k = mp[x, y]
            if not k:
                continue
            t = (x - lx) / max(1.0, rx - lx)
            s = 0.74 + 0.40 * max(0.0, math.sin(math.pi * min(1.0, max(0.0, t)))) ** 0.6 - 0.05 * (t - 0.42)
            s -= 0.15 * gap_w * math.exp(-((x - xg) / 9.0) ** 2)
            for kx in (375, 456):                      # light down the front of each leg
                s += 0.07 * gap_w * math.exp(-((x - kx) / 18.0) ** 2) * math.exp(-((y - 860) / 170.0) ** 2)
            s += 0.035 * math.sin((x * 0.6 + y) / 23.0) * smooth((560 - y) / 120.0)   # drape under the obi
            op[x, y] = m.ramp(YK, s) + (k,)
            shp[x, y] = max(0, min(255, int(s * 180)))
    # Hem: a darker turned-up edge and a light fold line just above it.
    hem_line = HEM_UNDER + HEM_TOP
    m.stroke(out, [(x, y - 3.5) for x, y in hem_line], 1.2, YK[2], alpha=120, clip=mask)
    m.stroke(out, [(x, y - 0.8) for x, y in hem_line], 2.2, YK[0], alpha=200, clip=mask)

    # Pattern: the top panel continues the body pattern; the under panel (left of the okumi) is offset.
    left = m.poly_mask([ROBE_L[:1] + [(p[0], p[1]) for p in OKUMI] + [(386, 1062), (300, 1070), (300, 400)]])
    under = mo.mul(mask, left)
    top = mo.sub(mask, under)
    composite_keep_alpha(out, shaded(pat, out, top))
    composite_keep_alpha(out, shaded(ImageChops.offset(pat, 41, 29), out, under))

    # Okumi: the top panel's edge casts a soft shadow on the under panel.
    sh = Image.new("RGBA", (W, H), (4, 6, 18, 0))
    band = m.poly_mask([[(x - 7, y) for x, y in OKUMI][::-1] + [(x, y) for x, y in OKUMI]], blur=2.5)
    sh.putalpha(mo.mul(mo.mul(band, under), Image.new("L", (W, H), 120)))
    composite_keep_alpha(out, sh)
    m.stroke(out, OKUMI, 1.5, YK[0], alpha=235, clip=mask)
    m.stroke(out, [(x + 2, y) for x, y in OKUMI], 1.0, YK[2], alpha=90, clip=top)
    m.outline(out, 0.6)
    out.save(os.path.join(OUT, "31_yukata_robe.png"))


# ---------------------------------------------------------------- collar (overlay above the neck)

def collar():
    top_band = TOP_IN + TOP_OUT[::-1]
    under_band = UNDER_IN + [(UNDER_OUT[-1][0] + 6, UNDER_OUT[-1][1] + 10)] + UNDER_OUT[::-1]
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    # Shadow of the bands on the skin of the V.
    sh = Image.new("RGBA", (W, H), (60, 26, 30, 0))
    sm = m.poly_mask([[(x - 3, y + 1) for x, y in TOP_IN] + [(x + 4, y) for x, y in TOP_IN[::-1]],
                      [(x + 3, y + 1) for x, y in UNDER_IN] + [(x - 4, y) for x, y in UNDER_IN[::-1]]], blur=2.0)
    sh.putalpha(sm.point(lambda v: v * 70 // 255))
    out.alpha_composite(sh)
    out.alpha_composite(m.shaded_shape([under_band], YK_COLLAR, outline_color=YK[0]))
    # Inner collar (han-eri): a thin cream edge inside the V, above the crossing.
    m_clip = m.poly_mask([[(0, 0), (W, 0), (W, CROSS_Y + 2), (0, CROSS_Y + 2)]])
    for line, dx in ((UNDER_IN, 1.6), (TOP_IN, -1.6)):
        layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        mo.free_stroke(layer, [(x + dx, y) for x, y in line], 2.6, CREAM)
        layer.putalpha(mo.mul(layer.getchannel("A"), m_clip))
        out.alpha_composite(layer)
    out.alpha_composite(m.shaded_shape([top_band], YK_COLLAR, outline_color=YK[0]))
    # A fold highlight along each band.
    for line, dx in ((TOP_IN, 6), (UNDER_IN, -6)):
        pts = [(x + dx, y) for x, y in line]
        layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        m.stroke(layer, pts, 1.2, YK_COLLAR[2], alpha=110)
        out.alpha_composite(layer)
    # The band fades into the obi at the bottom (the obi on the torso is drawn under this overlay).
    fade = Image.new("L", (W, H), 255)
    fd = ImageDraw.Draw(fade)
    for y in range(OBI_TOP - 2, H):
        fd.line([(0, y), (W, y)], fill=0)
    out.putalpha(mo.mul(out.getchannel("A"), fade))
    out.save(os.path.join(OUT, "30_yukata_collar.png"))


# ---------------------------------------------------------------- legs: bare ankles, feet in geta

def spans(ap, y, thresh=128):
    """Opaque runs (x0, x1) of an alpha row."""
    out, run = [], None
    for x in range(W):
        if ap[x, y] > thresh and run is None:
            run = x
        elif ap[x, y] <= thresh and run is not None:
            out.append((run, x - 1))
            run = None
    return out


def feet():
    src = m.load(os.path.join(SRC, "src_02_legs_socks_shoes.png"))
    out = src.copy()
    alpha = src.getchannel("A")
    # The sock frills and bows flare out of the leg: taper each leg straight from above the socks to the slim ankle
    # of the new foot, so nothing lumpy shows when the hem swings.
    ap = alpha.load()
    top = [(a, b) for a, b in spans(ap, 905)]
    assert len(top) == 2, top
    trim = Image.new("L", (W, H), 255)
    tp = trim.load()
    for y in range(906, 1048):
        t = smooth((y - 905) / 142.0)
        legs = [(a0 + (f[0][0] - a0) * t - 0.5, b0 + (f[0][1] - b0) * t + 0.5) for (a0, b0), f in zip(top, FEET)]
        for x in range(W):
            if not any(a <= x <= b for a, b in legs):
                tp[x, y] = 0
    alpha = mo.mul(alpha, trim)
    out.putalpha(alpha)
    socks = mo.mul(alpha, m.poly_mask([[(0, 900), (W, 900), (W, 1047), (0, 1047)]]))
    m.fabric(src, socks, SKIN, out, radius=6.0, detail=0.2)   # hidden by the robe; bare skin if the hem swings
    shoes = m.poly_mask([[(0, 1047), (W, 1047), (W, H), (0, H)]])
    out.putalpha(mo.sub(alpha, shoes))
    big = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)

    def P(pts):
        return [(x * SS, y * SS) for x, y in pts]

    for ankle, toes, big_toe_right in FEET:
        a0, a1 = ankle
        t0, t1 = toes
        # Geta: sole (top face hidden behind the foot), front face of the sole, one tooth below.
        s0, s1 = t0 - 4, t1 + 4
        d.rounded_rectangle([s0 * SS, 1110 * SS, s1 * SS, 1122 * SS], radius=3 * SS, fill=WOOD[1] + (255,), outline=WOOD[0] + (255,), width=SS)
        d.rectangle([(s0 + 1) * SS, 1110 * SS, (s1 - 1) * SS, 1113 * SS], fill=WOOD[2] + (255,))
        for gy in (1115.5, 1118.5):
            d.line(P([(s0 + 3, gy), (s1 - 3, gy + 0.6)]), fill=WOOD[0] + (90,), width=max(1, SS // 2))
        tx0, tx1 = s0 + 10, s1 - 10
        d.rectangle([tx0 * SS, 1122 * SS, tx1 * SS, 1131 * SS], fill=lerp(WOOD[0], WOOD[1], 0.45) + (255,), outline=WOOD[0] + (255,), width=SS)
    geta = big.resize((W, H), Image.LANCZOS)
    skin_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    deco = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    dd = ImageDraw.Draw(deco)
    for ankle, toes, big_toe_right in FEET:
        a0, a1 = ankle
        t0, t1 = toes
        # Foot seen from the front: ankle widening to the toes; round shading, lit instep, shadow under the hem.
        foot = ([(a0, 1036), (a1, 1036)] + m.bezier((a1, 1036), (a1 + 1, 1072), (t1, 1086), (t1, 1104))
                + [(t1 - 2, 1110), (t0 + 2, 1110)] + m.bezier((t0, 1104), (t0, 1086), (a0 - 1, 1072), (a0, 1036)))
        fm = m.poly_mask([foot])
        fp, sp_ = fm.load(), skin_layer.load()
        for y in range(1036, 1112):
            for x in range(t0 - 2, t1 + 3):
                k = fp[x, y]
                if not k:
                    continue
                half = max(8.0, ((a1 - a0) + ((t1 - t0) - (a1 - a0)) * smooth((y - 1050) / 50.0)) / 2.0)
                u = (x - (a0 + a1 + (t0 + t1 - a0 - a1) * smooth((y - 1050) / 50.0)) / 2.0) / half
                s = 1.0 - 0.16 * u * u + 0.05 * math.exp(-((y - 1090) / 10.0) ** 2) - 0.2 * smooth((1066 - y) / 14.0)
                sp_[x, y] = m.ramp(SKIN, s) + (k,)
        # Toes: soft separations and small nails along the front edge (big toe on the inner side).
        widths = [7, 8, 8.5, 9, 13] if big_toe_right else [13, 9, 8.5, 8, 7]
        x = t0 + 1
        for i, w in enumerate(widths):
            if i:
                dd.line(P([(x, 1103), (x, 1110)]), fill=SKIN[0] + (110,), width=max(1, SS // 2))
            nail_w = w * 0.45
            cxn = x + w / 2.0
            dd.ellipse([(cxn - nail_w / 2) * SS, 1104.5 * SS, (cxn + nail_w / 2) * SS, 1108 * SS], fill=(246, 204, 206, 200))
            x += w * (t1 - t0 - 2) / sum(widths)
        dd.line(P(foot + [foot[0]])[2:], fill=SKIN[0] + (150,), width=max(1, SS // 2))
        # Hanao: inverted V from the toe thong (between big and second toe) to both sides of the instep.
        thong_x = t1 - 13 * (t1 - t0 - 2) / sum(widths) - 1 if big_toe_right else t0 + 13 * (t1 - t0 - 2) / sum(widths) + 1
        thong = (thong_x, 1104)
        for side in ((t0 + 1, 1093), (t1 - 1, 1093)):
            dd.line(P([thong, side]), fill=HANAO[1] + (255,), width=int(4.2 * SS))
            dd.line(P([(thong[0], thong[1] - 1.4), (side[0], side[1] - 1.4)]), fill=HANAO[2] + (190,), width=int(1.1 * SS))
        dd.ellipse([(thong[0] - 2.4) * SS, (thong[1] - 2.4) * SS, (thong[0] + 2.4) * SS, (thong[1] + 2.4) * SS], fill=HANAO[0] + (255,))
    layer = geta
    layer.alpha_composite(skin_layer)
    layer.alpha_composite(deco.resize((W, H), Image.LANCZOS))
    layer.putalpha(mo.mul(layer.getchannel("A"), alpha))   # stay inside the old mesh coverage
    out.alpha_composite(layer)
    out.save(os.path.join(OUT, "02_legs_socks_shoes.png"))


# ---------------------------------------------------------------- uchiwa (new mesh following the hand)

def fan():
    x0, y0, x1, y1 = 130, 470, 320, 700           # canvas region the fan lives in
    big = Image.new("RGBA", ((x1 - x0) * SS, (y1 - y0) * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    ca, sa = math.cos(FAN_TILT), math.sin(FAN_TILT)

    def T(px, py):  # fan frame (handle along +y from the grip) -> big image px
        cx = GRIP[0] + px * ca - py * sa
        cy = GRIP[1] + px * sa + py * ca
        return ((cx - x0) * SS, (cy - y0) * SS)

    def poly(pts):
        return [T(x, y) for x, y in pts]

    c = (0.0, 100.0)
    rx, ry = 52.0, 47.0
    leaf = []
    for i in range(72):
        a = 2 * math.pi * i / 72
        yy = math.sin(a) * ry * (0.9 if math.sin(a) < 0 else 1.0)
        leaf.append((c[0] + math.cos(a) * rx, c[1] + yy))
    # Handle (bamboo) under the paper.
    hw = 3.2
    d.polygon(poly([(-hw, -16), (hw, -16), (hw, 58), (-hw, 58)]), fill=(206, 166, 108, 255), outline=(150, 112, 64, 255))
    d.line(poly([(-hw + 1.2, -15), (-hw + 1.2, 56)]), fill=(232, 202, 150, 255), width=SS)
    for ny in (4, 30):
        d.line(poly([(-hw, ny), (hw, ny)]), fill=(140, 100, 56, 255), width=SS)
    d.ellipse([*T(-hw - 0.6, -19), *T(hw + 0.6, -13)], fill=(170, 128, 76, 255))
    # Paper leaf, ribs, rim.
    d.polygon(poly(leaf), fill=(252, 250, 244, 255))
    neck = (0.0, 56.0)
    for i in range(29):
        a = math.radians(-160 + i * (140 / 28.0) + 90)
        end = (c[0] + math.cos(a - math.pi) * rx * 1.05, c[1] - math.sin(a - math.pi) * ry * 1.05)
        d.line(poly([neck, end]), fill=(214, 196, 166, 80), width=max(1, SS // 2))
    # Water ripples and bubbles.
    for cxr, cyr, r in ((-18, 128, 16), (20, 84, 12), (8, 132, 24)):
        pts = [(cxr + math.cos(a) * r, cyr + math.sin(a) * r * 0.45) for a in [math.pi * (0.1 + 0.8 * k / 20) for k in range(21)]]
        d.line(poly(pts), fill=(118, 170, 222, 190), width=int(1.4 * SS))
    for bx, by, br in ((24, 70, 2.4), (30, 62, 1.6), (27, 55, 1.2)):
        d.ellipse([*T(bx - br, by - br), *T(bx + br, by + br)], outline=(118, 170, 222, 220), width=max(1, SS // 2))

    def goldfish(fx, fy, ang, size, body, tail):
        cs, sn = math.cos(ang), math.sin(ang)

        def F(px, py):
            return (fx + (px * cs - py * sn) * size, fy + (px * sn + py * cs) * size)
        tail_pts = [F(-6, 0)] + [F(-6 - 9 * math.cos(t), 7 * math.sin(t) * (1 + 0.3 * math.sin(3 * t))) for t in [math.pi * (-0.5 + k / 24) for k in range(25)]]
        d.polygon(poly(tail_pts), fill=tail + (190,))
        for k in (-0.3, 0.0, 0.3):
            d.line(poly([F(-6, 0), F(-14, k * 14)]), fill=body + (150,), width=max(1, SS // 2))
        bpts = [F(math.cos(t) * 8, math.sin(t) * 4.6) for t in [2 * math.pi * k / 30 for k in range(30)]]
        d.polygon(poly(bpts), fill=body + (255,))
        d.polygon(poly([F(math.cos(t) * 5, 1.2 + math.sin(t) * 2.4) for t in [math.pi * k / 12 for k in range(13)]]), fill=(250, 196, 150, 255))
        d.polygon(poly([F(-1, -4), F(2, -8.5), F(4, -4)]), fill=tail + (220,))   # dorsal fin
        e = F(5, -1.5)
        d.ellipse([*T(e[0] - 1.1, e[1] - 1.1), *T(e[0] + 1.1, e[1] + 1.1)], fill=(20, 20, 24, 255))
        h = F(4, -3)
        d.ellipse([*T(h[0] - 0.8, h[1] - 0.8), *T(h[0] + 0.8, h[1] + 0.8)], fill=(255, 255, 255, 230))

    goldfish(-14, 104, math.radians(-30), 1.55, (224, 62, 46), (238, 104, 72))
    goldfish(18, 118, math.radians(200), 1.25, (236, 112, 52), (246, 150, 92))
    for px, py, r, a in ((-30, 78, 5, 0.6), (30, 140, 4.5, 2.4)):
        d.polygon(poly(petal(px, py, r, a)), fill=PINK["fill"] + (255,), outline=PINK["edge"] + (255,))
    d.line(poly(leaf + [leaf[0]]), fill=YK[1] + (255,), width=int(2.6 * SS))
    d.line(poly([neck, (-12, 60), (-26, 64)]), fill=(150, 112, 64, 200), width=max(1, SS // 2))
    d.line(poly([neck, (12, 60), (26, 64)]), fill=(150, 112, 64, 200), width=max(1, SS // 2))
    region = big.resize((x1 - x0, y1 - y0), Image.LANCZOS)
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    out.alpha_composite(region, (x0, y0))
    out.save(os.path.join(OUT, "32_uchiwa.png"))


# ---------------------------------------------------------------- outfit.tsv, preview

GRIP_PIVOT = (243, 487)  # canvas: centre of the wrist at the fan sleeve's open end (ARMS 04 bottom y 486)

STEPS = [
    "# yukata: written by _tools/make_yukata.py; run 'Asa Outfit / 2 Apply outfit step' until DONE, saving between runs",
    "remove\t03_skirt", "remove\t27_skirt_front_panel", "remove\t28_thigh_extension",
    "order\t02_legs_socks_shoes\t496",
    "retexture\t07_face_neck\t-",
    "retexture\t05_arm_L\t-", "retexture\t04_arm_R\t-", "retexture\t06_torso_cardigan\t-", "retexture\t26_shoulder_fill\t-",
    "retexture\t22_cuff_L_join\tParamPalmL=1", "retexture\t23_sleeve_L_open\tParamPalmL=1",
    # The waving hand repainted by Codex (relaxed fingers, wrist continued under the sleeve end); yukata_from_gen.py.
    "retexture\t21_palm_L_front\tParamPalmL=1",
    "retexture\t02_legs_socks_shoes\t-",
    # Draw orders: legs 496 < robe 497 < tamoto 498 < fan 499 < grip 500 (behind the sleeve end it leaves, which was
    # created earlier at the same order) < collar 502; the raised fan/grip go to 504/505, in front of the hair.
    "overlay\t31_yukata_robe\t31_yukata_robe.png\t497\tLower Body Warp\t02_legs_socks_shoes\t10\t26",
    "sway\t31_yukata_robe\tParamSkirt\t12\t600",
    "overlay\t30_yukata_collar\t30_yukata_collar.png\t502\tBreath\t06_torso_cardigan\t6\t8",
    # Raised hand (ElbowR 1) points the fan out sideways; the twist turns it upright beside the face. 43 deg, not 50:
    # at 50 the handle stood steeper than the forearm and the wrist read as bent back sharply. The turn pivots on the
    # wrist where it leaves the sleeve (GRIP_PIVOT): about the old hand's vertices 20 px lower, the raised fist swung
    # ~14 px off the sleeve opening.
    "follow\t32_uchiwa\t32_uchiwa.png\t499\t04_arm_R\t6\t9\t%s\tParamElbowR:0.6:504\tParamElbowR:0.5:1:43\tpivot=%d,%d"
    % ((HAND_BOX,) + GRIP_PIVOT),
    # The hand gripping the handle, in front of the fan; same transform as the fan, so they move as one.
    "follow\t33_fan_grip\t33_fan_grip.png\t500\t04_arm_R\t5\t6\t%s\tParamElbowR:0.6:505\tParamElbowR:0.5:1:43\tpivot=%d,%d"
    % ((HAND_BOX,) + GRIP_PIVOT),
    # counter: the upper-arm rotation (ArmR/ArmL) turns the whole arm subtree; undoing 0.85 of it keeps the sleeve
    # hanging when the arm swings out (Wave raises ArmL to 0.65). Keys sit where the motions go.
    "follow\t34_tamoto_R\t34_tamoto_R.png\t498\t04_arm_R\t6\t10\t%s\t-\t-\tgravity=0.85\tsway=ParamTamotoR:14\tcounter=ParamArmR:-1:-0.3:0:1"
    % TAMOTO_BOX["34_tamoto_R"],
    "follow\t35_tamoto_L\t35_tamoto_L.png\t498\t05_arm_L\t6\t10\t%s\t-\t-\tgravity=0.85\tsway=ParamTamotoL:14\tcounter=ParamArmL:-1:0:0.5:1"
    % TAMOTO_BOX["35_tamoto_L"],
    "follow\t36_tamoto_L_open\t36_tamoto_L_open.png\t498\t23_sleeve_L_open\t6\t10\t%s\t-\t-\tgravity=0.85\tsway=ParamTamotoL:14"
    "\tcounter=ParamArmL:-1:0:0.5:1" % TAMOTO_BOX["36_tamoto_L_open"],
]


def preview(path):
    """Approximate neutral composite: old clothes cleared, new layers in draw order, hair front on top."""
    base = Image.new("RGBA", (W, H), (250, 247, 250, 255))
    old = m.load(os.path.join(SRC, "before_neutral.png"))
    cleared = Image.new("L", (W, H), 0)
    for n in ("06_torso_cardigan", "03_skirt", "27_skirt_front_panel", "28_thigh_extension", "02_legs_socks_shoes",
              "04_arm_R", "05_arm_L", "26_shoulder_fill"):
        cleared = ImageChops.lighter(cleared, m.load(os.path.join(SRC, "src_%s.png" % n)).getchannel("A"))
    keep = mo.sub(old.getchannel("A"), cleared)
    old.putalpha(keep)
    base.alpha_composite(old)
    for n in ("02_legs_socks_shoes", "31_yukata_robe", "34_tamoto_R", "35_tamoto_L", "32_uchiwa", "06_torso_cardigan",
              "04_arm_R", "05_arm_L", "33_fan_grip", "26_shoulder_fill"):
        if os.path.exists(os.path.join(OUT, n + ".png")):
            base.alpha_composite(m.load(os.path.join(OUT, n + ".png")))
    nk = m.load(os.path.join(OUT, "07_face_neck.png"))
    base.alpha_composite(nk.crop((0, 180, W, H)), (0, 180))
    base.alpha_composite(m.load(os.path.join(OUT, "30_yukata_collar.png")))
    base.alpha_composite(m.load(os.path.join(SRC, "src_18_hair_front.png")))
    base.save(path)


def main():
    os.makedirs(OUT, exist_ok=True)
    pat = pattern()
    m.neck(SRC, OUT)
    arms(pat)
    tamoto(pat)
    torso(pat)
    mo.match_shoulder_fill(OUT)
    robe(pat)
    collar()
    feet()
    fan()
    with open(os.path.join(mo.ROOT, NAME, "outfit.tsv"), "w", encoding="utf-8") as f:
        f.write("\n".join(STEPS) + "\n")
    listed = {s.split("\t")[1] for s in STEPS if s.startswith(("retexture", "overlay", "follow"))}
    for f in os.listdir(OUT):
        assert Image.open(os.path.join(OUT, f)).size == (W, H), f
        assert f[:-4] in listed, "unlisted asset " + f
    missing = listed - {f[:-4] for f in os.listdir(OUT)}
    assert missing <= {"33_fan_grip", "21_palm_L_front"}, "missing assets %s" % missing   # cut by yukata_from_gen.py
    os.makedirs(os.path.join(mo.ROOT, NAME, "qa"), exist_ok=True)
    preview(os.path.join(mo.ROOT, NAME, "qa", "preview.png"))
    print("yukata assets:", len(listed))


if __name__ == "__main__":
    main()
