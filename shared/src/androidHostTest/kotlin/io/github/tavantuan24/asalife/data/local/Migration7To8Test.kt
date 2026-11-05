package io.github.tavantuan24.asalife.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration7To8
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
class Migration7To8Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun migrationTestHelper_validatesSchema8_andKeepsV7Rows() {
        val file = File(fixture.directory, "helper-v7.db")
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        val created = helper.createDatabase(7)
        created.execSQL(
            "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
        )
        created.execSQL(
            """
            INSERT INTO app_settings
                (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction)
            VALUES ('kept', 1, 0, 'DARK', 1, 'L', 'RIGHT', 0.3, 0.2)
            """.trimIndent(),
        )
        created.execSQL(
            "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift', 'kept', 'GIFT', 50, 'SYSTEM', 'newbie', 1700000000000, 'gift:kept')",
        )
        created.close()
        val migrated = helper.runMigrationsAndValidate(8, listOf(Migration7To8))
        assertEquals(listOf("Asa"), migrated.rows("SELECT displayName FROM user_profiles WHERE id = 'kept'"))
        assertEquals(listOf("DARK"), migrated.rows("SELECT themeChoice FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("1"), migrated.rows("SELECT floatingAsaEnabled FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("0.2"), migrated.rows("SELECT bubbleXFraction FROM app_settings WHERE userId = 'kept'").map { it.toDouble().toString() })
        assertEquals(listOf("LIVE2D"), migrated.rows("SELECT characterRenderMode FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("50"), migrated.rows("SELECT amountSigned FROM wallet_transactions WHERE id = 'gift'"))
        migrated.close()
    }

    @Test
    fun spriteChoice_survivesCloseAndReopen() = runBlocking {
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 7)
        val connection = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL(
                "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
            )
            connection.execSQL(
                """
                INSERT INTO app_settings
                    (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction)
                VALUES ('kept', 1, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1)
                """.trimIndent(),
            )
            connection.execSQL(
                "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift', 'kept', 'GIFT', 50, 'SYSTEM', 'newbie', 1700000000000, 'gift:kept')",
            )
        } finally {
            connection.close()
        }
        val migrated = fixture.open()
        assertEquals("LIVE2D", migrated.settingsDao().find("kept")?.characterRenderMode)
        migrated.settingsDao().setCharacterRenderMode("kept", "SPRITE")
        migrated.close()
        val reopened = fixture.open()
        assertEquals("SPRITE", reopened.settingsDao().find("kept")?.characterRenderMode)
        assertEquals(50L, reopened.walletDao().balance("kept"))
        reopened.close()
    }
}

private fun androidx.sqlite.SQLiteConnection.rows(sql: String): List<String> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) values += statement.getText(0)
        values
    }
