#!/usr/bin/env python3
"""Preview-only scene: a furnished starter room + Asa (preview sprites) walking a loop in 4 iso directions.
Proves anchor/depth math end-to-end. Output: PNG still + GIF. Never packaged."""
import argparse, json, sys
from pathlib import Path
from PIL import Image
sys.path.insert(0, str(Path(__file__).resolve().parent))
import compose_room as cr

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--assets", required=True); ap.add_argument("--styles", required=True); ap.add_argument("--asa", required=True)
    ap.add_argument("--out", required=True); ap.add_argument("--outfit", default="default"); ap.add_argument("--house", default="starter_room")
    a = ap.parse_args(); A = Path(a.assets)
    m = json.load(open(A / "manifest.json")); atl = {x["key"]: Image.open(A / x["file"]).convert("RGBA") for x in m["atlases"]}
    F = {f["id"]: f for f in m["furniture"] + m["fixtures"]}
    def spr(fid, r):
        s = m["sprites"][F[fid]["sprite"]]; x, y, w, h = s["frames"][str(r)]
        return atl[s["atlas"]].crop((x, y, x + w, y + h)), s["anchors"][str(r)]
    def fp(fid, r):
        w, h = F[fid]["footprint"]; return (w, h) if r % 2 == 0 else (h, w)
    layout = [("rug_round_pink", 3, 3, 0), ("bed_single_pink", 1, 0, 0), ("side_table_drawers", 0, 7, 0), ("bookshelf_open", 4, 0, 1),
              ("sofa_mint", 0, 2, 0), ("table_coffee_wood", 2, 4, 0), ("plant_potted", 7, 0, 0), ("armchair_peach", 3, 6, 0), ("lamp_round_floor", 0, 1, 0),
              ("desk_wood", 6, 3, 2), ("chair_desk_lavender", 5, 3, 0), ("window_curtain_pink", 0, 0, 0),
              ("painting_sakura", 0, 2, 1), ("clock_round", 3, 0, 0), ("teddy_bear", 6, 6, 1), ("door_pastel_wood", 0, 5, 1), ("kitchen_fridge", 6, 0, 1)]
    h = next(x for x in m["houses"] if x["id"] == a.house)
    items = []
    for fid, gx, gy, r in layout:
        s, anc = spr(fid, r); w_, h_ = fp(fid, r); items.append((s, anc, gx, gy, w_, h_, F[fid]["layer"] if F[fid]["category"] != "RUG" else "RUG"))
    W, H = 8, 8
    base, o = cr.room(a.styles, h["defaultFloorStyleId"], h["defaultWallStyleId"], W, H, items=items)
    # Asa loop: (gx, gy) tile centres, path SE -> SW -> NW -> NE
    AS = Path(a.asa) / "sheets"; meta = json.load(open(Path(a.asa) / "asa_iso_preview.json"))
    cw, chh = meta["cell"]; foot = meta["footAnchor"]
    def load(name):
        p = next(AS.glob(f"asa_iso_{a.outfit}_{name}_*f_144.webp")); im = Image.open(p).convert("RGBA")
        return [im.crop((i * cw, 0, (i + 1) * cw, chh)) for i in range(im.width // cw)]
    walk = {d: load(f"walk_{d}") for d in ("SE", "SW", "NW", "NE")}; idle = {d: load(f"idle_{d}") for d in ("SE", "SW", "NW", "NE")}
    route = [("SE", (1, 0), 3), ("SW", (0, 1), 2), ("NW", (-1, 0), 3), ("NE", (0, -1), 2)]  # clear loop, no furniture on it
    pos = [2.5, 5.5]; frames = []; durs = []
    sub = 8
    for d, (dx, dy), steps in route:
        for k in range(6):   # idle pause
            frames.append(("idle", d, k % len(idle[d]), tuple(pos))); durs.append(140)
        for s in range(steps * sub):
            pos[0] += dx / sub; pos[1] += dy / sub
            frames.append(("walk", d, s % len(walk[d]), tuple(pos))); durs.append(90)
    out = []
    for kind, d, i, (gx, gy) in frames:
        img = base.copy()
        # re-draw furniture in front of Asa for correct depth: simple painter's order using all items + Asa
        img2, _ = cr.room(a.styles, h["defaultFloorStyleId"], h["defaultWallStyleId"], W, H,
                          items=items + [((walk if kind == "walk" else idle)[d][i], (foot[0], foot[1] - 32), gx - 0.5, gy - 0.5, 1, 1, "ASA")])
        bg = Image.new("RGBA", img2.size, (255, 250, 246, 255)); bg.alpha_composite(img2); out.append(bg.convert("RGB"))
    out[0].save(a.out + ".png")
    q = [f.quantize(colors=255, method=Image.MEDIANCUT, dither=Image.NONE) for f in out]
    q[0].save(a.out + ".gif", save_all=True, append_images=q[1:], duration=durs, loop=0, optimize=True)
    print("room preview ->", a.out + ".png/.gif", len(out), "frames")

if __name__ == "__main__":
    main()
