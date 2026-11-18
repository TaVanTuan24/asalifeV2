## vc22: wave/react one-shots play only when an exact clip exists (outfit first, then default);
## every outfit (default, pajama, office) ships its own wave 8f and react 6f (approved t274u).
## Office sleep prefers the office strip and otherwise keeps the default sleep fallback.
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
		for of in ["PAJAMA", "OFFICE"]:
			for spec in [["wave", 8, 8], ["react", 6, 6]]:
				var oc: Dictionary = ss.exact_clip(of, spec[0], f)
				var dc: Dictionary = ss.exact_clip("DEFAULT", spec[0], f)
				t.check(ss.has_clip(of, spec[0], f) and not oc.is_empty() and oc["state"] == spec[0] and int(oc.get("frames", 0)) == spec[1] and int(oc.get("fps", 0)) == spec[2] and oc.get("loop", true) == false and oc.get("anchor", Vector2.ZERO) == Vector2(72, 128),
					"%s %s_%s is its own shipped %df @ %dfps one-shot" % [of.to_lower(), spec[0], f, spec[1], spec[2]])
				t.check(oc["texture"] != dc["texture"] and oc["texture"].get_width() == spec[1] * 144 and oc["texture"].get_height() == 144,
					"%s %s_%s is a distinct %d x 144 strip, not the default one" % [of.to_lower(), spec[0], f, spec[1]])
				t.check(ss.clip(of, spec[0], f) == oc, "%s %s_%s clip() lookup returns the outfit strip" % [of.to_lower(), spec[0], f])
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

	# Per-outfit one-shots: wave/react follow the active outfit; facings are not mirrored.
	for of in ["PAJAMA", "OFFICE"]:
		asa.set_outfit(of)
		for f in ["E", "S", "W", "N"]:
			asa.place_at(Vector2i(2, 2), f)
			for st in ["wave", "react"]:
				t.check(asa.play_oneshot(st) and asa.current_clip() == ss.exact_clip(of, st, f) and asa.current_clip()["texture"] != ss.exact_clip("DEFAULT", st, f)["texture"],
					"%s %s_%s plays the outfit strip" % [of.to_lower(), st, f])
				asa.tick(2.0)
				t.check(asa.sheet_state() == "idle" and asa._oneshot == "", "%s %s_%s returns to idle" % [of.to_lower(), st, f])
	# Fallback: an outfit without its own wave uses the default outfit's clip.
	var live: AsaSpriteSet = asa.sprites
	var saved: Dictionary = live.outfits["pajama"]["wave_S"]
	live.outfits["pajama"].erase("wave_S")
	asa.set_outfit("PAJAMA")
	asa.place_at(Vector2i(2, 2), "S")
	t.check(asa.play_oneshot("wave") and asa.current_clip() == live.exact_clip("DEFAULT", "wave", "S"), "missing pajama wave_S falls back to the default wave_S clip")
	asa.tick(2.0)
	live.outfits["pajama"]["wave_S"] = saved
	asa.set_outfit("DEFAULT")

	t.check(ss.clip("OFFICE", "sleep", "S") == ss.exact_clip("OFFICE", "sleep", "S") and ss.clip("OFFICE", "sleep", "S") != ss.clip("DEFAULT", "sleep", "S"),
		"office sleep clip lookup prefers the office strip over default sleep")
	main.queue_free()
	await t.process_frame
