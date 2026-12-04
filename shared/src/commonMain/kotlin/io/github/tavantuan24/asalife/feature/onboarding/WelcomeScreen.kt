package io.github.tavantuan24.asalife.feature.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import io.github.tavantuan24.asalife.app.components.rememberMotionOn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.domain.model.ProfileFieldError
import io.github.tavantuan24.asalife.app.components.CloseOnBack
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.profile_error_name
import io.github.tavantuan24.asalife.resources.startup_read_error
import io.github.tavantuan24.asalife.resources.startup_retry
import io.github.tavantuan24.asalife.resources.welcome_brand
import io.github.tavantuan24.asalife.resources.welcome_chat_name
import io.github.tavantuan24.asalife.resources.welcome_chat_status
import io.github.tavantuan24.asalife.resources.welcome_chat_values
import io.github.tavantuan24.asalife.resources.welcome_continue
import io.github.tavantuan24.asalife.resources.welcome_intro
import io.github.tavantuan24.asalife.resources.welcome_name_collapsed
import io.github.tavantuan24.asalife.resources.welcome_name_expanded
import io.github.tavantuan24.asalife.resources.welcome_name_first
import io.github.tavantuan24.asalife.resources.welcome_name_heading
import io.github.tavantuan24.asalife.resources.welcome_name_hint
import io.github.tavantuan24.asalife.resources.welcome_name_label
import io.github.tavantuan24.asalife.resources.welcome_name_placeholder
import io.github.tavantuan24.asalife.resources.welcome_save_error
import io.github.tavantuan24.asalife.resources.welcome_without_name
import io.github.tavantuan24.asalife.resources.welcome_without_name_error
import org.jetbrains.compose.resources.stringResource

internal object WelcomeLayout {
    val avatarSize: Dp = 44.dp
    val artSize: Dp = 260.dp
    val wideArtSize: Dp = 320.dp
    val bubbleMaxWidth: Dp = 300.dp
    val maxContentWidth: Dp = 480.dp
    val fieldMinHeight: Dp = 56.dp
}

private val AsaBubbleFirst = RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
private val AsaBubbleMiddle = RoundedCornerShape(6.dp, 22.dp, 22.dp, 6.dp)
private val AsaBubbleLast = RoundedCornerShape(6.dp, 22.dp, 22.dp, 22.dp)
private val UserBubble = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)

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
    val imeOpen = WindowInsets.ime.getBottom(density) > 0
    // The standing Asa only fits beside the bubbles at normal text sizes with no keyboard.
    val showArt = !state.nameExpanded && density.fontScale < 1.6f && !imeOpen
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
    val idle = !state.loading && !state.saving && !state.completed
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .testTag("welcome_root"),
    ) {
        val viewportHeight = if (constraints.hasBoundedHeight) maxHeight else 0.dp
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier
                    .widthIn(max = WelcomeLayout.maxContentWidth)
                    .fillMaxWidth()
                    .heightIn(min = (viewportHeight - 32.dp).coerceAtLeast(0.dp)),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                WelcomeHeader(Modifier.fillMaxWidth().testTag("welcome_top"))
                // SpaceBetween over three children: header on top, chat centred, actions at the bottom.
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    WelcomeChat(expanded = state.nameExpanded, showArt = showArt)
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .semantics {
                            stateDescription = if (state.nameExpanded) expandedDescription else collapsedDescription
                        },
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.nameExpanded) {
                        Text(
                            text = stringResource(Res.string.welcome_name_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        )
                        WelcomeNameField(
                            value = state.name,
                            error = state.nameError,
                            enabled = idle,
                            onValueChange = onNameChange,
                            onDone = onContinue,
                            focusRequester = focusRequester,
                        )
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
                        if (!state.nameExpanded) {
                            AsaSecondaryButton(
                                label = stringResource(Res.string.welcome_name_first),
                                onClick = {
                                    onExpandName()
                                    requestFocus = true
                                },
                                enabled = idle,
                                modifier = Modifier.fillMaxWidth().testTag("welcome_expand_name"),
                            )
                        }
                        AsaPrimaryButton(
                            label = stringResource(Res.string.welcome_continue),
                            onClick = onContinue,
                            enabled = !state.loading && !state.loadFailed,
                            loading = state.saving,
                            modifier = Modifier.fillMaxWidth().testTag("welcome_continue"),
                        )
                        // Collapsed, the primary action already enters without a name.
                        if (state.nameExpanded || state.saveFailure != null) {
                            AsaTextButton(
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
    }
}

@Composable
private fun WelcomeHeader(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(WelcomeLayout.avatarSize)
                .clip(CircleShape)
                .background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            // Oversized and pushed down so the circle frames Asa's face.
            AsaCharacter(
                expression = AsaExpression.HAPPY,
                contentDescription = "",
                decorative = true,
                motionAllowed = false,
                modifier = Modifier.requiredSize(130.dp).offset(y = 30.dp),
            )
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                text = stringResource(Res.string.welcome_chat_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = scheme.onBackground,
            )
            Text(
                text = stringResource(Res.string.welcome_chat_status),
                style = MaterialTheme.typography.bodySmall,
                color = AsaDesign.colors.success.foreground,
            )
        }
        Text(
            text = stringResource(Res.string.welcome_brand),
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WelcomeChat(expanded: Boolean, showArt: Boolean) {
    val intro = stringResource(Res.string.welcome_intro)
    val values = stringResource(Res.string.welcome_chat_values)
    val ask = stringResource(Res.string.welcome_name_heading)
    val nameReply = stringResource(Res.string.welcome_name_first)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val artSize = if (maxWidth >= 360.dp) WelcomeLayout.wideArtSize else WelcomeLayout.artSize
        // The sprite's figure spans ~28–72% of its box; shifted left it needs this lane.
        val artLane = artSize * 0.48f
        if (showArt) {
            AsaCharacter(
                expression = AsaExpression.HAPPY,
                contentDescription = "",
                decorative = true,
                motionAllowed = false,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(artSize)
                    .offset(x = -(artSize * 0.26f), y = artSize * 0.08f),
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomEnd)
                .fillMaxWidth()
                .padding(start = if (showArt) artLane else 0.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = if (showArt) Alignment.End else Alignment.Start,
        ) {
            ChatBubble(intro, AsaBubbleFirst, strong = true, heading = !expanded, order = 0)
            if (expanded) {
                ChatBubble(ask, AsaBubbleLast, heading = true, order = 1)
            } else {
                ChatBubble(values, AsaBubbleMiddle, order = 1)
                ChatBubble(ask, AsaBubbleLast, order = 2)
            }
        }
    }
    if (expanded) {
        // The user's half of the conversation sits on the right, under Asa's question.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            ChatBubble(nameReply, UserBubble, fromUser = true, order = 2)
        }
    }
}

@Composable
private fun ChatBubble(
    text: String,
    shape: Shape,
    strong: Boolean = false,
    heading: Boolean = false,
    fromUser: Boolean = false,
    order: Int = 0,
) {
    val scheme = MaterialTheme.colorScheme
    val motionOn = rememberMotionOn()
    // Asa's lines arrive one after another, like messages, each rising a little as it fades in.
    val shown = remember { MutableTransitionState(!motionOn).apply { targetState = true } }
    val delay = order * BUBBLE_STAGGER_MS
    AnimatedVisibility(
        visibleState = shown,
        enter = fadeIn(AsaMotionSpec.spec(motionOn, AsaMotionSpec.GENTLE, delay)) +
            slideInVertically(AsaMotionSpec.spec(motionOn, AsaMotionSpec.GENTLE, delay)) { it / 3 },
    ) {
    val container: Color = if (fromUser) scheme.primary else scheme.surface
    val content: Color = if (fromUser) scheme.onPrimary else scheme.onSurface
    Text(
        text = text,
        style = if (strong) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
        fontWeight = if (strong || fromUser) FontWeight.ExtraBold else null,
        color = content,
        modifier = Modifier
            .widthIn(max = WelcomeLayout.bubbleMaxWidth)
            .background(container, shape)
            .then(if (fromUser) Modifier else Modifier.border(1.dp, AsaDesign.colors.divider, shape))
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .then(if (heading) Modifier.semantics { heading() } else Modifier),
    )
    }
}

private const val BUBBLE_STAGGER_MS = 450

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
        // A chat composer, matching the bubbles above it.
        shape = RoundedCornerShape(28.dp),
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
