package io.github.tavantuan24.asalife.asahome.life

/**
 * Review round L (game 7.6): Kotlin credits Asa's project by itself (today's passed work slots on
 * open / sync, with a "while you were away" line), a once-a-day pace of about 20-25 days, frozen
 * epilogues + short arcs, per-species play keepsakes, distinct riddle clues, the cook step.
 *
 * Like round G-K, only constants and nested types of the other content objects are used at init.
 */
object AsaHomeLifeRoundL {

    // ---------------------------------------------------------------- 1. the project while you were away
    /** "Lúc bạn vắng, Asa …" per project (%d = slots credited). */
    private val AWAY = mapOf(
        "window_garden" to ("Lúc bạn vắng, Asa đã chăm vườn nhỏ bên cửa sổ %d lần, mầm non lên thêm rồi." to "While you were away Asa tended her window garden %d times; new sprouts are up."),
        "scarf" to ("Lúc bạn vắng, Asa đã đan thêm %d đoạn khăn len." to "While you were away Asa knitted %d more rows of the scarf."),
        "song" to ("Lúc bạn vắng, Asa đã viết thêm %d đoạn cho bài hát." to "While you were away Asa wrote %d more bits of her song."),
        "cranes" to ("Lúc bạn vắng, Asa đã gấp thêm %d mẻ hạc giấy." to "While you were away Asa folded %d more batches of paper cranes."),
    )
    fun awayLine(id: String, n: Int): String = (AWAY[id]?.first ?: "Lúc bạn vắng, Asa đã làm dự án nhỏ %d lần.").replace("%d", n.toString())
    /** Review round N P3 10: the English line in the singular for one slot ("1 more row", "once"). */
    private val AWAY_EN_ONE = mapOf(
        "window_garden" to "While you were away Asa tended her window garden once; a new sprout is up.",
        "scarf" to "While you were away Asa knitted one more row of the scarf.",
        "song" to "While you were away Asa wrote one more bit of her song.",
        "cranes" to "While you were away Asa folded one more batch of paper cranes.",
    )
    fun awayLineEn(id: String, n: Int): String =
        if (n == 1) AWAY_EN_ONE[id] ?: "While you were away Asa worked on her project once."
        else (AWAY[id]?.second ?: "While you were away Asa worked on her project %d times.").replace("%d", n.toString())

    // ---------------------------------------------------------------- 2. epilogues: once a season, frozen, short arcs
    /** "2027-0" (spring) ... a story opens at most once per season from cycle 3 on. */
    fun seasonKey(d: kotlinx.datetime.LocalDate): String {
        val se = AsaHomeLifeRoundK.season(d)
        // winter = Dec of year Y + Jan / Feb of Y+1, one key
        val y = if (d.monthNumber <= 2) d.year - 1 else d.year
        return "$y-$se"
    }
    data class ArcChapter(val title: String, val titleEn: String, val text: String, val textEn: String)
    data class Arc(val id: String, val name: String, val nameEn: String, val chapters: List<ArcChapter>)
    /** Short side arcs (2-3 chapters) for the weeks when every story already had its turn this season. */
    val ARCS = listOf(
        Arc("arc_lost_key", "Chiếc chìa khoá nhỏ", "The little key", listOf(
            ArcChapter("Tìm thấy", "Found", "Asa lau kệ sách thì rơi ra một chiếc chìa khoá bằng đồng, nhỏ xíu. Asa không nhớ nó mở cái gì.", "Dusting the bookshelf, Asa finds a tiny brass key. She can't remember what it opens."),
            ArcChapter("Thử từng ổ", "Trying the locks", "Asa thử ngăn bàn, hộp nhạc, cả cái rương cũ dưới gầm giường. Không vừa ổ nào hết.", "Asa tries the desk drawer, the music box, even the old chest under the bed. Nothing fits."),
            ArcChapter("Cuốn nhật ký", "The diary", "Cuối cùng nó mở cuốn nhật ký có khoá của Asa hồi nhỏ. Trang đầu ghi: mong sau này có một căn nhà ấm và một người bạn.", "At last it opens Asa's childhood diary. The first page says: one day, a warm home and a friend."),
        )),
        Arc("arc_rain_letter", "Lá thư ngày mưa", "A rainy-day letter", listOf(
            ArcChapter("Phong bì ướt", "A damp envelope", "Một lá thư không đề tên người gửi kẹt ở khe cửa, mép giấy hơi ướt mưa.", "A letter with no sender is stuck in the door, its edge damp with rain."),
            ArcChapter("Người hàng xóm", "The neighbour", "Hoá ra là cô hàng xóm gửi lời cảm ơn vì Asa từng tưới giúp chậu lan. Asa cười cả buổi chiều.", "It's the neighbour, thanking Asa for watering her orchid once. Asa smiles all afternoon."),
        )),
        Arc("arc_star_jar", "Hũ sao giấy", "The paper-star jar", listOf(
            ArcChapter("Ngôi sao đầu", "The first star", "Asa gấp một ngôi sao giấy mỗi khi có chuyện vui, thả vào chiếc hũ thuỷ tinh trên bàn.", "Asa folds a paper star for every happy moment and drops it in the glass jar on her desk."),
            ArcChapter("Đầy một nửa", "Half full", "Hũ đã đầy một nửa. Asa đếm lại, nhiều ngôi sao có tên bạn trên đó.", "The jar is half full. Counting them, Asa finds your name on many of the stars."),
        )),
        Arc("arc_old_photo", "Tấm ảnh cũ", "An old photo", listOf(
            ArcChapter("Sau khung tranh", "Behind the frame", "Treo lại bức tranh, Asa thấy một tấm ảnh cũ kẹp phía sau: căn phòng này, nhưng trống trơn.", "Rehanging a picture, Asa finds an old photo behind it: this very room, but empty."),
            ArcChapter("Bây giờ", "Now", "Asa chụp lại đúng góc đó. Giờ có thảm, có cây, có ghế êm, có cả bạn nữa.", "Asa takes a photo from the same spot. Now there's a rug, plants, a soft seat, and you."),
        )),
        Arc("arc_recipe_card", "Tấm thiệp công thức", "The recipe card", listOf(
            ArcChapter("Nét chữ của bà", "Grandma's hand", "Trong hộp bánh có một tấm thiệp công thức viết tay, thiếu mất dòng cuối.", "In the biscuit tin there's a handwritten recipe card, its last line missing."),
            ArcChapter("Thử đoán", "Guessing", "Asa thử thêm mật ong, rồi thêm quế. Lần thứ ba thì bánh thơm đúng như trong trí nhớ.", "Asa tries honey, then cinnamon. The third batch smells just like she remembers."),
            ArcChapter("Dòng cuối", "The last line", "Asa tự viết dòng cuối: \"nướng cho người mình thương\". Rồi cất tấm thiệp lại vào hộp.", "Asa writes the last line herself: \"bake it for someone you love\", and tucks the card back in."),
        )),
        Arc("arc_window_bird", "Tổ chim bên cửa", "The nest by the window", listOf(
            ArcChapter("Cành khô", "Twigs", "Có ai đó tha từng cành khô lên mái hiên ngay trên cửa sổ.", "Someone is carrying twigs, one by one, to the eave above the window."),
            ArcChapter("Ba quả trứng", "Three eggs", "Asa kiễng chân nhìn: một cái tổ tròn với ba quả trứng xanh nhạt. Asa dặn cả nhà đi nhẹ chân.", "On tiptoe Asa sees a round nest with three pale blue eggs. She asks everyone to walk softly."),
        )),
    )

    // ---------------------------------------------------------------- P2 5 riddles / P3 9 menus
    /** P3 9: plausible treats for a rabbit (greens, fruit) and a small bird (berries, not acorns). */
    val TREATS_MORE = listOf(
        AsaHomeLifeRoundH.Treat("lettuce", "rau xà lách", "lettuce"),
        AsaHomeLifeRoundH.Treat("berry", "quả mọng", "berries"),
    )
    /**
     * P2 5: three DIFFERENT texts per favourite, none naming it and none pointing at furniture the
     * room may not have (only the guest itself, the floor and the offered treats on it):
     * [CLUE] = the first clue (what the guest does, said as it sniffs), [CLUE2] = the second, softer
     * one (about the food; said after a wrong treat or a while without one, when the guest finally
     * leans toward its favourite). The album's hint is [HINT] (no clue at all, only "watch it").
     */
    val CLUE = mapOf(
        "fish" to "Hôm nay %s cứ liếm chân rồi khịt khịt, như ngửi thấy mùi biển.",
        "shrimp" to "Hôm nay %s cứ vờn đuôi mình, như đang bắt thứ gì cong cong nhỏ xíu.",
        "chicken" to "Hôm nay %s cứ ngẩng mũi lên khịt khịt, như ngửi thấy mùi nồi luộc.",
        "carrot" to "Hôm nay %s cứ đào đào sàn nhà, như tìm thứ gì mọc dưới đất.",
        "lettuce" to "Hôm nay %s cứ nhai nhai khoảng không, như đang gặm thứ gì xanh mát.",
        "berry" to "Hôm nay %s cứ mổ nhẹ vào không khí, như đang hái thứ gì trên bụi cây.",
        "millet" to "Hôm nay %s mổ mổ những vụn nhỏ trên sàn, nghiêng đầu tìm thêm.",
        "bone" to "Hôm nay %s cứ gặm gặm không khí, như muốn cắn thứ gì giòn giòn.",
        "seed" to "Hôm nay %s cứ ngước mặt lên, quay theo vệt nắng trên sàn.",
        "acorn" to "Hôm nay %s cứ đào một cái hố nhỏ, như đang giấu đồ dự trữ.",
    )
    val CLUE_EN = mapOf(
        "fish" to "Today %s keeps licking a paw and sniffing, as if the sea were near.",
        "shrimp" to "Today %s keeps chasing its tail, as if catching something small and curled.",
        "chicken" to "Today %s keeps lifting its nose and sniffing, as if something simmers in a pot.",
        "carrot" to "Today %s keeps digging at the floor, as if something grows underneath.",
        "lettuce" to "Today %s keeps munching at nothing, as if nibbling something green and cool.",
        "berry" to "Today %s keeps pecking at the air, as if picking from a bush.",
        "millet" to "Today %s pecks at tiny crumbs on the floor, head tilted for more.",
        "bone" to "Today %s keeps gnawing at the air, wanting something crunchy.",
        "seed" to "Today %s keeps lifting its face, turning with the patch of sun on the floor.",
        "acorn" to "Today %s keeps digging a little hole, as if hiding a stash.",
    )
    val CLUE2 = mapOf(
        "fish" to "Gợi ý nè: %s mê món có vây và vảy bạc, thân dài thẳng.",   // round M: not the shrimp (no fins, no scales)
        "shrimp" to "Gợi ý nè: %s thích món nhỏ, cong cong, màu hồng cam.",
        "chicken" to "Gợi ý nè: %s mê món mềm, nhạt màu, không nêm gì cả.",
        "carrot" to "Gợi ý nè: %s thích món giòn, dài dài, có chùm lá trên đầu.",
        "lettuce" to "Gợi ý nè: %s thích món lá, giòn và mát, nhiều nước.",
        "berry" to "Gợi ý nè: %s thích quả bé tròn, ngọt, mọng nước.",
        "millet" to "Gợi ý nè: %s thích thứ nhỏ li ti, vàng vàng, rắc một nắm là đủ.",
        "bone" to "Gợi ý nè: %s mê món cứng, gặm lâu thật lâu.",
        "seed" to "Gợi ý nè: %s thích bóc vỏ, càng nhiều vỏ càng vui.",
        "acorn" to "Gợi ý nè: %s thích thứ tròn tròn có cái mũ nhỏ.",
    )
    val CLUE2_EN = mapOf(
        "fish" to "A hint: %s loves something with fins and silver scales, long and straight.",
        "shrimp" to "A hint: %s likes something small, curled and pinkish orange.",
        "chicken" to "A hint: %s loves something soft and pale, with no seasoning at all.",
        "carrot" to "A hint: %s likes something crunchy and long, with leaves on top.",
        "lettuce" to "A hint: %s likes leaves, crisp and cool and juicy.",
        "berry" to "A hint: %s likes small round fruit, sweet and juicy.",
        "millet" to "A hint: %s likes tiny golden grains, a handful is plenty.",
        "bone" to "A hint: %s loves something hard to chew on for a long time.",
        "seed" to "A hint: %s loves cracking shells, the more the merrier.",
        "acorn" to "A hint: %s likes something round with a little cap.",
    )
    const val HINT = "Tuần này %s có món khoái mới. Lần ghé tới, để ý xem %s làm gì nhé."
    const val HINT_EN = "This week %s has a new favourite. Next visit, watch what %s does."

    // ---------------------------------------------------------------- P2 6 / P2 7 / P3 10 / P3 11
    /** P2 6: the level payoff's line when its keepsake is already on the shelf (from another guest). */
    val PAYOFF_AGAIN = listOf(
        "%s chơi vui quá! Quả bóng len thì Asa có rồi, nên Asa ghi lại ngày hôm nay vào sổ nè." to "%s had so much fun! Asa already has the yarn ball, so she writes today down in her notebook.",
        "%s cũng nhớ trò mới rồi! Chuông thì treo sẵn, Asa lắc nhẹ một cái để mừng." to "%s remembers the new trick too! The bell is already up, so Asa rings it once to cheer.",
        "%s với Asa cũng là bạn thân rồi, Asa vẽ thêm một ngôi sao lên huy hiệu." to "%s and Asa are best friends too, Asa draws one more star on the badge.",
    )
    /** P3 10: the second time a project comes round its finish gives its own variant keepsake. */
    val PROJECT_VARIANTS = mapOf(
        "window_garden" to AsaHomeLifeContent.Keepsake("proj_window_garden_2", "Chậu hoa thứ hai, màu vàng nắng", "Second flower pot, sunny yellow", "Làm vườn nhỏ cùng Asa lần nữa", "Asa's window garden, again"),
        "scarf" to AsaHomeLifeContent.Keepsake("proj_scarf_2", "Khăn len thứ hai, màu bạc hà", "Second scarf, mint green", "Đan thêm một chiếc khăn cùng Asa", "Another of Asa's scarves"),
        "song" to AsaHomeLifeContent.Keepsake("proj_song_2", "Bản nhạc thứ hai, có lời", "Second song, with words", "Viết thêm một bài hát cùng Asa", "Another of Asa's songs"),
        "cranes" to AsaHomeLifeContent.Keepsake("proj_cranes_2", "Dây hạc giấy thứ hai, bảy màu", "Second crane string, rainbow", "Gấp thêm một dây hạc cùng Asa", "Asa's cranes, again"),
    )
    val KEEPSAKES: List<AsaHomeLifeContent.Keepsake> get() = PROJECT_VARIANTS.values.toList()
    /** P2 7: the next tea reward's name (the album shows "x/5 → ..."). */
    fun teaRewardName(at: Int, english: Boolean): String = AsaHomeLifeRoundJ.SKILL_KEEPSAKES.getOrNull(if (at == AsaHomeLifeRoundJ.TEA_CARD_AT) 0 else 1)
        ?.let { if (english) it.nameEn else it.name }.orEmpty()
    /** P3 11: one English name per Vietnamese stamp name (same variant index). */
    val STAMP_NAMES_EN = mapOf(
        "kinds" to listOf("Busy house stamp", "Friends from afar stamp"),
        "visits" to listOf("Open door stamp", "Regular guest stamp"),
        "fav" to listOf("Favourite treat stamp", "Clever hands stamp"),
        "tea_perfect" to listOf("Perfect tea stamp", "Jasmine scent stamp"),
        "read_days" to listOf("Reading nook stamp", "Little page stamp"),
        "decorate" to listOf("Pretty room stamp", "Arranged with care stamp"),
        "photo_guests" to listOf("Little moment stamp", "First photo stamp"),
    )
    fun arc(id: String): Arc? = ARCS.firstOrNull { it.id == id }
}
