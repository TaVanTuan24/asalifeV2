## Round H: TECH (life resync timeout, seasonal imports), GAME (skills, Christmas tap chain,
## treats / sit / guest plays), ART (ornament layers) and UX (real pairwise overlap at three scales).
extends RefCounted
const TestTiming = preload("res://tests/timing.gd")

var r7 = load("res://tests/test_r7.gd").new()
var tr

func _boot(t):
	var main = await r7._boot(t)
	tr = r7.tr
	return main

func run(t) -> void:
	var main = await _boot(t)
	await _life_timeout(t, main)
	await _xmas_tree(t, main)
	await _ledger(t, main)
	await _skills(t, main)
	await _guests(t, main)
	await _week(t, main)
	await _rain(t, main)
	await _tea(t, main)
	await _shop(t, main)
	_dp_strokes(t)
	main.queue_free()
	await t.process_frame
	await _ux_overlap(t)

# ---------------------------------------------------------------- T1 life-only resync timeout
func _life_timeout(t, main) -> void:
	var hl = main.home_life
	var n := func(): return tr.received.filter(func(m): return "life_rev" in m).size()
	hl.apply_full(r7.r6._life(HomeClock.date_string()), 40)
	var c0: int = n.call()
	hl.on_update({"rev": 43, "base": 42, "delta": {"streak": 1}, "removed": [], "result": {}})
	t.check(n.call() == c0 + 1 and hl.life_resync_inflight, "T1: a gap sends one life-only resync")
	hl.tick_life_resync(2.0)
	t.check(n.call() == c0 + 1, "T1: no second ask before 3 s")
	hl.tick_life_resync(1.1)
	t.check(n.call() == c0 + 2 and hl.life_resync_retries == 1, "T1: no answer in 3 s -> asked again")
	hl.tick_life_resync(3.5)
	t.check(n.call() == c0 + 2, "T1: the wait doubles (6 s)")
	hl.tick_life_resync(2.6)
	t.check(n.call() == c0 + 3, "T1: then asks again")
	# the host has no life: engine.error life_unavailable restarts the timer, no busy loop
	r7._push("engine.error", {"code": "life_unavailable", "detail": "x"})
	await t.process_frame
	t.check(hl.life_resync_errors == 1 and hl.life_resync_inflight, "T1: engine.error life_unavailable is handled")
	hl.tick_life_resync(1.0)
	t.check(n.call() == c0 + 3, "T1: no instant retry after the error")
	# host.reconnected: main asks for a full resync and the life timer restarts on it
	var full0: int = tr.received.filter(func(m): return "reconnected" in m).size()
	r7._push("host.reconnected", {"dropped": 0})
	await t.process_frame
	t.check(tr.received.filter(func(m): return "reconnected" in m).size() == full0 + 1 and hl.life_resync_inflight, "T1: host.reconnected asks the new host")
	hl.tick_life_resync(3.1)
	t.check(n.call() == c0 + 4, "T1: a lost reconnect answer is retried life-only after 3 s")
	r7._push("scene.life", {"life": r7.r6._life(HomeClock.date_string(), {"streak": 4}), "lifeRev": 50})
	await t.process_frame
	t.check(not hl.life_resync_inflight and not hl.life_behind and hl.life_rev == 50, "T1: scene.life heals and stops the timer")
	hl.tick_life_resync(30.0)
	t.check(n.call() == c0 + 4, "T1: nothing more is asked once healed")

# ---------------------------------------------------------------- G2 + ART: ornaments hung by a tap
func _xmas_tree(t, main) -> void:
	var art := RoomXmasArt.get_art()
	t.check(art.ornament_layers.size() == 7, "ART: 7 ornament layers load")
	var same := true
	for o in art.ornament_layers:
		if o.get_size() != RoomXmasArt.TREE_SIZE:
			same = false
	t.check(same, "ART: every layer is the 80x162 tree canvas (anchor [40,95])")
	# stacked 01..07 on bare == decorated, pixel for pixel
	var base := art.tree_bare.get_image()
	if base.is_compressed():
		base.decompress()
	base.convert(Image.FORMAT_RGBA8)
	for o in art.ornament_layers:
		var li: Image = o.get_image()
		if li.is_compressed():
			li.decompress()
		li.convert(Image.FORMAT_RGBA8)
		base.blend_rect(li, Rect2i(Vector2i.ZERO, li.get_size()), Vector2i.ZERO)
	var dec := art.tree_decorated.get_image()
	if dec.is_compressed():
		dec.decompress()
	dec.convert(Image.FORMAT_RGBA8)
	var diff := 0
	for y in dec.get_height():
		for x in dec.get_width():
			var a: Color = base.get_pixel(x, y)
			var b: Color = dec.get_pixel(x, y)
			if absf(a.r - b.r) + absf(a.g - b.g) + absf(a.b - b.b) + absf(a.a - b.a) > 4.0 / 255.0:
				diff += 1
	t.check(diff == 0, "ART: bare + 01..07 == decorated (%d px differ)" % diff)
	var df: RoomDecorF = main.room_decor_f
	main.room_garland.set_effects(["fairy_pink"])
	var life := {"event": {"decor": "xmas"}, "keepsakes": [], "xmas": {"ornaments": 2, "total": 7, "active": true, "starReady": false,
		"starFlag": "xmas_star_2026", "starPlaced": false, "hungToday": false, "canHang": true}}
	df.apply_life(life)
	t.check(df.sprite_mode and df.tree_node != null and df.tree_node.ornaments_shown == 2 and df.can_hang(), "G2: two hung, today's can go on")
	var sent0: int = tr.received.filter(func(m): return "\"hang\"" in m).size()
	var rr := df.tree_screen_rect()
	t.check(rr.has_area(), "G2: the tree has a screen tap box")
	var ev := InputEventMouseButton.new()
	ev.button_index = MOUSE_BUTTON_LEFT
	ev.pressed = true
	ev.position = rr.get_center()
	df._unhandled_input(ev)
	t.check(df.hangs == 1 and df.tree_node.ornaments_shown == 3 and not df.can_hang(), "G2: a tap on the tree hangs ornament 3 at once")
	t.check(tr.received.filter(func(m): return "\"hang\"" in m and "LOCAL_SET" in m).size() == sent0 + 1, "G2: LOCAL_SET xmas hang is sent")
	df._unhandled_input(ev)
	t.check(df.hangs == 1, "G2: only one a day")
	# Kotlin's life still says 2 for a moment: the shown count holds
	df.apply_life(life)
	t.check(df.tree_node.ornaments_shown == 3, "G2: the new ornament stays while Kotlin confirms")
	# the result: Asa's line / chapter
	main.room_hud.set_flag("xc_%s_3" % HomeClock.date_string().substr(0, 4), false)
	main.home_life.result.emit({"accepted": true, "kind": "xmas_hang", "chapter": 3, "line": "Quả thứ ba!", "story": []})
	await t.process_frame
	var ctl = main.asa_controller()
	t.check(ctl.speech.is_showing(), "G2: Asa answers the hang")
	# a refused hang shows Kotlin's count again
	var life2 := life.duplicate(true)
	df.hang_pending = -1
	df.apply_life(life2)
	df._unhandled_input(ev)
	main.home_life.result.emit({"accepted": false, "reason": "hung_today"})
	await t.process_frame
	t.check(df.hang_pending == -1 and df.tree_node.ornaments_shown == 2, "G2: a refused hang goes back to Kotlin's count")
	# confirmed
	var life3 := life.duplicate(true)
	life3["xmas"]["ornaments"] = 7
	life3["xmas"]["canHang"] = false
	life3["xmas"]["hungToday"] = true
	life3["xmas"]["starReady"] = true
	df.apply_life(life3)
	t.check(df.tree_node.ornaments_shown == 7 and df.can_place_star(), "G2: seven hung -> the star waits")
	# the star: coins toast, bounce then shy, chapter 7
	ctl.asa.reduced_motion = false
	main.room_hud.set_flag("xc_%s_7" % HomeClock.date_string().substr(0, 4), false)   # hud flags persist between runs
	main.home_life.result.emit({"accepted": true, "kind": "xmas_star", "coins": 41, "chapter": 7, "story": ["Ngôi sao", "Asa đặt ngôi sao lên đỉnh cây."]})
	await t.process_frame
	t.check(main.star_results == 1 and main.bounce_shy_seq.size() >= 1, "G2: the star result is handled")
	await t.create_timer(1.3).timeout
	t.check(main.bounce_shy_seq.size() == 2 and main.bounce_shy_seq[1] in ["shy", "react", "wave"], "G2: bounce, then shy %s" % [main.bounce_shy_seq])
	t.check(7 in main.xmas_chapters_told, "G2: chapter 7 is told with the star")

# ---------------------------------------------------------------- T3 texture ledger + guest cap
func _ledger(t, main) -> void:
	var r := TextureLedger.report()
	t.check(int(r["atlas"]) > 0 and int(r["backdrop"]) > 0 and int(r["asa"]) > 0, "T3: the ledger counts atlases, the backdrop and Asa %s" % [r])
	var sum := 0
	for k in TextureLedger.KINDS:
		sum += int(r[k])
	t.check(int(r["total"]) == sum, "T3: total = the sum")
	GuestSheets.resident = {}
	var a := GuestSheets.new().load_from(GuestSheets.PATH, true)
	var b := GuestSheets.new().load_from(GuestSheets.PATH, true)
	var k1 := "cat" if a.known("cat") else "rabbit"
	var k2 := "bird"
	a.request(k1, true)
	var one := GuestSheets.shared_bytes()
	t.check(one > 0 and one <= GuestSheets.GUEST_CAP_BYTES, "T3: one species resident (%d B)" % one)
	b.request(k2)
	t.check(b.deferred.has(k2) and b.pending.is_empty() and GuestSheets.shared_bytes() == one, "T3: the second species waits under the cap")
	a.release(k1)
	for i in 400:
		b.poll()
		if b.pending.is_empty() and not b.deferred.has(k2):
			break
		OS.delay_msec(5)
	b.finish(k2)
	t.check(not b.deferred.has(k2) and GuestSheets.shared_bytes() > 0 and GuestSheets.shared_bytes() <= GuestSheets.GUEST_CAP_BYTES, "T3: it loads once the first leaves")
	b.release(k2)
	for i in 400:
		b.poll()
		if b.pending.is_empty():
			break
		OS.delay_msec(5)
	t.check(GuestSheets.shared_bytes() == 0, "T3: and releases")
	# release never blocks on a threaded load: a request + release leaves it pending (stale)
	# round L tech P2 3: gated on avg / p95 over repeats, the worst sample only printed
	var rel_ms := []
	for rep in 5:
		a.request(k1)
		var t0 := Time.get_ticks_usec()
		a.release(k1)
		rel_ms.append((Time.get_ticks_usec() - t0) / 1000.0)
		for i in 400:
			a.poll()
			if a.pending.is_empty():
				break
			OS.delay_msec(2)
	t.check(TestTiming.ok("release()", rel_ms, 8.0), "T3: release does not wait for the loader (%s)" % [TestTiming.stats(rel_ms)])
	t.check(a.pending.is_empty() and GuestSheets.shared_bytes() == 0, "T3: the stale load is drained by poll and dropped")

# ---------------------------------------------------------------- G1 skill integrity
func _skills(t, main) -> void:
	var r2 = main.room_r2
	r2.begin_micro("sit")
	r2.micro_choice = 1
	t.check(r2.micro_quality() == "ok", "G1: sit has no tier")
	r2.cancel_micro()
	# read: pick first (no glow), then the page turn on the beat
	r2.begin_micro("read")
	t.check(r2.micro_box.find_child("Book_0", true, false) != null and r2.read_page_t < 0.0, "G1: read starts with the book pick")
	r2.pick_book(2)
	t.check(r2.read_page_t == 0.0 and r2.gauge != null and r2.micro_quality() == "great", "G1: a picked book alone is rất tốt; the page waits")
	r2._beat_t = RoomR2.BEAT_S * 2.0 + RoomR2.TOUCH_LATENCY_S
	t.check(r2.page_turn() and r2.micro_quality() == "perfect", "G1: the page turned on the beat is hoàn hảo")
	t.check(not r2.page_turn(), "G1: one turn only")
	r2.cancel_micro()
	r2.begin_micro("read")
	r2.pick_book(0)
	r2._beat_t = RoomR2.BEAT_S * 0.5
	t.check(not r2.page_turn() and r2.micro_quality() == "great", "G1: off the beat is rất tốt")
	r2.cancel_micro()
	# tea: line 0.70..0.85 and speed +-20 % per cup
	var lines := {}
	var speeds := {}
	var in_range := true
	for i in 12:
		r2.begin_micro("tea")
		lines[r2.tea_line] = true
		speeds[snappedf(r2.pour_s, 0.01)] = true
		if r2.tea_line < 0.70 or r2.tea_line > 0.85 or r2.pour_s < RoomR2.POUR_S * 0.8 - 0.001 or r2.pour_s > RoomR2.POUR_S * 1.2 + 0.001:
			in_range = false
		r2.cancel_micro()
	t.check(in_range and lines.size() >= 4 and speeds.size() >= 4, "G1: tea line and pour speed vary per cup (%d lines, %d speeds)" % [lines.size(), speeds.size()])
	r2.begin_micro("tea")
	r2.beat_feedbacks.clear()
	r2.hold(true)
	var guard := 0
	while r2.micro_progress < r2.tea_line and guard < 400:
		r2.tick_micro(0.01)
		guard += 1
	t.check("line" in r2.beat_feedbacks, "UX7: a tick + buzz as the tea reaches the line")
	var at: float = r2.micro_progress
	r2.hold(false)
	t.check(absf((at - r2.micro_progress) - RoomR2.TOUCH_LATENCY_S / r2.pour_s) < 0.001, "G1: the release is read TOUCH_LATENCY_S early")
	t.check(r2.micro_quality() in ["perfect", "great"], "G1: letting go at the line is still at the line")
	r2.finish_micro()
	r2.on_care_answer("tea", {"accepted": true, "moment": "normal"})
	# stir: one hit per beat
	r2.begin_micro("cook")
	r2.beat_feedbacks.clear()
	r2._beat_t = RoomR2.TOUCH_LATENCY_S
	var a: bool = r2.stir_tap()
	var b: bool = r2.stir_tap()
	r2._beat_t = RoomR2.TOUCH_LATENCY_S + 0.05
	var c: bool = r2.stir_tap()
	t.check(a and not b and not c and r2.micro_hits == 1 and r2.stir_misses == 0, "G1: at most one hit per beat (stir_tap)")
	r2._beat_t = RoomR2.BEAT_S + RoomR2.TOUCH_LATENCY_S
	t.check(r2.stir_tap() and r2.micro_hits == 2, "G1: the next beat counts")
	t.check(r2.beat_feedbacks.count("hit") == 2 and main.feedbacks.has("hit"), "UX7: SFX + haptic on each stir beat")
	r2.cancel_micro()

func _sent(kind: String) -> Array:
	var out: Array = []
	for m in tr.received:
		var d = JSON.parse_string(m)
		if typeof(d) == TYPE_DICTIONARY and str(d.get("type", "")) == "event.ui" and str(d["payload"].get("action", "")) == kind:
			out.append(d["payload"])
	return out

# ---------------------------------------------------------------- G4 treats, G5 sit / play / moments, UX 5
func _guests(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	var opts := [{"id": "fish", "name": "cá khô", "nameEn": "dried fish"}, {"id": "millet", "name": "hạt kê", "nameEn": "millet"}, {"id": "bone", "name": "bánh xương", "nameEn": "bone biscuit"}]
	main.home_life.life["treats"] = [{"kind": "cat", "hint": "Tuần này bé mèo đang mê cá khô", "visits": 11, "moments": 3, "talkOpen": false, "options": opts}]
	g.arrive("cat")
	g.phase = "stay"
	g.pos = g._to
	g._t = 0.0
	g._stay = 60.0
	main.room_hud.tip_panel.visible = false
	# round M tech P1: with no shared cfg this is a fresh install: the day's return card is open
	# (the old cfg's return_<date> flag hid that, only on the day it was written)
	if main.room_companion.is_open():
		main.room_companion.close()
	rf._tick_guest_bar()
	t.check(rf.guest_bar_up(), "G4: the guest bar shows while the cat stays")
	var row = rf.guest_bar.get_node("Treats")
	t.check(row.get_child_count() == 3 and row.get_node_or_null("Treat_millet") != null, "G4: the bar offers the 3 treats from Kotlin")
	t.check(rf.guest_bar.get_node_or_null("Acts/Sit") != null and rf.guest_bar.get_node_or_null("Acts/Play") != null, "G5: 'Ngồi cạnh bé' and 'Chơi cùng bé'")
	(row.get_node("Treat_millet") as Button).pressed.emit()
	var ls: Array = _sent("LOCAL_SET").filter(func(p): return str(p.get("section", "")) == "treat")
	t.check(not ls.is_empty() and str(ls.back().get("key", "")) == "cat" and str(ls.back().get("value", "")) == "millet", "G4: the picked treat goes to Kotlin (LOCAL_SET treat cat millet)")
	t.check(rf.treat_node is TreatProp and rf.treat_node.kind == "millet", "UX5: the treat in the world is a drawn prop (millet)")
	main.home_life.result.emit({"accepted": true, "kind": "treat_fav", "line": "Đúng món bé mèo mê rồi!"})
	await t.process_frame
	t.check(rf.guest_lines.back() == ["treat_fav", "Đúng món bé mèo mê rồi!"] and main.asa_controller().speech.is_showing(), "G4: the favourite's special line is said")
	# tip open -> no bar (UX 1)
	main.room_hud.tip_panel.visible = true
	rf._tick_guest_bar()
	t.check(not rf.guest_bar_up(), "UX1: the guest bar hides while a tip is open")
	main.room_hud.tip_panel.visible = false
	rf._tick_guest_bar()
	# sit: LOCAL_SET guestSit, then the line and a talk
	t.check(rf.sit_with_guest(), "G5: sit with the cat")
	ls = _sent("LOCAL_SET").filter(func(p): return str(p.get("section", "")) == "guestSit")
	t.check(not ls.is_empty() and str(ls.back().get("key", "")) == "cat", "G5: LOCAL_SET guestSit cat (bond + talk, separate from the treat)")
	main.home_life.result.emit({"accepted": true, "kind": "guest_sit", "line": "Asa ngồi xuống cạnh bé mèo.", "talk": "Bạn nghĩ bé mèo thích nằm chỗ nào nhất?"})
	await t.process_frame
	t.check(rf.guest_lines.back()[0] == "guest_sit", "G5: the sit line comes back")
	# play: the cat ribbon (a timing tap at LAND_S)
	var z0: int = main.guest_close_ups
	t.check(rf.play_with_guest() and rf.play_up() and rf.play.mode == "ribbon", "G5: the cat's play is the ribbon")
	t.check(main.guest_close_ups == z0 and rf.play_prop != null, "round J U1: the play happens in the room beside the guest (no close-up)")
	rf.play.hold = false
	rf.play.tick(rf.play.land_s)
	t.check(rf.play.tap(), "G5: a tap as the ribbon swings lowest is good")
	for i in 10:
		rf.play.tick(0.1)
	t.check(not rf.play_up() and rf.plays_done.back() == ["cat", "great"], "G5: the play ends great %s" % [rf.plays_done])
	main.home_life.result.emit({"accepted": true, "kind": "guest_play_great", "line": "Bé mèo vồ trúng dải ruy băng!"})
	ls = _sent("LOCAL_SET").filter(func(p): return str(p.get("section", "")) == "guestPlay")
	t.check(not ls.is_empty() and str(ls.back().get("value", "")).begins_with("great|1|1"), "G5: LOCAL_SET guestPlay cat great (round K: tier|round|streak)")
	t.check(not rf.guest_bar_up() or (rf._guest_done.size() == 2 and rf.play_round == 2), "G5: treat / sit once per stay; play has more rounds (round K)")
	# the other modes
	var gp := GuestPlay.make("bird", 1)
	for i in 3:
		gp.tick(gp.beat_s)
		gp.tap()
	t.check(gp.result_tier() == "great", "G5: bird whistle: three notes on the beat")
	var gq := GuestPlay.make("hamster", 2)
	gq.tick(0.3)
	gq.tap()
	gq.tick(1.0)
	t.check(gq.result_tier() == "good" or gq.result_tier() == "ok", "G5: hamster wheel off the beat is not great")
	var gs2 := GuestPlay.make("squirrel", 4)
	gs2.pick(gs2.acorn_pot)
	t.check(gs2.result_tier() == "great", "G5: squirrel: the right pot")
	var gs3 := GuestPlay.make("squirrel", 4)
	gs3.pick((gs3.acorn_pot + 1) % 3)
	t.check(gs3.result_tier() == "good", "G5: squirrel: a wrong pot is still kind")
	var gb := GuestPlay.make("puppy", 0)
	gb.tick(0.4)
	gb.tap()
	t.check(gb.result_tier() == "good", "G5: puppy ball: too early is good, not great")
	gb.free()
	gp.free()
	gq.free()
	gs2.free()
	gs3.free()
	# moment variants by visits (11 visits, 3 moments unlocked -> variant 11 % 3 = 2)
	var r2 = main.room_r2
	t.check(r2.moment_variant("cat") == 2, "G5: 11 visits, 3 moments -> variant 2")
	main.home_life.life["treats"][0]["moments"] = 1
	t.check(r2.moment_variant("cat") == 0, "G5: before 3 visits only the first moment")
	main.home_life.life["treats"][0]["moments"] = 3
	var ctl = main.asa_controller()
	ctl.asa.reduced_motion = false
	r2.play_guest_moment("cat")
	t.check(r2.moment_variants.back() == ["cat", 2] and ctl.last_line_id.begins_with("h_mcat2"), "G5: the variant plays its own beat and line (%s)" % ctl.last_line_id)
	t.check(r2.moment_prop is TreatProp, "UX5: moment props are drawn props")
	# no HudIcon anywhere in the world
	var icons := 0
	var stack: Array = [main.room]
	while not stack.is_empty():
		var n: Node = stack.pop_back()
		if n is HudIcon:
			icons += 1
		stack.append_array(n.get_children())
	t.check(icons == 0, "UX5: no HudIcon glyphs in the world (%d)" % icons)
	g.leave()

# ---------------------------------------------------------------- G6 recap + chain chip, G4 album hint
func _week(t, main) -> void:
	var rh = main.room_round_h
	var hud = main.room_hud
	var l: Dictionary = main.home_life.life.duplicate(true)
	l["quest"] = {"story": "s_teapot", "read": 3, "total": 7, "name": "Ấm trà"}
	l["recap"] = {"week": "2026-W48", "care": 9, "chapters": 4, "fav": 2, "kinds": ["cat", "bird", "rabbit"], "keepsakes": ["Ấm trà nhỏ"], "line": "Tuần này nhà mình đông vui ghê.", "flag": "recap_2026-W48"}
	l["weekly"] = {"id": "wk_kinds_3", "name": "Đón 3 bạn nhỏ khác nhau", "nameEn": "Host 3 different friends", "need": 3, "have": 2, "level": 1, "coins": 25}
	l["treats"] = [{"kind": "cat", "hint": "Tuần này bé mèo đang mê cá khô", "visits": 4, "moments": 2, "options": []}, {"kind": "rabbit", "hint": "Tuần này bé thỏ đang mê cà rốt", "visits": 0, "moments": 1, "options": []}]
	var fl: Dictionary = l.get("flags", {}).duplicate()
	fl.erase("recap_2026-W48")
	l["flags"] = fl
	main.home_life.apply(l)
	await t.process_frame
	t.check(hud.tasks_chip_text().contains("truyện 3/7"), "G6: the story chain mid-week on the HUD chip (%s)" % hud.tasks_chip_text())
	t.check(rh.recap_due(), "G6: the week's recap is due once")
	t.check(rh.show_recap() and rh.recap_up(), "G6: the recap card shows")
	var txt := ""
	var st: Array = [rh.recap_card]
	while not st.is_empty():
		var n: Node = st.pop_back()
		if n is Label:
			txt += (n as Label).text + "|"
		st.append_array(n.get_children())
	t.check(txt.contains("3\u00a0bạn nhỏ") and txt.contains("9\u00a0lần") and txt.contains("Ấm trà nhỏ") and txt.contains("đông vui"), "G6: guests, care, keepsakes and Asa's line")
	t.check(main.modal_up(), "G6: the card is modal (bubbles hide)")
	(rh.recap_card.find_child("RecapOk", true, false) as Button).pressed.emit()
	var ls: Array = _sent("LOCAL_SET").filter(func(p): return str(p.get("key", "")) == "recap_2026-W48")
	t.check(not rh.recap_up() and not ls.is_empty() and not rh.recap_due(), "G6: closing keeps flags recap_<week> (once a week)")
	t.check(rh.album_hints() == ["Tuần này bé mèo đang mê cá khô", "Tuần này bé thỏ đang mê cà rốt"], "G4 / round I: the album hints every species (%s)" % str(rh.album_hints()))
	t.check(rh.weekly_line().contains("2/3") and rh.weekly_line().contains("+25"), "G4: the weekly goal line (%s)" % rh.weekly_line())

# ---------------------------------------------------------------- UX 1: tips, badges, tier slot, REAL pairwise overlap
func _ov(t, main, what: String) -> void:
	await t.process_frame
	await t.process_frame
	var bad: Array = UiOverlap.check(main)
	t.check(bad.is_empty(), "UX1 pairwise: %s clear %s" % [what, str(bad)])

func _ux_overlap(t) -> void:
	var rootw: Window = t.root
	var mode0 := rootw.content_scale_mode
	var size0 := rootw.size
	for sc in ["1.65", "1.83", "native"]:
		if sc == "native":
			ScreenLayout.forced_cpd = 1.65
			rootw.content_scale_mode = Window.CONTENT_SCALE_MODE_DISABLED
			rootw.size = Vector2i(2400, 1080)
		else:
			ScreenLayout.forced_cpd = float(sc)
			rootw.size = Vector2i(2400, 1080)   # a 20:9 phone, stretched like the r8 stills
		var main = await _boot(t)
		var hud: RoomHud = main.room_hud
		var tag: String = " @" + str(sc)
		main.apply_screen_layout()
		await t.process_frame
		var cf := ConfigFile.new()
		cf.load(RoomHud.flags_path)
		cf.set_value("tips", "done", false)
		cf.save(RoomHud.flags_path)
		hud.set_flag("tip_guest", false)
		hud.maybe_show_tips()
		var steps := 0
		while hud.tip_panel.visible and steps < 8:
			await t.process_frame
			await t.process_frame
			var ring := hud.tip_target.grow(ScreenLayout.dp(14.0))
			var pr := hud.tip_panel.get_global_rect()
			t.check(not pr.intersects(hud.tip_target), "UX1: tip %s does not cover its target%s" % [hud.tip_key, tag])
			t.check(RoomHud._rect_gap(pr, ring) <= ScreenLayout.dp(120.0), "UX1: tip %s sits next to its target (%.0f px)%s" % [hud.tip_key, RoomHud._rect_gap(pr, ring), tag])
			var a := hud.tip_arrow()
			t.check(a.size() < 2 or hud.tip_far or a[0].distance_to(a[1]) <= ScreenLayout.dp(RoomHud.TIP_ARROW_MAX_DP) + 0.5, "UX1: short arrow (unless the tip had to sit away from its ring)%s" % tag)
			t.check(hud.tip_scrim_rects(rootw.get_visible_rect().size).size() == 4, "UX1: dim scrim around the ring%s" % tag)
			await _ov(t, main, "tip " + hud.tip_key + tag)
			hud._on_tip_got()
			steps += 1
		# a guest with its bar, Asa speaking with a heart, a toast and a tier at once
		var g = main.room_guests
		main.home_life.life["treats"] = [{"kind": "cat", "hint": "x", "visits": 4, "moments": 2, "options": [{"id": "fish", "name": "cá khô"}, {"id": "millet", "name": "hạt kê"}]}]
		g.arrive("cat")
		g.phase = "stay"
		g.pos = g._to
		g._t = 0.0
		g._stay = 60.0
		main.room_round_f._tick_guest_bar()
		var ctl = main.asa_controller()
		ctl.speech.say("Bé mèo tới chơi rồi kìa, Asa vui ghê!", ctl.asa)
		ctl.emote.pop("heart")
		hud.toast("Đã cất vào túi đồ", 3.0)
		main.room_r2.show_tier("great")
		await t.process_frame
		t.check(hud.tier_rect().has_area(), "UX6: the tier shows in its own slot while a bubble holds the toast back%s" % tag)
		await _ov(t, main, "guest + bubble + badge + tier" + tag)
		ctl.speech.clear()
		hud._toast_queue.clear()
		hud.toast("Đã cất vào túi đồ", 3.0)
		ctl.emote.pop("heart")
		await t.process_frame
		t.check(hud.tier_rect().has_area() and hud.toast_rect().has_area(), "UX6: the tier keeps its slot when a toast shows%s" % tag)
		t.check(not hud.tier_rect().intersects(hud.toast_rect()), "UX6: the toast never replaces / covers the tier%s" % tag)
		var br: Rect2 = ctl.speech.bubble_rect()
		t.check(not ctl.emote.badge_rect().intersects(br) and not ctl.emote.badge_rect().intersects(hud.toast_rect()), "UX1: the heart badge is out of the bubble and the toast (%s)%s" % [ctl.emote.side, tag])
		await _ov(t, main, "guest + bubble + badge + toast + tier" + tag)
		main.open_care_menu(true)
		await _ov(t, main, "care menu" + tag)
		var cm = main.care_menu
		var ws: Array = []
		for l in cm.row.get_children():
			t.check(l.get_child_count() == cm.grid_cols, "UX6: even care grid row (%d of %d)%s" % [l.get_child_count(), cm.grid_cols, tag])
			for b in l.get_children():
				ws.append((b as Button).size)
		t.check(ws.all(func(s): return s.is_equal_approx(ws[0])), "UX6: every care cell the same size%s" % tag)
		cm.close()
		hud.set_more_open(true)
		await t.process_frame
		t.check(hud.btn_help.is_visible_in_tree() and hud.btn_settings.is_visible_in_tree(), "UX6: Khác… holds Hướng dẫn and Cài đặt%s" % tag)
		t.check(hud.btn_more_items.is_visible_in_tree() != hud.dock_expanded, "UX6: Kho đồ is in Khác… when the dock is collapsed%s" % tag)
		await _ov(t, main, "Khác… panel" + tag)
		hud.btn_help.pressed.emit()
		await t.process_frame
		t.check(hud.tip_panel.visible and hud.tips_replayed == 1 and not hud.more_open, "UX6: Hướng dẫn replays the tips%s" % tag)
		while hud.tip_panel.visible:
			hud._on_tip_got()
		main.queue_free()
		await t.process_frame
	ScreenLayout.forced_cpd = 0.0
	rootw.content_scale_mode = mode0
	rootw.size = size0

# ---------------------------------------------------------------- UX 2: rain
func _rain(t, main) -> void:
	var garden = main.room_surround.garden
	var amb = main.room_ambient
	garden.reduced_motion = false
	garden.set_weather("rain")
	main.room_surround._sync_rain()
	var L: Array = garden.rain_layers()
	t.check(L[0] + L[1] >= 120 and L[0] > 0 and L[1] > 0, "UX2: >= 120 streaks in 2 depth layers (%d near + %d far)" % [L[0], L[1]])
	t.check(L[2] >= 2.0 and L[2] <= 3.0 and L[3] >= 2.0 and L[3] <= 3.0, "UX2: streaks 2-3 dp wide")
	var s0: int = garden.splashes_made
	for i in 60:
		garden.step_rain(0.05)
	t.check(garden.splashes_made > s0, "UX2: drops splash on the grass (%d)" % (garden.splashes_made - s0))
	t.check(garden._splashes.all(func(s): return garden._outside_room(s["p"])), "UX2: never a splash inside the room")
	amb.cozy = false
	amb.lighting = "DAY"
	amb._apply_tint()
	# review round J U4: the grey wash moved outside; inside stays warm (low alpha, warm hue) with the lamps on
	t.check(amb.light_color().a <= 0.12 and amb.light_color().r > amb.light_color().b, "round J U4: a warm, light interior on a rainy day (%s)" % amb.light_color())
	t.check(amb.lamps_lit(), "round J U4: the lamps are on in the rain")
	t.check(main.room_life.shafts_enabled() and main.room_life.shaft_strength() < 0.4, "UX2: a dimmer window shaft")
	var sky = main.room_surround.sky
	sky.rain_k = 1.0   # round I art: the painted rain clouds (crossfade done)
	if sky.get("_fx") != null:
		sky._fx.queue_redraw()
	await t.process_frame
	await t.process_frame
	t.check(sky.clouds_drawn >= 5 and RoomSky.cloud_tex(0, "rain") != null, "UX2: painted rain clouds, the heavier deck too (%d)" % sky.clouds_drawn)
	garden.set_weather("clear")
	main.room_surround._sync_rain()

# ---------------------------------------------------------------- UX 3: tea gauge, table, panel
func _tea(t, main) -> void:
	var r2 = main.room_r2
	var ctl = main.asa_controller()
	main.room_hud.tip_panel.visible = false
	if main.room_guests.phase != "idle":
		main.room_guests.leave()
		for i in 200:
			main.room_guests.step(0.05)
	ctl.asa.stop()
	await t.process_frame
	var a0: int = ctl.tea_arrivals
	t.check(r2.begin_micro("tea"), "UX3: the tea moment starts")
	var props: Array = ctl.tea_props().map(func(n): return str(n.furniture_id))
	var m0: int = ctl.asa.mode
	t.check(ctl.do_care("tea"), "UX3: Asa heads for the tea table (props %s, mode %d)" % [props, m0])
	var g: Control = r2.gauge
	await t.process_frame
	t.check(g.size.x >= ScreenLayout.dp(180.0) - 0.5 and g.size.y >= ScreenLayout.dp(180.0) - 0.5, "UX3: tea gauge >= 180 dp (%s)" % g.size)
	g.queue_redraw()
	await t.process_frame
	t.check(r2.cup_frac >= 0.7 and r2.tea_notch and absf(r2.tea_line_px - ScreenLayout.dp(2.5)) < 0.01, "UX3: the cup fills the gauge (%.2f), a notched line, dp strokes" % r2.cup_frac)
	for i in 600:
		if ctl.tea_arrivals > a0:
			break
		await t.process_frame
	t.check(ctl.tea_arrivals > a0, "UX3: Asa walked to the tea table")
	r2._place_micro()
	var tr: Rect2 = r2.tea_table_rect()
	t.check(tr.has_area() and not r2.micro.get_global_rect().intersects(tr), "UX3: the tea panel sits beside the table, not over it")
	t.check(r2.micro.get_global_rect().position.distance_to(tr.get_center()) < 1200.0, "UX3: ... and near it")
	await _ov(t, main, "tea moment")
	r2.cancel_micro()

# ---------------------------------------------------------------- UX 4: shop
func _shop(t, main) -> void:
	var shop = main.room_shop
	var items: Array = []
	for i in 14:
		items.append({"furnitureId": "decor_plant_%d" % i, "name": "Chậu cây xinh xắn số %d với một cái tên thật dài thật dài" % i, "category": ["DECOR", "PLANT", "RUG", "LIGHT", "TABLE", "SEATING", "WALL"][i % 7], "price": 100 + i * 50, "unlocked": true, "owned": 0})
	shop.set_items(items)
	shop.open()
	await t.process_frame
	await t.process_frame
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	t.check(shop.panel.size.x >= vs.x * 0.40 - 0.5, "UX4: shop >= 40 %% of the width (%.0f of %.0f)" % [shop.panel.size.x, vs.x])
	var chip: Button = shop.cat_bar.get_child(0)
	var sb: StyleBox = chip.get_theme_stylebox("normal")
	t.check(absf(sb.get_margin(SIDE_LEFT) - ScreenLayout.dp(12.0)) < 0.5 and absf(sb.get_margin(SIDE_RIGHT) - ScreenLayout.dp(12.0)) < 0.5, "UX4: 12 dp chip padding")
	t.check(shop.fades_shown()[0], "UX4: the category row shows a scroll-edge fade + arrow")
	var thumbs: Array = []
	var one_line := true
	for row in shop.list.get_children():
		var th: Control = row.find_child("Thumb", true, false)
		thumbs.append(th.size)
		var art: Control = th.get_node_or_null("Art")
		if art != null and absf(art.position.x - ScreenLayout.dp(4.0)) > 0.5:
			thumbs.append(Vector2.ZERO)
		var tl: Label = row.find_child("Title", true, false)
		if tl.autowrap_mode != TextServer.AUTOWRAP_OFF or tl.text_overrun_behavior != TextServer.OVERRUN_TRIM_ELLIPSIS or tl.size.y > tl.get_line_height() * 1.6:
			one_line = false
	t.check(not thumbs.is_empty() and thumbs.all(func(s): return absf(s.x - ScreenLayout.dp(56.0)) < 0.5 and absf(s.y - ScreenLayout.dp(56.0)) < 0.5), "UX4: uniform 56 dp thumbnails, 4 dp inset")
	t.check(one_line, "UX4: one-line ellipsis titles")
	shop.close()

# ---------------------------------------------------------------- UX 7: dp strokes on every screen-space drawing
func _dp_strokes(t) -> void:
	var re := RegEx.new()
	re.compile("draw_(line|arc|polyline|polyline_colors)\\(.*, [0-9.]+(, true)?\\)\\s*$")
	var bad: Array = []
	for f in ["room/room_r2.gd", "room/guest_play.gd", "room/room_hud.gd", "room/room_companion.gd", "room/room_round_f.gd",
			"room/room_round_h.gd", "room/room_shop.gd", "room/room_care_menu.gd", "asa/asa_speech.gd"]:
		var src := FileAccess.get_file_as_string("res://" + f)
		var n := 0
		for line in src.split("\n"):
			n += 1
			if re.search(line) != null:
				bad.append("%s:%d" % [f, n])
	t.check(bad.is_empty(), "UX7: no fixed-px stroke widths in screen-space drawing %s" % str(bad))
