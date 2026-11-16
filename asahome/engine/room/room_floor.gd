## Draws every floor tile of the active room in one _draw (atlas region or flat pastel diamonds).
extends Node2D

var size := Vector2i(8, 8)
var style_id := ""
var frame := {}       # AssetCatalog.frame(style, "0") or {}
var door_tiles: Array[Vector2i] = []

const SLAB := 14.0

func setup(p_size: Vector2i, p_style: String, p_frame: Dictionary, p_doors: Array[Vector2i]) -> void:
	size = p_size
	style_id = p_style
	frame = p_frame
	door_tiles = p_doors
	queue_redraw()

func _draw() -> void:
	# diorama slab under the front edges
	var l := Iso.grid_to_local(Vector2(0, size.y))
	var b := Iso.grid_to_local(Vector2(size.x, size.y))
	var r := Iso.grid_to_local(Vector2(size.x, 0))
	var down := Vector2(0, SLAB)
	draw_colored_polygon(PackedVector2Array([l, b, b + down, l + down]), Palette.WALL_TRIM.lightened(0.15))
	draw_colored_polygon(PackedVector2Array([b, r, r + down, b + down]), Palette.WALL_TRIM)
	var cols := Palette.floor_colors(style_id)
	var use_tex := not frame.is_empty()
	for y in size.y:
		for x in size.x:
			var t := Vector2i(x, y)
			if use_tex:
				var reg: Rect2 = frame["region"]
				draw_texture_rect_region(frame["texture"], Rect2(Iso.tile_top(t) - frame["anchor"], reg.size), reg)
			else:
				draw_colored_polygon(Iso.tile_diamond(t), cols[(x + y) & 1])
	for t in door_tiles:
		if t.x > 0 and t.y > 0:  # door on a front (cut-away) edge: mark the tile
			var d := Iso.tile_diamond(t)
			draw_colored_polygon(d, Color(Palette.DOOR, 0.35))
	draw_polyline(PackedVector2Array([Iso.grid_to_local(Vector2.ZERO), l, b, r, Iso.grid_to_local(Vector2.ZERO)]), Palette.OUTLINE, 2.0, true)
