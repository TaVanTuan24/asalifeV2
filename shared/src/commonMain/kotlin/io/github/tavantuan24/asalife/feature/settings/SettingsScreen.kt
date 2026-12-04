package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaInfoHint
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.AsaThemeChoice
import io.github.tavantuan24.asalife.domain.chat.AsaPersonality
import io.github.tavantuan24.asalife.resources.asa_memory_title
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.feature.chat.ChatDeleteOutcome
import io.github.tavantuan24.asalife.feature.chat.ChatPreferencesStatus
import io.github.tavantuan24.asalife.domain.nudge.NudgeFrequency
import io.github.tavantuan24.asalife.feature.nudge.NudgeSettingsController
import io.github.tavantuan24.asalife.feature.nudge.NudgeToggle
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaSettingsSection
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaUiState
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.SoundGate
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.settings_sum_on
import io.github.tavantuan24.asalife.resources.settings_sum_off
import io.github.tavantuan24.asalife.resources.settings_profile_caption
import io.github.tavantuan24.asalife.resources.settings_sum_voice
import io.github.tavantuan24.asalife.resources.settings_sum_sound
import io.github.tavantuan24.asalife.resources.settings_sum_motion
import io.github.tavantuan24.asalife.resources.settings_sum_floating
import io.github.tavantuan24.asalife.resources.settings_sum_reminder
import io.github.tavantuan24.asalife.resources.settings_sum_nudges
import io.github.tavantuan24.asalife.resources.settings_sum_lock
import io.github.tavantuan24.asalife.resources.settings_sum_data
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.resources.chat_report
import io.github.tavantuan24.asalife.resources.chat_report_failed
import io.github.tavantuan24.asalife.resources.chat_reported
import io.github.tavantuan24.asalife.resources.settings_report_body
import io.github.tavantuan24.asalife.resources.settings_report_empty
import io.github.tavantuan24.asalife.resources.settings_report_title
import androidx.compose.ui.text.style.TextOverflow
import io.github.tavantuan24.asalife.resources.settings_hub_asa
import io.github.tavantuan24.asalife.resources.settings_hub_app
import io.github.tavantuan24.asalife.resources.settings_hub_privacy
import io.github.tavantuan24.asalife.resources.settings_page_personality
import io.github.tavantuan24.asalife.resources.settings_page_voice
import io.github.tavantuan24.asalife.resources.settings_page_character
import io.github.tavantuan24.asalife.resources.settings_page_schedule
import io.github.tavantuan24.asalife.resources.settings_page_lock
import io.github.tavantuan24.asalife.feature.home.CloseOnBack
import org.jetbrains.compose.resources.StringResource
import io.github.tavantuan24.asalife.resources.back
import io.github.tavantuan24.asalife.resources.settings_personality_calm
import io.github.tavantuan24.asalife.resources.settings_personality_calm_desc
import io.github.tavantuan24.asalife.resources.settings_personality_cheerful
import io.github.tavantuan24.asalife.resources.settings_personality_cheerful_desc
import io.github.tavantuan24.asalife.resources.settings_personality_coach
import io.github.tavantuan24.asalife.resources.settings_personality_coach_desc
import io.github.tavantuan24.asalife.resources.settings_personality_counter
import io.github.tavantuan24.asalife.resources.settings_personality_custom
import io.github.tavantuan24.asalife.resources.settings_personality_custom_desc
import io.github.tavantuan24.asalife.resources.settings_personality_custom_label
import io.github.tavantuan24.asalife.resources.settings_personality_custom_placeholder
import io.github.tavantuan24.asalife.resources.settings_personality_gentle
import io.github.tavantuan24.asalife.resources.settings_personality_gentle_desc
import io.github.tavantuan24.asalife.resources.settings_personality_heading
import io.github.tavantuan24.asalife.resources.settings_personality_help
import io.github.tavantuan24.asalife.resources.settings_personality_offline
import io.github.tavantuan24.asalife.resources.settings_personality_playful
import io.github.tavantuan24.asalife.resources.settings_personality_playful_desc
import io.github.tavantuan24.asalife.resources.settings_personality_save
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.settings_character_model
import io.github.tavantuan24.asalife.resources.settings_live2d_license_body
import io.github.tavantuan24.asalife.resources.settings_live2d_license_title
import io.github.tavantuan24.asalife.resources.wp6_auto_read
import io.github.tavantuan24.asalife.resources.wp6_chat_mode_body
import io.github.tavantuan24.asalife.resources.wp6_chat_offline_only
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_load_failed
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_loading
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_saving
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_unsaved
import io.github.tavantuan24.asalife.resources.wp6_consent_scope
import io.github.tavantuan24.asalife.resources.wp6_delete_body
import io.github.tavantuan24.asalife.resources.wp6_delete_body_remote
import io.github.tavantuan24.asalife.resources.wp6_delete_both
import io.github.tavantuan24.asalife.resources.wp6_delete_cancel
import io.github.tavantuan24.asalife.resources.wp6_delete_confirm
import io.github.tavantuan24.asalife.resources.wp6_delete_history
import io.github.tavantuan24.asalife.resources.wp6_delete_local
import io.github.tavantuan24.asalife.resources.wp6_delete_remote_failed
import io.github.tavantuan24.asalife.resources.wp6_delete_local_failed
import io.github.tavantuan24.asalife.resources.wp6_delete_title
import io.github.tavantuan24.asalife.resources.wp6_floating_label
import io.github.tavantuan24.asalife.resources.wp6_font_license
import io.github.tavantuan24.asalife.resources.wp6_group_about
import io.github.tavantuan24.asalife.resources.wp6_group_asa
import io.github.tavantuan24.asalife.resources.wp6_group_data
import io.github.tavantuan24.asalife.resources.wp6_group_floating
import io.github.tavantuan24.asalife.resources.wp6_group_look
import io.github.tavantuan24.asalife.resources.wp6_group_nudges
import io.github.tavantuan24.asalife.resources.wp6_group_sound
import io.github.tavantuan24.asalife.resources.wp6_live2d_body
import io.github.tavantuan24.asalife.resources.wp6_live2d_label
import io.github.tavantuan24.asalife.resources.wp6_live2d_unavailable
import io.github.tavantuan24.asalife.resources.wp6_name_unset
import io.github.tavantuan24.asalife.resources.wp6_nudges_denied
import io.github.tavantuan24.asalife.resources.wp6_nudges_example
import io.github.tavantuan24.asalife.resources.nudge_frequency_daily
import io.github.tavantuan24.asalife.resources.schedule_now_label
import io.github.tavantuan24.asalife.resources.schedule_reminder_group
import io.github.tavantuan24.asalife.resources.schedule_reminder_help
import io.github.tavantuan24.asalife.resources.schedule_reminder_label
import io.github.tavantuan24.asalife.resources.schedule_reminder_minutes
import io.github.tavantuan24.asalife.resources.schedule_reminder_off
import io.github.tavantuan24.asalife.resources.nudge_frequency_label
import io.github.tavantuan24.asalife.resources.nudge_frequency_rare
import io.github.tavantuan24.asalife.resources.wp6_nudges_intro
import io.github.tavantuan24.asalife.resources.wp6_nudges_label
import io.github.tavantuan24.asalife.resources.wp6_nudges_timing
import io.github.tavantuan24.asalife.resources.wp6_profile_more
import io.github.tavantuan24.asalife.resources.wp6_saved_failed
import io.github.tavantuan24.asalife.resources.wp6_sent_scope_title
import io.github.tavantuan24.asalife.resources.wp6_settings_title
import io.github.tavantuan24.asalife.resources.wp6_share_profile
import io.github.tavantuan24.asalife.resources.wp6_share_profile_body
import io.github.tavantuan24.asalife.resources.wp6_sound_effects
import io.github.tavantuan24.asalife.resources.wp6_theme_dark
import io.github.tavantuan24.asalife.resources.wp6_theme_label
import io.github.tavantuan24.asalife.resources.wp6_theme_light
import io.github.tavantuan24.asalife.resources.wp6_theme_system
import io.github.tavantuan24.asalife.resources.wp6_version
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    soundEnabled: Boolean,
    onSoundChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    floating: FloatingAsaUiState? = null,
    onFloatingChange: (Boolean) -> Unit = {},
    onBubbleSize: (BubbleSize) -> Unit = {},
    characterRenderMode: CharacterRenderMode? = null,
    live2dModelName: String? = null,
    live2dAvailable: Boolean = false,
    onCharacterRenderMode: (CharacterRenderMode) -> Unit = {},
    chat: SettingsChatState? = null,
    onChatAutoRead: (Boolean) -> Unit = {},
    onChatDeleteHistory: () -> Unit = {},
    onChatShareProfile: (Boolean) -> Unit = {},
    onChatRetryPreferences: () -> Unit = {},
    /** Báo cáo on one of Asa's replies: message id. */
    onChatReport: (String) -> Unit = {},
    personality: AsaPersonality = AsaPersonality.CHEERFUL,
    personalityCustom: String = "",
    onPersonalityChange: ((AsaPersonality) -> Unit)? = {},
    onPersonalityCustomSave: (String) -> Unit = {},
    showProfile: Boolean = false,
    displayName: String? = null,
    onOpenProfile: () -> Unit = {},
    onOpenMemory: () -> Unit = {},
    nudgesEnabled: Boolean? = null,
    onNudgesChange: (Boolean) -> Unit = {},
    nudgePermissionDenied: Boolean = false,
    nudgeFrequency: NudgeFrequency? = null,
    onNudgeFrequency: (NudgeFrequency) -> Unit = {},
    scheduleReminder: Int? = null,
    onScheduleReminder: (Int) -> Unit = {},
    scheduleNow: Boolean? = null,
    onScheduleNow: (Boolean) -> Unit = {},
    themeChoice: AsaThemeChoice? = null,
    onThemeChoice: (AsaThemeChoice) -> Unit = {},
    saveFailed: Boolean = false,
    appVersion: String = "",
    ami: AmiVoiceUiState? = null,
    onAmiWifiOnly: (Boolean) -> Unit = {},
    onAmiDownload: () -> Unit = {},
    onAmiPause: () -> Unit = {},
    onAmiResume: () -> Unit = {},
    onAmiCancel: () -> Unit = {},
    onAmiDelete: () -> Unit = {},
    onAmiVoice: (AmiVoiceChoice) -> Unit = {},
    onAmiSource: (String) -> Unit = {},
    onAmiBenchmark: () -> Unit = {},
    onAmiPreload: () -> Unit = {},
    onAmiQuality: (AmiVoiceQuality) -> Unit = {},
    onAmiFastDownload: () -> Unit = {},
    onAmiFastCancel: () -> Unit = {},
    onAmiFastDelete: () -> Unit = {},
    wallpaperSettings: (@Composable () -> Unit)? = null,
    /** Tests and deep links open a page directly; the app starts on the list of categories. */
    startPage: SettingsPage = SettingsPage.HUB,
) {
    var page by rememberSaveable { mutableStateOf(startPage) }
    val leave = { if (page == SettingsPage.HUB) onBack() else page = SettingsPage.HUB }
    CloseOnBack(enabled = page != SettingsPage.HUB) { page = SettingsPage.HUB }
    val backLabel = stringResource(Res.string.back)
    val on = stringResource(Res.string.settings_sum_on)
    val off = stringResource(Res.string.settings_sum_off)
    val flag = { value: Boolean -> if (value) on else off }
    val personalityLabel = stringResource(personalityName(personality))
    val themeLabel = themeChoice?.let { stringResource(themeName(it)) }
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("settings_root")) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = AsaSpacing.xxs, vertical = AsaSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = leave,
                modifier = Modifier.size(48.dp).testTag("settings_back").semantics { contentDescription = backLabel },
            ) {
                val color = MaterialTheme.colorScheme.onBackground
                Canvas(Modifier.size(24.dp)) {
                    drawLine(color, Offset(size.width * 0.72f, size.height * 0.2f), Offset(size.width * 0.28f, size.height * 0.5f), 4f, StrokeCap.Round)
                    drawLine(color, Offset(size.width * 0.28f, size.height * 0.5f), Offset(size.width * 0.72f, size.height * 0.8f), 4f, StrokeCap.Round)
                }
            }
            Text(
                text = stringResource(pageTitle(page)),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }.testTag("settings_title"),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AsaSpacing.md)
                .padding(bottom = AsaSpacing.lg)
                .testTag("settings_scroll"),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.md),
        ) {
            if (saveFailed) {
                AsaStatusMessage(stringResource(Res.string.wp6_saved_failed), AsaMessageTone.Error, announce = true, modifier = Modifier.testTag("settings_save_failed"))
            }
            when (page) {
                SettingsPage.HUB -> {
                    if (showProfile) {
                        SettingsProfileCard(
                            caption = stringResource(Res.string.settings_profile_caption),
                            name = displayName ?: stringResource(Res.string.wp6_name_unset),
                            more = stringResource(Res.string.wp6_profile_more),
                            onClick = onOpenProfile,
                        )
                    }
                    val asaRows = buildList {
                        if (chat != null) add(Triple(SettingsPage.PERSONALITY, HubIcon.SPARK, personalityLabel))
                        val voice = if (chat != null) {
                            stringResource(Res.string.settings_sum_voice, flag(soundEnabled), flag(chat.autoRead))
                        } else {
                            stringResource(Res.string.settings_sum_sound, flag(soundEnabled))
                        }
                        add(Triple(SettingsPage.VOICE, HubIcon.VOICE, voice))
                        if (characterRenderMode != null || floating != null) {
                            val parts = listOfNotNull(
                                characterRenderMode?.let { stringResource(Res.string.settings_sum_motion, flag(it == CharacterRenderMode.LIVE2D)) },
                                floating?.let { stringResource(Res.string.settings_sum_floating, flag(it.enabled)) },
                            )
                            add(Triple(SettingsPage.CHARACTER, HubIcon.CHARACTER, parts.joinToString(" · ")))
                        }
                    }
                    val appRows = buildList {
                        if (themeLabel != null) add(Triple(SettingsPage.LOOK, HubIcon.LOOK, themeLabel))
                        if (scheduleReminder != null || nudgesEnabled != null) {
                            val parts = listOfNotNull(
                                scheduleReminder?.let {
                                    stringResource(
                                        Res.string.settings_sum_reminder,
                                        if (it == 0) off else stringResource(Res.string.schedule_reminder_minutes, it.toString()),
                                    )
                                },
                                nudgesEnabled?.let { stringResource(Res.string.settings_sum_nudges, flag(it)) },
                            )
                            add(Triple(SettingsPage.SCHEDULE, HubIcon.CALENDAR, parts.joinToString(" · ")))
                        }
                        if (wallpaperSettings != null) add(Triple(SettingsPage.LOCK, HubIcon.LOCK, stringResource(Res.string.settings_sum_lock)))
                    }
                    val privateRows = buildList {
                        if (chat != null) add(Triple(SettingsPage.DATA, HubIcon.SHIELD, stringResource(Res.string.settings_sum_data)))
                        add(Triple(SettingsPage.ABOUT, HubIcon.INFO, if (appVersion.isNotBlank()) stringResource(Res.string.wp6_version, appVersion) else ""))
                    }
                    listOf(
                        Res.string.settings_hub_asa to asaRows,
                        Res.string.settings_hub_app to appRows,
                        Res.string.settings_hub_privacy to privateRows,
                    ).filter { it.second.isNotEmpty() }.forEach { (title, rows) ->
                        SettingsHubGroup(stringResource(title)) {
                            rows.forEachIndexed { index, (target, icon, summary) ->
                                SettingsHubRow(
                                    icon = icon,
                                    title = stringResource(pageTitle(target)),
                                    summary = summary,
                                    tag = "settings_open_" + target.name.lowercase(),
                                    first = index == 0,
                                    onClick = { page = target },
                                )
                            }
                        }
                    }
                }
                SettingsPage.PERSONALITY -> if (chat != null) {
                    PersonalitySection(
                        personality = personality,
                        savedCustom = personalityCustom,
                        online = chat.onlineAvailable,
                        onPersonalityChange = onPersonalityChange,
                        onCustomSave = onPersonalityCustomSave,
                    )
                }
                SettingsPage.VOICE -> Group(Res.string.wp6_group_sound, "settings_sound_heading") {
                    ToggleRow(Res.string.wp6_sound_effects, soundEnabled, "settings_sound", onSoundChange)
                    if (chat != null) ToggleRow(Res.string.wp6_auto_read, chat.autoRead, "settings_chat_auto_read", onChatAutoRead)
                    if (ami != null) {
                        AmiVoiceSettingsSection(
                            state = ami,
                            onWifiOnly = onAmiWifiOnly,
                            onDownload = onAmiDownload,
                            onPause = onAmiPause,
                            onResume = onAmiResume,
                            onCancel = onAmiCancel,
                            onDelete = onAmiDelete,
                            onVoice = onAmiVoice,
                            onSourceTemplate = onAmiSource,
                            onBenchmark = onAmiBenchmark,
                            onPreload = onAmiPreload,
                            onQuality = onAmiQuality,
                            onFastDownload = onAmiFastDownload,
                            onFastCancel = onAmiFastCancel,
                            onFastDelete = onAmiFastDelete,
                        )
                    }
                }
                SettingsPage.CHARACTER -> {
                    if (characterRenderMode != null) {
                        Group(Res.string.wp6_group_asa, "settings_asa_heading") {
                            val live2d = characterRenderMode == CharacterRenderMode.LIVE2D
                            ToggleRow(Res.string.wp6_live2d_label, live2d, "settings_character_render", info = stringResource(Res.string.wp6_live2d_body), onChange = { checked ->
                                onCharacterRenderMode(if (checked) CharacterRenderMode.LIVE2D else CharacterRenderMode.SPRITE)
                            })
                            if (live2dModelName != null) {
                                Text(
                                    stringResource(Res.string.settings_character_model, live2dModelName),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("settings_character_model"),
                                )
                            }
                            if (live2d && !live2dAvailable) Note(Res.string.wp6_live2d_unavailable)
                        }
                    }
                    if (floating != null) {
                        Group(Res.string.wp6_group_floating, "settings_floating_heading") {
                            Note(Res.string.wp6_floating_label)
                            FloatingAsaSettingsSection(state = floating, onToggle = onFloatingChange, onSize = onBubbleSize)
                        }
                    }
                }
                SettingsPage.LOOK -> if (themeChoice != null) {
                    Group(Res.string.wp6_group_look, "settings_look_heading") {
                        Text(stringResource(Res.string.wp6_theme_label), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        FlowRow(
                            Modifier.fillMaxWidth().selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                        ) {
                            listOf(AsaThemeChoice.SYSTEM, AsaThemeChoice.LIGHT, AsaThemeChoice.DARK).forEach { choice ->
                                AsaChoiceChip(
                                    label = stringResource(themeName(choice)),
                                    selected = themeChoice == choice,
                                    onClick = { onThemeChoice(choice) },
                                    modifier = Modifier.testTag("settings_theme_" + choice.name),
                                )
                            }
                        }
                    }
                }
                SettingsPage.SCHEDULE -> {
                    if (scheduleReminder != null) {
                        Group(Res.string.schedule_reminder_group, "settings_schedule_heading", info = stringResource(Res.string.schedule_reminder_help)) {
                            Text(stringResource(Res.string.schedule_reminder_label), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                            FlowRow(
                                Modifier.fillMaxWidth().selectableGroup(),
                                horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                            ) {
                                io.github.tavantuan24.asalife.domain.schedule.ScheduleReminderPolicy.CHOICES.forEach { minutes ->
                                    AsaChoiceChip(
                                        label = if (minutes == 0) stringResource(Res.string.schedule_reminder_off) else stringResource(Res.string.schedule_reminder_minutes, minutes.toString()),
                                        selected = scheduleReminder == minutes,
                                        onClick = { onScheduleReminder(minutes) },
                                        modifier = Modifier.testTag("settings_schedule_reminder_$minutes"),
                                    )
                                }
                            }
                            if (scheduleNow != null) ToggleRow(Res.string.schedule_now_label, scheduleNow, "settings_schedule_now", onScheduleNow)
                        }
                    }
                    if (nudgesEnabled != null) {
                        val nudgesInfo = listOf(Res.string.wp6_nudges_intro, Res.string.wp6_nudges_example, Res.string.wp6_nudges_timing)
                            .map { stringResource(it) }.joinToString("\n")
                        Group(Res.string.wp6_group_nudges, "settings_nudges_heading", info = nudgesInfo) {
                            ToggleRow(Res.string.wp6_nudges_label, nudgesEnabled, "settings_nudges", onNudgesChange)
                            if (nudgesEnabled && nudgeFrequency != null) {
                                Text(stringResource(Res.string.nudge_frequency_label), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                                FlowRow(
                                    Modifier.fillMaxWidth().selectableGroup(),
                                    horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                                ) {
                                    listOf(
                                        NudgeFrequency.RARE to Res.string.nudge_frequency_rare,
                                        NudgeFrequency.DAILY to Res.string.nudge_frequency_daily,
                                    ).forEach { (choice, label) ->
                                        AsaChoiceChip(
                                            label = stringResource(label),
                                            selected = nudgeFrequency == choice,
                                            onClick = { onNudgeFrequency(choice) },
                                            modifier = Modifier.testTag("settings_nudge_frequency_" + choice.name),
                                        )
                                    }
                                }
                            }
                            if (nudgePermissionDenied) {
                                AsaStatusMessage(
                                    stringResource(Res.string.wp6_nudges_denied),
                                    AsaMessageTone.Warning,
                                    modifier = Modifier.testTag("settings_nudge_denied"),
                                )
                            }
                        }
                    }
                }
                SettingsPage.LOCK -> wallpaperSettings?.invoke()
                SettingsPage.DATA -> if (chat != null) {
                    Group(Res.string.wp6_group_data, "settings_chat_heading") {
                        ChatDataSection(chat, onChatShareProfile, onChatDeleteHistory, onChatRetryPreferences, onOpenMemory, onChatReport)
                    }
                }
                SettingsPage.ABOUT -> Group(Res.string.wp6_group_about, "settings_about_heading") {
                    if (appVersion.isNotBlank()) {
                        Text(
                            stringResource(Res.string.wp6_version, appVersion),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("settings_version"),
                        )
                    }
                    Text(
                        stringResource(Res.string.settings_live2d_license_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("settings_live2d_license"),
                    )
                    Note(Res.string.settings_live2d_license_body)
                    Note(Res.string.wp6_font_license)
                }
            }
        }
    }
}

private fun pageTitle(page: SettingsPage): StringResource = when (page) {
    SettingsPage.HUB -> Res.string.wp6_settings_title
    SettingsPage.PERSONALITY -> Res.string.settings_page_personality
    SettingsPage.VOICE -> Res.string.settings_page_voice
    SettingsPage.CHARACTER -> Res.string.settings_page_character
    SettingsPage.LOOK -> Res.string.wp6_group_look
    SettingsPage.SCHEDULE -> Res.string.settings_page_schedule
    SettingsPage.LOCK -> Res.string.settings_page_lock
    SettingsPage.DATA -> Res.string.wp6_group_data
    SettingsPage.ABOUT -> Res.string.wp6_group_about
}

private fun themeName(choice: AsaThemeChoice): StringResource = when (choice) {
    AsaThemeChoice.SYSTEM -> Res.string.wp6_theme_system
    AsaThemeChoice.LIGHT -> Res.string.wp6_theme_light
    AsaThemeChoice.DARK -> Res.string.wp6_theme_dark
}

private fun personalityName(choice: AsaPersonality): StringResource = when (choice) {
    AsaPersonality.CHEERFUL -> Res.string.settings_personality_cheerful
    AsaPersonality.GENTLE -> Res.string.settings_personality_gentle
    AsaPersonality.PLAYFUL -> Res.string.settings_personality_playful
    AsaPersonality.CALM -> Res.string.settings_personality_calm
    AsaPersonality.COACH -> Res.string.settings_personality_coach
    AsaPersonality.CUSTOM -> Res.string.settings_personality_custom
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonalitySection(
    personality: AsaPersonality,
    savedCustom: String,
    online: Boolean,
    onPersonalityChange: ((AsaPersonality) -> Unit)?,
    onCustomSave: (String) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf<String?>(null) }
    val custom = draft ?: savedCustom
    Group(
        Res.string.settings_personality_heading,
        "settings_personality_heading",
        info = stringResource(Res.string.settings_personality_help),
    ) {
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        ) {
            AsaPersonality.entries.forEach { choice ->
                val label = when (choice) {
                    AsaPersonality.CHEERFUL -> Res.string.settings_personality_cheerful
                    AsaPersonality.GENTLE -> Res.string.settings_personality_gentle
                    AsaPersonality.PLAYFUL -> Res.string.settings_personality_playful
                    AsaPersonality.CALM -> Res.string.settings_personality_calm
                    AsaPersonality.COACH -> Res.string.settings_personality_coach
                    AsaPersonality.CUSTOM -> Res.string.settings_personality_custom
                }
                AsaChoiceChip(
                    label = stringResource(label),
                    selected = personality == choice,
                    onClick = { onPersonalityChange?.invoke(choice) },
                    enabled = onPersonalityChange != null,
                    modifier = Modifier.testTag("settings_personality_${choice.name}"),
                )
            }
        }
        val description = when (personality) {
            AsaPersonality.CHEERFUL -> Res.string.settings_personality_cheerful_desc
            AsaPersonality.GENTLE -> Res.string.settings_personality_gentle_desc
            AsaPersonality.PLAYFUL -> Res.string.settings_personality_playful_desc
            AsaPersonality.CALM -> Res.string.settings_personality_calm_desc
            AsaPersonality.COACH -> Res.string.settings_personality_coach_desc
            AsaPersonality.CUSTOM -> Res.string.settings_personality_custom_desc
        }
        Note(description, Modifier.testTag("settings_personality_desc"))
        if (personality == AsaPersonality.CUSTOM) {
            val maxLength = AsaPersonality.CUSTOM_MAX
            val trimmed = custom.trim()
            OutlinedTextField(
                value = custom,
                onValueChange = { draft = it.take(maxLength) },
                label = { Text(stringResource(Res.string.settings_personality_custom_label)) },
                placeholder = { Text(stringResource(Res.string.settings_personality_custom_placeholder)) },
                supportingText = { Text(stringResource(Res.string.settings_personality_counter, custom.length, maxLength)) },
                modifier = Modifier.fillMaxWidth().testTag("settings_personality_custom"),
                maxLines = 4,
            )
            AsaSecondaryButton(
                label = stringResource(Res.string.settings_personality_save),
                onClick = {
                    draft = trimmed
                    onCustomSave(trimmed)
                },
                enabled = trimmed.isNotEmpty() && trimmed != savedCustom,
                modifier = Modifier.testTag("settings_personality_save").heightIn(min = 48.dp),
            )
        }
        if (!online) Note(Res.string.settings_personality_offline, Modifier.testTag("settings_personality_offline"))
    }
}

@Composable
private fun Group(
    title: org.jetbrains.compose.resources.StringResource,
    tag: String,
    info: String? = null,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, AsaShapes.card)
            .padding(AsaSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() }.testTag(tag),
            )
            if (info != null) AsaInfoHint(info)
        }
        content()
    }
}

@Composable
private fun Note(text: org.jetbrains.compose.resources.StringResource, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/** A real switch: its state always comes from the caller's stored value. */
@Composable
internal fun ToggleRow(
    label: org.jetbrains.compose.resources.StringResource,
    checked: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
    info: String? = null,
) {
    // The whole row is one switch so the label is tappable and TalkBack reads it with the state.
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).padding(end = AsaSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (info != null) AsaInfoHint(info)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun ChatDataSection(
    chat: SettingsChatState,
    onShareProfile: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onRetryPreferences: () -> Unit,
    onOpenMemory: () -> Unit,
    onReport: (String) -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    if (chat.onlineAvailable) {
        when (chat.preferencesStatus) {
            ChatPreferencesStatus.LOADING -> {
                Note(Res.string.wp6_chat_prefs_loading, Modifier.testTag("settings_chat_prefs_loading"))
            }
            ChatPreferencesStatus.LOAD_FAILED -> {
                PreferenceProblem(Res.string.wp6_chat_prefs_load_failed, "settings_chat_prefs_load_failed", onRetryPreferences)
            }
            ChatPreferencesStatus.SAVED, ChatPreferencesStatus.SAVING, ChatPreferencesStatus.UNSAVED -> {
                if (chat.preferencesStatus == ChatPreferencesStatus.SAVING) {
                    AsaStatusMessage(
                        stringResource(Res.string.wp6_chat_prefs_saving),
                        AsaMessageTone.Info,
                        announce = true,
                        modifier = Modifier.testTag("settings_chat_prefs_saving"),
                    )
                }
                // Whether and what gets sent is a privacy disclosure, so these stay visible rather than behind a (!).
                Note(Res.string.wp6_chat_mode_body, Modifier.testTag("settings_chat_online_note"))
                ToggleRow(Res.string.wp6_share_profile, chat.shareProfile, "settings_chat_share_profile", onShareProfile)
                Note(Res.string.wp6_share_profile_body)
                if (chat.preferencesStatus == ChatPreferencesStatus.UNSAVED) {
                    PreferenceProblem(Res.string.wp6_chat_prefs_unsaved, "settings_chat_prefs_unsaved", onRetryPreferences)
                }
                Text(
                    stringResource(Res.string.wp6_sent_scope_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Note(Res.string.wp6_consent_scope, Modifier.testTag("settings_chat_privacy"))
            }
        }
    } else {
        Note(Res.string.wp6_chat_offline_only, Modifier.testTag("settings_chat_privacy"))
    }
    val askDelete: () -> Unit = { confirm = true }
    AsaSecondaryButton(
        label = stringResource(Res.string.asa_memory_title),
        onClick = onOpenMemory,
        modifier = Modifier.fillMaxWidth().testTag("settings_asa_memory"),
    )
    AsaSecondaryButton(
        label = stringResource(Res.string.wp6_delete_history),
        onClick = askDelete,
        modifier = Modifier.fillMaxWidth().testTag("settings_chat_delete_history"),
    )
    chat.deleteOutcome?.let { outcome ->
        val (text, tone) = when (outcome) {
            ChatDeleteOutcome.LOCAL_ONLY -> Res.string.wp6_delete_local to AsaMessageTone.Success
            ChatDeleteOutcome.LOCAL_AND_REMOTE -> Res.string.wp6_delete_both to AsaMessageTone.Success
            ChatDeleteOutcome.REMOTE_FAILED -> Res.string.wp6_delete_remote_failed to AsaMessageTone.Warning
            ChatDeleteOutcome.LOCAL_FAILED -> Res.string.wp6_delete_local_failed to AsaMessageTone.Error
        }
        AsaStatusMessage(stringResource(text), tone, announce = true, modifier = Modifier.testTag("settings_chat_notice"))
        if (outcome == ChatDeleteOutcome.LOCAL_FAILED) {
            TextButton(
                onClick = askDelete,
                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_chat_delete_retry"),
            ) {
                Text(stringResource(Res.string.retry))
            }
        }
    }
    // Reports reach the developer through the chat server (Google Play AI-generated content policy).
    if (chat.onlineAvailable) ReportSection(chat, onReport)
    if (confirm) {
        // Builds without a chat server never sent anything, so only the phone's copy exists.
        val remote = chat.onlineAvailable
        AlertDialog(
            onDismissRequest = { confirm = false },
            modifier = Modifier.testTag("settings_chat_delete_dialog"),
            title = { Text(stringResource(Res.string.wp6_delete_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.wp6_delete_body))
                    if (remote) Text(stringResource(Res.string.wp6_delete_body_remote))
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = false
                        onDelete()
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("settings_chat_delete_confirm"),
                ) { Text(stringResource(Res.string.wp6_delete_confirm)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirm = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("settings_chat_delete_cancel"),
                ) { Text(stringResource(Res.string.wp6_delete_cancel)) }
            },
        )
    }
}

/** Asa's latest replies, each with Báo cáo; a reported reply leaves the list and is hidden in chat. */
@Composable
private fun ReportSection(chat: SettingsChatState, onReport: (String) -> Unit) {
    Text(
        stringResource(Res.string.settings_report_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() }.testTag("settings_report_heading"),
    )
    Note(Res.string.settings_report_body)
    chat.reportNotice?.let { notice ->
        val ok = notice == ChatNotice.REPORTED
        AsaStatusMessage(
            stringResource(if (ok) Res.string.chat_reported else Res.string.chat_report_failed),
            if (ok) AsaMessageTone.Success else AsaMessageTone.Error,
            announce = true,
            modifier = Modifier.testTag("settings_report_notice"),
        )
    }
    if (chat.reportable.isEmpty()) {
        Note(Res.string.settings_report_empty, Modifier.testTag("settings_report_empty"))
        return
    }
    chat.reportable.forEach { line ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().testTag("settings_report_row"),
        ) {
            Text(
                line.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            AsaTextButton(
                label = stringResource(Res.string.chat_report),
                onClick = { onReport(line.id) },
                modifier = Modifier.testTag("settings_report"),
            )
        }
    }
}

@Composable
private fun PreferenceProblem(
    message: org.jetbrains.compose.resources.StringResource,
    tag: String,
    onRetry: () -> Unit,
) {
    AsaStatusMessage(
        stringResource(message),
        AsaMessageTone.Error,
        announce = true,
        modifier = Modifier.testTag(tag),
    )
    TextButton(
        onClick = onRetry,
        modifier = Modifier.heightIn(min = 48.dp).testTag("settings_chat_prefs_retry"),
    ) {
        Text(stringResource(Res.string.retry))
    }
}

