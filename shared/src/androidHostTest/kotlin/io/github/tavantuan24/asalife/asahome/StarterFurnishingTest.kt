package io.github.tavantuan24.asalife.asahome

import io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog
import io.github.tavantuan24.asalife.asahome.data.LayoutChange
import io.github.tavantuan24.asalife.asahome.data.SeedResult
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.RoomWalletRepository
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ADR-016: free starter furniture, placed through the real layout path, idempotent, no wallet rows. */
@OptIn(ExperimentalUuidApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class StarterFurnishingTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    private fun feature(db: AsaLifeDatabase, userId: String, starter: Boolean = true) =
        AsaHomeFeature.room(db, fixture.time, RoomWalletRepository(db), starterFurniture = starter) { userId }

    private suspend fun starterPlacements(f: AsaHomeFeature, userId: String) =
        f.furniture.placements(userId, AsaHomeCatalog.STARTER_ROOM).filter { it.roomId == StarterFurnishing.ROOM_ID }

    private suspend fun walletRows(db: AsaLifeDatabase, userId: String) = RoomWalletRepository(db).observeHistory(userId).first().size

    @Test
    fun layout_isAcceptedByHomeGrid_withEveryInteractionSpotReachable() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val f = feature(db, userId, starter = false)
        assertIs<SeedResult.Ready>(f.ensureReady())
        val outcome = assertIs<StarterFurnishing.Outcome.Furnished>(f.starterFurnishing.furnish(userId))
        assertEquals(emptyList(), outcome.rejected)
        assertEquals(StarterFurnishing.ITEMS.size, outcome.placed)
        assertEquals(emptyList(), outcome.warnings, "no blocks_path warning")
        assertTrue(f.integrityCheck().isEmpty(), f.integrityCheck().toString())
    }

    @Test
    fun newUser_getsAFurnishedStarterRoom_forFree_onceOnly_andItPersists() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val walletBefore = walletRows(db, userId)
        val balanceBefore = RoomWalletRepository(db).observeBalance(userId).first()
        val f = feature(db, userId)
        assertIs<SeedResult.Ready>(f.ensureReady())
        val placed = starterPlacements(f, userId)
        assertEquals(StarterFurnishing.ITEMS.map { it.furnitureId }.sorted(), placed.map { it.furnitureId }.sorted())
        assertEquals(setOf("bed_single_pink", "rug_round_pink", "table_coffee_wood", "sofa_pink", "bookshelf_open", "lamp_round_floor", "plant_potted"), placed.map { it.furnitureId }.toSet())
        assertEquals(walletBefore, walletRows(db, userId), "no currency transaction")
        assertEquals(balanceBefore, RoomWalletRepository(db).observeBalance(userId).first())
        assertTrue(f.furniture.inventory(userId).all { it.quantity == 1L && it.placed == 1L }, "one owned copy each, all placed: ${f.furniture.inventory(userId)}")
        val revision = f.home.state(userId)!!.layoutRevision

        // idempotent: same grant again (direct call and a fresh feature/process) changes nothing
        assertEquals(StarterFurnishing.Outcome.AlreadyGranted, f.starterFurnishing.furnish(userId))
        db.close()
        val reopened = fixture.open()
        val f2 = feature(reopened, userId)
        assertIs<SeedResult.Ready>(f2.ensureReady())
        assertEquals(placed.map { it.id }.toSet(), starterPlacements(f2, userId).map { it.id }.toSet())
        assertEquals(revision, f2.home.state(userId)!!.layoutRevision)
        assertTrue(f2.integrityCheck().isEmpty())
    }

    @Test
    fun existingUserWithAnEmptyStarterRoom_isFurnishedOnTheNextOpen() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        assertIs<SeedResult.Ready>(feature(db, userId, starter = false).ensureReady()) // seeded before ADR-016
        val f = feature(db, userId)
        assertTrue(starterPlacements(f, userId).isEmpty())
        assertIs<SeedResult.Ready>(f.ensureReady())
        assertEquals(StarterFurnishing.ITEMS.size, starterPlacements(f, userId).size)
    }

    @Test
    fun existingUserWithFurniture_keepsTheLayout_andGetsTheStarterItemsInInventory() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val old = feature(db, userId, starter = false)
        assertIs<SeedResult.Ready>(old.ensureReady())
        old.furniture.grantFree(userId, "test", mapOf("chair_cushion_pink" to 1L))
        val rev = old.home.state(userId)!!.layoutRevision
        val r = old.furniture.applyLayoutRequest(userId, LayoutChange.Place(Uuid.random().toString(), rev, "chair_cushion_pink", "starter_main", 2, 2, 0), old.geometry)
        assertTrue(r.accepted)
        val f = feature(db, userId)
        assertEquals(StarterFurnishing.Outcome.GrantedOnly, f.starterFurnishing.furnish(userId))
        assertEquals(listOf("chair_cushion_pink"), starterPlacements(f, userId).map { it.furnitureId })
        val stored = f.furniture.inventory(userId).associate { it.furnitureId to it.quantity }
        StarterFurnishing.ITEMS.forEach { assertEquals(1L, stored[it.furnitureId], it.furnitureId) }
    }
}
