package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.feature.schedule.GridBlock
import io.github.tavantuan24.asalife.feature.schedule.GridBlockStyle
import io.github.tavantuan24.asalife.feature.schedule.ScheduleWeekGrid
import io.github.tavantuan24.asalife.feature.schedule.ScheduleWeekHeader
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class ScheduleWeekGridUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val study = block("s1_MONDAY", "s1", null, ScheduleWeekday.MONDAY, 8 * 60, 11 * 60 + 30, "Học")

    @Test
    fun grid_showsFiveDayHeaders_andNoWeekend() {
        show(listOf(study))
        listOf("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY").forEach {
            composeRule.onNodeWithTag("schedule_grid_header_$it").assertExists()
        }
        composeRule.onNodeWithTag("schedule_grid_header_SATURDAY").assertDoesNotExist()
    }

    @Test
    fun block_hasSpokenDescription_andOpensOnTap() {
        var tapped: GridBlock? = null
        show(listOf(study), onBlock = { tapped = it })
        val node = composeRule.onNodeWithTag("schedule_event_s1_MONDAY")
        assertEquals(
            listOf("Thứ Hai, 08:00 đến 11:30, Học"),
            node.fetchSemanticsNode().config[SemanticsProperties.ContentDescription],
        )
        node.performClick()
        assertEquals(study, tapped)
    }

    @Test
    fun draftBlock_descriptionSaysDraft() {
        val draft = block("draft0_TUESDAY", "", 0, ScheduleWeekday.TUESDAY, 14 * 60, 15 * 60, "Gym", GridBlockStyle.Draft)
        show(listOf(draft))
        val description = composeRule.onNodeWithTag("schedule_draft_0_TUESDAY")
            .fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()
        assertTrue(description.endsWith(", bản nháp"), description)
    }

    @Test
    fun tapEmptyArea_reportsDayAndHour() {
        var slot: Triple<ScheduleWeekday, Int, Int>? = null
        show(emptyList(), onEmpty = { day, start, end -> slot = Triple(day, start, end) })
        composeRule.onNodeWithTag("schedule_grid_day_WEDNESDAY").performTouchInput {
            click(Offset(width / 2f, (2.5f * 56.dp.toPx())))
        }
        assertEquals(Triple(ScheduleWeekday.WEDNESDAY, 540, 600), slot)
    }

    @Test
    fun shortBlock_touchTargetIsAtLeast48dp() {
        show(listOf(block("q_MONDAY", "q", null, ScheduleWeekday.MONDAY, 9 * 60, 9 * 60 + 15, "Uống nước")))
        composeRule.onNodeWithTag("schedule_event_q_MONDAY").assertHeightIsAtLeast(48.dp)
    }

    private fun show(
        blocks: List<GridBlock>,
        onBlock: (GridBlock) -> Unit = {},
        onEmpty: ((ScheduleWeekday, Int, Int) -> Unit)? = { _, _, _ -> },
    ) {
        composeRule.activity.setContent {
            AsaV2Theme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ScheduleWeekHeader(today = ScheduleWeekday.MONDAY)
                    ScheduleWeekGrid(blocks, today = ScheduleWeekday.MONDAY, onBlock = onBlock, onEmpty = onEmpty)
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun block(
        key: String,
        id: String,
        draft: Int?,
        day: ScheduleWeekday,
        start: Int,
        end: Int,
        title: String,
        style: GridBlockStyle = GridBlockStyle.Saved,
    ) = GridBlock(key, id, draft, day, start, end, title, ScheduleCategory.STUDY, style)
}
