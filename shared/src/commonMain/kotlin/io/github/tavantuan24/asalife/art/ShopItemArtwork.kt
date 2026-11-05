package io.github.tavantuan24.asalife.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource

@Composable
fun ShopItemArtwork(
    assetKey: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    expand: Boolean = false,
) {
    val artwork = AssetCatalog.itemArtworkFor(assetKey)
    val semantics = if (contentDescription == null) {
        Modifier.clearAndSetSemantics { }
    } else {
        Modifier.semantics { this.contentDescription = contentDescription }
    }
    val tagged = (if (expand) modifier else modifier.size(72.dp))
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        .then(semantics)
    val resource = when (artwork) {
        ItemArtwork.PAJAMA -> "chibi_pajama_idle_6f_384"
        ItemArtwork.OFFICE -> "chibi_office_idle_6f_384"
        else -> AssetCatalog.resourceName(artwork)
    }
    if (resource == null) {
        Canvas(tagged) {
            drawCircle(Color(0xFFD7CCC8), size.minDimension * 0.28f)
        }
        return
    }
    if (artwork == ItemArtwork.PAJAMA || artwork == ItemArtwork.OFFICE) {
        AsaSpritePreview(resourceName = resource, modifier = tagged)
        return
    }
    Image(
        painter = painterResource(artDrawable(resource)),
        contentDescription = null,
        modifier = tagged,
        contentScale = ContentScale.Fit,
    )
}
