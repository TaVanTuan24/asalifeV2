## Round G: the approved Tet sprites (assets/seasonal/tet, specs in tet_items.json): two kinds of
## red lanterns hung on 1x1 WALL cells (R: rot 0 on y==0, L: rot 1 on x==0; hang point 160 px up
## the wall, mid-tile) and a 1x1 FLOOR mai vase (85x138, anchor [45,71]). Sprite drawn at
## P(pos) - anchor; floor pieces sit FLOOR_LIFT px higher (+2 px floor contact). Missing art ->
## `ok` false and RoomDecorF keeps its code-drawn lanterns.
class_name RoomTetArt
extends RefCounted

const DIR := "res://assets/seasonal/tet/"
const ROUND_SIZE := Vector2(41, 86)
const CYL_SIZE := Vector2(24, 98)
const ANCHORS := {"round_R": Vector2(-12, 145), "round_L": Vector2(52, 145), "cyl_R": Vector2(-20, 145), "cyl_L": Vector2(44, 145)}
const HANG_PX := 160.0
const VASE_SIZE := Vector2(85, 138)
const VASE_ANCHOR := Vector2(45, 71)
const FLOOR_LIFT := 2.0
## Lanterns never on these wall pieces' cells (plus doors / windows and the Christmas lights' cells).
const AVOID_WALL_KEYS := ["clock", "window", "curtain"]
const MAX_LANTERNS := 6

static var _cache: RoomTetArt = null

var ok := false
var tex := {}          # "round_R" ... "cyl_L" -> Texture2D
var vase: Texture2D

## Round I TECH 3: drop the cached Tết art and forget it in the ledger.
static func release_cache() -> void:
	if _cache == null:
		return
	for k in _cache.tex:
		var t: Texture2D = _cache.tex[k]
		if t != null:
			TextureLedger.forget(t.resource_path)
	if _cache.vase != null:
		TextureLedger.forget(_cache.vase.resource_path)
	_cache = null

## Review round J TECH: idle = only the cache itself holds the art (no node keeps it).
static func cache_idle() -> bool:
	return _cache != null and _cache.get_reference_count() <= 2

static func get_art() -> RoomTetArt:
	if _cache == null:
		_cache = RoomTetArt.new()
		TextureLedger.register_evictor("RoomTetArt", "seasonal", RoomTetArt.cache_idle, RoomTetArt.release_cache)
		_cache._load()
	return _cache

func _load() -> void:
	ok = true
	for k in ANCHORS:
		var parts: PackedStringArray = str(k).split("_")
		var t := RoomXmasArt._tex_at(DIR + "tet_lantern_%s_wall_%s.png" % [parts[0], parts[1]])
		tex[k] = t
		if t == null:
			ok = false
	vase = RoomXmasArt._tex_at(DIR + "tet_mai_vase.png")
	ok = ok and vase != null

static func avoid_piece(furniture_id: String) -> bool:
	var f := furniture_id.to_lower()
	for k in AVOID_WALL_KEYS:
		if f.contains(k):
			return true
	return false

class LanternNode extends Node2D:
	var art: RoomTetArt
	var key := "round_R"
	var reduced_motion := false
	var _t := 0.0
	var phase := 0.0

	func _process(delta: float) -> void:
		if reduced_motion:
			return
		_t += delta
		queue_redraw()

	## A gentle sway around the hook (none with reduced motion).
	func sway() -> float:
		return 0.0 if reduced_motion else sin(_t * 1.3 + phase) * 0.04

	func hang_point() -> Vector2:
		var sz: Vector2 = RoomTetArt.ROUND_SIZE if key.begins_with("round") else RoomTetArt.CYL_SIZE
		return Vector2(sz.x * 0.5, 1) - RoomTetArt.ANCHORS[key]

	func _draw() -> void:
		if art == null or not art.ok:
			return
		var hp := hang_point()
		draw_set_transform(hp, sway(), Vector2.ONE)
		draw_texture(art.tex[key], -RoomTetArt.ANCHORS[key] - hp)
		draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)

class VaseNode extends Node2D:
	var art: RoomTetArt
	var waiting := false     # review round J: stands by (soft, with a glow) until the player places it
	var cell := Vector2i(-1, -1)  # committed tile (depth / sort); position may still be easing
	var _t := 0.0

	func _ready() -> void:
		add_to_group("asa_occluder")

	## Round P: screen Y of the tile centre (position = the tile's top corner).
	func depth_y() -> float:
		var half: float = (Iso.grid_to_local(Vector2(0.5, 0.5)) - Iso.grid_to_local(Vector2.ZERO)).y
		return global_position.y + half * global_scale.y

	## Review round Q GAME P1: the same tile-space rect AsaRoom.add_entity / DepthSort use (1×1 on
	## the vase's cell). Occlusion and draw order share this, not the screen-Y of the tile centre
	## (a mai on a diagonal of the same x+y as Asa is drawn over her but had equal screen Y).
	func depth_rect() -> Rect2:
		var t: Vector2i = cell if cell.x >= 0 else Iso.local_to_tile(position)
		return Rect2(Vector2(t), Vector2(1, 1))

	## Review round N P2 6: the vase's screen box (RoomOcclusion fades it when it covers Asa).
	func occluder_rect() -> Rect2:
		if art == null or not art.ok or art.vase == null:
			return Rect2()
		var s: Vector2 = Vector2(art.vase.get_size()) * global_scale
		var top: Vector2 = global_position + (-RoomTetArt.VASE_ANCHOR - Vector2(0, RoomTetArt.FLOOR_LIFT)) * global_scale
		return Rect2(top, s)

	func _process(delta: float) -> void:
		if waiting:
			_t += delta
			queue_redraw()

	func _draw() -> void:
		if art != null and art.ok:
			if waiting:
				var a := 0.22 + 0.16 * sin(_t * 3.0)
				var pts := PackedVector2Array()
				for k in 24:
					var ang := k * TAU / 24.0
					pts.append(Vector2(cos(ang) * 30.0, sin(ang) * 11.0))
				draw_colored_polygon(pts, Color(1.0, 0.85, 0.35, a))
			draw_texture(art.vase, -RoomTetArt.VASE_ANCHOR - Vector2(0, RoomTetArt.FLOOR_LIFT), Color(1, 1, 1, 0.7) if waiting else Color.WHITE)
