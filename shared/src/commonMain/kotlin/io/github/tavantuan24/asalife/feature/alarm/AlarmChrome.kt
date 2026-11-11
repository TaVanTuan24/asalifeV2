package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.back
import io.github.tavantuan24.asalife.resources.weekday_fri
import io.github.tavantuan24.asalife.resources.weekday_mon
import io.github.tavantuan24.asalife.resources.weekday_sat
import io.github.tavantuan24.asalife.resources.weekday_sun
import io.github.tavantuan24.asalife.resources.weekday_thu
import io.github.tavantuan24.asalife.resources.weekday_tue
import io.github.tavantuan24.asalife.resources.weekday_wed
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val backLabel = stringResource(Res.string.back)
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            modifier = Modifier.testTag("detail_top_bar"),
            title = { Text(title) },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        val color = MaterialTheme.colorScheme.onSurface
                        Canvas(
                            Modifier
                                .size(24.dp)
                                .semantics { contentDescription = backLabel },
                        ) {
                            drawLine(
                                color = color,
                                start = Offset(size.width * 0.72f, size.height * 0.2f),
                                end = Offset(size.width * 0.28f, size.height * 0.5f),
                                strokeWidth = 4f,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = color,
                                start = Offset(size.width * 0.28f, size.height * 0.5f),
                                end = Offset(size.width * 0.72f, size.height * 0.8f),
                                strokeWidth = 4f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            },
        )
        content()
    }
}
