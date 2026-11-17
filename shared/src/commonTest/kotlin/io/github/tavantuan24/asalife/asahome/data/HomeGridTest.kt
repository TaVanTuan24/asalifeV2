package io.github.tavantuan24.asalife.asahome.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeGridTest {
    private fun def(id: String, w: Int, h: Int, mask: Int = 0b1111, layer: String = AsaHomeLayers.FLOOR, surface: Boolean = false, walkable: Boolean = false, spots: List<InteractionSpot> = emptyList(), interaction: String? = null) =
        FurnitureRecord(id, id, "DECOR", 10L, w, h, mask, layer, surface, walkable, interaction, spots, "s.$id", 0, true, 1)

    private val room = RoomRecord("h", "r", "r", 6, 4, listOf(GridCell(0, 0)), listOf(GridCell(0, 3)), "w", "f", true, 0)
    private val bed = def("bed", 2, 1, mask = 0b0101, spots = listOf(InteractionSpot(0, 1, "N")))
    private val chair = def("chair", 1, 1)
    private val rug = def("rug", 2, 2, walkable = true)
    private val shelf = def("shelf", 2, 1, layer = AsaHomeLayers.WALL)
    private val desk = def("desk", 2, 1, surface = true)
    private val lamp = def("lamp", 1, 1, layer = AsaHomeLayers.SURFACE)
    private val catalog = listOf(bed, chair, rug, shelf, desk, lamp).associateBy { it.id }

    private fun p(id: String, f: FurnitureRecord, x: Int, y: Int, rot: Int = 0, parent: String? = null) =
        PlacementRecord(id, "u", "h", "r", f.id, x, y, rot, f.layer, parent, 0, 0)

    private fun check(candidate: PlacementRecord, vararg others: PlacementRecord, inRoom: RoomRecord = room) =
        HomeGrid.check(LayoutCheckContext(inRoom, candidate, catalog.getValue(candidate.furnitureId), others.toList(), catalog))

    @Test
    fun rotatedFootprint_swapsWidthAndHeight_andStartsAtPos() {
        assertEquals(listOf(GridCell(2, 1), GridCell(3, 1)), HomeGrid.cells(p("a", bed, 2, 1), bed))
        assertEquals(listOf(GridCell(2, 1), GridCell(2, 2)), HomeGrid.cells(p("a", bed, 2, 1, rot = 1), bed))
        assertEquals(2 to 1, HomeGrid.rotatedSize(bed, 2))
        assertEquals(1 to 2, HomeGrid.rotatedSize(bed, 3))
    }

    @Test
    fun rotationMask_boundsBlockedAndDoorTiles_areHardErrors() {
        assertNull(check(p("a", bed, 1, 1, rot = 2)))
        assertEquals(LayoutRejectReason.ROTATION_UNSUPPORTED, check(p("a", bed, 1, 1, rot = 1))?.reason)
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, check(p("a", bed, 5, 1))?.reason)
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, check(p("a", chair, -1, 1))?.reason)
        assertEquals(HomeGrid.DETAIL_BLOCKED, check(p("a", chair, 0, 0))?.detail)
        assertEquals(HomeGrid.DETAIL_DOOR, check(p("a", chair, 0, 3))?.detail)
        assertEquals(HomeGrid.DETAIL_DOOR, check(p("a", shelf, 0, 2, rot = 1))?.detail, "wall items cannot cover a door either")
    }

    @Test
    fun sameLayerOverlap_followsAdr009_rugUnderBedAllowed_rugOverRugRejected() {
        val placedBed = p("bed1", bed, 1, 1)
        assertEquals(HomeGrid.DETAIL_OVERLAP, check(p("c", chair, 2, 1), placedBed)?.detail)
        assertNull(check(p("r", rug, 2, 1), placedBed), "ADR-009: walkable rug under a non-walkable bed")
        assertNull(check(p("c", chair, 3, 2), p("r1", rug, 2, 1)), "ADR-009: non-walkable on top of a rug")
        assertEquals(HomeGrid.DETAIL_OVERLAP, check(p("r2", rug, 3, 2), p("r1", rug, 2, 1))?.detail, "rug over rug")
        assertNull(check(p("c", chair, 3, 1), placedBed))
        assertNull(check(p("s", shelf, 1, 0), p("bed0", bed, 1, 0)), "WALL and FLOOR layers do not collide")
        assertNull(check(placedBed.copy(gridX = 2), placedBed), "moving an item ignores its own old cells")
    }

    @Test
    fun wallItems_mustSitOnABackWallEdge_withRotationImpliedByTheEdge() {
        assertNull(check(p("s", shelf, 2, 0, rot = 0)), "+x wall: y == 0")
        assertNull(check(p("s", shelf, 0, 1, rot = 1)), "+y wall: x == 0")
        fun detail(placement: PlacementRecord) = check(placement)?.let { it.reason to it.detail }
        val notOnWall = LayoutRejectReason.INVALID_PLACEMENT to HomeGrid.DETAIL_NOT_ON_WALL
        assertEquals(notOnWall, detail(p("s", shelf, 2, 1, rot = 0)))
        assertEquals(notOnWall, detail(p("s", shelf, 1, 1, rot = 1)))
        assertEquals(notOnWall, detail(p("s", shelf, 0, 1, rot = 0)), "rotation 0 on the +y wall sticks out into the room")
        assertEquals(notOnWall, detail(p("s", shelf, 2, 0, rot = 2)), "rotations 2/3 face away from the room")
        assertEquals(notOnWall, detail(p("s", shelf, 0, 1, rot = 3)))
        assertEquals(HomeGrid.DETAIL_OVERLAP, check(p("s2", shelf, 3, 0), p("s1", shelf, 2, 0))?.detail)
        assertEquals("invalid_placement", LayoutRejectReason.INVALID_PLACEMENT.wire)
    }

    @Test
    fun surfaceItems_mustSitInsideASurfaceParent() {
        val placedDesk = p("desk1", desk, 2, 2)
        val placedChair = p("chair1", chair, 4, 2)
        assertNull(check(p("l", lamp, 3, 2, parent = "desk1"), placedDesk))
        assertEquals(HomeGrid.DETAIL_OUTSIDE_PARENT, check(p("l", lamp, 4, 2, parent = "desk1"), placedDesk)?.detail)
        assertEquals(HomeGrid.DETAIL_NEEDS_SURFACE, check(p("l", lamp, 4, 2, parent = "chair1"), placedChair)?.detail)
        assertEquals(HomeGrid.DETAIL_NEEDS_SURFACE, check(p("l", lamp, 2, 2))?.detail)
        val first = p("l1", lamp, 2, 2, parent = "desk1")
        assertEquals(HomeGrid.DETAIL_OVERLAP, check(p("l2", lamp, 2, 2, parent = "desk1"), placedDesk, first)?.detail)
    }

    @Test
    fun interactionSpotsAndFacing_rotateClockwise_andFourTurnsAreIdentity() {
        assertEquals(GridCell(0, 1), HomeGrid.rotateOffset(0, 1, 2, 1, 0))
        assertEquals(GridCell(-1, 0), HomeGrid.rotateOffset(0, 1, 2, 1, 1))
        assertEquals(GridCell(1, -1), HomeGrid.rotateOffset(0, 1, 2, 1, 2))
        assertEquals(GridCell(0, 1), HomeGrid.rotateOffset(0, 1, 2, 1, 4))
        assertEquals("E", HomeGrid.rotateFacing("N", 1))
        assertEquals("N", HomeGrid.rotateFacing("W", 1))
        assertEquals("S", HomeGrid.rotateFacing("N", 2))
        assertEquals(listOf(GridCell(3, 2) to "N"), HomeGrid.interactionCells(p("b", bed, 3, 1), bed))
        assertEquals(listOf(GridCell(4, 0) to "S"), HomeGrid.interactionCells(p("b", bed, 3, 1, rot = 2), bed))
    }

    @Test
    fun readSpots_flipToTheNearSideWhenBehindTheFootprint() {
        val wide = def("bookshelf_wide", 1, 2, spots = listOf(InteractionSpot(1, 0, "W")), interaction = "READ")
        val open = def("bookshelf_open", 1, 1, spots = listOf(InteractionSpot(1, 0, "W")), interaction = "READ")
        val sit = def("sofa", 1, 2, spots = listOf(InteractionSpot(1, 0, "W")), interaction = "SIT")
        val at = { rot: Int, item: FurnitureRecord -> HomeGrid.interactionCells(p("s", item, 2, 2, rot = rot), item) }
        assertEquals(listOf(GridCell(3, 2) to "W"), at(0, wide))
        assertEquals(listOf(GridCell(3, 3) to "N"), at(1, wide))
        assertEquals(listOf(GridCell(1, 3) to "E"), at(2, wide))
        assertEquals(listOf(GridCell(2, 3) to "N"), at(3, wide), "bookshelf_wide r3 stands in front (2,3) N, not behind (2,1) S")
        assertEquals(listOf(GridCell(3, 2) to "W"), at(0, open))
        assertEquals(listOf(GridCell(2, 3) to "N"), at(1, open))
        assertEquals(listOf(GridCell(3, 2) to "W"), at(2, open), "1x1 shelf r2 flipped from far (1,2) E")
        assertEquals(listOf(GridCell(2, 3) to "N"), at(3, open), "1x1 shelf r3 flipped from far (2,1) S")
        assertEquals(listOf(GridCell(2, 1) to "S"), at(3, sit), "SIT r3 is not remapped")
        assertEquals(
            listOf(GridCell(6, 3) to "E"),
            HomeGrid.interactionCells(p("s", wide, 7, 2, rot = 2), wide),
            "existing rot2 approach (6,3) E is unchanged",
        )
    }

    @Test
    fun blockingTheOnlyPath_isAWarning_notAnError() {
        val open = RoomRecord("h", "r", "r", 5, 3, emptyList(), listOf(GridCell(0, 1)), "w", "f", true, 0)
        val placedBed = p("bed1", bed, 3, 0) // spot (3,1)
        val wall = listOf(p("c0", chair, 1, 0), p("c1", chair, 1, 1))
        val closing = p("c2", chair, 1, 2)
        val partial = LayoutCheckContext(open, closing.copy(gridX = 4, gridY = 2), chair, wall + placedBed, catalog)
        assertEquals(emptyList(), HomeGrid.warnings(partial))
        val closed = LayoutCheckContext(open, closing, chair, wall + placedBed, catalog)
        assertNull(HomeGrid.check(closed))
        assertEquals(listOf("bed1"), HomeGrid.unreachableSpots(closed))
        assertEquals(listOf(HomeGrid.WARNING_BLOCKS_PATH), HomeGrid.warnings(closed))
        val walkableWall = LayoutCheckContext(open, p("r", rug, 1, 1), rug, listOf(p("c0", chair, 1, 0), placedBed), catalog)
        assertEquals(emptyList(), HomeGrid.warnings(walkableWall), "rugs are walkable")
    }
}
