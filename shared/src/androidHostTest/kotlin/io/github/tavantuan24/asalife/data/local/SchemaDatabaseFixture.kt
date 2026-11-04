package io.github.tavantuan24.asalife.data.local

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.io.File
import org.json.JSONObject

object SchemaDatabaseFixture {
    const val PROFILE_ID = "profile-v1"
    const val GIFT_ID = "gift-v1"
    const val DISPLAY_NAME = "Asa Kiểm"
    const val CREATED_AT = 1_700_000_000_000L
    const val GIFT_KEY = "gift:profile-v1:new-user-v1"

    fun createV1(file: File) {
        createVersion(file, 1)
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.prepare(
                "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES (?, ?, ?, ?)",
            ).use { statement ->
                statement.bindText(1, PROFILE_ID)
                statement.bindText(2, DISPLAY_NAME)
                statement.bindText(3, "UNSET")
                statement.bindLong(4, CREATED_AT)
                statement.step()
            }
            connection.prepare(
                """
                INSERT INTO wallet_transactions
                    (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
            ).use { statement ->
                statement.bindText(1, GIFT_ID)
                statement.bindText(2, PROFILE_ID)
                statement.bindText(3, "GIFT")
                statement.bindLong(4, 50L)
                statement.bindText(5, "NEW_USER")
                statement.bindText(6, "new-user-v1")
                statement.bindLong(7, CREATED_AT)
                statement.bindText(8, GIFT_KEY)
                statement.step()
            }
        } finally {
            connection.close()
        }
    }

    fun createVersion(file: File, version: Int) {
        val root = JSONObject(readSchema("$version.json"))
        val database = root.getJSONObject("database")
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            val entities = database.getJSONArray("entities")
            for (index in 0 until entities.length()) {
                val entity = entities.getJSONObject(index)
                val table = entity.getString("tableName")
                connection.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices")
                if (indices != null) {
                    for (indexIndex in 0 until indices.length()) {
                        val indexSql = indices.getJSONObject(indexIndex).getString("createSql")
                        connection.execSQL(indexSql.replace("\${TABLE_NAME}", table))
                    }
                }
            }
            val setup = database.getJSONArray("setupQueries")
            for (index in 0 until setup.length()) {
                connection.execSQL(setup.getString(index))
            }
            connection.execSQL("PRAGMA user_version = $version")
        } finally {
            connection.close()
        }
    }


    const val V2_PROFILE = "profile-v2"
    const val V2_GIFT = "gift-v2"
    const val V2_REWARD = "reward-v2"
    const val V2_PURCHASE = "purchase-v2"

    fun createPopulatedV2(file: File) {
        createVersion(file, 2)
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            exec(connection, "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('profile-v2', 'Asa Kiểm', 'UNSET', 1700000000000)")
            exec(connection, "INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice) VALUES ('profile-v2', 1, 0, 'DARK')")
            val items = listOf(
                listOf("outfit_sakura", "OUTFIT", "Váy hoa anh đào", "150", "outfit.sakura.v1", "0", "1"),
                listOf("outfit_evening", "OUTFIT", "Váy buổi tối", "250", "outfit.evening.v1", "0", "0"),
                listOf("accessory_bow", "ACCESSORY", "Nơ hồng", "80", "accessory.bow.v1", "0", "1"),
                listOf("accessory_star", "ACCESSORY", "Kẹp sao", "120", "accessory.star.v1", "0", "0"),
                listOf("food_cookie", "FOOD", "Bánh quy", "30", "food.cookie.v1", "1", "0"),
                listOf("food_onigiri", "FOOD", "Cơm nắm", "45", "food.onigiri.v1", "1", "0"),
                listOf("food_tea", "FOOD", "Trà ấm", "60", "food.tea.v1", "1", "0"),
                listOf("decor_plant", "DECORATION", "Chậu cây nhỏ", "100", "decor.plant.v1", "0", "0"),
                listOf("decor_lamp", "DECORATION", "Đèn bàn", "150", "decor.lamp.v1", "0", "0"),
                listOf("decor_wallpaper", "DECORATION", "Giấy dán tường", "200", "decor.wallpaper.v1", "0", "0"),
            )
            items.forEach { row ->
                exec(
                    connection,
                    "INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled) VALUES ('" + row[0] + "', '" + row[1] + "', '" + row[2] + "', " + row[3] + ", '" + row[4] + "', " + row[5] + ", " + row[6] + ")",
                )
            }
            listOf(
                listOf("wake", "Thức dậy", "WAKE", "30"),
                listOf("start_day", "Bắt đầu ngày làm việc hoặc học tập", "START_DAY", "20"),
                listOf("personal_goal", "Hoàn thành mục tiêu cá nhân", "PERSONAL_GOAL", "50"),
            ).forEach { quest ->
                exec(connection, "INSERT INTO quest_definitions (id, title, kind, rewardAmount, dailyLimit, enabled) VALUES ('" + quest[0] + "', '" + quest[1] + "', '" + quest[2] + "', " + quest[3] + ", 1, 1)")
            }
            exec(connection, "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift-v2', 'profile-v2', 'GIFT', 50, 'NEW_USER', 'new-user-v1', 1700000000000, 'gift:profile-v2:new-user-v1')")
            exec(connection, "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey, questId, localDate, attempt, zoneAtAward) VALUES ('reward-v2', 'profile-v2', 'REWARD', 30, 'QUEST', 'attempt-v2', 1700000001000, 'reward:profile-v2:wake:2026-11-03:1', 'wake', '2026-11-03', 1, 'UTC')")
            exec(connection, "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('purchase-v2', 'profile-v2', 'PURCHASE', -80, 'SHOP_ITEM', 'accessory_bow', 1700000002000, 'purchase:profile-v2:op-v2')")
            exec(connection, "INSERT INTO quest_progress (id, userId, questId, localDate, attempt, zoneAtStart, status, elapsedMillis, runningSinceElapsedMillis, bootSessionId, updatedAt) VALUES ('attempt-v2', 'profile-v2', 'wake', '2026-11-03', 1, 'UTC', 'CLAIMED', 0, NULL, NULL, 1700000001000)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-v2', 'accessory_bow', 1)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-v2', 'outfit_sakura', 1)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-v2', 'decor_plant', 1)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-v2', 'food_cookie', 2)")
            exec(connection, "INSERT INTO companion_states (userId, mood, currentPose, equippedOutfitId, equippedAccessoryId, equippedDecorationId, updatedAt) VALUES ('profile-v2', 'IDLE', 'asa.pose.idle.v1', 'outfit_sakura', 'accessory_bow', 'decor_plant', 1700000003000)")
        } finally {
            connection.close()
        }
    }

    const val V3_LEGACY = "profile-v3"
    const val V3_KEEP = "profile-keep"

    fun createPopulatedV3(file: File) {
        createVersion(file, 3)
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            insertV3Rows(connection)
        } finally {
            connection.close()
        }
    }

    fun insertV3Rows(connection: SQLiteConnection) {
            exec(connection, "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('profile-v3', 'Asa Kiểm', 'UNSET', 1700000000000)")
            exec(connection, "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('profile-keep', 'Giữ đồ', 'UNSET', 1700000000001)")
            exec(connection, "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt) VALUES ('profile-gap', 'Thiếu kho', 'UNSET', 1700000000002)")
            exec(connection, "INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice) VALUES ('profile-v3', 1, 0, 'DARK')")
            val items = listOf(
                listOf("outfit_sakura", "OUTFIT", "Váy hoa anh đào", "150", "outfit.sakura.v1", "0", "1"),
                listOf("accessory_bow", "ACCESSORY", "Nơ hồng", "80", "accessory.bow.v1", "0", "1"),
                listOf("food_cookie", "FOOD", "Bánh quy", "30", "food.cookie.v1", "1", "1"),
                listOf("decor_plant", "DECORATION", "Chậu cây nhỏ", "100", "decor.plant.v1", "0", "1"),
                listOf("outfit_pajama", "OUTFIT", "Bộ đồ ngủ", "150", "outfit.pajama.v1", "0", "1"),
                listOf("accessory_beret", "ACCESSORY", "Mũ beret", "80", "accessory.beret.v1", "0", "1"),
                listOf("decor_desk_lamp", "DECORATION", "Đèn bàn", "150", "decor.desk_lamp.v1", "0", "1"),
                listOf("decor_vase", "DECORATION", "Bình hoa anh đào", "100", "decor.vase.v1", "0", "1"),
            )
            items.forEach { row ->
                exec(
                    connection,
                    "INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled) VALUES ('" + row[0] + "', '" + row[1] + "', '" + row[2] + "', " + row[3] + ", '" + row[4] + "', " + row[5] + ", " + row[6] + ")",
                )
            }
            exec(connection, "INSERT INTO quest_definitions (id, title, kind, rewardAmount, dailyLimit, enabled) VALUES ('wake', 'Thức dậy', 'WAKE', 30, 1, 1)")
            exec(connection, "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift-v3', 'profile-v3', 'GIFT', 50, 'NEW_USER', 'new-user-v1', 1700000000000, 'gift:profile-v3:new-user-v1')")
            exec(connection, "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('purchase-bow', 'profile-v3', 'PURCHASE', -80, 'SHOP_ITEM', 'accessory_bow', 1700000002000, 'purchase:profile-v3:bow')")
            exec(connection, "INSERT INTO quest_progress (id, userId, questId, localDate, attempt, zoneAtStart, status, elapsedMillis, runningSinceElapsedMillis, bootSessionId, updatedAt) VALUES ('attempt-v3', 'profile-v3', 'wake', '2026-11-03', 1, 'UTC', 'CLAIMED', 0, NULL, NULL, 1700000001000)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-v3', 'accessory_bow', 1)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-v3', 'outfit_sakura', 1)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-v3', 'decor_plant', 1)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-v3', 'food_cookie', 2)")
            exec(connection, "INSERT INTO companion_states (userId, mood, currentPose, equippedOutfitId, equippedAccessoryId, equippedDecorationId, updatedAt) VALUES ('profile-v3', 'IDLE', 'asa.pose.idle.v1', 'outfit_sakura', 'accessory_bow', 'decor_plant', 1700000003000)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-keep', 'outfit_pajama', 1)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-keep', 'accessory_beret', 1)")
            exec(connection, "INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('profile-keep', 'decor_desk_lamp', 1)")
            exec(connection, "INSERT INTO companion_states (userId, mood, currentPose, equippedOutfitId, equippedAccessoryId, equippedDecorationId, updatedAt) VALUES ('profile-keep', 'IDLE', 'asa.pose.idle.v1', 'outfit_pajama', 'accessory_beret', 'decor_desk_lamp', 1700000003000)")
            exec(connection, "INSERT INTO companion_states (userId, mood, currentPose, equippedOutfitId, equippedAccessoryId, equippedDecorationId, updatedAt) VALUES ('profile-gap', 'IDLE', 'asa.pose.idle.v1', NULL, NULL, 'decor_vase', 1)")
    }

    private fun exec(connection: SQLiteConnection, sql: String) {
        connection.prepare(sql).use { it.step() }
    }

    fun readSchema(versionFile: String): String {
        val path = "/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/$versionFile"
        val stream = SchemaDatabaseFixture::class.java.getResourceAsStream(path)
            ?: error("Missing schema resource $path")
        return stream.bufferedReader().use { it.readText() }
    }

    fun queryTexts(file: File, sql: String): List<String> {
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            return connection.texts(sql)
        } finally {
            connection.close()
        }
    }

    fun queryLong(file: File, sql: String): Long {
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            connection.prepare(sql).use { statement ->
                check(statement.step())
                return statement.getLong(0)
            }
        } finally {
            connection.close()
        }
    }
}

private fun SQLiteConnection.texts(sql: String): List<String> =
    prepare(sql).use { statement ->
        val values = mutableListOf<String>()
        while (statement.step()) {
            values += statement.getText(0)
        }
        values
    }
