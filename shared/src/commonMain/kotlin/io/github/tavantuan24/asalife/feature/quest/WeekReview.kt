package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.domain.model.DayProgress
import io.github.tavantuan24.asalife.domain.model.DayStreak
import io.github.tavantuan24.asalife.app.components.vietnameseWeekday
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.streak_best
import io.github.tavantuan24.asalife.resources.streak_days
import io.github.tavantuan24.asalife.resources.streak_first
import io.github.tavantuan24.asalife.resources.streak_hint
import io.github.tavantuan24.asalife.resources.streak_start
import io.github.tavantuan24.asalife.resources.week_count
import io.github.tavantuan24.asalife.resources.week_day_a11y
import io.github.tavantuan24.asalife.resources.week_today
import kotlinx.datetime.DayOfWeek
import org.jetbrains.compose.resources.stringResource

/**
 * The day streak over the last 7 days. A day with nothing done yet keeps yesterday's run,
 * and a missed day only restarts the count: no day is marked as missed and nothing is lost.
 */
@Composable
internal fun WeekReview(week: List<DayProgress>, streak: DayStreak, perDay: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val total = week.sumOf { it.done }
    // The run ends today once something is done, otherwise yesterday.
    val end = if ((week.lastOrNull()?.done ?: 0) > 0) week.lastIndex else week.lastIndex - 1
    val start = end - streak.current + 1
    val inRun = { index: Int -> streak.current > 0 && index in start..end }
    // At large text the chip moves under the title so the title keeps its width.
    val density = LocalDensity.current
    val chipBelow = density.fontScale >= 1.3f
    // Seven days share one row, so their labels stop growing at 130%; each day is spoken in full.
    val dayText = with(density) { (14f * minOf(density.fontScale, 1.3f)).dp.toSp() }
    AsaCard(modifier = modifier.fillMaxWidth().testTag("week_review")) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                SproutTile()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (streak.current > 0) {
                            stringResource(Res.string.streak_days, streak.current.toString())
                        } else {
                            stringResource(Res.string.streak_start)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = scheme.onSurface,
                        modifier = Modifier.semantics { heading() }.testTag("streak_title"),
                    )
                    Text(
                        text = if (streak.best > 0) {
                            stringResource(Res.string.streak_best, streak.best.toString())
                        } else {
                            stringResource(Res.string.streak_first)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    if (chipBelow && total > 0) WeekChip(total)
                }
                // An all-zero week says it in the row itself; the title gets the room.
                if (!chipBelow && total > 0) WeekChip(total)
            }
            Row(Modifier.fillMaxWidth()) {
                week.forEachIndexed { index, day ->
                    val today = index == week.lastIndex
                    val label = if (today) stringResource(Res.string.week_today) else shortWeekday(day.date.dayOfWeek)
                    val spoken = stringResource(Res.string.week_day_a11y, vietnameseWeekday(day.date.dayOfWeek), day.done.toString(), perDay.toString())
                    val run = inRun(index)
                    Column(
                        modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = dayText,
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = if (today) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (today) scheme.primary else scheme.onSurfaceVariant,
                        )
                        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
                            // The band joins the days of the current run.
                            if (run && index > start) {
                                Box(Modifier.align(Alignment.CenterStart).fillMaxWidth(0.5f).height(14.dp).background(scheme.primaryContainer))
                            }
                            if (run && index < end) {
                                Box(Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.5f).height(14.dp).background(scheme.primaryContainer))
                            }
                            val fill = when {
                                run -> scheme.primary
                                day.done > 0 -> AsaDesign.colors.success.container
                                else -> scheme.surfaceVariant
                            }
                            val ink = when {
                                run -> scheme.onPrimary
                                day.done > 0 -> AsaDesign.colors.success.onContainer
                                else -> scheme.onSurfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .size(if (today) 44.dp else 36.dp)
                                    .then(if (today) Modifier.border(2.dp, scheme.primary, CircleShape).padding(4.dp) else Modifier)
                                    .background(fill, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = day.done.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontSize = dayText,
                                    maxLines = 1,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ink,
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = stringResource(Res.string.streak_hint),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WeekChip(total: Int) {
    Text(
        text = stringResource(Res.string.week_count, total.toString()),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = AsaDesign.colors.success.onContainer,
        modifier = Modifier
            .background(AsaDesign.colors.success.container, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun SproutTile() {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(52.dp).background(scheme.primaryContainer, RoundedCornerShape(16.dp)).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(28.dp)) {
            val u = size.width / 24f
            val stroke = Stroke(width = 2 * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawLine(scheme.primary, Offset(12 * u, 21 * u), Offset(12 * u, 11 * u), strokeWidth = 2 * u, cap = StrokeCap.Round)
            drawPath(
                Path().apply {
                    moveTo(12 * u, 11 * u)
                    cubicTo(12 * u, 7 * u, 15 * u, 5 * u, 19 * u, 5 * u)
                    cubicTo(19 * u, 9 * u, 16 * u, 11 * u, 12 * u, 11 * u)
                    close()
                },
                scheme.primary,
                style = stroke,
            )
            drawPath(
                Path().apply {
                    moveTo(12 * u, 14 * u)
                    cubicTo(12 * u, 11 * u, 9.5f * u, 9 * u, 6 * u, 9 * u)
                    cubicTo(6 * u, 12 * u, 8.5f * u, 14 * u, 12 * u, 14 * u)
                    close()
                },
                scheme.primary,
                style = stroke,
            )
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
