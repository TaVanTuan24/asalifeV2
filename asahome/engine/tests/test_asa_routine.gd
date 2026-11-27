## Schedule-driven Asa: sleep at night, read/sit in the evening, get up at wake,
## tap furniture still works, tap Asa shows a Vietnamese bubble. Reduced motion teleports.
extends RefCounted

const DT := 1.0 / 60.0

var main: AsaHomeMain
var tr
var ctl: AsaController
var asa: AsaCharacter

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "r-%d" % randi(), "type": type, "payload": payload}))

func _run_until(cond: Callable, max_s := 40.0) -> bool:
	var t := 0.0
	while t < max_s:
		if cond.call():
			return true
		ctl.tick(DT)
		t += DT
	return bool(cond.call())

func run(t) -> void:
	t.tour_done()   # round M tech P1: no shared cfg; this suite runs as a returning player
	main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	ctl = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	asa = ctl.asa
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "scheduleSlot": "WORK", "clockHour": 10, "lighting": "DAY"})
	_push("scene.load", AsaFixtures.home(1))
	await t.process_frame
	t.check(ctl.schedule_slot == "WORK", "schedule from hello: %s" % ctl.schedule_slot)
	t.check(asa.mode == AsaCharacter.Mode.IDLE, "work block with no desk chair stays idle")
	t.check(main.room_ambient.lighting == "DAY", "day lighting from clock")

	# Night: walk to the bed and sleep
	_push("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "NIGHT", "clockHour": 23, "lighting": "NIGHT"})
	t.check(_run_until(func(): return asa.sheet_state() == "sleep"), "night: Asa goes to bed")
	t.check(asa.interaction_placement() == "p-bed", "sleeps on the bed")
	t.check(main.room_ambient.sleeping, "night sleep deepens the tint")
	t.check(RoomComfort.status_of(asa.sheet_state(), ctl.schedule_slot, false) == "Asa đang ngủ", "night status matches the sleep clip")

	# Wake: get up
	_push("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "WAKE", "clockHour": 6, "lighting": "DAWN"})
	t.check(_run_until(func(): return asa.sheet_state() != "sleep"), "wake: Asa gets out of bed")
	t.check(asa.mode == AsaCharacter.Mode.IDLE, "wake leaves her idle")
	t.check(main.room_ambient.lighting == "DAWN", "dawn lighting: %s" % main.room_ambient.lighting)

	# Evening: prefer the bookshelf
	_push("asa.command", {"command": "SET_AMBIENT", "scheduleSlot": "EVENING", "clockHour": 20, "lighting": "NIGHT"})
	t.check(_run_until(func(): return asa.sheet_state() == "read"), "evening: Asa reads at the shelf")
	t.check(asa.interaction_placement() == "p-shelf", "reads at the bookshelf")

	# Tap furniture still wins (user override): sit on the sofa
	ctl._user_override_t = ctl.USER_OVERRIDE
	t.check(asa.interact("p-sofa") and _run_until(func(): return asa.sheet_state() == "sit"), "tap sofa: sits")
	t.check(asa.interaction_placement() == "p-sofa", "sits on the sofa")
	# After a user sit, routine must not immediately drag her back to the shelf
	ctl._try_routine(true)
	t.check(asa.sheet_state() == "sit" and asa.interaction_placement() == "p-sofa", "user override keeps the sofa sit")

	# Tap Asa -> Vietnamese bubble (hit the sprite centre)
	var vp: Vector2 = asa.get_global_transform_with_canvas().origin
	t.check(asa.hits(vp), "sprite centre hits Asa")
	ctl._on_asa_tapped()
	t.check(ctl.speech != null and ctl.speech.is_showing(), "speech bubble appears")
	t.check(ctl.speech.label.text != "", "bubble has copy: %s" % ctl.speech.label.text)
	t.check(ctl.speech.label.text.findn("a") >= 0 or ctl.speech.label.text.length() > 2, "non-empty Vietnamese line")

	# The wire name SLEEP (and a leftover read pose) must still send her to bed.
	asa.stop()
	asa.place_at(Vector2i(3, 2), "S")
	ctl._user_override_t = 0.0
	ctl.set_schedule("SLEEP", 22)
	t.check(_run_until(func(): return asa.sheet_state() == "sleep"), "SLEEP slot: Asa leaves the desk and goes to bed")
	t.check(asa.interaction_placement() == "p-bed", "SLEEP slot uses the bed")
	t.check(RoomComfort.status_of("walk", "SLEEP", false) != "Asa đang ngủ", "status mid-walk does not say she is already asleep")

	# Reduced motion: teleport to bed
	asa.set_reduced_motion(true)
	ctl.reduced_motion = true
	ctl._user_override_t = 0.0
	asa.place_at(Vector2i(3, 2), "S")
	ctl.set_schedule("NIGHT", 23)
	ctl.tick(DT)
	t.check(asa.sheet_state() == "sleep" or asa.mode != AsaCharacter.Mode.WALK, "reduced motion does not leave her mid-walk: %s %s" % [asa.mode, asa.sheet_state()])
	t.check(_run_until(func(): return asa.sheet_state() == "sleep"), "reduced motion still reaches the bed")

	# No schedule: routine does nothing (existing wander-only behaviour)
	asa.stop()
	ctl.schedule_slot = ""
	asa.place_at(Vector2i(3, 2), "S")
	ctl._try_routine(true)
	t.check(asa.mode == AsaCharacter.Mode.IDLE, "empty schedule does not start a pose")

	main.queue_free()
	await t.process_frame
