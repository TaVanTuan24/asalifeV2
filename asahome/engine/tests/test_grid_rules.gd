## HomeGridRules (editor preview mirror of Kotlin HomeGrid): HomeGridTest ported assert-by-assert + wire normalisation.
extends RefCounted

func _def(id: String, w: int, h: int, mask := 15, layer := "FLOOR", surface := false, walkable := false, spots := []) -> Dictionary:
	return {"furnitureId": id, "footprint": {"w": w, "h": h}, "rotations": mask, "layer": layer, "hasSurface": surface,
		"walkable": walkable, "interactionSpots": spots}

var room := {"roomId": "r", "size": {"w": 6, "h": 4}, "blocked": [{"x": 0, "y": 0}], "doors": [{"x": 0, "y": 3}]}
var bed := _def("bed", 2, 1, 0b0101, "FLOOR", false, false, [{"dx": 0, "dy": 1, "facing": "N"}])
var chair := _def("chair", 1, 1)
var rug := _def("rug", 2, 2, 15, "FLOOR", false, true)
var shelf := _def("shelf", 2, 1, 15, "WALL")
var desk := _def("desk", 2, 1, 15, "FLOOR", true)
var lamp := _def("lamp", 1, 1, 15, "SURFACE")
var catalog := {}

func _p(id: String, f: Dictionary, x: int, y: int, rot := 0, parent := "") -> Dictionary:
	var d := {"placementId": id, "furnitureId": f["furnitureId"], "roomId": "r", "pos": {"x": x, "y": y}, "rotation": rot, "layer": f["layer"]}
	if parent != "":
		d["parentId"] = parent
	return d

func _chk(cand: Dictionary, others := [], in_room := {}) -> Dictionary:
	return HomeGridRules.check(room if in_room.is_empty() else in_room, cand, catalog[cand["furnitureId"]], others, catalog)

func _rd(r: Dictionary) -> String:
	return "ok" if r["ok"] else "%s/%s" % [r["reason"], r["detail"]]

func run(t) -> void:
	for d in [bed, chair, rug, shelf, desk, lamp]:
		catalog[d["furnitureId"]] = d
	# rotatedFootprint_swapsWidthAndHeight_andStartsAtPos
	t.check(HomeGridRules.placement_cells(_p("a", bed, 2, 1), bed) == [Vector2i(2, 1), Vector2i(3, 1)], "bed rot0 cells (2,1),(3,1)")
	t.check(HomeGridRules.placement_cells(_p("a", bed, 2, 1, 1), bed) == [Vector2i(2, 1), Vector2i(2, 2)], "bed rot1 cells (2,1),(2,2)")
	t.check(HomeGridRules.rotated_size(bed, 2) == Vector2i(2, 1) and HomeGridRules.rotated_size(bed, 3) == Vector2i(1, 2), "rotated size rot2/rot3")
	# rotationMask_boundsBlockedAndDoorTiles_areHardErrors
	t.check(_chk(_p("a", bed, 1, 1, 2))["ok"], "bed rot2 allowed by mask 0101")
	t.check(_rd(_chk(_p("a", bed, 1, 1, 1))) == "rotation_unsupported/", "bed rot1 -> rotation_unsupported")
	t.check(_rd(_chk(_p("a", bed, 5, 1))) == "out_of_bounds/", "bed past right edge -> out_of_bounds")
	t.check(_rd(_chk(_p("a", chair, -1, 1))) == "out_of_bounds/", "negative x -> out_of_bounds")
	t.check(_rd(_chk(_p("a", chair, 0, 0))) == "collision/blocked_tile", "blocked tile")
	t.check(_rd(_chk(_p("a", chair, 0, 3))) == "collision/door_tile", "door tile")
	t.check(_rd(_chk(_p("a", shelf, 0, 2, 1))) == "collision/door_tile", "wall item cannot cover a door")
	# sameLayerOverlap_followsAdr009
	var placed_bed := _p("bed1", bed, 1, 1)
	t.check(_rd(_chk(_p("c", chair, 2, 1), [placed_bed])) == "collision/overlap", "chair on bed -> overlap")
	t.check(_chk(_p("r", rug, 2, 1), [placed_bed])["ok"], "ADR-009 rug under bed ok")
	t.check(_chk(_p("c", chair, 3, 2), [_p("r1", rug, 2, 1)])["ok"], "ADR-009 chair on rug ok")
	t.check(_rd(_chk(_p("r2", rug, 3, 2), [_p("r1", rug, 2, 1)])) == "collision/overlap", "rug over rug -> overlap")
	t.check(_chk(_p("c", chair, 3, 1), [placed_bed])["ok"], "chair next to bed ok")
	t.check(_chk(_p("s", shelf, 1, 0), [_p("bed0", bed, 1, 0)])["ok"], "WALL and FLOOR do not collide")
	var moved := placed_bed.duplicate(true)
	moved["pos"]["x"] = 2
	t.check(_chk(moved, [placed_bed])["ok"], "moving ignores its own old cells")
	# wallItems_mustSitOnABackWallEdge
	t.check(_chk(_p("s", shelf, 2, 0, 0))["ok"], "+x wall y==0 ok")
	t.check(_chk(_p("s", shelf, 0, 1, 1))["ok"], "+y wall x==0 ok")
	for c in [[2, 1, 0], [1, 1, 1], [0, 1, 0], [2, 0, 2], [0, 1, 3]]:
		t.check(_rd(_chk(_p("s", shelf, c[0], c[1], c[2]))) == "invalid_placement/not_on_wall", "not_on_wall at (%d,%d) rot%d" % c)
	t.check(_rd(_chk(_p("s2", shelf, 3, 0), [_p("s1", shelf, 2, 0)])) == "collision/overlap", "wall-wall overlap")
	# surfaceItems_mustSitInsideASurfaceParent
	var placed_desk := _p("desk1", desk, 2, 2)
	t.check(_chk(_p("l", lamp, 3, 2, 0, "desk1"), [placed_desk])["ok"], "lamp on desk ok")
	t.check(_rd(_chk(_p("l", lamp, 4, 2, 0, "desk1"), [placed_desk])) == "collision/outside_parent", "outside parent")
	t.check(_rd(_chk(_p("l", lamp, 4, 2, 0, "chair1"), [_p("chair1", chair, 4, 2)])) == "collision/needs_surface", "parent without surface")
	t.check(_rd(_chk(_p("l", lamp, 2, 2))) == "collision/needs_surface", "no parent")
	t.check(_rd(_chk(_p("l2", lamp, 2, 2, 0, "desk1"), [placed_desk, _p("l1", lamp, 2, 2, 0, "desk1")])) == "collision/overlap", "surface overlap")
	# interactionSpotsAndFacing (ADR-011)
	t.check(HomeGridRules.rotate_offset(0, 1, 2, 1, 0) == Vector2i(0, 1) and HomeGridRules.rotate_offset(0, 1, 2, 1, 1) == Vector2i(-1, 0) \
		and HomeGridRules.rotate_offset(0, 1, 2, 1, 2) == Vector2i(1, -1) and HomeGridRules.rotate_offset(0, 1, 2, 1, 4) == Vector2i(0, 1), "rotate_offset ADR-011 example")
	t.check(HomeGridRules.rotate_facing("N", 1) == "E" and HomeGridRules.rotate_facing("W", 1) == "N" and HomeGridRules.rotate_facing("N", 2) == "S", "facing N->E->S->W")
	var ic0 := HomeGridRules.interaction_cells(_p("b", bed, 3, 1), bed)
	var ic2 := HomeGridRules.interaction_cells(_p("b", bed, 3, 1, 2), bed)
	t.check(ic0.size() == 1 and ic0[0]["cell"] == Vector2i(3, 2) and ic0[0]["facing"] == "N", "bed spot rot0 (3,2) N")
	t.check(ic2.size() == 1 and ic2[0]["cell"] == Vector2i(4, 0) and ic2[0]["facing"] == "S", "bed spot rot2 (4,0) S")
	# blockingTheOnlyPath_isAWarning_notAnError
	var open := {"roomId": "o", "size": {"w": 5, "h": 3}, "blocked": [], "doors": [{"x": 0, "y": 1}]}
	var pb := _p("bed1", bed, 3, 0)
	var wall := [_p("c0", chair, 1, 0), _p("c1", chair, 1, 1)]
	t.check(HomeGridRules.warnings(open, _p("c2", chair, 4, 2), wall + [pb], catalog).is_empty(), "partial wall: no warning")
	var closing := _p("c2", chair, 1, 2)
	t.check(_chk(closing, wall + [pb], open)["ok"], "closing the path is not an error")
	t.check(HomeGridRules.unreachable_spots(open, closing, wall + [pb], catalog) == ["bed1"], "unreachable spot of bed1")
	t.check(HomeGridRules.warnings(open, closing, wall + [pb], catalog) == ["blocks_path"], "blocks_path warning")
	t.check(HomeGridRules.warnings(open, _p("r", rug, 1, 1), [_p("c0", chair, 1, 0), pb], catalog).is_empty(), "rugs are walkable")
	# wire normalisation
	t.check(HomeGridRules.rotation_mask({"rotations": [0, 2]}) == 5 and HomeGridRules.rotation_mask({"rotations": 3}) == 3 \
		and HomeGridRules.rotation_mask({}) == 15 and HomeGridRules.rotation_mask({"allowedRotationsMask": 1}) == 1, "rotations array / mask / default")
	t.check(HomeGridRules.footprint({"footprint": [2, 3]}) == Vector2i(2, 3) and HomeGridRules.footprint({"footprint": {"w": 4, "h": 1}}) == Vector2i(4, 1) \
		and HomeGridRules.footprint({}) == Vector2i(1, 1), "footprint [w,h] / {w,h} / default 1x1")
	t.check(HomeGridRules.interaction_cells(_p("b", bed, 0, 0), {"footprint": [2, 1], "spots": [{"dx": 0, "dy": 1, "facing": "N"}]}).size() == 1, "manifest 'spots' alias")
