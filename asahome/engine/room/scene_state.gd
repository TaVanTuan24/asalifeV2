## Engine-side view model of scene.load / scene.patch (contract §4). Never persisted.
## Only AsaHomeMain mutates it, and only from host messages (Kotlin is authoritative).
class_name HomeSceneState
extends RefCounted

const OK_ := "ok"
const STALE := "stale"
const INVALID := "invalid_payload"

var loaded := false
var house_id := ""
var revision := -1
var active_room_id := ""
var rooms := {}        # roomId -> RoomDef (Dictionary, raw)
var room_order: Array[String] = []
var catalog := {}      # furnitureId -> FurnitureDef
var placements := {}   # placementId -> PlacementDto
var asa := {}

func apply_load(p: Dictionary) -> String:
	if typeof(p.get("rooms")) != TYPE_ARRAY or typeof(p.get("placements", [])) != TYPE_ARRAY \
			or typeof(p.get("catalog", [])) != TYPE_ARRAY or not p.has("revision"):
		return INVALID
	var new_rooms := {}
	var order: Array[String] = []
	for r in p["rooms"]:
		if typeof(r) != TYPE_DICTIONARY or typeof(r.get("roomId")) != TYPE_STRING:
			return INVALID
		new_rooms[r["roomId"]] = r
		order.append(r["roomId"])
	if order.is_empty():
		return INVALID
	var new_catalog := {}
	for d in p.get("catalog", []):
		if typeof(d) == TYPE_DICTIONARY and typeof(d.get("furnitureId")) == TYPE_STRING:
			new_catalog[d["furnitureId"]] = d
	var new_placements := {}
	for pl in p.get("placements", []):
		if not _valid_placement(pl):
			return INVALID
		new_placements[pl["placementId"]] = pl
	loaded = true
	house_id = str(p.get("houseId", ""))
	revision = int(p["revision"])
	rooms = new_rooms
	room_order = order
	catalog = new_catalog
	placements = new_placements
	active_room_id = str(p.get("activeRoomId", order[0]))
	if not rooms.has(active_room_id):
		active_room_id = order[0]
	asa = p.get("asa", {}) if typeof(p.get("asa", {})) == TYPE_DICTIONARY else {}
	return OK_

## Applies only if revision == local + 1 (contract §4), else STALE -> caller sends request.resync.
func apply_patch(p: Dictionary) -> String:
	if not loaded or not p.has("revision"):
		return STALE if not loaded else INVALID
	var rev := int(p["revision"])
	if rev != revision + 1:
		return STALE
	var ups = p.get("upserts", [])
	var rems = p.get("removals", [])
	if typeof(ups) != TYPE_ARRAY or typeof(rems) != TYPE_ARRAY:
		return INVALID
	for pl in ups:
		if not _valid_placement(pl):
			return INVALID
	for id in rems:
		placements.erase(str(id))
	for pl in ups:
		placements[pl["placementId"]] = pl
	revision = rev
	return OK_

func active_room() -> Dictionary:
	return rooms.get(active_room_id, {})

func placements_in_room(room_id: String) -> Array:
	var out := []
	for id in placements:
		var pl: Dictionary = placements[id]
		if str(pl.get("roomId", "")) == room_id:
			out.append(pl)
	return out

static func _valid_placement(pl) -> bool:
	return typeof(pl) == TYPE_DICTIONARY and typeof(pl.get("placementId")) == TYPE_STRING \
		and typeof(pl.get("furnitureId")) == TYPE_STRING and pl.has("pos")
