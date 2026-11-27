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
##     --path asahome/engine --script res://tests/capture_r12.gd -- --out=/abs/dir [--cpd=1.83] [--nostretch] [--movie]
extends SceneTree

var out := "/tmp/r12"
var life_path := "/workspace/asahome-int-preview/r12/r12_life_kotlin.json"
var xmas_life_path := "/workspace/asahome-int-preview/r8/r8_life.json"
var cpd := 1.65
var tag := ""
var movie := false
var nostretch := false
var overlaps := 0
var invisible := 0   # round L: shots where a playing guest could not be seen
var host

func _initialize() -> void:
	_run.call_deferred()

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

var _hl
var shot_life := {}
func _s(name: String) -> void:
	await _ov(name)
	var file := "r12_%s%s.png" % [tag, name]
	if _main.room_round_f != null and _main.room_round_f.guest_bar != null and _main.room_round_f.guest_bar.is_visible_in_tree():
		print("BAR ", tag, name, " spot=", _main.room_round_f.bar_spot, " rect=", _main.room_round_f.guest_bar.get_global_rect())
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
func _zoom_on(at_fn: Callable, vs: Vector2) -> void:
	var cam = _main.camera
	cam.companion = false
	var pt: Vector2 = at_fn.call()
	var e0: int = cam.close_up_eases
	cam.close_up_in(IsoCamera.CLOSE_UP_MAX, pt)
	cam.target_pos = cam.clamp_pos(cam.target_pos + (pt - vs * 0.5) / cam.target_zoom, cam.target_zoom)
	var z0: float = cam.zoom.x
	var mids := 0
	for i in 60:
		await process_frame
		if cam.easing() and absf(cam.zoom.x - z0) > 0.001 and absf(cam.zoom.x - cam.target_zoom) > 0.001:
			mids += 1
		if not cam.easing():
			break
	if cam.close_up_eases > e0 and mids > 0:
		eases_seen += 1
	print("CLOSEUP eased=%s mid_frames=%d zoom=%.3f->%.3f" % [str(cam.close_up_eases > e0), mids, z0, cam.zoom.x])
	await _frames(4)

func _zoom_out() -> void:
	_main.camera.close_up_out()
	await _frames(30)

func _guest_out(g) -> void:
	g.leave()
	for i in 200:
		g.step(0.05)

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
		elif a == "--nostretch":
			nostretch = true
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
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin", "coins": 240, "soundEnabled": false}})
	var hud: RoomHud = main.room_hud
	hud._finish_tips()
	var life := _real_life()
	var p: Dictionary = DemoScene.starter(971)
	p["clockHour"] = 15
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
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
	await _s("home_tet")
	# 1. Tết: the room dressed (tray + vase + lanterns), the tray up close
	main.camera.enter_overview()
	await _frames(30)
	await _clean(ctl, hud)
	print("TET tray=%s fruits=%d vase=%s lanterns=%s" % [str(df.tray_node != null), df.tray_node.fruits.size() if df.tray_node != null else -1, str(df.vase_cell), str(df.sprite_mode)])
	await _s("tet_overview")
	if df.tray_node != null:
		await _zoom_on(func(): return (df.tray_node as Node2D).get_global_transform_with_canvas().origin + Vector2(0, -40), vs)
		await _clean(ctl, hud)
		await _s("tet_tray_close")
		await _zoom_out()
	main.enter_companion_view(true)
	await _frames(20)
	await _clean(ctl, hud)
	# Asa's Tết line
	rj._said_day = ""
	rj._tick_tet_line()
	await _frames(20)
	await _s("tet_line")
	await _quiet(ctl, hud)
	# mùng 1: the lì xì, then the Tết chapter and its choice
	if rj.show_lixi():
		await _frames(10)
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
	main.enter_companion_view(true)
	await _frames(20)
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
		df.hang_today()
		await _frames(6)
		await _s("xmas_hang_pop")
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
	# 8. the story card at this scale (shrinks before it covers Asa)
	rf._build_story_card("Asa nên làm gì tiếp nè?", ["Đi dạo vườn sau mưa", "Ngồi đọc sách bên cửa sổ"])
	await _frames(6)
	print("STORY scale=%.2f rect=%s" % [rf.story_scale, str(rf.story_rect_now)])
	await _s("story_card")
	if rf.story_card != null and is_instance_valid(rf.story_card):
		rf.story_card.visible = false
	await _frames(4)
	# 9. Thêm (stable count), the shop's chips, the album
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
	comp.close()
	await _frames(6)
	# one r12_life.json for every run (1.65, 1.83, native): shot file names carry the tag, so the
	# runs merge; each shot also records the cpd / tag / view it was taken at
	var lp := out.path_join("r12_life.json")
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
	print("R12_CAPTURE eases=%d overlaps=%d invisible=%d pairs=%d cpd=%.2f size=%s acked=%d failed_toasts=%d" % [eases_seen, overlaps, invisible, pairs_total, cpd, vs, host.acked, main.home_life.pending_ops.size()])
	quit(0)
