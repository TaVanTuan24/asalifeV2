package io.github.tavantuan24.asalife.data.repository

import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.local.GatedSQLiteDriver
import io.github.tavantuan24.asalife.data.local.PurchaseInsertGate
import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalUuidApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class ConsumeItemTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun oneUse_decrementsExactlyOneAndLeavesWalletAndClaimsUnchanged() = runBlocking {
        val (database, userId) = ownedCookie(2)
        val before = database.walletDao().history(userId)
        val operation = Uuid.random().toString()
        val result = fixture.shop(database).consume(userId, "food_cookie", operation)
        assertTrue(result is ConsumeResult.Consumed)
        assertEquals(1L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(before, database.walletDao().history(userId))
        val receipt = database.itemConsumptionDao().find(userId, operation)
        assertEquals("food_cookie", receipt?.itemId)
        assertEquals(userId, receipt?.userId)
        assertEquals(fixture.epochMillis, receipt?.createdAt)
    }

    @Test
    fun zeroMissingNonFoodAndInvalidOperations_neverMutateAnything() = runBlocking {
        val (database, userId) = ownedCookie(0)
        val before = database.walletDao().history(userId)
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", Uuid.random().toString()) is ConsumeResult.OutOfStock)
        database.exec("DELETE FROM inventory_entries WHERE itemId = 'food_cookie'")
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", Uuid.random().toString()) is ConsumeResult.OutOfStock)
        assertTrue(fixture.shop(database).consume(userId, "missing", Uuid.random().toString()) is ConsumeResult.InvalidItem)
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", "not-a-uuid") is ConsumeResult.InvalidOperation)
        assertTrue(fixture.shop(database).consume("other-user", "food_cookie", Uuid.random().toString()) is ConsumeResult.InvalidOperation)
        assertTrue(fixture.shop(database).consume(userId, "accessory_bow", Uuid.random().toString()) is ConsumeResult.NotConsumable)
        database.exec("UPDATE shop_items SET enabled = 0 WHERE id = 'food_cookie'")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'food_cookie', 1)")
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", Uuid.random().toString()) is ConsumeResult.Consumed)
        assertEquals(before, database.walletDao().history(userId))
    }

    @Test
    fun tenSameOperationCalls_consumeOnceWithMatchingReceipt() = runBlocking {
        val (database, userId) = ownedCookie(2)
        val operation = Uuid.random().toString()
        val ready = CompletableDeferred<Unit>()
        val started = AtomicInteger()
        val results = (1..10).map {
            async(Dispatchers.IO) {
                started.incrementAndGet()
                ready.await()
                fixture.shop(database).consume(userId, "food_cookie", operation)
            }
        }
        while (started.get() < 10) yield()
        ready.complete(Unit)
        val finished = results.awaitAll()
        assertEquals(1, finished.count { it is ConsumeResult.Consumed })
        assertEquals(9, finished.count { it is ConsumeResult.AlreadyConsumed })
        assertEquals(1L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertTrue(fixture.shop(database).consume(userId, "food_onigiri", operation) is ConsumeResult.InvalidOperation)
    }

    @Test
    fun twoConnectionsCompetingForLastItem_neverGoBelowZero() = runBlocking {
        val (first, userId) = ownedCookie(1)
        val second = fixture.open()
        val ready = CompletableDeferred<Unit>()
        val started = AtomicInteger()
        val left = async(Dispatchers.IO) {
            started.incrementAndGet(); ready.await(); fixture.shop(first).consume(userId, "food_cookie", Uuid.random().toString())
        }
        val right = async(Dispatchers.IO) {
            started.incrementAndGet(); ready.await(); fixture.shop(second).consume(userId, "food_cookie", Uuid.random().toString())
        }
        while (started.get() < 2) yield()
        ready.complete(Unit)
        val results = listOf(left.await(), right.await())
        assertEquals(1, results.count { it is ConsumeResult.Consumed })
        assertEquals(1, results.count { it is ConsumeResult.OutOfStock })
        assertEquals(0L, second.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(1, second.itemConsumptionDao().count())
    }

    @Test
    fun receiptFailureAndCancellation_rollBackDecrementAndRetryOnce() = runBlocking {
        val (database, userId) = ownedCookie(1)
        val operation = Uuid.random().toString()
        database.exec("CREATE TRIGGER abort_receipt BEFORE INSERT ON item_consumptions BEGIN SELECT RAISE(ABORT, 'receipt blocked'); END")
        try {
            fixture.shop(database).consume(userId, "food_cookie", operation)
            kotlin.test.fail("receipt should abort")
        } catch (expected: Exception) {
            assertTrue(expected.messageChain().contains("receipt blocked"))
        }
        assertEquals(1L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(0, database.itemConsumptionDao().count())
        database.exec("DROP TRIGGER abort_receipt")
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", operation) is ConsumeResult.Consumed)
        assertEquals(0L, database.inventoryDao().quantity(userId, "food_cookie"))

        val failure = AtomicReference<Throwable>()
        val worker = Thread {
            try {
                runBlocking {
                    fixture.resetFile()
                    val driver = GatedSQLiteDriver()
                    val cancelDb = fixture.openWithDriver(driver)
                    val cancelUser = fixture.repository(cancelDb).initialize().id
                    cancelDb.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$cancelUser', 'food_cookie', 1)")
                    val beforeQty = cancelDb.inventoryDao().quantity(cancelUser, "food_cookie")
                    val beforeLedger = cancelDb.walletDao().history(cancelUser)
                    val cancelOp = kotlin.uuid.Uuid.random().toString()
                    val entered = CompletableDeferred<Unit>()
                    val release = CountDownLatch(1)
                    val outcome = AtomicReference("wait")
                    driver.armConsumptionReceiptInsert(PurchaseInsertGate(entered, release, outcome))
                    val use = async(Dispatchers.IO) {
                        fixture.shop(cancelDb).consume(cancelUser, "food_cookie", cancelOp)
                    }
                    try {
                        withTimeout(10_000) { entered.await() }
                        outcome.set("cancel")
                        use.cancel()
                    } finally {
                        if (outcome.get() == "wait") outcome.set("abort")
                        release.countDown()
                    }
                    val thrown = runCatching { withTimeout(10_000) { use.await() } }.exceptionOrNull()
                    assertTrue(thrown is CancellationException, "expected cancellation, was " + thrown)
                    cancelDb.close()
                    val reopened = fixture.open()
                    assertEquals(beforeQty, reopened.inventoryDao().quantity(cancelUser, "food_cookie"))
                    assertEquals(1L, reopened.inventoryDao().quantity(cancelUser, "food_cookie"))
                    assertEquals(beforeLedger, reopened.walletDao().history(cancelUser))
                    assertEquals(0, reopened.itemConsumptionDao().count())
                    assertTrue(fixture.shop(reopened).consume(cancelUser, "food_cookie", cancelOp) is ConsumeResult.Consumed)
                    assertEquals(0L, reopened.inventoryDao().quantity(cancelUser, "food_cookie"))
                    assertEquals(1, reopened.itemConsumptionDao().count())
                    reopened.close()
                }
            } catch (error: Throwable) {
                failure.set(error)
            }
        }
        worker.start()
        worker.join(30_000)
        if (worker.isAlive) {
            worker.interrupt()
            kotlin.test.fail("cancellation scenario hung")
        }
        val error = failure.get()
        if (error != null) throw error
    }

    @Test
    fun twoDeliberateUses_haveDistinctReceiptsAndThirdIsOutOfStock() = runBlocking {
        val (database, userId) = ownedCookie(2)
        val first = Uuid.random().toString()
        val second = Uuid.random().toString()
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", first) is ConsumeResult.Consumed)
        assertEquals(1L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", second) is ConsumeResult.Consumed)
        assertEquals(0L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", Uuid.random().toString()) is ConsumeResult.OutOfStock)
        assertEquals(0L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(2, database.itemConsumptionDao().count())
    }

    @Test
    fun purchaseAndUseAcrossConnections_preserveQuantityAndLedger() = runBlocking {
        val (first, userId) = ownedCookie(1)
        assertTrue(fixture.claim(first, userId, "wake") is io.github.tavantuan24.asalife.domain.model.CompleteQuestResult.Awarded)
        val second = fixture.open()
        val ready = CompletableDeferred<Unit>()
        val started = AtomicInteger()
        val buy = async(Dispatchers.IO) {
            started.incrementAndGet(); ready.await(); fixture.shop(first).purchase(userId, "food_cookie", Uuid.random().toString())
        }
        val use = async(Dispatchers.IO) {
            started.incrementAndGet(); ready.await(); fixture.shop(second).consume(userId, "food_cookie", Uuid.random().toString())
        }
        while (started.get() < 2) yield()
        ready.complete(Unit)
        assertTrue(buy.await() is PurchaseResult.Purchased)
        assertTrue(use.await() is ConsumeResult.Consumed)
        assertEquals(1L, second.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(1, second.walletDao().history(userId).count { it.type == "PURCHASE" })
        assertEquals(1, second.itemConsumptionDao().count())
    }

    @Test
    fun closeReopenAndLostAcknowledgement_sameOperationCannotConsumeAgain() = runBlocking {
        val (database, userId) = ownedCookie(2)
        val operation = Uuid.random().toString()
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", operation) is ConsumeResult.Consumed)
        database.close()
        val reopened = fixture.open()
        assertTrue(fixture.shop(reopened).consume(userId, "food_cookie", operation) is ConsumeResult.AlreadyConsumed)
        assertEquals(1L, reopened.inventoryDao().quantity(userId, "food_cookie"))
        val again = Uuid.random().toString()
        assertTrue(fixture.shop(reopened).consume(userId, "food_cookie", again) is ConsumeResult.Consumed)
        assertEquals(0L, reopened.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(2, reopened.itemConsumptionDao().count())
    }

    private suspend fun ownedCookie(quantity: Long): Pair<io.github.tavantuan24.asalife.data.local.AsaLifeDatabase, String> {
        val (database, userId) = fixture.seededDatabase()
        if (quantity > 0) {
            database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'food_cookie', $quantity)")
        }
        return database to userId
    }

    private fun Throwable.messageChain(): String =
        generateSequence(this) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
}
