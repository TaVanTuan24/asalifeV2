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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.AsaThemeChoice
import io.github.tavantuan24.asalife.domain.chat.AsaPersonality
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.nudge.NudgeFrequency
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaSettingsSection
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaUiState
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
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
import io.github.tavantuan24.asalife.resources.settings_hub_asa
import io.github.tavantuan24.asalife.resources.settings_hub_app
import io.github.tavantuan24.asalife.resources.settings_hub_privacy
import io.github.tavantuan24.asalife.resources.settings_page_personality
import io.github.tavantuan24.asalife.resources.settings_page_voice
import io.github.tavantuan24.asalife.resources.settings_page_character
import io.github.tavantuan24.asalife.resources.settings_page_schedule
import io.github.tavantuan24.asalife.resources.settings_page_lock
import io.github.tavantuan24.asalife.app.components.CloseOnBack
import org.jetbrains.compose.resources.StringResource
import io.github.tavantuan24.asalife.resources.back
import io.github.tavantuan24.asalife.resources.settings_personality_calm
import io.github.tavantuan24.asalife.resources.settings_personality_cheerful
import io.github.tavantuan24.asalife.resources.settings_personality_coach
import io.github.tavantuan24.asalife.resources.settings_personality_custom
import io.github.tavantuan24.asalife.resources.settings_personality_gentle
import io.github.tavantuan24.asalife.resources.settings_personality_playful
import io.github.tavantuan24.asalife.resources.settings_character_model
import io.github.tavantuan24.asalife.resources.settings_live2d_license_body
import io.github.tavantuan24.asalife.resources.settings_live2d_license_title
import io.github.tavantuan24.asalife.resources.wp6_auto_read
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
import io.github.tavantuan24.asalife.resources.wp6_settings_title
import io.github.tavantuan24.asalife.resources.wp6_sound_effects
import io.github.tavantuan24.asalife.resources.wp6_theme_dark
import io.github.tavantuan24.asalife.resources.wp6_theme_label
import io.github.tavantuan24.asalife.resources.wp6_theme_light
import io.github.tavantuan24.asalife.resources.wp6_theme_system
import io.github.tavantuan24.asalife.resources.wp6_version
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.ToggleRow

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
