package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tavantuan24.asalife.feature.detail.DetailScreen
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.settings_empty
import io.github.tavantuan24.asalife.resources.title_settings
import org.jetbrains.compose.resources.stringResource

@Composable
fun SettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    DetailScreen(
        title = stringResource(Res.string.title_settings),
        body = stringResource(Res.string.settings_empty),
        onBack = onBack,
        modifier = modifier,
    )
}
