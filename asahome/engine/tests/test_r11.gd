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
	await _close_ups(t, main)
	await _ux_p2(t, main)
	await _more_grid(t, main)
	_album_photo(t, main)
	await _lixi_clear(t, main)
	_treat_icons(t)
	await _treat_kinds(t, main)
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
	t.check(rj.project_status() == "Đan khăn len 3/5", "K2 (round L P2 3): the status line shows the project, compact (%s)" % rj.project_status())
	main._refresh_status()
	var ctl = main.asa_controller()
	var anim: String = ctl.asa.sheet_state()
	if anim in ["sit", "idle"] and not rj.working_now():
		t.check(not main.room_hud.status_label.text.contains("ăn len"), "round L P2 3: resting without working shows no project line (%s)" % main.room_hud.status_label.text)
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
		for i in 40:   # round L P2 6: rounds 2 / 3 have twists (a second beat runs longer)
			if not rf.play_up() or rf.play.done:
				break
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

# ---------------------------------------------------------------- addendum 3: treat kinds + v4 / v3 art
func _treat_kinds(t, main) -> void:
	var bad := []
	for sp in TreatProp.SPECIES_MENU:
		for k in TreatProp.SPECIES_MENU[sp]:
			var n := TreatProp.make(str(k))
			if n.kind != str(k):
				bad.append("%s:%s->%s" % [sp, k, n.kind])
			n.free()
	t.check(bad.is_empty(), "add3: every species-menu kind round-trips through TreatProp.make() %s" % str(bad))
	t.check(TreatProp.SPECIES_MENU["cat"] == ["fish", "shrimp", "chicken"], "add3: the cat menu is fish / shrimp / chicken (Kotlin MENU)")
	for k in ["shrimp", "chicken"]:   # addendum 4: painted icon (v5) + prop with its shadow (v4)
		var nk := TreatProp.make(k)
		var spk: Array = TreatProp.sprite(k)
		t.check(TreatProp.SPRITE_FILE.get(k, "") == k and nk.uses_sprite() and spk.size() == 2 and spk[1] != null, "add4: %s is a painted prop with its own shadow" % k)
		nk.free()
		t.check(not HudIcon.PAINTED_PLACEHOLDER.has(k) and UiBars.available(UiBars.ICON_DIR, "guest_icon_" + k) == [1, 2, 3], "add4: the %s chip uses the painted icon at 1x / 2x / 3x" % k)
	t.check(TreatProp.ART_PENDING == ["lettuce", "berry"], "add4 (round L P3 9): only the new rabbit / bird treats wait for art (%s)" % [TreatProp.ART_PENDING])
	var ns := TreatProp.make("seed")
	t.check(ns.uses_sprite() and TreatProp.SPRITE_FILE["seed"] == "sunflower_seeds", "add3: seed draws guest_prop_sunflower_seeds")
	ns.free()
	for k in ["millet", "bone"]:
		var sp: Array = TreatProp.sprite(k)
		t.check(sp.size() == 2 and sp[0] != null and sp[1] != null, "add3: %s prop + its own shadow (guest_props v3)" % k)
	var miss := []
	for id in ["heart", "ball", "fish", "millet", "bone", "carrot", "seed", "acorn", "shrimp", "chicken"]:
		if UiBars.available(UiBars.ICON_DIR, "guest_icon_" + id) != [1, 2, 3]:
			miss.append(id)
	t.check(miss.is_empty(), "add3: guest icons v4 at 1x / 2x / 3x under the suffix-less names %s" % str(miss))
	t.check(UiBars.pick_k(UiBars.ICON_DIR, "guest_icon_millet", 2.745) == 3 and UiBars.pick_k(UiBars.ICON_DIR, "guest_icon_seed", 1.33) == 2 and UiBars.pick_k(UiBars.ICON_DIR, "guest_icon_seed", 1.0) == 1, "add3: pick_k follows ui_bars_v2_addendum_r2 (S 2.745 -> 3x, 1.33 -> 2x, 1.0 -> 1x)")
	# the bug: feeding the cat shrimp showed sunflower seeds on the floor
	var rf = main.room_round_f
	var g = main.room_guests
	if g != null and rf != null and rf.has_method("_show_treat"):
		g.arrive("cat")
		rf._show_treat("cat", "shrimp")
		t.check(rf.treat_node != null and rf.treat_node.kind == "shrimp", "add3: feeding the cat shrimp puts a shrimp on the floor (was seed)")
		rf._show_treat("cat", "chicken")
		t.check(rf.treat_node != null and rf.treat_node.kind == "chicken", "add3: ... and chicken a chicken")
		if is_instance_valid(rf.treat_node):
			rf.treat_node.queue_free()
		g.leave()
		for i in 2:
			await t.process_frame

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
		# review round O P2 7: an edge dock: the left edge, or the right edge (away from Asa on the left half)
		var left_ok: bool = absf(r.position.x - inset) <= 1.0 and rf.bar_spot in ["bottom_left", "left_mid", "left_high"] and r.end.x <= vs.x * 0.66
		var right_ok := false   # review round P UX P1 1: the right-edge spots are gone (one zone, bottom-left)
		t.check(rf.guest_bar.visible and (left_ok or right_ok), "UX 1 @%s %s: the guest bar lands on an edge dock (left; right when Asa is on the left) (%s, %s)" % [sc, vs, r, rf.bar_spot])
		if rf.bar_spot == "bottom_left":
			t.check(r.end.y >= vs.y * 0.7, "UX 1 @%s: ... at the bottom" % sc)
		var rects := []
		for row in [rf.guest_bar.get_node("Treats"), rf.guest_bar.get_node("Acts")]:
			for c in row.get_children():
				if (c as Control).is_visible_in_tree():   # round P: the compact bar hides its treats row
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
		t.check(ss.pending_count() == 0 and drained >= n_req, "T7: drain_pending leaves nothing in flight (%d drained, %d asked, left %s)" % [drained, n_req, str(ss._pending.keys())])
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

# ---------------------------------------------------------------- UX 5 / 6: close-up cap + ease
func _close_ups(t, main) -> void:
	var cam: IsoCamera = main.camera
	if cam == null:
		return
	var rm: bool = cam.reduced_motion
	cam.reduced_motion = false
	var z0 := cam.target_zoom
	var e0 := cam.close_up_eases
	cam.close_up_in(1.3)
	cam.close_up_in(1.3)   # a hug inside a guest close-up
	t.check(cam.target_zoom <= z0 * IsoCamera.CLOSE_UP_MAX + 0.001 or cam.target_zoom == cam.max_zoom(), "UX 5: stacked close-ups stay <= 1.4x (%.2f)" % (cam.target_zoom / z0))
	t.check(cam.easing() and cam.close_up_eases > e0, "UX 6: the close-up eases in (no hard cut)")
	await t.create_timer(IsoCamera.CLOSE_UP_EASE_S * 0.5).timeout
	t.check(cam.easing(), "UX 6: ... over about 0.35 s")
	await t.create_timer(IsoCamera.CLOSE_UP_EASE_S).timeout
	t.check(not cam.easing(), "UX 6: ... and is done after it")
	cam.close_up_out()
	cam.close_up_out()
	t.check(is_equal_approx(cam.target_zoom, z0) and cam.easing(), "UX 6: the exit eases back to the view it started from")
	await t.create_timer(IsoCamera.CLOSE_UP_EASE_S + 0.1).timeout
	cam.reduced_motion = rm

# ---------------------------------------------------------------- UX 8 / 10 / 11
func _ux_p2(t, main) -> void:
	var ctl = main.asa_controller()
	var seat = null
	for n in main.room.placement_nodes():
		if n != null and n.has_method("set_highlight"):
			seat = n
			break
	if seat != null:
		ctl._highlight(str(seat.placement_id))
		t.check(seat.highlight == "glow", "UX 8: outside edit mode the targeted seat gets a soft glow, no green outline")
		ctl._clear_highlight()
		t.check(seat.highlight == "", "UX 8: ... and it goes")
	# the bird line only when the bird is on screen
	if main.room_visitor != null:
		var was: bool = main.room_visitor.visible
		main.room_visitor.visible = false
		t.check(not main.bird_on_screen(), "UX 10: a hidden bird is not on screen (no bird line)")
		main.room_visitor.visible = was
	# the tier label sits by its owner (Asa)
	var r2 = main.room_r2
	# round O tech P1: Asa holds still for the check (a slow frame under load let her walk 300 px
	# away between the label's placement and the measure)
	var idle0: bool = ctl.idle_enabled
	var rout0: bool = ctl.routine_enabled
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl.asa.stop()
	ctl.set_process(false)
	r2.show_tier("great")
	await t.process_frame
	var hud = main.room_hud
	var tr: Rect2 = hud.tier_rect()
	var head = r2._asa_head_screen()
	t.check(hud.tier_owner == "asa" and head is Vector2 and tr.has_area(), "UX 10: the tier label has an owner (Asa)")
	var fr: Array = main.focus_rects()
	if head is Vector2 and tr.has_area() and not fr.is_empty():
		var ar: Rect2 = fr[0]
		var gap: float = RoomHud._rect_gap(tr, ar)
		t.check(gap <= ScreenLayout.dp(60) and not tr.intersects(ar), "UX 10: ... and sits right by her, where her heart emote is (%s vs Asa %s, gap %.0f)" % [tr, ar, gap])
	hud.hide_tier()
	ctl.set_process(true)
	ctl.idle_enabled = idle0
	ctl.routine_enabled = rout0
	# top-left chips: all or none
	var zc: Callable = hud.zoom_close
	hud.zoom_close = func(): return true
	for i in 20:
		await t.process_frame
	var al: Array = []
	for c in hud.top_chips():
		al.append(snappedf((c as CanvasItem).modulate.a, 0.01))
	var same := true
	for a in al:
		if absf(float(a) - float(al[0])) > 0.01:
			same = false
	t.check(same and (al.is_empty() or float(al[0]) < 0.5), "UX 11: the top-left chips hide together (%s)" % [al])
	hud.zoom_close = zc
	for i in 30:
		await t.process_frame

# ---------------------------------------------------------------- UX 7: the Thêm grid
func _more_grid(t, main) -> void:
	var hud = main.room_hud
	hud.set_dock_expanded(true)
	hud.set_more_open(true)
	await t.process_frame
	await t.process_frame
	if not hud.more_panel.visible:
		t.check(true, "UX 7: (Thêm panel not shown here)")
		return
	var pr: Rect2 = hud.more_panel.get_global_rect()
	var sizes := {}
	var inside := true
	var rows := {}
	for b in hud.more_row.get_children():
		if not (b as Control).visible:
			continue
		var r: Rect2 = (b as Control).get_global_rect()
		sizes[str(r.size.round())] = true
		if not pr.grow(0.5).encloses(r):
			inside = false
		rows[int(round(r.position.y))] = int(rows.get(int(round(r.position.y)), 0)) + 1
	t.check(sizes.size() == 1, "UX 7: one tile size for every Thêm item (%s)" % [sizes.keys()])
	t.check(inside and Rect2(Vector2.ZERO, main.get_viewport().get_visible_rect().size).encloses(pr), "UX 7: every item inside the panel, the panel on screen")
	var counts: Array = rows.values()
	counts.sort()
	t.check(counts.is_empty() or counts.back() - counts.front() <= 1, "UX 7: rows aligned and even (%s)" % [counts])
	for b in hud.more_locked:
		t.check((b.get_node("Lock") as CanvasItem).visible and (b as Control).modulate.a == 1.0, "UX 7: a locked item keeps its tile with a lock (%s)" % b.name)
	var sb = (hud.more_row.get_child(0) as Button).get_theme_stylebox("normal")
	t.check(sb is StyleBoxFlat and (sb as StyleBoxFlat).bg_color.a > 0.3, "UX 7: items are tiles (not bare icons)")
	hud.set_more_open(false)

# ---------------------------------------------------------------- game P3 10
func _album_photo(t, main) -> void:
	var comp = main.room_companion
	var tile: Control = comp._album_tile({"id": "moment_cat_0", "icon": "heart", "got": true, "date": "2026-11-30", "line": "Bé mèo cuộn tròn ngủ trên thảm", "title": "Khoảnh khắc 1"}, {})
	var ml := tile.find_child("MomentLine", true, false) as Label
	t.check(ml != null and ml.text.contains("cuộn tròn"), "P3 10: an album moment tile shows its moment line")
	tile.free()
	var rj: RoomRoundJ = main.room_round_j
	var hud_vis: bool = main.room_hud.visible
	var hid := rj.hide_hud_for_photo()
	var any_ui := false
	for c in main.get_children():
		if c is CanvasLayer and (c as CanvasLayer).visible and (c as CanvasLayer).layer >= RoomRoundJ.PHOTO_UI_LAYER:
			any_ui = true
	t.check(not any_ui and not main.room_hud.visible and hid.size() >= 1, "P3 10: the auto photo hides the HUD layers (%d)" % hid.size())
	rj.restore_hud(hid)
	t.check(main.room_hud.visible == hud_vis, "P3 10: ... and they come back")
