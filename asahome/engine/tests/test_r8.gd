## Round H: TECH (life resync timeout, seasonal imports), GAME (skills, Christmas tap chain,
## treats / sit / guest plays), ART (ornament layers) and UX (real pairwise overlap at three scales).
extends RefCounted

var r7 = load("res://tests/test_r7.gd").new()
var tr

func _boot(t):
	var main = await r7._boot(t)
	tr = r7.tr
	return main

func run(t) -> void:
	var main = await _boot(t)
	await _life_timeout(t, main)
	main.queue_free()
	await t.process_frame

# ---------------------------------------------------------------- T1 life-only resync timeout
func _life_timeout(t, main) -> void:
	var hl = main.home_life
	var n := func(): return tr.received.filter(func(m): return "life_rev" in m).size()
	hl.apply_full(r7.r6._life(HomeClock.date_string()), 40)
	var c0: int = n.call()
	hl.on_update({"rev": 43, "base": 42, "delta": {"streak": 1}, "removed": [], "result": {}})
	t.check(n.call() == c0 + 1 and hl.life_resync_inflight, "T1: a gap sends one life-only resync")
	hl.tick_life_resync(2.0)
	t.check(n.call() == c0 + 1, "T1: no second ask before 3 s")
	hl.tick_life_resync(1.1)
	t.check(n.call() == c0 + 2 and hl.life_resync_retries == 1, "T1: no answer in 3 s -> asked again")
	hl.tick_life_resync(3.5)
	t.check(n.call() == c0 + 2, "T1: the wait doubles (6 s)")
	hl.tick_life_resync(2.6)
	t.check(n.call() == c0 + 3, "T1: then asks again")
	# the host has no life: engine.error life_unavailable restarts the timer, no busy loop
	r7._push("engine.error", {"code": "life_unavailable", "detail": "x"})
	await t.process_frame
	t.check(hl.life_resync_errors == 1 and hl.life_resync_inflight, "T1: engine.error life_unavailable is handled")
	hl.tick_life_resync(1.0)
	t.check(n.call() == c0 + 3, "T1: no instant retry after the error")
	# host.reconnected: main asks for a full resync and the life timer restarts on it
	var full0: int = tr.received.filter(func(m): return "reconnected" in m).size()
	r7._push("host.reconnected", {"dropped": 0})
	await t.process_frame
	t.check(tr.received.filter(func(m): return "reconnected" in m).size() == full0 + 1 and hl.life_resync_inflight, "T1: host.reconnected asks the new host")
	hl.tick_life_resync(3.1)
	t.check(n.call() == c0 + 4, "T1: a lost reconnect answer is retried life-only after 3 s")
	r7._push("scene.life", {"life": r7.r6._life(HomeClock.date_string(), {"streak": 4}), "lifeRev": 50})
	await t.process_frame
	t.check(not hl.life_resync_inflight and not hl.life_behind and hl.life_rev == 50, "T1: scene.life heals and stops the timer")
	hl.tick_life_resync(30.0)
	t.check(n.call() == c0 + 4, "T1: nothing more is asked once healed")
