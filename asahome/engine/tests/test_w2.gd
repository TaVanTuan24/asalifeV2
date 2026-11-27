## Wave 2 (home review t282): care menu, ~200 context lines, guests inside, Kotlin-owned life
## (story, collection, tasks, mood / guests / flags / photo index mirrored over the bridge).
extends RefCounted

var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _sent_actions(main) -> Array:
	var out: Array = []
	for s in main.client.sent:
		var d = JSON.parse_string(s)
		if typeof(d) == TYPE_DICTIONARY and str(d.get("type", "")) == "event.ui":
			out.append(d["payload"])
	return out

func _life(cool := 0, can_read := true) -> Dictionary:
	var ks: Array = []
	for i in 16:
		var k := {"id": "k%d" % i, "name": "Kỷ niệm %d" % i, "nameEn": "Keepsake %d" % i, "hint": "Gợi ý", "hintEn": "Hint"}
		if i < 3:
			k["date"] = "2026-11-26"
		ks.append(k)
	var goals: Array = []
	for i in 15:
		goals.append({"id": "g%d" % i, "name": "Mục tiêu %d" % i, "nameEn": "Goal %d" % i})
	return {"date": "2026-11-26", "mood": {"2026-11-20": "ok"}, "guests": {"bird": "2026-11-01"}, "flags": {"camera_hint": true}, "photos": [],
		"care": [{"id": "tea", "name": "Pha trà", "cooldownLeftS": cool}, {"id": "cook", "name": "Nấu ăn", "cooldownLeftS": 0},
			{"id": "teddy", "name": "Ôm gấu", "cooldownLeftS": 0}, {"id": "read", "name": "Đọc sách", "cooldownLeftS": 0}, {"id": "sit", "name": "Ngồi cùng", "cooldownLeftS": 0}],
		"tasks": [{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true}, {"id": "tea", "name": "Pha trà cùng Asa", "reward": 10, "done": false}, {"id": "photo", "name": "Chụp một tấm ảnh", "reward": 15, "done": false}],
		"quest": {"week": "2026-W48", "story": "teapot", "name": "Chiếc ấm trà của bà", "read": 1, "total": 7, "reward": 60, "canRead": can_read,
			"chapters": [{"title": "Lá thư cũ", "text": "Asa tìm thấy một lá thư."}]},
		"keepsakes": ks, "shelf": ["k0", "k1"], "goals": goals,
		"memory": [{"month": "2026-11", "visits": 3, "care": 5, "photos": 1, "guests": 2, "stories": 0, "opened": false}]}

func run(t) -> void:
	# ------------------------------------------------ lines
	t.check(AsaLinesCtx.count() >= 195, "lines: about 200 new context lines (%d)" % AsaLinesCtx.count())
	var ids := {}
	var dash := false
	for k in AsaLinesCtx.POOLS:
		for row in AsaLinesCtx.POOLS[k]:
			ids[str(row[0])] = true
			if "—" in str(row[1]) or "–" in str(row[1]):
				dash = true
	t.check(ids.size() == AsaLinesCtx.count(), "lines: every id is unique")
	t.check(not dash, "lines: no dashes in the Vietnamese copy")
	var vp := AsaLinesCtx.voice_priority()
	t.check(vp.size() >= 55 and vp.size() <= 65, "lines: ~60 most frequent lines listed for Ami voice (%d)" % vp.size())
	var rng := RandomNumberGenerator.new()
	rng.seed = 3
	var pools := {}
	for i in 200:
		pools[AsaLinesCtx.context_pool(9, 6, "PAJAMA", true, rng)] = true
	t.check(pools.has("w_rain") and pools.has("o_pajama") and pools.has("d_6") and pools.has("h_morning"), "lines: hour, weekday, outfit and weather all show up (%s)" % str(pools.keys()))

	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	main.room_guests.seen_path = "user://test_w2_guests.json"
	DirAccess.remove_absolute(ProjectSettings.globalize_path(main.room_guests.seen_path))
	main.room_guests.reload_seen()
	main.room_companion.mood_path = "user://test_w2_mood.json"
	var f := FileAccess.open(main.room_companion.mood_path, FileAccess.WRITE)
	f.store_string(JSON.stringify({"2026-11-24": "happy", "_asked": "2026-11-26"}))
	f.close()
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": true, "authoritative": "kotlin", "coins": 100,
		"nowEpochMs": 1795665600000.0, "utcOffsetMinutes": 420})   # 2026-11-26 07:00 Bangkok
	main.room_hud._finish_tips()
	var p: Dictionary = DemoScene.starter(910)
	p["clockHour"] = 14
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	p["life"] = _life()
	_push("scene.load", p)
	await t.process_frame
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	var life: HomeLife = main.home_life

	# ------------------------------------------------ life mirror + migration
	t.check(life.from_host and life.quest().get("story", "") == "teapot", "life: Kotlin snapshot arrives with scene.load")
	var acts := _sent_actions(main)
	var mood_push := acts.filter(func(a): return a["action"] == "LOCAL_SET" and a["section"] == "mood" and a["key"] == "2026-11-24")
	t.check(mood_push.size() == 1, "life: a mood only on the device is pushed to Kotlin once (%d)" % mood_push.size())
	t.check(main.room_companion._moods().get("2026-11-20", "") == "ok", "life: Kotlin's mood fills the local cache")
	t.check(main.room_guests.has_seen("bird"), "life: Kotlin's guests fill the local cache")
	t.check(main.room_hud.flag("camera_hint"), "life: HUD flags come from Kotlin")
	main.room_hud.set_flag("w2_flag", true)
	t.check(_sent_actions(main).any(func(a): return a["action"] == "LOCAL_SET" and a["section"] == "flags" and a["key"] == "w2_flag"), "life: a new HUD flag goes to Kotlin")

	# ------------------------------------------------ care menu
	var menu: RoomCareMenu = main.care_menu
	t.check(main.open_care_menu() and menu.is_open(), "care: tapping Asa can open the care menu")
	t.check(menu.buttons.size() == 5, "care: tea, cook, teddy, read, sit together (%s)" % str(menu.buttons.keys()))
	var tall := true
	for b in menu.buttons.values():
		tall = tall and b.custom_minimum_size.y >= 48.0
	t.check(tall, "care: buttons are at least 48 dp tall")
	t.check("Lát nữa" in menu.buttons["tea"].text or "Chưa pha được" in menu.buttons["tea"].text or life.cooldown_left("tea") == 0.0, "care: cooldown / missing shown on the button")
	var n0 := _sent_actions(main).size()
	var done0 := ctl.care_done
	menu.choose("sit")
	t.check(not menu.is_open(), "care: a choice closes the menu")
	# review r4: sit plays its talk moment first (3 topics), CARE goes out when it ends
	if main.room_r2.micro_active():
		main.room_r2.pick_topic(0)
		for i in 15:
			main.room_r2.tick_micro(0.1)
	var care_sent: Array = _sent_actions(main).slice(n0).filter(func(a): return a["action"] == "CARE")
	t.check(care_sent.size() == 1 and care_sent[0]["kind"] == "sit", "care: Kotlin decides (CARE sit sent)")
	_push("life.update", {"result": {"accepted": true, "care": "sit", "justTasks": [], "justKeepsakes": [], "justGoals": [], "coins": 0}, "life": _life()})
	await t.process_frame
	t.check(ctl.care_done == done0 + 1, "care: accepted -> Asa sits with you (approved pose)")
	# cooldown: no CARE sent, kind line
	_push("life.update", {"result": {"accepted": true}, "life": _life(5400)})
	await t.process_frame
	n0 = _sent_actions(main).size()
	main.open_care_menu()
	t.check(not "⏳" in menu.buttons["tea"].text and "khoảng" in menu.buttons["tea"].text and menu.buttons["tea"].get_node("Icon").dim, "review r3: cooldown shows a dimmed icon and a rounded time (%s)" % menu.buttons["tea"].text)
	t.check(RoomCareMenu.fmt_left(5400) == "khoảng 2 tiếng nữa" and RoomCareMenu.fmt_left(3500) == "khoảng 1 tiếng nữa" and RoomCareMenu.fmt_left(14 * 60) == "khoảng 15 phút nữa" and RoomCareMenu.fmt_left(30) == "sắp xong rồi", "review r2: friendly rounded times")
	t.check(menu.row.get_children().all(func(l): return l.get_child_count() == menu.grid_cols) and menu.row.get_child_count() * menu.grid_cols == menu.buttons.size() + 1, "round H UX 6: care menu is an even grid with Khen Asa (no empty cell)")
	var dim_c: Color = menu.buttons["tea"].get_theme_color("font_color")
	t.check(dim_c.a >= 0.75, "review r2: a waiting choice stays readable (alpha %.2f)" % dim_c.a)
	var sug0 := menu.suggested.size()
	menu.choose("tea")
	t.check(_sent_actions(main).slice(n0).filter(func(a): return a["action"] == "CARE").is_empty(), "care: cooldown never asks Kotlin (no penalty)")
	t.check(menu.suggested.size() == sug0 + 1 or ctl.last_line_id.begins_with("c_wait"), "review r2: on a cooldown Asa offers one she can do now (%s)" % str(menu.suggested))
	# keepsake result -> toast + line
	_push("life.update", {"result": {"accepted": true, "justKeepsakes": ["k3"], "justTasks": [], "justGoals": []}, "life": _life()})
	await t.process_frame
	t.check(ctl.last_line_id.begins_with("c_keep"), "care: a new keepsake gets a line (%s)" % ctl.last_line_id)

	# ------------------------------------------------ story + collection pages
	var comp: RoomCompanion = main.room_companion
	comp.open_card("diary")
	comp.switch_tab("story")
	await t.process_frame
	t.check(comp.is_tab_selected("story"), "story: tab selected")
	var read_btn: Button = comp.body.find_child("StoryRead", true, false)
	t.check(read_btn != null, "story: next chapter button when Kotlin allows it")
	n0 = _sent_actions(main).size()
	if read_btn != null:
		read_btn.pressed.emit()
	t.check(_sent_actions(main).slice(n0).any(func(a): return a["action"] == "STORY_READ"), "story: reading asks Kotlin (STORY_READ)")
	t.check(comp.body.find_child("Task_photo", true, false) != null, "story: today's 3 rotating tasks are listed")
	_push("life.update", {"result": {"accepted": true}, "life": _life(0, false)})
	await t.process_frame
	t.check(comp.body.find_child("StoryLocked", true, false) != null, "story: locked hint when no chapter is open")
	comp.switch_tab("collect")
	await t.process_frame
	var shelf: Node = comp.body.find_child("Shelf", true, false)
	t.check(shelf != null and shelf.get_child_count() == 6, "collect: keepsake shelf with 6 slots")
	var grid: Node = comp.body.find_child("Keepsakes", true, false)
	t.check(grid != null and grid.get_child_count() == 16, "collect: 16 keepsakes in the book")
	var gc: Label = comp.body.find_child("GoalCount", true, false)
	t.check(gc != null and "0/15" in gc.text, "collect: 15 bond goals (%s)" % (gc.text if gc else ""))
	var mo: Button = comp.body.find_child("MemoryOpen", true, false)
	n0 = _sent_actions(main).size()
	if mo != null:
		mo.pressed.emit()
	t.check(_sent_actions(main).slice(n0).any(func(a): return a["action"] == "MEMORY_OPEN" and a["month"] == "2026-11"), "collect: monthly memory book opens through Kotlin")
	comp.close()

	# ------------------------------------------------ guests inside
	var g: RoomGuests = main.room_guests
	g.seen.erase("cat")
	g._ready()
	t.check(absf(g._wait - RoomGuests.FIRST_CAT_S) < 0.01, "guests: first cat visit is guaranteed at ~15 s")
	t.check(RoomGuests.SCALE >= 2.0, "guests: drawn bigger inside")
	g.phase = "idle"
	g.step(RoomGuests.FIRST_CAT_S + 0.1)
	t.check(g.kind == "cat", "guests: the cat comes even in the starter room")
	var gr: Vector2 = Iso.local_to_grid(g._to)
	t.check(gr.x >= 0 and gr.y >= 0 and gr.x <= main.room.size.x and gr.y <= main.room.size.y, "guests: walks inside the room (%s)" % gr)
	t.check(g.on_rug, "guests: the cat lies on the rug")
	n0 = _sent_actions(main).size()
	var react0: int = main.guest_reactions
	g.step(RoomGuests.WALK_TIME + 0.05)
	t.check(main.guest_reactions == react0 + 1, "guests: Asa reacts when it settles")
	t.check(_sent_actions(main).slice(n0).any(func(a): return a["action"] == "LOCAL_SET" and a["section"] == "guests" and a["key"] == "cat"), "guests: the visit is mirrored to Kotlin")
	g.leave()

	# ------------------------------------------------ water task
	n0 = _sent_actions(main).size()
	life.event("water")
	t.check(_sent_actions(main).slice(n0).any(func(a): return a["action"] == "LIFE_EVENT" and a["event"] == "water"), "tasks: watering counts through LIFE_EVENT")

	DirAccess.remove_absolute(ProjectSettings.globalize_path(g.seen_path))
	DirAccess.remove_absolute(ProjectSettings.globalize_path(comp.mood_path))
	HomeClock.reset()
	main.queue_free()
	await t.process_frame
