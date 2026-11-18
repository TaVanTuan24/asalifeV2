## Phase 2 previews (no new Asa art): bigger 20:9 fit, ...
##   xvfb-run -a -s "-screen 0 1600x720x24" godot --rendering-driver opengl3 --resolution 1600x720 \
##     --path asahome/engine --script res://tests/capture_p2.gd -- --out=/abs/dir --prefix=p2 [--only=fit]
extends SceneTree

var out := "/workspace/asahome-int-preview"
var prefix := "p2"
var only := ""
var fx = preload("res://tests/p1_fixtures.gd")

func _initialize() -> void:
	_run.call_deferred()

func _msg(main, type: String, payload: Dictionary) -> void:
	main.handle_message({"v": 1, "id": "c-%d" % randi(), "type": type, "payload": payload})

func _shot(name: String, frames := 2) -> void:
	for i in frames:
		await process_frame
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join("%s_%s.png" % [prefix, name]))
	print("P2SHOT ", name, " ", img.get_size())

func _wait(sec: float) -> void:
	for i in int(sec * 30.0):
		await process_frame

func _load(main, hour: int, lighting: String, slot: String, presence: Dictionary, minutes := 0) -> void:
	var p: Dictionary = DemoScene.starter(300 + hour)
	p["coins"] = 1250
	p["clockHour"] = hour
	p["lighting"] = lighting
	p["scheduleSlot"] = slot
	if minutes > 0:
		p["scheduleMinutesLeft"] = minutes
	p["presence"] = presence
	_msg(main, "scene.load", p)
	await process_frame

func _want(n: String) -> bool:
	return only == "" or only.split(",").has(n)

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
		elif a.begins_with("--prefix="):
			prefix = a.substr(9)
		elif a.begins_with("--only="):
			only = a.substr(7)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	_msg(main, "host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin",
		"coins": 1250, "clockHour": 10, "lighting": "DAY", "soundEnabled": false})
	main.room_hud._finish_tips()
	await _load(main, 10, "DAY", "WORK", fx.presence(), 65)
	await _wait(3.0)
	if _want("fit"):
		await _shot("fit_20x9")
		print("P2FIT zoom=", main.camera.zoom.x, " fit=", main.camera.fit_zoom, " view=", main.camera.view_size())
	await _extra(main)
	quit(0)

func _asa_screen(main) -> Vector2:
	var a = main.room.asa_layer.get_node("AsaController").asa
	return a.get_global_transform_with_canvas() * Vector2(0, -60)

func _extra(main) -> void:
	if _want("tea"):
		await _tea(main)
	if _want("p2"):
		await _p2(main)
	if _want("visitor"):
		await _visitor(main)
	if _want("p6"):
		await _p6(main)
	if _want("cook"):
		await _cook(main)
	if _want("cookrot"):
		await _cook_rotations(main)
	if _want("meal"):
		await _meal(main)
	if _want("p7"):
		await _p7(main)

## Stove / counter at all 4 rotations with Asa cooking at the inferred front (one panel each).
func _cook_rotations(main) -> void:
	var K = load("res://tests/test_p6_cook.gd")
	for prop in ["kitchen_stove", "kitchen_cabinet"]:
		var sheet := Image.create(4 * 360, 380, false, Image.FORMAT_RGBA8)
		sheet.fill(Color(1, 0.97, 0.93))
		for r in 4:
			var p: Dictionary = K.kitchen_scene(0, false)
			p["revision"] = 200 + r + (10 if prop == "kitchen_cabinet" else 0)
			p["placements"] = [{"placementId": "p-k", "furnitureId": prop, "roomId": "starter_main", "pos": {"x": 2, "y": 2}, "rotation": r, "layer": "FLOOR"}]
			p["clockHour"] = 12
			p["lighting"] = "DAY"
			p["scheduleSlot"] = ""
			p["presence"] = fx.presence()
			_msg(main, "scene.load", p)
			await process_frame
			var ctl = main.room.asa_layer.get_node("AsaController")
			ctl.idle_enabled = false
			ctl.routine_enabled = false
			main.room_companion.close()
			main.room_companion._queue.clear()
			ctl.speech.clear()
			ctl.asa.place_at(Vector2i(4, 4), "S")
			await _wait(0.3)
			ctl.go_cook("p-k", false)
			await _until(ctl, "cook")
			await _wait(0.9)
			ctl.speech.clear()
			await process_frame
			var img: Image = root.get_texture().get_image()
			var k = main.room.placement_node("p-k")
			var kc: Vector2 = k.get_global_transform_with_canvas() * Iso.grid_to_local(Vector2(0.5, 0.5))
			var ac: Vector2 = ctl.asa.get_global_transform_with_canvas() * Vector2(0, -50)
			var c: Vector2 = (kc + ac) * 0.5
			var crop := img.get_region(Rect2i(int(c.x) - 120, int(c.y) - 110, 240, 253))
			crop.resize(360, 380, Image.INTERPOLATE_BILINEAR)
			sheet.blit_rect(crop, Rect2i(0, 0, 360, 380), Vector2i(r * 360, 0))
			print("P2COOKROT ", prop, " rot=", r, " front=", AsaController.cook_front(k), " asa=", ctl.asa.tile, " facing=", ctl.asa.facing, " cooking=", ctl.cook_on)
			ctl.end_cook()
		var nm := "cook_rot_stove" if prop == "kitchen_stove" else "cook_rot_counter"
		sheet.save_png(out.path_join("%s_%s.png" % [prefix, nm]))
		print("P2SHOT ", nm)

## Meal slot: she sits on the sofa (not desk work), and on a desk chair as a plain SIT.
func _meal(main) -> void:
	var p: Dictionary = DemoScene.starter(300)
	p["coins"] = 1250
	p["clockHour"] = 12
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	p["presence"] = fx.presence()
	_msg(main, "scene.load", p)
	await process_frame
	var ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = true
	main.room_companion.close()
	main.room_companion._queue.clear()
	ctl.asa.place_at(Vector2i(2, 2), "S")
	ctl._user_override_t = 0.0
	ctl.set_schedule("MEAL_EAT", 12)
	for i in 900:
		await process_frame
		if ctl.asa.sheet_state() == "sit":
			break
	main._refresh_status()
	await _wait(1.0)
	await _shot("meal_sofa")
	var q: Dictionary = DemoScene.starter(301)
	q["placements"] = q["placements"].filter(func(x): return str(x["placementId"]) != "p-sofa")
	q["clockHour"] = 12
	q["lighting"] = "DAY"
	q["scheduleSlot"] = ""
	q["presence"] = fx.presence()
	_msg(main, "scene.load", q)
	await process_frame
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = true
	main.room_companion.close()
	ctl.asa.place_at(Vector2i(2, 2), "S")
	ctl._user_override_t = 0.0
	ctl.set_schedule("MEAL_EAT", 12)
	for i in 900:
		await process_frame
		if ctl.asa.sheet_state() == "sit":
			break
	main._refresh_status()
	await _wait(1.0)
	await _shot("meal_deskchair")
	ctl.set_schedule("", 12)

func _cook(main) -> void:
	var K = load("res://tests/test_p6_cook.gd")
	var p: Dictionary = K.kitchen_scene(3, true)
	p["coins"] = 1250
	p["clockHour"] = 12
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	p["presence"] = fx.presence()
	_msg(main, "scene.load", p)
	await process_frame
	var ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	main.room_companion.close()
	main.room_companion._queue.clear()
	await _wait(1.0)
	ctl.speech.clear()
	ctl.asa.place_at(Vector2i(1, 2), "S")
	await _wait(0.3)
	ctl._on_placement_tapped("p-stove", Vector2i(2, 5))
	await _until(ctl, "cook")
	main._refresh_status()
	await _wait(0.9)
	await _shot("cook_stove")
	ctl.end_cook()
	# counter (kitchen cabinet), seen from the other side
	ctl.speech.clear()
	ctl.asa.place_at(Vector2i(1, 2), "S")
	await _wait(0.3)
	ctl.go_cook("p-cab")
	await _until(ctl, "cook")
	await _wait(0.9)
	await _shot("cook_counter")
	ctl.end_cook()
	await _facings(main, "cook", "cook_facings", 0.9)

## P7: pajama / office tea, stretch, water, teddy, cook. Per outfit: the five behaviours in the
## room (one crop each, plus full shots of the teddy and the stove) and every state at E/S/W/N.
func _p7(main) -> void:
	var K = load("res://tests/test_p6_cook.gd")
	for o in ["PAJAMA", "OFFICE"]:
		var lo: String = str(o).to_lower()
		var p: Dictionary = K.kitchen_scene(3, true)
		p["revision"] = 400 + (0 if o == "PAJAMA" else 10)
		p["coins"] = 1250
		p["clockHour"] = 12
		p["lighting"] = "DAY"
		p["scheduleSlot"] = ""
		p["presence"] = fx.presence()
		p["asa"]["outfit"] = o
		_msg(main, "scene.load", p)
		await process_frame
		var ctl = main.room.asa_layer.get_node("AsaController")
		ctl.idle_enabled = false
		ctl.routine_enabled = false
		main.room_companion.close()
		main.room_companion._queue.clear()
		ctl.asa.set_outfit(o)
		await _wait(1.0)
		var sheet := Image.create(5 * 300, 320, false, Image.FORMAT_RGBA8)
		sheet.fill(Color(1, 0.97, 0.93))
		var i := 0
		for st in ["stretch", "tea", "water", "teddy", "cook"]:
			ctl.speech.clear()
			ctl.asa.place_at(Vector2i(1, 2), "S")
			await _wait(0.3)
			var mid := 0.62
			match st:
				"stretch":
					ctl._block_slot = "WORK"
					ctl.celebrate_block()
				"tea":
					ctl.go_have_tea()
				"water":
					ctl.go_water("p-plant", false)
				"teddy":
					ctl.go_teddy("", false)
					mid = 1.3
				"cook":
					ctl.go_cook()
					mid = 0.9
			await _until(ctl, st)
			main._refresh_status()
			await _wait(mid)
			ctl.speech.clear()
			await process_frame
			var img: Image = root.get_texture().get_image()
			var c := _asa_screen(main)
			var crop := img.get_region(Rect2i(int(c.x) - 100, int(c.y) - 110, 200, 213))
			crop.resize(300, 320, Image.INTERPOLATE_BILINEAR)
			sheet.blit_rect(crop, Rect2i(0, 0, 300, 320), Vector2i(i * 300, 0))
			print("P2P7 ", o, " ", st, " state=", ctl.asa.sheet_state(), " tile=", ctl.asa.tile, " facing=", ctl.asa.facing, " tex=", ctl.asa.current_clip()["texture"].resource_path.get_file())
			if st in ["teddy", "cook"]:
				await _shot("p7_%s_%s_room" % [lo, st])
			ctl.end_teddy()
			ctl.end_cook()
			await _wait(1.6)
			i += 1
		sheet.save_png(out.path_join("%s_p7_%s_room.png" % [prefix, lo]))
		print("P2SHOT p7_%s_room" % lo)
		# facings in the plain starter room (no stove in front of the test tile)
		await _load(main, 12, "DAY", "", fx.presence())
		ctl = main.room.asa_layer.get_node("AsaController")
		ctl.idle_enabled = false
		ctl.routine_enabled = false
		main.room_companion.close()
		main.room_companion._queue.clear()
		ctl.asa.set_outfit(o)
		await _wait(0.5)
		ctl.speech.clear()
		for st in ["tea", "stretch", "water", "teddy", "cook"]:
			await _facings(main, st, "p7_%s_%s_facings" % [lo, st], {"teddy": 0.5, "cook": 0.9}.get(st, 0.62))

func _facings(main, state: String, name: String, mid: float) -> void:
	var ctl = main.room.asa_layer.get_node("AsaController")
	var sheet := Image.create(4 * 300, 320, false, Image.FORMAT_RGBA8)
	sheet.fill(Color(1, 0.97, 0.93))
	var i := 0
	for f in ["E", "S", "W", "N"]:
		ctl.end_teddy()
		ctl.end_cook()
		ctl.asa.clear_oneshot()
		ctl.asa.place_at(Vector2i(2, 4), f)
		await _wait(0.2)
		ctl.asa.play_oneshot(state, 0.3)
		await _wait(mid)
		await process_frame
		var img: Image = root.get_texture().get_image()
		var c := _asa_screen(main)
		var crop := img.get_region(Rect2i(int(c.x) - 75, int(c.y) - 90, 150, 160))
		crop.resize(300, 320, Image.INTERPOLATE_NEAREST)
		sheet.blit_rect(crop, Rect2i(0, 0, 300, 320), Vector2i(i * 300, 0))
		i += 1
	ctl.asa.clear_oneshot()
	sheet.save_png(out.path_join("%s_%s.png" % [prefix, name]))
	print("P2SHOT ", name)

func _until(ctl, state: String) -> void:
	for i in 600:
		await process_frame
		if ctl.asa.sheet_state() == state:
			break

func _p6(main) -> void:
	await _load(main, 9, "DAY", "", fx.presence())
	var ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	main.room_companion.close()
	main.room_companion._queue.clear()
	await _wait(1.0)
	# stretch at the end of a block
	ctl.speech.clear()
	ctl.asa.place_at(Vector2i(2, 4), "S")
	await _wait(0.3)
	ctl._block_slot = "HEALTH"
	ctl.celebrate_block()
	main._refresh_status()
	await _wait(0.6)
	await _shot("stretch_block")
	await _wait(1.5)
	await _facings(main, "stretch", "stretch_facings", 0.62)
	# water: tap the plant
	ctl.speech.clear()
	ctl.asa.place_at(Vector2i(2, 4), "S")
	await _wait(0.3)
	ctl._on_placement_tapped("p-plant", Vector2i(5, 5))
	await _until(ctl, "water")
	main._refresh_status()
	await _wait(0.6)
	await _shot("water_plant")
	await _wait(1.5)
	await _facings(main, "water", "water_facings", 0.62)
	# teddy beside the teddy prop (prop hidden while she holds it)
	ctl.speech.clear()
	ctl.asa.place_at(Vector2i(2, 4), "S")
	await _wait(0.3)
	ctl.go_teddy()
	await _until(ctl, "teddy")
	await _wait(1.3)
	await _shot("teddy_prop")
	ctl.end_teddy()
	# no teddy prop in the room: on the rug
	var ted = main.room.placement_node("p-teddy")
	ted.visible = false
	ctl.speech.clear()
	ctl.asa.place_at(Vector2i(2, 4), "S")
	await _wait(0.3)
	ctl.go_teddy("", false)
	await _until(ctl, "teddy")
	await _wait(1.3)
	await _shot("teddy_rug")
	ctl.end_teddy()
	ted.visible = true
	await _facings(main, "teddy", "teddy_facings", 0.5)

func _visitor(main) -> void:
	await _load(main, 16, "DAY", "", fx.presence())
	var ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	main.room_companion.close()
	main.room_companion._queue.clear()
	await _wait(1.0)
	var v = main.room_visitor
	v.garden = null
	v.arrive()
	await _wait(1.0)
	await _shot("visitor_flying")
	for i in 600:
		await process_frame
		if v.phase == "stay":
			break
	await _wait(0.8)
	await _shot("visitor_bird")

func _p2(main) -> void:
	var ctl = main.room.asa_layer.get_node("AsaController")
	var comp = main.room_companion
	comp.close()
	comp._queue.clear()
	ctl.idle_enabled = false
	# a moment photo for the album (on-device user://album)
	ctl.asa.place_at(Vector2i(3, 4), "S")
	await _wait(0.6)
	comp.take_photo("first_day")
	comp.take_photo("bond_3")
	# Asa leaves for a walk after the first AsaLife task
	_msg(main, "host.presence", fx.p2("away", 60))
	await _wait(1.4)
	await _shot("walk_leaving")
	await _wait(6.0)
	main._refresh_status()
	await _shot("walk_away")
	# back with a souvenir
	_msg(main, "host.presence", fx.p2("back", 0, true))
	await _wait(1.2)
	await _shot("walk_return")
	for i in 600:
		await process_frame
		if comp.mode == "walk":
			break
	await _wait(0.8)
	await _shot("walk_souvenir")
	comp.close()
	comp._queue.clear()
	# album + sets tabs
	comp.open_card("diary")
	comp.switch_tab("album")
	await _wait(0.4)
	await _shot("album")
	comp.switch_tab("sets")
	await _wait(0.4)
	await _shot("sets")
	comp.close()
	# set complete -> fairy lights, at night
	await _load(main, 21, "NIGHT", "EVENING", fx.p2("none", 0, false, true))
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	await _wait(3.0)
	main.room_companion.close()
	await _shot("garland_night")
	# today's picks in the shop
	var items: Array = main.room_shop._items
	var ids: Array = []
	for it in items:
		if typeof(it) == TYPE_DICTIONARY and int(it.get("owned", 0)) == 0 and bool(it.get("unlocked", true)):
			ids.append(str(it.get("furnitureId", "")))
	var fp := fx.p2("none", 0, false, true)
	fp["featured"] = ids.slice(0, 4)
	_msg(main, "host.presence", fp)
	await _wait(0.3)
	main.room_shop.open()
	await _wait(0.6)
	await _shot("shop_today")
	main.room_shop.close()

func _tea(main) -> void:
	var ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	main.room_companion.close()
	main.room_companion._queue.clear()
	ctl.asa.place_at(Vector2i(0, 5), "E")
	await _wait(0.5)
	var props: Array = ctl.tea_props()
	ctl.go_have_tea(str(props[0].placement_id) if not props.is_empty() else "")
	for i in 400:
		await process_frame
		if ctl.asa.sheet_state() == "tea":
			break
	await _wait(0.55)
	await _shot("tea_room")
	# the four facings side by side (crops around Asa, 2x)
	var sheet := Image.create(4 * 300, 320, false, Image.FORMAT_RGBA8)
	sheet.fill(Color(1, 0.97, 0.93))
	var i := 0
	for f in ["E", "S", "W", "N"]:
		ctl.asa.clear_oneshot()
		ctl.asa.place_at(Vector2i(2, 4), f)
		await _wait(0.2)
		ctl.asa.play_oneshot("tea", 0.3)
		await _wait(0.6)
		await process_frame
		var img: Image = root.get_texture().get_image()
		var c := _asa_screen(main)
		var crop := img.get_region(Rect2i(int(c.x) - 75, int(c.y) - 90, 150, 160))
		crop.resize(300, 320, Image.INTERPOLATE_NEAREST)
		sheet.blit_rect(crop, Rect2i(0, 0, 300, 320), Vector2i(i * 300, 0))
		i += 1
	sheet.save_png(out.path_join("%s_tea_facings.png" % prefix))
	print("P2SHOT tea_facings")
