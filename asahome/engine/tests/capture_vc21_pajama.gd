## vc21 pajama sit/read/sleep (P4 approved 2026-11-17 16:38 +07) plus art-nit poses.
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_vc21_pajama.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _pl(id: String, fid: String, x: int, y: int, rot := 0) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": "starter_main", "pos": {"x": x, "y": y}, "rotation": rot, "layer": "FLOOR"}

func _def(id: String, w: int, h: int) -> Dictionary:
	return {"furnitureId": id, "footprint": {"w": w, "h": h}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": id, "walkable": false, "interactionSpots": []}

func _fp(fid: String) -> Array:
	var m = JSON.parse_string(FileAccess.get_file_as_string("res://assets/manifest.json"))
	for f in m["furniture"]:
		if f["id"] == fid:
			return [int(f["footprint"][0]), int(f["footprint"][1])]
	return [1, 1]

func _run() -> void:
	var out := "/tmp/vc21_pajama"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "appDebug": true, "authoritative": "kotlin", "coins": 50}})
	var ctl: AsaController
	var asa: AsaCharacter
	var rev := 100
	# sit / read / sleep on the common furniture, all 4 rotations
	var jobs := [
		["sit", "sofa_pink", 1, 2],
		["read", "bookshelf_open", 1, 1],
		["read", "bookshelf_wide", 1, 2],
		["sleep", "bed_single_pink", 2, 1],
		["sleep", "bed_bunk_sky", 2, 1],
		["sleep", "bed_double_lavender", 2, 2],
		["sit", "sofa_long_lavender", 2, 2],
		["sit", "sofa_corner_peach", 2, 2],
	]
	for job in jobs:
		var pose: String = job[0]
		var fid: String = job[1]
		var w: int = job[2]
		var h: int = job[3]
		for rot in 4:
			rev += 1
			var p: Dictionary = DemoScene.starter(rev)
			p["scheduleSlot"] = ""
			p["catalog"].append(_def(fid, w, h))
			p["placements"] = [_pl("item", fid, 2, 2, rot)]
			p["asa"] = {"outfit": "PAJAMA", "roomId": "starter_main", "pos": {"x": 0, "y": 5}, "facing": "S"}
			main.handle_message({"v": 1, "id": "p%d" % rev, "type": "scene.load", "payload": p})
			await process_frame
			ctl = main.room.asa_layer.get_node("AsaController")
			ctl.idle_enabled = false
			asa = ctl.asa
			asa.set_outfit("PAJAMA")
			asa.place_at(Vector2i(0, 5), "S")
			asa.speed = 30.0
			asa.interact("item")
			for k in 400:
				if asa.is_posing():
					break
				asa.tick(0.02)
			for k in 4:
				await process_frame
			var img: Image = root.get_texture().get_image()
			var o: Vector2 = asa.get_global_transform_with_canvas().origin
			var r := Rect2i(Vector2i(o) - Vector2i(140, 200), Vector2i(280, 280)).intersection(Rect2i(Vector2i.ZERO, img.get_size()))
			var crop := img.get_region(r)
			crop.resize(crop.get_width() * 2, crop.get_height() * 2, Image.INTERPOLATE_NEAREST)
			var name := "vc21_pajama_%s_%s_r%d.png" % [pose, fid, rot]
			crop.save_png(out.path_join(name))
			print("PAJAMA ", name, " posing=", asa.is_posing(), " state=", asa.sheet_state(), " facing=", asa.facing, " bias=", asa.depth_bias(), " clip=", asa.current_clip().get("state", ""))
	print("VC21 pajama done")
	quit(0)
