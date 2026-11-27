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
	await _game(t, main)
	main.queue_free()
	await t.process_frame
	_tech(t)

func _sent(kind: String) -> Array:
	var out: Array = []
	for m in tr.received:
		var d = JSON.parse_string(m)
		if typeof(d) == TYPE_DICTIONARY and str(d.get("type", "")) == "event.ui" and str(d["payload"].get("action", "")) == kind:
			out.append(d["payload"])
	return out

func _game(t, main) -> void:
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	var hud: RoomHud = main.room_hud
	var r2: RoomR2 = main.room_r2
	var g: RoomGuests = main.room_guests
	var rf: RoomRoundF = main.room_round_f
	var sp: AsaSpeech = ctl.speech
	await t.process_frame

	# ------------------------------------------------ GAME 1: skill in the micro-moments
	r2.begin_micro("tea")
	r2.micro_progress = r2.tea_line
	t.check(r2.tea_result() == "line" and r2.micro_quality() == "perfect", "tea: stopping at the line is perfect")
	r2.micro_progress = 1.0
	t.check(r2.tea_result() == "over" and r2.micro_quality() != "perfect", "tea: a full cup is over the line, not perfect")
	r2.micro_progress = 0.4
	t.check(r2.tea_result() == "under", "tea: under the line")
	r2.micro_progress = 1.12
	r2.tea_stopped = true
	var over0 := r2.tea_overfills
	r2.finish_micro()
	t.check(r2.tea_overfills == over0 + 1 and ctl.last_line_id.begins_with("f_over"), "tea: overfilling gets a funny line (%s)" % ctl.last_line_id)
	await t.process_frame
	r2.begin_micro("cook")
	t.check(RoomR2.BEAT_WINDOW >= 0.10 and RoomR2.BEAT_WINDOW <= 0.12, "stir: the beat window is +-0.10..0.12 s (round G)")
	r2._beat_t = RoomR2.TOUCH_LATENCY_S
	r2.stir_tap()
	r2.stir_tap()
	t.check(r2.micro_hits == 1, "stir: one hit per beat (round H: a second tap on the same beat does nothing)")
	r2._beat_t = RoomR2.BEAT_S + RoomR2.TOUCH_LATENCY_S
	r2.stir_tap()
	t.check(r2.micro_hits == 2, "stir: taps on the beat count")
	r2._beat_t = RoomR2.BEAT_S * 0.5
	t.check(not r2.stir_tap() and r2.micro_hits == 1, "stir: a miss drops one (round G, was a reset)")
	r2.cancel_micro()
	r2.begin_micro("read")
	r2.pick_book(1)
	t.check(r2.last_book == 1, "read: the book is remembered (Kotlin keeps prefs read_book)")
	r2.cancel_micro()
	r2.begin_micro("tea")
	await t.process_frame
	r2.tick_micro(0.016)
	sp.say("Một câu thật dài để thử xem cái thước rót trà có bị che không nha bạn", ctl.asa)
	await t.process_frame
	if r2.gauge != null and r2.gauge.is_visible_in_tree():
		t.check(not r2.gauge.get_global_rect().intersects(sp.bubble_rect()), "gauge: beside Asa / the prop, outside the bubble")
	r2.cancel_micro()
	var ps := r2.perfect_shows
	r2.show_perfect()
	t.check(r2.perfect_shows == ps + 1, "perfect: a visible extra pose / emote")
	var z0: float = main.camera.target_zoom
	r2.hug_camera(true)
	var want: float = minf(z0 * RoomR2.HUG_ZOOM, main.camera.max_zoom())
	t.check(absf(main.camera.target_zoom - want) < 0.01 and (want > z0 + 0.01 or z0 >= main.camera.max_zoom() - 0.01), "hug: the camera moves closer (teddy close-up) %.2f -> %.2f" % [z0, main.camera.target_zoom])
	r2.hug_camera(false)
	t.check(absf(main.camera.target_zoom - z0) < 0.01, "hug: the camera eases back")
	var hr := r2.hug_reveals
	r2.hug_complete()
	t.check(r2.hug_reveals == hr + 1 and r2.reveal_t >= 0.0, "hug: a reveal when the ring completes")

	# ------------------------------------------------ UX 5-6: sign icon, pill, coins, pointer, settle
	r2.place_saving_sign()
	var sr := r2.saving_sign_rect()
	var band_hit := false
	for b in r2.hud_band():
		if sr.has_area() and (b as Rect2).intersects(sr):
			band_hit = true
	t.check(not band_hit, "saving sign: an icon kept out of the HUD band")
	t.check(hud.status_text_w(2000.0) <= ScreenLayout.w(230) + 0.5 and hud.status_text_w(300.0) >= 80.0, "status pill: a fixed width (truncated)")
	hud.set_coins(100)
	hud.coin_shown = 100.0
	hud.set_coins(160)
	t.check(hud.coin_shown < 160.0, "coins: tick up, not a jump")
	for i in 60:
		hud._tick_coins(0.05)
	t.check(int(round(hud.coin_shown)) == 160 and hud.coin_ticks > 0, "coins: reach the new value")
	hud.point_at(func(): return Vector2(-80, 300))
	t.check(hud.pointer != null and hud.pointer.visible and hud.pointer_offscreen, "toast: an edge arrow when the guest is off view")

	# ------------------------------------------------ GAME 3: less checklist
	g._wait = 999.0
	r2.route("pet")
	t.check(g._wait == 999.0 and g.phase == "idle", "Làm ngay: no summon() any more")
	var n0 := _sent("LIFE_EVENT").size()
	var how: String = r2.notice()
	t.check(how == "note" and r2.notes_read >= 1 and _sent("LIFE_EVENT").size() == n0 + 1, "notice: Asa's note completes the task")
	t.check(str(_sent("LIFE_EVENT").back().get("event", "")) == "notice", "notice: LIFE_EVENT notice")
	main.care_menu.close()
	ctl._on_asa_tapped()
	await t.process_frame
	t.check(not main.care_menu.is_open(), "tap: a reaction and a line, no care menu")
	ctl.long_press_asa()
	await t.process_frame
	t.check(main.care_menu.is_open(), "long-press: opens the care menu")
	main.care_menu.close()
	ctl._on_asa_tapped()   # the long-press release is swallowed
	await t.process_frame

	# ------------------------------------------------ GAME 2: greeting order (callback > event > season)
	main.home_life.life["callback"] = {"id": "cbp_tea_hot", "text": "Asa nhớ bạn thích trà nóng, nên ấm trà đang ủ sẵn trên bàn rồi nè."}
	main.home_life.life["event"] = {"id": "xmas", "decor": "xmas", "lines": ["Giáng sinh tới rồi!"], "linesEn": ["Christmas!"]}
	ctl._greeted = false
	ctl.callback_said = ""
	main.room_hud.set_flag("cb_" + HomeClock.date_string(), false)   # once a day: an earlier suite may have said it
	sp.clear()
	ctl.maybe_greet()
	t.check(ctl.greet_kind == "callback", "greeting: the callback outranks the event / season line (%s)" % ctl.greet_kind)
	main.home_life.life.erase("callback")
	ctl.callback_said = ""
	ctl._greeted = false
	ctl.maybe_greet()
	t.check(ctl.greet_kind == "event", "greeting: the event line when no callback (%s)" % ctl.greet_kind)

	# ------------------------------------------------ GAME 5: guests (naming, treat / sit, tastes)
	await t.process_frame
	t.check(rf.offer_name("puppy"), "naming: offered at the first visit")
	await t.process_frame
	rf.place_name_prompt()
	t.check(rf.name_prompt_up() and sp.is_showing() and rf.name_prompt.get_global_rect().position.y >= sp.bubble_rect().end.y - 1.0, "naming: Asa asks in her bubble, the field sits under it")
	var fr0: Array = main.focus_rects()
	t.check(fr0.is_empty() or not rf.name_prompt.get_global_rect().intersects(fr0[0]), "naming: the field never covers Asa")
	var hud_hit := false
	for hr0 in hud.occupied_rects(false):
		if (hr0 as Rect2).has_area() and rf.name_prompt.get_global_rect().intersects(hr0):
			hud_hit = true
	t.check(not hud_hit, "naming: the field stays clear of the dock / chips")
	var nb: Button = rf.name_prompt.find_child("NameOk", true, false)
	t.check(nb != null and nb.get_theme_font_size("font_size") == ScreenLayout.type(16), "naming: readable button type (16)")
	var le: LineEdit = rf.name_prompt.find_child("NameField", true, false)
	t.check(le != null and le.get_theme_stylebox("normal") is StyleBoxFlat and le.custom_minimum_size.y >= ScreenLayout.dp(48) - 0.5, "naming: a themed field >= 48 dp")
	_audit(t, main, "naming prompt")
	rf.submit_name("Mochi")
	t.check(not rf.name_prompt_up() and rf.named.size() == 1 and main.room_companion.names_set.back()[0] == "puppy", "naming: saved via guest_names")
	t.check(not rf.offer_name("puppy"), "naming: once per kind")
	g.arrive("cat")
	g.phase = "stay"
	g.pos = g._to   # round G: at its spot (an off-screen guest gets an edge arrow, no bar)
	g._t = 0.0
	g._stay = 60.0
	main.home_life.life["guestTastes"] = [{"kind": "cat", "id": "cat_pink", "text": "Tuần này bé mèo mê đệm hồng", "line": "Bé mèo thích cái đệm hồng ghê, nằm mãi không chịu dậy.", "met": true}]
	t.check(rf.taste_line("cat").begins_with("Bé mèo thích"), "taste: Asa remarks on this week's preference when met")
	main.home_life.life["guestTastes"][0]["met"] = false
	t.check(rf.taste_line("cat") == "", "taste: nothing when the room lacks it")
	rf._tick_guest_bar()
	t.check(rf.guest_bar_up(), "guest: treat / sit buttons while it stays")
	_audit(t, main, "guest bar")
	t.check(rf.give_treat() and not rf.give_treat(), "guest: a treat, once per stay")
	t.check(rf.sit_with_guest() and rf.sits_with == 1, "guest: Asa sits with it")
	# round H: the treat and the sit go to Kotlin as LOCAL_SET treat / guestSit (it counts the event)
	var ls_sec: Array = _sent("LOCAL_SET").map(func(p): return str(p.get("section", "")))
	t.check("treat" in ls_sec and "guestSit" in ls_sec, "guest: LOCAL_SET treat + guestSit")
	g.leave()
	for i in 200:
		g.step(0.05)
	t.check(g.phase == "idle", "guest: leaves")

	# ------------------------------------------------ GAME 4: stories (beats, the one choice, keepsakes)
	var q := {"story": "musicbox", "read": 3, "total": 7, "beats": [{"chapter": 3, "prop": "bookshelf", "pose": "read"}, {"chapter": 6, "prop": "bed", "pose": "sit"}],
		"choice": {"at": 3, "ask": "Asa nên lên dây cót hộp nhạc không?", "options": ["Lên dây cót", "Để nguyên vậy"]}}
	main.home_life.life["quest"] = q
	rf.on_life(main.home_life.life)
	t.check(rf.story_card_up() and main.choice_up() and main.bubbles_hidden(), "story: the choice card after its chapter (bubbles hide)")
	_audit(t, main, "story choice")
	var card_hit := false
	for hr1 in hud.occupied_rects(false):
		if (hr1 as Rect2).has_area() and rf.story_card.get_global_rect().intersects(hr1):
			card_hit = true
	t.check(not card_hit, "story: the card stays off the dock / its toggle / the chips")
	var lb: Button = rf.story_card.find_child("Later", true, false)
	var ob: Button = rf.story_card.find_child("Option0", true, false)
	t.check(lb != null and ob != null and lb.get_theme_font_size("font_size") == ob.get_theme_font_size("font_size"), "story: 'Để sau' uses the options' type size")
	r2.place_saving_sign()
	t.check(not r2.saving_sign_rect().has_area(), "story: the saving sign steps aside while the card is up")
	rf.pick_story_option(1)
	t.check(not rf.story_card_up() and rf.choices_sent.back() == ["musicbox", 1], "story: the pick is sent once (LOCAL_SET storyChoice)")
	r2.place_saving_sign()
	t.check(r2.saving_note == null or r2.saving_note.visible or r2.sign_moves > 0, "story: the sign comes back after the card")
	var ls: Array = tr.received.filter(func(m): return "storyChoice" in m)
	t.check(not ls.is_empty(), "story: LOCAL_SET storyChoice reaches Kotlin")
	rf.on_result({"accepted": true, "chapter": 3})
	t.check(rf.beats_run.size() == 1 and rf.beats_run[0][2] == "bookshelf", "story: an in-room beat at its chapter")
	rf.on_result({"accepted": true, "chapter": 4})
	t.check(rf.beats_run.size() == 1, "story: no beat on other chapters")
	var df: RoomDecorF = main.room_decor_f
	df.apply_life({"event": {"decor": "xmas"}, "keepsakes": [{"id": "quest_teapot", "date": "2026-11-20"}, {"id": "quest_starmap", "date": "2026-11-21"}, {"id": "cat_bell", "date": "2026-11-20"}, {"id": "quest_scarf"}]})
	t.check(df.shelf_slots().size() == 2, "story: finished (earned) keepsakes on the wall shelf")
	t.check(df.decor == "xmas" and df.decor_points().size() >= 3 and df.light_bulbs().size() >= 4, "event: Christmas decor in the room")
	var blk: Array = df._blockers()
	t.check(df.shelf_ab.size() == 2 and RoomDecorF._clear(RoomDecorF.shelf_box(df.shelf_ab[0], df.shelf_ab[1]), blk), "shelf: on a wall stretch clear of the door / frames / window")
	t.check(df.tree_at != Vector2.INF and (RoomDecorF._clear(Rect2(df.tree_at + Vector2(-24, -66), Vector2(48, 70)), df._blockers(60.0)) if not df.sprite_mode else not main.room.get("_blocked").has(df.tree_cell)), "xmas: the tree stands on a free floor spot")
	var doors: Array = main.room.room_def.get("doors", [])
	t.check(doors.is_empty() or blk.size() > main.room.placement_nodes().size(), "shelf: the doors count as wall blockers")
	df.apply_life({"keepsakes": []})
	t.check(df.decor == "" and df.shelf_slots().is_empty(), "event: the decor goes when the window ends")

	# ------------------------------------------------ puppy + hamster shipped (v8), squirrel not
	t.check(g.gs.known("puppy") and g.gs.known("hamster") and g.gs.known("squirrel"), "guests: puppy + hamster + squirrel sheets ship (lazy)")
	t.check(g.has_look("squirrel") and g.rules["squirrel"]["needs"].size() == 2 and not bool(g.rules["squirrel"]["rainOk"]), "guests: the squirrel's lure rule (a window + 2 plants, by day, not in the rain)")
	t.check(not g.gs.has_kind("squirrel") or g.gs.lazy, "guests: the squirrel's strips stay unloaded until it arrives")
	t.check(AsaLinesF.POOLS.has("guest_squirrel_in"), "guests: Asa has squirrel arrival lines")

	# ------------------------------------------------ Asa bounce (asa_sheets_p8_v1): one-shot happy state
	var asa: AsaCharacter = ctl.asa
	var ss: AsaSpriteSet = asa.sprites
	var have := 0
	for o in ["default", "pajama", "office"]:
		for d in ["E", "S", "W", "N"]:
			var bc := ss.exact_clip(o, "bounce", d)
			if not bc.is_empty() and int(bc["frames"]) == 8 and is_equal_approx(float(bc["fps"]), 8.0) and not bool(bc["loop"]):
				have += 1
	t.check(have == 12, "bounce: 12 strips (3 outfits x 4 dirs), 8 frames at 8 fps, played once (%d)" % have)
	t.check("bounce" in AsaSpriteSet.STATES, "bounce: an engine state")
	asa.stop()
	asa.clear_oneshot()
	asa.set_reduced_motion(false)
	for i in 30:
		asa.tick(0.05)   # settle (a walk / pose from the moments above ends first)
	var anim0 := asa.anim
	var b0 := asa.bounces
	t.check(asa.play_happy() == "bounce" and asa.is_bouncing() and asa.bounces == b0 + 1, "bounce: play_happy plays the bounce")
	for i in 19:
		asa.tick(0.05)
	t.check(asa.is_bouncing(), "bounce: still going before its 8 frames (1 s) are done")
	for i in 3:
		asa.tick(0.05)
	t.check(not asa.is_bouncing() and asa._oneshot == "", "bounce: lands back on idle after one pass (no hold) [%s t=%.2f hold=%.2f anim %s->%s mode %d]" % [asa._oneshot, asa._anim_t, asa._oneshot_hold, anim0, asa.anim, asa.mode])
	asa.set_reduced_motion(true)
	t.check(asa.play_happy() in ["react", "wave"] and not asa.is_bouncing(), "bounce: reduced motion uses the small react instead")
	asa.clear_oneshot()
	asa.set_reduced_motion(false)
	var dl0: int = asa.delights
	r2.show_perfect()
	t.check(asa.delights == dl0 + 1, "a perfect micro-moment plays delight (round J art; bounce stays for gifts and pets)")
	var bn0 := asa.bounces - 1
	asa.clear_oneshot()
	r2._on_gift_opened({"kind": "cat", "coins": 5})
	t.check(asa.bounces == bn0 + 2, "bounce: opening a guest's gift")
	asa.clear_oneshot()
	g.arrive("cat")
	g.phase = "stay"
	g._t = 0.0
	g._stay = 60.0
	var pet_ok: bool = main.pet_guest()
	t.check(not pet_ok or asa.bounces == bn0 + 3, "bounce: petting a guest")
	asa.clear_oneshot()
	g.leave()
	for i in 200:
		g.step(0.05)
	t.check(g.has_look("puppy") and g.has_look("hamster"), "guests: puppy + hamster lure rules on")

	# ------------------------------------------------ TECH 3: life revisions, scene.life
	var hl = main.home_life
	hl.apply_full(_life(HomeClock.date_string()), 7)
	t.check(hl.life_rev == 7, "life: scene.load sets the revision")
	hl.on_update({"rev": 8, "base": 7, "delta": {"streak": 3, "flags": {"camera_hint": true, "bgm": false}}, "removed": ["season"], "result": {}})
	t.check(hl.life_rev == 8 and int(hl.life.get("streak", 0)) == 3 and not hl.life.has("season") and hl.life.has("care"), "life: a delta merges on its base")
	var rs0: int = tr.received.filter(func(m): return "life_rev" in m).size()
	hl.on_update({"rev": 10, "base": 9, "delta": {"streak": 9}, "removed": [], "result": {}})
	t.check(hl.life_rev == 8 and int(hl.life.get("streak", 0)) == 3, "life: a delta on another base is not applied")
	t.check(tr.received.filter(func(m): return "life_rev" in m).size() == rs0 + 1 and hl.delta_gaps >= 1, "life: a gap asks for a resync")
	_push("scene.life", {"life": _life(HomeClock.date_string(), {"streak": 5}), "lifeRev": 12})
	await t.process_frame
	t.check(hl.life_rev == 12 and int(hl.life.get("streak", 0)) == 5, "scene.life: the life half of a split scene.load")
	t.check(BridgeClient.MAX_SEND_CHARS == 262144, "caps: one 256 K wire cap on both sides")

	# ------------------------------------------------ TECH 2: exit handshake
	main.quit_enabled = false
	main.request_exit()
	t.check(main.exit_waiting and tr.received.back().contains("\"EXIT\""), "exit: EXIT sent, waiting for the host")
	_push("host.exit_ok", {"ok": true})
	await t.process_frame
	t.check(not main.exit_waiting and main.exit_how == "ok", "exit: quits on host.exit_ok")
	main.request_exit()
	main.tick_exit(1.0)
	t.check(main.exit_waiting, "exit: still waiting at 1.0 s")
	main.tick_exit(0.6)
	t.check(not main.exit_waiting and main.exit_how == "fallback", "exit: 1.5 s fallback")

func _tech(t) -> void:
	# ------------------------------------------------ TECH 5: deterministic PCK (scene node ids pinned)
	for sc in ["res://main.tscn", "res://poc/poc_main.tscn"]:
		if FileAccess.file_exists(sc) and FileAccess.get_file_as_string(sc).contains("[node "):
			var txt := FileAccess.get_file_as_string(sc)
			var nodes := txt.count("[node ")
			t.check(nodes > 0 and txt.count(" unique_id=") == nodes, "pck: every node in %s has a fixed unique_id (else export draws random ids)" % sc)
	# ------------------------------------------------ TECH 4: lazy guest sheets in the shared budget
	var gs := GuestSheets.new().load_from(GuestSheets.PATH, true)
	GuestSheets.resident = {}   # round H: the guest cap would make a second species wait
	var b0 := GuestSheets.shared_bytes()
	t.check(gs.known("hamster") and not gs.has_kind("hamster"), "sheets: listed up front, not loaded")
	gs.request("hamster")
	gs.finish("hamster")
	gs.poll()
	t.check(gs.has_kind("hamster") and GuestSheets.shared_bytes() > b0, "sheets: a kind loads (threaded) when it arrives")
	var asa := AsaSpriteSet.new()
	var with_guest: int = asa.loaded_bytes()
	gs.release("hamster")
	t.check(not gs.has_kind("hamster") and GuestSheets.shared_bytes() == b0, "sheets: released when it leaves")
	t.check(with_guest > asa.loaded_bytes(), "sheets: guest bytes count in Asa's 24 MB budget")
	t.check(gs.strip_for("hamster", "idle", "S").is_empty(), "sheets: unloaded kind draws code-drawn")
	var src := FileAccess.get_file_as_string("res://asa/asa_sprite_set.gd")
	t.check(not ('k = "DEFAULT"' in src), "sprite set: the fallback uses outfit_key('default')")
