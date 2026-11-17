## vc21: style panel (no clipped last chip), HUD with a left cutout, and read visibility
## at both shelves, every rotation.
##   xvfb-run -a -s "-screen 0 2400x1080x24" godot --rendering-driver opengl3 --resolution 2400x1080 --fixed-fps 30 \
##     --path asahome/engine --script res://tests/capture_vc21_hud_read.gd -- --out=/abs/dir
extends SceneTree

func _initialize() -> void:
	_run.call_deferred()

func _shot(out: String, name: String) -> void:
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join(name + ".png"))
	print("VC21 ", name, " ", img.get_size())

func _def(id: String, w: int, h: int) -> Dictionary:
	return {"furnitureId": id, "footprint": {"w": w, "h": h}, "rotations": [0, 1, 2, 3], "layer": "FLOOR", "spriteKey": id, "walkable": false, "interactionSpots": []}

func _run() -> void:
	var out := "/tmp/vc21_hud_read"
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	var main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	main.handle_message({"v": 1, "id": "h1", "type": "host.hello", "payload": {"protocol": 1, "locale": "vi", "reducedMotion": true, "appDebug": true, "authoritative": "kotlin", "coins": 1250}})
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var p: Dictionary = DemoScene.starter(40)
	p["scheduleSlot"] = ""
	p["coins"] = 1250
	p["styles"] = [
		{"id": "wall_dots_pink", "name": "Tường chấm bi hồng", "surface": "WALL", "unlocked": true, "applied": true},
		{"id": "wall_plain_cream", "name": "Tường kem trơn", "surface": "WALL", "unlocked": true, "applied": false},
		{"id": "floor_wood_cream", "name": "Sàn gỗ kem", "surface": "FLOOR", "unlocked": true, "applied": false},
		{"id": "floor_tatami_butter", "name": "Sàn tatami", "surface": "FLOOR", "unlocked": true, "applied": false},
	]
	p["asa"]["outfit"] = "DEFAULT"
	main.handle_message({"v": 1, "id": "h2", "type": "scene.load", "payload": p})
	var ctl: AsaController = main.room.asa_layer.get_node("AsaController")
	ctl.idle_enabled = false
	var asa: AsaCharacter = ctl.asa
	asa.place_at(Vector2i(2, 2), "S")
	for i in 36:
		await process_frame
	var lay := ScreenLayout.make(vs)
	main.room_hud.apply_layout(lay)
	if not main.room_hud.style_panel.visible:
		main.room_hud.btn_style.pressed.emit()
	await process_frame
	main.room_hud.apply_layout(lay)
	await process_frame
	_shot(out, "vc21_styles_panel_4chips")

	# left cutout (~120 px at 2400, or 80 units at 1600)
	var cut_x := 80.0 if vs.x <= 1700.0 else 120.0
	var cut := ScreenLayout.make(vs, Vector2(cut_x, 0), Vector2.ZERO)
	main.room_hud.apply_layout(cut)
	# a dim bar showing the cutout zone
	var mark := ColorRect.new()
	mark.color = Color(0.1, 0.1, 0.12, 0.45)
	mark.position = Vector2.ZERO
	mark.size = Vector2(cut_x, vs.y)
	mark.mouse_filter = Control.MOUSE_FILTER_IGNORE
	main.room_hud.root.add_child(mark)
	await process_frame
	_shot(out, "vc21_hud_cutout_inset")
	mark.queue_free()
	main.room_hud.apply_layout(lay)
	main.room_hud.close_style_panel()

	# read visibility, both shelves, all rotations
	for fid_h in [["bookshelf_open", 1], ["bookshelf_wide", 2]]:
		var fid: String = fid_h[0]
		var h: int = fid_h[1]
		for rot in 4:
			var q: Dictionary = DemoScene.starter(50 + rot)
			q["scheduleSlot"] = ""
			q["placements"] = [{"placementId": "item", "furnitureId": fid, "roomId": "starter_main", "pos": {"x": 2, "y": 2}, "rotation": rot, "layer": "FLOOR"}]
			q["catalog"].append(_def(fid, 1, h))
			q["asa"] = {"outfit": "DEFAULT", "roomId": "starter_main", "pos": {"x": 0, "y": 5}, "facing": "S"}
			main.handle_message({"v": 1, "id": "r%d" % rot, "type": "scene.load", "payload": q})
			await process_frame
			ctl = main.room.asa_layer.get_node("AsaController")
			ctl.idle_enabled = false
			asa = ctl.asa
			asa.place_at(Vector2i(0, 5), "S")
			asa.speed = 30.0
			asa.interact("item")
			for k in 400:
				if asa.is_posing():
					break
				asa.tick(0.02)
			for k in 8:
				await process_frame
			_shot(out, "vc21_read_%s_r%d" % [fid, rot])
	print("VC21 hud/read done")
	quit(0)
