package io.github.tavantuan24.asalife

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.room.execSQL
import androidx.room.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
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
class Wp3QuestsUiTest {
    @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

    @After fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test fun progressAndVietnameseDate_precedeSubordinateCoins() {
        openQuests()
        val progress = composeRule.onNodeWithText("Bạn đã làm", substring = true).getUnclippedBoundsInRoot()
        val date = composeRule.onNodeWithText("tháng", substring = true).getUnclippedBoundsInRoot()
        val coins = composeRule.onNodeWithTag("quest_today_coins").getUnclippedBoundsInRoot()
        assertTrue(progress.top < date.top)
        assertTrue(date.top <= coins.top)
    }

    @Test fun saving_keepsWidthAndExposesOneBusyState() {
        openQuests()
        val before = composeRule.onNodeWithTag("complete_wake").getUnclippedBoundsInRoot().let { it.right - it.left }
        val release = holdWriter()
        try {
            composeRule.onNodeWithTag("complete_wake").performClick()
            idle()
            val during = composeRule.onNodeWithTag("complete_wake").getUnclippedBoundsInRoot().let { it.right - it.left }
            assertEquals(before.value, during.value, 1f)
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
    }

    @Test fun completedRow_hasCheckTextAndNoLargeDisabledAction() {
        openQuests()
        composeRule.onNodeWithTag("complete_wake", useUnmergedTree = true).performScrollTo().performClick()
        waitForTag("quest_done_wake")
        composeRule.onNodeWithTag("quest_done_wake", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("quest_check_wake", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Đã xong hôm nay").assertIsDisplayed()
        composeRule.onAllNodesWithTag("complete_wake").assertCountEquals(0)
    }

    @Test fun saveFailure_keepsAttemptAndOffersExplicitRetry() {
        openQuests()
        sql(
            """
            CREATE TRIGGER wp3_abort_reward BEFORE INSERT ON wallet_transactions
            BEGIN SELECT RAISE(ABORT, 'wp3 test failure'); END
            """.trimIndent(),
        )
        composeRule.onNodeWithTag("complete_wake").performScrollTo().performClick()
        waitForTag("quest_error_wake")
        composeRule.onNodeWithTag("quest_wake").assertIsDisplayed()
        composeRule.onAllNodesWithTag("quest_done_wake").assertCountEquals(0)
        composeRule.onNodeWithText("Chưa lưu được. Thử lại nhé.").assertIsDisplayed()
        composeRule.onNodeWithText("Thử lại").assertIsDisplayed()
        assertEquals(0, rewardCount())
        sql("DROP TRIGGER wp3_abort_reward")
        composeRule.onNodeWithTag("complete_wake").performClick()
        waitForTag("quest_done_wake")
        assertEquals(1, rewardCount())
    }

    @Test fun midnightAndZoneChange_refreshBothSurfacesWithoutDuplicateReward() {
        openQuests()
        composeRule.onNodeWithText("Thứ Ba, 3 tháng 11").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("complete_wake").performScrollTo().performClick()
        waitForTag("quest_done_wake")
        assertEquals(1, rewardCount())
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        composeRule.runOnUiThread {
            app.epochMillis = Instant.parse("2026-11-03T17:30:00Z").toEpochMilliseconds()
            app.zoneId = "Asia/Saigon"
            app.appContainer.notifyTimeChanged()
        }
        waitForText("Thứ Tư, 4 tháng 11")
        composeRule.onNodeWithTag("complete_wake").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForTag("open_settings")
        assertEquals(1, rewardCount())
        composeRule.runOnUiThread {
            app.zoneId = "America/Los_Angeles"
            app.appContainer.notifyTimeChanged()
        }
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Thứ Ba, 3 tháng 11")
        composeRule.onNodeWithTag("quest_done_wake").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").performClick()
        waitForTag("open_settings")
        assertEquals(1, rewardCount())
    }

    @Test fun largeTextAndTalkBackSemantics_keepAllRowsAndActionsReachable() {
        try {
            listOf("w360dp-h640dp-mdpi", "w411dp-h891dp-mdpi", "w360dp-h640dp-night-mdpi", "w411dp-h891dp-night-mdpi").forEach { qualifiers ->
                listOf(1f, 1.3f, 1.6f, 2f).forEach { scale ->
                    RuntimeEnvironment.setQualifiers(qualifiers)
                    RuntimeEnvironment.setFontScale(scale)
                    composeRule.activityRule.scenario.recreate()
                    assertEquals(scale, composeRule.activity.resources.configuration.fontScale, 0.001f)
                    openQuests()
                    listOf(
                        "Việc nhỏ hôm nay",
                        "Bắt đầu ngày mới",
                        "Mình làm xong rồi",
                        "Bạn tự đánh dấu khi đã làm xong. AsaLife không theo dõi hoạt động của bạn.",
                    ).forEach { assertTextIntact(it) }
                    val action = composeRule.onNodeWithTag("complete_personal_goal", useUnmergedTree = true).performScrollTo()
                    val bounds = action.getUnclippedBoundsInRoot()
                    val bar = composeRule.onNodeWithTag("tab_home").getUnclippedBoundsInRoot()
                    val root = composeRule.onRoot().getUnclippedBoundsInRoot()
                    assertTrue(bounds.bottom <= bar.top + 1.dp)
                    assertTrue(bounds.left >= root.left && bounds.right <= root.right + 1.dp)
                    composeRule.onNodeWithText("Việc nhỏ hôm nay").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
                    composeRule.onNodeWithTag("tab_quests").assertIsSelected()
                    composeRule.onNodeWithTag("tab_quests").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
                    composeRule.onNodeWithTag("tab_selected_icon", useUnmergedTree = true).assertIsDisplayed()
                    assertTrue(composeRule.onAllNodesWithText("Mình làm xong rồi").fetchSemanticsNodes().isNotEmpty())
                    composeRule.onNodeWithTag("tab_schedule").performClick()
                    waitForTag("planner_schedule")
                    composeRule.onNodeWithTag("planner_schedule").assertIsSelected()
                    composeRule.onNodeWithTag("planner_schedule").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
                    composeRule.onNode(
                        hasTestTag("planner_schedule") and hasAnyDescendant(hasTestTag("asa_chip_check")),
                        useUnmergedTree = true,
                    ).assertIsDisplayed()
                    assertTextIntact("Lịch trình")
                }
            }
        } finally {
            RuntimeEnvironment.setFontScale(1f)
            RuntimeEnvironment.setQualifiers("w411dp-h891dp-mdpi")
        }
    }

    private fun assertTextIntact(label: String) {
        val nodes = composeRule.onAllNodesWithText(label, substring = false, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(label, nodes.isNotEmpty())
        nodes.indices.forEach { index ->
            val results = mutableListOf<TextLayoutResult>()
            composeRule.onAllNodesWithText(label, substring = false, useUnmergedTree = true)[index]
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            val layout = results.single()
            assertFalse(layout.didOverflowHeight)
            val limit = layout.layoutInput.constraints.maxWidth.toFloat()
            for (line in 0 until layout.lineCount) {
                assertFalse(layout.isLineEllipsized(line))
                assertTrue(layout.getLineRight(line) <= limit + 1f)
            }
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
                        // The writer stays checked out until the busy assertion releases it.
                    }
                }
            }
        }, "wp3-hold").apply { isDaemon = true }.start()
        check(held.await(8, TimeUnit.SECONDS)) { "writer was not held" }
        return release
    }

    private fun sql(statement: String) {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking { app.ownedContainer.database.useWriterConnection { it.execSQL(statement) } }
    }

    private fun rewardCount(): Int = runBlocking {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val id = app.ownedContainer.database.profileDao().findProfile()!!.id
        app.ownedContainer.database.walletDao().history(id).count { it.type == "REWARD" }
    }

    private fun openQuests() {
        waitForTag("tab_quests")
        composeRule.onNodeWithTag("tab_quests").performClick()
        waitForText("Việc nhỏ hôm nay")
        waitForText("tháng")
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("missing " + tag)
    }

    private fun waitForText(text: String) {
        val deadline = System.nanoTime() + 12_000_000_000L
        while (System.nanoTime() < deadline) {
            idle()
            if (composeRule.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("missing " + text)
    }

    private fun idle() {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        composeRule.waitForIdle()
    }
}
