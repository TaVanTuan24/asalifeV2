"""Assemble v10 QA media from Editor renders.

  - GIFs (10 fps) for idle_01, idle_02, wave, greeting, look_L, look_R
  - contact sheet: 6 frames from every clip
  - pose sheet: neutral, yaw extremes, 3/4, nod, look up, tilts, max hair swing, next to v8
  - chest coverage: alpha of hair drawn in front of the body over the chest box, v8 vs v10 (informational)

Usage: python make_qa_media.py <qa_v10_dir> <plugin_state_dir> <reference_sheet.png>
"""
import json
import os
import sys

from PIL import Image, ImageDraw

GIFS = ["idle_01", "idle_02", "wave", "greeting", "look_L", "look_R"]
CLIPS = ["idle_01", "idle_02", "wave", "greeting", "tap", "blink", "nod", "look_L", "look_R", "happy", "shy"]
BG = (238, 236, 242, 255)
CROP = (40, 0, 392, 470)   # upper body in the 432x576 render


def on_bg(im):
    bg = Image.new("RGBA", im.size, BG)
    bg.alpha_composite(im.convert("RGBA"))
    return bg


def frames(dir_):
    return [os.path.join(dir_, f) for f in sorted(os.listdir(dir_)) if f.endswith(".png")]


def label(im, text):
    d = ImageDraw.Draw(im)
    d.rectangle([0, 0, im.width, 16], fill=(255, 255, 255, 220))
    d.text((4, 2), text, fill=(40, 40, 40, 255))
    return im


def chest_coverage(front_only_png):
    """Alpha-weighted share of the chest box (canvas 330..530 x 240..420) covered by front hair."""
    im = Image.open(front_only_png).convert("RGBA")
    box = im.crop((330, 240, 530, 420)).split()[3]
    hist = box.histogram()
    total = sum(i * c for i, c in enumerate(hist)) / 255.0
    return total / (box.width * box.height)


def main(qa, state, reference):
    fdir = os.path.join(qa, "frames")
    for clip in GIFS:
        imgs = [on_bg(Image.open(p)).crop(CROP).convert("P", palette=Image.ADAPTIVE) for p in frames(os.path.join(fdir, clip))]
        imgs[0].save(os.path.join(qa, "v10_%s.gif" % clip), save_all=True, append_images=imgs[1:], duration=100, loop=0, disposal=2)

    cell_w, cell_h = 176, 235
    sheet = Image.new("RGBA", (cell_w * 6, cell_h * len(CLIPS)), (255, 255, 255, 255))
    for r, clip in enumerate(CLIPS):
        fs = frames(os.path.join(fdir, clip))
        picks = [fs[round(i * (len(fs) - 1) / 5)] for i in range(6)]
        for c, p in enumerate(picks):
            im = on_bg(Image.open(p)).crop(CROP).resize((cell_w, cell_h), Image.LANCZOS)
            sheet.paste(label(im, "%s %d/5" % (clip, c) if c else clip), (c * cell_w, r * cell_h))
    sheet.convert("RGB").save(os.path.join(qa, "v10_contact_sheet.png"))

    with open(os.path.join(fdir, "poses.json"), encoding="utf-8") as f:
        names = json.load(f)
    pose_files = frames(os.path.join(fdir, "poses"))
    before = on_bg(Image.open(os.path.join(state, "v10_before_neutral.png")).resize((432, 576), Image.LANCZOS)).crop(CROP)
    tiles = [label(before.copy(), "v8 neutral")] + [label(on_bg(Image.open(p)).crop(CROP), n) for p, n in zip(pose_files, names)]
    cols = 5
    rows = (len(tiles) + cols - 1) // cols
    w, h = tiles[0].size
    poses = Image.new("RGBA", (w * cols, h * rows), (255, 255, 255, 255))
    for i, t in enumerate(tiles):
        poses.paste(t, ((i % cols) * w, (i // cols) * h))
    if os.path.exists(reference):
        ref = Image.open(reference).convert("RGBA")
        ref.thumbnail((w * cols, 600))
        out = Image.new("RGBA", (poses.width, poses.height + ref.height + 10), (255, 255, 255, 255))
        out.paste(poses, (0, 0))
        out.paste(ref, (0, poses.height + 10))
        poses = out
    poses.convert("RGB").save(os.path.join(qa, "v10_pose_sheet.png"))

    v8 = chest_coverage(os.path.join(state, "v10_before_front_only.png"))
    v10 = chest_coverage(os.path.join(state, "v10_front_only.png"))
    # The hair drapes over the shoulders as in the reference sheet, so coverage is reported, not gated.
    text = "chest coverage by front-drawn hair: v8 %.1f%%  v10 %.1f%% (hair over the shoulders, tips at the first button)" % (
        v8 * 100, v10 * 100)
    print(text)
    with open(os.path.join(qa, "chest_coverage.txt"), "w", encoding="utf-8") as f:
        f.write(text + "\n")


if __name__ == "__main__":
    main(*sys.argv[1:])
