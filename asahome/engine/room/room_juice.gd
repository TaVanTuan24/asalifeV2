## Juice (G3): feedback for buying, placing and rewards, no new Asa art.
## - place: the item drops in, squashes and settles; a sparkle ring + dust puff; "pop" sound;
##   Asa turns toward it with an emote and a category line (AsaLines new_<CATEGORY>).
## - move: a small settle bounce only.
## - coins: a short arc of coins flying to the balance (gift box, wish reward, buy).
## Reduced motion: no drop/bounce/particles; sound + Asa's line still play.
class_name RoomJuice
extends CanvasLayer

const DROP_PX := 46.0
const DROP_T := 0.16
const SQUASH_T := 0.10
const SETTLE_T := 0.16
const ASA_REACT_COOLDOWN := 6.0

var main = null
var reduced_motion := false
var canvas: Node2D
var particles: Array = []   # {p, v, life, max, kind, col, size, to?}
var _known := {}            # placementIds seen in the active room
var _room_id := ""
var _react_cd := 0.0
var bounces := 0            # tests: number of place/move bounces started
var last_new_ids: Array = []
var recent_new: Array = []             # newest last, survives patches (wish "Asa uses it now")

func _ready() -> void:
	layer = 17
	canvas = Node2D.new()
	canvas.name = "JuiceCanvas"
	add_child(canvas)
	canvas.draw.connect(_draw_particles)

func setup(p_main) -> void:
	main = p_main
	var room = main.room
	room.scene_loaded.connect(func(_h, _r): remember_all())
	room.scene_patched.connect(_on_patched)

func remember_all() -> void:
	_known.clear()
	var room = main.room if main != null else null
	if room == null:
		return
	_room_id = str(room.room_id)
	for n in room.placement_nodes():
		if n is FurnitureNode:
			_known[str(n.placement_id)] = true

func _on_patched(_rev: int, upserts: Array, removals: Array) -> void:
	var room = main.room if main != null else null
	if room == null:
		return
	if str(room.room_id) != _room_id:
		remember_all()
		return
	for id in removals:
		_known.erase(str(id))
	last_new_ids = []
	for pl in upserts:
		if typeof(pl) != TYPE_DICTIONARY:
			continue
		var id := str(pl.get("placementId", ""))
		if str(pl.get("roomId", room.room_id)) != str(room.room_id):
			continue
		var node: FurnitureNode = room.placement_node(id)
		var fresh := not _known.has(id)
		_known[id] = true
		if node == null:
			continue
		if fresh:
			last_new_ids.append(id)
			recent_new.append(id)
			if recent_new.size() > 8:
				recent_new.pop_front()
			place(node)
		else:
			settle(node)

## Full drop + squash + sparkles for a freshly placed item.
func place(node: FurnitureNode) -> void:
	bounces += 1
	_sfx("pop", 18)
	if not reduced_motion:
		var t := node.create_tween()
		node.life_offset = Vector2(0, -DROP_PX)
		node.scale = Vector2(0.92, 1.08)
		t.tween_method(func(v: float): _set_life_y(node, v), -DROP_PX, 0.0, DROP_T).set_ease(Tween.EASE_IN).set_trans(Tween.TRANS_QUAD)
		t.tween_property(node, "scale", Vector2(1.12, 0.86), SQUASH_T * 0.5)
		t.tween_property(node, "scale", Vector2(0.96, 1.05), SQUASH_T)
		t.tween_property(node, "scale", Vector2.ONE, SETTLE_T).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
		var at := node.get_global_transform_with_canvas().origin
		var z := clampf(node.get_global_transform_with_canvas().get_scale().x, 0.25, 3.0)
		_burst(at + Vector2(0, -24) * z, z, 14, "sparkle")
		_burst(at + Vector2(0, 6) * z, z, 8, "dust")
	_asa_notice(node)

## Small settle bounce for a moved / rotated item.
func settle(node: FurnitureNode) -> void:
	bounces += 1
	_sfx("click")
	if reduced_motion:
		return
	var t := node.create_tween()
	t.tween_property(node, "scale", Vector2(1.06, 0.93), 0.06)
	t.tween_property(node, "scale", Vector2.ONE, 0.14).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)

func _set_life_y(node: FurnitureNode, y: float) -> void:
	if is_instance_valid(node):
		node.life_offset = Vector2(node.life_offset.x, y)
		node.queue_redraw()

## Coins fly from [from] to [to] (screen space). Used by gift box / wish rewards / buy.
func coins(from: Vector2, to: Vector2, count := 8) -> void:
	if reduced_motion:
		return
	for i in count:
		var ang := randf_range(-PI, 0.0)
		particles.append({"p": from, "v": Vector2.from_angle(ang) * randf_range(120, 260), "life": 0.0,
			"max": 0.75 + i * 0.04, "kind": "coin", "col": Color(1.0, 0.80, 0.30), "size": 9.0, "from": from, "to": to})
	_sfx("buy")

## Wave 1 tap juice: a few small hearts float up from [at] (screen space).
var heart_calls := 0   # tests (review round J T3: no optimistic hearts)
func hearts(at: Vector2, count := 7) -> void:
	heart_calls += 1
	if reduced_motion:
		return
	for i in count:
		var ang := randf_range(-PI * 0.85, -PI * 0.15)
		particles.append({"p": at + Vector2(randf_range(-10, 10), 0), "v": Vector2.from_angle(ang) * randf_range(60, 120), "life": 0.0,
			"max": randf_range(0.7, 1.0), "kind": "heart", "col": Color(0.95, 0.45, 0.58) if i % 2 == 0 else Color(1.0, 0.68, 0.76), "size": randf_range(7, 11)})  # review r2: 14-22 px

## Round F juice: a sparkle burst at a screen point (guest arrival, hug complete).
var sparkle_bursts := 0
func sparkles(at: Vector2, n := 12, z := 1.0) -> void:
	if reduced_motion:
		return
	sparkle_bursts += 1
	_burst(at, z, n, "sparkle")

## Review round P GAME P2: the project finale: paper confetti falling around [at] (reduced motion:
## none; the jingle and the card still mark the moment).
var confetti_bursts := 0
const CONFETTI_COLS := [Color(0.96, 0.42, 0.40), Color(1.0, 0.80, 0.30), Color(0.45, 0.72, 0.92), Color(0.55, 0.82, 0.52), Color(0.95, 0.62, 0.82)]
## Review round R UX P2: larger paper strips, a wider sideways spread and a longer fall so the burst reads in
## a still; [avoid_rect] (the speech bubble) is never drawn over (the burst stays off the bubble).
var avoid_rect: Callable
func confetti(at: Vector2, n := 28, z := 1.0, count := true) -> void:
	if reduced_motion:
		return
	if count:
		confetti_bursts += 1
	for i in n:
		var ang := randf_range(-PI * 0.97, -PI * 0.03)
		var v := Vector2(cos(ang) * 1.5, sin(ang)) * randf_range(110, 230) * z
		particles.append({"p": at + Vector2(randf_range(-14, 14), 0) * z, "v": v, "life": 0.0, "max": randf_range(1.5, 2.3),
			"kind": "confetti", "col": CONFETTI_COLS[i % CONFETTI_COLS.size()], "size": randf_range(5.0, 8.0) * z, "rot": randf() * TAU})

func _burst(at: Vector2, z: float, n: int, kind: String) -> void:
	for i in n:
		var ang := TAU * i / n + randf_range(-0.2, 0.2)
		var sp := randf_range(70, 150) if kind == "sparkle" else randf_range(30, 70)
		var v := Vector2(cos(ang), sin(ang) * 0.55) * sp * z
		if kind == "sparkle":
			v.y -= 60.0 * z
		var col := Color(1.0, 0.86, 0.45) if kind == "sparkle" else Color(0.92, 0.84, 0.78, 0.8)
		if kind == "sparkle" and i % 3 == 0:
			col = Color(1.0, 0.70, 0.80)
		particles.append({"p": at, "v": v, "life": 0.0, "max": randf_range(0.45, 0.8), "kind": kind, "col": col,
			"size": (randf_range(4, 7) if kind == "sparkle" else randf_range(5, 9)) * z})

func _process(delta: float) -> void:
	if _react_cd > 0.0:
		_react_cd -= delta
	if particles.is_empty():
		return
	var keep: Array = []
	for q in particles:
		q["life"] += delta
		if q["life"] >= q["max"]:
			continue
		if q["kind"] == "coin":
			var k: float = clampf(q["life"] / q["max"], 0.0, 1.0)
			var arc: Vector2 = q["from"] + q["v"] * 0.35 * sin(k * PI)
			q["p"] = arc.lerp(q["to"], k * k)
		else:
			q["v"] *= 0.92
			if q["kind"] == "dust":
				q["v"].y -= 8.0 * delta
			elif q["kind"] == "confetti":
				q["v"] = Vector2(q["v"].x * 0.97, q["v"].y / 0.92 * 0.96 + 150.0 * delta)
				q["rot"] = float(q["rot"]) + 7.0 * delta
			elif q["kind"] == "heart":
				q["v"] = Vector2(q["v"].x * 0.96, q["v"].y * 0.985 - 20.0 * delta)
			q["p"] += q["v"] * delta
		keep.append(q)
	particles = keep
	canvas.queue_redraw()

func _draw_particles() -> void:
	for q in particles:
		var k: float = q["life"] / q["max"]
		var col: Color = q["col"]
		var a := col.a * (1.0 - k * k)
		match str(q["kind"]):
			"sparkle":
				_star(q["p"], q["size"] * (1.0 - k * 0.4), Color(col.r, col.g, col.b, a))
			"confetti":
				if avoid_rect.is_valid():
					var ar: Rect2 = avoid_rect.call()
					if ar.has_area() and ar.grow(ScreenLayout.dp(4)).has_point(q["p"]):
						continue
				# a spinning paper strip (a line: a flat quad would not triangulate edge-on)
				var r2: float = q["size"]
				var dx := Vector2.from_angle(float(q["rot"])) * r2
				var wdt := maxf(0.8, r2 * 0.9 * absf(cos(float(q["rot"]) * 1.7)))
				canvas.draw_line(q["p"] - dx, q["p"] + dx, Color(col.r, col.g, col.b, a), wdt)
			"dust":
				canvas.draw_circle(q["p"], q["size"] * (0.6 + k), Color(col.r, col.g, col.b, a * 0.6))
			"heart":
				var r: float = q["size"]
				var c: Vector2 = q["p"]
				var hc := Color(col.r, col.g, col.b, a)
				canvas.draw_circle(c + Vector2(-r * 0.5, 0), r * 0.55, hc)
				canvas.draw_circle(c + Vector2(r * 0.5, 0), r * 0.55, hc)
				canvas.draw_colored_polygon(PackedVector2Array([c + Vector2(-r * 1.02, r * 0.15), c + Vector2(r * 1.02, r * 0.15), c + Vector2(0, r * 1.15)]), hc)
			"coin":
				canvas.draw_circle(q["p"], q["size"], Color(0.78, 0.55, 0.18, 1.0))
				canvas.draw_circle(q["p"], q["size"] * 0.78, Color(1.0, 0.82, 0.32, 1.0))
				canvas.draw_circle(q["p"] + Vector2(-2, -2), q["size"] * 0.25, Color(1, 1, 0.9, 0.9))

func _star(c: Vector2, r: float, col: Color) -> void:
	var pts := PackedVector2Array()
	for i in 8:
		var a := TAU * i / 8.0 - PI / 2.0
		pts.append(c + Vector2.from_angle(a) * (r if i % 2 == 0 else r * 0.35))
	canvas.draw_colored_polygon(pts, col)

func _sfx(kind: String, buzz := 0) -> void:
	if main != null and main.home_sfx != null:
		main.home_sfx.play(kind, buzz)

## Asa turns toward a new item, pops an emote and says a category line (once per cooldown).
func _asa_notice(node: FurnitureNode) -> void:
	if _react_cd > 0.0 or main == null or main.room == null:
		return
	var ctl = main.room.asa_layer.get_node_or_null("AsaController")
	if ctl == null or not ctl.has_method("notice_new_item"):
		return
	_react_cd = ASA_REACT_COOLDOWN
	ctl.notice_new_item(node)
