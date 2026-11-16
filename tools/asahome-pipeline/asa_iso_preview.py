#!/usr/bin/env python3
"""FIRST ATTEMPT (preview only, NOT wired into the app): Asa 4-direction iso idle + walk from EXISTING approved art.
No redraw: frames are only scaled, mirrored and (idle-back) given a 1-2% breathing squash. Needs approval via
Asa Asset / Asa Reviewer / user before anything goes into asahome/assets.
python3 asa_iso_preview.py --art art/asalife_assets_v3/master --out preview/asa"""
import argparse, json
from pathlib import Path
from PIL import Image, ImageOps

CELL = 384
TARGET_H = 124            # px standing height at iso 1x (~0.95 Blender units; bed 49 px tall, chair back 78 px)
WALK_H_SRC = 332          # measured: walk frames span y 10..342 in the 384 cells
SCALE = TARGET_H / WALK_H_SRC
IDLE_H_SRC = 310          # measured: idle frames span y 32..342 (walk art is drawn ~7% larger; normalise both to TARGET_H)
SCALE_IDLE = TARGET_H / IDLE_H_SRC
OUT_CELL = (144, 144)
FOOT = (72, 128)          # anchor (feet) inside the output cell

def cells(path, n):
    im = Image.open(path).convert("RGBA")
    return [im.crop((i * CELL, 0, (i + 1) * CELL, CELL)) for i in range(n)]

def to_cell(fr, scale=SCALE, src_foot=(192, 342)):
    w, h = round(fr.width * scale), round(fr.height * scale)
    s = fr.convert("RGBa").resize((w, h), Image.LANCZOS).convert("RGBA")
    out = Image.new("RGBA", OUT_CELL, (0, 0, 0, 0))
    out.alpha_composite(s, (round(FOOT[0] - src_foot[0] * scale), round(FOOT[1] - src_foot[1] * scale)))
    return out

def build(art, outfit):
    A = Path(art)
    walk = [to_cell(f) for f in cells(A / f"anim/chibi_{outfit}_walk_8f_384.png", 8)]
    idle_front = [to_cell(f, SCALE_IDLE) for f in cells(A / f"anim/chibi_{outfit}_idle_6f_384.png", 6)]
    side_path = A / f"character/{outfit}/chibi_{outfit}_side.png"
    back_idle = None
    if side_path.exists():
        side = Image.open(side_path).convert("RGBA")
        bb = side.getchannel("A").point(lambda a: 255 if a > 20 else 0).getbbox()
        fb = idle_front[0].getchannel("A").point(lambda a: 255 if a > 20 else 0).getbbox()
        sc = (fb[3] - fb[1]) / (bb[3] - bb[1])
        base = to_cell(side, sc, ((bb[0] + bb[2]) / 2, bb[3]))
        back_idle = []
        for k in (0, 1, 1.6, 1):   # breathing squash %
            sy = 1 - k / 100   # squash about the feet so the anchor never moves
            f = base.resize((OUT_CELL[0], round(OUT_CELL[1] * sy)), Image.LANCZOS)
            c = Image.new("RGBA", OUT_CELL, (0, 0, 0, 0)); c.alpha_composite(f, (0, round(FOOT[1] - FOOT[1] * sy)))
            back_idle.append(c)
    else:
        back_idle = [walk[0]]
    mir = lambda fs: [ImageOps.mirror(f) for f in fs]
    # screen: SE = +x (down-right), SW = +y (down-left), NW = -x, NE = -y
    return {
        "walk_SE": walk, "walk_NE": walk, "walk_SW": mir(walk), "walk_NW": mir(walk),
        "idle_SE": idle_front, "idle_SW": idle_front, "idle_NE": back_idle, "idle_NW": mir(back_idle),
    }

def sheet(frames, path):
    im = Image.new("RGBA", (OUT_CELL[0] * len(frames), OUT_CELL[1]), (0, 0, 0, 0))
    for i, f in enumerate(frames): im.alpha_composite(f, (i * OUT_CELL[0], 0))
    im.save(path, "WEBP", lossless=True, method=6)

if __name__ == "__main__":
    ap = argparse.ArgumentParser(); ap.add_argument("--art", required=True); ap.add_argument("--out", required=True)
    a = ap.parse_args(); out = Path(a.out); (out / "sheets").mkdir(parents=True, exist_ok=True)
    info = {"status": "PREVIEW_ONLY", "cell": OUT_CELL, "footAnchor": FOOT, "targetHeightPx": TARGET_H, "scale": SCALE, "sets": {}}
    for outfit in ("default", "pajama", "office"):
        sets = build(a.art, outfit)
        for k, fs in sets.items():
            sheet(fs, out / "sheets" / f"asa_iso_{outfit}_{k}_{len(fs)}f_144.webp")
        info["sets"][outfit] = {k: len(v) for k, v in sets.items()}
    (out / "asa_iso_preview.json").write_text(json.dumps(info, indent=1))
    print("asa preview sheets ->", out / "sheets")
