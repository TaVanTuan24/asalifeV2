## Phase 2 previews (no new Asa art): bigger 20:9 fit, ...
##   xvfb-run -a -s "-screen 0 1600x720x24" godot --rendering-driver opengl3 --resolution 1600x720 \
##     --path asahome/engine --script res://tests/capture_p2.gd -- --out=/abs/dir --prefix=p2 [--only=fit]
extends SceneTree

var out := "/workspace/asahome-int-preview"
var prefix := "p2"
var only := ""
var fx = preload("res://tests/p1_fixtures.gd")

func _initialize() -> void:
	_run.call_deferred()

func _msg(main, type: String, payload: Dictionary) -> void:
	main.handle_message({"v": 1, "id": "c-%d" % randi(), "type": type, "payload": payload})

func _shot(name: String, frames := 2) -> void:
	for i in frames:
		await process_frame
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join("%s_%s.png" % [prefix, name]))
	print("P2SHOT ", name, " ", img.get_size())

func _wait(sec: float) -> void:
	for i in int(sec * 30.0):
		await process_frame

func _load(main, hour: int, lighting: String, slot: String, presence: Dictionary, minutes := 0) -> void:
	var p: Dictionary = DemoScene.starter(300 + hour)
	p["coins"] = 1250
	p["clockHour"] = hour
	p["lighting"] = lighting
	p["scheduleSlot"] = slot
	if minutes > 0:
		p["scheduleMinutesLeft"] = minutes
	p["presence"] = presence
	_msg(main, "scene.load", p)
	await process_frame

func _want(n: String) -> bool:
	return only == "" or only.split(",").has(n)

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
		elif a.begins_with("--prefix="):
			prefix = a.substr(9)
		elif a.begins_with("--only="):
			only = a.substr(7)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	_msg(main, "host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin",
		"coins": 1250, "clockHour": 10, "lighting": "DAY", "soundEnabled": false})
	main.room_hud._finish_tips()
	await _load(main, 10, "DAY", "WORK", fx.presence(), 65)
	await _wait(3.0)
	if _want("fit"):
		await _shot("fit_20x9")
		print("P2FIT zoom=", main.camera.zoom.x, " fit=", main.camera.fit_zoom, " view=", main.camera.view_size())
	await _extra(main)
	quit(0)

func _extra(_main) -> void:
	pass
