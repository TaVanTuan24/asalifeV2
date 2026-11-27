## Round G previews: the real Kotlin life at HEAD (AsaHomeRoundGPreviewTest, Dec 16-19: Christmas
## chain, six guests met, the squirrel included), the approved art (Asa shy p8_v3, Christmas and
## Tet sprites), a stand-in host that acks every op (no "Mất kết nối" toast).
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 \
##     --path asahome/engine --script res://tests/capture_r7.gd -- --out=/abs/dir [--cpd=1.83] [--nostretch]
##   --movie with --write-movie=/abs/r7_moments.avi: holds each moment ~2 s instead of stills.
##   --nostretch: the canvas is the real 2400x1080 window (no canvas_items stretch from 1280x720),
##   so a frame is 2400x1080 device pixels and ScreenLayout runs at the forced cpd.
extends SceneTree

var out := "/tmp/r7"
var life_path := "/workspace/asahome-int-preview/r7_life.json"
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

func _s(name: String) -> void:
	if movie:
		await _frames(60)
		return
	await _shot("r7_%s%s.png" % [tag, name])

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
	# 1. Christmas sprites: tree with today's ornaments (real chain), light strings, overview
	main.camera.enter_overview()
	await _frames(30)
	print("XMAS sprite=%s ornaments=%d segments=%d garland_visible=%s" % [df.sprite_mode, df.tree_node.ornaments_shown if df.tree_node else -1, df.light_segments.size(), main.room_garland.visible])
	await _s("xmas_overview")
	main.enter_companion_view(true)
	await _frames(30)
	await _s("xmas_close")
	# the 7th day: the star waits beside the tree, then sits on top
	var x7 := (main.home_life.life.get("xmas", {}) as Dictionary).duplicate()
	x7["ornaments"] = 7
	x7["starReady"] = true
	df.apply_life({"event": main.home_life.life.get("event", {}), "keepsakes": main.home_life.life.get("keepsakes", []), "xmas": x7})
	main.camera.enter_overview()
	await _frames(30)
	await _s("xmas_star_waiting")
	df.place_star()
	await _frames(20)
	await _s("xmas_star_placed")
	await _quiet(ctl, hud)
	# 2. Tet sprites (injected event window): lanterns + mai vase
	df.apply_life({"event": {"decor": "tet"}, "keepsakes": main.home_life.life.get("keepsakes", [])})
	await _frames(30)
	print("TET sprite=%s lanterns=%d vase=%s" % [df.tet_mode, df.lantern_cells.size(), str(df.vase_cell)])
	await _s("tet_overview")
	df.apply_life(main.home_life.life)
	await _frames(10)
	# 3. a rainy day: grey sky / clouds, rain clouds in the window, cooler light
	main.room_surround.set_weather("rain")
	await _frames(40)
	await _s("rain_room")
	main.room_surround.set_weather("clear")
	await _frames(20)
	main.enter_companion_view(true)
	await _frames(30)
	await _quiet(ctl, hud)
	# 4. onboarding: step tips with the ring + arrow
	var cf := ConfigFile.new()
	cf.load("user://asahome_vc22.cfg")
	cf.set_value("tips", "done", false)
	cf.save("user://asahome_vc22.cfg")
	hud.set_flag("tip_guest", false)
	hud.maybe_show_tips()
	await _frames(6)
	await _s("onboarding_1_asa")
	hud._on_tip_got()
	await _frames(6)
	_check("tip", hud.tip_panel, hud)
	await _s("onboarding_2_care")
	hud._on_tip_got()
	await _frames(6)
	await _s("onboarding_3_tasks")
	while hud.tip_panel.visible:
		hud._on_tip_got()
	await _frames(4)
	await _quiet(ctl, hud)
	# 5. guests: the first guest's tip, then the new guests' in-room moments and treats
	g.phase = "idle"
	g.arrive("puppy")
	await _frames(100)
	g.phase = "stay"
	g._t = 0.0
	g._stay = 60.0
	if rf.name_prompt_up():
		rf.submit_name("Mochi")
	await _quiet(ctl, hud)
	hud.maybe_guest_tip()
	await _frames(6)
	await _s("onboarding_4_guest")
	while hud.tip_panel.visible:
		hud._on_tip_got()
	await _quiet(ctl, hud)
	r2.play_guest_moment("puppy")
	await _frames(14)
	await _s("moment_puppy_ball")
	await _frames(40)
	await _quiet(ctl, hud)
	rf._tick_guest_bar()
	await _frames(4)
	if rf.guest_bar != null:
		_check("guest_bar", rf.guest_bar, hud)
	await _s("puppy_guest_bar")
	_guest_out(g)
	await _quiet(ctl, hud)
	for k in ["hamster", "squirrel"]:
		g.phase = "idle"
		g.arrive(k)
		await _frames(120)
		if rf.name_prompt_up():
			rf.submit_name("Hạt Dẻ" if k == "squirrel" else "Bơ")
		g.phase = "stay"
		g._t = 0.0
		g._stay = 60.0
		await _quiet(ctl, hud)
		r2.play_guest_moment(k)
		await _frames(18)
		await _s("moment_%s" % k)
		await _frames(40)
		await _quiet(ctl, hud)
		rf._tick_guest_bar()
		await _frames(4)
		rf.give_treat()
		await _frames(20)
		await _s("%s_treat" % k)
		_guest_out(g)
		await _quiet(ctl, hud)
		await _frames(10)
	# 6. tea: Asa faces the table, the thick target line, then a tier
	r2.begin_micro("tea")
	for i in 40:
		r2.tick_micro(1.0 / 30.0)
		await process_frame
	r2.micro_progress = RoomR2.TEA_LINE - 0.04
	await _frames(3)
	_check("tea_gauge", r2.gauge, hud)
	print("TEA faced=%s line_px=%.1f" % [r2.tea_faced, r2.tea_line_px])
	await _s("tea_line")
	r2.cancel_micro()
	ctl.asa.stop()
	await _quiet(ctl, hud)
	r2.show_tier("great")
	await _frames(10)
	await _s("tier_great")
	await _frames(30)
	await _quiet(ctl, hud)
	# 7. shy: "Khen Asa" from the care menu
	main.open_care_menu(true)
	await _frames(6)
	await _s("care_menu_compliment")
	main.care_menu.compliment()
	if movie:
		await _frames(30)
	else:
		ctl.asa._anim_t = 0.45   # the shy key (shoulders up, eyes down, blush)
		ctl.asa._update_frame()
		await _frames(1)
	print("SHY kind=%s shies=%d" % [ctl.asa._oneshot, ctl.asa.shies])
	await _s("shy_compliment")
	await _frames(30)
	await _quiet(ctl, hud)
	# 8. panels: Khác…, shop, Arrange, diary
	hud.set_more_open(true)
	await _frames(6)
	_check("more", hud.more_panel, hud)
	await _s("more_panel")
	hud.set_more_open(false)
	main.room_shop.open()
	await _frames(10)
	await _s("shop")
	main.room_shop.close()
	await _frames(4)
	main.editor.toggle_edit()
	await _frames(10)
	await _s("arrange")
	main.editor.toggle_edit()
	await _frames(6)
	comp.open_card("diary")
	await _frames(10)
	await _s("diary")
	comp.close()
	await _frames(6)
	print("R7_CAPTURE overlaps=%d cpd=%.2f size=%s acked=%d failed_toasts=%d" % [overlaps, cpd, vs, host.acked, main.home_life.pending_ops.size()])
	quit(0)
