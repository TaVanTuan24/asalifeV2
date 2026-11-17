## vc19: a cut of a furniture sprite's own front pixels (manifest furniture `frontOverlay`, e.g. the
## bunk bed's front rails) drawn after Asa: same position/anchor as its furniture, depth rect = the
## furniture rect with sort bias +2 (furniture 0, Asa sitting/sleeping on it +1). The pixels are
## identical to the furniture's, so drawing it while nobody is on the bed changes nothing.
class_name FrontOverlay
extends Node2D

const SORT_BIAS := 2

var furniture: FurnitureNode
var frame := {}

func setup(p_furniture: FurnitureNode, p_frame: Dictionary) -> void:
	furniture = p_furniture
	frame = p_frame
	name = "Front_" + p_furniture.name
	position = p_furniture.position
	queue_redraw()

func _process(_delta: float) -> void:
	# follow the editor's dimming (furniture_editor sets modulate on the furniture being moved)
	if is_instance_valid(furniture) and modulate != furniture.modulate:
		modulate = furniture.modulate

func _draw() -> void:
	if frame.is_empty():
		return
	var reg: Rect2 = frame["region"]
	draw_texture_rect_region(frame["texture"], Rect2(-frame["anchor"], reg.size), reg)
