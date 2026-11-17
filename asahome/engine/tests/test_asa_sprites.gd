## AsaSpriteSet: descriptor loading per ASAHOME_ASA_SPRITE_SPEC.md, clip fallbacks, frame timing,
## placeholder when no art is installed. Uses tiny generated strips in user:// (no Asa art).
extends RefCounted

func _strip(path: String, frames: int, cell: Vector2i, col: Color) -> void:
	var img := Image.create(cell.x * frames, cell.y, false, Image.FORMAT_RGBA8)
	for i in frames:
		img.fill_rect(Rect2i(i * cell.x + 2, 2, cell.x - 4, cell.y - 4), Color(col.r, col.g, col.b, 0.2 + 0.1 * i))
	img.save_png(path)

func run(t) -> void:
	var none := AsaSpriteSet.load_descriptor("res://assets/asa/__missing__.json")
	t.check(not none.ok and none.error == "missing", "missing descriptor -> placeholder mode (approved art itself: test_asa_art)")
	t.check(none.clip("DEFAULT", "walk", "E").is_empty(), "missing set: every clip lookup misses")

	var dir := OS.get_user_data_dir().path_join("asa_sprite_test")
	DirAccess.make_dir_recursive_absolute(dir)
	var cell := Vector2i(16, 20)
	_strip(dir.path_join("idle_S.png"), 4, cell, Color.RED)
	_strip(dir.path_join("walk_E.png"), 8, cell, Color.BLUE)
	_strip(dir.path_join("sit_E.png"), 3, cell, Color.GREEN)
	_strip(dir.path_join("pj_walk_E.png"), 8, cell, Color.PURPLE)
	var desc := {"spec": "asahome-asa-sheets/1", "cell": [16, 20], "footAnchor": [8, 18], "displayScale": 2.0,
		"outfits": {
			"default": {"idle_S": {"file": "idle_S.png", "frames": 4, "fps": 4},
				"walk_E": {"file": "walk_E.png", "frames": 8, "fps": 10},
				"sit_E": {"file": "sit_E.png", "frames": 3, "fps": 2, "loop": false, "footAnchor": [8, 10]},
				"read_W": {"file": "does_not_exist.png", "frames": 2}},
			"pajama": {"walk_E": {"file": "pj_walk_E.png", "frames": 8, "fps": 10}}}}
	var f := FileAccess.open(dir.path_join("asa_sheets.json"), FileAccess.WRITE)
	f.store_string(JSON.stringify(desc))
	f.close()
	var s := AsaSpriteSet.load_descriptor(dir.path_join("asa_sheets.json"))
	t.check(s.ok and s.cell == cell and s.foot == Vector2(8, 18) and s.display_scale == 2.0, "descriptor loads (cell, footAnchor, displayScale)")
	var w := s.clip("DEFAULT", "walk", "E")
	t.check(not w.is_empty() and w["frames"] == 8 and (w["texture"] as Texture2D).get_width() == 128, "walk_E strip: 8 frames of 16 px")
	t.check(AsaSpriteSet.frame_region(w, 3) == Rect2(48, 0, 16, 20), "frame 3 region = x 48")
	t.check(AsaSpriteSet.frame_index(w, 0.0) == 0 and AsaSpriteSet.frame_index(w, 0.35) == 3 and AsaSpriteSet.frame_index(w, 0.85) == 0, "looping walk at 10 fps wraps after 8 frames")
	var sit := s.clip("DEFAULT", "sit", "E")
	t.check(AsaSpriteSet.frame_index(sit, 10.0) == 2 and sit["anchor"] == Vector2(8, 10), "non-looping sit holds last frame; per-clip footAnchor")
	t.check(s.clip("PAJAMA", "walk", "E")["texture"] != w["texture"], "outfit-specific clip preferred")
	t.check(s.clip("PAJAMA", "idle", "S")["frames"] == 4, "missing outfit clip falls back to default outfit")
	t.check(s.clip("DEFAULT", "sleep", "S")["frames"] == 4, "missing pose clip falls back to idle of the same facing")
	t.check(s.clip("DEFAULT", "work", "E")["texture"] == sit["texture"] and s.clip("DEFAULT", "work", "E")["state"] == "sit", "missing work clip falls back to sit of the same facing")
	t.check(s.exact_clip("DEFAULT", "work", "E").is_empty(), "exact_clip does not sit-fallback")
	t.check(s.clip("DEFAULT", "walk", "W").is_empty(), "missing facing never mirrors another facing (placeholder instead)")
	t.check(s.clip("DEFAULT", "read", "W").is_empty() or s.clip("DEFAULT", "read", "W")["frames"] != 2, "clip with a missing file is skipped")
	var bad := AsaSpriteSet.new()
	bad.apply({"spec": "something/2"}, dir)
	t.check(not bad.ok and bad.error == "unsupported_spec", "unknown spec version rejected")

	# AsaCharacter picks clip by mode + facing; placeholder when none
	var ch := AsaCharacter.new()
	ch.sprites = s
	ch.facing = "E"
	ch.mode = AsaCharacter.Mode.WALK
	t.check(ch.current_clip() == w, "character in WALK facing E uses walk_E")
	ch.mode = AsaCharacter.Mode.IDLE
	ch.facing = "N"
	t.check(ch.current_clip().is_empty(), "idle_N absent -> placeholder")
	ch.sprites = none
	ch.mode = AsaCharacter.Mode.WALK
	t.check(ch.current_clip().is_empty(), "no descriptor -> placeholder")
	ch.free()
