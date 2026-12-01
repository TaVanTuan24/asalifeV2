package io.github.tavantuan24.asalife.fixtures

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import java.util.concurrent.TimeUnit
import org.robolectric.shadows.ShadowLooper

/** Polls the looper until [matcher] exists in either semantics tree; DB work is asynchronous. */
fun ComposeTestRule.wp5WaitFor(matcher: SemanticsMatcher, timeoutMillis: Long = 20_000L) {
    val deadline = System.nanoTime() + timeoutMillis * 1_000_000L
    while (System.nanoTime() < deadline) {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        waitForIdle()
        if (onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
            onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        ) {
            return
        }
    }
    throw AssertionError("Missing node: " + matcher.description)
}

fun ComposeTestRule.wp5WaitForTag(tag: String, timeoutMillis: Long = 20_000L) = wp5WaitFor(hasTestTag(tag), timeoutMillis)

fun ComposeTestRule.wp5WaitForText(text: String) = wp5WaitFor(hasText(text))

/** Tags that live in the pinned action bar, which shows only the picked item. */
private val BAR_PREFIXES = listOf("equip_", "consume_", "view_", "shop_food_", "sprite_note_", "shortfall_")

/** The item a bar tag belongs to, or null for a tag that is not in the action bar. */
internal fun barItemId(tag: String): String? = BAR_PREFIXES.firstOrNull { tag.startsWith(it) }?.let { tag.removePrefix(it) }

/**
 * Picks [itemId] in the visible Corner grid so the action bar shows it. Its tile is
 * `owned_<id>` in Đồ của mình and `item_<id>` in Mua đồ.
 */
fun ComposeTestRule.wp5Select(itemId: String, timeoutMillis: Long = 20_000L) {
    val deadline = System.nanoTime() + timeoutMillis * 1_000_000L
    while (System.nanoTime() < deadline) {
        val tile = listOf("owned_$itemId", "item_$itemId").firstOrNull { tag ->
            runCatching { scrollList(tag) }.getOrDefault(false)
        }
        if (tile != null) {
            onNodeWithTag(tile).performClick()
            waitForIdle()
            return
        }
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        waitForIdle()
    }
    throw AssertionError("Could not pick $itemId in the Corner grid")
}

private fun ComposeTestRule.scrollList(tag: String): Boolean {
    val list = listOf("shop_list", "owned_list").firstOrNull {
        onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isNotEmpty()
    } ?: return false
    onNodeWithTag(list).performScrollToNode(hasTestTag(tag))
    return true
}

/**
 * Scrolls the visible Corner list (lazy, so rows may not be composed yet) to [tag],
 * waiting for asynchronous Room reads to supply the row first. A tag from the pinned
 * action bar picks its item first instead, since the bar only shows the picked item.
 */
fun ComposeTestRule.wp5ScrollTo(tag: String, timeoutMillis: Long = 20_000L) {
    barItemId(tag)?.let { itemId ->
        if (onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isEmpty()) wp5Select(itemId, timeoutMillis)
        wp5WaitForTag(tag, timeoutMillis)
        return
    }
    val deadline = System.nanoTime() + timeoutMillis * 1_000_000L
    var last: Throwable? = null
    while (System.nanoTime() < deadline) {
        val list = listOf("shop_list", "owned_list").firstOrNull {
            onAllNodes(hasTestTag(it)).fetchSemanticsNodes().isNotEmpty()
        }
        if (list != null) {
            val done = runCatching { onNodeWithTag(list).performScrollToNode(hasTestTag(tag)) }
            if (done.isSuccess) {
                waitForIdle()
                return
            }
            last = done.exceptionOrNull()
        }
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        waitForIdle()
    }
    throw AssertionError("Could not scroll Corner list to $tag", last)
}

/** Waits until the Corner header shows [text], scrolling the header back into view as needed. */
fun ComposeTestRule.wp5Balance(text: String, timeoutMillis: Long = 20_000L) {
    val deadline = System.nanoTime() + timeoutMillis * 1_000_000L
    while (System.nanoTime() < deadline) {
        runCatching { wp5ScrollTo("coin_balance", timeoutMillis = 200L) }
        if (onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()) return
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        waitForIdle()
    }
    throw AssertionError("Missing balance: $text")
}

/** The owned link appears only once observed inventory contains the bought row. */
fun ComposeTestRule.wp5OpenOwnedFromDetails() {
    wp5WaitForTag("wp5_open_owned")
    onNodeWithTag("wp5_open_owned").performClick()
    waitForIdle()
}

fun ComposeTestRule.wp5OpenDetails(itemId: String) {
    wp5ScrollTo("view_$itemId")
    onNodeWithTag("view_$itemId").performClick()
    wp5WaitForTag("wp5_detail")
}

/** The only way to buy: open the item's details, then confirm `Mua · … xu`. */
fun ComposeTestRule.wp5Buy(itemId: String) {
    wp5OpenDetails(itemId)
    onNodeWithTag("buy_$itemId").assertIsEnabled().performClick()
    waitForIdle()
}

fun ComposeTestRule.wp5CloseDetails() {
    onNodeWithTag("wp5_detail_close").performClick()
    waitForIdle()
}
