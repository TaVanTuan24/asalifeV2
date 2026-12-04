package io.github.tavantuan24.asalife.feature.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.home_menu
import io.github.tavantuan24.asalife.resources.home_menu_close
import io.github.tavantuan24.asalife.resources.inventory_title
import io.github.tavantuan24.asalife.resources.schedule_title
import io.github.tavantuan24.asalife.resources.title_alarms
import io.github.tavantuan24.asalife.resources.title_settings
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.tavantuan24.asalife.app.components.CloseOnBack
import io.github.tavantuan24.asalife.app.components.MoreGlyph
import io.github.tavantuan24.asalife.app.components.BagGlyph
import io.github.tavantuan24.asalife.app.components.CalendarGlyph

@Composable
fun HomeOverflowMenu(
    onOpenInventory: () -> Unit,
    onOpenAlarms: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSchedule: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val openLabel = stringResource(Res.string.home_menu)
    val closeLabel = stringResource(Res.string.home_menu_close)
    val inventoryLabel = stringResource(Res.string.inventory_title)
    val scheduleLabel = stringResource(Res.string.schedule_title)
    val alarmLabel = stringResource(Res.string.title_alarms)
    val settingsLabel = stringResource(Res.string.title_settings)
    CloseOnBack(enabled = expanded) { expanded = false }
    Box(if (expanded) modifier.fillMaxSize() else modifier.wrapContentSize(Alignment.TopEnd)) {
        if (expanded) {
            Box(
                Modifier
                    .matchParentSize()
                    .clickable { expanded = false },
            )
        }
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MenuDisc(
                label = if (expanded) closeLabel else openLabel,
                tag = "home_menu",
                onClick = { expanded = !expanded },
            ) {
                MoreGlyph(MaterialTheme.colorScheme.primary)
            }
            if (expanded) {
                MenuDisc(
                    label = scheduleLabel,
                    tag = "open_schedule",
                    onClick = {
                        expanded = false
                        onOpenSchedule()
                    },
                ) {
                    CalendarGlyph(MaterialTheme.colorScheme.primary)
                }
                MenuDisc(
                    label = inventoryLabel,
                    tag = "open_inventory",
                    onClick = {
                        expanded = false
                        onOpenInventory()
                    },
                ) {
                    BagGlyph(MaterialTheme.colorScheme.primary)
                }
                MenuDisc(
                    label = alarmLabel,
                    tag = "open_alarms",
                    onClick = {
                        expanded = false
                        onOpenAlarms()
                    },
                ) {
                    Image(
                        painter = painterResource(artDrawable("icon_alarm_256")),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp).clip(CircleShape),
                    )
                }
                MenuDisc(
                    label = settingsLabel,
                    tag = "open_settings",
                    onClick = {
                        expanded = false
                        onOpenSettings()
                    },
                ) {
                    Image(
                        painter = painterResource(artDrawable("icon_settings_256")),
                        contentDescription = null,
                        modifier = Modifier.size(26.dp).clip(CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuDisc(
    label: String,
    tag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(48.dp)
            .testTag(tag)
            .semantics {
                contentDescription = label
            }
            .clickable(role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 2.dp,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            icon()
        }
    }
}
