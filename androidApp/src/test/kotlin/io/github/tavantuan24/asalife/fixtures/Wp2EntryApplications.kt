package io.github.tavantuan24.asalife.fixtures

import android.content.Context
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.tavantuan24.asalife.di.AndroidAppContainer
import io.github.tavantuan24.asalife.platform.NoOpNudgeScheduler
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.nio.file.Files

class Room12UnfinishedApplication : TestAsaLifeApplication() {
    override val finishOnboarding: Boolean = false

    override fun createContainer(): AndroidAppContainer {
        val dir = databaseDir ?: Files.createTempDirectory("asalife-v12").toFile().also { databaseDir = it }
        val file = File(dir, "asalife.db")
        if (file.exists()) file.delete()
        createVersion(file, 12)
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL("INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, nameProvided) VALUES ('legacy', 'Bạn', 'UNSET', 1700000000000, 0)")
            connection.execSQL("INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, profileIncomplete) VALUES ('legacy', 0, 1, 'SYSTEM', 1)")
        } finally {
            connection.close()
        }
        return AndroidAppContainer(
            context = this,
            databaseFile = file,
            timeEnvironment = controlledTime,
            scheduler = NoOpNudgeScheduler,
        )
    }
}

class StartupReadFailureApplication : FreshInstallApplication() {
    override fun createContainer(): AndroidAppContainer {
        val container = super.createContainer()
        runBlocking {
            container.database.useWriterConnection { connection ->
                connection.execSQL(
                    "CREATE TRIGGER wp2_abort_init BEFORE INSERT ON user_profiles BEGIN SELECT RAISE(ABORT, 'wp2 test failure'); END",
                )
            }
        }
        return container
    }
}

private fun createVersion(file: File, version: Int) {
    val root = JSONObject(schemaText(version))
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
        connection.execSQL("PRAGMA user_version = " + version)
    } finally {
        connection.close()
    }
}

private fun schemaText(version: Int): String {
    val name = "shared/schemas/io.github.tavantuan24.asalife.data.local.AsaLifeDatabase/" + version + ".json"
    val candidates = listOf(File(name), File("../" + name), File("/workspace/asalifeV2/" + name))
    val file = candidates.firstOrNull { it.isFile } ?: error("missing schema " + candidates)
    return file.readText()
}
