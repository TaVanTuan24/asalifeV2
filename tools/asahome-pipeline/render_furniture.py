"""Blender (headless) renderer for AsaHome furniture.
blender -b --factory-startup --python render_furniture.py -- --kenney DIR --out DIR [--only id,id]
Writes <out>/<id>_r<rot>.png (2x supersampled, full canvas) and <out>/<id>.json (geometry metadata)."""
import bpy, sys, os, json, math, argparse, mathutils
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import blender_common as bc
import procedural_models as pm

argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
ap = argparse.ArgumentParser()
ap.add_argument("--kenney", required=True)
ap.add_argument("--out", required=True)
ap.add_argument("--textures", required=True)
ap.add_argument("--only", default="")
ap.add_argument("--skip-existing", action="store_true")
args = ap.parse_args(argv)
HERE = os.path.dirname(os.path.abspath(__file__))
cat = json.load(open(os.path.join(HERE, "catalog.json")))
pal = json.load(open(os.path.join(HERE, "palette.json")))
os.makedirs(args.out, exist_ok=True)
only = set(filter(None, args.only.split(",")))
T = bc.TILE_UNITS

sc, cam = bc.setup_scene(pal["outline"])
bpy.context.view_layer.update()  # camera matrix_world must be current before projecting
origin_px = bc.project(sc, cam, (0, 0, 0))

def colors_for(item):
    c = dict(pal["base"]); c.update(pal["variants"].get(item["variant"], {})); c.update(item.get("overrides", {}))
    return c

def apply_palette(objs, item):
    cols = colors_for(item)
    for o in objs:
        if o.type != 'MESH': continue
        for slot in o.material_slots:
            raw = slot.material.name if slot.material else "_defaultMat"
            name = raw.split(".")[0]
            if name == "painting":
                slot.material = bc.toon_material("painting", "#FFFFFF", kind="flat",
                                                 image=os.path.join(args.textures, "painting_sakura.png"))
                continue
            hexc = cols.get(name, cols["_defaultMat"])
            kind = "glass" if name == "glass" else ("flat" if name == "lamp" else "toon")
            slot.material = bc.toon_material(name, hexc, pal["shadowFactor"], kind)

def load(item):
    bc.clear_objects()
    before = set(bpy.data.objects)
    if item["source"] == "kenney":
        bpy.ops.import_scene.gltf(filepath=os.path.join(args.kenney, item["model"] + ".glb"))
        objs = [o for o in bpy.data.objects if o not in before]
    else:
        objs = pm.build(item["model"], args.textures)
    meshes = [o for o in objs if o.type == 'MESH']
    import bmesh
    for o in meshes:  # Freestyle crashes on degenerate/duplicate geometry in a few Kenney models
        bm = bmesh.new(); bm.from_mesh(o.data)
        bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-5)
        bmesh.ops.dissolve_degenerate(bm, edges=bm.edges, dist=1e-6)
        bm.to_mesh(o.data); bm.free()
    root = bpy.data.objects.new("root", None); sc.collection.objects.link(root)
    for o in objs:
        if o.parent is None or o.parent not in objs:
            mw = o.matrix_world.copy(); o.parent = root; o.matrix_world = mw
    apply_palette(meshes, item)
    return root, meshes

def footprint0(meshes, item):
    """Rotation-0 footprint, measured ONCE on the freshly loaded (unrotated, Kenney-frame) model."""
    if item.get("footprint"): return list(item["footprint"])
    mn0, mx0 = bc.world_bbox(meshes)
    sx0 = (mx0.y - mn0.y); sy0 = (mx0.x - mn0.x)  # rot-0 grid x = model depth, grid y = model width
    return [max(1, math.ceil(sx0 / T - 0.15)), max(1, math.ceil(sy0 / T - 0.15))]

def place(root, meshes, item, rot, fp):
    # base +90deg (Kenney front -Y -> grid +x), then rot quarter turns clockwise (seen from above) = -90deg each
    root.location = (0, 0, 0); root.rotation_euler = (0, 0, 0)
    bpy.context.view_layer.update()
    mn0, mx0 = bc.world_bbox(meshes)
    root.location = (-(mn0.x + mx0.x) / 2, -(mn0.y + mx0.y) / 2, 0)  # center xy at origin before rotating
    bpy.context.view_layer.update()
    pivot = bpy.data.objects.get("pivot") or bpy.data.objects.new("pivot", None)
    if pivot.name not in sc.collection.objects: sc.collection.objects.link(pivot)
    root.parent = pivot
    pivot.location = (0, 0, 0)
    pivot.rotation_euler = (0, 0, math.radians(90 - 90 * rot))
    bpy.context.view_layer.update()
    mn, mx = bc.world_bbox(meshes)
    size = mx - mn
    fw, fh = (fp[0], fp[1]) if rot % 2 == 0 else (fp[1], fp[0])
    # target rectangle in world: X in [0, fw*T], Y in [-fh*T, 0]
    cx, cy = fw * T / 2, -fh * T / 2
    dx, dy = cx - (mn.x + mx.x) / 2, cy - (mn.y + mx.y) / 2
    if item["layer"] == "WALL":
        if rot == 0: dx = 0 - mn.x + 0.002          # back flush on the x=0 wall (NW)
        elif rot == 1: dy = 0 - mx.y - 0.002        # back flush on the y=0 wall (NE)
    if item["source"] == "kenney" or item.get("floorAlign"):
        dz = (item["mountZ"] - mn.z) if item.get("mountZ") is not None else -mn.z
    else:
        dz = 0.0
    pivot.location = (dx, dy, dz)
    bpy.context.view_layer.update()
    mn, mx = bc.world_bbox(meshes)
    return fp, (fw, fh), mn, mx

def rotations_for(item):
    if item["layer"] == "WALL" or item["category"] == "FIXTURE":
        return [0, 1]
    return {4: [0, 1, 2, 3], 2: [0, 1], 1: [0]}[item["symmetry"]]

for item in cat["items"]:
    if only and item["id"] not in only: continue
    if args.skip_existing and os.path.exists(os.path.join(args.out, item["id"] + ".json")): continue
    root, meshes = load(item)
    bpy.context.view_layer.update()
    fp0 = footprint0(meshes, item)
    meta = {"id": item["id"], "originPx": origin_px, "rotations": {}}
    for rot in rotations_for(item):
        fp, (fw, fh), mn, mx = place(root, meshes, item, rot, fp0)
        meta["footprint"] = fp
        sc.render.filepath = os.path.join(args.out, f"{item['id']}_r{rot}.png")
        bpy.ops.render.render(write_still=True)
        corners = [bc.project(sc, cam, p) for p in ((0, 0, 0), (fw * T, 0, 0), (fw * T, -fh * T, 0), (0, -fh * T, 0))]
        meta["rotations"][str(rot)] = {"footprint": [fw, fh], "bboxMin": list(mn), "bboxMax": list(mx),
                                        "heightPx": mx.z * bc.PX_PER_UNIT_Z, "footprintPx": corners}
        print("RENDERED", item["id"], rot, fp, flush=True)
    meta["surfaceHeightPx"] = round(meta["rotations"]["0"]["bboxMax"][2] * bc.PX_PER_UNIT_Z, 1)
    json.dump(meta, open(os.path.join(args.out, item["id"] + ".json"), "w"), indent=1)
print("DONE", flush=True)
