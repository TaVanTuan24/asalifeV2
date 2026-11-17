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
	t.check(sur.garden.props_clear_left_hud(), "standing props stay right of the room's left edge (not under the left HUD)")
	t.check((stones[0]["g"] as Vector2).x <= -1.0, "first stepping stone starts at least one tile outside the door wall")
	t.check((stones[3]["g"] as Vector2).x >= -RoomGarden.MARGIN_TILES, "last stepping stone stays on the island plate")
	# Fence / front props depth-sort in front of furniture on an edge tile, any rotation.
	var plant_rect := Rect2(5, 5, 1, 1)
	var bed0 := Rect2(4, 5, 2, 1)
	var bed1 := Rect2(5, 4, 1, 2)
	var fence_y := RoomGarden.depth_rect_for(Vector2(5.5, 7.5), Vector2i(6, 6))
	var fence_x := RoomGarden.depth_rect_for(Vector2(7.5, 5.5), Vector2i(6, 6))
	for pair in [
		["plant", plant_rect],
		["bed_r0", bed0],
		["bed_r1", bed1],
	]:
		var items := [
			{"id": pair[0], "rect": pair[1], "bias": 1},
			{"id": "fence_se", "rect": fence_y, "bias": 0},
		]
		var order: Array = DepthSort.order(items)
		t.check(order[order.size() - 1] == "fence_se", "front fence sorts in front of %s at the floor edge" % pair[0])
		items = [
			{"id": pair[0], "rect": pair[1], "bias": 1},
			{"id": "fence_sw", "rect": fence_x, "bias": 0},
		]
		order = DepthSort.order(items)
		t.check(order[order.size() - 1] == "fence_sw", "right fence sorts in front of %s at the floor edge" % pair[0])
	t.check(sur.garden.prop_nodes.size() >= 4, "fence and standing props are real depth-sorted entities")
	var saw_fence := false
	for n in sur.garden.prop_nodes:
		if str(n.kind).begins_with("fence"):
			saw_fence = true
			t.check(n.get_parent() == main.room.entities, "fence sprites live on the entity layer")
	t.check(saw_fence, "at least one fence segment was spawned as an entity")
	main.room.resort_now()
	var plant: FurnitureNode = null
	for n in main.room.placement_nodes():
		if str(n.placement.get("furnitureId", "")) == "plant_potted":
			plant = n
			break
	if plant != null:
		var max_fence_z := -1000000
		for n in sur.garden.prop_nodes:
			if str(n.kind).begins_with("fence") and n.z_index > max_fence_z:
				max_fence_z = n.z_index
		t.check(max_fence_z > plant.z_index, "live starter: front fence draws in front of the corner plant")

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
	t.check(sur.garden.props_clear_left_hud(), "villa standing props stay out of the left HUD")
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
	t.check(sur.garden.props_clear_left_hud(), "town standing props also stay out of the left HUD")
	t.check(main.room_hud.layer > sur.sky.layer, "loading town does not promote the sky over the HUD")

	# Hard rule: tall props never overlap the floor+wall silhouette; low front
	# props stay within a few px of the floor edge. Checked for every house and
	# all 4 room-footprint rotations (w×h and h×w, twice to cover 0..3).
	var houses := [
		["cottage", Vector2i(6, 6)],
		["villa", Vector2i(16, 12)],
		["town", Vector2i(12, 10)],
	]
	for h in houses:
		for rot in [0, 1, 2, 3]:
			var sz: Vector2i = h[1]
			if (rot & 1) == 1:
				sz = Vector2i(sz.y, sz.x)
			var g := RoomGarden.new()
			g.size = sz
			g.theme = str(h[0])
			var tag := "%s rot%d %dx%d" % [h[0], rot, sz.x, sz.y]
			t.check(g.props_clear_room(), "surround props clear the room silhouette (%s)" % tag)
			t.check(g.props_clear_left_hud(), "surround props stay out of the left HUD (%s)" % tag)
			for it in g.standing_props():
				var name := str(it["n"])
				if RoomGarden.is_tall_prop(name):
					t.check((it["g"] as Vector2).y < float(sz.y) or (it["g"] as Vector2).x >= float(sz.x),
						"tall prop %s is not planted on the front lip (%s)" % [name, tag])
			g.free()
	# Regression: a tree on the front-left (the vc21_bg3 leftover) must fail.
	var bad := {"n": "tree_b", "g": Vector2(3.72, 7.4), "s": 0.86}
	t.check(not RoomGarden.prop_clears_room_at(bad, Vector2i(6, 6)),
		"a front-left tree overlapping the sofa/door is rejected")
	var bad_fence := {"n": "fence_se", "g": Vector2(4.0, 6.4), "s": 1.0}
	t.check(not RoomGarden.prop_clears_room_at(bad_fence, Vector2i(6, 6)),
		"a front fence sitting on the floor edge is rejected")

	main.queue_free()
	await t.process_frame
