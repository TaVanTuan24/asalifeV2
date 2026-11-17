## World-space garden island under the isometric room: a soft grass plate, a path
## from the door, and a few trees/bushes/flowers/pots so the room no longer floats
## in a void. Drawn at z below the floor (never covers furniture, Asa, or the HUD).
## Layout is per-house theme; fireflies (night) and a few falling leaves (day/dusk)
## pause when reducedMotion is set.
class_name RoomGarden
extends Node2D

const ATLAS_PATH := "res://assets/surround/surround_atlas.webp"
const Z := -400
const MARGIN_TILES := 1.85

const REG := {
	"grass": Rect2(0, 0, 256, 256),
	"dirt": Rect2(256, 0, 128, 128),
	"stone": Rect2(384, 0, 128, 128),
	"tree_a": Rect2(512, 0, 256, 320),
	"tree_b": Rect2(768, 0, 256, 360),
	"bush_a": Rect2(0, 256, 160, 120),
	"bush_b": Rect2(160, 256, 160, 120),
	"hedge": Rect2(320, 128, 192, 100),
	"flowers_a": Rect2(0, 384, 128, 80),
	"flowers_b": Rect2(128, 384, 128, 80),
	"pot": Rect2(256, 384, 72, 96),
	"fence": Rect2(328, 384, 160, 80),
	"leaf": Rect2(600, 360, 24, 24),
}

var size := Vector2i(6, 6)
var theme := "cottage"
var doors: Array[Vector2i] = []
var lighting := "DAY"
var reduced_motion := false
var atlas: Texture2D
var grass_tex: Texture2D
var path_tex: Texture2D
var stone_tex: Texture2D
var _t := 0.0
var _leaves: Array = []
var _flies: Array = []
var _seed := 0

func _ready() -> void:
	z_index = Z
	z_as_relative = true
	atlas = _load_atlas()
	if atlas != null:
		grass_tex = _region_tex(REG["grass"])
		path_tex = _region_tex(REG["dirt"])
		stone_tex = _region_tex(REG["stone"])

func _load_atlas() -> Texture2D:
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

func _island_pts() -> PackedVector2Array:
	var c := _center()
	var rw := (size.x + size.y) * Iso.HALF_W * 0.5 + Iso.TILE_W * MARGIN_TILES
	var rh := (size.x + size.y) * Iso.HALF_H * 0.5 + Iso.HALF_H * MARGIN_TILES * 2.0 + 18.0
	var pts := PackedVector2Array()
	var n := 64
	for i in n:
		var ang := TAU * float(i) / n
		# keep it an iso-ish ellipse with a gentle organic wobble, not a noisy blob
		var wobble := 1.0 + 0.07 * sin(ang * 3.0 + 0.6) + 0.04 * sin(ang * 5.0 + 1.4)
		pts.append(c + Vector2(cos(ang) * rw, sin(ang) * rh) * wobble)
	return pts

func _draw() -> void:
	var pts := _island_pts()
	_draw_island(pts)
	_draw_room_shadow()
	_draw_path()
	_draw_props()
	_draw_motion()

func _draw_island(pts: PackedVector2Array) -> void:
	# Soft under-shadow so the island sits on the sky, then the grass plate.
	var c := _center()
	var shadow_pts := PackedVector2Array()
	for p in pts:
		shadow_pts.append(p + Vector2(0, 14))
	draw_colored_polygon(shadow_pts, Color(0.18, 0.22, 0.16, 0.22))
	var cols := PackedColorArray()
	var uvs := PackedVector2Array()
	for p in pts:
		cols.append(Color.WHITE)
		uvs.append((p - c) / 140.0 + Vector2(0.5, 0.5))
	if grass_tex != null:
		draw_polygon(pts, cols, uvs, grass_tex)
	else:
		draw_colored_polygon(pts, Color(0.55, 0.62, 0.42))
	# no hard polyline rim — a faceted stroke made the island look cut, not painted

func _draw_room_shadow() -> void:
	var l := Iso.grid_to_local(Vector2(0, size.y))
	var b := Iso.grid_to_local(Vector2(size.x, size.y))
	var r := Iso.grid_to_local(Vector2(size.x, 0))
	var t := Iso.grid_to_local(Vector2.ZERO)
	var down := Vector2(0, 16)
	draw_colored_polygon(PackedVector2Array([l + down, b + down, r + down, t + down]), Color(0.12, 0.16, 0.10, 0.28))

func _door_outward() -> Dictionary:
	# Default: left-wall door, path goes toward -x (screen left / SW).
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
	return {"origin": origin, "dir": dir}

func _draw_path() -> void:
	var info := _door_outward()
	var origin: Vector2 = info["origin"]
	var dir: Vector2 = info["dir"]
	var tex := stone_tex if theme == "town" and stone_tex != null else path_tex
	var pts := PackedVector2Array()
	var uvs := PackedVector2Array()
	var cols := PackedColorArray()
	# A short tapering walkway, 3 tiles out, ~0.7 tiles wide.
	var steps := 8
	var half := 0.38
	for i in steps + 1:
		var t := float(i) / steps
		var g: Vector2 = origin + dir * (0.55 + t * 2.6)
		var n := Vector2(-dir.y, dir.x)
		var w := half * (1.0 - 0.28 * t)
		pts.append(Iso.grid_to_local(g + n * w))
		uvs.append(Vector2(0, t * 2.0))
		cols.append(Color.WHITE)
	# right edge in reverse
	for i in range(steps, -1, -1):
		var t := float(i) / steps
		var g: Vector2 = origin + dir * (0.55 + t * 2.6)
		var n := Vector2(-dir.y, dir.x)
		var w := half * (1.0 - 0.28 * t)
		pts.append(Iso.grid_to_local(g - n * w))
		uvs.append(Vector2(1, t * 2.0))
		cols.append(Color.WHITE)
	if tex != null:
		draw_polygon(pts, cols, uvs, tex)
	else:
		draw_colored_polygon(pts, Color(0.72, 0.60, 0.44, 0.9))

func _prop(name: String, grid: Vector2, scale := 1.0, flip := false, modulate := Color.WHITE) -> void:
	if atlas == null or not REG.has(name):
		return
	var r: Rect2 = REG[name]
	var foot := Iso.grid_to_local(grid)
	# Foot of the sprite sits on the grid point (anchor at bottom-centre).
	var sz := r.size * scale
	var pos := foot - Vector2(sz.x * 0.5, sz.y - 6.0)
	var dest := Rect2(pos, Vector2(-sz.x if flip else sz.x, sz.y))
	if flip:
		dest.position.x += sz.x
	draw_texture_rect_region(atlas, dest, r, modulate)

func _draw_props() -> void:
	# Back-to-front: smaller x+y (farther) first so nearer bushes cover farther ones.
	var items: Array = _layout()
	items.sort_custom(func(a, b): return (a["g"] as Vector2).x + (a["g"] as Vector2).y < (b["g"] as Vector2).x + (b["g"] as Vector2).y)
	for it in items:
		_prop(it["n"], it["g"], it.get("s", 1.0), it.get("flip", false))

func _layout() -> Array:
	var sx := float(size.x)
	var sy := float(size.y)
	match theme:
		"villa":
			return [
				{"n": "tree_b", "g": Vector2(-1.35, sy * 0.22), "s": 0.92},
				{"n": "tree_a", "g": Vector2(sx + 1.25, 0.35), "s": 0.82, "flip": true},
				{"n": "bush_a", "g": Vector2(-1.05, sy * 0.55), "s": 0.95},
				{"n": "bush_b", "g": Vector2(sx * 0.45, -1.15), "s": 1.0},
				{"n": "bush_a", "g": Vector2(sx + 0.95, sy * 0.35), "s": 0.9, "flip": true},
				{"n": "flowers_b", "g": Vector2(sx * 0.25, sy + 1.15), "s": 1.05},
				{"n": "flowers_a", "g": Vector2(sx + 0.85, sy + 0.55), "s": 1.0},
				{"n": "flowers_b", "g": Vector2(-0.4, sy + 1.05), "s": 0.95},
				{"n": "pot", "g": Vector2(sx + 0.55, sy - 0.15), "s": 0.95},
				{"n": "pot", "g": Vector2(0.3, sy + 0.95), "s": 0.9},
				{"n": "fence", "g": Vector2(sx + 1.05, sy * 0.70), "s": 0.95},
			]
		"town":
			return [
				{"n": "tree_a", "g": Vector2(-1.4, sy * 0.3), "s": 0.78},
				{"n": "hedge", "g": Vector2(sx * 0.35, -1.15), "s": 1.05},
				{"n": "hedge", "g": Vector2(sx * 0.75, -1.15), "s": 1.05},
				{"n": "bush_b", "g": Vector2(sx + 1.0, sy * 0.25), "s": 0.9, "flip": true},
				{"n": "pot", "g": Vector2(sx + 0.55, sy + 0.35), "s": 0.95},
				{"n": "pot", "g": Vector2(-0.25, sy + 0.9), "s": 0.9},
				{"n": "flowers_a", "g": Vector2(sx + 0.8, sy + 0.7), "s": 0.9},
				{"n": "fence", "g": Vector2(sx + 1.1, sy * 0.65), "s": 0.9},
			]
		_:
			return [
				{"n": "tree_a", "g": Vector2(-1.55, sy * 0.28), "s": 1.0},
				{"n": "bush_a", "g": Vector2(sx * 0.4, -1.15), "s": 1.0},
				{"n": "bush_b", "g": Vector2(sx + 1.0, 0.55), "s": 0.95, "flip": true},
				{"n": "bush_a", "g": Vector2(-1.0, sy * 0.62), "s": 0.9},
				{"n": "flowers_a", "g": Vector2(sx + 0.8, sy + 0.6), "s": 1.0},
				{"n": "flowers_b", "g": Vector2(0.4, sy + 1.15), "s": 1.0},
				{"n": "pot", "g": Vector2(sx - 0.1, sy + 0.95), "s": 0.95},
				{"n": "fence", "g": Vector2(sx + 1.15, sy * 0.72), "s": 0.95},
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
			# draw_set_transform is local to this item
			draw_set_transform(leaf["p"], ang, Vector2(sc, sc))
			draw_texture_rect_region(atlas, Rect2(-12, -12, 24, 24), r, Color(1, 1, 1, 0.75))
		draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
