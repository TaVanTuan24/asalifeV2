## Procedural "room is alive" overlays that need no new Asa art: clock hands, window
## light shafts, a tiny curtain sway, and tap reactions on clock / lamp / plant / window.
class_name RoomLife
extends Node2D

const FACE := Color(0.97, 0.88, 0.74, 1.0)   # round L UX P2 3: the painted face's cream (no peach disc)
const MARK := Color(0.66, 0.36, 0.32, 1.0)
const HAND := Color(0.42, 0.22, 0.22, 1.0)
const HUB := Color(0.55, 0.30, 0.28, 1.0)
# Sprite-local face centre (px) for clock_round, rotation 0 and 1 (round L: measured from the
# painted face, the old one sat 3-6 px off).
const CLOCK_FACE := [Vector2(30.6, -99.9), Vector2(-30.4, -99.8)]
const CLOCK_RADIUS := 16.5
## Round L UX P2 3: the face lies in the wall plane, so the unit circle maps to a perspective
## ellipse: x along the wall (the iso slope), y straight down. Fitted to the painted face.
const CLOCK_U := [Vector2(20.1, 9.55), Vector2(18.12, -8.45)]
const CLOCK_V := [24.54, 22.58]

static func clock_face_xform(rot: int) -> Transform2D:
	var r := rot & 1
	return Transform2D(CLOCK_U[r], Vector2(0, CLOCK_V[r]), CLOCK_FACE[r])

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
var garden = null          # RoomGarden (in-game rain); set by main
var _glass: Array = []     # G5 {node, furniture} sky / rain painted into the window panes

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
	_sync_rain_windows()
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
	for g in _glass:
		var gn: Node2D = g.get("node")
		if is_instance_valid(gn):
			gn.queue_redraw()

func rebuild() -> void:
	_clear(_clocks)
	_clear(_shafts)
	_clear(_steam)
	_clear(_screens)
	_clear(_radios)
	_clear(_glass)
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
			_attach_glass(n)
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
	var now: Dictionary = HomeClock.time_dict()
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
	var hm := _now_hm()
	var ang := hand_angles(hm.x, hm.y)
	# a fresh face over the painted one (its hands show a fixed 10:10), drawn in the wall plane
	n.draw_set_transform_matrix(clock_face_xform(rot))
	n.draw_circle(Vector2.ZERO, 0.97, Color(FACE, 0.45))   # soft edge into the painted rim
	n.draw_circle(Vector2.ZERO, 0.92, FACE)
	for k in 12:
		n.draw_circle(Vector2.from_angle(TAU * k / 12.0) * 0.78, 0.06, MARK)
	n.draw_line(Vector2.ZERO, Vector2.from_angle(ang.x) * 0.48, HAND, 0.11, true)
	n.draw_line(Vector2.ZERO, Vector2.from_angle(ang.y) * 0.68, HAND, 0.07, true)
	n.draw_circle(Vector2.ZERO, 0.09, HUB)
	n.draw_set_transform_matrix(Transform2D.IDENTITY)

func _sync_clocks() -> void:
	for g in _clocks:
		var n: Node2D = g["node"]
		if is_instance_valid(n):
			n.queue_redraw()

func shafts_enabled() -> bool:
	return lighting in ["DAY", "DAWN", "DUSK"]

## Round H UX 2: a rainy day keeps a dim, cool window shaft (a third of the sunny one).
const RAIN_SHAFT := 0.32
func shaft_strength() -> float:
	return RAIN_SHAFT if raining() else 1.0

## In-game rain of the garden (the island weather; there is no real weather source on device).
func raining() -> bool:
	# review r4: the game weather (Kotlin's life.weather / the shared date hash), reduced motion or not
	return garden != null and garden.has_method("rain_today") and garden.rain_today()

# ---------------------------------------------------------------- G5 window view

## Sky colours seen through the glass: [top, bottom] per lighting; rain greys them.
const SKY := {
	"DAWN": [Color(0.98, 0.74, 0.62), Color(1.0, 0.88, 0.70)],
	"DAY": [Color(0.55, 0.78, 0.98), Color(0.82, 0.93, 1.0)],
	"DUSK": [Color(0.86, 0.48, 0.42), Color(1.0, 0.72, 0.46)],
	"NIGHT": [Color(0.10, 0.13, 0.30), Color(0.20, 0.22, 0.42)],
}
const SKY_RAIN := [Color(0.52, 0.58, 0.66), Color(0.70, 0.74, 0.80)]
const GLASS_ALPHA := 0.62

var rain_clouds_drawn := 0     # tests: rain cloud banks drawn in the panes

func glass_count() -> int:
	return _glass.size()

## Panes of [furn] in its own local space (sprite frame minus anchor, plus the curtain sway).
static func glass_panes(furn: FurnitureNode) -> Array:
	if furn == null or not furn.uses_sprite():
		return []
	var key := str(furn.meta.get("sprite", furn.furniture_id))
	if not WindowGlass.PANES.has(key):
		key = str(furn.furniture_id)
	if not WindowGlass.PANES.has(key):
		return []
	var frames: Dictionary = WindowGlass.PANES[key]
	var fk := str(furn.rotation_q)
	if not frames.has(fk):
		fk = "0"
	var off: Vector2 = -Vector2(furn.frame["anchor"]) + furn.life_offset
	var out: Array = []
	for pane in frames[fk]:
		var pts := PackedVector2Array()
		for v in pane:
			pts.append(Vector2(v) + off)
		out.append(pts)
	return out

func sky_colors() -> Array:
	if raining():
		return SKY_RAIN
	var l := lighting if SKY.has(lighting) else ("NIGHT" if lighting.begins_with("NIGHT") else "DAY")
	return SKY[l]

func _attach_glass(furn: FurnitureNode) -> void:
	if glass_panes(furn).is_empty():
		return
	var n := Node2D.new()
	n.name = "Glass"
	furn.add_child(n)   # drawn right after the window sprite, under the frame-free panes only
	var life := self
	var host := furn
	n.draw.connect(func():
		life._draw_glass(n, host))
	n.queue_redraw()
	_glass.append({"node": n, "furniture": furn})

## Round I art: while it rains, the rain-window v2 frames replace the atlas frames (and back).
var rain_art_windows := 0      # tests: windows showing the painted rain frame
var rain_glass_drawn := 0      # tests: rain-on-glass overlay draws
var glass_skipped_rain := 0    # review round J: code glass skipped while raining (no v2 art)
var pane_clouds_drawn := 0     # tests: painted pane clouds
var rain_glass_frames := {}    # tests: loop indexes drawn
var rain_glass_mirrored := 0   # review round J T5: mirrored glass draws (rotations 2 / 3)
func _sync_rain_windows() -> void:
	var rain := raining()
	var art: RainWindowArt = RainWindowArt.get_art() if rain else null
	var n := 0
	for g in _glass:
		var furn = g.get("furniture")
		if not is_instance_valid(furn):
			continue
		var want: Texture2D = null
		if art != null and art.ok:
			var key := RainWindowArt.key_for(furn)
			if key != "" and art.has(key):
				want = art.frames[key]["tex"]
		var flip := want != null and RainWindowArt.mirrored(furn)
		if furn.frame_override != want or furn.override_flip != flip:
			furn.frame_override = want
			furn.override_flip = flip
			furn.queue_redraw()
		if want != null:
			n += 1
	rain_art_windows = n
	if not rain and RainWindowArt._cache != null:
		RainWindowArt.release_cache()   # round I TECH 3: the spell is over: forget the rain art

func _draw_glass(n: Node2D, furn: FurnitureNode) -> void:
	if not is_instance_valid(furn):
		return
	# round I art: the painted rain on glass replaces the code-drawn sky + rain while it rains
	if raining() and furn.frame_override != null:
		var art := RainWindowArt.get_art()
		var key := RainWindowArt.key_for(furn)
		if art.has(key):
			var li := RainWindowArt.loop_index(_t, reduced_motion)
			if RainWindowArt.mirrored(furn):
				n.draw_set_transform(Vector2.ZERO, 0.0, Vector2(-1, 1))
				n.draw_texture(art.glass[key]["texs"][li], art.glass[key]["offset"] + Vector2(-furn.life_offset.x, furn.life_offset.y))
				n.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
				rain_glass_mirrored += 1
			else:
				n.draw_texture(art.glass[key]["texs"][li], art.glass[key]["offset"] + furn.life_offset)
			rain_glass_drawn += 1
			rain_glass_frames[li] = true
		return
	# review round J: while it rains the code-drawn glass (sky at GLASS_ALPHA 0.62 + bands) is
	# skipped completely, so it can never sit under / over the painted rain glass, offset from it
	if raining():
		glass_skipped_rain += 1
		return
	var cols := sky_colors()
	var rain := raining()
	var night := lighting.begins_with("NIGHT")
	for pts in glass_panes(furn):
		var top := INF
		var bot := -INF
		var left := INF
		var right := -INF
		for v in pts:
			top = minf(top, v.y)
			bot = maxf(bot, v.y)
			left = minf(left, v.x)
			right = maxf(right, v.x)
		var vc := PackedColorArray()
		for v in pts:
			var k := clampf((v.y - top) / maxf(1.0, bot - top), 0.0, 1.0)
			var c: Color = (cols[0] as Color).lerp(cols[1], k)
			c.a = GLASS_ALPHA
			vc.append(c)
		n.draw_polygon(pts, vc)
		var w := right - left
		var h := bot - top
		if night and not rain:
			# two tiny stars per pane
			for i in 2:
				var sp := Vector2(left + w * (0.3 + 0.4 * i), top + h * (0.25 + 0.2 * i))
				if Geometry2D.is_point_in_polygon(sp, pts):
					n.draw_circle(sp, 0.9, Color(1, 0.96, 0.8, 0.85))
		elif not rain:
			# a soft cloud drifting across the pane (clipped to the pane by sampling)
			# round I art: the painted pane cloud (24x12, anchor [12,6]) instead of 3 circles; it
			# fades by how much of it is inside the pane (no clip on a polygon)
			var drift := 0.0 if reduced_motion else fmod(_t * 3.0, w + 30.0)
			var cc := Vector2(left - 15.0 + drift, top + h * 0.3)
			var pt := RoomSky.pane_tex(0, "sun")
			if pt != null:
				var half := Vector2(12, 6) * 0.7
				var inside := 0
				for q in [cc + Vector2(-half.x, -half.y), cc + Vector2(half.x, -half.y), cc + Vector2(half.x, half.y), cc + Vector2(-half.x, half.y), cc]:
					if Geometry2D.is_point_in_polygon(q, pts):
						inside += 1
				if inside > 0:
					n.draw_texture_rect(pt, Rect2(cc - half, half * 2.0), false, Color(1, 1, 1, 0.75 * float(inside) / 5.0))
					pane_clouds_drawn += 1
			else:
				for o in [Vector2(-5, 0), Vector2(0, -3), Vector2(5, 0)]:
					var q: Vector2 = cc + o
					if Geometry2D.is_point_in_polygon(q, pts):
						n.draw_circle(q, 4.0, Color(1, 1, 1, 0.45))
		if rain:
			# round H UX 2: a soft grey cloud band across the top of the pane (a vertical gradient,
			# no circles) and thin rivulets sliding down (no dots)
			var band := h * 0.38
			var cg := Color(0.56, 0.60, 0.67, 0.62)
			var cg0 := Color(cg.r, cg.g, cg.b, 0.0)
			var bp := PackedVector2Array()
			var bc := PackedColorArray()
			for v in pts:
				bp.append(v)
				var kk := clampf((v.y - top) / maxf(1.0, band), 0.0, 1.0)
				bc.append(cg.lerp(cg0, kk))
			n.draw_polygon(bp, bc)
			rain_clouds_drawn += 1
			var sw := maxf(0.6, ScreenLayout.dp(1.0) / maxf(0.3, n.get_global_transform_with_canvas().get_scale().x))
			for i in 5:
				var fx := fmod(i * 0.377 + 0.11, 1.0)
				var fy := fmod(i * 0.613 + (0.0 if reduced_motion else _t * (0.12 + 0.04 * (i % 3))), 1.0)
				var d := Vector2(left + w * fx, top + h * (0.2 + 0.8 * fy))
				var tail := Vector2(-0.6, -minf(h * 0.22, d.y - top))
				if not Geometry2D.is_point_in_polygon(d, pts) or not Geometry2D.is_point_in_polygon(d + tail, pts):
					continue
				n.draw_polyline_colors(PackedVector2Array([d + tail, d]), PackedColorArray([Color(0.92, 0.96, 1.0, 0.0), Color(0.94, 0.97, 1.0, 0.5)]), sw, true)
		# glint
		var g0 := Vector2(left + w * 0.18, top + h * 0.15)
		var g1 := Vector2(left + w * 0.42, top + h * 0.05)
		if Geometry2D.is_point_in_polygon(g0, pts) and Geometry2D.is_point_in_polygon(g1, pts):
			n.draw_line(g0, g1, Color(1, 1, 1, 0.35), 1.4)

## G5 sunbeam that follows the hour: long and slanted in the morning and late afternoon,
## short around noon (k = 0 at 12 h, 1 at 6 h / 18 h); skew sign flips after noon.
func beam_shape(hour := clock_hour) -> Vector2:
	var k := clampf(absf(float(hour) - 12.0) / 6.0, 0.0, 1.0)
	var length := lerpf(1.9, 3.6, k)
	var skew := clampf((float(hour) - 12.0) / 6.0, -1.0, 1.0) * 1.3
	return Vector2(length, skew)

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
	var bs := beam_shape()
	var dir := Iso.grid_to_local(Vector2(bs.x, bs.y) if left else Vector2(bs.y, bs.x))
	var side := Iso.grid_to_local(Vector2(0, 0.55) if left else Vector2(0.55, 0))
	var pulse := (1.0 if reduced_motion or raining() else 1.0 + 0.10 * sin(_t * 0.7)) * shaft_strength()
	var origin := n.to_local(furn.to_global(Vector2(0, -96)))
	var tip := n.to_local(furn.to_global(dir))   # G5: the beam lands on the floor, length / slant follow the hour
	var mid := origin + dir * 0.72
	var base := _shaft_color()
	if raining():
		base = base.lerp(Color(0.78, 0.86, 1.0), 0.65)   # grey-blue daylight, no sun
	# Soft volumetric beam (narrow at the glass, wide on the floor). Round G UX 12: every band
	# fades to nothing at its long edges and at the far end (no hard polygon edges).
	var beam := base
	beam.a = 0.16 * pulse
	_soft_quad(n, origin - side * 0.45, origin + side * 0.45, tip + side * 2.1, tip - side * 2.1, beam, 0.35)
	var core := base
	core.a = 0.22 * pulse
	_soft_quad(n, origin - side * 0.22, origin + side * 0.22, mid + side * 1.15, mid - side * 1.15, core, 0.6)
	# Floor pool — the clearly visible warm patch in front of the window (window-shaped, on the floor).
	var pool := base
	pool.a = 0.20 * pulse
	_soft_quad(n, mid - side * 1.5, mid + side * 1.5, tip + side * 2.4, tip - side * 2.4, pool, 0.2)
	var spot := base
	spot.a = 0.18 * pulse
	var along := (tip - mid) * 0.5
	_soft_quad(n, tip - side * 1.6 - along, tip + side * 1.6 - along, tip + side * 1.6 + along, tip - side * 1.6 + along, spot, 0.3)
	# Dust motes drifting in the beam (G2); still with reduced motion. None on a rainy day.
	for i in (0 if raining() else 9):
		var k := fmod(i * 0.137 + (0.0 if reduced_motion else _t * 0.04), 1.0)
		var w := sin(i * 2.3 + (0.0 if reduced_motion else _t * 0.6)) * (0.4 + k * 1.3)
		var mp := origin.lerp(tip, k) + side * w + Vector2(0, -6.0 - 10.0 * sin(i * 1.1))
		n.draw_circle(mp, 1.4 + (i % 3) * 0.5, Color(1, 0.98, 0.88, 0.55 * (1.0 - absf(k - 0.5))))

## Round G UX 12: a quad [a0 a1 b1 b0] (a = near end, b = far end) drawn as 3 lengthwise strips
## whose outer edges are transparent; the far end fades by [far_fade] (1 = to nothing).
var soft_quads := 0
func _soft_quad(n: Node2D, a0: Vector2, a1: Vector2, b1: Vector2, b0: Vector2, c: Color, far_fade := 0.3) -> void:
	soft_quads += 1
	var clear := Color(c.r, c.g, c.b, 0.0)
	var far := Color(c.r, c.g, c.b, c.a * (1.0 - far_fade))
	var far_clear := Color(c.r, c.g, c.b, 0.0)
	var ai0 := a0.lerp(a1, 0.3)
	var ai1 := a0.lerp(a1, 0.7)
	var bi0 := b0.lerp(b1, 0.3)
	var bi1 := b0.lerp(b1, 0.7)
	n.draw_polygon(PackedVector2Array([a0, ai0, bi0, b0]), PackedColorArray([clear, c, far, far_clear]))
	n.draw_polygon(PackedVector2Array([ai0, ai1, bi1, bi0]), PackedColorArray([c, c, far, far]))
	n.draw_polygon(PackedVector2Array([ai1, a1, b1, bi1]), PackedColorArray([c, clear, far_clear, far]))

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
