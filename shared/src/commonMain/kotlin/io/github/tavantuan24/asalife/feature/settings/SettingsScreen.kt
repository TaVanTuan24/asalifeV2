package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaSettingsSection
import io.github.tavantuan24.asalife.feature.overlay.FloatingAsaUiState
import io.github.tavantuan24.asalife.platform.SoundGate
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.settings_empty
import io.github.tavantuan24.asalife.resources.settings_icon_description
import io.github.tavantuan24.asalife.resources.settings_sound
import io.github.tavantuan24.asalife.resources.settings_sound_off
import io.github.tavantuan24.asalife.resources.settings_sound_on
import io.github.tavantuan24.asalife.resources.title_settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

class SettingsViewModel(
    private val profiles: ProfileRepository,
    private val settings: SettingsRepository,
    private val soundGate: SoundGate,
) : ViewModel() {
    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()
    private var userId: String? = null

    init {
        viewModelScope.launch {
            val profile = runCatching { profiles.initialize() }.getOrNull() ?: return@launch
            userId = profile.id
            settings.observeSound(profile.id).collect { enabled ->
                val value = enabled ?: true
                _soundEnabled.value = value
                soundGate.setAppSfx(value)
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
) {
    DetailScreen(
        title = stringResource(Res.string.title_settings),
        body = stringResource(Res.string.settings_empty),
        onBack = onBack,
        modifier = modifier,
        titleIcon = "icon_settings_256",
        titleIconDescription = stringResource(Res.string.settings_icon_description),
        extra = {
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
            if (floating != null) {
                FloatingAsaSettingsSection(
                    state = floating,
                    onToggle = onFloatingChange,
                    onSize = onBubbleSize,
                )
            }
        },
    )
}
