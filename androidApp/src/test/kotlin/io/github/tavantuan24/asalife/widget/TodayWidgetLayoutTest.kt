package io.github.tavantuan24.asalife.widget

import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.feature.home.TodayGlance
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real text measurement, so it runs on the render host: a second sandbox cannot reopen SQLite. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class)
class TodayWidgetLayoutTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test
    fun atMinimumSize_longBubbleGivesWayToTasksAndAlarm() {
        val glance = TodayGlance(LocalDate.parse("2026-11-17"), TimeZone.of("Asia/Saigon"), 9, 1, 3, Instant.parse("2026-11-16T23:30:00Z"))
        val root = TodayWidgetProvider.views(app, glance).apply(app, FrameLayout(app))
        val bubble = root.findViewById<TextView>(R.id.widget_bubble)
        bubble.text = "Chào buổi sáng! Hôm nay trời đẹp lắm, mình cùng làm cho xong mấy việc nhỏ còn lại nha, cố lên nào!"
        val px = { dp: Int -> (dp * app.resources.displayMetrics.density).toInt() }
        val (w, h) = px(250) to px(110) // widget_today_info minWidth x minHeight
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)

        val floor = topIn(root, bubble) + bubble.height
        val limit = h - root.paddingBottom
        for (id in listOf(R.id.widget_tasks_label, R.id.widget_tasks_count, R.id.widget_progress, R.id.widget_alarm)) {
            val view = root.findViewById<View>(id)
            val top = topIn(root, view)
            val name = app.resources.getResourceEntryName(id)
            assertTrue(top >= floor, "$name starts at $top, under the bubble ending at $floor")
            assertTrue(top + view.height <= limit, "$name ends at ${top + view.height} > $limit")
        }
        // The bubble gives way, but still shows one full line.
        assertTrue(bubble.height >= bubble.lineHeight + bubble.paddingTop + bubble.paddingBottom, "bubble is ${bubble.height}px")
    }

    private fun topIn(root: View, view: View): Int {
        var y = 0
        var v = view
        while (v !== root) {
            y += v.top
            v = v.parent as View
        }
        return y
    }
}
