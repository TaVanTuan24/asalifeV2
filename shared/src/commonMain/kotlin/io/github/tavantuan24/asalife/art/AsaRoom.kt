package io.github.tavantuan24.asalife.art

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import io.github.tavantuan24.asalife.domain.model.EquippedDecoration
import io.github.tavantuan24.asalife.resources.Res
import io.github.tavantuan24.asalife.resources.decor_image_description
import io.github.tavantuan24.asalife.resources.room_description
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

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
    Box(
        modifier
            .clipToBounds()
            .onSizeChanged {
                widthPx = it.width
                heightPx = it.height
            }
            .semantics { contentDescription = roomDescription },
    ) {
        Image(
            painter = painterResource(artDrawable("room_bedroom_empty")),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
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
        Box(Modifier.fillMaxSize()) {
            content()
        }
    }
}
