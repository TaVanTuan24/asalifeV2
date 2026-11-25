package io.github.tavantuan24.asalife.widget

import io.github.tavantuan24.asalife.feature.home.TodayGlance
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class WidgetMoodTest {
    private val app get() = RuntimeEnvironment.getApplication()

    private fun glance(done: Int, total: Int, hour: Int) = TodayGlance(
        today = LocalDate.parse("2026-11-25"),
        zone = TimeZone.of("Asia/Saigon"),
        localHour = hour,
        tasksDone = done,
        tasksTotal = total,
        nextAlarmAt = null,
    )

    @Test
    fun dayPart_boundaries() {
        assertEquals(DayPart.NIGHT, dayPart(4))
        assertEquals(DayPart.MORNING, dayPart(5))
        assertEquals(DayPart.MORNING, dayPart(10))
        assertEquals(DayPart.AFTERNOON, dayPart(11))
        assertEquals(DayPart.AFTERNOON, dayPart(17))
        assertEquals(DayPart.EVENING, dayPart(18))
        assertEquals(DayPart.EVENING, dayPart(21))
        assertEquals(DayPart.NIGHT, dayPart(22))
        assertEquals(DayPart.NIGHT, dayPart(0))
    }

    @Test
    fun pose_followsProgressAndTime() {
        assertEquals(AsaPose.IDLE, widgetPose(null))
        assertEquals(AsaPose.WAVE, widgetPose(glance(2, 4, 9)))
        assertEquals(AsaPose.CELEBRATE, widgetPose(glance(4, 4, 9)))
        assertEquals(AsaPose.WAVE, widgetPose(glance(0, 0, 9)))
        assertEquals(AsaPose.SLEEP, widgetPose(glance(2, 4, 23)))
    }

    @Test
    fun pose_nightBeatsCelebrate() {
        assertEquals(AsaPose.SLEEP, widgetPose(glance(4, 4, 23)))
    }

    @Test
    fun greeting_matchesCopy() {
        assertEquals("Chào buổi sáng! Còn 2 việc nhỏ nữa thôi nè.", greetingText(app, glance(2, 4, 9)))
        assertEquals("Chiều vui nha! Xong cả 4 việc rồi, giỏi lắm!", greetingText(app, glance(4, 4, 14)))
        assertEquals("Khuya rồi, ngủ ngon nha.", greetingText(app, glance(1, 4, 23)))
    }

    @Test
    fun greeting_noTasks_isGreetingOnly() {
        assertEquals("Tối rồi nè!", greetingText(app, glance(0, 0, 19)))
    }
}
