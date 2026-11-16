package io.github.tavantuan24.asalife.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration15To16
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration15To16Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun populatedV15_keepsEveryExistingRowAndBalance_andAddsEmptyAsaHomeTables() {
        val file = File(fixture.directory, "v15.db")
        SchemaDatabaseFixture.createVersion(file, 15)
        val seed = BundledSQLiteDriver().open(file.absolutePath)
        val before: Map<String, List<String>>
        try {
            seed.execSQL("PRAGMA foreign_keys = ON")
            seed.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1700000000000, 1)")
            seed.execSQL("INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled, roomSlot) VALUES ('decor_lamp', 'DECORATION', 'Đèn', 150, 'decor.lamp.v1', 0, 1, 'LAMP')")
            seed.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('g', 'lan', 'GIFT', 50, 'NEW_USER', 'v1', 1, 'gift:lan')")
            seed.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey, questId, localDate, attempt, zoneAtAward) VALUES ('r', 'lan', 'REWARD', 200, 'QUEST', 'wake', 2, 'reward:lan:wake', 'wake', '2026-11-16', 1, 'Asia/Bangkok')")
            seed.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('p', 'lan', 'PURCHASE', -150, 'SHOP_ITEM', 'decor_lamp', 3, 'purchase:lan:op')")
            seed.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('lan', 'decor_lamp', 1)")
            seed.execSQL("INSERT INTO decoration_slots (userId, slot, itemId, updatedAt) VALUES ('lan', 'LAMP', 'decor_lamp', 4)")
            before = snapshot(seed)
        } finally {
            seed.close()
        }
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        // Validates the migrated schema against 16.json (Room's identity/table check).
        val migrated = helper.runMigrationsAndValidate(16, listOf<Migration>(Migration15To16))
        try {
            assertEquals(before, snapshot(migrated))
            assertEquals("100", migrated.text("SELECT SUM(amountSigned) FROM wallet_transactions WHERE userId = 'lan'"))
            ASAHOME_TABLES.forEach { table ->
                assertEquals("0", migrated.text("SELECT COUNT(*) FROM `$table`"), table)
            }
            assertEquals("16", migrated.text("PRAGMA user_version"))
            assertEquals("", migrated.allText("PRAGMA foreign_key_check").joinToString())
        } finally {
            migrated.close()
        }
    }

    @Test
    fun migrationSql_isExactlyTheGenerated16JsonSql() {
        val database = JSONObject(SchemaDatabaseFixture.readSchema("16.json")).getJSONObject("database")
        val expected = mutableListOf<String>()
        val entities = database.getJSONArray("entities")
        for (index in 0 until entities.length()) {
            val entity = entities.getJSONObject(index)
            val table = entity.getString("tableName")
            if (!table.startsWith("asahome_")) continue
            expected += entity.getString("createSql").replace("\${TABLE_NAME}", table)
            val indices = entity.optJSONArray("indices") ?: continue
            for (i in 0 until indices.length()) expected += indices.getJSONObject(i).getString("createSql").replace("\${TABLE_NAME}", table)
        }
        assertEquals(expected, Migration15To16.STATEMENTS)
        assertEquals(ASAHOME_TABLES.sorted(), expected.filter { it.startsWith("CREATE TABLE") }.map { it.substringAfter('`').substringBefore('`') }.sorted())
        assertTrue(Migration15To16.STATEMENTS.none { it.contains("ALTER", ignoreCase = true) || it.contains("DROP", ignoreCase = true) || it.contains("INSERT", ignoreCase = true) })
    }

    @Test
    fun freshV16_andChainFromV1_haveIdenticalAsaHomeSchema() = runBlocking<Unit> {
        val fresh = fixture.open()
        RoomProfileRepositoryHolder.init(fresh, fixture)
        fresh.close()
        val freshSchema = SchemaDatabaseFixture.queryTexts(fixture.databaseFile, SCHEMA_SQL)
        assertEquals(16L, SchemaDatabaseFixture.queryLong(fixture.databaseFile, "PRAGMA user_version"))

        val chained = File(fixture.directory, "chain.db")
        SchemaDatabaseFixture.createV1(chained)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val upgraded = createAndroidDatabase(context, chained, Dispatchers.IO, fixture.time)
        assertEquals(50L, upgraded.walletDao().balance(SchemaDatabaseFixture.PROFILE_ID))
        upgraded.close()
        val chainedSchema = SchemaDatabaseFixture.queryTexts(chained, SCHEMA_SQL)
        assertEquals(16L, SchemaDatabaseFixture.queryLong(chained, "PRAGMA user_version"))
        assertEquals(freshSchema, chainedSchema)
        assertEquals(ASAHOME_TABLES.size, freshSchema.count { it.startsWith("CREATE TABLE") })
    }

    @Test
    fun downgradeFromNewerVersion_isRefused_andKeepsData() = runBlocking<Unit> {
        val db = fixture.open()
        RoomProfileRepositoryHolder.init(db, fixture)
        db.close()
        val raw = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        try {
            raw.execSQL("PRAGMA user_version = 17")
        } finally {
            raw.close()
        }
        val context = ApplicationProvider.getApplicationContext<Context>()
        val newer = Room.databaseBuilder<AsaLifeDatabase>(context, fixture.databaseFile.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .addMigrations(*asaLifeMigrations(fixture.time))
            .build()
        try {
            newer.profileDao().findProfile()
            fail("opening a v17 database must not silently downgrade")
        } catch (expected: IllegalStateException) {
            // Room refuses: no destructive fallback configured.
        } finally {
            newer.close()
        }
        assertEquals(1L, SchemaDatabaseFixture.queryLong(fixture.databaseFile, "SELECT COUNT(*) FROM user_profiles"))
        assertEquals(50L, SchemaDatabaseFixture.queryLong(fixture.databaseFile, "SELECT SUM(amountSigned) FROM wallet_transactions"))
    }

    private fun snapshot(connection: SQLiteConnection): Map<String, List<String>> =
        listOf("user_profiles", "wallet_transactions", "shop_items", "inventory_entries", "decoration_slots").associateWith { table ->
            connection.allText("SELECT * FROM `$table`", allColumns = true)
        }

    private companion object {
        val ASAHOME_TABLES = listOf(
            "asahome_house_catalog", "asahome_room_catalog", "asahome_furniture_catalog", "asahome_owned_houses",
            "asahome_state", "asahome_furniture_inventory", "asahome_placements", "asahome_room_appearance",
            "asahome_projects", "asahome_purchases", "asahome_meta",
        )
        const val SCHEMA_SQL = "SELECT sql FROM sqlite_master WHERE name LIKE '%asahome%' AND sql IS NOT NULL ORDER BY name"
    }
}

private object RoomProfileRepositoryHolder {
    suspend fun init(database: AsaLifeDatabase, fixture: FileDatabaseFixture) {
        fixture.repository(database).initialize()
    }
}

private fun SQLiteConnection.text(sql: String): String = prepare(sql).use { statement ->
    check(statement.step())
    if (statement.isNull(0)) "" else statement.getText(0)
}

private fun SQLiteConnection.allText(sql: String, allColumns: Boolean = false): List<String> = prepare(sql).use { statement ->
    val rows = mutableListOf<String>()
    while (statement.step()) {
        val count = if (allColumns) statement.getColumnCount() else 1
        rows += (0 until count).joinToString("|") { if (statement.isNull(it)) "∅" else statement.getText(it) }
    }
    rows
}
