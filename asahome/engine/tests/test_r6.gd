## Round F: overlay collisions, themed fields + secondary buttons, hit areas / text size, art +
## scale (teddy close-up, saving sign icon, guest toast pan, fixed status pill), juice; GAME: skill
## moments, memory prefs + callbacks, less checklist, stories, guests; seasonal events.
extends RefCounted

var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _audit(t, main, what: String) -> void:
	var probs: Array = UiKit.audit(main)
	t.check(probs.is_empty(), "audit %s: themed, >= 48 dp hit, >= 12 sp (%s)" % [what, str(probs.slice(0, 6))])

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


func _boot(t):
	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": true, "authoritative": "kotlin", "coins": 100,
		"nowEpochMs": 1795665600000.0, "utcOffsetMinutes": 420})
	main.room_hud._finish_tips()
	var p: Dictionary = DemoScene.starter(930)
	p["clockHour"] = 14
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	p["life"] = _life(HomeClock.date_string())
	_push("scene.load", p)
	await t.process_frame
	await t.process_frame
	return main

func run(t) -> void:
	var main = await _boot(t)
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	var hud: RoomHud = main.room_hud
	var sp: AsaSpeech = ctl.speech
	await t.process_frame

	# ------------------------------------------------ 1. overlay collisions
	sp.say("Hôm nay mình pha trà hoa cúc nha, bạn có muốn uống cùng không?", ctl.asa)
	await t.process_frame
	var br := sp.bubble_rect()
	t.check(br.has_area(), "bubble: shows")
	t.check(hud.occupied_rects().has(br), "occupied: the speech bubble is in occupied_rects")
	var subj: Rect2 = main.focus_rects()[0]
	t.check(not br.intersects(subj.grow(-2.0)), "bubble: never covers the speaker (%s vs %s)" % [str(br), str(subj)])
	var clash := false
	for h in hud.occupied_rects(false):
		if (h as Rect2).has_area() and br.intersects(h):
			clash = true
	t.check(not clash, "bubble: clear of every HUD rect")
	t.check(sp.tail_points_at_speaker(), "bubble: the tail points at the speaker (%s)" % sp.tail_edge())
	ctl.emote.pop("heart")
	ctl.emote.tick(0.01)
	t.check(ctl.emote.badge_rect().has_area() and hud.occupied_rects().has(ctl.emote.badge_rect()), "occupied: the emote badge is in occupied_rects")
	main.room_companion.open_card("diary")
	await t.process_frame
	t.check(not sp.is_showing() and main.bubbles_hidden(), "bubble: hidden while a modal (book) is up")
	sp.say("Một câu khi sổ đang mở", ctl.asa)
	await t.process_frame
	t.check(not sp.is_showing(), "bubble: does not come back under a modal")
	_audit(t, main, "book (diary)")
	main.room_companion.close()
	await t.process_frame

	# ------------------------------------------------ 2-4. audit every runtime control (style, 48 dp, 12 sp)
	var comp: RoomCompanion = main.room_companion
	var r2: RoomR2 = main.room_r2
	r2.proposals_made = 2
	main.queue_free()
	await t.process_frame
	for cpd in [1.0, 1.65, 1.83]:
		ScreenLayout.forced_cpd = cpd
		main = await _boot(t)
		comp = main.room_companion
		r2 = main.room_r2
		r2.proposals_made = 2
		await t.process_frame
		var tag := " @%.2f" % cpd
		_audit(t, main, "home" + tag)
		for m in ["diary", "album", "collect", "wish", "sets"]:
			comp.open_card(m)
			await t.process_frame
			await t.process_frame
			_audit(t, main, "book %s%s" % [m, tag])
			comp.close()
		main.open_care_menu(true)
		await t.process_frame
		_audit(t, main, "care menu" + tag)
		main.care_menu.close()
		r2.open_checklist()
		await t.process_frame
		_audit(t, main, "checklist" + tag)
		r2.close_checklist()
		r2.begin_micro("sit")
		await t.process_frame
		_audit(t, main, "micro sit" + tag)
		r2.cancel_micro()
		main.room_shop.open()
		await t.process_frame
		_audit(t, main, "shop" + tag)
		main.room_shop.close()
		await t.process_frame
		main.queue_free()
		await t.process_frame
	ScreenLayout.forced_cpd = 0.0
	main = await _boot(t)
	main.queue_free()
	await t.process_frame
