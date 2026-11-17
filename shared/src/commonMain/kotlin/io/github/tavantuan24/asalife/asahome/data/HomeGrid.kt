package io.github.tavantuan24.asalife.asahome.data

/**
 * Authoritative AsaHome grid rules (ASAHOME_API_CONTRACT §3/§6.6–7, ASAHOME_DATA_SCHEMA I3/I4,
 * ADR-007). Pure, allocation-light, no I/O; the Godot editor mirrors it in GDScript and both
 * must pass the shared fixtures in `asahome/contract/fixtures/`.
 *
 * Conventions:
 * - Tile coords, origin = top corner of the room diamond; x right-down, y left-down.
 * - `rotation` = quarter turns clockwise, 0..3. Rotations 1 and 3 swap the footprint w/h.
 * - `pos` is the top (minimum x, minimum y) tile of the rotated footprint.
 * - Interaction spot offsets are relative to `pos` at rotation 0 and rotate with the item
 *   ([rotateOffset]); facing rotates N→E→S→W. READ spots that land strictly behind the
 *   footprint are then flipped to the screen-near side ([preferFrontRead]).
 *
 * Hard errors: rotation not allowed (I4), out of bounds, on a blocked/door tile, same-layer
 * overlap (I3 as amended by ADR-009: on FLOOR a walkable item may overlap a non-walkable one, two
 * walkable or two non-walkable items may not), WALL item not on a back-wall edge (ADR-010),
 * SURFACE item not inside its parent's footprint. Reachability is a warning only (ADR-007).
 * Spot/facing rotation is normative per ADR-011.
 */
object HomeGrid : LayoutRuleChecker {
    const val DETAIL_BLOCKED = "blocked_tile"
    const val DETAIL_DOOR = "door_tile"
    const val DETAIL_OVERLAP = "overlap"
    const val DETAIL_OUTSIDE_PARENT = "outside_parent"
    const val DETAIL_NEEDS_SURFACE = "needs_surface"
    const val DETAIL_NOT_ON_WALL = "not_on_wall"
    const val WARNING_BLOCKS_PATH = "blocks_path"

    private val FACINGS = listOf("N", "E", "S", "W")

    fun rotatedSize(def: FurnitureRecord, rotation: Int): Pair<Int, Int> =
        if (rotation % 2 == 1) def.footprintH to def.footprintW else def.footprintW to def.footprintH

    fun cells(x: Int, y: Int, rotation: Int, def: FurnitureRecord): List<GridCell> {
        val (w, h) = rotatedSize(def, rotation)
        val result = ArrayList<GridCell>(w * h)
        for (dy in 0 until h) for (dx in 0 until w) result += GridCell(x + dx, y + dy)
        return result
    }

    fun cells(placement: PlacementRecord, def: FurnitureRecord): List<GridCell> =
        cells(placement.gridX, placement.gridY, placement.rotation, def)

    /** Rotates an offset defined for rotation 0 inside a w×h footprint by [rotation] clockwise quarter turns. */
    fun rotateOffset(dx: Int, dy: Int, footprintW: Int, footprintH: Int, rotation: Int): GridCell {
        var x = dx
        var y = dy
        var h = footprintH
        var w = footprintW
        repeat(((rotation % 4) + 4) % 4) {
            val nx = h - 1 - y
            val ny = x
            x = nx
            y = ny
            val t = w
            w = h
            h = t
        }
        return GridCell(x, y)
    }

    fun rotateFacing(facing: String, rotation: Int): String {
        val index = FACINGS.indexOf(facing)
        if (index < 0) return facing
        return FACINGS[(index + rotation).mod(4)]
    }

    /**
     * After ADR-011 rotation, if a READ stand tile is strictly behind the footprint
     * (`x+y` smaller than every occupied tile), move it to the opposite side and reverse
     * facing so Asa stands on the screen-near side looking at the shelf. SLEEP/SIT unchanged.
     * `rotateOffset` itself is unchanged.
     */
    fun preferFrontRead(
        cell: GridCell,
        facing: String,
        originX: Int,
        originY: Int,
        footprintW: Int,
        footprintH: Int,
        rotation: Int,
    ): Pair<GridCell, String> {
        val (w, h) = if (rotation % 2 == 1) footprintH to footprintW else footprintW to footprintH
        if (cell.x + cell.y >= originX + originY) return cell to facing
        return when {
            cell.y < originY -> GridCell(cell.x, originY + h) to rotateFacing(facing, 2)
            cell.x < originX -> GridCell(originX + w, cell.y) to rotateFacing(facing, 2)
            else -> cell to facing
        }
    }

    /** World cells (with facing) where Asa stands to use [placement]. READ spots also run through [preferFrontRead]. */
    fun interactionCells(placement: PlacementRecord, def: FurnitureRecord): List<Pair<GridCell, String>> =
        def.interactionSpots.map { spot ->
            val offset = rotateOffset(spot.dx, spot.dy, def.footprintW, def.footprintH, placement.rotation)
            val cell = GridCell(placement.gridX + offset.x, placement.gridY + offset.y)
            val facing = rotateFacing(spot.facing, placement.rotation)
            if ("READ".equals(def.interaction, ignoreCase = true)) {
                preferFrontRead(cell, facing, placement.gridX, placement.gridY, def.footprintW, def.footprintH, placement.rotation)
            } else {
                cell to facing
            }
        }

    override fun check(context: LayoutCheckContext): LayoutRejection? {
        val candidate = context.candidate
        val def = context.furniture
        if (!def.allowsRotation(candidate.rotation)) return LayoutRejection(LayoutRejectReason.ROTATION_UNSUPPORTED)
        val room = context.room
        val cells = cells(candidate, def)
        if (cells.any { it.x !in 0 until room.gridWidth || it.y !in 0 until room.gridHeight }) {
            return LayoutRejection(LayoutRejectReason.OUT_OF_BOUNDS)
        }
        if (candidate.layer == AsaHomeLayers.SURFACE) {
            val parent = context.others.firstOrNull { it.id == candidate.parentPlacementId }
            val parentDef = parent?.let { context.catalog[it.furnitureId] }
            if (parent == null || parentDef == null || !parentDef.hasSurface) {
                return LayoutRejection(LayoutRejectReason.COLLISION, DETAIL_NEEDS_SURFACE)
            }
            val parentCells = cells(parent, parentDef).toSet()
            if (!parentCells.containsAll(cells)) return LayoutRejection(LayoutRejectReason.COLLISION, DETAIL_OUTSIDE_PARENT)
        } else {
            if (candidate.layer == AsaHomeLayers.WALL && !isOnBackWall(cells, candidate.rotation)) {
                return LayoutRejection(LayoutRejectReason.INVALID_PLACEMENT, DETAIL_NOT_ON_WALL)
            }
            val blocked = room.blockedTiles.toSet()
            val doors = room.doorTiles.toSet()
            if (cells.any { it in blocked }) return LayoutRejection(LayoutRejectReason.COLLISION, DETAIL_BLOCKED)
            if (cells.any { it in doors }) return LayoutRejection(LayoutRejectReason.COLLISION, DETAIL_DOOR)
        }
        val occupied = HashSet<GridCell>()
        context.others.forEach { other ->
            if (other.layer != candidate.layer || other.id == candidate.id) return@forEach
            val otherDef = context.catalog[other.furnitureId] ?: return@forEach
            if (!collides(candidate.layer, def, otherDef)) return@forEach
            occupied += cells(other, otherDef)
        }
        if (cells.any { it in occupied }) return LayoutRejection(LayoutRejectReason.COLLISION, DETAIL_OVERLAP)
        return null
    }

    /** ADR-009: same layer always collides, except FLOOR walkable vs FLOOR non-walkable (rug under a bed). */
    fun collides(layer: String, a: FurnitureRecord, b: FurnitureRecord): Boolean =
        layer != AsaHomeLayers.FLOOR || a.walkable == b.walkable

    /**
     * ADR-010: rotation 0 runs along the +x back wall (every cell y == 0); rotation 1 runs along the
     * +y back wall (every cell x == 0). Rotations 2/3 face away from the room and are never valid.
     */
    fun isOnBackWall(cells: List<GridCell>, rotation: Int): Boolean = when (rotation) {
        0 -> cells.all { it.y == 0 }
        1 -> cells.all { it.x == 0 }
        else -> false
    }

    override fun warnings(context: LayoutCheckContext): List<String> =
        if (unreachableSpots(context).isEmpty()) emptyList() else listOf(WARNING_BLOCKS_PATH)

    /**
     * ADR-007 warning: interaction spots (of every placement in the room, candidate included) that
     * cannot be reached from any door over free floor. Empty list = everything reachable. A room
     * without doors is treated as fully reachable from any free tile (no warning).
     */
    fun unreachableSpots(context: LayoutCheckContext): List<String> {
        val room = context.room
        val all = context.others.filter { it.id != context.candidate.id } + context.candidate
        val solid = HashSet<GridCell>()
        all.forEach { placement ->
            if (placement.layer != AsaHomeLayers.FLOOR) return@forEach
            val def = context.catalog[placement.furnitureId] ?: return@forEach
            if (!def.walkable) solid += cells(placement, def)
        }
        val blocked = room.blockedTiles.toSet()
        fun free(cell: GridCell) =
            cell.x in 0 until room.gridWidth && cell.y in 0 until room.gridHeight && cell !in blocked && cell !in solid
        val starts = room.doorTiles.filter(::free)
        if (room.doorTiles.isEmpty()) return emptyList()
        val seen = HashSet<GridCell>(starts)
        val queue = ArrayDeque(starts)
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            for ((ddx, ddy) in NEIGHBOURS) {
                val next = GridCell(cell.x + ddx, cell.y + ddy)
                if (next !in seen && free(next)) {
                    seen += next
                    queue.addLast(next)
                }
            }
        }
        return all.flatMap { placement ->
            val def = context.catalog[placement.furnitureId] ?: return@flatMap emptyList()
            interactionCells(placement, def).filter { (cell, _) -> cell !in seen }.map { placement.id }
        }.distinct()
    }

    private val NEIGHBOURS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
}
