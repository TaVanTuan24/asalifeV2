## Back walls of the active room: x==0 (left, screen NW) and y==0 (right, screen NE).
## Doors on x==0 / y==0 tiles are drawn on the walls; optional RoomDef.windows (not in contract v1,
## tolerated if present) are drawn the same way. Windows normally come as WALL placements.
extends Node2D

var size := Vector2i(8, 8)
var style_id := ""
var frame_l := {}
var frame_r := {}
var door_frames := {}   # "0" (y==0 wall) / "1" (x==0 wall) -> frame dict
var doors: Array[Vector2i] = []
var windows: Array[Vector2i] = []

func setup(p_size: Vector2i, p_style: String, fl: Dictionary, fr: Dictionary, p_door_frames: Dictionary, p_doors: Array[Vector2i], p_windows: Array[Vector2i]) -> void:
	size = p_size
	style_id = p_style
	frame_l = fl
	frame_r = fr
	door_frames = p_door_frames
	doors = p_doors
	windows = p_windows
	queue_redraw()

static func wall_point(left: bool, along: float, h: float) -> Vector2:
	var g := Vector2(0, along) if left else Vector2(along, 0)
	return Iso.grid_to_local(g) + Vector2(0, -h)

func _wall_quad(left: bool, a0: float, a1: float, h0: float, h1: float) -> PackedVector2Array:
	return PackedVector2Array([wall_point(left, a0, h0), wall_point(left, a1, h0), wall_point(left, a1, h1), wall_point(left, a0, h1)])

func _draw() -> void:
	var base := Palette.wall_color(style_id)
	# left wall (x == 0), runs along y
	for y in size.y:
		if not frame_l.is_empty():
			var reg: Rect2 = frame_l["region"]
			draw_texture_rect_region(frame_l["texture"], Rect2(Iso.tile_top(Vector2i(0, y)) - frame_l["anchor"], reg.size), reg)
		else:
			draw_colored_polygon(_wall_quad(true, y, y + 1, 0, Iso.WALL_H), base if y % 2 == 0 else base.darkened(0.03))
	for x in size.x:
		if not frame_r.is_empty():
			var reg2: Rect2 = frame_r["region"]
			draw_texture_rect_region(frame_r["texture"], Rect2(Iso.tile_top(Vector2i(x, 0)) - frame_r["anchor"], reg2.size), reg2)
		else:
			draw_colored_polygon(_wall_quad(false, x, x + 1, 0, Iso.WALL_H), base.darkened(0.08) if x % 2 == 0 else base.darkened(0.11))
	# top cap + skirting
	draw_polyline(PackedVector2Array([wall_point(true, size.y, Iso.WALL_H), wall_point(true, 0, Iso.WALL_H), wall_point(false, size.x, Iso.WALL_H)]), Palette.WALL_TOP, 6.0, true)
	draw_polyline(PackedVector2Array([wall_point(true, size.y, 0), wall_point(true, 0, 0), wall_point(false, size.x, 0)]), Palette.WALL_TRIM, 4.0, true)
	draw_line(wall_point(true, 0, 0), wall_point(true, 0, Iso.WALL_H), Palette.WALL_TRIM.lightened(0.2), 2.0, true)
	for w in windows:
		_draw_opening(w, false)
	for d in doors:
		_draw_opening(d, true)

func _draw_opening(t: Vector2i, is_door: bool) -> void:
	var left := t.x == 0
	if not left and t.y != 0:
		return  # front edge: handled by floor marker
	var along := float(t.y if left else t.x)
	if is_door:
		var fk := "1" if left else "0"
		var f: Dictionary = door_frames.get(fk, {})
		if not f.is_empty():
			var reg: Rect2 = f["region"]
			draw_texture_rect_region(f["texture"], Rect2(Iso.tile_top(t) - f["anchor"], reg.size), reg)
			return
		draw_colored_polygon(_wall_quad(left, along + 0.15, along + 0.85, 0, 128), Palette.DOOR_FRAME)
		draw_colored_polygon(_wall_quad(left, along + 0.22, along + 0.78, 0, 120), Palette.DOOR)
		draw_circle(wall_point(left, along + 0.70, 60), 3.5, Palette.WALL_TOP)
	else:
		draw_colored_polygon(_wall_quad(left, along + 0.15, along + 0.85, 60, 140), Palette.WINDOW_FRAME)
		draw_colored_polygon(_wall_quad(left, along + 0.22, along + 0.78, 67, 133), Palette.WINDOW_GLASS)
		draw_line(wall_point(left, along + 0.5, 67), wall_point(left, along + 0.5, 133), Palette.WINDOW_FRAME, 3.0)
