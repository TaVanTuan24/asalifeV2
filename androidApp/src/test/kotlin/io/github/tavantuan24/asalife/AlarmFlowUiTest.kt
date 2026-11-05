package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.Locale
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1400dp-xxhdpi")
class AlarmFlowUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun locale() {
        Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    }

    @After
    fun tearDown() {
        runCatching { composeRule.activityRule.scenario.close() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    @Test
    fun createAndDelete_updatesTheList() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("open_alarms").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("open_alarms").performClick()
        composeRule.onNodeWithText("Chưa có báo thức. Hãy thêm giờ bạn muốn Asa gọi.").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Đã đặt chính xác").fetchSemanticsNodes().size)
        composeRule.onNodeWithText("Báo thức gần đúng có thể trễ, và có thể chỉ hiện thông báo.").assertIsDisplayed()
        composeRule.onNodeWithTag("add_alarm").performClick()
        composeRule.onNodeWithTag("save_alarm").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Xóa").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Xóa").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Chưa có báo thức. Hãy thêm giờ bạn muốn Asa gọi.").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun exactConsent_allowsDeclineAndBack_andNeverClaimsAnExactSchedule() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("open_alarms").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("open_alarms").performClick()
        composeRule.onNodeWithTag("open_exact_consent").performClick()
        composeRule.onNodeWithTag("consent_allow").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_decline").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_back").assertIsDisplayed()
        composeRule.onNodeWithTag("consent_back").performClick()
        composeRule.onNodeWithText("Báo thức gần đúng có thể trễ, và có thể chỉ hiện thông báo.").assertIsDisplayed()
        composeRule.onNodeWithTag("open_exact_consent").performClick()
        composeRule.onNodeWithTag("consent_decline").performClick()
        assertEquals(0, composeRule.onAllNodesWithText("Đã đặt chính xác").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("open_exact_consent").performClick()
        composeRule.onNodeWithTag("consent_allow").performClick()
        composeRule.onNodeWithText("Báo thức gần đúng có thể trễ, và có thể chỉ hiện thông báo.").assertIsDisplayed()
    }
}
