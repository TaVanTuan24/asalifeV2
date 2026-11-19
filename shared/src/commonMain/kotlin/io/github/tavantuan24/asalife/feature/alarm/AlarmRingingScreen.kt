package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarm_challenge_tap
import io.github.tavantuan24.asalife.resources.alarms_dismiss
import io.github.tavantuan24.asalife.resources.alarms_snooze
import io.github.tavantuan24.asalife.resources.alarms_snooze_count
import io.github.tavantuan24.asalife.resources.wp4_alarm_ended
import io.github.tavantuan24.asalife.resources.wp4_close
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlarmRingingScreen(
    state: RingingUiState,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val scale = LocalDensity.current.fontScale
        val showArt = !state.empty && maxHeight >= Wp4Layout.compactHeight && scale < Wp4Layout.compactFontScale
        Column(Modifier.fillMaxSize().padding(horizontal = Wp4Layout.rowPadding)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Wp4Layout.titleGap),
            ) {
                if (state.empty) {
                    Text(
                        stringResource(Res.string.wp4_alarm_ended),
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.testTag("ringing_ended"),
                    )
                } else {
                    if (showArt) {
                        AsaCharacter(
                            expression = AsaExpression.HAPPY,
                            modifier = Modifier.size(Wp4Layout.ringingArtWidth, Wp4Layout.ringingArtHeight).testTag("ringing_asa"),
                            contentDescription = "",
                            motionAllowed = false,
                            decorative = true,
                        )
                    }
                    if (state.label.isNotBlank()) {
                        Text(state.label, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            if (!state.empty) {
                Text(
                    state.clock,
                    style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Wp4Layout.ringingClockInset)
                        .testTag("ringing_clock"),
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                )
                if (state.challengeTaps > 0) {
                    ChallengeStop(state.challengeTaps, onDismiss)
                } else {
                    AsaPrimaryButton(
                        label = stringResource(Res.string.alarms_dismiss),
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().heightIn(min = Wp4Layout.stopMinHeight).testTag("dismiss_alarm"),
                    )
                }
                if (state.snoozeAllowed) {
                    AsaSecondaryButton(
                        label = stringResource(Res.string.alarms_snooze),
                        onClick = onSnooze,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("snooze_alarm"),
                    )
                    Text(stringResource(Res.string.alarms_snooze_count, state.snoozeCount.toString()))
                }
            } else {
                AsaPrimaryButton(
                    label = stringResource(Res.string.wp4_close),
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ringing_close"),
                )
            }
        }
    }
}

/** One big button: each tap on Asa counts, the last one stops the alarm. */
@Composable
private fun ChallengeStop(taps: Int, onDismiss: () -> Unit) {
    var left by rememberSaveable(taps) { mutableIntStateOf(taps) }
    val label = stringResource(Res.string.alarm_challenge_tap, left.toString())
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = Wp4Layout.stopMinHeight)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .clickable(onClickLabel = label) {
                left -= 1
                if (left <= 0) onDismiss()
            }
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(12.dp)
            .testTag("challenge_stop"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsaCharacter(
            expression = AsaExpression.HAPPY,
            modifier = Modifier.size(56.dp),
            contentDescription = "",
            motionAllowed = false,
            decorative = true,
        )
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.testTag("challenge_left"),
        )
    }
}
