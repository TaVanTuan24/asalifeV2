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
	await _xmas_tree(t, main)
	await _ledger(t, main)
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

# ---------------------------------------------------------------- G2 + ART: ornaments hung by a tap
func _xmas_tree(t, main) -> void:
	var art := RoomXmasArt.get_art()
	t.check(art.ornament_layers.size() == 7, "ART: 7 ornament layers load")
	var same := true
	for o in art.ornament_layers:
		if o.get_size() != RoomXmasArt.TREE_SIZE:
			same = false
	t.check(same, "ART: every layer is the 80x162 tree canvas (anchor [40,95])")
	# stacked 01..07 on bare == decorated, pixel for pixel
	var base := art.tree_bare.get_image()
	if base.is_compressed():
		base.decompress()
	base.convert(Image.FORMAT_RGBA8)
	for o in art.ornament_layers:
		var li: Image = o.get_image()
		if li.is_compressed():
			li.decompress()
		li.convert(Image.FORMAT_RGBA8)
		base.blend_rect(li, Rect2i(Vector2i.ZERO, li.get_size()), Vector2i.ZERO)
	var dec := art.tree_decorated.get_image()
	if dec.is_compressed():
		dec.decompress()
	dec.convert(Image.FORMAT_RGBA8)
	var diff := 0
	for y in dec.get_height():
		for x in dec.get_width():
			var a: Color = base.get_pixel(x, y)
			var b: Color = dec.get_pixel(x, y)
			if absf(a.r - b.r) + absf(a.g - b.g) + absf(a.b - b.b) + absf(a.a - b.a) > 4.0 / 255.0:
				diff += 1
	t.check(diff == 0, "ART: bare + 01..07 == decorated (%d px differ)" % diff)
	var df: RoomDecorF = main.room_decor_f
	main.room_garland.set_effects(["fairy_pink"])
	var life := {"event": {"decor": "xmas"}, "keepsakes": [], "xmas": {"ornaments": 2, "total": 7, "active": true, "starReady": false,
		"starFlag": "xmas_star_2026", "starPlaced": false, "hungToday": false, "canHang": true}}
	df.apply_life(life)
	t.check(df.sprite_mode and df.tree_node != null and df.tree_node.ornaments_shown == 2 and df.can_hang(), "G2: two hung, today's can go on")
	var sent0: int = tr.received.filter(func(m): return "\"hang\"" in m).size()
	var rr := df.tree_screen_rect()
	t.check(rr.has_area(), "G2: the tree has a screen tap box")
	var ev := InputEventMouseButton.new()
	ev.button_index = MOUSE_BUTTON_LEFT
	ev.pressed = true
	ev.position = rr.get_center()
	df._unhandled_input(ev)
	t.check(df.hangs == 1 and df.tree_node.ornaments_shown == 3 and not df.can_hang(), "G2: a tap on the tree hangs ornament 3 at once")
	t.check(tr.received.filter(func(m): return "\"hang\"" in m and "LOCAL_SET" in m).size() == sent0 + 1, "G2: LOCAL_SET xmas hang is sent")
	df._unhandled_input(ev)
	t.check(df.hangs == 1, "G2: only one a day")
	# Kotlin's life still says 2 for a moment: the shown count holds
	df.apply_life(life)
	t.check(df.tree_node.ornaments_shown == 3, "G2: the new ornament stays while Kotlin confirms")
	# the result: Asa's line / chapter
	main.room_hud.set_flag("xc_%s_3" % HomeClock.date_string().substr(0, 4), false)
	main.home_life.result.emit({"accepted": true, "kind": "xmas_hang", "chapter": 3, "line": "Quả thứ ba!", "story": []})
	await t.process_frame
	var ctl = main.asa_controller()
	t.check(ctl.speech.is_showing(), "G2: Asa answers the hang")
	# a refused hang shows Kotlin's count again
	var life2 := life.duplicate(true)
	df.hang_pending = -1
	df.apply_life(life2)
	df._unhandled_input(ev)
	main.home_life.result.emit({"accepted": false, "reason": "hung_today"})
	await t.process_frame
	t.check(df.hang_pending == -1 and df.tree_node.ornaments_shown == 2, "G2: a refused hang goes back to Kotlin's count")
	# confirmed
	var life3 := life.duplicate(true)
	life3["xmas"]["ornaments"] = 7
	life3["xmas"]["canHang"] = false
	life3["xmas"]["hungToday"] = true
	life3["xmas"]["starReady"] = true
	df.apply_life(life3)
	t.check(df.tree_node.ornaments_shown == 7 and df.can_place_star(), "G2: seven hung -> the star waits")
	# the star: coins toast, bounce then shy, chapter 7
	ctl.asa.reduced_motion = false
	main.room_hud.set_flag("xc_%s_7" % HomeClock.date_string().substr(0, 4), false)   # hud flags persist between runs
	main.home_life.result.emit({"accepted": true, "kind": "xmas_star", "coins": 41, "chapter": 7, "story": ["Ngôi sao", "Asa đặt ngôi sao lên đỉnh cây."]})
	await t.process_frame
	t.check(main.star_results == 1 and main.bounce_shy_seq.size() >= 1, "G2: the star result is handled")
	await t.create_timer(1.3).timeout
	t.check(main.bounce_shy_seq.size() == 2 and main.bounce_shy_seq[1] in ["shy", "react", "wave"], "G2: bounce, then shy %s" % [main.bounce_shy_seq])
	t.check(7 in main.xmas_chapters_told, "G2: chapter 7 is told with the star")

# ---------------------------------------------------------------- T3 texture ledger + guest cap
func _ledger(t, main) -> void:
	var r := TextureLedger.report()
	t.check(int(r["atlas"]) > 0 and int(r["backdrop"]) > 0 and int(r["asa"]) > 0, "T3: the ledger counts atlases, the backdrop and Asa %s" % [r])
	t.check(int(r["total"]) == int(r["atlas"]) + int(r["backdrop"]) + int(r["guests"]) + int(r["asa"]), "T3: total = the sum")
	GuestSheets.resident = {}
	var a := GuestSheets.new().load_from(GuestSheets.PATH, true)
	var b := GuestSheets.new().load_from(GuestSheets.PATH, true)
	var k1 := "cat" if a.known("cat") else "rabbit"
	var k2 := "bird"
	a.request(k1, true)
	var one := GuestSheets.shared_bytes()
	t.check(one > 0 and one <= GuestSheets.GUEST_CAP_BYTES, "T3: one species resident (%d B)" % one)
	b.request(k2)
	t.check(b.deferred.has(k2) and b.pending.is_empty() and GuestSheets.shared_bytes() == one, "T3: the second species waits under the cap")
	a.release(k1)
	for i in 400:
		b.poll()
		if b.pending.is_empty() and not b.deferred.has(k2):
			break
		OS.delay_msec(5)
	b.finish(k2)
	t.check(not b.deferred.has(k2) and GuestSheets.shared_bytes() > 0 and GuestSheets.shared_bytes() <= GuestSheets.GUEST_CAP_BYTES, "T3: it loads once the first leaves")
	b.release(k2)
	for i in 400:
		b.poll()
		if b.pending.is_empty():
			break
		OS.delay_msec(5)
	t.check(GuestSheets.shared_bytes() == 0, "T3: and releases")
	# release never blocks on a threaded load: a request + release leaves it pending (stale)
	a.request(k1)
	var t0 := Time.get_ticks_usec()
	a.release(k1)
	t.check(Time.get_ticks_usec() - t0 < 20000, "T3: release does not wait for the loader")
	for i in 400:
		a.poll()
		if a.pending.is_empty():
			break
		OS.delay_msec(5)
	t.check(a.pending.is_empty() and GuestSheets.shared_bytes() == 0, "T3: the stale load is drained by poll and dropped")
