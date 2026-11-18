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
var _plants: Array = []    # FurnitureNode, gentle skew sway (G2)
var _steam: Array = []     # {node, furniture, cup}
var _screens: Array = []   # {node, furniture} TV glow
var _radios: Array = []    # {node, furniture} floating notes
var on_state := {}         # placementId -> bool for TV / radio (session only)
var ambient = null         # RoomAmbient (lamp toggles); set by main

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
	_sync_plants()
	for arr in [_steam, _screens, _radios]:
		for g in arr:
			var gn: Node2D = g.get("node")
			if is_instance_valid(gn):
				gn.queue_redraw()
	for s in _shafts:
		var n: Node2D = s.get("node")
		if is_instance_valid(n):
			n.queue_redraw()

func rebuild() -> void:
	_clear(_clocks)
	_clear(_shafts)
	_clear(_steam)
	_clear(_screens)
	_clear(_radios)
	for pn in _plants:
		if is_instance_valid(pn):
			pn.skew = 0.0
	_plants.clear()
	_curtains.clear()
	if room == null:
		return
	var has_surface := {}
	for n in room.placement_nodes():
		if n is FurnitureNode and n.layer == "SURFACE":
			has_surface[str(n.placement.get("parentId", ""))] = true
	for n in room.placement_nodes():
		if not (n is FurnitureNode):
			continue
		var fid := str(n.furniture_id)
		if fid.begins_with("plant"):
			_plants.append(n)
		elif fid.begins_with("table_coffee") and not has_surface.has(str(n.placement_id)):
			_attach_overlay(n, _steam, "TeaCup", true)
		elif fid.begins_with("coffee_machine") or fid.begins_with("kitchen_stove"):
			_attach_overlay(n, _steam, "Steam", false)
		elif fid.begins_with("tv"):
			_attach_overlay(n, _screens, "Screen", false)
		elif fid.begins_with("radio"):
			_attach_overlay(n, _radios, "Notes", false)
		if fid.begins_with("clock"):
			_attach_clock(n)
		elif fid.begins_with("window"):
			if _shafts_enabled():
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

func shafts_enabled() -> bool:
	return lighting in ["DAY", "DAWN", "DUSK"]

func _shafts_enabled() -> bool:
	return shafts_enabled()

func _attach_shaft(furn: FurnitureNode) -> void:
	var parent: Node2D = room.floor_decals if room != null and room.floor_decals != null else furn
	var n := Node2D.new()
	n.name = "LightShaft_" + furn.placement_id.validate_node_name()
	n.z_as_relative = true
	n.z_index = 12
	parent.add_child(n)
	var life := self
	var host := furn
	n.draw.connect(func():
		life._draw_shaft(n, host))
	n.queue_redraw()
	_shafts.append({"node": n, "furniture": furn})

func _shaft_color() -> Color:
	match lighting:
		"DAWN":
			return Color(1.0, 0.78, 0.52, 1.0)
		"DUSK":
			return Color(1.0, 0.55, 0.28, 1.0)
		_:
			return Color(1.0, 0.93, 0.65, 1.0)

func _draw_shaft(n: Node2D, furn: FurnitureNode) -> void:
	if not _shafts_enabled() or not is_instance_valid(furn) or not is_instance_valid(n):
		return
	var left := (furn.rotation_q & 1) == 1
	var dir := Iso.grid_to_local(Vector2(5.0, 0) if left else Vector2(0, 5.0))
	var side := Iso.grid_to_local(Vector2(0, 0.55) if left else Vector2(0.55, 0))
	var pulse := 1.0 if reduced_motion else 1.0 + 0.10 * sin(_t * 0.7)
	var origin := n.to_local(furn.to_global(Vector2(0, -96)))
	var tip := origin + dir
	var mid := origin + dir * 0.72
	var base := _shaft_color()
	# Soft volumetric beam (narrow at the glass, wide on the floor).
	var beam := base
	beam.a = 0.16 * pulse
	n.draw_colored_polygon(PackedVector2Array([
		origin - side * 0.45, origin + side * 0.45,
		tip + side * 2.1, tip - side * 2.1
	]), beam)
	var core := base
	core.a = 0.22 * pulse
	n.draw_colored_polygon(PackedVector2Array([
		origin - side * 0.22, origin + side * 0.22,
		mid + side * 1.15, mid - side * 1.15
	]), core)
	# Floor pool — the clearly visible warm patch in front of the window.
	var pool := base
	pool.a = 0.20 * pulse
	n.draw_colored_polygon(PackedVector2Array([
		mid - side * 1.5, mid + side * 1.5,
		tip + side * 2.4, tip - side * 2.4
	]), pool)
	# Dust motes drifting in the beam (G2); still with reduced motion.
	for i in 9:
		var k := fmod(i * 0.137 + (0.0 if reduced_motion else _t * 0.04), 1.0)
		var w := sin(i * 2.3 + (0.0 if reduced_motion else _t * 0.6)) * (0.4 + k * 1.3)
		var mp := origin.lerp(tip, k) + side * w + Vector2(0, -6.0 - 10.0 * sin(i * 1.1))
		n.draw_circle(mp, 1.4 + (i % 3) * 0.5, Color(1, 0.98, 0.88, 0.55 * (1.0 - absf(k - 0.5))))

## Tap on a placement (G2): returns {id, text, toggled?}; lamps / TV / radio toggle.
func tap_placement(n: FurnitureNode) -> Dictionary:
	if n == null:
		return {}
	var fid := str(n.furniture_id).to_lower()
	var pid := str(n.placement_id)
	var en := locale.begins_with("en")
	if fid.begins_with("lamp"):
		var now_on := true
		if ambient != null and ambient.has_method("toggle_lamp"):
			now_on = ambient.toggle_lamp(pid)
		return _line("tap_lamp_on" if now_on else "tap_lamp_off", en, {"toggled": true, "on": now_on})
	if fid.begins_with("tv") or fid.begins_with("radio"):
		var on := not bool(on_state.get(pid, false))
		on_state[pid] = on
		var kind := "tv" if fid.begins_with("tv") else "radio"
		return _line("tap_%s_%s" % [kind, "on" if on else "off"], en, {"toggled": true, "on": on})
	if fid.begins_with("table_coffee") or fid.begins_with("coffee_machine"):
		return _line("tap_tea", en)
	if fid.begins_with("plant"):
		return _line("tap_plant", en)
	if fid.begins_with("books") or fid.begins_with("bookshelf"):
		return _line("tap_books", en)
	if fid.begins_with("teddy"):
		return _line("tap_teddy", en)
	if fid.begins_with("kitchen_stove") or fid.begins_with("kitchen_cabinet"):
		return _line("cook", en)
	var txt := tap(fid)
	return {"id": "", "text": txt} if txt != "" else {}

func _line(pool_name: String, en: bool, extra := {}) -> Dictionary:
	var l := AsaLines.say(pool_name, en)
	l.merge(extra, true)
	return l

func is_on(placement_id: String) -> bool:
	return bool(on_state.get(placement_id, false))

func _attach_overlay(furn: FurnitureNode, into: Array, kind: String, cup: bool) -> void:
	var n := Node2D.new()
	n.name = kind
	n.z_as_relative = true
	n.z_index = 0  # child draws after its furniture; never lifts above Asa / neighbours
	furn.add_child(n)
	var life := self
	var host := furn
	n.draw.connect(func():
		life._draw_overlay(n, host, kind))
	n.queue_redraw()
	into.append({"node": n, "furniture": furn, "cup": cup})

## Sprite-local top-centre of the furniture footprint (surface height from the manifest).
func _top_center(furn: FurnitureNode, extra_up := 0.0) -> Vector2:
	var c := Vector2(furn.tile_rect.get_center()) - Vector2(furn.pos)
	return Iso.grid_to_local(c) - Vector2(0, furn.surface_height() + extra_up)

func _draw_overlay(n: Node2D, furn: FurnitureNode, kind: String) -> void:
	if not is_instance_valid(furn):
		return
	match kind:
		"TeaCup":
			var top := _top_center(furn) + Vector2(-4, 34)  # painted table top sits ~1 tile-half below surfaceHeightPx
			# cream teacup with a pink rim on a saucer (procedural, not Asa art), ~2x tile detail scale
			_ellipse(n, top + Vector2(0, 3), Vector2(17, 6.5), Color(0.55, 0.36, 0.30, 0.25))
			_ellipse(n, top + Vector2(0, 1), Vector2(16, 6), Color(0.97, 0.91, 0.87))
			n.draw_rect(Rect2(top + Vector2(-9, -14), Vector2(18, 14)), Color(1.0, 0.97, 0.94))
			_ellipse(n, top, Vector2(9, 3.4), Color(1.0, 0.97, 0.94))
			_ellipse(n, top + Vector2(0, -14), Vector2(9, 3.4), Color(0.92, 0.62, 0.66))
			_ellipse(n, top + Vector2(0, -14), Vector2(7.4, 2.6), Color(0.66, 0.42, 0.30))
			n.draw_arc(top + Vector2(10, -8), 4.4, -PI * 0.5, PI * 0.5, 10, Color(0.92, 0.62, 0.66), 2.4)
			_draw_steam(n, top + Vector2(0, -18), 1.6)
		"Steam":
			_draw_steam(n, _top_center(furn, 18.0), 1.2)
		"Screen":
			if not is_on(str(furn.placement_id)):
				return
			var c := _sprite_center(furn, 0.18)
			var f := 0.0 if reduced_motion else 0.18 * sin(_t * 9.0) + 0.10 * sin(_t * 23.0)
			var add := Color(0.62, 0.82, 1.0, 0.34 + f * 0.4)
			_ellipse(n, c, Vector2(26, 18), add)
			_ellipse(n, c, Vector2(14, 10), Color(0.85, 0.94, 1.0, 0.30 + f * 0.3))
			var floor_c := Iso.grid_to_local(Vector2(furn.tile_rect.get_center()) - Vector2(furn.pos) + Vector2(Iso.facing_vector(["E", "S", "W", "N"][furn.rotation_q])) * 0.9)
			_ellipse(n, floor_c, Vector2(52, 22), Color(0.55, 0.75, 1.0, 0.14 + f * 0.15))
		"Notes":
			if not is_on(str(furn.placement_id)):
				return
			var base := _sprite_center(furn, 0.0) + Vector2(0, -30)
			for i in 3:
				var ph := fmod(_t * 0.45 + i / 3.0, 1.0) if not reduced_motion else i / 3.0
				var p := base + Vector2(sin(ph * TAU + i) * 10.0 + i * 6.0 - 6.0, -ph * 46.0)
				var a := 1.0 - ph
				var col := Color(0.62, 0.40, 0.68, a)
				n.draw_circle(p, 5.0, col)
				n.draw_line(p + Vector2(4.4, 0), p + Vector2(4.4, -15), col, 2.4)
				n.draw_line(p + Vector2(4.4, -15), p + Vector2(10, -12), col, 2.4)

## Centre of the drawn sprite (from the manifest frame), raised by [up] x its height.
func _sprite_center(furn: FurnitureNode, up := 0.0) -> Vector2:
	if not furn.uses_sprite():
		return _top_center(furn)
	var reg: Rect2 = furn.frame["region"]
	var tl: Vector2 = -furn.frame["anchor"]
	return tl + reg.size * 0.5 - Vector2(0, reg.size.y * up)

func _draw_steam(n: Node2D, at: Vector2, scale_k: float) -> void:
	for i in 3:
		var ph := fmod(_t * 0.35 + i / 3.0, 1.0) if not reduced_motion else (i + 0.5) / 3.0
		var pts := PackedVector2Array()
		for k in 7:
			var y := -float(k) * 5.0 * scale_k - ph * 16.0 * scale_k
			var x := sin(float(k) * 0.9 + _t * 2.0 + i * 2.0) * 3.0 * scale_k + (i - 1) * 4.5 * scale_k
			pts.append(at + Vector2(x, y))
		var a := 0.55 * (1.0 - ph)
		n.draw_polyline(pts, Color(1, 1, 1, a), 2.2 * scale_k, true)

func _ellipse(n: Node2D, c: Vector2, r: Vector2, col: Color) -> void:
	var pts := PackedVector2Array()
	for i in 18:
		var a := TAU * i / 18.0
		pts.append(c + Vector2(cos(a) * r.x, sin(a) * r.y))
	n.draw_colored_polygon(pts, col)

## Plants sway a little from their pot (skew keeps the pot planted). Frozen with reduced motion.
func _sync_plants() -> void:
	for i in _plants.size():
		var n = _plants[i]
		if n is FurnitureNode and is_instance_valid(n):
			n.skew = 0.0 if reduced_motion else sin(_t * 1.3 + i * 1.7) * 0.035

func plant_count() -> int:
	return _plants.size()

func overlay_count(kind: String) -> int:
	match kind:
		"steam":
			return _steam.size()
		"screen":
			return _screens.size()
		"radio":
			return _radios.size()
	return 0

func _sync_curtains() -> void:
	var sway := 0.0 if reduced_motion else sin(_t * 1.15) * 3.2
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
