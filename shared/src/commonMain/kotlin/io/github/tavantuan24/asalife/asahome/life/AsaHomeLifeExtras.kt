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
    )

    /** Rare lines for a special care moment (prewritten, voiced later only if approved). */
    val SPECIAL_LINES = mapOf(
        "tea" to "Ấm này thơm lạ ghê, chắc vì có bạn ngồi cùng.",
        "cook" to "Ơ, lần này nêm vừa khéo luôn! Bạn nếm thử nè.",
        "teddy" to "Gấu bông nói nhỏ với Asa là nó thích bạn đó.",
        "read" to "Đoạn này hay quá, Asa đọc to cho bạn nghe nha.",
        "sit" to "Ngồi yên thế này, Asa thấy lòng nhẹ tênh.",
    )

    // ---------------------------------------------------------------- guests
    val GUEST_MILESTONES = listOf(3, 10, 25)
    fun milestoneCoins(m: Int): Long = when (m) { 3 -> 5L; 10 -> 8L; else -> 10L }

    data class Lure(val kind: String, val text: String, val textEn: String)

    val LURES = listOf(
        Lure("cat", "Bé mèo thích một tấm thảm mềm và một chỗ ngồi có nệm", "The kitty likes a soft rug and a cushioned seat"),
        Lure("rabbit", "Bé thỏ ghé khi trong phòng có từ 3 chậu cây", "The bunny visits when the room has 3 or more plants"),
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

    /** Offline visits: at most one per guest per day, only after 3 h away, ~45% of days (deterministic). */
    const val AWAY_MIN_MS = 3L * 60 * 60 * 1000
    const val AWAY_PCT = 45

    // ---------------------------------------------------------------- return card
    data class Did(val id: String, val text: String, val textEn: String)

    /** Hour buckets (local) -> things Asa did. One per bucket that passed while away, at most 3. */
    val DID = mapOf(
        "morning" to listOf(Did("d_water", "tưới cây ngoài vườn", "watered the garden"), Did("d_window", "mở cửa sổ đón nắng sớm", "opened the window to the morning sun")),
        "noon" to listOf(Did("d_cook", "nấu một nồi canh nhỏ", "cooked a little soup"), Did("d_nap", "ngủ trưa một chút", "took a short nap")),
        "afternoon" to listOf(Did("d_read", "đọc thêm vài trang sách", "read a few more pages"), Did("d_tidy", "lau bàn cho thật sạch", "wiped the table clean")),
        "evening" to listOf(Did("d_tea", "pha một ấm trà nhài", "made jasmine tea"), Did("d_music", "nghe nhạc nhẹ bên đèn", "listened to soft music by the lamp")),
        "night" to listOf(Did("d_stars", "ngắm sao qua cửa sổ", "watched the stars"), Did("d_diary", "viết vài dòng nhật ký", "wrote a few diary lines")),
    )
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

    // ---------------------------------------------------------------- soft wishes (no coins)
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
