package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.domain.chat.chatPlainText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.chat.ChatContextLoader
import io.github.tavantuan24.asalife.domain.chat.ChatActionApplier
import io.github.tavantuan24.asalife.domain.chat.ChatActionOutcome
import io.github.tavantuan24.asalife.domain.chat.ChatEmotion
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.domain.chat.ChatReaction
import io.github.tavantuan24.asalife.domain.repository.ChatHistoryStore
import io.github.tavantuan24.asalife.domain.repository.ChatMemoryStore
import io.github.tavantuan24.asalife.domain.repository.ChatPreferences
import io.github.tavantuan24.asalife.platform.ChatIds
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.platform.ChatResult
import io.github.tavantuan24.asalife.platform.CompanionChatGateway
import io.github.tavantuan24.asalife.platform.CompanionContext
import io.github.tavantuan24.asalife.platform.SpeechEngine
import io.github.tavantuan24.asalife.platform.SpeechResult
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.coroutineContext
import kotlin.time.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
import io.github.tavantuan24.asalife.domain.chat.ChatSummaryFolder

const val HomeChatViewModelKey = "home-chat"

/** How long Asa keeps a reply's emotion after it was read aloud (or shown, when not read). */
internal const val REACTION_HOLD_MS = 3_000L
private const val REACTION_POLL_MS = 250L
internal const val REACTION_MAX_MS = 60_000L

/** A card in one of these states takes no more taps. */
private val FINAL_ACTION_STATES = setOf(ChatActionState.SAVING, ChatActionState.SAVED, ChatActionState.DISMISSED)

/**
 * Chat is always online (owner decision, 2026-12-01): every send goes to [gateway]. There are no
 * on-device replies; a failed reply leaves the user line with Gửi lại.
 */
class ChatViewModel(
    private val history: ChatHistoryStore,
    private val contextLoader: ChatContextLoader,
    private val gateway: CompanionChatGateway,
    private val speech: SpeechEngine,
    private val deleteRemote: suspend (String) -> Boolean,
    private val ids: () -> String = { ChatIds.new() },
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    /** False in builds without a chat server: every send then fails with Gửi lại. */
    private val onlineAvailable: Boolean = false,
    /** Saves a card the user confirmed; null where chat cannot change alarms. */
    private val actions: ChatActionApplier? = null,
    /** What Asa remembers; null where chat keeps no memory. */
    private val memory: ChatMemoryStore? = null,
    /** Folds old lines into the kept summary after online replies; null where chat keeps no summary. */
    private val summarizer: ChatSummaryFolder? = null,
    /** Sends a reported reply to the server; false where no server is configured. */
    private val reportRemote: suspend (String) -> Boolean = { false },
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
    private val rememberedReplies = HashSet<String>()
    private val preferenceGate = Mutex()
    private val pendingPreferenceChanges = ArrayList<(ChatPreferences) -> ChatPreferences>()
    private var desired = ChatPreferences()
    private var confirmed = ChatPreferences()
    private var preferencesLoaded = false
    private var preferenceLoadFailed = false
    private var preferenceSaveFailed = false
    private var preferenceSaving = false

    /** Cleared by an explicit stop (stop button, closing chat, leaving Home) so a late reply stays quiet. */
    private var autoSpeakArmed = false
    /** User row for the send in flight. Kept until append succeeds so a failed write can be retried. */
    private var pendingUser: ChatMessage? = null
    /** Reply already returned by the gateway, until its first append succeeds. */
    private var pendingAssistant: PendingAssistantWrite? = null
    /** One send or retry at a time. Released when the reply is published, before readout. */
    private var turnActive = false
    /** In-flight readout. Cancelled independently of the send so playback cannot block Send or Retry. */
    private var readout: Job? = null
    /** Settles the newest reaction; replaced by the next reply's, so an old timer cannot end a newer one. */
    private var reactionHold: Job? = null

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
        val pending = pendingUser
        if (pending != null && pending.content == text) {
            launchTurn { retryPendingUser(pending) }
            return
        }
        pendingUser = null
        pendingAssistant = null
        launchTurn { deliver(text) }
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

    /** Retries a failed preference load or the latest unsaved choice. */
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

    /** Gửi lại: stores a user line that failed to save, or asks again for the last turn's reply. */
    fun retry() {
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
        launchTurn {
            autoSpeakArmed = true
            silence()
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

    /**
     * Reports one of Asa's replies. Once the server has it, the line is kept with empty text, which
     * the sheet shows as hidden and the server drops from history.
     */
    fun report(messageId: String) {
        val line = _state.value.lines.firstOrNull { it.id == messageId && it.role == "assistant" && it.content.isNotBlank() } ?: return
        viewModelScope.launch {
            val sent = try {
                reportRemote(line.content)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            if (!sent) {
                _state.update { it.copy(notice = ChatNotice.REPORT_FAILED) }
                return@launch
            }
            val hidden = line.copy(content = "", action = null, memory = emptyList())
            try {
                history.replaceLine(line.id, hidden)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // shortcut: a failed save hides the line for this session only; it shows again after a restart.
            }
            _state.update { state ->
                state.copy(lines = state.lines.map { if (it.id == line.id) hidden else it }, notice = ChatNotice.REPORTED)
            }
        }
    }

    fun speak(messageId: String) {
        val line = _state.value.lines.find { it.id == messageId && it.role == "assistant" && it.content.isNotBlank() } ?: return
        readAloud(line)
    }

    fun stopSpeech() {
        autoSpeakArmed = false
        silence()
        _state.update { it.copy(speakingId = null) }
    }

    fun deleteHistory() {
        // Every chat goes to the server, so with one configured its copy is deleted too.
        val includeRemote = onlineAvailable
        val running = turn
        turn = null
        autoSpeakArmed = false
        viewModelScope.launch {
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
    private fun launchTurn(block: suspend () -> Unit) {
        turnActive = true
        _state.update { state ->
            state.copy(sending = true, canRetry = false, notice = null, speakingId = null)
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

    private suspend fun deliver(text: String) {
        coroutineContext.ensureActive()
        if (_state.value.draft.trim() != text) {
            _state.update { it.copy(sending = false) }
            return
        }
        val user = ChatMessage(ids(), "user", text, clock())
        pendingUser = user
        // A new message interrupts whatever Asa is still reading.
        silence()
        autoSpeakArmed = true
        if (!storeUser(user)) return
        pendingUser = null
        acceptSubmittedDraft(text, user)
        finish(_state.value.lines)
    }

    private suspend fun retryPendingUser(pending: ChatMessage) {
        coroutineContext.ensureActive()
        silence()
        autoSpeakArmed = true
        if (!storeUser(pending)) return
        pendingUser = null
        acceptSubmittedDraft(pending.content, pending)
        finish(_state.value.lines)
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
        publishSavedAssistant(pending.message, next)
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

    private suspend fun finish(transcript: List<ChatMessage>) {
        val result = if (onlineAvailable) reply(transcript, loadRawContext()) else ChatResult.Failure("no_chat_server")
        if (result is ChatResult.Success) {
            publishAssistant(result.message)
        } else {
            _state.update { it.copy(sending = false, notice = ChatNotice.SEND_FAILED, canRetry = true) }
        }
    }

    private suspend fun publishAssistant(message: ChatMessage) {
        if (!coroutineContext.isActive) {
            _state.update { it.copy(sending = false) }
            return
        }
        val turnId = _state.value.lines.lastOrNull { it.role == "user" }?.id
        try {
            history.append(message)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            coroutineContext.ensureActive()
            pendingAssistant = turnId?.let { PendingAssistantWrite(message, it) }
            _state.update {
                it.copy(sending = false, canRetry = pendingAssistant != null, notice = ChatNotice.SEND_FAILED)
            }
            return
        }
        publishSavedAssistant(message, _state.value.lines + message)
    }

    private fun publishSavedAssistant(shown: ChatMessage, next: List<ChatMessage>) {
        pendingAssistant = null
        val auto = _state.value.autoRead
        _state.update { it.copy(lines = next, sending = false, notice = null, canRetry = false) }
        react(shown)
        if (auto && autoSpeakArmed) readAloud(shown)
        // Only online replies get here since offline answers were dropped (#116).
        rememberFrom(shown)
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

    /** Shows the reply's emotion while it is read aloud and [REACTION_HOLD_MS] after, then back to neutral. */
    private fun react(shown: ChatMessage) {
        val reaction = ChatReaction(shown.id, shown.emotion ?: ChatEmotion.guess(shown.content))
        reactionHold?.cancel()
        _state.update { it.copy(reaction = reaction) }
        reactionHold = viewModelScope.launch {
            // speakingId stays set after playback (the system voice returns once queued), so ask the engine.
            // Capped so a voice that never reports the end cannot hold the face (or this loop) forever.
            var quiet = 0L
            var held = 0L
            while (quiet < REACTION_HOLD_MS && held < REACTION_MAX_MS) {
                delay(REACTION_POLL_MS)
                held += REACTION_POLL_MS
                val reading = readout?.isActive == true && _state.value.speakingId == shown.id
                quiet = if (reading || speech.isSpeaking()) 0L else quiet + REACTION_POLL_MS
            }
            _state.update { if (it.reaction == reaction) it.copy(reaction = null) else it }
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
        when (speech.speak(chatPlainText(message.content))) {
            SpeechResult.Success -> Unit
            is SpeechResult.Failure, is SpeechResult.Unsupported -> {
                _state.update { it.copy(speakingId = null, notice = ChatNotice.TTS_UNAVAILABLE) }
            }
        }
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

    private fun permittedLocked(raw: CompanionContext): CompanionContext =
        if (effectiveShareLocked()) {
            raw
        } else {
            raw.copy(gender = null, ageYears = null, occupation = null, workSchedule = null)
        }

    /** Only a real server reply counts; the gateway's on-device fallback text is a failure here. */
    private suspend fun reply(messages: List<ChatMessage>, context: CompanionContext): ChatResult {
        val permitted = preferenceGate.withLock { permittedLocked(context) }
        return try {
            when (val result = gateway.reply(messages, permitted)) {
                is ChatResult.Success -> result
                is ChatResult.OfflineFallback -> ChatResult.Failure("offline_fallback")
                is ChatResult.Failure, is ChatResult.Unsupported -> result
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            ChatResult.Failure(error.message ?: "chat_failed")
        }
    }

    private fun effectiveShareLocked(): Boolean =
        preferencesLoaded && !preferenceLoadFailed && desired.shareProfile && confirmed.shareProfile

    private fun publishPreferencesLocked() {
        _state.update { state ->
            state.copy(
                shareProfile = desired.shareProfile,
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

    private fun updatePreferences(change: (ChatPreferences) -> ChatPreferences) {
        viewModelScope.launch {
            val persistNow = preferenceGate.withLock {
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
            val again = preferenceGate.withLock {
                // Every successful write is the new confirmation, even if a newer desire is queued.
                confirmed = snapshot
                if (desired != snapshot) {
                    publishPreferencesLocked()
                    true
                } else {
                    preferenceSaving = false
                    preferenceSaveFailed = false
                    publishPreferencesLocked()
                    false
                }
            }
            if (!again) return
        }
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

private data class PendingAssistantWrite(
    val message: ChatMessage,
    val turnId: String,
)

private enum class PreferenceFollowUp { LOAD, SAVE, NONE }
