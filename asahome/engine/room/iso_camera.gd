## Fixed isometric camera: smooth pinch/wheel zoom and one-finger pan, clamped to the room. No rotation.
## Also turns pointer input into room gestures (tap / press / drag / release), see scene API §7.
class_name IsoCamera
extends Camera2D

const SLOP_PX := 14.0
const MIN_ZOOM_FACTOR := 0.75   # relative to fit zoom
const MAX_ZOOM_FACTOR := 3.6     # review r2: room for the closer companion view
const SMOOTH := 14.0
const FIT_MARGIN := 0.08        # portrait: fraction of the free area kept free on each side at fit zoom
## Landscape (P2 fit, POCO F5 20:9): the room is height limited, so the margins shrink and the room sits
## right of centre, leaving the top-left corner to the coin jar / chips and the bottom right to the dock.
const LAND_MARGIN_X := 0.02
const LAND_MARGIN_TOP := 0.045
const LAND_MARGIN_BOTTOM := 0.015
const LAND_RIGHT_BIAS := 0.8    # where the room sits in the spare width (0 = left, 0.5 = centre, 1 = right)
const PORTRAIT_DROP := 0.06     # portrait: room centre sits this fraction of the height below the middle

var room: Node = null           # AsaRoom
var bounds := Rect2(-512, -176, 1024, 700)
var fit_zoom := 1.0
var target_zoom := 1.0
var target_pos := Vector2.ZERO
var reduced_motion := false
## True until the player pans or zooms: viewport size changes (Android surface resize) re-fit the room.
var auto_fit := true

var _touches := {}              # index -> Vector2 (viewport px)
var _press_pos := Vector2.ZERO
var _moved := false
var _claimed := false
var _pinching := false
var _pinch_dist := 0.0
var _pinch_zoom := 1.0
var _pinch_mid := Vector2.ZERO
signal double_tapped(viewport_pos: Vector2)   # G7: main eases the camera in toward Asa / back out
const DOUBLE_TAP_S := 0.32
const DOUBLE_TAP_PX := 48.0
var _last_tap_ms := -100000
var _last_tap_pos := Vector2(-9999, -9999)

## Wave 1 companion view: the default camera sits close enough that Asa is ~22-25 % of the screen
## height and gently follows her (dead zone + slow ease). Double-tap toggles the whole-room overview.
const COMPANION_FRAC := 0.40      # review r2: Asa ~40 % of the view height
const ASA_BODY_PX := 118.0       # Asa's standing height in room px (sprite spec, feet to hair top)
const FOLLOW_SMOOTH := 2.4       # ease toward Asa (1/s); the camera lerp itself adds SMOOTH on top
const FOLLOW_DEAD := Vector2(0.18, 0.14)   # fraction of the view Asa may drift before the camera moves
const FOLLOW_SETTLE_PX := 6.0
const USER_HOLD_S := 6.0         # a pan / pinch pauses following for this long
const FOLLOW_LIFT := 0.62         # review r2: aim above her middle so Asa sits slightly below centre
const EASE_S := 0.6               # review r2: double-tap / mode zoom eases over ~0.6 s
var companion := false
var follow: Node2D = null
var _ease_t := -1.0
var _ease_s := EASE_S
## Review round K UX 5 / 6: close-ups (guest, hug) zoom at most CLOSE_UP_MAX x the view they started
## from ([cap]: a still life such as the Tết tray may go closer; stacked close-ups never multiply) and ease in and out over CLOSE_UP_EASE_S (no hard cut).
const CLOSE_UP_MAX := 1.4
const CLOSE_UP_EASE_S := 0.6   # review round Q: was 0.35; mid-ease of a short zoom jumped (xmas 4007-4012)
var close_up_base := 0.0     # the zoom before the first open close-up (0: none open)
var close_ups_open := 0
var close_up_eases := 0      # tests

## Opens a close-up: [factor] x the view it started from (capped), centred toward [at].
func close_up_in(factor: float, at := Vector2(-1, -1), keep_asa := false, cap := CLOSE_UP_MAX) -> void:
	if close_ups_open == 0:
		close_up_base = target_zoom
	close_ups_open += 1
	var z := close_up_base * minf(factor, cap)
	set_zoom_target(z, at, z if cap > CLOSE_UP_MAX else -1.0)   # round R: the tray close-up (cap > 1.4) goes to the asked zoom, past MAX_ZOOM_FACTOR
	if keep_asa:
		keep_follow_in_view()
	_close_ease()

## Review round R UX P1-b: a close-up on something else (the tree, the tray; [keep_asa]) never crops Asa: her whole body
## (feet to hair top, the follow node stands on its feet) stays inside the view with a margin when the
## pan can reach it. Applied to target_pos (the ease then carries the camera there).
const KEEP_MARGIN_FRAC := 0.05
func keep_follow_in_view() -> void:
	if follow == null or not is_instance_valid(follow) or not follow.is_visible_in_tree():
		return
	var vs := view_size()
	var half := vs * 0.5 / target_zoom
	var feet: Vector2 = follow.global_position
	var m := vs * KEEP_MARGIN_FRAC / target_zoom
	var p := target_pos
	# feet + a few px under the sole, hair top = ASA_BODY_PX above; half a body width either side
	var lo_y := feet.y + 8.0 + m.y - half.y
	var hi_y := feet.y - ASA_BODY_PX - m.y + half.y
	if lo_y <= hi_y:
		p.y = clampf(p.y, lo_y, hi_y)
	var lo_x := feet.x + 40.0 + m.x - half.x
	var hi_x := feet.x - 40.0 - m.x + half.x
	if lo_x <= hi_x:
		p.x = clampf(p.x, lo_x, hi_x)
	target_pos = clamp_pos(p, target_zoom)

## Closes one close-up; the last one eases back to the view it started from.
func close_up_out() -> void:
	if close_ups_open <= 0:
		return
	close_ups_open -= 1
	if close_ups_open == 0 and close_up_base > 0.0:
		set_zoom_target(close_up_base)
		close_up_base = 0.0
		_close_ease()

func _close_ease() -> void:
	if reduced_motion:
		_snap()
		return
	start_ease(CLOSE_UP_EASE_S)
	close_up_eases += 1
var _ease_zoom := 1.0
var _ease_pos := Vector2.ZERO
var _hold_t := 0.0
var _chasing := false

func _ready() -> void:
	ignore_rotation = true
	position_smoothing_enabled = false
	get_viewport().size_changed.connect(_refit)

var view_override := Vector2.ZERO   # tests: pretend the viewport has this size
## Screen areas kept free for the HUD columns / safe area (viewport units), set from ScreenLayout.
var inset_lt := Vector2.ZERO
var inset_rb := Vector2.ZERO

func view_size() -> Vector2:
	if view_override != Vector2.ZERO:
		return view_override
	return get_viewport().get_visible_rect().size

func fit_to(p_bounds: Rect2) -> void:
	bounds = p_bounds
	reset_view()

## Default view: whole room visible in the free area with FIT_MARGIN, centred there (a bit low in portrait).
func reset_view() -> void:
	auto_fit = true
	fit_zoom = minf(compute_fit_zoom(free_rect().size, bounds, _landscape()), art_cap())
	target_zoom = fit_zoom
	target_pos = home_pos(fit_zoom)
	_snap()
	if OS.is_debug_build():
		print("ASAHOME camera fit view=%s free=%s bounds=%s zoom=%.3f" % [view_size(), free_rect(), bounds.size, fit_zoom])

## Viewport area not covered by HUD columns or the safe-area insets.
func free_rect() -> Rect2:
	var vs := view_size()
	var sz := (vs - inset_lt - inset_rb).max(Vector2(64, 64))
	return Rect2(inset_lt, sz)

## Margin fractions of the free area at fit zoom: [left/top, right/bottom].
static func margins_for(view: Vector2) -> Array:
	if view.x >= view.y:
		return [Vector2(LAND_MARGIN_X, LAND_MARGIN_TOP), Vector2(LAND_MARGIN_X, LAND_MARGIN_BOTTOM)]
	return [Vector2(FIT_MARGIN, FIT_MARGIN), Vector2(FIT_MARGIN, FIT_MARGIN)]

func margins() -> Array:
	return margins_for(view_size())

## Part of the free area the fitted room may use (free area minus the fit margins).
func fit_rect() -> Rect2:
	var fr := free_rect()
	var m := margins()
	var lt: Vector2 = fr.size * (m[0] as Vector2)
	var rb: Vector2 = fr.size * (m[1] as Vector2)
	return Rect2(fr.position + lt, fr.size - lt - rb)

## Round E UX: the default view never magnifies Asa's art past MAX_ART_SCALE screen px per art px
## (blurry upscaling on big phones); bigger needs bigger art, which is a user decision.
const MAX_ART_SCALE := 2.0
var art_scale_fn: Callable      # main: Asa's display scale (art px -> canvas px)

## Highest default zoom that keeps Asa at MAX_ART_SCALE or less on the real screen.
func art_cap() -> float:
	var a := 1.0
	if art_scale_fn.is_valid():
		a = maxf(0.01, float(art_scale_fn.call()))
	var st := 1.0
	if is_inside_tree():
		st = maxf(0.01, get_viewport().get_final_transform().get_scale().x)
	return MAX_ART_SCALE / (a * st)

## Screen px per Asa art px at zoom [z].
func art_scale_at(z: float) -> float:
	var a := float(art_scale_fn.call()) if art_scale_fn.is_valid() else 1.0
	var st := get_viewport().get_final_transform().get_scale().x if is_inside_tree() else 1.0
	return z * a * st

static func compute_fit_zoom(vs: Vector2, b: Rect2, landscape := false) -> float:
	if b.size.x <= 0.0 or b.size.y <= 0.0:
		return 1.0
	var m := margins_for(Vector2(2, 1) if landscape else Vector2(1, 2))
	var kx := 1.0 - (m[0] as Vector2).x - (m[1] as Vector2).x
	var ky := 1.0 - (m[0] as Vector2).y - (m[1] as Vector2).y
	return minf(vs.x * kx / b.size.x, vs.y * ky / b.size.y)

## Camera centre that puts the room centre at the centre of the free area (portrait: a bit lower,
## leaving room for the top HUD row).
func home_pos(z: float) -> Vector2:
	var vs := view_size()
	var fr := free_rect()
	var screen_c := fr.get_center()
	if _landscape():
		var inner := fit_rect()
		var room_sz := bounds.size * z
		var spare := (inner.size - room_sz).max(Vector2.ZERO)
		screen_c = inner.position + Vector2(spare.x * LAND_RIGHT_BIAS, spare.y * 0.5) + room_sz * 0.5
	elif vs.y > vs.x:
		var room_h := bounds.size.y * z
		screen_c.y += minf(fr.size.y * PORTRAIT_DROP, maxf(0.0, (fr.size.y - room_h) * 0.5 - fr.size.y * FIT_MARGIN))
	return bounds.get_center() - (screen_c - vs * 0.5) / z

func _refit() -> void:
	if auto_fit:
		reset_view()
		return
	fit_zoom = minf(compute_fit_zoom(free_rect().size, bounds, _landscape()), art_cap())
	if companion and _hold_t <= 0.0:
		target_zoom = companion_zoom()
	target_zoom = clampf(target_zoom, min_zoom(), max_zoom())
	target_pos = clamp_pos(target_pos, target_zoom)

func _landscape() -> bool:
	var vs := view_size()
	return vs.x >= vs.y

func min_zoom() -> float: return fit_zoom * MIN_ZOOM_FACTOR
func max_zoom() -> float: return fit_zoom * MAX_ZOOM_FACTOR

## Pan clamp: when zoomed in, the room edges may not move further inside than the free area's edges
## (plus the fit margin); on an axis where the whole room fits, the camera stays at the home position.
func clamp_pos(p: Vector2, z: float) -> Vector2:
	var vs := view_size()
	var fr := free_rect()
	var inner := fit_rect()
	var r := bounds
	var lo := r.position + (vs * 0.5 - inner.position) / z
	var hi := r.end - (inner.end - vs * 0.5) / z
	var home := home_pos(z)
	var out := p
	out.x = home.x if lo.x > hi.x else clampf(p.x, lo.x, hi.x)
	out.y = home.y if lo.y > hi.y else clampf(p.y, lo.y, hi.y)
	return out

func set_zoom_target(z: float, focus_viewport := Vector2(-1, -1), limit := -1.0) -> void:
	auto_fit = false
	var nz := clampf(z, min_zoom(), maxf(max_zoom(), limit))   # [limit]: a still-life close-up may go past the pinch limit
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

## Zoom that makes Asa ~COMPANION_FRAC of the view height (never wider than the overview).
func companion_zoom() -> float:
	var z := view_size().y * COMPANION_FRAC / ASA_BODY_PX
	# round E UX: the default companion view is capped too (Asa <= MAX_ART_SCALE on screen);
	# pinching closer stays possible
	return clampf(minf(maxf(z, fit_zoom), maxf(art_cap(), fit_zoom)), min_zoom(), max_zoom())

func follow_point() -> Vector2:
	if follow == null or not is_instance_valid(follow):
		return target_pos
	return follow.global_position + Vector2(0, -ASA_BODY_PX * FOLLOW_LIFT)

func enter_companion(target: Node2D = null, snap := false) -> void:
	if target != null:
		follow = target
	companion = true
	auto_fit = false
	_hold_t = 0.0
	_chasing = false
	target_zoom = companion_zoom()
	target_pos = clamp_pos(follow_point(), target_zoom)
	if snap or reduced_motion:
		_ease_t = -1.0
		_snap()
	else:
		start_ease()

func enter_overview() -> void:
	UiFade.mark("camera_overview" if not reduced_motion else "camera_snap_overview")
	companion = false
	_chasing = false
	var z0 := zoom.x
	var p0 := position
	reset_view()
	if not reduced_motion:
		start_ease()
		_ease_zoom = z0
		_ease_pos = p0
		zoom = Vector2(z0, z0)
		position = p0

## Review r2: a timed smoothstep from the current view to the target (instead of the soft lerp).
func start_ease(secs := EASE_S) -> void:
	# review round Q: a large zoom / pan eases longer so mid-ease luma stays under the frame-diff cap
	var dz := absf(target_zoom - zoom.x) / maxf(0.001, zoom.x)
	var dpix := position.distance_to(target_pos) * zoom.x
	var need := maxf(secs, 0.6 + 0.4 * clampf(maxf(dz * 2.0, dpix / 400.0), 0.0, 1.5))
	if bool(reduced_motion):
		need = 0.05
	_ease_s = maxf(0.05, need)
	_ease_t = 0.0
	_ease_zoom = zoom.x
	_ease_pos = position

func easing() -> bool:
	return _ease_t >= 0.0

func is_overview() -> bool:
	return not companion

## Where Asa sits on screen relative to the view centre, as a fraction of the view size.
func follow_offset_frac() -> Vector2:
	var vs := view_size()
	return (follow_point() - position) * zoom.x / vs

func _tick_follow(delta: float) -> void:
	if not companion or follow == null or not is_instance_valid(follow) or not follow.is_visible_in_tree():
		return
	if _hold_t > 0.0:
		_hold_t -= delta
		return
	if not _touches.is_empty():
		return
	var desired := clamp_pos(follow_point(), target_zoom)
	var off := (follow_point() - target_pos) * target_zoom / view_size()
	if reduced_motion:
		# no continuous motion: recentre in one step only when Asa leaves the middle 70 %
		if absf(off.x) > 0.35 or absf(off.y) > 0.35:
			target_pos = desired
			_snap()
		return
	if absf(off.x) > FOLLOW_DEAD.x or absf(off.y) > FOLLOW_DEAD.y:
		_chasing = true
	if _chasing:
		target_pos = target_pos.lerp(desired, 1.0 - exp(-FOLLOW_SMOOTH * delta))
		if target_pos.distance_to(desired) * target_zoom < FOLLOW_SETTLE_PX:
			_chasing = false

func claim_gesture() -> void:
	if not _pinching:
		_claimed = true

func _snap() -> void:
	zoom = Vector2(target_zoom, target_zoom)
	position = target_pos

## Review round R tech 2: the movie frame-diff attributes SUSTAINED camera motion (an ease, the companion
## follow, the smoothing after a zoom) from the log: while the view moves smoothly (a per-frame change far
## under a snap) a "camera_motion" mark is logged every MOTION_MARK_EVERY frames, so a long pan is a run of
## marked frames and a real snap (one big step, no motion before it) still stands out. Nothing is exempted
## by a window widened; the marks only exist while the camera is really moving.
const MOTION_MARK_EVERY := 8
const MOTION_SMOOTH_ZOOM := 0.12     # per-frame zoom change (fraction) that still counts as smooth motion
const MOTION_SMOOTH_PAN := 0.12      # per-frame pan (fraction of the view) that still counts as smooth motion
var _mo_pos := Vector2.ZERO
var _mo_zoom := 0.0
var _mo_gap := 0

func _log_motion() -> void:
	if not UiFade.log_events:
		return
	var vs := view_size()
	var dz := absf(zoom.x - _mo_zoom) / maxf(0.001, _mo_zoom) if _mo_zoom > 0.0 else 0.0
	var dp := (position - _mo_pos).length() * zoom.x / maxf(1.0, maxf(vs.x, vs.y))
	_mo_pos = position
	_mo_zoom = zoom.x
	_mo_gap -= 1
	if (dz > 0.0004 or dp > 0.0004) and dz <= MOTION_SMOOTH_ZOOM and dp <= MOTION_SMOOTH_PAN and _mo_gap <= 0:
		UiFade.mark("camera_motion")
		_mo_gap = MOTION_MARK_EVERY

func _process(delta: float) -> void:
	_process_view(delta)
	_log_motion()

func _process_view(delta: float) -> void:
	_tick_follow(delta)
	if _ease_t >= 0.0:
		_ease_t += delta
		var u := clampf(_ease_t / _ease_s, 0.0, 1.0)
		var e := u * u * (3.0 - 2.0 * u)
		var ez := lerpf(_ease_zoom, target_zoom, e)
		zoom = Vector2(ez, ez)
		position = _ease_pos.lerp(target_pos, e)
		if u >= 1.0 or not _touches.is_empty():
			_ease_t = -1.0
			# review round P leftover: the 0.6 s ease ends ~18 frames after enter_overview /
			# start_ease (the r16 movie jumps sat 13-17 frames after the start mark, just
			# outside the ±12 window). Log the frame the settle actually ends; don't widen the window.
			if u >= 1.0:
				UiFade.mark("camera_settle")
		return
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
		if event.button_index in [MOUSE_BUTTON_WHEEL_UP, MOUSE_BUTTON_WHEEL_DOWN] and event.pressed:
			_hold_t = USER_HOLD_S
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
				_note_tap(p)
			else:
				room.emit_pointer("released", p)
		if _touches.is_empty():
			_pinching = false

func _note_tap(p: Vector2) -> void:
	var now := Time.get_ticks_msec()
	if now - _last_tap_ms <= int(DOUBLE_TAP_S * 1000.0) and p.distance_to(_last_tap_pos) <= DOUBLE_TAP_PX:
		_last_tap_ms = -100000
		double_tapped.emit(p)
		return
	_last_tap_ms = now
	_last_tap_pos = p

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
		_hold_t = USER_HOLD_S
		_snap()  # fingers already move smoothly; follow them 1:1
		return
	if not _moved and p.distance_to(_press_pos) > SLOP_PX:
		_moved = true
	if not _moved:
		return
	if _claimed:
		if room: room.emit_pointer("dragged", p)
		return
	auto_fit = false
	_hold_t = USER_HOLD_S
	target_pos = clamp_pos(target_pos - (p - prev) / target_zoom, target_zoom)
	position = target_pos
