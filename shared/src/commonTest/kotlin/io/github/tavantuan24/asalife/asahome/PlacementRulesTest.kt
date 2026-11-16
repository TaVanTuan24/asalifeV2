package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.catalog.Facing
import io.github.tavantuan24.asalife.asahome.catalog.GridPos
import io.github.tavantuan24.asalife.asahome.placement.PlacedItem
import io.github.tavantuan24.asalife.asahome.placement.PlacementCandidate
import io.github.tavantuan24.asalife.asahome.placement.PlacementCheck
import io.github.tavantuan24.asalife.asahome.placement.PlacementError
import io.github.tavantuan24.asalife.asahome.placement.PlacementRules
import io.github.tavantuan24.asalife.asahome.placement.RoomGrid
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PlacementRulesTest {
    private val c = AsaHomeCatalog.default
    private fun def(id: String) = c.furniture(id)!!
    private val room = RoomGrid(6, 6, blocked = setOf(GridPos(5, 5)), doors = setOf(GridPos(0, 4)))

    private fun check(id: String, x: Int, y: Int, rot: Int = 0, existing: List<PlacedItem> = emptyList(), pid: String? = null, parent: String? = null) =
        PlacementRules.validate(room, PlacementCandidate(def(id), GridPos(x, y), rot, pid, parent), existing)

    private fun rejected(result: PlacementCheck): PlacementError = assertIs<PlacementCheck.Rejected>(result).error

    @Test
    fun rotation_swapsFootprintAndRespectsMask() {
        val sofa = def("sofa_two_seat_peach") // 2x1, all rotations
        assertEquals(setOf(GridPos(1, 1), GridPos(2, 1)), PlacementRules.occupiedTiles(sofa, GridPos(1, 1), 0))
        assertEquals(setOf(GridPos(1, 1), GridPos(1, 2)), PlacementRules.occupiedTiles(sofa, GridPos(1, 1), 1))
        assertIs<PlacementCheck.Ok>(check("sofa_two_seat_peach", 2, 2, 3))
        // Round rug is fixed; wall items only use rotations 0/1.
        assertEquals(PlacementError.ROTATION_UNSUPPORTED, rejected(check("rug_round_pink", 2, 2, 1)))
        assertEquals(PlacementError.ROTATION_UNSUPPORTED, rejected(check("wall_clock_cat", 2, 0, 2)))
        assertEquals(PlacementError.ROTATION_UNSUPPORTED, rejected(check("chair_wood_pastel", 2, 2, 4)))
        assertEquals(PlacementError.ROTATION_UNSUPPORTED, rejected(check("chair_wood_pastel", 2, 2, -1)))
    }

    @Test
    fun bounds_blockedAndDoorTiles() {
        assertIs<PlacementCheck.Ok>(check("bed_single_pink", 4, 3)) // 1x2 at (4,3)-(4,4)
        assertEquals(PlacementError.OUT_OF_BOUNDS, rejected(check("bed_single_pink", 5, 5)))
        assertEquals(PlacementError.OUT_OF_BOUNDS, rejected(check("bed_single_pink", -1, 0)))
        assertEquals(PlacementError.OUT_OF_BOUNDS, rejected(check("bed_single_pink", 5, 4))) // covers blocked (5,5)
        assertEquals(PlacementError.OUT_OF_BOUNDS, rejected(check("chair_wood_pastel", 0, 4))) // door
        assertEquals(PlacementError.OUT_OF_BOUNDS, rejected(check("bed_single_pink", 5, 0, 1))) // rotated 2x1 leaves the grid
    }

    @Test
    fun overlap_onFloor_exceptRugUnderFurniture() {
        val bed = PlacedItem("bed", def("bed_single_pink"), GridPos(2, 2), 0)
        assertEquals(PlacementError.COLLISION, rejected(check("chair_wood_pastel", 2, 3, existing = listOf(bed))))
        assertIs<PlacementCheck.Ok>(check("rug_round_pink", 1, 2, existing = listOf(bed)))
        val rug = PlacedItem("rug", def("rug_round_pink"), GridPos(1, 1), 0)
        assertIs<PlacementCheck.Ok>(check("bed_single_pink", 2, 2, existing = listOf(rug)))
        assertEquals(PlacementError.COLLISION, rejected(check("rug_rect_cream", 0, 0, existing = listOf(rug))))
    }

    @Test
    fun move_ignoresItselfButNotOthers() {
        val bed = PlacedItem("bed", def("bed_single_pink"), GridPos(2, 2), 0)
        val chair = PlacedItem("chair", def("chair_wood_pastel"), GridPos(4, 2), 0)
        assertIs<PlacementCheck.Ok>(check("bed_single_pink", 2, 3, existing = listOf(bed, chair), pid = "bed"))
        assertEquals(PlacementError.COLLISION, rejected(check("bed_single_pink", 4, 1, existing = listOf(bed, chair), pid = "bed")))
    }

    @Test
    fun wallItems_mustHangOnTheirBackWall_andNotOverlapOnTheSameWall() {
        assertIs<PlacementCheck.Ok>(check("wall_painting_sunset", 1, 0, 0))
        assertIs<PlacementCheck.Ok>(check("wall_painting_sunset", 0, 1, 1))
        assertEquals(PlacementError.OUT_OF_BOUNDS, rejected(check("wall_painting_sunset", 1, 1, 0)))
        assertEquals(PlacementError.OUT_OF_BOUNDS, rejected(check("wall_painting_sunset", 1, 0, 1)))
        assertEquals(PlacementError.COLLISION, rejected(check("wall_clock_cat", 0, 4, 1))) // over the door
        val painting = PlacedItem("p", def("wall_painting_sunset"), GridPos(0, 0), 0)
        assertEquals(PlacementError.COLLISION, rejected(check("wall_clock_cat", 1, 0, 0, listOf(painting))))
        assertIs<PlacementCheck.Ok>(check("wall_clock_cat", 0, 0, 1, listOf(painting))) // corner tile, other wall
        // Wall items do not collide with floor furniture below them.
        val shelf = PlacedItem("s", def("bookshelf_tall"), GridPos(1, 0), 0)
        assertIs<PlacementCheck.Ok>(check("wall_painting_sunset", 1, 0, 0, listOf(shelf)))
    }

    @Test
    fun surfaceItems_needAParentWithASurface() {
        val desk = PlacedItem("desk", def("desk_study_white"), GridPos(2, 2), 0)
        val bed = PlacedItem("bed", def("bed_single_pink"), GridPos(4, 2), 0)
        assertIs<PlacementCheck.Ok>(check("lamp_desk_bunny", 3, 2, existing = listOf(desk, bed), parent = "desk"))
        assertEquals(PlacementError.INVALID_OPERATION, rejected(check("lamp_desk_bunny", 3, 2, existing = listOf(desk))))
        assertEquals(PlacementError.INVALID_OPERATION, rejected(check("lamp_desk_bunny", 4, 2, existing = listOf(desk, bed), parent = "bed")))
        assertEquals(PlacementError.INVALID_OPERATION, rejected(check("lamp_desk_bunny", 4, 2, existing = listOf(desk), parent = "ghost")))
        assertEquals(PlacementError.OUT_OF_BOUNDS, rejected(check("lamp_desk_bunny", 4, 2, existing = listOf(desk, bed), parent = "desk")))
        val lamp = PlacedItem("lamp", def("lamp_desk_bunny"), GridPos(2, 2), 0, parentPlacementId = "desk")
        assertEquals(PlacementError.COLLISION, rejected(check("plant_succulent_pot", 2, 2, existing = listOf(desk, lamp), parent = "desk")))
        assertIs<PlacementCheck.Ok>(check("plant_succulent_pot", 3, 2, existing = listOf(desk, lamp), parent = "desk"))
        assertEquals(PlacementError.INVALID_OPERATION, rejected(check("chair_wood_pastel", 1, 1, parent = "desk", existing = listOf(desk))))
        // A parent with children cannot be moved away; rotating in place also moves its tiles.
        assertEquals(PlacementError.INVALID_OPERATION, rejected(check("desk_study_white", 2, 3, existing = listOf(desk, lamp), pid = "desk")))
        assertIs<PlacementCheck.Ok>(check("desk_study_white", 2, 2, existing = listOf(desk, lamp), pid = "desk"))
        assertEquals(listOf("lamp"), PlacementRules.childrenOf("desk", listOf(desk, lamp)))
    }

    @Test
    fun interactionSpots_rotateWithTheItem() {
        val bed = def("bed_single_pink") // 1x2, spot (1,0) facing W
        assertEquals(listOf(GridPos(3, 2) to Facing.W), PlacementRules.interactionSpots(bed, GridPos(2, 2), 0))
        // rot 1: footprint 2x1; offset (1,0) -> (h-1-dy, dx) = (1, 1); facing W -> N
        assertEquals(listOf(GridPos(3, 3) to Facing.N), PlacementRules.interactionSpots(bed, GridPos(2, 2), 1))
        assertEquals(listOf(GridPos(1, 3) to Facing.E), PlacementRules.interactionSpots(bed, GridPos(2, 2), 2))
        assertEquals(listOf(GridPos(2, 1) to Facing.S), PlacementRules.interactionSpots(bed, GridPos(2, 2), 3))
        // Four rotations bring the offset back.
        repeat(4) { r -> assertEquals(PlacementRules.rotateOffset(0, 0, 1, 1, r), 0 to 0) }
    }

    @Test
    fun walkability_andReachabilityWarning() {
        val rug = PlacedItem("rug", def("rug_round_pink"), GridPos(0, 0), 0)
        val bed = PlacedItem("bed", def("bed_single_pink"), GridPos(2, 0), 0)
        val walk = PlacementRules.walkableTiles(room, listOf(rug, bed))
        assertTrue(GridPos(0, 0) in walk) // rug is walkable
        assertTrue(GridPos(2, 0) !in walk && GridPos(2, 1) !in walk && GridPos(5, 5) !in walk)
        assertEquals(36 - 2 - 1, walk.size)
        // Three 2x1 wardrobes across row y = 2 cut the bed's spot (3,0) off from the door (0,4).
        val cut = listOf(
            PlacedItem("w1", def("wardrobe_cream"), GridPos(0, 2), 0),
            PlacedItem("w2", def("wardrobe_cream"), GridPos(2, 2), 0),
        )
        val result = check("wardrobe_cream", 4, 2, existing = cut + bed)
        assertEquals(PlacementCheck.Ok(blocksPath = true), result) // ADR-007: warning, not an error
        assertEquals(PlacementCheck.Ok(blocksPath = false), check("wardrobe_cream", 4, 4, existing = cut + bed))
    }
}
