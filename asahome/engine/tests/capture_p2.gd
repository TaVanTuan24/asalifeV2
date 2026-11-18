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

func _asa_screen(main) -> Vector2:
	var a = main.room.asa_layer.get_node("AsaController").asa
	return a.get_global_transform_with_canvas() * Vector2(0, -60)

func _extra(main) -> void:
	if _want("tea"):
		await _tea(main)

func _tea(main) -> void:
	var ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	main.room_companion.close()
	main.room_companion._queue.clear()
	ctl.asa.place_at(Vector2i(0, 5), "E")
	await _wait(0.5)
	var props: Array = ctl.tea_props()
	ctl.go_have_tea(str(props[0].placement_id) if not props.is_empty() else "")
	for i in 400:
		await process_frame
		if ctl.asa.sheet_state() == "tea":
			break
	await _wait(0.55)
	await _shot("tea_room")
	# the four facings side by side (crops around Asa, 2x)
	var sheet := Image.create(4 * 300, 320, false, Image.FORMAT_RGBA8)
	sheet.fill(Color(1, 0.97, 0.93))
	var i := 0
	for f in ["E", "S", "W", "N"]:
		ctl.asa.clear_oneshot()
		ctl.asa.place_at(Vector2i(2, 4), f)
		await _wait(0.2)
		ctl.asa.play_oneshot("tea", 0.3)
		await _wait(0.6)
		await process_frame
		var img: Image = root.get_texture().get_image()
		var c := _asa_screen(main)
		var crop := img.get_region(Rect2i(int(c.x) - 75, int(c.y) - 90, 150, 160))
		crop.resize(300, 320, Image.INTERPOLATE_NEAREST)
		sheet.blit_rect(crop, Rect2i(0, 0, 300, 320), Vector2i(i * 300, 0))
		i += 1
	sheet.save_png(out.path_join("%s_tea_facings.png" % prefix))
	print("P2SHOT tea_facings")
