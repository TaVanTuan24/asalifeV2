## Wave 2 previews: care menu above Asa, a care moment (sit together), the cat inside on the rug,
## weekly story page, collection book (placeholder keepsake icons behind ART_PLACEHOLDER).
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_w2.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/w2"

func _initialize() -> void:
	_run.call_deferred()

func _frames(n: int) -> void:
	for i in n:
		await process_frame

func _shot(name: String) -> void:
	await RenderingServer.frame_post_draw
	root.get_texture().get_image().save_png(out.path_join(name))
	print("SHOT ", out.path_join(name))

func _life(read := 3, can_read := true) -> Dictionary:
	var names := [["cat_bell", "Chuông nhỏ của bé mèo", "Bé mèo ghé chơi lần đầu"], ["bird_feather", "Lông chim xanh", "Bạn chim ghé vườn lần đầu"], ["tea_tin", "Hộp trà nhài", "Pha trà cùng Asa 10 lần"],
		["wood_spoon", "Muỗng gỗ", "Nấu ăn cùng Asa 5 lần"], ["teddy_ribbon", "Nơ của gấu bông", "Ôm gấu cùng Asa 10 lần"], ["bookmark", "Thẻ đánh dấu sách", "Đọc sách cùng Asa 10 lần"],
		["cushion", "Gối tựa nhỏ", "Ngồi cùng Asa 10 lần"], ["photo_frame", "Khung ảnh gỗ", "Chụp 10 tấm ảnh"], ["sprout", "Mầm cây nhỏ", "Tưới cây cùng Asa 7 ngày"],
		["rabbit_clover", "Cỏ ba lá của bé thỏ", "Bé thỏ ghé chơi lần đầu"], ["rain_drop", "Giọt mưa thủy tinh", "Ở bên Asa một ngày mưa"], ["night_star", "Ngôi sao đêm", "Ngồi cùng Asa buổi tối"],
		["quest_teapot", "Ấm trà bạc hà", "Đọc hết truyện \"Chiếc ấm trà của bà\""], ["quest_musicbox", "Hộp nhạc gỗ", "Đọc hết truyện \"Hộp nhạc mùa mưa\""], ["star_jar", "Hũ sao giấy", "Đạt cấp thân thiết 7"], ["memory_book", "Sổ kỷ niệm", "Mở sổ kỷ niệm tháng đầu tiên"]]
	var ks: Array = []
	for i in names.size():
		var k := {"id": names[i][0], "name": names[i][1], "hint": names[i][2]}
		if i < 3:
			k["date"] = "2026-11-26"
		ks.append(k)
	var goals: Array = []
	for g in ["10 lần chăm sóc", "50 lần chăm sóc", "100 lần chăm sóc", "25 ấm trà", "15 bữa ăn", "25 lần đọc sách", "25 lần ngồi cùng", "25 tấm ảnh", "Gặp đủ 3 vị khách", "8 món kỷ niệm", "Đủ bộ kỷ niệm", "Đọc hết một truyện tuần", "Đọc hết 4 truyện tuần", "Ghé nhà 30 ngày", "3 tháng kỷ niệm"]:
		goals.append({"id": g, "name": g})
	goals[0]["date"] = "2026-11-26"
	var chapters := [{"title": "Lá thư cũ", "text": "Asa tìm thấy một lá thư của bà trong ngăn kéo. Bà kể về một chiếc ấm trà màu bạc hà."},
		{"title": "Hương trà", "text": "Mỗi lần pha trà, Asa lại nhớ mùi trà nhài trong bếp nhà bà."},
		{"title": "Mảnh giấy nhỏ", "text": "Trong cuốn sách cũ có một mảnh giấy: \"Ấm trà ở nơi có nắng sớm\"."}]
	return {"date": "2026-11-26", "mood": {}, "guests": {}, "flags": {"camera_hint": true}, "photos": [],
		"care": [{"id": "tea", "name": "Pha trà", "cooldownLeftS": 4300}, {"id": "cook", "name": "Nấu ăn", "cooldownLeftS": 0},
			{"id": "teddy", "name": "Ôm gấu", "cooldownLeftS": 0}, {"id": "read", "name": "Đọc sách", "cooldownLeftS": 0}, {"id": "sit", "name": "Ngồi cùng", "cooldownLeftS": 0}],
		"tasks": [{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true}, {"id": "tea", "name": "Pha trà cùng Asa", "reward": 10, "done": true}, {"id": "photo", "name": "Chụp một tấm ảnh", "reward": 15, "done": false}],
		"quest": {"week": "2026-W48", "story": "teapot", "name": "Chiếc ấm trà của bà", "read": read, "total": 7, "reward": 60, "canRead": can_read, "chapters": chapters.slice(0, read)},
		"keepsakes": ks, "shelf": ["cat_bell", "bird_feather", "tea_tin"], "goals": goals,
		"memory": [{"month": "2026-11", "visits": 6, "care": 14, "photos": 3, "guests": 4, "stories": 0, "opened": false}]}

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	RoomHud.preview_release = true   # previews show the release HUD (no debug buttons, no FPS)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.room_guests.seen_path = "user://w2_capture_guests.json"
	DirAccess.remove_absolute(ProjectSettings.globalize_path(main.room_guests.seen_path))
	main.room_guests.reload_seen()
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin", "coins": 180, "soundEnabled": false}})
	main.room_hud._finish_tips()
	var p: Dictionary = DemoScene.starter(961)
	p["clockHour"] = 15
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 3, "y": 4}, "facing": "S"}
	p["life"] = _life()
	main.handle_message({"v": 1, "id": "s1", "type": "scene.load", "payload": p})
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	if ctl.speech != null:
		ctl.speech.clear()
	await _frames(20)
	main.room_hud.set_dock_expanded(false)
	main.open_care_menu()
	await _frames(6)
	await _shot("w2_care_menu.png")
	main.care_menu.close()
	ctl.do_care("sit")
	await _frames(240)
	await _shot("w2_care_sit_together.png")
	ctl.asa.stop()
	await _frames(10)
	var g = main.room_guests
	g.phase = "idle"
	g._wait = 0.01
	g.step(0.05)
	g.step(RoomGuests.WALK_TIME + 0.05)
	await _frames(30)
	await _shot("w2_cat_inside_on_rug.png")
	g.leave()
	g.step(RoomGuests.WALK_TIME + 0.05)
	main.room_companion.open_card("diary")
	main.room_companion.switch_tab("story")
	await _frames(10)
	await _shot("w2_weekly_story.png")
	main.room_companion.switch_tab("collect")
	await _frames(10)
	await _shot("w2_collection_book.png")
	main.room_companion.close()
	DirAccess.remove_absolute(ProjectSettings.globalize_path(main.room_guests.seen_path))
	quit(0)
