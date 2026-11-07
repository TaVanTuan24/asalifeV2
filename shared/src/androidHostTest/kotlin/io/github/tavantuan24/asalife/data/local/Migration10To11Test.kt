package io.github.tavantuan24.asalife.data.local

import androidx.room.PooledConnection
import androidx.room.useWriterConnection
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration10To11
import io.github.tavantuan24.asalife.data.local.migration.Migration9To10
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
class Migration10To11Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun migrationTestHelper_backfillsNameProvided_andRecalculatesIncomplete() {
        val file = File(fixture.directory, "helper-v10.db")
        val helper = helper(file)
        val created = helper.createDatabase(10)
        insertV10Rows(created)
        created.close()
        val migrated = helper.runMigrationsAndValidate(11, listOf(Migration10To11))
        assertBackfill(migrated)
        migrated.close()
    }

    @Test
    fun v9ToV11_keepsNamesHistoryAndRecalculatesTheFlag() {
        val file = File(fixture.directory, "helper-v9.db")
        val helper = helper(file)
        val created = helper.createDatabase(9)
        created.execSQL(
            "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('asa', 'Asa', 'UNSET', 1700000000000)",
        )
        created.execSQL(
            "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('ban', 'Bạn', 'UNSET', 1700000000001)",
        )
        created.execSQL(
            """
            INSERT INTO app_settings
                (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction, characterRenderMode, installId, chatPrivacyAccepted, ttsAutoRead)
            VALUES ('asa', 1, 1, 'DARK', 0, 'M', 'RIGHT', 0.4, -1, 'SPRITE', 'install-asa', 1, 0)
            """.trimIndent(),
        )
        created.execSQL(
            """
            INSERT INTO app_settings
                (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction, characterRenderMode, installId, chatPrivacyAccepted, ttsAutoRead)
            VALUES ('ban', 0, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.4, -1, 'SPRITE', 'install-ban', 0, 0)
            """.trimIndent(),
        )
        created.execSQL("INSERT INTO chat_messages (id, role, content, createdAt) VALUES ('m1', 'user', 'chào', 11)")
        created.execSQL(
            "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift-asa', 'asa', 'GIFT', 50, 'NEW_USER', 'new-user-v1', 1700000000000, 'gift:asa')",
        )
        created.close()
        val migrated = helper.runMigrationsAndValidate(11, listOf(Migration9To10, Migration10To11))
        assertEquals(listOf("Asa"), migrated.rows("SELECT displayName FROM user_profiles WHERE id = 'asa'"))
        assertEquals(listOf("Bạn"), migrated.rows("SELECT displayName FROM user_profiles WHERE id = 'ban'"))
        assertEquals(listOf("1"), migrated.rows("SELECT nameProvided FROM user_profiles WHERE id = 'asa'"))
        assertEquals(listOf("0"), migrated.rows("SELECT nameProvided FROM user_profiles WHERE id = 'ban'"))
        assertEquals(listOf("1"), migrated.rows("SELECT onboardingComplete FROM app_settings WHERE userId = 'asa'"))
        assertEquals(listOf("0"), migrated.rows("SELECT onboardingComplete FROM app_settings WHERE userId = 'ban'"))
        assertEquals(listOf("1"), migrated.rows("SELECT profileIncomplete FROM app_settings WHERE userId = 'asa'"))
        assertEquals(listOf("1"), migrated.rows("SELECT profileIncomplete FROM app_settings WHERE userId = 'ban'"))
        assertEquals(listOf("1"), migrated.rows("SELECT chatPrivacyAccepted FROM app_settings WHERE userId = 'asa'"))
        assertEquals(listOf("install-asa"), migrated.rows("SELECT installId FROM app_settings WHERE userId = 'asa'"))
        assertEquals(listOf("0"), migrated.rows("SELECT nudgesEnabled FROM app_settings WHERE userId = 'asa'"))
        assertEquals(listOf("chào"), migrated.rows("SELECT content FROM chat_messages WHERE id = 'm1'"))
        assertEquals(listOf("50"), migrated.rows("SELECT amountSigned FROM wallet_transactions WHERE id = 'gift-asa'"))
        migrated.close()
    }

    @Test
    fun backfill_survivesCloseAndReopen() = runBlocking {
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 10)
        val connection = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            insertV10Rows(connection)
        } finally {
            connection.close()
        }
        val migrated = fixture.open()
        assertEquals("Lan", migrated.useWriterConnection { it.textOf("SELECT displayName FROM user_profiles WHERE id = 'lan'") })
        assertEquals("1", migrated.useWriterConnection { it.textOf("SELECT nameProvided FROM user_profiles WHERE id = 'lan'") })
        assertEquals(false, migrated.settingsDao().find("lan")?.profileIncomplete)
        assertEquals(true, migrated.settingsDao().find("lan")?.onboardingComplete)
        assertEquals(true, migrated.settingsDao().chatPrivacyAccepted("lan"))
        assertEquals("install-lan", migrated.settingsDao().installId("lan"))
        assertEquals(true, migrated.settingsDao().nudgesEnabled("lan"))
        assertEquals("chào", migrated.chatDao().all().single().content)
        assertEquals(50L, migrated.walletDao().balance("lan"))
        assertEquals(2L, migrated.inventoryDao().quantity("lan", "food_cookie"))
        assertEquals(5, migrated.nudgeStateDao().find("lan")?.weekCount)
        migrated.close()
        val reopened = fixture.open()
        assertEquals(" Bạn ", reopened.useWriterConnection { it.textOf("SELECT displayName FROM user_profiles WHERE id = 'pad'") })
        assertEquals("0", reopened.useWriterConnection { it.textOf("SELECT nameProvided FROM user_profiles WHERE id = 'pad'") })
        assertEquals("Bạn\n", reopened.useWriterConnection { it.textOf("SELECT displayName FROM user_profiles WHERE id = 'nl'") })
        assertEquals(false, reopened.settingsDao().find("exact")?.onboardingComplete)
        assertEquals(true, reopened.settingsDao().find("exact")?.profileIncomplete)
        reopened.close()
    }

    private fun helper(file: File) = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        file,
        BundledSQLiteDriver(),
        AsaLifeDatabase::class,
        databaseFactory = { AsaDatabaseConstructor.initialize() },
    )
}

private fun insertV10Rows(connection: SQLiteConnection) {
    fun profile(id: String, name: String, gender: String?, age: String, occupation: String?) {
        connection.prepare(
            "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, gender, ageYears, occupation, workSchedule) VALUES (?, ?, 'UNSET', 1700000000000, ?, ?, ?, NULL)",
        ).use { statement ->
            statement.bindText(1, id)
            statement.bindText(2, name)
            if (gender == null) statement.bindNull(3) else statement.bindText(3, gender)
            if (age.isEmpty()) statement.bindNull(4) else statement.bindLong(4, age.toLong())
            if (occupation == null) statement.bindNull(5) else statement.bindText(5, occupation)
            statement.step()
        }
    }
    profile("exact", "Bạn", "FEMALE", "21", "sinh viên")
    profile("pad", " Bạn ", "FEMALE", "21", "sinh viên")
    profile("nl", "Bạn\n", "FEMALE", "21", "sinh viên")
    profile("empty", "", null, "", null)
    profile("lower", "bạn", null, "", null)
    profile("lan", "Lan", "FEMALE", "21", "sinh viên")
    profile("noage", "Lan", "FEMALE", "", "sinh viên")
    profile("blankjob", "Lan", "FEMALE", "21", "  ")
    connection.execSQL(
        """
        INSERT INTO app_settings
            (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction, characterRenderMode, installId, chatPrivacyAccepted, ttsAutoRead, profileIncomplete, nudgesEnabled)
        VALUES
            ('exact', 0, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1, 'LIVE2D', 'install-exact', 1, 0, 0, 0),
            ('pad', 1, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1, 'LIVE2D', 'install-pad', 0, 0, 0, 0),
            ('nl', 1, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1, 'LIVE2D', 'install-nl', 0, 0, 0, 0),
            ('empty', 0, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1, 'LIVE2D', 'install-empty', 0, 0, 0, 0),
            ('lower', 1, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1, 'LIVE2D', 'install-lower', 0, 0, 0, 0),
            ('lan', 1, 1, 'DARK', 0, 'M', 'RIGHT', 0.3, -1, 'SPRITE', 'install-lan', 1, 0, 0, 1),
            ('noage', 1, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1, 'LIVE2D', 'install-noage', 0, 0, 0, 0),
            ('blankjob', 1, 1, 'SYSTEM', 0, 'M', 'RIGHT', 0.3, -1, 'LIVE2D', 'install-blank', 0, 0, 0, 0)
        """.trimIndent(),
    )
    connection.execSQL("INSERT INTO chat_messages (id, role, content, createdAt) VALUES ('m1', 'user', 'chào', 11)")
    connection.execSQL(
        "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift-lan', 'lan', 'GIFT', 50, 'NEW_USER', 'new-user-v1', 1700000000000, 'gift:lan')",
    )
    connection.execSQL(
        "INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled) VALUES ('food_cookie', 'FOOD', 'Bánh quy', 30, 'food.cookie.v1', 1, 1)",
    )
    connection.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('lan', 'food_cookie', 2)")
    connection.execSQL(
        "INSERT INTO nudge_state (userId, lastWaterAt, lastLunchAt, lastEodAt, weekWindowStart, weekCount) VALUES ('lan', 1, 2, 3, 4, 5)",
    )
}

private fun assertBackfill(connection: SQLiteConnection) {
    assertEquals(listOf("0"), connection.rows("SELECT nameProvided FROM user_profiles WHERE id = 'exact'"))
    assertEquals(listOf("0"), connection.rows("SELECT nameProvided FROM user_profiles WHERE id = 'pad'"))
    assertEquals(listOf("0"), connection.rows("SELECT nameProvided FROM user_profiles WHERE id = 'nl'"))
    assertEquals(listOf("0"), connection.rows("SELECT nameProvided FROM user_profiles WHERE id = 'empty'"))
    assertEquals(listOf("1"), connection.rows("SELECT nameProvided FROM user_profiles WHERE id = 'lower'"))
    assertEquals(listOf("1"), connection.rows("SELECT nameProvided FROM user_profiles WHERE id = 'lan'"))
    assertEquals(listOf(" Bạn "), connection.rows("SELECT displayName FROM user_profiles WHERE id = 'pad'"))
    assertEquals(listOf("Bạn\n"), connection.rows("SELECT displayName FROM user_profiles WHERE id = 'nl'"))
    assertEquals(listOf("Bạn"), connection.rows("SELECT displayName FROM user_profiles WHERE id = 'exact'"))
    assertEquals(listOf(""), connection.rows("SELECT displayName FROM user_profiles WHERE id = 'empty'"))
    assertEquals(listOf("bạn"), connection.rows("SELECT displayName FROM user_profiles WHERE id = 'lower'"))
    assertEquals(listOf("Lan"), connection.rows("SELECT displayName FROM user_profiles WHERE id = 'lan'"))
    assertEquals(listOf("0"), connection.rows("SELECT profileIncomplete FROM app_settings WHERE userId = 'lan'"))
    assertEquals(listOf("1"), connection.rows("SELECT profileIncomplete FROM app_settings WHERE userId = 'exact'"))
    assertEquals(listOf("1"), connection.rows("SELECT profileIncomplete FROM app_settings WHERE userId = 'pad'"))
    assertEquals(listOf("1"), connection.rows("SELECT profileIncomplete FROM app_settings WHERE userId = 'noage'"))
    assertEquals(listOf("1"), connection.rows("SELECT profileIncomplete FROM app_settings WHERE userId = 'blankjob'"))
    assertEquals(listOf("0"), connection.rows("SELECT onboardingComplete FROM app_settings WHERE userId = 'exact'"))
    assertEquals(listOf("1"), connection.rows("SELECT onboardingComplete FROM app_settings WHERE userId = 'lan'"))
    assertEquals(listOf("1"), connection.rows("SELECT chatPrivacyAccepted FROM app_settings WHERE userId = 'lan'"))
    assertEquals(listOf("install-lan"), connection.rows("SELECT installId FROM app_settings WHERE userId = 'lan'"))
    assertEquals(listOf("1"), connection.rows("SELECT nudgesEnabled FROM app_settings WHERE userId = 'lan'"))
    assertEquals(listOf("5"), connection.rows("SELECT weekCount FROM nudge_state WHERE userId = 'lan'"))
    assertEquals(listOf("chào"), connection.rows("SELECT content FROM chat_messages WHERE id = 'm1'"))
    assertEquals(listOf("50"), connection.rows("SELECT amountSigned FROM wallet_transactions WHERE id = 'gift-lan'"))
    assertEquals(listOf("2"), connection.rows("SELECT quantity FROM inventory_entries WHERE userId = 'lan'"))
    assertTrue(connection.rows("SELECT name FROM sqlite_master WHERE name = 'user_profiles'").isNotEmpty())
}

private fun SQLiteConnection.rows(sql: String): List<String?> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String?>()
        while (statement.step()) {
            values += if (statement.isNull(0)) null else statement.getText(0)
        }
        values
    }

private suspend fun PooledConnection.textOf(sql: String): String =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getText(0)
    }
