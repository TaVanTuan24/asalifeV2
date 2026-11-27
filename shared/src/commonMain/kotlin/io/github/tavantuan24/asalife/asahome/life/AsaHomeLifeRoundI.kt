package io.github.tavantuan24.asalife.asahome.life

/**
 * Review round I (game 7.2), G4 + G5: the weekly goal across systems and what the recap says next.
 *
 * - Every week offers two goals: the escalating guest goal of round H and a goal from another system,
 *   rotating week by week (perfect tea x3, read on 2 different days, decorate, photograph 2 friends).
 *   On Monday the player picks one of the two (a card in the room); until then the guest goal counts.
 * - A completed goal gives the week's stamp and the next piece of a 4-week furniture set (the reading
 *   nook): real furniture, granted once per week into the inventory.
 */
object AsaHomeLifeRoundI {
    val SYSTEM_GOALS = listOf(
        AsaHomeLifeRoundH.WeeklyGoal("wk_tea_perfect_3", "Pha 3 ấm trà hoàn hảo", "Brew 3 perfect teas", "tea_perfect", 3),
        AsaHomeLifeRoundH.WeeklyGoal("wk_read_days_2", "Đọc sách cùng Asa vào 2 ngày khác nhau", "Read with Asa on 2 different days", "read_days", 2),
        AsaHomeLifeRoundH.WeeklyGoal("wk_decorate_3", "Trang trí phòng: đặt hoặc dời 3 món", "Decorate: place or move 3 items", "decorate", 3),
        AsaHomeLifeRoundH.WeeklyGoal("wk_photo_guests_2", "Chụp ảnh 2 bạn nhỏ khác nhau", "Photograph 2 different little friends", "photo_guests", 2),
    )
    /** This week's system goal: the four walk in order week after week. */
    fun systemGoal(isoWeek: String): AsaHomeLifeRoundH.WeeklyGoal =
        SYSTEM_GOALS[AsaHomeLifeRoundG.weekCode(isoWeek).mod(SYSTEM_GOALS.size)]

    /** The two goals offered this week: [guest goal (round H, escalating), the system goal]. */
    fun options(isoWeek: String, guestLevel: Int): List<AsaHomeLifeRoundH.WeeklyGoal> =
        listOf(AsaHomeLifeRoundH.weeklyGoal(guestLevel), systemGoal(isoWeek))

    /** The 4-week set: the reading nook (furniture that already ships), one piece per completed week. */
    const val SET_ID = "reading"
    val SET_NAME = "Góc đọc sách"
    val SET_NAME_EN = "Reading nook"
    val SET_PIECES = listOf("armchair_peach", "bookshelf_open", "books_stack", "lamp_round_floor")
    fun grantId(isoWeek: String) = "asahome_weekly_set_$isoWeek"

    /** The week's stamp (a keepsake-like line in the recap; one per completed week). */
    fun stamp(isoWeek: String): String = "Tem tuần ${isoWeek.substringAfter("-W").trimStart('0')}"
    fun stampEn(isoWeek: String): String = "Week ${isoWeek.substringAfter("-W").trimStart('0')} stamp"
}
