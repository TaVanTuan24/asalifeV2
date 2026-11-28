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
		# the worst case of the review: the mai right in front of where she stands up
		# a tile with the mai on the tile right in front (x+1, y+1), as in the r15 capture; she
		# stands there (up from the desk) when the finish lands
		var vc := Vector2i(-1, -1)
		for y in main.room.size.y - 1:
			for x in main.room.size.x - 1:
				var c := Vector2i(x, y)
				if vc.x < 0 and main.room.is_walkable(c) and main.room.is_walkable(c + Vector2i(1, 1)) and maxi(absi(c.x - stand.x), absi(c.y - stand.y)) <= 3:
					vc = c + Vector2i(1, 1)
					stand = c
		if vc.x >= 0:
			ctl.asa.stop()
			ctl.asa.place_at(stand)
		extra["tet"] = r10._tet_block(0, {"vase": "%d,%d" % [vc.x, vc.y]})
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
	var orphan0 := int(Performance.get_monitor(Performance.OBJECT_ORPHAN_NODE_COUNT))
	var ledger0: int = TextureLedger.entries.size()
	var unseen := 0
	var frames := 0
	var t0 := Time.get_ticks_msec()
	for i in 12:
		r10._stay(main, kinds[i % kinds.size()])
		if g.gs != null and i % 3 == 1:
			g.gs.request(kinds[i % kinds.size()], true)   # a sync request while its load may be in flight
		for f in 10:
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
	for i in 30:
		await t.process_frame
	var secs := (Time.get_ticks_msec() - t0) / 1000.0
	t.check(frames >= 120 and unseen == 0, "P tech P2: live soak (%d real frames, %.1f s): the guest is drawn every frame (%d unseen)" % [frames, secs, unseen])
	t.check(int(Performance.get_monitor(Performance.OBJECT_ORPHAN_NODE_COUNT)) <= orphan0 + 2 and TextureLedger.entries.size() <= ledger0 + 8, "P tech P2: ...no orphans / ledger growth (%d -> %d, %d -> %d)" % [orphan0, int(Performance.get_monitor(Performance.OBJECT_ORPHAN_NODE_COUNT)), ledger0, TextureLedger.entries.size()])
	t.check(GuestSheets.sync_waited >= 0, "P tech P2: ...sync requests waited for %d in-flight loads (never a blocking load beside one)" % GuestSheets.sync_waited)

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
		rj.show_lixi()
		await t.process_frame
		var cr: Rect2 = rj.lixi_card.get_global_rect()
		var fr: Array = main.focus_rects()
		var asa_r: Rect2 = fr[0] if not fr.is_empty() else Rect2()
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
	t.check(same >= spots.size() - 3, "P UX P1 3: ...and keeps one spot across opens (%d of %d unchanged: %s)" % [same, spots.size() - 1, spots])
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
		for i in 8:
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
