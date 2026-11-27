## Short Vietnamese (or English) speech bubble when the user taps Asa.
class_name AsaSpeech
extends CanvasLayer

const HOLD := 2.6

var label: Label
var panel: PanelContainer
var _t := 0.0
var _follow: Node2D = null

func _ready() -> void:
	layer = 14
	panel = PanelContainer.new()
	panel.name = "Bubble"
	panel.visible = false
	panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 1, 1, 0.96)
	sb.set_corner_radius_all(18)
	sb.border_color = Color(0.55, 0.42, 0.62, 0.7)
	sb.set_border_width_all(2)
	sb.content_margin_left = 14
	sb.content_margin_right = 14
	sb.content_margin_top = 8
	sb.content_margin_bottom = 8
	panel.add_theme_stylebox_override("panel", sb)
	add_child(panel)
	label = Label.new()
	label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	label.add_theme_font_size_override("font_size", ScreenLayout.font(24))
	label.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	label.custom_minimum_size = Vector2(80, 0)
	panel.add_child(label)

func is_showing() -> bool:
	return panel != null and panel.visible

func say(text: String, follow: Node2D = null) -> void:
	if text == "":
		clear()
		return
	_follow = follow
	label.text = text
	label.custom_minimum_size = Vector2(bubble_width(text), 0)
	label.size = Vector2.ZERO
	panel.visible = true
	_t = HOLD
	_place()

## One line up to MAX_W, then wrap (fixes the one-word-per-line column).
const MAX_W := 360.0
func bubble_width(text: String) -> float:
	var font := label.get_theme_font("font")
	var fs := label.get_theme_font_size("font_size")
	var w := font.get_string_size(text, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x if font != null else text.length() * 12.0
	return clampf(ceilf(w) + 4.0, 80.0, MAX_W)

func clear() -> void:
	_t = 0.0
	_follow = null
	if panel != null:
		panel.visible = false

func _process(delta: float) -> void:
	if not is_showing():
		return
	_t -= delta
	if _t <= 0.0:
		clear()
		return
	_place()

func _place() -> void:
	if _follow == null or not is_instance_valid(_follow):
		return
	var xf: Transform2D = _follow.get_global_transform_with_canvas()
	var head: Vector2 = _follow.head_point() if _follow.has_method("head_point") else Vector2(0, -118)
	var vp: Vector2 = xf * head
	panel.reset_size()
	var sz := panel.size
	var pos := vp + Vector2(-sz.x * 0.5, -sz.y - 34.0 * clampf(xf.get_scale().x, 0.3, 2.0))
	var view := get_viewport().get_visible_rect().size
	pos.x = clampf(pos.x, 8.0, maxf(8.0, view.x - sz.x - 8.0))
	pos.y = clampf(pos.y, 8.0, maxf(8.0, view.y - sz.y - 8.0))
	panel.position = pos
