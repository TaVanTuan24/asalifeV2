package io.github.tavantuan24.asalife.asahome.life

/**
 * Wave 2 (home review t282) content: care actions, the rotating daily task pool, the weekly story,
 * keepsakes and the extra bond goals. Vietnamese copy, no dashes. Rewards stay small: only the
 * rotating tasks and the weekly story pay coins (through the existing wallet ledger); care,
 * keepsakes and the extra achievements are collectibles and bond points only. The mood check-in
 * stays score-free: it is stored (on this device) but never pays, counts or unlocks anything.
 */
object AsaHomeLifeContent {
    data class Care(val id: String, val name: String, val nameEn: String, val cooldownMin: Int, val pose: String)

    /** Care menu (tap Asa). Reuses approved poses only: tea sip, cook, teddy hug, read, sit. */
    val CARE = listOf(
        Care("tea", "Pha trà", "Make tea", 120, "tea"),
        Care("cook", "Nấu ăn", "Cook", 240, "cook"),
        Care("teddy", "Ôm gấu", "Teddy hug", 60, "teddy"),
        Care("read", "Đọc sách", "Read", 120, "read"),
        Care("sit", "Ngồi cùng", "Sit together", 45, "sit"),
    )
    const val CARE_BOND_PER_DAY = 5

    data class Task(val id: String, val name: String, val nameEn: String, val reward: Long, val event: String)

    const val TASK_VISIT = "visit"

    /** 12 light tasks; every day shows "visit" + 2 more picked per user+date (stable for the day). */
    val TASKS = listOf(
        Task(TASK_VISIT, "Ghé nhà", "Visit home", 10, "visit"),
        Task("talk", "Trò chuyện với Asa", "Talk to Asa", 10, "talk"),
        Task("place", "Đặt một món đồ", "Place a furniture item", 15, "place"),
        Task("tea", "Pha trà cùng Asa", "Make tea with Asa", 10, "care_tea"),
        Task("cook", "Nấu một bữa cùng Asa", "Cook with Asa", 15, "care_cook"),
        Task("teddy", "Ôm gấu bông với Asa", "Teddy hug with Asa", 10, "care_teddy"),
        Task("read", "Đọc sách cùng Asa", "Read with Asa", 10, "care_read"),
        Task("sit", "Ngồi cạnh Asa một lúc", "Sit with Asa a while", 10, "care_sit"),
        Task("photo", "Chụp một tấm ảnh", "Take a photo", 15, "photo"),
        Task("water", "Tưới cây cùng Asa", "Water a plant with Asa", 10, "water"),
        Task("guest", "Chào một vị khách nhỏ", "Greet a little guest", 15, "guest"),
        Task("story", "Đọc một chương truyện tuần", "Read a chapter of the weekly story", 10, "story"),
    )

    data class Chapter(val title: String, val titleEn: String, val text: String, val textEn: String)
    data class Story(val id: String, val name: String, val nameEn: String, val keepsake: String, val chapters: List<Chapter>)

    const val QUEST_REWARD = 60L
    const val QUEST_CHAPTERS = 7
    const val QUEST_PER_DAY = 2

    /** Two stories alternate by ISO week; 7 short chapters each, the last one gives the display item. */
    val STORIES = listOf(
        Story(
            "teapot", "Chiếc ấm trà của bà", "Grandma's teapot", "quest_teapot",
            listOf(
                Chapter("Lá thư cũ", "An old letter", "Asa tìm thấy một lá thư của bà trong ngăn kéo. Bà kể về một chiếc ấm trà màu bạc hà.", "Asa finds a letter from her grandma. It talks about a mint green teapot."),
                Chapter("Hương trà", "The smell of tea", "Mỗi lần pha trà, Asa lại nhớ mùi trà nhài trong bếp nhà bà.", "Every time she makes tea, Asa remembers jasmine tea in grandma's kitchen."),
                Chapter("Mảnh giấy nhỏ", "A small note", "Trong cuốn sách cũ có một mảnh giấy: \"Ấm trà ở nơi có nắng sớm\".", "A note in an old book says: \"The teapot is where the morning sun is\"."),
                Chapter("Ô cửa sổ", "The window", "Asa ngồi bên cửa sổ đón nắng sớm và nghĩ về những buổi sáng ở nhà bà.", "Asa sits by the window in the morning sun, thinking of mornings at grandma's."),
                Chapter("Bé mèo dẫn đường", "The kitty shows the way", "Bé mèo cứ cào cào vào chiếc hộp gỗ dưới gầm giường.", "The kitty keeps pawing at a wooden box under the bed."),
                Chapter("Chiếc hộp gỗ", "The wooden box", "Trong hộp là giấy gói hoa và một chiếc nắp ấm nhỏ xíu.", "Inside the box: flower wrapping paper and a tiny teapot lid."),
                Chapter("Ấm trà về nhà", "The teapot comes home", "Asa ghép lại chiếc ấm, pha một ấm trà và mời bạn cùng uống. Chiếc ấm giờ ở trên kệ kỷ niệm.", "Asa puts the teapot together, makes tea and shares it with you. It now sits on the keepsake shelf."),
            ),
        ),
        Story(
            "musicbox", "Hộp nhạc mùa mưa", "The rainy season music box", "quest_musicbox",
            listOf(
                Chapter("Tiếng nhạc lạ", "A strange tune", "Đêm mưa, Asa nghe một giai điệu rất khẽ từ đâu đó trong phòng.", "On a rainy night Asa hears a very soft tune somewhere in the room."),
                Chapter("Không phải sấm", "Not thunder", "Asa hơi sợ, nhưng giai điệu dịu dàng lắm, không giống tiếng sấm chút nào.", "Asa is a bit scared, but the tune is gentle, nothing like thunder."),
                Chapter("Theo dấu giai điệu", "Following the tune", "Giai điệu rõ hơn khi Asa đứng gần kệ sách.", "The tune gets clearer near the bookshelf."),
                Chapter("Cuốn sách rỗng", "The hollow book", "Một cuốn sách có gáy rất nhẹ. Bên trong rỗng ruột.", "One book feels very light. It is hollow inside."),
                Chapter("Chiếc chìa khóa", "The little key", "Trong cuốn sách là một chiếc chìa khóa nhỏ buộc nơ hồng.", "Inside the book is a little key with a pink ribbon."),
                Chapter("Lên dây cót", "Winding it up", "Asa tìm ra chiếc hộp nhạc gỗ và lên dây cót thật khẽ.", "Asa finds the wooden music box and winds it gently."),
                Chapter("Bài hát của hai đứa", "Our song", "Hộp nhạc chơi một bài hát êm. Asa nói từ giờ đây là bài hát của hai đứa mình.", "The music box plays a soft song. Asa says it is our song now."),
            ),
        ),
    )

    data class Keepsake(val id: String, val name: String, val nameEn: String, val hint: String, val hintEn: String)

    /** Collectibles (not coins). Placeholder icons until Asa Asset art is approved. */
    val KEEPSAKES = listOf(
        Keepsake("cat_bell", "Chuông nhỏ của bé mèo", "Kitty's little bell", "Bé mèo ghé chơi lần đầu", "The kitty's first visit"),
        Keepsake("rabbit_clover", "Cỏ ba lá của bé thỏ", "Bunny's clover", "Bé thỏ ghé chơi lần đầu", "The bunny's first visit"),
        Keepsake("bird_feather", "Lông chim xanh", "Blue feather", "Bạn chim ghé vườn lần đầu", "The bird's first visit"),
        Keepsake("tea_tin", "Hộp trà nhài", "Jasmine tea tin", "Pha trà cùng Asa 10 lần", "Make tea 10 times"),
        Keepsake("wood_spoon", "Muỗng gỗ", "Wooden spoon", "Nấu ăn cùng Asa 5 lần", "Cook 5 times"),
        Keepsake("teddy_ribbon", "Nơ của gấu bông", "Teddy's ribbon", "Ôm gấu cùng Asa 10 lần", "10 teddy hugs"),
        Keepsake("bookmark", "Thẻ đánh dấu sách", "Bookmark", "Đọc sách cùng Asa 10 lần", "Read 10 times"),
        Keepsake("cushion", "Gối tựa nhỏ", "Little cushion", "Ngồi cùng Asa 10 lần", "Sit together 10 times"),
        Keepsake("photo_frame", "Khung ảnh gỗ", "Wooden photo frame", "Chụp 10 tấm ảnh", "Take 10 photos"),
        Keepsake("sprout", "Mầm cây nhỏ", "Little sprout", "Tưới cây cùng Asa 7 ngày", "Water plants with Asa on 7 days"),
        Keepsake("rain_drop", "Giọt mưa thủy tinh", "Glass raindrop", "Ở bên Asa một ngày mưa", "Spend a rainy day with Asa"),
        Keepsake("night_star", "Ngôi sao đêm", "Night star", "Ngồi cùng Asa buổi tối", "Sit with Asa at night"),
        Keepsake("quest_teapot", "Ấm trà bạc hà", "Mint teapot", "Đọc hết truyện \"Chiếc ấm trà của bà\"", "Finish \"Grandma's teapot\""),
        Keepsake("quest_musicbox", "Hộp nhạc gỗ", "Wooden music box", "Đọc hết truyện \"Hộp nhạc mùa mưa\"", "Finish \"The rainy season music box\""),
        Keepsake("star_jar", "Hũ sao giấy", "Paper star jar", "Đạt cấp thân thiết 7", "Reach friendship level 7"),
        Keepsake("memory_book", "Sổ kỷ niệm", "Memory book", "Mở sổ kỷ niệm tháng đầu tiên", "Open your first monthly memory book"),
    )
    const val SHELF_SLOTS = 6

    data class Goal(val id: String, val name: String, val nameEn: String)

    /** About 15 extra achievements, collectibles only (no coins), meant as goals after level 7. */
    val GOALS = listOf(
        Goal("care_10", "10 lần chăm sóc", "10 care moments"),
        Goal("care_50", "50 lần chăm sóc", "50 care moments"),
        Goal("care_100", "100 lần chăm sóc", "100 care moments"),
        Goal("tea_25", "25 ấm trà", "25 pots of tea"),
        Goal("cook_15", "15 bữa ăn", "15 meals"),
        Goal("read_25", "25 lần đọc sách", "25 reading times"),
        Goal("sit_25", "25 lần ngồi cùng", "25 sits together"),
        Goal("photo_25", "25 tấm ảnh", "25 photos"),
        Goal("guests_all", "Gặp đủ 3 vị khách", "Meet all 3 guests"),
        Goal("keepsake_8", "8 món kỷ niệm", "8 keepsakes"),
        Goal("keepsake_all", "Đủ bộ kỷ niệm", "Every keepsake"),
        Goal("story_1", "Đọc hết một truyện tuần", "Finish a weekly story"),
        Goal("story_4", "Đọc hết 4 truyện tuần", "Finish 4 weekly stories"),
        Goal("visit_30", "Ghé nhà 30 ngày", "Visit home on 30 days"),
        Goal("memory_3", "3 tháng kỷ niệm", "3 months of memories"),
    )
}
