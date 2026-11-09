package io.github.tavantuan24.asalife.fixtures

import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.rules.ActivityScenarioRule
import io.github.tavantuan24.asalife.MainActivity
import io.github.tavantuan24.asalife.app.components.AsaCard
import io.github.tavantuan24.asalife.app.components.AsaChoiceChip
import io.github.tavantuan24.asalife.app.components.AsaChipSelection
import io.github.tavantuan24.asalife.app.components.AsaEmptyState
import io.github.tavantuan24.asalife.app.components.AsaErrorState
import io.github.tavantuan24.asalife.app.components.AsaIconButton
import io.github.tavantuan24.asalife.app.components.AsaMessageTone
import io.github.tavantuan24.asalife.app.components.AsaPrimaryButton
import io.github.tavantuan24.asalife.app.components.AsaSecondaryButton
import io.github.tavantuan24.asalife.app.components.AsaStatusMessage
import io.github.tavantuan24.asalife.app.components.AsaTextButton
import io.github.tavantuan24.asalife.app.theme.AsaSpacing
import io.github.tavantuan24.asalife.app.theme.AsaV2Theme
import io.github.tavantuan24.asalife.art.artDrawable
import java.util.Locale
import org.jetbrains.compose.resources.painterResource
import org.robolectric.RuntimeEnvironment

internal enum class Wp1SamplePage { Typography, Controls, Status, Empty, Error }

internal data class Wp1Viewport(val widthDp: Int, val heightDp: Int)

internal val Wp1Compact = Wp1Viewport(360, 640)
internal val Wp1Wide = Wp1Viewport(411, 891)

internal const val Wp1Specimen = "Tiếng Việt · Ắ ằ ộ ễ ự Đ đ"
internal const val Wp1NfcName = "Nguyễn Thảo Uyên"
internal const val Wp1DecomposedName = "Nguye\u0302\u0303n Tha\u0309o Uye\u0302n"
internal const val Wp1MixedLine = "Lịch học · Design review 08:30"
internal const val Wp1PrimaryLabel = "Lưu thay đổi cho ngày hôm nay"
internal const val Wp1Failure = "Chưa lưu được. Thử lại nhé."

@Composable
internal fun Wp1DesignSystemSample(
    page: Wp1SamplePage,
    modifier: Modifier = Modifier,
) {
    when (page) {
        Wp1SamplePage.Typography -> TypographyPage(modifier)
        Wp1SamplePage.Controls -> ControlsPage(modifier)
        Wp1SamplePage.Status -> StatusPage(modifier)
        Wp1SamplePage.Empty -> EmptyPage(modifier)
        Wp1SamplePage.Error -> ErrorPage(modifier)
    }
}

internal fun AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>.showWp1Sample(
    viewport: Wp1Viewport,
    dark: Boolean,
    fontScale: Float,
    page: Wp1SamplePage,
    useSystemFont: Boolean = false,
) {
    Locale.setDefault(Locale.forLanguageTag("vi-VN"))
    val night = if (dark) "-night" else ""
    RuntimeEnvironment.setQualifiers(
        "w" + viewport.widthDp + "dp-h" + viewport.heightDp + "dp" + night + "-mdpi",
    )
    RuntimeEnvironment.setFontScale(fontScale)
    activity.setContent {
        AsaV2Theme(darkTheme = dark, useSystemFont = useSystemFont) {
            Surface(
                modifier = Modifier.size(viewport.widthDp.dp, viewport.heightDp.dp).testTag("wp1_sample"),
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground,
            ) {
                key(page, dark, fontScale, useSystemFont) {
                    Wp1DesignSystemSample(page)
                }
            }
        }
    }
    waitForIdle()
}

@Composable
private fun TypographyPage(modifier: Modifier) {
    SampleScroll(modifier) {
        Text("Mẫu chữ", modifier = Modifier.testTag("wp1_top"), style = MaterialTheme.typography.labelLarge)
        Text("07:00", style = MaterialTheme.typography.displayLarge)
        Text("Hôm nay", style = MaterialTheme.typography.headlineLarge)
        Text("Việc nhỏ", style = MaterialTheme.typography.headlineSmall)
        Text("Thẻ việc", style = MaterialTheme.typography.titleMedium)
        Text("Nhãn gọn", style = MaterialTheme.typography.titleSmall)
        Text("Mình ở đây, cùng bạn nhé.", style = MaterialTheme.typography.bodyLarge)
        Text("Bạn có thể thay đổi sau.", style = MaterialTheme.typography.bodyMedium)
        Text("Ghi chú ngắn", style = MaterialTheme.typography.bodySmall)
        Text(Wp1Specimen, style = MaterialTheme.typography.bodyLarge)
        Text(Wp1Specimen, style = MaterialTheme.typography.titleSmall)
        Text(Wp1Specimen, style = MaterialTheme.typography.titleMedium)
        Text(Wp1NfcName, style = MaterialTheme.typography.bodyLarge)
        Text(Wp1DecomposedName, style = MaterialTheme.typography.bodyLarge)
        Text(Wp1MixedLine, style = MaterialTheme.typography.bodyLarge)
        Text("Hết mẫu chữ", modifier = Modifier.testTag("wp1_bottom"), style = MaterialTheme.typography.labelLarge)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlsPage(modifier: Modifier) {
    SampleScroll(modifier) {
        Text("Điều khiển", modifier = Modifier.testTag("wp1_top"), style = MaterialTheme.typography.labelLarge)
        AsaPrimaryButton(Wp1PrimaryLabel, onClick = {}, modifier = Modifier.fillMaxWidth())
        AsaSecondaryButton("Để sau", onClick = {}, modifier = Modifier.fillMaxWidth())
        AsaTextButton("Đóng", onClick = {})
        AsaIconButton(contentDescription = "Đóng bảng mẫu", onClick = {}) {
            CloseGlyph()
        }
        AsaPrimaryButton("Tạm khóa", onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
            maxItemsInEachRow = 2,
        ) {
            listOf("Tất cả", "Trang phục", "Đồ ăn", "Trang trí").forEach { label ->
                AsaChoiceChip(label = label, selected = label == "Tất cả", onClick = {})
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(AsaSpacing.xs),
        ) {
            listOf("Thứ Hai", "Thứ Ba").forEach { label ->
                AsaChoiceChip(
                    label = label,
                    selected = label == "Thứ Hai",
                    onClick = {},
                    selection = AsaChipSelection.Multiple,
                )
            }
        }
        AsaCard(Modifier.fillMaxWidth()) {
            Text("Một thẻ trung tính.", style = MaterialTheme.typography.bodyLarge)
        }
        AsaPrimaryButton(
            label = Wp1PrimaryLabel,
            onClick = {},
            loading = true,
            modifier = Modifier.fillMaxWidth().testTag("wp1_bottom"),
        )
    }
}

@Composable
private fun StatusPage(modifier: Modifier) {
    SampleScroll(modifier) {
        AsaStatusMessage("Đã lưu thay đổi.", AsaMessageTone.Success)
        AsaStatusMessage("Một số tính năng đang bị giới hạn.", AsaMessageTone.Warning)
        AsaStatusMessage(Wp1Failure, AsaMessageTone.Error)
        AsaStatusMessage("Bạn có thể thay đổi sau.", AsaMessageTone.Info)
    }
}

@Composable
private fun EmptyPage(modifier: Modifier) {
    SampleScroll(modifier) {
        AsaEmptyState(
            title = "Chưa có nội dung",
            body = "Mình bắt đầu từ một việc nhỏ nhé?",
            illustration = painterResource(artDrawable("icon_asa_coin_256")),
            actionLabel = "Thêm việc đầu tiên",
            onAction = {},
        )
    }
}

@Composable
private fun ErrorPage(modifier: Modifier) {
    SampleScroll(modifier) {
        AsaErrorState(message = Wp1Failure, onRetry = {})
    }
}

@Composable
private fun SampleScroll(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = remember { ScrollState(0) }
    Column(
        modifier.fillMaxSize().padding(AsaSpacing.md).verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(AsaSpacing.sm),
        content = content,
    )
}

@Composable
private fun CloseGlyph() {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(24.dp)) {
        drawLine(color, Offset(size.width * 0.28f, size.height * 0.28f), Offset(size.width * 0.72f, size.height * 0.72f), 4f, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.72f, size.height * 0.28f), Offset(size.width * 0.28f, size.height * 0.72f), 4f, StrokeCap.Round)
    }
}
