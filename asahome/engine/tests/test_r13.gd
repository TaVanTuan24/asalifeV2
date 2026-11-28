## Round M (game 7.4 / UX 7.6): live project work for once-a-day players, the project line owned by
## main._refresh_status and ending with the work, a readable prop, visible twists, the UX review fixes.
## Pixel / capture checks for the visual claims live in capture_r13.gd (R13_PIXEL lines).
extends RefCounted

var r10 = load("res://tests/test_r10.gd").new()
var r11 = load("res://tests/test_r11.gd").new()
var tr
var host: Node

func _boot(t):
	var main = await r10._boot(t)
	tr = r10.tr
	host = main
	return main

func run(t) -> void:
	_flags_isolated(t)
	_timing_gate(t)
	var main = await _boot(t)
	await _live_slot(t, main)
	await _forced_session(t, main)
	await _status_owner(t, main)
	_prop_colours(t)
	await _twists_visible(t)
	await _twists_in_room(t, main)
	_ribbon_phase(t)
	await _bird_scale(t, main)
	await _low_memory(t, main)
	await _riddle_retry(t, main)
	await _ux_sky_garden_ease(t, main)
	await _ux_toast_waits(t, main)
	await _ux_bye_after_gone(t, main)
	await _ux_guest_spawn(t, main)
	await _ux_type_scale(t, main)
	_ux_occlusion(t)
	await _ux_album(t, main)
	await _ux_no_code_boxes(t, main)
	await _ux_more_panel(t, main)
	await _ux_lixi_off_asa(t, main)
	await _ux_tray_soft(t, main)
	await _work_at_desk(t, main)
	await _chip_off_bubble(t, main)
	for i in 3:
		await t.process_frame

func _life_with(main, extra: Dictionary) -> void:
	r10._life_with(main, extra)

func _clear_guest(main) -> void:
	var g = main.room_guests
	if g != null and str(g.kind) != "":
		g.kind = ""

# ---------------------------------------------------------------- P1 1: the live slot
func _live_slot(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	ctl.away = false
	_clear_guest(main)
	rj.worked_slots = {}
	ctl.clock_hour = 15
	var p: Dictionary = r11._proj(2, [10])
	p["liveSlot"] = 15
	p["awaySlots"] = 1
	p["awayLine"] = "Lúc bạn vắng, Asa đã đan thêm 1 đoạn khăn len."
	rj._work_t = 20.0
	_life_with(main, {"project": p})
	await t.process_frame
	t.check(rj._work_t <= RoomRoundJ.LIVE_DELAY_S + 0.01, "M P1 1: Kotlin's live slot brings Asa's work forward (%.1f s)" % rj._work_t)
	var s0: int = rj.slot_sends.size()
	var w0: int = rj.work_sessions
	rj._process(RoomRoundJ.LIVE_DELAY_S + 0.1)
	t.check(rj.work_sessions == w0 + 1 and rj.slot_sends.size() == s0 + 1 and int(rj.slot_sends.back()) == 15, "M P1 1: she works the 15:00 slot live, claiming it (its own point, not an extra) (%s)" % [rj.slot_sends])
	t.check(rj.working_now(), "M P1 1: ...and the strip shows the project while she does")
	rj._process(20.1)
	t.check(rj.work_sessions == w0 + 1, "M P1 1: once (the slot is worked)")

func _forced_session(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	ctl.clock_hour = 17
	rj._forced_day = ""
	rj._forced_pending = false
	rj.away_shown = ""
	var p: Dictionary = r11._proj(2, [10, 15])
	p["awaySlots"] = 2
	p["awayLine"] = "Lúc bạn vắng, Asa đã đan thêm 2 đoạn khăn len."
	_life_with(main, {"project": p})
	await t.process_frame
	var f0: int = rj.forced_sessions
	var s0: int = rj.slot_sends.size()
	rj._process(RoomRoundJ.LIVE_DELAY_S + 0.1)
	t.check(rj.forced_sessions == f0 + 1 and rj.slot_sends.size() == s0, "M P1 1: an open at 17:00 that credited slots plays one session on screen, sending no point (%d, sends %d -> %d)" % [rj.forced_sessions, s0, rj.slot_sends.size()])
	_life_with(main, {"project": p})
	await t.process_frame
	rj._process(20.1)
	t.check(rj.forced_sessions == f0 + 1, "M P1 1: once a day")

# ---------------------------------------------------------------- P1 3: one owner of the strip
func _status_owner(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var hud = main.room_hud
	var ctl = main.asa_controller()
	ctl.clock_hour = 17   # no work hour: no new slot session starts while the clock runs here
	rj.worked_slots = {}
	_life_with(main, {"project": r11._proj(2)})
	await t.process_frame
	rj.maybe_work(true)
	t.check(hud.status_label.text.begins_with("Đan khăn len"), "M P1 3: the project line shows (%s)" % hud.status_label.text)
	main._refresh_presence()   # an asa_state / interaction event used to overwrite the strip here
	t.check(hud.status_label.text.begins_with("Đan khăn len"), "M P1 3: refresh_presence goes through main._refresh_status (%s)" % hud.status_label.text)
	rj._process(91.0)
	t.check(rj.working_now() == (rj._work_pid != ""), "M P1 3: no fixed 90 s timer while the interaction runs (pid '%s')" % rj._work_pid)
	if rj._work_pid != "":
		ctl._on_interaction(rj._work_pid, "SIT", "FINISHED", "")
	else:
		rj._process(RoomRoundJ.WORK_LINE_POSE_S)
	rj._process(0.05)
	t.check(not rj.working_now() and not hud.status_label.text.contains("ăn len"), "M P1 3: the line ends when her interaction ends (%s)" % hud.status_label.text)

# ---------------------------------------------------------------- P1 4: the prop reads
static func _hue_far(a: Color, b: Color) -> float:
	var d := absf(a.h - b.h)
	return minf(d, 1.0 - d)

func _prop_colours(t) -> void:
	var sofa_pink := Color(0.93, 0.66, 0.66)
	t.check(_hue_far(ProjectProp.YARN, sofa_pink) > 0.25 and _hue_far(ProjectProp.SCARF, sofa_pink) > 0.25, "M P1 4: the yarn and scarf are teal, away from the sofa's pink (hue %.2f)" % _hue_far(ProjectProp.YARN, sofa_pink))
	t.check(absf(ProjectProp.TRAY.get_luminance() - ProjectProp.TRAY_RIM.get_luminance()) > 0.4, "M P1 4: a cream tray with a dark rim under it")
	t.check(ProjectProp.READ_SCALE >= 2.0, "M P1 4: drawn bigger (%.1f)" % ProjectProp.READ_SCALE)

# ---------------------------------------------------------------- P1 5: every twist shows
func _run_card(t, p: GuestPlay, until: float) -> void:
	var dt := 0.05
	p.gauge.size = p.gauge.custom_minimum_size
	var vp := SubViewport.new()
	vp.size = Vector2i(600, 300)
	vp.add_child(p)
	host.add_child(vp)
	p.set_process(false)
	while p.t < until:
		p.tick(dt)
		p.gauge.queue_redraw()
		await t.process_frame
	vp.queue_free()

func _twists_visible(t) -> void:
	await t.process_frame
	# second-beat marker: cat ribbon + rabbit hop (round 2)
	for k in ["cat", "rabbit"]:
		var p := GuestPlay.make(k, 77, false, 0, 2)
		t.check(p.land2_s > 0.0, "M P1 5 %s: round 2 has a second beat" % k)
		await _run_card(t, p, p.land2_s + 0.2)
		t.check(p.beat2_drawn > 0, "M P1 5 %s: the card marks the second beat (%d frames)" % [k, p.beat2_drawn])
	# tempo change: bird / hamster round 3
	for k in ["bird", "hamster"]:
		var p := GuestPlay.make(k, 77, false, 0, 3)
		t.check(p.twist == "moving", "M P1 5 %s: round 3 changes the tempo" % k)
		t.check(is_equal_approx(p.beat_len(p.shift_at + 0.01), p.beat2_s) and is_equal_approx(p.beat_len(0.1), p.beat_s), "M P1 5 %s: the pulse runs on the faster beat after the shift" % k)
		t.check(absf(p.beat_phase(p.shift_at + p.beat2_s) - 0.0) < 0.02 or absf(p.beat_phase(p.shift_at + p.beat2_s) - 1.0) < 0.02, "M P1 5 %s: the pulse peaks on the new beat" % k)
		await _run_card(t, p, p.shift_at + 0.4)
		t.check(p.tempo_drawn > 0, "M P1 5 %s: the card shows the change (amber 'faster' marks, %d frames)" % [k, p.tempo_drawn])
	# 4 note slots for the bird's double round
	var b2 := GuestPlay.make("bird", 77, false, 0, 2)
	await _run_card(t, b2, 0.3)
	t.check(b2.need_taps() == 4 and b2.notes_drawn == 4, "M P1 5: the bird's double round draws 4 note slots (%d)" % b2.notes_drawn)
	var b1 := GuestPlay.make("bird", 77, false, 0, 1)
	await _run_card(t, b1, 0.3)
	t.check(b1.notes_drawn == 3, "M UX 8: the bird gauge shows music notes (3), not grey balls")
	# the fake-out dips the REAL ball / carrot
	for k in ["puppy", "rabbit", "cat"]:
		var p := GuestPlay.make(k, 77, false, 0, 3)
		t.check(p.twist == "fake" and p.fake_dip(p.fake_s) > 0.99 and p.fake_dip(p.land_s) == 0.0, "M P1 5 %s: the fake-out dips at fake_s only" % k)
		await _run_card(t, p, p.fake_s + 0.3)
		t.check(p.fake_dips_drawn > 0, "M P1 5 %s: the real prop dips on the card (%d frames)" % [k, p.fake_dips_drawn])

func _twists_in_room(t, main) -> void:
	var p := GuestPlay.make("puppy", 77, false, 0, 3)
	var gp := GuestPlayProp.make(p, Vector2(0, 0), 1.0)
	p.t = p.fake_s - 0.5
	var y_before: float = gp.ball_pos().y
	p.t = p.fake_s
	var y_dip: float = gp.ball_pos().y
	# where the ball would be with no dip (same t)
	p.twist = ""
	var y_plain: float = gp.ball_pos().y
	p.twist = "fake"
	t.check(y_dip > y_plain + 10.0, "M P1 5: in the room the real ball dips toward the floor on the fake-out (%.0f vs %.0f, before %.0f)" % [y_dip, y_plain, y_before])
	var r := GuestPlay.make("rabbit", 77, false, 0, 3)
	var gr := GuestPlayProp.make(r, Vector2(0, 0), 1.0)
	r.t = r.fake_s
	var cy: float = gr.ball_pos().y
	r.t = r.land_s
	t.check(cy > gr.ball_pos().y + 5.0, "M P1 5: the carrot bobs down on the fake-out")
	var h := GuestPlay.make("hamster", 77, false, 0, 3)
	var gh := GuestPlayProp.make(h, Vector2.ZERO, 1.0)
	h.t = h.shift_at + h.beat2_s * 0.5
	t.check(absf(gh.offset().y + 10.0) < 0.5, "M P1 5: the guest's hop follows the faster beat (top of a hop at half the new beat: %.1f)" % gh.offset().y)
	var c := GuestPlay.make("cat", 77, false, 0, 2)
	var gc := GuestPlayProp.make(c, Vector2.ZERO, 1.0)
	host.add_child(gc)
	c.t = c.land_s + 0.1
	gc.queue_redraw()
	await t.process_frame
	t.check(gc.beat2_room > 0, "M P1 5: the room shows the second-beat '2' over the cat")
	h.t = h.shift_at + 0.2
	host.add_child(gh)
	gh.queue_redraw()
	await t.process_frame
	t.check(gh.tempo_room > 0, "M P1 5: the room shows the faster tempo by the hamster")
	for n in [gp, gr, gc, gh]:
		n.queue_free()
	for q in [p, r, h, c]:
		q.free()

# ---------------------------------------------------------------- P2 6: card ribbon in phase
func _ribbon_phase(t) -> void:
	var p := GuestPlay.make("cat", 77, false, 0, 1)
	var gp := GuestPlayProp.make(p, Vector2.ZERO, 1.0)
	var worst := 0.0
	for i in 30:
		p.t = i * 0.1
		worst = maxf(worst, absf(p.ribbon_angle(p.t) - gp._swing_a(p.t)))
	t.check(worst < 1e-4 and absf(p.ribbon_angle(p.land_s)) < 1e-4, "M P2 6: the card's mini ribbon swings with the room's (worst %.4f rad), lowest at land_s" % worst)
	gp.free()
	p.free()

# ---------------------------------------------------------------- UX 8: the play bird's scale
func _bird_scale(t, main) -> void:
	var g = main.room_guests
	r10._stay(main, "bird")
	# both sheets loaded (they load lazily; an unloaded one measures the code-drawn fallback box)
	g.gs.request("bird", true)
	g.gs.request("cat", true)
	await t.process_frame
	var bird_h: float = g.guest_rect_at(g.pos).size.y
	g.kind = "cat"
	var cat_h: float = g.guest_rect_at(g.pos).size.y
	g.kind = "bird"
	t.check(bird_h <= cat_h * 0.72, "M UX 8: the guest bird is garden-bird sized (%.0f px vs the cat's %.0f)" % [bird_h, cat_h])
	_clear_guest(main)

# ---------------------------------------------------------------- tech P1: no shared hints file
func _flags_isolated(t) -> void:
	t.check(RoomHud.flags_path != RoomHud.FLAGS_PATH and RoomHud.flags_path.ends_with("/r13.cfg"), "M tech P1: the suite has its own hints file (%s)" % RoomHud.flags_path)
	t.check(not FileAccess.file_exists(RoomHud.flags_path), "M tech P1: ...reset (absent) when the suite starts")
	var hud := RoomHud.new()
	t.check(not hud.flag("camera_hint") and not hud.tips_done(), "M tech P1: a fresh install: no hint seen, the tour not done")
	hud.free()
	t.tour_done()
	t.check(FileAccess.file_exists(RoomHud.flags_path) and not FileAccess.file_exists(RoomHud.FLAGS_PATH), "M tech P1: writes go to the suite's file, never the shared user://asahome_vc22.cfg")

# ---------------------------------------------------------------- tech P2 2: the timing gate
func _timing_gate(t) -> void:
	var TT = load("res://tests/timing.gd")
	var few: Array = [1.0, 1.1, 0.9, 30.0, 1.2]
	var st: Dictionary = TT.stats(few)
	t.check(st.gate_kind == "second-worst" and is_equal_approx(st.gate, 1.2), "M tech P2 2: under 20 samples the gate is the second-worst (one stall forgiven) (%s)" % [st])
	var many: Array = []
	for i in 25:
		many.append(1.0)
	many.append(50.0)
	st = TT.stats(many)
	t.check(st.gate_kind == "p95" and is_equal_approx(st.gate, 1.0), "M tech P2 2: p95 from 20 samples on (%s)" % [st])
	st = TT.stats([2.0, 4.0])
	t.check(st.gate_kind == "median" and is_equal_approx(st.gate, 3.0), "M tech P2 2: two samples gate on the median")

# ---------------------------------------------------------------- tech P3 3: LOW_MEMORY frees more
func _low_memory(t, main) -> void:
	var g = main.room_guests
	r10._stay(main, "cat")
	g.gs.request("cat", true)
	g.gs.request("rabbit", true)
	await t.process_frame
	var had_rabbit: bool = g.gs.has_kind("rabbit")
	TeaCupArt.get_art(1.0)
	var tea_before := TeaCupArt._cache != null
	# review round N tech P2 1: a cached 9-slice box (it holds its texture) is built and then hidden
	# (the tea card's 3x box: nothing on screen draws it, the guest bar may draw its own panel)
	var box_key := "ui_tea_panel_9s@3"
	var sb: StyleBoxTexture = UiBars._nine_box("ui_tea_panel_9s", 3)
	var tex_ref: WeakRef = weakref(sb.texture) if sb != null and sb.texture != null else null
	var rc_before: int = sb.texture.get_reference_count() if sb != null and sb.texture != null else 0
	sb = null
	for i in 5:
		await t.process_frame
	var ui_before: int = UiBars._tex.size()
	# no "X or" escapes: every precondition is a check of its own
	t.check(had_rabbit and g.gs.has_kind("cat"), "M tech P3 3: setup: the rabbit and the cat sheets are in")
	t.check(tea_before and ui_before > 0 and UiBars._boxes.has(box_key) and tex_ref != null, "M tech P3 3: setup: tea art, %d 9-slice textures and the cached box are in (refcount %d)" % [ui_before, rc_before])
	main.set_lifecycle("LOW_MEMORY")
	t.check(not g.gs.has_kind("rabbit"), "M tech P3 3: LOW_MEMORY frees the sheets of a species not on screen")
	t.check(g.gs.has_kind("cat"), "M tech P3 3: ...never the guest that is here (cat)")
	t.check(TeaCupArt._cache == null, "M tech P3 3: the idle tea cup art goes")
	t.check(UiBars._tex.size() < ui_before, "M tech P3 3: 9-slice frames not drawn lately go (%d -> %d)" % [ui_before, UiBars._tex.size()])
	t.check(not UiBars._boxes.has(box_key), "N tech P2 1: ...and their cached StyleBoxTexture (%s) too" % box_key)
	await t.process_frame
	t.check(tex_ref != null and tex_ref.get_ref() == null, "N tech P2 1: ...so the texture itself is freed (refcount was %d, still alive: %s)" % [rc_before, tex_ref.get_ref() != null if tex_ref != null else "?"])
	g.gs.request("rabbit", true)
	t.check(g.gs.has_kind("rabbit"), "M tech P3 3: ...and come back lazily on request")
	t.check(TeaCupArt.get_art(1.0) != null, "M tech P3 3: the tea art reloads on its next use")
	_clear_guest(main)

# ---------------------------------------------------------------- P2 7: the watch cue, a second try
func _riddle_retry(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	main.home_life.life["treats"] = r10._treats6()
	g.set_process(false)
	r10._stay(main, "cat")
	# the stay spot is random and the view may be zoomed in: put the cat where the bar shows
	var vc: Vector2 = rf._view() * 0.5
	var best: Vector2 = g.pos
	var best_d: float = g.screen_rect().get_center().distance_to(vc)
	for x in range(0, 1024, 32):
		for y in range(0, 768, 32):
			g.pos = Vector2(x, y)
			var d: float = g.screen_rect().get_center().distance_to(vc)
			if d < best_d:
				best_d = d
				best = g.pos
	g.pos = best
	g._to = best
	rf._stay_key = "r13|riddle"
	rf._guest_done = {}
	rf._tick_guest_bar()
	rf.give_clue("cat")
	rf._tick_clue2(0.5)
	t.check(rf.watch_cue_up() and rf.watch_cue.text != "", "M P2 7: a 'watch the guest' cue shows during the clue2 wait (%s)" % (rf.watch_cue.text if rf.watch_cue != null else "-"))
	rf.give_treat("millet")
	rf._tick_clue2(0.1)
	t.check(not rf.watch_cue_up(), "M P2 7: ...and goes once a treat is given")
	var r0: int = rf.retries
	main.home_life.result.emit({"accepted": true, "kind": "treat_retry", "line": "Bé ăn ngon lành, nhưng hình như hôm nay thích món khác hơn. Gợi ý nè: ..."})
	await t.process_frame
	t.check(rf.retries == r0 + 1 and not rf._guest_done.has("treat"), "M P2 7: a wrong first treat opens a second try")
	t.check(rf.sniff_target >= 0, "M P2 7: ...the guest now leans toward its favourite (clue2's behaviour)")
	var tb = rf.guest_bar.get_node("Treats").get_child(0) if rf.guest_bar != null and rf.guest_bar.get_node("Treats").get_child_count() > 0 else null
	t.check(tb != null and not (tb as Button).disabled, "M P2 7: the treat chips are enabled again")
	t.check(rf.give_treat("fish"), "M P2 7: the second treat can be given")
	g.set_process(true)
	g.leave()
	for i in 200:
		g.step(0.05)


# ---------------------------------------------------------------- UX 1: sky / clouds / garden ease
func _ux_sky_garden_ease(t, main) -> void:
	var sky: RoomSky = main.room_surround.sky
	var gd: RoomGarden = main.room_surround.garden
	t.check(is_equal_approx(RoomSky.FADE_S, RoomAmbient.LIGHT_FADE_S), "M UX 1: the sky eases over the room light's duration (%.2f s)" % RoomSky.FADE_S)
	var was_rm: bool = sky.reduced_motion
	sky.set_state("DAY", sky.theme, false)
	sky._tick_palette(1.0)
	var day: Color = sky.palette_shown()[0]
	var cloud_day: Color = sky.cloud_color()
	var f0: int = sky.fades
	sky.set_state("NIGHT", sky.theme, false)
	var night: Color = sky.palette_now()[0]
	t.check(sky.fades == f0 + 1 and sky.palette_shown()[0].is_equal_approx(day), "M UX 1: a lighting change starts a sky fade (no snap: still the day colour at t=0)")
	sky._tick_palette(RoomSky.FADE_S * 0.5)
	var mid: Color = sky.palette_shown()[0]
	var between := absf(mid.r - day.r) > 0.01 and absf(mid.r - night.r) > 0.01 and minf(day.r, night.r) <= mid.r and mid.r <= maxf(day.r, night.r)
	t.check(between, "M UX 1: half-way the sky is between day and night (%s .. %s .. %s)" % [day, mid, night])
	t.check(sky.cloud_color().a < cloud_day.a and sky.cloud_color().a > sky._cloud_target().a, "M UX 1: the clouds ease too (a %.2f -> %.2f -> %.2f)" % [cloud_day.a, sky.cloud_color().a, sky._cloud_target().a])
	sky._tick_palette(RoomSky.FADE_S)
	t.check(sky.palette_shown()[0].is_equal_approx(night), "M UX 1: ...and lands on the night palette")
	var n0: int = gd.night_fades
	gd.set_ambient("DAY", false)
	gd.night_k = 0.0
	gd.set_ambient("NIGHT", false)
	t.check(gd.night_fades == n0 + 1 and gd.night_k == 0.0, "M UX 1: the garden's night (fireflies) does not pop in")
	gd._tick_night(RoomAmbient.LIGHT_FADE_S * 0.5)
	t.check(gd.night_k > 0.3 and gd.night_k < 0.7, "M UX 1: ...it eases in with the room light (%.2f half-way)" % gd.night_k)
	gd._tick_night(1.0)
	t.check(gd.night_k == 1.0, "M UX 1: ...fully night after the fade")
	sky.set_state("DAY", sky.theme, was_rm)
	sky._tick_palette(1.0)
	gd.set_ambient("DAY", false)
	gd._tick_night(1.0)

# ---------------------------------------------------------------- UX 2: toasts wait for the cards
func _ux_toast_waits(t, main) -> void:
	var hud: RoomHud = main.room_hud
	var rj = main.room_round_j
	hud.toast("")
	hud._toast_queue.clear()
	hud.tip_panel.visible = false
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"lixiOpen": true, "fruits": 3, "fruitIds": ["buoi", "chuoi", "quyt"]})})
	main.overlay.release("lixi")
	var up: bool = rj.show_lixi()
	await t.process_frame
	t.check(up and rj.lixi_up() and main.card_up(), "M UX 2: (set-up) the lì xì card is up")
	hud.toast("r13 toast test")
	t.check(not hud.toast_label.visible and hud.pending_toasts().has("r13 toast test"), "M UX 2: a toast queues (hidden) while the lì xì card is up")
	rj.lixi_card.visible = false
	main.overlay.want("lixi", false)
	main.overlay.release("lixi")
	main.asa_controller().speech.clear()
	for i in 4:
		hud._tick_toast(0.2)
	t.check(hud.toast_label.visible and hud.toast_label.text == "r13 toast test", "M UX 2: ...and shows once the card is gone (blocked %s card %s speech %s quiet %s visible %s, q %s, label '%s')" % [hud._toast_blocked(), main.card_up(), main.asa_controller().speech.is_showing(), main.quiet_mode(), hud.visible, hud.pending_toasts(), hud.toast_label.text])
	# the story card blocks the same way
	main.room_round_f._build_story_card("Asa nên làm gì?", ["A", "B"])
	main.room_round_f.story_card.visible = true
	t.check(main.toast_blocked(), "M UX 2: the story card holds toasts back too")
	main.room_round_f.story_card.visible = false
	hud.toast("")
	r10._life_with(main, {"event": {"decor": ""}})

# ---------------------------------------------------------------- UX 3: the goodbye after the guest left
func _ux_bye_after_gone(t, main) -> void:
	var g = main.room_guests
	r10._stay(main, "rabbit")
	var calls: Array = []
	var keep: Callable = g.on_left
	g.on_left = func(k): calls.append([k, g.visible, g.phase])
	g.leave()
	t.check(calls.is_empty(), "M UX 3: no goodbye while the guest is still walking out (on screen)")
	for i in 200:
		g.step(0.05)
		if not calls.is_empty():
			break
	t.check(calls.size() == 1 and calls[0][0] == "rabbit" and not calls[0][1] and calls[0][2] == "idle", "M UX 3: the goodbye comes once it has gone (%s)" % [calls])
	g.on_left = keep

# ---------------------------------------------------------------- UX 4: spawn off the wall, gauges off the door
func _ux_guest_spawn(t, main) -> void:
	var g = main.room_guests
	var sz: Vector2i = main.room.size
	var bad := []
	for k in ["puppy", "squirrel", "hamster", "rabbit"]:
		var tl: Vector2i = g.inside_tile(k)
		var near_door := false
		for d in main.room.door_tiles():
			near_door = near_door or (absi(tl.x - d.x) <= 1 and absi(tl.y - d.y) <= 1)
		if tl.x < 1 or tl.y < 1 or near_door:
			bad.append([k, tl])
	t.check(bad.is_empty(), "M UX 4: guests never spawn on the wall rows / corner or the door tile (%s in %s)" % [bad, sz])
	var doors: Array = main.room.door_screen_rects()
	var av: Array = main.room_round_f.door_avoid_rects()
	var has_all := true
	for d in doors:
		has_all = has_all and av.has(d)
	t.check(has_all, "M UX 4: the play gauge keeps off the door (%d door rects)" % doors.size())

# ---------------------------------------------------------------- UX 5: one type scale
func _min_font(n: Node) -> int:
	var m := 999
	for c in n.find_children("*", "Control", true, false):
		if (c is Label or c is Button) and (c as Control).is_visible_in_tree() and str(c.get("text")) != "":
			m = mini(m, (c as Control).get_theme_font_size("font_size"))
	return m

func _ux_type_scale(t, main) -> void:
	var hud: RoomHud = main.room_hud
	var chip := ScreenLayout.type(RoomHud.TYPE_CHIP)
	var chip_max := 0
	for l in [hud.status_label, hud.streak_label, hud.comfort_label, hud.tasks_label, hud.project_badge]:
		if l != null:
			chip_max = maxi(chip_max, (l as Label).get_theme_font_size("font_size"))
	t.check(chip_max <= chip, "M UX 5: HUD chips top out at the chip size (%d <= %d)" % [chip_max, chip])
	var rf = main.room_round_f
	rf._build_story_card("Asa nên làm gì với chiếc khăn?", ["Tặng bạn", "Giữ lại"])
	rf.story_card.visible = true
	await t.process_frame
	var sm := _min_font(rf.story_card)
	t.check(sm >= chip_max, "M UX 5: story card text reads at least as big as the HUD chips (%d >= %d)" % [sm, chip_max])
	rf.story_card.visible = false
	var rj = main.room_round_j
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"lixiOpen": true, "fruits": 3, "fruitIds": ["buoi", "chuoi", "quyt"]})})
	main.overlay.release("lixi")
	if rj.show_lixi():
		await t.process_frame
		var lm := _min_font(rj.lixi_card)
		t.check(lm >= chip_max, "M UX 5: lì xì card text >= HUD chips (%d >= %d)" % [lm, chip_max])
		rj.lixi_card.visible = false
	main.overlay.release("lixi")
	if rj.show_chapter("Chương Tết", "Asa và bạn gói bánh chưng."):
		await t.process_frame
		var cm := _min_font(rj.chapter_card)
		t.check(cm >= chip_max, "M UX 5: chapter card text >= HUD chips (%d >= %d)" % [cm, chip_max])
		rj.chapter_card.visible = false
	main.overlay.want("lixi", false)
	main.overlay.release("lixi")
	r10._life_with(main, {"event": {"decor": ""}})

# ---------------------------------------------------------------- UX 6: a gentler occlusion fade
func _ux_occlusion(t) -> void:
	t.check(RoomOcclusion.FADE_ALPHA >= 0.3 and RoomOcclusion.EASE <= 6.0 and RoomOcclusion.COVER_KEEP < RoomOcclusion.COVER_MIN,
		"M UX 6: the sofa fade is gentle (alpha %.2f), eased (%.0f/s) and does not flicker (hysteresis %.2f/%.2f)" % [RoomOcclusion.FADE_ALPHA, RoomOcclusion.EASE, RoomOcclusion.COVER_MIN, RoomOcclusion.COVER_KEEP])

# ---------------------------------------------------------------- UX 7: the album grid is centred
func _ux_album(t, main) -> void:
	var comp = main.room_companion
	main.room_hud.btn_diary.pressed.emit()
	await t.process_frame
	comp.switch_tab("album")
	await t.process_frame
	var grid := comp.body.find_child("AlbumGrid", true, false) as GridContainer
	t.check(grid != null and grid.get_parent() is CenterContainer, "M UX 7: the top album grid sits in a CenterContainer")
	await t.process_frame
	t.check(comp.body.size.x >= comp.body_scroll.size.x - ScreenLayout.dp(24), "M UX 7: the album body fills the card's width (%.0f of %.0f), so centred means the card's middle" % [comp.body.size.x, comp.body_scroll.size.x])
	if grid != null:
		await t.process_frame
		var gr := grid.get_global_rect()
		var br: Rect2 = (grid.get_parent() as Control).get_global_rect()
		t.check(absf(gr.get_center().x - br.get_center().x) <= 2.0, "M UX 7: ...centred in the card (%.0f vs %.0f)" % [gr.get_center().x, br.get_center().x])
	var heads: Array = comp.body.find_children("*", "Label", true, false).filter(func(l): return l.has_meta("album_head"))
	var off: Array = heads.filter(func(l): return (l as Label).horizontal_alignment != HORIZONTAL_ALIGNMENT_CENTER)
	t.check(heads.size() >= 2 and off.is_empty(), "M UX 7: every album header uses one (centred) alignment (%d headers, %d off)" % [heads.size(), off.size()])
	comp.close()

# ---------------------------------------------------------------- UX 9: no code boxes / outlined leaf
func _ux_no_code_boxes(t, main) -> void:
	var df = main.room_decor_f
	t.check(not RoomGarden.DRAW_LEAVES, "M UX 9: the hard-outlined atlas leaf is not drawn in the sky")
	df.keepsakes = ["scarf", "teapot"]
	df.queue_redraw()
	await t.process_frame
	await t.process_frame
	t.check(df.code_keepsakes_drawn == 0, "M UX 9: no code-drawn keepsake boxes above the wall plank (art only: %d)" % df.keepsakes_drawn)

# ---------------------------------------------------------------- UX 10: More panel off the guest
func _ux_more_panel(t, main) -> void:
	var hud: RoomHud = main.room_hud
	hud.set_more_open(true)
	await t.process_frame
	if hud.more_panel == null or not hud.more_panel.visible:
		t.check(true, "M UX 10: (no More panel in this layout)")
		return
	var r0: Rect2 = hud.more_panel.get_global_rect()
	var keep: Callable = hud.world_rects
	var cat_r := Rect2(r0.position + r0.size * 0.6, Vector2(60, 50))   # a guest under the default spot
	hud.world_rects = func(): return [cat_r]
	hud._place_more_panel()
	var r1: Rect2 = hud.more_panel.get_global_rect()
	t.check(hud.more_moved and not r1.intersects(cat_r), "M UX 10: the More panel slides off a guest under it (%s vs %s)" % [r1, cat_r])
	hud.world_rects = keep
	hud.set_more_open(false)

# ---------------------------------------------------------------- UX 11: lì xì card off Asa (tray close-up)
func _ux_lixi_off_asa(t, main) -> void:
	var rj = main.room_round_j
	var df = main.room_decor_f
	main.room_hud.tip_panel.visible = false
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"lixiOpen": true, "fruits": 3, "fruitIds": ["buoi", "chuoi", "quyt"]})})
	df.relayout()
	await t.process_frame
	if df.tray_node == null or not is_instance_valid(df.tray_node):
		t.check(true, "M UX 11: (no tray in this room)")
		return
	var fr: Array = main.focus_rects()
	var subj: Array = main.overlay.subject_rects()
	t.check(not fr.is_empty() and subj.has(fr[0]), "M UX 11: with the tray out, Asa is part of the close-up subject")
	main.overlay.release("lixi")
	t.check(rj.show_lixi(), "M UX 11: (set-up) the lì xì card shows")
	await t.process_frame
	rj.lixi_card.position = (fr[0].get_center() - rj.lixi_card.size * 0.5).floor()   # the camera slid Asa under it
	await t.create_timer(RoomRoundJ.SUBJECT_CHECK_S + 0.35).timeout
	var cr: Rect2 = rj.lixi_card.get_global_rect()
	t.check(not cr.intersects(main.focus_rects()[0]), "M UX 11: the lì xì card moves off Asa (%s vs %s)" % [cr, main.focus_rects()[0]])
	rj.lixi_card.visible = false
	main.overlay.want("lixi", false)
	main.overlay.release("lixi")
	r10._life_with(main, {"event": {"decor": ""}})
	df.relayout()

# ---------------------------------------------------------------- UX 12: a softer mâm ngũ quả
func _ux_tray_soft(t, main) -> void:
	var tray := TetTray.new()
	tray.set_fruits(TetTray.ORDER)
	main.add_child(tray)
	tray.position = Vector2(200, 200)
	await t.process_frame
	await t.process_frame
	t.check(tray.gradient_steps >= 20 and tray.rim_strokes == 0, "M UX 12: the tray and fruit are gradient-painted with no outline rims (%d layers, %d rims)" % [tray.gradient_steps, tray.rim_strokes])
	tray.queue_free()


# ---------------------------------------------------------------- wrap-up: a desk project is worked from the chair
func _work_at_desk(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	_clear_guest(main)
	var p: Dictionary = r11._proj(3, [])
	p["id"] = "song"
	p["prop"] = "table"
	p["pose"] = "sit"
	_life_with(main, {"project": p})
	await t.process_frame
	var desk: String = main.room_round_f._placement_for("table")
	if desk == "" or rj._interactive(desk):
		t.check(true, "M wrap-up: (the table here is usable itself: %s)" % desk)
		return
	t.check(rj.maybe_work(true), "M wrap-up: a desk project session starts")
	t.check(rj._work_pid != "" and rj._work_pid != desk and str(main.room.placement_node(rj._work_pid).furniture_id).begins_with("chair"),
		"M wrap-up: Asa goes to the chair by the desk (%s), not a dead INTERACT on the desk (%s)" % [rj._work_pid, desk])
	t.check(rj.working_now(), "M wrap-up: ...and the status line stays while she works there")
	ctl.asa.stop()
	rj._work_pid = ""
	rj._work_status_t = 0.0


# ---------------------------------------------------------------- wrap-up: the project chip never covers the away line
func _chip_off_bubble(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	ctl.speech.clear()
	_life_with(main, {"project": r11._proj(3, [])})
	await t.process_frame
	rj.away_said = "Lúc bạn vắng, Asa đã viết thêm 3 đoạn cho bài hát."
	rj._say_away()
	await t.process_frame
	await t.process_frame
	rj.show_project_chip(4.0)
	rj._process(0.016)
	var br: Rect2 = ctl.speech.bubble_rect()
	var cr: Rect2 = rj.project_chip.get_global_rect()
	t.check(ctl.speech.is_showing() and not cr.intersects(br), "M wrap-up: the project chip keeps off Asa's away-line bubble (%s vs %s)" % [cr, br])
	# the bubble laid out after the chip: the next frame still moves the chip off it
	# (review round R UX P2: a docked card has one home and never hops; only a floating one steps off the bubble)
	var home: Vector2 = rj.project_chip.position
	rj.project_chip.position = br.position
	rj.chip_docked = true
	rj._process(0.016)
	t.check(rj.project_chip.position == br.position, "R UX P2: a docked project card never hops off the bubble (one home)")
	rj.chip_docked = false
	rj._process(0.016)
	t.check(not rj.project_chip.get_global_rect().intersects(ctl.speech.bubble_rect()), "M wrap-up: ...also when the bubble grows after the chip showed (moves %d)" % rj.chip_moves)
	rj.chip_docked = true
	rj.project_chip.position = home
	ctl.speech.clear()
	rj.project_chip.visible = false
