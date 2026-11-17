package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp4_close
import io.github.tavantuan24.asalife.resources.wp4_interpreting
import io.github.tavantuan24.asalife.resources.wp4_manual
import io.github.tavantuan24.asalife.resources.wp4_phrase
import io.github.tavantuan24.asalife.resources.wp4_phrase_consent_allow
import io.github.tavantuan24.asalife.resources.wp4_phrase_consent_body
import io.github.tavantuan24.asalife.resources.wp4_phrase_consent_title
import io.github.tavantuan24.asalife.resources.wp4_phrase_example
import io.github.tavantuan24.asalife.resources.wp4_phrase_hint
import io.github.tavantuan24.asalife.resources.wp4_phrase_title
import io.github.tavantuan24.asalife.resources.wp4_phrase_unavailable
import io.github.tavantuan24.asalife.resources.wp4_preview_action
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ScheduleAddMethodSheet(
    interpretationAvailable: Boolean,
    onManual: () -> Unit,
    onPhrase: () -> Unit,
    onClose: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(AsaDesign.colors.scrim)
            .testTag("schedule_add_methods"),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(Wp4Layout.rowPadding),
            verticalArrangement = Arrangement.spacedBy(Wp4Layout.actionGap),
        ) {
            Text(stringResource(Res.string.wp4_manual), style = MaterialTheme.typography.headlineLarge)
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_manual),
                onClick = onManual,
                modifier = Modifier.fillMaxWidth().testTag("schedule_manual"),
            )
            if (interpretationAvailable) {
                AsaSecondaryButton(
                    label = stringResource(Res.string.wp4_phrase),
                    onClick = onPhrase,
                    modifier = Modifier.fillMaxWidth().testTag("schedule_phrase_method"),
                )
            } else {
                AsaStatusMessage(
                    text = stringResource(Res.string.wp4_phrase_unavailable),
                    tone = AsaMessageTone.Info,
                )
            }
            AsaTextButton(
                label = stringResource(Res.string.wp4_close),
                onClick = onClose,
                modifier = Modifier.heightIn(min = 48.dp).testTag("schedule_ai_cancel"),
            )
        }
    }
}

@Composable
internal fun SchedulePhraseSheet(
    phrase: String,
    asking: Boolean,
    error: String?,
    onPhrase: (String) -> Unit,
    onInterpret: () -> Unit,
    onManual: () -> Unit,
    onClose: () -> Unit,
) {
    val example = stringResource(Res.string.wp4_phrase_example)
    Box(
        Modifier
            .fillMaxSize()
            .background(AsaDesign.colors.scrim)
            .testTag("schedule_ai_sheet"),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, AsaShapes.sheet)
                .padding(Wp4Layout.rowPadding),
            verticalArrangement = Arrangement.spacedBy(Wp4Layout.actionGap),
        ) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AsaSpacingOrEight),
            ) {
                Text(stringResource(Res.string.wp4_phrase_title), style = MaterialTheme.typography.headlineLarge)
                OutlinedTextField(
                    value = phrase,
                    onValueChange = onPhrase,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Wp4Layout.phraseMinHeight)
                        .testTag("schedule_phrase"),
                    label = { Text(stringResource(Res.string.wp4_phrase_hint)) },
                    minLines = 4,
                    maxLines = 8,
                )
                AsaTextButton(
                    label = example,
                    onClick = { onPhrase(example) },
                    modifier = Modifier.testTag("schedule_phrase_example"),
                )
                if (asking) {
                    Text(stringResource(Res.string.wp4_interpreting), modifier = Modifier.testTag("schedule_ai_loading"))
                }
                if (error != null) {
                    AsaStatusMessage(
                        text = scheduleMessage(error),
                        tone = AsaMessageTone.Error,
                        announce = true,
                        modifier = Modifier.testTag("schedule_message"),
                    )
                }
            }
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_preview_action),
                onClick = onInterpret,
                enabled = !asking && phrase.isNotBlank(),
                loading = asking,
                modifier = Modifier.fillMaxWidth().testTag("schedule_interpret"),
            )
            AsaSecondaryButton(
                label = stringResource(Res.string.wp4_manual),
                onClick = onManual,
                modifier = Modifier.fillMaxWidth().testTag("schedule_manual"),
            )
            AsaTextButton(
                label = stringResource(Res.string.wp4_close),
                onClick = onClose,
                modifier = Modifier.heightIn(min = 48.dp).testTag("schedule_ai_cancel"),
            )
        }
    }
}

private val AsaSpacingOrEight = 8.dp

@Composable
internal fun SchedulePhraseConsent(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(AsaDesign.colors.scrim)
            .testTag("schedule_phrase_consent"),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(Wp4Layout.rowPadding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(Wp4Layout.actionGap),
        ) {
            Text(stringResource(Res.string.wp4_phrase_consent_title), style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(Res.string.wp4_phrase_consent_body), style = MaterialTheme.typography.bodyLarge)
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_phrase_consent_allow),
                onClick = onAccept,
                modifier = Modifier.fillMaxWidth().testTag("schedule_phrase_allow"),
            )
            AsaSecondaryButton(
                label = stringResource(Res.string.wp4_manual),
                onClick = onDecline,
                modifier = Modifier.fillMaxWidth().testTag("schedule_phrase_decline"),
            )
            AsaTextButton(
                label = stringResource(Res.string.wp4_close),
                onClick = onBack,
                modifier = Modifier.heightIn(min = 48.dp).testTag("schedule_ai_cancel"),
            )
        }
    }
}
