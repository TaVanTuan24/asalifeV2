package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tavantuan24.asalife.app.theme.Wp4Layout
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp4_hour
import io.github.tavantuan24.asalife.resources.wp4_minute
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

private val WheelRow = 64.dp

// On a short window (landscape phone) three tall rows do not fit the editor body.
private val CompactWheelRow = 48.dp

// Enough laps that nobody reaches an end by flinging.
private const val WheelLaps = 200

/** Hour and minute columns that loop; the middle row is the time. A pick applies at once. */
@Composable
internal fun AlarmTimeWheel(
    value: AlarmTimeInput,
    onValueChange: (AlarmTimeInput) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val hour = parseAlarmHour(value.hourText)
    val minute = parseAlarmMinute(value.minuteText)
    val apply by rememberUpdatedState(onValueChange)
    val latest by rememberUpdatedState(value)
    // Typed text the wheel cannot show is replaced by what it shows, so the screen and the save agree.
    LaunchedEffect(Unit) {
        if (hour == null || minute == null) apply(AlarmTimeInput(two(hour ?: 7), two(minute ?: 0)))
    }
    val density = LocalDensity.current
    val windowHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    val row = if (windowHeight < Wp4Layout.compactHeight) CompactWheelRow else WheelRow
    Box(modifier.fillMaxWidth().testTag("alarm_time_wheel"), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(row)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WheelColumn(hour ?: 7, 24, row, stringResource(Res.string.wp4_hour), "alarm_wheel_hour", enabled) {
                apply(latest.copy(hourText = two(it)))
            }
            Text(":", style = wheelDigits(row), color = MaterialTheme.colorScheme.onPrimaryContainer)
            WheelColumn(minute ?: 0, 60, row, stringResource(Res.string.wp4_minute), "alarm_wheel_minute", enabled) {
                apply(latest.copy(minuteText = two(it)))
            }
        }
    }
}

/** Sized from the row, not the font scale, so the digits never spill out of it at large text. */
@Composable
private fun wheelDigits(row: Dp): TextStyle = with(LocalDensity.current) {
    MaterialTheme.typography.headlineLarge.copy(fontSize = (row * 0.625f).toSp(), lineHeight = (row * 0.75f).toSp())
}

/** The theme's title size at a 64 dp row and 100% text, scaled with the row and ignoring the font scale. */
@Composable
private fun wheelSideDigits(row: Dp): TextStyle {
    val base = MaterialTheme.typography.titleLarge
    val k = row.value / WheelRow.value / LocalDensity.current.fontScale
    return base.copy(fontSize = (base.fontSize.value * k).sp, lineHeight = (base.lineHeight.value * k).sp)
}

private fun two(value: Int) = value.toString().padStart(2, '0')

@Composable
private fun WheelColumn(
    value: Int,
    count: Int,
    row: Dp,
    label: String,
    tag: String,
    enabled: Boolean,
    onPick: (Int) -> Unit,
) {
    val start = WheelLaps / 2 * count + value
    // The top row sits one above the value, so the value lands in the middle of three.
    val list = rememberLazyListState(initialFirstVisibleItemIndex = start - 1)
    val snap = rememberSnapFlingBehavior(list, SnapPosition.Center)
    val scope = rememberCoroutineScope()
    val centered by remember {
        derivedStateOf {
            val info = list.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index ?: start
        }
    }
    val pick by rememberUpdatedState(onPick)
    LaunchedEffect(list) {
        snapshotFlow { if (list.isScrollInProgress) null else centered % count }
            .filterNotNull()
            .distinctUntilChanged()
            .drop(1)
            .collect { pick(it) }
    }
    LazyColumn(
        state = list,
        flingBehavior = snap,
        userScrollEnabled = enabled,
        modifier = Modifier.width(96.dp).height(row * 3).testTag(tag),
    ) {
        items(count * WheelLaps) { index ->
            val digit = index % count
            val middle = index == centered
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(row)
                    .clickable(enabled = enabled, onClickLabel = label) {
                        scope.launch { list.animateScrollToItem(index - 1) }
                    }
                    .testTag(tag + "_" + digit),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    two(digit),
                    style = if (middle) wheelDigits(row) else wheelSideDigits(row),
                    color = if (middle) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
