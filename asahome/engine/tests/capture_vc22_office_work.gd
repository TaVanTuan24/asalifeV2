## In-room previews for P1-01 office work art (local wip branch only, not shipped).
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_vc22_office_work.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _crop(asa: AsaCharacter, pad := Vector2i(180, 240)) -> Image:
	var img: Image = root.get_texture().get_image()
	var o: Vector2 = asa.get_global_transform_with_canvas().origin
	var r := Rect2i(Vector2i(o) - pad, pad * 2).intersection(Rect2i(Vector2i.ZERO, img.get_size()))
	var crop := img.get_region(r)
	crop.resize(crop.get_width() * 2, crop.get_height() * 2, Image.INTERPOLATE_NEAREST)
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

func _run() -> void:
	var out := "/tmp/vc22_office_work"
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
	ctl._greeted = true
	if ctl.speech != null:
		ctl.speech.clear()
	var asa: AsaCharacter = ctl.asa
	var faces: PackedStringArray = ["E", "S", "W", "N"]
	var rev := 300
	for rot in 4:
		rev += 1
		var p: Dictionary = _layout(rot)
		p["revision"] = rev
		main.handle_message({"v": 1, "id": "s%d" % rev, "type": "scene.load", "payload": p})
		ctl._greeted = true
		if ctl.speech != null:
			ctl.speech.clear()
		asa.set_outfit("OFFICE")
		asa.place_at(Vector2i(1, 5), "S")
		asa.speed = 30.0
		asa.interact("p-chair")
		for k in 400:
			if asa.is_posing() and asa.sheet_state() == "work":
				break
			asa.tick(0.02)
		if ctl.speech != null:
			ctl.speech.clear()
		for k in 4:
			await process_frame
		var face: String = faces[rot]
		var full: Image = root.get_texture().get_image()
		full.save_png(out.path_join("vc22_office_work_%s_room.png" % face))
		_crop(asa).save_png(out.path_join("vc22_office_work_%s.png" % face))
		var laptop = main.room.placement_node("p-laptop")
		var chair = main.room.placement_node("p-chair")
		print("WORK ", face, " posing=", asa.is_posing(), " state=", asa.sheet_state(), " clip_state=", asa.current_clip().get("state", ""), " facing=", asa.facing, " hidden_laptop=", laptop != null and not laptop.visible, " chair_off=", chair.visual_offset_tiles(), " shift=", asa.work_visual_shift())
		# 8fps loop KA K0 KB K0 — 4 frames
		for i in 4:
			for k in 2:
				await process_frame
			_crop(asa).save_png(out.path_join("frames").path_join("vc22_office_work_%s_f%d.png" % [face, i]))
			asa.tick(0.125)
		# restore chair / laptop when standing
		if rot == 0:
			asa.place_at(Vector2i(1, 5), "S")
			for k in 4:
				await process_frame
			full = root.get_texture().get_image()
			full.save_png(out.path_join("vc22_office_work_E_standing.png"))
			print("STAND E laptop_visible=", laptop.visible, " chair_off=", chair.visual_offset_tiles(), " state=", asa.sheet_state())
	print("VC22 office work previews done")
	quit(0)
