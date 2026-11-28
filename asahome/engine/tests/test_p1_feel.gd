## Phase 1 "Một ngày với Asa" chunk 1: warm lighting, living objects, juice, emotes, dialogue bank.
extends RefCounted

var main: AsaHomeMain
var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "f-%d" % randi(), "type": type, "payload": payload}))

func run(t) -> void:
	# --- dialogue bank
	var ids := AsaLines.all_ids()
	var uniq := {}
	var ok_rows := true
	var dash := false
	for k in AsaLines.POOLS:
		for row in AsaLines.POOLS[k]:
			if row.size() != 3 or str(row[1]) == "" or str(row[2]) == "":
				ok_rows = false
			if "—" in str(row[1]) or "–" in str(row[1]):
				dash = true
		for row in AsaLines.POOLS[k]:
			uniq[str(row[0])] = true
	t.check(ids.size() >= 40 and uniq.size() == ids.size(), "dialogue ids are unique (%d lines)" % ids.size())
	t.check(ok_rows, "every line has an id, Vietnamese and English text")
	t.check(not dash, "Vietnamese lines use no dashes")
	t.check(AsaLines.voice_path("rain_1") == "res://voice/rain_1.ogg", "voice clip path from the line id")
	t.check(not AsaLines.has_voice("rain_1"), "no voice clips shipped yet (silent fallback)")
	t.check(AsaLines.new_item_pool("PLANT") == "new_PLANT" and AsaLines.new_item_pool("XYZ") == "new_item", "new-item pool by category with a fallback")
	t.check(AsaLines.say("life_done", false)["text"].contains("%d"), "life_done lines take a count")

	# --- emote mapping
	t.check(AsaEmote.ambient_for("sleep") == "zzz" and AsaEmote.ambient_for("work") == "sparkle", "sleep -> zzz, work -> sparkle (round O: no blue sweat drop)")
	t.check(AsaEmote.ambient_for("read") == "sparkle" and AsaEmote.ambient_for("sit") == "note", "read -> sparkle, sit -> note")
	t.check(AsaEmote.ambient_for("idle") == "" and AsaEmote.ambient_for("idle", true) == "wish", "idle shows '!' only with an open wish")

	t.tour_done()   # round M tech P1: no shared cfg; this suite runs as a returning player
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "clockHour": 22, "lighting": "NIGHT", "reducedMotion": false, "soundEnabled": false})
	var sc := DemoScene.starter(5)
	sc["clockHour"] = 22
	sc["lighting"] = "NIGHT"
	sc["scheduleSlot"] = ""
	_push("scene.load", sc)
	await t.process_frame
	await t.process_frame
	var ctl = main.room.asa_layer.get_node_or_null("AsaController")
	t.check(ctl != null and ctl.emote != null, "Asa has an emote layer")

	# --- emote one-shot + ambient
	ctl.emote.pop("heart")
	ctl.emote.tick(0.1)
	t.check(ctl.emote.current == "heart", "tap heart shows immediately")
	ctl.emote.tick(AsaEmote.POP_TIME)
	t.check(ctl.emote.current != "heart", "heart fades after %.1f s" % AsaEmote.POP_TIME)
	ctl.emote.set_ambient("zzz")
	ctl.emote.tick(AsaEmote.AMBIENT_ON + 1.0)
	t.check(ctl.emote.current == "zzz", "zzz loops without gaps")
	ctl.emote.set_ambient("note")
	ctl.emote.tick(AsaEmote.AMBIENT_ON + 0.5)
	t.check(ctl.emote.current == "", "other ambient emotes rest between showings")

	# --- warm lighting
	var amb: RoomAmbient = main.room_ambient
	t.check(amb.vignette != null and amb.vignette_strength() > RoomAmbient.VIGNETTE["DAY"], "night vignette is stronger than day")
	var glows := amb.glow_count()
	t.check(glows >= 1, "starter lamp glows at night: %d" % glows)
	var lamp := main.room.placement_node("p-lamp")
	var res: Dictionary = main.room_life.tap_placement(lamp)
	t.check(bool(res.get("toggled", false)) and not bool(res.get("on", true)) and amb.glow_count() == glows - 1, "tapping the lamp turns its glow off")
	t.check(str(res.get("id", "")) == "lamp_off_1", "lamp-off line id: %s" % res.get("id", ""))
	res = main.room_life.tap_placement(lamp)
	t.check(bool(res.get("on", false)) and amb.glow_count() == glows, "tapping again turns it back on")

	# --- shadows
	var expect := 0
	for n in main.room.placement_nodes():
		if n is FurnitureNode and RoomShadows.casts_shadow(n):
			expect += 1
	t.check(expect >= 6 and main.room_shadows.rects.size() == expect, "contact shadows under %d floor items" % expect)
	t.check(not RoomShadows.casts_shadow(main.room.placement_node("p-rug")), "rugs cast no shadow")
	t.check(not RoomShadows.casts_shadow(main.room.placement_node("p-window")), "wall items cast no shadow")
	t.check(main.room_shadows.get_parent() == main.room.floor_decals, "shadows live in the floor-decal layer")

	# --- living objects
	t.check(main.room_life.plant_count() >= 2, "plants sway: %d" % main.room_life.plant_count())
	main.room_life._t = 1.0
	main.room_life._sync_plants()
	t.check(absf(main.room.placement_node("p-plant").skew) > 0.0, "plant skew moves")
	var p2 := DemoScene.starter(6)
	p2["clockHour"] = 22
	p2["lighting"] = "NIGHT"
	p2["placements"] = p2["placements"].filter(func(pl): return str(pl["placementId"]) != "p-plant-s")
	p2["placements"].append(DemoScene._pl("p-tv", "tv_modern", 0, 3, 1, "FLOOR", "", "starter_main"))
	p2["placements"].append(DemoScene._pl("p-radio", "radio_retro", 4, 4, 0, "FLOOR", "", "starter_main"))
	_push("scene.load", p2)
	await t.process_frame
	t.check(main.room_life.overlay_count("steam") == 1, "a bare coffee table gets a steaming teacup")
	t.check(main.room_life.overlay_count("screen") == 1 and main.room_life.overlay_count("radio") == 1, "TV and radio overlays attached")
	var tv := main.room.placement_node("p-tv")
	t.check(not main.room_life.is_on("p-tv"), "TV starts off")
	res = main.room_life.tap_placement(tv)
	t.check(main.room_life.is_on("p-tv") and str(res.get("id", "")) == "tv_on_1", "tap turns the TV on")
	res = main.room_life.tap_placement(main.room.placement_node("p-radio"))
	t.check(main.room_life.is_on("p-radio") and str(res.get("id", "")) == "radio_on_1", "tap turns the radio on")
	AsaLines.reset_bags()   # round E: 6+ line pools, the voiced line comes first in a fresh bag
	t.check(str(main.room_life.tap_placement(main.room.placement_node("p-coffee")).get("id", "")) == "tea_1", "tea line on the coffee table")
	t.check(str(main.room_life.tap_placement(main.room.placement_node("p-teddy")).get("id", "")) == "teddy_1", "teddy line")
	t.check(main.room_life.tap("lamp_round_floor", 10) == "Ấm quá đi.", "legacy tap() lines unchanged")

	# --- juice on place / move
	var before: int = main.room_juice.bounces
	ctl.edit_mode = false
	ctl.speech.clear()
	_push("scene.patch", {"revision": 7, "upserts": [DemoScene._pl("p-new", "plant_small_b", 2, 5, 0, "FLOOR", "", "starter_main")], "removals": []})
	await t.process_frame
	t.check(main.room_juice.bounces == before + 1 and main.room_juice.last_new_ids == ["p-new"], "a new placement bounces once")
	t.check(main.room_juice.particles.size() > 0, "place spawns sparkles")
	var nn := main.room.placement_node("p-new")
	t.check(nn != null and nn.life_offset.y < 0.0, "new item starts above the floor (drop-in)")
	t.check(ctl.last_line_id.begins_with("new_plant"), "Asa comments on the new plant: %s" % ctl.last_line_id)
	t.check(ctl.speech.is_showing(), "Asa's line is visible")
	var mv := DemoScene._pl("p-new", "plant_small_b", 3, 5, 0, "FLOOR", "", "starter_main")
	_push("scene.patch", {"revision": 8, "upserts": [mv], "removals": []})
	await t.process_frame
	t.check(main.room_juice.bounces == before + 2 and main.room_juice.last_new_ids.is_empty(), "a move only settles")
	# place during edit mode: Asa reacts after the editor closes
	main.room_juice._react_cd = 0.0
	ctl.last_line_id = ""
	main.handle_message({"v": 1, "id": "e1", "type": "edit.mode", "payload": {"enabled": true}})
	_push("scene.patch", {"revision": 9, "upserts": [DemoScene._pl("p-bed2", "bed_single_mint", 3, 5, 0, "FLOOR", "", "starter_main")], "removals": []})
	await t.process_frame
	t.check(ctl.last_line_id == "", "no comment while arranging")
	main.handle_message({"v": 1, "id": "e2", "type": "edit.mode", "payload": {"enabled": false}})
	await t.process_frame
	await t.process_frame
	t.check(ctl.last_line_id.begins_with("new_bed_"), "comment after leaving edit mode: %s" % ctl.last_line_id)
	# reduced motion: sound + line, no drop
	main.room_juice.reduced_motion = true
	main.room_juice.particles.clear()
	_push("scene.patch", {"revision": 10, "upserts": [DemoScene._pl("p-books", "books_stack", 1, 5, 0, "FLOOR", "", "starter_main")], "removals": []})
	await t.process_frame
	var bk := main.room.placement_node("p-books")
	t.check(main.room_juice.particles.is_empty() and bk != null and bk.life_offset == Vector2.ZERO, "reduced motion: no particles, no drop")
	main.room_juice.coins(Vector2(800, 300), Vector2(60, 160), 6)
	t.check(main.room_juice.particles.is_empty(), "reduced motion: no flying coins")
	main.room_juice.reduced_motion = false
	main.room_juice.coins(Vector2(800, 300), Vector2(60, 160), 6)
	t.check(main.room_juice.particles.size() == 6, "coins fly to the balance")
	main.room_juice._process(2.0)
	t.check(main.room_juice.particles.is_empty(), "coins land and disappear")

	# --- speech bubble width
	ctl.speech.say("Cây xanh! Mình sẽ tưới mỗi sáng.", ctl.asa)
	t.check(ctl.speech.label.custom_minimum_size.x > 200.0 and ctl.speech.label.custom_minimum_size.x <= AsaSpeech.MAX_W, "bubble is wide enough for a sentence: %.0f" % ctl.speech.label.custom_minimum_size.x)
	ctl.speech.say("Hi", ctl.asa)
	t.check(ctl.speech.label.custom_minimum_size.x == 80.0, "short lines keep the minimum width")

	main.queue_free()
	await t.process_frame
