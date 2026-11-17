## Day/night overlay and lamp glow from the device clock.
extends RefCounted

var main: AsaHomeMain
var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "a-%d" % randi(), "type": type, "payload": payload}))

func run(t) -> void:
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	t.check(main.room_ambient != null and main.room_ambient.layer < main.room_hud.layer, "ambient below the HUD")
	t.check(RoomAmbient.lighting_of(6) == "DAWN" and RoomAmbient.lighting_of(12) == "DAY" and RoomAmbient.lighting_of(18) == "DUSK" and RoomAmbient.lighting_of(23) == "NIGHT", "hour bands")
	_push("host.hello", {"protocol": 1, "locale": "vi", "clockHour": 12, "lighting": "DAY"})
	var sc := DemoScene.starter(3)
	sc["clockHour"] = 12
	sc["lighting"] = "DAY"
	_push("scene.load", sc)
	await t.process_frame
	var amb: RoomAmbient = main.room_ambient
	t.check(amb.lighting == "DAY" and amb.overlay.color.a == 0.0, "day overlay is clear")
	t.check(amb._glows.is_empty(), "no lamp glow in daytime")

	_push("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "EVENING", "clockHour": 21, "lighting": "NIGHT"})
	await t.process_frame
	t.check(amb.lighting == "NIGHT" and amb.overlay.color.a > 0.3, "night overlay is visible: a=%s" % amb.overlay.color.a)
	t.check(amb.is_nightish(), "night is nightish")
	t.check(amb._glows.size() >= 1, "floor lamp glows at night: %d" % amb._glows.size())
	var glow: Node2D = amb._glows[0]["node"]
	t.check(glow != null and glow.visible, "glow node is visible")
	t.check(amb.glow_layer.layer > amb.layer, "glows sit above the dark overlay")

	# Reduced motion: tint stays, pulse is frozen
	amb.reduced_motion = true
	var scale_before: Vector2 = glow.scale
	amb._process(0.5)
	t.check(glow.scale == Vector2.ONE or glow.scale == scale_before, "reduced motion does not pulse the glow")

	_push("asa.command", {"command": "SET_AMBIENT", "clockHour": 8, "lighting": "DAY"})
	await t.process_frame
	t.check(amb.lighting == "DAY" and amb._glows.is_empty(), "day turns the glows off")

	main.queue_free()
	await t.process_frame
