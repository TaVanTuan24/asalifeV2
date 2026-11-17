#!/usr/bin/env python3
"""vc19: front-rail overlay for bed_bunk_sky (sprite `bed_bunk_sky__front`, atlas `furniture_overlays_a`).

Asa's sleep art (lying on the lower bunk) is taller than the gap under the upper bunk, so with the
plain depth order (bed, then Asa +1) her head and blanket cover the upper bunk's front rails and the
front posts. The overlay is a cut of the bunk's OWN pixels — no new art — that the engine draws after
Asa (sort bias +2, same rect/anchor as the bed): for each rotation, the wood-coloured pixels inside
hand-measured bands for the parts nearer the camera than the mattress (front posts, the upper bunk's
front bars, the lower bunk's front rail, the ladder and the foot end). Back posts, back rails and the
head end stay under Asa. Same frame size and anchors as the bed sprite, so it registers 1:1.

Choice (vc19): rails/posts only. Overlaying the whole upper bunk (physically "more right" — it is above
her) hides her face in r0/r2 because the sleep art is taller than the gap; the user asked for the rail
over Asa, so her hair may still show a few px above the upper bunk's front bar.
"""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "asahome" / "assets"
FID = "bed_bunk_sky"
KEY = "bed_bunk_sky__front"
ATLAS_KEY = "furniture_overlays_a"
ATLAS_FILE = "atlases/asahome_furniture_overlays_a.webp"


def wood(a):
    R, G, B, A = (a[..., i].astype(int) for i in range(4))
    return (A > 128) & (R - B > 45) & (R > G) & (G > B) & (R < 235)


def band(x0, x1, top, bot, solid=False):
    return (x0, x1, top, bot, solid)


def col(x0, x1):
    return band(x0, x1, lambda x: -1, lambda x: 999)


def rect(x0, x1, y0, y1):
    return band(x0, x1, lambda x: y0, lambda x: y1)


# sprite-local px per rotation (measured from wood runs of the painted frames, see docstring)
BANDS = {
    0: [col(2, 11), col(108, 120), rect(80, 110, 95, 200),
        band(2, 120, lambda x: 35 + 0.57 * x, lambda x: 61 + 0.57 * x),
        band(2, 120, lambda x: 108 + 0.6 * x, lambda x: 138 + 0.6 * x),
        band(118, 161, lambda x: 85 - 0.62 * (x - 120), lambda x: 200)],
    1: [col(2, 63), rect(63, 87, 92, 205),
        band(60, 171, lambda x: 75 - 0.55 * (x - 90), lambda x: 110 - 0.55 * (x - 90)),
        band(60, 171, lambda x: 164 - 0.6 * (x - 90), lambda x: 182 - 0.6 * (x - 90)), col(160, 171)],
    2: [col(5, 13), col(110, 120), rect(2, 42, 52, 156),
        band(2, 120, lambda x: 45 + 0.55 * x, lambda x: 69 + 0.55 * x),
        band(2, 120, lambda x: 108 + 0.6 * x, lambda x: 124 + 0.6 * x),
        band(118, 161, lambda x: -1, lambda x: 200)],
    3: [col(2, 68), rect(134, 161, 52, 168),
        band(60, 171, lambda x: 137 - 0.6 * x, lambda x: 169 - 0.6 * x),
        band(60, 171, lambda x: 225 - 0.6 * x, lambda x: 242 - 0.6 * x), col(159, 171)],
}


def front(frame: np.ndarray, r: int) -> np.ndarray:
    h, w = frame.shape[:2]
    m = np.zeros((h, w), bool)      # wood only (posts, rails, ladder, foot end)
    sm = np.zeros((h, w), bool)     # solid bands (every opaque pixel); unused for the bunk, see notes
    for x0, x1, top, bot, solid in BANDS[r]:
        for x in range(max(0, x0), min(w, x1 + 1)):
            a = int(max(0, np.floor(top(x))))
            b = int(min(h - 1, np.ceil(bot(x))))
            (sm if solid else m)[a:b + 1, x] = True
    keep = (m & wood(frame)) | (sm & (frame[..., 3] > 128))
    out = frame.copy()
    out[~keep] = 0
    return out


def main():
    mpath = ASSETS / "manifest.json"
    m = json.loads(mpath.read_text())
    s = m["sprites"][FID]
    atl = next(a for a in m["atlases"] if a["key"] == s["atlas"])
    src = np.asarray(Image.open(ASSETS / atl["file"]).convert("RGBA"))
    cuts, x, hmax = {}, 1, 0
    for r in range(4):
        fx, fy, fw, fh = s["frames"][str(r)]
        cut = front(src[fy:fy + fh, fx:fx + fw], r)
        cuts[r] = (cut, [x, 1, fw, fh])
        x += fw + 2
        hmax = max(hmax, fh)
    sheet = np.zeros((hmax + 2, x + 1, 4), np.uint8)
    for r, (cut, (bx, by, bw, bh)) in cuts.items():
        sheet[by:by + bh, bx:bx + bw] = cut
    (ASSETS / ATLAS_FILE).parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(sheet, "RGBA").save(ASSETS / ATLAS_FILE, "WEBP", lossless=True, quality=100, method=6)
    m["atlases"] = [a for a in m["atlases"] if a["key"] != ATLAS_KEY]
    m["atlases"].append({"key": ATLAS_KEY, "file": ATLAS_FILE, "size": [sheet.shape[1], sheet.shape[0]]})
    m["sprites"][KEY] = {"atlas": ATLAS_KEY, "frames": {str(r): b for r, (_, b) in cuts.items()},
                         "anchors": {str(r): s["anchors"][str(r)] for r in range(4)}, "anchor": s["anchor"]}
    for f in m["furniture"]:
        if f["id"] == FID:
            f["frontOverlay"] = KEY
    mpath.write_text(json.dumps(m, indent=1, ensure_ascii=False) + "\n")
    lpath = ASSETS / "licenses.json"
    L = json.loads(lpath.read_text())
    if not any(a["assetId"] == KEY for a in L["assets"]):
        base = dict(next(a for a in L["assets"] if a["assetId"] == FID))
        base["assetId"] = KEY
        base["originalAsset"] = f"cut of {FID} (front rails/posts, no new art)"
        base["localPath"] = f"asahome/assets/manifest.json#sprites.{KEY} ({ATLAS_FILE})"
        i = next(i for i, a in enumerate(L["assets"]) if a["assetId"] == FID)
        L["assets"].insert(i + 1, base)
        lpath.write_text(json.dumps(L, indent=1, ensure_ascii=False) + "\n")
    print("overlay", sheet.shape[1], "x", sheet.shape[0], {r: int((c[..., 3] > 0).sum()) for r, (c, _) in cuts.items()})


if __name__ == "__main__":
    main()
