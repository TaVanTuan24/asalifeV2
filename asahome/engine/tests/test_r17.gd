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
	await _round_r_fixes(t, main)
	await _side_prop_never_fades(t, main)
	_image_cache_budget(t, main)
	await _no_bye_over_card(t, main)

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
	# the live card re-picks (and rewrites the remembered spot) whenever Asa walks under it: this test drives the picker by
	# hand, so the card itself is kept out of the way (it would make the chain depend on frame timing)
	for live in [rj.lixi_card, rj.chapter_card]:   # (the chapter card shares the lì xì slot and its remembered spot)
		if live != null and is_instance_valid(live):
			live.visible = false
	rj._lixi_last = []
	var spots: Array = []
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var sz := Vector2(vs.x * 0.3, vs.y * 0.25)
	var want := ((vs - sz) * 0.5).floor()
	# S verify: the suite must not lean on what the earlier suites left: the app's routine (a bed / sofa at this hour) and the
	# idle walker would put her back on her spot every frame
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	var place := func(tile: Vector2i) -> void:
		ctl.asa.place_at(tile)   # (position alone is put back from pos_g next frame)
		await t.process_frame
	await place.call(Vector2i(5, 0))
	# the anchor with Asa out of the way: hidden (the camera follows her, so a far tile is not "away" in every suite order)
	ctl.asa.visible = false
	var ref: Vector2 = rj._lixi_pick(sz, vs, want)
	ctl.asa.visible = true
	rj._lixi_last = []
	var clear_all := true
	var same_when_clear := true
	var prev := Vector2.INF
	var cache: Array = []
	for tile in [Vector2i(2, 2), Vector2i(4, 4), Vector2i(1, 5)]:
		await place.call(tile)
		var fr: Array = main.focus_rects()
		var trig_r: Rect2 = (fr[0] as Rect2).grow(ScreenLayout.dp(6)) if not fr.is_empty() else Rect2()   # the picker re-picks within 6 dp of her
		rj._lixi_last = cache.duplicate()   # (the live card may have re-picked in the frames since: this test is about the picker's memory)
		var sp: Vector2 = rj._lixi_pick(sz, vs, want)
		cache = rj._lixi_last.duplicate()
		spots.append(sp)
		var asa_r: Rect2 = (fr[0] as Rect2).grow(ScreenLayout.dp(2)) if not fr.is_empty() else Rect2()   # (the picker keeps 6 dp, the scan allows 4 dp of that)
		if asa_r.has_area() and Rect2(sp, sz).intersects(asa_r):
			clear_all = false
		# she moved but still stands clear of the card's remembered spot: the card does not hop
		if prev != Vector2.INF and not (trig_r.has_area() and Rect2(prev, sz).intersects(trig_r)) and sp != prev:
			same_when_clear = false
		prev = sp
	rj._lixi_last = []
	t.check(same_when_clear, "R tech 3: the anchor stays put while Asa stands clear of it, wherever she walks (ref %s, spots %s)" % [str(ref), str(spots)])
	t.check(clear_all, "R: the card never sits on Asa (it takes the first clear spot when she stands under the anchor) (%s)" % [str(spots)])
	# review round S verify: a card that cannot clear the HUD (the painted-envelope card is ~half the view) never covers Asa either: when no spot
	# clears the whole HUD it takes the nearest spot clear of her
	var big := Vector2(vs.x * 0.3, vs.y * 0.9)   # tall enough to hit the top bars and the dock wherever it goes
	var big_ok := true
	var big_spots: Array = []
	for tile in [Vector2i(2, 2), Vector2i(4, 4), Vector2i(1, 5), Vector2i(3, 3), Vector2i(5, 2)]:
		rj._lixi_last = []
		await place.call(tile)
		var fr3: Array = main.focus_rects()
		var spb: Vector2 = rj._lixi_pick(big, vs, ((vs - big) * 0.5).floor())
		big_spots.append(spb)
		if not fr3.is_empty() and Rect2(spb, big).intersects(fr3[0] as Rect2):
			big_ok = false
	t.check(big_ok, "S verify: a half-view card never sits on Asa (%s)" % [str(big_spots)])
	# review round S TECH P2 1: the anchor is cached for the Tết session by the product picker (no capture injection)
	rj._lixi_last = []
	var moved_to := Vector2.INF
	for tile in [Vector2i(2, 2), Vector2i(4, 4), Vector2i(1, 5), Vector2i(3, 3)]:
		rj._lixi_last = []
		await place.call(tile)
		var sp2: Vector2 = rj._lixi_pick(sz, vs, want)
		if sp2 != ref:
			moved_to = sp2
			break
	if moved_to != Vector2.INF:
		# Asa out of the way again (hidden: the camera follows her, so no tile is "away" in every suite order): the spot she
		# pushed the card to stays
		ctl.asa.visible = false
		t.check(rj._lixi_pick(sz, vs, want) == moved_to and rj._lixi_pick(sz, vs, want, true) == moved_to, "S TECH P2 1: the session anchor stays where it moved (%s) while it is clear, also on a subject-slide re-pick" % [str(moved_to)])
		var kept: Array = rj._lixi_last.duplicate()
		rj._lixi_last = []
		var fresh: Vector2 = rj._lixi_pick(sz, vs, want)   # the fixed anchor as it is now (the subject / HUD may differ from the first read)
		rj._lixi_last = kept
		rj._lixi_last[2] = "1999-01-01"
		t.check(rj._lixi_pick(sz, vs, want) == fresh, "S TECH P2 1: a new day / session starts from the fixed anchor again")
		ctl.asa.visible = true
	else:
		t.check(true, "S TECH P2 1: (no tile moved the anchor in this room)")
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

# ---------------------------------------------------------------- r18 review fixes: the docked card is HUD for the bubble; the tray close-up goes past the pinch limit
func _round_r_fixes(t, main) -> void:
	var rj = main.room_round_j
	rj.project = {"name": "Viết bài hát", "nameEn": "Write a song", "stage": 2, "stages": 5, "stageName": "Giai điệu", "id": "song"}
	rj.show_project_chip(4.0)
	await t.process_frame
	rj.show_project_chip(4.0)
	if rj.chip_docked and rj.project_chip.visible:
		var cr: Rect2 = rj.project_chip.get_global_rect()
		var hit := false
		hit = main.speech_top() >= cr.end.y
		t.check(hit, "R: Asa's bubble starts under the project card docked in the HUD (top %.0f, card end %.0f)" % [main.speech_top(), cr.end.y])
	else:
		t.check(true, "R: (the project card is not docked in this layout: nothing to keep off)")
	rj._chip_t = 0.0
	rj.project_chip.visible = false
	var cam = main.camera
	var base: float = cam.target_zoom
	cam.close_ups_open = 0
	cam.close_up_in(4.2, Vector2(-1, -1), false, 4.2)
	t.check(cam.target_zoom > cam.max_zoom() + 0.01 and absf(cam.target_zoom - base * 4.2) < 0.01, "R UX P2: a still-life close-up (cap 4.2) goes past the pinch limit (%.2f vs max %.2f)" % [cam.target_zoom, cam.max_zoom()])
	cam.close_up_out()
	var c2 := base
	cam.close_up_in(3.0)
	t.check(cam.target_zoom <= cam.max_zoom() + 0.001, "R: an ordinary close-up (cap 1.4) stays within the pinch limit (%.2f)" % cam.target_zoom)
	cam.close_up_out()
	cam._snap()

# ---------------------------------------------------------------- round S GAME P1: the side project's prop never fades; soles do not count
func _side_prop_never_fades(t, main) -> void:
	var rj = main.room_round_j
	t.check(RoomOcclusion.COVER_MIN >= 0.12 and RoomOcclusion.COVER_KEEP < RoomOcclusion.COVER_MIN and RoomOcclusion.FEET_BAND >= 16.0, "S GAME P1: a piece must cover >= 12%% of her body above the soles to fade (min %.2f, keep %.2f, soles %.0f px)" % [RoomOcclusion.COVER_MIN, RoomOcclusion.COVER_KEEP, RoomOcclusion.FEET_BAND])
	var keep_now = rj._side_now
	var keep_id = rj._side_id
	var keep_spot = rj.side_spot
	rj._side_now = false
	t.check(rj.side_prop_pids().is_empty(), "S GAME P1: no side project, no protected prop")
	rj._side_now = true
	rj._side_id = "herbs"
	rj.side_spot = "p-plant-s"
	var pids: Array = rj.side_prop_pids()
	var plant_pid: String = main.room_round_f._placement_for("plant")
	t.check(pids.has("p-plant-s") and (plant_pid == "" or pids.has(plant_pid)), "S GAME P1: the side spot and the herb plant are protected (%s)" % [str(pids)])
	# a protected placement is never an occluder, wherever Asa stands
	var occ = main.room_occlusion
	var any_protected := false
	for n in occ.occluders():
		if n is FurnitureNode and pids.has(str(n.placement_id)):
			any_protected = true
	t.check(not any_protected, "S GAME P1: occluders() never lists the active side project's prop")
	rj._side_now = keep_now
	rj._side_id = keep_id
	rj.side_spot = keep_spot

# ---------------------------------------------------------------- round S TECH P2 5: the occlusion image cache is an LRU with a byte budget
func _image_cache_budget(t, main) -> void:
	var occ := RoomOcclusion.new()
	occ.setup(main)
	var texs: Array = []
	for i in 12:
		var im := Image.create(1024, 1024, false, Image.FORMAT_RGBA8)   # 4 MiB each
		im.fill(Color(1, 1, 1, 1))
		texs.append(ImageTexture.create_from_image(im))
	for tx in texs:
		occ._image_for(tx)
	t.check(occ.image_cache_bytes() <= RoomOcclusion.IMG_BUDGET_BYTES, "S TECH P2 5: the cpu copies stay within the budget (%d of %d bytes, %d copies)" % [occ.image_cache_bytes(), RoomOcclusion.IMG_BUDGET_BYTES, occ.image_cache_count()])
	t.check(occ.img_evictions >= 6 and occ.image_cache_count() < texs.size(), "S TECH P2 5: the oldest copies were evicted (%d evictions)" % occ.img_evictions)
	var loads := occ.img_loads
	occ._image_for(texs[texs.size() - 1])
	t.check(occ.img_loads == loads, "S TECH P2 5: the newest copy is still cached (no re-read)")
	occ._image_for(texs[0])
	t.check(occ.img_loads == loads + 1, "S TECH P2 5: an evicted copy is re-read on demand")
	occ.clear_images()
	t.check(occ.image_cache_bytes() == 0 and occ.image_cache_count() == 0, "S TECH P2 5: clear_images frees the cache (scene exit)")
	occ.free()

# ---------------------------------------------------------------- round S GAME P2 7: no "Tạm biệt" while the keepsake card / finale is up
func _no_bye_over_card(t, main) -> void:
	var ctl = main.asa_controller()
	var rj = main.room_round_j
	if ctl == null or ctl.speech == null or rj == null:
		return
	var away0 = ctl.away
	ctl.away = false
	ctl.speech.clear()
	var keep: float = rj._finale_t
	rj._finale_t = 5.0
	var said := 0
	for i in 40:
		main._on_guest_left("cat")
		if ctl.speech.is_showing():
			said += 1
			ctl.speech.clear()
	t.check(said == 0, "S GAME P2 7: no goodbye line while the finale / keepsake card is up (%d of 40)" % said)
	rj._finale_t = 0.0
	var later := 0
	for i in 60:
		main._on_guest_left("cat")
		if ctl.speech.is_showing():
			later += 1
			ctl.speech.clear()
	t.check(later > 0 or main.work_wins("bye"), "S GAME P2 7: ...and the goodbye is back once it is gone (%d of 60)" % later)
	rj._finale_t = keep
	ctl.away = away0
