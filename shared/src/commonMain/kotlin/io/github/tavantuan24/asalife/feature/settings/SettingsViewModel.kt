package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.app.theme.AsaThemeChoice
import io.github.tavantuan24.asalife.domain.chat.AsaPersonality
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.feature.chat.ChatDeleteOutcome
import io.github.tavantuan24.asalife.feature.chat.ChatPreferencesStatus
import io.github.tavantuan24.asalife.domain.nudge.NudgeFrequency
import io.github.tavantuan24.asalife.feature.nudge.NudgeSettingsController
import io.github.tavantuan24.asalife.feature.nudge.NudgeToggle
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.SoundGate
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.resources.back
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository,
    private val soundGate: SoundGate,
    private val nudges: NudgeSettingsController? = null,
    private val reminders: io.github.tavantuan24.asalife.feature.schedule.ScheduleReminderController? = null,
    private val scheduleNowController: io.github.tavantuan24.asalife.feature.schedule.ScheduleNowController? = null,
) : ViewModel() {
    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()
    private val _renderMode = MutableStateFlow(CharacterRenderMode.LIVE2D)
    val renderMode: StateFlow<CharacterRenderMode> = _renderMode.asStateFlow()
    private val _profileIncomplete = MutableStateFlow(false)
    val profileIncomplete: StateFlow<Boolean> = _profileIncomplete.asStateFlow()
    private val _nudgesEnabled = MutableStateFlow<Boolean?>(if (nudges == null) null else false)
    val nudgesEnabled: StateFlow<Boolean?> = _nudgesEnabled.asStateFlow()
    private val _nudgeFrequency = MutableStateFlow(if (nudges == null) null else NudgeFrequency.RARE)
    val nudgeFrequency: StateFlow<NudgeFrequency?> = _nudgeFrequency.asStateFlow()
    private val _personality = MutableStateFlow(AsaPersonality.CHEERFUL)
    val personality: StateFlow<AsaPersonality> = _personality.asStateFlow()
    private val _personalityCustom = MutableStateFlow("")
    val personalityCustom: StateFlow<String> = _personalityCustom.asStateFlow()
    private val _scheduleReminder = MutableStateFlow(if (reminders == null) null else 0)
    val scheduleReminder: StateFlow<Int?> = _scheduleReminder.asStateFlow()
    private val _scheduleNow = MutableStateFlow(if (scheduleNowController == null) null else false)
    val scheduleNow: StateFlow<Boolean?> = _scheduleNow.asStateFlow()
    private val _nudgeDenied = MutableStateFlow(false)
    val nudgeDenied: StateFlow<Boolean> = _nudgeDenied.asStateFlow()
    private val _themeChoice = MutableStateFlow(AsaThemeChoice.SYSTEM)
    val themeChoice: StateFlow<AsaThemeChoice> = _themeChoice.asStateFlow()
    private val _displayName = MutableStateFlow<String?>(null)
    val displayName: StateFlow<String?> = _displayName.asStateFlow()
    private val _saveFailed = MutableStateFlow(false)

    /** A failed write puts the control back to the stored value and says so. */
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()
    private var userId: String? = null

    /** Personality writes not yet stored; touched only on the main thread. */
    private var personalityWrites = 0

    init {
        viewModelScope.launch {
            val profile = runCatching { profiles.initialize() }.getOrNull() ?: return@launch
            userId = profile.id
            _displayName.value = profile.displayName.takeIf { profile.nameProvided && it.isNotBlank() }
            launch {
                settings.observeSound(profile.id).collect { enabled ->
                    val value = enabled ?: true
                    _soundEnabled.value = value
                    soundGate.setAppSfx(value)
                }
            }
            launch {
                settings.observeCharacterRenderMode(profile.id).collect { stored ->
                    _renderMode.value = CharacterRenderMode.fromStored(stored)
                }
            }
            launch {
                settings.observeProfileIncomplete(profile.id).collect { incomplete ->
                    _profileIncomplete.value = incomplete == true
                }
            }
            launch {
                settings.observeThemeChoice(profile.id).collect { stored ->
                    _themeChoice.value = AsaThemeChoice.fromStored(stored)
                }
            }
            launch {
                profiles.observeHome().collect { home ->
                    val p = home?.profile ?: return@collect
                    _displayName.value = p.displayName.takeIf { p.nameProvided && it.isNotBlank() }
                }
            }
            launch {
                settings.observeChatPersonality(profile.id).collect { stored ->
                    // While a tap's write is in flight, an earlier write's emission would flip the chip back.
                    if (personalityWrites == 0) _personality.value = AsaPersonality.fromStored(stored)
                }
            }
            launch {
                settings.observeChatPersonalityCustom(profile.id).collect { stored ->
                    _personalityCustom.value = stored.orEmpty()
                }
            }
            if (reminders != null) {
                launch { reminders.observeLead().collect { _scheduleReminder.value = it } }
            }
            if (scheduleNowController != null) {
                launch { scheduleNowController.observeEnabled().collect { _scheduleNow.value = it } }
            }
            if (nudges != null) {
                launch {
                    settings.observeNudgesEnabled(profile.id).collect { enabled ->
                        _nudgesEnabled.value = enabled == true
                    }
                }
                launch {
                    settings.observeNudgeFrequency(profile.id).collect { stored ->
                        _nudgeFrequency.value = NudgeFrequency.fromStored(stored)
                    }
                }
            }
        }
    }

    fun setNudges(enabled: Boolean) {
        val controller = nudges ?: return
        viewModelScope.launch {
            when (controller.setEnabled(enabled)) {
                NudgeToggle.Enabled -> _nudgeDenied.value = false
                NudgeToggle.Disabled -> _nudgeDenied.value = false
                NudgeToggle.PermissionDenied -> _nudgeDenied.value = true
            }
        }
    }

    fun setScheduleReminder(minutes: Int) {
        val controller = reminders ?: return
        val previous = _scheduleReminder.value
        _scheduleReminder.value = minutes
        save({ controller.setLead(minutes) }) { _scheduleReminder.value = previous }
    }

    fun setScheduleNow(on: Boolean) {
        val controller = scheduleNowController ?: return
        val previous = _scheduleNow.value
        _scheduleNow.value = on
        save({ controller.setEnabled(on) }) { _scheduleNow.value = previous }
    }

    fun setNudgeFrequency(frequency: NudgeFrequency) {
        val controller = nudges ?: return
        val previous = _nudgeFrequency.value
        _nudgeFrequency.value = frequency
        save({ controller.setFrequency(frequency) }) { _nudgeFrequency.value = previous }
    }

    fun setPersonality(personality: AsaPersonality) {
        val id = userId ?: return
        val previous = _personality.value
        if (personality == previous) return
        _personality.value = personality
        personalityWrites++
        save({
            try {
                settings.setChatPersonality(id, personality.name)
            } finally {
                personalityWrites--
            }
        }) { _personality.value = previous }
    }

    fun setPersonalityCustom(text: String) {
        val id = userId ?: return
        val custom = text.trim().take(AsaPersonality.CUSTOM_MAX)
        val previous = _personalityCustom.value
        if (custom.isBlank() || custom == previous) return
        _personalityCustom.value = custom
        save({ settings.setChatPersonalityCustom(id, custom) }) { _personalityCustom.value = previous }
    }

    fun setSound(enabled: Boolean) {
        val previous = _soundEnabled.value
        _soundEnabled.value = enabled
        soundGate.setAppSfx(enabled)
        val id = userId ?: return
        save({ settings.setSoundEnabled(id, enabled) }) {
            _soundEnabled.value = previous
            soundGate.setAppSfx(previous)
        }
    }

    fun setCharacterRenderMode(mode: CharacterRenderMode) {
        val previous = _renderMode.value
        _renderMode.value = mode
        val id = userId ?: return
        save({ settings.setCharacterRenderMode(id, mode.name) }) { _renderMode.value = previous }
    }

    fun setThemeChoice(choice: AsaThemeChoice) {
        val previous = _themeChoice.value
        _themeChoice.value = choice
        val id = userId ?: return
        save({ settings.setThemeChoice(id, choice.name) }) { _themeChoice.value = previous }
    }

    private fun save(write: suspend () -> Unit, revert: () -> Unit) {
        _saveFailed.value = false
        viewModelScope.launch {
            if (runCatching { write() }.isFailure) {
                revert()
                _saveFailed.value = true
            }
        }
    }
}
/** Chat controls for Cài đặt; null hides the group when there is no chat model. */
data class SettingsChatState(
    val autoRead: Boolean,
    /** A chat server is configured; chat is always online, so its copy of the chat exists too. */
    val onlineAvailable: Boolean,
    val shareProfile: Boolean,
    val deleteOutcome: ChatDeleteOutcome?,
    val preferencesStatus: ChatPreferencesStatus = ChatPreferencesStatus.SAVED,
    /** Asa's latest replies, newest first, that can still be reported (see [reportableReplies]). */
    val reportable: List<ChatMessage> = emptyList(),
    /** The last report's result: [ChatNotice.REPORTED] or [ChatNotice.REPORT_FAILED]. */
    val reportNotice: ChatNotice? = null,
)
/** How many recent replies the report list offers. */
internal const val REPORTABLE_REPLIES = 5
/** Asa's newest replies first, skipping ones already reported (kept with empty text). */
internal fun reportableReplies(lines: List<ChatMessage>, limit: Int = REPORTABLE_REPLIES): List<ChatMessage> =
    lines.filter { it.role == "assistant" && it.content.isNotBlank() }.takeLast(limit).asReversed()
