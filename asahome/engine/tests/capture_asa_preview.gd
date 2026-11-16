## Asa previews (real renderer, not --headless). Placeholder by default; pass a LOCAL descriptor to
## try uncommitted sheets (never commit Asa art before approval):
##   xvfb-run -a -s "-screen 0 720x1280x24" godot --rendering-driver opengl3 --path asahome/engine \
##     --resolution 720x1280 --script res://tests/capture_asa_preview.gd -- --out=/abs/dir [--asa-sheets=/abs/asa_sheets.json] [--gif-frames=1]
extends SceneTree

const DT := 1.0 / 60.0
var main
var ctl: AsaController
var out := "/tmp"
var tag := "placeholder"

func _initialize() -> void:
	_run.call_deferred()

func _msg(type: String, payload: Dictionary) -> void:
	main.handle_message({"v": 1, "id": "cap-%d" % randi(), "type": type, "payload": payload})

func _shot(name: String) -> void:
	for i in 3:
		await process_frame
	var img: Image = root.get_texture().get_image()
	var path := out.path_join("%s_%s.png" % [name, tag])
	img.save_png(path)
	print("PREVIEW ", path, " asa=", ctl.asa.anim, "/", ctl.asa.facing, " tile=", ctl.asa.tile, " z=", ctl.asa.z_index)

func _sim(seconds: float, frame_dir := "", every := 3) -> void:
	var n := int(seconds / DT)
	for i in n:
		ctl.tick(DT)
		await process_frame
		if frame_dir != "" and i % every == 0:
			root.get_texture().get_image().save_png(frame_dir.path_join("f%04d.png" % i))

func _until_mode(m: int, max_s := 15.0) -> void:
	var t := 0.0
	while ctl.asa.mode != m and t < max_s:
		ctl.tick(DT)
		await process_frame
		t += DT

func _run() -> void:
	var sheets := ""
	var gif := false
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
		elif a.begins_with("--asa-sheets="):
			sheets = a.substr(13)
		elif a == "--gif-frames=1":
			gif = true
	DirAccess.make_dir_recursive_absolute(out)
	main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.set_process(false)
	ctl.idle_enabled = false
	if sheets != "":
		var s := AsaSpriteSet.load_descriptor(sheets)
		print("ASA_SHEETS ok=", s.ok, " err=", s.error, " outfits=", s.outfits.keys())
		if s.ok:
			ctl.asa.sprites = s
			tag = "previewart"
	ctl.show_path_debug(true)
	_msg("host.hello", {"protocol": 1, "reducedMotion": false})
	var scene := DemoScene.starter(7)
	scene["asa"]["pos"] = {"x": 4, "y": 5}
	_msg("scene.load", scene)
	_msg("camera.set", {"zoom": 1.25, "focus": {"x": 3, "y": 3}})
	await _sim(0.1)
	await _shot("a01_idle_S")
	ctl.asa.walk_to(Vector2i(0, 2))
	await _sim(1.0)
	await _shot("a02_walking_path")
	await _until_mode(AsaCharacter.Mode.IDLE)
	ctl.asa.interact("p-bed")
	await _until_mode(AsaCharacter.Mode.POSE)
	await _sim(0.3)
	await _shot("a03_sleep_bed")
	ctl.asa.interact("p-sofa")
	await _until_mode(AsaCharacter.Mode.POSE)
	await _sim(0.3)
	await _shot("a04_sit_sofa")
	ctl.asa.interact("p-shelf")
	await _until_mode(AsaCharacter.Mode.POSE)
	await _sim(0.3)
	await _shot("a05_read_bookshelf")
	ctl.asa.place_at(Vector2i(2, 1), "E")   # behind the teddy (3,1)? -> left of it, and behind coffee table row
	await _sim(0.1)
	await _shot("a06_depth_left_of_teddy")
	ctl.asa.place_at(Vector2i(4, 3), "S")   # behind the bookshelf (5,3..4)
	await _sim(0.1)
	await _shot("a07_depth_behind_shelf_front_of_coffee")
	for f in ["E", "S", "W", "N"]:
		ctl.asa.place_at(Vector2i(3, 5), f)
		await _sim(0.05)
		await _shot("a08_facing_%s" % f)
	if gif:
		var fd := out.path_join("gif_frames_%s" % tag)
		DirAccess.make_dir_recursive_absolute(fd)
		ctl.asa.place_at(Vector2i(0, 5), "E")
		ctl.asa.walk_to(Vector2i(4, 1))
		await _sim(3.2, fd, 3)
		ctl.asa.interact("p-bed")
		DirAccess.make_dir_recursive_absolute(fd + "_b")
		await _sim(2.4, fd + "_b", 3)
	_msg("scene.load", DemoScene.villa(30))
	await _sim(0.1)
	ctl.asa.walk_to(Vector2i(14, 10))
	await _sim(1.5)
	await _shot("a09_villa_long_path")
	quit(0)
