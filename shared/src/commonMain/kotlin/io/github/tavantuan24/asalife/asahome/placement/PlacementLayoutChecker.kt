package io.github.tavantuan24.asalife.asahome.placement

import io.github.tavantuan24.asalife.asahome.catalog.GridPos
import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.toGeometryDef
import io.github.tavantuan24.asalife.asahome.data.LayoutCheckContext
import io.github.tavantuan24.asalife.asahome.data.LayoutRejectReason
import io.github.tavantuan24.asalife.asahome.data.LayoutRejection
import io.github.tavantuan24.asalife.asahome.data.LayoutRuleChecker
import io.github.tavantuan24.asalife.asahome.data.RoomRecord
import io.github.tavantuan24.asalife.asahome.projects.HomeUnlocks

/**
 * [LayoutRuleChecker] for `FurnitureRepository.applyLayout` backed by [PlacementRules]. The room grid is
 * widened by completed EXPAND_ROOM projects ([HomeUnlocks]); persisted catalog rows keep the base size.
 * Build a new instance per write with the user's completed project ids. The ADR-007 reachability
 * warning is not a rejection, so it is not reported here.
 */
class PlacementLayoutChecker(
    private val catalog: HomeCatalog,
    completedProjectIds: Set<String>,
) : LayoutRuleChecker {
    private val unlocks = HomeUnlocks(catalog, completedProjectIds)

    override fun check(context: LayoutCheckContext): LayoutRejection? {
        val def = context.furniture.toGeometryDef()
            ?: return LayoutRejection(LayoutRejectReason.UNKNOWN_FURNITURE, context.furniture.id)
        val others = context.others.map { p ->
            val otherDef = context.catalog[p.furnitureId]?.toGeometryDef()
                ?: return LayoutRejection(LayoutRejectReason.UNKNOWN_FURNITURE, p.furnitureId)
            PlacedItem(p.id, otherDef, GridPos(p.gridX, p.gridY), p.rotation, p.parentPlacementId)
        }
        val c = context.candidate
        val candidate = PlacementCandidate(def, GridPos(c.gridX, c.gridY), c.rotation, c.id, c.parentPlacementId)
        // The context has no original position for a moved item, so the "parent with SURFACE children cannot
        // move" rule of PlacementRules does not apply here; persistence decides how children follow a move.
        return when (val result = PlacementRules.validate(grid(context.room), candidate, others)) {
            is PlacementCheck.Ok -> null
            is PlacementCheck.Rejected -> LayoutRejection(
                when (result.error) {
                    PlacementError.OUT_OF_BOUNDS -> LayoutRejectReason.OUT_OF_BOUNDS
                    PlacementError.COLLISION -> LayoutRejectReason.COLLISION
                    PlacementError.ROTATION_UNSUPPORTED -> LayoutRejectReason.ROTATION_UNSUPPORTED
                    PlacementError.INVALID_OPERATION -> LayoutRejectReason.INVALID_OPERATION
                },
                result.detail,
            )
        }
    }

    private fun grid(room: RoomRecord): RoomGrid {
        val base = RoomGrid(
            width = room.gridWidth,
            height = room.gridHeight,
            blocked = room.blockedTiles.map { GridPos(it.x, it.y) }.toSet(),
            doors = room.doorTiles.map { GridPos(it.x, it.y) }.toSet(),
        )
        val def = catalog.room(room.houseId, room.roomId) ?: return base
        val expanded = unlocks.roomGrid(def)
        return base.copy(width = maxOf(base.width, expanded.width), height = maxOf(base.height, expanded.height))
    }
}
