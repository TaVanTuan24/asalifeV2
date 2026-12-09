package io.github.tavantuan24.asalife.data.remote

import io.github.tavantuan24.asalife.platform.CompanionContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class ChatDtoMappingTest {
    @Test
    fun context_andReply_roundTrip() {
        val context = CompanionContext(
            displayName = "Bạn",
            coinBalance = 50L,
            equippedAssetKey = "outfit_pajama",
            todaySummary = "Đã hoàn thành: Thức dậy",
        )
        val request = context.toChatRequest("install-0001", "chào")
        assertEquals("install-0001", request.installId)
        assertEquals("chào", request.message)
        assertEquals("Bạn", request.context.displayName)
        assertEquals(50L, request.context.coinBalance)
        assertEquals("outfit_pajama", request.context.equippedAssetKey)
        assertEquals("Đã hoàn thành: Thức dậy", request.context.todaySummary)
        val message = ChatReplyDto(
            id = "id1",
            role = "assistant",
            content = "Chào",
            createdAtEpochMillis = 10L,
        ).toChatMessageOrNull()
        assertEquals("id1", message?.id)
        assertEquals("assistant", message?.role)
        assertEquals("Chào", message?.content)
        assertEquals(10L, message?.createdAtEpochMillis)
    }

    @Test
    fun profileFields_areOmittedWhenUnset_andPresentWhenSet() {
        val json = Json { explicitNulls = false }
        val empty = CompanionContext("Bạn", 1L, "outfit_pajama", "Chưa hoàn thành nhiệm vụ hôm nay.").toDto()
        val emptyJson = json.encodeToString(CompanionContextDto.serializer(), empty)
        assertFalse(emptyJson.contains("gender"))
        assertFalse(emptyJson.contains("ageYears"))
        assertFalse(emptyJson.contains("installId"))
        assertTrue(emptyJson.contains("outfit_pajama"))
        val full = CompanionContext(
            displayName = "Lan",
            coinBalance = 12L,
            equippedAssetKey = "Bộ đồ ngủ",
            todaySummary = "Đã hoàn thành: Thức dậy",
            gender = "FEMALE",
            ageYears = 21,
            occupation = "sinh viên",
            workSchedule = "ca sáng",
            localTimeIso = "2026-11-06T13:00:00+07:00",
        ).toChatRequest("install-0001", "chào")
        val contextJson = json.encodeToString(CompanionContextDto.serializer(), full.context)
        assertEquals("FEMALE", full.context.gender)
        assertEquals(21, full.context.ageYears)
        assertTrue(contextJson.contains("2026-11-06T13:00:00+07:00"))
        assertFalse(contextJson.contains("install"))
        assertEquals("install-0001", full.installId)
    }

    @Test
    fun personality_isTopLevelAndCustomIsTrimmed_andDefaultJsonIsUnchanged() {
        val json = Json { explicitNulls = false }
        val context = CompanionContext("Bạn", 1L, "outfit_pajama", "Hôm nay")
        val defaultRequest = json.encodeToString(context.toChatRequest("install-0001", "chào"))
        assertEquals(
            """{"installId":"install-0001","message":"chào","context":{"displayName":"Bạn","coinBalance":1,"equippedAssetKey":"outfit_pajama","todaySummary":"Hôm nay"}}""",
            defaultRequest,
        )
        val custom = "x".repeat(300)
        val request = context.copy(personality = "CUSTOM", personalityCustom = "  ${custom}x\r\n")
            .toChatRequest("install-0001", "chào")
        assertEquals("CUSTOM", request.personality)
        assertEquals(custom, request.personalityCustom)
        val encoded = json.encodeToString(request)
        assertTrue(encoded.endsWith("\"personality\":\"CUSTOM\",\"personalityCustom\":\"${custom}\"}"))
    }

    @Test
    fun blankReply_isRejected() {
        assertNull(
            ChatReplyDto(id = "id", role = "assistant", content = "  ", createdAtEpochMillis = 1L)
                .toChatMessageOrNull(),
        )
        assertNull(
            ChatReplyDto(id = "id", role = "user", content = "Chào", createdAtEpochMillis = 1L)
                .toChatMessageOrNull(),
        )
    }

    @Test
    fun emotionTag_isKeptWhenKnown() {
        val reply = { tag: String? ->
            Json.decodeFromString(
                ChatReplyDto.serializer(),
                """{"id":"a","role":"assistant","content":"Dạ","createdAtEpochMillis":1${tag?.let { ",\"emotion\":\"$it\"" } ?: ""}}""",
            ).toChatMessageOrNull()?.emotion
        }
        assertEquals(io.github.tavantuan24.asalife.domain.chat.ChatEmotion.AGREE, reply("agree"))
        assertNull(reply("angry"))
        assertNull(reply(null))
    }
}
