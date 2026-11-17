## ADR-011 spot rotation parity, facing rotation/selection, kind + spot resolution.
extends RefCounted

func run(t) -> void:
	# Kotlin HomeGridTest parity (bed 2x1, spot (0,1))
	t.check(AsaSpots.rotate_offset(Vector2i(0, 1), Vector2i(2, 1), 0) == Vector2i(0, 1), "ADR-011 bed rot0 (0,1)")
	t.check(AsaSpots.rotate_offset(Vector2i(0, 1), Vector2i(2, 1), 1) == Vector2i(-1, 0), "ADR-011 bed rot1 (-1,0)")
	t.check(AsaSpots.rotate_offset(Vector2i(0, 1), Vector2i(2, 1), 2) == Vector2i(1, -1), "ADR-011 bed rot2 (1,-1)")
	t.check(AsaSpots.rotate_offset(Vector2i(0, 1), Vector2i(2, 1), 4) == Vector2i(0, 1), "ADR-011 bed rot4 == identity")
	t.check(AsaSpots.rotate_facing("N", 1) == "E" and AsaSpots.rotate_facing("N", 2) == "S" and AsaSpots.rotate_facing("N", 3) == "W" and AsaSpots.rotate_facing("W", 1) == "N",
		"facing turns N->E->S->W")
	# Reference table, all 4 rotations (hand-derived from the ADR-011 formula)
	var table := [
		# fp, offset, facing, [rot0, rot1, rot2, rot3] offsets, facings
		[Vector2i(2, 1), Vector2i(0, 1), "N", [Vector2i(0, 1), Vector2i(-1, 0), Vector2i(1, -1), Vector2i(1, 1)], ["N", "E", "S", "W"]],
		[Vector2i(1, 2), Vector2i(1, 0), "W", [Vector2i(1, 0), Vector2i(1, 1), Vector2i(-1, 1), Vector2i(0, -1)], ["W", "N", "E", "S"]],
		[Vector2i(2, 2), Vector2i(0, 2), "N", [Vector2i(0, 2), Vector2i(-1, 0), Vector2i(1, -1), Vector2i(2, 1)], ["N", "E", "S", "W"]],
		[Vector2i(1, 1), Vector2i(1, 0), "W", [Vector2i(1, 0), Vector2i(0, 1), Vector2i(-1, 0), Vector2i(0, -1)], ["W", "N", "E", "S"]],
	]
	var tab_ok := true
	for row in table:
		for r in 4:
			if AsaSpots.rotate_offset(row[1], row[0], r) != row[3][r] or AsaSpots.rotate_facing(row[2], r) != row[4][r]:
				tab_ok = false
				print("  mismatch fp=%s off=%s rot=%d got %s %s" % [row[0], row[1], r, AsaSpots.rotate_offset(row[1], row[0], r), AsaSpots.rotate_facing(row[2], r)])
	t.check(tab_ok, "reference table: bed 2x1, sofa/bookshelf 1x2, double bed 2x2, armchair 1x1 x 4 rotations")
	# Geometric invariant: for every manifest-style adjacent spot, spot + facing lands inside the
	# rotated footprint at every rotation, and the spot itself is outside it.
	var inv_ok := true
	var ident_ok := true
	for fp in [Vector2i(1, 1), Vector2i(2, 1), Vector2i(1, 2), Vector2i(2, 2), Vector2i(3, 1), Vector2i(3, 2)]:
		var spots := AsaSpots.default_spots("SLEEP", fp) + AsaSpots.default_spots("SIT", fp)
		for s in spots:
			var o := Vector2i(s["dx"], s["dy"])
			for r in 4:
				var ro := AsaSpots.rotate_offset(o, fp, r)
				var rf := AsaSpots.rotate_facing(s["facing"], r)
				var rect := Iso.footprint_rect(Vector2i.ZERO, fp, r)
				if rect.has_point(ro) or not rect.has_point(ro + AsaFacing.vec(rf)):
					inv_ok = false
			if AsaSpots.rotate_offset(o, fp, 4) != o:
				ident_ok = false
		for y in range(-1, fp.y + 1):
			for x in range(-1, fp.x + 1):
				if AsaSpots.rotate_offset(Vector2i(x, y), fp, 4) != Vector2i(x, y):
					ident_ok = false
	t.check(inv_ok, "rotated spot stays adjacent: spot outside, spot+facing inside the rotated footprint (6 footprints x 4 rotations)")
	t.check(ident_ok, "four quarter turns are the identity for every offset")
	# Defaults per task spec
	t.check(AsaSpots.default_spots("SLEEP", Vector2i(2, 1))[0] == {"dx": 0, "dy": 1, "facing": "N", "pose": "SLEEP"}, "default SLEEP spot {0,h,N}")
	t.check(AsaSpots.default_spots("SIT", Vector2i(1, 2))[0]["dx"] == 1 and AsaSpots.default_spots("SIT", Vector2i(1, 2))[0]["dy"] == 0 and AsaSpots.default_spots("READ", Vector2i(1, 3))[0]["dy"] == 1,
		"default SIT/READ spot {w,(h-1)/2,W}")
	# Kind resolution: def -> meta -> heuristic; explicit null = not interactive
	t.check(AsaSpots.resolve_kind({"interaction": "SIT"}, {}, "x") == "SIT", "kind from FurnitureDef")
	t.check(AsaSpots.resolve_kind({}, {"interaction": "READ"}, "x") == "READ", "kind from manifest meta")
	t.check(AsaSpots.resolve_kind({"interaction": null}, {}, "bed_x") == "", "explicit null interaction = not interactive")
	t.check(AsaSpots.resolve_kind({}, {}, "bed_single_pink") == "SLEEP" and AsaSpots.resolve_kind({}, {}, "armchair_peach") == "SIT" and AsaSpots.resolve_kind({}, {}, "bookshelf_low") == "READ" and AsaSpots.resolve_kind({}, {}, "lamp") == "",
		"id heuristic only for catalogs without interaction data")
	# world_spots with def spots and manifest-style `spots` + pose
	var ws := AsaSpots.world_spots({"furnitureId": "bookshelf_wide", "pos": {"x": 7, "y": 2}, "rotation": 2},
		{"interaction": "READ", "footprint": {"w": 1, "h": 2}, "interactionSpots": [{"dx": 1, "dy": 0, "facing": "W"}]}, {})
	t.check(ws.size() == 1 and ws[0]["tile"] == Vector2i(6, 3) and ws[0]["facing"] == "E" and ws[0]["pose"] == "READ", "bookshelf 1x2 rot2 at (7,2): spot (6,3) facing E")
	# READ far-side flip: stand must be in front of the shelf at every rotation (not on top / behind).
	var wide_def := {"interaction": "READ", "footprint": {"w": 1, "h": 2}, "interactionSpots": [{"dx": 1, "dy": 0, "facing": "W"}]}
	var open_def := {"interaction": "READ", "footprint": {"w": 1, "h": 1}, "interactionSpots": [{"dx": 1, "dy": 0, "facing": "W"}]}
	var sit_def := {"interaction": "SIT", "footprint": {"w": 1, "h": 2}, "interactionSpots": [{"dx": 1, "dy": 0, "facing": "W"}]}
	var wide_want := [[Vector2i(3, 2), "W"], [Vector2i(3, 3), "N"], [Vector2i(1, 3), "E"], [Vector2i(2, 3), "N"]]
	var open_want := [[Vector2i(3, 2), "W"], [Vector2i(2, 3), "N"], [Vector2i(3, 2), "W"], [Vector2i(2, 3), "N"]]
	var read_ok := true
	for r in 4:
		var pl := {"furnitureId": "bookshelf_wide", "pos": {"x": 2, "y": 2}, "rotation": r}
		ws = AsaSpots.world_spots(pl, wide_def, {})
		if ws.size() != 1 or ws[0]["tile"] != wide_want[r][0] or ws[0]["facing"] != wide_want[r][1]:
			read_ok = false
			print("  wide r%d got %s want %s %s" % [r, ws, wide_want[r][0], wide_want[r][1]])
		var rect := Iso.footprint_rect(Vector2i(2, 2), Vector2i(1, 2), r)
		if rect.has_point(ws[0]["tile"]) or not rect.has_point(ws[0]["tile"] + AsaFacing.vec(ws[0]["facing"])):
			read_ok = false
			print("  wide r%d not adjacent: tile %s facing %s rect %s" % [r, ws[0]["tile"], ws[0]["facing"], rect])
		if ws[0]["tile"].x + ws[0]["tile"].y < 4:  # min footprint sum at (2,2)
			read_ok = false
			print("  wide r%d still behind (sum %d)" % [r, ws[0]["tile"].x + ws[0]["tile"].y])
		ws = AsaSpots.world_spots({"furnitureId": "bookshelf_open", "pos": {"x": 2, "y": 2}, "rotation": r}, open_def, {})
		if ws.size() != 1 or ws[0]["tile"] != open_want[r][0] or ws[0]["facing"] != open_want[r][1]:
			read_ok = false
			print("  open r%d got %s want %s %s" % [r, ws, open_want[r][0], open_want[r][1]])
	t.check(read_ok, "READ: bookshelf_wide/open at (2,2) stand in front at r0-r3, facing the shelf")
	ws = AsaSpots.world_spots({"furnitureId": "sofa_x", "pos": {"x": 2, "y": 2}, "rotation": 3}, sit_def, {})
	t.check(ws.size() == 1 and ws[0]["tile"] == Vector2i(2, 1) and ws[0]["facing"] == "S", "SIT 1x2 r3 is not remapped (stays (2,1) S)")
	ws = AsaSpots.world_spots({"furnitureId": "bed_double_lavender", "pos": {"x": 2, "y": 2}, "rotation": 3}, {},
		{"interaction": "SLEEP", "footprint": [2, 2], "spots": [{"dx": 0, "dy": 2, "facing": "N", "pose": "SLEEP"}]})
	t.check(ws.size() == 1 and ws[0]["tile"] == Vector2i(4, 3) and ws[0]["facing"] == "W", "manifest spots: double bed rot3 at (2,2) -> (4,3) facing W, got %s" % str(ws))
	# facing selection from movement
	t.check(AsaFacing.from_vector(Vector2(1, 0)) == "E" and AsaFacing.from_vector(Vector2(0, 1)) == "S" and AsaFacing.from_vector(Vector2(-1, 0)) == "W" and AsaFacing.from_vector(Vector2(0, -1)) == "N",
		"movement +x/+y/-x/-y -> E/S/W/N (ADR-014)")
	t.check(AsaFacing.from_vector(Vector2(0.7, -0.3)) == "E" and AsaFacing.from_vector(Vector2(0.2, -0.9)) == "N" and AsaFacing.from_vector(Vector2.ZERO, "W") == "W", "dominant axis wins; zero keeps fallback")
	t.check(AsaFacing.opposite("N") == "S" and AsaFacing.opposite("E") == "W" and AsaFacing.toward(Vector2i(2, 2), Vector2i(2, 1)) == "N", "opposite / toward")
	t.check(AsaFacing.SCREEN["E"] == "SE" and AsaFacing.SCREEN["N"] == "NE", "screen mapping E=SE, S=SW, W=NW, N=NE")
