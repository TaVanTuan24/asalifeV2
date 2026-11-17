## vc19 sit previews (landscape 2400x1080) on the real Kotlin starter layout (StarterFurnishing) plus a
## placed desk chair: sofa r0 (Asa faces E), chair r2 (faces W); then sofa r1 (faces S), chair r3 (faces N).
## Stills vc19_sit_*.png plus GIF frames gif/f_####.png every 3rd frame (10 fps at --fixed-fps 30).
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 --fixed-fps 30 \
##     --path asahome/engine --script res://tests/capture_vc19_sit.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/vc19_sit"
var main
var frame_no := 0

func _initialize() -> void:
	_run.call_deferred()

func _shot(name: String) -> void:
	root.get_texture().get_image().save_png(out.path_join(name + ".png"))
	var a: AsaCharacter = _ctl().asa
	print("VC19 %s posing=%s facing=%s bias=%d seat=%.0f off=%s" % [name, a.is_posing(), a.facing, a.depth_bias(), a.seat_height(), a.sit_offset()])

func _ctl() -> AsaController:
	return main.room.asa_layer.get_node("AsaController")

func _frames(n: int) -> void:
	for i in n:
		await process_frame
		frame_no += 1
		if frame_no % 3 == 0:
			var img: Image = root.get_texture().get_image()
			img.resize(1200, 540, Image.INTERPOLATE_LANCZOS)
			img.save_png(out.path_join("gif/f_%04d.png" % (frame_no / 3)))

func _pl(id: String, fid: String, x: int, y: int, rot := 0) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": "starter_main", "pos": {"x": x, "y": y}, "rotation": rot, "layer": "FLOOR"}

func _layout(rev: int, sofa_rot: int, chair: Array) -> Dictionary:
	var p: Dictionary = DemoScene.starter(rev)
	p["placements"] = [_pl("s1", "bed_single_pink", 1, 0), _pl("s2", "lamp_round_floor", 0, 0), _pl("s3", "bookshelf_open", 4, 0),
		_pl("s4", "rug_round_pink", 2, 2), _pl("p-sofa", "sofa_pink", 1, 2, sofa_rot), _pl("s6", "table_coffee_wood", 3, 3),
		_pl("s7", "plant_potted", 5, 5), _pl("p-chair", "chair_desk_lavender", chair[0], chair[1], chair[2])]
	p["catalog"].append({"furnitureId": "bookshelf_open", "footprint": {"w": 1, "h": 1}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": "bookshelf_open", "walkable": false, "interactionSpots": []})
	return p

func _sit(pid: String, shot: String) -> void:
	var a: AsaCharacter = _ctl().asa
	if not a.interact(pid):
		print("VC19 interact failed ", pid)
	for k in 300:
		await _frames(1)
		if a.is_posing():
			break
	await _frames(36)
	_shot(shot)
	await _frames(9)

func _load(p: Dictionary, rev: int) -> void:
	p["revision"] = rev
	main.handle_message({"v": 1, "id": "s%d" % rev, "type": "scene.load", "payload": p})
	await process_frame
	_ctl().idle_enabled = false

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out.path_join("gif"))
	main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin", "coins": 50}})
	var p: Dictionary = _layout(30, 0, [4, 2, 2])
	p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 3, "y": 1}, "facing": "S"}
	await _load(p, 30)
	await _frames(15)
	await _sit("p-sofa", "vc19_sit_sofa_r0_E")
	await _sit("p-chair", "vc19_sit_chair_desk_r2_W")
	var q: Dictionary = _layout(31, 1, [4, 2, 3])
	q["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 3, "y": 1}, "facing": "S"}
	await _load(q, 31)
	await _frames(9)
	await _sit("p-chair", "vc19_sit_chair_desk_r3_N")
	await _sit("p-sofa", "vc19_sit_sofa_r1_S")
	print("VC19 gif frames ", frame_no / 3)
	quit(0)
