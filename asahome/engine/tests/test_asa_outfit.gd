## vc20 pajama + vc21 office outfits, plus approved pajama sit/read/sleep (2026-11-17 16:38 +07)
## and office sit/read (2026-11-17 17:48 +07, t270u). Pajama has its own sit/read/sleep clips;
## office has its own sit/read clips; office sleep still uses the DEFAULT sleep clip (never idle).
## Work still falls back to the office sit clip (no work art). Kotlin picks the outfit through
## scene.load asa.outfit or asa.command SET_OUTFIT.
extends RefCounted

func _push(tr, type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "o-%d" % randi(), "type": type, "payload": payload}))

func _assert_idle_walk(t, ss: AsaSpriteSet, outfit: String) -> Dictionary:
	var files := {}
	for f in ["E", "S", "W", "N"]:
		var pi := ss.clip(outfit, "idle", f)
		var pw := ss.clip(outfit, "walk", f)
		t.check(not pi.is_empty() and pi["state"] == "idle" and pi["frames"] == 6 and pi["fps"] == 6.0 and pi["loop"] and pi["texture"].get_width() == 6 * 144, "%s idle_%s: 6 frames x 144 @ 6 fps loop" % [outfit, f])
		t.check(not pw.is_empty() and pw["state"] == "walk" and pw["frames"] == 8 and pw["fps"] == 10.0 and pw["loop"] and pw["texture"].get_width() == 8 * 144, "%s walk_%s: 8 frames x 144 @ 10 fps loop" % [outfit, f])
		t.check(pi["texture"] != ss.clip("DEFAULT", "idle", f)["texture"] and pw["texture"] != ss.clip("DEFAULT", "walk", f)["texture"], "%s idle/walk_%s are that outfit's strips, not default" % [outfit, f])
		files[pi["texture"]] = true
		files[pw["texture"]] = true
	t.check(files.size() == 8, "8 distinct %s strips (idle + walk per facing, no mirroring)" % outfit)
	return files

func _assert_own_sit_read(t, ss: AsaSpriteSet, outfit: String) -> void:
	for f in ["E", "S", "W", "N"]:
		var sit := ss.clip(outfit, "sit", f)
		var dsit := ss.clip("DEFAULT", "sit", f)
		t.check(not sit.is_empty() and sit["state"] == "sit" and sit["frames"] == 4 and sit["fps"] == 4.0 and sit["texture"] != dsit["texture"], "%s sit_%s is its own 4f @ 4 fps clip" % [outfit, f])
		var want_bias := 1 if f in ["E", "S"] else -1
		t.check(int(sit.get("sortBias", 0)) == want_bias, "%s sit_%s sortBias %s" % [outfit, f, sit.get("sortBias")])
		var rd := ss.clip(outfit, "read", f)
		var drd := ss.clip("DEFAULT", "read", f)
		t.check(not rd.is_empty() and rd["state"] == "read" and rd["frames"] == 8 and rd["fps"] == 4.0 and rd["texture"] != drd["texture"], "%s read_%s is its own 8f @ 4 fps clip" % [outfit, f])

func _assert_own_poses(t, ss: AsaSpriteSet, outfit: String) -> void:
	_assert_own_sit_read(t, ss, outfit)
	for f in ["E", "S", "W", "N"]:
		var sl := ss.clip(outfit, "sleep", f)
		var dsl := ss.clip("DEFAULT", "sleep", f)
		t.check(not sl.is_empty() and sl["state"] == "sleep" and sl["frames"] == 4 and sl["fps"] == 2.0 and sl["texture"] != dsl["texture"] and int(sl.get("sortBias", 0)) == 1, "%s sleep_%s is its own 4f @ 2 fps clip, sortBias +1" % [outfit, f])

func _assert_pose_fallback(t, ss: AsaSpriteSet, outfit: String) -> void:
	for f in ["E", "S", "W", "N"]:
		var idle := ss.clip(outfit, "idle", f)
		for st in ["sit", "read", "sleep"]:
			var c := ss.clip(outfit, st, f)
			t.check(not c.is_empty() and c["state"] == st and c == ss.clip("DEFAULT", st, f), "%s %s_%s -> default %s clip (not idle)" % [outfit, st, f, st])
			t.check(c["texture"] != idle["texture"], "%s %s_%s is not the %s idle strip" % [outfit, st, f, outfit])

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	t.check(ss.ok, "descriptor loads: %s" % ss.error)
	var pajama := _assert_idle_walk(t, ss, "PAJAMA")
	var office := _assert_idle_walk(t, ss, "OFFICE")
	_assert_own_poses(t, ss, "PAJAMA")
	_assert_own_sit_read(t, ss, "OFFICE")
	# office sleep still falls back to default; office work uses the shipped work_* clips (P1-01, pending user approval to merge).
	for f in ["E", "S", "W", "N"]:
		var sl = ss.clip("OFFICE", "sleep", f)
		t.check(not sl.is_empty() and sl["state"] == "sleep" and sl == ss.clip("DEFAULT", "sleep", f), "office sleep_%s -> default sleep clip" % f)
		var wk = ss.exact_clip("OFFICE", "work", f)
		t.check(not wk.is_empty() and wk["state"] == "work" and int(wk.get("fps", 0)) == 8 and is_equal_approx(float(wk.get("workOffsetTiles", 0)), 0.4), "office work_%s is the shipped 8fps / 0.4-offset clip: %s" % [f, str(wk.get("file", ""))])
	t.check(pajama.keys().size() == 8 and office.keys().size() == 8, "pajama and office each have 8 idle/walk strips")
	for tex in office.keys():
		t.check(not pajama.has(tex), "office idle/walk strips are distinct from pajama")

	# bridge: scene.load asa.outfit, then asa.command SET_OUTFIT
	var main: AsaHomeMain = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	var tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	var asa := ctl.asa
	_push(tr, "host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "appDebug": true})
	t.check(main.is_app_debug() and main.room_hud.btn_outfit.visible, "host.hello appDebug shows the debug outfit button")
	main._fps_t = 0.999
	main._process(0.01)
	t.check(main.room_hud.fps_label.visible and main.room_hud.fps_label.text.begins_with("FPS "), "FPS label appears after the first sample")
	var p := AsaFixtures.home(1, [])
	p["asa"]["outfit"] = "PAJAMA"
	_push(tr, "scene.load", p)
	t.check(asa.outfit == "PAJAMA", "scene.load asa.outfit PAJAMA -> Asa wears pajama (%s)" % asa.outfit)
	t.check(asa.current_clip()["texture"] == ss.clip("PAJAMA", asa.sheet_state(), asa.facing)["texture"] and asa.current_clip()["state"] == "idle", "current clip is the pajama idle")
	_push(tr, "asa.command", {"command": "SET_OUTFIT", "outfit": "OFFICE"})
	t.check(asa.outfit == "OFFICE", "asa.command SET_OUTFIT OFFICE")
	t.check(asa.current_clip()["texture"] == ss.clip("OFFICE", "idle", asa.facing)["texture"], "current clip is the office idle")
	p = AsaFixtures.home(2, [])
	p["asa"]["outfit"] = "office"
	_push(tr, "scene.load", p)
	t.check(asa.outfit == "OFFICE", "resync scene.load re-applies Kotlin's outfit (case-insensitive)")
	# cycle: OFFICE -> DEFAULT -> PAJAMA -> OFFICE (appDebug already set)
	main.debug_cycle_outfit()
	t.check(asa.outfit == "DEFAULT", "debug toggle: OFFICE -> DEFAULT")
	main.debug_cycle_outfit()
	t.check(asa.outfit == "PAJAMA", "debug toggle: DEFAULT -> PAJAMA")
	main.debug_cycle_outfit()
	t.check(asa.outfit == "OFFICE", "debug toggle: PAJAMA -> OFFICE")
	t.check(main.room_hud.btn_outfit.visible, "debug outfit button stays visible after the cycle")
	# posing: pajama uses its own sit/read/sleep; office uses its own sit/read; office sleep falls back
	var home := DemoScene.starter(30)
	home["asa"]["outfit"] = "PAJAMA"
	home["scheduleSlot"] = ""
	_push(tr, "scene.load", home)
	asa.place_at(Vector2i(0, 5), "S")
	asa.speed = 20.0
	asa.interact("p-sofa")
	var waited := 0.0
	while waited < 20.0 and not asa.is_posing():
		ctl.tick(1.0 / 60.0)
		waited += 1.0 / 60.0
	t.check(asa.sheet_state() == "sit" and asa.current_clip()["texture"] == ss.clip("PAJAMA", "sit", asa.facing)["texture"], "pajama sit uses the pajama sit clip")
	asa.interact("p-shelf")
	waited = 0.0
	while waited < 20.0 and asa.sheet_state() != "read":
		ctl.tick(1.0 / 60.0)
		waited += 1.0 / 60.0
	t.check(asa.sheet_state() == "read" and asa.current_clip()["texture"] == ss.clip("PAJAMA", "read", asa.facing)["texture"] and asa.depth_bias() == 1, "pajama read uses the pajama read clip, visible bias +1")
	asa.interact("p-bed")
	waited = 0.0
	while waited < 20.0 and asa.sheet_state() != "sleep":
		ctl.tick(1.0 / 60.0)
		waited += 1.0 / 60.0
	t.check(asa.sheet_state() == "sleep" and asa.current_clip()["texture"] == ss.clip("PAJAMA", "sleep", asa.facing)["texture"], "pajama sleep uses the pajama sleep clip")
	_push(tr, "asa.command", {"command": "SET_OUTFIT", "outfit": "OFFICE"})
	t.check(asa.sheet_state() == "sleep" and asa.current_clip()["texture"] == ss.clip("DEFAULT", "sleep", asa.facing)["texture"], "office sleep still falls back to the default sleep clip")
	asa.place_at(Vector2i(0, 5), "S")
	asa.interact("p-sofa")
	waited = 0.0
	while waited < 20.0 and not (asa.is_posing() and asa.sheet_state() == "sit"):
		ctl.tick(1.0 / 60.0)
		waited += 1.0 / 60.0
	t.check(asa.sheet_state() == "sit" and asa.current_clip()["texture"] == ss.clip("OFFICE", "sit", asa.facing)["texture"], "office sit uses the office sit clip")
	asa.interact("p-shelf")
	waited = 0.0
	while waited < 20.0 and asa.sheet_state() != "read":
		ctl.tick(1.0 / 60.0)
		waited += 1.0 / 60.0
	t.check(asa.sheet_state() == "read" and asa.current_clip()["texture"] == ss.clip("OFFICE", "read", asa.facing)["texture"] and asa.depth_bias() == 1, "office read uses the office read clip, visible bias +1")
	main.queue_free()
	await t.process_frame
