package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.feature.focus.FocusAction
import io.github.tavantuan24.asalife.feature.focus.FocusCardState
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.focus_cancel
import io.github.tavantuan24.asalife.resources.focus_left_a11y
import io.github.tavantuan24.asalife.resources.focus_pause
import io.github.tavantuan24.asalife.resources.focus_paused
import io.github.tavantuan24.asalife.resources.focus_resume
import io.github.tavantuan24.asalife.resources.focus_start
import org.jetbrains.compose.resources.stringResource

/** Start, pause, resume and cancel controls inside the focus task row. */
@Composable
internal fun FocusControls(state: FocusCardState, onAction: (FocusAction) -> Unit) {
    val session = state.session
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
        if (session == null) {
            AsaPrimaryButton(
                label = stringResource(Res.string.focus_start),
                onClick = { onAction(FocusAction.START) },
                modifier = Modifier.fillMaxWidth().testTag("focus_start"),
            )
            return@Column
        }
        val seconds = (state.remainingMillis + 999L) / 1_000L
        val clock = "${(seconds / 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
        val spoken = stringResource(Res.string.focus_left_a11y, ((seconds + 59) / 60).toString())
        Text(
            text = clock,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("focus_remaining").semantics { contentDescription = spoken },
        )
        if (session.running) {
            AsaSecondaryButton(
                label = stringResource(Res.string.focus_pause),
                onClick = { onAction(FocusAction.PAUSE) },
                modifier = Modifier.fillMaxWidth().testTag("focus_pause"),
            )
        } else {
            Text(
                text = stringResource(Res.string.focus_paused),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AsaPrimaryButton(
                label = stringResource(Res.string.focus_resume),
                onClick = { onAction(FocusAction.RESUME) },
                modifier = Modifier.fillMaxWidth().testTag("focus_resume"),
            )
        }
        AsaTextButton(
            label = stringResource(Res.string.focus_cancel),
            onClick = { onAction(FocusAction.CANCEL) },
            modifier = Modifier.testTag("focus_cancel"),
        )
    }
}
