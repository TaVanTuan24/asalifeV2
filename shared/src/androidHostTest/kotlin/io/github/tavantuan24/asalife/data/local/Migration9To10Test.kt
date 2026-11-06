package io.github.tavantuan24.asalife.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.entity.ChatMessageEntity
import io.github.tavantuan24.asalife.data.local.migration.Migration9To10
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration9To10Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun migrationTestHelper_validatesSchema10_andKeepsV9Rows() {
        val file = File(fixture.directory, "helper-v9.db")
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        val created = helper.createDatabase(9)
        created.execSQL(
            "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
        )
        created.execSQL(
            """
            INSERT INTO app_settings
                (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction, characterRenderMode, installId, chatPrivacyAccepted, ttsAutoRead)
            VALUES ('kept', 1, 1, 'DARK', 0, 'M', 'RIGHT', 0.4, -1, 'SPRITE', 'install-kept', 1, 0)
            """.trimIndent(),
        )
        created.execSQL(
            "INSERT INTO chat_messages (id, role, content, createdAt) VALUES ('m1', 'user', 'chào', 11)",
        )
        created.close()
        val migrated = helper.runMigrationsAndValidate(10, listOf(Migration9To10))
        assertEquals(listOf("Asa"), migrated.rows("SELECT displayName FROM user_profiles WHERE id = 'kept'"))
        assertEquals(listOf("UNSET"), migrated.rows("SELECT preferredMode FROM user_profiles WHERE id = 'kept'"))
        assertNull(migrated.rows("SELECT gender FROM user_profiles WHERE id = 'kept'").singleOrNull())
        assertEquals(listOf("1"), migrated.rows("SELECT chatPrivacyAccepted FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("install-kept"), migrated.rows("SELECT installId FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("0"), migrated.rows("SELECT profileIncomplete FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("0"), migrated.rows("SELECT nudgesEnabled FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("chào"), migrated.rows("SELECT content FROM chat_messages WHERE id = 'm1'"))
        assertEquals(listOf("nudge_state"), migrated.rows("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'nudge_state'"))
        migrated.close()
    }

    @Test
    fun profileChatAndPrivacy_surviveCloseAndReopen() = runBlocking {
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 9)
        val connection = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL(
                "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
            )
            connection.execSQL(
                """
                INSERT INTO app_settings
                    (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction, characterRenderMode, installId, chatPrivacyAccepted, ttsAutoRead)
                VALUES ('kept', 1, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1, 'LIVE2D', '', 1, 0)
                """.trimIndent(),
            )
            connection.execSQL(
                "INSERT INTO chat_messages (id, role, content, createdAt) VALUES ('m1', 'user', 'chào', 11)",
            )
        } finally {
            connection.close()
        }
        val migrated = fixture.open()
        assertEquals("Asa", migrated.profileDao().findProfile()?.displayName)
        assertEquals(null, migrated.profileDao().findProfile()?.gender)
        assertEquals(null, migrated.profileDao().findProfile()?.ageYears)
        assertTrue(migrated.settingsDao().chatPrivacyAccepted("kept") == true)
        assertEquals(false, migrated.settingsDao().nudgesEnabled("kept"))
        assertEquals("chào", migrated.chatDao().all().single().content)
        migrated.chatDao().insert(ChatMessageEntity(id = "m2", role = "assistant", content = "ừ", createdAt = 12L))
        migrated.close()
        val reopened = fixture.open()
        assertTrue(reopened.settingsDao().chatPrivacyAccepted("kept") == true)
        assertEquals(true, reopened.settingsDao().onboardingComplete("kept"))
        assertEquals(listOf("chào", "ừ"), reopened.chatDao().all().map { it.content })
        reopened.close()
    }
}

private fun androidx.sqlite.SQLiteConnection.rows(sql: String): List<String?> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String?>()
        while (statement.step()) {
            values += if (statement.isNull(0)) null else statement.getText(0)
        }
        values
    }
