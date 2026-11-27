package io.github.tavantuan24.asalife.asahome.life

import io.github.tavantuan24.asalife.asahome.bridge.AsaHomeAmbient

/**
 * Review round 2 (t283u) content: per-story chapter rules, care outcomes and secret diary pages,
 * guest lures and visit milestones, the "Hôm nay Asa đã…" return card, endless season levels after
 * bond level 7, and the no-coin soft wishes. Vietnamese copy, no dashes, no guilt.
 */
object AsaHomeLifeExtras {
    // ---------------------------------------------------------------- weekly story
    // Review round E: 1 chapter on weekdays, 2 on Saturday and Sunday (see AsaHomeLifeRoundE).
    const val CHAPTERS_WEEKDAY = AsaHomeLifeRoundE.CHAPTERS_WEEKDAY
    const val CHAPTERS_WEEKEND = AsaHomeLifeRoundE.CHAPTERS_WEEKEND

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
    ) + AsaHomeLifeRoundG.PAGES   // round G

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

    // ---------------------------------------------------------------- weather (review r4)
    const val RAIN = "rain"
    const val CLEAR = "clear"
    const val RAIN_PCT = 32

    /** FNV-1a 32 over the chars of [s], unsigned. The engine's RoomGuests.fnv1a is the same hash. */
    fun fnv1a(s: String): Long {
        var h = 0x811C9DC5L
        for (ch in s) {
            h = h xor ch.code.toLong()
            h = (h * 0x01000193L) and 0xFFFFFFFFL
        }
        return h
    }

    /** Review r4: one weather per date ("YYYY-MM-DD"), computed here and sent to the engine. */
    fun weatherFor(date: String): String {
        // Review round H: from June to September the rain comes in short spells (AsaHomeLifeRoundH).
        val d = runCatching { kotlinx.datetime.LocalDate.parse(date) }.getOrNull()
        if (d != null && AsaHomeLifeRoundH.inRainSeason(d)) return if (AsaHomeLifeRoundH.spellDay(d) >= 0) RAIN else CLEAR
        return if (fnv1a(date) % 100 < RAIN_PCT) RAIN else CLEAR
    }

    // ---------------------------------------------------------------- guests from data (review r4)
    /** A lure requirement: at least [min] placed ids starting with one of [prefixes] (minus [exclude]). */
    data class Need(val prefixes: List<String>, val min: Int = 1, val exclude: List<String> = emptyList()) {
        fun count(ids: List<String>): Int = ids.count { id -> id !in exclude && prefixes.any { id.startsWith(it) } }
        fun met(ids: List<String>): Boolean = count(ids) >= min
    }

    data class Souvenir(val id: String, val name: String, val nameEn: String)

    /**
     * One guest species. [needs] null = not lured by furniture (the bird visits the garden).
     * [hours] = AsaHomeAmbient.lighting values it comes in; [rainOk] = it still comes indoors in
     * the rain; [hasSprite] = false keeps it hidden everywhere until its sprite sheet exists.
     */
    data class Guest(
        val kind: String,
        val text: String,
        val textEn: String,
        val keepsake: String,
        val needs: List<Need>?,
        val hours: Set<String>,
        val rainOk: Boolean,
        val hasSprite: Boolean = true,
        val souvenirs: List<Souvenir> = emptyList(),
    )

    /** Review r4: the bunny keeps to daylight (dawn or day), on both sides. */
    val DAYLIGHT: Set<String> = setOf(AsaHomeAmbient.DAWN, AsaHomeAmbient.DAY)
    val ANY_HOUR: Set<String> = AsaHomeAmbient.LIGHTING

    private val CUSHION = listOf("sofa_", "armchair_", "bench_cushion", "chair_cushion")

    val GUESTS = listOf(
        Guest(
            "cat", "Bé mèo thích một tấm thảm mềm và một chỗ ngồi có nệm, ghé cả ban đêm và ngày mưa",
            "The kitty likes a soft rug and a cushioned seat, day or night, rain or shine", "cat_bell",
            listOf(Need(listOf("rug_"), exclude = listOf("rug_doormat")), Need(CUSHION)), ANY_HOUR, rainOk = true,
            souvenirs = listOf(
                Souvenir("sv_cat_yarn", "Cuộn len tí hon", "A tiny ball of yarn"),
                Souvenir("sv_cat_leaf", "Chiếc lá vàng", "A golden leaf"),
                Souvenir("sv_cat_button", "Chiếc cúc áo xanh", "A blue button"),
            ),
        ),
        Guest(
            "rabbit", "Bé thỏ ghé lúc sáng sớm và ban ngày khi trong phòng có từ 3 chậu cây, trời mưa thì ở nhà",
            "The bunny visits at dawn and by day when the room has 3 or more plants, not in the rain", "rabbit_clover",
            listOf(Need(listOf("plant_"), min = 3)), DAYLIGHT, rainOk = false,
            souvenirs = listOf(
                Souvenir("sv_rabbit_daisy", "Bông cúc dại", "A wild daisy"),
                Souvenir("sv_rabbit_carrot", "Củ cà rốt nhỏ", "A little carrot"),
            ),
        ),
        Guest(
            "bird", "Bạn chim ghé vườn vào ngày nắng", "The bird visits the garden on clear days", "bird_feather",
            null, setOf(AsaHomeAmbient.DAY, AsaHomeAmbient.DUSK), rainOk = false,
            souvenirs = listOf(
                Souvenir("sv_bird_seed", "Hạt hướng dương", "A sunflower seed"),
                Souvenir("sv_bird_twig", "Cành cây nhỏ", "A little twig"),
            ),
        ),
        // Review round F (t286u): the puppy (p8 v6, front-facing S) and the hamster (p8 v8) are approved.
        Guest(
            "puppy", "Cún con ghé khi có thảm chùi chân và một băng ghế", "The puppy visits when there is a doormat and a bench", "puppy_ball",
            listOf(Need(listOf("rug_doormat")), Need(listOf("bench_"))), setOf(AsaHomeAmbient.DAWN, AsaHomeAmbient.DAY, AsaHomeAmbient.DUSK),
            rainOk = true, hasSprite = true,
            souvenirs = AsaHomeLifeRoundG.SOUVENIRS["puppy"].orEmpty(),   // round G
        ),
        Guest(
            "hamster", "Bé hamster ghé buổi tối khi có kệ sách và một chồng sách", "The hamster visits in the evening when there is a bookshelf and a stack of books", "hamster_seed",
            listOf(Need(listOf("bookshelf_")), Need(listOf("books_"))), setOf(AsaHomeAmbient.DUSK, AsaHomeAmbient.NIGHT),
            rainOk = true, hasSprite = true,
            souvenirs = AsaHomeLifeRoundG.SOUVENIRS["hamster"].orEmpty(),   // round G
        ),
        Guest(
            // Round F: the squirrel (p8 v9, md5 568147eb) is approved and ships.
            "squirrel", "Sóc nhỏ ghé ban ngày khi có cửa sổ và từ 2 chậu cây", "The squirrel visits by day when there is a window and 2 or more plants", "squirrel_acorn",
            listOf(Need(listOf("window_")), Need(listOf("plant_"), min = 2)), DAYLIGHT,
            rainOk = false, hasSprite = true,
            souvenirs = AsaHomeLifeRoundG.SOUVENIRS["squirrel"].orEmpty(),   // round G
        ),
    )

    /** Guests that may show up now (their sprite exists). */
    val VISIBLE_GUESTS: List<Guest> get() = GUESTS.filter { it.hasSprite }
    val ALBUM_KINDS: List<String> get() = VISIBLE_GUESTS.map { it.kind }
    /** The "every guest" goal keeps its original three, so a new species never takes it away. */
    val GUEST_GOAL_KINDS = listOf("cat", "rabbit", "bird")

    fun guest(kind: String): Guest? = GUESTS.firstOrNull { it.kind == kind }

    data class Lure(val kind: String, val text: String, val textEn: String)

    val LURES: List<Lure> get() = VISIBLE_GUESTS.map { Lure(it.kind, it.text, it.textEn) }

    /** Same rules as the engine's RoomGuests (sent to it as life.guestRules). */
    fun luresMet(furnitureIds: List<String>, includeHidden: Boolean = false): Set<String> =
        GUESTS.filter { (includeHidden || it.hasSprite) && it.needs != null && it.needs.all { n -> n.met(furnitureIds) } }
            .map { it.kind }.toSet()

    /** Review r4: the one hour rule (AsaHomeAmbient.lighting) shared with the engine. */
    fun guestTimeOk(kind: String, lighting: String): Boolean = guest(kind)?.hours?.contains(lighting.uppercase()) ?: false

    /** Review r4: rain blocks only guests that stay outside (bunny, bird); the kitty comes indoors. */
    fun guestWeatherOk(kind: String, raining: Boolean): Boolean = !raining || guest(kind)?.rainOk == true

    /** Review r4: a big potted plant makes the bunny come more often (away visits +15 points). */
    const val RABBIT_PLANT = "plant_potted"
    const val RABBIT_PLANT_BONUS = 15

    /** Review r4: about 5% of counted visits are special and bring a souvenir. */
    const val SPECIAL_VISIT_PCT = 5
    /** Review r4: at most 2 visits per guest per day count toward the milestones. */
    const val COUNTED_VISITS_PER_DAY = 2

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
        if (RABBIT_PLANT in furnitureIds) add("rabbit_plant")
        if (furnitureIds.any { it.startsWith("window_") }) add("window")
    }

    /**
     * Review r4: a guest can come now when its lure is in the room, the hour fits its lighting
     * rule (AsaHomeAmbient.lighting) and the weather lets it in.
     */
    fun guestPossible(caps: Set<String>, hour: Int, raining: Boolean = false): Boolean =
        VISIBLE_GUESTS.any { g ->
            "lure_${g.kind}" in caps && guestTimeOk(g.kind, AsaHomeAmbient.lighting(hour)) && guestWeatherOk(g.kind, raining)
        }

    /** Review r3/r4: can today's room (and weather) support task [taskId]? */
    fun taskPossible(taskId: String, caps: Set<String>, hour: Int, raining: Boolean = false): Boolean = when (taskId) {
        "cook" -> "stove" in caps
        "teddy" -> "teddy" in caps
        "read" -> "book" in caps || "seat" in caps
        "sit" -> "seat" in caps
        "water" -> "plant" in caps
        "guest" -> guestPossible(caps, hour, raining)
        else -> true
    }

    /** Review r4: a wish is offered only when the room and the weather can make it happen. */
    fun wishPossible(w: Wish, caps: Set<String>?, hour: Int, raining: Boolean): Boolean = when (w.needs) {
        "" -> true
        "pet_cat", "pet_rabbit", "pet_bird" -> w.needs.removePrefix("pet_").let { k -> caps == null || ("lure_$k" in caps && guestWeatherOk(k, raining) && guestTimeOk(k, AsaHomeAmbient.lighting(hour))) }
        "window" -> caps == null || "window" in caps
        else -> caps == null || w.needs in caps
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
    const val SEASON_START = 140          // bond level 7 threshold (AsaHomeCompanion.BOND_LEVELS, review r4)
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

    /**
     * Review r4: every season level unlocks a real line pool that Asa then uses when you come home
     * (sent as life.seasonPools). Pools rotate; once unlocked they stay.
     */
    data class SeasonPool(val id: String, val name: String, val nameEn: String, val lines: List<String>, val linesEn: List<String>)

    val SEASON_POOLS = listOf(
        SeasonPool(
            "sp_tea", "Chuyện bên ấm trà", "Tea time talk",
            listOf("Asa pha sẵn trà rồi, ngồi xuống đi nè.", "Hôm nay thử trà hoa cúc nha, thơm lắm.", "Tách này Asa để dành cho bạn đó.", "Uống trà xong mình kể chuyện tiếp nhé."),
            listOf("The tea is ready, come sit.", "Let's try chamomile today, it smells lovely.", "I saved this cup for you.", "Tea first, then stories."),
        ),
        SeasonPool(
            "sp_stars", "Chuyện ngắm sao", "Stargazing talk",
            listOf("Tối qua Asa đếm được mười ngôi sao.", "Nếu trời trong, tối nay mình ngắm sao nha.", "Asa đặt tên một ngôi sao theo tên bạn rồi.", "Sao sáng nhất là sao nhớ nhà đó."),
            listOf("I counted ten stars last night.", "If the sky is clear, let's watch the stars tonight.", "I named a star after you.", "The brightest star is the homesick one."),
        ),
        SeasonPool(
            "sp_garden", "Chuyện khu vườn", "Garden talk",
            listOf("Mấy chậu cây lớn thêm một chút rồi.", "Asa nghe tiếng chim ngoài vườn từ sáng.", "Bạn có thấy lá mới không? Xanh ghê.", "Mai mình tưới cây cùng nhau nha."),
            listOf("The plants grew a little more.", "I heard birds in the garden this morning.", "See the new leaf? So green.", "Let's water the plants together tomorrow."),
        ),
        SeasonPool(
            "sp_cozy", "Chuyện ngày lười", "Lazy day talk",
            listOf("Hôm nay Asa chỉ muốn cuộn tròn trong chăn.", "Ngày chậm rãi cũng là ngày đẹp.", "Mình nghe nhạc nhẹ một lát nha.", "Có bạn ghé là phòng ấm hẳn lên."),
            listOf("Today I just want to curl up in a blanket.", "A slow day is a good day too.", "Let's listen to soft music for a bit.", "The room feels warmer when you visit."),
        ),
    )

    fun seasonPoolFor(n: Int): SeasonPool = SEASON_POOLS[(n - 1).mod(SEASON_POOLS.size)]

    // ---------------------------------------------------------------- "Asa mong…" (review round E)
    /**
     * Review round E: ONE wish list. The C1 furniture wishes and the r2 "Mong muốn nhỏ" merged into
     * about 20 entries, mostly small interactions, paid modestly ([reward], ledger key
     * `asahome:wish:<user>:<date>:<id>` like C1, so a wish still counts for the bond).
     * [needs] = "" (always), "pet_<kind>" (that guest can come today) or a room capability.
     */
    data class Wish(
        val id: String, val name: String, val nameEn: String, val event: String, val action: String,
        val needs: String = "", val reward: Long = AsaHomeLifeRoundE.WISH_INTERACT_REWARD,
    )

    private const val ROOM = AsaHomeLifeRoundE.WISH_ROOM_REWARD

    val WISHES = listOf(
        Wish("w_tea_together", "uống một ấm trà cùng bạn", "a pot of tea with you", "care_tea", "care_tea"),
        Wish("w_hug_teddy", "ôm gấu bông thật chặt", "a big teddy hug", "care_teddy", "care_teddy", needs = "teddy"),
        Wish("w_read_together", "đọc sách cùng bạn", "reading together", "care_read", "care_read"),
        Wish("w_sit_talk", "ngồi nói chuyện một lát", "a little sit and chat", "care_sit", "care_sit", needs = "seat"),
        Wish("w_evening_sit", "ngồi cùng bạn buổi tối", "sitting together in the evening", "care_sit_evening", "care_sit", needs = "seat"),
        Wish("w_cook", "nấu một món ngon cùng bạn", "cooking something nice together", "care_cook", "care_cook", needs = "stove"),
        Wish("w_chat", "trò chuyện với bạn một chút", "a little chat", "talk", "talk"),
        Wish("w_water", "tưới cây cùng bạn", "watering the plants together", "water", "water", needs = "plant"),
        Wish("w_window_photo", "một tấm ảnh bên cửa sổ", "a photo by the window", "photo_window", "photo", needs = "window"),
        Wish("w_photo", "chụp chung một tấm ảnh", "a photo together", "photo", "photo"),
        Wish("w_story", "đọc tiếp truyện cùng bạn", "reading the story together", "story", "story"),
        Wish("w_pet_cat", "vuốt ve bé mèo", "petting the kitty", "pet_cat", "pet", needs = "pet_cat"),
        Wish("w_pet_rabbit", "chơi với bé thỏ", "playing with the bunny", "pet_rabbit", "pet", needs = "pet_rabbit"),
        Wish("w_rearrange", "sắp xếp lại một món đồ", "rearranging something", "place", "arrange"),
        Wish("w_add_plant", "thêm một chậu cây xanh", "one more green plant", "place_PLANT", "shop", reward = ROOM),
        Wish("w_add_light", "thêm chút ánh đèn ấm", "some more warm light", "place_LIGHT", "shop", reward = ROOM),
        Wish("w_add_seat", "một chỗ ngồi mới để đọc truyện", "a new seat for reading", "place_SEATING", "shop", reward = ROOM),
        Wish("w_add_rug", "một tấm thảm mềm để ngồi chơi", "a soft rug to sit on", "place_RUG", "shop", reward = ROOM),
        Wish("w_add_decor", "thêm một món gì xinh xinh", "something cute for the room", "place_DECOR", "shop", reward = ROOM),
        Wish("w_add_table", "một chiếc bàn nhỏ để uống trà", "a little table for tea", "place_TABLE", "shop", reward = ROOM),
    )

    fun wishById(id: String): Wish? = WISHES.firstOrNull { it.id == id }

    /** Small no-coin action hint per task id, used by the checklist "Làm ngay" button. */
    fun actionFor(taskId: String): String = when (taskId) {
        "visit" -> "none"
        "notice" -> "notice"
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
