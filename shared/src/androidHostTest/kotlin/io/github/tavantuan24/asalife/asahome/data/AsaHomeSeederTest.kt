package io.github.tavantuan24.asalife.asahome.data

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomeSeederTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun seed_repeatedAndConcurrent_grantsStarterOnceWithoutWalletRow() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        val walletBefore = db.walletDao().history(userId)
        val results = (1..5).map {
            async(Dispatchers.IO) { repos.seeder.seed(userId, TestCatalog.snapshot(), TestCatalog.STARTER) }
        }.awaitAll()
        assertTrue(results.all { it is SeedResult.Ready }, results.toString())
        assertEquals(1, results.count { (it as SeedResult.Ready).catalogChanged })
        val owned = repos.home.ownedHouses(userId).single()
        assertEquals(TestCatalog.STARTER, owned.houseId)
        assertEquals(null, owned.purchaseTransactionId)
        assertEquals(walletBefore, db.walletDao().history(userId), "I5: no wallet row")
        val state = repos.home.state(userId)!!
        assertEquals(0L, state.layoutRevision)
        assertEquals("main", state.activeRoomId)
        assertEquals(1, repos.catalog.catalogVersion())
        db.close()
        val reopened = AsaHomeRepos(fixture.open(), fixture)
        val again = reopened.seeder.seed(userId, TestCatalog.snapshot(), TestCatalog.STARTER)
        assertEquals(false, (again as SeedResult.Ready).catalogChanged)
        assertEquals(emptyList(), reopened.integrity.check(userId, TestCatalog.STARTER))
    }

    @Test
    fun catalogUpgrade_disablesRemovedItems_butKeepsOwnershipAndPlacements() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        assertIs<PurchaseResult.Purchased>(repos.purchases.purchase(furnitureRequest(userId, "chair")))
        val placed = repos.furniture.applyLayout(userId, LayoutChange.Place(op(), 0L, "chair", "main", 1, 1, 0), HomeGrid)
        assertTrue(placed.accepted)
        val upgrade = repos.catalog.applyCatalog(TestCatalog.snapshot(version = 2, dropFurniture = setOf("chair")))
        assertEquals(CatalogApplyResult.Applied(1, 2), upgrade)
        assertEquals(CatalogApplyResult.UpToDate(2), repos.catalog.applyCatalog(TestCatalog.snapshot(version = 2)))
        assertEquals(CatalogApplyResult.UpToDate(2), repos.catalog.applyCatalog(TestCatalog.snapshot(version = 1)), "no downgrade")
        val chair = repos.catalog.furniture().single { it.id == "chair" }
        assertEquals(false, chair.enabled)
        assertEquals(2, repos.catalog.furniture().single { it.id == "bed" }.catalogVersion)
        assertEquals(1L, repos.furniture.inventory(userId).single().quantity)
        assertEquals(1, repos.furniture.placements(userId, TestCatalog.STARTER).size)
        assertEquals(PurchaseResult.InvalidItem, repos.purchases.purchase(furnitureRequest(userId, "chair")))
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER, HomeGrid))
    }

    @Test
    fun invalidCatalog_isRejectedWithoutWrites_andSeedReportsFailure() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        val good = TestCatalog.snapshot()
        val bad = good.copy(
            furniture = good.furniture + good.furniture.first().copy(id = "free", price = 0L) + good.furniture.first(),
            rooms = good.rooms + good.rooms.first().copy(houseId = "nowhere", roomId = "x", gridWidth = 40),
        )
        val result = repos.catalog.applyCatalog(bad)
        assertIs<CatalogApplyResult.Invalid>(result)
        assertTrue(result.problems.size >= 3, result.problems.toString())
        assertEquals(0, repos.catalog.catalogVersion())
        assertEquals(emptyList(), repos.catalog.houses())
        assertIs<SeedResult.Failed>(repos.seeder.seed(userId, bad, TestCatalog.STARTER))
        assertIs<SeedResult.Failed>(repos.seeder.seed(userId, good, "missing_house"))
        assertEquals(emptyList(), repos.home.ownedHouses(userId))
    }

    @Test
    fun starterGrant_isAppliedOnce_andRespectsStackCap() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        val grant = StarterGrant("starter-v1", mapOf("bed" to 1L, "chair" to 2L))
        assertIs<SeedResult.Ready>(repos.seeder.seed(userId, TestCatalog.snapshot(), TestCatalog.STARTER, grant))
        assertIs<SeedResult.Ready>(repos.seeder.seed(userId, TestCatalog.snapshot(), TestCatalog.STARTER, grant))
        assertEquals(mapOf("bed" to 1L, "chair" to 2L), repos.furniture.inventory(userId).associate { it.furnitureId to it.quantity })
        assertTrue(repos.furniture.grantFree(userId, "gift-big", mapOf("chair" to 50L)))
        assertEquals(10L, repos.furniture.inventory(userId).single { it.furnitureId == "chair" }.quantity)
        assertEquals(50L, db.walletDao().balance(userId), "grants never touch the ledger")
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER))
    }
}
