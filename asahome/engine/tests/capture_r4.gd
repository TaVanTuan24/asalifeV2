## Review round 4 previews on a POCO F5 shape: 2400x1080 landscape with canvas_per_dp forced
## to ~1.65 (what the phone reports), release HUD.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 \
##     --path asahome/engine --script res://tests/capture_r4.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/r4"
var cpd := 1.65
var tag := ""
var short := false
var overlaps := 0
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

func _check(name: String, c: Control, hud: RoomHud) -> void:
	if c == null or not c.is_visible_in_tree():
		return
	var r := c.get_global_rect()
	var vs: Vector2 = c.get_viewport_rect().size
	if r.position.x < 0 or r.position.y < 0 or r.end.x > vs.x + 0.5 or r.end.y > vs.y + 0.5:
		overlaps += 1
		print("OVERFLOW ", tag, name, " ", r)
	for o in hud.occupied_rects():
		if (o as Rect2).has_area() and r.intersects(o as Rect2):
			overlaps += 1
			print("OVERLAP ", tag, name, " ", r, " vs ", o)

func _s(name: String) -> void:
	await _shot("r4_%s%s.png" % [tag, name])

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
		elif a.begins_with("--cpd="):
			cpd = float(a.substr(6))
		elif a == "--short":
			short = true
	if not is_equal_approx(cpd, 1.65):
		tag = "cpd%d_" % int(round(cpd * 100))
	DirAccess.make_dir_recursive_absolute(out)
	RoomHud.preview_release = true
	ScreenLayout.forced_cpd = cpd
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
	p["life"] = _life(today, {"weather": "clear"})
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
	main.room_surround.garden.set_weather("clear")
	if ctl.speech != null:
		ctl.speech.clear()
	await _frames(60)
	comp.close()
	await _frames(2)
	await _s("home_companion")
	# care sheet: above the dock, right-aligned, tail, title + close, 24 dp icons
	main.open_care_menu(true)
	await _frames(6)
	_check("care_sheet", main.care_menu.panel, hud)
	await _s("care_sheet")
	main.care_menu.close()
	# teddy: hold to hug with a heart meter
	r2.begin_micro("teddy")
	r2.hold(true)
	for i in 8:
		r2.tick_micro(0.1)
	await _frames(4)
	_check("micro_teddy", r2.micro, hud)
	await _s("micro_teddy_hug")
	r2.hold(false)
	r2.cancel_micro()
	# sit: three topics
	r2.begin_micro("sit")
	await _frames(4)
	_check("micro_sit", r2.micro, hud)
	await _s("micro_sit_topics")
	r2.cancel_micro()
	ctl.asa.stop()
	# notebook
	comp.open_card("diary")
	await _frames(6)
	await _s("book_diary")
	comp.switch_tab("collect")
	await _frames(6)
	await _s("book_collect_guests")
	if not short:
		comp.body_scroll.scroll_vertical = 100000
		await _frames(4)
		await _s("book_collect_guests_rows")
		comp.body_scroll.scroll_vertical = 0
		await _frames(2)
		var kb: Control = comp.body.find_child("Keepsake_cat_bell", true, false)
		if kb != null:
			comp.show_keepsake("cat_bell", true, kb.get_global_rect())
			await _frames(4)
			await _s("book_keepsake_popover")
			comp.hide_keepsake()
		comp.switch_tab("story")
		await _frames(6)
		await _s("book_story_finale_card")
		comp.finale_collapsed = true
		comp.switch_tab("story")
		await _frames(6)
		await _s("book_story_finale_collapsed")
		comp.open_reread("teapot")
		await _frames(6)
		await _s("book_reread_ghost_back")
	comp.close()
	if not short:
		# empty notebook: mood check-in first, one line
		var empty := _life(today, {"tasks": [], "keepsakes": [], "shelf": [], "goals": [], "guests": {}, "petCount": {}, "returnCards": [], "memory": [], "mood": {},
			"quest": {"week": "2026-W48", "story": "garden", "name": "Khu vườn sau nhà", "read": 0, "total": 7, "reward": 60, "canRead": true, "readToday": 0, "perDay": 2, "weekPaid": false, "finished": [], "chapters": []}})
		main.handle_message({"v": 1, "id": "l0", "type": "life.update", "payload": {"result": {}, "life": empty}})
		comp.open_card("diary")
		await _frames(6)
		await _s("book_empty_mood_first")
		comp.close()
		main.handle_message({"v": 1, "id": "l1", "type": "life.update", "payload": {"result": {}, "life": _life(today, {"weather": "clear"})}})
		# checklist with a done row label
		r2.open_checklist()
		await _frames(6)
		_check("checklist", r2.checklist if r2.get("checklist") != null else null, hud)
		await _s("checklist_done_label")
		r2.close_checklist()
		# dock collapsed: chevron edge tab
		hud.set_dock_expanded(false)
		await _frames(4)
		await _s("dock_chevron_tab")
		hud.set_dock_expanded(true)
		# storage warning: a one-time toast
		main.handle_message({"v": 1, "id": "l2", "type": "life.update", "payload": {"result": {}, "life": _life(today, {"storage": "blocked", "weather": "clear"})}})
		await _frames(6)
		await _s("storage_toast")
		hud._toast_t = 0.01
		hud._tick_toast(0.1)
		hud._toast_queue.clear()
		# rain: the cat still comes indoors; away traces on the floor
		main.room_surround.garden.set_weather("rain")
		main.room_guests.arrive("cat")
		await _frames(120)
		await _s("rain_cat_indoors")
		main.room_guests.leave()
		main.room_surround.garden.set_weather("clear")
		main.handle_message({"v": 1, "id": "l3", "type": "life.update", "payload": {"result": {}, "life": _life(today, {"weather": "clear", "away": [{"kind": "cat"}, {"kind": "bird"}]})}})
		r2.away_shown = false
		r2.show_away()
		await _frames(8)
		await _s("away_traces_greeting")
		ctl.speech.clear()
		# handshake error card
		main.show_handshake_card()
		await _frames(4)
		await _s("handshake_error_card")
		var hc = main.find_child("HandshakeCard", true, false)
		if hc != null:
			hc.queue_free()
		await _frames(2)
	# shot card: Lưu and Chia sẻ side by side
	var pm = main.photo_mode
	pm.photo_dir = "user://r4_capture_photos/"
	main.enter_companion_view(true)
	await _frames(10)
	pm.enter()
	await _frames(40)
	pm.shoot()
	await _frames(40)
	await _s("shot_card")
	pm.exit()
	await _frames(20)
	hud._toast_t = 0.01
	hud._tick_toast(0.1)
	hud._toast_queue.clear()
	# edit mode: touch(72) buttons, tip off the fence
	main.editor.toggle_edit()
	await _frames(10)
	await _s("edit_mode")
	main.editor.toggle_edit()
	await _frames(10)
	for f in DirAccess.get_files_at("user://r4_capture_photos/"):
		DirAccess.remove_absolute(ProjectSettings.globalize_path("user://r4_capture_photos/" + f))
	print("R4_CAPTURE overlaps=%d cpd=%.2f" % [overlaps, cpd])
	quit(0)
