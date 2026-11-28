## Emotion bubbles above Asa's head (A2, no new Asa art): procedural icons drawn in screen space
## and scaled with the camera zoom. Kinds: zzz, note, heart, sweat, sparkle, wish ("!"), think ("?").
## A looping "ambient" emote follows Asa's state (sleep -> zzz, work -> sweat, read -> sparkle,
## sit -> note); a one-shot `pop(kind)` overrides it for ~1.6 s (tap -> heart, new item -> sparkle).
## Reduced motion: icons still show (they carry meaning) but do not bob or float.
class_name AsaEmote
extends CanvasLayer

const KINDS := ["zzz", "note", "heart", "sweat", "sparkle", "wish", "think", "gift", "tea", "book"]
const POP_TIME := 1.6
const AMBIENT_ON := 2.2     # seconds visible
const AMBIENT_OFF := 4.5    # seconds hidden between ambient emotes (zzz loops without gaps)
const INK := Color(0.36, 0.24, 0.40, 1.0)

var asa: AsaCharacter = null
var speech: AsaSpeech = null   # when a bubble is showing, the emote sits at its top-right corner
var reduced_motion := false
var ambient := ""           # current state-driven emote ("" = none)
var current := ""           # what is drawn right now
var _pop := ""
var _pop_t := 0.0
var _amb_t := 0.0
var _t := 0.0
var canvas: Node2D

func _ready() -> void:
	layer = 13
	canvas = Node2D.new()
	canvas.name = "EmoteCanvas"
	add_child(canvas)
	canvas.draw.connect(_draw_emote)

## Emote for Asa's state: sleep / work / read / sit; wish when a wish is open and she idles.
static func ambient_for(state: String, wish_open := false) -> String:
	match state:
		"sleep":
			return "zzz"
		"work":
			# review round O UX P3: a happy working bubble, not the blue sweat drop (project_work shot)
			return "sparkle"
		"read":
			return "sparkle"
		"sit":
			return "note"
	return "wish" if wish_open else ""

func set_ambient(kind: String) -> void:
	if kind == ambient:
		return
	ambient = kind
	_amb_t = 0.0

func pop(kind: String) -> void:
	if not kind in KINDS:
		return
	_pop = kind
	_pop_t = POP_TIME

func clear() -> void:
	_pop = ""
	_pop_t = 0.0
	ambient = ""
	current = ""
	canvas.queue_redraw()

func is_showing() -> bool:
	return current != ""

func tick(delta: float) -> void:
	_t += delta
	if _pop_t > 0.0:
		_pop_t -= delta
		if _pop_t <= 0.0:
			_pop = ""
	_amb_t += delta
	var amb_vis := false
	if ambient != "":
		if ambient == "zzz":
			amb_vis = true
		else:
			var cycle := AMBIENT_ON + AMBIENT_OFF
			amb_vis = fmod(_amb_t, cycle) < AMBIENT_ON
	current = _pop if _pop != "" else (ambient if amb_vis else "")
	canvas.queue_redraw()

func _process(delta: float) -> void:
	tick(delta)

func anchor_screen() -> Vector2:
	if asa == null or not is_instance_valid(asa):
		return Vector2(-1000, -1000)
	var xf := asa.get_global_transform_with_canvas()
	return xf * asa.head_point()

func zoom() -> float:
	if asa == null or not is_instance_valid(asa):
		return 1.0
	return clampf(asa.get_global_transform_with_canvas().get_scale().x, 0.25, 3.0)

## Round H UX 1: f() -> [Rect2] rects the badge stays out of (toast, panels, guest bubbles).
var avoid: Callable
var side := "right"     # tests: right | left | right_low | left_low | above | bubble_right | bubble_left | bubble_above

static func _box(base: Vector2, z: float) -> Rect2:
	return Rect2(base + Vector2(-20.0, -46.0) * z, Vector2(40.0, 50.0) * z)

## Where the emote badge is drawn (screen): beside the head, or at the bubble's corner. Round H
## UX 1: the first spot clear of the bubble, the toast and open panels wins.
var subject: Callable   # review round N UX: Asa's body box on screen (the badge keeps off it)
func base_pos() -> Vector2:
	var z := zoom() * 1.15
	var bob := 0.0 if reduced_motion else sin(_t * 3.2) * 3.0
	var head := anchor_screen()
	var cands: Array = []
	var bub := Rect2()
	# round L UX P3 1: anchored to Asa: beside her head first (level, then by her cheek), the
	# bubble's corners only when her head is boxed in, then above
	# review round N UX: beside her BODY box (main.focus_rects()[0]), never on it
	var sr: Rect2 = subject.call() if subject.is_valid() else Rect2()
	var hx := 20.0 * z + 4.0 + absf(3.0 * z)   # half the badge box (+ its check margin)
	var rx := maxf(head.x + 26.0 * z, sr.end.x + hx) if sr.has_area() else head.x + 26.0 * z
	var lx := minf(head.x - 26.0 * z, sr.position.x - hx) if sr.has_area() else head.x - 26.0 * z
	cands.append(["right", Vector2(rx, head.y - 18.0 * z)])
	cands.append(["left", Vector2(lx, head.y - 18.0 * z)])
	cands.append(["right_low", Vector2(rx + 8.0 * z, head.y + 8.0 * z)])
	cands.append(["left_low", Vector2(lx - 8.0 * z, head.y + 8.0 * z)])
	if speech != null and speech.is_showing():
		bub = speech.panel.get_global_rect()
		# review round S UX P2 3: anchored to the bubble's corner (it overlaps the corner padding by ~5 px, tail toward
		# her head), never floating a badge-width away from it
		cands.append(["bubble_right", Vector2(bub.end.x + 12.0 * z, bub.position.y + 30.0 * z)])
		cands.append(["bubble_left", Vector2(bub.position.x - 12.0 * z, bub.position.y + 30.0 * z)])
		cands.append(["bubble_above", Vector2(bub.end.x - 24.0 * z, bub.position.y - 14.0 * z)])
	cands.append(["above", Vector2(head.x, minf(head.y - 58.0 * z, sr.position.y - 8.0 - absf(3.0 * z)) if sr.has_area() else head.y - 58.0 * z)])
	var occ: Array = (avoid.call() as Array).duplicate() if avoid.is_valid() else []
	if sr.has_area():
		occ.append(sr)
	var bub_keep := Rect2()
	if bub.has_area():
		# review round J item 5: keep a clear gap from the bubble (and its tail) - the bird
		# moment's note badge used to kiss the bubble edge. Round S: the bubble-anchored spots may sit on the
		# bubble's corner padding (text stays clear), every other spot keeps the gap.
		bub_keep = bub.grow(6.0 * z)
	var view := Vector2(1e6, 1e6)
	if canvas != null and canvas.is_inside_tree():
		view = canvas.get_viewport_rect().size
	for c in cands:
		var r := _box(c[1], z).grow(3.0 + absf(3.0 * z))
		var bad: bool = r.position.x < 0 or r.position.y < 0 or r.end.x > view.x or r.end.y > view.y
		for o in occ:
			if bad:
				break
			if o is Rect2 and (o as Rect2).has_area() and r.intersects(o as Rect2):
				bad = true
		if not bad and bub_keep.has_area():
			var anchored: bool = str(c[0]).begins_with("bubble_")
			var bubble_zone: Rect2 = bub.grow(-minf(9.0 * z, minf(bub.size.x, bub.size.y) * 0.3)) if anchored else bub_keep
			if r.intersects(bubble_zone):
				bad = true
		if not bad:
			side = c[0]
			return (c[1] as Vector2) + Vector2(0, bob)
	side = "hidden"   # round H UX 1: no clear spot -> the badge waits instead of covering a panel
	return (cands[0][1] as Vector2) + Vector2(0, bob)

## Round F UX: the badge's screen box (empty when nothing shows), for occupied_rects.
func badge_rect() -> Rect2:
	if current == "" or asa == null or not is_instance_valid(asa) or not asa.is_visible_in_tree():
		return Rect2()
	var b := base_pos()
	return Rect2() if side == "hidden" else _box(b, zoom() * 1.15)

func _draw_emote() -> void:
	if current == "" or asa == null or not is_instance_valid(asa) or not asa.is_visible_in_tree():
		return
	var z := zoom() * 1.15
	var base := base_pos()
	if side == "hidden":
		return
	match current:
		"zzz":
			for i in 3:
				var ph := fmod(_t * 0.6 + i / 3.0, 1.0) if not reduced_motion else (i / 3.0)
				var p := base + Vector2(10.0 * i + ph * 10.0, -ph * 34.0 - i * 4.0) * z
				var a := 1.0 - absf(ph - 0.5) * 1.4
				_zee(p, (7.0 + i * 2.5) * z, Color(INK.r, INK.g, INK.b, clampf(a, 0.15, 1.0)))
		"note":
			_bubble(base, z)
			_note(base + Vector2(0, -22) * z, z, Color(0.55, 0.36, 0.62))
		"heart":
			var s := 1.0 + (0.0 if reduced_motion else 0.12 * sin(_t * 9.0))
			_bubble(base, z)
			_heart(base + Vector2(0, -22) * z, 11.0 * z * s, Color(0.93, 0.42, 0.52))
		"sweat":
			_drop(base + Vector2(-6, -6) * z, z, Color(0.52, 0.74, 0.93))
		"sparkle":
			_bubble(base, z)
			_star(base + Vector2(-4, -24) * z, 9.0 * z, Color(1.0, 0.80, 0.35))
			_star(base + Vector2(9, -16) * z, 5.0 * z, Color(1.0, 0.88, 0.55))
		"wish":
			# wave 1: a clear wish icon (gold star + tiny heart) instead of a bare "!"
			_bubble(base, z, Color(1.0, 0.96, 0.80))
			_star(base + Vector2(-2, -23) * z, 10.0 * z, Color(1.0, 0.78, 0.30))
			_heart(base + Vector2(9, -14) * z, 4.5 * z, Color(0.93, 0.42, 0.52))
		"gift":
			_bubble(base, z, Color(1.0, 0.95, 0.96))
			_gift(base + Vector2(0, -22) * z, z)
		"tea":
			_bubble(base, z)
			_cup(base + Vector2(0, -22) * z, z)
		"book":
			_bubble(base, z)
			_book(base + Vector2(0, -22) * z, z)
		"think":
			_bubble(base, z)
			_question(base + Vector2(0, -22) * z, z)

func _bubble(base: Vector2, z: float, fill := Color(1, 1, 1, 0.97)) -> void:
	var c := base + Vector2(0, -22) * z
	canvas.draw_circle(c, 19.0 * z, Color(INK.r, INK.g, INK.b, 0.55))
	canvas.draw_circle(c, 17.0 * z, fill)
	# tail dots toward Asa's head
	var sx := -1.0 if anchor_screen().x > base.x else 1.0   # round L: the tail points at her head
	canvas.draw_circle(base + Vector2(-12 * sx, 2) * z, 4.0 * z, fill)
	canvas.draw_circle(base + Vector2(-19 * sx, 9) * z, 2.5 * z, fill)

func _zee(p: Vector2, s: float, col: Color) -> void:
	var pts := PackedVector2Array([p + Vector2(-s, -s), p + Vector2(s, -s), p + Vector2(-s, s), p + Vector2(s, s)])
	var out := Color(1, 1, 1, col.a * 0.9)
	canvas.draw_polyline(pts, out, maxf(s * 0.55, 2.0), true)
	canvas.draw_polyline(pts, col, maxf(s * 0.28, 1.2), true)

func _heart(c: Vector2, r: float, col: Color) -> void:
	var pts := PackedVector2Array()
	for i in 28:
		var t := TAU * i / 28.0
		var x := 16.0 * pow(sin(t), 3)
		var y := -(13.0 * cos(t) - 5.0 * cos(2 * t) - 2.0 * cos(3 * t) - cos(4 * t))
		pts.append(c + Vector2(x, y) * (r / 16.0))
	canvas.draw_colored_polygon(pts, col)

func _note(c: Vector2, z: float, col: Color) -> void:
	canvas.draw_circle(c + Vector2(-4, 6) * z, 5.0 * z, col)
	canvas.draw_line(c + Vector2(0.5, 6) * z, c + Vector2(0.5, -10) * z, col, 2.4 * z)
	canvas.draw_line(c + Vector2(0.5, -10) * z, c + Vector2(8, -6) * z, col, 2.4 * z)

func _drop(c: Vector2, z: float, col: Color) -> void:
	# teardrop: round bottom, pointed top (convex, so triangulation never fails)
	var pts := PackedVector2Array()
	pts.append(c + Vector2(0, -11) * z)
	for i in 13:
		var a := -PI * 0.15 + PI * 1.3 * i / 12.0
		pts.append(c + Vector2(cos(a) * 6.0, sin(a) * 6.0 + 3.0) * z)
	canvas.draw_colored_polygon(pts, col)
	canvas.draw_circle(c + Vector2(-2, 4) * z, 1.6 * z, Color(1, 1, 1, 0.8))

func _star(c: Vector2, r: float, col: Color) -> void:
	var pts := PackedVector2Array()
	for i in 8:
		var a := TAU * i / 8.0 - PI / 2.0
		var rr := r if i % 2 == 0 else r * 0.32
		pts.append(c + Vector2.from_angle(a) * rr)
	canvas.draw_colored_polygon(pts, col)

func _gift(c: Vector2, z: float) -> void:
	var r := Rect2(c + Vector2(-9, -6) * z, Vector2(18, 14) * z)
	canvas.draw_rect(r, Color(0.98, 0.72, 0.78))
	canvas.draw_rect(Rect2(c + Vector2(-10, -9) * z, Vector2(20, 5) * z), Color(0.93, 0.52, 0.62))
	canvas.draw_line(c + Vector2(0, -9) * z, c + Vector2(0, 8) * z, Color(1.0, 0.86, 0.45), 3.0 * z)
	canvas.draw_circle(c + Vector2(-3, -11) * z, 3.0 * z, Color(1.0, 0.86, 0.45))
	canvas.draw_circle(c + Vector2(3, -11) * z, 3.0 * z, Color(1.0, 0.86, 0.45))

func _cup(c: Vector2, z: float) -> void:
	canvas.draw_rect(Rect2(c + Vector2(-8, -4) * z, Vector2(14, 11) * z), Color(0.72, 0.9, 0.8))
	canvas.draw_arc(c + Vector2(7, 1) * z, 3.5 * z, -PI * 0.5, PI * 0.5, 8, Color(0.36, 0.24, 0.40), 2.0 * z)
	canvas.draw_line(c + Vector2(-3, -7) * z, c + Vector2(-1, -12) * z, Color(0.7, 0.7, 0.75, 0.8), 1.6 * z)

func _book(c: Vector2, z: float) -> void:
	canvas.draw_colored_polygon(PackedVector2Array([c + Vector2(-10, -6) * z, c + Vector2(0, -3) * z, c + Vector2(0, 8) * z, c + Vector2(-10, 5) * z]), Color(0.8, 0.72, 0.94))
	canvas.draw_colored_polygon(PackedVector2Array([c + Vector2(0, -3) * z, c + Vector2(10, -6) * z, c + Vector2(10, 5) * z, c + Vector2(0, 8) * z]), Color(0.86, 0.8, 0.98))

func _bang(c: Vector2, z: float, col: Color) -> void:
	canvas.draw_line(c + Vector2(0, -10) * z, c + Vector2(0, 3) * z, col, 4.0 * z)
	canvas.draw_circle(c + Vector2(0, 9) * z, 2.4 * z, col)

func _question(c: Vector2, z: float) -> void:
	var col := Color(0.55, 0.42, 0.62)
	canvas.draw_arc(c + Vector2(0, -4) * z, 6.0 * z, PI, TAU + PI * 0.5, 12, col, 3.0 * z)
	canvas.draw_line(c + Vector2(0, 2) * z, c + Vector2(0, 5) * z, col, 3.0 * z)
	canvas.draw_circle(c + Vector2(0, 10) * z, 2.0 * z, col)
