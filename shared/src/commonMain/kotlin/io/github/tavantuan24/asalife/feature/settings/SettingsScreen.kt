package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.overlay.BubbleSize
import io.github.tavantuan24.asalife.domain.repository.ProfileRepository
import io.github.tavantuan24.asalife.domain.repository.SettingsRepository
import io.github.tavantuan24.asalife.feature.detail.DetailScreen
import io.github.tavantuan24.asalife.feature.nudge.NudgeSettingsController
import io.github.tavantuan24.asalife.feature.nudge.NudgeToggle
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaSettingsSection
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaUiState
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.SoundGate
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.chat_auto_read
import io.github.tavantuan24.asalife.resources.chat_privacy_body
import io.github.tavantuan24.asalife.resources.chat_delete_cancel
import io.github.tavantuan24.asalife.resources.chat_delete_confirm
import io.github.tavantuan24.asalife.resources.chat_delete_confirm_body
import io.github.tavantuan24.asalife.resources.chat_delete_confirm_title
import io.github.tavantuan24.asalife.resources.chat_delete_done
import io.github.tavantuan24.asalife.resources.chat_delete_history
import io.github.tavantuan24.asalife.resources.chat_notice_delete
import io.github.tavantuan24.asalife.resources.nudges_body
import io.github.tavantuan24.asalife.resources.nudges_denied
import io.github.tavantuan24.asalife.resources.nudges_title
import io.github.tavantuan24.asalife.resources.profile_section
import io.github.tavantuan24.asalife.resources.profile_settings_complete
import io.github.tavantuan24.asalife.resources.profile_settings_edit
import io.github.tavantuan24.asalife.resources.settings_empty
import io.github.tavantuan24.asalife.resources.settings_icon_description
import io.github.tavantuan24.asalife.resources.settings_character_live2d
import io.github.tavantuan24.asalife.resources.settings_character_model
import io.github.tavantuan24.asalife.resources.settings_character_render
import io.github.tavantuan24.asalife.resources.settings_character_sprite
import io.github.tavantuan24.asalife.resources.settings_character_unavailable
import io.github.tavantuan24.asalife.resources.settings_live2d_license_body
import io.github.tavantuan24.asalife.resources.settings_live2d_license_title
import io.github.tavantuan24.asalife.resources.settings_sound
import io.github.tavantuan24.asalife.resources.settings_sound_off
import io.github.tavantuan24.asalife.resources.settings_sound_on
import io.github.tavantuan24.asalife.resources.tab_chat
import io.github.tavantuan24.asalife.resources.title_settings
import kotlinx.coroutines.flow.Flow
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
) : ViewModel() {
    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()
    private val _renderMode = MutableStateFlow(CharacterRenderMode.LIVE2D)
    val renderMode: StateFlow<CharacterRenderMode> = _renderMode.asStateFlow()
    private val _profileIncomplete = MutableStateFlow(false)
    val profileIncomplete: StateFlow<Boolean> = _profileIncomplete.asStateFlow()
    private val _nudgesEnabled = MutableStateFlow<Boolean?>(if (nudges == null) null else false)
    val nudgesEnabled: StateFlow<Boolean?> = _nudgesEnabled.asStateFlow()
    private val _nudgeDenied = MutableStateFlow(false)
    val nudgeDenied: StateFlow<Boolean> = _nudgeDenied.asStateFlow()
    private var userId: String? = null

    init {
        viewModelScope.launch {
            val profile = runCatching { profiles.initialize() }.getOrNull() ?: return@launch
            userId = profile.id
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
            if (nudges != null) {
                launch {
                    settings.observeNudgesEnabled(profile.id).collect { enabled ->
                        _nudgesEnabled.value = enabled == true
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

    fun setSound(enabled: Boolean) {
        _soundEnabled.value = enabled
        soundGate.setAppSfx(enabled)
        val id = userId ?: return
        viewModelScope.launch {
            settings.setSoundEnabled(id, enabled)
        }
    }

    fun setCharacterRenderMode(mode: CharacterRenderMode) {
        _renderMode.value = mode
        val id = userId ?: return
        viewModelScope.launch {
            settings.setCharacterRenderMode(id, mode.name)
        }
    }
}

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
    chatAutoRead: Boolean? = null,
    onChatAutoRead: (Boolean) -> Unit = {},
    onChatDeleteHistory: () -> Unit = {},
    chatDeleteFailed: Boolean = false,
    chatHistoryCleared: Flow<Unit>? = null,
    showProfile: Boolean = false,
    profileIncomplete: Boolean = false,
    onOpenProfile: () -> Unit = {},
    nudgesEnabled: Boolean? = null,
    onNudgesChange: (Boolean) -> Unit = {},
    nudgePermissionDenied: Boolean = false,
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
) {
    val snackbarHost = remember { SnackbarHostState() }
    val clearedMessage = stringResource(Res.string.chat_delete_done)
    LaunchedEffect(chatHistoryCleared, clearedMessage) {
        chatHistoryCleared?.collect {
            snackbarHost.showSnackbar(clearedMessage)
        }
    }
    Box(modifier) {
        DetailScreen(
            title = stringResource(Res.string.title_settings),
            body = stringResource(Res.string.settings_empty),
            onBack = onBack,
            modifier = Modifier.fillMaxSize(),
            titleIcon = "icon_settings_256",
            titleIconDescription = stringResource(Res.string.settings_icon_description),
            extra = {
            if (showProfile) {
                Text(
                    text = stringResource(Res.string.profile_section),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).testTag("settings_profile_heading"),
                    style = MaterialTheme.typography.titleMedium,
                )
                TextButton(
                    onClick = onOpenProfile,
                    modifier = Modifier.padding(horizontal = 4.dp).heightIn(min = 48.dp).testTag("settings_profile"),
                ) {
                    Text(
                        stringResource(
                            if (profileIncomplete) {
                                Res.string.profile_settings_complete
                            } else {
                                Res.string.profile_settings_edit
                            },
                        ),
                    )
                }
            }
            if (nudgesEnabled != null) {
                Text(
                    text = stringResource(Res.string.nudges_title),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(Res.string.nudges_body),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.nudges_title),
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = nudgesEnabled,
                        onCheckedChange = onNudgesChange,
                        modifier = Modifier.testTag("settings_nudges"),
                    )
                }
                if (nudgePermissionDenied) {
                    Text(
                        text = stringResource(Res.string.nudges_denied),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("settings_nudge_denied"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.settings_sound),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(if (soundEnabled) Res.string.settings_sound_on else Res.string.settings_sound_off),
                    modifier = Modifier.padding(end = 12.dp),
                )
                Switch(
                    checked = soundEnabled,
                    onCheckedChange = onSoundChange,
                    modifier = Modifier.testTag("settings_sound"),
                )
            }
            if (chatAutoRead != null) {
                ChatSettingsSection(
                    autoRead = chatAutoRead,
                    onAutoRead = onChatAutoRead,
                    onDeleteHistory = onChatDeleteHistory,
                    deleteFailed = chatDeleteFailed,
                )
            }
            if (floating != null) {
                FloatingAsaSettingsSection(
                    state = floating,
                    onToggle = onFloatingChange,
                    onSize = onBubbleSize,
                )
            }
            if (characterRenderMode != null) {
                CharacterRenderSection(
                    mode = characterRenderMode,
                    modelName = live2dModelName,
                    live2dAvailable = live2dAvailable,
                    onMode = onCharacterRenderMode,
                )
            }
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
        },
        )
        SnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        )
    }
}

@Composable
private fun ChatSettingsSection(
    autoRead: Boolean,
    onAutoRead: (Boolean) -> Unit,
    onDeleteHistory: () -> Unit,
    deleteFailed: Boolean,
) {
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.tab_chat),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).testTag("settings_chat_heading"),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(Res.string.chat_privacy_body),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("settings_chat_privacy"),
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.chat_auto_read),
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = autoRead,
                onCheckedChange = onAutoRead,
                modifier = Modifier.testTag("settings_chat_auto_read"),
            )
        }
        TextButton(
            onClick = { confirm = true },
            modifier = Modifier.padding(horizontal = 4.dp).heightIn(min = 48.dp).testTag("settings_chat_delete_history"),
        ) {
            Text(stringResource(Res.string.chat_delete_history))
        }
        if (confirm) {
            AlertDialog(
                onDismissRequest = { confirm = false },
                modifier = Modifier.testTag("settings_chat_delete_dialog"),
                title = { Text(stringResource(Res.string.chat_delete_confirm_title)) },
                text = { Text(stringResource(Res.string.chat_delete_confirm_body)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirm = false
                            onDeleteHistory()
                        },
                        modifier = Modifier.testTag("settings_chat_delete_confirm"),
                    ) {
                        Text(stringResource(Res.string.chat_delete_confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { confirm = false },
                        modifier = Modifier.testTag("settings_chat_delete_cancel"),
                    ) {
                        Text(stringResource(Res.string.chat_delete_cancel))
                    }
                },
            )
        }
        if (deleteFailed) {
            Text(
                text = stringResource(Res.string.chat_notice_delete),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("settings_chat_notice"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CharacterRenderSection(
    mode: CharacterRenderMode,
    modelName: String?,
    live2dAvailable: Boolean,
    onMode: (CharacterRenderMode) -> Unit,
) {
    val live2d = mode == CharacterRenderMode.LIVE2D
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.settings_character_render),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(
                if (live2d) Res.string.settings_character_live2d else Res.string.settings_character_sprite,
            ),
            modifier = Modifier.padding(end = 12.dp),
        )
        Switch(
            checked = live2d,
            onCheckedChange = { checked ->
                onMode(if (checked) CharacterRenderMode.LIVE2D else CharacterRenderMode.SPRITE)
            },
            modifier = Modifier.testTag("settings_character_render"),
        )
    }
    if (modelName != null) {
        Text(
            text = stringResource(Res.string.settings_character_model, modelName),
            modifier = Modifier.padding(horizontal = 16.dp).testTag("settings_character_model"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (live2d && !live2dAvailable) {
        Text(
            text = stringResource(Res.string.settings_character_unavailable),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    Text(
        text = stringResource(Res.string.settings_live2d_license_title),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).testTag("settings_live2d_license"),
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        text = stringResource(Res.string.settings_live2d_license_body),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodyMedium,
    )
}
