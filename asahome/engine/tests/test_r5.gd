## Round E: pacing / memory / wish / guests (GAME), toast + modal + dock + contrast + zoom (UX),
## handshake resend + texture prefetch / byte budget (TECH), and the approved P8 guest sheets
## (per-clip fps, per-strip frame counts, one-shot pet, mirrored W/N, v6-style manifests).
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

func _count_type(main, type: String) -> int:
	var n := 0
	for x in main.client.sent:
		var d = JSON.parse_string(x)
		if typeof(d) == TYPE_DICTIONARY and str(d.get("type", "")) == type:
			n += 1
	return n

static func _lum(c: Color) -> float:
	var f := func(v: float) -> float: return v / 12.92 if v <= 0.03928 else pow((v + 0.055) / 1.055, 2.4)
	return 0.2126 * f.call(c.r) + 0.7152 * f.call(c.g) + 0.0722 * f.call(c.b)

static func contrast(a: Color, b: Color) -> float:
	var la := _lum(a)
	var lb := _lum(b)
	return (maxf(la, lb) + 0.05) / (minf(la, lb) + 0.05)

## A v6-style ("guests" map) manifest in user:// with plain PNG strips; sleep_E has 6 frames,
## sleep_S only 4 (a direction with fewer frames), the strip name says 8 for idle_S but it is 6 wide.
func _write_v6(dir: String) -> String:
	DirAccess.make_dir_recursive_absolute(dir)
	var strips := {"idle_E": 8, "idle_S": 6, "sleep_E": 6, "sleep_S": 4, "pet_E": 8, "walk_E": 8, "walk_S": 8}
	var g := {}
	for kk in strips:
		var key := str(kk)
		var n: int = strips[kk]
		var img := Image.create(144 * n, 144, false, Image.FORMAT_RGBA8)
		img.fill(Color(1, 1, 1, 1))
		var file := "guest_puppy_%s_%s_%df_144.png" % [key.get_slice("_", 0), key.get_slice("_", 1), 8 if key == "idle_S" else n]
		img.save_png(dir.path_join(file))
		var a: String = key.get_slice("_", 0)
		g[key] = {"file": file, "frames": 8 if key == "idle_S" else n, "fps": {"walk": 10, "idle": 4, "sleep": 3, "pet": 8}[a], "loop": a != "pet", "footAnchor": [72, 128]}
	var m := {"spec": "asahome-guest-sheets/1", "cell": [144, 144], "footAnchor": [72, 128], "displayScale": 1.0, "guests": {"puppy": g}}
	var p := dir.path_join("guest_sheets_v6.json")
	var f := FileAccess.open(p, FileAccess.WRITE)
	f.store_string(JSON.stringify(m))
	f.close()
	return p

func run(t) -> void:
	# ------------------------------------------------ guest sheets (approved P8 v4: cat, rabbit, bird)
	var gs := GuestSheets.new().load_from()
	t.check(gs.has_kind("cat") and gs.has_kind("rabbit") and gs.has_kind("bird"), "sheets: cat, rabbit and bird load from the shipped manifest")
	t.check(gs.has_kind("puppy") and gs.has_kind("hamster") and not gs.has_kind("squirrel"), "sheets: puppy + hamster ship (round F), the squirrel is not shipped (code-drawn fallback)")
	var idle: Dictionary = gs.strip_for("cat", "idle", "S")["strip"]
	var sleep: Dictionary = gs.strip_for("cat", "sleep", "S")["strip"]
	var pet: Dictionary = gs.strip_for("cat", "pet", "E")["strip"]
	var walk: Dictionary = gs.strip_for("cat", "walk", "E")["strip"]
	t.check(is_equal_approx(float(idle["fps"]), 4.0) and is_equal_approx(float(sleep["fps"]), 3.0) and is_equal_approx(float(pet["fps"]), 8.0) and is_equal_approx(float(walk["fps"]), 10.0),
		"fps: each clip keeps the manifest fps (idle 4, sleep 3, pet 8, walk 10)")
	# reviewer bug: every clip ran at 8 fps; idle at 0.5 s must be frame 2 (4 fps), not 4
	t.check(GuestSheets.frame_at(idle, 0.5) == 2, "fps: idle at 0.5 s shows frame 2 at 4 fps (was 4 at a fixed 8 fps)")
	t.check(GuestSheets.frame_at(sleep, 1.0) == 3 % int(sleep["frames"]), "fps: sleep at 1 s shows frame 3 at 3 fps")
	t.check(int(sleep["frames"]) == int(sleep["tex"].get_width() / 144), "frames: the sleep strip's own frame count (%d)" % int(sleep["frames"]))
	t.check(not bool(pet["loop"]) and GuestSheets.frame_at(pet, 5.0) == int(pet["frames"]) - 1, "pet: plays once and holds its last frame")
	t.check(is_equal_approx(GuestSheets.duration(pet), float(pet["frames"]) / 8.0), "pet: lasts frames / fps")
	var wf := GuestSheets.walk_fps(int(walk["frames"]), float(walk["fps"]), RoomGuests.WALK_TIME)
	t.check(is_equal_approx(fmod(RoomGuests.WALK_TIME * wf, float(walk["frames"])), 0.0) or absf(fmod(RoomGuests.WALK_TIME * wf, float(walk["frames"])) - float(walk["frames"])) < 0.01,
		"walk: whole loops over WALK_TIME (%.2f fps)" % wf)
	var w_sel: Dictionary = gs.strip_for("cat", "walk", "W")
	var n_sel: Dictionary = gs.strip_for("cat", "idle", "N")
	t.check(GuestSheets.MIRROR_WN and bool(w_sel["flip"]) and str(w_sel["dir"]) == "E" and bool(n_sel["flip"]) and str(n_sel["dir"]) == "S", "mirror: W = E flipped, N = S flipped")
	gs.mirror_wn = false
	t.check(not bool(gs.strip_for("cat", "walk", "W")["flip"]), "mirror: the flag is reversible")
	gs.mirror_wn = true

	# v6-style manifest (puppy not approved: loader only)
	var v6 := GuestSheets.new().load_from(_write_v6(OS.get_user_data_dir().path_join("r5_v6")))
	t.check(v6.has_kind("puppy") and v6.has_anim("puppy", "sleep"), "v6: a 'guests' map manifest loads")
	t.check(int(v6.sheets["puppy"]["sleep"]["E"]["frames"]) == 6 and int(v6.sheets["puppy"]["sleep"]["S"]["frames"]) == 4, "v6: a direction may have fewer frames (6 / 4)")
	t.check(int(v6.sheets["puppy"]["idle"]["S"]["frames"]) == 6, "v6: frames follow the strip width when the name disagrees")
	t.check(GuestSheets.frame_at(v6.sheets["puppy"]["sleep"]["S"], 2.0) == 2 and GuestSheets.frame_at(v6.sheets["puppy"]["sleep"]["E"], 2.0) == 0, "v6: each strip loops over its own frames (3 fps)")
	t.check(not bool(v6.sheets["puppy"]["pet"]["E"]["loop"]), "v6: pet is a one-shot")

	# ------------------------------------------------ the room
	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	main.hello_received = false
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": true, "authoritative": "kotlin", "coins": 100,
		"nowEpochMs": 1795665600000.0, "utcOffsetMinutes": 420})
	main.room_hud._finish_tips()
	var p: Dictionary = DemoScene.starter(930)
	p["clockHour"] = 14
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	_push("scene.load", p)
	await t.process_frame
	await t.process_frame
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	var hud: RoomHud = main.room_hud
	var g: RoomGuests = main.room_guests

	# guests: sheets in the room, per-clip timing in the draw path
	# round F TECH 4: sheets are listed up front and load per kind when that guest arrives
	t.check(g.gs != null and g.gs.known("cat"), "room: RoomGuests draws the approved sheets")
	t.check(main.room_visitor.gs != null and main.room_visitor.gs.known("bird"), "room: the bird uses its sheets")
	g.gs.request("cat", true)
	main.room_visitor.gs.request("bird", true)

	# ------------------------------------------------ pools
	# daily pools (said on an ordinary day); one-off event pools (device toggles, wishes) are exempt
	var daily := ["rain", "morning", "evening", "tap_tea", "tap_plant", "tap_books", "tap_teddy", "tap_bed", "welcome_back",
		"greet_close", "gift_open", "gift_box", "walk_out", "walk_back", "cook", "life_done", "mood_happy", "hobby",
		"streak", "guest_cat_in", "guest_rabbit_in", "guest_bye", "guest_pet", "visitor_bird", "new_bed"]
	var short_pools: Array = []
	for pool in daily:
		var arr: Array = AsaLines.POOLS.get(pool, AsaLinesCtx.POOLS.get(pool, []))
		if AsaLines.POOLS.has(pool) or AsaLinesCtx.POOLS.has(pool):
			if arr.size() < 6:
				short_pools.append("%s:%d" % [pool, arr.size()])
	t.check(short_pools.is_empty(), "pools: every daily pool has 6+ Vietnamese lines (short: %s)" % str(short_pools))
	for k in ["moment_cat", "moment_rabbit", "moment_bird"]:
		t.check(AsaLines.POOLS.has(k) or AsaLinesCtx.POOLS.has(k), "moments: %s lines" % k)

	# ------------------------------------------------ UX: toast cap, handshake card
	var blk: Callable = hud.toast_blocker
	hud.toast_blocker = Callable()
	hud.toast("Một dòng rất dài " .repeat(40), 3.0)
	await t.process_frame
	var tr_rect := hud.toast_rect()
	hud.toast_blocker = blk
	t.check(tr_rect.size.y <= hud.toast_max_h() + 1.0 and tr_rect.size.x > tr_rect.size.y, "toast: measured at its final width and capped (%s)" % str(tr_rect.size))
	main.show_handshake_card()
	t.check(main.handshake_scrim != null and main.handshake_scrim.visible, "handshake: a scrim behind the card")
	t.check(main.handshake_card.find_child("Icon", true, false) != null and main.handshake_card.find_child("Title", true, false) != null, "handshake: icon + title")
	t.check(main.toast_blocked(), "handshake: toasts wait while the card is up")
	main._handshake_finished()
	t.check(not main.handshake_scrim.visible and not main.handshake_card.visible, "handshake: scrim and card go away")

	# TECH: no engine.ready resend after host.hello
	main.handshake_done = false
	main._ready_wait = 0.01
	var r0: int = main.ready_sent
	main.tick_handshake(0.1)
	t.check(main.hello_received and main.ready_sent == r0 and main.ready_skipped >= 1, "handshake: no engine.ready resend once host.hello came")
	main.handshake_done = true

	# ------------------------------------------------ UX: focus rects, bottom-sheet fallback
	var fr: Array = main.focus_rects()
	t.check(fr.size() >= 1 and (fr[0] as Rect2).has_area(), "panels: Asa's screen rect is in the focus rects")
	var occ := hud.occupied_rects()
	t.check(occ.has(fr[0]), "panels: occupied_rects includes Asa")
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var huge := Vector2(vs.x * 0.9, vs.y * 0.5)
	var pp := hud.place_panel((fr[0] as Rect2).position, huge, vs)
	t.check(not Rect2(pp, huge).intersects(fr[0]) or hud.sheet_fallbacks > 0, "panels: a panel never covers Asa (else a bottom sheet)")

	# ------------------------------------------------ UX: modal hides top chips
	main.room_companion.open_card("diary")
	t.check(hud.top_chips_hidden() and hud.status_bar.modulate.a == 0.0, "modal: the top chips step aside under a book")
	main.room_companion.close()
	t.check(not hud.top_chips_hidden() and hud.status_bar.modulate.a == 1.0, "modal: and come back")

	# ------------------------------------------------ UX: dock one row
	for cpd in [1.65, 1.83]:
		ScreenLayout.forced_cpd = cpd
		main.apply_screen_layout()
		await t.process_frame
		t.check(hud.dock_rows() == 1, "dock: one row at cpd %.2f (level %d)" % [cpd, hud.dock_level])
		var ch := hud.btn_collapse.get_global_rect()
		t.check(ch.end.y <= hud.dock_rect().position.y + 4.0, "dock: chevron sits on the dock's top edge at cpd %.2f" % cpd)
	hud.dock_level = 0
	hud._dock_compact(3, hud._dock_base, false)
	t.check(hud.btn_care.text == "" and hud.dock_caption(hud.btn_care) != "" and hud.btn_care.tooltip_text != "", "dock: icons only keeps the caption as tooltip")
	hud._dock_compact(0, hud._dock_base, false)
	t.check(hud.btn_care.text != "", "dock: captions come back")
	ScreenLayout.forced_cpd = 0.0
	main.apply_screen_layout()

	# ------------------------------------------------ UX: contrast, mood chips, back link, zoom
	var cream := Color(1, 0.97, 0.93)
	for c in [RoomHud.OK_GREEN, RoomHud.HEAD_PINK, RoomHud.HEAD_PLUM, RoomHud.WARN_RED, RoomHud.INK, RoomCompanion.MUTED, RoomCompanion.MOOD_LATER_INK]:
		t.check(contrast(c, cream) >= 4.5, "contrast: %s on cream %.1f:1" % [str(c), contrast(c, cream)])
	t.check(contrast(RoomHud.INK, RoomCompanion.MOOD_CHIP) >= 4.5 and contrast(RoomHud.INK, RoomCompanion.MOOD_CHIP_ON) >= 4.5, "contrast: mood chip text")
	t.check(contrast(RoomCompanion.MOOD_CHIP, cream) > 1.08, "mood chips: a touch deeper than the panel")
	var box: VBoxContainer = main.room_companion._mood_box(main.room_companion._t(), true)
	main.room_companion.mood_strip.add_child(box)
	main.room_companion.mood_strip.visible = true
	await t.process_frame
	var widths := {}
	for b in box.get_node("MoodRow").get_children():
		widths[int(round((b as Button).size.x))] = true
	t.check(widths.size() == 1, "mood chips: equal width (%s)" % str(widths.keys()))
	box.queue_free()
	main.room_companion.mood_strip.visible = false
	var cam = main.camera
	t.check(cam.art_scale_at(cam.companion_zoom()) <= IsoCamera.MAX_ART_SCALE + 0.01 or cam.companion_zoom() <= cam.fit_zoom + 0.001, "zoom: the companion view is capped too (%.2f)" % cam.art_scale_at(cam.companion_zoom()))
	t.check(cam.art_scale_at(cam.fit_zoom) <= IsoCamera.MAX_ART_SCALE + 0.01, "zoom: the default view shows Asa at 2x or less (%.2f)" % cam.art_scale_at(cam.fit_zoom))

	# ------------------------------------------------ TECH: texture prefetch / byte budget / perf
	var sp: AsaSpriteSet = ctl.asa.sprites
	sp.pin_outfit(str(ctl.asa.outfit))
	t.check(sp._pinned.size() >= 2, "LRU: the worn outfit's idle + walk strips are pinned (%d)" % sp._pinned.size())
	sp.prefetch_pinned()
	sp.byte_budget = 1
	var cur := AsaSpriteSet.outfit_key(str(ctl.asa.outfit))
	for k in (sp.outfits.get(cur, {}) as Dictionary).keys():
		sp.ensure(sp.outfits[cur][k])
	var pinned_ok := true
	for k in (sp.outfits.get(cur, {}) as Dictionary).keys():
		var c: Dictionary = sp.outfits[cur][k]
		if sp.is_pinned(str(c.get("path", ""))) and c.get("texture") == null:
			pinned_ok = false
	t.check(pinned_ok, "LRU: pinned strips survive a tiny byte budget")
	t.check(AsaSpriteSet.BYTE_BUDGET == 24 * 1024 * 1024, "LRU: 24 MB byte budget")
	sp.byte_budget = AsaSpriteSet.BYTE_BUDGET
	# threaded: the texture stays null until poll(), the last frame is held meanwhile
	sp.threaded = true
	var victim := {}
	for k in (sp.outfits.get(cur, {}) as Dictionary).keys():
		var c: Dictionary = sp.outfits[cur][k]
		if not sp.is_pinned(str(c.get("path", ""))) and str(c.get("path", "")).begins_with("res://"):
			victim = c
	if not victim.is_empty():
		victim["texture"] = null
		sp.ensure(victim)
		var waited := 0
		while sp.pending_count() > 0 and waited < 200:
			sp.poll()
			waited += 1
			await t.process_frame
		t.check(victim.get("texture") != null, "prefetch: a threaded strip arrives via poll()")
	sp.threaded = false
	var perf: Dictionary = main.perf_snapshot()
	t.check(perf.has("stripLoads") and perf.has("stripLoadMsMax") and perf.has("framesOver33"), "perf: stripLoads, stripLoadMsMax, framesOver33")

	main.queue_free()
	await t.process_frame
