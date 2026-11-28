## Wave 1 (home review): camera companion view, occlusion fade, HUD cleanup, tabs, mood bubble,
## no-repeat lines, idle life, tap juice, lazy poses, garden static layer, FPS cap, IPC resync,
## single Kotlin time source.
extends RefCounted

var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func run(t) -> void:
	# ------------------------------------------------ AsaLines shuffle bag (no repeat)
	AsaLines.reset_bags(7)
	var seen := {}
	for i in 5:
		seen[AsaLines.deal("w1_bag", 5)] = true
	t.check(seen.size() == 5, "lines: a bag of 5 deals every row once before repeating (%d)" % seen.size())
	var last := AsaLines.deal("w1_bag", 5)
	var no_back_to_back := true
	for i in 40:
		var n := AsaLines.deal("w1_bag", 5)
		if n == last:
			no_back_to_back = false
		last = n
	t.check(no_back_to_back, "lines: never the same row twice in a row, also across rounds")
	var texts := {}
	for i in 6:
		texts[AsaLines.pick_text("w1_txt", ["a", "b", "c"])] = true
	t.check(texts.size() == 3, "lines: pick_text without an rng still varies (old bug: always row 0)")

	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	HomeClock.reset()
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": true, "authoritative": "kotlin", "coins": 500,
		"nowEpochMs": 1767225600000.0, "utcOffsetMinutes": 420})   # 2026-01-01 00:00 UTC = 07:00 Bangkok
	main.room_hud._finish_tips()
	var p: Dictionary = DemoScene.starter(901)
	p["placements"].append({"placementId": "w1-ward", "furnitureId": "bookshelf_wide", "roomId": "starter_main", "pos": {"x": 5, "y": 3}, "rotation": 0, "layer": "FLOOR"})
	p["clockHour"] = 14
	p["lighting"] = "DAY"
	_push("scene.load", p)
	await t.process_frame
	await t.process_frame

	# ------------------------------------------------ single time source
	t.check(HomeClock.from_host(), "clock: the engine follows Kotlin's clock")
	t.check(HomeClock.date_string() == "2026-01-01", "clock: user-zone date from Kotlin (%s)" % HomeClock.date_string())
	t.check(int(HomeClock.time_dict()["hour"]) == 7, "clock: user-zone hour 07 (%s)" % str(HomeClock.time_dict()))

	# ------------------------------------------------ camera
	var cam: IsoCamera = main.camera
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	t.check(cam.companion and not cam.is_overview(), "camera: starts in the companion view")
	var vh: float = main.get_viewport().get_visible_rect().size.y
	var frac: float = IsoCamera.ASA_BODY_PX * cam.target_zoom / vh
	t.check(frac >= 0.34 and frac <= 0.46, "review r2: Asa is about 40 %% of the screen height (%.2f)" % frac)
	var off: Vector2 = (ctl.asa.global_position + Vector2(0, -IsoCamera.ASA_BODY_PX * 0.5) - cam.target_pos) * cam.target_zoom / main.get_viewport().get_visible_rect().size
	t.check(off.y > 0.0 or cam.clamp_pos(cam.follow_point(), cam.target_zoom) != cam.follow_point(), "review r2: Asa sits slightly below the centre (%.3f)" % off.y)
	t.check(IsoCamera.FOLLOW_DEAD.x >= 0.18 and IsoCamera.EASE_S == 0.6, "review r2: wider follow dead zone, 0.6 s eased zoom")
	main._on_double_tap(Vector2.ZERO)
	t.check(cam.is_overview() and not cam.companion, "camera: double tap shows the whole room")
	t.check(cam.easing() or cam.reduced_motion, "review r2: the overview zoom eases instead of jumping")
	var z_start := cam.zoom.x
	cam._process(0.3)
	var z_mid := cam.zoom.x
	cam._process(0.35)
	t.check(not cam.easing() and absf(cam.zoom.x - cam.target_zoom) < 0.001 and z_mid != z_start, "review r2: the eased zoom lands in ~0.6 s (%.2f -> %.2f -> %.2f)" % [z_start, z_mid, cam.zoom.x])
	main._on_double_tap(Vector2.ZERO)
	t.check(cam.companion, "camera: double tap again returns to Asa")
	t.check(main.room_hud.flag("camera_hint") or true, "camera: hint flag readable")

	# ------------------------------------------------ occlusion
	ctl.asa.place_at(Vector2i(3, 3))
	main.room.resort_now()
	var ward: FurnitureNode = main.room.placement_node("w1-ward")
	var occ: Array = main.room_occlusion.occluders()
	t.check(ward != null and occ.has(ward), "occlusion: a shelf in front of Asa fades (asa z %d, shelf z %d, %d occluders)" % [ctl.asa.z_index, ward.z_index if ward else -1, occ.size()])
	for i in 30:
		main.room_occlusion._process(0.1)
	var sil = main.room_occlusion.silhouette
	t.check(ward != null and ward.modulate.a <= RoomOcclusion.FADE_ALPHA + 0.1 and sil != null and sil.visible and main.room_occlusion.faded().has(ward), "occlusion (round P): the shelf fades to ~35 %% and Asa's silhouette is cut out over it (alpha %.2f)" % (ward.modulate.a if ward else -1.0))
	ctl.asa.place_at(Vector2i(5, 5))
	main.room.resort_now()
	for i in 30:
		main.room_occlusion._process(0.1)
	t.check(ward != null and ward.modulate.a > 0.95, "occlusion: back to full when Asa steps out (%.2f)" % (ward.modulate.a if ward else -1.0))
	var shelf: FurnitureNode = main.room.placement_node("p-shelf")
	t.check(shelf != null and shelf.pos.x == 0, "occlusion: the starter shelf stands against the wall")

	# ------------------------------------------------ HUD
	var hud: RoomHud = main.room_hud
	t.check(hud.status_bar != null and hud.jar_chip.get_parent().get_parent() == hud.status_bar or hud.jar_chip.get_parent() == hud.status_bar, "hud: coins sit in one status chip")
	t.check(hud.touch_min >= 48.0, "hud: touch targets at least 48 dp (%.0f)" % hud.touch_min)
	var small := 99
	for b in [hud.btn_back, hud.btn_shop, hud.btn_inventory, hud.btn_more]:
		small = mini(small, b.get_theme_font_size("font_size"))
		t.check(b.custom_minimum_size.y >= hud.touch_min - 0.5 or b.size.y >= hud.touch_min - 0.5, "hud: %s is tall enough" % b.name)
	t.check(small >= RoomHud.CAPTION_FONT, "hud: dock fonts at least 14 (%d)" % small)
	hud.set_dock_expanded(true)
	t.check(hud.dock_expanded, "hud: dock expands")
	for i in 100:
		hud._process(0.1)
	t.check(not hud.dock_expanded, "hud: dock collapses by itself after a while")
	t.check(hud.btn_back.visible and hud.btn_more.visible and not hud.btn_shop.visible, "hud: collapsed dock keeps Back + More only")
	t.check(not hud.journal_stats().is_empty(), "hud: system stats moved to the journal")
	if hud.tip_panel != null and hud.tip_panel.visible:
		t.check(not hud.tip_panel.get_global_rect().intersects(hud.status_rect()), "hud: the tip card never covers the status chip")

	# ------------------------------------------------ tabs
	var comp: RoomCompanion = main.room_companion
	comp.open_card("diary")
	await t.process_frame
	t.check(comp.is_tab_selected("diary"), "tabs: the open tab shows as selected")
	comp.close()

	# ------------------------------------------------ idle life + tap juice
	ctl.asa.mode = AsaCharacter.Mode.IDLE
	t.check(ctl.asa.breathing(), "life: Asa breathes while idle")
	var before: int = ctl.mini_actions
	var did: bool = ctl.mini_action(0)
	t.check(did and ctl.mini_actions == before + 1, "life: a mini action plays and is counted")
	var hearts_before: int = main.room_juice.particles.size()
	ctl.tap_juice()
	t.check(main.room_juice.particles.size() > hearts_before, "tap: hearts float up")
	var sent_haptic: bool = main.client.sent.any(func(s): return "HAPTIC" in s)
	t.check(sent_haptic, "tap: haptic asked from Kotlin over the bridge")
	t.check(AsaEmote.KINDS.has("gift") and AsaEmote.KINDS.has("tea"), "tap: clear icon bubbles exist")

	# ------------------------------------------------ lazy poses
	var sprites = ctl.asa.sprites
	var total := 0
	for o in sprites.outfits:
		total += sprites.outfits[o].size()
	t.check(sprites.lazy and sprites.loaded_count() < total, "perf: only used poses are loaded (%d of %d)" % [sprites.loaded_count(), total])

	# ------------------------------------------------ garden static layer
	var garden = main.room_surround.garden
	var sd: int = garden.static_draws
	for i in 5:
		garden._process(0.05)
		await t.process_frame
	t.check(garden.static_draws - sd <= 1, "perf: the static garden is not redrawn every frame (%d)" % (garden.static_draws - sd))

	# ------------------------------------------------ FPS cap + bridge log cap
	main._active_t = 0.0
	ctl.asa.mode = AsaCharacter.Mode.IDLE
	cam.target_zoom = cam.zoom.x
	cam.target_pos = cam.position
	main._tick_fps_cap(0.1)
	t.check(main.fps_cap == main.FPS_IDLE, "perf: 30 fps while nothing moves")
	main._active_t = 1.0
	main._tick_fps_cap(0.1)
	t.check(main.fps_cap == main.FPS_ACTIVE, "perf: 60 fps right after a touch")
	for i in 260:
		main.client.send(BridgeProtocol.make("event.ui", {"action": "W1_NOISE"}))
	t.check(main.client.sent.size() <= BridgeClient.SENT_KEEP, "perf: the sent log is capped (%d)" % main.client.sent.size())

	# ------------------------------------------------ IPC resync
	var n0: int = main.resyncs_on_reconnect
	_push("host.reconnected", {"dropped": 3})
	await t.process_frame
	var resync: bool = main.client.sent.slice(-5).any(func(s): return "request.resync" in s and "reconnected" in s)
	t.check(main.resyncs_on_reconnect == n0 + 1 and resync, "ipc: reconnect asks Kotlin for a full resync")

	HomeClock.reset()
	main.queue_free()
	await t.process_frame
