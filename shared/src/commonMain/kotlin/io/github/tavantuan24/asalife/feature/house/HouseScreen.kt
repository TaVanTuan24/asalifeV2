package io.github.tavantuan24.asalife.feature.house

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tavantuan24.asalife.feature.placeholder.PlaceholderScreen
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.house_action
import io.github.tavantuan24.asalife.resources.house_building
import io.github.tavantuan24.asalife.resources.tab_house
import org.jetbrains.compose.resources.stringResource

@Composable
fun HouseScreen(modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(Res.string.tab_house),
        body = stringResource(Res.string.house_building),
        action = stringResource(Res.string.house_action),
        modifier = modifier,
    )
}
