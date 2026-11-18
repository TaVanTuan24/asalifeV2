package io.github.tavantuan24.asalife.widget

import android.widget.FrameLayout
import android.widget.TextView
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.feature.home.TodayGlance
import io.github.tavantuan24.asalife.feature.home.loadTodayGlance
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class TodayWidgetTest {
    private val app get() = RuntimeEnvironment.getApplication() as TestAsaLifeApplication

    @After
    fun tearDown() = app.deleteDatabaseDir()

    private val saigon = TimeZone.of("Asia/Saigon")
    private val today = LocalDate.parse("2026-11-17")

    private fun glance(done: Int, at: String?) =
        TodayGlance(today, saigon, done, 3, 120L, at?.let { Instant.parse(it) })

    @Test
    fun text_saysTasksAndWhenTheNextAlarmRings_withoutItsLabel() {
        assertEquals("Việc nhỏ: xong 1/3", TodayWidgetProvider.tasksText(app, glance(1, null)))
        assertEquals("Xong cả 3 việc nhỏ rồi!", TodayWidgetProvider.tasksText(app, glance(3, null)))
        assertEquals("Chưa có báo thức", TodayWidgetProvider.alarmText(app, glance(0, null)))
        // 23:30 UTC on the 16th is 06:30 on the 17th in Saigon.
        assertEquals("Báo thức 06:30 hôm nay", TodayWidgetProvider.alarmText(app, glance(0, "2026-11-16T23:30:00Z")))
        assertEquals("Báo thức 07:00 ngày mai", TodayWidgetProvider.alarmText(app, glance(0, "2026-11-18T00:00:00Z")))
        assertEquals("Báo thức 07:00, Thứ Sáu", TodayWidgetProvider.alarmText(app, glance(0, "2026-11-20T00:00:00Z")))
    }

    @Test
    fun views_showOpenTheAppWithoutData_andCountsWithIt() = runBlocking {
        val container = app.ownedContainer.container
        // Locked or not yet set up: the widget only invites the user in.
        assertEquals("Mở AsaLife để bắt đầu", textOf(TodayWidgetProvider.views(app, null), R.id.widget_tasks))
        app.ownedContainer.profileRepository.initialize()
        app.ownedContainer.alarmRepository.upsert(AlarmDraft(label = "Bí mật", hour = 7, minute = 0, weekdays = 127))
        val glance = assertNotNull(loadTodayGlance(container))
        assertEquals(0, glance.tasksDone)
        assertEquals(3, glance.tasksTotal)
        assertNotNull(glance.nextAlarmAt)
        val views = TodayWidgetProvider.views(app, glance)
        assertEquals("Việc nhỏ: xong 0/3", textOf(views, R.id.widget_tasks))
        assertEquals("${glance.coins} xu", textOf(views, R.id.widget_coins))
        assertEquals(false, textOf(views, R.id.widget_alarm).contains("Bí mật"))
    }

    private fun textOf(views: android.widget.RemoteViews, id: Int): String {
        val root = views.apply(app, FrameLayout(app))
        return root.findViewById<TextView>(id).text.toString()
    }
}
