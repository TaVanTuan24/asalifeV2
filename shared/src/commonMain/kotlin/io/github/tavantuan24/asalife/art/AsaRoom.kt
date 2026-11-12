package io.github.tavantuan24.asalife.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.decor_image_description
import io.github.tavantuan24.asalife.resources.room_description
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun AsaRoom(
    decorationAssetKey: String?,
    modifier: Modifier = Modifier,
    decorations: List<EquippedDecoration> = emptyList(),
    content: @Composable () -> Unit,
) {
    val resolved = decorations.ifEmpty {
        val key = AssetCatalog.resolveDecorationKey(decorationAssetKey)
        val slot = AssetCatalog.roomSlotForAsset(key)
        if (key != null && slot != null) {
            listOf(EquippedDecoration(slot, key, key, key))
        } else {
            emptyList()
        }
    }
    var widthPx by remember { mutableStateOf(0) }
    var heightPx by remember { mutableStateOf(0) }
    val roomDescription = stringResource(Res.string.room_description)
    var room by remember { mutableStateOf(SpriteImageCache.peek("room_bedroom_empty")) }
    if (room == null && spriteLoadsBlockForTests()) {
        room = runBlocking { SpriteImageCache.load("room_bedroom_empty") }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (room == null) room = SpriteImageCache.load("room_bedroom_empty")
    }
    Box(
        modifier
            .clipToBounds()
            .onSizeChanged {
                widthPx = it.width
                heightPx = it.height
            }
            .semantics { contentDescription = roomDescription },
    ) {
        val bitmap = room
        Canvas(Modifier.fillMaxSize()) {
            val image = bitmap ?: return@Canvas
            val scale = RoomLayout.scale(size.width, size.height, RoomScaleMode.CROP)
            val drawnW = RoomLayout.CANVAS_WIDTH * scale
            val drawnH = RoomLayout.CANVAS_HEIGHT * scale
            val left = ((size.width - drawnW) / 2f).roundToInt()
            val top = ((size.height - drawnH) / 2f).roundToInt()
            drawImage(
                image = image,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(drawnW.roundToInt().coerceAtLeast(1), drawnH.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.None,
            )
        }
        if (widthPx > 0 && heightPx > 0) {
            val density = LocalDensity.current
            RoomLayout.drawOrder(resolved.map { it.slot }).forEach { slot ->
                val decor = resolved.first { it.slot == slot }
                val place = RoomLayout.place(slot, widthPx.toFloat(), heightPx.toFloat(), RoomScaleMode.CROP)
                val resource = AssetCatalog.resourceName(AssetCatalog.itemArtworkFor(decor.assetKey))
                if (resource != null) {
                    val widthDp = with(density) { place.width.toDp() }
                    Image(
                        painter = painterResource(artDrawable(resource)),
                        contentDescription = stringResource(Res.string.decor_image_description, decor.name),
                        modifier = Modifier
                            .requiredSize(widthDp)
                            .offset {
                                IntOffset(
                                    (place.centerX - place.width / 2f).roundToInt(),
                                    (place.bottomY - place.width).roundToInt(),
                                )
                            },
                    )
                }
            }
        }
        // Dark themes dim the room but not Asa, so the screen is gentler before sleep.
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = ROOM_DARK_SCRIM)).testTag("room_dark_scrim"))
        }
        Box(Modifier.fillMaxSize()) {
            content()
        }
    }
}

private const val ROOM_DARK_SCRIM = 0.32f
