package io.github.tavantuan24.asalife.asahome.data

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.repository.exec
import io.github.tavantuan24.asalife.data.repository.seededDatabase
import io.github.tavantuan24.asalife.data.repository.shop
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class AsaHomePurchaseTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun furniturePurchase_writesLedgerAuditAndInventoryInOneTransaction() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        assertEquals(50L, db.walletDao().balance(userId))
        val operation = op()
        val result = repos.purchases.purchase(furnitureRequest(userId, "chair", quantity = 2, operationId = operation))
        assertIs<PurchaseResult.Purchased>(result)
        assertEquals(30L, db.walletDao().balance(userId))
        val tx = db.walletDao().history(userId).single { it.type == "PURCHASE" }
        assertEquals(-20L, tx.amountSigned)
        assertEquals("ASAHOME_FURNITURE", tx.sourceType)
        assertEquals("chair", tx.sourceId)
        assertEquals("asahome:purchase:$userId:$operation", tx.idempotencyKey)
        val audit = repos.purchases.purchases(userId).single()
        assertEquals(operation, audit.operationId)
        assertEquals(tx.id, audit.transactionId)
        assertEquals(10L, audit.unitPrice)
        assertEquals(2L, audit.quantity)
        assertEquals(2L, repos.furniture.inventory(userId).single().quantity)
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER, HomeGrid))
    }

    @Test
    fun insufficientFunds_leavesLedgerAuditAndInventoryUnchanged() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        val before = db.walletDao().history(userId)
        val result = repos.purchases.purchase(furnitureRequest(userId, "bed", quantity = 2))
        assertEquals(PurchaseResult.InsufficientFunds(required = 80L, available = 50L), result)
        val house = repos.purchases.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.HOUSE, TestCatalog.STUDIO))
        assertEquals(PurchaseResult.InsufficientFunds(required = 150L, available = 50L), house)
        assertEquals(before, db.walletDao().history(userId))
        assertEquals(emptyList(), repos.purchases.purchases(userId))
        assertEquals(emptyList(), repos.furniture.inventory(userId))
        assertEquals(listOf(TestCatalog.STARTER), repos.home.ownedHouses(userId).map { it.houseId })
    }

    @Test
    fun replaySameOperationAfterReopen_isIdempotent_andMismatchedReplayIsInvalid() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        val operation = op()
        val bought = repos.purchases.purchase(furnitureRequest(userId, "chair", operationId = operation))
        assertIs<PurchaseResult.Purchased>(bought)
        db.close()
        val reopened = fixture.open()
        val again = AsaHomeRepos(reopened, fixture)
        val replay = again.purchases.purchase(furnitureRequest(userId, "chair", operationId = operation))
        assertEquals(PurchaseResult.AlreadyPurchased(bought.transactionId, "chair"), replay)
        assertEquals(PurchaseResult.InvalidOperation, again.purchases.purchase(furnitureRequest(userId, "desk", operationId = operation)))
        assertEquals(PurchaseResult.InvalidOperation, again.purchases.purchase(furnitureRequest(userId, "chair", quantity = 2, operationId = operation)))
        assertEquals(PurchaseResult.InvalidOperation, again.purchases.purchase(furnitureRequest(userId, "chair", operationId = "not-a-uuid")))
        assertEquals(PurchaseResult.InvalidOperation, again.purchases.purchase(furnitureRequest("someone-else", "chair")))
        assertEquals(1L, again.furniture.inventory(userId).single().quantity)
        assertEquals(1, reopened.walletDao().history(userId).count { it.type == "PURCHASE" })
        assertEquals(40L, reopened.walletDao().balance(userId))
    }

    @Test
    fun housePurchase_isNonStackable_andTenConcurrentTapsGrantOnce() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        db.credit(userId, 1000L)
        val ready = CompletableDeferred<Unit>()
        val started = AtomicInteger()
        val results = (1..10).map {
            async(Dispatchers.IO) {
                started.incrementAndGet()
                ready.await()
                repos.purchases.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.HOUSE, TestCatalog.STUDIO))
            }
        }
        while (started.get() < 10) yield()
        ready.complete(Unit)
        val finished = results.awaitAll()
        assertEquals(1, finished.count { it is PurchaseResult.Purchased }, finished.toString())
        assertEquals(9, finished.count { it == PurchaseResult.AlreadyOwned }, finished.toString())
        assertEquals(900L, db.walletDao().balance(userId))
        val owned = repos.home.ownedHouses(userId).single { it.houseId == TestCatalog.STUDIO }
        val tx = db.walletDao().history(userId).single { it.sourceType == "ASAHOME_HOUSE" }
        assertEquals(tx.id, owned.purchaseTransactionId)
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER))
    }

    @Test
    fun concurrentDifferentPurchases_neverOverspend() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        // 50 coins, 8 concurrent chairs at 10 each with a high cap: exactly 5 can succeed.
        val ready = CompletableDeferred<Unit>()
        val results = (1..8).map {
            async(Dispatchers.IO) {
                ready.await()
                repos.purchases.purchase(furnitureRequest(userId, "chair").copy(maxStack = 100L))
            }
        }
        ready.complete(Unit)
        val finished = results.awaitAll()
        assertEquals(5, finished.count { it is PurchaseResult.Purchased }, finished.toString())
        assertEquals(3, finished.count { it is PurchaseResult.InsufficientFunds }, finished.toString())
        assertEquals(0L, db.walletDao().balance(userId))
        assertEquals(5L, repos.furniture.inventory(userId).single().quantity)
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER))
    }

    @Test
    fun invalidItems_disabledGatedZeroPriceAndStalePrice_areRejectedWithoutWrites() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        val before = db.walletDao().history(userId)
        val p = repos.purchases
        assertEquals(PurchaseResult.InvalidItem, p.purchase(furnitureRequest(userId, "missing")))
        assertEquals(PurchaseResult.InvalidItem, p.purchase(furnitureRequest(userId, "fancy_sofa")), "tier-gated")
        assertEquals(PurchaseResult.InvalidItem, p.purchase(furnitureRequest(userId, "chair", quantity = 0)))
        assertEquals(PurchaseResult.InvalidItem, p.purchase(furnitureRequest(userId, "chair").copy(unitPrice = 9L)), "stale price")
        assertEquals(PurchaseResult.InvalidItem, p.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.HOUSE, TestCatalog.STARTER)), "free house is granted, not sold")
        assertEquals(PurchaseResult.InvalidItem, p.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.HOUSE, TestCatalog.STUDIO, quantity = 2)))
        db.exec("UPDATE asahome_furniture_catalog SET enabled = 0 WHERE id = 'chair'")
        assertEquals(PurchaseResult.InvalidItem, p.purchase(furnitureRequest(userId, "chair")))
        db.exec("UPDATE asahome_furniture_catalog SET enabled = 1, price = 0 WHERE id = 'chair'")
        assertEquals(PurchaseResult.InvalidItem, p.purchase(furnitureRequest(userId, "chair")))
        db.exec("UPDATE asahome_furniture_catalog SET price = ${Long.MAX_VALUE / 2} WHERE id = 'chair'")
        assertEquals(PurchaseResult.InvalidItem, p.purchase(furnitureRequest(userId, "chair", quantity = 3).copy(maxStack = 5L)), "overflow")
        assertEquals(PurchaseResult.InvalidItem, p.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.PROJECT, "unlock_room:loft", unitPrice = 10L, targetHouseId = TestCatalog.STUDIO)), "house not owned")
        assertEquals(PurchaseResult.InvalidItem, p.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.APPEARANCE, "wall.pink", targetHouseId = TestCatalog.STARTER)), "price required")
        assertEquals(before, db.walletDao().history(userId))
        assertEquals(emptyList(), p.purchases(userId))
    }

    @Test
    fun furnitureStackCap_returnsAlreadyOwned_andTierUnlocksAfterHousePurchase() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        db.credit(userId, 1000L)
        val p = repos.purchases
        assertIs<PurchaseResult.Purchased>(p.purchase(furnitureRequest(userId, "chair", quantity = 9)))
        assertEquals(PurchaseResult.AlreadyOwned, p.purchase(furnitureRequest(userId, "chair", quantity = 2)))
        assertIs<PurchaseResult.Purchased>(p.purchase(furnitureRequest(userId, "chair", quantity = 1)))
        assertEquals(PurchaseResult.AlreadyOwned, p.purchase(furnitureRequest(userId, "chair")))
        assertEquals(10L, repos.furniture.inventory(userId).single { it.furnitureId == "chair" }.quantity)
        assertIs<PurchaseResult.Purchased>(p.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.HOUSE, TestCatalog.STUDIO)))
        assertIs<PurchaseResult.Purchased>(p.purchase(furnitureRequest(userId, "fancy_sofa")))
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER))
    }

    @Test
    fun projectAndAppearancePurchases_grantOnce_andProjectUnlocksRoom() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        db.credit(userId, 1000L)
        val p = repos.purchases
        assertIs<PurchaseResult.Purchased>(p.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.HOUSE, TestCatalog.STUDIO)))
        assertTrue(!repos.home.isRoomUnlocked(userId, TestCatalog.STUDIO, "loft"))
        val projectOp = op()
        val project = p.purchase(HomePurchaseRequest(userId, projectOp, HomePurchaseKind.PROJECT, "unlock_room:loft", unitPrice = 100L, targetHouseId = TestCatalog.STUDIO))
        assertIs<PurchaseResult.Purchased>(project)
        assertEquals(PurchaseResult.AlreadyOwned, p.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.PROJECT, "unlock_room:loft", unitPrice = 100L, targetHouseId = TestCatalog.STUDIO)))
        val row = repos.home.projects(userId).single()
        assertEquals(projectOp, row.id)
        assertEquals(HomeProjectStatus.ACTIVE, row.status)
        assertEquals(project.transactionId, row.purchaseTransactionId)
        assertTrue(!repos.home.isRoomUnlocked(userId, TestCatalog.STUDIO, "loft"), "ACTIVE project does not unlock yet")
        assertTrue(repos.home.completeProject(userId, projectOp))
        assertTrue(!repos.home.completeProject(userId, projectOp))
        assertTrue(repos.home.isRoomUnlocked(userId, TestCatalog.STUDIO, "loft"))
        assertIs<PurchaseResult.Purchased>(p.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.APPEARANCE, "wall.pink", unitPrice = 50L, targetHouseId = TestCatalog.STARTER)))
        assertEquals(PurchaseResult.AlreadyOwned, p.purchase(HomePurchaseRequest(userId, op(), HomePurchaseKind.APPEARANCE, "wall.pink", unitPrice = 50L, targetHouseId = TestCatalog.STARTER)))
        assertEquals(setOf("wall.pink"), p.ownedAppearanceIds(userId))
        assertEquals(1050L - 150L - 100L - 50L, db.walletDao().balance(userId))
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER))
    }

    @Test
    fun grantFailureInsideTransaction_rollsBackDebitAndAudit() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        db.exec(
            "CREATE TRIGGER test_fail_grant BEFORE INSERT ON asahome_furniture_inventory " +
                "BEGIN SELECT RAISE(ABORT, 'test grant failure'); END",
        )
        val before = db.walletDao().history(userId)
        try {
            repos.purchases.purchase(furnitureRequest(userId, "chair"))
            fail("grant failure should propagate")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString { it.message.orEmpty() }
            assertTrue(detail.contains("test grant failure"), detail)
        }
        assertEquals(before, db.walletDao().history(userId))
        assertEquals(emptyList(), repos.purchases.purchases(userId))
        assertEquals(emptyList(), repos.furniture.inventory(userId))
        db.exec("DROP TRIGGER test_fail_grant")
        assertIs<PurchaseResult.Purchased>(repos.purchases.purchase(furnitureRequest(userId, "chair")))
    }

    @Test
    fun asaHomeAndCornerShop_shareTheSameLedger() = runBlocking<Unit> {
        val (db, userId) = fixture.seededDatabase()
        val repos = AsaHomeRepos(db, fixture)
        repos.seedHome(userId)
        db.credit(userId, 70L)
        assertIs<PurchaseResult.Purchased>(fixture.shop(db).purchase(userId, "accessory_beret", op()))
        val afterShop = db.walletDao().balance(userId)
        assertIs<PurchaseResult.Purchased>(repos.purchases.purchase(furnitureRequest(userId, "chair")))
        assertEquals(afterShop - 10L, db.walletDao().balance(userId))
        val rows = db.walletDao().history(userId).filter { it.type == "PURCHASE" }.map { it.sourceType }.sorted()
        assertEquals(listOf("ASAHOME_FURNITURE", "SHOP_ITEM"), rows)
        assertEquals(emptyList(), repos.integrity.check(userId, TestCatalog.STARTER))
    }
}
