package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
import io.github.tavantuan24.asalife.feature.home.CheckGlyph
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.tab_home
import io.github.tavantuan24.asalife.resources.tab_quests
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
    NavigationBar(
        modifier = modifier.heightIn(min = minHeight),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
    ) {
        Tab(AppTab.Today, selected, onSelect, stringResource(Res.string.tab_home), "tab_home") {
            ArtIcon("icon_tab_home_256")
        }
        Tab(AppTab.SmallTasks, selected, onSelect, stringResource(Res.string.tab_quests), "tab_quests") {
            ArtIcon("icon_tab_quests_256")
        }
        Tab(AppTab.Planner, selected, onSelect, stringResource(Res.string.wp3_tab_schedule), "tab_schedule") {
            CalendarGlyph(MaterialTheme.colorScheme.onSurface, Modifier.size(24.dp))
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
    NavigationBarItem(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
            .semantics { stateDescription = state },
        selected = selected,
        onClick = { onSelect(tab) },
        alwaysShowLabel = true,
        icon = {
            Box(contentAlignment = Alignment.TopEnd) {
                icon()
                if (selected) {
                    CheckGlyph(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(12.dp).testTag("tab_check"),
                    )
                }
            }
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
                overflow = TextOverflow.Clip,
                softWrap = true,
            )
        },
    )
}

@Composable
private fun ArtIcon(name: String) {
    Image(
        painter = painterResource(artDrawable(name)),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
    )
}
