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
