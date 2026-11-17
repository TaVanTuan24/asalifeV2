package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaTheme
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp3Layout
import io.github.tavantuan24.asalife.art.AsaExpression
import io.github.tavantuan24.asalife.art.AsaCharacter
import io.github.tavantuan24.asalife.art.AssetCatalog
import io.github.tavantuan24.asalife.art.AsaRoom
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.feature.onboarding.rememberReducedMotion
import io.github.tavantuan24.asalife.feature.quest.QuestRow
import io.github.tavantuan24.asalife.feature.quest.QuestsUiState
import io.github.tavantuan24.asalife.feature.quest.QuestMessages
import io.github.tavantuan24.asalife.feature.quest.suggestedQuest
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
import io.github.tavantuan24.asalife.resources.wp3_alarm_create
import io.github.tavantuan24.asalife.resources.wp3_alarm_empty
import io.github.tavantuan24.asalife.resources.wp3_alarm_error
import io.github.tavantuan24.asalife.resources.wp3_alarm_loading
import io.github.tavantuan24.asalife.resources.wp3_alarm_next
import io.github.tavantuan24.asalife.resources.wp3_alarm_unsupported
import io.github.tavantuan24.asalife.resources.wp3_all_done
import io.github.tavantuan24.asalife.resources.wp3_chat
import io.github.tavantuan24.asalife.resources.wp3_greeting
import io.github.tavantuan24.asalife.resources.wp3_greeting_named
import io.github.tavantuan24.asalife.resources.wp3_open_alarms
import io.github.tavantuan24.asalife.resources.wp3_open_corner
import io.github.tavantuan24.asalife.resources.wp3_open_schedule
import io.github.tavantuan24.asalife.resources.wp3_planner_alarms
import io.github.tavantuan24.asalife.resources.wp3_schedule_create
import io.github.tavantuan24.asalife.resources.wp3_schedule_empty
import io.github.tavantuan24.asalife.resources.wp3_schedule_error
import io.github.tavantuan24.asalife.resources.wp3_schedule_loading
import io.github.tavantuan24.asalife.resources.wp3_schedule_next
import io.github.tavantuan24.asalife.resources.wp3_schedule_now
import io.github.tavantuan24.asalife.resources.asahome_menu
import io.github.tavantuan24.asalife.resources.wp3_settings
import io.github.tavantuan24.asalife.resources.wp3_suggestion
import io.github.tavantuan24.asalife.resources.wp3_tab_schedule
import io.github.tavantuan24.asalife.resources.wp3_tasks_empty
import io.github.tavantuan24.asalife.resources.wp3_tasks_load_error
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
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
    /** Temporary AsaHome entry (header button next to Settings); null hides it. Entry placement is pending a user decision. */
    onOpenAsaHome: (() -> Unit)? = null,
    onTapAsa: () -> Unit = {},
    character: AsaPresentationState? = null,
    motionAllowed: Boolean = true,
    bottomChrome: Dp = 16.dp,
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
    onChatAcceptPrivacy: () -> Unit = {},
    onChatDismissPrivacy: () -> Unit = {},
    onChatSpeak: (String) -> Unit = {},
    onChatStopSpeech: () -> Unit = {},
    onChatRequestOnline: () -> Unit = {},
    onChatUseOffline: () -> Unit = {},
    profileIncomplete: Boolean = false,
    onCompleteProfile: () -> Unit = {},
    chatLaunchToken: Long = 0L,
    onChatLaunch: () -> Unit = {},
    questsState: QuestsUiState = QuestsUiState.Loading,
    onCompleteQuest: (String, String, LocalDate) -> Unit = { _, _, _ -> },
    onRetryQuests: () -> Unit = {},
    summaryState: HomeSummaryState? = null,
    onRetryAlarmSummary: () -> Unit = {},
    onRetryScheduleSummary: () -> Unit = {},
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
            onOpenAlarms = onOpenAlarms,
            onOpenSettings = onOpenSettings,
            onOpenSchedule = onOpenSchedule,
            onOpenAsaHome = onOpenAsaHome,
            onTapAsa = onTapAsa,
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
            onChatAcceptPrivacy = onChatAcceptPrivacy,
            onChatDismissPrivacy = onChatDismissPrivacy,
            onChatSpeak = onChatSpeak,
            onChatStopSpeech = onChatStopSpeech,
            onChatRequestOnline = onChatRequestOnline,
            onChatUseOffline = onChatUseOffline,
            chatLaunchToken = chatLaunchToken,
            onChatLaunch = onChatLaunch,
            questsState = questsState,
            onCompleteQuest = onCompleteQuest,
            onRetryQuests = onRetryQuests,
            summaryState = summaryState,
            onRetryAlarmSummary = onRetryAlarmSummary,
            onRetryScheduleSummary = onRetryScheduleSummary,
            onOpenCorner = onOpenCorner,
        )
    }
}

@Composable
private fun StatusColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(AsaSpacing.md).testTag("home_root"),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun HomeContent(
    state: HomeUiState.Content,
    onOpenAlarms: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenAsaHome: (() -> Unit)?,
    onTapAsa: () -> Unit,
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
    onChatAcceptPrivacy: () -> Unit,
    onChatDismissPrivacy: () -> Unit,
    onChatSpeak: (String) -> Unit,
    onChatStopSpeech: () -> Unit,
    onChatRequestOnline: () -> Unit,
    onChatUseOffline: () -> Unit,
    chatLaunchToken: Long,
    onChatLaunch: () -> Unit,
    questsState: QuestsUiState,
    onCompleteQuest: (String, String, LocalDate) -> Unit,
    onRetryQuests: () -> Unit,
    summaryState: HomeSummaryState?,
    onRetryAlarmSummary: () -> Unit,
    onRetryScheduleSummary: () -> Unit,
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
    val stageMotion = motionAllowed && !reducedMotion && regionVisible && !chatOpen
    val equipment = state.wornEquipment()
    val renderModeNow = rememberUpdatedState(characterRenderMode)
    val live2dAvailableNow = rememberUpdatedState(live2dAvailable)
    val equipmentNow = rememberUpdatedState(equipment)
    var failedThisVisit by remember(characterRenderMode, live2dAvailable) { mutableStateOf(false) }
    // Equipment that Live2D cannot show picks the sprite without touching the saved preference.
    val showLive2d = character != null && !live2dFailed && !failedThisVisit &&
        resolveHomeCharacter(characterRenderMode, live2dAvailable, equipment) == CharacterRenderMode.LIVE2D
    BoxWithConstraints(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("home_root"),
    ) {
        val compact = LocalDensity.current.fontScale >= Wp3Layout.compactFontScale || maxHeight < Wp3Layout.compactUsefulHeight
        val hero = if (compact) {
            Wp3Layout.compactHeroHeight
        } else {
            (maxHeight * Wp3Layout.heroFraction).coerceIn(Wp3Layout.heroMinHeight, Wp3Layout.heroMaxHeight)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(AsaSpacing.md).testTag("home_scroll"),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        ) {
            HomeHeader(state, onOpenSettings, onOpenAsaHome)
            if (compact) {
                TaskBlock(questsState, onCompleteQuest, onRetryQuests, onOpenCorner)
                UtilityBlock(summaryState, onOpenAlarms, onOpenSchedule, onRetryAlarmSummary, onRetryScheduleSummary)
                CharacterBlock(state, character, hero, stageMotion, showLive2d, onTapAsa, onLive2dFailed, live2dContent, { resolveHomeCharacter(renderModeNow.value, live2dAvailableNow.value, equipmentNow.value) }, { failedThisVisit = true }, { regionVisible = it })
                DialogueLine(character)
                ChatButton { chatOpen = true }
            } else {
                CharacterBlock(state, character, hero, stageMotion, showLive2d, onTapAsa, onLive2dFailed, live2dContent, { resolveHomeCharacter(renderModeNow.value, live2dAvailableNow.value, equipmentNow.value) }, { failedThisVisit = true }, { regionVisible = it })
                DialogueLine(character)
                ChatButton { chatOpen = true }
                TaskBlock(questsState, onCompleteQuest, onRetryQuests, onOpenCorner)
                UtilityBlock(summaryState, onOpenAlarms, onOpenSchedule, onRetryAlarmSummary, onRetryScheduleSummary)
            }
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
                onAcceptPrivacy = onChatAcceptPrivacy,
                onDismissPrivacy = onChatDismissPrivacy,
                onSpeak = onChatSpeak,
                onStopSpeech = onChatStopSpeech,
                onRequestOnline = onChatRequestOnline,
                onUseOffline = onChatUseOffline,
            )
        }
    }
}

@Composable
private fun HomeHeader(state: HomeUiState.Content, onOpenSettings: () -> Unit, onOpenAsaHome: (() -> Unit)? = null) {
    val greeting = if (state.profile.nameProvided && state.profile.displayName.isNotBlank()) {
        stringResource(Res.string.wp3_greeting_named, state.profile.displayName)
    } else {
        stringResource(Res.string.wp3_greeting)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
        Text(
            text = greeting,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f).testTag("home_greeting").semantics { heading() },
        )
        if (onOpenAsaHome != null) {
            AsaSecondaryButton(
                label = stringResource(Res.string.asahome_menu),
                onClick = onOpenAsaHome,
                modifier = Modifier.testTag("open_asahome"),
            )
        }
        AsaSecondaryButton(
            label = stringResource(Res.string.wp3_settings),
            onClick = onOpenSettings,
            modifier = Modifier.testTag("open_settings"),
        )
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
    onLive2dFailed: () -> Unit,
    live2dContent: @Composable (Boolean, () -> Unit, () -> Unit) -> Unit,
    effectiveMode: () -> CharacterRenderMode,
    markFailed: () -> Unit,
    onVisible: (Boolean) -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(hero)
            .testTag("home_character_region")
            .onGloballyPositioned { coords ->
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
                                .padding(bottom = Wp3Layout.heroBottomGap)
                                .testTag("asa_character")
                                .clickable(onClick = onTap, role = Role.Button)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = description
                                },
                        ) {
                            live2dContent(motionAllowed, onTap) {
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
private fun DialogueLine(character: AsaPresentationState?) {
    val line = character?.bubbleLine ?: return
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        DialogueBubble(line)
    }
}

@Composable
private fun ChatButton(onClick: () -> Unit) {
    AsaSecondaryButton(
        label = stringResource(Res.string.wp3_chat),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().testTag("home_chat"),
    )
}

@Composable
private fun TaskBlock(
    questsState: QuestsUiState,
    onCompleteQuest: (String, String, LocalDate) -> Unit,
    onRetryQuests: () -> Unit,
    onOpenCorner: () -> Unit,
) {
    when (questsState) {
        QuestsUiState.Loading -> AsaStatusMessage(stringResource(Res.string.loading_data), AsaMessageTone.Info)
        QuestsUiState.Empty -> Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
            Text(stringResource(Res.string.wp3_tasks_empty), style = MaterialTheme.typography.bodyLarge)
            AsaSecondaryButton(stringResource(Res.string.retry), onRetryQuests, Modifier.fillMaxWidth())
        }
        QuestsUiState.Error -> Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
            AsaStatusMessage(stringResource(Res.string.wp3_tasks_load_error), AsaMessageTone.Error, announce = true)
            AsaSecondaryButton(stringResource(Res.string.retry), onRetryQuests, Modifier.fillMaxWidth())
        }
        is QuestsUiState.Content -> {
            val suggestion = suggestedQuest(questsState.quests, questsState.busyQuestId, questsState.actionErrorQuestId)
            val allDone = questsState.quests.isNotEmpty() && questsState.quests.all { it.completedToday }
            val confirmed = questsState.message?.takeIf {
                questsState.actionErrorQuestId == null && it != QuestMessages.ACTION_ERROR
            }
            Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
                if (confirmed != null) {
                    AsaStatusMessage(
                        text = confirmed,
                        tone = if (confirmed == QuestMessages.DAY_CHANGED) AsaMessageTone.Info else AsaMessageTone.Success,
                        announce = true,
                        modifier = Modifier.testTag("home_task_result"),
                    )
                }
                when {
                    suggestion != null -> Column(Modifier.testTag("home_suggestion"), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs)) {
                        Text(stringResource(Res.string.wp3_suggestion), style = MaterialTheme.typography.titleMedium)
                        QuestRow(
                            quest = suggestion,
                            busy = questsState.busyQuestId == suggestion.definition.id,
                            enabled = suggestion.canComplete && questsState.busyQuestId == null,
                            errorMessage = if (questsState.actionErrorQuestId == suggestion.definition.id) questsState.message else null,
                            onComplete = { onCompleteQuest(suggestion.definition.id, suggestion.attempt.id, questsState.date) },
                        )
                    }
                    allDone -> Column(Modifier.testTag("home_all_done"), verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm)) {
                        Text(stringResource(Res.string.wp3_all_done), style = MaterialTheme.typography.bodyLarge)
                        AsaSecondaryButton(stringResource(Res.string.wp3_open_corner), onOpenCorner, Modifier.fillMaxWidth().testTag("open_corner"))
                    }
                }
            }
        }
    }
}

@Composable
private fun UtilityBlock(
    summary: HomeSummaryState?,
    onOpenAlarms: () -> Unit,
    onOpenSchedule: () -> Unit,
    onRetryAlarm: () -> Unit,
    onRetrySchedule: () -> Unit,
) {
    AlarmCard(summary, onOpenAlarms, onRetryAlarm)
    ScheduleCard(summary, onOpenSchedule, onRetrySchedule)
}

@Composable
private fun AlarmCard(summary: HomeSummaryState?, onOpen: () -> Unit, onRetry: () -> Unit) {
    val state = summary?.alarm ?: HomeUtilityState.Loading
    val openLabel = stringResource(Res.string.wp3_open_alarms)
    val createLabel = stringResource(Res.string.wp3_alarm_create)
    when (state) {
        HomeUtilityState.Loading -> HomeUtilityCard(
            title = stringResource(Res.string.wp3_planner_alarms),
            body = stringResource(Res.string.wp3_alarm_loading),
            loading = true,
            actionLabel = openLabel,
            onAction = onOpen,
            actionTag = "open_alarms",
            modifier = Modifier.testTag("home_alarm_summary"),
        )
        HomeUtilityState.Error -> HomeUtilityCard(
            title = stringResource(Res.string.wp3_planner_alarms),
            body = stringResource(Res.string.wp3_alarm_error),
            error = true,
            onRetry = onRetry,
            retryTag = "retry_alarms",
            actionLabel = openLabel,
            onAction = onOpen,
            actionTag = "open_alarms",
            modifier = Modifier.testTag("home_alarm_summary"),
        )
        HomeUtilityState.Unsupported -> HomeUtilityCard(
            title = stringResource(Res.string.wp3_planner_alarms),
            body = stringResource(Res.string.wp3_alarm_unsupported),
            modifier = Modifier.testTag("home_alarm_summary"),
        )
        is HomeUtilityState.Ready -> {
            val next = state.value
            if (next == null || summary == null) {
                HomeUtilityCard(
                    title = stringResource(Res.string.wp3_planner_alarms),
                    body = stringResource(Res.string.wp3_alarm_empty),
                    actionLabel = createLabel,
                    onAction = onOpen,
                    actionTag = "open_alarms",
                    modifier = Modifier.testTag("home_alarm_summary"),
                )
            } else {
                val local = next.triggerAt.toLocalDateTime(summary.snapshot.zone)
                HomeUtilityCard(
                    title = stringResource(Res.string.wp3_planner_alarms),
                    body = stringResource(
                        Res.string.wp3_alarm_next,
                        clockLabel(local.hour, local.minute),
                        relativeVietnameseDate(local.date, summary.snapshot.localDate),
                    ),
                    actionLabel = openLabel,
                    onAction = onOpen,
                    actionTag = "open_alarms",
                    modifier = Modifier.testTag("home_alarm_summary"),
                )
            }
        }
    }
}

@Composable
private fun ScheduleCard(summary: HomeSummaryState?, onOpen: () -> Unit, onRetry: () -> Unit) {
    val state = summary?.schedule ?: HomeUtilityState.Loading
    val openLabel = stringResource(Res.string.wp3_open_schedule)
    val createLabel = stringResource(Res.string.wp3_schedule_create)
    when (state) {
        HomeUtilityState.Loading -> HomeUtilityCard(
            title = stringResource(Res.string.wp3_tab_schedule),
            body = stringResource(Res.string.wp3_schedule_loading),
            loading = true,
            actionLabel = openLabel,
            onAction = onOpen,
            actionTag = "open_schedule",
            modifier = Modifier.testTag("home_schedule_summary"),
        )
        HomeUtilityState.Error -> HomeUtilityCard(
            title = stringResource(Res.string.wp3_tab_schedule),
            body = stringResource(Res.string.wp3_schedule_error),
            error = true,
            onRetry = onRetry,
            retryTag = "retry_schedule",
            actionLabel = openLabel,
            onAction = onOpen,
            actionTag = "open_schedule",
            modifier = Modifier.testTag("home_schedule_summary"),
        )
        HomeUtilityState.Unsupported -> HomeUtilityCard(
            title = stringResource(Res.string.wp3_tab_schedule),
            body = stringResource(Res.string.wp3_schedule_error),
            modifier = Modifier.testTag("home_schedule_summary"),
        )
        is HomeUtilityState.Ready -> {
            val next = state.value
            if (next == null) {
                HomeUtilityCard(
                    title = stringResource(Res.string.wp3_tab_schedule),
                    body = stringResource(Res.string.wp3_schedule_empty),
                    actionLabel = createLabel,
                    onAction = onOpen,
                    actionTag = "open_schedule",
                    modifier = Modifier.testTag("home_schedule_summary"),
                )
            } else {
                val body = if (next.happeningNow) {
                    stringResource(Res.string.wp3_schedule_now, formatMinute(next.startMinute), next.title)
                } else {
                    stringResource(Res.string.wp3_schedule_next, formatMinute(next.startMinute), next.title)
                }
                HomeUtilityCard(
                    title = stringResource(Res.string.wp3_tab_schedule),
                    body = body,
                    actionLabel = openLabel,
                    onAction = onOpen,
                    actionTag = "open_schedule",
                    modifier = Modifier.testTag("home_schedule_summary"),
                )
            }
        }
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
