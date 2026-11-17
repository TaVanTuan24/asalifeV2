## Procedural "room is alive" overlays that need no new Asa art: clock hands, window
## light shafts, a tiny curtain sway, and tap reactions on clock / lamp / plant / window.
class_name RoomLife
extends Node2D

const FACE := Color(0.91, 0.66, 0.56, 1.0)
const HAND := Color(0.42, 0.22, 0.22, 1.0)
const HUB := Color(0.55, 0.30, 0.28, 1.0)
# Sprite-local face centre (px) for clock_round, rotation 0 and 1.
const CLOCK_FACE := [Vector2(33, -106), Vector2(-34, -106)]
const CLOCK_RADIUS := 16.5

var room: AsaRoom = null
var reduced_motion := false
var lighting := "DAY"
var clock_hour := 12
var locale := "vi"
var _t := 0.0
var _clocks: Array = []   # {node, furniture}
var _shafts: Array = []
var _curtains: Array = []

func setup(p_room: AsaRoom) -> void:
	room = p_room
	rebuild()

func set_ambient(period: String, hour: int, p_reduced: bool, p_locale := locale) -> void:
	lighting = period.to_upper() if period != "" else lighting
	if hour >= 0:
		clock_hour = hour
	reduced_motion = p_reduced
	locale = p_locale
	rebuild()

func _process(delta: float) -> void:
	if reduced_motion:
		return
	_t += delta
	_sync_clocks()
	_sync_curtains()
	for s in _shafts:
		var n: Node2D = s.get("node")
		if is_instance_valid(n):
			n.queue_redraw()

func rebuild() -> void:
	_clear(_clocks)
	_clear(_shafts)
	_curtains.clear()
	if room == null:
		return
	for n in room.placement_nodes():
		if not (n is FurnitureNode):
			continue
		var fid := str(n.furniture_id)
		if fid.begins_with("clock"):
			_attach_clock(n)
		elif fid.begins_with("window"):
			_attach_shaft(n)
			if fid.begins_with("window_curtain"):
				_curtains.append(n)
	_sync_clocks()
	_sync_curtains()

func tap(fid: String, hour := clock_hour) -> String:
	var id := fid.to_lower()
	var en := locale.begins_with("en")
	if id.begins_with("clock"):
		var h := posmod(hour, 24)
		return ("It's %d:00." % h) if en else ("Bây giờ là %d giờ." % h)
	if id.begins_with("lamp"):
		return "So warm." if en else "Ấm quá đi."
	if id.begins_with("plant"):
		return "The plant looks happy." if en else "Cây xanh tươi quá."
	if id.begins_with("window"):
		return "Nice light today." if en else "Ánh sáng đẹp quá."
	return ""

static func hand_angles(hour: int, minute: int, second := 0) -> Vector2:
	# 0 rad = 12 o'clock (up). Clockwise.
	var m := float(minute) + float(second) / 60.0
	var h := float(posmod(hour, 12)) + m / 60.0
	var hour_a := deg_to_rad(-90.0 + h * 30.0)
	var min_a := deg_to_rad(-90.0 + m * 6.0)
	return Vector2(hour_a, min_a)

func _now_hm() -> Vector2i:
	var now: Dictionary = Time.get_time_dict_from_system()
	return Vector2i(clock_hour if clock_hour >= 0 else int(now.get("hour", 12)), int(now.get("minute", 0)))

func _attach_clock(furn: FurnitureNode) -> void:
	if furn.get_node_or_null("ClockHands") != null:
		furn.get_node("ClockHands").queue_free()
	var n := Node2D.new()
	n.name = "ClockHands"
	n.z_as_relative = true
	n.z_index = 2
	furn.add_child(n)
	var life := self
	var host := furn
	n.draw.connect(func():
		life._draw_clock(n, host))
	_clocks.append({"node": n, "furniture": furn})

func _draw_clock(n: Node2D, furn: FurnitureNode) -> void:
	var rot := furn.rotation_q & 1
	var c: Vector2 = CLOCK_FACE[rot]
	var hm := _now_hm()
	var ang := hand_angles(hm.x, hm.y)
	n.draw_circle(c, CLOCK_RADIUS, FACE)
	var hour_end := c + Vector2.from_angle(ang.x) * 9.0
	var min_end := c + Vector2.from_angle(ang.y) * 13.0
	n.draw_line(c, hour_end, HAND, 2.4, true)
	n.draw_line(c, min_end, HAND, 1.6, true)
	n.draw_circle(c, 2.2, HUB)

func _sync_clocks() -> void:
	for g in _clocks:
		var n: Node2D = g["node"]
		if is_instance_valid(n):
			n.queue_redraw()

func _attach_shaft(furn: FurnitureNode) -> void:
	if furn.get_node_or_null("LightShaft") != null:
		furn.get_node("LightShaft").queue_free()
	var n := Node2D.new()
	n.name = "LightShaft"
	n.z_as_relative = true
	n.z_index = -1  # sit under the window frame, over the floor/wall
	furn.add_child(n)
	var life := self
	var host := furn
	n.draw.connect(func():
		life._draw_shaft(n, host))
	n.queue_redraw()
	_shafts.append({"node": n, "furniture": furn})

func _shaft_color() -> Color:
	match lighting:
		"DAWN":
			return Color(1.0, 0.82, 0.58, 0.20)
		"DUSK":
			return Color(1.0, 0.58, 0.28, 0.15)
		"NIGHT":
			return Color(0.55, 0.68, 1.0, 0.08)
		_:
			return Color(1.0, 0.95, 0.72, 0.18)

func _draw_shaft(n: Node2D, furn: FurnitureNode) -> void:
	var left := (furn.rotation_q & 1) == 1
	var dir := Iso.grid_to_local(Vector2(3.6, 0) if left else Vector2(0, 3.6))
	var side := Iso.grid_to_local(Vector2(0, 0.45) if left else Vector2(0.45, 0))
	var pulse := 1.0 if reduced_motion else 1.0 + 0.08 * sin(_t * 0.7)
	var col := _shaft_color()
	col.a *= pulse
	# Origin near the painted glass (up from the tile top along the wall).
	var origin := Vector2(0, -88)
	var tip := origin + dir
	var pts := PackedVector2Array([origin - side, origin + side, tip + side * 1.6, tip - side * 1.6])
	n.draw_colored_polygon(pts, col)

func _sync_curtains() -> void:
	var sway := 0.0 if reduced_motion else sin(_t * 1.15) * 1.4
	for n in _curtains:
		if n is FurnitureNode and is_instance_valid(n):
			n.life_offset = Vector2(sway, 0)
			n.queue_redraw()

func _clear(arr: Array) -> void:
	for g in arr:
		var n = g.get("node")
		if is_instance_valid(n):
			n.queue_free()
	arr.clear()
