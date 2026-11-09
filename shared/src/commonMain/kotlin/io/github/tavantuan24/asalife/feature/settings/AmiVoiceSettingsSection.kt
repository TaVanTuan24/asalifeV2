package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.ami_benchmark
import io.github.tavantuan24.asalife.resources.ami_cancel
import io.github.tavantuan24.asalife.resources.ami_delete
import io.github.tavantuan24.asalife.resources.ami_disabled
import io.github.tavantuan24.asalife.resources.ami_download
import io.github.tavantuan24.asalife.resources.ami_error_corrupt
import io.github.tavantuan24.asalife.resources.ami_error_hash
import io.github.tavantuan24.asalife.resources.ami_error_html
import io.github.tavantuan24.asalife.resources.ami_error_network
import io.github.tavantuan24.asalife.resources.ami_error_space
import io.github.tavantuan24.asalife.resources.ami_error_wifi
import io.github.tavantuan24.asalife.resources.ami_free
import io.github.tavantuan24.asalife.resources.ami_license
import io.github.tavantuan24.asalife.resources.ami_offline
import io.github.tavantuan24.asalife.resources.ami_pause
import io.github.tavantuan24.asalife.resources.ami_paused
import io.github.tavantuan24.asalife.resources.ami_progress
import io.github.tavantuan24.asalife.resources.ami_ready
import io.github.tavantuan24.asalife.resources.ami_resume
import io.github.tavantuan24.asalife.resources.ami_section_body
import io.github.tavantuan24.asalife.resources.ami_section_title
import io.github.tavantuan24.asalife.resources.ami_size
import io.github.tavantuan24.asalife.resources.ami_source
import io.github.tavantuan24.asalife.resources.ami_source_hint
import io.github.tavantuan24.asalife.resources.ami_system
import io.github.tavantuan24.asalife.resources.ami_verifying
import io.github.tavantuan24.asalife.resources.ami_voice
import io.github.tavantuan24.asalife.resources.ami_wifi_only
import org.jetbrains.compose.resources.stringResource

@Composable
fun AmiVoiceSettingsSection(
    state: AmiVoiceUiState,
    onWifiOnly: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onVoice: (AmiVoiceChoice) -> Unit,
    onSourceTemplate: (String) -> Unit,
    onBenchmark: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().testTag("settings_ami")) {
        Text(
            text = stringResource(Res.string.ami_section_title),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).testTag("settings_ami_heading"),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(Res.string.ami_section_body),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(Res.string.ami_size, state.approxMegabytes),
            modifier = Modifier.padding(horizontal = 16.dp).testTag("settings_ami_size"),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(Res.string.ami_free, formatPackBytes(state.freeBytes)),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp).testTag("settings_ami_free"),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(Res.string.ami_license),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
        )
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.ami_wifi_only),
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = state.wifiOnly,
                onCheckedChange = onWifiOnly,
                modifier = Modifier.testTag("settings_ami_wifi"),
            )
        }
        if (state.phase == AmiDownloadPhase.DOWNLOADING || state.phase == AmiDownloadPhase.VERIFYING || state.phase == AmiDownloadPhase.PAUSED) {
            val fraction = if (state.bytesTotal <= 0L) 0f else (state.bytesDone.toFloat() / state.bytesTotal.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("settings_ami_progress"),
            )
            Text(
                text = when (state.phase) {
                    AmiDownloadPhase.VERIFYING -> stringResource(Res.string.ami_verifying)
                    AmiDownloadPhase.PAUSED -> stringResource(Res.string.ami_paused)
                    else -> stringResource(Res.string.ami_progress, formatPackBytes(state.bytesDone), formatPackBytes(state.bytesTotal))
                },
                modifier = Modifier.padding(horizontal = 16.dp).testTag("settings_ami_progress_label"),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.phase == AmiDownloadPhase.READY) {
            Text(
                text = stringResource(Res.string.ami_ready),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("settings_ami_ready"),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val problemText = state.problem?.let { problem ->
            when (problem) {
                AmiPackProblem.HTML_INTERSTITIAL -> stringResource(Res.string.ami_error_html)
                AmiPackProblem.NETWORK -> stringResource(Res.string.ami_error_network)
                AmiPackProblem.HASH -> stringResource(Res.string.ami_error_hash)
                AmiPackProblem.SPACE -> stringResource(Res.string.ami_error_space, state.approxMegabytes)
                AmiPackProblem.WIFI -> stringResource(Res.string.ami_error_wifi)
                AmiPackProblem.CORRUPT -> stringResource(Res.string.ami_error_corrupt)
            }
        }
        if (problemText != null) {
            Text(
                text = problemText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("settings_ami_message"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            if (state.phase == AmiDownloadPhase.DOWNLOADING) {
                TextButton(onClick = onPause, modifier = Modifier.heightIn(min = 48.dp).testTag("settings_ami_pause")) {
                    Text(stringResource(Res.string.ami_pause))
                }
            }
            if (state.phase == AmiDownloadPhase.PAUSED) {
                TextButton(onClick = onResume, modifier = Modifier.heightIn(min = 48.dp).testTag("settings_ami_resume")) {
                    Text(stringResource(Res.string.ami_resume))
                }
            }
            if (state.phase == AmiDownloadPhase.IDLE || state.phase == AmiDownloadPhase.FAILED) {
                TextButton(onClick = onDownload, modifier = Modifier.heightIn(min = 48.dp).testTag("settings_ami_download")) {
                    Text(stringResource(Res.string.ami_download))
                }
            }
            if (state.phase == AmiDownloadPhase.DOWNLOADING || state.phase == AmiDownloadPhase.PAUSED) {
                TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp).testTag("settings_ami_cancel")) {
                    Text(stringResource(Res.string.ami_cancel))
                }
            }
            if (state.packReady || state.phase == AmiDownloadPhase.PAUSED || state.bytesDone > 0L) {
                TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp).testTag("settings_ami_delete")) {
                    Text(stringResource(Res.string.ami_delete))
                }
            }
        }
        Text(
            text = stringResource(Res.string.ami_voice),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            style = MaterialTheme.typography.titleSmall,
        )
        VoiceRow(
            label = stringResource(Res.string.ami_system),
            selected = state.voice == AmiVoiceChoice.SYSTEM,
            enabled = true,
            tag = "settings_ami_voice_system",
            onSelect = { onVoice(AmiVoiceChoice.SYSTEM) },
        )
        VoiceRow(
            label = stringResource(Res.string.ami_offline),
            selected = state.voice == AmiVoiceChoice.AMI,
            enabled = state.packReady,
            tag = "settings_ami_voice_ami",
            onSelect = { onVoice(AmiVoiceChoice.AMI) },
        )
        if (!state.packReady) {
            Text(
                text = stringResource(Res.string.ami_disabled),
                modifier = Modifier.padding(horizontal = 16.dp).testTag("settings_ami_disabled"),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (state.showBenchmark) {
            TextButton(
                onClick = onBenchmark,
                modifier = Modifier.padding(horizontal = 4.dp).heightIn(min = 48.dp).testTag("settings_ami_benchmark"),
            ) {
                Text(stringResource(Res.string.ami_benchmark))
            }
        }
        if (state.showSourceField) {
            OutlinedTextField(
                value = state.sourceTemplate,
                onValueChange = onSourceTemplate,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("settings_ami_source"),
                label = { Text(stringResource(Res.string.ami_source)) },
                placeholder = { Text(stringResource(Res.string.ami_source_hint)) },
                singleLine = true,
            )
        }
    }
}

@Composable
private fun VoiceRow(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    tag: String,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            enabled = enabled,
            modifier = Modifier.testTag(tag),
        )
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}

internal fun formatPackBytes(bytes: Long): String {
    if (bytes < 0L) return "0 MB"
    val mbTimesTen = (bytes * 10L) / (1024L * 1024L)
    val whole = mbTimesTen / 10L
    val frac = mbTimesTen % 10L
    return if (frac == 0L) "$whole MB" else "$whole,$frac MB"
}
