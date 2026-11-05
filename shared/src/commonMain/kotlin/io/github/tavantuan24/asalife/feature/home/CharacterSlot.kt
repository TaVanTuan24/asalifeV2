package io.github.tavantuan24.asalife.feature.home

import androidx.compose.runtime.Composable

/**
 * Home chooses the sprite stage or the platform Live2D slot. The slot is a
 * composable supplied by the Android container. This function adds no layout
 * node of its own.
 */
@Composable
fun CharacterSlot(
    useLive2d: Boolean,
    sprite: @Composable () -> Unit,
    live2d: @Composable () -> Unit,
) {
    if (useLive2d) live2d() else sprite()
}
