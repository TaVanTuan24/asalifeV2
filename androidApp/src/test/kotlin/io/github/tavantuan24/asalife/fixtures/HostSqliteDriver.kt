package io.github.tavantuan24.asalife.fixtures

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteException
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.util.concurrent.locks.ReentrantLock

/**
 * Room closes a connection without waiting for the statement still stepping it.
 * Host tests take this driver so close waits, then later calls throw. Production
 * keeps [BundledSQLiteDriver].
 */
internal class HostSqliteDriver : SQLiteDriver {
    private val delegate = BundledSQLiteDriver()

    /** Test hooks, run on the stepping thread around each step and after a connection closes. */
    @Volatile var beforeStep: (() -> Unit)? = null
    @Volatile var afterStep: (() -> Unit)? = null
    @Volatile var onClose: (() -> Unit)? = null

    override fun open(fileName: String): SQLiteConnection = LockedConnection(
        delegate.open(
            fileName,
            SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE or SQLITE_OPEN_FULLMUTEX,
        ),
        this,
    )
}

private class LockedConnection(
    private val delegate: SQLiteConnection,
    val driver: HostSqliteDriver,
) : SQLiteConnection {
    val lock = ReentrantLock()

    @Volatile
    var closed = false

    override fun inTransaction(): Boolean = withLock {
        if (closed) false else delegate.inTransaction()
    }

    override fun prepare(sql: String): SQLiteStatement = withLock {
        if (closed) connectionClosed()
        LockedStatement(delegate.prepare(sql), this)
    }

    override fun close() {
        withLock {
            if (closed) return
            closed = true
            delegate.close()
        }
        driver.onClose?.invoke()
    }

    inline fun <T> withLock(block: () -> T): T {
        lock.lock()
        try {
            return block()
        } finally {
            lock.unlock()
        }
    }
}

private class LockedStatement(
    private val delegate: SQLiteStatement,
    private val connection: LockedConnection,
) : SQLiteStatement {
    @Volatile
    private var closed = false

    private inline fun <T> use(block: () -> T): T = connection.withLock {
        if (closed || connection.closed) connectionClosed()
        block()
    }

    override fun bindBlob(index: Int, value: ByteArray) = use { delegate.bindBlob(index, value) }
    override fun bindDouble(index: Int, value: Double) = use { delegate.bindDouble(index, value) }
    override fun bindLong(index: Int, value: Long) = use { delegate.bindLong(index, value) }
    override fun bindText(index: Int, value: String) = use { delegate.bindText(index, value) }
    override fun bindNull(index: Int) = use { delegate.bindNull(index) }
    override fun getBlob(index: Int): ByteArray = use { delegate.getBlob(index) }
    override fun getDouble(index: Int): Double = use { delegate.getDouble(index) }
    override fun getLong(index: Int): Long = use { delegate.getLong(index) }
    override fun getText(index: Int): String = use { delegate.getText(index) }
    override fun isNull(index: Int): Boolean = use { delegate.isNull(index) }
    override fun getColumnCount(): Int = use { delegate.getColumnCount() }
    override fun getColumnName(index: Int): String = use { delegate.getColumnName(index) }
    override fun getColumnType(index: Int): Int = use { delegate.getColumnType(index) }
    override fun step(): Boolean {
        connection.driver.beforeStep?.invoke()
        return use { delegate.step() }.also { connection.driver.afterStep?.invoke() }
    }
    override fun reset() = use { delegate.reset() }
    override fun clearBindings() = use { delegate.clearBindings() }

    override fun close() {
        connection.withLock {
            if (closed) return
            closed = true
            delegate.close()
        }
    }
}

// Match androidx.sqlite.driver.bundled.BundledSQLite. That class is not on the test compile classpath.
private const val SQLITE_OPEN_READWRITE = 2
private const val SQLITE_OPEN_CREATE = 4
private const val SQLITE_OPEN_FULLMUTEX = 0x00010000

private fun connectionClosed(): Nothing = throw SQLiteException("Connection pool is closed")
