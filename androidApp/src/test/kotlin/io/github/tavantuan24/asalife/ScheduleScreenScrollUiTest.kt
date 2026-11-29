package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.schedule.ScheduleScreen
import io.github.tavantuan24.asalife.feature.schedule.ScheduleUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class ScheduleScreenScrollUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun openAt1420_pinsDayHeaderBelowTitle_andShowsTheCurrentHourRow() {
        composeRule.activity.setContent {
            AsaV2Theme {
                ScheduleScreen(
                    state = ScheduleUiState(
                        ready = true,
                        view = io.github.tavantuan24.asalife.feature.schedule.ScheduleView.Week,
                        rules = io.github.tavantuan24.asalife.fixtures.wp4PopulatedRules(),
                        nowMinute = 14 * 60 + 20,
                    ),
                    onBack = {}, onBeginAdd = { _, _, _ -> }, onBeginEdit = {}, onEdit = {}, onDismissEditor = {},
                    onSaveEditor = {}, onDelete = {}, onOpenAi = {}, onCloseAi = {}, onPhrase = {}, onInterpret = {},
                    onEditPreview = { _, _ -> }, onCancelPreview = {}, onConfirmPreview = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        composeRule.waitForIdle()
        val title = composeRule.onNodeWithTag("schedule_back").getUnclippedBoundsInRoot()
        val header = composeRule.onNodeWithTag("schedule_grid_header_MONDAY").getUnclippedBoundsInRoot()
        val grid = composeRule.onNodeWithTag("schedule_grid").getUnclippedBoundsInRoot()
        assertTrue(header.top >= title.bottom, "day header ${header.top} hides under the title ${title.bottom}")
        val list = composeRule.onNodeWithTag("schedule_list").getUnclippedBoundsInRoot()
        val fourteen = grid.top + 56.dp * 7
        assertTrue(fourteen >= header.bottom && fourteen + 56.dp <= list.bottom, "14h row at $fourteen, visible ${header.bottom}..${list.bottom}")
    }
}
