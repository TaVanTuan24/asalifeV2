## Real-GPU screenshots of the furniture editor states (needs a renderer, not --headless):
##   xvfb-run -a -s "-screen 0 720x1280x24" godot --rendering-driver opengl3 --path asahome/engine \
##     --resolution 720x1280 --script res://tests/capture_editor_preview.gd -- --out=/abs/dir
extends SceneTree

var main
var out := "/tmp"

func _initialize() -> void:
	_run.call_deferred()

func _shot(name: String, frames := 12) -> void:
	for i in frames:
		await process_frame
	var img: Image = root.get_texture().get_image()
	img.save_png(out.path_join(name + ".png"))
	print("PREVIEW ", out.path_join(name + ".png"), " ", img.get_size(), " manifest=", main.room.assets.ok,
		" status='", main.editor.hud.status.text, "'")

func _msg(type: String, payload: Dictionary) -> void:
	main.handle_message({"v": 1, "id": "cap-%d" % randi(), "type": type, "payload": payload})

func _run() -> void:
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--out="):
			out = a.substr(6)
	DirAccess.make_dir_recursive_absolute(out)
	main = load("res://main.tscn").instantiate()
	root.add_child(main)
	await process_frame
	var ed: FurnitureEditor = main.editor
	var s := ed.session
	s.sender = func(_type: String, _p: Dictionary) -> String: return "op-preview"   # no host: capture only
	_msg("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": true})
	_msg("scene.load", DemoScene.expanded(9))
	_msg("edit.mode", {"enabled": true, "inventory": [{"furnitureId": "plant_potted", "available": 2},
		{"furnitureId": "armchair_peach", "available": 1}, {"furnitureId": "painting_sakura", "available": 1}, {"furnitureId": "plant_small_b", "available": 1}, {"furnitureId": "laptop", "available": 0}]})
	await _shot("e01_edit_mode_tray")
	s.begin_place("armchair_peach", Vector2i(6, 1))
	await _shot("e02_place_ghost_green")
	s.set_ghost_pos(Vector2i(3, 3))
	await _shot("e03_place_ghost_red_overlap")
	s.set_ghost_pos(Vector2i(6, 1))
	s.rotate()
	s.confirm()
	await _shot("e04_pending_saving")
	_msg("request.result", {"operationId": "op-preview", "accepted": false, "reason": "collision", "detail": "overlap", "revision": 9})
	await _shot("e05_rejected_reason")
	s.cancel()
	s.begin_move("p-bed")
	s.set_ghost(Vector2i(4, 6), 0)
	await _shot("e06_move_bed_dimmed_original")
	s.cancel()
	s.begin_place("painting_sakura")
	s.set_ghost(Vector2i(0, 6), 1)
	await _shot("e07_wall_item_on_x0_wall")
	s.set_ghost(Vector2i(0, 6), 0)
	await _shot("e08_wall_item_not_on_wall")
	s.cancel()
	s.begin_place("plant_small_b", Vector2i(4, 1))
	await _shot("e09_surface_item_on_desk")
	s.cancel()
	s.begin_move("p-desk")
	await _shot("e10_desk_has_surface_items")
	s.cancel()
	quit(0)
