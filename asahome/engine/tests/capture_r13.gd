## Round M previews (r13), from capture_r12 (same shots, round M build) plus: the evening open (the
## light / sky / garden easing in the mp4), Asa's live work with the readable prop and the status line,
## the project finishing for each habit (Kotlin's r13_players_kotlin.json: evening, morning, midday,
## late), the twists on the cards and in the room, and the UX review fixes (toast held behind the
## lì xì card, the card off Asa in the tray close-up, the More panel off the cat on the bed...).
## R13_PIXEL lines prove each visual claim on the captured frame: a frame with the thing is diffed
## against the same paused frame without it (prop hidden, twist marks off), and the changed pixels
## must be many and contrast with what is behind them.
## Round L previews (r12), from capture_r11 (same shots, round L build). Round L UX P2 1: close-ups
## go through the camera's real close-up path (close_up_in: 1.4x cap, the 0.35 s ease, recorded
## frame by frame in the mp4), no _snap(). Plus the clock face and the play guests unforced.
## --- capture_r11 notes ---
## Review round K previews (r11), from capture_r10 (same shots, round K build). Round K P3 11: writes
## <out>/r12_life.json = {"source", "cpd", "tag", "shots": {file: life}}, the life each shot actually ran
## on (hl.life at the moment of the shot, after the capture's own applies: Tết, Christmas, rain).
## Input life: r12_life_kotlin.json, dumped by AsaHomeRoundJPreviewTest (ASAHOME_DUMP_LIFE_R10) at HEAD.
## --- capture_r10 notes ---
## Review round J previews (r10), from capture_r9: the real Kotlin life at HEAD (AsaHomeRoundJPreviewTest:
## Jan 29 - Feb 5 2027 before Tết, mùng 1 morning), the Tết chain (mâm ngũ quả, mai vase, lì xì,
## the Tết chapter, Asa's Tết line), Asa's monthly project, guest play in the world (puppy ball, cat
## ribbon, bird hop + the small gauge), the Christmas tree close-up (chips step aside, ornament pop),
## rain (warm lit interior, grey only outside), night (lamp falloff, moon clear of the HUD), stacked
## toasts, the tier slot, the story card at 1.65, the Thêm panel, shop chips and the album.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 \
##     --path asahome/engine --script res://tests/capture_r13.gd -- --out=/abs/dir [--cpd=1.83] [--nostretch] [--movie]
extends SceneTree

var out := "/tmp/r13"
## Review round N: capture_r14.gd extends this one (its own file prefix, inputs and extra shots)
var prefix := "r13"
var extra: Callable
var life_path := "/workspace/asahome-int-preview/r13/r13_life_kotlin.json"
var xmas_life_path := "/workspace/asahome-int-preview/r8/r8_life.json"
var cpd := 1.65
var tag := ""
var movie := false
## review round R: --only=xmas,rain,... runs just those segments (early, xmas, rain, night, toast, story, more); "" = all
var only := ""
const TRAY_ZOOM := 3.4   # review round S UX P1-2: the tray close-up frames the tray (>= 20 % of the width) AND Asa's face / upper body (4.2x at the tray alone cut her off at the shoulders)
const LIXI_CLOSE_ZOOM := 1.4   # the lì xì card's close-up: a modest zoom (the card is half the view wide, so it cannot sit beside a 25 % tray AND Asa)
var trace := false   # review round R: --trace logs "CHG <frame> <what>" for every scene attribute that changes
var _tr_last := {}
## review round S: --only=extra --x=finale_act,open_1905_side runs just those steps of the r14..r16 chain (light reruns)
var xonly := ""
func _xw(step: String) -> bool:
	return xonly == "" or ("," + xonly + ",").contains("," + step + ",")
func _want(seg: String) -> bool:
	return only == "" or ("," + only + ",").contains("," + seg + ",")
var nostretch := false
var overlaps := 0
var invisible := 0   # round L: shots where a playing guest could not be seen
var host

func _initialize() -> void:
	_run.call_deferred()

## review round R: what changed on this frame (camera, Asa, light, bubble, toast, cards) so a frame-diff
## jump can be traced to its cause.
func _trace_tick() -> void:
	if _main == null or _main.get("camera") == null:
		return
	var cur := {}
	var cam = _main.camera
	cur["cam"] = "%d,%d z%.3f" % [roundi(cam.position.x), roundi(cam.position.y), cam.zoom.x]
	var ctl = _main.asa_controller()
	if ctl != null and ctl.asa != null:
		cur["asa"] = "%d,%d" % [roundi(ctl.asa.position.x), roundi(ctl.asa.position.y)]
		cur["speech"] = str(ctl.speech != null and ctl.speech.is_showing())
	if _main.room_ambient != null and _main.room_ambient.get("overlay") != null:
		cur["light"] = str(_main.room_ambient.overlay.color.to_html())
	var hud = _main.room_hud
	if hud != null and hud.toast_label != null:
		cur["toast"] = "%s|%s" % [hud.toast_label.visible, int(hud.toast_label.modulate.a * 10)]
	var rj = _main.room_round_j
	if rj != null:
		cur["lixi"] = str(rj.lixi_up())
		cur["chapter"] = str(rj.chapter_up())
		cur["chip"] = str(rj.project_chip != null and rj.project_chip.visible)
	var ch := []
	for k in cur:
		if _tr_last.get(k, "") != cur[k]:
			ch.append("%s=%s" % [k, cur[k]])
	if not ch.is_empty():
		print("CHG %d %s" % [Engine.get_frames_drawn(), " ".join(ch)])
	_tr_last = cur

func _frames(n: int) -> void:
	for i in n:
		await process_frame

func _shot(name: String) -> void:
	await RenderingServer.frame_post_draw
	var img := root.get_texture().get_image()
	img.save_png(out.path_join(name))
	print("SHOT ", out.path_join(name), " ", img.get_size())

var pairs_total := 0
var _main
func _ov(name: String) -> void:
	await process_frame
	var bad: Array = UiOverlap.check(_main)
	if not bad.is_empty():
		pairs_total += bad.size()
		print("PAIRS ", tag, name, " ", bad)
		var names := []
		for b in bad:
			for part in str(b).split(" x "):
				names.append(part)
		for it in UiOverlap.collect(_main):
			if str(it[0]) in names:
				print("  PAIR_RECT ", it[0], " ", it[1])

var _hl
var shot_life := {}
func _s(name: String) -> void:
	await _ov(name)
	var file := "%s_%s%s.png" % [prefix, tag, name]
	if _main.room_round_f != null and _main.room_round_f.guest_bar != null and _main.room_round_f.guest_bar.is_visible_in_tree():
		print("BAR ", tag, name, " spot=", _main.room_round_f.bar_spot, " rect=", _main.room_round_f.guest_bar.get_global_rect(), " mode=", _main.room_round_f.bar_mode, " gr=", _main.room_guests.screen_rect(), " head=", _main.room_guests.head_point(), " focus=", _main.focus_rects(), " vs=", _main.room_round_f._view())
	if _hl != null:
		var lf: Dictionary = (_hl.life as Dictionary).duplicate(true)
		var sur = _main.room_surround
		var gw = sur.garden.weather if sur.garden != null else ""
		lf["_scene"] = {"weather": str(gw), "lighting": str(_main.room_ambient.lighting) if _main.room_ambient != null else ""}
		shot_life[file] = lf
	if movie:
		await _frames(60)
		return
	await _shot(file)

func _real_life() -> Dictionary:
	var d = JSON.parse_string(FileAccess.get_file_as_string(life_path)) if FileAccess.file_exists(life_path) else null
	if typeof(d) != TYPE_DICTIONARY:
		push_error("no real life json at " + life_path)
		return {}
	d["date"] = HomeClock.date_string()
	d["flags"] = (d.get("flags", {}) as Dictionary).merged({"camera_hint": true}, true)
	return d

func _check(name: String, c, hud: RoomHud) -> void:
	var r: Rect2
	if c is Rect2:
		r = c
	elif c == null or not (c as Control).is_visible_in_tree():
		return
	else:
		r = (c as Control).get_global_rect()
	if not r.has_area():
		return
	var vs: Vector2 = hud.root.get_viewport_rect().size
	if r.position.x < 0 or r.position.y < 0 or r.end.x > vs.x + 0.5 or r.end.y > vs.y + 0.5:
		overlaps += 1
		print("OVERFLOW ", tag, name, " ", r)

func _quiet(ctl, hud) -> void:
	if ctl.speech != null:
		ctl.speech.clear()
	_no_tip(hud)   # r13: the first-visit tip card is not part of these shots
	hud.toast("")
	await _frames(2)

## Nothing covering the scene: no bubble, toast, card, badge pop-up (the arbiter's season hold too).
func _clean(ctl, hud) -> void:
	await _quiet(ctl, hud)
	var rh = _main.room_round_h
	if rh.recap_up():
		rh.close_recap()
	if rh.goal_up():
		rh.goal_card.visible = false
	var rf = _main.room_round_f
	if rf.story_card_up():
		rf.story_card.visible = false
	await _frames(2)

## Camera close on a screen point (the tree, a window): the real close-up (UX P2 1), eased over
## IsoCamera.CLOSE_UP_EASE_S, centred on the point; [close_up_out] eases back.
var eases_seen := 0
func _zoom_on(at_fn: Callable, vs: Vector2, factor := IsoCamera.CLOSE_UP_MAX, keep_asa := true) -> void:
	var cam = _main.camera
	cam.companion = false
	var pt: Vector2 = at_fn.call()
	var e0: int = cam.close_up_eases
	cam.close_up_in(factor, pt, keep_asa, maxf(factor, IsoCamera.CLOSE_UP_MAX))
	cam.target_pos = cam.clamp_pos(cam.target_pos + (pt - vs * 0.5) / cam.target_zoom, cam.target_zoom)
	if keep_asa:
		cam.keep_follow_in_view()   # review round R UX P1-b: the capture's extra aim-above pan never crops Asa
	var z0: float = cam.zoom.x
	var mids := 0
	for i in 90:
		await process_frame
		if cam.easing() and absf(cam.zoom.x - z0) > 0.001 and absf(cam.zoom.x - cam.target_zoom) > 0.001:
			mids += 1
		if not cam.easing():
			break
	if cam.close_up_eases > e0 and mids > 0:
		eases_seen += 1
	print("CLOSEUP eased=%s mid_frames=%d zoom=%.3f->%.3f" % [str(cam.close_up_eases > e0), mids, z0, cam.zoom.x])
	await _frames(4)

## The screen point between the tray's centre and Asa's face (the top of her body box), pulled a little toward the
## tray so the tray stays the subject.
func _tray_face_aim(df) -> Vector2:
	var tc: Vector2 = df.tray_node.screen_rect().get_center()
	var fr: Array = _main.focus_rects()
	if fr.is_empty() or not (fr[0] as Rect2).has_area():
		return tc
	var ar: Rect2 = fr[0]
	var face := Vector2(ar.get_center().x, ar.position.y + ar.size.y * 0.2)
	return tc.lerp(face, 0.55)

## review round S UX P2 3: Asa's Tết line: the bubble keeps a gap above her head (hair included) and the thought badge
## is anchored to the bubble's corner, not floating off.
func _tet_line_checks(ctl) -> void:
	if ctl.speech == null or not ctl.speech.is_showing() or ctl.asa == null:
		_chk("tet_line_bubble_gap", false, "no Asa bubble showing for the Tết line")
		return
	var br: Rect2 = ctl.speech.bubble_rect()
	var hp: Vector2 = ctl.emote.anchor_screen()   # her head point on screen
	var fr: Array = _main.focus_rects()
	var gap := 1e9
	if not fr.is_empty():
		var ar: Rect2 = fr[0]
		var hair := minf(hp.y - ar.size.y * 0.26, ar.position.y)   # head_point is the head's centre: the hair tops it by ~26 % of her box
		var overlap_x: bool = br.end.x > ar.position.x and br.position.x < ar.end.x
		gap = hair - br.end.y if overlap_x else 1e9
	_chk("tet_line_bubble_gap", gap >= 6.0, "the bubble's bottom is %.1f px above her hair / head (need 6): bubble %s, head %s, body %s" % [gap, br, hp, fr[0] if not fr.is_empty() else Rect2()])
	var bd: Rect2 = ctl.emote.badge_rect() if ctl.emote != null else Rect2()
	if bd.has_area():
		var d := 0.0
		if not br.intersects(bd):
			d = maxf(maxf(bd.position.x - br.end.x, br.position.x - bd.end.x), maxf(bd.position.y - br.end.y, br.position.y - bd.end.y))
		# the badge box has ~10 px margin around the drawn circle: its drawn edge may be that far from the box
		_chk("tet_line_badge_anchored", d <= 8.0 or str(ctl.emote.side) != "bubble_above" and str(ctl.emote.side) != "bubble_right" and str(ctl.emote.side) != "bubble_left", "badge side '%s', %.1f px from the bubble (box %s, bubble %s)" % [ctl.emote.side, d, bd, br])

## Screen point of ornament slot [i] on the tree.
func _ornament_point(df, i: int) -> Vector2:
	if df.tree_node == null or i < 0 or i >= RoomXmasArt.ORNAMENT_BOXES.size():
		return df.tree_screen_rect().get_center()
	var o := -RoomXmasArt.TREE_ANCHOR - Vector2(0, RoomXmasArt.FLOOR_LIFT)
	var bc: Vector2 = o + (RoomXmasArt.ORNAMENT_BOXES[i] as Rect2).get_center()
	return df.tree_node.get_global_transform_with_canvas() * bc

func _zoom_out() -> void:
	_main.camera.close_up_out()
	await _frames(30)

func _guest_out(g) -> void:
	g.leave()
	for i in 200:
		g.step(0.05)

# ---------------------------------------------------------------- r13: pixel proofs on the capture
var players_path := "/workspace/asahome-int-preview/r13/r13_players_kotlin.json"
var pixel_ok := 0
var pixel_fail := 0
var checks_fail := 0
func _grab() -> Image:
	await RenderingServer.frame_post_draw
	return root.get_texture().get_image()

## A canvas rect (viewport coords) in the captured image's pixels.
func _px(r: Rect2, img: Image) -> Rect2i:
	var k: Vector2 = Vector2(img.get_size()) / root.get_visible_rect().size
	var a := Vector2i((r.position * k).floor())
	var b := Vector2i((r.end * k).ceil())
	return Rect2i(a, b - a).intersection(Rect2i(Vector2i.ZERO, img.get_size()))

func _cdist(a: Color, b: Color) -> float:
	return absf(a.r - b.r) + absf(a.g - b.g) + absf(a.b - b.b)

## [changed pixels, mean colour distance over them] between two frames inside [r].
func _diff(a: Image, b: Image, r: Rect2i, thr := 0.12) -> Array:
	var n := 0
	var sum := 0.0
	for y in range(r.position.y, r.end.y):
		for x in range(r.position.x, r.end.x):
			var d := _cdist(a.get_pixel(x, y), b.get_pixel(x, y))
			if d > thr:
				n += 1
				sum += d
	return [n, sum / maxf(1.0, float(n))]

func _pix(name: String, ok: bool, detail: String) -> void:
	print("%s_PIXEL %s%s %s %s" % [prefix.to_upper(), tag, name, "ok" if ok else "FAIL", detail])
	if ok:
		pixel_ok += 1
	else:
		pixel_fail += 1

func _chk(name: String, ok: bool, detail: String) -> void:
	print("%s_CHECK %s%s %s %s" % [prefix.to_upper(), tag, name, "ok" if ok else "FAIL", detail])
	if not ok:
		checks_fail += 1

## Pixels per canvas px squared (thresholds scale with the capture size).
func _k2(img: Image) -> float:
	var k: Vector2 = Vector2(img.get_size()) / root.get_visible_rect().size
	return k.x * k.y

## Frame A (as is) vs frame B (after [off] hides the thing), the tree paused so nothing else moves.
func _ab(off: Callable, on: Callable, redraw: Array, still: Array = []) -> Array:
	# main runs PROCESS_MODE_ALWAYS: the play card / room prop / guest are stopped by hand
	for n in still:
		if n != null and is_instance_valid(n):
			n.set_process(false)
	paused = true
	await _frames(2)
	var a := await _grab()
	await _frames(1)
	noise_img = await _grab()   # the control: the same paused frame again (anything still moving)
	off.call()
	for n in redraw:
		if n != null and is_instance_valid(n) and n.has_method("queue_redraw"):
			n.queue_redraw()
	await _frames(2)
	var b := await _grab()
	on.call()
	for n in redraw:
		if n != null and is_instance_valid(n) and n.has_method("queue_redraw"):
			n.queue_redraw()
	await _frames(1)
	paused = false
	for n in still:
		if n != null and is_instance_valid(n):
			n.set_process(true)
	return [a, b]

var noise_img: Image
## Changed pixels between a and b in r, minus those that also change with nothing changed (a vs the control).
func _diff_net(a: Image, b: Image, r: Rect2i) -> Array:
	var d := _diff(a, b, r)
	var n := _diff(a, noise_img, r) if noise_img != null else [0, 0.0]
	return [maxi(0, int(d[0]) - int(n[0])), d[1], int(n[0])]

func _no_tip(hud) -> void:
	for i in 6:
		if not hud.tip_panel.visible:
			break
		hud._on_tip_got()
	hud.tip_panel.visible = false

## Height in captured pixels of one text line of [l] (the rows that change when its text hides).
func _glyph_h(l: Label) -> int:
	if l == null or not l.is_visible_in_tree():
		return 0
	var r: Rect2 = l.get_global_rect()
	var ab: Array = await _ab(func(): l.self_modulate.a = 0.0, func(): l.self_modulate.a = 1.0, [l])
	var pr := _px(r, ab[0])
	var rows: Array = []
	for y in range(pr.position.y, pr.end.y):
		var hit := false
		for x in range(pr.position.x, pr.end.x, 2):
			if _cdist(ab[0].get_pixel(x, y), ab[1].get_pixel(x, y)) > 0.2:
				hit = true
				break
		rows.append(hit)
	# the first run of changed rows = the first line (ascender to descender)
	var best := 0
	var run := 0
	for h in rows:
		run = run + 1 if h else 0
		best = maxi(best, run)
		if not h and best > 0:
			break
	return best

func _players() -> Dictionary:
	var d = JSON.parse_string(FileAccess.get_file_as_string(players_path)) if FileAccess.file_exists(players_path) else null
	return d if typeof(d) == TYPE_DICTIONARY else {}

func _with_project(hl, pj: Dictionary) -> void:
	var lf: Dictionary = (hl.life as Dictionary).duplicate(true)
	lf["project"] = pj
	hl.apply(lf)

## r13 P1 1 / 3 / 4: an evening open in a work hour: Kotlin's live slot, Asa goes to the prop, the
## status line says what she does; the prop proven readable on the frame.
var saved_tet: Dictionary = {}
func _live_work(main, ctl, hud, rj, hl) -> void:
	var pl := _players()
	var ev: Dictionary = pl.get("evening", {})
	var mid: Dictionary = (ev.get("mid", {}) as Dictionary).duplicate(true)
	if mid.is_empty():
		_chk("live_work", false, "no r13_players_kotlin.json at " + players_path)
		return
	_no_tip(hud)
	# the evening open is before the lì xì moment (the Tết section shows it): no envelope card yet
	var lt: Dictionary = (hl.life as Dictionary).duplicate(true)
	if lt.get("tet") is Dictionary:
		saved_tet = (lt["tet"] as Dictionary).duplicate(true)
		lt["tet"]["lixiOpen"] = false
		hl.apply(lt)
		if rj.lixi_up():
			rj.lixi_card.visible = false
		main.overlay.want("lixi", false)
		main.overlay.release("lixi")
		await _frames(4)
	# round O: the evening's work hour comes from Kotlin's hours (19 now; it was 20)
	var live_h := int((mid.get("hours", [20]) as Array).back()) if mid.get("hours") is Array and not (mid["hours"] as Array).is_empty() else 20
	mid["liveSlot"] = live_h
	mid["worked"] = []
	rj.worked_slots = {}
	ctl.clock_hour = live_h
	var w0: int = rj.work_sessions
	rj.away_shown = ""
	_with_project(hl, mid)
	await _frames(8)
	# the evening open: Kotlin credited the slots passed while away; Asa says so (the away line)
	var away_line := str(mid.get("awayLine", ""))
	_chk("away_line", ctl.speech.is_showing() and rj.away_said == away_line and away_line != "", "bubble showing=%s away line '%s'" % [ctl.speech.is_showing(), rj.away_said])
	await _s("evening_open")
	if not movie and ctl.speech.is_showing():
		var br: Rect2 = ctl.speech.bubble_rect()
		var sp: Node = ctl.speech
		var abx: Array = await _ab(func(): sp.visible = false, func(): sp.visible = true, [sp], [sp])
		var dx: Array = _diff_net(abx[0], abx[1], _px(br, abx[0]))
		_pix("away_line", dx[0] >= 300.0 * _k2(abx[0]), "away bubble pixels %d (noise %d) at %s" % [dx[0], dx[2], br])
	for i in 720:
		if rj.work_sessions > w0:
			break
		await process_frame
	for i in 240:
		if ctl.asa.interaction_placement() != "" and not ctl.asa.is_walking():
			break
		await process_frame
	await _frames(40)
	_no_tip(hud)
	print("LIVEWORK pid=%s at=%s walking=%s tile=%s prop=%s" % [rj._work_pid, ctl.asa.interaction_placement(), ctl.asa.is_walking(), ctl.asa.tile, str(rj.project.get("prop", ""))])
	print("LIVEWORK_DBG2 away=%s slot=%s sessions=%d maybe=%s" % [str(ctl.away), "%s|%d" % [HomeClock.date_string(), int(ctl.get("clock_hour"))], rj.work_sessions, str(rj.maybe_work())])
	print("LIVEWORK_DBG free=%s guest='%s' live_pending=%s age=%.1f work_t=%.1f hours=%s hour=%d worked=%s forced=%s r2busy=%s" % [rj._free_to_work(), str(main.room_guests.kind), rj._live_pending, rj._live_age, rj._work_t, str(rj.project.get("hours")), ctl.clock_hour, str(rj.worked_slots), rj._forced_pending, str(main.room_r2.is_busy())])
	var st: String = hud.status_label.text if hud.status_label != null else ""
	var want: String = rj.project_status()
	_chk("live_work", rj.work_sessions > w0 and want != "" and st.find(want) >= 0, "live session %d->%d, status '%s' (project '%s')" % [w0, rj.work_sessions, st, want])
	await _s("project_live_work")
	if OS.get_environment("ASAHOME_CAP_STOP") == "live_work":
		quit()
	if not movie and rj.project_prop != null and is_instance_valid(rj.project_prop):
		var pp: Node2D = rj.project_prop
		var xf: Transform2D = pp.get_global_transform_with_canvas()
		var r := Rect2(xf * Vector2(-34 * ProjectProp.READ_SCALE, -40 * ProjectProp.READ_SCALE), xf.basis_xform(Vector2(68, 52) * ProjectProp.READ_SCALE))
		var ab: Array = await _ab(func(): pp.visible = false, func(): pp.visible = true, [pp])
		var img: Image = ab[0]
		var d: Array = _diff_net(ab[0], ab[1], _px(r.abs(), img))
		var need := 250.0 * _k2(img)
		_pix("prop_visible", d[0] >= need and d[1] >= 0.35, "prop pixels %d (need %.0f, control noise %d), contrast vs what is behind %.2f (need 0.35), rect %s" % [d[0], need, d[2], d[1], r.abs()])
		var sr: Rect2 = hud.status_bar.get_global_rect() if hud.status_bar != null else Rect2()
		var lab: Label = hud.status_label
		var ab2: Array = await _ab(func(): lab.visible = false, func(): lab.visible = true, [lab])
		var d2: Array = _diff_net(ab2[0], ab2[1], _px(sr, ab2[0]))
		_pix("status_line", d2[0] >= 80.0 * _k2(img), "status text pixels %d (control noise %d) on the strip %s ('%s')" % [d2[0], d2[2], sr, st])

## r13 UX 1: the sky / light ease (no snap): the sky pixels that change most from dusk to day are,
## half-way, between the two ends (not at either).
func _ease_to_day(main) -> void:
	var sky: RoomSky = main.room_surround.sky
	var a := await _grab()
	main._take_ambient({"clockHour": 15, "lighting": "DAY"})
	if movie:
		await _frames(30)
		return
	for i in 120:
		if sky._pal_t >= 0.35:
			break
		await process_frame
	# round O: the half-way frame is held still (a loaded box's long frames carried t to 0.63 and
	# the grab landed near the end): time stands while it is grabbed, then runs on
	var mt: float = sky._pal_t
	Engine.time_scale = 0.0
	await _frames(2)
	var m := await _grab()
	Engine.time_scale = 1.0
	for i in 120:
		if sky._pal_t >= 1.0 and not (main.room_ambient._overlay_tw != null and main.room_ambient._overlay_tw.is_running()):
			break
		await process_frame
	await _frames(4)
	var e := await _grab()
	# the 40 sky / garden samples with the largest dusk -> day change (a grid over the frame)
	var pts: Array = []
	var w := a.get_width()
	var h := a.get_height()
	for gy in range(1, 20):
		for gx in range(1, 40):
			var p := Vector2i(gx * w / 40, gy * h / 20)
			pts.append([_cdist(a.get_pixelv(p), e.get_pixelv(p)), p])
	pts.sort_custom(func(x, y): return x[0] > y[0])
	var between := 0
	var n := 0
	for q in pts.slice(0, 40):
		if q[0] < 0.06:
			continue
		n += 1
		var ca := a.get_pixelv(q[1])
		var cm := m.get_pixelv(q[1])
		var ce := e.get_pixelv(q[1])
		if _cdist(ca, cm) > 0.01 and _cdist(cm, ce) > 0.01 and _cdist(ca, cm) + _cdist(cm, ce) <= q[0] * 1.35:
			between += 1
	var top: Array = pts[0] if not pts.is_empty() else [0.0, Vector2i.ZERO]
	_pix("sky_ease", n >= 10 and between >= n * 0.7, "half-way (t=%.2f) %d of %d changing samples lie between dusk and day (largest change %.2f at %s: %s -> %s -> %s), fades %d" % [mt, between, n, top[0], top[1], a.get_pixelv(top[1]), m.get_pixelv(top[1]), e.get_pixelv(top[1]), sky.fades])

## r13 P1 2: the project finishing for each habit (the done snapshot from Kotlin), at that hour.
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
		done["done"] = false
		done["stage"] = 4
		_with_project(hl, done)
		await _frames(4)
		done["done"] = true
		done["stage"] = int(done.get("stages", 5))
		_with_project(hl, done)
		hl.result.emit({"accepted": true, "kind": "project_work", "project": "done", "line": ""})
		await _frames(24)
		_no_tip(hud)
		var chip = rj.project_chip
		print("DONECHIP visible=%s chip_t=%.2f hidden=%s" % [str(chip.visible) if chip != null else "-", rj._chip_t, main.bubbles_hidden()])
		var stage_t: String = (chip.get_node("Box/Stage") as Label).text if chip != null and is_instance_valid(chip) else ""
		print("PLAYER %s hour=%d days=%d points=%s stage=%s keepsake=%s" % [name, h, int(e.get("days", 0)), str(done.get("points", "")), stage_t, str(done.get("keepsake", ""))])
		_chk("project_done_" + name, chip != null and chip.visible and stage_t.find("5/5") >= 0 and int(e.get("days", 99)) <= 28, "done in %d days at %02d:05, chip '%s'" % [int(e.get("days", 0)), h, stage_t])
		await _s("project_done_" + name)
		await _quiet(ctl, hud)
	main._take_ambient({"clockHour": 15, "lighting": "DAY"})
	await _frames(20)

## r13 P1 5: each twist on the card and in the room, proven by a with / without-marks diff.
func _twists(main, ctl, hud, rf, g) -> void:
	for spec in [["cat", 2, "cat_r2_beat2"], ["cat", 3, "cat_r3_fake"], ["rabbit", 2, "rabbit_r2_beat2"], ["rabbit", 3, "rabbit_r3_fake"], ["bird", 2, "bird_r2_notes4"], ["bird", 3, "bird_r3_tempo"]]:
		var k: String = spec[0]
		if rf.play_up():
			rf.play._finish()
		rf._guest_done = {}
		g.phase = "idle"
		g.arrive(k)
		await _frames(100)
		g.phase = "stay"
		g._t = 0.0
		g._stay = 90.0
		if rf.name_prompt_up():
			rf.submit_name("Bé")
		while hud.tip_panel.visible:
			hud._on_tip_got()
		await _quiet(ctl, hud)
		_spawn_check(main, g, k)
		rf._stay_key = "r13twist|%s|%d" % [k, spec[1]]
		rf._play_stay = rf._stay_key
		rf.play_round = int(spec[1])
		if not rf.play_with_guest():
			_chk("twist_" + spec[2], false, "play did not start for " + k)
			continue
		for i in 150:
			if not rf.play.hold:
				break
			await process_frame
		rf.place_play()
		var p: GuestPlay = rf.play
		var at := 0.0
		var kind_t := str(spec[2]).get_slice("_", 2)
		match kind_t:
			"beat2":
				at = p.land2_s - 0.12
			"fake":
				at = p.fake_s
			"notes4":
				at = 0.3
			"tempo":
				at = p.shift_at + p.beat2_s * 0.1
		p.tick(at - p.t)
		await _frames(2)
		print("TWIST %s %s twist=%s t=%.2f notes=%d beat2=%d dips=%d tempo=%d" % [k, spec[2], p.twist, p.t, p.notes_drawn, p.beat2_drawn, p.fake_dips_drawn, p.tempo_drawn])
		await _s("twist_" + str(spec[2]))
		if not movie:
			var prop = rf.get("play_prop")
			var nodes: Array = [p.gauge]
			if prop != null and is_instance_valid(prop):
				nodes.append(prop)
			p.t = at   # round N: back to the twist's moment (the shot's frames ran past the 0.25 s fake ring)
			p.gauge.queue_redraw()
			var ab: Array = await _ab(func(): p.marks = false, func(): p.marks = true, nodes, nodes + [p, g, _main.room_round_f])
			var img: Image = ab[0]
			var dc: Array = _diff_net(ab[0], ab[1], _px(p.get_global_rect(), img))
			var room_r: Rect2 = g.screen_rect().grow(ScreenLayout.dp(40))
			var dr: Array = _diff_net(ab[0], ab[1], _px(room_r, img))
			var need := 40.0 * _k2(img)
			var room_need := need if kind_t in ["beat2", "fake"] else 0.0
			_pix("twist_" + str(spec[2]), dc[0] >= need and dc[1] >= 0.3 and dr[0] >= room_need,
				"card pixels %d (need %.0f, contrast %.2f, noise %d), room pixels %d (need %.0f, contrast %.2f, noise %d)" % [dc[0], need, dc[1], dc[2], dr[0], room_need, dr[1], dr[2]])
		if rf.play_up() and is_instance_valid(rf.play):
			rf.play._finish()
		await _frames(30)
		_guest_out(g)
		await _quiet(ctl, hud)
	rf.play_round = 1
	g.phase = "idle"

## r13 UX 4: the guest's tile is off the wall rows and the door; its drawn box clear of the door.
func _spawn_check(main, g, k: String) -> void:
	var tl: Vector2i = g.spot_tile
	var gr: Rect2 = g.body_rect()   # the drawn body (screen_rect is padded by a third)
	var near_door := false
	for dt in main.room.door_tiles():
		near_door = near_door or (absi(tl.x - dt.x) <= 1 and absi(tl.y - dt.y) <= 1)
	var on_furn: bool = str(g.nap_on) in ["bed", "seat"]   # napping on the bed / sofa, not the floor
	var hit := false
	for d in main.room.door_screen_rects():
		var leaf := Rect2(d.position, Vector2(d.size.x, d.size.y * 140.0 / 204.0))   # the door leaf on the wall
		if leaf.intersects(gr):
			hit = true
	_chk("spawn_" + k, (on_furn or (tl.x >= 1 and tl.y >= 1)) and not near_door and not hit, "%s at tile %s%s (door %s), guest box %s clear of the door: %s" % [k, tl, " on the " + str(g.nap_on) if on_furn else "", main.room.door_tiles(), gr, not hit])

func _guest_spawn_shot(main, ctl, hud, g) -> void:
	g.phase = "idle"
	g.arrive("puppy")
	for i in 900:   # it walks in through the door first; the shot is where it settles
		if g.phase == "stay":
			break
		await process_frame
	if g.phase != "stay":
		g.phase = "stay"
		g.pos = g._to
	g._t = 0.0
	g._stay = 60.0
	await _frames(20)
	await _quiet(ctl, hud)
	_spawn_check(main, g, "puppy_shot")
	await _s("guest_spawn_puppy")
	if not movie:
		var gr: Rect2 = g.screen_rect()
		print("SPAWN puppy phase=%s tile=%s body=%s" % [g.phase, g.spot_tile, g.body_rect()])
		var ab: Array = await _ab(func(): g.draw_off = true, func(): g.draw_off = false, [g], [g])
		var d: Array = _diff_net(ab[0], ab[1], _px(gr, ab[0]))
		var door_px := 0
		for dr in main.room.door_screen_rects():
			# the door leaf on the wall (the rect's upper 140 of 204 px; its lower part is the floor tile)
			var leaf := Rect2(dr.position, Vector2(dr.size.x, dr.size.y * 140.0 / 204.0))
			door_px += int(_diff_net(ab[0], ab[1], _px(leaf, ab[0]))[0])
		_pix("guest_spawn_off_door", d[0] >= 300.0 * _k2(ab[0]) and door_px <= 20.0 * _k2(ab[0]), "puppy pixels %d in %s, puppy pixels over the door leaf %d (max %.0f: 20 at 1600 px wide)" % [d[0], gr, door_px, 20.0 * _k2(ab[0])])
	_guest_out(g)
	g.phase = "idle"
	await _frames(6)

## r13 UX 10: the cat naps on the bed; the More panel keeps off it.
func _more_off_cat(main, ctl, hud, g) -> void:
	var bed := false
	for sd in 16:
		g._nap_seed = sd
		g.inside_tile("cat")
		if g.nap_on == "bed":
			bed = true
			break
	g.phase = "idle"
	g.arrive("cat")
	g.phase = "stay"
	g.pos = g._to
	g._t = 0.0
	g._stay = 60.0
	await _frames(30)
	await _quiet(ctl, hud)
	hud.set_dock_expanded(false)
	hud.set_more_open(true)
	await _frames(8)
	var mr: Rect2 = hud.more_panel.get_global_rect()
	var gr: Rect2 = g.body_rect()   # round N: the visible body (as UiOverlap), the strip cell is padded
	_chk("more_off_cat", not mr.intersects(gr), "cat on the bed=%s guest %s, More panel %s (moved %s)" % [bed, gr, mr, hud.more_moved])
	await _s("more_panel_cat_bed")
	hud.set_more_open(false)
	hud.set_dock_expanded(true)
	_guest_out(g)
	g.phase = "idle"
	await _frames(6)

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
		elif a.begins_with("--cpd="):
			cpd = float(a.substr(6))
		elif a.begins_with("--life="):
			life_path = a.substr(7)
		elif a == "--movie":
			movie = true
		elif a.begins_with("--only="):
			only = a.substr(7)
		elif a.begins_with("--x="):
			xonly = a.substr(4)
		elif a == "--trace":
			trace = true
		elif a == "--nostretch":
			nostretch = true
		elif a.begins_with("--players="):
			players_path = a.substr(10)
		elif a.begins_with("--tag="):
			tag = a.substr(6)
	if nostretch:
		root.content_scale_mode = Window.CONTENT_SCALE_MODE_DISABLED
		await process_frame
	var vs: Vector2 = root.get_visible_rect().size
	if tag == "" and not is_equal_approx(cpd, 1.65):
		tag = "cpd%d_" % int(round(cpd * 100))
	DirAccess.make_dir_recursive_absolute(out)
	RoomHud.preview_release = true
	ScreenLayout.forced_cpd = cpd
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	_main = main
	await process_frame
	host = load("res://tests/capture_host.gd").new()
	main.client.attach(host)
	if trace:
		process_frame.connect(_trace_tick)
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin", "coins": 240, "soundEnabled": false}})
	var hud: RoomHud = main.room_hud
	hud._finish_tips()
	var life := _real_life()
	var p: Dictionary = DemoScene.starter(971)
	p["clockHour"] = 20   # r13: the evening open (20:05, dusk light, a project work hour)
	p["lighting"] = "DUSK"
	p["scheduleSlot"] = "EVENING"
	p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 3, "y": 4}, "facing": "S"}
	life["weather"] = "clear"
	p["life"] = life
	p["lifeRev"] = 1
	main.handle_message({"v": 1, "id": "s1", "type": "scene.load", "payload": p})
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	var r2: RoomR2 = main.room_r2
	r2.away_shown = true
	r2.return_shown = true
	r2.proposals_made = 2
	var comp: RoomCompanion = main.room_companion
	comp.mood_offer = false
	var g: RoomGuests = main.room_guests
	var rf: RoomRoundF = main.room_round_f
	var df: RoomDecorF = main.room_decor_f
	g.eager = false
	g._wait = 9999.0
	g.leave()
	main.room_surround.set_weather("clear")
	await _frames(40)
	comp.close()
	await _quiet(ctl, hud)
	print("VIEW ", vs, " cpd ", cpd, " nostretch ", nostretch)
	var rj: RoomRoundJ = main.room_round_j
	var hl = main.home_life
	_hl = hl
	main.enter_companion_view(true)
	await _frames(20)
	await _clean(ctl, hud)
	if _want("early"):
		await _live_work(main, ctl, hud, rj, hl)
		ctl.asa.clear_oneshot()
		await _clean(ctl, hud)
		await _ease_to_day(main)
		if not saved_tet.is_empty():
			var lt2: Dictionary = (hl.life as Dictionary).duplicate(true)
			lt2["tet"] = saved_tet
			hl.apply(lt2)
		await _frames(20)
		await _clean(ctl, hud)
		await _s("home_tet")
		# 1. Tết: the room dressed (tray + vase + lanterns), the tray up close
		main.camera.enter_overview()
		await _frames(30)
		await _clean(ctl, hud)
		print("TET tray=%s fruits=%d vase=%s lanterns=%s" % [str(df.tray_node != null), df.tray_node.fruits.size() if df.tray_node != null else -1, str(df.vase_cell), str(df.sprite_mode)])
		await _s("tet_overview")
		if df.tray_node != null:
			# review round S UX P1-2: aim between the tray and Asa's face (not at the tray alone), so the tray stays >= 20 % of
			# the width and her face / upper body are in the view, off the HUD; the work sparkle is off for the shot
			await _zoom_on(func(): return _tray_face_aim(df), vs, TRAY_ZOOM, false)
			if ctl.emote != null:
				ctl.emote.clear()
				ctl.emote.ambient = ""
			await _clean(ctl, hud)
			await _s("tet_tray_close")
			await _zoom_out()
			# r13 UX 11: the lì xì card in a close-up keeps off Asa (and the tray)
			await _zoom_on(func(): return df.tray_node.screen_rect().get_center(), vs, LIXI_CLOSE_ZOOM, false)
			await _clean(ctl, hud)
			main.overlay.release("lixi")
			if rj.show_lixi():
				await _frames(30)
				var fr: Array = main.focus_rects()
				var cr: Rect2 = rj.lixi_card.get_global_rect()
				var tr2: Rect2 = df.tray_node.screen_rect()
				_chk("lixi_close_off_asa", not fr.is_empty() and not cr.intersects(fr[0]) and not cr.intersects(tr2), "card %s, Asa %s, tray %s" % [cr, fr[0] if not fr.is_empty() else Rect2(), tr2])
				await _s("tet_lixi_close")
				rj.lixi_card.visible = false
				main.overlay.want("lixi", false)
				main.overlay.release("lixi")
			await _zoom_out()
		main.enter_companion_view(true)
		await _frames(20)
		await _clean(ctl, hud)
		# Asa's Tết line
		rj._said_day = ""
		rj._tick_tet_line()
		await _frames(20)
		_tet_line_checks(ctl)
		await _s("tet_line")
		await _quiet(ctl, hud)
		# mùng 1: the lì xì, then the Tết chapter and its choice
		if rj.show_lixi():
			await _frames(10)
			# r13 UX 2: a toast while the card is up waits (hidden), shows after
			hud.toast("Asa nhận được lời chúc Tết")
			await _frames(4)
			_chk("toast_held", not hud.toast_label.visible and hud.pending_toasts().has("Asa nhận được lời chúc Tết"), "toast visible=%s pending=%s" % [hud.toast_label.visible, hud.pending_toasts()])
			await _s("tet_lixi")
			var row = rj.lixi_card.find_child("Envelope1", true, false)
			if row is Button:
				(row as Button).pressed.emit()
			await _frames(10)
			# the capture has no Kotlin: its answer to LOCAL_SET tet lixi (AsaHomeLifeRoundJ shapes)
			var ch: Dictionary = (hl.life.get("tet", {}) as Dictionary).get("chapter", {})
			hl.result.emit({"accepted": true, "kind": "tet_lixi", "coins": 42, "big": true, "line": "Cá chép hoá rồng!", "story": [str(ch.get("title", "")), str(ch.get("text", ""))]})
			await _frames(30)
		for i in 60:
			if rj.chapter_up():
				break
			await process_frame
		if rj.chapter_up():
			await _frames(6)
			await _s("tet_chapter")
			var opt = rj.chapter_card.find_child("TetOption0", true, false)
			if opt is Button:
				(opt as Button).pressed.emit()
			await _frames(30)
		main.overlay.release("lixi")
		# r13 UX 2: the held toast comes out once the cards are gone
		if ctl.speech != null:
			ctl.speech.clear()
		# (a guest arrival toast queued in between may show first: wait for ours behind it)
		for i in 900:
			if hud.toast_label.visible and hud.toast_label.text == "Asa nhận được lời chúc Tết":
				break
			await process_frame
		_chk("toast_after_card", hud.toast_label.visible and hud.toast_label.text == "Asa nhận được lời chúc Tết" and not main.card_up(), "toast '%s' visible=%s card_up=%s pending=%s blocked=%s" % [hud.toast_label.text, hud.toast_label.visible, main.card_up(), hud.pending_toasts(), hud._toast_blocked()])
		if hud.toast_label.visible:
			await _s("toast_after_card")
			if not movie:
				var tl: Label = hud.toast_label
				var tr: Rect2 = tl.get_global_rect()
				var abt: Array = await _ab(func(): tl.modulate.a = 0.0, func(): tl.modulate.a = 1.0, [tl], [hud])
				var dt: Array = _diff_net(abt[0], abt[1], _px(tr, abt[0]))
				_pix("toast_after_card", dt[0] >= 200.0 * _k2(abt[0]), "toast pixels %d (noise %d) at %s" % [dt[0], dt[2], tr])
		await _clean(ctl, hud)
		# 2. Asa's monthly project: the stage chip, then a work session (prop + pose + emote)
		if rj.show_project_chip(4.0):
			await _frames(10)
			await _s("project_chip")
		if rj.maybe_work(true):
			await _frames(40)
			await _s("project_work")
		await _frames(60)
		ctl.asa.clear_oneshot()
		await _clean(ctl, hud)
		await _players_finish(main, ctl, hud, rj, hl)
		await _clean(ctl, hud)
		# 3. guest play in the room: the cat's ribbon, the puppy's ball, the bird's hop + the gauge
		for k in ["cat", "puppy", "bird"]:
			if rf.play_up():
				rf.play._finish()
			rf._guest_done = {}
			rf._stay_key = ""
			g.phase = "idle"
			g.arrive(k)
			await _frames(100)
			g.phase = "stay"
			g._t = 0.0
			g._stay = 90.0
			if rf.name_prompt_up():
				rf.submit_name("Bé")
			while hud.tip_panel.visible:
				hud._on_tip_got()
			await _quiet(ctl, hud)
			if k == "cat":
				# the guest bar with the hand-drawn icons; "sit" already used -> that chip fades to 0.45
				rf._guest_done = {"sit": true}
				await _frames(20)
				if rf.guest_bar.visible:
					var spc := UiBars.screen_per_canvas(rf.guest_bar)
					for b in rf.guest_bar.get_node("Treats").get_children() + rf.guest_bar.get_node("Acts").get_children():
						var ic = b.get_node_or_null("Icon")
						if ic is TextureRect:
							print("ICON %s screen=%.1fpx tex=%dpx a=%.2f" % [ic.get_meta("icon_id"), ic.size.y * spc, (ic as TextureRect).texture.get_height(), b.modulate.a])
					var r := rf.guest_bar.get_global_rect()
					print("BAR rect_screen=%s" % [Rect2(r.position * spc, r.size * spc)])
					await _s("guest_bar")
				rf._guest_done = {}
				await _frames(4)
			if rf.play_with_guest():
				# round L: no forced hold release; the play waits for (or sync-loads) the guest's strip itself
				for i in 150:
					if not rf.play.hold:
						break
					await process_frame
				rf.place_play()
				rf.play.tick(rf.play.land_s - 0.05)
				await _frames(6)
				await _frames(2)
				print("PLAYVIS %s visible=%s draw=%s sync=%d" % [k, g.sprite_visible(), g.last_draw, rf.play_sync_loads])
				if not g.sprite_visible():
					invisible += 1
				await _s("play_%s" % k)
				if rf.play_up() and is_instance_valid(rf.play):
					rf.play._finish()
			await _frames(30)
			_guest_out(g)
			await _quiet(ctl, hud)
		g.phase = "idle"
		await _twists(main, ctl, hud, rf, g)
		await _guest_spawn_shot(main, ctl, hud, g)
		main.enter_companion_view(true)
		await _frames(20)
	if _want("xmas"):
		# 4. Christmas (the r8 Kotlin xmas block): the tree close-up framed low, chips stepped aside, a pop
		var xl = JSON.parse_string(FileAccess.get_file_as_string(xmas_life_path)) if FileAccess.file_exists(xmas_life_path) else null
		if xl is Dictionary and (xl as Dictionary).get("xmas") is Dictionary:
			var lx: Dictionary = hl.life.duplicate(true)
			lx["event"] = (xl as Dictionary).get("event", {"decor": "xmas"})
			lx["xmas"] = xl["xmas"]
			lx.erase("tet")
			hl.apply(lx)
			df.relayout()
			await _frames(30)
			main.camera.enter_overview()
			await _frames(30)
			await _clean(ctl, hud)
			await _s("xmas_overview")
			# frame the tree lower: aim above its centre so the star sits well under the top chips
			await _zoom_on(func(): var r: Rect2 = df.tree_screen_rect(); return r.get_center() - Vector2(0, r.size.y * 0.28), vs)
			await _clean(ctl, hud)
			await _frames(20)
			var trr: Rect2 = df.tree_screen_rect()
			var chip_r: Rect2 = hud.tasks_chip.get_global_rect() if hud.tasks_chip != null and hud.tasks_chip.visible and hud.tasks_chip.modulate.a > 0.1 else Rect2()
			print("XMAS_CLOSE tree_top=%.0f chips_hidden=%s chip=%s" % [trr.position.y, str(hud.chips_zoom_hidden), str(chip_r)])
			await _s("xmas_close")
			# review round S UX P2 4: the pop is its own shot: a tighter close-up on the slot of today's ornament
			# (zoomed in BEFORE the tap: the pop lasts 0.35 s), the tap, and the frame at the middle of the pop (the ornament
			# at its biggest, the sparkle out). xmas_close stays the whole tree.
			var slot_i: int = df.shown_ornaments()
			var z_tree: float = _main.camera.target_zoom
			await _zoom_on(func(): return _ornament_point(df, slot_i), vs, 2.4, false)
			await _clean(ctl, hud)
			var z_pop: float = _main.camera.target_zoom
			var pops0: int = df.tree_node.pops if df.tree_node != null else 0
			df.hang_today()
			await _frames(5)
			_chk("xmas_pop_distinct", z_pop >= z_tree * 1.3 and df.tree_node != null and df.tree_node.pops > pops0, "the pop shot is a tighter close-up (zoom %.2f vs the tree's %.2f) taken mid-pop (pop frames %d -> %d)" % [z_pop, z_tree, pops0, df.tree_node.pops if df.tree_node != null else -1])
			await _s("xmas_hang_pop")
			await _zoom_out()
			await _zoom_out()
			await _frames(30)
			main.camera.enter_overview()
			await _frames(20)
			var lt: Dictionary = hl.life.duplicate(true)
			lt["event"] = {"decor": ""}
			lt.erase("xmas")
			hl.apply(lt)
			df.relayout()
			await _frames(10)
		await _quiet(ctl, hud)
	if _want("rain"):
		# 5. rain: grey outside only, the room warm with the lamps on, longer streaks; the window v2
		main.room_surround.set_weather("rain")
		main.room_surround._sync_rain()
		await _frames(50)
		main.room_surround.sky.rain_k = 1.0
		await _clean(ctl, hud)
		print("RAIN washes=%d tint=%s lamps=%s" % [main.room_surround.garden.rain_washes, str(main.room_ambient.overlay.color), str(main.room_ambient.lamps_lit())])
		main.camera.enter_overview()
		await _frames(20)
		await _s("rain_overview")
		main.enter_companion_view(true)
		await _frames(30)
		await _clean(ctl, hud)
		await _s("rain_room")
		main.room_surround.set_weather("clear")
		main.room_surround._sync_rain()
		main.room_surround.sky.rain_k = 0.0
		await _frames(20)
	if _want("night"):
		# 6. night: the lamp's pool falls off, the moon clear of Sắp xếp
		main._take_ambient({"clockHour": 22, "lighting": "NIGHT"})
		await _frames(30)
		main.camera.enter_overview()
		await _frames(20)
		await _clean(ctl, hud)
		print("NIGHT moon_spot=%d" % main.room_surround.sky.moon_spot)
		await _s("night_overview")
		main.enter_companion_view(true)
		main._take_ambient({"clockHour": 15, "lighting": "DAY"})
		await _frames(20)
		await _quiet(ctl, hud)
		# 6b. tea: the hand-drawn tea card + saucer (UiBars)
		ctl.asa.stop()
		r2.begin_micro("tea")
		ctl.do_care("tea")
		for i in 240:
			if ctl.tea_arrivals > 0:
				break
			await process_frame
		await _frames(10)
		if not r2.micro.visible:
			r2.start_care("tea", {"accepted": true})   # the capture host may not roll the care
			await _frames(10)
		r2.micro_progress = r2.tea_line - 0.05
		r2._place_micro()
		await _frames(3)
		print("TEA styled=%s saucers=%d card=%dx spc=%.2f dp=%.2f visible=%s" % [r2.micro_styled, r2.saucers_drawn, int(r2.micro.get_meta("painted_k", 0)), UiBars.screen_per_canvas(r2.micro), ScreenLayout.dp(1.0), str(r2.micro.visible)])
		print("PICKS %s" % [UiBars.picks.slice(maxi(0, UiBars.picks.size() - 12))])
		await _s("tea_card")
		r2.cancel_micro()
		ctl.asa.stop()
		await _quiet(ctl, hud)
	if _want("toast"):
		# 7. stacked toasts + the tier slot clear of the bubble
		hud.toast("Asa cất tách trà vào tủ rồi")
		hud.toast("+12 xu")
		await _frames(8)
		await _s("toast_stack")
		await _quiet(ctl, hud)
		# round L: the bird line is not forced: the bird really lands (RoomVisitor -> main._on_visitor_landed),
		# and Asa speaks only if the bird is in the free view at that moment
		var v = main.room_visitor
		var said0: int = main.bird_lines_said
		if v != null:
			v.arrive()
			for i in 240:
				if v.phase == "stay":
					break
				await process_frame
		var bird_vis: bool = main.bird_on_screen()
		print("BIRDLINE said=%d visible_at_line=%s at=%s" % [main.bird_lines_said - said0, str(bird_vis), str(main.bird_screen_point()) if v != null else "-"])
		if main.bird_lines_said == said0:
			ctl.say_pool("guest_bye")   # some line for the tier-and-bubble shot (not the bird's)
		r2.show_tier("great")
		await _frames(12)
		print("TIER clear=%s" % str(hud.tier_clear()))
		await _s("tier_and_bubble")
		await _frames(40)
		await _quiet(ctl, hud)
	if _want("story"):
		# 8. the story card at this scale (shrinks before it covers Asa)
		rf._build_story_card("Asa nên làm gì tiếp nè?", ["Đi dạo vườn sau mưa", "Ngồi đọc sách bên cửa sổ"])
		await _frames(6)
		print("STORY scale=%.2f rect=%s" % [rf.story_scale, str(rf.story_rect_now)])
		var chip_fs := 0
		for l in [hud.status_label, hud.streak_label, hud.comfort_label, hud.tasks_label, hud.project_badge]:
			if l != null and (l as Label).is_visible_in_tree():
				chip_fs = maxi(chip_fs, (l as Label).get_theme_font_size("font_size"))
		var card_fs := 999
		for c in rf.story_card.find_children("*", "Control", true, false):
			if (c is Label or c is Button) and str(c.get("text")) != "":
				card_fs = mini(card_fs, (c as Control).get_theme_font_size("font_size"))
		await _s("story_card")
		if not movie:
			# on the frame: the story ask's glyph rows are at least as tall as the status chip's
			var ask: Label = rf.story_card.find_child("Ask", true, false)
			var hs := await _glyph_h(hud.status_label)
			var ha := await _glyph_h(ask) if ask != null else 0
			_pix("type_scale", card_fs >= chip_fs and ha >= hs - 1, "story card min font %d >= chip font %d; glyph rows on the capture: card %d px vs chip %d px" % [card_fs, chip_fs, ha, hs])
		if rf.story_card != null and is_instance_valid(rf.story_card):
			rf.story_card.visible = false
		await _frames(4)
	if _want("more"):
		# 9. Thêm (stable count), the shop's chips, the album
		await _more_off_cat(main, ctl, hud, g)
		hud.set_dock_expanded(false)
		hud.set_more_open(true)
		await _frames(6)
		_check("more", hud.more_panel, hud)
		await _s("more_panel")
		hud.set_more_open(false)
		hud.set_dock_expanded(true)
		main.room_shop.open()
		await _frames(10)
		await _s("shop_chips")
		main.room_shop.close()
		await _frames(4)
		comp.open_card("album")
		await _frames(10)
		await _s("album")
		var grid: GridContainer = null
		for nm in ["AlbumGrid", "Moments"]:
			var gc := comp.body.find_child(nm, true, false) as GridContainer
			if gc != null and gc.is_visible_in_tree() and gc.get_child_count() > 0:
				grid = gc
				break
		if grid != null and not movie:
			var cc: Control = grid.get_parent()
			var cr: Rect2 = comp.body.get_global_rect()
			var gr2: Rect2 = grid.get_global_rect()
			var ab: Array = await _ab(func(): grid.modulate.a = 0.0, func(): grid.modulate.a = 1.0, [grid])
			var pr := _px(gr2.grow(8), ab[0])
			var lo := 1 << 30
			var hi := -1
			for y in range(pr.position.y, pr.end.y, 2):
				for x in range(pr.position.x, pr.end.x):
					if _cdist(ab[0].get_pixel(x, y), ab[1].get_pixel(x, y)) > 0.12:
						lo = mini(lo, x)
						hi = maxi(hi, x)
			var k: float = float(ab[0].get_width()) / root.get_visible_rect().size.x
			var mid_px := (lo + hi) * 0.5
			var body_mid := cr.get_center().x * k
			_pix("album_centred", hi > lo and absf(mid_px - body_mid) <= 6.0 * k, "(" + grid.name + ") album tiles span x %d..%d px, centre %.0f vs the card body's %.0f (off %.1f px)" % [lo, hi, mid_px, body_mid, absf(mid_px - body_mid)])
	comp.close()
	await _frames(6)
	# one r12_life.json for every run (1.65, 1.83, native): shot file names carry the tag, so the
	# runs merge; each shot also records the cpd / tag / view it was taken at
	if extra.is_valid() and (only == "" or _want("extra")):
		await extra.call()
	var lp := out.path_join("%s_life.json" % prefix)
	var prev = JSON.parse_string(FileAccess.get_file_as_string(lp)) if FileAccess.file_exists(lp) else null
	var all_shots: Dictionary = (prev.get("shots", {}) as Dictionary) if typeof(prev) == TYPE_DICTIONARY else {}
	for k in shot_life:
		(shot_life[k] as Dictionary)["_scene"].merge({"cpd": cpd, "tag": tag, "view": [vs.x, vs.y], "nostretch": nostretch}, true)
		all_shots[k] = shot_life[k]
	var f := FileAccess.open(lp, FileAccess.WRITE)
	if f != null:
		f.store_string(JSON.stringify({"source": life_path.get_file(), "note": "the life each shot actually ran on (hl.life at the shot); _scene = weather / lighting / cpd / tag / view", "shots": all_shots}))
		f.close()
	print("LIFE_SHOTS ", shot_life.size())
	print(prefix.to_upper() + "_CAPTURE eases=%d overlaps=%d invisible=%d pairs=%d cpd=%.2f size=%s acked=%d failed_toasts=%d pixel_ok=%d pixel_fail=%d checks_fail=%d" % [eases_seen, overlaps, invisible, pairs_total, cpd, vs, host.acked, main.home_life.pending_ops.size(), pixel_ok, pixel_fail, checks_fail])
	quit(0)
