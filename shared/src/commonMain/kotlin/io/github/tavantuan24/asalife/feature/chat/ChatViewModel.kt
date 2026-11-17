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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    private val _state = MutableStateFlow(
        ChatPanelState(
            onlineAvailable = onlineAvailable,
            preferencesStatus = ChatPreferencesStatus.LOADING,
        ),
    )
    val state: StateFlow<ChatPanelState> = _state.asStateFlow()
    private val _historyCleared = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val historyCleared: SharedFlow<Unit> = _historyCleared.asSharedFlow()
    private var turn: Job? = null
    private val preferenceGate = Mutex()
    private val pendingPreferenceChanges = ArrayList<(ChatPreferences) -> ChatPreferences>()
    private var desired = ChatPreferences()
    private var confirmed = ChatPreferences()
    private var preferencesLoaded = false
    private var preferenceLoadFailed = false
    private var preferenceSaveFailed = false
    private var preferenceSaving = false
    /** Set only by chat's "Đồng ý và gửi". Cleared once that send is released or dropped. */
    private var sendAfterPersist = false

    /** Cleared by an explicit stop (stop button, closing chat, leaving Home) so a late reply stays quiet. */
    private var autoSpeakArmed = false

    init {
        viewModelScope.launch {
            val lines = runCatching { history.lines() }.getOrDefault(emptyList())
            val auto = runCatching { history.autoRead() }.getOrDefault(false)
            _state.update { it.copy(lines = lines, autoRead = auto) }
            readPreferences()
        }
    }

    private fun effectiveOnlineLocked(): Boolean =
        onlineAvailable && preferencesLoaded && !preferenceLoadFailed &&
            desired.online && desired.consented &&
            confirmed.online && confirmed.consented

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
        if (!preferencesLoaded || preferenceLoadFailed) return
        if (desired.consented) {
            if (desired.online && _state.value.preferencesStatus == ChatPreferencesStatus.SAVED) return
            updatePreferences { it.copy(online = true) }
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
        _state.update { it.copy(privacyPrompt = false, pendingSend = false) }
        updatePreferences(sendAfter = send) { it.copy(online = true, consentVersion = CHAT_CONSENT_VERSION) }
    }

    /** “Dùng ngoại tuyến”: nothing is stored and chat stays on the phone. */
    fun dismissPrivacy() {
        _state.update { it.copy(privacyPrompt = false, pendingSend = false) }
        viewModelScope.launch {
            preferenceGate.withLock { sendAfterPersist = false }
        }
    }

    fun useOffline() {
        if (
            preferencesLoaded &&
            !desired.online &&
            _state.value.mode == ChatMode.OFFLINE &&
            _state.value.preferencesStatus == ChatPreferencesStatus.SAVED
        ) {
            return
        }
        updatePreferences(clearSend = true) { it.copy(online = false) }
    }

    fun setShareProfile(enabled: Boolean) {
        if (
            preferencesLoaded &&
            desired.shareProfile == enabled &&
            _state.value.preferencesStatus == ChatPreferencesStatus.SAVED
        ) {
            return
        }
        updatePreferences { it.copy(shareProfile = enabled) }
    }

    fun consumeDeleteOutcome() {
        _state.update { it.copy(deleteOutcome = null) }
    }

    /**
     * Retries a failed preference load or the latest unsaved choice.
     * A chat send that was waiting on consent runs only after that write succeeds.
     */
    fun retryChatPreferences() {
        viewModelScope.launch {
            val action = preferenceGate.withLock {
                when {
                    !preferencesLoaded && preferenceLoadFailed -> {
                        preferenceLoadFailed = false
                        publishPreferencesLocked()
                        PreferenceFollowUp.LOAD
                    }
                    preferencesLoaded && (preferenceSaveFailed || desired != confirmed) -> {
                        if (preferenceSaving) {
                            PreferenceFollowUp.NONE
                        } else {
                            preferenceSaveFailed = false
                            preferenceSaving = true
                            publishPreferencesLocked()
                            PreferenceFollowUp.SAVE
                        }
                    }
                    else -> PreferenceFollowUp.NONE
                }
            }
            when (action) {
                PreferenceFollowUp.LOAD -> readPreferences()
                PreferenceFollowUp.SAVE -> persistPreferences()
                PreferenceFollowUp.NONE -> Unit
            }
        }
    }

    fun retry() {
        val status = _state.value.preferencesStatus
        if (status == ChatPreferencesStatus.UNSAVED || status == ChatPreferencesStatus.LOAD_FAILED) {
            retryChatPreferences()
            return
        }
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
            val consentVersion = preferenceGate.withLock { confirmed.consentVersion }
            history.clear()
            speech.stop()
            _state.update {
                it.copy(lines = emptyList(), speakingId = null, canRetry = false, sending = false)
            }
            // Only a build with a server, used after consent, can hold server-side history.
            val outcome = if (!onlineAvailable || consentVersion <= 0) {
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
        val raw = loadRawContext()
        val result = if (onlineNow()) reply(soFar, raw) else offlineReply(soFar, raw)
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
    private suspend fun offlineReply(messages: List<ChatMessage>, raw: CompanionContext): ChatResult = try {
        val context = permittedContext(raw)
        when (val local = scripted.reply(messages, context)) {
            is ChatResult.OfflineFallback -> ChatResult.Success(local.message)
            else -> local
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        ChatResult.Failure(error.message ?: "chat_failed")
    }

    /** Optional profile fields are decided again immediately before the gateway sees them. */
    private suspend fun loadRawContext(): CompanionContext = try {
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
    }

    private suspend fun onlineNow(): Boolean = preferenceGate.withLock { effectiveOnlineLocked() }

    private suspend fun permittedContext(raw: CompanionContext): CompanionContext =
        preferenceGate.withLock { permittedLocked(raw) }

    private fun permittedLocked(raw: CompanionContext): CompanionContext =
        if (effectiveShareLocked()) {
            raw
        } else {
            raw.copy(gender = null, ageYears = null, occupation = null, workSchedule = null)
        }

    private suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
        val (online, permitted) = preferenceGate.withLock {
            effectiveOnlineLocked() to permittedLocked(context)
        }
        if (!online) return offlineReply(messages, context)
        val result = try {
            gateway.reply(messages, permitted)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            ChatResult.Failure(error.message ?: "chat_failed")
        }
        return when (result) {
            is ChatResult.Success, is ChatResult.OfflineFallback -> result
            is ChatResult.Failure, is ChatResult.Unsupported -> {
                when (val fallback = scripted.reply(messages, permitted)) {
                    is ChatResult.Success -> ChatResult.OfflineFallback(fallback.message)
                    else -> fallback
                }
            }
        }
    }

    private fun effectiveShareLocked(): Boolean =
        preferencesLoaded && !preferenceLoadFailed && desired.shareProfile && confirmed.shareProfile

    private fun publishPreferencesLocked() {
        val online = effectiveOnlineLocked()
        _state.update { state ->
            state.copy(
                mode = if (online) ChatMode.ONLINE else ChatMode.OFFLINE,
                shareProfile = desired.shareProfile,
                consentGiven = confirmed.consented,
                onlineSelected = desired.online && desired.consented,
                preferencesStatus = when {
                    !preferencesLoaded && preferenceLoadFailed -> ChatPreferencesStatus.LOAD_FAILED
                    !preferencesLoaded -> ChatPreferencesStatus.LOADING
                    preferenceSaveFailed -> ChatPreferencesStatus.UNSAVED
                    preferenceSaving -> ChatPreferencesStatus.SAVING
                    else -> ChatPreferencesStatus.SAVED
                },
            )
        }
    }

    private fun updatePreferences(
        sendAfter: Boolean = false,
        clearSend: Boolean = false,
        change: (ChatPreferences) -> ChatPreferences,
    ) {
        viewModelScope.launch {
            val persistNow = preferenceGate.withLock {
                if (clearSend) sendAfterPersist = false
                if (sendAfter) sendAfterPersist = true
                if (!preferencesLoaded) {
                    pendingPreferenceChanges.add(change)
                    desired = change(desired)
                    publishPreferencesLocked()
                    false
                } else {
                    desired = change(desired)
                    preferenceSaveFailed = false
                    if (preferenceSaving) {
                        publishPreferencesLocked()
                        false
                    } else {
                        preferenceSaving = true
                        publishPreferencesLocked()
                        true
                    }
                }
            }
            if (persistNow) persistPreferences()
        }
    }

    private suspend fun readPreferences() {
        val snapshot = try {
            history.chatPreferences()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            preferenceGate.withLock {
                if (!preferencesLoaded) {
                    preferenceLoadFailed = true
                    publishPreferencesLocked()
                }
            }
            return
        }
        val persistNow = preferenceGate.withLock {
            preferencesLoaded = true
            preferenceLoadFailed = false
            var next = snapshot
            while (pendingPreferenceChanges.isNotEmpty()) {
                next = pendingPreferenceChanges.removeAt(0).invoke(next)
            }
            desired = next
            confirmed = snapshot
            if (next == snapshot) {
                preferenceSaveFailed = false
                preferenceSaving = false
                publishPreferencesLocked()
                false
            } else {
                preferenceSaveFailed = false
                preferenceSaving = true
                publishPreferencesLocked()
                true
            }
        }
        if (persistNow) persistPreferences()
    }

    /** Writes the latest desired choice, then writes again if a newer choice arrived mid-write. */
    private suspend fun persistPreferences() {
        while (true) {
            val snapshot = preferenceGate.withLock { desired }
            try {
                history.setChatPreferences(snapshot)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                preferenceGate.withLock {
                    preferenceSaving = false
                    preferenceSaveFailed = true
                    publishPreferencesLocked()
                }
                return
            }
            val send = preferenceGate.withLock {
                if (desired != snapshot) {
                    null
                } else {
                    confirmed = snapshot
                    preferenceSaving = false
                    preferenceSaveFailed = false
                    val shouldSend = sendAfterPersist
                    sendAfterPersist = false
                    publishPreferencesLocked()
                    shouldSend
                }
            }
            if (send == null) continue
            if (send) sendSavedDraft()
            return
        }
    }

    private fun sendSavedDraft() {
        val text = _state.value.draft.trim()
        if (text.isNotEmpty() && !_state.value.sending && _state.value.mode == ChatMode.ONLINE) send()
    }

    private companion object {
        const val MAX_DRAFT = 2000
    }
}

private enum class PreferenceFollowUp { LOAD, SAVE, NONE }
