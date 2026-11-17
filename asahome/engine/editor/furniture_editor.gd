## Furniture editor (Agent 04). Lives under Room/EditorOverlay (scene API §1), created by AsaHomeMain.
## Touch UX: long-press a placed item to pick it up and drag it (camera gesture claimed), tap to select,
## big Rotate / Store / Cancel / Place buttons, Arrange|Done toggle, optional inventory tray.
## Ghost preview (green = HomeGridRules says ok, red = rejected, grey pulsing = waiting for Kotlin).
## Never mutates HomeSceneState: only request.* out, authoritative request.result + scene.patch in.
class_name FurnitureEditor
extends Node2D

const LONG_PRESS_S := 0.45
const SLOP_PX := 14.0
const GRAB_TOL := 0.6            # tiles around the ghost that start a ghost drag
const TOAST_S := 2.0

const C_OK := Color(0.45, 0.86, 0.6)
const C_BAD := Color(0.96, 0.42, 0.5)
const C_WAIT := Color(0.75, 0.72, 0.8)
const C_GRID := Color(0.55, 0.42, 0.62, 0.18)

var main: AsaHomeMain = null
var room: AsaRoom = null
var session: FurnitureEditorSession
var hud: FurnitureEditorHud

var dragging := false
var _press := {}                 # {pos: Vector2, pid: String, t: float}
var _grab := Vector2.ZERO        # ghost origin - finger grid (floor) / x: along offset (wall)
var _tapped_pid := ""
var _dimmed: Node2D = null
var _pulse := 0.0
var _toast_t := 0.0
var _touch_count := 0

func setup(p_main: AsaHomeMain) -> void:
	main = p_main
	room = main.room
	name = "FurnitureEditor"
	session = FurnitureEditorSession.new(main.state)
	session.sender = func(type: String, payload: Dictionary) -> String: return main.send_request(type, payload)
	session.meta_lookup = func(fid: String) -> Dictionary: return room.assets.furniture_meta(fid)
	session.changed.connect(_on_session_changed)
	hud = FurnitureEditorHud.new()
	hud.name = "EditorHud"
	add_child(hud)
	hud.rotate_pressed.connect(func():
		session.rotate()
		if main != null and main.home_sfx != null:
			main.home_sfx.play("click")
	)
	hud.confirm_pressed.connect(func():
		var op := session.confirm()
		if main != null and main.home_sfx != null:
			main.home_sfx.play("place" if op != "" else "error", 12 if op != "" else 20)
	)
	hud.cancel_pressed.connect(func(): session.cancel())
	hud.remove_pressed.connect(func(): session.remove_selected())
	hud.toggle_pressed.connect(toggle_edit)
	hud.add_pressed.connect(func():
		# Stay in the room: open the in-engine Kho đồ. Place still goes through Kotlin (PLACE_FURNITURE).
		if main != null and main.has_method("toggle_inventory"):
			main.toggle_inventory()
	)
	hud.inventory_picked.connect(func(fid: String): session.begin_place(fid))
	main.edit_mode_changed.connect(func(p: Dictionary): session.apply_edit_mode(p))
	main.request_result.connect(_on_result)
	main.host_hello.connect(func(p: Dictionary):
		hud.set_locale(str(p.get("locale", "vi")))
		_refresh_hud())
	room.scene_loaded.connect(func(_h, _r): session.on_scene_changed())
	room.scene_patched.connect(func(_r, _u, _x): session.on_scene_changed())
	room.pointer_pressed.connect(_on_pointer_pressed)
	room.pointer_dragged.connect(_on_pointer_dragged)
	room.pointer_released.connect(_on_pointer_released)
	room.placement_tapped.connect(func(pid: String, _t: Vector2i, _vp := Vector2.ZERO): _tapped_pid = pid)
	room.tile_tapped.connect(_on_tile_tapped)
	_refresh_hud()

## In-engine Sắp xếp/Xong toggle. Goes through AsaHomeMain.edit_mode_changed (same signal as host edit.mode)
## so every layer agrees: the session enters/exits via its handler and AsaController (Agent 05) idles/ignores taps.
func toggle_edit() -> void:
	main.edit_mode_changed.emit({"enabled": not session.enabled, "source": "engine"})

# ---------------------------------------------------------------- bridge

func _on_result(p: Dictionary) -> void:
	var r := session.on_result(p)
	if r == "resync":
		_resync("stale_revision")

func _resync(reason: String) -> void:
	main.client.send(BridgeProtocol.make("request.resync", {"reason": reason}))

func _on_session_changed() -> void:
	_update_dim()
	if session.last_success != "":
		_toast_t = TOAST_S
	if not session.has_ghost():
		dragging = false
	_refresh_hud()
	queue_redraw()

func _refresh_hud() -> void:
	if hud != null and hud.root != null:
		hud.refresh(session, display_name)

func display_name(fid: String) -> String:
	var m := room.assets.furniture_meta(fid)
	var key := "nameEn" if hud.strings.table == EditorStrings.EN else "nameVi"
	return str(m.get(key, m.get("nameVi", fid)))

## The authoritative node stays where Kotlin put it; while moving it is only dimmed (visual).
func _update_dim() -> void:
	var target: Node2D = null
	if session.has_ghost() and session.ghost["mode"] == FurnitureEditorSession.MODE_MOVE:
		target = room.placement_node(str(session.ghost["placementId"]))
	if _dimmed != null and is_instance_valid(_dimmed) and _dimmed != target:
		_dimmed.modulate = Color.WHITE
		if _dimmed.has_method("set_highlight"):
			_dimmed.set_highlight("")
	_dimmed = target
	if target != null:
		target.modulate = Color(1, 1, 1, 0.35)

# ---------------------------------------------------------------- input

func _input(event: InputEvent) -> void:
	# observe only (never consumed): cancels a long-press when the finger moves or a 2nd finger lands
	if event is InputEventScreenTouch:
		_touch_count = maxi(0, _touch_count + (1 if event.pressed else -1))
		if event.pressed and event.index > 0:
			_press = {}
			dragging = false
	elif event is InputEventScreenDrag or (event is InputEventMouseMotion and event.device != InputEvent.DEVICE_ID_EMULATION):
		if not _press.is_empty() and (event.position as Vector2).distance_to(_press["pos"]) > SLOP_PX:
			_press = {}

func _on_pointer_pressed(_tile: Vector2i, vp: Vector2) -> void:
	_press = {}
	if hud.blocks(vp) or not session.enabled or session.is_pending():
		return
	var g := room.viewport_to_grid(vp)
	if session.has_ghost() and near_ghost(g):
		main.camera.claim_gesture()
		start_drag(g)
		return
	var pid := placement_under(vp)
	if pid != "":
		_press = {"pos": vp, "pid": pid, "t": 0.0}

func _on_pointer_dragged(_tile: Vector2i, vp: Vector2) -> void:
	if dragging:
		drag_to(room.viewport_to_grid(vp))

func _on_pointer_released(_tile: Vector2i, vp: Vector2) -> void:
	if dragging:
		drag_to(room.viewport_to_grid(vp))
		dragging = false
	_press = {}

func _on_tile_tapped(tile: Vector2i, vp: Vector2) -> void:
	var pid := _tapped_pid
	_tapped_pid = ""
	if hud.blocks(vp) or not session.enabled or session.is_pending():
		return
	var g := room.viewport_to_grid(vp)
	var just_selected: bool = session.has_ghost() and session.ghost["mode"] == FurnitureEditorSession.MODE_MOVE \
		and bool(session.validation.get("unchanged", false))
	if pid != "" and (not session.has_ghost() or (just_selected and pid != str(session.ghost["placementId"]))):
		session.begin_move(pid)   # select another item (current selection was not moved yet)
	elif session.has_ghost() and near_ghost(g):
		return
	elif session.has_ghost():
		_grab = Vector2.ZERO
		drag_to(Vector2(tile) if session.ghost_layer() != "WALL" else g)

## Long-press timer fired: pick the item up and keep dragging with the same finger.
func pick_up(pid: String, vp: Vector2) -> bool:
	_press = {}
	if not session.begin_move(pid):
		return false
	main.camera.claim_gesture()
	start_drag(room.viewport_to_grid(vp))
	if OS.has_feature("mobile"):
		Input.vibrate_handheld(25)
	return true

func placement_under(vp: Vector2) -> String:
	var pid := room.placement_at(room.viewport_to_tile(vp))
	if pid == "" and room.has_method("_wall_item_at"):
		pid = room._wall_item_at(vp)
	return pid

# ---------------------------------------------------------------- ghost geometry

static func wall_side(g: Vector2) -> int:
	return 0 if g.x >= g.y else 1          # rot 0 = y==0 wall (screen NE), rot 1 = x==0 wall (NW)

static func wall_along(g: Vector2, rot: int) -> float:
	return g.x - g.y if rot == 0 else g.y - g.x   # projects floor or wall-face points onto the wall

func near_ghost(g: Vector2) -> bool:
	if not session.has_ghost():
		return false
	var p: Vector2i = session.ghost["pos"]
	var rot := int(session.ghost["rotation"])
	var s := HomeGridRules.rotated_size(session.ghost_def(), rot)
	if session.ghost_layer() == "WALL":
		var along := wall_along(g, rot)
		var k := p.x if rot == 0 else p.y
		var w := s.x if rot == 0 else s.y
		return wall_side(g) == rot and along >= k - GRAB_TOL and along <= k + w + GRAB_TOL and minf(g.x, g.y) < 1.5
	return Rect2(Vector2(p) - Vector2(GRAB_TOL, GRAB_TOL), Vector2(s) + Vector2(2 * GRAB_TOL, 2 * GRAB_TOL)).has_point(g)

func start_drag(g: Vector2) -> void:
	dragging = true
	var p: Vector2i = session.ghost["pos"]
	if session.ghost_layer() == "WALL":
		var rot := int(session.ghost["rotation"])
		_grab = Vector2(float(p.x if rot == 0 else p.y) - wall_along(g, rot), 0)
	else:
		_grab = Vector2(p) - g

## Snap the ghost to the grid under finger grid point g (float), clamped inside the room.
func drag_to(g: Vector2) -> void:
	if not session.has_ghost() or session.is_pending():
		return
	var def := session.ghost_def()
	var size := HomeGridRules.room_size(session.room_def())
	var rot := int(session.ghost["rotation"])
	if session.ghost_layer() == "WALL":
		var side := wall_side(g)
		if FurnitureEditorSession.allowed_rotations(def).has(side):
			rot = side
		var s := HomeGridRules.rotated_size(def, rot)
		var limit := (size.x - s.x) if rot == 0 else (size.y - s.y)
		var k := clampi(roundi(wall_along(g, rot) + _grab.x), 0, maxi(0, limit))
		session.set_ghost(Vector2i(k, 0) if rot == 0 else Vector2i(0, k), rot)
		return
	var s2 := HomeGridRules.rotated_size(def, rot)
	var t := Vector2i(roundi(g.x + _grab.x), roundi(g.y + _grab.y))
	t.x = clampi(t.x, 0, maxi(0, size.x - s2.x))
	t.y = clampi(t.y, 0, maxi(0, size.y - s2.y))
	session.set_ghost(t, rot)

# ---------------------------------------------------------------- frame

func _process(delta: float) -> void:
	if not _press.is_empty():
		_press["t"] += delta
		if _press["t"] >= LONG_PRESS_S and _touch_count <= 1:
			pick_up(str(_press["pid"]), _press["pos"])
	var r := session.tick(delta)
	if r == "timeout":
		_resync("request_timeout")
	if session.is_pending():
		_pulse += delta
		queue_redraw()
	if _toast_t > 0.0:
		_toast_t -= delta
		if _toast_t <= 0.0 and session.last_success != "":
			session.last_success = ""
			_refresh_hud()

func ghost_color() -> Color:
	if session.is_pending():
		return C_WAIT
	return C_OK if bool(session.validation.get("ok", false)) else C_BAD

func _draw() -> void:
	if not session.enabled:
		return
	var size := room.size
	for y in size.y:
		for x in size.x:
			var d := Iso.tile_diamond(Vector2i(x, y))
			d.append(d[0])
			draw_polyline(d, C_GRID, 1.0)
	if not session.has_ghost():
		return
	var c := ghost_color()
	var a := 0.55 + 0.25 * sin(_pulse * 6.0) if session.is_pending() else 0.8
	var lift := ghost_lift()
	for cell in session.ghost_cells():
		var dia := Iso.tile_diamond(cell)
		for i in dia.size():
			dia[i] = dia[i] - Vector2(0, lift)   # SURFACE: highlight on the parent's top, not on the floor
		draw_colored_polygon(dia, Color(c, 0.35))
		dia.append(dia[0])
		draw_polyline(dia, Color(c.darkened(0.25), 0.95), 3.0, true)
	var def := session.ghost_def()
	var fid := str(session.ghost["furnitureId"])
	var key := str(def.get("spriteKey", room.assets.furniture_meta(fid).get("sprite", fid)))
	var rot := int(session.ghost["rotation"])
	var fr := room.assets.frame(key, str(rot))
	var origin := Iso.tile_top(session.ghost["pos"]) + Vector2(0, -lift)
	if not fr.is_empty():
		var reg: Rect2 = fr["region"]
		draw_texture_rect_region(fr["texture"], Rect2(origin - fr["anchor"], reg.size), reg, Color(c.lightened(0.55), a))
	else:
		_draw_placeholder(origin, c, a)

## Pixel lift of a SURFACE ghost = its parent's surfaceHeightPx (scene API §5).
func ghost_lift() -> float:
	if session.ghost_layer() == "SURFACE" and str(session.ghost.get("parentId", "")) != "":
		var pn := room.placement_node(str(session.ghost["parentId"]))
		if pn != null:
			return pn.surface_height()
	return 0.0

func _draw_placeholder(origin: Vector2, c: Color, a: float) -> void:
	var s := HomeGridRules.rotated_size(session.ghost_def(), int(session.ghost["rotation"]))
	var h := 40.0 if session.ghost_layer() != "WALL" else 0.0
	var up := Vector2(0, -h - (60.0 if session.ghost_layer() == "WALL" else 0.0))
	var pts := PackedVector2Array()
	for q in [Vector2(0, 0), Vector2(s.x, 0), Vector2(s.x, s.y), Vector2(0, s.y)]:
		pts.append(origin + Iso.grid_to_local(q) + up)
	draw_colored_polygon(pts, Color(c, a * 0.6))
	pts.append(pts[0])
	draw_polyline(pts, Color(c.darkened(0.3), a), 2.0, true)
