## Round E (user approved the P8 guest art, t285u): the cat, rabbit and bird strips from
## res://assets/guests (144 px cells, foot anchor 72,128). Shared by RoomGuests (cat, rabbit) and
## RoomVisitor (bird). A kind or anim without a strip keeps its code-drawn look (puppy, hamster and
## squirrel have no strips yet and stay hidden).
## Facings follow AsaFacing (E = screen SE, S = screen SW). With [MIRROR_WN] (reversible, also
## "mirrorWN" in the manifest) W is the E strip mirrored and N the S strip mirrored; when off, real
## W / N strips are used if the manifest lists them, else E / S unmirrored.
class_name GuestSheets
extends RefCounted

const PATH := "res://assets/guests/guest_sheets.json"
const CELL := 144
const ANIMS := ["walk", "idle", "sleep", "pet"]
const KINDS := ["cat", "rabbit", "bird", "puppy", "hamster", "squirrel"]
const MIRROR_WN := true
const DEFAULT_FPS := {"walk": 10.0, "idle": 4.0, "sleep": 3.0, "pet": 8.0}

## kind -> anim -> dir -> {"tex", "frames", "fps", "loop", "anchor"}
var sheets := {}
var mirror_wn := MIRROR_WN
var cell := CELL
var display_scale := 1.0
var loaded_path := ""

static func parse_strip(name: String) -> Dictionary:
	var re := RegEx.new()
	re.compile("^guest_([a-z]+)_([a-z]+)_([ESWN])_(\\d+)f_" + str(CELL) + "(\\.[a-z0-9]+)?$")
	var m := re.search(name)
	if m == null:
		return {}
	if not m.get_string(1) in KINDS or not m.get_string(2) in ANIMS:
		return {}
	return {"kind": m.get_string(1), "anim": m.get_string(2), "dir": m.get_string(3), "frames": int(m.get_string(4))}

## Reads either manifest shape:
## - the shipped one: "strips": [file names] + "meta": {file: {fps, loop, footAnchor}};
## - the asa-iso one (v4 .. v6+): "guests": {kind: {"<anim>_<DIR>": {file, frames, fps, loop,
##   footAnchor}}}. A direction may have fewer frames than another (each strip keeps its own).
## Frames come from each strip itself (texture width / cell) when it disagrees with the name.
func load_from(path: String = PATH) -> GuestSheets:
	sheets = {}
	loaded_path = path
	if not ResourceLoader.exists(path) and not FileAccess.file_exists(path):
		return self
	var d = JSON.parse_string(FileAccess.get_file_as_string(path))
	if typeof(d) != TYPE_DICTIONARY:
		return self
	var cv = d.get("cell", CELL)
	cell = int(cv[0]) if cv is Array else int(cv)
	display_scale = float(d.get("displayScale", 1.0))
	if d.has("mirrorWN"):
		mirror_wn = bool(d["mirrorWN"]) and MIRROR_WN
	var anchor0: Array = d.get("footAnchor", [cell * 0.5, cell - 16])
	var dir := path.get_base_dir()
	for e in manifest_entries(d):
		var p := dir.path_join(str(e["file"]))
		var tex := _tex(p)
		if tex == null:
			continue
		var frames := int(e.get("frames", 0))
		var by_width := int(tex.get_width() / maxi(1, cell))
		if by_width >= 1 and (frames <= 0 or frames != by_width):
			frames = by_width
		var a: Array = e.get("footAnchor", anchor0) if e.get("footAnchor") != null else anchor0
		var k: String = e["kind"]
		var an: String = e["anim"]
		if not sheets.has(k):
			sheets[k] = {}
		if not (sheets[k] as Dictionary).has(an):
			sheets[k][an] = {}
		sheets[k][an][e["dir"]] = {
			"tex": tex, "frames": maxi(1, frames),
			"fps": float(e["fps"]) if e.get("fps") != null else float(DEFAULT_FPS.get(an, 8.0)),
			"loop": bool(e["loop"]) if e.get("loop") != null else an != "pet",
			"anchor": Vector2(float(a[0]), float(a[1])),
			"file": str(e["file"]),
		}
	return self

## Flat list of {file, kind, anim, dir, frames, [fps], [loop], [footAnchor]} from a manifest.
static func manifest_entries(d: Dictionary) -> Array:
	var out: Array = []
	var meta: Dictionary = d.get("meta", {}) if d.get("meta") is Dictionary else {}
	for name in d.get("strips", []):
		var info := parse_strip(str(name))
		if info.is_empty():
			continue
		var m: Dictionary = meta.get(str(name), {})
		info["file"] = str(name)
		for key in ["fps", "loop", "footAnchor", "frames"]:
			if m.has(key):
				info[key] = m[key]
		out.append(info)
	var g = d.get("guests", {})
	if g is Dictionary:
		for k in g:
			if not str(k) in KINDS or not g[k] is Dictionary:
				continue
			for key in g[k]:
				var parts := str(key).split("_")
				var c = g[k][key]
				if parts.size() != 2 or not parts[0] in ANIMS or not parts[1] in ["E", "S", "W", "N"] or not c is Dictionary:
					continue
				var file := str(c.get("file", ""))
				if file == "":
					continue
				var info := {"file": file, "kind": str(k), "anim": parts[0], "dir": parts[1],
					"frames": int(c.get("frames", 0))}
				for f in ["fps", "loop", "footAnchor"]:
					if c.has(f):
						info[f] = c[f]
				out.append(info)
	return out

static func _tex(p: String) -> Texture2D:
	if ResourceLoader.exists(p):
		var res = load(p)
		if res is Texture2D:
			return res
	elif FileAccess.file_exists(p):
		var im := Image.load_from_file(ProjectSettings.globalize_path(p) if p.begins_with("res://") or p.begins_with("user://") else p)
		if im != null and not im.is_empty():
			return ImageTexture.create_from_image(im)
	return null

func has_kind(k: String) -> bool:
	return sheets.has(k)

func has_anim(k: String, anim: String) -> bool:
	return sheets.has(k) and (sheets[k] as Dictionary).has(anim)

## Which strip and whether to mirror it for facing [f] (E, S, W, N).
func strip_for(k: String, anim: String, f: String) -> Dictionary:
	if not has_anim(k, anim):
		return {}
	var dirs: Dictionary = sheets[k][anim]
	if not mirror_wn and dirs.has(f):
		return {"strip": dirs[f], "flip": false, "dir": f}
	var base := f
	var flip := false
	if f == "W":
		base = "E"
		flip = mirror_wn
	elif f == "N":
		base = "S"
		flip = mirror_wn
	if not dirs.has(base):
		base = "E" if dirs.has("E") else str(dirs.keys()[0])
	return {"strip": dirs[base], "flip": flip, "dir": base}

## Review round E: the walk plays a whole number of loops over [walk_time] (it ends on frame 0 at
## the spot). 8 frames at 10 fps over WALK_TIME 3.2 s = 4 loops at exactly 10 fps.
static func walk_fps(frames: int, fps: float, walk_time: float) -> float:
	if walk_time <= 0.0 or frames <= 0:
		return fps
	var loops := maxf(1.0, roundf(walk_time * fps / float(frames)))
	return loops * float(frames) / walk_time

## Frame index for a strip at time [t] (one-shots hold their last frame).
static func frame_at(strip: Dictionary, t: float, fps_override := 0.0) -> int:
	var frames := maxi(1, int(strip.get("frames", 1)))
	var fps := fps_override if fps_override > 0.0 else float(strip.get("fps", 8.0))
	var i := int(floor(maxf(0.0, t) * fps))
	if bool(strip.get("loop", true)):
		return i % frames
	return mini(i, frames - 1)

static func duration(strip: Dictionary) -> float:
	return float(maxi(1, int(strip.get("frames", 1)))) / maxf(0.1, float(strip.get("fps", 8.0)))

## Draws frame [f] of [strip] on [ci] with its foot anchor at [at] (local), mirrored when [flip].
func draw(ci: CanvasItem, strip: Dictionary, f: int, at: Vector2, flip: bool, scale := 1.0, modulate := Color.WHITE) -> void:
	var c := float(cell)
	var anchor: Vector2 = strip.get("anchor", Vector2(c * 0.5, c - 16.0))
	var s := scale * display_scale
	ci.draw_set_transform(at, 0.0, Vector2(-s if flip else s, s))
	ci.draw_texture_rect_region(strip["tex"], Rect2(-anchor, Vector2(c, c)), Rect2(Vector2(f * c, 0), Vector2(c, c)), modulate)
	ci.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)

## Screen-space box of a drawn guest (local, before the node transform) for occlusion checks.
func local_rect(strip: Dictionary, at: Vector2, scale := 1.0) -> Rect2:
	var c := float(cell) * scale * display_scale
	var anchor: Vector2 = strip.get("anchor", Vector2(cell * 0.5, cell - 16.0)) * scale * display_scale
	return Rect2(at - anchor, Vector2(c, c))
