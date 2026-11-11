package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tavantuan24.asalife.app.AppTab
import io.github.tavantuan24.asalife.app.AsaBottomBar
import io.github.tavantuan24.asalife.app.AsaCornerHost
import io.github.tavantuan24.asalife.app.CornerSection
import io.github.tavantuan24.asalife.app.PlannerHost
import io.github.tavantuan24.asalife.app.PlannerSection
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.domain.model.DailyQuest
import io.github.tavantuan24.asalife.domain.model.QuestAttempt
import io.github.tavantuan24.asalife.domain.model.QuestDefinition
import io.github.tavantuan24.asalife.domain.model.QuestStatus
import io.github.tavantuan24.asalife.domain.model.UserProfile
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import io.github.tavantuan24.asalife.feature.home.HomeScreen
import io.github.tavantuan24.asalife.feature.home.HomeSummaryState
import io.github.tavantuan24.asalife.feature.home.HomeUiState
import io.github.tavantuan24.asalife.feature.home.HomeUtilityState
import io.github.tavantuan24.asalife.feature.quest.QuestsUiState
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import android.provider.Settings
import androidx.activity.compose.setContent
import io.github.tavantuan24.asalife.art.AsaMotionFrame
import io.github.tavantuan24.asalife.feature.home.AsaMotionGateKey
import io.github.tavantuan24.asalife.feature.home.encodedSample
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.fixtures.RecordingHomeApplication
import java.net.URI
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp3TodayUiTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @After fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        if (app is RecordingHomeApplication) app.restoreNetwork()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test fun sharedTaskCommand_blocksRapidHomeAndListClaims() {
        waitForHome()
        waitForTag("complete_wake")
        val release = holdWriter()
        try {
            composeRule.onNodeWithTag("complete_wake").performScrollTo().performClick()
            idle()
            composeRule.onNodeWithTag("tab_quests").performClick()
            idle()
            composeRule.onNodeWithTag("complete_start_day").performScrollTo().performClick()
            idle()
            assertEquals(0, rewardCount())
            assertEquals(
                1,
                composeRule.onAllNodes(
                    SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Đang lưu…"),
                    useUnmergedTree = true,
                ).fetchSemanticsNodes().size,
            )
        } finally {
            release.countDown()
        }
        waitForTag("quest_done_wake")
        composeRule.onNodeWithTag("quest_done_wake").assertIsDisplayed()
        composeRule.onAllNodesWithTag("quest_done_start_day").assertCountEquals(0)
        assertEquals(1, rewardCount())
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForTag("home_task_result")
        composeRule.onNodeWithText("Xong rồi", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_task_result").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, androidx.compose.ui.semantics.LiveRegionMode.Polite),
        )
    }

    @Test fun utilityFailure_keepsOtherCardsAndCharacterUsable() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking {
            app.ownedContainer.database.useWriterConnection {
                it.execSQL("PRAGMA foreign_keys = OFF")
                it.execSQL("ALTER TABLE alarms RENAME COLUMN hour TO hour_wp3_hidden")
            }
        }
        composeRule.activityRule.scenario.recreate()
        waitForHome()
        composeRule.onNodeWithText("Chưa đọc được báo thức trên máy.", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("retry_alarms").assertIsDisplayed()
        composeRule.onNodeWithTag("home_schedule_summary").performScrollTo().assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("Chưa đọc được lịch trên máy.").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("asa_character").assertIsDisplayed()
        composeRule.onNodeWithTag("asa_character").performClick()
        composeRule.onNodeWithText("Mình ở đây", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("home_chat").performScrollTo().performClick()
        composeRule.onNodeWithTag("chat_input").assertIsDisplayed()
    }

    @Test fun loadingAndAllDone_doNotInventRewardsOrTimes() {
        assertEquals(0, rewardCount())
        val release = holdWriter()
        try {
            composeRule.activityRule.scenario.recreate()
            waitForText("Đang tải dữ liệu")
            composeRule.onNodeWithTag("tab_home").assertIsDisplayed()
            composeRule.onNodeWithTag("tab_quests").assertIsDisplayed()
            composeRule.onAllNodesWithTag("complete_wake").assertCountEquals(0)
            composeRule.onAllNodesWithTag("open_corner").assertCountEquals(0)
            assertTrue(composeRule.onAllNodesWithText("Đã đặt chính xác", substring = true).fetchSemanticsNodes().isEmpty())
            assertTrue(composeRule.onAllNodesWithText("Xong rồi", substring = true).fetchSemanticsNodes().isEmpty())
        } finally {
            release.countDown()
        }
        assertEquals(0, rewardCount())
        waitForHome()
        waitForTag("complete_wake")
        composeRule.onNodeWithTag("complete_wake").performScrollTo().performClick()
        waitForTag("complete_start_day")
        composeRule.onNodeWithTag("complete_start_day").performScrollTo().performClick()
        waitForTag("complete_personal_goal")
        composeRule.onNodeWithTag("complete_personal_goal").performScrollTo().performClick()
        waitForTag("home_all_done")
        composeRule.onNodeWithText("Hôm nay xong rồi", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("open_corner").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithTag("complete_wake").assertCountEquals(0)
        composeRule.onAllNodesWithTag("complete_start_day").assertCountEquals(0)
        composeRule.onAllNodesWithTag("complete_personal_goal").assertCountEquals(0)
        assertEquals(3, rewardCount())
        assertEquals(100L, rewardTotal())
        composeRule.onNodeWithTag("home_alarm_summary").performScrollTo()
        assertTrue(composeRule.onAllNodesWithText("Đã đặt chính xác", substring = true).fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithText("Chưa có báo thức", substring = true).assertIsDisplayed()
    }

    @Test fun fontScalesAndLongNames_keepActionsInsideViewport() {
        try {
            listOf("w360dp-h640dp-mdpi", "w411dp-h891dp-mdpi", "w360dp-h640dp-night-mdpi", "w411dp-h891dp-night-mdpi").forEach { qualifiers ->
                listOf(1f, 1.3f, 1.6f, 2f).forEach { scale ->
                    RuntimeEnvironment.setQualifiers(qualifiers)
                    RuntimeEnvironment.setFontScale(scale)
                    composeRule.activityRule.scenario.recreate()
                    assertEquals(scale, composeRule.activity.resources.configuration.fontScale, 0.001f)
                    waitForHome()
                    listOf("Chào", "Cài đặt", "Nhắn Asa").forEach { label ->
                        if (composeRule.onAllNodesWithText(label, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) {
                            assertTextIntact(label)
                        }
                    }
                    val settings = composeRule.onNodeWithTag("open_settings").performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
                    val chat = composeRule.onNodeWithTag("home_chat").performScrollTo().getUnclippedBoundsInRoot()
                    val alarms = composeRule.onNodeWithTag("open_alarms").performScrollTo().getUnclippedBoundsInRoot()
                    val bar = composeRule.onNodeWithTag("tab_home").getUnclippedBoundsInRoot()
                    val root = composeRule.onRoot().getUnclippedBoundsInRoot()
                    listOf(settings, chat, alarms).forEach { bounds ->
                        assertTrue(bounds.bottom <= bar.top + 1.dp)
                        assertTrue(bounds.left >= root.left && bounds.right <= root.right + 1.dp)
                    }
                    composeRule.onNodeWithTag("home_greeting").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
                    composeRule.onNodeWithTag("tab_home").assertIsSelected()
                    composeRule.onNodeWithTag("tab_home").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                }
            }
            assertLongNames("Nguyễn Thảo Uyên · Design review")
            assertLongNames("Nguye\u0302\u0303n Tha\u0309o Uye\u0302n")
        } finally {
            RuntimeEnvironment.setFontScale(1f)
            RuntimeEnvironment.setQualifiers("w411dp-h891dp-mdpi")
        }
    }

    @Test fun touchTargets_are48DpAndDoNotOverlap() {
        try {
            listOf(
                "w360dp-h640dp-mdpi",
                "w411dp-h891dp-mdpi",
                "w360dp-h640dp-night-mdpi",
                "w411dp-h891dp-night-mdpi",
            ).forEach { qualifiers ->
                listOf(1f, 1.3f, 1.6f, 2f).forEach { scale ->
                    RuntimeEnvironment.setQualifiers(qualifiers)
                    RuntimeEnvironment.setFontScale(scale)
                    val night = qualifiers.contains("night")
                    val width = if (qualifiers.contains("w360dp")) 360 else 411
                    val height = if (qualifiers.contains("h640dp")) 640 else 891
                    showTouchHost(width, height, night) { TouchHome() }
                    val tabs = listOf("tab_home", "tab_quests", "tab_schedule", "tab_corner")
                    val homeActions = listOf("complete_wake", "home_chat", "open_alarms", "open_schedule", "retry_alarms")
                    assertSeparate(homeActions)
                    assertSeparate(tabs)
                    homeActions.forEach { assertClearsBar(it) }
                    showTouchHost(width, height, night) {
                        PlannerHost(PlannerSection.Schedule, {}, schedule = {}, alarms = {})
                    }
                    assertSeparate(listOf("planner_schedule", "planner_alarms"))
                    assertSeparate(tabs)
                    assertSeparate(listOf("planner_schedule", "planner_alarms") + tabs)
                    showTouchHost(width, height, night) {
                        AsaCornerHost(CornerSection.Owned, {}, owned = {}, shop = {})
                    }
                    assertSeparate(listOf("corner_owned", "corner_shop"))
                    assertSeparate(tabs)
                    assertSeparate(listOf("corner_owned", "corner_shop") + tabs)
                }
            }
        } finally {
            RuntimeEnvironment.setFontScale(1f)
            RuntimeEnvironment.setQualifiers("w411dp-h891dp-xxhdpi")
        }
    }

    @Test fun reducedMotionOffscreenAndChat_pauseCharacterButKeepFeedback() {
        try {
            setDurationScale(1f)
            composeRule.activityRule.scenario.recreate()
            waitForHome()
            assertEquals("running", motionGate())
            composeRule.onNodeWithTag("asa_character").performClick()
            composeRule.onNodeWithText("Mình ở đây", substring = true).assertIsDisplayed()
            RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
            composeRule.activityRule.scenario.recreate()
            waitForHome()
            val hidden = composeRule.onNodeWithTag("home_character_region").getUnclippedBoundsInRoot()
            val root = composeRule.onRoot().getUnclippedBoundsInRoot()
            assertTrue(hidden.top >= root.bottom - 1.dp || hidden.bottom <= root.top + 1.dp)
            assertEquals("paused", motionGate())
            assertEquals(AsaMotionFrame.Still.encodedSample(), motionSample())
            composeRule.onNodeWithTag("home_character_region").performScrollTo()
            assertEquals("running", motionGate())
            composeRule.onNodeWithTag("home_chat").performScrollTo().performClick()
            composeRule.onNodeWithTag("chat_sheet").assertIsDisplayed()
            composeRule.onNodeWithTag("home_greeting").performScrollTo().assertIsDisplayed()
            assertEquals("paused", motionGate())
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
            composeRule.waitForIdle()
            RuntimeEnvironment.setQualifiers("w411dp-h891dp-xxhdpi")
            setDurationScale(0f)
            composeRule.activityRule.scenario.recreate()
            waitForHome()
            assertEquals("paused", motionGate())
            assertEquals(AsaMotionFrame.Still.encodedSample(), motionSample())
            composeRule.onNodeWithTag("asa_character").performClick()
            idle()
            composeRule.onNodeWithTag("asa_bubble").assertIsDisplayed()
        } finally {
            setDurationScale(1f)
            RuntimeEnvironment.setQualifiers("w411dp-h891dp-xxhdpi")
        }
    }

    @Test
    @Config(sdk = [36], application = RecordingHomeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
    fun homeDisplayAndChatOpen_doNotRequestPermissionsOrSendNetwork() {
        val app = ApplicationProvider.getApplicationContext<RecordingHomeApplication>()
        waitForHome()
        app.calls.clear()
        app.network.clear()
        composeRule.onNodeWithTag("home_chat").performScrollTo().performClick()
        idle()
        val permissionCalls = app.calls.filter {
            it.startsWith("alarm.") || it.startsWith("overlay.") || it.startsWith("consent.") || it == "chat.reply"
        }
        assertEquals(emptyList<String>(), permissionCalls)
        assertEquals(emptyList<URI>(), app.network.toList())
        assertTrue(app.appContainer.overlayRoutes.value == null)
        app.restoreNetwork()
    }

    private fun waitForHome() {
        waitForTag("home_greeting")
    }

    private fun showTouchHost(width: Int, height: Int, night: Boolean, content: @Composable () -> Unit) {
        composeRule.activity.setContent {
            AsaV2Theme(darkTheme = night) {
                Column(Modifier.size(width.dp, height.dp)) {
                    Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                    AsaBottomBar(selected = AppTab.Today, onSelect = {})
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun TouchHome() {
        val date = LocalDate(2026, 11, 11)
        val quest = DailyQuest(
            QuestDefinition("wake", "Thức dậy", "DAILY", 30, 1, true),
            QuestAttempt("wake-1", "wake", date, 1, QuestStatus.AVAILABLE),
            0,
            0L,
        )
        HomeScreen(
            state = HomeUiState.Content(UserProfile("touch", "Bạn", "UNSET", 0L), 50L),
            onRetry = {},
            onOpenAlarms = {},
            onOpenSettings = {},
            questsState = QuestsUiState.Content(
                date = date,
                zoneId = "Asia/Saigon",
                balance = 50L,
                dailyEarned = 0L,
                dailyMaximum = 100L,
                quests = listOf(quest),
                busyQuestId = null,
                message = null,
            ),
            summaryState = HomeSummaryState(
                snapshot = TimeSnapshot(Instant.parse("2026-11-11T00:00:00Z"), TimeZone.of("Asia/Saigon"), date),
                alarm = HomeUtilityState.Error,
                schedule = HomeUtilityState.Ready(null),
            ),
        )
    }

    private fun waitForTag(tag: String, seconds: Long = 15) {
        val deadline = System.nanoTime() + seconds * 1_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(50)
        }
        val shown = composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .take(12)
            .joinToString(" | ") { node -> node.config[SemanticsProperties.Text].joinToString("") { it.text } }
        error("missing " + tag + " showing " + shown)
    }

    private fun idle() {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
    }

    private fun assertTextIntact(label: String) {
        val nodes = composeRule.onAllNodesWithText(label, substring = true, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(nodes.isNotEmpty())
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onAllNodesWithText(label, substring = true, useUnmergedTree = true)[0]
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val layout = results.single()
        assertFalse(layout.didOverflowHeight)
        val limit = layout.layoutInput.constraints.maxWidth.toFloat()
        for (line in 0 until layout.lineCount) {
            assertFalse(layout.isLineEllipsized(line))
            assertTrue(layout.getLineRight(line) <= limit + 1f)
        }
    }

    private fun assertLongNames(name: String) {
        setDisplayName(name)
        RuntimeEnvironment.setQualifiers("w360dp-h640dp-mdpi")
        RuntimeEnvironment.setFontScale(2f)
        composeRule.activityRule.scenario.recreate()
        waitForHome()
        val greeting = "Chào " + name
        composeRule.onNodeWithText(greeting, substring = true).performScrollTo().assertIsDisplayed()
        assertTextIntact(greeting)
        val settings = composeRule.onNodeWithTag("open_settings").performScrollTo().getUnclippedBoundsInRoot()
        val chat = composeRule.onNodeWithTag("home_chat").performScrollTo().getUnclippedBoundsInRoot()
        val bar = composeRule.onNodeWithTag("tab_home").getUnclippedBoundsInRoot()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        listOf(settings, chat).forEach { bounds ->
            assertTrue(bounds.bottom <= bar.top + 1.dp)
            assertTrue(bounds.left >= root.left && bounds.right <= root.right + 1.dp)
        }
    }

    private fun setDisplayName(name: String) {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking {
            val profile = app.ownedContainer.database.profileDao().findProfile()!!
            app.ownedContainer.database.profileDao().updateDetails(
                id = profile.id,
                displayName = name,
                gender = profile.gender,
                ageYears = profile.ageYears,
                occupation = profile.occupation,
                workSchedule = profile.workSchedule,
                nameProvided = true,
            )
        }
    }

    private fun holdWriter(): CountDownLatch {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val release = CountDownLatch(1)
        val held = CountDownLatch(1)
        Thread({
            runBlocking {
                app.ownedContainer.database.useWriterConnection {
                    held.countDown()
                    while (!release.await(50, TimeUnit.MILLISECONDS)) {
                        // The writer stays checked out until the cross-tab assertion releases it.
                    }
                }
            }
        }, "wp3-hold-home").apply { isDaemon = true }.start()
        check(held.await(8, TimeUnit.SECONDS)) { "writer was not held" }
        return release
    }

    private fun rewardCount(): Int = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.walletDao().history(id).count { it.type == "REWARD" }
    }

    private fun rewardTotal(): Long = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.walletDao().history(id).filter { it.type == "REWARD" }.sumOf { it.amountSigned }
    }

    private fun waitForText(text: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("missing " + text)
    }

    private fun assertSeparate(tags: List<String>) {
        val bounds = tags.map { tag ->
            val rect = composeRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            assertTrue(tag + " width", rect.right - rect.left >= 48.dp)
            assertTrue(tag + " height", rect.bottom - rect.top >= 48.dp)
            tag to rect
        }
        for (left in bounds.indices) {
            for (right in left + 1 until bounds.size) {
                val message = bounds[left].first + " overlaps " + bounds[right].first
                assertFalse(overlaps(bounds[left].second, bounds[right].second), message)
            }
        }
    }

    private fun assertClearsBar(tag: String) {
        val bounds = composeRule.onNodeWithTag(tag).performScrollTo().getUnclippedBoundsInRoot()
        val bar = composeRule.onNodeWithTag("tab_home").getUnclippedBoundsInRoot()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        assertTrue(tag + " width", bounds.right - bounds.left >= 48.dp)
        assertTrue(tag + " height", bounds.bottom - bounds.top >= 48.dp)
        assertTrue(tag + " clears the tab bar", bounds.bottom <= bar.top + 1.dp)
        assertTrue(tag + " stays inside the width", bounds.left >= root.left - 1.dp && bounds.right <= root.right + 1.dp)
    }

    private fun overlaps(first: DpRect, second: DpRect): Boolean {
        val width = minOf(first.right, second.right) - maxOf(first.left, second.left)
        val height = minOf(first.bottom, second.bottom) - maxOf(first.top, second.top)
        return width > 1.dp && height > 1.dp
    }

    private fun motionSample(): String {
        val node = composeRule.onNodeWithTag("asa_motion", useUnmergedTree = true).fetchSemanticsNode()
        return node.config[io.github.tavantuan24.asalife.feature.home.AsaMotionSampleKey]
    }

    private fun motionGate(): String {
        composeRule.waitForIdle()
        val node = composeRule.onNodeWithTag("asa_motion", useUnmergedTree = true).fetchSemanticsNode()
        return node.config[AsaMotionGateKey]
    }

    private fun setDurationScale(scale: Float) {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        app.contentResolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        val field = android.animation.ValueAnimator::class.java.getDeclaredField("sDurationScale")
        field.isAccessible = true
        field.setFloat(null, scale)
    }
}
