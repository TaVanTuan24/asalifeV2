## Review round R GAME P2 7: the herbs side project shows its own prop: a small terracotta pot with basil
## sprouts (and a seed packet leaning on it) on the floor beside the plant while Asa sows, so the strip's
## "Trồng rau thơm" has something to look at. Code-drawn placeholder (no art touched); it grows a sprout
## per session of the day and eases in / out (no pop).
class_name SidePot
extends Node2D

var sprouts := 1          # 1..3
const POT := Color(0.78, 0.45, 0.32)
const POT_RIM := Color(0.62, 0.34, 0.24)
const SOIL := Color(0.32, 0.22, 0.18)
const LEAF := Color(0.45, 0.72, 0.4)
const LEAF_DARK := Color(0.3, 0.55, 0.33)
const PACKET := Color(1.0, 0.93, 0.78)
const INK := Color(0.3, 0.2, 0.22)
const SCALE := 2.0
var _want := false
var _fade_tw: Tween = null

func _ready() -> void:
	modulate.a = 0.0
	visible = false

func is_wanted() -> bool:
	return _want

## Show / hide with a short fade (reduced motion: at once).
func want(on: bool, reduced := false) -> void:
	if on == _want:
		return
	_want = on
	if _fade_tw != null and _fade_tw.is_valid():
		_fade_tw.kill()
	if on:
		visible = true
	if reduced or not is_inside_tree():
		modulate.a = 1.0 if on else 0.0
		visible = on
		return
	_fade_tw = create_tween()
	_fade_tw.tween_property(self, "modulate:a", 1.0 if on else 0.0, 0.25)
	if not on:
		_fade_tw.finished.connect(func(): if not _want: visible = false)

func _draw() -> void:
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE * SCALE)
	draw_set_transform(Vector2(0, 1), 0.0, Vector2(SCALE, SCALE * 0.4))
	draw_circle(Vector2(0, 1), 7.5, Color(0.2, 0.12, 0.16, 0.22))   # shadow on the floor
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE * SCALE)
	# the pot: a trapezoid with a rim and the soil
	draw_colored_polygon(PackedVector2Array([Vector2(-5, -8), Vector2(5, -8), Vector2(3.6, 0), Vector2(-3.6, 0)]), POT)
	draw_rect(Rect2(-5.6, -9.6, 11.2, 2.6), POT_RIM)
	draw_rect(Rect2(-4.6, -9.2, 9.2, 1.2), SOIL)
	# sprouts
	for i in clampi(sprouts, 1, 3):
		var x := (float(i) - float(clampi(sprouts, 1, 3) - 1) * 0.5) * 3.6
		draw_line(Vector2(x, -9.2), Vector2(x, -13.0 - float(i % 2) * 1.6), LEAF_DARK, 0.9)
		draw_colored_polygon(PackedVector2Array([Vector2(x, -13.0 - float(i % 2) * 1.6), Vector2(x - 2.6, -14.6 - float(i % 2) * 1.6), Vector2(x - 0.4, -11.6 - float(i % 2) * 1.6)]), LEAF)
		draw_colored_polygon(PackedVector2Array([Vector2(x, -13.0 - float(i % 2) * 1.6), Vector2(x + 2.6, -14.6 - float(i % 2) * 1.6), Vector2(x + 0.4, -11.6 - float(i % 2) * 1.6)]), LEAF)
	# a seed packet leaning on the pot
	draw_colored_polygon(PackedVector2Array([Vector2(6.2, -1), Vector2(10.2, -1.6), Vector2(9.6, -7.6), Vector2(5.6, -7.0)]), PACKET)
	draw_line(Vector2(6.2, -1), Vector2(10.2, -1.6), INK, 0.5)
	draw_line(Vector2(9.6, -7.6), Vector2(5.6, -7.0), INK, 0.5)
	draw_circle(Vector2(7.9, -4.4), 1.2, LEAF)
