package io.github.tavantuan24.asalife.asahome.catalog

import io.github.tavantuan24.asalife.asahome.projects.ProjectEffect
import io.github.tavantuan24.asalife.asahome.projects.UnlockRequirement

/** Structural checks for a catalog (bundled or seeded from the manifest). Empty list = valid. */
object CatalogValidator {
    const val MAX_ROOM_SIDE = 16

    /** Same convention as `RoomHomeRepository.unlockRoomProjectDefId` (persistence, Agent 07). */
    fun unlockRoomProjectId(roomId: String): String = "unlock_room:$roomId"

    fun validate(catalog: HomeCatalog, knownQuestIds: Set<String>): List<String> = buildList {
        fun dup(kind: String, ids: List<String>) = ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
            .forEach { add("duplicate $kind id $it") }
        dup("house", catalog.houses.map { it.id })
        dup("room", catalog.rooms.map { it.key })
        // Persistence finds room unlocks by projectDefId "unlock_room:<roomId>" per user, so room ids are global.
        dup("global room", catalog.rooms.map { it.roomId })
        dup("furniture", catalog.furniture.map { it.id })
        dup("style", catalog.styles.map { it.id })
        dup("project", catalog.projects.map { it.id })
        dup("sprite", catalog.furniture.map { it.spriteKey })

        if (catalog.houses.count { it.isFree } != 1) add("exactly one free starter house required")
        catalog.houses.forEach { h ->
            if (h.price < 0) add("house ${h.id} negative price")
            val rooms = catalog.rooms(h.id)
            if (rooms.none { it.unlockedByDefault }) add("house ${h.id} has no default room")
        }
        catalog.rooms.forEach { r ->
            if (catalog.house(r.houseId) == null) add("room ${r.key} unknown house")
            if (r.gridWidth !in 1..MAX_ROOM_SIDE || r.gridHeight !in 1..MAX_ROOM_SIDE) add("room ${r.key} size out of range")
            if (r.doorTiles.isEmpty()) add("room ${r.key} has no door")
            (r.doorTiles + r.blockedTiles).forEach { p ->
                if (p.x !in 0 until r.gridWidth || p.y !in 0 until r.gridHeight) add("room ${r.key} tile $p outside grid")
            }
            r.doorTiles.forEach { p ->
                if (p.x != 0 && p.y != 0) add("room ${r.key} door $p not on a back wall")
                if (p in r.blockedTiles) add("room ${r.key} door $p is blocked")
            }
            if (catalog.style(r.defaultWallStyleId)?.surface != StyleSurface.WALL) add("room ${r.key} default wall style invalid")
            if (catalog.style(r.defaultFloorStyleId)?.surface != StyleSurface.FLOOR) add("room ${r.key} default floor style invalid")
        }
        catalog.furniture.forEach { f ->
            if (f.price <= 0) add("furniture ${f.id} price must be > 0")
            if (f.allowedRotationsMask !in 1..Rotation.MASK_ALL || f.allowedRotationsMask and 1 == 0) {
                add("furniture ${f.id} rotation mask must include rotation 0")
            }
            if (f.spriteKey.isBlank()) add("furniture ${f.id} blank sprite key")
            if (f.maxOwned <= 0) add("furniture ${f.id} maxOwned must be > 0")
            if ((f.interaction == null) != f.interactionSpots.isEmpty()) add("furniture ${f.id} interaction/spots mismatch")
            if (f.layer != PlacementLayer.FLOOR && (f.walkable || f.hasSurface)) add("furniture ${f.id} only FLOOR items may be walkable/surfaces")
            if (f.layer != PlacementLayer.FLOOR && f.interaction != null) add("furniture ${f.id} interactions need a FLOOR item")
            if (f.layer == PlacementLayer.WALL && f.allowedRotationsMask and 0b1100 != 0) add("furniture ${f.id} wall items use rotations 0/1")
            if (f.layer == PlacementLayer.WALL && f.footprint.h != 1) add("furniture ${f.id} wall items are one tile deep")
            if (f.walkable && f.interaction != null) add("furniture ${f.id} walkable items cannot be interactive")
            f.interactionSpots.forEach { s ->
                if (s.dx in 0 until f.footprint.w && s.dy in 0 until f.footprint.h && !f.walkable) {
                    add("furniture ${f.id} spot $s inside its own footprint")
                }
            }
            if (catalog.houses.none { it.tier >= f.minHouseTier }) add("furniture ${f.id} tier unreachable")
            val p = f.requiresProjectId
            if (p != null) {
                val proj = catalog.project(p)
                if (proj == null) {
                    add("furniture ${f.id} requires unknown project $p")
                } else if (proj.effects.none { it is ProjectEffect.UnlockFurniture && f.id in it.furnitureIds }) {
                    add("furniture ${f.id} project $p does not unlock it")
                }
            }
        }
        catalog.projects.forEach { p ->
            if (catalog.house(p.houseId) == null) add("project ${p.id} unknown house")
            if (p.cost <= 0) add("project ${p.id} cost must be > 0")
            if (p.durationMinutes < 0) add("project ${p.id} negative duration")
            if (p.effects.isEmpty()) add("project ${p.id} has no effect")
            p.effects.forEach { e ->
                when (e) {
                    is ProjectEffect.ExpandRoom -> {
                        val r = catalog.room(p.houseId, e.roomId)
                        if (r == null) add("project ${p.id} expands unknown room")
                        else if (e.addWidth < 0 || e.addHeight < 0 || e.addWidth + e.addHeight == 0) add("project ${p.id} bad expansion")
                        else if (r.gridWidth + e.addWidth > MAX_ROOM_SIDE || r.gridHeight + e.addHeight > MAX_ROOM_SIDE) {
                            add("project ${p.id} expands past $MAX_ROOM_SIDE")
                        }
                    }
                    is ProjectEffect.UnlockRoom -> {
                        val r = catalog.room(p.houseId, e.roomId)
                        if (r == null || r.unlockedByDefault) add("project ${p.id} unlocks a missing or default room")
                        if (p.id != unlockRoomProjectId(e.roomId)) add("project ${p.id} must be named ${unlockRoomProjectId(e.roomId)}")
                    }
                    is ProjectEffect.UnlockStyle -> {
                        val s = catalog.style(e.styleId)
                        val houseDefault = catalog.rooms(p.houseId).any { it.defaultWallStyleId == e.styleId || it.defaultFloorStyleId == e.styleId }
                        if (s == null || s.surface != e.surface || s.unlockedByDefault || houseDefault) {
                            add("project ${p.id} unlocks invalid or already-available style")
                        }
                    }
                    is ProjectEffect.UnlockFurniture -> e.furnitureIds.forEach { id ->
                        if (catalog.furniture(id)?.requiresProjectId != p.id) add("project ${p.id} unlocks $id which does not require it")
                    }
                }
            }
            p.requirements.forEach { r ->
                when (r) {
                    is UnlockRequirement.QuestCompletions -> {
                        if (r.questId !in knownQuestIds) add("project ${p.id} unknown quest ${r.questId}")
                        if (r.count <= 0) add("project ${p.id} non-positive requirement")
                    }
                    is UnlockRequirement.ProjectCompleted ->
                        if (catalog.project(r.projectId) == null || r.projectId == p.id) add("project ${p.id} bad prerequisite")
                    is UnlockRequirement.ActiveDays -> if (r.days <= 0) add("project ${p.id} non-positive requirement")
                    is UnlockRequirement.StreakDays -> if (r.days <= 0) add("project ${p.id} non-positive requirement")
                    is UnlockRequirement.LifetimeEarned -> if (r.coins <= 0) add("project ${p.id} non-positive requirement")
                }
            }
        }
    }
}
