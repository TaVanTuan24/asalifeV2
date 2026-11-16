package io.github.tavantuan24.asalife.asahome.projects

import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import io.github.tavantuan24.asalife.asahome.data.RoomRecord

/**
 * [RoomGeometryProvider] (Agent 07, ADR-013) that applies completed EXPAND_ROOM projects from the
 * economy catalog. Growth is toward +x/+y and doors/blocked tiles never move, so existing placements
 * stay valid. Pass it to `HomeRepository.loadScene`, `FurnitureRepository.applyLayout*` and
 * `AsaHomeIntegrityChecker.check` so expansions take effect everywhere. Rooms unknown to the catalog
 * keep their base geometry; the repository's `resolve()` still enforces the 1..16 contract.
 */
class ExpansionRoomGeometry(private val catalog: HomeCatalog) : RoomGeometryProvider {
    override fun effectiveRoom(base: RoomRecord, completedProjectDefIds: Set<String>): RoomRecord {
        if (completedProjectDefIds.isEmpty()) return base
        val def = catalog.room(base.houseId, base.roomId) ?: return base
        val grid = HomeUnlocks(catalog, completedProjectDefIds).roomGrid(def)
        val addW = grid.width - def.gridWidth
        val addH = grid.height - def.gridHeight
        if (addW == 0 && addH == 0) return base
        return base.copy(gridWidth = base.gridWidth + addW, gridHeight = base.gridHeight + addH)
    }
}
