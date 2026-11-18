## R1 gift box drawn procedurally (no art file): pink box, butter ribbon, a lid that wiggles while
## Kotlin answers OPEN_GIFT and pops up with a burst of light when the gift is revealed.
class_name GiftBoxArt
extends Control

var reduced_motion := false
var opened := false
var _lid := 0.0        # 0 closed .. 1 fully up
var _wiggle := 0.0
var _t := 0.0
var _burst := 0.0

func set_open(on: bool) -> void:
	opened = on
	if on:
		_burst = 1.0
	if reduced_motion:
		_lid = 1.0 if on else 0.0
		_burst = 0.0
	queue_redraw()

func wiggle() -> void:
	_wiggle = 1.0

func lid_progress() -> float:
	return _lid

func _process(delta: float) -> void:
	_t += delta
	var target := 1.0 if opened else 0.0
	_lid = move_toward(_lid, target, delta * 3.0) if not reduced_motion else target
	_wiggle = maxf(0.0, _wiggle - delta * 0.6) if not opened else 0.0
	_burst = maxf(0.0, _burst - delta * 0.8)
	queue_redraw()

func _draw() -> void:
	var c := Vector2(size.x * 0.5, size.y * 0.66)
	var bob := 0.0 if reduced_motion or opened else sin(_t * 2.2) * 3.0
	var rot := 0.0 if reduced_motion else sin(_t * 28.0) * 0.06 * _wiggle
	var ol := HudIcon.OUTLINE
	if opened:
		var glow := 0.35 + 0.65 * _burst
		for i in 8:
			var a := -PI / 2.0 + (i - 3.5) * 0.28
			draw_line(c + Vector2(0, -30), c + Vector2(0, -30) + Vector2(cos(a), sin(a)) * (60 + 30 * _burst), Color(1, 0.86, 0.45, 0.35 * glow), 6.0, true)
		draw_circle(c + Vector2(0, -34), 34.0, Color(1, 0.9, 0.55, 0.28 * glow))
	draw_set_transform(c + Vector2(0, bob), rot, Vector2.ONE)
	# body
	var bw := 120.0
	var bh := 78.0
	var body := Rect2(-bw * 0.5, -bh * 0.5 + 10, bw, bh)
	draw_rect(body, HudIcon.PINK)
	draw_rect(Rect2(-9, body.position.y, 18, bh), HudIcon.BUTTER)
	draw_rect(body, ol, false, 3.0)
	draw_line(Vector2(-9, body.position.y), Vector2(-9, body.end.y), ol, 1.6, true)
	draw_line(Vector2(9, body.position.y), Vector2(9, body.end.y), ol, 1.6, true)
	draw_line(Vector2(-bw * 0.5 + 10, body.position.y + 12), Vector2(-bw * 0.5 + 10, body.end.y - 10), Color(1, 1, 1, 0.5), 3.0, true)
	# lid
	var up := -46.0 * _lid
	var tilt := -0.35 * _lid
	draw_set_transform(c + Vector2(0, bob) + Vector2(18 * _lid, up), rot + tilt, Vector2.ONE)
	var lid := Rect2(-bw * 0.5 - 8, -bh * 0.5 - 12, bw + 16, 26)
	draw_rect(lid, Color(1.0, 0.8, 0.84))
	draw_rect(Rect2(-10, lid.position.y, 20, lid.size.y), HudIcon.BUTTER)
	draw_rect(lid, ol, false, 3.0)
	var knot := Vector2(0, lid.position.y)
	draw_colored_polygon(PackedVector2Array([knot, knot + Vector2(-30, -22), knot + Vector2(-26, 2)]), HudIcon.BUTTER)
	draw_polyline(PackedVector2Array([knot, knot + Vector2(-30, -22), knot + Vector2(-26, 2), knot]), ol, 2.2, true)
	draw_colored_polygon(PackedVector2Array([knot, knot + Vector2(30, -22), knot + Vector2(26, 2)]), HudIcon.BUTTER)
	draw_polyline(PackedVector2Array([knot, knot + Vector2(30, -22), knot + Vector2(26, 2), knot]), ol, 2.2, true)
	draw_circle(knot, 6.0, HudIcon.GOLD)
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	if opened and _lid > 0.6:
		for i in 3:
			var p := c + Vector2(-24 + i * 24, -36 - 6 * sin(_t * 3.0 + i))
			draw_circle(p, 9.0, HudIcon.GOLD)
			draw_arc(p, 9.0, 0, TAU, 16, ol, 1.6, true)
