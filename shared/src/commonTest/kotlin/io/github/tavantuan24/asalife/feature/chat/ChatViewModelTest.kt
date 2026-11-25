package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.data.remote.ChatContextLoader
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
    fun offlineSend_neverPromptsOrUsesOnlineGateway() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            // Even a legacy accepted flag and an available server do not make a plain send go online.
            history.setPrivacyAccepted(true)
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertFalse(viewModel.state.value.privacyPrompt)
            assertEquals(listOf("user", "assistant"), viewModel.state.value.lines.map { it.role })
            assertEquals(null, viewModel.state.value.notice)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun acceptedSend_showsOfflineWhenGatewayFails() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            val gateway = CountingGateway(ChatResult.Failure("down"))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            viewModel.onDraftChange("nhiệm vụ")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(ChatNotice.OFFLINE, viewModel.state.value.notice)
            val reply = viewModel.state.value.lines.last()
            assertEquals("assistant", reply.role)
            assertTrue(reply.content.contains("15 xu"))
            assertTrue(reply.content.contains("không đánh dấu nhiệm vụ"))
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onlineChoice_needsCurrentConsentVersion_notLegacyBoolean() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setPrivacyAccepted(true)
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = 0))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            viewModel.onDraftChange("chào")
            viewModel.requestOnline(sendAfterConsent = true)
            assertTrue(viewModel.state.value.privacyPrompt)
            assertTrue(viewModel.state.value.pendingSend)
            viewModel.dismissPrivacy()
            advanceUntilIdle()
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertEquals(0, history.chatPreferences().consentVersion)
            viewModel.requestOnline(sendAfterConsent = true)
            viewModel.acceptPrivacy()
            advanceUntilIdle()
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertEquals(CHAT_CONSENT_VERSION, history.chatPreferences().consentVersion)
            // Accepting with a draft sends it once, online.
            assertEquals(1, gateway.calls)
            assertEquals(1, viewModel.state.value.lines.count { it.role == "user" })
            // A build without a server never offers online.
            val offlineOnly = model(MemoryChatHistoryStore(), gateway, onlineAvailable = false)
            advanceUntilIdle()
            offlineOnly.requestOnline()
            assertFalse(offlineOnly.state.value.privacyPrompt)
            assertEquals(ChatMode.OFFLINE, offlineOnly.state.value.mode)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun enablingOnlineFromSettings_keepsDraftAndDoesNotSend() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.append(ChatMessage("old", "assistant", "cũ", 1L))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("nháp giữ")
            viewModel.requestOnline(sendAfterConsent = false)
            assertTrue(viewModel.state.value.privacyPrompt)
            assertFalse(viewModel.state.value.pendingSend)
            viewModel.dismissPrivacy()
            advanceUntilIdle()
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertEquals(0, history.chatPreferences().consentVersion)
            assertEquals("nháp giữ", viewModel.state.value.draft)
            assertEquals(0, gateway.calls)
            // Reopening from chat must not survive into the settings accept button.
            viewModel.requestOnline(sendAfterConsent = true)
            assertTrue(viewModel.state.value.pendingSend)
            viewModel.acceptOnlineFromSettings()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals("nháp giữ", viewModel.state.value.draft)
            assertEquals(listOf("cũ"), viewModel.state.value.lines.map { it.content })
            assertEquals(listOf("cũ"), history.lines().map { it.content })
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertTrue(viewModel.state.value.consentGiven)
            assertFalse(viewModel.state.value.pendingSend)
            assertFalse(viewModel.state.value.privacyPrompt)
            assertEquals(CHAT_CONSENT_VERSION, history.chatPreferences().consentVersion)
            assertTrue(history.chatPreferences().online)
            viewModel.applyNudgeDraft("Hôm nay của mình …")
            advanceUntilIdle()
            assertEquals("nháp giữ", viewModel.state.value.draft)
            assertEquals(0, gateway.calls)
            val restored = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals(ChatMode.ONLINE, restored.state.value.mode)
            assertFalse(restored.state.value.privacyPrompt)
            assertFalse(restored.state.value.pendingSend)
            assertEquals("", restored.state.value.draft)
            assertEquals(listOf("cũ"), restored.state.value.lines.map { it.content })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun explicitConsentAndSend_sendsExactlyOnce() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.requestOnline(sendAfterConsent = true)
            assertTrue(viewModel.state.value.pendingSend)
            viewModel.dismissPrivacy()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals("chào", viewModel.state.value.draft)
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertFalse(viewModel.state.value.pendingSend)
            viewModel.requestOnline(sendAfterConsent = true)
            viewModel.acceptPrivacy()
            viewModel.acceptPrivacy()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(listOf("chào"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
            assertEquals("", viewModel.state.value.draft)
            viewModel.useOffline()
            advanceUntilIdle()
            viewModel.onDraftChange("tiếp")
            viewModel.requestOnline(sendAfterConsent = true)
            advanceUntilIdle()
            assertFalse(viewModel.state.value.privacyPrompt)
            assertEquals("tiếp", viewModel.state.value.draft)
            assertEquals(1, gateway.calls)
            viewModel.send()
            advanceUntilIdle()
            assertEquals(2, gateway.calls)
            assertEquals(listOf("chào", "tiếp"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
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
            val viewModel = model(history, failing, onlineAvailable = true, scripted = CountingGateway(ChatResult.Failure("none")))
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
            val offline = model(MemoryChatHistoryStore(), CountingGateway(ChatResult.Failure("x")), deleteRemote = {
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
            // Offline is the default mode, so the reply comes from the built-in gateway.
            val replies = CountingGateway(ChatResult.Success(reply))
            val viewModel = model(history, replies, scripted = replies, speech = speech)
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
            val viewModel = model(history, gateway, scripted = gateway, speech = speech)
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
            viewModel.useOffline()
            viewModel.setShareProfile(false)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.LOADING, viewModel.state.value.preferencesStatus)
            release.complete(Unit)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.SAVED, viewModel.state.value.preferencesStatus)
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertFalse(viewModel.state.value.shareProfile)
            assertFalse(viewModel.state.value.onlineSelected)
            val stored = memory.chatPreferences()
            assertFalse(stored.online)
            assertFalse(stored.shareProfile)
            assertEquals(CHAT_CONSENT_VERSION, stored.consentVersion)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun preferenceWrites_preserveLatestOnlineAndShareChoices() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            memory.setChatPreferences(ChatPreferences(consentVersion = CHAT_CONSENT_VERSION))
            val gates = ArrayDeque<CompletableDeferred<Unit>>()
            val seen = mutableListOf<ChatPreferences>()
            val history = object : ChatHistoryStore by memory {
                override suspend fun chatPreferences(): ChatPreferences = memory.chatPreferences()

                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    seen += preferences
                    val gate = CompletableDeferred<Unit>()
                    gates += gate
                    gate.await()
                    memory.setChatPreferences(preferences)
                }
            }
            val viewModel = model(history, CountingGateway(ChatResult.Failure("x")), onlineAvailable = true)
            advanceUntilIdle()
            viewModel.setShareProfile(true)
            advanceUntilIdle()
            assertEquals(1, gates.size)
            viewModel.requestOnline()
            advanceUntilIdle()
            assertEquals(1, gates.size)
            gates.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertEquals(1, gates.size)
            gates.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertEquals(
                ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true),
                memory.chatPreferences(),
            )
            assertTrue(seen.last().online && seen.last().shareProfile)
            assertEquals(ChatPreferencesStatus.SAVED, viewModel.state.value.preferencesStatus)

            viewModel.useOffline()
            viewModel.setShareProfile(false)
            advanceUntilIdle()
            assertEquals(1, gates.size)
            gates.removeAt(0).complete(Unit)
            advanceUntilIdle()
            if (gates.isNotEmpty()) {
                gates.removeAt(0).complete(Unit)
                advanceUntilIdle()
            }
            val settled = memory.chatPreferences()
            assertFalse(settled.online)
            assertFalse(settled.shareProfile)
            assertEquals(CHAT_CONSENT_VERSION, settled.consentVersion)
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertFalse(viewModel.state.value.shareProfile)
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
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            viewModel.useOffline()
            viewModel.setShareProfile(false)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.UNSAVED, viewModel.state.value.preferencesStatus)
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertFalse(viewModel.state.value.shareProfile)
            assertFalse(viewModel.state.value.onlineSelected)
            assertEquals(stored, memory.chatPreferences())
            viewModel.onDraftChange("xin chào")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals(listOf("user", "assistant"), viewModel.state.value.lines.map { it.role })
            val restored = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.SAVED, restored.state.value.preferencesStatus)
            assertEquals(ChatMode.ONLINE, restored.state.value.mode)
            assertTrue(restored.state.value.shareProfile)
            assertEquals(stored, memory.chatPreferences())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedConsentWrite_doesNotSendUntilSaved() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            var fail = true
            val history = object : ChatHistoryStore by memory {
                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    if (fail) error("disk")
                    memory.setChatPreferences(preferences)
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("hi")
            viewModel.requestOnline(sendAfterConsent = true)
            viewModel.acceptPrivacy()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertEquals(ChatPreferencesStatus.UNSAVED, viewModel.state.value.preferencesStatus)
            assertEquals("hi", viewModel.state.value.draft)
            assertEquals(0, memory.chatPreferences().consentVersion)
            assertFalse(memory.chatPreferences().online)
            fail = false
            viewModel.retryChatPreferences()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertEquals("", viewModel.state.value.draft)
            assertEquals(CHAT_CONSENT_VERSION, memory.chatPreferences().consentVersion)
            assertTrue(memory.chatPreferences().online)
            assertEquals(listOf("hi"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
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

            viewModel.useOffline()
            advanceUntilIdle()
            viewModel.onDraftChange("hai")
            viewModel.send()
            advanceUntilIdle()
            loads.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertEquals(1, calls)
            assertEquals(2, viewModel.state.value.lines.count { it.role == "assistant" })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun offlineSend_staysOfflineWhenOnlineIsEnabledDuringContextLoad() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val release = CompletableDeferred<Unit>()
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(
                MemoryChatHistoryStore(),
                gateway,
                onlineAvailable = true,
                contextLoader = ChatContextLoader {
                    release.await()
                    context
                },
            )
            advanceUntilIdle()
            viewModel.onDraftChange("tin ngoại tuyến")
            viewModel.send()
            advanceUntilIdle()
            viewModel.requestOnline()
            viewModel.acceptOnlineFromSettings()
            advanceUntilIdle()
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertEquals(0, gateway.calls)
            release.complete(Unit)
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals(listOf("tin ngoại tuyến"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onlineSend_narrowsToOfflineWhenPermissionDropsBeforeDispatch() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true))
            val release = CompletableDeferred<Unit>()
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(
                memory,
                gateway,
                onlineAvailable = true,
                contextLoader = ChatContextLoader {
                    release.await()
                    context.copy(gender = "FEMALE", ageYears = 21)
                },
            )
            advanceUntilIdle()
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            viewModel.onDraftChange("đang trực tuyến")
            viewModel.send()
            advanceUntilIdle()
            viewModel.useOffline()
            advanceUntilIdle()
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            release.complete(Unit)
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals(listOf("user", "assistant"), viewModel.state.value.lines.map { it.role })
            assertFalse(memory.chatPreferences().online)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedReenable_keepsLastSuccessfulShareAndOnlineChoice() = runTest {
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

            val onlineMemory = MemoryChatHistoryStore()
            onlineMemory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION, shareProfile = true))
            var failOnline = false
            val onlineGates = ArrayDeque<CompletableDeferred<Unit>>()
            val onlineHistory = object : ChatHistoryStore by onlineMemory {
                override suspend fun chatPreferences(): ChatPreferences = onlineMemory.chatPreferences()
                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    val gate = CompletableDeferred<Unit>()
                    onlineGates += gate
                    gate.await()
                    if (failOnline) error("disk")
                    onlineMemory.setChatPreferences(preferences)
                }
            }
            val onlineGateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val onlineModel = model(onlineHistory, onlineGateway, onlineAvailable = true, loaded = full)
            advanceUntilIdle()
            onlineModel.useOffline()
            advanceUntilIdle()
            assertEquals(1, onlineGates.size)
            onlineModel.requestOnline()
            advanceUntilIdle()
            assertEquals(1, onlineGates.size)
            onlineGates.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertFalse(onlineMemory.chatPreferences().online)
            assertEquals(1, onlineGates.size)
            failOnline = true
            onlineGates.removeAt(0).complete(Unit)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.UNSAVED, onlineModel.state.value.preferencesStatus)
            assertEquals(ChatMode.OFFLINE, onlineModel.state.value.mode)
            assertFalse(onlineMemory.chatPreferences().online)
            onlineModel.onDraftChange("không gửi")
            onlineModel.send()
            advanceUntilIdle()
            assertEquals(0, onlineGateway.calls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun consentRetry_doesNotSendReplacementDraft() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            var fail = true
            val history = object : ChatHistoryStore by memory {
                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    if (fail) error("disk")
                    memory.setChatPreferences(preferences)
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("bản đã chấp nhận")
            viewModel.requestOnline(sendAfterConsent = true)
            viewModel.acceptPrivacy()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals(ChatPreferencesStatus.UNSAVED, viewModel.state.value.preferencesStatus)
            viewModel.onDraftChange("bản mới chưa gửi")
            advanceUntilIdle()
            fail = false
            viewModel.retryChatPreferences()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals("bản mới chưa gửi", viewModel.state.value.draft)
            assertTrue(viewModel.state.value.lines.none { it.content == "bản mới chưa gửi" || it.content == "bản đã chấp nhận" })
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertEquals(CHAT_CONSENT_VERSION, memory.chatPreferences().consentVersion)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun heldConsent_doesNotSendUntilSaved() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            val gate = CompletableDeferred<Unit>()
            val history = object : ChatHistoryStore by memory {
                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    gate.await()
                    memory.setChatPreferences(preferences)
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("chờ lưu")
            viewModel.requestOnline(sendAfterConsent = true)
            viewModel.acceptPrivacy()
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.SAVING, viewModel.state.value.preferencesStatus)
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertEquals(0, gateway.calls)
            assertEquals("chờ lưu", viewModel.state.value.draft)
            assertEquals(0, memory.chatPreferences().consentVersion)
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals("", viewModel.state.value.draft)
            assertEquals(listOf("chờ lưu"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedPreferenceLoad_retriesWithoutGoingOnline() = runTest {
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
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.LOAD_FAILED, viewModel.state.value.preferencesStatus)
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertFalse(viewModel.state.value.shareProfile)
            viewModel.onDraftChange("khi chưa đọc")
            viewModel.requestOnline(sendAfterConsent = true)
            assertFalse(viewModel.state.value.privacyPrompt)
            viewModel.send()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals(listOf("user", "assistant"), viewModel.state.value.lines.map { it.role })
            fail = false
            viewModel.retryChatPreferences()
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.SAVED, viewModel.state.value.preferencesStatus)
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertTrue(viewModel.state.value.shareProfile)
            assertEquals(stored, memory.chatPreferences())
            assertEquals(0, gateway.calls)
            viewModel.onDraftChange("sau khi đọc")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun preferenceCancellation_doesNotConfirmOrSend() = runTest {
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
            assertEquals(ChatMode.OFFLINE, readingModel.state.value.mode)
            assertEquals(0, readGateway.calls)

            val memory = MemoryChatHistoryStore()
            val writeGate = CompletableDeferred<Unit>()
            var writeCancelled = false
            var holdWrite = true
            val history = object : ChatHistoryStore by memory {
                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    if (holdWrite) {
                        try {
                            writeGate.await()
                        } catch (error: CancellationException) {
                            writeCancelled = true
                            throw error
                        }
                    }
                    memory.setChatPreferences(preferences)
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("giữ lại")
            viewModel.requestOnline(sendAfterConsent = true)
            viewModel.acceptPrivacy()
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.SAVING, viewModel.state.value.preferencesStatus)
            writeGate.cancel()
            advanceUntilIdle()
            assertTrue(writeCancelled)
            assertEquals(0, gateway.calls)
            assertEquals("giữ lại", viewModel.state.value.draft)
            assertEquals(0, memory.chatPreferences().consentVersion)
            assertFalse(memory.chatPreferences().online)
            assertEquals(ChatPreferencesStatus.UNSAVED, viewModel.state.value.preferencesStatus)
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            holdWrite = false
            viewModel.retryChatPreferences()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(listOf("giữ lại"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
            assertEquals(CHAT_CONSENT_VERSION, memory.chatPreferences().consentVersion)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedConsentSave_deleteThenRetry_doesNotSendDraft() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            var fail = true
            val history = object : ChatHistoryStore by memory {
                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    if (fail) error("disk")
                    memory.setChatPreferences(preferences)
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("accepted before delete")
            viewModel.requestOnline(sendAfterConsent = true)
            viewModel.acceptPrivacy()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertEquals(ChatPreferencesStatus.UNSAVED, viewModel.state.value.preferencesStatus)
            assertEquals("accepted before delete", viewModel.state.value.draft)
            viewModel.deleteHistory()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertTrue(viewModel.state.value.lines.isEmpty())
            assertTrue(memory.lines().isEmpty())
            fail = false
            viewModel.retryChatPreferences()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertTrue(viewModel.state.value.lines.isEmpty())
            assertTrue(memory.lines().isEmpty())
            assertEquals("accepted before delete", viewModel.state.value.draft)
            assertEquals(ChatPreferencesStatus.SAVED, viewModel.state.value.preferencesStatus)
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertEquals(CHAT_CONSENT_VERSION, memory.chatPreferences().consentVersion)
            assertTrue(memory.chatPreferences().online)
            viewModel.send()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(listOf("accepted before delete"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun heldConsentSave_deleteThenRelease_doesNotSendDraft() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore()
            val gate = CompletableDeferred<Unit>()
            val history = object : ChatHistoryStore by memory {
                override suspend fun setChatPreferences(preferences: ChatPreferences) {
                    gate.await()
                    memory.setChatPreferences(preferences)
                }
            }
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("held before delete")
            viewModel.requestOnline(sendAfterConsent = true)
            viewModel.acceptPrivacy()
            advanceUntilIdle()
            assertEquals(ChatPreferencesStatus.SAVING, viewModel.state.value.preferencesStatus)
            assertEquals(0, gateway.calls)
            assertEquals("held before delete", viewModel.state.value.draft)
            viewModel.deleteHistory()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertTrue(viewModel.state.value.lines.isEmpty())
            assertTrue(memory.lines().isEmpty())
            assertEquals("held before delete", viewModel.state.value.draft)
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            assertTrue(viewModel.state.value.lines.isEmpty())
            assertTrue(memory.lines().isEmpty())
            assertEquals("held before delete", viewModel.state.value.draft)
            assertEquals(ChatPreferencesStatus.SAVED, viewModel.state.value.preferencesStatus)
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertEquals(CHAT_CONSENT_VERSION, memory.chatPreferences().consentVersion)
            assertTrue(memory.chatPreferences().online)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun legacyConsent_allowsRemoteDeleteWithoutEnablingOnline() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("a1", "assistant", "online", 2L)))
            val history = MemoryChatHistoryStore(newId = { "install-lan" })
            history.setPrivacyAccepted(true)
            history.setChatPreferences(ChatPreferences(online = false, consentVersion = 0))
            var deleted = ""
            val viewModel = model(
                history,
                gateway,
                onlineAvailable = true,
                deleteRemote = { id ->
                    deleted = id
                    true
                },
            )
            advanceUntilIdle()
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertFalse(viewModel.state.value.consentGiven)
            assertFalse(viewModel.state.value.onlineSelected)
            assertTrue(viewModel.state.value.serverHistoryMayExist)
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertEquals(0, gateway.calls)
            viewModel.deleteHistory()
            advanceUntilIdle()
            assertEquals("install-lan", deleted)
            assertEquals(ChatDeleteOutcome.LOCAL_AND_REMOTE, viewModel.state.value.deleteOutcome)
            assertEquals(0, history.chatPreferences().consentVersion)
            assertFalse(history.chatPreferences().online)
            assertTrue(history.privacyAccepted())
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertFalse(viewModel.state.value.consentGiven)
            assertEquals(0, gateway.calls)
            assertTrue(viewModel.state.value.lines.isEmpty())

            var offlineCalls = 0
            val offlineHistory = MemoryChatHistoryStore(newId = { "install-off" })
            offlineHistory.setPrivacyAccepted(true)
            val offline = model(
                offlineHistory,
                gateway,
                onlineAvailable = false,
                deleteRemote = {
                    offlineCalls += 1
                    true
                },
            )
            advanceUntilIdle()
            assertFalse(offline.state.value.serverHistoryMayExist)
            offline.deleteHistory()
            advanceUntilIdle()
            assertEquals(0, offlineCalls)
            assertEquals(ChatDeleteOutcome.LOCAL_ONLY, offline.state.value.deleteOutcome)
            assertEquals(null, offline.state.value.notice)
            assertEquals(0, offlineHistory.chatPreferences().consentVersion)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun legacyRemoteDeleteFailure_reportsLocalOnlyCompletionAndRemoteFailure() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val history = MemoryChatHistoryStore(newId = { "install-lan" })
            history.setPrivacyAccepted(true)
            history.append(ChatMessage("kept", "user", "cũ", 1L))
            var deleted = ""
            val viewModel = model(
                history,
                CountingGateway(ChatResult.Failure("down")),
                onlineAvailable = true,
                deleteRemote = { id ->
                    deleted = id
                    error("down")
                },
            )
            advanceUntilIdle()
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertEquals(0, history.chatPreferences().consentVersion)
            viewModel.deleteHistory()
            advanceUntilIdle()
            assertEquals("install-lan", deleted)
            assertEquals(ChatDeleteOutcome.REMOTE_FAILED, viewModel.state.value.deleteOutcome)
            assertEquals(ChatNotice.DELETE_FAILED, viewModel.state.value.notice)
            assertTrue(viewModel.state.value.lines.isEmpty())
            assertTrue(history.lines().isEmpty())
            assertEquals(0, history.chatPreferences().consentVersion)
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
            assertFalse(viewModel.state.value.consentGiven)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onlineFallbackRetry_keepsOneUserTurnAndNextDraft() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val hold = CompletableDeferred<Unit>()
        var calls = 0
        val bodies = mutableListOf<String>()
        val client = HttpClient(
            MockEngine { request ->
                bodies += chatRequestText(request)
                calls += 1
                if (calls >= 2) hold.await()
                respond(
                    content = """{"error":"provider_failed"}""",
                    status = HttpStatusCode.BadGateway,
                    headers = headersOf("Content-Type", "application/json"),
                )
            },
        ) { installChatDefaults() }
        try {
            val history = guardedHistory()
            var fallbackIds = 0
            val viewModel = model(
                history,
                backendGateway(client) { fallbackIds += 1; "fb-$fallbackIds" },
                onlineAvailable = true,
            )
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            settleHttp { viewModel.state.value.lines.any { it.id == "fb-1" } }
            val userId = viewModel.state.value.lines.last { it.role == "user" }.id
            assertEquals(1, calls)
            assertTrue(viewModel.state.value.canRetry)
            assertEquals(ChatNotice.OFFLINE, viewModel.state.value.notice)
            assertTrue(viewModel.state.value.lines.last { it.role == "assistant" }.content.contains("ngoại tuyến"))
            assertEquals(listOf("older", "older-a", userId, "fb-1"), viewModel.state.value.lines.map { it.id })
            viewModel.onDraftChange("câu sau")
            viewModel.retry()
            viewModel.retry()
            settleHttp { calls >= 2 }
            assertEquals(2, calls)
            assertEquals(2, bodies.size)
            bodies.forEach(::assertOriginalChatRequest)
            hold.complete(Unit)
            settleHttp { !viewModel.state.value.sending }
            assertEquals(2, calls)
            assertEquals(listOf("older", "older-a", userId, "fb-1"), viewModel.state.value.lines.map { it.id })
            assertEquals(viewModel.state.value.lines.map { it.id }, history.lines().map { it.id })
            assertEquals("câu sau", viewModel.state.value.draft)
            assertTrue(viewModel.state.value.canRetry)
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertEquals(CHAT_CONSENT_VERSION, history.chatPreferences().consentVersion)
            viewModel.useOffline()
            advanceUntilIdle()
            viewModel.onDraftChange("vẫn giữ")
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(2, calls)
            assertEquals("vẫn giữ", viewModel.state.value.draft)
            val saved = history.lines()
            assertEquals(listOf("older", "older-a", userId), saved.take(3).map { it.id })
            assertEquals(listOf("cũ", "ừ", "chào"), saved.take(3).map { it.content })
            assertEquals(2, saved.count { it.role == "assistant" })
            assertFalse(saved.any { it.id == "fb-1" })
            assertEquals(saved.map { it.id }, viewModel.state.value.lines.map { it.id })
            assertEquals(ChatMode.OFFLINE, viewModel.state.value.mode)
        } finally {
            hold.complete(Unit)
            client.close()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onlineFallbackRetry_thenSuccess_replacesFallbackForSameTurn() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var calls = 0
        val bodies = mutableListOf<String>()
        val client = HttpClient(
            MockEngine { request ->
                bodies += chatRequestText(request)
                calls += 1
                if (calls == 1) {
                    respond(
                        content = """{"error":"provider_failed"}""",
                        status = HttpStatusCode.BadGateway,
                        headers = headersOf("Content-Type", "application/json"),
                    )
                } else {
                    respond(
                        content = """{"id":"srv-1","role":"assistant","content":"online lại","createdAtEpochMillis":99}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf("Content-Type", "application/json"),
                    )
                }
            },
        ) { installChatDefaults() }
        try {
            val history = guardedHistory()
            val viewModel = model(
                history,
                backendGateway(client) { "fb-1" },
                onlineAvailable = true,
            )
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            settleHttp { viewModel.state.value.lines.any { it.id == "fb-1" } }
            val userId = viewModel.state.value.lines.last { it.role == "user" }.id
            val fallbackId = viewModel.state.value.lines.last { it.role == "assistant" }.id
            assertTrue(viewModel.state.value.canRetry)
            viewModel.onDraftChange("câu sau")
            viewModel.retry()
            viewModel.retry()
            settleHttp { calls >= 2 && viewModel.state.value.lines.any { it.content == "online lại" } }
            assertEquals(2, calls)
            assertEquals(2, bodies.size)
            bodies.forEach(::assertOriginalChatRequest)
            assertEquals(listOf("older", userId), viewModel.state.value.lines.filter { it.role == "user" }.map { it.id })
            val assistant = viewModel.state.value.lines.last { it.role == "assistant" }
            assertEquals("srv-1", assistant.id)
            assertEquals("online lại", assistant.content)
            assertTrue(fallbackId != assistant.id)
            assertEquals(listOf("older", "older-a", userId, "srv-1"), history.lines().map { it.id })
            assertEquals(listOf("cũ", "ừ", "chào", "online lại"), history.lines().map { it.content })
            assertEquals("câu sau", viewModel.state.value.draft)
            assertFalse(viewModel.state.value.canRetry)
            assertEquals(null, viewModel.state.value.notice)
            assertEquals(ChatMode.ONLINE, viewModel.state.value.mode)
            assertEquals(CHAT_CONSENT_VERSION, history.chatPreferences().consentVersion)
        } finally {
            client.close()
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
            val gateway = CountingGateway(ChatResult.Failure("down"))
            val viewModel = model(history, gateway, onlineAvailable = true, speech = speech)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertTrue(speech.started.isCompleted)
            assertFalse(viewModel.state.value.sending)
            assertTrue(viewModel.state.value.canRetry)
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
    fun heldAutoSpeech_retryStartsAnotherRequestAndStopsSpeech() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val speech = HoldingSpeech()
        try {
            val history = MemoryChatHistoryStore(newId = { "install-0001" })
            history.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            history.setAutoRead(true)
            val gateway = CountingGateway(ChatResult.Failure("down"))
            val viewModel = model(history, gateway, onlineAvailable = true, speech = speech)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            assertTrue(speech.started.isCompleted)
            assertTrue(viewModel.state.value.canRetry)
            assertFalse(viewModel.state.value.sending)
            val stopsAtHold = speech.stops
            viewModel.onDraftChange("câu sau")
            viewModel.retry()
            advanceUntilIdle()
            assertTrue(speech.stops > stopsAtHold)
            assertEquals(2, gateway.calls)
            assertEquals("câu sau", viewModel.state.value.draft)
            assertEquals(listOf("chào"), viewModel.state.value.lines.filter { it.role == "user" }.map { it.content })
            assertTrue(viewModel.state.value.canRetry)
            assertFalse(viewModel.state.value.sending)
        } finally {
            speech.release()
            advanceUntilIdle()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun fallbackReplaceFailure_keepsTranscriptDraftAndRetry() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val memory = MemoryChatHistoryStore(newId = { "install-0001" })
            memory.setChatPreferences(ChatPreferences(online = true, consentVersion = CHAT_CONSENT_VERSION))
            memory.append(ChatMessage("older", "user", "cũ", 1L))
            var failReplace = false
            val history = object : ChatHistoryStore by memory {
                override suspend fun replaceLine(previousId: String, message: ChatMessage) {
                    if (failReplace) error("replace failed")
                    memory.replaceLine(previousId, message)
                }
            }
            var calls = 0
            val gateway = object : CompanionChatGateway {
                override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                    calls += 1
                    return if (calls == 1) {
                        ChatResult.Failure("down")
                    } else {
                        ChatResult.Success(ChatMessage("srv-1", "assistant", "online lại", 99L))
                    }
                }
            }
            val viewModel = model(history, gateway, onlineAvailable = true)
            advanceUntilIdle()
            viewModel.onDraftChange("chào")
            viewModel.send()
            advanceUntilIdle()
            val before = viewModel.state.value.lines.map { it.id to it.content }
            val saved = history.lines()
            failReplace = true
            viewModel.onDraftChange("câu sau")
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(before, viewModel.state.value.lines.map { it.id to it.content })
            assertEquals(saved, history.lines())
            assertEquals("câu sau", viewModel.state.value.draft)
            assertFalse(viewModel.state.value.sending)
            assertTrue(viewModel.state.value.canRetry)
            assertEquals(ChatNotice.SEND_FAILED, viewModel.state.value.notice)
            assertEquals(2, calls)
            failReplace = false
            viewModel.retry()
            advanceUntilIdle()
            assertEquals("online lại", viewModel.state.value.lines.last().content)
            assertEquals("câu sau", viewModel.state.value.draft)
            assertFalse(viewModel.state.value.canRetry)
            assertEquals(null, viewModel.state.value.notice)
            assertEquals(viewModel.state.value.lines.map { it.content }, history.lines().map { it.content })
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun deleteScope_resolvesUnknownBeforeConfirmationAndStaysAtTheConfirmedScope() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            var legacy: Boolean? = null
            var remoteDeletes = 0
            suspend fun history(): ChatHistoryStore {
                val memory = MemoryChatHistoryStore(newId = { "install-lan" })
                memory.append(ChatMessage("kept", "user", "cũ", 1L))
                return object : ChatHistoryStore by memory {
                    override suspend fun privacyAccepted(): Boolean = legacy ?: error("legacy unread")
                }
            }
            fun vm(store: ChatHistoryStore) = model(
                store,
                CountingGateway(ChatResult.Failure("down")),
                onlineAvailable = true,
                deleteRemote = {
                    remoteDeletes += 1
                    true
                },
            )

            val unknownStore = history()
            val unknown = vm(unknownStore)
            advanceUntilIdle()
            assertFalse(unknown.state.value.serverHistoryScopeKnown)
            assertFalse(unknown.state.value.serverHistoryMayExist)
            assertEquals(ChatMode.OFFLINE, unknown.state.value.mode)
            assertFalse(unknown.state.value.consentGiven)
            unknown.deleteHistory()
            advanceUntilIdle()
            assertEquals(0, remoteDeletes)
            assertEquals(listOf("kept"), unknown.state.value.lines.map { it.id })
            legacy = true
            unknown.deleteHistory()
            advanceUntilIdle()
            assertTrue(unknown.state.value.serverHistoryScopeKnown)
            assertTrue(unknown.state.value.serverHistoryMayExist)
            assertEquals(0, remoteDeletes)
            assertEquals(listOf("kept"), unknownStore.lines().map { it.id })
            unknown.deleteHistory()
            advanceUntilIdle()
            assertEquals(1, remoteDeletes)
            assertTrue(unknown.state.value.lines.isEmpty())
            assertEquals(ChatDeleteOutcome.LOCAL_AND_REMOTE, unknown.state.value.deleteOutcome)
            assertEquals(0, unknownStore.chatPreferences().consentVersion)

            legacy = false
            remoteDeletes = 0
            val local = vm(history())
            advanceUntilIdle()
            assertTrue(local.state.value.serverHistoryScopeKnown)
            assertFalse(local.state.value.serverHistoryMayExist)
            legacy = true
            local.deleteHistory()
            advanceUntilIdle()
            assertEquals(0, remoteDeletes)
            assertEquals(ChatDeleteOutcome.LOCAL_ONLY, local.state.value.deleteOutcome)
            assertTrue(local.state.value.lines.isEmpty())

            legacy = true
            remoteDeletes = 0
            val remote = vm(history())
            advanceUntilIdle()
            assertTrue(remote.state.value.serverHistoryScopeKnown)
            assertTrue(remote.state.value.serverHistoryMayExist)
            legacy = false
            remote.deleteHistory()
            advanceUntilIdle()
            assertEquals(1, remoteDeletes)
            assertEquals(ChatDeleteOutcome.LOCAL_AND_REMOTE, remote.state.value.deleteOutcome)
        } finally {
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
            var scriptedCalls = 0
            val gateway = CountingGateway(ChatResult.Success(ChatMessage("srv-1", "assistant", "online", 2L)))
            val viewModel = model(
                history,
                gateway,
                onlineAvailable = true,
                scripted = object : CompanionChatGateway {
                    override suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
                        scriptedCalls += 1
                        error("scripted")
                    }
                },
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
            assertEquals(0, scriptedCalls)
            assertEquals(1, userAppends)
            fail = false
            viewModel.retry()
            advanceUntilIdle()
            assertEquals(1, gateway.calls)
            assertEquals(0, scriptedCalls)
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
        onlineAvailable: Boolean = false,
        scripted: CompanionChatGateway? = null,
        loaded: CompanionContext = context,
        contextLoader: ChatContextLoader? = null,
        onStop: () -> Unit = {},
        speech: SpeechEngine? = null,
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
            scripted = scripted ?: io.github.tavantuan24.asalife.platform.ScriptedCompanionChatGateway(),
            onlineAvailable = onlineAvailable,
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
