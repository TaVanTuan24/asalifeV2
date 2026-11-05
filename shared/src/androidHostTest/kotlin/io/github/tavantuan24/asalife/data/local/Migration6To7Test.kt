package io.github.tavantuan24.asalife.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration6To7
import io.github.tavantuan24.asalife.data.repository.RoomOverlayPreferencesRepository
import io.github.tavantuan24.asalife.domain.overlay.BubbleEdge
import java.io.File
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration6To7Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun migrationTestHelper_validatesSchema7_andKeepsV6Rows() {
        val file = File(fixture.directory, "helper-v6.db")
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        val created = helper.createDatabase(6)
        created.execSQL(
            "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
        )
        created.execSQL(
            """
            INSERT INTO app_settings
                (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction)
            VALUES ('kept', 1, 0, 'DARK', 1, 'L', 'RIGHT', 0.3)
            """.trimIndent(),
        )
        created.execSQL(
            "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift', 'kept', 'GIFT', 50, 'SYSTEM', 'newbie', 1700000000000, 'gift:kept')",
        )
        created.close()
        val migrated = helper.runMigrationsAndValidate(7, listOf(Migration6To7))
        assertEquals(listOf("Asa"), migrated.rows("SELECT displayName FROM user_profiles WHERE id = 'kept'"))
        assertEquals(listOf("DARK"), migrated.rows("SELECT themeChoice FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("1"), migrated.rows("SELECT floatingAsaEnabled FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("L"), migrated.rows("SELECT bubbleSize FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("RIGHT"), migrated.rows("SELECT bubbleEdge FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("0.3"), migrated.rows("SELECT bubbleYFraction FROM app_settings WHERE userId = 'kept'"))
        val storedX = migrated.rows("SELECT bubbleXFraction FROM app_settings WHERE userId = 'kept'").single()
        kotlin.test.assertTrue(storedX == "-1" || storedX == "-1.0", storedX)
        assertEquals(listOf("50"), migrated.rows("SELECT amountSigned FROM wallet_transactions WHERE id = 'gift'"))
        migrated.close()
    }

    @Test
    fun legacyRightEdge_readsAsXOneAndKeepsY() = runBlocking {
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 6)
        val connection = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL(
                "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
            )
            connection.execSQL(
                """
                INSERT INTO app_settings
                    (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction)
                VALUES ('kept', 1, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3)
                """.trimIndent(),
            )
        } finally {
            connection.close()
        }
        val migrated = fixture.open()
        val prefs = RoomOverlayPreferencesRepository(migrated).read("kept")
        assertEquals(BubbleEdge.RIGHT, prefs.edge)
        assertEquals(1f, prefs.xFraction)
        assertEquals(0.3f, prefs.yFraction)
        assertEquals("SYSTEM", migrated.settingsDao().find("kept")?.themeChoice)
        migrated.close()
    }
}

private fun androidx.sqlite.SQLiteConnection.rows(sql: String): List<String> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) values += statement.getText(0)
        values
    }
