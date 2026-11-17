## Contract-v1 scene.load payloads with real interaction data (FurnitureDef.interaction +
## interactionSpots, as Kotlin sends them; spots copied from Agent 02 manifest @b8822ea).
class_name AsaFixtures
extends RefCounted

static func def(id: String, w: int, h: int, interaction = null, spots := [], walkable := false, layer := "FLOOR") -> Dictionary:
	return {"furnitureId": id, "footprint": {"w": w, "h": h}, "rotations": [0, 1, 2, 3], "layer": layer,
		"spriteKey": id, "anchor": {"x": 0, "y": 0}, "walkable": walkable, "interaction": interaction,
		"interactionSpots": spots}

static func catalog() -> Array:
	return [
		def("bed_single_pink", 2, 1, "SLEEP", [{"dx": 0, "dy": 1, "facing": "N"}]),
		def("bed_double_lavender", 2, 2, "SLEEP", [{"dx": 0, "dy": 2, "facing": "N"}]),
		def("sofa_pink", 1, 2, "SIT", [{"dx": 1, "dy": 0, "facing": "W"}]),
		def("armchair_peach", 1, 1, "SIT", [{"dx": 1, "dy": 0, "facing": "W"}]),
		def("bookshelf_wide", 1, 2, "READ", [{"dx": 1, "dy": 0, "facing": "W"}]),
		def("table_coffee_wood", 1, 1),
		def("table_round_wood", 2, 2),
		def("plant_potted", 1, 1),
		def("rug_round_pink", 2, 2, null, [], true),
		def("rug_doormat", 1, 1, null, [], true),
	]

static func pl(id: String, fid: String, x: int, y: int, rot := 0, room := "home_main") -> Dictionary:
	return {"placementId": id, "furnitureId": fid, "roomId": room, "pos": {"x": x, "y": y}, "rotation": rot, "layer": "FLOOR"}

static func room(id: String, w: int, h: int, doors := [], blocked := []) -> Dictionary:
	var d := []
	for g in doors: d.append({"x": g[0], "y": g[1]})
	var b := []
	for g in blocked: b.append({"x": g[0], "y": g[1]})
	return {"roomId": id, "size": {"w": w, "h": h}, "wallStyleId": "wall_dots_pink", "floorStyleId": "floor_wood_cream", "doors": d, "blocked": b}

## 8x8 test room:
##   bed 2x1 at (1,0) rot0  -> spot (1,1) facing N, seat (1,0)
##   sofa 1x2 at (0,4) rot0 -> spot (1,4) facing W, seat (0,4)
##   bookshelf 1x2 at (7,2) rot2 -> covers (7,2),(7,3); spot (6,3) facing E
##   rug 2x2 at (3,3) walkable, table 2x2 at (4,6), plant (6,0)
static func home(revision := 1, placements_extra := []) -> Dictionary:
	var r := "home_main"
	var pls := [
		pl("p-bed", "bed_single_pink", 1, 0, 0, r),
		pl("p-sofa", "sofa_pink", 0, 4, 0, r),
		pl("p-shelf", "bookshelf_wide", 7, 2, 2, r),
		pl("p-rug", "rug_round_pink", 3, 3, 0, r),
		pl("p-table", "table_round_wood", 4, 6, 0, r),
		pl("p-plant", "plant_potted", 6, 0, 0, r),
	]
	pls.append_array(placements_extra)
	return {"houseId": "test_house", "revision": revision, "activeRoomId": r,
		"rooms": [room(r, 8, 8, [[0, 6]])], "catalog": catalog(), "placements": pls,
		"asa": {"outfit": "DEFAULT", "roomId": r, "pos": {"x": 3, "y": 2}, "facing": "S"}}
