package io.github.tavantuan24.asalife.asahome.life

import kotlinx.datetime.LocalDate

/**
 * Review round H (game 7.0): skill integrity (perfect only where a skill decides it), the Christmas
 * chain as taps on the tree with the star as its payoff, event wishes on a rhythm (day 1, then every
 * 3rd day) and rainy SPELLS instead of a four-month rain event, tastes as an active treat choice,
 * an escalating weekly goal over seen visits, guest moment variants and a sit that opens a talk, and
 * story choices that change where things end up (the teapot is found where you guessed).
 *
 * Like round G, only constants and nested types of the other content objects are used at init.
 */
object AsaHomeLifeRoundH {

    // ---------------------------------------------------------------- GAME 1: skill integrity
    /** The cares whose micro-moment is a real skill check; sit never grants "perfect". Review round I
     *  (game 7.2): read's page turn on the beat is a skill too, so its perfect carries through. */
    val PERFECT_CARES = setOf("tea", "cook", "teddy", "read")
    fun perfectCounts(care: String, quality: String): Boolean = quality == "perfect" && care in PERFECT_CARES

    // ---------------------------------------------------------------- GAME 2: the Christmas chain
    /** The star on top pays 30-50 xu once a year (ledger key per user + year). */
    const val STAR_COINS_MIN = 30L
    const val STAR_COINS_SPAN = 21
    fun starKey(userId: String, year: Int) = "asahome:xmas_star:$userId:$year"
    /** Chapter 7, told when the player puts the star on the tree (not on the 7th visit). */
    val STAR_CHAPTER = AsaHomeLifeRoundG.MiniChapter(
        7, "Ngôi sao trên đỉnh",
        "Bạn nhón chân đặt ngôi sao lên đỉnh cây thông, và cả căn phòng như sáng bừng lên. Asa đứng lùi lại, hai tay chắp trước ngực, mắt long lanh. Bảy ngày, bảy món nhỏ, giờ thêm một ngôi sao của bạn. Asa nói Giáng sinh năm nay là Giáng sinh ấm nhất từ trước tới giờ.",
    )
    /** What Asa says when the player hangs ornament N (1..7) on the tree. */
    val HANG_LINES = listOf(
        "Quả châu đỏ đầu tiên! Treo chỗ này nè, ngay giữa cây.",
        "Thêm một quả châu vàng, lấp lánh ghê chưa.",
        "Hôm nay mình treo chiếc chuông nhỏ, lắc nghe leng keng nè.",
        "Bốn món rồi! Cây thông bắt đầu ra dáng Giáng sinh rồi đó.",
        "Một quả châu xanh bạc hà, màu Asa thích nhất.",
        "Sáu món rồi, chỉ còn một nữa thôi. Mai mình treo tiếp nha.",
        "Đủ bảy món rồi! Còn thiếu ngôi sao trên đỉnh, bạn đặt giúp Asa nha.",
    )

    // ---------------------------------------------------------------- GAME 3: wishes on a rhythm
    /** An event's own wish shows on its day 1 and then every 3rd day; normal wishes rotate otherwise. */
    const val EVENT_WISH_EVERY = 3
    fun eventWishDay(dayIndex: Int): Boolean = dayIndex >= 0 && dayIndex % EVENT_WISH_EVERY == 0

    /**
     * Rainy season = short rainy SPELLS, driven by the weather. From June to September the days
     * come in 4-day blocks; about 45% of blocks start with a spell of 2-4 rainy days.
     */
    const val RAIN_SEASON_FROM = "06-01"
    const val RAIN_SEASON_TO = "09-30"
    const val SPELL_BLOCK = 4
    const val SPELL_PCT = 45
    fun inRainSeason(date: LocalDate): Boolean = date.toString().substring(5) in RAIN_SEASON_FROM..RAIN_SEASON_TO
    /** Day index inside today's rainy spell (0 = its first day), or -1 when today is not in one. */
    fun spellDay(date: LocalDate): Int {
        if (!inRainSeason(date)) return -1
        val e = date.toEpochDays().toLong()
        val block = e.floorDiv(SPELL_BLOCK.toLong())
        val h = (AsaHomeLifeExtras.fnv1a("spell|$block") % 100).toInt()
        if (h >= SPELL_PCT) return -1
        val len = 2 + h % 3
        val i = (e - block * SPELL_BLOCK).toInt()
        // a spell never starts before the season does
        val start = LocalDate.fromEpochDays((block * SPELL_BLOCK).toInt())
        if (!inRainSeason(start)) return -1
        return if (i < len) i else -1
    }

    private const val ROOM = AsaHomeLifeRoundE.WISH_ROOM_REWARD
    /** Five rainy-spell wishes, one per wish day, rotating through the spell. */
    val RAIN_WISHES = listOf(
        AsaHomeLifeExtras.Wish("w_ev_rain", "đọc sách cùng bạn ngày mưa", "reading together on a rainy day", "care_read", "care_read", reward = ROOM),
        AsaHomeLifeExtras.Wish("w_ev_rain_tea", "uống trà gừng nghe mưa rơi", "ginger tea to the sound of rain", "care_tea", "care_tea", reward = ROOM),
        AsaHomeLifeExtras.Wish("w_ev_rain_window", "chụp một tấm ảnh mưa bên cửa sổ", "a rainy photo by the window", "photo_window", "photo", needs = "window", reward = ROOM),
        AsaHomeLifeExtras.Wish("w_ev_rain_sit", "ngồi cạnh nhau nghe mưa", "sitting together listening to the rain", "care_sit", "care_sit", needs = "seat", reward = ROOM),
        AsaHomeLifeExtras.Wish("w_ev_rain_teddy", "ôm gấu bông lúc trời mưa", "a teddy hug while it rains", "care_teddy", "care_teddy", needs = "teddy", reward = ROOM),
    )
    /** 22 rainy-spell lines (the round F eight plus fourteen). */
    val RAIN_LINES = listOf(
        "Mùa mưa về rồi, Asa treo chiếc ô nhỏ bên cửa.",
        "Nghe tiếng mưa rơi trên mái, phòng mình ấm hẳn lên.",
        "Asa pha trà gừng cho ngày mưa nè, uống cho ấm bụng.",
        "Bạn nhớ mang ô khi ra ngoài nha, Asa dặn đó.",
        "Mưa xong cây ngoài vườn xanh mướt luôn.",
        "Asa thích ngồi đọc sách lúc trời mưa nhất.",
        "Có cầu vồng không ta? Asa ra cửa sổ ngó thử.",
        "Ngày mưa thì mình chậm lại một chút, không sao đâu.",
        "Mưa gõ lên cửa kính tí tách, như ai đang đánh đàn.",
        "Asa đặt chậu cây ra hiên cho nó tắm mưa một chút.",
        "Trời mưa mà có bạn ghé, Asa thấy như trời nắng.",
        "Asa trải chăn lên sofa, mình ngồi cuộn tròn nghe mưa nha.",
        "Mùi đất sau mưa thơm ghê, bạn ngửi thấy không?",
        "Hồi bé Asa hay gấp thuyền giấy thả trôi theo rãnh nước.",
        "Mưa lớn quá, chắc các bạn nhỏ đang trú mưa đâu đó.",
        "Asa nấu một nồi cháo nóng, ngày mưa ăn là ngon nhất.",
        "Đèn vàng trong phòng làm tiếng mưa nghe hiền hẳn.",
        "Áo mưa của Asa màu hồng, treo ngay cạnh cửa đó.",
        "Mưa rả rích thế này, ngủ trưa một giấc là tuyệt.",
        "Asa đếm giọt mưa trên kính, tới mười thì quên mất.",
        "Mai mà tạnh, mình ra vườn tìm ốc sên con nha.",
        "Cơn mưa này rồi sẽ tạnh, như mọi cơn mưa khác thôi.",
    )
    val RAIN_LINES_EN = listOf(
        "Rainy season is here, Asa hung a little umbrella by the door.", "The rain on the roof makes the room cosy.",
        "Ginger tea for a rainy day.", "Remember your umbrella.", "The garden is so green after the rain.",
        "Asa loves reading when it rains.", "A rainbow maybe? Asa checks the window.", "On rainy days we can slow down, it's okay.",
        "The rain taps on the glass like a little piano.", "Asa put the plant outside for a rain bath.",
        "Rain outside, but you came, so it feels sunny.", "A blanket on the sofa, let's curl up and listen.",
        "The earth smells so good after rain.", "As a kid Asa floated paper boats down the gutter.",
        "Such heavy rain, the little friends must be hiding somewhere.", "Hot rice porridge, the best on a rainy day.",
        "The warm lamp makes the rain sound gentle.", "Asa's raincoat is pink, it hangs by the door.",
        "Rain like this is perfect for a nap.", "Asa counts raindrops on the glass and loses count at ten.",
        "If it stops tomorrow, let's look for baby snails.", "This rain will stop, like every rain does.",
    )

    // ---------------------------------------------------------------- GAME 4: tastes as a choice
    data class Treat(val id: String, val name: String, val nameEn: String)
    val TREATS = listOf(
        Treat("fish", "cá khô", "dried fish"), Treat("carrot", "cà rốt", "carrot"), Treat("millet", "hạt kê", "millet"),
        Treat("bone", "bánh xương", "bone biscuit"), Treat("seed", "hạt hướng dương", "sunflower seeds"), Treat("acorn", "hạt dẻ", "acorn"),
    )
    fun treat(id: String): Treat? = (TREATS + AsaHomeLifeRoundK.TREATS_MORE + AsaHomeLifeRoundL.TREATS_MORE).firstOrNull { it.id == id }
    /** The three treats the guest bar offers per species; one of them is this week's favourite. */
    val MENU: Map<String, List<String>> = mapOf(
        // review round K: species-plausible (a cat gets fish, dried shrimp, plain chicken; no millet / bone)
        "cat" to listOf("fish", "shrimp", "chicken"), "rabbit" to listOf("carrot", "lettuce", "berry"),
        // round L P3 9: a rabbit gets greens + fruit, a small bird berries (no acorn)
        "bird" to listOf("millet", "seed", "berry"), "puppy" to listOf("bone", "carrot", "fish"),
        "hamster" to listOf("seed", "carrot", "acorn"), "squirrel" to listOf("acorn", "seed", "carrot"),
    )
    /** Review round I: fnv1a(kind|week) so the species do not rotate in lockstep. */
    fun favorite(kind: String, isoWeek: String): String? {
        val m = MENU[kind] ?: return null
        return m[(AsaHomeLifeExtras.fnv1a("$kind|$isoWeek") % m.size).toInt()]
    }
    val GUEST_WORD_EN = mapOf("cat" to "Kitty", "rabbit" to "Bunny", "bird" to "Little bird", "puppy" to "Puppy", "hamster" to "Hamster", "squirrel" to "Squirrel")
    val GUEST_WORD = mapOf("cat" to "bé mèo", "rabbit" to "bé thỏ", "bird" to "bạn chim", "puppy" to "cún con", "hamster" to "bé hamster", "squirrel" to "bé sóc")
    /** Review round I: no literal answer. The album / the room give a riddle about the favourite;
     *  after a wrong treat a softer second clue. */
    val RIDDLES = mapOf(
        "fish" to ("Món gì đến từ biển, thơm thơm mằn mặn?" to "Gợi ý nè: nó từng bơi dưới nước đó."),
        "carrot" to ("Món gì màu cam, mọc dưới đất, cắn nghe giòn rụm?" to "Gợi ý nè: lá xanh ở trên, củ cam ở dưới."),
        "millet" to ("Món gì nhỏ xíu, vàng vàng, rắc một nắm là đủ no?" to "Gợi ý nè: hạt nhỏ li ti, chim nào cũng mê."),
        "bone" to ("Món gì giòn tan, hình khúc xương mà không phải xương?" to "Gợi ý nè: nó là bánh, nướng hình khúc xương."),
        "seed" to ("Món gì nằm trong bông hoa to, quay theo mặt trời?" to "Gợi ý nè: bóc vỏ đen ra là hạt trắng bên trong."),
        "acorn" to ("Món gì đội mũ nhỏ, rụng từ cây sồi?" to "Gợi ý nè: tròn tròn, có cái mũ bé xíu trên đầu."),
    )
    val RIDDLES_EN = mapOf(
        "fish" to ("What comes from the sea and smells a little salty?" to "A hint: it used to swim."),
        "carrot" to ("What is orange, grows underground and goes crunch?" to "A hint: green leaves on top, orange below."),
        "millet" to ("What is tiny and golden, and a handful is a meal?" to "A hint: tiny grains every bird loves."),
        "bone" to ("What is crunchy and bone-shaped but not a bone?" to "A hint: it's a biscuit baked like a bone."),
        "seed" to ("What hides in the big flower that follows the sun?" to "A hint: crack the black shell, the seed is inside."),
        "acorn" to ("What wears a tiny cap and falls from an oak?" to "A hint: round, with a little hat on top."),
    )
    /** Review round K: the clue is the guest's behaviour in the room, not a riddle about the item. */
    // round L P2 5: clue / clue2 / hint are three distinct texts (AsaHomeLifeRoundL.CLUE, CLUE2, HINT)
    private fun word(kind: String) = GUEST_WORD[kind] ?: kind
    private fun wordEn(kind: String) = (GUEST_WORD_EN[kind] ?: kind).lowercase()
    fun riddle(kind: String, isoWeek: String): String = favorite(kind, isoWeek)?.let { AsaHomeLifeRoundL.CLUE[it]?.replace("%s", word(kind)) }.orEmpty()
    fun riddleEn(kind: String, isoWeek: String): String = favorite(kind, isoWeek)?.let { AsaHomeLifeRoundL.CLUE_EN[it]?.replace("%s", wordEn(kind)) }.orEmpty()
    fun clue2(kind: String, isoWeek: String): String = favorite(kind, isoWeek)?.let { AsaHomeLifeRoundL.CLUE2[it]?.replace("%s", word(kind)) }.orEmpty()
    fun clue2En(kind: String, isoWeek: String): String = favorite(kind, isoWeek)?.let { AsaHomeLifeRoundL.CLUE2_EN[it]?.replace("%s", wordEn(kind)) }.orEmpty()
    fun hint(kind: String, isoWeek: String): String = if (favorite(kind, isoWeek) == null) "" else AsaHomeLifeRoundL.HINT.replace("%s", word(kind))
    fun hintEn(kind: String, isoWeek: String): String = if (favorite(kind, isoWeek) == null) "" else AsaHomeLifeRoundL.HINT_EN.replace("%s", wordEn(kind))
    /** The special line when the right treat comes, and the gentle one otherwise. */
    val FAV_LINES = mapOf(
        "cat" to "Đúng món bé mèo mê rồi! Nó dụi đầu vào tay Asa, rừ rừ không ngớt.",
        "rabbit" to "Bé thỏ nhảy cẫng lên, hai tai dựng đứng. Đúng món khoái khẩu hôm nay luôn.",
        "bird" to "Bạn chim hót một tràng dài, chắc là đang cảm ơn đó.",
        "puppy" to "Cún con vẫy đuôi tít mù, chạy vòng quanh Asa ba vòng liền.",
        "hamster" to "Bé hamster nhét đầy hai má, mắt tròn xoe sung sướng.",
        "squirrel" to "Bé sóc ôm món quà vào lòng, đuôi xù phồng lên vì vui.",
    )
    fun wrongLine(kind: String): String = "${(GUEST_WORD[kind] ?: "Bé").replaceFirstChar { it.uppercase() }} ăn ngon lành, nhưng hình như hôm nay thích món khác hơn."
    /** Review round I: the wrong treat's line carries a softer second clue. */
    fun wrongLine(kind: String, isoWeek: String): String = clue2(kind, isoWeek).let { c -> if (c.isEmpty()) wrongLine(kind) else "${wrongLine(kind)} $c" }
    /** At most this many right treats a day count (souvenir + special line). */
    const val FAV_PER_DAY = 2

    /** The weekly goal escalates with each week the player completed one. */
    data class WeeklyGoal(val id: String, val name: String, val nameEn: String, val metric: String, val need: Int)
    val WEEKLY_GOALS = listOf(
        WeeklyGoal("wk_kinds_2", "Đón 2 bạn nhỏ khác nhau", "Host 2 different little friends", "kinds", 2),
        WeeklyGoal("wk_kinds_3", "Đón 3 bạn nhỏ khác nhau", "Host 3 different little friends", "kinds", 3),
        WeeklyGoal("wk_fav_2", "Cho 2 bạn nhỏ đúng món khoái khẩu", "Give 2 friends their favourite treat", "fav", 2),
        WeeklyGoal("wk_visits_5", "Đón các bạn nhỏ 5 lần", "Host little friends 5 times", "visits", 5),
        WeeklyGoal("wk_kinds_4", "Đón 4 bạn nhỏ khác nhau", "Host 4 different little friends", "kinds", 4),
        WeeklyGoal("wk_fav_4", "Cho 4 bạn nhỏ đúng món khoái khẩu", "Give 4 friends their favourite treat", "fav", 4),
        WeeklyGoal("wk_visits_8", "Đón các bạn nhỏ 8 lần", "Host little friends 8 times", "visits", 8),
        WeeklyGoal("wk_kinds_5", "Đón 5 bạn nhỏ khác nhau", "Host 5 different little friends", "kinds", 5),
    )
    /** [level] = weeks already completed; after the eighth the top four repeat. */
    fun weeklyGoal(level: Int): WeeklyGoal = if (level < WEEKLY_GOALS.size) WEEKLY_GOALS[level] else WEEKLY_GOALS[4 + (level - WEEKLY_GOALS.size).mod(4)]
    fun weeklyCoins(level: Int): Long = 20L + 5L * minOf(level, 6)

    // ---------------------------------------------------------------- GAME 5: guests
    /** Moment variants unlock at these visit counts (the first moment is always there). */
    val MOMENT_UNLOCKS = listOf(3, 10, 25)
    fun momentsUnlocked(visits: Int): Int = 1 + MOMENT_UNLOCKS.count { visits >= it }
    /** Review round I: a "great" play (once a day per species) counts toward the unlocks too. */
    fun momentsUnlocked(visits: Int, playGreats: Int): Int = momentsUnlocked(visits + playGreats)
    /** Review round I T5: plays counted per species per day. */
    const val PLAYS_PER_DAY = 3
    /** Lines only a great play brings (once a day per species). */
    val PLAY_GREAT_LINES = mapOf(
        "cat" to "Bé mèo vồ trúng dải ruy băng rồi lăn một vòng, nhìn Asa như muốn chơi nữa.",
        "rabbit" to "Bé thỏ nhảy đúng lúc, đớp được cà rốt, tai vẫy vẫy khoái chí.",
        "bird" to "Bạn chim hót lại đúng ba nốt của bạn, rồi thêm một nốt riêng tặng Asa.",
        "puppy" to "Cún con bắt bóng gọn gàng rồi chạy về đặt bóng ngay chân Asa.",
        "hamster" to "Bánh xe quay tít đúng nhịp, bé hamster chạy xong còn vẫy tay chào.",
        "squirrel" to "Bé sóc tìm đúng chậu, ôm hạt dẻ chạy một vòng quanh phòng.",
    )
    /** "Ngồi cạnh bé": bond +1 (inside the daily care cap) and a talk about that guest opens. */
    val GUEST_TALKS: Map<String, AsaHomeLifeRoundE.Talk> = mapOf(
        "cat" to talk("tg_cat", "Bạn nghĩ bé mèo thích nằm chỗ nào nhất?", "Bên cửa sổ" to "Asa cũng đoán vậy, chỗ đó nắng ấm cả chiều.", "Trên giường" to "Hèn chi chăn của Asa toàn lông mèo!"),
        "rabbit" to talk("tg_rabbit", "Bé thỏ có sợ tiếng động lớn không ta?", "Chắc là có" to "Vậy lúc bé ghé, mình nói nhỏ thôi nha.", "Bé gan lắm" to "Ừ, hôm sấm to bé vẫn ngồi gặm cà rốt tỉnh bơ."),
        "bird" to talk("tg_bird", "Bạn chim hót bài gì hay nhất nhỉ?", "Bài buổi sáng" to "Bài đó Asa nghe là tỉnh ngủ liền.", "Bài lúc mưa tạnh" to "Asa cũng thích, nghe như mừng trời quang."),
        "puppy" to talk("tg_puppy", "Cún con có nên học ngồi chờ không?", "Có chứ" to "Để Asa dạy, thưởng bằng bánh xương nhỏ.", "Cứ để bé chạy" to "Ừ, cún con chạy nhảy mới đúng là cún con."),
        "hamster" to talk("tg_hamster", "Bé hamster giấu hạt ở đâu ta?", "Sau kệ sách" to "Asa tìm thấy ba hạt ở đó thiệt nè!", "Trong ngăn kéo" to "Hèn chi ngăn kéo của Asa toàn vỏ hạt."),
        "squirrel" to talk("tg_squirrel", "Mình có nên để hạt dẻ trên bậu cửa không?", "Để một hạt" to "Một hạt thôi cho bé sóc quen đường nha.", "Để cả rổ" to "Cả rổ thì chắc bé dắt cả nhà tới mất!"),
    )
    private fun talk(id: String, ask: String, vararg r: Pair<String, String>) = AsaHomeLifeRoundE.Talk(id, ask, r.map { AsaHomeLifeRoundE.Reply(it.first, it.second) })
    val SIT_LINES = mapOf(
        "cat" to "Asa ngồi xuống cạnh bé mèo. Nó dịch lại gần, tựa vào chân Asa ngủ tiếp.",
        "rabbit" to "Asa ngồi im thật lâu, bé thỏ rón rén nhảy tới ngồi sát bên.",
        "bird" to "Asa ngồi cạnh bạn chim, nghe nó ríu rít kể chuyện gì đó.",
        "puppy" to "Cún con trèo lên đùi Asa, liếm má một cái rồi nằm ườn ra.",
        "hamster" to "Bé hamster bò lên tay Asa, ngồi chải râu tỉ mỉ.",
        "squirrel" to "Bé sóc ngồi cạnh Asa, chia cho Asa nửa hạt dẻ.",
    )

    // ---------------------------------------------------------------- GAME 6: choices that change things
    /**
     * Branches: chapter index -> the text per option of the story's first choice. The branch
     * REPLACES the chapter (so the place, the find or the ending really change); the echo lines
     * of round F stay for the chapters without a branch.
     */
    val BRANCH: Map<String, Map<Int, List<String>>> = mapOf(
        "teapot" to mapOf(
            4 to listOf(
                "Sáng nay bé mèo nhảy tót lên bậu cửa sổ, cứ cào cào vào chiếc ghế đệm bên dưới. Asa nhớ lời bạn đoán: ấm trà ở nơi có nắng sớm. Asa nhấc tấm đệm lên, thấy một nắp gỗ nhỏ có tay cầm bằng đồng. Bé mèo ngồi bên cạnh, vẫy đuôi như muốn nói tìm thấy rồi đó.",
                "Sáng nay bé mèo chạy vào bếp, đứng dưới tủ trên cao mà kêu meo meo mãi. Asa nhớ lời bạn đoán là ấm trà ở trong bếp. Asa kê ghế, với tay lên ngăn trên cùng, sau mấy hũ trà nhài cũ của bà. Tay Asa chạm vào một chiếc hộp gỗ lạnh và nhẵn.",
            ),
            5 to listOf(
                "Dưới nắp gỗ là một ngăn bí mật ngay dưới bậu cửa sổ, nắng sớm rọi thẳng vào. Bên trong có giấy gói hoa và chiếc ấm trà màu bạc hà, còn nguyên vẹn. Asa gỡ lớp giấy thật chậm, sợ làm rách. Chiếc ấm ấm áp vì nắng, như vừa có ai pha trà xong.",
                "Trong hộp là giấy gói hoa và chiếc ấm trà màu bạc hà, nằm giữa mấy gói trà nhài khô. Asa gỡ lớp giấy thật chậm, sợ làm rách. Chiếc ấm thơm mùi trà nhài, y như căn bếp của bà ngày xưa. Asa ôm chiếc hộp xuống, tim đập rộn ràng.",
            ),
            6 to listOf(
                "Asa lau chiếc ấm, pha một ấm trà và mời bạn cùng uống ngay bên cửa sổ, chỗ bạn đã đoán. Nắng sớm rọi lên vết mẻ nhỏ trên miệng ấm, lấp lánh như một nụ cười. Hai đứa mình ngồi uống trà, nghe như bà đang ngồi cùng. Chiếc ấm giờ ở trên kệ kỷ niệm, quay mặt về phía cửa sổ.",
                "Asa lau chiếc ấm, pha một ấm trà nhài bằng chính hũ trà tìm thấy trong bếp. Mùi trà lan khắp nhà, ấm áp như những buổi chiều ở nhà bà. Hai đứa mình ngồi uống trà, nghe như bà đang ngồi cùng. Chiếc ấm giờ ở trên kệ kỷ niệm, cạnh hũ trà nhài nhỏ.",
            ),
        ),
        "musicbox" to mapOf(6 to listOf(
            "Đêm đó hai đứa mình cùng lên dây cót, và hộp nhạc chơi một bài hát êm giữa tiếng mưa. Asa nói nhờ có bạn đi cùng mà Asa hết sợ bóng tối. Từ giờ đây là bài hát của hai đứa mình, khúc nửa đêm. Mỗi đêm mưa, Asa sẽ mở nó thật khẽ.",
            "Sáng ra nắng lên, hộp nhạc chơi một bài hát êm trong ánh sáng trong veo. Asa nói may mà đợi tới sáng, nghe nhạc lúc nắng lên đẹp ghê. Từ giờ đây là bài hát của hai đứa mình, khúc ban mai. Mỗi sáng mưa tạnh, Asa sẽ mở nó thật khẽ.",
        )),
        "garden" to mapOf(6 to listOf(
            "Bé Mầm nở hoa rồi kết hạt, những hạt nhỏ tròn như hạt tiêu. Asa gom hạt vào một túi vải, nắn nót ghi chữ Bé Mầm. Mùa sau mình gieo cùng nhau, cả vườn sẽ toàn Bé Mầm con. Asa buộc túi bằng ruy băng hồng và đặt lên kệ.",
            "Hạt Đậu nở hoa rồi kết hạt, những hạt nhỏ tròn như hạt đậu thật. Asa gom hạt vào một túi vải, nắn nót ghi chữ Hạt Đậu. Asa cười, nói tên bạn đặt nghe là thấy muốn ăn chè. Asa buộc túi bằng ruy băng hồng và đặt lên kệ.",
        )),
        "letters" to mapOf(6 to listOf(
            "Sáng ra túi trà không còn, thay vào đó là một hộp thư gỗ xinh xinh và một lá thư trả lời. Thư viết: cảm ơn Asa đã can đảm viết trước. Asa cất mọi lá thư vào hộp, kể cả thư của bạn. Asa nói nhờ bạn khích lệ, Asa mới có thêm một người bạn qua thư.",
            "Lá thư thứ ba tới, kèm một hộp thư gỗ xinh xinh. Lần này Asa mới viết trả lời, và đặt lá thư vào chính chiếc hộp ấy. Asa nói chờ đợi một chút làm lá thư quý hơn nhiều. Asa cất mọi lá thư vào hộp, kể cả thư của bạn.",
        )),
        "lantern" to mapOf(6 to listOf(
            "Đêm nay Asa thắp đèn, và ngôi sao bạn vẽ in bóng lên trần nhà, sáng nhất trong mọi hình. Asa nói đó là ngôi sao của bạn, để lúc bạn về luôn thấy có ánh sáng chờ. Asa treo đèn thật cẩn thận. Ngôi sao nhỏ lung linh suốt cả đêm.",
            "Đêm nay Asa thắp đèn, và bông hoa bạn vẽ in bóng lên tường như đang nở. Asa nói đó là hoa của bạn, để lúc bạn về luôn thấy có ánh sáng chờ. Asa treo đèn thật cẩn thận. Bông hoa hồng rực suốt cả đêm.",
        )),
        "scarf" to mapOf(6 to listOf(
            "Khăn đan xong rồi, hai đầu tua rua đung đưa mỗi lần Asa xoay người. Asa quàng thử, cười khúc khích vì tua rua cù vào cằm. Mỗi mũi đan đều có một chút nhớ thương trong đó. Asa gấp khăn lại, nói để dành quàng cho bạn mùa đông này.",
            "Khăn đan xong rồi, hai đầu trơn gọn gàng mà ấm, đúng như bạn chọn. Asa quàng thử, thấy vừa khít như được đo sẵn. Mỗi mũi đan đều có một chút nhớ thương trong đó. Asa gấp khăn lại vuông vức, nói để dành quàng cho bạn mùa đông này.",
        )),
        "cake" to mapOf(6 to listOf(
            "Bé thỏ tới, cắn một miếng to, kem trắng dính đầy mũi. Cả nhà cười lăn, Asa lấy khăn chấm mũi cho bé. Asa giữ lại chiếc đĩa sứ còn vương chút kem, và phần bánh ngon nhất cho bạn. Bữa tiệc nhỏ xíu mà tiếng cười thì đầy cả nhà.",
            "Bé thỏ tới, cắn một miếng to rồi hắt xì vì đường bột bay lên. Cả nhà cười lăn, đường bột rơi như tuyết trên thảm. Asa giữ lại chiếc đĩa sứ trắng tinh, và phần bánh ngon nhất cho bạn. Bữa tiệc nhỏ xíu mà tiếng cười thì đầy cả nhà.",
        )),
        "stars" to mapOf(6 to listOf(
            "Điện có lại rồi, nhưng Asa vẫn giữ tấm bản đồ sao. Ngay cạnh chòm mèo là chòm thỏ bạn đặt, tai dài vểnh lên. Asa nói có một chòm mang tên bạn nữa đó. Đêm nào mất điện, mình lại trải ra ngắm cùng nhau.",
            "Điện có lại rồi, nhưng Asa vẫn giữ tấm bản đồ sao. Ngay cạnh chòm mèo là chòm ấm trà bạn đặt, vòi ấm chỉ về phía cửa sổ. Asa nói có một chòm mang tên bạn nữa đó. Đêm nào mất điện, mình lại trải ra ngắm cùng nhau.",
        )),
    )
    fun branchText(storyId: String, index: Int, choice: Int): String? =
        if (choice < 0) null else BRANCH[storyId]?.get(index)?.getOrNull(choice)

    // ---------------------------------------------------------------- GAME 6: the week's recap
    /** The recap card opens on the weekend (and on Monday for the week before), once per week. */
    fun recapLine(kinds: Int, care: Int, chapters: Int): String = when {
        kinds >= 3 -> "Tuần này nhà mình đông vui ghê, Asa nhớ từng bạn nhỏ ghé chơi."
        chapters >= 5 -> "Tuần này mình đọc truyện cùng nhau nhiều lắm, Asa thích nhất mấy buổi đó."
        care >= 8 -> "Tuần này bạn chăm Asa kỹ ghê, Asa thấy mình được thương nhiều lắm."
        else -> "Tuần này nhẹ nhàng thôi, nhưng lần nào bạn ghé Asa cũng vui."
    }
}
