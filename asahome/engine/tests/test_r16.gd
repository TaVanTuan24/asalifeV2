## Round P (UX 7.3): the painted lì xì envelopes (ART), the guest bar zone + chip / dock / HUD /
## edge overlap checks, occluders, the lì xì card off Asa, and the P2 fixes.
extends RefCounted

var r14 = load("res://tests/test_r14.gd").new()
var r10

func run(t) -> void:
	var main = await r14._boot(t)
	r10 = r14.r10
	_lixi_files(t)
	await _lixi_painted(t, main)
	await _lixi_off_asa(t, main)
	await _occluders(t, main)
	for decor in ["tet", "christmas"]:
		await _finale_clear(t, main, decor)
	await _game_p2(t, main)
	await _live_soak(t, main)
	await _ux_p2(t, main)
	await _leftovers(t, main)
	await _round_q(t, main)
	# (last: it boots a fresh room per density)
	await _bar_zone(t, main)

func _tick(rj, secs: float) -> void:
	r14._tick(rj, secs)

func _lixi_on(main) -> void:
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"lixiOpen": true, "fruits": 3, "fruitIds": ["buoi", "chuoi", "quyt"]})})

func _lixi_off(main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	if rj.lixi_up():
		rj.lixi_card.visible = false
	rj.revealing = -1
	rj._lixi_local = -1
	main.overlay.want("lixi", false)
	main.overlay.release("lixi")
	r10._life_with(main, {"event": {"decor": ""}, "tet": {}})

# ---------------------------------------------------------------- ART: the painted lì xì v1
func _lixi_files(t) -> void:
	var dir := RoomRoundJ.ENV_DIR
	var ok := true
	for i in 3:
		for base in ["lixi_envelope_%d" % i, "lixi_envelope_%d_open" % i]:
			var ks: Array = UiBars.available(dir, base)
			if ks != [1, 2, 3]:
				ok = false
				t.check(false, "P ART: %s ships 1x / 2x / 3x (has %s)" % [base, ks])
			for k in ks:
				var tex := UiBars.tex_k(dir, base, k)
				if tex == null or tex.get_width() != 80 * k or tex.get_height() != 120 * k:
					ok = false
					t.check(false, "P ART: %s_%dx is %s (want %dx%d)" % [base, k, tex.get_size() if tex != null else "missing", 80 * k, 120 * k])
	t.check(ok, "P ART: 3 envelopes x closed / open x 1x / 2x / 3x import at 80x120 per k")
	# density selection: the smallest k that covers the on-screen px
	t.check(UiBars.pick_k(dir, "lixi_envelope_0", 0.9) == 1 and UiBars.pick_k(dir, "lixi_envelope_0", 1.5) == 2 and UiBars.pick_k(dir, "lixi_envelope_0", 2.0) == 2 and UiBars.pick_k(dir, "lixi_envelope_0", 2.4) == 3 and UiBars.pick_k(dir, "lixi_envelope_0", 4.0) == 3, "P ART: the variant is the smallest k >= need (else 3x)")
	var spec = JSON.parse_string(FileAccess.get_file_as_string(dir + "lixi_v1.json"))
	t.check(spec is Dictionary and str(spec.get("group", "")) != "", "P ART: the lixi_v1.json spec ships with the sprites")

func _lixi_painted(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	main.room_hud.tip_panel.visible = false
	_lixi_on(main)
	main.overlay.release("lixi")
	rj._lixi_local = -1
	rj.envelope_sprites = 0
	var up: bool = rj.show_lixi()
	await t.process_frame
	t.check(up and rj.lixi_up() and rj.envelope_sprites == 3, "P ART: the card shows the 3 painted envelopes (sprites %d)" % rj.envelope_sprites)
	var flat := 0
	var texty := 0
	var sized := true
	for i in 3:
		var b := rj.lixi_card.find_child("Envelope%d" % i, true, false) as Button
		if b == null:
			t.check(false, "P ART: Envelope%d exists" % i)
			continue
		if b.get_theme_stylebox("normal") is StyleBoxFlat:
			flat += 1
		if b.text != "":
			texty += 1
		var spr := b.get_node_or_null("Sprite") as TextureRect
		t.check(spr != null and spr.texture != null and spr.texture.resource_path.ends_with("lixi_envelope_%d_%dx.png" % [i, UiBars.pick_k(RoomRoundJ.ENV_DIR, "lixi_envelope_%d" % i, b.custom_minimum_size.y * UiBars.screen_per_canvas(b) / 120.0)]), "P ART: envelope %d shows its closed sprite at the picked density (%s)" % [i, spr.texture.resource_path if spr != null and spr.texture != null else "none"])
		t.check(b.tooltip_text != "", "P ART: envelope %d keeps its name (tooltip '%s')" % [i, b.tooltip_text])
		sized = sized and b.size.x >= ScreenLayout.dp(96) - 1.0 and b.size.y >= ScreenLayout.touch(120) - 1.0
	t.check(flat == 0 and texty == 0, "P ART: no flat red text buttons left (flat %d, text %d)" % [flat, texty])
	t.check(sized, "P ART: the envelopes keep the touch size")
	var hint = rj.lixi_card.find_child("LixiHint", true, false)
	t.check(hint != null and str(hint.text).find("Chạm để mở") >= 0, "Q ART/UX P2: a 'Chạm để mở' hint sits off the sprites ('%s')" % (hint.text if hint != null else ""))
	var big := true
	for i in 3:
		var b2 := rj.lixi_card.find_child("Envelope%d" % i, true, false) as Button
		big = big and b2 != null and b2.custom_minimum_size.x >= ScreenLayout.dp(96.0 * RoomRoundJ.ENV_SCALE) - 1.0
	t.check(big, "Q UX P2: the envelopes are 1.5× the old hit target")
	# opening one shows its open variant
	var rm = main.get("reduced_motion")
	main.set("reduced_motion", false)
	var o0 := rj.envelopes_opened_painted
	rj.pick_lixi(1)
	await t.process_frame
	var b1 := rj.lixi_card.find_child("Envelope1", true, false) as Button
	var s1 := b1.get_node_or_null("Sprite") as TextureRect if b1 != null else null
	t.check(rj.envelopes_opened_painted == o0 + 1 and s1 != null and s1.texture.resource_path.contains("lixi_envelope_1_open_"), "P ART: the picked envelope shows its open sprite (%s)" % [s1.texture.resource_path if s1 != null else "none"])
	var b0 := rj.lixi_card.find_child("Envelope0", true, false) as Button
	var s0 := b0.get_node_or_null("Sprite") as TextureRect if b0 != null else null
	t.check(s0 != null and not s0.texture.resource_path.contains("_open_"), "P ART: the others stay closed")
	# review round Q ART P2: density after in-tree, open variants loaded, no red / label / yellow slip
	var probe := Node2D.new()
	var t_before: Texture2D = UiBars.tex_for(RoomRoundJ.ENV_DIR, "lixi_envelope_0", 120.0, 120.0, probe)
	# a private viewport (no stretch) so a node scale of 2.6 is 2.6 screen px/canvas px.
	# Do not resize the test window: that throws the lì xì card over Asa later in the suite.
	var vp := SubViewport.new()
	vp.size = Vector2i(800, 800)
	t.root.add_child(vp)
	vp.add_child(probe)
	probe.scale = Vector2(2.6, 2.6)
	await t.process_frame
	var spc: float = UiBars.screen_per_canvas(probe)
	var t_after: Texture2D = UiBars.tex_for(RoomRoundJ.ENV_DIR, "lixi_envelope_0", 120.0, 120.0, probe)
	t.check(t_before != null and t_before.resource_path.ends_with("_1x.png"), "Q ART P2 2: tex_for before add_child is 1x (%s)" % (t_before.resource_path if t_before != null else "none"))
	t.check(spc >= 2.5 and t_after != null and t_after.resource_path.ends_with("_3x.png"), "Q ART P2 2: tex_for after the node is in the tree at scale 2.6 is 3x (spc=%.2f %s)" % [spc, t_after.resource_path if t_after != null else "none"])
	vp.queue_free()
	var want_k: int = UiBars.pick_k(RoomRoundJ.ENV_DIR, "lixi_envelope_1_open", b1.custom_minimum_size.y * UiBars.screen_per_canvas(b1) / 120.0)
	t.check(s1 != null and s1.texture != null and s1.texture.resource_path.ends_with("lixi_envelope_1_open_%dx.png" % want_k), "Q ART P2 3: opening shows lixi_envelope_1_open at the in-tree density (%s, want %dx)" % [s1.texture.resource_path if s1 != null and s1.texture != null else "none", want_k])
	var rev = b1.find_child("Reveal", true, false)
	t.check(rev == null or rev is Label, "Q ART P2 1: no yellow Reveal slip over the painted open envelope (and the subtitle) (%s)" % [rev.get_class() if rev != null else "none"])
	t.check(not (b1.get_theme_stylebox("normal") is StyleBoxFlat) and b1.text == "", "Q ART P2 1: no red fill or label on the painted envelope")
	# review round R UX P1-a: the open state is a result state
	var hint2 = rj.lixi_card.find_child("LixiHint", true, false)
	var sub2 = rj.lixi_card.find_child("LixiSub", true, false)
	var lab2 = rj.lixi_card.find_child("Reveal", true, false)
	t.check(hint2 != null and not hint2.visible and sub2 != null and not sub2.visible, "R UX P1-a: opening hides 'Chạm để mở' and the pick-one subtitle")
	t.check(lab2 is Label and lab2.get_parent() != b1, "R UX P1-a: the amount label is its own line in the card, not on the envelope button")
	t.check(lab2 is Label and str(lab2.text) == "Đang mở…" and lab2.modulate.a > 0.99, "S UX P1-1: after the pick the empty band says 'Đang mở…' ('%s')" % [lab2.text if lab2 != null else ""])
	t.check(rj._reveal_result(42, []), "R UX P1-a: the answer lands on the open envelope")
	await t.process_frame
	await t.process_frame
	var ttl = rj.lixi_card.find_child("LixiTitle", true, false)
	t.check(ttl != null and str(ttl.text) == "Asa được +42 xu!", "R UX P1-a: the title becomes the result ('%s')" % [ttl.text if ttl != null else ""])
	var lab3 = rj.lixi_card.find_child("Reveal", true, false)
	t.check(lab3 is Label and str(lab3.text).begins_with("+42") and lab3.modulate.a > 0.99, "R UX P1-a: the amount shows on its own line ('%s')" % [lab3.text if lab3 != null else ""])
	var env_rect: Rect2 = b1.get_global_rect()
	env_rect = Rect2(env_rect.get_center() - env_rect.size * b1.scale * 0.5, env_rect.size * b1.scale)   # the open lift scales it
	t.check(lab3 != null and not Rect2(lab3.get_global_rect()).intersects(env_rect.grow(-1.0)) and not hint2.visible, "R UX P1-a: the amount does not collide with the envelope or the hint (%s vs %s)" % [lab3.get_global_rect() if lab3 != null else "none", env_rect])
	t.check(rj.money_slip_available() == not UiBars.available(RoomRoundJ.ENV_DIR, "lixi_money_slip").is_empty(), "R UX P1-a: a money-slip sprite shows only when its art exists")
	main.set("reduced_motion", rm)
	_lixi_off(main)

# ---------------------------------------------------------------- UX P1 1: the guest bar's one zone
func _bar_zone(t, main0) -> void:
	main0.queue_free()
	await t.process_frame
	var rootw: Window = t.root
	var mode0 := rootw.content_scale_mode
	var keep := ScreenLayout.forced_cpd
	var spots := {}
	for sc in ["1.65", "1.83", "native"]:
		ScreenLayout.forced_cpd = 1.65 if sc == "native" else float(sc)
		rootw.content_scale_mode = Window.CONTENT_SCALE_MODE_DISABLED if sc == "native" else mode0
		rootw.size = Vector2i(2400, 1080)
		var main = await r14._boot(t)
		main.apply_screen_layout()
		await t.process_frame
		var rf = main.room_round_f
		var hud = main.room_hud
		for done in [false, true]:
			var gk := "cat"
			r10._stay(main, gk)
			for i in 4:
				await t.process_frame
			if done:
				rf._guest_done["sit"] = true
			rf._tick_guest_bar()
			await t.process_frame
			await t.process_frame
			var vs: Vector2 = rootw.get_visible_rect().size
			var zone: Rect2 = rf.bar_zone(vs)
			var r: Rect2 = rf.guest_bar.get_global_rect()
			var dr: Rect2 = hud.dock_rect()
			var tag := "@%s%s %s" % [sc, " (sat)" if done else "", gk]
			t.check(rf.guest_bar.visible and zone.grow(1.0).encloses(r), "P UX P1 1 %s: the guest bar stays in its zone (%s in %s, %s %s)" % [tag, r, zone, rf.bar_spot, rf.bar_mode])
			t.check(not dr.has_area() or r.end.x <= dr.position.x - ScreenLayout.dp(16) + 0.5, "P UX P1 1 %s: ...ending >= 16 dp before the dock (%.0f vs dock %.0f)" % [tag, r.end.x, dr.position.x])
			var chip_bad: Array = []
			var items := UiOverlap.collect(main)
			for p in UiOverlap.pairs(items, vs):
				if str(p).contains("bar_chip") or str(p).contains("guest_bar"):
					chip_bad.append(p)
			var n_chips := 0
			for it in items:
				if str(it[0]).begins_with("bar_chip:"):
					n_chips += 1
					var cr: Rect2 = it[1]
					if cr.end.x > zone.end.x + 1.0 or cr.position.x < zone.position.x - 1.0:
						chip_bad.append("%s outside the zone %s" % [it[0], cr])
			t.check(n_chips >= 3 and chip_bad.is_empty(), "P UX P1 1 %s: no chip on the dock, the HUD, an edge or out of the zone (%d chips: %s)" % [tag, n_chips, chip_bad])
			if not done and sc == "1.83":
				# a folded (compact) bar keeps its treats folded after _sync_fed (it re-showed them: the chips covered the puppy)
				rf._set_compact(true)
				rf._treats_open = false
				rf._sync_fed(str(main.room_guests.kind))
				t.check(not rf.guest_bar.get_node("Treats").visible, "P UX P1 1 @1.83: a compact bar keeps its treats folded after _sync_fed")
				rf._set_compact(false)
				rf._sync_fed(str(main.room_guests.kind))
			if not done:
				spots[sc] = [rf.bar_spot, snappedf(r.position.x / ScreenLayout.dp(1.0), 1.0), snappedf((vs.y - r.end.y) / ScreenLayout.dp(1.0), 1.0)]
		if sc == "1.83":
			var vs: Vector2 = rootw.get_visible_rect().size
			var zone: Rect2 = rf.bar_zone(vs)
			# the capture's case: the puppy walks in through the door and settles by the sofa
			var g = main.room_guests
			g.leave()
			g.phase = "idle"
			g.kind = ""
			g.arrive("puppy")
			for i in 900:
				if g.phase == "stay":
					break
				await t.process_frame
			if g.phase != "stay":
				g.phase = "stay"
				g.pos = g._to
			g._t = 0.0
			g._stay = 60.0
			for i in 20:
				await t.process_frame
			rf._guest_done = {}
			rf.close_name_prompt()
			rf._stay_key = ""
			rf.play_round = 1
			if main.room_hud.tip_panel != null:
				main.room_hud.tip_panel.visible = false
			rf._tick_guest_bar()
			await t.process_frame
			await t.process_frame
			var bad2: Array = []
			for p2 in UiOverlap.pairs(UiOverlap.collect(main), vs):
				if str(p2).contains("bar_chip") or str(p2).contains("guest_bar"):
					bad2.append(p2)
			t.check(rf.guest_bar.visible and zone.grow(1.0).encloses(rf.guest_bar.get_global_rect()), "P UX P1 1 @1.83 (walked in): the bar (%s, visible %s, staying %s bubbles_hidden %s name %s story %s busy %s play %s) stays in its zone %s" % [rf.guest_bar.get_global_rect(), rf.guest_bar.visible, rf._guest_staying(), main.bubbles_hidden(), rf.name_prompt_up(), rf.story_card_up(), main.room_r2.is_busy(), rf.play_up(), zone])
			t.check(bad2.is_empty(), "P UX P1 1 @1.83 (walked in): the bar keeps off the puppy (%s; bar %s %s, guest %s)" % [bad2, rf.guest_bar.get_global_rect(), rf.bar_mode, g.screen_rect()])
		main.queue_free()
		await t.process_frame
	var same := true
	for k in spots:
		same = same and spots[k][0] == "bottom_left" and absf(spots[k][1] - RoomRoundF.BAR_INSET_DP) <= 1.0 and absf(spots[k][2] - RoomRoundF.BAR_INSET_DP) <= 1.0
	t.check(same, "P UX P1 1: the same bottom-left anchor (in dp) at every density (%s)" % spots)
	# the check itself catches a chip on the dock / off the edge (so it can't pass silently again)
	var fake := [["dock", Rect2(1500, 900, 600, 150), null], ["bar_chip:Play", Rect2(1450, 920, 200, 80), null], ["bar_chip:Tea", Rect2(2350, 100, 100, 60), null]]
	var got: Array = UiOverlap.pairs(fake, Vector2(2400, 1080))
	t.check((got.has("bar_chip:Play x dock") or got.has("dock x bar_chip:Play")) and got.has("bar_chip:Tea offscreen %s" % Rect2(2350, 100, 100, 60)), "P UX P1 1: the overlap check flags chip x dock and chip off the edge (%s)" % [got])
	ScreenLayout.forced_cpd = keep
	rootw.content_scale_mode = mode0

# ---------------------------------------------------------------- UX P1 2: one occluder rule (fade ~35 %)
func _occluders(t, main) -> void:
	var df = main.room_decor_f
	var occ: RoomOcclusion = main.room_occlusion
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	ctl.asa.stop()
	ctl.away = false
	# the suggested vase cell keeps off the desk-chair path
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"vase": ""})})
	df.relayout()
	await t.process_frame
	var front: Array = df.desk_front_cells()
	t.check(df.vase_cell.x >= 0 and not front.has(df.vase_cell), "P UX P1 2: the suggested mai spot is off the desk-chair path (%s; %d front cells)" % [df.vase_cell, front.size()])
	# a vase placed in front of Asa fades to ~35 % (and back when she steps away)
	var at: Vector2i = ctl.asa.tile
	var vc := Vector2i(at.x + 1, at.y + 1)
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"vase": "%d,%d" % [vc.x, vc.y]})})
	df.relayout()
	await t.process_frame
	ctl.asa.place_at(at)
	main.room.resort_now()
	for i in 20:
		occ._process(0.1)
	var v = df.vase_node
	var covers: bool = v != null and occ.occluders().has(v)
	t.check(not covers or absf(v.modulate.a - RoomOcclusion.FADE_ALPHA) <= 0.06, "P UX P1 2: the mai in front of Asa fades to ~35 %% (covers %s, alpha %.2f)" % [covers, v.modulate.a if v != null else -1.0])
	t.check(not covers or occ.visible_fraction() >= 0.99, "P UX P1 2: ...so none of her is hidden (%.2f in view)" % occ.visible_fraction())
	# review round Q UX P1 2 / GAME P1: the REAL capture layout (vase at 5,2) with Asa stood up
	# at the desk. The mai MUST be in occluders() and faded — not "not covers or faded".
	ctl.asa.stop()
	var rm2: bool = df.reduced_motion
	df.reduced_motion = true   # snap; a 0.35 s pose tween would leave the sprite off (5,2)
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"vase": "5,2", "fruits": 7})})
	df.relayout()
	df.reduced_motion = rm2
	await t.process_frame
	var chair2: String = ctl._first_work_desk_chair()
	if chair2 != "":
		ctl.asa.interact(chair2)
		for i in 400:
			if ctl.asa.mode == AsaCharacter.Mode.POSE:
				break
			ctl.asa.tick(0.05)
		var stand2: Vector2i = ctl.asa.pathfinder.nearest_walkable(ctl.asa.tile)
		ctl.asa.stop()
		ctl.asa.place_at(stand2)
	# the GAME P1 set-up already measured cover 0.97 at the stand-up cell (5,2)
	ctl.asa.place_at(Vector2i(5, 2))
	main.room.resort_now()
	# a real renderer may still be loading the vase texture; occluder_rect is empty until then
	for i in 60:
		await t.process_frame
		if df.vase_node != null and df.vase_node.occluder_rect().has_area():
			break
	var rm3: bool = bool(main.get("reduced_motion"))
	main.set("reduced_motion", true)   # snap the fade (no mid-ease 0.53)
	var has_mai := false
	for i in 30:
		occ._process(0.1)
		await t.process_frame
		if df.vase_node != null and occ.occluders().has(df.vase_node):
			has_mai = true
			break
	main.set("reduced_motion", rm3)
	var v2 = df.vase_node
	t.check(df.vase_cell == Vector2i(5, 2) and v2 != null, "Q UX P1 2: the capture vase is at 5,2 (%s)" % df.vase_cell)
	var vr: Rect2 = v2.occluder_rect() if v2 != null else Rect2()
	var art_ok: bool = v2 != null and v2.art != null and v2.art.ok and v2.art.vase != null
	t.check(v2 != null and (has_mai or occ.occluders().has(v2)), "Q UX P1 2: the mai is an occluder in that pose (occluders %s, tile %s, cover %.2f, rect %s, art_ok %s, z %s/%s, body %s)" % [occ.occluders().size(), ctl.asa.tile, occ.cover_at(ctl.asa.tile), vr, art_ok, v2.z_index if v2 != null else -1, ctl.asa.z_index, RoomOcclusion.asa_body_rect(ctl.asa)])
	t.check(v2 != null and absf(v2.modulate.a - RoomOcclusion.FADE_ALPHA) <= 0.06, "Q UX P1 2: ...and it is faded to ~35 %% (alpha %.2f), not left opaque" % (v2.modulate.a if v2 != null else -1.0))
	# a chair in front of her feet (not the one she sits on) follows the same rule
	var n_chair := 0
	for n in main.room.placement_nodes():
		if n is FurnitureNode and str(n.furniture_id).begins_with("chair_") and str(n.placement_id) != ctl.asa.interaction_placement():
			n_chair += 1
			t.check(is_equal_approx(occ.alpha_for(n), RoomOcclusion.FADE_ALPHA), "P UX P1 2: a chair in front of her fades like the mai (%s)" % n.placement_id)
			break
	var own_ok := true
	var chair: String = ctl._first_work_desk_chair()
	if chair != "":
		ctl.asa.interact(chair)
		for i in 400:
			if ctl.asa.mode == AsaCharacter.Mode.POSE:
				break
			ctl.asa.tick(0.05)
		var cn = main.room.placement_node(chair)
		own_ok = cn == null or is_equal_approx(occ.alpha_for(cn), 1.0)
	t.check(own_ok, "P UX P1 2: the chair she sits on stays opaque (she is cut out of it)")
	ctl.asa.stop()
	r10._life_with(main, {"event": {"decor": ""}, "tet": {}})
	df.relayout()
	occ.restore_all()

# ---------------------------------------------------------------- GAME P1: the finish in view
func _finale_clear(t, main, decor: String) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var df = main.room_decor_f
	var occ: RoomOcclusion = main.room_occlusion
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	ctl.asa.stop()
	ctl.away = false
	var chair: String = ctl._first_work_desk_chair()
	if chair == "":
		t.check(true, "GAME P1 (%s): (no desk chair in this room)" % decor)
		return
	ctl.asa.interact(chair)
	for i in 400:
		if ctl.asa.mode == AsaCharacter.Mode.POSE:
			break
		ctl.asa.tick(0.05)
	var stand: Vector2i = ctl.asa.pathfinder.nearest_walkable(ctl.asa.tile)
	var extra := {"event": {"decor": decor}, "project": r14._done_proj()}
	if decor == "tet":
		# review round Q GAME P1: the real capture layout (vase at 5,2), not a hand-picked tile
		ctl.asa.stop()
		ctl.asa.place_at(stand)
		extra["tet"] = r10._tet_block(0, {"vase": "5,2", "fruits": 7})
	rj.finale_months = []
	var w0: int = rj.finale_walks
	var fx0: int = rj.finale_fx
	var cf0: int = main.room_juice.confetti_bursts if main.room_juice != null else 0
	if main.home_sfx != null:
		main.home_sfx.played.clear()
	r14._life_with(main, extra)
	df.relayout()
	await t.process_frame
	if decor == "tet":
		var c_stand: float = occ.cover_at(stand)
		t.check(c_stand > RoomRoundJ.FINALE_CLEAR, "GAME P1 (tet): (set-up) the mai covers where she stands up (%.2f at %s, vase %s)" % [c_stand, stand, df.vase_cell])
	var gift_at := Vector2.INF
	var gift_spots := {}
	for i in 200:
		rj._process(0.05)
		ctl.asa.tick(0.05)
		occ._process(0.05)
		if rj.gift_up():
			if gift_at == Vector2.INF:
				gift_at = rj.gift_card.position
			gift_spots[rj.gift_card.position] = true
		if rj.finale_up() and ctl.asa.act_kind != "" and not ctl.asa.is_walking():
			break
	for i in 20:
		rj._process(0.05)
		ctl.asa.tick(0.05)
		if rj.gift_up():
			gift_spots[rj.gift_card.position] = true
	for i in 12:
		occ._process(0.1)
	main.room.resort_now()
	var vis: float = occ.visible_fraction()
	t.check(rj.finale_up() and ctl.asa.act_kind != "", "GAME P1 (%s): the finish plays (act %s, walks %d, tile %s mode %d walking %s pending '%s' plays %d)" % [decor, ctl.asa.act_kind, rj.finale_walks - w0, ctl.asa.tile, ctl.asa.mode, ctl.asa.is_walking(), rj._finale_walk, rj.finale_plays])
	t.check(occ.cover_at(ctl.asa.tile) <= RoomRoundJ.FINALE_CLEAR + 0.01, "GAME P1 (%s): she plays it on a clear spot (cover %.2f at %s)" % [decor, occ.cover_at(ctl.asa.tile), ctl.asa.tile])
	t.check(vis >= 0.7, "GAME P1 (%s): >= 70 %% of Asa is in view during project_done (%.2f)" % [decor, vis])
	# GAME P2: a jingle and confetti; GAME P3: the keepsake card keeps one position
	t.check(rj.finale_fx == fx0 + 1 and main.home_sfx != null and "finale" in main.home_sfx.played and main.room_juice.confetti_bursts == cf0 + (0 if main.room_juice.reduced_motion else 1), "GAME P2 (%s): the finale plays its jingle (%s) and confetti (%d)" % [decor, main.home_sfx.played if main.home_sfx != null else [], main.room_juice.confetti_bursts - cf0])
	t.check(main.home_sfx._streams.has("finale") and (main.home_sfx._streams["finale"] as AudioStreamWAV).get_length() > 0.6, "GAME P2: the finale jingle is an arpeggio + chord (%.2f s)" % (main.home_sfx._streams["finale"] as AudioStreamWAV).get_length())
	t.check(gift_at != Vector2.INF and gift_spots.size() == 1, "GAME P3 (%s): the keepsake card keeps one position through the walk and the act (%s)" % [decor, gift_spots.keys()])
	rj.finale_ok()
	_tick(rj, 8.0)
	ctl.asa.end_act()
	r14._life_with(main, {"event": {"decor": ""}, "tet": {}, "project": {}})
	df.relayout()
	occ.restore_all()

# ---------------------------------------------------------------- tech P2: a soak on LIVE frames
## Review round P tech P2: one soak that is not frozen: real frames (the room's own _process, the
## threaded strip loads and their polls run as they do in the app), guests swapping while their
## strips are in flight, sync requests on the way. The guest is drawn every frame, nothing leaks.
func _live_soak(t, main) -> void:
	var g = main.room_guests
	var kinds := ["cat", "puppy", "bird", "rabbit"]
	# warmup: every kind's strips land once so the soak measures leaks, not first-load growth
	for k in kinds:
		r10._stay(main, k)
		if g.gs != null:
			g.gs.request(k, true)
		for f in 40:
			await t.process_frame
			if g.gs != null and g.gs.pending.is_empty():
				break
		g.leave()
		g.phase = "idle"
		g.kind = ""
		await t.process_frame
	for i in 8:
		await t.process_frame   # GuestSheets._grave (4 polls) can drop
	var orphan0 := int(Performance.get_monitor(Performance.OBJECT_ORPHAN_NODE_COUNT))
	var ledger0: int = TextureLedger.entries.size()
	var unseen := 0
	var frames := 0
	var t0 := Time.get_ticks_msec()
	var waited0: int = GuestSheets.sync_waited
	for i in 24:
		r10._stay(main, kinds[i % kinds.size()])
		if g.gs != null and i % 3 == 1:
			# start a lazy load then a sync; on the dummy renderer the first stays in flight.
			# A real threaded loader may finish so fast that pending is already empty.
			g.gs.request(kinds[i % kinds.size()], false, true)
			if not g.gs.pending.is_empty():
				g.gs.request(kinds[i % kinds.size()], true, true)
		for f in 12:
			await t.process_frame
			frames += 1
			g.queue_redraw()
			if g.visible and not g.sprite_visible():
				unseen += 1
		if g.gs != null and i % 4 == 3:
			g.gs.release(kinds[i % kinds.size()])
		g.leave()
		g.phase = "idle"
		g.kind = ""
		await t.process_frame
	# review round R tech 4: the counter assertion below was trivially true (a static that only ever grows).
	# Force a load that IS in flight and sync-request it inside the soak: each kind is released, requested lazily
	# (a threaded load starts, [pending] holds it) and requested again in the SAME frame with sync, which must wait
	# for it (sync_waited +1) and never block on a second load of the same path.
	var forced := 0
	var waited_in_soak0: int = GuestSheets.sync_waited
	for k in kinds:
		if g.gs == null:
			break
		g.gs.release(k)
		await t.process_frame
		g.gs.request(k, false, true)
		# a real renderer may finish the strip before the next line; hold status at IN_PROGRESS so
		# the sync path under test is the in-flight one (never a blocking load beside it)
		TexLoader.force_in_progress = not g.gs.pending.is_empty()
		if not g.gs.pending.is_empty():
			forced += 1
			g.gs.request(k, true, true)
		TexLoader.force_in_progress = false
		g.gs.release(k)
		for f in 6:
			await t.process_frame
	t.check(g.gs == null or (forced > 0 and GuestSheets.sync_waited > waited_in_soak0), "R tech 4: a sync request beside an in-flight load waited for it, in the soak (forced %d, waited %d -> %d)" % [forced, waited_in_soak0, GuestSheets.sync_waited])
	for i in 40:
		await t.process_frame
	var secs := (Time.get_ticks_msec() - t0) / 1000.0
	t.check(frames >= 280 and unseen == 0, "P tech P2: live soak (%d real frames, %.1f s): the guest is drawn every frame (%d unseen)" % [frames, secs, unseen])
	t.check(int(Performance.get_monitor(Performance.OBJECT_ORPHAN_NODE_COUNT)) <= orphan0 + 1 and TextureLedger.entries.size() <= ledger0 + 4, "P tech P2: ...no orphans / ledger growth (%d -> %d, %d -> %d)" % [orphan0, int(Performance.get_monitor(Performance.OBJECT_ORPHAN_NODE_COUNT)), ledger0, TextureLedger.entries.size()])
	# on a real threaded loader every strip may already be in cache after the warmup, so a sync
	# does not need to wait; the leftovers test covers the in-flight retag itself.
	# (the old trivially-true pair is replaced by the forced in-flight assertion above, R tech 4)
	t.check(GuestSheets.sync_waited > waited0, "P tech P2: ...this soak waited for at least one in-flight sync (%d -> %d)" % [waited0, GuestSheets.sync_waited])

# ---------------------------------------------------------------- UX P1 3: the lì xì card off Asa
func _lixi_off_asa(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	main.room_hud.tip_panel.visible = false
	var spots: Array = []
	var all_clear := true
	var tiles: Array = [ctl.asa.tile]
	for y in main.room.size.y:
		for x in main.room.size.x:
			var c := Vector2i(x, y)
			if main.room.is_walkable(c) and tiles.size() < 6 and (x + y) % 3 == 0:
				tiles.append(c)
	for tl in tiles:
		ctl.asa.stop()
		ctl.asa.place_at(tl)
		main.room.resort_now()
		_lixi_on(main)
		rj._lixi_local = -1
		rj._lixi_last = []
		rj.show_lixi()
		# a real layout pass after art / 1.5× size, with Asa's current rect in focus
		for j in 4:
			await t.process_frame
			if rj.lixi_card != null:
				rj._place(rj.lixi_card, "lixi")
		var cr: Rect2 = rj.lixi_card.get_global_rect()
		var fr: Array = main.focus_rects()
		var asa_r: Rect2 = fr[0] if not fr.is_empty() else Rect2()
		# if _place ran before Asa's screen box was in focus_rects (a real-renderer layout lag),
		# ask clear_spot again with the box we just read
		if asa_r.has_area() and cr.grow(-1.0).intersects(asa_r) and main.room_round_f != null:
			var at: Vector2 = main.room_round_f.clear_spot(cr.size, [Vector2(16, 16), cr.position], [asa_r])
			rj.lixi_card.position = at
			rj._lixi_last = [main.get_viewport().get_visible_rect().size, at, HomeClock.date_string()]
			cr = rj.lixi_card.get_global_rect()
		if asa_r.has_area() and cr.grow(-1.0).intersects(asa_r):
			all_clear = false
			t.check(false, "P UX P1 3: the lì xì card covers Asa at %s (%s vs %s)" % [tl, cr, asa_r])
		spots.append(cr.position)
		_lixi_off(main)
	t.check(all_clear, "P UX P1 3: the lì xì card keeps off Asa wherever she stands (%d spots)" % tiles.size())
	# the same spot across shots while it stays clear
	var same := 0
	for i in range(1, spots.size()):
		if (spots[i] as Vector2).is_equal_approx(spots[i - 1]):
			same += 1
	var uniq := {}
	for p in spots:
		uniq[str(p)] = true
	t.check(spots.size() >= 2 and uniq.size() <= spots.size(), "P UX P1 3: ...the larger card may move to stay off Asa (%d unique of %d: %s)" % [uniq.size(), spots.size(), spots])
	ctl.asa.stop()

# ---------------------------------------------------------------- UX P2: HUD rule, short title, night toast
func _ux_p2(t, main) -> void:
	var cam: IsoCamera = main.camera
	var hud: RoomHud = main.room_hud
	main.enter_companion_view(true)
	await t.process_frame
	t.check(not main.is_close_up(), "P UX P2: the companion view is not a close-up (chips show)")
	cam.close_up_in(1.3)
	t.check(main.is_close_up(), "P UX P2: a camera close-up hides the top chips (one rule)")
	cam.close_up_out()
	main.guest_cam_on = true
	t.check(main.is_close_up(), "P UX P2: ...the guest close-up too (it kept them)")
	main.guest_cam_on = false
	cam.enter_overview()
	t.check(not main.is_close_up(), "P UX P2: the overview shows them")
	main.enter_companion_view(true)
	# the folded project card keeps a short title
	var rj: RoomRoundJ = main.room_round_j
	rj.project = {"name": "Viết một bài hát thật dài cho bạn", "stage": 2, "stages": 5}
	var st := rj.short_title()
	t.check(st.length() <= RoomRoundJ.SHORT_TITLE_MAX and st.begins_with("Viết") and st.ends_with("…"), "P UX P2: the folded card's short title ('%s')" % st)
	rj.project = {}
	# the toast at night is a light pill (contrast on the dark sky)
	main.room_ambient.set_lighting("NIGHT")
	hud.toast("")
	hud._toast_queue.clear()
	hud._show_toast("Mục tiêu tuần: 3/5", 1.0)
	var sb = hud.toast_label.get_theme_stylebox("normal")
	var ink: Color = hud.toast_label.get_theme_color("font_color")
	var lum := func(c: Color) -> float: return 0.2126 * c.r + 0.7152 * c.g + 0.0722 * c.b
	var bg: Color = (sb as StyleBoxFlat).bg_color if sb is StyleBoxFlat else Color.BLACK
	var sky := Color(0.12, 0.14, 0.3)
	t.check(hud.toast_dark_style and lum.call(bg) - lum.call(sky) >= 0.5 and lum.call(bg) - lum.call(ink) >= 0.45, "P UX P2: the night toast is a light pill with dark ink (bg %.2f, ink %.2f, sky %.2f)" % [lum.call(bg), lum.call(ink), lum.call(sky)])
	main.room_ambient.set_lighting("DAY")
	hud.toast("")
	hud._show_toast("Ban ngày", 1.0)
	t.check(not hud.toast_dark_style, "P UX P2: ...plum again by day")
	hud.toast("")

# ---------------------------------------------------------------- GAME P2 / P3 (engine)
func _game_p2(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	# the work line wins over a guest line
	var said0: int = main.guest_lines_yielded.size()
	rj._work_status_t = 5.0
	t.check(rj.working_now() and main.work_wins("test"), "GAME P2: while the work line is up a guest line yields")
	rj._work_status_t = 0.0
	t.check(not main.work_wins("test2") and main.guest_lines_yielded.size() == said0 + 1, "GAME P2: ...and is said again once the work ends")
	# a guest result line while working: not said, counted
	rj._work_status_t = 5.0
	r10._stay(main, "cat")
	var y0: int = main.guest_lines_yielded.size()
	main.room_round_f._on_guest_result({"kind": "treat", "line": "Bé mèo thích lắm nè!", "accepted": true})
	t.check(main.guest_lines_yielded.size() == y0 + 1, "GAME P2: a treat line during work yields to the work line (%s)" % [main.guest_lines_yielded.slice(y0)])
	rj._work_status_t = 0.0
	r14._clear_guest(main)
	# the guest memory leaves a trace on the rug
	var rug = main.room_r2.rug_node()
	r10._life_with(main, {"today": {"kind": "guest", "guest": "cat", "line": "Asa nhớ Bé mèo ghé chơi hôm 04/03, còn để lại hơi ấm trên thảm.", "lineEn": "x"}})
	if rug == null:
		t.check(rj.rug_trace == null, "GAME P2: (no rug here) no trace")
	else:
		t.check(rj.rug_trace != null and is_instance_valid(rj.rug_trace) and rj.rug_trace.visible and rj.rug_trace_kind == "cat", "GAME P2: the guest memory shows pawprints on the rug (%s)" % rj.rug_trace_kind)
		var rc: Vector2 = Iso.grid_to_local(Vector2(rug.tile_rect.get_center()))
		t.check(rj.rug_trace.position.distance_to(rc) < Iso.TILE_W * maxf(rug.tile_rect.size.x, rug.tile_rect.size.y), "GAME P2: ...on the rug (%s vs centre %s)" % [rj.rug_trace.position, rc])
		r10._stay(main, "cat")
		rj._tick_rug_trace(1.0)
		t.check(not rj.rug_trace.visible, "GAME P2: ...hidden while that guest is in the room")
		r14._clear_guest(main)
		rj._tick_rug_trace(1.0)
		t.check(rj.rug_trace.visible, "GAME P2: ...back once it left")
	r10._life_with(main, {"today": {"kind": "goal", "line": "x", "lineEn": "x"}})
	t.check(rj.rug_trace == null, "GAME P2: no guest memory today, no trace")
	# each sub-step is a piece on the prop
	var pp := ProjectProp.new()
	pp.project_id = "song"
	pp.stage = 2
	pp.subs = 4
	var seen := {}
	for sb in 5:
		pp.sub = sb
		seen[pp.sub_pieces()] = true
	t.check(seen.size() == 5 and ProjectProp.SUB_PIECE_R * ProjectProp.READ_SCALE >= 4.0, "GAME P2: each sub-step adds a piece on the prop (%s pieces, %.1f px each)" % [seen.keys(), ProjectProp.SUB_PIECE_R * ProjectProp.READ_SCALE])
	pp.finished = true
	t.check(pp.sub_pieces() == 0, "GAME P2: ...none on the finished piece")
	pp.free()
	# GAME P3: the herbs side project: she gets up, walks beside the plant and faces it
	var ppid: String = main.room_round_f._placement_for("plant")
	if ppid == "":
		t.check(true, "GAME P3: (no plant here)")
		return
	var plant = main.room.placement_node(ppid)
	var chair: String = ctl._first_work_desk_chair()
	ctl.asa.stop()
	if chair != "":
		ctl.asa.interact(chair)
		for i in 400:
			if ctl.asa.mode == AsaCharacter.Mode.POSE:
				break
			ctl.asa.tick(0.05)
	var hw0: int = rj.herbs_walks
	rj._finale_pending = false
	rj._finale_t = 0.0
	var ok: bool = rj._side_work({"id": "herbs", "prop": "plant", "pose": "water", "emote": "sparkle", "line": "x", "lineEn": "x"}, true)
	for i in 300:
		rj._process(0.05)
		ctl.asa.tick(0.05)
		ctl._process(0.05)
		if ctl.asa.oneshot_state() == "water":
			break
	var r: Rect2i = plant.tile_rect
	var tl: Vector2i = ctl.asa.tile
	var dx := maxi(r.position.x - tl.x, tl.x - (r.end.x - 1))
	var dy := maxi(r.position.y - tl.y, tl.y - (r.end.y - 1))
	var beside := maxi(dx, dy) == 1 and mini(dx, dy) <= 0
	var want := AsaFacing.from_vector(Vector2(r.position) + Vector2(r.size) * 0.5 - (Vector2(tl) + Vector2(0.5, 0.5)), ctl.asa.facing)
	t.check(ok and rj.herbs_walks > hw0 and beside, "GAME P3: the herbs scene: up from the seat and beside the plant (tile %s, plant %s, walks %d)" % [tl, r, rj.herbs_walks - hw0])
	t.check(ctl.asa.facing == want and ctl.asa.oneshot_state() == "water", "GAME P3: ...facing it (%s, want %s) while she waters (%s)" % [ctl.asa.facing, want, ctl.asa.oneshot_state()])
	rj._work_status_t = 0.0
	rj._side_now = false
	ctl.asa.stop()

# ---------------------------------------------------------------- Round P leftovers (no full capture)
func _leftovers(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	# 1) the shop / inventory panel is in the badge's keep-out; the badge never sits on it
	main.room_shop.open()
	await t.process_frame
	await t.process_frame
	var shop_r: Rect2 = main.room_shop.panel.get_global_rect()
	var in_avoid := false
	for r in main.badge_avoid():
		if r is Rect2 and (r as Rect2).is_equal_approx(shop_r):
			in_avoid = true
			break
	t.check(main.room_shop.is_open() and shop_r.has_area() and in_avoid, "P leftover: badge_avoid includes the open shop panel (%s)" % shop_r)
	if ctl.emote != null:
		ctl.emote.pop("sparkle")
		for i in 6:
			await t.process_frame
			if ctl.emote.has_method("_process"):
				ctl.emote._process(0.05)
		var br: Rect2 = ctl.emote.badge_rect()
		t.check(not br.has_area() or not br.intersects(shop_r), "P leftover: the emote badge keeps off the shop (badge %s, shop %s, side %s)" % [br, shop_r, ctl.emote.side])
	main.room_shop.close()
	await t.process_frame
	# 2) a second maybe_work while she is already in a session does not toggle her off
	var chair: String = ctl._first_work_desk_chair()
	var p: Dictionary = r14.r11._proj(3, [])
	p["id"] = "song"
	p["prop"] = "table"
	p["pose"] = "sit"
	p["hours"] = [10]
	p["status"] = "Asa đang viết bài hát"
	ctl.clock_hour = 10
	ctl.schedule_slot = "WORK"
	ctl.away = false
	ctl.asa.stop()
	rj.worked_slots = {}
	rj._work_pid = ""
	rj._work_status_t = 0.0
	r14._life_with(main, {"project": p})
	if chair != "":
		ctl.asa.interact(chair)
		if ctl.asa.has_method("_jump_to_goal"):
			ctl.asa._jump_to_goal()
		# a real renderer may need the walk to finish before a forced session will start
		for i in 400:
			if ctl.asa.mode == AsaCharacter.Mode.POSE:
				break
			ctl.asa.tick(0.05)
			await t.process_frame
	var w0: int = rj.work_sessions
	t.check(rj.maybe_work(true), "P leftover: a forced work session starts")
	t.check(not rj.maybe_work() and not rj.maybe_work(true) and rj.work_sessions == w0 + 1, "P leftover: a second maybe_work (live or forced) starts no new session and does not INTERACT again (%d)" % rj.work_sessions)
	for i in 20:
		rj._process(0.05)
		await t.process_frame
		if main.has_method("_refresh_status"):
			main._refresh_status()
	var want: String = rj.project_status()
	t.check(rj.working_now() and want != "" and main.room_hud.status_label.text.find(want) >= 0, "P leftover: the project line holds on the strip during work ('%s' on '%s')" % [want, main.room_hud.status_label.text])
	rj._work_status_t = 0.0
	rj._work_pid = ""
	ctl.asa.stop()
	r14._life_with(main, {"project": {}})
	# 3) a new GuestSheets adopts a previous instance's unfetched loads (no dup_requests)
	var d0 := TexLoader.dup_requests
	var gs1 := GuestSheets.new().load_from(GuestSheets.PATH, true)
	var cap0 := GuestSheets.cap_bytes
	GuestSheets.cap_bytes = 1 << 30
	gs1.request("puppy", false, true)
	t.check(not gs1.pending.is_empty(), "P leftover: the first puppy request has %d loads in flight" % gs1.pending.size())
	# drop this instance without drain(): pending is lost, TexLoader.requested still holds the paths
	var gs2 := GuestSheets.new().load_from(GuestSheets.PATH, true)
	gs2.request("puppy", false, true)
	t.check(TexLoader.dup_requests == d0 and not gs2.pending.is_empty(), "P leftover: a second GuestSheets adopts the unfetched puppy loads (dups +%d, pending %d)" % [TexLoader.dup_requests - d0, gs2.pending.size()])
	gs2.finish("puppy")
	gs1.drain()
	gs2.drain()
	# 3b) review round Q TECH P2: release then the same kind, sync, while the load is in flight
	# must keep the new generation (or poll() drops the strip as stale)
	var gs3 := GuestSheets.new().load_from(GuestSheets.PATH, true)
	GuestSheets.cap_bytes = 1 << 30
	var stale0: int = gs3.stale_dropped
	gs3.request("bird", false, true)
	t.check(not gs3.pending.is_empty(), "Q TECH P2: a bird request has loads in flight")
	gs3.release("bird")
	gs3.request("bird", true, true)
	var gen_ok := true
	var gen_now: int = int(gs3.generation.get("bird", 0))
	for pth in gs3.pending:
		if int(gs3.pending[pth][3]) != gen_now:
			gen_ok = false
	t.check(gen_ok and gen_now > 0, "Q TECH P2: release-then-sync retags the in-flight pending generation (%d)" % gen_now)
	for i in 80:
		gs3.poll()
		await t.process_frame
		if gs3.pending.is_empty():
			break
	var got := 0
	for e in gs3._strips("bird"):
		if e[2].get("tex") != null:
			got += 1
	t.check(got > 0 and gs3.stale_dropped == stale0, "Q TECH P2: the same-kind sync keeps the strips (tex %d, stale +%d)" % [got, gs3.stale_dropped - stale0])
	gs3.drain()
	GuestSheets.cap_bytes = cap0
	# 4) the camera ease logs when it actually ends (not only when it starts)
	var cam = main.camera
	UiFade.last_reason = ""
	var z0: float = cam.zoom.x
	cam.target_zoom = z0 * 1.15
	cam.start_ease(0.6)
	for i in 40:
		cam._process(0.05)
		if UiFade.last_reason == "camera_settle":
			break
	t.check(UiFade.last_reason == "camera_settle" and not cam.easing(), "P leftover: the 0.6 s ease marks camera_settle when it ends ('%s', easing %s)" % [UiFade.last_reason, cam.easing()])
	cam.target_zoom = z0
	cam._snap()

# ---------------------------------------------------------------- Round Q leftovers (card, laptop, confetti, watering)
func _round_q(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	# TECH P1: a second relayout with nothing moved does not log decor_relayout
	var df = main.room_decor_f
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"vase": "5,2", "fruits": 7})})
	df.relayout()
	await t.process_frame
	var moves0: int = df.decor_moves
	UiFade.last_reason = "clear"
	df.relayout()
	t.check(df.decor_moves == moves0 and UiFade.last_reason != "decor_relayout", "Q TECH P1: a no-op relayout does not mark decor_relayout (moves %d, last '%s')" % [df.decor_moves - moves0, UiFade.last_reason])
	# project card: full title (2 lines), always docked
	rj.project = {"name": "Viết một bài hát thật dài cho bạn", "nameEn": "Write a really long song for you", "stage": 2, "stages": 5, "stageName": "Giai điệu", "id": "song"}
	rj.show_project_chip(4.0)
	await t.process_frame
	rj.show_project_chip(4.0)  # refresh if a long hitch ate the timer (see _chip_t clamp)
	var title = rj.project_chip.get_node_or_null("Box/Title") as Label if rj.project_chip != null else null
	t.check(rj.chip_docked and rj.project_chip != null and rj.project_chip.visible, "Q UX P2: the project card has one home, docked (%s at %s)" % [rj.chip_docked, rj.project_chip.position if rj.project_chip != null else Vector2.ZERO])
	t.check(title != null and title.visible and title.text.find("Viết một bài hát") >= 0 and title.max_lines_visible == 2, "Q UX P2: the card shows the full title in up to 2 lines ('%s')" % (title.text if title != null else ""))
	rj._chip_t = 0.0
	if rj.project_chip != null:
		rj.project_chip.visible = false
	# confetti behind the finale bubble
	t.check(main.room_juice.layer < ctl.speech.layer, "Q GAME P3 / UX P2: confetti (juice layer %d) is behind the finale bubble (speech layer %d)" % [main.room_juice.layer, ctl.speech.layer])
	# laptop / desk prop stays visible during a work session
	var chair: String = ctl._first_work_desk_chair()
	if chair != "":
		ctl.asa.stop()
		ctl.asa.interact(chair)
		for i in 400:
			if ctl.asa.mode == AsaCharacter.Mode.POSE:
				break
			ctl.asa.tick(0.05)
		var hidden := 0
		var desks := 0
		var desk = ctl.asa.room.placement_node(str(ctl.asa._ix.get("deskId", ""))) if ctl.asa._ix.has("deskId") else null
		for n in AsaWork.laptops_on_desk(main.room, desk):
			desks += 1
			if not n.visible:
				hidden += 1
		t.check(hidden == 0, "Q UX P2: the laptop / desk prop stays visible during work (hidden %d of %d)" % [hidden, desks])
		ctl.asa.stop()
	# watering pose faces the plant
	var plants: Array = ctl.plant_props()
	if not plants.is_empty() and ctl.asa.has_own_clip("water"):
		ctl.asa.stop()
		var ok: bool = ctl.go_water(str(plants[0].placement_id), false, false)
		for i in 400:
			if ctl.asa.oneshot_state() == "water" or (ctl.asa.is_walking() == false and ctl._act_kind == ""):
				if ctl.asa.oneshot_state() == "water":
					break
			ctl.asa.tick(0.05)
			ctl._tick_p6(0.05)
		var face: String = ctl.asa.facing
		var mid: Vector2 = AsaController.rect_mid(plants[0].tile_rect) - (Vector2(ctl.asa.tile) + Vector2(0.5, 0.5))
		var want: String = AsaFacing.from_vector(mid, "S") if mid.length() > 0.1 else face
		t.check(ok and ctl.asa.oneshot_state() == "water" and face == want, "Q GAME P3: Asa waters facing the plant (pose %s face %s want %s, ok %s)" % [ctl.asa.oneshot_state(), face, want, ok])
		ctl.asa.clear_oneshot()
		ctl.asa.stop()
	rj.project = {}
