## Renders the main scene with a demo payload and saves PNGs (needs a real renderer, not --headless):
##   xvfb-run -s "-screen 0 720x1280x24" godot --rendering-driver opengl3 --path asahome/engine \
##     --script res://tests/capture_preview.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _shot(main, out: String, name: String, frames := 20) -> void:
	for i in frames:
		await process_frame
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join(name + ".png"))
	print("PREVIEW ", out.path_join(name + ".png"), " ", img.get_size(), " fps=", Engine.get_frames_per_second(),
		" draw_calls=", Performance.get_monitor(Performance.RENDER_TOTAL_DRAW_CALLS_IN_FRAME),
		" manifest=", main.room.assets.ok)

func _msg(main, type: String, payload: Dictionary) -> void:
	main.handle_message({"v": 1, "id": "cap-%d" % randi(), "type": type, "payload": payload})

func _run() -> void:
	var out := "/tmp"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	_msg(main, "host.hello", {"protocol": 1, "reducedMotion": true})
	_msg(main, "scene.load", DemoScene.starter(7))
	await _shot(main, out, "01_starter_6x6")
	_msg(main, "camera.set", {"zoom": 2.0, "focus": {"x": 3, "y": 2}})
	await _shot(main, out, "02_starter_zoom2")
	_msg(main, "scene.load", DemoScene.expanded(9))
	await _shot(main, out, "03_expanded_8x8")
	var asa := Node2D.new()
	asa.set_script(load("res://tests/asa_probe.gd"))
	main.room.add_entity(asa, Rect2(4.2, 2.2, 0.6, 0.6))  # behind shelf (5,3), in front of coffee table (3,3)
	asa.position = Iso.grid_to_local(Vector2(4.5, 2.5))
	await _shot(main, out, "04_probe_depth")
	_msg(main, "scene.load", DemoScene.villa(30))
	await _shot(main, out, "05_villa_16x12")
	main.room.assets = AssetCatalog.new()  # no manifest -> placeholder boxes
	_msg(main, "scene.load", DemoScene.expanded(40))
	await _shot(main, out, "06_placeholders_no_manifest")
	_msg(main, "scene.load", DemoScene.villa(41))
	# frame-time sample over 240 frames on this box (software GL; not a device benchmark)
	var t0 := Time.get_ticks_usec()
	for i in 240:
		await process_frame
	print("PREVIEW_FRAME_MS avg=%.2f (240 frames, villa, xvfb llvmpipe)" % ((Time.get_ticks_usec() - t0) / 240000.0))
	quit(0)
