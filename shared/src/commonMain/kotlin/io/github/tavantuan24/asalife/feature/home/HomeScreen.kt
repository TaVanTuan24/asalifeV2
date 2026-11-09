package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaRoom
import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.resolveHomeCharacter
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.asa_accessory_description
import io.github.tavantuan24.asalife.resources.asa_celebrating_description
import io.github.tavantuan24.asalife.resources.asa_equipped_description
import io.github.tavantuan24.asalife.resources.asa_happy_description
import io.github.tavantuan24.asalife.resources.asa_idle_description
import io.github.tavantuan24.asalife.resources.asa_outfit_accessory_description
import io.github.tavantuan24.asalife.resources.asa_sleepy_description
import io.github.tavantuan24.asalife.resources.asa_talking_description
import io.github.tavantuan24.asalife.resources.data_error
import io.github.tavantuan24.asalife.resources.empty_profile
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.profile_banner
import io.github.tavantuan24.asalife.resources.retry
import org.jetbrains.compose.resources.stringResource

@Composable
fun asaDescription(expression: AsaExpression): String = stringResource(
    when (expression) {
        AsaExpression.IDLE -> Res.string.asa_idle_description
        AsaExpression.HAPPY -> Res.string.asa_happy_description
        AsaExpression.SLEEPY -> Res.string.asa_sleepy_description
        AsaExpression.TALKING -> Res.string.asa_talking_description
        AsaExpression.CELEBRATING -> Res.string.asa_celebrating_description
    },
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    onRetry: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInventory: () -> Unit = {},
    onOpenSchedule: () -> Unit = {},
    onTapAsa: () -> Unit = {},
    character: AsaPresentationState? = null,
    motionAllowed: Boolean = true,
    bottomChrome: Dp = 16.dp,
    modifier: Modifier = Modifier,
    characterRenderMode: CharacterRenderMode = CharacterRenderMode.SPRITE,
    live2dAvailable: Boolean = false,
    live2dFailed: Boolean = false,
    onLive2dFailed: () -> Unit = {},
    live2dContent: @Composable (motionAllowed: Boolean, onTap: () -> Unit, onFailed: () -> Unit) -> Unit =
        { _, _, _ -> },
    chatState: ChatPanelState = ChatPanelState(),
    onChatDraftChange: (String) -> Unit = {},
    onChatSend: () -> Unit = {},
    onChatRetry: () -> Unit = {},
    onChatAcceptPrivacy: () -> Unit = {},
    onChatDismissPrivacy: () -> Unit = {},
    onChatSpeak: (String) -> Unit = {},
    onChatStopSpeech: () -> Unit = {},
    profileIncomplete: Boolean = false,
    onCompleteProfile: () -> Unit = {},
    chatLaunchToken: Long = 0L,
    onChatLaunch: () -> Unit = {},
) {
    when (state) {
        HomeUiState.Loading -> StatusColumn(modifier) {
            CircularProgressIndicator(modifier = Modifier.padding(top = 48.dp))
            Text(stringResource(Res.string.loading_data), style = MaterialTheme.typography.bodyLarge)
        }
        HomeUiState.Empty -> StatusColumn(modifier) {
            Text(stringResource(Res.string.empty_profile), style = MaterialTheme.typography.bodyLarge)
            RetryButton(onRetry)
        }
        HomeUiState.Error -> StatusColumn(modifier) {
            Text(stringResource(Res.string.data_error), style = MaterialTheme.typography.bodyLarge)
            RetryButton(onRetry)
        }
        is HomeUiState.Content -> HomeContent(
            state = state,
            onOpenAlarms = onOpenAlarms,
            onOpenSettings = onOpenSettings,
            onOpenInventory = onOpenInventory,
            onOpenSchedule = onOpenSchedule,
            onTapAsa = onTapAsa,
            character = character,
            motionAllowed = motionAllowed,
            bottomChrome = bottomChrome,
            modifier = modifier,
            characterRenderMode = characterRenderMode,
            live2dAvailable = live2dAvailable,
            live2dFailed = live2dFailed,
            onLive2dFailed = onLive2dFailed,
            live2dContent = live2dContent,
            chatState = chatState,
            onChatDraftChange = onChatDraftChange,
            onChatSend = onChatSend,
            onChatRetry = onChatRetry,
            onChatAcceptPrivacy = onChatAcceptPrivacy,
            onChatDismissPrivacy = onChatDismissPrivacy,
            onChatSpeak = onChatSpeak,
            onChatStopSpeech = onChatStopSpeech,
            profileIncomplete = profileIncomplete,
            onCompleteProfile = onCompleteProfile,
            chatLaunchToken = chatLaunchToken,
            onChatLaunch = onChatLaunch,
        )
    }
}

@Composable
private fun StatusColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState.Content,
    onOpenAlarms: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenSchedule: () -> Unit,
    onTapAsa: () -> Unit,
    character: AsaPresentationState?,
    motionAllowed: Boolean,
    bottomChrome: Dp,
    modifier: Modifier,
    characterRenderMode: CharacterRenderMode,
    live2dAvailable: Boolean,
    live2dFailed: Boolean,
    onLive2dFailed: () -> Unit,
    live2dContent: @Composable (motionAllowed: Boolean, onTap: () -> Unit, onFailed: () -> Unit) -> Unit,
    chatState: ChatPanelState,
    onChatDraftChange: (String) -> Unit,
    onChatSend: () -> Unit,
    onChatRetry: () -> Unit,
    onChatAcceptPrivacy: () -> Unit,
    onChatDismissPrivacy: () -> Unit,
    onChatSpeak: (String) -> Unit,
    onChatStopSpeech: () -> Unit,
    profileIncomplete: Boolean,
    onCompleteProfile: () -> Unit,
    chatLaunchToken: Long,
    onChatLaunch: () -> Unit,
) {
    var chatOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(chatLaunchToken) {
        if (chatLaunchToken == 0L) return@LaunchedEffect
        chatOpen = true
        onChatLaunch()
    }
    val renderModeNow = rememberUpdatedState(characterRenderMode)
    val live2dAvailableNow = rememberUpdatedState(live2dAvailable)
    var failedThisVisit by remember(characterRenderMode, live2dAvailable) { mutableStateOf(false) }
    val expression = character?.animation?.expression ?: AsaExpression.IDLE
    val showLive2d = character != null &&
        !live2dFailed &&
        !failedThisVisit &&
        resolveHomeCharacter(characterRenderMode, live2dAvailable) == CharacterRenderMode.LIVE2D
    Box(modifier.fillMaxSize().testTag("home_root")) {
        CharacterSlot(
            useLive2d = showLive2d,
            live2d = {
                val presentation = character
                if (presentation != null) {
                    Live2dHome(
                        state = state,
                        presentation = presentation,
                        motionAllowed = motionAllowed,
                        bottomChrome = bottomChrome,
                        onTap = onTapAsa,
                        onFailed = onFailed@{
                            val stillLive2d = resolveHomeCharacter(
                                renderModeNow.value,
                                live2dAvailableNow.value,
                            ) == CharacterRenderMode.LIVE2D
                            if (!stillLive2d) return@onFailed
                            failedThisVisit = true
                            onLive2dFailed()
                        },
                        live2dContent = live2dContent,
                    )
                }
            },
            sprite = {
                if (character != null) {
                    AsaCharacterStage(
                        presentation = character,
                        outfitAssetKey = state.equippedOutfitAssetKey,
                        accessoryAssetKey = state.equippedAccessoryAssetKey,
                        decorationAssetKey = state.equippedDecorationAssetKey,
                        outfitName = state.equippedOutfitName,
                        accessoryName = state.equippedAccessoryName,
                        decorationName = state.equippedDecorationName,
                        eyewearAssetKey = state.equippedEyewearAssetKey,
                        eyewearName = state.equippedEyewearName,
                        decorations = state.equippedDecorations,
                        foodName = null,
                        onTap = onTapAsa,
                        motionAllowed = motionAllowed,
                        immersive = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    AsaRoom(
                        decorationAssetKey = state.equippedDecorationAssetKey,
                        decorations = state.equippedDecorations,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                            AsaCharacter(
                                expression = expression,
                                outfitAssetKey = state.equippedOutfitAssetKey ?: AssetCatalog.DEFAULT_OUTFIT,
                                accessoryAssetKey = state.equippedAccessoryAssetKey,
                                eyewearAssetKey = state.equippedEyewearAssetKey,
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .fillMaxHeight(0.46f)
                                    .testTag("asa_character"),
                                contentDescription = characterDescription(state, expression),
                            )
                        }
                    }
                }
            },
        )
        if (profileIncomplete) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 12.dp, top = 8.dp, end = 72.dp)
                    .clickable(onClick = onCompleteProfile)
                    .testTag("profile_incomplete_banner"),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(
                    text = stringResource(Res.string.profile_banner),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        HomeOverflowMenu(
            onOpenInventory = onOpenInventory,
            onOpenSchedule = onOpenSchedule,
            onOpenAlarms = onOpenAlarms,
            onOpenSettings = onOpenSettings,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 8.dp, end = 12.dp),
        )
        ChatFab(
            onClick = { chatOpen = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = bottomChrome),
        )
    }
    if (chatOpen) {
        ChatSheet(
            state = chatState,
            onDismiss = {
                chatOpen = false
                onChatStopSpeech()
            },
            onDraftChange = onChatDraftChange,
            onSend = onChatSend,
            onRetry = onChatRetry,
            onAcceptPrivacy = onChatAcceptPrivacy,
            onDismissPrivacy = onChatDismissPrivacy,
            onSpeak = onChatSpeak,
            onStopSpeech = onChatStopSpeech,
        )
    }
}

@Composable
private fun Live2dHome(
    state: HomeUiState.Content,
    presentation: AsaPresentationState,
    motionAllowed: Boolean,
    bottomChrome: Dp,
    onTap: () -> Unit,
    onFailed: () -> Unit,
    live2dContent: @Composable (motionAllowed: Boolean, onTap: () -> Unit, onFailed: () -> Unit) -> Unit,
) {
    val description = characterDescription(state, presentation.animation.expression)
    Box(Modifier.fillMaxSize()) {
        AsaRoom(
            decorationAssetKey = state.equippedDecorationAssetKey,
            decorations = state.equippedDecorations,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomChrome)
                    .testTag("asa_character")
                    .clickable(onClick = onTap, role = Role.Button)
                    .semantics {
                        role = Role.Button
                        contentDescription = description
                    },
            ) {
                live2dContent(motionAllowed, onTap, onFailed)
            }
        }
        presentation.bubbleLine?.let { line ->
            Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp, start = 24.dp, end = 72.dp)) {
                DialogueBubble(line)
            }
        }
    }
}

@Composable
private fun characterDescription(state: HomeUiState.Content, expression: AsaExpression): String {
    val outfit = state.equippedOutfitName
    val accessory = state.equippedAccessoryName
    return when {
        outfit != null && accessory != null ->
            stringResource(Res.string.asa_outfit_accessory_description, outfit, accessory)
        outfit != null -> stringResource(Res.string.asa_equipped_description, outfit)
        accessory != null -> stringResource(Res.string.asa_accessory_description, accessory)
        else -> asaDescription(expression)
    }
}

@Composable
private fun RetryButton(onRetry: () -> Unit) {
    Button(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(Res.string.retry))
    }
}
