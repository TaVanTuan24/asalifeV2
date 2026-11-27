## Short Vietnamese (or English) speech bubble when the user taps Asa.
class_name AsaSpeech
extends CanvasLayer

const HOLD := 2.6

var label: Label
var panel: PanelContainer
var _t := 0.0
var _follow: Node2D = null
## Review r3: [blocker] (photo / edit mode) mutes speech; [top_limit] keeps the bubble under the
## status chip. The tail points at the head; zoomed out, the bubble sits beside Asa instead.
var blocker: Callable
var top_limit: Callable
var zoomed_out: Callable     # main: the camera is at (or near) the whole-room fit
var tail: Control
var suppressed := 0
var beside := false
var tail_tip := Vector2.ZERO
const BG := Color(1, 1, 1, 0.96)
const BORDER := Color(0.55, 0.42, 0.62, 0.7)
const ZOOMED_OUT := 0.7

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
	tail = Control.new()
	tail.name = "Tail"
	tail.mouse_filter = Control.MOUSE_FILTER_IGNORE
	tail.visible = false
	tail.draw.connect(_draw_tail)
	add_child(tail)

func is_showing() -> bool:
	return panel != null and panel.visible

func blocked() -> bool:
	return blocker.is_valid() and bool(blocker.call())

func say(text: String, follow: Node2D = null) -> void:
	if text == "":
		clear()
		return
	if blocked():
		suppressed += 1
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
	if tail != null:
		tail.visible = false

func _process(delta: float) -> void:
	if not is_showing():
		return
	_t -= delta
	if _t <= 0.0 or blocked():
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
	var k := clampf(xf.get_scale().x, 0.3, 2.0)
	var view := get_viewport().get_visible_rect().size
	var top := 8.0
	if top_limit.is_valid():
		top = maxf(top, float(top_limit.call()))
	var gap := 34.0 * k
	var pos := vp + Vector2(-sz.x * 0.5, -sz.y - gap)
	# zoomed out (or no room above): beside the head, right side first
	var far: bool = bool(zoomed_out.call()) if zoomed_out.is_valid() else k < ZOOMED_OUT
	beside = far or pos.y < top
	if beside:
		var side := 26.0 + 10.0 * k
		pos = Vector2(vp.x + side, vp.y - sz.y * 0.5)
		if pos.x + sz.x > view.x - 8.0:
			pos.x = vp.x - side - sz.x
	pos.x = clampf(pos.x, 8.0, maxf(8.0, view.x - sz.x - 8.0))
	pos.y = clampf(pos.y, top, maxf(top, view.y - sz.y - 8.0))
	panel.position = pos
	tail_tip = vp + (Vector2(0, -gap * 0.35) if not beside else Vector2.ZERO)
	tail.position = Vector2.ZERO
	tail.size = view
	tail.visible = true
	tail.queue_redraw()

## Review r3: a small tail from the bubble edge toward Asa's head.
func _draw_tail() -> void:
	var r := Rect2(panel.position, panel.size)
	var base_c: Vector2
	var a: Vector2
	var b: Vector2
	var w := 11.0
	if not beside:
		var bx := clampf(tail_tip.x, r.position.x + 22.0, r.end.x - 22.0)
		base_c = Vector2(bx, r.end.y - 1.0)
		a = base_c + Vector2(-w, 0)
		b = base_c + Vector2(w, 0)
	else:
		var left := tail_tip.x < r.position.x
		var by := clampf(tail_tip.y, r.position.y + 16.0, r.end.y - 16.0)
		base_c = Vector2(r.position.x + 1.0 if left else r.end.x - 1.0, by)
		a = base_c + Vector2(0, -w)
		b = base_c + Vector2(0, w)
	var tip := tail_tip
	var d := tip - base_c
	if d.length() > 26.0:
		tip = base_c + d.normalized() * 26.0
	tail.draw_colored_polygon(PackedVector2Array([a, tip, b]), BG)
	tail.draw_polyline(PackedVector2Array([a, tip, b]), BORDER, 2.0, true)
