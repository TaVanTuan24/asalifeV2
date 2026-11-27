## Demo scene.load payloads (contract v1 shape) for desktop runs without a host, previews and tests.
## Uses Agent 02 manifest ids; renders as placeholders when the manifest is absent.
class_name DemoScene
extends RefCounted

static func _def(id: String, w: int, h: int, layer := "FLOOR", walkable := false) -> Dictionary:
	return {"furnitureId": id, "footprint": {"w": w, "h": h}, "rotations": [0, 1, 2, 3] if layer != "WALL" else [0, 1],
		"layer": layer, "spriteKey": id, "anchor": {"x": 0, "y": 0}, "walkable": walkable, "interactionSpots": []}

static func _pl(id: String, fid: String, x: int, y: int, rot := 0, layer := "FLOOR", parent := "", room := "main") -> Dictionary:
	var p := {"placementId": id, "furnitureId": fid, "roomId": room, "pos": {"x": x, "y": y}, "rotation": rot, "layer": layer}
	if parent != "":
		p["parentId"] = parent
	return p

static func catalog() -> Array:
	return [
		_def("bed_single_pink", 2, 1), _def("desk_wood", 1, 2), _def("chair_desk_lavender", 1, 1),
		_def("sofa_pink", 1, 2), _def("table_coffee_wood", 1, 1), _def("lamp_round_floor", 1, 1),
		_def("plant_potted", 1, 1), _def("bookshelf_wide", 1, 2), _def("rug_round_pink", 2, 2, "FLOOR", true),
		_def("rug_doormat", 1, 1, "FLOOR", true), _def("laptop", 1, 1, "SURFACE"), _def("plant_small_a", 1, 1, "SURFACE"),
		_def("window_curtain_pink", 2, 1, "WALL"), _def("painting_sakura", 1, 1, "WALL"), _def("clock_round", 1, 1, "WALL"),
		_def("teddy_bear", 1, 1), _def("table_round_wood", 2, 2), _def("armchair_peach", 1, 1),
	]


## In-room shop rows (same shape as Kotlin `scene.load.shop`).
static func shop(coins := 1250) -> Array:
	return [
		{"furnitureId": "plant_small_a", "name": "Chậu cây nhỏ", "category": "PLANT", "price": 30, "owned": 0, "stored": 0, "unlocked": true, "canBuy": coins >= 30},
		{"furnitureId": "rug_doormat", "name": "Thảm chùi chân", "category": "RUG", "price": 30, "owned": 0, "stored": 0, "unlocked": true, "canBuy": coins >= 30},
		{"furnitureId": "lamp_round_table", "name": "Đèn bàn tròn", "category": "LIGHT", "price": 50, "owned": 0, "stored": 0, "unlocked": true, "canBuy": coins >= 50},
		{"furnitureId": "bed_single_pink", "name": "Giường đơn hồng", "category": "BED", "price": 300, "owned": 1, "stored": 0, "unlocked": true, "canBuy": coins >= 300},
		{"furnitureId": "sofa_corner_peach", "name": "Sofa góc đào", "category": "SEATING", "price": 600, "owned": 0, "stored": 0, "unlocked": false, "canBuy": false, "reason": "tier_too_low"},
	]

static func _room(id: String, w: int, h: int, wall: String, floor: String, doors: Array, blocked := [], name := "") -> Dictionary:
	var d := []
	for g in doors: d.append({"x": g[0], "y": g[1]})
	var b := []
	for g in blocked: b.append({"x": g[0], "y": g[1]})
	return {"roomId": id, "name": (name if name != "" else id), "size": {"w": w, "h": h}, "wallStyleId": wall, "floorStyleId": floor, "doors": d, "blocked": b}

## Catalog room starter_main (Agent 06 catalog @77d2d39 / manifest @b8822ea): 6x6, door (0,4).
static func starter(revision := 7) -> Dictionary:
	var r := "starter_main"
	return {
		"houseId": "starter_room", "revision": revision, "activeRoomId": r,
		"rooms": [_room(r, 6, 6, "wall_dots_pink", "floor_wood_cream", [[0, 4]], [], "Phòng chính")],
		"catalog": catalog(),
		"shop": shop(),
		"placements": [
			_pl("p-bed", "bed_single_pink", 1, 0, 0, "FLOOR", "", r),
			_pl("p-desk", "desk_wood", 4, 0, 0, "FLOOR", "", r),
			_pl("p-laptop", "laptop", 4, 0, 0, "SURFACE", "p-desk", r),
			_pl("p-chair", "chair_desk_lavender", 5, 1, 2, "FLOOR", "", r),
			_pl("p-shelf", "bookshelf_wide", 0, 1, 0, "FLOOR", "", r),   # wave 1: against the left wall, not mid-room
			_pl("p-rug", "rug_round_pink", 2, 3, 0, "FLOOR", "", r),
			_pl("p-sofa", "sofa_pink", 1, 3, 0, "FLOOR", "", r),
			_pl("p-coffee", "table_coffee_wood", 3, 3, 0, "FLOOR", "", r),
			_pl("p-plant-s", "plant_small_a", 3, 3, 0, "SURFACE", "p-coffee", r),
			_pl("p-lamp", "lamp_round_floor", 0, 0, 0, "FLOOR", "", r),
			_pl("p-plant", "plant_potted", 5, 5, 0, "FLOOR", "", r),
			_pl("p-teddy", "teddy_bear", 3, 1, 1, "FLOOR", "", r),
			_pl("p-mat", "rug_doormat", 0, 4, 0, "FLOOR", "", r),
			_pl("p-window", "window_curtain_pink", 1, 0, 0, "WALL", "", r),
			_pl("p-paint", "painting_sakura", 0, 2, 1, "WALL", "", r),
			_pl("p-clock", "clock_round", 4, 0, 0, "WALL", "", r),
		],
		"asa": {"outfit": "DEFAULT", "roomId": r, "pos": {"x": 2, "y": 2}, "facing": "S"},
	}

## Same room after project expand_room:starter_main (6x6 -> 8x8, grows along +x/+y; door kept).
static func expanded(revision := 9) -> Dictionary:
	var p := starter(revision)
	p["rooms"] = [_room("starter_main", 8, 8, "wall_stripe_mint", "floor_tile_mint", [[0, 4]])]
	p["placements"].append(_pl("p-round", "table_round_wood", 6, 5, 0, "FLOOR", "", "starter_main"))
	p["placements"].append(_pl("p-arm", "armchair_peach", 6, 7, 3, "FLOOR", "", "starter_main"))
	return p

## dream_villa: villa_living 16x12 (blocked (8,4),(8,8), doors (0,9),(0,10)) + villa_bedroom 12x10.
static func villa(revision := 30) -> Dictionary:
	var lv := "villa_living"
	var bd := "villa_bedroom"
	return {
		"houseId": "dream_villa", "revision": revision, "activeRoomId": lv,
		"rooms": [_room(lv, 16, 12, "wall_stars_lavender", "floor_marble_lavender", [[0, 9], [0, 10]], [[8, 4], [8, 8]], "Đại sảnh"),
			_room(bd, 12, 10, "wall_stars_lavender", "floor_marble_lavender", [[0, 2]], [], "Phòng ngủ chính")],
		"catalog": catalog(),
		"shop": shop(),
		"placements": [
			_pl("v-sofa", "sofa_pink", 3, 3, 0, "FLOOR", "", lv),
			_pl("v-rug", "rug_round_pink", 4, 3, 0, "FLOOR", "", lv),
			_pl("v-coffee", "table_coffee_wood", 5, 4, 0, "FLOOR", "", lv),
			_pl("v-round", "table_round_wood", 11, 6, 0, "FLOOR", "", lv),
			_pl("v-arm", "armchair_peach", 13, 6, 2, "FLOOR", "", lv),
			_pl("v-shelf", "bookshelf_wide", 15, 1, 2, "FLOOR", "", lv),
			_pl("v-plant", "plant_potted", 0, 0, 0, "FLOOR", "", lv),
			_pl("v-lamp", "lamp_round_floor", 15, 11, 0, "FLOOR", "", lv),
			_pl("v-window", "window_curtain_pink", 6, 0, 0, "WALL", "", lv),
			_pl("v-window2", "window_curtain_pink", 0, 4, 1, "WALL", "", lv),
			_pl("v-bed", "bed_single_pink", 1, 0, 0, "FLOOR", "", bd),
		],
		"asa": {"outfit": "DEFAULT", "roomId": lv, "pos": {"x": 7, "y": 6}, "facing": "S"},
	}

## townhouse: town_living 12x10 (blocked (6,5), door (0,8)); catalog styles.
static func town(revision := 20) -> Dictionary:
	var r := "town_living"
	return {
		"houseId": "townhouse", "revision": revision, "activeRoomId": r,
		"rooms": [_room(r, 12, 10, "wall_brick_peach", "floor_wood_honey", [[0, 8]], [[6, 5]], "Phòng khách")],
		"catalog": catalog(),
		"shop": shop(),
		"placements": [
			_pl("t-sofa", "sofa_pink", 2, 4, 0, "FLOOR", "", r),
			_pl("t-rug", "rug_round_pink", 4, 4, 0, "FLOOR", "", r),
			_pl("t-coffee", "table_coffee_wood", 5, 5, 0, "FLOOR", "", r),
			_pl("t-arm", "armchair_peach", 8, 4, 2, "FLOOR", "", r),
			_pl("t-shelf", "bookshelf_wide", 10, 0, 2, "FLOOR", "", r),
			_pl("t-plant", "plant_potted", 11, 9, 0, "FLOOR", "", r),
			_pl("t-lamp", "lamp_round_floor", 1, 0, 0, "FLOOR", "", r),
			_pl("t-window", "window_curtain_pink", 4, 0, 0, "WALL", "", r),
			_pl("t-window2", "window_curtain_pink", 0, 3, 1, "WALL", "", r),
		],
		"asa": {"outfit": "DEFAULT", "roomId": r, "pos": {"x": 5, "y": 5}, "facing": "S"},
	}
