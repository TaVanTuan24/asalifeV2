## One placement. Position = P(pos) (top corner of the origin tile); sprite drawn at -anchors[rotation].
## Falls back to a pastel iso box when the manifest has no frame for this spriteKey.
class_name FurnitureNode
extends Node2D

const DEFAULT_HEIGHT := {"BED": 42.0, "SEATING": 48.0, "TABLE": 52.0, "STORAGE": 96.0, "LIGHT": 110.0,
	"PLANT": 72.0, "RUG": 2.0, "DECOR": 36.0, "ELECTRONICS": 40.0, "WALL": 0.0}

var placement_id := ""
var furniture_id := ""
var placement := {}
var def := {}
var meta := {}           # manifest furniture entry (category, surfaceHeightPx, ...)
var layer := "FLOOR"
var rotation_q := 0
var pos := Vector2i.ZERO
var tile_rect := Rect2i()
var frame := {}
var color := Color.WHITE
var box_height := 40.0
var highlight := ""
var _base_position := Vector2.ZERO
var _visual_offset_tiles := Vector2.ZERO
var life_offset := Vector2.ZERO  # curtain sway, etc.
## Round I art: a painted replacement for the atlas frame (the rain window v2), same size + anchor.
var frame_override: Texture2D = null
var override_flip := false   # review round J T5: mirrored rain art for rotations 2 / 3

func setup(p_placement: Dictionary, p_def: Dictionary, p_meta: Dictionary, p_frame: Dictionary) -> void:
	placement = p_placement
	def = p_def
	meta = p_meta
	placement_id = str(p_placement["placementId"])
	furniture_id = str(p_placement["furnitureId"])
	name = "P_" + placement_id.validate_node_name()
	layer = str(p_placement.get("layer", p_def.get("layer", "FLOOR")))
	rotation_q = int(p_placement.get("rotation", 0)) & 3
	pos = Iso.parse_grid(p_placement.get("pos"))
	var fp := Iso.parse_size(p_def.get("footprint", meta.get("footprint", [1, 1])), Vector2i(1, 1))
	# WALL (ADR-010/014): footprint [width, 1]; rot 0 = cells along +x on y==0, rot 1 = along +y on x==0
	tile_rect = Iso.footprint_rect(pos, Vector2i(fp.x, 1), rotation_q & 1) if layer == "WALL" else Iso.footprint_rect(pos, fp, rotation_q)
	frame = p_frame
	var cat := str(meta.get("category", ""))
	color = Palette.for_key(cat, furniture_id)
	box_height = DEFAULT_HEIGHT.get(cat, 44.0)
	if is_walkable():
		box_height = 2.0
	_base_position = Iso.tile_top(pos)
	_apply_position()
	queue_redraw()

func set_visual_offset_tiles(off: Vector2) -> void:
	_visual_offset_tiles = off
	_apply_position()

func visual_offset_tiles() -> Vector2:
	return _visual_offset_tiles

func _apply_position() -> void:
	position = _base_position + Iso.grid_to_local(_visual_offset_tiles)

func is_walkable() -> bool:
	return bool(def.get("walkable", meta.get("walkable", false)))

func surface_height() -> float:
	var h = meta.get("surfaceHeightPx")
	return float(h) if h != null else 40.0

func uses_sprite() -> bool:
	return not frame.is_empty()

func set_highlight(mode: String) -> void:
	highlight = mode
	queue_redraw()

func _draw() -> void:
	if uses_sprite():
		var reg: Rect2 = frame["region"]
		if frame_override != null:
			if override_flip:
				draw_set_transform(Vector2.ZERO, 0.0, Vector2(-1, 1))
				draw_texture(frame_override, -frame["anchor"] + Vector2(-life_offset.x, life_offset.y))
				draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
			else:
				draw_texture(frame_override, -frame["anchor"] + life_offset)
		else:
			draw_texture_rect_region(frame["texture"], Rect2(-frame["anchor"] + life_offset, reg.size), reg)
	elif layer == "WALL":
		_draw_wall_placeholder()
	else:
		_draw_box()
	if highlight == "glow":
		# review round K UX 8: outside edit mode the seat Asa is heading to gets a soft warm glow
		# on its footprint (no green outline)
		var o0 := Vector2(pos)
		var r0 := Rect2(tile_rect).grow(0.12)
		var gp := PackedVector2Array()
		for g in [r0.position, Vector2(r0.end.x, r0.position.y), r0.end, Vector2(r0.position.x, r0.end.y)]:
			gp.append(Iso.grid_to_local(g - o0))
		draw_colored_polygon(gp, Color(1.0, 0.9, 0.62, 0.16))
		var inner := PackedVector2Array()
		var cc := Iso.grid_to_local(Rect2(tile_rect).get_center() - o0)
		for p in gp:
			inner.append(cc.lerp(p, 0.7))
		draw_colored_polygon(inner, Color(1.0, 0.92, 0.7, 0.14))
	elif highlight != "":
		var c := Color(0.55, 0.85, 0.65, 0.9) if highlight == "selected" else Color(0.95, 0.45, 0.5, 0.9)
		var o := Vector2(pos)
		var r := Rect2(tile_rect)
		var pts := PackedVector2Array()
		for g in [r.position, Vector2(r.end.x, r.position.y), r.end, Vector2(r.position.x, r.end.y), r.position]:
			pts.append(Iso.grid_to_local(g - o))
		draw_polyline(pts, c, 3.0, true)

func _draw_box() -> void:
	var o := Vector2(pos)
	var r := Rect2(tile_rect)
	var inset := 0.08
	var a := Iso.grid_to_local(r.position + Vector2(inset, inset) - o)
	var b := Iso.grid_to_local(Vector2(r.end.x - inset, r.position.y + inset) - o)
	var c := Iso.grid_to_local(r.end - Vector2(inset, inset) - o)
	var d := Iso.grid_to_local(Vector2(r.position.x + inset, r.end.y - inset) - o)
	var up := Vector2(0, -box_height)
	draw_colored_polygon(PackedVector2Array([d, c, c + up, d + up]), color.darkened(0.12))  # +y face (SW)
	draw_colored_polygon(PackedVector2Array([c, b, b + up, c + up]), color.darkened(0.22))  # +x face (SE)
	draw_colored_polygon(PackedVector2Array([a + up, b + up, c + up, d + up]), color.lightened(0.18))
	draw_polyline(PackedVector2Array([a + up, b + up, c + up, d + up, a + up]), Palette.OUTLINE, 1.5, true)
	# facing marker: small dot on the front side (rotation 0 faces +x, clockwise)
	var f := Vector2(Iso.facing_vector(["E", "S", "W", "N"][rotation_q]))
	var center := (r.get_center() - o)
	var front := Iso.grid_to_local(center + f * (r.size * 0.5 - Vector2(0.15, 0.15))) + up
	draw_circle(front, 3.0, Palette.OUTLINE)

func _draw_wall_placeholder() -> void:
	# rotation 0: on the y==0 wall (screen NE); rotation 1: on the x==0 wall (screen NW)
	var on_left := (rotation_q & 1) == 1
	var pts := PackedVector2Array()
	var w := float(maxi(tile_rect.size.x, tile_rect.size.y))
	for q in [[0.2, 60.0], [w - 0.2, 60.0], [w - 0.2, 135.0], [0.2, 135.0]]:
		var g := Vector2(0, q[0]) if on_left else Vector2(q[0], 0)
		pts.append(Iso.grid_to_local(g) + Vector2(0, -q[1]))
	draw_colored_polygon(pts, color)
	pts.append(pts[0])
	draw_polyline(pts, Palette.OUTLINE, 2.0, true)
