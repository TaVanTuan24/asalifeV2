## Day/night tint and lamp glow, driven by the device clock (Kotlin `clockHour` / `lighting`).
## Overlay sits above the room and below the HUDs so buttons stay readable. Lamp glows sit above
## the overlay so they read as light sources at dusk and night. No motion of its own (reduced-motion
## only skips the optional glow pulse).
class_name RoomAmbient
extends CanvasLayer

const TINTS := {
	"DAWN": Color(1.0, 0.72, 0.55, 0.16),
	"DAY": Color(1, 1, 1, 0.0),
	"DUSK": Color(0.95, 0.48, 0.22, 0.22),
	"NIGHT": Color(0.12, 0.16, 0.38, 0.42),
	"NIGHT_SLEEP": Color(0.08, 0.10, 0.28, 0.52),
}

var overlay: ColorRect
var glow_layer: CanvasLayer
var lighting := "DAY"
var sleeping := false
var reduced_motion := false
var room: AsaRoom = null
var _pulse := 0.0
var _glows: Array = []  # {node: Node2D, furniture: FurnitureNode}

func _ready() -> void:
	layer = 5
	overlay = ColorRect.new()
	overlay.name = "Tint"
	overlay.mouse_filter = Control.MOUSE_FILTER_IGNORE
	overlay.set_anchors_preset(Control.PRESET_FULL_RECT)
	overlay.color = TINTS["DAY"]
	add_child(overlay)
	glow_layer = CanvasLayer.new()
	glow_layer.name = "LampGlow"
	glow_layer.layer = 6
	add_child(glow_layer)

func apply_layout(_l: ScreenLayout) -> void:
	if overlay != null:
		overlay.set_anchors_preset(Control.PRESET_FULL_RECT)

func set_lighting(period: String, p_sleeping := sleeping) -> void:
	var key := period.to_upper()
	if not TINTS.has(key):
		key = "DAY"
	lighting = key
	sleeping = p_sleeping
	_apply_tint()
	_rebuild_glows()

func set_sleeping(on: bool) -> void:
	if sleeping == on:
		return
	sleeping = on
	_apply_tint()

func is_nightish() -> bool:
	return lighting == "NIGHT" or lighting == "DUSK"

func _apply_tint() -> void:
	var key := lighting
	if key == "NIGHT" and sleeping:
		key = "NIGHT_SLEEP"
	overlay.color = TINTS.get(key, TINTS["DAY"])

func _process(delta: float) -> void:
	if not is_nightish() or reduced_motion:
		_pulse = 0.0
	else:
		_pulse += delta
	_sync_glow_positions()

func _rebuild_glows() -> void:
	for g in _glows:
		if is_instance_valid(g["node"]):
			g["node"].queue_free()
	_glows.clear()
	if room == null or not is_nightish():
		return
	for n in room.placement_nodes():
		if n is FurnitureNode and _is_lamp(n):
			var glow := _make_glow()
			glow_layer.add_child(glow)
			_glows.append({"node": glow, "furniture": n})
	_sync_glow_positions()

func _sync_glow_positions() -> void:
	var pulse := 1.0 if reduced_motion else 1.0 + 0.08 * sin(_pulse * 1.6)
	for g in _glows:
		var n: FurnitureNode = g["furniture"]
		var glow: Node2D = g["node"]
		if not is_instance_valid(n) or not is_instance_valid(glow):
			continue
		glow.global_position = n.get_global_transform_with_canvas().origin + Vector2(0, -36)
		glow.scale = Vector2.ONE * pulse
		glow.visible = true

func _make_glow() -> Node2D:
	var n := Node2D.new()
	n.z_as_relative = false
	n.z_index = 20
	n.draw.connect(func():
		n.draw_circle(Vector2.ZERO, 86.0, Color(1.0, 0.86, 0.45, 0.20))
		n.draw_circle(Vector2.ZERO, 46.0, Color(1.0, 0.92, 0.65, 0.32))
		n.draw_circle(Vector2.ZERO, 16.0, Color(1.0, 0.97, 0.85, 0.55))
	)
	n.queue_redraw()
	return n

static func _is_lamp(n: FurnitureNode) -> bool:
	var cat := str(n.meta.get("category", n.def.get("category", ""))).to_upper()
	if cat == "LIGHT":
		return true
	return str(n.furniture_id).begins_with("lamp")

static func lighting_of(hour: int) -> String:
	var h := posmod(hour, 24)
	if h >= 5 and h <= 6:
		return "DAWN"
	if h >= 7 and h <= 16:
		return "DAY"
	if h >= 17 and h <= 18:
		return "DUSK"
	return "NIGHT"
