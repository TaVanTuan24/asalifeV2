package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.data.FurnitureRepository
import io.github.tavantuan24.asalife.asahome.data.HomeRepository
import io.github.tavantuan24.asalife.asahome.data.LayoutChange
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Default furniture for paid houses so a newly bought (or already owned empty) house is never a
 * bare grid. Each house has its own idempotent [grantId]. Placement uses the real layout path,
 * and only fills rooms that are still empty. The Starter Room stays with [StarterFurnishing].
 *
 * [FurnitureRepository.applyLayoutRequest] only edits the *active* house, so this temporarily
 * selects the target house, then restores the previous active room.
 */
class DefaultHouseFurnishing(
    private val home: HomeRepository,
    private val furniture: FurnitureRepository,
    private val geometry: RoomGeometryProvider,
) {
    data class Item(val furnitureId: String, val roomId: String, val x: Int, val y: Int, val rotation: Int = 0)

    data class HouseResult(val houseId: String, val placed: Int, val rejected: List<String>, val alreadyGranted: Boolean)

    @OptIn(ExperimentalUuidApi::class)
    suspend fun furnishOwned(userId: String): List<HouseResult> {
        val previous = home.state(userId)
        val out = mutableListOf<HouseResult>()
        for (owned in home.ownedHouses(userId)) {
            val layout = LAYOUTS[owned.houseId] ?: continue
            out += furnishHouse(userId, owned.houseId, layout)
        }
        if (previous != null) {
            val now = home.state(userId)
            if (now != null && (now.activeHouseId != previous.activeHouseId || now.activeRoomId != previous.activeRoomId)) {
                home.setActive(userId, previous.activeHouseId, previous.activeRoomId)
            }
        }
        return out
    }

    @OptIn(ExperimentalUuidApi::class)
    private suspend fun furnishHouse(userId: String, houseId: String, items: List<Item>): HouseResult {
        val quantities = items.groupingBy { it.furnitureId }.eachCount().mapValues { it.value.toLong() }
        if (!furniture.grantFree(userId, grantId(houseId), quantities)) {
            return HouseResult(houseId, 0, emptyList(), alreadyGranted = true)
        }
        if (home.setActive(userId, houseId, items.first().roomId) == null) {
            return HouseResult(houseId, 0, listOf("setActive:$houseId"), alreadyGranted = false)
        }
        val state = home.state(userId) ?: return HouseResult(houseId, 0, listOf("no_state"), alreadyGranted = false)
        var revision = state.layoutRevision
        var placed = 0
        val rejected = mutableListOf<String>()
        val occupiedRooms = furniture.placements(userId, houseId).map { it.roomId }.toSet()
        for (item in items) {
            if (item.roomId in occupiedRooms) continue
            val result = furniture.applyLayoutRequest(
                userId,
                LayoutChange.Place(Uuid.random().toString(), revision, item.furnitureId, item.roomId, item.x, item.y, item.rotation),
                geometry,
            )
            revision = result.revision
            if (result.accepted) placed++ else rejected += "${item.furnitureId}@${item.roomId}:${result.rejection?.reason}:${result.rejection?.detail}"
        }
        return HouseResult(houseId, placed, rejected, alreadyGranted = false)
    }

    companion object {
        fun grantId(houseId: String): String = "asahome_house_furniture_${houseId}_v1"

        /**
         * Default-unlocked rooms only. Positions stay off door tiles and known blocked tiles.
         * Items are granted free (not charged); prefer furniture the house's tier already unlocks.
         */
        val LAYOUTS: Map<String, List<Item>> = mapOf(
            AsaHomeCatalog.COZY_STUDIO to listOf(
                Item("bed_single_mint", "studio_main", 1, 0),
                Item("lamp_round_floor", "studio_main", 0, 0),
                Item("bookshelf_open", "studio_main", 7, 0),
                Item("rug_round_pink", "studio_main", 3, 3),
                Item("sofa_mint", "studio_main", 2, 3),
                Item("table_coffee_wood", "studio_main", 5, 3),
                Item("desk_wood", "studio_main", 7, 1),
                Item("plant_potted", "studio_main", 7, 6),
            ),
            AsaHomeCatalog.MODERN_APARTMENT to listOf(
                Item("rug_rect_mint", "apt_living", 3, 3),
                Item("sofa_pink", "apt_living", 2, 3),
                Item("armchair_peach", "apt_living", 6, 3),
                Item("table_coffee_wood", "apt_living", 5, 4),
                Item("lamp_round_floor", "apt_living", 1, 0),
                Item("bookshelf_open", "apt_living", 8, 0),
                Item("plant_potted", "apt_living", 9, 7),
                Item("bed_single_pink", "apt_bedroom", 2, 0),
                Item("side_table_drawers", "apt_bedroom", 4, 0),
                Item("lamp_square_floor", "apt_bedroom", 1, 0),
                Item("bookshelf_low", "apt_bedroom", 6, 0),
                Item("plant_potted", "apt_bedroom", 6, 5),
            ),
            AsaHomeCatalog.TOWNHOUSE to listOf(
                Item("rug_rect_mint", "town_living", 3, 4),
                Item("sofa_long_lavender", "town_living", 2, 4),
                Item("armchair_peach", "town_living", 8, 4),
                Item("table_coffee_glass", "town_living", 5, 5),
                Item("lamp_round_floor", "town_living", 1, 0),
                Item("bookshelf_wide", "town_living", 10, 0),
                Item("plant_potted", "town_living", 11, 9),
                Item("bed_double_lavender", "town_bedroom", 2, 0),
                Item("lamp_square_floor", "town_bedroom", 1, 0),
                Item("side_table_drawers", "town_bedroom", 4, 0),
                Item("bookshelf_open", "town_bedroom", 8, 0),
                Item("plant_potted", "town_bedroom", 8, 7),
                Item("table_cloth_pink", "town_kitchen", 3, 2),
                Item("chair_cushion_pink", "town_kitchen", 2, 2),
                Item("chair_desk_lavender", "town_kitchen", 5, 2),
                Item("kitchen_cabinet", "town_kitchen", 1, 0),
                Item("teddy_bear", "town_kitchen", 7, 6),
            ),
            AsaHomeCatalog.DREAM_VILLA to listOf(
                Item("rug_rect_mint", "villa_living", 3, 5),
                Item("sofa_long_lavender", "villa_living", 2, 5),
                Item("armchair_peach", "villa_living", 6, 5),
                Item("table_coffee_glass", "villa_living", 5, 6),
                Item("lamp_round_floor", "villa_living", 1, 0),
                Item("bookshelf_wide", "villa_living", 14, 0),
                Item("plant_potted", "villa_living", 15, 11),
                Item("bed_double_lavender", "villa_bedroom", 3, 0),
                Item("lamp_square_floor", "villa_bedroom", 2, 0),
                Item("side_table_drawers", "villa_bedroom", 5, 0),
                Item("rug_round_pink", "villa_bedroom", 4, 4),
                Item("bookshelf_open", "villa_bedroom", 11, 0),
                Item("plant_potted", "villa_bedroom", 11, 9),
                Item("desk_wood", "villa_study", 6, 1),
                Item("chair_desk_lavender", "villa_study", 5, 1),
                Item("bookshelf_wide", "villa_study", 8, 0),
                Item("lamp_square_floor", "villa_study", 1, 0),
                Item("teddy_bear", "villa_study", 8, 7),
                Item("plant_potted", "villa_balcony", 1, 0),
                Item("bench_cushion_butter", "villa_balcony", 4, 1),
                Item("stool_bar_mint", "villa_balcony", 7, 1),
                Item("rug_doormat", "villa_balcony", 9, 3),
            ),
        )
    }
}
