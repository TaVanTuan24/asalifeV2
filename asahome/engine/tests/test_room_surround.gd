## vc21 outdoor surround: sky + garden island around the room, per-house theme,
## lighting variants, reduced-motion freeze, and no overlap with the HUD / cutout.
extends RefCounted

var main: AsaHomeMain
var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "bg-%d" % randi(), "type": type, "payload": payload}))

func run(t) -> void:
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)

	var sur: RoomSurround = main.room_surround
	t.check(sur != null and sur.sky != null and sur.garden != null, "surround, sky and garden exist")
	t.check(sur.sky.layer < 0 and sur.sky.layer < main.room_ambient.layer and sur.sky.layer < main.room_hud.layer,
		"sky CanvasLayer is behind the room tint and the HUD (not over the cutout/UI)")
	t.check(sur.garden.z_index < AsaRoom.Z_FLOOR and sur.garden.get_parent() == main.room,
		"garden sits under the floor, as a child of the room")
	t.check(sur.sky.get_node("Gradient").mouse_filter == Control.MOUSE_FILTER_IGNORE,
		"sky gradient ignores mouse so taps still reach the room")
	var stock := main.get_node_or_null("Background")
	t.check(stock != null and stock.get_node("ColorRect").visible == false,
		"stock pastel ColorRect is hidden in favour of the sky")
	t.check(sur.sky.layer == -10, "sky uses the backdrop layer behind the room")
	t.check(RoomSurround.theme_of("starter_room") == "cottage" and RoomSurround.theme_of("cozy_studio") == "cottage"
		and RoomSurround.theme_of("dream_villa") == "villa"
		and RoomSurround.theme_of("townhouse") == "town" and RoomSurround.theme_of("modern_apartment") == "town",
		"house ids map to the three cheap themes")

	_push("host.hello", {"protocol": 1, "locale": "vi", "clockHour": 12, "lighting": "DAY", "reducedMotion": false})
	var starter: Dictionary = DemoScene.starter(3)
	starter["clockHour"] = 12
	starter["lighting"] = "DAY"
	_push("scene.load", starter)
	await t.process_frame
	t.check(sur.garden.theme == "cottage" and sur.sky.theme == "cottage" and sur.garden.size == Vector2i(6, 6),
		"starter_room uses the cottage theme on a 6x6 island")
	t.check(sur.sky.lighting == "DAY" and sur.garden.lighting == "DAY", "day lighting reaches the sky and garden")
	t.check(not sur.garden.doors.is_empty() and sur.garden.doors[0] == Vector2i(0, 4), "garden path uses the starter door")
	t.check(sur.sky.atlas != null and sur.garden.atlas != null and sur.garden.grass_tex != null,
		"surround atlas loaded (grass plate is a real texture)")

	_push("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "EVENING", "clockHour": 18, "lighting": "DUSK"})
	await t.process_frame
	t.check(sur.sky.lighting == "DUSK" and sur.garden.lighting == "DUSK", "dusk lighting is shared")

	_push("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "NIGHT", "clockHour": 22, "lighting": "NIGHT"})
	await t.process_frame
	t.check(sur.sky.lighting == "NIGHT" and sur.garden.lighting == "NIGHT", "night lighting shows the night sky")
	t.check(sur.sky._stars.size() >= 20, "night sky has a star field")

	# reduced motion freezes cloud / leaf / firefly clocks
	var sky_t: float = sur.sky._t
	var garden_t: float = sur.garden._t
	sur.sky.reduced_motion = true
	sur.garden.reduced_motion = true
	sur.sky._process(0.5)
	sur.garden._process(0.5)
	t.check(sur.sky._t == sky_t and sur.garden._t == garden_t, "reduced motion freezes sky and garden motion")
	sur.sky.reduced_motion = false
	sur.garden.reduced_motion = false

	var villa: Dictionary = DemoScene.villa(8)
	villa["clockHour"] = 15
	villa["lighting"] = "DAY"
	_push("scene.load", villa)
	await t.process_frame
	t.check(sur.garden.theme == "villa" and sur.sky.theme == "villa" and sur.garden.size == Vector2i(16, 12),
		"dream_villa uses the villa theme on a 16x12 island")
	t.check(main.room_hud.layer > sur.sky.layer and main.entry_cover.layer > sur.sky.layer,
		"switching house does not promote the sky over the HUD or the entry cover")

	main.queue_free()
	await t.process_frame
