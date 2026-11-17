## Room "Ấm cúng" score and collection progress from a scene snapshot.
## Pure functions — no node, no art. 0–100, plus a Vietnamese (or English) tier label.
class_name RoomComfort
extends RefCounted

const PREFIX := {
	"bed_": "BED", "sofa_": "SEATING", "chair_": "SEATING", "armchair_": "SEATING",
	"stool_": "SEATING", "desk_": "DESK", "table_": "TABLE", "plant_": "PLANT",
	"lamp_": "LIGHT", "rug_": "RUG", "bookshelf_": "STORAGE", "shelf_": "STORAGE",
	"teddy_": "DECOR", "clock_": "DECOR", "painting_": "DECOR", "laptop_": "SURFACE",
	"window_": "WINDOW",
}

static func category_of(furniture_id: String, def: Dictionary = {}) -> String:
	var raw := str(def.get("category", def.get("layer", ""))).to_upper()
	if raw in ["BED", "SEATING", "PLANT", "LIGHT", "RUG", "DECOR", "STORAGE", "DESK", "TABLE", "SURFACE", "WINDOW", "FLOOR", "WALL"]:
		if raw in ["FLOOR", "WALL"]:
			pass
		else:
			return raw
	for p in PREFIX:
		if furniture_id.begins_with(p):
			return PREFIX[p]
	return "OTHER"

## Returns {score, tier, placed, unique, catalog, owned, cats, hasBed, hasSeat, hasPlant, hasLight, hasRug}.
static func evaluate(catalog: Array, placements: Array, shop: Array = [], room_id := "") -> Dictionary:
	var cat_ids := {}
	for d in catalog:
		if typeof(d) == TYPE_DICTIONARY and str(d.get("furnitureId", "")) != "":
			cat_ids[str(d["furnitureId"])] = d
	var placed := 0
	var unique := {}
	var cats := {}
	for pl in placements:
		if typeof(pl) != TYPE_DICTIONARY:
			continue
		if room_id != "" and str(pl.get("roomId", "")) != room_id and str(pl.get("room", "")) != room_id:
			continue
		var layer := str(pl.get("layer", "FLOOR"))
		if layer == "WALL":
			continue
		var fid := str(pl.get("furnitureId", ""))
		if fid == "":
			continue
		placed += 1
		unique[fid] = true
		var def: Dictionary = cat_ids.get(fid, {})
		cats[category_of(fid, def)] = true
	var owned := unique.duplicate()
	for row in shop:
		if typeof(row) != TYPE_DICTIONARY:
			continue
		var fid := str(row.get("furnitureId", ""))
		var have := int(row.get("owned", 0)) + int(row.get("stored", 0))
		if fid != "" and have > 0:
			owned[fid] = true
	# Tuned so a furnished starter lands in the cozy band (~60–80), not a perfect 100.
	# Perfect still wants a fuller, more collected room.
	var score := 8
	if placed > 0:
		score += mini(placed, 20)
	const CORE := ["BED", "SEATING", "PLANT", "LIGHT", "RUG"]
	var core_n := 0
	for c in CORE:
		if cats.has(c):
			core_n += 1
			score += 6
	if cats.has("DESK") or cats.has("TABLE") or cats.has("STORAGE"):
		score += 4
	if cats.has("DECOR"):
		score += 4
	if core_n >= 4:
		score += 6
	if core_n >= 5:
		score += 6
	if unique.size() >= 8:
		score += 4
	if unique.size() >= 14:
		score += 6
	var ratio := float(owned.size()) / float(maxi(cat_ids.size(), 1))
	if ratio >= 0.60:
		score += 5
	if ratio >= 0.85:
		score += 8
	score = clampi(score, 0, 100)
	return {
		"score": score,
		"tier": tier_of(score, false),
		"tierEn": tier_of(score, true),
		"placed": placed,
		"unique": unique.size(),
		"catalog": maxi(cat_ids.size(), 1),
		"owned": owned.size(),
		"cats": cats,
		"hasBed": cats.has("BED"),
		"hasSeat": cats.has("SEATING"),
		"hasPlant": cats.has("PLANT"),
		"hasLight": cats.has("LIGHT"),
		"hasRug": cats.has("RUG"),
	}

static func tier_of(score: int, english := false) -> String:
	if score >= 90:
		return "Perfect" if english else "Hoàn hảo"
	if score >= 70:
		return "Cozy" if english else "Rất ấm cúng"
	if score >= 45:
		return "Warm" if english else "Ấm cúng"
	if score >= 20:
		return "Getting there" if english else "Bắt đầu ấm"
	return "Bare" if english else "Sơ khai"

static func status_of(anim: String, slot: String, english := false) -> String:
	var st := anim.to_lower()
	var sl := slot.to_upper()
	# Prefer the live clip so a mid-walk or mid-read night does not claim she is already asleep.
	if english:
		if st == "sleep":
			return "Asa is sleeping"
		if st == "read":
			return "Asa is reading"
		if st == "work":
			return "Asa is working"
		if st == "sit":
			return "Asa is relaxing"
		if sl in ["SLEEP", "REST_NIGHT", "MEAL_NAP"]:
			return "Asa is sleeping"
		if sl == "READ":
			return "Asa is reading"
		if sl in ["WORK"]:
			return "Asa is working"
		if sl in ["SIT", "EVENING", "REST_DAY"]:
			return "Asa is relaxing"
		if sl in ["MEAL_EAT"]:
			return "Asa is on a break"
		if sl in ["WAKE"]:
			return "Asa just woke up"
		if sl in ["HEALTH"]:
			return "Asa is resting"
		return "Asa is home"
	if st == "sleep":
		return "Asa đang ngủ"
	if st == "read":
		return "Asa đang đọc sách"
	if st == "work":
		return "Asa đang làm việc"
	if st == "sit":
		return "Asa đang nghỉ ngơi"
	if sl in ["SLEEP", "REST_NIGHT", "MEAL_NAP"]:
		return "Asa đang ngủ"
	if sl == "READ":
		return "Asa đang đọc sách"
	if sl in ["WORK"]:
		return "Asa đang làm việc"
	if sl in ["SIT", "EVENING", "REST_DAY"]:
		return "Asa đang nghỉ ngơi"
	if sl in ["MEAL_EAT"]:
		return "Asa đang nghỉ ăn"
	if sl in ["WAKE"]:
		return "Asa mới thức dậy"
	if sl in ["HEALTH"]:
		return "Asa đang chăm sức khoẻ"
	return "Asa đang ở nhà"
