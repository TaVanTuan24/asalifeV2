extends RefCounted

func run(t) -> void:
	var s := HomeSceneState.new()
	t.check(s.apply_patch({"revision": 1, "upserts": [], "removals": []}) == HomeSceneState.STALE, "patch before load -> stale (resync)")
	t.check(s.apply_load({"houseId": "h", "revision": 3}) == HomeSceneState.INVALID, "load without rooms rejected")
	t.check(not s.loaded, "rejected load leaves state empty")
	var p := DemoScene.starter(7)
	t.check(s.apply_load(p) == HomeSceneState.OK_, "starter scene.load accepted")
	t.check(s.revision == 7 and s.house_id == "starter_room" and s.active_room_id == "starter_main", "load sets revision/house/active room")
	t.check(s.placements.size() == p["placements"].size(), "all %d placements stored" % p["placements"].size())
	t.check(s.catalog.has("bed_single_pink"), "catalog indexed by furnitureId")
	t.check(s.apply_patch({"revision": 9, "upserts": [], "removals": []}) == HomeSceneState.STALE and s.revision == 7, "gap revision 9 after 7 -> stale, unchanged")
	t.check(s.apply_patch({"revision": 7, "upserts": [], "removals": ["p-bed"]}) == HomeSceneState.STALE and s.placements.has("p-bed"), "duplicate revision 7 -> stale, unchanged")
	var moved := {"placementId": "p-bed", "furnitureId": "bed_single_pink", "roomId": "starter_main", "pos": {"x": 2, "y": 5}, "rotation": 0, "layer": "FLOOR"}
	t.check(s.apply_patch({"revision": 8, "upserts": [moved], "removals": ["p-clock"]}) == HomeSceneState.OK_, "revision 8 patch applied")
	t.check(s.revision == 8 and s.placements["p-bed"]["pos"]["y"] == 5 and not s.placements.has("p-clock"), "upsert moved bed, removal dropped clock")
	t.check(s.apply_patch({"revision": 9, "upserts": [{"placementId": "x"}], "removals": []}) == HomeSceneState.INVALID and s.revision == 8, "malformed upsert -> invalid, revision unchanged")
	var p2 := DemoScene.starter(2)
	p2["activeRoomId"] = "nope"
	t.check(s.apply_load(p2) == HomeSceneState.OK_ and s.revision == 2 and s.active_room_id == "starter_main", "scene.load replaces state (lower revision ok), unknown active room falls back to first")
	var bad := DemoScene.starter(3)
	bad["placements"].append({"placementId": 5})
	t.check(s.apply_load(bad) == HomeSceneState.INVALID and s.revision == 2, "load with malformed placement rejected atomically")
