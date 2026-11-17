## vc18 landscape layout: navigation column left, editor column right, room fitted between them with
## the 8% margin, safe-area (cutout) insets respected, entry cover hides the room until scene.load.
extends RefCounted

var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "h-%d" % randi(), "type": type, "payload": payload}))

func _room_rect(cam: IsoCamera) -> Rect2:
	var a := (cam.bounds.position - cam.position) * cam.zoom.x + cam.view_size() * 0.5
	var b := (cam.bounds.end - cam.position) * cam.zoom.x + cam.view_size() * 0.5
	return Rect2(a, b - a)

func run(t) -> void:
	# pure layout + camera on a POCO F5 landscape canvas (2400x1080 px -> 1600x720 units)
	var vs := Vector2(1600, 720)
	var l := ScreenLayout.make(vs)
	t.check(l.landscape, "1600x720 is landscape")
	var cam := IsoCamera.new()
	cam.reduced_motion = true
	t.root.add_child(cam)
	await t.process_frame
	cam.view_override = vs
	cam.inset_lt = l.camera_inset_lt()
	cam.inset_rb = l.camera_inset_rb()
	cam.fit_to(Iso.room_bounds(Vector2i(6, 6)))
	var fr := cam.free_rect()
	var r := _room_rect(cam)
	t.check(fr.position.x >= ScreenLayout.LEFT_W and fr.end.x <= vs.x - ScreenLayout.RIGHT_W, "free area excludes both HUD columns: %s" % fr)
	t.check(absf(r.size.y / fr.size.y - 0.84) < 0.005 or absf(r.size.x / fr.size.x - 0.84) < 0.005, "room fills the free area with 8%% margin: %s in %s" % [r, fr])
	t.check(fr.grow(0.5).encloses(r), "room inside the free area")
	t.check(r.get_center().distance_to(fr.get_center()) < 0.5, "room centred in the free area (landscape: no portrait drop)")
	# cutout on the left (e.g. 40 units): everything shifts right
	var lc := ScreenLayout.make(vs, Vector2(40, 0), Vector2.ZERO)
	t.check(lc.left_column_x() == 56.0 and lc.camera_inset_lt().x == l.camera_inset_lt().x + 40, "left cutout inset shifts the nav column and the camera area")
	var rc := ScreenLayout.make(vs, Vector2.ZERO, Vector2(40, 24))
	t.check(rc.right_column_x() + ScreenLayout.RIGHT_W <= vs.x - 40 - ScreenLayout.PAD + 0.01 and rc.bottom_y() == vs.y - 24 - ScreenLayout.PAD, "right/bottom insets respected")
	cam.queue_free()

	# full scene in the headless landscape viewport (project 1280x720)
	var main: AsaHomeMain = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	t.check(main.layout.landscape, "project viewport is landscape (sensorLandscape)")
	t.check(main.entry_cover.visible and not main.entry_cover.done, "entry cover up before the first scene.load")
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin", "coins": 50})
	_push("scene.load", DemoScene.starter(5))
	await t.process_frame
	t.check(main.entry_cover.done and not main.entry_cover.visible, "cover gone after scene.load (reduced motion: instant)")
	var room_r := _room_rect(main.camera)
	var hud := main.room_hud
	var ok := true
	for c in [hud.btn_back, hud.btn_shop, hud.btn_inventory, hud.coins_label, main.editor.hud.btn_toggle, main.editor.hud.btn_add]:
		if c.get_global_rect().intersects(room_r):
			ok = false
			t.check(false, "%s overlaps the room: %s vs %s" % [c.name, c.get_global_rect(), room_r])
	t.check(ok, "no HUD control overlaps the room rect %s" % room_r)
	t.check(hud.btn_shop.get_global_rect().position.y > hud.btn_back.get_global_rect().end.y - 0.5, "landscape: nav buttons stacked vertically")
	t.check(main.editor.hud.btn_toggle.get_global_rect().position.x >= room_r.end.x, "Sắp xếp in the right column")
	# edit mode with a ghost: the 2x2 action grid stays in the right column
	_push("edit.mode", {"enabled": true, "pendingFurnitureId": "plant_potted", "inventory": [{"furnitureId": "plant_potted", "available": 1}]})
	await t.process_frame
	await t.process_frame
	var eh := main.editor.hud
	t.check(eh.actions_visible() and eh.grid.get_global_rect().position.x >= room_r.end.x - 0.5, "edit actions shown in the right column: %s" % eh.grid.get_global_rect())
	main.queue_free()
	await t.process_frame
