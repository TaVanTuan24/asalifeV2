package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.tab_chat
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.ChatGlyph

@Composable
fun ChatFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(Res.string.tab_chat)
    Box(
        modifier
            .size(64.dp)
            .testTag("home_chat")
            .clayLip(AsaClay.lipFor(MaterialTheme.colorScheme.primary), CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ChatGlyph(MaterialTheme.colorScheme.onPrimary)
    }
}
