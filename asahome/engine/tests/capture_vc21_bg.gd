## vc21 outdoor surround previews (no-overlap pass): starter + villa + town, day/night, plus one rotated edge view.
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

func _rotated_edge() -> Dictionary:
	# Starter room with the front-corner plant rotated and a second plant on the
	# right-front edge, so the fence-vs-furniture sort can be reviewed at r1/r2.
	var p: Dictionary = DemoScene.starter(85)
	for pl in p["placements"]:
		if str(pl.get("furnitureId", "")) == "plant_potted":
			pl["rotation"] = 2
	p["placements"].append(DemoScene._pl("p-plant-edge", "plant_potted", 4, 5, 1, "FLOOR", "", "starter_main"))
	return p

func _rotated_town() -> Dictionary:
	# Town living with the front-edge plant rotated, plus a second plant on the
	# right-front edge, to review fence z-order at r1/r2.
	var p: Dictionary = DemoScene.town(75)
	for pl in p["placements"]:
		if str(pl.get("furnitureId", "")) == "plant_potted":
			pl["rotation"] = 2
	p["placements"].append(DemoScene._pl("t-plant-edge", "plant_potted", 10, 9, 1, "FLOOR", "", "town_living"))
	return p

func _run() -> void:


	var out := "/tmp/vc21_bg4"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	_msg(main, "host.hello", _hello())
	var jobs := [
		["starter", "DAY", 12, DemoScene.starter(80), ""],
		["starter", "NIGHT", 22, DemoScene.starter(82), ""],
		["villa", "DAY", 12, DemoScene.villa(90), ""],
		["villa", "NIGHT", 22, DemoScene.villa(92), ""],
		["town", "DAY", 12, DemoScene.town(70), ""],
		["town", "NIGHT", 22, DemoScene.town(72), ""],
		["starter", "DAY", 12, _rotated_edge(), "rot"],
		["town", "DAY", 12, _rotated_town(), "rot"],
	]
	for job in jobs:
		var tag: String = job[0]
		var lighting: String = job[1]
		var hour: int = job[2]
		var payload: Dictionary = job[3]
		var suffix: String = job[4]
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
		var name := "vc21_bg4_%s_%s" % [tag, lighting.to_lower()]
		if suffix != "":
			name = "vc21_bg4_%s_%s_%s" % [tag, lighting.to_lower(), suffix]
		await _shot(name, out)
	print("VC21 bg4 done")
	quit(0)
