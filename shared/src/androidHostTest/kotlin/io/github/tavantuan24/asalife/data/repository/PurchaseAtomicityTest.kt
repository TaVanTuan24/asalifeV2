package io.github.tavantuan24.asalife.data.repository

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.data.local.GatedSQLiteDriver
import io.github.tavantuan24.asalife.data.local.PurchaseInsertGate
import io.github.tavantuan24.asalife.domain.model.CompleteQuestResult
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import io.github.tavantuan24.asalife.domain.usecase.DailyQuestPolicy
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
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
class PurchaseAtomicityTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() {
        fixture.close()
    }

    @Test
    fun exactBalance_commitsOneDebitAndOneOwnedItem() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        assertTrue(fixture.claim(database, userId, "wake") is CompleteQuestResult.Awarded)
        assertEquals(80L, database.walletDao().balance(userId))
        val operation = Uuid.random().toString()
        val result = fixture.shop(database).purchase(userId, "accessory_beret", operation)
        assertTrue(result is PurchaseResult.Purchased)
        assertEquals(0L, database.walletDao().balance(userId))
        assertEquals(1L, database.inventoryDao().quantity(userId, "accessory_beret"))
        val purchase = database.walletDao().history(userId).single { it.type == "PURCHASE" }
        assertEquals(-80L, purchase.amountSigned)
        assertEquals("SHOP_ITEM", purchase.sourceType)
        assertEquals("accessory_beret", purchase.sourceId)
        assertEquals(DailyQuestPolicy.purchaseKey(userId, operation), purchase.idempotencyKey)
        assertEquals(null, purchase.questId)
    }

    @Test
    fun insufficientFunds_unknownDisabledAndInvalidPrice_leaveStateUnchanged() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        assertTrue(fixture.claim(database, userId, "wake") is CompleteQuestResult.Awarded)
        database.walletDao().insert(
            io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity(
                id = Uuid.random().toString(),
                userId = userId,
                type = "ADJUST",
                amountSigned = -1L,
                sourceType = "TEST",
                sourceId = "shave",
                createdAt = 3L,
                idempotencyKey = "test:shave",
            ),
        )
        assertEquals(79L, database.walletDao().balance(userId))
        val before = database.walletDao().history(userId)
        val insufficient = fixture.shop(database).purchase(userId, "accessory_beret", Uuid.random().toString())
        assertTrue(insufficient is PurchaseResult.InsufficientFunds)
        assertTrue(fixture.shop(database).purchase(userId, "missing", Uuid.random().toString()) is PurchaseResult.InvalidItem)
        database.exec("UPDATE shop_items SET enabled = 0 WHERE id = 'outfit_office'")
        assertTrue(fixture.shop(database).purchase(userId, "outfit_office", Uuid.random().toString()) is PurchaseResult.InvalidItem)
        database.exec("UPDATE shop_items SET price = 0 WHERE id = 'accessory_beret'")
        assertTrue(fixture.shop(database).purchase(userId, "accessory_beret", Uuid.random().toString()) is PurchaseResult.InvalidItem)
        database.exec("UPDATE shop_items SET price = -5 WHERE id = 'accessory_beret'")
        assertTrue(fixture.shop(database).purchase(userId, "accessory_beret", Uuid.random().toString()) is PurchaseResult.InvalidItem)
        database.exec("UPDATE shop_items SET price = 80 WHERE id = 'food_bento'")
        database.exec("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'food_bento', ${Long.MAX_VALUE})")
        val overflow = fixture.shop(database).purchase(userId, "food_bento", Uuid.random().toString())
        assertTrue(overflow is PurchaseResult.InvalidItem)
        assertEquals(before, database.walletDao().history(userId))
        assertEquals(null, database.inventoryDao().quantity(userId, "accessory_beret"))
        assertEquals(Long.MAX_VALUE, database.inventoryDao().quantity(userId, "food_bento"))
    }

    @Test
    fun sameOperationRetryAfterReopen_isIdempotentAndBoundToItem() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        assertTrue(fixture.claim(database, userId, "wake") is CompleteQuestResult.Awarded)
        val operation = Uuid.random().toString()
        val bought = fixture.shop(database).purchase(userId, "accessory_beret", operation)
        assertTrue(bought is PurchaseResult.Purchased)
        database.close()
        val reopened = fixture.open()
        val replay = fixture.shop(reopened).purchase(userId, "accessory_beret", operation)
        assertTrue(replay is PurchaseResult.AlreadyPurchased)
        assertEquals((bought as PurchaseResult.Purchased).transactionId, (replay as PurchaseResult.AlreadyPurchased).transactionId)
        val mismatch = fixture.shop(reopened).purchase(userId, "outfit_pajama", operation)
        assertTrue(mismatch is PurchaseResult.InvalidOperation)
        assertEquals(1L, reopened.inventoryDao().quantity(userId, "accessory_beret"))
        assertEquals(null, reopened.inventoryDao().quantity(userId, "outfit_pajama"))
        assertEquals(1, reopened.walletDao().history(userId).count { it.type == "PURCHASE" })
    }

    @Test
    fun sameItemDifferentOperations_andTenConcurrentTaps_grantNonConsumableOnce() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        assertTrue(fixture.claim(database, userId, "wake") is CompleteQuestResult.Awarded)
        val first = Uuid.random().toString()
        assertTrue(fixture.shop(database).purchase(userId, "accessory_beret", first) is PurchaseResult.Purchased)
        assertTrue(fixture.shop(database).purchase(userId, "accessory_beret", Uuid.random().toString()) is PurchaseResult.AlreadyOwned)
        assertEquals(1L, database.inventoryDao().quantity(userId, "accessory_beret"))
        fixture.resetFile()
        val (raced, racedUser) = fixture.seededDatabase()
        assertTrue(fixture.claim(raced, racedUser, "wake") is CompleteQuestResult.Awarded)
        val ready = CompletableDeferred<Unit>()
        val started = AtomicInteger()
        val results = (1..10).map {
            async(Dispatchers.IO) {
                started.incrementAndGet()
                ready.await()
                fixture.shop(raced).purchase(racedUser, "accessory_beret", Uuid.random().toString())
            }
        }
        while (started.get() < 10) yield()
        ready.complete(Unit)
        val finished = results.awaitAll()
        assertEquals(1, finished.count { it is PurchaseResult.Purchased })
        assertEquals(9, finished.count { it is PurchaseResult.AlreadyOwned })
        assertEquals(1L, raced.inventoryDao().quantity(racedUser, "accessory_beret"))
        assertEquals(1, raced.walletDao().history(racedUser).count { it.type == "PURCHASE" })
        assertEquals(0L, raced.walletDao().balance(racedUser))
    }

    @Test
    fun differentItemsCompeteAcrossConnections_neverOverspend() = runBlocking {
        val (first, userId) = fixture.seededDatabase()
        assertTrue(fixture.claim(first, userId, "wake") is CompleteQuestResult.Awarded)
        assertTrue(fixture.claim(first, userId, "start_day") is CompleteQuestResult.Awarded)
        assertTrue(fixture.claim(first, userId, "personal_goal") is CompleteQuestResult.Awarded)
        assertEquals(150L, first.walletDao().balance(userId))
        val second = fixture.open()
        val ready = CompletableDeferred<Unit>()
        val started = AtomicInteger()
        val bow = async(Dispatchers.IO) {
            started.incrementAndGet()
            ready.await()
            fixture.shop(first).purchase(userId, "accessory_beret", Uuid.random().toString())
        }
        val sakura = async(Dispatchers.IO) {
            started.incrementAndGet()
            ready.await()
            fixture.shop(second).purchase(userId, "outfit_pajama", Uuid.random().toString())
        }
        while (started.get() < 2) yield()
        ready.complete(Unit)
        val results = listOf(bow.await(), sakura.await())
        val detail = results.toString() + " bal=" + second.walletDao().balance(userId) + " hist=" + second.walletDao().history(userId).map { it.type to it.amountSigned }
        if (results.count { it is PurchaseResult.Purchased } != 1) error(detail)
        if (results.count { it is PurchaseResult.InsufficientFunds } != 1) error(detail)
        val balance = second.walletDao().balance(userId)
        assertTrue(balance >= 0L)
        val purchases = second.walletDao().history(userId).filter { it.type == "PURCHASE" }
        assertEquals(1, purchases.size)
        assertEquals(150L + purchases.single().amountSigned, balance)
    }

    @Test
    fun inventoryInsertOrUpdateFailure_andCancellation_rollBackDebit(): Unit = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        assertTrue(fixture.claim(database, userId, "wake") is CompleteQuestResult.Awarded)
        val operation = Uuid.random().toString()
        database.exec(
            """
            CREATE TRIGGER abort_inventory BEFORE INSERT ON inventory_entries
            BEGIN
                SELECT RAISE(ABORT, 'inventory blocked');
            END
            """.trimIndent(),
        )
        try {
            fixture.shop(database).purchase(userId, "accessory_beret", operation)
            fail("insert should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("inventory blocked"), detail)
        }
        assertEquals(80L, database.walletDao().balance(userId))
        assertEquals(null, database.inventoryDao().quantity(userId, "accessory_beret"))
        database.exec("DROP TRIGGER abort_inventory")
        assertTrue(fixture.shop(database).purchase(userId, "accessory_beret", operation) is PurchaseResult.Purchased)
        assertEquals(0L, database.walletDao().balance(userId))

        fixture.resetFile()
        val (foodDb, foodUser) = fixture.seededDatabase()
        assertTrue(fixture.claim(foodDb, foodUser, "wake") is CompleteQuestResult.Awarded)
        foodDb.exec("UPDATE shop_items SET enabled = 1 WHERE id = 'food_bento'")
        val foodOp = Uuid.random().toString()
        assertTrue(fixture.shop(foodDb).purchase(foodUser, "food_bento", foodOp) is PurchaseResult.Purchased)
        foodDb.exec(
            """
            CREATE TRIGGER abort_inventory_upd BEFORE UPDATE ON inventory_entries
            BEGIN
                SELECT RAISE(ABORT, 'inventory update blocked');
            END
            """.trimIndent(),
        )
        val secondOp = Uuid.random().toString()
        try {
            fixture.shop(foodDb).purchase(foodUser, "food_bento", secondOp)
            fail("update should abort")
        } catch (expected: Exception) {
            val detail = generateSequence(expected as Throwable?) { it.cause }.joinToString(" | ") { it.message.orEmpty() }
            assertTrue(detail.contains("inventory update blocked"), detail)
        }
        assertEquals(1L, foodDb.inventoryDao().quantity(foodUser, "food_bento"))
        assertEquals(1, foodDb.walletDao().history(foodUser).count { it.type == "PURCHASE" })
        foodDb.exec("DROP TRIGGER abort_inventory_upd")
        assertTrue(fixture.shop(foodDb).purchase(foodUser, "food_bento", secondOp) is PurchaseResult.Purchased)
        assertEquals(2L, foodDb.inventoryDao().quantity(foodUser, "food_bento"))

        val failure = AtomicReference<Throwable>()
        val worker = Thread {
            try {
                runBlocking {
                    fixture.resetFile()
                    val seeded = fixture.open()
                    val cancelUser = fixture.repository(seeded).initialize().id
                    assertTrue(fixture.claim(seeded, cancelUser, "wake") is CompleteQuestResult.Awarded)
                    val before = seeded.walletDao().history(cancelUser)
                    seeded.close()
                    val driver = GatedSQLiteDriver()
                    val opened = AtomicReference<io.github.tavantuan24.asalife.data.local.AsaLifeDatabase>()
                    val cancelOp = Uuid.random().toString()
                    val entered = CompletableDeferred<Unit>()
                    val release = CountDownLatch(1)
                    val outcome = AtomicReference("wait")
                    driver.armPurchaseWalletInsert(PurchaseInsertGate(entered, release, outcome))
                    val purchase = async(Dispatchers.IO) {
                        val db = fixture.openWithDriver(driver)
                        opened.set(db)
                        fixture.shop(db).purchase(cancelUser, "accessory_beret", cancelOp)
                    }
                    try {
                        withTimeout(10_000) { entered.await() }
                        outcome.set("cancel")
                        purchase.cancel()
                    } finally {
                        if (outcome.get() == "wait") {
                            outcome.set("abort")
                        }
                        release.countDown()
                    }
                    val thrown = runCatching { withTimeout(10_000) { purchase.await() } }.exceptionOrNull()
                    assertTrue(thrown is CancellationException, "expected cancellation, was " + thrown)
                    opened.get()?.close()
                    val reopened = fixture.open()
                    assertEquals(before, reopened.walletDao().history(cancelUser))
                    assertEquals(null, reopened.inventoryDao().quantity(cancelUser, "accessory_beret"))
                    assertEquals(80L, reopened.walletDao().balance(cancelUser))
                    assertTrue(fixture.shop(reopened).purchase(cancelUser, "accessory_beret", cancelOp) is PurchaseResult.Purchased)
                    assertEquals(0L, reopened.walletDao().balance(cancelUser))
                    assertEquals(1L, reopened.inventoryDao().quantity(cancelUser, "accessory_beret"))
                    assertEquals(1, reopened.walletDao().history(cancelUser).count { it.type == "PURCHASE" })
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
            fail("cancellation scenario hung")
        }
        val error = failure.get()
        if (error != null) {
            throw error
        }
    }

    @Test
    fun consumableOperations_replayOnceAndExplicitNewOperationIncrements() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        assertTrue(fixture.claim(database, userId, "wake") is CompleteQuestResult.Awarded)
        database.exec("UPDATE shop_items SET enabled = 1 WHERE id = 'food_bento'")
        val operation = Uuid.random().toString()
        assertTrue(fixture.shop(database).purchase(userId, "food_bento", operation) is PurchaseResult.Purchased)
        assertEquals(1L, database.inventoryDao().quantity(userId, "food_bento"))
        assertTrue(fixture.shop(database).purchase(userId, "food_bento", operation) is PurchaseResult.AlreadyPurchased)
        assertEquals(1L, database.inventoryDao().quantity(userId, "food_bento"))
        val again = Uuid.random().toString()
        assertTrue(fixture.shop(database).purchase(userId, "food_bento", again) is PurchaseResult.Purchased)
        assertEquals(2L, database.inventoryDao().quantity(userId, "food_bento"))
        assertEquals(2, database.walletDao().history(userId).count { it.type == "PURCHASE" && it.amountSigned == -30L })
        assertEquals(20L, database.walletDao().balance(userId))
    }
}
