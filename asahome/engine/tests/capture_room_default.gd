## Default room view on a POCO F5-sized portrait screen with the ADR-016 starter layout (Kotlin positions).
##   xvfb-run -a -s "-screen 0 1080x2400x24" godot --rendering-driver opengl3 --resolution 1080x2400 \
##     --path asahome/engine --script res://tests/capture_room_default.gd -- --out=/abs/file.png
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _pl(id: String, fid: String, x: int, y: int) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": "starter_main", "pos": {"x": x, "y": y}, "rotation": 0, "layer": "FLOOR"}

func _run() -> void:
	var out := "/tmp/room_default.png"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin", "coins": 50}})
	var p: Dictionary = DemoScene.starter(9)
	# StarterFurnishing.ITEMS (shared/commonMain asahome/StarterFurnishing.kt)
	p["placements"] = [_pl("s1", "bed_single_pink", 1, 0), _pl("s2", "lamp_round_floor", 0, 0), _pl("s3", "bookshelf_open", 4, 0),
		_pl("s4", "rug_round_pink", 2, 2), _pl("s5", "sofa_pink", 1, 2), _pl("s6", "table_coffee_wood", 3, 3), _pl("s7", "plant_potted", 5, 5)]
	p["coins"] = 50
	var cat: Array = p["catalog"]
	cat.append({"furnitureId": "bookshelf_open", "footprint": {"w": 1, "h": 1}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": "bookshelf_open", "walkable": false, "interactionSpots": []})
	main.handle_message({"v": 1, "id": "h2", "type": "scene.load", "payload": p})
	for i in 90:
		await process_frame
	var img: Image = root.get_texture().get_image()
	img.save_png(out)
	print("ROOM_DEFAULT ", out, " ", img.get_size(), " view=", main.camera.view_size(), " zoom=", main.camera.zoom.x, " fit=", main.camera.fit_zoom)
	quit(0)
