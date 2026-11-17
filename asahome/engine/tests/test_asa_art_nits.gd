## vc21 art nits: L-sofa sitBias/nudge, bunk sleep nudge, bed footboard overlays.
extends RefCounted

const DT := 1.0 / 60.0
var main: AsaHomeMain
var tr
var ctl: AsaController
var asa: AsaCharacter
var rev := 80

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "n-%d" % randi(), "type": type, "payload": payload}))

func _run_until(cond: Callable, max_s := 30.0) -> bool:
	var t := 0.0
	while t < max_s:
		if cond.call():
			return true
		ctl.tick(DT)
		t += DT
	return bool(cond.call())

func _load(fid: String, w: int, h: int, rot: int) -> void:
	rev += 1
	var p: Dictionary = DemoScene.starter(rev)
	p["catalog"].append({"furnitureId": fid, "footprint": {"w": w, "h": h}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": fid, "walkable": false, "interactionSpots": []})
	p["placements"] = [{"placementId": "item", "furnitureId": fid, "roomId": "starter_main", "pos": {"x": 2, "y": 2}, "rotation": rot, "layer": "FLOOR"}]
	p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 0, "y": 5}, "facing": "S"}
	_push("scene.load", p)

func _pose() -> bool:
	asa.place_at(Vector2i(0, 5), "S")
	asa.speed = 20.0
	asa.interact("item")
	return _run_until(func(): return asa.is_posing())

func _find_front(fid: String):
	var stack: Array = [main.room]
	while not stack.is_empty():
		var n = stack.pop_back()
		for c in n.get_children():
			if c is FrontOverlay and c.furniture != null and str(c.furniture.furniture_id) == fid:
				return c
			stack.append(c)
	return null

func run(t) -> void:
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	asa = ctl.asa
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true})

	_load("sofa_long_lavender", 2, 2, 2)
	t.check(_pose() and asa.depth_bias() == 1, "long sofa r2 (facing W) uses sitBias +1, not the W default -1")
	t.check(asa.sit_offset().x == 44.0 and asa.sit_offset().y == 28.0, "long sofa r2 nudge: %s" % str(asa.sit_offset()))

	_load("sofa_long_lavender", 2, 2, 3)
	t.check(_pose() and asa.depth_bias() == 1, "long sofa r3 (facing N) uses sitBias +1")
	t.check(asa.sit_offset().x == -16.0 and asa.sit_offset().y == 44.0, "long sofa r3 nudge: %s" % str(asa.sit_offset()))

	_load("sofa_corner_peach", 2, 2, 2)
	t.check(_pose() and asa.depth_bias() == 1, "corner sofa r2 sitBias +1")
	t.check(asa.sit_offset().y > 0.0, "corner sofa r2 downward nudge: %s" % str(asa.sit_offset()))

	_load("bed_bunk_sky", 2, 1, 0)
	t.check(_pose() and asa.sleep_offset() == Vector2(0, 8), "bunk sleep nudge tucks hair under the rail")
	t.check(_find_front("bed_bunk_sky") != null, "bunk keeps its front-rail overlay")

	_load("bed_single_pink", 2, 1, 2)
	t.check(_pose(), "sleeps on the single bed at r2")
	var sngl = _find_front("bed_single_pink")
	t.check(sngl != null and not sngl.frame.is_empty(), "single bed r2 has a footboard overlay")

	_load("bed_double_lavender", 2, 2, 2)
	t.check(_pose(), "sleeps on the double bed at r2")
	var dbl = _find_front("bed_double_lavender")
	t.check(dbl != null and not dbl.frame.is_empty(), "double bed r2 has a footboard overlay")

	_load("stool_bar_mint", 1, 1, 2)
	t.check(_pose() and asa.depth_bias() == 1, "backless stool r2 (facing W) uses sitBias +1, not the W default -1")

	# READ: Asa stays visible in front of both shelves at every rotation, standing
	# on the screen-near approach tile (not on top of / behind the cabinet).
	var wide_stand := [[Vector2i(3, 2), "W"], [Vector2i(3, 3), "N"], [Vector2i(1, 3), "E"], [Vector2i(2, 3), "N"]]
	var open_stand := [[Vector2i(3, 2), "W"], [Vector2i(2, 3), "N"], [Vector2i(3, 2), "W"], [Vector2i(2, 3), "N"]]
	for fid in ["bookshelf_wide", "bookshelf_open"]:
		var fpw := 1 if fid == "bookshelf_open" else 1
		var fph := 1 if fid == "bookshelf_open" else 2
		var want = open_stand if fid == "bookshelf_open" else wide_stand
		for rot in 4:
			_load(fid, fpw, fph, rot)
			t.check(_pose() and asa.sheet_state() == "read", "%s r%d: reads" % [fid, rot])
			t.check(asa.depth_bias() == 1, "%s r%d: bias +1" % [fid, rot])
			var sh = main.room.placement_node("item")
			t.check(sh != null and _z_before(sh, asa), "%s r%d: shelf is drawn before Asa (visible)" % [fid, rot])
			t.check(asa.depth_rect() == Rect2(sh.tile_rect), "%s r%d: shares shelf depth rect" % [fid, rot])
			var stand: Vector2i = want[rot][0]
			t.check(asa.facing == want[rot][1] and asa.pos_g == Vector2(stand) + Vector2(0.5, 0.5),
				"%s r%d: stands on %s facing %s (got tile-centre %s facing %s)" % [fid, rot, stand, want[rot][1], asa.pos_g, asa.facing])
			t.check(not Rect2i(sh.tile_rect).has_point(stand), "%s r%d: stand tile is outside the footprint" % [fid, rot])

	main.queue_free()
	await t.process_frame

func _z_before(a: Node2D, b: Node2D) -> bool:
	main.room.resort_now()
	return a.z_index < b.z_index
