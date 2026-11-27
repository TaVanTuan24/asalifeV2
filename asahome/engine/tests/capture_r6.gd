## Round F previews (real Kotlin life from AsaHomeRoundETechTest.previewLifeR6_realSnapshot_dump:
## streak 3, puppy named, a callback greeting).
## Round E previews (real Kotlin life from AsaHomeRoundETechTest.previewLife_realSnapshot_dump, the
## approved P8 guest sheets).
## Review round 4 previews on a POCO F5 shape: 2400x1080 landscape with canvas_per_dp forced
## to ~1.65 (what the phone reports), release HUD.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 \
##     --path asahome/engine --script res://tests/capture_r6.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/r6"
var life_path := "/workspace/asahome-int-preview/r6_life.json"
var cpd := 1.65
var tag := ""
var short := false
var overlaps := 0
const FX = preload("res://tests/p1_fixtures.gd")

func _initialize() -> void:
	_run.call_deferred()

func _frames(n: int) -> void:
	for i in n:
		await process_frame

func _shot(name: String) -> void:
	await RenderingServer.frame_post_draw
	root.get_texture().get_image().save_png(out.path_join(name))
	print("SHOT ", out.path_join(name))

func _life(today: String, extra := {}) -> Dictionary:
	var l := {"date": today, "mood": {}, "guests": {"bird": "2026-11-01", "cat": "2026-11-20"}, "flags": {"camera_hint": true}, "photos": [],
		"care": [{"id": "tea", "name": "Pha trà", "cooldownLeftS": 4300}, {"id": "cook", "name": "Nấu ăn", "cooldownLeftS": 0},
			{"id": "teddy", "name": "Ôm gấu", "cooldownLeftS": 0}, {"id": "read", "name": "Đọc sách", "cooldownLeftS": 0}, {"id": "sit", "name": "Ngồi cùng", "cooldownLeftS": 0}],
		"tasks": [{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true, "action": "none"},
			{"id": "tea", "name": "Pha trà cùng Asa", "reward": 10, "done": false, "action": "care_tea"},
			{"id": "guest", "name": "Vuốt ve vị khách nhỏ", "reward": 15, "done": false, "action": "pet"}],
		"wish": {"id": "w_teddy", "name": "Ôm gấu bông cùng Asa", "action": "care_teddy", "done": false},
		"quest": {"week": "2026-W48", "story": "garden", "name": "Khu vườn sau nhà", "read": 2, "total": 7, "reward": 60, "canRead": false,
			"readToday": 2, "perDay": 2, "weekPaid": true, "finishedToday": "teapot",
			"finished": [{"id": "teapot", "name": "Chiếc ấm trà của bà", "nameEn": "", "date": today,
				"chapters": [{"title": "Lá thư cũ", "text": "Asa tìm thấy một lá thư của bà trong ngăn kéo."},
					{"title": "Chén trà cuối", "text": "Asa rót chén trà cuối, đặt cạnh lá thư của bà và mỉm cười. Ấm trà vẫn ấm như ngày xưa."}]},
				{"id": "letters", "name": "Những lá thư gửi mùa đông", "nameEn": "", "chapters": [{"title": "Phong bì xanh", "text": "Asa gấp lá thư cuối cùng lại."}]}],
			"chapters": [{"title": "Hạt giống nhỏ", "text": "Asa gieo hạt giống đầu tiên vào chậu đất mới."}, {"title": "Mầm xanh", "text": "Sáng nay có một mầm xanh nhú lên."}]},
		"keepsakes": [{"id": "cat_bell", "name": "Chuông nhỏ của bé mèo", "hint": "Bé mèo ghé chơi lần đầu", "date": "2026-11-20"},
			{"id": "tea_tin", "name": "Hộp trà nhài", "hint": "Pha trà cùng Asa 10 lần"}, {"id": "bookmark", "name": "Thẻ đánh dấu sách", "hint": "Đọc sách cùng Asa 10 lần"}],
		"shelf": ["cat_bell"], "goals": [{"id": "g1", "name": "10 lần chăm sóc", "date": "2026-11-20"}, {"id": "g2", "name": "25 ấm trà"}],
		"memory": [], "petCount": {"cat": 2},
		"lures": [{"kind": "cat", "text": "Đặt một tấm thảm và một chỗ ngồi êm", "textEn": "", "visits": 2, "next": 3},
			{"kind": "rabbit", "text": "Đặt từ 3 chậu cây trở lên", "textEn": "", "visits": 0, "next": 3},
			{"kind": "bird", "text": "Bạn chim ghé vườn vào buổi sáng", "textEn": "", "visits": 4, "next": 10}],
		"gifts": [], "away": [], "pages": [], "season": 0, "proposalsLeft": 2, "notifyAllowed": true,
		"returnCards": [{"date": today, "items": [{"id": "d_tea", "text": "pha một ấm trà nhài", "textEn": "", "rain": {"id": "d_rain_window", "text": "ngắm mưa sớm qua cửa sổ", "textEn": ""}},
			{"id": "d_book", "text": "đọc nửa cuốn sách về cây", "textEn": ""}, {"id": "d_rug", "text": "nằm dài trên tấm thảm hồng", "textEn": ""}]}]}
	for k in extra:
		l[k] = extra[k]
	return l

## [modal]: a centred dialog over a dimmer may cover Asa (not the HUD).
func _check(name: String, c, hud: RoomHud, modal := false) -> void:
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
	var focus: Array = hud.focus_rects.call() if hud.focus_rects.is_valid() else []
	for o in hud.occupied_rects():
		if modal and o in focus:
			continue
		if (o as Rect2).has_area() and r.intersects(o as Rect2) and not (o as Rect2).encloses(r) and not r.encloses(o as Rect2):
			overlaps += 1
			print("OVERLAP ", tag, name, " ", r, " vs ", o)

## Round E UX: the toast is checked like any panel (capped height, clear of the HUD).
func _check_toast(name: String, hud: RoomHud) -> void:
	var r := hud.toast_rect()
	if not r.has_area():
		return
	if r.size.y > hud.toast_max_h() + 1.0:
		overlaps += 1
		print("TOAST_SLAB ", tag, name, " ", r)
	_check("toast_" + name, r, hud, true)

## --movie (with --write-movie): hold each moment for ~2 s instead of saving a still.
var movie := false
func _s(name: String) -> void:
	if movie:
		await _frames(60)
		return
	await _shot("r6_%s%s.png" % [tag, name])

func _real_life() -> Dictionary:
	var d = JSON.parse_string(FileAccess.get_file_as_string(life_path)) if FileAccess.file_exists(life_path) else null
	if typeof(d) != TYPE_DICTIONARY:
		push_error("no real life json at " + life_path)
		return {}
	d["date"] = HomeClock.date_string()
	d["flags"] = (d.get("flags", {}) as Dictionary).merged({"camera_hint": true}, true)
	return d

func _reset_speech(ctl) -> void:
	if ctl.speech != null:
		ctl.speech.clear()
	await _frames(2)

func _run() -> void:
	var res := "2400x1080"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
		elif a.begins_with("--cpd="):
			cpd = float(a.substr(6))
		elif a.begins_with("--life="):
			life_path = a.substr(7)
		elif a == "--movie":
			movie = true
		elif a.begins_with("--tag="):
			tag = a.substr(6)
	var vs: Vector2 = root.get_visible_rect().size
	if tag == "" and not is_equal_approx(cpd, 1.65):
		tag = "cpd%d_" % int(round(cpd * 100))
	DirAccess.make_dir_recursive_absolute(out)
	RoomHud.preview_release = true
	ScreenLayout.forced_cpd = cpd
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	# round G evidence: a stand-in host that acks ops (no "Mất kết nối" toast in the captures)
	main.client.attach(load("res://tests/capture_host.gd").new())
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin", "coins": 180, "soundEnabled": false}})
	main.room_hud._finish_tips()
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
	var hud: RoomHud = main.room_hud
	var comp: RoomCompanion = main.room_companion
	comp.mood_offer = false
	var g: RoomGuests = main.room_guests
	var rf: RoomRoundF = main.room_round_f
	var df: RoomDecorF = main.room_decor_f
	g.eager = false
	g._wait = 9999.0
	main.room_surround.garden.set_weather("clear")
	await _frames(40)
	comp.close()
	# 1. greeting: Kotlin's callback line (real snapshot)
	ctl._greeted = false
	hud.set_flag("cb_" + HomeClock.date_string(), false)   # once a day: an earlier capture run said it
	await _reset_speech(ctl)
	ctl.maybe_greet()
	await _frames(20)
	print("GREET kind=%s said=%s" % [ctl.greet_kind, ctl.callback_said])
	if ctl.greet_kind != "callback":
		overlaps += 1
		print("NO_CALLBACK ", tag)
	_check("bubble_greet", ctl.speech.bubble_rect() if ctl.speech != null else Rect2(), hud)
	await _s("greeting_callback")
	await _reset_speech(ctl)
	# 2. tea: the pour gauge with its line (skill moment)
	r2.begin_micro("tea")
	for i in 40:
		r2.tick_micro(1.0 / 30.0)
		await process_frame
	r2.micro_progress = RoomR2.TEA_LINE - 0.05
	await _frames(3)
	_check("tea_gauge", r2.gauge, hud)
	await _s("tea_gauge")
	r2.cancel_micro()
	ctl.asa.stop()
	await _reset_speech(ctl)
	# 3. hug: camera close-up while the teddy is held
	main.care_menu.choose("teddy", true)
	r2.hold(true)
	for i in 300:
		r2.tick_micro(1.0 / 30.0)
		await process_frame
		if r2.micro_progress > 0.5:
			break
	r2.hug_camera(true)
	await _frames(40)
	_check("micro_teddy", r2.micro, hud)
	await _s("hug_closeup")
	r2.hold(false)
	r2.cancel_micro()
	r2.hug_camera(false)
	ctl.asa.stop()
	await _frames(40)
	await _reset_speech(ctl)
	# 4. "Để ý một điều nhỏ": Asa's note (the first task)
	r2.notice()
	await _frames(20)
	await _s("notice_note")
	await _reset_speech(ctl)
	hud.toast("")
	# 5. the puppy walks in: toast + pointer, then naming under the bubble
	g.arrive("puppy")
	await _frames(100)
	main._on_guest_arrived("puppy", true)
	await _frames(10)
	if not rf.name_prompt_up():
		rf.offer_name("puppy")
		await _frames(4)
	rf.place_name_prompt()
	await _frames(2)
	if rf.name_prompt != null:
		_check("name_prompt", rf.name_prompt, hud)
	await _s("puppy_naming")
	rf.submit_name("Mochi")
	await _frames(30)
	g.leave()
	for i in 200:
		g.step(0.05)
	await _reset_speech(ctl)
	hud.toast("")
	# 6. the hamster stays: treat / sit bar
	g.phase = "idle"
	g.arrive("hamster")
	await _frames(140)
	if rf.name_prompt_up():
		rf.submit_name("Hạt Dẻ")
	await _reset_speech(ctl)
	g.phase = "stay"
	g._t = 0.0
	g._stay = 60.0
	rf._tick_guest_bar()
	await _frames(4)
	if rf.guest_bar != null:
		_check("guest_bar", rf.guest_bar, hud)
	await _s("hamster_guest_bar")
	rf.give_treat()
	await _frames(30)
	await _s("hamster_treat")
	g.leave()
	for i in 200:
		g.step(0.05)
	await _reset_speech(ctl)
	hud.toast("")
	await _frames(10)
	# 6b. the squirrel (p8 v9) scurries in, named, then a pet: Asa's happy bounce (p8 v1)
	g.phase = "idle"
	g.arrive("squirrel")
	await _frames(14)
	await _s("squirrel_walk")
	await _frames(120)
	if rf.name_prompt_up():
		rf.submit_name("Hạt Tiêu")
	await _reset_speech(ctl)
	hud.toast("")
	g.phase = "stay"
	g._t = 0.0
	g._stay = 60.0
	await _frames(10)
	await _s("squirrel_idle")
	main.pet_guest()
	if movie:
		await _frames(40)
	else:
		ctl.asa._anim_t = 0.42   # the airborne key of the bounce
		ctl.asa._update_frame()
		await _frames(1)
	print("BOUNCE kind=%s bounces=%d" % [ctl.asa._oneshot, ctl.asa.bounces])
	await _s("bounce_pet")
	await _frames(40)
	g.leave()
	for i in 200:
		g.step(0.05)
	await _reset_speech(ctl)
	hud.toast("")
	await _frames(10)
	# 7. the story choice card (bubbles hide)
	var q := {"story": "musicbox", "read": 3, "total": 7, "beats": [{"chapter": 3, "prop": "bookshelf", "pose": "read"}],
		"choice": {"at": 3, "ask": "Asa nên lên dây cót hộp nhạc không?", "options": ["Lên dây cót", "Để nguyên vậy"]}}
	var keep_q = main.home_life.life.get("quest", {})
	main.home_life.life["quest"] = q
	rf.on_life(main.home_life.life)
	await _frames(6)
	if rf.story_card != null:
		_check("story_card", rf.story_card, hud, true)
	await _s("story_choice")
	rf.pick_story_option(0)
	main.home_life.life["quest"] = keep_q
	await _frames(4)
	await _reset_speech(ctl)
	# 8. seasonal decor (injected event window) + the finished-story shelf, overview
	main.camera.enter_overview()
	await _frames(30)
	for d in ["tet", "rain", "xmas"]:
		df.apply_life({"event": {"decor": d}, "keepsakes": [{"id": "quest_teapot", "date": "2026-11-20", "variant": 0}, {"id": "quest_starmap", "date": "2026-11-21", "variant": 1}, {"id": "quest_letters", "date": "2026-11-22"}], "xmas": {"ornaments": 5, "starReady": false}})
		await _frames(12)
		await _s("decor_" + d)
	main.enter_companion_view(true)
	await _frames(30)
	await _s("decor_xmas_close")
	df.apply_life(main.home_life.life)
	# 9. home HUD with the saving sign icon
	await _reset_speech(ctl)
	r2.place_saving_sign()
	await _frames(10)
	_check("saving_chip", hud.saving_chip, hud)
	await _s("home_hud")
	print("R6_CAPTURE overlaps=%d cpd=%.2f size=%s" % [overlaps, cpd, vs])
	quit(0)
