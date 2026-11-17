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
	main.room_life.set_ambient("DAY", 10, true, "vi")
	t.check(main.room_life._clocks.size() >= 1, "starter clock has hands: %d" % main.room_life._clocks.size())
	t.check(main.room_life._shafts.size() >= 1, "starter window has a light shaft: %d" % main.room_life._shafts.size())
	t.check(main.room_life.tap("clock_round", 10) == "Bây giờ là 10 giờ.", "tapping the clock announces the hour")
	t.check(main.room_life.tap("lamp_round_floor", 10) == "Ấm quá đi.", "tapping a lamp has a line")
	t.check(main.room_life.tap("plant_potted", 10) == "Cây xanh tươi quá.", "tapping a plant has a line")
	t.check(main.room_life.tap("sofa_pink", 10) == "", "seats have no life-tap line")
	t.check(main.room_ambient.season_overlay != null and main.room_ambient.season_overlay.color.a > 0.0, "season wash is on")

	# English tap + night moonlight shaft
	main.room_life.set_ambient("NIGHT", 22, true, "en")
	t.check(main.room_life.tap("clock_round", 22) == "It's 22:00.", "English clock line")
	t.check(main.room_life._shaft_color().b > main.room_life._shaft_color().r, "night shaft is moonlight-blue")
	# Reduced motion: curtain offset stays put.
	for n in main.room_life._curtains:
		if n is FurnitureNode:
			t.check(n.life_offset == Vector2.ZERO, "reduced motion does not sway the curtain")
	main.queue_free()
	await t.process_frame
