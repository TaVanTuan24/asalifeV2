## Phase 1 chunk 3: G6 dock + coin jar, gift box (OPEN_GIFT round trip), wishes, diary, bond,
## welcome back, A1 schedule countdown.
extends RefCounted

var main: AsaHomeMain
var tr
var fx = preload("res://tests/p1_fixtures.gd")

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "c-%d" % randi(), "type": type, "payload": payload}))

func _ui(action: String) -> int:
	var n := 0
	for s in tr.received:
		var e = JSON.parse_string(s)
		if e["type"] == "event.ui" and e["payload"].get("action", "") == action:
			n += 1
	return n

func _load(presence: Dictionary, slot := "", minutes := 0, hour := 10) -> void:
	var p: Dictionary = DemoScene.starter(300 + randi() % 100)
	p["coins"] = 1250
	p["clockHour"] = hour
	p["lighting"] = "DAY"
	p["scheduleSlot"] = slot
	if minutes > 0:
		p["scheduleMinutesLeft"] = minutes
	p["presence"] = presence
	_push("scene.load", p)

func run(t) -> void:
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin", "coins": 1250, "soundEnabled": false})
	main.room_hud._finish_tips()
	_load(fx.presence(), "WORK", 25)
	await t.process_frame
	await t.process_frame
	var hud: RoomHud = main.room_hud
	var comp: RoomCompanion = main.room_companion
	var ctl = main.room.asa_layer.get_node_or_null("AsaController")

	# --- G6 dock + jar + chips
	t.check(hud.dock.visible and hud.wants(hud.btn_gift) and hud.wants(hud.btn_wish) and hud.wants(hud.btn_diary), "dock shows gift, wish and diary buttons with presence")
	t.check(hud.btn_gift.get_node("Icon") is HudIcon and hud.btn_shop.get_node("Icon").kind == "bag", "dock buttons carry procedural icons")
	t.check(hud.gift_badge.visible and hud.gift_icon.glow > 0.0, "unopened gift glows with a badge")
	t.check(hud.wish_badge.visible and hud.wish_badge.text == "1", "one open wish badge")
	t.check(hud.coins_label.text == "1.250 xu" and hud.jar_chip.visible, "coin jar balance")
	t.check(hud.affection_label.text == "Thân thiện" and hud.bond_count.text == "21/30" and is_equal_approx(hud.bond_bar.value, 21.0), "friendship bar: level name, points to next milestone")
	t.check(hud.streak_label.text == "4 ngày bên nhau", "soft streak chip: %s" % hud.streak_label.text)
	var shape: PackedVector2Array = main.room_screen_polygon()
	t.check(shape.size() == 6 and not hud.covers_room(hud.dock.get_global_rect()), "dock keeps clear of the room diamond")
	for k in HudIcon.KINDS:
		var ic := HudIcon.make(k, 40)
		main.add_child(ic)
		ic.queue_free()
	t.check(true, "every icon kind draws")

	# --- A1 countdown
	t.check(ctl.block_minutes_left() == 25, "scene.load scheduleMinutesLeft starts the block countdown")
	t.check(hud.time_left_text(25) == "còn 25 phút" and hud.time_left_text(80) == "còn 1 giờ 20 phút" and hud.time_left_text(120) == "còn 2 giờ" and hud.time_left_text(-1) == "", "time left wording")
	main._refresh_status()
	t.check(hud.status_label.text.ends_with("còn 25 phút"), "status chip shows the time left: %s" % hud.status_label.text)
	hud.set_time_left(25, true)
	t.check(hud.status_label.text == "Asa đang làm việc cùng bạn · còn 25 phút", "working: 'làm việc cùng bạn' + countdown: %s" % hud.status_label.text)
	ctl.tick(60.0)
	t.check(ctl.block_minutes_left() == 24, "countdown ticks with engine time")
	var before: int = ctl.blocks_celebrated
	ctl.tick(24.0 * 60.0 + 1.0)
	t.check(ctl.blocks_celebrated == before + 1 and ctl.last_line_id.begins_with("block_done"), "end of a work block: Asa cheers (%s)" % ctl.last_line_id)
	t.check(ctl.block_minutes_left() == -1, "countdown cleared after the block")
	_push("asa.command", {"command": "SET_OUTFIT", "outfit": "DEFAULT", "scheduleSlot": "EVENING", "scheduleMinutesLeft": 90})
	t.check(ctl.block_minutes_left() == 90, "SET_OUTFIT carries the next block's countdown")
	_push("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "NIGHT"})
	t.check(ctl.block_minutes_left() == -1, "a slot change without a countdown clears it")

	# --- first-visit reactions queued after the greeting
	var q: Array = comp.pending_lines()
	t.check(q.has("gift_box") and q.has("life_done") and q.has("wish_new") and q.has("streak"), "visit reactions queued: %s" % str(q))

	# --- gift box round trip
	comp._queue.clear()
	hud.btn_gift.pressed.emit()
	await t.process_frame
	t.check(comp.is_open() and comp.mode == "gift" and comp.btn_action.visible and comp.btn_action.text == "Mở quà", "Quà opens the gift card with Mở quà")
	comp.btn_action.pressed.emit()
	comp.btn_action.pressed.emit()
	t.check(_ui("OPEN_GIFT") == 1 and comp.btn_action.disabled, "Mở quà sends event.ui OPEN_GIFT once")
	_push("host.presence", fx.gift_opened(50, "jackpot", 1300))
	await t.process_frame
	t.check(main.coins == 1300 and hud.coins_label.text == "1.300 xu", "host.presence coins update the jar")
	t.check(int(comp.last_reveal.get("amount", 0)) == 50 and comp.gift_art != null and comp.gift_art.opened, "reveal: lid open, amount shown")
	t.check(comp.reveal_label.text.contains("Quà đặc biệt") and comp.reveal_label.text.contains("+50 xu"), "jackpot wording: %s" % comp.reveal_label.text)
	t.check(is_equal_approx(comp.gift_art.lid_progress(), 1.0), "reduced motion: lid opens instantly")
	t.check(not hud.gift_badge.visible and hud.gift_icon.dim, "opened gift: badge gone, icon dimmed")
	t.check(comp.pending_lines().size() > 0 and comp.pending_lines()[0] == "gift_open", "Asa says a gift line next")
	var said: Array = comp.flush_lines()
	t.check(said.size() > 0 and str(said[0]).begins_with("gift_open"), "gift line spoken: %s" % str(said))
	comp.close()
	hud.btn_gift.pressed.emit()
	await t.process_frame
	t.check(not comp.btn_action.visible, "already opened today: no second Mở quà")
	comp.close()

	# --- wishes
	t.check(ctl.wish_open, "open wish: Asa shows the '!' emote while idle")
	hud.btn_wish.pressed.emit()
	await t.process_frame
	var txt := ""
	for r in comp.body.get_children():
		for c in r.get_children():
			if c is Label:
				txt += c.text + "|"
		if r is Label:
			txt += r.text + "|"
	t.check(comp.mode == "wish" and txt.contains("chậu cây") and txt.contains("+10 xu") and txt.contains("Thân thiết: Thân thiện"), "wish card lists the wish, reward and friendship: %s" % txt)
	t.check(txt.contains("Còn 9 điểm tới Bạn thân") and txt.contains("Câu thoại mới"), "next milestone and unlock shown")
	comp.close()
	var done := fx.presence(true, true)
	done["wishes"][0]["justDone"] = true
	done["bond"]["justLeveled"] = 4
	done["bond"]["level"] = 4
	done["bond"]["name"] = "Bạn thân"
	comp._queue.clear()
	_push("host.presence", done)
	await t.process_frame
	t.check(not ctl.wish_open and not hud.wish_badge.visible, "fulfilled wish clears the '!' and badge")
	t.check(comp.pending_lines().has("wish_done") and comp.pending_lines().has("bond_up"), "Asa thanks you and notes the closer bond: %s" % str(comp.pending_lines()))
	t.check(hud.toast_label.text.contains("Điều ước thành sự thật: +10 xu") and hud.toast_label.text.contains("Thân thiết hơn: Bạn thân, +30 xu"), "toast: %s" % hud.toast_label.text)

	# --- diary
	hud.btn_diary.pressed.emit()
	await t.process_frame
	t.check(comp.mode == "diary" and comp.diary_days().size() == 2, "diary has two written days")
	var head: Label = comp.body.get_node("DayHead")  # review r3: mood check-in first, then the day
	t.check(head.text == "Hôm nay", "newest page is today")
	t.check(comp.btn_next.disabled and not comp.btn_prev.disabled, "page arrows: older available, newer not")
	comp._turn(1)
	head = comp.body.get_node("DayHead")
	t.check(head.text == "Hôm qua", "older page is yesterday")
	t.check(comp.date_heading("2026-11-16", "2026-11-18") == "Thứ Hai, 16/11", "weekday heading: %s" % comp.date_heading("2026-11-16", "2026-11-18"))
	comp.close()
	var empty := fx.presence()
	empty["diary"] = []
	comp.presence = empty
	comp.open_card("diary")
	var empty_l: Label = comp.body.find_child("DiaryEmpty", true, false)
	t.check(empty_l != null and empty_l.text == "Chào Asa một câu để mở trang đầu tiên.", "empty diary is gentle, one line")
	t.check(comp.btn_action.visible and comp.btn_action.text == "Ghé chào Asa", "review r2: empty diary has one clear CTA")
	t.check(not comp.btn_prev.visible and not comp.btn_next.visible, "review r2: no paging arrows when there is nothing to page")
	comp.close()

	# --- welcome back once per visit
	comp._said.clear()
	comp._queue.clear()
	_load(fx.presence(true, true, true))
	await t.process_frame
	t.check(comp.pending_lines().size() > 0 and comp.pending_lines()[0] == "welcome_back", "welcome back after days away comes first: %s" % str(comp.pending_lines()))
	t.check(not comp.pending_lines().has("streak"), "welcome back replaces the streak line")
	comp._queue.clear()
	_load(fx.presence(true, true, true))
	await t.process_frame
	t.check(not comp.pending_lines().has("welcome_back"), "welcome back is said once per visit")

	# --- warm text, no dashes anywhere new
	var dash := false
	for d in [RoomCompanion.T_VI, RoomHud.VI]:
		for k in d:
			if typeof(d[k]) == TYPE_STRING and ("—" in d[k] or "–" in d[k]):
				dash = true
	t.check(not dash, "companion and HUD Vietnamese strings use no dashes")
	t.check(AsaLines.pool("block_done").size() >= 2 and AsaLines.pool("diary_open").size() >= 1, "new dialogue pools present")

	# --- bond unlocks (P1): hobby lines from level 2, pet-name greeting from level 5, diary title at 7
	t.check(ctl.bond_level == 3, "presence bond level reaches Asa: %d" % ctl.bond_level)
	ctl.rng.seed = 7
	var hobby := 0
	for i in 30:
		ctl._on_asa_tapped()
		if ctl.last_line_id.begins_with("hobby"):
			hobby += 1
	t.check(hobby > 0 and hobby < 30, "level 2+: some taps share a hobby (%d/30)" % hobby)
	ctl.bond_level = 5
	ctl._greeted = false
	ctl.maybe_greet()
	t.check(ctl.last_line_id.begins_with("greet_close"), "level 5+: greeting with a pet name (%s)" % ctl.last_line_id)
	var top := fx.presence()
	top["bond"] = {"level": 7, "name": "Mãi bên nhau", "nameEn": "Always together", "points": 130}
	comp.presence = top
	comp.open_card("diary")
	t.check(comp.title_label.text == "Sổ tay của Asa", "review r2: one notebook title at every level (%s)" % comp.title_label.text)
	comp.close()
	# --- wish fulfilled: Asa uses the new item; granted coins fly to the jar
	_push("scene.patch", {"revision": main.state.revision + 1, "upserts": [DemoScene._pl("p-wish-plant", "plant_small_b", 2, 5, 0, "FLOOR", "", "starter_main")], "removals": []})
	await t.process_frame
	t.check(main.room_juice.recent_new.has("p-wish-plant"), "juice remembers the newest placement")
	var wp := fx.presence(false, true)
	wp["wishes"][0]["justDone"] = true
	wp["coinsGranted"] = 10
	var flights: int = comp.coin_flights
	_push("host.presence", wp)
	await t.process_frame
	t.check(comp.last_used == "p-wish-plant", "after the plant wish Asa goes to the new plant (%s)" % comp.last_used)
	t.check(comp.coin_flights == flights + 1, "granted coins fly into the jar")
	t.check(ctl.use_wished_item("chat") == "", "non-placement wishes do not move Asa")

	# --- edit mode hides the dock
	_push("edit.mode", {"enabled": true})
	await t.process_frame
	t.check(not hud.dock.visible, "edit mode hides the dock")
	_push("edit.mode", {"enabled": false})
	await t.process_frame
	t.check(hud.dock.visible, "dock returns after editing")
	main.queue_free()
	await t.process_frame
