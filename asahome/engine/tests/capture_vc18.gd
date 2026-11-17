## vc18 previews (landscape): starter room with Asa at 2400x1080, edit mode with the side column,
## and the entry sequence (cover before the scene arrives, then the 0.3 s fade).
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 --fixed-fps 30 \
##     --path asahome/engine --script res://tests/capture_vc18.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/vc18"

func _initialize() -> void:
	_run.call_deferred()

func _pl(id: String, fid: String, x: int, y: int) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": "starter_main", "pos": {"x": x, "y": y}, "rotation": 0, "layer": "FLOOR"}

func _shot(name: String) -> void:
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join(name + ".png"))
	print("VC18 ", name, " ", img.get_size())

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	_shot("vc18_entry_00_first_frame")
	for i in 24:
		await process_frame
	_shot("vc18_entry_01_cover_0p8s")   # cover shows "Đang mở nhà của Asa…" after 0.6 s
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
	await process_frame
	_shot("vc18_entry_02_fade_start")
	for i in 4:
		await process_frame
	_shot("vc18_entry_03_fade_mid")
	for i in 30:
		await process_frame
	_shot("vc18_room_landscape_2400x1080")
	main.editor.session.sender = func(_type: String, _p: Dictionary) -> String: return "op-preview"
	main.handle_message({"v": 1, "id": "e1", "type": "edit.mode", "payload": {"enabled": true, "inventory": [
		{"furnitureId": "plant_potted", "available": 2}, {"furnitureId": "armchair_peach", "available": 1}]}})
	main.editor.session.begin_move("s5")
	for i in 10:
		await process_frame
	_shot("vc18_edit_landscape_2400x1080")
	quit(0)
