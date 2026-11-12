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

fun ComposeTestRule.wp5WaitForTag(tag: String) = wp5WaitFor(hasTestTag(tag))

fun ComposeTestRule.wp5WaitForText(text: String) = wp5WaitFor(hasText(text))

/**
 * Scrolls the visible Corner list (lazy, so rows may not be composed yet) to [tag],
 * waiting for asynchronous Room reads to supply the row first.
 */
fun ComposeTestRule.wp5ScrollTo(tag: String, timeoutMillis: Long = 20_000L) {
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
