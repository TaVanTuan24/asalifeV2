## FurnitureEditorSession: preview validation, request shapes, pending/reject/accept handling, no optimistic mutation.
extends RefCounted

var sent := []

func _def(id: String, w: int, h: int, rots := [0, 1, 2, 3], layer := "FLOOR", surface := false, walkable := false) -> Dictionary:
	return {"furnitureId": id, "footprint": {"w": w, "h": h}, "rotations": rots, "layer": layer, "spriteKey": id,
		"anchor": {"x": 0, "y": 0}, "walkable": walkable, "hasSurface": surface, "interactionSpots": []}

func _pl(id: String, fid: String, x: int, y: int, rot := 0, layer := "FLOOR", parent := "") -> Dictionary:
	var p := {"placementId": id, "furnitureId": fid, "roomId": "r", "pos": {"x": x, "y": y}, "rotation": rot, "layer": layer}
	if parent != "":
		p["parentId"] = parent
	return p

func scene(revision := 5) -> Dictionary:
	return {"houseId": "h", "revision": revision, "activeRoomId": "r",
		"rooms": [{"roomId": "r", "size": {"w": 6, "h": 4}, "wallStyleId": "w", "floorStyleId": "f",
			"doors": [{"x": 0, "y": 3}], "blocked": [{"x": 0, "y": 0}]}],
		"catalog": [_def("bed", 2, 1, [0, 2]), _def("chair", 1, 1), _def("shelf", 2, 1, [0, 1], "WALL"),
			_def("desk", 2, 1, [0, 1, 2, 3], "FLOOR", true), _def("lamp", 1, 1, [0, 1, 2, 3], "SURFACE"),
			_def("rug", 2, 2, [0, 1, 2, 3], "FLOOR", false, true), _def("fixed", 1, 1, [0])],
		"placements": [_pl("bed1", "bed", 1, 1), _pl("desk1", "desk", 3, 2), _pl("lamp1", "lamp", 3, 2, 0, "SURFACE", "desk1")],
		"asa": {}}

func _sender(type: String, payload: Dictionary) -> String:
	var op := str(payload.get("operationId", "op-%d" % (sent.size() + 1)))
	var p := payload.duplicate(true)
	p["operationId"] = op
	sent.append({"type": type, "payload": p})
	return op

func _keys(d: Dictionary) -> Array:
	var k := d.keys()
	k.sort()
	return k

func run(t) -> void:
	var st := HomeSceneState.new()
	t.check(st.apply_load(scene()) == HomeSceneState.OK_, "test scene loads")
	var s := FurnitureEditorSession.new(st)
	s.sender = _sender
	var snapshot := JSON.stringify(st.placements)

	# place from inventory
	t.check(s.begin_place("chair") and s.ghost["mode"] == "place" and s.validation["ok"], "begin_place auto-positions on a valid tile")
	s.set_ghost_pos(Vector2i(2, 1))
	t.check(not s.validation["ok"] and s.validation["detail"] == "overlap" and not s.can_confirm(), "ghost on bed -> red (overlap), confirm disabled")
	t.check(s.confirm() == "" and sent.is_empty(), "invalid ghost sends nothing")
	s.set_ghost_pos(Vector2i(0, 3))
	t.check(s.validation["detail"] == "door_tile", "door tile preview")
	s.set_ghost_pos(Vector2i(0, 0))
	t.check(s.validation["detail"] == "blocked_tile", "blocked tile preview")
	s.set_ghost_pos(Vector2i(5, 0))
	t.check(s.validation["ok"] and s.can_confirm(), "free tile -> green")
	var op := s.confirm()
	var m: Dictionary = sent[-1]
	t.check(op == "op-1" and m["type"] == "request.place", "confirm sends request.place")
	t.check(_keys(m["payload"]) == ["baseRevision", "furnitureId", "operationId", "pos", "roomId", "rotation"], "request.place shape (contract §5) %s" % [_keys(m["payload"])])
	t.check(m["payload"]["baseRevision"] == 5 and m["payload"]["pos"] == {"x": 5, "y": 0} and m["payload"]["roomId"] == "r" and m["payload"]["rotation"] == 0, "request.place values")
	t.check(s.is_pending() and not s.can_confirm() and not s.can_rotate(), "pending state locks the ghost")
	s.set_ghost_pos(Vector2i(4, 0))
	t.check(s.ghost["pos"] == Vector2i(5, 0) and s.confirm() == "" and sent.size() == 1, "no edits / no double send while pending")
	t.check(JSON.stringify(st.placements) == snapshot and st.revision == 5, "no optimistic mutation of HomeSceneState")
	t.check(s.on_result({"operationId": "other", "accepted": true, "revision": 6}) == "ignored" and s.is_pending(), "result for another op ignored")
	# reject
	t.check(s.on_result({"operationId": op, "accepted": false, "reason": "collision", "detail": "overlap", "revision": 5}) == "rejected", "rejected result")
	t.check(not s.is_pending() and s.has_ghost() and s.last_reject["reason"] == "collision" and s.last_reject["detail"] == "overlap", "reject keeps ghost + shows reason")
	t.check(JSON.stringify(st.placements) == snapshot, "reject changes nothing")
	# accept: wait for the authoritative patch
	var op2 := s.confirm()
	t.check(op2 == "op-2" and s.last_reject.is_empty(), "retry after reject sends a new operationId")
	t.check(s.on_result({"operationId": op2, "accepted": true, "revision": 6}) == "waiting_patch" and s.has_ghost() and s.is_pending(), "accepted -> waits for scene.patch")
	t.check(not st.placements.has(op2), "still nothing placed before scene.patch")
	st.apply_patch({"revision": 6, "upserts": [_pl(op2, "chair", 5, 0)], "removals": []})
	s.on_scene_changed()
	t.check(not s.has_ghost() and not s.is_pending() and s.last_success == "place", "scene.patch completes the placement")
	# stale revision
	s.begin_place("chair", Vector2i(5, 1))
	var op3 := s.confirm()
	t.check(sent[-1]["payload"]["baseRevision"] == 6, "baseRevision follows state.revision")
	t.check(s.on_result({"operationId": op3, "accepted": false, "reason": "stale_revision", "revision": 9}) == "resync", "stale_revision -> caller resyncs")
	s.cancel()
	t.check(not s.has_ghost(), "cancel drops the ghost")

	# rotation
	s.begin_place("bed", Vector2i(1, 3))
	t.check(s.ghost["rotation"] == 0 and s.can_rotate(), "bed rotations [0,2]")
	s.rotate()
	t.check(s.ghost["rotation"] == 2, "rotate skips disallowed 1 -> 2")
	s.rotate()
	t.check(s.ghost["rotation"] == 0, "rotate wraps 2 -> 0")
	s.begin_place("chair", Vector2i(4, 3))
	var seen := []
	for i in 4:
		s.rotate()
		seen.append(s.ghost["rotation"])
	t.check(seen == [1, 2, 3, 0], "chair rotates 0->1->2->3->0")
	s.begin_place("fixed", Vector2i(4, 3))
	t.check(not s.can_rotate() and not s.rotate(), "rotations [0] -> rotate disabled")
	s.cancel()
	# rotated footprint preview
	s.begin_place("desk", Vector2i(5, 2))
	t.check(s.validation["reason"] == "out_of_bounds", "desk 2x1 at x=5 out of bounds")
	s.rotate()
	t.check(s.ghost["rotation"] == 1 and s.ghost_cells() == [Vector2i(5, 2), Vector2i(5, 3)] and s.validation["ok"], "rotated 1x2 footprint fits")
	s.cancel()

	# WALL items (ADR-010)
	s.begin_place("shelf")
	t.check(s.validation["ok"] and ((s.ghost["rotation"] == 0 and s.ghost["pos"].y == 0) or (s.ghost["rotation"] == 1 and s.ghost["pos"].x == 0)), "wall ghost auto-placed on a back wall")
	s.set_ghost(Vector2i(2, 0), 0)
	t.check(s.validation["ok"], "shelf (2,0) rot0 ok")
	s.rotate()
	t.check(s.ghost["rotation"] == 1 and s.ghost["pos"] == Vector2i(0, 2) and s.validation["detail"] == "door_tile", "rotate switches wall (2,0)r0 -> (0,2)r1; covers door")
	s.set_ghost(Vector2i(2, 1), 0)
	t.check(s.validation["reason"] == "invalid_placement" and s.validation["detail"] == "not_on_wall", "off the wall -> not_on_wall")
	s.cancel()

	# SURFACE parent detection
	s.begin_place("lamp", Vector2i(4, 2))
	t.check(s.ghost["parentId"] == "desk1" and s.validation["ok"], "lamp over desk -> parentId desk1, ok")
	s.set_ghost_pos(Vector2i(3, 2))
	t.check(s.validation["detail"] == "overlap", "lamp onto lamp1 -> overlap")
	s.set_ghost_pos(Vector2i(0, 1))
	t.check(s.ghost["parentId"] == "" and s.validation["detail"] == "needs_surface", "lamp on floor -> needs_surface")
	s.set_ghost_pos(Vector2i(4, 2))
	s.confirm()
	t.check(sent[-1]["type"] == "request.place" and sent[-1]["payload"].get("parentId") == "desk1", "request.place carries parentId for SURFACE")
	s.on_result({"operationId": sent[-1]["payload"]["operationId"], "accepted": false, "reason": "collision", "revision": 6})
	s.cancel()

	# move existing
	t.check(s.begin_move("bed1") and s.validation["unchanged"] and not s.can_confirm(), "select bed1: unchanged -> confirm disabled")
	s.set_ghost_pos(Vector2i(4, 1))
	t.check(s.validation["ok"] and s.can_confirm(), "bed1 -> (4,1) green")
	var mop := s.confirm()
	m = sent[-1]
	t.check(m["type"] == "request.move" and _keys(m["payload"]) == ["baseRevision", "operationId", "placementId", "pos", "rotation"], "request.move shape")
	t.check(m["payload"]["placementId"] == "bed1" and m["payload"]["pos"] == {"x": 4, "y": 1} and st.placements["bed1"]["pos"] == {"x": 1, "y": 1}, "request.move values; bed not moved locally")
	s.on_result({"operationId": mop, "accepted": true, "revision": 7})
	st.apply_patch({"revision": 7, "upserts": [_pl("bed1", "bed", 4, 1)], "removals": []})
	s.on_scene_changed()
	t.check(not s.has_ghost() and s.last_success == "move", "move completes on patch")
	# parent with surface items (ADR-012)
	s.begin_move("desk1")
	t.check(s.validation["reason"] == "invalid_operation" and s.validation["detail"] == "has_surface_items" and not s.can_confirm(), "moving a desk with a lamp -> has_surface_items")
	t.check(s.can_remove() and s.children_of("desk1") == ["lamp1"], "remove allowed; lamp1 is a child")
	var rop := s.remove_selected()
	m = sent[-1]
	t.check(m["type"] == "request.remove" and _keys(m["payload"]) == ["baseRevision", "operationId", "placementId"] and m["payload"]["placementId"] == "desk1", "request.remove shape")
	t.check(st.placements.has("desk1"), "remove not applied before Kotlin answers")
	s.on_result({"operationId": rop, "accepted": true, "revision": 8})
	st.apply_patch({"revision": 8, "upserts": [], "removals": ["lamp1", "desk1"]})
	s.on_scene_changed()
	t.check(not s.has_ghost() and s.last_success == "remove" and not st.placements.has("lamp1"), "remove completes; children removed by Kotlin")

	# timeout: one idempotent resend, then give up
	s.begin_place("chair", Vector2i(3, 3))
	var top := s.confirm()
	var n := sent.size()
	t.check(s.tick(1.0) == "" and s.tick(6.0) == "retry", "no answer -> one retry")
	t.check(sent.size() == n + 1 and sent[-1]["payload"]["operationId"] == top and sent[-1]["payload"]["baseRevision"] == 8, "retry resends the same operationId + baseRevision")
	t.check(s.tick(7.0) == "timeout" and not s.is_pending() and s.last_reject["reason"] == "no_response", "second timeout -> no_response")
	s.cancel()

	# edit.mode payloads
	s.apply_edit_mode({"enabled": true, "pendingFurnitureId": "chair", "inventory": [{"furnitureId": "chair", "available": 0}]})
	t.check(s.enabled and s.has_ghost() and s.validation["reason"] == "quantity_exceeded", "inventory available 0 -> quantity_exceeded preview")
	s.apply_edit_mode({"enabled": true, "inventory": [{"furnitureId": "chair", "available": 2}]})
	s.revalidate()
	t.check(s.validation["ok"], "inventory refresh -> ok")
	s.apply_edit_mode({"enabled": false})
	t.check(not s.enabled and not s.has_ghost(), "edit.mode enabled:false exits and drops ghost")
	t.check(not s.begin_place("nope") and s.last_reject["reason"] == "unknown_furniture", "unknown furniture id rejected locally")
	# ghost target disappears on resync
	s.begin_move("bed1")
	var sc := scene(20)
	sc["placements"] = [_pl("chair9", "chair", 2, 2)]
	st.apply_load(sc)
	s.on_scene_changed()
	t.check(not s.has_ghost() and s.last_reject["detail"] == "unknown_placement", "moved placement gone after scene.load -> ghost dropped")
	# accepted result after the patch already arrived (patch-before-result order)
	s.begin_place("chair", Vector2i(4, 3))
	var aop := s.confirm()
	st.apply_patch({"revision": 21, "upserts": [_pl(aop, "chair", 4, 3)], "removals": []})
	s.on_scene_changed()
	t.check(s.is_pending(), "patch before result: still pending (not yet accepted)")
	t.check(s.on_result({"operationId": aop, "accepted": true, "revision": 21}) == "done" and not s.has_ghost(), "result after patch completes immediately")
