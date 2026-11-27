package io.github.tavantuan24.asalife.asahome.life

/**
 * Review round 2 (t283u) content: per-story chapter rules, care outcomes and secret diary pages,
 * guest lures and visit milestones, the "Hôm nay Asa đã…" return card, endless season levels after
 * bond level 7, and the no-coin soft wishes. Vietnamese copy, no dashes, no guilt.
 */
object AsaHomeLifeExtras {
    // ---------------------------------------------------------------- weekly story
    const val CHAPTERS_WEEKDAY = 2
    const val CHAPTERS_WEEKEND = 3        // Friday to Sunday

    // ---------------------------------------------------------------- care outcomes
    const val SPECIAL_PCT = 25
    const val SECRET_PCT = 5
    const val PROPOSALS_PER_DAY = 2

    data class Page(val id: String, val title: String, val text: String)

    val SECRET_PAGES = listOf(
        Page("p_tea_secret", "Bí mật của ấm trà", "Asa luôn để dành chiếc tách đẹp nhất cho bạn, kể cả khi bạn chưa ghé."),
        Page("p_cook_secret", "Món canh của mẹ", "Có một món canh Asa chỉ nấu vào ngày mưa. Hôm nay Asa nấu thử cho bạn đó."),
        Page("p_teddy_secret", "Tên của gấu bông", "Gấu bông có tên đó nha. Asa gọi nó là Bánh Mì, vì nó mềm và thơm."),
        Page("p_read_secret", "Trang sách gấp góc", "Asa hay gấp góc những trang có câu làm mình nhớ tới bạn."),
        Page("p_sit_secret", "Chỗ ngồi quen", "Asa thích ngồi cạnh bạn hơn là ngồi giữa sofa. Vậy là đủ rồi."),
        Page("p_night_secret", "Sao trên trần nhà", "Nếu tắt đèn thật lâu, Asa thấy trần nhà có mấy ngôi sao nhỏ."),
        // review r3: the book picked in the read moment chooses the page
        Page("p_read_fairy_secret", "Cô tiên nhỏ", "Hồi bé Asa tin là có một cô tiên sống trong ấm trà. Giờ Asa vẫn hơi tin."),
        Page("p_read_plant_secret", "Chậu cây đầu tiên", "Chậu cây đầu tiên Asa trồng là một nhánh trầu bà xin của hàng xóm. Nó vẫn còn xanh."),
        Page("p_read_poem_secret", "Bài thơ chưa gửi", "Asa từng viết một bài thơ ngắn tặng bạn, nhưng ngại quá nên kẹp vào sách."),
    )

    /** Review r3: the secret page a care unlocks first (book page, night page, then the care's own). */
    fun secretOrder(care: String, choice: String, night: Boolean): List<String> = buildList {
        if (care == "read" && choice.isNotBlank()) add("p_read_${choice}_secret")
        if (night) add("p_night_secret")
        add("p_${care}_secret")
    }

    /** Review r3: a perfect micro-moment (full cup, every stir on the beat, a book picked) adds ~10 points. */
    const val PERFECT_SECRET_BONUS = 3
    const val PERFECT_SPECIAL_BONUS = 7

    /**
     * Rare lines for a special care moment (prewritten, voiced later only if approved). Review r3:
     * 5 or more per care, drawn from a no-repeat bag; "read" has one pool per picked book.
     */
    val SPECIAL_LINES: Map<String, List<String>> = mapOf(
        "tea" to listOf(
            "Ấm này thơm lạ ghê, chắc vì có bạn ngồi cùng.",
            "Trà nhài hôm nay ngọt hậu ghê, bạn uống chậm thôi nha.",
            "Asa rót đầy tách cho bạn trước, tách của Asa để sau.",
            "Hơi trà ấm làm cửa sổ mờ đi một chút, đẹp ghê.",
            "Mỗi lần pha trà cùng bạn, Asa thấy ngày dài ra một chút.",
            "Bạn có nghe tiếng nước reo không? Nghe vui tai lắm.",
        ),
        "cook" to listOf(
            "Ơ, lần này nêm vừa khéo luôn! Bạn nếm thử nè.",
            "Bếp thơm mùi hành phi rồi, bụng Asa reo luôn.",
            "Asa nấu dư một chén, phần bạn đó nha.",
            "Khuấy đều tay thế này là canh trong lắm đó.",
            "Nấu cho người mình thương thì món nào cũng ngon hơn.",
        ),
        "teddy" to listOf(
            "Gấu bông nói nhỏ với Asa là nó thích bạn đó.",
            "Ôm gấu chặt một chút là hết mệt liền.",
            "Bánh Mì hôm nay mềm hơn mọi ngày, chắc nó vui.",
            "Asa với gấu bông đều nhớ bạn, mà Asa nhớ nhiều hơn.",
            "Ôm thế này ấm ghê, bạn cũng thử ôm một cái nha.",
        ),
        "read" to listOf(
            "Đoạn này hay quá, Asa đọc to cho bạn nghe nha.",
            "Asa đánh dấu trang này rồi, lần sau mình đọc tiếp.",
            "Đọc sách cạnh bạn, chữ nào cũng dễ thương.",
            "Câu này làm Asa mỉm cười mãi.",
            "Mình đọc thêm một trang nữa thôi, hứa đó.",
        ),
        "read:fairy" to listOf(
            "Ngày xửa ngày xưa, có một cô bé cũng hay pha trà như Asa.",
            "Nàng tiên trong truyện có đôi cánh màu bạc hà, giống ấm trà của bà.",
            "Truyện cổ tích nào cũng kết thúc có hậu, Asa thích vậy.",
            "Nếu được một điều ước, Asa ước bạn ghé thường xuyên.",
            "Chú cáo trong truyện tinh nghịch ghê, làm Asa cười hoài.",
        ),
        "read:plant" to listOf(
            "Sách nói cây trầu bà thích nắng nhẹ, để Asa dời chậu ra gần cửa.",
            "Lá cây xoay về phía có ánh sáng, giống Asa xoay về phía bạn.",
            "Tưới vừa đủ thôi, cây cũng cần được thở.",
            "Asa mới biết hoa nhài nở vào buổi tối đó.",
            "Mỗi chiếc lá mới là một lời cảm ơn nho nhỏ của cây.",
        ),
        "read:poem" to listOf(
            "Đêm về khẽ khàng, đèn vàng một góc, có bạn bên cạnh là đủ.",
            "Asa thích bài thơ này, đọc lên nghe như tiếng mưa.",
            "Thơ buổi tối đọc chậm mới thấm, bạn ngồi gần lại nha.",
            "Câu cuối bài thơ làm Asa nhớ tới bạn.",
            "Asa chép bài này vào sổ tay rồi.",
        ),
        "sit" to listOf(
            "Ngồi yên thế này, Asa thấy lòng nhẹ tênh.",
            "Không cần nói gì hết, ngồi cạnh nhau là vui rồi.",
            "Bạn nghe tiếng đồng hồ không? Thời gian chậm lại ghê.",
            "Asa dựa vai bạn một chút nha.",
            "Chỗ này ấm nhất nhà, vì có bạn ngồi.",
        ),
    )

    /** Review r3: the special line pool for a care and (for read) the picked book. */
    fun specialPool(care: String, choice: String): List<String> =
        SPECIAL_LINES["$care:$choice"].takeIf { !choice.isBlank() } ?: SPECIAL_LINES[care].orEmpty()

    /** Review r3: book choices of the read moment (engine index 0..2). */
    val BOOKS = listOf("fairy", "plant", "poem")

    // ---------------------------------------------------------------- guests
    val GUEST_MILESTONES = listOf(3, 10, 25)
    /** Review r3: 10 / 15 / 25 xu, so a milestone feels worth a tap. */
    fun milestoneCoins(m: Int): Long = when (m) { 3 -> 10L; 10 -> 15L; else -> 25L }

    data class Lure(val kind: String, val text: String, val textEn: String)

    val LURES = listOf(
        Lure("cat", "Bé mèo thích một tấm thảm mềm và một chỗ ngồi có nệm, ghé cả ban đêm", "The kitty likes a soft rug and a cushioned seat, day or night"),
        Lure("rabbit", "Bé thỏ ghé ban ngày khi trong phòng có từ 3 chậu cây", "The bunny visits by day when the room has 3 or more plants"),
        Lure("bird", "Bạn chim ghé vườn vào ngày nắng", "The bird visits the garden on clear days"),
    )

    private val CUSHION = listOf("sofa_", "armchair_", "bench_cushion", "chair_cushion")

    /** Same rules as the engine's RoomGuests: cat = rug (not a doormat) + cushioned seat, rabbit = 3+ plants. */
    fun luresMet(furnitureIds: List<String>): Set<String> {
        val rug = furnitureIds.any { it.startsWith("rug_") && it != "rug_doormat" }
        val seat = furnitureIds.any { id -> CUSHION.any { id.startsWith(it) } }
        val plants = furnitureIds.count { it.startsWith("plant_") }
        return buildSet {
            if (rug && seat) add("cat")
            if (plants >= 3) add("rabbit")
        }
    }

    private val SEAT = CUSHION + listOf("chair_", "bench_", "stool_")

    /**
     * Review r3: what the room can do, from its placed furniture ids. Daily tasks and the return
     * card only offer things the room supports (no "cook" without a stove).
     */
    fun capabilities(furnitureIds: List<String>): Set<String> = buildSet {
        if (furnitureIds.any { it.contains("stove") }) add("stove")
        if (furnitureIds.any { it.startsWith("teddy") }) add("teddy")
        if (furnitureIds.any { it.startsWith("bookshelf") || it.startsWith("books_") }) add("book")
        if (furnitureIds.any { id -> SEAT.any { id.startsWith(it) } }) add("seat")
        if (furnitureIds.any { it.startsWith("plant_") }) add("plant")
        luresMet(furnitureIds).forEach { add("lure_$it") }
    }

    /** Review r3: guests by time. The cat comes day or night; the bunny only by day (6:00 to 19:59). */
    fun guestPossible(caps: Set<String>, hour: Int): Boolean =
        "lure_cat" in caps || ("lure_rabbit" in caps && hour in 6..19)

    /** Review r3: can today's room support task [taskId]? */
    fun taskPossible(taskId: String, caps: Set<String>, hour: Int): Boolean = when (taskId) {
        "cook" -> "stove" in caps
        "teddy" -> "teddy" in caps
        "read" -> "book" in caps || "seat" in caps
        "sit" -> "seat" in caps
        "water" -> "plant" in caps
        "guest" -> guestPossible(caps, hour)
        else -> true
    }

    /** Offline visits: at most one per guest per day, only after 3 h away, ~45% of days (deterministic). */
    const val AWAY_MIN_MS = 3L * 60 * 60 * 1000
    const val AWAY_PCT = 45

    // ---------------------------------------------------------------- return card
    /** Review r3: [needs] = a room capability ("" = always), [weather] = "" | "rain" | "clear". */
    data class Did(val id: String, val text: String, val textEn: String, val needs: String = "", val weather: String = "")

    /**
     * Hour buckets (local) -> things Asa did. One per bucket that passed while away, at most 3.
     * Review r3: 4 or more always-possible lines per bucket, plus some that need furniture or weather.
     */
    val DID = mapOf(
        "morning" to listOf(
            Did("d_window", "mở cửa sổ đón nắng sớm", "opened the window to the morning sun", weather = "clear"),
            Did("d_rain_window", "ngắm mưa sớm qua cửa sổ", "watched the early rain through the window", weather = "rain"),
            Did("d_stretch", "vươn vai tập thể dục nhẹ", "did some gentle stretches"),
            Did("d_bed", "gấp chăn gọn gàng", "folded the blanket neatly"),
            Did("d_breakfast", "ăn sáng một lát bánh mì", "had a slice of toast for breakfast"),
            Did("d_hum", "ngân nga một bài hát buổi sáng", "hummed a morning song"),
            Did("d_water", "tưới mấy chậu cây", "watered the plants", needs = "plant"),
        ),
        "noon" to listOf(
            Did("d_cook", "nấu một nồi canh nhỏ", "cooked a little soup", needs = "stove"),
            Did("d_nap", "ngủ trưa một chút", "took a short nap"),
            Did("d_lunch", "ăn trưa và rửa chén sạch sẽ", "had lunch and washed the dishes"),
            Did("d_sweep", "quét nhà một lượt", "swept the floor"),
            Did("d_fruit", "gọt một đĩa trái cây", "peeled a plate of fruit"),
            Did("d_rain_nap", "nghe mưa rơi rồi ngủ quên", "fell asleep to the sound of rain", weather = "rain"),
        ),
        "afternoon" to listOf(
            Did("d_read", "đọc thêm vài trang sách", "read a few more pages", needs = "book"),
            Did("d_tidy", "lau bàn cho thật sạch", "wiped the table clean"),
            Did("d_letter", "viết một tấm thiệp nhỏ", "wrote a little card"),
            Did("d_fold", "xếp quần áo vào tủ", "put the laundry away"),
            Did("d_doodle", "vẽ nguệch ngoạc vào sổ tay", "doodled in her notebook"),
            Did("d_sun", "phơi gối ngoài nắng", "aired the pillows in the sun", weather = "clear"),
            Did("d_hug", "ôm gấu bông ngồi nghĩ vu vơ", "sat daydreaming with the teddy", needs = "teddy"),
        ),
        "evening" to listOf(
            Did("d_tea", "pha một ấm trà nhài", "made jasmine tea"),
            Did("d_music", "nghe nhạc nhẹ bên đèn", "listened to soft music by the lamp"),
            Did("d_dinner", "nấu bữa tối giản dị", "cooked a simple dinner", needs = "stove"),
            Did("d_lamp", "bật đèn vàng cho phòng ấm hơn", "turned on the warm lamp"),
            Did("d_wait", "ngồi đợi bạn ghé", "sat waiting for you to visit", needs = "seat"),
            Did("d_call", "nhắn cho bạn bè hỏi thăm", "texted friends to say hi"),
            Did("d_sunset", "ngắm hoàng hôn ngoài cửa sổ", "watched the sunset", weather = "clear"),
        ),
        "night" to listOf(
            Did("d_stars", "ngắm sao qua cửa sổ", "watched the stars", weather = "clear"),
            Did("d_diary", "viết vài dòng nhật ký", "wrote a few diary lines"),
            Did("d_milk", "uống một ly sữa ấm", "had a warm glass of milk"),
            Did("d_blanket", "đắp chăn đọc truyện", "read under the blanket"),
            Did("d_alarm", "đặt báo thức cho ngày mai", "set an alarm for tomorrow"),
            Did("d_rain_night", "nghe mưa đêm gõ lên mái", "listened to the night rain on the roof", weather = "rain"),
        ),
    )

    /** Review r3: a bucket's lines the room supports, for one weather. */
    fun didPool(bucket: String, caps: Set<String>?, raining: Boolean): List<Did> =
        DID.getValue(bucket).filter {
            (caps == null || it.needs.isEmpty() || it.needs in caps) && it.weather != (if (raining) "clear" else "rain")
        }

    val DID_WORK = Did("d_work", "làm việc ở bàn một lúc", "worked at the desk for a while")

    fun bucketOf(hour: Int): String = when (hour) {
        in 5..10 -> "morning"
        in 11..13 -> "noon"
        in 14..17 -> "afternoon"
        in 18..21 -> "evening"
        else -> "night"
    }

    // ---------------------------------------------------------------- season levels (after bond 7)
    const val SEASON_START = 120          // bond level 7 threshold (AsaHomeCompanion.BOND_LEVELS)
    const val SEASON_STEP = 60

    fun seasonOf(points: Int): Int = if (points < SEASON_START + SEASON_STEP) 0 else (points - SEASON_START) / SEASON_STEP

    val SEASON_PAGES = listOf(
        "Mùa này Asa học được cách pha trà đậm hơn một chút, vì bạn thích vậy.",
        "Asa đếm được thật nhiều buổi tối hai đứa ngồi cạnh nhau.",
        "Căn phòng đã thành nhà, nhờ những lần bạn ghé.",
        "Asa cất một bông hoa khô vào sổ, để nhớ mùa này.",
    )
    val SEASON_LINES = listOf(
        "Thêm một mùa bên nhau rồi đó. Asa vui lắm.",
        "Mùa mới, mình lại cùng nhau làm thật nhiều điều nhỏ nha.",
        "Asa ghi tên mùa này vào sổ tay rồi, có cả tên bạn nữa.",
    )

    // ---------------------------------------------------------------- "Mong muốn nhỏ" (no coins)
    data class Wish(val id: String, val name: String, val nameEn: String, val event: String, val action: String)

    val WISHES = listOf(
        Wish("w_rearrange", "Sắp xếp lại một món đồ", "Rearrange something", "place", "arrange"),
        Wish("w_window_photo", "Chụp ảnh Asa bên cửa sổ", "Photo of Asa by the window", "photo_window", "photo"),
        Wish("w_evening_sit", "Ngồi cùng Asa buổi tối", "Sit with Asa in the evening", "care_sit_evening", "care_sit"),
        Wish("w_pet_cat", "Vuốt ve bé mèo", "Pet the kitty", "pet_cat", "pet"),
    )

    /** Small no-coin action hint per task id, used by the checklist "Làm ngay" button. */
    fun actionFor(taskId: String): String = when (taskId) {
        "visit" -> "none"
        "talk" -> "talk"
        "place" -> "arrange"
        "tea", "cook", "teddy", "read", "sit" -> "care_$taskId"
        "photo" -> "photo"
        "water" -> "water"
        "guest" -> "pet"
        "story" -> "story"
        else -> "none"
    }
}
