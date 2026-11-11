package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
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
import io.github.tavantuan24.asalife.resources.ami_test_pack
import io.github.tavantuan24.asalife.resources.ami_test_pack_body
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
    onPreload: () -> Unit = {},
    onTestPack: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(state.packReady) {
        if (state.packReady) onPreload()
    }
    // Settings stays on the legacy AsaTheme. Status colors exist only inside AsaV2Theme,
    // so this section carries the surrounding light/dark choice across that boundary.
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    AsaV2Theme(darkTheme = dark) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = AsaSpacing.md).testTag("settings_ami"),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
    ) {
        Text(
            text = stringResource(Res.string.ami_section_title),
            modifier = Modifier.padding(top = AsaSpacing.md).testTag("settings_ami_heading"),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(Res.string.ami_section_body),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(Res.string.ami_size, state.approxMegabytes),
            modifier = Modifier.testTag("settings_ami_size"),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(Res.string.ami_free, formatPackBytes(state.freeBytes)),
            modifier = Modifier.testTag("settings_ami_free"),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = stringResource(Res.string.ami_license),
            style = MaterialTheme.typography.bodySmall,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.ami_wifi_only),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            Switch(
                checked = state.wifiOnly,
                onCheckedChange = onWifiOnly,
                modifier = Modifier.testTag("settings_ami_wifi"),
            )
        }
        if (state.showTestPack) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.ami_test_pack),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = state.testPackSelected,
                    onCheckedChange = onTestPack,
                    modifier = Modifier.testTag("settings_ami_test_pack"),
                )
            }
            Text(
                text = stringResource(Res.string.ami_test_pack_body),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (state.phase == AmiDownloadPhase.DOWNLOADING || state.phase == AmiDownloadPhase.VERIFYING || state.phase == AmiDownloadPhase.PAUSED) {
            val fraction = if (state.bytesTotal <= 0L) 0f else (state.bytesDone.toFloat() / state.bytesTotal.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().padding(vertical = AsaSpacing.xs).testTag("settings_ami_progress"),
            )
            val progressLabel = when (state.phase) {
                AmiDownloadPhase.VERIFYING -> stringResource(Res.string.ami_verifying)
                AmiDownloadPhase.PAUSED -> stringResource(Res.string.ami_paused)
                else -> stringResource(Res.string.ami_progress, formatPackBytes(state.bytesDone), formatPackBytes(state.bytesTotal))
            }
            Text(
                text = progressLabel,
                modifier = Modifier.testTag("settings_ami_progress_label"),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.phase == AmiDownloadPhase.READY) {
            AsaStatusMessage(
                text = stringResource(Res.string.ami_ready),
                tone = AsaMessageTone.Success,
                modifier = Modifier.testTag("settings_ami_ready"),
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
            AsaStatusMessage(
                text = problemText,
                tone = AsaMessageTone.Error,
                modifier = Modifier.testTag("settings_ami_message"),
            )
        }
        if (state.phase == AmiDownloadPhase.DOWNLOADING) {
            AsaSecondaryButton(
                label = stringResource(Res.string.ami_pause),
                onClick = onPause,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_pause"),
            )
        }
        if (state.phase == AmiDownloadPhase.PAUSED) {
            AsaPrimaryButton(
                label = stringResource(Res.string.ami_resume),
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_resume"),
            )
        }
        if (state.phase == AmiDownloadPhase.IDLE || state.phase == AmiDownloadPhase.FAILED) {
            AsaPrimaryButton(
                label = stringResource(Res.string.ami_download),
                onClick = onDownload,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_download"),
            )
        }
        if (state.phase == AmiDownloadPhase.DOWNLOADING || state.phase == AmiDownloadPhase.PAUSED) {
            AsaTextButton(
                label = stringResource(Res.string.ami_cancel),
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_cancel"),
            )
        }
        if (state.packReady || state.phase == AmiDownloadPhase.PAUSED || state.bytesDone > 0L) {
            AsaTextButton(
                label = stringResource(Res.string.ami_delete),
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_delete"),
            )
        }
        Text(
            text = stringResource(Res.string.ami_voice),
            modifier = Modifier.padding(top = AsaSpacing.xs),
            style = MaterialTheme.typography.titleSmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
            AsaChoiceChip(
                label = stringResource(Res.string.ami_system),
                selected = state.voice == AmiVoiceChoice.SYSTEM,
                onClick = { onVoice(AmiVoiceChoice.SYSTEM) },
                modifier = Modifier.testTag("settings_ami_voice_system"),
            )
            AsaChoiceChip(
                label = stringResource(Res.string.ami_offline),
                selected = state.voice == AmiVoiceChoice.AMI,
                onClick = { onVoice(AmiVoiceChoice.AMI) },
                enabled = state.packReady,
                modifier = Modifier.testTag("settings_ami_voice_ami"),
            )
        }
        if (!state.packReady) {
            Text(
                text = stringResource(Res.string.ami_disabled),
                modifier = Modifier.testTag("settings_ami_disabled"),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (state.showBenchmark) {
            AsaTextButton(
                label = stringResource(Res.string.ami_benchmark),
                onClick = onBenchmark,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_benchmark"),
            )
            state.benchmarkResult?.let { result ->
                val parts = result.split(" — ", limit = 2)
                Text(
                    text = parts[0],
                    modifier = Modifier.fillMaxWidth().testTag("settings_ami_benchmark_result"),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (parts.size > 1) {
                    Text(
                        text = parts[1],
                        modifier = Modifier.fillMaxWidth().testTag("settings_ami_benchmark_stages"),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (state.showSourceField) {
            OutlinedTextField(
                value = state.sourceTemplate,
                onValueChange = onSourceTemplate,
                modifier = Modifier.fillMaxWidth().padding(vertical = AsaSpacing.xs).testTag("settings_ami_source"),
                label = { Text(stringResource(Res.string.ami_source)) },
                placeholder = { Text(stringResource(Res.string.ami_source_hint)) },
                singleLine = true,
            )
        }
    }
    }
}

internal fun formatPackBytes(bytes: Long): String {
    if (bytes < 0L) return "0 MB"
    val mbTimesTen = (bytes * 10L) / (1024L * 1024L)
    val whole = mbTimesTen / 10L
    val frac = mbTimesTen % 10L
    return if (frac == 0L) "$whole MB" else "$whole,$frac MB"
}
