## vc22: comfort score, collection, Asa status, onboarding tips, SFX mute flag.
extends RefCounted

var main: AsaHomeMain
var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "c-%d" % randi(), "type": type, "payload": payload}))

func run(t) -> void:
	var empty := RoomComfort.evaluate([], [], [])
	t.check(int(empty["score"]) < 20 and str(empty["tier"]) == "Sơ khai", "an empty room is bare")
	t.check(RoomComfort.status_of("sleep", "", false) == "Asa đang ngủ", "sleep status is Vietnamese")
	t.check(RoomComfort.status_of("work", "WORK", true) == "Asa is working", "work status is English")
	t.check(RoomComfort.category_of("plant_potted") == "PLANT" and RoomComfort.category_of("bed_single_pink") == "BED",
		"id prefixes map to comfort categories")

	var starter: Dictionary = DemoScene.starter(3)
	var ev: Dictionary = RoomComfort.evaluate(starter["catalog"], starter["placements"], starter.get("shop", []), "starter_main")
	t.check(int(ev["score"]) >= 45 and int(ev["score"]) < 90, "the starter room scores cozy, not a perfect 100")
	t.check(bool(ev["hasBed"]) and bool(ev["hasSeat"]) and bool(ev["hasPlant"]) and bool(ev["hasLight"]),
		"starter furnishings cover bed, seat, plant and light")
	t.check(int(ev["owned"]) >= 1 and int(ev["catalog"]) >= 8, "collection counts catalog and owned items")
	t.check(str(ev["tier"]) in ["Ấm cúng", "Rất ấm cúng"], "starter tier is a cozy band with headroom")
	t.check(RoomComfort.status_of("read", "SLEEP", false) == "Asa đang đọc sách", "live read wins over a sleep slot")
	t.check(RoomComfort.status_of("idle", "SLEEP", false) == "Asa đang ở nhà", "idle + sleep slot does not claim she is asleep")
	t.check(RoomComfort.status_of("walk", "NIGHT", false) == "Asa đang đi", "walk to bed is walking, not sleeping")
	t.check(RoomComfort.status_of("idle", "NIGHT", true) == "Asa is home", "English idle is not a sleep claim")
	t.check(RoomComfort.status_of("sleep", "WORK", false) == "Asa đang ngủ", "sleep clip wins over a work slot")
	# A collected, diverse room can still reach Perfect.
	var rich_cat := []
	var rich_pl := []
	for i in 16:
		var fid := "item_%d" % i
		var cat: String = ["BED", "SEATING", "PLANT", "LIGHT", "RUG", "DESK", "DECOR", "STORAGE"][i % 8]
		rich_cat.append({"furnitureId": fid, "category": cat})
		rich_pl.append({"furnitureId": fid, "roomId": "r", "layer": "FLOOR"})
	var rich := RoomComfort.evaluate(rich_cat, rich_pl, rich_cat, "r")
	t.check(int(rich["score"]) >= 90 and str(rich["tier"]) == "Hoàn hảo", "a full collected room can reach Perfect")

	# A front-only rug shouldn't look "perfect".
	var sparse := RoomComfort.evaluate(
		[{"furnitureId": "rug_doormat", "category": "RUG"}],
		[{"furnitureId": "rug_doormat", "roomId": "r", "layer": "FLOOR"}],
		[], "r")
	t.check(int(sparse["score"]) < 45, "a rug alone stays below the cozy band")

	# Live HUD + SFX + tips (tips re-shown by clearing the cfg).
	var cfg := ConfigFile.new()
	cfg.set_value("tips", "done", false)
	cfg.save("user://asahome_vc22.cfg")
	DirAccess.remove_absolute("user://asahome_vc22.cfg")

	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "clockHour": 12, "lighting": "DAY",
		"reducedMotion": true, "soundEnabled": false, "appDebug": true})
	starter["clockHour"] = 12
	starter["lighting"] = "DAY"
	starter["scheduleSlot"] = "REST_DAY"
	_push("scene.load", starter)
	await t.process_frame
	await t.process_frame
	t.check(main.home_sfx != null and main.home_sfx.enabled == false, "host.hello soundEnabled=false mutes SFX")
	t.check(main.room_hud.status_label.visible and main.room_hud.status_label.text != "",
		"HUD shows an Asa status line after scene.load")
	t.check(not main.room_hud.comfort_label.visible and main.room_hud.journal_stats().any(func(x): return str(x).contains("món đồ") and str(x).contains("ấm cúng")),
		"wave 1: comfort score and collection moved from the HUD to the journal stats")
	t.check(main.room_hud.tip_panel.visible, "first visit shows an onboarding tip")
	# Dismiss all three tips.
	for i in RoomHud.TIP_STEPS.size():
		if main.room_hud.tip_panel.visible:
			main.room_hud._on_tip_got()
	t.check(not main.room_hud.tip_panel.visible and main.room_hud.tips_done(), "dismissing three tips records them as done")
	main.room_hud.toast("Đã đổi trang trí")
	t.check(main.room_hud.toast_label.visible or main.room_hud.pending_toasts().has("Đã đổi trang trí"), "HUD toast becomes visible (or waits for Asa's bubble, review r2)")
	# Auto-greet should have fired once.
	var ctl = main.room.asa_layer.get_node_or_null("AsaController")
	t.check(ctl != null and ctl._greeted, "Asa auto-greets on the first scene load")
	main.handle_message({"v": 1, "id": "h-pres", "type": "host.presence", "payload": {
		"gift": {"amount": 20, "claimedToday": true, "justClaimed": true},
		"tasks": [
			{"id": "visit", "name": "Ghé nhà", "reward": 10, "done": true, "justCompleted": true},
			{"id": "talk", "name": "Trò chuyện với Asa", "reward": 10, "done": false, "justCompleted": false},
			{"id": "place", "name": "Đặt một món đồ", "reward": 15, "done": false, "justCompleted": false},
		],
		"affection": {"score": 50, "label": "Quen dần"},
		"projects": [{"id": "expand_room:starter_main", "name": "Mở rộng phòng", "status": "ACTIVE"}],
		"achievements": [],
		"coinsGranted": 30,
	}})
	t.check(not main.room_hud.tasks_label.visible and main.room_hud.journal_stats().any(func(x): return str(x).contains("1/3")), "wave 1: daily task progress lives in the journal stats")
	t.check(main.room_hud.affection_label.visible and main.room_hud.affection_label.text.contains("Quen dần"), "HUD shows the affection line")
	t.check(not main.room_hud.project_badge.visible and main.room_hud.journal_stats().any(func(x): return str(x).contains("Mở rộng phòng")), "wave 1: the project badge lives in the journal stats")
	t.check(main.room_companion.is_open() and main.room_companion.mode == "gift" and int(main.room_companion.last_reveal.get("amount", 0)) == 20, "a just-claimed daily gift opens the gift card reveal")
	var queued: bool = main.room_hud.pending_toasts().any(func(x): return str(x).contains("Ghé nhà"))
	t.check(queued and not (main.room_hud.toast_label.visible and main.room_hud.toast_label.text.contains("Ghé nhà")), "review r2: the task toast waits while the gift card is open")
	main.room_companion.close()
	var ctl2 = main.asa_controller()
	if ctl2 != null and ctl2.speech != null:
		ctl2.speech.clear()
	var seen := false
	for i in 40:
		main.room_hud._tick_toast(0.5)
		if main.room_hud.toast_label.visible and main.room_hud.toast_label.text.contains("Ghé nhà"):
			seen = true
			break
	t.check(seen, "task completion still shows a toast once the card closes: %s" % main.room_hud.toast_label.text)
	main.queue_free()
	await t.process_frame
