## vc21 office sit/read (P4 approved 2026-11-17 17:48 +07, t270u).
## Sit: L-sofa (sofa_corner_peach) and stool (stool_bar_mint). Read: bookshelf_wide.
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_vc21_office_p4.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _pl(id: String, fid: String, x: int, y: int, rot := 0) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": "starter_main", "pos": {"x": x, "y": y}, "rotation": rot, "layer": "FLOOR"}

func _def(id: String, w: int, h: int) -> Dictionary:
	return {"furnitureId": id, "footprint": {"w": w, "h": h}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": id, "walkable": false, "interactionSpots": []}

func _crop(asa: AsaCharacter) -> Image:
	var img: Image = root.get_texture().get_image()
	var o: Vector2 = asa.get_global_transform_with_canvas().origin
	var r := Rect2i(Vector2i(o) - Vector2i(140, 200), Vector2i(280, 280)).intersection(Rect2i(Vector2i.ZERO, img.get_size()))
	var crop := img.get_region(r)
	crop.resize(crop.get_width() * 2, crop.get_height() * 2, Image.INTERPOLATE_NEAREST)
	return crop

func _pose(main, fid: String, w: int, h: int, rot: int, rev: int) -> AsaCharacter:
	var p: Dictionary = DemoScene.starter(rev)
	p["scheduleSlot"] = ""
	p["catalog"].append(_def(fid, w, h))
	p["placements"] = [_pl("item", fid, 2, 2, rot)]
	p["asa"] = {"outfit": "OFFICE", "roomId": "starter_main", "pos": {"x": 0, "y": 5}, "facing": "S"}
	main.handle_message({"v": 1, "id": "p%d" % rev, "type": "scene.load", "payload": p})
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	var asa: AsaCharacter = ctl.asa
	asa.set_outfit("OFFICE")
	asa.place_at(Vector2i(0, 5), "S")
	asa.speed = 30.0
	asa.interact("item")
	for k in 400:
		if asa.is_posing():
			break
		asa.tick(0.02)
	return asa

func _run() -> void:
	var out := "/tmp/vc21_office_p4"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	DirAccess.make_dir_recursive_absolute(out.path_join("frames"))
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "appDebug": true, "authoritative": "kotlin", "coins": 50}})
	var jobs := [
		["sit", "sofa_corner_peach", 2, 2],
		["sit", "stool_bar_mint", 1, 1],
		["read", "bookshelf_wide", 1, 2],
	]
	var rev := 200
	for job in jobs:
		var pose: String = job[0]
		var fid: String = job[1]
		var w: int = job[2]
		var h: int = job[3]
		for rot in 4:
			rev += 1
			var asa := _pose(main, fid, w, h, rot, rev)
			for k in 4:
				await process_frame
			var name := "vc21_office_p4_%s_%s_r%d.png" % [pose, fid, rot]
			_crop(asa).save_png(out.path_join(name))
			print("OFFICE ", name, " posing=", asa.is_posing(), " state=", asa.sheet_state(), " facing=", asa.facing, " bias=", asa.depth_bias(), " clip=", asa.current_clip().get("file", asa.current_clip().get("state", "")))
			# animation frames for one rotation (r0) to build a GIF
			if rot == 0 and asa.is_posing():
				var nframes := 4 if pose == "sit" else 8
				# 4 fps; tick one frame at a time while she stays in the pose
				for i in nframes:
					for k in 2:
						await process_frame
					var fn := "vc21_office_p4_%s_%s_f%d.png" % [pose, fid, i]
					_crop(asa).save_png(out.path_join("frames").path_join(fn))
					asa.tick(0.25)
	print("VC21 office p4 done")
	quit(0)
