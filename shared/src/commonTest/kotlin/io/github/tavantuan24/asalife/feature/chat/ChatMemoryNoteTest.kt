package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.data.remote.ChatContextLoader
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryOp
import io.github.tavantuan24.asalife.domain.chat.ChatSummary
import io.github.tavantuan24.asalife.domain.repository.CHAT_CONSENT_VERSION
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
import io.github.tavantuan24.asalife.domain.repository.ChatPreferences
import io.github.tavantuan24.asalife.domain.repository.MemoryChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.MemoryChatMemoryStore
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ChatMemoryNoteTest {
    private val context = CompanionContext("Bạn", 1L, null, "Hôm nay")
    private val callMe = ChatMemoryOp.Add(ChatMemoryKind.CALL_USER, "anh Tuấn")

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun onlineReplyWithOps_savesAndShowsNote() = runTest {
        val store = MemoryChatMemoryStore(newId = { "mem-1" })
        val viewModel = model(store, success(listOf(callMe)))
        sendOne(viewModel)
        val row = store.list().single()
        assertEquals("anh Tuấn", row.text)
        assertEquals("r1", row.sourceMessageId)
        assertEquals(listOf(ChatMemoryNoteUi(ChatMemoryNote.Saved("mem-1", ChatMemoryKind.CALL_USER, "anh Tuấn"))), viewModel.state.value.memoryNotes["r1"])
    }

    @Test
    fun offlineFallbackNeverAppliesOps() = runTest {
        val store = MemoryChatMemoryStore()
        val gateway = object : CompanionChatGateway {
            override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult =
                ChatResult.OfflineFallback(ChatMessage("f1", "assistant", "Ngoại tuyến", 2L, memory = listOf(callMe)))
        }
        val viewModel = model(store, gateway)
        sendOne(viewModel)
        assertTrue(store.list().isEmpty())
        assertNull(viewModel.state.value.memoryNotes["f1"])
    }

    @Test
    fun undoRemovesTheMemory_andMarksTheNoteUndone() = runTest {
        val store = MemoryChatMemoryStore(newId = { "mem-1" })
        val viewModel = model(store, success(listOf(callMe)))
        sendOne(viewModel)
        viewModel.undoMemory("r1", "mem-1")
        advanceUntilIdle()
        assertTrue(store.list().isEmpty())
        assertTrue(viewModel.state.value.memoryNotes["r1"]!!.single().undone)
    }

    @Test
    fun undoAfterEditInSettings_keepsTheEdit() = runTest {
        val store = MemoryChatMemoryStore(newId = { "mem-1" })
        val viewModel = model(store, success(listOf(callMe)))
        sendOne(viewModel)
        store.edit("mem-1", "Tuấn", 50L)
        viewModel.undoMemory("r1", "mem-1")
        advanceUntilIdle()
        assertEquals("Tuấn", store.list().single().text)
        val note = viewModel.state.value.memoryNotes["r1"]!!.single()
        assertFalse(note.undone)
        assertTrue(note.changed, "Bỏ was refused, so the note says the memory changed and drops its button")
    }

    @Test
    fun notesComeBackAfterReopen() = runTest {
        val store = MemoryChatMemoryStore(newId = { "mem-1" })
        val history = onlineHistory()
        sendOne(model(store, success(listOf(callMe)), history))
        val reopened = model(store, success(emptyList()), history)
        advanceUntilIdle()
        assertEquals(
            listOf(ChatMemoryNoteUi(ChatMemoryNote.Saved("mem-1", ChatMemoryKind.CALL_USER, "anh Tuấn"))),
            reopened.state.value.memoryNotes["r1"],
        )
    }

    @Test
    fun deleteHistoryClearsSummaryKeepsMemories() = runTest {
        val store = MemoryChatMemoryStore(newId = { "mem-1" })
        val viewModel = model(store, success(listOf(callMe)))
        sendOne(viewModel)
        store.saveSummary(null, ChatSummary("tóm tắt", 1L, "u"), emptyList(), 1L)
        viewModel.deleteHistory()
        advanceUntilIdle()
        assertNull(store.summary())
        assertEquals(1, store.list().size)
        assertTrue(viewModel.state.value.memoryNotes.isEmpty())
    }

    @Test
    fun retriedReplyAppliesOpsOnce() = runTest {
        var applies = 0
        val inner = MemoryChatMemoryStore(newId = { "mem-1" })
        val store = object : ChatMemoryStore by inner {
            override suspend fun apply(ops: List<ChatMemoryOp>, sourceMessageId: String?, now: Long): List<ChatMemoryNote> {
                applies += 1
                return inner.apply(ops, sourceMessageId, now)
            }
        }
        var calls = 0
        val gateway = object : CompanionChatGateway {
            override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                calls += 1
                return if (calls == 1) {
                    ChatResult.OfflineFallback(ChatMessage("f1", "assistant", "Ngoại tuyến", 2L, memory = listOf(callMe)))
                } else {
                    ChatResult.Success(ChatMessage("r2", "assistant", "Dạ", 3L, memory = listOf(callMe)))
                }
            }
        }
        val viewModel = model(store, gateway)
        sendOne(viewModel)
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(2, calls)
        assertEquals(1, applies)
        assertEquals("anh Tuấn", inner.list().single().text)
    }

    private suspend fun onlineHistory() = MemoryChatHistoryStore(newId = { "install-0001" }).apply {
        setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
    }

    private fun success(ops: List<ChatMemoryOp>) = object : CompanionChatGateway {
        var replies = 0

        override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
            replies += 1
            return ChatResult.Success(ChatMessage("r$replies", "assistant", "Dạ", 2L, memory = ops))
        }
    }

    private suspend fun TestScope.model(
        store: ChatMemoryStore,
        gateway: CompanionChatGateway,
        history: MemoryChatHistoryStore? = null,
    ): ChatViewModel {
        var next = 0
        val viewModel = ChatViewModel(
            history = history ?: onlineHistory(),
            contextLoader = ChatContextLoader { context },
            gateway = gateway,
            speech = object : SpeechEngine {
                override suspend fun speak(text: String): SpeechResult = SpeechResult.Success
                override fun stop() = Unit
            },
            deleteRemote = { true },
            onlineAvailable = true,
            ids = { "u" + next++ },
            clock = { 10L },
            memory = store,
        )
        advanceUntilIdle()
        return viewModel
    }

    private fun TestScope.sendOne(viewModel: ChatViewModel) {
        viewModel.onDraftChange("gọi mình là anh Tuấn nha")
        viewModel.send()
        advanceUntilIdle()
    }
}
