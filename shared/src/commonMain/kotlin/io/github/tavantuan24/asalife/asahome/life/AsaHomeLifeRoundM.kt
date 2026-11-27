package io.github.tavantuan24.asalife.asahome.life

import kotlinx.datetime.LocalDate

/** Review round M (game 7.4): projects that end when done, a third variant, species stickers. */
object AsaHomeLifeRoundM {
    /** P1 2: an unfinished project carries on for up to this many months (no lost progress). */
    const val CARRY_MONTHS = 3

    /** P3 9: the third time (and later) a project comes round its finish gives a third keepsake. */
    val PROJECT_THIRD = mapOf(
        "window_garden" to AsaHomeLifeContent.Keepsake("proj_window_garden_3", "Chậu hoa thứ ba, tím oải hương", "Third flower pot, lavender", "Làm vườn nhỏ cùng Asa lần thứ ba", "Asa's window garden, a third time"),
        "scarf" to AsaHomeLifeContent.Keepsake("proj_scarf_3", "Khăn len thứ ba, kẻ sọc", "Third scarf, striped", "Đan chiếc khăn thứ ba cùng Asa", "Asa's third scarf"),
        "song" to AsaHomeLifeContent.Keepsake("proj_song_3", "Bản nhạc thứ ba, song ca", "Third song, a duet", "Viết bài hát thứ ba cùng Asa", "Asa's third song"),
        "cranes" to AsaHomeLifeContent.Keepsake("proj_cranes_3", "Dây hạc giấy thứ ba, ánh vàng", "Third crane string, gold", "Gấp dây hạc thứ ba cùng Asa", "Asa's third crane string"),
    )

    /** The keepsakes a project's finishes give, in order: the first, the variant, the third. */
    fun projectChain(pj: AsaHomeLifeRoundJ.Project): List<AsaHomeLifeContent.Keepsake> =
        listOfNotNull(pj.keepsake, AsaHomeLifeRoundL.PROJECT_VARIANTS[pj.id], PROJECT_THIRD[pj.id])

    /** The first of the chain not on the shelf yet (the third again once all are owned). */
    fun projectKeepsake(pj: AsaHomeLifeRoundJ.Project, owned: Set<String>): String =
        projectChain(pj).firstOrNull { it.id !in owned }?.id ?: projectChain(pj).last().id

    /** P3 9: a species' own sticker when its level payoff's keepsake is already on the shelf
     *  (a later species no longer gets only a line). */
    val SPECIES_STICKERS: List<AsaHomeLifeContent.Keepsake> = listOf("cat" to "mèo", "rabbit" to "thỏ", "bird" to "chim", "puppy" to "cún", "hamster" to "hamster", "squirrel" to "sóc").map { (k, vi) ->
        AsaHomeLifeContent.Keepsake("sticker_$k", "Nhãn dán bé $vi", "${k.replaceFirstChar { it.uppercase() }} sticker", "Chơi vui với bé $vi tới cấp mới", "A play level with the $k")
    }
    fun sticker(kind: String): String = "sticker_$kind"

    val KEEPSAKES: List<AsaHomeLifeContent.Keepsake> get() = PROJECT_THIRD.values.toList() + SPECIES_STICKERS

    // ---------------------------------------------------------------- P2 8: long-term story
    /** The year line of a cycle 3+ epilogue: which year in the house it is (year 2 never reads like year 1). */
    val YEAR_LINES = listOf(
        "Năm đầu tiên ở căn nhà này, cái gì cũng còn mới tinh." to "The first year in this house, everything still new.",
        "Đã sang năm thứ hai, Asa thuộc từng tiếng cót két của sàn gỗ." to "The second year now; Asa knows every creak of the floorboards.",
        "Năm thứ ba rồi, cây ngoài cửa sổ đã cao quá bậu cửa." to "The third year; the tree outside has grown past the sill.",
        "Bao nhiêu năm trôi qua, căn phòng vẫn giữ mùi trà quen thuộc." to "So many years on, the room still smells of the same tea.",
    )
    /** A cross-story memory: what the player chose in ANOTHER story (option 0 / 1), recalled in this one. */
    val CROSS_MEMORY = listOf(
        listOf("Asa nhớ lần bạn chọn ở lại nhà hôm ấy, và mỉm cười." to "Asa remembers the day you chose to stay in, and smiles.",
            "Asa nhớ lần bạn rủ đi dạo dưới mưa, chân còn lấm bùn." to "Asa remembers the rainy walk you picked, muddy shoes and all."),
        listOf("Chuyện cũ nhắc Asa nhớ món quà nhỏ bạn chọn tặng." to "The old story brings back the little gift you chose.",
            "Chuyện cũ nhắc Asa nhớ bức thư bạn bảo Asa viết." to "The old story brings back the letter you told Asa to write."),
    )
    fun yearIndex(firstDone: LocalDate?, d: LocalDate): Int =
        if (firstDone == null) 0 else ((d.toEpochDays() - firstDone.toEpochDays()) / 365).toInt().coerceIn(0, YEAR_LINES.size - 1)

    /** Cycle 3+: the round K text + the year line + a cross-story memory (from the flags), its slot
     *  order shifting by year so the same season reads differently in year 2. */
    fun epilogueText(kText: String, cycle: Int, year: Int, crossPick: Int, crossSlot: Int, english: Boolean = false): String {
        if (cycle < 2) return kText
        val y = YEAR_LINES[year.coerceIn(0, YEAR_LINES.size - 1)].let { if (english) it.second else it.first }
        val parts = mutableListOf(y, kText)
        if (crossPick in 0..1) CROSS_MEMORY[crossSlot.mod(CROSS_MEMORY.size)][crossPick].let { parts.add(1 + (year % 2), if (english) it.second else it.first) }
        return parts.joinToString(" ")
    }

    /** More short arcs (with round L's 6: 12, three a season), told in a per-year order. */
    val ARCS_MORE = listOf(
        AsaHomeLifeRoundL.Arc("arc_music_box", "Hộp nhạc lên dây", "The wound-up music box", listOf(
            AsaHomeLifeRoundL.ArcChapter("Im lặng", "Silent", "Hộp nhạc trên kệ lâu rồi không kêu nữa. Asa lắc nhẹ, nghe lạch cạch bên trong.", "The music box on the shelf has been silent for ages. Asa shakes it and hears a rattle."),
            AsaHomeLifeRoundL.ArcChapter("Chiếc lò xo", "The spring", "Một chiếc lò xo bé tí bị lệch. Asa dùng nhíp chỉnh lại, tay run run.", "A tiny spring has slipped. Asa nudges it back with tweezers, hands trembling."),
            AsaHomeLifeRoundL.ArcChapter("Giai điệu", "The tune", "Hộp nhạc lại hát bài ru ngày xưa. Asa ngồi nghe hết, rồi lên dây thêm lần nữa.", "The box sings the old lullaby again. Asa listens to the end, then winds it once more."),
        )),
        AsaHomeLifeRoundL.Arc("arc_moon_cake", "Chiếc bánh trung thu", "The mooncake", listOf(
            AsaHomeLifeRoundL.ArcChapter("Khuôn gỗ", "The wooden mould", "Asa tìm thấy chiếc khuôn bánh bằng gỗ, hoa văn đã mòn.", "Asa finds a wooden mooncake mould, its pattern worn smooth."),
            AsaHomeLifeRoundL.ArcChapter("Bánh méo", "A lopsided cake", "Chiếc bánh đầu tiên méo xệch. Asa vẫn cắt làm đôi, phần bạn miếng to hơn.", "The first cake comes out lopsided. Asa cuts it in two anyway, the bigger half for you."),
        )),
        AsaHomeLifeRoundL.Arc("arc_snow_globe", "Quả cầu tuyết", "The snow globe", listOf(
            AsaHomeLifeRoundL.ArcChapter("Vết nứt", "A crack", "Quả cầu tuyết có một vết nứt nhỏ, nước rỉ ra từng giọt.", "The snow globe has a hairline crack, water seeping out drop by drop."),
            AsaHomeLifeRoundL.ArcChapter("Keo trong", "Clear glue", "Asa bôi keo thật mỏng rồi chờ cả đêm. Sáng ra tuyết lại rơi trong quả cầu.", "Asa paints on a thin line of glue and waits all night. By morning the snow falls again."),
        )),
        AsaHomeLifeRoundL.Arc("arc_kite", "Con diều giấy", "The paper kite", listOf(
            AsaHomeLifeRoundL.ArcChapter("Khung tre", "Bamboo frame", "Asa vót hai thanh tre, buộc chéo thành khung diều.", "Asa whittles two bamboo sticks and ties them into a kite frame."),
            AsaHomeLifeRoundL.ArcChapter("Gió chiều", "The evening wind", "Diều bay cao qua hàng rào. Asa nói nó chở theo một điều ước của bạn.", "The kite climbs over the fence. Asa says it carries one of your wishes."),
        )),
        AsaHomeLifeRoundL.Arc("arc_pressed_flower", "Bông hoa ép", "The pressed flower", listOf(
            AsaHomeLifeRoundL.ArcChapter("Giữa trang sách", "Between the pages", "Một bông hoa ép rơi ra từ cuốn sách cũ, màu đã phai thành tím nhạt.", "A pressed flower falls from an old book, faded to a pale violet."),
            AsaHomeLifeRoundL.ArcChapter("Khung nhỏ", "A little frame", "Asa lồng nó vào khung kính nhỏ, treo cạnh cửa sổ nơi có nắng.", "Asa sets it in a small glass frame by the sunny window."),
        )),
        AsaHomeLifeRoundL.Arc("arc_lantern", "Chiếc đèn lồng", "The lantern", listOf(
            AsaHomeLifeRoundL.ArcChapter("Giấy đỏ", "Red paper", "Asa cắt giấy đỏ theo mẫu đèn lồng bà dạy hồi nhỏ.", "Asa cuts red paper the way her grandmother taught her, long ago."),
            AsaHomeLifeRoundL.ArcChapter("Ánh nến", "Candlelight", "Đèn treo ở hiên, ánh nến lung linh. Bé mèo ngồi ngước nhìn mãi.", "The lantern hangs on the porch, the candle flickering. The kitty sits gazing up at it."),
        )),
    )
    val ALL_ARCS: List<AsaHomeLifeRoundL.Arc> get() = AsaHomeLifeRoundL.ARCS + ARCS_MORE
    fun arc(id: String): AsaHomeLifeRoundL.Arc? = ALL_ARCS.firstOrNull { it.id == id }
    /** The arcs in this year's order: never-told ones first, then a rotation by the year (and season). */
    fun arcOrder(year: Int, season: Int, told: Set<String>): List<AsaHomeLifeRoundL.Arc> {
        val all = ALL_ARCS
        val k = (year * 5 + season * 3).mod(all.size)
        val rot = all.drop(k) + all.take(k)
        return rot.filter { it.id !in told } + rot.filter { it.id in told }
    }
}
