"""Paint the eight Asa outfit models from the shared isolated renders in output/asa_outfits/_src.

Each outfit folder gets source/assets/<mesh>.png (canvas sized) and outfit.tsv, the step list the Turboism action
"Asa Outfit / 2 Apply outfit step" runs. The low-level painting (region masks, fabric shading, strokes, neck, collar
shapes) is imported from the v12 Xanh SM tool so all outfits share one method:
  - smooth fabric: luminance averaged per region (knit and outlines left out), mapped on a 3-stop colour ramp;
  - knit: per-pixel luminance mapping, keeps the cable knit;
  - fur: white with soft noise.

Usage: python make_outfits.py [outfit ...]   (default: all)
"""
import importlib.util
import math
import os
import random
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
SRC = os.path.join(ROOT, "_src")
V12 = os.path.join(ROOT, "..", "asa_v12_xanhsm", "source", "v12_tools", "make_xanhsm_outfit.py")
_spec = importlib.util.spec_from_file_location("m12", V12)
m = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(m)
W, H, SS = m.W, m.H, m.SS

# ---------------------------------------------------------------- palettes (dark at s=0.6, mid at 1.0, light at 1.3)
ROSE = ((112, 54, 66), (190, 110, 122), (236, 176, 182))
CREAM = ((196, 178, 160), (248, 238, 226), (255, 252, 246))
BROWN = ((62, 40, 30), (116, 80, 60), (170, 130, 102))
GOLD = ((140, 96, 24), (224, 176, 60), (252, 226, 140))
PAJ_TOP = ((206, 178, 172), (250, 236, 232), (255, 250, 248))
PAJ_PINK = ((186, 104, 120), (238, 164, 178), (252, 212, 218))
SLIPPER = ((204, 146, 156), (250, 204, 212), (255, 238, 242))
HOODIE = ((176, 90, 108), (236, 152, 170), (252, 206, 216))
HOODIE_RIB = ((150, 72, 90), (214, 130, 148), (244, 186, 198))
NAVY = ((16, 22, 42), (40, 52, 92), (96, 112, 160))
SHIRT = ((176, 182, 194), (244, 245, 248), (255, 255, 255))
NAVY_PLAID = ((20, 26, 50), (54, 68, 112), (176, 186, 220))
RED_BOW = ((120, 14, 26), (196, 32, 48), (240, 110, 116))
TET_RED = ((110, 12, 18), (196, 32, 38), (240, 110, 100))
XMAS_RED = ((120, 10, 20), (206, 28, 40), (246, 106, 110))
XMAS_GREEN = ((20, 80, 40), (40, 140, 70), (120, 200, 140))
LAVENDER = ((80, 60, 130), (150, 128, 210), (210, 198, 245))
LAV_DARK = ((30, 24, 52), (58, 48, 92), (110, 100, 150))
WHITE = (248, 248, 246)
PIPING = (232, 128, 150)
BUTTON_WHITE = (250, 250, 248)


# ---------------------------------------------------------------- helpers

def mul(a, b):
    return ImageChops.multiply(a, b)


def add(a, b):
    return ImageChops.lighter(a, b)


def sub(a, b):
    return ImageChops.subtract(a, b)


def recolor(src, region, colors, out, smooth=0.0):
    """Per-pixel luminance mapping onto a colour ramp (keeps knit, plaid and folds)."""
    bbox = region.getbbox()
    if bbox is None:
        return
    lum = src.convert("L")
    if smooth:
        lum = lum.filter(ImageFilter.GaussianBlur(smooth))
    lp, rp, op, ap = lum.load(), region.load(), out.load(), src.load()
    x0, y0, x1, y1 = bbox
    vals = sorted(lp[x, y] for y in range(y0, y1, 2) for x in range(x0, x1, 2) if rp[x, y] > 128)
    ref = float(vals[len(vals) // 2]) if vals else 200.0
    for y in range(y0, y1):
        for x in range(x0, x1):
            k = rp[x, y]
            if k:
                r, g, b = m.ramp(colors, lp[x, y] / ref)
                o = op[x, y]
                t = k / 255.0
                op[x, y] = (int(o[0] + (r - o[0]) * t), int(o[1] + (g - o[1]) * t), int(o[2] + (b - o[2]) * t), ap[x, y][3])


def fur(region, out, src, seed=1):
    """Fluffy white trim: soft noise lumps, slightly ragged inner look."""
    bbox = region.getbbox()
    if bbox is None:
        return
    random.seed(seed)
    noise = Image.effect_noise((W, H), 48).filter(ImageFilter.GaussianBlur(1.3))
    np_, rp, op, ap = noise.load(), region.load(), out.load(), src.load()
    x0, y0, x1, y1 = bbox
    for y in range(y0, y1):
        for x in range(x0, x1):
            k = rp[x, y]
            if k:
                v = 0.84 + 0.16 * min(1.0, max(0.0, np_[x, y] / 255.0))
                c = (int(250 * v), int(249 * v), int(246 * v))
                o = op[x, y]
                t = k / 255.0
                op[x, y] = (int(o[0] + (c[0] - o[0]) * t), int(o[1] + (c[1] - o[1]) * t), int(o[2] + (c[2] - o[2]) * t), ap[x, y][3])


def fur_layer(mask):
    """Fur as its own RGBA layer (alpha = mask), for overlays that start transparent."""
    layer = Image.new("RGBA", (W, H), (250, 249, 246, 255))
    fur(mask, layer, Image.new("RGBA", (W, H), (0, 0, 0, 255)))
    layer.putalpha(mask)
    return layer


def paint(src, region, style, out, exclude=None, flat=None, radius=8.0):
    kind = style[0]
    if kind == "smooth":
        m.fabric(src, region, style[1], out, radius=radius, exclude=exclude, flat=flat)
    elif kind == "knit":
        recolor(src, region, style[1], out)
    elif kind == "fur":
        fur(region, out, src)
    elif kind != "keep":
        raise ValueError(style)


def flower(layer, cx, cy, r, petal=(252, 214, 64), edge=(200, 140, 20), centre=(230, 110, 30)):
    """Five-petal hoa mai drawn at SS scale onto `layer` (RGBA, SS-sized)."""
    d = ImageDraw.Draw(layer)
    R = r * SS
    for i in range(5):
        a = math.radians(i * 72 - 90)
        px, py = cx * SS + math.cos(a) * R * 0.55, cy * SS + math.sin(a) * R * 0.55
        d.ellipse([px - R * 0.5, py - R * 0.5, px + R * 0.5, py + R * 0.5], fill=petal + (255,), outline=edge + (255,), width=max(1, SS // 2))
    d.ellipse([cx * SS - R * 0.28, cy * SS - R * 0.28, cx * SS + R * 0.28, cy * SS + R * 0.28], fill=centre + (255,))


def scatter(clip, count, seed, rmin, rmax, spacing):
    """Deterministic flower positions inside clip ('L' mask) with a minimum spacing."""
    random.seed(seed)
    bbox = clip.getbbox()
    cp = clip.load()
    pts = []
    tries = 0
    while len(pts) < count and tries < count * 400:
        tries += 1
        x, y = random.uniform(bbox[0], bbox[2] - 1), random.uniform(bbox[1], bbox[3] - 1)
        r = random.uniform(rmin, rmax)
        if cp[int(x), int(y)] < 250:
            continue
        if all((x - a) ** 2 + (y - b) ** 2 > spacing ** 2 for a, b, _ in pts):
            pts.append((x, y, r))
    return pts


def mai_pattern(out, clip, count, seed):
    layer = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    for x, y, r in scatter(clip.filter(ImageFilter.MinFilter(9)), count, seed, 5.0, 8.0, 26):
        flower(layer, x, y, r)
    layer = layer.resize((W, H), Image.LANCZOS)
    layer.putalpha(mul(layer.getchannel("A"), clip))
    keep = out.getchannel("A")
    out.alpha_composite(layer)
    out.putalpha(keep)


def circle_buttons(out, pts, color, rim, r=3.0):
    d = ImageDraw.Draw(out)
    for x, y in pts:
        d.ellipse([x - r, y - r, x + r, y + r], fill=color + (255,), outline=rim + (255,))


def text_logo(out, text, center, height, color):
    font = ImageFont.truetype("C:/Windows/Fonts/bahnschrift.ttf", height * SS)
    font.set_variation_by_name("Bold")
    big = Image.new("RGBA", (height * SS * len(text), height * SS * 2), (0, 0, 0, 0))
    ImageDraw.Draw(big).text((0, 0), text, font=font, fill=color + (255,))
    big = big.crop(big.getbbox())
    im = big.resize((round(big.width / SS), round(big.height / SS)), Image.LANCZOS)
    keep = out.getchannel("A")
    out.alpha_composite(im, (int(center[0] - im.width / 2), int(center[1] - im.height / 2)))
    out.putalpha(keep)


# ---------------------------------------------------------------- torso

def torso(out_dir, sp):
    """sp keys: panels, facings, hem, opening (styles: ('smooth'|'knit', ramp) / ('fur',) / ('keep',) / ('closed',)),
    zipper, seams, pockets ('slit'|'flap'|'kangaroo'|None), bows ('remove'|('recolor', ramp)|'keep'),
    buttons ('remove'|('recolor', ramp)|'keep'), new_buttons [(x,y)...] + button colours, placket, necklace,
    pattern ('mai'), emblem callable, front_piping (pajama closure)."""
    src = m.load(os.path.join(SRC, "src_06_torso_cardigan.png"))
    out = src.copy()
    alpha = src.getchannel("A")
    pl = mul(m.poly_mask([m.band(m.PL_OUT, m.PL_IN)]), alpha)
    pr = mul(m.poly_mask([m.band(m.PR_IN, m.PR_OUT)]), alpha)
    opening = mul(m.poly_mask([m.band(m.PL_IN, m.PR_IN)]), alpha)
    panels = sub(sub(sub(alpha, pl), pr), opening)
    above = m.poly_mask([[(0, 0), (W, 0), (W, m.HEM_Y), (0, m.HEM_Y)]])
    below = ImageChops.invert(above)
    facings = add(pl, pr)
    bows = Image.new("L", (W, H), 0)
    for box in m.BOWS:
        bows = add(bows, m.pick_mask(src, box, lambda x, y, p: m.hsv(p)[1] < 0.28 and m.hsv(p)[2] > 0.62, grow=11))
    buttons = m.pick_mask(src, (370, 300, 470, 560), lambda x, y, p: m.hsv(p)[2] < 0.7 or (0.0 < m.hsv(p)[0] < 0.13 and m.hsv(p)[1] > 0.3), grow=9)
    necklace = add(
        m.pick_mask(src, m.NECKLACE_BOX, lambda x, y, p: 0.07 < m.hsv(p)[0] < 0.17 and m.hsv(p)[1] > 0.35 and m.hsv(p)[2] > 0.45),
        m.pick_mask(src, m.NECKLACE_BOX, lambda x, y, p: (x - m.PENDANT[0]) ** 2 + (y - m.PENDANT[1]) ** 2 <= m.PENDANT[2] ** 2 and m.hsv(p)[1] > 0.12))
    pockets = m.poly_mask([[(b[0] - 12, b[1] - 8), (b[2] + 12, b[1] - 8), (b[2] + 12, m.HEM_Y), (b[0] - 12, m.HEM_Y)] for b in m.BOWS])
    remove_bows = sp.get("bows", "remove") == "remove"
    remove_buttons = sp.get("buttons", "remove") == "remove"
    knit = sp["panels"][0] == "knit"

    paint(src, mul(panels, above), sp["panels"], out, exclude=bows if remove_bows else None, flat=pockets if remove_bows else None)
    fac = sp.get("facings", sp["panels"])
    paint(src, mul(facings, above), fac, out, exclude=buttons if remove_buttons else None, radius=5.0)
    hem = sp.get("hem", ("same",))
    if hem[0] == "same":
        paint(src, mul(panels, below), sp["panels"], out)
        paint(src, mul(facings, below), fac, out)
    else:
        paint(src, mul(panels, below), hem, out)
        paint(src, mul(facings, below), hem, out)
    op = sp.get("opening", ("keep",))
    necklace_kept = sp.get("necklace", True)
    if op[0] == "closed":
        paint(src, mul(opening, above), sp["panels"], out, exclude=necklace)
        paint(src, mul(opening, below), hem if hem[0] != "same" else sp["panels"], out)
    elif op[0] != "keep":
        paint(src, sub(opening, necklace) if necklace_kept else opening, op, out, radius=4.0, exclude=necklace)
    if isinstance(sp.get("bows"), tuple):
        recolor(src, mul(bows.filter(ImageFilter.MinFilter(3)), alpha), sp["bows"][1], out)
    if isinstance(sp.get("buttons"), tuple):
        recolor(src, mul(m.pick_mask(src, (370, 300, 470, 560), lambda x, y, p: m.hsv(p)[2] < 0.62 and m.hsv(p)[1] > 0.3, grow=3), facings),
                sp["buttons"][1], out)
    if not knit:
        m.outline(out)
    keep = out.getchannel("A")
    hem_clip = mul(alpha, above)

    if op[0] not in ("keep", "closed"):  # shadow of the open front edges on the inner top
        shadow = sub(opening, m.poly_mask([m.band([(x + 6, y) for x, y in m.PL_IN], [(x - 6, y) for x, y in m.PR_IN])], blur=2.5))
        sh = Image.new("RGBA", (W, H), (20, 30, 40, 0))
        sh.putalpha(shadow.point(lambda v: v * 60 // 255))
        out.alpha_composite(sh)
        out.putalpha(keep)
    if sp.get("zipper"):
        for edge in (m.PL_IN, m.PR_IN):
            m.stroke(out, edge, 4.0, sp["zipper"], clip=hem_clip)
            teeth = Image.new("RGBA", (W, H), (0, 0, 0, 0))
            td = ImageDraw.Draw(teeth)
            for y in range(edge[0][1] + 2, m.HEM_Y - 2, 3):
                td.point((round(m.interp_x(edge, y)), y), fill=(176, 180, 186, 200))
            teeth.putalpha(mul(teeth.getchannel("A"), hem_clip))
            out.alpha_composite(teeth)
            out.putalpha(keep)
    if sp.get("seams"):
        for edge in (m.PL_OUT, m.PR_OUT):
            m.stroke(out, edge, 1.2, sp["seams"], alpha=170, clip=alpha)
        for edge in (m.PL_IN, m.PR_IN):
            m.stroke(out, edge, 1.4, sp["seams"], alpha=210, clip=alpha)
    if sp.get("hem_line"):
        m.stroke(out, [(286, m.HEM_Y), (560, m.HEM_Y)], 1.4, sp["hem_line"], alpha=190, clip=sub(alpha, opening) if op[0] != "closed" else alpha)
    pk = sp.get("pockets")
    if pk == "slit":
        for a, b in (((318, 474), (356, 481)), ((526, 474), (488, 481))):
            m.stroke(out, [a, b], 3.0, sp.get("pocket_color", m.BLACK[0]))
    elif pk == "flap":
        for x0, x1 in ((316, 362), (484, 530)):
            flap = [(x0, 470), (x1, 470), (x1 - 2, 482), (x0 + 2, 482)]
            m.stroke(out, flap + [flap[0]], 1.3, sp["pocket_color"], alpha=220, clip=alpha)
            m.stroke(out, [(x0 + 3, 484), (x1 - 3, 484)], 1.0, sp["pocket_color"], alpha=110, clip=alpha)
    elif pk == "kangaroo":
        outline_pts = [(336, 528), (346, 470), (372, 458), (476, 458), (502, 470), (512, 528)]
        m.stroke(out, outline_pts, 1.5, sp["pocket_color"], alpha=220, clip=alpha)
        for a in ((346, 470), (502, 470)):
            m.stroke(out, [a, (a[0] + (18 if a[0] < 400 else -18), 512)], 1.3, sp["pocket_color"], alpha=200, clip=alpha)
    if sp.get("front_piping"):
        m.stroke(out, m.PR_IN, 2.2, sp["front_piping"], clip=alpha)
    if sp.get("placket"):
        cx = m.NECK_CENTER - 1
        col = sp["placket"]
        for x in (cx - 4, cx + 4):
            m.stroke(out, [(x, 232), (x, 300)], 1.0, col, alpha=200, clip=opening)
        m.stroke(out, [(cx - 4, 300), (cx + 4, 300)], 1.0, col, alpha=200, clip=opening)
        circle_buttons(out, [(cx, 268), (cx, 288)], BUTTON_WHITE, col, r=2.5)
    if sp.get("new_buttons"):
        circle_buttons(out, sp["new_buttons"], sp["button_color"], sp["button_rim"], r=sp.get("button_r", 3.5))
    if necklace_kept and op[0] != "keep":
        out.paste(src, (0, 0), necklace)
    if sp.get("pattern") == "mai":
        mai_pattern(out, sub(sub(mul(panels, above), bows), m.poly_mask([m.band(m.PL_OUT, m.PL_IN), m.band(m.PR_IN, m.PR_OUT)], blur=1)), 26, 7)
    if sp.get("emblem"):
        sp["emblem"](out)
    out.putalpha(alpha)
    out.save(os.path.join(out_dir, "06_torso_cardigan.png"))


# ---------------------------------------------------------------- arms and the shoulder fill

def arms(out_dir, sp):
    """sp: sleeve style, cuff style, stripes colour, mai flowers, cuff_piping colour."""
    for name, cfg in m.ARMS.items():
        src = m.load(os.path.join(SRC, "src_%s.png" % name))
        out = src.copy()
        alpha = src.getchannel("A")
        x0, y0, x1, y1 = alpha.getbbox()
        above_top = m.poly_mask([[(x0 - 20, y0 - 20), (x1 + 20, y0 - 20), (x1 + 20, cfg["top"][-1][1])] + cfg["top"][::-1] + [(x0 - 20, cfg["top"][0][1])]])
        above_bottom = m.poly_mask([[(x0 - 20, y0 - 20), (x1 + 20, y0 - 20), (x1 + 20, cfg["bottom"][-1][1])] + cfg["bottom"][::-1] + [(x0 - 20, cfg["bottom"][0][1])]])
        sleeve = mul(alpha, above_top)
        cuff = mul(alpha, sub(above_bottom, above_top))
        paint(src, sleeve, sp["sleeve"], out, radius=6.5)
        paint(src, cuff, sp["cuff"], out, radius=3.0)
        clothes = add(sleeve, cuff)
        if sp["sleeve"][0] != "knit":
            edge = sub(clothes, clothes.filter(ImageFilter.MinFilter(3)))
            ep, op_ = edge.load(), out.load()
            ap = alpha.load()
            for y in range(y0, y1):
                for x in range(x0, x1):
                    if ep[x, y] > 60 and ap[x, y] > 40:
                        r, g, b, a = op_[x, y]
                        op_[x, y] = (int(r * 0.6), int(g * 0.6), int(b * 0.6), a)
        m.stroke(out, cfg["top"], 1.4, sp.get("cuff_line", (40, 30, 30)), alpha=200, clip=clothes)
        if sp.get("cuff_piping"):
            m.stroke(out, [(x, y - 2) for x, y in cfg["top"]], 2.0, sp["cuff_piping"], clip=sleeve)
        if sp.get("stripes") and cfg["text_y"]:
            ap = alpha.load()
            pts = []
            for y in range(270, cfg["text_y"][1] + 1, 6):
                xs = [x for x in range(x0, x1) if ap[x, y] > 128]
                if xs:
                    outward = -1 if name == "04_arm_R" else 1
                    edge_x = xs[0] if outward < 0 else xs[-1]
                    pts.append((edge_x - outward * 9, y))
            for off in (0, 5):
                outward = -1 if name == "04_arm_R" else 1
                m.stroke(out, [(x - outward * off, y) for x, y in pts], 2.4, sp["stripes"], clip=sleeve.filter(ImageFilter.MinFilter(3)))
        if sp.get("mai") and cfg["text_y"]:
            mai_pattern(out, sleeve, 5, hash(name) % 97)
        out.putalpha(alpha)
        out.save(os.path.join(out_dir, name + ".png"))
    src = m.load(os.path.join(SRC, "src_26_shoulder_fill.png"))
    out = src.copy()
    paint(src, src.getchannel("A"), sp["sleeve"], out, radius=5.0)
    out.save(os.path.join(out_dir, "26_shoulder_fill.png"))


def match_shoulder_fill(out_dir):
    """The fill draws at 501, above torso and arms (500). Give it their own pixels wherever they lie under it, in their
    draw order (torso behind the arms), so it only shows in the gaps; its flat paint left a light band once the v13
    hair stopped covering the shoulders. Their outlines stay out (alpha eroded, then feathered): the fill exists to
    hide the torso's top edge and the arm caps."""
    path = os.path.join(out_dir, "26_shoulder_fill.png")
    fill = m.load(path)
    out = fill.copy()
    for name in ("06_torso_cardigan", "04_arm_R", "05_arm_L"):
        under = m.load(os.path.join(out_dir, name + ".png"))
        r, g, b, a = under.split()
        inner = a.filter(ImageFilter.MinFilter(9)).filter(ImageFilter.GaussianBlur(2))
        out.paste(Image.merge("RGBA", (r, g, b, fill.getchannel("A"))), mask=inner)
    assert out.getchannel("A").tobytes() == fill.getchannel("A").tobytes()
    out.save(path)


# ---------------------------------------------------------------- lower body

def skirt(out_dir, style):
    """Recolours 03_skirt and the skirt panel seen in the jacket opening; the belt (top rows) is kept."""
    for name, belt_y in (("03_skirt", 451), ("27_skirt_front_panel", 452)):
        src = m.load(os.path.join(SRC, "src_%s.png" % name))
        out = src.copy()
        region = mul(src.getchannel("A"), m.poly_mask([[(0, belt_y), (W, belt_y), (W, H), (0, H)]]))
        if style[0] == "smooth":
            m.fabric(src, region, style[1], out, radius=6.0, detail=0.35)
        else:
            recolor(src, region, style[1], out)
        out.save(os.path.join(out_dir, name + ".png"))


def pajama_lower(out_dir):
    """Pink pajama trousers over the thighs and legs (socks and their bows hidden), slippers on the feet."""
    src = m.load(os.path.join(SRC, "src_28_thigh_extension.png"))
    out = src.copy()
    m.fabric(src, src.getchannel("A"), PAJ_PINK, out, radius=6.0, detail=0.3)
    out.save(os.path.join(out_dir, "28_thigh_extension.png"))
    src = m.load(os.path.join(SRC, "src_02_legs_socks_shoes.png"))
    out = src.copy()
    alpha = src.getchannel("A")
    # Sock frills and bows flare out of the leg outline: keep each leg's width from just above the socks down to
    # the shoes, so the trousers fall straight.
    ap = alpha.load()

    def spans_at(y):
        out_, run = [], None
        for x in range(W):
            if ap[x, y] > 128 and run is None:
                run = x
            elif ap[x, y] <= 128 and run is not None:
                out_.append((run, x - 1))
                run = None
        return out_
    top = spans_at(915)
    assert len(top) == 2, top
    bottom = spans_at(1000)  # the ankle, below the sock bows
    assert len(bottom) == 2, bottom
    trim = Image.new("L", (W, H), 255)
    tp = trim.load()
    for y in range(916, 1036):
        t = min(1.0, (y - 915) / 85.0)
        legs = [(a0 + (a1 - a0) * t - 1, b0 + (b1 - b0) * t + 1) for (a0, b0), (a1, b1) in zip(top, bottom)]
        for x in range(W):
            if not any(a <= x <= b for a, b in legs):
                tp[x, y] = 0
    alpha = mul(alpha, trim)
    pants = mul(alpha, m.poly_mask([[(0, 0), (W, 0), (W, 1034), (0, 1034)]]))
    shoes = mul(alpha, m.poly_mask([[(0, 1034), (W, 1034), (W, H), (0, H)]]))
    m.fabric(src, pants, PAJ_PINK, out, radius=6.0, detail=0.3)
    m.fabric(src, shoes, SLIPPER, out, radius=3.0, detail=0.4)
    m.stroke(out, [(330, 1030), (520, 1030)], 1.6, PAJ_PINK[0], alpha=200, clip=pants)
    out.putalpha(alpha)
    out.save(os.path.join(out_dir, "02_legs_socks_shoes.png"))


# ---------------------------------------------------------------- overlays

def collar(out_dir, colors, tipping=None):
    flaps = [m.COLLAR_L, m.mirror(m.COLLAR_L)]
    shadow_mask = m.poly_mask([[(x, y + 2.5) for x, y in p] for p in flaps], blur=2.0)
    out = Image.new("RGBA", (W, H), (20, 30, 40, 0))
    out.putalpha(shadow_mask.point(lambda v: v * 80 // 255))
    out.alpha_composite(m.shaded_shape(flaps, colors, outline_color=colors[0]))
    if tipping:
        clip = m.poly_mask(flaps).filter(ImageFilter.MinFilter(3))
        outer = [(401, 192), (389, 199), (383, 210), (385, 221), (398, 234), (410, 236)]
        for p in (outer, m.mirror(outer)[::-1]):
            pts = [(x + (2.2 if x < m.NECK_CENTER else -2.2) * 0.6, y - 2.2 * 0.8) for x, y in p]
            m.stroke(out, pts, 1.6, tipping, clip=clip)
    return out


def hood(colors, lining):
    outer = [(372, 214), (378, 199), (392, 187), (412, 180), (429, 179), (446, 180), (466, 187), (480, 199), (486, 214),
             (470, 214), (462, 200), (446, 192), (429, 191), (412, 192), (396, 200), (388, 214)]
    out = m.shaded_shape([outer], colors, outline_color=colors[0])
    inner = [(388, 214), (396, 200), (412, 192), (429, 191), (446, 192), (462, 200), (470, 214), (462, 214), (455, 203),
             (440, 197), (429, 196), (418, 197), (403, 203), (396, 214)]
    out.alpha_composite(m.shaded_shape([inner], lining))
    return out


def free_stroke(out, pts, width, color):
    """Polyline composited on top (unlike m.stroke, it may extend the layer's alpha)."""
    layer = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    ImageDraw.Draw(layer).line([(x * SS, y * SS) for x, y in pts], fill=color + (255,), width=int(width * SS), joint="curve")
    out.alpha_composite(layer.resize((W, H), Image.LANCZOS))


def neckband(colors, strings=None):
    """Crew neckline: a U band whose outer edge reaches below the neck skin's corners (no skin shows under it)."""
    band = [(384, 204), (390, 226), (398, 240), (414, 246), (429, 247), (444, 246), (460, 240), (468, 226), (474, 204),
            (458, 201), (454, 216), (444, 228), (429, 232), (414, 228), (404, 216), (400, 201)]
    out = m.shaded_shape([band], colors, outline_color=colors[0])
    if strings:
        for a, b, c in (((419, 238), (414, 270), (412, 306)), ((439, 238), (444, 272), (447, 310))):
            free_stroke(out, [a, b, c], 2.6, strings)
            free_stroke(out, [c, (c[0], c[1] + 7)], 3.2, (190, 190, 196))
    return out


def bowtie(out):
    cx, cy = m.NECK_CENTER, 236
    left = [(cx - 2, cy), (cx - 15, cy - 8), (cx - 17, cy + 1), (cx - 13, cy + 9)]
    right = [(2 * cx - x, y) for x, y in left]
    out.alpha_composite(m.shaded_shape([left, right], RED_BOW, outline_color=RED_BOW[0]))
    knot = [(cx - 3, cy - 4), (cx + 3, cy - 4), (cx + 3, cy + 4), (cx - 3, cy + 4)]
    out.alpha_composite(m.shaded_shape([knot], RED_BOW, outline_color=RED_BOW[0]))
    for x0, x1 in ((cx - 4, cx - 8), (cx + 4, cx + 8)):
        tail = [(x0, cy + 3), (x1, cy + 20), (x1 + (3 if x1 > cx else -3), cy + 18), (x0 + (1 if x1 > cx else -1), cy + 4)]
        out.alpha_composite(m.shaded_shape([tail], RED_BOW, outline_color=RED_BOW[0]))


def glasses():
    out = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    d = ImageDraw.Draw(out)
    frame = (96, 58, 62, 255)
    for cx, cy in ((400, 131), (458, 132)):
        r = 23
        d.ellipse([(cx - r) * SS, (cy - r) * SS, (cx + r) * SS, (cy + r) * SS], fill=(255, 255, 255, 34), outline=frame, width=2 * SS)
        d.line([((cx - 10) * SS, (cy - 12) * SS), ((cx + 2) * SS, (cy - 18) * SS)], fill=(255, 255, 255, 120), width=2 * SS)
    d.line([(423 * SS, 128 * SS), (429 * SS, 125 * SS), (435 * SS, 128 * SS)], fill=frame, width=2 * SS)
    d.line([(377 * SS, 127 * SS), (366 * SS, 124 * SS)], fill=frame, width=2 * SS)
    d.line([(481 * SS, 128 * SS), (492 * SS, 125 * SS)], fill=frame, width=2 * SS)
    return out.resize((W, H), Image.LANCZOS)


# The hair silhouette tops out at y~8 (x 430) and falls to y~40 at x 370 and y~56 at x 505, so hat bands follow that
# arch instead of a straight line (a straight band floated beside the head).

def beret():
    """Pink beret on the crown: the dome overhangs the head a little, the band arches over the bangs."""
    pink = ((190, 90, 110), (238, 150, 168), (252, 205, 215))
    dome = (m.bezier((350, 80), (334, 40), (370, 4), (430, 1)) + m.bezier((430, 1), (492, 0), (534, 28), (522, 82))
            + m.bezier((522, 82), (500, 48), (466, 36), (432, 34)) + m.bezier((432, 34), (398, 36), (366, 50), (350, 80)))
    out = m.shaded_shape([dome], pink, outline_color=pink[0])
    band = m.bezier((352, 78), (368, 50), (400, 37), (432, 34)) + m.bezier((432, 34), (466, 36), (500, 48), (520, 80))
    m.stroke(out, band, 4.0, pink[0], alpha=150)
    m.stroke(out, m.bezier((372, 22), (400, 10), (440, 7), (482, 14)), 3.0, pink[2], alpha=160)  # sheen
    stem = [(427, 0), (434, 0), (435, 5), (426, 5)]
    out.alpha_composite(m.shaded_shape([stem], pink, outline_color=pink[0]))
    big = Image.new("RGBA", (W * SS, H * SS), (0, 0, 0, 0))
    flower(big, 502, 44, 8, petal=(255, 236, 240), edge=(224, 150, 170), centre=(236, 170, 70))
    out.alpha_composite(big.resize((W, H), Image.LANCZOS))
    return out


def santa_hat():
    """Floppy Santa hat: red cone flopping to the right, fur band arching over the bangs, fur pom-pom."""
    cone = (m.bezier((356, 74), (350, 28), (394, 4), (444, 2)) + m.bezier((444, 2), (500, 2), (548, 34), (566, 94))
            + [(552, 96)] + m.bezier((552, 96), (540, 74), (528, 68), (512, 72))
            + m.bezier((512, 72), (494, 46), (464, 38), (432, 38)) + m.bezier((432, 38), (400, 40), (372, 52), (356, 74)))
    out = m.shaded_shape([cone], XMAS_RED, outline_color=XMAS_RED[0])
    outer = m.bezier((342, 92), (352, 48), (392, 26), (432, 24)) + m.bezier((432, 24), (474, 26), (512, 48), (526, 92))
    inner = m.bezier((522, 100), (506, 64), (472, 44), (432, 42)) + m.bezier((432, 42), (394, 44), (360, 64), (346, 100))
    out.alpha_composite(fur_layer(m.poly_mask([outer + inner])))
    pom = m.poly_mask([[(562 + 13 * math.cos(2 * math.pi * i / 24), 100 + 13 * math.sin(2 * math.pi * i / 24)) for i in range(24)]])
    out.alpha_composite(fur_layer(pom))
    return out


def pajama_hips(_d):
    """Trousers over the hips and crotch: the skirt is gone, and the thigh layer alone leaves a gap under the top and
    between the legs. Drawn between the legs (498) and the top (500)."""
    hips = [(334, 548), (510, 548), (511, 600), (507, 648), (472, 656), (428, 662), (422, 662), (384, 656), (345, 648), (333, 600)]
    out = m.shaded_shape([hips], PAJ_PINK)
    m.stroke(out, [(425, 570), (425, 658)], 1.2, PAJ_PINK[0], alpha=140)
    # Fade the lower 18 px into the trouser legs below (no hard hem line: it read as shorts over leggings).
    fade = Image.new("L", (W, H), 255)
    fd = ImageDraw.Draw(fade)
    for y in range(636, 664):
        fd.line([(0, y), (W, y)], fill=max(0, int(255 * (663 - y) / 27)))
    out.putalpha(mul(out.getchannel("A"), fade))
    return out


def save(img, out_dir, name):
    img.save(os.path.join(out_dir, name))


# ---------------------------------------------------------------- outfits

def emblem_school(out):
    cx, cy = m.LOGO_CENTER
    shield = [(cx - 10, cy - 12), (cx + 10, cy - 12), (cx + 10, cy + 2), (cx, cy + 13), (cx - 10, cy + 2)]
    out.alpha_composite(m.shaded_shape([shield], NAVY, outline_color=GOLD[1]))
    text_logo(out, "A", (cx, cy - 1), 10, GOLD[2])


OUTFITS = {
    "office": dict(
        torso=dict(panels=("smooth", ROSE), facings=("smooth", ROSE), opening=("smooth", CREAM), seams=ROSE[0],
                   hem_line=ROSE[0], pockets="flap", pocket_color=ROSE[0], placket=CREAM[0],
                   new_buttons=[(452, 382), (452, 432)], button_color=GOLD[1], button_rim=GOLD[0]),
        arms=dict(sleeve=("smooth", ROSE), cuff=("smooth", CREAM), cuff_line=ROSE[0]),
        neck=True, skirt=("smooth", BROWN),
        overlays=[("30_polo_collar", lambda d: collar(d, CREAM), 502)]),
    "pajama": dict(
        torso=dict(panels=("smooth", PAJ_TOP), facings=("smooth", PAJ_TOP), opening=("closed",), necklace=False,
                   front_piping=PIPING, hem_line=PIPING, new_buttons=[(452, 300), (450, 360), (449, 420), (449, 480)],
                   button_color=BUTTON_WHITE, button_rim=PIPING, button_r=3.0),
        arms=dict(sleeve=("smooth", PAJ_TOP), cuff=("smooth", PAJ_TOP), cuff_piping=PIPING, cuff_line=PIPING),
        neck=True, pajama=True,
        overlays=[("30_polo_collar", lambda d: collar(d, PAJ_TOP, tipping=PIPING), 502),
                  ("33_pajama_hips", pajama_hips, 499, "Lower Body Warp", "28_thigh_extension")]),
    "beret_glasses": dict(
        overlays=[("31_glasses", lambda d: glasses(), 502, "Face Warp", "07_face_neck"),
                  ("32_beret", lambda d: beret(), 505, "Face Rotation", "17_ribbon")]),
    "hoodie": dict(
        torso=dict(panels=("smooth", HOODIE), facings=("smooth", HOODIE), opening=("closed",), hem=("knit", HOODIE_RIB),
                   necklace=False, pockets="kangaroo", pocket_color=HOODIE[0]),
        arms=dict(sleeve=("smooth", HOODIE), cuff=("knit", HOODIE_RIB), cuff_line=HOODIE[0]),
        neck=True,
        overlays=[("29_jacket_hood", lambda d: hood(HOODIE, CREAM), 498),
                  ("30_polo_collar", lambda d: neckband(HOODIE_RIB, strings=WHITE), 502)]),
    "school": dict(
        torso=dict(panels=("smooth", NAVY), facings=("smooth", NAVY), opening=("smooth", SHIRT), seams=NAVY[0],
                   hem_line=NAVY[0], pockets="flap", pocket_color=(10, 14, 28), placket=SHIRT[0],
                   new_buttons=[(452, 382), (452, 432)], button_color=GOLD[1], button_rim=GOLD[0], emblem=emblem_school),
        arms=dict(sleeve=("smooth", NAVY), cuff=("smooth", SHIRT), cuff_line=NAVY[0]),
        neck=True, skirt=("knit", NAVY_PLAID),
        overlays=[("30_polo_collar", lambda d: bowtie_collar(d), 502)]),
    "tet": dict(
        torso=dict(panels=("knit", TET_RED), facings=("knit", GOLD), hem=("knit", TET_RED), opening=("keep",),
                   bows=("recolor", GOLD), buttons=("recolor", GOLD), pattern="mai"),
        arms=dict(sleeve=("knit", TET_RED), cuff=("knit", GOLD), mai=True)),
    "christmas": dict(
        torso=dict(panels=("knit", XMAS_RED), facings=("fur",), hem=("fur",), opening=("keep",),
                   bows=("recolor", XMAS_GREEN), buttons=("recolor", GOLD)),
        arms=dict(sleeve=("knit", XMAS_RED), cuff=("fur",)),
        overlays=[("32_santa_hat", lambda d: santa_hat(), 505, "Face Rotation", "17_ribbon")]),
    "sport": dict(
        torso=dict(panels=("smooth", LAVENDER), facings=("smooth", LAVENDER), hem=("smooth", LAV_DARK), opening=("smooth", SHIRT),
                   zipper=LAV_DARK[0], pockets="slit", pocket_color=LAV_DARK[0], seams=LAVENDER[0], necklace=False,
                   emblem=lambda o: text_logo(o, "ASA", (494, 374), 12, WHITE)),
        arms=dict(sleeve=("smooth", LAVENDER), cuff=("smooth", LAV_DARK), stripes=WHITE, cuff_line=LAV_DARK[0]),
        neck=True,
        overlays=[("29_jacket_hood", lambda d: hood(LAVENDER, SHIRT), 498),
                  ("30_polo_collar", lambda d: neckband(SHIRT), 502)]),
}


def bowtie_collar(_d):
    out = collar(_d, SHIRT)
    bowtie(out)
    return out


def build(name):
    o = OUTFITS[name]
    out_dir = os.path.join(ROOT, name, "source", "assets")
    os.makedirs(out_dir, exist_ok=True)
    steps = ["# %s: written by _tools/make_outfits.py; run 'Asa Outfit / 2 Apply outfit step' until DONE, saving between runs" % name]
    has_body = "torso" in o
    if o.get("skirt"):
        steps += ["order\t02_legs_socks_shoes\t498", "order\t28_thigh_extension\t498", "order\t03_skirt\t499"]
    elif o.get("pajama"):
        steps += ["remove\t03_skirt", "remove\t27_skirt_front_panel", "order\t02_legs_socks_shoes\t498", "order\t28_thigh_extension\t498"]
    elif has_body:
        steps += ["order\t03_skirt\t499", "order\t02_legs_socks_shoes\t499"]
    if has_body and o["torso"].get("opening", ("keep",))[0] == "closed" and not o.get("pajama"):
        steps.append("remove\t27_skirt_front_panel")  # the belt panel drawn over the open cardigan front would sit on a closed top
    if o.get("neck"):
        m.neck(SRC, out_dir)
        steps.append("retexture\t07_face_neck\t-")
    if has_body:
        arms(out_dir, o["arms"])
        torso(out_dir, o["torso"])
        match_shoulder_fill(out_dir)
        steps += ["retexture\t05_arm_L\t-", "retexture\t04_arm_R\t-", "retexture\t06_torso_cardigan\t-",
                  "retexture\t26_shoulder_fill\t-", "retexture\t22_cuff_L_join\tParamPalmL=1", "retexture\t23_sleeve_L_open\tParamPalmL=1"]
    if o.get("skirt"):
        skirt(out_dir, o["skirt"])
        steps += ["retexture\t03_skirt\t-", "retexture\t27_skirt_front_panel\t-"]
    if o.get("pajama"):
        pajama_lower(out_dir)
        steps += ["retexture\t28_thigh_extension\t-", "retexture\t02_legs_socks_shoes\t-"]
    for ov in o.get("overlays", []):
        mesh, painter, order = ov[0], ov[1], ov[2]
        parent, ref = (ov[3], ov[4]) if len(ov) > 3 else ("Breath", "06_torso_cardigan")
        save(painter(out_dir), out_dir, mesh + ".png")
        steps.append("overlay\t%s\t%s.png\t%d\t%s\t%s\t8\t5" % (mesh, mesh, order, parent, ref))
    with open(os.path.join(ROOT, name, "outfit.tsv"), "w", encoding="utf-8") as f:
        f.write("\n".join(steps) + "\n")
    # Self-check: every asset is canvas sized and listed in the manifest.
    listed = {s.split("\t")[1] for s in steps if s.startswith(("retexture", "overlay"))}
    for f in os.listdir(out_dir):
        assert Image.open(os.path.join(out_dir, f)).size == (W, H), f
        assert f[:-4] in listed, "unlisted asset " + f
    print(name, "steps:", sum(1 for s in steps if s.startswith(("retexture", "overlay", "remove"))))


def preview(name, path):
    """Approximate composite over the v10 neutral render (hair front on top) for quick review."""
    d = os.path.join(ROOT, name, "source", "assets")
    base = Image.new("RGBA", (W, H), (250, 247, 250, 255))
    base.alpha_composite(m.load(os.path.join(SRC, "before_neutral.png")))
    def L(n):
        p = os.path.join(d, n + ".png")
        return m.load(p) if os.path.exists(p) else None
    order = ["29_jacket_hood", "28_thigh_extension", "02_legs_socks_shoes", "03_skirt", "06_torso_cardigan", "04_arm_R", "05_arm_L",
             "27_skirt_front_panel", "26_shoulder_fill"]
    if OUTFITS[name].get("pajama"):  # skirt removed: paint the thighs region from scratch
        base.alpha_composite(Image.new("RGBA", (W, H), (250, 247, 250, 0)))
    for n in order:
        im = L(n)
        if im is not None:
            base.alpha_composite(im)
    nk = L("07_face_neck")
    if nk is not None:
        base.alpha_composite(nk.crop((0, 180, W, H)), (0, 180))
    for n in ("30_polo_collar", "31_glasses"):
        im = L(n)
        if im is not None:
            base.alpha_composite(im)
    base.alpha_composite(m.load(os.path.join(SRC, "src_18_hair_front.png")))
    for n in ("32_beret", "32_santa_hat"):
        im = L(n)
        if im is not None:
            base.alpha_composite(im)
    base.save(path)


if __name__ == "__main__":
    names = sys.argv[1:] or list(OUTFITS)
    for n in names:
        build(n)
        preview(n, os.path.join(ROOT, n, "qa", "preview.png"))
