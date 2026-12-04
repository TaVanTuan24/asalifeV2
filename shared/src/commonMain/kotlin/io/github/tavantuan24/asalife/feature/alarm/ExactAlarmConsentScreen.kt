package io.github.tavantuan24.asalife.feature.alarm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.components.chatSheetDialogProperties
import io.github.tavantuan24.asalife.app.components.rememberChatSheetInsets
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.icon_alarm_256
import io.github.tavantuan24.asalife.resources.wp4_consent_close
import io.github.tavantuan24.asalife.resources.wp4_exact_body
import io.github.tavantuan24.asalife.resources.wp4_exact_limit
import io.github.tavantuan24.asalife.resources.wp4_exact_title
import io.github.tavantuan24.asalife.resources.wp4_inexact
import io.github.tavantuan24.asalife.resources.wp4_open_settings
import io.github.tavantuan24.asalife.resources.wp9_inexact_silent
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** A sheet in its own window, so it also covers the planner chips and the tab bar. */
@Composable
internal fun AlarmSheetDialog(onBack: () -> Unit, content: @Composable (Modifier, Dp) -> Unit) {
    Dialog(onDismissRequest = onBack, properties = chatSheetDialogProperties()) {
        val insets = rememberChatSheetInsets()
        content(Modifier.padding(top = insets.windowTop), insets.contentBottom)
    }
}

/** The exact-alarm consent as a sheet over the screen that asked. */
@Composable
internal fun ExactAlarmConsentDialog(
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
    notificationsEnabled: Boolean,
) {
    AlarmSheetDialog(onBack) { modifier, bottomInset ->
        ExactAlarmConsentScreen(onAllow, onDecline, onBack, modifier, notificationsEnabled, bottomInset)
    }
}

/**
 * A bottom sheet over a dim scrim. A tap on the scrim, Back or the sheet's own close button is the
 * way back; the sheet scrolls when large text makes it taller than the screen.
 */
@Composable
internal fun AlarmSheet(
    onBack: () -> Unit,
    modifier: Modifier,
    bottomInset: Dp,
    scrollTag: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxSize()) {
        // TalkBack reaches the labelled close button instead of this unlabelled area.
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.48f))
                .clickable(interactionSource = null, indication = null, onClick = onBack)
                .clearAndSetSemantics { },
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(scheme.surface)
                .verticalScroll(rememberScrollState())
                .testTag(scrollTag)
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(5.dp)
                    .background(scheme.outlineVariant, CircleShape),
            )
            content()
        }
    }
}

/** The exact-alarm consent sheet; the X, a tap outside or Back is the one way back. */
@Composable
fun ExactAlarmConsentScreen(
    onAllow: () -> Unit,
    onDecline: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    notificationsEnabled: Boolean = true,
    bottomInset: Dp = 0.dp,
) {
    val scheme = MaterialTheme.colorScheme
    AlarmSheet(onBack, modifier, bottomInset, scrollTag = "consent_sheet_scroll") {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                // At large text the icon steps aside so the title keeps its width.
                if (LocalDensity.current.fontScale < 1.5f) {
                    Box(
                        Modifier.size(64.dp).background(scheme.primaryContainer, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(painterResource(Res.drawable.icon_alarm_256), contentDescription = null, modifier = Modifier.size(50.dp))
                    }
                }
                Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(AsaSpacing.xxs)) {
                    Text(
                        text = stringResource(Res.string.wp4_exact_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = scheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(Res.string.wp4_exact_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurfaceVariant,
                    )
                }
                SheetCloseButton(onBack, tag = "consent_back")
            }
            if (notificationsEnabled) {
                AsaStatusMessage(text = stringResource(Res.string.wp4_exact_limit), tone = AsaMessageTone.Warning)
            } else {
                AsaStatusMessage(
                    text = stringResource(Res.string.wp9_inexact_silent),
                    tone = AsaMessageTone.Error,
                    modifier = Modifier.testTag("consent_silent_warning"),
                )
            }
            AsaPrimaryButton(
                label = stringResource(Res.string.wp4_open_settings),
                onClick = onAllow,
                modifier = Modifier.fillMaxWidth().testTag("consent_allow"),
            )
            AsaSecondaryButton(
                label = stringResource(Res.string.wp4_inexact),
                onClick = onDecline,
                modifier = Modifier.fillMaxWidth().testTag("consent_decline"),
            )
    }
}

@Composable
internal fun SheetCloseButton(onClose: () -> Unit, tag: String) {
    val label = stringResource(Res.string.wp4_consent_close)
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClose,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier.size(48.dp).semantics { contentDescription = label }.testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(20.dp)) {
                val w = 2.4.dp.toPx()
                drawLine(ink, Offset.Zero, Offset(size.width, size.height), w, StrokeCap.Round)
                drawLine(ink, Offset(size.width, 0f), Offset(0f, size.height), w, StrokeCap.Round)
            }
        }
    }
}
