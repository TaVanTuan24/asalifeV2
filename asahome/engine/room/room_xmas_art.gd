## Round G: the approved Christmas sprites (assets/seasonal/christmas, specs in xmas_items.json):
## a 1x1 floor tree (bare + an ornaments layer revealed one ornament per day + a star topper layer,
## all on one 80x162 canvas, anchor [40,95] from P(pos)) and the [2,1] wall light strings
## (R: rot 0 on y==0, anchor [3,165]; L: rot 1 on x==0, anchor [131,165]; 134x76, hooks at 162 px).
## The engine adds a glow / twinkle on the 12 bulbs. Missing art -> `ok` false and RoomDecorF keeps
## its code-drawn tree and lights.
class_name RoomXmasArt
extends RefCounted

const DIR := "res://assets/seasonal/christmas/"
const TREE_SIZE := Vector2(80, 162)
const TREE_ANCHOR := Vector2(40, 95)
const LIGHTS_SIZE := Vector2(134, 76)
const LIGHTS_ANCHOR_R := Vector2(3, 165)
const LIGHTS_ANCHOR_L := Vector2(131, 165)
const HOOK_PX := 162.0
const STAR_BOX := Rect2(31, 4, 19, 18)
## +2 px floor contact: floor sprites sit 2 px higher than P(pos) - anchor.
const FLOOR_LIFT := 2.0
## The 7 ornaments, top to bottom (their boxes on the 80x162 canvas). Round H ART: each is its own
## approved layer (ornaments/xmas_ornament_01..07.png, xmas_items_v2.json; same canvas and anchor
## as the bare tree; 01..07 stacked on bare == decorated byte for byte), hung one per tap a day.
const ORNAMENT_BOXES := [Rect2(37, 35, 7, 10), Rect2(28, 50, 7, 10), Rect2(47, 54, 7, 10), Rect2(20, 71, 7, 10),
	Rect2(41, 72, 7, 10), Rect2(55, 90, 7, 10), Rect2(30, 92, 7, 10)]
## Bulb centres on the R string (the L string is its mirror: x -> 134 - x).
const BULBS_R := [Vector2(11, 16), Vector2(19, 22), Vector2(27, 24), Vector2(43, 32), Vector2(51, 38), Vector2(59, 40),
	Vector2(75, 48), Vector2(83, 54), Vector2(91, 56), Vector2(107, 64), Vector2(115, 70), Vector2(123, 72)]
## Never on a cell a curtain or a door takes (the brief: never over window_curtain_pink).
const AVOID_WALL_IDS := ["window_curtain_pink"]

static var _cache: RoomXmasArt = null

var ok := false
var tree_bare: Texture2D
var tree_decorated: Texture2D
var ornaments: Texture2D
var star: Texture2D
var lights_r: Texture2D
var lights_l: Texture2D
var ornament_layers: Array = []      # round H: 7 Texture2D, xmas_ornament_01..07

## Round I TECH 3: the season is over: drop the cached art and forget it in the ledger.
static func release_cache() -> void:
	if _cache == null:
		return
	for t in [_cache.tree_bare, _cache.tree_decorated, _cache.ornaments, _cache.star, _cache.lights_r, _cache.lights_l]:
		if t != null:
			TextureLedger.forget(t.resource_path)
	for t in _cache.ornament_layers:
		if t != null:
			TextureLedger.forget((t as Texture2D).resource_path)
	_cache = null

## Review round J TECH: idle = only the cache itself holds the art (no node keeps it).
static func cache_idle() -> bool:
	return _cache != null and _cache.get_reference_count() <= 2

static func get_art() -> RoomXmasArt:
	if _cache == null:
		_cache = RoomXmasArt.new()
		TextureLedger.register_evictor("RoomXmasArt", "seasonal", RoomXmasArt.cache_idle, RoomXmasArt.release_cache)
		_cache._load()
	return _cache

func _load() -> void:
	tree_bare = _tex("xmas_tree_bare.png")
	tree_decorated = _tex("xmas_tree_decorated.png")
	ornaments = _tex("xmas_tree_ornaments_layer.png")
	star = _tex("xmas_star_topper_layer.png")
	lights_r = _tex("xmas_lights_wall_R.png")
	lights_l = _tex("xmas_lights_wall_L.png")
	ornament_layers = []
	for i in ORNAMENT_BOXES.size():
		var t := _tex("ornaments/xmas_ornament_%02d.png" % (i + 1))
		if t != null:
			ornament_layers.append(t)
	ok = tree_bare != null and star != null and lights_r != null and lights_l != null and ornament_layers.size() == ORNAMENT_BOXES.size()

static func _tex(file: String) -> Texture2D:
	return _tex_at(DIR + file)

static func _tex_at(path: String, ledger_kind := "seasonal") -> Texture2D:
	if ResourceLoader.exists(path):
		var r = load(path)
		if r is Texture2D:
			TextureLedger.note(ledger_kind, path, r)   # round I TECH 3
			return r
	# Round H TECH 4: exported builds load imported resources only (the export checks every png is
	# imported); the raw-file fallback is for an editor / unimported dev tree.
	if not OS.has_feature("template") and FileAccess.file_exists(path):
		var img := Image.load_from_file(ProjectSettings.globalize_path(path))
		if img != null and not img.is_empty():
			return ImageTexture.create_from_image(img)
	return null

static func bulbs(side: String) -> Array:
	if side == "R":
		return BULBS_R.duplicate()
	return BULBS_R.map(func(b): return Vector2(LIGHTS_SIZE.x - b.x, b.y))

# ---------------------------------------------------------------- the tree (an Entities node)

class TreeNode extends Node2D:
	var art: RoomXmasArt
	var ornaments_shown := 0
	var star_on := false
	var star_waiting := false
	var can_hang := false               # round H: today's ornament can be hung (a tap on the tree)
	var reduced_motion := false
	var _t := 0.0
	var _hang_t := 0.0
	const HANG_S := 0.35

	func _process(delta: float) -> void:
		if _hang_t > 0.0:
			_hang_t = maxf(0.0, _hang_t - delta)
			queue_redraw()
		if (star_waiting or can_hang) and not reduced_motion:
			_t += delta
			queue_redraw()

	## Round H GAME 2: ornament N goes on (the tap was sent; Kotlin confirms through life.xmas).
	func hang_one() -> void:
		ornaments_shown = mini(ornaments_shown + 1, art.ornament_layers.size() if art != null else 7)
		can_hang = false
		_hang_t = HANG_S
		queue_redraw()

	## Node-local tap box of the tree (the canvas without the transparent margins).
	static func tap_rect() -> Rect2:
		var o := -RoomXmasArt.TREE_ANCHOR - Vector2(0, RoomXmasArt.FLOOR_LIFT)
		return Rect2(o + Vector2(10, 20), Vector2(60, 140))

	func _draw() -> void:
		if art == null or not art.ok:
			return
		var o := -RoomXmasArt.TREE_ANCHOR - Vector2(0, RoomXmasArt.FLOOR_LIFT)
		draw_texture(art.tree_bare, o)
		# round H ART: ornament N is its own layer over the bare tree (no region clip)
		for i in clampi(ornaments_shown, 0, art.ornament_layers.size()):
			var lift := 0.0
			if i == ornaments_shown - 1 and _hang_t > 0.0 and not reduced_motion:
				# review round J U5: the newest one drops in with a pop (scale about its box) + sparkle
				var u := 1.0 - _hang_t / HANG_S
				lift = -6.0 * _hang_t / HANG_S
				var bc: Vector2 = o + (RoomXmasArt.ORNAMENT_BOXES[i] as Rect2).get_center()
				var sc := 1.0 + 0.35 * sin(PI * u)
				draw_set_transform(bc * (1.0 - sc) + Vector2(0, lift), 0.0, Vector2(sc, sc))
				draw_texture(art.ornament_layers[i], o)
				draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
				pops += 1
				_sparkle(bc, 6.0 + 10.0 * u, 1.0 - u)
				continue
			draw_texture(art.ornament_layers[i], o + Vector2(0, lift))
		if can_hang and not reduced_motion and ornaments_shown < art.ornament_layers.size():
			# review round J U5: no ghost slot circle; a small twinkle on the tree says "tap me"
			var b: Rect2 = RoomXmasArt.ORNAMENT_BOXES[ornaments_shown]
			var a := 0.35 + 0.35 * sin(_t * 3.0)
			_sparkle(o + b.get_center() + Vector2(8, -6), 4.0 + 1.5 * sin(_t * 3.0), a)
		if star_on:
			draw_texture(art.star, o)
		elif star_waiting:
			# the star waits beside the tree, bobbing, until it is tapped onto the top
			var bob := 0.0 if reduced_motion else sin(_t * 3.0) * 3.0
			var sb := RoomXmasArt.STAR_BOX
			var at := waiting_star_point() + Vector2(0, bob)
			draw_circle(at, 15.0, Color(1.0, 0.95, 0.7, 0.4))
			draw_texture_rect_region(art.star, Rect2(at - sb.size * 0.5, sb.size), sb)

	var pops := 0   # tests
	func _sparkle(c: Vector2, r: float, a: float) -> void:
		if a <= 0.01:
			return
		var col := Color(1.0, 0.95, 0.7, clampf(a, 0.0, 1.0))
		draw_line(c - Vector2(r, 0), c + Vector2(r, 0), col, 1.5, true)
		draw_line(c - Vector2(0, r), c + Vector2(0, r), col, 1.5, true)
		var d := r * 0.45
		draw_line(c - Vector2(d, d), c + Vector2(d, d), Color(col, col.a * 0.6), 1.0, true)
		draw_line(c - Vector2(d, -d), c + Vector2(d, -d), Color(col, col.a * 0.6), 1.0, true)

	## Node-local centre of the star once it is on the tree / while it waits beside it.
	static func top_star_point() -> Vector2:
		return -RoomXmasArt.TREE_ANCHOR - Vector2(0, RoomXmasArt.FLOOR_LIFT) + RoomXmasArt.STAR_BOX.get_center()

	static func waiting_star_point() -> Vector2:
		return top_star_point() + Vector2(30, 14)

# ---------------------------------------------------------------- one [2,1] light string (WallItems)

class LightsNode extends Node2D:
	var art: RoomXmasArt
	var side := "R"
	var reduced_motion := false
	var night := false
	var _t := 0.0
	var glow: Node2D

	func _ready() -> void:
		glow = Node2D.new()
		glow.name = "Glow"
		var m := CanvasItemMaterial.new()
		m.blend_mode = CanvasItemMaterial.BLEND_MODE_ADD
		glow.material = m
		glow.draw.connect(_draw_glow)
		add_child(glow)

	func _process(delta: float) -> void:
		if reduced_motion:
			return
		_t += delta
		glow.queue_redraw()

	func anchor() -> Vector2:
		return RoomXmasArt.LIGHTS_ANCHOR_R if side == "R" else RoomXmasArt.LIGHTS_ANCHOR_L

	func _draw() -> void:
		if art == null or not art.ok:
			return
		draw_texture(art.lights_r if side == "R" else art.lights_l, -anchor())

	## The twinkle: each bulb breathes on its own phase; reduced motion keeps a steady soft glow.
	func bulb_alpha(i: int) -> float:
		if reduced_motion:
			return 0.35
		return 0.18 + 0.32 * (0.5 + 0.5 * sin(_t * 2.4 + float(i) * 1.7))

	func _draw_glow() -> void:
		var bs := RoomXmasArt.bulbs(side)
		var boost := 1.35 if night else 1.0
		for i in bs.size():
			var p: Vector2 = bs[i] - anchor()
			var a := bulb_alpha(i) * boost
			glow.draw_circle(p, 7.0, Color(1.0, 0.85, 0.55, a * 0.5))
			glow.draw_circle(p, 3.5, Color(1.0, 0.92, 0.7, a))
