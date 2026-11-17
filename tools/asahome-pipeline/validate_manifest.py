#!/usr/bin/env python3
"""Validates asahome/assets: manifest schema, sprite/atlas consistency, licenses, APK-checker rules.
Exit 1 on any error.  python3 validate_manifest.py [--assets asahome/assets] [--renders CACHE/render]"""
import argparse, json, sys
from pathlib import Path
from PIL import Image

CATEGORIES = {"BED", "SEATING", "TABLE", "STORAGE", "DECOR", "LIGHT", "PLANT", "RUG", "WALL", "ELECTRONICS"}
LAYERS = {"FLOOR", "WALL", "SURFACE"}
INTERACTIONS = {None, "SLEEP", "SIT", "READ"}
FACING = {"N", "E", "S", "W"}
OK_LICENSES = {"CC0-1.0", "CC-BY-4.0", "CC-BY-3.0", "MIT"}

def main():
    ap = argparse.ArgumentParser()
    root = Path(__file__).resolve().parents[2]
    ap.add_argument("--assets", default=str(root / "asahome/assets")); ap.add_argument("--renders", default=None)
    a = ap.parse_args()
    A = Path(a.assets); err = []; warn = []
    m = json.load(open(A / "manifest.json")); lic = json.load(open(A / "licenses.json"))
    for k in ("catalogVersion", "bridgeProtocol", "tile", "atlases", "sprites", "furniture", "houses", "rooms", "styles"):
        if k not in m: err.append(f"manifest missing '{k}'")
    if m["tile"] != {"width": 128, "height": 64}: err.append("tile must be 128x64")
    # atlases
    atl = {}
    for at in m["atlases"]:
        p = A / at["file"]
        if not p.exists(): err.append(f"atlas file missing {p}"); continue
        im = Image.open(p)
        if im.format != "WEBP": err.append(f"{p} is not WebP")
        if list(im.size) != at["size"]: err.append(f"{p} size {im.size} != manifest {at['size']}")
        if max(im.size) > 2048: err.append(f"{p} exceeds 2048")
        atl[at["key"]] = im.convert("RGBA")
    # sprites
    for key, s in m["sprites"].items():
        if s["atlas"] not in atl: err.append(f"sprite {key}: unknown atlas {s['atlas']}"); continue
        W, H = atl[s["atlas"]].size
        for fk, (x, y, w, h) in s["frames"].items():
            if w <= 0 or h <= 0:
                if not str(key).endswith("__front"):
                    err.append(f"sprite {key}/{fk}: empty frame")
                continue
            if x < 0 or y < 0 or x + w > W or y + h > H: err.append(f"sprite {key}/{fk}: rect out of atlas")
            elif atl[s["atlas"]].crop((x, y, x + w, y + h)).getchannel("A").getbbox() is None:
                # front overlays may be empty at rotations where nothing sits in front of Asa (bed footboards r0/r1)
                if not str(key).endswith("__front"):
                    err.append(f"sprite {key}/{fk}: empty frame")
            if fk not in s.get("anchors", {}): err.append(f"sprite {key}/{fk}: no anchor")
    # furniture
    ids = set(); cats = set(); inter = set()
    for f in m["furniture"]:
        fid = f["id"]
        if fid in ids: err.append(f"duplicate furniture id {fid}")
        ids.add(fid)
        if f["category"] not in CATEGORIES: err.append(f"{fid}: category {f['category']}")
        if f["layer"] not in LAYERS: err.append(f"{fid}: layer {f['layer']}")
        if f["interaction"] not in INTERACTIONS: err.append(f"{fid}: interaction {f['interaction']}")
        if not (isinstance(f["price"], int) and f["price"] > 0): err.append(f"{fid}: price must be > 0")
        fw, fh = f["footprint"]
        if not (1 <= fw <= 4 and 1 <= fh <= 4): err.append(f"{fid}: footprint {f['footprint']}")
        if not (1 <= f["rotations"] <= 15): err.append(f"{fid}: rotations mask")
        s = m["sprites"].get(f["sprite"])
        if not s: err.append(f"{fid}: sprite missing"); continue
        for r in range(4):
            if f["rotations"] >> r & 1 and str(r) not in s["frames"]: err.append(f"{fid}: rotation {r} allowed but no frame")
        if f["layer"] == "WALL" and f["rotations"] != 0b0011: err.append(f"{fid}: WALL items must allow exactly rotations 0,1")
        if f["layer"] == "WALL" and fh != 1: err.append(f"{fid}: WALL footprint at rotation 0 must be [w,1] (cells on y==0, ADR-010)")
        if f["layer"] == "WALL":   # ADR-010: r0 sprite is the y==0 (NE) wall -> its footprint diamond runs down-right from the anchor
            fr0 = s["frames"]["0"]; fr1 = s["frames"]["1"]
            a0 = s["anchors"]["0"]; a1 = s["anchors"]["1"]
            if not (a0[0] < fr0[2] / 2 + 8 and a1[0] > fr1[2] / 2 - 8): warn.append(f"{fid}: wall anchors look unswapped")
        if f["license"] not in OK_LICENSES: err.append(f"{fid}: license {f['license']}")
        if f["hasSurface"] and not f.get("surfaceHeightPx"): err.append(f"{fid}: hasSurface without surfaceHeightPx")
        # vc19 sit art: seat surface height above the seat-cell centre (art draws it at 30 px)
        sh = f.get("seatHeightPx")
        if f["interaction"] == "SIT" and not (isinstance(sh, int) and 0 < sh <= 120): err.append(f"{fid}: SIT item needs seatHeightPx (int 1..120), got {sh!r}")
        if f["interaction"] != "SIT" and sh is not None: err.append(f"{fid}: seatHeightPx on a non-SIT item")
        nd = f.get("seatNudgePx")
        if nd is not None and not (f["interaction"] == "SIT" and isinstance(nd, list) and len(nd) == 4
                                   and all(isinstance(v, list) and len(v) == 2 and all(isinstance(c, int) and abs(c) <= 80 for c in v) for v in nd)):
            err.append(f"{fid}: seatNudgePx must be 4 x [dx,dy] ints (|v|<=80) on a SIT item")
        sb = f.get("sitBias")
        if sb is not None and not (f["interaction"] == "SIT" and isinstance(sb, list) and len(sb) == 4 and all(isinstance(v, int) and v in (-1, 0, 1) for v in sb)):
            err.append(f"{fid}: sitBias must be 4 ints in {{-1,0,1}} on a SIT item")
        sn = f.get("sleepNudgePx")
        if sn is not None and not (f["interaction"] == "SLEEP" and isinstance(sn, list) and len(sn) == 4
                                   and all(isinstance(v, list) and len(v) == 2 and all(isinstance(c, int) and abs(c) <= 24 for c in v) for v in sn)):
            err.append(f"{fid}: sleepNudgePx must be 4 x [dx,dy] ints (|v|<=24) on a SLEEP item")
        sf = f.get("sleepFacing")   # vc19: sleep clip facing per rotation (painted beds keep the pillow at the back)
        if sf is not None and not (f["interaction"] == "SLEEP" and isinstance(sf, list) and len(sf) == 4 and all(v in FACING for v in sf)):
            err.append(f"{fid}: sleepFacing must be 4 facings on a SLEEP item")
        fo = f.get("frontOverlay")  # vc19: sprite drawn over Asa (same anchors/frames layout as the item sprite)
        if fo is not None and fo not in m["sprites"]: err.append(f"{fid}: frontOverlay {fo!r} has no sprite")
        for sp in f["spots"]:
            if sp["facing"] not in FACING: err.append(f"{fid}: spot facing")
        if f["interaction"] and not f["spots"]: err.append(f"{fid}: interaction without spots")
        if not any(x["assetId"] == fid for x in lic["assets"]): err.append(f"{fid}: not in licenses.json")
        cats.add(f["category"]); inter.add(f["interaction"])
    n = len(m["furniture"])
    if not 30 <= n <= 50: err.append(f"furniture count {n} outside 30..50")
    for need in ("BED", "SEATING", "TABLE", "STORAGE", "LIGHT", "PLANT", "RUG", "WALL", "DECOR"):
        if need not in cats: err.append(f"no furniture in category {need}")
    for need in ("SLEEP", "SIT", "READ"):
        if need not in inter: err.append(f"no furniture with interaction {need}")
    # houses/rooms/styles
    st = {s["id"]: s for s in m["styles"]}
    if len(m["houses"]) < 5: err.append("need 5 house types")
    for h in m["houses"]:
        for k in ("defaultFloorStyleId", "defaultWallStyleId"):
            if h[k] not in st: err.append(f"house {h['id']}: unknown style {h[k]}")
        if not any(r["houseId"] == h["id"] for r in m["rooms"]): err.append(f"house {h['id']}: no rooms")
        if h["assetKey"] not in m["sprites"]: err.append(f"house {h['id']}: assetKey sprite missing")
    rids = [r["roomId"] for r in m["rooms"]]
    if len(rids) != len(set(rids)): err.append("room ids must be globally unique (ADR-012)")
    houses_ids = {h["id"] for h in m["houses"]}
    for r in m["rooms"]:
        w, h = r["size"]
        if r["houseId"] not in houses_ids: err.append(f"room {r['roomId']}: unknown house")
        if not any(d[0] == 0 for d in r["doors"]) or any(d[0] != 0 for d in r["doors"]): err.append(f"room {r['roomId']}: doors must be on x == 0")
        for b in r["blocked"]:
            if not (0 <= b[0] < w and 0 <= b[1] < h) or b in r["doors"]: err.append(f"room {r['roomId']}: bad blocked tile {b}")
        if not (1 <= w <= 16 and 1 <= h <= 16): err.append(f"room {r['houseId']}/{r['roomId']}: size > 16")
        for d in r["doors"]:
            if not (0 <= d[0] < w and 0 <= d[1] < h): err.append(f"room {r['roomId']}: door out of bounds")
    for s in m["styles"]:
        if s["sprite"] not in m["sprites"]: err.append(f"style {s['id']}: sprite missing")
        want = {"0"} if s["kind"] == "FLOOR" else {"L", "R"}
        if set(m["sprites"][s["sprite"]]["frames"]) != want: err.append(f"style {s['id']}: frames {want}")
    # APK checker compatibility: no PNG, no previews/master/_1024 names under asahome/assets
    for p in A.rglob("*"):
        low = str(p.relative_to(A)).lower()
        if low.endswith(".png"): err.append(f"PNG not allowed in asahome/assets (APK checker): {low}")
        if "previews/" in low or "master/" in low or "_1024" in low or low.endswith(".wav"): err.append(f"APK-forbidden name: {low}")
    # projection check against the Blender renders
    if a.renders:
        for f in m["furniture"]:
            j = Path(a.renders) / f"{f['id']}.json"
            if not j.exists(): continue
            meta = json.load(open(j))
            for r, rm in meta["rotations"].items():   # rotated footprint must be the rot-0 footprint, swapped on odd turns
                want = meta["footprint"] if int(r) % 2 == 0 else meta["footprint"][::-1]
                if rm["footprint"] != want: err.append(f"{f['id']} r{r}: rendered into footprint {rm['footprint']} != {want}")
                ext = [rm["bboxMax"][0] - rm["bboxMin"][0], rm["bboxMax"][1] - rm["bboxMin"][1]]
                if ext[0] > rm["footprint"][0] * 0.6 + 0.12 or ext[1] > rm["footprint"][1] * 0.6 + 0.12:
                    err.append(f"{f['id']} r{r}: model extent {ext} overflows footprint {rm['footprint']}")
            for r, rm in meta["rotations"].items():
                ox, oy = rm["footprintPx"][0]  # grid origin projected at render time
                fw, fh = rm["footprint"]
                want = [(0, 0), (fw * 64, fw * 32), ((fw - fh) * 64, (fw + fh) * 32), (-fh * 64, fh * 32)]
                for (px, py), (wx, wy) in zip(rm["footprintPx"], want):
                    if abs(px - ox - wx) > 0.6 or abs(py - oy - wy) > 0.6: err.append(f"{f['id']} r{r}: camera not exact 2:1 ({px-ox:.2f},{py-oy:.2f}) vs {wx},{wy}")
    total = sum((A / at["file"]).stat().st_size for at in m["atlases"])
    dec = sum(at["size"][0] * at["size"][1] * 4 for at in m["atlases"])
    print(f"furniture={n} categories={sorted(cats)} houses={len(m['houses'])} rooms={len(m['rooms'])} styles={len(m['styles'])}")
    print(f"atlases={len(m['atlases'])} webp_bytes={total} decoded_rgba_bytes={dec}")
    for w in warn: print("WARN", w)
    for e in err: print("ERROR", e)
    print("VALIDATION", "PASS" if not err else f"FAIL ({len(err)} errors)")
    sys.exit(1 if err else 0)

if __name__ == "__main__":
    main()
