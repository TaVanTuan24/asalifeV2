package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.model.DayProgress
import io.github.tavantuan24.asalife.feature.home.vietnameseWeekday
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.week_day_a11y
import io.github.tavantuan24.asalife.resources.week_empty
import io.github.tavantuan24.asalife.resources.week_summary
import io.github.tavantuan24.asalife.resources.week_title
import io.github.tavantuan24.asalife.resources.week_today
import kotlinx.datetime.DayOfWeek
import org.jetbrains.compose.resources.stringResource

/** A look back, not a streak: no day is marked as missed and nothing is lost. */
@Composable
internal fun WeekReview(week: List<DayProgress>, perDay: Int, modifier: Modifier = Modifier) {
    val total = week.sumOf { it.done }
    AsaCard(modifier = modifier.fillMaxWidth().testTag("week_review")) {
        Text(
            text = stringResource(Res.string.week_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = if (total == 0) stringResource(Res.string.week_empty) else stringResource(Res.string.week_summary, total.toString()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            week.forEachIndexed { index, day ->
                val today = index == week.lastIndex
                val label = if (today) stringResource(Res.string.week_today) else shortWeekday(day.date.dayOfWeek)
                val spoken = stringResource(Res.string.week_day_a11y, vietnameseWeekday(day.date.dayOfWeek), day.done.toString(), perDay.toString())
                Column(
                    modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                if (day.done > 0) AsaDesign.colors.success.container else MaterialTheme.colorScheme.surfaceVariant,
                                CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = day.done.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (day.done > 0) AsaDesign.colors.success.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun shortWeekday(day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> "T2"
    DayOfWeek.TUESDAY -> "T3"
    DayOfWeek.WEDNESDAY -> "T4"
    DayOfWeek.THURSDAY -> "T5"
    DayOfWeek.FRIDAY -> "T6"
    DayOfWeek.SATURDAY -> "T7"
    DayOfWeek.SUNDAY -> "CN"
}
