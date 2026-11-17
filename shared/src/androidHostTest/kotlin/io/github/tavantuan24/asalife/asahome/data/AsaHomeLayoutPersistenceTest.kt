package io.github.tavantuan24.asalife.asahome.data

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.exec
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeLayoutPersistenceTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    private suspend fun ready(vararg items: Pair<String, Long>): Triple<AsaHomeRepos, String, io.github.tavantuan24.asalife.data.local.AsaLifeDatabase> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        db.credit(userId, 10_000L)
        items.forEach { (id, qty) -> assertIs<PurchaseResult.Purchased>(repos.purchases.purchase(furnitureRequest(userId, id, qty))) }
        return Triple(repos, userId, db)
    }

    private suspend fun AsaHomeRepos.rev(userId: String) = home.state(userId)!!.layoutRevision

    @Test
    fun placeMoveRemove_persistAcrossReopen_andRevisionStrictlyIncreases() = runBlocking<Unit> {
        val (repos, userId, db) = ready("bed" to 1, "chair" to 2)
        val revisions = mutableListOf(repos.rev(userId))
        val bed = repos.furniture.applyLayout(userId, LayoutChange.Place(op(), revisions.last(), "bed", "main", 2, 2, 0), HomeGrid)
        assertTrue(bed.accepted, bed.toString())
        assertEquals(revisions.last() + 1, bed.revision)
        revisions += bed.revision
        val bedId = bed.upserts.single().id
        val chair = repos.furniture.applyLayout(userId, LayoutChange.Place(op(), revisions.last(), "chair", "main", 5, 5, 3), HomeGrid)
        assertTrue(chair.accepted, chair.toString())
        revisions += chair.revision
        val moved = repos.furniture.applyLayout(userId, LayoutChange.Move(op(), revisions.last(), bedId, 3, 4, 2), HomeGrid)
        assertTrue(moved.accepted, moved.toString())
        revisions += moved.revision
        val chairId = chair.upserts.single().id
        val removed = repos.furniture.applyLayout(userId, LayoutChange.Remove(op(), revisions.last(), chairId), HomeGrid)
        assertEquals(listOf(chairId), removed.removals)
        revisions += removed.revision
        assertEquals(revisions.sorted().distinct(), revisions, "I6: strictly increasing")

        db.close()
        val reopened = AsaHomeRepos(fixture.open(), fixture)
        val scene = reopened.home.loadScene(userId)!!
        assertEquals(revisions.last(), scene.state.layoutRevision)
        val placement = scene.placements.single()
        assertEquals(bedId, placement.id)
        assertEquals(Triple(3, 4, 2), Triple(placement.gridX, placement.gridY, placement.rotation))
        assertEquals("FLOOR", placement.layer)
        val chairInv = scene.inventory.single { it.furnitureId == "chair" }
        assertEquals(2L, chairInv.quantity)
        assertEquals(0L, chairInv.placed)
        assertEquals(1L, scene.inventory.single { it.furnitureId == "bed" }.placed)
        assertEquals(emptyList(), reopened.integrity.check(userId, TestCatalog.STARTER, HomeGrid))
    }

    @Test
    fun staleRevision_andInvalidOperationId_areRejectedWithoutWrites() = runBlocking<Unit> {
        val (repos, userId, _) = ready("chair" to 1)
        val rev = repos.rev(userId)
        val stale = repos.furniture.applyLayout(userId, LayoutChange.Place(op(), rev - 1, "chair", "main", 1, 1, 0), HomeGrid)
        assertEquals(LayoutRejectReason.STALE_REVISION, stale.rejection?.reason)
        assertEquals(rev, stale.revision)
        val badId = repos.furniture.applyLayout(userId, LayoutChange.Place("abc", rev, "chair", "main", 1, 1, 0), HomeGrid)
        assertEquals(LayoutRejectReason.INVALID_OPERATION, badId.rejection?.reason)
        assertEquals(emptyList(), repos.furniture.placements(userId, TestCatalog.STARTER))
        assertEquals(rev, repos.rev(userId))
    }

    @Test
    fun quantityRotationUnknownAndNotOwned_rejectionsMatchContractReasons() = runBlocking<Unit> {
        val (repos, userId, _) = ready("chair" to 1, "bed" to 1)
        val f = repos.furniture
        val r0 = repos.rev(userId)
        assertTrue(f.applyLayout(userId, LayoutChange.Place(op(), r0, "chair", "main", 1, 1, 0), HomeGrid).accepted)
        val r1 = repos.rev(userId)
        fun reason(result: LayoutResult) = result.rejection?.reason
        assertEquals(LayoutRejectReason.QUANTITY_EXCEEDED, reason(f.applyLayout(userId, LayoutChange.Place(op(), r1, "chair", "main", 3, 3, 0), HomeGrid)), "I2")
        assertEquals(LayoutRejectReason.ROTATION_UNSUPPORTED, reason(f.applyLayout(userId, LayoutChange.Place(op(), r1, "bed", "main", 3, 3, 1), HomeGrid)), "I4")
        assertEquals(LayoutRejectReason.ROTATION_UNSUPPORTED, reason(f.applyLayout(userId, LayoutChange.Place(op(), r1, "bed", "main", 3, 3, 4), HomeGrid)))
        assertEquals(LayoutRejectReason.UNKNOWN_FURNITURE, reason(f.applyLayout(userId, LayoutChange.Place(op(), r1, "ghost", "main", 3, 3, 0), HomeGrid)))
        assertEquals(LayoutRejectReason.NOT_OWNED, reason(f.applyLayout(userId, LayoutChange.Place(op(), r1, "desk", "main", 3, 3, 0), HomeGrid)))
        assertEquals(LayoutRejectReason.UNKNOWN_ROOM, reason(f.applyLayout(userId, LayoutChange.Place(op(), r1, "bed", "attic", 3, 3, 0), HomeGrid)))
        assertEquals(LayoutRejectReason.INVALID_OPERATION, reason(f.applyLayout(userId, LayoutChange.Move(op(), r1, "nope", 3, 3, 0), HomeGrid)))
        assertEquals(1, f.placements(userId, TestCatalog.STARTER).size)
        assertEquals(r1, repos.rev(userId))
    }

    @Test
    fun geometryRejectionFromHomeGrid_writesNothing_andAdr009Adr010Apply() = runBlocking<Unit> {
        val (repos, userId, _) = ready("bed" to 2, "rug" to 2, "wall_shelf" to 2)
        val f = repos.furniture
        assertTrue(f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "bed", "main", 2, 2, 0)).accepted)
        val rev = repos.rev(userId)
        fun reason(result: LayoutResult) = result.rejection?.reason
        assertEquals(LayoutRejectReason.COLLISION, reason(f.applyLayoutRequest(userId, LayoutChange.Place(op(), rev, "bed", "main", 3, 2, 0))), "I3 overlap")
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, reason(f.applyLayoutRequest(userId, LayoutChange.Place(op(), rev, "bed", "main", 7, 0, 0))))
        assertEquals(LayoutRejectReason.COLLISION, reason(f.applyLayoutRequest(userId, LayoutChange.Place(op(), rev, "bed", "main", 0, 0, 0))), "blocked tile")
        assertEquals(LayoutRejectReason.COLLISION, reason(f.applyLayoutRequest(userId, LayoutChange.Place(op(), rev, "bed", "main", 6, 7, 0))), "door tile")
        val offWall = f.applyLayoutRequest(userId, LayoutChange.Place(op(), rev, "wall_shelf", "main", 3, 3, 0))
        assertEquals(LayoutRejectReason.INVALID_PLACEMENT, offWall.rejection?.reason)
        assertEquals(HomeGrid.DETAIL_NOT_ON_WALL, offWall.rejection?.detail)
        assertEquals(rev, repos.rev(userId))
        val rug = f.applyLayoutRequest(userId, LayoutChange.Place(op(), rev, "rug", "main", 2, 2, 0))
        assertTrue(rug.accepted, "ADR-009: rug under the bed, $rug")
        val rugOverRug = f.applyLayoutRequest(userId, LayoutChange.Place(op(), rug.revision, "rug", "main", 3, 3, 0))
        assertEquals(LayoutRejectReason.COLLISION, rugOverRug.rejection?.reason, "two walkable items may not overlap")
        val shelf = f.applyLayoutRequest(userId, LayoutChange.Place(op(), rug.revision, "wall_shelf", "main", 0, 2, 1))
        assertTrue(shelf.accepted, "+y back wall, $shelf")
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER))
    }

    @Test
    fun replayOfAcceptedOperation_returnsOriginalResult_andReusedIdIsInvalid() = runBlocking<Unit> {
        val (repos, userId, _) = ready("chair" to 2)
        val operation = op()
        val change = LayoutChange.Place(operation, repos.rev(userId), "chair", "main", 1, 1, 0)
        val first = repos.furniture.applyLayout(userId, change, HomeGrid)
        assertTrue(first.accepted)
        assertEquals(first, repos.furniture.applyLayout(userId, change, HomeGrid))
        val reused = repos.furniture.applyLayout(userId, change.copy(x = 4), HomeGrid)
        assertEquals(LayoutRejectReason.INVALID_OPERATION, reused.rejection?.reason)
        assertEquals(1, repos.furniture.placements(userId, TestCatalog.STARTER).size)
        assertEquals(first.revision, repos.rev(userId))
    }

    @Test
    fun surfaceItemsNeedASurfaceParent_andRemovingParentReturnsChildren() = runBlocking<Unit> {
        val (repos, userId, _) = ready("desk" to 1, "lamp" to 1, "chair" to 1)
        val f = repos.furniture
        val noParent = f.applyLayout(userId, LayoutChange.Place(op(), repos.rev(userId), "lamp", "main", 2, 2, 0), HomeGrid)
        assertEquals("needs_surface", noParent.rejection?.detail)
        val chair = f.applyLayout(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 5, 5, 0), HomeGrid)
        val onChair = f.applyLayout(userId, LayoutChange.Place(op(), repos.rev(userId), "lamp", "main", 5, 5, 0, chair.upserts.single().id), HomeGrid)
        assertEquals(LayoutRejectReason.COLLISION, onChair.rejection?.reason)
        val desk = f.applyLayout(userId, LayoutChange.Place(op(), repos.rev(userId), "desk", "main", 2, 2, 0), HomeGrid)
        val deskId = desk.upserts.single().id
        val lamp = f.applyLayout(userId, LayoutChange.Place(op(), repos.rev(userId), "lamp", "main", 2, 2, 0, deskId), HomeGrid)
        assertTrue(lamp.accepted, lamp.toString())
        val moveParent = f.applyLayout(userId, LayoutChange.Move(op(), repos.rev(userId), deskId, 3, 3, 0), HomeGrid)
        assertEquals("has_surface_items", moveParent.rejection?.detail)
        val removed = f.applyLayout(userId, LayoutChange.Remove(op(), repos.rev(userId), deskId), HomeGrid)
        assertEquals(listOf(lamp.upserts.single().id, deskId), removed.removals)
        assertEquals(1, f.placements(userId, TestCatalog.STARTER).size)
        assertEquals(1L, f.inventory(userId).single { it.furnitureId == "lamp" }.stored)
    }

    @Test
    fun lockedRoomAndHouseSwitch_requireOwnershipAndCompletedProject() = runBlocking<Unit> {
        val (repos, userId, _) = ready("chair" to 1)
        assertNull(repos.home.setActive(userId, TestCatalog.STUDIO), "not owned")
        assertIs<PurchaseResult.Purchased>(repos.purchases.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.HOUSE, TestCatalog.STUDIO)))
        val before = repos.rev(userId)
        val switched = repos.home.setActive(userId, TestCatalog.STUDIO)!!
        assertEquals(TestCatalog.STUDIO, switched.activeHouseId)
        assertEquals("main", switched.activeRoomId)
        assertEquals(before + 1, switched.layoutRevision)
        assertNull(repos.home.setActive(userId, TestCatalog.STUDIO, "loft"), "locked")
        val locked = repos.furniture.applyLayout(userId, LayoutChange.Place(op(), switched.layoutRevision, "chair", "loft", 1, 1, 0), HomeGrid)
        assertEquals(LayoutRejectReason.NOT_OWNED, locked.rejection?.reason)
        assertEquals("room_locked", locked.rejection?.detail)
        val project = op()
        assertIs<PurchaseResult.Purchased>(repos.purchases.purchase(HomePurchaseRequest(userId, project, HomePurchaseKind.PROJECT, "unlock_room:loft", unitPrice = 100L, targetHouseId = TestCatalog.STUDIO)))
        assertTrue(repos.home.completeProject(userId, project))
        val placed = repos.furniture.applyLayout(userId, LayoutChange.Place(op(), switched.layoutRevision, "chair", "loft", 1, 1, 0), HomeGrid)
        assertTrue(placed.accepted, placed.toString())
        assertEquals("loft", repos.home.setActive(userId, TestCatalog.STUDIO, "loft")?.activeRoomId)
        assertTrue(repos.home.saveAsaPosition(userId, "loft", 2, 3, "S"))
        val state = repos.home.state(userId)!!
        assertEquals(Triple(2, 3, "S"), Triple(state.asaX, state.asaY, state.asaFacing))
        assertTrue(repos.home.setRoomAppearance(userId, TestCatalog.STUDIO, "loft", "wall.pink", "floor.oak"))
        assertTrue(!repos.home.setRoomAppearance(userId, "villa", "main", "wall.pink", "floor.oak"))
        assertEquals("wall.pink", repos.home.appearances(userId, TestCatalog.STUDIO).single().wallStyleId)
    }

    @Test
    fun applyLayoutRequest_usesHomeGrid_andBlockingThePathIsOnlyAWarning() = runBlocking<Unit> {
        val (repos, userId, _) = ready("bed" to 1, "chair" to 10)
        val f = repos.furniture
        // Bed in the far corner; its SLEEP spot (0,1) lands on (6,1).
        val bed = f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "bed", "main", 6, 0, 0))
        assertTrue(bed.accepted, bed.toString())
        assertEquals(emptyList(), bed.warnings)
        // A full wall of chairs on column x=4: the door (7,7) and the bed spot (6,1) are both east of it.
        var last: LayoutResult? = null
        for (y in 0..7) {
            last = f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 4, y, 0))
            assertTrue(last.accepted, last.toString())
        }
        assertEquals(emptyList(), last!!.warnings, "door and bed are on the same side of the wall")
        // Free two chairs, then box the spot in: its neighbours are the bed (6,0), (5,1), (7,1) and (6,2).
        val chairs = f.placements(userId, TestCatalog.STARTER).filter { it.furnitureId == "chair" }
        assertTrue(f.applyLayoutRequest(userId, LayoutChange.Remove(op(), repos.rev(userId), chairs[0].id)).accepted)
        assertTrue(f.applyLayoutRequest(userId, LayoutChange.Remove(op(), repos.rev(userId), chairs[1].id)).accepted)
        assertTrue(f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 6, 2, 0)).accepted)
        assertTrue(f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 5, 1, 0)).accepted)
        val boxed = f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 7, 1, 0))
        assertTrue(boxed.accepted, "ADR-007: warning, not an error")
        assertEquals(listOf(HomeGrid.WARNING_BLOCKS_PATH), boxed.warnings)
        val rot = f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 0, 7, 4))
        assertEquals(LayoutRejectReason.ROTATION_UNSUPPORTED, rot.rejection?.reason)
    }

    @Test
    fun expansionGeometryProvider_acceptsExpandedArea_onlyAfterCompletedProject() = runBlocking<Unit> {
        val (repos, userId, _) = ready("chair" to 2)
        val expand = RoomGeometryProvider { base, done ->
            if (base.roomId == "main" && "expand:starter_main" in done) base.copy(gridWidth = 10) else base
        }
        val f = repos.furniture
        fun reason(result: LayoutResult) = result.rejection?.reason
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, reason(f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 9, 1, 0))), "base size")
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, reason(f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 9, 1, 0), expand)), "project not done")
        val project = op()
        assertIs<PurchaseResult.Purchased>(repos.purchases.purchase(HomePurchaseRequest(userId, project, HomePurchaseKind.PROJECT, "expand:starter_main", unitPrice = 100L, targetHouseId = TestCatalog.STARTER)))
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, reason(f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 9, 1, 0), expand)), "ACTIVE is not COMPLETED")
        assertTrue(repos.home.completeProject(userId, project))
        val tooBig = RoomGeometryProvider { base, _ -> base.copy(gridWidth = 40) }
        assertEquals(LayoutRejectReason.OUT_OF_BOUNDS, reason(f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 9, 1, 0), tooBig)), "invalid provider output falls back to base")
        val placed = f.applyLayoutRequest(userId, LayoutChange.Place(op(), repos.rev(userId), "chair", "main", 9, 1, 0), expand)
        assertTrue(placed.accepted, placed.toString())
        val moved = f.applyLayout(userId, LayoutChange.Move(op(), repos.rev(userId), placed.upserts.single().id, 8, 2, 0), HomeGrid, expand)
        assertTrue(moved.accepted, moved.toString())
        assertEquals(10, repos.home.loadScene(userId, expand)!!.rooms.single().gridWidth)
        assertEquals(8, repos.home.loadScene(userId)!!.rooms.single().gridWidth)
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER, HomeGrid, expand))
        assertEquals(listOf("I3"), repos.integrity.check(userId, TestCatalog.STARTER).map { it.invariant }, "base geometry flags the expanded-area item")
    }

    @Test
    fun corruptedRows_areDetectedByIntegrityCheck_andReturnedToInventory() = runBlocking<Unit> {
        val (repos, userId, db) = ready("bed" to 1, "chair" to 1)
        assertTrue(repos.furniture.applyLayout(userId, LayoutChange.Place(op(), repos.rev(userId), "bed", "main", 2, 2, 0), HomeGrid).accepted)
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER, HomeGrid))
        // Simulate corruption written outside the repository (e.g. a buggy future migration).
        db.exec("INSERT INTO asahome_placements VALUES ('bad-rot', '$userId', 'starter_room', 'main', 'bed', 5, 5, 1, 'FLOOR', NULL, 1, 1)")
        db.exec("INSERT INTO asahome_placements VALUES ('bad-overlap', '$userId', 'starter_room', 'main', 'chair', 2, 2, 0, 'FLOOR', NULL, 1, 1)")
        db.exec("INSERT INTO asahome_placements VALUES ('bad-oob', '$userId', 'starter_room', 'main', 'chair', 40, 40, 0, 'FLOOR', NULL, 1, 1)")
        val violations = repos.integrity.check(userId, TestCatalog.STARTER, HomeGrid)
        val kinds = violations.map { it.invariant }.toSet()
        assertTrue(setOf("I2", "I3", "I4").all { it in kinds }, violations.toString())
        val rev = repos.rev(userId)
        val removed = repos.furniture.returnToInventory(userId, listOf("bad-rot", "bad-overlap", "bad-oob", "missing"))
        assertEquals(listOf("bad-rot", "bad-overlap", "bad-oob"), removed)
        assertEquals(rev + 1, repos.rev(userId))
        assertEquals(1L, repos.furniture.inventory(userId).single { it.furnitureId == "chair" }.quantity, "inventory untouched")
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER, HomeGrid))
    }

    @Test
    fun ledgerTampering_isReportedAsI1AndI7() = runBlocking<Unit> {
        val (repos, userId, db) = ready("chair" to 1)
        db.exec("UPDATE wallet_transactions SET amountSigned = -1 WHERE sourceType = 'ASAHOME_FURNITURE'")
        db.exec("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('orphan', '$userId', 'PURCHASE', -5, 'ASAHOME_HOUSE', 'x', 1, 'orphan-key')")
        val kinds = repos.integrity.check(userId).map { it.invariant }
        assertTrue("I1" in kinds && "I7" in kinds, kinds.toString())
    }
}
