## P6 cook approved t280u (14:08 +07, sheet asa_sheets_p6_v10.json): default outfit, 12 f @ 8 fps loop,
## at the free tile in front of a stove (else a kitchen counter); meal slot, meal-hour idle, tap.
extends RefCounted

var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _step(ctl, sec: float) -> void:
	for i in int(sec * 30.0):
		ctl.tick(1.0 / 30.0)

static func kitchen_scene(stove_rot := 3, cab := true) -> Dictionary:
	var p: Dictionary = DemoScene.starter(11)
	p["catalog"].append({"furnitureId": "kitchen_stove", "footprint": {"w": 1, "h": 1}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": "kitchen_stove", "anchor": {"x": 0, "y": 0}, "walkable": false, "interactionSpots": []})
	p["catalog"].append({"furnitureId": "kitchen_cabinet", "footprint": {"w": 1, "h": 1}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": "kitchen_cabinet", "anchor": {"x": 0, "y": 0}, "walkable": false, "interactionSpots": []})
	p["placements"].append({"placementId": "p-stove", "furnitureId": "kitchen_stove", "roomId": "starter_main", "pos": {"x": 2, "y": 5}, "rotation": stove_rot, "layer": "FLOOR"})
	if cab:
		p["placements"].append({"placementId": "p-cab", "furnitureId": "kitchen_cabinet", "roomId": "starter_main", "pos": {"x": 3, "y": 5}, "rotation": 3, "layer": "FLOOR"})
	return p

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	var files := {"E": "asa_default_cook_E_12f_144_v2.webp", "S": "asa_default_cook_S_12f_144_v3.webp", "W": "asa_default_cook_W_12f_144_v2.webp", "N": "asa_default_cook_N_12f_144_v2.webp"}
	var desc: Dictionary = JSON.parse_string(FileAccess.get_file_as_string("res://assets/asa/asa_sheets.json"))
	for f in ["E", "S", "W", "N"]:
		var c: Dictionary = ss.exact_clip("DEFAULT", "cook", f)
		t.check(not c.is_empty() and int(c.get("frames", 0)) == 12 and int(c.get("fps", 0)) == 8 and bool(c.get("loop", false)) and c.get("anchor", Vector2.ZERO) == Vector2(72, 128), "cook_%s: 12 f @ 8 fps loop, foot (72,128)" % f)
		t.check(c["texture"].get_width() == 1728 and c["texture"].get_height() == 144, "cook_%s strip is 12 x 144 px" % f)
		t.check(str(desc["outfits"]["default"]["cook_" + f]["file"]) == files[f], "cook_%s uses %s" % [f, files[f]])
		if f != "E":
			t.check(c["texture"] != ss.exact_clip("DEFAULT", "cook", "E")["texture"], "cook_%s is its own strip" % f)
	t.check(ss.outfits.get("pajama", {}).has("cook_S") and ss.outfits.get("office", {}).has("cook_S"), "P7: pajama and office have their own cook strips")
	t.check(AsaLines.pool("cook").size() >= 6 and AsaLines.has_voice("cook_1") and AsaLines.has_voice("cook_2"), "two cooking lines, both voiced (Ami clips approved 14:54 +07)")
	t.check(load(AsaLines.voice_path("cook_2")) is AudioStreamOggVorbis, "cook_2 clip imports as Ogg Vorbis")

	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": false, "authoritative": "kotlin"})
	main.room_hud._finish_tips()
	var p := kitchen_scene()
	p["scheduleSlot"] = ""
	p["clockHour"] = 12
	_push("scene.load", p)
	await t.process_frame
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	var asa: AsaCharacter = ctl.asa
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl.rng.seed = 9
	asa.place_at(Vector2i(1, 2), "S")
	var stove = main.room.placement_node("p-stove")
	t.check(AsaController.cook_front(stove) == "N", "stove at rotation 3: front faces N")
	var spot := ctl.cook_spot()
	t.check(str(spot.get("prop", "")) == "p-stove" and spot["tile"] == Vector2i(2, 4) and str(spot["facing"]) == "S", "spot: the free tile in front of the stove, facing it (%s)" % str(spot))
	t.check(ctl.is_meal_time(), "12:00 is meal time")
	ctl.clock_hour = 15
	t.check(not ctl.is_meal_time(), "15:00 is not")
	ctl.clock_hour = 12

	# tap the stove: she goes and cooks there
	n_check(t, ctl, asa, main)
	main.queue_free()
	await t.process_frame

	# blocked stove front -> the counter; nothing free -> no cooking
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "soundEnabled": false, "authoritative": "kotlin"})
	p = kitchen_scene(1)    # front S: off the floor (y 6)
	_push("scene.load", p)
	await t.process_frame
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl.asa.place_at(Vector2i(1, 2), "S")
	var s2 := ctl.cook_spot()
	t.check(str(s2.get("prop", "")) == "p-cab" and s2["tile"] == Vector2i(3, 4), "stove front off the floor: she uses the counter (%s)" % str(s2))
	p = kitchen_scene(1, false)
	p["revision"] = 12
	_push("scene.load", p)
	await t.process_frame
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.routine_enabled = false
	ctl.asa.place_at(Vector2i(1, 2), "S")
	t.check(ctl.cook_spot().is_empty() and not ctl.go_cook(), "no free front tile: no cooking")
	var no_kitchen: Dictionary = DemoScene.starter(13)
	_push("scene.load", no_kitchen)
	await t.process_frame
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.routine_enabled = false
	ctl.asa.place_at(Vector2i(1, 2), "S")
	t.check(ctl.cook_props().is_empty() and not ctl.go_cook(), "no stove or counter: no cooking")
	ctl.set_schedule("MEAL_EAT", 12)
	t.check(ctl._desired_activity() != "COOK", "meal slot without a kitchen: sits to eat as before")
	main.queue_free()
	await t.process_frame

func n_check(t, ctl: AsaController, asa: AsaCharacter, main) -> void:
	ctl._on_placement_tapped("p-stove", Vector2i(2, 5))
	asa.set_reduced_motion(true)
	_step(ctl, 1.0)
	asa.set_reduced_motion(false)
	t.check(ctl.cook_on and asa.sheet_state() == "cook" and asa.tile == Vector2i(2, 4) and asa.facing == "S", "tap stove: cooking in front of it, facing it")
	t.check(str(asa.current_clip().get("state", "")) == "cook", "draws the cook strip")
	main._refresh_status()
	t.check(main.room_hud.status_label.text == "Asa đang nấu ăn", "status: %s" % main.room_hud.status_label.text)
	_step(ctl, 3.0)
	t.check(asa.sheet_state() == "cook", "cook loops")
	t.check(ctl._cook_t <= AsaController.COOK_TIME.y and ctl._cook_t > 0.0, "bounded duration")
	ctl._on_asa_tapped()
	t.check(ctl.cook_on and ctl.last_line_id.begins_with("cook_"), "tap Asa: she keeps cooking and says a cooking line")
	t.check(asa.depth_bias() == 0 and asa.depth_rect().size == Vector2(0.6, 0.6), "feet-box depth, no bias")
	ctl._cook_t = 0.05
	_step(ctl, 0.2)
	t.check(not ctl.cook_on and asa.sheet_state() != "cook", "loop ends on its own")
	# interrupted by a walk / edit mode
	ctl.start_cook("p-stove", false)
	asa.walk_to(Vector2i(1, 2))
	_step(ctl, 0.1)
	t.check(not ctl.cook_on, "walking away ends it")
	asa.place_at(Vector2i(2, 4), "S")
	ctl.start_cook("p-stove", false)
	ctl._on_edit_mode({"enabled": true})
	t.check(not ctl.cook_on, "edit mode ends it")
	ctl._on_edit_mode({"enabled": false})
	# meal slot: cook first, then sit to eat
	asa.place_at(Vector2i(1, 2), "S")
	ctl.routine_enabled = true
	ctl._user_override_t = 0.0
	ctl.set_schedule("MEAL_EAT", 12)
	t.check(ctl._desired_activity() == "COOK", "meal slot: cook first")
	asa.set_reduced_motion(true)
	_step(ctl, 1.0)
	t.check(ctl.cook_on and asa.tile == Vector2i(2, 4), "meal slot: she cooks at the stove")
	ctl._cook_t = 0.05
	_step(ctl, 1.0)
	asa.set_reduced_motion(false)
	t.check(not ctl.cook_on and ctl._meal_cooked and ctl._desired_activity() == "SIT" and ctl._user_override_t == 0.0, "then the meal routine is back to sitting to eat")
	ctl.set_schedule("", 12)
	ctl.set_schedule("MEAL_EAT", 18)
	t.check(not ctl._meal_cooked, "a new meal slot cooks again")
	ctl.set_schedule("", 12)
	ctl.routine_enabled = false
	# idle at meal hours (free slot): may cook; not outside meal hours
	asa.place_at(Vector2i(1, 2), "S")
	ctl.idle_enabled = true
	ctl._tea_cool = 999.0
	ctl._water_cool = 999.0
	ctl._teddy_cool = 999.0
	ctl._cook_cool = 0.0
	var cooked := false
	for i in 40:
		ctl._idle_t = 999.0
		ctl._tick_idle(0.0)
		if ctl._act_kind == "cook" and (ctl._act_goal.x >= 0 or ctl.cook_on):
			cooked = true
			break
		asa.place_at(Vector2i(1, 2), "S")
	t.check(cooked, "meal-hour idle: she sometimes goes to cook")
	asa.place_at(Vector2i(1, 2), "S")
	ctl._act_goal = Vector2i(-1, -1)
	ctl._act_kind = ""
	ctl.clock_hour = 15
	ctl._cook_cool = 0.0
	var off := false
	for i in 40:
		ctl._idle_t = 999.0
		ctl._tick_idle(0.0)
		if ctl._act_kind == "cook":
			off = true
		asa.place_at(Vector2i(1, 2), "S")
	t.check(not off, "outside meal hours: no idle cooking")
	ctl.idle_enabled = false
	ctl.clock_hour = 12
	# P7: pajama / office cook too (own strips); the meal slot cooks first for them as well
	for o in ["PAJAMA", "OFFICE"]:
		asa.place_at(Vector2i(1, 2), "S")
		asa.set_outfit(o)
		ctl.schedule_slot = "MEAL_EAT"
		ctl._meal_cooked = false
		t.check(ctl._desired_activity() == "COOK", "%s: meal slot cooks first" % o)
		ctl.schedule_slot = ""
	asa.set_outfit("DEFAULT")
	asa.place_at(Vector2i(2, 4), "S")
	ctl.start_cook("p-stove", false)
	asa.set_outfit("OFFICE")
	_step(ctl, 0.1)
	t.check(ctl.cook_on and asa.sheet_state() == "cook" and asa.current_clip()["texture"] == AsaSpriteSet.load_descriptor().exact_clip("OFFICE", "cook", asa.facing)["texture"], "outfit change mid-cook: keeps cooking with the office strip")
	ctl.end_cook()
	asa.set_outfit("DEFAULT")
