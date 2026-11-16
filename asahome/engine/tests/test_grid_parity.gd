## Runs asahome/contract/fixtures/home_grid_parity_v1.json against HomeGridRules.
## The Kotlin twin (HomeGridParityTest) runs the same file against the authoritative HomeGrid.
extends RefCounted

const FIXTURE := "../contract/fixtures/home_grid_parity_v1.json"

func run(t) -> void:
	var path := ProjectSettings.globalize_path("res://").path_join(FIXTURE).simplify_path()
	var text := FileAccess.get_file_as_string(path)
	t.check(text != "", "fixture readable at %s" % path)
	if text == "":
		return
	var doc: Dictionary = JSON.parse_string(text)
	var catalog := {}
	for d in doc["catalog"]:
		catalog[d["furnitureId"]] = d
	var rooms := {}
	for r in doc["rooms"]:
		rooms[r["roomId"]] = r
	var n := 0
	var bad := []
	for c in doc["checks"]:
		var cand: Dictionary = c["candidate"]
		var res := HomeGridRules.check(rooms[c["roomId"]], cand, catalog[cand["furnitureId"]], c["others"], catalog)
		var e: Dictionary = c["expect"]
		var want_detail := "" if e.get("detail") == null else str(e["detail"])
		var good: bool = res["ok"] == bool(e["accepted"]) and (res["ok"] or (res["reason"] == e["reason"] and res["detail"] == want_detail))
		if c.has("warnings"):
			good = good and HomeGridRules.warnings(rooms[c["roomId"]], cand, c["others"], catalog) == c["warnings"]
		if c.has("unreachable"):
			good = good and HomeGridRules.unreachable_spots(rooms[c["roomId"]], cand, c["others"], catalog) == c["unreachable"]
		if not good:
			bad.append("%s -> %s" % [c["name"], res])
		n += 1
	t.check(bad.is_empty(), "parity checks %d/%d %s" % [n - bad.size(), n, bad])
	var cells_bad := []
	for c in doc["cells"]:
		var def: Dictionary = catalog[c["furnitureId"]]
		var got := HomeGridRules.cells(Iso.parse_grid(c["pos"]), int(c["rotation"]), def)
		var want: Array[Vector2i] = []
		for xy in c["expect"]:
			want.append(Vector2i(int(xy[0]), int(xy[1])))
		var sz := HomeGridRules.rotated_size(def, int(c["rotation"]))
		if got != want or sz != Vector2i(int(c["size"][0]), int(c["size"][1])):
			cells_bad.append(c)
	t.check(cells_bad.is_empty(), "parity cells %d/%d" % [doc["cells"].size() - cells_bad.size(), doc["cells"].size()])
	var ro_bad := []
	for c in doc["rotateOffset"]:
		var got := HomeGridRules.rotate_offset(int(c["dx"]), int(c["dy"]), int(c["w"]), int(c["h"]), int(c["rotation"]))
		if got != Vector2i(int(c["expect"][0]), int(c["expect"][1])):
			ro_bad.append([c, got])
	t.check(ro_bad.is_empty(), "parity rotateOffset %d/%d %s" % [doc["rotateOffset"].size() - ro_bad.size(), doc["rotateOffset"].size(), ro_bad])
	var rf_bad := []
	for c in doc["rotateFacing"]:
		if HomeGridRules.rotate_facing(c["facing"], int(c["rotation"])) != c["expect"]:
			rf_bad.append(c)
	t.check(rf_bad.is_empty(), "parity rotateFacing %d/%d" % [doc["rotateFacing"].size() - rf_bad.size(), doc["rotateFacing"].size()])
	var ic_bad := []
	for c in doc["interactionCells"]:
		var def: Dictionary = catalog[c["furnitureId"]]
		var got := HomeGridRules.interaction_cells({"pos": c["pos"], "rotation": c["rotation"]}, def)
		var want := []
		for w in c["expect"]:
			want.append({"cell": Vector2i(int(w["x"]), int(w["y"])), "facing": w["facing"]})
		if got != want:
			ic_bad.append([c, got])
	t.check(ic_bad.is_empty(), "parity interactionCells %d/%d %s" % [doc["interactionCells"].size() - ic_bad.size(), doc["interactionCells"].size(), ic_bad])
