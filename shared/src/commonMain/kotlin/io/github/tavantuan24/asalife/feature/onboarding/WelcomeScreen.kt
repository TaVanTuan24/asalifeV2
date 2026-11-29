package io.github.tavantuan24.asalife.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.feature.home.CloseOnBack
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.profile_error_name
import io.github.tavantuan24.asalife.resources.startup_read_error
import io.github.tavantuan24.asalife.resources.startup_retry
import io.github.tavantuan24.asalife.resources.welcome_brand
import io.github.tavantuan24.asalife.resources.welcome_continue
import io.github.tavantuan24.asalife.resources.welcome_intro
import io.github.tavantuan24.asalife.resources.welcome_name_collapsed
import io.github.tavantuan24.asalife.resources.welcome_name_expanded
import io.github.tavantuan24.asalife.resources.welcome_name_first
import io.github.tavantuan24.asalife.resources.welcome_name_heading
import io.github.tavantuan24.asalife.resources.welcome_name_hint
import io.github.tavantuan24.asalife.resources.welcome_name_label
import io.github.tavantuan24.asalife.resources.welcome_name_later
import io.github.tavantuan24.asalife.resources.welcome_name_placeholder
import io.github.tavantuan24.asalife.resources.welcome_save_error
import io.github.tavantuan24.asalife.resources.welcome_value_space
import io.github.tavantuan24.asalife.resources.welcome_value_task
import io.github.tavantuan24.asalife.resources.welcome_value_time
import io.github.tavantuan24.asalife.resources.welcome_without_name
import io.github.tavantuan24.asalife.resources.welcome_without_name_error
import org.jetbrains.compose.resources.stringResource

internal object WelcomeLayout {
    val illustrationSize: Dp = 160.dp
    val compactIllustrationSize: Dp = 96.dp
    val maxContentWidth: Dp = 480.dp
    val fieldMinHeight: Dp = 56.dp
}

@Composable
fun WelcomeScreen(
    state: WelcomeUiState,
    onExpandName: () -> Unit,
    onCollapseName: () -> Unit,
    onNameChange: (String) -> Unit,
    onContinue: () -> Unit,
    onContinueWithoutName: () -> Unit,
    onRetryInitialization: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val imeOpen = WindowInsets.ime.getBottom(density) > 0
    val artSize = if (fontScale >= 1.6f || imeOpen) WelcomeLayout.compactIllustrationSize else WelcomeLayout.illustrationSize
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var requestFocus by remember { mutableStateOf(false) }
    val expandedDescription = stringResource(Res.string.welcome_name_expanded)
    val collapsedDescription = stringResource(Res.string.welcome_name_collapsed)
    LaunchedEffect(state.nameExpanded, requestFocus) {
        if (state.nameExpanded && requestFocus) {
            focusRequester.requestFocus()
            keyboard?.show()
            requestFocus = false
        }
    }
    CloseOnBack(enabled = state.nameExpanded) {
        onCollapseName()
    }
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .testTag("welcome_root"),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = WelcomeLayout.maxContentWidth).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(
                    Modifier.fillMaxWidth().testTag("welcome_top"),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Text(
                        text = stringResource(Res.string.welcome_brand),
                        style = MaterialTheme.typography.titleSmall,
                        color = scheme.onBackground,
                    )
                    Box(
                        Modifier
                            .size(artSize)
                            .background(scheme.secondaryContainer, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        AsaCharacter(
                            expression = AsaExpression.HAPPY,
                            contentDescription = "",
                            decorative = true,
                            motionAllowed = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Text(
                        text = stringResource(Res.string.welcome_intro),
                        style = MaterialTheme.typography.headlineMedium,
                        color = scheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(Res.string.welcome_value_time), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        Text(stringResource(Res.string.welcome_value_task), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                        Text(stringResource(Res.string.welcome_value_space), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .semantics {
                            stateDescription = if (state.nameExpanded) expandedDescription else collapsedDescription
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!state.nameExpanded) {
                        AsaTextButton(
                            label = stringResource(Res.string.welcome_name_first),
                            onClick = {
                                onExpandName()
                                requestFocus = true
                            },
                            enabled = !state.loading && !state.saving && !state.completed,
                            modifier = Modifier.fillMaxWidth().testTag("welcome_expand_name"),
                        )
                    } else {
                        Text(
                            text = stringResource(Res.string.welcome_name_heading),
                            style = MaterialTheme.typography.headlineSmall,
                            color = scheme.onBackground,
                            modifier = Modifier.semantics { heading() },
                        )
                        WelcomeNameField(
                            value = state.name,
                            error = state.nameError,
                            enabled = !state.loading && !state.saving && !state.completed,
                            onValueChange = onNameChange,
                            onDone = onContinue,
                            focusRequester = focusRequester,
                        )
                        Text(
                            text = stringResource(Res.string.welcome_name_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                        AsaTextButton(
                            label = stringResource(Res.string.welcome_name_later),
                            onClick = onCollapseName,
                            enabled = !state.saving && !state.completed,
                            modifier = Modifier.fillMaxWidth().testTag("welcome_collapse_name"),
                        )
                    }
                }
                if (state.nameError != null) {
                    Text(
                        text = stringResource(Res.string.profile_error_name),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.error,
                        modifier = Modifier.testTag("welcome_name_error"),
                    )
                }
                if (state.saveFailure != null) {
                    val message = if (state.saveFailure == WelcomeSaveFailure.Named) {
                        stringResource(Res.string.welcome_save_error)
                    } else {
                        stringResource(Res.string.welcome_without_name_error)
                    }
                    AsaStatusMessage(
                        text = message,
                        tone = AsaMessageTone.Error,
                        announce = true,
                        modifier = Modifier.testTag("welcome_save_error"),
                    )
                }
                if (state.loadFailed) {
                    AsaStatusMessage(
                        text = stringResource(Res.string.startup_read_error),
                        tone = AsaMessageTone.Error,
                        announce = true,
                    )
                    AsaSecondaryButton(
                        label = stringResource(Res.string.startup_retry),
                        onClick = onRetryInitialization,
                        modifier = Modifier.fillMaxWidth().testTag("welcome_retry"),
                    )
                }
                Column(
                    Modifier.fillMaxWidth().testTag("welcome_bottom"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AsaPrimaryButton(
                        label = stringResource(Res.string.welcome_continue),
                        onClick = onContinue,
                        enabled = !state.loading && !state.loadFailed,
                        loading = state.saving,
                        modifier = Modifier.fillMaxWidth().testTag("welcome_continue"),
                    )
                    if (state.nameExpanded) AsaTextButton(
                        label = stringResource(Res.string.welcome_without_name),
                        onClick = onContinueWithoutName,
                        enabled = !state.loading && !state.saving && !state.loadFailed,
                        modifier = Modifier.fillMaxWidth().testTag("welcome_without_name"),
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeNameField(
    value: String,
    error: ProfileFieldError?,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = WelcomeLayout.fieldMinHeight)
            .focusRequester(focusRequester)
            .testTag("welcome_name"),
        label = { Text(stringResource(Res.string.welcome_name_label)) },
        placeholder = { Text(stringResource(Res.string.welcome_name_placeholder)) },
        supportingText = if (error != null) {
            { Text(stringResource(Res.string.profile_error_name)) }
        } else {
            null
        },
        isError = error != null,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = AsaShapes.field,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = scheme.onSurface,
            unfocusedTextColor = scheme.onSurface,
            disabledTextColor = scheme.onSurface,
            errorTextColor = scheme.onSurface,
            focusedContainerColor = scheme.surface,
            unfocusedContainerColor = scheme.surface,
            disabledContainerColor = scheme.surface,
            errorContainerColor = scheme.surface,
            cursorColor = scheme.primary,
            errorCursorColor = scheme.error,
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = scheme.outline,
            errorBorderColor = scheme.error,
            focusedLabelColor = scheme.primary,
            unfocusedLabelColor = scheme.onSurfaceVariant,
            errorLabelColor = scheme.error,
            focusedPlaceholderColor = scheme.onSurfaceVariant,
            unfocusedPlaceholderColor = scheme.onSurfaceVariant,
            focusedSupportingTextColor = scheme.onSurfaceVariant,
            unfocusedSupportingTextColor = scheme.onSurfaceVariant,
            errorSupportingTextColor = scheme.error,
        ),
    )
}
