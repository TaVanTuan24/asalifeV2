## P7 approved 2026-11-18 18:11 +07 (sheet asa_sheets_p7_v13.json, md5 4d27dd36): pajama and office
## tea / stretch / water / teddy / cook, E/S/W/N each. The five P6 behaviours now run for every
## outfit exactly like default, with the outfit's own strip (no wave fallback, no borrowed art).
extends RefCounted

var tr

const SPEC := {"tea": [10, 8, false], "stretch": [10, 8, false], "water": [10, 8, false], "teddy": [6, 5, true], "cook": [12, 8, true]}
const V2 := {"OFFICE": {"tea_E": "asa_office_tea_E_10f_144_v2.webp"}, "PAJAMA": {"tea_N": "asa_pajama_tea_N_10f_144_v2.webp", "stretch_E": "asa_pajama_stretch_E_10f_144_v2.webp", "stretch_S": "asa_pajama_stretch_S_10f_144_v2.webp"}}

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _step(ctl, sec: float) -> void:
	for i in int(sec * 30.0):
		ctl.tick(1.0 / 30.0)

func _own(t, asa: AsaCharacter, ss: AsaSpriteSet, o: String, st: String, label: String) -> void:
	t.check(asa.sheet_state() == st and asa.current_clip()["texture"] == ss.exact_clip(o, st, asa.facing)["texture"] and asa.current_clip()["texture"] != ss.exact_clip("DEFAULT", st, asa.facing)["texture"],
		"%s %s: plays the %s strip (%s, facing %s)" % [o, label, o.to_lower(), asa.sheet_state(), asa.facing])

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	var desc: Dictionary = JSON.parse_string(FileAccess.get_file_as_string("res://assets/asa/asa_sheets.json"))
	for o in ["PAJAMA", "OFFICE"]:
		var ok := true
		for st in SPEC:
			var want: Array = SPEC[st]
			for f in ["E", "S", "W", "N"]:
				var c: Dictionary = ss.exact_clip(o, st, f)
				var d: Dictionary = desc["outfits"][o.to_lower()].get(st + "_" + f, {})
				var good: bool = not d.is_empty() and ss.has_clip(o, st, f) and int(c.get("frames", 0)) == want[0] and int(c.get("fps", 0)) == want[1] \
					and bool(c.get("loop", false)) == want[2] and c.get("anchor", Vector2.ZERO) == Vector2(72, 128) and not c.has("sortBias") \
					and c["texture"].get_width() == 144 * int(want[0]) and c["texture"].get_height() == 144 \
					and c["texture"] != ss.exact_clip("DEFAULT", st, f)["texture"] and str(d.get("file", "")).begins_with("asa_%s_%s_%s_" % [o.to_lower(), st, f])
				if f != "E":
					good = good and c["texture"] != ss.exact_clip(o, st, "E")["texture"]
				if not good:
					ok = false
					t.check(false, "%s %s_%s matches the approved spec" % [o, st, f])
		t.check(ok, "%s: 20 own strips (tea/stretch/water 10f@8 one-shot, teddy 6f@5 loop, cook 12f@8 loop), foot (72,128), no sortBias, no mirror" % o)
		for k in V2.get(o, {}):
			t.check(str(desc["outfits"][o.to_lower()][k]["file"]) == V2[o][k], "%s %s uses %s" % [o, k, V2[o][k]])
	var K = load("res://tests/test_p6_cook.gd")

	for o in ["PAJAMA", "OFFICE"]:
		var main = load("res://main.tscn").instantiate()
		t.root.add_child(main)
		await t.process_frame
		tr = load("res://tests/fake_transport.gd").new()
		main.client.attach(tr)
		_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": false, "authoritative": "kotlin"})
		main.room_hud._finish_tips()
		var p: Dictionary = K.kitchen_scene()
		p["scheduleSlot"] = ""
		p["clockHour"] = 8
		p["asa"]["outfit"] = o
		_push("scene.load", p)
		await t.process_frame
		var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
		var asa: AsaCharacter = ctl.asa
		ctl.idle_enabled = false
		ctl.routine_enabled = false
		ctl.rng.seed = 7
		t.check(asa.outfit == o, "%s: scene outfit applied" % o)
		asa.place_at(Vector2i(1, 2), "S")
		# stretch at the end of a block, with the line (no wave fallback)
		ctl._block_slot = "WORK"
		var n0 := ctl.stretch_count
		ctl.celebrate_block()
		t.check(ctl.stretch_count == n0 + 1 and ctl.last_line_id == "block_done_1", "%s: block done stretches and says block_done_1" % o)
		_own(t, asa, ss, o, "stretch", "block-done stretch")
		_step(ctl, 2.0)
		t.check(asa.sheet_state() == "idle", "%s: stretch returns to idle" % o)
		# tea at the coffee table
		n0 = ctl.tea_count
		t.check(ctl.can_tea() and ctl.go_have_tea(), "%s: goes for tea" % o)
		asa.set_reduced_motion(true)
		_step(ctl, 1.5)
		asa.set_reduced_motion(false)
		t.check(ctl.tea_count == n0 + 1, "%s: sips tea" % o)
		_own(t, asa, ss, o, "tea", "tea")
		_step(ctl, 2.0)
		# water the plant
		n0 = ctl.water_count
		t.check(ctl.go_water("p-plant", false), "%s: walks to the plant" % o)
		asa.set_reduced_motion(true)
		_step(ctl, 1.5)
		asa.set_reduced_motion(false)
		t.check(ctl.water_count == n0 + 1, "%s: waters it" % o)
		_own(t, asa, ss, o, "water", "water")
		_step(ctl, 2.0)
		# teddy: same spot rules as default (3 free tiles in front), prop hidden while she holds it
		asa.place_at(Vector2i(1, 2), "S")
		var spot := ctl.teddy_spot()
		var ted = main.room.placement_node("p-teddy")
		t.check(not spot.is_empty() and str(spot["prop"]) == "p-teddy" and ctl._front_clear(spot["tile"], ted.tile_rect), "%s: teddy spot beside the prop, front tiles clear" % o)
		t.check(ctl.go_teddy("", false), "%s: goes to hug the teddy" % o)
		asa.set_reduced_motion(true)
		_step(ctl, 1.5)
		t.check(ctl.teddy_on and not ted.visible, "%s: hugging, prop in her arms" % o)
		_own(t, asa, ss, o, "teddy", "teddy")
		t.check(asa.depth_bias() == 0, "%s: teddy has no sort bias (floor pose)" % o)
		ctl.end_teddy()
		asa.set_reduced_motion(false)
		t.check(ted.visible, "%s: teddy back in place" % o)
		# cook: tap the stove (meal hour), then the meal slot cooks first
		ctl.clock_hour = 12
		asa.place_at(Vector2i(1, 2), "S")
		t.check(ctl.go_cook(), "%s: goes to cook" % o)
		asa.set_reduced_motion(true)
		_step(ctl, 2.0)
		t.check(ctl.cook_on and asa.tile == Vector2i(2, 4) and asa.facing == "S", "%s: cooking in front of the stove, facing it (%s %s)" % [o, str(asa.tile), asa.facing])
		_own(t, asa, ss, o, "cook", "cook")
		ctl.end_cook()
		asa.set_reduced_motion(false)
		ctl._cook_cool = 0.0
		ctl.schedule_slot = "MEAL_EAT"
		ctl._meal_cooked = false
		t.check(ctl._desired_activity() == "COOK", "%s: meal slot cooks first" % o)
		ctl.schedule_slot = ""
		main.queue_free()
		await t.process_frame

	# out of pajamas into office: a morning stretch too (office has its own strip)
	var m2 = load("res://main.tscn").instantiate()
	t.root.add_child(m2)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	m2.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": false, "authoritative": "kotlin"})
	var p2: Dictionary = DemoScene.starter(8)
	p2["clockHour"] = 8
	p2["asa"]["outfit"] = "PAJAMA"
	_push("scene.load", p2)
	await t.process_frame
	var c2: AsaController = m2.room.asa_layer.get_node("AsaController")
	c2.idle_enabled = false
	c2.routine_enabled = false
	c2.asa.place_at(Vector2i(1, 2), "S")
	var s0 := c2.stretch_count
	c2.handle_command({"command": "SET_OUTFIT", "outfit": "OFFICE"})
	_step(c2, 1.0)
	t.check(c2.stretch_count == s0 + 1 and c2.asa.outfit == "OFFICE", "pajama -> office: a morning stretch")
	_own(t, c2.asa, ss, "OFFICE", "stretch", "wake stretch")
	m2.queue_free()
	await t.process_frame
