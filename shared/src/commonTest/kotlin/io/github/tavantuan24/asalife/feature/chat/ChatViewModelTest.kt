package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.domain.chat.ChatContextLoader
import io.github.tavantuan24.asalife.data.remote.BackendChatGateway
import io.github.tavantuan24.asalife.data.remote.installChatDefaults
import io.github.tavantuan24.asalife.domain.repository.CHAT_CONSENT_VERSION
import io.github.tavantuan24.asalife.domain.repository.ChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.ChatPreferences
import io.github.tavantuan24.asalife.domain.repository.MemoryChatHistoryStore
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.ScriptedCompanionChatGateway
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val context = CompanionContext("Bạn", 15L, null, "Chưa hoàn thành nhiệm vụ hôm nay.")

    @Test
    fun send_alwaysGoesToTheServer() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            // No stored opt-in at all: chat is online anyway.
            val viewModel = model(MemoryChatHistoryStore(newId = { "install-0001" }), gateway)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(listOf("chào", "online"), viewModel.state.value.lines.map { it.content })
            assertEquals(null, viewModel.state.value.notice)
            assertFalse(viewModel.state.value.canRetry)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun report_sendsReplyThenHidesIt() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            val sent = mutableListOf<String>()
            val viewModel = model(history, CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "câu xấu", 2L))), reportRemote = { sent += it; true })
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            viewModel.report("a1")
            advanceUntilIdle()
            assertEquals(listOf("câu xấu"), sent)
            assertEquals("", viewModel.state.value.lines.single { it.id == "a1" }.content)
            assertEquals("", history.lines().single { it.id == "a1" }.content)
            assertEquals(ChatNotice.REPORTED, viewModel.state.value.notice)
            // A hidden line cannot be reported again.
            viewModel.report("a1")
            advanceUntilIdle()
            assertEquals(1, sent.size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun report_failureKeepsTheReply() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            val viewModel = model(history, CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "câu xấu", 2L))), reportRemote = { false })
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            viewModel.report("a1")
            advanceUntilIdle()
            assertEquals("câu xấu", history.lines().single { it.id == "a1" }.content)
            assertEquals(ChatNotice.REPORT_FAILED, viewModel.state.value.notice)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedReply_offersRetryWithoutOfflineText() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            // A server error, and the gateway's own on-device fallback text, both count as not sent.
            for (result in listOf<ChatResult>(
                ChatResult.Failure("down"),
                ChatResult.OfflineFallback(ChatMessage("f1", "assistant", "câu có sẵn", 2L)),
            )) {
                val history = MemoryChatHistoryStore()
                val viewModel = model(history, CountingGateway(result))
                advanceUntilIdle()
                viewModel.onDraftChange("nhiệm vụ")
                viewModel.send()
                advanceUntilIdle()
                assertEquals(listOf("user"), viewModel.state.value.lines.map { it.role })
                assertEquals(listOf("user"), history.lines().map { it.role })
                assertEquals(ChatNotice.SEND_FAILED, viewModel.state.value.notice)
                assertTrue(viewModel.state.value.canRetry)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun noServer_everySendFailsWithRetry() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(MemoryChatHistoryStore(), gateway, onlineAvailable = false)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals(ChatNotice.SEND_FAILED, viewModel.state.value.notice)
            assertTrue(viewModel.state.value.canRetry)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun draftStaysEditableWhileSending_secondSendIgnored() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val hold = CompletableDeferred<ChatResult>()
            val history = MemoryChatHistoryStore()
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val gateway = object : CompanionChatGateway {
                var calls = 0
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    calls += 1
                    return hold.await()
                }
            }
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("một")
            viewModel.send()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.sending)
            viewModel.onDraftChange("hai")
            viewModel.send()
            advanceUntilIdle()
            assertEquals("hai", viewModel.state.value.draft)
            assertEquals(1, gateway.calls)
            hold.complete(ChatResult.Success(ChatMessage("a1", "assistant", "ok", 2L)))
            advanceUntilIdle()
            assertEquals("hai", viewModel.state.value.draft)
            assertEquals(listOf("một"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onlineFailureRetry_keepsOneUserLine() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore()
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val failing = CountingGateway(ChatResult.Failure("down"))
            val viewModel = model(history, failing, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.canRetry)
            assertEquals(ChatNotice.SEND_FAILED, viewModel.state.value.notice)
            viewModel.retry()
            advanceUntilIdle()
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(1, viewModel.state.value.lines.count { it.role == "user" })
            assertEquals(1, history.lines().count { it.role == "user" })
            assertEquals(3, failing.calls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun deleteHistory_reportsScopedOutcome() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var remoteCalls = 0
            // A build without a chat server never sent anything, so only the phone's copy is deleted.
            val offline = model(MemoryChatHistoryStore(), CountingGateway(ChatResult.Failure("x")), onlineAvailable = false, deleteRemote = {
                remoteCalls += 1
                false
            })
            advanceUntilIdle()
            offline.deleteHistory()
            advanceUntilIdle()
            assertEquals(ChatDeleteOutcome.LOCAL_ONLY, offline.state.value.deleteOutcome)
            assertEquals(0, remoteCalls)
            assertEquals(null, offline.state.value.notice)

            val consented = MemoryChatHistoryStore()
            consented.setChatPreferences(ChatPreferences(online = false, consentVersion = CHAT_CONSENT_VERSION))
            val both = model(consented, CountingGateway(ChatResult.Failure("x")), onlineAvailable = true, deleteRemote = { true })
            advanceUntilIdle()
            both.deleteHistory()
            advanceUntilIdle()
            assertEquals(ChatDeleteOutcome.LOCAL_AND_REMOTE, both.state.value.deleteOutcome)
            both.consumeDeleteOutcome()
            assertEquals(null, both.state.value.deleteOutcome)

            val failing = model(consented, CountingGateway(ChatResult.Failure("x")), onlineAvailable = true, deleteRemote = { error("network") })
            advanceUntilIdle()
            failing.deleteHistory()
            advanceUntilIdle()
            assertEquals(ChatDeleteOutcome.REMOTE_FAILED, failing.state.value.deleteOutcome)
            assertEquals(ChatNotice.DELETE_FAILED, failing.state.value.notice)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun deleteHistory_stopsSpeechAndRunningTurn() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var stops = 0
            val hold = CompletableDeferred<ChatResult>()
            val history = MemoryChatHistoryStore()
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult = hold.await()
            }
            val viewModel = model(history, gateway, onlineAvailable = true, onStop = { stops += 1 })
            advanceUntilIdle()
            viewModel.onDraftChange("đang chờ")
            viewModel.send()
            advanceUntilIdle()
            viewModel.deleteHistory()
            advanceUntilIdle()
            hold.complete(ChatResult.Success(ChatMessage("late", "assistant", "muộn", 3L)))
            advanceUntilIdle()
            assertTrue(stops >= 1)
            assertFalse(viewModel.state.value.sending)
            assertTrue(viewModel.state.value.lines.isEmpty())
            assertTrue(history.lines().isEmpty())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun context_omitsProfileFieldsUnlessShared() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val seen = mutableListOf<CompanionContext>()
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    seen += context
                    return ChatResult.Success(ChatMessage("a${seen.size}", "assistant", "ok", 2L))
                }
            }
            val history = MemoryChatHistoryStore()
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val full = context.copy(gender = "FEMALE", ageYears = 21, occupation = "sinh viên", workSchedule = "ca sáng")
            val viewModel = model(history, gateway, onlineAvailable = true, loaded = full)
            advanceUntilIdle()
            viewModel.onDraftChange("một")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(null, seen.last().gender)
            assertEquals(null, seen.last().ageYears)
            assertEquals(null, seen.last().occupation)
            assertEquals(null, seen.last().workSchedule)
            assertEquals("Bạn", seen.last().displayName)
            viewModel.setShareProfile(true)
            advanceUntilIdle()
            viewModel.onDraftChange("hai")
            viewModel.send()
            advanceUntilIdle()
            assertEquals("FEMALE", seen.last().gender)
            assertEquals(21, seen.last().ageYears)
            assertTrue(history.chatPreferences().shareProfile)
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
            val replies = CountingGateway(ChatResult.Success(reply))
            val viewModel = model(history, replies, speech = speech)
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
    fun deleteHistory_clearsLocalAndSurfacesRemoteFailure() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val viewModel = model(history, CountingGateway(ChatResult.Failure("down")), deleteRemote = { false }, onlineAvailable = true)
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
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val gate = CompletableDeferred<Unit>()
            var replied = false
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    gate.await()
                    replied = true
                    return ChatResult.Success(ChatMessage("late", "assistant", "too late", 3L))
                }
            }
            val viewModel = model(history, gateway, onlineAvailable = true)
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

    @Test
    fun preferenceLoad_doesNotOverwriteLaterIntent() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            val release = CompletableDeferred<Unit>()
            val history = object : ChatHistoryStore by memory {
                override suspend fun chatPreferences(): ChatPreferences {
                    release.await()
                    return ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true)
                }

                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    memory.setChatPreferences(preferences)
                }
            }
            val viewModel = model(history, CountingGateway(ChatResult.Failure("x")), onlineAvailable = true)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.LOADING, viewModel.state.value.preferencesStatus)
            viewModel.setShareProfile(false)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.LOADING, viewModel.state.value.preferencesStatus)
            release.complete(Unit)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.SAVED, viewModel.state.value.preferencesStatus)
            assertFalse(viewModel.state.value.shareProfile)
            val stored = memory.chatPreferences()
            assertFalse(stored.shareProfile)
            assertEquals(CHAT_CONSENT_VERSION, stored.consentVersion)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun preferenceWrites_keepTheLatestShareChoice() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            val gates = ArrayDeque<CompletableDeferred<Unit>>()
            val history = object : ChatHistoryStore by memory {
                override suspend fun chatPreferences(): ChatPreferences = memory.chatPreferences()

                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    val gate = CompletableDeferred<Unit>()
                    gates += gate
                    gate.await()
                    memory.setChatPreferences(preferences)
                }
            }
            val viewModel = model(history, CountingGateway(ChatResult.Failure("x")))
            advanceUntilIdle()
            viewModel.setShareProfile(true)
            advanceUntilIdle()
            // A second choice while the first write is held waits for it, then writes once more.
            viewModel.setShareProfile(false)
            advanceUntilIdle()
            assertEquals(1, gates.size)
            gates.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertEquals(1, gates.size)
            gates.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertFalse(memory.chatPreferences().shareProfile)
            assertFalse(viewModel.state.value.shareProfile)
            assertEquals(ChatPreferencesStatus.SAVED, viewModel.state.value.preferencesStatus)
        } finally {
            Dispatchers.resetMain()
        }
    }
    @Test
    fun failedPrivacyOptOut_isVisibleAndKeepsSendingConservative() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            val stored = ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true)
            memory.setChatPreferences(stored)
            var failWrites = true
            val history = object : ChatHistoryStore by memory {
                override suspend fun chatPreferences(): ChatPreferences = memory.chatPreferences()

                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    if (failWrites) error("disk")
                    memory.setChatPreferences(preferences)
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.setShareProfile(false)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.UNSAVED, viewModel.state.value.preferencesStatus)
            assertFalse(viewModel.state.value.shareProfile)
            assertEquals(stored, memory.chatPreferences())
            // The unsaved opt-out already holds: the send goes out without the optional profile.
            viewModel.onDraftChange("xin chào")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(listOf("user", "assistant"), viewModel.state.value.lines.map { it.role })
            val restored = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.SAVED, restored.state.value.preferencesStatus)
            assertTrue(restored.state.value.shareProfile)
            assertEquals(stored, memory.chatPreferences())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun profileOptOutBeforeDispatch_omitsOptionalFields() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true))
            val writeGate = CompletableDeferred<Unit>()
            val history = object : ChatHistoryStore by memory {
                override suspend fun chatPreferences(): ChatPreferences = memory.chatPreferences()

                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    writeGate.await()
                    memory.setChatPreferences(preferences)
                }
            }
            val loads = ArrayDeque<CompletableDeferred<Unit>>()
            val full = context.copy(gender = "FEMALE", ageYears = 21, occupation = "sinh viên", workSchedule = "ca sáng")
            val seen = mutableListOf<CompanionContext>()
            var calls = 0
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    calls += 1
                    seen += context
                    return ChatResult.Success(ChatMessage("a$calls", "assistant", "ok", 2L))
                }
            }
            val viewModel = model(
                history,
                gateway,
                onlineAvailable = true,
                contextLoader = ChatContextLoader {
                    val gate = CompletableDeferred<Unit>()
                    loads += gate
                    gate.await()
                    full
                },
            )
            advanceUntilIdle()
            viewModel.onDraftChange("một")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(1, loads.size)
            viewModel.setShareProfile(false)
            advanceUntilIdle()
            loads.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertEquals(1, calls)
            assertEquals(null, seen.last().gender)
            assertEquals(null, seen.last().ageYears)
            assertEquals(null, seen.last().occupation)
            assertEquals(null, seen.last().workSchedule)
            assertEquals("Bạn", seen.last().displayName)
            writeGate.complete(Unit)
            advanceUntilIdle()
            assertFalse(memory.chatPreferences().shareProfile)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedReenable_keepsLastSuccessfulShareChoice() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val full = context.copy(gender = "FEMALE", ageYears = 21, occupation = "sinh viên", workSchedule = "ca sáng")
            val seen = mutableListOf<CompanionContext>()
            val gateway = object : CompanionChatGateway {
                var calls = 0
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    calls += 1
                    seen += context
                    return ChatResult.Success(ChatMessage("a$calls", "assistant", "ok", 2L))
                }
            }
            val shareMemory = MemoryChatHistoryStore()
            shareMemory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true))
            var failShare = false
            val shareGates = ArrayDeque<CompletableDeferred<Unit>>()
            val shareHistory = object : ChatHistoryStore by shareMemory {
                override suspend fun chatPreferences(): ChatPreferences = shareMemory.chatPreferences()
                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    val gate = CompletableDeferred<Unit>()
                    shareGates += gate
                    gate.await()
                    if (failShare) error("disk")
                    shareMemory.setChatPreferences(preferences)
                }
            }
            val shareModel = model(shareHistory, gateway, onlineAvailable = true, loaded = full)
            advanceUntilIdle()
            shareModel.setShareProfile(false)
            advanceUntilIdle()
            assertEquals(1, shareGates.size)
            shareModel.setShareProfile(true)
            advanceUntilIdle()
            assertEquals(1, shareGates.size)
            shareGates.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertFalse(shareMemory.chatPreferences().shareProfile)
            assertEquals(1, shareGates.size)
            failShare = true
            shareGates.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.UNSAVED, shareModel.state.value.preferencesStatus)
            assertFalse(shareMemory.chatPreferences().shareProfile)
            shareModel.onDraftChange("hồ sơ")
            shareModel.send()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(null, seen.last().gender)
            assertEquals(null, seen.last().ageYears)
            assertEquals(null, seen.last().occupation)
            assertEquals(null, seen.last().workSchedule)
            assertEquals("Bạn", seen.last().displayName)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedPreferenceLoad_sendsWithoutProfileUntilRetried() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            val stored = ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true)
            memory.setChatPreferences(stored)
            var fail = true
            val history = object : ChatHistoryStore by memory {
                override suspend fun chatPreferences(): ChatPreferences {
                    if (fail) error("disk")
                    return memory.chatPreferences()
                }
            }
            val full = context.copy(gender = "FEMALE", ageYears = 21, occupation = "sinh viên", workSchedule = "ca sáng")
            val seen = mutableListOf<CompanionContext>()
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    seen += context
                    return ChatResult.Success(ChatMessage("a${seen.size}", "assistant", "ok", 2L))
                }
            }
            val viewModel = model(history, gateway, loaded = full)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.LOAD_FAILED, viewModel.state.value.preferencesStatus)
            assertFalse(viewModel.state.value.shareProfile)
            viewModel.onDraftChange("khi chưa đọc")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(null, seen.last().gender)
            fail = false
            viewModel.retryChatPreferences()
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.SAVED, viewModel.state.value.preferencesStatus)
            assertTrue(viewModel.state.value.shareProfile)
            assertEquals(stored, memory.chatPreferences())
            viewModel.onDraftChange("sau khi đọc")
            viewModel.send()
            advanceUntilIdle()
            assertEquals("FEMALE", seen.last().gender)
        } finally {
            Dispatchers.resetMain()
        }
    }
    @Test
    fun preferenceReadCancellation_staysLoading() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val readMemory = MemoryChatHistoryStore()
            readMemory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true))
            val readGate = CompletableDeferred<Unit>()
            var readCancelled = false
            val reading = object : ChatHistoryStore by readMemory {
                override suspend fun chatPreferences(): ChatPreferences {
                    try {
                        readGate.await()
                    } catch (error: CancellationException) {
                        readCancelled = true
                        throw error
                    }
                    return readMemory.chatPreferences()
                }
            }
            val readGateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val readingModel = model(reading, readGateway, onlineAvailable = true)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.LOADING, readingModel.state.value.preferencesStatus)
            readGate.cancel()
            advanceUntilIdle()
            assertTrue(readCancelled)
            assertEquals(ChatPreferencesStatus.LOADING, readingModel.state.value.preferencesStatus)
            assertEquals(0, readGateway.calls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun heldAutoSpeech_sendStartsAnotherRequestAndStopsSpeech() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val speech = HoldingSpeech()
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            history.setAutoRead(true)
            val gateway = object : CompanionChatGateway {
                var calls = 0
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    calls += 1
                    return ChatResult.Success(ChatMessage("a$calls", "assistant", "trả lời $calls", 2L))
                }
            }
            val viewModel = model(history, gateway, onlineAvailable = true, speech = speech)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            // The reply is being read aloud (held) when the next message goes out.
            assertTrue(speech.started.isCompleted)
            assertFalse(viewModel.state.value.sending)
            assertEquals(1, gateway.calls)
            val stopsAtHold = speech.stops
            viewModel.onDraftChange("tiếp")
            viewModel.send()
            advanceUntilIdle()
            assertTrue(speech.stops > stopsAtHold)
            assertEquals(2, gateway.calls)
            assertEquals(listOf("chào", "tiếp"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
            assertFalse(viewModel.state.value.sending)
        } finally {
            speech.release()
            advanceUntilIdle()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun userAppendFailure_keepsSubmittedDraftAndDoesNotDispatch() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore(newId = { "install-0001" })
            memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            memory.append(ChatMessage("older", "user", "cũ", 1L))
            var fail = true
            var userAppends = 0
            val history = object : ChatHistoryStore by memory {
                override suspend fun append(message: ChatMessage) {
                    if (message.role == "user" && message.id != "older") {
                        userAppends += 1
                        if (fail) error("disk")
                    }
                    memory.append(message)
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("srv-1", "assistant", "online", 2L)))
            val viewModel = model(
                history,
                gateway,
                onlineAvailable = true,
            )
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            assertTrue(viewModel.state.value.sending)
            assertEquals("chào", viewModel.state.value.draft)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.sending)
            assertEquals("chào", viewModel.state.value.draft)
            assertEquals(listOf("older"), viewModel.state.value.lines.map { it.id })
            assertEquals(listOf("older"), history.lines().map { it.id })
            assertEquals(ChatNotice.SEND_FAILED, viewModel.state.value.notice)
            assertTrue(viewModel.state.value.canRetry)
            assertEquals(0, gateway.calls)
            assertEquals(1, userAppends)
            fail = false
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(2, userAppends)
            assertEquals(listOf("older", "id-1"), history.lines().filter { it.role == "user" }.map { it.id })
            assertEquals(listOf("cũ", "chào"), history.lines().filter { it.role == "user" }.map { it.content })
            assertEquals(history.lines().map { it.id }, viewModel.state.value.lines.map { it.id })
            assertEquals("srv-1", viewModel.state.value.lines.last().id)
            assertEquals("", viewModel.state.value.draft)
            assertFalse(viewModel.state.value.sending)
            assertEquals(null, viewModel.state.value.notice)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun heldUserAppend_keepsReplacementDraft() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val gate = CompletableDeferred<Unit>()
        try {
            val memory = MemoryChatHistoryStore(newId = { "install-0001" })
            memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val order = mutableListOf<String>()
            val history = object : ChatHistoryStore by memory {
                override suspend fun append(message: ChatMessage) {
                    order += "append-start:${message.role}:${message.content}"
                    gate.await()
                    memory.append(message)
                    order += "append-end:${message.role}:${message.id}"
                }
            }
            val gateway = object : CompanionChatGateway {
                var calls = 0
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    calls += 1
                    order += "gateway:${messages.last { it.role == "user" }.content}"
                    return ChatResult.Success(ChatMessage("srv-1", "assistant", "ok", 2L))
                }
            }
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("một")
            viewModel.send()
            assertTrue(viewModel.state.value.sending)
            assertEquals("một", viewModel.state.value.draft)
            advanceUntilIdle()
            assertEquals(listOf("append-start:user:một"), order)
            assertEquals(0, gateway.calls)
            assertTrue(history.lines().isEmpty())
            viewModel.onDraftChange("hai")
            assertEquals("hai", viewModel.state.value.draft)
            assertEquals(listOf("append-start:user:một"), order)
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(
                listOf(
                    "append-start:user:một",
                    "append-end:user:id-1",
                    "gateway:một",
                    "append-start:assistant:ok",
                    "append-end:assistant:srv-1",
                ),
                order,
            )
            assertEquals(1, gateway.calls)
            assertEquals("hai", viewModel.state.value.draft)
            assertEquals(listOf("id-1", "srv-1"), history.lines().map { it.id })
            assertEquals(listOf("một", "ok"), history.lines().map { it.content })
            assertEquals(history.lines().map { it.id }, viewModel.state.value.lines.map { it.id })
            assertFalse(viewModel.state.value.sending)
        } finally {
            if (!gate.isCompleted) gate.complete(Unit)
            Dispatchers.resetMain()
        }
    }

    @Test
    fun assistantAppendFailure_retriesPersistenceWithoutDuplicateUser() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore(newId = { "install-0001" })
            memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            memory.append(ChatMessage("older", "user", "cũ", 1L))
            memory.append(ChatMessage("older-a", "assistant", "ừ", 2L))
            var failAssistant = true
            var assistantAppends = 0
            var userAppends = 0
            var extra = false
            val history = object : ChatHistoryStore by memory {
                override suspend fun lines(): List<ChatMessage> {
                    val stored = memory.lines()
                    return if (extra) stored + ChatMessage("other", "user", "khác", 50L) else stored
                }

                override suspend fun append(message: ChatMessage) {
                    if (message.role == "user") {
                        userAppends += 1
                        memory.append(message)
                        return
                    }
                    assistantAppends += 1
                    if (failAssistant) error("disk")
                    memory.append(message)
                }

                override suspend fun clear() = error("retry must not clear saved chat")

                override suspend fun replaceLine(previousId: String, message: ChatMessage) {
                    error("retry must not replace saved chat")
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("srv-1", "assistant", "online lại", 99L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            val userId = "id-1"
            assertEquals(1, gateway.calls)
            assertEquals(1, userAppends)
            assertEquals(1, assistantAppends)
            assertEquals(listOf("older", "older-a", userId), history.lines().map { it.id })
            assertEquals(history.lines().map { it.id }, viewModel.state.value.lines.map { it.id })
            assertEquals(ChatNotice.SEND_FAILED, viewModel.state.value.notice)
            assertTrue(viewModel.state.value.canRetry)
            assertFalse(viewModel.state.value.sending)
            viewModel.onDraftChange("câu sau")
            extra = true
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(1, userAppends)
            assertEquals(1, assistantAppends)
            assertEquals(listOf("older", "older-a", userId, "other"), history.lines().map { it.id })
            assertEquals(listOf("older", "older-a", userId), viewModel.state.value.lines.map { it.id })
            assertEquals("câu sau", viewModel.state.value.draft)
            extra = false
            failAssistant = false
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(1, userAppends)
            assertEquals(2, assistantAppends)
            assertEquals(listOf("older", "older-a", userId, "srv-1"), history.lines().map { it.id })
            assertEquals(listOf("cũ", "ừ", "chào", "online lại"), history.lines().map { it.content })
            assertEquals(history.lines().map { it.id }, viewModel.state.value.lines.map { it.id })
            assertEquals("câu sau", viewModel.state.value.draft)
            assertFalse(viewModel.state.value.sending)
            assertEquals(null, viewModel.state.value.notice)
            assertFalse(viewModel.state.value.canRetry)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun localClearFailure_preservesHistoryAndDoesNotDeleteRemote() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val speech = HoldingSpeech()
        try {
            val memory = MemoryChatHistoryStore(newId = { "install-0001" })
            memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            memory.append(ChatMessage("u", "user", "cũ", 1L))
            memory.append(ChatMessage("a", "assistant", "xin chào", 2L))
            var fail = true
            val order = mutableListOf<String>()
            val history = object : ChatHistoryStore by memory {
                override suspend fun clear() {
                    order += "clear"
                    if (fail) error("disk")
                    memory.clear()
                }
            }
            var remote = 0
            val viewModel = model(
                history,
                CountingGateway(ChatResult.Failure("down")),
                onlineAvailable = true,
                deleteRemote = {
                    remote += 1
                    order += "remote"
                    true
                },
                speech = speech,
            )
            advanceUntilIdle()
            viewModel.speak("a")
            advanceUntilIdle()
            assertEquals("a", viewModel.state.value.speakingId)
            val before = listOf("u", "a")
            viewModel.deleteHistory()
            advanceUntilIdle()
            assertEquals(listOf("clear"), order)
            assertEquals(0, remote)
            assertEquals(before, history.lines().map { it.id })
            assertEquals(before, viewModel.state.value.lines.map { it.id })
            assertEquals(ChatDeleteOutcome.LOCAL_FAILED, viewModel.state.value.deleteOutcome)
            assertEquals(ChatNotice.LOCAL_DELETE_FAILED, viewModel.state.value.notice)
            assertFalse(viewModel.state.value.sending)
            assertEquals(null, viewModel.state.value.speakingId)
            assertTrue(speech.stops >= 1)
            fail = false
            viewModel.deleteHistory()
            advanceUntilIdle()
            assertEquals(listOf("clear", "clear", "remote"), order)
            assertEquals(1, remote)
            assertTrue(history.lines().isEmpty())
            assertTrue(viewModel.state.value.lines.isEmpty())
            assertEquals(ChatDeleteOutcome.LOCAL_AND_REMOTE, viewModel.state.value.deleteOutcome)
            assertEquals(null, viewModel.state.value.notice)
        } finally {
            speech.release()
            advanceUntilIdle()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun chatPersistenceCancellation_doesNotPublishSuccess() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val clearSpeech = HoldingSpeech()
        try {
            val userGate = CompletableDeferred<Unit>()
            var userCancelled = false
            val userMemory = MemoryChatHistoryStore(newId = { "install-0001" })
            userMemory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val userHistory = object : ChatHistoryStore by userMemory {
                override suspend fun append(message: ChatMessage) {
                    try {
                        userGate.await()
                    } catch (error: CancellationException) {
                        userCancelled = true
                        throw error
                    }
                    userMemory.append(message)
                }
            }
            val userGateway = CountingGateway(ChatResult.Success(ChatMessage("srv-1", "assistant", "online", 2L)))
            val userVm = model(userHistory, userGateway, onlineAvailable = true)
            advanceUntilIdle()
            userVm.onDraftChange("giữ")
            userVm.send()
            advanceUntilIdle()
            assertTrue(userVm.state.value.sending)
            assertEquals("giữ", userVm.state.value.draft)
            userGate.cancel()
            advanceUntilIdle()
            assertTrue(userCancelled)
            assertEquals("giữ", userVm.state.value.draft)
            assertTrue(userVm.state.value.lines.isEmpty())
            assertTrue(userMemory.lines().isEmpty())
            assertEquals(0, userGateway.calls)
            assertEquals(null, userVm.state.value.deleteOutcome)
            assertEquals(null, userVm.state.value.notice)
            assertFalse(userVm.state.value.sending)

            val assistantGate = CompletableDeferred<Unit>()
            var assistantCancelled = false
            val assistantMemory = MemoryChatHistoryStore(newId = { "install-0001" })
            assistantMemory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val assistantHistory = object : ChatHistoryStore by assistantMemory {
                override suspend fun append(message: ChatMessage) {
                    if (message.role == "assistant") {
                        try {
                            assistantGate.await()
                        } catch (error: CancellationException) {
                            assistantCancelled = true
                            throw error
                        }
                    }
                    assistantMemory.append(message)
                }
            }
            val assistantGateway = CountingGateway(ChatResult.Success(ChatMessage("srv-9", "assistant", "không hiện", 3L)))
            val assistantVm = model(assistantHistory, assistantGateway, onlineAvailable = true)
            advanceUntilIdle()
            assistantVm.onDraftChange("chào")
            assistantVm.send()
            advanceUntilIdle()
            assertEquals(1, assistantGateway.calls)
            assertEquals(listOf("id-1"), assistantVm.state.value.lines.map { it.id })
            assistantGate.cancel()
            advanceUntilIdle()
            assertTrue(assistantCancelled)
            assertEquals(1, assistantGateway.calls)
            assertEquals(listOf("id-1"), assistantHistory.lines().map { it.id })
            assertEquals(listOf("id-1"), assistantVm.state.value.lines.map { it.id })
            assertFalse(assistantVm.state.value.lines.any { it.role == "assistant" })
            assertFalse(assistantVm.state.value.sending)
            assertEquals(null, assistantVm.state.value.notice)
            assertEquals(null, assistantVm.state.value.deleteOutcome)

            var remote = 0
            val clearGate = CompletableDeferred<Unit>()
            var clearCancelled = false
            val clearMemory = MemoryChatHistoryStore(newId = { "install-lan" })
            clearMemory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            clearMemory.append(ChatMessage("kept", "user", "cũ", 1L))
            clearMemory.append(ChatMessage("kept-a", "assistant", "ừ", 2L))
            val clearHistory = object : ChatHistoryStore by clearMemory {
                override suspend fun clear() {
                    try {
                        clearGate.await()
                    } catch (error: CancellationException) {
                        clearCancelled = true
                        throw error
                    }
                    clearMemory.clear()
                }
            }
            val clearVm = model(
                clearHistory,
                CountingGateway(ChatResult.Failure("x")),
                onlineAvailable = true,
                deleteRemote = {
                    remote += 1
                    true
                },
                speech = clearSpeech,
            )
            advanceUntilIdle()
            clearVm.speak("kept-a")
            advanceUntilIdle()
            assertEquals("kept-a", clearVm.state.value.speakingId)
            clearVm.deleteHistory()
            advanceUntilIdle()
            assertEquals(null, clearVm.state.value.speakingId)
            assertTrue(clearSpeech.stops >= 1)
            assertEquals(listOf("kept", "kept-a"), clearVm.state.value.lines.map { it.id })
            assertEquals(0, remote)
            assertEquals(null, clearVm.state.value.deleteOutcome)
            clearGate.cancel()
            advanceUntilIdle()
            assertTrue(clearCancelled)
            assertEquals(0, remote)
            assertEquals(listOf("kept", "kept-a"), clearVm.state.value.lines.map { it.id })
            assertEquals(listOf("kept", "kept-a"), clearMemory.lines().map { it.id })
            assertEquals(null, clearVm.state.value.deleteOutcome)
            assertNotEquals(ChatDeleteOutcome.LOCAL_ONLY, clearVm.state.value.deleteOutcome)
            assertNotEquals(ChatDeleteOutcome.LOCAL_AND_REMOTE, clearVm.state.value.deleteOutcome)
            assertFalse(clearVm.state.value.lines.isEmpty())
        } finally {
            clearSpeech.release()
            advanceUntilIdle()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun localClearFailure_afterUserAppendFailure_retryStoresSubmittedDraft() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore(newId = { "install-0001" })
            memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            memory.append(ChatMessage("u0", "user", "cũ", 1L))
            memory.append(ChatMessage("a0", "assistant", "ừ", 2L))
            var failUser = true
            var failClear = true
            var remote = 0
            val history = object : ChatHistoryStore by memory {
                override suspend fun append(message: ChatMessage) {
                    if (message.role == "user" && failUser) error("disk")
                    memory.append(message)
                }

                override suspend fun clear() {
                    if (failClear) error("disk")
                    memory.clear()
                }
            }
            val asked = mutableListOf<String>()
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    asked += messages.last { it.role == "user" }.content
                    return ChatResult.Success(ChatMessage("srv-1", "assistant", "trả lời", 3L))
                }
            }
            val viewModel = model(history, gateway, onlineAvailable = true, deleteRemote = { remote += 1; true })
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.canRetry)
            viewModel.deleteHistory()
            advanceUntilIdle()
            assertEquals(ChatDeleteOutcome.LOCAL_FAILED, viewModel.state.value.deleteOutcome)
            assertEquals(0, remote)
            assertEquals(listOf("u0", "a0"), viewModel.state.value.lines.map { it.id })
            assertEquals("chào", viewModel.state.value.draft)
            assertTrue(asked.isEmpty())
            failUser = false
            failClear = false
            viewModel.retry()
            advanceUntilIdle()
            // Retry still owns the unsaved send: one stored user row, one gateway call about it.
            assertEquals(listOf("chào"), asked)
            assertEquals(listOf("u0", "a0", "id-1", "srv-1"), history.lines().map { it.id })
            assertEquals(listOf("cũ", "ừ", "chào", "trả lời"), history.lines().map { it.content })
            assertEquals(history.lines().map { it.id }, viewModel.state.value.lines.map { it.id })
            assertEquals("", viewModel.state.value.draft)
            assertEquals(0, remote)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun assistantAppendThrowsAfterWrite_retryPublishesWithoutSecondRow() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore(newId = { "install-0001" })
            memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            var throwAfterWrite = true
            var assistantAppends = 0
            val history = object : ChatHistoryStore by memory {
                override suspend fun append(message: ChatMessage) {
                    if (message.role == "assistant") assistantAppends += 1
                    memory.append(message)
                    if (message.role == "assistant" && throwAfterWrite) error("commit reported failure")
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("srv-1", "assistant", "ok", 2L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(listOf("id-1", "srv-1"), history.lines().map { it.id })
            assertEquals(listOf("id-1"), viewModel.state.value.lines.map { it.id })
            assertEquals(ChatNotice.SEND_FAILED, viewModel.state.value.notice)
            assertTrue(viewModel.state.value.canRetry)
            throwAfterWrite = false
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(1, assistantAppends)
            assertEquals(listOf("id-1", "srv-1"), history.lines().map { it.id })
            assertEquals(listOf("id-1", "srv-1"), viewModel.state.value.lines.map { it.id })
            assertEquals(null, viewModel.state.value.notice)
            assertFalse(viewModel.state.value.canRetry)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private suspend fun guardedHistory(): ChatHistoryStore {
        val memory = MemoryChatHistoryStore(newId = { "install-0001" })
        memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
        memory.append(ChatMessage("older", "user", "cũ", 1L))
        memory.append(ChatMessage("older-a", "assistant", "ừ", 2L))
        return object : ChatHistoryStore by memory {
            override suspend fun clear() = error("retry must not clear saved chat")
        }
    }

    private fun model(
        history: ChatHistoryStore,
        gateway: CompanionChatGateway,
        deleteRemote: suspend (String) -> Boolean = { true },
        onlineAvailable: Boolean = true,
        loaded: CompanionContext = context,
        contextLoader: ChatContextLoader? = null,
        onStop: () -> Unit = {},
        speech: SpeechEngine? = null,
        reportRemote: suspend (String) -> Boolean = { false },
    ): ChatViewModel {
        var next = 0
        return ChatViewModel(
            history = history,
            contextLoader = contextLoader ?: ChatContextLoader { loaded },
            gateway = gateway,
            speech = speech ?: object : SpeechEngine {
                override suspend fun speak(text: String): SpeechResult = SpeechResult.Success
                override fun stop() = onStop()
            },
            deleteRemote = deleteRemote,
            onlineAvailable = onlineAvailable,
            reportRemote = reportRemote,
            ids = {
                next += 1
                "id-$next"
            },
            clock = { 10L },
        )
    }

    /** Mock HTTP runs on Ktor's IO dispatcher, then resumes on the test scheduler. */
    private suspend fun TestScope.settleHttp(ready: () -> Boolean) {
        val start = System.nanoTime()
        while (!ready()) {
            withContext(Dispatchers.IO) { }
            advanceUntilIdle()
            if (System.nanoTime() - start > 3_000_000_000L) error("http did not settle")
        }
    }
}

private fun backendGateway(client: HttpClient, fallbackIds: () -> String): BackendChatGateway = BackendChatGateway(
    clientProvider = { client },
    baseUrl = "http://example.test",
    fallback = ScriptedCompanionChatGateway(ids = fallbackIds, clock = { 3L }),
    installId = { "install-0001" },
)

private fun chatRequestText(request: HttpRequestData): String {
    val body = request.body
    return when (body) {
        is TextContent -> body.text
        is OutgoingContent.ByteArrayContent -> body.bytes().decodeToString()
        else -> error("unexpected chat body ${body::class.simpleName}")
    }
}

private fun assertOriginalChatRequest(body: String) {
    val json = Json.parseToJsonElement(body).jsonObject
    assertEquals("install-0001", json.getValue("installId").jsonPrimitive.content)
    assertEquals("chào", json.getValue("message").jsonPrimitive.content)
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

/** Speaks until [stop] or [release]. A tap that never reaches [SpeechEngine.stop] leaves this parked. */
private class HoldingSpeech : SpeechEngine {
    var stops = 0
    val started = CompletableDeferred<Unit>()
    private var parked = CompletableDeferred<Unit>()

    override suspend fun speak(text: String): SpeechResult {
        val mine = parked
        if (!started.isCompleted) started.complete(Unit)
        mine.await()
        return SpeechResult.Success
    }

    override fun stop() {
        stops += 1
        val mine = parked
        parked = CompletableDeferred()
        if (!mine.isCompleted) mine.complete(Unit)
    }

    fun release() {
        if (!parked.isCompleted) parked.complete(Unit)
    }
}
