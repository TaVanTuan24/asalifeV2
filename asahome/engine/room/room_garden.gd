## World-space garden island under the isometric room: an iso-aligned grass plate
## with a soil lip, a stepping-stone path from the door, trees and bushes at the
## visible island corners, and a continuous low fence along the front edges.
## The grass plate sits at z below the floor. Fence segments and standing props are
## registered in the room entity depth-sort so they paint correctly against furniture
## hanging over a floor edge (any edge tile, any rotation).
## Tall props (trees, bushes, pots, hedges) sit beside or behind the back walls so
## their full sprite never overlaps the room silhouette. Front-side props are low
## (flowers, fence, stones) and stay at or below the floor edge.
## Layout is per-house theme; fireflies (night) and a few falling leaves (day/dusk)
## pause when reducedMotion is set.
class_name RoomGarden
extends Node2D

const ATLAS_PATH := "res://assets/surround/surround_atlas.webp"
var _ledger_noted := false
const Z := -400
const MARGIN_TILES := 2.6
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

# Tight content rects inside each REG frame (alpha >= 16), atlas px.
const TIGHT := {
	"tree_a": Rect2(48, 80, 214, 315),
	"tree_b": Rect2(28, 73, 255, 342),
	"bush_a": Rect2(22, 45, 155, 90),
	"bush_b": Rect2(22, 48, 155, 100),
	"fence_se": Rect2(24, 18, 152, 91),
	"fence_sw": Rect2(24, 18, 152, 91),
	"hedge": Rect2(0, 53, 240, 50),
	"flowers_a": Rect2(17, 40, 122, 46),
	"flowers_b": Rect2(17, 36, 124, 50),
	"pot": Rect2(30, 15, 52, 122),
	"stone_a": Rect2(3, 7, 91, 47),
	"stone_b": Rect2(3, 6, 83, 45),
	"stone_c": Rect2(2, 6, 76, 41),
	"pebble": Rect2(12, 11, 21, 12),
}

# Tall surround props may only sit behind / beside the room, never overlapping
# the floor+wall silhouette. Front-side props must be low.
const TALL_PROPS := {
	"tree_a": true, "tree_b": true, "bush_a": true, "bush_b": true,
	"pot": true, "hedge": true,
}
const LOW_FRONT_PROPS := {
	"fence_se": true, "fence_sw": true, "flowers_a": true, "flowers_b": true,
	"stone_a": true, "stone_b": true, "stone_c": true, "pebble": true,
}
const LOW_OVERLAP_PX := 4.0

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
var _rain: Array = []
var _splashes: Array = []    # round H UX 2: [{p, t}] little rings where a drop lands on the grass
var puddles_drawn := 0
var _puddles: Array = []     # round I UX minor: [{p, r}] soft puddles on the grass while it rains
const RAIN_N := 140
const SPLASH_S := 0.35
var splashes_made := 0       # tests
var _seed := 0
var weather := ""  # "rain" / "clear" / "" = date-hash sometimes
var prop_nodes: Array = []  # fence + standing props, depth-sorted with furniture
## Wave 1 perf: the island, soil slab, shadow and path are static and drawn once (redrawn only on
## setup / ambient / weather changes); leaves, fireflies and rain live on this child, the only
## part redrawn every frame.
var motion: Node2D
var cv: CanvasItem = self
var static_draws := 0

func _ready() -> void:
	z_index = Z
	z_as_relative = true
	texture_repeat = CanvasItem.TEXTURE_REPEAT_ENABLED
	texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	motion = Node2D.new()
	motion.name = "GardenMotion"
	motion.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	add_child(motion)
	motion.draw.connect(func():
		cv = motion
		_draw_motion()
		cv = self)
	atlas = _load_atlas()
	if atlas != null:
		grass_tex = _region_tex(REG["grass"])
		soil_tex = _region_tex(REG["soil"])
		dirt_tex = _region_tex(REG["dirt"])

func _load_atlas() -> Texture2D:
	# Must use the imported resource — Image.load(res://*.webp) breaks inside the exported PCK.
	if ResourceLoader.exists(ATLAS_PATH):
		var t: Texture2D = load(ATLAS_PATH)
		if not _ledger_noted:
			_ledger_noted = true
			TextureLedger.note("backdrop", ATLAS_PATH, t)   # round H TECH 3 (shared by sky + garden: one entry, 2 refs)
		return t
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
	var was := lighting
	lighting = p_lighting.to_upper()
	if lighting == "NIGHT_SLEEP":
		lighting = "NIGHT"
	reduced_motion = p_reduced
	_ease_night(was)
	_seed = absi(hash("%s-%dx%d" % [theme, size.x, size.y]))
	_init_motion()
	_rebuild_sorted_props()
	queue_redraw_all()

func set_ambient(p_lighting: String, p_reduced: bool) -> void:
	var was := lighting
	lighting = p_lighting.to_upper()
	if lighting == "NIGHT_SLEEP":
		lighting = "NIGHT"
	reduced_motion = p_reduced
	_ease_night(was)
	queue_redraw_all()

var _set_once := false
func _ease_night(was: String) -> void:
	if was != lighting and _set_once and not reduced_motion and is_inside_tree():
		night_fades += 1
	elif was != lighting or not _set_once or reduced_motion:
		night_k = 1.0 if lighting == "NIGHT" else 0.0
	_set_once = true

## Review round M UX 1: the garden's night (fireflies) eases in / out with the room light
## (RoomAmbient.LIGHT_FADE_S), never pops; reduced motion snaps.
var night_k := 0.0
var night_fades := 0   # tests
func _tick_night(delta: float) -> void:
	var want := 1.0 if lighting == "NIGHT" else 0.0
	if night_k == want:
		return
	night_k = move_toward(night_k, want, delta / RoomAmbient.LIGHT_FADE_S)
	if motion != null:
		motion.queue_redraw()

func set_weather(kind: String) -> void:
	weather = kind.to_lower()
	if _rain.is_empty():
		_init_motion()
	queue_redraw_all()

## Drawn rain (none with reduced motion: no falling drops).
func is_raining() -> bool:
	if reduced_motion:
		return false
	return rain_today()

## Review r4: today's weather for the game rules (guests, tasks), reduced motion or not: Kotlin's
## life.weather when it came, else the same FNV-1a date hash Kotlin uses (no theme in the key).
func rain_today() -> bool:
	if weather == "rain":
		return true
	if weather == "clear":
		return false
	return RoomGuests.weather_for(HomeClock.date_string()) == "rain"

func _process(delta: float) -> void:
	_tick_night(delta)
	if not reduced_motion:
		_t += delta
		_step_motion(delta)
		if motion != null:
			motion.queue_redraw()

func queue_redraw_all() -> void:
	queue_redraw()
	if motion != null:
		motion.queue_redraw()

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
	_rain.clear()
	_splashes.clear()
	_puddles.clear()
	var b := _island_bounds()
	var isl := _island_pts()
	for i in 60:
		if _puddles.size() >= 4:
			break
		var pp := Vector2(b.position.x + rng.randf() * b.size.x, b.position.y + b.size.y * rng.randf_range(0.45, 0.95))
		if _outside_room(pp) and Geometry2D.is_point_in_polygon(pp, isl):
			_puddles.append({"p": pp, "r": rng.randf_range(14.0, 24.0)})
	# round H UX 2: 140 streaks in two depth layers (far: thin, slow, faint; near: 3 dp, fast)
	for i in RAIN_N:
		var near := i % 7 < 3
		_rain.append({
			"p": Vector2(b.position.x + rng.randf() * b.size.x, b.position.y + rng.randf() * b.size.y),
			"len": rng.randf_range(38, 52) if near else rng.randf_range(20, 28),   # dp (review round J U4: longer)
			"w": 3.0 if near else 2.0,                                                    # dp
			"a": 0.85 if near else 0.45,   # review round J U4: higher alpha outdoors
			"sp": rng.randf_range(420, 520) if near else rng.randf_range(260, 330),
			"ground": b.position.y + b.size.y * rng.randf_range(0.35, 1.0),
			"near": near,
		})

func _step_motion(delta: float) -> void:
	var b := _island_bounds()
	for leaf in _leaves:
		leaf["p"] += leaf["v"] * delta
		leaf["p"].x += sin(_t * 1.2 + leaf["ph"]) * 6.0 * delta
		if leaf["p"].y > b.position.y + b.size.y + 20.0:
			leaf["p"].y = b.position.y - 10.0
			leaf["p"].x = b.position.x + fposmod(leaf["p"].x - b.position.x, maxf(40.0, b.size.x))
	if is_raining():
		step_rain(delta)

## Round H UX 2: drops fall to their own ground line; a drop that lands on the grass (on the
## island, outside the room) leaves a short splash ring.
func step_rain(delta: float) -> void:
	var b := _island_bounds()
	var island := _island_pts()
	for drop in _rain:
		drop["p"].y += drop["sp"] * delta
		drop["p"].x += (60.0 if drop["near"] else 36.0) * delta
		if drop["p"].y > drop["ground"]:
			var land: Vector2 = drop["p"]
			if drop["near"] and _outside_room(land) and Geometry2D.is_point_in_polygon(land, island):
				_splashes.append({"p": land, "t": 0.0})
				splashes_made += 1
			drop["p"].y = b.position.y - 8.0 - fposmod(land.x * 0.37, 60.0)
			drop["p"].x = b.position.x + fposmod(drop["p"].x - b.position.x, maxf(40.0, b.size.x))
	for s in _splashes:
		s["t"] += delta
	_splashes = _splashes.filter(func(s): return s["t"] < SPLASH_S)
	while _splashes.size() > 40:
		_splashes.pop_front()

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
	static_draws += 1
	_draw_island()
	_draw_room_shadow()
	_draw_path()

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
	# Continuous low fence along the front / right lips, far enough out that the
	# sprite stays at or below the floor edge (and right of the left HUD).
	var m := MARGIN_TILES
	var sx := float(size.x)
	var sy := float(size.y)
	var se_scale := 0.95 if theme == "town" else 1.0
	var se_y := _min_front_y("fence_se", se_scale, sx * 0.5)
	var se_x0 := _hud_min_x("fence_se", se_scale, se_y)
	var se_x1 := sx + m - 0.4
	var plan := []
	match theme:
		"town":
			plan.append_array(_tile_along("fence_se", Vector2(se_x0, se_y), Vector2(se_x1, se_y), FENCE_STEP, se_scale))
			var hx := _min_side_x("hedge", 1.0, clampf(sy * 0.3, 0.6, sy - 0.4), false)
			plan.append_array(_tile_along("hedge", Vector2(hx, 0.5), Vector2(hx, sy * 0.5), 2.3, 1.0))
		"villa":
			plan.append_array(_tile_along("fence_se", Vector2(se_x0, se_y), Vector2(se_x1, se_y), FENCE_STEP, se_scale))
			var sw_x := _min_side_x("fence_sw", 1.0, sy * 0.5)
			plan.append_array(_tile_along("fence_sw", Vector2(sw_x, -m + 0.6), Vector2(sw_x, sy + m - 0.5), FENCE_STEP, 1.0))
		_:
			plan.append_array(_tile_along("fence_se", Vector2(se_x0, se_y), Vector2(se_x1, se_y), FENCE_STEP, se_scale))
			var sw_x := _min_side_x("fence_sw", 0.95, sy * 0.5)
			plan.append_array(_tile_along("fence_sw", Vector2(sw_x, 0.35), Vector2(sw_x, sy + m - 0.5), FENCE_STEP, 0.95))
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
	var items: Array = standing_props()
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
	if _ledger_noted:   # round I TECH 3
		_ledger_noted = false
		TextureLedger.forget(ATLAS_PATH)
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

func standing_props() -> Array:
	var items: Array = fence_plan()
	items.append_array(_layout())
	return items

static func is_tall_prop(name: String) -> bool:
	return TALL_PROPS.has(name)

static func is_low_front_prop(name: String) -> bool:
	return LOW_FRONT_PROPS.has(name)

## Full sprite dest (including transparent pad) in room-local px, foot-anchored.
static func dest_rect_local(it: Dictionary) -> Rect2:
	var r: Rect2 = REG[str(it["n"])]
	var scale := float(it.get("s", 1.0))
	var sz := r.size * scale
	var foot := Iso.grid_to_local(it["g"])
	return Rect2(foot - Vector2(sz.x * 0.5, sz.y - 8.0), sz)

## Visible (tight-alpha) sprite rect in room-local px.
static func content_rect_local(it: Dictionary) -> Rect2:
	var dest := dest_rect_local(it)
	var name := str(it["n"])
	var scale := float(it.get("s", 1.0))
	var frame: Rect2 = REG[name]
	var tight: Rect2 = TIGHT[name] if TIGHT.has(name) else Rect2(Vector2.ZERO, frame.size)
	var pos := dest.position + tight.position * scale
	if bool(it.get("flip", false)):
		var rpad: float = frame.size.x - tight.position.x - tight.size.x
		pos.x = dest.position.x + rpad * scale
	return Rect2(pos, tight.size * scale)

static func rect_to_poly(r: Rect2) -> PackedVector2Array:
	return PackedVector2Array([
		r.position,
		r.position + Vector2(r.size.x, 0.0),
		r.end,
		r.position + Vector2(0.0, r.size.y),
	])

static func _poly_aabb(pts: PackedVector2Array) -> Rect2:
	if pts.is_empty():
		return Rect2()
	var lo := pts[0]
	var hi := pts[0]
	for p in pts:
		lo = Vector2(minf(lo.x, p.x), minf(lo.y, p.y))
		hi = Vector2(maxf(hi.x, p.x), maxf(hi.y, p.y))
	return Rect2(lo, hi - lo)

## Intersection AABB of two polygons, or a zero-size rect when they miss.
static func intersection_aabb(a: PackedVector2Array, b: PackedVector2Array) -> Rect2:
	var parts: Array = Geometry2D.intersect_polygons(a, b)
	if parts.is_empty():
		var rev := PackedVector2Array()
		var i := b.size() - 1
		while i >= 0:
			rev.append(b[i])
			i -= 1
		parts = Geometry2D.intersect_polygons(a, rev)
	var any := false
	var acc := Rect2()
	for p in parts:
		var r := _poly_aabb(p)
		if r.size.x <= 0.01 or r.size.y <= 0.01:
			continue
		if not any:
			acc = r
			any = true
		else:
			acc = acc.merge(r)
	return acc if any else Rect2()

static func overlap_aabb_vs_room(it: Dictionary, room_size: Vector2i) -> Rect2:
	return intersection_aabb(rect_to_poly(content_rect_local(it)), Iso.floor_wall_polygon(room_size))

static func prop_clears_room_at(it: Dictionary, room_size: Vector2i) -> bool:
	var ov := overlap_aabb_vs_room(it, room_size)
	if ov.size.x <= 0.05 or ov.size.y <= 0.05:
		return true
	if is_tall_prop(str(it["n"])):
		return false
	# Low front props may clip the floor edge by a few pixels (AA / anchor slop).
	return maxf(ov.size.x, ov.size.y) <= LOW_OVERLAP_PX

func prop_clears_room(it: Dictionary) -> bool:
	return prop_clears_room_at(it, size)

func props_clear_room() -> bool:
	for it in standing_props():
		if not prop_clears_room(it):
			return false
	return true

func sprite_left_local(it: Dictionary) -> float:
	return content_rect_local(it).position.x

## True when no standing prop's visible sprite extends left of the room's left
## edge (the camera already places that edge just right of the left HUD column).
func props_clear_left_hud() -> bool:
	var limit := Iso.room_bounds(size).position.x
	for it in standing_props():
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

func _hud_min_x(name: String, scale: float, gy: float, flip := false) -> float:
	# Smallest gx whose visible sprite stays right of the room's west tip.
	var frame: Rect2 = REG[name]
	var tight: Rect2 = TIGHT[name] if TIGHT.has(name) else Rect2(Vector2.ZERO, frame.size)
	var inset_l: float = tight.position.x
	if flip:
		inset_l = frame.size.x - tight.position.x - tight.size.x
	var vis: float = (frame.size.x * 0.5 - inset_l) * scale
	return gy - float(size.y) + vis / Iso.HALF_W + 0.05

func _min_front_y(name: String, scale: float, gx: float) -> float:
	var lo := float(size.y)
	var hi := float(size.y) + MARGIN_TILES + 0.5
	for _k in 18:
		var mid := (lo + hi) * 0.5
		var it := {"n": name, "g": Vector2(gx, mid), "s": scale}
		if prop_clears_room_at(it, size):
			hi = mid
		else:
			lo = mid
	return hi + 0.06

func _min_side_x(name: String, scale: float, gy: float, flip := false) -> float:
	var lo := float(size.x)
	var hi := float(size.x) + MARGIN_TILES + 2.0
	for _k in 18:
		var mid := (lo + hi) * 0.5
		var it := {"n": name, "g": Vector2(mid, gy), "s": scale, "flip": flip}
		if prop_clears_room_at(it, size):
			hi = mid
		else:
			lo = mid
	return hi + 0.06

func _side_prop(name: String, scale: float, gy: float, flip := true) -> Dictionary:
	var gx := maxf(_min_side_x(name, scale, gy, flip), _hud_min_x(name, scale, gy, flip))
	return {"n": name, "g": Vector2(gx, gy), "s": scale, "flip": flip}

func _front_prop(name: String, scale: float, desired_x: float) -> Dictionary:
	var gy_guess := float(size.y) + 2.0
	var gx := maxf(desired_x, _hud_min_x(name, scale, gy_guess))
	var gy := _min_front_y(name, scale, gx)
	gx = maxf(gx, _hud_min_x(name, scale, gy))
	return {"n": name, "g": Vector2(gx, gy), "s": scale}

func _layout() -> Array:
	# Tall props (trees, bushes, pots) only on the back-right / right side, far
	# enough that the full visible sprite misses the floor+wall silhouette.
	# Nothing tall on the front; front gets flowers only. HUD clearance is
	# folded into the placement helpers (any landscape width).
	var sx := float(size.x)
	var sy := float(size.y)
	match theme:
		"villa":
			return [
				_side_prop("tree_b", 1.05, 0.35, true),
				_side_prop("tree_a", 0.92, 1.15, true),
				_side_prop("bush_a", 1.0, sy * 0.45, true),
				_side_prop("bush_b", 1.0, sy * 0.72, true),
				_side_prop("pot", 1.08, sy * 0.28, true),
				_front_prop("flowers_b", 1.05, sx * 0.45),
				_front_prop("flowers_a", 1.0, sx * 0.7),
				_front_prop("flowers_a", 1.0, sx * 0.22),
			]
		"town":
			return [
				_side_prop("tree_a", 0.95, 0.4, true),
				_side_prop("bush_b", 1.0, sy * 0.62, true),
				_side_prop("pot", 1.08, sy * 0.32, true),
				_front_prop("flowers_a", 1.0, sx * 0.4),
				_front_prop("flowers_b", 1.05, sx * 0.68),
			]
		_:
			return [
				_side_prop("tree_a", 1.05, 0.35, true),
				_side_prop("bush_b", 1.0, sy * 0.58, true),
				_side_prop("pot", 1.08, sy * 0.3, true),
				_front_prop("flowers_b", 1.05, sx * 0.48),
				_front_prop("flowers_a", 1.0, sx * 0.72),
			]

func _outside_room(p: Vector2) -> bool:
	# Rain stays on the garden island and must not fall "inside" the room silhouette.
	var rb := Iso.room_bounds(size)
	return not rb.grow(8.0).has_point(p)

const RAIN_WASH := Color(0.48, 0.54, 0.64, 0.20)
var rain_washes := 0
func _draw_rain() -> void:
	if not is_raining():
		return
	var k: float = maxf(0.3, cv.get_global_transform_with_canvas().get_scale().x) if cv.is_inside_tree() else 1.0
	var dpw := ScreenLayout.dp(1.0) / k          # one dp in world units at this zoom
	var slant := Vector2(0.16, 1.0)
	# review round J U4: the grey wash covers the garden only (this layer is behind the room)
	var isl := _island_pts()
	if isl.size() >= 3:
		cv.draw_colored_polygon(isl, RAIN_WASH)
		rain_washes += 1
	# round I UX minor: soft puddles first (splashes ring on them)
	for pd in _puddles:
		var pr: float = float(pd["r"])
		cv.draw_set_transform(pd["p"], 0.0, Vector2(1.0, 0.42))
		cv.draw_circle(Vector2.ZERO, pr, Color(0.55, 0.64, 0.78, 0.22))
		cv.draw_circle(Vector2(-pr * 0.25, -pr * 0.2), pr * 0.45, Color(0.85, 0.9, 1.0, 0.18))
		cv.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	puddles_drawn = _puddles.size()
	for layer in [false, true]:                   # far layer first, near on top
		for drop in _rain:
			if drop["near"] != layer:
				continue
			var a: Vector2 = drop["p"]
			var b: Vector2 = a + slant * float(drop["len"]) * dpw
			if not _outside_room(a) or not _outside_room(b):
				continue
			var col := Color(0.66, 0.76, 0.90, float(drop["a"])) if drop["near"] else Color(0.78, 0.86, 0.97, float(drop["a"]))
			cv.draw_polyline_colors(PackedVector2Array([a, b]), PackedColorArray([Color(col, 0.0), col]), float(drop["w"]) * dpw, true)
	for s in _splashes:
		var q: float = float(s["t"]) / SPLASH_S
		var r := (3.0 + 9.0 * q) * dpw
		cv.draw_arc(s["p"], r, PI * 1.05, TAU - PI * 0.05, 10, Color(0.85, 0.92, 1.0, 0.55 * (1.0 - q)), 1.5 * dpw, true)
		cv.draw_circle(s["p"] + Vector2(-r * 0.6, -r * 0.5), 1.2 * dpw, Color(0.9, 0.95, 1.0, 0.6 * (1.0 - q)))
		cv.draw_circle(s["p"] + Vector2(r * 0.6, -r * 0.5), 1.2 * dpw, Color(0.9, 0.95, 1.0, 0.6 * (1.0 - q)))

## Tests / previews: the streaks drawn now, as [near count, far count, near width dp, far width dp].
func rain_layers() -> Array:
	var n := 0
	var fa := 0
	for d in _rain:
		if d["near"]:
			n += 1
		else:
			fa += 1
	return [n, fa, 3.0, 2.0]

## Review round M UX 9: the atlas leaf has a hard outline and floated against the sky; hidden until
## a soft painted leaf arrives.
const DRAW_LEAVES := false

func _draw_motion() -> void:
	if night_k > 0.0:
		for f in _flies:
			var p: Vector2 = f["o"]
			if not reduced_motion:
				p += Vector2(sin(_t * 1.4 + f["ph"]), cos(_t * 1.1 + f["ph"] * 0.7)) * f["r"]
			var glow := (0.55 if reduced_motion else 0.4 + 0.35 * sin(_t * 3.0 + f["ph"])) * night_k
			cv.draw_circle(p, 5.0, Color(1.0, 0.95, 0.55, 0.16 * glow))
			cv.draw_circle(p, 1.7, Color(1.0, 0.98, 0.75, 0.8 * glow))
		if lighting == "NIGHT":
			_draw_rain()
			return
	if lighting != "NIGHT" and atlas != null and DRAW_LEAVES:
		for leaf in _leaves:
			var r: Rect2 = REG["leaf"]
			var sc: float = leaf["s"]
			var ang := (0.0 if reduced_motion else sin(_t * 1.5 + leaf["ph"]) * 0.5)
			cv.draw_set_transform(leaf["p"], ang, Vector2(sc, sc))
			cv.draw_texture_rect_region(atlas, Rect2(-16, -16, 32, 32), r, Color(1, 1, 1, 0.75))
		cv.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	_draw_rain()
