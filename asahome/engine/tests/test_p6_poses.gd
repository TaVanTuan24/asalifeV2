## P6 default poses approved t278u: stretch (10f@8fps one-shot), water (10f@8fps one-shot),
## teddy (6f@5fps loop, floor sit). Pajama / office have their own strips since P7 (test_p7_outfits.gd).
extends RefCounted

var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _step(ctl, sec: float) -> void:
	for i in int(sec * 30.0):
		ctl.tick(1.0 / 30.0)

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	var spec := {"stretch": [10, 8, false], "water": [10, 8, false], "teddy": [6, 5, true]}
	for st in spec:
		for f in ["E", "S", "W", "N"]:
			var c: Dictionary = ss.exact_clip("DEFAULT", st, f)
			var want: Array = spec[st]
			t.check(not c.is_empty() and int(c.get("frames", 0)) == want[0] and int(c.get("fps", 0)) == want[1] and bool(c.get("loop", not want[2])) == want[2] and c.get("anchor", Vector2.ZERO) == Vector2(72, 128),
				"default %s_%s: %d f @ %d fps, loop=%s, foot (72,128)" % [st, f, want[0], want[1], str(want[2])])
			t.check(c["texture"].get_width() == 144 * int(want[0]) and c["texture"].get_height() == 144, "%s_%s strip is %d x 144 px" % [st, f, want[0]])
			t.check(not c.has("sortBias"), "%s_%s has no sortBias" % [st, f])
			if f != "E":
				t.check(c["texture"] != ss.exact_clip("DEFAULT", st, "E")["texture"], "%s_%s is its own strip (no mirror)" % [st, f])
		t.check(ss.outfits.get("pajama", {}).has(st + "_S") and ss.outfits.get("office", {}).has(st + "_S"), "P7: pajama and office have their own %s strips" % st)
	var files := {"stretch_W": "asa_default_stretch_W_10f_144_v2.webp", "water_E": "asa_default_water_E_10f_144_v2.webp",
		"water_S": "asa_default_water_S_10f_144.webp", "teddy_N": "asa_default_teddy_N_6f_144.webp"}
	var desc: Dictionary = JSON.parse_string(FileAccess.get_file_as_string("res://assets/asa/asa_sheets.json"))
	for k in files:
		t.check(str(desc["outfits"]["default"][k]["file"]) == files[k], "%s uses the approved file %s" % [k, files[k]])
	t.check(AsaLines.has_voice("teddy_1"), "the teddy line is voiced (teddy_1)")

	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": false, "authoritative": "kotlin"})
	main.room_hud._finish_tips()
	var p: Dictionary = DemoScene.starter(4)
	p["scheduleSlot"] = ""
	p["clockHour"] = 8
	_push("scene.load", p)
	await t.process_frame
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	var asa: AsaCharacter = ctl.asa
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl.rng.seed = 5
	asa.place_at(Vector2i(1, 2), "S")

	# --- stretch: end of a block says "Vươn vai chút nào" with the stretch
	ctl._block_slot = "HEALTH"
	var n0 := ctl.stretch_count
	ctl.celebrate_block()
	t.check(ctl.stretch_count == n0 + 1 and asa.sheet_state() == "stretch", "block done: Asa stretches")
	t.check(ctl.last_line_id == "block_done_1", "and says block_done_1 (Vươn vai chút nào)")
	_step(ctl, 2.0)
	t.check(asa.sheet_state() == "idle", "stretch is a one-shot back to idle")
	# stretch after waking (sleep pose -> WAKE slot)
	var bed := ctl._first_kind("SLEEP")
	t.check(bed != "", "starter has a bed")
	asa.interact(bed)
	asa.set_reduced_motion(true)
	_step(ctl, 0.5)
	asa.set_reduced_motion(false)
	t.check(asa.sheet_state() == "sleep", "asleep")
	ctl.routine_enabled = true
	ctl._user_override_t = 0.0
	n0 = ctl.stretch_count
	ctl.set_schedule("WAKE")
	_step(ctl, 4.0)
	t.check(ctl.stretch_count == n0 + 1, "wake: she gets up and stretches")
	ctl.routine_enabled = false
	# out of pajamas -> a morning stretch
	asa.place_at(Vector2i(1, 2), "S")
	asa.set_outfit("PAJAMA")
	n0 = ctl.stretch_count
	ctl.handle_command({"command": "SET_OUTFIT", "outfit": "DEFAULT"})
	_step(ctl, 1.0)
	t.check(ctl.stretch_count == n0 + 1, "pajama -> default: a morning stretch")
	_step(ctl, 2.0)

	# --- water: tap a plant, morning idle, a new plant
	var plant = main.room.placement_node("p-plant")
	n0 = ctl.water_count
	t.check(ctl.go_water("p-plant", false), "tap plant: she walks beside it")
	asa.set_reduced_motion(true)
	_step(ctl, 1.0)
	asa.set_reduced_motion(false)
	t.check(ctl.water_count == n0 + 1 and asa.sheet_state() == "water", "and waters it")
	var r: Rect2i = plant.tile_rect
	var gx := maxi(maxi(r.position.x - asa.tile.x, asa.tile.x - (r.end.x - 1)), 0)
	var gy := maxi(maxi(r.position.y - asa.tile.y, asa.tile.y - (r.end.y - 1)), 0)
	t.check(gx + gy == 1, "standing beside the plant, not diagonal (%s)" % str(asa.tile))
	var d: Vector2 = Vector2(r.get_center()) - (Vector2(asa.tile) + Vector2(0.5, 0.5))
	t.check(asa.facing == AsaFacing.from_vector(d, asa.facing), "facing the plant (%s)" % asa.facing)
	_step(ctl, 2.0)
	t.check(ctl.is_morning(), "08:00 free time is morning")
	ctl.clock_hour = 14
	t.check(not ctl.is_morning(), "14:00 is not")
	ctl.clock_hour = 8
	# tap path through the controller
	n0 = ctl.water_count
	asa.place_at(Vector2i(1, 2), "S")
	ctl._on_placement_tapped("p-plant", Vector2i(5, 5))
	asa.set_reduced_motion(true)
	_step(ctl, 1.0)
	asa.set_reduced_motion(false)
	t.check(ctl.water_count == n0 + 1, "tapping the plant sends her to water it")
	_step(ctl, 2.0)
	# new plant with the "Mình sẽ tưới mỗi sáng" line
	ctl._pending_water = "p-plant"
	ctl._pending_water_t = 0.1
	n0 = ctl.water_count
	asa.set_reduced_motion(true)
	_step(ctl, 1.0)
	asa.set_reduced_motion(false)
	t.check(ctl.water_count == n0 + 1, "new plant: she waters it right away")
	_step(ctl, 2.0)

	# --- teddy: beside the teddy prop, prop hidden while she holds it, front tiles clear
	asa.place_at(Vector2i(1, 2), "S")
	var spot := ctl.teddy_spot()
	t.check(not spot.is_empty() and str(spot["prop"]) == "p-teddy", "teddy spot is beside the teddy prop")
	var ted = main.room.placement_node("p-teddy")
	var c: Vector2i = spot["tile"]
	t.check(ctl._front_clear(c, ted.tile_rect), "nothing but the prop in front of the seat on screen")
	t.check(not main.room.door_tiles().has(c), "not on the door tile")
	AsaLines.reset_bags()   # round E: 6+ line pools, the voiced line comes first in a fresh bag
	t.check(ctl.go_teddy(), "free time: she goes to hug the teddy")
	asa.set_reduced_motion(true)
	_step(ctl, 1.0)
	asa.set_reduced_motion(false)
	t.check(ctl.teddy_on and asa.sheet_state() == "teddy" and asa.tile == c, "sitting on the floor with the teddy")
	t.check(not ted.visible and ctl.teddy_hidden == "p-teddy", "the teddy prop is in her arms (hidden)")
	t.check(ctl.last_line_id == "teddy_1", "teddy line")
	main._refresh_status()
	t.check(main.room_hud.status_label.text == "Asa đang ôm gấu bông", "status: %s" % main.room_hud.status_label.text)
	_step(ctl, 3.0)
	t.check(asa.sheet_state() == "teddy", "teddy loops (does not end on its own after one cycle)")
	# depth: feet box, rugs below, drawn after furniture behind
	var dr := asa.depth_rect()
	t.check(dr.size == Vector2(0.6, 0.6) and asa.depth_bias() == 0, "teddy sorts by the feet box, no bias")
	var rug = main.room.placement_node("p-rug")
	t.check(rug.get_parent() == main.room.floor_decals and main.room.floor_decals.z_index < main.room.entities.z_index, "rugs are floor decals, always under her")
	t.check(asa.hits(asa.get_global_transform_with_canvas() * Vector2(0, -40)), "tap target follows the seated pose")
	t.check(asa.head_point().y > -100.0, "emotes sit above the seated head")
	# tapping her keeps her hugging
	ctl._on_asa_tapped()
	t.check(ctl.teddy_on and asa.sheet_state() == "teddy", "tap: she keeps hugging (heart + teddy line)")
	# ends after a while, prop back, she stretches
	ctl._teddy_t = 0.05
	n0 = ctl.stretch_count
	_step(ctl, 0.2)
	t.check(not ctl.teddy_on and ted.visible and ctl.teddy_hidden == "", "time up: teddy back in its place")
	t.check(ctl.stretch_count == n0 + 1, "she stretches as she gets up")
	_step(ctl, 2.0)
	# interrupted by a walk
	ctl._teddy_cool = 0.0
	ctl.start_teddy("p-teddy", "E", false)
	t.check(ctl.teddy_on and asa.facing == "E", "teddy facing E")
	asa.walk_to(Vector2i(1, 2))
	_step(ctl, 0.1)
	t.check(not ctl.teddy_on and ted.visible, "walking away ends it and restores the prop")
	asa.place_at(Vector2i(1, 2), "S")
	# edit mode ends it
	ctl.start_teddy("p-teddy", "S", false)
	ctl._on_edit_mode({"enabled": true})
	t.check(not ctl.teddy_on and ted.visible, "edit mode ends it")
	ctl._on_edit_mode({"enabled": false})
	# no teddy prop: rug or quiet floor, front clear
	ted.visible = false
	var spot2 := ctl.teddy_spot()
	ted.visible = true
	t.check(not spot2.is_empty() and str(spot2["prop"]) == "" and ctl._front_clear(spot2["tile"]), "no teddy prop: a free floor spot with nothing in front")
	t.check(ctl._on_rug(spot2["tile"]), "and prefers a rug (%s)" % str(spot2["tile"]))
	# teddy in the 4 facings renders its own strip
	for f in ["E", "S", "W", "N"]:
		asa.place_at(Vector2i(1, 2), f)
		ctl.start_teddy("", f, false)
		t.check(str(asa.current_clip().get("state", "")) == "teddy" and asa.current_clip()["texture"] == ss.exact_clip("DEFAULT", "teddy", f)["texture"], "teddy_%s draws its own strip" % f)
		ctl.end_teddy()

	# --- P7: pajama / office stretch at block end (no wave fallback); a mid-hug outfit change keeps hugging
	for o in ["PAJAMA", "OFFICE"]:
		asa.place_at(Vector2i(1, 2), "S")
		asa.set_outfit(o)
		ctl._block_slot = "WORK"
		n0 = ctl.stretch_count
		ctl.celebrate_block()
		t.check(ctl.stretch_count == n0 + 1 and asa.sheet_state() == "stretch", "%s: block done stretches (%s)" % [o, asa.sheet_state()])
		_step(ctl, 2.0)
	asa.set_outfit("DEFAULT")
	ctl.start_teddy("p-teddy", "S", false)
	asa.set_outfit("PAJAMA")
	_step(ctl, 0.1)
	t.check(ctl.teddy_on and asa.sheet_state() == "teddy" and asa.current_clip()["texture"] == ss.exact_clip("PAJAMA", "teddy", asa.facing)["texture"] and not ted.visible, "outfit change mid-hug: keeps hugging with the pajama strip")
	ctl.end_teddy()
	asa.set_outfit("DEFAULT")
	main.queue_free()
	await t.process_frame
