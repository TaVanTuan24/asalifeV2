package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaShapes
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.home_coins
import io.github.tavantuan24.asalife.resources.home_open_corner
import io.github.tavantuan24.asalife.resources.home_open_tasks
import io.github.tavantuan24.asalife.resources.home_tasks
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Today's tally of small tasks, for the Home HUD. */
data class TodayTasks(val done: Int, val total: Int)

/**
 * Light Home HUD: the xu balance and today's small-task count, each a shortcut to its tab.
 * Kept to two chips so Home stays "just Asa" (#41).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeHud(
    coins: Long,
    tasks: TodayTasks?,
    onOpenCorner: () -> Unit,
    onOpenTasks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.testTag("home_hud"),
        horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
    ) {
        HudChip(
            icon = "icon_asa_coin_256",
            text = stringResource(Res.string.home_coins, io.github.tavantuan24.asalife.app.components.animatedCount(coins).toString()),
            container = AsaDesign.colors.warning.container,
            content = AsaDesign.colors.warning.onContainer,
            clickLabel = stringResource(Res.string.home_open_corner),
            onClick = onOpenCorner,
            tag = "home_coins",
        )
        // No chip until today's tasks are known, so it never shows a made-up 0/0.
        if (tasks != null && tasks.total > 0) {
            HudChip(
                icon = "icon_tab_quests_256",
                text = stringResource(Res.string.home_tasks, tasks.done, tasks.total),
                container = AsaDesign.colors.surfaceRaised,
                content = MaterialTheme.colorScheme.onSurface,
                clickLabel = stringResource(Res.string.home_open_tasks),
                onClick = onOpenTasks,
                tag = "home_tasks",
            )
        }
    }
}

@Composable
private fun HudChip(
    icon: String,
    text: String,
    container: Color,
    content: Color,
    clickLabel: String,
    onClick: () -> Unit,
    tag: String,
) {
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clayLip(AsaClay.lipFor(container), AsaShapes.chip)
            .clip(AsaShapes.chip)
            .background(container)
            .clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
            .padding(start = AsaSpacing.xs, end = AsaSpacing.md)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
    ) {
        // Decorative: the text already says what the chip is.
        Image(painterResource(artDrawable(icon)), contentDescription = null, modifier = Modifier.size(28.dp))
        Text(text = text, style = MaterialTheme.typography.titleSmall, color = content)
    }
}
