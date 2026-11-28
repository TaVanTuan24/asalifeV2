## Phase 2 C5: a small visitor in the garden (procedural, no Asa art, no art files).
## A little bird flies in from the sky, lands on the front-right grass, hops and pecks
## for a while, then flies off. Day and dusk only, never at night or in the rain. Review r4:
## with reduced motion it still visits, shown perched and still (no flight, no hops). Asa may notice it once per visit (speech line only).
## Purely decorative: no coins, no ledger, nothing sent to Kotlin.
class_name RoomVisitor
extends Node2D

const FIRST_DELAY := Vector2(25.0, 45.0)   # seconds after the room opens
const GAP := Vector2(180.0, 300.0)         # between visits
const STAY := Vector2(18.0, 28.0)
const FLY_TIME := 2.4
const SCALE := 1.5
const BODY := Color(0.42, 0.62, 0.86)
const BELLY := Color(1.0, 0.93, 0.82)
const WING := Color(0.32, 0.5, 0.76)
const BEAK := Color(1.0, 0.72, 0.3)
const INK := Color(0.2, 0.16, 0.2)

var room                    # AsaRoom
var garden                  # RoomGarden (optional: weather)
var ambient                 # RoomAmbient (optional: follows its lighting)
var lighting := "DAY"
var reduced_motion := false
var on_landed: Callable     # main asks Asa to notice it (optional)

var phase := "idle"         # idle | in | stay | out
var visits := 0
var _wait := 0.0
var _t := 0.0               # time in phase
var _anim := 0.0
var _hop := 0.0
var _peck := 0.0
var _face := 1.0            # 1 = facing right
var pos := Vector2.ZERO
var _from := Vector2.ZERO
var _to := Vector2.ZERO
var _stay := 20.0
var rng := RandomNumberGenerator.new()
var drained_on_exit := 0     # review round J T5
var gs: GuestSheets           # round E: the approved bird strips (code-drawn bird when missing)
var facing := "S"
var sheets_path := GuestSheets.PATH
var lazy_sheets := true

func _ready() -> void:
	z_index = AsaRoom.Z_ENTITIES + 5
	z_as_relative = true
	# review round N tech P1 1: ASAHOME_SEED (tests / captures) makes the guests deterministic
	var seed_s := OS.get_environment("ASAHOME_SEED")
	if seed_s.is_valid_int():
		rng.seed = hash(seed_s + "|visitor")
	else:
		rng.randomize()
	_wait = rng.randf_range(FIRST_DELAY.x, FIRST_DELAY.y)
	visible = false
	gs = GuestSheets.new().load_from(sheets_path, lazy_sheets)   # round F: lazy, bird only

func allowed() -> bool:
	if room == null:
		return false
	var l := lighting.to_upper()
	if ambient != null:
		l = str(ambient.lighting).to_upper()
	if l != "DAY" and l != "DUSK":
		return false
	if garden != null and garden.has_method("rain_today") and garden.rain_today():
		return false
	return true

## Landing spot: open grass just outside the room's right corner, clear of the dock (room-local).
func landing() -> Vector2:
	var s: Vector2 = Vector2(room.size) if room != null else Vector2(6, 6)
	return Iso.grid_to_local(Vector2(s.x + 0.75, -0.45))

func set_lighting(l: String) -> void:
	lighting = l.to_upper()
	if phase != "idle" and not allowed():
		leave()

func arrive() -> void:
	if room == null:
		return
	_to = landing()
	_from = _to + Vector2(260.0, -320.0)
	pos = _from
	_face = -1.0
	phase = "in"
	_t = 0.0
	_stay = rng.randf_range(STAY.x, STAY.y)
	if gs != null:
		gs.request("bird")
	visits += 1
	visible = true
	if reduced_motion:
		pos = _to
		_t = FLY_TIME

func leave() -> void:
	if phase == "idle" or phase == "out":
		return
	_from = pos
	_to = pos + Vector2(300.0 * _face, -340.0)
	phase = "out"
	_t = 0.0
	if reduced_motion:
		_t = FLY_TIME

func _process(delta: float) -> void:
	if gs != null and (not gs.pending.is_empty() or not gs.deferred.is_empty() or not gs._grave.is_empty()) and gs.poll() > 0:
		queue_redraw()
	step(delta)

func step(delta: float) -> void:
	if not reduced_motion:
		_anim += delta
	match phase:
		"idle":
			if not allowed():
				return
			_wait -= delta
			if _wait <= 0.0:
				arrive()
		"in":
			_t += delta
			var u := clampf(_t / FLY_TIME, 0.0, 1.0)
			pos = _from.lerp(_to, 1.0 - pow(1.0 - u, 2.0)) + Vector2(0, -sin(u * PI) * 30.0)
			if u >= 1.0:
				pos = _to
				phase = "stay"
				_t = 0.0
				if on_landed.is_valid():
					on_landed.call()
		"stay":
			_t += delta
			_hop = maxf(0.0, _hop - delta)
			_peck = maxf(0.0, _peck - delta)
			if not reduced_motion and _hop <= 0.0 and _peck <= 0.0 and rng.randf() < delta * 0.9:
				if rng.randf() < 0.5:
					_peck = 0.5
				else:
					_hop = 0.35
					_face = -_face if rng.randf() < 0.4 else _face
					var home := landing()
					var nx := clampf(pos.x + _face * 10.0, home.x - 30.0, home.x + 30.0)
					pos = Vector2(nx, home.y + (nx - home.x) * 0.5)
			if _t >= _stay or not allowed():
				leave()
		"out":
			_t += delta
			var u := clampf(_t / FLY_TIME, 0.0, 1.0)
			pos = _from.lerp(_to, u * u)
			if u >= 1.0:
				phase = "idle"
				visible = false
				if gs != null:
					gs.release("bird")   # round F: out of the shared budget until the next visit
					# review round R tech P3: no poll() here (it ate one of the 4 grace frames of the texture just
					# released); _process polls while _grave is non-empty, exactly like room_guests
				_wait = rng.randf_range(GAP.x, GAP.y)
	queue_redraw()

func flying() -> bool:
	return phase == "in" or phase == "out"

func _draw() -> void:
	if phase == "idle":
		return
	var p := pos
	if phase == "stay" and _hop > 0.0:
		p.y -= sin(_hop / 0.35 * PI) * 6.0
	var f := _face
	# shadow on the grass
	if phase == "stay":
		draw_set_transform(pos + Vector2(0, 2), 0.0, Vector2(1.0, 0.35))
		draw_circle(Vector2.ZERO, 9.0 * SCALE, Color(0, 0, 0, 0.18))
		draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	if _draw_sheet(p):
		return
	var tilt := 0.35 if _peck > 0.0 else 0.0
	draw_set_transform(p, tilt * f, Vector2(f, 1.0) * SCALE)
	# tail
	draw_colored_polygon(PackedVector2Array([Vector2(-7, -8), Vector2(-17, -12), Vector2(-15, -5)]), WING)
	# legs
	if phase == "stay":
		draw_line(Vector2(-2, -3), Vector2(-3, 1), INK, 1.4)
		draw_line(Vector2(2, -3), Vector2(2, 1), INK, 1.4)
	# body + belly + head
	draw_circle(Vector2(0, -9), 8.0, BODY)
	draw_circle(Vector2(1.5, -7), 5.2, BELLY)
	draw_circle(Vector2(6, -16), 5.4, BODY)
	draw_circle(Vector2(7.6, -17), 1.2, INK)
	draw_colored_polygon(PackedVector2Array([Vector2(10.5, -16.5), Vector2(15, -15), Vector2(10.5, -14)]), BEAK)
	# wing (flaps while flying)
	var flap := sin(_anim * 22.0) * 7.0 if flying() else 0.0
	draw_colored_polygon(PackedVector2Array([Vector2(-5, -11), Vector2(4, -10), Vector2(-3, -4 - flap)]), WING)
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)

## Round E: the bird from its strip. Flying and hopping use the walk strip, perching the idle one;
## facing from the screen direction of travel (W / N = mirrored E / S, GuestSheets.MIRROR_WN).
func bird_facing() -> String:
	if flying():
		var d := _to - _from
		if d.x < 0.0:
			return "S" if d.y > 0.0 else "W"
		return "E" if d.y > 0.0 else "N"
	return "S" if _face < 0.0 else "E"

func _draw_sheet(p: Vector2) -> bool:
	if gs == null or not gs.has_kind("bird"):
		return false
	var a := "walk" if (flying() or _hop > 0.0) else "idle"
	if not gs.has_anim("bird", a):
		a = "idle"
	facing = bird_facing()
	var sel: Dictionary = gs.strip_for("bird", a, facing)
	if sel.is_empty():
		return false
	var st: Dictionary = sel["strip"]
	var fr := 0 if reduced_motion else GuestSheets.frame_at(st, _anim)
	gs.draw(self, st, fr, p, bool(sel["flip"]))
	return true

## Review round J T5: drain this node's in-flight threaded strip loads on leaving the tree.
func _exit_tree() -> void:
	if gs != null:
		drained_on_exit += gs.drain()
