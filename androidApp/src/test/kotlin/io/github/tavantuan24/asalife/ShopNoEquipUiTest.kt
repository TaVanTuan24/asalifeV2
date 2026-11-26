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
import io.github.tavantuan24.asalife.fixtures.wp5Buy
import io.github.tavantuan24.asalife.fixtures.wp5CloseDetails
import io.github.tavantuan24.asalife.fixtures.wp5ScrollTo
import io.github.tavantuan24.asalife.fixtures.wp5Balance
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
        waitForTag("open_settings")
        grantCoins(200L)
        composeRule.onNodeWithTag("tab_corner").performClick(); composeRule.onNodeWithTag("corner_shop").performClick()
        composeRule.wp5Balance("Số dư: 250 xu")
        composeRule.wp5Buy("accessory_beret")
        waitForText("Đã thêm vào đồ của mình.")
        composeRule.wp5CloseDetails()
        composeRule.wp5Balance("Số dư: 170 xu")
        composeRule.wp5Buy("decor_vase")
        waitForText("Đã thêm vào đồ của mình.")
        // Shop offers a link to the owned row, never an equip command. The link waits for the inventory
        // flow, which can land after the success message.
        waitForTag("wp5_open_owned")
        composeRule.wp5CloseDetails()
        composeRule.wp5Balance("Số dư: 70 xu")
        assertTrue(composeRule.onAllNodesWithTag("equip_accessory_beret").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("equip_decor_vase").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("owned_accessory_beret").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("owned_decor_vase").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Trang bị").fetchSemanticsNodes().isEmpty())
        composeRule.onNodeWithTag("corner_owned").performClick()
        waitForTag("equip_accessory_beret")
        composeRule.wp5ScrollTo("equip_accessory_beret")
        composeRule.onNodeWithTag("equip_accessory_beret").assertIsEnabled().performClick()
        waitForText("Đang đeo")
        composeRule.wp5ScrollTo("equip_decor_vase")
        composeRule.onNodeWithTag("equip_decor_vase").assertIsEnabled().performClick()
        waitForText("Đang đặt ở bàn · Bình hoa")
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
