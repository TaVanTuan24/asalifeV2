package io.github.tavantuan24.asalife.asahome.life


/**
 * Review round O (game 7.8): away lines that name what changed (per project, stage and date), side
 * projects at a different prop / pose / spot from the month's project, a small "today" beat, visit
 * rewards and seasonal projects.
 *
 * Like round G-N, only constants and nested types of the other content objects are used at init.
 */
object AsaHomeLifeRoundO {
    // ---------------------------------------------------------------- P2 3: away lines that name the change
    /** What a work session changed, per project and stage (1..5), vi to en. */
    private val CHANGE: Map<String, List<Pair<String, String>>> = mapOf(
        "window_garden" to listOf("mấy hạt giống được tưới đẫm" to "the seeds got a good soak", "hai mầm non nhú khỏi đất" to "two sprouts poked out of the soil",
            "chiếc lá thứ tư mở ra" to "a fourth leaf unfolded", "nụ hoa đầu tiên hé màu hồng" to "the first bud showed some pink", "cả chậu nở hoa" to "the whole pot bloomed"),
        "scarf" to listOf("cuộn len hồng đào được quấn gọn" to "the peach yarn got wound neatly", "hàng mũi đầu tiên thẳng tắp" to "the first row came out straight",
            "chiếc khăn dài tới đầu gối" to "the scarf reached knee length", "đoạn viền sọc trắng" to "a white stripe went in", "tua rua ở hai đầu khăn" to "the fringe at both ends"),
        "song" to listOf("một giai điệu bốn nốt" to "a four-note tune", "câu hát đầu tiên" to "the first line of lyrics",
            "đoạn điệp khúc" to "the chorus", "chỗ nốt cao ở cuối bài" to "the high note near the end", "cả bài hát trọn vẹn" to "the whole song"),
        "kite" to listOf("tờ giấy xanh da trời" to "the sky-blue paper", "khung tre buộc chéo" to "the crossed bamboo frame",
            "cánh diều dán phẳng" to "the sail glued flat", "chiếc đuôi diều có nơ" to "the tail with a bow", "con diều trọn vẹn" to "the whole kite"),
        "lantern" to listOf("mười nan tre" to "ten bamboo sticks", "khung ngôi sao năm cánh" to "the five-point star frame",
            "lớp giấy bóng đỏ" to "the red cellophane", "tua rua vàng" to "the gold tassels", "chiếc đèn ông sao" to "the star lantern"),
        "card" to listOf("tờ giấy đỏ gấp đôi" to "the folded red paper", "cây thông ở mặt trước" to "the tree on the front",
            "màu xanh và quả châu vàng" to "the green and gold baubles", "lớp kim tuyến" to "the glitter", "tấm thiệp trọn vẹn" to "the whole card"),
        "cranes" to listOf("xấp giấy màu pastel" to "a stack of pastel paper", "con hạc đầu tiên" to "the first crane",
            "con hạc thứ mười" to "the tenth crane", "sợi dây xâu hạc" to "the string for the cranes", "chuỗi hạc treo bên cửa sổ" to "the crane string by the window"),
    )
    /**
     * Four frames per line (vi to en); %n = sessions, %c = what changed. Picked by the date. Review round S GAME P2 2-3:
     * %c always follows a colon (it is a noun phrase with its own status, never "Giờ thì ..."), and the frames of
     * [FRAMES_STILL] are used when the sessions did not reach a new part (the line must not claim a change).
     */
    private val FRAMES = listOf(
        "Lúc bạn vắng, Asa làm thêm %n lần. Mới nhất: %c." to "While you were away Asa worked on it %n times. Newest: %c.",
        "Bạn đi vắng, Asa vẫn chăm chỉ làm %n buổi. Phần mới nhất: %c." to "Asa kept at it while you were out: %n sessions. The newest bit: %c.",
        "Asa khoe nè! Lúc bạn không ở nhà Asa làm %n buổi: %c." to "Asa shows you! She did %n sessions while you were out: %c.",
        "Trong lúc chờ bạn, Asa làm %n buổi. Bạn xem thử nha: %c." to "While waiting for you Asa did %n sessions. Have a look: %c.",
    )
    private val FRAMES_EN_ONE = listOf(
        "While you were away Asa worked on it once. Newest: %c.", "Asa kept at it while you were out: one session. The newest bit: %c.",
        "Asa shows you! She did one session while you were out: %c.", "While waiting for you Asa did one session. Have a look: %c.",
    )
    /** Sessions that did not reach a new part: the line says where she is, not that something changed. */
    private val FRAMES_STILL = listOf(
        "Lúc bạn vắng, Asa làm thêm %n lần, chưa sang phần mới. Asa vẫn đang ở: %c." to "While you were away Asa worked on it %n times, not yet at a new part. She is still at: %c.",
        "Bạn đi vắng, Asa vẫn làm %n buổi nhưng chưa tới phần tiếp theo. Asa đang ở: %c." to "Asa kept at it for %n sessions while you were out, not yet at the next part. She is at: %c.",
        "Asa làm thêm %n buổi lúc bạn vắng, vẫn chưa xong phần này. Asa đang ở: %c." to "Asa did %n more sessions while you were out, still not through this part. She is at: %c.",
        "Trong lúc chờ bạn, Asa làm %n buổi, mới góp thêm một chút vào phần này. Asa đang ở: %c." to "While waiting for you Asa did %n sessions, adding a little to this part. She is at: %c.",
    )
    private val FRAMES_STILL_EN_ONE = listOf(
        "While you were away Asa worked on it once, not yet at a new part. She is still at: %c.", "Asa kept at it for one session while you were out, not yet at the next part. She is at: %c.",
        "Asa did one more session while you were out, still not through this part. She is at: %c.", "While waiting for you Asa did one session, adding a little to this part. She is at: %c.",
    )
    fun variants(id: String): Int = if (CHANGE.containsKey(id)) FRAMES.size else 0
    private fun change(id: String, stage: Int, en: Boolean): String? =
        CHANGE[id]?.getOrNull((stage - 1).coerceIn(0, 4))?.let { if (en) it.second else it.first }
    /**
     * Review round Q GAME P2: the change at a stage AND its sub-step. [sub] is the count AFTER the
     * increment (0 at the stage's start, 1..subs as each sub-step lands, [sub] < 0 = the stage
     * alone). The fraction is worded from sub/subs (not spread over six frames). Phrases put the
     * change first so we never get "một phần ba một giai điệu bốn nốt".
     */
    fun changeAt(id: String, stage: Int, sub: Int, en: Boolean): String? {
        val c = change(id, stage, en) ?: return null
        if (sub < 0) return c
        val subs = subsOf(stage)
        if (subs <= 0) return c
        val done = sub.coerceIn(0, subs)
        return fracLine(done, subs, c, en)
    }
    private val ORD_VI = listOf("đầu", "thứ hai", "thứ ba", "thứ tư", "thứ năm", "thứ sáu")
    private val ORD_EN = listOf("first", "second", "third", "fourth", "fifth", "sixth")
    /**
     * Unique wording of [done] of [subs] parts of [c] (one line per sub-step). Review round S GAME P2 1/3: NO n/d
     * fraction (the stage chip already says "(3/5)" for the stage; two different 3/5 clashed) and no unit that
     * repeats the stage name ("đoạn điệp khúc, xong 3/5 đoạn"): ordinal parts ("phần đầu", "phần thứ hai"), the
     * last one named. The start says what is next, never "chuẩn bị cho ..." (it read as a command).
     */
    internal fun fracLine(done: Int, subs: Int, c: String, en: Boolean): String {
        if (done <= 0) return if (en) "$c, about to start" else "$c, sắp bắt đầu"
        if (done >= subs) return if (en) "$c, all done" else "$c, đã xong"
        val i = (done - 1).coerceIn(0, ORD_VI.size - 1)
        if (done == subs - 1 && done > 1) return if (en) "$c, only the last part left" else "$c, chỉ còn phần cuối"
        return if (en) "$c, ${ORD_EN[i]} part done" else "$c, xong phần ${ORD_VI[i]}"
    }
    /** The 1-based step shown on the chip: after the increment, never past [subs]. */
    fun stepOf(sub: Int, stage: Int): Int {
        val subs = subsOf(stage)
        if (subs <= 0) return 1
        return (if (sub <= 0) 1 else sub).coerceAtMost(subs)
    }
    /** The away line for [id] at [stage] (and [sub]) on [date] ([n] sessions credited); null = no project table (fallback). */
    fun awayLine(id: String, n: Int, stage: Int, date: kotlinx.datetime.LocalDate, en: Boolean = false, sub: Int = -1, moved: Boolean = true): String? {
        val c = changeAt(id, stage, sub, en) ?: return null
        val i = (date.toEpochDays() + stage).mod(FRAMES.size)
        val f = if (moved) (if (en && n == 1) FRAMES_EN_ONE[i] else if (en) FRAMES[i].second else FRAMES[i].first)
            else (if (en && n == 1) FRAMES_STILL_EN_ONE[i] else if (en) FRAMES_STILL[i].second else FRAMES_STILL[i].first)
        return f.replace("%n", n.toString()).replace("%c", c)
    }
    /** Did [away] sessions (the points just before were [pts] - [away]) reach a new stage or sub-step? */
    fun awayMoved(pts: Int, away: Int, stage: Int): Boolean {
        val before = (pts - away).coerceAtLeast(0)
        val st0 = AsaHomeLifeRoundJ.stageOf(before)
        return st0 != stage || subOf(before, st0) != subOf(pts, stage)
    }

    // ---------------------------------------------------------------- P2 5: side projects elsewhere
    /** Extra side projects (with RoundN.SIDES) so every month's project has one at another prop and pose. */
    val MORE_SIDES = listOf(
        AsaHomeLifeRoundN.Side("cushion", "sofa", "sit", "heart", "Asa đang khâu gối", "Asa is sewing a cushion", "Asa khâu một chiếc gối nhỏ có hình mặt trăng.", "Asa sews a little cushion with a moon on it."),
        AsaHomeLifeRoundN.Side("herbs", "plant", "water", "sparkle", "Asa đang trồng rau thơm", "Asa is planting herbs", "Asa gieo húng quế bên chậu cây, mai mốt nấu ăn có rau.", "Asa sows basil by the plant; fresh herbs for cooking soon."),
    )
    /** A side project at a different prop AND pose from the month's project [pj] (spot follows the prop). */
    fun sideFor(month: String, pj: AsaHomeLifeRoundJ.Project): AsaHomeLifeRoundN.Side {
        val all = AsaHomeLifeRoundN.SIDES + MORE_SIDES
        val ok = all.filter { it.prop != pj.prop && it.pose != pj.pose }.ifEmpty { all.filter { it.prop != pj.prop } }.ifEmpty { all }
        val y = month.substringBefore('-').toIntOrNull() ?: 0
        val m = month.substringAfter('-').toIntOrNull() ?: 1
        return ok[(y * 12 + m).mod(ok.size)]
    }

    // ---------------------------------------------------------------- P2 4: daily novelty
    /** A visible prop sub-stage about every SUB_STEP points (between the five stages). */
    const val SUB_STEP = 4
    fun subOf(points: Int, stage: Int): Int {
        val start = AsaHomeLifeRoundJ.STAGE_AT.getOrNull(stage - 1) ?: 0
        return ((points - start) / SUB_STEP).coerceAtLeast(0).coerceAtMost(subsOf(stage))
    }
    fun subsOf(stage: Int): Int {
        val start = AsaHomeLifeRoundJ.STAGE_AT.getOrNull(stage - 1) ?: return 0
        val next = AsaHomeLifeRoundJ.STAGE_AT.getOrNull(stage) ?: return 0
        return (next - start + SUB_STEP - 1) / SUB_STEP - 1
    }
    private val GUEST_VI = mapOf("cat" to "bé mèo", "bunny" to "bé thỏ", "bird" to "bé chim", "puppy" to "bé cún", "hamster" to "bé hamster", "squirrel" to "bé sóc")
    private val GUEST_EN = mapOf("cat" to "the kitty", "bunny" to "the bunny", "bird" to "the birdie", "puppy" to "the puppy", "hamster" to "the hamster", "squirrel" to "the squirrel")
    data class Today(val kind: String, val line: String, val lineEn: String, val who: String = "")  // round P: who = the guest kind (the rug trace)
    /**
     * The "today" beat: a guest memory, a diary photo or a weekly-goal step, rotated by the date and
     * falling back to the weekly step (always there), so every day has one.
     */
    fun todayBeat(
        date: kotlinx.datetime.LocalDate, guestLast: Map<String, String>, guestNames: Map<String, String>,
        photos: List<LifePhoto>, weekName: String, weekNameEn: String, have: Int, need: Int,
        avoidKind: String = "", avoidLine: String = "", extras: List<Today> = emptyList(),
    ): Today {
        // review round Q GAME P2: never the same KIND two days running (days 2 and 3 were both
        // photo when there was no guest). The caller passes yesterday's kind (Life stores it in
        // lastToday). A walk over guestLast cannot reconstruct yesterday: that map only keeps
        // each kind's latest visit, so a later visit erases the memory that yesterday used.
        val ds = date.toString()
        val cands = beatCands(date, guestLast.filterValues { it < ds }, guestNames, photos.filter { it.date <= ds }, weekName, weekNameEn, have, need, extras)
        return cands.firstOrNull { avoidKind.isEmpty() || it.kind != avoidKind }
            ?: cands.firstOrNull { avoidLine.isEmpty() || it.line != avoidLine }
            ?: cands.first()
    }

    /** The day's candidates, in preference order (the date's rotation first), the weekly line last in two frames. */
    private fun beatCands(
        date: kotlinx.datetime.LocalDate, guestLast: Map<String, String>, guestNames: Map<String, String>,
        photos: List<LifePhoto>, weekName: String, weekNameEn: String, have: Int, need: Int, extras: List<Today> = emptyList(),
    ): List<Today> {
        val d = date.toString()
        val e0 = date.toEpochDays()
        val past = guestLast.filter { it.value < d }.maxByOrNull { it.value }
        val photo = photos.filter { it.date <= d }.maxByOrNull { it.date }
        val guest = past?.let { (k, on) ->
            val n = guestNames[k]?.takeIf { it.isNotBlank() }
            val vi = n?.let { "$it (${GUEST_VI[k] ?: k})" } ?: (GUEST_VI[k] ?: k)
            val en = n?.let { "$it (${GUEST_EN[k] ?: k})" } ?: (GUEST_EN[k] ?: k)
            val dm = on.substringAfter('-').split('-').let { "${it.getOrElse(1) { "" }}/${it.getOrElse(0) { "" }}" }
            val gv = (e0 + k.length).mod(3)
            Today("guest",
                listOf("Asa nhớ $vi ghé chơi hôm $dm, còn để lại hơi ấm trên thảm.", "Hôm $dm có $vi ghé nhà, Asa vẫn còn nhớ tiếng bước chân nhỏ xíu.", "Nghĩ lại hôm $dm $vi ghé chơi, Asa mỉm cười một mình.")[gv],
                listOf("Asa remembers $en dropping by on $dm.", "On $dm $en came over; Asa still remembers the tiny footsteps.", "Thinking back to $dm, $en's visit makes Asa smile.")[gv], k)
        }
        val pic = photo?.let {
            val dm = it.date.substringAfter('-').split('-').let { p -> "${p.getOrElse(1) { "" }}/${p.getOrElse(0) { "" }}" }
            val pv = (e0 + dm.length).mod(3)
            Today("photo",
                listOf("Asa dán ảnh ngày $dm vào nhật ký, kèm một nét vẽ trái tim.", "Asa lật lại tấm ảnh ngày $dm trong nhật ký và chạm nhẹ lên góc ảnh.", "Tấm ảnh ngày $dm vẫn nằm ngay ngắn trong nhật ký của Asa.")[pv],
                listOf("Asa stuck the $dm photo in her diary with a little heart.", "Asa flips back to the $dm photo in her diary and touches its corner.", "The $dm photo still sits neatly in Asa's diary.")[pv])
        }
        val left = (need - have).coerceAtLeast(0)
        fun goal(second: Boolean) = Today("goal",
            if (left == 0) (if (second) "Asa ngắm lại mục tiêu tuần \"$weekName\" đã xong, cười tít mắt." else "Mục tiêu tuần \"$weekName\" xong rồi, Asa vui lắm!")
            else if (second) "Asa đếm lại: mục tiêu tuần \"$weekName\" đã được $have/$need, chỉ còn $left bước." else "Mục tiêu tuần \"$weekName\": $have/$need, còn $left bước nữa.",
            if (left == 0) (if (second) "Asa looks back at the finished weekly goal \"$weekNameEn\" and beams." else "The weekly goal \"$weekNameEn\" is done; Asa is thrilled!")
            else if (second) "Asa counts again: weekly goal \"$weekNameEn\" at $have/$need, only $left to go." else "Weekly goal \"$weekNameEn\": $have/$need, $left to go.")
        val e = date.toEpochDays()
        val g0 = goal(e.mod(2) == 1)
        val g1 = goal(e.mod(2) == 0)
        val g2 = if (left == 0) Today("goal", "Tuần này Asa tự hào lắm: mục tiêu \"$weekName\" đã đủ rồi.", "Asa is proud: the weekly goal \"$weekNameEn\" is complete.")
            else if (have == 0) Today("goal", "Asa nhẩm tính: mục tiêu tuần \"$weekName\" tuần này chưa có lần nào, cần $need lần là đủ.", "Asa tallies it up: weekly goal \"$weekNameEn\" has nothing yet this week, $need to go.")
            else Today("goal", "Asa nhẩm tính: mục tiêu tuần \"$weekName\" đã được $have/$need, còn $left lần nữa là đủ.", "Asa tallies it up: weekly goal \"$weekNameEn\" $have/$need, $left more to go.")
        // review round Q: rotate among the kinds that actually exist. A hole in [guest, pic, goal]
        // used to fall through to the photo two days running when there was no guest.
        // review round R GAME P2 4: more kinds (tea / story callbacks from [extras]), 3 wordings per kind, and a
        // rotation that drifts (e + e/size) so the order is not the same fixed cycle every few days.
        val present = listOfNotNull(guest, pic, if (e.mod(3) == 0) g2 else g0) + extras
        val first = present[(e + e / present.size).mod(present.size)]
        return (listOf(first) + present.filter { it.kind != first.kind || it.line != first.line } + listOf(g1, g0)).distinctBy { it.line }
    }

    // ---------------------------------------------------------------- P2 6: a visit shows today's bit
    /** What Asa shows the player on a visit: the change at this stage (and sub-stage). */
    fun showLine(id: String, stage: Int, sub: Int, done: Boolean, en: Boolean): String {
        if (done) return if (en) "Asa shows you the finished piece again, proudly." else "Asa lại khoe thành phẩm, tự hào lắm."
        val c = changeAt(id, stage, sub, en) ?: return if (en) "Asa shows you what she is working on." else "Asa khoe phần đang làm dở."
        return if (en) "Look! What Asa is working on: $c." else "Bạn xem nè! Asa đang làm dở: $c."
    }

    // ---------------------------------------------------------------- P3 8: seasonal projects
    /** From this month on, June / September / December have a seasonal project with its own keepsake. */
    const val SEASONAL_FROM = "2027-06"
    val KITE = AsaHomeLifeRoundJ.Project("kite", "Làm diều giấy mùa hè", "A summer paper kite",
        listOf("Chọn giấy", "Khung tre", "Dán cánh diều", "Đuôi diều", "Diều hoàn thành"),
        listOf("Picking paper", "The bamboo frame", "Gluing the sail", "The tail", "A finished kite"),
        AsaHomeLifeContent.Keepsake("proj_kite", "Con diều mùa hè của Asa", "Asa's summer kite", "Cùng Asa làm xong một con diều", "Asa's kite project"),
        "Con diều xong rồi! Asa giơ lên cho bạn xem, chờ gió là bay.",
        listOf("Asa chọn giấy xanh da trời cho con diều.", "Khung tre buộc chéo xong rồi, chắc chắn lắm.", "Cánh diều dán phẳng phiu, không một nếp nhăn.", "Đuôi diều dài thòng, có cả nơ nhỏ."),
        "bookshelf", "read", "sparkle")
    val LANTERN = AsaHomeLifeRoundJ.Project("lantern", "Làm đèn ông sao Trung thu", "A Mid-Autumn star lantern",
        listOf("Vót nan", "Khung ngôi sao", "Dán giấy bóng", "Tua rua", "Đèn hoàn thành"),
        listOf("Cutting sticks", "The star frame", "Cellophane on", "The tassels", "A finished lantern"),
        AsaHomeLifeContent.Keepsake("proj_lantern", "Đèn ông sao của Asa", "Asa's star lantern", "Cùng Asa làm xong đèn ông sao", "Asa's lantern project"),
        "Đèn ông sao sáng rồi! Asa xách đèn đi một vòng quanh phòng cho bạn xem.",
        listOf("Asa vót được mười nan tre nhỏ.", "Khung ngôi sao năm cánh thành hình rồi!", "Giấy bóng đỏ dán lên, soi đèn đẹp lung linh.", "Tua rua vàng gắn ở hai đầu cánh sao."),
        "table", "sit", "sparkle")
    val CARD = AsaHomeLifeRoundJ.Project("card", "Làm thiệp Giáng sinh", "A Christmas card",
        listOf("Gấp giấy", "Vẽ cây thông", "Tô màu", "Rắc kim tuyến", "Thiệp hoàn thành"),
        listOf("Folding paper", "Drawing the tree", "Colouring", "Glitter", "A finished card"),
        AsaHomeLifeContent.Keepsake("proj_card", "Tấm thiệp Noel Asa tặng bạn", "Asa's Christmas card for you", "Cùng Asa làm xong tấm thiệp Noel", "Asa's card project"),
        "Tấm thiệp xong rồi! Asa ghi tên bạn ở trong, mở ra là có cây thông.",
        listOf("Asa gấp đôi tờ giấy đỏ thật thẳng.", "Cây thông nhỏ được vẽ ở mặt trước.", "Asa tô xanh cây thông, thêm quả châu vàng.", "Kim tuyến lấp lánh rắc khắp tấm thiệp."),
        "sofa", "read", "heart")
    val SEASONAL: Map<Int, AsaHomeLifeRoundJ.Project> get() = mapOf(6 to KITE, 9 to LANTERN, 12 to CARD)
    val SEASONAL_KEEPSAKES: List<AsaHomeLifeContent.Keepsake> get() = listOf(KITE.keepsake, LANTERN.keepsake, CARD.keepsake)
    fun seasonalFor(month: String): AsaHomeLifeRoundJ.Project? {
        if (month < SEASONAL_FROM) return null
        return SEASONAL[month.substringAfter('-').toIntOrNull() ?: 0]
    }
}
