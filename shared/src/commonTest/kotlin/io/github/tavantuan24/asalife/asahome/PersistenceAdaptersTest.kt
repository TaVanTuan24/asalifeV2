package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.toGeometryDef
import io.github.tavantuan24.asalife.asahome.catalog.toSnapshot
import io.github.tavantuan24.asalife.asahome.data.AsaHomeLayers
import io.github.tavantuan24.asalife.asahome.data.GridCell
import io.github.tavantuan24.asalife.asahome.data.LayoutCheckContext
import io.github.tavantuan24.asalife.asahome.data.LayoutRejectReason
import io.github.tavantuan24.asalife.asahome.data.PlacementRecord
import io.github.tavantuan24.asalife.asahome.projects.ExpansionRoomGeometry
import io.github.tavantuan24.asalife.asahome.projects.HomeUnlocks
import io.github.tavantuan24.asalife.asahome.data.HomeGrid
import io.github.tavantuan24.asalife.asahome.data.RoomGeometryProvider
import io.github.tavantuan24.asalife.asahome.data.RoomRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PersistenceAdaptersTest {
    private val catalog = AsaHomeCatalog.default
    private val snapshot = catalog.toSnapshot()

    @Test
    fun snapshot_carriesEveryHouseRoomAndFurnitureRow() {
        assertEquals(AsaHomeCatalog.VERSION, snapshot.catalogVersion)
        assertEquals(5, snapshot.houses.size)
        assertEquals(catalog.rooms.size, snapshot.rooms.size)
        assertEquals(catalog.furniture.size, snapshot.furniture.size)
        assertTrue(snapshot.furniture.all { it.layer in AsaHomeLayers.ALL && it.price > 0 })
        val starter = snapshot.rooms.single { it.roomId == "starter_main" }
        assertEquals(listOf(GridCell(0, 4)), starter.doorTiles)
        val bed = snapshot.furniture.single { it.id == "bed_single_pink" }
        assertEquals("SLEEP", bed.interaction)
        assertEquals("N", bed.interactionSpots.single().facing)
        // Round trip for geometry keeps footprint/rotations/layer/spots.
        catalog.furniture.forEach { def ->
            val back = snapshot.furniture.single { it.id == def.id }.toGeometryDef()!!
            assertEquals(
                listOf(def.footprint, def.allowedRotationsMask, def.layer, def.walkable, def.hasSurface, def.interaction, def.interactionSpots),
                listOf(back.footprint, back.allowedRotationsMask, back.layer, back.walkable, back.hasSurface, back.interaction, back.interactionSpots),
            )
        }
        assertNull(bed.copy(layer = "CEILING").toGeometryDef())
    }

    private fun placement(
        id: String, furnitureId: String, x: Int, y: Int, rot: Int = 0, roomId: String = "starter_main", layer: String = AsaHomeLayers.FLOOR,
    ) = PlacementRecord(id, "u", "starter_room", roomId, furnitureId, x, y, rot, layer, null, 0, 0)

    private val baseRoom get() = snapshot.rooms.single { it.roomId == "starter_main" }

    private fun context(candidate: PlacementRecord, vararg others: PlacementRecord, room: RoomRecord = baseRoom) = LayoutCheckContext(
        room = room,
        candidate = candidate,
        furniture = snapshot.furniture.single { it.id == candidate.furnitureId },
        others = others.toList(),
        catalog = snapshot.furniture.associateBy { it.id },
    )

    @Test
    fun expansionGeometry_widensOnlyExpandedRooms_andSatisfiesTheProviderContract() {
        val geometry = ExpansionRoomGeometry(catalog)
        assertEquals(baseRoom, RoomGeometryProvider.resolve(geometry, baseRoom, emptySet()))
        // Unrelated completed projects (other house / other kinds) do not change the room.
        assertEquals(baseRoom, RoomGeometryProvider.resolve(geometry, baseRoom, setOf("expand_room:studio_main", AsaHomeCatalog.UPGRADE_STARTER_BED)))
        val expanded = RoomGeometryProvider.resolve(geometry, baseRoom, setOf("expand_room:starter_main"))
        assertEquals(baseRoom.gridWidth + 2 to baseRoom.gridHeight + 2, expanded.gridWidth to expanded.gridHeight)
        assertEquals(baseRoom.copy(gridWidth = expanded.gridWidth, gridHeight = expanded.gridHeight), expanded)
        // Every expansion in the catalog stays within the 1..16 contract (resolve() would fall back to base otherwise).
        val all = catalog.projects.map { it.id }.toSet()
        snapshot.rooms.forEach { room ->
            val def = catalog.room(room.houseId, room.roomId)!!
            val grid = HomeUnlocks(catalog, all).roomGrid(def)
            assertEquals(grid.width to grid.height, RoomGeometryProvider.resolve(geometry, room, all).let { it.gridWidth to it.gridHeight }, room.roomId)
        }
        // Rooms unknown to the catalog keep their base geometry.
        val foreign = baseRoom.copy(roomId = "elsewhere")
        assertEquals(foreign, geometry.effectiveRoom(foreign, all))
    }

    @Test
    fun homeGrid_withExpandedGeometry_acceptsTilesOnlyAfterExpansion() {
        assertNull(HomeGrid.check(context(placement("a", "chair_desk_lavender", 2, 2))))
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, HomeGrid.check(context(placement("a", "chair_desk_lavender", 7, 7)))?.reason)
        assertEquals(
            LayoutRejectReason.COLLISION,
            HomeGrid.check(context(placement("a", "chair_desk_lavender", 2, 2), placement("b", "bed_single_pink", 1, 2)))?.reason,
        )
        assertEquals(
            LayoutRejectReason.ROTATION_UNSUPPORTED,
            HomeGrid.check(context(placement("a", "lamp_wall", 1, 0, rot = 2, layer = AsaHomeLayers.WALL)))?.reason,
        )
        // After "expand_room:starter_main" (6x6 -> 8x8) the same tile is valid although the persisted row is still 6x6.
        val expanded = RoomGeometryProvider.resolve(ExpansionRoomGeometry(catalog), baseRoom, setOf("expand_room:starter_main"))
        assertNull(HomeGrid.check(context(placement("a", "chair_desk_lavender", 7, 7), room = expanded)))
    }
}
