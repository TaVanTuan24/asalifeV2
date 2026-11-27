package io.github.tavantuan24.asalife.asahome.economy

/**
 * Single AsaHome price and progression-gate table (vc21 rebalance).
 *
 * Source of truth for house, furniture and renovation-project costs, and for the
 * project unlock gates that used to assume the old placeholder house prices.
 * The bundled catalog ([io.github.tavantuan24.asalife.asahome.catalog.AsaHomeCatalog])
 * reads from here; Room catalog rows are refreshed when [CATALOG_VERSION] increases
 * (currently 2). Manifest `price` fields are display/legacy only (ADR-013).
 *
 * Assumption: daily quest income is at most [DAILY_INCOME] coins
 * (`DailyQuestPolicy.DAILY_REWARD_BUDGET`). Tuning guide is
 * `docs/asahome/ASAHOME_PRICES.md` — change the numbers in this file, bump
 * [CATALOG_VERSION] if furniture or house prices change, and re-run tests.
 *
 * Bands (days of quest income):
 * - starter furniture: a few days (30–200)
 * - mid furniture / starter projects: about a week (400–700)
 * - paid houses: 4 days → 3 weeks (400 / 800 / 1_500 / 2_100)
 */
object AsaHomePrices {
    const val CATALOG_VERSION = 2
    const val DAILY_INCOME = 100L
    /** Debug-only in-room "+coins" tap, only when `host.hello.appDebug` is true. */
    const val DEBUG_GRANT = 500L
    const val DEBUG_TYPE = "GRANT"
    const val DEBUG_SOURCE = "ASAHOME_DEBUG"

    /** In-room daily bonus (on top of AsaLife's 100-coin quest budget; GRANT/ASAHOME_DAILY). */
    const val DAILY_GIFT = 20L
    /** Phase 1 gift box (R1): roll 50/30/15/5 % -> 15/20/30/50 xu, expected 20.5 (≈ DAILY_GIFT). */
    const val GIFT_BOX_SMALL = 15L
    const val GIFT_BOX_MEDIUM = 20L
    const val GIFT_BOX_LARGE = 30L
    const val GIFT_BOX_JACKPOT = 50L
    /** One fulfilled Asa wish (C1); 1 wish/day, 2 from bond level 3. */
    const val WISH_REWARD = 10L
    /** Back after >= 3 days away (R2 soft streak): once per return. */
    const val WELCOME_BACK = 30L
    /** Phase 2 C4/R4: Asa's walk souvenir, once a day after the first AsaLife task. */
    const val WALK_SOUVENIR = 15L
    /** Phase 2 C2: one-time bonus for completing a themed furniture set. */
    const val SET_COMPLETE = 40L
    const val TASK_VISIT = 10L
    const val TASK_TALK = 10L
    const val TASK_PLACE = 15L
    const val HOME_DAILY_TOTAL = DAILY_GIFT + TASK_VISIT + TASK_TALK + TASK_PLACE
    const val ACH_SECOND_HOME = 40L
    const val ACH_STYLIST = 20L
    const val ACH_DECORATOR = 30L
    const val ACH_COLLECTOR = 50L
    const val ACH_STREAK3 = 40L

    const val STARTER_ROOM = 0L
    const val COZY_STUDIO = 400L
    const val MODERN_APARTMENT = 800L
    const val TOWNHOUSE = 1_500L
    const val DREAM_VILLA = 2_100L

    val houses: Map<String, Long> = mapOf(
        "starter_room" to STARTER_ROOM,
        "cozy_studio" to COZY_STUDIO,
        "modern_apartment" to MODERN_APARTMENT,
        "townhouse" to TOWNHOUSE,
        "dream_villa" to DREAM_VILLA,
    )

    val furniture: Map<String, Long> = mapOf(
        "bed_single_pink" to 200L,
        "bed_single_mint" to 150L,
        "bed_double_lavender" to 700L,
        "bed_bunk_sky" to 500L,
        "sofa_pink" to 500L,
        "sofa_mint" to 500L,
        "sofa_long_lavender" to 600L,
        "sofa_corner_peach" to 900L,
        "armchair_peach" to 200L,
        "armchair_relax_sky" to 700L,
        "chair_desk_lavender" to 60L,
        "chair_cushion_pink" to 50L,
        "stool_bar_mint" to 60L,
        "bench_cushion_butter" to 80L,
        "desk_wood" to 200L,
        "table_round_wood" to 120L,
        "table_cloth_pink" to 150L,
        "table_coffee_wood" to 80L,
        "table_coffee_glass" to 200L,
        "side_table_drawers" to 80L,
        "bookshelf_open" to 150L,
        "bookshelf_wide" to 250L,
        "bookshelf_low" to 120L,
        "cabinet_tv" to 400L,
        "kitchen_fridge" to 500L,
        "kitchen_stove" to 400L,
        "kitchen_cabinet" to 150L,
        "kitchen_sink" to 300L,
        "coffee_machine" to 80L,
        "lamp_round_floor" to 80L,
        "lamp_square_floor" to 80L,
        "lamp_round_table" to 50L,
        "lamp_wall" to 80L,
        "plant_potted" to 80L,
        "plant_small_a" to 30L,
        "plant_small_b" to 30L,
        "rug_round_pink" to 80L,
        "rug_rect_mint" to 120L,
        "rug_rounded_lavender" to 180L,
        "rug_doormat" to 30L,
        "teddy_bear" to 150L,
        "books_stack" to 30L,
        "radio_retro" to 80L,
        "tv_modern" to 1_000L,
        "laptop" to 600L,
        "window_curtain_pink" to 200L,
        "window_small_mint" to 80L,
        "painting_sakura" to 100L,
        "clock_round" to 60L,
        "mirror_wall" to 80L,
    )

    val projects: Map<String, Long> = mapOf(
        "expand_room:starter_main" to 200L,
        "wallpaper:starter_room:stripe_mint" to 80L,
        "floor:starter_room:carpet_pink" to 80L,
        "upgrade:starter_room:cozy_bed" to 200L,
        "unlock_room:studio_balcony" to 300L,
        "expand_room:studio_main" to 400L,
        "wallpaper:cozy_studio:dots_pink" to 150L,
        "floor:cozy_studio:wood_honey" to 150L,
        "unlock_room:apt_study" to 600L,
        "unlock_room:apt_balcony" to 500L,
        "upgrade:modern_apartment:lounge" to 500L,
        "wallpaper:modern_apartment:stars_lavender" to 200L,
        "expand_room:town_living" to 700L,
        "unlock_room:town_garden" to 800L,
        "floor:townhouse:marble_lavender" to 300L,
        "wallpaper:townhouse:wainscot_sky" to 250L,
        "unlock_room:villa_pool" to 1_000L,
        "floor:dream_villa:carpet_pink" to 400L,
        "wallpaper:dream_villa:stripe_mint" to 200L,
        "upgrade:dream_villa:media" to 700L,
    )

    /** Progression gates, scaled to the same "weeks, not months" rule. */
    object Gates {
        const val STUDIO_WALL_EARNED = 400L
        const val APT_WALL_EARNED = 800L
        const val TOWN_FLOOR_EARNED = 1_200L
        const val VILLA_FLOOR_EARNED = 2_000L
        const val STUDIO_EXPAND_DAYS = 5
        const val APT_STUDY_DAYS = 10
        const val APT_STUDY_GOALS = 8
        const val APT_LOUNGE_DAYS = 8
        const val TOWN_EXPAND_DAYS = 14
        const val TOWN_GARDEN_STREAK = 7          // review round J: legacy, see the active-day gates below
        /** Review round J (G5): active days instead of a streak, about 1.5x the old streak. */
        const val STUDIO_BALCONY_STREAK = 3
        const val STUDIO_BALCONY_DAYS = 5
        const val APT_BALCONY_STREAK = 7
        const val APT_BALCONY_DAYS = 11
        const val TOWN_GARDEN_DAYS = 11
        const val TOWN_WALL_WAKES = 10
        const val VILLA_POOL_STREAK = 14
        const val VILLA_POOL_DAYS = 21
        const val VILLA_MEDIA_GOALS = 15
        const val STUDIO_FLOOR_GOALS = 4
    }

    fun house(id: String): Long = houses.getValue(id)
    fun furniture(id: String): Long = furniture.getValue(id)
    fun project(id: String): Long = projects.getValue(id)
}
