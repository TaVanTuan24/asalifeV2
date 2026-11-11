package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.data.remote.ChatContextLoader
import io.github.tavantuan24.asalife.domain.repository.AutoReadOnByDefault
import io.github.tavantuan24.asalife.domain.repository.ChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.MemoryChatHistoryStore
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val context = CompanionContext("Bạn", 15L, null, "Chưa hoàn thành nhiệm vụ hôm nay.")

    @Test
    fun firstSend_asksPrivacyBeforeCallingGateway() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            val viewModel = model(history, gateway)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertTrue(viewModel.state.value.privacyPrompt)
            assertTrue(viewModel.state.value.lines.isEmpty())
            viewModel.acceptPrivacy()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertFalse(viewModel.state.value.privacyPrompt)
            assertEquals(listOf("user", "assistant"), viewModel.state.value.lines.map { it.role })
            assertTrue(history.privacyAccepted())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun acceptedSend_showsOfflineWhenGatewayFails() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setPrivacyAccepted(true)
            val gateway = CountingGateway(ChatResult.Failure("down"))
            val viewModel = model(history, gateway)
            advanceUntilIdle()
            viewModel.onDraftChange("nhiệm vụ")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(ChatNotice.OFFLINE, viewModel.state.value.notice)
            val reply = viewModel.state.value.lines.last()
            assertEquals("assistant", reply.role)
            assertTrue(reply.content.contains("15 Asa Coin"))
            assertTrue(reply.content.contains("không đánh dấu nhiệm vụ"))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun setAutoRead_persists() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            val viewModel = model(history, CountingGateway(ChatResult.Failure("down")))
            advanceUntilIdle()
            viewModel.setAutoRead(true)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.autoRead)
            assertTrue(history.autoRead())
            viewModel.setAutoRead(false)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.autoRead)
            assertFalse(history.autoRead())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun reply_isReadAloudWithoutTappingTheSpeaker() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setPrivacyAccepted(true)
            history.setAutoRead(true)
            val speech = RecordingSpeech()
            val reply = ChatMessage("a1", "assistant", "Chào bạn! Hôm nay thế nào?", 2L)
            val viewModel = model(history, CountingGateway(ChatResult.Success(reply)), speech = speech)
            advanceUntilIdle()
            viewModel.onDraftChange("chào Asa")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(listOf("Chào bạn! Hôm nay thế nào?"), speech.spoken)
            // The speaker button still replays the same reply.
            viewModel.speak("a1")
            advanceUntilIdle()
            assertEquals(2, speech.spoken.size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun newMessageInterruptsSpeech_andAStopKeepsALateReplyQuiet() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setPrivacyAccepted(true)
            history.setAutoRead(true)
            val speech = RecordingSpeech()
            val gate = CompletableDeferred<Unit>()
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    gate.await()
                    return ChatResult.Success(ChatMessage("a2", "assistant", "trả lời muộn", 3L))
                }
            }
            val viewModel = model(history, gateway, speech = speech)
            advanceUntilIdle()
            viewModel.onDraftChange("câu hỏi")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(1, speech.stops)
            viewModel.stopSpeech()
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals("trả lời muộn", viewModel.state.value.lines.last().content)
            assertTrue(speech.spoken.isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun autoReadTurnsOnOnceForOldInstalls_thenKeepsTheUsersChoice() = runTest {
        val memory = MemoryChatHistoryStore(newId = { "install-0001" })
        var applied = false
        val store = AutoReadOnByDefault(memory, applied = { applied }, markApplied = { applied = true })
        assertTrue(store.autoRead())
        store.setAutoRead(false)
        assertFalse(store.autoRead())
        assertFalse(AutoReadOnByDefault(memory, applied = { applied }, markApplied = {}).autoRead())
    }

    @Test
    fun deleteHistory_clearsLocalAndSurfacesRemoteFailure() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setPrivacyAccepted(true)
            val viewModel = model(history, CountingGateway(ChatResult.Failure("down")), deleteRemote = { false })
            advanceUntilIdle()
            viewModel.onDraftChange("hi")
            viewModel.send()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.lines.isNotEmpty())
            viewModel.deleteHistory()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.lines.isEmpty())
            assertTrue(history.lines().isEmpty())
            assertEquals(ChatNotice.DELETE_FAILED, viewModel.state.value.notice)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun setAutoRead_rollsBackWhenSaveFails() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = object : ChatHistoryStore by MemoryChatHistoryStore(newId = { "install-0001" }) {
                override suspend fun setAutoRead(enabled: Boolean) {
                    error("disk")
                }
            }
            val viewModel = model(history, CountingGateway(ChatResult.Failure("down")))
            advanceUntilIdle()
            viewModel.setAutoRead(true)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.autoRead)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun deleteHistory_cancelsInFlightSend() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setPrivacyAccepted(true)
            val gate = CompletableDeferred<Unit>()
            var replied = false
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    gate.await()
                    replied = true
                    return ChatResult.Success(ChatMessage("late", "assistant", "too late", 3L))
                }
            }
            val viewModel = model(history, gateway)
            advanceUntilIdle()
            viewModel.onDraftChange("hi")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(listOf("user"), viewModel.state.value.lines.map { it.role })
            viewModel.deleteHistory()
            advanceUntilIdle()
            gate.complete(Unit)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.lines.isEmpty())
            assertTrue(history.lines().isEmpty())
            assertFalse(replied)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun nudgeDraft_fillsABlankComposer_andLeavesTypedText() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val viewModel = model(MemoryChatHistoryStore(newId = { "install-0001" }), CountingGateway(ChatResult.Failure("down")))
            advanceUntilIdle()
            viewModel.applyNudgeDraft("Trưa nay mình ăn …, kể với Asa nhé.")
            assertEquals("Trưa nay mình ăn …, kể với Asa nhé.", viewModel.state.value.draft)
            viewModel.onDraftChange("đang gõ")
            viewModel.applyNudgeDraft("Hôm nay của mình …")
            assertEquals("đang gõ", viewModel.state.value.draft)
            viewModel.applyNudgeDraft(null)
            assertEquals("đang gõ", viewModel.state.value.draft)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun model(
        history: ChatHistoryStore,
        gateway: CompanionChatGateway,
        deleteRemote: suspend (String) -> Boolean = { true },
        speech: SpeechEngine = object : SpeechEngine {
            override suspend fun speak(text: String): SpeechResult = SpeechResult.Success
            override fun stop() = Unit
        },
    ): ChatViewModel {
        var next = 0
        return ChatViewModel(
            history = history,
            contextLoader = ChatContextLoader { context },
            gateway = gateway,
            speech = speech,
            deleteRemote = deleteRemote,
            ids = {
                next += 1
                "id-$next"
            },
            clock = { 10L },
        )
    }
}

private class CountingGateway(
    private val result: ChatResult,
) : CompanionChatGateway {
    var calls: Int = 0

    override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
        calls += 1
        return result
    }
}

private class RecordingSpeech : SpeechEngine {
    val spoken = ArrayList<String>()
    var stops = 0

    override suspend fun speak(text: String): SpeechResult {
        spoken += text
        return SpeechResult.Success
    }

    override fun stop() {
        stops += 1
    }
}
