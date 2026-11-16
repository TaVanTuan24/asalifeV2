package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.toGeometryDef
import io.github.tavantuan24.asalife.asahome.catalog.toSnapshot
import io.github.tavantuan24.asalife.asahome.data.AsaHomeLayers
import io.github.tavantuan24.asalife.asahome.data.GridCell
import io.github.tavantuan24.asalife.asahome.data.LayoutCheckContext
import io.github.tavantuan24.asalife.asahome.data.LayoutRejectReason
import io.github.tavantuan24.asalife.asahome.data.PlacementRecord
import io.github.tavantuan24.asalife.asahome.projects.ExpandedRoomLayoutChecker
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
        assertEquals("W", bed.interactionSpots.single().facing)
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

    private fun placement(id: String, furnitureId: String, x: Int, y: Int, rot: Int = 0, roomId: String = "starter_main") =
        PlacementRecord(id, "u", "starter_room", roomId, furnitureId, x, y, rot, AsaHomeLayers.FLOOR, null, 0, 0)

    private fun context(candidate: PlacementRecord, vararg others: PlacementRecord) = LayoutCheckContext(
        room = snapshot.rooms.single { it.roomId == candidate.roomId },
        candidate = candidate,
        furniture = snapshot.furniture.single { it.id == candidate.furnitureId },
        others = others.toList(),
        catalog = snapshot.furniture.associateBy { it.id },
    )

    @Test
    fun expandedChecker_delegatesToHomeGrid_withTheExpandedRoomSize() {
        val base = ExpandedRoomLayoutChecker(catalog, emptySet())
        assertNull(base.check(context(placement("a", "chair_wood_pastel", 2, 2))))
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, base.check(context(placement("a", "chair_wood_pastel", 7, 7)))?.reason)
        assertEquals(
            LayoutRejectReason.COLLISION,
            base.check(context(placement("a", "chair_wood_pastel", 2, 2), placement("b", "bed_single_pink", 2, 1)))?.reason,
        )
        assertEquals(LayoutRejectReason.ROTATION_UNSUPPORTED, base.check(context(placement("a", "rug_round_pink", 1, 1, rot = 2)))?.reason)
        // After "expand_room:starter_main" (6x6 -> 8x8) the same tile is valid although the persisted row is still 6x6.
        val expanded = ExpandedRoomLayoutChecker(catalog, setOf("expand_room:starter_main"))
        assertNull(expanded.check(context(placement("a", "chair_wood_pastel", 7, 7))))
    }
}
