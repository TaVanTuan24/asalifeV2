package io.github.tavantuan24.asalife

import android.os.Bundle
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.app.AsaCorner
import io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * Process-death style restore: the activity is destroyed without a configuration change, so its
 * ViewModelStore is cleared, and a new activity starts from the saved bundle only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp8RestoreUiTest {
    @get:Rule val composeRule = createEmptyComposeRule()

    @get:Rule(order = -100)
    val pausedMotion = PausedCharacterMotion()

    private var controller: ActivityController<MainActivity>? = null

    @After fun tearDown() {
        runCatching { controller?.pause()?.stop()?.destroy() }
        ApplicationProvider.getApplicationContext<TestAsaLifeApplication>().deleteDatabaseDir()
    }

    @Test fun savedStateRestore_withNewOwnerAndViewModels_keepsCornerShopAndScroll() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitForTag("open_settings")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForTag("shop_list")
        composeRule.onNodeWithTag("shop_list").performScrollToNode(hasTestTag("item_decor_teddy"))
        composeRule.waitForIdle()
        val offset = scrollOffset()
        assertTrue(offset > 0f, "the list really scrolled")
        val oldStore = controller!!.get().viewModelStore
        val saved = Bundle()
        controller!!.saveInstanceState(saved)
        controller!!.pause().stop().destroy()
        controller = Robolectric.buildActivity(MainActivity::class.java).setup(saved)
        assertNotSame(oldStore, controller!!.get().viewModelStore, "fresh view models, as after process death")
        waitForTag("shop_list")
        assertEquals(1, composeRule.onAllNodesWithTag("shop_list").fetchSemanticsNodes().size, "Cửa hàng stays selected")
        // The new view model reloads the catalogue; once rows exist the list returns to where the user was.
        waitForTag("item_decor_teddy")
        assertEquals(offset, scrollOffset(), 1f)
        val nav = controller!!.get().navController!!
        assertEquals(1, nav.currentBackStack.value.count { it.destination.hasRoute<AsaCorner>() })
    }

    private fun scrollOffset(): Float =
        composeRule.onNodeWithTag("shop_list").fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("missing $tag")
    }
}
