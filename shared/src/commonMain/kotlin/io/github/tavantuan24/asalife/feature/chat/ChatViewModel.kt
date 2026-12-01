package io.github.tavantuan24.asalife.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.data.remote.ChatContextLoader
import io.github.tavantuan24.asalife.domain.chat.ChatActionApplier
import io.github.tavantuan24.asalife.domain.chat.ChatActionOutcome
import io.github.tavantuan24.asalife.domain.repository.CHAT_CONSENT_VERSION
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.domain.chat.ChatSummarizer
import io.github.tavantuan24.asalife.domain.repository.ChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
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
import kotlinx.coroutines.withContext

const val HomeChatViewModelKey = "home-chat"

/** A card in one of these states takes no more taps. */
private val FINAL_ACTION_STATES = setOf(ChatActionState.SAVING, ChatActionState.SAVED, ChatActionState.DISMISSED)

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
    /** Saves a card the user confirmed; null where chat cannot change alarms. */
    private val actions: ChatActionApplier? = null,
    /** What Asa remembers; null where chat keeps no memory. */
    private val memory: ChatMemoryStore? = null,
    /** Folds old lines into the kept summary after online replies; null where chat keeps no summary. */
    private val summarizer: ChatSummarizer? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(
        ChatPanelState(
            onlineAvailable = onlineAvailable,
            preferencesStatus = ChatPreferencesStatus.LOADING,
            serverHistoryScopeKnown = !onlineAvailable,
        ),
    )
    val state: StateFlow<ChatPanelState> = _state.asStateFlow()
    private val _historyCleared = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val historyCleared: SharedFlow<Unit> = _historyCleared.asSharedFlow()
    private var turn: Job? = null
    private val rememberedReplies = HashSet<String>()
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
    /** Draft accepted with that consent. A later edit drops the deferred send. */
    private var pendingSendText: String? = null

    /** Cleared by an explicit stop (stop button, closing chat, leaving Home) so a late reply stays quiet. */
    private var autoSpeakArmed = false
    /** Assistant fallback a retry replaces. Null when the failed turn has no reply yet. */
    private var retryFallbackId: String? = null
    /** User row for the send in flight. Kept until append succeeds so a failed write can be retried. */
    private var pendingUser: PendingUserSend? = null
    /** Reply already returned by the gateway, until its first append succeeds. */
    private var pendingAssistant: PendingAssistantWrite? = null
    /** One send or retry at a time. Released when the reply is published, before readout. */
    private var turnActive = false
    /** In-flight readout. Cancelled independently of the send so playback cannot block Send or Retry. */
    private var readout: Job? = null
    /** Legacy privacy flag. It never authorizes a send; it only means older server history may exist. */
    private var legacyPrivacyAccepted = false
    /** False until privacyAccepted() has returned. A failed read is unknown, not local-only. */
    private var legacyPrivacyKnown = false

    init {
        viewModelScope.launch {
            val lines = runCatching { history.lines() }.getOrDefault(emptyList())
            val auto = runCatching { history.autoRead() }.getOrDefault(false)
            val ids = lines.map { it.id }.toSet()
            val notes = runCatching { memory?.list().orEmpty() }.getOrDefault(emptyList())
                .filter { it.sourceMessageId in ids }
                .groupBy({ it.sourceMessageId!! }, { ChatMemoryNoteUi(ChatMemoryNote.Saved(it.id, it.kind, it.text)) })
            _state.update { it.copy(lines = lines, autoRead = auto, memoryNotes = notes) }
            readPreferences()
        }
    }

    private fun effectiveOnlineLocked(): Boolean =
        onlineAvailable && preferencesLoaded && !preferenceLoadFailed &&
            desired.online && desired.consented &&
            confirmed.online && confirmed.consented

    fun onDraftChange(value: String) {
        val next = value.take(MAX_DRAFT)
        _state.update { it.copy(draft = next) }
        if (pendingSendText != null && next.trim() != pendingSendText) {
            pendingSendText = null
            viewModelScope.launch {
                preferenceGate.withLock {
                    if (pendingSendText == null) sendAfterPersist = false
                }
            }
        }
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

    /** Saves the change offered with [messageId]. Only a tap on Lưu gets here. */
    fun confirmAction(messageId: String) {
        val applier = actions ?: return
        val action = _state.value.lines.firstOrNull { it.id == messageId }?.action ?: return
        if (_state.value.actionStates[messageId] in FINAL_ACTION_STATES) return
        _state.update { it.copy(actionStates = it.actionStates + (messageId to ChatActionState.SAVING)) }
        viewModelScope.launch {
            val done = when (applier.apply(action)) {
                ChatActionOutcome.SAVED -> ChatActionState.SAVED
                ChatActionOutcome.NEEDS_EXACT_ALARM -> ChatActionState.NEEDS_EXACT_ALARM
                ChatActionOutcome.LIMIT -> ChatActionState.LIMIT
                ChatActionOutcome.GONE -> ChatActionState.GONE
                ChatActionOutcome.FAILED -> ChatActionState.FAILED
            }
            _state.update { it.copy(actionStates = it.actionStates + (messageId to done)) }
        }
    }

    /** Bỏ under a memory note: undoes what that reply did, unless the user changed the memory since. */
    fun undoMemory(messageId: String, memoryId: String) {
        val store = memory ?: return
        viewModelScope.launch {
            val undone = runCatching { store.undo(memoryId, messageId) }.getOrDefault(false)
            // Refused means the memory was edited or deleted since (Cài đặt); say so instead of a dead Bỏ.
            _state.update { state ->
                val notes = state.memoryNotes[messageId] ?: return@update state
                val marked = notes.map { ui ->
                    val note = ui.note
                    when {
                        note !is ChatMemoryNote.Saved || note.memoryId != memoryId -> ui
                        undone -> ui.copy(undone = true)
                        else -> ui.copy(changed = true)
                    }
                }
                state.copy(memoryNotes = state.memoryNotes + (messageId to marked))
            }
        }
    }

    fun dismissAction(messageId: String) {
        if (_state.value.actionStates[messageId] in FINAL_ACTION_STATES) return
        _state.update { it.copy(actionStates = it.actionStates + (messageId to ChatActionState.DISMISSED)) }
    }

    fun send() {
        val text = _state.value.draft.trim()
        if (text.isEmpty() || _state.value.sending || turnActive) return
        // Online permission is captured here. A later opt-in must not upgrade this turn.
        val onlineAtInvoke = _state.value.mode == ChatMode.ONLINE
        val pending = pendingUser
        if (pending != null && pending.message.content == text) {
            launchTurn { retryPendingUser(pending) }
            return
        }
        pendingUser = null
        pendingAssistant = null
        launchTurn(dismissPrivacy = true) { deliver(text, onlineAtInvoke) }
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
            // The owner dropped the consent dialog: choosing online is the consent; Cài đặt still lists what is sent.
            finishConsent(send = sendAfterConsent && _state.value.draft.isNotBlank())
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
        val accepted = _state.value.draft.trim().takeIf { send && it.isNotEmpty() }
        _state.update { it.copy(privacyPrompt = false, pendingSend = false) }
        updatePreferences(sendAfter = accepted != null, acceptedText = accepted) {
            it.copy(online = true, consentVersion = CHAT_CONSENT_VERSION)
        }
    }

    /** “Dùng ngoại tuyến”: nothing is stored and chat stays on the phone. */
    fun dismissPrivacy() {
        _state.update { it.copy(privacyPrompt = false, pendingSend = false) }
        viewModelScope.launch {
            preferenceGate.withLock {
                sendAfterPersist = false
                pendingSendText = null
            }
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
        if (_state.value.sending || turnActive) return
        pendingUser?.let { pending ->
            launchTurn { retryPendingUser(pending) }
            return
        }
        pendingAssistant?.let { pending ->
            launchTurn { retryPendingAssistant(pending) }
            return
        }
        val snapshot = _state.value
        if (!snapshot.canRetry) return
        val onlineAtInvoke = snapshot.mode == ChatMode.ONLINE
        val replaceFallbackId = retryFallbackId
        launchTurn {
            autoSpeakArmed = true
            silence()
            finish(snapshot.lines, onlineAtInvoke, replaceFallbackId)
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
        readAloud(line)
    }

    fun stopSpeech() {
        autoSpeakArmed = false
        silence()
        _state.update { it.copy(speakingId = null) }
    }

    /** Reads legacy acceptance again. Does not delete. Confirmation stays closed until the scope is known. */
    fun resolveServerHistoryScope() {
        if (!_state.value.onlineAvailable || _state.value.serverHistoryScopeKnown) return
        viewModelScope.launch { refreshServerHistoryScope() }
    }

    fun deleteHistory() {
        val snapshot = _state.value
        if (snapshot.onlineAvailable && !snapshot.serverHistoryScopeKnown) {
            resolveServerHistoryScope()
            return
        }
        // The dialog is showing this scope. A later read must not widen or shrink it.
        val includeRemote = snapshot.serverHistoryMayExist
        val running = turn
        turn = null
        autoSpeakArmed = false
        viewModelScope.launch {
            // Consent can still be waiting to send the accepted draft. Deletion has
            // to drop that request before the transcript is cleared, or a later
            // preference retry / a held write finishing would put the draft back.
            preferenceGate.withLock {
                sendAfterPersist = false
                pendingSendText = null
            }
            running?.cancel()
            running?.join()
            silence()
            _state.update { it.copy(speakingId = null, sending = false) }
            val cleared = try {
                history.clear()
                true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                coroutineContext.ensureActive()
                false
            }
            if (!cleared) {
                _state.update {
                    it.copy(
                        sending = false,
                        speakingId = null,
                        notice = ChatNotice.LOCAL_DELETE_FAILED,
                        deleteOutcome = ChatDeleteOutcome.LOCAL_FAILED,
                    )
                }
                return@launch
            }
            // Only a confirmed clear drops the unsaved send/reply; a failed one keeps Retry honest.
            pendingUser = null
            pendingAssistant = null
            retryFallbackId = null
            _state.update {
                it.copy(lines = emptyList(), speakingId = null, canRetry = false, sending = false, notice = null, memoryNotes = emptyMap())
            }
            // The summary is made of the deleted lines; memories stay until deleted in Cài đặt.
            runCatching { memory?.clearSummary() }
            val outcome = if (!includeRemote) {
                ChatDeleteOutcome.LOCAL_ONLY
            } else {
                val installId = try {
                    history.installId()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    ""
                }
                val remoteOk = installId.isNotBlank() && deleteRemoteSafely(installId)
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
        silence()
    }

    /**
     * Marks the composer busy before the coroutine starts.
     * The submitted draft stays until that user row is stored.
     */
    private fun launchTurn(dismissPrivacy: Boolean = false, block: suspend () -> Unit) {
        turnActive = true
        _state.update { state ->
            state.copy(
                sending = true,
                canRetry = false,
                notice = null,
                speakingId = null,
                privacyPrompt = if (dismissPrivacy) false else state.privacyPrompt,
            )
        }
        turn = viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                _state.update { it.copy(sending = false) }
                throw cancelled
            } finally {
                turnActive = false
            }
        }
    }

    private suspend fun deliver(text: String, onlineAtInvoke: Boolean) {
        coroutineContext.ensureActive()
        if (_state.value.draft.trim() != text) {
            _state.update { it.copy(sending = false) }
            return
        }
        retryFallbackId = null
        val user = ChatMessage(ids(), "user", text, clock())
        pendingUser = PendingUserSend(user, onlineAtInvoke)
        // A new message interrupts whatever Asa is still reading.
        silence()
        autoSpeakArmed = true
        if (!storeUser(user)) return
        pendingUser = null
        acceptSubmittedDraft(text, user)
        finish(_state.value.lines, onlineAtInvoke)
    }

    private suspend fun retryPendingUser(pending: PendingUserSend) {
        coroutineContext.ensureActive()
        silence()
        autoSpeakArmed = true
        if (!storeUser(pending.message)) return
        pendingUser = null
        acceptSubmittedDraft(pending.message.content, pending.message)
        finish(_state.value.lines, pending.onlineAtInvoke)
    }

    /** Clears only the draft that was stored. Typing during the write keeps the replacement. */
    private fun acceptSubmittedDraft(text: String, user: ChatMessage) {
        _state.update { state ->
            val draft = if (state.draft.trim() == text) "" else state.draft
            state.copy(lines = state.lines + user, draft = draft)
        }
    }

    private suspend fun storeUser(user: ChatMessage): Boolean {
        try {
            history.append(user)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            coroutineContext.ensureActive()
            _state.update { it.copy(sending = false, canRetry = true, notice = ChatNotice.SEND_FAILED) }
            return false
        }
        return true
    }

    private suspend fun retryPendingAssistant(pending: PendingAssistantWrite) {
        coroutineContext.ensureActive()
        autoSpeakArmed = true
        silence()
        val saved = try {
            history.lines()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            coroutineContext.ensureActive()
            _state.update { it.copy(sending = false, canRetry = true, notice = ChatNotice.SEND_FAILED) }
            return
        }
        if (!sameTurnTail(saved, pending)) {
            // History moved. Keep the reply identity, but do not rewrite unrelated rows.
            _state.update { it.copy(sending = false, canRetry = true, notice = ChatNotice.SEND_FAILED) }
            return
        }
        if (saved.none { it.id == pending.message.id }) {
            try {
                history.append(pending.message)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                coroutineContext.ensureActive()
                _state.update { it.copy(sending = false, canRetry = true, notice = ChatNotice.SEND_FAILED) }
                return
            }
        }
        pendingAssistant = null
        val lines = _state.value.lines
        val next = if (lines.any { it.id == pending.message.id }) lines else lines + pending.message
        publishSavedAssistant(pending.message, next, pending.offline, pending.allowRetry)
    }

    /**
     * True when the turn is still the last user row and nothing but this reply was stored after it.
     * The reply itself may already be there if its append threw after writing.
     */
    private fun sameTurnTail(saved: List<ChatMessage>, pending: PendingAssistantWrite): Boolean {
        val savedIds = saved.map { it.id }
        val shownIds = _state.value.lines.map { it.id }
        if (savedIds != shownIds && savedIds != shownIds + pending.message.id) return false
        val turnIndex = saved.indexOfLast { it.id == pending.turnId && it.role == "user" }
        if (turnIndex < 0) return false
        if (saved.indexOfLast { it.role == "user" } != turnIndex) return false
        val tail = savedIds.drop(turnIndex + 1)
        return tail.isEmpty() || tail == listOf(pending.message.id)
    }

    private suspend fun finish(
        soFar: List<ChatMessage>,
        onlineAtInvoke: Boolean,
        replaceFallbackId: String? = null,
    ) {
        val transcript = if (replaceFallbackId == null) {
            soFar
        } else {
            soFar.filterNot { it.id == replaceFallbackId }
        }
        val raw = loadRawContext()
        // Current permissions may only narrow the authorization captured at Send or Retry.
        val result = if (onlineAtInvoke && onlineNow()) reply(transcript, raw) else offlineReply(transcript, raw)
        when (result) {
            is ChatResult.Success -> publishAssistant(result.message, offline = false, replaceFallbackId, allowRetry = false)
            is ChatResult.OfflineFallback -> publishAssistant(result.message, offline = true, replaceFallbackId, allowRetry = true)
            is ChatResult.Failure, is ChatResult.Unsupported -> {
                _state.update { it.copy(sending = false, notice = ChatNotice.SEND_FAILED, canRetry = true) }
            }
        }
    }

    private suspend fun publishAssistant(
        message: ChatMessage,
        offline: Boolean,
        replaceFallbackId: String?,
        allowRetry: Boolean,
    ) {
        if (!coroutineContext.isActive) {
            _state.update { it.copy(sending = false) }
            return
        }
        val shown = if (replaceFallbackId != null && allowRetry) message.copy(id = replaceFallbackId) else message
        val next = _state.value.lines.let { lines ->
            if (replaceFallbackId == null) {
                lines + shown
            } else {
                val index = lines.indexOfFirst { it.id == replaceFallbackId }
                if (index < 0) lines + shown else lines.toMutableList().apply { this[index] = shown }
            }
        }
        if (replaceFallbackId == null) {
            val turnId = _state.value.lines.lastOrNull { it.role == "user" }?.id
            try {
                history.append(shown)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                coroutineContext.ensureActive()
                pendingAssistant = turnId?.let { PendingAssistantWrite(shown, offline, allowRetry, it) }
                retryFallbackId = null
                _state.update {
                    it.copy(
                        sending = false,
                        canRetry = pendingAssistant != null,
                        notice = ChatNotice.SEND_FAILED,
                    )
                }
                return
            }
            pendingAssistant = null
            publishSavedAssistant(shown, next, offline, allowRetry)
            return
        }
        try {
            // One row, one transaction. A failed insert or a process death must not wipe the
            // rest of the transcript the way clear-then-append did.
            withContext(NonCancellable) {
                history.replaceLine(replaceFallbackId, shown)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            coroutineContext.ensureActive()
            retryFallbackId = replaceFallbackId
            _state.update {
                it.copy(sending = false, canRetry = true, notice = ChatNotice.SEND_FAILED)
            }
            return
        }
        if (!coroutineContext.isActive) return
        publishSavedAssistant(shown, next, offline, allowRetry)
    }

    private fun publishSavedAssistant(
        shown: ChatMessage,
        next: List<ChatMessage>,
        offline: Boolean,
        allowRetry: Boolean,
    ) {
        pendingAssistant = null
        retryFallbackId = if (allowRetry) shown.id else null
        val auto = _state.value.autoRead
        _state.update {
            it.copy(
                lines = next,
                sending = false,
                notice = if (offline) ChatNotice.OFFLINE else null,
                canRetry = allowRetry,
            )
        }
        if (auto && autoSpeakArmed) readAloud(shown)
        if (!offline) rememberFrom(shown)
    }

    /** Applies the memory changes of a saved online reply, once per reply. */
    private fun rememberFrom(shown: ChatMessage) {
        if (!rememberedReplies.add(shown.id)) return
        val store = memory
        viewModelScope.launch {
            if (store != null && shown.memory.isNotEmpty()) {
                val notes = runCatching { store.apply(shown.memory, shown.id, clock()) }.getOrDefault(emptyList())
                if (notes.isNotEmpty()) {
                    _state.update { it.copy(memoryNotes = it.memoryNotes + (shown.id to notes.map { note -> ChatMemoryNoteUi(note) })) }
                }
            }
            // After the memory write, so the fold sees the same memory list the next message will.
            runCatching { summarizer?.maybeSummarize() }
        }
    }

    private fun readAloud(message: ChatMessage) {
        readout?.cancel()
        speech.stop()
        readout = viewModelScope.launch { speakLine(message) }
    }

    private fun silence() {
        readout?.cancel()
        readout = null
        speech.stop()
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
                serverHistoryMayExist = onlineAvailable && (legacyPrivacyAccepted || confirmed.consentVersion > 0),
                serverHistoryScopeKnown = !onlineAvailable ||
                    legacyPrivacyAccepted ||
                    confirmed.consentVersion > 0 ||
                    (preferencesLoaded && legacyPrivacyKnown),
                preferencesStatus = when {
                    !preferencesLoaded && preferenceLoadFailed -> ChatPreferencesStatus.LOAD_FAILED
                    !preferencesLoaded -> ChatPreferencesStatus.LOADING
                    preferenceSaving -> ChatPreferencesStatus.SAVING
                    preferenceSaveFailed || desired != confirmed -> ChatPreferencesStatus.UNSAVED
                    else -> ChatPreferencesStatus.SAVED
                },
            )
        }
    }

    private fun updatePreferences(
        sendAfter: Boolean = false,
        clearSend: Boolean = false,
        acceptedText: String? = null,
        change: (ChatPreferences) -> ChatPreferences,
    ) {
        viewModelScope.launch {
            val persistNow = preferenceGate.withLock {
                if (clearSend) {
                    sendAfterPersist = false
                    pendingSendText = null
                }
                if (sendAfter && !acceptedText.isNullOrBlank()) {
                    sendAfterPersist = true
                    pendingSendText = acceptedText
                }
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
            val legacy = readLegacyPrivacy()
            preferenceGate.withLock {
                if (legacy != null) {
                    legacyPrivacyAccepted = legacy
                    legacyPrivacyKnown = true
                }
                if (!preferencesLoaded) {
                    preferenceLoadFailed = true
                    publishPreferencesLocked()
                }
            }
            return
        }
        val legacy = readLegacyPrivacy()
        val persistNow = preferenceGate.withLock {
            if (legacy != null) {
                legacyPrivacyAccepted = legacy
                legacyPrivacyKnown = true
            }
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
                preferenceGate.withLock {
                    preferenceSaving = false
                    publishPreferencesLocked()
                }
                throw cancelled
            } catch (_: Exception) {
                preferenceGate.withLock {
                    preferenceSaving = false
                    preferenceSaveFailed = true
                    publishPreferencesLocked()
                }
                return
            }
            var accepted: String? = null
            val action = preferenceGate.withLock {
                // Every successful write is the new confirmation, even if a newer desire is queued.
                confirmed = snapshot
                if (desired != snapshot) {
                    publishPreferencesLocked()
                    PreferenceWriteResult.AGAIN
                } else {
                    preferenceSaving = false
                    preferenceSaveFailed = false
                    val text = pendingSendText
                    val shouldSend = sendAfterPersist &&
                        !text.isNullOrEmpty() &&
                        _state.value.draft.trim() == text
                    sendAfterPersist = false
                    pendingSendText = null
                    publishPreferencesLocked()
                    accepted = if (shouldSend) text else null
                    if (shouldSend) PreferenceWriteResult.SEND else PreferenceWriteResult.STOP
                }
            }
            when (action) {
                PreferenceWriteResult.AGAIN -> continue
                PreferenceWriteResult.STOP -> return
                PreferenceWriteResult.SEND -> {
                    sendAccepted(accepted!!)
                    return
                }
            }
        }
    }

    /** Sends only the text accepted with consent, and only if that text is still the draft. */
    private fun sendAccepted(text: String) {
        val state = _state.value
        if (state.sending || state.mode != ChatMode.ONLINE || state.draft.trim() != text || turnActive) return
        pendingUser = null
        pendingAssistant = null
        launchTurn { deliver(text, onlineAtInvoke = true) }
    }

    /** A later successful read can make the scope known. A failure leaves the previous answer. */
    private suspend fun refreshServerHistoryScope() {
        val legacy = readLegacyPrivacy()
        preferenceGate.withLock {
            if (legacy != null) {
                legacyPrivacyAccepted = legacy
                legacyPrivacyKnown = true
                publishPreferencesLocked()
            }
        }
    }

    private suspend fun readLegacyPrivacy(): Boolean? = try {
        history.privacyAccepted()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private suspend fun deleteRemoteSafely(installId: String): Boolean = try {
        deleteRemote(installId)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        false
    }

    private companion object {
        const val MAX_DRAFT = 2000
    }
}

private data class PendingUserSend(
    val message: ChatMessage,
    val onlineAtInvoke: Boolean,
)

private data class PendingAssistantWrite(
    val message: ChatMessage,
    val offline: Boolean,
    val allowRetry: Boolean,
    val turnId: String,
)

private enum class PreferenceFollowUp { LOAD, SAVE, NONE }

private enum class PreferenceWriteResult { AGAIN, STOP, SEND }
