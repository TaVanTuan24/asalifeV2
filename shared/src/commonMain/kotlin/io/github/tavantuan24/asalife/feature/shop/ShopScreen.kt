package io.github.tavantuan24.asalife.feature.shop

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tavantuan24.asalife.feature.placeholder.PlaceholderScreen
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.shop_action
import io.github.tavantuan24.asalife.resources.shop_empty
import io.github.tavantuan24.asalife.resources.tab_shop
import org.jetbrains.compose.resources.stringResource

@Composable
fun ShopScreen(modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(Res.string.tab_shop),
        body = stringResource(Res.string.shop_empty),
        action = stringResource(Res.string.shop_action),
        modifier = modifier,
    )
}
