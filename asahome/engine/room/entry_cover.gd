## Entry cover (vc18): a room-coloured layer over the room until the first scene.load is drawn, then a
## short warm fade (instant with reduced motion). No engine branding; if loading takes a while a small
## AsaLife-style line appears. Sits below the HUDs so "‹ Về" always works.
class_name EntryCover
extends CanvasLayer

const BG := Color(1, 0.9411765, 0.9607843, 1)   # = boot_splash/bg_color = theme window background
const FADE_S := 0.3
const SLOW_HINT_S := 0.6
const FAIL_S := 10.0

var rect: ColorRect
var hint: Label
var reduced_motion := false
var t := 0.0
var done := false
var _fading := false

func _ready() -> void:
	layer = 9
	rect = ColorRect.new()
	rect.color = BG
	rect.mouse_filter = Control.MOUSE_FILTER_IGNORE
	rect.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(rect)
	hint = Label.new()
	hint.text = "Đang mở nhà của Asa…"
	hint.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	hint.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	hint.set_anchors_preset(Control.PRESET_FULL_RECT)
	hint.add_theme_font_size_override("font_size", ScreenLayout.font(28))
	hint.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36, 0.8))
	hint.mouse_filter = Control.MOUSE_FILTER_IGNORE
	hint.visible = false
	rect.add_child(hint)

func _process(delta: float) -> void:
	if done:
		return
	t += delta
	if _fading:
		rect.color.a = maxf(0.0, rect.color.a - delta / FADE_S)
		hint.modulate.a = rect.color.a
		if rect.color.a <= 0.0:
			_finish()
		return
	if t >= SLOW_HINT_S:
		hint.visible = true
	if t >= FAIL_S:
		hint.text = "Chưa mở được phòng. Nhấn ‹ Về để quay lại."

## Called after the first scene.load has been applied (the room is drawn on the next frame).
func reveal() -> void:
	if done or _fading:
		return
	if reduced_motion:
		_finish()
	else:
		_fading = true

func _finish() -> void:
	done = true
	visible = false
	set_process(false)
