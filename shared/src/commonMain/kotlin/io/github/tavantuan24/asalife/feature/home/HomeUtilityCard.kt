package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.retry
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HomeUtilityCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    loading: Boolean = false,
    error: Boolean = false,
    onRetry: (() -> Unit)? = null,
    actionTag: String? = null,
    retryTag: String? = null,
) {
    require((actionLabel == null) == (onAction == null)) { "Utility action needs both a label and a click" }
    AsaCard(modifier) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (error) {
            AsaStatusMessage(text = body, tone = AsaMessageTone.Error, announce = true)
        } else if (loading) {
            Text(text = body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        } else {
            Text(text = body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        }
        if (error && onRetry != null) {
            AsaSecondaryButton(
                label = stringResource(Res.string.retry),
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth().then(if (retryTag == null) Modifier else Modifier.testTag(retryTag)),
            )
        }
        if (actionLabel != null && onAction != null) {
            AsaSecondaryButton(
                label = actionLabel,
                onClick = onAction,
                modifier = Modifier.fillMaxWidth().then(if (actionTag == null) Modifier else Modifier.testTag(actionTag)),
            )
        }
    }
}
