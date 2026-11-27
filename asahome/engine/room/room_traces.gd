## G4 life details: small procedural traces that make the room look lived in, tied to what Asa
## actually did. No art files, no Asa art, nothing sent to Kotlin, session only.
##   book     open book on the floor where she read, or on the seat cushion she sat on (20 min)
##   blanket  rumpled blanket on the bed after she slept, and every morning 5 to 11 h
##   cup      a tea cup left on the table she sipped beside (10 min; bare coffee tables already
##            show the G2 cup, so only other tables)
##   slippers by the bed whenever she is not wearing them (she wears them only in pajamas, awake)
class_name RoomTraces
extends Node

const BOOK_TIME := 1200.0
const CUP_TIME := 600.0
const BLANKET_TIME := 1800.0
const PAPER := Color(0.99, 0.96, 0.88)
const COVER := Color(0.55, 0.66, 0.86)
const INK := Color(0.42, 0.30, 0.30, 0.9)
const BLANKET := Color(0.98, 0.93, 0.86)
const BLANKET_SHADE := Color(0.86, 0.78, 0.72)
const SLIPPER := Color(1.0, 0.86, 0.90)
const SLIPPER_SOLE := Color(0.84, 0.62, 0.68)
const CUP := Color(0.98, 0.97, 0.95)
const TEA := Color(0.72, 0.46, 0.26)

var room: AsaRoom = null
var ctl = null                  # AsaController
var clock_hour := 12
var traces := {}                # kind:placementId -> {kind, node, t, placement}
var _slippers: Node2D = null

func setup(p_room: AsaRoom, p_ctl) -> void:
	room = p_room
	ctl = p_ctl
	if ctl != null and ctl.asa != null and not ctl.asa.interaction.is_connected(_on_interaction):
		ctl.asa.interaction.connect(_on_interaction)

func _process(delta: float) -> void:
	step(delta)

func step(delta: float) -> void:
	for k in traces.keys():
		var tr: Dictionary = traces[k]
		if float(tr["t"]) > 0.0:
			tr["t"] = float(tr["t"]) - delta
			if float(tr["t"]) <= 0.0:
				_drop(k)
	sync_slippers()

func has_trace(kind: String, placement_id := "") -> bool:
	for k in traces:
		if str(traces[k]["kind"]) == kind and (placement_id == "" or str(traces[k]["placement"]) == placement_id):
			return true
	return false

func count() -> int:
	return traces.size()

## Called after scene.load / patch: drop traces whose furniture is gone, seed the time-of-day ones.
func rebuild(hour := clock_hour) -> void:
	clock_hour = hour
	for k in traces.keys():
		var tr: Dictionary = traces[k]
		var furn = room.placement_node(str(tr["placement"])) if room != null else null
		# scene.load rebuilds every furniture node (old ones are only queued for deletion)
		if not is_instance_valid(tr["node"]) or tr["node"].is_queued_for_deletion():
			_drop(k)
		elif str(tr["kind"]) != "paws" and (furn == null or furn != tr.get("furn")):
			_drop(k)
	if room == null:
		return
	if hour >= 5 and hour < 11 and not _asleep():
		var bed := _first_of("SLEEP")
		if bed != null:
			add_blanket(bed, -1.0)
	if _slippers != null and (not is_instance_valid(_slippers) or _slippers.is_queued_for_deletion()):
		_slippers = null
	sync_slippers()

func clear() -> void:
	for k in traces.keys():
		_drop(k)
	if _slippers != null and is_instance_valid(_slippers):
		_slippers.queue_free()
	_slippers = null

func _on_interaction(placement_id: String, kind: String, phase: String, _reason: String) -> void:
	if phase != "FINISHED" or room == null:
		return
	var n = room.placement_node(placement_id)
	if n == null:
		return
	match kind:
		"READ":
			add_book_floor(n)
		"SIT":
			var fid := str(n.furniture_id)
			if not fid.begins_with("chair_desk") and not fid.begins_with("stool"):
				add_book_seat(n)
		"SLEEP":
			add_blanket(n, BLANKET_TIME)

## Tea sipped beside [prop] (AsaController.sip_tea).
func on_tea(prop) -> void:
	if prop == null or not (prop is FurnitureNode):
		return
	var fid := str(prop.furniture_id)
	if fid.begins_with("table_coffee") or fid.begins_with("coffee_machine"):
		return   # the G2 cup / steam is already there
	_put("cup", prop, _surface_point(prop, prop.surface_height() + 2.0), CUP_TIME, _draw_cup)

func add_book_floor(n: FurnitureNode) -> void:
	var spots := AsaSpots.world_spots(n.placement, n.def, n.meta)
	if spots.is_empty():
		return
	var tile: Vector2i = spots[0]["tile"]
	var node := Node2D.new()
	node.name = "TraceBook"
	node.position = Iso.grid_to_local(Vector2(tile) + Vector2(0.72, 0.28))
	room.floor_decals.add_child(node)
	node.z_index = 13
	node.z_as_relative = true
	_register("book", n.placement_id, node, BOOK_TIME, _draw_book, n)

## Review r2: a special care moment leaves a small trace (session only, code-drawn).
func add_moment(kind: String) -> bool:
	if room == null:
		return false
	match kind:
		"tea", "cook":
			for n in room.placement_nodes():
				if n is FurnitureNode and str(n.furniture_id).begins_with("table_") and not str(n.furniture_id).begins_with("table_coffee"):
					_put("cup", n, _surface_point(n, n.surface_height() + 2.0), CUP_TIME, _draw_cup)
					return true
		"read", "sit", "teddy":
			var b := _first_of("READ")
			if b != null:
				add_book_floor(b)
				return true
	return false

const PAW := Color(0.56, 0.38, 0.30, 0.72)
const PAW_TIME := 3600.0

## Review r2: "Lúc bạn vắng…": little paw prints from the door to [to_tile] (code-drawn).
## Review r4: one trace per away guest (cat paws, tiny bunny prints, a bird feather), tappable.
func add_paws(from_tile: Vector2i, to_tile: Vector2i, guest := "cat") -> int:
	if room == null or room.floor_decals == null:
		return 0
	var pid := "away" if guest == "cat" else "away_" + guest
	if traces.has("paws:" + pid):
		_drop("paws:" + pid)
	var node := Node2D.new()
	node.name = "TracePaws"
	room.floor_decals.add_child(node)
	node.z_index = 12
	node.z_as_relative = true
	var pts: Array = []
	var a := Vector2(from_tile) + Vector2(0.5, 0.5)
	var b := Vector2(to_tile) + Vector2(0.5, 0.5)
	var n := clampi(int(a.distance_to(b) * 2.0), 3, 14)
	for i in n:
		var u := float(i) / float(maxi(1, n - 1))
		var side := 0.12 if i % 2 == 0 else -0.12
		var dir := (b - a).normalized()
		var g := a.lerp(b, u) + Vector2(-dir.y, dir.x) * side
		pts.append(Iso.grid_to_local(g))
	node.set_meta("pts", pts)
	node.set_meta("guest", guest)
	_register("paws", pid, node, PAW_TIME, _draw_paws, null)
	return pts.size()

## Review r4: a blue feather the bird left near the door.
func add_feather(tile: Vector2i) -> void:
	if room == null or room.floor_decals == null:
		return
	if traces.has("feather:away"):
		_drop("feather:away")
	var node := Node2D.new()
	node.name = "TraceFeather"
	room.floor_decals.add_child(node)
	node.z_index = 12
	node.z_as_relative = true
	node.set_meta("pts", [Iso.grid_to_local(Vector2(tile) + Vector2(0.5, 0.5))])
	node.set_meta("guest", "bird")
	_register("feather", "away", node, PAW_TIME, _draw_feather, null)

func _draw_feather(n: Node2D) -> void:
	for p in n.get_meta("pts", []):
		var c: Vector2 = p
		var pts := PackedVector2Array()
		for i in 16:
			var a := TAU * i / 16.0
			pts.append(c + Vector2(cos(a) * 14.0, sin(a) * 4.5).rotated(-0.5))
		n.draw_colored_polygon(pts, Color(0.42, 0.62, 0.86, 0.9))
		n.draw_line(c + Vector2(-16, 9), c + Vector2(13, -7), Color(0.9, 0.95, 1.0), 1.4)

## Review r4: the away trace under a viewport point ("" = none). Generous touch radius.
func away_trace_at(vp: Vector2) -> String:
	for key in traces:
		var tr: Dictionary = traces[key]
		if not (str(key).ends_with(":away") or ":away_" in str(key)):
			continue
		var node: Node2D = tr["node"]
		if not is_instance_valid(node) or not node.is_visible_in_tree():
			continue
		var xf := node.get_global_transform_with_canvas()
		var r := maxf(28.0, ScreenLayout.dp(28.0))
		for p in node.get_meta("pts", []):
			if (xf * (p as Vector2)).distance_to(vp) <= r:
				return str(node.get_meta("guest", "cat"))
	return ""

## Round F: the first away trace's screen point (the "notice" task points at it), or null.
func first_away_point():
	for key in traces:
		if not (str(key).ends_with(":away") or ":away_" in str(key)):
			continue
		var node: Node2D = traces[key]["node"]
		if not is_instance_valid(node) or not node.is_visible_in_tree():
			continue
		var pts: Array = node.get_meta("pts", [])
		if pts.is_empty():
			continue
		return node.get_global_transform_with_canvas() * (pts[0] as Vector2)
	return null

## Review r4: tapping a trace clears it (the guest's line is said by RoomR2.tap_trace).
func clear_away_trace(guest: String) -> void:
	for key in traces.keys():
		var tr: Dictionary = traces[key]
		if (str(key).ends_with(":away") or ":away_" in str(key)) and is_instance_valid(tr["node"]) and str(tr["node"].get_meta("guest", "")) == guest:
			_drop(key)

func _draw_paws(n: Node2D) -> void:
	var small: bool = str(n.get_meta("guest", "cat")) == "rabbit"
	var s := 0.6 if small else 1.0
	for p in n.get_meta("pts", []):
		var c: Vector2 = p
		_ellipse_at(n, c, Vector2(6.0, 3.8) * s, PAW)
		for k in 3:
			_ellipse_at(n, c + Vector2(-5.0 + k * 5.0, -6.0 + absf(k - 1) * 1.2) * s, Vector2(2.0, 1.5) * s, PAW)

func _ellipse_at(n: Node2D, c: Vector2, r: Vector2, col: Color) -> void:
	var pts := PackedVector2Array()
	for i in 12:
		var a := TAU * i / 12.0
		pts.append(c + Vector2(cos(a) * r.x, sin(a) * r.y))
	n.draw_colored_polygon(pts, col)

func add_book_seat(n: FurnitureNode) -> void:
	_put("book", n, _surface_point(n, 20.0, Vector2(0.2, 0.2)), BOOK_TIME, _draw_book)

func add_blanket(n: FurnitureNode, life: float) -> void:
	if has_trace("blanket", n.placement_id):
		return
	_put("blanket", n, _surface_point(n, 30.0, Vector2(-0.1, 0.05)), life, _draw_blanket)

func _put(kind: String, n: FurnitureNode, local: Vector2, life: float, draw_fn: Callable) -> void:
	var key := kind + ":" + n.placement_id
	if traces.has(key):
		traces[key]["t"] = life
		return
	var node := Node2D.new()
	node.name = "Trace_" + kind
	# beds / sofas with a front overlay (vc19) draw that cut above everything; ride on it so the
	# trace is not hidden under the furniture's own front pixels
	var host: Node2D = n
	var ov = room._overlays.get(n.placement_id) if room != null else null
	if ov != null and is_instance_valid(ov) and ov.is_inside_tree():
		host = ov
	host.add_child(node)
	node.global_position = n.to_global(local)
	_register(kind, n.placement_id, node, life, draw_fn, n)

func _register(kind: String, pid: String, node: Node2D, life: float, draw_fn: Callable, furn: FurnitureNode) -> void:
	var key := kind + ":" + pid
	if traces.has(key):
		_drop(key)
	node.draw.connect(func(): draw_fn.call(node))
	node.queue_redraw()
	traces[key] = {"kind": kind, "node": node, "t": life, "placement": pid, "furn": furn}

func _drop(key: String) -> void:
	var tr: Dictionary = traces.get(key, {})
	if not tr.is_empty() and is_instance_valid(tr["node"]):
		tr["node"].queue_free()
	traces.erase(key)

## Point on top of [n]'s footprint centre (furniture-local), [up] px above the floor.
static func _surface_point(n: FurnitureNode, up: float, nudge := Vector2.ZERO) -> Vector2:
	var c: Vector2 = Vector2(n.tile_rect.get_center()) - Vector2(n.pos) + nudge
	return Iso.grid_to_local(c) + Vector2(0, -up)

func _first_of(kind: String) -> FurnitureNode:
	for n in room.placement_nodes():
		if n is FurnitureNode and AsaSpots.resolve_kind(n.def, n.meta, n.furniture_id) == kind:
			return n
	return null

func _asleep() -> bool:
	return ctl != null and ctl.asa != null and ctl.asa.sheet_state() == "sleep"

## Slippers sit beside the bed unless she wears them (pajamas, awake).
func slippers_visible() -> bool:
	if ctl == null or ctl.asa == null:
		return true
	return not (ctl.asa.outfit == "PAJAMA" and not _asleep())

func sync_slippers() -> void:
	if room == null:
		return
	var bed := _first_of("SLEEP")
	if bed == null:
		if _slippers != null and is_instance_valid(_slippers):
			_slippers.queue_free()
		_slippers = null
		return
	if _slippers == null or not is_instance_valid(_slippers) or _slippers.is_queued_for_deletion():
		_slippers = Node2D.new()
		_slippers.name = "TraceSlippers"
		_slippers.z_index = 13
		_slippers.z_as_relative = true
		room.floor_decals.add_child(_slippers)
		var sl := _slippers
		sl.draw.connect(func(): _draw_slippers(sl))
	var spots := AsaSpots.world_spots(bed.placement, bed.def, bed.meta)
	if not spots.is_empty():
		var t: Vector2i = spots[0]["tile"]
		_slippers.position = Iso.grid_to_local(Vector2(t) + Vector2(0.3, 0.32))
	_slippers.visible = slippers_visible()

func slippers_node() -> Node2D:
	return _slippers

# ---------------------------------------------------------------- drawing (small, soft, flat)

func _draw_book(n: Node2D) -> void:
	n.draw_set_transform(Vector2.ZERO, 0.0, Vector2(1.0, 0.55))
	n.draw_circle(Vector2(0, 4), 13.0, Color(0, 0, 0, 0.10))
	n.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	var l := PackedVector2Array([Vector2(-14, -1), Vector2(-1, -5), Vector2(0, 3), Vector2(-13, 7)])
	var r := PackedVector2Array([Vector2(1, -5), Vector2(14, -1), Vector2(13, 7), Vector2(0, 3)])
	n.draw_colored_polygon(PackedVector2Array([Vector2(-15, 1), Vector2(0, -3), Vector2(15, 1), Vector2(0, 6)]), COVER)
	n.draw_colored_polygon(l, PAPER)
	n.draw_colored_polygon(r, PAPER.darkened(0.04))
	for i in 3:
		var y := -1.0 + i * 2.2
		n.draw_line(Vector2(-11, y + 0.4), Vector2(-3, y - 2.0), INK * Color(1, 1, 1, 0.5), 0.8)
		n.draw_line(Vector2(3, y - 2.0), Vector2(11, y + 0.4), INK * Color(1, 1, 1, 0.5), 0.8)
	n.draw_line(Vector2(0, -5), Vector2(0, 3), INK, 1.0)

func _draw_blanket(n: Node2D) -> void:
	# a pushed-back, rumpled blanket: overlapping soft lumps with shaded creases
	var lumps := [[Vector2(-14, 2), Vector2(15, 8)], [Vector2(4, -2), Vector2(16, 9)], [Vector2(18, 4), Vector2(11, 7)], [Vector2(-2, 8), Vector2(14, 6)]]
	for l in lumps:
		n.draw_set_transform(l[0] + Vector2(1.5, 3.0), -0.42, Vector2.ONE)
		_ellipse(n, l[1], BLANKET_SHADE * Color(1, 1, 1, 0.7))
	for l in lumps:
		n.draw_set_transform(l[0], -0.42, Vector2.ONE)
		_ellipse(n, l[1], BLANKET)
	n.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	n.draw_polyline(PackedVector2Array([Vector2(-22, 4), Vector2(-12, -1), Vector2(-2, 3), Vector2(8, -3), Vector2(20, 0)]), BLANKET_SHADE, 1.3, true)
	n.draw_polyline(PackedVector2Array([Vector2(-8, 10), Vector2(2, 7), Vector2(12, 9)]), BLANKET_SHADE, 1.1, true)

func _ellipse(n: Node2D, r: Vector2, col: Color) -> void:
	var pts := PackedVector2Array()
	for i in 18:
		var a := TAU * float(i) / 18.0
		pts.append(Vector2(cos(a) * r.x, sin(a) * r.y))
	n.draw_colored_polygon(pts, col)

func _draw_slippers(n: Node2D) -> void:
	for o in [Vector2(-6, 0), Vector2(6, 3)]:
		n.draw_set_transform(o, -0.45, Vector2(1.0, 0.55))
		n.draw_circle(Vector2(0, 2), 6.5, Color(0, 0, 0, 0.10))
		n.draw_circle(Vector2.ZERO, 6.0, SLIPPER_SOLE)
		n.draw_circle(Vector2(0, -1.2), 5.2, SLIPPER)
		n.draw_circle(Vector2(1.8, -1.8), 2.4, Color(1, 0.95, 0.97))
	n.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)

func _draw_cup(n: Node2D) -> void:
	n.draw_set_transform(Vector2.ZERO, 0.0, Vector2(1.0, 0.5))
	n.draw_circle(Vector2(0, 2), 7.0, Color(0.9, 0.88, 0.86))
	n.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	n.draw_colored_polygon(PackedVector2Array([Vector2(-4.5, -7), Vector2(4.5, -7), Vector2(3.6, 0), Vector2(-3.6, 0)]), CUP)
	n.draw_set_transform(Vector2(0, -7), 0.0, Vector2(1.0, 0.4))
	n.draw_circle(Vector2.ZERO, 4.5, TEA)
	n.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	n.draw_arc(Vector2(5.5, -4), 2.2, -PI * 0.5, PI * 0.5, 8, CUP, 1.4)
