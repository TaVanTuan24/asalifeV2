"""Drop a repainted mouth-inner piece into every Asa atlas.

Used by rebuild_textures.py, which runs every texture fix from the untouched v13 atlases.

The mouth inner sits at the same 20x14 px spot (MOUTH_BOX) in all eleven 2048 atlases. The new art is
downscaled into that box; its alpha is capped by the old alpha, so nothing lands outside the silhouette the
mesh was cut for.
"""
import numpy as np
from PIL import Image, ImageChops

MOUTH_BOX = (1402, 1172, 1422, 1186)


def prepare(art):
    """The mouth art shrunk into the 20x14 box, premultiplied so the transparent surround does not darken it."""
    w, h = MOUTH_BOX[2] - MOUTH_BOX[0], MOUTH_BOX[3] - MOUTH_BOX[1]
    return Image.open(art).convert("RGBA").convert("RGBa").resize((w, h), Image.LANCZOS).convert("RGBA")


def apply(atlas, reference, new, label):
    """Pastes the mouth into one RGBA atlas array, in place, inside the old silhouette the mesh was cut for."""
    x0, y0, x1, y1 = MOUTH_BOX
    old = atlas[y0:y1, x0:x1]
    if not np.array_equal(old, reference[y0:y1, x0:x1]):
        raise ValueError(label + ": mouth pixels differ from the other atlases")
    piece = new.copy()
    piece.putalpha(ImageChops.darker(Image.fromarray(old[..., 3]), new.getchannel("A")))
    atlas[y0:y1, x0:x1] = np.array(piece)
