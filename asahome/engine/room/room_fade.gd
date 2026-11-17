## Short warm fade when the player switches rooms. Instant under reduced motion.
## Sits below the HUDs so ‹ Về / Cửa hàng stay clickable.
class_name RoomFade
extends CanvasLayer

const FADE_S := 0.28
const PEAK := 0.55
const TINT := Color(1.0, 0.94, 0.96, 0.0)

var rect: ColorRect
var reduced_motion := false
var _t := 0.0
var _playing := false

func _ready() -> void:
	layer = 8
	rect = ColorRect.new()
	rect.name = "Fade"
	rect.color = TINT
	rect.mouse_filter = Control.MOUSE_FILTER_IGNORE
	rect.set_anchors_preset(Control.PRESET_FULL_RECT)
	rect.visible = false
	add_child(rect)
	set_process(false)

func play() -> void:
	if reduced_motion:
		_stop()
		return
	_playing = true
	_t = 0.0
	rect.visible = true
	rect.color.a = PEAK
	set_process(true)

func is_playing() -> bool:
	return _playing

func _process(delta: float) -> void:
	if not _playing:
		return
	_t += delta
	rect.color.a = PEAK * maxf(0.0, 1.0 - _t / FADE_S)
	if _t >= FADE_S:
		_stop()

func _stop() -> void:
	_playing = false
	_t = 0.0
	rect.visible = false
	rect.color.a = 0.0
	set_process(false)
