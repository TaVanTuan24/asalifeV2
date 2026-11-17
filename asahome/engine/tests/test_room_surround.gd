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
	t.check(sur.garden.soil_tex != null, "soil lip uses a painted soil texture")
	var plate: PackedVector2Array = sur.garden._island_pts()
	t.check(plate.size() == 12, "iso grass plate is a chamfered diamond (4 corners x 3 points)")
	var stones: Array = sur.garden.stepping_stones()
	t.check(stones.size() == 4, "door path is four stepping stones")
	t.check((stones[0]["g"] as Vector2).x < 0.0, "first stepping stone starts outside the left-wall door")
	t.check((stones[3]["g"] as Vector2).x <= (stones[0]["g"] as Vector2).x, "stones walk outward from the door to the island lip")
	var fences: Array = sur.garden.fence_plan()
	t.check(fences.size() >= 4, "a continuous fence is tiled along an island edge")
	var fence_names := {}
	for f in fences:
		fence_names[f["n"]] = true
	t.check(fence_names.has("fence_se") or fence_names.has("fence_sw"), "cottage fence uses the iso-aligned segments")
	var props: Array = sur.garden._layout()
	var tree_count := 0
	for it in props:
		var g: Vector2 = it["g"]
		if str(it["n"]).begins_with("tree"):
			tree_count += 1
			t.check(not (g.x >= 0.0 and g.x <= float(sur.garden.size.x) and g.y < 0.0),
				"trees sit at visible island corners, not hidden behind the far wall")
	t.check(tree_count >= 1, "cottage island has at least one tree")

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

	var town: Dictionary = DemoScene.town(4)
	town["clockHour"] = 14
	town["lighting"] = "DAY"
	_push("scene.load", town)
	await t.process_frame
	t.check(sur.garden.theme == "town" and sur.sky.theme == "town" and sur.garden.size == Vector2i(12, 10),
		"townhouse uses the town theme on a 12x10 island")
	t.check(not sur.garden.doors.is_empty() and sur.garden.doors[0] == Vector2i(0, 8), "town path uses the town_living door")
	var town_fences: Array = sur.garden.fence_plan()
	var town_names := {}
	for f in town_fences:
		town_names[f["n"]] = true
	t.check(town_names.has("hedge") and town_names.has("fence_se"), "town theme mixes a hedge with a front fence")
	t.check(main.room_hud.layer > sur.sky.layer, "loading town does not promote the sky over the HUD")

	main.queue_free()
	await t.process_frame
