## Isometric grid math shared by room, editor and Asa layers.
## P(x,y) = ((x - y) * 64, (x + y) * 32); integer (x,y) is the TOP corner of tile (x,y).
## See docs/asahome/ASAHOME_ENGINE_SCENE_API.md §2 and asahome/assets/manifest.json "projection".
class_name Iso
extends RefCounted

const TILE_W := 128
const TILE_H := 64
const HALF_W := 64.0
const HALF_H := 32.0
const WALL_H := 176.0

static func grid_to_local(g: Vector2) -> Vector2:
	return Vector2((g.x - g.y) * HALF_W, (g.x + g.y) * HALF_H)

static func tile_top(t: Vector2i) -> Vector2:
	return grid_to_local(Vector2(t))

static func tile_center(t: Vector2i) -> Vector2:
	return grid_to_local(Vector2(t) + Vector2(0.5, 0.5))

static func local_to_grid(p: Vector2) -> Vector2:
	var a := p.x / HALF_W
	var b := p.y / HALF_H
	return Vector2((a + b) * 0.5, (b - a) * 0.5)

static func local_to_tile(p: Vector2) -> Vector2i:
	var g := local_to_grid(p)
	return Vector2i(floori(g.x), floori(g.y))

static func rotated_footprint(fp: Vector2i, rotation: int) -> Vector2i:
	return Vector2i(fp.y, fp.x) if (rotation & 1) == 1 else fp

static func footprint_rect(pos: Vector2i, fp: Vector2i, rotation: int) -> Rect2i:
	return Rect2i(pos, rotated_footprint(fp, rotation))

static func facing_vector(facing: String) -> Vector2i:
	match facing:
		"E": return Vector2i(1, 0)
		"S": return Vector2i(0, 1)
		"W": return Vector2i(-1, 0)
		"N": return Vector2i(0, -1)
	return Vector2i.ZERO

## Diamond corners of tile t in room-local px: top, right, bottom, left.
static func tile_diamond(t: Vector2i) -> PackedVector2Array:
	var top := tile_top(t)
	return PackedVector2Array([top, top + Vector2(HALF_W, HALF_H), top + Vector2(0, TILE_H), top + Vector2(-HALF_W, HALF_H)])

## Local-space bounding box of a w x h room floor plus back walls.
static func room_bounds(size: Vector2i) -> Rect2:
	var left := grid_to_local(Vector2(0, size.y)).x
	var right := grid_to_local(Vector2(size.x, 0)).x
	var bottom := grid_to_local(Vector2(size.x, size.y)).y
	return Rect2(left, -WALL_H, right - left, bottom + WALL_H)

## Screen (room-local) silhouette of the floor diamond plus the two back walls.
static func floor_wall_polygon(size: Vector2i) -> PackedVector2Array:
	var n := grid_to_local(Vector2(0, 0))
	var e := grid_to_local(Vector2(size.x, 0))
	var s := grid_to_local(Vector2(size.x, size.y))
	var w := grid_to_local(Vector2(0, size.y))
	var up := Vector2(0, -WALL_H)
	return PackedVector2Array([w + up, n + up, e + up, e, s, w])

static func parse_grid(v, fallback := Vector2i.ZERO) -> Vector2i:
	if typeof(v) == TYPE_DICTIONARY:
		return Vector2i(int(v.get("x", fallback.x)), int(v.get("y", fallback.y)))
	if typeof(v) == TYPE_ARRAY and v.size() >= 2:
		return Vector2i(int(v[0]), int(v[1]))
	return fallback

static func parse_size(v, fallback := Vector2i(8, 8)) -> Vector2i:
	if typeof(v) == TYPE_DICTIONARY:
		return Vector2i(int(v.get("w", fallback.x)), int(v.get("h", fallback.y)))
	if typeof(v) == TYPE_ARRAY and v.size() >= 2:
		return Vector2i(int(v[0]), int(v[1]))
	return fallback
