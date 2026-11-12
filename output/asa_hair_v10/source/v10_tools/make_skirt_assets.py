"""Paint the two layers that complete the high-waisted skirt (reference sheet: belt visible in the open
cardigan, short skirt, more thigh).

27_skirt_front_panel: the skirt layer (with its own brown belt and gold buckle) shifted up by SKIRT_LIFT,
    clipped to the cardigan opening between the cream plackets, with a soft contact shadow along the
    placket edges. Drawn above the torso; below the cardigan hem it matches the lifted skirt pixel for pixel.
28_thigh_extension: the legs layer is cut flat at y=626; its top rows are stretched upward so a lifting hem
    never shows the cut. Drawn behind the legs and skirt.

Usage: python make_skirt_assets.py <layer_skirt.png> <layer_legs.png> <assets_dir> [preview_bg.png preview_out.png]
"""
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter

SKIRT_LIFT = 105
# Cardigan opening (canvas px), measured on the torso render: inner placket edges per row.
OPENING = [(380, 405, 442), (420, 404, 441), (480, 403, 441), (540, 402, 440), (575, 402, 440)]
PANEL_BOTTOM = 576
LEGS_TOP = 626
THIGH_TOP = 560


def opening_mask(size, top):
    w, h = size
    ss = 4
    big = Image.new("L", (w * ss, h * ss), 0)
    left = [(x0 + 1.0, y) for y, x0, _ in OPENING]
    right = [(x1 - 1.0, y) for y, _, x1 in OPENING][::-1]
    pts = [(x * ss, max(y, top) * ss) for x, y in left + right]
    ImageDraw.Draw(big).polygon(pts, fill=255)
    mask = big.resize((w, h), Image.LANCZOS)
    clip = Image.new("L", (w, h), 0)
    ImageDraw.Draw(clip).rectangle([0, top, w, PANEL_BOTTOM], fill=255)
    return ImageChops.multiply(mask, clip)


def main(skirt_path, legs_path, out_dir, bg_path=None, preview_path=None):
    skirt = Image.open(skirt_path).convert("RGBA")
    w, h = skirt.size
    lifted = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    lifted.paste(skirt.crop((0, SKIRT_LIFT, w, h)), (0, 0))
    top = lifted.getbbox()[1]
    print("lifted skirt bbox", lifted.getbbox())

    mask = opening_mask((w, h), top)
    panel = lifted.copy()
    panel.putalpha(ImageChops.multiply(lifted.split()[3], mask))
    # Contact shadow just inside the plackets: the cardigan sits on top of the skirt.
    edge = Image.new("L", (w, h), 0)
    ed = ImageDraw.Draw(edge)
    for (ya, xa0, xa1), (yb, xb0, xb1) in zip(OPENING, OPENING[1:]):
        ed.line([(xa0 + 1, max(ya, top)), (xb0 + 1, max(yb, top))], fill=90, width=3)
        ed.line([(xa1 - 1, max(ya, top)), (xb1 - 1, max(yb, top))], fill=90, width=3)
    ed.line([(OPENING[0][1], top), (OPENING[0][2], top)], fill=30, width=2)
    edge = edge.filter(ImageFilter.GaussianBlur(1.6))
    shade = ImageChops.invert(edge)
    rgb = ImageChops.multiply(panel.convert("RGB"), Image.merge("RGB", (shade, shade, shade)))
    panel = Image.merge("RGBA", (*rgb.split(), panel.split()[3]))
    panel.save(f"{out_dir}/27_skirt_front_panel.png")
    print("panel bbox", panel.getbbox())

    legs = Image.open(legs_path).convert("RGBA")
    band = legs.crop((0, LEGS_TOP, w, LEGS_TOP + 24))
    stretched = band.resize((w, LEGS_TOP + 24 - THIGH_TOP), Image.BICUBIC)
    thigh = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    thigh.paste(stretched, (0, THIGH_TOP))
    # Fade the very top so nothing hard can show if the hem lifts far.
    a = thigh.split()[3]
    fade = Image.new("L", (w, h), 255)
    fd = ImageDraw.Draw(fade)
    for y in range(THIGH_TOP, THIGH_TOP + 12):
        fd.line([(0, y), (w, y)], fill=int(255 * (y - THIGH_TOP) / 12))
    thigh.putalpha(ImageChops.multiply(a, fade))
    thigh.save(f"{out_dir}/28_thigh_extension.png")
    print("thigh bbox", thigh.getbbox())

    if preview_path:
        bg = Image.open(bg_path).convert("RGBA")
        out = Image.new("RGBA", bg.size, (238, 236, 242, 255))
        out.alpha_composite(bg)
        out.alpha_composite(panel)
        c = out.crop((330, 360, 530, 660))
        c.resize((c.width * 3, c.height * 3), Image.LANCZOS).save(preview_path)


if __name__ == "__main__":
    main(*sys.argv[1:])
