package io.github.tavantuan24.asalife.domain.model

enum class RoomSlot(
    val canvasX: Float,
    val canvasY: Float,
    val widthPx: Float,
) {
    LAMP(412f, 696f, 108f),
    VASE(478f, 696f, 62f),
    // On the desk, right of the chair and clear of the curtain hem.
    NOTEBOOK(820f, 652f, 56f),
    PILLOW(190f, 722f, 150f),
    TEDDY(790f, 467f, 92f),
    ;

    companion object {
        fun fromStored(value: String): RoomSlot? = entries.firstOrNull { it.name == value }
    }
}

data class EquippedDecoration(
    val slot: RoomSlot,
    val itemId: String,
    val name: String,
    val assetKey: String,
)
