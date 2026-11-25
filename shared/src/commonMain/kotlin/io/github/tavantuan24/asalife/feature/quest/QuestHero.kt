package io.github.tavantuan24.asalife.feature.quest

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.art.AsaSpritePreview
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.wp3_quests_progress
import org.jetbrains.compose.resources.stringResource

private val HeroShape = RoundedCornerShape(28.dp)

/** Today's progress at a glance, with Asa cheering. The ring repeats the text, so it is hidden from TalkBack. */
@Composable
internal fun QuestHero(done: Int, total: Int, date: String, coins: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    // At large text Asa would sit under the words, so she steps aside.
    val showAsa = LocalDensity.current.fontScale < 1.5f
    Box(
        modifier
            .fillMaxWidth()
            .clayLip(AsaClay.lipFor(scheme.primary), HeroShape)
            .clip(HeroShape)
            .background(scheme.primary)
            .testTag("quest_hero"),
    ) {
        if (showAsa) {
            AsaSpritePreview(
                resourceName = "chibi_default_celebrate_6f_384",
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 20.dp, y = 24.dp)
                    .size(124.dp)
                    .clearAndSetSemantics { },
            )
        }
        Row(
            Modifier.padding(start = 18.dp, top = 18.dp, bottom = 18.dp, end = if (showAsa) 88.dp else 18.dp),
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DayRing(done, total)
            Column(verticalArrangement = Arrangement.spacedBy(AsaSpacing.xxs)) {
                Text(
                    text = stringResource(Res.string.wp3_quests_progress, done.toString(), total.toString()),
                    style = MaterialTheme.typography.titleLarge.copy(lineBreak = LineBreak.Heading),
                    color = scheme.onPrimary,
                )
                Text(text = date, style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimary)
                Text(
                    text = coins,
                    style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading),
                    color = scheme.onPrimary,
                    modifier = Modifier.testTag("quest_today_coins"),
                )
            }
        }
    }
}

@Composable
private fun DayRing(done: Int, total: Int) {
    val ink = MaterialTheme.colorScheme.onPrimary
    Box(Modifier.size(80.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(80.dp)) {
            val stroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2
            val arc = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(ink.copy(alpha = 0.22f), -90f, 360f, false, topLeft, arc, style = stroke)
            if (total > 0 && done > 0) {
                drawArc(ink, -90f, 360f * done.coerceAtMost(total) / total, false, topLeft, arc, style = stroke)
            }
        }
        // Hidden from TalkBack and repeated in the scalable title, so it keeps a fixed size that fits the ring.
        val ringText = with(LocalDensity.current) { 22.dp.toSp() }
        Text(text = "$done/$total", style = MaterialTheme.typography.titleLarge, fontSize = ringText, color = ink)
    }
}
