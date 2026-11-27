## vc22: clock hands, window shafts, season tint, furniture tap lines.
extends RefCounted

var main: AsaHomeMain
var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "l-%d" % randi(), "type": type, "payload": payload}))

func run(t) -> void:
	var noon := RoomLife.hand_angles(12, 0)
	t.check(is_equal_approx(noon.x, deg_to_rad(-90)) and is_equal_approx(noon.y, deg_to_rad(-90)), "noon hands point up")
	var six := RoomLife.hand_angles(6, 30)
	t.check(abs(six.x - deg_to_rad(105.0)) < 0.05, "6:30 hour hand is between 6 and 7: %s" % six.x)
	t.check(is_equal_approx(six.y, deg_to_rad(90)), "6:30 minute hand points down")
	var autumn: Color = RoomAmbient.season_tint(11)
	t.check(autumn.a > 0.0 and autumn.r > autumn.b, "November is a warm amber wash")
	t.check(RoomAmbient.season_tint(1).b > RoomAmbient.season_tint(1).r, "January is a cool wash")

	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "clockHour": 10, "lighting": "DAY", "reducedMotion": true})
	var sc := DemoScene.starter(5)
	sc["clockHour"] = 10
	sc["lighting"] = "DAY"
	sc["scheduleSlot"] = "WORK"
	_push("scene.load", sc)
	await t.process_frame
	await t.process_frame
	t.check(main.room_life != null, "RoomLife is attached")
	main.room_surround.garden.set_weather("clear")   # review r4: date-hash weather may be rain today
	main.room_life.set_ambient("DAY", 10, true, "vi")
	t.check(main.room_life._clocks.size() >= 1, "starter clock has hands: %d" % main.room_life._clocks.size())
	t.check(main.room_life._shafts.size() >= 1, "starter window has a light shaft: %d" % main.room_life._shafts.size())
	t.check(main.room_life.tap("clock_round", 10) == "Bây giờ là 10 giờ.", "tapping the clock announces the hour")
	t.check(main.room_life.tap("lamp_round_floor", 10) == "Ấm quá đi.", "tapping a lamp has a line")
	t.check(main.room_life.tap("plant_potted", 10) == "Cây xanh tươi quá.", "tapping a plant has a line")
	t.check(main.room_life.tap("sofa_pink", 10) == "", "seats have no life-tap line")
	t.check(main.room_ambient.season_overlay != null and main.room_ambient.season_overlay.color.a > 0.0, "season wash is on")

	# English tap + no shafts at night (day/dawn/dusk only)
	main.room_life.set_ambient("NIGHT", 22, true, "en")
	t.check(main.room_life.tap("clock_round", 22) == "It's 22:00.", "English clock line")
	t.check(not main.room_life.shafts_enabled() and main.room_life._shafts.is_empty(), "no window shafts at night")
	main.room_life.set_ambient("DUSK", 18, true, "vi")
	t.check(main.room_life.shafts_enabled() and main.room_life._shafts.size() >= 1, "dusk restores the window shafts")
	t.check(main.room_life._shaft_color().r > main.room_life._shaft_color().b, "dusk shafts are warm orange")
	main.room_life.set_ambient("DAY", 10, true, "vi")
	# Reduced motion: curtain offset stays put.
	for n in main.room_life._curtains:
		if n is FurnitureNode:
			t.check(n.life_offset == Vector2.ZERO, "reduced motion does not sway the curtain")

	# Rain: outdoor only, forced, frozen under reduced motion
	var garden = main.room_surround.garden
	garden.set_weather("rain")
	t.check(not garden.is_raining(), "reduced motion suppresses rain")
	_push("host.hello", {"protocol": 1, "locale": "vi", "clockHour": 10, "lighting": "DAY", "reducedMotion": false})
	await t.process_frame
	garden.set_weather("rain")
	t.check(garden.is_raining(), "forced rain when motion is allowed")
	var inside := Iso.room_bounds(main.room.size).get_center()
	t.check(not garden._outside_room(inside), "room centre is not outside")
	t.check(garden._outside_room(inside + Vector2(0, 400)), "a point well below the floor is outside")
	garden.set_weather("clear")
	t.check(not garden.is_raining(), "forced clear stops the rain")

	# Room-switch fade: first load is skipped; later room changes play (unless reduced motion)
	t.check(main._room_fade_ready, "first scene.load arms the fade but does not play")
	t.check(not main.room_fade.is_playing(), "no fade on the first load")
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "clockHour": 10, "lighting": "DAY"})
	var villa := DemoScene.villa(40)
	_push("scene.load", villa)
	await t.process_frame
	t.check(main.room_fade.is_playing() and main.room_fade.rect.visible, "changing to a new house/room plays a fade")
	main.room_fade._stop()
	villa = DemoScene.villa(41)
	villa["activeRoomId"] = "villa_bedroom"
	_push("scene.load", villa)
	await t.process_frame
	t.check(main.room_fade.is_playing(), "switching to the bedroom plays a fade")
	main.room_fade._stop()
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true})
	villa = DemoScene.villa(42)
	villa["activeRoomId"] = "villa_living"
	_push("scene.load", villa)
	await t.process_frame
	t.check(not main.room_fade.is_playing(), "reduced motion skips the room fade")

	main.queue_free()
	await t.process_frame
