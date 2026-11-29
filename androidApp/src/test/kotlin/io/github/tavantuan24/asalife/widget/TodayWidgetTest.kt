package io.github.tavantuan24.asalife.widget

import android.content.Intent
import io.github.tavantuan24.asalife.domain.overlay.BubbleRoutes
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.domain.model.AlarmDraft
import io.github.tavantuan24.asalife.feature.home.TodayGlance
import io.github.tavantuan24.asalife.feature.home.loadTodayGlance
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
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
        assertEquals(View.GONE, root.findViewById<View>(R.id.widget_tasks_label).visibility)
        // Before onboarding there is no one to chat with yet: Asa opens the app instead.
        assertEquals(false, clicked(root, R.id.widget_asa_tile).hasExtra(WidgetIntents.EXTRA_OPEN_CHAT))
        assertEquals("Asa hôm nay\nMở AsaLife để bắt đầu", root.contentDescription?.toString())
    }

    @Test
    fun views_withData_readOutForTalkBack_andAsaOpensChat() {
        val root = rootOf(TodayWidgetProvider.views(app, glance(1, "2026-11-16T23:30:00Z")))
        assertEquals(View.VISIBLE, root.findViewById<View>(R.id.widget_tasks_label).visibility)
        assertEquals(
            "Asa hôm nay\n${textOf(root, R.id.widget_bubble)}\nViệc nhỏ: xong 1 trên 3",
            root.contentDescription?.toString(),
        )
        assertEquals(true, clicked(root, R.id.widget_asa_tile).getBooleanExtra(WidgetIntents.EXTRA_OPEN_CHAT, false))
        assertEquals("Báo thức 06:30 hôm nay", root.findViewById<View>(R.id.widget_alarm_row).contentDescription)
        assertEquals(BubbleRoutes.ALARMS, clicked(root, R.id.widget_alarm_row).getStringExtra(BubbleRoutes.EXTRA))
    }

    @Test
    fun views_allDone_celebratesOnTheGreenTile() {
        val root = rootOf(TodayWidgetProvider.views(app, glance(3, null)))
        assertEquals(View.VISIBLE, root.findViewById<View>(R.id.widget_progress_done).visibility)
        assertEquals(View.GONE, root.findViewById<View>(R.id.widget_progress).visibility)
        assertEquals(R.drawable.widget_asa_celebrate, resIdOf(root.findViewById<ImageView>(R.id.widget_asa).drawable))
        assertEquals(R.drawable.widget_tile_done, resIdOf(root.findViewById<View>(R.id.widget_asa_tile).background))
    }

    @Test
    fun views_nightAllDone_sleepsOnTheUsualTile_butKeepsTheDoneBar() {
        val root = rootOf(TodayWidgetProvider.views(app, TodayGlance(today, saigon, 23, 3, 3, null)))
        assertEquals(app.getString(R.string.widget_hello_night), textOf(root, R.id.widget_bubble))
        assertEquals(R.drawable.widget_asa_sleep, resIdOf(root.findViewById<ImageView>(R.id.widget_asa).drawable))
        assertEquals(R.drawable.widget_tile, resIdOf(root.findViewById<View>(R.id.widget_asa_tile).background))
        assertEquals(View.VISIBLE, root.findViewById<View>(R.id.widget_progress_done).visibility)
    }

    @Test
    fun picker_previewShowsASampleDay_notTheInvite() {
        val info = app.resources.getXml(R.xml.widget_today_info)
        while (info.name != "appwidget-provider") info.next()
        val preview = info.getAttributeResourceValue("http://schemas.android.com/apk/res/android", "previewLayout", 0)
        assertEquals(R.layout.widget_today_preview, preview)
        val root = LayoutInflater.from(app).inflate(preview, FrameLayout(app), false)
        assertTrue(textOf(root, R.id.widget_tasks_count).isNotEmpty())
        assertTrue(textOf(root, R.id.widget_alarm).isNotEmpty())
        assertEquals(View.VISIBLE, root.findViewById<View>(R.id.widget_progress).visibility)
        assertEquals(false, textOf(root, R.id.widget_bubble) == app.getString(R.string.widget_open_app))
    }

    @Test
    fun poseDrawable_mapsEveryPose() {
        val ids = AsaPose.entries.map { TodayWidgetProvider.poseDrawable(it) }
        assertEquals(4, ids.toSet().size)
        assertEquals(false, ids.contains(0))
    }

    private fun rootOf(views: android.widget.RemoteViews): View = views.apply(app, FrameLayout(app))

    private fun textOf(root: View, id: Int): String = root.findViewById<TextView>(id).text.toString()

    private fun resIdOf(drawable: Drawable): Int = shadowOf(drawable).createdFromResId

    /** Taps the view and returns the activity intent its PendingIntent started. */
    private fun clicked(root: View, id: Int): Intent {
        root.findViewById<View>(id).performClick()
        return assertNotNull(shadowOf(app).nextStartedActivity)
    }
}
