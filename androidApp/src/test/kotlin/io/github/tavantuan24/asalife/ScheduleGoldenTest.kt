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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.schedule.ScheduleView
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen
import io.github.tavantuan24.asalife.feature.schedule.ScheduleUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import java.util.Locale
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w393dp-h851dp-xxhdpi")
class ScheduleGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun emptyDayAndPopulatedWeek_lightAndDark() {
        capture(empty(), "s9_schedule_empty")
        capture(sample().copy(view = ScheduleView.Week), "s9_schedule_week")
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
        composeRule.onNodeWithTag("schedule_add").assertIsDisplayed()
        capture(empty(), "s9_schedule_empty_large")
        show(sample().copy(view = ScheduleView.Week), dark = false)
        composeRule.onNodeWithTag("schedule_grid").assertExists()
        capture(sample().copy(view = ScheduleView.Week), "s9_schedule_week_large")
    }

    private fun capture(state: ScheduleUiState, name: String) {
        show(state, dark = false)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/${name}_light.png")
        show(state, dark = true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/${name}_dark.png")
    }

    private fun show(state: ScheduleUiState, dark: Boolean) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ScheduleScreen(
                        state = state,
                        onBack = {},
                        onBeginAdd = { _, _, _ -> },
                        onBeginEdit = {},
                        onEdit = {},
                        onDismissEditor = {},
                        onSaveEditor = {},
                        onDelete = {},
                        onOpenAi = {},
                        onCloseAi = {},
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

    @Test
    fun nowCard_currentAndNext_lightAndDark() {
        // Monday (the default selected day) 09:35 is inside the morning block, 07:10 is before it, 19:00 is after the last.
        show(sample().copy(nowMinute = 9 * 60 + 35), dark = false)
        composeRule.onNodeWithTag("schedule_now").assertIsDisplayed()
        capture(sample().copy(nowMinute = 9 * 60 + 35), "s9_schedule_now_current")
        capture(sample().copy(nowMinute = 7 * 60 + 10), "s9_schedule_now_next")
        show(sample().copy(nowMinute = 19 * 60), dark = false)
        org.junit.Assert.assertTrue(composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("schedule_now")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun aiSheet_lightAndDark() {
        capture(
            empty().copy(
                sheetOpen = true,
                interpretationAvailable = true,
                phrase = "Học từ thứ Hai đến thứ Sáu, 08:30–11:30.",
            ),
            "s9_schedule_ai",
        )
    }

    @Test
    @Config(sdk = [36], application = RenderHostApplication::class,
        qualifiers = "w393dp-h320dp-xxhdpi", fontScale = 1.6f)
    fun aiSheet_smallViewport_keepsActionsVisible_andInputScrollable() {
        show(
            empty().copy(
                sheetOpen = true,
                interpretationAvailable = true,
                phrase = "làm việc từ 8h sáng đến 5h chiều từ thứ 2 đến thứ 6 ".repeat(8),
                message = "offline",
            ),
            dark = false,
        )
        composeRule.onNodeWithTag("schedule_interpret").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_ai_cancel").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_phrase").performScrollTo().assertIsDisplayed()
    }

    private fun empty() = ScheduleUiState(ready = true)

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
            ready = true,
            view = ScheduleView.Week,
            rules = listOf(
                ScheduleInterval("work-am", "Công việc", ScheduleCategory.WORK, mask, 8 * 60 + 30, 12 * 60 + 45),
                ScheduleInterval("lunch", "Ăn trưa", ScheduleCategory.MEAL, mask, 12 * 60 + 45, 14 * 60),
                ScheduleInterval("work-pm", "Công việc", ScheduleCategory.WORK, mask, 14 * 60, 18 * 60),
            ),
        )
    }
}
