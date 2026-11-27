package io.github.tavantuan24.asalife.asahome.life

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
}
