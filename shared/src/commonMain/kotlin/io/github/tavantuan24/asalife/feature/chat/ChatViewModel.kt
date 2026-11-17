package io.github.tavantuan24.asalife.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.data.remote.ChatContextLoader
import io.github.tavantuan24.asalife.domain.repository.CHAT_CONSENT_VERSION
import io.github.tavantuan24.asalife.domain.repository.ChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.ChatPreferences
import io.github.tavantuan24.asalife.platform.ChatIds
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.ScriptedCompanionChatGateway
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext
import kotlin.time.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val HomeChatViewModelKey = "home-chat"

class ChatViewModel(
    private val history: ChatHistoryStore,
    private val contextLoader: ChatContextLoader,
    private val gateway: CompanionChatGateway,
    private val speech: SpeechEngine,
    private val deleteRemote: suspend (String) -> Boolean,
    private val scripted: CompanionChatGateway = ScriptedCompanionChatGateway(),
    private val ids: () -> String = { ChatIds.new() },
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val onlineAvailable: Boolean = false,
) : ViewModel() {
    private val _state = MutableStateFlow(ChatPanelState(onlineAvailable = onlineAvailable))
    val state: StateFlow<ChatPanelState> = _state.asStateFlow()
    private val _historyCleared = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val historyCleared: SharedFlow<Unit> = _historyCleared.asSharedFlow()
    private var turn: Job? = null
    private var preferences = ChatPreferences()

    /** Cleared by an explicit stop (stop button, closing chat, leaving Home) so a late reply stays quiet. */
    private var autoSpeakArmed = false

    init {
        viewModelScope.launch {
            val lines = runCatching { history.lines() }.getOrDefault(emptyList())
            val auto = runCatching { history.autoRead() }.getOrDefault(false)
            preferences = runCatching { history.chatPreferences() }.getOrDefault(ChatPreferences())
            _state.update {
                it.copy(
                    lines = lines,
                    autoRead = auto,
                    mode = currentMode(),
                    shareProfile = preferences.shareProfile,
                    consentGiven = preferences.consented,
                )
            }
        }
    }

    private fun currentMode(): ChatMode =
        if (onlineAvailable && preferences.online && preferences.consented) ChatMode.ONLINE else ChatMode.OFFLINE

    fun onDraftChange(value: String) {
        _state.update { it.copy(draft = value.take(MAX_DRAFT)) }
    }

    /**
     * Notification drafts fill an empty composer. A draft the user already
     * started, and a send in flight, stay as they are.
     */
    fun applyNudgeDraft(draft: String?) {
        if (draft.isNullOrBlank()) return
        _state.update { state ->
            if (state.sending || state.draft.isNotBlank()) state
            else state.copy(draft = draft.take(MAX_DRAFT))
        }
    }

    fun send() {
        val text = _state.value.draft.trim()
        if (text.isEmpty() || _state.value.sending) return
        turn = viewModelScope.launch { deliver(text) }
    }

    /**
     * The only path to online chat. Consent appears here, never on a plain send.
     * [sendAfterConsent] is the chat action behind “Đồng ý và gửi”. Settings passes false.
     * A retained draft is not send intent.
     */
    fun requestOnline(sendAfterConsent: Boolean = false) {
        if (!onlineAvailable || _state.value.mode == ChatMode.ONLINE) return
        if (preferences.consented) {
            savePreferences(preferences.copy(online = true))
        } else {
            val sendDraft = sendAfterConsent && _state.value.draft.isNotBlank()
            _state.update { it.copy(privacyPrompt = true, pendingSend = sendDraft) }
        }
    }

    /** Chat’s consent button. Sends only when that action asked to send the draft. */
    fun acceptPrivacy() = finishConsent(send = _state.value.pendingSend)

    /** Cài đặt’s “Đồng ý”. Enables online and leaves the draft unsent. */
    fun acceptOnlineFromSettings() = finishConsent(send = false)

    private fun finishConsent(send: Boolean) {
        if (!onlineAvailable) {
            dismissPrivacy()
            return
        }
        savePreferences(preferences.copy(online = true, consentVersion = CHAT_CONSENT_VERSION))
        _state.update { it.copy(privacyPrompt = false, pendingSend = false) }
        val text = _state.value.draft.trim()
        if (send && text.isNotEmpty() && !_state.value.sending) send()
    }

    /** “Dùng ngoại tuyến”: nothing is stored and chat stays on the phone. */
    fun dismissPrivacy() {
        _state.update { it.copy(privacyPrompt = false, pendingSend = false) }
    }

    fun useOffline() {
        if (_state.value.mode == ChatMode.OFFLINE && !preferences.online) return
        savePreferences(preferences.copy(online = false))
    }

    fun setShareProfile(enabled: Boolean) {
        savePreferences(preferences.copy(shareProfile = enabled))
    }

    fun consumeDeleteOutcome() {
        _state.update { it.copy(deleteOutcome = null) }
    }

    private fun savePreferences(next: ChatPreferences) {
        preferences = next
        _state.update { it.copy(mode = currentMode(), shareProfile = next.shareProfile, consentGiven = next.consented) }
        viewModelScope.launch { runCatching { history.setChatPreferences(next) } }
    }

    fun retry() {
        val snapshot = _state.value
        if (!snapshot.canRetry || snapshot.sending) return
        autoSpeakArmed = true
        turn = viewModelScope.launch {
            _state.update { it.copy(sending = true, canRetry = false, notice = null) }
            finish(snapshot.lines)
        }
    }

    fun setAutoRead(enabled: Boolean) {
        _state.update { it.copy(autoRead = enabled) }
        viewModelScope.launch {
            val saved = runCatching { history.setAutoRead(enabled) }
            if (saved.isFailure) {
                val stored = runCatching { history.autoRead() }.getOrDefault(!enabled)
                _state.update { it.copy(autoRead = stored) }
                return@launch
            }
            if (!enabled) stopSpeech()
        }
    }

    fun speak(messageId: String) {
        val line = _state.value.lines.find { it.id == messageId && it.role == "assistant" } ?: return
        viewModelScope.launch { speakLine(line) }
    }

    fun stopSpeech() {
        autoSpeakArmed = false
        speech.stop()
        _state.update { it.copy(speakingId = null) }
    }

    fun deleteHistory() {
        val running = turn
        turn = null
        viewModelScope.launch {
            running?.cancel()
            running?.join()
            history.clear()
            speech.stop()
            _state.update {
                it.copy(lines = emptyList(), speakingId = null, canRetry = false, sending = false)
            }
            // Only a build with a server, used after consent, can hold server-side history.
            val outcome = if (!onlineAvailable || preferences.consentVersion <= 0) {
                ChatDeleteOutcome.LOCAL_ONLY
            } else {
                val installId = runCatching { history.installId() }.getOrDefault("")
                val remoteOk = installId.isNotBlank() &&
                    runCatching { deleteRemote(installId) }.getOrDefault(false)
                if (remoteOk) ChatDeleteOutcome.LOCAL_AND_REMOTE else ChatDeleteOutcome.REMOTE_FAILED
            }
            _state.update {
                it.copy(
                    notice = if (outcome == ChatDeleteOutcome.REMOTE_FAILED) ChatNotice.DELETE_FAILED else null,
                    deleteOutcome = outcome,
                )
            }
            if (outcome != ChatDeleteOutcome.REMOTE_FAILED) _historyCleared.tryEmit(Unit)
        }
    }

    override fun onCleared() {
        speech.stop()
    }

    private suspend fun deliver(text: String) {
        val user = ChatMessage(ids(), "user", text, clock())
        val soFar = _state.value.lines + user
        // A new message interrupts whatever Asa is still reading.
        speech.stop()
        autoSpeakArmed = true
        _state.update {
            it.copy(speakingId = null, draft = "", sending = true, lines = soFar, canRetry = false, notice = null, privacyPrompt = false)
        }
        history.append(user)
        finish(soFar)
    }

    private suspend fun finish(soFar: List<ChatMessage>) {
        val online = _state.value.mode == ChatMode.ONLINE
        val result = if (online) reply(soFar, loadContext()) else offlineReply(soFar, loadContext())
        when (result) {
            is ChatResult.Success -> appendAssistant(result.message, offline = false)
            is ChatResult.OfflineFallback -> appendAssistant(result.message, offline = true)
            is ChatResult.Failure, is ChatResult.Unsupported -> {
                _state.update { it.copy(sending = false, notice = ChatNotice.SEND_FAILED, canRetry = true) }
            }
        }
    }

    private suspend fun appendAssistant(message: ChatMessage, offline: Boolean) {
        if (!coroutineContext.isActive) return
        history.append(message)
        if (!coroutineContext.isActive) return
        val auto = _state.value.autoRead
        _state.update {
            it.copy(
                lines = it.lines + message,
                sending = false,
                notice = if (offline) ChatNotice.OFFLINE else null,
                canRetry = false,
            )
        }
        if (auto && autoSpeakArmed) speakLine(message)
    }

    private suspend fun speakLine(message: ChatMessage) {
        _state.update { state ->
            state.copy(speakingId = message.id, notice = state.notice.takeUnless { it == ChatNotice.TTS_UNAVAILABLE })
        }
        when (speech.speak(message.content)) {
            SpeechResult.Success -> Unit
            is SpeechResult.Failure, is SpeechResult.Unsupported -> {
                _state.update { it.copy(speakingId = null, notice = ChatNotice.TTS_UNAVAILABLE) }
            }
        }
    }

    /** Offline mode never touches the network gateway. */
    private suspend fun offlineReply(messages: List<ChatMessage>, context: CompanionContext): ChatResult = try {
        when (val local = scripted.reply(messages, context)) {
            is ChatResult.OfflineFallback -> ChatResult.Success(local.message)
            else -> local
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        ChatResult.Failure(error.message ?: "chat_failed")
    }

    /** Optional profile fields leave the phone only when the user asked for it. */
    private suspend fun loadContext(): CompanionContext = scoped(
        try {
            contextLoader.load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            CompanionContext(
                displayName = "bạn",
                coinBalance = 0L,
                equippedAssetKey = null,
                todaySummary = "Chưa có tóm tắt nhiệm vụ.",
            )
        },
    )

    private fun scoped(context: CompanionContext): CompanionContext =
        if (preferences.shareProfile) {
            context
        } else {
            context.copy(gender = null, ageYears = null, occupation = null, workSchedule = null)
        }

    private suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
        val result = try {
            gateway.reply(messages, context)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            ChatResult.Failure(error.message ?: "chat_failed")
        }
        return when (result) {
            is ChatResult.Success, is ChatResult.OfflineFallback -> result
            is ChatResult.Failure, is ChatResult.Unsupported -> {
                when (val fallback = scripted.reply(messages, context)) {
                    is ChatResult.Success -> ChatResult.OfflineFallback(fallback.message)
                    else -> fallback
                }
            }
        }
    }

    private companion object {
        const val MAX_DRAFT = 2000
    }
}
