## vc19 sit integration: real sit clips (approved t264), depth tie-break from the clip's sortBias
## (E/S +1 after the seat, W/N -1 before it, defaults when the sheet has none), seat height and
## narrow-seat nudge from the manifest (seatHeightPx, seatNudgePx), placeholder lift only without art.
extends RefCounted

const DT := 1.0 / 60.0

var main: AsaHomeMain
var tr
var ctl: AsaController
var asa: AsaCharacter

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "s-%d" % randi(), "type": type, "payload": payload}))

func _run_until(cond: Callable, max_s := 30.0) -> bool:
	var t := 0.0
	while t < max_s:
		if cond.call():
			return true
		ctl.tick(DT)
		t += DT
	return bool(cond.call())

func _z_before(a: Node2D, b: Node2D) -> bool:
	main.room.resort_now()
	return a.z_index < b.z_index

func _sit(pid: String) -> bool:
	asa.place_at(Vector2i(3, 5), "S")
	asa.interact(pid)
	return _run_until(func(): return asa.mode == AsaCharacter.Mode.POSE)

func run(t) -> void:
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	asa = ctl.asa
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false})
	var p := AsaFixtures.home(1, [
		AsaFixtures.pl("p-arm", "armchair_peach", 3, 1, 2),
		AsaFixtures.pl("p-bench", "bench_cushion_butter", 5, 4, 3),
		AsaFixtures.pl("p-chair", "chair_desk_lavender", 2, 6, 1),
	])
	p["catalog"].append(AsaFixtures.def("bench_cushion_butter", 1, 1, "SIT", [{"dx": 1, "dy": 0, "facing": "W"}]))
	p["catalog"].append(AsaFixtures.def("chair_desk_lavender", 1, 1, "SIT", [{"dx": 1, "dy": 0, "facing": "W"}]))
	_push("scene.load", p)
	var room = main.room
	t.check(asa.sprites != null and asa.sprites.ok, "Asa art loaded")
	var c := asa.sprites.clip("default", "sit", "E")
	t.check(not c.is_empty() and c["state"] == "sit" and c["frames"] == 4 and c["fps"] == 4.0 and c["anchor"] == Vector2(72, 128), "sit_E: 4 frames @ 4 fps, foot (72,128)")
	t.check(not AsaCharacter.PLACEHOLDER_LIFT.has("SIT"), "PLACEHOLDER_LIFT no longer has SIT (seat height drives the placeholder)")

	# sofa_pink rot0 -> faces E, sortBias +1, seatHeightPx 33
	t.check(_sit("p-sofa") and asa.facing == "E" and asa.sheet_state() == "sit", "sofa: sits facing E")
	t.check(asa.current_clip()["state"] == "sit" and asa.current_clip()["sortBias"] == 1, "sofa: real sit_E clip with sortBias +1")
	t.check(asa.depth_bias() == 1 and room._entity_info[asa]["bias"] == 1 and _z_before(room.placement_node("p-sofa"), asa), "E: bias +1, drawn after the sofa")
	t.check(asa.seat_height() == 33.0 and asa.sit_offset() == Vector2(0, -3), "sofa_pink seatHeightPx 33 -> sprite up 3 px %s" % str(asa.sit_offset()))

	# armchair_peach rot2 -> faces W, sortBias -1
	t.check(_sit("p-arm") and asa.facing == "W", "armchair rot2: sits facing W")
	t.check(asa.depth_bias() == -1 and room._entity_info[asa]["bias"] == -1 and _z_before(asa, room.placement_node("p-arm")), "W: bias -1, drawn before the armchair (backrest covers her)")
	t.check(asa.sit_offset() == Vector2(0, -8), "armchair_peach seatHeightPx 38 -> up 8 px")

	# bench rot3 -> faces N, -1, narrow-seat nudge for rotation 3
	t.check(_sit("p-bench") and asa.facing == "N", "bench rot3: sits facing N")
	t.check(asa.depth_bias() == -1 and _z_before(asa, room.placement_node("p-bench")), "N: bias -1, drawn before the bench")
	t.check(asa.sit_offset() == Vector2(-12, 4), "bench seatHeightPx 26 + seatNudgePx[3] (-12,0) -> %s" % str(asa.sit_offset()))

	# desk chair rot1 -> faces S, +1
	t.check(_sit("p-chair") and asa.facing == "S", "desk chair rot1: sits facing S")
	t.check(asa.depth_bias() == 1 and _z_before(room.placement_node("p-chair"), asa), "S: bias +1, drawn after the chair")
	t.check(asa.sit_offset() == Vector2(0, -2), "chair_desk_lavender seatHeightPx 32 -> up 2 px")

	# sheet without sortBias -> defaults by facing; no art at all -> same defaults
	var real := asa.sprites
	var bare := AsaSpriteSet.new()
	bare.apply({"spec": AsaSpriteSet.SPEC, "outfits": {"default": {
		"sit_S": {"file": "asa_default_sit_S_4f_144.webp", "frames": 4},
		"sit_N": {"file": "asa_default_sit_N_4f_144_v2.webp", "frames": 4}}}}, "res://assets/asa")
	asa.sprites = bare
	t.check(asa.current_clip().get("state") == "sit" and not asa.current_clip().has("sortBias"), "bare sheet: sit clip without sortBias")
	t.check(asa.depth_bias() == 1, "no sortBias, facing S -> default +1")
	t.check(_sit("p-bench") and asa.depth_bias() == -1, "no sortBias, facing N -> default -1")
	asa.sprites = null
	t.check(asa.current_clip().is_empty() and asa.depth_bias() == -1 and asa.sit_offset() == Vector2(-12, 4), "placeholder (no art): same defaults, same seat offset")
	asa.sprites = real

	# leaving the pose: bias back to 0, no offset
	asa.place_at(Vector2i(3, 5), "S")
	t.check(asa.depth_bias() == 0 and asa.sit_offset() == Vector2.ZERO, "standing again: bias 0, no seat offset")
	main.queue_free()
