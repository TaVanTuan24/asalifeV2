## vc22 presence / tips / shop / edit / greet previews.
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_vc22.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _hello() -> Dictionary:
	return {"protocol": 1, "locale": "vi", "reducedMotion": true, "appDebug": true, "authoritative": "kotlin",
		"coins": 1250, "scheduleSlot": "REST_DAY", "clockHour": 12, "lighting": "DAY", "soundEnabled": true}

func _msg(main, type: String, payload: Dictionary) -> void:
	main.handle_message({"v": 1, "id": "c-%d" % randi(), "type": type, "payload": payload})

func _shot(name: String, out: String) -> void:
	await process_frame
	await process_frame
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join(name + ".png"))
	print("VC22 ", name, ".png")

func _settle(main) -> void:
	var ctl = main.room.asa_layer.get_node_or_null("AsaController")
	if ctl != null:
		ctl.idle_enabled = false
		if ctl.asa != null:
			ctl.asa.speed = 0.0
	for k in 8:
		await process_frame

func _run() -> void:
	var out := "/tmp/vc22"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	DirAccess.remove_absolute("user://asahome_vc22.cfg")
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	_msg(main, "host.hello", _hello())
	var payload: Dictionary = DemoScene.starter(80)
	payload["coins"] = 1250
	payload["clockHour"] = 12
	payload["lighting"] = "DAY"
	payload["scheduleSlot"] = "REST_DAY"
	payload["styles"] = [
		{"id": "wall_dots_pink", "name": "Tường chấm bi hồng", "surface": "WALL", "unlocked": true, "applied": true},
		{"id": "wall_plain_cream", "name": "Tường kem trơn", "surface": "WALL", "unlocked": true, "applied": false},
		{"id": "floor_wood_cream", "name": "Sàn gỗ kem", "surface": "FLOOR", "unlocked": true, "applied": false},
		{"id": "floor_tatami_butter", "name": "Sàn tatami", "surface": "FLOOR", "unlocked": true, "applied": false},
	]
	payload["presence"] = {
		"date": "2026-11-17",
		"gift": {"amount": 20, "claimedToday": true, "justClaimed": true},
		"tasks": [
			{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true, "justCompleted": true},
			{"id": "talk", "name": "Trò chuyện với Asa", "reward": 10, "done": false, "justCompleted": false},
			{"id": "place", "name": "Đặt một món đồ", "reward": 15, "done": false, "justCompleted": false},
		],
		"affection": {"score": 50, "label": "Quen dần"},
		"achievements": [
			{"id": "second_home", "name": "Ngôi nhà thứ hai", "reward": 40, "unlocked": false, "justUnlocked": false},
		],
		"projects": [{"id": "expand_room:starter_main", "name": "Mở rộng phòng", "status": "ACTIVE"}],
		"coinsGranted": 30,
	}
	_msg(main, "scene.load", payload)
	await _settle(main)
	await _shot("vc22_tip_onboarding", out)
	# Dismiss tips so the following shots show the presence HUD clearly.
	while main.room_hud.tip_panel.visible:
		main.room_hud._on_tip_got()
		await process_frame
	await _shot("vc22_hud_comfort_status", out)
	# Speech bubble (tap Asa).
	var ctl = main.room.asa_layer.get_node_or_null("AsaController")
	if ctl != null:
		ctl._on_asa_tapped()
	await process_frame
	await process_frame
	await _shot("vc22_tap_greet", out)
	# Shop, styles, edit.
	main.room_shop.open()
	await process_frame
	await _shot("vc22_shop_open", out)
	main.room_shop.close()
	if not main.room_hud.style_panel.visible:
		main.room_hud._toggle_style_panel()
	await process_frame
	await process_frame
	await _shot("vc22_styles_panel", out)
	if main.room_hud.style_panel.visible:
		main.room_hud._toggle_style_panel()
	_msg(main, "edit.mode", {"enabled": true})
	await process_frame
	await process_frame
	await _shot("vc22_edit_mode", out)
	_msg(main, "edit.mode", {"enabled": false})
	# Night + status.
	payload["clockHour"] = 22
	payload["lighting"] = "NIGHT"
	payload["scheduleSlot"] = "NIGHT"
	if typeof(payload.get("asa", null)) == TYPE_DICTIONARY:
		payload["asa"]["outfit"] = "PAJAMA"
	else:
		payload["asa"] = {"outfit": "PAJAMA"}
	_msg(main, "scene.load", payload)
	_msg(main, "asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "NIGHT", "clockHour": 22, "lighting": "NIGHT"})
	var night_ctl = main.room.asa_layer.get_node_or_null("AsaController")
	if night_ctl != null:
		night_ctl.idle_enabled = false
		night_ctl._user_override_t = 0.0
		if night_ctl.asa != null:
			night_ctl.asa.speed = 20.0
		night_ctl.set_schedule("NIGHT", 22)
	for k in 240:
		await process_frame
		if night_ctl != null and night_ctl.asa != null and night_ctl.asa.sheet_state() == "sleep":
			break
	# Freeze only after she is in bed so a leftover speed=0 cannot stall the walk.
	await _settle(main)
	await _shot("vc22_night_status", out)
	print("VC22 done")
	quit(0)
