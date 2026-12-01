package io.github.tavantuan24.asalife.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteDriver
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
import io.github.tavantuan24.asalife.data.local.migration.Migration20To21
import io.github.tavantuan24.asalife.data.local.migration.Migration22To23
import io.github.tavantuan24.asalife.data.local.migration.Migration23To24
import io.github.tavantuan24.asalife.data.local.migration.Migration9To10
import io.github.tavantuan24.asalife.domain.time.TimeEnvironment
import io.github.tavantuan24.asalife.domain.time.createAndroidTimeEnvironment
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers

fun createAndroidDatabase(
    context: Context,
    databaseFile: File = context.applicationContext.getDatabasePath("asalife.db"),
    queryContext: CoroutineContext = Dispatchers.IO,
    time: TimeEnvironment = createAndroidTimeEnvironment(),
    driver: SQLiteDriver = BundledSQLiteDriver(),
): AsaLifeDatabase {
    val parent = databaseFile.parentFile
    if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
        error("Could not create database directory")
    }
    return Room.databaseBuilder<AsaLifeDatabase>(
        context = context.applicationContext,
        name = databaseFile.absolutePath,
    ).setDriver(driver)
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
    Migration20To21,
    Migration22To23,
    Migration23To24,
)
