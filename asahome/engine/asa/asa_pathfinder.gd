## Grid pathfinding for Asa (engine-internal, deterministic).
##
## Choice: 4-neighbour A* (E, S, W, N only). Asa has 4-direction art (ADR-014 facings), so every
## path segment maps to exactly one facing, and diagonal "corner cutting" cannot happen by
## construction: a move always goes through a shared tile edge, never between two blocked tiles.
## Cost: 1 per step + TURN_COST per direction change. TURN_COST * (max turns) < 1, so paths are
## always shortest in steps; among equally short paths the one with fewest turns wins (less
## zig-zag, fewer facing flips). Heuristic: Manhattan distance (admissible and consistent).
## Search state = (tile, arrival direction). Walkable = AsaRoom.is_walkable (rugs/doormats are
## walkable, ADR-009; RoomDef.blocked and non-walkable FLOOR placements are not).
class_name AsaPathfinder
extends RefCounted

const DIRS: Array[Vector2i] = [Vector2i(1, 0), Vector2i(0, 1), Vector2i(-1, 0), Vector2i(0, -1)]  # E S W N
const TURN_COST := 0.001
const NO_DIR := 4

var size := Vector2i.ZERO
var _walk := PackedByteArray()
## Statistics of the last find_path call (for tests / perf report).
var last_expanded := 0
var _hk := PackedFloat64Array()
var _hv := PackedInt32Array()

func set_grid(p_size: Vector2i, is_walkable: Callable) -> void:
	size = p_size
	_walk.resize(maxi(size.x * size.y, 0))
	for y in size.y:
		for x in size.x:
			_walk[y * size.x + x] = 1 if bool(is_walkable.call(Vector2i(x, y))) else 0

## Grid from a size and a set of blocked tiles (Dictionary Vector2i -> anything).
func set_blocked(p_size: Vector2i, blocked: Dictionary) -> void:
	set_grid(p_size, func(t: Vector2i) -> bool: return not blocked.has(t))

func set_from_room(room) -> void:
	set_grid(room.size, room.is_walkable)

func in_bounds(t: Vector2i) -> bool:
	return t.x >= 0 and t.y >= 0 and t.x < size.x and t.y < size.y

func walkable(t: Vector2i) -> bool:
	return in_bounds(t) and _walk[t.y * size.x + t.x] == 1

## Shortest 4-neighbour path from `start` to `goal`, both included. [] when either end is not
## walkable or the goal is unreachable; [start] when start == goal.
func find_path(start: Vector2i, goal: Vector2i) -> Array[Vector2i]:
	var out: Array[Vector2i] = []
	last_expanded = 0
	if not walkable(start) or not walkable(goal):
		return out
	if start == goal:
		out.append(start)
		return out
	var n := size.x * size.y
	var ns := n * 5
	var g := PackedFloat64Array()
	g.resize(ns)
	g.fill(INF)
	var parent := PackedInt32Array()
	parent.resize(ns)
	parent.fill(-1)
	var closed := PackedByteArray()
	closed.resize(ns)
	_hk.clear()
	_hv.clear()
	var s0 := (start.y * size.x + start.x) * 5 + NO_DIR
	g[s0] = 0.0
	_push(_h(start, goal), s0)
	var goal_i := goal.y * size.x + goal.x
	var found := -1
	while _hv.size() > 0:
		var s := _pop()
		if closed[s] == 1:
			continue
		closed[s] = 1
		last_expanded += 1
		var cell := s / 5
		var dir := s % 5
		if cell == goal_i:
			found = s
			break
		var cx := cell % size.x
		var cy := cell / size.x
		for d in 4:
			var nx := cx + DIRS[d].x
			var ny := cy + DIRS[d].y
			if nx < 0 or ny < 0 or nx >= size.x or ny >= size.y:
				continue
			var ncell := ny * size.x + nx
			if _walk[ncell] == 0:
				continue
			var nsid := ncell * 5 + d
			if closed[nsid] == 1:
				continue
			var ng := g[s] + 1.0 + (TURN_COST if dir != NO_DIR and dir != d else 0.0)
			if ng < g[nsid] - 1e-9:
				g[nsid] = ng
				parent[nsid] = s
				var hh := float(absi(goal.x - nx) + absi(goal.y - ny))
				# tie-break on h: prefer states closer to the goal among equal f
				_push(ng + hh + hh * 1e-6, nsid)
	if found < 0:
		return out
	var rev: Array[Vector2i] = []
	var s := found
	while s >= 0:
		var c := s / 5
		rev.append(Vector2i(c % size.x, c / size.x))
		s = parent[s]
	rev.reverse()
	return rev

## Tiles reachable from `start` (BFS steps); Dictionary Vector2i -> steps. Empty if start blocked.
func reachable_from(start: Vector2i) -> Dictionary:
	var dist := {}
	if not walkable(start):
		return dist
	dist[start] = 0
	var q: Array[Vector2i] = [start]
	var qi := 0
	while qi < q.size():
		var c := q[qi]
		qi += 1
		for d in DIRS:
			var nt := c + d
			if walkable(nt) and not dist.has(nt):
				dist[nt] = dist[c] + 1
				q.append(nt)
	return dist

## Closest walkable tile to `t` (by squared distance, then y, then x). Returns `t` if walkable,
## (-1,-1) when the grid has no walkable tile.
func nearest_walkable(t: Vector2i) -> Vector2i:
	if walkable(t):
		return t
	var best := Vector2i(-1, -1)
	var best_d := 1 << 30
	for y in size.y:
		for x in size.x:
			var c := Vector2i(x, y)
			if not walkable(c):
				continue
			var d := (c - t).length_squared()
			if d < best_d:
				best_d = d
				best = c
	return best

## Plan a walk from `start` toward `target`.
## Returns {path: Array[Vector2i], goal: Vector2i, reachable: bool, start: Vector2i}.
## When `target` is blocked or unreachable, goal = the reachable tile closest to target
## (squared distance, then fewer steps, then y, x) and reachable = false.
func plan(start: Vector2i, target: Vector2i) -> Dictionary:
	var s := nearest_walkable(start)
	var res := {"path": [] as Array[Vector2i], "goal": s, "reachable": false, "start": s}
	if s.x < 0:
		return res
	var p := find_path(s, target) if walkable(target) else ([] as Array[Vector2i])
	if not p.is_empty():
		res["path"] = p
		res["goal"] = target
		res["reachable"] = true
		return res
	var reach := reachable_from(s)
	var best := s
	var best_key := [1 << 30, 1 << 30, 0, 0]
	for c in reach:
		var key := [(c - target).length_squared(), reach[c], c.y, c.x]
		if _lex_less(key, best_key):
			best_key = key
			best = c
	res["goal"] = best
	res["path"] = find_path(s, best)
	return res

static func _lex_less(a: Array, b: Array) -> bool:
	for i in a.size():
		if a[i] != b[i]:
			return a[i] < b[i]
	return false

static func _h(a: Vector2i, b: Vector2i) -> float:
	return float(absi(a.x - b.x) + absi(a.y - b.y))

# ---------------------------------------------------------------- binary min-heap

func _push(key: float, val: int) -> void:
	_hk.append(key)
	_hv.append(val)
	var i := _hk.size() - 1
	while i > 0:
		var p := (i - 1) >> 1
		if _hk[p] <= key:
			break
		_hk[i] = _hk[p]
		_hv[i] = _hv[p]
		i = p
	_hk[i] = key
	_hv[i] = val

func _pop() -> int:
	var top := _hv[0]
	var last := _hk.size() - 1
	var lk := _hk[last]
	var lv := _hv[last]
	_hk.resize(last)
	_hv.resize(last)
	if last == 0:
		return top
	var i := 0
	while true:
		var l := i * 2 + 1
		if l >= last:
			break
		var r := l + 1
		var c := r if r < last and _hk[r] < _hk[l] else l
		if _hk[c] >= lk:
			break
		_hk[i] = _hk[c]
		_hv[i] = _hv[c]
		i = c
	_hk[i] = lk
	_hv[i] = lv
	return top
