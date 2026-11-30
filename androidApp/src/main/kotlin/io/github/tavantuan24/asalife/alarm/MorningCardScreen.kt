package io.github.tavantuan24.asalife.alarm

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.R
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaTextButton

/**
 * Mockup 2B: the ringing screen turns into Asa's greeting after a stop. The middle scrolls at
 * large font sizes; the two buttons stay pinned so they are always reachable.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MorningCardScreen(
    state: MorningCardState,
    onUnlock: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
    speaking: Boolean = false,
    onHush: () -> Unit = {},
) {
    val context = LocalContext.current
    val bubble = morningBubble(context, state)
    val chips = morningChips(context, state)
    val text = colorResource(R.color.widget_text)
    Column(
        modifier
            .fillMaxSize()
            .background(colorResource(R.color.widget_tile))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("morning_card"),
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colorResource(R.color.widget_bubble), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(morningHeading(context, state.hello), style = MaterialTheme.typography.headlineSmall, color = text)
                if (bubble.isNotEmpty()) {
                    Text(bubble, style = MaterialTheme.typography.bodyLarge, color = text, modifier = Modifier.testTag("morning_bubble"))
                }
            }
            // "Asa lớn": a fixed height so the small sprite scales up; the middle scrolls at large fonts.
            Image(
                painter = painterResource(R.drawable.widget_asa_wave),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(320.dp).testTag("morning_asa"),
            )
            if (chips.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    chips.forEach { chip ->
                        Text(
                            chip,
                            style = MaterialTheme.typography.labelLarge,
                            color = colorResource(R.color.widget_accent),
                            modifier = Modifier
                                .background(colorResource(R.color.widget_bubble), RoundedCornerShape(50))
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AsaPrimaryButton(stringResource(R.string.morning_unlock), onUnlock, Modifier.fillMaxWidth().testTag("morning_unlock"))
            if (speaking) {
                AsaTextButton(stringResource(R.string.morning_hush), onHush, Modifier.fillMaxWidth().testTag("morning_hush"))
            }
            AsaTextButton(stringResource(R.string.morning_later), onLater, Modifier.fillMaxWidth().testTag("morning_later"))
        }
    }
}
