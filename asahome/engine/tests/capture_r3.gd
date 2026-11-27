## Review round 3 previews on a POCO F5 shape: 2400x1080 landscape with canvas_per_dp forced
## to ~1.65 (what the phone reports), release HUD.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 \
##     --path asahome/engine --script res://tests/capture_r3.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/r3"
const FX = preload("res://tests/p1_fixtures.gd")

func _initialize() -> void:
	_run.call_deferred()

func _frames(n: int) -> void:
	for i in n:
		await process_frame

func _shot(name: String) -> void:
	await RenderingServer.frame_post_draw
	root.get_texture().get_image().save_png(out.path_join(name))
	print("SHOT ", out.path_join(name))

func _life(today: String, extra := {}) -> Dictionary:
	var l := {"date": today, "mood": {}, "guests": {"bird": "2026-11-01", "cat": "2026-11-20"}, "flags": {"camera_hint": true}, "photos": [],
		"care": [{"id": "tea", "name": "Pha trà", "cooldownLeftS": 4300}, {"id": "cook", "name": "Nấu ăn", "cooldownLeftS": 0},
			{"id": "teddy", "name": "Ôm gấu", "cooldownLeftS": 0}, {"id": "read", "name": "Đọc sách", "cooldownLeftS": 0}, {"id": "sit", "name": "Ngồi cùng", "cooldownLeftS": 0}],
		"tasks": [{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true, "action": "none"},
			{"id": "tea", "name": "Pha trà cùng Asa", "reward": 10, "done": false, "action": "care_tea"},
			{"id": "guest", "name": "Vuốt ve vị khách nhỏ", "reward": 15, "done": false, "action": "pet"}],
		"wish": {"id": "w_teddy", "name": "Ôm gấu bông cùng Asa", "action": "care_teddy", "done": false},
		"quest": {"week": "2026-W48", "story": "garden", "name": "Khu vườn sau nhà", "read": 2, "total": 7, "reward": 60, "canRead": false,
			"readToday": 2, "perDay": 2, "weekPaid": true, "finishedToday": "teapot",
			"finished": [{"id": "teapot", "name": "Chiếc ấm trà của bà", "nameEn": "", "date": today,
				"chapters": [{"title": "Lá thư cũ", "text": "Asa tìm thấy một lá thư của bà trong ngăn kéo."},
					{"title": "Chén trà cuối", "text": "Asa rót chén trà cuối, đặt cạnh lá thư của bà và mỉm cười. Ấm trà vẫn ấm như ngày xưa."}]},
				{"id": "letters", "name": "Những lá thư gửi mùa đông", "nameEn": "", "chapters": [{"title": "Phong bì xanh", "text": "Asa gấp lá thư cuối cùng lại."}]}],
			"chapters": [{"title": "Hạt giống nhỏ", "text": "Asa gieo hạt giống đầu tiên vào chậu đất mới."}, {"title": "Mầm xanh", "text": "Sáng nay có một mầm xanh nhú lên."}]},
		"keepsakes": [{"id": "cat_bell", "name": "Chuông nhỏ của bé mèo", "hint": "Bé mèo ghé chơi lần đầu", "date": "2026-11-20"},
			{"id": "tea_tin", "name": "Hộp trà nhài", "hint": "Pha trà cùng Asa 10 lần"}, {"id": "bookmark", "name": "Thẻ đánh dấu sách", "hint": "Đọc sách cùng Asa 10 lần"}],
		"shelf": ["cat_bell"], "goals": [{"id": "g1", "name": "10 lần chăm sóc", "date": "2026-11-20"}, {"id": "g2", "name": "25 ấm trà"}],
		"memory": [], "petCount": {"cat": 2},
		"lures": [{"kind": "cat", "text": "Đặt một tấm thảm và một chỗ ngồi êm", "textEn": "", "visits": 2, "next": 3},
			{"kind": "rabbit", "text": "Đặt từ 3 chậu cây trở lên", "textEn": "", "visits": 0, "next": 3},
			{"kind": "bird", "text": "Bạn chim ghé vườn vào buổi sáng", "textEn": "", "visits": 4, "next": 10}],
		"gifts": [], "away": [], "pages": [], "season": 0, "proposalsLeft": 2, "notifyAllowed": true,
		"returnCards": [{"date": today, "items": [{"id": "d_tea", "text": "pha một ấm trà nhài", "textEn": "", "rain": {"id": "d_rain_window", "text": "ngắm mưa sớm qua cửa sổ", "textEn": ""}},
			{"id": "d_book", "text": "đọc nửa cuốn sách về cây", "textEn": ""}, {"id": "d_rug", "text": "nằm dài trên tấm thảm hồng", "textEn": ""}]}]}
	for k in extra:
		l[k] = extra[k]
	return l

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	RoomHud.preview_release = true
	ScreenLayout.forced_cpd = 1.65   # POCO F5 reports ~1.65 canvas px per dp at 2400x1080
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin", "coins": 180, "soundEnabled": false}})
	main.room_hud._finish_tips()
	var today := HomeClock.date_string()
	var p: Dictionary = DemoScene.starter(971)
	p["clockHour"] = 15
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 3, "y": 4}, "facing": "S"}
	p["life"] = _life(today)
	main.handle_message({"v": 1, "id": "s1", "type": "scene.load", "payload": p})
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	var r2: RoomR2 = main.room_r2
	r2.away_shown = true
	r2.return_shown = true
	r2.proposals_made = 2
	var hud: RoomHud = main.room_hud
	var comp: RoomCompanion = main.room_companion
	main.room_guests.eager = false
	main.room_guests._wait = 9999.0
	if ctl.speech != null:
		ctl.speech.clear()
	await _frames(60)
	comp.close()
	await _frames(2)
	await _shot("r3_home_companion.png")
	# speech bubble zoomed in (tail toward the head, under the status chip)
	ctl.speech.say("Hôm nay bạn ghé sớm ghê, Asa vui lắm.", ctl.asa)
	await _frames(4)
	await _shot("r3_speech_zoomed_in.png")
	ctl.speech.clear()
	hud.set_dock_expanded(false)
	await _frames(4)
	await _shot("r3_dock_collapsed.png")
	hud.set_dock_expanded(true)
	hud.set_more_open(true)
	await _frames(4)
	await _shot("r3_dock_more_panel.png")
	hud.set_more_open(false)
	r2.open_checklist()
	await _frames(6)
	await _shot("r3_checklist.png")
	r2.close_checklist()
	main.open_care_menu(true)
	await _frames(6)
	await _shot("r3_care_grid.png")
	main.care_menu.close()
	# micro moment first (Thôi + progress), CARE after
	r2.begin_micro("tea")
	r2.hold(true)
	for i in 6:
		r2.tick_micro(0.1)
	r2.hold(false)
	await _frames(4)
	await _shot("r3_micro_tea_cancel.png")
	r2.cancel_micro()
	r2.begin_micro("cook")
	r2.micro_hits = 2
	await _frames(4)
	await _shot("r3_micro_cook_progress.png")
	r2.cancel_micro()
	ctl.asa.stop()
	# book modal
	comp.open_card("diary")
	await _frames(6)
	await _shot("r3_book_diary_tabs.png")
	comp.switch_tab("story")
	await _frames(6)
	await _shot("r3_book_story_finale.png")
	comp.switch_tab("collect")
	await _frames(6)
	await _shot("r3_book_collect_reread.png")
	comp.body_scroll.scroll_vertical = 100000
	await _frames(4)
	await _shot("r3_book_collect_lures.png")
	comp.open_reread("teapot")
	await _frames(6)
	await _shot("r3_book_reread_story.png")
	comp.close()
	# return card beside Asa on a rainy day, one button
	main.room_surround.garden.set_weather("rain")
	comp.open_card("return")
	await _frames(8)
	await _shot("r3_return_card_rain.png")
	comp.close()
	main.room_surround.garden.set_weather("clear")
	# settings: blocked + storage note
	main.handle_message({"v": 1, "id": "l1", "type": "life.update", "payload": {"result": {}, "life": _life(today, {"notifyAllowed": false, "storage": "blocked"})}})
	comp.open_card("settings")
	await _frames(6)
	await _shot("r3_settings_open_settings.png")
	comp.close()
	# whole room: bubble beside Asa
	main.camera.enter_overview()
	await _frames(50)
	ctl.speech.say("Bạn xem, chậu cây mới nhú mầm rồi nè.", ctl.asa)
	await _frames(4)
	await _shot("r3_speech_overview_beside.png")
	ctl.speech.clear()
	main.enter_companion_view(true)
	await _frames(10)
	# photo mode: camera glyph, quiet (no speech/toasts), hint steps aside for the toast
	var pm = main.photo_mode
	pm.photo_dir = "user://r3_capture_photos/"
	pm.enter()
	await _frames(50)
	ctl.speech.say("Câu này không hiện trong lúc chụp ảnh", ctl.asa)
	hud.toast("Thông báo này đợi tới khi chụp xong")
	await _frames(4)
	await _shot("r3_photo_mode_glyph.png")
	pm.shoot()
	await _frames(30)
	await _shot("r3_photo_saved_toast.png")
	pm.exit()
	await _frames(20)
	hud._toast_t = 0.01
	hud._tick_toast(0.1)
	hud._toast_queue.clear()
	# edit mode: status pill, quiet
	main.editor.toggle_edit()
	await _frames(10)
	await _shot("r3_edit_mode_pill.png")
	main.editor.toggle_edit()
	await _frames(10)
	for f in DirAccess.get_files_at("user://r3_capture_photos/"):
		DirAccess.remove_absolute(ProjectSettings.globalize_path("user://r3_capture_photos/" + f))
	quit(0)
