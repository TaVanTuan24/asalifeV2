package io.github.tavantuan24.asalife.fixtures

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import java.util.concurrent.TimeUnit
import org.robolectric.shadows.ShadowLooper

/**
 * Android performClick injects a touch at the node center. The welcome column
 * is scrollable, so that touch can miss while the row is still settling.
 * A disabled Material button still exposes OnClick, so wait until the control
 * is enabled and then invoke the click action instead of a coordinate touch.
 */
internal fun ComposeContentTestRule.clickWhenReady(tag: String) {
    val deadline = System.nanoTime() + 15_000_000_000L
    while (System.nanoTime() < deadline) {
        ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
        waitForIdle()
        val ready = onAllNodesWithTag(tag).fetchSemanticsNodes().any {
            it.config.contains(SemanticsActions.OnClick) &&
                !it.config.contains(SemanticsProperties.Disabled)
        }
        if (!ready) continue
        onNodeWithTag(tag).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        return
    }
    error("Missing enabled action $tag")
}
