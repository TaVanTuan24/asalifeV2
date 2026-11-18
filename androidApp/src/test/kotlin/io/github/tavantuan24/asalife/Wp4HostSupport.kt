package io.github.tavantuan24.asalife

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import io.github.tavantuan24.asalife.data.local.entity.AlarmEntity
import io.github.tavantuan24.asalife.data.local.entity.ScheduleRuleEntity
import io.github.tavantuan24.asalife.domain.alarm.AlarmLimits
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import java.util.concurrent.TimeUnit
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.robolectric.shadows.ShadowLooper

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4App() =
    ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4IdleUntil(tag: String) {
    if (!wp4Appears(tag, 20_000L)) error("Timed out waiting for " + tag)
}

/** Rows below the grid are lazy, so scroll the schedule list until the tagged row exists. */
internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4ScrollScheduleTo(tag: String) {
    wp4IdleUntil("schedule_list")
    onNodeWithTag("schedule_list").performScrollToNode(androidx.compose.ui.test.hasTestTag(tag))
    wp4IdleUntil(tag)
}

private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4Appears(tag: String, timeoutMs: Long): Boolean {
    val deadline = System.nanoTime() + timeoutMs * 1_000_000L
    while (System.nanoTime() < deadline) {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        // Cold start can spend Espresso's whole budget draining the first frames.
        try {
            waitForIdle()
        } catch (_: androidx.test.espresso.AppNotIdleException) {
        }
        if (onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return true
    }
    return false
}

/** A tap right after recreate() can land before home settles under load; tap again if nothing opened. */
private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4OpenFromHome(section: String, target: String) {
    if (onAllNodesWithTag("open_settings").fetchSemanticsNodes().isEmpty()) wp4GoHome()
    wp4IdleUntil("open_settings")
    repeat(3) {
        // Home has no shortcuts any more: open the Lịch tab, then pick the section.
        listOf("tab_schedule", section).forEach { tag ->
            if (wp4Appears(tag, 3_000L)) runCatching { onNodeWithTag(tag).performClick() }
        }
        if (wp4Appears(target, 7_000L)) return
    }
    error("Timed out waiting for " + target)
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4UserId(): String = runBlocking {
    wp4App().ownedContainer.database.profileDao().findProfile()!!.id
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4Alarms(): List<AlarmEntity> = runBlocking {
    wp4App().ownedContainer.database.alarmDao().list(wp4UserId())
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4Rules(): List<ScheduleRuleEntity> = runBlocking {
    wp4App().ownedContainer.database.scheduleDao().list(wp4UserId())
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4OpenPlannerFromTab() {
    wp4IdleUntil("open_settings")
    onNodeWithTag("tab_schedule").performClick()
    waitForIdle()
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4GoHome() {
    repeat(6) {
        waitForIdle()
        if (onAllNodesWithTag("open_settings").fetchSemanticsNodes().isNotEmpty()) return
        when {
            onAllNodesWithTag("alarm_discard").fetchSemanticsNodes().isNotEmpty() -> onNodeWithTag("alarm_discard").performClick()
            onAllNodesWithTag("schedule_discard").fetchSemanticsNodes().isNotEmpty() -> onNodeWithTag("schedule_discard").performClick()
            onAllNodesWithTag("schedule_back").fetchSemanticsNodes().isNotEmpty() -> onNodeWithTag("schedule_back").performClick()
            onAllNodesWithTag("time_back").fetchSemanticsNodes().isNotEmpty() -> onNodeWithTag("time_back").performClick()
            onAllNodesWithTag("consent_back").fetchSemanticsNodes().isNotEmpty() -> onNodeWithTag("consent_back").performClick()
            onAllNodesWithTag("tab_home").fetchSemanticsNodes().isNotEmpty() -> onNodeWithTag("tab_home").performClick()
            else -> activity.onBackPressedDispatcher.onBackPressed()
        }
        waitForIdle()
    }
    wp4IdleUntil("open_settings")
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4WaitEnabled(tag: String) {
    val deadline = System.nanoTime() + 20_000_000_000L
    while (System.nanoTime() < deadline) {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        waitForIdle()
        val nodes = onAllNodesWithTag(tag).fetchSemanticsNodes()
        if (nodes.any { SemanticsProperties.Disabled !in it.config }) return
    }
    error(tag + " was not enabled")
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4IdleUntilOff(tag: String) {
    val deadline = System.nanoTime() + 20_000_000_000L
    while (System.nanoTime() < deadline) {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        waitForIdle()
        val off = onAllNodesWithTag(tag).fetchSemanticsNodes().any { node ->
            SemanticsProperties.ToggleableState in node.config &&
                node.config[SemanticsProperties.ToggleableState] == ToggleableState.Off
        }
        if (off) return
    }
    error(tag + " stayed on")
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4OpenAlarms() = wp4OpenFromHome("planner_alarms", "add_alarm")

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4OpenSchedule() = wp4OpenFromHome("planner_schedule", "schedule_root")

internal inline fun <reified T : Any> AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4Routes(): Int {
    val nav = activity.navController ?: return 0
    return nav.currentBackStack.value.count { it.destination.hasRoute<T>() }
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4Complete(
    tag: String,
    minHeight: Dp = 48.dp,
    minWidth: Dp = 48.dp,
) {
    runCatching { onNodeWithTag(tag).performScrollTo() }
    waitForIdle()
    val bounds = onNodeWithTag(tag).getUnclippedBoundsInRoot()
    val rootBounds = onAllNodes(isRoot())[0].getUnclippedBoundsInRoot()
    val slack = 1.dp
    assertTrue(bounds.bottom - bounds.top + slack >= minHeight, tag + " height " + bounds)
    assertTrue(bounds.right - bounds.left + slack >= minWidth, tag + " width " + bounds)
    assertTrue(bounds.top >= rootBounds.top - slack, tag + " top clipped " + bounds)
    assertTrue(bounds.left >= rootBounds.left - slack, tag + " left clipped " + bounds)
    assertTrue(bounds.right <= rootBounds.right + slack, tag + " right clipped " + bounds)
    assertTrue(bounds.bottom <= rootBounds.bottom + slack, tag + " bottom clipped " + bounds)
    // Inside the root is not enough: a scroll viewport or the content frame may still cut the control.
    val visible = onNodeWithTag(tag).getBoundsInRoot()
    assertTrue(visible.bottom - visible.top + slack >= bounds.bottom - bounds.top, tag + " cut by a parent: " + visible + " of " + bounds)
    assertTrue(visible.right - visible.left + slack >= bounds.right - bounds.left, tag + " cut by a parent: " + visible + " of " + bounds)
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4Live(tag: String) {
    runCatching { onNodeWithTag(tag).performScrollTo() }
    onNodeWithTag(tag).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4SeedAlarms(count: Int) {
    runBlocking {
        val database = wp4App().ownedContainer.database
        val userId = database.profileDao().findProfile()!!.id
        repeat(count) { index ->
            database.alarmDao().insert(
                AlarmEntity(
                    id = "seed-" + index,
                    userId = userId,
                    label = "Giờ " + index,
                    hour = 6,
                    minute = index.coerceAtMost(59),
                    weekdays = 0,
                    enabled = true,
                    speechAssetKey = AlarmLimits.DEFAULT_SPEECH_KEY,
                    createdAt = 1_700_000_000_000L + index,
                    createdOrEditedAt = 1_700_000_000_000L + index,
                    scheduledTriggerAt = null,
                ),
            )
        }
    }
}
