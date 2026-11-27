## Phase 2 "Lý do quay lại" (no new Asa art): Asa's walk after an AsaLife task (C4 + R4), the
## souvenir card, the memory album (P2), themed sets + fairy lights (C2 + P3), today's shop picks (P4).
extends RefCounted

var tr
var fx = preload("res://tests/p1_fixtures.gd")

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _sent(action: String) -> int:
	var n := 0
	for s in tr.received:
		var m = JSON.parse_string(s)
		if typeof(m) == TYPE_DICTIONARY and str(m.get("type", "")) == "event.ui" and str((m.get("payload", {}) as Dictionary).get("action", "")) == action:
			n += 1
	return n

func _step(t, ctl, sec: float) -> void:
	for i in int(sec * 30.0):
		ctl.tick(1.0 / 30.0)
		ctl.asa.tick(0.0)
	await t.process_frame

func run(t) -> void:
	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": false, "authoritative": "kotlin", "coins": 500})
	main.room_hud._finish_tips()
	# --- Asa is already out when the room opens: hidden right away, status says when she is back
	var p: Dictionary = DemoScene.starter(6)
	p["presence"] = fx.p2("away", 25)
	_push("scene.load", p)
	await t.process_frame
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	var comp: RoomCompanion = main.room_companion
	comp.album_dir = "user://album_test_%d/" % Time.get_ticks_usec()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	t.check(ctl.away and not ctl.asa.visible and ctl.walk_phase == "out", "scene.load while away: Asa is out (hidden at once)")
	main._refresh_status()
	t.check(main.room_hud.status_label.text == "Asa đi dạo · khoảng 25 phút nữa về", "status: %s" % main.room_hud.status_label.text)
	ctl._greeted = false
	ctl.maybe_greet()
	t.check(not ctl._greeted, "no greeting while she is out")
	t.check(not ctl._asa_hit(Vector2(400, 300)), "nothing to tap while she is out")
	# countdown reaches 0 -> ask Kotlin once (then at most once a minute)
	comp.walk_left_s = 0.5
	comp._process(1.0)
	comp._process(1.0)
	t.check(_sent("WALK_CHECK") == 1 and comp.walk_checks == 1, "countdown done: one WALK_CHECK to Kotlin")
	# --- Kotlin: she is back with a souvenir (live)
	_push("host.presence", fx.p2("back", 0, true))
	await t.process_frame
	t.check(not ctl.away and ctl.asa.visible and ctl.walk_phase == "returning", "back: Asa steps in from the door")
	t.check(ctl.asa.tile == ctl.door_tile() or ctl.asa.mode == AsaCharacter.Mode.WALK, "she starts at the door")
	t.check(comp.pending_lines().has("walk_back"), "she says she brought something")
	await _step(t, ctl, 4.0)
	t.check(ctl.walk_phase == "", "walk-in finished")
	for i in 120:
		comp._process(1.0 / 30.0)
	t.check(comp.mode == "walk" and comp.last_walk_card.get("souvenir", "") == "maple_leaf", "souvenir card opens: %s" % str(comp.last_walk_card))
	t.check(comp.title_label.text == "Asa đi dạo về", "souvenir card title")
	comp.close()
	# --- live: first AsaLife task while the room is open -> she walks to the door and leaves
	AsaLines.reset_bags()   # round E: 6+ line pools, the voiced line comes first in a fresh bag
	_push("host.presence", fx.p2("away", 60))
	await t.process_frame
	t.check(ctl.away and ctl.walk_phase == "leaving" and ctl.last_line_id == "walk_out_1", "live: Asa says bye and walks to the door")
	await _step(t, ctl, 8.0)
	t.check(ctl.walk_phase == "out" and not ctl.asa.visible, "she is out once she reaches the door")
	_push("host.presence", fx.p2("none"))
	await t.process_frame
	t.check(not ctl.away and ctl.asa.visible, "state none: Asa is home")
	await _step(t, ctl, 4.0)

	# --- album tab (14 slots, locked ones show ??? and a hint)
	main.room_hud.btn_diary.pressed.emit()
	await t.process_frame
	t.check(comp.mode == "diary" and comp.tabs_bar.visible and comp.tabs_bar.get_node_or_null("Tab_diary") != null, "diary opens with book tabs")
	comp.switch_tab("album")
	await t.process_frame
	var grid: GridContainer = comp.body.find_child("AlbumGrid", true, false) as GridContainer
	t.check(grid != null and grid.get_child_count() == 14, "album shows 14 moments")
	t.check(comp.section_title() == "Album ký ức" and comp.title_label.text == "Sổ tay của Asa", "album title")
	var locked = grid.get_node_or_null("Slot_bond_7")
	var lab: Label = locked.get_child(0).get_child(1) if locked != null else null
	t.check(lab != null and lab.text == "???", "locked moment stays a mystery")
	var got = grid.get_node_or_null("Slot_first_day")
	t.check(got != null and (got.get_child(0).get_child(1) as Label).text == "Ngày đầu về nhà", "earned moment shows its title")
	# --- sets tab
	comp.switch_tab("sets")
	await t.process_frame
	var srow = comp.body.get_node_or_null("Set_living")
	t.check(srow != null and comp.section_title() == "Bộ đồ theo chủ đề", "sets tab lists the themed sets")
	var miss_ok := false
	for c in srow.get_children():
		if c is Label and (c as Label).text == "Còn thiếu: TV, Radio cổ":
			miss_ok = true
	t.check(miss_ok, "a set lists the missing pieces")
	comp.close()
	await t.process_frame
	# --- completing a set: fairy lights, a line, an album photo queued for today
	t.check(not main.room_garland.visible, "no fairy lights before a set is complete")
	_push("host.presence", fx.p2("none", 0, false, true))
	await t.process_frame
	t.check(main.room_garland.visible and main.room_garland.effects == ["fairy_warm"] and main.room_garland.bulb_count() > 10, "set complete: fairy lights along the walls (%d bulbs)" % main.room_garland.bulb_count())
	t.check(comp.pending_lines().has("set_done"), "Asa celebrates the full set")
	t.check(comp._photo_queue.has("set_reading") or comp.photos_taken.has("set_reading"), "today's new moment gets an album photo")
	for i in 120:
		comp._process(1.0 / 30.0)
	t.check(comp.photos_taken.has("set_reading"), "photo taken once nothing covers the room (headless: recorded only)")
	# --- today's picks first in the shop with a tag
	var items: Array = main.room_shop._items
	var ids: Array = []
	for it in items:
		if typeof(it) == TYPE_DICTIONARY and int(it.get("owned", 0)) == 0:
			ids.append(str(it.get("furnitureId", "")))
	var pick: Array = ids.slice(ids.size() - 2) if ids.size() >= 2 else ids
	var fp := fx.p2("none")
	fp["featured"] = pick
	_push("host.presence", fp)
	await t.process_frame
	main.room_shop.open()
	await t.process_frame
	var first_row = main.room_shop.list.get_child(0) if main.room_shop.list.get_child_count() > 0 else null
	t.check(not pick.is_empty() and first_row != null and first_row.name == "Item_" + str(pick[0]), "today's picks come first in the shop (%s)" % [first_row.name if first_row else "none"])
	main.room_shop.close()
	main.queue_free()
	await t.process_frame
