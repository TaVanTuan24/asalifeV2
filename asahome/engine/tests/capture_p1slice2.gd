## Phase 1 chunk 3 previews: G6 dock + coin jar + chips, gift box card (closed / revealed), wish card,
## diary, A1 countdown status, welcome back.
##   xvfb-run -a -s "-screen 0 1600x720x24" godot --rendering-driver opengl3 --resolution 1600x720 \
##     --path asahome/engine --script res://tests/capture_p1slice2.gd -- --out=/abs/dir --prefix=p1slice2
extends SceneTree

var out := "/workspace/asahome-int-preview"
var prefix := "p1slice2"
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
	print("P1SLICE2 ", name)

func _wait(sec: float) -> void:
	for i in int(sec * 30.0):
		await process_frame

func _load(main, hour: int, lighting: String, slot: String, presence: Dictionary, minutes := 0) -> void:
	var p: Dictionary = DemoScene.starter(200 + hour)
	p["coins"] = 1250
	p["clockHour"] = hour
	p["lighting"] = lighting
	p["scheduleSlot"] = slot
	if minutes > 0:
		p["scheduleMinutesLeft"] = minutes
	p["presence"] = presence
	_msg(main, "scene.load", p)
	await process_frame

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
	_msg(main, "host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": false, "authoritative": "kotlin",
		"coins": 1250, "clockHour": 10, "lighting": "DAY", "soundEnabled": false})
	main.room_hud._finish_tips()
	await _load(main, 10, "DAY", "WORK", fx.presence(), 25)
	await _wait(3.0)
	await _shot("hud_day")
	main.room_hud.btn_gift.pressed.emit()
	await _wait(0.8)
	await _shot("gift_closed")
	main.room_companion._on_action()
	await _wait(0.3)
	_msg(main, "host.presence", fx.gift_opened())
	await _wait(0.35)
	await _shot("gift_reveal", 1)
	await _wait(1.2)
	await _shot("gift_after", 1)
	main.room_companion.close()
	main.room_hud.btn_wish.pressed.emit()
	await _wait(0.5)
	await _shot("wish_card")
	main.room_companion.close()
	main.room_hud.btn_diary.pressed.emit()
	await _wait(0.5)
	await _shot("diary")
	main.room_companion._turn(1)
	await _wait(0.3)
	await _shot("diary_yesterday")
	main.room_companion.close()
	# night + welcome back after days away
	await _load(main, 21, "NIGHT", "EVENING", fx.presence(true, true, true))
	await _wait(4.5)
	await _shot("welcome_night")
	# 1280x720 (16:9) layout check
	main.layout_size_override = Vector2(1280, 720)
	root.get_window().size = Vector2i(1280, 720)
	main.apply_screen_layout()
	await _wait(0.6)
	await _shot("hud_16x9")
	quit()
