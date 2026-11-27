## Review round 2 previews on a POCO F5 shape: 2400x1080 landscape with canvas_per_dp forced
## to ~1.65 (what the phone reports), release HUD.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 \
##     --path asahome/engine --script res://tests/capture_r2.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/r2"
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
		"quest": {"week": "2026-W48", "story": "teapot", "name": "Chiếc ấm trà của bà", "read": 1, "total": 7, "reward": 60, "canRead": true,
			"chapters": [{"title": "Lá thư cũ", "text": "Asa tìm thấy một lá thư của bà trong ngăn kéo."}]},
		"keepsakes": [{"id": "cat_bell", "name": "Chuông nhỏ của bé mèo", "hint": "Bé mèo ghé chơi lần đầu", "date": "2026-11-20"},
			{"id": "tea_tin", "name": "Hộp trà nhài", "hint": "Pha trà cùng Asa 10 lần"}, {"id": "bookmark", "name": "Thẻ đánh dấu sách", "hint": "Đọc sách cùng Asa 10 lần"}],
		"shelf": ["cat_bell"], "goals": [{"id": "g1", "name": "10 lần chăm sóc", "date": "2026-11-20"}, {"id": "g2", "name": "25 ấm trà"}],
		"memory": [], "petCount": {"cat": 2},
		"lures": [{"kind": "cat", "text": "Đặt một tấm thảm và một chỗ ngồi êm", "textEn": "", "visits": 2, "next": 3},
			{"kind": "rabbit", "text": "Đặt từ 3 chậu cây trở lên", "textEn": "", "visits": 0, "next": 3},
			{"kind": "bird", "text": "Bạn chim ghé vườn vào buổi sáng", "textEn": "", "visits": 4, "next": 10}],
		"gifts": [], "away": [], "returnCards": [], "pages": [], "season": 0, "proposalsLeft": 2, "notifyAllowed": true}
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
	if ctl.speech != null:
		ctl.speech.clear()
	await _frames(60)
	await _shot("r2_home_companion.png")
	hud.set_dock_expanded(false)
	await _frames(4)
	await _shot("r2_home_dock_collapsed.png")
	hud.set_dock_expanded(true)
	# checklist
	r2.open_checklist()
	await _frames(6)
	await _shot("r2_checklist.png")
	r2.close_checklist()
	# care grid (tea waiting, rounded time)
	main.open_care_menu(true)
	await _frames(6)
	await _shot("r2_care_grid.png")
	main.care_menu.close()
	# micro moments
	r2.start_care("tea", {"accepted": true, "care": "tea", "moment": "special", "line": "Trà hôm nay thơm lạ ghê, chắc tại có bạn."})
	r2.hold(true)
	for i in 9:
		r2.tick_micro(0.1)
	r2.hold(false)
	await _frames(4)
	await _shot("r2_micro_tea.png")
	r2.micro_t = 9.0
	r2.tick_micro(0.01)
	await _frames(6)
	await _shot("r2_special_moment.png")
	ctl.speech.clear()
	hud._toast_t = 0.01
	hud._tick_toast(0.1)
	r2.start_care("cook", {"accepted": true, "care": "cook", "moment": "normal"})
	r2.micro_hits = 2
	r2._beat_t = 0.05
	await _frames(4)
	await _shot("r2_micro_cook.png")
	r2.finish_micro()
	r2.start_care("read", {"accepted": true, "care": "read", "moment": "normal"})
	await _frames(4)
	await _shot("r2_micro_read.png")
	r2.finish_micro()
	ctl.speech.clear()
	# proposal bubble
	r2.proposals_made = 0
	r2.propose("tea")
	await _frames(4)
	await _shot("r2_proposal.png")
	r2.decline_proposal()
	r2.proposals_made = 2
	# toast pill
	ctl.speech.clear()
	hud._toast_t = 0.01
	hud._tick_toast(0.1)
	hud.toast("Xong việc nhỏ: Pha trà cùng Asa +10 xu", 6.0)
	await _frames(4)
	await _shot("r2_toast_pill.png")
	hud._toast_t = 0.01
	hud._tick_toast(0.1)
	# settings switches
	comp.open_card("settings")
	await _frames(6)
	await _shot("r2_settings_switches.png")
	comp.close()
	main.handle_message({"v": 1, "id": "l1", "type": "life.update", "payload": {"result": {}, "life": _life(today, {"notifyAllowed": false})}})
	comp.open_card("settings")
	await _frames(6)
	await _shot("r2_settings_blocked.png")
	comp.close()
	# journal empty + filled
	var pres := FX.presence(false, false, false, today)
	pres["diary"] = []
	comp.apply_presence(pres)
	comp.open_card("diary")
	await _frames(6)
	await _shot("r2_journal_empty.png")
	comp.close()
	main.handle_message({"v": 1, "id": "l2", "type": "life.update", "payload": {"result": {}, "life": _life(today, {"mood": {today: "happy"},
		"pages": [{"id": "p_rain", "title": "Ngày mưa", "text": "Hôm nay mưa, Asa kể bạn nghe về cơn mưa đầu tiên ở nhà mới.", "date": today}],
		"returnCards": [{"date": today, "items": [{"id": "r1", "text": "Tưới cây lúc sáng sớm", "textEn": ""}, {"id": "r2", "text": "Đọc nửa cuốn sách về cây", "textEn": ""}, {"id": "r3", "text": "Ngồi bên cửa sổ ngắm mưa", "textEn": ""}]}]})}})
	comp.apply_presence(FX.presence(false, false, false, today))
	comp.open_card("diary")
	await _frames(6)
	await _shot("r2_journal_filled.png")
	comp.close()
	comp.open_card("return")
	await _frames(6)
	await _shot("r2_return_card.png")
	comp.close()
	comp.open_card("collect")
	await _frames(6)
	var sc = comp.body.get_parent() if comp.body.get_parent() is ScrollContainer else null
	await _shot("r2_collect_book.png")
	if sc != null:
		sc.scroll_vertical = 100000
		await _frames(4)
		await _shot("r2_collect_lures.png")
	comp.close()
	# guest gift on the rug + away paws
	main.handle_message({"v": 1, "id": "l3", "type": "life.update", "payload": {"result": {}, "life": _life(today, {"gifts": [{"kind": "cat", "milestone": 3, "coins": 20}], "away": [{"kind": "cat", "date": today}]})}})
	await _frames(4)
	ctl.speech.clear()
	r2.away_shown = false
	r2.show_away()
	main.camera.enter_overview()
	await _frames(50)
	await _shot("r2_overview_gift_paws.png")
	main.enter_companion_view(true)
	await _frames(10)
	ctl.speech.clear()
	# photo mode
	var pm = main.photo_mode
	pm.photo_dir = "user://r2_capture_photos/"
	pm.enter()
	await _frames(50)
	await _shot("r2_photo_mode.png")
	pm.shoot()
	await _frames(30)
	main.handle_message({"v": 1, "id": "pr", "type": "photo.result", "payload": {"action": "PHOTO_SAVE", "ok": true, "reason": ""}})
	await _frames(6)
	await _shot("r2_photo_saved.png")
	pm.exit()
	await _frames(20)
	# arrange chip vs editing
	main.editor.toggle_edit()
	await _frames(10)
	await _shot("r2_edit_mode.png")
	main.editor.toggle_edit()
	await _frames(10)
	for f in DirAccess.get_files_at("user://r2_capture_photos/"):
		DirAccess.remove_absolute(ProjectSettings.globalize_path("user://r2_capture_photos/" + f))
	quit(0)
