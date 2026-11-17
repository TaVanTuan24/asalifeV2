## vc21 outdoor surround previews (polish): starter + villa + town, day/dusk/night.
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_vc21_bg.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _hello(lighting := "DAY", hour := 12, reduced := true) -> Dictionary:
	return {"protocol": 1, "locale": "vi", "reducedMotion": reduced, "appDebug": true, "authoritative": "kotlin",
		"coins": 1250, "scheduleSlot": "", "clockHour": hour, "lighting": lighting}

func _msg(main, type: String, payload: Dictionary) -> void:
	main.handle_message({"v": 1, "id": "c-%d" % randi(), "type": type, "payload": payload})

func _shot(name: String, out: String) -> void:
	await process_frame
	await process_frame
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join(name + ".png"))
	print("BG ", name, ".png")

func _run() -> void:
	var out := "/tmp/vc21_bg2"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	_msg(main, "host.hello", _hello())
	var jobs := [
		["starter", "DAY", 12, DemoScene.starter(80)],
		["starter", "DUSK", 18, DemoScene.starter(81)],
		["starter", "NIGHT", 22, DemoScene.starter(82)],
		["villa", "DAY", 12, DemoScene.villa(90)],
		["villa", "DUSK", 18, DemoScene.villa(91)],
		["villa", "NIGHT", 22, DemoScene.villa(92)],
		["town", "DAY", 12, DemoScene.town(70)],
		["town", "DUSK", 18, DemoScene.town(71)],
		["town", "NIGHT", 22, DemoScene.town(72)],
	]
	for job in jobs:
		var tag: String = job[0]
		var lighting: String = job[1]
		var hour: int = job[2]
		var payload: Dictionary = job[3]
		payload["coins"] = 1250
		payload["clockHour"] = hour
		payload["lighting"] = lighting
		payload["scheduleSlot"] = ""
		_msg(main, "scene.load", payload)
		await process_frame
		_msg(main, "asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "", "clockHour": hour, "lighting": lighting})
		# Let Asa settle; stop any routine teleport from walking out of frame.
		var ctl = main.room.asa_layer.get_node_or_null("AsaController")
		if ctl != null:
			ctl.idle_enabled = false
			if ctl.asa != null:
				ctl.asa.speed = 0.0
		for k in 8:
			await process_frame
		await _shot("vc21_bg2_%s_%s" % [tag, lighting.to_lower()], out)
	print("VC21 bg done")
	quit(0)
