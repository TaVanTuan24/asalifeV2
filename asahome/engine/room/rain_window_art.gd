## Round I art (approved): the rain window v2. While it rains, the curtain-pink and small-mint
## windows swap to their painted rain frames (same size + anchor as the atlas frames) and a
## 3-frame rain-on-glass overlay (4 fps, the drops move 4 px per frame) is drawn over the panes
## INSTEAD of RoomLife._draw_glass (its sky at GLASS_ALPHA 0.62 hid the painted rain).
class_name RainWindowArt
extends RefCounted

const DIR := "res://assets/seasonal/rain_window/"
const MANIFEST := DIR + "rain_window_items_v2.json"
const FPS := 4.0

static var _cache: RainWindowArt = null

var ok := false
var frames := {}     # "<key>|<f>" -> {tex, anchor}
var glass := {}      # "<key>|<f>" -> {texs: [3], offset: Vector2 (from the anchor)}

## Review round J TECH: idle = only the cache itself holds the art (no node keeps it).
static func cache_idle() -> bool:
	return _cache != null and _cache.get_reference_count() <= 2

static func get_art() -> RainWindowArt:
	if _cache == null:
		_cache = RainWindowArt.new()
		TextureLedger.register_evictor("RainWindowArt", "seasonal", RainWindowArt.cache_idle, RainWindowArt.release_cache)
		_cache._load()
	return _cache

static func release_cache() -> void:
	if _cache == null:
		return
	for k in _cache.frames:
		TextureLedger.forget((_cache.frames[k]["tex"] as Texture2D).resource_path)
	for k in _cache.glass:
		for t in _cache.glass[k]["texs"]:
			TextureLedger.forget((t as Texture2D).resource_path)
	_cache = null

func _load() -> void:
	var d = JSON.parse_string(FileAccess.get_file_as_string(MANIFEST)) if FileAccess.file_exists(MANIFEST) else null
	if not d is Dictionary:
		return
	var items: Dictionary = d.get("items", {})
	var re := RegEx.new()
	re.compile("^(?:overlays/)?(window_[a-z_]+?)_rain(?:_glass)?_v2_f(\\d)(?:_l(\\d))?\\.png$")
	for file in items:
		var m := re.search(str(file))
		if m == null:
			continue
		var it: Dictionary = items[file]
		var t := RoomXmasArt._tex_at(DIR + str(file))
		if t == null:
			continue
		var key := "%s|%s" % [m.get_string(1), m.get_string(2)]
		if str(it.get("kind", "")) == "full_frame_dropin":
			var a: Array = it.get("anchor", [0, 0])
			frames[key] = {"tex": t, "anchor": Vector2(float(a[0]), float(a[1]))}
		elif str(it.get("kind", "")) == "rain_glass_overlay":
			var o: Array = it.get("offsetFromAnchor", [0, 0])
			if not glass.has(key):
				glass[key] = {"texs": [null, null, null], "offset": Vector2(float(o[0]), float(o[1]))}
			var li := int(m.get_string(3))
			if li >= 0 and li < 3:
				glass[key]["texs"][li] = t
	for k in glass.keys():
		if (glass[k]["texs"] as Array).has(null):
			glass.erase(k)
	ok = not frames.is_empty() and not glass.is_empty()

## "<sprite key>|<frame>" for a window node, "" when it has no rain art.
static func key_for(furn) -> String:
	if furn == null or not furn.uses_sprite():
		return ""
	var sk := str(furn.meta.get("sprite", furn.furniture_id))
	# review round J T5: rotations 2 and 3 reuse the f0 / f1 art mirrored (see mirrored())
	var f := int(furn.rotation_q) % 2
	for base in ["window_curtain_pink", "window_small_mint"]:
		if sk.begins_with(base) or str(furn.furniture_id).begins_with(base):
			return "%s|%d" % [base, f]
	return ""

## Review round J T5: rotations 2 and 3 draw the f0 / f1 rain art flipped horizontally.
static func mirrored(furn) -> bool:
	return furn != null and int(furn.rotation_q) > 1

func has(key: String) -> bool:
	return frames.has(key) and glass.has(key)

## The glass loop frame at time [t] (0 with reduced motion).
static func loop_index(t: float, reduced: bool) -> int:
	return 0 if reduced else int(floor(t * FPS)) % 3
