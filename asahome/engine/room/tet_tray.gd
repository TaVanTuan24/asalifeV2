class_name TetTray
extends Node2D
## Review round J: the mâm ngũ quả on the floor during the Tết chain. One fruit goes on per day
## (a tap, Kotlin keeps the day); code-drawn in a painted style (soft gradient body, a darker rim,
## a highlight, a leaf) until the Asset art comes. The newest fruit pops in with a few sparkles.

const ORDER := ["buoi", "chuoi", "quyt", "hong", "thanh_long", "dua_hau", "nho"]
## Where each fruit sits, relative to the tray centre (iso floor, y squashed).
const SPOTS := {"buoi": Vector2(0, -16), "chuoi": Vector2(0, -6), "quyt": Vector2(-15, -9), "hong": Vector2(15, -9),
	"thanh_long": Vector2(-7, -24), "dua_hau": Vector2(30, 2), "nho": Vector2(8, -25)}
var fruits: Array = []         # fruit ids on the tray, in order
var reduced_motion := false
var waiting := false           # today's fruit can still go on (a soft glow ring)
var _pop_t := -1.0
var _t := 0.0
var pops := 0                  # tests

func set_fruits(ids: Array) -> void:
	fruits = ids.duplicate()
	queue_redraw()

func add_next() -> String:
	if fruits.size() >= ORDER.size():
		return ""
	var id: String = ORDER[fruits.size()]
	fruits.append(id)
	_pop_t = 0.0
	pops += 1
	queue_redraw()
	return id

## Tap box in node space.
static func tap_rect() -> Rect2:
	return Rect2(Vector2(-40, -44), Vector2(84, 56))

func _process(delta: float) -> void:
	_t += delta
	if _pop_t >= 0.0:
		_pop_t += delta
		if _pop_t > 0.9:
			_pop_t = -1.0
	if waiting or _pop_t >= 0.0:
		queue_redraw()

## Review round K UX 4: the tray and its fruit on screen (cards keep clear of it).
func screen_rect() -> Rect2:
	var xf := get_global_transform_with_canvas()
	var a: Vector2 = xf * Vector2(-42, -40)
	var b: Vector2 = xf * Vector2(42, 16)
	return Rect2(a, b - a).abs()

## Review round M UX 12: a softer, painted look: gradient bodies (no dark outline rims), a soft
## contact shadow under each fruit, a gradient lacquer tray with a warm sheen.
var gradient_steps := 0        # tests: soft gradient layers drawn
var rim_strokes := 0           # tests: hard outline strokes drawn (none now)
const STEPS := 6

func _draw() -> void:
	gradient_steps = 0
	rim_strokes = 0
	# soft floor shadow (two blurred layers)
	_ellipse(Vector2(0, 5), Vector2(38, 14), Color(0.2, 0.1, 0.1, 0.10))
	_ellipse(Vector2(0, 4), Vector2(32, 11), Color(0.2, 0.1, 0.1, 0.14))
	if waiting and not reduced_motion:
		var a := 0.22 + 0.16 * sin(_t * 3.0)
		_ellipse(Vector2(0, 0), Vector2(42, 16), Color(1.0, 0.85, 0.4, a * 0.5))
		_ellipse(Vector2(0, 0), Vector2(38, 14), Color(1.0, 0.85, 0.4, a * 0.6))
	# the tray: a warm gold lip fading into red lacquer, lighter toward the top-left sheen
	_soft_ellipse(Vector2(0, 0), Vector2(30, 11), Color(0.74, 0.5, 0.2), Color(0.92, 0.72, 0.36))
	_soft_ellipse(Vector2(0, -2), Vector2(27, 9.5), Color(0.62, 0.13, 0.12), Color(0.86, 0.3, 0.24))
	_ellipse(Vector2(-6, -5), Vector2(13, 3.2), Color(1.0, 0.7, 0.6, 0.22))
	for i in fruits.size():
		var id := str(fruits[i])
		var s := 1.0
		if i == fruits.size() - 1 and _pop_t >= 0.0 and not reduced_motion:
			s = 1.0 + 0.35 * sin(minf(_pop_t / 0.35, 1.0) * PI) * (1.0 - clampf(_pop_t - 0.35, 0.0, 1.0))
		var at: Vector2 = SPOTS.get(id, Vector2.ZERO)
		_ellipse(at + Vector2(1.5, 3.0), Vector2(9.0, 3.0) * s, Color(0.25, 0.05, 0.05, 0.16))   # contact shadow
		_fruit(id, at, s)
	if _pop_t >= 0.0 and not reduced_motion and not fruits.is_empty():
		var c: Vector2 = SPOTS.get(str(fruits[-1]), Vector2.ZERO)
		for k in 5:
			var ang := k * TAU / 5.0 + _pop_t * 2.0
			var p := c + Vector2(cos(ang), sin(ang) * 0.6) * (10.0 + _pop_t * 22.0)
			_sparkle(p, 3.5 * (1.0 - _pop_t), Color(1.0, 0.9, 0.5, 1.0 - _pop_t))

func _ellipse(c: Vector2, r: Vector2, col: Color) -> void:
	var pts := PackedVector2Array()
	for k in 28:
		var a := k * TAU / 28.0
		pts.append(c + Vector2(cos(a) * r.x, sin(a) * r.y))
	draw_colored_polygon(pts, col)

## Concentric layers from the shaded edge to a lit centre nudged up-left: a gradient, no outline.
func _soft_ellipse(c: Vector2, r: Vector2, edge: Color, lit: Color) -> void:
	for k in STEPS:
		var u := float(k) / float(STEPS - 1)
		var rr := r * lerpf(1.0, 0.35, u)
		var off := Vector2(-r.x, -r.y) * 0.18 * u
		_ellipse(c + off, rr, edge.lerp(lit, u))
		gradient_steps += 1

## A painted ball: gradient body (shaded edge -> lit centre) and a soft highlight.
func _ball(c: Vector2, r: float, base: Color) -> void:
	_soft_ellipse(c, Vector2(r, r), base.darkened(0.14), base.lightened(0.2))
	draw_circle(c + Vector2(-r * 0.36, -r * 0.4), r * 0.3, Color(1, 1, 1, 0.22))
	draw_circle(c + Vector2(-r * 0.4, -r * 0.44), r * 0.16, Color(1, 1, 1, 0.32))

func _leaf(p: Vector2, ang: float, col := Color(0.3, 0.55, 0.22)) -> void:
	var d := Vector2(cos(ang), sin(ang))
	var n := Vector2(-d.y, d.x)
	draw_polygon(PackedVector2Array([p, p + d * 4.0 + n * 2.2, p + d * 7.0, p + d * 4.0 - n * 2.2]),
		PackedColorArray([col.darkened(0.1), col.lightened(0.15), col.lightened(0.05), col]))

func _fruit(id: String, at: Vector2, s: float) -> void:
	draw_set_transform(at, 0.0, Vector2(s, s))
	match id:
		"buoi":
			_ball(Vector2(0, -2), 9.0, Color(0.62, 0.78, 0.3))
			_leaf(Vector2(0, -11), -1.2)
		"chuoi":
			for k in 4:
				var x := -14.0 + k * 9.0
				# a soft gradient band (shade -> light), no dark stroke round it
				draw_arc(Vector2(x, -8), 8.0, 0.6, 2.4, 12, Color(0.55, 0.68, 0.24, 0.85), 4.4)
				draw_arc(Vector2(x, -8.6), 8.0, 0.75, 2.25, 12, Color(0.72, 0.82, 0.38, 0.9), 2.4)
				draw_arc(Vector2(x, -9.0), 8.0, 0.95, 2.05, 10, Color(0.86, 0.92, 0.55, 0.5), 1.0)
				gradient_steps += 3
		"quyt":
			_ball(Vector2(0, 0), 5.0, Color(0.96, 0.6, 0.12))
			_ball(Vector2(5, 2), 4.6, Color(0.95, 0.56, 0.1))
			_leaf(Vector2(0, -5), -0.8)
		"hong":
			_ball(Vector2(0, 0), 5.2, Color(0.9, 0.32, 0.12))
			_ball(Vector2(-5, 2), 4.8, Color(0.88, 0.3, 0.1))
			_leaf(Vector2(-1.5, -5.5), -0.3, Color(0.4, 0.48, 0.2))
		"thanh_long":
			_ball(Vector2(0, 0), 6.0, Color(0.88, 0.2, 0.45))
			for k in 4:
				_leaf(Vector2(-4 + k * 3, -3 + (k % 2) * 4), -1.0 + k * 0.6, Color(0.45, 0.68, 0.28))
		"dua_hau":
			_ball(Vector2(0, -4), 9.5, Color(0.2, 0.48, 0.22))
			for k in 3:
				draw_arc(Vector2(0, -4), 6.0 - k * 2.4, -1.2, 1.2, 10, Color(0.12, 0.32, 0.14, 0.35), 1.4)   # soft stripes
		"nho":
			for k in 6:
				var p := Vector2((k % 3) * 3.4 - 3.4, floor(k / 3.0) * 3.2 + (k % 2) * 0.6)
				_ball(p, 2.2, Color(0.5, 0.72, 0.3))
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)

func _sparkle(p: Vector2, r: float, col: Color) -> void:
	if r <= 0.2:
		return
	draw_colored_polygon(PackedVector2Array([p + Vector2(0, -r * 2), p + Vector2(r * 0.5, 0), p + Vector2(0, r * 2), p + Vector2(-r * 0.5, 0)]), col)
	draw_colored_polygon(PackedVector2Array([p + Vector2(-r * 2, 0), p + Vector2(0, r * 0.5), p + Vector2(r * 2, 0), p + Vector2(0, -r * 0.5)]), col)
