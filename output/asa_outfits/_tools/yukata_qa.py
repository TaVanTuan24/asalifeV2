"""Motion QA for the yukata model (renders come from the Editor, physics from the v10 Cubism physics port).

  py _tools/yukata_qa.py frames  -> yukata/qa/frames/request.tsv, then run 'Asa Outfit / 4 Render QA frames'
                                    (150 frames per run; restart Cubism between runs, renderPixels leaks memory)
  py _tools/yukata_qa.py media   -> yukata/qa/yukata_<clip>.gif for the showcase clips and yukata/qa/motion_sheet.png
"""
import importlib.util
import os
import sys

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
YK = os.path.join(HERE, "..", "yukata")
FRAMES = os.path.join(YK, "qa", "frames")
_spec = importlib.util.spec_from_file_location(
    "qa_frames_v10", os.path.join(HERE, "..", "..", "asa_hair_v10", "source", "v10_tools", "make_qa_frames.py"))
qa = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(qa)

CLIPS = ["idle_01", "idle_02", "greeting", "wave", "happy", "shy", "tap", "nod", "look_L", "look_R", "blink", "talk", "wake_up"]
SHOWCASE = ["idle_01", "idle_02", "greeting", "wave", "happy", "shy"]  # every 0.1 s, made into GIFs
BG = (238, 236, 242)


def frames():
    # The tamoto physics take ElbowR/L (0..1) as input; the port assumes -1..1 for unlisted parameters, which would
    # halve their swing compared with the SDK (it normalises around the middle of the real range).
    qa.phys.RANGES.update({"ParamElbowR": (0, 0, 1), "ParamElbowL": (0, 0, 1)})
    qa.CLIPS = CLIPS
    qa.GIF_CLIPS = set(SHOWCASE)
    qa.main(os.path.join(YK, "export"), FRAMES)


def load(path):
    im = Image.open(path).convert("RGBA")
    bg = Image.new("RGBA", im.size, BG + (255,))
    bg.alpha_composite(im)
    return bg.convert("RGB"), im.getchannel("A")


def media():
    font = ImageFont.truetype("C:/Windows/Fonts/bahnschrift.ttf", 16)
    sheet_rows = []
    for clip in CLIPS:
        d = os.path.join(FRAMES, clip)
        files = sorted(f for f in os.listdir(d) if f.endswith(".png")) if os.path.isdir(d) else []
        if not files:
            print("missing frames:", clip)
            continue
        ims = [load(os.path.join(d, f)) for f in files]
        box = None
        for _, a in ims:  # union of the figure (and fan) over the clip, so the GIF frame never cuts it
            b = a.getbbox()
            box = b if box is None else (min(box[0], b[0]), min(box[1], b[1]), max(box[2], b[2]), max(box[3], b[3]))
        box = (max(0, box[0] - 6), 0, min(ims[0][0].width, box[2] + 6), ims[0][0].height)
        if clip in SHOWCASE:
            gif = [im.crop(box).quantize(colors=200, method=Image.Quantize.MEDIANCUT) for im, _ in ims]
            gif[0].save(os.path.join(YK, "qa", "yukata_%s.gif" % clip), save_all=True, append_images=gif[1:], duration=100, loop=0, optimize=True)
        pick = [ims[round(i * (len(ims) - 1) / 5)][0] for i in range(6)]
        row = Image.new("RGB", (6 * 216 + 110, 288), (255, 255, 255))
        ImageDraw.Draw(row).text((8, 130), clip, fill=(40, 40, 60), font=font)
        for i, im in enumerate(pick):
            row.paste(im.resize((216, 288)), (110 + i * 216, 0))
        sheet_rows.append(row)
    sheet = Image.new("RGB", (sheet_rows[0].width, 288 * len(sheet_rows)), (255, 255, 255))
    for i, r in enumerate(sheet_rows):
        sheet.paste(r, (0, i * 288))
    sheet.save(os.path.join(YK, "qa", "motion_sheet.png"))
    print("sheet rows:", len(sheet_rows))


if __name__ == "__main__":
    {"frames": frames, "media": media}[sys.argv[1]]()
