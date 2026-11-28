## Round I: one overlay arbiter (one card at a time, fixed slots), guest bar chips, tea gauge,
## guest play, album / shop, rain, and the game items from the 7.2 review.
extends RefCounted

var r7 = load("res://tests/test_r7.gd").new()
var tr

func _boot(t):
	var main = await r7._boot(t)
	tr = r7.tr
	return main

func run(t) -> void:
	var main = await _boot(t)
	await _arbiter(t, main)
	await _guest_bar(t, main)
	await _tea(t, main)
	await _play(t, main)
	await _album(t, main)
	await _ledger(t, main)
	await _life_backoff(t, main)
	await _recap_g4(t, main)
	await _goal_pick(t, main)
	await _art(t, main)
	await _life_fuzz(t, main)
	_guest_cap_in_flight(t)
	_weather_parity(t)
	if main.home_sfx != null:
		main.home_sfx.set_enabled(false)   # no playback left in the mixer at exit (ObjectDB leak check)
	main.queue_free()
	for i in 3:
		await t.process_frame

func _recap_life(main) -> void:
	var l: Dictionary = main.home_life.life.duplicate(true)
	l["recap"] = {"week": "2026-W48", "care": 9, "chapters": 4, "fav": 2, "kinds": ["cat", "bird", "rabbit"], "keepsakes": ["Ấm trà nhỏ"], "line": "Tuần này nhà mình đông vui ghê.", "flag": "recap_2026-W48"}
	var fl: Dictionary = l.get("flags", {}).duplicate()
	fl.erase("recap_2026-W48")
	l["flags"] = fl
	main.home_life.apply(l)

# ---------------------------------------------------------------- UX 1: the overlay arbiter
func _arbiter(t, main) -> void:
	var arb: OverlayArbiter = main.overlay
	var rh = main.room_round_h
	var hud = main.room_hud
	hud.tip_panel.visible = false
	_recap_life(main)
	await t.process_frame
	t.check(arb.may_show("recap"), "UX1 arbiter: nothing else up -> the recap may show (%s)" % arb.last_reason)
	t.check(rh.show_recap() and rh.recap_up(), "UX1: the recap shows")
	await t.process_frame
	var p0: Vector2 = rh.recap_card.position
	var n0: int = rh.places
	for i in 20:   # Asa walks about: the card keeps its one slot (no re-placing every 0.25 s)
		await t.process_frame
	rh._place()
	t.check(rh.recap_card.position == p0 and rh.places == n0, "UX1: the recap keeps ONE fixed slot while open")
	# a seasonal moment (ornament hang): the recap parks, then comes back to the same slot
	arb.season_moment(1.0)
	await t.process_frame
	await t.process_frame
	t.check(not rh.recap_up() and rh.recap_parked and arb.scene_busy() == "season", "UX1: parked during a seasonal moment")
	arb.tick(1.1)
	await t.process_frame
	await t.process_frame
	t.check(rh.recap_up() and rh.recap_card.position == p0, "UX1: back in the same slot after it")
	# camera close-up
	main.guest_cam_on = true
	await t.process_frame
	await t.process_frame
	t.check(not rh.recap_up() and arb.scene_busy() == "close_up", "UX1: parked during a camera close-up")
	main.guest_cam_on = false
	var cam = main.camera
	var comp0: bool = cam.companion
	var z0: float = cam.target_zoom
	cam.companion = false
	cam.target_zoom = cam.fit_zoom * 1.6
	t.check(arb.scene_busy() == "close_up", "UX1: a zoomed-in camera (e.g. the tree close-up) is a close-up")
	cam.target_zoom = z0
	cam.companion = comp0
	# photo mode
	main.photo_mode.active = true
	t.check(arb.scene_busy() == "photo" and not arb.may_show("recap"), "UX1: photo mode holds the recap")
	main.photo_mode.active = false
	await t.process_frame
	await t.process_frame
	t.check(rh.recap_up(), "UX1: the recap returns when the scene is free")
	# one card at a time: a tip (higher) hides the recap
	hud.tip_panel.visible = true
	await t.process_frame
	await t.process_frame
	t.check(not rh.recap_up() and arb.last_reason.begins_with("showing:tip"), "UX1: one card at a time (the tip wins)")
	hud.tip_panel.visible = false
	await t.process_frame
	await t.process_frame
	t.check(rh.recap_up() and rh.recap_card.position == p0, "UX1: ... and the recap returns to its slot")
	# priority: a higher card that wants the screen holds the lower one back
	arb.want("play", true)
	t.check(not arb.may_show("recap") and arb.last_reason == "waiting:play", "UX1: a waiting higher card keeps the lower one back")
	arb.want("play", false)
	t.check(OverlayArbiter.PRIORITY["tip"] > OverlayArbiter.PRIORITY["sheet"] and OverlayArbiter.PRIORITY["story"] > OverlayArbiter.PRIORITY["recap"], "UX1: priorities tip > sheet > ... > story > recap")
	rh.close_recap()
	t.check(not arb.has_slot("recap"), "UX1: closing frees the slot")
	await t.process_frame

# ---------------------------------------------------------------- UX 2: labelled pill chips + a tail
func _guest_bar(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	var opts := [{"id": "fish", "name": "cá khô", "nameEn": "dried fish"}, {"id": "millet", "name": "hạt kê", "nameEn": "millet"}, {"id": "bone", "name": "bánh xương", "nameEn": "bone biscuit"}]
	main.home_life.life["treats"] = [{"kind": "cat", "hint": "", "visits": 4, "moments": 1, "talkOpen": false, "options": opts}]
	rf._guest_done = {}
	rf._stay_key = ""
	g.arrive("cat")
	g.phase = "stay"
	g.pos = g._to
	g._t = 0.0
	g._stay = 60.0
	main.room_hud.tip_panel.visible = false
	main.camera.enter_overview()
	main.camera._snap()
	for i in 6:
		await t.process_frame
	rf._bar_kind = ""
	rf._tick_guest_bar()
	await t.process_frame
	rf._tick_guest_bar()
	t.check(rf.guest_bar_up(), "UX2: the bar shows")
	var font: Font = ThemeDB.fallback_font
	var all_ok := true
	var names: Array = []
	for row in ["Treats", "Acts"]:
		for b in rf.guest_bar.get_node(row).get_children():
			var btn := b as Button
			var fs: int = btn.get_theme_font_size("font_size")
			var tw: float = btn.get_theme_font("font").get_string_size(btn.text, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x
			names.append(btn.text)
			if btn.text_overrun_behavior != TextServer.OVERRUN_NO_TRIMMING or btn.size.x < tw + ScreenLayout.dp(24) or btn.text == "":
				all_ok = false
	t.check(all_ok, "UX2: every chip shows its whole label (%s)" % str(names))
	var sb = (rf.guest_bar.get_node("Acts/Sit") as Button).get_theme_stylebox("normal")
	t.check(sb is StyleBoxFlat and (sb as StyleBoxFlat).corner_radius_top_left >= int(ScreenLayout.touch(48) * 0.5) - 1, "UX2: pill chips")
	# review round J U3 replaced the anchored bar + tail: one fixed bottom-left spot, no tail
	t.check(not rf.bar_tail_shown() and rf.guest_bar_side == "dock", "round J U3: the bar is docked (no tail)")
	g.leave() if g.has_method("leave") else null
	g.phase = "idle"
	rf._tick_guest_bar()

# ---------------------------------------------------------------- UX 3: tea gauge
func _tea(t, main) -> void:
	var r2 = main.room_r2
	var hud = main.room_hud
	hud.tip_panel.visible = false
	if main.room_guests.phase != "idle":
		main.room_guests.leave()
		for i in 200:
			main.room_guests.step(0.05)
	var before: String = hud.status_label.text
	t.check(r2.begin_micro("tea"), "UX3: tea starts")
	r2.tick_micro(0.05)
	await t.process_frame
	t.check(hud.status_label.text == "Asa đang pha trà", "UX3: the status says 'Asa đang pha trà' (%s)" % hud.status_label.text)
	r2.gauge.queue_redraw()
	await t.process_frame
	var g: Rect2 = r2.tea_band
	t.check(r2.cup_rim_pale and g.has_area(), "UX3: a pale rim (no pink band) and a soft tolerance band")
	t.check(g.size.y > 0.0 and g.size.y < r2.gauge.size.y * 0.5, "UX3: the band is around the line, not the whole cup (%s)" % g)
	r2.cancel_micro()
	r2.tick_micro(0.05)
	await t.process_frame
	t.check(hud.status_override == "" and hud.status_label.text != "Asa đang pha trà", "UX3: the usual status returns (%s / %s)" % [hud.status_label.text, before])

# ---------------------------------------------------------------- UX 4 + G1: guest play
func _play(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	var ctl = main.asa_controller()
	main.home_life.life["treats"] = [{"kind": "cat", "hint": "", "visits": 4, "moments": 1, "talkOpen": false, "options": []}]
	rf._guest_done = {}
	rf._stay_key = ""
	g.arrive("cat")
	g.phase = "stay"
	g.pos = g._to
	g._t = 0.0
	g._stay = 60.0
	main.room_hud.tip_panel.visible = false
	ctl.asa.stop()
	ctl.speech.say("Bé mèo cuộn tròn ngủ cạnh Asa rồi.", ctl.asa)
	t.check(rf.play_with_guest() and rf.play_up(), "UX4: the play starts")
	t.check(not ctl.speech.is_showing(), "UX4: the old line ('cuộn tròn ngủ') is gone during the game")
	t.check(main.quiet_mode() and main.toast_blocked(), "UX4: toasts and ambient bubbles wait during the play")
	t.check(not main.guest_cam_on and rf.play_prop != null, "round J U1: in the room (world prop), not a close-up")
	rf.play.hold = false
	t.check(rf.asa_faced != "" and (ctl.asa.facing == rf.asa_faced or ctl.asa.mode != AsaCharacter.Mode.IDLE), "UX4: Asa turns toward the guest (%s)" % rf.asa_faced)
	t.check(main.overlay.showing().has("play"), "UX4: the arbiter knows the play is up")
	# round O tech P1: explicit ticks only: the play's own _process (real frame delta) is paused while
	# the clock is set, so a slow frame under load cannot carry it past the moment
	rf.play.set_process(false)
	rf.play.tick(rf.play.land_s - rf.play.t)
	rf.play.gauge.queue_redraw()
	await t.process_frame
	var glow_now: float = rf.play.glow_at(rf.play.t)
	t.check(rf.play.ring_glow > 0.9 and glow_now > 0.9 and rf.play.glow_at(rf.play.land_s + 1.0) < 0.1, "UX4: the target ring glows at the moment (%.2f drawn, %.2f at t, none 1 s later)" % [rf.play.ring_glow, glow_now])
	rf.play.set_process(true)
	var pr: Rect2 = rf.play.get_global_rect()
	var gr: Rect2 = g.screen_rect()
	t.check(pr.get_center().distance_to(gr.get_center()) < maxf(rf._view().x, rf._view().y) * 0.6, "UX4: the gauge sits near the guest")
	t.check(rf.play.tap(), "UX4: the tap at the seeded land time is good")
	for i in 12:
		rf.play.tick(0.1)
	t.check(not rf.play_up() and not main.quiet_mode(), "UX4: after the play the room talks again")
	# G1: seeded timing
	var lands := {}
	var beats := {}
	var ok := true
	for s in 40:
		var gp := GuestPlay.make("puppy", s * 7919)
		lands[gp.land_s] = true
		beats[gp.beat_s] = true
		if gp.land_s < 1.099 or gp.land_s > 1.901 or gp.beat_s < 0.499 or gp.beat_s > 0.701:
			ok = false
		gp.free()
	t.check(ok and lands.size() >= 10 and beats.size() >= 6, "G1: LAND_S 1.1-1.9 s and the beat 0.5-0.7 s vary by seed (%d / %d)" % [lands.size(), beats.size()])
	var src := FileAccess.get_file_as_string("res://room/guest_play.gd")
	t.check(not src.contains("2.0 * z))") and not src.contains("maxf(1.0, 2.5 * z)"), "UX4: no stroke under 3 dp in the play")
	g.phase = "idle"
	rf._tick_guest_bar()

# ---------------------------------------------------------------- G2 clue, G3 album, UX 5 album / shop
func _six_treats() -> Array:
	var out: Array = []
	var names := {"cat": "Bé mèo", "rabbit": "Bé thỏ", "bird": "Bạn chim", "puppy": "Cún con", "hamster": "Bé hamster", "squirrel": "Bé sóc"}
	var i := 0
	for k in names.keys():
		out.append({"kind": k, "name": names[k], "nameEn": k, "hint": "%s: Món gì nhỏ xíu?" % names[k], "clue": "Món gì đến từ biển, thơm thơm mằn mặn?",
			"visits": [11, 0, 3, 0, 26, 0][i], "playGreats": 0, "moments": 1, "momentAt": [3, 10, 25],
			"souvenirs": [{"id": "sv_%s_a" % k, "name": "Quà A", "nameEn": "A", "got": i == 0}, {"id": "sv_%s_b" % k, "name": "Quà B", "nameEn": "B", "got": false}],
			"options": [{"id": "fish", "name": "cá khô", "nameEn": "dried fish"}]})
		i += 1
	return out

func _album(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	var ctl = main.asa_controller()
	main.home_life.life["treats"] = _six_treats()
	# G2: the guest sniffs and Asa says the riddle when the bar first shows for a stay
	rf._stay_key = ""
	g.arrive("cat")
	g.phase = "stay"
	g.pos = g._to
	g._t = 0.0
	g._stay = 60.0
	main.room_hud.tip_panel.visible = false
	ctl.speech.clear()
	var s0: int = rf.sniffs
	rf._tick_guest_bar()
	t.check(rf.sniffs == s0 + 1 and not rf.clues_said.is_empty() and rf.clues_said.back()[1].begins_with("Món gì"), "G2: the guest sniffs and Asa says a riddle, not the answer (%s)" % str(rf.clues_said))
	rf._tick_guest_bar()
	t.check(rf.sniffs == s0 + 1, "G2: once per stay")
	g.phase = "idle"
	rf._tick_guest_bar()
	# G3 + UX5: the album
	var comp = main.room_companion
	comp.open_card("album")
	await t.process_frame
	await t.process_frame
	var ga: Node = comp.body.find_child("GuestAlbum", true, false)
	t.check(ga != null and ga.get_child_count() == 6, "G3: the album has all 6 species (%d)" % (ga.get_child_count() if ga != null else -1))
	if ga != null:
		var cat: Node = ga.get_node("Species_cat")
		var mom: GridContainer = cat.find_child("Moments", true, false)   # round J U2: inside a CenterContainer
		t.check(mom.columns == RoomCompanion.ALBUM_COLS, "UX5: thumbnails per row (round L UX P2 4: 3)")
		var filled := 0
		var locked := 0
		for i in 3:
			var tile: Node = mom.get_child(i)
			if tile.find_child("Locked", true, false) == null:
				filled += 1
			else:
				locked += 1
		t.check(filled == 2 and locked == 1, "G3: cat at 11 visits: moments 3 and 10 filled, 25 locked (%d / %d)" % [filled, locked])
		t.check(mom.get_child_count() == 5, "G3: plus its 2 souvenirs")
		var tile0: Control = mom.get_child(0)
		t.check(tile0.get_combined_minimum_size().x >= ScreenLayout.dp(96) - 0.5, "UX5: thumbnails about 96 dp (%.0f)" % tile0.get_combined_minimum_size().x)
	t.check(int(comp.album_counted[1]) > 0 and int(comp.album_counted[0]) > 0, "UX5: the album count is not 0/0 (%s)" % str(comp.album_counted))
	var hint: Label = comp.body.find_child("WeekHints", true, false)
	var names_ok := hint != null
	for n in ["Bé mèo", "Bé thỏ", "Bạn chim", "Cún con", "Bé hamster", "Bé sóc"]:
		if hint == null or not hint.text.contains(n):
			names_ok = false
	t.check(names_ok, "G3: the hint list names all 6 species")
	t.check(comp.body.find_child("BottomPad", true, false) != null and comp.body.get_child(comp.body.get_child_count() - 1).name == "BottomPad", "UX5: bottom padding under the hint line")
	await t.process_frame
	t.check(main.room_hud.sheet_open and main.room_hud.dock.modulate.a < 0.02, "UX5: the dock hides under the album sheet")
	comp.close()
	await t.process_frame
	await t.process_frame
	t.check(not main.room_hud.sheet_open and main.room_hud.dock.modulate.a > 0.98, "UX5: and comes back")
	# shop: full dimmer, no chip cut by the edge
	var shop = main.room_shop
	var items: Array = []
	for i in 14:
		items.append({"furnitureId": "decor_plant_%d" % i, "name": "Chậu cây %d" % i, "category": ["DECOR", "PLANT", "RUG", "LIGHT", "BED", "SEATING", "WALL"][i % 7], "price": 100 + i * 50, "unlocked": true, "owned": 0})
	shop.set_items(items)
	shop.open()
	for i in 4:
		await t.process_frame
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	t.check(shop.dimmer.get_global_rect().position.is_equal_approx(Vector2.ZERO) and shop.dimmer.size.x >= vs.x - 1.0 and shop.dimmer.size.y >= vs.y - 1.0, "UX5: the shop dimmer covers the full view (%s)" % shop.dimmer.get_global_rect())
	t.check(shop.clipped_chips().is_empty(), "UX5: no tab is cut by the edge (%s)" % str(shop.clipped_chips()))
	t.check(main.room_hud.dock.modulate.a < 0.02, "UX5: the dock hides under the shop")
	shop.close()
	await t.process_frame

# ---------------------------------------------------------------- TECH 1: in-flight bytes count
func _guest_cap_in_flight(t) -> void:
	GuestSheets.drain_all()
	GuestSheets.resident = {}
	var a := GuestSheets.new().load_from(GuestSheets.PATH, true)
	var b := GuestSheets.new().load_from(GuestSheets.PATH, true)
	var k1 := "cat" if a.known("cat") else "rabbit"
	var k2 := "bird"
	a.request(k1)   # threaded: nothing resident yet, only in flight
	var fly := GuestSheets.in_flight_bytes(k2)
	t.check(not a.pending.is_empty() and fly > 0 and GuestSheets.shared_bytes() == 0, "T1: %s is loading threaded (%d B in flight)" % [k1, fly])
	b.request(k2)   # threaded too: must wait, the in-flight bytes count toward the cap
	t.check(b.deferred.has(k2) and b.pending.is_empty(), "T1: the second species waits while the first is still in flight")
	a.finish(k1)
	t.check(GuestSheets.in_flight_bytes() == 0 and GuestSheets.shared_bytes() > 0, "T1: a fetch moves the bytes from in flight to resident")
	a.release(k1)
	b.poll()
	t.check(not b.deferred.has(k2), "T1: it starts once the first leaves")
	b.finish(k2)
	t.check(GuestSheets.shared_bytes() > 0 and GuestSheets.shared_bytes() <= GuestSheets.GUEST_CAP_BYTES, "T1: never both over the cap (%d B)" % GuestSheets.shared_bytes())
	b.release(k2)
	GuestSheets.drain_all()
	t.check(GuestSheets.shared_bytes() == 0 and GuestSheets.in_flight_bytes() == 0, "T1: all released, nothing in flight")

# ---------------------------------------------------------------- TECH 3: ledger forget + seasonal
func _ledger(t, main) -> void:
	var r := TextureLedger.report()
	var sum := 0
	for k in TextureLedger.KINDS:
		sum += int(r[k])
	t.check(r.has("seasonal") and int(r["total"]) == sum, "T3: the ledger has a seasonal category in the total %s" % [r])
	# forget(): a shared path needs every holder to forget it
	var img := Image.create(8, 8, false, Image.FORMAT_RGBA8)
	var tex := ImageTexture.create_from_image(img)
	TextureLedger.note("atlas", "res://__t3_probe", tex)
	TextureLedger.note("atlas", "res://__t3_probe", tex)
	TextureLedger.forget("res://__t3_probe")
	t.check(TextureLedger.entries.has("res://__t3_probe"), "T3: a second holder keeps the entry")
	TextureLedger.forget("res://__t3_probe")
	t.check(not TextureLedger.entries.has("res://__t3_probe"), "T3: forget() on the last release drops it")
	# seasonal: the Christmas art is counted while the season shows and forgotten after it
	var df: RoomDecorF = main.room_decor_f
	df.apply_life({"event": {"decor": "xmas"}, "keepsakes": [], "xmas": {"ornaments": 3}})
	await t.process_frame
	var on := TextureLedger.bytes("seasonal")
	t.check(df.art != null and on > 0, "T3: Christmas art counts as seasonal (%d B)" % on)
	df.apply_life({"event": {"decor": ""}, "keepsakes": [], "xmas": {}})
	await t.process_frame
	var xmas_left := 0
	for p in TextureLedger.entries:
		if "/christmas/" in str(p):
			xmas_left += int(TextureLedger.entries[p]["bytes"])
	t.check(df.art == null and xmas_left == 0 and TextureLedger.bytes("seasonal") < on, "T3: the season ends: art released and forgotten (%d B Christmas left)" % xmas_left)
	# budget: over it -> a debug warning (once) and over_budget()
	var keep := TextureLedger.budget_bytes
	TextureLedger.budget_bytes = 1
	t.check(TextureLedger.over_budget() and TextureLedger.check_budget(), "T3: over the total budget is reported")
	TextureLedger.budget_bytes = keep
	t.check(not TextureLedger.over_budget(), "T3: the real budget holds (%d of %d B)" % [int(TextureLedger.report()["total"]), keep])

# ---------------------------------------------------------------- TECH 4: one doubling per attempt
func _life_backoff(t, main) -> void:
	var hl = main.home_life
	hl._life_healed()
	hl._ask_life_resync()
	var s0: int = hl.life_resyncs_sent
	for code in ["life_io", "life_too_big"]:
		hl._life_healed()
		hl._ask_life_resync()
		var w0: float = hl.life_resync_wait
		r7._push("engine.error", {"code": code, "detail": "x"})
		await t.process_frame
		t.check(is_equal_approx(hl.life_resync_wait, w0 * 2.0) and hl.life_resync_inflight, "T4: engine.error %s waits %.0f s" % [code, hl.life_resync_wait])
		hl.tick_life_resync(w0 * 2.0 + 0.1)
		t.check(is_equal_approx(hl.life_resync_wait, w0 * 2.0), "T4: the timer after an error does not double again (%.0f s)" % hl.life_resync_wait)
		hl.tick_life_resync(w0 * 2.0 + 0.1)
		t.check(is_equal_approx(hl.life_resync_wait, w0 * 4.0), "T4: a plain timeout doubles once (%.0f s)" % hl.life_resync_wait)
	t.check(hl.life_resyncs_sent > s0, "T4: it keeps asking")
	hl._life_healed()

# ---------------------------------------------------------------- TECH: fallback weather parity
func _weather_parity(t) -> void:
	var path := ProjectSettings.globalize_path("res://").path_join("../contract/fixtures/weather_parity_v1.json").simplify_path()
	var doc = JSON.parse_string(FileAccess.get_file_as_string(path))
	t.check(doc is Dictionary, "weather: parity fixture readable")
	if not doc is Dictionary:
		return
	var rain := {}
	for d in doc["rain"]:
		rain[str(d)] = true
	var day := RoomGuests._epoch_day(str(doc["from"]))
	var last := RoomGuests._epoch_day(str(doc["to"]))
	var bad: Array = []
	var n := 0
	var summer_rain := 0
	while day <= last:
		var ds := Time.get_date_string_from_unix_time(day * 86400)
		var want := "rain" if rain.has(ds) else "clear"
		if RoomGuests.weather_for(ds) != want:
			bad.append(ds)
		if want == "rain" and RoomGuests.in_rain_season(ds):
			summer_rain += 1
		n += 1
		day += 1
	t.check(bad.is_empty() and n > 400, "weather: the engine fallback matches Kotlin on %d days (June-Sept spells), bad %s" % [n, bad.slice(0, 5)])
	t.check(summer_rain > 20, "weather: rainy spells in the season (%d days)" % summer_rain)

func _sent_local(section: String) -> Array:
	var out: Array = []
	for m in tr.received:
		var d = JSON.parse_string(str(m))
		if d is Dictionary and str(d.get("type", "")) == "event.ui":
			var p: Dictionary = d.get("payload", {})
			if str(p.get("action", "")) == "LOCAL_SET" and str(p.get("section", "")) == section:
				out.append(p)
	return out

# ---------------------------------------------------------------- GAME 4: the recap waits behind a badge
func _recap_g4(t, main) -> void:
	var rh = main.room_round_h
	var hud = main.room_hud
	hud.tip_panel.visible = false
	if rh.recap_up():
		rh.close_recap()
	_recap_life(main)
	var l: Dictionary = main.home_life.life.duplicate(true)
	l["recap"]["nextGoal"] = "Pha 3 ấm trà hoàn hảo"
	l["recap"]["story"] = "Chiếc ấm thất lạc"
	l["recap"]["stamp"] = "Tem tuần 48"
	main.home_life.apply(l)
	rh._wait = 0.0
	for i in 30:
		await t.process_frame
	t.check(not rh.recap_up() and rh.auto_opens == 0, "G4: the recap never opens by itself")
	t.check(hud.recap_waiting and hud.diary_badge.visible, "G4: a badge on Nhật ký says it waits")
	# a seasonal beat pending this session: the first care does not open it
	main.overlay.season_moment(3.0)
	rh.cares_this_session = 0
	rh.on_result({"accepted": true, "care": "tea"})
	t.check(not rh._open_after_care, "G4: never with a seasonal beat pending")
	main.overlay.season_t = 0.0
	# the session's first care opens it (once the room is free)
	rh.cares_this_session = 0
	rh.on_result({"accepted": true, "care": "tea"})
	t.check(rh._open_after_care, "G4: the first care asks for the recap")
	rh._wait = 0.0
	for i in 20:
		await t.process_frame
		if rh.recap_up():
			break
	t.check(rh.recap_up() and rh.auto_opens == 1, "G4: it opens after the first care")
	var nx: Array = rh.recap_card.find_children("*", "Label", true, false)
	var txt := " | ".join(nx.map(func(n): return (n as Label).text))
	t.check(rh.recap_card.find_child("RecapNext0", true, false) != null and "Tuần sau" in txt and "Chiếc ấm" in txt and "Tem tuần 48" in txt, "G4: Tuần sau + the story + the stamp: %s" % txt)
	rh.close_recap()
	t.check(not hud.recap_waiting and not hud.diary_badge.visible, "G4: closed: the badge goes")
	# the badge path: Nhật ký opens the waiting recap instead of the diary
	_recap_life(main)
	await t.process_frame
	hud.diary_pressed.emit()
	await t.process_frame
	t.check(rh.recap_up() and rh.badge_opens == 1 and not main.room_companion.is_open(), "G4: Nhật ký's badge opens the recap")
	rh.close_recap()
	await t.process_frame

# ---------------------------------------------------------------- GAME 5: Monday pick 1 of 2
func _goal_pick(t, main) -> void:
	var rh = main.room_round_h
	main.room_hud.tip_panel.visible = false
	var l: Dictionary = main.home_life.life.duplicate(true)
	l["weekly"] = {"id": "wk_kinds_2", "name": "Đón 2 bạn nhỏ khác nhau", "nameEn": "Host 2 different little friends", "metric": "kinds", "need": 2, "have": 0, "coins": 20,
		"options": [{"id": "wk_kinds_2", "name": "Đón 2 bạn nhỏ khác nhau", "nameEn": "Host 2", "metric": "kinds", "need": 2},
			{"id": "wk_read_days_2", "name": "Đọc sách cùng Asa vào 2 ngày khác nhau", "nameEn": "Read on 2 days", "metric": "read_days", "need": 2}],
		"picked": "", "pickOpen": true, "done": false, "set": {"id": "reading", "name": "Góc đọc sách", "nameEn": "Reading nook", "got": 1, "of": 4, "piece": "bookshelf_open"}}
	main.home_life.apply(l)
	for i in 10:
		await t.process_frame
		if rh.goal_up():
			break
	t.check(rh.goal_up(), "G5: Monday: the pick card shows")
	var bs: Array = rh.goal_card.find_children("Goal_*", "Button", true, false)
	t.check(bs.size() == 2, "G5: two goals to pick from")
	var rw: Label = rh.goal_card.find_child("GoalReward", true, false)
	t.check(rw != null and "2/4" in rw.text and "Góc đọc sách" in rw.text, "G5: the reward is the next set piece: %s" % (rw.text if rw else ""))
	# one card at a time: a care menu (higher) parks it
	main.room_hud.more_open = true
	await t.process_frame
	await t.process_frame
	t.check(not rh.goal_up() and rh.goal_parked, "G5: a sheet parks the pick card")
	main.room_hud.more_open = false
	await t.process_frame
	await t.process_frame
	t.check(rh.goal_up(), "G5: and it comes back")
	var n0 := _sent_local("weekly").size()
	(rh.goal_card.find_child("Goal_wk_read_days_2", true, false) as Button).pressed.emit()
	await t.process_frame
	var sent := _sent_local("weekly")
	t.check(sent.size() == n0 + 1 and str(sent[-1].get("value", "")) == "wk_read_days_2" and str(sent[-1].get("key", "")) == "pick", "G5: the pick goes to Kotlin (weekly/pick)")
	t.check(not rh.goal_up() and not rh.goal_pick_due(), "G5: picked once, the card is gone")
	l["weekly"]["pickOpen"] = false
	l["weekly"]["picked"] = "wk_read_days_2"
	main.home_life.apply(l)
	await t.process_frame

# ---------------------------------------------------------------- round I art (approved)
func _art(t, main) -> void:
	# tea cup v2: fill rows from the mask spans, the line at THIS cup's level
	var art := TeaCupArt.get_art()
	t.check(art.ok and art.row_for(0.7838) == 84, "art tea: v2 loaded, 78%% = row 84 (%d)" % art.row_for(0.7838))
	t.check(art.row_for(0.70) > art.row_for(0.85) and art.span_at(art.row_for(0.70)).x < art.span_at(art.row_for(0.70)).y, "art tea: the line row moves with the level (0.70 -> %d, 0.85 -> %d)" % [art.row_for(0.70), art.row_for(0.85)])
	var r2 = main.room_r2
	main.room_hud.tip_panel.visible = false
	if r2.begin_micro("tea"):
		r2.tea_line = 0.72
		r2.micro_progress = 0.5
		r2.micro_t = 0.6
		r2.gauge.queue_redraw()
		await t.process_frame
		t.check(r2.cup_art_drawn > 0 and r2.tea_line_row == art.row_for(0.72), "art tea: the painted cup draws, line at row %d" % r2.tea_line_row)
		t.check(r2.tea_fill_rows == art.bottom_edge - art.row_for(0.5), "art tea: the fill is clipped to the mask rows (%d)" % r2.tea_fill_rows)
		t.check(r2.steam_frame == 2, "art tea: steam f0..f2 at 4 fps (t 0.6 -> f%d)" % r2.steam_frame)
		r2.cancel_micro()
		r2.tick_micro(0.05)
	# guest props: painted, shadow first, ~0.7
	for k in TreatProp.KINDS:
		var tp := TreatProp.make(k, 22.0)
		if k in TreatProp.ART_PENDING:   # round K addendum 3: code drawing until the art lands
			t.check(not tp.uses_sprite(), "art props: %s waits for its art (code drawing)" % k)
		else:
			t.check(tp.uses_sprite(), "art props: %s is painted" % k)
		tp.free()
	var tp2 := TreatProp.make("seed", 22.0)
	t.check(is_equal_approx(tp2.sprite_scale(), 0.7) and tp2.local_rect().size.x < 36.0, "art props: drawn at 0.7 (%.0f px box)" % tp2.local_rect().size.x)
	tp2.free()
	# sky clouds: textures, crossfade, continuous drift (P2 fix)
	var sky = main.room_surround.sky
	for i in 4:
		t.check(RoomSky.cloud_tex(i, "sun") != null and RoomSky.cloud_tex(i, "rain") != null and RoomSky.pane_tex(i, "sun") != null, "art sky: cloud %02d sun + rain + pane" % (i + 1))
	var vs := Vector2(1280, 720)
	var worst := 0.0
	var entered_off := true
	for s in RoomSky.CLOUD_SPECS + RoomSky.RAIN_SPECS:
		var w: float = RoomSky.CLOUD_SIZE.x * float(s[3])
		var prev := RoomSky.cloud_x(float(s[1]), float(s[4]), 0.0, vs.x, w)
		for f in 4000:
			var tt := (f + 1) / 60.0
			var x := RoomSky.cloud_x(float(s[1]), float(s[4]), tt, vs.x, w)
			if x < prev:   # the wrap: only from off-screen right to off-screen left
				if not (prev >= vs.x - 10.0 and x <= -w + 10.0):
					entered_off = false
			else:
				worst = maxf(worst, x - prev)
			prev = x
	t.check(worst < 10.0, "art sky: cloud x is continuous across frames (max step %.1f px)" % worst)
	t.check(entered_off, "art sky: clouds wrap only off-screen (enter at -width, leave past the right edge)")
	sky.set_rain(true)
	sky.rain_k = 0.0
	sky._process(1.0)
	t.check(sky.rain_k > 0.0 and sky.rain_k < 1.0, "art sky: rain crossfades the clouds (k %.2f)" % sky.rain_k)
	sky._process(2.0)
	t.check(is_equal_approx(sky.rain_k, 1.0), "art sky: ... to the rain clouds")
	sky.set_rain(false)
	sky._process(3.0)
	# rain window v2: painted frames + glass loop instead of the code glass while it rains
	var life = main.room_life
	var garden = main.room_surround.garden
	var has_win := false
	for g in life._glass:
		if RainWindowArt.key_for(g["furniture"]) != "":
			has_win = true
	t.check(RainWindowArt.get_art().ok, "art rain window: v2 frames + 3-frame glass loaded")
	t.check([RainWindowArt.loop_index(0.0, false), RainWindowArt.loop_index(0.25, false), RainWindowArt.loop_index(0.5, false), RainWindowArt.loop_index(0.75, false)] == [0, 1, 2, 0], "art rain window: 3 frames at 4 fps")
	if has_win and garden != null and garden.has_method("set_weather"):
		garden.set_weather("rain")
		life._sync_rain_windows()
		var d0: int = life.rain_glass_drawn
		for g in life._glass:
			(g["node"] as Node2D).queue_redraw()
		await t.process_frame
		await t.process_frame
		t.check(life.rain_art_windows >= 1 and life.rain_glass_drawn > d0, "art rain window: painted rain frame + glass overlay (%d windows)" % life.rain_art_windows)
		garden.set_weather("clear")
		life._sync_rain_windows()
		var any := false
		for g in life._glass:
			if g["furniture"].frame_override != null:
				any = true
		t.check(not any, "art rain window: back to the atlas frames when it clears")
	else:
		t.check(true, "art rain window: no curtain-pink / small-mint window in this room (skipped)")

# ---------------------------------------------------------------- TECH: fuzz through the real home_life.gd
## A host model sends life.update deltas (rev / base / delta / removed, like Kotlin's lifeWire) with
## loss and reordering; every life-only resync the REAL HomeLife asks for is answered with a full
## scene.life (new base), sometimes late or lost (then its timeout retries). The engine's life
## must always converge to the host's.
func _life_fuzz(t, main) -> void:
	var hl = main.home_life
	var keys := ["fz_a", "fz_b", "fz_c", "fz_d"]
	var ok_seeds := 0
	for seed_i in 6:
		var rng := RandomNumberGenerator.new()
		rng.seed = 9100 + seed_i
		var host: Dictionary = hl.life.duplicate(true)
		for k in keys:
			host[k] = 0
		var rev := 1000 * (seed_i + 1)
		hl.apply_full(host.duplicate(true), rev)
		var last: Dictionary = host.duplicate(true)
		var queue: Array = []
		var asked0: int = hl.life_resyncs_sent
		for i in 120:
			# the host changes and sends a delta against what it sent last
			var k: String = keys[rng.randi() % keys.size()]
			host[k] = int(host[k]) + 1
			var removed: Array = []
			if rng.randf() < 0.1 and host.has("fz_tmp"):
				host.erase("fz_tmp")
				removed.append("fz_tmp")
			elif rng.randf() < 0.1:
				host["fz_tmp"] = i
			var delta := {}
			for hk in host:
				if not last.has(hk) or str(last[hk]) != str(host[hk]):
					delta[hk] = host[hk]
			var base := rev
			rev += 1
			last = host.duplicate(true)
			var msg := {"rev": rev, "base": base, "delta": delta, "removed": removed}
			if rng.randf() < 0.15:
				pass                                          # lost
			elif rng.randf() < 0.15 and not queue.is_empty():
				queue.insert(queue.size() - 1, msg)           # reordered
			else:
				queue.append(msg)
			if rng.randf() < 0.6 and not queue.is_empty():
				hl.on_update(queue.pop_front())
			# a resync asked: answered with a full life (new base), lost 20% of the time
			if hl.life_resync_inflight and hl.life_resyncs_sent > asked0:
				asked0 = hl.life_resyncs_sent
				if rng.randf() >= 0.2:
					rev += 1
					last = host.duplicate(true)
					hl.apply_full(host.duplicate(true), rev)
			hl.tick_life_resync(0.5)
		# drain: deliver what is queued, answer resyncs until it settles
		while not queue.is_empty():
			hl.on_update(queue.pop_front())
		for guard in 60:
			if hl.life_resync_inflight or hl.life_behind:
				if hl.life_resyncs_sent > asked0 or not hl.life_resync_inflight:
					asked0 = hl.life_resyncs_sent
					rev += 1
					hl.apply_full(host.duplicate(true), rev)
				hl.tick_life_resync(30.0)
			else:
				break
		var same := true
		for hk in keys + ["fz_tmp"]:
			if str(hl.life.get(hk, "<none>")) != str(host.get(hk, "<none>")):
				same = false
		if same and not hl.life_behind:
			ok_seeds += 1
		else:
			print("FUZZ seed %d host=%s engine=%s" % [seed_i, [host.get("fz_a"), host.get("fz_tmp")], [hl.life.get("fz_a"), hl.life.get("fz_tmp")]])
	t.check(ok_seeds == 6, "fuzz: the real HomeLife converges to the host under loss + reorder + lost resync answers (%d / 6 seeds)" % ok_seeds)
	var clean: Dictionary = hl.life.duplicate(true)
	for k in keys + ["fz_tmp"]:
		clean.erase(k)
	hl.apply_full(clean, hl.life_rev + 1)
