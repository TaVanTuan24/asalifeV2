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

func _draw() -> void:
	# shadow + tray (red lacquer with a gold rim)
	_ellipse(Vector2(0, 4), Vector2(34, 12), Color(0.2, 0.1, 0.1, 0.22))
	if waiting and not reduced_motion:
		var a := 0.25 + 0.2 * sin(_t * 3.0)
		_ellipse(Vector2(0, 0), Vector2(40, 15), Color(1.0, 0.85, 0.4, a))
	_ellipse(Vector2(0, 0), Vector2(30, 11), Color(0.78, 0.55, 0.18))
	_ellipse(Vector2(0, -2), Vector2(28, 10), Color(0.72, 0.16, 0.14))
	_ellipse(Vector2(-4, -4), Vector2(16, 4), Color(0.86, 0.32, 0.28, 0.6))
	for i in fruits.size():
		var id := str(fruits[i])
		var s := 1.0
		if i == fruits.size() - 1 and _pop_t >= 0.0 and not reduced_motion:
			s = 1.0 + 0.35 * sin(minf(_pop_t / 0.35, 1.0) * PI) * (1.0 - clampf(_pop_t - 0.35, 0.0, 1.0))
		_fruit(id, SPOTS.get(id, Vector2.ZERO), s)
	if _pop_t >= 0.0 and not reduced_motion and not fruits.is_empty():
		var c: Vector2 = SPOTS.get(str(fruits[-1]), Vector2.ZERO)
		for k in 5:
			var ang := k * TAU / 5.0 + _pop_t * 2.0
			var p := c + Vector2(cos(ang), sin(ang) * 0.6) * (10.0 + _pop_t * 22.0)
			_sparkle(p, 3.5 * (1.0 - _pop_t), Color(1.0, 0.9, 0.5, 1.0 - _pop_t))

func _ellipse(c: Vector2, r: Vector2, col: Color) -> void:
	var pts := PackedVector2Array()
	for k in 24:
		var a := k * TAU / 24.0
		pts.append(c + Vector2(cos(a) * r.x, sin(a) * r.y))
	draw_colored_polygon(pts, col)

## A painted ball: rim, body, a lighter upper half, a highlight.
func _ball(c: Vector2, r: float, base: Color) -> void:
	draw_circle(c, r + 0.8, base.darkened(0.35))
	draw_circle(c, r, base)
	draw_circle(c + Vector2(-r * 0.15, -r * 0.2), r * 0.72, base.lightened(0.12))
	draw_circle(c + Vector2(-r * 0.38, -r * 0.42), r * 0.26, Color(1, 1, 1, 0.55))

func _leaf(p: Vector2, ang: float, col := Color(0.3, 0.55, 0.22)) -> void:
	var d := Vector2(cos(ang), sin(ang))
	var n := Vector2(-d.y, d.x)
	draw_colored_polygon(PackedVector2Array([p, p + d * 4.0 + n * 2.2, p + d * 7.0, p + d * 4.0 - n * 2.2]), col)

func _fruit(id: String, at: Vector2, s: float) -> void:
	draw_set_transform(at, 0.0, Vector2(s, s))
	match id:
		"buoi":
			_ball(Vector2(0, -2), 9.0, Color(0.62, 0.78, 0.3))
			_leaf(Vector2(0, -11), -1.2)
		"chuoi":
			for k in 4:
				var x := -14.0 + k * 9.0
				draw_arc(Vector2(x, -8), 8.0, 0.6, 2.4, 10, Color(0.42, 0.55, 0.16), 4.2)
				draw_arc(Vector2(x, -8), 8.0, 0.7, 2.3, 10, Color(0.62, 0.74, 0.3), 2.2)
		"quyt":
			_ball(Vector2(0, 0), 5.0, Color(0.96, 0.6, 0.12))
			_ball(Vector2(5, 2), 4.6, Color(0.95, 0.56, 0.1))
			_leaf(Vector2(0, -5), -0.8)
		"hong":
			_ball(Vector2(0, 0), 5.2, Color(0.9, 0.32, 0.12))
			_ball(Vector2(-5, 2), 4.8, Color(0.88, 0.3, 0.1))
			draw_rect(Rect2(Vector2(-2, -6.5), Vector2(4, 2)), Color(0.35, 0.42, 0.18))
		"thanh_long":
			_ball(Vector2(0, 0), 6.0, Color(0.88, 0.2, 0.45))
			for k in 4:
				_leaf(Vector2(-4 + k * 3, -3 + (k % 2) * 4), -1.0 + k * 0.6, Color(0.45, 0.68, 0.28))
		"dua_hau":
			_ball(Vector2(0, -4), 9.5, Color(0.18, 0.45, 0.2))
			for k in 3:
				draw_arc(Vector2(0, -4), 6.0 - k * 2.4, -1.2, 1.2, 8, Color(0.1, 0.3, 0.12), 1.2)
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
