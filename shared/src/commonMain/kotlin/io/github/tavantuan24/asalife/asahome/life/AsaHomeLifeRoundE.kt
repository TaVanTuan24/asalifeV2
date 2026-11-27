package io.github.tavantuan24.asalife.asahome.life

/**
 * Review round E (game 6.6): pacing constants, the memory layer's arrival callbacks, "Ngồi cùng"
 * two-step exchanges, the single "Asa mong…" wish list, guest milestone mini-stories and honest
 * invite copy. Vietnamese copy in the existing tone: warm, small, no dashes, no guilt.
 */
object AsaHomeLifeRoundE {
    // ---------------------------------------------------------------- pacing
    /** Reversible: false = the next story starts right after the last chapter (round 4 behaviour). */
    const val STORY_WAITS_FOR_MONDAY = false   // round F (t286u): the next story starts right away
    const val CHAPTERS_WEEKDAY = 1
    const val CHAPTERS_WEEKEND = 2          // Saturday and Sunday

    // ---------------------------------------------------------------- memory: arrival callbacks
    /**
     * One line on arrival that remembers something real. Placeholders: {mood} (yesterday's mood
     * word), {item} (last thing bought), {guest} (last guest, or its name), {story} (last finished
     * story), {days} (days since the last visit). [needs] lists the facts a line needs.
     */
    data class Callback(val id: String, val text: String, val needs: Set<String>)

    val CALLBACKS = listOf(
        Callback("cb_mood_sad_1", "Hôm qua bạn thấy buồn, hôm nay đỡ hơn chưa? Asa pha trà sẵn rồi nè.", setOf("mood_low")),
        Callback("cb_mood_sad_2", "Asa nhớ hôm qua bạn hơi {mood}. Hôm nay mình đi chậm thôi nha.", setOf("mood_low")),
        Callback("cb_mood_stress_1", "Hôm qua căng thẳng quá ha. Ngồi xuống đây với Asa một lát đã.", setOf("mood_stressed")),
        Callback("cb_mood_tired_1", "Hôm qua bạn mệt, tối qua ngủ ngon không? Asa để đèn dịu cho bạn.", setOf("mood_tired")),
        Callback("cb_mood_happy_1", "Hôm qua bạn vui ghê, Asa vẫn còn vui lây tới giờ.", setOf("mood_happy")),
        Callback("cb_mood_ok_1", "Hôm qua là một ngày bình thường dễ thương. Hôm nay chắc cũng vậy nha.", setOf("mood_ok")),
        Callback("cb_item_1", "{item} mình mua hôm trước, Asa dùng mỗi ngày luôn đó.", setOf("item")),
        Callback("cb_item_2", "Asa lau {item} sạch bong rồi, bạn nhìn thử xem.", setOf("item")),
        Callback("cb_item_3", "Từ hôm có {item}, phòng mình thấy ấm hơn hẳn.", setOf("item")),
        Callback("cb_guest_1", "{guest} hôm trước ghé chơi, Asa vẫn để chỗ cũ chờ nó quay lại.", setOf("guest")),
        Callback("cb_guest_2", "Asa cứ nhìn ra cửa hoài, mong {guest} ghé nữa.", setOf("guest")),
        Callback("cb_guest_3", "Bạn còn nhớ {guest} không? Asa kể nó nghe về bạn rồi đó.", setOf("guest")),
        Callback("cb_story_1", "Asa vẫn nghĩ về truyện {story}, đoạn cuối dễ thương ghê.", setOf("story")),
        Callback("cb_story_2", "Đọc xong {story} rồi, Asa hơi nhớ mấy nhân vật trong đó.", setOf("story")),
        Callback("cb_story_3", "Hôm nào rảnh mình đọc lại {story} nha, Asa thích lắm.", setOf("story")),
        Callback("cb_days_2", "Hai hôm rồi mới gặp, Asa có cả đống chuyện muốn kể.", setOf("days_2")),
        Callback("cb_days_3", "{days} ngày rồi đó, Asa nhớ bạn ghê. Không sao, bạn về là vui rồi.", setOf("days_3")),
        Callback("cb_days_7", "Lâu lắm mới gặp nè. Asa tưới cây đều, chờ bạn về đó.", setOf("days_7")),
        Callback("cb_daily_1", "Hôm qua gặp, hôm nay lại gặp. Asa thích nhịp này lắm.", setOf("days_1")),
        Callback("cb_daily_2", "Bạn ghé đều ghê, Asa để dành chỗ ngồi quen cho bạn rồi.", setOf("days_1", "streak_3")),   // round F: a real streak
        Callback("cb_item_guest", "{guest} hôm trước ngồi ngay cạnh {item} đó, nhìn đáng yêu lắm.", setOf("item", "guest")),
        Callback("cb_story_mood", "Hôm qua bạn {mood}, nên Asa chọn sẵn một đoạn trong {story} để đọc cùng.", setOf("story", "mood_low")),
    )

    val MOOD_WORD = mapOf("happy" to "vui", "ok" to "bình thường", "tired" to "mệt", "sad" to "buồn", "stressed" to "căng thẳng")

    // ---------------------------------------------------------------- "Ngồi cùng": two-step exchanges
    data class Reply(val text: String, val answer: String)
    data class Talk(val id: String, val ask: String, val replies: List<Reply>)

    private fun t(id: String, ask: String, vararg r: Pair<String, String>) = Talk(id, ask, r.map { Reply(it.first, it.second) })

    val TALKS = listOf(
        t("t_day", "Hôm nay của bạn thế nào?", "Cũng ổn" to "Ổn là tốt rồi, mình ngồi thêm chút nha.", "Hơi mệt" to "Vậy dựa vào gối đi, Asa ngồi yên cạnh bạn.", "Vui lắm" to "Kể Asa nghe với, Asa muốn vui cùng."),
        t("t_tea", "Bạn thích trà nóng hay trà đá?", "Trà nóng" to "Giống Asa! Lát Asa pha một ấm nha.", "Trà đá" to "Mát ghê. Mùa hè Asa sẽ làm trà đá chanh."),
        t("t_rain", "Bạn có thích tiếng mưa không?", "Thích lắm" to "Asa cũng vậy, nghe mưa dễ ngủ ghê.", "Không thích" to "Vậy khi mưa, Asa bật nhạc nhẹ cho bạn nha.", "Tùy hôm" to "Ừ, có hôm mưa buồn, có hôm mưa vui."),
        t("t_color", "Màu bạn thích nhất là màu gì?", "Màu hồng" to "Như cái áo khoác của Asa nè!", "Xanh bạc hà" to "Trời ơi, màu Asa mê nhất luôn.", "Màu khác" to "Hôm nào bạn chỉ Asa xem, Asa muốn biết."),
        t("t_morning", "Bạn là người dậy sớm hay thức khuya?", "Dậy sớm" to "Giỏi ghê, Asa hay ngủ nướng một chút.", "Thức khuya" to "Nhớ ngủ đủ nha, Asa để đèn ngủ cho bạn."),
        t("t_food", "Món ăn làm bạn thấy dễ chịu nhất là gì?", "Món nước nóng" to "Một bát canh nóng là ấm cả người.", "Đồ ngọt" to "Asa cũng mê bánh, mình chia nhau nha.", "Cơm nhà" to "Cơm nhà là nhất, Asa hiểu mà."),
        t("t_plant", "Nếu trồng một cây, bạn chọn cây gì?", "Cây có hoa" to "Hoa nở là cả phòng sáng lên.", "Cây lá xanh" to "Dễ chăm mà nhìn mát mắt, Asa thích.", "Xương rồng" to "Nhỏ mà kiên nhẫn ghê, giống bạn đó."),
        t("t_book", "Bạn thích truyện kết thúc vui hay để ngỏ?", "Kết vui" to "Asa cũng vậy, đọc xong thấy ấm lòng.", "Để ngỏ" to "Vậy mình tự nghĩ tiếp đoạn sau nha."),
        t("t_weekend", "Cuối tuần bạn thích làm gì?", "Ngủ thật đã" to "Ngủ đủ là món quà cho bản thân.", "Đi chơi" to "Đi về nhớ kể Asa nghe nha.", "Ở nhà" to "Ở nhà cùng Asa, vậy là đủ vui."),
        t("t_music", "Lúc làm việc bạn có nghe nhạc không?", "Có" to "Hôm nào bạn chọn bài, Asa nghe cùng.", "Thích yên tĩnh" to "Vậy Asa ngồi im lặng cạnh bạn nha."),
        t("t_season", "Bạn thích mùa nào nhất?", "Mùa xuân" to "Mùa của chồi non, Asa thích lắm.", "Mùa hè" to "Nắng vàng với kem mát, nghe vui ghê.", "Mùa thu đông" to "Áo len với trà nóng, đúng gu Asa."),
        t("t_small_win", "Hôm nay có chuyện gì nhỏ mà vui không?", "Có một chút" to "Chuyện nhỏ vui cũng đáng nhớ lắm.", "Chưa có" to "Vậy ngồi đây với Asa tính là một nha."),
        t("t_place", "Nếu được đi đâu đó, bạn muốn đi đâu?", "Biển" to "Nghe sóng chắc dễ chịu lắm.", "Núi" to "Không khí lạnh với sương mù, Asa muốn thử.", "Một quán nhỏ" to "Một quán quen với tách trà, vậy là đủ."),
        t("t_sleep", "Tối qua bạn ngủ ngon không?", "Ngon" to "Tốt quá, hôm nay chắc nhẹ người.", "Không ngon lắm" to "Tối nay đi ngủ sớm một chút nha, Asa nhắc."),
        t("t_animal", "Bạn thích mèo, thỏ hay chim hơn?", "Mèo" to "Bé mèo hay ghé nhà mình đó!", "Thỏ" to "Thỏ mũi hồng dễ thương ghê.", "Chim" to "Sáng nào nghe chim hót cũng vui."),
        t("t_hobby", "Dạo này bạn có sở thích gì mới không?", "Có" to "Hôm nào chỉ Asa với, Asa muốn học.", "Chưa" to "Không sao, nghỉ ngơi cũng là sở thích."),
        t("t_childhood", "Hồi bé bạn thích chơi gì?", "Đọc truyện" to "Giống Asa ghê, mình là bạn đọc từ bé.", "Chạy nhảy" to "Năng động ghê, chắc vui lắm.", "Vẽ tranh" to "Hôm nào vẽ Asa một bức nha."),
        t("t_dream", "Bạn có ước mơ nhỏ nào không?", "Có" to "Asa sẽ cổ vũ bạn từng chút một.", "Đang nghĩ" to "Nghĩ chậm thôi, ước mơ không cần vội."),
        t("t_cozy", "Thứ gì làm bạn thấy an toàn nhất?", "Chăn ấm" to "Asa cũng có một cái chăn quen.", "Người thân" to "Có người thương ở cạnh là yên lòng.", "Căn phòng này" to "Asa vui ghê khi nghe vậy."),
        t("t_snack", "Giờ này ăn gì nhẹ nhẹ thì hợp nhỉ?", "Bánh quy" to "Bánh quy với trà, chuẩn luôn.", "Trái cây" to "Ngọt mà mát, Asa thích.", "Thôi khỏi" to "Vậy uống chút nước ấm nha."),
        t("t_window", "Bạn thích ngồi gần cửa sổ không?", "Thích" to "Asa cũng hay ngồi đó ngắm trời.", "Không lắm" to "Vậy mình ngồi góc ấm bên trong nha."),
        t("t_name", "Nếu Asa đặt tên cho gấu bông mới, bạn gợi ý tên gì?", "Bánh Bao" to "Tròn tròn mềm mềm, hợp ghê.", "Mây" to "Nghe nhẹ nhàng quá, Asa thích.", "Để Asa tự chọn" to "Vậy Asa nghĩ thêm rồi kể bạn nha."),
        t("t_work", "Việc hôm nay của bạn nhiều không?", "Nhiều lắm" to "Làm từng việc một thôi, Asa ở đây.", "Vừa vừa" to "Vừa sức là tốt nhất rồi.", "Ít" to "Vậy hôm nay mình thong thả nha."),
        t("t_smell", "Bạn thích mùi gì nhất?", "Mùi mưa" to "Mùi đất sau mưa thơm lạ ghê.", "Mùi bánh nướng" to "Asa đói luôn rồi đó.", "Mùi trà" to "Vậy mình hợp nhau thật."),
        t("t_thunder", "Asa hơi sợ sấm. Bạn sợ gì không?", "Có một chút" to "Vậy lúc sợ mình ngồi gần nhau nha.", "Không sợ gì" to "Vậy lúc có sấm, bạn ở cạnh Asa nha."),
        t("t_gift", "Món quà nhỏ nào làm bạn vui nhất?", "Một lá thư" to "Asa sẽ viết cho bạn một lá thư.", "Đồ ăn" to "Lần sau Asa nấu cho bạn món ngon.", "Một lời khen" to "Bạn giỏi lắm đó, thật đó."),
        t("t_slow", "Bạn có hay cho mình nghỉ không?", "Có" to "Tốt quá, nghỉ đúng lúc là giỏi.", "Ít khi" to "Vậy giờ nghỉ một phút cùng Asa nha."),
        t("t_tomorrow", "Ngày mai bạn mong điều gì?", "Một ngày nhẹ" to "Asa mong vậy cho bạn luôn.", "Gặp người thương" to "Nghe vui ghê, nhớ kể Asa nha.", "Chưa biết" to "Mai tới rồi tính, giờ cứ ngồi đây."),
        t("t_light", "Bạn thích đèn vàng hay đèn trắng?", "Đèn vàng" to "Ấm ghê, Asa cũng chọn đèn vàng.", "Đèn trắng" to "Sáng rõ dễ làm việc, cũng hay."),
        t("t_together", "Ngồi im với nhau thế này bạn thấy sao?", "Dễ chịu" to "Asa cũng thấy vậy, không cần nói gì.", "Hơi lạ" to "Từ từ sẽ quen, Asa không vội đâu."),
    )

    // ---------------------------------------------------------------- one wish list: "Asa mong…"
    const val WISH_INTERACT_REWARD = 5L
    const val WISH_ROOM_REWARD = 10L
    const val WISH_TITLE = "Asa mong…"

    // ---------------------------------------------------------------- guests: milestone mini-stories
    /** (kind, milestone) -> 3 lines Asa tells when the milestone gift is opened. */
    val MILESTONE_STORIES: Map<String, List<String>> = mapOf(
        "cat|3" to listOf("Bé mèo ghé lần thứ ba rồi đó.", "Lần này nó còn dụi đầu vào chân Asa.", "Chắc nó coi nhà mình là chỗ quen rồi."),
        "cat|10" to listOf("Mười lần rồi! Bé mèo có chỗ nằm riêng trên thảm.", "Hôm qua nó mang tới một chiếc lá khô.", "Asa nghĩ đó là quà cảm ơn của nó."),
        "cat|25" to listOf("Bé mèo giờ là bạn thân của nhà mình.", "Nó biết cả giờ Asa pha trà.", "Mai mốt mình để dành cho nó một chiếc gối nha."),
        "rabbit|3" to listOf("Bé thỏ ghé ba lần rồi.", "Nó thích gặm lá ở chậu cây gần cửa.", "Asa để dành cho nó một mẩu cà rốt."),
        "rabbit|10" to listOf("Mười lần ghé! Bé thỏ không còn rụt rè nữa.", "Hôm nay nó ngồi ngay cạnh Asa luôn.", "Mũi nó cứ hếch hếch, dễ thương ghê."),
        "rabbit|25" to listOf("Bé thỏ giờ coi vườn mình là nhà thứ hai.", "Nó còn dắt theo một bạn thỏ nhỏ hơn.", "Nhà mình đông vui hẳn lên."),
        "bird|3" to listOf("Bạn chim ghé ba lần rồi.", "Sáng nay nó hót ngay bậu cửa sổ.", "Asa đoán nó thích tiếng nhạc nhà mình."),
        "bird|10" to listOf("Mười lần rồi, bạn chim nhận ra Asa luôn.", "Nó nghiêng đầu nhìn Asa tưới cây.", "Như đang chấm điểm vậy đó."),
        "bird|25" to listOf("Bạn chim làm tổ gần vườn mình rồi.", "Sáng nào cũng có tiếng hót đánh thức Asa.", "Mình có một chiếc đồng hồ báo thức dễ thương nhất."),
    )

    fun milestoneStory(kind: String, milestone: Int): List<String> =
        (MILESTONE_STORIES["$kind|$milestone"] ?: AsaHomeLifeRoundG.MILESTONE_STORIES["$kind|$milestone"]).orEmpty()

    /** Review round E: a guest name the player typed. Letters, digits, spaces; at most 16 chars. */
    fun cleanName(raw: String): String =
        raw.filter { it.isLetterOrDigit() || it == ' ' }.trim().replace(Regex(" +"), " ").take(16).trim()

    // ---------------------------------------------------------------- guaranteed live meeting
    /** An away visit this recent (and a lure in the room) means the guest is still napping there. */
    const val NAP_WINDOW_MS = 2L * 60 * 60 * 1000
}
