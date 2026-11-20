package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.domain.schedule.DaySegment
import io.github.tavantuan24.asalife.domain.schedule.formatMinute
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.schedule_now_current
import io.github.tavantuan24.asalife.resources.schedule_now_next
import org.jetbrains.compose.resources.stringResource

internal data class NowOrNext(val segment: DaySegment, val current: Boolean)

/** The block running at [minute], else the next one today; null when nothing is left today. */
internal fun nowOrNext(segments: List<DaySegment>, minute: Int): NowOrNext? {
    val sorted = segments.sortedWith(compareBy({ it.startMinute }, { it.endMinute }))
    sorted.firstOrNull { minute >= it.startMinute && minute < it.endMinute }?.let { return NowOrNext(it, current = true) }
    return sorted.firstOrNull { it.startMinute > minute }?.let { NowOrNext(it, current = false) }
}

private val CardShape = RoundedCornerShape(20.dp)

/**
 * Answers "what now?" above the week grid. Times are absolute, not a countdown,
 * because nowMinute is read once when the screen opens and would go stale.
 */
@Composable
internal fun ScheduleNowCard(item: NowOrNext, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = scheduleCategoryColors(item.segment.category)
    val segment = item.segment
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clayLip(AsaClay.lipFor(colors.container), CardShape)
            .clip(CardShape)
            .background(colors.container)
            .clickable(role = Role.Button) { onOpen(segment.intervalId) }
            .padding(horizontal = AsaSpacing.md, vertical = AsaSpacing.sm)
            .testTag("schedule_now"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(if (item.current) Res.string.schedule_now_current else Res.string.schedule_now_next),
            style = MaterialTheme.typography.labelMedium,
            color = colors.content,
        )
        Text(text = segment.title, style = MaterialTheme.typography.titleMedium, color = colors.content)
        Text(
            text = formatMinute(segment.startMinute) + "–" + formatMinute(segment.endMinute) +
                scheduleCategoryLabel(segment.category).let { if (it == segment.title) "" else " · $it" },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.content,
        )
    }
}
