package io.github.tavantuan24.asalife.asahome.life

/**
 * Review round N (game 7.7): the project's finish moment and Asa's side project after it, story
 * memories that name the option the player really picked, seasonal arcs.
 *
 * Like round G-M, only constants and nested types of the other content objects are used at init.
 */
object AsaHomeLifeRoundN {
    /** P2 8: on open, the work slots of up to this many missed days are credited (the slot log keeps 7). */
    const val CREDIT_BACK_DAYS = 6

    // ---------------------------------------------------------------- P1 3: the finish moment
    /** How Asa performs a finished project: [act] is the engine's staging (sing / hang / wrap / bloom). */
    data class Finish(val act: String, val emote: String, val line: String, val lineEn: String)
    val FINISH = mapOf(
        "song" to Finish("sing", "note", "Bạn nghe nè, Asa hát trọn bài lần đầu tiên!", "Listen, Asa sings the whole song for the first time!"),
        "cranes" to Finish("hang", "sparkle", "Asa treo dây hạc lên rồi, gió thổi là hạc bay.", "Asa hangs the crane string up; they fly when the breeze comes."),
        // review round O P3 8: the seasonal projects, held up to the camera
        "kite" to Finish("show", "sparkle", "Asa giơ con diều lên cho bạn xem, chờ gió là bay!", "Asa holds the kite up for you: it just needs wind!"),
        "lantern" to Finish("show", "sparkle", "Đèn ông sao sáng rồi, Asa xách đèn cho bạn xem nè!", "The star lantern is lit; Asa shows it to you!"),
        "card" to Finish("show", "heart", "Asa mở tấm thiệp ra cho bạn: \"Tặng bạn của Asa\"!", "Asa opens the card for you: \"For my friend\"!"),
        "scarf" to Finish("wrap", "heart", "Asa quàng thử chiếc khăn, ấm ơi là ấm!", "Asa tries the scarf on: so warm!"),
        "window_garden" to Finish("bloom", "sparkle", "Asa tưới lần cuối, cả vườn nhỏ nở hoa rồi!", "One last watering, and the little garden is in bloom!"),
    )
    fun finish(id: String): Finish = FINISH[id] ?: Finish("bloom", "sparkle", "Xong rồi nè!", "All done!")

    /** The keepsake [id] of [pj]'s chain (the first, the variant or the third). */
    fun keepsakeOf(pj: AsaHomeLifeRoundJ.Project, id: String): AsaHomeLifeContent.Keepsake? =
        AsaHomeLifeRoundM.projectChain(pj).firstOrNull { it.id == id }

    /** After the month's project is done Asa keeps busy with a small side project (no points, no stages). */
    data class Side(val id: String, val prop: String, val pose: String, val emote: String, val status: String, val statusEn: String, val line: String, val lineEn: String)
    val SIDES = listOf(
        Side("sketch", "table", "sit", "sparkle", "Asa đang vẽ phác thảo", "Asa is sketching", "Asa vẽ lại góc phòng mình, bạn thấy giống không?", "Asa sketches a corner of the room; does it look right?"),
        Side("bookmarks", "table", "sit", "heart", "Asa đang làm kẹp sách", "Asa is making bookmarks", "Asa ép lá khô làm kẹp sách, mỗi cuốn một chiếc.", "Asa presses dry leaves into bookmarks, one for every book."),
        Side("tidy_shelf", "bookshelf", "read", "sparkle", "Asa đang xếp lại kệ sách", "Asa is tidying the shelf", "Asa xếp sách theo màu, kệ trông như cầu vồng.", "Asa sorts the books by colour; the shelf looks like a rainbow."),
        Side("letters", "table", "sit", "heart", "Asa đang viết thư", "Asa is writing letters", "Asa viết thư cho cô hàng xóm, nét chữ tròn tròn.", "Asa writes to the neighbour, in her round handwriting."),
    )
    fun sideFor(month: String): Side {
        val y = month.substringBefore('-').toIntOrNull() ?: 0
        val m = month.substringAfter('-').toIntOrNull() ?: 1
        return SIDES[(y * 12 + m).mod(SIDES.size)]
    }

    // ---------------------------------------------------------------- P2 4: memories of the real pick
    /** story id -> [option 0, option 1] memory lines (vi to en), each naming what was picked. */
    val CROSS_MEMORY: Map<String, List<Pair<String, String>>> = mapOf(
        "teapot" to listOf("Asa nhớ hôm bạn bảo tìm ấm trà bên cửa sổ trước, và bạn đoán đúng." to "Asa remembers you said to look for the teapot by the window first, and you were right.",
            "Asa nhớ hôm bạn bảo tìm trong bếp, nhờ vậy mới thấy hũ trà nhài của bà." to "Asa remembers you said to look in the kitchen, and that's how she found Grandma's jasmine tea."),
        "musicbox" to listOf("Asa nhớ đêm bạn đi cùng Asa theo tiếng nhạc." to "Asa remembers the night you followed the music with her.",
            "Asa nhớ lần bạn bảo đợi tới sáng mới nghe tiếng nhạc." to "Asa remembers you said to wait for morning to hear the music."),
        "garden" to listOf("Asa nhớ cái tên Bé Mầm bạn đặt cho mầm cây." to "Asa remembers you named the sprout Little Bud.",
            "Asa nhớ cái tên Hạt Đậu bạn đặt cho mầm cây." to "Asa remembers you named the sprout Little Bean."),
        "letters" to listOf("Asa nhớ bạn bảo viết thư trả lời ngay hôm đó." to "Asa remembers you told her to write back right away.",
            "Asa nhớ bạn bảo chờ thêm một lá thư rồi hãy viết." to "Asa remembers you told her to wait for one more letter."),
        "lantern" to listOf("Asa nhớ ngôi sao bạn chọn vẽ lên đèn lồng." to "Asa remembers the star you picked for the lantern.",
            "Asa nhớ bông hoa bạn chọn vẽ lên đèn lồng." to "Asa remembers the flower you picked for the lantern."),
        "scarf" to listOf("Asa nhớ bạn chọn tua rua cho chiếc khăn." to "Asa remembers you picked tassels for the scarf.",
            "Asa nhớ bạn chọn để chiếc khăn trơn." to "Asa remembers you wanted the scarf plain."),
        "cake" to listOf("Asa nhớ bạn chọn phủ kem cho chiếc bánh." to "Asa remembers you picked cream for the cake.",
            "Asa nhớ bạn chọn rắc đường lên chiếc bánh." to "Asa remembers you picked sugar for the cake."),
        "stars" to listOf("Asa nhớ chòm sao hình chú thỏ bạn chọn." to "Asa remembers the rabbit-shaped constellation you picked.",
            "Asa nhớ chòm sao hình ấm trà bạn chọn." to "Asa remembers the teapot-shaped constellation you picked."),
    )
    /** The memory of [storyId]'s pick [option] (null = no line: never a generic one). */
    fun crossMemory(storyId: String, option: Int, english: Boolean = false): String? =
        CROSS_MEMORY[storyId]?.getOrNull(option)?.let { if (english) it.second else it.first }

    // ---------------------------------------------------------------- P2 5: arcs by season
    /** 0 spring, 1 summer, 2 autumn, 3 winter (AsaHomeLifeRoundK.season); absent = all year. */
    val ARC_SEASONS: Map<String, Set<Int>> = mapOf(
        "arc_rain_letter" to setOf(0, 1),
        "arc_window_bird" to setOf(0, 1),
        "arc_moon_cake" to setOf(2),
        "arc_snow_globe" to setOf(3),
        "arc_kite" to setOf(0, 1),
        "arc_pressed_flower" to setOf(0, 1, 2),
        "arc_lantern" to setOf(2, 3),
    )
    fun arcSeasons(id: String): Set<Int> = ARC_SEASONS[id] ?: setOf(0, 1, 2, 3)
    fun inSeason(id: String, season: Int): Boolean = season in arcSeasons(id)
}
