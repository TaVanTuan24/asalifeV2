## Review round N wrap-up (r14 previews): every r13 shot (as r14_*.png) plus the round-N proofs:
## - a live WORK-block session whose project line is held on the status strip every sampled frame,
##   with Asa visible while she works (on / off pixel diff of her body box);
## - the bird's round-2 card (its "%d lần" count = the taps the round needs, the round-2 twist label);
## - the finish moment (Asa performs, the finished prop, the keepsake card, the album photo) and
##   Asa's side project right after it (the status strip shows the side activity);
## - the puppy drawn from its sheet (colour variance of its pixels, never a flat silhouette);
## - the play gauge off the door; every overlap pair counts (UiOverlap has no whitelist).
## Inputs are in the repo (res://tests/capture_inputs/*.json, from the Kotlin preview tests) or
## given as --life= / --players= / --xmas=; the guest RNG is seeded (ASAHOME_SEED, default 1414).
## Run it with a temp XDG_DATA_HOME (the tour writes the hints file): scripts/asahome-capture-r14.sh.
extends "res://tests/capture_r13.gd"

const IN_DIR := "res://tests/capture_inputs/"
var cuts: Array = []   # movie: the frames where the capture itself changes the scene (shot setups)

func _initialize() -> void:
	prefix = "r14"
	out = "/tmp/r14"
	life_path = ProjectSettings.globalize_path(IN_DIR + "r14_life_kotlin.json")
	players_path = ProjectSettings.globalize_path(IN_DIR + "r14_players_kotlin.json")
	xmas_life_path = ProjectSettings.globalize_path(IN_DIR + "r14_xmas_life.json")
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--xmas="):
			xmas_life_path = a.substr(7)
	if not OS.get_environment("ASAHOME_SEED").is_valid_int():
		OS.set_environment("ASAHOME_SEED", "1414")
	extra = _r14
	super._initialize()

func _s(name: String) -> void:
	cuts.append(Engine.get_frames_drawn())
	print("CUT %d %s" % [Engine.get_frames_drawn(), name])
	await super._s(name)

# ---------------------------------------------------------------- the round-N shots
func _r14() -> void:
	var main = _main
	var ctl = main.asa_controller()
	var hud: RoomHud = main.room_hud
	var rj: RoomRoundJ = main.room_round_j
	var rf = main.room_round_f
	var g = main.room_guests
	var hl = _hl if _hl != null else main.home_life
	await _clean(ctl, hud)
	if xonly != "":
		return
	await _work_block(main, ctl, hud, rj, hl)
	await _bird_round2(main, ctl, hud, rf, g)
	await _finish_and_after(main, ctl, hud, rj, hl)
	await _puppy_variance(main, ctl, hud, g)
	await _gauge_door(main, ctl, hud, rf, g)
	print("R14_SUMMARY pairs=%d pixel_ok=%d pixel_fail=%d checks_fail=%d cuts=%d" % [pairs_total, pixel_ok, pixel_fail, checks_fail, cuts.size()])

## A live session in a WORK block: the project line holds on the strip for the whole session
## (sampled every frame), Asa stays visible while she works.
func _work_block(main, ctl, hud, rj, hl) -> void:
	var pl := _players()
	var mid: Dictionary = ((pl.get("evening", {}) as Dictionary).get("mid", {}) as Dictionary).duplicate(true)
	if mid.is_empty():
		_chk("work_block", false, "no players json at " + players_path)
		return
	main._take_ambient({"clockHour": 10, "lighting": "DAY"})
	ctl.clock_hour = 10
	ctl.schedule_slot = "WORK"
	mid["liveSlot"] = 10
	mid["worked"] = []
	rj.worked_slots = {}
	_with_project(hl, mid)
	await _frames(4)
	_no_tip(hud)
	var w0: int = rj.work_sessions
	rj.maybe_work(true)
	for i in 240:
		if ctl.asa.interaction_placement() != "" and not ctl.asa.is_walking():
			break
		await process_frame
	var want: String = rj.project_status()
	var held := 0
	var total := 0
	for i in 150:   # 5 s at 30 fps
		await process_frame
		total += 1
		if want != "" and hud.status_label.text.find(want) >= 0:
			held += 1
	_chk("work_block_line_held", rj.work_sessions > w0 and want != "" and held == total, "WORK block session %d->%d: project line '%s' on the strip %d / %d frames ('%s')" % [w0, rj.work_sessions, want, held, total, hud.status_label.text])
	await _s("work_block_session")
	if movie:
		return
	var fr: Array = main.focus_rects()
	if fr.is_empty():
		_pix("asa_visible_working", false, "no Asa body box")
		return
	var a = ctl.asa
	var ab: Array = await _ab(func(): a.visible = false, func(): a.visible = true, [a], [a])
	var d: Array = _diff_net(ab[0], ab[1], _px(fr[0], ab[0]))
	var area: float = float(_px(fr[0], ab[0]).get_area())
	_pix("asa_visible_working", d[0] >= area * 0.25 and d[1] >= 0.25, "Asa's pixels %d of her %.0f px box (need 25%%), contrast %.2f, noise %d, at %s" % [d[0], area, d[1], d[2], str(ctl.asa.interaction_placement())])

## The bird's round 2: the card counts the taps the round needs and names the double beat.
func _bird_round2(main, ctl, hud, rf, g) -> void:
	if rf.play_up():
		rf.play._finish()
	rf._guest_done = {}
	g.phase = "idle"
	g.arrive("bird")
	for i in 200:
		if g.phase == "stay":
			break
		await process_frame
	g.phase = "stay"
	g._t = 0.0
	g._stay = 90.0
	if rf.name_prompt_up():
		rf.submit_name("Bé")
	_no_tip(hud)
	await _quiet(ctl, hud)
	rf._stay_key = "r14bird|2"
	rf._play_stay = rf._stay_key
	rf.play_round = 2
	if not rf.play_with_guest():
		_chk("bird_round2", false, "the bird play did not start")
		return
	for i in 150:
		if not rf.play.hold:
			break
		await process_frame
	rf.place_play()
	await _frames(6)
	var p: GuestPlay = rf.play
	var title: Label = p.find_child("Title", true, false)
	var tw: Label = p.find_child("Twist", true, false)
	var n: int = p.need_taps()
	var tt: String = title.text.replace("\n", " ") if title != null else ""
	_chk("bird_round2_card", tt.find("%d lần" % n) >= 0 or tt.find("%d times" % n) >= 0, "round 2 card '%s' (needs %d taps), twist '%s'" % [tt, n, tw.text if tw != null else ""])
	await _s("bird_round2_card")
	if not movie:
		var ab: Array = await _ab(func(): p.visible = false, func(): p.visible = true, [p], [p, g])
		var d: Array = _diff_net(ab[0], ab[1], _px(p.get_global_rect(), ab[0]))
		_pix("bird_round2_card", d[0] >= 400.0 * _k2(ab[0]), "card pixels %d (noise %d) at %s" % [d[0], d[2], p.get_global_rect()])
	p._finish()
	await _frames(20)
	_guest_out(g)
	rf.play_round = 1
	await _quiet(ctl, hud)

## The finish: Asa performs it, the finished prop, the keepsake card, the album photo; then the side
## project (the strip shows what she does next).
func _finish_and_after(main, ctl, hud, rj, hl) -> void:
	var pl := _players()
	var done: Dictionary = ((pl.get("evening", {}) as Dictionary).get("done", {}) as Dictionary).duplicate(true)
	if done.is_empty():
		_chk("finale", false, "no done snapshot in " + players_path)
		return
	main._take_ambient({"clockHour": 19, "lighting": RoomAmbient.lighting_of(19)})
	ctl.clock_hour = 19
	await _frames(10)
	_no_tip(hud)
	rj.finale_months = []
	_with_project(hl, done)
	await _frames(4)
	var played: bool = rj.finale_up() or rj.play_finale()
	await _frames(48)   # past the album photo (0.9 s; the UI hides for its 2 frames)
	var prop_ok: bool = rj.project_prop != null and is_instance_valid(rj.project_prop) and rj.project_prop.finished
	_chk("finale", played and rj.gift_up() and prop_ok and rj.finale_photo != "", "finale played %s, keepsake card %s ('%s'), finished prop %s, album photo '%s'" % [played, rj.gift_up(), str(done.get("keepsakeName", "")), prop_ok, rj.finale_photo])
	await _s("finale_moment")
	if not movie and rj.gift_up():
		var gc: Control = rj.gift_card
		var ab: Array = await _ab(func(): gc.modulate.a = 0.0, func(): gc.modulate.a = 1.0, [gc], [gc])
		var d: Array = _diff_net(ab[0], ab[1], _px(gc.get_global_rect(), ab[0]))
		_pix("finale_keepsake_card", d[0] >= 400.0 * _k2(ab[0]), "keepsake card pixels %d (noise %d)" % [d[0], d[2]])
	for i in int(RoomRoundJ.FINALE_S * 30) + 30:
		if not rj.finale_up():
			break
		await process_frame
	var side: Dictionary = done.get("side", {}) if done.get("side") is Dictionary else {}
	var ran: bool = rj._side_work(side, true) if not side.is_empty() else false
	await _frames(60)
	var st: String = hud.status_label.text
	var want: String = rj.project_status()
	_chk("after_finale_side", ran and want != "" and st.find(want) >= 0, "side project '%s' ran %s, strip '%s' (status '%s')" % [str(side.get("status", "")), ran, st, want])
	await _s("after_finale_side")

## The puppy from its sheet: the colour variance of its pixels (a flat placeholder has almost none).
func _puppy_variance(main, ctl, hud, g) -> void:
	g.phase = "idle"
	g.arrive("puppy")
	for i in 900:
		if g.phase == "stay":
			break
		await process_frame
	g._t = 0.0
	g._stay = 60.0
	await _frames(20)
	await _quiet(ctl, hud)
	await _s("puppy_from_sheet")
	if movie:
		_guest_out(g)
		return
	var ab: Array = await _ab(func(): g.draw_off = true, func(): g.draw_off = false, [g], [g])
	var r := _px(g.body_rect(), ab[0])
	var lum: Array = []
	var cols := {}
	for y in range(r.position.y, r.end.y, 2):
		for x in range(r.position.x, r.end.x, 2):
			var c: Color = ab[0].get_pixel(x, y)
			if _cdist(c, ab[1].get_pixel(x, y)) > 0.12:
				lum.append(c.get_luminance())
				cols[Color(snappedf(c.r, 0.05), snappedf(c.g, 0.05), snappedf(c.b, 0.05)).to_html(false)] = true
	var mean := 0.0
	for v in lum:
		mean += float(v)
	mean /= maxf(1.0, float(lum.size()))
	var var_s := 0.0
	for v in lum:
		var_s += (float(v) - mean) * (float(v) - mean)
	var sd := sqrt(var_s / maxf(1.0, float(lum.size())))
	_pix("puppy_colour_variance", g.last_draw == "sheet" and lum.size() >= 200 and sd >= 0.06 and cols.size() >= 25, "draw=%s, %d puppy px, luminance sd %.3f (need 0.06), %d colours (need 25)" % [g.last_draw, lum.size(), sd, cols.size()])
	_guest_out(g)
	await _frames(10)

## The play gauge keeps off the door (a guest by the door included), at this scale.
func _gauge_door(main, ctl, hud, rf, g) -> void:
	var doors: Array = main.room.door_screen_rects()
	var bad := []
	var tried := 0
	for d in main.room.door_tiles():
		for off in [Vector2i(1, 1), Vector2i(1, 0), Vector2i(2, 1)]:
			var tl: Vector2i = d + off
			if rf.play_up():
				rf.play._finish()
			rf._guest_done = {}
			g.phase = "idle"
			g.arrive("puppy")
			g.phase = "stay"
			g.pos = Iso.tile_top(tl) + Vector2(0, Iso.TILE_H * 0.5)
			g._to = g.pos
			g._t = 0.0
			g._stay = 60.0
			rf._play_stay = ""
			await _frames(3)
			if not rf.play_with_guest():
				continue
			for i in 60:
				if not rf.play.hold:
					break
				await process_frame
			rf.place_play()
			await _frames(2)
			tried += 1
			var pr: Rect2 = rf.play.get_global_rect()
			for dr in doors:
				if (dr as Rect2).intersects(pr):
					bad.append([tl, pr])
			if tried == 1:
				await _s("gauge_by_door")
			rf.play._finish()
			await _frames(4)
	_chk("gauge_off_door", tried > 0 and bad.is_empty(), "%d plays by the door, gauge over the door: %s" % [tried, bad])
	_guest_out(g)
