## vc22: wave/react one-shots play only when an exact clip exists; office sleep prefers
## an office strip when present and otherwise keeps the default sleep fallback.
extends RefCounted

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	t.check(ss.ok, "shipped sheets load")
	for f in ["E", "S", "W", "N"]:
		t.check(ss.exact_clip("DEFAULT", "wave", f).is_empty() and ss.exact_clip("DEFAULT", "react", f).is_empty(),
			"wave/react_%s are not shipped yet" % f)
		t.check(not ss.has_clip("OFFICE", "sleep", f), "office sleep_%s is not shipped yet" % f)
		var sl: Dictionary = ss.clip("OFFICE", "sleep", f)
		t.check(not sl.is_empty() and sl["state"] == "sleep" and sl == ss.clip("DEFAULT", "sleep", f),
			"office sleep_%s still falls back to default sleep" % f)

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
	t.check(not asa.play_oneshot("wave") and not asa.play_oneshot("react") and asa.sheet_state() == "idle",
		"missing wave/react clips leave Asa on idle (speech-only fallback)")

	# Inject a tiny one-shot so the player is ready the moment Asset ships a strip.
	var live: AsaSpriteSet = asa.sprites
	var idle: Dictionary = live.exact_clip("DEFAULT", "idle", "S")
	t.check(not idle.is_empty(), "default idle_S exists to clone as a fake wave")
	var fake := idle.duplicate()
	fake["state"] = "wave"
	fake["loop"] = false
	fake["frames"] = 1
	fake["fps"] = 8.0
	live.outfits["default"]["wave_S"] = fake
	t.check(asa.play_oneshot("wave") and asa.sheet_state() == "wave" and asa.current_clip()["state"] == "wave",
		"when a wave clip exists, play_oneshot uses it")
	asa._anim_t = 2.0
	asa.tick(0.0)
	t.check(asa.sheet_state() == "idle" and asa._oneshot == "", "the one-shot returns to idle after the last frame plus hold")

	# Office sleep uses an injected office strip when present (exact clip wins).
	var sleep := ss.exact_clip("DEFAULT", "sleep", "S").duplicate()
	sleep["state"] = "sleep"
	ss.outfits["office"]["sleep_S"] = sleep
	t.check(ss.exact_clip("OFFICE", "sleep", "S") == sleep and ss.clip("OFFICE", "sleep", "S") == sleep,
		"once office sleep ships, clip lookup prefers it over default sleep")
	main.queue_free()
	await t.process_frame
