package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.tavantuan24.asalife.feature.detail.DetailScreen
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarm_icon_description
import io.github.tavantuan24.asalife.resources.alarms_empty
import io.github.tavantuan24.asalife.resources.title_alarms
import org.jetbrains.compose.resources.stringResource

@Composable
fun AlarmsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    DetailScreen(
        title = stringResource(Res.string.title_alarms),
        body = stringResource(Res.string.alarms_empty),
        onBack = onBack,
        modifier = modifier,
        titleIcon = "icon_alarm_256",
        titleIconDescription = stringResource(Res.string.alarm_icon_description),
    )
}
