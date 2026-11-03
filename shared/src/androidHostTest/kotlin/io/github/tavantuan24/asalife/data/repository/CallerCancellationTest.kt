package io.github.tavantuan24.asalife.data.repository

import androidx.room.RoomDatabase
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import io.github.tavantuan24.asalife.data.local.AsaLifeDatabase
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import io.github.tavantuan24.asalife.domain.model.ConsumeResult
import io.github.tavantuan24.asalife.domain.model.PurchaseResult
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
class CallerCancellationTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun ordinaryJobCancelWhileWaitingForWriter_doesNotCommitPurchaseOrConsume() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        database.exec(
            "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('$userId', 'food_cookie', 1)",
        )
        val beforeHistory = database.walletDao().history(userId)
        val beforeBalance = database.walletDao().balance(userId)
        assertEquals(50L, beforeBalance)
        val purchaseOp = Uuid.random().toString()
        cancelWhileWaiting(database) {
            fixture.shop(database).purchase(userId, "food_cookie", purchaseOp)
        }
        assertEquals(beforeHistory, database.walletDao().history(userId))
        assertEquals(beforeBalance, database.walletDao().balance(userId))
        assertEquals(1L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(0, database.itemConsumptionDao().count())
        assertTrue(fixture.shop(database).purchase(userId, "food_cookie", purchaseOp) is PurchaseResult.Purchased)
        assertEquals(2L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(20L, database.walletDao().balance(userId))

        val consumeOp = Uuid.random().toString()
        val historyAfterPurchase = database.walletDao().history(userId)
        cancelWhileWaiting(database) {
            fixture.shop(database).consume(userId, "food_cookie", consumeOp)
        }
        assertEquals(2L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(0, database.itemConsumptionDao().count())
        assertEquals(historyAfterPurchase, database.walletDao().history(userId))
        assertTrue(fixture.shop(database).consume(userId, "food_cookie", consumeOp) is ConsumeResult.Consumed)
        assertEquals(1L, database.inventoryDao().quantity(userId, "food_cookie"))
        assertEquals(1, database.itemConsumptionDao().count())
    }

    private suspend fun cancelWhileWaiting(database: AsaLifeDatabase, block: suspend () -> Unit) = coroutineScope {
        val held = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val holder = async(Dispatchers.IO) {
            database.useWriterConnection { connection ->
                connection.immediateTransaction {
                    held.complete(Unit)
                    release.await()
                }
            }
        }
        try {
            withTimeout(10_000) { held.await() }
            val idle = database.writerQueueDepth()
            val operation = async(Dispatchers.IO) { block() }
            val deadline = System.nanoTime() + 10_000_000_000L
            var depth = 0L
            while (System.nanoTime() < deadline) {
                depth = database.writerQueueDepth()
                if (depth > idle) break
                yield()
            }
            assertTrue(depth > idle, "caller never queued for the writer, idle=" + idle + " depth=" + depth)
            operation.cancel()
            release.complete(Unit)
            val thrown = runCatching { withTimeout(10_000) { operation.await() } }.exceptionOrNull()
            assertTrue(thrown is CancellationException, "expected cancellation, was " + thrown)
            withTimeout(10_000) { holder.await() }
        } finally {
            if (!release.isCompleted) release.complete(Unit)
            runCatching { holder.join() }
        }
    }
}

private fun RoomDatabase.writerQueueDepth(): Long {
    var type: Class<*>? = javaClass
    var manager: Any? = null
    while (type != null && manager == null) {
        val field = type.declaredFields.firstOrNull { it.name == "connectionManager" }
        if (field != null) {
            field.isAccessible = true
            manager = field.get(this)
        }
        type = type.superclass
    }
    check(manager != null) { "Room connection manager was not found" }
    val pool = manager.javaClass.methods.first { it.name == "getConnectionPool" + '$' + "room_runtime" }.invoke(manager)
    val writers = pool.javaClass.getDeclaredField("writers").apply { isAccessible = true }.get(pool)
    val permits = writers.javaClass.getDeclaredField("connectionPermits").apply { isAccessible = true }.get(writers)
    val semaphore = Class.forName("kotlinx.coroutines.sync.SemaphoreAndMutexImpl")
    val enq = semaphore.getDeclaredField("enqIdx" + '$' + "volatile").apply { isAccessible = true }.getLong(permits)
    val deq = semaphore.getDeclaredField("deqIdx" + '$' + "volatile").apply { isAccessible = true }.getLong(permits)
    return enq - deq
}
