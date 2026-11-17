#!/usr/bin/env python3
"""vc21: near-footboard overlay for painted beds at r2/r3 (blanket was drawn over the footboard).

Cuts the bed's OWN wood pixels in the near-end columns (right end at r2, left end at r3).
r0/r1 stay empty: the footboard is already on the far side under Asa. Drawn after Asa
(sort bias +2) via furniture `frontOverlay`, same anchors as the bed sprite.
"""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "asahome" / "assets"
ATLAS_KEY = "furniture_overlays_b"
ATLAS_FILE = "atlases/asahome_furniture_overlays_b.webp"

# sprite-local inclusive x-ranges of the near footboard (wood only). r0/r1 unused.
BANDS = {
    "bed_single_pink": {2: (115, 180), 3: (0, 62)},
    "bed_double_lavender": {2: (118, 239), 3: (0, 62)},
}


def wood(a):
    R, G, B, A = (a[..., i].astype(int) for i in range(4))
    return (A > 128) & (R - B > 45) & (R > G) & (G > B) & (R < 235)


def front(frame: np.ndarray, xs) -> np.ndarray:
    out = np.zeros_like(frame)
    if xs is None:
        return out
    x0, x1 = xs
    h, w = frame.shape[:2]
    m = np.zeros((h, w), bool)
    m[:, max(0, x0):min(w, x1 + 1)] = True
    keep = m & wood(frame)
    out[keep] = frame[keep]
    return out


def main():
    mpath = ASSETS / "manifest.json"
    m = json.loads(mpath.read_text())
    cuts = {}  # (fid, r) -> (cut, box)
    x, hmax = 1, 0
    for fid, bands in BANDS.items():
        s = m["sprites"][fid]
        atl = next(a for a in m["atlases"] if a["key"] == s["atlas"])
        src = np.asarray(Image.open(ASSETS / atl["file"]).convert("RGBA"))
        for r in range(4):
            fx, fy, fw, fh = s["frames"][str(r)]
            cut = front(src[fy:fy + fh, fx:fx + fw], bands.get(r))
            cuts[(fid, r)] = (cut, [x, 1, fw, fh], s)
            x += fw + 2
            hmax = max(hmax, fh)
    sheet = np.zeros((hmax + 2, x + 1, 4), np.uint8)
    for (fid, r), (cut, box, _) in cuts.items():
        bx, by, bw, bh = box
        sheet[by:by + bh, bx:bx + bw] = cut
    (ASSETS / ATLAS_FILE).parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(sheet, "RGBA").save(ASSETS / ATLAS_FILE, "WEBP", lossless=True, quality=100, method=6)
    m["atlases"] = [a for a in m["atlases"] if a["key"] != ATLAS_KEY]
    m["atlases"].append({"key": ATLAS_KEY, "file": ATLAS_FILE, "size": [int(sheet.shape[1]), int(sheet.shape[0])]})
    for fid in BANDS:
        key = f"{fid}__front"
        s = m["sprites"][fid]
        m["sprites"][key] = {
            "atlas": ATLAS_KEY,
            "frames": {str(r): ([0, 0, 0, 0] if bands.get(r) is None else cuts[(fid, r)][1]) for r in range(4)},
            "anchors": {str(r): ([0, 0] if bands.get(r) is None else s["anchors"][str(r)]) for r in range(4)},
            "anchor": s["anchor"],
        }
        for f in m["furniture"]:
            if f["id"] == fid:
                f["frontOverlay"] = key
    mpath.write_text(json.dumps(m, indent=1, ensure_ascii=False) + "\n")
    lpath = ASSETS / "licenses.json"
    L = json.loads(lpath.read_text())
    for fid in BANDS:
        key = f"{fid}__front"
        if not any(a["assetId"] == key for a in L["assets"]):
            base = dict(next(a for a in L["assets"] if a["assetId"] == fid))
            base["assetId"] = key
            base["originalAsset"] = f"cut of {fid} (near footboard at r2/r3, no new art)"
            base["localPath"] = f"asahome/assets/manifest.json#sprites.{key} ({ATLAS_FILE})"
            i = next(i for i, a in enumerate(L["assets"]) if a["assetId"] == fid)
            L["assets"].insert(i + 1, base)
    lpath.write_text(json.dumps(L, indent=1, ensure_ascii=False) + "\n")
    counts = {f"{fid}_r{r}": int((cut[..., 3] > 0).sum()) for (fid, r), (cut, _, _) in cuts.items()}
    print("overlay", sheet.shape[1], "x", sheet.shape[0], counts)


if __name__ == "__main__":
    main()
