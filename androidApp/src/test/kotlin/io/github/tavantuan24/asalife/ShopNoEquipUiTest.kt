package io.github.tavantuan24.asalife

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.data.local.entity.WalletTransactionEntity
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.util.concurrent.TimeUnit
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class, qualifiers = "w411dp-h1200dp-xxhdpi")
class ShopNoEquipUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runCatching { composeRule.activityRule.scenario.close() }
        app.deleteDatabaseDir()
    }

    @Test
    fun buyWearableAndDecor_shopHasNoEquip_inventoryStillEquips() {
        waitForTag("home_greeting")
        grantCoins(200L)
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        waitForText("Số dư: 250 xu")
        composeRule.onNodeWithTag("buy_accessory_beret").performScrollTo().assertIsEnabled().performClick()
        waitForText("Số dư: 170 xu")
        composeRule.onNodeWithTag("buy_decor_vase").performScrollTo().assertIsEnabled().performClick()
        waitForText("Số dư: 70 xu")
        assertTrue(composeRule.onAllNodesWithTag("equip_accessory_beret").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("equip_decor_vase").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("owned_accessory_beret").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("owned_decor_vase").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Trang bị").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("open_inventory").performScrollTo().performClick()
        waitForTag("equip_accessory_beret")
        composeRule.onNodeWithTag("equip_accessory_beret").performScrollTo().assertIsEnabled().performClick()
        waitForText("Đang mặc")
        composeRule.onNodeWithTag("equip_decor_vase").performScrollTo().assertIsEnabled().performClick()
        waitForText("Đang trang trí")
    }

    private fun grantCoins(amount: Long) {
        val app = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        runBlocking {
            val database = app.ownedContainer.database
            val userId = database.profileDao().findProfile()!!.id
            database.walletDao().insert(
                WalletTransactionEntity(
                    id = "test-grant",
                    userId = userId,
                    type = "GIFT",
                    amountSigned = amount,
                    sourceType = "SYSTEM",
                    sourceId = "shop-no-equip",
                    createdAt = 1_700_000_000_000L,
                    idempotencyKey = "gift:test:shop-no-equip",
                ),
            )
        }
        ShadowLooper.idleMainLooper()
        composeRule.waitForIdle()
    }

    private fun waitForTag(tag: String) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing tag: " + tag)
    }

    private fun waitForText(text: String) {
        val deadline = System.nanoTime() + 20_000_000_000L
        while (System.nanoTime() < deadline) {
            ShadowLooper.idleMainLooper(50, TimeUnit.MILLISECONDS)
            composeRule.waitForIdle()
            if (composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()) return
        }
        error("Missing text: " + text)
    }
}
