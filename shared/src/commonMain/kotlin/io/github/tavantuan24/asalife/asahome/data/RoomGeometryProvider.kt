package io.github.tavantuan24.asalife.asahome.data

/**
 * Effective room geometry for a user (ADR-013): lets the economy layer (Agent 06) apply completed
 * expansion projects (bigger grid, moved doors, removed pillars) without persistence knowing the
 * project rules. Pure and renderer-agnostic; called inside the layout write transaction with the
 * COMPLETED `projectDefId`s of the user for that room's house.
 *
 * Contract: return the same `houseId`/`roomId`, grid within 1..16, tiles inside the grid. The
 * repository falls back to the base room if that is violated (never a larger-than-allowed grid).
 */
fun interface RoomGeometryProvider {
    fun effectiveRoom(base: RoomRecord, completedProjectDefIds: Set<String>): RoomRecord

    companion object {
        const val MAX_GRID = 16

        /** Base catalog size; the default everywhere. */
        val Base: RoomGeometryProvider = RoomGeometryProvider { base, _ -> base }

        /** Applies [provider] and enforces the contract above. */
        fun resolve(provider: RoomGeometryProvider, base: RoomRecord, completedProjectDefIds: Set<String>): RoomRecord {
            val room = provider.effectiveRoom(base, completedProjectDefIds)
            val valid = room.houseId == base.houseId &&
                room.roomId == base.roomId &&
                room.gridWidth in 1..MAX_GRID &&
                room.gridHeight in 1..MAX_GRID &&
                (room.blockedTiles + room.doorTiles).all { it.x in 0 until room.gridWidth && it.y in 0 until room.gridHeight }
            return if (valid) room else base
        }
    }
}
