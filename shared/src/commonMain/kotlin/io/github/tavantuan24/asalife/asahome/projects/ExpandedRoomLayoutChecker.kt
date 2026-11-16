package io.github.tavantuan24.asalife.asahome.projects

import io.github.tavantuan24.asalife.asahome.catalog.HomeCatalog
import io.github.tavantuan24.asalife.asahome.data.HomeGrid
import io.github.tavantuan24.asalife.asahome.data.LayoutCheckContext
import io.github.tavantuan24.asalife.asahome.data.LayoutRejection
import io.github.tavantuan24.asalife.asahome.data.LayoutRuleChecker

/**
 * Applies completed EXPAND_ROOM projects to the authoritative [HomeGrid] (Agent 07): the persisted
 * catalog room keeps its base size, so the room in the check context is widened toward +x/+y before
 * delegating. All geometry rules stay in [HomeGrid]; nothing is duplicated here.
 * Build one per write with the user's completed project ids.
 */
class ExpandedRoomLayoutChecker(
    private val catalog: HomeCatalog,
    completedProjectIds: Set<String>,
    private val delegate: LayoutRuleChecker = HomeGrid,
) : LayoutRuleChecker {
    private val unlocks = HomeUnlocks(catalog, completedProjectIds)

    override fun check(context: LayoutCheckContext): LayoutRejection? = delegate.check(expand(context))

    override fun warnings(context: LayoutCheckContext): List<String> = delegate.warnings(expand(context))

    fun expand(context: LayoutCheckContext): LayoutCheckContext {
        val def = catalog.room(context.room.houseId, context.room.roomId) ?: return context
        val grid = unlocks.roomGrid(def)
        val width = maxOf(context.room.gridWidth, grid.width)
        val height = maxOf(context.room.gridHeight, grid.height)
        if (width == context.room.gridWidth && height == context.room.gridHeight) return context
        return context.copy(room = context.room.copy(gridWidth = width, gridHeight = height))
    }
}
