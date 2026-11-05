package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Stores a free horizontal fraction for the floating Asa. -1 means the row was
 * saved before free drag, and the reader derives x from bubbleEdge once.
 * bubbleEdge is left in place and is not written by new placement updates.
 */
object Migration6To7 : Migration(6, 7) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(STATEMENT)
    }

    const val STATEMENT =
        "ALTER TABLE `app_settings` ADD COLUMN `bubbleXFraction` REAL NOT NULL DEFAULT -1"
}
