package io.github.tavantuan24.asalife.data.local

import android.content.Context
import androidx.room.useWriterConnection
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration1To2
import io.github.tavantuan24.asalife.data.local.migration.Migration2To3
import io.github.tavantuan24.asalife.data.local.migration.Migration3To4
import io.github.tavantuan24.asalife.data.local.migration.Migration4To5
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration4To5Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun migrationTestHelper_validatesSchema5_andKeepsV4Rows() {
        val file = File(fixture.directory, "helper-v4.db")
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        val created = helper.createDatabase(4)
        created.execSQL(
            "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
        )
        created.close()
        val migrated = helper.runMigrationsAndValidate(5, listOf(Migration4To5))
        val names = migrated.rows("SELECT displayName FROM user_profiles WHERE id = 'kept'")
        assertEquals(listOf("Asa"), names)
        assertEquals(listOf("0"), migrated.rows("SELECT COUNT(*) FROM alarms"))
        assertEquals(listOf("0"), migrated.rows("SELECT COUNT(*) FROM alarm_sessions"))
        assertEquals(listOf("0"), migrated.rows("SELECT COUNT(*) FROM alarm_misses"))
        assertEquals(listOf("0"), migrated.rows("SELECT COUNT(*) FROM alarm_reward_claims"))
        migrated.close()
    }

    @Test
    fun freshAndMigratedDatabases_shareTheSameTables() = runBlocking {
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 4)
        val connection = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL(
                "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('kept', 'Asa', 'UNSET', 1700000000000)",
            )
        } finally {
            connection.close()
        }
        val migrated = fixture.open()
        assertEquals("Asa", migrated.profileDao().findProfile()?.displayName)
        assertEquals(0, migrated.alarmDao().count("kept"))
        val freshFile = File(fixture.directory, "fresh-v5.db")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val fresh = createAndroidDatabase(context, freshFile, Dispatchers.IO, fixture.time)
        fresh.profileDao().profileCount()
        assertEquals(schemaSignature(fresh), schemaSignature(migrated))
        fresh.close()
        migrated.close()
    }

    @Test
    fun overflowRefund_clampsAndStillOpensAtVersion5() = runBlocking {
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 3)
        val seed = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            seed.execSQL("PRAGMA foreign_keys = ON")
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('rich', 'Asa', 'UNSET', 1700000000000)")
            seed.execSQL("INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled) VALUES ('food_cookie', 'FOOD', 'Bánh quy', 30, 'food.cookie.v1', 1, 1)")
            seed.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('rich', 'food_cookie', 2)")
            seed.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('p1', 'rich', 'PURCHASE', -9223372036854775807, 'SHOP_ITEM', 'food_cookie', 1, 'purchase:rich:1')")
            seed.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('p2', 'rich', 'PURCHASE', -1, 'SHOP_ITEM', 'food_cookie', 2, 'purchase:rich:2')")
        } finally {
            seed.close()
        }
        val database = fixture.open()
        val refunds = database.walletDao().history("rich").filter { it.type == "REFUND" }
        assertEquals(listOf(Long.MAX_VALUE), refunds.map { it.amountSigned })
        assertEquals(10L, database.useWriterConnection { it.longOf("PRAGMA user_version") })
        database.close()
        val again = fixture.open()
        assertEquals(-1L, again.walletDao().balance("rich"))
        assertTrue(again.alarmDao().list("rich").isEmpty())
        again.close()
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

private suspend fun androidx.room.PooledConnection.longOf(sql: String): Long =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getLong(0)
    }
