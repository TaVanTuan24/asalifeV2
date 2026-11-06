package io.github.tavantuan24.asalife.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.sqlite.SQLiteDriver
import io.github.tavantuan24.asalife.data.local.migration.Migration1To2
import io.github.tavantuan24.asalife.data.local.migration.Migration2To3
import io.github.tavantuan24.asalife.data.local.migration.Migration3To4
import io.github.tavantuan24.asalife.data.local.migration.Migration4To5
import io.github.tavantuan24.asalife.data.local.migration.Migration5To6
import io.github.tavantuan24.asalife.data.local.migration.Migration6To7
import io.github.tavantuan24.asalife.data.local.migration.Migration7To8
import io.github.tavantuan24.asalife.data.local.migration.Migration8To9
import io.github.tavantuan24.asalife.data.repository.RoomProfileRepository
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.TimeZoneProvider
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.TimeZone

class FileDatabaseFixture : Closeable {
    val directory: File = Files.createTempDirectory("asalife-db").toFile()
    val databaseFile: File = File(directory, "asalife.db")
    var epochMillis: Long = 1_700_000_000_000L
    var zoneId: String = "UTC"
    private val databases = mutableListOf<AsaLifeDatabase>()

    val time: TimeEnvironment = TimeEnvironment(
        clock = object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(epochMillis)
        },
        timeZoneProvider = TimeZoneProvider { TimeZone.of(zoneId) },
    )

    fun open(): AsaLifeDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = createAndroidDatabase(
            context = context,
            databaseFile = databaseFile,
            queryContext = Dispatchers.IO,
            time = time,
        )
        databases += database
        return database
    }

    fun openWithDriver(driver: SQLiteDriver): AsaLifeDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.databaseBuilder<AsaLifeDatabase>(
            context = context.applicationContext,
            name = databaseFile.absolutePath,
        ).setDriver(driver)
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(Migration1To2, Migration2To3, Migration3To4(time), Migration4To5, Migration5To6, Migration6To7, Migration7To8, Migration8To9)
            .build()
        databases += database
        return database
    }

    fun repository(database: AsaLifeDatabase): ProfileRepository = RoomProfileRepository(database, time)

    fun resetFile() {
        closeDatabases()
        databaseFile.delete()
        java.io.File(databaseFile.path + "-wal").delete()
        java.io.File(databaseFile.path + "-shm").delete()
    }

    fun closeDatabases() {
        databases.toList().forEach { database ->
            runCatching { database.close() }
        }
        databases.clear()
    }

    override fun close() {
        closeDatabases()
        directory.deleteRecursively()
    }
}
