package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Adds floating-Asa columns to existing settings. New columns default off and
 * to a medium bubble on the right edge. Existing rows are not rewritten.
 */
object Migration5To6 : Migration(5, 6) {
    override fun migrate(connection: SQLiteConnection) {
        STATEMENTS.forEach { connection.execSQL(it) }
    }

    val STATEMENTS = listOf(
        "ALTER TABLE `app_settings` ADD COLUMN `floatingAsaEnabled` INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE `app_settings` ADD COLUMN `bubbleSize` TEXT NOT NULL DEFAULT 'M'",
        "ALTER TABLE `app_settings` ADD COLUMN `bubbleEdge` TEXT NOT NULL DEFAULT 'RIGHT'",
        "ALTER TABLE `app_settings` ADD COLUMN `bubbleYFraction` REAL NOT NULL DEFAULT 0.5",
    )
}
