## Round J: the Tết chain (tray, mai vase, lì xì, the Tết chapter), Asa's monthly project, the rain
## frog, the album moment photo, Asa delight, and the tech 7.6 items (life_too_big, resync id,
## deferred retries, in-flight drain on exit, mirrored rain windows, threaded loader override).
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
	_delight_strips(t)
	await _delight_play(t, main)
	await _tet(t, main)
	await _project(t, main)
	await _frog(t, main)
	await _moment_photo(t, main)
	await _world_play(t, main)
	await _bar_album(t, main)
	await _life_cap(t, main)
	await _deferred_and_drain(t)
	await _rain_mirror(t, main)
	_texloader(t)
	await _u4_rain(t, main)
	_rain_glass_only(t, main)
	await _ui_bars(t, main)
	await _u5_xmas_toasts(t, main)
	await _item5(t, main)
	await _minors(t, main)
	_soft_evict(t)
	await _soak(t, main)
	if main.home_sfx != null:
		main.home_sfx.set_enabled(false)
	main.queue_free()
	for i in 3:
		await t.process_frame

func _sent_local(section: String) -> Array:
	var out: Array = []
	for m in tr.received:
		var d = JSON.parse_string(str(m))
		if d is Dictionary and str(d.get("type", "")) == "event.ui":
			var p: Dictionary = d.get("payload", {})
			if str(p.get("action", "")) == "LOCAL_SET" and str(p.get("section", "")) == section:
				out.append(p)
	return out

func _sent(type: String) -> Array:
	var out: Array = []
	for m in tr.received:
		var d = JSON.parse_string(str(m))
		if d is Dictionary and str(d.get("type", "")) == type:
			out.append(d)
	return out

func _life_with(main, extra: Dictionary) -> void:
	var l: Dictionary = main.home_life.life.duplicate(true)
	for k in extra:
		l[k] = extra[k]
	main.home_life.apply(l)

func _result(main, r: Dictionary) -> void:
	main.home_life.result.emit(r)

# ---------------------------------------------------------------- ART: Asa delight
func _delight_strips(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	t.check(ss.ok, "delight: the sprite manifest loads (%s)" % ss.error)
	var bad: Array = []
	for o in ["default", "pajama", "office"]:
		for f in ["E", "S", "W", "N"]:
			var c: Dictionary = ss.outfits.get(o, {}).get(AsaSpriteSet.clip_key("delight", f), {})
			if c.is_empty() or int(c["frames"]) != 8 or not is_equal_approx(float(c["fps"]), 8.0) or bool(c["loop"]):
				bad.append("%s_%s" % [o, f])
	t.check(bad.is_empty(), "delight: 8 frames at 8 fps, plays once, all 3 outfits x 4 facings (bad %s)" % [bad])
	t.check("delight" in AsaSpriteSet.STATES, "delight: a lazy-loaded state like the others")

func _delight_play(t, main) -> void:
	var asa = main.asa_controller().asa
	asa.clear_oneshot()
	var d0: int = asa.delights
	t.check(asa.play_delight() == "delight" and asa.is_delighted(), "delight: plays")
	for i in 22:
		asa.tick(0.05)
	t.check(not asa.is_delighted(), "delight: one pass, back to idle (1 s)")
	asa.set_reduced_motion(true)
	t.check(asa.play_delight() in ["react", "wave"], "delight: reduced motion falls back to react / wave")
	asa.clear_oneshot()
	asa.set_reduced_motion(false)
	var rj: RoomRoundJ = main.room_round_j
	var n0: int = rj.delights
	_result(main, {"accepted": true, "kind": "tet_lixi", "big": true, "coins": 0, "line": ""})
	t.check(rj.delights == n0 + 1 and asa.delights == d0 + 2, "delight: a big win (lì xì / perfect tea / project done) plays it")
	asa.clear_oneshot()
	_result(main, {"accepted": true, "kind": "xmas_star", "big": true})
	t.check(rj.delights == n0 + 1, "delight: the star keeps its own bounce-then-shy path (delight first there)")
	asa.clear_oneshot()
	if rj.chapter_up():
		rj.chapter_card.visible = false
		main.overlay.release("lixi")

# ---------------------------------------------------------------- 1. Tết
func _tet_block(off: int, extra := {}) -> Dictionary:
	var b := {"active": true, "offset": off, "label": "Mùng 1" if off == 0 else "Còn %d ngày nữa là Tết" % -off, "fruits": 2, "full": 5, "max": 7,
		"fruitIds": ["buoi", "chuoi"], "trayToday": false, "canTray": true, "vase": "", "lixiOpen": false,
		"envelopes": [{"id": "mai", "name": "Phong bao hoa mai", "nameEn": "Apricot blossom"}, {"id": "ca_chep", "name": "Phong bao cá chép", "nameEn": "Carp"}, {"id": "den_long", "name": "Phong bao đèn lồng", "nameEn": "Lantern"}],
		"chapter": {"title": "Sáng mùng một", "text": "Câu một. Câu hai. Câu ba. Câu bốn.", "ask": "Mình làm gì nhỉ?", "options": ["Đi hái lộc", "Viết điều ước"], "open": false},
		"lines": ["Sắp Tết rồi nè!"]}
	for k in extra:
		b[k] = extra[k]
	return b

func _tet(t, main) -> void:
	var df = main.room_decor_f
	var rj: RoomRoundJ = main.room_round_j
	_life_with(main, {"event": {"decor": "tet"}, "tet": _tet_block(-4)})
	df.relayout()
	await t.process_frame
	t.check(df.tray_node != null and is_instance_valid(df.tray_node), "Tết: the mâm ngũ quả stands on a free floor cell")
	t.check(df.tray_node.fruits.size() == 2, "Tết: one fruit per day so far (2)")
	t.check(df.can_tray() and df.tet_step_pending(), "Tết: today's fruit waits (glow)")
	var n0 := _sent_local("tet").size()
	t.check(df.tray_today() and df.tray_node.fruits.size() == 3, "Tết: a tap puts today's fruit on the tray at once")
	t.check(not df.tray_today(), "Tết: one fruit a day")
	var s := _sent_local("tet")
	t.check(s.size() == n0 + 1 and str(s[-1]["key"]) == "tray", "Tết: Kotlin keeps the day (LOCAL_SET tet tray)")
	_result(main, {"accepted": true, "kind": "tet_tray", "chapter": 3, "line": "Quýt vàng ươm nè."})
	t.check(main.asa_controller().speech.is_showing(), "Tết: Asa says the fruit's line")
	_life_with(main, {"event": {"decor": "tet"}, "tet": _tet_block(-4, {"fruits": 3, "fruitIds": ["buoi", "chuoi", "quyt"], "trayToday": true, "canTray": false})})
	await t.process_frame
	t.check(df.tray_pending < 0 and df.tray_node.fruits.size() == 3, "Tết: the host's count takes over")
	# the vase: waits glowing at a suggested cell, a tap places it
	t.check(df.vase_waiting and df.vase_node != null, "Tết: the mai vase waits to be placed (approved art)")
	t.check(df.place_vase() and not df.vase_waiting, "Tết: a tap places it")
	var v := _sent_local("tet")
	t.check(str(v[-1]["key"]) == "vase" and str(v[-1]["value"]).split(",").size() == 2, "Tết: the cell goes to Kotlin (%s)" % str(v[-1]["value"]))
	var cell: Vector2i = df.vase_cell
	_life_with(main, {"event": {"decor": "tet"}, "tet": _tet_block(-3, {"vase": "%d,%d" % [cell.x, cell.y], "fruits": 3, "fruitIds": ["buoi", "chuoi", "quyt"]})})
	df.relayout()
	t.check(df.vase_cell == cell and not df.vase_waiting, "Tết: the vase stays where it was put")
	# mùng 1: lì xì
	var hud = main.room_hud
	hud.tip_panel.visible = false
	_life_with(main, {"event": {"decor": "tet"}, "tet": _tet_block(0, {"lixiOpen": true, "vase": "%d,%d" % [cell.x, cell.y]})})
	await t.process_frame
	t.check(rj.lixi_open(), "Tết: on mùng 1 the lì xì opens")
	t.check(rj.show_lixi() and rj.lixi_up(), "Tết: three envelopes")
	var row = rj.lixi_card.find_child("Envelope2", true, false)
	t.check(row is Button and (row as Button).get_global_rect().size.y >= ScreenLayout.dp(48) - 1.0, "Tết: envelopes are real touch targets")
	t.check(main.overlay.showing().has("lixi"), "Tết: the arbiter knows the lì xì card")
	(row as Button).pressed.emit()
	t.check(rj.lixi_picks == [2] and (rj.revealing == 2 or not rj.lixi_up()), "Tết: one pick (round K: the envelope opens on the card)")
	var lx := _sent_local("tet")
	t.check(str(lx[-1]["key"]) == "lixi" and str(lx[-1]["value"]) == "2", "Tết: LOCAL_SET tet lixi 2")
	rj.pick_lixi(0)
	t.check(rj.lixi_picks == [2], "Tết: only once")
	_result(main, {"accepted": true, "kind": "tet_lixi", "coins": 42, "big": true, "line": "Cá chép hoá rồng!", "story": ["Sáng mùng một", "Câu một. Câu hai. Câu ba. Câu bốn."]})
	if rj.revealing >= 0:
		t.check(rj.lixi_up() and rj.reveal_coins == 42 and not rj.chapter_up(), "round K: the coins are revealed on the open envelope first")
		var slip = rj.lixi_card.find_child("Reveal", true, false)
		t.check(slip != null and int(slip.get_meta("coins", 0)) == 42, "round K: ... drawn on the gold slip")
		await t.create_timer(RoomRoundJ.REVEAL_S + 0.3).timeout
		t.check(not rj.lixi_up() and rj.revealing < 0, "round K: then the card closes")
	t.check(rj.chapter_up(), "Tết: the Tết chapter opens after the envelope")
	var opt = rj.chapter_card.find_child("TetOption1", true, false)
	t.check(opt is Button, "Tết: the chapter has its one choice (2 options)")
	(opt as Button).pressed.emit()
	t.check(rj.tet_choices == [1] and not rj.chapter_up(), "Tết: the choice closes it")
	t.check(str(_sent_local("tet")[-1]["key"]) == "choice", "Tết: LOCAL_SET tet choice")
	# Asa's Tết line once a day
	var ctl = main.asa_controller()
	ctl.speech.hide_now() if ctl.speech.has_method("hide_now") else null
	rj._said_day = ""
	rj._tick_tet_line()
	t.check(rj.tet_lines_said.size() <= 1, "Tết: at most one Tết line at a time")
	main.overlay.release("lixi")
	_life_with(main, {"event": {}, "tet": {}})
	df.relayout()
	t.check(df.tray_node == null, "Tết: after mùng 3 the tray goes")

# ---------------------------------------------------------------- 2. Asa's project
func _project(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	_life_with(main, {"project": {"id": "window_garden", "name": "Vườn cửa sổ", "nameEn": "Window garden", "points": 4, "stage": 2, "stages": 5,
		"stageName": "Gieo hạt", "stageNameEn": "Seeds", "done": false, "prop": "plant", "pose": "water", "emote": "sparkle", "hours": [10, 15, 20],
		"closing": "Vườn nhỏ xanh rồi nè!", "leftToday": 2}})
	await t.process_frame
	t.check(rj.show_project_chip(2.0) and rj.project_chip.visible, "project: the stage chip shows")
	var dots = rj.project_chip.get_node("Box/Dots")
	t.check(dots.stage == 2 and dots.stages == 5, "project: 5 visible stages, 2 reached")
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var cr: Rect2 = rj.project_chip.get_global_rect()
	t.check(Rect2(Vector2.ZERO, vs).encloses(cr), "project: the chip is on screen")
	var w0: int = rj.work_sessions
	t.check(rj.maybe_work(true) and rj.work_sessions == w0 + 1, "project: Asa works on it by herself (prop + pose + emote)")
	_result(main, {"accepted": true, "kind": "", "project": "stage:3"})
	t.check(rj.project_moves.back() == "stage:3", "project: a care moves it (chip)")
	main.asa_controller().asa.clear_oneshot()
	_result(main, {"accepted": true, "project": "done", "big": true})
	t.check(rj.project_moves.back() == "done" and main.asa_controller().asa.is_delighted(), "project: completion plays delight and says the closing line")
	main.asa_controller().asa.clear_oneshot()
	_life_with(main, {"project": {"id": "window_garden", "done": true, "stage": 5, "stages": 5}})
	t.check(not rj.maybe_work(true), "project: done -> no more work sessions")

# ---------------------------------------------------------------- G4: the rain frog
func _frog(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	_life_with(main, {"rainVisitor": {"kind": "frog", "seen": false, "line": "Ộp!"}})
	await t.process_frame
	t.check(rj.frog != null and is_instance_valid(rj.frog), "rain: a frog visits the garden on a rainy day")
	rj.frog.on_tap.call()
	t.check(rj.frog_taps == 1 and str(_sent_local("rainVisit")[-1]["key"]) == "frog", "rain: a tap greets it (LOCAL_SET rainVisit frog)")
	_life_with(main, {"rainVisitor": {}})
	await t.process_frame
	t.check(rj.frog == null, "rain: gone when the rain stops")

# ---------------------------------------------------------------- G1: the moment photo
func _moment_photo(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var n0: int = rj.moment_photos.size()
	t.check(rj.auto_photo("cat", 1).ends_with("moment_cat_0.png") and rj.moment_photos.size() == n0 + 1, "album: an unlocked moment takes its own photo")
	t.check(rj.auto_photo("", 1) == "" and rj.auto_photo("cat", 0) == "", "album: no photo without a guest or a step")
	if main.has_method("guest_close_up"):
		main.guest_close_up(false)

# ---------------------------------------------------------------- item 4 / U1 / G3: guest play in the world
func _stay(main, k: String) -> void:
	var g = main.room_guests
	var rf = main.room_round_f
	if rf.play_up():
		rf.play._finish()
	rf._guest_done = {}
	rf._stay_key = ""
	g.arrive(k)
	g.phase = "stay"
	g.pos = g._to
	g._t = 0.0
	g._stay = 60.0
	main.room_hud.tip_panel.visible = false

func _world_play(t, main) -> void:
	var g = main.room_guests
	var rf = main.room_round_f
	var ctl = main.asa_controller()
	ctl.asa.stop()
	_stay(main, "cat")
	t.check(g.sheet_anim() == "sleep", "play: the cat naps before the play")
	var z0: int = main.guest_close_ups
	t.check(rf.play_with_guest() and rf.play_up(), "play: starts")
	t.check(main.guest_close_ups == z0 and not main.guest_cam_on, "play: in the room, no close-up")
	t.check(rf.play_prop != null and rf.play_prop.get_parent() == g and g.playing, "play: a world prop beside the guest (ribbon wand for the cat)")
	t.check(g.sheet_anim() == "idle", "play: the cat wakes for it")
	t.check(rf.asa_faced != "", "play: Asa turns toward the guest (%s)" % rf.asa_faced)
	# round O tech P1: the play clock runs on explicit ticks only (a loaded box's long frames
	# pushed t past the beat before the test's own tick)
	rf.play.set_process(false)
	rf.play.hold = false
	rf.place_play()
	await t.process_frame
	var pr: Rect2 = rf.play.get_global_rect()
	var gr: Rect2 = g.screen_rect()
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	t.check(pr.size.x <= vs.x * 0.3 and pr.size.y <= vs.y * 0.45, "play: the gauge is small (%s of %s)" % [pr.size, vs])
	var gx: float = g.head_point().x
	var hy: float = g.head_point().y   # the sprite rect is padded: the body is the head down
	var body := Rect2(gx - gr.size.x * 0.3, hy - ScreenLayout.dp(4), gr.size.x * 0.6, gr.end.y - hy + ScreenLayout.dp(4))
	t.check(not pr.intersects(body.grow(-2.0)), "play: the gauge sits beside the guest, not on it (%s vs %s)" % [pr, body])
	var ax: float = ctl.asa.get_global_transform_with_canvas().origin.x
	var room_there: bool = (gx - gr.size.x * 0.32 - ScreenLayout.dp(18) - pr.size.x >= 0.0) if gx < ax else (gx + gr.size.x * 0.32 + ScreenLayout.dp(18) + pr.size.x <= vs.x)
	t.check(not room_there or rf.play_side == "guest" or rf.guest_side_blocked, "round K UX 2: on the guest's side when there is room (%s; the door / HUD fill that column: %s)" % [rf.play_side, rf.guest_side_blocked])
	t.check(not rf.play_near or absf(pr.get_center().x - gx) <= gr.size.x * 0.32 + ScreenLayout.dp(10) + pr.size.x * 0.5 + 2.0, "round K UX 2: hugging the guest (%s, guest x %.0f, Asa x %.0f)" % [pr, gx, ax])
	var lines: int = (rf.play.find_child("Title", true, false) as Label).text.split("\n").size()
	t.check(lines <= 2 and Array((rf.play.find_child("Title", true, false) as Label).text.split("\n")).all(func(l): return l.split(" ", false).size() >= 2), "round K UX 2: the instruction fits in 2 lines, no orphan word (%s)" % (rf.play.find_child("Title", true, false) as Label).text.c_escape())
	t.check(pr.get_center().distance_to(gr.get_center()) < gr.size.length() * 0.5 + vs.x * 0.25, "play: ... and close to it (%s vs %s, %s near=%s head=%s asa=%s)" % [pr, gr, rf.play_side, rf.play_near, g.head_point(), main.focus_rects()])
	var sb = rf.play.get_theme_stylebox("panel")
	t.check(str(rf.play.get_meta("painted", "")) == "ui_guest_panel_9s" and is_equal_approx(sb.content_margin_left, ScreenLayout.dp(8)) and is_equal_approx(sb.content_margin_top, ScreenLayout.dp(8)), "ART: the guest play panel is the hand-drawn 9-slice (content margin dp 8)")
	t.check(rf.play.tray_on and GuestPlay.TIME_BAR_Y < 0.9, "ART: the gauge sits on the painted tray, the time bar at 0.88 h")
	# the ribbon swings: the cat paws up at its low point
	await t.process_frame
	t.check(not GuestPlayProp.ribbon_art().is_empty() and rf.play_prop.ribbon_sprites_drawn > 0, "ART: the approved ribbon v2 + wand are the cat's world prop (scale %.1f)" % GuestPlayProp.RIBBON_SCALE)
	var grr: Rect2 = g.guest_rect_at(g.pos)
	var pom: Vector2 = rf.play_prop.ribbon_pivot() + Vector2(0, 68.0)
	t.check(grr.grow(4.0).has_point(pom), "ART: at the low point the pompom hangs at the cat's face (%s in %s)" % [pom, grr])
	rf.play.tick(rf.play.land_s - rf.play.t)
	t.check(rf.play_prop.paw() > 0.9 and rf.play_prop.offset().y < -4.0, "play: the cat paws at the ribbon (%.2f)" % rf.play_prop.paw())
	var pets0: int = g.pets
	t.check(rf.play.tap(), "play: the tap on the beat is good")
	t.check(g.pets == pets0, "play (round L P3 12): no pet on the tap itself, it waits for Kotlin's accept")
	for i in 10:
		rf.play.tick(0.1)
	t.check(not rf.play_up() and not g.playing and rf.play_prop == null, "play: over -> the prop goes, the guest settles")
	# T3: Kotlin refuses -> no hearts, a gentle line
	var h0: int = main.room_juice.heart_calls if main.room_juice != null else -1
	main.home_life.result.emit({"accepted": false, "reason": "played_enough"})
	t.check(rf.play_rejects.back() == "played_enough", "T3: played_enough is handled")
	if h0 >= 0:
		t.check(main.room_juice.heart_calls == h0, "T3: no optimistic hearts")
	# the puppy chases the approved ball prop
	_stay(main, "puppy")
	ctl.speech.clear()
	t.check(rf.play_with_guest() and rf.play.mode == "ball", "play: the puppy's ball")
	rf.play.hold = false
	t.check(rf.play_prop.ball != null and rf.play_prop.ball.kind == "ball", "play: the approved ball floor prop rolls in")
	rf.play.tick(rf.play.land_s + 0.4)
	rf.play_prop._process(0.0)
	t.check(absf(rf.play_prop.offset().x) > 4.0, "play: the puppy chases it (%s)" % rf.play_prop.offset())
	rf.play._finish()
	# the bird hops along
	_stay(main, "bird")
	if rf.play_with_guest():
		rf.play.hold = false
		var ys: Array = []
		for i in 12:
			rf.play.tick(0.05)
			ys.append(rf.play_prop.offset().y)
		t.check(ys.min() < -5.0, "play: the bird hops along (%.1f)" % ys.min())
		rf.play._finish()
	# wait for the guest's strip
	var gs = g.gs
	if gs != null and gs.known("rabbit"):
		_stay(main, "rabbit")
		gs.release("rabbit")
		var w0: int = rf.play_waits
		t.check(rf.play_with_guest(), "play: rabbit")
		if not gs.loaded_kind("rabbit"):
			t.check(rf.play_waits == w0 + 1 and rf.play.hold, "U1: the play waits for the guest's strip")
			var t0: float = rf.play.t
			rf.play.tick(0.5)
			t.check(rf.play.t == t0, "U1: no clock while it waits")
		for i in 6:
			await t.process_frame
		rf._tick_play_hold(2.0)
		t.check(not rf.play.hold, "U1: then it starts")
		rf.play._finish()
	# G3: levels
	var p1 := GuestPlay.make("puppy", 3, false, 1)
	t.check(p1.land2_s > p1.land_s and p1.need_taps() == 2 and p1.window_s() < GuestPlay.WINDOW_S, "G3: level 1 = a second beat and a smaller window")
	p1.tick(p1.land_s)
	p1.tap()
	p1.tick(p1.land2_s - p1.land_s)
	p1.tap()
	t.check(p1.result_tier() == "great", "G3: both beats = great")
	p1.free()
	var p2 := GuestPlay.make("squirrel", 7, false, 2)
	t.check(p2.pots == 4 and p2.acorn_pot < 4 and p2.find_child("Pot_3", true, false) != null, "G3: 10+ visits = 4 pots for the squirrel")
	p2.free()
	var p0 := GuestPlay.make("squirrel", 7, false, 0)
	t.check(p0.pots == 3, "G3: 3 pots before")
	p0.free()
	if main.room_guests != null:
		main.room_guests.leave()

# ---------------------------------------------------------------- U2 / U3 / G4 / U5 / minors
func _treats6(fed_cat := false) -> Array:
	var out: Array = []
	for k in ["cat", "rabbit", "bird", "puppy", "hamster", "squirrel"]:
		var e := {"kind": k, "name": "" if k == "puppy" else k.capitalize(), "visits": 11 if k == "cat" else 0, "playGreats": 0, "momentAt": [3, 10, 25],
			"momentList": [{"step": 1, "at": 3, "got": k == "cat", "date": "2026-11-20", "line": "a"}, {"step": 2, "at": 10, "got": k == "cat", "line": "b"}, {"step": 3, "at": 25, "got": false, "line": "c"}],
			"souvenirs": [], "options": [{"id": "fish", "name": "cá khô", "nameEn": "dried fish"}, {"id": "carrot", "name": "cà rốt", "nameEn": "carrot"}],
			"sniff": 1, "clue": "Hôm nay bé cứ đào đào sàn nhà.", "clue2": "Gợi ý nè: bé thích món giòn, dài dài.", "fedToday": fed_cat and k == "cat", "playLevel": 0}
		if k == "puppy":
			e.erase("name")
		out.append(e)
	return out

func _bar_album(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	main.home_life.life["treats"] = _treats6()
	main.home_life.life["stamps"] = [{"week": "2026-W48", "name": "Tem Trang sách nhỏ", "nameEn": "Little page stamp", "piece": "armchair_peach"}]
	main.home_life.life["skills"] = {"teaPerfect": 6, "dishes": ["trung_cuon"]}
	_stay(main, "cat")
	main.asa_controller().speech.clear()
	rf._bar_kind = ""
	rf._tick_guest_bar()
	await t.process_frame
	rf._tick_guest_bar()
	t.check(rf.guest_bar_up(), "U3: the bar shows")
	var br: Rect2 = rf.guest_bar.get_global_rect()
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	t.check(rf.guest_bar_side == "dock" and not rf.bar_tail_shown(), "U3: docked, no tail")
	t.check(br.position.x >= ScreenLayout.dp(20) and br.end.y <= vs.y - ScreenLayout.dp(20), "U3: never at the screen edge (%s)" % br)
	if rf.bar_spot == "bottom_left":
		t.check(br.get_center().x < vs.x * 0.5 and br.get_center().y > vs.y * 0.5, "U3: the fixed bottom-left spot")
	t.check(not br.intersects(g.screen_rect()), "U3: clear of the guest")
	var fr: Array = main.focus_rects()
	t.check(fr.is_empty() or rf.bar_spot == "free" or not br.intersects(fr[0]), "U3: clear of Asa")
	var b0: Rect2 = br
	# round O tech P1: the scene stands still while the bar is watched (on a loaded real-renderer
	# box Asa's idle walk / the guest's stay timer moved the very rects the bar steps around)
	var ctl_p: bool = main.asa_controller().is_processing()
	var g_p: bool = g.is_processing()
	main.asa_controller().asa.stop()
	main.asa_controller().set_process(false)
	g.set_process(false)
	for i in 5:
		await t.process_frame
		rf._tick_guest_bar()
	t.check(rf.guest_bar.get_global_rect().position.is_equal_approx(b0.position), "U3: one fixed spot (no moving) (%s -> %s)" % [b0.position, rf.guest_bar.get_global_rect().position])
	main.asa_controller().set_process(ctl_p)
	g.set_process(g_p)
	var names: Array = []
	for b in rf.guest_bar.get_node("Treats").get_children():
		names.append((b as Button).text)
	t.check(names.size() == 2 and names[0] == "Cá khô" and names[1] == "Cà rốt", "U3: chip labels in sentence case (%s)" % [names])
	# G4: the guest sniffs toward the favourite's floor prop (round L P2 5: only with the second hint)
	t.check(rf.sniff_target == -1, "round L P2 5: the first clue does not lean toward the answer")
	var cl0: Array = rf.clues_said.duplicate()
	rf.give_clue2(str(g.kind))
	t.check(rf.clue2_said >= 1 and (rf.clues_said.size() == cl0.size() + 1) and (cl0.is_empty() or str(rf.clues_said.back()[1]) != str(cl0.back()[1])), "round L P2 5: the second hint is its own text")
	t.check(rf.option_props.size() == 2 and rf.sniff_target == 1 and g.leans > 0, "G4: the offered treats lie on the floor and the guest sniffs toward one (%d)" % rf.sniff_target)
	var lp: Vector2 = g.lean_to
	t.check(lp.is_equal_approx((rf.option_props[1] as Node2D).position), "G4: toward the favourite's prop")
	var riddle_ok := true
	for c in rf.clues_said:
		if str(c[1]).contains("cà rốt") or str(c[1]).contains("Cà rốt"):
			riddle_ok = false
	t.check(riddle_ok, "G4: the riddle never names the answer")
	# fed today
	main.home_life.life["treats"] = _treats6(true)
	rf._tick_guest_bar()
	var fed: Label = rf.guest_bar.get_node_or_null("Fed")
	t.check(fed != null and fed.visible and fed.text == "Đã cho ăn hôm nay" and not rf.guest_bar.get_node("Treats").visible, "U3: 'Đã cho ăn hôm nay' instead of the treats")
	# the floor treat beside the guest, not under it
	rf._show_treat("cat", "fish")
	var tn: Node2D = rf.treat_node
	var grl: Rect2 = g.guest_rect_at(g.pos)
	t.check(tn != null and not grl.has_point(tn.position), "U3: the fish is beside the guest's feet, not under it (%s vs %s)" % [tn.position, grl])
	g.phase = "idle"
	rf._tick_guest_bar()
	# U2: the album
	var comp = main.room_companion
	comp.open_card("album")
	await t.process_frame
	await t.process_frame
	var pup: Node = comp.body.find_child("Species_puppy", true, false)
	var nl: Label = pup.find_child("Name", true, false) if pup != null else null
	t.check(nl != null and nl.text.begins_with("Cún con"), "U2: a species without a name reads its word, not the kind (%s)" % (nl.text if nl != null else "-"))
	var cat: Node = comp.body.find_child("Species_cat", true, false)
	var mom: GridContainer = cat.find_child("Moments", true, false)
	t.check(mom.get_parent() is CenterContainer, "U2: the grid is centred")
	var d0: Label = mom.get_child(0).find_child("Date", true, false)
	var d1: Label = mom.get_child(1).find_child("Date", true, false)
	t.check(d0 != null and d0.text == "20/11", "U2: the moment shows its real date (%s)" % (d0.text if d0 != null else "-"))
	t.check(d1 != null and d1.text == "", "U2: no date known -> nothing, never 'x'")
	# round N P3 11: a real thumbnail now when the guest's sprite / photo exists, else the soft icon
	t.check(mom.get_child(0).find_child("SoftIcon", true, false) != null or mom.get_child(0).find_child("Photo", true, false) != null, "U2: a soft icon or a real thumbnail, not the heavy-outlined heart")
	var src := FileAccess.get_file_as_string("res://room/room_companion.gd")
	t.check(not src.contains('"date": "" if not got else "x"') and not src.contains('"x" if bool(sv.get'), "U2: no hard-coded 'x' dates")
	var st: Node = comp.body.find_child("Stamps", true, false)
	t.check(st != null and st.get_child_count() == 1 and comp.body.find_child("Skills", true, false) != null, "G2 / G3: the stamps page (real names) and the skill counters")
	comp.close()
	await t.process_frame
	# U5: a minigame clears Asa's stale bubble
	var ctl = main.asa_controller()
	ctl.speech.say("Cún con chạy vòng vòng kìa!", ctl.asa)
	var r2 = main.room_r2
	if r2.begin_micro("tea"):
		t.check(not ctl.speech.is_showing(), "U5: the tea minigame starts with a clean bubble")
		r2.cancel_micro()
	# minors
	var shop: Array = DemoScene.shop()
	t.check(str(shop[0]["name"]) == "Chậu cây nhỏ", "minor: 'Cây nhỏ A' is 'Chậu cây nhỏ'")
	t.check(str(RoomRoundH.T_VI["recap_care"]).contains("%d\u00a0"), "minor: recap numbers keep their nouns (no-break space)")

# ---------------------------------------------------------------- T2 / T4
func _life_cap(t, main) -> void:
	var hl = main.home_life
	hl._life_healed()
	var u0: int = hl.life_too_big_updates
	var s0: int = hl.life_resyncs_sent
	var life0: Dictionary = hl.life.duplicate(true)
	hl.on_update({"result": {"accepted": true, "kind": "treat", "line": "x"}, "error": "life_too_big"})
	t.check(hl.life_too_big_updates == u0 + 1 and hl.life_resyncs_sent == s0 + 1, "T2: a result-only life.update (life_too_big) asks a life-only resync")
	t.check(hl.life == life0, "T2: the old life stays until the trimmed one comes")
	var rs := _sent("request.resync")
	t.check(not rs.is_empty() and str(rs[-1]["id"]) == hl.life_resync_id, "T4: the resync id is remembered")
	var w0: float = hl.life_resync_wait
	var ig0: int = hl.life_errors_ignored
	hl.on_life_error("someone-else")
	t.check(hl.life_errors_ignored == ig0 + 1 and is_equal_approx(hl.life_resync_wait, w0), "T4: an error answering another request is ignored (no loop)")
	r7.tr.push(JSON.stringify({"v": 1, "id": "h-1", "type": "engine.error", "replyTo": hl.life_resync_id, "payload": {"code": "life_too_big", "detail": "x"}}))
	await t.process_frame
	t.check(is_equal_approx(hl.life_resync_wait, w0 * 2.0), "T4: the answer to OUR resync backs off")
	var trimmed: Dictionary = life0.duplicate(true)
	trimmed["trimmed"] = true
	r7._push("scene.life", {"life": trimmed, "lifeRev": 99})
	await t.process_frame
	t.check(not hl.life_resync_inflight and bool(hl.life.get("trimmed", false)), "T4: a trimmed life heals it")
	hl._life_healed()

# ---------------------------------------------------------------- T5
func _deferred_and_drain(t) -> void:
	var gs := GuestSheets.new().load_from(GuestSheets.PATH, true)
	gs.deferred["fox"] = true
	var r0 := gs.deferred_retries
	gs.poll()
	gs.poll()
	gs.poll()
	t.check(gs.deferred_retries == r0 + 1, "T5: deferred kinds retry only when the resident bytes change (%d)" % (gs.deferred_retries - r0))
	gs.deferred.clear()
	gs.request("bird")
	var pend := gs.pending.size()
	# round K T8: one load surely in flight (a real texture path through TexLoader)
	var fake := "res://assets/ui_bars/ui_tea_plate_1x.png"
	if TexLoader.requested.has(fake):
		TexLoader.fetch(fake)
	if TexLoader.request(fake, "test_r10") == OK:
		gs.pending[fake] = ["bird", "idle", "E", 0]
		GuestSheets.in_flight[fake] = {"kind": "bird", "bytes": 4096}
	pend = gs.pending.size()
	var t0 := Time.get_ticks_usec()
	var n := gs.drain()
	t.check(n == pend and gs.pending.is_empty(), "T5: drain() hands over this guest's in-flight loads (%d)" % n)
	var drain_ms := [(Time.get_ticks_usec() - t0) / 1000.0]
	t.check(GuestSheets.orphans.size() >= 1 and GuestSheets.in_flight.has(fake), "round K T8: ... left to finish in the background (%d)" % GuestSheets.orphans.size())
	# round L tech P2 3: "without blocking" is gated on avg / p95 over repeats (a fresh in-flight load each)
	for rep in 6:
		var fk := "res://assets/ui_bars/ui_tea_plate_%dx.png" % (1 + rep % 2)
		# round O tech P1: the previous repeat's orphan of this path is collected first (a second
		# request on a path in flight was 5 of the run's dup_requests); outside the timed drain
		if TexLoader.requested.has(fk):
			TexLoader.fetch(fk)
			GuestSheets.orphans.erase(fk)
			GuestSheets.in_flight.erase(fk)
		if not ResourceLoader.exists(fk) or TexLoader.request(fk, "test_r10") != OK:
			continue
		gs.pending[fk] = ["bird", "idle", "E", 0]
		GuestSheets.in_flight[fk] = {"kind": "bird", "bytes": 4096}
		var t1 := Time.get_ticks_usec()
		gs.drain()
		drain_ms.append((Time.get_ticks_usec() - t1) / 1000.0)
	t.check(TestTiming.ok("drain()", drain_ms, 5.0), "round K T8: ... without blocking (avg / p95 %s)" % [TestTiming.stats(drain_ms)])
	for i in 20:
		await t.process_frame
		GuestSheets.poll_orphans()
		if GuestSheets.orphans.is_empty():
			break
	t.check(GuestSheets.orphans.is_empty() and GuestSheets.in_flight_bytes() == 0, "round K T8: the finished loads are discarded and their bytes forgotten")
	gs.release("bird")
	var v := RoomVisitor.new()
	t.check(v.has_method("_exit_tree") and "drained_on_exit" in v, "T5: RoomVisitor drains on exit")
	v.free()
	var g := RoomGuests.new()
	t.check(g.has_method("_exit_tree") and "drained_on_exit" in g, "T5: RoomGuests drains on exit")
	g.free()

func _rain_mirror(t, main) -> void:
	var fake := FurnitureNode.new()
	fake.furniture_id = "window_curtain_pink"
	fake.frame = {"region": Rect2(0, 0, 4, 4), "anchor": Vector2.ZERO, "texture": null}
	var keys: Array = []
	for r in 4:
		fake.rotation_q = r
		keys.append(RainWindowArt.key_for(fake))
	t.check(keys[2] == keys[0] and keys[3] == keys[1] and keys[0] != "", "T5: rotations 2 / 3 reuse the f0 / f1 rain art (%s)" % [keys])
	fake.rotation_q = 2
	t.check(RainWindowArt.mirrored(fake), "T5: ... mirrored")
	fake.rotation_q = 1
	t.check(not RainWindowArt.mirrored(fake), "T5: rotations 0 / 1 are not mirrored")
	fake.free()

func _texloader(t) -> void:
	var env := OS.get_environment("ASAHOME_TEXLOADER_FORCE_THREAD")
	if env == "1":
		t.check(TexLoader.threaded(), "T1: ASAHOME_TEXLOADER_FORCE_THREAD=1 forces worker-thread loads")
	else:
		t.check(TexLoader.threaded() == not (DisplayServer.get_name() == "headless"), "T1: headless loads on the main thread unless forced")

# ---------------------------------------------------------------- review round J U4 / U5 / item 5 / minors / TECH
func _u4_rain(t, main) -> void:
	var garden = main.room_surround.garden
	var amb = main.room_ambient
	garden.reduced_motion = false
	garden.set_weather("rain")
	main.room_surround._sync_rain()
	var near_len := 0.0
	var far_len := 0.0
	for d in garden._rain:
		if d["near"]:
			near_len = maxf(near_len, float(d["len"]))
		else:
			far_len = maxf(far_len, float(d["len"]))
	t.check(near_len >= 38.0 and far_len >= 20.0, "U4: longer rain streaks (near %.0f, far %.0f dp)" % [near_len, far_len])
	t.check(garden._rain.all(func(d): return float(d["a"]) >= 0.45), "U4: higher-alpha streaks")
	var w0: int = garden.rain_washes
	garden.cv.queue_redraw()
	await t.process_frame
	await t.process_frame
	t.check(garden.rain_washes > w0, "U4: the grey wash is drawn on the garden layer (behind the room)")
	t.check(amb.raining and amb.lamps_lit() and amb.light_color().r > amb.light_color().b, "U4: the interior stays warm with the lamps on")
	# round L tech P2 4: the staging (copy + defringe) moved to asahome-stage-assets.sh, which the export sources
	var ex := FileAccess.get_file_as_string("res://../../scripts/asahome-export-engine.sh")
	var sh := FileAccess.get_file_as_string("res://../../scripts/asahome-stage-assets.sh")
	if ex != "":
		t.check(ex.contains("asahome-stage-assets.sh") and sh.contains("rain_window") and sh.contains("asahome-defringe.py"), "U4: the export defringes the window_v2 rain frames (via the shared stage script)")
	garden.set_weather("clear")
	main.room_surround._sync_rain()

func _rain_glass_only(t, main) -> void:
	var life = main.room_life
	main.room_surround.set_weather("rain")
	main.room_surround._sync_rain()
	var fake := FurnitureNode.new()
	fake.furniture_id = "window_round_blue"
	var n := Node2D.new()
	var s0: int = life.glass_skipped_rain
	life._draw_glass(n, fake)
	t.check(life.glass_skipped_rain == s0 + 1, "rain: the code-drawn glass (0.62 sky) is skipped completely while it rains")
	n.free()
	fake.free()
	var p := "res://assets/seasonal/rain_window/overlays/window_curtain_pink_rain_glass_v2_f0_l0.png"
	if ResourceLoader.exists(p):
		var img: Image = (load(p) as Texture2D).get_image()
		var soft := 0
		for y in img.get_height():
			for x in img.get_width():
				var a := img.get_pixel(x, y).a
				if a > 0.02 and a < 0.98:
					soft += 1
		t.check(soft > 50, "rain: the glass overlay's hard pane edge got a one-pixel alpha ramp at export (%d soft px)" % soft)
	main.room_surround.set_weather("clear")
	main.room_surround._sync_rain()

func _ui_bars(t, main) -> void:
	# the chooser: smallest variant with >= the on-screen px, else the largest (3x optional)
	var ks := UiBars.available(UiBars.DIR, "ui_tea_panel_9s")
	t.check(ks.has(1) and ks.has(2), "ART: ui_bars 1x and 2x are there (%s)" % [ks])
	var top: int = ks.back()
	t.check(UiBars.pick_k(UiBars.DIR, "ui_tea_panel_9s", 2.745) == 3 and UiBars.pick_k(UiBars.DIR, "ui_tea_panel_9s", 1.65) == 2, "ART: the r10 phone (cpd 1.83 x stretch 1.5 = 2.745) gets 3x, native 1.65 gets 2x")
	t.check(UiBars.pick_k(UiBars.DIR, "ui_tea_panel_9s", 0.9) == 1 and UiBars.pick_k(UiBars.DIR, "ui_tea_panel_9s", 1.0) == 1 and UiBars.pick_k(UiBars.DIR, "ui_tea_panel_9s", 1.2) == 2 and UiBars.pick_k(UiBars.DIR, "ui_tea_panel_9s", 2.0) == 2 and UiBars.pick_k(UiBars.DIR, "ui_tea_panel_9s", 2.75) == top, "ART: the smallest variant that covers the on-screen size, else the largest")
	t.check(UiBars.pick_k(UiBars.ICON_DIR, "guest_icon_heart", 1.5) == 2 and UiBars.pick_k(UiBars.ICON_DIR, "guest_icon_heart", 2.75) == UiBars.available(UiBars.ICON_DIR, "guest_icon_heart").back(), "ART: the guest icons use the same chooser")
	var src := FileAccess.get_file_as_string("res://room/ui_bars.gd")
	t.check(UiBars.KS.has(3) and not src.contains("> 1.5"), "ART: a 3x drops in without code changes; no fixed cpd threshold")
	t.check(ks == [1, 2, 3], "ART: ui_bars v2 ships 1x / 2x / 3x (%s)" % [ks])
	for k in ks:
		var tx := UiBars.tex_k(UiBars.DIR, "ui_guest_gauge_9s", k)
		if tx == null:
			continue
		var img := tx.get_image()
		var m: int = 12 * k
		var x := img.get_width() - 2
		var lo := 1.0
		for y in range(m, img.get_height() - m):
			lo = minf(lo, img.get_pixel(x, y).a)
		t.check(lo >= 0.97, "ART: the tray's right edge strip has no see-through pixel to stretch into a streak at %dx (min alpha %.2f)" % [k, lo])
	# the guest bar: hand-drawn icons, chosen for the real size; a used chip fades to 0.45
	var rf = main.room_round_f
	rf._fill_guest_bar("cat")
	await t.process_frame
	var spc := UiBars.screen_per_canvas(rf.guest_bar)
	var icons_ok := 0
	var chips := 0
	for b in rf.guest_bar.get_node("Treats").get_children() + rf.guest_bar.get_node("Acts").get_children():
		var ic = b.get_node_or_null("Icon")
		chips += 1
		if ic is TextureRect and (ic as TextureRect).texture != null:
			var need: float = ic.size.y * spc
			var have: float = (ic as TextureRect).texture.get_height()
			var top_px: float = 24.0 * float(UiBars.available(UiBars.ICON_DIR, "guest_icon_" + str(ic.get_meta("icon_id"))).back())
			if have >= need - 0.5 or have == top_px:
				icons_ok += 1
	t.check(chips >= 3 and icons_ok == chips, "ART: every guest chip shows a hand-drawn icon, not upscaled when a variant fits (%d / %d, need %.0f px)" % [icons_ok, chips, ScreenLayout.dp(24) * spc])
	var sit: Button = rf.guest_bar.get_node("Acts/Sit")
	sit.disabled = true
	rf._fade_used_chips()
	var dsb := sit.get_theme_stylebox("disabled")
	t.check(sit.modulate.a == 1.0 and is_equal_approx((sit.get_node("Icon") as CanvasItem).modulate.a, 0.45) and dsb is StyleBoxFlat and (dsb as StyleBoxFlat).bg_color.a == 1.0, "ART (round K UX 1): a used guest chip is a solid faded pill, its icon at 0.45")
	sit.disabled = false
	rf._fade_used_chips()
	var r2 = main.room_r2
	var ctl = main.asa_controller()
	ctl.asa.stop()
	r2.start_care("tea", {"accepted": true})
	await t.process_frame
	r2.gauge.queue_redraw()
	await t.process_frame
	var ms = r2.micro.get_theme_stylebox("panel")
	t.check(r2.micro_styled == "tea" and str(r2.micro.get_meta("painted", "")) == "ui_tea_panel_9s" and ms.content_margin_left == 18.0 and ms.content_margin_top == 12.0, "ART: the tea panel is the hand-drawn card (content 18 / 12)")
	var pk := int(r2.micro.get_meta("painted_k", 0))
	var need_k := ScreenLayout.dp(1.0) * UiBars.screen_per_canvas(r2.micro)
	t.check(pk > 0 and (float(pk) >= need_k - 0.01 or pk == top), "ART: the tea card variant is not upscaled on screen (%dx for %.2f)" % [pk, need_k])
	t.check(r2.saucers_drawn > 0, "ART: the tea saucer replaces the pink disc")
	r2.cancel_micro()
	r2._style_micro("cook")
	t.check(r2.micro.get_theme_stylebox("panel") is StyleBoxFlat and r2.checklist.get_theme_stylebox("panel") is StyleBoxFlat, "ART: other panels keep the shared flat style")
	await t.process_frame

func _u5_xmas_toasts(t, main) -> void:
	var art := RoomXmasArt.get_art()
	if art.ok:
		var tn := RoomXmasArt.TreeNode.new()
		tn.art = art
		tn.ornaments_shown = 2
		tn.can_hang = true
		main.add_child(tn)
		await t.process_frame
		var src := FileAccess.get_file_as_string("res://room/room_xmas_art.gd")
		t.check(not src.contains("draw_circle(o + b.get_center(), 7.0"), "U5: no ghost slot circle where the ornament will hang")
		tn.hang_one()
		for i in 3:
			tn.queue_redraw()
			await t.process_frame
		t.check(tn.pops > 0, "U5: the hung ornament pops (scale) with a sparkle (%d)" % tn.pops)
		tn.queue_free()
		await t.process_frame
	art = null
	var cam = main.camera
	var hud = main.room_hud
	main.overlay.season_t = 0.0
	main.overlay.season_moment(1.0)   # the ornament / star moment frames the tree
	# round O tech P1: simulated time (10 x 50 ms of the HUD's chip fade), not a frame count: under
	# load 20 real frames could outlast the 1 s moment
	for i in 10:
		hud._tick_zoom_chips(0.05)
	t.check(hud.chips_zoom_hidden and (hud.status_bar == null or hud.status_bar.modulate.a < 0.5), "U5: while the tree is the subject the top chips fade so the star stays visible (%s %s)" % [hud.chips_zoom_hidden, main.overlay.scene_busy()])
	main.overlay.season_t = 0.0
	await t.create_timer(0.6).timeout
	t.check(not hud.chips_zoom_hidden and (hud.status_bar == null or hud.status_bar.modulate.a > 0.9), "U5: ... and come back after it (%s %s a=%.2f)" % [hud.chips_zoom_hidden, main.overlay.scene_busy(), hud.status_bar.modulate.a if hud.status_bar != null else -1.0])
	var z0: float = cam.target_zoom
	var comp0: bool = cam.companion
	cam.companion = false
	cam.target_zoom = cam.fit_zoom * 1.6
	hud._tick_zoom_chips(0.016)
	var busy: String = main.overlay.scene_busy()
	t.check(busy != "close_up" or hud.chips_zoom_hidden, "U5: a pinch close-up hides them too (%s)" % busy)
	cam.companion = comp0
	cam.target_zoom = z0
	for i in 20:
		await t.process_frame
	var blk = hud.toast_blocker
	hud.toast_blocker = Callable()
	hud._toast_queue.clear()
	hud.toast("")
	hud.toast("Một")
	hud.toast("Hai")
	await t.process_frame
	t.check(hud.toast_next != null and hud.toast_next.visible and hud.toast_next.text == "Hai", "U5: toasts stack (the next one peeks under the current) (%s %s q=%s blk=%s)" % [hud.toast_next.visible if hud.toast_next != null else null, hud.toast_label.visible, hud.pending_toasts(), hud._toast_blocked()])
	t.check(hud.toast_next.position.y >= hud.toast_label.position.y + hud.toast_label.size.y, "U5: ... below it")
	t.check(hud.toast_next.get_theme_stylebox("normal") is StyleBoxFlat and (hud.toast_next.get_theme_stylebox("normal") as StyleBoxFlat).bg_color == RoomHud.toast_style().bg_color, "U5: one toast style (the HUD pill)")
	var shop = main.room_shop
	if shop != null and shop.get("toast_label") != null:
		var ssb = shop.toast_label.get_theme_stylebox("normal")
		t.check(ssb is StyleBoxFlat and (ssb as StyleBoxFlat).bg_color == RoomHud.toast_style().bg_color, "U5: the shop toast uses the same pill")
	hud.toast("")
	hud._toast_queue.clear()
	await t.process_frame
	hud.toast_blocker = blk

func _item5(t, main) -> void:
	var hud = main.room_hud
	hud.set_more_open(true)
	var count := func() -> int: return hud.more_row.get_children().filter(func(c): return c.visible).size()
	var was: bool = hud.wants(hud.btn_wish)
	hud._want(hud.btn_wish, false)
	var n0: int = count.call()
	hud._want(hud.btn_wish, true)
	var n1: int = count.call()
	t.check(n0 == n1 and n0 >= 6, "item 5: the Thêm panel keeps its item count (%d / %d)" % [n0, n1])
	hud._want(hud.btn_wish, false)
	t.check(hud.btn_wish.disabled and (hud.btn_wish.get_node("Lock") as CanvasItem).visible and (hud.btn_wish.get_node("Icon") as CanvasItem).modulate.a < 0.5, "item 5 (round K UX 7): a feature not open yet stays in its slot, a locked tile")
	hud._want(hud.btn_wish, was)
	hud.set_more_open(false)
	# the bird's note badge keeps clear of the speech bubble
	var ctl = main.asa_controller()
	ctl.speech.say("Suỵt, mình ngắm bạn chim một lát nha.", ctl.asa)
	ctl.emote.pop("note")
	for i in 4:
		await t.process_frame
	var br: Rect2 = ctl.emote.badge_rect()
	var bub: Rect2 = ctl.speech.panel.get_global_rect()
	t.check(not br.has_area() or not br.intersects(bub.grow(4.0)), "item 5: the bird's note badge does not touch the bubble (%s vs %s)" % [br, bub])
	ctl.emote.clear()
	# the tier label keeps a gap from the bubble
	hud.show_tier_slot("Bạn thân · bậc 3", 3.0)
	for i in 3:
		await t.process_frame
	t.check(hud.tier_clear(), "item 5: the tier label clears the bubble by a gap (%s)" % hud.tier_rect())
	hud.tier_label.visible = false
	ctl.speech.clear()
	# the story card shrinks before it covers Asa / the guest
	var rf = main.room_round_f
	rf._build_story_card("Asa nên làm gì tiếp nè?", ["Đi dạo vườn sau mưa", "Ngồi đọc sách bên cửa sổ", "Pha một ấm trà"])
	await t.process_frame
	var fr: Array = main.focus_rects()
	var covers: bool = not fr.is_empty() and rf.story_rect_now.intersects(fr[0])
	t.check(not covers or rf.story_scale < 1.0, "item 5: the story card does not cover Asa (scale %.2f)" % rf.story_scale)
	t.check(rf.story_card.scale.x == rf.story_scale, "item 5: ... the card is drawn at the chosen scale")
	rf.story_card.visible = false

func _minors(t, main) -> void:
	var sky = main.room_surround.sky
	var vs: Vector2 = sky._view()
	var a0 = sky.avoid
	var block := Rect2(RoomSky.MOON_SPOTS[0] * vs - Vector2(30, 30), Vector2(60, 60))
	sky.avoid = func() -> Array: return [block]
	var p: Vector2 = sky.moon_point(vs)
	t.check(sky.moon_spot != 0 and not Rect2(p - Vector2(44, 44), Vector2(88, 88)).intersects(block), "minor: the moon moves off a HUD button (Sắp xếp) (spot %d)" % sky.moon_spot)
	sky.avoid = a0
	var amb = main.room_ambient
	var src := FileAccess.get_file_as_string("res://room/room_ambient.gd")
	t.check(src.contains("(1.7 if night else 0.8)"), "minor: the night lamp pool falls off over a wider area")
	var shop = main.room_shop
	if shop != null and shop.has_method("_chip"):
		var c: Button = shop._chip("Tất cả", true)
		t.check((c.get_theme_stylebox("normal") as StyleBoxFlat).bg_color == UiKit.CHIP_ON, "minor: the shop's selected chip uses the one chip colour")
		c.free()
	var b := Button.new()
	RoomCompanion._style_selected_tab(b)
	t.check((b.get_theme_stylebox("normal") as StyleBoxFlat).bg_color == UiKit.CHIP_ON, "minor: the album's selected tab uses the same colour")
	b.free()
	var lines: Dictionary = AsaLinesG.POOLS
	if not lines.is_empty():
		var cat2 := str(lines["moment_cat_v2"])
		var ham1 := str(lines["moment_hamster_v1"])
		t.check(cat2.contains("banh") and not cat2.contains("ruy băng"), "minor: the cat's ball moment talks about the ball")
		t.check(not ham1.contains("bánh xe"), "minor: the hamster's moment has no wheel it does not show")

func _soft_evict(t) -> void:
	var b0 := TextureLedger.budget_bytes
	var art := RoomTetArt.get_art()   # held: in use, never evicted
	RainWindowArt.get_art()           # nobody holds it: idle
	var e0 := TextureLedger.soft_evicts
	TextureLedger.budget_bytes = 1
	TextureLedger.check_budget()
	TextureLedger.budget_bytes = b0
	t.check(TextureLedger.soft_evicts > e0, "TECH: over the budget the idle caches are released (%d)" % (TextureLedger.soft_evicts - e0))
	t.check(RainWindowArt._cache == null, "TECH: ... the idle seasonal cache went")
	t.check(RoomTetArt._cache != null and RoomTetArt._cache == art, "TECH: ... a cache in use is never evicted")
	var ev: Array = TextureLedger.EVICT_ORDER
	t.check(ev[0] == "seasonal" and ev[1] == "props", "TECH: seasonal goes first, then props")
	art = null

## Review round J TECH: a long session (guest visits, rain on / off, seasons, the recap) keeps the
## ledger, the orphan count and the life size flat.
func _soak(t, main) -> void:
	var hl = main.home_life
	var marks: Array = []
	var kinds := ["cat", "rabbit", "puppy"]
	for i in 30:
		_stay(main, kinds[i % 3])
		await t.process_frame
		main.room_guests.leave()
		main.room_guests.phase = "idle"
		main.room_guests.kind = ""
		main.room_surround.garden.set_weather("rain" if i % 2 == 0 else "clear")
		main.room_surround._sync_rain()
		var decor: String = ["xmas", "tet", ""][i % 3]
		_life_with(main, {"event": {"decor": decor}})
		main.room_decor_f.relayout()
		await t.process_frame
		if i == 9 or i == 29:
			marks.append([TextureLedger.entries.size(), int(Performance.get_monitor(Performance.OBJECT_ORPHAN_NODE_COUNT)), JSON.stringify(hl.life).length()])
	main.room_surround.garden.set_weather("clear")
	main.room_surround._sync_rain()
	_life_with(main, {"event": {"decor": ""}})
	main.room_decor_f.relayout()
	await t.process_frame
	t.check(marks[1][0] <= marks[0][0] + 2, "soak: the texture ledger stays flat (%d -> %d entries)" % [marks[0][0], marks[1][0]])
	t.check(marks[1][1] <= marks[0][1] + 2, "soak: no orphan nodes pile up (%d -> %d)" % [marks[0][1], marks[1][1]])
	t.check(marks[1][2] <= 64 * 1024 and marks[1][2] <= marks[0][2] + 512, "soak: the life stays under its size bound (%d -> %d chars)" % [marks[0][2], marks[1][2]])
