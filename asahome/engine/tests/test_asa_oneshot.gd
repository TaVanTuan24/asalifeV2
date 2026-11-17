## vc22: wave/react one-shots play only when an exact clip exists; office sleep prefers
## an office strip when present and otherwise keeps the default sleep fallback.
extends RefCounted

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	t.check(ss.ok, "shipped sheets load")
	for f in ["E", "S", "W", "N"]:
		var wv: Dictionary = ss.exact_clip("DEFAULT", "wave", f)
		t.check(not wv.is_empty() and wv["state"] == "wave" and int(wv.get("frames", 0)) == 8 and int(wv.get("fps", 0)) == 8 and wv.get("loop", true) == false and wv.get("anchor", Vector2.ZERO) == Vector2(72, 128),
			"default wave_%s is the shipped 8f @ 8fps one-shot" % f)
		var rc: Dictionary = ss.exact_clip("DEFAULT", "react", f)
		t.check(not rc.is_empty() and rc["state"] == "react" and int(rc.get("frames", 0)) == 6 and int(rc.get("fps", 0)) == 6 and rc.get("loop", true) == false and rc.get("anchor", Vector2.ZERO) == Vector2(72, 128),
			"default react_%s is the shipped 6f @ 6fps one-shot" % f)
		var sl: Dictionary = ss.exact_clip("OFFICE", "sleep", f)
		t.check(not sl.is_empty() and sl["state"] == "sleep" and int(sl.get("frames", 0)) == 4 and int(sl.get("fps", 0)) == 2 and sl.get("loop", false) == true and int(sl.get("sortBias", 0)) == 1,
			"office sleep_%s is the shipped 4f @ 2fps loop, sortBias +1" % f)
		t.check(sl["texture"] != ss.exact_clip("DEFAULT", "sleep", f)["texture"], "office sleep_%s is not the default sleep strip" % f)

	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	var tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	tr.push(JSON.stringify({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "appDebug": true}}))
	var p: Dictionary = DemoScene.starter(3)
	p["scheduleSlot"] = ""
	tr.push(JSON.stringify({"v": 1, "id": "h2", "type": "scene.load", "payload": p}))
	await t.process_frame
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	var asa: AsaCharacter = ctl.asa
	asa.place_at(Vector2i(2, 2), "S")
	await t.process_frame
	t.check(asa.play_oneshot("wave") and asa.sheet_state() == "wave" and asa.current_clip()["state"] == "wave" and int(asa.current_clip().get("frames", 0)) == 8,
		"play_oneshot uses the shipped default wave clip")
	asa.tick(1.5)
	t.check(asa.sheet_state() == "idle" and asa._oneshot == "", "wave returns to idle after the last frame plus hold")
	t.check(asa.play_oneshot("react") and asa.sheet_state() == "react" and asa.current_clip()["state"] == "react" and int(asa.current_clip().get("frames", 0)) == 6,
		"play_oneshot uses the shipped default react clip")
	# 6 frames @ 6fps + 0.45s hold
	asa.tick(1.5)
	t.check(asa.sheet_state() == "idle" and asa._oneshot == "", "react returns to idle after the last frame plus hold")

	t.check(ss.clip("OFFICE", "sleep", "S") == ss.exact_clip("OFFICE", "sleep", "S") and ss.clip("OFFICE", "sleep", "S") != ss.clip("DEFAULT", "sleep", "S"),
		"office sleep clip lookup prefers the office strip over default sleep")
	main.queue_free()
	await t.process_frame
