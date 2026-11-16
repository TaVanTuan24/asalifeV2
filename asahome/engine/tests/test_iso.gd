extends RefCounted

func run(t) -> void:
	t.check(Iso.grid_to_local(Vector2(0, 0)) == Vector2(0, 0), "P(0,0) is origin")
	t.check(Iso.grid_to_local(Vector2(1, 0)) == Vector2(64, 32), "P(1,0) = (64,32)")
	t.check(Iso.grid_to_local(Vector2(0, 1)) == Vector2(-64, 32), "P(0,1) = (-64,32)")
	t.check(Iso.grid_to_local(Vector2(3, 2)) == Vector2(64, 160), "P(3,2) = (64,160)")
	t.check(Iso.tile_center(Vector2i(0, 0)) == Vector2(0, 32), "tile (0,0) centre = (0,32)")
	var ok := true
	for y in range(-3, 15):
		for x in range(-3, 15):
			var g := Vector2(x + 0.37, y + 0.81)
			if Iso.local_to_grid(Iso.grid_to_local(g)).distance_to(g) > 0.0001:
				ok = false
			if Iso.local_to_tile(Iso.tile_center(Vector2i(x, y))) != Vector2i(x, y):
				ok = false
	t.check(ok, "grid<->local round trip and centre picking on 18x18 tiles incl. negatives")
	# points just inside each diamond corner pick that tile
	var d := Iso.tile_diamond(Vector2i(4, 5))
	var c := Iso.tile_center(Vector2i(4, 5))
	var corners_ok := true
	for p in d:
		if Iso.local_to_tile(p.lerp(c, 0.02)) != Vector2i(4, 5):
			corners_ok = false
	t.check(corners_ok, "near-corner points pick the right tile")
	t.check(Iso.local_to_tile(Vector2(0, -1)) == Vector2i(-1, -1), "point above the room picks (-1,-1)")
	t.check(Iso.rotated_footprint(Vector2i(2, 1), 0) == Vector2i(2, 1), "rot0 keeps footprint")
	t.check(Iso.rotated_footprint(Vector2i(2, 1), 1) == Vector2i(1, 2), "rot1 swaps footprint")
	t.check(Iso.rotated_footprint(Vector2i(2, 1), 3) == Vector2i(1, 2), "rot3 swaps footprint")
	t.check(Iso.footprint_rect(Vector2i(3, 4), Vector2i(3, 1), 1) == Rect2i(3, 4, 1, 3), "footprint rect anchored at min corner")
	var b := Iso.room_bounds(Vector2i(8, 6))
	t.check(b == Rect2(-384, -176, 896, 624), "room bounds 8x6 = %s" % str(b))
	t.check(Iso.facing_vector("E") == Vector2i(1, 0) and Iso.facing_vector("N") == Vector2i(0, -1), "facing E=+x N=-y")
	t.check(Iso.parse_grid({"x": 2, "y": 5}) == Vector2i(2, 5) and Iso.parse_grid([7, 1]) == Vector2i(7, 1), "parse GridPos dict and array")
	t.check(Iso.parse_size({"w": 12, "h": 10}) == Vector2i(12, 10), "parse size dict")
