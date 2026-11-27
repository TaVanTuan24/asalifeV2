## Round L (game 7.6 / UX 7.3): Kotlin-credited project slots + the away line, invisible play guests,
## the tea card, close-up eases, light fades, the album grid and the round's P2 / P3 items.
extends RefCounted

var r10 = load("res://tests/test_r10.gd").new()
var r11 = load("res://tests/test_r11.gd").new()
var tr

func _boot(t):
	var main = await r10._boot(t)
	tr = r10.tr
	return main

func run(t) -> void:
	var main = await _boot(t)
	await _away_line(t, main)
	await _play_visible(t, main)
	for i in 3:
		await t.process_frame

func _life_with(main, extra: Dictionary) -> void:
	r10._life_with(main, extra)

# ---------------------------------------------------------------- game P1 1: the away line
func _away_line(t, main) -> void:
	var rj = main.room_round_j
	var ctl = main.asa_controller()
	var p: Dictionary = r11._proj(2, [10, 15])
	p["awaySlots"] = 2
	p["awayLine"] = "Lúc bạn vắng, Asa đã đan thêm 2 đoạn khăn len."
	p["awayLineEn"] = "While you were away Asa knitted 2 more rows of the scarf."
	_life_with(main, {"project": p})
	for i in 3:
		await t.process_frame
	t.check(ctl.speech.is_showing() and ctl.speech.label.text.begins_with("Lúc bạn vắng"), "L1: Asa says Kotlin's away line on open (%s)" % ctl.speech.label.text)
	t.check(rj.away_shown.ends_with("|2"), "L1: ... once for this date + count")
	ctl.speech.clear()
	_life_with(main, {"project": p})
	for i in 3:
		await t.process_frame
	t.check(not ctl.speech.is_showing(), "L1: the same away line is not said again on the next sync")
	p["awaySlots"] = 0
	p.erase("awayLine")
	_life_with(main, {"project": p})

# ---------------------------------------------------------------- UX P1-1: never an invisible play guest
func _guest_seen(g) -> bool:
	g.queue_redraw()
	return g.sprite_visible()

func _play_visible(t, main) -> void:
	var rf = main.room_round_f
	var g = main.room_guests
	g.set_process(false)   # no stay rules (weather / hour) walking the guest out mid-check
	for k in ["puppy", "bird", "cat", "rabbit", "hamster", "squirrel"]:
		r10._stay(main, k)
		rf._stay_key = "r12|" + k
		rf._play_stay = ""
		rf._guest_done.erase("play")
		await t.process_frame
		await t.process_frame
		# the strip is not in (released / never landed), like a lazy load still in flight or deferred by the cap
		if g.gs != null:
			g.gs.release(k)
		g.queue_redraw()
		await t.process_frame
		t.check(g.last_draw == "code" and g.sprite_visible(), "UX P1-1 %s: with no strip loaded the guest is code-drawn, not invisible (%s)" % [k, g.last_draw])
		if not rf.play_with_guest():
			t.check(false, "UX P1-1 %s: play starts" % k)
			continue
		var seen_all := true
		for i in 40:
			rf._tick_play_hold(0.05)
			if rf.play_up() and not rf.play.hold:
				rf.play.tick(0.05)
			await t.process_frame
			if rf.play_up() and rf.play.is_visible_in_tree() and not _guest_seen(g):
				seen_all = false
		t.check(seen_all, "UX P1-1 %s: the guest is visible (alpha > 0, a texture or its code body) every frame its gauge shows" % k)
		if g.gs != null and g.gs.known(k):
			t.check(g.gs.loaded_kind(k) and g.last_draw == "sheet", "UX P1-1 %s: its strip is in before the play runs (sync load after the wait)" % k)
		if rf.play_up() and is_instance_valid(rf.play):
			rf.play._finish()
		main.home_life.result.emit({"accepted": true, "kind": "guest_play", "line": ""})
		await t.process_frame
	# a faded guest counts as invisible (the check itself must catch it)
	g.modulate.a = 0.0
	t.check(not g.sprite_visible(), "UX P1-1: the check fails for a guest at alpha 0")
	g.modulate.a = 1.0
	g.set_process(true)
	g.leave()
	for i in 200:
		g.step(0.05)
