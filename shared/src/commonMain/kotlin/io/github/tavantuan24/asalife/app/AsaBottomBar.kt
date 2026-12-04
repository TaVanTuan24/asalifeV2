package io.github.tavantuan24.asalife.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.tavantuan24.asalife.app.components.AsaMotionSpec
import io.github.tavantuan24.asalife.app.components.rememberMotionOn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.tavantuan24.asalife.app.theme.clayLip
import io.github.tavantuan24.asalife.art.artDrawable
import io.github.tavantuan24.asalife.app.components.CalendarGlyph
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.tab_home
import io.github.tavantuan24.asalife.resources.tab_quests
import io.github.tavantuan24.asalife.resources.wp3_tab_corner
import io.github.tavantuan24.asalife.resources.wp3_tab_schedule
import io.github.tavantuan24.asalife.resources.wp3_tab_selected
import io.github.tavantuan24.asalife.resources.wp3_tab_unselected
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val BarShape = RoundedCornerShape(32.dp)
private val ItemShape = RoundedCornerShape(26.dp)

/** Cozy Clay floating pill bar: it sits in the Scaffold slot, so content never scrolls under it. */
@Composable
fun AsaBottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = wp3TabColors(MaterialTheme.colorScheme)
    val motionOn = rememberMotionOn()
    // Where each tab sits, so the pill can travel from the old tab to the new one.
    val slots = remember { mutableStateMapOf<AppTab, Rect>() }
    val slide = remember { Animatable(1f) }
    var from by remember { mutableStateOf(selected) }
    var shown by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected == shown) return@LaunchedEffect
        from = shown
        shown = selected
        if (motionOn && slots[from] != null && slots[selected] != null) {
            slide.snapTo(0f)
            slide.animateTo(1f, tween(AsaMotionSpec.STANDARD, easing = AsaMotionSpec.Easing))
        }
    }
    // While it travels, one moving pill replaces the tabs' own; at rest each tab draws its own as before.
    val moving = slide.value < 1f
    Box(
        modifier
            .fillMaxWidth()
            .background(colors.backdrop)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clayLip(colors.lip, BarShape)
                .background(colors.bar, BarShape)
                .padding(6.dp)
                .drawBehind {
                    if (!moving) return@drawBehind
                    val a = slots[from] ?: return@drawBehind
                    val b = slots[selected] ?: return@drawBehind
                    val t = slide.value
                    val left = lerp(a.left, b.left, t)
                    val width = lerp(a.width, b.width, t)
                    val pill = Size(width, b.height)
                    val stroke = 2.dp.toPx()
                    translate(left, b.top) {
                        drawOutline(ItemShape.createOutline(pill, layoutDirection, this), colors.indicator)
                        translate(stroke / 2f, stroke / 2f) {
                            val inner = Size(pill.width - stroke, pill.height - stroke)
                            drawOutline(ItemShape.createOutline(inner, layoutDirection, this), colors.border, style = Stroke(stroke))
                        }
                    }
                }
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Tab(AppTab.Today, selected, onSelect, moving, motionOn, { tab, r -> slots[tab] = r }, stringResource(Res.string.tab_home), "tab_home", colors) {
                ArtIcon("icon_tab_home_256")
            }
            Tab(AppTab.SmallTasks, selected, onSelect, moving, motionOn, { tab, r -> slots[tab] = r }, stringResource(Res.string.tab_quests), "tab_quests", colors) {
                ArtIcon("icon_tab_quests_256")
            }
            Tab(AppTab.Planner, selected, onSelect, moving, motionOn, { tab, r -> slots[tab] = r }, stringResource(Res.string.wp3_tab_schedule), "tab_schedule", colors) {
                val glyph = if (AppTab.Planner == selected) colors.selectedLabel else colors.unselectedIcon
                CalendarGlyph(glyph, Modifier.size(24.dp))
            }
            Tab(AppTab.Corner, selected, onSelect, moving, motionOn, { tab, r -> slots[tab] = r }, stringResource(Res.string.wp3_tab_corner), "tab_corner", colors) {
                ArtIcon("icon_tab_shop_256")
            }
        }
    }
}

@Composable
private fun RowScope.Tab(
    tab: AppTab,
    selectedTab: AppTab,
    onSelect: (AppTab) -> Unit,
    pillMoving: Boolean,
    motionOn: Boolean,
    onPlaced: (AppTab, Rect) -> Unit,
    label: String,
    testTag: String,
    colors: Wp3TabColors,
    icon: @Composable () -> Unit,
) {
    val selected = tab == selectedTab
    val state = stringResource(if (selected) Res.string.wp3_tab_selected else Res.string.wp3_tab_unselected)
    // The newly chosen icon gives one small hop and lands back at its normal size.
    val hop = remember { Animatable(1f) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(selected) {
        if (selected && settled && motionOn) {
            hop.animateTo(1.18f, tween(AsaMotionSpec.QUICK / 2 + 40, easing = AsaMotionSpec.Easing))
            hop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
        }
        settled = true
    }
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .heightIn(min = 56.dp)
            .onPlaced { onPlaced(tab, Rect(it.positionInParent(), it.size.toSize())) }
            .clip(ItemShape)
            // Selection is shown by the filled pill AND its primary border, not by color alone.
            .then(
                if (selected && !pillMoving) {
                    Modifier.background(colors.indicator, ItemShape).border(2.dp, colors.border, ItemShape)
                } else {
                    Modifier
                },
            )
            .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(tab) })
            .testTag(testTag)
            .semantics { stateDescription = state }
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    scaleX = hop.value
                    scaleY = hop.value
                }
                .then(if (selected) Modifier.testTag("tab_selected_icon") else Modifier),
        ) { icon() }
        Text(
            text = label,
            color = if (selected) colors.selectedLabel else colors.unselectedLabel,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Clip,
        )
    }
}

internal data class Wp3TabColors(
    val backdrop: Color,
    val bar: Color,
    val lip: Color,
    val selectedLabel: Color,
    val unselectedLabel: Color,
    val unselectedIcon: Color,
    val indicator: Color,
    val border: Color,
)

internal fun wp3TabColors(scheme: ColorScheme): Wp3TabColors = Wp3TabColors(
    backdrop = scheme.background,
    bar = scheme.surface.copy(alpha = 1f),
    lip = scheme.primary.copy(alpha = 0.12f),
    selectedLabel = scheme.onPrimaryContainer,
    unselectedLabel = scheme.onSurfaceVariant,
    unselectedIcon = scheme.onSurfaceVariant,
    indicator = scheme.primaryContainer.copy(alpha = 1f),
    border = scheme.primary,
)

@Composable
private fun ArtIcon(name: String) {
    Image(
        painter = painterResource(artDrawable(name)),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
    )
}
