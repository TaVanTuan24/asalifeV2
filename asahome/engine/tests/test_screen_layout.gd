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
	t.check(fr.position.x >= ScreenLayout.PAD - 0.5 and fr.position.x < ScreenLayout.LEFT_W and fr.end.x <= vs.x - ScreenLayout.RIGHT_W, "G6: free area starts at the left edge (no nav column) and excludes the editor column: %s" % fr)
	var inner := cam.fit_rect()
	t.check(absf(r.size.y - inner.size.y) < 0.5 or absf(r.size.x - inner.size.x) < 0.5, "P2 fit: room fills the free area minus the small landscape margins: %s in %s" % [r, inner])
	t.check(r.size.y / fr.size.y > 0.9 or r.size.x / fr.size.x > 0.9, "P2 fit: room uses over 90%% of the limiting side (was 84%%)")
	t.check(inner.grow(0.5).encloses(r), "room inside the free area")
	t.check(r.get_center().x >= inner.get_center().x - 0.5 and absf(r.get_center().y - inner.get_center().y) < 0.5, "room right of centre in landscape, leaving the top-left to the chips")
	# cutout on the left (e.g. 40 units): everything shifts right
	var lc := ScreenLayout.make(vs, Vector2(40, 0), Vector2.ZERO)
	t.check(lc.left_column_x() == 56.0 and lc.camera_inset_lt().x == l.camera_inset_lt().x + 40, "left cutout inset shifts the nav column and the camera area")
	var rc := ScreenLayout.make(vs, Vector2.ZERO, Vector2(40, 24))
	t.check(rc.right_column_x() + ScreenLayout.RIGHT_W <= vs.x - 40 - ScreenLayout.PAD + 0.01 and rc.bottom_y() == vs.y - 24 - ScreenLayout.PAD, "right/bottom insets respected")
	cam.queue_free()

	# full scene in the headless landscape viewport (project 1280x720)
	var main: AsaHomeMain = load("res://main.tscn").instantiate()
	main.camera_companion_default = false   # these checks are about the whole-room overview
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
	hud.set_room_shape(main.room_screen_polygon())
	for c in [hud.dock, hud.jar_chip, hud.status_chip, main.editor.hud.btn_toggle, main.editor.hud.btn_add]:
		if c.visible and hud.covers_room(c.get_global_rect()):
			ok = false
			t.check(false, "%s overlaps the room diamond: %s" % [c.name, c.get_global_rect()])
	t.check(ok, "no HUD control overlaps the room floor and walls (rect %s)" % room_r)
	t.check(absf(hud.btn_shop.get_global_rect().position.y - hud.btn_back.get_global_rect().position.y) < 0.5 and hud.btn_shop.position.x > hud.btn_back.position.x, "G6: dock buttons in one row")
	t.check(hud.dock.get_global_rect().end.y >= 720 - ScreenLayout.PAD - 1.0, "G6: dock sits at the bottom")
	t.check(main.editor.hud.btn_toggle.get_global_rect().position.x >= room_r.end.x, "Sắp xếp in the right column")
	# edit mode with a ghost: the 2x2 action grid stays in the right column
	_push("edit.mode", {"enabled": true, "pendingFurnitureId": "plant_potted", "inventory": [{"furnitureId": "plant_potted", "available": 1}]})
	await t.process_frame
	await t.process_frame
	var eh := main.editor.hud
	t.check(eh.actions_visible() and eh.grid.get_global_rect().position.x >= room_r.end.x - 0.5, "edit actions shown in the right column: %s" % eh.grid.get_global_rect())
	_push("edit.mode", {"enabled": false})
	await t.process_frame
	# Tight left column: Trang trí + presence lines + debug footer must stay on-canvas.
	var tight := DemoScene.starter(6)
	tight["coins"] = 1250
	tight["styles"] = [
		{"id": "wall_dots_pink", "name": "Tường chấm bi hồng", "surface": "WALL", "unlocked": true, "applied": true},
		{"id": "floor_wood_cream", "name": "Sàn gỗ kem", "surface": "FLOOR", "unlocked": true, "applied": true},
	]
	tight["presence"] = {
		"date": "2026-11-17",
		"gift": {"amount": 20, "claimedToday": true, "justClaimed": false},
		"tasks": [
			{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true, "justCompleted": false},
			{"id": "talk", "name": "Trò chuyện", "reward": 10, "done": false, "justCompleted": false},
			{"id": "place", "name": "Đặt đồ", "reward": 15, "done": false, "justCompleted": false},
		],
		"affection": {"score": 50, "label": "Quen dần"},
		"projects": [{"id": "expand_room:starter_main", "name": "Mở rộng phòng", "status": "ACTIVE"}],
	}
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "appDebug": true, "authoritative": "kotlin", "coins": 1250})
	_push("scene.load", tight)
	main.room_hud.set_app_debug(true)
	main.room_hud.set_fps(28, 130)
	await t.process_frame
	await t.process_frame
	await _review_screens(t, main, Vector2(1280, 720), "16:9")
	await _review_screens(t, main, Vector2(1600, 720), "20:9 1600x720")
	# Same 20:9 aspect as 2400x1080, tighter vertical band (narrower height at 1280 width)
	await _review_screens(t, main, Vector2(1280, 576), "20:9 1280x576")
	main.queue_free()
	await t.process_frame

func _controls(main) -> Array:
	var hud = main.room_hud
	var eh = main.editor.hud
	var out: Array = [hud.btn_back, hud.btn_shop, hud.btn_inventory, hud.coins_label, hud.comfort_label, hud.fps_label]
	if hud.btn_style != null:
		out.append(hud.btn_style)
	if hud.btn_outfit != null:
		out.append(hud.btn_outfit)
	if eh.btn_toggle != null:
		out.append(eh.btn_toggle)
	if eh.btn_add != null:
		out.append(eh.btn_add)
	return out

func _overlap(a: Control, b: Control) -> bool:
	if a == b or not a.visible or not b.visible:
		return false
	var ra := a.get_global_rect()
	var rb := b.get_global_rect()
	# ignore zero-size or offscreen leftovers
	if ra.size.x < 2 or ra.size.y < 2 or rb.size.x < 2 or rb.size.y < 2:
		return false
	return ra.grow(-1).intersects(rb)

func _review_screens(t, main, vs: Vector2, tag: String) -> void:
	main.layout_size_override = vs
	main.apply_screen_layout()
	await t.process_frame
	await t.process_frame
	var ctrls := _controls(main)
	var ok := true
	for i in ctrls.size():
		for j in range(i + 1, ctrls.size()):
			if _overlap(ctrls[i], ctrls[j]):
				ok = false
				t.check(false, "%s overlap: %s %s vs %s %s" % [tag, ctrls[i].name, ctrls[i].get_global_rect(), ctrls[j].name, ctrls[j].get_global_rect()])
	t.check(ok, "%s: visible HUD/editor controls do not overlap" % tag)
	var toggle: Rect2 = main.editor.hud.btn_toggle.get_global_rect()
	var left_ok := true
	for b in [main.room_hud.btn_back, main.room_hud.btn_shop, main.room_hud.btn_inventory]:
		if b.get_global_rect().intersects(toggle):
			left_ok = false
	t.check(left_ok, "%s: nav buttons stay clear of Sắp xếp" % tag)
	# shop / inventory should sit to the right of the left column
	main.room_shop.open()
	main.room_shop.apply_layout(main.layout)
	await t.process_frame
	var shop_r: Rect2 = main.room_shop.panel.get_global_rect()
	var left_end: float = main.layout.left_column_x() + ScreenLayout.LEFT_W
	t.check(shop_r.position.x >= left_end - 1.0, "%s: shop panel stays right of the nav column (x=%.1f, left_end=%.1f)" % [tag, shop_r.position.x, left_end])
	t.check(shop_r.end.x <= vs.x + 1.0 and shop_r.end.y <= vs.y + 1.0, "%s: shop panel stays on-canvas %s in %s" % [tag, shop_r, vs])
	main.room_shop.open_inventory()
	main.room_shop.apply_layout(main.layout)
	await t.process_frame
	var inv_r: Rect2 = main.room_shop.panel.get_global_rect()
	t.check(inv_r.position.x >= left_end - 1.0, "%s: inventory panel stays right of the nav column" % tag)
	main.room_shop.close()
	if not main.room_hud.style_panel.visible:
		main.room_hud._toggle_style_panel()
	await t.process_frame
	var style_r: Rect2 = main.room_hud.style_panel.get_global_rect()
	t.check(style_r.position.x >= left_end - 8.0, "%s: style panel is not over the left nav" % tag)
	t.check(style_r.end.x <= vs.x + 1.0, "%s: style panel stays on-canvas" % tag)
	# style vs shop: mutually exclusive in this review
	if main.room_hud.style_panel.visible:
		main.room_hud._toggle_style_panel()
	await t.process_frame
	# dock buttons and the coin jar stay on-canvas; chips and the dock never cover the room diamond
	var on := Rect2(Vector2.ZERO, vs).grow(1.0)
	main.room_hud.set_room_shape(main.room_screen_polygon())
	for b in [main.room_hud.btn_back, main.room_hud.btn_shop, main.room_hud.btn_inventory, main.room_hud.jar_chip, main.room_hud.dock]:
		var r: Rect2 = b.get_global_rect()
		t.check(on.encloses(r), "%s: %s stays on-canvas %s" % [tag, b.name, r])
	for b in [main.room_hud.dock, main.room_hud._chips[main.room_hud.comfort_label], main.room_hud._chips[main.room_hud.tasks_label], main.room_hud._chips[main.room_hud.project_badge]]:
		if b.visible:
			t.check(not main.room_hud.covers_room(b.get_global_rect()), "%s: %s does not cover the room diamond %s" % [tag, b.name, b.get_global_rect()])
	var canvas := Rect2(Vector2.ZERO, vs).grow(1.0)
	for b in [main.room_hud.btn_outfit, main.room_hud.btn_coins, main.room_hud.btn_style]:
		if b == null or not b.visible:
			continue
		var br: Rect2 = b.get_global_rect()
		t.check(canvas.encloses(br), "%s: %s stays on-canvas %s in %s" % [tag, b.name, br, vs])
	t.check(main.room_hud.coins_label.visible and main.room_hud.status_label.visible, "%s: coin jar and status always shown" % tag)
