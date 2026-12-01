package io.github.tavantuan24.asalife.app.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaElevation
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing

@Composable
fun AsaCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.clayLip(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), AsaShapes.card),
        shape = AsaShapes.card,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = AsaElevation.card,
    ) {
        // Content that appears or disappears inside a card grows and shrinks it smoothly.
        Column(Modifier.animateContentSize(AsaMotionSpec.spec(rememberMotionOn())).padding(AsaSpacing.md), content = content)
    }
}
