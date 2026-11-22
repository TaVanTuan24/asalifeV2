package io.github.tavantuan24.asalife.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteException
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.tavantuan24.asalife.data.local.migration.Migration1To2
import io.github.tavantuan24.asalife.data.local.migration.Migration2To3
import io.github.tavantuan24.asalife.data.local.migration.Migration3To4
import io.github.tavantuan24.asalife.data.local.migration.Migration4To5
import io.github.tavantuan24.asalife.data.local.migration.Migration5To6
import io.github.tavantuan24.asalife.data.local.migration.Migration6To7
import io.github.tavantuan24.asalife.data.local.migration.Migration7To8
import io.github.tavantuan24.asalife.data.local.migration.Migration8To9
import io.github.tavantuan24.asalife.data.local.migration.Migration10To11
import io.github.tavantuan24.asalife.data.local.migration.Migration11To12
import io.github.tavantuan24.asalife.data.local.migration.Migration12To13
import io.github.tavantuan24.asalife.data.local.migration.Migration13To14
import io.github.tavantuan24.asalife.data.local.migration.Migration14To15
import io.github.tavantuan24.asalife.data.local.migration.Migration15To16
import io.github.tavantuan24.asalife.data.local.migration.Migration16To17
import io.github.tavantuan24.asalife.data.local.migration.Migration17To18
import io.github.tavantuan24.asalife.data.local.migration.Migration18To19
import io.github.tavantuan24.asalife.data.local.migration.Migration19To20
import io.github.tavantuan24.asalife.data.local.migration.Migration9To10
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.createAndroidTimeEnvironment
import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers

fun createAndroidDatabase(
    context: Context,
    databaseFile: File = context.applicationContext.getDatabasePath("asalife.db"),
    queryContext: CoroutineContext = Dispatchers.IO,
    time: TimeEnvironment = createAndroidTimeEnvironment(),
): AsaLifeDatabase {
    val parent = databaseFile.parentFile
    if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
        error("Could not create database directory")
    }
    return Room.databaseBuilder<AsaLifeDatabase>(
        context = context.applicationContext,
        name = databaseFile.absolutePath,
    ).setDriver(AsaBundledSQLiteDriver())
        .setQueryCoroutineContext(queryContext)
        .addMigrations(*asaLifeMigrations(time))
        .build()
}

fun asaLifeMigrations(time: TimeEnvironment): Array<Migration> = arrayOf(
    Migration1To2,
    Migration2To3,
    Migration3To4(time),
    Migration4To5,
    Migration5To6,
    Migration6To7,
    Migration7To8,
    Migration8To9,
    Migration9To10,
    Migration10To11,
    Migration11To12,
    Migration12To13,
    Migration13To14,
    Migration14To15,
    Migration15To16,
    Migration16To17,
    Migration17To18,
    Migration18To19,
    Migration19To20,
)

// THREADSAFE=2, and Room closes a connection without waiting for the statement still stepping it.
// A shared lock makes close wait, then later calls throw instead of using the freed native pointer.
private class AsaBundledSQLiteDriver : SQLiteDriver {
    private val delegate = BundledSQLiteDriver()

    override fun open(fileName: String): SQLiteConnection = LockedConnection(
        delegate.open(
            fileName,
            SQLITE_OPEN_READWRITE or SQLITE_OPEN_CREATE or SQLITE_OPEN_FULLMUTEX,
        ),
    )
}

private class LockedConnection(
    private val delegate: SQLiteConnection,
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
    override fun step(): Boolean = use { delegate.step() }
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

// Match androidx.sqlite.driver.bundled.BundledSQLite. That class is not on the KMP compile classpath.
private const val SQLITE_OPEN_READWRITE = 2
private const val SQLITE_OPEN_CREATE = 4
private const val SQLITE_OPEN_FULLMUTEX = 0x00010000

private fun connectionClosed(): Nothing = throw SQLiteException("Connection pool is closed")
