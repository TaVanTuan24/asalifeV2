## Round G: shy reaction (art p8_v3), Christmas sprites (tree / ornaments / star / wall lights),
## every Button >= 48 dp at cpd 1.65 / 1.83, TECH regressions (guest sheet drain, life-only resync,
## exit waits for the outbox) and the round G game / UX checks.
extends RefCounted

var tr
var r6 = load("res://tests/test_r6.gd").new()

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _boot(t, transport_script := "res://tests/fake_transport.gd"):
	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load(transport_script).new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": true, "authoritative": "kotlin", "coins": 100,
		"nowEpochMs": 1795665600000.0, "utcOffsetMinutes": 420})
	main.room_hud._finish_tips()
	var p: Dictionary = DemoScene.starter(930)
	p["clockHour"] = 14
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	p["life"] = r6._life(HomeClock.date_string())
	_push("scene.load", p)
	await t.process_frame
	await t.process_frame
	await t.process_frame
	var ctl = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true
	return main

## Every visible Button's hit rect is at least 48 dp on both sides.
func _buttons(t, main, what: String) -> void:
	var small: Array = []
	var n := 0
	var stack: Array = [main]
	var min_px := ScreenLayout.dp(48.0) - 0.75
	while not stack.is_empty():
		var c: Node = stack.pop_back()
		for k in c.get_children():
			stack.append(k)
		if c is Button and (c as Button).is_visible_in_tree():
			n += 1
			var sz: Vector2 = (c as Button).get_global_rect().size
			if sz.x < min_px or sz.y < min_px:
				small.append("%s %s" % [c.name, str(sz.round())])
	t.check(n > 0 and small.is_empty(), "buttons %s: all %d >= 48 dp (%s)" % [what, n, str(small.slice(0, 6))])

func run(t) -> void:
	var main = await _boot(t)
	await _shy(t, main)
	await _xmas_art(t, main)
	await _tech(t, main)
	await _game_ux(t, main)
	main.queue_free()
	await t.process_frame
	await _scan(t)
	await _exit_outbox(t)

# ---------------------------------------------------------------- shy (asa_sheets_p8_v3, md5 297efd64)
func _shy(t, main) -> void:
	var ctl: AsaController = main.asa_controller()
	var asa: AsaCharacter = ctl.asa
	var ss: AsaSpriteSet = asa.sprites
	var all := true
	for o in ["default", "pajama", "office"]:
		for f in ["E", "S", "W", "N"]:
			var c := ss.exact_clip(o, "shy", f)
			if c.is_empty() or int(c.get("frames", 0)) != 8 or absf(float(c.get("fps", 0)) - 8.0) > 0.01 or bool(c.get("loop", true)):
				all = false
	t.check(all, "shy: 8 frames at 8 fps, one-shot, for every outfit and facing")
	var desc = JSON.parse_string(FileAccess.get_file_as_string("res://assets/asa/asa_sheets.json"))
	t.check(typeof(desc) == TYPE_DICTIONARY and str(desc.get("note", "")).contains("p8") and desc["outfits"]["default"].has("bounce_E") and desc["outfits"]["default"].has("shy_E"), "shy: the p8_v3 descriptor (bounce kept, shy added)")
	asa.reduced_motion = false
	asa.clear_oneshot()
	var s0 := asa.shies
	t.check(asa.play_shy() == "shy" and asa.is_shy() and asa.shies == s0 + 1, "shy: plays the shy one-shot")
	for i in 12:
		asa.tick(0.1)
	t.check(not asa.is_shy() and asa.oneshot_state() == "", "shy: back to idle after 8 frames (1 s)")
	asa.reduced_motion = true
	t.check(asa.play_shy() == "react", "shy: reduced motion falls back to the react pose")
	asa.clear_oneshot()
	asa.reduced_motion = false
	# triggers
	ctl.shy_reasons.clear()
	main.open_care_menu(true)
	await t.process_frame
	var cb: Button = main.care_menu.compliment_btn
	t.check(cb != null and cb.get_node_or_null("Icon") is HudIcon and not cb.text.is_empty(), "shy: 'Khen Asa' in the care menu (drawn icon)")
	if cb != null:
		cb.pressed.emit()
	await t.process_frame
	t.check(ctl.shy_reasons.has("compliment") and asa.is_shy() and ctl.compliments >= 1 and not main.care_menu.is_open(), "shy: a compliment makes her shy")
	asa.clear_oneshot()
	var rf = main.room_round_f
	rf.named.clear()
	rf.name_kind = "puppy"
	rf.submit_name("Mochi")
	t.check(ctl.shy_reasons.count("name") == 1, "shy: naming a guest the first time")
	rf.name_kind = "puppy"
	rf.submit_name("Mochi 2")
	t.check(ctl.shy_reasons.count("name") == 1, "shy: renaming the same guest does not repeat it")
	asa.clear_oneshot()
	main.room_r2._finish_outcome("teddy", {"moment": "normal"})
	t.check(ctl.shy_reasons.has("hug") and asa.is_shy(), "shy: the end of a hug (over the tier bounce)")
	asa.clear_oneshot()
	main.room_companion.apply_presence({"bond": {"level": 3, "justLeveled": true}})
	t.check(ctl.shy_reasons.has("bond"), "shy: a new affection level")
	asa.clear_oneshot()
	for pool in ["complimented", "shy_name", "shy_hug"]:
		t.check(not AsaLinesG.pick(pool).is_empty(), "shy: lines for %s" % pool)

# ---------------------------------------------------------------- Christmas sprites
func _xmas_art(t, main) -> void:
	var art := RoomXmasArt.get_art()
	t.check(art.ok, "xmas art: all six sprites load")
	var spec = JSON.parse_string(FileAccess.get_file_as_string("res://assets/seasonal/christmas/xmas_items.json"))
	var items: Dictionary = spec.get("items", {}) if typeof(spec) == TYPE_DICTIONARY else {}
	var tb: Dictionary = items.get("xmas_tree_bare.png", {})
	var lr: Dictionary = items.get("xmas_lights_wall_R.png", {})
	var ll: Dictionary = items.get("xmas_lights_wall_L.png", {})
	t.check(Vector2(tb.get("anchor", [0, 0])[0], tb.get("anchor", [0, 0])[1]) == RoomXmasArt.TREE_ANCHOR and Vector2(tb["size"][0], tb["size"][1]) == RoomXmasArt.TREE_SIZE, "xmas art: tree 80x162, anchor [40,95] (spec)")
	t.check(Vector2(lr["anchor"][0], lr["anchor"][1]) == RoomXmasArt.LIGHTS_ANCHOR_R and Vector2(ll["anchor"][0], ll["anchor"][1]) == RoomXmasArt.LIGHTS_ANCHOR_L and float(lr["hookHeightPx"]) == RoomXmasArt.HOOK_PX, "xmas art: lights anchors R [3,165] / L [131,165], hook 162 (spec)")
	t.check(art.tree_bare.get_size() == RoomXmasArt.TREE_SIZE and art.ornaments.get_size() == RoomXmasArt.TREE_SIZE and art.star.get_size() == RoomXmasArt.TREE_SIZE and art.lights_r.get_size() == RoomXmasArt.LIGHTS_SIZE, "xmas art: layers share the tree canvas; strings 134x76")
	# every ornament box holds one ornament, the boxes never overlap
	var img := art.ornaments.get_image()
	if img.is_compressed():
		img.decompress()
	var boxes_ok := RoomXmasArt.ORNAMENT_BOXES.size() == 7
	var opaque := 0
	for i in RoomXmasArt.ORNAMENT_BOXES.size():
		var b: Rect2 = RoomXmasArt.ORNAMENT_BOXES[i]
		var cnt := 0
		for y in range(int(b.position.y), int(b.end.y)):
			for x in range(int(b.position.x), int(b.end.x)):
				if img.get_pixel(x, y).a > 0.0:
					cnt += 1
		if cnt == 0:
			boxes_ok = false
		opaque += cnt
		for j in range(i + 1, RoomXmasArt.ORNAMENT_BOXES.size()):
			if b.intersects(RoomXmasArt.ORNAMENT_BOXES[j]):
				boxes_ok = false
	var total := 0
	for y in img.get_height():
		for x in img.get_width():
			if img.get_pixel(x, y).a > 0.0:
				total += 1
	t.check(boxes_ok and opaque == total, "xmas art: 7 disjoint ornament boxes cover the whole layer (%d / %d px)" % [opaque, total])
	var df: RoomDecorF = main.room_decor_f
	var life := {"event": {"decor": "xmas"}, "keepsakes": [], "xmas": {"ornaments": 3, "total": 7, "active": true, "starReady": false, "starFlag": "xmas_star_2026", "starPlaced": false}}
	main.room_garland.set_effects(["fairy_pink"])
	df.apply_life(life)
	t.check(df.sprite_mode and df.tree_node != null and df.tree_node.get_parent() == main.room.entities, "xmas art: the sprite tree stands in Entities (depth-sorted)")
	t.check(df.tree_node.ornaments_shown == 3 and df.ornament_points().size() == 3, "xmas art: day 3 of the chain shows 3 ornaments")
	t.check(df.tree_node.position == Iso.tile_top(df.tree_cell) and not main.room.get("_blocked").has(df.tree_cell), "xmas art: the tree is on a free cell at P(pos)")
	t.check(main.room_garland.suppressed and not main.room_garland.visible, "xmas art: RoomGarland suppressed while the sprites show")
	# the strings: never on window_curtain_pink, hooks 162 px above the floor, 12 bulbs each
	var curtain := {}
	for n in main.room.placement_nodes():
		if n is FurnitureNode and n.furniture_id == "window_curtain_pink":
			for x in range(n.tile_rect.position.x, n.tile_rect.end.x):
				for y in range(n.tile_rect.position.y, n.tile_rect.end.y):
					curtain[Vector2i(x, y)] = "R" if (n.rotation_q & 1) == 0 else "L"
	t.check(not curtain.is_empty(), "xmas art: the starter room has the pink curtain")
	var over := false
	for sgm in df.light_segments:
		var c0: Vector2i = sgm[1]
		var c1: Vector2i = c0 + (Vector2i(1, 0) if sgm[0] == "R" else Vector2i(0, 1))
		for c in [c0, c1]:
			if curtain.get(c, "") == sgm[0]:
				over = true
	t.check(not df.light_segments.is_empty() and not over, "xmas art: light strings never over window_curtain_pink (%s)" % str(df.light_segments))
	t.check(df.light_nodes.size() == df.light_segments.size() and df.light_nodes[0].get_parent() == main.room.wall_items, "xmas art: one [2,1] string node per segment on WallItems")
	var hook_ok := true
	for i in df.light_nodes.size():
		var ln = df.light_nodes[i]
		var first_hook: Vector2 = (Vector2(3, 3) if ln.side == "R" else Vector2(131, 3)) - ln.anchor()
		if absf(first_hook.y + 162.0) > 0.01 or absf(first_hook.x) > 0.01:
			hook_ok = false
	t.check(hook_ok, "xmas art: end hook at P(pos), 162 px up the wall")
	t.check(df.light_bulbs().size() == 12 * df.light_segments.size(), "xmas art: 12 bulbs per string")
	var ln0 = df.light_nodes[0]
	ln0.reduced_motion = false
	var a0: float = ln0.bulb_alpha(0)
	ln0._process(0.4)
	t.check(absf(ln0.bulb_alpha(0) - a0) > 0.01 and ln0.glow != null and (ln0.glow.material as CanvasItemMaterial).blend_mode == CanvasItemMaterial.BLEND_MODE_ADD, "xmas art: the bulbs twinkle with an additive glow")
	ln0.reduced_motion = true
	t.check(ln0.bulb_alpha(0) == ln0.bulb_alpha(5), "xmas art: reduced motion keeps a steady glow")
	# all 7 -> the star waits beside the tree; a tap puts it on top (Kotlin flag)
	life["xmas"] = {"ornaments": 7, "total": 7, "active": true, "starReady": true, "starFlag": "xmas_star_2026", "starPlaced": false}
	df.apply_life(life)
	t.check(df.tree_node.ornaments_shown == 7 and df.can_place_star() and df.tree_node.star_waiting, "xmas art: 7 ornaments, the star waits beside the tree")
	var n0: int = tr.received.size()
	t.check(df.place_star() and df.tree_node.star_on and not df.tree_node.star_waiting, "xmas art: the star goes on the tree")
	var sent: Array = tr.received.slice(n0).filter(func(m): return "xmas_star_2026" in m)
	t.check(sent.size() == 1, "xmas art: the star is kept (LOCAL_SET flags)")
	t.check(df.star_point().distance_to(df.tree_at + Vector2(0.5, -82)) < 1.0, "xmas art: the star sits on the tree tip")
	# fallback: no art -> the code-drawn tree and lights, the garland back
	df.use_art = false
	df.relayout()
	t.check(not df.sprite_mode and df.tree_node == null and df.light_nodes.is_empty() and df.tree_at != Vector2.INF, "xmas art: code-drawn fallback kept")
	t.check(not main.room_garland.suppressed and main.room_garland.visible, "xmas art: garland back with the fallback")
	df.use_art = true
	df.apply_life({"event": {}, "keepsakes": []})
	t.check(not df.sprite_mode and df.tree_node == null, "xmas art: gone after the season")

# ---------------------------------------------------------------- TECH regressions
func _tech(t, main) -> void:
	# TECH 2: release drains pending threaded loads (per-species generation)
	GuestSheets.resident = {}
	var gs := GuestSheets.new().load_from(GuestSheets.PATH, true)
	var kind := "puppy" if gs.known("puppy") else "cat"
	var g0 := int(gs.generation.get(kind, 0))
	gs.request(kind)
	gs.release(kind)
	for i in 30:
		gs.poll()
		OS.delay_msec(5)
	t.check(GuestSheets.shared_bytes() == 0 and gs.pending.is_empty(), "guest_sheets: request, release, poll -> nothing resident (%d B)" % GuestSheets.shared_bytes())
	t.check(int(gs.generation.get(kind, 0)) == g0 + 1, "guest_sheets: release bumps the generation")
	gs.request(kind, true)
	t.check(GuestSheets.shared_bytes() > 0, "guest_sheets: a new request loads again")
	gs.release(kind)
	t.check(GuestSheets.shared_bytes() == 0, "guest_sheets: and releases cleanly")
	# TECH 3: one coalesced life-only resync per gap, until the full life arrives
	var hl = main.home_life
	hl.apply_full(r6._life(HomeClock.date_string()), 20)
	var c0: int = tr.received.filter(func(m): return "life_rev" in m).size()
	hl.on_update({"rev": 23, "base": 22, "delta": {"streak": 1}, "removed": [], "result": {}})
	hl.on_update({"rev": 24, "base": 23, "delta": {"streak": 2}, "removed": [], "result": {}})
	var rs: Array = tr.received.filter(func(m): return "life_rev" in m)
	t.check(rs.size() == c0 + 1 and hl.life_resync_inflight, "life: two gaps -> one resync in flight")
	t.check(str(rs.back()).contains("\"lifeOnly\":true"), "life: the resync is life-only")
	_push("scene.life", {"life": r6._life(HomeClock.date_string(), {"streak": 4}), "lifeRev": 30})
	await t.process_frame
	t.check(not hl.life_resync_inflight and hl.life_rev == 30, "life: scene.life clears the in-flight flag")
	hl.on_update({"rev": 33, "base": 32, "delta": {}, "removed": [], "result": {}})
	t.check(tr.received.filter(func(m): return "life_rev" in m).size() == c0 + 2, "life: a later gap asks again")

func _exit_outbox(t) -> void:
	# exit waits past the 1.5 s fallback while the host link still has messages (reconnecting)
	var main = await _boot(t, "res://tests/fake_transport_outbox.gd")
	main.quit_enabled = false
	tr.queued = 2
	main.request_exit()
	main.tick_exit(1.6)
	t.check(main.exit_waiting, "exit: still waiting after 1.5 s while the outbox has 2 messages")
	tr.queued = 0
	main.tick_exit(0.1)
	t.check(not main.exit_waiting and main.exit_how == "fallback", "exit: quits once the outbox is empty")
	tr.queued = 5
	main.request_exit()
	for i in 4:
		main.tick_exit(0.8)
	t.check(not main.exit_waiting and main.exit_how == "timeout", "exit: gives up at 3 s (outbox still full)")
	main.queue_free()
	await t.process_frame

# ---------------------------------------------------------------- round G game / UX
func _game_ux(t, main) -> void:
	var hud: RoomHud = main.room_hud
	t.check(str(RoomHud.VI.get("more", "")) == "Khác…", "UX 10: 'Thêm' renamed 'Khác…'")
	t.check(RoomRoundF.TREAT_ICON.size() == 6, "GAME 2: a treat per species")
	for k in ["puppy", "hamster", "squirrel"]:
		t.check(not AsaLinesG.pick("moment_" + k).is_empty() and not AsaLinesG.pick("treat_" + k).is_empty(), "GAME 2: %s moment + treat lines" % k)
	var r2: RoomR2 = main.room_r2
	t.check(RoomR2.BEAT_WINDOW >= 0.10 and RoomR2.BEAT_WINDOW <= 0.12 and RoomR2.STIR_TURN_S == 8.0, "GAME 3: stir window 0.10-0.12 s, 8 s turn")
	for q in ["good", "great", "perfect"]:
		t.check(q in RoomR2.TIERS, "GAME 3: tier %s" % q)
	t.check(str(r2._t().get("pour", "")) == "Giữ để rót, thả tay ở vạch", "UX 9: tea text")

# ---------------------------------------------------------------- every Button >= 48 dp
func _scan(t) -> void:
	for cpd in [1.65, 1.83]:
		ScreenLayout.forced_cpd = cpd
		var main = await _boot(t)
		var tag := " @%.2f" % cpd
		_buttons(t, main, "home" + tag)
		main.room_hud.set_more_open(true)
		await t.process_frame
		_buttons(t, main, "more panel" + tag)
		main.room_hud.set_more_open(false)
		main.open_care_menu(true)
		await t.process_frame
		await t.process_frame
		_buttons(t, main, "care menu" + tag)
		main.care_menu.close()
		main.room_shop.open()
		await t.process_frame
		await t.process_frame
		_buttons(t, main, "shop" + tag)
		main.room_shop.close()
		main.room_companion.open_card("diary")
		await t.process_frame
		await t.process_frame
		_buttons(t, main, "diary" + tag)
		main.room_companion.close()
		main.room_r2.open_checklist()
		await t.process_frame
		_buttons(t, main, "checklist" + tag)
		main.room_r2.close_checklist()
		await t.process_frame
		main.queue_free()
		await t.process_frame
	ScreenLayout.forced_cpd = 0.0
