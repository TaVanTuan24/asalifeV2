package io.github.tavantuan24.asalife.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.window.Dialog
import io.github.tavantuan24.asalife.art.AsaSpritePreview
import io.github.tavantuan24.asalife.domain.chat.ChatAction
import io.github.tavantuan24.asalife.domain.chat.ChatScheduleAction
import io.github.tavantuan24.asalife.domain.chat.chatActionCard
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.feature.chat.ChatActionState
import io.github.tavantuan24.asalife.feature.chat.ChatMemoryNoteUi
import io.github.tavantuan24.asalife.feature.chat.ChatMode
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.feature.chat.ChatPreferencesStatus
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.chat_action_dismiss
import io.github.tavantuan24.asalife.resources.chat_memory_asa_self
import io.github.tavantuan24.asalife.resources.chat_memory_call_user
import io.github.tavantuan24.asalife.resources.chat_memory_changed
import io.github.tavantuan24.asalife.resources.chat_memory_forgot
import io.github.tavantuan24.asalife.resources.chat_memory_full
import io.github.tavantuan24.asalife.resources.chat_memory_saved
import io.github.tavantuan24.asalife.resources.chat_memory_undo
import io.github.tavantuan24.asalife.resources.chat_memory_undone
import io.github.tavantuan24.asalife.resources.chat_action_edit
import io.github.tavantuan24.asalife.resources.chat_action_failed
import io.github.tavantuan24.asalife.resources.chat_action_gone
import io.github.tavantuan24.asalife.resources.chat_action_gone_schedule
import io.github.tavantuan24.asalife.resources.chat_action_limit
import io.github.tavantuan24.asalife.resources.chat_action_needs_exact
import io.github.tavantuan24.asalife.resources.chat_action_save
import io.github.tavantuan24.asalife.resources.chat_action_saved
import io.github.tavantuan24.asalife.resources.chat_action_saving
import io.github.tavantuan24.asalife.resources.wp6_starters
import io.github.tavantuan24.asalife.resources.wp6_consent_accept
import io.github.tavantuan24.asalife.resources.wp6_consent_accept_send
import io.github.tavantuan24.asalife.resources.wp6_consent_storage
import io.github.tavantuan24.asalife.resources.wp6_consent_profile
import io.github.tavantuan24.asalife.resources.wp6_consent_scope
import io.github.tavantuan24.asalife.resources.wp6_consent_summary
import io.github.tavantuan24.asalife.resources.wp6_consent_title
import io.github.tavantuan24.asalife.resources.wp6_send_failed
import io.github.tavantuan24.asalife.resources.wp6_delete_remote_failed
import io.github.tavantuan24.asalife.resources.wp6_delete_local_failed
import io.github.tavantuan24.asalife.resources.wp6_tts_missing
import io.github.tavantuan24.asalife.resources.wp6_online_fallback
import io.github.tavantuan24.asalife.resources.wp6_waiting
import io.github.tavantuan24.asalife.resources.wp6_starter_today
import io.github.tavantuan24.asalife.resources.wp6_starter_cheer
import io.github.tavantuan24.asalife.resources.wp6_starter_hello
import io.github.tavantuan24.asalife.resources.wp6_greeting
import io.github.tavantuan24.asalife.resources.wp6_go_offline
import io.github.tavantuan24.asalife.resources.wp6_go_online
import io.github.tavantuan24.asalife.resources.wp6_mode_offline
import io.github.tavantuan24.asalife.resources.wp6_mode_online
import io.github.tavantuan24.asalife.resources.wp6_chat_title
import io.github.tavantuan24.asalife.resources.chat_asa
import io.github.tavantuan24.asalife.resources.chat_close
import io.github.tavantuan24.asalife.resources.chat_drag_compact
import io.github.tavantuan24.asalife.resources.chat_drag_expanded
import io.github.tavantuan24.asalife.resources.chat_drag_handle
import io.github.tavantuan24.asalife.resources.chat_empty_transcript
import io.github.tavantuan24.asalife.resources.chat_input_label
import io.github.tavantuan24.asalife.resources.chat_notice_delete
import io.github.tavantuan24.asalife.resources.chat_notice_offline
import io.github.tavantuan24.asalife.resources.chat_notice_send
import io.github.tavantuan24.asalife.resources.chat_notice_tts
import io.github.tavantuan24.asalife.resources.chat_privacy_accept
import io.github.tavantuan24.asalife.resources.chat_privacy_body
import io.github.tavantuan24.asalife.resources.chat_privacy_later
import io.github.tavantuan24.asalife.resources.chat_privacy_title
import io.github.tavantuan24.asalife.resources.chat_retry
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_load_failed
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_loading
import io.github.tavantuan24.asalife.resources.wp6_chat_prefs_unsaved
import io.github.tavantuan24.asalife.resources.chat_send
import io.github.tavantuan24.asalife.resources.chat_speak
import io.github.tavantuan24.asalife.resources.chat_stop
import io.github.tavantuan24.asalife.resources.chat_typing
import io.github.tavantuan24.asalife.resources.chat_you
import io.github.tavantuan24.asalife.resources.tab_chat
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

internal const val ChatSheetCompactFraction = 0.40f
internal const val ChatSheetExpandedFraction = 0.90f

private const val DISMISS_FRACTION = 0.26f
private const val FLING_PX_PER_SEC = 700f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatSheet(
    state: ChatPanelState,
    onDismiss: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    onAcceptPrivacy: () -> Unit,
    onDismissPrivacy: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    onRequestOnline: () -> Unit = {},
    onUseOffline: () -> Unit = {},
    actions: ChatActionCallbacks = ChatActionCallbacks(),
) {
    val dismiss = rememberUpdatedState(onDismiss)
    val scope = rememberCoroutineScope()
    // Large text or a short window would leave no room for the composer in the compact height.
    val density = LocalDensity.current
    val windowHeightDp = with(density) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toDp() }
    val startExpanded = density.fontScale >= 1.6f || (windowHeightDp > 0.dp && windowHeightDp < 700.dp)
    var savedFraction by rememberSaveable {
        mutableFloatStateOf(if (startExpanded) ChatSheetExpandedFraction else ChatSheetCompactFraction)
    }
    val motion = remember {
        ChatSheetMotion(savedFraction.coerceIn(ChatSheetCompactFraction, ChatSheetExpandedFraction))
    }
    var footerNeedPx by remember { mutableIntStateOf(0) }
    val footerPosted = remember { intArrayOf(-1) }
    var headerNeedPx by remember { mutableIntStateOf(0) }
    val headerPosted = remember { intArrayOf(-1) }
    // Set while the natural header and footer exceed the keyboard-safe column, cleared once that
    // column again holds them with margin. Compact layout reports a smaller need, so the basis
    // stays at the natural sum measured on entry.
    var cramped by remember { mutableStateOf(false) }
    var overflowBasis by remember { mutableIntStateOf(0) }
    val bodyScroll = rememberScrollState()
    // Hoisted so returning from the compact path keeps the reader's place in the transcript.
    val transcriptList = rememberLazyListState()
    SideEffect {
        val shown = motion.shown().coerceIn(ChatSheetCompactFraction, ChatSheetExpandedFraction)
        if (kotlin.math.abs(savedFraction - shown) > 0.01f) savedFraction = shown
    }
    val connection = remember(motion, scope) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y < 0f && motion.current() < ChatSheetExpandedFraction - 0.001f) {
                    return Offset(0f, motion.consume(available.y))
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Fling leftovers arrive as NestedScrollSource.SideEffect. Consuming them
                // pulls the sheet under the dismiss line; only a finger drag may collapse it.
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (available.y > 0f) return Offset(0f, motion.consume(available.y))
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                motion.settle(scope, available.y, allowDismiss = false) {}
                return available
            }
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = chatSheetDialogProperties(),
    ) {
        val insets = rememberChatSheetInsets()
        Box(Modifier.fillMaxSize().testTag("chat_sheet_root")) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    )
                    .clearAndSetSemantics { },
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(
                        start = insets.windowStart,
                        top = insets.windowTop,
                        end = insets.windowEnd,
                        bottom = insets.windowBottom,
                    )
                    .onSizeChanged { size ->
                        motion.windowHeightPx = size.height.toFloat().coerceAtLeast(1f)
                    }
                    .testTag("chat_sheet_window"),
            ) {
                val contentBottomPx = with(LocalDensity.current) { insets.contentBottom.toPx() }
                SideEffect { motion.contentBottomPx = contentBottomPx }
                val windowPx = motion.windowHeightPx
                val span = (windowPx - contentBottomPx).coerceAtLeast(1f)
                // Hysteresis: entry needs header + footer > span, exit needs basis + margin <= span,
                // so the layout cannot flip on consecutive frames.
                val restoreMarginPx = with(LocalDensity.current) { 24.dp.toPx() }
                val roomAgain = cramped && overflowBasis > 0 && windowPx > 0f && overflowBasis + restoreMarginPx <= span
                SideEffect {
                    if (roomAgain) {
                        cramped = false
                        overflowBasis = 0
                    }
                }
                val reserved = if (cramped && overflowBasis > 0) overflowBasis else footerNeedPx + headerNeedPx
                val needed = if (windowPx <= 0f || reserved <= 0) 0f else reserved / span
                val shown = motion.shown()
                    .coerceIn(0.02f, ChatSheetExpandedFraction)
                    .coerceAtLeast(needed.coerceAtMost(1f))
                // Fraction is of the area above the keyboard. The inset is added
                // back so the surface still draws under it.
                val fill = if (windowPx <= 0f) {
                    shown
                } else {
                    (chatSheetHeightPx(shown, windowPx, contentBottomPx) / windowPx).coerceIn(0.02f, 1f)
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(fill)
                        .testTag("chat_sheet"),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                ) {
                    // Bottom inset stays inside the surface so the sheet paints under
                    // the navigation bar. A second imePadding is the blank band above the keyboard.
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(bottom = insets.contentBottom)
                            .nestedScroll(connection)
                            .nestedScroll(connection),
                    ) {
                        val expanded = motion.current() >= (ChatSheetCompactFraction + ChatSheetExpandedFraction) / 2f
                        val header: @Composable (Boolean) -> Unit = { compactHeader ->
                            SheetHeader(
                                expanded = expanded,
                                mode = state.mode,
                                onlineAvailable = state.onlineAvailable,
                                preferencesStatus = state.preferencesStatus,
                                onRequestOnline = onRequestOnline,
                                onUseOffline = onUseOffline,
                                onDismiss = onDismiss,
                                onDrag = motion::consume,
                                onDragStopped = { velocity ->
                                    motion.settle(scope, velocity) { dismiss.value.invoke() }
                                },
                                compact = compactHeader,
                            )
                        }
                        // Header can shrink when the keyboard is up. Retry and Send stay in the footer.
                        // When the natural header and footer exceed the keyboard-safe height, pin Close
                        // and scroll the transcript and notice instead of sliding the header off the top.
                        if (cramped) header(true)
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .then(if (cramped) Modifier.verticalScroll(bodyScroll) else Modifier.clipToBounds()),
                        ) {
                            if (!cramped) {
                                Box(
                                    Modifier.reserveRoomForActions(
                                        headerNeedPx,
                                        headerPosted,
                                        scope,
                                        onNeeded = { headerNeedPx = it },
                                        onOverflow = {
                                            val header = headerPosted[0]
                                            val footer = footerPosted[0]
                                            val span = motion.windowHeightPx - motion.contentBottomPx
                                            // A short first frame can clip the header before the sheet grows.
                                            // Compact only once the keyboard-safe span itself cannot hold both.
                                            if (header > 0 && footer > 0 && span > 0f && header + footer > span) {
                                                overflowBasis = header + footer
                                                cramped = true
                                            }
                                        },
                                    ),
                                ) {
                                    header(false)
                                }
                                ChatTranscript(state, onSpeak, onStopSpeech, lazy = true, listState = transcriptList, actions = actions)
                            } else {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    state.notice?.let { notice -> ChatNoticeLine(notice) }
                                    ChatModeLine(state.mode)
                                    ChatTranscript(state, onSpeak, onStopSpeech, lazy = false, listState = transcriptList, actions = actions)
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .reserveRoomForActions(footerNeedPx, footerPosted, scope, onNeeded = { footerNeedPx = it })
                                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val preferenceAttention = state.preferencesStatus == ChatPreferencesStatus.UNSAVED ||
                                state.preferencesStatus == ChatPreferencesStatus.LOAD_FAILED
                            if (state.onlineAvailable && preferenceAttention) {
                                val failedLoad = state.preferencesStatus == ChatPreferencesStatus.LOAD_FAILED
                                Text(
                                    text = stringResource(
                                        if (failedLoad) Res.string.wp6_chat_prefs_load_failed else Res.string.wp6_chat_prefs_unsaved,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.fillMaxWidth().testTag("chat_prefs_error"),
                                )
                                TextButton(
                                    onClick = onRetry,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("chat_prefs_retry"),
                                ) {
                                    Text(stringResource(Res.string.chat_retry))
                                }
                            }
                            if (!cramped) {
                                state.notice?.let { notice -> ChatNoticeLine(notice) }
                            }
                            if (state.canRetry && !preferenceAttention) {
                                TextButton(
                                    onClick = onRetry,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("chat_retry"),
                                ) {
                                    Text(stringResource(Res.string.chat_retry))
                                }
                            }
                            if (state.lines.isEmpty()) {
                                // Starters sit by the composer so a compact sheet still shows them;
                                // they only fill the field, nothing is sent until Gửi.
                                ChatStarters(onPick = onDraftChange)
                            }
                            Composer(
                                draft = state.draft,
                                sending = state.sending,
                                onDraftChange = onDraftChange,
                                onSend = onSend,
                                onFocus = {
                                    motion.settle(scope, 0f, forced = ChatSheetExpandedFraction) { dismiss.value.invoke() }
                                },
                            )
                        }
                    }
                }
            }
        }
        // shortcut: unreachable since requestOnline no longer opens it (owner dropped the dialog); delete with its strings and goldens in a cleanup.
        if (state.privacyPrompt) {
            // Shown only after choosing online chat; offline sends never reach this dialog.
            AlertDialog(
                onDismissRequest = onDismissPrivacy,
                modifier = Modifier.testTag("chat_privacy_sheet"),
                title = { Text(stringResource(Res.string.wp6_consent_title)) },
                text = {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(stringResource(Res.string.wp6_consent_summary))
                        Text(stringResource(Res.string.wp6_consent_scope), modifier = Modifier.testTag("chat_consent_scope"))
                        Text(stringResource(Res.string.wp6_consent_profile))
                        Text(stringResource(Res.string.wp6_consent_storage))
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = onAcceptPrivacy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chat_privacy_accept"),
                    ) {
                        Text(
                            stringResource(
                                if (state.pendingSend && state.draft.isNotBlank()) {
                                    Res.string.wp6_consent_accept_send
                                } else {
                                    Res.string.wp6_consent_accept
                                },
                            ),
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismissPrivacy,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chat_privacy_later"),
                    ) {
                        Text(stringResource(Res.string.wp6_go_offline))
                    }
                },
            )
        }
    }
}

@Composable
private fun chatNoticeMessage(notice: ChatNotice): String = stringResource(
    when (notice) {
        ChatNotice.OFFLINE -> Res.string.wp6_online_fallback
        ChatNotice.TTS_UNAVAILABLE -> Res.string.wp6_tts_missing
        ChatNotice.DELETE_FAILED -> Res.string.wp6_delete_remote_failed
        ChatNotice.SEND_FAILED -> Res.string.wp6_send_failed
        ChatNotice.LOCAL_DELETE_FAILED -> Res.string.wp6_delete_local_failed
    },
)

@Composable
private fun ChatNoticeLine(notice: ChatNotice) {
    Text(
        text = chatNoticeMessage(notice),
        modifier = Modifier.testTag("chat_notice"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun ChatModeLine(mode: ChatMode) {
    Text(
        text = stringResource(if (mode == ChatMode.ONLINE) Res.string.wp6_mode_online else Res.string.wp6_mode_offline),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("chat_mode"),
    )
}

@Composable
private fun ColumnScope.ChatTranscript(
    state: ChatPanelState,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    lazy: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    actions: ChatActionCallbacks,
) {
    if (lazy) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("chat_transcript"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            chatTranscriptItems(state, onSpeak, onStopSpeech, actions)
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth().testTag("chat_transcript"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ChatTranscriptBody(state, onSpeak, onStopSpeech, actions)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.chatTranscriptItems(
    state: ChatPanelState,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    actions: ChatActionCallbacks,
) {
    if (state.lines.isEmpty()) {
        item(key = "empty") { ChatGreeting() }
    }
    items(state.lines, key = { it.id }) { line ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MessageRow(
                line = line,
                speaking = state.speakingId == line.id,
                onSpeak = onSpeak,
                onStopSpeech = onStopSpeech,
            )
            line.action?.let { ActionCard(line.id, it, state.actionStates[line.id], actions) }
            MemoryNotes(line.id, state.memoryNotes[line.id], actions)
        }
    }
    if (state.sending) {
        item(key = "typing") { ChatTyping() }
    }
}

@Composable
private fun ChatTranscriptBody(
    state: ChatPanelState,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    actions: ChatActionCallbacks,
) {
    if (state.lines.isEmpty()) ChatGreeting()
    state.lines.forEach { line ->
        MessageRow(
            line = line,
            speaking = state.speakingId == line.id,
            onSpeak = onSpeak,
            onStopSpeech = onStopSpeech,
        )
        line.action?.let { ActionCard(line.id, it, state.actionStates[line.id], actions) }
        MemoryNotes(line.id, state.memoryNotes[line.id], actions)
    }
    if (state.sending) ChatTyping()
}

/** Taps on the cards Asa offers with a reply, by message id. */
data class ChatActionCallbacks(
    val onConfirm: (String) -> Unit = {},
    val onDismiss: (String) -> Unit = {},
    val onEdit: (String) -> Unit = {},
    /** Bỏ under "Asa đã ghi nhớ": (message id, memory id). */
    val onUndoMemory: (String, String) -> Unit = { _, _ -> },
)

/** What a reply did to Asa's memory, under the reply; a saved one can be taken back with Bỏ. */
@Composable
private fun MemoryNotes(messageId: String, notes: List<ChatMemoryNoteUi>?, actions: ChatActionCallbacks) {
    notes?.forEach { ui ->
        val note = ui.note
        val text = when (note) {
            is ChatMemoryNote.Saved -> stringResource(
                Res.string.chat_memory_saved,
                when (note.kind) {
                    ChatMemoryKind.CALL_USER -> stringResource(Res.string.chat_memory_call_user, note.text)
                    ChatMemoryKind.ASA_SELF -> stringResource(Res.string.chat_memory_asa_self, note.text)
                    else -> note.text
                },
            )
            is ChatMemoryNote.Forgot -> stringResource(Res.string.chat_memory_forgot, note.text)
            ChatMemoryNote.Full -> stringResource(Res.string.chat_memory_full)
        }
        Row(
            modifier = Modifier.padding(start = 48.dp).widthIn(max = 300.dp).testTag("chat_memory_note"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (note is ChatMemoryNote.Saved) {
                if (ui.undone || ui.changed) {
                    Text(
                        stringResource(if (ui.undone) Res.string.chat_memory_undone else Res.string.chat_memory_changed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp).testTag("chat_memory_undone"),
                    )
                } else {
                    TextButton(
                        onClick = { actions.onUndoMemory(messageId, note.memoryId) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("chat_memory_undo"),
                    ) {
                        Text(stringResource(Res.string.chat_memory_undo))
                    }
                }
            }
        }
    }
}

/** What Asa offers to change, written by the app from what will be saved; nothing changes until Lưu. */
@Composable
private fun ActionCard(messageId: String, action: ChatAction, status: ChatActionState?, actions: ChatActionCallbacks) {
    if (status == ChatActionState.DISMISSED) return
    val card = chatActionCard(action)
    Surface(
        modifier = Modifier.padding(start = 48.dp).widthIn(max = 300.dp).testTag("chat_action_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                card.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.semantics { heading() },
            )
            Text(card.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            val note = when (status) {
                ChatActionState.SAVING -> Res.string.chat_action_saving
                ChatActionState.SAVED -> Res.string.chat_action_saved
                ChatActionState.NEEDS_EXACT_ALARM -> Res.string.chat_action_needs_exact
                ChatActionState.LIMIT -> Res.string.chat_action_limit
                ChatActionState.GONE -> if (action is ChatScheduleAction) Res.string.chat_action_gone_schedule else Res.string.chat_action_gone
                ChatActionState.FAILED -> Res.string.chat_action_failed
                ChatActionState.DISMISSED, null -> null
            }
            note?.let {
                val problem = status != ChatActionState.SAVING && status != ChatActionState.SAVED
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (problem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.testTag("chat_action_status"),
                )
            }
            if (status != ChatActionState.SAVING && status != ChatActionState.SAVED) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { actions.onConfirm(messageId) }, modifier = Modifier.testTag("chat_action_save")) {
                        Text(stringResource(Res.string.chat_action_save))
                    }
                    TextButton(onClick = { actions.onEdit(messageId) }, modifier = Modifier.testTag("chat_action_edit")) {
                        Text(stringResource(Res.string.chat_action_edit))
                    }
                    TextButton(onClick = { actions.onDismiss(messageId) }, modifier = Modifier.testTag("chat_action_dismiss")) {
                        Text(stringResource(Res.string.chat_action_dismiss))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatGreeting() {
    Text(
        text = stringResource(Res.string.wp6_greeting),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("chat_greeting"),
    )
}

@Composable
private fun ChatTyping() {
    Text(
        stringResource(Res.string.wp6_waiting),
        modifier = Modifier.testTag("chat_typing"),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetHeader(
    expanded: Boolean,
    mode: ChatMode,
    onlineAvailable: Boolean,
    preferencesStatus: ChatPreferencesStatus,
    onRequestOnline: () -> Unit,
    onUseOffline: () -> Unit,
    onDismiss: () -> Unit,
    onDrag: (Float) -> Float,
    onDragStopped: (Float) -> Unit,
    compact: Boolean = false,
) {
    val close = stringResource(Res.string.chat_close)
    val handle = stringResource(Res.string.chat_drag_handle)
    val handleState = stringResource(if (expanded) Res.string.chat_drag_expanded else Res.string.chat_drag_compact)
    val drag = rememberDraggableState { delta -> onDrag(delta) }
    val dragModifier = Modifier
        .testTag("chat_sheet_handle")
        .semantics {
            contentDescription = handle
            stateDescription = handleState
        }
        .draggable(
            state = drag,
            orientation = Orientation.Vertical,
            onDragStopped = { velocity -> onDragStopped(velocity) },
        )
    Column(Modifier.fillMaxWidth()) {
        if (!compact) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .then(dragModifier),
                contentAlignment = Alignment.Center,
            ) {
                BottomSheetDefaults.DragHandle(modifier = Modifier.clearAndSetSemantics { })
            }
        }
        Box(Modifier.fillMaxWidth()) {
            if (compact) {
                BottomSheetDefaults.DragHandle(
                    modifier = Modifier.align(Alignment.TopCenter).clearAndSetSemantics { },
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (compact) 48.dp else 0.dp)
                    .padding(start = 20.dp, end = 12.dp, bottom = 4.dp)
                    .then(if (compact) dragModifier else Modifier),
            ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.wp6_chat_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.testTag("chat_sheet_title").semantics { heading() },
                )
                if (!compact) ChatModeLine(mode)
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("chat_sheet_close")
                    .semantics { contentDescription = close }
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                CloseGlyph(MaterialTheme.colorScheme.onSurface)
            }
        }
        }
        // The online switch exists only in builds with a server.
        val preferencesReady = preferencesStatus != ChatPreferencesStatus.LOADING &&
            preferencesStatus != ChatPreferencesStatus.LOAD_FAILED
        if (onlineAvailable && preferencesStatus == ChatPreferencesStatus.LOADING) {
            Text(
                text = stringResource(Res.string.wp6_chat_prefs_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).testTag("chat_prefs_loading"),
            )
        }
        if (onlineAvailable && preferencesReady) {
            TextButton(
                onClick = if (mode == ChatMode.ONLINE) onUseOffline else onRequestOnline,
                modifier = Modifier.padding(start = 8.dp).heightIn(min = 48.dp).testTag("chat_mode_switch"),
            ) {
                Text(stringResource(if (mode == ChatMode.ONLINE) Res.string.wp6_go_offline else Res.string.wp6_go_online))
            }
        }
    }
}

@Composable
private fun ChatStarters(onPick: (String) -> Unit) {
    val starters = listOf(
        stringResource(Res.string.wp6_starter_hello),
        stringResource(Res.string.wp6_starter_cheer),
        stringResource(Res.string.wp6_starter_today),
    )
    val label = stringResource(Res.string.wp6_starters)
    Column(Modifier.fillMaxWidth().testTag("chat_starters").semantics { contentDescription = label }) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        ) {
            starters.forEachIndexed { index, text ->
                androidx.compose.material3.OutlinedButton(
                    onClick = { onPick(text) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("chat_starter_$index"),
                ) {
                    Text(text)
                }
            }
        }
    }
}

@Composable
private fun MessageRow(
    line: ChatMessage,
    speaking: Boolean,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
) {
    val mine = line.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!mine) AsaAvatar()
        val bubble = if (mine) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
        val onBubble = if (mine) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        Surface(
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .widthIn(max = 260.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (mine) 18.dp else 6.dp,
                bottomEnd = if (mine) 6.dp else 18.dp,
            ),
            color = bubble,
        ) {
            Text(
                text = line.content,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = onBubble,
            )
        }
        if (!mine) {
            SpeakButton(speaking = speaking, onClick = { if (speaking) onStopSpeech() else onSpeak(line.id) })
        }
        if (mine) YouAvatar()
    }
}

@Composable
private fun AsaAvatar() {
    val description = stringResource(Res.string.chat_asa)
    Box(
        modifier = Modifier
            .size(36.dp)
            .testTag("chat_avatar_asa")
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .semantics { contentDescription = description },
    ) {
        AsaSpritePreview(
            resourceName = "chibi_default_idle_6f_384",
            modifier = Modifier.fillMaxSize(),
            frameWidth = 384,
            frameHeight = 384,
            frameIndex = 0,
        )
    }
}

@Composable
private fun YouAvatar() {
    val description = stringResource(Res.string.chat_you)
    Box(
        modifier = Modifier
            .size(36.dp)
            .testTag("chat_avatar_you")
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PersonGlyph(MaterialTheme.colorScheme.onSurfaceVariant, Modifier.size(22.dp))
    }
}

@Composable
private fun SpeakButton(speaking: Boolean, onClick: () -> Unit) {
    val label = stringResource(if (speaking) Res.string.chat_stop else Res.string.chat_speak)
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .size(48.dp)
            .testTag(if (speaking) "chat_stop" else "chat_speak")
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (speaking) StopGlyph(tint) else SpeakerGlyph(tint)
    }
}

@Composable
private fun Composer(
    draft: String,
    sending: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onFocus: () -> Unit,
) {
    val canSend = !sending && draft.isNotBlank()
    val sendLabel = stringResource(Res.string.chat_send)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            placeholder = { Text(stringResource(Res.string.chat_input_label)) },
            modifier = Modifier
                .weight(1f)
                .testTag("chat_input")
                .onFocusChanged { if (it.isFocused) onFocus() },
            shape = RoundedCornerShape(28.dp),
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
        )
        Surface(
            modifier = Modifier
                .padding(start = 8.dp)
                .size(48.dp)
                .testTag("chat_send")
                .semantics { contentDescription = sendLabel }
                .clickable(enabled = canSend, role = Role.Button, onClick = onSend),
            shape = CircleShape,
            color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                SendGlyph(if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * Measures the footer at its real height, even when the compact sheet is shorter,
 * and asks the sheet to grow so Send stays a full target above the keyboard.
 */
private fun Modifier.reserveRoomForActions(
    neededPx: Int,
    posted: IntArray,
    scope: CoroutineScope,
    onNeeded: (Int) -> Unit,
    onOverflow: (() -> Unit)? = null,
): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    if (placeable.height != neededPx && posted[0] != placeable.height) {
        posted[0] = placeable.height
        val next = placeable.height
        scope.launch {
            withFrameNanos { }
            onNeeded(next)
        }
    }
    val bounded = constraints.maxHeight < Constraints.Infinity
    if (onOverflow != null && bounded && placeable.height > constraints.maxHeight) {
        posted[0] = placeable.height
        scope.launch {
            withFrameNanos { }
            onOverflow()
        }
    }
    val height = placeable.height.coerceAtMost(constraints.maxHeight)
    val width = placeable.width.coerceAtMost(constraints.maxWidth)
    layout(width, height) { placeable.place(0, height - placeable.height) }
}

private class ChatSheetMotion(initial: Float = ChatSheetCompactFraction) {
    var raw by mutableFloatStateOf(initial)
    var settling by mutableStateOf(false)
    var windowHeightPx by mutableFloatStateOf(0f)
    var contentBottomPx by mutableFloatStateOf(0f)
    val anim = Animatable(initial)
    private var settleJob: Job? = null

    fun shown(): Float = if (settling) anim.value else raw

    fun current(): Float = if (settling) anim.value else raw

    /** Area the fraction describes: the window above the keyboard or navigation inset. */
    private fun span(): Float {
        val window = windowHeightPx
        if (window <= 0f) return 1f
        val inset = contentBottomPx.coerceIn(0f, window)
        return (window - inset).coerceAtLeast(1f)
    }

    fun consume(deltaY: Float): Float {
        if (settling) {
            raw = anim.value
            settling = false
            settleJob?.cancel()
        }
        val before = raw
        val span = span()
        val next = (before - deltaY / span).coerceIn(0.08f, ChatSheetExpandedFraction)
        raw = next
        return (before - next) * span
    }

    fun settle(
        scope: CoroutineScope,
        velocityY: Float,
        forced: Float? = null,
        allowDismiss: Boolean = true,
        onDismiss: () -> Unit,
    ) {
        val current = current()
        val target = forced ?: targetFor(current, velocityY, allowDismiss)
        if (target > 0f && kotlin.math.abs(current - target) < 0.012f) {
            raw = target
            settling = false
            return
        }
        settleJob?.cancel()
        settling = true
        settleJob = scope.launch {
            try {
                anim.snapTo(current)
                val visible = if (target <= 0f) 0.02f else target
                anim.animateTo(visible, tween(220))
                if (target <= 0f) {
                    onDismiss()
                } else {
                    raw = target
                    settling = false
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            }
        }
    }
}

private fun targetFor(current: Float, velocityY: Float, allowDismiss: Boolean): Float {
    val flungUp = velocityY < -FLING_PX_PER_SEC
    val flungDown = velocityY > FLING_PX_PER_SEC
    if (flungUp) return ChatSheetExpandedFraction
    val dismiss = current < DISMISS_FRACTION || (flungDown && current < ChatSheetCompactFraction + 0.06f)
    if (allowDismiss && dismiss) return 0f
    if (flungDown || current < ChatSheetCompactFraction) return ChatSheetCompactFraction
    val midpoint = (ChatSheetCompactFraction + ChatSheetExpandedFraction) / 2f
    return if (current >= midpoint) ChatSheetExpandedFraction else ChatSheetCompactFraction
}
