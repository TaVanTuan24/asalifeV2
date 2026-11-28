## Asa sprite-sheet abstraction (spec: docs/asahome/ASAHOME_ASA_SPRITE_SPEC.md).
## Clips are keyed by outfit + state + facing: "<state>_<F>", state in idle|walk|sleep|sit|read|work|wave|react,
## F in E|S|W|N (ADR-014 letters = the direction Asa's body faces). Each clip is one horizontal
## strip of `frames` cells of `cell` px; the feet ground point is `footAnchor` inside a cell.
## No art ships with the engine: without a descriptor every lookup misses and AsaCharacter draws
## its neutral placeholder. Never mirrors a facing (mirroring swaps Asa's hair clip to the wrong side).
class_name AsaSpriteSet
extends RefCounted

const SPEC := "asahome-asa-sheets/1"
const DEFAULT_PATH := "res://assets/asa/asa_sheets.json"
const STATES := ["idle", "walk", "sleep", "sit", "read", "work", "wave", "react", "bounce", "shy", "delight"]
const DEFAULT_FPS := {"idle": 6.0, "walk": 10.0, "sleep": 2.0, "sit": 4.0, "read": 4.0, "work": 4.0, "wave": 8.0, "react": 8.0, "bounce": 8.0, "shy": 8.0, "delight": 8.0}

var ok := false
var error := ""
var source := ""
var cell := Vector2i(144, 144)
var foot := Vector2(72, 128)
var display_scale := 1.0
## outfit -> clip key -> {texture, frames, fps, loop, anchor: Vector2, cell: Vector2i, state, [sortBias], [workOffsetTiles], [depth]}
var outfits := {}
## Wave 1 perf: strips are no longer decoded up front (~90 MB of VRAM for 3 outfits). Each clip
## keeps its file path and is loaded the first time it is drawn; release_except() drops the
## textures of outfits Asa is not wearing.
var lazy := true
var loads := 0

static func outfit_key(o: String) -> String:
	var k := o.to_lower()
	return k if k != "" else "default"

static func clip_key(state: String, facing: String) -> String:
	return "%s_%s" % [state.to_lower(), facing]

## Loads a descriptor JSON; textures are resolved relative to it. res:// files load as imported
## resources when available, any other path (or a non-imported file) through Image.load_from_file.
static func load_descriptor(path := DEFAULT_PATH) -> AsaSpriteSet:
	var ss := AsaSpriteSet.new()
	ss.source = path
	if not FileAccess.file_exists(path):
		ss.error = "missing"
		return ss
	var data = JSON.parse_string(FileAccess.get_file_as_string(path))
	if typeof(data) != TYPE_DICTIONARY:
		ss.error = "invalid_json"
		return ss
	ss.apply(data, path.get_base_dir())
	return ss

func apply(data: Dictionary, base_dir: String) -> void:
	if str(data.get("spec", "")) != SPEC:
		error = "unsupported_spec"
		return
	cell = Iso.parse_size(data.get("cell"), cell)
	var fa = data.get("footAnchor", [foot.x, foot.y])
	foot = Vector2(float(fa[0]), float(fa[1]))
	display_scale = float(data.get("displayScale", 1.0))
	var src = data.get("outfits", {})
	if typeof(src) != TYPE_DICTIONARY:
		error = "invalid_outfits"
		return
	for o in src:
		var clips := {}
		for key in src[o]:
			var c: Dictionary = src[o][key]
			var st := str(key).get_slice("_", 0)
			var path := base_dir.path_join(str(c.get("file", "")))
			if not _exists(path):
				continue
			var tex: Texture2D = null
			if not lazy:
				tex = _load_texture(path)
				if tex == null:
					continue
			var frames := maxi(1, int(c.get("frames", 1)))
			var ccell := Iso.parse_size(c.get("cell"), cell)
			var an = c.get("footAnchor", null)
			var clip_d := {"texture": tex, "path": path, "frames": frames, "state": st,
				"fps": float(c.get("fps", DEFAULT_FPS.get(st, 6.0))), "loop": bool(c.get("loop", st not in ["wave", "react", "bounce", "shy", "delight"])),
				"cell": ccell, "anchor": Vector2(float(an[0]), float(an[1])) if an != null else foot}
			if c.get("sortBias") != null:
				clip_d["sortBias"] = int(c["sortBias"])   # pose clips: depth tie-break vs the furniture
			if c.get("workOffsetTiles") != null:
				clip_d["workOffsetTiles"] = float(c["workOffsetTiles"])
			if typeof(c.get("depth")) == TYPE_DICTIONARY:
				clip_d["depth"] = (c["depth"] as Dictionary).duplicate(true)
			clips[str(key)] = clip_d
		outfits[outfit_key(str(o))] = clips
	ok = not outfits.is_empty()
	if not ok:
		error = "no_clips"

static func _exists(path: String) -> bool:
	return (path.begins_with("res://") and ResourceLoader.exists(path)) or FileAccess.file_exists(path)

## Loads the clip's strip on first use (no-op when already loaded). Returns the clip.
var _use_seq := 0
var _used := {}   # review r3: strip path -> last use (LRU for LOW_MEMORY); kept outside the clip dicts

## Review r4: an always-on LRU cap on loaded strips (not only on LOW_MEMORY).
const MAX_LOADED := 12
var max_loaded := MAX_LOADED
var _loaded := {}     # strip path -> clip dict holding a texture
var lru_drops := 0

## Round E TECH: strips can load on a worker thread (ResourceLoader.load_threaded_request); until
## one is ready ensure() leaves its texture null and AsaCharacter keeps drawing the frame it drew
## last. Off by default (tests and tools stay synchronous); main turns it on.
var threaded := false
var _pending := {}        # strip path -> {clip, t0 (usec)}
var strip_loads := 0      # strips loaded (sync or threaded)
var strip_load_ms_max := 0.0

## Round E TECH: a byte budget on top of the count cap; the worn outfit's idle + walk strips are
## pinned (never dropped by the LRU).
const BYTE_BUDGET := 24 * 1024 * 1024
var byte_budget := BYTE_BUDGET
var count_guests := true
var _pinned := {}         # strip path -> true

static func tex_bytes(t: Texture2D) -> int:
	return t.get_width() * t.get_height() * 4 if t != null else 0

## Round H TECH 3: Asa's own resident strips (the ledger's "asa" line).
func strip_bytes() -> int:
	var n := 0
	for p in _loaded:
		n += tex_bytes((_loaded[p] as Dictionary).get("texture"))
	return n

func loaded_bytes() -> int:
	# Round F TECH 4: resident guest strips count in the same 24 MB budget.
	var n := GuestSheets.shared_bytes() if count_guests else 0
	for p in _loaded:
		n += tex_bytes((_loaded[p] as Dictionary).get("texture"))
	return n

## Pins the idle and walk strips of [o] (every facing) and unpins the rest.
func pin_outfit(o: String) -> void:
	_pinned.clear()
	var k := outfit_key(o)
	if not outfits.has(k):
		k = outfit_key("default")   # round F: the key outfit_key builds (was the dead "DEFAULT")
	for key in outfits.get(k, {}):
		var st := str(key).get_slice("_", 0)
		if st in ["idle", "walk"]:
			_pinned[str(outfits[k][key].get("path", ""))] = true

func is_pinned(path: String) -> bool:
	return _pinned.has(path)

## Starts loading the pinned strips (threaded when on), so the first walk never waits.
func prefetch_pinned() -> int:
	var n := 0
	for o in outfits:
		for key in outfits[o]:
			var c: Dictionary = outfits[o][key]
			if _pinned.has(str(c.get("path", ""))) and c.get("texture") == null:
				_request(c)
				n += 1
	return n

func _request(c: Dictionary) -> void:
	var path := str(c.get("path", ""))
	if _pending.has(path):
		return
	var t0 := Time.get_ticks_usec()
	if threaded and path.begins_with("res://") and ResourceLoader.exists(path):
		if TexLoader.request(path, "asa%d" % get_instance_id()) == OK:
			_pending[path] = {"clip": c, "t0": t0}
			return
	_finish(c, _load_texture(path), t0)

func _finish(c: Dictionary, tex: Texture2D, t0: int) -> void:
	var path := str(c.get("path", ""))
	c["texture"] = tex
	loads += 1
	if tex != null:
		strip_loads += 1
		strip_load_ms_max = maxf(strip_load_ms_max, float(Time.get_ticks_usec() - t0) / 1000.0)
		_loaded[path] = c
		_trim_lru(path)

## Collects finished threaded loads (main calls it every frame). Returns how many finished.
func poll() -> int:
	var done := 0
	for path in _pending.keys():
		var st := TexLoader.status(path)
		if st == ResourceLoader.THREAD_LOAD_IN_PROGRESS:
			continue
		var e: Dictionary = _pending[path]
		_pending.erase(path)
		var tex: Texture2D = null
		if st == ResourceLoader.THREAD_LOAD_LOADED:
			var r = TexLoader.fetch(path)
			if r is Texture2D:
				tex = r
		if tex == null:
			tex = _load_texture(path)    # failed on the thread: one synchronous try
		_finish(e["clip"], tex, int(e["t0"]))
		done += 1
	return done

func pending_count() -> int:
	return _pending.size()

## Round K TECH 7: exit: every threaded strip load still in flight is fetched (blocking is fine at
## exit) and dropped, so no worker load outlives the engine. Returns how many were drained.
## Round O tech P1: a blocking fetch can run main-thread work that asks for a strip again (the
## clip's texture was still null): each drained clip now gets its texture, and the drain repeats
## until nothing is in flight (bounded).
func drain_pending() -> int:
	var n := 0
	for pass_i in 8:
		if _pending.is_empty():
			break
		for path in _pending.keys():
			var e: Dictionary = _pending[path]
			_pending.erase(path)
			var tex: Texture2D = null
			if TexLoader.status(path) != ResourceLoader.THREAD_LOAD_INVALID_RESOURCE:
				var r = TexLoader.fetch(path)
				tex = r as Texture2D
			var c: Dictionary = e.get("clip", {})
			if not c.is_empty() and c.get("texture") == null:
				_finish(c, tex, int(e.get("t0", Time.get_ticks_usec())))
			n += 1
	return n

func ensure(c: Dictionary) -> Dictionary:
	if c.is_empty():
		return c
	_use_seq += 1
	var path := str(c.get("path", ""))
	_used[path] = _use_seq
	if c.get("texture") != null:
		_loaded[path] = c
		return c
	_request(c)
	return c

## Drops the least recently drawn strips beyond [max_loaded] or [byte_budget] (never [keep], never
## a pinned strip).
func _trim_lru(keep: String) -> void:
	for p in _loaded.keys():
		if (_loaded[p] as Dictionary).get("texture") == null:
			_loaded.erase(p)
	while _loaded.size() > max_loaded or loaded_bytes() > byte_budget:
		var oldest := ""
		var seq := 1 << 62
		for p in _loaded:
			if p == keep or _pinned.has(p):
				continue
			var u := int(_used.get(p, 0))
			if u < seq:
				seq = u
				oldest = p
		if oldest == "":
			return
		(_loaded[oldest] as Dictionary)["texture"] = null
		_loaded.erase(oldest)
		lru_drops += 1

func loaded_count() -> int:
	var n := 0
	for o in outfits:
		for k in outfits[o]:
			if outfits[o][k].get("texture") != null:
				n += 1
	return n

## Drops the strips of every outfit except [keep] (review r3: default too when it is not worn; it
## reloads lazily if a fallback needs it). [keep_recent] >= 0 also trims the worn outfit to its
## most recently drawn strips (LRU), for LOW_MEMORY. Returns how many strips were dropped.
func release_except(keep: String, keep_recent := -1) -> int:
	var dropped := 0
	var k := outfit_key(keep)
	for o in outfits:
		if o == k:
			continue
		for key in outfits[o]:
			if outfits[o][key].get("texture") != null:
				outfits[o][key]["texture"] = null
				dropped += 1
	if keep_recent >= 0 and outfits.has(k):
		var loaded: Array = []
		for key in outfits[k]:
			if outfits[k][key].get("texture") != null:
				loaded.append(outfits[k][key])
		loaded.sort_custom(func(a, b): return int(_used.get(str(a.get("path", "")), 0)) > int(_used.get(str(b.get("path", "")), 0)))
		for i in range(keep_recent, loaded.size()):
			loaded[i]["texture"] = null
			dropped += 1
	return dropped

static func _load_texture(path: String) -> Texture2D:
	if path.begins_with("res://") and ResourceLoader.exists(path):
		var r = load(path)
		if r is Texture2D:
			return r
	if not FileAccess.file_exists(path):
		return null
	var img := Image.load_from_file(ProjectSettings.globalize_path(path))
	if img == null or img.is_empty():
		return null
	return ImageTexture.create_from_image(img)

## True only when that outfit itself has the strip (no default fallback).
func has_clip(outfit: String, state: String, facing: String) -> bool:
	var clips: Dictionary = outfits.get(outfit_key(outfit), {})
	return clips.has(clip_key(state, facing))

## Exact clip: outfit state_F, then default state_F. No sit/idle fallback.
func exact_clip(outfit: String, state: String, facing: String) -> Dictionary:
	var o := outfit_key(outfit)
	var k := clip_key(state, facing)
	for oo in [o, "default"]:
		var clips: Dictionary = outfits.get(oo, {})
		if clips.has(k):
			return ensure(clips[k])
	return {}

## Clip lookup with fallbacks: outfit state_F -> default state_F, then (for work) sit_F,
## then outfit idle_F -> default idle_F. Returns {} when nothing matches (placeholder).
func clip(outfit: String, state: String, facing: String) -> Dictionary:
	var states: Array[String] = [state.to_lower()]
	if state.to_lower() == "work":
		states.append("sit")
	states.append("idle")
	var o := outfit_key(outfit)
	for st in states:
		var k := clip_key(st, facing)
		for oo in [o, "default"]:
			var clips: Dictionary = outfits.get(oo, {})
			if clips.has(k):
				return ensure(clips[k])
	return {}

## Frame index for an animation time `t` (seconds). Non-looping clips hold the last frame.
static func frame_index(c: Dictionary, t: float) -> int:
	if c.is_empty():
		return 0
	var n: int = c["frames"]
	var i := int(floor(t * float(c["fps"])))
	return posmod(i, n) if c["loop"] else mini(i, n - 1)

static func frame_region(c: Dictionary, i: int) -> Rect2:
	var cs: Vector2i = c["cell"]
	return Rect2(Vector2(cs.x * i, 0), Vector2(cs))
