## Round R (review round 17): the camera keeps Asa whole in a close-up on something else, the lì xì
## card's one spot, and the other round-R fixes (each section says which item).
extends RefCounted

var r14 = load("res://tests/test_r14.gd").new()
var r10
var r16 = load("res://tests/test_r16.gd").new()

func run(t) -> void:
	var main = await r14._boot(t)
	r10 = r14.r10
	r16.r10 = r10
	await _keep_asa(t, main)
	await _lixi_spot(t, main)
	await _toast_wrap(t, main)
	await _opaque_cover(t, main)
	await _herb_pot(t, main)

# ---------------------------------------------------------------- UX P1-b: the close-up keeps her whole
func _keep_asa(t, main) -> void:
	var cam = main.camera
	var ctl = main.asa_controller()
	main.enter_companion_view(true)
	for i in 6:
		await t.process_frame
	cam.companion = false
	cam.follow = ctl.asa
	# aim far above Asa (the tree is up the wall): without the guard her legs leave the bottom of the view
	var vs: Vector2 = cam.view_size()
	cam.close_up_in(IsoCamera.CLOSE_UP_MAX, Vector2(vs.x * 0.55, vs.y * 0.02), true)
	cam.target_pos = cam.clamp_pos(cam.target_pos + (Vector2(vs.x * 0.55, vs.y * 0.02) - vs * 0.5) / cam.target_zoom, cam.target_zoom)
	cam.keep_follow_in_view()
	var half: Vector2 = vs * 0.5 / cam.target_zoom
	var feet: Vector2 = ctl.asa.global_position
	var bottom: float = cam.target_pos.y + half.y
	var top: float = cam.target_pos.y - half.y
	t.check(bottom >= feet.y + 8.0 and top <= feet.y - IsoCamera.ASA_BODY_PX, "R UX P1-b: a close-up elsewhere keeps Asa's whole body in the view (feet %.0f, view y %.0f..%.0f)" % [feet.y, top, bottom])
	var z_ok: bool = cam.target_zoom > cam.close_up_base
	t.check(z_ok, "R UX P1-b: it is still a close-up (zoom %.2f vs %.2f)" % [cam.target_zoom, cam.close_up_base])
	cam.close_up_out()
	for i in 4:
		await t.process_frame
	# a guest / hug close-up (no keep flag) is unchanged: it centres on its target
	var p0: Vector2 = cam.target_pos
	cam.close_up_in(IsoCamera.CLOSE_UP_MAX, Vector2(vs.x * 0.55, vs.y * 0.02))
	t.check(cam.target_pos != p0 or cam.target_zoom > cam.close_up_base, "R UX P1-b: the default close-up still works without the keep flag")
	cam.close_up_out()
	main.enter_companion_view(true)
	await t.process_frame

# ---------------------------------------------------------------- UX P2: the lì xì card's one spot
func _lixi_spot(t, main) -> void:
	# tech 3: the card's spot is one fixed anchor: where Asa stands (or who visits) never moves it
	var rj = main.room_round_j
	var ctl = main.asa_controller()
	main.room_hud.tip_panel.visible = false
	r10._life_with(main, {"event": {"decor": "tet"}, "tet": r10._tet_block(0, {"lixiOpen": true, "fruits": 3, "fruitIds": ["buoi", "chuoi", "quyt"]})})
	main.room_decor_f.relayout()
	await t.process_frame
	main.overlay.release("lixi")
	rj._lixi_last = []
	var spots: Array = []
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var sz := Vector2(vs.x * 0.3, vs.y * 0.25)
	for tile in [Vector2i(2, 2), Vector2i(4, 4), Vector2i(1, 5)]:
		ctl.asa.stop()
		ctl.asa.tile = tile
		ctl.asa.position = ctl.asa.get_parent().to_local(Iso.grid_to_local(Vector2(tile) + Vector2(0.5, 0.5))) if ctl.asa.get_parent() != null else ctl.asa.position
		await t.process_frame
		spots.append(rj._lixi_pick(sz, vs, ((vs - sz) * 0.5).floor()))
	t.check(spots[0] == spots[1] and spots[1] == spots[2], "R tech 3: one anchor wherever Asa stands (%s)" % [str(spots)])
	rj._lixi_last = []
	r10._life_with(main, {"event": {"decor": ""}})
	main.room_decor_f.relayout()

# ---------------------------------------------------------------- UX P2: no orphan word on the toast
func _toast_wrap(t, main) -> void:
	var hud: RoomHud = main.room_hud
	r14._clear_guest(main)
	for txt in ["Mục tiêu tuần \"Đón 3 bạn nhỏ khác nhau\" xong rồi, Asa vui lắm!", "Asa vừa nhận được một món quà nhỏ từ người bạn ghé chơi lúc chiều, vui lắm!"]:
		hud.toast("")
		await t.process_frame
		hud.toast(txt)
		for i in 6:
			await t.process_frame
		var lab: Label = hud.toast_label
		var font := lab.get_theme_font("font")
		var fs := lab.get_theme_font_size("font_size")
		var sb := lab.get_theme_stylebox("normal")
		var pad: float = sb.get_margin(SIDE_LEFT) + sb.get_margin(SIDE_RIGHT) if sb != null else 0.0
		var para := TextParagraph.new()
		para.add_string(lab.text, font, fs)
		para.width = maxf(1.0, lab.size.x - pad - 2.0)
		para.break_flags = TextServer.BREAK_MANDATORY | TextServer.BREAK_WORD_BOUND
		var n := para.get_line_count()
		if n < 2:
			t.check(true, "R UX P2: the toast fits one line at this width ('%s')" % txt.substr(0, 20))
			continue
		var r := para.get_line_range(n - 1)
		var last := lab.text.substr(r.x, r.y - r.x).strip_edges()
		t.check(last.split(" ", false).size() >= 2, "R UX P2: the toast's last line is not one word ('%s' of %d lines)" % [last, n])
		para.width = maxf(1.0, lab.size.x - pad - 2.0 - 12.0)
		t.check(para.get_line_count() > n or n >= 3, "R UX P2: the toast width is the narrowest that keeps %d lines" % n)
	hud.toast("")

# ---------------------------------------------------------------- GAME P2 6: faded only on real overlap
func _opaque_cover(t, main) -> void:
	var occ = main.room_occlusion if main.get("room_occlusion") != null else null
	if occ == null:
		occ = RoomOcclusion.new()
		occ.setup(main)
	var im := Image.create(40, 40, false, Image.FORMAT_RGBA8)
	im.fill(Color(0, 0, 0, 0))
	for y in range(20, 40):
		for x in range(10, 30):
			im.set_pixel(x, y, Color(1, 1, 1, 1))   # an opaque block in the lower middle; transparent corners
	var n := FurnitureNode.new()
	n.frame = {"texture": ImageTexture.create_from_image(im), "region": Rect2(0, 0, 40, 40), "anchor": Vector2.ZERO}
	n.global_position = Vector2.ZERO
	var corner := Rect2(0, 0, 8, 8)     # inside the box, on transparent pixels
	var block := Rect2(12, 22, 8, 8)    # on the opaque block
	t.check(occ.opaque_cut_area(n, corner) == 0.0, "R GAME P2 6: a box corner with no pixels is no overlap (%.0f px)" % occ.opaque_cut_area(n, corner))
	t.check(occ.opaque_cut_area(n, block) >= 48.0, "R GAME P2 6: the opaque block is real overlap (%.0f of %.0f px)" % [occ.opaque_cut_area(n, block), block.get_area()])
	n.free()

# ---------------------------------------------------------------- GAME P2 7: a herb pot while she sows
func _herb_pot(t, main) -> void:
	var rj = main.room_round_j
	var ctl = main.asa_controller()
	var pid: String = main.room_round_f._placement_for("plant")
	if pid == "":
		t.check(true, "R GAME P2 7: (no plant here)")
		return
	ctl.asa.stop()
	rj._finale_pending = false
	rj._finale_t = 0.0
	var ok: bool = rj._side_work({"id": "herbs", "prop": "plant", "pose": "water", "emote": "sparkle", "line": "x", "lineEn": "x"}, true)
	rj._sync_side_pot()
	await t.process_frame
	var pot = rj.side_pot
	t.check(ok and pot != null and is_instance_valid(pot) and pot.is_wanted() and pot.get_parent() == main.room.placement_node(pid), "R GAME P2 7: the herbs side project shows its pot beside the plant")
	rj._side_now = false
	rj._sync_side_pot()
	t.check(pot == null or not pot.is_wanted(), "R GAME P2 7: ...and puts it away when the side project ends")
	ctl.asa.stop()
