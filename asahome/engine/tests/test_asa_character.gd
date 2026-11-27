## AsaCharacter + AsaController in the real main scene, driven through the bridge (fake transport).
extends RefCounted

const TestTiming = preload("res://tests/timing.gd")

const DT := 1.0 / 60.0

var tree
var main: AsaHomeMain
var tr
var ctl: AsaController
var asa: AsaCharacter

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "h-%d" % randi(), "type": type, "payload": payload}))

func _events(type: String) -> Array:
	var out := []
	for s in tr.received:
		var e = JSON.parse_string(s)
		if e["type"] == type:
			out.append(e["payload"])
	return out

func _g(v) -> Vector2i:
	return Iso.parse_grid(v, Vector2i(-99, -99))

func _clear() -> void:
	tr.received.clear()

func _run_until(cond: Callable, max_s := 20.0) -> bool:
	var t := 0.0
	while t < max_s:
		if cond.call():
			return true
		ctl.tick(DT)
		t += DT
	return bool(cond.call())

func _tick_for(s: float) -> void:
	var t := 0.0
	while t < s:
		ctl.tick(DT)
		t += DT

func _tap(tile: Vector2i) -> void:
	main.room.handle_tap(main.room.tile_to_viewport(tile))

func _z_before(a: Node2D, b: Node2D) -> bool:
	main.room.resort_now()
	return a.z_index < b.z_index

func run(t) -> void:
	tree = t
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	asa = ctl.asa
	var room := main.room
	t.check(ctl != null and asa != null and asa.get_parent() == room.entities, "AsaController installed; Asa node lives in Room/Entities")
	t.check(ctl.process_priority < room.process_priority, "controller processes before AsaRoom re-sorts depth")

	_push("host.hello", {"protocol": 1, "reducedMotion": false})
	_push("scene.load", AsaFixtures.home(1))
	t.check(asa.tile == Vector2i(3, 2) and asa.facing == "S" and asa.mode == AsaCharacter.Mode.IDLE, "scene.load places Asa at asa.pos (3,2) facing S")
	t.check(room._entity_info.has(asa) and room._entity_info[asa]["rect"] == Rect2(3.2, 2.2, 0.6, 0.6), "depth: feet rect registered Rect2(3.2,2.2,0.6,0.6)")
	t.check(room.is_walkable(Vector2i(3, 3)) and room.is_walkable(Vector2i(4, 4)) and asa.pathfinder.walkable(Vector2i(4, 4)), "rug tiles (3..4,3..4) walkable for Asa (ADR-009)")
	t.check(not asa.pathfinder.walkable(Vector2i(4, 6)) and not asa.pathfinder.walkable(Vector2i(1, 0)), "table and bed tiles blocked")
	ctl.tick(DT)
	var st := _events("event.asa_state")
	t.check(st.size() >= 1 and st[-1]["roomId"] == "home_main" and _g(st[-1]["pos"]) == Vector2i(3, 2) and st[-1]["anim"] == "IDLE", "event.asa_state after load {roomId,pos,facing,anim}")

	# ---- tap-to-move over the rug, constant speed, facing per segment
	_clear()
	_tap(Vector2i(3, 5))
	t.check(asa.mode == AsaCharacter.Mode.WALK and asa.anim == "WALK", "tile tap starts walking")
	var path := asa.path_tiles()
	t.check(Vector2i(3, 3) in path and Vector2i(3, 4) in path, "straight path crosses the walkable rug %s" % str(path))
	var p0 := asa.pos_g
	ctl.tick(0.1)
	var step := asa.pos_g.distance_to(p0)
	t.check(absf(step - AsaCharacter.SPEED * 0.1) < 1e-4 and asa.facing == "S", "constant speed: %.4f tiles in 0.1 s (= %.2f/s), facing S" % [step, AsaCharacter.SPEED])
	var speeds_ok := true
	var prev := asa.pos_g
	var on_blocked := false
	while asa.mode == AsaCharacter.Mode.WALK:
		ctl.tick(DT)
		var d := asa.pos_g.distance_to(prev)
		if asa.mode == AsaCharacter.Mode.WALK and absf(d - AsaCharacter.SPEED * DT) > 1e-4:
			speeds_ok = false
		if not room.is_walkable(Vector2i(floori(asa.pos_g.x), floori(asa.pos_g.y))):
			on_blocked = true
		prev = asa.pos_g
	t.check(speeds_ok and asa.tile == Vector2i(3, 5) and asa.pos_g == Vector2(3.5, 5.5), "arrives at (3,5) centre, speed constant every frame")
	t.check(not on_blocked, "never stands on a blocked tile")
	t.check(asa.anim == "IDLE", "IDLE after arrival")

	# ---- obstacle avoidance: table 2x2 at (4,6) covers (4..5, 6..7)
	asa.place_at(Vector2i(3, 7), "E")
	var plan := asa.walk_to(Vector2i(6, 7))
	var around := true
	for c in plan["path"]:
		if Rect2i(4, 6, 2, 2).has_point(c):
			around = false
	t.check(plan["reachable"] and around and plan["path"].size() - 1 == 7, "(3,7)->(6,7): goes around the table via row 5 (7 steps)")
	asa.place_at(Vector2i(3, 6), "E")
	plan = asa.walk_to(Vector2i(6, 6))
	var avoid := true
	for c in plan["path"]:
		if Rect2i(4, 6, 2, 2).has_point(c):
			avoid = false
	t.check(plan["reachable"] and avoid and plan["path"].size() - 1 == 5, "path (3,6)->(6,6) avoids the 2x2 table (5 steps) %s" % str(plan["path"]))
	var facings := {}
	while asa.mode == AsaCharacter.Mode.WALK:
		ctl.tick(DT)
		facings[asa.facing] = true
	t.check(facings.has("N") and facings.has("E") and facings.has("S"), "facing follows segments (N, E, S around the table): %s" % str(facings.keys()))

	# ---- depth while walking behind / in front of the table
	asa.place_at(Vector2i(4, 5), "E")
	ctl.tick(DT)
	var table := room.placement_node("p-table")
	t.check(_z_before(asa, table), "depth: Asa at (4,5) behind table (4..5,6..7) drawn first")
	asa.place_at(Vector2i(6, 6), "W")
	ctl.tick(DT)
	t.check(_z_before(table, asa), "depth: Asa at (6,6) in front of table drawn after")
	var regs := [0]
	var orig_rect = room._entity_info[asa]["rect"]
	asa.walk_to(Vector2i(6, 1))
	var last_rect = orig_rect
	for i in 60:
		ctl.tick(DT)
		if room._entity_info[asa]["rect"] != last_rect:
			regs[0] += 1
			last_rect = room._entity_info[asa]["rect"]
	t.check(regs[0] >= 1 and regs[0] < 20, "depth rect re-registered only when tile relations change (%d times in 60 frames)" % regs[0])
	_run_until(func(): return asa.mode == AsaCharacter.Mode.IDLE)
	t.check(room._entity_info[asa]["rect"].get_center().distance_to(asa.pos_g) < 0.01, "registered rect centred on the feet after the walk")

	# ---- interactions: sleep bed, sit sofa, read bookshelf
	asa.place_at(Vector2i(3, 2), "S")
	_clear()
	var bed := room.placement_node("p-bed")
	_tap(Vector2i(2, 0))
	t.check(asa.interaction_placement() == "p-bed" and asa.mode == AsaCharacter.Mode.WALK, "tap on bed: walking to its spot (tile tap swallowed)")
	t.check(asa.path_tiles()[-1] == Vector2i(1, 1), "bed spot rot0 = (1,1)")
	t.check(_run_until(func(): return asa.mode == AsaCharacter.Mode.POSE), "reaches the bed spot and poses")
	t.check(asa.anim == "SLEEP" and asa.sheet_state() == "sleep" and asa.tile == Vector2i(1, 1), "anim SLEEP, logical tile = spot (1,1)")
	t.check(asa.pos_g == Vector2(2.0, 0.5) and asa.facing == "S", "lies centred on the bed (1..2,0), body facing S (away from approach N)")
	t.check(room._entity_info[asa]["rect"] == Rect2(1, 0, 2, 1) and room._entity_info[asa]["bias"] == 1 and _z_before(bed, asa), "depth in pose: bed rect, bias +1, drawn right after the bed")
	var ix := _events("event.interaction")
	t.check(ix.size() == 1 and ix[0] == {"placementId": "p-bed", "kind": "SLEEP", "phase": "STARTED"}, "event.interaction STARTED {placementId,kind,phase} %s" % str(ix))
	_tick_for(60.0)
	t.check(asa.mode == AsaCharacter.Mode.POSE, "SLEEP has no timeout")
	_tap(Vector2i(1, 0))
	ix = _events("event.interaction")
	t.check(asa.mode == AsaCharacter.Mode.IDLE and asa.tile == Vector2i(1, 1) and ix[-1]["phase"] == "FINISHED" and ix[-1]["reason"] == "toggled", "tapping the bed again: gets up at the spot, FINISHED")

	_clear()
	_tap(Vector2i(0, 5))
	t.check(asa.interaction_placement() == "p-sofa", "tap on sofa")
	t.check(_run_until(func(): return asa.mode == AsaCharacter.Mode.POSE), "reaches sofa spot")
	t.check(asa.anim == "SIT" and asa.tile == Vector2i(1, 4) and asa.facing == "E" and asa.pos_g == Vector2(0.5, 4.5), "SIT on seat (0,4) facing E (sofa front)")
	_tick_for(AsaCharacter.POSE_TIMEOUT["SIT"] + 0.5)
	ix = _events("event.interaction")
	t.check(asa.mode == AsaCharacter.Mode.IDLE and ix.size() == 2 and ix[1]["phase"] == "FINISHED" and ix[1]["reason"] == "timeout", "SIT ends after its timeout (FINISHED/timeout)")

	_clear()
	_push("asa.command", {"command": "INTERACT", "placementId": "p-shelf"})
	t.check(asa.interaction_placement() == "p-shelf" and asa.path_tiles()[-1] == Vector2i(6, 3), "asa.command INTERACT bookshelf rot2 -> rotated spot (6,3)")
	t.check(_run_until(func(): return asa.mode == AsaCharacter.Mode.POSE), "reaches the bookshelf")
	t.check(asa.anim == "READ" and asa.facing == "E" and asa.pos_g == Vector2(6.5, 3.5), "READ standing at the spot facing the shelf (E)")
	t.check(asa.depth_bias() == 1 and room._entity_info[asa]["rect"] == Rect2(room.placement_node("p-shelf").tile_rect) and _z_before(room.placement_node("p-shelf"), asa), "READ shares the shelf rect, bias +1, drawn after the shelf (visible)")
	_push("asa.command", {"command": "WALK_TO", "target": {"x": 5, "y": 1}})
	ix = _events("event.interaction")
	t.check(ix[-1]["phase"] == "FINISHED" and ix[-1]["reason"] == "interrupted" and asa.mode == AsaCharacter.Mode.WALK, "WALK_TO while reading: FINISHED/interrupted, walks")
	_run_until(func(): return asa.mode == AsaCharacter.Mode.IDLE)

	# ---- interrupted approach -> CANCELLED
	_clear()
	asa.place_at(Vector2i(6, 7), "N")
	asa.interact("p-bed")
	_tick_for(0.3)
	_tap(Vector2i(5, 4))
	ix = _events("event.interaction")
	t.check(ix.size() == 1 and ix[0]["phase"] == "CANCELLED" and ix[0]["reason"] == "interrupted", "new tap during the approach: CANCELLED/interrupted")
	_run_until(func(): return asa.mode == AsaCharacter.Mode.IDLE)

	# ---- re-plan when scene.patch blocks the path mid-walk
	asa.place_at(Vector2i(0, 2), "E")
	asa.walk_to(Vector2i(6, 2))
	_tick_for(0.25)  # ~0.55 tiles along row 2
	t.check(Vector2i(3, 2) in asa.path_tiles(), "planned straight through (3,2)")
	_push("scene.patch", {"revision": 2, "upserts": [AsaFixtures.pl("p-new", "table_coffee_wood", 3, 2)], "removals": []})
	t.check(not asa.pathfinder.walkable(Vector2i(3, 2)), "patch applied: (3,2) now blocked for Asa")
	t.check(not (Vector2i(3, 2) in asa.path_tiles()) and asa.mode == AsaCharacter.Mode.WALK, "re-planned around the new table %s" % str(asa.path_tiles()))
	var crossed := false
	while asa.mode == AsaCharacter.Mode.WALK:
		ctl.tick(DT)
		if Vector2i(floori(asa.pos_g.x), floori(asa.pos_g.y)) == Vector2i(3, 2):
			crossed = true
	t.check(not crossed and asa.tile == Vector2i(6, 2), "arrives at (6,2) without entering the new furniture")

	# ---- furniture removed during approach -> CANCELLED/removed
	_clear()
	asa.place_at(Vector2i(6, 7), "N")
	asa.interact("p-sofa")
	_tick_for(0.2)
	_push("scene.patch", {"revision": 3, "upserts": [], "removals": ["p-sofa"]})
	ix = _events("event.interaction")
	t.check(ix.size() == 1 and ix[0]["phase"] == "CANCELLED" and ix[0]["reason"] == "removed", "sofa removed mid-approach: CANCELLED/removed")
	_run_until(func(): return asa.mode == AsaCharacter.Mode.IDLE)

	# ---- furniture moved during approach -> re-targets the new spot
	asa.place_at(Vector2i(3, 5), "N")
	asa.interact("p-shelf")
	_tick_for(0.2)
	_push("scene.patch", {"revision": 4, "upserts": [AsaFixtures.pl("p-shelf", "bookshelf_wide", 7, 4, 2)], "removals": []})
	t.check(asa.interaction_placement() == "p-shelf" and asa.path_tiles()[-1] == Vector2i(6, 5), "bookshelf moved mid-approach: new spot (6,5)")
	t.check(_run_until(func(): return asa.mode == AsaCharacter.Mode.POSE) and asa.anim == "READ", "reads at the moved shelf")
	_clear()
	_push("scene.patch", {"revision": 5, "upserts": [AsaFixtures.pl("p-shelf", "bookshelf_wide", 7, 0, 2)], "removals": []})
	ix = _events("event.interaction")
	t.check(asa.mode == AsaCharacter.Mode.IDLE and ix.size() == 1 and ix[0]["phase"] == "FINISHED" and ix[0]["reason"] == "layout_changed", "shelf moved while reading: FINISHED/layout_changed")

	# ---- unreachable spot (ADR-007: skip) and unreachable tile (nearest + event)
	_clear()
	# wall off the bed spot (1,1): block (0,1),(2,1),(1,2)
	_push("scene.patch", {"revision": 6, "upserts": [AsaFixtures.pl("b1", "plant_potted", 0, 1), AsaFixtures.pl("b2", "plant_potted", 2, 1), AsaFixtures.pl("b3", "plant_potted", 1, 2)], "removals": []})
	asa.place_at(Vector2i(5, 5), "N")
	var ok := asa.interact("p-bed")
	ix = _events("event.interaction")
	t.check(not ok and ix.size() == 1 and ix[0]["phase"] == "CANCELLED" and ix[0]["reason"] == "unreachable" and asa.mode == AsaCharacter.Mode.IDLE, "unreachable bed spot: CANCELLED/unreachable, Asa stays")
	_clear()
	ctl._last_state_t = -INF
	plan = asa.walk_to(Vector2i(1, 1))
	t.check(not plan["reachable"] and plan["goal"] != Vector2i(1, 1), "walk to enclosed (1,1): goes to nearest reachable %s" % str(plan["goal"]))
	ctl.tick(DT)
	st = _events("event.asa_state")
	t.check(st.size() >= 1 and st[-1].get("reachable") == false and _g(st[-1]["target"]) == Vector2i(1, 1), "event.asa_state carries reachable:false + target %s" % str(st))
	_run_until(func(): return asa.mode == AsaCharacter.Mode.IDLE)
	t.check(asa.tile == plan["goal"], "stops at the fallback tile")
	_push("scene.patch", {"revision": 7, "upserts": [], "removals": ["b1", "b2", "b3"]})

	# ---- asa.state throttle <= 2 Hz
	asa.place_at(Vector2i(0, 7), "E")
	_tick_for(1.0)
	_clear()
	var times := []
	var t_acc := 0.0
	asa.walk_to(Vector2i(7, 7))
	var n0 := 0
	var walk_s := 7.0 / AsaCharacter.SPEED  # 7 tiles at the configured speed
	while t_acc < walk_s * 3.0:  # path may detour around furniture
		ctl.tick(DT)
		t_acc += DT
		var n := _events("event.asa_state").size()
		if n != n0:
			times.append(ctl._last_state_t)
			n0 = n
		if asa.mode == AsaCharacter.Mode.IDLE and t_acc > 0.5:
			break
	_tick_for(0.6)  # let the throttled final state flush
	var min_gap := INF
	for i in range(1, times.size()):
		min_gap = minf(min_gap, times[i] - times[i - 1])
	t.check(times.size() >= 3 and min_gap >= 0.5 - 1e-6, "event.asa_state throttled: %d events, min gap %.3f s (>= 0.5)" % [times.size(), min_gap])
	t.check(_g(_events("event.asa_state")[-1]["pos"]) == Vector2i(7, 7) and _events("event.asa_state")[-1]["anim"] == "IDLE", "final asa_state reports arrival (7,7) IDLE")

	# ---- lifecycle pause
	asa.walk_to(Vector2i(0, 7))
	ctl.tick(DT)
	_push("app.lifecycle", {"state": "PAUSED"})
	_clear()
	var frozen := asa.pos_g
	_tick_for(2.0)
	t.check(asa.pos_g == frozen and _events("event.asa_state").is_empty(), "PAUSED: no movement, no events")
	t.check(main.get_tree().paused, "PAUSED also pauses the tree (Asa nodes are PAUSABLE)")
	_push("app.lifecycle", {"state": "RESUMED"})
	ctl.tick(DT)
	t.check(asa.pos_g != frozen, "RESUMED: walking continues")
	_run_until(func(): return asa.mode == AsaCharacter.Mode.IDLE)

	# ---- edit mode: taps ignored
	_push("edit.mode", {"enabled": true})
	var before := asa.tile
	_tap(Vector2i(4, 1))
	t.check(asa.mode == AsaCharacter.Mode.IDLE and asa.tile == before, "edit mode: taps do not move Asa")
	_push("edit.mode", {"enabled": false})

	# ---- idle behaviour + reduced motion
	ctl.idle_enabled = true
	asa.place_at(Vector2i(3, 4), "S")
	var moved := _run_until(func(): return asa.mode == AsaCharacter.Mode.WALK or asa.facing != "S", 16.0)
	t.check(moved, "idle: wanders or looks around within 16 s")
	_run_until(func(): return asa.mode == AsaCharacter.Mode.IDLE)
	_push("host.hello", {"protocol": 1, "reducedMotion": true})
	asa.place_at(Vector2i(3, 4), "S")
	var t0 := asa.tile
	var still := not _run_until(func(): return asa.mode == AsaCharacter.Mode.WALK or asa.facing != "S" or asa.tile != t0, 40.0)
	t.check(still and asa.reduced_motion, "reduced motion: no autonomous wander/turns for 40 s")
	var rm_plan := asa.walk_to(Vector2i(3, 7))
	t.check(asa.mode == AsaCharacter.Mode.WALK, "reduced motion: a requested walk is accepted")
	ctl.tick(DT)
	t.check(asa.mode == AsaCharacter.Mode.IDLE and asa.tile == rm_plan["goal"] and asa.frame_index() == 0, "reduced motion: Asa appears at the goal on the next tick (no gliding walk), frame 0")
	_run_until(func(): return asa.mode == AsaCharacter.Mode.IDLE)
	ctl.idle_enabled = false
	_push("host.hello", {"protocol": 1, "reducedMotion": false})

	# ---- commands IDLE / SET_OUTFIT / unknown
	asa.walk_to(Vector2i(7, 0))
	_tick_for(0.2)
	_push("asa.command", {"command": "IDLE"})
	_run_until(func(): return asa.mode == AsaCharacter.Mode.IDLE, 2.0)
	t.check(asa.mode == AsaCharacter.Mode.IDLE and asa.tile.distance_to(Vector2i(3, 7)) <= 1.0, "IDLE: stops at the next tile centre %s" % str(asa.tile))
	_push("asa.command", {"command": "SET_OUTFIT", "outfit": "PAJAMA"})
	t.check(asa.outfit == "PAJAMA", "SET_OUTFIT PAJAMA")
	_clear()
	_push("asa.command", {"command": "DANCE"})
	t.check(_events("engine.error").size() == 1 and _events("engine.error")[0]["code"] == "invalid_command", "unknown command -> engine.error invalid_command")

	# ---- Asa outside the active room enters at the door; layout covering her tile relocates her
	var other := AsaFixtures.home(10)
	other["asa"] = {"outfit": "OFFICE", "roomId": "elsewhere", "pos": {"x": 1, "y": 1}, "facing": "N"}
	_push("scene.load", other)
	t.check(asa.tile == Vector2i(0, 6) and asa.outfit == "OFFICE", "asa.roomId != active room: enters at the door (0,6), outfit OFFICE")
	_push("scene.patch", {"revision": 11, "upserts": [AsaFixtures.pl("p-cover", "plant_potted", 0, 6)], "removals": []})
	t.check(asa.tile != Vector2i(0, 6) and asa.pathfinder.walkable(asa.tile), "furniture placed on Asa's tile: snapped to nearest walkable %s" % str(asa.tile))

	# ---- per-frame cost while walking across the 16x12 villa (controller tick + lazy depth resort)
	_push("scene.load", DemoScene.villa(40))
	asa.place_at(Vector2i(1, 11), "E")
	asa.walk_to(Vector2i(14, 0))
	var frames := 0
	var walk_ms: Array = []   # round M tech P2 2: per-frame samples through TestTiming
	while asa.mode == AsaCharacter.Mode.WALK and frames < 2000:
		var a0 := Time.get_ticks_usec()
		ctl.tick(DT)
		if room._sort_dirty:
			room.resort_now()
		walk_ms.append((Time.get_ticks_usec() - a0) / 1000.0)
		frames += 1
	var walk_ok := TestTiming.ok("villa walk per frame (Asa tick + depth resort when dirty)", walk_ms, 1.0)
	t.check(asa.tile == Vector2i(14, 0) and walk_ok, "villa corner-to-corner walk arrives; avg < 1 ms/frame over %d frames" % frames)

	# ---- no engine writes: Asa never sends request.*
	var req := 0
	for s in tr.received:
		if JSON.parse_string(s)["type"].begins_with("request."):
			req += 1
	t.check(req == 0, "Asa layer sent no request.* (Kotlin authoritative)")
	main.get_tree().paused = false
	main.queue_free()
	await t.process_frame
	tr = null
