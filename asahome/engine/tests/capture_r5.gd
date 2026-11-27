## Round E previews (real Kotlin life from AsaHomeRoundETechTest.previewLife_realSnapshot_dump, the
## approved P8 guest sheets).
## Review round 4 previews on a POCO F5 shape: 2400x1080 landscape with canvas_per_dp forced
## to ~1.65 (what the phone reports), release HUD.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 \
##     --path asahome/engine --script res://tests/capture_r5.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/r5"
var life_path := "/workspace/asahome-int-preview/r5_life.json"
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

func _s(name: String) -> void:
	await _shot("r5_%s%s.png" % [tag, name])

func _real_life() -> Dictionary:
	var d = JSON.parse_string(FileAccess.get_file_as_string(life_path)) if FileAccess.file_exists(life_path) else null
	if typeof(d) != TYPE_DICTIONARY:
		push_error("no real life json at " + life_path)
		return {}
	d["date"] = HomeClock.date_string()
	d["flags"] = (d.get("flags", {}) as Dictionary).merged({"camera_hint": true}, true)
	return d

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
		elif a.begins_with("--cpd="):
			cpd = float(a.substr(6))
		elif a.begins_with("--life="):
			life_path = a.substr(7)
		elif a == "--short":
			short = true
	if not is_equal_approx(cpd, 1.65):
		tag = "cpd%d_" % int(round(cpd * 100))
	DirAccess.make_dir_recursive_absolute(out)
	RoomHud.preview_release = true
	ScreenLayout.forced_cpd = cpd
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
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
	main.handle_message({"v": 1, "id": "s1", "type": "scene.load", "payload": p})
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	var r2: RoomR2 = main.room_r2
	r2.away_shown = true
	r2.return_shown = true
	r2.proposals_made = 2
	var hud: RoomHud = main.room_hud
	var comp: RoomCompanion = main.room_companion
	var g: RoomGuests = main.room_guests
	g.eager = false
	g._wait = 9999.0
	main.room_surround.garden.set_weather("clear")
	if ctl.speech != null:
		ctl.speech.clear()
	await _frames(60)
	comp.close()
	await _frames(2)
	# 1. home: real saving chip + wall note, dock one row
	print("DOCK rows=%d level=%d" % [hud.dock_rows(), hud.dock_level])
	if hud.dock_rows() != 1:
		overlaps += 1
		print("DOCK_ROWS ", tag, hud.dock_rows())
	_check("saving_chip", hud.saving_chip, hud)
	await _s("home_saving")
	# 2. the cat (approved sheet) napping on its spot (nap guarantee)
	g.arrive_napping("cat", int(HomeClock.epoch_ms()) + 120000, int(HomeClock.epoch_ms()))
	await _frames(40)
	await _s("cat_napping")
	# 3. pet the cat: one-shot pet strip + hearts
	g.napping_live = false
	g.phase = "stay"
	if not main.pet_guest():
		g.pet()
	await _frames(5)
	await _s("cat_pet")
	await _frames(30)
	g.leave()
	await _frames(90)
	# 4. the rabbit walking in, then sitting
	g.phase = "idle"
	g.arrive("rabbit")
	await _frames(12)
	await _s("rabbit_walk")
	await _frames(120)
	await _s("rabbit_idle")
	g.leave()
	await _frames(90)
	# 5. the bird in the garden
	if main.room_visitor != null:
		main.camera.enter_overview()
		await _frames(30)
		main.room_visitor.arrive()
		await _frames(200)
		await _s("bird_garden")
		main.enter_companion_view(true)
		await _frames(20)
	# 6. sit: Kotlin's two-step exchange
	r2.begin_micro("sit")
	await _frames(6)
	_check("micro_sit", r2.micro, hud)
	await _s("sit_talk")
	r2.cancel_micro()
	ctl.asa.stop()
	await _frames(4)
	# 7. hug held with the teddy
	main.care_menu.choose("teddy", true)   # walks to the teddy, the hug starts when she holds it
	r2.hold(true)
	for i in 300:
		r2.tick_micro(1.0 / 30.0)
		await process_frame
		if r2.micro_progress > 0.5:
			break
	_check("micro_teddy", r2.micro, hud)
	await _s("hug_teddy")
	r2.hold(false)
	r2.cancel_micro()
	ctl.asa.stop()
	await _frames(4)
	# 8. Sưu tập: "Asa mong…" wish list + named guests with stories
	comp.open_card("wish")
	await _frames(6)
	_check("wish_card", comp.card, hud, true)
	await _s("wish_list")
	comp.close()
	comp.open_card("collect")
	await _frames(6)
	await _s("collect")
	var lt = comp.card.find_child("LuresTitle", true, false)
	var sc = comp.card.find_child("*Scroll*", true, false)
	if lt != null:
		for n in comp.card.find_children("*", "ScrollContainer", true, false):
			(n as ScrollContainer).ensure_control_visible(lt)
			(n as ScrollContainer).scroll_vertical = int((lt as Control).position.y)
	await _frames(6)
	await _s("guest_names")
	comp.close()
	# 9. low mood: Asa offers tea at once
	comp.set_mood("sad")
	await _frames(80)
	if r2.proposal != null:
		_check("proposal", r2.proposal, hud)
	await _s("comfort_offer")
	r2.decline_proposal()
	await _frames(4)
	# 10. a long toast: capped, clear of the HUD
	hud.toast_blocker = Callable()
	hud.toast("Asa đã lưu ảnh vào máy. " .repeat(14), 3.0)
	await _frames(3)
	_check_toast("long", hud)
	await _s("toast_capped")
	hud.toast("")
	hud.toast_blocker = main.toast_blocked
	# 11. handshake card: scrim, icon, title
	main.show_handshake_card()
	await _frames(4)
	_check("handshake", main.handshake_card, hud, true)
	await _s("handshake_card")
	main._handshake_finished()
	await _frames(2)
	print("R5_CAPTURE overlaps=%d cpd=%.2f" % [overlaps, cpd])
	quit(0)
