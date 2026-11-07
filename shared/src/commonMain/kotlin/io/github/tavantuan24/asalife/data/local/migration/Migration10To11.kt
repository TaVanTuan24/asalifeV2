package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Records whether the display name was explicitly provided.
 * Does not rewrite displayName, onboarding, privacy, nudges, chat, wallet, or inventory.
 * The "Bạn" comparison runs only here, never as a runtime heuristic.
 */
object Migration10To11 : Migration(10, 11) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE `user_profiles` ADD COLUMN `nameProvided` INTEGER NOT NULL DEFAULT 0",
        )
        connection.execSQL(
            """
            UPDATE user_profiles SET nameProvided = CASE
              WHEN trim(displayName, ' ' || char(9) || char(10) || char(13)) IN ('', 'Bạn') THEN 0 ELSE 1 END
            """.trimIndent(),
        )
        connection.execSQL(
            """
            UPDATE app_settings SET profileIncomplete = CASE WHEN EXISTS (
              SELECT 1 FROM user_profiles p WHERE p.id = app_settings.userId AND (
                p.nameProvided = 0 OR p.gender IS NULL OR p.ageYears IS NULL
                OR p.occupation IS NULL OR trim(p.occupation) = ''))
              THEN 1 ELSE 0 END
            """.trimIndent(),
        )
    }
}
