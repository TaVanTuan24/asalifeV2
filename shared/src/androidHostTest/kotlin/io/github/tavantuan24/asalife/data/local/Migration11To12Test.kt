package io.github.tavantuan24.asalife.data.local

import androidx.room.PooledConnection
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.data.repository.RoomProfileRepository
import io.github.tavantuan24.asalife.data.repository.RoomScheduleRepository
import io.github.tavantuan24.asalife.domain.repository.ScheduleWriteResult
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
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
class Migration11To12Test {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun v11ToCurrent_keepsProfileChatCoinsInventorySettingsAndNudges() = runBlocking {
        val file = File(fixture.directory, "v11.db")
        SchemaDatabaseFixture.createVersion(file, 11)
        val seed = BundledSQLiteDriver().open(file.absolutePath)
        try {
            seed.execSQL("PRAGMA foreign_keys = ON")
            seed.execSQL(
                "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, gender, ageYears, occupation, workSchedule, nameProvided) VALUES ('lan', 'Lan', 'UNSET', 1700000000000, 'FEMALE', 21, 'sinh viên', 'ca sáng', 1)",
            )
            seed.execSQL(
                "INSERT INTO app_settings (userId, onboardingComplete, soundEnabled, themeChoice, installId, profileIncomplete, nudgesEnabled) VALUES ('lan', 1, 1, 'DARK', 'install-lan', 0, 1)",
            )
            seed.execSQL("INSERT INTO chat_messages (id, role, content, createdAt) VALUES ('m1', 'user', 'chào Lan', 11)")
            seed.execSQL(
                "INSERT INTO wallet_transactions (id, userId, type, amountSigned, sourceType, sourceId, createdAt, idempotencyKey) VALUES ('gift-lan', 'lan', 'GIFT', 50, 'NEW_USER', 'new-user-v1', 1700000000000, 'gift:lan')",
            )
            seed.execSQL(
                "INSERT INTO shop_items (id, type, name, price, assetKey, isConsumable, enabled) VALUES ('food_cookie', 'FOOD', 'Bánh quy', 30, 'food.cookie.v1', 1, 1)",
            )
            seed.execSQL("INSERT INTO inventory_entries (userId, itemId, quantity) VALUES ('lan', 'food_cookie', 2)")
            seed.execSQL(
                "INSERT INTO nudge_state (userId, lastWaterAt, lastLunchAt, lastEodAt, weekWindowStart, weekCount) VALUES ('lan', 1, 2, 3, 4, 5)",
            )
        } finally {
            seed.close()
        }
        val migrated = createAndroidDatabase(ApplicationProvider.getApplicationContext(), file, Dispatchers.IO, fixture.time)
        val profile = migrated.profileDao().findProfile()
        assertEquals("Lan", profile?.displayName)
        assertEquals("ca sáng", profile?.workSchedule)
        assertEquals("sinh viên", profile?.occupation)
        assertEquals(21, profile?.ageYears)
        assertEquals(true, profile?.nameProvided)
        assertEquals("chào Lan", migrated.chatDao().all().single().content)
        assertEquals(50L, migrated.walletDao().balance("lan"))
        assertEquals(2L, migrated.inventoryDao().quantity("lan", "food_cookie"))
        assertEquals(true, migrated.settingsDao().nudgesEnabled("lan"))
        assertEquals(5, migrated.nudgeStateDao().find("lan")?.weekCount)
        assertEquals(0, migrated.scheduleDao().countAll())
        assertEquals(17L, migrated.useWriterConnection { it.longOf("PRAGMA user_version") })
        migrated.close()
    }

    @Test
    fun v10ToCurrent_keepsTheFreeTextScheduleAndName() = runBlocking {
        val file = File(fixture.directory, "v10.db")
        SchemaDatabaseFixture.createVersion(file, 10)
        val seed = BundledSQLiteDriver().open(file.absolutePath)
        try {
            seed.execSQL(
                "INSERT INTO user_profiles (id, displayName, preferredMode, createdAt, workSchedule) VALUES ('lan', 'Lan', 'UNSET', 1700000000000, 'ca sáng')",
            )
            seed.execSQL("INSERT INTO chat_messages (id, role, content, createdAt) VALUES ('m1', 'user', 'chào', 11)")
        } finally {
            seed.close()
        }
        val migrated = createAndroidDatabase(ApplicationProvider.getApplicationContext(), file, Dispatchers.IO, fixture.time)
        val profile = migrated.profileDao().findProfile()
        assertEquals("Lan", profile?.displayName)
        assertEquals("ca sáng", profile?.workSchedule)
        assertEquals(true, profile?.nameProvided)
        assertEquals("chào", migrated.chatDao().all().single().content)
        assertEquals(0, migrated.scheduleDao().countAll())
        assertEquals(17L, migrated.useWriterConnection { it.longOf("PRAGMA user_version") })
        migrated.close()
    }

    @Test
    fun offlineCrud_savesEditsAndDeletesOnDevice() = runBlocking {
        val database = fixture.open()
        val profile = RoomProfileRepository(database, fixture.time).initialize()
        val schedules = RoomScheduleRepository(database, fixture.time)
        val saved = schedules.save(
            profile.id,
            ScheduleInterval(
                title = "Công việc",
                category = ScheduleCategory.WORK,
                weekdaysMask = ScheduleWeekday.MONDAY.bit,
                startMinute = 8 * 60 + 30,
                endMinute = 12 * 60 + 45,
            ),
        )
        assertEquals(ScheduleWriteResult.Saved, saved)
        val stored = schedules.list(profile.id).single()
        assertEquals("Công việc", stored.title)
        assertEquals(
            ScheduleWriteResult.Saved,
            schedules.save(profile.id, stored.copy(title = "Công việc sửa")),
        )
        assertEquals("Công việc sửa", schedules.list(profile.id).single().title)
        assertEquals(ScheduleWriteResult.Saved, schedules.delete(profile.id, stored.id))
        assertEquals(0, schedules.list(profile.id).size)
        database.close()
    }
}

private suspend fun PooledConnection.longOf(sql: String): Long =
    usePrepared(sql) { statement ->
        check(statement.step())
        statement.getLong(0)
    }
