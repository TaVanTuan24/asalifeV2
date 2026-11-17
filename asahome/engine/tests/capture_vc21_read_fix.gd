## vc21 READ stand-in-front fix: Asa reads at bookshelf_wide at r0-r3 in default, pajama, office.
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_vc21_read_fix.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _pl(id: String, fid: String, x: int, y: int, rot := 0) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": "starter_main", "pos": {"x": x, "y": y}, "rotation": rot, "layer": "FLOOR"}

func _def(id: String, w: int, h: int) -> Dictionary:
	return {"furnitureId": id, "footprint": {"w": w, "h": h}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": id, "walkable": false, "interaction": "READ", "interactionSpots": [{"dx": 1, "dy": 0, "facing": "W"}]}

func _crop(asa: AsaCharacter) -> Image:
	var img: Image = root.get_texture().get_image()
	var o: Vector2 = asa.get_global_transform_with_canvas().origin
	var r := Rect2i(Vector2i(o) - Vector2i(140, 200), Vector2i(280, 280)).intersection(Rect2i(Vector2i.ZERO, img.get_size()))
	var crop := img.get_region(r)
	crop.resize(crop.get_width() * 2, crop.get_height() * 2, Image.INTERPOLATE_NEAREST)
	return crop

func _pose(main, outfit: String, rot: int, rev: int) -> AsaCharacter:
	var p: Dictionary = DemoScene.starter(rev)
	p["scheduleSlot"] = ""
	p["catalog"].append(_def("bookshelf_wide", 1, 2))
	p["placements"] = [_pl("item", "bookshelf_wide", 2, 2, rot)]
	p["asa"] = {"outfit": outfit, "roomId": "starter_main", "pos": {"x": 0, "y": 5}, "facing": "S"}
	main.handle_message({"v": 1, "id": "p%d" % rev, "type": "scene.load", "payload": p})
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	var asa: AsaCharacter = ctl.asa
	asa.set_outfit(outfit)
	asa.place_at(Vector2i(0, 5), "S")
	asa.speed = 30.0
	asa.interact("item")
	for k in 400:
		if asa.is_posing():
			break
		asa.tick(0.02)
	return asa

func _run() -> void:
	var out := "/tmp/vc21_read_fix"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "appDebug": true, "authoritative": "kotlin", "coins": 50}})
	var rev := 300
	for outfit in ["DEFAULT", "PAJAMA", "OFFICE"]:
		var tag: String = outfit.to_lower()
		for rot in 4:
			rev += 1
			var asa := _pose(main, outfit, rot, rev)
			for k in 4:
				await process_frame
			var name := "vc21_read_fix_%s_bookshelf_wide_r%d.png" % [tag, rot]
			_crop(asa).save_png(out.path_join(name))
			print("READ_FIX ", name, " posing=", asa.is_posing(), " state=", asa.sheet_state(), " facing=", asa.facing, " pos=", asa.pos_g, " bias=", asa.depth_bias())
	print("VC21 read fix done")
	quit(0)
