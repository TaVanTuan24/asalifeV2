package io.github.tavantuan24.asalife.feature.home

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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import io.github.tavantuan24.asalife.app.components.rememberMotionOn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.art.AsaSpritePreview
import io.github.tavantuan24.asalife.art.AsaSpriteRegistry
import io.github.tavantuan24.asalife.art.spriteScale
import io.github.tavantuan24.asalife.domain.chat.ChatAction
import io.github.tavantuan24.asalife.domain.chat.ChatActionCard
import io.github.tavantuan24.asalife.domain.chat.ChatScheduleAction
import io.github.tavantuan24.asalife.domain.chat.chatActionCard
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryKind
import io.github.tavantuan24.asalife.domain.chat.ChatMemoryNote
import io.github.tavantuan24.asalife.feature.chat.ChatActionState
import io.github.tavantuan24.asalife.feature.chat.ChatMemoryNoteUi
import io.github.tavantuan24.asalife.feature.chat.ChatNotice
import io.github.tavantuan24.asalife.feature.chat.ChatPanelState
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
import io.github.tavantuan24.asalife.resources.chat_report_failed
import io.github.tavantuan24.asalife.resources.chat_report_hidden
import io.github.tavantuan24.asalife.resources.chat_reported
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
import io.github.tavantuan24.asalife.resources.chat_asa
import io.github.tavantuan24.asalife.resources.chat_close
import io.github.tavantuan24.asalife.resources.chat_empty_transcript
import io.github.tavantuan24.asalife.resources.chat_history
import io.github.tavantuan24.asalife.resources.chat_history_close
import io.github.tavantuan24.asalife.resources.chat_history_title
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
import io.github.tavantuan24.asalife.resources.wp6_delete_local_failed
import io.github.tavantuan24.asalife.resources.wp6_delete_remote_failed
import io.github.tavantuan24.asalife.resources.wp6_greeting
import io.github.tavantuan24.asalife.resources.wp6_send_failed
import io.github.tavantuan24.asalife.resources.wp6_starter_cheer
import io.github.tavantuan24.asalife.resources.wp6_starter_hello
import io.github.tavantuan24.asalife.resources.wp6_starter_today
import io.github.tavantuan24.asalife.resources.wp6_starters
import io.github.tavantuan24.asalife.resources.wp6_tts_missing
import io.github.tavantuan24.asalife.resources.wp6_waiting
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.BellGlyph
import io.github.tavantuan24.asalife.app.components.SpeakerGlyph
import io.github.tavantuan24.asalife.app.components.chatSheetDialogProperties
import io.github.tavantuan24.asalife.app.components.PersonGlyph
import io.github.tavantuan24.asalife.app.components.rememberChatSheetInsets
import io.github.tavantuan24.asalife.app.components.StopGlyph
import io.github.tavantuan24.asalife.app.components.CloseGlyph
import io.github.tavantuan24.asalife.app.components.CheckGlyph
import io.github.tavantuan24.asalife.app.components.SendGlyph
import io.github.tavantuan24.asalife.app.components.CalendarGlyph

/**
 * Where Asa's chin sits in her drawing, which is fitted (aspect kept, centred) into the chat stage.
 * Faded lines start below it, so they may cross her body but never her face.
 */
data class ChatAsaFigure(
    val heightPerWidth: Float,
    val chinFraction: Float,
    /** Drawn by AsaCharacter: pixel-art scale (spriteScale) and feet on the stage's bottom edge. */
    val pixelSprite: Boolean = false,
) {
    /** The chin's distance from the top of a [width] x [height] stage, in the same units. */
    fun chinY(width: Float, height: Float): Float {
        if (pixelSprite) {
            val bodyFrame = AsaSpriteRegistry.BODY_HEIGHT.toFloat()
            val body = bodyFrame * spriteScale(width, height, AsaSpriteRegistry.FRAME_WIDTH.toFloat(), bodyFrame)
            return height - (1f - chinFraction) * body
        }
        val drawn = minOf(height, width * heightPerWidth)
        return (height - drawn) / 2f + chinFraction * drawn
    }

    /** The width the figure is drawn at when fitted into [r]. */
    private fun drawnWidth(r: Rect): Float = minOf(r.width, r.height / heightPerWidth)

    /**
     * Scale (about [view]'s centre) and shift that move the figure fitted in [view] to where it
     * would be fitted in [area]. Home moves its Live2D stage this way: resizing the GL surface
     * blanks Asa for seconds and leaves render artefacts.
     */
    fun moveInto(view: Rect, area: Rect): ChatFigureMove {
        if (view.width <= 0f || view.height <= 0f || area.width <= 0f || area.height <= 0f) return ChatFigureMove.None
        return ChatFigureMove(
            scale = drawnWidth(area) / drawnWidth(view),
            dx = area.center.x - view.center.x,
            dy = area.center.y - view.center.y,
        )
    }

    companion object {
        /** asa.moc3 canvas is 864x1152 for every outfit; her chin is at 16% of it (measured on Pixel 7a). */
        val Live2D = ChatAsaFigure(1152f / 864f, 0.16f)

        /** 384px chibi body frame; the big head puts the chin near 40% of it. */
        val Sprite = ChatAsaFigure(1f, 0.40f, pixelSprite = true)
    }
}

data class ChatFigureMove(val scale: Float, val dx: Float, val dy: Float) {
    companion object {
        val None = ChatFigureMove(1f, 0f, 0f)
    }
}

/** The tallest chat stage seen so far; a new width or top (rotation, cutout) starts over. */
internal fun tallestStage(previous: Rect?, current: Rect): Rect =
    if (previous == null || !sameColumn(previous, current) || current.height > previous.height) current else previous

/**
 * The area Home fits Asa into. It stays the tallest stage seen while chatting, so the keyboard or a
 * taller dialog box covers her legs instead of shrinking her up to the ceiling. When her chin would
 * sit less than [faceRoom] above the current stage's bottom, she moves up at the same size.
 */
internal fun chatAsaArea(tallest: Rect, current: Rect, figure: ChatAsaFigure, faceRoom: Float): Rect {
    if (!sameColumn(tallest, current) || tallest.height < current.height) return current
    val chin = tallest.top + figure.chinY(tallest.width, tallest.height)
    return tallest.translate(0f, minOf(0f, current.bottom - faceRoom - chin))
}

private fun sameColumn(a: Rect, b: Rect): Boolean =
    abs(a.left - b.left) < 1f && abs(a.right - b.right) < 1f && abs(a.top - b.top) < 1f

/**
 * The dialog box's height cap: what the sheet has left after the top bar, the composer and a sliver
 * of stage, so a card never pushes the field off screen. A card may use more than a plain line.
 */
internal fun storyBoxMax(room: Dp, hasCard: Boolean): Dp =
    (room - STORY_BOX_RESERVED).coerceIn(STORY_BOX_FLOOR, if (hasCard) STORY_BOX_CARD_MAX else STORY_BOX_LINE_MAX)

/** Top bar (64), composer band (80), the box's outer margins (32) and a 48dp sliver of stage. */
private val STORY_BOX_RESERVED = 224.dp
private val STORY_BOX_FLOOR = 120.dp
private val STORY_BOX_LINE_MAX = 220.dp
private val STORY_BOX_CARD_MAX = 320.dp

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
                    .verticalScroll(rememberScrollState())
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

/** Every line, unfaded, with the cards Asa offered. Its own window, so Back closes only this. */
@Composable
private fun ChatHistory(
    state: ChatPanelState,
    onSpeak: (String) -> Unit,
    onStopSpeech: () -> Unit,
    actions: ChatActionCallbacks,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                    .clearAndSetSemantics { },
            )
            Surface(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.88f).testTag("chat_history_sheet"),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.fillMaxSize()) {
                    val close = stringResource(Res.string.chat_history_close)
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(Res.string.chat_history_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .testTag("chat_history_close")
                                .semantics { contentDescription = close }
                                .clickable(role = Role.Button, onClick = onClose),
                            contentAlignment = Alignment.Center,
                        ) {
                            CloseGlyph(MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    if (state.lines.isEmpty()) {
                        Text(
                            stringResource(Res.string.chat_empty_transcript),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp),
                        )
                    } else {
                        LazyColumn(
                            state = rememberLazyListState(initialFirstVisibleItemIndex = state.lines.lastIndex),
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).testTag("chat_history_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.lines, key = { it.id }) { line ->
                                Column(Modifier.padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MessageRow(
                                        line = line,
                                        speaking = state.speakingId == line.id,
                                        onSpeak = onSpeak,
                                        onStopSpeech = onStopSpeech,
                                    )
                                    line.action?.let {
                                        ActionCard(line.id, it, state.actionStates[line.id], actions, Modifier.padding(start = 48.dp).widthIn(max = 300.dp))
                                    }
                                    MemoryNotes(line.id, state.memoryNotes[line.id], actions)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun chatNoticeMessage(notice: ChatNotice): String = stringResource(
    when (notice) {
        ChatNotice.TTS_UNAVAILABLE -> Res.string.wp6_tts_missing
        ChatNotice.DELETE_FAILED -> Res.string.wp6_delete_remote_failed
        ChatNotice.SEND_FAILED -> Res.string.wp6_send_failed
        ChatNotice.LOCAL_DELETE_FAILED -> Res.string.wp6_delete_local_failed
        ChatNotice.REPORTED -> Res.string.chat_reported
        ChatNotice.REPORT_FAILED -> Res.string.chat_report_failed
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

/** Taps on the cards Asa offers with a reply, by message id. */
data class ChatActionCallbacks(
    val onConfirm: (String) -> Unit = {},
    val onDismiss: (String) -> Unit = {},
    val onEdit: (String) -> Unit = {},
    /** Bỏ under "Asa đã ghi nhớ": (message id, memory id). */
    val onUndoMemory: (String, String) -> Unit = { _, _ -> },
)

/** A reply the user reported is kept with empty text; the server drops empty turns from history. */
internal fun ChatMessage.reported(): Boolean = role == "assistant" && content.isBlank()

@Composable
private fun shownText(line: ChatMessage): String =
    if (line.reported()) stringResource(Res.string.chat_report_hidden) else line.content

/** What a reply did to Asa's memory, under the reply; a saved one can be taken back with Bỏ. */
@Composable
private fun MemoryNotes(
    messageId: String,
    notes: List<ChatMemoryNoteUi>?,
    actions: ChatActionCallbacks,
    modifier: Modifier = Modifier.padding(start = 48.dp).widthIn(max = 300.dp),
) {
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
            modifier = modifier.testTag("chat_memory_note"),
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

/**
 * What Asa offers to change, written by the app from what will be saved; nothing changes until Lưu.
 * The time is the first thing read; a moved time shows the old one struck through beside it.
 */
@Composable
private fun ActionCard(
    messageId: String,
    action: ChatAction,
    status: ChatActionState?,
    actions: ChatActionCallbacks,
    modifier: Modifier = Modifier,
) {
    if (status == ChatActionState.DISMISSED) return
    val card = chatActionCard(action)
    val scheme = MaterialTheme.colorScheme
    val tone = if (card.destructive) AsaDesign.colors.error else null
    val accent = tone?.foreground ?: scheme.primary
    Surface(
        modifier = modifier.testTag("chat_action_card"),
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        border = BorderStroke(1.5.dp, if (card.destructive) accent.copy(alpha = 0.4f) else AsaDesign.colors.divider),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                // One stop for TalkBack: the title and the whole change, as one sentence.
                modifier = Modifier.semantics(mergeDescendants = true) {
                    heading()
                    contentDescription = card.title + ". " + card.detail
                },
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(tone?.container ?: scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    val ink = tone?.onContainer ?: scheme.onPrimaryContainer
                    if (card.kind == ChatActionCard.Kind.SCHEDULE) CalendarGlyph(ink) else BellGlyph(ink)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        card.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = accent,
                    )
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        card.previousTime?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.titleMedium,
                                color = scheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough,
                                modifier = Modifier.padding(bottom = 3.dp).testTag("chat_action_old_time"),
                            )
                        }
                        Text(
                            card.time,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = scheme.onSurface,
                            textDecoration = if (card.destructive) TextDecoration.LineThrough else null,
                            modifier = Modifier.testTag("chat_action_time"),
                        )
                    }
                    Text(
                        card.meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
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
                val saved = status == ChatActionState.SAVED
                val problem = status != ChatActionState.SAVING && !saved
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("chat_action_status"),
                ) {
                    if (saved) CheckGlyph(AsaDesign.colors.success.foreground, Modifier.size(20.dp))
                    Text(
                        stringResource(it),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (saved) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = when {
                            problem -> scheme.error
                            saved -> AsaDesign.colors.success.foreground
                            else -> scheme.onSurfaceVariant
                        },
                    )
                }
            }
            if (status != ChatActionState.SAVING && status != ChatActionState.SAVED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsaPrimaryButton(
                        label = stringResource(Res.string.chat_action_save),
                        onClick = { actions.onConfirm(messageId) },
                        modifier = Modifier.weight(1f).testTag("chat_action_save"),
                    )
                    AsaSecondaryButton(
                        label = stringResource(Res.string.chat_action_edit),
                        onClick = { actions.onEdit(messageId) },
                        modifier = Modifier.testTag("chat_action_edit"),
                    )
                    AsaTextButton(
                        label = stringResource(Res.string.chat_action_dismiss),
                        onClick = { actions.onDismiss(messageId) },
                        modifier = Modifier.testTag("chat_action_dismiss"),
                    )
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
