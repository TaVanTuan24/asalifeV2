package io.github.tavantuan24.asalife.app.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.schedule.ScheduleWeekday
import io.github.tavantuan24.asalife.feature.schedule.scheduleWeekdayLong
import io.github.tavantuan24.asalife.feature.schedule.scheduleWeekdayShort

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AsaWeekdayPicker(
    mask: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    dayTagPrefix: String = "weekday",
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(AsaSpacing.sm),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(AsaSpacing.sm),
    ) {
        ScheduleWeekday.entries.forEach { day ->
            val selected = mask and day.bit != 0
            val spoken = scheduleWeekdayLong(day)
            AsaChoiceChip(
                label = scheduleWeekdayShort(day),
                selected = selected,
                enabled = enabled,
                selection = AsaChipSelection.Multiple,
                onClick = {
                    val next = if (selected) mask and day.bit.inv() else mask or day.bit
                    onChange(next)
                },
                modifier = Modifier
                    .semantics { contentDescription = spoken }
                    .testTag(dayTagPrefix + "_" + day.name),
            )
        }
    }
}
