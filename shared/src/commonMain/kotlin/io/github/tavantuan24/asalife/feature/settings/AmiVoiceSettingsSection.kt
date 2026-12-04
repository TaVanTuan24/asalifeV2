package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaInfoHint
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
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
import io.github.tavantuan24.asalife.resources.ami_error_storage
import io.github.tavantuan24.asalife.resources.ami_error_wifi
import io.github.tavantuan24.asalife.resources.ami_fast_delete
import io.github.tavantuan24.asalife.resources.ami_fast_download
import io.github.tavantuan24.asalife.resources.ami_free
import io.github.tavantuan24.asalife.resources.ami_license
import io.github.tavantuan24.asalife.resources.ami_offline
import io.github.tavantuan24.asalife.resources.ami_pause
import io.github.tavantuan24.asalife.resources.ami_paused
import io.github.tavantuan24.asalife.resources.ami_progress
import io.github.tavantuan24.asalife.resources.ami_quality
import io.github.tavantuan24.asalife.resources.ami_quality_fast
import io.github.tavantuan24.asalife.resources.ami_quality_fast_body
import io.github.tavantuan24.asalife.resources.ami_quality_fast_pending
import io.github.tavantuan24.asalife.resources.ami_quality_fast_ready
import io.github.tavantuan24.asalife.resources.ami_quality_natural
import io.github.tavantuan24.asalife.resources.ami_quality_natural_body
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
import io.github.tavantuan24.asalife.app.components.ToggleRow

@OptIn(ExperimentalLayoutApi::class)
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
    onQuality: (AmiVoiceQuality) -> Unit = {},
    onFastDownload: () -> Unit = {},
    onFastCancel: () -> Unit = {},
    onFastDelete: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(state.packReady) {
        if (state.packReady) onPreload()
    }
    // Sits inside the Âm thanh group of Cài đặt, which already applies AsaV2Theme and the card padding.
    // The group is not a Surface, so give plain Text the card's content colour (dark theme included).
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Column(
        modifier.fillMaxWidth().padding(top = AsaSpacing.xs).testTag("settings_ami"),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(Res.string.ami_section_title),
                modifier = Modifier.weight(1f, fill = false).semantics { heading() }.testTag("settings_ami_heading"),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            AsaInfoHint(stringResource(Res.string.ami_section_body))
        }
        AmiNote(stringResource(Res.string.ami_size, state.approxMegabytes), Modifier.testTag("settings_ami_size"))
        AmiNote(stringResource(Res.string.ami_free, formatPackBytes(state.freeBytes)), Modifier.testTag("settings_ami_free"))
        AmiNote(stringResource(Res.string.ami_license))
        ToggleRow(Res.string.ami_wifi_only, state.wifiOnly, "settings_ami_wifi", onWifiOnly)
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
        val problemText = state.problem?.let { amiProblemText(it, state.approxMegabytes) }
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
            AsaSecondaryButton(
                label = stringResource(Res.string.ami_resume),
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_resume"),
            )
        }
        if (state.phase == AmiDownloadPhase.IDLE || state.phase == AmiDownloadPhase.FAILED) {
            AsaSecondaryButton(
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
        FlowRow(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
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
        if (state.showQuality && state.packReady) {
            AmiQualityChooser(
                state = state,
                onQuality = onQuality,
                onFastDownload = onFastDownload,
                onFastCancel = onFastCancel,
                onFastDelete = onFastDelete,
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

@Composable
private fun AmiNote(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmiQualityChooser(
    state: AmiVoiceUiState,
    onQuality: (AmiVoiceQuality) -> Unit,
    onFastDownload: () -> Unit,
    onFastCancel: () -> Unit,
    onFastDelete: () -> Unit,
) {
    val fast = state.fast
    Row(Modifier.padding(top = AsaSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(Res.string.ami_quality),
            modifier = Modifier.weight(1f, fill = false).testTag("settings_ami_quality"),
            style = MaterialTheme.typography.titleSmall,
        )
        AsaInfoHint(
            if (state.quality == AmiVoiceQuality.FAST) {
                stringResource(Res.string.ami_quality_fast_body, fast.approxMegabytes)
            } else {
                stringResource(Res.string.ami_quality_natural_body)
            },
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
        AsaChoiceChip(
            label = stringResource(Res.string.ami_quality_natural),
            selected = state.quality == AmiVoiceQuality.NATURAL,
            onClick = { onQuality(AmiVoiceQuality.NATURAL) },
            modifier = Modifier.testTag("settings_ami_quality_natural"),
        )
        AsaChoiceChip(
            label = stringResource(Res.string.ami_quality_fast),
            selected = state.quality == AmiVoiceQuality.FAST,
            onClick = { onQuality(AmiVoiceQuality.FAST) },
            modifier = Modifier.testTag("settings_ami_quality_fast"),
        )
    }
    if (state.quality != AmiVoiceQuality.FAST) return
    val busy = fast.phase == AmiDownloadPhase.DOWNLOADING || fast.phase == AmiDownloadPhase.VERIFYING
    if (busy) {
        val fraction = if (fast.bytesTotal <= 0L) 0f else (fast.bytesDone.toFloat() / fast.bytesTotal.toFloat()).coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth().padding(vertical = AsaSpacing.xs).testTag("settings_ami_fast_progress"),
        )
        Text(
            text = if (fast.phase == AmiDownloadPhase.VERIFYING) {
                stringResource(Res.string.ami_verifying)
            } else {
                stringResource(Res.string.ami_progress, formatPackBytes(fast.bytesDone), formatPackBytes(fast.bytesTotal))
            },
            modifier = Modifier.testTag("settings_ami_fast_progress_label"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (fast.ready) {
        AsaStatusMessage(
            text = stringResource(Res.string.ami_quality_fast_ready),
            tone = AsaMessageTone.Success,
            modifier = Modifier.testTag("settings_ami_fast_ready"),
        )
        val problem = fast.problem
        val paused = fast.phase == AmiDownloadPhase.PAUSED
        val failed = fast.phase == AmiDownloadPhase.FAILED
        if ((failed || paused) && problem != null) {
            AsaStatusMessage(
                text = amiProblemText(problem, fast.approxMegabytes),
                tone = AsaMessageTone.Error,
                modifier = Modifier.testTag("settings_ami_fast_message"),
            )
        }
        if (failed && problem != null) {
            AsaSecondaryButton(
                label = stringResource(Res.string.ami_fast_download),
                onClick = onFastDownload,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_fast_download"),
            )
        }
        if (paused) {
            AsaSecondaryButton(
                label = stringResource(Res.string.ami_resume),
                onClick = onFastDownload,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_fast_download"),
            )
        }
        AsaTextButton(
            label = stringResource(Res.string.ami_fast_delete),
            onClick = onFastDelete,
            modifier = Modifier.fillMaxWidth().testTag("settings_ami_fast_delete"),
        )
        if (busy) {
            AsaTextButton(
                label = stringResource(Res.string.ami_cancel),
                onClick = onFastCancel,
                modifier = Modifier.fillMaxWidth().testTag("settings_ami_fast_cancel"),
            )
        }
        return
    }
    fast.problem?.let { problem ->
        AsaStatusMessage(
            text = amiProblemText(problem, fast.approxMegabytes),
            tone = AsaMessageTone.Error,
            modifier = Modifier.testTag("settings_ami_fast_message"),
        )
    }
    Text(
        text = stringResource(Res.string.ami_quality_fast_pending),
        style = MaterialTheme.typography.bodySmall,
    )
    if (busy) {
        AsaTextButton(
            label = stringResource(Res.string.ami_cancel),
            onClick = onFastCancel,
            modifier = Modifier.fillMaxWidth().testTag("settings_ami_fast_cancel"),
        )
    } else {
        AsaSecondaryButton(
            label = stringResource(
                if (fast.phase == AmiDownloadPhase.PAUSED) Res.string.ami_resume else Res.string.ami_fast_download,
            ),
            onClick = onFastDownload,
            modifier = Modifier.fillMaxWidth().testTag("settings_ami_fast_download"),
        )
    }
}

@Composable
private fun amiProblemText(problem: AmiPackProblem, megabytes: Int): String = when (problem) {
    AmiPackProblem.HTML_INTERSTITIAL -> stringResource(Res.string.ami_error_html)
    AmiPackProblem.NETWORK -> stringResource(Res.string.ami_error_network)
    AmiPackProblem.HASH -> stringResource(Res.string.ami_error_hash)
    AmiPackProblem.SPACE -> stringResource(Res.string.ami_error_space, megabytes)
    AmiPackProblem.WIFI -> stringResource(Res.string.ami_error_wifi)
    AmiPackProblem.CORRUPT -> stringResource(Res.string.ami_error_corrupt)
    AmiPackProblem.STORAGE -> stringResource(Res.string.ami_error_storage)
}

internal fun formatPackBytes(bytes: Long): String {
    if (bytes < 0L) return "0 MB"
    val mbTimesTen = (bytes * 10L) / (1024L * 1024L)
    val whole = mbTimesTen / 10L
    val frac = mbTimesTen % 10L
    return if (frac == 0L) "$whole MB" else "$whole,$frac MB"
}
