"""Rebuild all eleven Asa atlases from the untouched v13 originals, all or nothing.

Usage: python rebuild_textures.py <assets/live2d dir> [ribbon_preview.png]

Inputs, pinned: _src/v13_textures/<model>.png (the PR #153 atlases, not committed: extract them with
`git show f42c39a4:androidApp/src/main/assets/live2d/<model>/asa.2048/texture_00.png > _src/v13_textures/<model>.png`),
_src/18_hair_front_split.png (the v13 front-hair layer) and _gen_mouth/mouth_inner_small.png (repainted by Codex
from _gen_mouth/prompt.txt, then shrunk). Every fix starts from the originals, so running this
twice gives the same bytes, and nothing is written unless all eleven atlases pass every check:
  1. tuck_hair_behind_cheeks  side locks fall behind the cheeks
  2. clean_ribbon_clip        no baked hair square behind the ribbon and the clip
  3. paste_mouth              the smaller repainted mouth inner
"""
import io
import os
import sys

import numpy as np
from PIL import Image

import clean_ribbon_clip
import paste_mouth
import tuck_hair_behind_cheeks
from publish import publish

HERE = os.path.dirname(os.path.abspath(__file__))
ORIGINALS = os.path.join(HERE, "_src", "v13_textures")
HAIR_LAYER = os.path.join(HERE, "_src", "18_hair_front_split.png")
MOUTH_ART = os.path.join(HERE, "_gen_mouth", "mouth_inner_small.png")


def main(live2d, preview=None):
    models = sorted(d for d in os.listdir(live2d) if d == "asa" or d.startswith("asa_"))
    originals = sorted(f[:-4] for f in os.listdir(ORIGINALS) if f.endswith(".png"))
    if models != originals or len(models) != 11:
        raise SystemExit("model folders %s do not match the v13 originals %s" % (models, originals))
    atlases = {m: np.array(Image.open(os.path.join(ORIGINALS, m + ".png")).convert("RGBA")) for m in models}
    reference = atlases["asa"].copy()
    hair = tuck_hair_behind_cheeks.prepare(HAIR_LAYER)
    ribbon = clean_ribbon_clip.prepare(reference)
    mouth = paste_mouth.prepare(MOUTH_ART)
    for m, atlas in atlases.items():
        cleared, at = tuck_hair_behind_cheeks.apply(atlas, hair, m)
        clean_ribbon_clip.apply(atlas, reference, ribbon, m)
        paste_mouth.apply(atlas, reference, mouth, m)
        print("%-18s hair at %s, %d px tucked" % (m, at, cleared))
    encoded = {}
    for m, atlas in atlases.items():
        buf = io.BytesIO()
        Image.fromarray(atlas).save(buf, "PNG", optimize=True)
        encoded[os.path.join(live2d, m, "asa.2048", "texture_00.png")] = buf.getvalue()
    if preview:  # in the same publish, so a bad preview path fails before any atlas is replaced
        if os.path.abspath(preview) in {os.path.abspath(p) for p in encoded}:
            raise SystemExit("the preview path is one of the atlases")
        buf = io.BytesIO()
        clean_ribbon_clip.preview(reference, ribbon).save(buf, "PNG")
        encoded[preview] = buf.getvalue()
    publish(encoded)  # every check passed: swap everything in together, rolled back on failure
    print("wrote", len(atlases), "atlases")


if __name__ == "__main__":
    main(*sys.argv[1:])
