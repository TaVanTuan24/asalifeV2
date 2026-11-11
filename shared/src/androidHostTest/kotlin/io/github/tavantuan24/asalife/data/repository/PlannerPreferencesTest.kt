package io.github.tavantuan24.asalife.data.repository

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.tavantuan24.asalife.app.rememberedPlannerSection
import io.github.tavantuan24.asalife.app.rememberedScheduleView
import io.github.tavantuan24.asalife.data.local.FileDatabaseFixture
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], manifest = Config.NONE)
class PlannerPreferencesTest {
    private val fixture = FileDatabaseFixture()

    @After
    fun tearDown() = fixture.close()

    @Test
    fun sectionAndView_roundTripAcrossFileReopen() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomSettingsRepository(database)
        repository.setPlannerSection(userId, "Alarms")
        repository.setScheduleView(userId, "Week")
        database.close()
        val again = fixture.open()
        val reopened = RoomSettingsRepository(again)
        assertEquals("Alarms", reopened.observePlannerSection(userId).first())
        assertEquals("Week", reopened.observeScheduleView(userId).first())
        again.close()
    }

    @Test
    fun defaultsAndUnknownValues_useScheduleAndDayWithoutProductWrites() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val before = database.walletDao().balance(userId)
        database.close()
        val connection = BundledSQLiteDriver().open(fixture.databaseFile.absolutePath)
        connection.execSQL("UPDATE app_settings SET plannerSection = 'Nope', scheduleView = 'Later' WHERE userId = '$userId'")
        connection.close()
        val again = fixture.open()
        val repository = RoomSettingsRepository(again)
        val section = repository.observePlannerSection(userId).first()
        val view = repository.observeScheduleView(userId).first()
        assertEquals("Schedule", rememberedPlannerSection(section))
        assertEquals("Day", rememberedScheduleView(view))
        assertEquals("Nope", section)
        assertEquals(before, again.walletDao().balance(userId))
        assertEquals("SYSTEM", again.settingsDao().find(userId)?.themeChoice)
        again.close()
    }

    @Test
    fun failedPreferenceWrite_keepsOtherSettingsAndLedger() = runBlocking {
        val (database, userId) = fixture.seededDatabase()
        val repository = RoomSettingsRepository(database)
        repository.setSoundEnabled(userId, false)
        val before = database.walletDao().balance(userId)
        assertFails { repository.setPlannerSection(userId, "Nope") }
        assertFails { repository.setPlannerSection("missing-user", "Alarms") }
        assertFails { repository.setScheduleView(userId, "Month") }
        assertEquals(false, database.settingsDao().find(userId)?.soundEnabled)
        assertEquals("Schedule", database.settingsDao().find(userId)?.plannerSection)
        assertEquals("Day", database.settingsDao().find(userId)?.scheduleView)
        assertEquals(before, database.walletDao().balance(userId))
        database.close()
    }
}
