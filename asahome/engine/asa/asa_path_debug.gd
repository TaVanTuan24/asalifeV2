## Debug overlay (off by default): remaining path dots + goal ring on the floor, under entities.
class_name AsaPathDebug
extends Node2D

var asa: AsaCharacter

func _ready() -> void:
	z_as_relative = false
	z_index = -140   # above FloorDecals (-150), below Entities (0)

func _process(_d: float) -> void:
	queue_redraw()

func _draw() -> void:
	if asa == null or not asa.is_walking():
		return
	var tiles := asa.path_tiles()
	for i in tiles.size():
		var c := Iso.tile_center(tiles[i])
		if i == tiles.size() - 1:
			draw_arc(c, 14.0, 0, TAU, 24, Color(0.55, 0.45, 0.85, 0.9), 3.0, true)
		else:
			draw_circle(c, 5.0, Color(0.55, 0.45, 0.85, 0.7))
