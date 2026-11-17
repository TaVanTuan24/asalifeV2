## vc21 feature previews: shop, edit/ghost, room switcher, furnishing, styles,
## schedule routine, speech, day/night lighting, prices in the shop list.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 --fixed-fps 30 \
##     --path asahome/engine --script res://tests/capture_vc21_features.gd -- --out=/abs/dir
extends SceneTree

const DT := 1.0 / 30.0
var out := "/tmp/vc21_features"
var main: AsaHomeMain
var ctl: AsaController
var asa: AsaCharacter

func _initialize() -> void:
	_run.call_deferred()

func _msg(type: String, payload: Dictionary) -> void:
	main.handle_message({"v": 1, "id": "c-%d" % randi(), "type": type, "payload": payload})

func _shot(name: String) -> void:
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join(name + ".png"))
	print("VC21 ", name, " ", img.get_size())

func _pl(id: String, fid: String, room: String, x: int, y: int, rot := 0) -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": room, "pos": {"x": x, "y": y}, "rotation": rot, "layer": "FLOOR"}

func _def(id: String, w: int, h: int) -> Dictionary:
	return {"furnitureId": id, "footprint": {"w": w, "h": h}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": id, "walkable": false, "interactionSpots": []}

func _tick_until(cond: Callable, max_s := 20.0) -> bool:
	var t := 0.0
	while t < max_s:
		if cond.call():
			return true
		ctl.tick(DT)
		t += DT
	return bool(cond.call())

func _wait_frames(n: int) -> void:
	for i in n:
		await process_frame

func _styles() -> Array:
	return [
		{"id": "wall_dots_pink", "name": "Tường chấm bi hồng", "surface": "WALL", "unlocked": true, "applied": true},
		{"id": "wall_plain_cream", "name": "Tường kem trơn", "surface": "WALL", "unlocked": true, "applied": false},
		{"id": "floor_wood_cream", "name": "Sàn gỗ kem", "surface": "FLOOR", "unlocked": true, "applied": true},
		{"id": "floor_tatami_butter", "name": "Sàn tatami", "surface": "FLOOR", "unlocked": true, "applied": false},
	]

func _hello(slot := "REST_DAY", hour := 15, lighting := "DAY", reduced := true) -> Dictionary:
	return {"protocol": 1, "locale": "vi", "reducedMotion": reduced, "authoritative": "kotlin",
		"coins": 1250, "appDebug": true, "scheduleSlot": slot, "clockHour": hour, "lighting": lighting}

func _starter(rev: int, slot := "REST_DAY", hour := 15, lighting := "DAY") -> Dictionary:
	var p: Dictionary = DemoScene.starter(rev)
	p["coins"] = 1250
	p["shop"] = DemoScene.shop(1250)
	p["styles"] = _styles()
	p["scheduleSlot"] = slot
	p["clockHour"] = hour
	p["lighting"] = lighting
	p["asa"]["outfit"] = "DEFAULT"
	return p

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	_msg("host.hello", _hello())
	var p: Dictionary = _starter(21)
	# Keep Asa idle at first (no immediate routine) by using an empty slot
	p["scheduleSlot"] = ""
	_msg("scene.load", p)
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	asa = ctl.asa
	asa.place_at(Vector2i(2, 2), "S")
	await _wait_frames(36)
	_shot("vc21_room_hud_coins")

	# Prices + in-room shop
	main.toggle_shop()
	await _wait_frames(8)
	_shot("vc21_shop_open")

	# Buy → place ghost (Kotlin would send shop.result + scene.load + edit.mode)
	_msg("shop.result", {"accepted": true, "furnitureId": "rug_doormat", "coins": 1220})
	_msg("edit.mode", {"enabled": true, "pendingFurnitureId": "rug_doormat", "inventory": [
		{"furnitureId": "rug_doormat", "available": 1}, {"furnitureId": "plant_potted", "available": 1}]})
	await _wait_frames(8)
	_shot("vc21_shop_buy_to_place_ghost")

	# Invalid ghost: a solid item on the bed (walkable rugs are allowed to overlap)
	var ed = main.editor
	if ed != null and ed.session != null:
		ed.session.cancel()
		ed.session.begin_place("plant_potted", Vector2i(1, 0))
	await _wait_frames(6)
	_shot("vc21_edit_ghost_invalid")
	if ed != null and ed.session != null:
		ed.session.cancel()
	_msg("edit.mode", {"enabled": false})
	await _wait_frames(4)

	# Edit mode: pick up the sofa (valid ghost)
	_msg("edit.mode", {"enabled": true, "inventory": []})
	if ed != null and ed.session != null:
		ed.session.begin_move("p-sofa")
	await _wait_frames(8)
	_shot("vc21_edit_move_sofa")
	if ed != null and ed.session != null:
		ed.session.cancel()
	_msg("edit.mode", {"enabled": false})
	await _wait_frames(4)

	# Live style: cream wall + tatami floor (Kotlin APPLY_STYLE → scene.load)
	var styled: Dictionary = _starter(22)
	styled["rooms"][0]["wallStyleId"] = "wall_plain_cream"
	styled["rooms"][0]["floorStyleId"] = "floor_tatami_butter"
	styled["styles"] = [
		{"id": "wall_dots_pink", "name": "Tường chấm bi hồng", "surface": "WALL", "unlocked": true, "applied": false},
		{"id": "wall_plain_cream", "name": "Tường kem trơn", "surface": "WALL", "unlocked": true, "applied": true},
		{"id": "floor_wood_cream", "name": "Sàn gỗ kem", "surface": "FLOOR", "unlocked": true, "applied": false},
		{"id": "floor_tatami_butter", "name": "Sàn tatami", "surface": "FLOOR", "unlocked": true, "applied": true},
	]
	styled["scheduleSlot"] = ""
	_msg("scene.load", styled)
	asa.place_at(Vector2i(2, 2), "S")
	await _wait_frames(20)
	main.room_hud._toggle_style_panel()
	await _wait_frames(6)
	_shot("vc21_styles_live")
	main.room_hud.close_style_panel()

	# Paid-house default furnishing: cozy studio 8x7 + LAYOUTS
	var studio := {
		"houseId": "cozy_studio", "revision": 30, "activeRoomId": "studio_main", "coins": 1250,
		"rooms": [DemoScene._room("studio_main", 8, 7, "wall_plain_cream", "floor_tatami_butter", [[0, 5]], [], "Studio")],
		"catalog": DemoScene.catalog(),
		"shop": DemoScene.shop(1250),
		"styles": _styles(),
		"placements": [
			_pl("c-bed", "bed_single_mint", "studio_main", 1, 0),
			_pl("c-lamp", "lamp_round_floor", "studio_main", 0, 0),
			_pl("c-shelf", "bookshelf_open", "studio_main", 7, 0),
			_pl("c-rug", "rug_round_pink", "studio_main", 3, 3),
			_pl("c-sofa", "sofa_mint", "studio_main", 2, 3),
			_pl("c-coffee", "table_coffee_wood", "studio_main", 5, 3),
			_pl("c-desk", "desk_wood", "studio_main", 7, 1),
			_pl("c-plant", "plant_potted", "studio_main", 7, 6),
		],
		"asa": {"outfit": "DEFAULT", "roomId": "studio_main", "pos": {"x": 4, "y": 4}, "facing": "S"},
		"scheduleSlot": "", "clockHour": 15, "lighting": "DAY",
	}
	var cat: Array = studio["catalog"]
	for d in [["bed_single_mint", 2, 1], ["bookshelf_open", 1, 1], ["sofa_mint", 1, 2]]:
		cat.append(_def(d[0], d[1], d[2]))
	_msg("scene.load", studio)
	asa.place_at(Vector2i(4, 4), "S")
	await _wait_frames(24)
	_shot("vc21_furnishing_cozy_studio")

	# Room switcher: dream villa with two named rooms
	var villa: Dictionary = DemoScene.villa(40)
	villa["coins"] = 1250
	villa["shop"] = DemoScene.shop(1250)
	villa["styles"] = _styles()
	villa["rooms"][0]["name"] = "Đại sảnh"
	villa["rooms"][1]["name"] = "Phòng ngủ chính"
	villa["scheduleSlot"] = ""
	_msg("scene.load", villa)
	asa.place_at(Vector2i(7, 6), "S")
	await _wait_frames(24)
	_shot("vc21_room_switcher_living")
	# Simulate the host answering SWITCH_ROOM with a new scene.load of the bedroom
	villa = DemoScene.villa(41)
	villa["activeRoomId"] = "villa_bedroom"
	villa["coins"] = 1250
	villa["shop"] = DemoScene.shop(1250)
	villa["styles"] = _styles()
	villa["rooms"][0]["name"] = "Đại sảnh"
	villa["rooms"][1]["name"] = "Phòng ngủ chính"
	villa["asa"] = {"outfit": "DEFAULT", "roomId": "villa_bedroom", "pos": {"x": 4, "y": 4}, "facing": "S"}
	villa["scheduleSlot"] = ""
	_msg("scene.load", villa)
	asa.place_at(Vector2i(4, 4), "S")
	await _wait_frames(24)
	_shot("vc21_room_switcher_bedroom")

	# Back to starter for day/night, routine, taps
	_msg("host.hello", _hello("REST_DAY", 15, "DAY", true))
	var home: Dictionary = _starter(50)
	home["scheduleSlot"] = ""
	_msg("scene.load", home)
	asa.place_at(Vector2i(2, 2), "S")
	ctl.idle_enabled = false
	ctl.reduced_motion = true
	asa.set_reduced_motion(true)
	await _wait_frames(20)
	_msg("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "REST_DAY", "clockHour": 10, "lighting": "DAY"})
	await _wait_frames(6)
	_shot("vc21_lighting_day")
	_msg("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "EVENING", "clockHour": 18, "lighting": "DUSK"})
	await _wait_frames(6)
	_shot("vc21_lighting_dusk")
	_msg("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "NIGHT", "clockHour": 22, "lighting": "NIGHT"})
	# cancel routine teleport for the lighting shot — then let her sleep
	await _wait_frames(4)
	_shot("vc21_lighting_night")

	# Autonomous night sleep + speech
	ctl._user_override_t = 0.0
	asa.place_at(Vector2i(2, 2), "S")
	_msg("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "NIGHT", "clockHour": 23, "lighting": "NIGHT"})
	_tick_until(func(): return asa.sheet_state() == "sleep")
	await _wait_frames(4)
	_shot("vc21_asa_night_sleep")
	ctl._on_asa_tapped()
	await _wait_frames(6)
	_shot("vc21_tap_asa_speech_sleep")

	# Evening read
	ctl._user_override_t = 0.0
	_msg("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "EVENING", "clockHour": 20, "lighting": "NIGHT"})
	_tick_until(func(): return asa.sheet_state() == "read")
	if ctl.speech != null:
		ctl.speech.clear()
	await _wait_frames(4)
	_shot("vc21_asa_evening_read")
	ctl._on_asa_tapped()
	await _wait_frames(6)
	_shot("vc21_tap_asa_speech_read")
	if ctl.speech != null:
		ctl.speech.clear()

	# User tap furniture: sit on the sofa (override)
	ctl._user_override_t = ctl.USER_OVERRIDE
	asa.interact("p-sofa")
	_tick_until(func(): return asa.sheet_state() == "sit")
	await _wait_frames(4)
	_shot("vc21_tap_furniture_sit")

	print("VC21 features done")
	quit(0)
