## Wave 1 previews (home review): companion camera, overview + hint, occlusion fade, one status
## chip + collapsed / expanded dock, mood bubble above Asa, tap hearts, journal stats, tabs.
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_w1.gd -- --out=/abs/dir
extends SceneTree

var out := "/tmp/w1"

func _initialize() -> void:
	_run.call_deferred()

func _frames(n: int) -> void:
	for i in n:
		await process_frame

func _shot(name: String) -> void:
	await RenderingServer.frame_post_draw
	root.get_texture().get_image().save_png(out.path_join(name))
	print("SHOT ", out.path_join(name))

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	RoomHud.preview_release = true   # previews show the release HUD (no debug buttons, no FPS)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin", "coins": 120, "soundEnabled": false}})
	main.room_hud._finish_tips()
	main.room_hud.set_flag("camera_hint", true)
	main.room_companion.mood_path = "user://w1_capture_mood.json"
	DirAccess.remove_absolute(ProjectSettings.globalize_path(main.room_companion.mood_path))
	var p: Dictionary = DemoScene.starter(951)
	p["placements"].append({"placementId": "w1-ward", "furnitureId": "bookshelf_wide", "roomId": "starter_main", "pos": {"x": 5, "y": 3}, "rotation": 0, "layer": "FLOOR"})
	p["clockHour"] = 15
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 2, "y": 2}, "facing": "S"}
	main.handle_message({"v": 1, "id": "s1", "type": "scene.load", "payload": p})
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	if ctl.speech != null:
		ctl.speech.clear()
	await _frames(20)
	main.room_hud.set_dock_expanded(false)
	await _frames(4)
	await _shot("w1_companion_collapsed_dock.png")
	main.room_hud.set_dock_expanded(true)
	await _frames(4)
	await _shot("w1_companion_expanded_dock.png")
	main.room_hud.set_dock_expanded(false)
	main._on_double_tap(Vector2.ZERO)
	await _frames(60)
	await _shot("w1_overview_double_tap.png")
	main._on_double_tap(Vector2.ZERO)
	ctl.asa.place_at(Vector2i(3, 3))
	main.room.resort_now()
	main.camera.enter_companion(ctl.asa, true)
	await _frames(40)
	await _shot("w1_occlusion_fade.png")
	ctl.asa.place_at(Vector2i(2, 2))
	main.room.resort_now()
	main.camera.enter_companion(ctl.asa, true)
	await _frames(20)
	main.room_companion.offer_mood()
	await _frames(10)
	await _shot("w1_mood_bubble.png")
	main.room_companion.hide_mood_strip()
	ctl.tap_juice()
	await _frames(6)
	await _shot("w1_tap_hearts.png")
	await _frames(40)
	main.room_companion.open_card("diary")
	await _frames(10)
	await _shot("w1_journal_stats_tabs.png")
	main.room_companion.close()
	DirAccess.remove_absolute(ProjectSettings.globalize_path(main.room_companion.mood_path))
	quit(0)
