## World-space garden island under the isometric room: an iso-aligned grass plate
## with a soil lip, a stepping-stone path from the door, trees and bushes at the
## visible island corners, and a continuous low fence along the front edges.
## Drawn at z below the floor (never covers furniture, Asa, or the HUD).
## Layout is per-house theme; fireflies (night) and a few falling leaves (day/dusk)
## pause when reducedMotion is set.
class_name RoomGarden
extends Node2D

const ATLAS_PATH := "res://assets/surround/surround_atlas.webp"
const Z := -400
const MARGIN_TILES := 1.75
const SLAB := 20.0
const SOIL_INSET := 0.14
const FENCE_STEP := 2.05
const CHAMFER := 0.28

# Packed by tools/asahome-pipeline/paint_surround.py — keep in sync.
const REG := {
	"tree_a": Rect2(0, 0, 300, 400),
	"tree_b": Rect2(300, 0, 300, 420),
	"grass": Rect2(600, 0, 256, 256),
	"dirt": Rect2(856, 0, 128, 128),
	"soil": Rect2(856, 128, 128, 128),
	"bush_a": Rect2(600, 256, 200, 150),
	"bush_b": Rect2(800, 256, 200, 164),
	"fence_se": Rect2(0, 420, 200, 110),
	"fence_sw": Rect2(200, 420, 200, 110),
	"hedge": Rect2(400, 420, 240, 120),
	"flowers_a": Rect2(640, 420, 160, 110),
	"flowers_b": Rect2(800, 420, 160, 110),
	"pot": Rect2(912, 530, 112, 150),
	"leaf": Rect2(740, 540, 32, 32),
	"stone_a": Rect2(0, 710, 96, 58),
	"stone_b": Rect2(96, 710, 88, 54),
	"stone_c": Rect2(184, 710, 80, 50),
	"pebble": Rect2(264, 710, 44, 32),
}

var size := Vector2i(6, 6)
var theme := "cottage"
var doors: Array[Vector2i] = []
var lighting := "DAY"
var reduced_motion := false
var atlas: Texture2D
var grass_tex: Texture2D
var soil_tex: Texture2D
var dirt_tex: Texture2D
var _t := 0.0
var _leaves: Array = []
var _flies: Array = []
var _seed := 0

func _ready() -> void:
	z_index = Z
	z_as_relative = true
	texture_repeat = CanvasItem.TEXTURE_REPEAT_ENABLED
	texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	atlas = _load_atlas()
	if atlas != null:
		grass_tex = _region_tex(REG["grass"])
		soil_tex = _region_tex(REG["soil"])
		dirt_tex = _region_tex(REG["dirt"])

func _load_atlas() -> Texture2D:
	# Must use the imported resource — Image.load(res://*.webp) breaks inside the exported PCK.
	if ResourceLoader.exists(ATLAS_PATH):
		return load(ATLAS_PATH)
	return null

func _region_tex(r: Rect2) -> Texture2D:
	if atlas == null:
		return null
	var src: Image = atlas.get_image()
	if src == null:
		return null
	var crop := src.get_region(Rect2i(r.position, r.size))
	return ImageTexture.create_from_image(crop)

func setup(p_size: Vector2i, p_theme: String, p_doors: Array[Vector2i], p_lighting: String, p_reduced: bool) -> void:
	size = p_size
	theme = p_theme
	doors = p_doors
	lighting = p_lighting.to_upper()
	if lighting == "NIGHT_SLEEP":
		lighting = "NIGHT"
	reduced_motion = p_reduced
	_seed = absi(hash("%s-%dx%d" % [theme, size.x, size.y]))
	_init_motion()
	queue_redraw()

func set_ambient(p_lighting: String, p_reduced: bool) -> void:
	lighting = p_lighting.to_upper()
	if lighting == "NIGHT_SLEEP":
		lighting = "NIGHT"
	reduced_motion = p_reduced
	queue_redraw()

func _process(delta: float) -> void:
	if not reduced_motion:
		_t += delta
		_step_motion(delta)
		queue_redraw()

func _init_motion() -> void:
	_leaves.clear()
	_flies.clear()
	var rng := RandomNumberGenerator.new()
	rng.seed = _seed + 9
	var c := _center()
	for i in 5:
		_leaves.append({
			"p": c + Vector2(rng.randf_range(-220, 220), rng.randf_range(40, 260)),
			"s": rng.randf_range(0.7, 1.15),
			"ph": rng.randf() * TAU,
			"v": Vector2(rng.randf_range(-8, 8), rng.randf_range(10, 20)),
		})
	for i in 7:
		_flies.append({
			"o": c + Vector2(rng.randf_range(-280, 280), rng.randf_range(20, 280)),
			"ph": rng.randf() * TAU,
			"r": rng.randf_range(8, 22),
		})

func _step_motion(delta: float) -> void:
	var b := _island_bounds()
	for leaf in _leaves:
		leaf["p"] += leaf["v"] * delta
		leaf["p"].x += sin(_t * 1.2 + leaf["ph"]) * 6.0 * delta
		if leaf["p"].y > b.position.y + b.size.y + 20.0:
			leaf["p"].y = b.position.y - 10.0
			leaf["p"].x = b.position.x + fposmod(leaf["p"].x - b.position.x, maxf(40.0, b.size.x))

func _center() -> Vector2:
	return Iso.grid_to_local(Vector2(size) * 0.5)

func _island_bounds() -> Rect2:
	var rb := Iso.room_bounds(size)
	var grow := Vector2(Iso.HALF_W * MARGIN_TILES * 2.2, Iso.HALF_H * MARGIN_TILES * 2.6)
	return Rect2(rb.position - grow * 0.5 + Vector2(0, 40), rb.size + grow)

func _corners(inset := 0.0) -> Array[Vector2]:
	var m := MARGIN_TILES - inset
	var sx := float(size.x)
	var sy := float(size.y)
	return [
		Vector2(-m, -m),
		Vector2(sx + m, -m),
		Vector2(sx + m, sy + m),
		Vector2(-m, sy + m),
	]

func _island_pts(inset := 0.0) -> PackedVector2Array:
	# Chamfered isometric diamond — aligned to the room axes, not an organic blob.
	var corners := _corners(inset)
	var r: float = maxf(0.12, CHAMFER - inset * 0.5)
	var pts := PackedVector2Array()
	for i in 4:
		var c: Vector2 = corners[i]
		var prev: Vector2 = corners[(i + 3) % 4]
		var next: Vector2 = corners[(i + 1) % 4]
		var d0 := (prev - c).normalized() * r
		var d1 := (next - c).normalized() * r
		for k in 3:
			var t := float(k) / 2.0
			var p: Vector2 = c + d0 * (1.0 - t) + d1 * t
			pts.append(Iso.grid_to_local(p))
	return pts

func _grass_modulate() -> Color:
	match theme:
		"villa":
			return Color(0.94, 1.05, 0.90)
		"town":
			return Color(0.88, 0.92, 0.86)
		_:
			return Color(1.04, 1.01, 0.94)

func _draw() -> void:
	_draw_island()
	_draw_room_shadow()
	_draw_path()
	_draw_fences()
	_draw_props()
	_draw_motion()

func _draw_textured(pts: PackedVector2Array, tex: Texture2D, modulate: Color, tile := 160.0) -> void:
	var cols := PackedColorArray()
	var uvs := PackedVector2Array()
	for p in pts:
		cols.append(modulate)
		uvs.append(p / tile)
	if tex != null:
		draw_polygon(pts, cols, uvs, tex)
	else:
		draw_colored_polygon(pts, modulate)

func _draw_island() -> void:
	var soil_pts := _island_pts(0.0)
	# Small under-shadow (no large downward smear).
	var shadow_pts := PackedVector2Array()
	for p in soil_pts:
		shadow_pts.append(p + Vector2(4, 8))
	draw_colored_polygon(shadow_pts, Color(0.16, 0.18, 0.12, 0.18))
	# Soil plate + front slab lip, then an inset grass plate so a soil rim shows.
	_draw_textured(soil_pts, soil_tex, Color(1, 1, 1), 120.0)
	_draw_soil_slab()
	_draw_textured(_island_pts(SOIL_INSET), grass_tex, _grass_modulate(), 160.0)

func _draw_soil_slab() -> void:
	var m := MARGIN_TILES
	var sx := float(size.x)
	var sy := float(size.y)
	# Front-left edge (W→S) and front-right edge (S→E). Each is a simple quad strip.
	_slab_edge(Vector2(-m, sy + m), Vector2(sx + m, sy + m))
	_slab_edge(Vector2(sx + m, sy + m), Vector2(sx + m, -m))
	# Cap the chamfered front corner with two simple quads (avoids a concave strip).
	var plate := _island_pts(0.0)
	if plate.size() >= 12:
		_slab_quad(plate[6], plate[7])
		_slab_quad(plate[7], plate[8])

func _slab_quad(a: Vector2, b: Vector2) -> void:
	var down := Vector2(0, SLAB)
	var pts := PackedVector2Array([a, b, b + down, a + down])
	var uvs := PackedVector2Array([Vector2(0, 0), Vector2(1, 0), Vector2(1, 1), Vector2(0, 1)])
	var cols := PackedColorArray([Color.WHITE, Color.WHITE, Color(0.85, 0.82, 0.78), Color(0.85, 0.82, 0.78)])
	if soil_tex != null:
		draw_polygon(pts, cols, uvs, soil_tex)
	else:
		draw_colored_polygon(pts, Color(0.52, 0.38, 0.26))

func _slab_edge(a: Vector2, b: Vector2) -> void:
	var steps := 10
	var pts := PackedVector2Array()
	var uvs := PackedVector2Array()
	var cols := PackedColorArray()
	for i in steps + 1:
		var t := float(i) / steps
		var p := Iso.grid_to_local(a.lerp(b, t))
		pts.append(p)
		uvs.append(Vector2(t * 2.0, 0))
		cols.append(Color(1, 1, 1))
	for i in range(steps, -1, -1):
		var t := float(i) / steps
		var p := Iso.grid_to_local(a.lerp(b, t)) + Vector2(0, SLAB)
		pts.append(p)
		uvs.append(Vector2(t * 2.0, 1))
		cols.append(Color(0.85, 0.82, 0.78))
	if soil_tex != null:
		draw_polygon(pts, cols, uvs, soil_tex)
	else:
		draw_colored_polygon(pts, Color(0.52, 0.38, 0.26))

func _draw_room_shadow() -> void:
	var l := Iso.grid_to_local(Vector2(0, size.y))
	var b := Iso.grid_to_local(Vector2(size.x, size.y))
	var r := Iso.grid_to_local(Vector2(size.x, 0))
	var t := Iso.grid_to_local(Vector2.ZERO)
	var down := Vector2(3, 8)
	draw_colored_polygon(PackedVector2Array([l + down, b + down, r + down, t + down]), Color(0.12, 0.16, 0.10, 0.22))

func _door_outward() -> Dictionary:
	# Default: left-wall door, path goes toward -x (screen left / slightly up).
	var door := Vector2i(0, maxi(size.y - 2, 0))
	if not doors.is_empty():
		door = doors[0]
	var origin := Vector2(door) + Vector2(0.5, 0.5)
	var dir := Vector2(-1, 0)
	if door.x == 0:
		dir = Vector2(-1, 0)
	elif door.y == 0:
		dir = Vector2(0, -1)
	elif door.x == size.x - 1:
		dir = Vector2(1, 0)
	else:
		dir = Vector2(0, 1)
	return {"origin": origin, "dir": dir, "door": door}

func stepping_stones() -> Array:
	# 4 iso stones from just outside the door to the island lip. Starts at 0.65
	# tiles out so the wall (z above the garden) cannot hide the first stone.
	var info := _door_outward()
	var origin: Vector2 = info["origin"]
	var dir: Vector2 = info["dir"]
	var n := Vector2(-dir.y, dir.x)
	var names := ["stone_a", "stone_b", "stone_c", "stone_b"]
	var out := []
	for i in 4:
		var g: Vector2 = origin + dir * (1.28 + float(i) * 0.22)
		g += n * (0.12 if i % 2 == 0 else -0.14)
		out.append({"n": names[i], "g": g, "s": 1.20 if i % 2 == 0 else 1.05})
	return out

func _draw_path() -> void:
	for st in stepping_stones():
		_prop(st["n"], st["g"], st["s"])
	# a few pebbles beside the last two stones
	var stones := stepping_stones()
	if stones.size() >= 3:
		var g3: Vector2 = stones[2]["g"]
		var info := _door_outward()
		var n := Vector2(-info["dir"].y, info["dir"].x)
		_prop("pebble", g3 + n * 0.35, 0.9)
		_prop("pebble", stones[3]["g"] - n * 0.32, 0.8)

func _prop(name: String, grid: Vector2, scale := 1.0, flip := false, modulate := Color.WHITE) -> void:
	if atlas == null or not REG.has(name):
		return
	var r: Rect2 = REG[name]
	var foot := Iso.grid_to_local(grid)
	var sz := r.size * scale
	var pos := foot - Vector2(sz.x * 0.5, sz.y - 8.0)
	var dest := Rect2(pos, Vector2(-sz.x if flip else sz.x, sz.y))
	if flip:
		dest.position.x += sz.x
	draw_texture_rect_region(atlas, dest, r, modulate)

func fence_plan() -> Array:
	# Continuous low fence along the front edges, away from the door path.
	var m := MARGIN_TILES
	var sx := float(size.x)
	var sy := float(size.y)
	var plan := []
	match theme:
		"town":
			plan.append_array(_tile_along("fence_se", Vector2(-m + 0.55, sy + m), Vector2(sx + m - 0.4, sy + m), FENCE_STEP, 0.95))
			plan.append_array(_tile_along("hedge", Vector2(sx + m, -m + 0.7), Vector2(sx + m, sy * 0.55), 2.3, 1.0))
		"villa":
			plan.append_array(_tile_along("fence_se", Vector2(-m + 0.5, sy + m), Vector2(sx + m - 0.45, sy + m), FENCE_STEP, 1.0))
			plan.append_array(_tile_along("fence_sw", Vector2(sx + m, -m + 0.6), Vector2(sx + m, sy + m - 0.5), FENCE_STEP, 1.0))
		_:
			plan.append_array(_tile_along("fence_se", Vector2(-m + 0.5, sy + m), Vector2(sx + m - 0.45, sy + m), FENCE_STEP, 1.0))
			plan.append_array(_tile_along("fence_sw", Vector2(sx + m, 0.35), Vector2(sx + m, sy + m - 0.5), FENCE_STEP, 0.95))
	return plan

func _tile_along(name: String, a: Vector2, b: Vector2, step: float, scale: float) -> Array:
	var delta := b - a
	var length := delta.length()
	if length < 0.2:
		return []
	var dir := delta / length
	var out := []
	var d := 0.0
	while d <= length + 0.001:
		out.append({"n": name, "g": a + dir * d, "s": scale})
		d += step
	return out

func _draw_fences() -> void:
	# Back-to-front along each run (already walked far-to-near or not — sort).
	var items := fence_plan()
	items.sort_custom(func(a, b): return (a["g"] as Vector2).x + (a["g"] as Vector2).y < (b["g"] as Vector2).x + (b["g"] as Vector2).y)
	for it in items:
		_prop(it["n"], it["g"], it.get("s", 1.0))

func _draw_props() -> void:
	var items: Array = _layout()
	items.sort_custom(func(a, b): return (a["g"] as Vector2).x + (a["g"] as Vector2).y < (b["g"] as Vector2).x + (b["g"] as Vector2).y)
	for it in items:
		_prop(it["n"], it["g"], it.get("s", 1.0), it.get("flip", false))

func _layout() -> Array:
	# Trees and bushes sit at the visible island corners, never tucked behind
	# the far wall (negative y, inside the room's x span) where only a canopy would peek.
	var m := MARGIN_TILES
	var sx := float(size.x)
	var sy := float(size.y)
	var info := _door_outward()
	var origin: Vector2 = info["origin"]
	var dir: Vector2 = info["dir"]
	# Front-left corner, well off the door path so the stepping stones stay visible.
	var left_tree := Vector2(-m + 0.25, sy + m - 0.45)
	if dir == Vector2(-1, 0) and abs(left_tree.y - origin.y) < 1.7:
		var along := origin.y - 2.2
		if along < 0.4:
			along = origin.y + 2.3
		left_tree = Vector2(-m + 0.25, clampf(along, 0.4, sy + m - 0.35))
	var right_tree := Vector2(sx + m - 0.25, clampf(sy * 0.18, -m + 0.45, sy - 0.5))
	match theme:
		"villa":
			return [
				{"n": "tree_b", "g": left_tree, "s": 1.08},
				{"n": "tree_a", "g": right_tree, "s": 1.0, "flip": true},
				{"n": "tree_a", "g": Vector2(sx * 0.22, sy + m - 0.2), "s": 0.78},
				{"n": "bush_b", "g": Vector2(-m + 0.45, clampf(origin.y - 1.8, 0.3, sy)), "s": 1.05},
				{"n": "bush_a", "g": Vector2(sx + m - 0.4, sy * 0.62), "s": 1.0, "flip": true},
				{"n": "bush_a", "g": Vector2(sx * 0.55, sy + m - 0.15), "s": 1.0},
				{"n": "flowers_b", "g": Vector2(sx * 0.35, sy + m - 0.25), "s": 1.05},
				{"n": "flowers_a", "g": Vector2(sx + m - 0.55, sy * 0.78), "s": 1.0},
				{"n": "pot", "g": Vector2(sx * 0.12, sy + m - 0.2), "s": 1.1},
				{"n": "pot", "g": Vector2(sx + m - 0.55, sy + m - 0.5), "s": 1.05},
			]
		"town":
			return [
				{"n": "tree_a", "g": left_tree, "s": 0.95},
				{"n": "bush_b", "g": right_tree, "s": 1.05, "flip": true},
				{"n": "bush_a", "g": Vector2(sx * 0.25, sy + m - 0.2), "s": 1.0},
				{"n": "flowers_a", "g": Vector2(sx + m - 0.5, sy * 0.7), "s": 1.0},
				{"n": "pot", "g": Vector2(sx * 0.1, sy + m - 0.22), "s": 1.12},
				{"n": "pot", "g": Vector2(sx + m - 0.55, sy + m - 0.55), "s": 1.08},
				{"n": "pot", "g": Vector2(-0.15, sy + m - 0.35), "s": 0.95},
			]
		_:
			return [
				{"n": "tree_a", "g": left_tree, "s": 1.12},
				{"n": "tree_b", "g": right_tree, "s": 0.95, "flip": true},
				{"n": "bush_a", "g": Vector2(-m + 0.4, clampf(origin.y - 1.7, 0.3, sy)), "s": 1.05},
				{"n": "bush_b", "g": Vector2(sx + m - 0.4, sy * 0.58), "s": 1.0, "flip": true},
				{"n": "bush_a", "g": Vector2(sx * 0.28, sy + m - 0.18), "s": 1.0},
				{"n": "flowers_a", "g": Vector2(sx + m - 0.55, sy * 0.8), "s": 1.05},
				{"n": "flowers_b", "g": Vector2(sx * 0.5, sy + m - 0.2), "s": 1.05},
				{"n": "pot", "g": Vector2(sx * 0.12, sy + m - 0.22), "s": 1.12},
				{"n": "pot", "g": Vector2(sx + m - 0.55, sy + m - 0.55), "s": 1.08},
			]

func _draw_motion() -> void:
	if lighting == "NIGHT":
		for f in _flies:
			var p: Vector2 = f["o"]
			if not reduced_motion:
				p += Vector2(sin(_t * 1.4 + f["ph"]), cos(_t * 1.1 + f["ph"] * 0.7)) * f["r"]
			var glow := 0.55 if reduced_motion else 0.4 + 0.35 * sin(_t * 3.0 + f["ph"])
			draw_circle(p, 5.0, Color(1.0, 0.95, 0.55, 0.16 * glow))
			draw_circle(p, 1.7, Color(1.0, 0.98, 0.75, 0.8 * glow))
	elif lighting != "NIGHT" and atlas != null:
		for leaf in _leaves:
			var r: Rect2 = REG["leaf"]
			var sc: float = leaf["s"]
			var ang := (0.0 if reduced_motion else sin(_t * 1.5 + leaf["ph"]) * 0.5)
			draw_set_transform(leaf["p"], ang, Vector2(sc, sc))
			draw_texture_rect_region(atlas, Rect2(-16, -16, 32, 32), r, Color(1, 1, 1, 0.75))
		draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
