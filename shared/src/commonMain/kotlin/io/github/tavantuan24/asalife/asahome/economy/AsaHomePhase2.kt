package io.github.tavantuan24.asalife.asahome.economy

import kotlinx.datetime.LocalDate

/**
 * Phase 2 "Lý do quay lại" (Page: C4 + R4, C2 + P3, P2, P4): pure rules, no new Asa art.
 * Everything is derived from the wallet ledger, the inventory and the placements (schema v16
 * unchanged); real AsaLife activity only ever adds rewards.
 */
object AsaHomePhase2 {
    // ------------------------------------------------------------------ C4 / R4: Asa goes for a walk

    /** The first AsaLife task finished today sends Asa out for this long; she comes back with a souvenir. */
    const val WALK_MINUTES = 60

    data class Souvenir(val id: String, val name: String, val nameEn: String, val icon: String)

    val SOUVENIRS = listOf(
        Souvenir("maple_leaf", "một chiếc lá phong đỏ", "a red maple leaf", "leaf"),
        Souvenir("wild_flower", "một bông hoa dại", "a little wild flower", "flower"),
        Souvenir("round_pebble", "một viên sỏi tròn xoe", "a perfectly round pebble", "pebble"),
        Souvenir("bird_feather", "một chiếc lông chim", "a bird feather", "feather"),
        Souvenir("sunset_photo", "một tấm ảnh hoàng hôn", "a photo of the sunset", "photo"),
        Souvenir("pine_cone", "một quả thông nhỏ", "a small pine cone", "cone"),
        Souvenir("clover", "một cọng cỏ ba lá", "a clover", "clover"),
    )

    fun souvenir(userId: String, date: String): Souvenir =
        SOUVENIRS[(AsaHomeCompanion.stableHash("walk:$userId:$date") % SOUVENIRS.size.toUInt()).toInt()]

    fun souvenirById(id: String): Souvenir? = SOUVENIRS.firstOrNull { it.id == id }

    enum class WalkState { NONE, AWAY, BACK }

    /**
     * [firstLifeAt] = createdAt of today's first AsaLife REWARD row (null = nothing done yet).
     * AWAY until WALK_MINUTES after it, then BACK (the souvenir is claimed once per day).
     */
    fun walkState(firstLifeAt: Long?, nowMillis: Long): Pair<WalkState, Int> {
        if (firstLifeAt == null) return WalkState.NONE to 0
        val back = firstLifeAt + WALK_MINUTES * 60_000L
        if (nowMillis < back) return WalkState.AWAY to (((back - nowMillis) + 59_999L) / 60_000L).toInt().coerceIn(1, WALK_MINUTES)
        return WalkState.BACK to 0
    }

    // ------------------------------------------------------------------ C2 + P3: themed sets

    data class ThemeSet(val id: String, val name: String, val nameEn: String, val effect: String, val items: List<String>)

    /** Only furniture that already ships (style B). Completing a set = owning every item (placed or stored). */
    val SETS = listOf(
        ThemeSet("living", "Phòng khách xinh", "Cosy living room", "fairy_pink",
            listOf("sofa_pink", "table_coffee_wood", "rug_round_pink", "tv_modern", "radio_retro")),
        ThemeSet("reading", "Góc đọc sách", "Reading nook", "fairy_warm",
            listOf("armchair_peach", "bookshelf_open", "books_stack", "lamp_round_floor")),
        ThemeSet("kitchen", "Bếp ấm", "Warm kitchen", "fairy_warm",
            listOf("kitchen_fridge", "kitchen_stove", "kitchen_sink", "coffee_machine", "table_round_wood")),
        ThemeSet("dreamy", "Phòng ngủ mộng mơ", "Dreamy bedroom", "fairy_lavender",
            listOf("bed_double_lavender", "rug_rounded_lavender", "teddy_bear", "lamp_round_table", "side_table_drawers")),
        ThemeSet("work", "Góc làm việc", "Work corner", "fairy_mint",
            listOf("desk_wood", "chair_desk_lavender", "bookshelf_low", "clock_round", "plant_small_a")),
    )

    fun set(id: String): ThemeSet? = SETS.firstOrNull { it.id == id }

    // ------------------------------------------------------------------ P4: today's shop picks

    /**
     * 4 furniture picks for today, stable per user + day: missing items of the closest-to-done
     * sets first, then anything not owned yet. No discount (prices stay as in ASAHOME_PRICES).
     */
    fun featured(userId: String, date: String, buyable: List<String>, owned: Set<String>, count: Int = 4): List<String> {
        val pool = buyable.filter { it !in owned }
        if (pool.isEmpty()) return emptyList()
        val missingBySet = SETS.map { s -> s to s.items.filter { it !in owned && it in pool } }
            .filter { it.second.isNotEmpty() }
            .sortedWith(compareBy({ it.second.size }, { AsaHomeCompanion.stableHash("featset:$userId:$date:${it.first.id}") }))
        val out = mutableListOf<String>()
        missingBySet.firstOrNull()?.second?.sortedBy { AsaHomeCompanion.stableHash("feat:$userId:$date:$it") }?.take(2)?.let { out += it }
        for (id in pool.sortedBy { AsaHomeCompanion.stableHash("feat:$userId:$date:$it") }) {
            if (out.size >= count) break
            if (id !in out) out += id
        }
        return out.take(count)
    }

    // ------------------------------------------------------------------ P2: memory album

    data class AlbumSlot(val id: String, val title: String, val titleEn: String, val hint: String, val hintEn: String, val icon: String)

    val ALBUM = listOf(
        AlbumSlot("first_day", "Ngày đầu về nhà", "First day home", "Ghé nhà Asa lần đầu", "Visit Asa's home", "home"),
        AlbumSlot("first_gift", "Hộp quà đầu tiên", "First gift box", "Mở một hộp quà", "Open a gift box", "gift"),
        AlbumSlot("first_wish", "Điều ước đầu tiên", "First wish", "Giúp Asa một điều ước", "Grant one of Asa's wishes", "star"),
        AlbumSlot("first_walk", "Lần đầu đi dạo", "First walk", "Xong một việc trong AsaLife", "Finish something in AsaLife", "leaf"),
        AlbumSlot("week_together", "Một tuần bên nhau", "A week together", "Ghé nhà 7 ngày", "Visit on 7 days", "heart"),
        AlbumSlot("welcome_back", "Ngày bạn trở về", "The day you came back", "Một bí mật nhỏ", "A little secret", "heart"),
        AlbumSlot("bond_3", "Thành bạn thân thiện", "Friendly", "Thân thiết hơn với Asa", "Grow closer to Asa", "heart"),
        AlbumSlot("bond_5", "Tri kỷ", "Kindred spirits", "Thân thiết hơn nữa", "Even closer", "heart"),
        AlbumSlot("bond_7", "Mãi bên nhau", "Always together", "Mốc thân thiết cuối", "The last bond level", "heart"),
    ) + SETS.map { AlbumSlot("set_${it.id}", "Đủ bộ ${it.name}", "${it.nameEn} complete", "Sưu tập đủ một bộ đồ", "Complete a furniture set", "box") }

    /** Album slot ids that are filled, with the local date each moment happened. */
    fun albumDates(
        visits: Set<LocalDate>,
        gifts: Set<LocalDate>,
        wishes: Set<LocalDate>,
        walks: Set<LocalDate>,
        welcome: Set<LocalDate>,
        bondLevels: Map<Int, LocalDate>,
        sets: Map<String, LocalDate>,
    ): Map<String, LocalDate> {
        val out = mutableMapOf<String, LocalDate>()
        visits.minOrNull()?.let { out["first_day"] = it }
        gifts.minOrNull()?.let { out["first_gift"] = it }
        wishes.minOrNull()?.let { out["first_wish"] = it }
        walks.minOrNull()?.let { out["first_walk"] = it }
        visits.sorted().getOrNull(6)?.let { out["week_together"] = it }
        welcome.minOrNull()?.let { out["welcome_back"] = it }
        for (lv in listOf(3, 5, 7)) bondLevels[lv]?.let { out["bond_$lv"] = it }
        for ((id, d) in sets) out["set_$id"] = d
        return out
    }
}
