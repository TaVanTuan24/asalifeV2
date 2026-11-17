## vc19 sleep/read previews (landscape 2400x1080) on the Kotlin starter layout: Asa sleeps on the bed
## (single pink r0/r1, bunk r0/r3 with its front-rail overlay) and reads at the open bookshelf in all
## four rotations (r0 W, r1 N, r2 E, r3 S). One full-frame PNG per pose, plus GIF frames gif/f_####.png.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 --fixed-fps 30 \
##     --path asahome/engine --script res://tests/capture_vc19_sleep_read.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/vc19_sleep_read"
var main
var frame_no := 0
var rev := 40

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
		if frame_no % 3 == 0:
			var img: Image = root.get_texture().get_image()
			img.resize(1200, 540, Image.INTERPOLATE_LANCZOS)
			img.save_png(out.path_join("gif/f_%04d.png" % (frame_no / 3)))

func _load(bed: Array, shelf: Array) -> void:
	rev += 1
	var p: Dictionary = DemoScene.starter(rev)
	p["placements"] = [_pl("p-bed", bed[0], bed[1], bed[2], bed[3]), _pl("s2", "lamp_round_floor", 0, 0),
		_pl("p-shelf", "bookshelf_open", shelf[0], shelf[1], shelf[2]), _pl("s4", "rug_round_pink", 2, 2),
		_pl("s5", "sofa_pink", 1, 2), _pl("s6", "table_coffee_wood", 3, 3), _pl("s7", "plant_potted", 5, 5)]
	for d in [["bookshelf_open", 1, 1, "READ"], ["bed_bunk_sky", 2, 1, "SLEEP"]]:
		p["catalog"].append({"furnitureId": d[0], "footprint": {"w": d[1], "h": d[2]}, "rotations": [0, 1, 2, 3], "layer": "FLOOR",
			"spriteKey": d[0], "walkable": false, "interactionSpots": []})
	p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 3, "y": 1}, "facing": "S"}
	main.handle_message({"v": 1, "id": "s%d" % rev, "type": "scene.load", "payload": p})
	await process_frame
	_ctl().idle_enabled = false
	await _frames(6)

func _pose(pid: String, shot: String) -> void:
	var a: AsaCharacter = _ctl().asa
	if not a.interact(pid):
		print("VC19 interact failed ", pid)
	for k in 300:
		await _frames(1)
		if a.is_posing():
			break
	await _frames(30)
	root.get_texture().get_image().save_png(out.path_join(shot + ".png"))
	print("VC19 %s posing=%s state=%s facing=%s bias=%d" % [shot, a.is_posing(), a.sheet_state(), a.facing, a.depth_bias()])
	await _frames(6)

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out.path_join("gif"))
	main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin", "coins": 50}})
	await _load(["bed_single_pink", 1, 0, 0], [4, 0, 0])
	await _pose("p-bed", "vc19_sleep_bed_single_pink_r0_S")
	await _pose("p-shelf", "vc19_read_bookshelf_open_r0_W")
	await _load(["bed_single_pink", 2, 0, 1], [4, 0, 1])
	await _pose("p-bed", "vc19_sleep_bed_single_pink_r1_W")
	await _pose("p-shelf", "vc19_read_bookshelf_open_r1_N")
	await _load(["bed_bunk_sky", 1, 0, 0], [5, 1, 2])
	await _pose("p-bed", "vc19_sleep_bed_bunk_sky_r0_S")
	await _pose("p-shelf", "vc19_read_bookshelf_open_r2_E")
	await _load(["bed_bunk_sky", 4, 0, 3], [0, 3, 3])
	await _pose("p-bed", "vc19_sleep_bed_bunk_sky_r3_W")
	await _pose("p-shelf", "vc19_read_bookshelf_open_r3_S")
	print("VC19 gif frames ", frame_no / 3)
	quit(0)
