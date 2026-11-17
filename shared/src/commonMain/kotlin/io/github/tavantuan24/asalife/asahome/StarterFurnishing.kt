package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.data.FurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.HomeRepository
import io.github.tavantuan24.asalife.asahome.data.LayoutChange
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * ADR-016 starter furnishing: one free grant of six starter items (no wallet row, idempotent per
 * [GRANT_ID] through [FurnitureRepository.grantFree]) and, if the Starter Room is still empty, the same
 * items placed through the real layout path ([FurnitureRepository.applyLayoutRequest] + [geometry]),
 * so the result is validated, persisted and revisioned like any player edit.
 */
class StarterFurnishing(
    private val home: HomeRepository,
    private val furniture: FurnitureRepository,
    private val geometry: RoomGeometryProvider,
) {
    data class Item(val furnitureId: String, val x: Int, val y: Int, val rotation: Int = 0)

    sealed interface Outcome {
        /** Grant applied and [placed] items put in the empty Starter Room ([rejected] stayed in inventory). */
        data class Furnished(val placed: Int, val rejected: List<String>, val warnings: List<String>) : Outcome
        /** Grant applied now but the room already had items or is not active: items stay in inventory. */
        data object GrantedOnly : Outcome
        /** Grant was applied before (idempotent no-op). */
        data object AlreadyGranted : Outcome
    }

    @OptIn(ExperimentalUuidApi::class)
    suspend fun furnish(userId: String): Outcome {
        if (!furniture.grantFree(userId, GRANT_ID, ITEMS.groupingBy { it.furnitureId }.eachCount().mapValues { it.value.toLong() })) {
            return Outcome.AlreadyGranted
        }
        val state = home.state(userId) ?: return Outcome.GrantedOnly
        if (state.activeHouseId != AsaHomeCatalog.STARTER_ROOM) return Outcome.GrantedOnly
        val inRoom = furniture.placements(userId, AsaHomeCatalog.STARTER_ROOM).filter { it.roomId == ROOM_ID }
        if (inRoom.isNotEmpty()) return Outcome.GrantedOnly
        var revision = state.layoutRevision
        var placed = 0
        val rejected = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        for (item in ITEMS) {
            val result = furniture.applyLayoutRequest(
                userId,
                LayoutChange.Place(Uuid.random().toString(), revision, item.furnitureId, ROOM_ID, item.x, item.y, item.rotation),
                geometry,
            )
            revision = result.revision
            if (result.accepted) placed++ else rejected += "${item.furnitureId}:${result.rejection?.reason}:${result.rejection?.detail}"
            warnings += result.warnings
        }
        return Outcome.Furnished(placed, rejected, warnings.distinct())
    }

    companion object {
        const val GRANT_ID = "asahome_starter_furniture_v1"
        const val ROOM_ID = "starter_main"

        /** 6×6 room, door (0,4). Spots: bed (1,1)N, sofa (2,2)W on the rug, bookshelf (5,0)W. */
        val ITEMS: List<Item> = listOf(
            Item("bed_single_pink", 1, 0),
            Item("lamp_round_floor", 0, 0),
            Item("bookshelf_open", 4, 0),
            Item("rug_round_pink", 2, 2),
            Item("sofa_pink", 1, 2),
            Item("table_coffee_wood", 3, 3),
            Item("plant_potted", 5, 5),
        )
    }
}
