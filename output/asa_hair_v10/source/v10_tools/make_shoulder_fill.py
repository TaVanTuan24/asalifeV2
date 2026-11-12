"""Paint 26_shoulder_fill: shoulder caps for the cardigan that v8's front hair used to hide.

The torso (a vest with cream armhole trim) and the arms were cut flat where the hair covered them.
With the hair behind the body that flat top and the trim show. This cap sits ABOVE torso and arms
(draw order 501) and below the front hair (502). It is painted from the cardigan itself: the knit
just below the arm tops is mirrored upward, masked by a hand-placed shoulder curve, shaded, outlined,
and faded out at the bottom and next to the collar so it melts into the real knit.

Usage: python make_shoulder_fill.py <render_without_front_hair.png> <out.png> [<after_neutral.png> <front_only.png> <preview.png>]
"""
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter

MIRROR_Y = 252          # canvas row the knit is mirrored about (clean knit below the arm-top outlines)
CENTER_X = 429.0        # collar centre (canvas)
INNER = 37.0            # keep this far from the centre: the turtleneck collar sits there
# Left shoulder line (screen left, canvas px), from beside the collar out and down into the sleeve.
LEFT = [(388, 197), (374, 199), (359, 202), (344, 206), (330, 211), (318, 218), (309, 227), (304, 237), (302, 250)]
FADE_TOP, FADE_BOTTOM = 246, 258   # bottom fade into the real knit
LINE = (146, 92, 96)
SS = 4                  # supersampling for anti-aliased mask and line


def mirror_knit(render):
    w, h = render.size
    out = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    band = render.crop((0, MIRROR_Y, w, MIRROR_Y + 50)).transpose(Image.FLIP_TOP_BOTTOM)
    out.paste(band, (0, MIRROR_Y - 50))
    out.paste(render.crop((0, MIRROR_Y, w, h)), (0, MIRROR_Y))
    return out


def side_polygon(points):
    # Shoulder curve, then straight down to the fade bottom and back in to the inner limit.
    last_x = points[-1][0]
    inner_x = points[0][0]
    return points + [(last_x, FADE_BOTTOM + 2), (inner_x, FADE_BOTTOM + 2)]


def mirrored(points):
    return [(2 * CENTER_X - x, y) for x, y in points]


def main(render_path, out_path, after_path=None, front_path=None, preview_path=None):
    render = Image.open(render_path).convert("RGBA")
    w, h = render.size
    assert (w, h) == (864, 1152), "expects the 864x1152 canvas render"
    knit = mirror_knit(render).convert("RGB")

    # Mask (supersampled polygon), faded at the bottom and near the collar.
    big = Image.new("L", (w * SS, h * SS), 0)
    d = ImageDraw.Draw(big)
    for poly in (side_polygon(LEFT), side_polygon(mirrored(LEFT))):
        d.polygon([(x * SS, y * SS) for x, y in poly], fill=255)
    mask = big.resize((w, h), Image.LANCZOS)
    fade = Image.new("L", (w, h), 255)
    fd = ImageDraw.Draw(fade)
    for y in range(FADE_TOP, h):
        fd.line([(0, y), (w, y)], fill=max(0, int(255 * (1 - (y - FADE_TOP) / (FADE_BOTTOM - FADE_TOP)))))
    for x in range(w):
        dist = abs(x - CENTER_X) - INNER
        if dist < 6:
            fd.line([(x, 0), (x, h)], fill=0 if dist <= 0 else int(255 * dist / 6))
    mask = ImageChops.multiply(mask, fade)
    # Only keep mirrored pixels that are knit (bright pink/cream): the arm outline, hair and transparent
    # background next to the sleeve would otherwise mirror up as dark specks at the shoulder edge.
    knit_alpha = mirror_knit(render).split()[3]
    bright = ImageChops.multiply(knit.split()[0].point(lambda v: 255 if v > 195 else 0), knit_alpha.point(lambda v: 255 if v > 250 else 0))
    mask = ImageChops.multiply(mask, bright.filter(ImageFilter.MinFilter(3)).filter(ImageFilter.GaussianBlur(0.8)))

    # Shade towards the shoulder line (form turning away), lighter mid-cap.
    shade = Image.new("L", (w, h), 255)
    sd = ImageDraw.Draw(shade)
    for i in range(12):
        tone = int(212 + 3.5 * i)
        sd.line(LEFT, fill=tone, width=2)
        sd.line(mirrored(LEFT), fill=tone, width=2)
        LEFT_i = [(x + 0.35 * i, y + i) for x, y in LEFT]
        sd.line(LEFT_i, fill=tone, width=2)
        sd.line(mirrored(LEFT_i), fill=tone, width=2)
    shade = shade.filter(ImageFilter.GaussianBlur(2.2))
    shaded = ImageChops.multiply(knit, Image.merge("RGB", (shade, shade, shade)))

    # putalpha, not paste-with-mask: paste would blend RGB towards the transparent black and darken the fade.
    fill = shaded.convert("RGBA")
    fill.putalpha(mask)

    # Anti-aliased outline along the shoulder curve, fading where the mask fades.
    line_big = Image.new("L", (w * SS, h * SS), 0)
    ld = ImageDraw.Draw(line_big)
    for pts in (LEFT, mirrored(LEFT)):
        ld.line([(x * SS, y * SS) for x, y in pts], fill=255, width=int(1.4 * SS), joint="curve")
    line_mask = ImageChops.multiply(line_big.resize((w, h), Image.LANCZOS), fade)
    line_layer = Image.new("RGBA", (w, h), LINE + (0,))
    line_layer.putalpha(line_mask)
    fill.alpha_composite(line_layer)
    fill.save(out_path)
    print("bbox", fill.getbbox())

    if preview_path:
        prev = Image.open(after_path).convert("RGBA")
        prev.alpha_composite(fill)
        prev.alpha_composite(Image.open(front_path).convert("RGBA"))
        bg = Image.new("RGBA", prev.size, (40, 160, 60, 255))
        bg.alpha_composite(prev)
        c = bg.crop((270, 160, 590, 300))
        c.resize((c.width * 3, c.height * 3), Image.LANCZOS).save(preview_path)


if __name__ == "__main__":
    main(*sys.argv[1:])
