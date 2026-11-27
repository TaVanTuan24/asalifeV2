## Round I art (approved): the tea cup v2 for the tea micro-moment. Canvas 96x128, anchor [39,126].
## Draw order: inner porcelain -> the tea fill, clipped to the inner mask (its row spans from the
## manifest) -> shell -> the target line (drawn from the mask spans at THIS cup's level, 0.70..0.85;
## the baked 78% line layer is not used) -> steam f0..f2 at 4 fps.
class_name TeaCupArt
extends RefCounted

const DIR := "res://assets/minigame/tea_cup/"
const MANIFEST := DIR + "tea_cup_items_v2.json"
const STEAM_FPS := 4.0

static var _cache: TeaCupArt = null

var ok := false
var inner: Texture2D
var shell: Texture2D
var steam: Array = []
var spans := {}            # row y -> Vector2i(x0, x1) inclusive
var top_y := 76
var bottom_edge := 113
var rows := 37
var anchor := Vector2(39, 126)
var centre := Vector2(39, 95)   # the inner's middle (what the gauge centres)
var body_w := 65.0

## Review round J TECH: soft-evict (props): drop the cached cup and forget it in the ledger.
static func release_cache() -> void:
	if _cache == null:
		return
	for t in [_cache.inner, _cache.shell] + _cache.steam:
		if t != null:
			TextureLedger.forget((t as Texture2D).resource_path)
	_cache = null

## Review round J TECH: idle = only the cache itself holds the art (no node keeps it).
static func cache_idle() -> bool:
	return _cache != null and _cache.get_reference_count() <= 2

static func get_art() -> TeaCupArt:
	if _cache == null:
		_cache = TeaCupArt.new()
		TextureLedger.register_evictor("TeaCupArt", "props", TeaCupArt.cache_idle, TeaCupArt.release_cache)
		_cache._load()
	return _cache

func _load() -> void:
	var d = JSON.parse_string(FileAccess.get_file_as_string(MANIFEST)) if FileAccess.file_exists(MANIFEST) else null
	if not d is Dictionary:
		return
	var inn: Dictionary = d.get("inner", {})
	top_y = int(inn.get("top_y", 76))
	bottom_edge = int(inn.get("bottom_edge_y", 113))
	rows = int(inn.get("height_rows", 37))
	var r: Array = inn.get("rect", [7, 76, 65, 37])
	body_w = float(r[2])
	centre = Vector2(float(r[0]) + float(r[2]) * 0.5, float(r[1]) + float(r[3]) * 0.5)
	var a: Array = d.get("anchor", [39, 126])
	anchor = Vector2(float(a[0]), float(a[1]))
	var sp: Dictionary = inn.get("spans_inclusive", {})
	for k in sp:
		spans[int(k)] = Vector2i(int(sp[k][0]), int(sp[k][1]))
	inner = RoomXmasArt._tex_at(DIR + "tea_cup_inner_v2.png", "props")
	shell = RoomXmasArt._tex_at(DIR + "tea_cup_shell_v2.png", "props")
	for i in 3:
		var t := RoomXmasArt._tex_at(DIR + "tea_cup_steam_v2_f%d.png" % i, "props")
		if t != null:
			steam.append(t)
	ok = inner != null and shell != null and steam.size() == 3 and not spans.is_empty()

## Canvas row of fill level [p] (0..1): rows >= this are tea (the manifest's fill rule).
func row_for(p: float) -> int:
	return bottom_edge - int(round(clampf(p, 0.0, 1.0) * rows))

## The mask span nearest row [y] (rows outside the inner clamp to its top / bottom).
func span_at(y: int) -> Vector2i:
	var yy := clampi(y, top_y, bottom_edge - 1)
	return spans.get(yy, Vector2i(int(centre.x), int(centre.x)))
