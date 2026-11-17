## In-room HUD (device feedback t258): Vietnamese back / shop / inventory buttons, read-only balance,
## debug FPS label, resync after returning from the AsaLife shop.
extends RefCounted

var tr
var main: AsaHomeMain

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "h-%d" % randi(), "type": type, "payload": payload}))

func _ui_actions() -> Array:
	var out := []
	for s in tr.received:
		var e = JSON.parse_string(s)
		if e["type"] == "event.ui":
			out.append(e["payload"]["action"])
	return out

func _count(type: String) -> int:
	var n := 0
	for s in tr.received:
		if JSON.parse_string(s)["type"] == type:
			n += 1
	return n

func run(t) -> void:
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	var hud: RoomHud = main.room_hud
	t.check(hud != null and hud.layer > main.editor.hud.layer, "room HUD above the editor HUD")
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin", "coins": 1250})
	var p := DemoScene.starter(3)
	_push("scene.load", p)
	t.check(hud.btn_back.text == "‹ Về" and hud.btn_shop.text == "Cửa hàng" and hud.btn_inventory.text == "Kho đồ", "Vietnamese buttons: %s / %s / %s" % [hud.btn_back.text, hud.btn_shop.text, hud.btn_inventory.text])
	t.check(hud.btn_back.is_visible_in_tree() and hud.btn_shop.is_visible_in_tree() and hud.btn_inventory.is_visible_in_tree(), "buttons visible outside edit mode")
	t.check(hud.coins_label.visible and hud.coins_label.text == "Số dư: 1.250 xu", "balance from host.hello: %s" % hud.coins_label.text)
	var p2 := DemoScene.starter(4)
	p2["coins"] = 90
	_push("scene.load", p2)
	t.check(hud.coins_label.text == "Số dư: 90 xu", "scene.load refreshes the balance")
	# buttons must not overlap the editor's Arrange toggle
	await t.process_frame
	var toggle: Rect2 = main.editor.hud.btn_toggle.get_global_rect()
	var ok := true
	for b in [hud.btn_back, hud.btn_shop, hud.btn_inventory]:
		if b.get_global_rect().intersects(toggle):
			ok = false
	t.check(ok, "HUD buttons do not overlap 'Sắp xếp'")
	t.check(hud.blocks(hud.btn_shop.get_global_rect().get_center()), "HUD blocks room input on its buttons")

	hud.btn_shop.pressed.emit()
	await t.process_frame
	t.check(main.room_shop.is_open() and main.room_shop.title_label.text == "Cửa hàng", "Cửa hàng opens the in-room shop, does not leave")
	t.check(main.room_shop.list.get_child_count() >= 3, "shop lists demo items: %d" % main.room_shop.list.get_child_count())
	t.check(_ui_actions() == [], "opening the shop does not send OPEN_SHOP: %s" % str(_ui_actions()))
	hud.btn_inventory.pressed.emit()
	await t.process_frame
	t.check(not main.room_shop.is_open(), "Kho đồ closes the shop")
	hud.btn_back.pressed.emit()
	t.check(_ui_actions() == ["OPEN_INVENTORY", "EXIT"], "event.ui actions: %s" % str(_ui_actions()))
	t.check(hud.btn_coins.visible == hud.debug_enabled(), "+coins button follows debug flag")
	if hud.debug_enabled():
		t.check(hud.btn_coins.text == "+500 xu (debug)", "Vietnamese +coins label: %s" % hud.btn_coins.text)
		hud.btn_coins.pressed.emit()
		t.check(_ui_actions() == ["OPEN_INVENTORY", "EXIT", "DEBUG_GRANT_COINS"], "debug grant event: %s" % str(_ui_actions()))
		# hidden when Kotlin says this is not an app-debug session (release pack on device)
		hud.set_app_debug(false)
		# in the editor OS.is_debug_build() stays true, so the button remains visible here
		t.check(hud.btn_coins.visible == OS.is_debug_build(), "editor debug still shows +coins after set_app_debug(false)")

	t.check(hud.fps_label.visible == OS.is_debug_build(), "FPS label only in debug builds")
	main._fps_t = 0.999
	main._process(0.01)
	t.check(not OS.is_debug_build() or hud.fps_label.text.begins_with("FPS "), "FPS label updates: %s" % hud.fps_label.text)

	var before := _count("request.resync")
	main.set_lifecycle("PAUSED")
	main.set_lifecycle("RESUMED")
	t.check(_count("request.resync") == before + 1, "resume after pause asks Kotlin for a fresh scene (balance/inventory)")
	main.set_lifecycle("RESUMED")
	t.check(_count("request.resync") == before + 1, "a second RESUMED does not resync again")

	# Multi-room house: chips + in-room style panel stay in the room (no hub navigation).
	var villa := DemoScene.villa(40)
	villa["rooms"][0]["name"] = "Đại sảnh"
	villa["rooms"][1]["name"] = "Phòng ngủ chính"
	villa["styles"] = [
		{"id": "wall_plain_cream", "name": "Tường kem trơn", "surface": "WALL", "unlocked": true, "applied": false},
		{"id": "floor_marble_lavender", "name": "Sàn đá oải hương", "surface": "FLOOR", "unlocked": true, "applied": true},
		{"id": "wall_brick_peach", "name": "Tường gạch đào", "surface": "WALL", "unlocked": false, "applied": false},
	]
	_push("scene.load", villa)
	await t.process_frame
	t.check(hud.room_bar.visible and hud.room_bar.get_child_count() == 2, "room switcher shows both unlocked rooms")
	t.check(hud.btn_style.visible and hud.btn_style.text == "Trang trí", "style button visible: %s" % hud.btn_style.text)
	hud.room_bar.get_child(1).pressed.emit()
	t.check(_ui_actions().has("SWITCH_ROOM"), "switching rooms stays in-engine: %s" % str(_ui_actions()))
	hud.btn_style.pressed.emit()
	await t.process_frame
	t.check(hud.style_panel.visible and hud.style_panel.get_child_count() == 2, "style panel lists unlocked styles only")
	hud.style_panel.get_child(0).pressed.emit()
	t.check(_ui_actions().has("APPLY_STYLE"), "applying a style stays in-engine: %s" % str(_ui_actions()))
	main.queue_free()
	await t.process_frame
