package io.github.tavantuan24.asalife.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ScriptedCompanionChatGatewayTest {
    private val context = CompanionContext(
        displayName = "Lan",
        coinBalance = 80L,
        equippedAssetKey = "pajama",
        todaySummary = "Chưa hoàn thành nhiệm vụ hôm nay.",
    )

    @Test
    fun mentionsCoinsAndDoesNotClaimActions() = runTest {
        val gateway = ScriptedCompanionChatGateway(ids = { "script-1" }, clock = { 42L })
        val result = gateway.reply(
            messages = listOf(ChatMessage("u1", "user", "nhiệm vụ hôm nay thế nào", 1L)),
            context = context,
        )
        val message = (result as ChatResult.Success).message
        assertEquals("script-1", message.id)
        assertEquals("assistant", message.role)
        assertTrue(message.content.contains("80 Asa Coin"))
        assertTrue(message.content.contains("không đánh dấu nhiệm vụ"))
        assertTrue(message.content.contains("pajama"))
        val lower = message.content.lowercase()
        assertFalse(lower.contains("mình đã hoàn thành"))
        assertFalse(lower.contains("đã cộng xu"))
        assertFalse(lower.contains("mình đã xác minh"))
    }
}
