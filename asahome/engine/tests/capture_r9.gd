## Round I previews (r9), from capture_r8: the round I UX / game / tech and the approved art (rain
## window v2, tea cup v2, guest floor props, painted sky clouds), plus dusk + night shots and
## clean Christmas / rain / ornament-hang shots with nothing covering them.
## Round H previews (r8): the real Kotlin life at HEAD (AsaHomeRoundHPreviewTest: Dec 16-19, the
## ornament chain hung by a tap, six guests, treats from the bar, sit, play, the story at 3/7, the
## Saturday recap), the approved ornament layers 01..07, and the round H UX. Every shot runs the
## REAL pairwise overlap check (UiOverlap: every HUD / panel / bubble / toast / tier / guest bar /
## tip / badge rect against every other and against Asa, the prop and the guest).
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 \
##     --path asahome/engine --script res://tests/capture_r8.gd -- --out=/abs/dir [--cpd=1.83] [--nostretch]
##   --movie with --write-movie=/abs/r8_moments.avi: holds each moment ~2 s instead of stills.
##   --nostretch: the canvas is the real 2400x1080 window (no canvas_items stretch from 1280x720),
##   so a frame is 2400x1080 device pixels and ScreenLayout runs at the forced cpd.
extends SceneTree

var out := "/tmp/r9"
var life_path := "/workspace/asahome-int-preview/r8/r8_life.json"
var cpd := 1.65
var tag := ""
var movie := false
var nostretch := false
var overlaps := 0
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

func _s(name: String) -> void:
	await _ov(name)
	if movie:
		await _frames(60)
		return
	await _shot("r9_%s%s.png" % [tag, name])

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

## Camera close on a screen point (the tree, a window).
func _zoom_on(at_fn: Callable, vs: Vector2) -> void:
	var cam = _main.camera
	cam.companion = false
	for i in 2:
		var pt: Vector2 = at_fn.call()
		cam.set_zoom_target(cam.max_zoom(), pt)
		cam.target_pos = cam.clamp_pos(cam.target_pos + (pt - vs * 0.5) / cam.target_zoom, cam.target_zoom)
		cam._snap()
		await _frames(10)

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
	# round I: the Kotlin fields of G4 / G5 (AsaHomeReviewRoundITest shapes), for the cards
	if life.get("recap") is Dictionary:
		life["recap"]["nextGoal"] = "Pha 3 ấm trà hoàn hảo"
		life["recap"]["story"] = "Chiếc ấm thất lạc"
		life["recap"]["stamp"] = "Tem tuần 51"
	var wk: Dictionary = life.get("weekly", {}) if life.get("weekly") is Dictionary else {}
	wk["options"] = [{"id": str(wk.get("id", "wk_kinds_3")), "name": str(wk.get("name", "Đón 3 bạn nhỏ khác nhau")), "nameEn": "", "metric": "kinds", "need": 3},
		{"id": "wk_read_days_2", "name": "Đọc sách cùng Asa vào 2 ngày khác nhau", "nameEn": "", "metric": "read_days", "need": 2}]
	wk["picked"] = ""
	wk["pickOpen"] = false
	wk["set"] = {"id": "reading", "name": "Góc đọc sách", "nameEn": "Reading nook", "got": 1, "of": 4, "piece": "bookshelf_open"}
	life["weekly"] = wk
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
	# 0. home: the story chain mid-week on the chip (Kotlin's quest at 3/7)
	main.enter_companion_view(true)
	await _frames(20)
	print("CHIP ", hud.tasks_chip_text())
	await _s("home_chain_chip")
	# the story's choice (chapter 3 read): its own shot, then "Để sau" (it comes back later)
	if rf.story_card_up():
		rf.place_story_card()
		await _frames(4)
		await _s("story_choice")
		(rf.story_card.find_child("Later", true, false) as Button).pressed.emit()
		await _frames(4)
	# 1. Christmas: overview, a real close-up of the tree, the day's tap hangs ornament N
	main.camera.enter_overview()
	await _frames(30)
	print("XMAS sprite=%s ornaments=%d layers_ok=%s" % [df.sprite_mode, df.shown_ornaments(), str(df.tree_node != null)])
	await _clean(ctl, hud)
	await _s("xmas_overview")
	await _zoom_on(func(): return df.tree_screen_rect().get_center(), vs)
	await _clean(ctl, hud)
	var trr: Rect2 = df.tree_screen_rect()
	print("XMAS_CLOSE tree_h_frac=%.2f zoom=%.2f fit=%.2f" % [trr.size.y / vs.y, main.camera.zoom.x, main.camera.fit_zoom])
	await _s("xmas_close")
	var n0: int = df.shown_ornaments()
	df.hang_today()
	await _frames(24)
	print("XMAS_HANG %d -> %d" % [n0, df.shown_ornaments()])
	await _clean(ctl, hud)
	await _s("xmas_hang_tap")
	main.camera.enter_overview()
	await _frames(30)
	await _quiet(ctl, hud)
	# 2. a rainy day: dp streaks in two layers, splashes, 0.22 tint, a dim shaft, soft clouds
	main.room_surround.set_weather("rain")
	main.room_surround._sync_rain()
	await _frames(50)
	main.room_surround.sky.rain_k = 1.0   # the 2 s cloud crossfade done
	await _clean(ctl, hud)
	print("RAIN art_windows=%d glass=%d clouds=%d puddles=%d" % [main.room_life.rain_art_windows, main.room_life.rain_glass_drawn, main.room_surround.sky.clouds_drawn, main.room_surround.garden.puddles_drawn])
	print("RAIN layers=%s splashes=%d tint=%.2f shaft=%.2f" % [str(main.room_surround.garden.rain_layers()), main.room_surround.garden.splashes_made, main.room_ambient.overlay.color.a, main.room_life.shaft_strength()])
	await _s("rain_room")
	main.enter_companion_view(true)
	await _frames(30)
	await _clean(ctl, hud)
	await _s("rain_close")
	# the painted rain window v2 up close (frame + 3-frame glass loop)
	var win = null
	for gl in main.room_life._glass:
		if RainWindowArt.key_for(gl["furniture"]) != "":
			win = gl["furniture"]
	if win != null:
		await _zoom_on(func(): return (win as Node2D).get_global_transform_with_canvas().origin + Vector2(0, -90) * (win as Node2D).get_global_transform_with_canvas().get_scale().x, vs)
		await _clean(ctl, hud)
		await _s("rain_window_v2")
		main.camera.enter_overview()
		await _frames(20)
	main.room_surround.set_weather("clear")
	main.room_surround._sync_rain()
	main.room_surround.sky.rain_k = 0.0
	await _frames(20)
	await _quiet(ctl, hud)
	# 2b. dusk and night (painted clouds at their light, pane clouds, stars, moon)
	main.enter_companion_view(true)
	for lt in [["dusk", 18, "DUSK"], ["night", 22, "NIGHT"]]:
		main._take_ambient({"clockHour": lt[1], "lighting": lt[2]})
		await _frames(30)
		await _clean(ctl, hud)
		await _s("%s_room" % lt[0])
		main.camera.enter_overview()
		await _frames(20)
		await _clean(ctl, hud)
		await _s("%s_overview" % lt[0])
		main.enter_companion_view(true)
	main._take_ambient({"clockHour": 15, "lighting": "DAY"})
	await _frames(20)
	await _quiet(ctl, hud)
	# 3. onboarding: tips placed by their target with a dim scrim and a short arrow
	var cf := ConfigFile.new()
	cf.load("user://asahome_vc22.cfg")
	cf.set_value("tips", "done", false)
	cf.save("user://asahome_vc22.cfg")
	hud.set_flag("tip_guest", false)
	hud.maybe_show_tips()
	var step := 1
	while hud.tip_panel.visible and step <= 6:
		await _frames(6)
		_check("tip", hud.tip_panel, hud)
		await _s("onboarding_%d_%s" % [step, hud.tip_key])
		hud._on_tip_got()
		step += 1
	while hud.tip_panel.visible:
		hud._on_tip_got()
	await _frames(4)
	await _quiet(ctl, hud)
	# 3b. Saturday: the week's recap card shows once (after the tips), placed clear of Asa
	var rh = main.room_round_h
	# G4: it waits behind the Nhật ký badge (shown in the Khác… panel), then opens from it
	hud.set_more_open(true)
	await _frames(6)
	print("RECAP waiting=%s badge=%s auto_opens=%d" % [hud.recap_waiting, hud.diary_badge.visible, rh.auto_opens])
	await _s("recap_badge")
	hud.set_more_open(false)
	if rh.recap_due():
		rh.open_from_badge()
	await _frames(12)
	await _s("week_recap")
	rh.close_recap()
	await _frames(6)
	await _quiet(ctl, hud)
	# G5: Monday's pick, 1 of 2
	var l5: Dictionary = main.home_life.life.duplicate(true)
	l5["weekly"]["pickOpen"] = true
	main.home_life.apply(l5)
	for i in 30:
		await process_frame
		if rh.goal_up():
			break
	await _s("goal_pick")
	if rh.goal_up():
		rh.goal_card.visible = false
	l5["weekly"]["pickOpen"] = false
	main.home_life.apply(l5)
	await _frames(4)
	await _quiet(ctl, hud)
	# 4. guests: the bar with Kotlin's treats, a treat, sit, a 3 s play, a moment variant + close-up
	g.phase = "idle"
	g.arrive("cat")
	await _frames(100)
	g.phase = "stay"
	g._t = 0.0
	g._stay = 90.0
	if rf.name_prompt_up():
		rf.submit_name("Mướp")
	await _quiet(ctl, hud)
	hud.maybe_guest_tip()
	await _frames(6)
	await _s("onboarding_guest")
	while hud.tip_panel.visible:
		hud._on_tip_got()
	await _quiet(ctl, hud)
	rf._tick_guest_bar()
	await _frames(6)
	_check("guest_bar", rf.guest_bar, hud)
	await _s("cat_guest_bar_treats")
	rf.give_treat("fish")
	await _frames(30)
	await _s("cat_treat_fish")
	await _frames(40)
	await _quiet(ctl, hud)
	rf.sit_with_guest()
	await _frames(30)
	await _s("cat_sit")
	await _frames(40)
	await _quiet(ctl, hud)
	rf.play_with_guest()
	await _frames(30)
	await _s("cat_play")
	await _frames(80)
	await _quiet(ctl, hud)
	r2.play_guest_moment("cat")
	await _frames(20)
	print("MOMENT variant=%s closeups=%d" % [str(r2.moment_variant("cat")), main.guest_close_ups])
	await _s("moment_cat_variant")
	await _frames(60)
	await _quiet(ctl, hud)
	_guest_out(g)
	await _frames(10)
	g.phase = "idle"
	g.arrive("puppy")
	await _frames(100)
	g.phase = "stay"
	g._t = 0.0
	g._stay = 60.0
	if rf.name_prompt_up():
		rf.submit_name("Mochi")
	await _quiet(ctl, hud)
	rf.play_with_guest()
	await _frames(24)
	await _s("puppy_play_ball")
	await _frames(80)
	_guest_out(g)
	await _quiet(ctl, hud)
	main.guest_close_up(false)
	main.enter_companion_view(true)
	await _frames(20)
	# 5. tea: Asa walks to the table; the >= 180 dp gauge beside it
	ctl.asa.stop()
	r2.begin_micro("tea")
	ctl.do_care("tea")
	for i in 240:
		if ctl.tea_arrivals > 0:
			break
		await process_frame
	await _frames(10)
	r2.micro_progress = r2.tea_line - 0.05
	r2._place_micro()
	await _frames(3)
	_check("tea_gauge", r2.gauge, hud)
	print("TEA arrived=%d gauge=%s cup=%.2f table=%s" % [ctl.tea_arrivals, str(r2.gauge.size), r2.cup_frac, str(r2.tea_table_rect())])
	await _s("tea_line")
	r2.cancel_micro()
	ctl.asa.stop()
	await _quiet(ctl, hud)
	# 6. a tier in its own slot while a toast shows
	r2.show_tier("great")
	hud.toast("Asa cất tách trà vào tủ rồi")
	await _frames(10)
	await _s("tier_slot_and_toast")
	await _frames(40)
	await _quiet(ctl, hud)
	# 7. care menu (even grid), Khác… (Kho đồ, Nhật ký, Cài đặt, Hướng dẫn), shop
	main.open_care_menu(true)
	await _frames(8)
	await _s("care_menu_grid")
	main.care_menu.close()
	hud.set_dock_expanded(false)
	hud.set_more_open(true)
	await _frames(6)
	_check("more", hud.more_panel, hud)
	await _s("more_panel")
	hud.set_more_open(false)
	hud.set_dock_expanded(true)
	main.room_shop.open()
	await _frames(10)
	print("SHOP w=%.0f of %.0f fades=%s" % [main.room_shop.panel.size.x, vs.x, str(main.room_shop.fades_shown())])
	await _s("shop")
	main.room_shop.close()
	await _frames(4)
	# 8. the album: this week's favourites + the weekly goal line
	comp.open_card("album")
	await _frames(10)
	await _s("album_hints")
	comp.close()
	await _frames(6)
	print("R9_CAPTURE overlaps=%d pairs=%d cpd=%.2f size=%s acked=%d failed_toasts=%d" % [overlaps, pairs_total, cpd, vs, host.acked, main.home_life.pending_ops.size()])
	quit(0)
