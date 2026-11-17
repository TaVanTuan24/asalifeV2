package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.Wp3Layout
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.feature.home.CalendarGlyph
import io.github.tavantuan24.asalife.feature.home.HouseGlyph
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.tab_home
import io.github.tavantuan24.asalife.resources.tab_quests
import io.github.tavantuan24.asalife.resources.tab_asahome
import io.github.tavantuan24.asalife.resources.wp3_tab_corner
import io.github.tavantuan24.asalife.resources.wp3_tab_schedule
import io.github.tavantuan24.asalife.resources.wp3_tab_selected
import io.github.tavantuan24.asalife.resources.wp3_tab_unselected
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun AsaBottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labelHeight = with(LocalDensity.current) { Wp3Layout.tabLabelTwoLines.toDp() }
    val minHeight = maxOf(Wp3Layout.tabMinHeight, Wp3Layout.tabChromeHeight + labelHeight)
    val colors = wp3TabColors(MaterialTheme.colorScheme)
    NavigationBar(
        modifier = modifier.heightIn(min = minHeight),
        containerColor = colors.bar,
        contentColor = colors.selectedLabel,
        tonalElevation = 0.dp,
    ) {
        Tab(AppTab.Today, selected, onSelect, stringResource(Res.string.tab_home), "tab_home") {
            ArtIcon("icon_tab_home_256")
        }
        Tab(AppTab.SmallTasks, selected, onSelect, stringResource(Res.string.tab_quests), "tab_quests") {
            ArtIcon("icon_tab_quests_256")
        }
        Tab(AppTab.Planner, selected, onSelect, stringResource(Res.string.wp3_tab_schedule), "tab_schedule") {
            val glyph = if (AppTab.Planner == selected) colors.selectedLabel else colors.unselectedIcon
            CalendarGlyph(glyph, Modifier.size(24.dp))
        }
        Tab(AppTab.AsaHome, selected, onSelect, stringResource(Res.string.tab_asahome), "tab_asahome") {
            val glyph = if (AppTab.AsaHome == selected) colors.selectedLabel else colors.unselectedIcon
            HouseGlyph(glyph, Modifier.size(24.dp))
        }
        Tab(AppTab.Corner, selected, onSelect, stringResource(Res.string.wp3_tab_corner), "tab_corner") {
            ArtIcon("icon_tab_shop_256")
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Tab(
    tab: AppTab,
    selectedTab: AppTab,
    onSelect: (AppTab) -> Unit,
    label: String,
    testTag: String,
    icon: @Composable () -> Unit,
) {
    val selected = tab == selectedTab
    val state = stringResource(if (selected) Res.string.wp3_tab_selected else Res.string.wp3_tab_unselected)
    val colors = wp3TabColors(MaterialTheme.colorScheme)
    NavigationBarItem(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
            .semantics { stateDescription = state },
        selected = selected,
        onClick = { onSelect(tab) },
        alwaysShowLabel = true,
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = colors.selectedLabel,
            selectedTextColor = colors.selectedLabel,
            indicatorColor = colors.indicator,
            unselectedIconColor = colors.unselectedIcon,
            unselectedTextColor = colors.unselectedLabel,
        ),
        icon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.then(if (selected) Modifier.testTag("tab_selected_icon") else Modifier)) {
                    icon()
                }
                if (selected) {
                    Box(
                        Modifier
                            .padding(start = 2.dp)
                            .size(18.dp)
                            .background(colors.badge, CircleShape)
                            .border(2.dp, colors.border, CircleShape)
                            .testTag("tab_check"),
                        contentAlignment = Alignment.Center,
                    ) {
                        TabCheck(colors.check, Modifier.size(10.dp))
                    }
                }
            }
        },
        label = {
            Text(
                text = label,
                color = if (selected) colors.selectedLabel else colors.unselectedLabel,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Clip,
                softWrap = true,
            )
        },
    )
}

@Composable
private fun TabCheck(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.18f
        drawLine(
            color,
            Offset(size.width * 0.22f, size.height * 0.52f),
            Offset(size.width * 0.42f, size.height * 0.72f),
            stroke,
            StrokeCap.Round,
        )
        drawLine(
            color,
            Offset(size.width * 0.42f, size.height * 0.72f),
            Offset(size.width * 0.78f, size.height * 0.28f),
            stroke,
            StrokeCap.Round,
        )
    }
}

internal data class Wp3TabColors(
    val bar: Color,
    val selectedLabel: Color,
    val unselectedLabel: Color,
    val unselectedIcon: Color,
    val indicator: Color,
    val check: Color,
    val badge: Color,
    val border: Color,
)

internal fun wp3TabColors(scheme: ColorScheme): Wp3TabColors = Wp3TabColors(
    bar = scheme.surface.copy(alpha = 1f),
    selectedLabel = scheme.onSurface,
    unselectedLabel = scheme.onSurfaceVariant,
    unselectedIcon = scheme.onSurfaceVariant,
    indicator = scheme.primaryContainer.copy(alpha = 1f),
    check = scheme.primary,
    badge = scheme.primaryContainer.copy(alpha = 1f),
    border = scheme.primary,
)

@Composable
private fun ArtIcon(name: String) {
    Image(
        painter = painterResource(artDrawable(name)),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
    )
}
