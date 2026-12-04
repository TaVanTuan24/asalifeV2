package io.github.tavantuan24.asalife.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration12To13
import io.github.tavantuan24.asalife.data.repository.RoomProfileRepository
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import io.github.tavantuan24.asalife.domain.model.ShopSeeds

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration12To13Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun migrationHelper_validates13AndOnlyGrandfathersWelcomeFlag() {
        val file = File(fixture.directory, "helper.db")
        seedProfile(file, id = "lan", name = "Lan", gender = "FEMALE", age = 21, occupation = "sinh viên", schedule = "ca sáng", nameProvided = true)
        raw(file) { connection ->
            connection.execSQL(
                """
                INSERT INTO app_settings
                    (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction, characterRenderMode, installId, chatPrivacyAccepted, ttsAutoRead, profileIncomplete, nudgesEnabled)
                VALUES
                    ('lan', 0, 0, 'DARK', 1, 'S', 'LEFT', 0.25, 0.1, 'SPRITE', 'install-lan', 1, 1, 1, 0)
                """.trimIndent(),
            )
        }
        val migrated = helper(file).runMigrationsAndValidate(13, listOf(Migration12To13))
        try {
            assertEquals(listOf("1"), migrated.cell("SELECT onboardingComplete FROM app_settings WHERE userId = 'lan'"))
            assertEquals(listOf("0"), migrated.cell("SELECT soundEnabled FROM app_settings WHERE userId = 'lan'"))
            assertEquals(listOf("DARK"), migrated.cell("SELECT themeChoice FROM app_settings WHERE userId = 'lan'"))
            assertEquals(listOf("1"), migrated.cell("SELECT floatingAsaEnabled FROM app_settings WHERE userId = 'lan'"))
            assertEquals(listOf("0"), migrated.cell("SELECT nudgesEnabled FROM app_settings WHERE userId = 'lan'"))
            assertEquals(listOf("1"), migrated.cell("SELECT profileIncomplete FROM app_settings WHERE userId = 'lan'"))
            assertEquals(listOf("Lan"), migrated.cell("SELECT displayName FROM user_profiles WHERE id = 'lan'"))
            assertEquals(listOf("21"), migrated.cell("SELECT ageYears FROM user_profiles WHERE id = 'lan'"))
            assertEquals(listOf("1"), migrated.cell("SELECT nameProvided FROM user_profiles WHERE id = 'lan'"))
            assertEquals(emptyList(), migrated.cell("PRAGMA foreign_key_check"))
        } finally {
            migrated.close()
        }
        assertSchemasDifferOnlyByVersion()
    }

    @Test
    fun room12IncompleteAndSkippedProfiles_openHomeWithoutDemographicWrites() = runBlocking {
        val file = File(fixture.directory, "people.db")
        SchemaDatabaseFixture.createVersion(file, 12)
        raw(file) { connection ->
            insertProfile(connection, "done", "Lan", "FEMALE", 21, "sinh viên", "ca sáng", true)
            insertProfile(connection, "miss", "Lan", "FEMALE", null, null, null, true)
            insertProfile(connection, "skip", "Bạn", null, null, null, null, false)
            connection.execSQL(
                """
                INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, profileIncomplete)
                VALUES
                    ('done', 1, 1, 'SYSTEM', 0),
                    ('miss', 0, 1, 'SYSTEM', 1),
                    ('skip', 0, 1, 'DARK', 1)
                """.trimIndent(),
            )
        }
        val migrated = createAndroidDatabase(androidx.test.core.app.ApplicationProvider.getApplicationContext(), file, Dispatchers.IO, fixture.time)
        val skip = migrated.useWriterConnection { it.textOf("SELECT displayName || '|' || nameProvided || '|' || ifnull(gender,'') || '|' || ifnull(ageYears,'') || '|' || ifnull(occupation,'') FROM user_profiles WHERE id = 'skip'") }
        val miss = migrated.useWriterConnection { it.textOf("SELECT displayName || '|' || nameProvided || '|' || ifnull(gender,'') || '|' || ifnull(ageYears,'') || '|' || ifnull(occupation,'') FROM user_profiles WHERE id = 'miss'") }
        val done = migrated.useWriterConnection { it.textOf("SELECT displayName || '|' || nameProvided || '|' || gender || '|' || ageYears || '|' || occupation FROM user_profiles WHERE id = 'done'") }
        assertEquals("Bạn|0|||", skip)
        assertEquals("Lan|1|FEMALE||", miss)
        assertEquals("Lan|1|FEMALE|21|sinh viên", done)
        assertEquals(true, migrated.settingsDao().find("skip")?.onboardingComplete)
        assertEquals(true, migrated.settingsDao().find("miss")?.onboardingComplete)
        assertEquals(true, migrated.settingsDao().find("done")?.onboardingComplete)
        assertEquals(true, migrated.settingsDao().find("miss")?.profileIncomplete)
        assertEquals(true, migrated.settingsDao().find("skip")?.profileIncomplete)
        assertEquals(false, migrated.settingsDao().find("done")?.profileIncomplete)
        assertEquals("DARK", migrated.settingsDao().find("skip")?.themeChoice)
        assertEquals(24L, migrated.useWriterConnection { it.longOf("PRAGMA user_version") })
        migrated.close()
    }

    @Test
    fun allProductRowsAndDeliberatePreferences_surviveUpgradeAndReopen() = runBlocking {
        val file = fixture.databaseFile
        seedFull(file)
        val before = snapshot(file)
        val giftBefore = rawValue(file, "SELECT id || '|' || createdAt || '|' || amountSigned || '|' || idempotencyKey FROM wallet_transactions WHERE idempotencyKey = 'gift:lan:new-user-v1'")
        val sumBefore = rawValue(file, "SELECT SUM(amountSigned) FROM wallet_transactions")
        val opened = fixture.open()
        RoomProfileRepository(opened, fixture.time).initialize()
        opened.close()
        val again = fixture.open()
        RoomProfileRepository(again, fixture.time).initialize()
        assertEquals(true, again.settingsDao().onboardingComplete("lan"))
        assertEquals("install-lan", again.settingsDao().find("lan")?.installId)
        assertEquals(false, again.settingsDao().find("lan")?.soundEnabled)
        assertEquals("DARK", again.settingsDao().find("lan")?.themeChoice)
        assertEquals(true, again.settingsDao().find("lan")?.floatingAsaEnabled)
        assertEquals(false, again.settingsDao().nudgesEnabled("lan"))
        assertEquals(true, again.settingsDao().find("lan")?.chatPrivacyAccepted)
        assertEquals(true, again.settingsDao().find("lan")?.profileIncomplete)
        assertEquals(0, again.useWriterConnection { connection ->
            connection.usePrepared("PRAGMA foreign_key_check") { statement ->
                var count = 0
                while (statement.step()) count++
                count
            }
        })
        again.close()
        val after = snapshot(file)
        // Reopening seeds the focus task (added after v13); every other row is unchanged.
        val focusRow = "focus|Tập trung 25 phút|FOCUS|40|1|1"
        assertEquals(before.minus("app_settings"), after.minus("app_settings").mapValues { (table, rows) ->
            when (table) {
                "quest_definitions" -> rows - focusRow
                // Outfits added after v13 (Xanh SM, then the PR #71 Live2D outfits).
                "shop_items" -> rows.filterNot { it.substringBefore('|') in ShopSeeds.gifted + "outfit_xanhsm" }
                // Reopening also gifts those outfits.
                "inventory_entries" -> rows - ShopSeeds.gifted.map { "lan|$it|1" }.toSet()
                // The current schema appends the default dismiss challenge, Asa switch and city.
                "alarms" -> rows.map { it.removeSuffix("|0|0|") }
                else -> rows
            }
        })
        assertTrue(focusRow in after.getValue("quest_definitions"))
        val settingsBefore = before.getValue("app_settings").single()
        val settingsAfter = after.getValue("app_settings").single()
        assertTrue(settingsBefore.startsWith("lan|0|"))
        assertEquals("lan|1|" + settingsBefore.removePrefix("lan|0|") + "|Schedule|Day|0|0|0||RARE|NULL|0|0|0|0|CHEERFUL|", settingsAfter)
        assertEquals(giftBefore, rawValue(file, "SELECT id || '|' || createdAt || '|' || amountSigned || '|' || idempotencyKey FROM wallet_transactions WHERE idempotencyKey = 'gift:lan:new-user-v1'"))
        assertEquals(sumBefore, rawValue(file, "SELECT SUM(amountSigned) FROM wallet_transactions"))
        assertEquals(1, rawValue(file, "SELECT COUNT(*) FROM wallet_transactions WHERE type = 'GIFT'").toInt())
    }

    @Test
    fun missingLegacySettings_areRepairedWithoutOptingIntoFeatures() = runBlocking {
        val file = File(fixture.directory, "missing.db")
        seedProfile(file, id = "gap", name = "Bạn", gender = null, age = null, occupation = null, schedule = null, nameProvided = false)
        val migrated = createAndroidDatabase(androidx.test.core.app.ApplicationProvider.getApplicationContext(), file, Dispatchers.IO, fixture.time)
        val settings = migrated.settingsDao().find("gap")
        assertEquals(true, settings?.onboardingComplete)
        assertEquals(true, settings?.soundEnabled)
        assertEquals("SYSTEM", settings?.themeChoice)
        assertEquals(false, settings?.floatingAsaEnabled)
        assertEquals("M", settings?.bubbleSize)
        assertEquals("RIGHT", settings?.bubbleEdge)
        assertEquals(0.5, settings?.bubbleYFraction)
        assertEquals(-1.0, settings?.bubbleXFraction)
        assertEquals("LIVE2D", settings?.characterRenderMode)
        assertEquals("", settings?.installId)
        assertEquals(false, settings?.chatPrivacyAccepted)
        assertEquals(false, settings?.ttsAutoRead)
        assertEquals(false, settings?.profileIncomplete)
        assertEquals(false, settings?.nudgesEnabled)
        assertEquals("Bạn", migrated.profileDao().findProfile()?.displayName)
        assertEquals(false, migrated.profileDao().findProfile()?.nameProvided)
        migrated.close()
    }

    @Test
    fun freshCurrentAndEmptyLegacyDatabase_keepWelcomeUncompleted() = runBlocking {
        val fresh = fixture.open()
        val seeded = RoomProfileRepository(fresh, fixture.time).initialize()
        assertEquals(false, fresh.settingsDao().onboardingComplete(seeded.id))
        assertEquals(false, seeded.nameProvided)
        val gifts = fresh.useWriterConnection { it.longOf("SELECT COUNT(*) FROM wallet_transactions WHERE type = 'GIFT'") }
        assertEquals(1L, gifts)
        fresh.close()

        fixture.resetFile()
        SchemaDatabaseFixture.createVersion(fixture.databaseFile, 12)
        val legacy = fixture.open()
        val profile = RoomProfileRepository(legacy, fixture.time).initialize()
        assertEquals(false, legacy.settingsDao().onboardingComplete(profile.id))
        assertEquals(false, profile.nameProvided)
        assertEquals(1L, legacy.useWriterConnection { it.longOf("SELECT COUNT(*) FROM user_profiles") })
        assertEquals(1L, legacy.useWriterConnection { it.longOf("SELECT COUNT(*) FROM wallet_transactions WHERE type = 'GIFT'") })
        assertEquals(24L, legacy.useWriterConnection { it.longOf("PRAGMA user_version") })
        legacy.close()
    }

    @Test
    fun failedMigration_rollsBackAndRetryPreservesOriginalRows() = runBlocking {
        val file = File(fixture.directory, "rollback.db")
        seedProfile(file, id = "lan", name = "Lan", gender = "FEMALE", age = 21, occupation = "sinh viên", schedule = "ca sáng", nameProvided = true)
        raw(file) { connection ->
            connection.execSQL(
                """
                INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, installId, profileIncomplete, nudgesEnabled)
                VALUES ('lan', 0, 0, 'DARK', 'install-lan', 1, 0)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO wallet_transactions
                    (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey)
                VALUES ('gift-lan', 'lan', 'GIFT', 50, 'NEW_USER', 'new-user-v1', 1700000000000, 'gift:lan:new-user-v1')
                """.trimIndent(),
            )
            connection.execSQL(
                """
                CREATE TRIGGER wp2_abort_welcome BEFORE UPDATE OF onboardingComplete ON app_settings
                BEGIN
                    SELECT RAISE(ABORT, 'wp2 test failure');
                END
                """.trimIndent(),
            )
        }
        val before = snapshot(file)
        val failed = runCatching {
            val database = createAndroidDatabase(androidx.test.core.app.ApplicationProvider.getApplicationContext(), file, Dispatchers.IO, fixture.time)
            try {
                database.profileDao().findProfile()
            } finally {
                database.close()
            }
        }
        assertTrue(failed.isFailure, "migration should abort")
        assertEquals(12L, rawValue(file, "PRAGMA user_version").toLong())
        assertEquals(before, snapshot(file))
        raw(file) { it.execSQL("DROP TRIGGER wp2_abort_welcome") }
        val recovered = createAndroidDatabase(androidx.test.core.app.ApplicationProvider.getApplicationContext(), file, Dispatchers.IO, fixture.time)
        assertEquals(24L, recovered.useWriterConnection { it.longOf("PRAGMA user_version") })
        assertEquals(true, recovered.settingsDao().onboardingComplete("lan"))
        assertEquals("Lan", recovered.profileDao().findProfile()?.displayName)
        assertEquals(21, recovered.profileDao().findProfile()?.ageYears)
        assertEquals(true, recovered.profileDao().findProfile()?.nameProvided)
        assertEquals("install-lan", recovered.settingsDao().find("lan")?.installId)
        assertEquals(false, recovered.settingsDao().find("lan")?.soundEnabled)
        assertEquals(50L, recovered.walletDao().balance("lan"))
        assertEquals("gift-lan|1700000000000|50|gift:lan:new-user-v1", recovered.useWriterConnection {
            it.textOf("SELECT id || '|' || createdAt || '|' || amountSigned || '|' || idempotencyKey FROM wallet_transactions WHERE id = 'gift-lan'")
        })
        recovered.close()
    }

    private fun helper(file: File) = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        file,
        BundledSQLiteDriver(),
        AsaLifeDatabase::class,
        databaseFactory = { AsaDatabaseConstructor.initialize() },
    )
}

private fun seedProfile(
    file: File,
    id: String,
    name: String,
    gender: String?,
    age: Int?,
    occupation: String?,
    schedule: String?,
    nameProvided: Boolean,
) {
    SchemaDatabaseFixture.createVersion(file, 12)
    raw(file) { connection ->
        insertProfile(connection, id, name, gender, age, occupation, schedule, nameProvided)
    }
}

private fun insertProfile(
    connection: SQLiteConnection,
    id: String,
    name: String,
    gender: String?,
    age: Int?,
    occupation: String?,
    schedule: String?,
    nameProvided: Boolean,
) {
    connection.prepare(
        "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, gender, ageYears, occupation, workSchedule, nameProvided) VALUES (?, ?, 'UNSET', 1700000000000, ?, ?, ?, ?, ?)",
    ).use { statement ->
        statement.bindText(1, id)
        statement.bindText(2, name)
        if (gender == null) statement.bindNull(3) else statement.bindText(3, gender)
        if (age == null) statement.bindNull(4) else statement.bindLong(4, age.toLong())
        if (occupation == null) statement.bindNull(5) else statement.bindText(5, occupation)
        if (schedule == null) statement.bindNull(6) else statement.bindText(6, schedule)
        statement.bindLong(7, if (nameProvided) 1L else 0L)
        statement.step()
    }
}

private fun seedFull(file: File) {
    seedProfile(file, "lan", "Lan", "FEMALE", null, null, "ca sáng", false)
    raw(file) { connection ->
        connection.execSQL(
            """
            INSERT INTO app_settings
                (userId, onboardingComplete, soundEnabled, themeChoice, floatingAsaEnabled, bubbleSize, bubbleEdge, bubbleYFraction, bubbleXFraction, characterRenderMode, installId, chatPrivacyAccepted, ttsAutoRead, profileIncomplete, nudgesEnabled)
            VALUES
                ('lan', 0, 0, 'DARK', 1, 'S', 'LEFT', 0.25, 0.1, 'SPRITE', 'install-lan', 1, 1, 1, 0)
            """.trimIndent(),
        )
        val items = listOf(
            listOf("outfit_pajama", "OUTFIT", "Bộ đồ ngủ", "150", "outfit.pajama.v1", "0", "1", "NULL"),
            listOf("outfit_office", "OUTFIT", "Đồ công sở", "250", "outfit.office.v1", "0", "1", "NULL"),
            listOf("accessory_beret", "ACCESSORY", "Mũ beret", "80", "accessory.beret.v1", "0", "1", "NULL"),
            listOf("accessory_glasses", "ACCESSORY", "Kính tròn", "120", "accessory.glasses.v1", "0", "1", "NULL"),
            listOf("food_bento", "FOOD", "Cơm hộp", "30", "food.bento.v1", "1", "1", "NULL"),
            listOf("food_latte", "FOOD", "Latte", "45", "food.latte.v1", "1", "1", "NULL"),
            listOf("food_cake", "FOOD", "Bánh dâu", "60", "food.cake.v1", "1", "1", "NULL"),
            listOf("decor_desk_lamp", "DECORATION", "Đèn bàn", "150", "decor.desk_lamp.v1", "0", "1", "'LAMP'"),
            listOf("decor_vase", "DECORATION", "Bình hoa anh đào", "100", "decor.vase.v1", "0", "1", "'VASE'"),
            listOf("decor_notebook", "DECORATION", "Sổ anh đào", "80", "decor.notebook.v1", "0", "1", "'NOTEBOOK'"),
            listOf("decor_pillow", "DECORATION", "Gối anh đào", "120", "decor.pillow.v1", "0", "1", "'PILLOW'"),
            listOf("decor_teddy", "DECORATION", "Gấu bông", "200", "decor.teddy.v1", "0", "1", "'TEDDY'"),
        )
        items.forEach { row ->
            connection.execSQL(
                "INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled, roomSlot) VALUES ('" + row[0] + "', '" + row[1] + "', '" + row[2] + "', " + row[3] + ", '" + row[4] + "', " + row[5] + ", " + row[6] + ", " + row[7] + ")",
            )
        }
        connection.execSQL("INSERT INTO quest_definitions (id, title, kind, rewardAmount, dailyLimit, enabled) VALUES ('wake', 'Thức dậy', 'WAKE', 30, 1, 1)")
        connection.execSQL("INSERT INTO quest_definitions (id, title, kind, rewardAmount, dailyLimit, enabled) VALUES ('start_day', 'Bắt đầu ngày làm việc hoặc học tập', 'START_DAY', 20, 1, 1)")
        connection.execSQL("INSERT INTO quest_definitions (id, title, kind, rewardAmount, dailyLimit, enabled) VALUES ('personal_goal', 'Hoàn thành mục tiêu cá nhân', 'PERSONAL_GOAL', 50, 1, 1)")
        connection.execSQL("INSERT INTO quest_progress (id, userId, questId, localDate, attempt, zoneAtStart, status, elapsedMillis, runningSinceElapsedMillis, bootSessionId, updatedAt) VALUES ('attempt-lan', 'lan', 'wake', '2026-11-03', 1, 'UTC', 'CLAIMED', 0, NULL, NULL, 1700000001000)")
        connection.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift-lan', 'lan', 'GIFT', 50, 'NEW_USER', 'new-user-v1', 1700000000000, 'gift:lan:new-user-v1')")
        connection.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey, questId, localDate, attempt, zoneAtAward) VALUES ('reward-lan', 'lan', 'REWARD', 30, 'QUEST', 'attempt-lan', 1700000001000, 'reward:lan:wake:2026-11-03:1', 'wake', '2026-11-03', 1, 'UTC')")
        connection.execSQL("INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('purchase-lan', 'lan', 'PURCHASE', -30, 'SHOP_ITEM', 'food_bento', 1700000002000, 'purchase:lan:op-1')")
        connection.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('lan', 'outfit_pajama', 1)")
        connection.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('lan', 'accessory_beret', 1)")
        connection.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('lan', 'accessory_glasses', 1)")
        connection.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('lan', 'food_bento', 2)")
        connection.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('lan', 'decor_desk_lamp', 1)")
        connection.execSQL("INSERT INTO item_consumptions (userId, operationId, itemId, createdAt) VALUES ('lan', 'eat-1', 'food_bento', 1700000002500)")
        connection.execSQL("INSERT INTO companion_states (userId, mood, currentPose, equippedOutfitId, equippedAccessoryId, equippedDecorationId, updatedAt, equippedEyewearId) VALUES ('lan', 'IDLE', 'asa.pose.idle.v1', 'outfit_pajama', 'accessory_beret', 'decor_desk_lamp', 1700000003000, 'accessory_glasses')")
        connection.execSQL("INSERT INTO decoration_slots (userId, slot, itemId, updatedAt) VALUES ('lan', 'LAMP', 'decor_desk_lamp', 1700000003000)")
        connection.execSQL("INSERT INTO alarms (id, userId, label, hour, minute, weekdays, enabled, speechAssetKey, createdAt, createdOrEditedAt, scheduledTriggerAt) VALUES ('alarm-on', 'lan', 'Dậy', 7, 0, 127, 1, 'voice_wakeup_greeting', 1700000004000, 1700000004000, 1700000005000)")
        connection.execSQL("INSERT INTO alarms (id, userId, label, hour, minute, weekdays, enabled, speechAssetKey, createdAt, createdOrEditedAt, scheduledTriggerAt) VALUES ('alarm-off', 'lan', 'Tắt', 22, 30, 31, 0, 'voice_wakeup_greeting', 1700000004100, 1700000004100, NULL)")
        connection.execSQL("INSERT INTO alarm_sessions (sessionId, alarmId, userId, scheduledAt, phase, snoozeCount, ringStartedAt, snoozeUntil, systemTriggered, createdOrEditedAt, rewardClaimed, updatedAt) VALUES ('session-ring', 'alarm-on', 'lan', 1700000005000, 'RINGING', 0, 1700000005000, NULL, 1, 1700000004000, 0, 1700000005000)")
        connection.execSQL("INSERT INTO alarm_misses (alarmId, scheduledAt, notifiedAt) VALUES ('alarm-off', 1700000000000, 1700000000100)")
        connection.execSQL("INSERT INTO alarm_reward_claims (claimKey, userId, localDate, sessionId, transactionId, createdAt) VALUES ('claim:lan:2026-11-03', 'lan', '2026-11-03', 'session-ring', 'reward-lan', 1700000001000)")
        connection.execSQL("INSERT INTO chat_messages (id, role, content, createdAt) VALUES ('m1', 'user', 'chào Lan', 11)")
        connection.execSQL("INSERT INTO nudge_state (userId, lastWaterAt, lastLunchAt, lastEodAt, weekWindowStart, weekCount) VALUES ('lan', 1, 2, 3, 4, 5)")
        connection.execSQL("INSERT INTO schedule_rules (id, userId, title, category, weekdaysMask, startMinute, endMinute, localDate, exceptionDates, createdAt) VALUES ('sched-week', 'lan', 'Công việc', 'WORK', 31, 510, 720, NULL, '', 1700000006000)")
        connection.execSQL("INSERT INTO schedule_rules (id, userId, title, category, weekdaysMask, startMinute, endMinute, localDate, exceptionDates, createdAt) VALUES ('sched-oor', 'lan', 'Lệch', 'OTHER', 0, 2000, 50, NULL, '2020-01-01', 1700000006100)")
        connection.execSQL("INSERT INTO schedule_rules (id, userId, title, category, weekdaysMask, startMinute, endMinute, localDate, exceptionDates, createdAt) VALUES ('sched-date', 'lan', 'Ngày cũ', 'PERSONAL', 0, 540, 600, '2024-05-01', '', 1700000006200)")
    }
}

private fun raw(file: File, block: (SQLiteConnection) -> Unit) {
    val connection = BundledSQLiteDriver().open(file.absolutePath)
    try {
        connection.execSQL("PRAGMA foreign_keys = ON")
        block(connection)
    } finally {
        connection.close()
    }
}

private fun rawValue(file: File, sql: String): String {
    val connection = BundledSQLiteDriver().open(file.absolutePath)
    try {
        return connection.cell(sql).singleOrNull().orEmpty()
    } finally {
        connection.close()
    }
}

private val snapshotTables = listOf(
    "user_profiles",
    "wallet_transactions",
    "app_settings",
    "companion_states",
    "quest_definitions",
    "quest_progress",
    "shop_items",
    "inventory_entries",
    "item_consumptions",
    "decoration_slots",
    "alarms",
    "alarm_sessions",
    "alarm_misses",
    "alarm_reward_claims",
    "chat_messages",
    "nudge_state",
    "schedule_rules",
)

private fun snapshot(file: File): Map<String, List<String>> {
    val connection = BundledSQLiteDriver().open(file.absolutePath)
    try {
        return snapshotTables.associateWith { table -> connection.lines("SELECT * FROM $table ORDER BY 1, 2, 3") }
    } finally {
        connection.close()
    }
}

private fun assertSchemasDifferOnlyByVersion() {
    fun load(version: Int): JSONObject {
        val text = Migration12To13Test::class.java.getResource("/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/$version.json")?.readText()
            ?: error("missing schema $version")
        return JSONObject(text).getJSONObject("database")
    }
    val twelve = load(12)
    val thirteen = load(13)
    assertEquals(12, twelve.getInt("version"))
    assertEquals(13, thirteen.getInt("version"))
    twelve.put("version", 0)
    thirteen.put("version", 0)
    assertEquals(twelve.toString(), thirteen.toString())
}

private fun SQLiteConnection.cell(sql: String): List<String?> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String?>()
        while (statement.step()) {
            values += if (statement.isNull(0)) null else statement.getText(0)
        }
        values
    }

private fun SQLiteConnection.lines(sql: String): List<String> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String>()
        val width = statement.getColumnCount()
        while (statement.step()) {
            values += (0 until width).joinToString("|") { index ->
                if (statement.isNull(index)) "NULL" else statement.getText(index)
            }
        }
        values
    }

private suspend fun androidx.room.PooledConnection.longOf(sql: String): Long =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getLong(0)
    }

private suspend fun androidx.room.PooledConnection.textOf(sql: String): String =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getText(0)
    }
