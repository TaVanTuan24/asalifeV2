package io.github.tavantuan24.asalife.widget

import android.view.View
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
        TodayGlance(today, saigon, 9, done, 3, at?.let { Instant.parse(it) })

    @Test
    fun text_saysTasksAndWhenTheNextAlarmRings_withoutItsLabel() {
        assertEquals("1/3", TodayWidgetProvider.tasksText(app, glance(1, null)))
        assertEquals("3/3", TodayWidgetProvider.tasksText(app, glance(3, null)))
        assertEquals("Chưa có báo thức", TodayWidgetProvider.alarmText(app, glance(0, null)))
        // 23:30 UTC on the 16th is 06:30 on the 17th in Saigon.
        assertEquals("Báo thức 06:30 hôm nay", TodayWidgetProvider.alarmText(app, glance(0, "2026-11-16T23:30:00Z")))
        assertEquals("Báo thức 07:00 ngày mai", TodayWidgetProvider.alarmText(app, glance(0, "2026-11-18T00:00:00Z")))
        assertEquals("Báo thức 07:00, Thứ Sáu", TodayWidgetProvider.alarmText(app, glance(0, "2026-11-20T00:00:00Z")))
    }

    @Test
    fun views_showOpenTheAppWithoutData_andCountsWithIt() = runBlocking {
        val container = app.ownedContainer.container
        app.ownedContainer.profileRepository.initialize()
        app.ownedContainer.alarmRepository.upsert(AlarmDraft(label = "Bí mật", hour = 7, minute = 0, weekdays = 127))
        val glance = assertNotNull(loadTodayGlance(container))
        assertEquals(0, glance.tasksDone)
        assertEquals(4, glance.tasksTotal)
        assertNotNull(glance.nextAlarmAt)
        val root = rootOf(TodayWidgetProvider.views(app, glance))
        assertEquals("0/4", textOf(root, R.id.widget_tasks_count))
        assertEquals(greetingText(app, glance), textOf(root, R.id.widget_bubble))
        assertEquals(View.GONE, root.findViewById<View>(R.id.widget_progress_done).visibility)
        assertEquals(false, textOf(root, R.id.widget_alarm).contains("Bí mật"))
    }

    @Test
    fun views_withoutData_showIdleAndInvite() {
        // Locked or not yet set up: the widget only invites the user in.
        val root = rootOf(TodayWidgetProvider.views(app, null))
        assertEquals("Mở AsaLife để bắt đầu", textOf(root, R.id.widget_bubble))
        assertEquals("", textOf(root, R.id.widget_alarm))
        assertEquals("", textOf(root, R.id.widget_tasks_count))
        assertEquals(View.GONE, root.findViewById<View>(R.id.widget_progress).visibility)
        assertEquals(View.GONE, root.findViewById<View>(R.id.widget_progress_done).visibility)
    }

    @Test
    fun views_allDone_showDoneBar() {
        val root = rootOf(TodayWidgetProvider.views(app, glance(3, null)))
        assertEquals(View.VISIBLE, root.findViewById<View>(R.id.widget_progress_done).visibility)
        assertEquals(View.GONE, root.findViewById<View>(R.id.widget_progress).visibility)
    }

    @Test
    fun poseDrawable_mapsEveryPose() {
        val ids = AsaPose.entries.map { TodayWidgetProvider.poseDrawable(it) }
        assertEquals(4, ids.toSet().size)
        assertEquals(false, ids.contains(0))
    }

    private fun rootOf(views: android.widget.RemoteViews): View = views.apply(app, FrameLayout(app))

    private fun textOf(root: View, id: Int): String = root.findViewById<TextView>(id).text.toString()
}
