package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tavantuan24.asalife.feature.placeholder.PlaceholderScreen
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.quest_action
import io.github.tavantuan24.asalife.resources.quests_empty
import io.github.tavantuan24.asalife.resources.tab_quests
import org.jetbrains.compose.resources.stringResource

@Composable
fun QuestsScreen(modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(Res.string.tab_quests),
        body = stringResource(Res.string.quests_empty),
        action = stringResource(Res.string.quest_action),
        modifier = modifier,
    )
}
