package io.github.tavantuan24.asalife.feature.chat

import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.platform.ChatMessage

data class ChatPanelState(
    val lines: List<ChatMessage> = emptyList(),
    val draft: String = "",
    val sending: Boolean = false,
    val privacyPrompt: Boolean = false,
    /** Chat asked to send the current draft with consent. Settings never sets this. */
    val pendingSend: Boolean = false,
    val autoRead: Boolean = false,
    val speakingId: String? = null,
    val notice: ChatNotice? = null,
    val canRetry: Boolean = false,
    /** Offline uses the on-device replies only; online exists only with a configured backend. */
    val mode: ChatMode = ChatMode.OFFLINE,
    val onlineAvailable: Boolean = false,
    /** Desired profile-sharing choice. Effective sharing stays off until that choice is saved. */
    val shareProfile: Boolean = false,
    val consentGiven: Boolean = false,
    val deleteOutcome: ChatDeleteOutcome? = null,
    /**
     * A configured backend, plus legacy acceptance or any stored consent version.
     * This never enables sending.
     */
    val serverHistoryMayExist: Boolean = false,
    /**
     * False while a configured backend's legacy read has not succeeded and no consent version is known.
     * A failed read is not a local-only answer, so confirmation waits.
     */
    val serverHistoryScopeKnown: Boolean = true,
    /** Desired online switch. Effective [mode] stays offline until an opt-in is saved. */
    val onlineSelected: Boolean = false,
    val preferencesStatus: ChatPreferencesStatus = ChatPreferencesStatus.SAVED,
    /** Cards Asa offered, by message id. A card with no entry is waiting for the user. */
    val actionStates: Map<String, ChatActionState> = emptyMap(),
    /** What each Asa reply did to her memory, by message id; shown as a note under the reply. */
    val memoryNotes: Map<String, List<ChatMemoryNoteUi>> = emptyMap(),
)

/** [undone] after Bỏ in this session; after reopening only notes whose memory still carries the reply show. */
data class ChatMemoryNoteUi(val note: ChatMemoryNote, val undone: Boolean = false, val changed: Boolean = false)

enum class ChatActionState { SAVING, SAVED, DISMISSED, NEEDS_EXACT_ALARM, LIMIT, GONE, FAILED }

enum class ChatMode { OFFLINE, ONLINE }

enum class ChatDeleteOutcome { LOCAL_ONLY, LOCAL_AND_REMOTE, REMOTE_FAILED, LOCAL_FAILED }

/** Load and save of the privacy choices. Controls stay off until the first snapshot loads. */
enum class ChatPreferencesStatus {
    LOADING,
    SAVED,
    SAVING,
    UNSAVED,
    LOAD_FAILED,
}

enum class ChatNotice {
    OFFLINE,
    TTS_UNAVAILABLE,
    DELETE_FAILED,
    SEND_FAILED,
    LOCAL_DELETE_FAILED,
}
