## Soft contact shadows under floor furniture (G1 warm look): three stacked, slightly offset
## iso diamonds at low alpha so every piece sits on the floor instead of floating. Light comes
## from the back-left window wall, so shadows lean a little toward +x/+y (screen front-right).
## Rugs, wall items, surface items and walkable decals get none. Drawn in FloorDecals above rugs.
class_name RoomShadows
extends Node2D

const SKIP_CATS := ["RUG", "WALL"]
const LAYERS := [[0.00, 0.13], [0.07, 0.09], [0.15, 0.06]]  # [grow (tiles), alpha]
const LEAN := Vector2(0.10, 0.10)
const COLOR := Color(0.30, 0.18, 0.16)

var room: AsaRoom = null
var rects: Array = []   # Rect2 in grid space, for tests / drawing

func setup(p_room: AsaRoom) -> void:
	room = p_room
	z_as_relative = true
	z_index = 1
	if get_parent() == null and room != null and room.floor_decals != null:
		room.floor_decals.add_child(self)
	rebuild()

static func casts_shadow(n: FurnitureNode) -> bool:
	if n == null or n.layer != "FLOOR" or n.is_walkable():
		return false
	var cat := str(n.meta.get("category", n.def.get("category", ""))).to_upper()
	return not cat in SKIP_CATS

func rebuild() -> void:
	rects.clear()
	if room != null:
		if get_parent() == null and room.floor_decals != null:
			room.floor_decals.add_child(self)
		for n in room.placement_nodes():
			if n is FurnitureNode and casts_shadow(n):
				rects.append(Rect2(n.tile_rect))
	queue_redraw()

func _draw() -> void:
	for r in rects:
		var rr: Rect2 = r
		for l in LAYERS:
			var g: float = l[0]
			var a: float = l[1]
			var inset := 0.06 - g
			var p0 := rr.position + Vector2(inset, inset) + LEAN
			var p1 := rr.end - Vector2(inset, inset) + LEAN
			var pts := PackedVector2Array([
				Iso.grid_to_local(p0), Iso.grid_to_local(Vector2(p1.x, p0.y)),
				Iso.grid_to_local(p1), Iso.grid_to_local(Vector2(p0.x, p1.y))])
			draw_colored_polygon(pts, Color(COLOR.r, COLOR.g, COLOR.b, a))
