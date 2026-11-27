package io.github.tavantuan24.asalife.asahome.economy

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus

/**
 * Phase 1 "Một ngày với Asa" (direction A, user t276u): pure rules for the surprise gift box,
 * the soft streak, bond milestones, Asa's daily wishes and the diary text. Everything is derived
 * from the wallet ledger + the current layout; rewards only, never penalties or progress blocks.
 */
object AsaHomeCompanion {
    // ------------------------------------------------------------------ gift box (R1)

    /** Box outcomes by roll 0..99: 50 % 15 xu, 30 % 20 xu, 15 % 30 xu, 5 % 50 xu (EV 20.5 ≈ old fixed 20). */
    fun giftAmount(userId: String, date: String): Long {
        val roll = (stableHash("gift:$userId:$date") % 100u).toInt()
        return when {
            roll < 50 -> AsaHomePrices.GIFT_BOX_SMALL
            roll < 80 -> AsaHomePrices.GIFT_BOX_MEDIUM
            roll < 95 -> AsaHomePrices.GIFT_BOX_LARGE
            else -> AsaHomePrices.GIFT_BOX_JACKPOT
        }
    }

    fun giftRarity(amount: Long): String = when {
        amount >= AsaHomePrices.GIFT_BOX_JACKPOT -> "jackpot"
        amount >= AsaHomePrices.GIFT_BOX_LARGE -> "large"
        amount >= AsaHomePrices.GIFT_BOX_MEDIUM -> "medium"
        else -> "small"
    }

    /** FNV-1a 32-bit: stable across platforms and runs (String.hashCode is not specified for KMP). */
    fun stableHash(s: String): UInt {
        var h = 2166136261u
        for (b in s.encodeToByteArray()) {
            h = h xor (b.toUInt() and 0xFFu)
            h *= 16777619u
        }
        return h
    }

    // ------------------------------------------------------------------ soft streak (R2)

    data class Streak(val days: Int, val daysAway: Int, val visitedToday: Boolean)

    /**
     * Consecutive visit days where missing a single day does not break the chain (it just does not
     * count). [daysAway] = whole days since the last visit before today (0 = visited yesterday or no
     * history). Nothing is ever taken away.
     */
    fun streak(visits: Set<LocalDate>, today: LocalDate): Streak {
        val visitedToday = today in visits
        val before = visits.filter { it < today }.maxOrNull()
        val daysAway = if (before == null) 0 else (before.daysUntil(today) - 1).coerceAtLeast(0)
        val start = if (visitedToday) today else before ?: return Streak(0, daysAway, false)
        // Not here yet today and already missed 2+ days: the chain rests at 0 (no penalty, just a fresh start).
        if (!visitedToday && daysAway >= 2) return Streak(0, daysAway, false)
        var n = 0
        var misses = 0
        var cursor = start
        repeat(400) {
            if (cursor in visits) {
                n++
                misses = 0
            } else {
                misses++
                if (misses > 1) return Streak(n, daysAway, visitedToday)
            }
            cursor = cursor.minus(1, DateTimeUnit.DAY)
        }
        return Streak(n, daysAway, visitedToday)
    }

    const val WELCOME_BACK_AFTER_DAYS = 3

    // ------------------------------------------------------------------ bond milestones (P1)

    data class BondLevel(val level: Int, val name: String, val nameEn: String, val at: Int, val reward: Long, val unlock: String, val unlockEn: String)

    val BOND_LEVELS = listOf(
        BondLevel(1, "Mới quen", "Just met", 0, 0, "", ""),
        BondLevel(2, "Quen dần", "Getting closer", 5, 10, "Asa kể về sở thích của mình", "Asa shares her hobbies"),
        BondLevel(3, "Thân thiện", "Friendly", 15, 20, "Asa có điều ước thứ hai mỗi ngày", "A second daily wish"),
        BondLevel(4, "Bạn thân", "Close friends", 30, 30, "Nhật ký của Asa có thêm tâm sự", "Asa's diary gets more personal"),
        // Review r4: a little slower after level 4 (50/80/120 -> 55/95/140); levels already earned stay
        // (AsaHomeDailyRewards floors the level at the highest one claimed in the ledger).
        BondLevel(5, "Tri kỷ", "Kindred spirits", 55, 40, "Asa chào bạn bằng biệt danh thân mật", "Asa greets you with a pet name"),
        BondLevel(6, "Như người nhà", "Family", 95, 50, "Hộp quà có cơ hội lớn hơn", "Bigger gift box chances"),
        BondLevel(7, "Mãi bên nhau", "Always together", 140, 80, "Danh hiệu đặc biệt trong nhật ký", "A special title in the diary"),
    )

    /** [floor] = the highest level already earned (never shown lower after a threshold change). */
    fun bondLevel(points: Int, floor: Int = 1): BondLevel {
        val byPoints = BOND_LEVELS.last { points >= it.at }
        return if (floor > byPoints.level) BOND_LEVELS.lastOrNull { it.level <= floor } ?: byPoints else byPoints
    }

    fun nextBond(points: Int, floor: Int = 1): BondLevel? = BOND_LEVELS.firstOrNull { it.at > points && it.level > floor }

    /** Bond points: 1 per visit / talk / place day-task, 2 per fulfilled wish, 1 per opened gift box. */
    fun bondPoints(dayTasks: Int, wishes: Int, gifts: Int): Int = dayTasks + wishes * 2 + gifts

    // ------------------------------------------------------------------ wishes (C1)

    /** What happened today when a wish is checked (Kotlin layout + ledger; no engine input). */
    data class WishContext(
        val placedToday: Map<String, Int>,  // FurnitureCategory name -> items placed today (any room)
        val talkedToday: Boolean,
        val lifeDoneToday: Int,             // REWARD rows today (AsaLife quests / alarms)
    )

    data class WishDef(val id: String, val text: String, val textEn: String, val icon: String, val check: (WishContext) -> Boolean)

    private fun placed(ctx: WishContext, vararg cats: String) = cats.sumOf { ctx.placedToday[it] ?: 0 } >= 1

    /** Asa asks for something small; it comes true when the user places a matching item today. */
    val WISHES: List<WishDef> = listOf(
        WishDef("add_plant", "Mình muốn thêm một chậu cây xanh", "I'd love one more green plant", "plant") { placed(it, "PLANT") },
        WishDef("add_light", "Mình muốn có thêm ánh đèn ấm", "I'd love some more warm light", "lamp") { placed(it, "LIGHT") },
        WishDef("add_seat", "Mình muốn một chỗ ngồi mới để đọc truyện", "A new seat for reading", "book") { placed(it, "SEATING") },
        WishDef("add_decor", "Phòng mình cần thêm món gì xinh xinh", "Something cute for the room", "sparkle") { placed(it, "DECOR", "WALL") },
        WishDef("add_rug", "Một tấm thảm mềm để ngồi chơi", "A soft rug to sit on", "rug") { placed(it, "RUG") },
        WishDef("add_storage", "Mình cần thêm chỗ cất sách", "I need more room for books", "shelf") { placed(it, "STORAGE") },
        WishDef("add_table", "Một chiếc bàn nhỏ để uống trà", "A little table for tea", "tea") { placed(it, "TABLE") },
        WishDef("chat", "Hôm nay trò chuyện với mình một chút nhé", "Chat with me a little today", "chat") { it.talkedToday },
        WishDef("life_step", "Bạn hoàn thành một việc trong AsaLife nhé, mình cổ vũ", "Finish one thing in AsaLife, I'm cheering", "star") { it.lifeDoneToday >= 1 },
    )

    fun wish(id: String): WishDef? = WISHES.firstOrNull { it.id == id }

    /** Today's wishes: the first [slots] of a per-user, per-day stable shuffle of the pool. */
    fun todaysWishIds(userId: String, date: String, slots: Int): List<String> =
        WISHES.sortedBy { stableHash("wish:$userId:$date:${it.id}") }.take(slots).map { it.id }

    fun wishSlots(bondLevel: Int): Int = if (bondLevel >= 3) 2 else 1

    // ------------------------------------------------------------------ diary (A4)

    data class DayFacts(
        val date: LocalDate,
        val visited: Boolean = false,
        val talked: Boolean = false,
        val placed: Boolean = false,
        val giftAmount: Long = 0,
        val wishIds: List<String> = emptyList(),
        val lifeDone: Int = 0,
        val boughtFurniture: Int = 0,
        val bondLevel: Int? = null,
        val welcomeBack: Boolean = false,
        /** Friendship level reached by the end of that day (level 4 unlocks personal diary notes). */
        val bondNow: Int = 1,
        val walkSouvenir: AsaHomePhase2.Souvenir? = null,
        val setsDone: List<AsaHomePhase2.ThemeSet> = emptyList(),
    )

    /** Bond 4 "Nhật ký của Asa có thêm tâm sự": one small confidence per written day, stable by date. */
    val CONFIDENCES = listOf(
        DiaryLine("Mình kể nhỏ nè: mình thích màu bạc hà nhất.", "A little secret: mint is my favourite colour."),
        DiaryLine("Thật ra mình hơi sợ sấm, có bạn ở đây thấy yên tâm hơn.", "Honestly I'm a bit scared of thunder, I feel safer with you here."),
        DiaryLine("Mình đang đọc lại bộ truyện cũ, đọc mãi vẫn thấy hay.", "I'm rereading an old comic series, it never gets old."),
        DiaryLine("Mình hay nói chuyện với mấy chậu cây, chắc tụi nó hiểu.", "I talk to the plants a lot, I think they understand."),
        DiaryLine("Ước gì ngày nào cũng có bạn ghé như hôm nay.", "I wish you'd drop by every day like today."),
        DiaryLine("Mình thích nghe tiếng bạn làm việc, nghe chăm chỉ ghê.", "I like hearing you work, it sounds so diligent."),
    )

    data class DiaryLine(val vi: String, val en: String)

    /** Prewritten, offline diary sentences from what happened that day (Asa's voice, never scolding). */
    fun diaryLines(f: DayFacts): List<DiaryLine> = buildList {
        if (f.welcomeBack) add(DiaryLine("Bạn về nhà rồi! Mình vui ơi là vui.", "You came home! I was so happy."))
        else if (f.visited) add(DiaryLine("Hôm nay bạn ghé nhà thăm mình.", "You visited me today."))
        if (f.lifeDone > 0) add(DiaryLine("Bạn đã xong ${f.lifeDone} việc trong AsaLife. Giỏi quá!", "You finished ${f.lifeDone} things in AsaLife. Amazing!"))
        if (f.talked) add(DiaryLine("Tụi mình đã trò chuyện một lúc.", "We chatted for a while."))
        if (f.giftAmount > 0) add(DiaryLine("Mình tặng bạn hộp quà ${f.giftAmount} xu.", "I gave you a gift box of ${f.giftAmount} coins."))
        for (id in f.wishIds) {
            val w = wish(id)
            if (w == null) {
                // Review round E: a wish from the merged "Asa mong…" list.
                val lw = io.github.tavantuan24.asalife.asahome.life.AsaHomeLifeExtras.wishById(id) ?: continue
                add(DiaryLine("Asa mong ${lw.name}, và điều đó đã thành sự thật.", "Asa wished for ${lw.nameEn}, and it came true."))
                continue
            }
            add(DiaryLine("Điều ước thành sự thật: ${w.text.replaceFirstChar { it.lowercase() }}.", "A wish came true: ${w.textEn.replaceFirstChar { it.lowercase() }}."))
        }
        if (f.boughtFurniture > 0) add(DiaryLine("Nhà có thêm ${f.boughtFurniture} món đồ mới.", "${f.boughtFurniture} new things for the home."))
        if (f.placed) add(DiaryLine("Bạn sắp xếp lại phòng cho mình.", "You rearranged the room for me."))
        f.walkSouvenir?.let { sv ->
            add(DiaryLine("Mình đi dạo về, mang theo ${sv.name}.", "I went for a walk and brought back ${sv.nameEn}."))
        }
        for (st in f.setsDone) add(DiaryLine("Nhà mình đã đủ bộ \"${st.name}\".", "Our home has the full \"${st.nameEn}\" set."))
        f.bondLevel?.let { lv ->
            val b = BOND_LEVELS.firstOrNull { it.level == lv }
            if (b != null) add(DiaryLine("Tụi mình đã thành \"${b.name}\".", "We became \"${b.nameEn}\"."))
        }
        if (f.bondNow >= 4 && isNotEmpty()) {
            add(CONFIDENCES[(stableHash(f.date.toString()) % CONFIDENCES.size.toUInt()).toInt()])
        }
    }
}
