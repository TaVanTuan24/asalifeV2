## G6: small hand-painted-looking icons drawn procedurally (no new art files). Warm cream fills,
## plum outline, a soft highlight stroke, matching the painted furniture palette (style B).
class_name HudIcon
extends Control

const OUTLINE := Color(0.36, 0.24, 0.40)
## Round K addendum 3: the painted guest icons' outline (guest_icons v4: toward (112, 60, 50)).
const PAINT_OUT := Color(112.0 / 255.0, 60.0 / 255.0, 50.0 / 255.0)
## Ids drawn as placeholders in the painted style (no approved icon file yet).
const PAINTED_PLACEHOLDER := []   # round K addendum 4: shrimp + chicken icons painted (guest_icons v5)
const CREAM := Color(1.0, 0.95, 0.88)
const PINK := Color(0.98, 0.72, 0.78)
const MINT := Color(0.70, 0.90, 0.80)
const BUTTER := Color(1.0, 0.86, 0.52)
const GOLD := Color(0.98, 0.76, 0.30)
const LAV := Color(0.80, 0.72, 0.94)
const WOOD := Color(0.86, 0.66, 0.48)
const KINDS := ["home", "bag", "box", "brush", "book", "gift", "star", "jar", "heart", "coin", "dots",
	"leaf", "flower", "pebble", "feather", "photo", "cone", "clover", "album", "lock",
	"gear", "chevron_down", "chevron_up", "camera", "tea", "pot", "teddy", "cushion",   # review r3
	"fish", "carrot", "millet", "bone", "seed", "acorn", "ball", "ornament", "tree", "moon", "lantern",   # round G
	"shrimp", "chicken",   # round K: the cat's plausible treats
	"lettuce", "berry"]    # round L P3 9: the rabbit's greens / fruit, the bird's berries

var kind := "home"
var glow := 0.0        # 0..1, pulsing halo when something is waiting (gift box)
var dim := false
var _t := 0.0

static func make(p_kind: String, px := 40.0) -> HudIcon:
	var i := HudIcon.new()
	i.kind = p_kind
	i.custom_minimum_size = Vector2(px, px)
	i.size = Vector2(px, px)
	i.mouse_filter = Control.MOUSE_FILTER_IGNORE
	return i

func _process(delta: float) -> void:
	if glow > 0.0:
		_t += delta
		queue_redraw()

func _draw() -> void:
	var s := minf(size.x, size.y)
	var o := (size - Vector2(s, s)) * 0.5
	var k := s / 40.0
	draw_set_transform(o, 0.0, Vector2(k, k))
	if glow > 0.0:
		var a := 0.22 + 0.18 * sin(_t * 4.0)
		draw_circle(Vector2(20, 20), 21.0, Color(1.0, 0.86, 0.45, a * glow))
	var w := 2.4
	match kind:
		"home":
			_poly([Vector2(6, 19), Vector2(20, 7), Vector2(34, 19), Vector2(31, 19), Vector2(31, 34), Vector2(9, 34), Vector2(9, 19)], CREAM, w)
			_poly([Vector2(16, 34), Vector2(16, 25), Vector2(24, 25), Vector2(24, 34)], WOOD, w)
			_poly([Vector2(4, 20), Vector2(20, 5), Vector2(36, 20), Vector2(33, 22), Vector2(20, 10), Vector2(7, 22)], PINK, w)
		"bag":
			_poly([Vector2(8, 15), Vector2(32, 15), Vector2(34, 35), Vector2(6, 35)], PINK, w)
			draw_arc(Vector2(20, 15), 7.0, PI, TAU, 14, OUTLINE, w, true)
			draw_line(Vector2(11, 20), Vector2(29, 20), Color(1, 1, 1, 0.55), 2.0, true)
		"box":
			_poly([Vector2(6, 15), Vector2(20, 9), Vector2(34, 15), Vector2(34, 31), Vector2(20, 37), Vector2(6, 31)], WOOD, w)
			_poly([Vector2(6, 15), Vector2(20, 21), Vector2(34, 15), Vector2(20, 9)], Color(0.94, 0.78, 0.6), w)
			draw_line(Vector2(20, 21), Vector2(20, 37), OUTLINE, w, true)
		"brush":
			_poly([Vector2(24, 6), Vector2(33, 15), Vector2(17, 27), Vector2(13, 23)], WOOD, w)
			_poly([Vector2(13, 23), Vector2(17, 27), Vector2(12, 34), Vector2(5, 35), Vector2(6, 28)], MINT, w)
		"book":
			_poly([Vector2(5, 10), Vector2(19, 12), Vector2(19, 34), Vector2(5, 32)], CREAM, w)
			_poly([Vector2(21, 12), Vector2(35, 10), Vector2(35, 32), Vector2(21, 34)], CREAM, w)
			_poly([Vector2(19, 12), Vector2(21, 12), Vector2(21, 34), Vector2(19, 34)], PINK, w)
			for y in [17.0, 22.0, 27.0]:
				draw_line(Vector2(9, y), Vector2(16, y + 0.5), Color(OUTLINE, 0.45), 1.4, true)
				draw_line(Vector2(24, y + 0.5), Vector2(31, y), Color(OUTLINE, 0.45), 1.4, true)
		"gift":
			_poly([Vector2(8, 18), Vector2(32, 18), Vector2(32, 35), Vector2(8, 35)], PINK, w)
			_poly([Vector2(6, 13), Vector2(34, 13), Vector2(34, 19), Vector2(6, 19)], Color(1.0, 0.8, 0.84), w)
			draw_rect(Rect2(18, 13, 4, 22), BUTTER)
			draw_line(Vector2(18, 13), Vector2(18, 35), OUTLINE, 1.4, true)
			draw_line(Vector2(22, 13), Vector2(22, 35), OUTLINE, 1.4, true)
			_poly([Vector2(20, 13), Vector2(12, 6), Vector2(11, 12)], BUTTER, 1.8)
			_poly([Vector2(20, 13), Vector2(28, 6), Vector2(29, 12)], BUTTER, 1.8)
		"gear":   # review r2: settings (code-drawn)
			var gp: Array = []
			for i in 16:
				var r := 15.0 if i % 2 == 0 else 11.5
				var a0 := i * PI / 8.0
				gp.append(Vector2(20, 21) + Vector2(cos(a0), sin(a0)) * r)
			_poly(gp, MINT, w)
			draw_circle(Vector2(20, 21), 5.0, CREAM)
			draw_arc(Vector2(20, 21), 5.0, 0, TAU, 16, OUTLINE, w * 0.8, true)
		"star":
			var pts: Array = []
			for i in 10:
				var r := 16.0 if i % 2 == 0 else 7.0
				var a := -PI / 2.0 + i * PI / 5.0
				pts.append(Vector2(20, 21) + Vector2(cos(a), sin(a)) * r)
			_poly(pts, BUTTER, w)
		"jar":
			_poly([Vector2(11, 9), Vector2(29, 9), Vector2(29, 13), Vector2(33, 18), Vector2(33, 32), Vector2(29, 36), Vector2(11, 36), Vector2(7, 32), Vector2(7, 18), Vector2(11, 13)], Color(0.86, 0.94, 0.98, 0.9), w)
			draw_rect(Rect2(10, 6, 20, 5), WOOD)
			draw_rect(Rect2(10, 6, 20, 5), OUTLINE, false, 1.6)
			for c in [Vector2(15, 30), Vector2(24, 30), Vector2(19.5, 24), Vector2(27, 23)]:
				draw_circle(c, 4.2, GOLD)
				draw_arc(c, 4.2, 0, TAU, 12, OUTLINE, 1.2, true)
			draw_line(Vector2(11, 17), Vector2(11, 28), Color(1, 1, 1, 0.7), 2.0, true)
		"heart":
			var hp: Array = []
			for i in 24:
				var t := TAU * i / 24.0
				hp.append(Vector2(20, 20) + Vector2(16 * pow(sin(t), 3), -(13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t))) * 0.95)
			_poly(hp, PINK, w)
		"coin":
			draw_circle(Vector2(20, 20), 14.0, GOLD)
			draw_arc(Vector2(20, 20), 14.0, 0, TAU, 24, OUTLINE, w, true)
			draw_arc(Vector2(20, 20), 9.0, 0, TAU, 20, Color(OUTLINE, 0.5), 1.4, true)
		"leaf":
			_poly([Vector2(20, 5), Vector2(25, 13), Vector2(33, 11), Vector2(29, 19), Vector2(35, 23), Vector2(26, 26), Vector2(27, 33), Vector2(20, 28), Vector2(13, 33), Vector2(14, 26), Vector2(5, 23), Vector2(11, 19), Vector2(7, 11), Vector2(15, 13)], Color(0.92, 0.42, 0.32), w)
			draw_line(Vector2(20, 12), Vector2(20, 37), OUTLINE, w, true)
		"flower":
			for i in 5:
				var a := -PI / 2.0 + i * TAU / 5.0
				var c := Vector2(20, 18) + Vector2(cos(a), sin(a)) * 8.0
				draw_circle(c, 6.0, PINK)
				draw_arc(c, 6.0, 0, TAU, 14, OUTLINE, 1.6, true)
			draw_circle(Vector2(20, 18), 4.2, BUTTER)
			draw_line(Vector2(20, 26), Vector2(20, 37), Color(0.36, 0.56, 0.36), w, true)
		"pebble":
			_poly([Vector2(8, 26), Vector2(12, 17), Vector2(22, 13), Vector2(32, 17), Vector2(34, 26), Vector2(27, 32), Vector2(14, 32)], Color(0.78, 0.78, 0.82), w)
			draw_line(Vector2(15, 20), Vector2(22, 17), Color(1, 1, 1, 0.7), 2.0, true)
		"feather":
			_poly([Vector2(30, 5), Vector2(34, 14), Vector2(26, 26), Vector2(12, 33), Vector2(14, 22), Vector2(22, 11)], Color(0.72, 0.86, 0.98), w)
			draw_line(Vector2(31, 8), Vector2(7, 36), OUTLINE, w, true)
		"photo":
			_poly([Vector2(6, 9), Vector2(34, 9), Vector2(34, 33), Vector2(6, 33)], CREAM, w)
			draw_rect(Rect2(9, 12, 22, 15), Color(0.98, 0.72, 0.5))
			draw_circle(Vector2(20, 25), 5.0, Color(1.0, 0.86, 0.45))
			draw_rect(Rect2(9, 25, 22, 2), Color(0.55, 0.4, 0.55))
		"cone":
			_poly([Vector2(20, 5), Vector2(29, 17), Vector2(27, 30), Vector2(20, 36), Vector2(13, 30), Vector2(11, 17)], WOOD, w)
			for y in [14.0, 21.0, 28.0]:
				draw_line(Vector2(13, y), Vector2(27, y + 2), OUTLINE, 1.4, true)
		"clover":
			for c in [Vector2(20, 12), Vector2(13, 21), Vector2(27, 21)]:
				draw_circle(c, 7.0, MINT)
				draw_arc(c, 7.0, 0, TAU, 14, OUTLINE, 1.6, true)
			draw_line(Vector2(20, 22), Vector2(24, 37), Color(0.36, 0.56, 0.36), w, true)
		"album":
			_poly([Vector2(7, 6), Vector2(33, 6), Vector2(33, 35), Vector2(7, 35)], LAV, w)
			draw_rect(Rect2(12, 11, 16, 12), CREAM)
			draw_rect(Rect2(12, 11, 16, 12), OUTLINE, false, 1.4)
			draw_circle(Vector2(20, 29), 2.6, PINK)
		"lock":
			draw_arc(Vector2(20, 17), 7.0, PI, TAU, 14, OUTLINE, w, true)
			_poly([Vector2(10, 17), Vector2(30, 17), Vector2(30, 34), Vector2(10, 34)], Color(0.9, 0.88, 0.9), w)
			draw_circle(Vector2(20, 25), 2.4, OUTLINE)
		"chevron_down":   # review r3: collapse the dock
			draw_polyline(PackedVector2Array([Vector2(10, 15), Vector2(20, 25), Vector2(30, 15)]), OUTLINE, w * 1.6, true)
		"chevron_up":
			draw_polyline(PackedVector2Array([Vector2(10, 25), Vector2(20, 15), Vector2(30, 25)]), OUTLINE, w * 1.6, true)
		"camera":         # review r3: shutter glyph
			_poly([Vector2(5, 13), Vector2(13, 13), Vector2(16, 8), Vector2(24, 8), Vector2(27, 13), Vector2(35, 13), Vector2(35, 33), Vector2(5, 33)], LAV, w)
			draw_circle(Vector2(20, 23), 7.0, CREAM)
			draw_arc(Vector2(20, 23), 7.0, 0, TAU, 20, OUTLINE, w, true)
			draw_circle(Vector2(20, 23), 3.0, OUTLINE)
			draw_circle(Vector2(30, 17), 1.6, PINK)
		"tea":
			_poly([Vector2(9, 16), Vector2(29, 16), Vector2(27, 32), Vector2(11, 32)], CREAM, w)
			draw_arc(Vector2(30, 23), 5.0, -PI / 2.0, PI / 2.0, 12, OUTLINE, w, true)
			for x in [15.0, 22.0]:
				draw_arc(Vector2(x, 10), 2.5, PI * 0.5, PI * 1.5, 8, Color(OUTLINE, 0.6), 1.6, true)
			draw_line(Vector2(8, 35), Vector2(30, 35), OUTLINE, w, true)
		"pot":
			_poly([Vector2(7, 17), Vector2(33, 17), Vector2(31, 33), Vector2(9, 33)], PINK, w)
			_poly([Vector2(9, 13), Vector2(31, 13), Vector2(31, 17), Vector2(9, 17)], CREAM, w)
			draw_line(Vector2(3, 19), Vector2(7, 19), OUTLINE, w, true)
			draw_line(Vector2(33, 19), Vector2(37, 19), OUTLINE, w, true)
			draw_circle(Vector2(20, 11), 2.2, OUTLINE)
		"teddy":
			draw_circle(Vector2(12, 11), 4.5, WOOD)
			draw_circle(Vector2(28, 11), 4.5, WOOD)
			draw_circle(Vector2(20, 17), 9.0, WOOD)
			draw_arc(Vector2(20, 17), 9.0, 0, TAU, 20, OUTLINE, w, true)
			_poly([Vector2(12, 25), Vector2(28, 25), Vector2(30, 35), Vector2(10, 35)], WOOD, w)
			draw_circle(Vector2(17, 16), 1.3, OUTLINE)
			draw_circle(Vector2(23, 16), 1.3, OUTLINE)
			draw_circle(Vector2(20, 20), 1.8, PINK)
		"cushion":
			_poly([Vector2(6, 14), Vector2(20, 10), Vector2(34, 14), Vector2(33, 30), Vector2(20, 34), Vector2(7, 30)], MINT, w)
			draw_line(Vector2(12, 22), Vector2(28, 22), Color(1, 1, 1, 0.6), 2.0, true)
		# ---- round G: per-species treats (no emoji in buttons) and season icons
		"fish":
			_poly([Vector2(6, 20), Vector2(14, 13), Vector2(25, 13), Vector2(31, 20), Vector2(25, 27), Vector2(14, 27)], Color(0.62, 0.8, 0.95), w)
			_poly([Vector2(30, 20), Vector2(37, 13), Vector2(37, 27)], Color(0.5, 0.7, 0.9), w)
			draw_circle(Vector2(12, 19), 1.8, OUTLINE)
			draw_line(Vector2(15, 23), Vector2(25, 23), Color(1, 1, 1, 0.6), 1.6, true)
		"shrimp":   # round K addendum 3: placeholder in the painted icons' style (warm brown outline,
			# shaded body + highlight, same 24 dp box) until Asset's shrimp icon is approved
			var sh := Color(0.97, 0.58, 0.44)
			draw_arc(Vector2(20, 21), 10.5, -PI * 0.15, PI * 1.15, 20, PAINT_OUT, 9.4, true)
			draw_arc(Vector2(20, 21), 10.5, -PI * 0.15, PI * 1.15, 20, sh, 7.0, true)
			draw_arc(Vector2(20, 21), 12.2, PI * 0.15, PI * 0.95, 14, sh.darkened(0.18), 2.2, true)
			draw_arc(Vector2(20, 21), 9.0, PI * 0.95, PI * 1.12, 6, sh.lightened(0.45), 1.6, true)
			for a in [0.25, 0.5, 0.75]:
				var d := Vector2(cos(PI * a), sin(PI * a))
				draw_line(Vector2(20, 21) + d * 7.2, Vector2(20, 21) + d * 13.8, PAINT_OUT.lightened(0.15), 1.0, true)
			_poly_p([Vector2(29, 14), Vector2(35, 9), Vector2(34, 16)], sh.darkened(0.1), 1.6)
			draw_circle(Vector2(29.5, 18.5), 1.5, PAINT_OUT)
		"lettuce":   # round L P3 9: placeholder in the painted icons' style until painted
			var lg := Color(0.58, 0.82, 0.44)
			for c in [Vector2(13, 22), Vector2(27, 22), Vector2(20, 17)]:
				draw_circle(c, 8.4, PAINT_OUT)
				draw_circle(c, 7.0, lg)
				lg = lg.lightened(0.12)
			draw_line(Vector2(20, 30), Vector2(20, 14), Color(0.9, 0.97, 0.8), 1.6, true)
		"berry":
			for c in [Vector2(14, 24), Vector2(26, 24), Vector2(20, 15)]:
				draw_circle(c, 7.4, PAINT_OUT)
				draw_circle(c, 6.0, Color(0.84, 0.24, 0.42))
				draw_circle(c + Vector2(-2, -2), 1.6, Color(1, 0.82, 0.88))
			_poly_p([Vector2(16, 9), Vector2(20, 6), Vector2(24, 9), Vector2(20, 10)], Color(0.38, 0.64, 0.34), 1.4)
		"chicken":
			var ck := Color(0.98, 0.86, 0.66)
			_poly_p([Vector2(8, 26), Vector2(11, 15), Vector2(22, 10), Vector2(32, 15), Vector2(30, 27), Vector2(17, 31)], ck, 2.0)
			draw_colored_polygon(PackedVector2Array([Vector2(10, 25), Vector2(29, 25), Vector2(28.5, 27), Vector2(17, 30)]), ck.darkened(0.16))
			draw_line(Vector2(14, 20), Vector2(28, 18), ck.darkened(0.22), 1.4, true)
			draw_line(Vector2(15, 23.5), Vector2(27, 22), ck.darkened(0.22), 1.2, true)
			draw_colored_polygon(PackedVector2Array([Vector2(13, 16), Vector2(21, 12.5), Vector2(19, 15)]), ck.lightened(0.5))
		"carrot":
			_poly([Vector2(14, 12), Vector2(26, 12), Vector2(20, 36)], Color(0.96, 0.55, 0.2), w)
			draw_line(Vector2(17, 19), Vector2(21, 19), Color(0.8, 0.4, 0.15), 1.6, true)
			draw_line(Vector2(18, 25), Vector2(22, 25), Color(0.8, 0.4, 0.15), 1.6, true)
			_poly([Vector2(19, 12), Vector2(13, 3), Vector2(21, 8)], Color(0.36, 0.7, 0.34), w)
			_poly([Vector2(21, 12), Vector2(27, 3), Vector2(19, 8)], Color(0.3, 0.62, 0.3), w)
		"millet":
			draw_line(Vector2(20, 36), Vector2(20, 8), Color(0.55, 0.7, 0.35), w, true)
			for i in 6:
				var y := 10.0 + i * 4.0
				draw_circle(Vector2(16, y), 2.8, BUTTER)
				draw_circle(Vector2(24, y + 2.0), 2.8, BUTTER)
				draw_arc(Vector2(16, y), 2.8, 0, TAU, 10, OUTLINE, 1.2, true)
				draw_arc(Vector2(24, y + 2.0), 2.8, 0, TAU, 10, OUTLINE, 1.2, true)
		"bone":
			_poly([Vector2(12, 17), Vector2(28, 17), Vector2(28, 23), Vector2(12, 23)], CREAM, w)
			for c in [Vector2(10, 16), Vector2(10, 24), Vector2(30, 16), Vector2(30, 24)]:
				draw_circle(c, 4.6, CREAM)
				draw_arc(c, 4.6, 0, TAU, 14, OUTLINE, w, true)
			draw_rect(Rect2(11, 18, 18, 4), CREAM)
		"seed":
			_poly([Vector2(20, 6), Vector2(28, 16), Vector2(27, 28), Vector2(20, 35), Vector2(13, 28), Vector2(12, 16)], Color(0.32, 0.3, 0.3), w)
			draw_line(Vector2(17, 12), Vector2(16, 30), Color(0.92, 0.92, 0.88), 1.8, true)
			draw_line(Vector2(23, 12), Vector2(24, 30), Color(0.92, 0.92, 0.88), 1.8, true)
		"acorn":
			_poly([Vector2(11, 20), Vector2(29, 20), Vector2(28, 28), Vector2(20, 36), Vector2(12, 28)], WOOD, w)
			_poly([Vector2(8, 20), Vector2(12, 12), Vector2(28, 12), Vector2(32, 20)], Color(0.6, 0.42, 0.28), w)
			draw_line(Vector2(20, 12), Vector2(22, 6), OUTLINE, w, true)
			draw_line(Vector2(15, 25), Vector2(17, 30), Color(1, 1, 1, 0.5), 1.6, true)
		"ball":
			draw_circle(Vector2(20, 20), 13.0, Color(0.98, 0.5, 0.45))
			draw_arc(Vector2(20, 20), 13.0, 0, TAU, 24, OUTLINE, w, true)
			draw_arc(Vector2(20, 20), 13.0, -0.6, 0.6, 8, Color(1, 1, 1, 0.9), 3.0, true)
			draw_line(Vector2(8, 18), Vector2(32, 22), Color(1, 1, 1, 0.85), 2.2, true)
		"ornament":
			draw_circle(Vector2(20, 23), 11.0, Color(0.9, 0.3, 0.35))
			draw_arc(Vector2(20, 23), 11.0, 0, TAU, 20, OUTLINE, w, true)
			draw_rect(Rect2(17, 9, 6, 4), GOLD)
			draw_arc(Vector2(16, 19), 4.0, PI, PI * 1.5, 6, Color(1, 1, 1, 0.8), 2.0, true)
		"tree":
			_poly([Vector2(20, 4), Vector2(33, 30), Vector2(7, 30)], Color(0.36, 0.66, 0.42), w)
			_poly([Vector2(17, 30), Vector2(23, 30), Vector2(23, 36), Vector2(17, 36)], WOOD, w)
			draw_circle(Vector2(16, 22), 2.2, Color(0.95, 0.35, 0.4))
			draw_circle(Vector2(24, 16), 2.2, GOLD)
		"moon":
			draw_circle(Vector2(20, 20), 13.0, Color(1.0, 0.92, 0.6))
			draw_arc(Vector2(20, 20), 13.0, 0, TAU, 24, OUTLINE, w, true)
			draw_circle(Vector2(15, 16), 2.4, Color(0.95, 0.84, 0.5))
		"lantern":
			_poly([Vector2(13, 12), Vector2(27, 12), Vector2(31, 21), Vector2(27, 30), Vector2(13, 30), Vector2(9, 21)], Color(0.95, 0.35, 0.3), w)
			draw_line(Vector2(20, 5), Vector2(20, 12), OUTLINE, w, true)
			draw_line(Vector2(20, 30), Vector2(20, 36), GOLD, 2.0, true)
		"help":   # round H UX 6: Khác… -> Hướng dẫn
			draw_circle(Vector2(20, 20), 14.0, Color(0.80, 0.90, 1.0))
			draw_arc(Vector2(20, 20), 14.0, 0, TAU, 28, OUTLINE, w, true)
			draw_arc(Vector2(20, 16), 5.0, PI * 1.05, TAU + PI * 0.35, 12, OUTLINE, w + 0.4, true)
			draw_line(Vector2(21.5, 20.5), Vector2(20, 24), OUTLINE, w + 0.4, true)
			draw_circle(Vector2(20, 28.5), 1.8, OUTLINE)
		_:
			for x in [11.0, 20.0, 29.0]:
				draw_circle(Vector2(x, 20), 3.4, OUTLINE)
	if dim:
		draw_rect(Rect2(0, 0, 40, 40), Color(1, 1, 1, 0.45))

func _poly_p(pts: Array, fill: Color, w: float) -> void:
	var p := PackedVector2Array(pts)
	draw_colored_polygon(p, fill)
	var closed := p.duplicate()
	closed.append(p[0])
	draw_polyline(closed, PAINT_OUT, w, true)

func _poly(pts: Array, fill: Color, w: float) -> void:
	var p := PackedVector2Array(pts)
	draw_colored_polygon(p, fill)
	var closed := p.duplicate()
	closed.append(p[0])
	draw_polyline(closed, OUTLINE, w, true)
