## Phase 1 "Một ngày với Asa" previews: warm lighting (day / dusk / night), living objects,
## place juice, emote bubbles, wish / gift / diary HUD.
##   xvfb-run -a -s "-screen 0 1600x720x24" godot --rendering-driver opengl3 --resolution 1600x720 \
##     --path asahome/engine --script res://tests/capture_p1slice.gd -- --out=/abs/dir --prefix=p1slice
extends SceneTree

var out := "/workspace/asahome-int-preview"
var prefix := "p1slice"

func _initialize() -> void:
	_run.call_deferred()

func _hello(lighting := "DAY", hour := 12) -> Dictionary:
	return {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin",
		"coins": 1250, "scheduleSlot": "", "clockHour": hour, "lighting": lighting, "soundEnabled": false}

func _msg(main, type: String, payload: Dictionary) -> void:
	main.handle_message({"v": 1, "id": "c-%d" % randi(), "type": type, "payload": payload})

func _shot(name: String, frames := 2) -> void:
	for i in frames:
		await process_frame
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join("%s_%s.png" % [prefix, name]))
	print("P1SLICE ", name)

func _wait(main, sec: float) -> void:
	var n := int(sec * 30.0)
	for i in n:
		await process_frame

func _load(main, lighting: String, hour: int, slot := "", presence := {}) -> void:
	var p: Dictionary = DemoScene.starter(100 + hour)
	p["coins"] = 1250
	p["clockHour"] = hour
	p["lighting"] = lighting
	p["scheduleSlot"] = slot
	if not presence.is_empty():
		p["presence"] = presence
	_msg(main, "scene.load", p)
	await process_frame
	_msg(main, "asa.command", {"command": "SET_AMBIENT", "scheduleSlot": slot, "clockHour": hour, "lighting": lighting})

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
		elif a.begins_with("--prefix="):
			prefix = a.substr(9)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	_msg(main, "host.hello", _hello())
	# skip first-run tips
	if main.room_hud != null and main.room_hud.tip_panel != null:
		main.room_hud._finish_tips()
	var presence := {}
	var fx = load("res://tests/p1_fixtures.gd") if ResourceLoader.exists("res://tests/p1_fixtures.gd") else null
	if fx != null:
		presence = fx.presence()
	for job in [["day", "DAY", 10, ""], ["dusk", "DUSK", 17, "EVENING"], ["night", "NIGHT", 22, "NIGHT"]]:
		await _load(main, job[1], job[2], job[3], presence)
		await _wait(main, 2.5)
		await _shot(job[0])
	# Place juice: patch in a new plant and catch the bounce mid-air + sparkles.
	await _load(main, "DAY", 10, "", presence)
	await _wait(main, 1.5)
	_msg(main, "scene.patch", {"revision": 111, "upserts": [DemoScene._pl("p-new-plant", "plant_small_b", 2, 5, 0, "FLOOR", "", "starter_main")], "removals": []})
	await _wait(main, 0.12)
	await _shot("place_juice", 1)
	await _wait(main, 0.6)
	await _shot("place_after", 1)
	# Living objects: TV + radio on, bare coffee table teacup, evening.
	var p: Dictionary = DemoScene.starter(130)
	p["placements"] = p["placements"].filter(func(pl): return str(pl["placementId"]) != "p-plant-s")
	p["placements"].append(DemoScene._pl("p-tv", "tv_modern", 0, 3, 1, "FLOOR", "", "starter_main"))
	p["placements"].append(DemoScene._pl("p-radio", "radio_retro", 0, 5, 0, "FLOOR", "", "starter_main"))
	p["clockHour"] = 20
	p["lighting"] = "NIGHT"
	p["scheduleSlot"] = ""
	p["coins"] = 1250
	_msg(main, "scene.load", p)
	await process_frame
	main.room_life.on_state["p-tv"] = true
	main.room_life.on_state["p-radio"] = true
	await _wait(main, 1.5)
	var c0 = main.room.asa_layer.get_node_or_null("AsaController")
	c0.speech.clear()
	c0.asa.place_at(Vector2i(2, 2), "S")
	c0.idle_enabled = false
	await _shot("living_night")
	# Emotes: work (sweat) and sleep (zzz) via the schedule routine.
	var ctl = main.room.asa_layer.get_node_or_null("AsaController")
	await _load(main, "DAY", 10, "WORK", presence)
	await _wait(main, 7.0)
	ctl.emote.set_ambient("sweat")
	ctl.emote._amb_t = 0.3
	await _shot("emote_work")
	await _load(main, "NIGHT", 23, "NIGHT", presence)
	await _wait(main, 7.0)
	await _shot("emote_sleep")
	ctl.emote.pop("heart")
	ctl.speech.say("Mình thấy tụi mình thân hơn rồi đó.", ctl.asa)
	await _shot("emote_heart_speech")
	main.queue_free()
	await process_frame
	quit(0)
