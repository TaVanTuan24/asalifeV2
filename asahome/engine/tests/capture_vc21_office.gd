## vc21 office previews (landscape 2400x1080) on the Kotlin starter layout with scene.load asa.outfit
## OFFICE: idle in the four facings, walking (GIF frames gif/f_####.png, only while she walks), the
## sit pose (no office art yet — default clip), and the debug "Đổi đồ" button in the left column.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 --fixed-fps 30 \
##     --path asahome/engine --script res://tests/capture_vc21_office.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/vc21_office"
var main
var frame_no := 0
var gif_no := 0
var recording := false

func _initialize() -> void:
	_run.call_deferred()

func _ctl() -> AsaController:
	return main.room.asa_layer.get_node("AsaController")

func _pl(id: String, fid: String, x: int, y: int, rot := 0) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": "starter_main", "pos": {"x": x, "y": y}, "rotation": rot, "layer": "FLOOR"}

func _frames(n: int) -> void:
	for i in n:
		await process_frame
		frame_no += 1
		if recording and frame_no % 3 == 0:
			var img: Image = root.get_texture().get_image()
			img.resize(1200, 540, Image.INTERPOLATE_LANCZOS)
			img.save_png(out.path_join("gif/f_%04d.png" % gif_no))
			gif_no += 1

func _shot(name: String) -> void:
	root.get_texture().get_image().save_png(out.path_join(name + ".png"))
	var a: AsaCharacter = _ctl().asa
	print("VC21 %s outfit=%s state=%s facing=%s clip=%s frames=%d btn=%s @ %s" % [name, a.outfit, a.sheet_state(), a.facing, a.current_clip().get("state", "?"), a.current_clip().get("frames", 0), main.room_hud.btn_outfit.visible, main.room_hud.btn_outfit.get_global_rect()])

func _walk(to: Vector2i) -> void:
	var a: AsaCharacter = _ctl().asa
	var plan := a.walk_to(to)
	print("VC21 walk ", to, " reachable=", plan["reachable"], " path=", plan["path"].size(), " mode=", a.mode, " from ", a.tile)
	for k in 600:
		await _frames(1)
		if a.mode != AsaCharacter.Mode.WALK:
			break

func _pose(pid: String, shot: String) -> void:
	var a: AsaCharacter = _ctl().asa
	if not a.interact(pid):
		print("VC21 interact failed ", pid)
	for k in 400:
		await _frames(1)
		if a.is_posing():
			break
	await _frames(30)
	_shot(shot)

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out.path_join("gif"))
	main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	# appDebug true so the button is visible the same way a device debug APK will show it
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": false, "authoritative": "kotlin", "coins": 50, "appDebug": true}})
	var p: Dictionary = DemoScene.starter(50)
	p["placements"] = [_pl("p-bed", "bed_single_pink", 1, 0, 0), _pl("s2", "lamp_round_floor", 0, 0),
		_pl("p-shelf", "bookshelf_open", 4, 0, 0), _pl("s4", "rug_round_pink", 2, 2),
		_pl("p-sofa", "sofa_pink", 1, 2), _pl("s7", "plant_potted", 5, 5)]
	p["catalog"].append({"furnitureId": "bookshelf_open", "footprint": {"w": 1, "h": 1}, "rotations": [0, 1, 2, 3], "layer": "FLOOR",
		"spriteKey": "bookshelf_open", "walkable": false, "interactionSpots": []})
	p["asa"] = {"outfit": "OFFICE", "roomId": "starter_main", "pos": {"x": 3, "y": 3}, "facing": "S"}
	main.handle_message({"v": 1, "id": "s50", "type": "scene.load", "payload": p})
	await process_frame
	_ctl().idle_enabled = false
	var a: AsaCharacter = _ctl().asa
	main.apply_screen_layout()
	await _frames(4)
	_shot("vc21_debug_button_landscape")
	for f in ["E", "S", "W", "N"]:
		a.place_at(Vector2i(3, 3), f)
		await _frames(20)
		_shot("vc21_office_idle_%s" % f)
	recording = true
	for t in [Vector2i(5, 3), Vector2i(5, 1), Vector2i(3, 1), Vector2i(3, 4), Vector2i(4, 4), Vector2i(3, 3)]:
		await _walk(t)
	await _frames(15)
	recording = false
	a.walk_to(Vector2i(5, 1))
	await _frames(20)
	_shot("vc21_office_walk_mid")
	await _walk(Vector2i(5, 1))
	await _pose("p-sofa", "vc21_office_sit_sofa_pink_default_clip")
	main.handle_message({"v": 1, "id": "c1", "type": "asa.command", "payload": {"command": "SET_OUTFIT", "outfit": "DEFAULT"}})
	a.place_at(Vector2i(3, 3), "S")
	await _frames(20)
	_shot("vc21_default_idle_S_compare")
	print("VC21 gif frames ", gif_no, " app_debug=", main.is_app_debug(), " btn=", main.room_hud.btn_outfit.visible)
	quit(0)
