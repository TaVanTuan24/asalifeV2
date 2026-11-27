## Wave 2 (home review t282): ~200 more prewritten lines that vary by hour, weekday, outfit,
## weather and events (care menu, guests, story, keepsakes). Same row format as AsaLines
## ([id, vi, en]) so the offline Ami voice script can render them; clips stay out of the app until
## the user approves the audio. No dashes in the copy.
class_name AsaLinesCtx
extends RefCounted

const POOLS := {
	"h_dawn": [
		["c_dawn_1", "Trời mới hửng sáng, bạn dậy sớm ghê.", "The sky is just getting light, you're up early."],
		["c_dawn_2", "Sáng sớm yên tĩnh quá, mình nghe cả tiếng chim.", "Such a quiet morning, I can hear the birds."],
		["c_dawn_3", "Mình vừa mở cửa sổ cho phòng thoáng nè.", "I just opened the window for some fresh air."],
		["c_dawn_4", "Uống ly nước ấm trước đã nha.", "Have a glass of warm water first."],
		["c_dawn_5", "Hôm nay mình muốn bắt đầu thật nhẹ nhàng.", "I want to start today gently."],
		["c_dawn_6", "Sương còn đọng trên lá cây ngoài vườn kìa.", "There's still dew on the leaves outside."],
		["c_dawn_7", "Chào ngày mới, chào bạn luôn.", "Hello new day, and hello you."],
		["c_dawn_8", "Mình còn hơi buồn ngủ, nhưng thấy bạn là tỉnh liền.", "I'm still sleepy, but seeing you wakes me up."],
		["c_dawn_9", "Bạn ngủ có ngon không?", "Did you sleep well?"],
		["c_dawn_10", "Nắng sớm đẹp ghê, để mình kéo rèm ra.", "The early sun is lovely, let me open the curtains."],
	],
	"h_morning": [
		["c_morning_1", "Buổi sáng làm việc gì trước nhỉ?", "What should we do first this morning?"],
		["c_morning_2", "Mình tưới cây xong rồi, cây vui lắm.", "I watered the plants, they look happy."],
		["c_morning_3", "Sáng nay trời đẹp, bạn nhớ ra ngoài hít thở chút nha.", "Nice morning, remember to step out for some air."],
		["c_morning_4", "Một tách trà buổi sáng là đủ vui rồi.", "A morning cup of tea is enough to make me happy."],
		["c_morning_5", "Mình đang nghĩ nên đọc cuốn nào hôm nay.", "I'm thinking about which book to read today."],
		["c_morning_6", "Cố lên nha, mình ở nhà chờ bạn.", "You can do it, I'll be home waiting."],
		["c_morning_7", "Bạn ăn sáng chưa đó?", "Have you had breakfast?"],
		["c_morning_8", "Căn phòng sáng sủa thế này mình thích lắm.", "I love the room this bright."],
		["c_morning_9", "Làm từng việc nhỏ thôi, không cần vội đâu.", "One small thing at a time, no rush."],
		["c_morning_10", "Hôm nay mình muốn sắp lại kệ sách một chút.", "I want to tidy the bookshelf a bit today."],
		["c_morning_11", "Bạn ghé thăm buổi sáng làm mình vui cả ngày.", "A morning visit makes my whole day."],
		["c_morning_12", "Nghe nói hôm nay sẽ là một ngày tốt đó.", "I hear today is going to be a good day."],
	],
	"h_noon": [
		["c_noon_1", "Trưa rồi, bạn nhớ ăn cơm đúng giờ nha.", "It's noon, remember to eat on time."],
		["c_noon_2", "Nắng trưa gắt quá, ở trong nhà mát hơn.", "The noon sun is strong, it's cooler inside."],
		["c_noon_3", "Mình hơi buồn ngủ trưa rồi.", "I'm getting a little sleepy."],
		["c_noon_4", "Ăn xong nghỉ một chút rồi làm tiếp nhé.", "Rest a little after lunch, then carry on."],
		["c_noon_5", "Trưa nay ăn gì ngon không?", "Anything tasty for lunch?"],
		["c_noon_6", "Mình pha trà lạnh nè, bạn uống không?", "I made iced tea, want some?"],
		["c_noon_7", "Nửa ngày trôi qua rồi, bạn giỏi lắm.", "Half the day done, you're doing great."],
		["c_noon_8", "Bé mèo hay ghé vào giờ này đó.", "The kitty often drops by around now."],
		["c_noon_9", "Uống thêm nước đi bạn.", "Drink some more water."],
		["c_noon_10", "Một giấc ngắn mười lăm phút cũng tốt lắm đó.", "A short fifteen minute nap helps a lot."],
	],
	"h_afternoon": [
		["c_afternoon_1", "Chiều rồi, mình đọc thêm vài trang nhé.", "Afternoon already, I'll read a few more pages."],
		["c_afternoon_2", "Nắng chiều vàng vàng đẹp quá.", "The golden afternoon light is so pretty."],
		["c_afternoon_3", "Bạn có mệt không? Nghỉ tay chút nha.", "Are you tired? Take a little break."],
		["c_afternoon_4", "Mình đang nghĩ tối nay nấu món gì.", "I'm thinking about what to cook tonight."],
		["c_afternoon_5", "Buổi chiều hợp uống trà với bánh quy ghê.", "Afternoons are made for tea and cookies."],
		["c_afternoon_6", "Cây ngoài vườn lớn thêm một chút rồi.", "The plants outside grew a little."],
		["c_afternoon_7", "Còn chút nữa thôi, cố lên nha.", "Just a bit more, keep going."],
		["c_afternoon_8", "Mình vừa lau bàn sạch bong.", "I just wiped the table spotless."],
		["c_afternoon_9", "Bạn ghé đúng lúc mình đang chán nè.", "You came right when I was getting bored."],
		["c_afternoon_10", "Chiều nay gió mát, dễ chịu ghê.", "The breeze is nice this afternoon."],
		["c_afternoon_11", "Mình muốn nghe bạn kể chuyện hôm nay.", "I'd love to hear about your day."],
		["c_afternoon_12", "Duỗi vai một chút nào, một, hai, ba.", "Let's stretch our shoulders, one, two, three."],
	],
	"h_evening": [
		["c_evening_1", "Tối rồi, bật đèn ấm lên cho dễ chịu nha.", "It's evening, let's turn on the warm lights."],
		["c_evening_2", "Hôm nay bạn đã làm tốt lắm rồi.", "You did really well today."],
		["c_evening_3", "Ăn tối chưa? Đừng bỏ bữa nha.", "Had dinner? Don't skip it."],
		["c_evening_4", "Buổi tối là lúc mình thích nhất.", "Evenings are my favorite time."],
		["c_evening_5", "Mình kể bạn nghe chuyện hôm nay nhé.", "Let me tell you about my day."],
		["c_evening_6", "Đèn vàng làm phòng mình ấm hẳn lên.", "The yellow light makes our room so cozy."],
		["c_evening_7", "Tối nay mình muốn đọc truyện cổ tích.", "Tonight I want to read a fairy tale."],
		["c_evening_8", "Cảm ơn bạn đã về nhà.", "Thanks for coming home."],
		["c_evening_9", "Thả lỏng vai nào, ngày dài qua rồi.", "Relax your shoulders, the long day is over."],
		["c_evening_10", "Mình pha trà hoa cúc cho dễ ngủ nha.", "I'll make chamomile tea for good sleep."],
		["c_evening_11", "Ngoài kia lên đèn hết rồi, đẹp ghê.", "The lights are on outside, so pretty."],
		["c_evening_12", "Ngồi với mình một lát nhé.", "Sit with me for a while."],
	],
	"h_night": [
		["c_night_1", "Khuya rồi đó, bạn nhớ đi ngủ sớm nha.", "It's getting late, remember to sleep early."],
		["c_night_2", "Mình hơi buồn ngủ rồi.", "I'm getting sleepy."],
		["c_night_3", "Đêm yên tĩnh quá, chỉ còn tiếng đồng hồ.", "So quiet tonight, just the ticking clock."],
		["c_night_4", "Ngày mai mình gặp lại nha.", "Let's meet again tomorrow."],
		["c_night_5", "Đắp chăn ấm vào kẻo lạnh nha.", "Tuck in warm so you don't get cold."],
		["c_night_6", "Mình để đèn ngủ nhỏ cho bạn nè.", "I left a little night light on for you."],
		["c_night_7", "Hôm nay có chuyện gì vui không?", "Anything nice happen today?"],
		["c_night_8", "Ngủ ngon nha, mơ đẹp nhé.", "Good night, sweet dreams."],
		["c_night_9", "Trăng tối nay sáng ghê.", "The moon is so bright tonight."],
		["c_night_10", "Đừng thức khuya quá, mình lo đó.", "Don't stay up too late, I worry."],
	],
	"h_late": [
		["c_late_1", "Ơ, giờ này bạn vẫn còn thức à?", "Oh, you're still up at this hour?"],
		["c_late_2", "Mình ngái ngủ quá, nhưng vẫn vui vì bạn ghé.", "I'm so sleepy, but happy you came."],
		["c_late_3", "Uống chút nước rồi ngủ tiếp nha.", "Drink some water and go back to sleep."],
		["c_late_4", "Đêm khuya rồi, nghỉ ngơi đi bạn.", "It's very late, please rest."],
		["c_late_5", "Mình ở đây, bạn không một mình đâu.", "I'm here, you're not alone."],
		["c_late_6", "Nhắm mắt lại, hít thở chậm thôi.", "Close your eyes, breathe slowly."],
	],
	"d_1": [
		["c_mon_1", "Thứ Hai rồi, mình cùng bắt đầu tuần mới nha.", "It's Monday, let's start the new week together."],
		["c_mon_2", "Đầu tuần thì làm từ từ thôi.", "Take it slow at the start of the week."],
		["c_mon_3", "Tuần này có truyện mới đó, mình háo hức ghê.", "There's a new story this week, I'm excited."],
	],
	"d_2": [
		["c_tue_1", "Thứ Ba rồi, bạn quen nhịp tuần chưa?", "Tuesday, settling into the week?"],
		["c_tue_2", "Hôm nay mình muốn thử món mới.", "I want to try a new dish today."],
		["c_tue_3", "Thứ Ba nhẹ nhàng nha.", "A gentle Tuesday to you."],
	],
	"d_3": [
		["c_wed_1", "Giữa tuần rồi, cố thêm chút nữa.", "Midweek already, a little more."],
		["c_wed_2", "Thứ Tư hợp để dọn phòng ghê.", "Wednesday is a good day to tidy up."],
		["c_wed_3", "Nửa tuần trôi qua nhanh quá.", "Half the week went by so fast."],
	],
	"d_4": [
		["c_thu_1", "Thứ Năm rồi, sắp cuối tuần rồi đó.", "Thursday, the weekend is close."],
		["c_thu_2", "Mình đang đọc tới đoạn hay nè.", "I'm at a good part of my book."],
		["c_thu_3", "Hôm nay mình muốn nghe nhạc nhẹ.", "I feel like soft music today."],
	],
	"d_5": [
		["c_fri_1", "Thứ Sáu rồi, vui ghê.", "It's Friday, yay."],
		["c_fri_2", "Cuối tuần này mình làm gì nhỉ?", "What should we do this weekend?"],
		["c_fri_3", "Tối thứ Sáu nấu món gì ngon ngon đi.", "Let's cook something tasty on Friday night."],
	],
	"d_6": [
		["c_sat_1", "Thứ Bảy rồi, ngủ nướng một chút cũng được.", "It's Saturday, sleeping in is fine."],
		["c_sat_2", "Cuối tuần mình muốn ngồi đọc sách cả buổi.", "This weekend I want to read all afternoon."],
		["c_sat_3", "Hôm nay khách nhỏ hay ghé chơi lắm đó.", "Little guests love visiting today."],
	],
	"d_7": [
		["c_sun_1", "Chủ Nhật thảnh thơi ghê.", "Such a relaxed Sunday."],
		["c_sun_2", "Mình chuẩn bị cho tuần mới thôi.", "Let's get ready for the new week."],
		["c_sun_3", "Chủ Nhật uống trà ngắm vườn là nhất.", "Tea and garden views, the best Sunday."],
	],
	"o_default": [
		["c_out_def_1", "Bộ đồ này mặc ở nhà thoải mái nhất.", "This outfit is the comfiest at home."],
		["c_out_def_2", "Áo khoác hồng này là đồ mình thích nhất đó.", "This pink cardigan is my favorite."],
		["c_out_def_3", "Mình mặc vầy đi dạo cũng được luôn.", "I could even go for a walk like this."],
		["c_out_def_4", "Bạn thấy mình hôm nay dễ thương không?", "Do I look cute today?"],
		["c_out_def_5", "Nơ trên tóc mình xinh không?", "Is my hair bow cute?"],
	],
	"o_pajama": [
		["c_out_paj_1", "Mặc đồ ngủ rồi, chuẩn bị đi ngủ thôi.", "In my pajamas, ready for bed."],
		["c_out_paj_2", "Đồ ngủ mềm như mây vậy.", "These pajamas are soft as clouds."],
		["c_out_paj_3", "Mình mặc vầy ôm gấu là hợp nhất.", "Perfect outfit for hugging my teddy."],
		["c_out_paj_4", "Hôm nay lười chút, mặc đồ ngủ cả ngày.", "A lazy day, pajamas all day."],
		["c_out_paj_5", "Mắt mình díp lại rồi nè.", "My eyes are closing already."],
		["c_out_paj_6", "Bạn cũng thay đồ ngủ chưa?", "Changed into your pajamas yet?"],
	],
	"o_office": [
		["c_out_off_1", "Mặc đồ công sở vào là thấy nghiêm túc liền.", "Office clothes make me feel serious."],
		["c_out_off_2", "Hôm nay mình làm việc chăm chỉ nha.", "I'm working hard today."],
		["c_out_off_3", "Xong việc là mình thay đồ ngay.", "I'll change as soon as work is done."],
		["c_out_off_4", "Bộ này trông chuyên nghiệp không?", "Do I look professional?"],
		["c_out_off_5", "Làm việc ở nhà cũng cần mặc gọn gàng.", "Even at home, I like to dress neat for work."],
		["c_out_off_6", "Họp xong rồi, thở phào.", "Meeting's over, phew."],
	],
	"w_rain": [
		["c_rain_1", "Mưa rơi lộp độp nghe vui tai ghê.", "The pitter patter of rain sounds nice."],
		["c_rain_2", "Ngày mưa mình chỉ muốn cuộn tròn đọc sách.", "Rainy days make me want to curl up with a book."],
		["c_rain_3", "Bạn nhớ mang ô khi ra ngoài nha.", "Remember your umbrella when you go out."],
		["c_rain_4", "Mưa thế này pha trà gừng là ấm nhất.", "Ginger tea is the warmest on rainy days."],
		["c_rain_5", "Cây ngoài vườn được uống nước no nê rồi.", "The garden plants are getting a big drink."],
		["c_rain_6", "Nếu có sấm, bạn ở cạnh mình nha.", "If there's thunder, stay close to me."],
		["c_rain_7", "Mùi mưa dễ chịu ghê.", "I love the smell of rain."],
		["c_rain_8", "Trời mưa mà có bạn ở đây thì ấm lắm.", "With you here, a rainy day feels warm."],
	],
	"w_clear": [
		["c_clear_1", "Trời trong xanh quá.", "The sky is so clear."],
		["c_clear_2", "Nắng đẹp thế này phơi chăn là thơm lắm.", "Perfect sun for airing the blankets."],
		["c_clear_3", "Hôm nay gió nhẹ, dễ chịu ghê.", "A light breeze today, so nice."],
		["c_clear_4", "Bầu trời có mấy đám mây hình con thỏ kìa.", "Look, a cloud shaped like a bunny."],
		["c_clear_5", "Trời đẹp vầy khách nhỏ chắc sẽ ghé đó.", "With weather this nice, a little guest may visit."],
		["c_clear_6", "Mở cửa sổ cho nắng vào phòng nha.", "Let's open the window and let the sun in."],
	],
	"care_menu": [
		["c_menu_1", "Mình làm gì cùng nhau nè?", "What shall we do together?"],
		["c_menu_2", "Bạn muốn mình làm gì nào?", "What would you like me to do?"],
		["c_menu_3", "Chọn đi, mình sẵn sàng rồi.", "Pick one, I'm ready."],
		["c_menu_4", "Hôm nay mình rảnh lắm, chơi với mình nha.", "I'm free today, spend time with me."],
	],
	"care_tea": [
		["c_tea_1", "Để mình pha trà nhài cho bạn nha.", "Let me make you jasmine tea."],
		["c_tea_2", "Trà nóng nè, thổi nguội rồi hãy uống.", "Hot tea, blow on it first."],
		["c_tea_3", "Hương trà thơm quá trời.", "The tea smells so good."],
		["c_tea_4", "Uống trà với bạn là vui nhất.", "Tea with you is the best."],
		["c_tea_5", "Một ngụm thôi là thấy nhẹ người.", "One sip and I feel lighter."],
		["c_tea_6", "Lần sau mình thử trà bạc hà nha.", "Next time let's try mint tea."],
	],
	"care_cook": [
		["c_cook_1", "Để mình vào bếp nấu món ngon nha.", "Let me cook something tasty."],
		["c_cook_2", "Hôm nay nấu canh rau cho nhẹ bụng.", "Vegetable soup today, light and nice."],
		["c_cook_3", "Thơm chưa? Sắp xong rồi đó.", "Smells good? Almost done."],
		["c_cook_4", "Nấu ăn cho bạn làm mình vui lắm.", "Cooking for you makes me happy."],
		["c_cook_5", "Nêm thêm chút muối nữa là vừa.", "A pinch more salt and it's perfect."],
		["c_cook_6", "Ăn từ từ thôi kẻo nóng nha.", "Eat slowly, it's hot."],
	],
	"care_teddy": [
		["c_teddy_1", "Ôm gấu một cái cho ấm lòng.", "A teddy hug to warm the heart."],
		["c_teddy_2", "Bạn gấu này mềm ghê.", "This teddy is so soft."],
		["c_teddy_3", "Gấu bông nói cảm ơn bạn đó.", "Teddy says thank you."],
		["c_teddy_4", "Ôm chặt thêm chút nữa nào.", "A little tighter."],
		["c_teddy_5", "Có gấu ở đây mình hết sợ sấm luôn.", "With teddy here I'm not scared of thunder."],
		["c_teddy_6", "Gấu với mình là bạn thân lâu rồi.", "Teddy and I have been friends forever."],
	],
	"care_read": [
		["c_read_1", "Mình đọc cho bạn nghe một đoạn nhé.", "Let me read you a passage."],
		["c_read_2", "Truyện này tới đoạn hồi hộp rồi.", "This story is getting exciting."],
		["c_read_3", "Đọc sách với bạn thời gian trôi nhanh ghê.", "Time flies reading with you."],
		["c_read_4", "Câu này hay quá, để mình đánh dấu lại.", "Such a nice line, I'll mark it."],
		["c_read_5", "Lần sau bạn chọn sách nha.", "Next time you pick the book."],
		["c_read_6", "Mình thích mùi giấy của sách cũ.", "I love the smell of old books."],
	],
	"care_sit": [
		["c_sit_1", "Ngồi đây với mình một lát nha.", "Sit here with me for a bit."],
		["c_sit_2", "Không cần nói gì cũng được, ngồi cạnh nhau là vui rồi.", "No need to talk, sitting together is enough."],
		["c_sit_3", "Ghế này êm ghê, bạn thử đi.", "This seat is so comfy, try it."],
		["c_sit_4", "Mình kể bạn nghe một bí mật nhỏ nhé.", "Let me tell you a little secret."],
		["c_sit_5", "Nhìn ra cửa sổ thấy bình yên ghê.", "Looking out the window feels so peaceful."],
		["c_sit_6", "Cảm ơn bạn đã ở đây với mình.", "Thank you for being here with me."],
	],
	"care_wait": [
		["c_wait_1", "Mình vừa làm xong, lát nữa mình làm tiếp nha.", "I just did that, let's do it again a bit later."],
		["c_wait_2", "Để lát nữa nha, giờ mình chọn việc khác thử xem.", "Maybe later, let's pick something else."],
		["c_wait_3", "Không sao đâu, lúc nào cũng được mà.", "No worries, anytime is fine."],
		["c_wait_4", "Mình vẫn vui vì bạn rủ đó.", "I'm still happy you asked."],
	],
	"care_missing": [
		["c_missing_1", "Nhà mình chưa có đồ cho việc này, khi nào có mình làm liền.", "We don't have the furniture for that yet, I'll do it once we do."],
		["c_missing_2", "Cần thêm đồ trong phòng mới làm được, bạn xem cửa hàng thử nha.", "We need a piece of furniture for that, maybe check the shop."],
	],
	"guest_cat_in": [
		["c_cat_in_1", "Bé mèo vào nhà chơi kìa, nhẹ nhẹ thôi.", "The kitty came inside, gently now."],
		["c_cat_in_2", "Bé mèo nằm lên thảm rồi, dễ thương quá.", "The kitty is lying on the rug, so cute."],
		["c_cat_in_3", "Suỵt, bé mèo đang ngủ đó.", "Shh, the kitty is napping."],
		["c_cat_in_4", "Bạn chụp ảnh bé mèo đi, nhanh lên.", "Take a photo of the kitty, quick."],
		["c_cat_in_5", "Bé mèo thích nhà mình ghê.", "The kitty really likes our home."],
		["c_cat_in_6", "Bé mèo ghé rồi kìa, nhẹ nhàng thôi nha.", "The kitty is here, let's be gentle."],
	],
	"guest_rabbit_in": [
		["c_rabbit_in_1", "Bé thỏ nhảy vào nhà rồi kìa.", "The bunny hopped inside."],
		["c_rabbit_in_2", "Bé thỏ đang ngửi chậu cây của mình.", "The bunny is sniffing my plant."],
		["c_rabbit_in_3", "Tai bé thỏ dài ghê.", "The bunny's ears are so long."],
		["c_rabbit_in_4", "Đừng làm bé thỏ giật mình nha.", "Let's not startle the bunny."],
		["c_rabbit_in_5", "Bé thỏ ghé chơi nè, chắc thích cây nhà mình.", "The bunny dropped by, it must like our plants."],
		["c_rabbit_in_6", "Ơ, có bé thỏ nhảy vào kìa!", "Oh, a bunny just hopped in!"],
	],
	"guest_bye": [
		["c_guest_bye_1", "Tạm biệt nha, mai lại ghé nhé.", "Bye bye, come again tomorrow."],
		["c_guest_bye_2", "Khách nhỏ về rồi, mình hơi tiếc.", "Our little guest left, I miss it already."],
		["c_guest_bye_3", "Lần sau nhớ ghé chơi lâu hơn nha.", "Stay longer next time."],
		["c_guest_bye_4", "Bé về rồi, mai lại ghé nha.", "It's going home, come again tomorrow."],
		["c_guest_bye_5", "Tạm biệt nha, nhà mình luôn chờ bé.", "Bye bye, our home is always waiting for you."],
		["c_guest_bye_6", "Bé đi rồi, mình vẫy tay theo nè.", "It's gone, I'm still waving."],
	],
	# review r2: text only (no voice take yet)
	"guest_pet": [
		["c_guest_pet_1", "Bé thích được vuốt ve lắm đó.", "It loves being petted."],
		["c_guest_pet_2", "Nhẹ tay thôi nha, bé đang vui kìa.", "Gently now, it looks so happy."],
		["c_guest_pet_3", "Bé dụi vào tay bạn rồi kìa.", "It's nuzzling your hand."],
		["c_guest_pet_4", "Hình như bé muốn ở lại lâu hơn.", "I think it wants to stay longer."],
		["c_guest_pet_5", "Bé thích được vuốt lắm đó.", "It loves being petted."],
		["c_guest_pet_6", "Nhẹ tay thôi, bé đang lim dim kìa.", "Gently, it's getting sleepy."],
	],
	"story": [
		["c_story_1", "Chương mới nè, mình đọc cùng nhau nha.", "A new chapter, let's read it together."],
		["c_story_2", "Không biết chuyện gì sẽ xảy ra tiếp nhỉ?", "I wonder what happens next."],
		["c_story_3", "Truyện tuần này hay ghê.", "This week's story is so good."],
		["c_story_4", "Mình đoán được đoạn kết rồi đó, hì hì.", "I think I can guess the ending, hehe."],
	],
	"keepsake": [
		["c_keep_1", "Một món kỷ niệm mới cho kệ của mình.", "A new keepsake for our shelf."],
		["c_keep_2", "Mình cất món này thật cẩn thận nha.", "I'll keep this one safe."],
		["c_keep_3", "Nhìn món này là nhớ hôm nay liền.", "This will always remind me of today."],
		["c_keep_4", "Kệ kỷ niệm đầy thêm một chút rồi.", "Our keepsake shelf is getting fuller."],
	],
	"task_done": [
		["c_task_1", "Xong một việc hôm nay rồi, giỏi ghê.", "One of today's tasks done, nice."],
		["c_task_2", "Cảm ơn bạn đã làm cùng mình.", "Thanks for doing it with me."],
		["c_task_3", "Từng chút một thôi, vậy là tốt lắm rồi.", "Little by little, that's great."],
		["c_task_4", "Hôm nay mình làm được nhiều việc ghê.", "We got so much done today."],
	],
	"goal": [
		["c_goal_1", "Mình đạt thêm một mục tiêu nữa rồi.", "We reached another goal."],
		["c_goal_2", "Cùng nhau đi xa ghê ha.", "We've come so far together."],
		["c_goal_3", "Sổ kỷ niệm của mình dày thêm rồi.", "Our memory book is getting thicker."],
	],
	"watched": [
		["c_watch_1", "Bạn đang nhìn mình hả? Hì hì.", "Are you watching me? Hehe."],
		["c_watch_2", "Mình làm gì trông buồn cười hả?", "Am I doing something funny?"],
		["c_watch_3", "Ở đây với mình thêm chút nữa nha.", "Stay with me a little longer."],
		["c_watch_4", "Chạm vào mình để làm gì đó cùng nhau nè.", "Tap me and let's do something together."],
		["c_watch_5", "Mình đang nghĩ về cuốn sách hôm qua.", "I'm thinking about yesterday's book."],
		["c_watch_6", "Phòng mình xinh ha.", "Our room is pretty, right?"],
		["c_watch_7", "La la la, mình đang ngân nga nè.", "La la la, I'm humming."],
		["c_watch_8", "Bạn có muốn đổi chỗ đồ đạc không?", "Want to rearrange the furniture?"],
		["c_watch_9", "Hôm nay mình thấy vui vì có bạn.", "I'm happy today because you're here."],
		["c_watch_10", "Mình đếm được ba chậu cây rồi nè.", "I counted three plants."],
	],
}

## The ~60 lines heard most often (care, menu, hour pools): first in line for an Ami voice take.
static func voice_priority() -> Array:
	var out := []
	for k in ["care_menu", "care_tea", "care_cook", "care_teddy", "care_read", "care_sit"]:
		for row in POOLS[k]:
			out.append(str(row[0]))
	for k in ["h_dawn", "h_morning", "h_noon", "h_afternoon", "h_evening", "h_night", "h_late"]:
		for row in POOLS[k].slice(0, 4):
			out.append(str(row[0]))
	return out

static func count() -> int:
	var n := 0
	for k in POOLS:
		n += POOLS[k].size()
	return n

static func hour_pool(h: int) -> String:
	if h < 5:
		return "h_late"
	if h < 8:
		return "h_dawn"
	if h < 11:
		return "h_morning"
	if h < 14:
		return "h_noon"
	if h < 18:
		return "h_afternoon"
	if h < 21:
		return "h_evening"
	return "h_night"

## Pool for an idle / tap line in this context (weekday 1 = Monday .. 7 = Sunday).
static func context_pool(hour: int, weekday: int, outfit: String, raining: bool, rng: RandomNumberGenerator) -> String:
	var r := rng.randf()
	if raining and r < 0.25:
		return "w_rain"
	if not raining and r < 0.08:
		return "w_clear"
	if r < 0.40:
		var o := "o_" + outfit.to_lower()
		return o if POOLS.has(o) else "o_default"
	if r < 0.55:
		return "d_%d" % clampi(weekday, 1, 7)
	return hour_pool(hour)

static func pick(pool_name: String, rng: RandomNumberGenerator = null) -> Array:
	var rows: Array = POOLS.get(pool_name, [])
	if rows.is_empty():
		return AsaLinesF.pick(pool_name, rng)   # round F pools
	return rows[AsaLines.deal("ctx:" + pool_name, rows.size(), rng)]

static func say(pool_name: String, english := false, rng: RandomNumberGenerator = null) -> Dictionary:
	var row := pick(pool_name, rng)
	if row.is_empty():
		return {}
	return {"id": str(row[0]), "text": str(row[2] if english else row[1])}
