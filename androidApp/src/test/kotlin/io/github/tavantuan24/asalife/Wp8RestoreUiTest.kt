package io.github.tavantuan24.asalife

import android.os.Bundle
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.swipeUp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.test.core.app.ApplicationProvider
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.tavantuan24.asalife.app.AsaCorner
import io.github.tavantuan24.asalife.fixtures.HostSqliteDriver
import io.github.tavantuan24.asalife.fixtures.PausedCharacterMotion
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import io.github.tavantuan24.asalife.di.AndroidAppContainer
import io.github.tavantuan24.asalife.platform.NoOpNudgeScheduler
import java.util.concurrent.TimeUnit
import java.io.File
import java.nio.file.Files
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * Process-death style restore: the activity is destroyed without a configuration change, so its
 * ViewModelStore is cleared, and a new activity starts from the saved bundle only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = HeldCatalogApplication::class, qualifiers = "w411dp-h891dp-xxhdpi")
class Wp8RestoreUiTest {
    @get:Rule val composeRule = createEmptyComposeRule()

    @get:Rule(order = -100)
    val pausedMotion = PausedCharacterMotion()

    private var controller: ActivityController<MainActivity>? = null

    @After fun tearDown() {
        CatalogHold.release()
        RuntimeEnvironment.setQualifiers("w411dp-h891dp-xxhdpi")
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
        assertEquals(1, composeRule.onAllNodesWithTag("shop_list").fetchSemanticsNodes().size, "Mua đồ stays selected")
        // The new view model reloads the catalogue; once rows exist the list returns to where the user was.
        waitForTag("item_decor_teddy")
        assertEquals(offset, scrollOffset(), 1f)
        val nav = controller!!.get().navController!!
        assertEquals(1, nav.currentBackStack.value.count { it.destination.hasRoute<AsaCorner>() })
    }

    @Test fun slowCatalogRestore_keepsSavedIndexAndOffset() {
        val offset = openScrolledShop()
        val preserved = scrollRaw()
        assertTrue(preserved != null && !preserved.startsWith("0,"), "saved a nonzero position")
        val saved = Bundle()
        controller!!.saveInstanceState(saved)
        val oldStore = controller!!.get().viewModelStore
        CatalogHold.hold()
        controller!!.pause().stop().destroy()
        val clock = composeRule.mainClock
        clock.autoAdvance = false
        try {
            controller = Robolectric.buildActivity(MainActivity::class.java).setup(saved)
            assertNotSame(oldStore, controller!!.get().viewModelStore)
            awaitLoadingShop()
            // The old five-second give-up lives on the compose clock, not the Robolectric looper.
            clock.advanceTimeBy(6_000)
            ShadowLooper.idleMainLooper()
            clock.advanceTimeByFrame()
            assertEquals(preserved, scrollRaw(), "a load past five seconds must not replace the saved scroll")
        } finally {
            clock.autoAdvance = true
        }
        CatalogHold.release()
        waitForTag("item_decor_teddy")
        assertEquals(offset, scrollOffset(), 1f)
    }

    @Test fun restoredDetails_returnsFocusWhenTheRowIsComposed() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitForTag("open_settings")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        // The first catalog row: an empty or loading list has nothing to scroll to.
        waitForTag("item_accessory_beret")
        composeRule.onNodeWithTag("shop_list").performScrollToNode(hasTestTag("view_food_bento"))
        composeRule.onNodeWithTag("view_food_bento").performClick()
        waitForTag("wp5_detail_close")
        val saved = Bundle()
        controller!!.saveInstanceState(saved)
        val oldStore = controller!!.get().viewModelStore
        CatalogHold.hold()
        controller!!.pause().stop().destroy()
        controller = Robolectric.buildActivity(MainActivity::class.java).setup(saved)
        assertNotSame(oldStore, controller!!.get().viewModelStore, "fresh owner")
        waitForTag("wp5_detail_close")
        composeRule.onNodeWithTag("wp5_detail_close").performClick()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithTag("view_food_bento").fetchSemanticsNodes().isEmpty(),
            "the item row is not composed while the catalogue is held",
        )
        CatalogHold.release()
        waitForFocused("view_food_bento")
    }

    @Test fun userScrollDuringRestore_winsWithoutLaterJump() {
        val offset = openScrolledShop()
        val preserved = scrollRaw()
        val saved = Bundle()
        controller!!.saveInstanceState(saved)
        CatalogHold.hold()
        controller!!.pause().stop().destroy()
        RuntimeEnvironment.setQualifiers("w411dp-h420dp-xxhdpi")
        controller = Robolectric.buildActivity(MainActivity::class.java).setup(saved)
        waitForTag("shop_list")
        composeRule.onNodeWithTag("shop_list").performTouchInput {
            swipeUp(startY = height * 0.85f, endY = height * 0.15f, durationMillis = 80)
        }
        composeRule.waitForIdle()
        ShadowLooper.idleMainLooper(6, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        assertNotEquals(preserved, scrollRaw(), "the user's scroll replaces the pending target")
        CatalogHold.release()
        waitForTag("corner_shop")
        composeRule.waitForIdle()
        val after = scrollOffset()
        assertTrue(kotlin.math.abs(after - offset) > 1f, "restore jumped back to the saved offset")
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        assertEquals(after, scrollOffset(), 1f)
    }

    @Test fun shorterSettledCatalog_clampsRestoredPositionOnce() {
        openScrolledShop()
        composeRule.onNodeWithTag("shop_list").performScrollToNode(hasTestTag("corner_title"))
        composeRule.waitForIdle()
        assertEquals(0f, scrollOffset(), 1f)
        // The list saver is back at the top, so the restored target is this handle value.
        controller!!.get().navController!!.getBackStackEntry<AsaCorner>().savedStateHandle[SCROLL_KEY] = "40,80"
        val saved = Bundle()
        controller!!.saveInstanceState(saved)
        CatalogHold.hold()
        shortenCatalog()
        controller!!.pause().stop().destroy()
        controller = Robolectric.buildActivity(MainActivity::class.java).setup(saved)
        ShadowLooper.idleMainLooper(6, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        assertEquals("40,80", scrollRaw(), "the pending index stays put while the short catalog is still loading")
        CatalogHold.release()
        waitForScroll { raw -> raw != null && raw != "40,80" }
        val clamped = scrollRaw()!!
        val index = clamped.substringBefore(',').toInt()
        assertTrue(index < 40, "clamped once")
        val at = scrollOffset()
        ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS)
        composeRule.waitForIdle()
        assertEquals(clamped, scrollRaw())
        assertEquals(at, scrollOffset(), 1f)
    }

    private fun openScrolledShop(): Float {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        waitForTag("open_settings")
        composeRule.onNodeWithTag("tab_corner").performClick()
        composeRule.onNodeWithTag("corner_shop").performClick()
        waitForTag("item_accessory_beret")
        composeRule.onNodeWithTag("shop_list").performScrollToNode(hasTestTag("item_decor_teddy"))
        composeRule.waitForIdle()
        val offset = scrollOffset()
        assertTrue(offset > 0f, "the list really scrolled")
        return offset
    }

    private fun scrollRaw(): String? =
        controller!!.get().navController!!.getBackStackEntry<AsaCorner>().savedStateHandle.get<String>(SCROLL_KEY)

    private fun waitForScroll(match: (String?) -> Boolean) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (match(scrollRaw())) return
        }
        error("scroll stayed " + scrollRaw())
    }

    private fun shortenCatalog() {
        val file = ApplicationProvider.getApplicationContext<HeldCatalogApplication>().databaseFile()
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        try {
            connection.execSQL("DELETE FROM inventory_entries")
            connection.execSQL("UPDATE shop_items SET enabled = 0")
        } finally {
            connection.close()
        }
    }

    private fun scrollOffset(): Float =
        composeRule.onNodeWithTag("shop_list").fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    /** Frame steps only, so a five-second compose delay cannot expire while we wait for loading. */
    private fun awaitLoadingShop() {
        val deadline = System.nanoTime() + 15_000_000_000L
        var frames = 0
        while (System.nanoTime() < deadline && frames < 180) {
            ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS)
            composeRule.mainClock.advanceTimeByFrame()
            frames++
            val loading = composeRule.onAllNodesWithText("Đang đọc đồ trên máy…").fetchSemanticsNodes().isNotEmpty()
            val list = composeRule.onAllNodesWithTag("shop_list").fetchSemanticsNodes().isNotEmpty()
            if (loading && list) {
                check(frames * 16 < 5_000) { "loading composition already used $frames frames" }
                return
            }
        }
        error("restored corner did not show the loading list")
    }

    private fun waitForFocused(tag: String) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            val focused = composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().any { node ->
                SemanticsProperties.Focused in node.config && node.config[SemanticsProperties.Focused]
            }
            if (focused) return
        }
        error("focus did not return to $tag")
    }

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

/**
 * Parks Room queries so a restored Corner can sit on the loading list for longer than the old
 * five-second give-up. [CatalogHold.release] lets the catalog through.
 */
class HeldCatalogApplication : TestAsaLifeApplication() {
    override fun createContainer(): AndroidAppContainer {
        CatalogHold.release()
        val dir = databaseDir ?: Files.createTempDirectory("asalife-held-catalog").toFile().also { databaseDir = it }
        val container = AndroidAppContainer(
            context = this,
            databaseFile = File(dir, "asalife.db"),
            timeEnvironment = controlledTime,
            queryContext = CatalogHold.dispatcher,
            scheduler = NoOpNudgeScheduler,
            driver = HostSqliteDriver(),
        )
        runBlocking {
            val profile = container.profileRepository.initialize()
            container.database.profileDao().updateDetails(
                id = profile.id,
                displayName = profile.displayName,
                gender = "FEMALE",
                ageYears = 21,
                occupation = "sinh viên",
                workSchedule = profile.workSchedule,
                nameProvided = true,
            )
            container.database.settingsDao().setOnboardingComplete(profile.id, true)
            container.database.settingsDao().setProfileIncomplete(profile.id, false)
        }
        return container
    }

    fun databaseFile(): File = File(databaseDir!!, "asalife.db")
}

object CatalogHold {
    private val lock = Any()
    private val pending = ArrayDeque<Runnable>()
    private var held = false

    fun hold() {
        synchronized(lock) { held = true }
    }

    fun release() {
        val queued = ArrayList<Runnable>()
        synchronized(lock) {
            held = false
            while (pending.isNotEmpty()) queued.add(pending.removeFirst())
        }
        queued.forEach { block -> Dispatchers.IO.dispatch(EmptyCoroutineContext, block) }
    }

    val dispatcher: CoroutineDispatcher = object : CoroutineDispatcher() {
        override fun isDispatchNeeded(context: CoroutineContext): Boolean = true

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            val runNow = synchronized(lock) {
                if (held) {
                    pending.add(block)
                    false
                } else {
                    true
                }
            }
            if (runNow) Dispatchers.IO.dispatch(context, block)
        }
    }
}

private const val SCROLL_KEY = "wp8.corner.scroll.Shop_ALL"
