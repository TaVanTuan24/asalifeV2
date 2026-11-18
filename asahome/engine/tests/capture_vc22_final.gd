## Final vc22 previews (approved art, t274u): office desk work E/S/W/N, wave + react for
## default / pajama / office in all four facings, office sleep at night r0-r3.
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_vc22_final.gd -- --out=/abs/dir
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

func _layout(rot: int) -> Dictionary:
	var desk_origins: Array[Vector2i] = [Vector2i(4, 2), Vector2i(2, 4), Vector2i(2, 2), Vector2i(2, 2)]
	var desk_rots: Array[int] = [0, 1, 0, 1]
	var r := "home_main"
	var extra := [AsaFixtures.pl("p-chair", "chair_desk_lavender", 3, 3, rot, r)]
	var desk_pos: Vector2i = desk_origins[rot]
	var desk_rot: int = desk_rots[rot]
	extra.append(AsaFixtures.pl("p-desk", "desk_wood", desk_pos.x, desk_pos.y, desk_rot, r))
	var lap := AsaFixtures.pl("p-laptop", "laptop", desk_pos.x, desk_pos.y, 0, r)
	lap["layer"] = "SURFACE"
	lap["parentId"] = "p-desk"
	extra.append(lap)
	var p := AsaFixtures.home(1, extra)
	p["catalog"].append(AsaFixtures.def("chair_desk_lavender", 1, 1, "SIT", [{"dx": 1, "dy": 0, "facing": "W"}]))
	p["catalog"].append(AsaFixtures.def("desk_wood", 1, 2))
	p["catalog"].append(AsaFixtures.def("laptop", 1, 1, null, [], false, "SURFACE"))
	p["asa"]["outfit"] = "OFFICE"
	p["asa"]["pos"] = {"x": 1, "y": 5}
	p["scheduleSlot"] = ""
	p["reducedMotion"] = false
	return p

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

func _quiet(ctl: AsaController) -> void:
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	if ctl.speech != null:
		ctl.speech.clear()

func _run() -> void:
	var out := "/tmp/vc22_final"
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
	_quiet(ctl)
	var asa: AsaCharacter = ctl.asa
	var rev := 700

	# --- office desk work, four facings ---
	var wfaces: PackedStringArray = ["E", "S", "W", "N"]
	for rot in 4:
		rev += 1
		var p: Dictionary = _layout(rot)
		p["revision"] = rev
		main.handle_message({"v": 1, "id": "s%d" % rev, "type": "scene.load", "payload": p})
		_quiet(ctl)
		asa.set_outfit("OFFICE")
		asa.place_at(Vector2i(1, 5), "S")
		asa.speed = 30.0
		asa.interact("p-chair")
		for k in 400:
			if asa.is_posing() and asa.sheet_state() == "work":
				break
			asa.tick(0.02)
		_quiet(ctl)
		for k in 4:
			await process_frame
		var laptop = main.room.placement_node("p-laptop")
		print("WORK ", wfaces[rot], " state=", asa.sheet_state(), " facing=", asa.facing, " file=", asa.current_clip().get("file", ""), " hidden_laptop=", laptop != null and not laptop.visible)
		root.get_texture().get_image().save_png(out.path_join("vc22_final_work_%s_room.png" % wfaces[rot]))
		_crop(asa, Vector2i(180, 240)).save_png(out.path_join("vc22_final_work_%s.png" % wfaces[rot]))

	# --- wave + react per outfit and facing, open floor ---
	var open_place := {
		"pos": {"x": 2, "y": 4},
		"facing": "S",
		"placements": [
			_pl("p-bed", "bed_single_pink", 1, 0, 0),
			_pl("p-lamp", "lamp_round_floor", 0, 0),
			_pl("p-sofa", "sofa_pink", 0, 3),
			_pl("p-rug", "rug_round_pink", 2, 2),
			_pl("p-plant", "plant_potted", 5, 5),
		],
	}
	rev += 1
	_load_starter(main, rev, "DEFAULT", open_place)
	await process_frame
	_quiet(ctl)
	for of in ["DEFAULT", "PAJAMA", "OFFICE"]:
		asa.set_outfit(of)
		for f in ["S", "E", "W", "N"]:
			for spec in [["wave", 0.40], ["react", 0.35]]:
				asa.place_at(Vector2i(2, 4), f)
				_quiet(ctl)
				var ok: bool = asa.play_oneshot(spec[0])
				asa.tick(spec[1])
				for k in 3:
					await process_frame
				print("ONESHOT ", of, " ", spec[0], "_", f, " ok=", ok, " state=", asa.sheet_state(), " file=", asa.current_clip().get("file", ""))
				_crop(asa).save_png(out.path_join("vc22_final_%s_%s_%s.png" % [spec[0], of.to_lower(), f]))
				asa.tick(2.0)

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
		root.get_texture().get_image().save_png(out.path_join("vc22_final_office_sleep_r%d_room.png" % rot))
		_crop(asa, Vector2i(200, 240)).save_png(out.path_join("vc22_final_office_sleep_r%d.png" % rot))
		if rot == 0:
			for i in 4:
				for k in 2:
					await process_frame
				_crop(asa, Vector2i(200, 240)).save_png(out.path_join("frames").path_join("vc22_final_office_sleep_f%d.png" % i))
				asa.tick(0.5)
	print("VC22 final previews done")
	quit(0)
