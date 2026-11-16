## Fixed isometric camera: smooth pinch/wheel zoom and one-finger pan, clamped to the room. No rotation.
## Also turns pointer input into room gestures (tap / press / drag / release), see scene API §7.
class_name IsoCamera
extends Camera2D

const SLOP_PX := 14.0
const MIN_ZOOM_FACTOR := 0.75   # relative to fit zoom
const MAX_ZOOM_FACTOR := 3.0
const SMOOTH := 14.0

var room: Node = null           # AsaRoom
var bounds := Rect2(-512, -176, 1024, 700)
var fit_zoom := 1.0
var target_zoom := 1.0
var target_pos := Vector2.ZERO
var reduced_motion := false

var _touches := {}              # index -> Vector2 (viewport px)
var _press_pos := Vector2.ZERO
var _moved := false
var _claimed := false
var _pinching := false
var _pinch_dist := 0.0
var _pinch_zoom := 1.0
var _pinch_mid := Vector2.ZERO

func _ready() -> void:
	ignore_rotation = true
	position_smoothing_enabled = false
	get_viewport().size_changed.connect(_refit)

func view_size() -> Vector2:
	return get_viewport().get_visible_rect().size

func fit_to(p_bounds: Rect2) -> void:
	bounds = p_bounds
	_refit()
	target_zoom = fit_zoom
	target_pos = bounds.get_center()
	_snap()

func _refit() -> void:
	var vs := view_size()
	var margin := 48.0
	fit_zoom = minf(vs.x / (bounds.size.x + margin), vs.y / (bounds.size.y + margin))
	target_zoom = clampf(target_zoom, min_zoom(), max_zoom())
	target_pos = clamp_pos(target_pos, target_zoom)

func min_zoom() -> float: return fit_zoom * MIN_ZOOM_FACTOR
func max_zoom() -> float: return fit_zoom * MAX_ZOOM_FACTOR

## Camera centre may move anywhere inside the room bounds; at small zoom it is pulled to the centre.
func clamp_pos(p: Vector2, z: float) -> Vector2:
	var half := view_size() / (2.0 * z)
	var r := bounds
	var lo := r.position + half
	var hi := r.end - half
	var out := p
	out.x = r.get_center().x if lo.x > hi.x else clampf(p.x, lo.x, hi.x)
	out.y = r.get_center().y if lo.y > hi.y else clampf(p.y, lo.y, hi.y)
	return out

func set_zoom_target(z: float, focus_viewport := Vector2(-1, -1)) -> void:
	var nz := clampf(z, min_zoom(), max_zoom())
	if focus_viewport.x >= 0.0:
		var world := target_pos + (focus_viewport - view_size() * 0.5) / target_zoom
		target_pos = world - (focus_viewport - view_size() * 0.5) / nz
	target_zoom = nz
	target_pos = clamp_pos(target_pos, target_zoom)

func focus_grid(g: Vector2) -> void:
	target_pos = clamp_pos(Iso.grid_to_local(g), target_zoom)

## camera.set {zoom, focus?}: zoom is relative to the fit zoom (1.0 = whole room visible).
func apply_camera_set(p: Dictionary) -> void:
	if p.has("zoom"):
		set_zoom_target(fit_zoom * float(p["zoom"]))
	if p.has("focus"):
		focus_grid(Vector2(Iso.parse_grid(p["focus"])) + Vector2(0.5, 0.5))
	if reduced_motion:
		_snap()

func claim_gesture() -> void:
	if not _pinching:
		_claimed = true

func _snap() -> void:
	zoom = Vector2(target_zoom, target_zoom)
	position = target_pos

func _process(delta: float) -> void:
	var z := zoom.x
	if reduced_motion or (absf(z - target_zoom) < 0.0005 and position.distance_squared_to(target_pos) < 0.01):
		if z != target_zoom or position != target_pos:
			_snap()
		return
	var k := 1.0 - exp(-SMOOTH * delta)
	var nz := lerpf(z, target_zoom, k)
	zoom = Vector2(nz, nz)
	position = position.lerp(target_pos, k)

func _unhandled_input(event: InputEvent) -> void:
	if event is InputEventScreenTouch:
		_on_touch(event.index, event.position, event.pressed)
	elif event is InputEventScreenDrag:
		_on_drag(event.index, event.position)
	elif event is InputEventMouseButton and event.device != InputEvent.DEVICE_ID_EMULATION:
		if event.button_index == MOUSE_BUTTON_WHEEL_UP and event.pressed:
			set_zoom_target(target_zoom * 1.12, event.position)
		elif event.button_index == MOUSE_BUTTON_WHEEL_DOWN and event.pressed:
			set_zoom_target(target_zoom / 1.12, event.position)
		elif event.button_index == MOUSE_BUTTON_LEFT:
			_on_touch(0, event.position, event.pressed)
	elif event is InputEventMouseMotion and event.device != InputEvent.DEVICE_ID_EMULATION:
		if _touches.has(0):
			_on_drag(0, event.position)
	elif event is InputEventMagnifyGesture:
		set_zoom_target(target_zoom * event.factor, event.position)

func _on_touch(index: int, p: Vector2, pressed: bool) -> void:
	if pressed:
		_touches[index] = p
		if _touches.size() == 1:
			_press_pos = p
			_moved = false
			_claimed = false
			_pinching = false
			if room: room.emit_pointer("pressed", p)
		elif _touches.size() == 2:
			if _claimed and room: room.emit_pointer("released", p)
			_claimed = false
			_pinching = true
			var pts: Array = _touches.values()
			_pinch_dist = maxf(1.0, (pts[0] as Vector2).distance_to(pts[1]))
			_pinch_zoom = target_zoom
			_pinch_mid = ((pts[0] as Vector2) + (pts[1] as Vector2)) * 0.5
	else:
		if not _touches.has(index):
			return
		var was_single := _touches.size() == 1
		_touches.erase(index)
		if was_single and room:
			if _claimed:
				room.emit_pointer("released", p)
			elif not _moved and not _pinching:
				room.handle_tap(p)
			else:
				room.emit_pointer("released", p)
		if _touches.is_empty():
			_pinching = false

func _on_drag(index: int, p: Vector2) -> void:
	if not _touches.has(index):
		return
	var prev: Vector2 = _touches[index]
	_touches[index] = p
	if _touches.size() >= 2:
		var pts: Array = _touches.values()
		var d := maxf(1.0, (pts[0] as Vector2).distance_to(pts[1]))
		var mid := ((pts[0] as Vector2) + (pts[1] as Vector2)) * 0.5
		target_pos -= (mid - _pinch_mid) / target_zoom
		_pinch_mid = mid
		set_zoom_target(_pinch_zoom * d / _pinch_dist, mid)
		_snap()  # fingers already move smoothly; follow them 1:1
		return
	if not _moved and p.distance_to(_press_pos) > SLOP_PX:
		_moved = true
	if not _moved:
		return
	if _claimed:
		if room: room.emit_pointer("dragged", p)
		return
	target_pos = clamp_pos(target_pos - (p - prev) / target_zoom, target_zoom)
	position = target_pos
