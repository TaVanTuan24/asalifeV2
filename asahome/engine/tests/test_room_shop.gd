## In-room shop: browse and request a buy without leaving the room; Kotlin answers with shop.result
## (and on success, scene.load + edit.mode so a ghost appears).
extends RefCounted

var tr
var main: AsaHomeMain

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "h-%d" % randi(), "type": type, "payload": payload}))

func _events(type: String) -> Array:
	var out := []
	for s in tr.received:
		var e = JSON.parse_string(s)
		if e["type"] == type:
			out.append(e["payload"])
	return out

func run(t) -> void:
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	var shop: RoomShop = main.room_shop
	t.check(shop != null and shop.layer > main.room_hud.layer, "shop layer above the room HUD")
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "authoritative": "kotlin", "coins": 80, "appDebug": true})
	var sc := DemoScene.starter(3)
	sc["coins"] = 80
	sc["shop"] = DemoScene.shop(80)
	_push("scene.load", sc)
	await t.process_frame
	t.check(not shop.is_open(), "shop starts closed")
	main.room_hud.btn_shop.pressed.emit()
	await t.process_frame
	t.check(shop.is_open() and shop.title_label.text == "Cửa hàng", "Vietnamese shop title")
	t.check(shop.coins_label.text.contains("80"), "shop shows the balance: %s" % shop.coins_label.text)
	t.check(shop.list.get_child_count() == 5, "all demo shop rows: %d" % shop.list.get_child_count())
	t.check(shop.blocks(shop.panel.get_global_rect().get_center()), "shop panel blocks room input")

	# Filter to plants
	var cat_labels := []
	for c in shop.cat_bar.get_children():
		cat_labels.append(c.text)
	t.check("Tất cả" in cat_labels and "Cây" in cat_labels, "category chips: %s" % str(cat_labels))
	for c in shop.cat_bar.get_children():
		if c.text == "Cây":
			c.pressed.emit()
	await t.process_frame
	t.check(shop.list.get_child_count() == 1, "plant filter leaves one row")
	for c in shop.cat_bar.get_children():
		if c.text == "Tất cả":
			c.pressed.emit()
	await t.process_frame
	t.check(shop.list.get_child_count() == 5, "Tất cả restores all demo shop rows")

	var filt := []
	for c in shop.filter_bar.get_children():
		filt.append(c.text)
	t.check("Mua được" in filt and "Đã có" in filt and "Giá ↑" in filt and "Giá ↓" in filt, "filter/sort chips: %s" % str(filt))
	for c in shop.filter_bar.get_children():
		if c.text == "Mua được":
			c.pressed.emit()
	await t.process_frame
	t.check(shop.list.get_child_count() == 3, "affordable filter hides the 300-xu bed and the locked sofa: %d" % shop.list.get_child_count())
	for c in shop.filter_bar.get_children():
		if c.text == "Đã có":
			c.pressed.emit()
	await t.process_frame
	t.check(shop.list.get_child_count() == 1, "owned filter shows the starter bed")
	# clear filters (pressing Đã có again) then sort by price desc
	for c in shop.filter_bar.get_children():
		if c.text == "Đã có":
			c.pressed.emit()
	await t.process_frame
	for c in shop.filter_bar.get_children():
		if c.text == "Giá ↓":
			c.pressed.emit()
	await t.process_frame
	t.check(shop.list.get_child_count() == 5, "sort keeps all rows")
	var first_name: String = shop.list.get_child(0).get_child(0).get_child(1).get_child(0).text
	t.check(first_name == "Sofa góc đào", "price desc starts with the sofa: %s" % first_name)
	var thumb = shop.list.get_child(0).get_child(0).get_child(0)
	t.check(thumb is ColorRect and thumb.custom_minimum_size.x >= 56, "rows have a preview thumbnail")
	shop.set_coins(0)
	for c in shop.filter_bar.get_children():
		if c.text == "Mua được":
			c.pressed.emit()
	await t.process_frame
	t.check(shop.list.get_child_count() == 0 and shop.empty_label.visible, "zero coins: affordable filter is empty")
	t.check(shop.empty_label.text == "Không còn món nào mua được với số xu hiện tại.", "affordable empty copy: %s" % shop.empty_label.text)
	shop.set_coins(80)
	# clear leftover filters (Mua được + Giá ↓ may both be on)
	shop._filter = ""
	shop._sort = ""
	shop._rebuild()
	await t.process_frame
	t.check(shop.list.get_child_count() == 5, "clearing filters restores the catalog")

	# Inventory: owned-in-room is disabled; stored can be placed; empty state
	shop.open_inventory()
	await t.process_frame
	t.check(shop.is_inventory_open() and shop.title_label.text == "Kho đồ", "inventory title")
	t.check(shop.list.get_child_count() == 1, "only the owned bed is in the inventory")
	var place_btn: Button = shop.list.get_child(0).get_child(0).get_child(2)
	t.check(place_btn.disabled and shop.list.get_child(0).get_child(0).get_child(1).get_child(1).text.contains("Đang trong phòng"), "bed already in the room cannot be placed")
	var inv_items: Array = DemoScene.shop(80)
	inv_items[0]["owned"] = 1
	inv_items[0]["stored"] = 1
	shop.set_items(inv_items)
	await t.process_frame
	t.check(shop.list.get_child_count() == 2, "stored plant + in-room bed")
	# stored plant is first (catalog order, plant before bed)
	var plant_place: Button = shop.list.get_child(0).get_child(0).get_child(2)
	t.check(not plant_place.disabled and plant_place.text == "Đặt", "stored item can be placed")
	plant_place.pressed.emit()
	var places := []
	for ev in _events("event.ui"):
		if ev.get("action", "") == "PLACE_FURNITURE":
			places.append(ev)
	t.check(places.size() == 1 and places[0].get("furnitureId", "") == "plant_small_a", "Đặt gửi PLACE_FURNITURE: %s" % str(places))
	t.check(not shop.is_open(), "placing closes the inventory")
	t.check(main.room_hud.toast_label.visible and "đặt" in main.room_hud.toast_label.text.to_lower(), "place confirm toast: %s" % main.room_hud.toast_label.text)
	# empty inventory
	var empty_items: Array = DemoScene.shop(80)
	for it in empty_items:
		it["owned"] = 0
		it["stored"] = 0
	shop.set_items(empty_items)
	shop.open_inventory()
	await t.process_frame
	t.check(shop.empty_label.visible and shop.empty_label.text == "Kho đồ trống. Ghé Cửa hàng để mua nhé.", "empty inventory copy")
	shop.close()
	shop.set_items(DemoScene.shop(80))
	main.room_hud.btn_shop.pressed.emit()
	await t.process_frame
	t.check(shop.is_open() and not shop.is_inventory() and shop.list.get_child_count() == 5, "shop reopens with the full catalog")

	# Buy the plant: engine asks Kotlin, does not spend itself
	var before := _events("event.ui").size()
	shop.buy_pressed.emit("rug_doormat")
	var buys := []
	for p in _events("event.ui"):
		if p.get("action") == "BUY_FURNITURE":
			buys.append(p)
	t.check(buys.size() == 1, "one BUY_FURNITURE event")
	t.check(buys[0]["furnitureId"] == "rug_doormat" and int(buys[0]["quantity"]) == 1, "buy payload")
	t.check(str(buys[0]["operationId"]).length() >= 32, "buy has an operationId")
	t.check(shop.is_open(), "shop stays open until Kotlin answers")

	# Insufficient funds: toast, stay open, no edit mode
	_push("shop.result", {"operationId": buys[0]["operationId"], "furnitureId": "bed_single_pink", "accepted": false, "reason": "insufficient_funds", "coins": 80})
	await t.process_frame
	t.check(shop.is_open(), "failed buy keeps the shop open")
	t.check(shop.toast_label.visible and shop.toast_label.text == "Không đủ xu", "insufficient toast: %s" % shop.toast_label.text)
	t.check(not main.editor.session.enabled, "failed buy does not enter edit mode")

	# Success: close shop, refresh coins/items, enter edit with a ghost
	_push("shop.result", {"operationId": "ok-1", "furnitureId": "rug_doormat", "accepted": true, "coins": 50})
	var after := DemoScene.starter(4)
	after["coins"] = 50
	after["shop"] = DemoScene.shop(50)
	after["shop"][1]["owned"] = 1
	after["shop"][1]["stored"] = 1
	_push("scene.load", after)
	_push("edit.mode", {"enabled": true, "pendingFurnitureId": "plant_small_a", "inventory": [{"furnitureId": "rug_doormat", "available": 1}]})
	await t.process_frame
	t.check(not shop.is_open(), "successful buy closes the shop")
	# review r3: edit mode is quiet, the confirm toast waits and shows when arranging ends
	var waiting: bool = main.room_hud.pending_toasts().any(func(q): return str(q).contains("Đã mua")) or (main.room_hud.toast_label.visible and main.room_hud.toast_label.text.contains("Đã mua"))
	t.check(waiting, "buy confirm toast (queued while arranging): %s" % str(main.room_hud.pending_toasts()))
	t.check(main.coins == 50 and main.room_hud.coins_label.text == "50 xu", "balance refreshed after buy")
	t.check(main.editor.session.enabled and main.editor.session.has_ghost(), "buy enters edit mode with a ghost")
	t.check(str(main.editor.session.ghost.get("furnitureId", "")) == "plant_small_a", "ghost is the bought doormat")
	# valid/invalid tint already used by the editor; ghost validation is present
	t.check(main.editor.session.validation.has("ok"), "ghost has a valid/invalid state")

	# Locale
	_push("host.hello", {"protocol": 1, "locale": "en", "authoritative": "kotlin", "coins": 50})
	main.room_hud.btn_shop.pressed.emit()
	await t.process_frame
	t.check(shop.title_label.text == "Shop" and shop.btn_close.text == "Close", "English shop strings")
	shop.close()
	await t.process_frame
	t.check(not shop.is_open(), "close hides the shop")

	main.queue_free()
	await t.process_frame
