#!/usr/bin/env python3
"""Round E UX: defringe the painted furniture atlases (edge cleanup only, no redraw).

Every pixel with alpha < 255 takes the RGB of the nearest fully opaque pixel; alpha is unchanged.
Bilinear filtering then no longer pulls dark or white fringe colour from transparent texels into
the edges. Applied at export time to the git-ignored copy under asahome/engine/assets, so the source
art in asahome/assets stays byte-identical.

  python3 scripts/asahome-defringe.py IN.webp [OUT.webp] [--crop x,y,w,h --before B.png --after A.png]
"""
import sys

import numpy as np
from PIL import Image
from scipy import ndimage


def defringe(im: Image.Image) -> Image.Image:
    a = np.array(im.convert("RGBA"))
    alpha = a[..., 3]
    opaque = alpha == 255
    if not opaque.any() or opaque.all():
        return Image.fromarray(a, "RGBA")
    # nearest opaque pixel for every pixel (Euclidean)
    _, (iy, ix) = ndimage.distance_transform_edt(~opaque, return_indices=True)
    out = a.copy()
    soft = ~opaque
    out[soft, :3] = a[iy[soft], ix[soft], :3]
    return Image.fromarray(out, "RGBA")


def soften_alpha(im: Image.Image) -> Image.Image:
    """Review round J: a hard 0/255 alpha mask (the rain-on-glass overlays) leaves a stair of the
    frame's cream rebate pixels along each diagonal pane edge, and the stairs show once the room
    zooms it ~2x. The mask grows by one pixel (at 75 %) over that rebate stair, then the edge takes
    the 3x3 mean: a smooth ramp. Pixels two or more inside the pane stay 255; RGB is extended from
    the nearest mask pixel (no dark rim). Deterministic, the source art is untouched."""
    a = np.array(im.convert("RGBA"))
    inside = a[..., 3] >= 128
    if not inside.any() or inside.all():
        return Image.fromarray(a, "RGBA")
    _, (iy, ix) = ndimage.distance_transform_edt(~inside, return_indices=True)
    out = a.copy()
    out[..., :3] = a[iy, ix, :3]
    alpha = np.where(inside, 255.0, 0.0)
    ring = ndimage.binary_dilation(inside) & ~inside
    alpha[ring] = 255.0 * 0.75
    alpha = ndimage.uniform_filter(alpha, size=3, mode="constant", cval=0.0)
    alpha = np.where(ndimage.binary_erosion(inside, border_value=1), 255.0, alpha)
    out[..., 3] = np.clip(np.round(alpha), 0, 255).astype(np.uint8)
    return Image.fromarray(out, "RGBA")


def check_versions(req_path: str) -> int:
    """Round G TECH: exit 1 unless numpy / scipy / Pillow match the pinned requirements file."""
    import PIL
    import scipy
    have = {"numpy": np.__version__, "scipy": scipy.__version__, "pillow": PIL.__version__}
    bad = []
    for line in open(req_path, encoding="utf-8"):
        line = line.split("#", 1)[0].strip()
        if "==" not in line:
            continue
        name, want = (x.strip() for x in line.split("==", 1))
        got = have.get(name.lower())
        if got != want:
            bad.append(f"{name} {got} (pinned {want})")
    if bad:
        print("defringe: version mismatch: " + ", ".join(bad) + f"; pip install -r {req_path} (or ASAHOME_DEFRINGE_ANY_VERSION=1)", file=sys.stderr)
        return 1
    print("defringe: pinned versions ok " + " ".join(f"{k}={v}" for k, v in have.items()))
    return 0


def main(argv):
    if argv[:1] == ["--check-versions"]:
        return check_versions(argv[1])
    args = [x for x in argv if not x.startswith("--")]
    opts = {}
    i = 0
    while i < len(argv):
        if argv[i] == "--soften-alpha":
            i += 1
        elif argv[i].startswith("--"):
            opts[argv[i][2:]] = argv[i + 1]
            i += 2
        else:
            i += 1
    src = args[0]
    dst = args[1] if len(args) > 1 else src
    im = Image.open(src)
    out = soften_alpha(im) if "--soften-alpha" in argv else defringe(im)
    if dst.lower().endswith(".png"):
        out.save(dst, "PNG", optimize=False, compress_level=9)   # deterministic (no time chunk)
    else:
        out.save(dst, "WEBP", lossless=True, quality=100, method=6, exact=True)
    if "crop" in opts:
        x, y, w, h = [int(v) for v in opts["crop"].split(",")]
        def show(img, path):
            c = img.convert("RGBA").crop((x, y, x + w, y + h))
            # composite on a mid-grey and upscale 4x nearest, then a bilinear 2x like the room zoom
            bg = Image.new("RGBA", c.size, (128, 128, 128, 255))
            bg.alpha_composite(c.resize(c.size, Image.NEAREST))
            big = c.resize((w * 4, h * 4), Image.BILINEAR)
            bg2 = Image.new("RGBA", big.size, (60, 60, 70, 255))
            bg2.alpha_composite(big)
            bg2.save(path)
        show(im, opts["before"])
        show(out, opts["after"])


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]) or 0)
