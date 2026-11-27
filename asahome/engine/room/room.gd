## Active-room renderer: floor, walls, doors, placements and the depth-sorted entity layer.
## Engine-internal API: docs/asahome/ASAHOME_ENGINE_SCENE_API.md (§2, §4–§7).
class_name AsaRoom
extends Node2D

signal scene_loaded(house_id: String, revision: int)
signal scene_patched(revision: int, upserts: Array, removals: Array)
signal layout_changed()
signal active_room_changed(room_id: String)
signal tile_tapped(tile: Vector2i, viewport_pos: Vector2)
signal placement_tapped(placement_id: String, tile: Vector2i, viewport_pos: Vector2)
signal pointer_pressed(tile: Vector2i, viewport_pos: Vector2)
signal pointer_dragged(tile: Vector2i, viewport_pos: Vector2)
signal pointer_released(tile: Vector2i, viewport_pos: Vector2)

const Z_FLOOR := -300
const Z_WALLS := -250
const Z_WALL_ITEMS := -200
const Z_FLOOR_DECALS := -150
const Z_ENTITIES := 0
const Z_EDITOR := 1000

var state: HomeSceneState = null
var assets := AssetCatalog.new()
var room_id := ""
var room_def := {}
var size := Vector2i(8, 8)
var camera: IsoCamera = null

var floor_layer: Node2D
var walls_layer: Node2D
var wall_items: Node2D
var floor_decals: Node2D
var entities: Node2D
var editor_overlay: Node2D
var asa_layer: Node2D

var _nodes := {}          # placementId -> FurnitureNode
var _overlays := {}       # placementId -> FrontOverlay (manifest frontOverlay, vc19)
var _entity_info := {}    # Node2D -> {rect, bias, id}
var _sort_dirty := false
var _blocked := {}        # Vector2i -> placementId | "#blocked"
var _doors: Array[Vector2i] = []
var _seq := 0

func _ready() -> void:
	floor_layer = _layer("Floor", Z_FLOOR, preload("res://room/room_floor.gd"))
	walls_layer = _layer("Walls", Z_WALLS, preload("res://room/room_walls.gd"))
	wall_items = _layer("WallItems", Z_WALL_ITEMS)
	floor_decals = _layer("FloorDecals", Z_FLOOR_DECALS)
	entities = _layer("Entities", Z_ENTITIES)
	editor_overlay = _layer("EditorOverlay", Z_EDITOR)
	asa_layer = _layer("AsaLayer", Z_ENTITIES)

func _layer(n: String, z: int, script: Script = null) -> Node2D:
	var node := get_node_or_null(n) as Node2D
	if node == null:
		node = Node2D.new()
		node.name = n
		if script != null:
			node.set_script(script)
		add_child(node)
	node.z_index = z
	node.z_as_relative = true
	return node

# ---------------------------------------------------------------- building

func rebuild(p_state: HomeSceneState) -> void:
	state = p_state
	var def := state.active_room()
	var changed := str(def.get("roomId", "")) != room_id or Iso.parse_size(def.get("size")) != size
	room_def = def
	room_id = str(def.get("roomId", ""))
	size = Iso.parse_size(def.get("size"), Vector2i(8, 8))
	_doors.clear()
	for d in def.get("doors", []):
		_doors.append(Iso.parse_grid(d))
	var windows: Array[Vector2i] = []
	for w in def.get("windows", []):
		windows.append(Iso.parse_grid(w))
	var floor_style := str(def.get("floorStyleId", ""))
	var wall_style := str(def.get("wallStyleId", ""))
	var blocked: Array[Vector2i] = []
	for bt in def.get("blocked", []):
		blocked.append(Iso.parse_grid(bt))
	floor_layer.setup(size, floor_style, assets.frame(floor_style, "0"), _doors, blocked)
	walls_layer.setup(size, wall_style, assets.frame(wall_style, "L"), assets.frame(wall_style, "R"),
		{"0": assets.frame(_door_sprite(), "0"), "1": assets.frame(_door_sprite(), "1")}, _doors, windows)
	for id in _nodes.keys():
		_free_node(id)
	for pl in state.placements_in_room(room_id):
		_spawn(pl)
	_reparent_surfaces()
	_rebuild_blocked()
	if camera != null and (changed or not camera.bounds.has_area()):
		camera.fit_to(Iso.room_bounds(size))
	elif camera != null:
		camera.bounds = Iso.room_bounds(size)
		if camera.auto_fit:
			camera.reset_view()
	if changed:
		active_room_changed.emit(room_id)

func apply_patch_nodes(upserts: Array, removals: Array) -> void:
	for id in removals:
		_free_node(str(id))
	for pl in upserts:
		var id := str(pl["placementId"])
		_free_node(id)
		if str(pl.get("roomId", "")) == room_id:
			_spawn(pl)
	_reparent_surfaces()
	_rebuild_blocked()

func _door_sprite() -> String:
	for id in assets.furniture:
		var f: Dictionary = assets.furniture[id]
		if "door" in f.get("tags", []):
			return str(f.get("sprite", id))
	return "door_pastel_wood"

func _spawn(pl: Dictionary) -> FurnitureNode:
	var fid := str(pl["furnitureId"])
	var def: Dictionary = state.catalog.get(fid, {})
	var meta := assets.furniture_meta(fid)
	var sprite_key := str(def.get("spriteKey", meta.get("sprite", fid)))
	var node := FurnitureNode.new()
	var rot := int(pl.get("rotation", 0)) & 3
	node.setup(pl, def, meta, assets.frame(sprite_key, str(rot)))
	_nodes[node.placement_id] = node
	var layer := node.layer
	if layer == "WALL":
		wall_items.add_child(node)
	elif layer == "SURFACE":
		entities.add_child(node)  # re-parented under its parent in _reparent_surfaces
		_entity_info[node] = {"rect": Rect2(node.tile_rect), "bias": 1, "id": node.placement_id}
	elif node.is_walkable():
		floor_decals.add_child(node)
	else:
		entities.add_child(node)
		_entity_info[node] = {"rect": Rect2(node.tile_rect), "bias": 0, "id": node.placement_id}
		var fo := str(meta.get("frontOverlay", ""))
		if fo != "" and node.uses_sprite():
			var ofr := assets.frame(fo, str(rot))
			# r0/r1 footboard cuts are reserved empty: skip a zero-area or missing frame.
			if not ofr.is_empty() and ofr.get("region", Rect2()).has_area():
				var ov := FrontOverlay.new()
				ov.setup(node, ofr)
				entities.add_child(ov)
				_entity_info[ov] = {"rect": Rect2(node.tile_rect), "bias": FrontOverlay.SORT_BIAS, "id": node.placement_id + "#front"}
				_overlays[node.placement_id] = ov
	_sort_dirty = true
	return node

func _reparent_surfaces() -> void:
	for id in _nodes:
		var n: FurnitureNode = _nodes[id]
		if n.layer != "SURFACE":
			continue
		var parent_id := str(n.placement.get("parentId", ""))
		var parent: FurnitureNode = _nodes.get(parent_id)
		var target: Node = parent if parent != null and parent.layer == "FLOOR" else entities
		if n.get_parent() != target:
			n.get_parent().remove_child(n)
			target.add_child(n)
		if target == entities:
			n.position = Iso.tile_top(n.pos)
			_entity_info[n] = {"rect": Rect2(n.tile_rect), "bias": 1, "id": n.placement_id}
		else:
			_entity_info.erase(n)
			n.position = Iso.tile_top(n.pos) - Iso.tile_top(parent.pos) + Vector2(0, -parent.surface_height())
			n.z_index = 1
	_sort_dirty = true

func _free_node(id: String) -> void:
	var n: FurnitureNode = _nodes.get(id)
	if n == null:
		return
	_nodes.erase(id)
	# surface children of n go back to entities first so they are not freed with it
	for c in n.get_children():
		if c is FurnitureNode:
			n.remove_child(c)
			entities.add_child(c)
			_entity_info[c] = {"rect": Rect2(c.tile_rect), "bias": 1, "id": c.placement_id}
			c.position = Iso.tile_top(c.pos)
	_entity_info.erase(n)
	var ov: Node = _overlays.get(id)
	if ov != null:
		_overlays.erase(id)
		_entity_info.erase(ov)
		ov.get_parent().remove_child(ov)
		ov.queue_free()
	n.get_parent().remove_child(n)
	n.queue_free()
	_sort_dirty = true

func _rebuild_blocked() -> void:
	_blocked.clear()
	for b in room_def.get("blocked", []):
		_blocked[Iso.parse_grid(b)] = "#blocked"
	for id in _nodes:
		var n: FurnitureNode = _nodes[id]
		if n.layer != "FLOOR" or n.is_walkable():
			continue
		for y in range(n.tile_rect.position.y, n.tile_rect.end.y):
			for x in range(n.tile_rect.position.x, n.tile_rect.end.x):
				_blocked[Vector2i(x, y)] = id

# ---------------------------------------------------------------- depth sort

func add_entity(node: Node2D, rect: Rect2, sort_bias := 0) -> void:
	if node.get_parent() != entities:
		if node.get_parent() != null:
			node.get_parent().remove_child(node)
		entities.add_child(node)
	_seq += 1
	_entity_info[node] = {"rect": rect, "bias": sort_bias, "id": "~%s#%d" % [node.name, _seq]}
	_sort_dirty = true

func update_entity_rect(node: Node2D, rect: Rect2, sort_bias := 0) -> void:
	var info: Dictionary = _entity_info.get(node, {})
	if info.is_empty():
		add_entity(node, rect, sort_bias)
		return
	if info["rect"] != rect or info["bias"] != sort_bias:
		info["rect"] = rect
		info["bias"] = sort_bias
		_sort_dirty = true

func remove_entity(node: Node2D) -> void:
	_entity_info.erase(node)
	_sort_dirty = true

func resort_now() -> Array:
	var items := []
	var by_id := {}
	for node in _entity_info:
		if not is_instance_valid(node):
			continue
		var info: Dictionary = _entity_info[node]
		items.append(info)
		by_id[info["id"]] = node
	var order := DepthSort.order(items)
	var id_of := {}
	for id in by_id:
		id_of[by_id[id]] = id
	for node in by_id.values():
		if node == null or not node.has_method("depth_order"):
			continue
		var spec = node.depth_order()
		if typeof(spec) != TYPE_DICTIONARY or spec.is_empty():
			continue
		var after_ids := []
		var before_ids := []
		for n in spec.get("after", []):
			if n != null and id_of.has(n):
				after_ids.append(id_of[n])
		for n in spec.get("before", []):
			if n != null and id_of.has(n):
				before_ids.append(id_of[n])
		order = DepthSort.apply_explicit(order, id_of[node], after_ids, before_ids)
	for i in order.size():
		(by_id[order[i]] as Node2D).z_index = i
	_sort_dirty = false
	return order

func _process(_delta: float) -> void:
	if _sort_dirty:
		resort_now()

# ---------------------------------------------------------------- queries

func placement_node(placement_id: String) -> FurnitureNode:
	return _nodes.get(placement_id)

func placement_nodes() -> Array:
	return _nodes.values()

func placement_at(t: Vector2i) -> String:
	var best := ""
	var best_z := -1000000000
	for id in _nodes:
		var n: FurnitureNode = _nodes[id]
		if n.layer == "WALL" or not n.tile_rect.has_point(t):
			continue
		var z := n.z_index + (10000 if n.layer == "SURFACE" else 0) - (20000 if n.is_walkable() else 0)
		if z > best_z:
			best_z = z
			best = str(id)
	return best

func in_bounds(t: Vector2i) -> bool:
	return t.x >= 0 and t.y >= 0 and t.x < size.x and t.y < size.y

func is_walkable(t: Vector2i) -> bool:
	return in_bounds(t) and not _blocked.has(t)

func blocked_tiles() -> Dictionary:
	return _blocked

func door_tiles() -> Array[Vector2i]:
	return _doors

## Review round M UX 4: each back-wall door's drawn box on screen (the door + its tile), so the
## guest gauge keeps off it.
func door_screen_rects() -> Array:
	var out: Array = []
	var xf := get_global_transform_with_canvas()
	for t in _doors:
		if t.x != 0 and t.y != 0:
			continue
		var top := Iso.tile_top(t)
		var a: Vector2 = xf * (top + Vector2(-Iso.HALF_W, -140.0))
		var b: Vector2 = xf * (top + Vector2(Iso.HALF_W, Iso.TILE_H))
		out.append(Rect2(a.min(b), (b - a).abs()))
	return out

# ---------------------------------------------------------------- input / transforms

func viewport_to_grid(viewport_pos: Vector2) -> Vector2:
	return Iso.local_to_grid(get_global_transform_with_canvas().affine_inverse() * viewport_pos)

func viewport_to_tile(viewport_pos: Vector2) -> Vector2i:
	var g := viewport_to_grid(viewport_pos)
	return Vector2i(floori(g.x), floori(g.y))

func tile_to_viewport(t: Vector2i) -> Vector2:
	return get_global_transform_with_canvas() * Iso.tile_center(t)

func handle_tap(viewport_pos: Vector2) -> void:
	var t := viewport_to_tile(viewport_pos)
	var id := placement_at(t)
	if id == "":
		id = _wall_item_at(viewport_pos)
	if id != "":
		placement_tapped.emit(id, t, viewport_pos)
	tile_tapped.emit(t, viewport_pos)

func _wall_item_at(viewport_pos: Vector2) -> String:
	var local := get_global_transform_with_canvas().affine_inverse() * viewport_pos
	for id in _nodes:
		var n: FurnitureNode = _nodes[id]
		if n.layer != "WALL":
			continue
		var r := Rect2(n.position + Vector2(-64, -150), Vector2(128, 120))
		if n.uses_sprite():
			r = Rect2(n.position - n.frame["anchor"], (n.frame["region"] as Rect2).size)
		if r.has_point(local):
			return id
	return ""

func emit_pointer(kind: String, viewport_pos: Vector2) -> void:
	var t := viewport_to_tile(viewport_pos)
	match kind:
		"pressed": pointer_pressed.emit(t, viewport_pos)
		"dragged": pointer_dragged.emit(t, viewport_pos)
		"released": pointer_released.emit(t, viewport_pos)
