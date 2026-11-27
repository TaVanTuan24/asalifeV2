## Review round 3 (t284): LOW_MEMORY LRU, op backoff, host errors, idle watering, guests (night cat,
## eager waits, summon), care micro-moment before CARE (quality / choice / cancel), dock (max 5,
## Thêm panel, chevron), plain copy, quiet photo / edit mode, speech bubble tail and clamp, book
## modal (tabs, one scroll, plum scrollbar, one title), reread list and finale, return card beside
## Asa, Mở cài đặt, editor status pill, care rows, separators, photo wording and camera glyph.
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
	p["life"] = _life()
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

	# ------------------------------------------------ TECH: LOW_MEMORY LRU
	var sp: AsaSpriteSet = ctl.asa.sprites
	var cur := AsaSpriteSet.outfit_key(str(ctl.asa.outfit))
	var keys: Array = (sp.outfits.get(cur, {}) as Dictionary).keys()
	var n_use := mini(8, keys.size())
	for i in n_use:
		sp.ensure(sp.outfits[cur][keys[i]])
	var newest = keys[n_use - 1] if n_use > 0 else ""
	var other_loaded := 0
	for o in sp.outfits:
		if o != cur:
			for k in (sp.outfits[o] as Dictionary).keys().slice(0, 2):
				sp.ensure(sp.outfits[o][k])
				other_loaded += 1
	var before := sp.loaded_count()
	main.release_memory()
	var after := sp.loaded_count()
	t.check(after < before and after <= main.LOW_MEMORY_KEEP_STRIPS, "LOW_MEMORY: loaded strips drop %d -> %d (keep %d)" % [before, after, main.LOW_MEMORY_KEEP_STRIPS])
	t.check(newest == "" or sp.outfits[cur][newest].get("texture") != null, "LOW_MEMORY: the most recently drawn strip stays (LRU)")
	var others_left := 0
	for o in sp.outfits:
		if o != cur:
			for k in sp.outfits[o]:
				if sp.outfits[o][k].get("texture") != null:
					others_left += 1
	t.check(others_left == 0, "LOW_MEMORY: outfits not worn (default too) are released (%d loaded before)" % other_loaded)

	# ------------------------------------------------ TECH: op backoff, host error vs disconnect
	t.check(HomeLife.op_timeout(1) == 4.0 and HomeLife.op_timeout(2) == 8.0 and HomeLife.op_timeout(3) == 16.0 and HomeLife.op_timeout(6) == 16.0, "op timeout doubles 4/8/16 s (rebind backoff)")
	var errs: Array = []
	main.home_life.host_error.connect(func(a): errs.append(a))
	_push("life.update", {"result": {"accepted": false, "care": "tea", "reason": "io"}, "life": _life()})
	await t.process_frame
	var host_err_txt: String = r2._t()["host_error"]
	t.check(errs == ["tea"] and (hud.toast_label.text == host_err_txt or hud.pending_toasts().has(host_err_txt)), "host error (io) says 'chưa lưu được', not a disconnect")
	t.check(not main.home_life.reconnecting, "host error does not show reconnecting")
	t.check(main.home_life.storage_blocked(), "life.storage blocked is read")

	# ------------------------------------------------ GAME: idle watering does not count
	var n_ev := _count(main, "LIFE_EVENT")
	if ctl.water_plant(null, false, false):
		t.check(ctl.idle_waters == 1 and _count(main, "LIFE_EVENT") == n_ev, "idle watering plays but sends no water event")
		ctl.asa.stop()
		ctl.water_plant(null, false, true)
		t.check(_count(main, "LIFE_EVENT") == n_ev + 1 and str(_last(main, "LIFE_EVENT").get("event", "")) == "water", "watering you asked for counts")
		ctl.asa.stop()
	else:
		t.check(true, "idle watering: no water clip in this build (skipped)")

	# ------------------------------------------------ GAME: guests
	t.check(RoomR2.guest_wanted(_life()) and not RoomR2.guest_wanted(_life({"tasks": []})), "guest task open: guests are wanted")
	t.check(g.eager, "guest task open: guests come sooner (eager)")
	g.eager = false
	g.phase = "idle"
	g._wait = 500.0
	g.set_eager(true)
	t.check(g._wait <= RoomGuests.EAGER_FIRST.y + 0.01, "eager: first wait 20 to 40 s (%.1f)" % g._wait)
	t.check(RoomGuests.EAGER_GAP == Vector2(120, 200), "eager: gap 120 to 200 s")
	main.room_ambient.set_lighting("NIGHT")
	t.check(g.time_ok("cat") and not g.time_ok("rabbit"), "night: the cat may come (to sleep on the rug)")
	main.room_ambient.set_lighting("DAY")
	g.phase = "stay"
	t.check(not g.summon(), "summon: not while a guest is already here")
	g.phase = "idle"
	if g.can_summon():
		t.check(g.summon() and g._wait <= RoomGuests.SUMMON_S + 0.01, "summon: 'Làm ngay' with the lure met brings a guest in seconds")
	else:
		t.check(not g.summon(), "summon: nothing to summon without a met lure")

	# ------------------------------------------------ GAME: micro-moment before CARE
	var n_care := _count(main, "CARE")
	t.check(r2.begin_micro("tea"), "care: tea opens its moment first")
	var foot: Node = r2.micro_box.find_child("MicroFooter", true, false) if r2.micro_box != null else null
	t.check(foot != null and foot.find_child("MicroCancel", true, false) != null and foot.find_child("MicroProgress", true, false) != null, "care moment: 'Thôi' button and progress text")
	t.check(_count(main, "CARE") == n_care, "care moment: nothing sent before it ends")
	r2.cancel_micro()
	t.check(not r2.micro_active() and r2.cancels == 1 and _count(main, "CARE") == n_care, "care moment: 'Thôi' sends nothing (no cooldown spent)")
	r2.begin_micro("tea")
	r2.micro_progress = r2.tea_line
	r2.finish_micro()
	t.check(_count(main, "CARE") == n_care + 1 and str(_last(main, "CARE").get("quality", "")) == "perfect", "care: a cup poured to the line goes out as quality perfect")
	r2.on_care_answer("tea", {"accepted": true, "moment": "normal"})
	r2.begin_micro("read")
	r2.pick_book(1)
	r2.finish_micro()
	t.check(str(_last(main, "CARE").get("choice", "")) == "plant" and str(_last(main, "CARE").get("kind", "")) == "read", "care: the picked book goes out as the choice (plant)")
	r2.on_care_answer("read", {"accepted": true, "moment": "normal"})
	ctl.asa.stop()

	# ------------------------------------------------ UX: dock
	var main_vis := hud.row.get_children().filter(func(c): return c is Button and c.visible and c != hud.btn_collapse)
	t.check(main_vis.size() <= RoomHud.DOCK_MAX, "dock: at most 5 buttons (%d)" % main_vis.size())
	t.check(hud.btn_settings.get_parent() == hud.more_row and hud.btn_diary.get_parent() == hud.more_row, "dock: Cài đặt and Nhật ký live behind Thêm")
	t.check(hud.row.get_theme_constant("h_separation") >= int(ScreenLayout.dp(10)) - 1, "dock: 10 dp between buttons")
	t.check(hud.btn_collapse.get_node("Icon") is HudIcon and (hud.btn_collapse.get_node("Icon") as HudIcon).kind.begins_with("chevron"), "dock: a chevron collapses it")
	hud.btn_more.pressed.emit()
	await t.process_frame
	t.check(hud.more_panel.visible and hud.btn_settings.visible, "Thêm opens the panel with Cài đặt")
	hud.btn_more.pressed.emit()
	await t.process_frame
	t.check(not hud.more_panel.visible, "Thêm again closes it")

	# ------------------------------------------------ UX: plain copy
	t.check(hud.tasks_chip_text().begins_with("Việc nhỏ ") and not "ước" in hud.tasks_chip_text(), "chip: 'Việc nhỏ x/3' only (%s)" % hud.tasks_chip_text())
	hud.set_mood("happy")
	hud.set_status("Asa đang tưới cây")
	t.check(not "vui" in hud.status_label.text.to_lower(), "status pill: no 'bạn thấy vui' (%s)" % hud.status_label.text)
	t.check(str(RoomR2.T_VI["wish_row"]).begins_with("Asa mong"), "soft wish reads 'Asa mong' (round E: one wish list)")

	# ------------------------------------------------ UX: separators
	var srow: Node = hud.status_bar.get_node("StatusRow")
	hud.bond_chip.visible = false
	hud._sync_separators()
	var prev_sep := true
	var double := false
	var first_vis := true
	for c in srow.get_children():
		if not c.visible:
			continue
		var is_sep: bool = c.has_meta("sep")
		if is_sep and (prev_sep or first_vis):
			double = true
		prev_sep = is_sep
		first_vis = false
	t.check(not double and not prev_sep, "status chip: no orphan or double separator")
	var n_seps := srow.get_children().filter(func(c): return c.has_meta("sep")).size()
	t.check(n_seps == 2, "status chip: both separators are known as separators (%d)" % n_seps)
	hud.set_edit_mode(true)
	var vis_seps := srow.get_children().filter(func(c): return c.has_meta("sep") and c.visible).size()
	t.check(vis_seps == 0, "edit mode: coin jar alone, no trailing separator (%d)" % vis_seps)
	hud.set_edit_mode(false)
	hud.bond_chip.visible = true
	hud._sync_separators()

	# ------------------------------------------------ UX: speech bubble
	var speech: AsaSpeech = ctl.speech
	speech.say("Chào bạn nha", ctl.asa)
	t.check(speech.is_showing() and speech.tail.visible, "speech: bubble with a tail toward Asa")
	t.check(speech.panel.position.y >= main.speech_top() - 0.5, "speech: never above the status chip (%.0f >= %.0f)" % [speech.panel.position.y, main.speech_top()])
	var cam = main.camera
	cam.companion = false
	cam.zoom = Vector2.ONE * cam.fit_zoom
	speech.say("Chào bạn nha", ctl.asa)
	t.check(speech.beside, "speech: zoomed out (whole room), the bubble sits beside Asa")
	cam.zoom = Vector2.ONE * cam.fit_zoom * 1.6
	await t.process_frame
	speech.say("Chào bạn nha", ctl.asa)
	t.check(not speech.beside or speech.panel.position.y >= main.speech_top() - 0.5, "speech: zoomed in, above the head unless that would cover the status chip")
	speech.clear()

	# ------------------------------------------------ UX: quiet photo mode
	main.enter_photo_mode()
	speech.say("Một câu", ctl.asa)
	t.check(not speech.is_showing() and speech.suppressed >= 1, "photo mode: no speech")
	hud.toast("Thử thông báo")
	t.check(not hud.toast_label.visible and hud.pending_toasts().has("Thử thông báo"), "photo mode: room toasts wait")
	var pm: RoomPhotoMode = main.photo_mode
	t.check(pm.btn_shutter.get_node_or_null("CameraGlyph") is HudIcon, "photo: camera glyph on the shutter")
	await pm.shoot()
	t.check(pm.toast.visible and not pm.hint.visible, "photo: the hint steps aside while a toast shows")
	t.check(pm.toast.text == "Đã chụp, ảnh lưu trong app" and RoomPhotoMode.T_VI["save"] == "Lưu" and pm.btn_save.get_parent().get_parent().get_parent() == pm.shot_card, "photo: Lưu / Chia sẻ side by side in the shot card")
	pm.exit()
	var shown := false
	for i in 40:
		hud._tick_toast(0.3)
		shown = shown or (hud.toast_label.visible and hud.toast_label.text == "Thử thông báo")
	t.check(shown, "after photo mode the waiting toast shows (%s)" % str(hud.pending_toasts()))

	# ------------------------------------------------ UX: quiet edit mode + editor pill
	_push("edit.mode", {"enabled": true})
	await t.process_frame
	speech.say("Một câu", ctl.asa)
	t.check(not speech.is_showing(), "edit mode: no speech")
	var eh = main.editor.hud
	var sb = eh.status.get_theme_stylebox("normal")
	t.check(sb is StyleBoxFlat and (sb as StyleBoxFlat).bg_color.is_equal_approx(RoomHud.toast_style().bg_color) and eh.status.get_theme_font_size("font_size") == ScreenLayout.type(16), "editor status: the plum toast pill at body size")
	t.check(not hud.more_panel.visible, "edit mode closes the Thêm panel")
	_push("edit.mode", {"enabled": false})
	await t.process_frame

	# ------------------------------------------------ UX: book modal
	comp.open_card("diary")
	await t.process_frame
	t.check(comp.tabs_bar.visible and comp.tabs_bar.get_parent() != comp.body and comp.body.get_node_or_null("Tabs") == null, "book: tabs above the scroll")
	t.check(comp.title_label.text == "Sổ tay của Asa", "book: one title")
	var grab = comp.body_scroll.get_v_scroll_bar().get_theme_stylebox("grabber")
	t.check(grab is StyleBoxFlat and (grab as StyleBoxFlat).bg_color.r < 0.7 and (grab as StyleBoxFlat).bg_color.b > 0.5, "book: thin plum scrollbar")
	t.check(comp.scroll_fade != null, "book: bottom fade")
	comp.switch_tab("collect")
	await t.process_frame
	t.check(comp.title_label.text == "Sổ tay của Asa" and comp.section_title() == "Sổ sưu tập", "book: collect keeps the title, own heading")
	t.check(comp.body.find_child("CollectScroll", true, false) == null, "book: no scroll inside the scroll")
	var rb: Button = comp.body.find_child("Reread_letters", true, false)
	t.check(comp.body.find_child("RereadTitle", true, false) != null and rb != null, "Sưu tập: 'Truyện đã đọc' lists finished stories")
	var lure = comp.body.find_child("Lure_cat", true, false)
	t.check(lure != null and lure.get_node_or_null("Head") is Label and lure.get_node_or_null("Progress") is ProgressBar and lure.get_node_or_null("Hint") is Label, "lures: head, progress bar, how-to line")
	rb.pressed.emit()
	await t.process_frame
	var all_txt := ""
	for c in comp.body.find_children("*", "Label", true, false):
		all_txt += (c as Label).text + "\n"
	t.check("Asa gấp lá thư cuối cùng lại." in all_txt and comp.body.find_child("RereadBack", true, false) != null, "reread: the whole story opens again")
	comp.switch_tab("story")
	await t.process_frame
	t.check(comp.body.find_child("FinaleTitle", true, false) != null, "story: today's finished story stays until tomorrow")
	var prog: Label = comp.body.find_child("StoryProgress", true, false)
	t.check(prog != null and not "+60" in prog.text, "story: no 60 xu promise when this week is paid (%s)" % (prog.text if prog else ""))
	var lock: Label = comp.body.find_child("StoryLocked", true, false)
	t.check(lock != null and "3 chương" in lock.text, "story: the chapter limit comes from perDay (%s)" % (lock.text if lock else ""))
	comp.close()

	# ------------------------------------------------ UX: settings
	comp.open_card("settings")
	await t.process_frame
	var ob: Button = comp.body.find_child("OpenNotifySettings", true, false)
	t.check(ob != null and ob.text == "Mở cài đặt", "settings: 'Mở cài đặt' when notifications are blocked")
	if ob != null:
		ob.pressed.emit()
	t.check(_count(main, "OPEN_NOTIFICATION_SETTINGS") == 1, "settings: the button asks Android to open them")
	t.check(comp.body.find_child("StorageNote", true, false) == null and main.home_life.storage_warned, "storage warning: a one-time toast, not a settings line")
	comp.close()

	# ------------------------------------------------ UX: return card
	main.room_surround.garden.set_weather("rain")
	comp.open_card("return")
	await t.process_frame
	await t.process_frame
	var rt := ""
	for c in comp.body.find_children("*", "Label", true, false):
		rt += (c as Label).text
	t.check(not comp.btn_close.visible and comp.btn_action.visible, "return card: one button")
	t.check("ngắm mưa" in rt, "return card: rainy line on a rainy day (%s)" % rt)
	t.check(comp.anchored_to_asa, "return card: anchored beside Asa")
	comp.close()
	main.room_surround.garden.set_weather("clear")

	# ------------------------------------------------ UX: care rows
	main.care_menu.open()
	await t.process_frame
	var ws: Array = []
	var icons := 0
	for k in main.care_menu.buttons:
		ws.append((main.care_menu.buttons[k] as Button).custom_minimum_size.x)
		if (main.care_menu.buttons[k] as Button).get_node_or_null("Icon") is HudIcon:
			icons += 1
	t.check(ws.max() - ws.min() < 0.5, "care: even widths")
	t.check(icons == main.care_menu.buttons.size(), "care: every choice has a drawn icon")
	t.check(main.care_menu.row.get_children().all(func(l): return l.get_child_count() == main.care_menu.grid_cols), "care: an even grid (round H), no empty cell")
	main.care_menu.close()

	main.queue_free()
	await t.process_frame
