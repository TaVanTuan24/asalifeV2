package io.github.tavantuan24.asalife.asahome.life

import kotlinx.datetime.LocalDate

/**
 * Review round K (game 7.5): Asa's project is her own (a point per work slot, care is a bonus, a
 * status line, a world prop per stage), longevity (cycle 3+ epilogue pools, titles by real elapsed
 * time, a 4th project, 6 furniture sets), guest play depth (rounds + a streak, a payoff per play
 * level), plausible menus and behaviour riddles, the Tết tray / page, the cook day count.
 *
 * Like round G-J, only constants and nested types of the other content objects are used at init.
 */
object AsaHomeLifeRoundK {

    // ---------------------------------------------------------------- 1-2. the project is Asa's own
    /** One point per work slot (WORK_HOURS) per day from Asa herself; player care adds this many a day. */
    const val CARE_BONUS_PER_DAY = 1
    /** Points to reach stage 1..5. Review round L: Kotlin credits today's passed slots on open, so a
     *  once-a-day player (an evening visit: 2-3 slots + the care bonus, 3-4 points) finishes in about
     *  20-25 days (66 points; AsaHomeReviewRoundLTest pins the pace). */
    val STAGE_AT = listOf(0, 16, 36, 58, 80)   // round M: 20 days at 4 a day (3 slots, yesterday's missed ones too, + care)
    fun stageOf(points: Int): Int = STAGE_AT.count { points >= it }
    fun slotKey(date: String, hour: Int) = "$date|$hour"

    /** What the status strip says while a project runs (instead of "Asa đang nghỉ ngơi"). */
    private val STATUS = mapOf(
        "window_garden" to ("Asa đang chăm vườn nhỏ bên cửa sổ" to "Asa is tending her window garden"),
        "scarf" to ("Asa đang đan khăn len" to "Asa is knitting a scarf"),
        "song" to ("Asa đang viết bài hát" to "Asa is writing a song"),
        "cranes" to ("Asa đang gấp hạc giấy" to "Asa is folding paper cranes"),
    )
    fun status(id: String): String = STATUS[id]?.first ?: "Asa đang làm dự án nhỏ"
    fun statusEn(id: String): String = STATUS[id]?.second ?: "Asa is on her little project"

    /** Project 4 (from 2027-01 the rotation is 4 long; earlier months keep the round-J rotation of 3). */
    val CRANES = AsaHomeLifeRoundJ.Project("cranes", "Gấp hạc giấy", "Folding paper cranes",
        listOf("Chọn giấy", "Con hạc đầu tiên", "Mười con hạc", "Xâu thành chuỗi", "Chuỗi hạc hoàn thành"),
        listOf("Picking paper", "The first crane", "Ten cranes", "Stringing them", "A finished string"),
        AsaHomeLifeContent.Keepsake("proj_cranes", "Chuỗi hạc giấy của Asa", "Asa's string of cranes", "Cùng Asa gấp xong một chuỗi hạc giấy", "Asa's paper crane project"),
        "Chuỗi hạc giấy xong rồi! Asa treo nó bên cửa sổ, mỗi con hạc là một điều ước cho bạn.",
        listOf("Asa chọn được xấp giấy màu pastel rồi nè.", "Con hạc đầu tiên! Cánh hơi lệch nhưng vẫn bay được trong tưởng tượng.", "Mười con hạc xếp hàng trên kệ, như một đàn nhỏ.", "Asa xâu chúng thành chuỗi, chỉ còn vài con nữa thôi."),
        "bookshelf", "read", "sparkle")

    // ---------------------------------------------------------------- 3. longevity: epilogues
    /** "Ít hôm sau" / "N tuần sau" / "N tháng sau" / "Một năm sau" / "N năm sau" from the days since the story ended. */
    fun elapsedTitle(days: Int): String = when {
        days < 14 -> "Ít hôm sau"
        days < 60 -> "${days / 7} tuần sau"
        days < 365 -> "${days / 30} tháng sau"
        days < 730 -> "Một năm sau"
        else -> "${days / 365} năm sau"
    }
    fun elapsedTitleEn(days: Int): String = when {
        days < 14 -> "A few days later"
        days < 60 -> "${days / 7} weeks later"
        days < 365 -> "${days / 30} months later"
        days < 730 -> "A year later"
        else -> "${days / 365} years later"
    }
    /** The epilogue's subject ("ấm trà của bà") from its round-J title "Một năm sau: ấm trà của bà". */
    fun subject(title: String): String = title.substringAfter(": ", title)
    fun season(d: LocalDate): Int = when (d.monthNumber) { 3, 4, 5 -> 0; 6, 7, 8 -> 1; 9, 10, 11 -> 2; else -> 3 }
    /** Cycle 3+: a seasonal line, a line about the guest that came most, and a closing, drawn by cycle. */
    val SEASON_LINES = listOf(
        listOf("Xuân này cửa sổ mở toang, gió mang mùi hoa bưởi vào tận bàn.", "Mưa xuân lất phất, Asa ngồi sát bên bạn mà kể.", "Sáng xuân có tiếng chim ríu rít ngay bậu cửa."),
        listOf("Trưa hè nắng vàng như mật, Asa kéo rèm xuống một nửa.", "Tối hè có tiếng ve, Asa bật quạt nhỏ rồi kể tiếp.", "Một cơn mưa rào mùa hạ vừa tạnh, mái nhà còn nhỏ giọt."),
        listOf("Thu về, lá ngoài vườn chuyển màu vàng cam.", "Chiều thu se se lạnh, Asa pha thêm một ấm trà.", "Trăng thu tròn vành vạnh treo ngay trên mái nhà."),
        listOf("Đông này lạnh hơn, Asa quấn chăn ngồi cạnh lò sưởi nhỏ.", "Đêm đông dài, đèn bàn vàng ấm cả căn phòng.", "Sáng đông sương mờ, cửa kính phủ một lớp hơi nước."),
    )
    val GUEST_LINES = mapOf(
        "cat" to listOf("Bé mèo cuộn tròn trên đùi Asa nghe kể từ đầu tới cuối.", "Bé mèo vờn đuôi mình rồi nằm xuống nghe tiếp."),
        "rabbit" to listOf("Bé thỏ ngồi vểnh tai, thỉnh thoảng lại gật gù.", "Bé thỏ nhảy lên ghế, ngồi sát bên Asa."),
        "bird" to listOf("Bạn chim đậu trên bậu cửa, hót theo những đoạn vui.", "Bạn chim nghiêng đầu như muốn hỏi chuyện tiếp theo."),
        "puppy" to listOf("Cún con nằm dưới chân, đuôi đập nhẹ xuống sàn.", "Cún con tha dép Asa tới, đòi nghe thêm một đoạn."),
        "hamster" to listOf("Bé hamster ôm hạt ngồi nghe, má phồng to.", "Bé hamster ngủ quên ngay giữa chuyện."),
        "squirrel" to listOf("Bé sóc ngồi trên kệ sách, đuôi xù rủ xuống.", "Bé sóc giấu một hạt dẻ vào túi áo Asa."),
    )
    val CLOSES = listOf(
        "Asa gập sổ lại, mỉm cười thật lâu.", "Asa nói chuyện cũ kể lại vẫn thấy ấm như lần đầu.", "Kể xong, Asa rót cho bạn thêm một tách trà.",
        "Asa đánh dấu trang này, để lần sau đọc tiếp.", "Asa thì thầm: may mà có bạn nghe Asa kể.", "Asa tắt đèn bàn, chỉ để lại ngọn đèn ngủ.",
        "Asa nói mỗi lần kể lại là một lần nhớ thêm một chi tiết.", "Asa ôm gối, kể nốt câu cuối thật nhỏ.",
    )
    /** The text of a cycle-[cycle] epilogue (cycle 1 = round J's own + cross + close). */
    fun epilogueCycleText(base: String, cycle: Int, date: LocalDate, guest: String?): String {
        if (cycle < 2) return base
        val n = cycle - 2
        val parts = mutableListOf(base.substringBeforeLast(". ", base).let { if (it == base) it else "$it." })
        parts += SEASON_LINES[season(date)][n.mod(3)]
        guest?.let { g -> GUEST_LINES[g]?.let { parts += it[(n / 3).mod(it.size)] } }
        parts += CLOSES[n.mod(CLOSES.size)]
        return parts.joinToString(" ")
    }

    // ---------------------------------------------------------------- 3. longevity: furniture sets
    val SETS_MORE = listOf(
        AsaHomeLifeRoundJ.FurnitureSet("kitchen", "Góc bếp nhỏ", "Little kitchen", listOf("kitchen_stove", "kitchen_sink", "coffee_machine", "stool_bar_mint")),
        AsaHomeLifeRoundJ.FurnitureSet("green", "Góc cây xanh", "Green corner", listOf("plant_potted", "plant_small_a", "painting_sakura", "rug_rect_mint")),
        AsaHomeLifeRoundJ.FurnitureSet("study", "Góc học bài", "Study corner", listOf("desk_wood", "chair_desk_lavender", "lamp_square_floor", "clock_round")),
    )

    // ---------------------------------------------------------------- 4. guest play depth
    /** Up to this many rounds a visit (inside Kotlin's PLAYS_PER_DAY); a good+ run of all of them is a streak. */
    const val ROUNDS_PER_VISIT = 3
    data class LevelPayoff(val keepsake: AsaHomeLifeContent.Keepsake, val line: String, val lineEn: String)
    /** The first great play at each level (per species) gives that level's payoff once. */
    val LEVEL_PAYOFFS = listOf(
        LevelPayoff(AsaHomeLifeContent.Keepsake("play_lv0", "Quả bóng len đầu tiên", "The first yarn ball", "Chơi giỏi với một bạn nhỏ", "A great play with a little friend"),
            "%s chơi vui quá, Asa giữ lại quả bóng len làm kỷ niệm nha.", "%s had so much fun, Asa keeps the yarn ball as a keepsake."),
        LevelPayoff(AsaHomeLifeContent.Keepsake("play_lv1", "Chiếc chuông bạn chơi", "The playmate bell", "Chơi giỏi khi đã là bạn quen", "A great play as old friends"),
            "%s nhớ cả trò mới rồi! Asa treo chiếc chuông nhỏ lên cửa để mừng.", "%s remembers the new trick! Asa hangs a little bell by the door."),
        LevelPayoff(AsaHomeLifeContent.Keepsake("play_lv2", "Huy hiệu bạn thân", "Best friend badge", "Chơi giỏi khi đã là bạn thân", "A great play as best friends"),
            "%s với Asa giờ là bạn thân thật rồi, có cả huy hiệu luôn nè.", "%s and Asa are best friends now, with a badge and all."),
    )
    val STREAK_KEEPSAKE = AsaHomeLifeContent.Keepsake("play_streak", "Ruy băng ba vòng", "Three-round ribbon", "Chơi giỏi đủ ba vòng trong một lần ghé", "Three good rounds in one visit")
    const val STREAK_LINE = "Ba vòng liền đều giỏi! %s ngồi thở hổn hển mà mắt vẫn sáng rỡ."
    const val STREAK_LINE_EN = "Three good rounds in a row! %s is out of breath but beaming."

    // ---------------------------------------------------------------- 5. treats: plausible menus, behaviour riddles
    val TREATS_MORE = listOf(AsaHomeLifeRoundH.Treat("shrimp", "tôm khô", "dried shrimp"), AsaHomeLifeRoundH.Treat("chicken", "đùi gà luộc", "boiled chicken drumstick"))
    /** What the guest does in the room when [treat] is today's favourite (%s = the guest word); then a softer second clue. */
    val BEHAVIOUR = mapOf(
        "fish" to ("Hôm nay %s cứ ngồi cạnh chậu nước, mắt dõi theo từng gợn sóng." to "Gợi ý nè: %s liếm mép mỗi khi Asa nhắc tới biển."),
        "shrimp" to ("Hôm nay %s cứ đánh hơi về phía hũ đồ khô trên kệ bếp." to "Gợi ý nè: %s thích món nhỏ, cong cong, màu hồng cam."),
        "chicken" to ("Hôm nay %s quanh quẩn bên bếp, ngửi theo mùi nồi luộc." to "Gợi ý nè: %s mê món mềm, nhạt màu, không nêm gì cả."),
        "carrot" to ("Hôm nay %s cứ đào đào góc thảm như tìm thứ gì mọc dưới đất." to "Gợi ý nè: %s nhìn mãi chậu cây có lá xanh rủ xuống."),
        "millet" to ("Hôm nay %s mổ mổ những vụn nhỏ trên sàn, nghiêng đầu tìm thêm." to "Gợi ý nè: %s thích thứ nhỏ li ti, vàng vàng, rắc một nắm là đủ."),
        "bone" to ("Hôm nay %s gặm gặm chân ghế như muốn cắn thứ gì giòn giòn." to "Gợi ý nè: %s cứ nhìn về phía hộp bánh nướng."),
        "seed" to ("Hôm nay %s cứ ngước nhìn bông hoa ngoài cửa sổ, quay theo nắng." to "Gợi ý nè: %s thích bóc vỏ, càng nhiều vỏ càng vui."),
        "acorn" to ("Hôm nay %s lục lọi chậu cây như đang giấu đồ dự trữ." to "Gợi ý nè: %s thích thứ tròn tròn có cái mũ nhỏ."),
    )
    val BEHAVIOUR_EN = mapOf(
        "fish" to "Today %s keeps sitting by the water bowl, watching every ripple.",
        "shrimp" to "Today %s keeps sniffing toward the dried-food jar on the kitchen shelf.",
        "chicken" to "Today %s hangs around the stove, following the smell of boiled chicken drumsticks.",
        "carrot" to "Today %s keeps digging at the rug, as if something grows underneath.",
        "millet" to "Today %s pecks at tiny crumbs on the floor, head tilted for more.",
        "bone" to "Today %s gnaws at the chair leg, wanting something crunchy.",
        "seed" to "Today %s keeps looking at the flower outside, turning with the sun.",
        "acorn" to "Today %s rummages in the plant pot, as if hiding a stash.",
    )

    // ---------------------------------------------------------------- 6. Tết
    val TRAY_KEEPSAKE = AsaHomeLifeContent.Keepsake("tet_tray_full", "Mâm ngũ quả đầy đủ", "A full five-fruit tray", "Bày đủ năm thứ quả trên mâm Tết", "Fill the Tết tray with five fruits")
    /** A full tray by mùng 1 adds this to the lì xì. */
    const val TRAY_LIXI_BONUS = 20L
    const val TRAY_FULL_LINE = "Mâm ngũ quả đủ năm thứ rồi! Sáng mùng một bạn mở lì xì sẽ có thêm quà nha."
    /** The Tết diary page (dated on or after mùng 1) remembers the chapter's choice. */
    val TET_PAGE_ECHO = listOf(
        "Năm đó hai đứa mình đi hái lộc, nhành lộc non vẫn cắm trên bậu cửa sổ.",
        "Năm đó hai đứa mình viết điều ước, mảnh giấy đỏ vẫn nằm dưới mâm ngũ quả.",
    )
    /** Before mùng 1 the event is "Sắp Tết", and none of its lines says Tết is already here. */
    const val TET_SOON_NAME = "Sắp Tết rồi"
    const val TET_SOON_NAME_EN = "Tết is coming"
    fun tetLineOk(line: String): Boolean = !line.startsWith("Tết đến rồi") && !line.contains("năm mới bình an") && !line.startsWith("Lì xì")

    // ---------------------------------------------------------------- 12. the album's guests hint
    const val GUESTS_HINT = "Mèo thích thảm và ghế êm, thỏ thích vườn có từ 3 chậu cây, chim ghé ban ngày khi trời tạnh, cún cần thảm chùi chân và ghế dài, hamster thích kệ sách có sách vào chiều tối, sóc cần cửa sổ và 2 chậu cây."
    const val GUESTS_HINT_EN = "Cats like a rug and a comfy seat, bunnies like 3+ plants, birds come by day when it is dry, puppies need a doormat and a bench, hamsters like a bookshelf with books in the evening, squirrels need a window and 2 plants."
}
