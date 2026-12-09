package io.github.tavantuan24.asalife.feature.home

import io.github.tavantuan24.asalife.domain.chat.chatPlainText
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.positionInWindow
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import io.github.tavantuan24.asalife.app.components.rememberMotionOn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.art.AsaSpritePreview
import io.github.tavantuan24.asalife.feature.chat.ChatActionState
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
import io.github.tavantuan24.asalife.platform.ChatMessage
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.chat_report_hidden
import io.github.tavantuan24.asalife.resources.chat_asa
import io.github.tavantuan24.asalife.resources.chat_close
import io.github.tavantuan24.asalife.resources.chat_history
import io.github.tavantuan24.asalife.resources.chat_input_label
import io.github.tavantuan24.asalife.resources.chat_not_sent
import io.github.tavantuan24.asalife.resources.chat_line_collapse
import io.github.tavantuan24.asalife.resources.chat_line_expand
import io.github.tavantuan24.asalife.resources.chat_resend
import io.github.tavantuan24.asalife.resources.chat_send
import io.github.tavantuan24.asalife.resources.chat_send_failed_story
import io.github.tavantuan24.asalife.resources.chat_speak
import io.github.tavantuan24.asalife.resources.chat_starters_label
import io.github.tavantuan24.asalife.resources.chat_stop
import io.github.tavantuan24.asalife.resources.chat_you
import io.github.tavantuan24.asalife.resources.wp6_chat_title
import io.github.tavantuan24.asalife.resources.wp6_greeting
import io.github.tavantuan24.asalife.resources.wp6_starter_cheer
import io.github.tavantuan24.asalife.resources.wp6_starter_hello
import io.github.tavantuan24.asalife.resources.wp6_starter_today
import io.github.tavantuan24.asalife.resources.wp6_starters
import io.github.tavantuan24.asalife.resources.wp6_waiting
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.SpeakerGlyph
import io.github.tavantuan24.asalife.app.components.chatSheetDialogProperties
import io.github.tavantuan24.asalife.app.components.PersonGlyph
import io.github.tavantuan24.asalife.app.components.rememberChatSheetInsets
import io.github.tavantuan24.asalife.app.components.StopGlyph
import io.github.tavantuan24.asalife.app.components.CloseGlyph
import io.github.tavantuan24.asalife.app.components.SendGlyph

/** An earlier line longer than this shows "…" until tapped. */
private const val FOLDED_LINES = 2
/** Newest first: older lines fade out, and anything past the list is gone (Lịch sử keeps them). */
private val STREAM_ALPHAS = floatArrayOf(1f, 0.72f, 0.5f, 0.34f, 0.22f, 0.14f, 0.08f)
/**
 * Story-style chat over Home: Asa stays on screen, whole, above the dialog box. Her latest line
 * is in the box; earlier lines fade upwards and stop under her chin. [onAsaArea] gets the free
 * area above the box (window coordinates) so Home can fit Asa into it, and null on close.
 */
@Composable
fun ChatSheet(
    state: ChatPanelState,
    onDismiss: () -> Unit,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    actions: ChatActionCallbacks = ChatActionCallbacks(),
    figure: ChatAsaFigure = ChatAsaFigure.Live2D,
    onAsaArea: (Rect?) -> Unit = {},
    /** The chat button's centre (window coordinates): the chat grows out of it and folds back into it. */
    revealFrom: Offset? = null,
) {
    val reportArea = rememberUpdatedState(onAsaArea)
    var historyOpen by rememberSaveable { mutableStateOf(false) }
    val revealing = rememberMotionOn() && revealFrom != null
    val reveal = remember { Animatable(if (revealing) 0f else 1f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val dismiss = rememberUpdatedState(onDismiss)
    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                if (revealing) reveal.animateTo(0f, tween(AsaMotionSpec.STANDARD, easing = AsaMotionSpec.Easing))
                dismiss.value()
            }
        }
    }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(AsaMotionSpec.GENTLE + 100, easing = AsaMotionSpec.Easing)) }
    Dialog(onDismissRequest = close, properties = chatSheetDialogProperties()) {
        val insets = rememberChatSheetInsets()
        DisposableEffect(Unit) { onDispose { reportArea.value(null) } }
        Box(Modifier.fillMaxSize().testTag("chat_sheet_root"))
        var origin by remember { mutableStateOf(Offset.Zero) }
        val density = LocalDensity.current
        var stageBounds by remember { mutableStateOf<Rect?>(null) }
        var tallest by remember { mutableStateOf<Rect?>(null) }
        val faceRoom = with(density) { 24.dp.toPx() }
        val asaArea = stageBounds?.let { chatAsaArea(tallest ?: it, it, figure, faceRoom) }
        LaunchedEffect(asaArea) { asaArea?.let { reportArea.value(it) } }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { origin = it.positionInWindow() }
                .drawWithContent {
                    val from = revealFrom
                    val t = reveal.value
                    if (from == null || t >= 1f) {
                        drawContent()
                        return@drawWithContent
                    }
                    // A circle opening from the chat button, large enough at the end to reach every corner.
                    val center = from - origin
                    val reach = listOf(Offset.Zero, Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height))
                        .maxOf { (it - center).getDistance() }
                    val circle = Path().apply { addOval(Rect(center, reach * t)) }
                    clipPath(circle) { this@drawWithContent.drawContent() }
                }
                .padding(start = insets.windowStart, top = insets.windowTop, end = insets.windowEnd, bottom = insets.windowBottom)
                .testTag("chat_sheet"),
        ) {
        val room = maxHeight - insets.contentBottom
        Column(Modifier.fillMaxSize()) {
            ChatTopBar(onHistory = { historyOpen = true }, onDismiss = close)
            ChatStage(
                state = state,
                figure = figure,
                onPick = onDraftChange,
                // Her chin in stage coordinates, from the area she is actually drawn in.
                chinPx = asaArea?.let { area -> stageBounds?.let { area.top + figure.chinY(area.width, area.height) - it.top } },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned {
                        val bounds = it.boundsInWindow()
                        stageBounds = bounds
                        tallest = tallestStage(tallest, bounds)
                    },
            )
            StoryBox(state, onSpeak, onStopSpeech, onRetry, actions, room, Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            // A cream band down to the screen edge: Home's tab bar must not show through under the field,
            // and the band paints under the navigation bar and the keyboard.
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(bottom = insets.contentBottom),
            ) {
                Composer(
                    draft = state.draft,
                    sending = state.sending,
                    onDraftChange = onDraftChange,
                    onSend = onSend,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        }
        if (historyOpen) {
            ChatHistory(state, onSpeak, onStopSpeech, actions, onClose = { historyOpen = false })
        }
    }
}
@Composable
private fun ChatTopBar(onHistory: () -> Unit, onDismiss: () -> Unit) {
    val close = stringResource(Res.string.chat_close)
    val chip = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onHistory,
            shape = CircleShape,
            color = chip,
            modifier = Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).testTag("chat_history"),
        ) {
            Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(Res.string.chat_history),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Surface(
            onClick = onDismiss,
            shape = CircleShape,
            color = chip,
            modifier = Modifier.size(48.dp).testTag("chat_sheet_close").semantics { contentDescription = close },
        ) {
            Box(contentAlignment = Alignment.Center) { CloseGlyph(MaterialTheme.colorScheme.onSurface) }
        }
    }
}
/** Asa's area: suggestions before the first message, then the fading lines below her chin. */
@Composable
private fun ChatStage(
    state: ChatPanelState,
    figure: ChatAsaFigure,
    onPick: (String) -> Unit,
    chinPx: Float?,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier.testTag("chat_stage")) {
        val density = LocalDensity.current
        val belowChin = with(density) {
            (chinPx ?: figure.chinY(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())).coerceAtLeast(0f).toDp()
        } + 8.dp
        Box(Modifier.fillMaxSize().padding(top = belowChin).clipToBounds()) {
            if (state.lines.isEmpty()) {
                // Bottom-aligned and unbounded: a short stage (keyboard up) clips the top ones, never the face.
                ChatStarters(
                    onPick = onPick,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .wrapContentHeight(align = Alignment.Bottom, unbounded = true)
                        .padding(16.dp),
                )
            } else {
                val inBox = state.lines.last().role == "assistant"
                val stream = (if (inBox) state.lines.dropLast(1) else state.lines).takeLast(STREAM_ALPHAS.size)
                val failedId = state.lines.last().takeIf { !inBox && failedSend(state) }?.id
                FadingStream(stream, failedId, Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
            }
        }
    }
}
private fun failedSend(state: ChatPanelState): Boolean =
    !state.sending && state.canRetry && state.notice == ChatNotice.SEND_FAILED
@Composable
private fun FadingStream(lines: List<ChatMessage>, failedId: String?, modifier: Modifier) {
    val fadePx = with(LocalDensity.current) { 64.dp.toPx() }
    // Lines the reader opened in full. An opened line can outgrow the stage, so the list scrolls then.
    var opened by remember { mutableStateOf(emptySet<String>()) }
    val motionOn = rememberMotionOn()
    val listState = rememberLazyListState()
    // Keyed items keep their place by key, which would leave a new line below the edge; pin the newest.
    val newest = lines.lastOrNull()?.id
    LaunchedEffect(newest) { listState.requestScrollToItem(0) }
    LazyColumn(
        state = listState,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // The top edge dissolves, so a line never stops with a hard cut under her chin.
                drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = fadePx),
                    blendMode = BlendMode.DstIn,
                )
            }
            .testTag("chat_transcript"),
        reverseLayout = true,
        userScrollEnabled = opened.isNotEmpty(),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom),
    ) {
        // Keys let a new line slide in and older ones glide up and fade as they age.
        itemsIndexed(lines.asReversed(), key = { _, line -> line.id }) { age, line ->
            val open = line.id in opened
            StreamBubble(
                modifier = Modifier.animateItem(
                    fadeInSpec = if (motionOn) tween(AsaMotionSpec.STANDARD) else null,
                    placementSpec = if (motionOn) tween(AsaMotionSpec.STANDARD, easing = AsaMotionSpec.Easing) else null,
                    fadeOutSpec = if (motionOn) tween(AsaMotionSpec.QUICK) else null,
                ),
                line = line,
                alpha = STREAM_ALPHAS[age],
                failed = line.id == failedId,
                open = open,
                onToggle = { opened = if (open) opened - line.id else opened + line.id },
            )
        }
    }
}
@Composable
private fun StreamBubble(
    line: ChatMessage,
    alpha: Float,
    failed: Boolean,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mine = line.role == "user"
    val motionOn = rememberMotionOn()
    val shownAlpha by animateFloatAsState(if (open) 1f else alpha, AsaMotionSpec.spec(motionOn), label = "line_fade")
    // A long earlier line shows two lines and "…"; a tap shows it all, unfaded, and a second tap folds it.
    var cut by remember(line.id) { mutableStateOf(false) }
    val expandLabel = stringResource(Res.string.chat_line_expand)
    val collapseLabel = stringResource(Res.string.chat_line_collapse)
    Row(
        modifier.fillMaxWidth().testTag("chat_line_" + line.id),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
    ) {
        val shape = RoundedCornerShape(
            topStart = 18.dp,
            topEnd = 18.dp,
            bottomStart = if (mine) 18.dp else 6.dp,
            bottomEnd = if (mine) 6.dp else 18.dp,
        )
        Surface(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .alpha(shownAlpha)
                .then(
                    if (cut || open) {
                        // Clipped only when tappable, so the ripple keeps the bubble's shape and short lines keep their shadow.
                        Modifier.clip(shape).clickable(
                            onClickLabel = if (open) collapseLabel else expandLabel,
                            role = Role.Button,
                            onClick = onToggle,
                        )
                    } else {
                        Modifier
                    },
                ),
            shape = shape,
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            shadowElevation = if (alpha >= 1f || open) 3.dp else 0.dp,
        ) {
            Column(Modifier.animateContentSize(AsaMotionSpec.spec(motionOn)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    shownText(line),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    maxLines = if (open) Int.MAX_VALUE else FOLDED_LINES,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { if (!open) cut = it.hasVisualOverflow },
                )
                if (failed) {
                    Text(
                        stringResource(Res.string.chat_not_sent),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("chat_not_sent"),
                    )
                }
            }
        }
    }
}
/** The dialog box: Asa's latest line, her thinking, a failed send, or the greeting. */
@Composable
private fun StoryBox(
    state: ChatPanelState,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    onRetry: () -> Unit,
    actions: ChatActionCallbacks,
    room: Dp,
    modifier: Modifier,
) {
    val last = state.lines.lastOrNull()
    val failed = failedSend(state)
    val hasCard = !state.sending && !failed && last?.role == "assistant" && last.action != null &&
        state.actionStates[last.id] != ChatActionState.DISMISSED
    val scheme = MaterialTheme.colorScheme
    val scroll = rememberScrollState()
    // A new card scrolls the box to its end, so Lưu is in sight however long the reply is.
    LaunchedEffect(last?.id, hasCard) {
        if (hasCard) snapshotFlow { scroll.maxValue }.collect { scroll.animateScrollTo(it) }
    }
    Box(modifier.fillMaxWidth().padding(top = 16.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth().testTag("chat_story_box"),
            shape = RoundedCornerShape(26.dp),
            color = scheme.surface,
            border = BorderStroke(3.dp, if (failed) scheme.errorContainer else scheme.primaryContainer),
            shadowElevation = 6.dp,
        ) {
            // A long reply scrolls inside the box instead of squeezing Asa to nothing.
            Column(
                Modifier
                    .heightIn(min = 64.dp, max = storyBoxMax(room, hasCard))
                    // The top gap stays outside the scroll, so a scrolled line never slides under the name tag.
                    .padding(top = 24.dp)
                    .verticalScroll(scroll)
                    .padding(start = 18.dp, end = 10.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val phase = when {
                    state.sending -> "typing"
                    failed -> "failed"
                    last?.role == "assistant" -> "line:" + last.id
                    else -> "greeting"
                }
                val motionOn = rememberMotionOn()
                // A new reply rises in as the last one fades; the box grows to fit it.
                AnimatedContent(
                    targetState = phase,
                    transitionSpec = {
                        if (!motionOn) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (fadeIn(tween(AsaMotionSpec.STANDARD, delayMillis = 60)) +
                                slideInVertically(tween(AsaMotionSpec.STANDARD, easing = AsaMotionSpec.Easing)) { it / 6 }) togetherWith
                                fadeOut(tween(AsaMotionSpec.QUICK))
                        }
                    },
                    label = "story_box",
                ) { shown ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val line = state.lines.firstOrNull { "line:" + it.id == shown }
                when {
                    shown == "typing" -> ChatTyping()
                    shown == "failed" -> {
                        Text(
                            stringResource(Res.string.chat_send_failed_story),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            modifier = Modifier.padding(end = 8.dp).testTag("chat_send_failed"),
                        )
                        AsaPrimaryButton(
                            label = stringResource(Res.string.chat_resend),
                            onClick = onRetry,
                            modifier = Modifier.testTag("chat_retry"),
                        )
                    }
                    line != null -> {
                        val last = line
                        val speaking = state.speakingId == last.id
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                shownText(last),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                                modifier = Modifier.weight(1f).padding(top = 4.dp).testTag("chat_story_line"),
                            )
                            if (!last.reported()) {
                                SpeakButton(speaking = speaking, onClick = { if (speaking) onStopSpeech() else onSpeak(last.id) })
                            }
                        }
                        last.action?.let { action ->
                            ActionCard(last.id, action, state.actionStates[last.id], actions, Modifier.fillMaxWidth().padding(end = 8.dp))
                        }
                        MemoryNotes(last.id, state.memoryNotes[last.id], actions, Modifier.fillMaxWidth().padding(end = 8.dp))
                    }
                    else -> ChatGreeting()
                }
                }
                }
                // Reports are sent from Settings and their result is shown there.
                state.notice?.takeIf { !(it == ChatNotice.SEND_FAILED && failed) && it != ChatNotice.REPORTED && it != ChatNotice.REPORT_FAILED }
                    ?.let { ChatNoticeLine(it) }
            }
        }
        NameTag(Modifier.offset(x = 18.dp, y = (-16).dp))
    }
}
@Composable
private fun NameTag(modifier: Modifier) {
    Box(
        modifier
            .testTag("chat_sheet_title")
            .semantics(mergeDescendants = true) { heading() }
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Text(
            stringResource(Res.string.wp6_chat_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Black,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
/** A reply the user reported is kept with empty text; the server drops empty turns from history. */
internal fun ChatMessage.reported(): Boolean = role == "assistant" && content.isBlank()
@Composable
private fun shownText(line: ChatMessage): String =
    if (line.reported()) stringResource(Res.string.chat_report_hidden) else chatPlainText(line.content)
@Composable
private fun ChatGreeting() {
    Text(
        text = stringResource(Res.string.wp6_greeting),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(end = 8.dp).testTag("chat_greeting"),
    )
}
@Composable
private fun ChatTyping() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        io.github.tavantuan24.asalife.app.components.AsaThinkingDots(MaterialTheme.colorScheme.primary)
        Text(
            stringResource(Res.string.wp6_waiting),
            modifier = Modifier.testTag("chat_typing"),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
/** They only fill the field; nothing is sent until Gửi. */
@Composable
private fun ChatStarters(onPick: (String) -> Unit, modifier: Modifier) {
    val starters = listOf(
        stringResource(Res.string.wp6_starter_hello),
        stringResource(Res.string.wp6_starter_cheer),
        stringResource(Res.string.wp6_starter_today),
    )
    val label = stringResource(Res.string.wp6_starters)
    Column(
        modifier.testTag("chat_starters").semantics { contentDescription = label },
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(Res.string.chat_starters_label),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                .padding(horizontal = 10.dp, vertical = 2.dp),
        )
        starters.forEachIndexed { index, text ->
            Surface(
                onClick = { onPick(text) },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                shadowElevation = 3.dp,
                modifier = Modifier.heightIn(min = 48.dp).testTag("chat_starter_$index"),
            ) {
                Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
@Composable
internal fun MessageRow(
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
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                text = shownText(line),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!mine && !line.reported()) {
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
    val tint = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .testTag(if (speaking) "chat_stop" else "chat_speak")
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (speaking) StopGlyph(tint) else SpeakerGlyph(tint)
        }
    }
}
@Composable
private fun Composer(
    draft: String,
    sending: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier,
) {
    val canSend = !sending && draft.isNotBlank()
    val sendLabel = stringResource(Res.string.chat_send)
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            placeholder = { Text(stringResource(Res.string.chat_input_label)) },
            modifier = Modifier.weight(1f).testTag("chat_input"),
            shape = RoundedCornerShape(28.dp),
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = scheme.surface,
                unfocusedContainerColor = scheme.surface,
                unfocusedBorderColor = scheme.outlineVariant,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
        )
        Surface(
            modifier = Modifier
                .padding(start = 10.dp)
                .size(56.dp)
                .testTag("chat_send")
                .semantics { contentDescription = sendLabel }
                .clickable(enabled = canSend, role = Role.Button, onClick = onSend),
            shape = CircleShape,
            color = if (canSend) scheme.primary else scheme.surfaceVariant,
        ) {
            Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                SendGlyph(if (canSend) scheme.onPrimary else scheme.onSurfaceVariant)
            }
        }
    }
}
