package io.github.tavantuan24.asalife.app.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.back
import org.jetbrains.compose.resources.stringResource

// A vertical time dial is about 400dp and must fit above the pinned actions.
private val dialBody = 400.dp

@Composable
internal fun TimeScreenScaffold(
    title: String,
    /** Null drops the header: the screen sits under a tab that already names it. */
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    backTag: String = "time_back",
    actions: (@Composable ColumnScope.() -> Unit)?,
    content: @Composable (PaddingValues) -> Unit,
) {
    val density = LocalDensity.current
    var headerPx by remember { mutableIntStateOf(0) }
    var actionPx by remember { mutableIntStateOf(0) }
    val header = with(density) { headerPx.toDp() }
    val action = with(density) { actionPx.toDp() }
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val remaining = (maxHeight - action).coerceAtLeast(0.dp)
        val body = (maxHeight - header - action).coerceAtLeast(0.dp)
        val tight = body < Wp4Layout.phraseMinHeight
        val constrained = (onBack == null || headerPx > 0) && actionPx > 0 && body < dialBody
        // Two pinned buttons on a short landscape window leave no slot for a control.
        // Width distinguishes that 640dp window from a portrait editor squeezed by the keyboard.
        val scrollTogether = constrained && maxWidth >= 600.dp && body < 40.dp
        val window = maxHeight
        if (scrollTogether) {
            val scroll = rememberScrollState()
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .testTag("time_screen_scroll"),
            ) {
                onBack?.let { TimeScreenHeader(title, it, backTag, onHeight = { headerPx = it }) }
                Box(Modifier.fillMaxWidth().height(window)) {
                    content(PaddingValues())
                }
                actions?.let { TimeScreenActions(it, onHeight = { actionPx = it }) }
            }
        } else if (constrained) {
            val scroll = rememberScrollState()
            LaunchedEffect(headerPx, tight) {
                if (tight && headerPx > 0) scroll.scrollTo(headerPx)
            }
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                        .testTag("time_screen_scroll"),
                ) {
                    onBack?.let { TimeScreenHeader(title, it, backTag, onHeight = { headerPx = it }) }
                    Box(Modifier.fillMaxWidth().height(remaining)) {
                        content(PaddingValues())
                    }
                }
                actions?.let { TimeScreenActions(it, onHeight = { actionPx = it }) }
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                content(PaddingValues(top = header, bottom = action))
                onBack?.let { back ->
                    TimeScreenHeader(
                        title,
                        back,
                        backTag,
                        Modifier.align(Alignment.TopCenter),
                        onHeight = { headerPx = it },
                    )
                }
                actions?.let {
                    TimeScreenActions(
                        it,
                        Modifier.align(Alignment.BottomCenter),
                        onHeight = { actionPx = it },
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeScreenHeader(
    title: String,
    onBack: () -> Unit,
    backTag: String,
    modifier: Modifier = Modifier,
    onHeight: (Int) -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .onSizeChanged { onHeight(it.height) }
            .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm)
            .testTag("detail_top_bar"),
        horizontalArrangement = Arrangement.spacedBy(Wp4Layout.titleGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val backLabel = stringResource(Res.string.back)
        AsaTextButton(
            label = backLabel,
            onClick = onBack,
            modifier = Modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .semantics { contentDescription = backLabel }
                .testTag(backTag),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
    }
}

@Composable
private fun TimeScreenActions(
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    onHeight: (Int) -> Unit,
) {
    Column(
        modifier
            .testTag("time_actions")
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .onSizeChanged { onHeight(it.height) }
            .padding(Wp4Layout.actionInset),
        verticalArrangement = Arrangement.spacedBy(Wp4Layout.actionGap),
        content = actions,
    )
}
