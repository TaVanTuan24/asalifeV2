#!/usr/bin/env python3
"""Repaint the door fixture (door_pastel_wood) in style B and retire the Kenney atlas.

Sources: GenerateImage JPEGs at /workspace/asahome-painted/gen/door_pastel_wood_r{0,1}.jpg
(each wall orientation prompted on its own; no flip, no stand-in). Placement keeps the
Kenney-era world geometry (P inset 8 px from the origin-side edge, P 37.2 px above the
sprite bottom), so doors still stand on the floor line of the wall tile.

After packing, `furniture_a` (asahome_furniture_a.webp, Kenney + procedural) has no
sprite left; the script asserts that and removes the atlas entry and the file.
"""
from __future__ import annotations

import json, sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import pack_painted_next as nx
import pack_painted_pilot as pilot

ASSETS = nx.ASSETS
FID = "door_pastel_wood"
ATLAS_KEY = "fixtures_painted_a"
ATLAS_FILE = "atlases/asahome_fixtures_painted_a.webp"
PLACE = {"mode": "wall", "kind": "hung", "max_w": 84, "max_h": 183, "inset": 8, "below": -37.2}
SRC_URL = "https://github.com/TaVanTuan24/asalifeV2/tree/feature/asahome"


def defringe(im):
    """Kill the faint cyan rim left by keying a JPEG: every pixel within 2 px of the
    transparent edge takes the RGB of the nearest solid interior pixel (alpha kept)."""
    import numpy as np
    from PIL import Image
    from scipy.ndimage import binary_erosion, distance_transform_edt
    a = np.asarray(im.convert("RGBA")).copy()
    inner = binary_erosion(a[..., 3] > 128, iterations=2)
    ring = (a[..., 3] > 0) & ~inner
    _, (iy, ix) = distance_transform_edt(~inner, return_indices=True)
    a[ring, :3] = a[iy[ring], ix[ring], :3]
    return Image.fromarray(a, "RGBA")


def main():
    meta = {"rotations": 3, "place": PLACE}
    frames = {FID: {}}
    for r in (0, 1):
        im = nx.load_source(FID, r, meta)
        placed, anc = nx.place_on_wall(im, r, PLACE)
        placed = defringe(placed)
        nx.PLACED.mkdir(parents=True, exist_ok=True)
        placed.save(nx.PLACED / f"{FID}_r{r}.png")
        frames[FID][r] = (placed, anc)
        print(f"placed {FID} r{r} {placed.size} anchor={anc}")
    atl, boxes = pilot.pack_atlas(frames)
    used_w = max(b[0] + b[2] for b in boxes.values()) + 2
    atl = atl.crop((0, 0, used_w, atl.height))  # two frames only; no need for a 2048-wide sheet
    atl.save(ASSETS / ATLAS_FILE, "WEBP", lossless=True, quality=100, method=6)
    print("atlas", atl.size, (ASSETS / ATLAS_FILE).stat().st_size, "bytes")

    mpath = ASSETS / "manifest.json"
    m = json.loads(mpath.read_text())
    m["atlases"] = [a for a in m["atlases"] if a["key"] != ATLAS_KEY]
    m["atlases"].append({"key": ATLAS_KEY, "file": ATLAS_FILE, "size": [atl.size[0], atl.size[1]]})
    spr = {"atlas": ATLAS_KEY, "frames": {}, "anchors": {}}
    for r, (_, anc) in frames[FID].items():
        spr["frames"][str(r)] = boxes[(FID, r)]
        spr["anchors"][str(r)] = anc
    spr["anchor"] = spr["anchors"]["0"]
    m["sprites"][FID] = spr
    for f in m["fixtures"]:
        if f["id"] == FID:
            f["license"] = "CC0-1.0"
            f["source"] = "AI-generated, owned by project"
            f["sourceAsset"] = "painted-style-B"
            f["licenseSourceId"] = "asalife-own-painted-ai"
    users = [k for k, s in m["sprites"].items() if s["atlas"] == "furniture_a"]
    if users:
        raise SystemExit(f"furniture_a still used by {users}")
    old = [a for a in m["atlases"] if a["key"] == "furniture_a"]
    m["atlases"] = [a for a in m["atlases"] if a["key"] != "furniture_a"]
    mpath.write_text(json.dumps(m, ensure_ascii=False, indent=1) + "\n")
    for a in old:
        p = ASSETS / a["file"]
        if p.exists():
            p.unlink()
            print("removed", p)

    lpath = ASSETS / "licenses.json"
    L = json.loads(lpath.read_text())
    L["assets"] = [a for a in L["assets"] if a["assetId"] != FID]
    L["assets"].append({
        "assetId": FID, "kind": "fixture", "sourceId": "asalife-own-painted-ai",
        "originalAsset": "GenerateImage painted isometric (style B), r0 and r1 prompted separately",
        "originalUrl": SRC_URL,
        "author": "AsaLife project (AI-generated, owned by project)",
        "license": "CC0-1.0", "commercialUse": True, "attributionRequired": False,
        "localPath": f"asahome/assets/manifest.json#sprites.{FID} ({ATLAS_FILE})",
    })
    lpath.write_text(json.dumps(L, ensure_ascii=False, indent=1) + "\n")
    nx.contact_sheet({FID: meta}, frames, nx.PREVIEW / "contact_sheet_door.png", "AsaHome painted door (r0, r1)")
    print("done")


if __name__ == "__main__":
    main()
