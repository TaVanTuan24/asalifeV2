package io.github.tavantuan24.asalife

import android.content.ComponentName
import android.content.pm.PackageManager
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.feature.home.ChatSheet
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ChatSheetImeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    @Suppress("DEPRECATION")
    fun mainActivity_adjustsResize_forImeInsets() {
        val context = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val info = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), PackageManager.GET_META_DATA)
        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            info.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST,
        )
        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            composeRule.activity.window.attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST,
        )
    }

    @Test
    fun chatDialog_doesNotResize_andComposerStaysOnTheSheetBottom() {
        composeRule.activity.setContent {
            AsaTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ChatSheet(
                        state = ChatPanelState(),
                        onDismiss = {},
                        onDraftChange = {},
                        onSend = {},
                        onRetry = {},
                        onAcceptPrivacy = {},
                        onDismissPrivacy = {},
                        onSpeak = {},
                        onStopSpeech = {},
                    )
                }
            }
        }
        composeRule.onNodeWithTag("chat_input").assertExists()
        val dialog = checkNotNull(ShadowDialog.getLatestDialog()) { "chat sheet dialog was not shown" }
        val mode = dialog.window!!.attributes.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
        assertEquals(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING, mode)

        val sheet = composeRule.onNodeWithTag("chat_sheet").fetchSemanticsNode().boundsInRoot
        val input = composeRule.onNodeWithTag("chat_input").fetchSemanticsNode().boundsInRoot
        val gapBelowComposer = sheet.bottom - input.bottom
        val maxGap = with(composeRule.density) { 48.dp.toPx() }
        assertTrue(
            "composer floated ${gapBelowComposer}px above the sheet",
            gapBelowComposer in 0f..maxGap,
        )
    }
}
