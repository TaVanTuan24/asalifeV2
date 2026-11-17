## vc19 seat QA: Asa sitting on every SEATING item, all four rotations (r0 E, r1 S, r2 W, r3 N).
## One crop per (item, rotation) at 2x around the seat; tools compose them into a contact sheet.
##   xvfb-run -a -s "-screen 0 1280x720x24" godot --rendering-driver opengl3 --resolution 1280x720 \
##     --path asahome/engine --script res://tests/capture_vc19_seats.gd -- --out=/abs/dir [--ids=a,b]
extends SceneTree

const SEATS := ["sofa_pink", "sofa_mint", "sofa_long_lavender", "sofa_corner_peach", "armchair_peach",
	"armchair_relax_sky", "chair_desk_lavender", "chair_cushion_pink", "stool_bar_mint", "bench_cushion_butter"]

func _initialize() -> void:
	_run.call_deferred()

func _run() -> void:
	var out := "/tmp/vc19_seats"
	var ids: Array = SEATS
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
		elif a.begins_with("--ids="):
			ids = Array(a.substr(6).split(","))
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "authoritative": "kotlin", "coins": 50}})
	var rev := 20
	for fid in ids:
		for rot in 4:
			rev += 1
			var p: Dictionary = DemoScene.starter(rev)
			var fp: Array = _fp(main, fid)
			p["catalog"].append({"furnitureId": fid, "footprint": {"w": fp[0], "h": fp[1]}, "rotations": [0, 1, 2, 3],
				"layer": "FLOOR", "spriteKey": fid, "walkable": false, "interactionSpots": []})
			p["placements"] = [{"placementId": "seat", "furnitureId": fid, "roomId": "starter_main", "pos": {"x": 2, "y": 2}, "rotation": rot, "layer": "FLOOR"}]
			p["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 0, "y": 5}, "facing": "S"}
			main.handle_message({"v": 1, "id": "s%d" % rev, "type": "scene.load", "payload": p})
			await process_frame
			var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
			ctl.idle_enabled = false
			ctl._greeted = true
			if ctl.speech != null:
				ctl.speech.visible = false
			var asa: AsaCharacter = ctl.asa
			asa.speed = 30.0
			asa.interact("seat")
			for k in 400:
				if asa.is_posing():
					break
				asa.tick(0.02)
			for k in 4:
				await process_frame
			var img: Image = root.get_texture().get_image()
			var o: Vector2 = asa.get_global_transform_with_canvas().origin
			var r := Rect2i(Vector2i(o) - Vector2i(110, 170), Vector2i(220, 220)).intersection(Rect2i(Vector2i.ZERO, img.get_size()))
			var crop := img.get_region(r)
			crop.resize(crop.get_width() * 2, crop.get_height() * 2, Image.INTERPOLATE_NEAREST)
			crop.save_png(out.path_join("%s_r%d.png" % [fid, rot]))
			print("SEAT %s r%d posing=%s facing=%s bias=%d seat=%.0f off=%s" % [fid, rot, asa.is_posing(), asa.facing, asa.depth_bias(), asa.seat_height(), asa.sit_offset()])
	quit(0)

func _fp(main, fid: String) -> Array:
	var m = JSON.parse_string(FileAccess.get_file_as_string("res://assets/manifest.json"))
	for f in m["furniture"]:
		if f["id"] == fid:
			return [int(f["footprint"][0]), int(f["footprint"][1])]
	return [1, 1]
