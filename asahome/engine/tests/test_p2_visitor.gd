## Phase 2 C5: the little garden visitor (procedural bird). Day/dusk only, not in rain,
## off with reduced motion, lands outside the room, leaves on its own, Asa notices it.
extends RefCounted

var fx = preload("res://tests/p1_fixtures.gd")

func _push(tr, type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _run(v: RoomVisitor, sec: float) -> void:
	for i in int(sec * 30.0):
		v.step(1.0 / 30.0)

func run(t) -> void:
	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	var tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push(tr, "host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": false, "authoritative": "kotlin", "coins": 500})
	main.room_hud._finish_tips()
	_push(tr, "scene.load", DemoScene.starter(6))
	await t.process_frame
	var v: RoomVisitor = main.room_visitor
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	t.check(v != null and v.get_parent() == main.room, "visitor lives in the room layer")
	t.check(v.phase == "idle" and not v.visible, "no bird right away")
	# a slow first frame in the full run may already have ticked a few seconds off the wait
	t.check(v._wait >= RoomVisitor.FIRST_DELAY.x - 8.0 and v._wait <= RoomVisitor.FIRST_DELAY.y, "first visit after 25-45 s (%.1f)" % v._wait)
	# landing spot is on the grass, outside the floor diamond
	var g: Vector2 = Iso.local_to_grid(v.landing())
	t.check(g.x > float(main.room.size.x) + 0.5, "lands outside the room (grid x %.2f)" % g.x)
	# day + clear: arrives, lands, Asa notices
	v.garden = null
	v.ambient = null
	v.lighting = "DAY"
	v.set_process(false)
	ctl.speech.clear()
	if main.room_companion.is_open():
		main.room_companion.close()
	# round L: the line needs the bird itself in view (not the node origin): the whole garden on screen
	main.camera.enter_overview()
	main.camera.companion = false
	main.camera.target_zoom = main.camera.min_zoom()
	main.camera.target_pos = v.get_global_transform() * v.landing()
	main.camera._snap()
	main.camera.set_process(false)   # (the test viewport is square: hold the view on the garden)
	v._wait = 0.05
	_run(v, 0.2)
	t.check(v.phase == "in" and v.visible and v.visits == 1, "day: the bird flies in")
	_run(v, RoomVisitor.FLY_TIME + 0.1)
	t.check(v.phase == "stay" and v.pos.distance_to(v.landing()) < 11.5, "lands on the grass (%s %.1f)" % [v.phase, v.pos.distance_to(v.landing())])  # one hop (10 px along the slope, 11.2 px) may already start in the extra 0.1 s
	t.check(ctl.last_line_id.begins_with("visitor_bird"), "Asa notices it (%s) bird at %s in %s, on=%s" % [ctl.last_line_id, main.bird_screen_point(), main.room_hud.free_view(), main.bird_on_screen()])
	main.camera.set_process(true)
	main.camera.reset_view()
	_run(v, 3.0)
	t.check(absf(v.pos.x - v.landing().x) <= 30.5, "hops stay near the landing spot")
	_run(v, RoomVisitor.STAY.y + 0.2)
	t.check(v.phase == "out" or v.phase == "idle", "leaves on its own after a short stay")
	_run(v, RoomVisitor.FLY_TIME + 0.2)
	t.check(v.phase == "idle" and not v.visible, "gone again")
	# the stay is random (STAY.x..STAY.y) and the run above always covers the longest one,
	# so the idle countdown may already have ticked up to (STAY.y - STAY.x) + 3.4 s
	var slack := RoomVisitor.STAY.y - RoomVisitor.STAY.x + 4.0
	t.check(v._wait >= RoomVisitor.GAP.x - slack and v._wait <= RoomVisitor.GAP.y, "next visit 3-5 min later (%.1f)" % v._wait)
	# night: never comes; dusk is fine
	v.lighting = "NIGHT"
	t.check(not v.allowed(), "no bird at night")
	v.lighting = "DUSK"
	t.check(v.allowed(), "dusk is fine")
	v._wait = 0.01
	v.lighting = "NIGHT"
	_run(v, 1.0)
	t.check(v.phase == "idle", "night keeps it away even when due")
	# night falls while it is visiting -> it flies off
	v.lighting = "DAY"
	v.arrive()
	_run(v, RoomVisitor.FLY_TIME + 0.1)
	v.set_lighting("NIGHT")
	t.check(v.phase == "out", "night falls: it leaves")
	_run(v, RoomVisitor.FLY_TIME + 0.2)
	# reduced motion -> off
	v.lighting = "DAY"
	_push(tr, "host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "soundEnabled": false, "authoritative": "kotlin", "coins": 500})
	await t.process_frame
	if v.garden != null:
		v.garden.set_weather("clear")
	t.check(v.reduced_motion and v.allowed(), "reduced motion (review r4): the bird still visits, shown still")
	v.reduced_motion = false
	v.reduced_motion = false
	# rain (garden weather) -> no visitor
	v.garden = main.room_surround.garden
	main.room_surround.garden.reduced_motion = false
	main.room_surround.garden.set_weather("rain")
	t.check(not v.allowed(), "no bird in the rain")
	main.room_surround.garden.set_weather("clear")
	t.check(v.allowed(), "clear again: allowed")
	# Asa away on her walk -> bird can still come, but she does not talk
	v.garden = null
	ctl.last_line_id = ""
	ctl.away = true
	v.arrive()
	_run(v, RoomVisitor.FLY_TIME + 0.1)
	t.check(ctl.last_line_id == "", "Asa is out: no line")
	ctl.away = false
	# purely decorative: nothing sent to Kotlin
	var sent := 0
	for s in tr.received:
		if "visitor" in s:
			sent += 1
	t.check(sent == 0, "nothing about the visitor goes to Kotlin")
	t.check(AsaLines.pool("visitor_bird").size() >= 6, "round E: at least six visitor lines")
	main.queue_free()
	await t.process_frame
