## P8 (18:21 brief): the rest of the proposal that needs no new Asa art and no user decision.
## G5 window view, G4 lived-in traces, G8 ambient sound, C5 cat / rabbit guests + album row,
## A5 mood check-in (local, no score), G7 photo mode (saved inside the app only).
extends RefCounted

var fx = preload("res://tests/p1_fixtures.gd")
var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _scene(extra: Array, hour := 14, lighting := "DAY") -> Dictionary:
	var p: Dictionary = DemoScene.starter(800 + hour)
	for e in extra:
		p["placements"].append({"placementId": e[0], "furnitureId": e[1], "roomId": "starter_main", "pos": {"x": e[2], "y": e[3]}, "rotation": 0, "layer": "FLOOR"})
	p["clockHour"] = hour
	p["lighting"] = lighting
	p["scheduleSlot"] = ""
	return p

func run(t) -> void:
	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": true, "authoritative": "kotlin", "coins": 500})
	main.room_hud._finish_tips()
	main.room_guests.seen_path = "user://test_p8_guests.json"
	DirAccess.remove_absolute(ProjectSettings.globalize_path(main.room_guests.seen_path))
	main.room_guests.reload_seen()
	main.room_companion.mood_path = "user://test_p8_mood.json"
	DirAccess.remove_absolute(ProjectSettings.globalize_path(main.room_companion.mood_path))
	main.room_companion.album_dir = "user://test_p8_album/"
	main.photo_mode.photo_dir = "user://test_p8_photos/"
	_push("scene.load", _scene([], 8, "DAY"))
	await t.process_frame
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	var life: RoomLife = main.room_life
	var garden = main.room_surround.garden

	# ---------------------------------------------------------------- G5 window view
	var win: FurnitureNode = main.room.placement_node("p-window")
	t.check(win != null and RoomLife.glass_panes(win).size() >= 2, "G5: the approved window has its glass panes (%d)" % RoomLife.glass_panes(win).size())
	var gl: Array = life._glass.filter(func(e): return is_instance_valid(e["node"]) and e["furniture"] == win)
	t.check(life.glass_count() >= 1 and gl.size() == 1, "G5: a Glass layer is painted inside the window (%d, %s)" % [life.glass_count(), str(win.get_children().map(func(c): return c.name))])
	for k in ["window_curtain_pink", "window_small_mint"]:
		t.check(WindowGlass.PANES.has(k) and WindowGlass.PANES[k].has("0") and WindowGlass.PANES[k].has("1"), "G5: %s panes for both frames" % k)
	garden.set_weather("clear")   # review r4: the date-hash weather may be rain today
	life.lighting = "NIGHT"
	var night: Array = life.sky_colors()
	life.lighting = "DAY"
	var day: Array = life.sky_colors()
	t.check(night[0] != day[0] and night[0].v < day[0].v, "G5: the sky in the glass follows the time of day")
	garden.set_weather("rain")
	t.check(life.raining() and life.sky_colors() == RoomLife.SKY_RAIN, "G5: rain greys the sky in the glass")
	t.check(life.shafts_enabled() and life.shaft_strength() < 0.4, "G5 / round H UX 2: a dim window shaft while it rains")
	garden.set_weather("clear")
	t.check(not life.raining() and life.shafts_enabled(), "G5: sunbeam back when it clears")
	var b8: Vector2 = life.beam_shape(8)
	var b12: Vector2 = life.beam_shape(12)
	var b16: Vector2 = life.beam_shape(16)
	t.check(b8.x > b12.x and b16.x > b12.x and b8.y < 0.0 and b16.y > 0.0 and is_equal_approx(b12.y, 0.0), "G5: the beam is long and slanted in the morning / afternoon, short at noon (%s %s %s)" % [b8, b12, b16])
	# rain greeting
	garden.set_weather("rain")
	ctl._greeted = false
	ctl.schedule_slot = ""
	ctl.speech.clear()
	ctl.maybe_greet()
	t.check(ctl.speech.is_showing() and AsaLines.pool("rain").any(func(l): return l[1] == ctl.speech.label.text), "G5: Asa greets with a rain line when it rains in the garden: %s" % ctl.speech.label.text)
	garden.set_weather("clear")
	ctl.speech.clear()

	# ---------------------------------------------------------------- G4 lived-in traces
	var tr4: RoomTraces = main.room_traces
	t.check(tr4 != null, "G4: room traces installed")
	t.check(tr4.has_trace("blanket"), "G4: a morning (8 h) bed keeps its crumpled blanket")
	ctl.asa.outfit = "DEFAULT"
	tr4.sync_slippers()
	t.check(tr4.slippers_visible() and tr4.slippers_node() != null, "G4: slippers wait by the bed while Asa wears day clothes")
	var sofa: FurnitureNode = main.room.placement_node("p-sofa")
	tr4._on_interaction("p-sofa", "SIT", "FINISHED", "")
	t.check(tr4.has_trace("book", "p-sofa"), "G4: after sitting on the sofa a book stays on it")
	var shelf = main.room.placement_node("p-shelf")
	if shelf != null:
		tr4._on_interaction("p-shelf", "READ", "FINISHED", "")
		t.check(tr4.has_trace("book", "p-shelf"), "G4: after reading, a book is left on the floor by the shelf")
	var n0 := tr4.count()
	tr4.step(RoomTraces.BOOK_TIME + 1.0)
	t.check(not tr4.has_trace("book") and tr4.has_trace("blanket"), "G4: books are tidied away later, the morning blanket stays (%d -> %d)" % [n0, tr4.count()])
	_push("scene.load", _scene([["p-rt", "table_round_wood", 3, 4]], 15, "DAY"))
	await t.process_frame
	await t.process_frame
	t.check(not tr4.has_trace("blanket"), "G4: no morning blanket in the afternoon")
	tr4.on_tea(main.room.placement_node("p-rt"))
	t.check(tr4.has_trace("cup", "p-rt"), "G4: a cup stays on the table where she sipped tea")
	tr4.step(RoomTraces.CUP_TIME + 1.0)
	t.check(not tr4.has_trace("cup"), "G4: the cup is gone later")
	t.check(tr4.ctl == ctl, "G4: traces follow Asa's real interactions only (no score)")

	# ---------------------------------------------------------------- C3 plant-side seat
	_push("scene.load", _scene([["p-zarm", "armchair_peach", 5, 2]], 15, "DAY"))
	await t.process_frame
	await t.process_frame
	var before: Array = ctl.seat_candidates()
	var arm_i := before.find("p-zarm")
	_push("scene.load", _scene([["p-zarm", "armchair_peach", 5, 2], ["p-plx", "plant_small_b", 5, 1]], 15, "DAY"))
	await t.process_frame
	await t.process_frame
	var after: Array = ctl.seat_candidates()
	t.check(arm_i > before.find("p-sofa") and after.find("p-zarm") < after.find("p-sofa"), "C3: a plant beside the armchair makes it her preferred comfy seat (%s -> %s)" % [str(before), str(after)])
	_push("scene.load", _scene([], 15, "DAY"))
	await t.process_frame
	await t.process_frame

	# ---------------------------------------------------------------- G8 ambient sound
	var ss: RoomSoundscape = main.soundscape
	t.check(ss != null and ss.sfx == main.home_sfx, "G8: ambient sound installed and follows the sound setting")
	main.home_sfx.enabled = true
	ss.set_paused(false)
	ss.set_time("DAY", 7)
	t.check(ss.pick() == "birds", "G8: birds in the morning")
	ss.set_time("DAY", 14)
	t.check(ss.pick() == "", "G8: quiet in the afternoon")
	ss.set_time("NIGHT", 22)
	t.check(ss.pick() == "crickets", "G8: crickets at night")
	garden.set_weather("rain")
	t.check(ss.pick() == "rain", "G8: soft rain while it rains")
	garden.set_weather("clear")
	ss.set_time("DAY", 7)
	ss.set_paused(true)
	t.check(ss.pick() == "" and ss.current == "", "G8: silent while the app is paused")
	ss.set_paused(false)
	main.home_sfx.enabled = false
	ss.refresh()
	t.check(ss.pick() == "" and ss.current == "", "G8: silent when sound effects are off")
	main.home_sfx.enabled = true
	for k in ["rain", "birds", "crickets"]:
		var st: AudioStreamWAV = ss.stream(k)
		t.check(st != null and st.loop_mode == AudioStreamWAV.LOOP_FORWARD and st.data.size() > RoomSoundscape.RATE * 2, "G8: %s is a looped procedural clip (%.1f s)" % [k, st.data.size() / 2.0 / RoomSoundscape.RATE])
	t.check(ss._player.volume_db <= -18.0, "G8: low volume (%.0f dB)" % ss._player.volume_db)

	# ---------------------------------------------------------------- C5 guests
	var g: RoomGuests = main.room_guests
	# round F: the squirrel ships (a window + 2 plants by day); these checks are about the cat / rabbit
	var el := func() -> Array: return g.eligible().filter(func(k): return k != "squirrel")
	t.check(g.eligible().has("squirrel"), "C5 (round F): the starter's window + 2 plants call the squirrel by day")
	t.check(el.call() == ["cat"], "C5: the starter room (rug + sofa, 2 plants) calls only the cat: %s" % str(g.eligible()))
	var no_rug: Dictionary = _scene([], 15, "DAY")
	no_rug["placements"] = (no_rug["placements"] as Array).filter(func(p): return not str(p["furnitureId"]).begins_with("rug_round"))
	_push("scene.load", no_rug)
	await t.process_frame
	await t.process_frame
	t.check(el.call().is_empty(), "C5: without a rug (a doormat does not count) no cat: %s" % str(g.eligible()))
	_push("scene.load", _scene([["p-rug", "rug_round_pink", 2, 3], ["p-pl2", "plant_potted", 5, 0], ["p-pl3", "plant_small_b", 0, 5]], 15, "DAY"))
	await t.process_frame
	await t.process_frame
	t.check(el.call() == ["cat", "rabbit"], "C5: a rug + cushion seat calls the cat, 3 plants call the rabbit: %s" % str(g.eligible()))
	main.room_ambient.set_lighting("NIGHT")
	t.check(not g.time_ok("rabbit") and g.time_ok("cat"), "C5 (review r3): at night only the cat comes, to sleep on the rug")
	main.room_ambient.set_lighting("DUSK")
	t.check(g.time_ok("cat") and not g.time_ok("rabbit"), "C5: the cat also comes at dusk, the rabbit keeps to daylight")
	main.room_ambient.set_lighting("DAY")
	garden.set_weather("rain")
	t.check(not g.weather_ok("rabbit") and g.weather_ok("cat"), "C5 (review r4): rain keeps the bunny away, the kitty comes indoors")
	garden.set_weather("clear")
	var said := []
	g.on_arrived = func(k, first): said.append([k, first])
	g.phase = "idle"
	g._wait = 0.01
	g.step(0.05)
	t.check(g.phase == "in" and g.kind in ["cat", "rabbit", "squirrel"] and g.visible, "C5: a guest walks in when its wait is over (%s)" % g.kind)
	var k1 := g.kind
	g.step(RoomGuests.WALK_TIME + 0.05)
	t.check(g.phase == "stay" and g.pos.distance_to(g.spot(k1)) < 40.0, "C5: settles on the front-left grass")
	t.check(said.size() == 1 and said[0][0] == k1 and said[0][1] == true and g.has_seen(k1), "C5: first visit is remembered on device: %s" % str(said))
	var s: Vector2 = Vector2(main.room.size)
	var gr: Vector2 = Iso.local_to_grid(g.spot(k1))
	# wave 2 (t282): guests come inside the room now (was: the garden outside)
	t.check(gr.x >= 0.0 and gr.y >= 0.0 and gr.x <= s.x and gr.y <= s.y, "C5/W2: the spot is inside the room (%s)" % gr)
	# round K: the stay is clock-dependent (a night nap doubles it, a pink rug x1.4): bound it so
	# the test does not depend on the hour it runs at
	g._stay = minf(g._stay, 70.0)
	for i in 100:
		g.step(1.0)
		if g.phase == "idle":
			break
	t.check(g.phase == "idle" and not g.visible and g._wait >= RoomGuests.GAP.x * 0.7, "C5: leaves on its own, next visit minutes later")
	g._wait = 0.01
	g.step(0.05)
	t.check(g.kind != k1 and g.kind != "", "C5: both guests take turns (%s then %s)" % [k1, g.kind])
	g.step(RoomGuests.WALK_TIME + 0.05)
	g.leave()
	g.step(RoomGuests.WALK_TIME + 0.1)
	g.on_arrived = main._on_guest_arrived
	t.check(AsaLines.pool("visitor_cat").size() >= 2 and AsaLines.pool("visitor_rabbit").size() >= 2, "C5: prewritten lines for the cat and rabbit")
	main.reduced_motion = true
	g.reduced_motion = true
	t.check(g.weather_ok("cat"), "C5 (review r4): reduced motion shows guests still instead of hiding them")
	g.reduced_motion = false
	main.reduced_motion = false
	# album row (round F: the random walk-in above may be the squirrel, so the three are marked here)
	g.mark_seen("bird")
	g.mark_seen("cat")
	g.mark_seen("rabbit")
	var comp: RoomCompanion = main.room_companion
	var slots := comp.guest_slots()
	t.check(slots.size() == 3 and slots.all(func(a): return str(a["date"]) != ""), "C5: album guest row has bird, cat and rabbit, all seen now")
	comp.open_card("album")
	await t.process_frame
	var row = comp.body.find_child("GuestRow", true, false)
	t.check(row != null and row.get_child_count() == 3, "C5: the album shows the 'Khách ghé chơi' row")
	t.check(comp.btn_action.visible and comp.btn_action.text == "Chụp ảnh", "G7: the album offers 'Chụp ảnh'")
	# review r2: the engine no longer writes guests.json; Kotlin's copy (life.guests) comes back on restart
	var g2 := RoomGuests.new()
	g2.seen_path = g.seen_path
	g2._load_seen()
	g2.take_host(g.seen.duplicate())
	t.check(g2.has_seen("cat") and g2.has_seen("rabbit") and g2.has_seen("bird"), "C5: guests seen survive a restart (from Kotlin)")
	t.check(not FileAccess.file_exists(g.seen_path), "review r2: no engine guests.json is written")
	g2.free()

	# ---------------------------------------------------------------- G7 photo mode
	comp._on_action()
	await t.process_frame
	var pm: RoomPhotoMode = main.photo_mode
	t.check(pm.active and pm.visible and not comp.is_open(), "G7: 'Chụp ảnh' closes the album and opens photo mode")
	t.check(not main.room_hud.visible and not main.editor.hud.visible, "G7: the HUD and the arrange button step aside")
	t.check(main.camera.target_zoom > main.camera.fit_zoom * 1.3, "G7: the camera eases in toward Asa")
	var path = await pm.shoot()
	t.check(pm.shots == 1 and pm.last_path.begins_with(pm.photo_dir) and pm.toast.visible and pm.toast.text == "Đã chụp, ảnh lưu trong app" and not pm.hint.visible, "G7: the shutter saves inside the app and says so")
	t.check(not pm.last_path.begins_with("/") and pm.photo_dir.begins_with("user://"), "G7: photos stay in the app sandbox (no gallery, no share)")
	pm.exit()
	t.check(not pm.active and main.room_hud.visible and main.editor.hud.visible, "G7: 'Xong' brings the HUD back")
	t.check(main.camera.companion and is_equal_approx(main.camera.target_zoom, main.camera.companion_zoom()), "G7 + wave 1: the camera returns to the companion view it came from")
	DirAccess.make_dir_recursive_absolute(pm.photo_dir)
	for i in RoomPhotoMode.KEEP + 3:
		var f := FileAccess.open(pm.photo_dir + "asahome_t_%03d.png" % i, FileAccess.WRITE)
		f.store_string("x")
		f.close()
	pm.prune()
	t.check(pm.photos().size() == RoomPhotoMode.KEEP and not pm.photos().has("asahome_t_000.png"), "G7: keeps the newest %d photos" % RoomPhotoMode.KEEP)
	for f in pm.photos():
		DirAccess.remove_absolute(ProjectSettings.globalize_path(pm.photo_dir + f))

	# G7 double-tap toward Asa and back
	var cam = main.camera
	cam.enter_overview()
	cam._note_tap(Vector2(400, 400))
	cam._note_tap(Vector2(410, 404))
	t.check(cam.companion and cam.target_zoom >= cam.companion_zoom() - 0.001 and cam.target_zoom > cam.fit_zoom, "G7 + wave 1: double-tap from the overview goes close to Asa")
	cam._last_tap_ms = -100000
	cam._note_tap(Vector2(400, 400))
	cam._note_tap(Vector2(402, 400))
	t.check(not cam.companion and is_equal_approx(cam.target_zoom, cam.fit_zoom), "G7 + wave 1: double-tap again shows the whole room")
	cam._note_tap(Vector2(100, 100))
	cam._note_tap(Vector2(600, 500))
	t.check(is_equal_approx(cam.target_zoom, cam.fit_zoom), "G7: two taps far apart are not a double-tap")
	main.enter_companion_view(true)

	# ---------------------------------------------------------------- A5 mood check-in
	comp.presence = fx.presence()
	comp.open_card("diary")
	await t.process_frame
	var mood = comp.body.find_child("MoodRow", true, false)
	t.check(mood != null and mood.get_child_count() == 5, "A5: today's diary page asks 'Hôm nay bạn thấy thế nào?' with 5 choices")
	t.check(comp.mood_today() == "" and not main.room_ambient.cozy, "A5: nothing chosen yet, room unchanged (skipping is fine)")
	var coins_before: int = tr.received.size()
	comp._queue.clear()
	comp.set_mood("tired")
	t.check(comp.mood_today() == "tired" and main.room_ambient.cozy, "A5: 'Mệt' dims the room warmly")
	t.check(main.room_ambient.lamps_lit() and main.room_ambient.glow_count() >= 1, "A5: the lamps light up (%d)" % main.room_ambient.glow_count())
	t.check(comp.pending_lines().size() > 0 and comp.pending_lines()[0] == "mood_tired", "A5: Asa answers with a prewritten line: %s" % str(comp.pending_lines()))
	var sent_after: int = tr.received.size()
	var mood_events := 0
	for i in range(coins_before, sent_after):
		var msg := str(tr.received[i]).to_lower()
		# wave 2 (t282): the mood is mirrored to the Kotlin store on this device (LOCAL_SET), never anything else
		if "mood" in msg and not ("local_set" in msg and "\"section\":\"mood\"" in msg):
			mood_events += 1
	t.check(mood_events == 0, "A5: the mood only goes to the on-device Kotlin store (no score, no coins)")
	t.check(comp.body.find_child("MoodRow", true, false) == null, "review r2: once chosen, the check-in steps aside for today")
	comp.set_mood("happy")
	t.check(not main.room_ambient.cozy, "A5: 'Vui' brings the normal light back")
	var saved := comp._moods()
	t.check(saved.size() == 1 and saved.values()[0] == "happy", "A5: one entry per day: %s" % str(saved))
	t.check(not FileAccess.file_exists(comp.mood_path), "review r2: no engine mood.json (Kotlin keeps it via LOCAL_SET)")
	# tapping Asa: first tap of the day asks (once), skippable, then taps are normal again
	comp._mood_mem.clear()
	comp.apply_mood()
	comp.close()
	comp.mood_offer = true
	ctl.speech.clear()
	ctl._on_asa_tapped()
	t.check(comp.mood_strip.visible and comp.mood_strip.find_child("Mood_later", true, false) != null, "A5: tapping Asa offers the mood chips with 'Để sau'")
	t.check(not ctl.speech.is_showing() and ctl.last_line_id == "mood_ask_1" and str(comp.mood_strip.find_child("MoodCheck", true, false).get_child(0).text).begins_with("Hôm nay bạn thấy thế nào?"), "A5 + wave 1: Asa asks the question in her in-room bubble (voice only, no second bubble)")
	t.check(comp.mood_is_bubble(), "wave 1: the mood check-in is anchored above Asa")
	var mr: Rect2 = comp.mood_strip.get_global_rect()
	var head: Vector2 = comp.mood_anchor()
	t.check(mr.end.y <= head.y + 1.0 and mr.position.x <= head.x and mr.end.x >= head.x, "wave 1: the bubble sits above Asa's head (%s vs %s)" % [mr, head])
	comp.skip_mood()
	t.check(not comp.mood_strip.visible and comp.mood_today() == "" and not main.room_ambient.cozy, "A5: 'Để sau' just closes it, nothing stored as a mood")
	ctl.speech.clear()
	ctl._on_asa_tapped()
	t.check(not comp.mood_strip.visible, "A5: asked at most once a day")
	var saved2 := comp._moods()
	t.check(saved2.get("_asked", "") != "" and saved2.size() == 1, "A5: only the 'asked today' mark is kept: %s" % str(saved2))
	comp.mood_offer = false
	for m in RoomCompanion.MOODS:
		t.check(AsaLines.pool("mood_" + m).size() >= 1, "A5: prewritten reply for %s" % m)
	var dash := false
	for d in [RoomCompanion.T_VI, RoomPhotoMode.T_VI]:
		for k in d:
			if typeof(d[k]) == TYPE_STRING and ("—" in d[k] or "–" in d[k]):
				dash = true
	for pool in ["visitor_cat", "visitor_rabbit", "mood_ask", "mood_happy", "mood_ok", "mood_tired", "mood_sad", "mood_stressed"]:
		for l in AsaLines.pool(pool):
			if "—" in str(l[1]) or "–" in str(l[1]):
				dash = true
	t.check(not dash, "P8: new Vietnamese text has no dashes")
	comp.close()
	DirAccess.remove_absolute(ProjectSettings.globalize_path(comp.mood_path))
	DirAccess.remove_absolute(ProjectSettings.globalize_path(g.seen_path))
	main.queue_free()
	await t.process_frame
