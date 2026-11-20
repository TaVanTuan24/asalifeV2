package io.github.tavantuan24.asalife.feature.schedule

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.schedule_add_fab
import org.jetbrains.compose.resources.stringResource

/** Round "+" button at the bottom right of the week grid, styled like the Home chat button. */
@Composable
internal fun ScheduleAddFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.schedule_add_fab)
    val color = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier
            .size(64.dp)
            .testTag("schedule_add")
            .clayLip(AsaClay.lipFor(MaterialTheme.colorScheme.primary), CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp)) {
            val stroke = 3.dp.toPx()
            drawLine(color, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), stroke, StrokeCap.Round)
            drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), stroke, StrokeCap.Round)
        }
    }
}
