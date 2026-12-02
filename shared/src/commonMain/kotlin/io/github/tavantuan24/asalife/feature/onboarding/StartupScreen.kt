package io.github.tavantuan24.asalife.feature.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.startup_loading
import io.github.tavantuan24.asalife.resources.startup_read_error
import io.github.tavantuan24.asalife.resources.startup_retry
import org.jetbrains.compose.resources.stringResource

@Composable
fun StartupScreen(
    destination: StartDestination,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("startup_root"),
        contentAlignment = Alignment.Center,
    ) {
        if (destination == StartDestination.Error) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(AsaSpacing.md)
                    .testTag("startup_error"),
            ) {
                AsaStatusMessage(
                    text = stringResource(Res.string.startup_read_error),
                    tone = AsaMessageTone.Error,
                    announce = true,
                )
                Spacer(Modifier.height(AsaSpacing.md))
                AsaSecondaryButton(
                    label = stringResource(Res.string.startup_retry),
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth().testTag("startup_retry"),
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.testTag("startup_loading"),
            ) {
                io.github.tavantuan24.asalife.app.components.AsaThinkingDots(MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(AsaSpacing.md))
                androidx.compose.material3.Text(
                    text = stringResource(Res.string.startup_loading),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}
