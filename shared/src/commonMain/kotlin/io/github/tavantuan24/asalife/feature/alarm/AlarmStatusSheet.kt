package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.app.theme.AsaDesign
import io.github.tavantuan24.asalife.platform.AlarmPermissionSnapshot
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.alarms_status
import io.github.tavantuan24.asalife.resources.status_battery_off
import io.github.tavantuan24.asalife.resources.status_battery_off_sub
import io.github.tavantuan24.asalife.resources.status_battery_on
import io.github.tavantuan24.asalife.resources.status_battery_on_sub
import io.github.tavantuan24.asalife.resources.status_bell_ok
import io.github.tavantuan24.asalife.resources.status_bell_todo
import io.github.tavantuan24.asalife.resources.status_exact_off
import io.github.tavantuan24.asalife.resources.status_exact_off_sub
import io.github.tavantuan24.asalife.resources.status_exact_on
import io.github.tavantuan24.asalife.resources.status_exact_on_sub
import io.github.tavantuan24.asalife.resources.status_fix
import io.github.tavantuan24.asalife.resources.status_lock_off
import io.github.tavantuan24.asalife.resources.status_lock_off_sub
import io.github.tavantuan24.asalife.resources.status_lock_on
import io.github.tavantuan24.asalife.resources.status_lock_on_sub
import io.github.tavantuan24.asalife.resources.status_notif_off
import io.github.tavantuan24.asalife.resources.status_notif_off_sub
import io.github.tavantuan24.asalife.resources.status_notif_on
import io.github.tavantuan24.asalife.resources.status_notif_on_sub
import io.github.tavantuan24.asalife.resources.status_ready
import io.github.tavantuan24.asalife.resources.status_todo
import io.github.tavantuan24.asalife.resources.status_turn_on
import io.github.tavantuan24.asalife.resources.status_view
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Settings the alarm needs that are not on yet; each one is a row with its own fix in the sheet. */
internal fun alarmStatusTodo(p: AlarmPermissionSnapshot): Int =
    listOf(p.exactGranted, p.notificationsEnabled, p.fullScreenIntentAllowed, p.batteryUnrestricted).count { !it }

/**
 * The bell beside the planner chips. Shown on the alarm list only; a dot means something needs a look,
 * red when the alarm would not ring at all. It opens the status sheet.
 */
@Composable
fun AlarmStatusButton(container: AppContainer) {
    val viewModel = rememberAlarmsViewModel(container) ?: return
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.supported || state.page != AlarmPage.LIST) return
    var open by rememberSaveable { mutableStateOf(false) }
    val permissions = state.permissions
    val todo = alarmStatusTodo(permissions)
    val silent = alarmCapability(permissions) == AlarmCapability.SILENT
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(Res.string.alarms_status)
    val summary = if (todo > 0) stringResource(Res.string.status_bell_todo, todo.toString()) else stringResource(Res.string.status_bell_ok)
    Box(Modifier.testTag("alarm_status")) {
        Surface(
            onClick = { open = true },
            shape = CircleShape,
            color = AsaDesign.colors.surfaceRaised,
            modifier = Modifier
                .size(48.dp)
                .semantics {
                    contentDescription = label
                    stateDescription = summary
                }
                .testTag("alarm_status_toggle"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                BellGlyph(scheme.onSurface)
            }
        }
        if (todo > 0) {
            val dot = if (silent) AsaDesign.colors.error.foreground else AsaDesign.colors.warning.foreground
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 9.dp)
                    .size(12.dp)
                    .background(dot, CircleShape)
                    .clearAndSetSemantics { },
            )
        }
    }
    if (open) {
        val close = { open = false }
        AlarmSheetDialog(close) { modifier, bottomInset ->
            AlarmStatusSheet(
                permissions = permissions,
                onClose = close,
                onExact = { open = false; viewModel.openExactConsent() },
                onNotifications = { open = false; viewModel.openNotificationSettings() },
                onFullScreen = { open = false; viewModel.openFullScreenConsent() },
                onBattery = { open = false; viewModel.openBatterySettings() },
                modifier = modifier,
                bottomInset = bottomInset,
            )
        }
    }
}

@Composable
fun AlarmStatusSheet(
    permissions: AlarmPermissionSnapshot,
    onClose: () -> Unit,
    onExact: () -> Unit,
    onNotifications: () -> Unit,
    onFullScreen: () -> Unit,
    onBattery: () -> Unit,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val todo = alarmStatusTodo(permissions)
    AlarmSheet(onClose, modifier, bottomInset, scrollTag = "alarm_status_sheet") {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(Res.string.alarms_status),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = scheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    if (todo > 0) stringResource(Res.string.status_todo, todo.toString()) else stringResource(Res.string.status_ready),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                )
            }
            SheetCloseButton(onClose, tag = "alarm_status_close")
        }
        Column {
            StatusRow(
                ok = permissions.exactGranted,
                title = if (permissions.exactGranted) Res.string.status_exact_on else Res.string.status_exact_off,
                sub = if (permissions.exactGranted) Res.string.status_exact_on_sub else Res.string.status_exact_off_sub,
                action = Res.string.status_turn_on,
                tag = "open_exact_consent",
                onClick = onExact,
            )
            StatusRow(
                ok = permissions.notificationsEnabled,
                title = if (permissions.notificationsEnabled) Res.string.status_notif_on else Res.string.status_notif_off,
                sub = if (permissions.notificationsEnabled) Res.string.status_notif_on_sub else Res.string.status_notif_off_sub,
                action = Res.string.status_turn_on,
                tag = "alarm_notifications_action",
                onClick = onNotifications,
            )
            StatusRow(
                ok = permissions.fullScreenIntentAllowed,
                title = if (permissions.fullScreenIntentAllowed) Res.string.status_lock_on else Res.string.status_lock_off,
                sub = if (permissions.fullScreenIntentAllowed) Res.string.status_lock_on_sub else Res.string.status_lock_off_sub,
                action = Res.string.status_turn_on,
                tag = "open_fullscreen_consent",
                onClick = onFullScreen,
            )
            StatusRow(
                ok = permissions.batteryUnrestricted,
                title = if (permissions.batteryUnrestricted) Res.string.status_battery_on else Res.string.status_battery_off,
                sub = if (permissions.batteryUnrestricted) Res.string.status_battery_on_sub else Res.string.status_battery_off_sub,
                action = Res.string.status_fix,
                tag = "alarm_battery_action",
                onClick = onBattery,
            )
        }
    }
}

@Composable
private fun StatusRow(
    ok: Boolean,
    title: StringResource,
    sub: StringResource,
    action: StringResource,
    tag: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val status = if (ok) AsaDesign.colors.success else AsaDesign.colors.warning
    val titleText = stringResource(title)
    // A setting that is on can still be opened, quietly; one that is off gets the filled button.
    val actionText = stringResource(if (ok) Res.string.status_view else action)
    val largeText = LocalDensity.current.fontScale >= 1.5f
    HorizontalDivider(color = scheme.outlineVariant)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(status.container, CircleShape), contentAlignment = Alignment.Center) {
            StatusGlyph(ok, status.onContainer)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(titleText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = scheme.onSurface)
            Text(stringResource(sub), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            if (largeText) ActionPill(actionText, titleText, ok, tag, onClick, Modifier.padding(top = 6.dp))
        }
        if (!largeText) ActionPill(actionText, titleText, ok, tag, onClick)
    }
}

@Composable
private fun ActionPill(label: String, about: String, ok: Boolean, tag: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (ok) AsaDesign.colors.surfaceRaised else scheme.primary,
        contentColor = if (ok) scheme.onSurface else scheme.onPrimary,
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 64.dp)
            .semantics { contentDescription = "$label: $about" }
            .testTag(tag),
    ) {
        Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun StatusGlyph(ok: Boolean, ink: Color) {
    Canvas(Modifier.size(18.dp)) {
        val w = size.width
        val stroke = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (ok) {
            drawPath(
                Path().apply {
                    moveTo(w * 0.2f, w * 0.52f)
                    lineTo(w * 0.42f, w * 0.72f)
                    lineTo(w * 0.8f, w * 0.3f)
                },
                ink,
                style = stroke,
            )
        } else {
            drawLine(ink, Offset(w / 2, w * 0.2f), Offset(w / 2, w * 0.56f), stroke.width, StrokeCap.Round)
            drawLine(ink, Offset(w / 2, w * 0.8f), Offset(w / 2, w * 0.81f), stroke.width, StrokeCap.Round)
        }
    }
}

@Composable
private fun BellGlyph(ink: Color) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val stroke = Stroke(width = 2 * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(
            Path().apply {
                moveTo(6 * u, 16 * u)
                lineTo(6 * u, 11 * u)
                cubicTo(6 * u, 7.7f * u, 8.7f * u, 5 * u, 12 * u, 5 * u)
                cubicTo(15.3f * u, 5 * u, 18 * u, 7.7f * u, 18 * u, 11 * u)
                lineTo(18 * u, 16 * u)
                lineTo(19.5f * u, 18 * u)
                lineTo(4.5f * u, 18 * u)
                close()
            },
            ink,
            style = stroke,
        )
        drawLine(ink, Offset(10.5f * u, 21 * u), Offset(13.5f * u, 21 * u), 2 * u, StrokeCap.Round)
    }
}
