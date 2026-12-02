package io.github.tavantuan24.asalife

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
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
import kotlin.test.assertEquals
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

/**
 * A tap right after recreate() can land before home settles under load; tap again if nothing opened.
 * Only Espresso's "app not idle" is retried: any other click or assertion failure is the test's result.
 */
private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4OpenFromHome(section: String, target: String) {
    if (onAllNodesWithTag("open_settings").fetchSemanticsNodes().isEmpty()) wp4GoHome()
    wp4IdleUntil("open_settings")
    repeat(3) {
        // Home has no shortcuts any more: open the Lịch tab, then pick the section.
        listOf("tab_schedule", section).forEach { tag ->
            if (wp4Appears(tag, 3_000L)) {
                try {
                    onNodeWithTag(tag).performClick()
                } catch (_: androidx.test.espresso.AppNotIdleException) {
                }
            }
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
            onAllNodesWithTag("schedule_discard").fetchSemanticsNodes().isNotEmpty() -> wp4Click("schedule_discard")
            onAllNodesWithTag("schedule_back").fetchSemanticsNodes().isNotEmpty() -> wp4Click("schedule_back")
            onAllNodesWithTag("time_back").fetchSemanticsNodes().isNotEmpty() -> wp4Click("time_back")
            onAllNodesWithTag("consent_back").fetchSemanticsNodes().isNotEmpty() -> wp4Click("consent_back")
            onAllNodesWithTag("alarm_status_close").fetchSemanticsNodes().isNotEmpty() -> wp4Click("alarm_status_close")
            onAllNodesWithTag("tab_home").fetchSemanticsNodes().isNotEmpty() -> onNodeWithTag("tab_home").performClick()
            else -> activity.onBackPressedDispatcher.onBackPressed()
        }
        waitForIdle()
    }
    wp4IdleUntil("open_settings")
}

private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4Click(tag: String) {
    wp4BringIntoView(tag)
    onNodeWithTag(tag).performClick()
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
    scroll: Boolean = true,
) {
    if (scroll) {
        runCatching { onNodeWithTag(tag).performScrollTo() }
        waitForIdle()
    }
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
    val heightCut = visible.bottom - visible.top + slack < bounds.bottom - bounds.top
    val widthCut = visible.right - visible.left + slack < bounds.right - bounds.left
    if (heightCut || widthCut) {
        val where = visible.toString() + " of " + bounds + wp4ClipContext()
        assertTrue(!heightCut, tag + " cut by a parent: " + where)
        assertTrue(!widthCut, tag + " cut by a parent: " + where)
    }
}

/**
 * Scrolls [tag] clear of the pinned action bar, then checks its full box, the
 * part a parent actually clips, and the text laid out inside it.
 */
internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4Operational(
    tag: String,
    minHeight: Dp = 48.dp,
    minWidth: Dp = 48.dp,
) {
    wp4BringIntoView(tag)
    wp4Complete(tag, minHeight, minWidth, scroll = false)
    val covered = wp4CoveredByActions(tag)
    assertTrue(covered <= 1f, tag + " is behind the action bar by " + covered)
    wp4LabelFits(tag)
}

/** Descendant text of an on-screen control: no overflow, ellipsis, or content larger than its box. */
internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4LabelFits(tag: String) {
    // Judge what a user can bring on screen, as wp4Complete does.
    runCatching { onNodeWithTag(tag).performScrollTo() }
    waitForIdle()
    val node = onNode(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNode()
    val visible = onNodeWithTag(tag).getBoundsInRoot()
    val root = generateSequence(node) { it.parent }.last().id
    // Pinned bars drawn over scrolling content in the same window; a label under one is not readable.
    val bars = wp4PinnedBars.flatMap { bar ->
        onAllNodes(hasTestTag(bar), useUnmergedTree = true).fetchSemanticsNodes()
            .filter { generateSequence(it) { n -> n.parent }.last().id == root }
            .filter { barNode -> generateSequence(node) { it.parent }.none { it.id == barNode.id } }
            .map { bar to wp4Rect(it) }
            .filter { (_, rect) -> rect.width > 1f && rect.height > 1f }
    }
    val density = activity.resources.displayMetrics.density
    val box = androidx.compose.ui.geometry.Rect(
        visible.left.value * density, visible.top.value * density,
        visible.right.value * density, visible.bottom.value * density,
    )
    // An outlined field's floating label sits on its top outline by design, half above it at most.
    val field = onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText) != null
    val found = wp4WalkText(node, tag, box, bars, field = field)
    if (tag in wp4IconOnly) {
        assertEquals(0, found, tag + " is icon-only and should not expose a text layout")
    } else {
        assertTrue(found > 0, tag + " exposes no text layout")
    }
}

/** Controls whose glyph is the action. A canvas label is not icon-only; it must expose a layout. */
private val wp4IconOnly = setOf(
    "alarm_status_toggle",
    "alarm_status_close",
    "chat_sheet_close",
    "chat_send",
    "quick_close",
    "schedule_add",
) + io.github.tavantuan24.asalife.domain.schedule.ScheduleCategory.entries.map { "schedule_category_" + it.name }

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4NoOverlap(tags: List<String>) {
    val rects = tags.map { tag -> tag to onNodeWithTag(tag).getUnclippedBoundsInRoot() }
    for (i in rects.indices) {
        for (j in i + 1 until rects.size) {
            val a = rects[i].second
            val b = rects[j].second
            val overlap = a.left + 1.dp < b.right && b.left + 1.dp < a.right && a.top + 1.dp < b.bottom && b.top + 1.dp < a.bottom
            assertTrue(!overlap, rects[i].first + " overlaps " + rects[j].first)
        }
    }
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4ShowIme(imePx: Int) {
    val builder = android.view.WindowInsets.Builder()
    val insets = if (imePx <= 0) {
        builder.build()
    } else {
        builder
            .setInsets(android.view.WindowInsets.Type.ime(), android.graphics.Insets.of(0, 0, 0, imePx))
            .setVisible(android.view.WindowInsets.Type.ime(), true)
            .build()
    }
    runOnUiThread { activity.window.decorView.dispatchApplyWindowInsets(insets) }
    waitForIdle()
}

/** The control's full box sits above an overlay keyboard and is not clipped on the way there. */
internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4AboveIme(tag: String, imePx: Int) {
    val density = activity.resources.displayMetrics.density
    val ime = (imePx / density).dp
    val root = onAllNodes(isRoot())[0].getUnclippedBoundsInRoot()
    val full = onNodeWithTag(tag).getUnclippedBoundsInRoot()
    val visible = onNodeWithTag(tag).getBoundsInRoot()
    val slack = 1.dp
    assertTrue(full.bottom <= root.bottom - ime + slack, tag + " sits under the keyboard: " + full)
    assertTrue(visible.bottom - visible.top + slack >= full.bottom - full.top, tag + " is cut while the keyboard is open")
    assertTrue(visible.right - visible.left + slack >= full.right - full.left, tag + " is cut while the keyboard is open")
}


/** Scrolls whatever is on screen until [tag] is composed, then brings that node fully into view. */
internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4Reveal(tag: String) {
    val density = activity.resources.displayMetrics.density
    repeat(12) {
        if (onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) {
            wp4BringIntoView(tag)
            return
        }
        var moved = false
        listOf("alarm_list", "editor_body_scroll", "time_screen_scroll").forEach { scroller ->
            if (onAllNodesWithTag(scroller).fetchSemanticsNodes().isEmpty()) return@forEach
            val start = runCatching { onNodeWithTag(scroller).fetchSemanticsNode() }.getOrNull() ?: return@forEach
            val scrollers = wp4ScrollableAncestors(start)
            for (node in scrollers) {
                val before = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value() ?: continue
                // Scroll even a clipped list: lazy rows below the fold are not composed until it moves.
                wp4SemanticsNode(node.id).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 160f * density) }
                waitForIdle()
                val after = runCatching {
                    wp4SemanticsNode(node.id).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
                }.getOrNull() ?: continue
                if (after != before) moved = true
            }
        }
        if (!moved) return
    }
    wp4IdleUntil(tag)
    wp4BringIntoView(tag)
}

private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4BringIntoView(tag: String) {
    val matcher = hasTestTag(tag)
    runCatching { onNode(matcher).performScrollTo() }
    waitForIdle()
    // The tagged node often is not the scrollable. Walk ancestors, inner first.
    val density = activity.resources.displayMetrics.density
    repeat(8) {
        if (wp4ClearOfBar(tag)) return
        val target = runCatching { onNode(matcher).fetchSemanticsNode() }.getOrNull() ?: return
        val full = runCatching { onNode(matcher).getUnclippedBoundsInRoot() }.getOrNull() ?: return
        val scrollers = wp4ScrollableAncestors(target)
        if (scrollers.isEmpty()) return
        var moved = false
        for (scroller in scrollers) {
            val node = wp4SemanticsNode(scroller.id)
            val viewport = runCatching { node.getBoundsInRoot() }.getOrNull() ?: continue
            val unclipped = runCatching { node.getUnclippedBoundsInRoot() }.getOrNull() ?: continue
            // A scroller that is itself clipped cannot reveal the control. Move the ancestor first.
            if (viewport.height + 1.dp < unclipped.height || viewport.width + 1.dp < unclipped.width) continue
            val barTop = runCatching { onNodeWithTag("time_actions").getBoundsInRoot().top }.getOrNull()
            val limitBottom = if (barTop != null && barTop < viewport.bottom) barTop else viewport.bottom
            val limitTop = viewport.top
            val deltaDp = when {
                full.bottom > limitBottom + 1.dp -> (full.bottom - limitBottom).value + 8f
                full.top < limitTop - 1.dp -> (full.top - limitTop).value - 8f
                else -> 0f
            }
            if (deltaDp == 0f) continue
            val before = scroller.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.value() ?: continue
            wp4SemanticsNode(scroller.id).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, deltaDp * density) }
            waitForIdle()
            val after = runCatching {
                wp4SemanticsNode(scroller.id).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
            }.getOrNull() ?: return
            if (after != before) {
                moved = true
                break
            }
        }
        if (!moved) return
    }
}

/** Nearest scrollable first, so an inner editor moves before the scaffold that holds it. */
private fun wp4ScrollableAncestors(node: SemanticsNode): List<SemanticsNode> {
    val found = ArrayList<SemanticsNode>()
    var current: SemanticsNode? = node
    while (current != null) {
        if (current.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null) found += current
        current = current.parent
    }
    return found
}

private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4SemanticsNode(id: Int) =
    onNode(SemanticsMatcher("semantics id " + id) { it.id == id })

private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4ClipContext(): String {
    val parts = ArrayList<String>()
    val root = runCatching { onAllNodes(isRoot())[0].getUnclippedBoundsInRoot() }.getOrNull()
    parts += "root=" + root
    listOf("detail_top_bar", "time_screen_scroll", "editor_body_scroll", "alarm_list", "time_actions").forEach { tag ->
        if (onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()) return@forEach
        val bounds = runCatching { onNodeWithTag(tag).getBoundsInRoot() }.getOrNull()
        val scroll = runCatching {
            onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)
        }.getOrNull()
        val offset = if (scroll == null) "" else " scroll=" + scroll.value() + "/" + scroll.maxValue()
        parts += tag + "=" + bounds + offset
    }
    return " " + parts.joinToString(" ")
}

private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4ClearOfBar(tag: String): Boolean {
    val node = runCatching { onNode(hasTestTag(tag)) }.getOrNull() ?: return false
    val clipped = runCatching { node.getBoundsInRoot() }.getOrNull() ?: return false
    val full = runCatching { node.getUnclippedBoundsInRoot() }.getOrNull() ?: return false
    val slack = 1f
    val widthGap = kotlin.math.abs((full.right - full.left).value - (clipped.right - clipped.left).value)
    val heightGap = kotlin.math.abs((full.bottom - full.top).value - (clipped.bottom - clipped.top).value)
    return wp4CoveredByActions(tag) <= slack &&
        widthGap <= slack && heightGap <= slack &&
        clipped.right > clipped.left && clipped.bottom > clipped.top
}

/** Dp of [tag] covered by the pinned time-screen action bar, or 0 when the control is the bar. */
private fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.wp4CoveredByActions(tag: String): Float {
    if (onAllNodes(hasTestTag("time_actions")).fetchSemanticsNodes().isEmpty()) return 0f
    if (tag == "time_actions" || onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasTestTag("time_actions"))).fetchSemanticsNodes().isNotEmpty()) return 0f
    // A bar in another window (the editor under a consent sheet) cannot cover this control.
    val tagRoot = runCatching { generateSequence(onNode(hasTestTag(tag)).fetchSemanticsNode()) { it.parent }.last().id }.getOrNull()
    val barRoot = runCatching { generateSequence(onNodeWithTag("time_actions").fetchSemanticsNode()) { it.parent }.last().id }.getOrNull()
    if (tagRoot != barRoot) return 0f
    val node = runCatching { onNode(hasTestTag(tag)).getBoundsInRoot() }.getOrNull() ?: return 0f
    val bar = runCatching { onNodeWithTag("time_actions").getBoundsInRoot() }.getOrNull() ?: return 0f
    // A bar scrolled out of view reports an empty rect at the origin. That is not coverage.
    if (bar.bottom - bar.top < 1.dp || bar.right - bar.left < 1.dp) return 0f
    return (node.bottom - bar.top).value.coerceAtLeast(0f)
}

/** Bars that stay put while content scrolls under them. */
private val wp4PinnedBars = listOf("time_actions", "detail_top_bar", "schedule_grid_header_days")

/** A node's laid-out box in root pixels, before any parent clip. */
private fun wp4Rect(node: SemanticsNode) = androidx.compose.ui.geometry.Rect(
    node.positionInRoot.x, node.positionInRoot.y,
    node.positionInRoot.x + node.size.width, node.positionInRoot.y + node.size.height,
)

/**
 * Checks every text layout under [node]: no overflow or ellipsis, its laid-out box inside the
 * control's visible [box] (root pixels), and clear of the pinned [bars].
 */
private fun wp4WalkText(
    node: SemanticsNode,
    tag: String,
    box: androidx.compose.ui.geometry.Rect,
    bars: List<Pair<String, androidx.compose.ui.geometry.Rect>>,
    scrolled: Boolean = false,
    field: Boolean = false,
): Int {
    var found = 0
    val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
    if (action != null) {
        val results = mutableListOf<TextLayoutResult>()
        action.invoke(results)
        assertTrue(results.isNotEmpty(), tag + " exposes no text layout")
        found += results.size
        val text = wp4Rect(node)
        val slack = 1f
        val label = node.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
            ?: node.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
        // Text inside a scroller of the control is reached by scrolling it; only its own layout is judged.
        if (!scrolled) {
            val topSlack = if (field) maxOf(slack, text.height / 2f) else slack
            assertTrue(
                text.left >= box.left - slack && text.top >= box.top - topSlack &&
                    text.right <= box.right + slack && text.bottom <= box.bottom + slack,
                tag + " text '" + label + "' " + text + " is outside the visible control " + box,
            )
            bars.forEach { (bar, rect) ->
                val covered = text.left + slack < rect.right && rect.left + slack < text.right &&
                    text.top + slack < rect.bottom && rect.top + slack < text.bottom
                assertTrue(!covered, tag + " text '" + label + "' " + text + " is under the pinned " + bar + " " + rect)
            }
        }
        results.forEach { layout ->
            // Paragraph width is the max constraint, not the glyphs, so a short label in a wide box is not overflow.
            val heightOver = layout.multiParagraph.height - layout.size.height
            assertTrue(heightOver <= 1f && !layout.multiParagraph.didExceedMaxLines, tag + " overflows its height by " + heightOver)
            val limit = layout.layoutInput.constraints.maxWidth.toFloat()
            for (line in 0 until layout.lineCount) {
                assertTrue(!layout.isLineEllipsized(line), tag + " ellipsizes line " + line)
                val right = layout.getLineRight(line)
                assertTrue(right <= limit + 1f, tag + " line " + line + " is wider than its constraint")
            }
        }
    }
    val scroller = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null ||
        node.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null
    node.children.forEach { child -> found += wp4WalkText(child, tag, box, bars, scrolled || scroller, field) }
    return found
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
