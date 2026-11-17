#!/usr/bin/env python3
"""Post-process renders -> trimmed sprites -> WebP atlases -> asahome/assets/manifest.json.
python3 build_assets.py --renders CACHE/render --styles CACHE/styles --out asahome/assets [--work CACHE/sprites]"""
import argparse, json, math, sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import build_styles as bs

CATALOG_VERSION = 1
BRIDGE_PROTOCOL = 1
ATLAS_MAX = 2048
PAD = 2
SHADOW_RGBA = (110, 90, 107, 70)

def is_wall(item):
    return item["layer"] == "WALL" or item["category"] == "FIXTURE"

def rotations_rendered(item):
    if item["layer"] == "WALL" or item["category"] == "FIXTURE": return [0, 1]
    return {4: [0, 1, 2, 3], 2: [0, 1], 1: [0]}[item["symmetry"]]

def rotation_alias(item):
    """allowed rotation -> rendered frame.
    WALL items follow ADR-010: rotation 0 = along the y==0 back wall (screen NE), rotation 1 = along the x==0 wall (screen NW).
    The renderer's r1 render is the y==0 wall and its r0 render is the x==0 wall, hence the swap."""
    if is_wall(item): return {0: 1, 1: 0}
    s = item["symmetry"]
    return {4: {0: 0, 1: 1, 2: 2, 3: 3}, 2: {0: 0, 1: 1, 2: 0, 3: 1}, 1: {0: 0, 1: 0, 2: 0, 3: 0}}[s]

def process(render_png, meta_rot, origin, item):
    im = Image.open(render_png).convert("RGBA")
    big = im.size[0]; ss = big // 512
    clipped = any(im.getchannel("A").crop(b).getbbox() for b in ((0, 0, big, ss), (0, big - ss, big, big), (0, 0, ss, big), (big - ss, 0, big, big)))
    im = im.convert("RGBa").resize((512, 512), Image.LANCZOS).convert("RGBA")
    if item["layer"] == "FLOOR" and not item["walkable"]:
        sh = Image.new("RGBA", im.size, (0, 0, 0, 0)); d = ImageDraw.Draw(sh)
        pts = meta_rot["footprintPx"]; cx = sum(p[0] for p in pts) / 4; cy = sum(p[1] for p in pts) / 4
        d.polygon([(cx + (p[0] - cx) * 0.86, cy + (p[1] - cy) * 0.86) for p in pts], fill=SHADOW_RGBA)
        sh = sh.filter(ImageFilter.GaussianBlur(3))
        sh.alpha_composite(im); im = sh
    bbox = im.getchannel("A").point(lambda a: 255 if a > 2 else 0).getbbox()
    x0, y0, x1, y1 = max(0, bbox[0] - 1), max(0, bbox[1] - 1), min(512, bbox[2] + 1), min(512, bbox[3] + 1)
    spr = im.crop((x0, y0, x1, y1))
    anchor = [round(origin[0] - x0, 1), round(origin[1] - y0, 1)]
    return spr, anchor, clipped

class Packer:
    """Shelf packer, sprites sorted by height; opens a new atlas when full."""
    def __init__(self, key, maxsize=ATLAS_MAX):
        self.key = key; self.max = maxsize; self.atlases = []; self._new()
    def _new(self):
        self.atlases.append({"img": Image.new("RGBA", (self.max, self.max), (0, 0, 0, 0)), "x": PAD, "y": PAD, "rowh": 0, "usedh": 0})
    def add(self, im):
        a = self.atlases[-1]; w, h = im.size
        if a["x"] + w + PAD > self.max:
            a["x"] = PAD; a["y"] += a["rowh"] + PAD; a["rowh"] = 0
        if a["y"] + h + PAD > self.max:
            self._new(); return self.add(im)
        a["img"].paste(im, (a["x"], a["y"])); r = [a["x"], a["y"], w, h]
        a["x"] += w + PAD; a["rowh"] = max(a["rowh"], h); a["usedh"] = max(a["usedh"], a["y"] + h + PAD)
        return len(self.atlases) - 1, r
    def finish(self, outdir, prefix):
        res = []
        for i, a in enumerate(self.atlases):
            hgt = 1
            while hgt < a["usedh"]: hgt *= 2       # power-of-two height, width fixed
            img = a["img"].crop((0, 0, self.max, hgt))
            name = f"{prefix}_{chr(ord('a') + i)}.webp"
            img.save(outdir / name, "WEBP", lossless=True, quality=100, method=6, exact=False)
            res.append({"key": f"{self.key}_{chr(ord('a') + i)}", "file": f"atlases/{name}", "size": [self.max, hgt]})
        return res

def spots_for(item, fp):
    fw, fh = fp
    it = item["interaction"]
    if it == "SLEEP":  return [{"dx": 0, "dy": fh, "facing": "N", "pose": "SLEEP"}]
    if it == "SIT":    return [{"dx": fw, "dy": (fh - 1) // 2, "facing": "W", "pose": "SIT"}]
    if it == "READ":   return [{"dx": fw, "dy": (fh - 1) // 2, "facing": "W", "pose": "READ"}]
    return []

HOUSES = [  # (id, nameVi, price, tier) — prices/tiers agree with the catalog (Agent 06, ADR-013)
    ("starter_room", "Phòng khởi đầu", 0, 0), ("cozy_studio", "Studio ấm cúng", 1500, 1), ("modern_apartment", "Căn hộ hiện đại", 6000, 2),
    ("townhouse", "Nhà phố", 20000, 3), ("dream_villa", "Biệt thự mơ ước", 60000, 4),
]
# Rooms: the CATALOG is the source of truth (ADR-012, globally unique ids). Copied verbatim from
# docs/asahome/notes/AGENT06_MANIFEST_RECONCILIATION.md on agent/06-economy @ 77d2d39. Doors all on x == 0.
# (houseId, roomId, nameVi, [w, h], doors, blocked, unlockedByDefault, projectId)
ROOMS = [
    ("starter_room", "starter_main", "Phòng chính", [6, 6], [[0, 4]], [], True, "expand_room:starter_main"),
    ("cozy_studio", "studio_main", "Phòng chính", [8, 7], [[0, 5]], [], True, "expand_room:studio_main"),
    ("cozy_studio", "studio_balcony", "Ban công", [4, 3], [[0, 1]], [], False, "unlock_room:studio_balcony"),
    ("modern_apartment", "apt_living", "Phòng khách", [10, 8], [[0, 6]], [], True, None),
    ("modern_apartment", "apt_bedroom", "Phòng ngủ", [7, 6], [[0, 1]], [], True, None),
    ("modern_apartment", "apt_study", "Phòng đọc", [6, 5], [[0, 2]], [], False, "unlock_room:apt_study"),
    ("modern_apartment", "apt_balcony", "Ban công", [6, 3], [[0, 1]], [], False, "unlock_room:apt_balcony"),
    ("townhouse", "town_living", "Phòng khách", [12, 10], [[0, 8]], [[6, 5]], True, "expand_room:town_living"),
    ("townhouse", "town_bedroom", "Phòng ngủ", [9, 8], [[0, 2]], [], True, None),
    ("townhouse", "town_kitchen", "Bếp", [8, 7], [[0, 3]], [], True, None),
    ("townhouse", "town_garden", "Vườn", [10, 6], [[0, 2]], [], False, "unlock_room:town_garden"),
    ("dream_villa", "villa_living", "Phòng khách", [16, 12], [[0, 9], [0, 10]], [[8, 4], [8, 8]], True, None),
    ("dream_villa", "villa_bedroom", "Phòng ngủ", [12, 10], [[0, 2]], [], True, None),
    ("dream_villa", "villa_study", "Phòng đọc", [9, 8], [[0, 3]], [], True, None),
    ("dream_villa", "villa_balcony", "Ban công", [10, 4], [[0, 1]], [], True, None),
    ("dream_villa", "villa_pool", "Hồ bơi", [14, 10], [[0, 4]], [], False, "unlock_room:villa_pool"),
]

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--renders", required=True); ap.add_argument("--styles", required=True)
    ap.add_argument("--out", required=True); ap.add_argument("--work", required=True)
    a = ap.parse_args()
    out = Path(a.out); (out / "atlases").mkdir(parents=True, exist_ok=True)
    work = Path(a.work); work.mkdir(parents=True, exist_ok=True)
    cat = json.load(open(HERE / "catalog.json"))
    lic = json.load(open(HERE.parents[1] / "asahome/assets/licenses.json"))
    lic_by_id = {s["id"]: s for s in lic["sources"]}
    sprites, furniture, fixtures, problems = {}, [], [], []
    staged = []
    for item in cat["items"]:
        meta = json.load(open(Path(a.renders) / f"{item['id']}.json"))
        frames = {}
        for r in rotations_rendered(item):
            spr, anc, clipped = process(Path(a.renders) / f"{item['id']}_r{r}.png", meta["rotations"][str(r)], meta["rotations"][str(r)]["footprintPx"][0], item)
            if clipped: problems.append(f"{item['id']} r{r}: render touches canvas border (clipped)")
            spr.save(work / f"{item['id']}_r{r}.png")
            frames[r] = (spr, anc)
        staged.append((item, meta, frames))
    pk = Packer("furniture")
    order = sorted([(item["id"], r, f) for item, _, fr in staged for r, f in fr.items()], key=lambda t: -t[2][0].size[1])
    placed = {}
    for iid, r, (spr, anc) in order:
        ai, rect = pk.add(spr); placed[(iid, r)] = (ai, rect, anc)
    atlases = pk.finish(out / "atlases", "asahome_furniture")
    for item, meta, fr in staged:
        alias = rotation_alias(item)
        ai = {placed[(item["id"], r)][0] for r in fr}
        if len(ai) != 1:  # keep all frames of one sprite in one atlas
            problems.append(f"{item['id']}: frames split across atlases {ai}")
        ai = min(ai)
        sprites[item["id"]] = {
            "atlas": atlases[ai]["key"],
            "frames": {str(k): placed[(item["id"], v)][1] for k, v in alias.items()},
            "anchors": {str(k): placed[(item["id"], v)][2] for k, v in alias.items()},
            "anchor": placed[(item["id"], alias[0])][2],
        }
        mask = sum(1 << k for k in alias)
        src = lic_by_id["kenney-furniture-kit" if item["source"] == "kenney" else "asalife-own-procedural"]
        entry = {
            "id": item["id"], "nameVi": item["nameVi"], "category": item["category"], "price": item["price"],
            "footprint": meta["footprint"][::-1] if is_wall(item) else meta["footprint"], "rotations": mask, "layer": item["layer"],
            "hasSurface": item["hasSurface"], "surfaceHeightPx": meta["surfaceHeightPx"] if item["hasSurface"] else None,
            "walkable": item["walkable"], "interaction": item["interaction"], "spots": spots_for(item, meta["footprint"]),
            "sprite": item["id"], "minHouseTier": item["minHouseTier"], "tags": item["tags"],
            "license": src["license"], "source": src["url"], "sourceAsset": item["model"], "licenseSourceId": src["id"],
        }
        (fixtures if item["category"] == "FIXTURE" else furniture).append(entry)
    # styles atlas
    sm = json.load(open(Path(a.styles) / "styles.json"))
    spk = Packer("styles", 1024)
    styles = []
    for sid, m in sm["floors"].items():
        i, r = spk.add(Image.open(Path(a.styles) / f"{sid}.png"))
        sprites[sid] = {"atlas": i, "frames": {"0": r}, "anchors": {"0": m["anchor"]}, "anchor": m["anchor"]}
        styles.append({"id": sid, "kind": "FLOOR", "nameVi": m["nameVi"], "sprite": sid, "license": "CC0-1.0", "licenseSourceId": "asalife-own-procedural"})
    for sid, m in sm["walls"].items():
        iL, rL = spk.add(Image.open(Path(a.styles) / f"{sid}_L.png")); iR, rR = spk.add(Image.open(Path(a.styles) / f"{sid}_R.png"))
        sprites[sid] = {"atlas": iL, "frames": {"L": rL, "R": rR}, "anchors": {"L": m["anchorL"], "R": m["anchorR"]}, "anchor": m["anchorL"]}
        if iL != iR: problems.append(f"{sid}: wall frames split")
        styles.append({"id": sid, "kind": "WALL", "nameVi": m["nameVi"], "sprite": sid, "license": "CC0-1.0", "licenseSourceId": "asalife-own-procedural"})
    satl = spk.finish(out / "atlases", "asahome_styles")
    for sid in list(sprites):
        if isinstance(sprites[sid]["atlas"], int): sprites[sid]["atlas"] = satl[sprites[sid]["atlas"]]["key"]
    # house cards (shop thumbnails): a 4x4 corner of each house's default styles with a few pieces
    import compose_room as cr
    CARD = {"starter_room": [("bed_single_pink", 1, 0, 0), ("plant_small_a", 0, 3, 0), ("rug_round_pink", 1, 2, 0)],
            "cozy_studio": [("sofa_mint", 0, 1, 0), ("table_coffee_wood", 2, 1, 1), ("lamp_round_floor", 3, 0, 0)],
            "modern_apartment": [("sofa_long_lavender", 0, 1, 0), ("cabinet_tv", 3, 1, 2), ("plant_potted", 3, 0, 0)],
            "townhouse": [("bookshelf_wide", 0, 0, 0), ("armchair_peach", 2, 1, 0), ("lamp_square_floor", 0, 3, 0)],
            "dream_villa": [("bed_double_lavender", 0, 0, 0), ("window_curtain_pink", 0, 0, 0), ("plant_potted", 3, 3, 0)]}
    fpm = {e["id"]: e for e in furniture}
    hpk = Packer("houses", 2048); hpl = {}
    for hid, picks in CARD.items():
        f, w = bs.HOUSE_STYLES[hid]; its = []
        for fid, gx, gy, r in picks:
            e = fpm[fid]; fr = r if (e["rotations"] >> r) & 1 else 0
            src_r = rotation_alias(next(x for x in cat["items"] if x["id"] == fid))[fr]
            spr = Image.open(work / f"{fid}_r{src_r}.png"); anc = placed[(fid, src_r)][2]
            fw, fh = e["footprint"] if fr % 2 == 0 else e["footprint"][::-1]
            its.append((spr, anc, gx, gy, fw, fh, "RUG" if e["category"] == "RUG" else e["layer"]))
        img, _ = cr.room(a.styles, f, w, 4, 4, items=its)
        img = img.crop(img.getchannel("A").getbbox())
        img = img.resize((img.width // 2, img.height // 2), Image.LANCZOS)
        hpl[hid] = hpk.add(img)
    hatl = hpk.finish(out / "atlases", "asahome_houses")
    for hid, (i, r) in hpl.items():
        sprites[f"house_{hid}"] = {"atlas": hatl[i]["key"], "frames": {"0": r}, "anchors": {"0": [r[2] // 2, r[3]]}, "anchor": [r[2] // 2, r[3]]}
    satl = satl + hatl
    houses, rooms = [], []
    for hid, name, price, tier in HOUSES:
        f, w = bs.HOUSE_STYLES[hid]
        houses.append({"id": hid, "nameVi": name, "price": price, "tier": tier, "assetKey": f"house_{hid}", "defaultFloorStyleId": f, "defaultWallStyleId": w})
    order = {}
    for hid, rid, rname, size, doors, blocked, unlocked, proj in ROOMS:
        f, w = bs.HOUSE_STYLES[hid]; k = order.get(hid, 0); order[hid] = k + 1
        rooms.append({"houseId": hid, "roomId": rid, "nameVi": rname, "size": size, "blocked": blocked, "doors": doors,
                      "defaultFloorStyleId": f, "defaultWallStyleId": w, "unlockedByDefault": unlocked, "projectId": proj, "sortOrder": k})
    manifest = {
        "catalogVersion": CATALOG_VERSION, "bridgeProtocol": BRIDGE_PROTOCOL,
        "tile": {"width": 128, "height": 64}, "wallHeightPx": sm["wallHeightPx"],
        "projection": {"screenX": "(x - y) * 64", "screenY": "(x + y) * 32", "origin": "top vertex of tile (0,0)",
                        "spriteDraw": "draw frame at P(pos) - anchors[rotation], P = top vertex of footprint origin tile",
                        "heightPxPerTileUnit": 130.64, "tileUnits": 0.6, "facing": {"E": "+x", "S": "+y", "W": "-x", "N": "-y"},
                        "rotation": "quarter turns clockwise; 0 = front faces +x (screen south-east)",
                        "wallRotation": "WALL layer (ADR-010): 0 = all footprint cells on y==0 (wall along +x, screen NE), 1 = all cells on x==0 (wall along +y, screen NW); footprint given at rotation 0 = [width along x, 1]",
                        "wallSprites": "frames L (x=0 wall, anchor = top vertex of tile (0,y)), R (y=0 wall, anchor = top vertex of tile (x,0))"},
        "atlases": atlases + satl, "sprites": sprites,
        "furniture": furniture, "fixtures": fixtures, "houses": houses, "rooms": rooms, "styles": styles,
        "asaCharacter": {"status": "PREVIEW_ONLY_PENDING_APPROVAL", "note": "Asa iso sprites are not part of this manifest until the user approves them."},
    }
    (out / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=1))
    for p in problems: print("WARN", p)
    print(f"furniture={len(furniture)} fixtures={len(fixtures)} styles={len(styles)} atlases={[x['file'] for x in atlases + satl]}")

if __name__ == "__main__":
    main()
