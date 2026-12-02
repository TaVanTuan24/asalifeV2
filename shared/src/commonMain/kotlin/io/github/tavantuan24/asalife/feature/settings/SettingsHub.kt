package io.github.tavantuan24.asalife.feature.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.AsaClay
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.art.AsaSpritePreview

/** Cài đặt is a short list of categories; each opens its own page with the controls. */
enum class SettingsPage { HUB, PERSONALITY, VOICE, CHARACTER, LOOK, SCHEDULE, LOCK, DATA, ABOUT }

internal enum class HubIcon { SPARK, VOICE, CHARACTER, LOOK, CALENDAR, LOCK, SHIELD, INFO }

private val CardShape = RoundedCornerShape(24.dp)

/** "Asa gọi bạn là …": the name, and the way into the profile. */
@Composable
internal fun SettingsProfileCard(caption: String, name: String, more: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val showAsa = LocalDensity.current.fontScale < 1.5f
    Row(
        Modifier
            .fillMaxWidth()
            .clayLip(AsaClay.lipFor(scheme.primary), CardShape)
            .clip(CardShape)
            .background(scheme.primary)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("settings_profile"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showAsa) {
            Box(
                Modifier.size(60.dp).clip(CircleShape).background(scheme.primaryContainer).clearAndSetSemantics { },
                contentAlignment = Alignment.BottomCenter,
            ) {
                AsaSpritePreview(resourceName = "chibi_default_idle_6f_384", modifier = Modifier.size(76.dp).padding(top = 10.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(caption, style = MaterialTheme.typography.labelLarge, color = scheme.onPrimary)
            Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = scheme.onPrimary)
            Text(more, style = MaterialTheme.typography.bodyMedium, color = scheme.onPrimary)
        }
        Chevron(scheme.onPrimary)
    }
}

/** A titled card of category rows. */
@Composable
internal fun SettingsHubGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp).semantics { heading() },
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surface),
            content = content,
        )
    }
}

/** One category: icon, name, what it is set to now, and a chevron; the whole row opens the page. */
@Composable
internal fun SettingsHubRow(
    icon: HubIcon,
    title: String,
    summary: String,
    tag: String,
    first: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val (tint, ink) = iconColors(icon)
    if (!first) HorizontalDivider(Modifier.padding(start = 62.dp), color = scheme.outlineVariant.copy(alpha = 0.5f))
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(tint, RoundedCornerShape(12.dp)).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
            Glyph(icon, ink)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onSurface)
            if (summary.isNotBlank()) {
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        Chevron(scheme.onSurfaceVariant)
    }
}

@Composable
private fun iconColors(icon: HubIcon): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val colors = AsaDesign.colors
    return when (icon) {
        HubIcon.SPARK, HubIcon.VOICE, HubIcon.CHARACTER -> scheme.primaryContainer to scheme.onPrimaryContainer
        HubIcon.LOOK -> colors.info.container to colors.info.onContainer
        HubIcon.CALENDAR, HubIcon.LOCK -> colors.success.container to colors.success.onContainer
        HubIcon.SHIELD -> colors.warning.container to colors.warning.onContainer
        HubIcon.INFO -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
}

@Composable
private fun Chevron(color: Color) {
    Canvas(Modifier.size(18.dp).clearAndSetSemantics { }) {
        val s = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(Path().apply { moveTo(size.width * 0.38f, size.height * 0.2f); lineTo(size.width * 0.68f, size.height * 0.5f); lineTo(size.width * 0.38f, size.height * 0.8f) }, color, style = s)
    }
}

@Composable
private fun Glyph(icon: HubIcon, ink: Color) {
    Canvas(Modifier.size(20.dp)) {
        val u = size.width / 24f
        val s = Stroke(width = 2 * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            HubIcon.SPARK -> path(ink, s) { moveTo(12 * u, 3 * u); lineTo(14 * u, 10 * u); lineTo(21 * u, 12 * u); lineTo(14 * u, 14 * u); lineTo(12 * u, 21 * u); lineTo(10 * u, 14 * u); lineTo(3 * u, 12 * u); lineTo(10 * u, 10 * u); close() }
            HubIcon.VOICE -> {
                path(ink, s) { moveTo(4 * u, 9 * u); lineTo(8 * u, 9 * u); lineTo(13 * u, 5 * u); lineTo(13 * u, 19 * u); lineTo(8 * u, 15 * u); lineTo(4 * u, 15 * u); close() }
                path(ink, s) { moveTo(17 * u, 9 * u); quadraticTo(19.5f * u, 12 * u, 17 * u, 15 * u) }
            }
            HubIcon.CHARACTER -> {
                drawCircle(ink, 4 * u, Offset(12 * u, 8 * u), style = s)
                path(ink, s) { moveTo(5 * u, 20 * u); quadraticTo(12 * u, 11 * u, 19 * u, 20 * u) }
            }
            HubIcon.LOOK -> {
                drawCircle(ink, 8 * u, Offset(12 * u, 12 * u), style = s)
                drawArc(ink, -90f, 180f, true, Offset(4 * u, 4 * u), Size(16 * u, 16 * u))
            }
            HubIcon.CALENDAR -> {
                drawRoundRect(ink, Offset(4 * u, 6 * u), Size(16 * u, 14 * u), androidx.compose.ui.geometry.CornerRadius(3 * u), style = s)
                drawLine(ink, Offset(4 * u, 11 * u), Offset(20 * u, 11 * u), 2 * u)
                drawLine(ink, Offset(9 * u, 3.5f * u), Offset(9 * u, 7 * u), 2 * u, StrokeCap.Round)
                drawLine(ink, Offset(15 * u, 3.5f * u), Offset(15 * u, 7 * u), 2 * u, StrokeCap.Round)
            }
            HubIcon.LOCK -> {
                drawRoundRect(ink, Offset(5 * u, 11 * u), Size(14 * u, 10 * u), androidx.compose.ui.geometry.CornerRadius(2.5f * u), style = s)
                path(ink, s) { moveTo(8 * u, 11 * u); lineTo(8 * u, 8 * u); quadraticTo(8 * u, 4 * u, 12 * u, 4 * u); quadraticTo(16 * u, 4 * u, 16 * u, 8 * u); lineTo(16 * u, 11 * u) }
            }
            HubIcon.SHIELD -> path(ink, s) { moveTo(12 * u, 3 * u); lineTo(19 * u, 6 * u); lineTo(19 * u, 11 * u); quadraticTo(19 * u, 17 * u, 12 * u, 21 * u); quadraticTo(5 * u, 17 * u, 5 * u, 11 * u); lineTo(5 * u, 6 * u); close() }
            HubIcon.INFO -> {
                drawCircle(ink, 9 * u, Offset(12 * u, 12 * u), style = s)
                drawLine(ink, Offset(12 * u, 11 * u), Offset(12 * u, 16.5f * u), 2 * u, StrokeCap.Round)
                drawCircle(ink, 1.2f * u, Offset(12 * u, 7.8f * u))
            }
        }
    }
}

private fun DrawScope.path(color: Color, stroke: Stroke, build: Path.() -> Unit) = drawPath(Path().apply(build), color, style = stroke)
