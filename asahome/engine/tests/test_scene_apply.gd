## Instantiates res://main.tscn in the headless tree and drives it with host messages through the fake transport.
extends RefCounted

var tree: SceneTree
var main: AsaHomeMain
var tr

func _push(type: String, payload: Dictionary, id := "") -> void:
	if id == "":
		id = "h-%d" % randi()
	tr.push(JSON.stringify({"v": 1, "id": id, "type": type, "payload": payload}))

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

func run(t) -> void:
	tree = t
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	var room := main.room

	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin"})
	t.check(main.reduced_motion and main.camera.reduced_motion, "host.hello reducedMotion reaches camera")

	var loaded_sig := [0]
	room.scene_loaded.connect(func(_h, _r): loaded_sig[0] += 1)
	_push("scene.load", DemoScene.starter(7), "h-load-1")
	var ack := _last("engine.scene_loaded")
	t.check(not ack.is_empty() and ack["payload"]["revision"] == 7 and ack["payload"]["houseId"] == "starter_room" and ack.get("replyTo") == "h-load-1", "scene.load answered by engine.scene_loaded{houseId,revision} replyTo")
	t.check(loaded_sig[0] == 1, "scene_loaded signal emitted once")
	t.check(room.size == Vector2i(6, 6) and room.room_id == "starter_main", "starter_main 6x6 built")
	t.check(room.placement_nodes().size() == 16, "16 placement nodes spawned (got %d)" % room.placement_nodes().size())
	var bed := room.placement_node("p-bed")
	t.check(bed != null and bed.get_parent() == room.entities and bed.position == Iso.tile_top(Vector2i(1, 0)), "bed in Entities at P(pos)")
	t.check(bed != null and bed.tile_rect == Rect2i(1, 0, 2, 1), "bed 2x1 footprint rect")
	t.check(room.placement_node("p-desk").tile_rect == Rect2i(4, 0, 1, 2), "desk 1x2 footprint rect")
	t.check(room.placement_node("p-rug").get_parent() == room.floor_decals, "walkable rug in FloorDecals (under furniture)")
	t.check(room.placement_node("p-window").get_parent() == room.wall_items, "window in WallItems")
	t.check(room.placement_node("p-window").tile_rect == Rect2i(1, 0, 2, 1), "2-wide window rot0 spans along +x on y==0")
	t.check(room.placement_node("p-paint").tile_rect == Rect2i(0, 2, 1, 1), "painting rot1 on x==0 wall")
	var laptop := room.placement_node("p-laptop")
	var desk := room.placement_node("p-desk")
	t.check(laptop.get_parent() == desk, "SURFACE laptop is child of its desk")
	var sh := desk.surface_height()
	t.check(laptop.position == Vector2(0, -sh), "laptop lifted by desk surfaceHeightPx (%.1f)" % sh)
	t.check(room.floor_decals.z_index < room.entities.z_index and room.wall_items.z_index < room.floor_decals.z_index \
		and room.walls_layer.z_index < room.wall_items.z_index and room.floor_layer.z_index < room.walls_layer.z_index, "layer z order floor < walls < wall items < decals < entities")
	t.check(not room.is_walkable(Vector2i(1, 0)) and not room.is_walkable(Vector2i(2, 0)), "bed tiles blocked")
	t.check(room.is_walkable(Vector2i(2, 4)), "rug tile walkable")
	t.check(room.is_walkable(Vector2i(0, 4)), "door tile (with doormat) walkable")
	t.check(not room.is_walkable(Vector2i(6, 0)) and not room.is_walkable(Vector2i(-1, 2)), "out of bounds not walkable")
	t.check(room.placement_at(Vector2i(3, 3)) == "p-plant-s", "placement_at: surface item > furniture > rug")
	t.check(room.placement_at(Vector2i(2, 4)) == "p-rug", "placement_at falls back to rug")
	await t.process_frame
	var z := func(id): return room.placement_node(id).z_index
	t.check(z.call("p-desk") < z.call("p-chair"), "desk (4,0)-(4,1) behind chair (5,1)")
	t.check(z.call("p-sofa") < z.call("p-coffee"), "sofa (1,3) 1x2 behind coffee table (3,3)")
	t.check(z.call("p-shelf") > z.call("p-lamp"), "wave 1: shelf against the wall (0,1) in front of the lamp (0,0)")
	t.check(z.call("p-bed") < z.call("p-teddy"), "bed (1..2,0) behind teddy (3,1)")

	# Asa-like entity
	var asa := Node2D.new()
	asa.name = "AsaProbe"
	room.add_entity(asa, Rect2(3.2, 4.2, 0.6, 0.6))
	await t.process_frame
	t.check(asa.get_parent() == room.entities and asa.z_index > z.call("p-coffee"), "Asa at (3.5,4.5) drawn after coffee table (3,3)")
	room.update_entity_rect(asa, Rect2(3.2, 2.2, 0.6, 0.6))
	await t.process_frame
	t.check(asa.z_index < z.call("p-coffee"), "Asa moved to (3.5,2.5) drawn before coffee table")

	# patches
	var patched := [0]
	room.scene_patched.connect(func(_r, _u, _x): patched[0] += 1)
	var moved := {"placementId": "p-teddy", "furnitureId": "teddy_bear", "roomId": "starter_main", "pos": {"x": 4, "y": 5}, "rotation": 2, "layer": "FLOOR"}
	_push("scene.patch", {"revision": 8, "upserts": [moved], "removals": ["p-clock", "p-desk"]})
	t.check(main.state.revision == 8 and patched[0] == 1, "patch rev 8 applied")
	t.check(room.placement_node("p-clock") == null and room.placement_node("p-desk") == null, "removed placements freed")
	t.check(room.placement_node("p-teddy").tile_rect.position == Vector2i(4, 5) and not room.is_walkable(Vector2i(4, 5)) and room.is_walkable(Vector2i(3, 1)), "teddy moved, walkability updated")
	t.check(laptop != null and is_instance_valid(laptop) and laptop.get_parent() == room.entities, "orphaned surface item survives parent removal (back in Entities)")
	var resync_before := _count("request.resync")
	_push("scene.patch", {"revision": 10, "upserts": [], "removals": ["p-bed"]})
	t.check(_count("request.resync") == resync_before + 1 and _last("request.resync")["payload"]["reason"] == "revision_gap", "gap patch -> request.resync{revision_gap}")
	t.check(main.state.revision == 8 and room.placement_node("p-bed") != null, "gap patch not applied")
	var other := {"placementId": "p-k1", "furnitureId": "sofa_pink", "roomId": "studio_main", "pos": {"x": 1, "y": 1}, "rotation": 0, "layer": "FLOOR"}
	_push("scene.patch", {"revision": 9, "upserts": [other], "removals": []})
	t.check(main.state.revision == 9 and room.placement_node("p-k1") == null and main.state.placements.has("p-k1"), "patch for another room updates state only")

	# expansion via scene.load (expand_room:starter_main 6x6 -> 8x8)
	var changed := [""]
	room.active_room_changed.connect(func(r): changed[0] = r)
	_push("scene.load", DemoScene.expanded(12))
	t.check(room.size == Vector2i(8, 8) and main.state.revision == 12, "expanded scene.load -> 8x8")
	t.check(changed[0] == "starter_main", "active_room_changed emitted on resize")
	t.check(room.placement_node("p-arm") != null and room.placement_node("p-teddy").tile_rect.position == Vector2i(3, 1), "scene.load replaces placements")
	t.check(main.camera.bounds == Iso.room_bounds(Vector2i(8, 8)), "camera bounds follow room size")

	# villa: largest catalog room 16x12, blocked tiles, two doors, second room
	_push("scene.load", DemoScene.villa(30))
	t.check(room.room_id == "villa_living" and room.size == Vector2i(16, 12), "villa_living 16x12")
	t.check(not room.is_walkable(Vector2i(8, 4)) and not room.is_walkable(Vector2i(8, 8)) and room.is_walkable(Vector2i(8, 6)), "RoomDef.blocked tiles not walkable")
	t.check(room.door_tiles() == [Vector2i(0, 9), Vector2i(0, 10)], "two doors parsed")
	t.check(room.placement_node("v-bed") == null and main.state.placements.has("v-bed"), "other-room placements not rendered")
	t.check(room.placement_node("v-window2").tile_rect == Rect2i(0, 4, 1, 2), "2-wide window rot1 spans along +y on x==0")
	_push("scene.load", DemoScene.expanded(13))

	# camera
	var cam := main.camera
	cam.set_zoom_target(cam.fit_zoom * 100.0)
	t.check(is_equal_approx(cam.target_zoom, cam.max_zoom()), "zoom clamped to max")
	cam.set_zoom_target(0.0001)
	t.check(is_equal_approx(cam.target_zoom, cam.min_zoom()), "zoom clamped to min")
	cam.set_zoom_target(cam.max_zoom())
	cam.target_pos = cam.clamp_pos(Vector2(1e6, 1e6), cam.target_zoom)
	var half := cam.view_size() / (2.0 * cam.target_zoom)
	# room's far corner may not move inside the free area's far edge (minus the fit margin)
	var fr := cam.free_rect()
	var far := (cam.bounds.end - cam.target_pos) * cam.target_zoom + cam.view_size() * 0.5
	var lim := fr.end - fr.size * IsoCamera.FIT_MARGIN
	t.check(far.x >= lim.x - 0.01 and far.y >= lim.y - 0.01, "pan clamped to room bounds (+fit margin): far=%s lim=%s" % [far, lim])
	_push("camera.set", {"zoom": 1.0, "focus": {"x": 2, "y": 2}})
	t.check(is_equal_approx(cam.zoom.x, cam.fit_zoom), "camera.set zoom 1.0 = fit (snapped with reduced motion)")

	# tap -> signals, via viewport coordinates
	await t.process_frame
	var tapped := [Vector2i(-9, -9), ""]
	room.tile_tapped.connect(func(tile, _p): tapped[0] = tile)
	room.placement_tapped.connect(func(id, _tile, _vp=Vector2.ZERO): tapped[1] = id)
	room.handle_tap(room.tile_to_viewport(Vector2i(6, 5)))
	t.check(tapped[0] == Vector2i(6, 5) and tapped[1] == "p-round", "tap on tile (6,5) -> tile_tapped + placement_tapped(p-round): %s %s" % [str(tapped[0]), tapped[1]])
	var ok_tiles := true
	for p in [Vector2i(0, 0), Vector2i(7, 0), Vector2i(0, 7), Vector2i(7, 7), Vector2i(4, 4)]:
		if room.viewport_to_tile(room.tile_to_viewport(p)) != p:
			ok_tiles = false
	t.check(ok_tiles, "viewport <-> tile round trip through camera transform")

	# request helper, lifecycle, unknown type
	var op := main.send_request("request.move", {"placementId": "p-bed", "pos": {"x": 1, "y": 1}, "rotation": 0})
	var req := _last("request.move")
	var uuid_re := RegEx.create_from_string("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
	t.check(uuid_re.search(op) != null and req["payload"]["operationId"] == op and req["payload"]["baseRevision"] == 13, "send_request fills UUID v4 operationId + baseRevision")
	t.check(main.state.placements["p-bed"]["pos"]["x"] == 1 and main.state.placements["p-bed"]["pos"]["y"] == 0, "request does not mutate state (Kotlin authoritative)")
	_push("app.lifecycle", {"state": "PAUSED"})
	t.check(t.paused, "PAUSED pauses tree")
	_push("app.lifecycle", {"state": "RESUMED"})
	t.check(not t.paused, "RESUMED unpauses")
	_push("scene.bogus", {})
	var err := _last("engine.error")
	t.check(not err.is_empty() and err["payload"]["code"] == "unknown_type", "unknown type -> engine.error{unknown_type}")
	_push("scene.load", {"houseId": "x"})
	t.check(_last("engine.error")["payload"]["code"] == "invalid_payload" and main.state.revision == 13, "invalid scene.load -> engine.error, state kept")
	var evs := [0]
	main.edit_mode_changed.connect(func(_p): evs[0] += 1)
	main.asa_command.connect(func(_p): evs[0] += 10)
	main.request_result.connect(func(_p): evs[0] += 100)
	_push("edit.mode", {"enabled": true})
	_push("asa.command", {"command": "IDLE"})
	_push("request.result", {"operationId": op, "accepted": false, "reason": "collision", "revision": 13})
	t.check(evs[0] == 111, "edit.mode / asa.command / request.result routed to signals")

	main.queue_free()
	await t.process_frame
	tr = null
