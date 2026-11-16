## Stand-in for Asa in previews: a 0.6-tile capsule (~124 px tall) to check depth sorting.
extends Node2D

func _draw() -> void:
	draw_colored_polygon(PackedVector2Array([Vector2(-18, -110), Vector2(18, -110), Vector2(22, 0), Vector2(-22, 0)]), Color(0.98, 0.62, 0.74))
	draw_circle(Vector2(0, -112), 18, Color(1.0, 0.86, 0.80))
	draw_circle(Vector2(0, 0), 10, Color(0.4, 0.3, 0.4, 0.3))
