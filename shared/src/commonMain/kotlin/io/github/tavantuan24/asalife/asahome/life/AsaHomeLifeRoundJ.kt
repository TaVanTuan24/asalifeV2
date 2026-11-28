package io.github.tavantuan24.asalife.asahome.life

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Review round J: the Tết chain (mâm ngũ quả, the mai vase, lì xì on mùng 1 + a Tết chapter),
 * Asa's monthly project ("Dự án của Asa"), story cycle 2 (epilogues that remember choices across
 * stories through flags), the album's moments with real dates and lines, skill counters that unlock
 * things, a daily favourite, the rain visitor, and the weekly loop that pays on completion.
 *
 * Like round G-I, only constants and nested types of the other content objects are used at init.
 */
object AsaHomeLifeRoundJ {

    // ---------------------------------------------------------------- 1. the Tết chain
    /** The chain runs from 10 days before Tết (mùng 1) through mùng 3 (lunar dates: RoundF.TET_DATES). */
    const val TET_BEFORE = 10
    const val TET_AFTER = 2
    fun tetDate(date: LocalDate): LocalDate? = AsaHomeLifeRoundF.TET_DATES.map { LocalDate.parse(it) }
        .firstOrNull { t -> date >= t.minus(DatePeriod(days = TET_BEFORE)) && date <= t.plus(DatePeriod(days = TET_AFTER)) }
    fun inTetChain(date: LocalDate): Boolean = tetDate(date) != null
    /** Days from mùng 1 (-10..2); null outside the chain. */
    fun tetOffset(date: LocalDate): Int? = tetDate(date)?.let { (date.toEpochDays() - it.toEpochDays()).toInt() }
    fun tetKey(year: Int) = "tet|$year"
    /** "Mùng 1".."Mùng 3", "Giao thừa" (the eve), "Còn N ngày nữa là Tết". */
    fun lunarLabel(off: Int): String = when {
        off >= 0 -> "Mùng ${off + 1}"
        off == -1 -> "Giao thừa"
        else -> "Còn ${-off} ngày nữa là Tết"
    }
    fun lunarLabelEn(off: Int): String = when {
        off >= 0 -> "Day ${off + 1} of Tết"
        off == -1 -> "New Year's Eve"
        else -> "${-off} days to Tết"
    }

    /** The tray: one fruit a day by a tap; full at 5, two extras after that (5-7 taps). */
    data class Fruit(val id: String, val name: String, val nameEn: String, val line: String)
    const val TRAY_FULL = 5
    val FRUITS = listOf(
        Fruit("buoi", "Bưởi", "Pomelo", "Quả bưởi to tròn đặt chính giữa mâm trước nha, bưởi là đầy đặn đó."),
        Fruit("chuoi", "Nải chuối xanh", "Green bananas", "Nải chuối xanh ôm lấy cả mâm, như hai bàn tay che chở."),
        Fruit("quyt", "Quýt", "Tangerines", "Mấy quả quýt vàng óng, Asa chọn quả còn nguyên lá cho may mắn."),
        Fruit("hong", "Hồng đỏ", "Persimmons", "Thêm hồng đỏ cho mâm thêm ấm, nhìn là thấy Tết liền."),
        Fruit("thanh_long", "Thanh long", "Dragon fruit", "Đủ năm thứ quả rồi! Mâm ngũ quả nhà mình đẹp ghê chưa."),
        Fruit("dua_hau", "Dưa hấu", "Watermelon", "Một quả dưa hấu đặt bên cạnh, mong năm mới ruột đỏ như son."),
        Fruit("nho", "Chùm nho", "Grapes", "Chùm nho xanh cuối cùng, mâm của mình đầy ắp luôn rồi nè."),
    )
    val TRAY_MAX = FRUITS.size

    /** The mai vase (approved art tet_mai_vase) waits by Asa until the player places it. */
    const val VASE_LINE = "Cành mai vàng đặt ở đó là đẹp nhất, cả phòng bừng lên luôn."

    /** Lì xì on mùng 1 (still open on mùng 2-3 if missed): one of three envelopes, once a year. */
    data class Envelope(val id: String, val name: String, val nameEn: String, val line: String)
    val ENVELOPES = listOf(
        Envelope("mai", "Phong bao hoa mai", "Apricot blossom envelope", "Phong bao hoa mai là Asa tự vẽ đó. Chúc bạn năm mới nở rộ như mai."),
        Envelope("ca_chep", "Phong bao cá chép", "Carp envelope", "Cá chép vượt vũ môn nè. Chúc bạn năm nay việc gì cũng vượt qua nhẹ tênh."),
        Envelope("den_long", "Phong bao đèn lồng", "Lantern envelope", "Đèn lồng đỏ cho năm mới sáng đường. Asa mong năm nay bạn luôn có Asa bên cạnh."),
    )
    const val LIXI_COINS_MIN = 30L
    const val LIXI_COINS_SPAN = 21
    fun lixiKey(userId: String, year: Int) = "asahome:tet_lixi:$userId:$year"
    val TET_KEEPSAKE = AsaHomeLifeContent.Keepsake("ev_tet_lixi", "Phong bao lì xì của Asa", "Asa's lucky envelope", "Nhận lì xì của Asa sáng mùng 1", "Asa's lucky money on Tết morning")

    /** The Tết chapter (told with the lì xì): 4 sentences and one choice, its echo said after. */
    const val TET_CHAPTER_TITLE = "Sáng mùng một"
    const val TET_CHAPTER = "Sáng mùng một, Asa dậy thật sớm, thắt nơ hồng và đứng chờ bạn bên mâm ngũ quả. Ngoài cửa sổ có tiếng pháo hoa xa xa còn sót lại từ đêm giao thừa. Chậu mai vàng nở bung mấy bông, đèn lồng đỏ khẽ đung đưa trên tường. Asa hỏi nhỏ: năm nay mình cùng nhau làm điều gì đầu tiên nhé?"
    const val TET_ASK = "Điều đầu tiên của năm mới?"
    val TET_OPTIONS = listOf("Đi hái lộc", "Viết điều ước")
    val TET_ECHO = listOf(
        "Asa cài một nhành lộc non lên bậu cửa sổ, nói cả năm nay nhà mình sẽ xanh tươi như vậy.",
        "Asa viết điều ước lên mảnh giấy đỏ, gấp lại thật nhỏ rồi cất dưới mâm ngũ quả. Bí mật nha.",
    )

    /** Asa's Tết lines by phase: preparing, the eve, the first three days. */
    val TET_LINES_BEFORE = listOf(
        "Sắp Tết rồi, Asa dọn nhà sạch bong để đón năm mới nè.",
        "Mình chuẩn bị mâm ngũ quả từng chút một nha, mỗi ngày một thứ.",
        "Asa đang chăm chậu mai nhỏ, mong Tết này nở thật nhiều bông.",
        "Năm nay Asa muốn treo thật nhiều đèn lồng đỏ.",
    )
    val TET_LINES_EVE = listOf(
        "Đêm nay giao thừa rồi! Asa muốn đón năm mới cùng bạn.",
        "Năm cũ sắp qua, cảm ơn bạn đã ở bên Asa cả năm nay.",
    )
    val TET_LINES_DAYS = listOf(
        "Chúc mừng năm mới! Chúc bạn an khang, ăn ngon ngủ kỹ.",
        "Ngày Tết chỉ cần ở bên người thương là đủ vui rồi.",
        "Asa thắt nơ hồng mới nè, bạn thấy xinh không?",
        "Năm nay mình cùng nhau làm thật nhiều điều nhỏ xinh nha.",
    )
    fun tetLines(off: Int): List<String> = when {
        off >= 0 -> TET_LINES_DAYS
        off == -1 -> TET_LINES_EVE
        else -> TET_LINES_BEFORE
    }

    // ---------------------------------------------------------------- 2. Dự án của Asa (monthly)
    /** Asa works at it by herself at these hours (reusing a prop + pose + an emote). */
    data class Project(
        val id: String, val name: String, val nameEn: String, val stages: List<String>, val stagesEn: List<String>,
        val keepsake: AsaHomeLifeContent.Keepsake, val closing: String, val stageLines: List<String>,
        val prop: String, val pose: String, val emote: String,
    )
    val PROJECTS = listOf(
        Project("window_garden", "Vườn nhỏ bên cửa sổ", "A window garden",
            listOf("Gieo hạt", "Nảy mầm", "Ra lá", "Nụ đầu tiên", "Vườn nở hoa"),
            listOf("Sowing", "Sprouting", "Leaves", "The first bud", "In bloom"),
            AsaHomeLifeContent.Keepsake("proj_window_garden", "Chậu hoa bên cửa sổ", "Window flower pot", "Cùng Asa làm vườn nhỏ bên cửa sổ", "Asa's window garden project"),
            "Vườn nhỏ bên cửa sổ nở hoa rồi! Mỗi lần bạn chăm Asa là một lần Asa tưới cho nó đó.",
            listOf("Asa gieo mấy hạt giống vào chậu bên cửa sổ rồi nè.", "Mầm non nhú lên rồi, bé xíu mà xanh ghê!", "Cây ra lá thật rồi, Asa đếm được bốn chiếc.", "Có một nụ hoa nhỏ xíu, Asa hồi hộp quá."),
            "plant", "water", "sparkle"),
        Project("scarf", "Đan khăn len", "Knitting a scarf",
            listOf("Chọn len", "Mũi đầu tiên", "Được một nửa", "Gần xong rồi", "Khăn hoàn thành"),
            listOf("Picking yarn", "The first stitches", "Halfway", "Almost done", "Finished"),
            AsaHomeLifeContent.Keepsake("proj_scarf", "Khăn len Asa tự đan", "Asa's hand-knit scarf", "Cùng Asa đan xong một chiếc khăn", "Asa's knitting project"),
            "Xong rồi! Chiếc khăn len đầu tiên Asa tự đan, hơi lệch một chút nhưng ấm lắm.",
            listOf("Asa chọn được cuộn len màu hồng đào rồi.", "Mũi đan đầu tiên! Hơi chặt tay nhưng Asa sẽ quen dần.", "Được nửa chiếc khăn rồi nè, dài tới đầu gối luôn.", "Chỉ còn vài hàng nữa thôi, Asa đan tối nay nhé."),
            "sofa", "sit", "heart"),
        Project("song", "Sáng tác một bài hát", "Composing a song",
            listOf("Tìm giai điệu", "Viết lời đầu", "Đoạn điệp khúc", "Tập hát", "Bài hát hoàn thành"),
            listOf("Finding a tune", "The first verse", "The chorus", "Rehearsing", "Finished song"),
            AsaHomeLifeContent.Keepsake("proj_song", "Bản nhạc của Asa", "Asa's song sheet", "Cùng Asa viết xong một bài hát", "Asa's song project"),
            "Bài hát của Asa xong rồi! Asa hát tặng bạn nghe nha, tên bài là \"Nhà mình\".",
            listOf("Asa ngân nga được một giai điệu nhỏ, nghe dễ thương ghê.", "Asa viết được câu đầu tiên rồi: \"Có một căn nhà nhỏ...\"", "Điệp khúc xong rồi! Asa hát đi hát lại hoài.", "Asa tập hát cả bài, chỉ còn chỗ nốt cao hơi run."),
            "table", "read", "note"),
    )
    /** Points to reach stage 1..5 (5 = complete). Review round K: Asa earns one point per work slot
     *  (WORK_HOURS) a day by herself; the player's care adds a bonus (RoundK.CARE_BONUS_PER_DAY). */
    val STAGE_AT = AsaHomeLifeRoundK.STAGE_AT
    /** Most points a day: the work slots plus the care bonus. */
    val PROJECT_PER_DAY: Int get() = WORK_HOURS.size + AsaHomeLifeRoundK.CARE_BONUS_PER_DAY
    /** Asa works on it by herself in these hours (engine schedule slots).
     *  Review round O P1 2: the evening slot is 19:00 (was 20:00), so an evening player opening at
     *  19:05 sees Asa work live instead of only reading that she worked. */
    val WORK_HOURS = listOf(10, 15, 19)
    /** Review round K: from 2027-01 the rotation has a 4th project (earlier months keep their project). */
    const val FOUR_FROM = "2027-01"
    fun projectsFor(month: String): List<Project> = if (month >= FOUR_FROM) PROJECTS + AsaHomeLifeRoundK.CRANES else PROJECTS
    fun projectFor(month: String): Project {
        val y = month.substringBefore('-').toIntOrNull() ?: 0
        val m = month.substringAfter('-').toIntOrNull() ?: 1
        // review round O P3 8: June / September / December have a seasonal project (from 2027-06)
        AsaHomeLifeRoundO.seasonalFor(month)?.let { return it }
        val all = projectsFor(month)
        return all[(y * 12 + m - 1).mod(all.size)]
    }
    /** Stage 1..5 for [points]. */
    fun stageOf(points: Int): Int = STAGE_AT.count { points >= it }
    val PROJECT_KEEPSAKES = PROJECTS.map { it.keepsake } + AsaHomeLifeRoundK.CRANES.keepsake

    // ---------------------------------------------------------------- 3. story cycle 2 (epilogues)
    /** A story's choice sets a flag; the epilogues read flags of OTHER stories too. */
    fun storyFlag(storyKey: String, option: Int) = "story_${storyKey.replace("#", "_")}_$option"
    data class Epilogue(val title: String, val own: List<String>, val crossFrom: String, val cross: List<String>, val close: String)
    /** Cycle 2: each story is told again as ONE epilogue chapter per day (not a repeat of the 7). */
    val EPILOGUES: Map<String, Epilogue> = mapOf(
        "teapot" to Epilogue("Một năm sau: ấm trà của bà",
            listOf("Ấm trà bạc hà vẫn đứng bên cửa sổ, đúng chỗ bạn từng đoán.", "Hũ trà nhài tìm thấy trong bếp năm nào giờ đã vơi một nửa."),
            "cake", listOf("Asa pha trà mời bạn, kèm một miếng bánh phủ kem như hôm sinh nhật.", "Asa pha trà mời bạn, kèm một miếng bánh rắc đường như hôm sinh nhật."),
            "Asa nói mỗi lần rót trà là thấy bà và bạn ngồi cùng một bàn."),
        "musicbox" to Epilogue("Một năm sau: hộp nhạc",
            listOf("Đêm mưa, hộp nhạc lại kêu, và lần này Asa không sợ nữa vì nhớ có bạn đi cùng.", "Sáng mưa, hộp nhạc lại kêu, Asa mỉm cười vì biết chờ tới sáng là đúng."),
            "stars", listOf("Giai điệu ấy giờ Asa gọi là bài của chòm thỏ.", "Giai điệu ấy giờ Asa gọi là bài của chòm ấm trà."),
            "Asa lên dây cót, để bài hát chạy hết một vòng cho bạn nghe."),
        "garden" to Epilogue("Một năm sau: khu vườn",
            listOf("Bé Mầm giờ cao tới bậu cửa, lá to bằng bàn tay Asa.", "Hạt Đậu giờ cao tới bậu cửa, leo cả lên song cửa sổ."),
            "teapot", listOf("Asa tưới cây bằng chính ấm trà bên cửa sổ, nước còn thoảng mùi bạc hà.", "Asa tưới cây bằng bình nhỏ trong bếp, chỗ tìm ra hũ trà nhài hôm nào."),
            "Asa nói khu vườn này lớn lên cùng với hai đứa mình."),
        "letters" to Epilogue("Một năm sau: những lá thư",
            listOf("Hộp thư gỗ giờ đầy thư, lá đầu tiên là lá Asa viết ngay hôm đó.", "Hộp thư gỗ giờ đầy thư, lá đầu tiên là lá Asa đợi thêm một ngày mới viết."),
            "musicbox", listOf("Có một lá Asa viết về đêm hai đứa đi theo tiếng nhạc.", "Có một lá Asa viết về buổi sáng nghe hộp nhạc lúc nắng lên."),
            "Asa đọc lại từng lá, rồi viết thêm một lá mới gửi bạn."),
        "lantern" to Epilogue("Một năm sau: đèn lồng giấy",
            listOf("Ngôi sao trên đèn lồng đã phai màu, nhưng bóng của nó vẫn in lên trần nhà.", "Bông hoa trên đèn lồng đã phai màu, nhưng bóng của nó vẫn nở trên tường."),
            "garden", listOf("Asa treo đèn ngay cạnh Bé Mầm, cho cây có ánh sáng ban đêm.", "Asa treo đèn ngay cạnh Hạt Đậu, cho cây có ánh sáng ban đêm."),
            "Asa nói đèn lồng này sẽ thắp mỗi mùa trăng, năm nào cũng vậy."),
        "scarf" to Epilogue("Một năm sau: chiếc khăn len",
            listOf("Chiếc khăn có tua rua giờ hơi xù, Asa quấn nó mỗi sáng se lạnh.", "Chiếc khăn trơn giờ mềm hẳn ra, Asa quấn nó mỗi sáng se lạnh."),
            "letters", listOf("Asa gói một lá thư vào khăn, như hồi viết thư trả lời ngay hôm ấy.", "Asa gói một lá thư vào khăn, lá thư đã kiên nhẫn chờ thêm một ngày."),
            "Asa nói năm nay sẽ đan thêm một chiếc nữa, lần này cho bạn."),
        "cake" to Epilogue("Một năm sau: chiếc bánh",
            listOf("Sinh nhật năm nay Asa lại phủ kem, mỏng như mây y như năm ngoái.", "Sinh nhật năm nay Asa lại rắc đường, trắng như tuyết y như năm ngoái."),
            "lantern", listOf("Bánh có cắm một ngôi sao giấy, giống ngôi sao trên đèn lồng.", "Bánh có cắm một bông hoa giấy, giống bông hoa trên đèn lồng."),
            "Bé thỏ lại tới, lần này ngồi ngoan chờ phần bánh của mình."),
        "stars" to Epilogue("Một năm sau: bản đồ sao",
            listOf("Trên bản đồ sao, chòm thỏ bạn đặt giờ có thêm một chú thỏ con.", "Trên bản đồ sao, chòm ấm trà bạn đặt giờ có thêm một chiếc tách nhỏ."),
            "scarf", listOf("Asa quấn chiếc khăn có tua rua ra ban công ngắm sao.", "Asa quấn chiếc khăn trơn ra ban công ngắm sao."),
            "Asa nói ngôi sao sáng nhất đêm nay mang tên bạn."),
    )
    /** The epilogue text of [storyId] for the player's own pick and the cross story's pick. */
    fun epilogueText(storyId: String, ownPick: Int, crossPick: Int): String? {
        val e = EPILOGUES[storyId] ?: return null
        val own = e.own.getOrElse(ownPick.coerceAtLeast(0)) { e.own.first() }
        val cross = if (crossPick >= 0) e.cross.getOrNull(crossPick).orEmpty() else ""
        return listOf(own, cross, e.close).filter { it.isNotEmpty() }.joinToString(" ")
    }
    /** In cycle 2 a story is ONE epilogue chapter (finishing it pays like a story). */
    const val EPILOGUE_CHAPTERS = 1

    // ---------------------------------------------------------------- G1: album moments
    /** The written line for each species' moment step (3 steps x 6 species = 18). */
    val MOMENT_LINES: Map<String, List<String>> = mapOf(
        "cat" to listOf("Bé mèo cuộn tròn ngủ trên thảm, đuôi quấn quanh chân.", "Bé mèo dụi đầu vào tay Asa, rừ rừ như cái máy nhỏ.", "Bé mèo nằm ngửa phơi bụng, tin Asa tuyệt đối rồi."),
        "rabbit" to listOf("Bé thỏ ngồi gặm cỏ, tai vểnh nghe ngóng.", "Bé thỏ nhảy một vòng quanh Asa rồi ngồi sát lại.", "Bé thỏ nằm duỗi dài ngủ, chân sau giật giật như đang mơ chạy."),
        "bird" to listOf("Bạn chim đậu trên hàng rào, nghiêng đầu nhìn Asa.", "Bạn chim hót một bài dài, Asa vỗ tay theo nhịp.", "Bạn chim đậu lên vai Asa, rỉa nhẹ một lọn tóc."),
        "puppy" to listOf("Cún con ngồi ngoan chờ trước cửa, đuôi quét sàn.", "Cún con tha bóng tới đặt ngay chân Asa.", "Cún con ngủ gục đầu lên dép của Asa."),
        "hamster" to listOf("Bé hamster nhét đầy hạt vào hai má phúng phính.", "Bé hamster chạy bánh xe, chạy xong còn vẫy tay.", "Bé hamster cuộn tròn ngủ trong lòng bàn tay Asa."),
        "squirrel" to listOf("Bé sóc ôm hạt dẻ ngồi trên bậu cửa.", "Bé sóc giấu hạt vào chậu cây, rồi quên mất chỗ.", "Bé sóc chui vào túi áo Asa, chỉ lòi cái đuôi ra."),
    )

    // ---------------------------------------------------------------- G2: weekly sets + stamps
    data class FurnitureSet(val id: String, val name: String, val nameEn: String, val pieces: List<String>)
    /** After the reading nook (round I): a tea corner, a rain nook; then they repeat. */
    val SETS = listOf(
        FurnitureSet(AsaHomeLifeRoundI.SET_ID, AsaHomeLifeRoundI.SET_NAME, AsaHomeLifeRoundI.SET_NAME_EN, AsaHomeLifeRoundI.SET_PIECES),
        FurnitureSet("tea", "Góc trà chiều", "Tea corner", listOf("table_coffee_wood", "chair_cushion_pink", "lamp_round_table", "plant_small_b")),
        FurnitureSet("rain", "Góc nghe mưa", "Rain nook", listOf("bench_cushion_butter", "rug_rounded_lavender", "lamp_wall", "radio_retro")),
    )
    /** Review round K: six sets (24 weeks) before one comes back. */
    val ALL_SETS: List<FurnitureSet> get() = SETS + AsaHomeLifeRoundK.SETS_MORE
    /** The n-th completed week's piece (0-based): set (n / 4) % 6, piece n % 4. */
    fun setFor(n: Int): FurnitureSet = ALL_SETS[(n / 4).mod(ALL_SETS.size)]
    fun pieceFor(n: Int): String = setFor(n).pieces[n.mod(4)]
    /** A stamp is named after the goal it marks (variants by week). */
    private val STAMP_NAMES = mapOf(
        "kinds" to listOf("Tem Nhà đông vui", "Tem Bạn nhỏ bốn phương"),
        "visits" to listOf("Tem Cửa luôn mở", "Tem Khách quen"),
        "fav" to listOf("Tem Món khoái khẩu", "Tem Bàn tay khéo"),
        "tea_perfect" to listOf("Tem Ấm trà hoàn hảo", "Tem Hương trà nhài"),
        "read_days" to listOf("Tem Góc đọc sách", "Tem Trang sách nhỏ"),
        "decorate" to listOf("Tem Căn phòng xinh", "Tem Bày biện"),
        "photo_guests" to listOf("Tem Khoảnh khắc nhỏ", "Tem Tấm ảnh đầu tiên"),
    )
    private val STAMP_NAMES_EN = mapOf(
        "kinds" to "Busy house stamp", "visits" to "Open door stamp", "fav" to "Favourite treat stamp", "tea_perfect" to "Perfect tea stamp",
        "read_days" to "Reading nook stamp", "decorate" to "Pretty room stamp", "photo_guests" to "Little moment stamp",
    )
    fun stampName(metric: String, isoWeek: String): String =
        STAMP_NAMES[metric]?.let { it[AsaHomeLifeRoundG.weekCode(isoWeek).mod(it.size)] } ?: "Tem tuần"
    /** Round L P3 11: the same variant index as [stampName], so each English name has one Vietnamese one. */
    fun stampNameEn(metric: String, isoWeek: String): String =
        AsaHomeLifeRoundL.STAMP_NAMES_EN[metric]?.let { it[AsaHomeLifeRoundG.weekCode(isoWeek).mod(it.size)] } ?: (STAMP_NAMES_EN[metric] ?: "Week stamp")
    fun stampNameEn(metric: String): String = STAMP_NAMES_EN[metric] ?: "Week stamp"

    // ---------------------------------------------------------------- G3: skill counters
    /** Perfect teas unlock a recipe card (5) and a tea set keepsake (15). */
    const val TEA_CARD_AT = 5
    const val TEA_SET_AT = 15
    val SKILL_KEEPSAKES = listOf(
        AsaHomeLifeContent.Keepsake("card_tea_lotus", "Thẻ công thức trà sen", "Lotus tea recipe card", "Pha $TEA_CARD_AT ấm trà hoàn hảo", "Brew $TEA_CARD_AT perfect teas"),
        AsaHomeLifeContent.Keepsake("tea_set_porcelain", "Bộ ấm chén sứ men lam", "Blue porcelain tea set", "Pha $TEA_SET_AT ấm trà hoàn hảo", "Brew $TEA_SET_AT perfect teas"),
    )
    /** Review round K: perfect cooks on 3 different days (no reset after a gap) add a dish to Asa's menu. */
    const val COOK_STREAK_STEP = 3
    data class Dish(val id: String, val name: String, val nameEn: String, val line: String)
    val DISHES = listOf(
        Dish("trung_cuon", "Trứng cuộn", "Rolled omelette", "Asa học được món trứng cuộn rồi! Cuộn tròn vàng ươm nè."),
        Dish("chao_ga", "Cháo gà", "Chicken congee", "Món mới: cháo gà! Ăn lúc trời se lạnh là nhất."),
        Dish("banh_flan", "Bánh flan", "Caramel flan", "Món mới: bánh flan! Mềm rung rinh, caramel hơi đắng mà ngon."),
        Dish("com_chien", "Cơm chiên dương châu", "Fried rice", "Món mới: cơm chiên! Asa bỏ thêm đậu Hà Lan cho xanh."),
    )
    /** Guest games grow with friendship: level 0 (<5 visits), 1 (5+: smaller window), 2 (10+: second beat; squirrel 4 pots). */
    fun playLevel(visits: Int): Int = when { visits >= 10 -> 2; visits >= 5 -> 1; else -> 0 }

    // ---------------------------------------------------------------- G4: rain bonus
    /** On a rainy day the cat shelters indoors with its own moment; a frog visits the garden (code-drawn). */
    const val RAIN_CAT_LINE = "Bé mèo chạy vào trú mưa, lông ướt lấm tấm. Asa lấy khăn lau cho bé, bé rừ rừ cảm ơn."
    const val RAIN_VISITOR = "frog"
    const val FROG_LINE = "Có một bạn ếch xanh ngồi dưới lá khoai ngoài vườn kìa! Chỉ trời mưa bạn ấy mới ghé thôi."
    val RAIN_KEEPSAKES = listOf(
        AsaHomeLifeContent.Keepsake("rain_cat_towel", "Khăn lau mưa của bé mèo", "Kitty's rain towel", "Bé mèo trú mưa trong nhà Asa", "The kitty shelters from the rain"),
        AsaHomeLifeContent.Keepsake("frog_leaf", "Lá khoai của bạn ếch", "Frog's taro leaf", "Gặp bạn ếch ngày mưa", "Meet the frog on a rainy day"),
    )

    val KEEPSAKES: List<AsaHomeLifeContent.Keepsake> get() = listOf(TET_KEEPSAKE) + PROJECT_KEEPSAKES + AsaHomeLifeRoundO.SEASONAL_KEEPSAKES + SKILL_KEEPSAKES + RAIN_KEEPSAKES +
        listOf(AsaHomeLifeRoundK.TRAY_KEEPSAKE, AsaHomeLifeRoundK.STREAK_KEEPSAKE) + AsaHomeLifeRoundK.LEVEL_PAYOFFS.map { it.keepsake }
}
