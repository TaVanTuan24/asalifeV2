package io.github.tavantuan24.asalife.asahome.life

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Review round F (game 6.7 + decisions t286u): remembered preferences and their callbacks, more
 * "Ngồi cùng" exchanges with follow-ups, story choices / beats / fuller chapters, guest tastes that
 * change over time, and three seasonal events (Tết, mùa mưa, Giáng sinh). Vietnamese copy in the
 * existing tone: warm, small, no dashes, no guilt. Seasonal events only reward; nothing is missable.
 */
object AsaHomeLifeRoundF {
    // ---------------------------------------------------------------- pacing (decisions t286u)
    const val CHAPTERS_PER_DAY = 2
    /** The second (and later) story finished in one ISO week pays about half of the first. */
    const val SECOND_STORY_REWARD = 30L
    /** {item} in a callback only when the item is placed and was bought within this many days. */
    const val ITEM_RECENT_DAYS = 7
    /** cb_daily_2 needs a real streak of this many days in a row. */
    const val DAILY_STREAK = 3

    // ---------------------------------------------------------------- memory: preferences
    /** prefs key for the book picked in "Đọc sách" (value = index in AsaHomeLifeExtras.BOOKS). */
    const val PREF_BOOK = "read_book"
    val BOOK_VI = listOf("truyện cổ tích", "sách về cây", "tập thơ")

    /**
     * Callbacks gated on a remembered answer: needs "pref:<key>=<index>". They join the round E
     * callbacks (feelings and long absences still come first).
     */
    val PREF_CALLBACKS = listOf(
        AsaHomeLifeRoundE.Callback("cbp_tea_hot", "Asa nhớ bạn thích trà nóng, nên ấm trà đang ủ sẵn trên bàn rồi nè.", setOf("pref:t_tea=0")),
        AsaHomeLifeRoundE.Callback("cbp_tea_ice", "Bạn thích trà đá đúng không? Asa để sẵn mấy viên đá trong tủ rồi.", setOf("pref:t_tea=1")),
        AsaHomeLifeRoundE.Callback("cbp_rain_love", "Hôm trước bạn nói thích tiếng mưa, Asa cứ mong trời mưa để kể bạn nghe.", setOf("pref:t_rain=0")),
        AsaHomeLifeRoundE.Callback("cbp_rain_music", "Asa nhớ bạn không thích mưa lắm, nên chọn sẵn một bài nhạc nhẹ rồi.", setOf("pref:t_rain=1")),
        AsaHomeLifeRoundE.Callback("cbp_color_pink", "Asa thấy một bông hoa màu hồng ngoài vườn, nghĩ ngay tới bạn.", setOf("pref:t_color=0")),
        AsaHomeLifeRoundE.Callback("cbp_color_mint", "Hôm nay Asa mặc gì cũng muốn có chút xanh bạc hà, giống màu bạn thích.", setOf("pref:t_color=1")),
        AsaHomeLifeRoundE.Callback("cbp_early", "Người dậy sớm về rồi nè! Asa cũng cố dậy sớm theo bạn đó.", setOf("pref:t_morning=0")),
        AsaHomeLifeRoundE.Callback("cbp_late", "Bạn hay thức khuya, tối qua có ngủ đủ không? Asa để đèn ngủ cho bạn rồi.", setOf("pref:t_morning=1")),
        AsaHomeLifeRoundE.Callback("cbp_sweet", "Asa để dành một miếng bánh ngọt, vì nhớ bạn mê đồ ngọt.", setOf("pref:t_food=1")),
        AsaHomeLifeRoundE.Callback("cbp_soup", "Trời này mà có bát canh nóng như bạn thích thì hết ý.", setOf("pref:t_food=0")),
        AsaHomeLifeRoundE.Callback("cbp_cat", "Bạn thích mèo nhất mà, Asa đoán hôm nay bé mèo sẽ ghé.", setOf("pref:t_animal=0")),
        AsaHomeLifeRoundE.Callback("cbp_bunny", "Asa vừa thấy dấu chân thỏ ngoài vườn, bạn thích thỏ nhất đúng không?", setOf("pref:t_animal=1")),
        AsaHomeLifeRoundE.Callback("cbp_book_fairy", "Asa đọc thêm một truyện cổ tích nữa, đoạn này chắc bạn sẽ thích.", setOf("pref:read_book=0")),
        AsaHomeLifeRoundE.Callback("cbp_book_plant", "Cuốn sách về cây hôm trước dạy Asa cách tưới cây đúng giờ đó.", setOf("pref:read_book=1")),
        AsaHomeLifeRoundE.Callback("cbp_book_poem", "Asa thuộc được một câu trong tập thơ hôm trước rồi, đọc bạn nghe nha.", setOf("pref:read_book=2")),
    )

    /** A tea care line that remembers the tea preference (said after the moment, when known). */
    val TEA_PREF_LINE = mapOf(
        0 to "Trà nóng đúng kiểu bạn thích nè, thổi nhẹ rồi hẵng uống nha.",
        1 to "Asa thêm đá cho bạn rồi đó, trà đá mát lạnh luôn.",
    )
    /** The tea wish remembers it too. */
    val TEA_WISH_NAME = mapOf(0 to "uống một ấm trà nóng cùng bạn", 1 to "làm một ly trà đá chanh cho bạn")

    // ---------------------------------------------------------------- "Ngồi cùng": 30 more, with follow-ups
    data class FTalk(val talk: AsaHomeLifeRoundE.Talk, val after: String = "")

    private fun t(id: String, ask: String, vararg r: Pair<String, String>) =
        AsaHomeLifeRoundE.Talk(id, ask, r.map { AsaHomeLifeRoundE.Reply(it.first, it.second) })

    val TALKS_F = listOf(
        // follow-ups: only after the earlier answer (after = "talkId=index")
        FTalk(t("f_tea_hot", "Bạn thích trà nóng, vậy trà nhài hay trà sen?", "Trà nhài" to "Thơm dịu ghê, mai Asa pha trà nhài.", "Trà sen" to "Sang ghê, để Asa tìm trà sen về."), "t_tea=0"),
        FTalk(t("f_tea_ice", "Trà đá thì bạn thích thêm chanh hay thêm đào?", "Chanh" to "Chua chua mát mát, chuẩn mùa hè.", "Đào" to "Ngọt ngọt thơm thơm, Asa thích luôn."), "t_tea=1"),
        FTalk(t("f_rain_sound", "Lúc mưa bạn thích nằm nghe hay ngồi ngắm?", "Nằm nghe" to "Vậy Asa để gối êm sẵn cho bạn.", "Ngồi ngắm" to "Mình ngồi bên cửa sổ cùng nhau nha."), "t_rain=0"),
        FTalk(t("f_pink", "Bạn thích hồng phấn hay hồng đào?", "Hồng phấn" to "Nhẹ nhàng như mây buổi sáng.", "Hồng đào" to "Ấm áp ghê, giống má Asa lúc ngại."), "t_color=0"),
        FTalk(t("f_early", "Dậy sớm thì bạn làm gì đầu tiên?", "Uống nước" to "Thói quen tốt ghê, Asa học theo.", "Vươn vai" to "Asa cũng vươn vai theo bạn nè."), "t_morning=0"),
        FTalk(t("f_late", "Thức khuya thì bạn hay làm gì?", "Làm việc" to "Nhớ nghỉ mắt nha, Asa nhắc đó.", "Xem phim" to "Hôm nào kể Asa nghe phim hay nha."), "t_morning=1"),
        FTalk(t("f_sweet", "Đồ ngọt thì bánh hay chè?", "Bánh" to "Bánh bông lan cà rốt của bà là nhất.", "Chè" to "Chè đậu xanh mát lạnh, nghe thèm ghê."), "t_food=1"),
        FTalk(t("f_cat", "Bạn thích mèo mập hay mèo gầy?", "Mèo mập" to "Tròn tròn ôm sướng tay ghê.", "Mèo nào cũng thích" to "Đúng rồi, mèo nào cũng dễ thương."), "t_animal=0"),
        FTalk(t("f_flower", "Cây có hoa thì bạn muốn hoa màu gì?", "Màu vàng" to "Như nắng sớm vậy đó.", "Màu tím" to "Dịu dàng ghê, Asa thích."), "t_plant=0"),
        FTalk(t("f_sea", "Đi biển thì bạn thích bình minh hay hoàng hôn?", "Bình minh" to "Dậy sớm ngắm mặt trời, nghe đã ghê.", "Hoàng hôn" to "Trời cam hồng, Asa mê lắm."), "t_place=0"),
        // new everyday exchanges
        FTalk(t("t_breakfast", "Sáng nay bạn ăn gì chưa?", "Ăn rồi" to "Giỏi quá, có sức làm việc rồi.", "Chưa ăn" to "Ăn chút gì đi nha, Asa lo đó.")),
        FTalk(t("t_walk", "Bạn có thích đi dạo buổi tối không?", "Có" to "Đi dạo xong về kể Asa nghe nha.", "Lười lắm" to "Vậy mình đi dạo trong phòng thôi.")),
        FTalk(t("t_movie", "Bạn thích phim vui hay phim cảm động?", "Phim vui" to "Cười nhiều là khỏe người.", "Phim cảm động" to "Nhớ mang khăn giấy theo nha.", "Phim hoạt hình" to "Asa cũng mê hoạt hình lắm.")),
        FTalk(t("t_stars", "Bạn có hay ngắm sao không?", "Có" to "Hôm nào mình đếm sao cùng nhau.", "Ít khi" to "Tối nay thử ngó lên trời một chút nha.")),
        FTalk(t("t_song", "Gần đây bạn hay nghe bài gì?", "Nhạc nhẹ" to "Asa cũng thích nhạc nhẹ khi đọc sách.", "Nhạc sôi động" to "Nghe là muốn nhún nhảy liền.", "Không nhớ nữa" to "Không sao, mình nghe tiếng mưa cũng được.")),
        FTalk(t("t_friend", "Hôm nay bạn có nói chuyện với ai vui không?", "Có" to "Vui ghê, Asa mừng cho bạn.", "Chưa" to "Vậy nói chuyện với Asa nè.")),
        FTalk(t("t_drink", "Ngoài trà ra bạn thích uống gì?", "Cà phê" to "Nhớ đừng uống muộn quá nha.", "Sữa" to "Một ly sữa ấm trước khi ngủ, tuyệt ghê.", "Nước lọc" to "Tốt cho sức khỏe nhất rồi.")),
        FTalk(t("t_pet_name", "Nếu nuôi thú cưng, bạn đặt tên gì?", "Mochi" to "Nghe là muốn ôm liền.", "Bơ" to "Dễ thương ghê, tròn tròn như trái bơ.", "Chưa nghĩ ra" to "Từ từ nghĩ, tên hay sẽ tới.")),
        FTalk(t("t_cloud", "Hôm nay mây hình gì vậy ta?", "Hình con mèo" to "Chắc bé mèo đang bay trên trời.", "Hình cái bánh" to "Trời ơi, đói rồi đó hả?")),
        FTalk(t("t_kindness", "Hôm nay có ai làm bạn vui không?", "Có" to "Người tốt thật, kể Asa nghe với.", "Mình tự làm mình vui" to "Giỏi ghê, vậy là tuyệt nhất.")),
        FTalk(t("t_rest_day", "Ngày nghỉ lý tưởng của bạn trông thế nào?", "Ngủ tới trưa" to "Nghe hạnh phúc ghê.", "Đi cà phê" to "Một quán quen là đủ vui.", "Ở nhà dọn dẹp" to "Nhà gọn thì lòng cũng nhẹ.")),
        FTalk(t("t_fruit", "Bạn thích trái cây gì nhất?", "Xoài" to "Ngọt lịm luôn, Asa thích.", "Dưa hấu" to "Mát rượi, mùa hè là phải có.", "Cam" to "Nhiều vitamin, khỏe re.")),
        FTalk(t("t_scent", "Bạn thích nến thơm mùi gì?", "Vani" to "Ngọt ngào ấm áp ghê.", "Oải hương" to "Dễ ngủ lắm luôn.")),
        FTalk(t("t_learn", "Dạo này bạn có đang học gì không?", "Có" to "Chăm ghê, Asa cổ vũ bạn.", "Đang nghỉ" to "Nghỉ ngơi cũng cần mà.")),
        FTalk(t("t_cozy_drink", "Trời lạnh thì bạn muốn uống gì?", "Cacao nóng" to "Ấm cả bụng luôn.", "Trà gừng" to "Cay cay ấm ấm, chuẩn rồi.")),
        FTalk(t("t_photo", "Bạn thích chụp ảnh không?", "Thích lắm" to "Mình chụp chung một tấm nha.", "Ngại lắm" to "Không sao, Asa chụp cây cũng được.")),
        FTalk(t("t_sound", "Âm thanh nào làm bạn thấy yên bình?", "Tiếng mưa" to "Asa cũng vậy luôn.", "Tiếng chim" to "Sáng nào bạn chim cũng hót đó.", "Im lặng" to "Vậy mình ngồi yên với nhau.")),
        FTalk(t("t_brave", "Gần đây bạn có làm điều gì can đảm không?", "Có" to "Giỏi quá, Asa tự hào về bạn.", "Chưa" to "Ghé thăm Asa cũng là can đảm rồi.")),
        FTalk(t("t_memory", "Bạn có kỷ niệm nào nhỏ mà nhớ mãi không?", "Có" to "Hôm nào kể Asa nghe nha.", "Để mình nghĩ" to "Nghĩ chậm thôi, Asa chờ.")),
        FTalk(t("t_goodnight", "Tối nay bạn muốn ngủ lúc mấy giờ?", "Sớm" to "Tốt quá, ngủ ngon nha.", "Hơi muộn" to "Nhớ đừng thức khuya quá đó.")),
    )

    /** Round E talks + round F talks (about 60). */
    val ALL_TALKS: List<AsaHomeLifeRoundE.Talk> get() = AsaHomeLifeRoundE.TALKS + TALKS_F.map { it.talk }

    fun talkById(id: String): AsaHomeLifeRoundE.Talk? = ALL_TALKS.firstOrNull { it.id == id }

    fun prefMet(prefs: Map<String, Int>, rule: String): Boolean {
        if (rule.isEmpty()) return true
        val k = rule.substringBefore('=')
        val v = rule.substringAfter('=').toIntOrNull() ?: return false
        return prefs[k] == v
    }

    // ---------------------------------------------------------------- stories: fuller chapters
    /** Two more sentences per chapter (8 stories x 7 chapters), appended to the round 2/3 text. */
    val CHAPTER_MORE: Map<String, List<String>> = mapOf(
        "teapot" to listOf(
            "Nét chữ của bà nghiêng nghiêng, mực đã phai màu. Asa đọc đi đọc lại, rồi áp lá thư lên ngực một lúc lâu.",
            "Asa nhắm mắt, nghe như có tiếng nước sôi lách tách trên bếp than. Bà hay nói trà ngon là trà pha cho người mình thương.",
            "Asa lật mảnh giấy ra mặt sau, thấy một hình vẽ ô cửa sổ nhỏ. Asa bật cười, đúng kiểu đố vui của bà.",
            "Nắng rọi lên bậu cửa, lấp lánh những hạt bụi nhỏ. Asa để ý góc phòng nào cũng có nắng, trừ một chỗ dưới gầm giường.",
            "Asa quỳ xuống nhìn theo, thấy một chiếc hộp gỗ phủ bụi. Bé mèo ngồi bên cạnh, vẫy đuôi như muốn nói tìm thấy rồi.",
            "Asa gỡ lớp giấy thật chậm, sợ làm rách. Chiếc nắp còn vương mùi trà nhài, thơm y như ngày xưa.",
            "Ấm trà còn một vết mẻ nhỏ, nhưng Asa thấy vậy lại đẹp hơn. Hai đứa mình ngồi uống trà, nghe như bà đang ngồi cùng.",
        ),
        "musicbox" to listOf(
            "Ngoài trời mưa rả rích, đèn ngủ hắt ánh vàng lên tường. Asa kéo chăn lên tới cằm, lắng tai nghe thật kỹ.",
            "Asa ôm gấu bông, rón rén ngồi dậy. Mỗi lần sấm rền, giai điệu lại ngừng một chút rồi hát tiếp.",
            "Asa đi dọc kệ, áp tai vào từng cuốn sách. Có một cuốn bìa xanh nghe như đang ngân nga.",
            "Asa mở bìa sách ra, bên trong khoét một ô vuông nhỏ. Ai đó đã giấu đồ ở đây từ rất lâu rồi.",
            "Chiếc chìa khóa lạnh và nhỏ xíu, nằm gọn trong lòng bàn tay. Asa đoán nó mở một thứ gì đó rất quan trọng.",
            "Chiếc hộp nằm sau hàng sách cuối, nắp có khắc hình giọt mưa. Asa xoay chìa thật nhẹ, nghe tiếng tách vui tai.",
            "Ngoài trời vẫn mưa, nhưng Asa không còn thấy sợ nữa. Mỗi lần mưa, mình lại mở hộp nhạc nghe cùng nhau nha.",
        ),
        "garden" to listOf(
            "Những giọt nước còn đọng trên lá, lấp lánh như hạt cườm. Asa xắn tay áo, bước chân trần ra bãi cỏ mát lạnh.",
            "Mầm cây cong cong như một dấu hỏi xanh. Asa ngồi xổm xuống, chào nó thật khẽ để nó khỏi giật mình.",
            "Sáng nào bạn chim cũng đậu trên hàng rào, nghiêng đầu nhìn mầm cây. Asa để dành cho bạn ấy mấy hạt hướng dương.",
            "Gió thổi vù vù cả buổi chiều, Asa cứ chạy ra ngó hoài. Mầm cây chao qua chao lại nhưng không hề ngã.",
            "Asa tưới một chút nước, không nhiều quá. Cô nói với mầm cây là cứ lớn từ từ, không cần vội.",
            "Bạn chim cũng ghé, đậu gần đó như cùng canh nụ hoa. Hoàng hôn xuống, nụ hoa khép lại ngủ ngon.",
            "Asa buộc túi hạt bằng một sợi ruy băng hồng. Khu vườn sau mưa giờ có thêm một lời hẹn nhỏ.",
        ),
        "letters" to listOf(
            "Asa cầm lá thư lên soi dưới đèn, giấy mỏng mà thơm mùi hoa. Không có tem, cũng chẳng có địa chỉ.",
            "Chỉ một câu ngắn thôi mà Asa thấy cả ngày nhẹ tênh. Asa kẹp lá thư vào sổ tay cho khỏi nhàu.",
            "Cánh hoa màu tím nhạt, ép phẳng tới mức nhìn xuyên được ánh đèn. Asa đặt nó cạnh cửa sổ cho nắng sưởi.",
            "Asa lấy những lá thư cũ của bà ra so thử, thấy giống mà cũng không giống. Có lẽ ai đó học viết theo bà.",
            "Asa phì cười, thôi thì mèo không biết đọc, cũng không biết kể. Asa quyết định viết thư trả lời.",
            "Asa nắn nót từng chữ, kể về khu vườn và những tách trà buổi sáng. Cuối thư Asa vẽ thêm một ngôi sao nhỏ.",
            "Asa không cần biết ai đã viết nữa. Có người nhớ tới mình, vậy là đủ ấm lòng rồi.",
        ),
        "lantern" to listOf(
            "Màu hồng đào làm Asa nhớ tới những đêm trung thu hồi bé. Asa trải giấy ra sàn, vuốt cho thật phẳng.",
            "Asa vót chậm rãi, que nào cong quá thì để riêng ra. Bé mèo nằm bên cạnh, mắt dõi theo từng mẩu tre.",
            "Có mảnh dán lệch, Asa gỡ ra dán lại thật khéo. Chiếc đèn dần tròn trịa, xinh xắn hẳn lên.",
            "Con thỏ hơi giống củ khoai, nhưng Asa vẫn thấy dễ thương. Chú chim thì Asa vẽ đang hót một bài.",
            "Bóng những con vật nhỏ in lên tường, như đang đi dạo quanh phòng. Asa ngồi ngắm mãi không chán.",
            "Ngọn lửa nhỏ lại cháy lên, chập chờn nhưng bền bỉ. Asa nghĩ, có những điều tốt đẹp cũng như vậy đó.",
            "Ánh đèn hồng hắt ra hiên, ấm như một lời chào. Asa ngồi bên cửa sổ, chờ nghe tiếng bước chân quen.",
        ),
        "scarf" to listOf(
            "Đôi kim bằng gỗ đã bóng lên vì tay bà cầm nhiều năm. Asa ngồi vào chiếc ghế quen, đặt cuộn len lên đùi.",
            "Lần thứ tư thì mũi đan đều đặn hơn một chút. Asa tự khen mình, rồi đan tiếp thật chậm.",
            "Cuối cùng cuộn len chui tọt xuống gầm ghế. Asa và bé mèo cùng nằm bò ra sàn, cười không dứt.",
            "Mỗi lần đếm xong mười hàng, Asa uống một ngụm trà. Chiếc khăn lớn lên cùng những buổi chiều yên ả.",
            "Chợ chiều đông vui, Asa ghé hàng len quen của bà. Cô bán hàng tặng thêm một chiếc cúc gỗ nhỏ.",
            "Asa đính chiếc cúc gỗ vào một đầu khăn cho vui. Đôi khi chỗ dở dang lại thành chỗ đẹp nhất.",
            "Khăn hơi dài một bên, mũi đan chỗ chặt chỗ lỏng. Nhưng mỗi mũi đều có một chút nhớ thương trong đó.",
        ),
        "cake" to listOf(
            "Asa nhớ bé thỏ thích nhất là cà rốt. Asa quyết định sẽ làm một chiếc bánh thật đặc biệt.",
            "Trang giấy lấm tấm vết bột và dầu ăn cũ. Bên lề bà ghi thêm: nhớ cười khi khuấy bột.",
            "Cô bán rau dúi thêm một củ cà rốt nhỏ xíu. Asa nói cảm ơn, rồi đi về hát nho nhỏ cả đường.",
            "Asa nhìn vào gương, cười phá lên như ông già Noel. Asa lau tóc qua loa rồi khuấy tiếp, nhẹ tay hơn.",
            "Mùi bánh thơm lan khắp phòng, bé mèo cũng chạy tới ngó. Asa dặn nó kiên nhẫn chút xíu nữa thôi.",
            "Asa rắc thêm chút đường bột như tuyết rơi. Chiếc bánh không hoàn hảo, nhưng nhìn là thấy vui.",
            "Bé thỏ ăn xong còn dụi đầu vào tay Asa cảm ơn. Bữa tiệc nhỏ xíu mà tiếng cười thì đầy cả nhà.",
        ),
        "stars" to listOf(
            "Phòng tối om, chỉ có ngọn nến lung linh trên bàn. Asa nghe rõ cả tiếng dế ngoài vườn.",
            "Asa trải chăn ra sàn gần cửa sổ, nằm ngửa nhìn lên. Trời đêm sâu và rộng hơn Asa tưởng.",
            "Asa cười, thôi không đếm nữa, chỉ ngắm thôi. Có những thứ đẹp vì mình không đếm hết được.",
            "Chòm mèo cuộn tròn ngay trên mái nhà hàng xóm. Asa nghĩ bé mèo mà thấy chắc sẽ tự hào lắm.",
            "Asa không nói điều ước ra đâu, sợ mất linh. Nhưng chắc bạn đoán được, điều ước có bạn trong đó.",
            "Có chòm ấm trà, chòm hộp nhạc, chòm khăn len. Mỗi chòm là một kỷ niệm nhỏ của hai đứa mình.",
            "Asa cuộn tấm bản đồ lại, buộc dây cẩn thận. Đêm nào mất điện, mình lại trải ra ngắm cùng nhau.",
        ),
    )

    fun chapterText(storyId: String, index: Int, base: String, choice: Int = -1): String {
        val more = CHAPTER_MORE[storyId]?.getOrNull(index).orEmpty()
        val echo = if (choice >= 0) CHOICES[storyId]?.echo?.get(index)?.getOrNull(choice).orEmpty() else ""
        return listOf(base, more, echo).filter { it.isNotEmpty() }.joinToString(" ")
    }

    // ---------------------------------------------------------------- stories: one remembered choice
    /** After chapter [at] (1-based) the player picks; later chapters (0-based keys) echo the pick. */
    data class StoryChoice(val at: Int, val ask: String, val options: List<String>, val echo: Map<Int, List<String>>)

    val CHOICES: Map<String, StoryChoice> = mapOf(
        "teapot" to StoryChoice(3, "Asa nên tìm ấm trà ở đâu trước?", listOf("Bên cửa sổ", "Trong bếp"),
            mapOf(3 to listOf("Bạn đoán đúng rồi, ô cửa sổ đúng là gợi ý của bà.", "Bếp không có, nhưng Asa tìm thấy hũ trà nhài của bà, rồi ra ngồi bên cửa sổ."),
                6 to listOf("Asa đặt ấm trà ngay bên cửa sổ, chỗ bạn đã đoán.", "Asa pha trà bằng hũ trà nhài tìm thấy trong bếp hôm trước."))),
        "musicbox" to StoryChoice(3, "Asa có nên đi theo tiếng nhạc giữa đêm không?", listOf("Đi cùng Asa", "Đợi sáng mai"),
            mapOf(3 to listOf("Có bạn đi cùng, Asa can đảm hẳn lên.", "Sáng ra, Asa vẫn nghe giai điệu ấy, nhỏ hơn mà rõ hơn."),
                6 to listOf("Asa nói nhờ bạn đi cùng đêm đó, nên giờ mới có bài hát này.", "Asa nói may mà đợi tới sáng, nghe nhạc lúc nắng lên đẹp ghê."))),
        "garden" to StoryChoice(3, "Mình đặt tên cho mầm cây nhé?", listOf("Bé Mầm", "Hạt Đậu"),
            mapOf(4 to listOf("Bé Mầm có thêm một chiếc lá nữa rồi.", "Hạt Đậu có thêm một chiếc lá nữa rồi."),
                6 to listOf("Túi hạt ghi chữ Bé Mầm, nét chữ tròn tròn của Asa.", "Túi hạt ghi chữ Hạt Đậu, nét chữ tròn tròn của Asa."))),
        "letters" to StoryChoice(3, "Asa có nên viết thư trả lời không?", listOf("Viết ngay", "Chờ thêm một lá"),
            mapOf(5 to listOf("Asa viết ngay như bạn bảo, tim đập thình thịch.", "Đợi thêm một lá thư nữa, Asa mới dám viết trả lời."),
                6 to listOf("Asa nói lá thư đầu tiên Asa viết là nhờ bạn khích lệ.", "Asa nói chờ đợi một chút cũng làm lá thư quý hơn."))),
        "lantern" to StoryChoice(3, "Đèn lồng nên vẽ thêm gì?", listOf("Một ngôi sao", "Một bông hoa"),
            mapOf(4 to listOf("Ngôi sao bạn chọn in bóng lên trần nhà.", "Bông hoa bạn chọn in bóng lên tường như đang nở."),
                6 to listOf("Ngôi sao trên đèn sáng nhất, Asa nói đó là ngôi sao của bạn.", "Bông hoa trên đèn hồng rực, Asa nói đó là hoa của bạn."))),
        "scarf" to StoryChoice(3, "Khăn nên có tua rua không?", listOf("Có tua rua", "Để trơn"),
            mapOf(5 to listOf("Asa tết thêm tua rua ở hai đầu, đung đưa vui mắt.", "Asa để hai đầu trơn, gọn gàng mà ấm."),
                6 to listOf("Tua rua lắc lư mỗi lần Asa xoay người.", "Chiếc khăn trơn gấp lại vuông vức, đúng ý bạn."))),
        "cake" to StoryChoice(3, "Bánh nên phủ kem hay rắc đường?", listOf("Phủ kem", "Rắc đường"),
            mapOf(5 to listOf("Asa phết một lớp kem trắng mỏng như mây.", "Asa rắc đường bột trắng tinh như tuyết."),
                6 to listOf("Bé thỏ dính kem trên mũi, ai cũng bật cười.", "Bé thỏ hắt xì vì đường bột, ai cũng bật cười."))),
        "stars" to StoryChoice(3, "Chòm sao tiếp theo nên hình gì?", listOf("Hình thỏ", "Hình ấm trà"),
            mapOf(4 to listOf("Ngay cạnh chòm mèo, Asa tìm ra một chòm hình thỏ.", "Ngay cạnh chòm mèo, Asa tìm ra một chòm hình ấm trà."),
                6 to listOf("Trên bản đồ có chòm thỏ bạn đặt.", "Trên bản đồ có chòm ấm trà bạn đặt."))),
    )

    // ---------------------------------------------------------------- stories: two in-room beats
    /** Scripted beats with existing poses: on reading [chapter] (1-based) Asa goes to [prop] and plays [pose]. */
    data class Beat(val chapter: Int, val prop: String, val pose: String)

    val BEATS: Map<String, List<Beat>> = mapOf(
        "teapot" to listOf(Beat(3, "bookshelf", "read"), Beat(5, "bed", "kneel")),
        "musicbox" to listOf(Beat(3, "bookshelf", "read"), Beat(6, "bed", "sit")),
        "garden" to listOf(Beat(2, "plant", "water"), Beat(5, "window", "idle")),
        "letters" to listOf(Beat(1, "door", "idle"), Beat(6, "table", "sit")),
        "lantern" to listOf(Beat(2, "table", "sit"), Beat(7, "window", "idle")),
        "scarf" to listOf(Beat(1, "sofa", "sit"), Beat(3, "rug", "kneel")),
        "cake" to listOf(Beat(2, "bookshelf", "read"), Beat(5, "kitchen", "cook")),
        "stars" to listOf(Beat(2, "window", "idle"), Beat(4, "bed", "sit")),
    )

    // ---------------------------------------------------------------- guests: least recently seen draw
    /** Seeded draw weighted toward the guest seen longest ago (never seen = 30 days). */
    fun lruOrder(kinds: List<String>, last: Map<String, String>, today: LocalDate, seed: Int): List<String> {
        val rng = kotlin.random.Random(seed)
        val left = kinds.distinct().toMutableList()
        val out = mutableListOf<String>()
        while (left.isNotEmpty()) {
            val w = left.map { k ->
                val d = last[k]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                val days = d?.let { (today.toEpochDays() - it.toEpochDays()).toInt().coerceIn(0, 30) } ?: 30
                1 + days
            }
            var r = rng.nextInt(w.sum())
            var i = 0
            while (r >= w[i]) { r -= w[i]; i++ }
            out += left.removeAt(i)
        }
        return out
    }

    // ---------------------------------------------------------------- guests: tastes that change
    data class GuestTaste(val kind: String, val id: String, val text: String, val prefixes: List<String>, val met: String)

    val TASTES: List<GuestTaste> = listOf(
        GuestTaste("cat", "cat_rug", "Dạo này bé mèo mê nằm trên thảm", listOf("rug_"), "Bé mèo nằm ngay trên tấm thảm, đúng chỗ nó mê dạo này."),
        GuestTaste("cat", "cat_sun", "Dạo này bé mèo thích chỗ có nắng bên cửa sổ", listOf("window_"), "Nắng bên cửa sổ ấm ghê, bé mèo thích lắm đó."),
        GuestTaste("cat", "cat_box", "Dạo này bé mèo thích chui vào thùng", listOf("box_", "basket_"), "Có chiếc thùng nhỏ, bé mèo chui vào liền."),
        GuestTaste("rabbit", "rabbit_plant", "Dạo này bé thỏ thích gặm lá cây", listOf("plant_"), "Bé thỏ đang ngó mấy chậu cây kìa, đúng thứ nó thích."),
        GuestTaste("rabbit", "rabbit_rug", "Dạo này bé thỏ thích nằm thảm mềm", listOf("rug_"), "Bé thỏ nằm dài trên thảm, sướng ghê."),
        GuestTaste("rabbit", "rabbit_light", "Dạo này bé thỏ thích chỗ sáng đèn", listOf("lamp_", "light_"), "Đèn sáng ấm áp, bé thỏ ngồi yên không muốn về."),
        GuestTaste("bird", "bird_plant", "Dạo này bạn chim thích hót gần cây xanh", listOf("plant_"), "Bạn chim hót bên chậu cây, nghe vui tai ghê."),
        GuestTaste("bird", "bird_window", "Dạo này bạn chim thích đậu bậu cửa sổ", listOf("window_"), "Bạn chim đậu ngay bậu cửa sổ, đúng chỗ quen."),
        GuestTaste("puppy", "puppy_bench", "Dạo này cún con thích nằm cạnh băng ghế", listOf("bench_"), "Cún con nằm cạnh băng ghế, đuôi vẫy liên tục."),
        GuestTaste("puppy", "puppy_rug", "Dạo này cún con thích lăn trên thảm", listOf("rug_"), "Cún con lăn tròn trên thảm, vui ghê."),
        GuestTaste("hamster", "hamster_books", "Dạo này bé hamster thích trốn sau chồng sách", listOf("books_"), "Bé hamster trốn sau chồng sách, chỉ ló cái mũi."),
        GuestTaste("squirrel", "squirrel_plant", "Dạo này bé sóc thích núp sau chậu cây", listOf("plant_"), "Bé sóc núp sau chậu cây, chỉ ló cái đuôi xù."),
        GuestTaste("squirrel", "squirrel_window", "Dạo này bé sóc thích ngồi bậu cửa sổ", listOf("window_"), "Bé sóc ngồi bậu cửa sổ gặm hạt dẻ, ngoan ghê."),
        GuestTaste("hamster", "hamster_shelf", "Dạo này bé hamster thích leo kệ sách", listOf("bookshelf_"), "Bé hamster leo lên kệ sách, nhanh thoăn thoắt."),
    )

    /** This week's taste for [kind] (changes every ISO week, seeded per kind). */
    fun tasteFor(kind: String, week: String): GuestTaste? {
        val opts = TASTES.filter { it.kind == kind }
        if (opts.isEmpty()) return null
        val n = week.substringAfter("-W").toIntOrNull() ?: 0
        return opts[(n + kind.length).mod(opts.size)]
    }

    fun tasteMet(t: GuestTaste, placed: List<String>): Boolean = placed.any { id -> t.prefixes.any { id.startsWith(it) } }

    // ---------------------------------------------------------------- seasonal events (t286u)
    data class SeasonEvent(
        val id: String, val name: String, val nameEn: String, val decor: String,
        val lines: List<String>, val linesEn: List<String>,
        val keepsake: AsaHomeLifeContent.Keepsake, val wish: AsaHomeLifeExtras.Wish,
    )

    /** Tết (lunar new year) dates; the event runs from 10 days before to 6 days after. */
    val TET_DATES = listOf("2026-02-17", "2027-02-06", "2028-01-26", "2029-02-13", "2030-02-03", "2031-01-23")

    /** The window table: event id -> list of (from, to) ISO dates, or MM-dd yearly windows. */
    val WINDOWS: Map<String, List<Pair<String, String>>> = mapOf(
        "tet" to TET_DATES.map { d -> LocalDate.parse(d).let { it.minus(DatePeriod(days = 10)).toString() to it.plus(DatePeriod(days = 6)).toString() } },
        "rain" to listOf("06-01" to "09-30"),
        "xmas" to listOf("12-15" to "12-31"),
    )

    val EVENTS = listOf(
        SeasonEvent(
            "tet", "Tết đến rồi", "Lunar New Year", "tet",
            listOf(
                "Tết đến rồi! Asa treo đèn lồng đỏ khắp nhà nè.",
                "Asa chúc bạn năm mới bình an, ăn ngon ngủ kỹ.",
                "Nhà mình có cành đào nhỏ, nở mấy bông hồng xinh lắm.",
                "Asa gói bánh chưng mini, hơi méo nhưng thơm lắm.",
                "Lì xì cho bạn một nụ cười to nhất của Asa nè.",
                "Ngày Tết chỉ cần ở bên người thương là đủ vui.",
                "Asa dọn nhà sạch bong để đón năm mới cùng bạn.",
                "Năm nay mình cùng nhau làm thật nhiều điều nhỏ xinh nha.",
            ),
            listOf("Happy Lunar New Year! Asa hung red lanterns everywhere.", "Wishing you a peaceful new year.", "We have a little peach blossom branch.", "Asa wrapped a tiny banh chung.", "A lucky smile from Asa for you.", "Being together is enough at Tết.", "Asa cleaned the house for the new year.", "Let's do lots of small lovely things this year."),
            AsaHomeLifeContent.Keepsake("ev_tet_lantern", "Đèn lồng đỏ ngày Tết", "Red Tết lantern", "Ghé nhà Asa dịp Tết", "Visit Asa at Tết"),
            AsaHomeLifeExtras.Wish("w_ev_tet", "chụp một tấm ảnh Tết cùng bạn", "a Tết photo together", "photo", "photo", reward = AsaHomeLifeRoundE.WISH_ROOM_REWARD),
        ),
        SeasonEvent(
            "rain", "Mùa mưa", "Rainy season", "rain",
            listOf(
                "Mùa mưa về rồi, Asa treo chiếc ô nhỏ bên cửa.",
                "Nghe tiếng mưa rơi trên mái, phòng mình ấm hẳn lên.",
                "Asa pha trà gừng cho ngày mưa nè, uống cho ấm bụng.",
                "Bạn nhớ mang ô khi ra ngoài nha, Asa dặn đó.",
                "Mưa xong cây ngoài vườn xanh mướt luôn.",
                "Asa thích ngồi đọc sách lúc trời mưa nhất.",
                "Có cầu vồng không ta? Asa ra cửa sổ ngó thử.",
                "Ngày mưa thì mình chậm lại một chút, không sao đâu.",
            ),
            listOf("Rainy season is here, Asa hung a little umbrella by the door.", "The rain on the roof makes the room cosy.", "Ginger tea for a rainy day.", "Remember your umbrella.", "The garden is so green after the rain.", "Asa loves reading when it rains.", "A rainbow maybe? Asa checks the window.", "On rainy days we can slow down, it's okay."),
            AsaHomeLifeContent.Keepsake("ev_rain_umbrella", "Chiếc ô mùa mưa", "Rainy season umbrella", "Ghé nhà Asa mùa mưa", "Visit Asa in the rainy season"),
            AsaHomeLifeExtras.Wish("w_ev_rain", "đọc sách cùng bạn ngày mưa", "reading together on a rainy day", "care_read", "care_read", reward = AsaHomeLifeRoundE.WISH_ROOM_REWARD),
        ),
        SeasonEvent(
            "xmas", "Giáng sinh", "Christmas", "xmas",
            listOf(
                "Giáng sinh tới rồi! Asa dựng một cây thông nhỏ xíu nè.",
                "Asa treo dây đèn lấp lánh, bạn thấy đẹp không?",
                "Asa nướng bánh quy gừng, thơm cả phòng luôn.",
                "Ông già Noel chắc sẽ ghé nhà mình đó.",
                "Asa gói một món quà nhỏ cho bạn, chưa mở được đâu nha.",
                "Trời se lạnh, mình uống cacao nóng nha.",
                "Giáng sinh này có bạn ở đây, Asa vui lắm.",
                "Chúc bạn một mùa Giáng sinh ấm áp và an lành.",
            ),
            listOf("Christmas is here! Asa set up a tiny tree.", "Twinkly lights, do you like them?", "Asa baked gingerbread cookies.", "Santa might visit us.", "Asa wrapped a little gift for you, not yet!", "It's chilly, let's have hot cocoa.", "Having you here this Christmas makes Asa happy.", "Wishing you a warm and peaceful Christmas."),
            AsaHomeLifeContent.Keepsake("ev_xmas_star", "Ngôi sao cây thông", "Tree-top star", "Ghé nhà Asa dịp Giáng sinh", "Visit Asa at Christmas"),
            AsaHomeLifeExtras.Wish("w_ev_xmas", "uống cacao nóng bên cây thông", "hot cocoa by the tree", "care_tea", "care_tea", reward = AsaHomeLifeRoundE.WISH_ROOM_REWARD),
        ),
    )

    val EVENT_KEEPSAKES: List<AsaHomeLifeContent.Keepsake> get() = EVENTS.map { it.keepsake }

    fun inWindow(id: String, date: LocalDate): Boolean {
        val d = date.toString()
        val md = d.substring(5)
        return WINDOWS[id].orEmpty().any { (a, b) -> if (a.length == 5) md in a..b else d in a..b }
    }

    /** The seasonal event running on [date] (Tết first, then Christmas, then rainy season), or null. */
    fun eventOn(date: LocalDate): SeasonEvent? =
        listOf("tet", "xmas", "rain").firstOrNull { inWindow(it, date) }?.let { id -> EVENTS.first { it.id == id } }

    // ---------------------------------------------------------------- guests: new keepsakes (puppy, hamster)
    val GUEST_KEEPSAKES = listOf(
        AsaHomeLifeContent.Keepsake("puppy_ball", "Quả bóng của cún con", "Puppy's ball", "Cún con ghé chơi lần đầu", "The puppy's first visit"),
        AsaHomeLifeContent.Keepsake("squirrel_acorn", "Hạt dẻ của bé sóc", "Squirrel's acorn", "Bé sóc ghé chơi lần đầu", "The squirrel's first visit"),
        AsaHomeLifeContent.Keepsake("hamster_seed", "Hạt hướng dương của bé hamster", "Hamster's sunflower seed", "Bé hamster ghé chơi lần đầu", "The hamster's first visit"),
    )
}
