## World-space garden island under the isometric room: an iso-aligned grass plate
## with a soil lip, a stepping-stone path from the door, trees and bushes at the
## visible island corners, and a continuous low fence along the front edges.
## The grass plate sits at z below the floor. Fence segments and standing props are
## registered in the room entity depth-sort so they paint correctly against furniture
## hanging over a floor edge (any edge tile, any rotation).
## Layout is per-house theme; fireflies (night) and a few falling leaves (day/dusk)
## pause when reducedMotion is set.
class_name RoomGarden
extends Node2D

const ATLAS_PATH := "res://assets/surround/surround_atlas.webp"
const Z := -400
const MARGIN_TILES := 1.75
const SLAB := 20.0
const SOIL_INSET := 0.14
const FENCE_STEP := 2.22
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
var prop_nodes: Array = []  # fence + standing props, depth-sorted with furniture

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
	_rebuild_sorted_props()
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
	# Extrude the chamfered front silhouette (E→S→W) as simple quads so the
	# corner lip stays closed and matches the plate (no un-chamfered V).
	var plate := _island_pts(0.0)
	if plate.size() < 12:
		return
	for i in range(5, 9):
		_slab_quad(plate[i], plate[i + 1])

func _slab_quad(a: Vector2, b: Vector2) -> void:
	var down := Vector2(0, SLAB)
	var pts := PackedVector2Array([a, b, b + down, a + down])
	var uvs := PackedVector2Array([Vector2(0, 0), Vector2(1, 0), Vector2(1, 1), Vector2(0, 1)])
	var cols := PackedColorArray([Color.WHITE, Color.WHITE, Color(0.85, 0.82, 0.78), Color(0.85, 0.82, 0.78)])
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
	# 4 iso stones, clearly outside the door but still on the soil plate.
	# The door-side margin is only MARGIN_TILES, so a long outward run would
	# fall off the lip (and under the left HUD on a left-wall door).
	var info := _door_outward()
	var origin: Vector2 = info["origin"]
	var dir: Vector2 = info["dir"]
	var n := Vector2(-dir.y, dir.x)
	var names := ["stone_a", "stone_b", "stone_c", "stone_b"]
	# origin sits at the door-tile centre (0.5 inside the room), so 1.55 tiles
	# outward is just over one tile past the wall, still on the 1.75-tile lip.
	var start := 1.55
	var last := minf(start + 0.30, 1.85)
	var step := (last - start) / 3.0
	var out := []
	for i in 4:
		var g: Vector2 = origin + dir * (start + float(i) * step)
		# Jitter toward the visible side (away from the HUD / island tip).
		g += n * (0.10 if i % 2 == 0 else 0.04)
		out.append({"n": names[i], "g": g, "s": 1.42 if i % 2 == 0 else 1.28})
	return out

func _draw_path() -> void:
	var stones := stepping_stones()
	if stones.size() >= 2:
		var info := _door_outward()
		var n := Vector2(-info["dir"].y, info["dir"].x)
		var half := 0.28
		var pts := PackedVector2Array()
		var uvs := PackedVector2Array()
		var cols := PackedColorArray()
		for st in stones:
			pts.append(Iso.grid_to_local(st["g"] + n * half))
		for i in range(stones.size() - 1, -1, -1):
			pts.append(Iso.grid_to_local(stones[i]["g"] - n * half))
		for i in pts.size():
			uvs.append(Vector2(float(i) * 0.35, 0.0 if i < stones.size() else 1.0))
			cols.append(Color(1, 1, 1))
		if dirt_tex != null:
			draw_polygon(pts, cols, uvs, dirt_tex)
		else:
			draw_colored_polygon(pts, Color(0.70, 0.56, 0.40, 0.9))
	var light := Color(1.14, 1.10, 1.06)
	for st in stones:
		_prop(st["n"], st["g"], st["s"], false, light)
	if stones.size() >= 3:
		var g3: Vector2 = stones[2]["g"]
		var info := _door_outward()
		var n := Vector2(-info["dir"].y, info["dir"].x)
		_prop("pebble", g3 + n * 0.38, 1.0, false, light)
		_prop("pebble", stones[3]["g"] - n * 0.34, 0.9, false, light)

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
			plan.append_array(_tile_along("fence_se", Vector2(_front_fence_start_x(), sy + m), Vector2(sx + m - 0.4, sy + m), FENCE_STEP, 0.95))
			plan.append_array(_tile_along("hedge", Vector2(sx + m, -m + 0.7), Vector2(sx + m, sy * 0.55), 2.3, 1.0))
		"villa":
			plan.append_array(_tile_along("fence_se", Vector2(_front_fence_start_x(), sy + m), Vector2(sx + m - 0.45, sy + m), FENCE_STEP, 1.0))
			plan.append_array(_tile_along("fence_sw", Vector2(sx + m, -m + 0.6), Vector2(sx + m, sy + m - 0.5), FENCE_STEP, 1.0))
		_:
			plan.append_array(_tile_along("fence_se", Vector2(_front_fence_start_x(), sy + m), Vector2(sx + m - 0.45, sy + m), FENCE_STEP, 1.0))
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

func _room() -> AsaRoom:
	return get_parent() as AsaRoom

func _rebuild_sorted_props() -> void:
	# Fence and standing props join the room entity sort so a sprite hanging over
	# a floor edge never paints over a nearer fence (any edge tile, any rotation).
	_clear_sorted_props()
	var room := _room()
	if room == null or atlas == null:
		return
	var items: Array = fence_plan()
	items.append_array(_layout())
	for it in items:
		var spr := PropSprite.new()
		spr.name = "Garden_%s" % str(it["n"])
		spr.atlas = atlas
		spr.region = REG[it["n"]]
		spr.spr_scale = float(it.get("s", 1.0))
		spr.flip = bool(it.get("flip", false))
		spr.position = Iso.grid_to_local(it["g"])
		spr.kind = str(it["n"])
		spr.grid = it["g"]
		room.add_entity(spr, depth_rect_for(it["g"], size), 0)
		prop_nodes.append(spr)
	room._sort_dirty = true

func _clear_sorted_props() -> void:
	var room := _room()
	for n in prop_nodes:
		if room != null and is_instance_valid(n):
			room.remove_entity(n)
		if is_instance_valid(n):
			n.queue_free()
	prop_nodes.clear()

func _exit_tree() -> void:
	_clear_sorted_props()

## Depth rect just outside the room when the foot is outside, so furniture whose
## footprint ends at the room edge is behind a nearer fence / front prop.
static func depth_rect_for(g: Vector2, room_size: Vector2i) -> Rect2:
	var x0 := g.x - 0.4
	var y0 := g.y - 0.4
	var w := 0.8
	var h := 0.8
	if g.y >= float(room_size.y):
		y0 = float(room_size.y)
		h = maxf(0.3, g.y + 0.4 - y0)
	if g.x >= float(room_size.x):
		x0 = float(room_size.x)
		w = maxf(0.3, g.x + 0.4 - x0)
	if g.x < 0.0:
		x0 = g.x - 0.4
		w = maxf(0.2, minf(0.8, -x0))
	if g.y < 0.0:
		y0 = g.y - 0.4
		h = maxf(0.2, minf(0.8, -y0))
	return Rect2(x0, y0, w, h)

func sprite_left_local(it: Dictionary) -> float:
	var foot := Iso.grid_to_local(it["g"])
	var half: float = REG[str(it["n"])].size.x * float(it.get("s", 1.0)) * 0.5
	return foot.x - half

## True when no standing prop's sprite extends left of the room's left edge
## (the camera already places that edge just right of the left HUD column).
func props_clear_left_hud() -> bool:
	var limit := Iso.room_bounds(size).position.x
	for it in _layout():
		if sprite_left_local(it) < limit:
			return false
	return true

class PropSprite extends Node2D:
	var atlas: Texture2D
	var region: Rect2
	var spr_scale := 1.0
	var flip := false
	var tint := Color.WHITE
	var kind := ""
	var grid := Vector2.ZERO

	func _draw() -> void:
		if atlas == null:
			return
		var sz := region.size * spr_scale
		var pos := Vector2(-sz.x * 0.5, -sz.y + 8.0)
		var dest := Rect2(pos, Vector2(-sz.x if flip else sz.x, sz.y))
		if flip:
			dest.position.x += sz.x
		draw_texture_rect_region(atlas, dest, region, tint)

func _front_fence_start_x() -> float:
	# Front-edge posts left of the room's west tip sit under the left HUD.
	return maxf(-MARGIN_TILES + 0.5, MARGIN_TILES + 0.05)

func _front_safe_x(name: String, scale: float, desired: float) -> float:

	# Keep the sprite's left edge right of the room's left tip (and therefore
	# right of the left HUD column at any landscape width).
	var half: float = REG[name].size.x * scale * 0.5
	var min_x: float = MARGIN_TILES + half / Iso.HALF_W + 0.15
	return maxf(desired, min_x)

func _layout() -> Array:

	# Standing props stay at the visible right / front of the island. Nothing tall
	# sits at the front-left (screen-left) corner, where the HUD column covers it
	# at 1280x720 and at narrower landscape aspects.
	var m := MARGIN_TILES
	var sx := float(size.x)
	var sy := float(size.y)
	var right_tree := Vector2(sx + m - 0.3, clampf(sy * 0.22, 0.5, sy - 0.4))
	var front_tree := Vector2(sx * 0.62, sy + m - 0.35)
	match theme:
		"villa":
			return [
				{"n": "tree_b", "g": right_tree, "s": 1.05, "flip": true},
				{"n": "tree_a", "g": Vector2(sx + m - 0.35, sy * 0.55), "s": 0.92, "flip": true},
				{"n": "tree_a", "g": Vector2(_front_safe_x("tree_a", 0.82, front_tree.x), front_tree.y), "s": 0.82},
				{"n": "bush_a", "g": Vector2(sx + m - 0.4, sy * 0.78), "s": 1.0, "flip": true},
				{"n": "bush_b", "g": Vector2(_front_safe_x("bush_b", 1.0, sx * 0.42), sy + m - 0.2), "s": 1.0},
				{"n": "bush_a", "g": Vector2(_front_safe_x("bush_a", 0.95, sx * 0.22), sy + m - 0.18), "s": 0.95},
				{"n": "flowers_b", "g": Vector2(_front_safe_x("flowers_b", 1.05, sx * 0.52), sy + m - 0.22), "s": 1.05},
				{"n": "flowers_a", "g": Vector2(sx + m - 0.55, sy * 0.88), "s": 1.0},
				{"n": "pot", "g": Vector2(_front_safe_x("pot", 1.1, sx * 0.30), sy + m - 0.22), "s": 1.1},
				{"n": "pot", "g": Vector2(sx + m - 0.5, sy + m - 0.5), "s": 1.05},
			]
		"town":
			return [
				{"n": "tree_a", "g": right_tree, "s": 0.95, "flip": true},
				{"n": "bush_b", "g": Vector2(sx + m - 0.4, sy * 0.7), "s": 1.0, "flip": true},
				{"n": "bush_a", "g": Vector2(_front_safe_x("bush_a", 1.0, sx * 0.32), sy + m - 0.2), "s": 1.0},
				{"n": "flowers_a", "g": Vector2(sx + m - 0.5, sy * 0.85), "s": 1.0},
				{"n": "pot", "g": Vector2(_front_safe_x("pot", 1.12, sx * 0.26), sy + m - 0.22), "s": 1.12},
				{"n": "pot", "g": Vector2(sx + m - 0.5, sy + m - 0.55), "s": 1.08},
			]
		_:
			return [
				{"n": "tree_a", "g": right_tree, "s": 1.05, "flip": true},
				{"n": "tree_b", "g": Vector2(_front_safe_x("tree_b", 0.86, front_tree.x), front_tree.y), "s": 0.86},
				{"n": "bush_b", "g": Vector2(sx + m - 0.4, sy * 0.62), "s": 1.0, "flip": true},
				{"n": "bush_a", "g": Vector2(_front_safe_x("bush_a", 1.0, sx * 0.34), sy + m - 0.18), "s": 1.0},
				{"n": "flowers_a", "g": Vector2(sx + m - 0.55, sy * 0.82), "s": 1.05},
				{"n": "flowers_b", "g": Vector2(_front_safe_x("flowers_b", 1.05, sx * 0.50), sy + m - 0.2), "s": 1.05},
				{"n": "pot", "g": Vector2(_front_safe_x("pot", 1.12, sx * 0.26), sy + m - 0.22), "s": 1.12},
				{"n": "pot", "g": Vector2(sx + m - 0.5, sy + m - 0.5), "s": 1.08},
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
