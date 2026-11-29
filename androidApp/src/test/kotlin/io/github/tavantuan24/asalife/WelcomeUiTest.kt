package io.github.tavantuan24.asalife

import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.feature.onboarding.WelcomeUiState
import io.github.tavantuan24.asalife.fixtures.FreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.HeldStartupApplication
import io.github.tavantuan24.asalife.fixtures.ReducedMotionFreshInstallApplication
import io.github.tavantuan24.asalife.fixtures.RecordingWelcomeApplication
import io.github.tavantuan24.asalife.fixtures.StartupLoadGate
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.clickWhenReady
import io.github.tavantuan24.asalife.fixtures.Wp2Welcome
import io.github.tavantuan24.asalife.fixtures.Wp2Wide
import io.github.tavantuan24.asalife.fixtures.showWp2
import io.github.tavantuan24.asalife.fixtures.welcomeIdle
import java.net.URI
import java.util.concurrent.TimeUnit
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w411dp-h891dp-mdpi")
class WelcomeUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        StartupLoadGate.release()
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun firstWelcome_hasApprovedCopyAndNoFocusedInput() {
        waitForTag("welcome_continue")
        composeRule.onNodeWithText("Mình là Asa. Cùng làm ngày hôm nay nhẹ hơn nhé.").assertIsDisplayed()
        composeRule.onNodeWithText("Nhìn lịch và báo thức.").assertIsDisplayed()
        composeRule.onNodeWithText("Hoàn thành một việc nhỏ.").assertIsDisplayed()
        composeRule.onNodeWithText("Có một góc riêng cùng Asa.").assertIsDisplayed()
        composeRule.onNodeWithText("Vào cùng Asa").assertIsDisplayed()
        composeRule.onNodeWithText("Đặt tên trước").assertIsDisplayed()
        composeRule.onAllNodesWithTag("welcome_name").assertCountEquals(0)
        composeRule.onAllNodesWithTag("open_settings").assertCountEquals(0)
    }

    @Test
    fun enterWithoutName_reachesHomeWithOneGift() {
        waitForTag("welcome_continue")
        clickWhenReady("welcome_continue")
        waitForTag("open_settings")
        val stored = profile()
        assertEquals("Bạn", stored?.displayName)
        assertEquals(false, stored?.nameProvided)
        assertEquals(null, stored?.gender)
        assertEquals(null, stored?.ageYears)
        assertEquals(true, onboardingComplete())
        assertEquals(50L, balance())
        assertEquals(1, giftCount())
    }

    @Test
    fun continue_isPresentButNotClickableWhileWelcomeIsLoading() {
        val savedLocale = java.util.Locale.getDefault()
        try {
            composeRule.showWp2(Wp2Wide, dark = false, fontScale = 1f) {
                Wp2Welcome(WelcomeUiState(loading = true))
            }
            composeRule.onNodeWithTag("welcome_continue").assertIsDisplayed().assertIsNotEnabled()
            val loading = composeRule.onNodeWithTag("welcome_continue").fetchSemanticsNode().config
            assertTrue(loading.contains(SemanticsActions.OnClick))
            assertTrue(loading.contains(SemanticsProperties.Disabled))
            composeRule.showWp2(Wp2Wide, dark = false, fontScale = 1f) {
                Wp2Welcome(welcomeIdle())
            }
            val ready = composeRule.onNodeWithTag("welcome_continue").fetchSemanticsNode().config
            assertTrue(ready.contains(SemanticsActions.OnClick))
            assertFalse(ready.contains(SemanticsProperties.Disabled))
        } finally {
            java.util.Locale.setDefault(savedLocale)
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
            org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-mdpi")
        }
    }

    @Test
    fun explicitName_reachesHomeWithoutOtherAnswers() {
        waitForTag("welcome_expand_name")
        clickWhenReady("welcome_expand_name")
        waitForTag("welcome_name")
        composeRule.onNodeWithTag("welcome_name").performTextInput("Lan")
        clickWhenReady("welcome_continue")
        waitForTag("open_settings")
        assertEquals("Lan", profile()?.displayName)
        assertEquals(true, profile()?.nameProvided)
        assertEquals(null, profile()?.gender)
        assertEquals(null, profile()?.occupation)
        assertEquals(1, giftCount())
    }

    @Test
    fun explicitBan_isStoredAsProvided() {
        waitForTag("welcome_expand_name")
        clickWhenReady("welcome_expand_name")
        composeRule.onNodeWithTag("welcome_name").performTextInput("Bạn")
        clickWhenReady("welcome_continue")
        waitForTag("open_settings")
        assertEquals("Bạn", profile()?.displayName)
        assertEquals(true, profile()?.nameProvided)
    }

    @Test
    fun nameAction_revealsInputAndRequestsFocusOnlyAfterTap() {
        waitForTag("welcome_expand_name")
        composeRule.onAllNodesWithTag("welcome_name").assertCountEquals(0)
        clickWhenReady("welcome_expand_name")
        waitForTag("welcome_name")
        composeRule.onNodeWithTag("welcome_name").assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_name").assertIsFocused()
    }

    @Test
    fun imeDone_submitsVietnameseNameOnce() {
        waitForTag("welcome_expand_name")
        clickWhenReady("welcome_expand_name")
        waitForTag("welcome_name")
        composeRule.onNodeWithTag("welcome_name").performTextInput("Nguyễn")
        composeRule.onNodeWithTag("welcome_name").performImeAction()
        waitForTag("open_settings")
        assertEquals("Nguyễn", profile()?.displayName)
        assertEquals(true, profile()?.nameProvided)
        assertEquals(1, giftCount())
    }

    @Test
    fun backFromExpandedName_keepsDraftThenBackCanExit() {
        waitForTag("welcome_expand_name")
        clickWhenReady("welcome_expand_name")
        composeRule.onNodeWithTag("welcome_name").performTextInput("Lan")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        waitForTag("welcome_expand_name")
        assertFalse(composeRule.activity.isFinishing)
        clickWhenReady("welcome_expand_name")
        composeRule.onNodeWithTag("welcome_name").assertTextContains("Lan")
        clickWhenReady("welcome_collapse_name")
        waitForTag("welcome_expand_name")
        composeRule.activity.onBackPressedDispatcher.onBackPressed()
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
        if (!composeRule.activity.isFinishing) {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
            ShadowLooper.idleMainLooper()
            composeRule.waitForIdle()
        }
        assertTrue(composeRule.activity.isFinishing)
        assertEquals(false, onboardingComplete())
        assertEquals(false, profile()?.nameProvided)
    }

    @Test
    fun activityRecreation_restoresExpandedNameAndText() {
        waitForTag("welcome_expand_name")
        clickWhenReady("welcome_expand_name")
        composeRule.onNodeWithTag("welcome_name").performTextInput("Nguyễn")
        composeRule.activityRule.scenario.recreate()
        waitForTag("welcome_name")
        composeRule.onNodeWithTag("welcome_name").assertTextContains("Nguyễn")
    }

    @Test
    fun saveFailure_keepsTextAndOffersExplicitNoNameAction() {
        waitForTag("welcome_expand_name")
        sql(
            """
            CREATE TRIGGER wp2_abort_named BEFORE UPDATE OF onboardingComplete ON app_settings
            BEGIN
                SELECT RAISE(ABORT, 'wp2 test failure');
            END
            """.trimIndent(),
        )
        clickWhenReady("welcome_expand_name")
        composeRule.onNodeWithTag("welcome_name").performTextInput("Lan")
        clickWhenReady("welcome_continue")
        waitForTag("welcome_save_error")
        composeRule.onNodeWithTag("welcome_name").assertTextContains("Lan")
        composeRule.onNodeWithTag("welcome_without_name").performScrollTo().assertIsDisplayed()
        assertEquals(false, onboardingComplete())
        sql("DROP TRIGGER wp2_abort_named")
        clickWhenReady("welcome_without_name")
        waitForTag("open_settings")
        assertEquals("Bạn", profile()?.displayName)
        assertEquals(false, profile()?.nameProvided)
        assertEquals(1, giftCount())
    }

    @Test
    @Config(sdk = [36], application = HeldStartupApplication::class, qualifiers = "w411dp-h891dp-mdpi")
    fun busyState_blocksDuplicateSubmitAndEdits() {
        // An unparked save finishes inside the first click, so a second click
        // looks for a screen that has already left. Park Room and observe busy.
        waitForTag("startup_loading")
        StartupLoadGate.release()
        waitForTag("welcome_expand_name")
        clickWhenReady("welcome_expand_name")
        waitForTag("welcome_name")
        composeRule.onNodeWithTag("welcome_name").performTextInput("Lan")
        sql("CREATE TABLE wp2_completion_writes(n INTEGER NOT NULL)")
        sql("INSERT INTO wp2_completion_writes(n) VALUES (0)")
        sql(
            """
            CREATE TRIGGER wp2_count_completion AFTER UPDATE OF onboardingComplete ON app_settings
            BEGIN
                UPDATE wp2_completion_writes SET n = n + 1;
            END
            """.trimIndent(),
        )
        StartupLoadGate.hold()
        try {
            composeRule.onNodeWithTag("welcome_continue").performScrollTo().performClick()
            waitForState("Đang lưu…")
            composeRule.onNodeWithTag("welcome_continue").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled).not())
            composeRule.onNodeWithTag("welcome_continue").performClick()
            composeRule.onNodeWithTag("welcome_continue").performSemanticsAction(SemanticsActions.OnClick)
            composeRule.onNodeWithTag("welcome_name").assertIsNotEnabled()
            runCatching { composeRule.onNodeWithTag("welcome_name").performTextInput("X") }
            assertEquals("Lan", editableText("welcome_name"))
            composeRule.onNodeWithTag("welcome_without_name").assertIsNotEnabled()
            composeRule.onNodeWithTag("welcome_collapse_name").assertIsNotEnabled()
            composeRule.onAllNodesWithTag("open_settings").assertCountEquals(0)
        } finally {
            StartupLoadGate.release()
        }
        waitForTag("open_settings")
        assertEquals("Lan", profile()?.displayName)
        assertEquals(true, profile()?.nameProvided)
        assertEquals(1, giftCount())
        assertEquals(1L, completionWrites())
    }

    @Test
    @Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w360dp-h640dp-mdpi", fontScale = 2f)
    fun largeFont360_keepsBothActionsReachableAndUntruncated() {
        assertActionsReachable()
    }

    @Test
    @Config(sdk = [36], application = FreshInstallApplication::class, qualifiers = "w411dp-h891dp-mdpi", fontScale = 2f)
    fun largeFont411_keepsBothActionsReachableAndUntruncated() {
        assertActionsReachable()
    }

    @Test
    fun touchTargets_are48DpAndDoNotOverlap() {
        waitForTag("welcome_continue")
        val primary = bounds("welcome_continue")
        val name = bounds("welcome_expand_name")
        composeRule.onAllNodesWithTag("welcome_without_name").assertCountEquals(0)
        clickWhenReady("welcome_expand_name")
        val secondary = bounds("welcome_without_name")
        listOf(primary, secondary, name).forEach { rect ->
            assertTrue(rect.bottom - rect.top >= 48.dp)
            assertTrue(rect.right - rect.left >= 48.dp)
        }
        assertFalse(overlaps(name, primary))
        assertFalse(overlaps(bounds("welcome_continue"), secondary))
    }

    @Test
    fun headingsErrorAndExpandedState_haveAccessibleSemantics() {
        waitForTag("welcome_continue")
        composeRule.onNodeWithText("Mình là Asa. Cùng làm ngày hôm nay nhẹ hơn nhé.").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNode(hasState("Chưa mở phần đặt tên")).assertIsDisplayed()
        clickWhenReady("welcome_expand_name")
        composeRule.onNodeWithText("Bạn muốn Asa gọi là gì?").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNode(hasState("Đang mở phần đặt tên")).assertIsDisplayed()
        sql(
            """
            CREATE TRIGGER wp2_abort_named BEFORE UPDATE OF onboardingComplete ON app_settings
            BEGIN SELECT RAISE(ABORT, 'wp2 test failure'); END
            """.trimIndent(),
        )
        composeRule.onNodeWithTag("welcome_name").performTextInput("Lan")
        clickWhenReady("welcome_continue")
        waitForTag("welcome_save_error")
        composeRule.onNodeWithTag("welcome_save_error").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
    }

    @Test
    @Config(sdk = [36], application = ReducedMotionFreshInstallApplication::class, qualifiers = "w411dp-h891dp-mdpi", fontScale = 1.3f)
    fun reducedMotionAndSystemFont_keepWelcomeUsable() {
        waitForTag("welcome_continue")
        assertEquals(0f, Settings.Global.getFloat(composeRule.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE))
        clickWhenReady("welcome_continue")
        waitForTag("open_settings")
        assertEquals(1, giftCount())
    }

    @Test
    @Config(sdk = [36], application = RecordingWelcomeApplication::class, qualifiers = "w411dp-h891dp-mdpi")
    fun firstRun_requestsNoPermissionsAndMakesNoNetworkCalls() {
        val app = ApplicationProvider.getApplicationContext<RecordingWelcomeApplication>()
        try {
            waitForTag("welcome_continue")
            clickWhenReady("welcome_continue")
            waitForTag("open_settings")
            assertEquals(emptyList<String>(), app.calls.toList())
            assertEquals(emptyList<URI>(), app.network.toList())
            assertEquals(null, shadowOf(composeRule.activity).lastRequestedPermission)
            assertNoSpecialPermissionIntents()
        } finally {
            app.restoreNetwork()
        }
    }

    @Test
    fun inputAndError_atFontScales_stayInsideAndUntruncated() {
        try {
            listOf("w360dp-h640dp-mdpi", "w411dp-h891dp-mdpi").forEach { qualifiers ->
                listOf(1f, 1.3f, 1.6f, 2f).forEach { scale ->
                    org.robolectric.RuntimeEnvironment.setQualifiers(qualifiers)
                    org.robolectric.RuntimeEnvironment.setFontScale(scale)
                    composeRule.activityRule.scenario.recreate()
                    assertEquals(scale, composeRule.activity.resources.configuration.fontScale, 0.001f)
                    showExpandedNameError()
                    listOf("welcome_name", "welcome_name_error", "welcome_continue", "welcome_without_name", "welcome_collapse_name").forEach { tag ->
                        val rect = bounds(tag)
                        val root = composeRule.onNodeWithTag("welcome_root").getUnclippedBoundsInRoot()
                        assertTrue(rect.top >= root.top - 1.dp && rect.bottom <= root.bottom + 1.dp, tag + " " + scale)
                        assertTrue(rect.left >= root.left - 1.dp && rect.right <= root.right + 1.dp, tag + " " + scale)
                        if (tag != "welcome_name_error") {
                            assertTrue(rect.bottom - rect.top >= 48.dp, tag + " " + scale)
                            assertTrue(rect.right - rect.left >= 48.dp, tag + " " + scale)
                        }
                    }
                    assertFalse(overlaps(bounds("welcome_continue"), bounds("welcome_without_name")))
                    listOf(
                        "Tên tối đa 40 ký tự.",
                        "Vào cùng Asa",
                        "Vào không đặt tên",
                        "Để tên sau",
                        "Có thể đặt sau hoặc sửa trong Cài đặt.",
                    ).forEach { label -> assertNoOverflow(label) }
                }
            }
        } finally {
            org.robolectric.RuntimeEnvironment.setFontScale(1f)
            org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-mdpi")
        }
    }

    private fun assertActionsReachable() {
        waitForTag("welcome_continue")
        composeRule.onNodeWithTag("welcome_continue").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_expand_name").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("welcome_without_name").assertCountEquals(0)
        clickWhenReady("welcome_expand_name")
        composeRule.onNodeWithTag("welcome_without_name").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Vào cùng Asa").assertIsDisplayed()
        composeRule.onNodeWithText("Vào không đặt tên").assertIsDisplayed()
    }

    private fun bounds(tag: String) = composeRule.onNodeWithTag(tag).performScrollTo().getUnclippedBoundsInRoot()

    private fun showExpandedNameError() {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            val expanded = composeRule.onAllNodesWithTag("welcome_name").fetchSemanticsNodes().isNotEmpty()
            val collapsed = composeRule.onAllNodesWithTag("welcome_expand_name").fetchSemanticsNodes().isNotEmpty()
            if (expanded || collapsed) break
        }
        if (composeRule.onAllNodesWithTag("welcome_name").fetchSemanticsNodes().isEmpty()) {
            clickWhenReady("welcome_expand_name")
        }
        waitForTag("welcome_name")
        composeRule.onNodeWithTag("welcome_name").performTextReplacement("Nguyễn".repeat(7))
        clickWhenReady("welcome_continue")
        waitForTag("welcome_name_error")
    }

    private fun assertNoOverflow(label: String) {
        val nodes = composeRule.onAllNodesWithText(label, useUnmergedTree = true)
        val count = nodes.fetchSemanticsNodes().size
        assertTrue(count > 0, label)
        for (index in 0 until count) {
            val results = mutableListOf<TextLayoutResult>()
            nodes[index].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            val layout = results.single()
            assertFalse(label, layout.didOverflowHeight)
            val limit = layout.layoutInput.constraints.maxWidth.toFloat()
            for (line in 0 until layout.lineCount) {
                assertFalse(label, layout.isLineEllipsized(line))
                assertTrue(layout.getLineRight(line) <= limit + 1f, label + " line " + line)
            }
        }
    }

    private fun assertNoSpecialPermissionIntents() {
        val blocked = setOf(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            Settings.ACTION_APP_NOTIFICATION_SETTINGS,
            Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
        )
        val actions = startedIntents().mapNotNull { it.action }.filter { it in blocked }
        assertEquals(emptyList<String>(), actions)
    }

    private fun startedIntents(): List<Intent> {
        val intents = mutableListOf<Intent>()
        val activity = shadowOf(composeRule.activity)
        while (true) {
            val next = activity.nextStartedActivity ?: break
            intents += next
        }
        while (true) {
            val result = activity.nextStartedActivityForResult ?: break
            intents += result.intent
        }
        val application = shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>())
        while (true) {
            val next = application.nextStartedActivity ?: break
            intents += next
        }
        return intents
    }

    private fun overlaps(a: DpRect, b: DpRect): Boolean =
        a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom

    private fun hasState(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    private fun waitForState(value: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        val matcher = hasState(value)
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing state $value")
    }

    private fun editableText(tag: String): String =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun profile() = runBlocking {
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().ownedContainer.database.profileDao().findProfile()
    }

    private fun onboardingComplete(): Boolean = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.settingsDao().onboardingComplete(id) == true
    }

    private fun balance(): Long = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.walletDao().balance(id)
    }

    private fun giftCount(): Int = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.walletDao().history(id).count { it.type == "GIFT" }
    }

    private fun sql(statement: String) {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking {
            app.ownedContainer.database.useWriterConnection { it.execSQL(statement) }
        }
    }

    private fun completionWrites(): Long = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        app.ownedContainer.database.useWriterConnection { connection ->
            connection.usePrepared("SELECT n FROM wp2_completion_writes") { statement ->
                check(statement.step())
                statement.getLong(0)
            }
        }
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag $tag")
    }

    /**
     * Coordinate clicks on the scrollable welcome column can miss. The shared
     * helper waits until the control is enabled and invokes its click action.
     */
    private fun clickWhenReady(tag: String) = composeRule.clickWhenReady(tag)
}
