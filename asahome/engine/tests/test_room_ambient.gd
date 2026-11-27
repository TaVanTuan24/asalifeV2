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
	# round G UX 11: a rainy day (the date hash) cools the light; the clear day stays clear
	var _was_rain := amb.raining
	amb.set_rain(false)
	t.check(amb.lighting == "DAY" and amb.light_color().a == 0.0, "day overlay is clear")
	amb.set_rain(true)
	# review round J U4: the grey is outside only; inside a rainy day is warm, a touch dimmer, lamps on
	t.check(amb.light_color().a > 0.0 and amb.light_color().r > amb.light_color().b and amb.vignette_strength() > RoomAmbient.VIGNETTE["DAY"] and amb.lamps_lit(), "rain: warm, dimmer light with the lamps on")
	amb.set_rain(false)
	var sky: RoomSky = main.room_surround.sky
	var sky_was: bool = sky.raining
	sky.set_rain(false)
	sky._tick_palette(1.0)
	var c0: Color = sky.cloud_color()
	var p0: Array = sky.palette_now()
	sky.set_rain(true)
	sky._tick_palette(RoomSky.FADE_S + 0.01)   # round M UX 1: the clouds ease with the room light
	t.check(sky.cloud_color().r < c0.r and sky.palette_now()[0] != p0[0], "rain: grey clouds and a greyer sky")
	sky.set_rain(sky_was)
	amb.set_rain(false)   # the rest is about the clock (a rainy day lights the lamps on purpose)
	t.check(amb._glows.is_empty(), "no lamp glow in daytime")

	_push("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "EVENING", "clockHour": 21, "lighting": "NIGHT"})
	await t.process_frame
	t.check(amb.lighting == "NIGHT" and amb.light_color().a > 0.3, "night overlay is visible: a=%s" % amb.light_color().a)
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
	t.check(amb.lighting == "DAY" and (amb._glows.is_empty() or amb.raining), "day turns the glows off (unless it rains: round J lamps on)")

	main.queue_free()
	await t.process_frame
