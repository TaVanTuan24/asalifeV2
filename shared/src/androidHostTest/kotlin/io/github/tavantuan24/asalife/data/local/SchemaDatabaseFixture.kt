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
        val root = JSONObject(readSchema("1.json"))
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
            connection.execSQL("PRAGMA user_version = 1")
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
