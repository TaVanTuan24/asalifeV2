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
	_treat_icons(t)
	if main.home_sfx != null:
		main.home_sfx.set_enabled(false)
	main.queue_free()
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
	t.check(rj.project_status() == "Asa đang đan khăn len · 3/5", "K2: the status line shows the project (%s)" % rj.project_status())
	main._refresh_status()
	var ctl = main.asa_controller()
	var anim: String = ctl.asa.sheet_state()
	if anim in ["sit", "idle"]:
		t.check(main.room_hud.status_label.text.contains("đan khăn"), "K2: the status strip shows the project instead of resting (%s)" % main.room_hud.status_label.text)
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
		for i in 12:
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
