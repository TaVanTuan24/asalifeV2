## Review round F (decisions t286u): code-drawn room decorations, no art files.
## - Seasonal decor from Kotlin's life.event.decor: "tet" (red lanterns + a peach blossom branch),
##   "rain" (a raindrop garland + an umbrella by the door), "xmas" (a little tree with a star +
##   bulbs). Rewards only: when the window ends the decor simply goes away.
## - The finished stories' keepsakes (life.keepsakes "quest_*") shown on a small wall shelf.
class_name RoomDecorF
extends Node2D

const SHELF_MAX := 8
const SLOT_PX := 24.0
const KEEP_COLORS := [Color(0.98, 0.66, 0.74), Color(0.62, 0.86, 0.78), Color(1.0, 0.84, 0.5), Color(0.76, 0.7, 0.98), Color(0.6, 0.8, 1.0)]

var room                  # AsaRoom
var reduced_motion := false
var decor := ""
var keepsakes: Array = []
var _t := 0.0
var _relayout_t := 0.0
var shelf_ab: Array = []          # [a, b] room-local, chosen clear of the wall furniture (door, frames, windows)
var tree_at := Vector2.INF        # room-local foot of the Christmas tree, a clear floor corner
var shelf_blocked := false        # no clear wall stretch at all (tests): the shelf stays hidden

func _ready() -> void:
	z_index = AsaRoom.Z_WALL_ITEMS + 2
	z_as_relative = true

func apply_life(l: Dictionary) -> void:
	var ev = l.get("event", {})
	decor = str(ev.get("decor", "")) if typeof(ev) == TYPE_DICTIONARY else ""
	var ks: Array = []
	for k in l.get("keepsakes", []):
		var id := str(k.get("id", "")) if typeof(k) == TYPE_DICTIONARY else str(k)
		if id.begins_with("quest_") and not id in ks:
			ks.append(id)
	keepsakes = ks
	relayout()
	queue_redraw()

## Furniture boxes (and the wall doors / windows) in this node's local space; [min_h] skips flat
## pieces (rugs) for floor checks.
func _blockers(min_h := 0.0) -> Array:
	var out: Array = []
	if room == null or not room.has_method("placement_nodes"):
		return out
	var inv := get_global_transform().affine_inverse()
	for n in room.placement_nodes():
		if n is FurnitureNode and is_instance_valid(n) and n.visible:
			var r: Rect2 = RoomOcclusion.furniture_rect(n)
			var a: Vector2 = inv * r.position
			var b: Vector2 = inv * r.end
			var lr := Rect2(a, b - a).abs()
			if lr.size.y >= min_h:
				out.append(lr)
	if true:   # doors / windows always block (the tree must not stand in a doorway either)
		var def = room.get("room_def")
		if typeof(def) == TYPE_DICTIONARY:
			for key in ["doors", "windows"]:
				for d in def.get(key, []):
					var t := Iso.parse_grid(d)
					var p0: Vector2
					var p1: Vector2
					if t.x <= 0:
						p0 = Iso.grid_to_local(Vector2(0, t.y))
						p1 = Iso.grid_to_local(Vector2(0, t.y + 1))
					elif t.y <= 0:
						p0 = Iso.grid_to_local(Vector2(t.x, 0))
						p1 = Iso.grid_to_local(Vector2(t.x + 1, 0))
					else:
						continue
					var lo := Vector2(minf(p0.x, p1.x), minf(p0.y, p1.y) - Iso.WALL_H)
					var hi := Vector2(maxf(p0.x, p1.x), maxf(p0.y, p1.y))
					out.append(Rect2(lo, hi - lo + Vector2(0, 40.0)).grow(6.0))   # + the floor just inside
	return out

static func _clear(r: Rect2, blockers: Array) -> bool:
	for b in blockers:
		if (b as Rect2).has_area() and r.intersects(b as Rect2):
			return false
	return true

static func shelf_box(a: Vector2, b: Vector2) -> Rect2:
	var lo := Vector2(minf(a.x, b.x), minf(a.y, b.y))
	var hi := Vector2(maxf(a.x, b.x), maxf(a.y, b.y))
	return Rect2(lo + Vector2(-4, -22), hi - lo + Vector2(8, 30))

## Round F UX: the shelf goes on a wall stretch no door / frame / window covers, and the tree on
## a free floor corner (both re-checked when the furniture moves).
func relayout() -> void:
	var poly := _poly()
	shelf_ab = []
	tree_at = Vector2.INF
	shelf_blocked = false
	if poly.size() < 3:
		return
	var bl := _blockers()
	if not keepsakes.is_empty():
		var n := mini(keepsakes.size(), SHELF_MAX)
		var found := false
		for drop in [46.0, 30.0, 70.0, 100.0]:
			for wall in [[0, 1], [1, 2]]:
				var p0: Vector2 = poly[wall[0]]
				var p1: Vector2 = poly[wall[1]]
				var length := p0.distance_to(p1)
				var span := clampf((n * SLOT_PX + 16.0) / length, 0.12, 0.6)
				var f := 0.04
				while f + span <= 0.96 and not found:
					var sa: Vector2 = p0.lerp(p1, f) + Vector2(0, drop)
					var sb: Vector2 = p0.lerp(p1, f + span) + Vector2(0, drop)
					if _clear(shelf_box(sa, sb), bl):
						shelf_ab = [sa, sb]
						found = true
					f += 0.02
				if found:
					break
			if found:
				break
		shelf_blocked = not found
	if decor == "xmas" and room != null:
		var sz: Vector2i = room.size
		var tall := _blockers(60.0)
		var cands: Array = []
		var gx := 0.6
		while gx <= sz.x - 0.6:
			var gy := 0.6
			while gy <= sz.y - 0.6:
				cands.append(Vector2(gx, gy))
				gy += 0.5
			gx += 0.5
		# by the walls first (the back corner, then along either wall)
		cands.sort_custom(func(u, v): return minf(u.x, u.y) * 10.0 + u.x + u.y < minf(v.x, v.y) * 10.0 + v.x + v.y)
		for g in cands:
			var foot := Iso.grid_to_local(g)
			if _clear(Rect2(foot + Vector2(-24, -66), Vector2(48, 70)), tall):
				tree_at = foot
				break

func _process(delta: float) -> void:
	_relayout_t += delta
	if _relayout_t >= 1.0 and (not keepsakes.is_empty() or decor == "xmas"):
		_relayout_t = 0.0
		relayout()
		queue_redraw()
	if decor == "" or reduced_motion:
		return
	_t += delta
	queue_redraw()

func _poly() -> PackedVector2Array:
	return Iso.floor_wall_polygon(room.size) if room != null else PackedVector2Array()

## Room-local points of the decor pieces (tests and the capture check).
func decor_points() -> Array:
	var out: Array = []
	var poly := _poly()
	if poly.size() < 3 or decor == "":
		return out
	var a: Vector2 = poly[1] + Vector2(0, 26)
	var b: Vector2 = poly[2] + Vector2(0, 26)
	var n := 5
	for i in n:
		out.append(a.lerp(b, (i + 0.5) / n))
	return out

## Wall shelf slots (room-local) on the left back wall for the finished-story keepsakes.
func shelf_slots() -> Array:
	var out: Array = []
	var poly := _poly()
	if poly.size() < 3:
		return out
	if shelf_ab.size() < 2:
		return out
	var a: Vector2 = shelf_ab[0] + Vector2(0, -8)
	var b: Vector2 = shelf_ab[1] + Vector2(0, -8)
	for i in mini(keepsakes.size(), SHELF_MAX):
		out.append(a.lerp(b, (i + 0.5) / float(mini(keepsakes.size(), SHELF_MAX))))
	return out

func _draw() -> void:
	_draw_shelf()
	match decor:
		"tet":
			_draw_tet()
		"rain":
			_draw_rain()
		"xmas":
			_draw_xmas()

func _draw_shelf() -> void:
	var slots := shelf_slots()
	if slots.is_empty():
		return
	var a: Vector2 = shelf_ab[0]
	var b: Vector2 = shelf_ab[1]
	draw_line(a, b, Color(0.72, 0.52, 0.4), 5.0)
	draw_line(a + Vector2(0, 3), b + Vector2(0, 3), Color(0.55, 0.38, 0.3), 2.0)
	for i in slots.size():
		var p: Vector2 = slots[i]
		var id: String = keepsakes[i]
		var c: Color = KEEP_COLORS[abs(id.hash()) % KEEP_COLORS.size()]
		match id.hash() % 3:
			0:   # a little framed picture
				draw_rect(Rect2(p + Vector2(-8, -14), Vector2(16, 14)), Color(0.98, 0.93, 0.84))
				draw_rect(Rect2(p + Vector2(-6, -12), Vector2(12, 10)), c)
				draw_rect(Rect2(p + Vector2(-8, -14), Vector2(16, 14)), Color(0.6, 0.42, 0.34), false, 1.5)
			1:   # a tiny jar
				draw_rect(Rect2(p + Vector2(-6, -13), Vector2(12, 13)), c.lightened(0.2))
				draw_rect(Rect2(p + Vector2(-7, -15), Vector2(14, 3)), Color(0.6, 0.42, 0.34))
				draw_circle(p + Vector2(0, -6), 3.0, Color(1, 1, 1, 0.7))
			_:   # a star / heart charm
				draw_circle(p + Vector2(-3, -9), 4.0, c)
				draw_circle(p + Vector2(3, -9), 4.0, c)
				draw_colored_polygon(PackedVector2Array([p + Vector2(-7, -8), p + Vector2(7, -8), p + Vector2(0, -1)]), c)

func _sway(i: int) -> float:
	return 0.0 if reduced_motion else sin(_t * 1.6 + i) * 2.5

func _draw_tet() -> void:
	var pts := decor_points()
	for i in pts.size():
		var p: Vector2 = pts[i] + Vector2(_sway(i), 0)
		draw_line(pts[i] - Vector2(0, 18), p, Color(0.5, 0.3, 0.2), 1.5)
		draw_circle(p + Vector2(0, 8), 10.0, Color(0.88, 0.16, 0.16))
		draw_rect(Rect2(p + Vector2(-6, -3), Vector2(12, 3)), Color(1.0, 0.8, 0.3))
		draw_rect(Rect2(p + Vector2(-6, 17), Vector2(12, 3)), Color(1.0, 0.8, 0.3))
		draw_line(p + Vector2(0, 20), p + Vector2(0, 30), Color(1.0, 0.8, 0.3), 2.0)
	# a peach blossom branch on the left wall
	var poly := _poly()
	var o: Vector2 = poly[0].lerp(poly[1], 0.8) + Vector2(0, 40)
	draw_line(o, o + Vector2(36, -30), Color(0.42, 0.26, 0.2), 3.0)
	draw_line(o + Vector2(18, -15), o + Vector2(30, -2), Color(0.42, 0.26, 0.2), 2.0)
	for q in [Vector2(36, -30), Vector2(26, -24), Vector2(30, -2), Vector2(12, -10), Vector2(40, -20)]:
		draw_circle(o + q, 4.0, Color(1.0, 0.7, 0.8))
		draw_circle(o + q, 1.5, Color(1.0, 0.9, 0.5))

func _draw_rain() -> void:
	var pts := decor_points()
	if pts.is_empty():
		return
	draw_polyline(PackedVector2Array(pts.map(func(p): return p - Vector2(0, 12))), Color(0.55, 0.7, 0.85), 1.5)
	for i in pts.size():
		var p: Vector2 = pts[i] + Vector2(0, _sway(i))
		draw_circle(p + Vector2(0, 4), 5.0, Color(0.55, 0.78, 0.98))
		draw_colored_polygon(PackedVector2Array([p + Vector2(-4, 2), p + Vector2(4, 2), p + Vector2(0, -6)]), Color(0.55, 0.78, 0.98))
	# a little umbrella near the right wall foot
	var poly := _poly()
	var u: Vector2 = poly[2].lerp(poly[3], 0.7) + Vector2(-26, -40)
	draw_colored_polygon(PackedVector2Array([u + Vector2(-18, 0), u + Vector2(0, -14), u + Vector2(18, 0)]), Color(0.98, 0.6, 0.7))
	draw_line(u, u + Vector2(0, 26), Color(0.4, 0.3, 0.3), 2.0)
	draw_arc(u + Vector2(4, 26), 4.0, 0.0, PI, 8, Color(0.4, 0.3, 0.3), 2.0)

func _draw_xmas() -> void:
	var pts := decor_points()
	var cols := [Color(1, 0.4, 0.4), Color(1, 0.85, 0.4), Color(0.5, 0.9, 0.6), Color(0.6, 0.7, 1)]
	for i in pts.size():
		var on := reduced_motion or int(_t * 2.0 + i) % 2 == 0
		var c: Color = cols[i % cols.size()]
		draw_circle(pts[i], 5.5, c if on else c.darkened(0.35))
	# a little tree in the back corner
	if pts.size() > 1:
		draw_polyline(PackedVector2Array(pts.map(func(p): return p - Vector2(0, 5))), Color(0.35, 0.45, 0.35), 1.2)
	if tree_at == Vector2.INF:
		return
	var tr := tree_at + Vector2(0, -8)
	for k in 3:
		var h := 22.0 - k * 4.0
		var y := -k * 14.0
		draw_colored_polygon(PackedVector2Array([tr + Vector2(-h, y), tr + Vector2(h, y), tr + Vector2(0, y - 20)]), Color(0.3, 0.62, 0.42))
	draw_rect(Rect2(tr + Vector2(-4, 0), Vector2(8, 8)), Color(0.5, 0.32, 0.24))
	draw_colored_polygon(_star(tr + Vector2(0, -50), 7.0), Color(1.0, 0.86, 0.3))

func _star(c: Vector2, r: float) -> PackedVector2Array:
	var p := PackedVector2Array()
	for i in 10:
		var a := -PI / 2 + i * PI / 5
		p.append(c + Vector2(cos(a), sin(a)) * (r if i % 2 == 0 else r * 0.45))
	return p
