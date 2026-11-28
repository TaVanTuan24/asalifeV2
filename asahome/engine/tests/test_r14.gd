## Round N (game 7.7): live work keeps Asa's pose, the bird's round-2 count, the project finish
## moment, story memories / seasons, Asa visible at work, forced sessions after a guest, weekly players.
## Pixel / capture checks for the visual claims live in capture_r14.gd (R14_PIXEL lines).
extends RefCounted

var r10 = load("res://tests/test_r10.gd").new()
var r11 = load("res://tests/test_r11.gd").new()
var tr

func _boot(t):
	t.tour_done()
	var main = await r10._boot(t)
	tr = r10.tr
	return main

func run(t) -> void:
	var main = await _boot(t)
	await _work_keeps_pose(t, main)
	await _bird_round2_count(t, main)
	await _finale_away(t, main)
	await _finale_live(t, main)
	await _side_after(t, main)
	await _watch_cue_pill(t, main)
	await _forced_with_guest(t, main)
	await _decor_fades_over_asa(t, main)
	_album_moment_thumbs(t, main)
	await _stickers_shown(t, main)
	await _ux_bubble_off_reserved(t, main)
	await _ux_dialog_over_card(t, main)
	await _ux_no_flat_guest(t, main)
	await _ux_gauge_off_door(t, main)
	await _ux_text_matches_state(t, main)
	await _ux_card_type(t, main)
	for i in 3:
		await t.process_frame

func _life_with(main, extra: Dictionary) -> void:
	r10._life_with(main, extra)

func _clear_guest(main) -> void:
	var g = main.room_guests
	if g != null and str(g.kind) != "":
		g.kind = ""

# ---------------------------------------------------------------- P1 1: a session on the seat Asa is on
func _work_keeps_pose(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	_clear_guest(main)
	ctl.away = false
	var chair: String = ctl._first_work_desk_chair()
	if chair == "":
		t.check(false, "N P1 1: the starter room has a work desk chair")
		return
	var p: Dictionary = r11._proj(3, [])
	p["id"] = "song"
	p["prop"] = "table"
	p["pose"] = "sit"
	p["hours"] = [10]
	_life_with(main, {"project": p})
	await t.process_frame
	ctl.clock_hour = 10
	ctl.schedule_slot = "WORK"
	rj.worked_slots = {}
	rj._work_pid = ""
	rj._work_status_t = 0.0
	# Asa in her WORK block: on the work chair, posed
	ctl.asa.interact(chair)
	ctl.asa._jump_to_goal()
	for i in 4:
		await t.process_frame
	var posed: bool = ctl.asa.mode == AsaCharacter.Mode.POSE and ctl.asa.interaction_placement() == chair
	t.check(posed, "N P1 1: setup: Asa is posed on the work chair at 10:00 (%s, %s)" % [ctl.asa.mode, ctl.asa.interaction_placement()])
	var k0: int = rj.kept_pose
	var started: bool = rj.maybe_work()
	t.check(started and rj._work_pid == chair, "N P1 1: the 10:00 slot starts a live session at the chair she sits on (%s)" % rj._work_pid)
	await t.process_frame
	t.check(rj.kept_pose == k0 + 1, "N P1 1: ...without an INTERACT (it would toggle her off the chair)")
	t.check(ctl.asa.mode == AsaCharacter.Mode.POSE and ctl.asa.interaction_placement() == chair, "N P1 1: ...and she keeps her pose (%s)" % ctl.asa.mode)
	# the line stays as long as she works there, past the 180 s cap
	for i in 40:
		rj._process(6.0)
	t.check(rj.working_now() and ctl.asa.interaction_placement() == chair, "N P1 1: the project line holds for the whole session (240 s on the chair) (%s %s %s %s)" % [rj.working_now(), ctl.asa.interaction_placement(), ctl.asa.mode, rj._work_pid])
	main._refresh_status()
	t.check(main.room_hud.status_base == rj.project_status() and rj.project_status() != "", "N P1 1: the strip shows the project line at the end of the 240 s ('%s')" % main.room_hud.status_base)
	ctl.asa.stop()
	for i in 3:
		rj._process(0.1)
		await t.process_frame
	t.check(not rj.working_now(), "N P1 1: ...and ends when the interaction really ends")
	ctl.schedule_slot = ""

# ---------------------------------------------------------------- P1 2: the bird's round-2 card says 4
func _bird_round2_count(t, main) -> void:
	for en in [false, true]:
		for k in ["bird", "hamster"]:
			for r in [1, 2, 3]:
				var p := GuestPlay.make(k, 77, en, 0, r)
				main.add_child(p)
				var title: Label = p.find_child("Title", true, false)
				var want := "%d" % p.need_taps()
				t.check(title != null and title.text.contains(want) and not (r == 2 and title.text.contains("3")),
					"N P1 2: %s round %d (%s) title counts need_taps()=%s ('%s')" % [k, r, "en" if en else "vi", want, title.text.replace("\n", " ") if title else ""])
				if r == 2:
					var tw: Label = p.find_child("Twist", true, false)
					t.check(p.need_taps() == 4 and tw != null and tw.text == ("Round 2: one more beat" if en else "Vòng 2: thêm một nhịp"),
						"N P1 2: %s round 2 twist names the extra note ('%s'), not a 'double beat'" % [k, tw.text if tw else ""])
				p.queue_free()
	var cat := GuestPlay.make("cat", 77, false, 0, 2)
	t.check(cat.twist_text() == "Vòng 2: hai nhịp liền" and cat.need_taps() == 2, "N P1 2: the timing modes keep their real double beat (2 taps)")
	cat.free()
	await t.process_frame

# ---------------------------------------------------------------- P1 3: the finish moment
func _done_proj(id := "song", pending := true) -> Dictionary:
	var p: Dictionary = r11._proj(5, [])
	p["id"] = id
	p["prop"] = "table" if id == "song" else "sofa"
	p["stage"] = 5
	p["done"] = true
	p["month"] = "2027-03"
	p["finalePending"] = pending
	p["keepsakeName"] = "Bản nhạc Asa tự viết"
	p["finish"] = {"act": "sing", "emote": "note", "line": "Bạn nghe nè, Asa hát trọn bài lần đầu tiên!", "lineEn": "Listen!"}
	p["side"] = {"id": "sketch", "prop": "table", "pose": "sit", "emote": "sparkle", "status": "Asa đang vẽ phác thảo", "statusEn": "Asa is sketching",
		"line": "Asa vẽ lại góc phòng mình.", "lineEn": "Asa sketches.", "hours": [10, 15, 20]}
	return p

func _tick(rj, secs: float) -> void:
	var n := int(secs / 0.25)
	for i in n:
		rj._process(0.25)

func _finale_away(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	_clear_guest(main)
	ctl.asa.stop()
	rj.finale_months = []
	var n0: int = rj.finale_plays
	var sent0: int = r10._sent_local("project").size()
	_life_with(main, {"project": _done_proj()})
	await t.process_frame
	t.check(rj._finale_pending, "N P1 3: a finish credited while away is staged on the next open (pending)")
	_tick(rj, 4.0)
	await t.process_frame
	t.check(rj.finale_plays == n0 + 1, "N P1 3: ...the moment plays a moment after the open")
	t.check(rj.project_prop != null and rj.project_prop.finished and rj.project_prop.act == "sing", "N P1 3: the finished prop appears in the room (act sing)")
	t.check(ctl.speech.is_showing() and ctl.speech.said.contains("hát trọn bài"), "N P1 3: Asa performs it: she sings it through (%s)" % ctl.speech.said)
	t.check(rj.gift_up() and (rj.gift_card.get_node("Box/Name") as Label).text == "Bản nhạc Asa tự viết", "N P1 3: the keepsake is handed over (gift card)")
	t.check(rj.finale_photo.contains("project_song_2027-03"), "N P1 3: an album photo is taken (%s)" % rj.finale_photo)
	var sl: Array = r10._sent_local("project")
	t.check(sl.size() == sent0 + 1 and str(sl[-1]["key"]) == "finale" and str(sl[-1]["value"]) == "2027-03", "N P1 3: Kotlin hears LOCAL_SET project finale 2027-03 once")
	rj.finale_ok()   # round O P1 1: the moment ends on "Cảm ơn Asa" (at least 7 s)
	_tick(rj, 8.0)
	t.check(not rj.gift_up(), "N P1 3: the gift card closes after 'Cảm ơn Asa'")
	# the same pending life again (a resync before Kotlin answered): not replayed
	_life_with(main, {"project": _done_proj()})
	_tick(rj, 25.0)
	t.check(rj.finale_plays == n0 + 1, "N P1 3: ...played once per month")
	# a later open (moment seen): the prop stays finished
	_life_with(main, {"project": _done_proj("song", false)})
	t.check(rj.project_prop.finished, "N P1 3: the finished project stays on show")

func _finale_live(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	rj.finale_months = []
	var p: Dictionary = _done_proj()
	p["done"] = false
	p["stage"] = 4
	p["finalePending"] = false
	p.erase("finish")
	p["month"] = "2027-04"
	_life_with(main, {"project": p})
	await t.process_frame
	var n0: int = rj.finale_plays
	r10._result(main, {"accepted": true, "kind": "project_work", "project": "done", "line": "Xong!"})
	_tick(rj, 2.0)
	t.check(rj.finale_plays == n0 + 1 and rj.project_prop.finished, "N P1 3: a live finish plays the moment at once (no Kotlin finish data needed)")
	rj.finale_ok()
	_tick(rj, 8.0)

func _side_after(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	_clear_guest(main)
	rj.finale_months = ["2027-03"]
	_life_with(main, {"project": _done_proj("song", false)})
	await t.process_frame
	rj._finale_pending = false
	rj._finale_t = 0.0
	rj.worked_slots = {}
	ctl.clock_hour = 15
	var s0: int = rj.side_sessions
	t.check(rj.maybe_work(), "N P1 3: after the finish, a work hour gives Asa her side project")
	main._refresh_status()
	t.check(rj.side_sessions == s0 + 1 and main.room_hud.status_base == "Vẽ phác thảo", "N P1 3: ...with its own status line ('%s')" % main.room_hud.status_base)
	ctl.asa.stop()
	rj._work_pid = ""
	rj._work_status_t = 0.0
	rj._process(0.1)

# ---------------------------------------------------------------- P3 9: the watch cue reads
func _watch_cue_pill(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	main.home_life.life["treats"] = r10._treats6()
	g.set_process(false)
	r10._stay(main, "cat")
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
	rf._stay_key = "r14|cue"
	rf._guest_done = {}
	rf._tick_guest_bar()
	rf.give_clue("cat")
	var lo := 1.0
	for i in 30:
		rf._tick_clue2(0.1)
		if rf.watch_cue_up():
			lo = minf(lo, rf.watch_cue.modulate.a)
		await t.process_frame
	t.check(rf.watch_cue_up() and lo >= 0.7, "N P3 9: the watch cue stays at alpha >= 0.7 (lowest %.2f)" % lo)
	var sb = rf.watch_cue.get_theme_stylebox("normal") if rf.watch_cue != null else null
	t.check(sb is StyleBoxFlat and (sb as StyleBoxFlat).bg_color.a >= 0.9, "N P3 9: ...on a backing pill")
	rf.give_treat("millet")
	_clear_guest(main)
	g.set_process(true)

# ---------------------------------------------------------------- P2 7: a guest at the open does not cancel the session
func _forced_with_guest(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	var g = main.room_guests
	rj.finale_months = []
	rj._finale_pending = false
	g.set_process(false)
	r10._stay(main, "cat")
	var p: Dictionary = r11._proj(3, [])
	p["awaySlots"] = 2
	p["awayLine"] = "Lúc bạn vắng, Asa đã đan thêm 2 đoạn khăn len."
	rj._forced_day = ""
	rj.away_shown = ""
	ctl.clock_hour = 18
	var f0: int = rj.forced_sessions
	_life_with(main, {"project": p})
	await t.process_frame
	t.check(rj._forced_pending and str(g.kind) == "cat", "N P2 7: setup: a forced session is pending with the cat here")
	var at := -1.0
	var el := 0.0
	while el < 40.0:
		rj._process(0.25)
		el += 0.25
		if rj.forced_sessions > f0:
			at = el
			break
	t.check(at > 0.0 and at <= 30.0 and str(g.kind) == "cat", "N P2 7: ...it still runs within 30 s, alongside the guest (at %.1f s)" % at)
	t.check(rj.working_now(), "N P2 7: ...with the project line")
	ctl.asa.stop()
	rj._work_pid = ""
	rj._work_status_t = 0.0
	_clear_guest(main)
	g.set_process(true)

# ---------------------------------------------------------------- P2 6: tall decor in front of Asa fades
class FakeDecor extends Node2D:
	var r := Rect2()
	func _ready() -> void:
		add_to_group("asa_occluder")
	func occluder_rect() -> Rect2:
		return r

func _decor_fades_over_asa(t, main) -> void:
	var ctl = main.asa_controller()
	var occ: RoomOcclusion = main.room_occlusion
	var asa: AsaCharacter = ctl.asa
	var d := FakeDecor.new()
	asa.get_parent().add_child(d)
	d.global_position = asa.global_position + Vector2(0, 20)
	d.r = RoomOcclusion.asa_body_rect(asa).grow(-6)
	t.check(occ.occluders().has(d), "N P2 6: a tall decor piece (the mai vase) in front of Asa is faded while it covers her")
	d.global_position = asa.global_position + Vector2(0, -20)
	t.check(not occ.occluders().has(d), "N P2 6: ...not when it stands behind her")
	d.global_position = asa.global_position + Vector2(0, 20)
	for i in 30:
		occ._process(0.05)
	t.check(d.modulate.a <= RoomOcclusion.FADE_ALPHA + 0.05 and occ.silhouette != null and occ.silhouette.visible, "N P2 6: ...eased down (alpha %.2f) with Asa's silhouette on top" % d.modulate.a)
	d.queue_free()
	await t.process_frame
	for i in 3:
		occ._process(0.1)
	# the real vase answers occluder_rect()
	var v := RoomTetArt.VaseNode.new()
	t.check(v.has_method("occluder_rect"), "N P2 6: the Tết mai vase reports its box to RoomOcclusion")
	v.free()

# ---------------------------------------------------------------- P3 11: album moment tiles show a picture
func _album_moment_thumbs(t, main) -> void:
	var comp = main.room_companion
	for k in ["cat", "rabbit", "bird", "puppy"]:
		var id := "moment_%s_0" % k
		var tile: Control = comp._album_tile({"id": id, "got": true, "date": "2027-03-04", "title": "x", "line": "y"}, {})
		var ph = tile.find_child("Photo", true, false)
		t.check(not comp.has_photo(id) and ph is TextureRect and (ph as TextureRect).texture != null and tile.find_child("SoftIcon", true, false) == null,
			"N P3 11: an earned %s moment with no photo yet shows a real thumbnail (not a heart)" % k)
		tile.free()

# ---------------------------------------------------------------- P3 12: species stickers on display
func _stickers_shown(t, main) -> void:
	var comp = main.room_companion
	var l: Dictionary = main.home_life.life.duplicate(true)
	var ks: Array = l.get("keepsakes", []) if l.get("keepsakes") is Array else []
	ks = ks.filter(func(k): return not str(k.get("id", "")).begins_with("sticker_"))
	ks.append({"id": "sticker_cat", "name": "Nhãn dán bé mèo", "nameEn": "Cat sticker", "date": "2027-03-04"})
	ks.append({"id": "sticker_rabbit", "name": "Nhãn dán bé thỏ", "nameEn": "Rabbit sticker"})
	l["keepsakes"] = ks
	main.home_life.apply(l)
	await t.process_frame
	t.check(comp.sticker_owned("cat") and not comp.sticker_owned("rabbit"), "N P3 12: stickers owned from the keepsakes (cat yes, rabbit not yet)")
	t.check(comp._sticker_tex("sticker_cat") != null, "N P3 12: a sticker draws its guest's sprite")
	main.room_hud.btn_diary.pressed.emit()
	await t.process_frame
	comp.switch_tab("album")
	await t.process_frame
	var cat: Node = comp.body.find_child("Species_cat", true, false)
	var st = cat.find_child("Sticker", true, false) if cat != null else null
	t.check(st is Button, "N P3 12: the album's cat card shows the cat sticker beside its name")
	var rb: Node = comp.body.find_child("Species_rabbit", true, false)
	# round O tech P2 2: the rabbit's card must exist (no pass on a missing card)
	t.check(rb != null, "N P3 12: the album has the rabbit's card")
	t.check(rb != null and rb.find_child("Sticker", true, false) == null, "N P3 12: ...and no sticker for a species that has none")
	comp.close()

# ---------------------------------------------------------------- UX P1 1: the bubble never sits on a reserved zone
func _ux_bubble_off_reserved(t, main) -> void:
	var ctl = main.asa_controller()
	var sp = ctl.speech
	var keep: Callable = sp.avoid
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var head: Vector2 = ctl.asa.get_global_transform_with_canvas() * ctl.asa.head_point()
	# every side of Asa is taken (a bar-sized zone on each), one corner of the view is free
	# (sized to the view: the real-renderer run has another window size than the headless one)
	var k: float = vs.x / 1600.0
	var zones: Array = [Rect2(head + Vector2(-400, -300) * k, Vector2(800, 290) * k), Rect2(head + Vector2(30, -200) * k, Vector2(700, 400) * k),
		Rect2(head + Vector2(-730, -200) * k, Vector2(700, 400) * k), Rect2(head + Vector2(-400, 40) * k, Vector2(800, 300) * k)]
	sp.avoid = func() -> Array: return zones
	sp.say("Lúc bạn vắng, Asa đã viết thêm 3 đoạn cho bài hát.", ctl.asa)
	await t.process_frame
	await t.process_frame
	var br: Rect2 = sp.bubble_rect()
	var hit := zones.filter(func(z): return (z as Rect2).intersects(br))
	t.check(sp.is_showing() and hit.is_empty() and Rect2(Vector2.ZERO, vs).encloses(br), "N UX P1 1: with every side taken, the bubble finds a free spot (%s, %d zones hit; view %s, zones %s)" % [br, hit.size(), vs, zones])
	sp.avoid = keep
	sp.clear()

# ---------------------------------------------------------------- UX P1 2: a dialog hides the project card
func _ux_dialog_over_card(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var rf = main.room_round_f
	var ctl = main.asa_controller()
	_life_with(main, {"project": r11._proj(3, [])})
	await t.process_frame
	ctl.speech.clear()
	rj.show_project_chip(6.0)
	rj._process(0.016)
	t.check(rj.project_chip.visible, "N UX P1 2: setup: the project card is up")
	rf.offered = []
	# round O tech P2 2: the real offer path (no forced name_prompt.visible): Asa is home, nothing modal
	ctl.away = false
	t.check(not main.modal_up(), "N UX P1 2: setup: nothing modal before the offer")
	var ok: bool = rf.offer_name("rabbit")
	t.check(ok and rf.name_prompt_up(), "N UX P1 2: offer_name opens the name dialog (%s)" % ok)
	rj._process(0.016)
	var layer_ok: bool = rf.name_prompt.get_parent() is CanvasLayer and (rf.name_prompt.get_parent() as CanvasLayer).layer > rj.layer
	t.check(rf.name_prompt_up() and not rj.project_chip.visible, "N UX P1 2: while the Đặt tên dialog is open the project card hides")
	t.check(layer_ok, "N UX P1 2: ...and the dialog is on the top layer (%d > %d)" % [(rf.name_prompt.get_parent() as CanvasLayer).layer if rf.name_prompt.get_parent() is CanvasLayer else -1, rj.layer])
	rf.name_prompt.visible = false
	rj._process(0.016)
	t.check(rj.project_chip.visible, "N UX P1 2: ...and comes back when it closes")
	rj._chip_t = 0.0
	rj._process(0.016)
	ctl.speech.clear()

# ---------------------------------------------------------------- UX P1 3: no flat placeholder guest
func _ux_no_flat_guest(t, main) -> void:
	var g = main.room_guests
	if g.gs == null:
		t.check(false, "N UX P1 3: guest sheets present")
		return
	var was_lazy: bool = g.gs.lazy
	g.gs.lazy = true
	g.phase = "idle"
	g.kind = ""
	g.gs.release("puppy")
	var cap: int = g.gs.cap_bytes
	g.gs.cap_bytes = 1   # any other resident species defers the puppy (the r13 1.65 cause)
	var h0: int = g.holds
	g.arrive("puppy")
	var deferred: bool = g.gs.deferred.has("puppy") or not g.gs.has_kind("puppy")
	var code_seen := false
	var drew_sheet := false
	for i in 400:
		g.queue_redraw()
		await t.process_frame
		if g.last_draw == "code" and g.phase != "idle":
			code_seen = true
		if g.last_draw == "sheet":
			drew_sheet = true
		if g.phase == "stay" and drew_sheet:
			break
	t.check(deferred and g.holds > h0, "N UX P1 3: a deferred puppy holds its arrival (holds %d)" % g.holds)
	t.check(not code_seen and drew_sheet, "N UX P1 3: ...never draws the flat code body, the sheet lands (code %s sheet %s, %s)" % [code_seen, drew_sheet, g.last_draw])
	g.gs.cap_bytes = cap
	g.gs.lazy = was_lazy
	g.phase = "idle"
	g.kind = ""
	g.visible = false

# ---------------------------------------------------------------- UX P1 4: the gauge never covers the door
func _ux_gauge_off_door(t, main) -> void:
	var g = main.room_guests
	var rf = main.room_round_f
	var doors: Array = main.room.door_screen_rects()
	t.check(not doors.is_empty(), "N UX P1 4: setup: the door is on screen")
	var bad := []
	var tried := 0
	for d in main.room.door_tiles():
		for off in [Vector2i(1, 1), Vector2i(1, 0), Vector2i(2, 1), Vector2i(1, 2), Vector2i(0, 1), Vector2i(2, 0)]:
			var tl: Vector2i = d + off
			if tl.x < 0 or tl.y < 0 or tl.x >= main.room.size.x or tl.y >= main.room.size.y:
				continue
			r10._stay(main, "puppy")
			g.pos = Iso.tile_top(tl) + Vector2(0, Iso.TILE_H * 0.5)
			g._to = g.pos
			rf._play_stay = ""
			rf._guest_done.erase("play")
			await t.process_frame
			if not rf.play_with_guest():
				continue
			await t.process_frame
			rf.place_play()
			tried += 1
			var pr: Rect2 = rf.play.get_global_rect()
			for dr in doors:
				if (dr as Rect2).intersects(pr):
					bad.append([tl, pr, dr])
			rf.play._finish()
			await t.process_frame
	t.check(tried > 0 and bad.is_empty(), "N UX P1 4: the play gauge never covers the door, a guest by the door included (%d tried, %s)" % [tried, bad])
	g.phase = "idle"
	g.kind = ""
	g.visible = false

# ---------------------------------------------------------------- UX P1 5: text matches the state
func _ux_text_matches_state(t, main) -> void:
	var g = main.room_guests
	var rf = main.room_round_f
	var r2 = main.room_r2
	var ctl = main.asa_controller()
	t.check(RoomGuests.named_kinds("Bé mèo cuộn tròn trên đùi Asa.") == ["cat"] and RoomGuests.named_kinds("Suỵt, mình ngắm bạn chim một lát nha.") == ["bird"] and RoomGuests.named_kinds("Asa chăm sóc cây.").is_empty(), "N UX P1 5: lines are matched to the guest they name (chăm sóc is not a squirrel)")
	# a puppy visit: a kitty line (Kotlin's result) is not said
	r10._stay(main, "puppy")
	await t.process_frame
	ctl.speech.clear()
	var n0: int = main.stale_guest_lines.size()
	rf._on_guest_result({"kind": "guest_sit", "line": "Bé mèo cuộn tròn trên đùi Asa nghe kể từ đầu tới cuối."})
	t.check(not ctl.speech.is_showing() and main.stale_guest_lines.size() == n0 + 1, "N UX P1 5: during a puppy visit the kitty line is not said (%s)" % ctl.speech.said)
	rf._on_guest_result({"kind": "guest_sit", "line": "Cún con nằm dưới chân, đuôi đập nhẹ xuống sàn."})
	t.check(ctl.speech.is_showing(), "N UX P1 5: ...the puppy's own line is")
	ctl.speech.clear()
	main.room_round_j._say("Bé mèo cuộn tròn ngủ trên thảm, đuôi quấn quanh chân.")
	t.check(not ctl.speech.is_showing(), "N UX P1 5: ...nor a kitty result line through round J")
	# only the cat in the room: the bird moment is dropped
	r10._stay(main, "cat")
	await t.process_frame
	ctl.speech.clear()
	var keep_vis = main.room_visitor.visible if main.room_visitor != null else false
	if main.room_visitor != null:
		main.room_visitor.visible = false
	var d0: int = r2.moments_dropped
	r2.queue_guest_moment("bird", 0.0)
	r2._tick_moment(0.1)
	t.check(r2.moments_dropped == d0 + 1 and not ctl.speech.is_showing(), "N UX P1 5: with only the cat on screen there is no 'ngắm bạn chim' (bird on screen %s)" % main.bird_on_screen())
	if main.room_visitor != null:
		main.room_visitor.visible = keep_vis
	# the status: "Asa đang đi" only while she moves
	var a = ctl.asa
	a.mode = AsaCharacter.Mode.WALK
	main._refresh_status()
	main._refresh_status()
	t.check(main.room_hud.status_label.text.find("đang đi") < 0 and main.room_hud.status_label.text.find("walking") < 0, "N UX P1 5: a walk that stands still does not say 'Asa đang đi' (%s)" % main.room_hud.status_label.text)
	a.mode = AsaCharacter.Mode.IDLE
	main._refresh_status()
	g.phase = "idle"
	g.kind = ""
	g.visible = false
	ctl.speech.clear()

# ---------------------------------------------------------------- UX P2 6: one card type token
func _min_fs(n: Node) -> int:
	var m := 999
	for c in n.find_children("*", "Control", true, false):
		if (c is Label or c is Button) and str(c.get("text")) != "":
			m = mini(m, (c as Control).get_theme_font_size("font_size"))
	return m

func _ux_card_type(t, main) -> void:
	var rf = main.room_round_f
	var rj: RoomRoundJ = main.room_round_j
	var chip := ScreenLayout.type(RoomHud.TYPE_CHIP)
	var floor_px := int(ceil(chip * 0.9))
	_life_with(main, {"project": r11._proj(3, [])})
	await t.process_frame
	rj.show_project_chip(3.0)
	var got := {"project": _min_fs(rj.project_chip)}
	r10._stay(main, "cat")
	await t.process_frame
	rf._play_stay = ""
	rf._guest_done.erase("play")
	if rf.play_with_guest():
		await t.process_frame
		got["play"] = _min_fs(rf.play)
		rf.play._finish()
	rf._guest_done["sit"] = true
	rf._tick_guest_bar()
	await t.process_frame
	if rf.guest_bar != null:
		got["guest_bar"] = _min_fs(rf.guest_bar)
	var r2 = main.room_r2
	if true:
		r2.begin_micro("tea")
		await t.process_frame
		got["tea"] = _min_fs(r2.micro)
		if true:
			r2.cancel_micro()
	var bad := []
	for k in got:
		if int(got[k]) < floor_px:
			bad.append([k, got[k]])
	t.check(got.size() >= 3 and bad.is_empty(), "N UX P2 6: project / play / tea / guest bar text >= 0.9x the chip type (%d px): %s, short %s" % [floor_px, got, bad])
	# round O tech P2 2: build the watch cue for real (a staying guest, the bar up, the second clue
	# pending) and assert it exists before checking its pill
	var g14 = main.room_guests
	g14.kind = "cat"
	g14.phase = "stay"
	rf._guest_done = {}
	var bar_was: bool = rf.guest_bar != null and rf.guest_bar.visible
	if rf.guest_bar != null:
		rf.guest_bar.visible = true
	rf.clue2_wait = 5.0
	rf._sync_watch_cue()
	var wc = rf.watch_cue
	t.check(wc != null and is_instance_valid(wc), "N UX P2 6: the watch label exists while the second clue waits")
	t.check(wc != null and wc.get_theme_stylebox("normal") is StyleBoxFlat and wc.has_theme_stylebox_override("normal"), "N UX P2 6: the watch label sits on a pill")
	rf.clue2_wait = -1.0
	rf._sync_watch_cue()
	if rf.guest_bar != null:
		rf.guest_bar.visible = bar_was
	rj._chip_t = 0.0
	main.room_guests.phase = "idle"
	main.room_guests.kind = ""
