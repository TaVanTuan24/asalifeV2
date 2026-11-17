## Interaction kinds and approach spots for furniture (ADR-011, NORMATIVE).
## Spots `{dx, dy, facing}` are offsets from the placement `pos` (min corner / top tile of the
## rotated footprint) defined at rotation 0. Each clockwise quarter turn maps an offset inside a
## w x h footprint to (h - 1 - dy, dx) and swaps w/h; `facing` turns N -> E -> S -> W.
## READ spots that land strictly behind the footprint are then flipped to the near side
## (prefer_front_read). Mirrors Kotlin HomeGrid.rotateOffset / rotateFacing / interactionCells.
class_name AsaSpots
extends RefCounted

const POSE_KINDS := ["SLEEP", "SIT", "READ"]

## Rotation-0 offset `o` of a footprint `fp` (w, h at rotation 0) after `rot` clockwise turns.
static func rotate_offset(o: Vector2i, fp: Vector2i, rot: int) -> Vector2i:
	var r := posmod(rot, 4)
	var p := o
	var w := fp.x
	var h := fp.y
	for i in r:
		p = Vector2i(h - 1 - p.y, p.x)
		var t := w
		w = h
		h = t
	return p

static func rotate_facing(f: String, rot: int) -> String:
	return AsaFacing.rotate(f, posmod(rot, 4))

## Default spots at rotation 0 (used only when neither FurnitureDef nor manifest has spots):
## SLEEP {dx:0, dy:h, N}; SIT / READ / anything else {dx:w, dy:(h-1)/2, W}.
static func default_spots(kind: String, fp: Vector2i) -> Array:
	if kind == "SLEEP":
		return [{"dx": 0, "dy": fp.y, "facing": "N", "pose": "SLEEP"}]
	return [{"dx": fp.x, "dy": (fp.y - 1) / 2, "facing": "W", "pose": kind}]

## Interaction kind: FurnitureDef.interaction -> manifest `interaction` -> category/id heuristic
## (only for placeholder/demo catalogs that carry no interaction data). "" = not interactive.
static func resolve_kind(def: Dictionary, meta: Dictionary, furniture_id: String) -> String:
	for src in [def.get("interaction"), meta.get("interaction")]:
		if src != null and str(src) != "":
			return str(src).to_upper()
	if def.has("interaction") or meta.has("interaction"):
		return ""  # explicitly null in real data: not interactive
	var id := furniture_id.to_lower()
	if id.begins_with("bed_"):
		return "SLEEP"
	for p in ["sofa_", "armchair_", "chair_", "stool_", "bench_"]:
		if id.begins_with(p):
			return "SIT"
	if id.begins_with("bookshelf_"):
		return "READ"
	return ""

static func footprint_of(def: Dictionary, meta: Dictionary) -> Vector2i:
	return Iso.parse_size(def.get("footprint", meta.get("footprint", [1, 1])), Vector2i(1, 1))

## Rotation-0 spot list: FurnitureDef.interactionSpots -> manifest `spots` -> defaults.
static func spots_rot0(def: Dictionary, meta: Dictionary, kind: String, fp: Vector2i) -> Array:
	for src in [def.get("interactionSpots"), meta.get("spots")]:
		if typeof(src) == TYPE_ARRAY and not src.is_empty():
			return src
	return default_spots(kind, fp)

## After ADR-011 rotation, if a READ stand tile is strictly behind the footprint
## (tile.x+tile.y < min footprint x+y), move it to the opposite side and reverse
## facing so Asa stands on the screen-near side looking at the shelf. A single
## rot0 lateral spot cannot stay near at every rotation; without this,
## bookshelf_wide at r3 (and 1x1 shelves at r2/r3) stands on the far side and,
## once drawn in front via the shared depth rect, looks like she is on top of
## the cabinet. SLEEP / SIT are not remapped. rotate_offset itself is unchanged.
static func prefer_front_read(tile: Vector2i, facing: String, origin: Vector2i, fp: Vector2i, rot: int) -> Dictionary:
	var size := Vector2i(fp.y, fp.x) if (rot & 1) else fp
	if tile.x + tile.y >= origin.x + origin.y:
		return {"tile": tile, "facing": facing}
	var t := tile
	var f := facing
	if t.y < origin.y:
		t.y = origin.y + size.y
		f = AsaFacing.opposite(f)
	elif t.x < origin.x:
		t.x = origin.x + size.x
		f = AsaFacing.opposite(f)
	return {"tile": t, "facing": f}

## World-space spots of a placement: [{tile: Vector2i, facing: String, pose: String, kind: String}].
## facing = direction Asa looks when standing on the spot (toward the furniture).
## READ spots also run through [prefer_front_read].
static func world_spots(placement: Dictionary, def: Dictionary, meta: Dictionary) -> Array:
	var fid := str(placement.get("furnitureId", ""))
	var kind := resolve_kind(def, meta, fid)
	if kind == "":
		return []
	var fp := footprint_of(def, meta)
	var rot := int(placement.get("rotation", 0)) & 3
	var pos := Iso.parse_grid(placement.get("pos"))
	var out := []
	for s in spots_rot0(def, meta, kind, fp):
		if typeof(s) != TYPE_DICTIONARY:
			continue
		var o := Vector2i(int(s.get("dx", 0)), int(s.get("dy", 0)))
		var f := str(s.get("facing", "N"))
		var pose := str(s.get("pose", kind)) if s.get("pose") != null else kind
		var tile := pos + rotate_offset(o, fp, rot)
		var facing := rotate_facing(f, rot)
		if kind == "READ":
			var adj := prefer_front_read(tile, facing, pos, fp, rot)
			tile = adj["tile"]
			facing = adj["facing"]
		out.append({"tile": tile, "facing": facing, "pose": pose.to_upper(), "kind": kind})
	return out
