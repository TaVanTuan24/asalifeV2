## GDScript mirror of the authoritative Kotlin `HomeGrid` (shared/commonMain, Agent 07 @cbd81ef).
## PREVIEW ONLY (green/red ghost). Kotlin re-validates every request and is final (contract §6, ADR-007).
## Rules mirrored: rotation mask (I4), bounds, blocked/door tiles, same-layer overlap with the ADR-009
## FLOOR walkable exception, ADR-010 back-wall edge for WALL items, SURFACE inside a surface parent,
## ADR-011 spot/facing rotation, ADR-007 reachability warning (never an error).
## Both sides run asahome/contract/fixtures/home_grid_parity_v1.json so they cannot drift.
class_name HomeGridRules
extends RefCounted

const DETAIL_BLOCKED := "blocked_tile"
const DETAIL_DOOR := "door_tile"
const DETAIL_OVERLAP := "overlap"
const DETAIL_OUTSIDE_PARENT := "outside_parent"
const DETAIL_NEEDS_SURFACE := "needs_surface"
const DETAIL_NOT_ON_WALL := "not_on_wall"
const WARNING_BLOCKS_PATH := "blocks_path"

const R_COLLISION := "collision"
const R_OUT_OF_BOUNDS := "out_of_bounds"
const R_ROTATION := "rotation_unsupported"
const R_INVALID_PLACEMENT := "invalid_placement"

const FACINGS := ["N", "E", "S", "W"]
const NEIGHBOURS := [Vector2i(1, 0), Vector2i(-1, 0), Vector2i(0, 1), Vector2i(0, -1)]

# ---------------------------------------------------------------- normalisation (wire tolerant)

## Footprint at rotation 0. Accepts {w,h}, [w,h] or Vector2i (FurnitureDef.footprint / manifest).
static func footprint(def: Dictionary) -> Vector2i:
	return Iso.parse_size(def.get("footprint", [1, 1]), Vector2i(1, 1))

## Allowed rotations: contract `rotations:[0..3]` or manifest/Kotlin bit mask int. Missing = all four.
static func rotation_mask(def: Dictionary) -> int:
	var r = def.get("rotations", def.get("allowedRotationsMask", 15))
	if r is Array or r is PackedInt32Array:
		var m := 0
		for v in r:
			var i := int(v)
			if i >= 0 and i <= 3:
				m |= 1 << i
		return m
	return int(r) & 15

static func allows_rotation(def: Dictionary, rotation: int) -> bool:
	return rotation >= 0 and rotation <= 3 and (rotation_mask(def) & (1 << rotation)) != 0

static func layer_of(def: Dictionary) -> String:
	return str(def.get("layer", "FLOOR"))

static func is_walkable(def: Dictionary) -> bool:
	return bool(def.get("walkable", false))

## FurnitureDef v1 has no `hasSurface`; the editor merges it from the manifest entry (Agent 02) before calling.
static func has_surface(def: Dictionary) -> bool:
	return bool(def.get("hasSurface", false))

static func spots(def: Dictionary) -> Array:
	return def.get("interactionSpots", def.get("spots", []))

static func room_size(room: Dictionary) -> Vector2i:
	return Iso.parse_size(room.get("size", [0, 0]), Vector2i(0, 0))

static func _tile_set(arr) -> Dictionary:
	var s := {}
	if arr == null:
		return s
	for g in arr:
		s[Iso.parse_grid(g)] = true
	return s

static func pos_of(p: Dictionary) -> Vector2i:
	return Iso.parse_grid(p.get("pos", {"x": 0, "y": 0}))

# ---------------------------------------------------------------- geometry

static func rotated_size(def: Dictionary, rotation: int) -> Vector2i:
	var fp := footprint(def)
	return Vector2i(fp.y, fp.x) if (rotation % 2) == 1 else fp

## Row-major cells (dy outer, dx inner), same order as Kotlin `HomeGrid.cells`.
static func cells(pos: Vector2i, rotation: int, def: Dictionary) -> Array[Vector2i]:
	var s := rotated_size(def, rotation)
	var out: Array[Vector2i] = []
	for dy in s.y:
		for dx in s.x:
			out.append(Vector2i(pos.x + dx, pos.y + dy))
	return out

static func placement_cells(p: Dictionary, def: Dictionary) -> Array[Vector2i]:
	return cells(pos_of(p), int(p.get("rotation", 0)), def)

## ADR-011: (dx,dy) -> (h-1-dy, dx) per clockwise quarter turn, w/h swap each turn.
static func rotate_offset(dx: int, dy: int, w: int, h: int, rotation: int) -> Vector2i:
	var x := dx
	var y := dy
	var ww := w
	var hh := h
	for i in posmod(rotation, 4):
		var nx := hh - 1 - y
		var ny := x
		x = nx
		y = ny
		var t := ww
		ww = hh
		hh = t
	return Vector2i(x, y)

static func rotate_facing(facing: String, rotation: int) -> String:
	var i := FACINGS.find(facing)
	if i < 0:
		return facing
	return FACINGS[posmod(i + rotation, 4)]

## [{cell: Vector2i, facing: String}] where Asa stands to use the placement.
## READ spots use AsaSpots.prefer_front_read so Asa stands on the screen-near side.
static func interaction_cells(p: Dictionary, def: Dictionary) -> Array:
	var fp := footprint(def)
	var rot := int(p.get("rotation", 0))
	var base := pos_of(p)
	var kind := str(def.get("interaction", "")).to_upper()
	var out := []
	for s in spots(def):
		var o := rotate_offset(int(s.get("dx", 0)), int(s.get("dy", 0)), fp.x, fp.y, rot)
		var cell := base + o
		var facing := rotate_facing(str(s.get("facing", "S")), rot)
		if kind == "READ":
			var adj := AsaSpots.prefer_front_read(cell, facing, base, fp, rot)
			cell = adj["tile"]
			facing = adj["facing"]
		out.append({"cell": cell, "facing": facing})
	return out

## ADR-009: same layer always collides, except FLOOR walkable vs FLOOR non-walkable.
static func collides(layer: String, a: Dictionary, b: Dictionary) -> bool:
	return layer != "FLOOR" or is_walkable(a) == is_walkable(b)

## ADR-010: rotation 0 -> every cell y == 0; rotation 1 -> every cell x == 0; 2/3 never.
static func is_on_back_wall(cs: Array, rotation: int) -> bool:
	match rotation:
		0:
			for c in cs:
				if c.y != 0: return false
			return true
		1:
			for c in cs:
				if c.x != 0: return false
			return true
	return false

# ---------------------------------------------------------------- check (mirror of HomeGrid.check)

static func ok() -> Dictionary:
	return {"ok": true, "reason": "", "detail": ""}

static func reject(reason: String, detail := "") -> Dictionary:
	return {"ok": false, "reason": reason, "detail": detail}

## room: RoomDef; candidate: PlacementDto-like {placementId?, furnitureId, pos, rotation, parentId?, layer?};
## def: FurnitureDef of the candidate; others: PlacementDtos in the same room (candidate id ignored);
## catalog: {furnitureId: FurnitureDef}. Layer of the candidate = def layer (as Kotlin `place`).
static func check(room: Dictionary, candidate: Dictionary, def: Dictionary, others: Array, catalog: Dictionary) -> Dictionary:
	var rot := int(candidate.get("rotation", 0))
	if not allows_rotation(def, rot):
		return reject(R_ROTATION)
	var size := room_size(room)
	var layer := str(candidate.get("layer", layer_of(def)))
	var cid := str(candidate.get("placementId", ""))
	var cs := cells(pos_of(candidate), rot, def)
	for c in cs:
		if c.x < 0 or c.y < 0 or c.x >= size.x or c.y >= size.y:
			return reject(R_OUT_OF_BOUNDS)
	if layer == "SURFACE":
		var parent_id := str(candidate.get("parentId", ""))
		var parent := {}
		for o in others:
			if parent_id != "" and str(o.get("placementId", "")) == parent_id:
				parent = o
				break
		var parent_def: Dictionary = catalog.get(str(parent.get("furnitureId", "")), {}) if not parent.is_empty() else {}
		if parent.is_empty() or parent_def.is_empty() or not has_surface(parent_def):
			return reject(R_COLLISION, DETAIL_NEEDS_SURFACE)
		var pcs := {}
		for c in placement_cells(parent, parent_def):
			pcs[c] = true
		for c in cs:
			if not pcs.has(c):
				return reject(R_COLLISION, DETAIL_OUTSIDE_PARENT)
	else:
		if layer == "WALL" and not is_on_back_wall(cs, rot):
			return reject(R_INVALID_PLACEMENT, DETAIL_NOT_ON_WALL)
		var blocked := _tile_set(room.get("blocked", []))
		var doors := _tile_set(room.get("doors", []))
		for c in cs:
			if blocked.has(c):
				return reject(R_COLLISION, DETAIL_BLOCKED)
		for c in cs:
			if doors.has(c):
				return reject(R_COLLISION, DETAIL_DOOR)
	var occupied := {}
	for o in others:
		var o_layer := str(o.get("layer", ""))
		var odef: Dictionary = catalog.get(str(o.get("furnitureId", "")), {})
		if o_layer == "":
			o_layer = layer_of(odef)
		if o_layer != layer or (cid != "" and str(o.get("placementId", "")) == cid):
			continue
		if odef.is_empty():
			continue
		if not collides(layer, def, odef):
			continue
		for c in placement_cells(o, odef):
			occupied[c] = true
	for c in cs:
		if occupied.has(c):
			return reject(R_COLLISION, DETAIL_OVERLAP)
	return ok()

# ---------------------------------------------------------------- reachability warning (ADR-007)

## Placement ids whose interaction spots cannot be reached from a door over free floor.
static func unreachable_spots(room: Dictionary, candidate: Dictionary, others: Array, catalog: Dictionary) -> Array:
	var size := room_size(room)
	var cid := str(candidate.get("placementId", ""))
	var all := []
	for o in others:
		if cid == "" or str(o.get("placementId", "")) != cid:
			all.append(o)
	all.append(candidate)
	var solid := {}
	for p in all:
		var def: Dictionary = catalog.get(str(p.get("furnitureId", "")), {})
		if def.is_empty():
			continue
		var layer := str(p.get("layer", layer_of(def)))
		if layer != "FLOOR" or is_walkable(def):
			continue
		for c in placement_cells(p, def):
			solid[c] = true
	var blocked := _tile_set(room.get("blocked", []))
	var doors: Array = room.get("doors", [])
	if doors.is_empty():
		return []
	var seen := {}
	var queue: Array[Vector2i] = []
	for d in doors:
		var c := Iso.parse_grid(d)
		if _free(c, size, blocked, solid) and not seen.has(c):
			seen[c] = true
			queue.append(c)
	var qi := 0
	while qi < queue.size():
		var cur: Vector2i = queue[qi]
		qi += 1
		for n in NEIGHBOURS:
			var nx: Vector2i = cur + n
			if not seen.has(nx) and _free(nx, size, blocked, solid):
				seen[nx] = true
				queue.append(nx)
	var out := []
	for p in all:
		var def: Dictionary = catalog.get(str(p.get("furnitureId", "")), {})
		if def.is_empty():
			continue
		for ic in interaction_cells(p, def):
			if not seen.has(ic["cell"]):
				var id := str(p.get("placementId", ""))
				if not out.has(id):
					out.append(id)
	return out

static func warnings(room: Dictionary, candidate: Dictionary, others: Array, catalog: Dictionary) -> Array:
	return [] if unreachable_spots(room, candidate, others, catalog).is_empty() else [WARNING_BLOCKS_PATH]

static func _free(c: Vector2i, size: Vector2i, blocked: Dictionary, solid: Dictionary) -> bool:
	return c.x >= 0 and c.y >= 0 and c.x < size.x and c.y < size.y and not blocked.has(c) and not solid.has(c)
