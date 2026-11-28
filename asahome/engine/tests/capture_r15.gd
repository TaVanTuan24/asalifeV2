## Review round O wrap-up (r15 previews): every r14 shot (as r15_*.png) plus the round-O proofs:
## - the finish as a moment: Asa stands, faces the camera in her act pose, the finished prop, no stray
##   toast, the strip's finish line; it holds past 7 s untouched and ends on "Cảm ơn Asa"; pixel
##   checks on her pose (act vs idle frame) and facing (S vs N) on the captured frame;
## - a 19:05 open after the finish: the side project at another spot and in another pose;
## - visibility: a guest behind the sofa >= 70 % of its body (vs the same guest drawn on top), Asa
##   >= 60 % behind furniture (the silhouette rule, same in work / guest / play);
## - the album rows at this scale (>= 1.5 rows of tiles in view, captions inside their tiles);
## - a sticker on display, the watch pill, the name dialog with the project card, a guest exit;
## - the visit beat (Asa shows today's bit, the prop with its sub-stage).
## Movie: "PANEL <frame> <name>" (UiFade) and "TRANSITION <frame> <name>" lines mark the frames the
## frame-diff exempts besides CUT; "READY <frame>" is the first drawn room frame (the encoder trims
## everything before it, so no blank first frame).
extends "res://tests/capture_r14.gd"

func _initialize() -> void:
	super._initialize()
	prefix = "r15"
	out = "/tmp/r15"
	life_path = ProjectSettings.globalize_path(IN_DIR + "r15_life_kotlin.json")
	players_path = ProjectSettings.globalize_path(IN_DIR + "r15_players_kotlin.json")
	xmas_life_path = ProjectSettings.globalize_path(IN_DIR + "r15_xmas_life.json")
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--xmas="):
			xmas_life_path = a.substr(7)
		elif a.begins_with("--life="):
			life_path = a.substr(7)
		elif a.begins_with("--players="):
			players_path = a.substr(10)
	UiFade.log_events = true
	# round O tech P3 1: the global RNG (room_juice particles use randf) is seeded like the guests'
	seed(int(OS.get_environment("ASAHOME_SEED")) if OS.get_environment("ASAHOME_SEED").is_valid_int() else 1414)
	extra = _r15

var _ready_said := false
func _frames(n: int) -> void:
	for i in n:
		await process_frame
		if not _ready_said and _main != null and _main.get("room") != null and _main.room != null:
			_ready_said = true
			print("READY %d" % Engine.get_frames_drawn())

## Camera moves the capture makes are transitions (the frame-diff exempts them like cuts).
func _zoom_on(at_fn: Callable, vs: Vector2, factor := IsoCamera.CLOSE_UP_MAX, keep_asa := true) -> void:
	print("TRANSITION %d close_up_in" % Engine.get_frames_drawn())
	await super._zoom_on(at_fn, vs, factor, keep_asa)

func _zoom_out() -> void:
	print("TRANSITION %d close_up_out" % Engine.get_frames_drawn())
	await super._zoom_out()

## Round O UX P2: no state leaking across shots: a finish moment / keepsake card from the life json is
## closed before every clean shot (the finale card showed in the 1.65 guest_bar shot).
func _clean(ctl, hud) -> void:
	var rj = _main.room_round_j if _main != null else null
	if rj != null and not _in_finale:
		if rj.finale_up():
			rj.finale_ok()
			rj._finale_age = RoomRoundJ.FINALE_S
			rj._tick_finale(0.1)
		rj._finale_pending = false
		if rj.gift_card != null and is_instance_valid(rj.gift_card):
			rj.gift_card.visible = false
		# UX P2 replacement shot: a clean scene has no lì xì card either (the tray close-up showed it
		# open); the lì xì shots open it themselves (show_lixi) after the clean
		if rj.lixi_up():
			rj.lixi_card.visible = false
			_main.overlay.want("lixi", false)
			_main.overlay.release("lixi")
	await super._clean(ctl, hud)

var _in_finale := false

## r14's finish-then-side shot under round O: the moment holds until "Cảm ơn Asa" is tapped, so the
## capture taps it (after the keepsake card's pixel proof), then the side project plays.
func _finish_and_after(main, ctl, hud, rj, hl) -> void:
	var pl := _players()
	var done: Dictionary = ((pl.get("evening", {}) as Dictionary).get("done", {}) as Dictionary).duplicate(true)
	if done.is_empty():
		_chk("finale", false, "no done snapshot in " + players_path)
		return
	_in_finale = true
	main._take_ambient({"clockHour": 19, "lighting": RoomAmbient.lighting_of(19)})
	ctl.clock_hour = 19
	await _frames(10)
	_no_tip(hud)
	rj.finale_months = []
	done["finalePending"] = true
	_with_project(hl, done)
	await _frames(4)
	var played: bool = rj.finale_up() or rj.play_finale()
	await _frames(48)
	var prop_ok: bool = rj.project_prop != null and is_instance_valid(rj.project_prop) and rj.project_prop.finished
	_chk("finale", played and rj.gift_up() and prop_ok and rj.finale_photo != "", "finale played %s, keepsake card %s ('%s'), finished prop %s, album photo '%s'" % [played, rj.gift_up(), str(done.get("keepsakeName", "")), prop_ok, rj.finale_photo])
	await _s("finale_moment")
	if not movie and rj.gift_up():
		var gc: Control = rj.gift_card
		var ab: Array = await _ab(func(): gc.modulate.a = 0.0, func(): gc.modulate.a = 1.0, [gc], [gc])
		var d: Array = _diff_net(ab[0], ab[1], _px(gc.get_global_rect(), ab[0]))
		_pix("finale_keepsake_card", d[0] >= 400.0 * _k2(ab[0]), "keepsake card pixels %d (noise %d)" % [d[0], d[2]])
	for i in int(RoomRoundJ.FINALE_S * 30) + 10:
		await process_frame
	rj.finale_ok()
	for i in 60:
		if not rj.finale_up():
			break
		await process_frame
	_in_finale = false
	var side: Dictionary = done.get("side", {}) if done.get("side") is Dictionary else {}
	var ran: bool = rj._side_work(side, true) if not side.is_empty() else false
	await _side_settle(ctl, rj, side)
	main._refresh_status()
	var st: String = hud.status_label.text
	var want: String = rj.project_status()
	_chk("after_finale_side", ran and want != "" and st.find(want) >= 0, "side project '%s' ran %s, strip '%s' (status '%s')" % [str(side.get("status", "")), ran, st, want])
	await _s("after_finale_side")

## r13's per-habit finish shots under the round-O rule: at the finale ONE card (the keepsake card,
## the finish moment up), the project card stays hidden; the strip carries the 5/5 line.
func _players_finish(main, ctl, hud, rj, hl) -> void:
	var pl := _players()
	for name in ["evening", "morning", "midday", "late"]:
		var e: Dictionary = pl.get(name, {})
		if e.is_empty():
			continue
		var h := int(e.get("hour", 15))
		var done: Dictionary = (e.get("done", {}) as Dictionary).duplicate(true)
		main._take_ambient({"clockHour": h, "lighting": RoomAmbient.lighting_of(h)})
		await _frames(20)
		_no_tip(hud)
		# the finish moment waits for a guest scene to end (RoomRoundJ._free_to_work): this shot is
		# the moment itself, so a guest still in from the shot before walks out first
		var gq = main.room_guests
		if str(gq.kind) != "":
			gq.leave()
			for i in 300:
				if str(gq.kind) == "":
					break
				await process_frame
		# no dialog may sit over the moment (the keepsake card hides under a name prompt / story card)
		var rfq = main.room_round_f
		if rfq.name_prompt_up():
			rfq.submit_name("Bông")
		if rfq.story_card_up():
			rfq.story_card.visible = false
		await _frames(2)
		rj.finale_months = []
		_in_finale = true
		done["done"] = false
		done["stage"] = 4
		_with_project(hl, done)
		await _frames(4)
		done["done"] = true
		done["stage"] = int(done.get("stages", 5))
		done["finalePending"] = true
		_with_project(hl, done)
		hl.result.emit({"accepted": true, "kind": "project_work", "project": "done", "line": ""})
		rj._work_t = minf(rj._work_t, 0.1)
		for i in 30 * 20:
			if rj.gift_up():
				break
			await process_frame
		await _frames(10)
		_no_tip(hud)   # (review round R: 20 s, not 6: the finish waits for Asa to stop walking and a guest to leave; project_done_late flaked on 'Asa đang đi')
		var chip = rj.project_chip
		var chip_up: bool = chip != null and is_instance_valid(chip) and chip.visible
		main._refresh_status()
		var strip: String = hud.status_label.text
		_chk("project_done_" + name, rj.finale_up() and rj.gift_up() and not chip_up and strip.find("5/5") >= 0 and int(e.get("days", 99)) <= 28,
			"done in %d days at %02d:05: finish moment %s, one card (keepsake %s, project card %s), strip '%s'" % [int(e.get("days", 0)), h, rj.finale_up(), rj.gift_up(), chip_up, strip])
		await _s("project_done_" + name)
		_in_finale = false
		await _clean(ctl, hud)
		await _quiet(ctl, hud)
	main._take_ambient({"clockHour": 15, "lighting": "DAY"})
	await _frames(20)

# ---------------------------------------------------------------- the round-O shots
func _r15() -> void:
	await _r14()
	var main = _main
	var ctl = main.asa_controller()
	var hud: RoomHud = main.room_hud
	var rj: RoomRoundJ = main.room_round_j
	var rf = main.room_round_f
	var g = main.room_guests
	var hl = _hl if _hl != null else main.home_life
	await _clean(ctl, hud)
	if _xw("finale_act"):
		await _finale_act(main, ctl, hud, rj, hl)
	if _xw("open_1905_side"):
		await _open_1905_side(main, ctl, hud, rj, hl)
	if _xw("visit_beat"):
		await _visit_beat(main, ctl, hud, rj, hl)
	if _xw("guest_behind_sofa"):
		await _guest_behind_sofa(main, ctl, hud, g)
	if _xw("asa_visibility"):
		await _asa_visibility(main, ctl, hud, rj, rf, g)
	if _xw("watch_pill"):
		await _watch_pill(main, ctl, hud, rf, g)
	if _xw("name_dialog_project"):
		await _name_dialog_project(main, ctl, hud, rf, rj, g)
	if _xw("guest_exit"):
		await _guest_exit(main, ctl, hud, g)
	if _xw("album_rows"):
		await _album_rows(main, ctl, hud)
	if _xw("sticker_on_display"):
		await _sticker_on_display(main, ctl, hud, hl)
	print("R15_SUMMARY pairs=%d pixel_ok=%d pixel_fail=%d checks_fail=%d cuts=%d" % [pairs_total, pixel_ok, pixel_fail, checks_fail, cuts.size()])

func _asa_box(main) -> Rect2:
	var fr: Array = main.focus_rects()
	return fr[0] if not fr.is_empty() else Rect2()

## P1 1: the finish as a moment.
## review round R GAME P2 5: the side project's still is taken when Asa is AT her prop (the herbs: beside the
## plant, watering), not 1 s in while she is still standing where the finale left her (the "same tile beside the bear").
func _side_settle(ctl, rj, side: Dictionary) -> void:
	var water: bool = str(side.get("pose", "")) == "water"
	for i in 30 * 12:
		await process_frame
		if water:
			if ctl.asa.oneshot_state() == "water":
				break
		elif i > 30 and ctl.asa.interaction_placement() != "" and not ctl.asa.is_walking():
			break
	await _frames(20)
	if water:
		var pot_ok: bool = rj.side_pot != null and is_instance_valid(rj.side_pot) and rj.side_pot.is_wanted()
		# review round S GAME P1: the EFFECTIVE alpha (the pot is the plant's child, so a faded plant fades it): >= 0.8
		var eff := _eff_alpha(rj.side_pot) if pot_ok else 0.0
		_chk("herb_pot", pot_ok and eff >= 0.8, "the herb pot beside the plant while she sows: shown %s, effective alpha %.2f (>= 0.8; plant node %.2f)" % [str(pot_ok), eff, (rj.side_pot.get_parent() as CanvasItem).modulate.a if pot_ok else -1.0])
		var pids: Array = rj.side_prop_pids()
		var faded: Array = []
		for pid in pids:
			var nd = rj.main.room.placement_node(str(pid)) if rj.main != null and rj.main.room != null else null
			if nd != null and _eff_alpha(nd) < 0.8:
				faded.append("%s %.2f" % [str(pid), _eff_alpha(nd)])
		_chk("side_prop_unfaded", faded.is_empty(), "the active side project's prop is not faded (%s of %s)" % [str(faded), str(pids)])

func _eff_alpha(n) -> float:
	var a := 1.0
	var c = n
	while c != null and c is CanvasItem:
		a *= (c as CanvasItem).modulate.a * (c as CanvasItem).self_modulate.a
		c = c.get_parent()
	return a

func _finale_act(main, ctl, hud, rj, hl) -> void:
	var pl := _players()
	var done: Dictionary = ((pl.get("evening", {}) as Dictionary).get("done", {}) as Dictionary).duplicate(true)
	if done.is_empty():
		_chk("finale_act", false, "no done snapshot in " + players_path)
		return
	_in_finale = true
	main._take_ambient({"clockHour": 19, "lighting": RoomAmbient.lighting_of(19)})
	ctl.clock_hour = 19
	await _frames(10)
	_no_tip(hud)
	rj.finale_months = []
	done["finalePending"] = true
	_with_project(hl, done)
	await _frames(2)
	var played: bool = rj.finale_up() or rj.play_finale()
	await _frames(20)
	var a = ctl.asa
	var toast_up: bool = hud.toast_label.visible and hud.toast_label.text != ""
	var prop_ok: bool = rj.project_prop != null and is_instance_valid(rj.project_prop) and rj.project_prop.finished and rj.project_prop.visible
	main._refresh_status()
	var strip: String = hud.status_label.text
	_chk("finale_act", played and a.act_kind != "" and a.mode == AsaCharacter.Mode.IDLE and a.facing == "S" and prop_ok and not toast_up and strip.find("/") >= 0,
		"played %s, act '%s' (strip %s), mode %d (standing), facing %s, finished prop %s, toast %s ('%s'), strip '%s', photo '%s'" % [played, a.act_kind, a.sheet_state(), a.mode, a.facing, prop_ok, toast_up, hud.toast_label.text, strip, rj.finale_photo])
	var ok_btn: Button = rj.gift_card.find_child("Ok", true, false) if rj.gift_card != null else null
	_chk("finale_ok_pill", ok_btn != null and ok_btn.is_visible_in_tree() and ok_btn.text != "", "the 'Cảm ơn Asa' pill: %s" % [ok_btn.text if ok_btn != null else "-"])
	await _s("finale_act")
	if not movie:
		var box := _asa_box(main)
		var kind: String = a.act_kind
		# pose: the act frame vs her plain standing frame, same facing (the act must change her pixels)
		# review round R: the act loop is a ping-pong over the strip's in-pose frames, so one paused frame's diff
		# depended on the phase it fell on (2370 / 543 / 3608 px). Compare the loop's most-changed pose: hold the
		# loop at each of its frames in turn and take the best diff against the plain standing frame.
		var clip: Dictionary = a.current_clip()
		var fps_a: float = float(clip.get("fps", 8))
		var acts: Array = AsaCharacter.ACTS.get(kind, AsaCharacter.ACTS["sing"])
		var n_a: int = maxi(1, int(acts[2]) - int(acts[1]))
		var d: Array = [0, 0, 0]
		var area := 1.0
		for ph in range(0, n_a + 1):
			a._anim_t = (float(ph) + 0.5) / (fps_a * 0.6)
			a._frame_key = ""
			var ab: Array = await _ab(func(): a.act_kind = ""; a.clear_oneshot(), func(): a.play_act(kind, "S"), [a], [a])
			var dd: Array = _diff_net(ab[0], ab[1], _px(box, ab[0]))
			area = float(_px(box, ab[0]).get_area())
			if int(dd[0]) > int(d[0]):
				d = dd
		a.play_act(kind, "S")
		_pix("finale_pose", d[0] >= area * 0.06, "act '%s' vs plain idle: %d px changed of her %.0f px box (need 6%%), noise %d" % [kind, d[0], area, d[2]])
		# facing: S (to the camera) vs N (her back), the act held
		var ab2: Array = await _ab(func(): a.facing = "N", func(): a.facing = "S", [a], [a])
		var d2: Array = _diff_net(ab2[0], ab2[1], _px(box, ab2[0]))
		_pix("finale_facing", d2[0] >= area * 0.08 and a.facing == "S", "facing S vs N: %d px changed of %.0f (need 8%%), noise %d" % [d2[0], area, d2[2]])
	# untouched it holds past FINALE_S, then the pill ends it
	for i in int((RoomRoundJ.FINALE_S + 0.6) * 30):
		await process_frame
	var held: bool = rj.finale_up() and a.act_kind != ""
	rj.finale_ok()
	for i in 30:
		if not rj.finale_up():
			break
		await process_frame
	_chk("finale_holds_until_tap", held and not rj.finale_up() and a.act_kind == "", "up at %.1f s untouched %s, ended on the tap %s" % [RoomRoundJ.FINALE_S + 0.6, held, not rj.finale_up()])
	_in_finale = false
	await _clean(ctl, hud)

## P1 2: the next evening's open (19:05) after the finish plays the side project at another spot.
func _open_1905_side(main, ctl, hud, rj, hl) -> void:
	var pl := _players()
	var done: Dictionary = ((pl.get("evening", {}) as Dictionary).get("done", {}) as Dictionary).duplicate(true)
	var side: Dictionary = done.get("side", {}) if done.get("side") is Dictionary else {}
	if side.is_empty():
		_chk("open_1905_side", false, "no side in the done snapshot")
		return
	ctl.asa.stop()
	ctl.away = false
	main._take_ambient({"clockHour": 19, "lighting": RoomAmbient.lighting_of(19)})
	ctl.clock_hour = 19
	done["finalePending"] = false
	if str(done.get("month", "")) not in rj.finale_months:
		rj.finale_months.append(str(done.get("month", "")))
	rj._forced_day = ""
	rj._show_day = HomeClock.date_string()
	var s0: int = rj.side_sessions
	_with_project(hl, done)
	for i in 30 * 9:
		if rj.side_sessions > s0:
			break
		await process_frame
	await _side_settle(ctl, rj, side)
	var proj_at: String = main.room_round_f._placement_for(str(done.get("prop", "")))
	var at: String = rj.side_spot
	main._refresh_status()
	_chk("open_1905_side", rj.side_sessions > s0 and at != "" and at != proj_at and str(side.get("pose", "")) != str(done.get("pose", "")),
		"side '%s' played %d at %s (the project's %s at %s), pose %s vs %s, strip '%s'" % [str(side.get("id", "")), rj.side_sessions - s0, at, str(done.get("id", "")), proj_at, str(side.get("pose", "")), str(done.get("pose", "")), hud.status_label.text])
	await _s("open_1905_side")
	ctl.asa.stop()
	rj._work_status_t = 0.0
	await _clean(ctl, hud)

## P2 6 / P2 4: a visit: Asa shows today's bit (the tray out, its sub-stage beads), once a day.
func _visit_beat(main, ctl, hud, rj, hl) -> void:
	var pl := _players()
	var mid: Dictionary = ((pl.get("evening", {}) as Dictionary).get("mid", {}) as Dictionary).duplicate(true)
	if mid.is_empty():
		return
	mid["liveSlot"] = -1
	mid["awaySlots"] = 0
	mid.erase("awayLine")
	ctl.asa.stop()
	rj._forced_pending = false
	rj._show_day = ""
	rj.finale_months = []
	var sh0: int = rj.shows
	_with_project(hl, mid)
	for i in 30 * 8:
		if rj.shows > sh0:
			break
		await process_frame
	await _frames(20)
	var pp = rj.project_prop
	_chk("visit_beat", rj.shows > sh0 and pp != null and pp.visible and rj.show_line != "", "shows %d, line '%s', today '%s', prop %s sub %s" % [rj.shows - sh0, rj.show_line, rj.today_line, pp != null and pp.visible, ("%d/%d" % [pp.sub, pp.subs]) if pp != null else "-"])
	await _s("visit_today_bit")
	for i in 30 * 7:
		if not rj.show_up():
			break
		await process_frame
	await _frames(4)
	_chk("prop_only_while_working", pp == null or not pp.visible, "after the beat the tray is put away (%s)" % [pp.visible if pp != null else "-"])
	await _clean(ctl, hud)

## Fraction of the [node]'s drawn body that shows as is, vs the same frame with it drawn over everything.
func _visible_share(off: Callable, on: Callable, top: Callable, untop: Callable, node, box: Rect2) -> Array:
	var ab: Array = await _ab(off, on, [node], [node])
	var r := _px(box, ab[0])
	var seen: Array = _diff_net(ab[0], ab[1], r)
	top.call()
	if node.has_method("queue_redraw"):
		node.queue_redraw()
	var ab2: Array = await _ab(off, on, [node], [node])
	untop.call()
	if node.has_method("queue_redraw"):
		node.queue_redraw()
	var full: Array = _diff_net(ab2[0], ab2[1], r)
	return [float(seen[0]) / maxf(1.0, float(full[0])), seen[0], full[0]]

## UX P1 A: a guest at tile (2, 5) by the sofa: >= 70 % of its body shows; the marker sits on it.
func _guest_behind_sofa(main, ctl, hud, g) -> void:
	var rf = main.room_round_f
	if rf.play_up():
		rf.play._finish()
	g.phase = "idle"
	g.arrive("puppy")
	for i in 300:
		if g.phase == "stay":
			break
		await process_frame
	g.phase = "stay"
	g.spot_tile = Vector2i(2, 5)
	g.pos = Iso.tile_top(Vector2i(2, 5)) + Vector2(0, Iso.TILE_H * 0.5)
	g._to = g.pos
	g._t = 0.0
	g._stay = 60.0
	g._apply_depth()
	await _frames(10)
	await _quiet(ctl, hud)
	await _s("guest_by_sofa")
	if movie:
		_guest_out(g)
		return
	var z0: int = g.z_index
	var vs: Array = await _visible_share(func(): g.draw_off = true, func(): g.draw_off = false, func(): g.z_index = 4000, func(): g.z_index = z0, g, g.body_rect())
	_pix("guest_visible_70", vs[0] >= 0.7, "puppy at (2,5): %.0f%% of its body shows (%d of %d px; need 70%%), z %d" % [vs[0] * 100.0, vs[1], vs[2], z0])
	var mp: Vector2 = g.mark_point()
	_chk("guest_marker_on_guest", g.body_rect().grow(4).has_point(mp), "marker point %s on the body %s" % [mp, g.body_rect()])
	_guest_out(g)
	await _frames(10)

## UX P1 C: Asa behind furniture (work / guest / play): >= 60 % of her shows, one rule everywhere.
func _asa_visibility(main, ctl, hud, rj, rf, g) -> void:
	var a = ctl.asa
	var worst := 1.0
	var notes: Array = []
	for state in ["work", "guest"]:
		a.stop()
		if state == "work":
			var chair: String = ctl._first_work_desk_chair() if ctl.has_method("_first_work_desk_chair") else ""
			if chair != "":
				a.interact(chair)
				for i in 300:
					if a.mode == AsaCharacter.Mode.POSE:
						break
					await process_frame
		else:
			g.phase = "idle"
			g.arrive("cat")
			for i in 300:
				if g.phase == "stay":
					break
				await process_frame
			g.phase = "stay"
			g._stay = 60.0
		await _frames(20)
		await _quiet(ctl, hud)
		if movie:
			continue
		var box := _asa_box(main)
		var z0: int = a.z_index
		var oc = main.get("room_occlusion")
		var vs: Array = await _visible_share(func(): a.visible = false, func(): a.visible = true, func(): a.z_index = 4000, func(): a.z_index = z0, a, box)
		worst = minf(worst, vs[0])
		notes.append("%s %.0f%% (%d/%d)" % [state, vs[0] * 100.0, vs[1], vs[2]])
		if state == "guest":
			_guest_out(g)
	if not movie:
		_pix("asa_visible_60", worst >= 0.6, "Asa shows %s (need 60%% each)" % [", ".join(notes)])
	a.stop()
	await _frames(6)

## P3 11: the watch pill (the second clue's wait), readable.
func _watch_pill(main, ctl, hud, rf, g) -> void:
	g.phase = "idle"
	g.arrive("cat")
	for i in 300:
		if g.phase == "stay":
			break
		await process_frame
	g.phase = "stay"
	g._stay = 60.0
	if rf.name_prompt_up():
		rf.submit_name("Bé")
	rf._guest_done = {}
	await _frames(20)
	await _quiet(ctl, hud)
	rf.clue2_wait = 8.0
	rf._sync_watch_cue()
	await _frames(10)
	_chk("watch_pill", rf.watch_cue_up(), "watch pill up %s at %s" % [rf.watch_cue_up(), rf.watch_cue.get_global_rect() if rf.watch_cue != null else Rect2()])
	await _s("watch_pill")
	rf.clue2_wait = -1.0
	rf._sync_watch_cue()
	_guest_out(g)
	await _frames(10)

## UX P2 replacement shot: the name dialog over the scene (the project card stays out of its way).
func _name_dialog_project(main, ctl, hud, rf, rj, g) -> void:
	g.phase = "idle"
	g.arrive("puppy")
	for i in 300:
		if g.phase == "stay":
			break
		await process_frame
	g.phase = "stay"
	g._stay = 60.0
	await _quiet(ctl, hud)
	rf.offered.erase("puppy")
	rj.show_project_chip(6.0)
	var asked: bool = rf.name_prompt_up() or rf.offer_name("puppy")
	await _frames(12)
	var chip_up: bool = rj.project_chip != null and is_instance_valid(rj.project_chip) and rj.project_chip.visible
	_chk("name_dialog_project", asked and rf.name_prompt_up() and not chip_up, "name dialog %s, project card hidden under it %s" % [rf.name_prompt_up(), not chip_up])
	print("NAME_DBG prompt=%s asa=%s up=%s" % [rf.name_prompt.get_global_rect(), str(main.focus_rects()), rf.name_prompt_up()])
	await _s("name_dialog_project")
	if OS.get_environment("ASAHOME_CAP_STOP") == "name_dialog":
		quit()
	if rf.name_prompt_up():
		rf.submit_name("Bông")
	await _frames(10)
	# and the card again once the dialog closed
	rj.show_project_chip(4.0)
	await _frames(8)
	_chk("project_card_docked", rj.chip_docked and rj.project_chip.visible, "the project card docked in the HUD strip %s at %s (tasks chip %s %s, status %s, arrange %s)" % [rj.chip_docked, rj.project_chip.get_global_rect(), hud.tasks_chip.is_visible_in_tree(), hud.tasks_chip.get_global_rect(), hud.status_bar.get_global_rect(), hud.arrange_button.get_global_rect() if hud.arrange_button != null else Rect2()])
	await _s("project_card_docked")
	rj._chip_t = 0.0

## UX P2 replacement shot: a guest leaving (walking out, not a cut).
func _guest_exit(main, ctl, hud, g) -> void:
	if str(g.kind) == "" or g.phase == "idle":
		g.arrive("puppy")
		for i in 300:
			if g.phase == "stay":
				break
			await process_frame
	await _quiet(ctl, hud)
	g.leave()
	for i in 30:
		await process_frame
	_chk("guest_exit", g.phase in ["out", "leaving", "exit"] or str(g.phase) != "stay", "guest phase '%s' while leaving" % str(g.phase))
	await _s("guest_exit")
	for i in 200:
		g.step(0.05)
	await _frames(10)

## UX P2: the album at this scale: >= 1.5 rows of tiles in view, captions inside their tiles.
func _album_rows(main, ctl, hud) -> void:
	var comp = main.room_companion
	comp.open_card("album")
	await _frames(20)
	var grid: GridContainer = null
	for n in comp.body.find_children("*", "GridContainer", true, false):
		if (n as GridContainer).get_child_count() > 0 and (n as Control).is_visible_in_tree():
			grid = n
			break
	var sc: ScrollContainer = comp.body_scroll
	if grid == null or grid.get_child_count() == 0 or sc == null:
		_chk("album_rows", false, "no album grid / scroll")
		comp.close()
		return
	var t0: Control = grid.get_child(0)
	var tr: Rect2 = t0.get_global_rect()
	var view: Rect2 = sc.get_global_rect()
	var rows: float = (view.end.y - tr.position.y) / maxf(1.0, tr.size.y + ScreenLayout.dp(10))
	var clipped := []
	for tile in grid.get_children():
		var r: Rect2 = (tile as Control).get_global_rect()
		for l in (tile as Control).find_children("*", "Label", true, false):
			var lr: Rect2 = (l as Control).get_global_rect()
			if (l as Label).text != "" and not r.grow(1.0).encloses(lr):
				clipped.append(str(l.name))
	_chk("album_rows", rows >= 1.5 and clipped.is_empty(), "%.2f rows of tiles in view (tile h %.0f, view %s), clipped captions %s" % [rows, tr.size.y, view, clipped])
	await _s("album_rows")
	comp.close()
	await _frames(10)

## P3 11: a species sticker on display (the album's guest page shows it beside the name).
func _sticker_on_display(main, ctl, hud, hl) -> void:
	var l: Dictionary = (hl.life as Dictionary).duplicate(true)
	var ks: Array = (l.get("keepsakes", []) as Array).duplicate(true)
	ks = ks.filter(func(k): return not str(k.get("id", "")).begins_with("sticker_"))
	ks.append({"id": "sticker_cat", "name": "Nhãn dán bé mèo", "nameEn": "Kitty sticker", "date": HomeClock.date_string()})
	l["keepsakes"] = ks
	hl.apply(l)
	await _frames(4)
	var comp = main.room_companion
	comp.open_card("album")
	await _frames(20)
	var st: Control = comp.card.find_child("Sticker", true, false)
	if st != null:
		var sc: ScrollContainer = comp.body_scroll
		if sc != null:
			sc.ensure_control_visible(st)
			await _frames(6)
	_chk("sticker_on_display", comp.sticker_owned("cat") and st != null and st.is_visible_in_tree(), "the cat sticker owned %s, shown %s" % [comp.sticker_owned("cat"), st != null and st.is_visible_in_tree()])
	await _s("sticker_on_display")
	comp.close()
	await _frames(10)
