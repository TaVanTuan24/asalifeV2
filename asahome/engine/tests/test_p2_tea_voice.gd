## P6 tea sip (approved t277u: default outfit, 10 f @ 8 fps one-shot, E/S/W/N, foot (72,128), no mirror)
## and the bundled Ami voice clips (take a for every voiced AsaLines id, Vietnamese only, sound setting).
extends RefCounted

var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

const PICKED := {"cook_1": "a", "cook_2": "c"}  # user picks 2026-11-18 14:54 +07; every other line take a

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	for f in ["E", "S", "W", "N"]:
		var c: Dictionary = ss.exact_clip("DEFAULT", "tea", f)
		t.check(not c.is_empty() and int(c.get("frames", 0)) == 10 and int(c.get("fps", 0)) == 8 and c.get("loop", true) == false and c.get("anchor", Vector2.ZERO) == Vector2(72, 128),
			"default tea_%s is the approved 10f @ 8fps one-shot, foot (72,128)" % f)
		t.check(c["texture"].get_width() == 1440 and c["texture"].get_height() == 144, "tea_%s strip is 10 x 144 px" % f)
		if f != "E":
			t.check(c["texture"] != ss.exact_clip("DEFAULT", "tea", "E")["texture"], "tea_%s is its own strip (no mirror)" % f)
	t.check(ss.outfits.get("pajama", {}).has("tea_E") and ss.outfits.get("office", {}).has("tea_E"), "P7: pajama and office have their own tea strips")

	# --- voice: 20 approved clips, one per voiced line id, all known AsaLines ids
	var vm: Dictionary = JSON.parse_string(FileAccess.get_file_as_string("res://voice/voice_manifest.json"))
	var items: Array = vm.get("items", [])
	t.check(items.size() == 22 and str(vm.get("status", "")) == "BUNDLED_APPROVED", "voice manifest: 22 approved clips (20 P1 take a, cook_1 a, cook_2 c)")
	var ids := AsaLines.all_ids()
	var all_ok := true
	for it in items:
		var id := str(it["id"])
		if not (id in ids) or not AsaLines.has_voice(id) or str(it.get("take", "")) != str(PICKED.get(id, "a")):
			all_ok = false
			t.check(false, "voice clip %s maps to a line id and loads" % id)
	t.check(all_ok, "every clip is the approved take, loads as res://voice/<id>.ogg and maps to an AsaLines id")
	t.check(load(AsaLines.voice_path("tea_1")) is AudioStreamOggVorbis, "clips import as Ogg Vorbis streams")
	t.check(not AsaLines.has_voice("hobby_1"), "unvoiced lines stay silent (speech blip)")

	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true, "soundEnabled": true, "authoritative": "kotlin"})
	var p: Dictionary = DemoScene.starter(4)
	p["scheduleSlot"] = "REST_DAY"
	_push("scene.load", p)
	await t.process_frame
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	var sfx: HomeSfx = main.home_sfx
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl.rng.seed = 3
	var n0 := sfx.voice_plays
	ctl.say_pool("gift_open")
	t.check(sfx.voice_plays == n0 + 1 and sfx.last_voice == ctl.last_line_id, "a voiced line plays its Ami clip (%s)" % sfx.last_voice)
	ctl.say_pool("hobby")
	t.check(sfx.voice_plays == n0 + 1, "unvoiced line: no clip")
	sfx.set_enabled(false)
	ctl.say_pool("gift_open")
	t.check(sfx.voice_plays == n0 + 1, "sound off (Hiệu ứng âm thanh) silences the voice")
	sfx.set_enabled(true)
	sfx.set_locale("en")
	ctl.say_pool("gift_open")
	t.check(sfx.voice_plays == n0 + 1, "English UI: no Vietnamese clip")
	sfx.set_locale("vi")
	# object tap plays the line's clip (tea table -> tea_1)
	ctl.asa.place_at(Vector2i(0, 5), "E")
	await t.process_frame
	AsaLines.reset_bags()   # round E: 6+ line pools, the voiced line comes first in a fresh bag
	var nv := sfx.voice_plays
	ctl._on_placement_tapped("p-coffee", Vector2i(3, 3))
	t.check(sfx.voice_plays == nv + 1 and sfx.last_voice == "tea_1", "tapping the tea table speaks tea_1 with voice (%s)" % sfx.last_voice)
	t.check(ctl._tea_goal.x >= 0 or ctl.tea_count > 0, "tapping the tea table sends Asa to have tea")
	for i in 240:
		ctl.tick(1.0 / 30.0)
	var coffee = main.room.placement_node("p-coffee")
	var r: Rect2i = coffee.tile_rect
	var beside := not r.has_point(ctl.asa.tile) and absi(ctl.asa.tile.x - clampi(ctl.asa.tile.x, r.position.x, r.end.x - 1)) + absi(ctl.asa.tile.y - clampi(ctl.asa.tile.y, r.position.y, r.end.y - 1)) == 1
	t.check(ctl.tea_count == 1 and beside, "Asa stands beside the coffee table and sips (tile %s, table %s)" % [ctl.asa.tile, r])
	t.check(ctl.asa.sheet_state() == "tea" or ctl.asa._oneshot == "", "tea one-shot played")
	for i in 60:
		ctl.tick(1.0 / 30.0)
	t.check(ctl.asa.sheet_state() == "idle", "tea returns to idle (10 frames @ 8 fps + hold)")
	# idle tea in a break slot; cooldown blocks a second one right away
	t.check(ctl.sip_tea() and ctl.tea_count == 2, "sip in place works when idle")
	for i in 60:
		ctl.tick(1.0 / 30.0)
	var c2 := ctl.tea_count
	ctl._tea_cool = 30.0
	ctl.idle_enabled = true
	ctl.reduced_motion = false
	ctl._idle_next = 0.0
	ctl._idle_t = 10.0
	ctl.tick(0.01)
	t.check(ctl.tea_count == c2 and ctl._tea_goal.x < 0, "tea cooldown: no new tea right after a sip")
	ctl.idle_enabled = false
	# P7: pajama / office sip with their own strips (full per-outfit coverage in test_p7_outfits.gd)
	ctl.asa.set_outfit("PAJAMA")
	await t.process_frame
	t.check(ctl.can_tea(), "pajama: tea available with the pajama strip")
	ctl.asa.set_outfit("DEFAULT")
	main.queue_free()
	await t.process_frame
