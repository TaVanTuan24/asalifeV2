extends SceneTree
const BEDS := ["bed_single_pink", "bed_double_lavender", "bed_bunk_sky"]
func _initialize() -> void:
	_run.call_deferred()
func _run() -> void:
	var out := "/tmp/vc21_beds3"
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin"}})
	var rev := 40
	for fid in BEDS:
		for rot in 4:
			rev += 1
			var p: Dictionary = DemoScene.starter(rev)
			var fp := [2, 1]
			if fid == "bed_double_lavender":
				fp = [2, 2]
			p["catalog"].append({"furnitureId": fid, "footprint": {"w": fp[0], "h": fp[1]}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": fid, "walkable": false, "interactionSpots": []})
			p["placements"] = [{"placementId": "bed", "furnitureId": fid, "roomId": "starter_main", "pos": {"x": 2, "y": 2}, "rotation": rot, "layer": "FLOOR"}]
			p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 0, "y": 5}, "facing": "S"}
			main.handle_message({"v": 1, "id": "s%d" % rev, "type": "scene.load", "payload": p})
			await process_frame
			var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
			ctl.idle_enabled = false
			var asa: AsaCharacter = ctl.asa
			asa.speed = 30.0
			asa.interact("bed")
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
			crop.save_png(out.path_join("%s_r%d.png" % [fid, rot]))
			print("BED %s r%d posing=%s facing=%s bias=%d" % [fid, rot, asa.is_posing(), asa.facing, asa.depth_bias()])
	quit(0)
