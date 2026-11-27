## Review round K: Asa's monthly project in the world: a small code-drawn prop per stage next to
## the project's furniture, so the project is visible without the chip. Placeholders until the
## approved art arrives (ART_DIR/project_<id>_<stage>.png is used when it exists).
class_name ProjectProp
extends Node2D

const ART_DIR := "res://assets/project_props/"
var project_id := ""
var stage := 1
var stages := 5

static func anchor_for(node) -> Vector2:
	var h: float = node.surface_height() if node.has_method("surface_height") else 0.0
	return Vector2(10.0, -maxf(h, 6.0) - 2.0)

func art() -> Texture2D:
	var p := ART_DIR + "project_%s_%d.png" % [project_id, stage]
	return load(p) as Texture2D if ResourceLoader.exists(p) else null

func _draw() -> void:
	var t := art()
	if t != null:
		draw_texture(t, -Vector2(t.get_width() * 0.5, t.get_height()))
		return
	var k := clampi(stage, 1, stages)
	match project_id:
		"scarf":
			_yarn(k)
		"window_garden":
			_plant(k)
		"song":
			_sheets(k)
		"cranes":
			_cranes(k)

const INK := Color(0.42, 0.3, 0.36, 0.9)
func _yarn(k: int) -> void:
	# a ball of yarn, then a scarf growing from the needles
	draw_circle(Vector2(-6, -6), 6.0, Color(0.96, 0.62, 0.62))
	draw_arc(Vector2(-6, -6), 6.0, 0.0, TAU, 18, INK, 1.2, true)
	draw_arc(Vector2(-6, -6), 3.5, 0.6, 2.6, 8, Color(1, 0.85, 0.85), 1.0, true)
	if k >= 2:
		var len := 4.0 + 5.0 * float(k - 1)
		draw_rect(Rect2(2, -10, 7, len), Color(0.98, 0.72, 0.7))
		for i in int(len / 3.0):
			draw_line(Vector2(2, -9 + i * 3.0), Vector2(9, -9 + i * 3.0), Color(0.86, 0.52, 0.52), 1.0)
		draw_line(Vector2(0, -14), Vector2(10, -8), Color(0.75, 0.6, 0.45), 1.4)
		draw_line(Vector2(11, -14), Vector2(1, -8), Color(0.75, 0.6, 0.45), 1.4)

func _plant(k: int) -> void:
	# a pot, a sprout, leaves, a bud, a flower
	draw_colored_polygon(PackedVector2Array([Vector2(-6, -8), Vector2(6, -8), Vector2(4, 0), Vector2(-4, 0)]), Color(0.84, 0.52, 0.4))
	draw_line(Vector2(-6, -8), Vector2(6, -8), INK, 1.2)
	if k >= 2:
		draw_line(Vector2(0, -8), Vector2(0, -8 - 3.0 * k), Color(0.38, 0.6, 0.32), 1.5)
	if k >= 3:
		draw_circle(Vector2(-3, -14), 2.5, Color(0.45, 0.72, 0.4))
		draw_circle(Vector2(3, -16), 2.5, Color(0.45, 0.72, 0.4))
	if k >= 4:
		draw_circle(Vector2(0, -8 - 3.0 * k), 2.2, Color(0.98, 0.7, 0.78) if k == 4 else Color(1, 0.55, 0.68))
	if k >= 5:
		for i in 5:
			draw_circle(Vector2(0, -23) + Vector2.from_angle(TAU * i / 5.0) * 3.0, 2.0, Color(1, 0.72, 0.8))

func _sheets(k: int) -> void:
	# a sheet of music; more notes per stage, a second sheet at the end
	var n := mini(k, 4)
	draw_rect(Rect2(-8, -14, 14, 12), Color(1, 0.98, 0.93))
	draw_rect(Rect2(-8, -14, 14, 12), INK, false, 1.0)
	for i in 3:
		draw_line(Vector2(-7, -11 + i * 3), Vector2(5, -11 + i * 3), Color(0.6, 0.55, 0.6, 0.7), 0.8)
	for i in n:
		draw_circle(Vector2(-5 + i * 3, -8 - (i % 2) * 3), 1.2, INK)
	if k >= 5:
		draw_rect(Rect2(-2, -17, 14, 12), Color(1, 0.96, 0.9))
		draw_rect(Rect2(-2, -17, 14, 12), INK, false, 1.0)

func _cranes(k: int) -> void:
	# paper cranes, one more per stage, strung at the end
	var cols := [Color(1, 0.75, 0.8), Color(0.75, 0.85, 1), Color(1, 0.92, 0.65), Color(0.78, 0.95, 0.8), Color(0.9, 0.8, 1)]
	for i in mini(k, 5):
		var c := Vector2(-10 + i * 6, -4 - (i % 2) * 2)
		draw_colored_polygon(PackedVector2Array([c + Vector2(-3, 0), c + Vector2(0, -4), c + Vector2(3, 0), c + Vector2(0, 1)]), cols[i])
		draw_polyline(PackedVector2Array([c + Vector2(-3, 0), c + Vector2(0, -4), c + Vector2(3, 0)]), INK, 0.8)
	if k >= 4:
		draw_line(Vector2(-12, -9), Vector2(16, -9), Color(0.7, 0.55, 0.5), 0.8)
