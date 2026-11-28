## Round O (game 7.8 / UX 7.4): the finish as a moment (Asa stands, faces the camera and acts for the
## whole moment, a distinct finished prop, the photo as the pose starts, the finish line on the
## strip, toasts held and true to the guest state, "Cảm ơn Asa" ends it after >= 7 s), evening
## players' live work / side project, and the UX additions. Pixel checks live in capture_r15.gd.
extends RefCounted

var r14 = load("res://tests/test_r14.gd").new()
var r10
var tr

func run(t) -> void:
	var main = await r14._boot(t)
	r10 = r14.r10
	tr = r14.tr
	await _finale_moment(t, main)
	await _toasts_true_to_guest(t, main)
	await _side_on_open(t, main)
	await _side_elsewhere(t, main)
	await _prop_and_visit(t, main)
	await _seasonal_finale(t, main)
	await _one_bird(t, main)
	await _cards_fade(t, main)
	await _nine_used_stamp(t, main)
	_sync_collects_pending(t)
	var parsed = JSON.parse_string("{\"hours\":[10,15,19]}")
	t.check(RoomRoundJ.hour_in(parsed["hours"], 19) and not RoomRoundJ.hour_in(parsed["hours"], 20) and RoomRoundJ.hour_in([10, 15], 15), "round O: a project hour from JSON (a float) matches the clock hour")
	await _chip_docks(t, main)
	await _name_prompt_clear(t, main)

func _tick(rj, secs: float) -> void:
	r14._tick(rj, secs)

# ---------------------------------------------------------------- P1 1: the finish is a moment
func _finale_moment(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	ctl.asa.stop()
	ctl.away = false
	# she is at work on the desk chair when the finish lands
	var chair: String = ctl._first_work_desk_chair()
	if chair != "":
		ctl.asa.interact(chair)
		for i in 400:
			if ctl.asa.mode == AsaCharacter.Mode.POSE:
				break
			ctl.asa.tick(0.05)
	var was_posed: bool = ctl.asa.mode == AsaCharacter.Mode.POSE
	rj.finale_months = []
	r14._life_with(main, {"project": r14._done_proj()})
	await t.process_frame
	_tick(rj, 4.0)
	t.check(rj.finale_up() and rj.finale_act == "sing", "O P1 1: the finish moment plays (act %s)" % rj.finale_act)
	t.check(ctl.asa.act_kind == "sing" and ctl.asa.mode == AsaCharacter.Mode.IDLE, "O P1 1: Asa stands for it (act %s, mode %d; was on the chair: %s)" % [ctl.asa.act_kind, ctl.asa.mode, was_posed])
	t.check(ctl.asa.facing == "S", "O P1 1: ...turned to the camera (facing %s)" % ctl.asa.facing)
	t.check(ctl.asa.sheet_state() == "delight" and not ctl.asa.current_clip().is_empty(), "O P1 1: ...in the sing pose (strip %s)" % ctl.asa.sheet_state())
	# the pose holds: frames stay inside the in-pose range for the whole moment
	var in_pose := true
	for i in 60:
		ctl.asa.tick(0.1)
		var fi: int = ctl.asa.frame_index()
		in_pose = in_pose and fi >= 2 and fi <= 5 and ctl.asa.act_kind == "sing"
	t.check(in_pose, "O P1 1: the act loops its in-pose frames for 6 s (no return to idle)")
	ctl.tick(0.05)
	t.check(ctl.emote != null and str(ctl.emote.get("ambient")) == "note", "O P1 1: a looping note emote while she sings (%s)" % (str(ctl.emote.get("ambient")) if ctl.emote else "-"))
	main._refresh_status()
	t.check(main.room_hud.status_base == "Bài hát hoàn thành 5/5" or main.room_hud.status_base.contains("5/5"), "O P1 1: the strip shows the finish line ('%s')" % main.room_hud.status_base)
	t.check(rj.FINALE_PHOTO_S <= 0.2, "O P1 1: the photo is taken as the pose starts (%.2f s)" % rj.FINALE_PHOTO_S)
	rj._process(0.05)
	t.check(not (rj.project_chip != null and is_instance_valid(rj.project_chip) and rj.project_chip.visible), "O UX P2: one card at the finale (the project card stays hidden)")
	# no tap: the moment holds past 7 s
	_tick(rj, 10.0)
	t.check(rj.finale_up() and rj.gift_up(), "O P1 1: untouched, the moment holds past 7 s (until 'Cảm ơn Asa')")
	# a toast that arrives now waits
	main.room_hud.toast("Có gì đó mới", 2.0)
	t.check(not main.room_hud.toast_label.visible and main.room_hud.pending_toasts().has("Có gì đó mới"), "O P1 1: toasts wait while the moment is up")
	var ok: Button = rj.gift_card.get_node("Box/Ok")
	var sb = ok.get_theme_stylebox("normal")
	t.check(ok.get_theme_font_size("font_size") >= ScreenLayout.type(RoomHud.TYPE_CHIP) and sb is StyleBoxFlat and (sb as StyleBoxFlat).bg_color.s > 0.2, "O P1 1: 'Cảm ơn Asa' is an accent pill (font %d, bg %s)" % [ok.get_theme_font_size("font_size"), str((sb as StyleBoxFlat).bg_color) if sb is StyleBoxFlat else "-"])
	ok.pressed.emit()
	_tick(rj, 0.5)
	t.check(not rj.finale_up() and ctl.asa.act_kind == "", "O P1 1: 'Cảm ơn Asa' ends the moment and Asa's act")
	# a tap before 7 s still keeps it 7 s
	rj.finale_months = []
	r14._life_with(main, {"project": r14._done_proj("song", true)})
	rj.project["month"] = "2027-05"
	rj._finale_pending = true
	rj._work_t = 0.0
	_tick(rj, 0.5)
	if rj.finale_up():
		rj.finale_ok()
		_tick(rj, 3.0)
		t.check(rj.finale_up(), "O P1 1: a tap at 1 s still holds the moment to 7 s")
		_tick(rj, 5.0)
		t.check(not rj.finale_up(), "O P1 1: ...and it ends after 7 s")
	else:
		t.check(false, "O P1 1: the second finale did not start")
	_tick(rj, 1.0)
	main.room_hud._tick_toast(0.5)
	# the finished prop is its own drawing (not stage 5 + glow)
	var pp: ProjectProp = rj.project_prop
	t.check(pp != null and pp.finished and pp.has_method("_song_done"), "O P1 1: the finished prop has its own drawing")

# ---------------------------------------------------------------- P1 1: toasts match the guest
func _toasts_true_to_guest(t, main) -> void:
	var hud = main.room_hud
	var g = main.room_guests
	var s0: int = hud.toasts_stale
	# queued while a card is up, then the guest leaves: never shown
	hud.toast("")
	g.kind = "puppy"
	g.phase = "stay"
	var ctl = main.asa_controller()
	ctl.speech.say("Một câu dài để toast phải đợi")
	main._on_guest_arrived("puppy", false)
	var queued: bool = hud.pending_toasts().has(hud.text_of("guest_photo")) or hud.toast_label.text == hud.text_of("guest_photo")
	g.kind = ""
	g.phase = "idle"
	ctl.speech.clear()
	for i in 12:
		hud._tick_toast(0.3)
	t.check(queued and not (hud.toast_label.visible and hud.toast_label.text == hud.text_of("guest_photo")) and not hud.pending_toasts().has(hud.text_of("guest_photo")),
		"O P1 1: the guest toast is dropped once the guest has gone (stale %d)" % (hud.toasts_stale - s0))
	t.check(hud.toasts_stale > s0, "O P1 1: ...counted as stale")

# ---------------------------------------------------------------- P1 2: the open plays the side project
func _side_on_open(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	ctl.asa.stop()
	ctl.away = false
	rj.finale_months = ["2027-03"]
	rj._forced_day = ""
	rj._finale_t = 0.0
	rj.worked_slots = {}
	ctl.clock_hour = 18   # not a slot hour: only the open-time session can show it
	var s0: int = rj.side_sessions
	var p: Dictionary = r14._done_proj("song", false)
	_life_with_p(main, p)
	await t.process_frame
	t.check(rj._forced_pending, "O P1 2: a done project's open stages a side-project session")
	_tick(rj, 6.0)
	t.check(rj.side_sessions == s0 + 1, "O P1 2: ...and it plays a moment after the open (%d)" % (rj.side_sessions - s0))
	main._refresh_status()
	t.check(main.room_hud.status_base == "Vẽ phác thảo", "O P1 2: ...with the side project's line ('%s')" % main.room_hud.status_base)
	ctl.asa.stop()
	rj._work_pid = ""
	rj._work_status_t = 0.0
	rj._process(0.1)

func _life_with_p(main, p: Dictionary) -> void:
	r14._life_with(main, {"project": p})

# ---------------------------------------------------------------- P2 5: the side project elsewhere
func _side_elsewhere(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	ctl.asa.stop()
	ctl.away = false
	rj.finale_months = ["2027-03"]
	rj._forced_day = ""
	rj._forced_pending = false
	var p: Dictionary = r14._done_proj("song", false)
	p["side"] = {"id": "herbs", "prop": "plant", "pose": "water", "emote": "sparkle", "status": "Asa đang trồng rau thơm", "statusEn": "Asa is planting herbs",
		"line": "Asa gieo húng quế.", "lineEn": "Asa sows basil.", "hours": [10, 15, 19]}
	_life_with_p(main, p)
	await t.process_frame
	rj._forced_pending = false
	var s0: int = rj.side_sessions
	var ok: bool = rj.maybe_work(true)
	var song_at: String = main.room_round_f._placement_for("table")
	t.check(ok and rj.side_sessions == s0 + 1, "O P2 5: the herbs side project plays")
	t.check(rj.side_spot != "" and rj.side_spot != song_at, "O P2 5: ...at another spot than the song's table (%s vs %s)" % [rj.side_spot, song_at])
	t.check(ctl.asa.mode != AsaCharacter.Mode.POSE or str(ctl.asa._ix.get("placementId", "")) != song_at, "O P2 5: ...not on the song's seat")
	ctl.asa.stop()
	rj._work_pid = ""
	rj._work_status_t = 0.0
	rj._process(0.1)

# ---------------------------------------------------------------- UX P2 + P2 4 + P2 6: the prop and the visit beat
func _prop_and_visit(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	ctl.asa.stop()
	ctl.away = false
	rj._work_pid = ""
	rj._work_status_t = 0.0
	rj._forced_pending = false
	rj._finale_pending = false
	rj._side_now = false
	rj._show_day = HomeClock.date_string()   # not yet: the visit beat is checked below
	var p: Dictionary = r14.r11._proj(2, [])
	p["sub"] = 2
	p["subs"] = 4
	p["show"] = "Bạn xem nè! Asa đang làm dở: hàng mũi đầu tiên thẳng tắp, xong phần thứ hai."
	p["showEn"] = "Look!"
	r14._life_with(main, {"project": p, "today": {"kind": "goal", "line": "Mục tiêu tuần \"Đón 2 bạn nhỏ\": 1/2, còn 1 bước nữa.", "lineEn": "x"}})
	await t.process_frame
	rj._process(0.05)
	var pp = rj.project_prop
	t.check(pp != null and is_instance_valid(pp) and pp.sub == 2 and pp.subs == 4, "O P2 4: the prop carries its sub-stage (%s)" % ("%d/%d" % [pp.sub, pp.subs] if pp != null else "-"))
	t.check(pp != null and not pp.visible, "O UX P2: no project tray while Asa is not working")
	rj._work_status_t = 5.0
	rj._process(0.05)
	t.check(pp != null and pp.visible, "O UX P2: ...it shows while she works")
	rj._work_status_t = 0.0
	rj._process(0.05)
	t.check(pp != null and not pp.visible, "O UX P2: ...and goes when the work ends")
	# a visit: a moment after the open Asa shows today's bit, once a day
	rj._show_day = ""
	var sh0: int = rj.shows
	_tick(rj, 4.0)
	t.check(rj.shows == sh0 + 1 and rj.show_line.contains("Asa đang làm dở"), "O P2 6: a visit: Asa shows you today's bit ('%s')" % rj.show_line)
	t.check(rj.today_line.contains("Mục tiêu tuần"), "O P2 4: ...with the today beat ('%s')" % rj.today_line)
	t.check(pp != null and pp.visible and ctl.asa.facing == "S", "O P2 6: ...the tray is out and she faces you")
	_tick(rj, 8.0)
	t.check(rj.shows == sh0 + 1 and pp != null and not pp.visible, "O P2 6: ...once a day, and the tray goes after it (%d)" % (rj.shows - sh0))

# ---------------------------------------------------------------- P3 8: a seasonal project's finish
func _seasonal_finale(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var ctl = main.asa_controller()
	r14._clear_guest(main)
	ctl.asa.stop()
	ctl.away = false
	rj.finale_months = []
	rj._finale_t = 0.0
	var p: Dictionary = r14._done_proj("lantern", true)
	p["prop"] = "table"
	p["month"] = "2027-09"
	p["finish"] = {"act": "show", "emote": "sparkle", "line": "Đèn ông sao sáng rồi!", "lineEn": "Lit!"}
	_life_with_p(main, p)
	await t.process_frame
	_tick(rj, 4.0)
	t.check(rj.finale_up() and ctl.asa.act_kind == "show" and ctl.asa.facing == "S", "O P3 8: the lantern's finish: Asa holds it up to you (act %s)" % ctl.asa.act_kind)
	t.check(rj.project_prop != null and rj.project_prop.finished and rj.project_prop.project_id == "lantern" and rj.project_prop.visible, "O P3 8: ...the finished lantern on show")
	rj.finale_ok()
	_tick(rj, 9.0)
	t.check(not rj.finale_up() and ctl.asa.act_kind == "", "O P3 8: ...and it ends on the tap")
	ctl.asa.stop()

# ---------------------------------------------------------------- P3 9: one bird at a time
func _one_bird(t, main) -> void:
	var g = main.room_guests
	var v = main.room_visitor
	if g == null or v == null:
		t.check(false, "O P3 9: guests and the garden bird exist")
		return
	var k0 := str(g.kind)
	g.kind = "bird"
	main._sync_garden_bird()
	t.check(not v.visible and main.garden_bird_hidden, "O P3 9: a bird guest inside hides the garden bird")
	g.kind = ""
	main._sync_garden_bird()
	t.check(v.visible, "O P3 9: ...it is back once the guest left")
	g.kind = k0

# ---------------------------------------------------------------- UX P2: cards fade in over >= 6 frames
func _cards_fade(t, main) -> void:
	t.check(UiFade.FADE_S * 30.0 >= 6.0, "O UX P2: the card fade lasts >= 6 frames at 30 fps (%.1f)" % (UiFade.FADE_S * 30.0))
	var c0: int = UiFade.count
	var comp = main.room_companion
	comp.open_card("album")
	await t.process_frame
	var a1: float = comp.card.modulate.a
	await t.create_timer(0.5).timeout
	var a2: float = comp.card.modulate.a
	comp.close()
	t.check(UiFade.count > c0 and a1 < 0.9 and a2 > 0.99, "O UX P2: the album fades in (alpha %.2f after a frame, %.2f later)" % [a1, a2])
	main.room_shop.open()
	await t.process_frame
	var s1: float = main.room_shop.root.modulate.a
	main.room_shop.close()
	t.check(s1 < 0.9, "O UX P2: the shop fades in (alpha %.2f after a frame)" % s1)
	main.room_shop.root.modulate.a = 1.0

# ---------------------------------------------------------------- tech P2 1: a drawn 9-slice is "used"
class NineProbe extends Control:
	var name_9 := "ui_guest_panel_9s"
	var draws := 0
	var k := 0
	func _draw() -> void:
		k = UiBars.draw_nine(self, name_9, Rect2(Vector2.ZERO, Vector2(120, 60)))
		draws += 1

func _nine_used_stamp(t, main) -> void:
	var pr := NineProbe.new()
	pr.size = Vector2(120, 60)
	main.add_child(pr)
	for i in 10:
		pr.queue_redraw()
		await t.process_frame
	var p: String = UiBars._path(UiBars.DIR, pr.name_9, pr.k)
	var key := "%s@%d" % [pr.name_9, pr.k]
	t.check(pr.draws >= 10 and pr.k > 0 and UiBars._tex.has(p) and UiBars._boxes.has(key), "tech P2 1: setup: a 9-slice drawn for 10 frames (%d draws, k %d)" % [pr.draws, pr.k])
	UiBars.release_unused(3)
	t.check(UiBars._tex.has(p) and UiBars._tex[p] != null and UiBars._boxes.has(key), "tech P2 1: release_unused keeps a 9-slice drawn this frame (_tex %s, _boxes %s)" % [UiBars._tex.has(p), UiBars._boxes.has(key)])
	pr.queue_free()
	await t.process_frame


# ---------------------------------------------------------------- tech P1: dup_requests source
## A sync request on a strip whose threaded load is still pending collects that load (one fetch)
## instead of dropping it unfetched (TexLoader then kept the path and the next request doubled it:
## 24 of the real-renderer run's dup_requests=29, 8 strips x cat / puppy / bird).
func _sync_collects_pending(t) -> void:
	var gs := GuestSheets.new().load_from(GuestSheets.PATH, true)
	var cap0 := GuestSheets.cap_bytes
	GuestSheets.cap_bytes = 1 << 30
	var d0 := TexLoader.dup_requests
	var c0 := GuestSheets.sync_collected
	gs.request("cat", false, true)
	var paths: Array = gs.pending.keys()
	gs.request("cat", true, true)
	# every threaded load is either collected now (finished) or still tracked for poll(): none dropped
	var dropped := paths.filter(func(p): return (TexLoader.requested.has(p) or TexLoader.queued.has(p)) and not gs.pending.has(p) and not GuestSheets.orphans.has(p))
	t.check(not paths.is_empty() and dropped.is_empty(), "tech P1: a sync request drops none of the %d pending cat loads unfetched (%d collected now, %d left for poll, %d dropped)" % [paths.size(), GuestSheets.sync_collected - c0, gs.pending.size(), dropped.size()])
	for i in 200:
		if gs.pending.is_empty():
			break
		gs.poll()
		OS.delay_msec(5)
	t.check(gs.loaded_kind("cat"), "tech P1: ... and the cat strips are resident")
	gs.release("cat")
	gs.request("cat", false, true)
	gs.finish("cat")
	t.check(TexLoader.dup_requests == d0, "tech P1: release -> request again adds no duplicate threaded request (%d)" % (TexLoader.dup_requests - d0))
	gs.drain()
	GuestSheets.drain_all()
	GuestSheets.cap_bytes = cap0


# ---------------------------------------------------------------- UX P2: the project card docks
func _chip_docks(t, main) -> void:
	var rj: RoomRoundJ = main.room_round_j
	var hud = main.room_hud
	if rj.project.is_empty():
		rj.project = {"id": "song", "name": "Sáng tác một bài hát", "stage": 3, "stages": 5, "stageName": "Đoạn điệp khúc", "prop": "table", "hours": [20]}
	t.check(rj.show_project_chip(4.0), "UX P2: the project card shows")
	await t.process_frame
	var cr: Rect2 = rj.project_chip.get_global_rect()
	var hits := []
	for c in [hud.status_bar, hud.arrange_button, hud.saving_chip, hud.btn_collapse, hud.tasks_chip]:
		if c != null and (c as Control).is_visible_in_tree() and (c as Control).get_global_rect().intersects(cr):
			hits.append(str(c.name))
	t.check(rj.chip_docked and hits.is_empty(), "UX P2: docked in the HUD strip beside the tasks chip, clear of the strip (%s at %s, hits %s)" % [rj.chip_docked, cr, hits])
	var tr: Rect2 = hud.tasks_chip.get_global_rect()
	t.check(not rj.chip_docked or (is_equal_approx(cr.position.y, floorf(tr.position.y)) and cr.position.x >= tr.end.x), "UX P2: ... same top edge as the tasks chip, to its right")
	# a narrow strip folds it (no title row) rather than float it into the room
	var title: Label = rj.project_chip.get_node("Box/Title")
	var keep_w: float = rj.project_chip.size.x
	var ax0: float = hud.arrange_button.position.x
	hud.arrange_button.position.x -= maxf(0.0, cr.end.x - (hud.arrange_button.get_global_rect().position.x)) + keep_w * 0.5
	rj.show_project_chip(4.0)
	await t.process_frame
	t.check(not rj.chip_docked or rj.chip_collapsed or not rj.project_chip.get_global_rect().intersects(hud.arrange_button.get_global_rect()), "UX P2: a narrower strip: folded %s (title shown %s), docked %s" % [rj.chip_collapsed, title.visible, rj.chip_docked])
	hud.arrange_button.position.x = ax0
	rj.project_chip.visible = false
	rj._chip_t = 0.0


# ---------------------------------------------------------------- UX P2: the name dialog overlaps nothing
func _name_prompt_clear(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	var ctl = main.asa_controller()
	var keep := ScreenLayout.forced_cpd
	for cpd in [1.0, 1.83]:
		ScreenLayout.forced_cpd = cpd
		for tile in [Vector2i(2, 2), Vector2i(4, 3), Vector2i(5, 2), Vector2i(3, 5), Vector2i(6, 4)]:
			r10._stay(main, "puppy")
			g.set_process(false)
			ctl.asa.stop()
			ctl.asa.place_at(tile)
			rf.offered.erase("puppy")
			main.room_hud.set_dock_expanded(false)
			main.room_hud.set_more_open(tile.x == 4)
			ctl.speech.say("Bé cún mới tới nè! Mình đặt tên cho bé nha?")
			var asked: bool = rf.name_prompt_up() or rf.offer_name("puppy")
			for i in 6:
				await t.process_frame
			var bad: Array = UiOverlap.check(main)
			var mine := bad.filter(func(b): return str(b).contains("name_prompt"))
			var det := ""
			if not mine.is_empty():
				for it in UiOverlap.collect(main):
					det += " %s %s;" % [it[0], it[1]]
			t.check(asked and mine.is_empty(), "UX P2 cpd %.2f, Asa at %s: the name dialog overlaps nothing (%s)%s" % [cpd, tile, str(mine), det])
			if rf.name_prompt_up():
				rf.close_name_prompt()
			ctl.speech.clear()
			main.room_hud.set_more_open(false)
			await t.process_frame
	ScreenLayout.forced_cpd = keep
