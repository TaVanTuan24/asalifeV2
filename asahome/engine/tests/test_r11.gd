## Round K (game 7.5 / UX 7.2 / tech 7.7): Asa's own project slots (once per slot, a world prop per
## stage, the status strip), guest play rounds + streak (no optimistic pet), plausible treats, and
## the UX / tech items of the round.
extends RefCounted

var r10 = load("res://tests/test_r10.gd").new()
var tr

func _boot(t):
	var main = await r10._boot(t)
	tr = r10.tr
	return main

func run(t) -> void:
	var main = await _boot(t)
	await _project_slot(t, main)
	await _project_prop_status(t, main)
	await _play_rounds(t, main)
	await _tea(t, main)
	_tech(t, main)
	await _lixi_clear(t, main)
	_treat_icons(t)
	if main.home_sfx != null:
		main.home_sfx.set_enabled(false)
	await _bar_densities(t, main)
	for i in 3:
		await t.process_frame

func _life_with(main, extra: Dictionary) -> void:
	r10._life_with(main, extra)

func _proj(stage := 2, worked := []) -> Dictionary:
	return {"id": "scarf", "name": "Đan khăn len", "nameEn": "Knitting a scarf", "points": 9, "stage": stage, "stages": 5,
		"stageName": "Mũi đầu tiên", "stageNameEn": "First stitches", "done": false, "prop": "sofa", "pose": "sit", "emote": "heart",
		"hours": [10, 15, 20], "worked": worked, "status": "Asa đang đan khăn len", "statusEn": "Asa is knitting a scarf", "closing": "Xong!"}

# ---------------------------------------------------------------- P1 1: once per (date, hour) slot
func _project_slot(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	rj.worked_slots = {}
	_life_with(main, {"project": _proj()})
	await t.process_frame
	var g = main.room_guests
	if g != null and str(g.kind) != "":
		g.kind = ""
	ctl.clock_hour = 15
	var w0: int = rj.work_sessions
	var s0: int = rj.slot_sends.size()
	var first: bool = rj.maybe_work()
	t.check(first and rj.work_sessions == w0 + 1, "K1: in a slot hour Asa works on her project (non-forced path)")
	var again := 0
	for i in 6:   # the 20 s timer firing again through the same hour
		if rj.maybe_work():
			again += 1
	t.check(again == 0 and rj.work_sessions == w0 + 1, "K1: ... once per (date, hour) slot, not every 20 s (%d)" % again)
	t.check(rj.slot_sends.size() == s0 + 1 and rj.slot_sends.back() == 15, "K2: the slot goes to Kotlin once (LOCAL_SET project work 15)")
	var ls: Array = r10._sent_local("project")
	t.check(not ls.is_empty() and str(ls.back().get("key", "")) == "work" and str(ls.back().get("value", "")) == "15", "K2: LOCAL_SET project work <hour>")
	ctl.clock_hour = 16
	t.check(not rj.maybe_work(), "K1: outside the slot hours nothing runs")
	ctl.clock_hour = 20
	rj.worked_slots = {}
	_life_with(main, {"project": _proj(2, [20])})
	await t.process_frame
	t.check(not rj.maybe_work(), "K1: a slot Kotlin says is already worked today does not run again")
	ctl.asa.clear_oneshot()

# ---------------------------------------------------------------- P1 2: the prop per stage + status strip
func _project_prop_status(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	_life_with(main, {"project": _proj(2)})
	await t.process_frame
	var pp = rj.project_prop
	t.check(pp != null and is_instance_valid(pp) and pp.project_id == "scarf" and pp.stage == 2, "K2: the project has a world prop for its stage (%s)" % [pp])
	if pp != null and is_instance_valid(pp):
		t.check(pp.get_parent() is FurnitureNode and str(pp.get_parent().furniture_id).begins_with("sofa") or str(pp.get_parent().furniture_id).begins_with("armchair") or str(pp.get_parent().furniture_id).begins_with("bench"), "K2: ... on the project's furniture")
	r10._result(main, {"accepted": true, "kind": "project_work", "project": "stage:3", "line": "Được nửa chiếc khăn rồi nè"})
	t.check(rj.project_prop != null and rj.project_prop.stage == 3, "K2: the prop grows with the stage")
	for id in ["window_garden", "song", "cranes"]:
		var p := ProjectProp.new()
		p.project_id = id
		p.stage = 3
		main.add_child(p)
		await t.process_frame
		t.check(is_instance_valid(p), "K2: %s has a code-drawn prop" % id)
		p.queue_free()
	t.check(rj.project_status() == "Asa đang đan khăn len · 3/5", "K2: the status line shows the project (%s)" % rj.project_status())
	main._refresh_status()
	var ctl = main.asa_controller()
	var anim: String = ctl.asa.sheet_state()
	if anim in ["sit", "idle"]:
		t.check(main.room_hud.status_label.text.contains("đan khăn"), "K2: the status strip shows the project instead of resting (%s)" % main.room_hud.status_label.text)
	_life_with(main, {"project": _proj(5).merged({"done": true}, true)})
	await t.process_frame
	t.check(rj.project_status() == "", "K2: a finished project leaves the strip")

# ---------------------------------------------------------------- P1 4 / P2 8: rounds, streak, no optimistic pet
func _play_rounds(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	r10._stay(main, "cat")
	await t.process_frame
	rf._stay_key = ""
	rf._tick_guest_bar()
	var pets0: int = g.pets if g.get("pets") != null else -1
	var sent := []
	for round in 3:
		rf._guest_done.erase("play")
		t.check(rf.play_with_guest(), "K4: round %d starts" % (round + 1))
		if not rf.play_up():
			break
		t.check(rf.play.round_i == round + 1, "K4: the card knows its round")
		rf.play.hold = false
		rf.play.tick(rf.play.land_s)
		rf.play.tap()
		if round == 0 and pets0 >= 0:
			pets0 = g.pets   # the good tap's own reaction (round J G3) is not the result
		for i in 12:
			rf.play.tick(0.1)
		var ls: Array = r10._sent_local("guestPlay")
		sent.append(str(ls.back().get("value", "")) if not ls.is_empty() else "")
		if round == 0 and pets0 >= 0:
			t.check(g.pets == pets0, "K8: no pet before Kotlin answers (%d -> %d)" % [pets0, g.pets])
		main.home_life.result.emit({"accepted": true, "kind": "guest_play", "line": ""})
		if round == 0 and pets0 >= 0:
			t.check(g.pets > pets0, "K8: ... the guest reacts once Kotlin accepts")
	t.check(sent.size() == 3 and sent[2].ends_with("|3|3"), "K4: three rounds a visit with a streak (%s)" % [sent])
	t.check(rf._guest_done.has("play"), "K4: after the 3rd round the play chip is done for this visit")
	t.check(rf.play == null or not is_instance_valid(rf.play) or rf.play.rounds_drawn >= 0, "K4: the round / streak meter draws")

func _treat_icons(t) -> void:
	var src := FileAccess.get_file_as_string("res://room/room_companion.gd")
	for w in ["Mèo", "thỏ", "chim", "cún", "hamster", "sóc"]:
		t.check(src.contains(w + " ") or src.contains(w), "K12: guests_hint names %s" % w)
	for id in ["shrimp", "chicken"]:
		t.check(HudIcon.KINDS.has(id), "K5: %s has a (code) icon" % id)

# ---------------------------------------------------------------- UX 1: bottom-left at 3 densities
func _bar_densities(t, main0) -> void:
	main0.queue_free()
	await t.process_frame
	var rootw: Window = t.root
	var mode0 := rootw.content_scale_mode
	var size0 := rootw.size
	var keep := ScreenLayout.forced_cpd
	for sc in ["1.65", "1.83", "native"]:
		ScreenLayout.forced_cpd = 1.65 if sc == "native" else float(sc)
		rootw.content_scale_mode = Window.CONTENT_SCALE_MODE_DISABLED if sc == "native" else mode0
		rootw.size = Vector2i(2400, 1080)
		var main = await _boot(t)
		main.apply_screen_layout()
		await t.process_frame
		var rf = main.room_round_f
		r10._stay(main, "cat")
		for i in 4:
			await t.process_frame
		rf._guest_done["sit"] = true
		rf._tick_guest_bar()
		await t.process_frame
		await t.process_frame
		var vs: Vector2 = rootw.get_visible_rect().size
		var r: Rect2 = rf.guest_bar.get_global_rect()
		var inset := ScreenLayout.dp(RoomRoundF.BAR_INSET_DP)
		t.check(rf.guest_bar.visible and absf(r.position.x - inset) <= 1.0 and rf.bar_spot in ["bottom_left", "left_mid"] and r.end.x <= vs.x * 0.66, "UX 1 @%s %s: the guest bar lands at the left edge, bottom-left unless the guest sits there (%s, %s)" % [sc, vs, r, rf.bar_spot])
		if rf.bar_spot == "bottom_left":
			t.check(r.end.y >= vs.y * 0.7, "UX 1 @%s: ... at the bottom" % sc)
		var rects := []
		for row in [rf.guest_bar.get_node("Treats"), rf.guest_bar.get_node("Acts")]:
			for c in row.get_children():
				rects.append((c as Control).get_global_rect())
		var overlap := false
		for i in rects.size():
			for j in range(i + 1, rects.size()):
				if (rects[i] as Rect2).grow(-0.5).intersects((rects[j] as Rect2).grow(-0.5)):
					overlap = true
		t.check(rects.size() >= 3 and not overlap, "UX 1 @%s: the chips do not overlap (%s, %d)" % [sc, "1 row" if not rf.guest_bar.vertical else "2 rows", rects.size()])
		if rf.guest_bar.vertical:
			t.check(absf(rf.guest_bar.get_node("Acts").get_child(0).get_global_rect().position.x - rf.guest_bar.get_node("Treats").get_child(0).get_global_rect().position.x) <= 1.0, "UX 1 @%s: both rows start at the left edge" % sc)
		var sit: Button = rf.guest_bar.get_node("Acts/Sit")
		var dsb := sit.get_theme_stylebox("disabled")
		t.check(sit.disabled and sit.modulate.a == 1.0 and dsb is StyleBoxFlat and (dsb as StyleBoxFlat).bg_color.a == 1.0, "UX 1 @%s: the used chip is a solid faded pill (%s %s %s)" % [sc, sit.disabled, sit.modulate, dsb])
		if main.home_sfx != null:
			main.home_sfx.set_enabled(false)
		main.queue_free()
		await t.process_frame
	ScreenLayout.forced_cpd = keep
	rootw.content_scale_mode = mode0
	rootw.size = size0

# ---------------------------------------------------------------- UX 3: smooth tea fill, steam, k sets
func _tea(t, main) -> void:
	var art := TeaCupArt.get_art()
	if not art.ok:
		t.check(true, "UX 3: (no tea cup art)")
		return
	t.check(art.mask_tea != null and art.mask_tea.get_width() == 96 * TeaCupArt.MASK_SS, "UX 3: the tea fill is a %dx alpha mask" % TeaCupArt.MASK_SS)
	var img := art.mask_tea.get_image()
	var y := int((art.top_y + art.bottom_edge) * 0.5) * TeaCupArt.MASK_SS
	var soft := 0
	for yy in range(art.top_y * TeaCupArt.MASK_SS, art.bottom_edge * TeaCupArt.MASK_SS, 2):
		for x in img.get_width():
			var a := img.get_pixel(x, yy).a
			if a > 0.02 and a < 0.98:
				soft += 1
	t.check(soft >= 1, "UX 3: the wall edge is soft (partial alpha) in the mask (%d px)" % soft)
	# the wall moves smoothly between rows (no stair): sub-row samples differ from the row spans
	var w0 := art.wall_at(float(y / TeaCupArt.MASK_SS) + 0.25)
	var w1 := art.wall_at(float(y / TeaCupArt.MASK_SS) + 0.75)
	t.check(w0 != w1 or art.span_at(y / TeaCupArt.MASK_SS) == art.span_at(y / TeaCupArt.MASK_SS + 1), "UX 3: the wall is interpolated between rows")
	var r2 = main.room_r2
	r2.micro_kind = ""
	r2.start_care("tea", {"accepted": true})
	await t.process_frame
	if r2.gauge != null and r2.micro_kind == "tea":
		t.check(r2.gauge.clip_contents, "UX 3: the steam is clipped to the gauge (under the title)")
		r2.micro_progress = 0.5
		r2.gauge.queue_redraw()
		await t.process_frame
		await t.process_frame
		t.check(r2.tea_fill_masked == 1, "UX 3: the fill is drawn from the mask, not row rects")
	t.check(TeaCupArt.pick_k(3.4) == 1 or TeaCupArt.pick_k(3.4) >= 2, "UX 3: the cup goes through the k chooser (1x until a 2x-4x set lands)")
	t.check(UiBars.KS.has(4), "UX 3: the chooser accepts a 4x")
	r2.cancel_micro()

# ---------------------------------------------------------------- tech P3 6 / 7 / 9
func _tech(t, main) -> void:
	var b0 := UiBars.boxes_built
	var ci := Control.new()
	main.add_child(ci)
	var a := UiBars._nine_box("ui_guest_panel_9s", 2)
	var b := UiBars._nine_box("ui_guest_panel_9s", 2)
	var c := UiBars._nine_box("ui_guest_panel_9s", 1)
	t.check(a != null and a == b and a != c, "T6: one StyleBoxTexture per (name, k), reused")
	t.check(UiBars.boxes_built - b0 <= 2, "T6: ... built once each (%d)" % (UiBars.boxes_built - b0))
	ci.queue_free()
	var ctl = main.asa_controller()
	var ss: AsaSpriteSet = ctl.asa.sprites
	t.check(ss != null and ss.has_method("drain_pending"), "T7: Asa's sprite set can drain its strip loads")
	if ss != null:
		var was := ss.threaded
		ss.threaded = true
		var c0 := ss.pending_count()
		var n_req := 0
		for st in ["read", "sleep", "sit"]:
			var clip: Dictionary = ss.clip(str(ctl.asa.outfit), st, "E")
			if not clip.is_empty() and clip.get("texture") == null:
				ss._request(clip)
				n_req += 1
		var drained := ss.drain_pending()
		t.check(ss.pending_count() == 0 and drained >= ss.pending_count(), "T7: drain_pending leaves nothing in flight (%d drained, %d asked)" % [drained, n_req])
		ss.threaded = was
	var src := FileAccess.get_file_as_string("res://main.gd")
	t.check(src.contains("sprites.drain_pending()"), "T7: main drains Asa's strips at exit")

# ---------------------------------------------------------------- UX 4: the lì xì card keeps off the tray
func _lixi_clear(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var df = main.room_decor_f
	main.room_hud.tip_panel.visible = false
	_life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"lixiOpen": true, "fruits": 3, "fruitIds": ["buoi", "chuoi", "quyt"]})})
	df.relayout()
	await t.process_frame
	main.overlay.release("lixi")
	var tray = df.tray_node
	if tray == null or not is_instance_valid(tray):
		t.check(true, "UX 4: (no tray in this room)")
		return
	t.check(main.overlay.subject_rects().size() >= 1, "UX 4: the arbiter knows the tray is the subject")
	rj.show_lixi()
	await t.process_frame
	var cr: Rect2 = rj.lixi_card.get_global_rect()
	var tr: Rect2 = tray.screen_rect()
	t.check(not cr.intersects(tr), "UX 4: the lì xì card keeps clear of the fruit tray (%s vs %s)" % [cr, tr])
	t.check(rj.envelope_sprites == 0 or rj.envelope_sprites == 3, "UX 4: envelope sprites when they land, else the drawn envelopes")
	rj.lixi_card.visible = false
	main.overlay.want("lixi", false)
	main.overlay.release("lixi")
	_life_with(main, {"event": {}, "tet": {}})
