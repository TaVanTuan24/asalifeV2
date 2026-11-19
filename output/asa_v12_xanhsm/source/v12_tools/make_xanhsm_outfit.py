"""Paint Asa's Xanh SM uniform (open teal jacket over a teal polo) from isolated neutral renders of the v10 meshes.

Inputs, canvas 864x1152, from the plugin action "1 Render outfit sources": <assets>/src/src_<mesh>.png
Outputs in <assets>, canvas sized, read by "2 Apply Xanh SM outfit":
  06_torso_cardigan.png  jacket panels + front facings with zipper tape, black hem, pocket slits, chest logo; polo in the opening
  04_arm_R.png, 05_arm_L.png  teal sleeves, black ribbed cuffs, "XANH SM" down the forearm; hands untouched
  23_sleeve_L_open.png, 22_cuff_L_join.png  the same for the open-palm left sleeve pieces (painted at ParamPalmL = 1)
  07_face_neck.png       turtleneck replaced by neck skin (the polo collar covers its base)
  26_shoulder_fill.png   teal
  29_jacket_hood.png     mustard hood lining + back of the polo collar, behind the neck
  30_polo_collar.png     front polo collar flaps with white tipping, over the neck
Fabric shading keeps the old folds: luminance is averaged per region (knit grooves, outlines, bows and buttons are left
out of the average), normalised by the region's median and mapped onto a 3-stop colour ramp.

Usage: python make_xanhsm_outfit.py <v12_assets_dir>
"""
import colorsys
import math
import os
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

W, H = 864, 1152
SS = 4  # supersampling for drawn shapes

# Colour ramps: (dark at s=0.6, mid at s=1.0, light at s=1.3)
TEAL = ((14, 92, 92), (42, 178, 166), (140, 226, 214))
POLO = ((38, 128, 134), (104, 198, 197), (190, 240, 236))
BLACK = ((16, 18, 22), (38, 42, 48), (96, 102, 110))
MUSTARD = ((150, 96, 24), (218, 164, 58), (246, 210, 120))
WHITE = (246, 246, 242)
YELLOW = (242, 208, 30)
ORANGE = (240, 160, 40)

# Torso regions, canvas px (measured on src_06_torso_cardigan.png).
PL_OUT = [(369, 205), (372, 250), (383, 300), (386, 340), (383, 380), (380, 420), (379, 460), (378, 520), (377, 576)]
PL_IN = [(389, 205), (395, 250), (402, 300), (405, 340), (404, 380), (403, 420), (402, 460), (401, 520), (400, 576)]
PR_IN = [(467, 205), (460, 250), (452, 300), (446, 340), (443, 380), (442, 420), (442, 460), (441, 520), (441, 576)]
PR_OUT = [(487, 205), (482, 250), (474, 300), (468, 340), (466, 380), (465, 420), (464, 460), (464, 520), (464, 576)]
HEM_Y = 529
BOWS = [(310, 455, 372, 512), (474, 458, 536, 514)]
NECKLACE_BOX = (392, 207, 465, 256)
PENDANT = (427, 241, 11)
LOGO_CENTER = (507, 381)

# Arm regions: cuff between TOP and BOTTOM polylines; the hand is below BOTTOM.
# up=True: the lettering reads bottom to top, as on the screen-right sleeve of the reference jacket.
ARMS = {
    "04_arm_R": dict(
        top=[(232, 466), (240, 462), (248, 453), (253, 455), (263, 456), (268, 459), (273, 465), (278, 469), (283, 472), (296, 476)],
        bottom=[(226, 486), (238, 486), (248, 486), (253, 488), (258, 491), (263, 495), (268, 500), (274, 506), (286, 502), (300, 494)],
        text_y=(344, 448)),
    "05_arm_L": dict(
        top=[(532, 471), (545, 470), (550, 471), (555, 472), (560, 469), (565, 467), (570, 466), (575, 465), (580, 466), (585, 462), (600, 460)],
        bottom=[(532, 516), (548, 517), (555, 513), (560, 509), (565, 505), (570, 502), (575, 499), (580, 497), (585, 497), (590, 495), (604, 492)],
        text_y=(352, 458), up=True),
    # Open-palm variants of the left sleeve (ParamPalmL = 1, used by wave/greeting); no hand in these meshes.
    "23_sleeve_L_open": dict(
        top=[(530, 474), (543, 474), (548, 474), (553, 474), (558, 471), (563, 468), (568, 466), (573, 465), (578, 466), (583, 463), (600, 461)],
        bottom=[(530, 560), (600, 560)],
        text_y=(334, 442), up=True),  # ends above the hidden cuff-join piece
    "22_cuff_L_join": dict(
        top=[(510, 462), (528, 467), (540, 471), (546, 471), (552, 467), (558, 464), (564, 462), (570, 461), (576, 460), (584, 455), (600, 452)],
        bottom=[(510, 560), (600, 560)],
        text_y=None),
}

# Neck (07_face_neck): the turtleneck starts at TURTLE_Y; skin column at the base.
TURTLE_Y = 189
NECK_X = (402, 456)
NECK_CENTER = 429


def load(path):
    return Image.open(path).convert("RGBA")


def poly_mask(polys, blur=0.0):
    """Antialiased 'L' mask of polygons in canvas px."""
    big = Image.new("L", (W * SS, H * SS), 0)
    d = ImageDraw.Draw(big)
    for p in polys:
        d.polygon([(x * SS, y * SS) for x, y in p], fill=255)
    m = big.resize((W, H), Image.LANCZOS)
    return m.filter(ImageFilter.GaussianBlur(blur)) if blur else m


def band(left, right):
    return left + right[::-1]


def ramp(colors, s):
    dark, mid, light = colors
    if s < 1.0:
        t = max(0.0, min(1.0, (s - 0.6) / 0.4))
        a, b = dark, mid
    else:
        t = max(0.0, min(1.0, (s - 1.0) / 0.3))
        a, b = mid, light
    return tuple(int(a[k] + (b[k] - a[k]) * t + 0.5) for k in range(3))


def masked_mean(lum, mask, radius, min_weight=3):
    """Per-pixel weighted mean of lum over mask (both 'L'), as a function (x, y) -> float or None (too few samples)."""
    num = ImageChops.multiply(lum, mask).filter(ImageFilter.GaussianBlur(radius)).load()
    den = mask.filter(ImageFilter.GaussianBlur(radius)).load()

    def at(x, y):
        d = den[x, y]
        return None if d < min_weight else num[x, y] * 255.0 / d
    return at


def fabric(src, region, colors, out, radius=6.0, detail=0.25, exclude=None, alpha_from=None, flat=None):
    """Recolours the pixels of `region` ('L' mask) in `out` with shading from src's luminance.
    `flat` ('L' mask) switches the fine detail off, e.g. where bows and patch pockets were."""
    lum = src.convert("L")
    sample = region if exclude is None else ImageChops.subtract(region, exclude)
    # Leave knit grooves, ridges and outlines out of the average so the fabric reads smooth.
    coarse = masked_mean(lum, sample, 4.0)
    lp, sp = lum.load(), sample.load()
    clean = Image.new("L", (W, H), 0)
    cp = clean.load()
    bbox = region.getbbox()
    if bbox is None:
        return
    x0, y0, x1, y1 = bbox
    for y in range(y0, y1):
        for x in range(x0, x1):
            if sp[x, y] > 0:
                c = coarse(x, y)
                if c is not None and abs(lp[x, y] - c) <= 14:
                    cp[x, y] = sp[x, y]
    big = masked_mean(lum, clean, radius, min_weight=60)
    wide = masked_mean(lum, clean, radius * 3)  # fills holes left by bows and buttons
    small = masked_mean(lum, clean, 1.6, min_weight=60)
    vals = []
    for y in range(y0, y1, 3):
        for x in range(x0, x1, 3):
            if region.getpixel((x, y)) > 128:
                v = big(x, y)
                if v is not None:
                    vals.append(v)
    vals.sort()
    ref = vals[len(vals) // 2] if vals else 200.0
    rp = region.load()
    op = out.load()
    ap = (alpha_from or src).load()
    fp = flat.load() if flat is not None else None
    for y in range(y0, y1):
        for x in range(x0, x1):
            m = rp[x, y]
            if m == 0:
                continue
            b = big(x, y)
            if b is None:
                b = wide(x, y)
            if b is None:
                b = ref
            s = small(x, y)
            k = detail * (1.0 - fp[x, y] / 255.0) if fp else detail
            v = b + k * ((s if s is not None else b) - b)
            r, g, bl = ramp(colors, v / ref)
            o = op[x, y]
            t = m / 255.0
            op[x, y] = (int(o[0] + (r - o[0]) * t), int(o[1] + (g - o[1]) * t), int(o[2] + (bl - o[2]) * t), ap[x, y][3])


def outline(out, factor=0.55):
    """Darkens the silhouette edge (the old art had an ink line there)."""
    a = out.getchannel("A")
    inner = a.filter(ImageFilter.MinFilter(3))
    ap, ip, op = a.load(), inner.load(), out.load()
    for y in range(H):
        for x in range(W):
            if ap[x, y] > 40 and ip[x, y] < 200:
                r, g, b, al = op[x, y]
                op[x, y] = (int(r * factor), int(g * factor), int(b * factor), al)


def stroke(out, pts, width, color, alpha=255, clip=None):
    """Draws an antialiased polyline onto out (optionally only where clip > 0)."""
    layer = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.line([(x * SS, y * SS) for x, y in pts], fill=color + (alpha,), width=int(width * SS), joint="curve")
    layer = layer.resize((W, H), Image.LANCZOS)
    if clip is not None:
        layer.putalpha(ImageChops.multiply(layer.getchannel("A"), clip))
    keep = out.getchannel("A")
    out.alpha_composite(layer)
    out.putalpha(keep)


def hsv(p):
    return colorsys.rgb_to_hsv(p[0] / 255.0, p[1] / 255.0, p[2] / 255.0)


def pick_mask(src, box, test, grow=0):
    m = Image.new("L", (W, H), 0)
    mp, sp = m.load(), src.load()
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            p = sp[x, y]
            if p[3] > 60 and test(x, y, p):
                mp[x, y] = 255
    return m.filter(ImageFilter.MaxFilter(grow)) if grow else m


def interp_y(poly, x):
    """y of a polyline (sorted by x) at x, extended flat beyond its ends."""
    if x <= poly[0][0]:
        return poly[0][1]
    for (xa, ya), (xb, yb) in zip(poly, poly[1:]):
        if xa <= x <= xb:
            return ya + (yb - ya) * (x - xa) / max(1e-6, xb - xa)
    return poly[-1][1]


def interp_x(poly, y):
    """x of a polyline (sorted by y) at y."""
    for (xa, ya), (xb, yb) in zip(poly, poly[1:]):
        if ya <= y <= yb:
            return xa + (xb - xa) * (y - ya) / max(1e-6, yb - ya)
    return poly[0][0] if y < poly[0][1] else poly[-1][0]


# ---------------------------------------------------------------- torso

def bezier(p0, p1, p2, p3, n=24):
    out = []
    for i in range(n + 1):
        t = i / n
        u = 1 - t
        out.append((u ** 3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t ** 3 * p3[0],
                    u ** 3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t ** 3 * p3[1]))
    return out


def logo(size):
    """Xanh SM style mark in a 100x60 box: a white V whose right arm sweeps up into a long wing, with an orange
    crescent hugging the top of the wing. Returns RGBA of `size`."""
    w, h = size
    big = Image.new("RGBA", (w * SS, h * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)

    def P(pts):
        return [(x / 100.0 * w * SS, y / 60.0 * h * SS) for x, y in pts]
    crescent = bezier((26, 52), (50, 28), (72, 8), (100, 2)) + bezier((100, 2), (76, 20), (54, 40), (32, 60))
    d.polygon(P(crescent), fill=ORANGE + (255,))
    white = (bezier((4, 14), (12, 14), (22, 34), (32, 56))       # left arm, outer edge down to the base
             + bezier((32, 56), (50, 34), (72, 14), (97, 6))      # wing, top edge up to the tip
             + bezier((97, 6), (74, 18), (52, 32), (40, 40))      # wing, under edge back down
             + bezier((40, 40), (34, 30), (26, 18), (4, 14)))     # inner edge of the left arm
    d.polygon(P(white), fill=WHITE + (255,))
    return big.resize((w, h), Image.LANCZOS)


def torso(src_dir, out_dir):
    src = load(os.path.join(src_dir, "src_06_torso_cardigan.png"))
    out = src.copy()
    alpha = src.getchannel("A")
    pl = ImageChops.multiply(poly_mask([band(PL_OUT, PL_IN)]), alpha)
    pr = ImageChops.multiply(poly_mask([band(PR_IN, PR_OUT)]), alpha)
    opening = ImageChops.multiply(poly_mask([band(PL_IN, PR_IN)]), alpha)
    panels = ImageChops.subtract(ImageChops.subtract(ImageChops.subtract(alpha, pl), pr), opening)
    above_hem = poly_mask([[(0, 0), (W, 0), (W, HEM_Y), (0, HEM_Y)]])
    below_hem = ImageChops.invert(above_hem)

    bows = Image.new("L", (W, H), 0)
    for box in BOWS:
        bows = ImageChops.lighter(bows, pick_mask(src, box, lambda x, y, p: hsv(p)[1] < 0.28 and hsv(p)[2] > 0.62, grow=11))
    buttons = pick_mask(src, (370, 300, 470, 560), lambda x, y, p: hsv(p)[2] < 0.7 or (0.0 < hsv(p)[0] < 0.13 and hsv(p)[1] > 0.3), grow=9)
    necklace = ImageChops.lighter(
        pick_mask(src, NECKLACE_BOX, lambda x, y, p: 0.07 < hsv(p)[0] < 0.17 and hsv(p)[1] > 0.35 and hsv(p)[2] > 0.45),
        pick_mask(src, NECKLACE_BOX, lambda x, y, p: (x - PENDANT[0]) ** 2 + (y - PENDANT[1]) ** 2 <= PENDANT[2] ** 2 and hsv(p)[1] > 0.12))

    # Jacket: panels and the two front facings, black below the hem line.
    pockets = poly_mask([[(b[0] - 12, b[1] - 8), (b[2] + 12, b[1] - 8), (b[2] + 12, HEM_Y), (b[0] - 12, HEM_Y)] for b in BOWS])
    fabric(src, ImageChops.multiply(panels, above_hem), TEAL, out, radius=8.0, exclude=bows, flat=pockets)
    fabric(src, ImageChops.multiply(ImageChops.lighter(pl, pr), above_hem), TEAL, out, radius=5.0, exclude=buttons)
    # Facings were cream, panels pink: normalise their hem parts separately so both read the same black.
    fabric(src, ImageChops.multiply(panels, below_hem), BLACK, out, detail=0.6)
    fabric(src, ImageChops.multiply(ImageChops.lighter(pl, pr), below_hem), BLACK, out, detail=0.6)
    # Polo in the opening (necklace kept as painted).
    fabric(src, ImageChops.subtract(opening, necklace), POLO, out, radius=4.0, exclude=necklace)
    outline(out)

    # Shadow of the jacket edges on the polo, then the zipper tapes and facing seams.
    edge_shadow = ImageChops.subtract(opening, poly_mask([band(
        [(x + 6, y) for x, y in PL_IN], [(x - 6, y) for x, y in PR_IN])], blur=2.5))
    shade = Image.new("RGBA", (W, H), (10, 60, 70, 0))
    shade.putalpha(edge_shadow.point(lambda v: v * 70 // 255))
    keep = out.getchannel("A")
    out.alpha_composite(shade)
    out.putalpha(keep)
    hem_clip = ImageChops.multiply(alpha, above_hem)
    for edge in (PL_IN, PR_IN):
        stroke(out, edge, 4.0, BLACK[1], clip=hem_clip)
        teeth = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        td = ImageDraw.Draw(teeth)
        for y in range(edge[0][1] + 2, HEM_Y - 2, 3):
            x = interp_x(edge, y)
            td.point((round(x), y), fill=(150, 156, 162, 200))
        teeth.putalpha(ImageChops.multiply(teeth.getchannel("A"), hem_clip))
        out.alpha_composite(teeth)
        out.putalpha(keep)
    for edge in (PL_OUT, PR_OUT):
        stroke(out, edge, 1.2, TEAL[0], alpha=170, clip=hem_clip)
        # Panel/facing masks overlap by a pixel; cover the pink fringe that leaves in the black hem.
        stroke(out, edge, 1.6, BLACK[0], clip=ImageChops.multiply(alpha, below_hem))
    stroke(out, [(286, HEM_Y), (560, HEM_Y)], 1.4, BLACK[0], alpha=200, clip=ImageChops.subtract(alpha, opening))

    # Welt pocket slits with a zipper pull, roughly where the bows were.
    for a, b in (((318, 474), (356, 481)), ((526, 474), (488, 481))):
        stroke(out, [a, b], 3.0, BLACK[0])
        stroke(out, [(a[0], a[1] + 2.5), (b[0], b[1] + 2.5)], 1.0, TEAL[2], alpha=150)
        px, py = (b[0] + (a[0] - b[0]) * 0.15, b[1] + (a[1] - b[1]) * 0.15)
        stroke(out, [(px, py), (px, py + 6)], 2.2, (150, 156, 162))

    # Polo placket with two white buttons under the collar.
    cx = NECK_CENTER - 1
    stroke(out, [(cx - 4, 232), (cx - 4, 300)], 1.0, POLO[0], alpha=200, clip=opening)
    stroke(out, [(cx + 4, 232), (cx + 4, 300)], 1.0, POLO[0], alpha=200, clip=opening)
    stroke(out, [(cx - 4, 300), (cx + 4, 300)], 1.0, POLO[0], alpha=200, clip=opening)
    for by in (268, 288):
        d = ImageDraw.Draw(out)
        d.ellipse([cx - 2.5, by - 2.5, cx + 2.5, by + 2.5], fill=WHITE + (255,), outline=(120, 150, 150, 255))
    # Necklace back on top.
    out.paste(src, (0, 0), necklace)

    mark = logo((54, 32))
    out.alpha_composite(mark, (LOGO_CENTER[0] - 27, LOGO_CENTER[1] - 16))
    out.putalpha(alpha)
    out.save(os.path.join(out_dir, "06_torso_cardigan.png"))
    return out


# ---------------------------------------------------------------- arms

def sleeve_text(height):
    """'XANH SM' (XANH white, SM yellow) laid out horizontally, cap height `height` px."""
    font = ImageFont.truetype("C:/Windows/Fonts/bahnschrift.ttf", height * SS)
    font.set_variation_by_name("Bold")
    parts = [("XANH", WHITE), (" ", WHITE), ("SM", YELLOW)]
    widths = [font.getbbox(t)[2] for t, _ in parts]
    total = sum(widths)
    big = Image.new("RGBA", (total + SS * 4, int(height * SS * 1.3)), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    x = SS * 2
    for (t, c), w in zip(parts, widths):
        d.text((x, 0), t, font=font, fill=c + (255,))
        x += w
    big = big.crop(big.getbbox())
    return big.resize((round(big.width * height / big.height), height), Image.LANCZOS)


def arm(src_dir, out_dir, name):
    cfg = ARMS[name]
    src = load(os.path.join(src_dir, "src_%s.png" % name))
    out = src.copy()
    alpha = src.getchannel("A")
    x0, y0, x1, y1 = alpha.getbbox()
    above_top = poly_mask([[(x0 - 20, y0 - 20), (x1 + 20, y0 - 20)] + [(x1 + 20, cfg["top"][-1][1])] + cfg["top"][::-1] + [(x0 - 20, cfg["top"][0][1])]])
    above_bottom = poly_mask([[(x0 - 20, y0 - 20), (x1 + 20, y0 - 20)] + [(x1 + 20, cfg["bottom"][-1][1])] + cfg["bottom"][::-1] + [(x0 - 20, cfg["bottom"][0][1])]])
    sleeve = ImageChops.multiply(alpha, above_top)
    cuff = ImageChops.multiply(alpha, ImageChops.subtract(above_bottom, above_top))
    fabric(src, sleeve, TEAL, out, radius=6.5, detail=0.2)
    fabric(src, cuff, BLACK, out, radius=3.0, detail=0.9)
    # Ink line back on the silhouette of the recoloured part only (the hand keeps its own).
    clothes = ImageChops.lighter(sleeve, cuff)
    edge = ImageChops.subtract(clothes, clothes.filter(ImageFilter.MinFilter(3)))
    ep, op = edge.load(), out.load()
    for y in range(y0, y1):
        for x in range(x0, x1):
            if ep[x, y] > 60 and alpha.getpixel((x, y)) > 40:
                r, g, b, a = op[x, y]
                op[x, y] = (int(r * 0.55), int(g * 0.55), int(b * 0.55), a)
    stroke(out, cfg["top"], 1.4, BLACK[0], alpha=220, clip=clothes)

    if cfg["text_y"] is None:
        out.putalpha(alpha)
        out.save(os.path.join(out_dir, name + ".png"))
        return out
    # "XANH SM" down the forearm, along the sleeve's centre line, shaded with the fabric.
    ya, yb = cfg["text_y"]
    pts = []
    ap = alpha.load()
    for y in range(ya, yb + 1, 4):
        xs = [x for x in range(x0, x1) if ap[x, y] > 128]
        if xs:
            pts.append(((xs[0] + xs[-1]) / 2.0, y))
    (cxa, cya), (cxb, cyb) = pts[0], pts[-1]
    angle = math.degrees(math.atan2(cxb - cxa, cyb - cya))
    length = int(math.hypot(cxb - cxa, cyb - cya) * 0.95)
    text = sleeve_text(20)
    if text.width > length:
        text = text.resize((length, round(text.height * length / text.width)), Image.LANCZOS)
    text = text.rotate(90 if cfg.get("up") else -90, expand=True, resample=Image.BICUBIC)
    text = text.rotate(angle, expand=True, resample=Image.BICUBIC)
    cx, cy = (cxa + cxb) / 2.0, (cya + cyb) / 2.0
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    layer.alpha_composite(text, (int(cx - text.width / 2), int(cy - text.height / 2)))
    # Follow the folds: multiply by the sleeve's relative brightness.
    lum = out.convert("L")
    lp, tp = lum.load(), layer.load()
    for y in range(y0, y1):
        for x in range(x0, x1):
            r, g, b, a = tp[x, y]
            if a:
                k = max(0.72, min(1.04, 0.35 + 0.65 * lp[x, y] / ramp(TEAL, 1.0)[1]))
                tp[x, y] = (min(255, int(r * k)), min(255, int(g * k)), min(255, int(b * k)), a)
    layer.putalpha(ImageChops.multiply(layer.getchannel("A"), sleeve.filter(ImageFilter.MinFilter(5))))
    out.alpha_composite(layer)
    out.putalpha(alpha)
    out.save(os.path.join(out_dir, name + ".png"))
    return out


# ---------------------------------------------------------------- neck, fill, hood, collar

def neck(src_dir, out_dir):
    """Neck skin replacing the turtleneck: chin-shadow tone at the top easing to lit skin, rounded sides.
    The rows just above TURTLE_Y blend into the original so the join under the chin is invisible."""
    src = load(os.path.join(src_dir, "src_07_face_neck.png"))
    out = src.copy()
    sp, op = src.load(), out.load()
    lit = sp[430, 150]       # cheek, lit skin
    row = [sp[x, TURTLE_Y - 3] for x in range(NECK_X[0] + 8, NECK_X[1] - 8) if sp[x, TURTLE_Y - 3][3] > 200]
    shadow = tuple(sum(p[k] for p in row) / len(row) for k in range(3))
    blend = 6
    for y in range(TURTLE_Y - blend, H):
        for x in range(NECK_X[0] - 14, NECK_X[1] + 15):
            grow = max(0.0, (y - 200) * 0.18)
            left, right = NECK_X[0] - grow, NECK_X[1] + grow
            if y >= TURTLE_Y and (y >= 236 or x < left - 1 or x > right + 1):
                op[x, y] = (0, 0, 0, 0)
                continue
            if y < TURTLE_Y and (x < left or x > right):
                continue
            t = max(0.0, min(1.0, (y - TURTLE_Y + 2) / 20.0)) * 0.62
            c = [shadow[k] + (lit[k] - shadow[k]) * t for k in range(3)]
            side = abs(x - (left + right) / 2.0) / max(1.0, (right - left) / 2.0)
            dark = 1.0 - 0.14 * side ** 2.5
            cov = max(0.0, min(1.0, min(x - left + 1, right + 1 - x)))
            new = (c[0] * dark, c[1] * dark, c[2] * dark)
            if y < TURTLE_Y:
                o = sp[x, y]
                if o[3] < 200:
                    continue
                k = (y - (TURTLE_Y - blend)) / float(blend)
                op[x, y] = tuple(int(o[i] + (new[i] - o[i]) * k) for i in range(3)) + (o[3],)
            else:
                op[x, y] = (int(new[0]), int(new[1]), int(new[2]), int(255 * cov))
    out.save(os.path.join(out_dir, "07_face_neck.png"))


def shoulder_fill(src_dir, out_dir):
    src = load(os.path.join(src_dir, "src_26_shoulder_fill.png"))
    out = src.copy()
    fabric(src, src.getchannel("A"), TEAL, out, radius=5.0)
    out.save(os.path.join(out_dir, "26_shoulder_fill.png"))


def shaded_shape(polys, colors, light_dir=(0, -1), outline_color=None, line=1.0):
    """Fills polygons with a soft top-lit gradient on the colour ramp, plus an ink outline. RGBA canvas."""
    mask = poly_mask(polys)
    inner = mask.filter(ImageFilter.GaussianBlur(3.0))
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    mp, ip, op = mask.load(), inner.load(), out.load()
    x0, y0, x1, y1 = mask.getbbox()
    for y in range(y0, y1):
        for x in range(x0, x1):
            if mp[x, y]:
                s = 0.78 + 0.32 * ip[x, y] / 255.0 - 0.10 * (y - y0) / max(1, y1 - y0)
                r, g, b = ramp(colors, s)
                op[x, y] = (r, g, b, mp[x, y])
    if outline_color:
        for p in polys:
            stroke(out, p + [p[0]], line, outline_color, alpha=230)
        out.putalpha(mask)
    return out


def mirror(poly):
    return [(2 * NECK_CENTER - x, y) for x, y in poly][::-1]


COLLAR_L = [(406, 192), (402, 190), (390, 197), (382, 209), (384, 221), (398, 236), (411, 238), (424, 229), (419, 216), (413, 203)]


def hood_and_collar(out_dir):
    # Hood lining roll behind the neck, back of the polo collar in front of it (both under the neck).
    hood = [(372, 214), (378, 199), (392, 187), (412, 180), (429, 179), (446, 180), (466, 187), (480, 199), (486, 214),
            (470, 214), (462, 200), (446, 192), (429, 191), (412, 192), (396, 200), (388, 214)]
    out = shaded_shape([hood], MUSTARD, outline_color=(110, 70, 20))
    fold = [(384, 210), (394, 197), (412, 188), (429, 186), (446, 188), (464, 197), (474, 210)]
    stroke(out, fold, 1.2, (150, 96, 24), alpha=180)
    back = [(396, 202), (399, 188), (414, 183), (429, 182), (444, 183), (459, 188), (462, 202)]
    collar_back = shaded_shape([back], POLO, outline_color=POLO[0])
    out.alpha_composite(collar_back)
    stroke(out, [(399, 190), (414, 185), (429, 184), (444, 185), (459, 190)], 1.0, WHITE, alpha=230)
    out.save(os.path.join(out_dir, "29_jacket_hood.png"))

    # Front collar flaps: soft drop shadow, polo fabric, two white tipping stripes along the outer edge.
    flaps = [COLLAR_L, mirror(COLLAR_L)]
    shadow_mask = poly_mask([[(x, y + 2.5) for x, y in p] for p in flaps], blur=2.0)
    out = Image.new("RGBA", (W, H), (20, 40, 45, 0))
    out.putalpha(shadow_mask.point(lambda v: v * 90 // 255))
    out.alpha_composite(shaded_shape(flaps, POLO, outline_color=POLO[0]))
    flap_clip = poly_mask(flaps).filter(ImageFilter.MinFilter(3))
    outer_l = [(401, 192), (389, 199), (383, 210), (385, 221), (398, 234), (410, 236)]
    for p in (outer_l, mirror(outer_l)[::-1]):
        for off in (2.2, 4.6):
            pts = [(x + (off if x < NECK_CENTER else -off) * 0.6, y - off * 0.8) for x, y in p]
            stroke(out, pts, 1.1, WHITE, alpha=235, clip=flap_clip)
    out.save(os.path.join(out_dir, "30_polo_collar.png"))


def main(assets):
    src_dir = os.path.join(assets, "src")
    torso(src_dir, assets)
    for name in ARMS:
        arm(src_dir, assets, name)
    neck(src_dir, assets)
    shoulder_fill(src_dir, assets)
    hood_and_collar(assets)
    # Self-check: every output is canvas sized and the hands are unchanged.
    for name in ["06_torso_cardigan", "04_arm_R", "05_arm_L", "23_sleeve_L_open", "22_cuff_L_join", "07_face_neck", "26_shoulder_fill", "29_jacket_hood", "30_polo_collar"]:
        im = Image.open(os.path.join(assets, name + ".png"))
        assert im.size == (W, H), name
    for name, cfg in ARMS.items():
        a, b = load(os.path.join(src_dir, "src_%s.png" % name)), load(os.path.join(assets, name + ".png"))
        x0, y0, x1, y1 = a.getbbox()
        ymax = max(y for _, y in cfg["bottom"])
        if ymax + 4 >= y1:
            continue  # no hand in this mesh
        diff = ImageChops.difference(a.crop((x0, ymax + 4, x1, y1)), b.crop((x0, ymax + 4, x1, y1))).getbbox()
        assert diff is None, "%s hand changed at %s" % (name, diff)
    print("ok")


if __name__ == "__main__":
    main(sys.argv[1])
