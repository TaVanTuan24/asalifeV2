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
        "cranes" to listOf("xấp giấy màu pastel" to "a stack of pastel paper", "con hạc đầu tiên" to "the first crane",
            "con hạc thứ mười" to "the tenth crane", "sợi dây xâu hạc" to "the string for the cranes", "chuỗi hạc treo bên cửa sổ" to "the crane string by the window"),
    )
    /** Four frames per line (vi to en); %n = sessions, %c = what changed. Picked by the date. */
    private val FRAMES = listOf(
        "Lúc bạn vắng, Asa làm thêm %n lần, giờ đã có %c." to "While you were away Asa worked on it %n times; now there's %c.",
        "Bạn đi vắng thì Asa vẫn chăm chỉ: %n buổi, và %c là phần mới nhất." to "Asa kept at it while you were out: %n sessions, and %c is the newest bit.",
        "Asa khoe nè: %c! Asa làm %n buổi lúc bạn không ở nhà." to "Asa shows you: %c! She did %n sessions while you were out.",
        "Trong lúc chờ bạn, Asa làm %n buổi. Bạn nhìn thử %c xem." to "While waiting for you Asa did %n sessions. Have a look at %c.",
    )
    private val FRAMES_EN_ONE = listOf(
        "While you were away Asa worked on it once; now there's %c.", "Asa kept at it while you were out: one session, and %c is the newest bit.",
        "Asa shows you: %c! She did one session while you were out.", "While waiting for you Asa did one session. Have a look at %c.",
    )
    fun variants(id: String): Int = if (CHANGE.containsKey(id)) FRAMES.size else 0
    private fun change(id: String, stage: Int, en: Boolean): String? =
        CHANGE[id]?.getOrNull((stage - 1).coerceIn(0, 4))?.let { if (en) it.second else it.first }
    /** The away line for [id] at [stage] on [date] ([n] sessions credited); null = no project table (fallback). */
    fun awayLine(id: String, n: Int, stage: Int, date: kotlinx.datetime.LocalDate, en: Boolean = false): String? {
        val c = change(id, stage, en) ?: return null
        val i = (date.toEpochDays() + stage).mod(FRAMES.size)
        val f = if (en && n == 1) FRAMES_EN_ONE[i] else if (en) FRAMES[i].second else FRAMES[i].first
        return f.replace("%n", n.toString()).replace("%c", c)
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
}
