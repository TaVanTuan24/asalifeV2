## Furniture editor state machine (no nodes, headless-testable). Owned by FurnitureEditor.
## Kotlin is authoritative: the session NEVER mutates HomeSceneState. It builds request.place|move|remove,
## shows a pending state until the matching request.result (+ scene.patch) arrives, and reports rejections.
class_name FurnitureEditorSession
extends RefCounted

signal changed()

const MODE_PLACE := "place"
const MODE_MOVE := "move"
const RESULT_TIMEOUT_S := 6.0
const MAX_RETRIES := 1           # resend with the SAME operationId (idempotent, contract §6.1)

var state: HomeSceneState = null
## Callable(type: String, payload: Dictionary) -> String operationId (AsaHomeMain.send_request).
var sender: Callable
## Callable(furnitureId) -> Dictionary manifest entry (hasSurface, walkable, footprint ... fallbacks).
var meta_lookup: Callable

var enabled := false
var inventory := {}              # furnitureId -> available count (optional host data, edit.mode.inventory)
var has_inventory := false
var ghost := {}                  # {mode, furnitureId, placementId, pos:Vector2i, rotation, parentId, originPos, originRot}
var validation := {"ok": false, "reason": "", "detail": "", "unchanged": false, "warnings": []}
var pending := {}                # {operationId, type, payload, placementId, accepted, revision, age, retries}
var last_reject := {}            # {reason, detail}
var last_success := ""           # "place" | "move" | "remove" after an authoritative patch

func _init(p_state: HomeSceneState = null) -> void:
	state = p_state

# ---------------------------------------------------------------- data helpers

func room_def() -> Dictionary:
	return state.active_room() if state != null else {}

func room_id() -> String:
	return str(room_def().get("roomId", state.active_room_id if state != null else ""))

## Catalog FurnitureDef merged with manifest fields the v1 contract does not carry (hasSurface).
func def_for(fid: String) -> Dictionary:
	var d: Dictionary = state.catalog.get(fid, {}).duplicate() if state != null else {}
	var m: Dictionary = meta_lookup.call(fid) if meta_lookup.is_valid() else {}
	if d.is_empty() and m.is_empty():
		return {}
	for k in ["hasSurface", "walkable", "layer", "footprint", "rotations"]:
		if not d.has(k) and m.has(k) and m[k] != null:
			d[k] = m[k]
	if not d.has("interactionSpots") and m.has("spots"):
		d["interactionSpots"] = m["spots"]
	d["furnitureId"] = fid
	return d

func merged_catalog(extra_fids: Array = []) -> Dictionary:
	var c := {}
	for fid in state.catalog:
		c[fid] = def_for(str(fid))
	for fid in extra_fids:
		if not c.has(fid):
			c[fid] = def_for(str(fid))
	return c

func others() -> Array:
	return state.placements_in_room(room_id())

func children_of(placement_id: String) -> Array:
	var out := []
	for id in state.placements:
		if str(state.placements[id].get("parentId", "")) == placement_id:
			out.append(str(id))
	return out

func is_pending() -> bool:
	return not pending.is_empty()

func has_ghost() -> bool:
	return not ghost.is_empty()

func ghost_def() -> Dictionary:
	return def_for(str(ghost.get("furnitureId", ""))) if has_ghost() else {}

func ghost_layer() -> String:
	return HomeGridRules.layer_of(ghost_def())

func ghost_cells() -> Array[Vector2i]:
	if not has_ghost():
		return []
	return HomeGridRules.cells(ghost["pos"], ghost["rotation"], ghost_def())

# ---------------------------------------------------------------- mode

## edit.mode {enabled, pendingFurnitureId?, inventory?:[{furnitureId, available}]} (inventory = optional, additive)
func apply_edit_mode(p: Dictionary) -> void:
	if not bool(p.get("enabled", false)):
		exit()
		return
	enabled = true
	if p.has("inventory") and p["inventory"] is Array:
		set_inventory(p["inventory"])
	var fid := str(p.get("pendingFurnitureId", "")) if p.get("pendingFurnitureId") != null else ""
	if fid != "":
		begin_place(fid)
	changed.emit()

func set_inventory(items: Array) -> void:
	inventory.clear()
	has_inventory = true
	for it in items:
		if it is Dictionary and it.has("furnitureId"):
			inventory[str(it["furnitureId"])] = int(it.get("available", it.get("quantity", 0)))

func enter() -> void:
	enabled = true
	changed.emit()

func exit() -> void:
	enabled = false
	ghost = {}
	last_reject = {}
	# a request already sent stays authoritative on the Kotlin side; we just stop tracking its UI
	pending = {}
	changed.emit()

# ---------------------------------------------------------------- ghost lifecycle

## Ghost for an inventory item. `at` = preferred origin tile; (-1,-1) = first valid spot near the centre.
func begin_place(fid: String, at := Vector2i(-1, -1)) -> bool:
	if is_pending():
		return false
	var def := def_for(fid)
	if def.is_empty():
		last_reject = {"reason": "unknown_furniture", "detail": fid}
		changed.emit()
		return false
	enabled = true
	var rots := allowed_rotations(def)
	ghost = {"mode": MODE_PLACE, "furnitureId": fid, "placementId": "", "pos": Vector2i.ZERO,
		"rotation": rots[0] if not rots.is_empty() else 0, "parentId": "", "originPos": Vector2i(-1, -1), "originRot": -1}
	last_reject = {}
	if at.x >= 0:
		ghost["pos"] = at
	else:
		_auto_position()
	revalidate()
	return true

## Ghost for an existing placement (select / pick up). The authoritative node is untouched.
func begin_move(placement_id: String) -> bool:
	if is_pending() or not state.placements.has(placement_id):
		return false
	var pl: Dictionary = state.placements[placement_id]
	enabled = true
	var pos := HomeGridRules.pos_of(pl)
	var rot := int(pl.get("rotation", 0))
	ghost = {"mode": MODE_MOVE, "furnitureId": str(pl["furnitureId"]), "placementId": placement_id, "pos": pos,
		"rotation": rot, "parentId": str(pl.get("parentId", "")) if pl.get("parentId") != null else "",
		"originPos": pos, "originRot": rot}
	last_reject = {}
	revalidate()
	return true

func cancel() -> void:
	if is_pending():
		return
	ghost = {}
	last_reject = {}
	changed.emit()

func set_ghost_pos(pos: Vector2i) -> void:
	if not has_ghost() or is_pending():
		return
	if ghost["pos"] == pos:
		return
	ghost["pos"] = pos
	revalidate()

func set_ghost(pos: Vector2i, rotation: int) -> void:
	if not has_ghost() or is_pending():
		return
	ghost["pos"] = pos
	ghost["rotation"] = rotation
	revalidate()

static func allowed_rotations(def: Dictionary) -> Array:
	var out := []
	var layer := HomeGridRules.layer_of(def)
	for r in 4:
		if HomeGridRules.allows_rotation(def, r) and (layer != "WALL" or r <= 1):
			out.append(r)
	return out

func can_rotate() -> bool:
	return has_ghost() and not is_pending() and allowed_rotations(ghost_def()).size() > 1

## Next allowed rotation clockwise. WALL items (ADR-010) switch wall: (k,0) rot0 <-> (0,k) rot1.
func rotate() -> bool:
	if not can_rotate():
		return false
	var def := ghost_def()
	var rots := allowed_rotations(def)
	var cur := int(ghost["rotation"])
	var nxt := cur
	for i in range(1, 5):
		var r := (cur + i) % 4
		if rots.has(r):
			nxt = r
			break
	if HomeGridRules.layer_of(def) == "WALL":
		var p: Vector2i = ghost["pos"]
		var along := p.x if cur == 0 else p.y
		ghost["pos"] = Vector2i(along, 0) if nxt == 0 else Vector2i(0, along)
	ghost["rotation"] = nxt
	revalidate()
	return true

func _auto_position() -> void:
	var size := HomeGridRules.room_size(room_def())
	var def := ghost_def()
	var center := Vector2(size) * 0.5
	var best := Vector2i.ZERO
	var best_d := INF
	var found := false
	var wall := HomeGridRules.layer_of(def) == "WALL"
	for y in size.y:
		for x in size.x:
			var t := Vector2i(x, y)
			if wall and x != 0 and y != 0:
				continue
			var rot := int(ghost["rotation"])
			if wall:
				rot = 0 if y == 0 else 1
				if not allowed_rotations(def).has(rot):
					continue
			ghost["pos"] = t
			ghost["rotation"] = rot
			var v := _validate_raw()
			var d := (Vector2(t) + Vector2(0.5, 0.5)).distance_squared_to(center)
			if v["ok"] and d < best_d:
				best_d = d
				best = t
				found = true
	if found:
		ghost["pos"] = best
		if wall:
			ghost["rotation"] = 0 if best.y == 0 else 1
	else:
		ghost["pos"] = Vector2i(int(center.x), int(center.y)) if not wall else Vector2i(int(center.x), 0)
		if wall:
			ghost["rotation"] = 0 if allowed_rotations(def).has(0) else 1

# ---------------------------------------------------------------- validation (preview only)

## SURFACE parent under the ghost: a FLOOR placement with a surface whose cells contain the ghost cells.
func detect_parent() -> String:
	var def := ghost_def()
	var cs := HomeGridRules.cells(ghost["pos"], ghost["rotation"], def)
	var best := ""
	for o in others():
		var oid := str(o["placementId"])
		if oid == str(ghost.get("placementId", "")):
			continue
		var odef := def_for(str(o["furnitureId"]))
		if not HomeGridRules.has_surface(odef) or str(o.get("layer", HomeGridRules.layer_of(odef))) != "FLOOR":
			continue
		var pcs := {}
		for c in HomeGridRules.placement_cells(o, odef):
			pcs[c] = true
		var inside := not cs.is_empty()
		for c in cs:
			if not pcs.has(c):
				inside = false
				break
		if inside:
			return oid
		if best == "" and pcs.has(cs[0]):
			best = oid   # touches the origin tile; HomeGrid will say outside_parent
	return best

func candidate() -> Dictionary:
	var c := {"placementId": str(ghost.get("placementId", "")), "furnitureId": ghost["furnitureId"],
		"roomId": room_id(), "pos": {"x": ghost["pos"].x, "y": ghost["pos"].y}, "rotation": ghost["rotation"],
		"layer": ghost_layer()}
	if str(ghost.get("parentId", "")) != "":
		c["parentId"] = ghost["parentId"]
	return c

func _validate_raw() -> Dictionary:
	var def := ghost_def()
	var layer := HomeGridRules.layer_of(def)
	if ghost["mode"] == MODE_PLACE:
		ghost["parentId"] = detect_parent() if layer == "SURFACE" else ""
		if has_inventory and int(inventory.get(ghost["furnitureId"], 0)) <= 0:
			return HomeGridRules.reject("quantity_exceeded")
	else:
		if not state.placements.has(ghost["placementId"]):
			return HomeGridRules.reject("invalid_operation", "unknown_placement")
		if not children_of(ghost["placementId"]).is_empty():
			return HomeGridRules.reject("invalid_operation", "has_surface_items")
	var cat := merged_catalog([ghost["furnitureId"]])
	return HomeGridRules.check(room_def(), candidate(), def, others(), cat)

func revalidate() -> void:
	if not has_ghost():
		validation = {"ok": false, "reason": "", "detail": "", "unchanged": false, "warnings": []}
		changed.emit()
		return
	var v := _validate_raw()
	v["unchanged"] = ghost["mode"] == MODE_MOVE and ghost["pos"] == ghost["originPos"] and ghost["rotation"] == ghost["originRot"]
	v["warnings"] = HomeGridRules.warnings(room_def(), candidate(), others(), merged_catalog([ghost["furnitureId"]])) if v["ok"] else []
	validation = v
	changed.emit()

func can_confirm() -> bool:
	return enabled and has_ghost() and not is_pending() and bool(validation.get("ok", false)) and not bool(validation.get("unchanged", false))

func can_remove() -> bool:
	return enabled and has_ghost() and not is_pending() and ghost["mode"] == MODE_MOVE and state.placements.has(ghost["placementId"])

# ---------------------------------------------------------------- requests

func build_request() -> Dictionary:
	if ghost["mode"] == MODE_PLACE:
		var p := {"furnitureId": ghost["furnitureId"], "roomId": room_id(),
			"pos": {"x": ghost["pos"].x, "y": ghost["pos"].y}, "rotation": ghost["rotation"]}
		if str(ghost.get("parentId", "")) != "":
			p["parentId"] = ghost["parentId"]   # additive optional field (SURFACE parent, LayoutChange.Place.parentPlacementId)
		return {"type": "request.place", "payload": p}
	return {"type": "request.move", "payload": {"placementId": ghost["placementId"],
		"pos": {"x": ghost["pos"].x, "y": ghost["pos"].y}, "rotation": ghost["rotation"]}}

## Sends request.place / request.move. Returns operationId ("" when not allowed).
func confirm() -> String:
	if not can_confirm():
		return ""
	var r := build_request()
	return _send(r["type"], r["payload"], str(ghost.get("placementId", "")))

## request.remove for the selected placement (its SURFACE children go back to inventory too, ADR-012).
func remove_selected() -> String:
	if not can_remove():
		return ""
	return _send("request.remove", {"placementId": ghost["placementId"]}, ghost["placementId"])

func _send(type: String, payload: Dictionary, pid: String) -> String:
	var p := payload.duplicate(true)
	p["baseRevision"] = state.revision
	var op := str(sender.call(type, p)) if sender.is_valid() else ""
	if op == "":
		return ""
	p["operationId"] = op
	pending = {"operationId": op, "type": type, "payload": p, "placementId": pid, "accepted": false,
		"revision": -1, "age": 0.0, "retries": 0}
	last_reject = {}
	last_success = ""
	changed.emit()
	return op

## request.result {operationId, accepted, reason?, detail?, revision}. Returns
## "ignored" | "waiting_patch" | "done" | "rejected" | "resync" (stale_revision: caller sends request.resync).
func on_result(p: Dictionary) -> String:
	if pending.is_empty() or str(p.get("operationId", "")) != pending["operationId"]:
		return "ignored"
	if bool(p.get("accepted", false)):
		pending["accepted"] = true
		pending["revision"] = int(p.get("revision", state.revision + 1))
		if state.revision >= pending["revision"]:
			_finish_ok()
			return "done"
		changed.emit()
		return "waiting_patch"
	var reason := str(p.get("reason", "rejected"))
	last_reject = {"reason": reason, "detail": str(p.get("detail", "")) if p.get("detail") != null else ""}
	pending = {}
	if has_ghost():
		revalidate()
	else:
		changed.emit()
	return "resync" if reason == "stale_revision" else "rejected"

## After every authoritative scene.load / scene.patch.
func on_scene_changed() -> void:
	if not pending.is_empty() and pending["accepted"] and state.revision >= pending["revision"]:
		_finish_ok()
		return
	if pending.is_empty() and has_ghost() and ghost["mode"] == MODE_MOVE and not state.placements.has(ghost["placementId"]):
		ghost = {}
		last_reject = {"reason": "invalid_operation", "detail": "unknown_placement"}
		changed.emit()
		return
	if has_ghost():
		if ghost["mode"] == MODE_MOVE and pending.is_empty():
			var pl: Dictionary = state.placements[ghost["placementId"]]
			ghost["originPos"] = HomeGridRules.pos_of(pl)
			ghost["originRot"] = int(pl.get("rotation", 0))
		revalidate()

func _finish_ok() -> void:
	last_success = {"request.place": "place", "request.move": "move", "request.remove": "remove"}.get(pending["type"], "")
	if pending["type"] == "request.place" and has_inventory:
		var fid := str(ghost.get("furnitureId", ""))
		if inventory.has(fid):
			inventory[fid] = maxi(0, int(inventory[fid]) - 1)   # display only; host sends fresh inventory
	pending = {}
	ghost = {}
	last_reject = {}
	changed.emit()

## Called every frame. Returns "" | "retry" (resent same operationId) | "timeout" (gave up; caller resyncs).
func tick(dt: float) -> String:
	if pending.is_empty():
		return ""
	pending["age"] += dt
	if pending["age"] < RESULT_TIMEOUT_S:
		return ""
	if pending["retries"] < MAX_RETRIES and not pending["accepted"]:
		pending["retries"] += 1
		pending["age"] = 0.0
		if sender.is_valid():
			sender.call(pending["type"], pending["payload"])
		return "retry"
	last_reject = {"reason": "no_response", "detail": ""}
	pending = {}
	if has_ghost():
		revalidate()
	else:
		changed.emit()
	return "timeout"
