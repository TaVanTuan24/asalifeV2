## AsaPathfinder: A* correctness (blocked, no corner cutting, optimality, unreachable) + perf.
extends RefCounted
const TestTiming = preload("res://tests/timing.gd")

func _grid(w: int, h: int, blocked: Array) -> AsaPathfinder:
	var pf := AsaPathfinder.new()
	var b := {}
	for t in blocked:
		b[Vector2i(t[0], t[1])] = true
	pf.set_blocked(Vector2i(w, h), b)
	return pf

func _steps_ok(path: Array, pf: AsaPathfinder) -> bool:
	for i in path.size():
		if not pf.walkable(path[i]):
			return false
		if i > 0:
			var d: Vector2i = path[i] - path[i - 1]
			if absi(d.x) + absi(d.y) != 1:
				return false
	return true

func _turns(path: Array) -> int:
	var n := 0
	for i in range(2, path.size()):
		if path[i] - path[i - 1] != path[i - 1] - path[i - 2]:
			n += 1
	return n

func run(t) -> void:
	var pf := _grid(5, 5, [])
	var p := pf.find_path(Vector2i(0, 0), Vector2i(4, 0))
	t.check(p.size() == 5 and p[0] == Vector2i(0, 0) and p[-1] == Vector2i(4, 0), "straight path includes start and goal (%d tiles)" % p.size())
	var single := pf.find_path(Vector2i(2, 2), Vector2i(2, 2))
	t.check(single.size() == 1 and single[0] == Vector2i(2, 2), "start == goal -> [start]")
	p = pf.find_path(Vector2i(0, 0), Vector2i(3, 3))
	t.check(p.size() == 7 and _turns(p) == 1, "open grid (0,0)->(3,3): 6 steps with a single turn (turn penalty), turns=%d" % _turns(p))

	# wall with a gap at the bottom
	pf = _grid(6, 5, [[2, 0], [2, 1], [2, 2], [2, 3]])
	p = pf.find_path(Vector2i(0, 0), Vector2i(4, 0))
	t.check(_steps_ok(p, pf) and Vector2i(2, 4) in p, "detours through the only gap (2,4), never on blocked tiles")
	t.check(p.size() - 1 == 12, "detour length optimal: 12 steps (got %d)" % (p.size() - 1))

	# no corner cutting: (0,0) boxed in diagonally by (1,0) and (0,1)
	pf = _grid(3, 3, [[1, 0], [0, 1]])
	t.check(pf.find_path(Vector2i(0, 0), Vector2i(1, 1)).is_empty(), "no diagonal squeeze between two blocked tiles (corner cutting impossible)")
	pf = _grid(4, 4, [[1, 1]])
	p = pf.find_path(Vector2i(0, 0), Vector2i(2, 2))
	t.check(_steps_ok(p, pf) and p.size() == 5, "around a single block: 4 orthogonal steps, none diagonal")

	# blocked endpoints / unreachable
	pf = _grid(5, 5, [[3, 3]])
	t.check(pf.find_path(Vector2i(0, 0), Vector2i(3, 3)).is_empty(), "blocked goal -> no exact path")
	var plan := pf.plan(Vector2i(0, 0), Vector2i(3, 3))
	t.check(not plan["reachable"] and (plan["goal"] - Vector2i(3, 3)).length_squared() == 1 and _steps_ok(plan["path"], pf), "blocked goal -> nearest reachable neighbour %s" % str(plan["goal"]))
	# enclosed pocket on the right
	pf = _grid(6, 4, [[3, 0], [3, 1], [3, 2], [3, 3]])
	plan = pf.plan(Vector2i(0, 1), Vector2i(5, 1))
	t.check(not plan["reachable"] and plan["goal"] == Vector2i(2, 1), "unreachable pocket -> closest reachable tile (2,1), got %s" % str(plan["goal"]))
	t.check(plan["path"][-1] == Vector2i(2, 1) and _steps_ok(plan["path"], pf), "fallback path ends at the fallback goal")
	plan = pf.plan(Vector2i(3, 1), Vector2i(0, 0))
	t.check(plan["start"] != Vector2i(3, 1) and pf.walkable(plan["start"]), "blocked start snaps to the nearest walkable tile %s" % str(plan["start"]))

	# random grids: optimal length == BFS distance, reachability agrees with BFS
	var rng := RandomNumberGenerator.new()
	rng.seed = 51116
	var all_ok := true
	var cases := 0
	for trial in 300:
		var w := rng.randi_range(4, 16)
		var h := rng.randi_range(4, 12)
		var bl := []
		for i in int(w * h * rng.randf_range(0.1, 0.4)):
			bl.append([rng.randi_range(0, w - 1), rng.randi_range(0, h - 1)])
		var g := _grid(w, h, bl)
		var a := Vector2i(rng.randi_range(0, w - 1), rng.randi_range(0, h - 1))
		var b := Vector2i(rng.randi_range(0, w - 1), rng.randi_range(0, h - 1))
		if not g.walkable(a) or not g.walkable(b):
			continue
		cases += 1
		var bfs := g.reachable_from(a)
		var path := g.find_path(a, b)
		if bfs.has(b):
			if path.is_empty() or path.size() - 1 != bfs[b] or not _steps_ok(path, g) or path[0] != a or path[-1] != b:
				all_ok = false
		elif not path.is_empty():
			all_ok = false
	t.check(all_ok and cases > 150, "300 random grids (%d valid pairs): A* length == BFS distance, orthogonal steps, unreachable agrees" % cases)

	# rugs walkable + furniture blocked come from AsaRoom.is_walkable (checked in test_asa_character)

	# performance on the 16x12 villa (DemoScene.villa blocked tiles + furniture)
	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	main.handle_message({"v": 1, "id": "h-v", "type": "scene.load", "payload": DemoScene.villa(30)})
	var vf := AsaPathfinder.new()
	vf.set_from_room(main.room)
	t.check(vf.size == Vector2i(16, 12) and not vf.walkable(Vector2i(8, 4)) and not vf.walkable(Vector2i(3, 3)) and vf.walkable(Vector2i(4, 3)),
		"villa grid: RoomDef.blocked (8,4) and sofa (3,3) blocked, rug (4,3) walkable")
	var pairs := []
	rng.seed = 7
	while pairs.size() < 200:
		var a := Vector2i(rng.randi_range(0, 15), rng.randi_range(0, 11))
		var b := Vector2i(rng.randi_range(0, 15), rng.randi_range(0, 11))
		if vf.walkable(a) and vf.walkable(b):
			pairs.append([a, b])
	pairs.append([Vector2i(1, 11), Vector2i(14, 0)])  # far corners
	# round L tech P2 3: avg / p95 over repeats with a hard ceiling; the worst sample is only printed
	var samples := []
	for rep in 3:
		for pr in pairs:
			var t0 := Time.get_ticks_usec()
			var pp := vf.find_path(pr[0], pr[1])
			samples.append((Time.get_ticks_usec() - t0) / 1000.0)
	var plan_samples := []
	var full := {}
	for rep in 24:   # round N tech P2 4: n >= 20, gated on the median
		var t1 := Time.get_ticks_usec()
		full = vf.plan(Vector2i(1, 11), Vector2i(8, 4))  # blocked target -> BFS fallback + A*
		plan_samples.append((Time.get_ticks_usec() - t1) / 1000.0)
	t.check(TestTiming.ok("villa 16x12 A*", samples, 2.0), "villa path: avg < 2 ms, p95 under the ceiling (%s)" % [TestTiming.stats(samples)])
	t.check(TestTiming.ok_median("villa plan() with unreachable fallback", plan_samples, 4.0) and not full["reachable"], "villa unreachable plan incl. BFS fallback: median < 4 ms over >= 20 (%s)" % [TestTiming.stats(plan_samples)])
	main.queue_free()
	await t.process_frame
