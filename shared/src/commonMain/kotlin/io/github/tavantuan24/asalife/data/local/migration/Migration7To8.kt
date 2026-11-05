package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Stores the Home character renderer. Existing rows stay on their other
 * columns and default to Live2D. The sprite fallback does not depend on this
 * value alone: a missing Core still draws the sprite.
 */
object Migration7To8 : Migration(7, 8) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(STATEMENT)
    }

    const val STATEMENT =
        "ALTER TABLE `app_settings` ADD COLUMN `characterRenderMode` TEXT NOT NULL DEFAULT 'LIVE2D'"
}
