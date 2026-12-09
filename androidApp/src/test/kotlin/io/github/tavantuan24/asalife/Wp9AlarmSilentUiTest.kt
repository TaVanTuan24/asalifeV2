package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.feature.alarm.AlarmEditScreen
import io.github.tavantuan24.asalife.feature.alarm.AlarmsScreen
import io.github.tavantuan24.asalife.feature.alarm.AlarmsUiState
import io.github.tavantuan24.asalife.feature.alarm.ExactAlarmConsentScreen
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.fixtures.resetWp5Environment
import io.github.tavantuan24.asalife.fixtures.wp4AlarmsLimited
import io.github.tavantuan24.asalife.fixtures.wp4AlarmsReady
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot
import io.github.tavantuan24.asalife.fixtures.wp9AlarmsSilent
import java.util.Locale
import kotlin.test.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val SILENT = "Báo thức sẽ không kêu: thông báo đang tắt. Bật thông báo để báo thức kêu và hiện ra."
private const val LIMITED = "Báo thức hiện có thể trễ."

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp9AlarmSilentUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @After
    fun reset() = resetWp5Environment()

    private fun show(content: @Composable () -> Unit) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = false) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
        composeRule.waitForIdle()
    }

    private fun list(state: AlarmsUiState, onNotifications: () -> Unit = {}) = show {
        AlarmsScreen(state, {}, { _, _ -> }, {}, {}, onNotifications, {}, {}, modifier = Modifier.fillMaxSize())
    }

    @Test
    fun bothDenied_saysItWillNotRing_andOffersNotificationsUpFront() {
        var asked = 0
        list(wp9AlarmsSilent()) { asked++ }
        assertEquals(1, composeRule.onAllNodesWithText(SILENT).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText(LIMITED).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("alarm_silent_fix").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, asked)
    }

    @Test
    fun onlyNotificationsDenied_isSilent_onTheListAndInTheEditor() {
        // With exact on but notifications off, Android mutes the ring service (API 37 AudioHardening).
        val state = wp4AlarmsReady().copy(
            permissions = AlarmPermissionSnapshot(exactGranted = true, fullScreenIntentAllowed = true, batteryUnrestricted = true),
        )
        var asked = 0
        list(state) { asked++ }
        composeRule.onNodeWithTag("alarm_silent_fix").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, asked)
        show { AlarmEditScreen(state, {}, {}, {}, {}, {}, Modifier.fillMaxSize(), onOpenNotificationSettings = { asked++ }) }
        composeRule.onNodeWithTag("alarm_silent_fix").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(2, asked)
    }

    @Test
    fun onlyExactDenied_staysLimited_withoutTheFixButton() {
        list(wp4AlarmsLimited())
        // A late alarm is shown by the bell in the planner header, not on the list.
        assertEquals(0, composeRule.onAllNodesWithText(LIMITED).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("alarm_silent_fix").fetchSemanticsNodes().size)
    }

    @Test
    fun exactConsent_warnsThatInexactIsSilent_onlyWhileNotificationsAreOff() {
        show { ExactAlarmConsentScreen({}, {}, {}, Modifier.fillMaxSize(), notificationsEnabled = false) }
        composeRule.onNodeWithTag("consent_silent_warning").performScrollTo().assertIsDisplayed()
        show { ExactAlarmConsentScreen({}, {}, {}, Modifier.fillMaxSize(), notificationsEnabled = true) }
        assertEquals(0, composeRule.onAllNodesWithTag("consent_silent_warning").fetchSemanticsNodes().size)
    }
}
