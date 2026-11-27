## Review round 4: UX (type scale, contrast, collisions, notebook cards, guest rows, keepsake popover,
## care sheet, edit touch sizes, shot card, done label, storage toast), GAME (weather from Kotlin,
## rain + reduced motion guests, one hour rule, guest data + sheets, nap spots, traces, souvenirs,
## season lines, care moments) and TECH (handshake retry, op ids, poison messages, texture LRU).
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

func _last(main, action: String) -> Dictionary:
	var a := _sent_actions(main).filter(func(x): return str(x.get("action", "")) == action)
	return a[-1] if not a.is_empty() else {}

func _count_type(main, type: String) -> int:
	var n := 0
	for x in main.client.sent:
		var d = JSON.parse_string(x)
		if typeof(d) == TYPE_DICTIONARY and str(d.get("type", "")) == type:
			n += 1
	return n

func _count(main, action: String) -> int:
	return _sent_actions(main).filter(func(x): return str(x.get("action", "")) == action).size()

const CH := [{"title": "Chương 1", "text": "Mở đầu."}, {"title": "Chương 7", "text": "Asa gấp lá thư cuối cùng lại."}]

func _life(extra := {}) -> Dictionary:
	var l := {"date": HomeClock.date_string(), "flags": {"camera_hint": true}, "photos": [], "mood": {}, "guests": {"bird": "2026-11-01"},
		"care": [{"id": "tea", "name": "Pha trà", "cooldownLeftS": 0}, {"id": "cook", "name": "Nấu ăn", "cooldownLeftS": 0},
			{"id": "teddy", "name": "Ôm gấu", "cooldownLeftS": 0}, {"id": "read", "name": "Đọc sách", "cooldownLeftS": 0}, {"id": "sit", "name": "Ngồi cùng", "cooldownLeftS": 0}],
		"tasks": [{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true, "action": "none"},
			{"id": "guest", "name": "Vuốt ve khách nhỏ", "reward": 10, "done": false, "action": "pet"},
			{"id": "story", "name": "Đọc một chương truyện", "reward": 15, "done": false, "action": "story"}],
		"wish": {"id": "w_hug", "name": "Ôm gấu bông cùng Asa", "action": "care_teddy", "done": false},
		"quest": {"week": "2026-W48", "story": "garden", "name": "Khu vườn nhỏ", "read": 2, "total": 7, "reward": 60, "canRead": false,
			"readToday": 3, "perDay": 3, "weekPaid": true, "finishedToday": "letters",
			"finished": [{"id": "letters", "name": "Những lá thư", "nameEn": "Letters", "chapters": CH}],
			"chapters": [{"title": "Hạt giống", "text": "Asa gieo hạt."}]},
		"keepsakes": [], "shelf": [], "goals": [], "memory": [],
		"petCount": {"cat": 2}, "lures": [{"kind": "cat", "text": "Đặt một tấm thảm và một chỗ ngồi êm", "textEn": "A rug and a cushion", "visits": 2, "next": 3}],
		"gifts": [], "away": [], "pages": [], "season": 0, "proposalsLeft": 2, "notifyAllowed": false, "storage": "blocked",
		"returnCards": [{"date": HomeClock.date_string(), "items": [{"id": "d_tea", "text": "pha một ấm trà nóng", "textEn": "made tea",
			"rain": {"id": "d_rain_window", "text": "ngắm mưa sớm qua cửa sổ", "textEn": "watched the rain"}}]}]}
	for k in extra:
		l[k] = extra[k]
	return l

func run(t) -> void:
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
	p["life"] = _life({"storage": "ok"})
	_push("scene.load", p)
	await t.process_frame
	await t.process_frame
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	var hud: RoomHud = main.room_hud
	var r2: RoomR2 = main.room_r2
	var comp: RoomCompanion = main.room_companion
	var g: RoomGuests = main.room_guests

	# ------------------------------------------------ UX 3: type scale + contrast
	t.check(ScreenLayout.TITLE_SP == 20 and ScreenLayout.SECTION_SP == 17 and ScreenLayout.BODY_SP == 14, "type scale: title 20, section 17, body 14 sp")
	t.check(ScreenLayout.type_sp(28) == 20 and ScreenLayout.type_sp(19) == 17 and ScreenLayout.type_sp(16) == 14 and ScreenLayout.type_sp(12) == 12, "type scale: design sizes map to the 4 steps")
	var lum := func(c: Color) -> float:
		var f := func(v: float) -> float: return v / 12.92 if v <= 0.03928 else pow((v + 0.055) / 1.055, 2.4)
		return 0.2126 * f.call(c.r) + 0.7152 * f.call(c.g) + 0.0722 * f.call(c.b)
	var contrast := func(a: Color, b: Color) -> float:
		var la: float = lum.call(a)
		var lb: float = lum.call(b)
		return (maxf(la, lb) + 0.05) / (minf(la, lb) + 0.05)
	var paper := Color(1, 0.98, 0.95)
	t.check(contrast.call(RoomCompanion.MUTED, paper) >= 4.5, "contrast: muted text >= 4.5:1 (%.2f)" % contrast.call(RoomCompanion.MUTED, paper))
	t.check(contrast.call(RoomHud.REWARD_GOLD, paper) >= 4.5, "contrast: reward gold >= 4.5:1 (%.2f)" % contrast.call(RoomHud.REWARD_GOLD, paper))
	var ed_src := FileAccess.get_file_as_string("res://editor/editor_hud.gd")
	t.check(not "font(28)" in ed_src and FurnitureEditorHud.edit_h() >= ScreenLayout.touch(72.0) - 0.01, "edit mode: no font(28), buttons touch(72)")

	# ------------------------------------------------ UX 1: collisions
	var occ: Array = hud.occupied_rects()
	t.check(occ.size() >= 3, "occupied_rects: status chip, tasks chip, dock (+ Sắp xếp) (%d)" % occ.size())
	var vs: Vector2 = main.layout.view
	var want := (occ[0] as Rect2).position
	var placed := RoomHud.place_clear(want, Vector2(200, 120), occ, vs)
	var hit := false
	for o in occ:
		if Rect2(placed, Vector2(200, 120)).intersects((o as Rect2).grow(4.0)):
			hit = true
	t.check(not hit, "place_clear: a panel asked to sit on the status chip moves clear of every HUD rect")
	r2.start_care("tea", {"accepted": true, "care": "tea", "moment": "normal"})
	await t.process_frame
	r2._place_micro()
	var mr := Rect2(r2.micro.position, r2.micro.size)
	var mhit := false
	for o in hud.occupied_rects():
		if mr.intersects((o as Rect2).grow(-1.0)):
			mhit = true
	t.check(not mhit, "micro-moment never covers the status / tasks chip, dock or Sắp xếp")
	r2.cancel_micro()
	t.check(hud.btn_collapse.custom_minimum_size.x >= hud.touch_min - 0.01 and hud.btn_collapse.get_parent() == hud.root, "chevron: an edge tab at touch_min")

	# ------------------------------------------------ UX 5: care sheet
	main.open_care_menu()
	await t.process_frame
	var menu: RoomCareMenu = main.care_menu
	menu._place()
	var ct: Label = menu.panel.find_child("CareTitle", true, false)
	t.check(ct != null and ct.text == "Chăm sóc Asa" and menu.panel.find_child("CareClose", true, false) != null, "care sheet: title 'Chăm sóc Asa' and a close control")
	t.check(menu.icon_px() == ScreenLayout.dp(24.0), "care sheet: 24 dp icons")
	var dr: Rect2 = hud.dock_rect()
	t.check(menu.panel.position.y + menu.panel.size.y <= dr.position.y + 1.0, "care sheet: anchored above the dock")
	menu.close()

	# ------------------------------------------------ UX 2 + 4: notebook
	comp.open_card("diary")
	await t.process_frame
	t.check(comp.body.find_child("DiaryEmptyIcon", true, false) == null or not comp.body.find_child("DiaryEmptyIcon", true, false).visible, "notebook: no empty icon when today has content")
	comp.switch_tab("story")
	await t.process_frame
	var fc = comp.body.find_child("FinaleCard", true, false)
	var sc = comp.body.find_child("StoryCard", true, false)
	t.check(fc != null and sc != null and fc.get_index() < sc.get_index(), "notebook: 'Vừa đọc xong' card above the current story card")
	var ft: Button = comp.body.find_child("FinaleTitle", true, false)
	ft.pressed.emit()
	await t.process_frame
	t.check(comp.body.find_child("FinaleText", true, false) == null and comp.finale_collapsed, "notebook: the finale card collapses")
	comp.finale_collapsed = false
	t.check(comp.body.find_child("TasksCard", true, false) != null, "notebook: today's tasks in their own card")
	comp.switch_tab("collect")
	await t.process_frame
	var lure = comp.body.find_child("Lure_cat", true, false)
	var head: Label = lure.get_node("Head") if lure != null else null
	t.check(head != null and head.text == "Bé mèo · đã ghé 2/3 lần · lần 3 có quà", "guest row: '%s'" % (head.text if head else ""))
	var pb: ProgressBar = lure.get_node("Progress")
	t.check(pb.value == 2.0 and pb.max_value == 3.0, "guest row: progress bar 2/3")
	_push("life.update", {"result": {"accepted": true}, "life": _life({"storage": "ok", "keepsakes": [{"id": "cat_bell", "name": "Chuông nhỏ", "hint": "Bé mèo ghé lần đầu", "date": "2026-11-20"}, {"id": "tea_tin", "name": "Hộp trà", "hint": "Pha trà 10 lần"}],
		"souvenirs": [{"id": "sv_cat_yarn", "kind": "cat", "date": "2026-11-26", "name": "Cuộn len tí hon", "nameEn": "A tiny ball of yarn"}]})})
	await t.process_frame
	comp.switch_tab("collect")
	await t.process_frame
	var kb: Button = comp.body.find_child("Keepsake_cat_bell", true, false)
	t.check(kb != null and kb.tooltip_text == "", "keepsake: a Button, no id tooltip")
	kb.pressed.emit()
	await t.process_frame
	t.check(comp.keepsake_pop != null and comp.keepsake_pop.find_child("Name", true, false).text == "Chuông nhỏ", "keepsake: tap opens a detail popover")
	comp.hide_keepsake()
	t.check(comp.body.find_child("Souvenir_sv_cat_yarn", true, false) != null, "Sưu tập: guest souvenirs listed")
	var rb = comp.body.find_child("Reread_letters", true, false)
	if rb != null:
		rb.pressed.emit()
		await t.process_frame
		var back: Button = comp.body.find_child("RereadBack", true, false)
		t.check(back != null and back.flat and back.size_flags_horizontal == Control.SIZE_SHRINK_BEGIN and back.custom_minimum_size.y < ScreenLayout.touch(60.0), "reread: small ghost back button at the top left")
	comp.close()

	# ------------------------------------------------ UX smaller: done label, storage toast
	r2.open_checklist()
	await t.process_frame
	var vrow = r2.list_box.find_child("Task_visit", true, false)
	t.check(vrow != null and vrow.find_child("DoneLabel", true, false) != null, "checklist: done rows show '✓ Đã xong' (label)")
	r2.close_checklist()
	var warned := [0]
	main.home_life.storage_warned = false
	main.home_life.storage_warning.connect(func(): warned[0] += 1)
	main.home_life.apply(_life({"storage": "blocked"}))
	main.home_life.apply(_life({"storage": "blocked"}))
	t.check(warned[0] == 1, "storage warning: once as a toast")

	# ------------------------------------------------ GAME 1: weather, rain, reduced motion
	t.check(RoomGuests.fnv1a("2026-11-27") == 4279824600 and RoomGuests.fnv1a("2026-11-30") == 1487828, "weather: same FNV-1a as Kotlin")
	t.check(RoomGuests.weather_for("2026-11-27") == "rain" and RoomGuests.weather_for("2026-11-28") == "clear", "weather: same rain days as Kotlin")
	main.home_life.apply(_life({"weather": "rain", "storage": "ok"}))
	t.check(g.weather == "rain" and main.room_surround.garden.weather == "rain", "weather: Kotlin's life.weather drives guests and the garden")
	t.check(g.weather_ok("cat") and not g.weather_ok("rabbit") and not g.weather_ok("bird"), "rain: the kitty comes in, bunny and bird stay out")
	main.home_life.apply(_life({"weather": "clear", "storage": "ok"}))
	t.check(not g.raining_today(), "weather: clear from Kotlin")
	g.reduced_motion = true
	g.phase = "idle"
	g.arrive("cat")
	g.step(0.01)
	t.check(g.phase == "stay" and g.visible, "reduced motion: the guest is shown at its spot (no walk)")
	var a0 := g._anim
	g.step(1.0)
	t.check(g._anim == a0, "reduced motion: no animation")
	g.leave()
	g.step(0.01)
	t.check(g.phase == "idle", "reduced motion: leaves at once")
	g.reduced_motion = false

	# ------------------------------------------------ GAME 2: one hour rule
	for l in ["DAWN", "DAY", "DUSK", "NIGHT", "NIGHT_SLEEP"]:
		main.room_ambient.set_lighting(l)
		t.check(g.time_ok("rabbit") == (l in ["DAWN", "DAY"]), "bunny hours: %s -> %s" % [l, str(g.time_ok("rabbit"))])
	main.room_ambient.set_lighting("DAY")

	# ------------------------------------------------ GAME 4: guests from data + sheets
	t.check(g.rules.has("puppy") and g.rules.has("hamster") and g.rules.has("squirrel"), "guests: new species come from data")
	# round F: the squirrel ships too (p8 v9); a rule without a sheet still stays hidden
	g.rules["fox_test"] = {"needs": [], "hours": ["DAY"], "rainOk": true, "sprite": false}
	t.check(not "fox_test" in g.lure_kinds() and "squirrel" in g.lure_kinds(), "guests: a species without a sheet stays hidden; the squirrel is in")
	g.rules.erase("fox_test")
	var info := RoomGuests.parse_strip("guest_puppy_walk_E_8f_144.webp")
	t.check(info.get("kind") == "puppy" and info.get("anim") == "walk" and info.get("dir") == "E" and int(info.get("frames")) == 8, "sheets: strip names parse")
	t.check(RoomGuests.parse_strip("guest_dragon_walk_E_8f_144.webp").is_empty() and RoomGuests.parse_strip("guest_cat_walk_E_8f_96.webp").is_empty(), "sheets: unknown kinds / cell sizes are ignored")
	# round E: the approved P8 strips (cat, rabbit, bird) ship; puppy / hamster / squirrel stay code-drawn (hidden)
	# round F (t286u): puppy (v6) + hamster (v8) ship too; the squirrel falls back
	t.check(g.sheets.has("cat") and g.sheets.has("rabbit") and g.sheets.has("bird") and g.sheets.has("puppy") and g.sheets.has("hamster") and g.sheets.has("squirrel"), "sheets: all six approved guest strips load (squirrel p8 v9)")
	var scratch := "user://r4_sheets/guest_sheets.json"
	DirAccess.make_dir_recursive_absolute(ProjectSettings.globalize_path("user://r4_sheets"))
	var img := Image.create(144 * 2, 144, false, Image.FORMAT_RGBA8)
	img.fill(Color(0.6, 0.4, 0.3))
	img.save_png(ProjectSettings.globalize_path("user://r4_sheets/guest_puppy_walk_E_2f_144.png"))
	var f := FileAccess.open(scratch, FileAccess.WRITE)
	f.store_string(JSON.stringify({"cell": 144, "strips": ["guest_puppy_walk_E_2f_144.png", "guest_cat_idle_S_6f_144.png"]}))
	f.close()
	g.sheets_path = scratch
	g.load_sheets()
	t.check(g.sheets.has("puppy") and not g.sheets.has("cat"), "sheets: a listed strip loads, a missing one falls back (%s)" % str(g.sheets.keys()))
	g.set_rules({"puppy": {"needs": [{"prefixes": ["rug_doormat"], "min": 1}], "hours": ["DAY"], "rainOk": true, "sprite": true}, "cat": GUEST_CAT})
	t.check("puppy" in g.lure_kinds(), "guests: with its sheet and Kotlin's sprite flag the puppy can come")
	g.sheets = {}
	g.rules = RoomGuests.GUEST_DEFS.duplicate(true)
	g.sheets_path = RoomGuests.SHEETS_PATH

	# nap spot + rug stay
	g.phase = "idle"
	var spots := {}
	for i in 8:
		g.visits["cat"] = i
		g._nap_seed = RoomGuests.fnv1a("%s|%d" % [HomeClock.date_string(), i])
		g.inside_tile("cat")
		spots[g.nap_on] = true
	t.check(spots.size() >= 2, "cat: the nap spot varies with the furniture (%s)" % str(spots.keys()))
	t.check(RoomGuests.RUG_STAY["rug_round_pink"] > RoomGuests.RUG_STAY["rug_rect_mint"], "rug: the round rug keeps the cat longer")

	# ------------------------------------------------ GAME 3: care
	r2.start_care("teddy", {"accepted": true, "care": "teddy", "moment": "normal"})
	t.check(r2.micro_active() and r2.micro_kind == "teddy", "teddy: hold-to-hug moment")
	r2.hold(true)
	for i in 35:
		r2.tick_micro(0.1)
	r2.hold(false)   # round G: the hug ends when you let go (on the heartbeat = hoàn hảo)
	r2.tick_micro(0.1)
	t.check(not r2.micro_active() and r2.outcomes[-1] == ["teddy", "normal"], "teddy: the heart meter fills, then the outcome")
	var nl := r2.normal_lines.size()
	r2._finish_outcome("tea", {"moment": "normal"})
	r2._finish_outcome("tea", {"moment": "normal"})
	t.check(r2.normal_lines.size() == nl + 2 and r2.normal_lines[-1] != r2.normal_lines[-2], "care: a normal outcome always says a short line, no repeat")
	r2.start_care("sit", {"accepted": true, "care": "sit", "moment": "normal"})
	t.check(r2.micro_box.find_child("Topic_0", true, false) != null and r2.micro_box.find_child("Topic_2", true, false) != null, "sit: three talk topics")
	r2.pick_topic(0)
	t.check(r2.talks[-1] == "hobby", "sit: the hobby topic answers from the hobby pool")
	for i in 15:
		r2.tick_micro(0.1)
	# proposals / cooldown checked BEFORE the moment
	main.home_life.apply(_life({"storage": "ok", "proposalsLeft": 0, "care": [{"id": "tea", "name": "Pha trà", "cooldownLeftS": 600}]}))
	var c0 := r2.cancels
	menu.choose("tea", true)
	t.check(not r2.micro_active(), "care: no proposals left + cooldown -> no moment starts")
	# a rejected answer after a moment says care_wait
	main.home_life.apply(_life({"storage": "ok"}))
	menu.choose("tea")
	t.check(r2.micro_active(), "care: tea moment starts")
	r2.finish_micro()
	var w0 := r2.care_waits
	_push("life.update", {"result": {"accepted": false, "care": "tea", "reason": "io"}, "life": _life({"storage": "ok"})})
	await t.process_frame
	t.check(r2.care_waits == w0 + 1, "care: an io rejection after a moment says care_wait, not silence")

	# ------------------------------------------------ GAME 5: traces, souvenirs, season lines
	t.check(r2.away_text(["cat"]).ends_with("Nhìn trên sàn kìa."), "away: the greeting points at the traces")
	main.room_traces.add_paws(Vector2i(0, 0), Vector2i(2, 2), "cat")
	main.room_traces.add_feather(Vector2i(1, 0))
	var node: Node2D = null
	for k in main.room_traces.traces:
		if str(k) == "feather:away":
			node = main.room_traces.traces[k]["node"]
	var at: Vector2 = node.get_global_transform_with_canvas() * (node.get_meta("pts")[0] as Vector2)
	t.check(main.room_traces.away_trace_at(at) == "bird", "trace: the feather is tappable")
	t.check(r2.tap_trace("bird") and not main.room_traces.has_trace("feather"), "trace: a tap says whose it is and clears it")
	main.home_life.apply(_life({"storage": "ok", "souvenirs": [{"id": "sv_cat_yarn", "kind": "cat", "date": "2026-11-26", "name": "Cuộn len tí hon"}],
		"seasonPools": [{"id": "sp_tea", "lines": ["Asa pha sẵn trà rồi, ngồi xuống đi nè."], "linesEn": ["The tea is ready, come sit."]}]}))
	t.check(r2.on_souvenir({"souvenir": "sv_cat_yarn"}), "souvenir: a special visit shows its souvenir")
	t.check(ctl.season_line() == "Asa pha sẵn trà rồi, ngồi xuống đi nè.", "season: an unlocked pool is really used")

	# ------------------------------------------------ TECH 1: handshake retry
	t.check(main.handshake_done, "handshake: scene.load ends the engine.ready retries")
	main.handshake_done = false
	var hello_was: bool = main.hello_received
	main.hello_received = false     # round E: resends only before host.hello
	main._handshake_t = 0.0
	main._ready_wait = main.READY_RETRY_S
	var r0: int = main.ready_sent
	main.tick_handshake(3.1)
	t.check(main.ready_sent == r0 + 1, "handshake: engine.ready again after 3 s")
	main.tick_handshake(4.6)
	t.check(main.ready_sent == r0 + 2, "handshake: then with backoff (4.5 s)")
	main.hello_received = hello_was
	for i in 14:
		main.tick_handshake(1.0)
	t.check(main.handshake_card != null and main.handshake_card.visible, "handshake: an error card with retry after ~20 s")
	var rs0 := _count_type(main, "request.resync")
	(main.handshake_card.find_child("Retry", true, false) as Button).pressed.emit()
	t.check(not main.handshake_card.visible and _count_type(main, "request.resync") == rs0 + 1, "handshake: 'Thử lại' asks again (hello came, so a resync)")
	main.handle_message({"type": "engine.error", "id": "x", "payload": {"code": "host_ready_failed"}})
	t.check(main.handshake_card.visible, "handshake: the host's engine.error shows the card at once")
	_push("scene.load", p)
	await t.process_frame
	t.check(main.handshake_done and not main.handshake_card.visible, "handshake: scene.load hides the card")

	# ------------------------------------------------ TECH 2: op ids
	var hl = main.home_life
	hl.pending_ops.clear()
	hl.set_shelf(["cat_bell"])
	hl.open_memory("2026-10")
	hl.event("water")
	hl.set_invites(false)
	hl.set_local("photos", "ph1", "2026-11-27|window")
	hl.set_local("flags", "x", "true")
	for act in ["SHELF_SET", "MEMORY_OPEN", "LIFE_EVENT", "INVITES_SET"]:
		t.check(str(_last(main, act).get("op", "")) != "", "op id: %s carries an op" % act)
	var locals := _sent_actions(main).filter(func(x): return str(x.get("action", "")) == "LOCAL_SET")
	t.check(str(locals[-2].get("op", "")) != "" and not locals[-1].has("op"), "op id: photo-index LOCAL_SET has an op, a flag does not")
	t.check(hl.pending_ops.size() == 5, "op id: all five wait for their answer (%d)" % hl.pending_ops.size())
	hl.pending_ops.clear()

	# ------------------------------------------------ TECH 3: oversized messages
	var d0: int = main.client.dropped_large
	var n0: int = main.client.sent.size()
	main.client.send(BridgeProtocol.make("event.perf", {"pad": "x".repeat(BridgeClient.MAX_SEND_CHARS + 10)}))
	t.check(main.client.dropped_large == d0 + 1 and main.client.sent.size() == n0, "outbox: a message over 200 K chars is dropped and counted")

	# ------------------------------------------------ TECH 4: texture LRU + perf
	var sp: AsaSpriteSet = ctl.asa.sprites
	t.check(AsaSpriteSet.MAX_LOADED == 12, "LRU: always-on cap of 12 strips")
	sp.max_loaded = 3
	var pins_was: Dictionary = sp._pinned.duplicate()
	sp._pinned.clear()      # round E pins idle + walk; this checks the plain count cap
	var cur := AsaSpriteSet.outfit_key(str(ctl.asa.outfit))
	for k in (sp.outfits.get(cur, {}) as Dictionary).keys():
		sp.ensure(sp.outfits[cur][k])
	t.check(sp.loaded_count() <= 3 and sp.lru_drops > 0, "LRU: loading many strips keeps at most the cap (%d loaded, %d dropped)" % [sp.loaded_count(), sp.lru_drops])
	sp.max_loaded = AsaSpriteSet.MAX_LOADED
	sp._pinned = pins_was
	var perf: Dictionary = main.perf_snapshot()
	t.check(perf.has("texMemMb") and perf.has("strips"), "perf: event.perf logs texture memory and loaded strips")

	# ------------------------------------------------ previews follow-ups: pill height, checklist band
	var ehud = main.editor.hud
	ehud.status.text = "Nhấn giữ một món đồ để nhấc lên, hoặc chọn đồ trong kho"
	ehud._place_status()
	var fh: float = ehud.status.get_theme_font("font").get_height(ehud.status.get_theme_font_size("font_size"))
	t.check(ehud.status.size.y < fh * 2.5, "edit tip pill: one line tall, never stretched down the screen (%.0f px)" % ehud.status.size.y)
	main.room_r2.open_checklist()
	var clr: Rect2 = main.room_r2.checklist.get_global_rect()
	var clash := false
	for o in main.room_hud.occupied_rects(false):
		if (o as Rect2).has_area() and clr.intersects(o as Rect2):
			clash = true
	t.check(not clash, "checklist: centred in the free band, clear of the chips, dock and chevron")
	main.room_r2.close_checklist()

	# ------------------------------------------------ TECH 5: photo PNG off the main thread, index trim
	var pm: RoomPhotoMode = main.photo_mode
	DirAccess.make_dir_recursive_absolute(pm.photo_dir)
	var shot_img := Image.create(64, 32, false, Image.FORMAT_RGBA8)
	shot_img.fill(Color(0.9, 0.6, 0.4))
	var png_path: String = pm.photo_dir + "asahome_r4_async.png"
	var saved: bool = await pm.save_png_async(shot_img, png_path)
	t.check(saved and FileAccess.file_exists(png_path) and not pm.encoding, "photo: the PNG is encoded on the WorkerThreadPool and lands on disk")
	var back_img := Image.load_from_file(ProjectSettings.globalize_path(png_path))
	t.check(back_img != null and back_img.get_width() == 64, "photo: the async PNG reads back")
	DirAccess.remove_absolute(ProjectSettings.globalize_path(png_path))
	for pi in RoomPhotoMode.KEEP + 2:
		var pf := FileAccess.open(pm.photo_dir + "asahome_r4_%03d.png" % pi, FileAccess.WRITE)
		pf.store_string("x")
		pf.close()
	t.check(pm.prune() == 2, "photo: prune says how many files it removed")
	pm.sync_index()
	var keep := _last(main, "LOCAL_SET")
	var kept := str(keep.get("value", "")).split(",")
	t.check(str(keep.get("section", "")) == "photos_keep" and kept.size() == RoomPhotoMode.KEEP and not kept.has("asahome_r4_000.png") and kept.has("asahome_r4_%03d.png" % (RoomPhotoMode.KEEP + 1)),
		"photo index: Kotlin is told exactly which files are still on disk")
	for pf2 in pm.photos():
		DirAccess.remove_absolute(ProjectSettings.globalize_path(pm.photo_dir + pf2))
	var inv0 := _count(main, "INVITES_SET")
	hl.set_invites(true)
	t.check(_count(main, "INVITES_SET") == inv0 + 1, "invites: the engine sends INVITES_SET; the activity asks for the permission (no second prompt from the engine)")
	hl.pending_ops.clear()

	main.queue_free()
	await t.process_frame

const GUEST_CAT := {"needs": [{"prefixes": ["rug_"], "min": 1, "exclude": ["rug_doormat"]}], "hours": ["DAWN", "DAY", "DUSK", "NIGHT"], "rainOk": true, "sprite": true}
