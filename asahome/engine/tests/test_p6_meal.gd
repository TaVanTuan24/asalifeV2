## Meal slot sit (follow-up to P6 cook): during MEAL_EAT Asa must reach a SIT pose on a real seat,
## with or without cooking first. Before the fix the first SIT placement was the desk chair, and
## any desk chair interaction became desk work, so she "worked" through lunch (since vc21 c4cffae).
extends RefCounted

var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _step(ctl, sec: float) -> void:
	for i in int(sec * 30.0):
		ctl.tick(1.0 / 30.0)

func _scene(main, p: Dictionary) -> AsaController:
	_push("scene.load", p)
	await main.get_tree().process_frame
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = true
	ctl._user_override_t = 0.0
	ctl.asa.place_at(Vector2i(1, 2), "S")
	return ctl

static func dining(rev: int, chair_rot: int, keep_seats := true) -> Dictionary:
	var p: Dictionary = DemoScene.starter(rev)
	p["catalog"].append({"furnitureId": "chair_cushion_pink", "footprint": {"w": 1, "h": 1}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": "chair_cushion_pink", "anchor": {"x": 0, "y": 0}, "walkable": false, "interactionSpots": []})
	p["placements"] = p["placements"].filter(func(x): return not str(x["placementId"]) in ["p-coffee", "p-plant-s", "p-shelf"])
	# geometry this case was written for (wave 1 moved the demo shelf to the wall)
	p["placements"].append({"placementId": "p-shelf", "furnitureId": "bookshelf_wide", "roomId": "starter_main", "pos": {"x": 5, "y": 3}, "rotation": 2, "layer": "FLOOR"})
	p["placements"].append({"placementId": "p-table", "furnitureId": "table_round_wood", "roomId": "starter_main", "pos": {"x": 2, "y": 3}, "rotation": 0, "layer": "FLOOR"})
	p["placements"].append({"placementId": "p-dchair", "furnitureId": "chair_cushion_pink", "roomId": "starter_main", "pos": {"x": 4, "y": 4}, "rotation": chair_rot, "layer": "FLOOR"})
	return p

func _meal(t, ctl: AsaController, label: String, seat: String, cooked := false) -> void:
	ctl.set_schedule("", 12)
	ctl.set_schedule("MEAL_EAT", 12)
	if cooked:
		_step(ctl, 1.0)
		t.check(ctl.cook_on, "%s: she cooks first" % label)
		ctl._cook_t = 0.05
	_step(ctl, 2.0)
	var a := ctl.asa
	t.check(a.mode == AsaCharacter.Mode.POSE and a.sheet_state() == "sit" and str(a._ix.get("pose", "")) == "SIT", "%s: she reaches the sit pose (%s / %s)" % [label, a.sheet_state(), str(a._ix.get("pose", ""))])
	t.check(a.interaction_placement() == seat, "%s: on %s (got %s; cands %s tile %s)" % [label, seat, a.interaction_placement(), str(ctl.seat_candidates()), str(a.tile)])
	_step(ctl, 3.0)
	t.check(a.sheet_state() == "sit", "%s: she stays seated" % label)

func run(t) -> void:
	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "soundEnabled": false, "authoritative": "kotlin"})
	# 1. starter room (sofa + desk chair), no kitchen: the sofa, not desk work
	var ctl: AsaController = await _scene(main, DemoScene.starter(50))
	t.check(ctl.seat_candidates()[0] == "p-sofa" and ctl.seat_candidates()[-1] == "p-chair", "seats: sofa first, desk chair last (%s)" % str(ctl.seat_candidates()))
	await _meal(t, ctl, "meal, no kitchen", "p-sofa")
	t.check(ctl.asa.sheet_state() != "work", "no desk work at meal time")
	# 2. kitchen: cook, then sit on the sofa
	var K = load("res://tests/test_p6_cook.gd")
	var kp: Dictionary = K.kitchen_scene(3, true)
	kp["revision"] = 51
	ctl = await _scene(main, kp)
	await _meal(t, ctl, "meal after cooking", "p-sofa", true)
	# 3. a chair beside a dining table comes first
	ctl = await _scene(main, dining(52, 1))
	t.check(ctl.seat_candidates()[0] == "p-dchair", "dining chair ranks first")
	await _meal(t, ctl, "dining chair", "p-dchair")
	# 4. dining chair whose approach tile is the table (and the table also covers the sofa's
	#    approach tile): both unreachable, she falls back to the next seat, the desk chair, as SIT
	ctl = await _scene(main, dining(53, 2))
	await _meal(t, ctl, "dining chair blocked", "p-chair")
	# 5. only a desk chair: she sits on it (SIT), not desk work
	var only: Dictionary = DemoScene.starter(54)
	only["placements"] = only["placements"].filter(func(x): return not str(x["placementId"]) in ["p-sofa"])
	ctl = await _scene(main, only)
	await _meal(t, ctl, "desk chair only", "p-chair")
	# 6. evening without a reading spot uses the same seat order
	ctl = await _scene(main, DemoScene.starter(55))
	var shelf_free: bool = ctl._first_kind("READ") == ""
	if shelf_free:
		ctl.set_schedule("EVENING", 19)
		_step(ctl, 2.0)
		t.check(ctl.asa.interaction_placement() == "p-sofa", "evening sit: the sofa")
	# 7. the work slot still works at the desk
	ctl.set_schedule("WORK", 10)
	ctl.asa.set_outfit("OFFICE")
	_step(ctl, 3.0)
	t.check(ctl.asa.interaction_placement() == "p-chair" and str(ctl.asa._ix.get("pose", "")) == "WORK", "work slot: desk work as before")
	main.queue_free()
	await t.process_frame
