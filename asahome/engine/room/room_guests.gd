## C5 visitors tied to items (procedural, no Asa art, no art files). A cat comes to nap on the
## front-left grass when the room has a rug and a cushioned seat; a rabbit comes to nibble the
## grass when there are 3 or more plants. Never in the rain; not at all with reduced motion.
## Purely decorative: no coins, no ledger, nothing sent to Kotlin. The first visit of each guest
## is remembered on device (user://guests.json) for the album's "Khách ghé chơi" row.
class_name RoomGuests
extends Node2D

const KINDS := ["cat", "rabbit"]
const ALBUM_KINDS := ["bird", "cat", "rabbit"]   # the bird (RoomVisitor) is remembered here too
const FIRST_DELAY := Vector2(40.0, 70.0)
const GAP := Vector2(240.0, 360.0)
## Review r3: while today's guest task or "pet the kitty" wish is open, guests come sooner.
const EAGER_FIRST := Vector2(20.0, 40.0)
const EAGER_GAP := Vector2(120.0, 200.0)
const SUMMON_S := 3.0
const STAY := {"cat": Vector2(45.0, 70.0), "rabbit": Vector2(22.0, 32.0)}
const WALK_TIME := 3.2
const SCALE := 2.0              # wave 2: guests come inside, drawn bigger (was 1.4 in the garden)
const FIRST_CAT_S := 15.0       # wave 2: the very first cat visit is guaranteed ~15 s after entering
const INSIDE := true
const SEEN_PATH := "user://guests.json"
const RUG_PREFIX := "rug_"
const CUSHION := ["sofa_", "armchair_", "bench_cushion", "chair_cushion"]
const NOT_RUG := ["rug_doormat"]   # a doormat is not a rug to nap on
const PLANT_PREFIX := "plant_"
const CAT_FUR := Color(0.96, 0.7, 0.42)
const CAT_STRIPE := Color(0.86, 0.54, 0.3)
const RABBIT_FUR := Color(0.97, 0.95, 0.93)
const PINK := Color(1.0, 0.72, 0.76)
const INK := Color(0.22, 0.16, 0.18)

var room                    # AsaRoom
var garden                  # RoomGarden (weather)
var ambient                 # RoomAmbient (lighting)
var reduced_motion := false
var on_arrived: Callable    # f(kind, first_time) -> Asa notices it, album photo (optional)
var on_left: Callable       # wave 2: f(kind) -> Asa says goodbye
var on_seen: Callable       # wave 2: f(kind, date) -> mirrored to Kotlin (LOCAL_SET guests)
var spot_tile := Vector2i(-1, -1)
var on_rug := false
var seen_path := SEEN_PATH  # tests point this at a scratch file

var kind := ""              # guest on screen now
var phase := "idle"         # idle | in | stay | out
var visits := {"cat": 0, "rabbit": 0}
var seen := {}              # kind -> first date (YYYY-MM-DD)
var _wait := 0.0
var _t := 0.0
var _anim := 0.0
var _stay := 30.0
var _hop := 0.0
var _face := 1.0
var pos := Vector2.ZERO
var _from := Vector2.ZERO
var _to := Vector2.ZERO
var _next := 0              # alternates kinds when both qualify
var rng := RandomNumberGenerator.new()
var eager := false          # review r3: a guest task / wish is open today
var night_nap := false      # review r3: the cat came at night and sleeps on the rug
var summons := 0

func _ready() -> void:
	z_index = AsaRoom.Z_ENTITIES + 5
	z_as_relative = true
	rng.randomize()
	visible = false
	_load_seen()
	_wait = FIRST_CAT_S if not has_seen("cat") else rng.randf_range(FIRST_DELAY.x, FIRST_DELAY.y)

# ---------------------------------------------------------------- who may come

static func _starts(pid: String, prefixes: Array) -> bool:
	for p in prefixes:
		if pid.begins_with(p):
			return true
	return false

func placed_ids() -> Array:
	var out: Array = []
	if room == null:
		return out
	for n in room.placement_nodes():
		if n is FurnitureNode and is_instance_valid(n) and not n.is_queued_for_deletion():
			out.append(str(n.furniture_id))
	return out

## Kinds whose items are in the room right now.
func eligible() -> Array:
	var ids := placed_ids()
	var rug := false
	var seat := false
	var plants := 0
	for pid in ids:
		if pid.begins_with(RUG_PREFIX) and not pid in NOT_RUG:
			rug = true
		if _starts(pid, CUSHION):
			seat = true
		if pid.begins_with(PLANT_PREFIX):
			plants += 1
	var out: Array = []
	if rug and seat:
		out.append("cat")
	if plants >= 3:
		out.append("rabbit")
	return out

func weather_ok() -> bool:
	if reduced_motion or room == null:
		return false
	if garden != null and garden.has_method("is_raining") and garden.is_raining():
		return false
	return true

## Rabbits keep to daylight. Review r3: the cat comes day or night (at night it sleeps on the rug).
func time_ok(k: String) -> bool:
	if k == "rabbit":
		return not is_night() and _lighting() != "DUSK"
	return true

func _lighting() -> String:
	return str(ambient.lighting).to_upper() if ambient != null else "DAY"

func is_night() -> bool:
	return _lighting().begins_with("NIGHT")

## Review r3: guests come sooner while the guest task or the pet wish is open (20-40 s, then 120-200 s).
func set_eager(on: bool) -> void:
	if on == eager:
		return
	eager = on
	if on and phase == "idle":
		_wait = minf(_wait, rng.randf_range(EAGER_FIRST.x, EAGER_FIRST.y))

## Review r3: "Làm ngay" with the lure met: a guest that may come now arrives in a few seconds.
func summon() -> bool:
	if phase != "idle" or not weather_ok():
		return false
	var opts := (eligible() as Array).filter(func(k): return time_ok(k))
	if opts.is_empty():
		return false
	_wait = minf(_wait, SUMMON_S)
	summons += 1
	return true

func can_summon() -> bool:
	return phase == "idle" and weather_ok() and not (eligible() as Array).filter(func(k): return time_ok(k)).is_empty()

func allowed(k: String) -> bool:
	return weather_ok() and time_ok(k) and k in eligible()

# ---------------------------------------------------------------- where

func spot(k: String) -> Vector2:
	if INSIDE and room != null:
		var t := inside_tile(k)
		if t.x >= 0:
			spot_tile = t
			return Iso.grid_to_local(Vector2(t) + Vector2(0.5, 0.5))
	var s: Vector2 = Vector2(room.size) if room != null else Vector2(6, 6)
	if k == "cat":
		return Iso.grid_to_local(Vector2(-0.55, s.y + 0.75))
	return Iso.grid_to_local(Vector2(1.1, s.y + 1.05))

## Wave 2: the cat naps on a rug (its middle tile), the rabbit sits next to a plant; any free floor
## tile otherwise. Never on a tile with standing furniture or where Asa stands.
func inside_tile(k: String) -> Vector2i:
	on_rug = false
	var blocked := {}
	var rugs: Array = []
	var plants: Array = []
	for n in room.placement_nodes():
		if not (n is FurnitureNode) or n.layer != "FLOOR":
			continue
		var fid := str(n.furniture_id)
		if fid.begins_with(RUG_PREFIX) and not fid in NOT_RUG:
			rugs.append(n)
			continue
		if n.is_walkable():
			continue
		if fid.begins_with(PLANT_PREFIX):
			plants.append(n)
		var r: Rect2i = n.tile_rect
		for x in range(r.position.x, r.end.x):
			for y in range(r.position.y, r.end.y):
				blocked[Vector2i(x, y)] = true
	var asa_t := Vector2i(-9, -9)
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room.get("asa_layer") != null else null
	if ctl != null and ctl.asa != null:
		asa_t = ctl.asa.tile
	var free := func(t: Vector2i) -> bool:
		return t.x >= 0 and t.y >= 0 and t.x < room.size.x and t.y < room.size.y and not blocked.has(t) and t != asa_t
	if k == "cat":
		for rug in rugs:
			var r: Rect2i = rug.tile_rect
			var c := r.position + r.size / 2
			for t in [c, c + Vector2i(-1, 0), c + Vector2i(0, -1), r.position]:
				if free.call(t):
					on_rug = true
					return t
	if k == "rabbit":
		for pl in plants:
			var r: Rect2i = pl.tile_rect
			for t in [r.position + Vector2i(r.size.x, 0), r.position + Vector2i(0, r.size.y), r.position + Vector2i(-1, 0), r.position + Vector2i(0, -1)]:
				if free.call(t):
					return t
	for y in range(room.size.y - 1, -1, -1):
		for x in range(room.size.x):
			if free.call(Vector2i(x, y)):
				return Vector2i(x, y)
	return Vector2i(-1, -1)

func _entry_point(to: Vector2) -> Vector2:
	if INSIDE and room != null and room.has_method("door_tiles"):
		var doors: Array = room.door_tiles()
		if not doors.is_empty():
			return Iso.grid_to_local(Vector2(doors[0]) + Vector2(0.5, 0.5))
	return to + Vector2(-170.0, -85.0)

## Depth for an inside guest: just above the rug it lies on, else sorted like a floor item.
func _apply_depth() -> void:
	if not INSIDE or room == null or spot_tile.x < 0:
		z_index = AsaRoom.Z_ENTITIES + 5
		return
	var z := AsaRoom.Z_ENTITIES
	for n in room.placement_nodes():
		if n is FurnitureNode and n.layer == "FLOOR" and n.tile_rect.has_point(spot_tile):
			z = maxi(z, n.z_index + 1)
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room.get("asa_layer") != null else null
	if ctl != null and ctl.asa != null and spot_tile.x + spot_tile.y > ctl.asa.tile.x + ctl.asa.tile.y:
		z = maxi(z, ctl.asa.z_index + 1)
	z_index = z

func arrive(k: String) -> void:
	if room == null:
		return
	kind = k
	_to = spot(k)
	_from = _entry_point(_to)
	_apply_depth()
	pos = _from
	_face = 1.0
	phase = "in"
	_t = 0.0
	var st: Vector2 = STAY[k]
	_stay = rng.randf_range(st.x, st.y)
	night_nap = k == "cat" and is_night()
	if night_nap:
		_stay *= 2.0   # a night nap lasts longer
	visits[k] = int(visits[k]) + 1
	visible = true

func leave() -> void:
	if phase == "idle" or phase == "out":
		return
	if on_left.is_valid():
		on_left.call(kind)
	_from = pos
	_to = _entry_point(pos) if INSIDE else pos + Vector2(-170.0, -85.0)
	_face = -1.0
	phase = "out"
	_t = 0.0

func _process(delta: float) -> void:
	step(delta)

func step(delta: float) -> void:
	_anim += delta
	match phase:
		"idle":
			if not weather_ok():
				return
			_wait -= delta
			if _wait > 0.0:
				return
			var opts := (eligible() as Array).filter(func(k): return time_ok(k))
			if not has_seen("cat") and not "cat" in opts:
				opts = ["cat"]   # wave 2: the first cat visit is guaranteed, even in the starter room
			if opts.is_empty():
				_wait = 20.0
				return
			arrive(opts[_next % opts.size()])
			_next += 1
		"in":
			_t += delta
			var u := clampf(_t / WALK_TIME, 0.0, 1.0)
			pos = _from.lerp(_to, u)
			if u >= 1.0:
				pos = _to
				phase = "stay"
				_t = 0.0
				var first := mark_seen(kind)
				if on_seen.is_valid():
					on_seen.call(kind, HomeClock.date_string())
				if on_arrived.is_valid():
					on_arrived.call(kind, first)
		"stay":
			_t += delta
			_pet_t = maxf(0.0, _pet_t - delta)
			_hop = maxf(0.0, _hop - delta)
			if kind == "rabbit" and _hop <= 0.0 and rng.randf() < delta * 0.5:
				_hop = 0.4
				_face = -_face if rng.randf() < 0.4 else _face
				var home := spot("rabbit")
				var nx := clampf(pos.x + _face * 12.0, home.x - 36.0, home.x + 36.0)
				pos = Vector2(nx, home.y - (nx - home.x) * 0.5)
			if _t >= _stay or (not allowed(kind) and not (INSIDE and weather_ok())):
				leave()
		"out":
			_t += delta
			var u := clampf(_t / WALK_TIME, 0.0, 1.0)
			pos = _from.lerp(_to, u)
			if u >= 1.0:
				phase = "idle"
				kind = ""
				visible = false
				var gap: Vector2 = EAGER_GAP if eager else GAP
				_wait = rng.randf_range(gap.x, gap.y)
	queue_redraw()

func walking() -> bool:
	return phase == "in" or phase == "out"

## Review r2: tap to pet. True when a viewport point is on the guest that is staying.
func hits(viewport_pos: Vector2) -> bool:
	if phase != "stay" or kind == "" or not visible:
		return false
	var at: Vector2 = get_global_transform_with_canvas() * (pos + Vector2(0, -10.0 * SCALE))
	var k: float = get_global_transform_with_canvas().get_scale().x
	return at.distance_to(viewport_pos) <= 30.0 * SCALE * k + ScreenLayout.dp(8.0)

var pets := 0
var _pet_t := 0.0

## A little happy bounce when petted (and it stays a bit longer).
func pet() -> bool:
	if phase != "stay":
		return false
	pets += 1
	_pet_t = 0.35
	_stay += 6.0
	queue_redraw()
	return true

func head_point() -> Vector2:
	return get_global_transform_with_canvas() * (pos + Vector2(0, -24.0 * SCALE))

# ---------------------------------------------------------------- remembered on device

## Review r2: the engine no longer writes guests.json. `seen` lives in memory, seeded from Kotlin
## (life.guests via HomeLife) and mirrored with LOCAL_SET; an old file is read once, pushed by
## HomeLife and then deleted (drop_legacy()).
func _load_seen() -> void:
	seen = {}
	if not FileAccess.file_exists(seen_path):
		return
	var d = JSON.parse_string(FileAccess.get_file_as_string(seen_path))
	if typeof(d) == TYPE_DICTIONARY:
		for k in ALBUM_KINDS:
			if d.has(k):
				seen[k] = str(d[k])

func has_legacy() -> bool:
	return FileAccess.file_exists(seen_path)

func drop_legacy() -> void:
	if FileAccess.file_exists(seen_path):
		DirAccess.remove_absolute(ProjectSettings.globalize_path(seen_path))

## Seen dates from Kotlin (host is authoritative for the album row).
func take_host(host: Dictionary) -> void:
	for k in host:
		if str(k) in ALBUM_KINDS and not seen.has(k):
			seen[k] = str(host[k])

func reload_seen() -> void:
	_load_seen()

func has_seen(k: String) -> bool:
	return seen.has(k)

## Returns true the first time this guest is ever seen on this device.
func mark_seen(k: String) -> bool:
	if seen.has(k):
		return false
	_mark_seen(k)
	return true

func _mark_seen(k: String) -> void:
	if seen.has(k):
		return
	seen[k] = HomeClock.date_string()
	save_seen()

func save_seen() -> void:
	pass   # review r2: memory only; Kotlin keeps the record (on_seen -> LOCAL_SET guests)

# ---------------------------------------------------------------- drawing

func _draw() -> void:
	if phase == "idle" or kind == "":
		return
	draw_set_transform(pos + Vector2(0, 2), 0.0, Vector2(1.0, 0.32))
	draw_circle(Vector2.ZERO, 14.0 * SCALE, Color(0, 0, 0, 0.16))
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	if kind == "cat":
		_draw_cat()
	else:
		_draw_rabbit()
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)

func _oval(c: Vector2, r: Vector2, col: Color, rot := 0.0) -> void:
	var pts := PackedVector2Array()
	for i in 20:
		var a := TAU * float(i) / 20.0
		pts.append(c + Vector2(cos(a) * r.x, sin(a) * r.y).rotated(rot))
	draw_colored_polygon(pts, col)

func _draw_cat() -> void:
	var step_b := sin(_anim * 10.0) * 1.5 if walking() else 0.0
	draw_set_transform(pos, 0.0, Vector2(_face, 1.0) * SCALE)
	if phase == "stay":
		# curled up napping: body loaf, tail wrapped, slow breathing, ear twitch now and then
		var br := 1.0 + sin(_anim * 1.6) * 0.03
		var tail := sin(_anim * 0.9) * 0.25
		draw_set_transform(pos, 0.0, Vector2(_face * br, br) * SCALE)
		_oval(Vector2(0, -8), Vector2(14, 8), CAT_FUR)
		_oval(Vector2(-3, -10), Vector2(3, 6), CAT_STRIPE, 0.2)
		_oval(Vector2(4, -10), Vector2(3, 6), CAT_STRIPE, 0.2)
		_oval(Vector2(-2, -2), Vector2(13, 3), CAT_FUR.darkened(0.08), tail)
		_oval(Vector2(11, -10), Vector2(7, 6), CAT_FUR)
		var tw := -2.0 if fmod(_anim, 6.0) < 0.25 else 0.0
		draw_colored_polygon(PackedVector2Array([Vector2(7, -14), Vector2(8, -20 + tw), Vector2(11, -15)]), CAT_FUR)
		draw_colored_polygon(PackedVector2Array([Vector2(12, -15), Vector2(15, -20), Vector2(16, -13)]), CAT_FUR)
		draw_line(Vector2(10, -10), Vector2(12, -9.4), INK, 1.0)
		draw_line(Vector2(14, -10), Vector2(16, -9.4), INK, 1.0)
		draw_circle(Vector2(14, -7.5), 0.9, PINK)
		if night_nap:
			# review r3: a sleepy "z z" drifting up at night (code-drawn)
			var f := ThemeDB.fallback_font
			for i in 2:
				var u := fmod(_anim * 0.4 + float(i) * 0.5, 1.0)
				draw_string(f, Vector2(16 + u * 8.0, -22 - u * 14.0), "z", HORIZONTAL_ALIGNMENT_LEFT, -1, 8 + i * 2, Color(0.45, 0.4, 0.7, 1.0 - u))
		return
	# walking: body, head, legs, raised tail
	_oval(Vector2(0, -12), Vector2(12, 6.5), CAT_FUR)
	for lx in [-8.0, -4.0, 5.0, 9.0]:
		var o: float = step_b if int(lx) % 2 == 0 else -step_b
		draw_line(Vector2(lx, -8), Vector2(lx + o, 0), CAT_FUR.darkened(0.1), 2.6)
	draw_line(Vector2(-11, -13), Vector2(-16, -24), CAT_FUR.darkened(0.05), 3.0)
	_oval(Vector2(-3, -13), Vector2(2.5, 5), CAT_STRIPE, 0.2)
	_oval(Vector2(13, -17), Vector2(6.5, 5.5), CAT_FUR)
	draw_colored_polygon(PackedVector2Array([Vector2(9, -21), Vector2(10, -27), Vector2(13, -22)]), CAT_FUR)
	draw_colored_polygon(PackedVector2Array([Vector2(14, -22), Vector2(17, -27), Vector2(18, -20)]), CAT_FUR)
	draw_circle(Vector2(16, -17), 1.1, INK)
	draw_circle(Vector2(19, -15), 0.9, PINK)

func _draw_rabbit() -> void:
	var p := pos
	if _hop > 0.0:
		p.y -= sin(_hop / 0.4 * PI) * 7.0
	elif walking():
		p.y -= absf(sin(_anim * 7.0)) * 6.0
	draw_set_transform(p, 0.0, Vector2(_face, 1.0) * SCALE)
	_oval(Vector2(0, -8), Vector2(10, 7.5), RABBIT_FUR)
	draw_circle(Vector2(-10, -8), 3.2, Color.WHITE)
	var nib := sin(_anim * 14.0) * 0.6 if phase == "stay" and _hop <= 0.0 else 0.0
	var hy := -2.0 if phase == "stay" and _hop <= 0.0 else 0.0
	_oval(Vector2(8, -14 - hy), Vector2(6, 5.2), RABBIT_FUR)
	_oval(Vector2(5, -24 - hy), Vector2(2.2, 7), RABBIT_FUR, -0.25)
	_oval(Vector2(9, -24 - hy), Vector2(2.2, 7), RABBIT_FUR, 0.2)
	_oval(Vector2(5, -24 - hy), Vector2(1.0, 5), PINK, -0.25)
	_oval(Vector2(9, -24 - hy), Vector2(1.0, 5), PINK, 0.2)
	draw_circle(Vector2(11, -15 - hy), 1.1, INK)
	draw_circle(Vector2(13.6, -13 - hy + nib), 0.9, PINK)
