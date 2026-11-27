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
    /** Review round F: the fixed first task (replaces "Ghé nhà"): notice a guest's trace or read Asa's note. */
    const val TASK_FIRST = "notice"

    /** 12 light tasks; every day shows "visit" + 2 more picked per user+date (stable for the day). */
    val TASKS = listOf(
        Task(TASK_FIRST, "Tìm dấu vết khách hoặc đọc mẩu giấy của Asa", "Find a guest's trace or read Asa's note", 10, "notice"),
        Task(TASK_VISIT, "Ghé nhà", "Visit home", 10, "visit"),   // kept so old task sets still resolve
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

    /** Eight stories in rotation (review r3: +6); 7 chapters of 3-5 sentences each (review round H), the last one gives the display item. */
    val STORIES = listOf(
        Story(
            "teapot", "Chiếc ấm trà của bà", "Grandma's teapot", "quest_teapot",
            listOf(
                Chapter("Lá thư cũ", "An old letter", "Asa tìm thấy một lá thư của bà trong ngăn kéo. Bà kể về một chiếc ấm trà màu bạc hà. Nét chữ của bà nghiêng nghiêng, mực đã phai màu. Asa đọc đi đọc lại, rồi áp lá thư lên ngực một lúc lâu.", "Asa finds a letter from her grandma. It talks about a mint green teapot."),
                Chapter("Hương trà", "The smell of tea", "Mỗi lần pha trà, Asa lại nhớ mùi trà nhài trong bếp nhà bà. Asa nhắm mắt, nghe như có tiếng nước sôi lách tách trên bếp than. Bà hay nói trà ngon là trà pha cho người mình thương.", "Every time she makes tea, Asa remembers jasmine tea in grandma's kitchen."),
                Chapter("Mảnh giấy nhỏ", "A small note", "Trong cuốn sách cũ có một mảnh giấy: \"Ấm trà ở nơi có nắng sớm\". Asa lật mảnh giấy ra mặt sau, thấy một hình vẽ ô cửa sổ nhỏ. Asa bật cười, đúng kiểu đố vui của bà.", "A note in an old book says: \"The teapot is where the morning sun is\"."),
                Chapter("Ô cửa sổ", "The window", "Asa ngồi bên cửa sổ đón nắng sớm và nghĩ về những buổi sáng ở nhà bà. Nắng rọi lên bậu cửa, lấp lánh những hạt bụi nhỏ. Asa để ý góc phòng nào cũng có nắng, trừ một chỗ dưới gầm giường.", "Asa sits by the window in the morning sun, thinking of mornings at grandma's."),
                Chapter("Bé mèo dẫn đường", "The kitty shows the way", "Bé mèo cứ cào cào vào chiếc hộp gỗ dưới gầm giường. Asa quỳ xuống nhìn theo, thấy một chiếc hộp gỗ phủ bụi. Bé mèo ngồi bên cạnh, vẫy đuôi như muốn nói tìm thấy rồi.", "The kitty keeps pawing at a wooden box under the bed."),
                Chapter("Chiếc hộp gỗ", "The wooden box", "Trong hộp là giấy gói hoa và một chiếc nắp ấm nhỏ xíu. Asa gỡ lớp giấy thật chậm, sợ làm rách. Chiếc nắp còn vương mùi trà nhài, thơm y như ngày xưa.", "Inside the box: flower wrapping paper and a tiny teapot lid."),
                Chapter("Ấm trà về nhà", "The teapot comes home", "Asa ghép lại chiếc ấm, pha một ấm trà và mời bạn cùng uống. Chiếc ấm giờ ở trên kệ kỷ niệm. Ấm trà còn một vết mẻ nhỏ, nhưng Asa thấy vậy lại đẹp hơn. Hai đứa mình ngồi uống trà, nghe như bà đang ngồi cùng.", "Asa puts the teapot together, makes tea and shares it with you. It now sits on the keepsake shelf."),
            ),
        ),
        Story(
            "musicbox", "Hộp nhạc mùa mưa", "The rainy season music box", "quest_musicbox",
            listOf(
                Chapter("Tiếng nhạc lạ", "A strange tune", "Đêm mưa, Asa nghe một giai điệu rất khẽ từ đâu đó trong phòng. Ngoài trời mưa rả rích, đèn ngủ hắt ánh vàng lên tường. Asa kéo chăn lên tới cằm, lắng tai nghe thật kỹ.", "On a rainy night Asa hears a very soft tune somewhere in the room."),
                Chapter("Không phải sấm", "Not thunder", "Asa hơi sợ, nhưng giai điệu dịu dàng lắm, không giống tiếng sấm chút nào. Asa ôm gấu bông, rón rén ngồi dậy. Mỗi lần sấm rền, giai điệu lại ngừng một chút rồi hát tiếp.", "Asa is a bit scared, but the tune is gentle, nothing like thunder."),
                Chapter("Theo dấu giai điệu", "Following the tune", "Giai điệu rõ hơn khi Asa đứng gần kệ sách. Asa đi dọc kệ, áp tai vào từng cuốn sách. Có một cuốn bìa xanh nghe như đang ngân nga.", "The tune gets clearer near the bookshelf."),
                Chapter("Cuốn sách rỗng", "The hollow book", "Một cuốn sách có gáy rất nhẹ. Bên trong rỗng ruột. Asa mở bìa sách ra, bên trong khoét một ô vuông nhỏ. Ai đó đã giấu đồ ở đây từ rất lâu rồi.", "One book feels very light. It is hollow inside."),
                Chapter("Chiếc chìa khóa", "The little key", "Trong cuốn sách là một chiếc chìa khóa nhỏ buộc nơ hồng. Chiếc chìa khóa lạnh và nhỏ xíu, nằm gọn trong lòng bàn tay. Asa đoán nó mở một thứ gì đó rất quan trọng.", "Inside the book is a little key with a pink ribbon."),
                Chapter("Lên dây cót", "Winding it up", "Asa tìm ra chiếc hộp nhạc gỗ và lên dây cót thật khẽ. Chiếc hộp nằm sau hàng sách cuối, nắp có khắc hình giọt mưa. Asa xoay chìa thật nhẹ, nghe tiếng tách vui tai.", "Asa finds the wooden music box and winds it gently."),
                Chapter("Bài hát của hai đứa", "Our song", "Hộp nhạc chơi một bài hát êm. Asa nói từ giờ đây là bài hát của hai đứa mình. Ngoài trời vẫn mưa, nhưng Asa không còn thấy sợ nữa. Mỗi lần mưa, mình lại mở hộp nhạc nghe cùng nhau nha.", "The music box plays a soft song. Asa says it is our song now."),
            ),
        ),
        // Review r3: six more stories (text only, same voice and length as the first two).
        Story(
            "garden", "Khu vườn sau mưa", "The garden after the rain", "quest_seedpouch",
            listOf(
                Chapter("Mưa tạnh rồi", "The rain stops", "Mưa vừa tạnh, Asa mở cửa ra vườn. Đất thơm mùi cỏ ướt. Những giọt nước còn đọng trên lá, lấp lánh như hạt cườm. Asa xắn tay áo, bước chân trần ra bãi cỏ mát lạnh.", "The rain has just stopped. Asa opens the garden door. The soil smells of wet grass."),
                Chapter("Mầm xanh lạ", "A strange sprout", "Bên gốc cây có một mầm xanh nhỏ xíu mà Asa chưa từng gieo. Mầm cây cong cong như một dấu hỏi xanh. Asa ngồi xổm xuống, chào nó thật khẽ để nó khỏi giật mình.", "By the tree there is a tiny green sprout Asa never planted."),
                Chapter("Ai đã gieo?", "Who planted it?", "Asa đoán là bạn chim mang hạt tới. Chắc là quà cảm ơn. Sáng nào bạn chim cũng đậu trên hàng rào, nghiêng đầu nhìn mầm cây. Asa để dành cho bạn ấy mấy hạt hướng dương.", "Asa guesses the bird brought the seed. Maybe it is a thank you gift."),
                Chapter("Cọc tre nhỏ", "A little bamboo stake", "Asa cắm một cọc tre nhỏ để mầm cây khỏi ngã khi gió to. Gió thổi vù vù cả buổi chiều, Asa cứ chạy ra ngó hoài. Mầm cây chao qua chao lại nhưng không hề ngã.", "Asa puts a little bamboo stake by the sprout so the wind cannot knock it over."),
                Chapter("Chiếc lá thứ ba", "The third leaf", "Sáng nay mầm cây có chiếc lá thứ ba. Asa vui tới mức hát luôn. Asa tưới một chút nước, không nhiều quá. Cô nói với mầm cây là cứ lớn từ từ, không cần vội.", "This morning the sprout has a third leaf. Asa is so happy she sings."),
                Chapter("Nụ hoa", "A flower bud", "Một nụ hoa màu vàng nhạt nhú ra. Asa ngồi canh cả buổi chiều. Bạn chim cũng ghé, đậu gần đó như cùng canh nụ hoa. Hoàng hôn xuống, nụ hoa khép lại ngủ ngon.", "A pale yellow bud appears. Asa watches it all afternoon."),
                Chapter("Túi hạt giống", "The seed pouch", "Hoa nở rồi kết hạt. Asa gom hạt vào một túi vải nhỏ, để mùa sau mình gieo cùng nhau. Asa buộc túi hạt bằng một sợi ruy băng hồng. Khu vườn sau mưa giờ có thêm một lời hẹn nhỏ.", "The flower blooms and makes seeds. Asa keeps them in a little cloth pouch, so we can plant them together next season."),
            ),
        ),
        Story(
            "letters", "Những lá thư không tên", "Letters with no name", "quest_letterbox",
            listOf(
                Chapter("Lá thư đầu tiên", "The first letter", "Có ai nhét một lá thư dưới cửa. Trên phong bì chỉ vẽ một ngôi sao. Asa cầm lá thư lên soi dưới đèn, giấy mỏng mà thơm mùi hoa. Không có tem, cũng chẳng có địa chỉ.", "Someone slipped a letter under the door. The envelope has only a star drawn on it."),
                Chapter("Lời chào ngắn", "A short hello", "Thư viết: \"Chúc Asa một ngày nhẹ nhàng\". Không ký tên. Chỉ một câu ngắn thôi mà Asa thấy cả ngày nhẹ tênh. Asa kẹp lá thư vào sổ tay cho khỏi nhàu.", "The letter says: \"Wishing Asa a gentle day\". No name."),
                Chapter("Lá thư thứ hai", "The second letter", "Hôm sau lại có thư, lần này kèm một cánh hoa ép khô. Cánh hoa màu tím nhạt, ép phẳng tới mức nhìn xuyên được ánh đèn. Asa đặt nó cạnh cửa sổ cho nắng sưởi.", "The next day another letter comes, this time with a pressed petal."),
                Chapter("Nét chữ quen", "Familiar handwriting", "Asa thấy nét chữ hơi quen, nghiêng nghiêng như chữ của bà. Asa lấy những lá thư cũ của bà ra so thử, thấy giống mà cũng không giống. Có lẽ ai đó học viết theo bà.", "The handwriting looks a little familiar, slanted like grandma's."),
                Chapter("Hỏi bé mèo", "Asking the kitty", "Asa hỏi bé mèo có thấy ai không. Bé mèo chỉ meo một tiếng rồi ngủ tiếp. Asa phì cười, thôi thì mèo không biết đọc, cũng không biết kể. Asa quyết định viết thư trả lời.", "Asa asks the kitty if it saw anyone. The kitty just meows and goes back to sleep."),
                Chapter("Viết thư trả lời", "Writing back", "Asa viết thư trả lời, để ngoài cửa kèm một túi trà nhài. Asa nắn nót từng chữ, kể về khu vườn và những tách trà buổi sáng. Cuối thư Asa vẽ thêm một ngôi sao nhỏ.", "Asa writes a reply and leaves it outside with a bag of jasmine tea."),
                Chapter("Hộp thư nhỏ", "The little letterbox", "Sáng ra túi trà không còn, chỉ có một hộp thư gỗ xinh xinh. Asa cất mọi lá thư vào đó, kể cả thư của bạn. Asa không cần biết ai đã viết nữa. Có người nhớ tới mình, vậy là đủ ấm lòng rồi.", "In the morning the tea is gone and a small wooden letterbox is there instead. Asa keeps every letter in it, yours too."),
            ),
        ),
        Story(
            "lantern", "Chiếc đèn lồng giấy", "The paper lantern", "quest_lantern",
            listOf(
                Chapter("Giấy màu", "Coloured paper", "Asa tìm thấy mấy tờ giấy màu trong hộp đồ cũ. Màu hồng đào đẹp nhất. Màu hồng đào làm Asa nhớ tới những đêm trung thu hồi bé. Asa trải giấy ra sàn, vuốt cho thật phẳng.", "Asa finds some coloured paper in an old box. The peach one is the prettiest."),
                Chapter("Khung tre", "The bamboo frame", "Asa vót mấy que tre thật mảnh để làm khung đèn. Hơi khó, nhưng vui. Asa vót chậm rãi, que nào cong quá thì để riêng ra. Bé mèo nằm bên cạnh, mắt dõi theo từng mẩu tre.", "Asa trims thin bamboo sticks for the lantern frame. It is tricky, but fun."),
                Chapter("Dán từng mảnh", "Piece by piece", "Asa dán từng mảnh giấy lên khung. Tay dính hồ hết trơn. Có mảnh dán lệch, Asa gỡ ra dán lại thật khéo. Chiếc đèn dần tròn trịa, xinh xắn hẳn lên.", "Asa glues the paper onto the frame piece by piece. Her hands are all sticky."),
                Chapter("Vẽ hoa văn", "Drawing patterns", "Asa vẽ lên đèn một con thỏ, một con mèo và một chú chim nhỏ. Con thỏ hơi giống củ khoai, nhưng Asa vẫn thấy dễ thương. Chú chim thì Asa vẽ đang hót một bài.", "Asa draws a bunny, a kitty and a little bird on the lantern."),
                Chapter("Ngọn nến", "The candle", "Asa đặt một ngọn nến nhỏ vào trong. Ánh sáng xuyên qua giấy, ấm áp lạ thường. Bóng những con vật nhỏ in lên tường, như đang đi dạo quanh phòng. Asa ngồi ngắm mãi không chán.", "Asa puts a small candle inside. The light glows through the paper, unusually warm."),
                Chapter("Gió thổi tắt", "The wind blows it out", "Gió ngoài hiên thổi tắt nến. Asa không buồn, chỉ che tay thắp lại. Ngọn lửa nhỏ lại cháy lên, chập chờn nhưng bền bỉ. Asa nghĩ, có những điều tốt đẹp cũng như vậy đó.", "The wind on the porch blows the candle out. Asa is not sad, she just shields it and lights it again."),
                Chapter("Đèn của hai đứa", "Our lantern", "Đêm nay Asa treo đèn bên cửa sổ, để lúc bạn về nhà luôn thấy có ánh sáng chờ. Ánh đèn hồng hắt ra hiên, ấm như một lời chào. Asa ngồi bên cửa sổ, chờ nghe tiếng bước chân quen.", "Tonight Asa hangs the lantern by the window, so whenever you come home a light is waiting."),
            ),
        ),
        Story(
            "scarf", "Chiếc khăn len dang dở", "The unfinished scarf", "quest_scarf",
            listOf(
                Chapter("Cuộn len xanh", "A ball of blue wool", "Trời trở lạnh. Asa lôi ra cuộn len xanh và đôi kim đan của bà. Đôi kim bằng gỗ đã bóng lên vì tay bà cầm nhiều năm. Asa ngồi vào chiếc ghế quen, đặt cuộn len lên đùi.", "The weather turns cold. Asa takes out a ball of blue wool and grandma's knitting needles."),
                Chapter("Mũi đầu tiên", "The first stitch", "Mũi đan đầu tiên lỏng lẻo ghê. Asa tháo ra làm lại ba lần. Lần thứ tư thì mũi đan đều đặn hơn một chút. Asa tự khen mình, rồi đan tiếp thật chậm.", "The first stitch is so loose. Asa undoes it three times."),
                Chapter("Bé mèo nghịch len", "The kitty plays with the wool", "Bé mèo lăn cuộn len khắp phòng. Asa vừa đuổi vừa cười. Cuối cùng cuộn len chui tọt xuống gầm ghế. Asa và bé mèo cùng nằm bò ra sàn, cười không dứt.", "The kitty rolls the wool all over the room. Asa chases it, laughing."),
                Chapter("Đếm hàng", "Counting rows", "Asa đếm từng hàng, mười, hai mươi, ba mươi. Khăn dài thêm một gang tay. Mỗi lần đếm xong mười hàng, Asa uống một ngụm trà. Chiếc khăn lớn lên cùng những buổi chiều yên ả.", "Asa counts the rows, ten, twenty, thirty. The scarf grows a hand longer."),
                Chapter("Hết len", "Out of wool", "Đang đan dở thì hết len. Asa ra chợ mua thêm một cuộn màu kem. Chợ chiều đông vui, Asa ghé hàng len quen của bà. Cô bán hàng tặng thêm một chiếc cúc gỗ nhỏ.", "Halfway through, the wool runs out. Asa buys another ball in cream."),
                Chapter("Sọc kem", "A cream stripe", "Khăn có thêm một sọc màu kem, nhìn lại thấy đẹp hơn dự tính. Asa đính chiếc cúc gỗ vào một đầu khăn cho vui. Đôi khi chỗ dở dang lại thành chỗ đẹp nhất.", "Now the scarf has a cream stripe, and it looks even nicer than planned."),
                Chapter("Khăn ấm", "A warm scarf", "Khăn đan xong rồi. Asa quàng thử, rồi gấp lại cẩn thận, nói là để dành quàng cho bạn mùa đông này. Khăn hơi dài một bên, mũi đan chỗ chặt chỗ lỏng. Nhưng mỗi mũi đều có một chút nhớ thương trong đó.", "The scarf is finished. Asa tries it on, then folds it carefully and says it is for you this winter."),
            ),
        ),
        Story(
            "cake", "Chiếc bánh sinh nhật", "The birthday cake", "quest_cakeplate",
            listOf(
                Chapter("Tờ lịch đánh dấu", "A marked calendar", "Asa thấy một ngày trên lịch được khoanh tròn bằng bút đỏ. Là sinh nhật bé thỏ. Asa nhớ bé thỏ thích nhất là cà rốt. Asa quyết định sẽ làm một chiếc bánh thật đặc biệt.", "A day on the calendar is circled in red. It is the bunny's birthday."),
                Chapter("Công thức của bà", "Grandma's recipe", "Asa lật sổ công thức của bà, tìm thấy trang bánh bông lan cà rốt. Trang giấy lấm tấm vết bột và dầu ăn cũ. Bên lề bà ghi thêm: nhớ cười khi khuấy bột.", "Asa flips through grandma's recipe book and finds a carrot sponge cake."),
                Chapter("Đi chợ", "Going to the market", "Asa mua cà rốt, trứng và một ít mật ong. Giỏ nặng mà lòng nhẹ tênh. Cô bán rau dúi thêm một củ cà rốt nhỏ xíu. Asa nói cảm ơn, rồi đi về hát nho nhỏ cả đường.", "Asa buys carrots, eggs and some honey. The basket is heavy but her heart is light."),
                Chapter("Bột bay tứ tung", "Flour everywhere", "Asa khuấy bột hơi mạnh tay, bột bay lên tóc trắng xóa. Asa nhìn vào gương, cười phá lên như ông già Noel. Asa lau tóc qua loa rồi khuấy tiếp, nhẹ tay hơn.", "Asa stirs a bit too hard and flour flies into her hair."),
                Chapter("Chờ bánh nở", "Waiting for it to rise", "Asa ngồi trước lò, nhìn bánh phồng lên từng chút một. Mùi bánh thơm lan khắp phòng, bé mèo cũng chạy tới ngó. Asa dặn nó kiên nhẫn chút xíu nữa thôi.", "Asa sits in front of the oven, watching the cake rise little by little."),
                Chapter("Trang trí", "Decorating", "Asa xếp những lát cà rốt thành hình bông hoa trên mặt bánh. Asa rắc thêm chút đường bột như tuyết rơi. Chiếc bánh không hoàn hảo, nhưng nhìn là thấy vui.", "Asa arranges carrot slices into a flower on top."),
                Chapter("Bữa tiệc nhỏ", "A little party", "Bé thỏ tới, ăn hết một miếng to. Asa giữ lại chiếc đĩa sứ, và phần bánh ngon nhất cho bạn. Bé thỏ ăn xong còn dụi đầu vào tay Asa cảm ơn. Bữa tiệc nhỏ xíu mà tiếng cười thì đầy cả nhà.", "The bunny comes and eats a big slice. Asa keeps the china plate, and the best piece for you."),
            ),
        ),
        Story(
            "stars", "Đêm đếm sao", "The night of counting stars", "quest_starmap",
            listOf(
                Chapter("Mất điện", "The power goes out", "Cả khu phố mất điện. Asa thắp nến, mở cửa sổ cho thoáng. Phòng tối om, chỉ có ngọn nến lung linh trên bàn. Asa nghe rõ cả tiếng dế ngoài vườn.", "The whole street loses power. Asa lights a candle and opens the window."),
                Chapter("Trời đầy sao", "A sky full of stars", "Không có đèn đường, bầu trời hiện ra thật nhiều sao. Asa trải chăn ra sàn gần cửa sổ, nằm ngửa nhìn lên. Trời đêm sâu và rộng hơn Asa tưởng.", "Without the streetlights, so many stars appear."),
                Chapter("Đếm thử", "Counting", "Asa thử đếm sao, tới bốn mươi hai thì quên mất mình đang đếm tới đâu. Asa cười, thôi không đếm nữa, chỉ ngắm thôi. Có những thứ đẹp vì mình không đếm hết được.", "Asa tries counting the stars and loses count at forty two."),
                Chapter("Chòm sao hình mèo", "A kitty constellation", "Asa nối mấy ngôi sao lại thành hình một con mèo đang ngủ. Chòm mèo cuộn tròn ngay trên mái nhà hàng xóm. Asa nghĩ bé mèo mà thấy chắc sẽ tự hào lắm.", "Asa joins some stars into the shape of a sleeping kitty."),
                Chapter("Sao băng", "A shooting star", "Một vệt sáng vụt qua. Asa nhắm mắt ước thật nhanh. Asa không nói điều ước ra đâu, sợ mất linh. Nhưng chắc bạn đoán được, điều ước có bạn trong đó.", "A streak of light flashes by. Asa closes her eyes and makes a quick wish."),
                Chapter("Vẽ lại bầu trời", "Drawing the sky", "Asa lấy giấy vẽ lại các chòm sao, đặt tên từng chòm theo những điều mình thích. Có chòm ấm trà, chòm hộp nhạc, chòm khăn len. Mỗi chòm là một kỷ niệm nhỏ của hai đứa mình.", "Asa draws the constellations on paper and names each one after something she loves."),
                Chapter("Tấm bản đồ sao", "The star map", "Điện có lại rồi, nhưng Asa vẫn giữ tấm bản đồ sao. Có một chòm Asa đặt theo tên bạn đó. Asa cuộn tấm bản đồ lại, buộc dây cẩn thận. Đêm nào mất điện, mình lại trải ra ngắm cùng nhau.", "The power is back, but Asa keeps the star map. One constellation is named after you."),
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
        Keepsake("memory_book", "Sổ kỷ niệm", "Memory book", "Mở sổ kỷ niệm của một tháng đã qua", "Open the memory book of a past month"),
        // review r3: one display keepsake per new story (placeholder icons until art is approved)
        Keepsake("quest_seedpouch", "Túi hạt giống", "Seed pouch", "Đọc hết truyện \"Khu vườn sau mưa\"", "Finish \"The garden after the rain\""),
        Keepsake("quest_letterbox", "Hộp thư gỗ", "Wooden letterbox", "Đọc hết truyện \"Những lá thư không tên\"", "Finish \"Letters with no name\""),
        Keepsake("quest_lantern", "Đèn lồng giấy", "Paper lantern", "Đọc hết truyện \"Chiếc đèn lồng giấy\"", "Finish \"The paper lantern\""),
        Keepsake("quest_scarf", "Khăn len xanh", "Blue scarf", "Đọc hết truyện \"Chiếc khăn len dang dở\"", "Finish \"The unfinished scarf\""),
        Keepsake("quest_cakeplate", "Đĩa sứ hoa", "Flowered plate", "Đọc hết truyện \"Chiếc bánh sinh nhật\"", "Finish \"The birthday cake\""),
        Keepsake("quest_starmap", "Bản đồ sao", "Star map", "Đọc hết truyện \"Đêm đếm sao\"", "Finish \"The night of counting stars\""),
    ) + AsaHomeLifeRoundF.GUEST_KEEPSAKES + AsaHomeLifeRoundF.EVENT_KEEPSAKES + AsaHomeLifeRoundG.GUEST_KEEPSAKES + AsaHomeLifeRoundJ.KEEPSAKES + AsaHomeLifeRoundL.KEEPSAKES + AsaHomeLifeRoundM.KEEPSAKES   // round F, G, J, L, M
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
        // review round H: "guests_all" (Gặp đủ 3 vị khách) retired; guests_6 covers all six
        Goal("keepsake_8", "8 món kỷ niệm", "8 keepsakes"),
        Goal("keepsake_all", "Đủ bộ kỷ niệm", "Every keepsake"),
        Goal("story_1", "Đọc hết một truyện tuần", "Finish a weekly story"),
        Goal("story_4", "Đọc hết 4 truyện tuần", "Finish 4 weekly stories"),
        Goal("visit_30", "Ghé nhà 30 ngày", "Visit home on 30 days"),
        Goal("memory_3", "3 tháng kỷ niệm", "3 months of memories"),
        AsaHomeLifeRoundG.GOAL_GUESTS_6,   // round G (guests_all keeps its original three)
    )
}
