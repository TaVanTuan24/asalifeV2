## vc20 pajama + vc21 office outfits (office approved 2026-11-17 15:22 +07): own idle/walk strips
## per facing; sit/read/sleep have no pajama/office art yet and must use the DEFAULT outfit's clips
## (never the outfit idle). Kotlin picks the outfit through scene.load asa.outfit or asa.command SET_OUTFIT.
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
		for st in ["sit", "read", "sleep"]:
			var c := ss.clip(outfit, st, f)
			t.check(not c.is_empty() and c["state"] == st and c == ss.clip("DEFAULT", st, f), "%s %s_%s -> default %s clip (not idle)" % [outfit, st, f, st])
			t.check(c["texture"] != pi["texture"], "%s %s_%s is not the %s idle strip" % [outfit, st, f, outfit])
	t.check(files.size() == 8, "8 distinct %s strips (idle + walk per facing, no mirroring)" % outfit)
	return files

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	t.check(ss.ok, "descriptor loads: %s" % ss.error)
	var pajama := _assert_idle_walk(t, ss, "PAJAMA")
	var office := _assert_idle_walk(t, ss, "OFFICE")
	t.check(pajama.keys().size() == 8 and office.keys().size() == 8, "pajama and office each have 8 strips")
	for tex in office.keys():
		t.check(not pajama.has(tex), "office strips are distinct from pajama")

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
	t.check(main.is_app_debug() and main.room_hud.btn_outfit.visible and main.room_hud.fps_label.visible, "host.hello appDebug shows the debug outfit button and FPS label")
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
	main.queue_free()
	await t.process_frame
