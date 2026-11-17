## End-to-end editor flow in res://main.tscn with the fake bridge transport: edit.mode, ghost drag + grid
## snapping (gesture claim), HUD buttons, request.* on the wire, reject/accept/patch, long-press pick-up, remove, resync.
extends RefCounted

var tr
var main: AsaHomeMain

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "h-%d" % randi(), "type": type, "payload": payload}))

func _last(type: String) -> Dictionary:
	for i in range(tr.received.size() - 1, -1, -1):
		var e = JSON.parse_string(tr.received[i])
		if e["type"] == type:
			return e
	return {}

func _count(type: String) -> int:
	var n := 0
	for s in tr.received:
		if JSON.parse_string(s)["type"] == type:
			n += 1
	return n

static func _xy(d) -> Vector2i:
	return Iso.parse_grid(d)

func run(t) -> void:
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	var room := main.room
	var ed: FurnitureEditor = main.editor
	t.check(ed != null and ed.get_parent() == room.editor_overlay, "editor mounted under Room/EditorOverlay")
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin"})
	_push("scene.load", DemoScene.starter(7))
	var s := ed.session
	t.check(not s.enabled and not ed.hud.actions_visible(), "starts outside edit mode")

	_push("edit.mode", {"enabled": true, "pendingFurnitureId": "plant_potted"})
	t.check(s.enabled and s.has_ghost() and s.ghost["mode"] == "place" and s.validation["ok"], "edit.mode pendingFurnitureId -> green ghost")
	t.check(ed.hud.actions_visible() and not ed.hud.btn_confirm.disabled and ed.hud.status.text == ed.hud.strings.t("ok_here"), "HUD shows buttons + vi status")

	# drag with snapping; editor claims the gesture from the camera
	var start: Vector2i = s.ghost["pos"]
	room.emit_pointer("pressed", room.tile_to_viewport(start))
	t.check(ed.dragging and main.camera._claimed, "press on ghost claims camera gesture")
	var target := Vector2i(2, 5)
	var jitter := room.get_global_transform_with_canvas() * Iso.grid_to_local(Vector2(target) + Vector2(0.5, 0.5) + Vector2(0.3, -0.4))
	room.emit_pointer("dragged", jitter)
	t.check(s.ghost["pos"] == target, "sub-tile finger offset snaps to tile (2,5) (got %s)" % s.ghost["pos"])
	room.emit_pointer("dragged", room.tile_to_viewport(Vector2i(40, -9)))
	t.check(s.ghost["pos"].x == 5 and s.ghost["pos"].y == 0, "drag beyond the room clamps inside (got %s)" % s.ghost["pos"])
	room.emit_pointer("dragged", room.tile_to_viewport(Vector2i(3, 1)))
	t.check(s.ghost["pos"] == Vector2i(3, 1) and s.validation["detail"] == "overlap", "over the teddy -> red overlap %s %s" % [s.ghost["pos"], s.validation])
	t.check(ed.ghost_color() == FurnitureEditor.C_BAD and ed.hud.btn_confirm.disabled, "red ghost + confirm disabled")
	room.emit_pointer("released", room.tile_to_viewport(Vector2i(2, 5)))
	t.check(not ed.dragging and s.ghost["pos"] == Vector2i(2, 5) and s.validation["ok"], "release at (2,5) -> green")

	# confirm via HUD -> request.place on the wire; then reject
	ed.hud.btn_confirm.pressed.emit()
	var req := _last("request.place")
	var uuid_re := RegEx.create_from_string("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
	t.check(not req.is_empty() and uuid_re.search(req["payload"]["operationId"]) != null and req["payload"]["baseRevision"] == 7 \
		and req["payload"]["furnitureId"] == "plant_potted" and req["payload"]["roomId"] == "starter_main" and _xy(req["payload"]["pos"]) == Vector2i(2, 5), "wire request.place with UUID operationId + baseRevision 7 %s" % [req])
	t.check(s.is_pending() and ed.hud.status.text == ed.hud.strings.t("saving") and ed.ghost_color() == FurnitureEditor.C_WAIT and ed.hud.btn_confirm.disabled, "pending: Saving…, grey ghost, buttons locked")
	var op: String = req["payload"]["operationId"]
	_push("request.result", {"operationId": op, "accepted": false, "reason": "collision", "detail": "overlap", "revision": 7})
	t.check(not s.is_pending() and ed.hud.status.text == "Chỗ này đã có đồ khác" and not main.state.placements.has(op), "reject -> reason shown, nothing placed")
	_push("request.result", {"operationId": op, "accepted": false, "reason": "out_of_bounds", "revision": 7})
	t.check(ed.hud.status.text == "Chỗ này đã có đồ khác", "late duplicate result for a finished op ignored")
	# confirm again -> accept + patch
	ed.hud.btn_confirm.pressed.emit()
	var op2: String = _last("request.place")["payload"]["operationId"]
	t.check(op2 != op, "new attempt -> new operationId")
	_push("request.result", {"operationId": op2, "accepted": true, "revision": 8})
	t.check(s.is_pending() and room.placement_node(op2) == null, "accepted but no patch yet -> still pending, no node")
	_push("scene.patch", {"revision": 8, "upserts": [{"placementId": op2, "furnitureId": "plant_potted", "roomId": "starter_main",
		"pos": {"x": 2, "y": 5}, "rotation": 0, "layer": "FLOOR"}], "removals": []})
	t.check(not s.has_ghost() and room.placement_node(op2) != null and ed.hud.status.text == ed.hud.strings.t("placed"), "patch -> real node spawned, ghost gone, 'Đã đặt'")

	# long-press pick-up of the bed (1,0)
	var bed := room.placement_node("p-bed")
	room.emit_pointer("pressed", room.tile_to_viewport(Vector2i(1, 0)))
	t.check(not ed.dragging and not s.has_ghost(), "press on furniture does not pick up immediately")
	ed._process(0.2)
	t.check(not s.has_ghost(), "0.2 s < long-press threshold")
	ed._process(0.3)
	t.check(s.has_ghost() and s.ghost["placementId"] == "p-bed" and ed.dragging and main.camera._claimed, "long-press 0.45 s picks up the bed and claims the drag")
	t.check(is_equal_approx(bed.modulate.a, 0.35), "authoritative bed node only dimmed")
	room.emit_pointer("dragged", room.tile_to_viewport(Vector2i(2, 1)))
	room.emit_pointer("released", room.tile_to_viewport(Vector2i(2, 1)))
	t.check(s.ghost["pos"] == Vector2i(2, 1) and _xy(main.state.placements["p-bed"]["pos"]) == Vector2i(1, 0), "bed ghost moved; state untouched %s" % [s.ghost])
	ed.hud.btn_rotate.pressed.emit()
	t.check(s.ghost["rotation"] == 1, "Rotate button -> rotation 1")
	ed.hud.btn_cancel.pressed.emit()
	t.check(not s.has_ghost() and is_equal_approx(bed.modulate.a, 1.0), "Cancel restores the bed")
	# long-press cancelled by finger movement
	room.emit_pointer("pressed", room.tile_to_viewport(Vector2i(1, 0)))
	var drag := InputEventScreenDrag.new()
	drag.position = room.tile_to_viewport(Vector2i(1, 0)) + Vector2(40, 0)
	ed._input(drag)
	ed._process(0.6)
	t.check(not s.has_ghost(), "moving finger before 0.45 s = camera pan, no pick-up")
	room.emit_pointer("released", drag.position)

	# tap to select + move request
	room.handle_tap(room.tile_to_viewport(Vector2i(3, 1)))
	t.check(s.has_ghost() and s.ghost["placementId"] == "p-teddy" and s.validation["unchanged"], "tap selects teddy (unchanged)")
	room.handle_tap(room.tile_to_viewport(Vector2i(4, 4)))
	t.check(s.ghost["pos"] == Vector2i(4, 4) and s.validation["ok"], "tap on a free tile moves the ghost there %s %s" % [s.ghost, s.validation])
	ed.hud.btn_confirm.pressed.emit()
	var mv := _last("request.move")
	t.check(not mv.is_empty() and mv["payload"]["placementId"] == "p-teddy" and _xy(mv["payload"]["pos"]) == Vector2i(4, 4) and mv["payload"]["baseRevision"] == 8, "wire request.move")
	_push("request.result", {"operationId": mv["payload"]["operationId"], "accepted": false, "reason": "stale_revision", "revision": 9})
	var rs := _last("request.resync")
	t.check(not rs.is_empty() and rs["payload"]["reason"] == "stale_revision", "stale_revision -> request.resync")
	_push("scene.load", DemoScene.starter(9))
	t.check(s.has_ghost() and s.ghost["placementId"] == "p-teddy" and s.ghost["pos"] == Vector2i(4, 4), "ghost survives a resync scene.load")
	ed.hud.btn_remove.pressed.emit()
	var rm := _last("request.remove")
	t.check(not rm.is_empty() and rm["payload"]["placementId"] == "p-teddy" and rm["payload"]["baseRevision"] == 9, "Store button -> wire request.remove")
	_push("request.result", {"operationId": rm["payload"]["operationId"], "accepted": true, "revision": 10})
	_push("scene.patch", {"revision": 10, "upserts": [], "removals": ["p-teddy"]})
	t.check(not s.has_ghost() and room.placement_node("p-teddy") == null and ed.hud.status.text == ed.hud.strings.t("removed"), "remove applied from patch only")

	# moving a parent with surface items is blocked in preview (ADR-012)
	room.handle_tap(room.tile_to_viewport(Vector2i(4, 0)))
	t.check(s.has_ghost() and s.ghost["placementId"] == "p-laptop" and s.ghost["parentId"] == "p-desk", "tap on (4,0) selects the laptop on top of the desk")
	room.handle_tap(room.tile_to_viewport(Vector2i(4, 1)))
	t.check(s.has_ghost() and s.ghost["placementId"] == "p-desk", "unchanged selection + tap on desk (4,1) switches to the desk")
	t.check(s.validation["detail"] == "has_surface_items" and ed.hud.btn_confirm.disabled and not ed.hud.btn_remove.disabled \
		and ed.hud.btn_remove.text == ed.hud.strings.t("remove_with_children") % 1, "desk: move blocked, Store (with 1 item) offered")
	ed.hud.btn_cancel.pressed.emit()

	# WALL item drag: side of the room picks the wall + rotation
	s.begin_place("clock_round")
	ed._grab = Vector2.ZERO
	ed.drag_to(Vector2(2.4, -0.5))
	t.check(s.ghost["rotation"] == 0 and s.ghost["pos"] == Vector2i(3, 0), "finger on the NE wall -> rot0 on y==0 (got %s r%d)" % [s.ghost["pos"], s.ghost["rotation"]])
	ed.drag_to(Vector2(-0.6, 2.2))
	t.check(s.ghost["rotation"] == 1 and s.ghost["pos"] == Vector2i(0, 3) and s.validation["ok"], "finger on the NW wall -> rot1 on x==0 (got %s r%d)" % [s.ghost["pos"], s.ghost["rotation"]])
	ed.hud.btn_cancel.pressed.emit()

	# HUD hit-test keeps room input out of buttons; toggle + add + exit
	s.begin_place("plant_potted")
	await t.process_frame
	var c := ed.hud.btn_confirm.get_global_rect().get_center()
	t.check(ed.hud.blocks(c) and not ed.hud.blocks(Vector2(360, 500)), "HUD hit-test")
	var before: Vector2i = s.ghost["pos"]
	room.handle_tap(c)
	t.check(s.ghost["pos"] == before, "tap through a button does not move the ghost")
	ed.hud.btn_add.pressed.emit()
	await t.process_frame
	t.check(main.room_shop.is_inventory_open() and main.room_shop.title_label.text == "Kho đồ", "+ Thêm đồ opens the in-engine Kho đồ")
	var ui := _last("event.ui")
	t.check(ui.is_empty() or str(ui.get("payload", {}).get("action", "")) != "OPEN_INVENTORY", "+ Thêm đồ does not send OPEN_INVENTORY: %s" % str(ui))
	main.room_shop.close()
	await t.process_frame
	_push("edit.mode", {"enabled": false})
	t.check(not s.enabled and not s.has_ghost() and not ed.hud.actions_visible() and ed.hud.btn_toggle.text == ed.hud.strings.t("edit"), "edit.mode enabled:false exits")
	var seen_modes := []
	main.edit_mode_changed.connect(func(p): seen_modes.append(bool(p.get("enabled", false))))
	ed.hud.btn_toggle.pressed.emit()
	t.check(s.enabled and seen_modes == [true], "Arrange toggle enters edit mode via main.edit_mode_changed (Asa layer sees it)")
	ed.hud.btn_toggle.pressed.emit()
	t.check(not s.enabled and seen_modes == [true, false], "Done toggle exits via main.edit_mode_changed")
	room.handle_tap(room.tile_to_viewport(Vector2i(1, 0)))
	t.check(not s.has_ghost(), "outside edit mode the editor ignores taps (Asa interactions own them)")
	ed.hud.btn_toggle.pressed.emit()
	_push("edit.mode", {"enabled": true, "inventory": [{"furnitureId": "plant_potted", "available": 1}, {"furnitureId": "teddy_bear", "available": 0}]})
	await t.process_frame
	t.check(ed.hud.tray_scroll.visible and ed.hud.tray.get_child_count() == 2 and ed.hud.tray.get_child(1).disabled, "inventory tray from edit.mode.inventory (0 left = disabled)")
	(ed.hud.tray.get_child(0) as Button).pressed.emit()
	t.check(s.has_ghost() and s.ghost["furnitureId"] == "plant_potted" and not ed.hud.tray_scroll.visible, "tray pick -> place ghost")
	t.check(_count("request.place") == 2 and _count("request.move") == 1 and _count("request.remove") == 1, "exactly the requests the user confirmed were sent")

	main.queue_free()
	await t.process_frame
	tr = null
