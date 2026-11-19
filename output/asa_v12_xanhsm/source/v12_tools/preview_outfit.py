"""Offline preview of the repainted outfit over the v10 neutral render (approximate layer order).

Usage: python preview_outfit.py <v12_assets_dir> <hair_front_only.png> <out.png>
"""
import os
import sys

from PIL import Image


def main(assets, hair_front, out_path):
    def L(name):
        return Image.open(os.path.join(assets, name)).convert("RGBA")
    base = Image.new("RGBA", (864, 1152), (250, 247, 250, 255))
    base.alpha_composite(L("src/v12_before_neutral.png"))
    for name in ["29_jacket_hood.png", "06_torso_cardigan.png", "04_arm_R.png", "05_arm_L.png", "26_shoulder_fill.png"]:
        base.alpha_composite(L(name))
    neck = L("07_face_neck.png")
    base.alpha_composite(neck.crop((0, 180, 864, 1152)), (0, 180))  # below the mouth only
    base.alpha_composite(L("30_polo_collar.png"))
    base.alpha_composite(Image.open(hair_front).convert("RGBA"))
    base.save(out_path)


if __name__ == "__main__":
    main(*sys.argv[1:])
