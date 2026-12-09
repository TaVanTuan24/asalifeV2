"""Tuck the v13 front hair behind Asa's cheeks in every atlas.

Used by rebuild_textures.py, which runs every texture fix from the untouched v13 atlases.

The v13 front hair (mesh 18_hair_front, drawn over the face) was cut from a painting whose face is narrower
than the model's, so at rest its side locks cover the left cheek and jaw by ~10 px and the right by ~4 px:
the hair looks like it pierces the cheek. This clears the hair's alpha inside the face outline from the eye
line down to the chin (the fringe above the eyes is untouched), with a 1.5 px feather, so the face edge
shows and the locks read as falling behind the cheeks, as in the approved hair_D painting.

The layer image is in model-canvas pixels and the atlases hold it at scale 1, so each atlas only needs its
offset, found by alpha correlation and checked against the layer's colours and alpha.

shortcut: the tuck is baked into the hair's rest-pose alpha, so it holds only while the face and the front hair
deform together (they share the head deformers; checked over head yaw and pitch). If a rig change lets them
drift apart, replace it with an inverted cheek clipping mask on the front hair in the Cubism Editor.
"""
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

# Face outline in canvas pixels, measured on output/asa_hair_v10/source/v10_assets/ref_render_without_front_hair.png
# (the model rendered without front hair). The top edge is the eye line; on the left a strip runs up the temple
# so the side lock is cut along the face edge, not straight across.
CHEEKS = [(390, 137), (385, 121), (380, 121), (380, 137), (381, 145), (384, 153), (388, 161), (393, 168), (400, 176),
          (410, 183), (422, 190), (430, 193), (438, 190), (450, 182), (459, 174), (466, 165), (471, 156), (475, 146), (478, 136)]


def locate(atlas_alpha, template):
    """Top-left of the template in the atlas, by normalised alpha cross-correlation.

    Only offsets where the template lies fully inside the atlas count: the FFT correlation is circular, and a
    wrapped match would write across the atlas edge.
    """
    th, tw = template.shape
    corr = np.fft.irfft2(np.fft.rfft2(atlas_alpha) * np.fft.rfft2(template[::-1, ::-1], s=atlas_alpha.shape),
                         s=atlas_alpha.shape)
    energy = np.fft.irfft2(np.fft.rfft2(atlas_alpha ** 2) * np.fft.rfft2(np.ones_like(template), s=atlas_alpha.shape),
                           s=atlas_alpha.shape)
    score = corr / np.sqrt(np.maximum(energy, 1e-3))
    score[:th - 1, :] = -np.inf
    score[:, :tw - 1] = -np.inf
    y, x = np.unravel_index(np.argmax(score), score.shape)
    return x - tw + 1, y - th + 1


def prepare(layer_path):
    """The hair piece and the alpha multiplier that tucks it, from the v13 layer image."""
    layer = np.array(Image.open(layer_path).convert("RGBA")).astype(np.float32)
    ys, xs = np.nonzero(layer[..., 3] > 8)
    x0, y0, x1, y1 = xs.min(), ys.min(), xs.max() + 1, ys.max() + 1
    piece = layer[y0:y1, x0:x1]
    mask_img = Image.new("L", (layer.shape[1], layer.shape[0]), 0)
    ImageDraw.Draw(mask_img).polygon(CHEEKS, fill=255)
    mask = np.array(mask_img.filter(ImageFilter.GaussianBlur(0.75))).astype(np.float32)[y0:y1, x0:x1] / 255.0
    own = piece[..., 3] > 0  # pixels of the hair piece; another mesh packed into its face hole is left alone
    return piece, np.where(own, 1.0 - mask, 1.0)


def apply(atlas, prepared, label):
    """Tucks the hair in one RGBA atlas array, in place. Raises if the piece is not where it should be."""
    piece, keep = prepared
    h, w = piece.shape[:2]
    ax, ay = locate(atlas[..., 3].astype(np.float32) / 255.0, piece[..., 3] / 255.0)
    region = atlas[ay:ay + h, ax:ax + w]
    solid = piece[..., 3] > 200
    error = np.abs(region[..., :3][solid].astype(np.float32) - piece[..., :3][solid]).mean()
    touched = keep < 1  # every texel the tuck changes, feather included, must be this piece's own
    alpha_error = np.abs(region[..., 3][touched].astype(np.float32) - piece[..., 3][touched]).max()
    # Colour weighted by alpha over the same texels: faint feather texels count as little as they show.
    premultiplied = lambda img: img[..., :3][touched].astype(np.float32) * img[..., 3:][touched] / 255.0
    feather_error = np.abs(premultiplied(region) - premultiplied(piece)).max()
    if error >= 1.0 or alpha_error > 4 or feather_error > 4:  # 8-bit rounding of the exported atlas
        raise ValueError("%s: hair piece not found at %d,%d (colour error %.2f, alpha error %.0f, feather %.1f)"
                         % (label, ax, ay, error, alpha_error, feather_error))
    region[..., 3] = np.round(region[..., 3] * keep).astype(np.uint8)
    return int((touched & (piece[..., 3] > 8)).sum()), (int(ax), int(ay))
