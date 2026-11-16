package io.github.tavantuan24.asalife.asahome.placement

import io.github.tavantuan24.asalife.asahome.catalog.Facing
import io.github.tavantuan24.asalife.asahome.catalog.FurnitureDef
import io.github.tavantuan24.asalife.asahome.catalog.GridPos
import io.github.tavantuan24.asalife.asahome.catalog.PlacementLayer
import io.github.tavantuan24.asalife.asahome.catalog.Rotation

/** The effective grid of a room (after expansion projects). */
data class RoomGrid(
    val width: Int,
    val height: Int,
    val blocked: Set<GridPos> = emptySet(),
    val doors: Set<GridPos> = emptySet(),
) {
    fun contains(p: GridPos): Boolean = p.x in 0 until width && p.y in 0 until height
}

/** A placement already in the room (authoritative row or a renderer ghost). */
data class PlacedItem(
    val placementId: String,
    val def: FurnitureDef,
    val pos: GridPos,
    val rotation: Int,
    val parentPlacementId: String? = null,
) {
    val tiles: Set<GridPos> get() = PlacementRules.occupiedTiles(def, pos, rotation)
}

/** A proposed place/move. [placementId] is set for moves so the item does not collide with itself. */
data class PlacementCandidate(
    val def: FurnitureDef,
    val pos: GridPos,
    val rotation: Int,
    val placementId: String? = null,
    val parentPlacementId: String? = null,
)

/** Contract §4 `request.result.reason` values for layout rejections, plus warnings (ADR-007). */
enum class PlacementError(val wire: String) {
    OUT_OF_BOUNDS("out_of_bounds"),
    COLLISION("collision"),
    ROTATION_UNSUPPORTED("rotation_unsupported"),
    INVALID_OPERATION("invalid_operation"),
}

sealed interface PlacementCheck {
    /** Valid; [blocksPath] is the ADR-007 warning (some interaction spot is unreachable from the doors). */
    data class Ok(val blocksPath: Boolean = false) : PlacementCheck

    data class Rejected(val error: PlacementError, val detail: String) : PlacementCheck
}

/**
 * Pure placement rules shared by Kotlin validation and renderer previews (contract §6 steps 5–7).
 *
 * Conventions: `pos` is the minimum (top) tile of the rotated footprint; rotation is quarter turns
 * clockwise; rotations 1/3 swap w/h. Back walls are the `y = 0` row and the `x = 0` column, so a WALL
 * item at an even rotation hangs on the `y = 0` wall and at an odd rotation on the `x = 0` wall.
 */
object PlacementRules {
    fun occupiedTiles(def: FurnitureDef, pos: GridPos, rotation: Int): Set<GridPos> {
        val fp = def.footprint.rotated(rotation)
        return buildSet {
            for (dx in 0 until fp.w) for (dy in 0 until fp.h) add(GridPos(pos.x + dx, pos.y + dy))
        }
    }

    /**
     * Maps an offset given relative to the rotation-0 footprint box (may lie outside it, e.g. a spot in
     * front of a bed) into the rotated footprint box.
     */
    fun rotateOffset(dx: Int, dy: Int, w: Int, h: Int, rotation: Int): Pair<Int, Int> = when (Rotation.normalize(rotation)) {
        0 -> dx to dy
        1 -> (h - 1 - dy) to dx
        2 -> (w - 1 - dx) to (h - 1 - dy)
        else -> dy to (w - 1 - dx)
    }

    /** Absolute interaction spots with their facing after rotation. */
    fun interactionSpots(def: FurnitureDef, pos: GridPos, rotation: Int): List<Pair<GridPos, Facing>> =
        def.interactionSpots.map { spot ->
            val (rx, ry) = rotateOffset(spot.dx, spot.dy, def.footprint.w, def.footprint.h, rotation)
            GridPos(pos.x + rx, pos.y + ry) to spot.facing.rotate(rotation)
        }

    fun validate(room: RoomGrid, candidate: PlacementCandidate, existing: List<PlacedItem>): PlacementCheck {
        val def = candidate.def
        if (!Rotation.isAllowed(def.allowedRotationsMask, candidate.rotation)) {
            return PlacementCheck.Rejected(PlacementError.ROTATION_UNSUPPORTED, "rotation ${candidate.rotation} not allowed for ${def.id}")
        }
        val tiles = occupiedTiles(def, candidate.pos, candidate.rotation)
        if (tiles.any { !room.contains(it) }) {
            return PlacementCheck.Rejected(PlacementError.OUT_OF_BOUNDS, "footprint leaves the ${room.width}x${room.height} grid")
        }
        val others = existing.filter { it.placementId != candidate.placementId }
        when (def.layer) {
            PlacementLayer.FLOOR -> {
                if (candidate.parentPlacementId != null) return invalid("FLOOR items cannot have a parent")
                if (tiles.any { it in room.blocked || it in room.doors }) {
                    return PlacementCheck.Rejected(PlacementError.OUT_OF_BOUNDS, "footprint covers a blocked or door tile")
                }
                val clash = others.firstOrNull { o ->
                    o.def.layer == PlacementLayer.FLOOR && floorItemsCollide(def, o.def) && o.tiles.any { it in tiles }
                }
                if (clash != null) return collision("overlaps ${clash.placementId}")
                val moved = candidate.placementId?.let { id -> existing.firstOrNull { it.placementId == id } }
                if (moved != null && (moved.pos != candidate.pos || moved.rotation != candidate.rotation) &&
                    childrenOf(moved.placementId, others).isNotEmpty()
                ) {
                    return invalid("move or remove the items on top of ${moved.placementId} first")
                }
            }
            PlacementLayer.WALL -> {
                if (candidate.parentPlacementId != null) return invalid("WALL items cannot have a parent")
                val onWall = if (candidate.rotation % 2 == 0) tiles.all { it.y == 0 } else tiles.all { it.x == 0 }
                if (!onWall) return PlacementCheck.Rejected(PlacementError.OUT_OF_BOUNDS, "wall item must touch its back wall")
                if (tiles.any { it in room.doors }) return collision("wall item over a door")
                val clash = others.firstOrNull { o ->
                    o.def.layer == PlacementLayer.WALL && wallSide(o) == candidate.rotation % 2 && o.tiles.any { it in tiles }
                }
                if (clash != null) return collision("overlaps ${clash.placementId}")
            }
            PlacementLayer.SURFACE -> {
                val parentId = candidate.parentPlacementId ?: return invalid("SURFACE items need a parent")
                val parent = others.firstOrNull { it.placementId == parentId } ?: return invalid("unknown parent $parentId")
                if (!parent.def.hasSurface || parent.def.layer != PlacementLayer.FLOOR) return invalid("parent has no surface")
                if (!parent.tiles.containsAll(tiles)) {
                    return PlacementCheck.Rejected(PlacementError.OUT_OF_BOUNDS, "item must sit fully on its parent")
                }
                val clash = others.firstOrNull { o -> o.def.layer == PlacementLayer.SURFACE && o.tiles.any { it in tiles } }
                if (clash != null) return collision("overlaps ${clash.placementId}")
            }
        }
        val after = others + PlacedItem(candidate.placementId ?: NEW_ID, def, candidate.pos, candidate.rotation, candidate.parentPlacementId)
        return PlacementCheck.Ok(blocksPath = !allInteractionSpotsReachable(room, after))
    }

    /**
     * Removing a parent would orphan SURFACE children; the caller must move/remove them first.
     * Returns the ids of the children that block the removal.
     */
    fun childrenOf(placementId: String, existing: List<PlacedItem>): List<String> =
        existing.filter { it.parentPlacementId == placementId }.map { it.placementId }

    /** Two FLOOR items may share tiles only if exactly one of them is walkable (a rug under a bed). */
    fun floorItemsCollide(a: FurnitureDef, b: FurnitureDef): Boolean = a.walkable == b.walkable

    /** Tiles Asa can stand on: in bounds, not blocked, not under a non-walkable FLOOR item. */
    fun walkableTiles(room: RoomGrid, placements: List<PlacedItem>): Set<GridPos> {
        val occupied = placements
            .filter { it.def.layer == PlacementLayer.FLOOR && !it.def.walkable }
            .flatMapTo(HashSet()) { it.tiles }
        return buildSet {
            for (x in 0 until room.width) for (y in 0 until room.height) {
                val p = GridPos(x, y)
                if (p !in room.blocked && p !in occupied) add(p)
            }
        }
    }

    /** Tiles reachable with 4-direction moves from any door. */
    fun reachableFromDoors(room: RoomGrid, placements: List<PlacedItem>): Set<GridPos> {
        val walkable = walkableTiles(room, placements)
        val seen = HashSet<GridPos>()
        val queue = ArrayDeque<GridPos>()
        room.doors.filter { it in walkable }.forEach { seen += it; queue += it }
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            for (n in listOf(GridPos(p.x + 1, p.y), GridPos(p.x - 1, p.y), GridPos(p.x, p.y + 1), GridPos(p.x, p.y - 1))) {
                if (n in walkable && seen.add(n)) queue += n
            }
        }
        return seen
    }

    /** ADR-007: every interaction spot (SLEEP/SIT/READ) should be reachable; false is a warning, not an error. */
    fun allInteractionSpotsReachable(room: RoomGrid, placements: List<PlacedItem>): Boolean {
        val spots = placements.flatMap { interactionSpots(it.def, it.pos, it.rotation).map { s -> s.first } }
        if (spots.isEmpty()) return true
        val reachable = reachableFromDoors(room, placements)
        return spots.all { it in reachable }
    }

    private fun wallSide(item: PlacedItem): Int = item.rotation % 2

    private fun collision(detail: String) = PlacementCheck.Rejected(PlacementError.COLLISION, detail)

    private fun invalid(detail: String) = PlacementCheck.Rejected(PlacementError.INVALID_OPERATION, detail)

    private const val NEW_ID = "\u0000new"
}
