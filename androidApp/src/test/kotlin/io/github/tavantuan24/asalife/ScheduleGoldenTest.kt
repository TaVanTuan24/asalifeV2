package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen
import io.github.tavantuan24.asalife.feature.schedule.ScheduleUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import kotlinx.datetime.LocalDate
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class ScheduleGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun emptyAndPopulatedWeek_lightAndDark() {
        capture(empty(), "s9_schedule_empty")
        capture(sample(), "s9_schedule_week")
    }

    @Test
    @Config(
        sdk = [36],
        application = RenderHostApplication::class,
        qualifiers = "w411dp-h1400dp-xxhdpi",
        fontScale = 1.6f,
    )
    fun emptyAndPopulatedWeek_largeText() {
        show(empty(), dark = false)
        composeRule.onNodeWithTag("schedule_agenda").assertIsDisplayed()
        capture(empty(), "s9_schedule_empty_large")
        show(sample(), dark = false)
        composeRule.onNodeWithTag("schedule_agenda").assertIsDisplayed()
        capture(sample(), "s9_schedule_week_large")
    }

    private fun capture(state: ScheduleUiState, name: String) {
        show(state, dark = false)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/${name}_light.png")
        show(state, dark = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/${name}_dark.png")
    }

    private fun show(state: ScheduleUiState, dark: Boolean) {
        composeRule.activity.setContent {
            AsaTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ScheduleScreen(
                        state = state,
                        onShiftWeek = {},
                        onBeginAdd = {},
                        onBeginEdit = {},
                        onEdit = {},
                        onDismissEditor = {},
                        onSaveEditor = {},
                        onDelete = {},
                        onSkipDate = { _, _ -> },
                        onPhrase = {},
                        onInterpret = {},
                        onEditPreview = { _, _ -> },
                        onCancelPreview = {},
                        onConfirmPreview = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun empty() = ScheduleUiState(weekStart = LocalDate(2026, 1, 5), ready = true)

    private fun sample(): ScheduleUiState {
        val mask = ScheduleWeekday.maskOf(
            setOf(
                ScheduleWeekday.MONDAY,
                ScheduleWeekday.TUESDAY,
                ScheduleWeekday.WEDNESDAY,
                ScheduleWeekday.THURSDAY,
                ScheduleWeekday.FRIDAY,
            ),
        )
        return ScheduleUiState(
            weekStart = LocalDate(2026, 1, 5),
            ready = true,
            rules = listOf(
                ScheduleInterval("work-am", "Công việc", ScheduleCategory.WORK, mask, 8 * 60 + 30, 12 * 60 + 45),
                ScheduleInterval("lunch", "Ăn trưa", ScheduleCategory.MEAL, mask, 12 * 60 + 45, 14 * 60),
                ScheduleInterval("work-pm", "Công việc", ScheduleCategory.WORK, mask, 14 * 60, 18 * 60),
            ),
        )
    }
}
