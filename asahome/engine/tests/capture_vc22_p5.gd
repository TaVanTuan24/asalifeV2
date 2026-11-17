## In-room previews for unapproved p5 art: default greet wave, tap react, office sleep at night.
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_vc22_p5.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _crop(asa: AsaCharacter, pad := Vector2i(160, 220)) -> Image:
	var img: Image = root.get_texture().get_image()
	var o: Vector2 = asa.get_global_transform_with_canvas().origin
	var r := Rect2i(Vector2i(o) - pad, pad * 2).intersection(Rect2i(Vector2i.ZERO, img.get_size()))
	var crop := img.get_region(r)
	crop.resize(maxi(crop.get_width() * 2, 1), maxi(crop.get_height() * 2, 1), Image.INTERPOLATE_NEAREST)
	return crop

func _pl(id: String, fid: String, x: int, y: int, rot := 0) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": "starter_main", "pos": {"x": x, "y": y}, "rotation": rot, "layer": "FLOOR"}

func _load_starter(main, rev: int, outfit: String, extras: Dictionary = {}) -> void:
	var p: Dictionary = DemoScene.starter(rev)
	p["scheduleSlot"] = str(extras.get("scheduleSlot", ""))
	if extras.has("clockHour"):
		p["clockHour"] = int(extras["clockHour"])
	if extras.has("lighting"):
		p["lighting"] = str(extras["lighting"])
	p["reducedMotion"] = false
	p["asa"] = {"outfit": outfit, "roomId": "starter_main", "pos": extras.get("pos", {"x": 3, "y": 3}), "facing": str(extras.get("facing", "S"))}
	if extras.has("placements"):
		p["placements"] = extras["placements"]
	if extras.has("asa_slot"):
		p["asa"]["scheduleSlot"] = extras["asa_slot"]
		p["asa"]["clockHour"] = extras.get("clockHour", 22)
		p["asa"]["lighting"] = extras.get("lighting", "NIGHT")
	main.handle_message({"v": 1, "id": "s%d" % rev, "type": "scene.load", "payload": p})

func _run() -> void:
	var out := "/tmp/vc22_p5"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	DirAccess.make_dir_recursive_absolute(out.path_join("frames"))
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin", "coins": 50}})
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	var asa: AsaCharacter = ctl.asa
	var rev := 500

	# Open floor at the front of the starter room so the cabinet does not cover Asa.
	var open_place := {
		"pos": {"x": 2, "y": 4},
		"facing": "S",
		"placements": [
			_pl("p-bed", "bed_single_pink", 1, 0, 0),
			_pl("p-lamp", "lamp_round_floor", 0, 0),
			_pl("p-sofa", "sofa_pink", 0, 3),
			_pl("p-rug", "rug_round_pink", 2, 2),
			_pl("p-table", "table_coffee_wood", 3, 2),
			_pl("p-plant", "plant_potted", 5, 5),
			_pl("p-desk", "desk_wood", 5, 1, 0),
			_pl("p-chair", "chair_desk_lavender", 4, 2, 0),
		],
	}

	# --- greet wave (default outfit) ---
	rev += 1
	ctl._greeted = true
	if ctl.speech != null:
		ctl.speech.clear()
	_load_starter(main, rev, "DEFAULT", open_place)
	await process_frame
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = false
	if ctl.speech != null:
		ctl.speech.clear()
	asa.set_outfit("DEFAULT")
	asa.place_at(Vector2i(2, 4), "S")
	ctl.maybe_greet()
	# mid-wave ~ frame 3 of 8 at 8fps (0.375s)
	asa.tick(0.40)
	for k in 3:
		await process_frame
	print("WAVE posing_state=", asa.sheet_state(), " clip=", asa.current_clip().get("state", ""), " facing=", asa.facing, " oneshot=", asa._oneshot, " frame_t=", asa._anim_t)
	root.get_texture().get_image().save_png(out.path_join("vc22_p5_wave_greet_room.png"))
	# crop without the bubble so the wave itself is visible
	if ctl.speech != null:
		ctl.speech.clear()
	for k in 2:
		await process_frame
	_crop(asa).save_png(out.path_join("vc22_p5_wave_greet.png"))
	asa.play_oneshot("wave")
	for i in 8:
		for k in 2:
			await process_frame
		_crop(asa).save_png(out.path_join("frames").path_join("vc22_p5_wave_f%d.png" % i))
		asa.tick(0.125)

	# --- tap react ---
	ctl._greeted = true
	if ctl.speech != null:
		ctl.speech.clear()
	asa.place_at(Vector2i(2, 4), "S")
	asa.clear_oneshot()
	ctl._on_asa_tapped()
	asa.tick(0.35)
	for k in 3:
		await process_frame
	print("REACT state=", asa.sheet_state(), " clip=", asa.current_clip().get("state", ""), " oneshot=", asa._oneshot, " frame_t=", asa._anim_t)
	root.get_texture().get_image().save_png(out.path_join("vc22_p5_react_tap_room.png"))
	if ctl.speech != null:
		ctl.speech.clear()
	for k in 2:
		await process_frame
	_crop(asa).save_png(out.path_join("vc22_p5_react_tap.png"))
	asa.play_oneshot("react")
	for i in 6:
		for k in 2:
			await process_frame
		_crop(asa).save_png(out.path_join("frames").path_join("vc22_p5_react_f%d.png" % i))
		asa.tick(1.0 / 6.0)

	# --- office sleep in bed at night, all four rotations ---
	var faces: PackedStringArray = ["S", "W", "N", "E"]  # typical sleepFacing labels; actual comes from the bed
	for rot in 4:
		rev += 1
		ctl._greeted = true
		if ctl.speech != null:
			ctl.speech.clear()
		var extra := {
			"scheduleSlot": "SLEEP",
			"asa_slot": "SLEEP",
			"clockHour": 22,
			"lighting": "NIGHT",
			"pos": {"x": 0, "y": 5},
			"facing": "S",
			"placements": [
				_pl("p-bed", "bed_single_pink", 2, 1, rot),
				_pl("p-lamp", "lamp_round_floor", 0, 0),
				_pl("p-rug", "rug_round_pink", 2, 3),
				_pl("p-sofa", "sofa_pink", 0, 3),
				_pl("p-table", "table_coffee_wood", 4, 3),
				_pl("p-plant", "plant_potted", 5, 5),
			],
		}
		_load_starter(main, rev, "OFFICE", extra)
		await process_frame
		ctl.idle_enabled = false
		ctl.routine_enabled = false
		ctl._greeted = true
		if ctl.speech != null:
			ctl.speech.clear()
		if main.has_method("hide_asa_speech"):
			main.hide_asa_speech()
		asa.set_outfit("OFFICE")
		asa.place_at(Vector2i(0, 5), "S")
		asa.speed = 30.0
		asa.interact("p-bed")
		for k in 400:
			if asa.is_posing() and asa.sheet_state() == "sleep":
				break
			asa.tick(0.02)
		for k in 4:
			await process_frame
		if ctl.speech != null:
			ctl.speech.clear()
		var face: String = asa.facing
		print("SLEEP r", rot, " posing=", asa.is_posing(), " state=", asa.sheet_state(), " clip=", asa.current_clip().get("state", ""), " facing=", face, " bias=", asa.depth_bias(), " outfit=", asa.outfit)
		root.get_texture().get_image().save_png(out.path_join("vc22_p5_office_sleep_r%d_room.png" % rot))
		_crop(asa, Vector2i(200, 240)).save_png(out.path_join("vc22_p5_office_sleep_r%d.png" % rot))
		if rot == 0:
			for i in 4:
				for k in 2:
					await process_frame
				_crop(asa, Vector2i(200, 240)).save_png(out.path_join("frames").path_join("vc22_p5_office_sleep_f%d.png" % i))
				asa.tick(0.5)
	print("VC22 p5 previews done")
	quit(0)
