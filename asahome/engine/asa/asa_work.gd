## Desk-work pose helpers. Asa sits on a desk chair facing an adjacent desk (office `work` state).
## No work art ships yet: clips are optional and tests may inject a placeholder strip.
class_name AsaWork
extends RefCounted

const OFFSET_DEFAULT := 0.3
## E/S: drawn in front of both the chair and the desk. W/N: in front of the desk, behind the chair.
const DEPTH_FRONT := {"after": ["chair", "desk"]}
const DEPTH_BEHIND_CHAIR := {"after": ["desk"], "before": ["chair"]}

static func is_desk_chair(fid: String) -> bool:
	var id := fid.to_lower()
	return id.begins_with("chair_desk") or id.begins_with("chair_office")

static func is_desk(fid: String) -> bool:
	return fid.to_lower().begins_with("desk_")

static func is_laptop(fid: String) -> bool:
	return fid.to_lower().begins_with("laptop")

static func default_depth(facing: String) -> Dictionary:
	return DEPTH_FRONT.duplicate(true) if facing == "E" or facing == "S" else DEPTH_BEHIND_CHAIR.duplicate(true)

static func sit_facing_of(node) -> String:
	var spots := AsaSpots.world_spots(node.placement, node.def, node.meta)
	if spots.is_empty():
		return ""
	return AsaFacing.opposite(str(spots[0]["facing"]))

static func seat_tile_of(node) -> Vector2i:
	var spots := AsaSpots.world_spots(node.placement, node.def, node.meta)
	if spots.is_empty():
		return node.pos
	var s: Dictionary = spots[0]
	return s["tile"] + AsaFacing.vec(str(s["facing"]))

static func front_tile_of(node) -> Vector2i:
	var face := sit_facing_of(node)
	if face == "":
		return node.pos
	return seat_tile_of(node) + AsaFacing.vec(face)

static func desk_at(room, t: Vector2i):
	if room == null:
		return null
	for n in room.placement_nodes():
		if n != null and n.layer != "WALL" and is_desk(str(n.furniture_id)) and n.tile_rect.has_point(t):
			return n
	return null

## True when this desk chair has a desk in the seated-facing tile and a walkable approach.
static func can_work(room, chair_node) -> bool:
	if chair_node == null or not is_desk_chair(str(chair_node.furniture_id)):
		return false
	return not work_spots(room, chair_node).is_empty()

## Approach tiles for work: behind the chair first, then the sides. The front tile is the desk.
## Each spot keeps kind SIT (the furniture interaction) and pose WORK; facing looks at the chair.
static func work_spots(room, chair_node) -> Array:
	if room == null or chair_node == null:
		return []
	var face := sit_facing_of(chair_node)
	if face == "":
		return []
	var seat := seat_tile_of(chair_node)
	if desk_at(room, seat + AsaFacing.vec(face)) == null:
		return []
	var front: Vector2i = seat + AsaFacing.vec(face)
	var behind: Vector2i = seat - AsaFacing.vec(face)
	var cands: Array[Vector2i] = [behind]
	for d in [Vector2i(0, 1), Vector2i(0, -1), Vector2i(1, 0), Vector2i(-1, 0)]:
		var t: Vector2i = seat + d
		if t != behind and t != front:
			cands.append(t)
	var out := []
	for t in cands:
		if room.is_walkable(t):
			out.append({"tile": t, "facing": AsaFacing.toward(t, seat, face), "pose": "WORK", "kind": "SIT"})
	return out

## Laptops parented to the faced desk, or sitting on that desk / the faced tile.
static func laptops_on_desk(room, desk) -> Array:
	var out := []
	if room == null or desk == null:
		return out
	var desk_id := str(desk.placement_id)
	for n in room.placement_nodes():
		if n == null or not is_laptop(str(n.furniture_id)):
			continue
		if str(n.placement.get("parentId", "")) == desk_id:
			out.append(n)
		elif n.tile_rect.intersects(desk.tile_rect) or desk.tile_rect.has_point(n.pos):
			out.append(n)
	return out
