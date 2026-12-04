package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.TransformOrigin
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp3Layout
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.art.AsaRoom
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.app.components.rememberReducedMotion
import io.github.tavantuan24.asalife.domain.model.CompanionEquipment
import io.github.tavantuan24.asalife.platform.CharacterRenderMode
import io.github.tavantuan24.asalife.platform.resolveHomeCharacter
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.asa_celebrating_description
import io.github.tavantuan24.asalife.resources.asa_happy_description
import io.github.tavantuan24.asalife.resources.asa_idle_description
import io.github.tavantuan24.asalife.resources.asa_sleepy_description
import io.github.tavantuan24.asalife.resources.asa_talking_description
import io.github.tavantuan24.asalife.resources.asa_accessory_description
import io.github.tavantuan24.asalife.resources.asa_equipped_description
import io.github.tavantuan24.asalife.resources.asa_outfit_accessory_description
import io.github.tavantuan24.asalife.resources.data_error
import io.github.tavantuan24.asalife.resources.empty_profile
import io.github.tavantuan24.asalife.resources.loading_data
import io.github.tavantuan24.asalife.resources.retry
import io.github.tavantuan24.asalife.resources.wp3_settings
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.GearGlyph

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
    onOpenSettings: () -> Unit,
    onTapAsa: () -> Unit = {},
    onTapAsaLive2d: () -> Unit = onTapAsa,
    character: AsaPresentationState? = null,
    motionAllowed: Boolean = true,
    modifier: Modifier = Modifier,
    characterRenderMode: CharacterRenderMode = CharacterRenderMode.SPRITE,
    live2dAvailable: Boolean = false,
    live2dFailed: Boolean = false,
    onLive2dFailed: () -> Unit = {},
    live2dContent: @Composable (motionAllowed: Boolean, onTap: () -> Unit, onFailed: () -> Unit) -> Unit = { _, _, _ -> },
    chatState: ChatPanelState = ChatPanelState(),
    onChatDraftChange: (String) -> Unit = {},
    onChatSend: () -> Unit = {},
    onChatRetry: () -> Unit = {},
    onChatSpeak: (String) -> Unit = {},
    onChatStopSpeech: () -> Unit = {},
    chatActions: ChatActionCallbacks = ChatActionCallbacks(),
    chatLaunchToken: Long = 0L,
    onChatLaunch: () -> Unit = {},
    tasks: TodayTasks? = null,
    onOpenTasks: () -> Unit = {},
    onOpenCorner: () -> Unit = {},
) {
    when (state) {
        HomeUiState.Loading -> StatusColumn(modifier) {
            AsaStatusMessage(text = stringResource(Res.string.loading_data), tone = AsaMessageTone.Info)
        }
        HomeUiState.Empty -> StatusColumn(modifier) {
            Text(stringResource(Res.string.empty_profile), style = MaterialTheme.typography.bodyLarge)
            AsaSecondaryButton(stringResource(Res.string.retry), onRetry, Modifier.fillMaxWidth())
        }
        HomeUiState.Error -> StatusColumn(modifier) {
            Text(stringResource(Res.string.data_error), style = MaterialTheme.typography.bodyLarge)
            AsaSecondaryButton(stringResource(Res.string.retry), onRetry, Modifier.fillMaxWidth())
        }
        is HomeUiState.Content -> HomeContent(
            state = state,
            onOpenSettings = onOpenSettings,
            onTapAsa = onTapAsa,
            onTapAsaLive2d = onTapAsaLive2d,
            character = character,
            motionAllowed = motionAllowed,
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
            onChatSpeak = onChatSpeak,
            onChatStopSpeech = onChatStopSpeech,
            chatActions = chatActions,
            chatLaunchToken = chatLaunchToken,
            onChatLaunch = onChatLaunch,
            tasks = tasks,
            onOpenTasks = onOpenTasks,
            onOpenCorner = onOpenCorner,
        )
    }
}

@Composable
private fun StatusColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(AsaSpacing.md).testTag("home_root"),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun HomeContent(
    state: HomeUiState.Content,
    onOpenSettings: () -> Unit,
    onTapAsa: () -> Unit,
    onTapAsaLive2d: () -> Unit,
    character: AsaPresentationState?,
    motionAllowed: Boolean,
    modifier: Modifier,
    characterRenderMode: CharacterRenderMode,
    live2dAvailable: Boolean,
    live2dFailed: Boolean,
    onLive2dFailed: () -> Unit,
    live2dContent: @Composable (Boolean, () -> Unit, () -> Unit) -> Unit,
    chatState: ChatPanelState,
    onChatDraftChange: (String) -> Unit,
    onChatSend: () -> Unit,
    onChatRetry: () -> Unit,
    onChatSpeak: (String) -> Unit,
    onChatStopSpeech: () -> Unit,
    chatActions: ChatActionCallbacks,
    chatLaunchToken: Long,
    onChatLaunch: () -> Unit,
    tasks: TodayTasks?,
    onOpenTasks: () -> Unit,
    onOpenCorner: () -> Unit,
) {
    var chatOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(chatLaunchToken) {
        if (chatLaunchToken == 0L) return@LaunchedEffect
        chatOpen = true
        onChatLaunch()
    }
    val reducedMotion = rememberReducedMotion()
    var regionVisible by remember { mutableStateOf(true) }
    // Asa stays visible (and alive) behind the chat, fitted into the area above its dialog box.
    val stageMotion = motionAllowed && !reducedMotion && regionVisible
    var chatArea by remember { mutableStateOf<Rect?>(null) }
    var chatButton by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    val equipment = state.wornEquipment()
    val renderModeNow = rememberUpdatedState(characterRenderMode)
    val live2dAvailableNow = rememberUpdatedState(live2dAvailable)
    val equipmentNow = rememberUpdatedState(equipment)
    var failedThisVisit by remember(characterRenderMode, live2dAvailable) { mutableStateOf(false) }
    // Equipment that Live2D cannot show picks the sprite without touching the saved preference.
    val showLive2d = character != null && !live2dFailed && !failedThisVisit &&
        resolveHomeCharacter(characterRenderMode, live2dAvailable, equipment) == CharacterRenderMode.LIVE2D
    val settingsLabel = stringResource(Res.string.wp3_settings)
    BoxWithConstraints(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("home_root"),
    ) {
        val density = LocalDensity.current
        var hudHeight by remember { mutableStateOf(0.dp) }
        // A HUD taller than one chip row (large font) would cover Live2D Asa's face, so her box starts below it.
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val largeHud = hudHeight > 48.dp
        val live2dTop = if (largeHud) statusTop + AsaSpacing.md + hudHeight + AsaSpacing.xs else 0.dp
        CharacterBlock(state, character, maxHeight, stageMotion, showLive2d, onTapAsa, onTapAsaLive2d, onLive2dFailed, live2dContent, { resolveHomeCharacter(renderModeNow.value, live2dAvailableNow.value, equipmentNow.value) }, { failedThisVisit = true }, { regionVisible = it }, live2dTop, chatArea.takeIf { chatOpen })
        // The chat brings its own top bar; Home's chips and buttons would sit on top of Asa.
        if (!chatOpen) {
            HomeHud(
                coins = state.coinBalance,
                tasks = tasks,
                onOpenCorner = onOpenCorner,
                onOpenTasks = onOpenTasks,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    // End room keeps the chips clear of the settings button.
                    .padding(start = AsaSpacing.md, top = AsaSpacing.md, end = AsaSpacing.md * 2 + 48.dp)
                    .onSizeChanged { hudHeight = with(density) { it.height.toDp() } },
            )
            // At large font the HUD pushes Asa down and a tall bubble below it would cover her face,
            // so the bubble moves to the floor, above the chat button.
            val bubblePlace = if (largeHud) {
                Modifier.align(Alignment.BottomCenter)
                    .padding(start = AsaSpacing.md, end = AsaSpacing.md, bottom = AsaSpacing.md + 64.dp + AsaSpacing.sm)
            } else {
                Modifier.align(Alignment.TopCenter).statusBarsPadding()
                    .padding(top = 72.dp, start = AsaSpacing.md, end = AsaSpacing.md)
            }
            // The bubble pops out toward Asa, swaps lines with a crossfade and fades away.
            val bubbleMotion = io.github.tavantuan24.asalife.app.components.rememberMotionOn()
            AnimatedContent(
                targetState = character?.bubbleLine,
                modifier = bubblePlace,
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    if (!bubbleMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val origin = TransformOrigin(0.5f, if (largeHud) 0f else 1f)
                        (fadeIn(tween(AsaMotionSpec.STANDARD)) + scaleIn(tween(AsaMotionSpec.STANDARD, easing = AsaMotionSpec.Easing), 0.85f, origin)) togetherWith
                            fadeOut(tween(AsaMotionSpec.QUICK))
                    }
                },
                label = "asa_bubble",
            ) { line ->
                if (line != null) DialogueBubble(line, Modifier)
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(AsaSpacing.md)
                    .size(48.dp)
                    .clayLip(AsaClay.lipFor(AsaDesign.colors.surfaceRaised), CircleShape)
                    .clip(CircleShape)
                    .background(AsaDesign.colors.surfaceRaised)
                    .testTag("open_settings")
                    .semantics { contentDescription = settingsLabel }
                    .clickable(role = Role.Button, onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                GearGlyph(MaterialTheme.colorScheme.onSurface)
            }
            ChatFab(
                onClick = { chatOpen = true },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(AsaSpacing.md)
                    .onGloballyPositioned { chatButton = it.boundsInWindow().center },
            )
        }
    }
    if (chatOpen) {
        AsaTheme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
            ChatSheet(
                state = chatState,
                onDismiss = {
                    chatOpen = false
                    onChatStopSpeech()
                },
                onDraftChange = onChatDraftChange,
                onSend = onChatSend,
                onRetry = onChatRetry,
                onSpeak = onChatSpeak,
                onStopSpeech = onChatStopSpeech,
                actions = chatActions,
                figure = if (showLive2d) ChatAsaFigure.Live2D else ChatAsaFigure.Sprite,
                onAsaArea = { chatArea = it },
                revealFrom = chatButton,
            )
        }
    }
}

@Composable
private fun CharacterBlock(
    state: HomeUiState.Content,
    character: AsaPresentationState?,
    hero: Dp,
    motionAllowed: Boolean,
    showLive2d: Boolean,
    onTap: () -> Unit,
    onTapLive2d: () -> Unit,
    onLive2dFailed: () -> Unit,
    live2dContent: @Composable (Boolean, () -> Unit, () -> Unit) -> Unit,
    effectiveMode: () -> CharacterRenderMode,
    markFailed: () -> Unit,
    onVisible: (Boolean) -> Unit,
    live2dTop: Dp,
    chatArea: Rect?,
) {
    var regionBounds by remember { mutableStateOf(Rect.Zero) }
    // While chatting, Asa is fitted whole (feet included) into the free area above the chat box.
    val chatPadding = chatArea?.let { area ->
        with(LocalDensity.current) {
            PaddingValues(
                start = (area.left - regionBounds.left).coerceAtLeast(0f).toDp(),
                top = (area.top - regionBounds.top).coerceAtLeast(0f).toDp(),
                end = (regionBounds.right - area.right).coerceAtLeast(0f).toDp(),
                bottom = (regionBounds.bottom - area.bottom).coerceAtLeast(0f).toDp(),
            )
        }
    }
    // Live2D keeps its size and is scaled and shifted instead (see ChatAsaFigure.moveInto).
    var liveBounds by remember { mutableStateOf(Rect.Zero) }
    val move = chatArea?.let { ChatAsaFigure.Live2D.moveInto(liveBounds, it) } ?: ChatFigureMove.None
    val liveScale by animateFloatAsState(move.scale, tween(250))
    val liveDx by animateFloatAsState(move.dx, tween(250))
    val liveDy by animateFloatAsState(move.dy, tween(250))
    Box(
        Modifier
            .fillMaxSize()
            .testTag("home_character_region")
            .onGloballyPositioned { coords ->
                regionBounds = coords.boundsInWindow()
                val bounds = coords.boundsInRoot()
                var rootNode = coords
                var parent = rootNode.parentLayoutCoordinates
                while (parent != null) {
                    rootNode = parent
                    parent = rootNode.parentLayoutCoordinates
                }
                onVisible(bounds.bottom > 0f && bounds.top < rootNode.size.height && bounds.height > 0f)
            },
    ) {
        CharacterSlot(
            useLive2d = showLive2d,
            live2d = {
                val presentation = character
                if (presentation != null) {
                    val description = characterDescription(state, presentation.animation.expression)
                    AsaRoom(
                        decorationAssetKey = state.equippedDecorationAssetKey,
                        decorations = state.equippedDecorations,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(top = live2dTop, bottom = Wp3Layout.heroBottomGap)
                                .onGloballyPositioned { liveBounds = it.boundsInWindow() }
                                .graphicsLayer {
                                    scaleX = liveScale
                                    scaleY = liveScale
                                    translationX = liveDx
                                    translationY = liveDy
                                }
                                .testTag("asa_character")
                                .clickable(onClick = onTapLive2d, role = Role.Button)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = description
                                },
                        ) {
                            live2dContent(motionAllowed, onTapLive2d) {
                                // A late GL failure only counts while Live2D is still the effective mode.
                                if (effectiveMode() == CharacterRenderMode.LIVE2D) {
                                    markFailed()
                                    onLive2dFailed()
                                }
                            }
                        }
                    }
                }
            },
            sprite = {
                if (character != null && chatPadding != null) {
                    AsaRoom(
                        decorationAssetKey = state.equippedDecorationAssetKey,
                        decorations = state.equippedDecorations,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(Modifier.fillMaxSize().padding(chatPadding), contentAlignment = Alignment.Center) {
                            AsaCharacter(
                                expression = character.animation.expression,
                                outfitAssetKey = state.equippedOutfitAssetKey ?: AssetCatalog.DEFAULT_OUTFIT,
                                accessoryAssetKey = state.equippedAccessoryAssetKey,
                                eyewearAssetKey = state.equippedEyewearAssetKey,
                                modifier = Modifier.fillMaxSize().testTag("asa_character"),
                                contentDescription = characterDescription(state, character.animation.expression),
                            )
                        }
                    }
                } else if (character != null) {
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
                        onTap = onTap,
                        motionAllowed = motionAllowed,
                        immersive = false,
                        stageHeight = hero,
                        showDialogue = false,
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
                                expression = AsaExpression.IDLE,
                                outfitAssetKey = state.equippedOutfitAssetKey ?: AssetCatalog.DEFAULT_OUTFIT,
                                accessoryAssetKey = state.equippedAccessoryAssetKey,
                                eyewearAssetKey = state.equippedEyewearAssetKey,
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .fillMaxHeight(0.46f)
                                    .testTag("asa_character"),
                                contentDescription = characterDescription(state, AsaExpression.IDLE),
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun characterDescription(state: HomeUiState.Content, expression: AsaExpression): String {
    val outfit = state.equippedOutfitName
    val accessory = state.equippedAccessoryName
    return when {
        outfit != null && accessory != null -> stringResource(Res.string.asa_outfit_accessory_description, outfit, accessory)
        outfit != null -> stringResource(Res.string.asa_equipped_description, outfit)
        accessory != null -> stringResource(Res.string.asa_accessory_description, accessory)
        else -> asaDescription(expression)
    }
}

private fun HomeUiState.Content.wornEquipment(): CompanionEquipment = CompanionEquipment(
    outfitId = equippedOutfitId,
    outfitName = equippedOutfitName,
    outfitAssetKey = equippedOutfitAssetKey,
    accessoryId = equippedAccessoryId,
    accessoryName = equippedAccessoryName,
    accessoryAssetKey = equippedAccessoryAssetKey,
    eyewearId = equippedEyewearId,
    eyewearName = equippedEyewearName,
    eyewearAssetKey = equippedEyewearAssetKey,
)
