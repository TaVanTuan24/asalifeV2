package io.github.tavantuan24.asalife.data.local

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred

class PurchaseInsertGate(
    val entered: CompletableDeferred<Unit>,
    val release: CountDownLatch,
    val outcome: AtomicReference<String>,
    val timeoutMs: Long = 10_000L,
)

class GatedSQLiteDriver(
    private val delegate: SQLiteDriver = BundledSQLiteDriver(),
) : SQLiteDriver {
    private val gate = AtomicReference<PurchaseInsertGate?>(null)

    override fun open(fileName: String): SQLiteConnection = GatedConnection(delegate.open(fileName), this)

    fun armPurchaseWalletInsert(value: PurchaseInsertGate) {
        check(gate.compareAndSet(null, value)) { "purchase insert gate is already armed" }
    }

    internal fun consumeWalletInsert(sql: String): PurchaseInsertGate? {
        val normalized = sql.lowercase()
        if (!normalized.contains("insert") || !normalized.contains("wallet_transactions")) {
            return null
        }
        return gate.getAndSet(null)
    }
}

private class GatedConnection(
    private val delegate: SQLiteConnection,
    private val driver: GatedSQLiteDriver,
) : SQLiteConnection {
    override fun inTransaction(): Boolean = delegate.inTransaction()

    override fun prepare(sql: String): SQLiteStatement = GatedStatement(delegate.prepare(sql), sql, driver)

    override fun close() {
        delegate.close()
    }
}

private class GatedStatement(
    private val delegate: SQLiteStatement,
    private val sql: String,
    private val driver: GatedSQLiteDriver,
) : SQLiteStatement {
    override fun bindBlob(index: Int, value: ByteArray) = delegate.bindBlob(index, value)

    override fun bindDouble(index: Int, value: Double) = delegate.bindDouble(index, value)

    override fun bindLong(index: Int, value: Long) = delegate.bindLong(index, value)

    override fun bindText(index: Int, value: String) = delegate.bindText(index, value)

    override fun bindNull(index: Int) = delegate.bindNull(index)

    override fun getBlob(index: Int): ByteArray = delegate.getBlob(index)

    override fun getDouble(index: Int): Double = delegate.getDouble(index)

    override fun getLong(index: Int): Long = delegate.getLong(index)

    override fun getText(index: Int): String = delegate.getText(index)

    override fun isNull(index: Int): Boolean = delegate.isNull(index)

    override fun getColumnCount(): Int = delegate.getColumnCount()

    override fun getColumnName(index: Int): String = delegate.getColumnName(index)

    override fun getColumnType(index: Int): Int = delegate.getColumnType(index)

    override fun step(): Boolean {
        val result = delegate.step()
        val armed = driver.consumeWalletInsert(sql)
        if (armed != null) {
            armed.entered.complete(Unit)
            val released = armed.release.await(armed.timeoutMs, TimeUnit.MILLISECONDS)
            if (!released) {
                error("purchase insert gate timed out")
            }
            when (armed.outcome.get()) {
                "cancel" -> throw CancellationException("purchase cancelled")
                "abort" -> error("purchase insert gate aborted")
                else -> error("purchase insert gate released without a decision")
            }
        }
        return result
    }

    override fun reset() = delegate.reset()

    override fun clearBindings() = delegate.clearBindings()

    override fun close() = delegate.close()
}
