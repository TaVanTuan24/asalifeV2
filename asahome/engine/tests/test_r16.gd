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
			r10._stay(main, "cat")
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
			var tag := "@%s%s" % [sc, " (sat)" if done else ""]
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
			if not done:
				spots[sc] = [rf.bar_spot, snappedf(r.position.x / ScreenLayout.dp(1.0), 1.0), snappedf((vs.y - r.end.y) / ScreenLayout.dp(1.0), 1.0)]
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
