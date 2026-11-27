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
