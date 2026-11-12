package io.github.tavantuan24.asalife

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.feature.alarm.AlarmRingingScreen
import io.github.tavantuan24.asalife.feature.alarm.AlarmsScreen
import io.github.tavantuan24.asalife.feature.alarm.AlarmsUiState
import io.github.tavantuan24.asalife.feature.alarm.AlarmRowUi
import io.github.tavantuan24.asalife.feature.alarm.ExactAlarmConsentScreen
import io.github.tavantuan24.asalife.feature.alarm.RingingUiState
import io.github.tavantuan24.asalife.fixtures.RenderHostApplication
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot
import java.util.Locale
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val INEXACT_COPY = "Báo thức hiện có thể trễ."

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class AlarmGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @Test
    fun alarmList_lightAndDark_matchGoldens() {
        showList(false)
        composeRule.onNodeWithText(INEXACT_COPY).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_alarm_list_light.png")
        showList(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_alarm_list_dark.png")
    }

    @Test
    fun exactConsent_lightAndDark_matchGoldens() {
        showConsent(false)
        composeRule.onNodeWithTag("consent_allow").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_decline").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_exact_consent_light.png")
        showConsent(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_exact_consent_dark.png")
    }

    @Test
    fun ringing_lightAndDark_matchGoldens() {
        showRinging(false)
        composeRule.onNodeWithTag("dismiss_alarm").assertIsDisplayed()
        composeRule.onNodeWithTag("snooze_alarm").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_ringing_light.png")
        showRinging(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_ringing_dark.png")
    }

    @Test
    fun alarmList_empty_lightAndDark_matchGoldens() {
        showList(dark = false, rows = emptyList())
        composeRule.onNodeWithText("Chưa có báo thức. Đặt một giờ để bắt đầu ngày cùng Asa.").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_alarm_list_empty_light.png")
        showList(dark = true, rows = emptyList())
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_alarm_list_empty_dark.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1400dp-xxhdpi", fontScale = 2.0f)
    fun alarmList_largeFont_lightAndDark_matchGoldens() {
        showList(false)
        composeRule.onNodeWithText(INEXACT_COPY).assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_alarm_list_large_light.png")
        showList(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_alarm_list_large_dark.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1400dp-xxhdpi", fontScale = 2.0f)
    fun exactConsent_largeFont_lightAndDark_matchGoldens() {
        showConsent(false)
        composeRule.onNodeWithTag("consent_allow").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_exact_consent_large_light.png")
        showConsent(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_exact_consent_large_dark.png")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h1400dp-xxhdpi", fontScale = 2.0f)
    fun ringing_largeFont_lightAndDark_matchGoldens() {
        showRinging(false)
        composeRule.onNodeWithTag("snooze_alarm").assertIsDisplayed()
        composeRule.onNodeWithTag("ringing_clock").assertIsDisplayed()
        composeRule.onNodeWithTag("dismiss_alarm").assertIsDisplayed()
        composeRule.onNodeWithTag("snooze_alarm").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_ringing_large_light.png")
        showRinging(true)
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_ringing_large_dark.png")
    }

    private fun showList(
        dark: Boolean,
        rows: List<AlarmRowUi> = listOf(
            AlarmRowUi("a", "Dậy đi học", "07:00", "T2, T3, T4, T5, T6", true, "Thứ Hai 07:00, 15/6"),
        ),
    ) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AlarmsScreen(
                        state = AlarmsUiState(
                            loading = false,
                            alarms = rows,
                            permissions = AlarmPermissionSnapshot(exactGranted = false, notificationsEnabled = true),
                        ),
                        onBack = {},
                        onAdd = {},
                        onToggle = { _, _ -> },
                        onEdit = {},
                        onOpenExactConsent = {},
                        onOpenNotificationSettings = {},
                        onOpenFullScreenConsent = {},
                        onOpenBatterySettings = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showConsent(dark: Boolean) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ExactAlarmConsentScreen(onAllow = {}, onDecline = {}, onBack = {})
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun showRinging(dark: Boolean) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AlarmRingingScreen(
                        state = RingingUiState("session", "07:00", "Dậy đi học", 1, true, false),
                        onDismiss = {},
                        onSnooze = {},
                        onClose = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = RenderHostApplication::class, qualifiers = "w1080dp-h880dp-mdpi")
class CharacterScaleGoldenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun character_1080x880_usesFractionalScale() {
        composeRule.activity.setContent {
            AsaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) {
                        AsaCharacter(
                            expression = AsaExpression.IDLE,
                            modifier = Modifier.fillMaxSize(),
                            contentDescription = "Asa",
                            motionAllowed = false,
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Asa").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/screenshots/s3_character_1080x880.png")
    }
}
