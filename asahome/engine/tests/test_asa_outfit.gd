## vc20 pajama outfit (approved 2026-11-17 13:57 +07): own idle/walk strips per facing; sit/read/sleep
## have no pajama art yet and must use the DEFAULT outfit's sit/read/sleep clips (never the pajama idle);
## Kotlin picks the outfit through scene.load asa.outfit or asa.command SET_OUTFIT.
extends RefCounted

func _push(tr, type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "o-%d" % randi(), "type": type, "payload": payload}))

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	t.check(ss.ok, "descriptor loads: %s" % ss.error)
	var files := {}
	for f in ["E", "S", "W", "N"]:
		var pi := ss.clip("PAJAMA", "idle", f)
		var pw := ss.clip("PAJAMA", "walk", f)
		t.check(not pi.is_empty() and pi["state"] == "idle" and pi["frames"] == 6 and pi["fps"] == 6.0 and pi["loop"] and pi["texture"].get_width() == 6 * 144, "pajama idle_%s: 6 frames x 144 @ 6 fps loop" % f)
		t.check(not pw.is_empty() and pw["state"] == "walk" and pw["frames"] == 8 and pw["fps"] == 10.0 and pw["loop"] and pw["texture"].get_width() == 8 * 144, "pajama walk_%s: 8 frames x 144 @ 10 fps loop" % f)
		t.check(pi["texture"] != ss.clip("DEFAULT", "idle", f)["texture"] and pw["texture"] != ss.clip("DEFAULT", "walk", f)["texture"], "pajama idle/walk_%s are pajama strips, not default" % f)
		files[pi["texture"]] = true
		files[pw["texture"]] = true
		for st in ["sit", "read", "sleep"]:
			var c := ss.clip("PAJAMA", st, f)
			t.check(not c.is_empty() and c["state"] == st and c == ss.clip("DEFAULT", st, f), "pajama %s_%s -> default %s clip (not idle)" % [st, f, st])
			t.check(c["texture"] != pi["texture"], "pajama %s_%s is not the pajama idle strip" % [st, f])
	t.check(files.size() == 8, "8 distinct pajama strips (idle + walk per facing, no mirroring)")
	t.check(ss.clip("OFFICE", "walk", "S") == ss.clip("DEFAULT", "walk", "S"), "outfit without art (OFFICE) falls back to default")

	# bridge: scene.load asa.outfit, then asa.command SET_OUTFIT
	var main: AsaHomeMain = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	var tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	var asa := ctl.asa
	_push(tr, "host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false})
	var p := AsaFixtures.home(1, [])
	p["asa"]["outfit"] = "PAJAMA"
	_push(tr, "scene.load", p)
	t.check(asa.outfit == "PAJAMA", "scene.load asa.outfit PAJAMA -> Asa wears pajama (%s)" % asa.outfit)
	t.check(asa.current_clip()["texture"] == ss.clip("PAJAMA", asa.sheet_state(), asa.facing)["texture"] and asa.current_clip()["state"] == "idle", "current clip is the pajama idle")
	_push(tr, "asa.command", {"command": "SET_OUTFIT", "outfit": "DEFAULT"})
	t.check(asa.outfit == "DEFAULT", "asa.command SET_OUTFIT DEFAULT")
	p = AsaFixtures.home(2, [])
	p["asa"]["outfit"] = "pajama"
	_push(tr, "scene.load", p)
	t.check(asa.outfit == "PAJAMA", "resync scene.load re-applies Kotlin's outfit (case-insensitive)")
	if OS.is_debug_build():
		main.debug_cycle_outfit()
		t.check(asa.outfit == "DEFAULT", "debug toggle: PAJAMA -> DEFAULT")
		main.debug_cycle_outfit()
		t.check(asa.outfit == "PAJAMA", "debug toggle: DEFAULT -> PAJAMA")
		t.check(main.room_hud.btn_outfit.visible, "debug outfit button visible in debug builds")
	main.queue_free()
	await t.process_frame
