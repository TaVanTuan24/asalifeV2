## Office desk-work pose. Tests shipped work_* metadata, offset apply/revert, per-facing
## depth rules, laptop hide, sit fallback (when work art is absent), and the WORK-block
## routine. Placeholder work strips still cover custom offset values.
extends RefCounted

const DT := 1.0 / 60.0
const CELL := Vector2i(16, 20)

var main: AsaHomeMain
var tr
var ctl: AsaController
var asa: AsaCharacter
var room
var _work_set: AsaSpriteSet

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "w-%d" % randi(), "type": type, "payload": payload}))

func _run_until(cond: Callable, max_s := 30.0) -> bool:
	var t := 0.0
	while t < max_s:
		if cond.call():
			return true
		ctl.tick(DT)
		t += DT
	return bool(cond.call())

func _z_before(a: Node2D, b: Node2D) -> bool:
	room.resort_now()
	return a.z_index < b.z_index

func _strip(path: String, frames: int, col: Color) -> void:
	var img := Image.create(CELL.x * frames, CELL.y, false, Image.FORMAT_RGBA8)
	for i in frames:
		img.fill_rect(Rect2i(i * CELL.x + 2, 2, CELL.x - 4, CELL.y - 4), Color(col.r, col.g, col.b, 0.25 + 0.15 * i))
	img.save_png(path)

func _placeholder_work_set() -> AsaSpriteSet:
	var dir := OS.get_user_data_dir().path_join("asa_work_test")
	DirAccess.make_dir_recursive_absolute(dir)
	var outfits := {}
	var office := {}
	for f in ["E", "S", "W", "N"]:
		var file := "work_%s.png" % f
		_strip(dir.path_join(file), 4, Color(0.3, 0.55, 0.9))
		var depth := {"after": ["chair", "desk"]} if f in ["E", "S"] else {"after": ["desk"], "before": ["chair"]}
		office["work_%s" % f] = {"file": file, "frames": 4, "fps": 4, "loop": true,
			"workOffsetTiles": 0.3, "depth": depth}
	# 0.5 override on E so tests can tell the sheet value from the 0.3 default
	office["work_E"]["workOffsetTiles"] = 0.5
	outfits["office"] = office
	var desc := {"spec": AsaSpriteSet.SPEC, "cell": [CELL.x, CELL.y], "footAnchor": [8, 18],
		"outfits": outfits}
	var f := FileAccess.open(dir.path_join("asa_sheets.json"), FileAccess.WRITE)
	f.store_string(JSON.stringify(desc))
	f.close()
	return AsaSpriteSet.load_descriptor(dir.path_join("asa_sheets.json"))

## Chair at (3,3); desk occupies the seated-front tile. Approach is behind/side, not the desk.
func _layout(rot: int, with_desk := true, with_laptop := true) -> Dictionary:
	# rot 0 sit E, 1 S, 2 W, 3 N. Desk origin chosen so the front tile is on the desk.
	var desk_origins: Array[Vector2i] = [Vector2i(4, 2), Vector2i(2, 4), Vector2i(2, 2), Vector2i(2, 2)]
	var desk_rots: Array[int] = [0, 1, 0, 1]
	var desk_pos: Vector2i = desk_origins[rot]
	var desk_rot: int = desk_rots[rot]
	var r := "home_main"
	var extra := [AsaFixtures.pl("p-chair", "chair_desk_lavender", 3, 3, rot, r)]
	if with_desk:
		extra.append(AsaFixtures.pl("p-desk", "desk_wood", desk_pos.x, desk_pos.y, desk_rot, r))
		if with_laptop:
			var lap := AsaFixtures.pl("p-laptop", "laptop", desk_pos.x, desk_pos.y, 0, r)
			lap["layer"] = "SURFACE"
			lap["parentId"] = "p-desk"
			extra.append(lap)
	var p := AsaFixtures.home(1, extra)
	p["catalog"].append(AsaFixtures.def("chair_desk_lavender", 1, 1, "SIT", [{"dx": 1, "dy": 0, "facing": "W"}]))
	p["catalog"].append(AsaFixtures.def("desk_wood", 1, 2))
	p["catalog"].append(AsaFixtures.def("laptop", 1, 1, null, [], false, "SURFACE"))
	p["asa"]["outfit"] = "OFFICE"
	p["asa"]["pos"] = {"x": 1, "y": 5}
	return p

func _pose_work() -> bool:
	asa.place_at(Vector2i(1, 5), "S")
	asa.speed = 20.0
	if not asa.interact("p-chair"):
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
	room = main.room
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false})

	# Shipped office work_* (P1-01 integration, unapproved until merged to feature/asahome).
	var shipped := AsaSpriteSet.load_descriptor()
	t.check(shipped.ok, "descriptor loads: %s" % shipped.error)
	for f in ["E", "S", "W", "N"]:
		var wk: Dictionary = shipped.exact_clip("OFFICE", "work", f)
		t.check(not wk.is_empty() and wk["state"] == "work" and int(wk.get("frames", 0)) == 4 and int(wk.get("fps", 0)) == 8, "shipped work_%s is 4f @ 8fps" % f)
		t.check(is_equal_approx(float(wk.get("workOffsetTiles", 0)), 0.4) and wk.get("anchor", Vector2.ZERO) == Vector2(72, 128), "shipped work_%s offset 0.4 footAnchor 72,128" % f)
		var depth: Dictionary = wk.get("depth", {})
		if f in ["E", "S"]:
			t.check(depth.get("after", []) == ["chair", "desk"] and not depth.has("before"), "work_%s depth after chair,desk" % f)
		else:
			t.check(depth.get("after", []) == ["desk"] and depth.get("before", []) == ["chair"], "work_%s depth after desk before chair" % f)
	# Sit-fallback coverage uses an in-memory copy with work_* removed (textures for sit stay).
	var no_work := AsaSpriteSet.load_descriptor()
	var office_clips: Dictionary = no_work.outfits.get("office", {})
	for f in ["E", "S", "W", "N"]:
		office_clips.erase("work_%s" % f)
	t.check(no_work.exact_clip("OFFICE", "work", "E").is_empty(), "no_work set has no office work art")
	var fb := no_work.clip("OFFICE", "work", "E")
	t.check(not fb.is_empty() and fb["state"] == "sit" and fb == no_work.clip("OFFICE", "sit", "E") and fb != no_work.clip("DEFAULT", "sit", "E"), "office work falls back to the office sit clip")
	t.check(fb != no_work.clip("OFFICE", "idle", "E"), "work fallback is sit, not office idle")

	_work_set = _placeholder_work_set()
	t.check(_work_set.ok and not _work_set.exact_clip("OFFICE", "work", "E").is_empty(), "test placeholder work strips load")
	t.check(is_equal_approx(float(_work_set.exact_clip("OFFICE", "work", "E")["workOffsetTiles"]), 0.5), "placeholder work_E workOffsetTiles 0.5")
	t.check(is_equal_approx(float(_work_set.exact_clip("OFFICE", "work", "S")["workOffsetTiles"]), 0.3), "placeholder work_S workOffsetTiles 0.3")

	# --- sit fallback: desk chair with no adjacent desk stays SIT, no offset, laptop (none) ---
	_push("scene.load", _layout(0, false, false))
	asa.sprites = shipped
	asa.set_outfit("OFFICE")
	t.check(_pose_work() and asa.sheet_state() == "sit" and asa.facing == "E" and asa.anim == "SIT", "no desk: sit fallback facing E")
	var chair = room.placement_node("p-chair")
	t.check(chair.visual_offset_tiles() == Vector2.ZERO and chair.position == Iso.tile_top(chair.pos), "no desk: chair stays at its placed position")
	t.check(asa.current_clip()["state"] == "sit", "no desk: draws the sit clip")

	# --- work with placeholder art: offset, depth, laptop, revert ---
	asa.sprites = _work_set
	for rot in range(4):
		var faces: PackedStringArray = ["E", "S", "W", "N"]
		var face: String = faces[rot]
		_push("scene.load", _layout(rot, true, true))
		asa.sprites = _work_set
		asa.set_outfit("OFFICE")
		t.check(_pose_work() and asa.sheet_state() == "work" and asa.facing == face and asa.anim == "WORK", "rot %d: work pose facing %s (got %s %s)" % [rot, face, asa.sheet_state(), asa.facing])
		t.check(asa.current_clip()["state"] == "work" and asa.current_clip()["texture"] == _work_set.exact_clip("OFFICE", "work", face)["texture"], "rot %d: uses the placeholder work clip" % rot)
		chair = room.placement_node("p-chair")
		var desk = room.placement_node("p-desk")
		var laptop = room.placement_node("p-laptop")
		var amt := 0.5 if face == "E" else 0.3
		var shift := Vector2(AsaFacing.vec(face)) * amt
		t.check(chair.placement["pos"]["x"] == chair.pos.x and chair.placement["pos"]["y"] == chair.pos.y and chair.tile_rect.position == Vector2i(chair.pos), "rot %d: saved chair placement / tile_rect unchanged" % rot)
		t.check(chair.visual_offset_tiles() == shift and chair.position == Iso.tile_top(chair.pos) + Iso.grid_to_local(shift), "rot %d: chair shifted %.2f tiles toward the desk" % [rot, amt])
		t.check(asa.work_visual_shift() == shift and asa.pos_g == Vector2(3.5, 3.5) and asa.position == Iso.grid_to_local(asa.pos_g + shift), "rot %d: Asa visual shift, logical seat stays (3.5,3.5)" % rot)
		t.check(desk.position == Iso.tile_top(desk.pos), "rot %d: desk is not shifted" % rot)
		t.check(laptop != null and laptop.visible, "rot %d: laptop on the faced desk stays visible (the work prop)" % rot)
		room.resort_now()
		if face in ["E", "S"]:
			t.check(_z_before(desk, asa) and _z_before(chair, asa), "rot %d (%s): Asa after chair and desk" % [rot, face])
		else:
			t.check(_z_before(desk, asa) and _z_before(asa, chair), "rot %d (%s): Asa after desk, before chair" % [rot, face])
		# leave: chair returns, laptop still visible
		asa.place_at(Vector2i(1, 5), "S")
		t.check(chair.visual_offset_tiles() == Vector2.ZERO and chair.position == Iso.tile_top(chair.pos), "rot %d: chair returns to its original position" % rot)
		t.check(laptop.visible and asa.work_visual_shift() == Vector2.ZERO and asa.sheet_state() == "idle", "rot %d: after leaving work the laptop is still visible" % rot)

	# Fallback while in work (work keys stripped): still offsets / depth, draws sit; laptop stays
	_push("scene.load", _layout(0, true, true))
	asa.sprites = no_work
	asa.set_outfit("OFFICE")
	t.check(_pose_work() and asa.sheet_state() == "work" and asa.current_clip()["state"] == "sit", "without work art: state is work, clip falls back to sit")
	chair = room.placement_node("p-chair")
	var desk0 = room.placement_node("p-desk")
	var lap0 = room.placement_node("p-laptop")
	var shift0 := Vector2(AsaFacing.vec("E")) * 0.3
	t.check(chair.visual_offset_tiles() == shift0 and lap0.visible and _z_before(desk0, asa) and _z_before(chair, asa), "sit-fallback work still offsets, keeps the laptop, and uses E depth")
	t.check(chair.placement["pos"]["x"] == 3 and chair.placement["pos"]["y"] == 3, "sit-fallback work does not change the saved layout")

	# Routine: WORK block + desk in front -> work; chair only -> sit; neither -> idle
	ctl._user_override_t = 0.0
	_push("scene.load", _layout(2, true, true))
	asa.sprites = _work_set
	asa.set_outfit("OFFICE")
	asa.place_at(Vector2i(1, 5), "S")
	asa.speed = 20.0
	ctl.set_schedule("WORK", 10)
	t.check(_run_until(func(): return asa.sheet_state() == "work"), "WORK block with desk in front uses work")
	t.check(asa.interaction_placement() == "p-chair" and asa.facing == "W", "routine work is on the desk chair facing the desk")
	_push("scene.load", _layout(0, false, false))
	asa.sprites = shipped
	asa.set_outfit("OFFICE")
	asa.place_at(Vector2i(1, 5), "S")
	asa.speed = 20.0
	ctl.set_schedule("WORK", 10)
	t.check(_run_until(func(): return asa.sheet_state() == "sit"), "WORK block with a desk chair but no desk falls back to sit")
	t.check(asa.interaction_placement() == "p-chair" and asa.anim == "SIT", "sit fallback is still the desk chair")

	main.queue_free()
	await t.process_frame
