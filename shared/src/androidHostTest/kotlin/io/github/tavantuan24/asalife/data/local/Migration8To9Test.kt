package io.github.tavantuan24.asalife.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.entity.ChatMessageEntity
import io.github.tavantuan24.asalife.data.local.migration.Migration8To9
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration8To9Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun migrationTestHelper_validatesSchema9_andKeepsV8Rows() {
        val file = File(fixture.directory, "helper-v8.db")
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        val created = helper.createDatabase(8)
        created.execSQL(
            "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
        )
        created.execSQL(
            """
            INSERT INTO app_settings
                (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction, characterRenderMode)
            VALUES ('kept', 1, 0, 'DARK', 1, 'L', 'RIGHT', 0.3, 0.2, 'SPRITE')
            """.trimIndent(),
        )
        created.close()
        val migrated = helper.runMigrationsAndValidate(9, listOf(Migration8To9))
        assertEquals(listOf("SPRITE"), migrated.rows("SELECT characterRenderMode FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf(""), migrated.rows("SELECT installId FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("0"), migrated.rows("SELECT chatPrivacyAccepted FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("0"), migrated.rows("SELECT ttsAutoRead FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("chat_messages"), migrated.rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'chat_messages'"))
        migrated.close()
    }

    @Test
    fun privacyAndMessages_surviveCloseAndReopen() = runBlocking {
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 8)
        val connection = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL(
                "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
            )
            connection.execSQL(
                """
                INSERT INTO app_settings
                    (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction, characterRenderMode)
                VALUES ('kept', 1, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1, 'LIVE2D')
                """.trimIndent(),
            )
        } finally {
            connection.close()
        }
        val migrated = fixture.open()
        assertEquals("", migrated.settingsDao().installId("kept"))
        migrated.settingsDao().setChatPrivacyAccepted("kept", true)
        migrated.settingsDao().setInstallId("kept", "install-0001")
        migrated.chatDao().insert(ChatMessageEntity(id = "m1", role = "user", content = "chào", createdAt = 11L))
        migrated.close()
        val reopened = fixture.open()
        assertTrue(reopened.settingsDao().chatPrivacyAccepted("kept") == true)
        assertEquals("install-0001", reopened.settingsDao().installId("kept"))
        assertEquals("chào", reopened.chatDao().all().single().content)
        reopened.close()
    }
}

private fun androidx.sqlite.SQLiteConnection.rows(sql: String): List<String> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) values += statement.getText(0)
        values
    }
