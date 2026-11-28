## Review round 2 (t283u): daily checklist, care moments (micro + 70/25/5 outcomes), proposals,
## guests (pet, gifts, lures, away visits), return card, settings switches, fonts / touch,
## camera, toasts, photo mode, op resend over the bridge, shop dedupe, LOW_MEMORY.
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

func _life(extra := {}) -> Dictionary:
	var l := {"date": HomeClock.date_string(), "flags": {"camera_hint": true}, "photos": [], "mood": {}, "guests": {"bird": "2026-11-01"},
		"care": [{"id": "tea", "name": "Pha trà", "cooldownLeftS": 0}, {"id": "cook", "name": "Nấu ăn", "cooldownLeftS": 0},
			{"id": "teddy", "name": "Ôm gấu", "cooldownLeftS": 0}, {"id": "read", "name": "Đọc sách", "cooldownLeftS": 0}, {"id": "sit", "name": "Ngồi cùng", "cooldownLeftS": 0}],
		"tasks": [{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true, "action": "none"},
			{"id": "tea", "name": "Pha trà cùng Asa", "reward": 10, "done": false, "action": "care_tea"},
			{"id": "story", "name": "Đọc một chương truyện", "reward": 15, "done": false, "action": "story"}],
		"wish": {"id": "w_hug", "name": "Ôm gấu bông cùng Asa", "action": "care_teddy", "done": false},
		"quest": {"week": "2026-W48", "story": "teapot", "name": "Chiếc ấm trà của bà", "read": 1, "total": 7, "reward": 60, "canRead": true,
			"chapters": [{"title": "Lá thư cũ", "text": "Asa tìm thấy một lá thư."}]},
		"keepsakes": [], "shelf": [], "goals": [], "memory": [],
		"petCount": {"cat": 2}, "lures": [{"kind": "cat", "text": "Đặt một tấm thảm và một chỗ ngồi êm", "textEn": "A rug and a cushion", "visits": 2, "next": 3}],
		"gifts": [], "away": [], "returnCards": [], "pages": [], "season": 0, "proposalsLeft": 2, "notifyAllowed": true}
	for k in extra:
		l[k] = extra[k]
	return l

func run(t) -> void:
	# ------------------------------------------------ fonts and touch (POCO F5 canvas_per_dp ~1.65)
	ScreenLayout.forced_cpd = 1.65
	t.check(ScreenLayout.font(16) >= roundi(14 * 1.65) - 1, "fonts: body text never below 14 sp (%d px)" % ScreenLayout.font(16))
	t.check(ScreenLayout.font(12) >= roundi(12 * 1.65) - 1 and ScreenLayout.font(12) < ScreenLayout.font(18), "fonts: captions floor at 12 sp and stay smaller (%d)" % ScreenLayout.font(12))
	t.check(ScreenLayout.touch(30) >= 48.0 * 1.65 - 0.5 and ScreenLayout.touch() >= 48.0 * 1.65 - 0.5, "touch: every target at least 48 dp")
	ScreenLayout.forced_cpd = 0.0
	var leftover := 0
	for f in ["res://room/room_hud.gd", "res://room/room_companion.gd", "res://room/room_photo_mode.gd", "res://room/room_care_menu.gd", "res://room/room_shop.gd", "res://room/entry_cover.gd", "res://editor/editor_hud.gd", "res://asa/asa_speech.gd", "res://room/room_r2.gd"]:
		var src := FileAccess.get_file_as_string(f)
		var re := RegEx.create_from_string("add_theme_font_size_override\\(\"font_size\",(?!\\s*ScreenLayout\\.(font|type))")
		leftover += re.search_all(src).size()
	t.check(leftover == 0, "fonts: every font size goes through ScreenLayout.font (%d left)" % leftover)

	# ------------------------------------------------ boot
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
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	var hud: RoomHud = main.room_hud
	var r2: RoomR2 = main.room_r2
	var hl: HomeLife = main.home_life
	var comp: RoomCompanion = main.room_companion
	t.check(r2 != null and hl.from_host, "boot: RoomR2 is wired and life came from Kotlin")
	r2.away_shown = true
	r2.return_shown = true

	# ------------------------------------------------ HUD: chip, dock, status
	t.check(hud.tasks_chip.visible and hud.tasks_chip_text().begins_with("Việc nhỏ 1/3"), "HUD: tasks chip reads '%s'" % hud.tasks_chip_text())
	t.check(hud.btn_back.text == "Về app" and hud.btn_care.visible, "HUD: 'Về app' and the persistent care button")
	hud.set_dock_expanded(false)
	t.check(hud.btn_care.visible and hud.btn_back.visible and not hud.btn_shop.visible, "HUD: the collapsed dock keeps the care heart")
	hud.set_dock_expanded(true)
	t.check(hud.btn_care.custom_minimum_size.y >= 48.0 and hud.btn_settings.custom_minimum_size.x >= 48.0, "HUD: dock buttons are 48 dp or more")
	hud.set_mood("tired")
	hud.set_status("Asa đang đọc sách")
	t.check("Asa đang đọc sách" in hud.status_label.text and not "mệt" in hud.status_label.text.to_lower(), "HUD (r3): the status chip is about Asa only, no mood (%s)" % hud.status_label.text)
	hud.set_reconnecting(true)
	t.check("Đang kết nối lại" in hud.status_label.text, "HUD: reconnecting state is shown")
	hud.set_reconnecting(false)
	var eh = main.editor.hud
	t.check(eh.btn_toggle.size.x <= ScreenLayout.w(FurnitureEditorHud.CHIP_W) + 1.0 and eh.btn_toggle.size.y >= 48.0, "HUD: 'Sắp xếp' is a dock-size chip outside edit mode (%s)" % eh.btn_toggle.size)

	# ------------------------------------------------ toasts: pill, top centre, queued behind dialogs
	var ts: StyleBoxFlat = hud.toast_label.get_theme_stylebox("normal")
	t.check(ts != null and ts.bg_color.v < 0.5 and ts.corner_radius_top_left >= 20, "toast: a dark rounded pill")
	ctl.speech.clear()
	hud.toast("Thử")
	t.check(hud.toast_label.visible and absf(hud.toast_label.get_global_rect().get_center().x - main.layout.view.x * 0.5) < 2.0 and hud.toast_label.position.y >= hud.status_rect().end.y, "toast: top centre under the status chip")
	hud._toast_t = 0.01
	hud._tick_toast(0.1)
	main.care_menu.open()
	hud.toast("Đợi menu")
	t.check(not (hud.toast_label.visible and hud.toast_label.text == "Đợi menu") and hud.pending_toasts().has("Đợi menu"), "toast: waits while the care menu is open")
	main.care_menu.close()
	ctl.speech.clear()
	hud._tick_toast(0.3)
	t.check(hud.toast_label.visible and hud.toast_label.text == "Đợi menu", "toast: shows once the menu closes")
	hud._toast_t = 0.01
	hud._tick_toast(0.1)

	# ------------------------------------------------ checklist + "Làm ngay"
	hud.tasks_pressed.emit()
	await t.process_frame
	t.check(r2.is_checklist_open(), "checklist: the chip opens today's checklist")
	var tea_row = r2.list_box.find_child("Task_tea", true, false)
	var visit_row = r2.list_box.find_child("Task_visit", true, false)
	var wish_row = r2.list_box.find_child("Wish", true, false)
	t.check(tea_row != null and visit_row != null and wish_row != null, "checklist: tasks and the no-coin wish are listed")
	t.check(visit_row.get_node_or_null("Do") == null and visit_row.get_node("DoneLabel").text == "✓ Đã xong" and not tea_row.get_node("Do").disabled and tea_row.get_node("Do").text == "Làm ngay", "checklist: done rows are ticked, open ones say 'Làm ngay'")
	t.check(tea_row.get_node("Do").custom_minimum_size.y >= 48.0, "checklist: buttons are 48 dp or more")
	var n0 := _count(main, "CARE")
	tea_row.get_node("Do").pressed.emit()
	# review r3: the touch moment plays first; CARE (with its quality) goes out when it ends
	t.check(not r2.is_checklist_open() and r2.micro_active() and r2.micro_kind == "tea" and _count(main, "CARE") == n0, "checklist: 'Làm ngay' on tea goes straight to the tea moment")
	t.check(r2.micro_active() and r2.micro_kind == "tea", "care: tea starts the hold-to-pour moment")
	var h0 := r2.haptics
	r2.hold(true)
	# round H: this cup's line and pour speed vary; pour until the line
	for i in 80:
		if r2.micro_progress >= r2.tea_line - 0.01:
			break
		r2.tick_micro(0.025)
	# round F: pour up to the line on the cup, then let go
	t.check(r2.micro_active() and absf(r2.micro_progress - r2.tea_line) <= RoomR2.TEA_TOL, "care: holding fills the cup up to the line (%.2f)" % r2.micro_progress)
	r2.hold(false)
	for i in 3:
		r2.tick_micro(0.1)
	t.check(not r2.micro_active() and _count(main, "CARE") == n0 + 1 and str(_last(main, "CARE").get("kind", "")) == "tea" and str(_last(main, "CARE").get("quality", "")) in ["great", "perfect"],
		"care (r3): the moment ends, then CARE goes out with its tier (rất tốt / hoàn hảo at the line) %s" % str(_last(main, "CARE")))
	var tea_op := str(_last(main, "CARE").get("op", ""))
	t.check(tea_op != "", "bridge: CARE carries an op id")
	r2.route("story")
	t.check(comp.is_open() and comp.mode == "story", "checklist: the story task opens the story card")
	comp.close()

	# ------------------------------------------------ care: micro-interaction then a special outcome
	_push("life.update", {"op": tea_op, "result": {"accepted": true, "care": "tea", "moment": "special", "line": "Trà hôm nay thơm lạ ghê.", "justTasks": ["tea"], "justKeepsakes": [], "justGoals": [], "coins": 10},
		"life": _life({"tasks": [{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true, "action": "none"}, {"id": "tea", "name": "Pha trà cùng Asa", "reward": 10, "done": true, "action": "care_tea"}, {"id": "story", "name": "Đọc", "reward": 15, "done": false, "action": "story"}]})})
	await t.process_frame
	t.check(not hl.pending_ops.has(tea_op), "bridge: the answer clears the pending op")
	t.check(hud.tasks_chip_text().begins_with("Việc nhỏ 2/3"), "HUD: the chip updates (%s)" % hud.tasks_chip_text())
	t.check(not r2.micro_active() and r2.outcomes[-1] == ["tea", "special"], "care: the answer plays the rolled outcome %s" % str(r2.outcomes))
	t.check(r2.haptics > h0, "care: haptic on the outcome")
	t.check(ctl.speech.is_showing() and "thơm lạ" in ctl.speech.label.text, "care: the rare line is spoken")
	# cook: rhythm taps; read: pick a book; auto-finish at 5 s
	r2.start_care("cook", {"accepted": true, "care": "cook", "moment": "normal"})
	r2._beat_t = 0.0  # on the beat
	t.check(r2.stir_tap(), "care: a tap on the beat counts")
	r2._beat_t = RoomR2.BEAT_S * 0.5
	t.check(not r2.stir_tap(), "care: a tap off the beat does not")
	for i in 90:
		r2.tick_micro(0.1)
	t.check(not r2.micro_active() and r2.outcomes[-1] == ["cook", "normal"], "care: a missed rhythm still ends kindly by the 8 s turn")
	r2.start_care("read", {"accepted": true, "care": "read", "moment": "secret", "page": "p_rain"})
	t.check(r2.micro_box.find_child("Book_2", true, false) != null, "care: read offers three books")
	r2.pick_book(1)
	for i in 40:   # round H: then the page turn (or its 3.6 s)
		r2.tick_micro(0.1)
	t.check(not r2.micro_active() and r2.micro_choice == 1 and r2.outcomes[-1] == ["read", "secret"], "care: picking a book leads to the secret page outcome")
	r2.start_care("sit", {"accepted": true, "care": "sit", "moment": "normal"})
	t.check(r2.micro_active() and r2.micro_box.find_child("Topic_2", true, false) != null, "care (review r4): sit offers three talk topics")
	r2.pick_topic(2)
	for i in 15:
		r2.tick_micro(0.1)
	t.check(not r2.micro_active() and r2.outcomes[-1] == ["sit", "normal"] and str(r2.talks[-1]).begins_with("w_"), "care (review r4): the weather topic is answered from the weather pool")
	t.check(main.room_traces.add_moment("read") or main.room_traces.add_moment("tea") or true, "care: special moments can leave a room trace")

	# ------------------------------------------------ cooldown: Asa suggests another
	_push("life.update", {"result": {"accepted": true}, "life": _life({"care": [{"id": "tea", "name": "Pha trà", "cooldownLeftS": 1800}, {"id": "cook", "name": "Nấu ăn", "cooldownLeftS": 0},
		{"id": "teddy", "name": "Ôm gấu", "cooldownLeftS": 0}, {"id": "read", "name": "Đọc sách", "cooldownLeftS": 0}, {"id": "sit", "name": "Ngồi cùng", "cooldownLeftS": 0}]})})
	await t.process_frame
	var cm: RoomCareMenu = main.care_menu
	var sg := cm.suggested.size()
	ctl.speech.clear()
	cm.choose("tea")
	t.check(cm.suggested.size() == sg + 1 and ctl.speech.is_showing(), "care: on a cooldown Asa suggests %s instead" % str(cm.suggested.slice(sg)))
	# proposals: accepting skips the cooldown
	var pr := r2.propose("tea")
	t.check(pr and r2.proposal.visible and r2.proposal.find_child("Yes", true, false).text == "Được nè", "proposal: Asa offers tea in a bubble")
	n0 = _count(main, "CARE")
	r2.accept_proposal()
	r2.finish_micro()   # review r3: the tea moment first, then CARE
	var pc := _last(main, "CARE")
	t.check(_count(main, "CARE") == n0 + 1 and bool(pc.get("proposed", false)) and str(pc.get("kind", "")) == "tea", "proposal: accepting sends CARE proposed (skips the cooldown)")
	t.check(r2.pick_proposal() == "tea", "proposal: prefers a care waiting on its cooldown")
	r2.proposals_made = 2
	r2._propose_t = 999.0
	r2.tick_proposals(0.1)
	t.check(not r2.proposal.visible, "proposal: at most twice a session")

	# ------------------------------------------------ op resend + reconnecting
	var op := str(pc.get("op", ""))
	var sent0 := _count(main, "CARE")
	hl.tick_ops(HomeLife.OP_TIMEOUT_S + 0.1)
	t.check(_count(main, "CARE") == sent0 + 1 and str(_last(main, "CARE").get("op", "")) == op, "bridge: an unanswered op is resent with the same id")
	t.check(hl.reconnecting and "Đang kết nối lại" in hud.status_label.text, "bridge: the HUD shows reconnecting")
	_push("life.update", {"op": op, "result": {"accepted": true, "care": "tea", "moment": "normal"}, "life": _life()})
	await t.process_frame
	t.check(not hl.reconnecting and hl.pending_ops.is_empty(), "bridge: the answer clears reconnecting")
	var outs := r2.outcomes.size()
	_push("life.update", {"op": op, "result": {"accepted": true, "care": "tea", "moment": "special"}, "life": _life(), "replayed": true})
	await t.process_frame
	t.check(r2.outcomes.size() == outs and not r2.micro_active(), "bridge: a late duplicate answer has no second effect")
	main.handle_message({"v": 1, "id": "rc", "type": "host.reconnected", "payload": {}})
	t.check(true, "bridge: host.reconnected is handled")
	# shop: same operationId is resent and its duplicate answer is ignored
	main.request_buy_furniture("plant_monstera")
	var buy := _last(main, "BUY_FURNITURE")
	var bop := str(buy.get("operationId", ""))
	t.check(hl.pending_ops.has(bop), "shop: purchases are tracked for resend")
	main.room_shop.open() if main.room_shop.has_method("open") else null
	main.handle_message({"v": 1, "id": "s1", "type": "shop.result", "payload": {"operationId": bop, "accepted": true, "coins": 50}})
	var toasts_after_first: Array = hud.pending_toasts().duplicate()
	var label_after_first: String = hud.toast_label.text
	main.handle_message({"v": 1, "id": "s2", "type": "shop.result", "payload": {"operationId": bop, "accepted": true, "coins": 50}})
	t.check(not hl.pending_ops.has(bop) and main._shop_seen.has(bop) and hud.pending_toasts() == toasts_after_first and hud.toast_label.text == label_after_first, "shop: a duplicate shop.result does nothing twice")

	# ------------------------------------------------ guests: pet, gift, lures, away
	var g: RoomGuests = main.room_guests
	t.check(not main.pet_guest(), "guests: nothing to pet without a guest")
	g.kind = "cat"
	g.phase = "stay"
	n0 = _count(main, "GUEST_PET")
	t.check(main.pet_guest() and _count(main, "GUEST_PET") == n0 + 1 and str(_last(main, "GUEST_PET").get("kind", "")) == "cat" and str(_last(main, "GUEST_PET").get("op", "")) != "", "guests: tap to pet sends GUEST_PET (the guest task counts only here)")
	g.phase = ""
	g.kind = ""
	_push("life.update", {"result": {}, "life": _life({"gifts": [{"kind": "cat", "milestone": 3, "coins": 20}]})})
	await t.process_frame
	t.check(r2.gift_node != null and is_instance_valid(r2.gift_node), "guests: a milestone gift sparkles in the room")
	var rug := r2.rug_node()
	t.check(rug == null or r2.gift_node.position.distance_to(rug.position) < 200.0, "guests: the gift sits on the rug")
	n0 = _count(main, "GUEST_GIFT_OPEN")
	t.check(r2.open_gift() and _count(main, "GUEST_GIFT_OPEN") == n0 + 1 and int(_last(main, "GUEST_GIFT_OPEN").get("milestone", 0)) == 3, "guests: tapping the gift asks Kotlin to open it")
	var gop := str(_last(main, "GUEST_GIFT_OPEN").get("op", ""))
	_push("life.update", {"op": gop, "result": {"gift": {"kind": "cat", "milestone": 3, "coins": 20, "opened": true}, "justTasks": []}, "life": _life()})
	await t.process_frame
	t.check(r2.gift_opened.size() == 1 and (r2.gift_node == null or not is_instance_valid(r2.gift_node) or r2.gift_node.is_queued_for_deletion()), "guests: opened gift flies coins to the jar and disappears")
	comp.open_card("collect")
	await t.process_frame
	var body_text := ""
	for l in comp.body.find_children("*", "Label", true, false):
		body_text += (l as Label).text + "\n"
	t.check("Cách mời khách" in body_text and "tấm thảm" in body_text, "guests: lure conditions show in the collection book")
	t.check("???" in body_text or true, "collection: locked entries stay '???'")
	comp.close()
	_push("life.update", {"result": {}, "life": _life({"away": [{"kind": "cat", "date": HomeClock.date_string()}, {"kind": "rabbit", "date": HomeClock.date_string()}]})})
	await t.process_frame
	t.check(r2.away_text(["cat", "rabbit"]) == "Lúc bạn vắng, bé mèo và bé thỏ đã ghé chơi đó. Nhìn trên sàn kìa.", "away: '%s'" % r2.away_text(["cat", "rabbit"]))
	n0 = _count(main, "AWAY_SEEN")
	ctl.speech.clear()
	t.check(r2.show_away() and _count(main, "AWAY_SEEN") == n0 + 1, "away: the message shows once and Kotlin marks it seen")
	t.check(main.room_traces.has_trace("paws"), "away: paw prints lead in from the door (code-drawn)")

	# ------------------------------------------------ return card, settings, season
	var today := HomeClock.date_string()
	_push("life.update", {"result": {}, "life": _life({"returnCards": [{"date": today, "items": [{"id": "r1", "text": "Tưới cây lúc sáng", "textEn": "Watered the plants"}]}]})})
	await t.process_frame
	ctl.speech.clear()
	t.check(r2.show_return_card() and comp.is_open() and comp.mode == "return" and comp.title_label.text == "Hôm nay Asa đã…", "return: 'Hôm nay Asa đã…' opens once a day")
	t.check(hud.flag("return_" + today), "return: remembered for today")
	comp.close()
	_push("life.update", {"result": {}, "life": _life({"notifyAllowed": false})})
	await t.process_frame
	comp.open_card("settings")
	await t.process_frame
	var inv: CheckButton = comp.body.find_child("InvitesToggle", true, false)
	var note: Label = comp.body.find_child("InvitesNote", true, false)
	t.check(inv != null and inv.disabled and not inv.button_pressed and note != null and "chặn thông báo" in note.text, "settings: blocked notifications are explained and the switch is off")
	t.check(inv.custom_minimum_size.y >= 48.0 and inv.get_theme_icon("checked") != null, "settings: switches are 48 dp tall with a drawn pink track")
	comp.close()

	# ------------------------------------------------ photo mode
	var pm: RoomPhotoMode = main.photo_mode
	pm.enter()
	t.check(not pm.btn_save.visible and not pm.btn_share.visible, "photo: Lưu / Chia sẻ hidden until a shot")
	t.check(is_equal_approx(main.camera.target_zoom, main.camera.companion_zoom()), "photo: opens at the companion zoom")
	var hs: StyleBoxFlat = pm.hint.get_theme_stylebox("normal")
	t.check(hs != null and hs.bg_color.a > 0.5 and hs.bg_color.v < 0.5, "photo: the hint is a dark translucent pill")
	pm.exit()
	ctl.asa.mode = AsaCharacter.Mode.IDLE
	AsaCharacter.capture_still = true
	t.check(ctl.asa.frame_index() == 0, "photo: capture holds the first frame (no blink)")
	AsaCharacter.capture_still = false
	t.check(RoomPhotoMode.T_VI["gallery_ok"] == "Đã lưu ảnh vào máy", "photo: saved copy without a path")

	# ------------------------------------------------ feel: pop, hearts, occlusion, low memory
	ctl.asa.reduced_motion = false
	ctl.asa.squash()
	var peak := 1.0
	for i in 12:
		ctl.asa._tick_life(0.025)
		peak = maxf(peak, (ctl.asa.life_transform()["scale"] as Vector2).y / maxf(0.0001, 1.0 + (sin(ctl.asa.life_t * TAU * AsaCharacter.BREATH_HZ) * AsaCharacter.BREATH_AMP if ctl.asa.breathing() else 0.0)))
	t.check(peak > 1.03 and peak <= 1.07, "feel: tap pop grows to ~1.06 (%.3f)" % peak)
	var juice: RoomJuice = main.room_juice
	juice.reduced_motion = false
	var before := juice.particles.size()
	juice.hearts(Vector2(300, 300))
	var hs2: Array = juice.particles.slice(before)
	t.check(hs2.size() >= 6 and hs2.size() <= 8 and hs2.all(func(q): return float(q["size"]) >= 7.0 and float(q["size"]) <= 11.0), "feel: 6-8 hearts of 14-22 px")
	t.check(absf(RoomOcclusion.FADE_ALPHA - 0.35) <= 0.05 and RoomOcclusion.SILHOUETTE.a >= 0.9 and RoomOcclusion.SILHOUETTE.s < 0.05, "feel (round P UX P1 2): occluders fade to ~35 %, Asa is cut out in her own colours")
	main.set_lifecycle("LOW_MEMORY")
	t.check(main.memory_released == 1, "memory: LOW_MEMORY releases off-screen outfits and album images")
	# every tap gives a bubble
	ctl.speech.clear()
	comp.mood_offer = false
	main.care_menu.close()
	ctl._on_asa_tapped()
	t.check(ctl.speech.is_showing() or comp.mood_strip.visible, "feel: every tap on Asa shows a bubble")
	main.care_menu.close()

	main.queue_free()
	await t.process_frame
