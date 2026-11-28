## Round L (game 7.6 / UX 7.3): Kotlin-credited project slots + the away line, invisible play guests,
## the tea card, close-up eases, light fades, the album grid and the round's P2 / P3 items.
extends RefCounted

var r10 = load("res://tests/test_r10.gd").new()
var r11 = load("res://tests/test_r11.gd").new()
var tr

func _boot(t):
	var main = await r10._boot(t)
	tr = r10.tr
	return main

func run(t) -> void:
	var main = await _boot(t)
	await _away_line(t, main)
	await _play_visible(t, main)
	await _tea_card(t, main)
	await _status_strip(t, main)
	await _project_prop(t, main)
	await _riddle_second_hint(t, main)
	await _play_twists(t, main)
	await _skills_line(t, main)
	await _light_fade(t, main)
	_clock_and_halos(t)
	await _album_tiles(t, main)
	await _gauges_beside(t, main)
	await _top_chips(t, main)
	await _bird_line(t, main)
	await _lixi_off_tray(t, main)
	await _anchored_to_asa(t, main)
	_bubble_balance(t, main)
	await _tet_title_once(t, main)
	await _shop_painted(t, main)
	await _orphan_adopted(t, main)
	await _life_traces(t, main)   # last: it replaces the life
	for i in 3:
		await t.process_frame

func _life_with(main, extra: Dictionary) -> void:
	r10._life_with(main, extra)

# ---------------------------------------------------------------- game P1 1: the away line
func _away_line(t, main) -> void:
	var rj = main.room_round_j
	var ctl = main.asa_controller()
	var p: Dictionary = r11._proj(2, [10, 15])
	p["awaySlots"] = 2
	p["awayLine"] = "Lúc bạn vắng, Asa đã đan thêm 2 đoạn khăn len."
	p["awayLineEn"] = "While you were away Asa knitted 2 more rows of the scarf."
	_life_with(main, {"project": p})
	for i in 3:
		await t.process_frame
	t.check(ctl.speech.is_showing() and ctl.speech.label.text.begins_with("Lúc bạn vắng"), "L1: Asa says Kotlin's away line on open (%s)" % ctl.speech.label.text)
	t.check(rj.away_shown.ends_with("|2"), "L1: ... once for this date + count")
	ctl.speech.clear()
	_life_with(main, {"project": p})
	for i in 3:
		await t.process_frame
	t.check(not ctl.speech.is_showing(), "L1: the same away line is not said again on the next sync")
	p["awaySlots"] = 0
	p.erase("awayLine")
	_life_with(main, {"project": p})

# ---------------------------------------------------------------- UX P1-1: never an invisible play guest
func _guest_seen(g) -> bool:
	g.queue_redraw()
	return g.sprite_visible()

func _play_visible(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	g.set_process(false)   # no stay rules (weather / hour) walking the guest out mid-check
	for k in ["puppy", "bird", "cat", "rabbit", "hamster", "squirrel"]:
		r10._stay(main, k)
		rf._stay_key = "r12|" + k
		rf._play_stay = ""
		rf._guest_done.erase("play")
		await t.process_frame
		await t.process_frame
		# the strip is not in (released / never landed), like a lazy load still in flight or deferred by the cap
		if g.gs != null:
			g.gs.release(k)
		g.queue_redraw()
		await t.process_frame
		t.check(g.last_draw == "code" and g.sprite_visible(), "UX P1-1 %s: with no strip loaded the guest is code-drawn, not invisible (%s)" % [k, g.last_draw])
		if not rf.play_with_guest():
			t.check(false, "UX P1-1 %s: play starts" % k)
			continue
		var seen_all := true
		for i in 40:
			rf._tick_play_hold(0.05)
			if rf.play_up() and not rf.play.hold:
				rf.play.tick(0.05)
			await t.process_frame
			if rf.play_up() and rf.play.is_visible_in_tree() and not _guest_seen(g):
				seen_all = false
		t.check(seen_all, "UX P1-1 %s: the guest is visible (alpha > 0, a texture or its code body) every frame its gauge shows" % k)
		if g.gs != null and g.gs.known(k):
			t.check(g.gs.loaded_kind(k) and g.last_draw == "sheet", "UX P1-1 %s: its strip is in before the play runs (sync load after the wait)" % k)
		if rf.play_up() and is_instance_valid(rf.play):
			rf.play._finish()
		main.home_life.result.emit({"accepted": true, "kind": "guest_play", "line": ""})
		await t.process_frame
	# a faded guest counts as invisible (the check itself must catch it)
	g.modulate.a = 0.0
	t.check(not g.sprite_visible(), "UX P1-1: the check fails for a guest at alpha 0")
	g.modulate.a = 1.0
	g.set_process(true)
	g.leave()
	for i in 200:
		g.step(0.05)

# ---------------------------------------------------------------- UX P1-2: the tea card at every density
func _tea_card(t, main) -> void:
	var art := TeaCupArt.get_art(1.0)
	if not art.ok:
		t.check(false, "UX P1-2: the cup art loads")
		return
	# no stair: the wall moves at most a little per quarter row and never jumps a whole pixel
	var worst := 0.0
	var yf := float(art.top_y)
	while yf < float(art.bottom_edge) - 3.0:   # the last rows are the rounded bottom (steep by design)
		var a := art.wall_at(yf)
		var b := art.wall_at(yf + 0.25)
		worst = maxf(worst, maxf(absf(a.x - b.x), absf(a.y - b.y)))
		yf += 0.25
	t.check(worst < 0.35, "UX P1-2: the fill wall is a smooth slope, no stair (max %.2f px per 1/4 row)" % worst)
	t.check(art.shell_box.size.x > 80 and art.steam_box.size.y > 40, "UX P1-2: the painted boxes are measured (%s / %s)" % [art.shell_box, art.steam_box])
	var r2 = main.room_r2
	var keep := ScreenLayout.forced_cpd
	for cpd in [1.65, 1.83, 2.4]:
		ScreenLayout.forced_cpd = cpd
		r2.micro_kind = ""
		r2.start_care("tea", {"accepted": true})
		await t.process_frame
		if r2.gauge == null or r2.micro_kind != "tea":
			t.check(false, "UX P1-2 cpd %.2f: the tea card opens" % cpd)
			continue
		r2.micro_progress = 0.6
		r2.micro_t = 0.3
		r2.gauge.queue_redraw()
		await t.process_frame
		await t.process_frame
		var gr := Rect2(Vector2.ZERO, r2.gauge.size)
		var cb: Rect2 = r2.cup_box
		t.check(cb.size.x > 0 and gr.grow(0.5).encloses(cb), "UX P1-2 cpd %.2f: the whole cup and its handle are inside the gauge, not clipped (%s in %s)" % [cpd, cb, gr])
		t.check(r2.cup_frac >= 0.6, "UX P1-2 cpd %.2f: the cup still fills the gauge (%.2f)" % [cpd, r2.cup_frac])
		t.check(r2.steam_alpha_top >= 0.0 and r2.steam_alpha_top < 0.05, "UX P1-2 cpd %.2f: the steam has faded out at the gauge's top edge (alpha %.3f)" % [cpd, r2.steam_alpha_top])
		t.check(r2.gauge.texture_filter == CanvasItem.TEXTURE_FILTER_LINEAR and r2.tea_fill_masked == 1, "UX P1-2 cpd %.2f: the fill is the linearly filtered mask" % cpd)
		r2.cancel_micro()
		await t.process_frame
	ScreenLayout.forced_cpd = keep
	t.check(TeaCupArt.pick_k(3.0) >= 1 and UiBars.KS.has(3) and UiBars.KS.has(4), "UX P1-2: the 3x / 4x cup set drops in through the k chooser")

# ---------------------------------------------------------------- tech P3 5: Kotlin's life.update traces replayed
func _life_traces(t, main) -> void:
	var hl = main.home_life
	for name in ["normal", "trimmed"]:
		var path := "res://tests/fixtures/life_trace_%s.json" % name
		var d = JSON.parse_string(FileAccess.get_file_as_string(path)) if FileAccess.file_exists(path) else null
		if not d is Dictionary:
			t.check(false, "T5 %s: the Kotlin trace fixture is there (%s)" % [name, path])
			continue
		var gaps0: int = hl.delta_gaps
		var bad := 0
		var n := 0
		for st in d["steps"]:
			main.handle_message({"v": 1, "id": "trace-%s-%d" % [name, n], "type": st["type"], "payload": st["payload"]})
			n += 1
			if hl.life_rev != int(st["rev"]) or hl.life.size() != int(st["keys"]):
				bad += 1
				if bad == 1:
					print("TRACE %s step %d: rev %d vs %d, keys %d vs %d" % [name, n, hl.life_rev, int(st["rev"]), hl.life.size(), int(st["keys"])])
		t.check(bad == 0, "T5 %s: every one of %d messages lands on Kotlin's rev and life (%d off)" % [name, n, bad])
		t.check(hl.delta_gaps == gaps0, "T5 %s: no delta gap / resync while replaying" % name)
		t.check(JSON.stringify(hl.life, "", true) == JSON.stringify(d["finalLife"], "", true), "T5 %s: the engine ends on exactly Kotlin's life (rev %d)" % [name, int(d["finalRev"])])

# ---------------------------------------------------------------- tech P2 2: an orphaned load is adopted back
func _orphan_adopted(t, main) -> void:
	# the room's guests hand their strips back first (else the bird is deferred by the shared cap)
	var mg = main.room_guests.gs
	if mg != null:
		for k in ["cat", "rabbit", "puppy", "bird", "hamster", "squirrel"]:
			mg.release(k)
		for i in 200:
			mg.poll()
			GuestSheets.poll_orphans()
			if mg.pending.is_empty():
				break
			OS.delay_msec(2)
	var gs := GuestSheets.new().load_from(GuestSheets.PATH, true)
	gs.cap_bytes = 1 << 40   # this check is about the orphan hand-back, not the shared cap
	if not gs.known("bird"):
		t.check(false, "T2: the bird strips are in the sheet")
		return
	gs.release("bird")
	for i in 100:
		gs.poll()
		GuestSheets.poll_orphans()
		if gs.pending.is_empty() and GuestSheets.orphans.is_empty():
			break
		OS.delay_msec(2)
	gs.request("bird")
	var paths: Array = gs.pending.keys()
	t.check(not paths.is_empty(), "T2: the bird's loads are in flight")
	gs.drain()                       # the guest leaves mid-load
	var orph := 0
	for p in paths:
		if GuestSheets.orphans.has(p):
			orph += 1
	var a0 := GuestSheets.orphans_adopted
	gs.request("bird")               # ... and the same species comes back before they finish
	var adopted := GuestSheets.orphans_adopted - a0
	var back := 0
	for p in paths:
		if gs.pending.has(p) and not GuestSheets.orphans.has(p):
			back += 1
	t.check(orph == 0 or (adopted == orph and back >= orph), "T2: every orphaned load is moved back to pending, no new request (%d orphans, %d adopted, %d pending)" % [orph, adopted, back])
	for i in 400:
		gs.poll()
		if gs.pending.is_empty():
			break
		OS.delay_msec(5)
	t.check(gs.loaded_kind("bird"), "T2: ... and the bird ends up with its strips (not INVALID / stolen)")
	var bad := 0
	for e in gs._strips("bird"):
		if (e[2] as Dictionary).get("tex") == null:
			bad += 1
	t.check(bad == 0, "T2: no strip left without a texture (%d)" % bad)
	gs.release("bird")
	for i in 100:
		gs.poll()
		GuestSheets.poll_orphans()
		if GuestSheets.orphans.is_empty():
			break
		OS.delay_msec(2)

# ---------------------------------------------------------------- game P2 3: the project line only while working
func _status_strip(t, main) -> void:
	var rj = main.room_round_j
	var hud = main.room_hud
	r11._life_with(main, {"project": r11._proj(2)})
	await t.process_frame
	_park_work(main)
	main._refresh_status()
	t.check(not hud.status_label.text.contains("ăn len"), "P2 3: not working -> no project line (%s)" % hud.status_label.text)
	var ctl = main.asa_controller()
	ctl.away = false
	t.check(rj.maybe_work(true), "P2 3: she starts working")
	t.check(hud.status_label.text.begins_with("Đan khăn len"), "P2 3: the strip refreshes the moment work starts (%s)" % hud.status_label.text)
	# the whole line fits its fixed width at 1.83 (no ellipsis eating the count)
	var keep := ScreenLayout.forced_cpd
	for cpd in [1.65, 1.83]:
		ScreenLayout.forced_cpd = cpd
		hud._layout_top()
		var f: Font = hud.status_label.get_theme_font("font")
		var fs: int = hud.status_label.get_theme_font_size("font_size")
		var tw := f.get_string_size(hud.status_label.text, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x
		t.check(tw <= hud.status_label.size.x + 0.5, "P2 3 cpd %.2f: '%s' fits (%.0f <= %.0f), the count is not cut" % [cpd, hud.status_label.text, tw, hud.status_label.size.x])
	ScreenLayout.forced_cpd = keep
	hud._layout_top()
	# round M P1 3: the line ends with Asa's work interaction (not a 90 s timer)
	if rj._work_pid != "":
		rj.on_interaction(rj._work_pid, "FINISHED")
	else:
		rj._process(RoomRoundJ.WORK_LINE_POSE_S + 0.1)
	rj._process(0.05)
	t.check(not hud.status_label.text.contains("ăn len"), "P2 3: ...and leaves the moment the work ends (%s)" % hud.status_label.text)
	rj._work_t = 0.0   # unpark (see _park_work)


# ---------------------------------------------------------------- game P2 4: the project prop
func _project_prop(t, main) -> void:
	var rj = main.room_round_j
	r11._life_with(main, {"project": r11._proj(1)})
	await t.process_frame
	rj.sync_project_prop()
	var pp = rj.project_prop
	if pp == null or not is_instance_valid(pp):
		t.check(false, "P2 4: the prop is placed")
		return
	var node = pp.get_parent()
	var r := Rect2(node.tile_rect)
	var o := Vector2(node.pos)
	var seat := Iso.grid_to_local(r.get_center() - o)
	var d: float = absf(pp.position.x - seat.x)
	t.check(d >= Iso.HALF_W * 0.75, "P2 4: the prop sits at the furniture's end, clear of the seat Asa uses (%.0f px from its centre)" % d)
	var px: float = 23.0 * ProjectProp.READ_SCALE * (pp.get_global_transform_with_canvas().get_scale().x as float)
	t.check(pp.stage == 1 and px >= 30.0, "P2 4: stage 1 reads (about %.0f screen px wide, a soft base, needles + first row)" % px)
	t.check(pp.art() == null and ProjectProp.ART_DIR.begins_with("res://") and ProjectProp.ART_K >= 1.0, "P2 4: the painted-art hook (project_<id>_<stage>.png at 1/ART_K) stays")

# ---------------------------------------------------------------- game P2 5: the second hint by itself after a wait
func _riddle_second_hint(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	main.home_life.life["treats"] = r10._treats6()
	g.set_process(false)
	r10._stay(main, "cat")
	rf._guest_done.erase("treat")
	var n0: int = rf.clue2_said
	var l0: int = g.leans
	rf.give_clue("cat")
	t.check(rf.sniff_target == -1 and g.leans == l0, "P2 5: the first clue: a sniff, no lean toward the answer")
	t.check(rf.clue2_wait > 0.0, "P2 5: the second hint is armed (%.1f s)" % rf.clue2_wait)
	rf._tick_clue2(rf.CLUE2_WAIT_S * 0.5)
	t.check(rf.clue2_said == n0, "P2 5: ...not before the wait")
	rf._tick_clue2(rf.CLUE2_WAIT_S)
	t.check(rf.clue2_said == n0 + 1 and rf.sniff_target == 1 and g.leans > l0, "P2 5: after the wait: clue2 is said and the guest leans toward its favourite")
	var a: String = str(rf.clues_said[rf.clues_said.size() - 2][1])
	var b: String = str(rf.clues_said.back()[1])
	t.check(a != b, "P2 5: clue and clue2 are different texts")
	# a treat given before the wait: no second hint
	rf.give_clue("cat")
	rf.give_treat("fish")
	rf._tick_clue2(rf.CLUE2_WAIT_S + 1.0)
	t.check(rf.clue2_said == n0 + 1, "P2 5: no second hint once a treat was given")
	g.set_process(true)
	g.leave()
	for i in 200:
		g.step(0.05)

# ---------------------------------------------------------------- game P2 6 + P3 12: round twists, the pet after Kotlin
func _play_twists(t, main) -> void:
	var seen := {}
	for k in ["puppy", "bird", "squirrel"]:
		var tw := []
		for r in [1, 2, 3]:
			var p := GuestPlay.make(k, 77, false, 0, r)
			tw.append(p.twist)
			if r > 1:
				var lb := p.find_child("Twist", true, false) as Label
				t.check(lb != null and lb.text != "", "P2 6 %s round %d: the twist is named on the card (%s)" % [k, r, lb.text if lb != null else "-"])
			if p.twist == "fake":
				t.check(not p.tap_good(p.fake_s) and p.tap_good(p.land_s), "P2 6 %s: a tap on the fake-out misses, the real moment hits" % k)
			if p.twist == "double":
				t.check(p.need_taps() == (2 if p.mode in ["ball", "ribbon", "hop"] else 4), "P2 6 %s: the double beat needs one more tap (%d)" % [k, p.need_taps()])
			if p.twist == "moving":
				var on2 := p.shift_at + p.beat2_s
				t.check(p.tap_good(on2) and p.beat2_s < p.beat_s, "P2 6 %s: after the shift the faster beat counts" % k)
			if p.twist == "moving_pots":
				t.check(p.acorn_from >= 0 and p.acorn_from != p.acorn_pot, "P2 6 %s: the acorn moves during the peek (%d -> %d)" % [k, p.acorn_from, p.acorn_pot])
			if p.twist == "double_pots":
				t.check(p.pots == 4, "P2 6 %s: one more pot" % k)
			p.free()
		t.check(tw[0] == "" and tw[1] != "" and tw[2] != "" and tw[1] != tw[2], "P2 6 %s: rounds 2 and 3 have different twists (%s)" % [k, tw])
		seen[k] = tw
	# P3 12: a good beat tap does not pet; the pet comes with Kotlin's accept
	var rf = main.room_round_f
	var g = main.room_guests
	g.set_process(false)
	r10._stay(main, "puppy")
	rf._stay_key = "r12|twist"
	rf._play_stay = ""
	rf._guest_done.erase("play")
	if rf.play_with_guest() and rf.play_up():
		rf.play.hold = false
		var p0: int = g.pets
		rf.play.tick(rf.play.land_s)
		rf.play.tap()
		t.check(g.pets == p0, "P3 12: no pet on the beat tap (%d -> %d)" % [p0, g.pets])
		for i in 12:
			rf.play.tick(0.1)
		main.home_life.result.emit({"accepted": true, "kind": "guest_play", "line": ""})
		t.check(g.pets > p0, "P3 12: ...the pet comes once Kotlin accepts")
	else:
		t.check(false, "P3 12: the play starts")
	g.set_process(true)
	g.leave()
	for i in 200:
		g.step(0.05)

# ---------------------------------------------------------------- game P2 7: the album shows the next rewards
func _skills_line(t, main) -> void:
	var comp = main.room_companion
	main.home_life.life["skills"] = {"teaPerfect": 3, "teaNext": 5, "teaNextName": "Thẻ công thức trà sen", "cookStreak": 2, "cookRun": 5, "cookStep": 3, "dishes": ["Canh"]}
	if comp.body == null:
		t.check(false, "P2 7: the companion page body exists")
		return
	comp._render_stamps({})
	t.check(comp.skills_text.contains("3/5 → Thẻ công thức trà sen"), "P2 7: the next tea reward is named (%s)" % comp.skills_text.c_escape())
	t.check(comp.skills_text.contains("2/3 → món mới"), "P2 7: cooking shows x/3 → món mới")
	for c in comp.body.get_children():
		if c.name in ["Skills", "StampsTitle", "StampGrid"] or str(c.name).begins_with("Stamp"):
			c.queue_free()

# ---------------------------------------------------------------- UX P2 2: lamp / room light fade
func _light_fade(t, main) -> void:
	var amb = main.room_ambient
	var rm: bool = amb.reduced_motion
	amb.reduced_motion = false
	var f0: int = amb.light_fades
	var g0: int = amb.glow_fades
	amb.set_cozy(not amb.cozy)
	var target: Color = amb.light_color()
	t.check(amb.light_fades == f0 + 1, "UX P2 2: the room light fades to its new tint (no hard switch)")
	t.check(not amb.overlay.color.is_equal_approx(target), "UX P2 2: ...it has not jumped there at once")
	t.check(amb.glow_fades > g0 or amb.glow_count() == 0, "UX P2 2: the lamp glows fade in / out (%d)" % (amb.glow_fades - g0))
	await t.create_timer(RoomAmbient.LIGHT_FADE_S + 0.2).timeout
	t.check(amb.overlay.color.is_equal_approx(target), "UX P2 2: ...and arrives after %.1f s" % RoomAmbient.LIGHT_FADE_S)
	amb.reduced_motion = true
	amb.set_cozy(not amb.cozy)
	t.check(amb.overlay.color.is_equal_approx(amb.light_color()), "UX P2 2: reduced motion switches at once")
	amb.reduced_motion = rm

# ---------------------------------------------------------------- UX P2 3: clock face + garland halos
func _clock_and_halos(t) -> void:
	for r in 2:
		var x: Transform2D = RoomLife.clock_face_xform(r)
		t.check(absf(x.x.y / x.x.x) > 0.4 and absf(x.x.y / x.x.x) < 0.6, "UX P2 3: clock rot %d face lies in the wall plane (slope %.2f, a perspective ellipse)" % [r, x.x.y / x.x.x])
	t.check(RoomLife.FACE.r - RoomLife.FACE.b < 0.3 and RoomLife.FACE.g > 0.8, "UX P2 3: the face is the painted cream, not a flat peach disc")
	var tex: Texture2D = RoomGarland.halo_tex()
	var img := tex.get_image()
	var mid := img.get_pixel(32, 32).a
	var half := img.get_pixel(48, 32).a
	var edge := img.get_pixel(63, 32).a
	t.check(mid > 0.9 and half > 0.1 and half < 0.8 and edge < 0.05, "UX P2 3: garland halos fall off softly (%.2f / %.2f / %.2f)" % [mid, half, edge])

# ---------------------------------------------------------------- UX P2 4: album tiles
func _album_tiles(t, main) -> void:
	var comp = main.room_companion
	var cpd0: float = ScreenLayout.forced_cpd
	var long_line := "Bé mèo cuộn tròn ngủ trên thảm cạnh chân Asa suốt cả buổi chiều mưa, đuôi quấn quanh mũi"
	for c in [1.65, 1.83]:
		ScreenLayout.forced_cpd = c
		var tile: Control = comp._album_tile({"id": "moment_cat_1", "icon": "heart", "got": true, "date": "2026-11-30", "line": long_line, "title": "Khoảnh khắc 2"}, {})
		main.add_child(tile)
		await process_frame_of(main)
		var ml := tile.find_child("MomentLine", true, false) as Label
		var fits: bool = ml != null and ml.get_visible_line_count() == ml.get_line_count() and not ml.text.contains("…") and ml.text.contains("đuôi quấn quanh mũi")
		t.check(fits, "UX P2 4 cpd %.2f: a long moment line wraps whole (%d lines, no cut, no ellipsis)" % [c, ml.get_line_count() if ml != null else -1])
		var inside := ml != null and tile.get_global_rect().grow(0.5).encloses(ml.get_global_rect())
		t.check(inside, "UX P2 4 cpd %.2f: ...inside its tile" % c)
		tile.queue_free()
	ScreenLayout.forced_cpd = cpd0
	t.check(RoomCompanion.ALBUM_COLS == 3, "UX P2 4: 3 tiles per row")
	comp.open_card("album")
	await process_frame_of(main)
	await process_frame_of(main)
	var grid := comp.body.find_child("AlbumGrid", true, false) as GridContainer
	var rows_ok := true
	for g in comp.body.find_children("*", "GridContainer", true, false):
		if (g as GridContainer).columns != 3 and String(g.name).begins_with("Album"):
			rows_ok = false
	var probe: Control = comp._album_tile({"id": "moment_cat_0", "icon": "heart", "got": true, "date": "2026-11-30", "line": long_line, "title": "Khoảnh khắc 1"}, {})
	var gw := probe.get_combined_minimum_size().x * 3.0 + ScreenLayout.dp(10) * 2.0   # three tiles + two gaps
	probe.free()
	var bw: float = comp.body_scroll.size.x if comp.body_scroll != null else 0.0
	t.check(grid != null and grid.columns == 3 and rows_ok and gw <= bw + 0.5, "UX P2 4: the album grid is 3 wide and fits the card (%.0f <= %.0f)" % [gw, bw])
	comp.close()

## Round R tech 1 (the flaky pointer_offscreen at :475): the camera at rest on the fitted view, nothing
## to follow, so a guest's screen point is a pure function of the scene (not of how many frames the
## previous test's ease / companion follow got under load).
func _rest_camera(main) -> void:
	var cam = main.camera
	if cam == null:
		return
	cam.companion = false
	cam.follow = null
	cam._ease_t = -1.0
	cam.reset_view()

## Round R tech 1 (the flaky project line at :269): Asa's own work timers are real time (_work_t 20 s,
## the open's forced / live slots), so under load a session could start by itself between two awaits.
## Park them: no autonomous session, nothing walking to a seat.
func _park_work(main) -> void:
	var rj = main.room_round_j
	var ctl = main.asa_controller()
	rj._forced_pending = false
	rj._live_pending = false
	rj._work_t = 1.0e9
	rj._work_pid = ""
	rj._work_status_t = 0.0
	rj._side_now = false
	ctl.asa.stop()

func process_frame_of(n: Node) -> Signal:
	return n.get_tree().process_frame

# ---------------------------------------------------------------- UX P2 5: markers + gauges beside the guest
func _gauges_beside(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	var hud = main.room_hud
	var cpd0: float = ScreenLayout.forced_cpd
	g.set_process(false)
	# a napping cat: the pointer's triangle stays above its body (not on its face)
	r10._stay(main, "cat")
	_rest_camera(main)   # round R tech 1: where the cat is on screen must not depend on a camera still easing / following
	await t.process_frame
	g.nap_lift = 0.0   # round N tech P1 1: the real run may already have the cat napping on a seat (lifted)
	var h0: Vector2 = g.head_point()
	g.nap_lift = 22.0
	var h1: Vector2 = g.head_point()
	# round N tech P1 1: the lift is in room px; on screen it is scaled by the camera (window size)
	var lift_px: float = 22.0 * absf(g.get_global_transform_with_canvas().get_scale().y)
	t.check(lift_px > 0.0 and h1.y <= h0.y - lift_px * 0.9, "UX P2 5: a napping guest's head point rises with its nap lift (%.0f -> %.0f, %.1f screen px)" % [h0.y, h1.y, lift_px])
	hud.point_at(func(): return g.mark_point())
	await t.process_frame
	var tip_y: float = hud.pointer_at.y - ScreenLayout.dp(30.0) + ScreenLayout.dp(16.0) * 0.5 + ScreenLayout.dp(4.0)   # lowest bob
	var body: Rect2 = g.body_rect()
	t.check(not hud.pointer_offscreen and tip_y < body.position.y and body.position.y <= h1.y, "UX P2 5: the cat's marker tip sits above its body (%.0f < %.0f), off its face (offscreen %s, head %.0f, body %s)" % [tip_y, body.position.y, hud.pointer_offscreen, h1.y, body])
	hud.pointer.visible = false
	g.nap_lift = 0.0
	for c in [1.65, 1.83]:
		ScreenLayout.forced_cpd = c
		for k in ["puppy", "bird", "cat"]:
			r10._stay(main, k)
			rf._stay_key = "r12g|%s|%.2f" % [k, c]
			rf._play_stay = ""
			rf._guest_done.erase("play")
			main.camera.companion = false
			main.camera.reset_view()
			await t.process_frame
			rf._sniff(false)   # the offered treats lie on the floor in front of it
			if not rf.play_with_guest():
				t.check(false, "UX P2 5 %s: play starts" % k)
				continue
			rf.play.hold = false
			rf.place_play()
			await t.process_frame
			rf.place_play()
			var pr: Rect2 = rf.play.get_global_rect()
			var hits := []
			if pr.intersects(g.body_rect()):
				hits.append("body")
			for r in rf.play_avoid_rects():
				if pr.intersects(r):
					hits.append("treat")
			t.check(rf.play_near and hits.is_empty(), "UX P2 5 cpd %.2f %s: the gauge sits beside the guest (%s at %s, guest %s), off its body and the treats %s" % [c, k, rf.play_side, pr, g.body_rect(), hits])
			var tl: int = rf.play.title_lines
			t.check(tl <= 2, "UX P2 5 cpd %.2f %s: the title holds to 2 lines (%d)" % [c, k, tl])
			rf.play._finish()
			main.home_life.result.emit({"accepted": true, "kind": "guest_play", "line": ""})
			await t.process_frame
	ScreenLayout.forced_cpd = cpd0
	g.set_process(true)
	g.leave()
	for i in 200:
		g.step(0.05)

# ---------------------------------------------------------------- UX P2 6 / P3 5: the top-left chips
func _top_chips(t, main) -> void:
	var hud = main.room_hud
	var cpd0: float = ScreenLayout.forced_cpd
	hud.tasks_total = 3
	hud.tasks_done = 1
	hud._render_tasks_chip()
	for c in [1.65, 1.83]:
		ScreenLayout.forced_cpd = c
		hud.set_status_override("Đan khăn len thật dài cho bé mèo nhà bên 12/15")   # (room_r2 clears it next frame)
		hud._layout_top()
		var txt: String = hud.status_label.text
		var f: Font = hud.status_label.get_theme_font("font")
		var fs: int = hud.status_label.get_theme_font_size("font_size")
		var tw := f.get_string_size(txt, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x
		t.check(txt.ends_with(" 12/15") and tw <= hud.status_label.size.x + 0.5, "UX P2 6 cpd %.2f: a long project line keeps its count whole ('%s', %.0f <= %.0f)" % [c, txt, tw, hud.status_label.size.x])
		var sh: float = hud.status_bar.size.y
		var th: float = hud.tasks_chip.size.y
		t.check(hud.tasks_chip.visible and absf(sh - th) < 0.5, "UX P2 6 cpd %.2f: both top chips one height (%.0f / %.0f)" % [c, sh, th])
		t.check(th >= ScreenLayout.dp(40.0) - 0.5, "UX P3 5 cpd %.2f: the tappable chip is at least 40 dp tall (%.0f >= %.0f)" % [c, th, ScreenLayout.dp(40.0)])
		t.check(absf(hud.status_bar.position.y - hud.tasks_chip.position.y) < 0.5 or hud.tasks_chip.position.y > hud.status_bar.position.y + sh, "UX P2 6 cpd %.2f: the chips share a top line (or the second wraps below)" % c)
	hud.set_status_override("")
	ScreenLayout.forced_cpd = cpd0

# ---------------------------------------------------------------- the bird line only with the bird in view
func _bird_line(t, main) -> void:
	var v = main.room_visitor
	var ctl = main.asa_controller()
	if v == null:
		t.check(false, "bird line: the visitor exists")
		return
	main.camera.enter_overview()
	await t.process_frame
	await t.process_frame
	v.arrive()
	for i in 200:
		if v.phase == "stay":
			break
		v.pos = v._to   # (the flight itself is not under test)
		v._t = 99.0
		v.step(0.05)
	t.check(v.phase == "stay", "bird line: the bird perches")
	# off view: the node's origin may be on screen, the bird is not -> no line
	v.pos = v.landing() + Vector2(6000, 0)
	ctl.speech.clear()
	var n0: int = main.bird_lines_said
	main._on_visitor_landed()
	t.check(main.bird_lines_said == n0 and not main.bird_on_screen(), "bird line: a bird off view gets no line (the check uses the bird, not the node origin)")
	# in view and perched -> the line, and the bird is visible at that moment
	v.pos = v.landing()
	ctl.speech.clear()
	var vis: bool = main.bird_on_screen()
	main._on_visitor_landed()
	var fv: Rect2 = main.room_hud.free_view()
	t.check(not vis or (main.bird_lines_said == n0 + 1 and fv.has_point(main.bird_screen_point())), "bird line: a perched bird in the free view gets the line (vis=%s at %s in %s)" % [vis, main.bird_screen_point(), fv])
	# faded out -> no line
	v.modulate.a = 0.0
	t.check(not main.bird_on_screen(), "bird line: a faded bird is not on screen")
	v.modulate.a = 1.0
	ctl.speech.clear()
	v.leave()
	for i in 100:
		v.step(0.1)

# ---------------------------------------------------------------- the lì xì card keeps off the tray
func _lixi_off_tray(t, main) -> void:
	var rj = main.room_round_j
	var df = main.room_decor_f
	main.room_hud.tip_panel.visible = false
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"lixiOpen": true, "fruits": 3, "fruitIds": ["buoi", "chuoi", "quyt"]})})
	df.relayout()
	await t.process_frame
	main.overlay.release("lixi")
	var tray = df.tray_node
	if tray == null or not is_instance_valid(tray):
		t.check(true, "lì xì: (no tray in this room)")
		return
	t.check(rj.show_lixi(), "lì xì: the card shows")
	await t.process_frame
	# the camera moves on after the card took its slot: the tray slides under the card
	var tr: Rect2 = tray.screen_rect()
	rj.lixi_card.position = (tr.get_center() - rj.lixi_card.size * 0.5).floor()
	t.check(rj.lixi_card.get_global_rect().intersects(tr), "lì xì: (set-up) the tray is under the card")
	var m0: int = rj.subject_moves
	await t.create_timer(RoomRoundJ.SUBJECT_CHECK_S + 0.35).timeout
	var cr: Rect2 = rj.lixi_card.get_global_rect()
	t.check(rj.subject_moves > m0 and not cr.intersects(tray.screen_rect()), "lì xì: the card moves itself off the tray (%s vs %s)" % [cr, tray.screen_rect()])
	rj.lixi_card.visible = false
	main.overlay.want("lixi", false)
	main.overlay.release("lixi")
	r10._life_with(main, {"event": {"decor": ""}})
	df.relayout()

# ---------------------------------------------------------------- UX P3 1: the tier pill + heart anchored to Asa
var _owner_p := Vector2(600, 600)
func _anchored_to_asa(t, main) -> void:
	var ctl = main.asa_controller()
	var hud = main.room_hud
	main.camera.reset_view()
	await t.process_frame
	ctl.speech.say("Bạn chim nghiêng đầu nhìn mình kìa.", ctl.asa)
	ctl.emote.pop("heart")
	await t.process_frame
	await t.process_frame
	var b: Rect2 = ctl.emote.badge_rect()
	var head: Vector2 = ctl.emote.anchor_screen()
	var z: float = ctl.emote.zoom() * 1.15
	t.check(ctl.emote.side in ["right", "left", "right_low", "left_low"] and b.get_center().distance_to(head) < 80.0 * z, "UX P3 1: the heart sits beside Asa's head with her bubble up (%s, %.0f px from her head)" % [ctl.emote.side, b.get_center().distance_to(head)])
	t.check(not b.intersects(ctl.speech.panel.get_global_rect()), "UX P3 1: ...clear of the bubble")
	ctl.speech.clear()
	ctl.emote.clear()
	# the pill follows its owner
	_owner_p = Vector2(600, 600)
	hud.show_tier_slot("Rất tốt!", 2.0, "asa", func(): return _owner_p)
	await t.process_frame
	var p0: Vector2 = hud.tier_label.position
	var f0: int = hud.tier_follows
	_owner_p += Vector2(40, -20)
	await t.process_frame
	await t.process_frame
	var moved: Vector2 = hud.tier_label.position - p0
	t.check(hud.tier_follows > f0 and moved.distance_to(Vector2(40, -20)) < 2.0, "UX P3 1: the tier pill moves with Asa (%s)" % moved)
	hud.hide_tier()

# ---------------------------------------------------------------- UX P3 2: balanced bubble lines
func _bubble_balance(t, main) -> void:
	var ctl = main.asa_controller()
	var line := "Hôm nay mình đã tưới cây và lau bàn rồi, giờ ngồi đọc sách một chút thôi nhé, đọc thật kỹ."
	ctl.speech.say(line, ctl.asa)
	var lines: PackedStringArray = ctl.speech.label.text.split("\n")
	var lone := false
	for l in lines:
		if l.strip_edges().split(" ", false).size() < 2:
			lone = true
	t.check(lines.size() >= 2 and not lone, "UX P3 2: a long bubble line breaks evenly, no line of one word (%s)" % [lines])
	t.check(ctl.speech.said == line and ctl.speech.label.text.replace("\n", " ") == line, "UX P3 2: ...the words are the line as spoken")
	var f: Font = ctl.speech.label.get_theme_font("font")
	var fs: int = ctl.speech.label.get_theme_font_size("font_size")
	var widest := 0.0
	for l in lines:
		widest = maxf(widest, f.get_string_size(l, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x)
	t.check(widest <= AsaSpeech.MAX_W + 0.5, "UX P3 2: ...each line within the bubble (%.0f <= %.0f)" % [widest, AsaSpeech.MAX_W])
	ctl.speech.clear()

# ---------------------------------------------------------------- UX P3 3: the Mùng 1 title is not repeated
func _tet_title_once(t, main) -> void:
	var ctl = main.asa_controller()
	var r2 = main.room_r2
	ctl.speech.clear()
	var n0: int = r2.stories_told.size()
	main.home_life.result.emit({"accepted": true, "kind": "tet_lixi", "coins": 42, "big": true, "line": "Cá chép hoá rồng!", "story": ["Sáng mùng một", "Câu một. Câu hai. Câu ba. Câu bốn."]})
	await t.process_frame
	t.check(r2.stories_told.size() == n0 and not ctl.speech.said.contains("Sáng mùng một"), "UX P3 3: the Tết chapter title is on its card, not repeated in the bubble ('%s')" % ctl.speech.said)
	var rj = main.room_round_j
	if rj.chapter_up():
		rj.chapter_card.visible = false
	main.overlay.release("lixi")
	ctl.speech.clear()

# ---------------------------------------------------------------- UX P3 4: the shop wears the painted UI
func _shop_painted(t, main) -> void:
	var shop = main.room_shop
	shop.open()
	await t.process_frame
	var has_art: bool = not UiBars.available(UiBars.DIR, RoomShop.PAINTED_PANEL).is_empty()
	t.check(not has_art or (shop.painted and str(shop.panel.get_meta("painted", "")) == RoomShop.PAINTED_PANEL), "UX P3 4: the shop sheet uses the painted 9-slice (%s)" % str(shop.panel.get_meta("painted", "")))
	shop.close()
	await t.process_frame
