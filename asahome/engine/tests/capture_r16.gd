## Review round P (r16 previews): every r15 shot (as r16_*.png) plus the round-P proofs:
## - the guest bar in its one bottom-left zone (every chip checked against the dock, the HUD and the
##   screen edges by UiOverlap, so a chip on the dock fails the run);
## - the painted lì xì envelopes (closed, then the picked one open); the lì xì card off Asa and in one
##   spot across the Tết shots; the tray close-up with the card shut (it matched tet_lixi_close);
## - project_done_*: Asa >= 70 % in view (RoomOcclusion.visible_fraction) with the Tết decor on;
## Movie: every scene change the engine makes is logged at its frame ("TRANSITION <frame> <reason>",
## UiFade.mark: lighting, camera snaps, guests, decor, Asa set down, the finale), and the capture logs
## "TRANSITION <frame> after_<shot>" where it starts setting up the next scene, so the frame-diff
## attributes jumps from the log.
extends "res://tests/capture_r15.gd"

func _initialize() -> void:
	super._initialize()
	prefix = "r16"
	out = "/tmp/r16"
	extra = _r16

var _boot_said := false
func _frames(n: int) -> void:
	await super._frames(n)
	if _ready_said and not _boot_said:
		_boot_said = true
		UiFade.mark("boot_settle")   # the capture's set-up after the first room frame (life, hour)

var lixi_spots := {}
const LIXI_SPOT_JITTER := 6.0   # px: same visual slot (card rebuilt after the close-up), not a second move

func _unique_spots(spots: Dictionary, include_overview: bool) -> int:
	var kept: Array = []
	for k in spots:
		if not include_overview and str(k) == "tet_overview":
			continue
		var p: Vector2 = spots[k]
		var seen := false
		for q in kept:
			if p.distance_to(q) <= LIXI_SPOT_JITTER:
				seen = true
				break
		if not seen:
			kept.append(p)
	return kept.size()

func _s(name: String) -> void:
	var rj = _main.room_round_j if _main != null else null
	if name == "tet_tray_close" and rj != null:
		# UX P2: the tray close-up is the tray, not the lì xì card (it was identical to tet_lixi_close)
		rj.lixi_hold = true
		if rj.lixi_up():
			rj.lixi_card.visible = false
			_main.overlay.want("lixi", false)
			_main.overlay.release("lixi")
		_chk("tray_close_no_lixi", not rj.lixi_up(), "lì xì card up: %s" % rj.lixi_up())
	if name.begins_with("project_done_") or name in ["finale_moment", "finale_act"]:
		# review round Q GAME P1: wait until the finale walk finishes, then let the fade settle.
		# The r16 shot was taken 11 frames after finale_start, still mid-walk behind the mai.
		var rj2 = _main.room_round_j
		var ctl2 = _main.asa_controller()
		for i in 30 * 5:
			if rj2 != null and rj2._finale_walk == "" and ctl2 != null and ctl2.asa != null and not ctl2.asa.is_walking() and ctl2.asa.act_kind != "":
				break
			await process_frame
		var occ = _main.room_occlusion
		if _main.room != null:
			_main.room.resort_now()
		for i in 12:
			occ._process(0.1)
			await process_frame
		var vis: float = occ.visible_fraction()
		_chk("asa_in_view_" + name, vis >= 0.7, "Asa %.0f %% in view (pixel, cover at her tile %.2f, decor %s, walk '%s')" % [vis * 100.0, occ.cover_at(ctl2.asa.tile) if ctl2 != null and ctl2.asa != null else -1.0, str((_hl.life if _hl != null else {}).get("event", {})), rj2._finale_walk if rj2 != null else ""])
	if name == "open_1905_side":
		# review round Q GAME P3: a watering side project: the water pose, facing the plant
		var ctl3 = _main.asa_controller()
		var pn = _main.room.placement_node(rj.side_spot) if rj != null and rj.side_spot != "" else null
		if pn != null and ctl3 != null and ctl3.asa != null and ctl3.asa.oneshot_state() == "water":
			var mid3: Vector2 = AsaController.rect_mid(pn.tile_rect) - (Vector2(ctl3.asa.tile) + Vector2(0.5, 0.5))
			var want3: String = AsaFacing.from_vector(mid3, "S") if mid3.length() > 0.1 else ctl3.asa.facing
			_chk("side_water_faces_plant", ctl3.asa.facing == want3, "water pose facing %s, plant at %s (want %s)" % [ctl3.asa.facing, pn.placement_id, want3])
		else:
			_chk("side_water_faces_plant", true, "(side spot '%s' is not a watering pose in this shot)" % (rj.side_spot if rj != null else ""))
	if name == "tet_tray_close":
		var df = _main.room_decor_f
		if df != null and df.tray_node != null:
			var tr: Rect2 = df.tray_node.screen_rect()
			var vs2: Vector2 = _main.get_viewport().get_visible_rect().size
			var mid: Vector2 = tr.get_center()
			_chk("tray_close_framed", tr.has_area() and tr.size.x >= vs2.x * 0.20 and mid.x > vs2.x * 0.2 and mid.x < vs2.x * 0.8 and mid.y > vs2.y * 0.15 and mid.y < vs2.y * 0.85, "tray close-up frames the tray (>= 20 %% of the width) at %s in %s" % [tr, vs2])
			# review round S UX P1-2: Asa's face and upper body are in the view, off the HUD, the bubble and the badge
			var frt: Array = _main.focus_rects()
			if not frt.is_empty():
				var ab: Rect2 = frt[0]
				var face := Rect2(ab.position, Vector2(ab.size.x, ab.size.y * 0.45))   # head + shoulders
				var hudr: Array = []
				var hd: RoomHud = _main.room_hud
				if hd != null and hd.dock != null and hd.dock.is_visible_in_tree():
					hudr.append(hd.dock.get_global_rect())
				if hd != null and hd.has_method("status_rect"):
					hudr.append(hd.status_rect())
				var hit := ""
				for hr in hudr:
					if (hr as Rect2).has_area() and face.intersects(hr):
						hit = "HUD %s" % [hr]
				var ctlt = _main.asa_controller()
				var badge: Rect2 = ctlt.emote.badge_rect() if ctlt != null and ctlt.emote != null else Rect2()
				var bub: Rect2 = ctlt.speech.bubble_rect() if ctlt != null and ctlt.speech != null else Rect2()
				for o in [badge, bub]:
					if (o as Rect2).has_area() and (o.intersects(face) or o.intersects(tr)):
						hit = "badge/bubble %s" % [o]
				_chk("tray_close_asa_face", Rect2(Vector2.ZERO, vs2).encloses(face) and hit == "", "Asa's face/shoulders %s inside the view %s, clear of HUD / bubble / badge (%s)" % [face, vs2, hit])
	if name in ["xmas_close"]:   # (round S: xmas_hang_pop is a tight ornament close-up, no whole-Asa gate)
		pass
	if name in ["xmas_close"]:   # (the tray close-up at the 25 % gate is taller than the view with Asa whole: she stays partly in view, uncovered)
		# review round R UX P1-b: a close-up on the tray / tree keeps Asa's whole body in the view
		var frs: Array = _main.focus_rects()
		var vsw: Vector2 = _main.get_viewport().get_visible_rect().size
		if not frs.is_empty():
			var ar: Rect2 = frs[0]
			_chk("asa_whole_" + name, Rect2(Vector2.ZERO, vsw).grow(ar.size.y * 0.04).encloses(ar), "Asa %s inside the view %s" % [ar, vsw])
	if rj != null and rj.lixi_up() and name.begins_with("tet_"):
		lixi_spots[name] = rj.lixi_card.position
	await super._s(name)
	if name == "tet_tray_close" and rj != null:
		rj.lixi_hold = false
	UiFade.mark("after_" + name)

# ---------------------------------------------------------------- the round-P shots
func _r16() -> void:
	await _r15()
	var main = _main
	var ctl = main.asa_controller()
	var hud: RoomHud = main.room_hud
	var rj: RoomRoundJ = main.room_round_j
	var hl = _hl if _hl != null else main.home_life
	await _clean(ctl, hud)
	if _xw("lixi_painted"):
		await _lixi_painted(main, ctl, hud, rj, hl)
	if xonly != "":
		return
	# one position while the card is up in the close-up; it moves at most once overall (the overview
	# -> close-up camera change: the tray, its subject, moves, so the first spot is no longer clear).
	# review round S verify: a 3-4 px hop when the card is rebuilt after the close-up (cpd 1.83: (21, 204)
	# then (21, 208)) is the same spot, not a second move; the allowed close-up move at 1.83 is 10 px, so 6 px
	# is the split.
	var close_n := _unique_spots(lixi_spots, false)
	var all_n := _unique_spots(lixi_spots, true)
	_chk("lixi_one_spot", close_n <= 1 and all_n <= 2, "the lì xì card's spots over the Tết shots (one in the close-up, at most one move overall): %s" % [lixi_spots])
	print("R16_SUMMARY pairs=%d pixel_ok=%d pixel_fail=%d checks_fail=%d cuts=%d" % [pairs_total, pixel_ok, pixel_fail, checks_fail, cuts.size()])

## ART: the painted envelopes on the card, then the picked one open.
func _lixi_painted(main, ctl, hud, rj, hl) -> void:
	var lt: Dictionary = (hl.life as Dictionary).duplicate(true)
	var tet: Dictionary = saved_tet.duplicate(true) if not saved_tet.is_empty() else (lt.get("tet", {}) as Dictionary).duplicate(true)
	if tet.is_empty():
		_chk("lixi_painted", false, "no tet block in the life json")
		return
	tet["lixiOpen"] = true
	tet["lixi"] = ""
	lt["tet"] = tet
	lt["event"] = {"decor": "tet"}
	hl.apply(lt)
	main.room_decor_f.relayout()
	await _frames(20)
	await _clean(ctl, hud)
	rj._lixi_local = -1
	main.overlay.release("lixi")
	var up: bool = rj.show_lixi()
	await _frames(20)
	var painted := 0
	for i in 3:
		var b = rj.lixi_card.find_child("Envelope%d" % i, true, false) if up else null
		if b != null and b.get_node_or_null("Sprite") != null and str(b.text) == "":
			painted += 1
	if up:
		var fr0: Array = main.focus_rects()
		var cr0: Rect2 = rj.lixi_card.get_global_rect()
		_chk("lixi_card_off_asa_painted", fr0.is_empty() or not cr0.intersects(fr0[0]), "card %s, Asa %s, anchor cache %s" % [cr0, fr0[0] if not fr0.is_empty() else Rect2(), str(rj._lixi_last)])
	_chk("lixi_painted", up and painted == 3, "card up %s, painted envelopes %d (k %s)" % [up, painted, str(UiBars.picks)])
	await _s("lixi_painted")
	if up:
		var rm = main.get("reduced_motion")
		main.set("reduced_motion", false)
		rj.pick_lixi(1)
		await _frames(20)
		var b1 = rj.lixi_card.find_child("Envelope1", true, false)
		var spr = b1.get_node_or_null("Sprite") if b1 != null else null
		_chk("lixi_open_sprite", spr != null and str(spr.texture.resource_path).contains("_open_"), "the picked envelope shows %s" % [str(spr.texture.resource_path) if spr != null else "none"])
		var wait_lab = rj.lixi_card.find_child("Reveal", true, false)
		_chk("lixi_waiting_line", wait_lab is Label and str(wait_lab.text).begins_with("Đang mở") and wait_lab.modulate.a > 0.9, "after the pick the band says '%s'" % [str(wait_lab.text) if wait_lab != null else "none"])
		await _s("lixi_pick")   # review round S: the waiting state ('Đang mở…'); lixi_open is shot after the result (game P2 7)
		# review round S UX P1-1: the RESULT state, delivered the way the app does (Kotlin's tet_lixi answer through
		# on_result), shot at this density (the file name carries the cpd tag); the movie keeps playing through it
		var coins := 38
		rj.on_result({"kind": "tet_lixi", "accepted": true, "coins": coins, "line": "Asa được lì xì rồi!", "story": []})
		await _frames(18)
		var ttl = rj.lixi_card.find_child("LixiTitle", true, false) if rj.lixi_up() else null
		var amt = rj.lixi_card.find_child("Reveal", true, false) if rj.lixi_up() else null
		_chk("lixi_result", ttl != null and str(ttl.text) == "Asa được +%d xu!" % coins and amt is Label and str(amt.text).begins_with("+%d" % coins), "result state: title '%s', amount '%s'" % [str(ttl.text) if ttl != null else "none", str(amt.text) if amt != null else "none"])
		var fr1: Array = main.focus_rects()
		var cr1: Rect2 = rj.lixi_card.get_global_rect() if rj.lixi_up() else Rect2()
		_chk("lixi_card_off_asa_result", fr1.is_empty() or not cr1.has_area() or not cr1.intersects(fr1[0]), "result: card %s, Asa %s" % [cr1, fr1[0] if not fr1.is_empty() else Rect2()])
		await _s("lixi_open")   # review round S GAME P2 7: the open still shows the result title ('Asa được +N xu!')
		await _frames(6)
		await _s("lixi_result")
		if movie:
			await _frames(int(RoomRoundJ.REVEAL_S * 30.0))   # the movie holds the result until the card leaves
		main.set("reduced_motion", rm)
		rj._close_lixi()
		await _frames(10)
	var lt2: Dictionary = (hl.life as Dictionary).duplicate(true)
	lt2.erase("tet")
	lt2["event"] = {}
	hl.apply(lt2)
	main.room_decor_f.relayout()
	await _frames(10)
