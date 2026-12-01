package io.github.tavantuan24.asalife.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tavantuan24.asalife.data.local.migration.Migration23To24
import java.io.File
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class Migration23To24Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun memoryTablesStartEmpty_andTheTranscriptSurvives() {
        val file = File(fixture.directory, "helper24.db")
        SchemaDatabaseFixture.createVersion(file, 23)
        BundledSQLiteDriver().open(file.absolutePath).use { seed ->
            seed.execSQL("INSERT INTO chat_messages (id, role, content, createdAt) VALUES ('m1', 'user', 'chào Asa', 1)")
        }
        val helper = MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            file,
            BundledSQLiteDriver(),
            AsaLifeDatabase::class,
            databaseFactory = { AsaDatabaseConstructor.initialize() },
        )
        helper.runMigrationsAndValidate(24, listOf(Migration23To24)).use { migrated ->
            migrated.prepare("SELECT content FROM chat_messages WHERE id = 'm1'").use { row ->
                check(row.step())
                assertEquals("chào Asa", row.getText(0))
            }
            for (table in listOf("chat_memories", "chat_summary")) {
                migrated.prepare("SELECT COUNT(*) FROM $table").use { row ->
                    check(row.step())
                    assertEquals(0L, row.getLong(0), table)
                }
            }
        }
    }
}
