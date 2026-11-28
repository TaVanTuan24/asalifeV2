## Review round F (decisions t286u): code-drawn room decorations, no art files.
## - Seasonal decor from Kotlin's life.event.decor: "tet" (red lanterns + a peach blossom branch),
##   "rain" (a raindrop garland + an umbrella by the door), "xmas" (a little tree with a star +
##   bulbs). Rewards only: when the window ends the decor simply goes away.
## - The finished stories' keepsakes (life.keepsakes "quest_*") shown on a small wall shelf.
## Round G: only keepsakes really earned (a date), in the variant the story's choice picked; the
## Christmas tree grows one ornament per day visited (life.xmas) and takes a star you place; New
## Year (tinsel + confetti) and Mid-Autumn (star lanterns); the light string hangs with a sag along
## the iso wall; lanterns / lights never cover wall features (clock, window, curtain, frames).
## Code-drawn fallback: sprites from Asa Asset (tree, light string, lanterns) replace it when they land.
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
var variants := {}                # keepsake id -> 0 / 1 (the story's choice)
var xmas := {}                    # life.xmas: ornaments, starReady, starPlaced, starFlag
var star_placed_now := false      # tapped this session (before Kotlin's answer)
var on_place_star: Callable       # main: LOCAL_SET flags <starFlag> = true
var on_hang: Callable             # round H: main: LOCAL_SET xmas hang (today's ornament, a tap on the tree)
var hang_pending := -1            # round H: the ornament count we showed before Kotlin confirmed it
var hangs := 0                    # tests
## Round G art: the approved Christmas sprites replace the code-drawn tree and lights (kept as
## the fallback when the art is missing). The tree is an Entities node (depth-sorted), the light
## strings sit on WallItems; RoomGarland is suppressed while they show.
var art: RoomXmasArt = null
var use_art := true                 # tests: false forces the code-drawn fallback
var sprite_mode := false            # the sprites are showing now
var tree_cell := Vector2i(-1, -1)
var tree_node: RoomXmasArt.TreeNode = null
var light_nodes: Array = []         # RoomXmasArt.LightsNode
var light_segments: Array = []      # [side, Vector2i pos] of each [2,1] string
var garland                         # main: RoomGarland (suppressed while the sprites show)
# review round J: the Tết chain (life.tet): the tray (a fruit a day) and the mai vase the player places
var tet := {}
var on_tray: Callable               # main: LOCAL_SET tet tray
var on_vase: Callable               # main: LOCAL_SET tet vase "x,y"
var tray_node: TetTray = null
var tray_cell := Vector2i(-1, -1)
var tray_pending := -1
var trays := 0                      # tests
var vase_waiting := false           # the vase stands by, glowing, until the player taps it into place
var vases_placed := 0               # tests
const LIGHT_SEGMENTS := 4
const LIGHT_SAG := 10.0

func _ready() -> void:
	z_index = AsaRoom.Z_WALL_ITEMS + 2
	z_as_relative = true

func apply_life(l: Dictionary) -> void:
	var ev = l.get("event", {})
	decor = str(ev.get("decor", "")) if typeof(ev) == TYPE_DICTIONARY else ""
	var ks: Array = []
	variants = {}
	for k in l.get("keepsakes", []):
		if typeof(k) != TYPE_DICTIONARY:
			continue
		var id := str(k.get("id", ""))
		# round G: only what was really earned (Kotlin lists every keepsake, a date when owned)
		if id.begins_with("quest_") and not id in ks and str(k.get("date", "")) != "":
			ks.append(id)
			if k.has("variant"):
				variants[id] = int(k["variant"])
	keepsakes = ks
	xmas = l.get("xmas", {}) if typeof(l.get("xmas", {})) == TYPE_DICTIONARY else {}
	tet = l.get("tet", {}) if typeof(l.get("tet", {})) == TYPE_DICTIONARY else {}
	if tray_pending >= 0 and (int(tet.get("fruits", 0)) >= tray_pending or bool(tet.get("trayToday", false))):
		tray_pending = -1
	if bool(xmas.get("starPlaced", false)):
		star_placed_now = false
	if hang_pending >= 0 and (int(xmas.get("ornaments", 0)) >= hang_pending or bool(xmas.get("hungToday", false))):
		hang_pending = -1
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


## Review round Q TECH P1: the movable pieces' pose (cells + node positions). The 1 s tick used to
## mark decor_relayout on every pass even when nothing moved (321 of 436 transitions).
func _decor_pose() -> Dictionary:
	var d := {
		"vase_cell": vase_cell,
		"tree_cell": tree_cell,
		"tree_at": tree_at,
		"shelf_ab": shelf_ab.duplicate(),
		"lantern_cells": lantern_cells.duplicate(),
		"light_segments": light_segments.duplicate(),
	}
	if vase_node != null and is_instance_valid(vase_node):
		d["vase_pos"] = vase_node.position
	if tree_node != null and is_instance_valid(tree_node):
		d["tree_pos"] = tree_node.position
	if tray_node != null and is_instance_valid(tray_node):
		d["tray_pos"] = tray_node.position
	var lp: Array = []
	for n in lantern_nodes:
		lp.append(n.position if is_instance_valid(n) else Vector2.INF)
	d["lantern_pos"] = lp
	var lights: Array = []
	for n in light_nodes:
		lights.append(n.position if is_instance_valid(n) else Vector2.INF)
	d["light_pos"] = lights
	return d

func _pose_eq(a: Dictionary, b: Dictionary) -> bool:
	if a.size() != b.size():
		return false
	for k in a:
		if not b.has(k):
			return false
		if a[k] != b[k]:
			return false
	return true

var decor_moves := 0   # tests: relayouts that actually moved a piece
func _relayout_commit(before: Dictionary) -> void:
	var after := _decor_pose()
	if _pose_eq(before, after):
		return
	# review round Q TECH P1: log only when a position actually changes, then ease the snap
	UiFade.mark("decor_relayout")
	decor_moves += 1
	var nodes: Array = [
		["vase_pos", vase_node],
		["tree_pos", tree_node],
		["tray_pos", tray_node],
	]
	# kill any in-flight pose tween so a previous pass cannot pull the node off the committed cell
	for pair in nodes:
		var n0: Node2D = pair[1]
		if n0 != null and is_instance_valid(n0) and n0.has_meta("_pose_tw"):
			var old: Tween = n0.get_meta("_pose_tw")
			if old != null and is_instance_valid(old):
				old.kill()
			n0.remove_meta("_pose_tw")
	if reduced_motion:
		return
	var last: Tween = null
	for pair in nodes:
		var key: String = pair[0]
		var n: Node2D = pair[1]
		if n == null or not is_instance_valid(n) or not before.has(key):
			continue
		var src: Vector2 = before[key]
		var dest: Vector2 = n.position
		if src == dest or src == Vector2.INF:
			continue
		n.position = src
		var tw: Tween = n.create_tween()
		n.set_meta("_pose_tw", tw)
		tw.tween_property(n, "position", dest, 0.35).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_IN_OUT)
		last = tw
	# review round R tech P3: the lanterns and the light strings glide too (they snapped in this commit while
	# the vase / tree / tray eased). Index-aligned with the pose taken before the relayout.
	for pair2 in [["lantern_pos", lantern_nodes], ["light_pos", light_nodes]]:
		var src_list: Array = before.get(pair2[0], [])
		var cur_nodes: Array = pair2[1]
		for i in mini(src_list.size(), cur_nodes.size()):
			var ln: Node2D = cur_nodes[i]
			if ln == null or not is_instance_valid(ln):
				continue
			if ln.has_meta("_pose_tw"):
				var oldt = ln.get_meta("_pose_tw")
				if oldt != null and is_instance_valid(oldt):
					oldt.kill()
				ln.remove_meta("_pose_tw")
			var s2: Vector2 = src_list[i]
			var d2: Vector2 = ln.position
			if s2 == Vector2.INF or s2 == d2:
				continue
			ln.position = s2
			var tw2: Tween = ln.create_tween()
			ln.set_meta("_pose_tw", tw2)
			tw2.tween_property(ln, "position", d2, 0.35).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_IN_OUT)
			last = tw2
	if last != null:
		last.finished.connect(func(): UiFade.mark("decor_settle"))

## Round F UX: the shelf goes on a wall stretch no door / frame / window covers, and the tree on
## a free floor corner (both re-checked when the furniture moves).
func relayout() -> void:
	_relayout_t = 0.0   # review round Q: the 1 s period starts after this pass, not mid-way
	var before := _decor_pose()
	var poly := _poly()
	shelf_ab = []
	tree_at = Vector2.INF
	shelf_blocked = false
	if poly.size() < 3:
		_relayout_commit(before)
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
	sprite_mode = false
	if decor == "xmas" and room != null and use_art:
		if art == null:
			art = RoomXmasArt.get_art()
		if art.ok:
			_layout_art()
	if not sprite_mode:
		_clear_art()
		if decor != "xmas" and art != null:   # round I TECH 3: season over: release + forget
			art = null
			RoomXmasArt.release_cache()
	tet_mode = false
	if decor == "tet" and room != null and use_art:
		if tet_art == null:
			tet_art = RoomTetArt.get_art()
		if tet_art.ok:
			_layout_tet()
	if not tet_mode:
		_clear_tet()
		if decor != "tet" and tet_art != null:
			tet_art = null
			RoomTetArt.release_cache()
	if garland != null and garland.has_method("set_suppressed"):
		garland.set_suppressed(sprite_mode)
	if decor == "xmas" and room != null and not sprite_mode:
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
	_relayout_commit(before)

## Round G art: a free floor cell for the tree (by the back walls first, its sprite clear of the
## doors / windows / wall pieces when possible) and the light strings along both back walls, two
## cells each, skipping any stretch over window_curtain_pink or a door.
func _layout_art() -> void:
	tree_cell = _free_floor_cell(Vector2(-28, -84), Vector2(56, 150))
	light_segments = xmas_segments()
	sprite_mode = tree_cell.x >= 0 or not light_segments.is_empty()
	tree_at = Iso.tile_top(tree_cell) if tree_cell.x >= 0 else Vector2.INF
	_sync_art()

## A free floor cell by the back walls (its sprite box [off, size] from P clear of the doors /
## windows / wall pieces when possible); (-1, -1) when the floor is full.
func _free_floor_cell(off: Vector2, size: Vector2, skip := {}) -> Vector2i:
	var sz: Vector2i = room.size
	var taken := skip.duplicate()
	var blocked = room.get("_blocked")
	if typeof(blocked) == TYPE_DICTIONARY:
		for c in blocked:
			taken[c] = true
	var doors = room.get("_doors")
	if doors is Array:
		for d in doors:
			taken[d] = true
	var cells: Array = []
	for y in sz.y:
		for x in sz.x:
			if not taken.has(Vector2i(x, y)):
				cells.append(Vector2i(x, y))
	cells.sort_custom(func(u, v): return mini(u.x, u.y) * 10 + u.x + u.y < mini(v.x, v.y) * 10 + v.x + v.y)
	var bl := _blockers(60.0)
	for c in cells:
		if _clear(Rect2(Iso.tile_top(c) + off, size), bl):
			return c
	return cells[0] if not cells.is_empty() else Vector2i(-1, -1)

## The Christmas strings' [side, pos] along both back walls, two cells each, skipping any
## stretch over window_curtain_pink or a door.
func xmas_segments() -> Array:
	var out: Array = []
	var sz: Vector2i = room.size
	var doors = room.get("_doors")
	var wall_cells := {"R": {}, "L": {}}
	for n in room.placement_nodes():
		if n is FurnitureNode and is_instance_valid(n) and n.layer == "WALL" and str(n.furniture_id) in RoomXmasArt.AVOID_WALL_IDS:
			var side := "R" if (n.rotation_q & 1) == 0 else "L"
			for yy in range(n.tile_rect.position.y, n.tile_rect.end.y):
				for xx in range(n.tile_rect.position.x, n.tile_rect.end.x):
					wall_cells[side][Vector2i(xx, yy)] = true
	if doors is Array:
		for d in doors:
			if d.y <= 0:
				wall_cells["R"][Vector2i(d.x, 0)] = true
			if d.x <= 0:
				wall_cells["L"][Vector2i(0, d.y)] = true
	var x := 0
	while x + 2 <= sz.x:
		if not wall_cells["R"].has(Vector2i(x, 0)) and not wall_cells["R"].has(Vector2i(x + 1, 0)):
			out.append(["R", Vector2i(x, 0)])
		x += 2
	var y := 0
	while y + 2 <= sz.y:
		if not wall_cells["L"].has(Vector2i(0, y)) and not wall_cells["L"].has(Vector2i(0, y + 1)):
			out.append(["L", Vector2i(0, y)])
		y += 2
	return out

## Wall cells ("R:x,y" / "L:x,y") a set of Christmas strings takes (Tet lanterns never share one).
static func segment_cells(segs: Array) -> Dictionary:
	var out := {}
	for sgm in segs:
		var c0: Vector2i = sgm[1]
		var step := Vector2i(1, 0) if str(sgm[0]) == "R" else Vector2i(0, 1)
		out["%s:%d,%d" % [sgm[0], c0.x, c0.y]] = true
		out["%s:%d,%d" % [sgm[0], c0.x + step.x, c0.y + step.y]] = true
	return out

# ---------------------------------------------------------------- Tet sprites
var tet_art: RoomTetArt = null
var tet_mode := false
var vase_cell := Vector2i(-1, -1)
var vase_node: RoomTetArt.VaseNode = null
var lantern_nodes: Array = []
var lantern_cells: Array = []       # [side, Vector2i cell, key]

## Lanterns on free 1x1 wall cells (never a Christmas-light cell, a clock / window / curtain
## piece or a door / window opening), alternating round and cylinder; the mai vase on a free
## floor cell away from the tree.
func _layout_tet() -> void:
	var sz: Vector2i = room.size
	# the Christmas strings chain both walls end to end, so only the ones actually hanging now
	# block a lantern cell (the two seasons never overlap on the calendar)
	var xmas_cells := segment_cells(light_segments if sprite_mode else [])
	var bad := {}
	for n in room.placement_nodes():
		if n is FurnitureNode and is_instance_valid(n) and n.layer == "WALL" and RoomTetArt.avoid_piece(str(n.furniture_id)):
			var side := "R" if (n.rotation_q & 1) == 0 else "L"
			for yy in range(n.tile_rect.position.y, n.tile_rect.end.y):
				for xx in range(n.tile_rect.position.x, n.tile_rect.end.x):
					bad["%s:%d,%d" % [side, xx, yy]] = true
	var def = room.get("room_def")
	if typeof(def) == TYPE_DICTIONARY:
		for key in ["doors", "windows"]:
			for d in def.get(key, []):
				var tt := Iso.parse_grid(d)
				if tt.y <= 0:
					bad["R:%d,0" % tt.x] = true
				if tt.x <= 0:
					bad["L:0,%d" % tt.y] = true
	lantern_cells = []
	var cands: Array = []
	for x in range(0, sz.x, 2):
		cands.append(["R", Vector2i(x, 0)])
	for y in range(1, sz.y, 2):
		cands.append(["L", Vector2i(0, y)])
	for c in cands:
		if lantern_cells.size() >= RoomTetArt.MAX_LANTERNS:
			break
		var k := "%s:%d,%d" % [c[0], c[1].x, c[1].y]
		if bad.has(k) or xmas_cells.has(k):
			continue
		var kind := "round" if lantern_cells.size() % 2 == 0 else "cyl"
		lantern_cells.append([c[0], c[1], "%s_%s" % [kind, c[0]]])
	var skip := {}
	if tree_cell.x >= 0:
		skip[tree_cell] = true
	# review round J: the vase goes where the player put it (Kotlin keeps the cell); until then it
	# waits, glowing, at the suggested free cell and a tap sets it there
	var placed := str(tet.get("vase", ""))
	var pc := placed.split(",")
	if pc.size() == 2 and pc[0].is_valid_int() and pc[1].is_valid_int() and int(pc[0]) < room.size.x and int(pc[1]) < room.size.y:
		vase_cell = Vector2i(int(pc[0]), int(pc[1]))
		vase_waiting = false
	else:
		# review round P UX P1 2: never on the desk-chair path (the cells in front of a desk / chair,
		# where Asa sits and stands up for the finish), so the mai does not stand in front of her
		var vskip := skip.duplicate()
		for c in desk_front_cells():
			vskip[c] = true
		vase_cell = _free_floor_cell(Vector2(-34, -66), Vector2(68, 130), vskip)
		vase_waiting = bool(tet.get("active", false)) and vase_cell.x >= 0 and vases_placed == 0
	tet_mode = vase_cell.x >= 0 or not lantern_cells.is_empty()
	_sync_tet()
	_layout_tray(skip)

func _sync_tet() -> void:
	if vase_cell.x >= 0:
		if vase_node == null or not is_instance_valid(vase_node):
			vase_node = RoomTetArt.VaseNode.new()
			vase_node.name = "TetMaiVase"
			vase_node.art = tet_art
		vase_node.position = Iso.tile_top(vase_cell)
		vase_node.cell = vase_cell
		vase_node.set("waiting", vase_waiting)
		room.add_entity(vase_node, Rect2(Vector2(vase_cell), Vector2(1, 1)), 0)
		vase_node.queue_redraw()
	while lantern_nodes.size() > lantern_cells.size():
		var ln = lantern_nodes.pop_back()
		if is_instance_valid(ln):
			ln.queue_free()
	var parent: Node = room.get("wall_items") if room.get("wall_items") != null else room
	for i in lantern_cells.size():
		if i >= lantern_nodes.size():
			var ln := RoomTetArt.LanternNode.new()
			ln.name = "TetLantern%d" % i
			ln.art = tet_art
			ln.phase = float(i) * 1.3
			parent.add_child(ln)
			lantern_nodes.append(ln)
		var node: RoomTetArt.LanternNode = lantern_nodes[i]
		node.key = str(lantern_cells[i][2])
		node.position = Iso.tile_top(lantern_cells[i][1])
		node.reduced_motion = reduced_motion
		node.queue_redraw()

## Review round P UX P1 2: the cells on the camera side of every desk / chair (and the 2 beyond,
## Asa's path to and from the seat).
func desk_front_cells() -> Array:
	var out: Array = []
	for n in room.placement_nodes():
		if not (n is FurnitureNode):
			continue
		var fid := str(n.furniture_id)
		if not (fid.begins_with("chair_") or fid.begins_with("desk_")):
			continue
		var r := Rect2i(n.tile_rect)
		for y in range(r.position.y - 1, r.end.y + 2):
			for x in range(r.position.x - 1, r.end.x + 2):
				var c := Vector2i(x, y)
				if r.has_point(c):
					continue
				if x >= r.end.x or y >= r.end.y:   # the front (camera) sides
					out.append(c)
	return out

## Round J: the tray on a free floor cell (away from the tree and the vase) while the chain runs.
func _layout_tray(skip: Dictionary) -> void:
	if not bool(tet.get("active", false)):
		_clear_tray()
		return
	var sk := skip.duplicate()
	if vase_cell.x >= 0:
		sk[vase_cell] = true
	tray_cell = _free_floor_cell(Vector2(-40, -44), Vector2(84, 56), sk)
	if tray_cell.x < 0:
		_clear_tray()
		return
	if tray_node == null or not is_instance_valid(tray_node):
		tray_node = TetTray.new()
		tray_node.name = "TetTray"
	tray_node.reduced_motion = reduced_motion
	tray_node.position = Iso.tile_top(tray_cell)
	room.add_entity(tray_node, Rect2(Vector2(tray_cell), Vector2(1, 1)), 0)
	var ids: Array = tet.get("fruitIds", []) if tet.get("fruitIds") is Array else []
	if tray_pending > ids.size():
		ids = ids.duplicate()
		while ids.size() < tray_pending and ids.size() < TetTray.ORDER.size():
			ids.append(TetTray.ORDER[ids.size()])
	if tray_node.fruits.size() != ids.size():
		tray_node.set_fruits(ids)
	tray_node.waiting = can_tray()
	tray_node.queue_redraw()

func _clear_tray() -> void:
	if tray_node != null and is_instance_valid(tray_node):
		if room != null:
			room.remove_entity(tray_node)
		tray_node.queue_free()
	tray_node = null
	tray_cell = Vector2i(-1, -1)

func can_tray() -> bool:
	return bool(tet.get("canTray", false)) and tray_pending < 0 and tray_node != null and is_instance_valid(tray_node)

## The tap on the tray: today's fruit goes on at once, Kotlin keeps the day (LOCAL_SET tet tray).
func tray_today() -> bool:
	if not can_tray():
		return false
	tray_pending = int(tet.get("fruits", 0)) + 1
	trays += 1
	tray_node.add_next()
	tray_node.waiting = false
	if on_tray.is_valid():
		on_tray.call()
	return true

func tray_rejected() -> void:
	tray_pending = -1
	relayout()

func place_vase() -> bool:
	if not vase_waiting or vase_cell.x < 0:
		return false
	vase_waiting = false
	vases_placed += 1
	if vase_node != null and is_instance_valid(vase_node):
		vase_node.set("waiting", false)
		vase_node.queue_redraw()
	if on_vase.is_valid():
		on_vase.call("%d,%d" % [vase_cell.x, vase_cell.y])
	return true

## Something of the Tết chain the player has not done yet (the recap waits behind it).
func tet_step_pending() -> bool:
	return can_tray() or vase_waiting or bool(tet.get("lixiOpen", false))

func _screen_rect(at: Vector2, r: Rect2) -> Rect2:
	var x := get_global_transform_with_canvas()
	return Rect2(x * (at + r.position), x * (at + r.end) - x * (at + r.position)).abs()

func tray_screen_rect() -> Rect2:
	return _screen_rect(tray_node.position, TetTray.tap_rect()) if tray_node != null and is_instance_valid(tray_node) else Rect2()

func vase_screen_rect() -> Rect2:
	return _screen_rect(Iso.tile_top(vase_cell), Rect2(Vector2(-30, -120), Vector2(60, 124))) if vase_cell.x >= 0 else Rect2()

func _clear_tet() -> void:
	_clear_tray()
	if vase_node != null and is_instance_valid(vase_node):
		if room != null:
			room.remove_entity(vase_node)
		vase_node.queue_free()
	vase_node = null
	vase_cell = Vector2i(-1, -1)
	for ln in lantern_nodes:
		if is_instance_valid(ln):
			ln.queue_free()
	lantern_nodes = []
	lantern_cells = []

func _sync_art() -> void:
	if tree_cell.x >= 0:
		if tree_node == null or not is_instance_valid(tree_node):
			tree_node = RoomXmasArt.TreeNode.new()
			tree_node.name = "XmasTree"
			tree_node.art = art
		tree_node.position = Iso.tile_top(tree_cell)
		room.add_entity(tree_node, Rect2(Vector2(tree_cell), Vector2(1, 1)), 0)
		tree_node.reduced_motion = reduced_motion
		tree_node.ornaments_shown = shown_ornaments()
		tree_node.can_hang = can_hang()
		tree_node.star_on = star_up()
		tree_node.star_waiting = can_place_star()
		tree_node.queue_redraw()
	elif tree_node != null and is_instance_valid(tree_node):
		room.remove_entity(tree_node)
		tree_node.queue_free()
		tree_node = null
	while light_nodes.size() > light_segments.size():
		var ln = light_nodes.pop_back()
		if is_instance_valid(ln):
			ln.queue_free()
	var parent: Node = room.get("wall_items") if room.get("wall_items") != null else room
	for i in light_segments.size():
		if i >= light_nodes.size():
			var ln := RoomXmasArt.LightsNode.new()
			ln.name = "XmasLights%d" % i
			ln.art = art
			parent.add_child(ln)
			light_nodes.append(ln)
		var node: RoomXmasArt.LightsNode = light_nodes[i]
		node.side = str(light_segments[i][0])
		node.position = Iso.tile_top(light_segments[i][1])
		node.reduced_motion = reduced_motion
		node.queue_redraw()

func _clear_art() -> void:
	if tree_node != null and is_instance_valid(tree_node):
		if room != null:
			room.remove_entity(tree_node)
		tree_node.queue_free()
	tree_node = null
	tree_cell = Vector2i(-1, -1)
	for ln in light_nodes:
		if is_instance_valid(ln):
			ln.queue_free()
	light_nodes = []
	light_segments = []

func _process(delta: float) -> void:
	_relayout_t += delta
	if _relayout_t >= 1.0 and (not keepsakes.is_empty() or decor in ["xmas", "tet"]):
		_relayout_t = 0.0
		relayout()
		queue_redraw()
	if sprite_mode and tree_node != null and is_instance_valid(tree_node) and (tree_node.star_waiting != can_place_star() or tree_node.can_hang != can_hang()):
		tree_node.star_waiting = can_place_star()
		tree_node.can_hang = can_hang()
		tree_node.queue_redraw()
	if decor == "" or reduced_motion:
		return
	_t += delta
	queue_redraw()

func _poly() -> PackedVector2Array:
	return Iso.floor_wall_polygon(room.size) if room != null else PackedVector2Array()

## Room-local points of the decor pieces (tests and the capture check). Round G: a piece whose
## box would cover a wall feature (clock, window, curtain, frame, door) moves along the wall or is
## dropped, so lanterns never cover them.
var decor_skipped := 0
func decor_points() -> Array:
	var out: Array = []
	var poly := _poly()
	if poly.size() < 3 or decor == "":
		return out
	var a: Vector2 = poly[1] + Vector2(0, 26)
	var b: Vector2 = poly[2] + Vector2(0, 26)
	var bl := _blockers()
	var n := 5
	decor_skipped = 0
	for i in n:
		var placed := false
		for nudge in [0.0, 0.06, -0.06, 0.1, -0.1]:
			var u := clampf((i + 0.5) / n + nudge, 0.04, 0.96)
			var p: Vector2 = a.lerp(b, u)
			if _clear(piece_box(p), bl) and not out.any(func(q): return (q as Vector2).distance_to(p) < 30.0):
				out.append(p)
				placed = true
				break
		if not placed:
			decor_skipped += 1
	return out

## The box a hanging piece covers (string, lantern, tassel).
static func piece_box(p: Vector2) -> Rect2:
	return Rect2(p + Vector2(-13, -20), Vector2(26, 52))

## Round G UX 11: the light string, anchored along the back wall with a sag between anchors
## (a catenary-ish parabola per segment, following the iso wall slope). Room-local points.
func light_string() -> PackedVector2Array:
	var pts := PackedVector2Array()
	var poly := _poly()
	if poly.size() < 3:
		return pts
	var a: Vector2 = poly[1] + Vector2(0, 14)
	var b: Vector2 = poly[2] + Vector2(0, 14)
	var per := 8
	for sgm in LIGHT_SEGMENTS:
		for k in per + (1 if sgm == LIGHT_SEGMENTS - 1 else 0):
			var u := float(k) / float(per)
			var g := (float(sgm) + u) / float(LIGHT_SEGMENTS)
			pts.append(a.lerp(b, g) + Vector2(0, LIGHT_SAG * 4.0 * u * (1.0 - u)))
	return pts

## Bulbs along the string, skipping any over a wall feature.
func light_bulbs() -> Array:
	var out: Array = []
	if sprite_mode:
		for sgm in light_segments:
			var anc: Vector2 = RoomXmasArt.LIGHTS_ANCHOR_R if str(sgm[0]) == "R" else RoomXmasArt.LIGHTS_ANCHOR_L
			for b in RoomXmasArt.bulbs(str(sgm[0])):
				out.append(Iso.tile_top(sgm[1]) - anc + (b as Vector2))
		return out
	var s := light_string()
	var bl := _blockers()
	for i in range(2, s.size() - 1, 3):
		var p: Vector2 = s[i] + Vector2(0, 4)
		if _clear(Rect2(p - Vector2(6, 6), Vector2(12, 14)), bl):
			out.append(p)
	return out

## The star's room-local spot on the tree (place it when the 7 ornaments are up).
func star_point() -> Vector2:
	if sprite_mode and tree_at != Vector2.INF:
		return tree_at + RoomXmasArt.TreeNode.top_star_point()
	return tree_at + Vector2(0, -58) if tree_at != Vector2.INF else Vector2.INF

## Where the waiting star is drawn (and tapped).
func waiting_star_point() -> Vector2:
	if sprite_mode and tree_at != Vector2.INF:
		return tree_at + RoomXmasArt.TreeNode.waiting_star_point()
	return star_point() + Vector2(26, 6)

func star_up() -> bool:
	return bool(xmas.get("starPlaced", false)) or star_placed_now

func can_place_star() -> bool:
	return decor == "xmas" and bool(xmas.get("starReady", false)) and not star_up() and tree_at != Vector2.INF

## Places the star (tap on the floating star by the tree): Kotlin keeps it as a flag.
func place_star() -> bool:
	if not can_place_star():
		return false
	star_placed_now = true
	if tree_node != null and is_instance_valid(tree_node):
		tree_node.star_on = true
		tree_node.star_waiting = false
		tree_node.queue_redraw()
	if on_place_star.is_valid():
		on_place_star.call(str(xmas.get("starFlag", "")))
	queue_redraw()
	return true

## Round H GAME 2: ornaments on the tree (Kotlin's count, or the one just hung before it confirms).
func shown_ornaments() -> int:
	return clampi(maxi(int(xmas.get("ornaments", 0)), hang_pending), 0, RoomXmasArt.ORNAMENT_BOXES.size())

## Today's ornament can still go on (Kotlin's life.xmas.canHang, nothing waiting).
func can_hang() -> bool:
	return decor == "xmas" and bool(xmas.get("canHang", false)) and hang_pending < 0 and tree_at != Vector2.INF

## The tap on the tree: today's ornament goes on at once, Kotlin keeps the day (LOCAL_SET xmas hang).
func hang_today() -> bool:
	if not can_hang():
		return false
	hang_pending = int(xmas.get("ornaments", 0)) + 1
	hangs += 1
	if tree_node != null and is_instance_valid(tree_node):
		tree_node.hang_one()
	if on_hang.is_valid():
		on_hang.call()
	queue_redraw()
	return true

## Kotlin said no (hung_today, full, not_season): show its count again.
func hang_rejected() -> void:
	hang_pending = -1
	relayout()
	queue_redraw()

## Screen-space tap box of the tree (for the tap and the overlap check).
func tree_screen_rect() -> Rect2:
	if tree_at == Vector2.INF:
		return Rect2()
	var r := RoomXmasArt.TreeNode.tap_rect() if sprite_mode else Rect2(Vector2(-22, -78), Vector2(44, 84))
	var x := get_global_transform_with_canvas()
	var a: Vector2 = x * (tree_at + r.position)
	var b: Vector2 = x * (tree_at + r.end)
	return Rect2(a, b - a).abs()

func _unhandled_input(ev: InputEvent) -> void:
	var pressed: bool = (ev is InputEventMouseButton and ev.pressed and ev.button_index == MOUSE_BUTTON_LEFT) or (ev is InputEventScreenTouch and ev.pressed)
	if not pressed:
		return
	var local: Vector2 = get_global_transform_with_canvas().affine_inverse() * (ev.position as Vector2)
	if can_place_star() and local.distance_to(waiting_star_point()) <= maxf(26.0, ScreenLayout.dp(24.0)):
		place_star()
		get_viewport().set_input_as_handled()
		return
	if can_hang() and tree_screen_rect().grow(ScreenLayout.dp(8.0)).has_point(ev.position as Vector2):
		hang_today()
		get_viewport().set_input_as_handled()
		return
	if can_tray() and tray_screen_rect().grow(ScreenLayout.dp(8.0)).has_point(ev.position as Vector2):
		tray_today()
		get_viewport().set_input_as_handled()
		return
	if vase_waiting and vase_screen_rect().grow(ScreenLayout.dp(6.0)).has_point(ev.position as Vector2):
		place_vase()
		get_viewport().set_input_as_handled()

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
		"newyear":
			_draw_newyear()
		"midautumn":
			_draw_midautumn()

const SHELF_ART_DIR := "res://assets/keepsakes/"
const CODE_KEEPSAKES := false
var keepsakes_drawn := 0   # tests: keepsake items drawn (art only)
var code_keepsakes_drawn := 0   # tests: code-drawn keepsake shapes (none while CODE_KEEPSAKES is off)
func _keepsake_art(id: String) -> Texture2D:
	var p := SHELF_ART_DIR + "keepsake_%s.png" % id
	return load(p) as Texture2D if ResourceLoader.exists(p) else null

func _draw_shelf() -> void:
	keepsakes_drawn = 0
	code_keepsakes_drawn = 0
	var slots := shelf_slots()
	if slots.is_empty():
		return
	var a: Vector2 = shelf_ab[0]
	var b: Vector2 = shelf_ab[1]
	draw_line(a, b, Color(0.72, 0.52, 0.4), 5.0)
	draw_line(a + Vector2(0, 3), b + Vector2(0, 3), Color(0.55, 0.38, 0.3), 2.0)
	# review round M UX 9: the code-drawn keepsakes (a mint box, frames, charms) read as stray
	# boxes; until painted shelf art lands (SHELF_ART_DIR/keepsake_<id>.png) only real art is drawn
	for i in slots.size():
		var p: Vector2 = slots[i]
		var id: String = keepsakes[i]
		var art := _keepsake_art(id)
		if art != null:
			var sz := Vector2(art.get_size()) / 2.0
			draw_texture_rect(art, Rect2(p - Vector2(sz.x * 0.5, sz.y), sz), false)
			keepsakes_drawn += 1
			continue
		if not CODE_KEEPSAKES:
			continue
		code_keepsakes_drawn += 1
		# round G: the story's choice shows: variant 1 swaps the shape and the colour, plus a mark
		var v := int(variants.get(id, -1))
		var c: Color = KEEP_COLORS[(abs(id.hash()) + (2 if v == 1 else 0)) % KEEP_COLORS.size()]
		if v >= 0:
			draw_circle(p + Vector2(7, -16), 2.5, Color(1.0, 0.86, 0.3) if v == 0 else Color(0.55, 0.8, 1.0))
		match (abs(id.hash()) + maxi(v, 0)) % 3:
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
	if tet_mode:
		return   # the lantern and mai vase sprites draw themselves (code drawing = fallback)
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

func _draw_lights(cols: Array) -> void:
	var str_pts := light_string()
	if str_pts.size() < 2:
		return
	draw_polyline(str_pts, Color(0.32, 0.4, 0.32), 1.4, true)
	var bulbs := light_bulbs()
	for i in bulbs.size():
		var on := reduced_motion or int(_t * 2.0 + i) % 2 == 0
		var c: Color = cols[i % cols.size()]
		draw_circle(bulbs[i], 4.5, c if on else c.darkened(0.35))
		if on:
			draw_circle(bulbs[i], 7.0, Color(c.r, c.g, c.b, 0.18))

func _draw_xmas() -> void:
	if sprite_mode:
		return   # the sprites draw themselves (tree in Entities, strings on WallItems)
	_draw_lights([Color(1, 0.4, 0.4), Color(1, 0.85, 0.4), Color(0.5, 0.9, 0.6), Color(0.6, 0.7, 1)])
	if tree_at == Vector2.INF:
		return
	var tr := tree_at + Vector2(0, -8)
	for k in 3:
		var h := 22.0 - k * 4.0
		var y := -k * 14.0
		draw_colored_polygon(PackedVector2Array([tr + Vector2(-h, y), tr + Vector2(h, y), tr + Vector2(0, y - 20)]), Color(0.3, 0.62, 0.42))
	draw_rect(Rect2(tr + Vector2(-4, 0), Vector2(8, 8)), Color(0.5, 0.32, 0.24))
	# round G: one ornament per day visited (up to 7)
	var orn := ornament_points()
	var ocols := [Color(0.92, 0.3, 0.35), Color(1.0, 0.82, 0.3), Color(0.55, 0.75, 1.0), Color(0.95, 0.6, 0.85)]
	for i in orn.size():
		draw_circle(orn[i], 3.6, ocols[i % ocols.size()])
		draw_circle(orn[i] + Vector2(-1, -1), 1.2, Color(1, 1, 1, 0.8))
	if star_up():
		draw_colored_polygon(_star(star_point(), 7.0), Color(1.0, 0.86, 0.3))
	elif can_place_star():
		# the star waits beside the tree, bobbing, until you tap it onto the top
		var bob := 0.0 if reduced_motion else sin(_t * 3.0) * 3.0
		var sp := star_point() + Vector2(26, 6 + bob)
		draw_circle(sp, 14.0, Color(1.0, 0.95, 0.7, 0.45))
		draw_colored_polygon(_star(sp, 9.0), Color(1.0, 0.86, 0.3))

## Room-local ornament spots on the tree, as many as life.xmas.ornaments (max 7).
func ornament_points() -> Array:
	var out: Array = []
	if tree_at == Vector2.INF:
		return out
	var n := shown_ornaments()
	if sprite_mode:
		for i in n:
			out.append(tree_at - RoomXmasArt.TREE_ANCHOR - Vector2(0, RoomXmasArt.FLOOR_LIFT) + (RoomXmasArt.ORNAMENT_BOXES[i] as Rect2).get_center())
		return out
	var tr := tree_at + Vector2(0, -8)
	var spots := [Vector2(-12, -4), Vector2(10, -6), Vector2(-6, -16), Vector2(8, -20), Vector2(-9, -30), Vector2(5, -34), Vector2(0, -44)]
	for i in n:
		out.append(tr + spots[i])
	return out

func _draw_newyear() -> void:
	# gold / silver tinsel along the wall, a few confetti bits
	_draw_lights([Color(1.0, 0.84, 0.35), Color(0.85, 0.85, 0.95)])
	var pts := decor_points()
	for i in pts.size():
		var p: Vector2 = pts[i] + Vector2(_sway(i), 0)
		for k in 5:
			var c := Color(1.0, 0.5 + 0.1 * k, 0.4 + 0.12 * (k % 3)) if k % 2 == 0 else Color(0.6, 0.8, 1.0)
			draw_rect(Rect2(p + Vector2(-10 + k * 5, 6 + (k * 7 + i * 3) % 18), Vector2(3, 5)), c)

func _draw_midautumn() -> void:
	# star lanterns (đèn ông sao) on strings, clear of the wall features
	var pts := decor_points()
	for i in pts.size():
		var p: Vector2 = pts[i] + Vector2(_sway(i), 0)
		draw_line(pts[i] - Vector2(0, 18), p, Color(0.5, 0.3, 0.2), 1.5)
		var c := Color(0.95, 0.35, 0.3) if i % 2 == 0 else Color(1.0, 0.78, 0.3)
		draw_colored_polygon(_star(p + Vector2(0, 10), 12.0), c)
		draw_circle(p + Vector2(0, 10), 3.0, Color(1, 0.95, 0.7))
		draw_line(p + Vector2(0, 21), p + Vector2(0, 30), Color(1.0, 0.8, 0.3), 2.0)

func _star(c: Vector2, r: float) -> PackedVector2Array:
	var p := PackedVector2Array()
	for i in 10:
		var a := -PI / 2 + i * PI / 5
		p.append(c + Vector2(cos(a), sin(a)) * (r if i % 2 == 0 else r * 0.45))
	return p
