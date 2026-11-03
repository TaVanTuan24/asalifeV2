package io.github.tavantuan24.asalife.feature.chat

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tavantuan24.asalife.feature.placeholder.PlaceholderScreen
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.chat_action
import io.github.tavantuan24.asalife.resources.chat_empty
import io.github.tavantuan24.asalife.resources.tab_chat
import org.jetbrains.compose.resources.stringResource

@Composable
fun ChatScreen(modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(Res.string.tab_chat),
        body = stringResource(Res.string.chat_empty),
        action = stringResource(Res.string.chat_action),
        modifier = modifier,
    )
}
