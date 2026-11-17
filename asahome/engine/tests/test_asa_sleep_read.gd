## vc19 sleep + read integration (P2 approved 2026-11-17): real sleep clips at the bed centre with
## sortBias +1 from the sheet, clip facing from the manifest `sleepFacing` (painted beds keep the
## pillow at the back in every rotation), the bunk bed's front-rail overlay drawn over her (+2), and
## read standing on the spot facing the shelf, sharing the shelf depth rect with bias +1 so she is
## visible in front of the shelf at every rotation.
extends RefCounted

const DT := 1.0 / 60.0

var main: AsaHomeMain
var tr
var ctl: AsaController
var asa: AsaCharacter

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "s-%d" % randi(), "type": type, "payload": payload}))

func _run_until(cond: Callable, max_s := 40.0) -> bool:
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

func _pose(pid: String) -> bool:
	asa.place_at(Vector2i(3, 4), "S")
	if not asa.interact(pid):
		return false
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
		AsaFixtures.pl("p-mint", "bed_single_mint", 4, 2, 2),
		AsaFixtures.pl("p-bunk", "bed_bunk_sky", 1, 6, 3),
	])
	p["catalog"].append(AsaFixtures.def("bed_single_mint", 2, 1, "SLEEP", [{"dx": 0, "dy": 1, "facing": "N"}]))
	p["catalog"].append(AsaFixtures.def("bed_bunk_sky", 2, 1, "SLEEP", [{"dx": 0, "dy": 1, "facing": "N"}]))
	_push("scene.load", p)
	var room = main.room
	t.check(asa.sprites != null and asa.sprites.ok, "Asa art loaded")
	var sl := asa.sprites.clip("default", "sleep", "S")
	t.check(not sl.is_empty() and sl["state"] == "sleep" and sl["fps"] == 2.0 and sl["sortBias"] == 1, "sleep_S: real clip @ 2 fps, sortBias +1")

	# single pink rot0: centre of the bed, facing S (= opposite of the N approach, and sleepFacing[0])
	t.check(_pose("p-bed") and asa.sheet_state() == "sleep" and asa.facing == "S", "bed rot0: sleeps, clip facing S (%s)" % asa.facing)
	t.check(asa.current_clip()["state"] == "sleep", "bed rot0: real sleep clip, not the idle fallback")
	var bed = room.placement_node("p-bed")
	t.check(asa.pos_g == Rect2(bed.tile_rect).get_center(), "sleep anchor = bed footprint centre %s" % str(asa.pos_g))
	t.check(asa.depth_bias() == 1 and room._entity_info[asa]["bias"] == 1 and _z_before(bed, asa), "sleep: bias +1 from the sheet, drawn after the bed")

	# single mint rot2: approach facing S -> would be N; manifest sleepFacing[2] = S (pillow at the back)
	t.check(_pose("p-mint") and asa.facing == "S", "bed rot2: sleepFacing S, not N (%s)" % asa.facing)
	t.check(asa.depth_bias() == 1, "bed rot2: bias +1")

	# bunk rot3: sleepFacing W; the front-rail overlay is drawn after her
	var bunk = room.placement_node("p-bunk")
	var ov: FrontOverlay = room._overlays.get("p-bunk")
	t.check(ov != null and ov.frame.size() > 0 and room._entity_info[ov]["bias"] == FrontOverlay.SORT_BIAS, "bunk: front overlay spawned with bias +2")
	t.check(ov != null and ov.position == bunk.position and ov.frame["anchor"] == bunk.frame["anchor"], "bunk overlay registers 1:1 with the bed sprite")
	t.check(room._overlays.get("p-bed") == null, "plain beds have no overlay")
	t.check(_pose("p-bunk") and asa.facing == "W", "bunk rot3: sleepFacing W (%s)" % asa.facing)
	t.check(_z_before(bunk, asa) and _z_before(asa, ov), "bunk: bed < Asa < front rails")

	# read: stands on the spot facing the shelf (rot2 -> E); shares the shelf rect with bias +1
	# so she is drawn in front (an adjacent feet box would be geometrically behind at this rotation)
	t.check(_pose("p-shelf") and asa.sheet_state() == "read" and asa.facing == "E", "bookshelf rot2: reads facing E (%s)" % asa.facing)
	t.check(asa.current_clip()["state"] == "read" and asa.current_clip()["frames"] == 8, "read: real 8-frame clip")
	var shelf = room.placement_node("p-shelf")
	t.check(asa.depth_bias() == 1 and asa.depth_rect() == Rect2(shelf.tile_rect), "read: shelf rect, bias +1")
	t.check(_z_before(shelf, asa), "bookshelf rot2: shelf drawn before Asa (she is visible)")

	# removing the bunk frees its overlay
	_push("scene.patch", {"revision": 2, "upserts": [], "removals": ["p-bunk"]})
	t.check(room._overlays.get("p-bunk") == null and (not is_instance_valid(ov) or ov.is_queued_for_deletion()), "bunk removed -> overlay freed")
	main.queue_free()
