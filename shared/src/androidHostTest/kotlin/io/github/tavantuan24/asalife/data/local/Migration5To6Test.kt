package io.github.tavantuan24.asalife.data.local

import android.content.Context
import androidx.room.useWriterConnection
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration5To6
import java.io.File
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration5To6Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun migrationTestHelper_validatesSchema6_andKeepsV5Rows() {
        val file = File(fixture.directory, "helper-v5.db")
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        val created = helper.createDatabase(5)
        created.execSQL(
            "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
        )
        created.execSQL(
            "INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice) VALUES ('kept', 1, 0, 'DARK')",
        )
        created.execSQL(
            "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift', 'kept', 'GIFT', 50, 'SYSTEM', 'newbie', 1700000000000, 'gift:kept')",
        )
        created.close()
        val migrated = helper.runMigrationsAndValidate(6, listOf(Migration5To6))
        assertEquals(listOf("Asa"), migrated.rows("SELECT displayName FROM user_profiles WHERE id = 'kept'"))
        assertEquals(listOf("DARK"), migrated.rows("SELECT themeChoice FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("0"), migrated.rows("SELECT floatingAsaEnabled FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("M"), migrated.rows("SELECT bubbleSize FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("RIGHT"), migrated.rows("SELECT bubbleEdge FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("0.5"), migrated.rows("SELECT bubbleYFraction FROM app_settings WHERE userId = 'kept'"))
        assertEquals(listOf("50"), migrated.rows("SELECT amountSigned FROM wallet_transactions WHERE id = 'gift'"))
        migrated.close()
    }

    @Test
    fun freshAndMigratedDatabases_shareTheSameTables() = runBlocking {
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 5)
        val connection = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL(
                "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
            )
            connection.execSQL(
                "INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice) VALUES ('kept', 1, 1, 'SYSTEM')",
            )
        } finally {
            connection.close()
        }
        val migrated = fixture.open()
        assertEquals("Asa", migrated.profileDao().findProfile()?.displayName)
        assertEquals(false, migrated.settingsDao().overlay("kept")?.floatingAsaEnabled)
        assertEquals("SYSTEM", migrated.settingsDao().find("kept")?.themeChoice)
        val freshFile = File(fixture.directory, "fresh-v6.db")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fresh = createAndroidDatabase(context, freshFile, Dispatchers.IO, fixture.time)
        fresh.profileDao().profileCount()
        assertEquals(schemaSignature(fresh), schemaSignature(migrated))
        fresh.close()
        migrated.close()
    }
}

private fun androidx.sqlite.SQLiteConnection.rows(sql: String): List<String> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) values += statement.getText(0)
        values
    }

private suspend fun schemaSignature(database: AsaLifeDatabase): List<String> =
    database.useWriterConnection { connection ->
        val tables = connection.textsOf(
            """
            SELECT name FROM sqlite_master
            WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name != 'room_master_table' AND name NOT LIKE 'android_%'
            ORDER BY name
            """.trimIndent(),
        )
        val columns = mutableListOf<String>()
        val foreignKeys = mutableListOf<String>()
        val master = connection.textsOf(
            """
            SELECT type || '|' || name || '|' || IFNULL(sql, '')
            FROM sqlite_master
            WHERE name NOT LIKE 'sqlite_%' AND name != 'room_master_table' AND name NOT LIKE 'android_%'
            ORDER BY type, name
            """.trimIndent(),
        )
        for (table in tables) {
            columns += connection.textsOf("SELECT '$table' || '|' || name || '|' || type FROM pragma_table_info('$table')")
            foreignKeys += connection.textsOf("SELECT '$table' || '|' || `table` || '|' || `from` FROM pragma_foreign_key_list('$table')")
        }
        master + columns + foreignKeys
    }

private suspend fun androidx.room.PooledConnection.textsOf(sql: String): List<String> =
    usePrepared(sql) { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) values += statement.getText(0)
        values
    }
