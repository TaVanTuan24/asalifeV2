package io.github.tavantuan24.asalife.asahome.projects

import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.RoomDef
import io.github.tavantuan24.asalife.asahome.catalog.StyleDef
import io.github.tavantuan24.asalife.asahome.catalog.StyleSurface

/** Effective room size after expansion projects (blocked/door tiles never move). */
data class RoomGrid(
    val width: Int,
    val height: Int,
    val blocked: Set<io.github.tavantuan24.asalife.asahome.catalog.GridPos> = emptySet(),
    val doors: Set<io.github.tavantuan24.asalife.asahome.catalog.GridPos> = emptySet(),
)

/**
 * Everything renovation projects change, derived purely from the catalog and the set of completed
 * project ids (schema `asahome_projects.status = COMPLETED`). No extra tables or writes.
 * Styles available in a house: global basics (`unlockedByDefault`), the house's room defaults, and
 * styles unlocked by that house's completed projects.
 */
class HomeUnlocks(private val catalog: HomeCatalog, completedProjectIds: Set<String>) {
    private val completed: List<ProjectDef> = completedProjectIds.mapNotNull { catalog.project(it) }

    private fun effects(houseId: String): List<ProjectEffect> = completed.filter { it.houseId == houseId }.flatMap { it.effects }

    fun isRoomUnlocked(room: RoomDef): Boolean =
        room.unlockedByDefault || effects(room.houseId).any { it is ProjectEffect.UnlockRoom && it.roomId == room.roomId }

    fun unlockedRooms(houseId: String): List<RoomDef> = catalog.rooms(houseId).filter(::isRoomUnlocked)

    /** Room size after EXPAND_ROOM projects. Growth is toward +x/+y, so existing placements stay valid. */
    fun roomGrid(room: RoomDef): RoomGrid {
        val grow = effects(room.houseId).filterIsInstance<ProjectEffect.ExpandRoom>().filter { it.roomId == room.roomId }
        return RoomGrid(
            width = room.gridWidth + grow.sumOf { it.addWidth },
            height = room.gridHeight + grow.sumOf { it.addHeight },
            blocked = room.blockedTiles,
            doors = room.doorTiles,
        )
    }

    fun unlockedStyles(houseId: String, surface: StyleSurface): List<StyleDef> {
        val unlockedIds = effects(houseId).filterIsInstance<ProjectEffect.UnlockStyle>().map { it.styleId }.toSet()
        val houseDefaults = catalog.rooms(houseId).map {
            if (surface == StyleSurface.WALL) it.defaultWallStyleId else it.defaultFloorStyleId
        }.toSet()
        return catalog.styles.filter {
            it.surface == surface && (it.unlockedByDefault || it.id in houseDefaults || it.id in unlockedIds)
        }
    }

    fun isStyleUnlocked(houseId: String, styleId: String): Boolean {
        val style = catalog.style(styleId) ?: return false
        return unlockedStyles(houseId, style.surface).any { it.id == styleId }
    }

    /** Upgraded furniture made purchasable by FURNITURE_UPGRADE projects (any house). */
    fun unlockedFurnitureIds(): Set<String> =
        completed.flatMap { it.effects }.filterIsInstance<ProjectEffect.UnlockFurniture>().flatMap { it.furnitureIds }.toSet()
}
