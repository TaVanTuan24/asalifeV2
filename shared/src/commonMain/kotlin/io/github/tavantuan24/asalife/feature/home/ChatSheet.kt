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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.window.Dialog
import io.github.tavantuan24.asalife.art.AsaSpritePreview
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.resources.Res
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
) {
    val dismiss = rememberUpdatedState(onDismiss)
    val scope = rememberCoroutineScope()
    var savedFraction by rememberSaveable { mutableFloatStateOf(ChatSheetCompactFraction) }
    val motion = remember {
        ChatSheetMotion(savedFraction.coerceIn(ChatSheetCompactFraction, ChatSheetExpandedFraction))
    }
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
                val shown = motion.shown().coerceIn(0.02f, ChatSheetExpandedFraction)
                val windowPx = motion.windowHeightPx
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
                            .nestedScroll(connection),
                    ) {
                        val expanded = motion.current() >= (ChatSheetCompactFraction + ChatSheetExpandedFraction) / 2f
                        SheetHeader(
                            expanded = expanded,
                            onDismiss = onDismiss,
                            onDrag = motion::consume,
                            onDragStopped = { velocity ->
                                motion.settle(scope, velocity) { dismiss.value.invoke() }
                            },
                        )
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("chat_transcript"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (state.lines.isEmpty()) {
                                item(key = "empty") {
                                    Text(
                                        text = stringResource(Res.string.chat_empty_transcript),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            items(state.lines, key = { it.id }) { line ->
                                MessageRow(
                                    line = line,
                                    speaking = state.speakingId == line.id,
                                    onSpeak = onSpeak,
                                    onStopSpeech = onStopSpeech,
                                )
                            }
                            if (state.sending) {
                                item(key = "typing") {
                                    Text(
                                        stringResource(Res.string.chat_typing),
                                        modifier = Modifier.testTag("chat_typing"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            state.notice?.let { notice ->
                                Text(
                                    text = chatNoticeMessage(notice),
                                    modifier = Modifier.testTag("chat_notice"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (state.canRetry) {
                                TextButton(onClick = onRetry, modifier = Modifier.testTag("chat_retry")) {
                                    Text(stringResource(Res.string.chat_retry))
                                }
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
        if (state.privacyPrompt) {
            AlertDialog(
                onDismissRequest = onDismissPrivacy,
                modifier = Modifier.testTag("chat_privacy_sheet"),
                title = { Text(stringResource(Res.string.chat_privacy_title)) },
                text = { Text(stringResource(Res.string.chat_privacy_body)) },
                confirmButton = {
                    TextButton(onClick = onAcceptPrivacy, modifier = Modifier.testTag("chat_privacy_accept")) {
                        Text(stringResource(Res.string.chat_privacy_accept))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissPrivacy, modifier = Modifier.testTag("chat_privacy_later")) {
                        Text(stringResource(Res.string.chat_privacy_later))
                    }
                },
            )
        }
    }
}

@Composable
private fun chatNoticeMessage(notice: ChatNotice): String = stringResource(
    when (notice) {
        ChatNotice.OFFLINE -> Res.string.chat_notice_offline
        ChatNotice.TTS_UNAVAILABLE -> Res.string.chat_notice_tts
        ChatNotice.DELETE_FAILED -> Res.string.chat_notice_delete
        ChatNotice.SEND_FAILED -> Res.string.chat_notice_send
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetHeader(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onDrag: (Float) -> Float,
    onDragStopped: (Float) -> Unit,
) {
    val close = stringResource(Res.string.chat_close)
    val handle = stringResource(Res.string.chat_drag_handle)
    val handleState = stringResource(if (expanded) Res.string.chat_drag_expanded else Res.string.chat_drag_compact)
    val drag = rememberDraggableState { delta -> onDrag(delta) }
    Column(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("chat_sheet_handle")
                .semantics {
                    contentDescription = handle
                    stateDescription = handleState
                }
                .draggable(
                    state = drag,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> onDragStopped(velocity) },
                ),
            contentAlignment = Alignment.Center,
        ) {
            BottomSheetDefaults.DragHandle(modifier = Modifier.clearAndSetSemantics { })
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 4.dp),
        ) {
            Text(
                text = stringResource(Res.string.tab_chat),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).testTag("chat_sheet_title"),
            )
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
            enabled = !sending,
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
