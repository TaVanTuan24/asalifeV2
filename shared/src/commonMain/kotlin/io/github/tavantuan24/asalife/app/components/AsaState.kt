package io.github.tavantuan24.asalife.app.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.retry
import org.jetbrains.compose.resources.stringResource

fun checkAsaEmptyAction(actionLabel: String?, onAction: (() -> Unit)?) {
    require((actionLabel == null) == (onAction == null)) {
        "AsaEmptyState requires both actionLabel and onAction, or neither"
    }
}

@Composable
fun AsaEmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    illustration: Painter? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    checkAsaEmptyAction(actionLabel, onAction)
    Column(
        modifier = modifier.padding(AsaSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (illustration != null) {
            Image(
                painter = illustration,
                contentDescription = null,
                modifier = Modifier.size(80.dp).clearAndSetSemantics { },
            )
            Spacer(Modifier.height(AsaSpacing.sm))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(AsaSpacing.sm))
        Text(text = body, style = MaterialTheme.typography.bodyLarge)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(AsaSpacing.lg))
            AsaPrimaryButton(label = actionLabel, onClick = onAction, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun AsaErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(Res.string.retry),
) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(AsaSpacing.md),
    ) {
        AsaStatusMessage(text = message, tone = AsaMessageTone.Error)
        Spacer(Modifier.height(AsaSpacing.md))
        AsaSecondaryButton(label = retryLabel, onClick = onRetry, modifier = Modifier.fillMaxWidth())
    }
}
