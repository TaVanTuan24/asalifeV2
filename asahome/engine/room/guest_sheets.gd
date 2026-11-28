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
## Round F TECH 4: with [lazy] the manifest is read up front but a kind's textures load only when
## that guest arrives (ResourceLoader.load_threaded_request), and are released when it leaves.
var lazy := false
var pending := {}            # path -> [kind, anim, dir, generation]
## Round G TECH 2: per-species generation; release(k) bumps it so a load requested before the
## release is drained and dropped, never resident again.
var generation := {}         # kind -> int
var stale_dropped := 0
var requests := 0
var releases := 0
## Bytes of guest strips resident across every lazy GuestSheets (counted in the shared 24 MB
## budget with Asa's strips, see AsaSpriteSet.loaded_bytes). Eager sheets (tools, tests) do not count.
static var resident := {}    # path -> bytes
## Round H TECH 3: a hard cap on resident guest strips. One species is ~4.7 MB, so a second
## species (the bird while a cat visits) waits until the first is released, then loads.
const GUEST_CAP_BYTES := 6 * 1024 * 1024
static var cap_bytes := GUEST_CAP_BYTES
## Round H: every threaded request still in flight (any instance), so the exit can drain them
## (Godot must not quit with unfetched threaded loads).
## Round I TECH 1: each entry also carries its kind and the bytes it will take, so the cap counts
## loads still in flight (two species both loading threaded can no longer pass the cap together).
static var in_flight := {}   # path -> {"kind": k, "bytes": n}
var _deferred_sig := -1       # review round J T5: bytes seen at the last deferred retry
var deferred_retries := 0
var deferred := {}           # kind -> true: asked while over the cap, loads when room frees
var deferrals := 0

## What kind [k]'s strips will take once loaded (from the manifest frame counts).
func estimate_bytes(k: String) -> int:
	var n := 0
	for e in _strips(k):
		var st: Dictionary = e[2]
		if st.get("tex") != null:
			continue
		n += int(st.get("frames", 8)) * cell * cell * 4
	return n

## Bytes resident for kinds other than [k] (any GuestSheets).
func _others_bytes(k: String) -> int:
	var mine := {}
	for e in _strips(k):
		mine[_rkey(e[2])] = true
	var n := 0
	for p in resident:
		if not mine.has(p):
			n += int(resident[p])
	return n

## Round I TECH 1: bytes of threaded loads in flight for kinds other than [k] (every instance).
static func in_flight_bytes(except_kind := "") -> int:
	var n := 0
	for p in in_flight:
		var e = in_flight[p]
		if e is Dictionary and str(e.get("kind", "")) != except_kind:
			n += int(e.get("bytes", 0))
	return n

## Exit / test teardown: fetch every threaded load still in flight (blocking is fine here).
static func drain_all() -> int:
	var n := 0
	orphans.clear()
	for p in in_flight.keys():
		if TexLoader.status(p) != ResourceLoader.THREAD_LOAD_INVALID_RESOURCE:
			TexLoader.fetch(p)
			n += 1
		in_flight.erase(p)
	return n

## Review round J T5 + round K TECH 8: a guest leaving mid-load does NOT block the main thread:
## its threaded loads still in flight become [orphans], left to finish in the background; each is
## collected (non-blocking, once its status is no longer in progress) and discarded by
## [poll_orphans] (main calls it every frame). Their bytes stay in [in_flight] until then (they are
## really being loaded). Returns how many loads were handed over.
static var orphans := {}            # path -> true
static var sync_waited := 0   # tests (round P tech P1 1): sync requests that waited for an in-flight load
static var sync_collected := 0      # tests (round O tech P1)
static var orphans_discarded := 0   # tests
static var orphans_adopted := 0     # tests (round L tech P2 2)
func drain() -> int:
	var n := 0
	for p in pending.keys():
		if TexLoader.status(p) != ResourceLoader.THREAD_LOAD_INVALID_RESOURCE:
			orphans[p] = true
		else:
			in_flight.erase(p)
		n += 1
	pending.clear()
	deferred.clear()
	return n

## Round K TECH 8: collects finished orphan loads and throws them away; never waits.
static func poll_orphans() -> int:
	if orphans.is_empty():
		return 0
	var n := 0
	for p in orphans.keys():
		var st := TexLoader.status(p)
		if st == ResourceLoader.THREAD_LOAD_IN_PROGRESS:
			continue
		if st == ResourceLoader.THREAD_LOAD_LOADED:
			TexLoader.fetch(p)   # done: returns at once; the texture is dropped right here
		orphans.erase(p)
		in_flight.erase(p)
		orphans_discarded += 1
		n += 1
	return n

static func shared_bytes() -> int:
	var n := 0
	for p in resident:
		n += int(resident[p])
	return n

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
func load_from(path: String = PATH, lazy_load := false) -> GuestSheets:
	sheets = {}
	lazy = lazy_load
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
		var tex: Texture2D = null
		if lazy:
			if not ResourceLoader.exists(p) and not FileAccess.file_exists(p):
				continue
		else:
			tex = _tex(p)
			if tex == null:
				continue
		var frames := int(e.get("frames", 0))
		var by_width := int(tex.get_width() / maxi(1, cell)) if tex != null else 0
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
			"file": str(e["file"]), "path": p,
		}
	return self

## Per instance (two lazy sheets may hold the same file) so a release only drops its own share.
func _rkey(st: Dictionary) -> String:
	return "%d|%s" % [get_instance_id(), str(st.get("path", ""))]

static func _bytes(t: Texture2D) -> int:
	return 0 if t == null else t.get_width() * t.get_height() * 4

## Every strip of kind [k] as [anim, dir, strip].
func _strips(k: String) -> Array:
	var out: Array = []
	for an in sheets.get(k, {}):
		for d in sheets[k][an]:
			out.append([an, d, sheets[k][an][d]])
	return out

## Round F: start loading kind [k] (threaded). [sync] loads at once (tests, capture).
## Review round N UX P1 3: [over_cap] skips the soft budget (a guest that is coming into view
## must not show its flat placeholder body while another species holds the budget).
var over_cap_loads := 0   # tests
func request(k: String, sync := false, over_cap := false) -> void:
	requests += 1
	var others := _others_bytes(k) + in_flight_bytes(k)   # round I TECH 1: in-flight loads count
	if over_cap and lazy and others > 0 and others + estimate_bytes(k) > cap_bytes:
		over_cap_loads += 1
	if lazy and not sync and not over_cap and others > 0 and others + estimate_bytes(k) > cap_bytes:
		if not deferred.has(k):
			deferrals += 1
		deferred[k] = true   # code-drawn until the other species leaves (poll retries)
		return
	deferred.erase(k)
	for e in _strips(k):
		var st: Dictionary = e[2]
		if st.get("tex") != null:
			continue
		var p := str(st["path"])
		if sync or not ResourceLoader.exists(p):
			# round O tech P1: a sync request never drops a pending (or orphaned) threaded load
			# unfetched (TexLoader kept the path and the next request doubled it: 24 of the
			# real-renderer run's dup_requests=29, 8 strips x cat / puppy / bird). A finished load is
			# collected here (one fetch, its texture used); one still running stays in [pending] /
			# [orphans] for poll() / poll_orphans() to collect (a blocking get on a load in progress
			# raced the GL texture upload: "uninitialized RID")
			var tex: Texture2D = null
			var pend := pending.has(p) or orphans.has(p)
			var stt: int = TexLoader.status(p) if pend else ResourceLoader.THREAD_LOAD_INVALID_RESOURCE
			if pend and stt == ResourceLoader.THREAD_LOAD_IN_PROGRESS:
				# review round P tech P1 1: the threaded load is still running: NEVER load() the same
				# path now (a blocking load beside the in-flight one raced the GL upload: "uninitialized
				# RID" in r12 under load). The strip keeps its code-drawn body until poll() collects it.
				sync_waited += 1
				if orphans.has(p):
					orphans.erase(p)
					pending[p] = [k, e[0], e[1], int(generation.get(k, 0))]
					in_flight[p] = {"kind": k, "bytes": int(st.get("frames", 8)) * cell * cell * 4}
					orphans_adopted += 1
				else:
					# review round Q TECH P2: release-then-same-kind sync must bump the pending
					# generation, or poll() drops the texture as stale (pending still holds the old one)
					pending[p][3] = int(generation.get(k, 0))
				continue
			if pend and stt == ResourceLoader.THREAD_LOAD_LOADED:
				var res = TexLoader.fetch(p)
				if res is Texture2D:
					tex = res
				sync_collected += 1
			if pend:
				pending.erase(p)
				orphans.erase(p)
				in_flight.erase(p)
			_set_tex(st, tex if tex != null else _tex(p))
		elif orphans.has(p):
			# round L tech P2 2: the same species came back while its old load still runs: adopt
			# that load again (a new request on the same path would come back INVALID and steal it)
			orphans.erase(p)
			pending[p] = [k, e[0], e[1], int(generation.get(k, 0))]
			in_flight[p] = {"kind": k, "bytes": int(st.get("frames", 8)) * cell * cell * 4}
			orphans_adopted += 1
		elif pending.has(p):
			# round H: a load left pending by a release is wanted again: keep it, current generation
			pending[p][3] = int(generation.get(k, 0))
		else:
			# review round P leftover: a previous GuestSheets may have left this path in
			# TexLoader.requested (LOADED, not yet fetched) without pending / orphans — a new
			# request() used to count as a dup (r16 quiet run: 8 puppy strips, guest:puppy<-guest:puppy st3).
			# Adopt that load; never load_threaded_request a path already in flight or finished-unfetched.
			if TexLoader.requested.has(p) or TexLoader.queued.has(p):
				pending[p] = [k, e[0], e[1], int(generation.get(k, 0))]
				in_flight[p] = {"kind": k, "bytes": int(st.get("frames", 8)) * cell * cell * 4}
				orphans.erase(p)
			elif TexLoader.request(p, "guest:%s#%d" % [k, get_instance_id()]) == OK:
				pending[p] = [k, e[0], e[1], int(generation.get(k, 0))]
				in_flight[p] = {"kind": k, "bytes": int(st.get("frames", 8)) * cell * cell * 4}
			else:
				_set_tex(st, _tex(p))

## Round F: picks up finished threaded loads (call every frame).
const GRAVE_POLLS := 4
var _grave: Array = []   # [texture, polls left]: released textures kept alive for a few frames
var grave_peak := 0      # tests
func poll() -> int:
	var done := 0
	if not _grave.is_empty():
		grave_peak = maxi(grave_peak, _grave.size())
		var keep: Array = []
		for gv in _grave:
			gv[1] = int(gv[1]) - 1
			if int(gv[1]) > 0:
				keep.append(gv)
		_grave = keep
	# review round J T5: deferred kinds retry only when the resident / in-flight bytes changed
	# (no request() storm every frame while another species holds the budget)
	if not deferred.is_empty():
		var sig := shared_bytes() + in_flight_bytes()
		if sig != _deferred_sig:
			_deferred_sig = sig
			deferred_retries += 1
			for k in deferred.keys():
				request(k)
	for p in pending.keys():
		var st := TexLoader.status(p)
		if st == ResourceLoader.THREAD_LOAD_IN_PROGRESS:
			continue
		var w: Array = pending[p]
		pending.erase(p)
		if st != ResourceLoader.THREAD_LOAD_LOADED:
			in_flight.erase(p)
			push_warning("AsaHome: guest strip threaded load failed (%d) %s" % [st, p])
		var strip: Dictionary = sheets.get(w[0], {}).get(w[1], {}).get(w[2], {})
		if st == ResourceLoader.THREAD_LOAD_LOADED:
			var res = TexLoader.fetch(p)
			in_flight.erase(p)
			if w.size() > 3 and int(w[3]) != int(generation.get(w[0], 0)):
				stale_dropped += 1
				continue
			if res is Texture2D and not strip.is_empty():
				_set_tex(strip, res)
				done += 1
	return done

## Round F: blocks until kind [k]'s pending loads finish (tests).
## Review round P tech P1 1: [block] false collects only the loads that are done (never a blocking
## get on a load in progress: under load that raced the GL upload, "uninitialized RID").
var finish_skipped := 0   # tests
func finish(k: String, block := true) -> void:
	for e in _strips(k):
		var p := str(e[2].get("path", ""))
		if pending.has(p) and not block and TexLoader.status(p) == ResourceLoader.THREAD_LOAD_IN_PROGRESS:
			finish_skipped += 1
			continue
		if pending.has(p):
			var res = TexLoader.fetch(p)
			in_flight.erase(p)
			pending.erase(p)
			if res is Texture2D:
				_set_tex(e[2], res)

## Round F: drops kind [k]'s textures (lazy mode only; eager sheets stay).
func release(k: String) -> void:
	if not lazy:
		return
	releases += 1
	deferred.erase(k)
	generation[k] = int(generation.get(k, 0)) + 1
	for e in _strips(k):
		var st: Dictionary = e[2]
		var p := str(st.get("path", ""))
		# Round G TECH 2 + round H: a pending threaded load stays in [pending] tagged with the old
		# generation; poll() hands it over once it has finished (never a blocking get here) and
		# drops it as stale.
		# review round P tech (stress run 3: "uninitialized RID" after a release): the guest's canvas
		# item may still hold draw commands for this texture until its next redraw, so the released
		# texture stays referenced for a few polls (frames) before it can be freed
		if st.get("tex") != null:
			_grave.append([st["tex"], GRAVE_POLLS])
		st["tex"] = null
		resident.erase(_rkey(st))

func _set_tex(st: Dictionary, tex: Texture2D) -> void:
	if tex == null:
		return
	st["tex"] = tex
	var by_width := int(tex.get_width() / maxi(1, cell))
	if by_width >= 1:
		st["frames"] = by_width
	if lazy:
		resident[_rkey(st)] = _bytes(tex)

## Review round N UX P1 3: a load for [k] is still in flight.
func pending_kind(k: String) -> bool:
	for e in _strips(k):
		if pending.has(str(e[2].get("path", ""))):
			return true
	return false

func loaded_kind(k: String) -> bool:
	return has_kind(k)

## Kinds listed in the manifest (loaded or not).
func known(k: String) -> bool:
	return sheets.has(k)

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

## A kind with at least one strip loaded (lazy sheets fall back to code-drawn until then).
func has_kind(k: String) -> bool:
	if not sheets.has(k):
		return false
	for e in _strips(k):
		if e[2].get("tex") != null:
			return true
	return false

func has_anim(k: String, anim: String) -> bool:
	if not (sheets.has(k) and (sheets[k] as Dictionary).has(anim)):
		return false
	for d in sheets[k][anim]:
		if sheets[k][anim][d].get("tex") != null:
			return true
	return false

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
	if not dirs.has(base) or dirs[base].get("tex") == null:
		base = ""
		for d in ["E", "S", "W", "N"]:
			if dirs.has(d) and dirs[d].get("tex") != null:
				base = d
				break
		if base == "":
			return {}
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
func draw(ci: CanvasItem, strip: Dictionary, f: int, at: Vector2, flip: bool, scale := 1.0, modulate := Color.WHITE, squash := Vector2.ONE) -> void:
	if strip.get("tex") == null:
		return
	var c := float(cell)
	var anchor: Vector2 = strip.get("anchor", Vector2(c * 0.5, c - 16.0))
	var s := scale * display_scale
	# round M: [squash] (the settle bounce) is applied here; a draw_set_transform before this call
	# was replaced by this one and never showed
	ci.draw_set_transform(at, 0.0, Vector2(-s if flip else s, s) * squash)
	ci.draw_texture_rect_region(strip["tex"], Rect2(-anchor, Vector2(c, c)), Rect2(Vector2(f * c, 0), Vector2(c, c)), modulate)
	ci.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)

## Screen-space box of a drawn guest (local, before the node transform) for occlusion checks.
func local_rect(strip: Dictionary, at: Vector2, scale := 1.0) -> Rect2:
	var c := float(cell) * scale * display_scale
	var anchor: Vector2 = strip.get("anchor", Vector2(cell * 0.5, cell - 16.0)) * scale * display_scale
	return Rect2(at - anchor, Vector2(c, c))
