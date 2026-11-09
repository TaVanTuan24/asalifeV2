package io.github.tavantuan24.asalife.data.local.migration

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Reinterprets onboardingComplete as "first-run welcome is no longer required".
 * Existing settings rows win. A missing settings row for an existing profile is
 * repaired with the historical defaults and the welcome flag set. No columns,
 * product rows, or demographic fields change.
 */
object Migration12To13 : Migration(12, 13) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            INSERT OR IGNORE INTO app_settings
                (userId, onboardingComplete, soundEnabled, themeChoice)
            SELECT id, 1, 1, 'SYSTEM' FROM user_profiles
            """.trimIndent(),
        )
        connection.execSQL(
            "UPDATE app_settings SET onboardingComplete = 1 WHERE onboardingComplete = 0",
        )
    }
}
