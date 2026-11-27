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
    fun awayLineEn(id: String, n: Int): String = (AWAY[id]?.second ?: "While you were away Asa worked on her project %d times.").replace("%d", n.toString())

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
    fun arc(id: String): Arc? = ARCS.firstOrNull { it.id == id }
}
