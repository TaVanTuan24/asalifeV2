package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp3_planner_alarms
import io.github.tavantuan24.asalife.resources.wp3_planner_schedule
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlannerHost(
    section: PlannerSection,
    onSectionChange: (PlannerSection) -> Unit,
    modifier: Modifier = Modifier,
    schedule: @Composable () -> Unit,
    alarms: @Composable () -> Unit,
    showSections: Boolean = true,
    /** Beside the chips, at the row's end: the alarm status bell. */
    trailing: @Composable () -> Unit = {},
) {
    val holder = rememberSaveableStateHolder()
    AsaV2Theme(darkTheme = io.github.tavantuan24.asalife.app.theme.asaDarkTheme()) {
        Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (showSections) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
                ) {
                FlowRow(
                    modifier = Modifier
                        .weight(1f)
                        .semantics { selectableGroup() },
                    horizontalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
                ) {
                    AsaChoiceChip(
                        label = stringResource(Res.string.wp3_planner_schedule),
                        selected = section == PlannerSection.Schedule,
                        onClick = { onSectionChange(PlannerSection.Schedule) },
                        modifier = Modifier.testTag("planner_schedule"),
                    )
                    AsaChoiceChip(
                        label = stringResource(Res.string.wp3_planner_alarms),
                        selected = section == PlannerSection.Alarms,
                        onClick = { onSectionChange(PlannerSection.Alarms) },
                        modifier = Modifier.testTag("planner_alarms"),
                    )
                }
                trailing()
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                holder.SaveableStateProvider(section.name) {
                    if (section == PlannerSection.Schedule) schedule() else alarms()
                }
            }
        }
    }
}
