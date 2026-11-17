## vc17 previews: starter room (ADR-016 layout) with the approved Asa sprites at 1080x2400, plus walk frames.
##   xvfb-run -a -s "-screen 0 1080x2400x24" godot --rendering-driver opengl3 --resolution 1080x2400 --fixed-fps 30 \
##     --path asahome/engine --script res://tests/capture_vc17.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _pl(id: String, fid: String, x: int, y: int) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": "starter_main", "pos": {"x": x, "y": y}, "rotation": 0, "layer": "FLOOR"}

func _run() -> void:
	var out := "/tmp/vc17"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out.path_join("walk_frames"))
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": false, "authoritative": "kotlin", "coins": 50}})
	var p: Dictionary = DemoScene.starter(9)
	p["placements"] = [_pl("s1", "bed_single_pink", 1, 0), _pl("s2", "lamp_round_floor", 0, 0), _pl("s3", "bookshelf_open", 4, 0),
		_pl("s4", "rug_round_pink", 2, 2), _pl("s5", "sofa_pink", 1, 2), _pl("s6", "table_coffee_wood", 3, 3), _pl("s7", "plant_potted", 5, 5)]
	var cat: Array = p["catalog"]
	cat.append({"furnitureId": "bookshelf_open", "footprint": {"w": 1, "h": 1}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": "bookshelf_open", "walkable": false, "interactionSpots": []})
	p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 3, "y": 1}, "facing": "S"}
	main.handle_message({"v": 1, "id": "h2", "type": "scene.load", "payload": p})
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.asa.place_at(Vector2i(3, 1), "S")
	for i in 40:
		await process_frame
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join("vc17_room_default.png"))
	print("VC17 still ", img.get_size(), " sprites_ok=", ctl.asa.sprites.ok, " clip=", not ctl.asa.current_clip().is_empty())
	# walk: (3,1) -> (4,4) -> (2,5) -> (1,1); one PNG every 3rd frame at --fixed-fps 30 = 10 fps
	var n := 0
	for goal in [Vector2i(4, 4), Vector2i(1, 5), Vector2i(0, 1), Vector2i(3, 1)]:
		ctl.asa.walk_to(goal)
		var f := 0
		while f < 600:
			await process_frame
			f += 1
			if f % 3 == 0:
				root.get_texture().get_image().save_png(out.path_join("walk_frames/f%04d.png" % n))
				n += 1
			if f > 6 and not ctl.asa.is_walking():
				break
	print("VC17 walk frames ", n)
	quit(0)
