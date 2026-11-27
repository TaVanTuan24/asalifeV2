package io.github.tavantuan24.asalife.asahome.life

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Review round G (game 7.0 / UX 7.0): guest tastes on their own categories (never a lure item),
 * the three new guests at par with the first three, story choices that shape the keepsake and are
 * remembered, more seasons (a Christmas ornament chain, New Year, Mid-Autumn), more diary pages
 * and a weekly guest goal with a weekend gift.
 *
 * Kept free of references to the other content objects' lists at init (only nested types and
 * constants), so object initialisation order never matters.
 */
object AsaHomeLifeRoundG {

    // ---------------------------------------------------------------- GAME 1: tastes off the lures
    /**
     * Each species has 3 weekly tastes, all on decor the lures never ask for (lamps, the clock,
     * the painting, the radio, the mirror, the teddy, the drawers, the desk, tables, beds).
     * A met taste: the guest stays twice as long (engine), a special visit is [TASTE_SPECIAL_MULT]x
     * as likely, and it leaves a small gift once a week ([TASTE_GIFT_COINS] xu).
     */
    val TASTES: List<AsaHomeLifeRoundF.GuestTaste> = listOf(
        AsaHomeLifeRoundF.GuestTaste("cat", "cat_lamp", "Dạo này bé mèo mê nằm dưới ánh đèn", listOf("lamp_"), "Bé mèo nằm ngay dưới ánh đèn ấm, lim dim sướng ghê."),
        AsaHomeLifeRoundF.GuestTaste("cat", "cat_teddy", "Dạo này bé mèo thích rúc cạnh gấu bông", listOf("teddy_"), "Bé mèo rúc vào cạnh gấu bông, hai đứa y như anh em."),
        AsaHomeLifeRoundF.GuestTaste("cat", "cat_bed", "Dạo này bé mèo thích nhảy lên giường", listOf("bed_"), "Bé mèo nhảy tót lên giường, cuộn tròn như cục bông."),
        AsaHomeLifeRoundF.GuestTaste("rabbit", "rabbit_light", "Dạo này bé thỏ thích chỗ sáng đèn", listOf("lamp_"), "Đèn sáng ấm áp, bé thỏ ngồi yên không muốn về."),
        AsaHomeLifeRoundF.GuestTaste("rabbit", "rabbit_mirror", "Dạo này bé thỏ thích soi gương", listOf("mirror_"), "Bé thỏ ngó vào gương, tưởng có bạn thỏ khác, dễ thương ghê."),
        AsaHomeLifeRoundF.GuestTaste("rabbit", "rabbit_painting", "Dạo này bé thỏ thích ngắm tranh hoa", listOf("painting_"), "Bé thỏ ngồi ngắm bức tranh hoa anh đào, mũi cứ hếch hếch."),
        AsaHomeLifeRoundF.GuestTaste("bird", "bird_radio", "Dạo này bạn chim thích nghe radio", listOf("radio_"), "Radio mở nhạc là bạn chim hót theo liền."),
        AsaHomeLifeRoundF.GuestTaste("bird", "bird_mirror", "Dạo này bạn chim thích soi gương", listOf("mirror_"), "Bạn chim nghiêng đầu nhìn gương, chắc đang chải chuốt."),
        AsaHomeLifeRoundF.GuestTaste("bird", "bird_clock", "Dạo này bạn chim thích nghe đồng hồ tích tắc", listOf("clock_"), "Bạn chim nghe tích tắc của đồng hồ rồi gật gù theo nhịp."),
        AsaHomeLifeRoundF.GuestTaste("puppy", "puppy_teddy", "Dạo này cún con mê gấu bông", listOf("teddy_"), "Cún con ôm gấu bông chạy vòng vòng, vui ghê."),
        AsaHomeLifeRoundF.GuestTaste("puppy", "puppy_radio", "Dạo này cún con thích nghe radio", listOf("radio_"), "Radio vừa mở là cún con vẫy đuôi theo nhạc."),
        AsaHomeLifeRoundF.GuestTaste("puppy", "puppy_table", "Dạo này cún con thích nằm gầm bàn", listOf("table_"), "Cún con chui xuống gầm bàn, ló cái mũi ra nhìn Asa."),
        AsaHomeLifeRoundF.GuestTaste("hamster", "hamster_clock", "Dạo này bé hamster thích nghe đồng hồ", listOf("clock_"), "Bé hamster ngồi im nghe đồng hồ tích tắc, tai vểnh lên."),
        AsaHomeLifeRoundF.GuestTaste("hamster", "hamster_drawers", "Dạo này bé hamster thích chui ngăn kéo", listOf("side_table_"), "Bé hamster chui vào ngăn kéo nhỏ, chỉ thấy cái đuôi."),
        AsaHomeLifeRoundF.GuestTaste("hamster", "hamster_desk", "Dạo này bé hamster thích leo bàn học", listOf("desk_"), "Bé hamster leo lên bàn học, ngồi cạnh cây bút của Asa."),
        AsaHomeLifeRoundF.GuestTaste("squirrel", "squirrel_painting", "Dạo này bé sóc thích ngắm tranh", listOf("painting_"), "Bé sóc đứng ngắm bức tranh, đuôi xù dựng lên."),
        AsaHomeLifeRoundF.GuestTaste("squirrel", "squirrel_clock", "Dạo này bé sóc thích đồng hồ tròn", listOf("clock_"), "Bé sóc cứ nhìn kim đồng hồ quay, mắt tròn xoe."),
        AsaHomeLifeRoundF.GuestTaste("squirrel", "squirrel_lamp", "Dạo này bé sóc thích chỗ có đèn", listOf("lamp_"), "Bé sóc ngồi dưới đèn gặm hạt dẻ, ấm áp ghê."),
    )
    const val TASTE_STAY_MULT = 2.0
    const val TASTE_SPECIAL_MULT = 3
    const val TASTE_GIFT_COINS = 5L
    /** Gift ids: guest milestones are 3/10/25; a taste gift is 1_000_000 + yyyyww, the weekly gift 2_000_000 + yyyyww. */
    fun weekCode(isoWeek: String): Int = (isoWeek.substringBefore("-W").toIntOrNull() ?: 0) * 100 + (isoWeek.substringAfter("-W").toIntOrNull() ?: 0)
    fun tasteGiftMilestone(isoWeek: String): Int = 1_000_000 + weekCode(isoWeek)
    fun weeklyGiftMilestone(isoWeek: String): Int = 2_000_000 + weekCode(isoWeek)
    fun isTasteGift(m: Int) = m in 1_000_000 until 2_000_000
    fun isWeeklyGift(m: Int) = m in 2_000_000 until 3_000_000

    // ---------------------------------------------------------------- GAME 2: the new three at par
    /** A second keepsake each, at the 10th visit (the first visit gives the first). */
    const val SECOND_KEEPSAKE_AT = 10
    val SECOND_KEEPSAKE = mapOf("puppy" to "puppy_bandana", "hamster" to "hamster_wheel", "squirrel" to "squirrel_pinecone")
    val GUEST_KEEPSAKES = listOf(
        AsaHomeLifeContent.Keepsake("puppy_bandana", "Khăn quàng của cún con", "Puppy's bandana", "Cún con ghé chơi 10 lần", "The puppy visits 10 times"),
        AsaHomeLifeContent.Keepsake("hamster_wheel", "Bánh xe nhỏ của bé hamster", "Hamster's little wheel", "Bé hamster ghé chơi 10 lần", "The hamster visits 10 times"),
        AsaHomeLifeContent.Keepsake("squirrel_pinecone", "Quả thông của bé sóc", "Squirrel's pine cone", "Bé sóc ghé chơi 10 lần", "The squirrel visits 10 times"),
    )
    val SOUVENIRS: Map<String, List<AsaHomeLifeExtras.Souvenir>> = mapOf(
        "puppy" to listOf(AsaHomeLifeExtras.Souvenir("sv_puppy_stick", "Que gỗ nhỏ", "A little stick"), AsaHomeLifeExtras.Souvenir("sv_puppy_sock", "Chiếc tất lạc", "A lost sock")),
        "hamster" to listOf(AsaHomeLifeExtras.Souvenir("sv_hamster_seed", "Hạt bí", "A pumpkin seed"), AsaHomeLifeExtras.Souvenir("sv_hamster_paper", "Mẩu giấy cuộn", "A rolled scrap of paper")),
        "squirrel" to listOf(AsaHomeLifeExtras.Souvenir("sv_squirrel_acorn", "Mũ hạt dẻ", "An acorn cap"), AsaHomeLifeExtras.Souvenir("sv_squirrel_leaf", "Lá phong đỏ", "A red maple leaf")),
    )
    val MILESTONE_STORIES: Map<String, List<String>> = mapOf(
        "puppy|3" to listOf("Cún con ghé lần thứ ba rồi.", "Vừa thấy Asa là nó chạy tới vẫy đuôi tít mù.", "Chắc nó nhớ đường tới nhà mình rồi đó."),
        "puppy|10" to listOf("Mười lần ghé! Cún con biết ngồi chờ ở thảm chùi chân.", "Hôm nay nó tha tới một chiếc tất lạc.", "Asa đoán đó là quà tặng kiểu cún."),
        "puppy|25" to listOf("Cún con giờ là bạn thân của nhà mình.", "Nó biết cả tiếng Asa mở cửa.", "Asa may cho nó một chiếc khăn quàng nhỏ rồi nè."),
        "hamster|3" to listOf("Bé hamster ghé ba lần rồi.", "Nó trốn sau chồng sách, chỉ ló hai cái má phồng.", "Asa để dành cho nó vài hạt hướng dương."),
        "hamster|10" to listOf("Mười lần ghé! Bé hamster dám ngồi trên tay Asa.", "Nó nhét đầy hạt vào má rồi chạy biến.", "Chắc nó đang xây kho báu ở đâu đó."),
        "hamster|25" to listOf("Bé hamster coi kệ sách là nhà riêng luôn.", "Đêm nào nó cũng ghé chúc Asa ngủ ngon.", "Asa làm cho nó một bánh xe nhỏ để chạy chơi."),
        "squirrel|3" to listOf("Bé sóc ghé ba lần rồi.", "Nó ngồi bậu cửa sổ, ôm hạt dẻ gặm rôm rốp.", "Asa để dành một hạt dẻ to nhất cho nó."),
        "squirrel|10" to listOf("Mười lần ghé! Bé sóc giấu hạt dẻ khắp chậu cây.", "Asa tìm thấy ba hạt dưới lá trầu bà.", "Asa giả vờ không thấy để nó vui."),
        "squirrel|25" to listOf("Bé sóc giờ là hàng xóm thân nhất.", "Nó dắt theo một bạn sóc nhỏ đứng ngoài cửa sổ.", "Asa đặt một quả thông lên bậu cửa cho hai bạn."),
    )
    val GOAL_GUESTS_6 = AsaHomeLifeContent.Goal("guests_6", "Gặp đủ 6 bạn nhỏ", "Meet all 6 little friends")
    val SIX_KINDS = listOf("cat", "rabbit", "bird", "puppy", "hamster", "squirrel")

    /** GAME 3: a perfect skill moment guarantees one rare line per day (flag per date). */
    fun perfectFlag(date: String) = "perfect_line_$date"

    // ---------------------------------------------------------------- GAME 4: choices that shape things
    /** A second choice at chapter 5 for three stories (LOCAL_SET storyChoice key "<storyId>#2"). */
    val CHOICES2: Map<String, AsaHomeLifeRoundF.StoryChoice> = mapOf(
        "teapot" to AsaHomeLifeRoundF.StoryChoice(5, "Rót trà vào tách nào đây?", listOf("Tách sứ hoa", "Tách gốm nâu"),
            mapOf(5 to listOf("Tách sứ hoa của bà kêu leng keng khi Asa đặt xuống.", "Tách gốm nâu ấm tay, giữ trà nóng thật lâu."),
                6 to listOf("Asa nói tách sứ hoa là món bạn chọn, Asa sẽ giữ thật kỹ.", "Asa nói tách gốm bạn chọn giờ là tách quen của Asa."))),
        "lantern" to AsaHomeLifeRoundF.StoryChoice(5, "Treo đèn lồng ở đâu nhỉ?", listOf("Bên cửa sổ", "Trên giường ngủ"),
            mapOf(5 to listOf("Đèn treo bên cửa sổ, người đi đường cũng thấy.", "Đèn treo trên giường, Asa nằm ngắm tới khi ngủ quên."),
                6 to listOf("Ánh đèn bên cửa sổ vẫy chào bạn mỗi tối.", "Ánh đèn trên giường làm giấc mơ của Asa hồng hồng."))),
        "stars" to AsaHomeLifeRoundF.StoryChoice(5, "Ước điều gì khi thấy sao băng?", listOf("Ước cho bạn", "Ước cho cả nhà"),
            mapOf(5 to listOf("Asa nhắm mắt ước cho bạn luôn bình an.", "Asa ước cho cả nhà, cả bé mèo, bé thỏ và bạn nữa."),
                6 to listOf("Trên bản đồ, Asa vẽ một ngôi sao nhỏ có tên bạn.", "Trên bản đồ, Asa vẽ một chòm sao hình ngôi nhà."))),
    )
    fun choice2Key(storyId: String) = "$storyId#2"
    fun echo2(storyId: String, index: Int, choice: Int): String =
        if (choice >= 0) CHOICES2[storyId]?.echo?.get(index)?.getOrNull(choice).orEmpty() else ""

    /** The finished-story keepsake comes in the variant the first choice picked (0 / 1; -1 = none). */
    val VARIANT_NAMES: Map<String, List<String>> = mapOf(
        "quest_teapot" to listOf("bên cửa sổ", "trong bếp"), "quest_musicbox" to listOf("khúc nửa đêm", "khúc ban mai"),
        "quest_seedpouch" to listOf("Bé Mầm", "Hạt Đậu"), "quest_letterbox" to listOf("thư trả lời", "thư chờ đợi"),
        "quest_lantern" to listOf("ngôi sao", "bông hoa"), "quest_scarf" to listOf("tua rua", "trơn"),
        "quest_cakeplate" to listOf("phủ kem", "rắc đường"), "quest_starmap" to listOf("chòm thỏ", "chòm ấm trà"),
    )
    /** Next week's greeting remembers the pick (callback fact "story_choice", 2-10 days after finishing). */
    val STORY_CALLBACK = AsaHomeLifeRoundE.Callback("cbs_story_choice", "Asa vẫn nhớ hôm trước bạn chọn \"{choice}\" trong truyện {story} đó.", setOf("story_choice"))
    const val STORY_CALLBACK_MIN_DAYS = 2
    const val STORY_CALLBACK_MAX_DAYS = 10
    fun prefKey(storyId: String) = "story_$storyId"

    // ---------------------------------------------------------------- GAME 5: seasons
    val MID_AUTUMN_DATES = listOf("2026-09-25", "2027-09-15", "2028-10-03", "2029-09-22", "2030-09-12", "2031-10-01")
    val WINDOWS: Map<String, List<Pair<String, String>>> = mapOf(
        "newyear" to listOf("12-31" to "12-31", "01-01" to "01-02"),
        "midautumn" to MID_AUTUMN_DATES.map { d -> LocalDate.parse(d).let { it.minus(DatePeriod(days = 7)).toString() to it.plus(DatePeriod(days = 1)).toString() } },
        "xmas" to listOf("12-15" to "12-30"),
    )
    /** Priority when windows overlap (Mid-Autumn sits inside the rainy season). */
    val EVENT_ORDER = listOf("tet", "newyear", "midautumn", "xmas", "rain")

    val NEW_EVENTS = listOf(
        AsaHomeLifeRoundF.SeasonEvent(
            "newyear", "Năm mới", "New Year", "newyear",
            listOf(
                "Chúc mừng năm mới! Asa treo dây kim tuyến khắp phòng nè.",
                "Năm mới, Asa ước mình cùng nhau làm thật nhiều điều vui.",
                "Đếm ngược nào: ba, hai, một… năm mới rồi!",
                "Asa viết một tờ giấy ước, cất trong hũ sao giấy.",
                "Năm cũ cảm ơn bạn đã ghé nhà Asa thật nhiều.",
                "Năm nay mình ngủ đủ, ăn ngon, cười nhiều nha.",
                "Asa mặc áo mới, xoay một vòng cho bạn xem nè.",
                "Pháo hoa ngoài cửa sổ đẹp ghê, bạn thấy không?",
            ),
            listOf("Happy New Year! Asa hung tinsel everywhere.", "New year, lots of fun things together.", "Countdown: three, two, one!", "Asa wrote a wish and kept it in the star jar.", "Thank you for visiting so often last year.", "Sleep well, eat well, laugh a lot this year.", "A new outfit, Asa spins for you.", "Fireworks outside the window!"),
            AsaHomeLifeContent.Keepsake("ev_newyear_confetti", "Hũ kim tuyến năm mới", "New Year confetti jar", "Ghé nhà Asa dịp năm mới", "Visit Asa at New Year"),
            AsaHomeLifeExtras.Wish("w_ev_newyear", "chụp một tấm ảnh năm mới", "a New Year photo", "photo", "photo", reward = AsaHomeLifeRoundE.WISH_ROOM_REWARD),
        ),
        AsaHomeLifeRoundF.SeasonEvent(
            "midautumn", "Trung thu", "Mid-Autumn", "midautumn",
            listOf(
                "Trung thu tới rồi! Asa treo đèn ông sao bên cửa sổ nè.",
                "Asa cắt bánh trung thu làm tư, phần bạn miếng có trứng nha.",
                "Trăng rằm tròn ghê, mình ra cửa sổ ngắm trăng đi.",
                "Asa pha trà sen để uống với bánh dẻo.",
                "Hồi bé Asa hay rước đèn quanh xóm, vui lắm.",
                "Chị Hằng chắc đang nhìn xuống nhà mình đó.",
                "Asa làm một chiếc đèn lồng giấy nhỏ tặng bạn.",
                "Trung thu này có bạn, trăng sáng hơn hẳn.",
            ),
            listOf("Mid-Autumn is here! Asa hung a star lantern.", "A quarter of mooncake for you, the one with the yolk.", "The full moon is so round, let's watch it.", "Lotus tea with the mooncake.", "Asa used to parade lanterns as a kid.", "The Moon Lady must be looking at us.", "Asa made you a little paper lantern.", "With you here the moon looks brighter."),
            AsaHomeLifeContent.Keepsake("ev_midautumn_lantern", "Đèn ông sao", "Star lantern", "Ghé nhà Asa dịp Trung thu", "Visit Asa at Mid-Autumn"),
            AsaHomeLifeExtras.Wish("w_ev_midautumn", "uống trà ngắm trăng cùng bạn", "tea under the moon", "care_tea", "care_tea", reward = AsaHomeLifeRoundE.WISH_ROOM_REWARD),
        ),
    )

    /** Christmas as a daily chain: one ornament per day visited in the window, a 3-chapter mini story. */
    const val ORNAMENT_DAYS = 7
    data class MiniChapter(val at: Int, val title: String, val text: String)
    val XMAS_STORY = listOf(
        MiniChapter(1, "Cây thông nhỏ", "Asa bê về một cây thông bé xíu, đặt ở góc phòng. Mỗi ngày mình treo thêm một món nha."),
        MiniChapter(4, "Nửa cây lấp lánh", "Cây thông đã có bốn món trang trí. Asa đứng xa ngắm, cười tủm tỉm một mình."),
        MiniChapter(7, "Ngôi sao trên đỉnh", "Đủ bảy món rồi! Còn thiếu ngôi sao trên đỉnh, bạn đặt giúp Asa nha."),
    )
    fun chainKey(year: Int) = "xmas|$year"
    fun starFlag(year: Int) = "xmas_star_$year"
    /** The year a December / January date belongs to for the chain (the window is all in December). */
    fun xmasYear(date: LocalDate): Int = date.year

    /** 11 new diary pages: 6 any time (care secrets), 5 unlocked by a season (on a visit during it). */
    val PAGES = listOf(
        AsaHomeLifeExtras.Page("p_g_window", "Ô cửa sổ buổi sớm", "Sáng nào Asa cũng mở cửa sổ trước tiên, để nắng vào chào bạn."),
        AsaHomeLifeExtras.Page("p_g_cups", "Hai chiếc tách", "Trong tủ có hai chiếc tách giống nhau. Một chiếc Asa chưa dùng bao giờ, để dành cho bạn."),
        AsaHomeLifeExtras.Page("p_g_guests", "Sổ tên khách", "Asa ghi tên từng bạn nhỏ ghé chơi, kèm ngày đầu tiên gặp nhau."),
        AsaHomeLifeExtras.Page("p_g_song", "Bài hát ru", "Có một bài hát ru Asa hay ngân nga lúc tưới cây. Asa chưa hát cho ai nghe hết."),
        AsaHomeLifeExtras.Page("p_g_rainbow", "Cầu vồng đầu tiên", "Lần đầu thấy cầu vồng, Asa chạy khắp nhà tìm người để khoe. Giờ thì có bạn rồi."),
        AsaHomeLifeExtras.Page("p_g_letter", "Lá thư dưới gối", "Dưới gối Asa có một lá thư viết cho chính mình: hãy luôn tử tế, kể cả với bản thân."),
    )
    val EVENT_PAGES: Map<String, AsaHomeLifeExtras.Page> = mapOf(
        "tet" to AsaHomeLifeExtras.Page("p_ev_tet", "Phong bao đỏ", "Asa giữ phong bao lì xì đầu tiên của mình, trong đó vẫn còn một đồng xu nhỏ."),
        "rain" to AsaHomeLifeExtras.Page("p_ev_rain", "Tiếng mưa", "Mưa rơi trên mái tôn nghe như ai đang gõ nhịp. Asa ngủ ngon nhất vào những đêm như thế."),
        "xmas" to AsaHomeLifeExtras.Page("p_ev_xmas", "Điều ước Giáng sinh", "Năm nay Asa không xin quà. Asa chỉ ước bạn ghé nhà thêm thật nhiều lần."),
        "newyear" to AsaHomeLifeExtras.Page("p_ev_newyear", "Hũ ước năm mới", "Mỗi năm Asa viết một điều ước, gấp thành ngôi sao và bỏ vào hũ. Hũ đã gần đầy rồi."),
        "midautumn" to AsaHomeLifeExtras.Page("p_ev_midautumn", "Đèn ông sao", "Chiếc đèn ông sao đầu tiên Asa tự làm bị méo một cánh. Asa vẫn thích nó nhất."),
    )

    /** Weekly goal: host 3 different species in one ISO week; the gift waits on the weekend. */
    const val WEEKLY_KINDS = 3
    const val WEEKLY_GIFT_COINS = 20L
    const val WEEKLY_GIFT_KIND = "weekly"
    val WEEKLY_GOAL = AsaHomeLifeContent.Goal("week_3_kinds", "Đón 3 bạn nhỏ khác nhau trong tuần", "Host 3 different little friends in a week")
}
