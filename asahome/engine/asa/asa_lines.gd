## Asa's prewritten dialogue bank (A3 personality, offline only; user decision 18/11 09:33:
## prewritten Vietnamese lines + offline Ami voice, no chat-server memory dialogue).
## Every line has a stable id so a pre-rendered Ami voice clip can be attached later as
## res://voice/<id>.ogg (A6). Missing clips are simply silent.
##
## Personality: loves plants and mint green, devours stories, a little scared of thunder,
## drinks tea, notices small changes in the room, never scolds.
class_name AsaLines
extends RefCounted

const VOICE_DIR := "res://voice/"

## pool -> [[id, vi, en], ...]
const POOLS := {
	"new_item": [
		["new_item_1", "Ôi, đồ mới! Mình thích quá.", "Ooh, something new! I love it."],
		["new_item_2", "Phòng mình xinh thêm một chút rồi.", "The room got a little cuter."],
		["new_item_3", "Cảm ơn bạn, để mình ngắm kỹ nào.", "Thank you! Let me take a good look."],
		["new_item_4", "Món mới này hợp với phòng mình ghê.", "This new thing fits our room so well."],
		["new_item_5", "Để mình đi một vòng ngắm nó từ mọi phía nha.", "Let me walk around and look at it from every side."],
		["new_item_6", "Mỗi lần có đồ mới, phòng mình lại ấm thêm một chút.", "Every new thing makes the room a little warmer."],
	],
	"new_PLANT": [
		["new_plant_1", "Cây xanh! Mình sẽ tưới mỗi sáng.", "A plant! I'll water it every morning."],
		["new_plant_2", "Màu lá này đúng gu mình luôn.", "This green is so my style."],
		["new_plant_3", "Thêm một bạn cây nữa rồi, mình phải nghĩ tên thôi.", "One more plant friend, I need to think of a name."],
		["new_plant_4", "Đặt cây gần cửa sổ là nó vui lắm đó.", "Plants are happiest near the window."],
		["new_plant_5", "Phòng mình thơm mùi lá rồi nè.", "The room smells like fresh leaves now."],
		["new_plant_6", "Mình sẽ nói chuyện với bạn cây này mỗi ngày.", "I'll talk to this plant every day."],
	],
	"new_SEATING": [
		["new_seat_1", "Chỗ ngồi mới, mình thử ngay nhé.", "A new seat, I'll try it right away."],
		["new_seat_2", "Ghế êm thế này đọc truyện là hết ý.", "Perfect seat for a long story."],
		["new_seat_3", "Ngồi thử nè, êm hơn mình nghĩ luôn.", "Try it, it's comfier than I thought."],
		["new_seat_4", "Có chỗ ngồi mới thì tối nay mình đọc lâu hơn chút.", "With a new seat, I'll read a little longer tonight."],
		["new_seat_5", "Ghế này đủ chỗ cho hai đứa mình đó.", "This seat has room for both of us."],
		["new_seat_6", "Mình ngồi đây ngắm phòng một lát nha.", "I'll sit here and look at the room for a bit."],
	],
	"new_LIGHT": [
		["new_light_1", "Đèn ấm quá, tối nay phòng sẽ đẹp lắm.", "Such warm light, tonight will be lovely."],
		["new_light_2", "Có thêm ánh đèn, góc này hết tối luôn.", "With more light, this corner isn't dark anymore."],
		["new_light_3", "Mình thích ánh vàng nhẹ này, dịu mắt ghê.", "I love this soft yellow light, so gentle."],
		["new_light_4", "Tối nay mình sẽ đọc sách dưới đèn mới.", "Tonight I'll read under the new light."],
		["new_light_5", "Đèn đẹp quá, mình bật tắt thử mấy lần rồi.", "Such a pretty lamp, I've switched it on and off a few times."],
		["new_light_6", "Nhà mình sáng hơn, lòng mình cũng sáng hơn.", "The home is brighter, and so am I."],
	],
	"new_STORAGE": [
		["new_storage_1", "Thêm chỗ cất sách rồi, vui ghê.", "More room for books, yay."],
		["new_storage_2", "Giờ sách với đồ lặt vặt có nhà riêng rồi.", "Now the books and little things have their own home."],
		["new_storage_3", "Mình xếp gọn từng món vào đây liền nha.", "I'll tidy everything into it right away."],
		["new_storage_4", "Phòng gọn gàng hơn là mình thở nhẹ hơn.", "A tidier room makes me breathe easier."],
		["new_storage_5", "Ngăn này để dành cất quà bạn tặng đó.", "This shelf is for the gifts you give me."],
		["new_storage_6", "Có chỗ cất đồ rồi, sàn nhà rộng thêm ghê.", "With a place to store things, the floor feels bigger."],
	],
	"new_DECOR": [
		["new_decor_1", "Món này dễ thương quá trời.", "This is way too cute."],
		["new_decor_2", "Nhìn món này là mình muốn cười rồi.", "Just looking at this makes me smile."],
		["new_decor_3", "Đặt chỗ này là xinh nhất đó, bạn có mắt thẩm mỹ ghê.", "This is the cutest spot for it, you have a good eye."],
		["new_decor_4", "Phòng mình có thêm một điểm nhấn rồi.", "Our room has a new little highlight."],
		["new_decor_5", "Mình sẽ lau bụi cho nó mỗi sáng.", "I'll dust it every morning."],
		["new_decor_6", "Món nhỏ thôi mà làm phòng khác hẳn.", "Such a small thing, yet the room feels different."],
	],
	"new_RUG": [
		["new_rug_1", "Thảm mềm ghê, mình muốn nằm lăn ra luôn.", "So soft, I want to roll around on it."],
		["new_rug_2", "Đi chân trần trên thảm này sướng ghê.", "Walking barefoot on this rug feels so nice."],
		["new_rug_3", "Có thảm rồi, mình ngồi bệt đọc truyện được luôn.", "With a rug, I can sit on the floor and read."],
		["new_rug_4", "Màu thảm hợp với sàn nhà ghê luôn.", "The rug's color matches the floor so well."],
		["new_rug_5", "Chắc bé mèo sẽ thích tấm thảm này lắm.", "I bet the kitty will love this rug."],
		["new_rug_6", "Thảm mềm làm phòng ấm hẳn lên.", "A soft rug makes the room so much cozier."],
	],
	"new_BED": [
		["new_bed_1", "Giường mới! Tối nay chắc ngủ ngon lắm.", "A new bed! I'll sleep so well tonight."],
		["new_bed_2", "Giường mới! Tối nay chắc mình ngủ ngon lắm.", "A new bed! I'll sleep so well tonight."],
		["new_bed_3", "Để mình thử nằm một chút xem nào.", "Let me lie down for a moment and see."],
		["new_bed_4", "Chăn gối êm ơi là êm.", "The pillows and blanket are so soft."],
		["new_bed_5", "Mình sẽ dọn giường gọn gàng mỗi sáng.", "I'll make the bed neatly every morning."],
		["new_bed_6", "Có giường đẹp, mình chẳng muốn dậy sớm nữa.", "With a bed this nice, I won't want to get up early."],
	],
	"new_TABLE": [
		["new_table_1", "Có bàn rồi, đặt tách trà ở đây là xinh.", "A table! A teacup would look cute here."],
		["new_table_2", "Bàn mới! Mình đặt ấm trà lên đây nha.", "A new table! I'll put the teapot here."],
		["new_table_3", "Có bàn rồi, mình ngồi viết nhật ký được luôn.", "With a table, I can write my diary here."],
		["new_table_4", "Mặt bàn láng ghê, mình lau thêm cho bóng.", "The table is so smooth, I'll polish it some more."],
		["new_table_5", "Lần sau mình mời bạn ngồi đây uống trà nha.", "Next time I'll invite you to sit here for tea."],
		["new_table_6", "Bàn này vừa tầm tay mình luôn.", "This table is just the right height for me."],
	],
	"new_ELECTRONICS": [
		["new_elec_1", "Ồ, đồ công nghệ. Bạn chỉ mình dùng nhé.", "Ooh, gadgets. Show me how it works?"],
		["new_elec_2", "Đồ mới nè, để mình đọc hướng dẫn trước đã.", "Something new, let me read the manual first."],
		["new_elec_3", "Mình bật thử nha, hồi hộp ghê.", "I'll switch it on, how exciting."],
		["new_elec_4", "Có món này rồi, tối nay vui hơn hẳn.", "With this, tonight will be more fun."],
		["new_elec_5", "Mình hứa sẽ dùng cẩn thận.", "I promise to use it carefully."],
		["new_elec_6", "Nghe tiếng nó chạy êm ghê.", "It runs so quietly."],
	],
	"rain": [
		["rain_1", "Trời mưa rồi, ở trong nhà ấm thật.", "It's raining, so cozy inside."],
		["rain_2", "Mưa thế này hợp đọc truyện ghê.", "Perfect rain for reading."],
		["rain_3", "Mong là không có sấm… mình hơi sợ.", "Hope there's no thunder… I'm a bit scared."],
		["rain_4", "Nghe tiếng mưa rơi lộp độp, dễ chịu ghê.", "Listen to the rain tapping, so soothing."],
		["rain_5", "Mưa rồi, mình pha trà gừng cho ấm nha.", "It's raining, let me make ginger tea."],
		["rain_6", "Cây ngoài vườn chắc vui lắm vì có mưa.", "The garden plants must love this rain."],
	],
	"morning": [
		["morning_1", "Chào buổi sáng! Hôm nay mình cùng cố gắng nhé.", "Good morning! Let's do our best today."],
		["morning_2", "Sáng rồi, pha trà thôi.", "Morning! Time for tea."],
		["morning_3", "Sáng nay trời đẹp quá, bạn ngủ ngon không?", "Lovely morning, did you sleep well?"],
		["morning_4", "Mình dậy sớm tưới cây rồi đó.", "I got up early and watered the plants."],
		["morning_5", "Buổi sáng tốt lành nha, ăn sáng chưa đó?", "Good morning, have you had breakfast?"],
		["morning_6", "Nắng sớm chiếu vào phòng ấm ghê.", "The early sun makes the room so warm."],
	],
	"evening": [
		["evening_1", "Hôm nay bạn vất vả rồi.", "You worked hard today."],
		["evening_2", "Tối rồi, mình bật đèn cho ấm nha.", "It's evening, let me turn on the lamp."],
		["evening_3", "Tối nay mình ngồi đọc truyện cùng nhau nha.", "Let's read together tonight."],
		["evening_4", "Ngoài trời tối rồi, trong nhà vẫn ấm.", "It's dark outside, but warm in here."],
		["evening_5", "Hôm nay có chuyện gì vui kể mình nghe với.", "Tell me something nice from today."],
		["evening_6", "Nghỉ ngơi chút đi, mai mình cố tiếp.", "Rest a bit, we'll keep going tomorrow."],
	],
	"tap_lamp_on": [["lamp_on_1", "Bật đèn lên, ấm hẳn.", "Lamp on, so warm."]],
	"tap_lamp_off": [["lamp_off_1", "Tắt đèn cho dịu mắt nhé.", "Lights off, easy on the eyes."]],
	"tap_radio_on": [["radio_on_1", "Nhạc nhẹ nào~", "A little music~"]],
	"tap_radio_off": [["radio_off_1", "Yên tĩnh một chút cũng hay.", "A bit of quiet is nice too."]],
	"tap_tv_on": [["tv_on_1", "Xem gì đây ta?", "What should we watch?"]],
	"tap_tv_off": [["tv_off_1", "Thôi, nghỉ mắt chút.", "Okay, eyes need a rest."]],
	"tap_tea": [
		["tea_1", "Trà còn nóng nè, thơm ghê.", "The tea is still warm, smells nice."],
		["tea_2", "Uống trà chậm thôi, kẻo nóng.", "Sip slowly, it's hot."],
		["tea_3", "Trà hoa cúc hôm nay thơm lắm.", "The chamomile smells lovely today."],
		["tea_4", "Mình rót thêm một tách cho bạn nha.", "Let me pour you another cup."],
		["tea_5", "Uống trà xong là thấy nhẹ người hẳn.", "Tea always makes me feel lighter."],
		["tea_6", "Ấm trà này mình mới pha đó.", "I just made this pot."],
	],
	"tap_plant": [
		["plant_1", "Cây xanh tươi quá.", "The plant looks happy."],
		["plant_2", "Mình nói chuyện với cây mỗi ngày đó.", "I talk to the plants every day."],
		["plant_3", "Hôm nay cây nhú thêm một lá non nè.", "A new little leaf today."],
		["plant_4", "Cây cần nắng, mình để gần cửa sổ.", "Plants need sun, so it sits by the window."],
		["plant_5", "Tưới vừa đủ thôi, cây mới khỏe.", "Just enough water keeps it healthy."],
		["plant_6", "Nhìn cây xanh là thấy dễ chịu.", "Green plants make me feel calm."],
	],
	"tap_books": [
		["books_1", "Chồng truyện này mình đọc ba lần rồi.", "I've read this pile three times."],
		["books_2", "Cuốn này có đoạn kết dễ thương lắm.", "This one has a sweet ending."],
		["books_3", "Mình đánh dấu trang bằng một chiếc lá khô.", "I use a dried leaf as a bookmark."],
		["books_4", "Bạn muốn mình đọc cho nghe không?", "Want me to read to you?"],
		["books_5", "Kệ sách này sắp đầy rồi nè.", "This shelf is almost full."],
		["books_6", "Đọc vài trang thôi cũng vui rồi.", "Even a few pages is nice."],
	],
	"tap_teddy": [
		["teddy_1", "Gấu bông là bạn thân của mình.", "Teddy is my best buddy."],
		["teddy_2", "Ôm gấu một cái là hết buồn.", "One teddy hug and the sadness goes."],
		["teddy_3", "Gấu bông đã ở với mình lâu lắm rồi.", "Teddy has been with me a long time."],
		["teddy_4", "Bạn ôm thử đi, mềm lắm.", "Give it a hug, it's so soft."],
		["teddy_5", "Tối nào mình cũng chúc gấu ngủ ngon.", "I say good night to teddy every night."],
		["teddy_6", "Gấu bông giữ bí mật giỏi lắm.", "Teddy keeps secrets really well."],
	],
	"tap_bed": [
		["bed_1", "Giường êm lắm, nhưng chưa tới giờ ngủ.", "Comfy bed, but it's not bedtime yet."],
		["bed_2", "Chăn mới phơi nắng, thơm lắm.", "The blanket just dried in the sun, smells nice."],
		["bed_3", "Ngồi lên giường một chút cũng được.", "Sitting on the bed for a bit is fine."],
		["bed_4", "Gối này mình chọn màu hồng đó.", "I picked this pink pillow."],
		["bed_5", "Tối nay mình ngủ sớm một chút.", "I'll sleep a little early tonight."],
		["bed_6", "Giường gọn gàng thì phòng cũng đẹp.", "A tidy bed makes the room nicer."],
	],
	"life_done": [
		["life_done_1", "Bạn xong %d việc rồi! Mình tự hào về bạn.", "You finished %d things! I'm proud of you."],
		["life_done_2", "Hôm nay %d việc xong xuôi, giỏi quá.", "%d things done today, amazing."],
		["life_done_3", "Thêm %d việc xong rồi, bạn giỏi lắm.", "%d more things done, well done."],
		["life_done_4", "Bạn làm được %d việc rồi, nghỉ chút nha.", "%d things done, take a little break."],
		["life_done_5", "%d việc xong, mình ghi vào nhật ký nè.", "%d things done, I wrote it in the diary."],
		["life_done_6", "Wow, %d việc rồi đó, tuyệt ghê.", "Wow, %d things already, amazing."],
	],
	"welcome_back": [
		["welcome_back_1", "Bạn về rồi! Mình nhớ bạn lắm.", "You're back! I missed you."],
		["welcome_back_2", "Lâu rồi mới gặp, mình có quà cho bạn nè.", "Long time no see, I have a gift for you."],
		["welcome_back_3", "Bạn về đúng lúc, mình vừa pha trà xong.", "Just in time, I just made tea."],
		["welcome_back_4", "Không có bạn nhà vắng lắm đó.", "The house felt empty without you."],
		["welcome_back_5", "Mừng bạn về nhà nha.", "Welcome home."],
		["welcome_back_6", "Mình để dành chỗ ngồi cho bạn nè.", "I saved you a seat."],
	],
	"gift_box": [
		["gift_box_1", "Có hộp quà nè, mở thử đi!", "There's a gift box, open it!"],
		["gift_box_2", "Hộp quà nhỏ đang chờ bạn đó.", "A little gift box is waiting for you."],
		["gift_box_3", "Mình gói quà cẩn thận lắm, bạn mở xem nha.", "I wrapped it carefully, open it and see."],
		["gift_box_4", "Đoán thử trong hộp có gì nào?", "Guess what's inside the box?"],
		["gift_box_5", "Quà hôm nay mình để ngay đây nè.", "Today's gift is right here."],
		["gift_box_6", "Mở quà trước rồi mình kể chuyện sau nha.", "Open the gift first, then I'll tell you a story."],
	],
	"gift_open": [
		["gift_open_1", "Quà hôm nay đây, mong bạn thích.", "Here's today's gift, hope you like it."],
		["gift_open_2", "Tèn ten! Bất ngờ chưa.", "Ta-da! Surprise!"],
		["gift_open_3", "Mình gói món này kỹ lắm đó.", "I wrapped this one carefully."],
		["gift_open_4", "Mở ra xem đi, mình hồi hộp quá.", "Open it, I'm so curious."],
		["gift_open_5", "Quà nhỏ thôi nhưng mình chọn lâu lắm.", "It's small, but I chose it for ages."],
		["gift_open_6", "Mỗi ngày một món quà nhỏ nha.", "A little gift every day."],
	],
	"wish_new": [
		["wish_new_1", "Mình có một điều ước nhỏ…", "I have a little wish…"],
	],
	"wish_done": [
		["wish_done_1", "Điều ước thành sự thật rồi! Cảm ơn bạn nhiều.", "My wish came true! Thank you so much."],
		["wish_done_2", "Đúng thứ mình mong luôn, mình ghi vào nhật ký nha.", "Just what I wanted, I'll write it in my diary."],
	],
	"bond_up": [
		["bond_up_1", "Mình thấy tụi mình thân hơn rồi đó.", "I feel like we're closer now."],
		["bond_up_2", "Có bạn ở đây, nhà vui hẳn lên.", "With you here, home feels brighter."],
	],
	"block_done": [
		["block_done_1", "Xong một chặng rồi! Vươn vai chút nào.", "One block done! Time for a stretch."],
		["block_done_2", "Bạn làm tốt lắm, nghỉ tay xíu nhé.", "Great job, take a little break."],
	],
	"work_left": [
		["work_left_1", "Mình làm cùng bạn nha, còn %d phút thôi.", "I'm working with you, only %d minutes left."],
	],
	"wish_card": [
		["wish_card_1", "Nếu có món hợp ý, mình sẽ vui lắm.", "If you find something that fits, I'd be so happy."],
	],
	"diary_open": [
		["diary_open_1", "Đừng đọc to nha, ngại lắm.", "Don't read it out loud, it's embarrassing."],
		["diary_open_2", "Mình ghi lại những ngày bên bạn đó.", "I write down our days together."],
	],
	"hobby": [
		["hobby_1", "Kể bạn nghe nè, mình mê màu bạc hà lắm.", "Fun fact: I love mint green."],
		["hobby_2", "Mình đang đọc dở một bộ truyện, hay cực.", "I'm halfway through a comic series, it's so good."],
		["hobby_3", "Cây trong phòng là bạn của mình đó, mình đặt tên hết rồi.", "The plants here are my friends, I've named them all."],
		["hobby_4", "Trời sấm là mình trốn vào chăn liền.", "When it thunders I hide under the blanket."],
		["hobby_5", "Mình đang tập vẽ lá cây, vẽ mãi vẫn chưa giống.", "I'm learning to draw leaves, they still don't look right."],
		["hobby_6", "Trà bạc hà là món mình uống mãi không chán.", "Mint tea is something I never get tired of."],
		["hobby_7", "Mình hay đếm xem hôm nay cây mọc thêm mấy lá.", "I like counting how many new leaves the plants grew."],
		["hobby_8", "Cuối tuần mình thích sắp xếp lại kệ sách theo màu.", "On weekends I like sorting my bookshelf by color."],
	],
	"greet_close": [
		["greet_close_1", "Bạn thân yêu về rồi! Mình nhớ bạn ghê.", "My dearest friend is back! I missed you."],
		["greet_close_2", "A, bạn thân của mình đây rồi.", "Ah, there's my best friend."],
		["greet_close_3", "Bạn tới rồi, mình vui quá trời.", "You're here, I'm so happy."],
		["greet_close_4", "Mình đợi bạn từ nãy đó.", "I've been waiting for you."],
		["greet_close_5", "Ngồi xuống đây với mình nha.", "Come sit with me."],
		["greet_close_6", "Gặp bạn là mình thấy yên tâm.", "Seeing you makes me feel safe."],
	],
	"use_new": [
		["use_new_1", "Để mình thử liền nha!", "Let me try it right away!"],
	],
	"set_done": [
		["set_done_1", "Đủ bộ %s rồi! Phòng mình lung linh quá.", "The %s set is complete! The room is sparkling."],
	],
	"walk_out": [
		["walk_out_1", "Bạn xong việc rồi! Mình đi dạo một vòng nha.", "You finished something! I'll go for a little walk."],
		["walk_out_2", "Mình ra vườn hít thở chút nha.", "I'll get some fresh air in the garden."],
		["walk_out_3", "Đi dạo một vòng rồi mình về liền.", "A short walk, I'll be right back."],
		["walk_out_4", "Mình đi nhặt lá đẹp cho bạn nè.", "I'll go find a pretty leaf for you."],
		["walk_out_5", "Ngoài kia nắng đẹp, mình đi chút nha.", "It's sunny out, I'll take a little walk."],
		["walk_out_6", "Bạn làm việc tiếp nha, mình đi dạo.", "Keep going, I'll take a walk."],
	],
	"walk_back": [
		["walk_back_1", "Mình về rồi nè, có quà cho bạn!", "I'm back, I brought you something!"],
		["walk_back_2", "Đi dạo vui ghê, nhặt được món này cho bạn.", "Such a nice walk, I found this for you."],
		["walk_back_3", "Ngoài kia gió mát lắm.", "The breeze outside was lovely."],
		["walk_back_4", "Mình gặp một chú chim nhỏ trên đường.", "I met a little bird on the way."],
		["walk_back_5", "Về nhà vẫn là thích nhất.", "Coming home is still the best."],
		["walk_back_6", "Mình hái được bông hoa nhỏ nè.", "I picked a tiny flower."],
	],
	"cook": [
		["cook_1", "Để mình chiên trứng cho bữa này nha!", "Let me fry an egg for this meal!"],
		["cook_2", "Thơm quá, sắp chín rồi nè.", "Smells so good, almost done."],
		["cook_3", "Thêm chút hành cho thơm nha.", "A bit of onion for flavour."],
		["cook_4", "Mình nấu nhiều để bạn ăn cùng.", "I'm making enough for you too."],
		["cook_5", "Trứng ốp la là món tủ của mình.", "Fried eggs are my specialty."],
		["cook_6", "Coi chừng dầu bắn, mình cẩn thận lắm.", "Careful with the oil, I'm being careful."],
	],
	"mood_ask": [
		["mood_ask_1", "Hôm nay bạn thấy thế nào? Chọn giúp mình nha, bỏ qua cũng được.", "How are you feeling today? Pick one, or skip, that's fine too."],
	],
	"mood_happy": [
		["mood_happy_1", "Bạn vui là mình vui lây luôn á!", "If you're happy, I'm happy too!"],
		["mood_happy_2", "Hôm nay có chuyện gì vui, kể mình nghe với.", "Something good happened today? Tell me about it."],
		["mood_happy_3", "Nhìn bạn vui là mình muốn nhảy một điệu luôn.", "Seeing you happy makes me want to dance."],
		["mood_happy_4", "Giữ niềm vui này lâu lâu nha bạn.", "Hold on to this happy feeling for a while."],
		["mood_happy_5", "Ngày vui thì mình pha thêm ấm trà ngon nhé.", "On a happy day, I'll brew an extra nice pot of tea."],
		["mood_happy_6", "Mình ghi vào nhật ký: hôm nay bạn vui.", "I'm writing in my diary: today you were happy."],
	],
	"mood_ok": [
		["mood_ok_1", "Một ngày bình thường cũng dễ thương mà, mình ở đây nè.", "An ordinary day is nice too, I'm right here."],
		["mood_ok_2", "Bình thường là tốt rồi, không cần phải đặc biệt.", "Ordinary is good, it doesn't have to be special."],
		["mood_ok_3", "Ngồi với mình một lát cho ngày nhẹ nhàng hơn nha.", "Sit with me a while to make the day gentler."],
		["mood_ok_4", "Ngày êm êm thế này cũng đáng quý lắm.", "A calm day like this is precious too."],
		["mood_ok_5", "Mình pha trà, bạn cứ thong thả nha.", "I'll make tea, take your time."],
		["mood_ok_6", "Có gì muốn kể thì mình nghe nè.", "If you want to share anything, I'm listening."],
	],
	"mood_tired": [
		["mood_tired_1", "Mệt rồi thì nghỉ chút nha, mình bật đèn ấm cho bạn.", "If you're tired, rest a bit, I'll turn on the warm lights."],
		["mood_tired_2", "Hôm nay bạn đã cố gắng nhiều rồi đó.", "You worked really hard today."],
		["mood_tired_3", "Duỗi vai một chút nha, mình duỗi cùng bạn.", "Stretch your shoulders a little, I'll stretch with you."],
		["mood_tired_4", "Uống chút nước ấm rồi nghỉ sớm nha.", "Have some warm water and rest early."],
		["mood_tired_5", "Mệt thì cứ để việc lại mai làm, không sao đâu.", "If you're tired, leave it for tomorrow, it's okay."],
		["mood_tired_6", "Mình hạ đèn xuống cho dịu mắt nha.", "I'll dim the lights to rest your eyes."],
	],
	"mood_sad": [
		["mood_sad_1", "Mình ở đây với bạn nè, không cần nói gì cũng được.", "I'm here with you, you don't have to say anything."],
		["mood_sad_2", "Buồn cũng không sao, mình ngồi cạnh bạn nha.", "It's okay to be sad, I'll sit right next to you."],
		["mood_sad_3", "Mình pha cho bạn tách trà ấm nhé.", "Let me make you a warm cup of tea."],
		["mood_sad_4", "Khi nào muốn kể thì mình luôn nghe.", "Whenever you want to talk, I'm always listening."],
		["mood_sad_5", "Ôm gấu bông một chút cho đỡ trống trải nha.", "Hug the teddy for a bit, it helps a little."],
		["mood_sad_6", "Mai trời sẽ khác, hôm nay cứ nghỉ đã.", "Tomorrow will be different, rest for today."],
	],
	"mood_stressed": [
		["mood_stressed_1", "Hít thở sâu với mình nha, từ từ thôi.", "Take a deep breath with me, slowly."],
		["mood_stressed_2", "Mình đếm cùng bạn nha: hít vào bốn, thở ra bốn.", "Let's count together: breathe in four, breathe out four."],
		["mood_stressed_3", "Từng việc một thôi, không cần làm hết một lúc.", "One thing at a time, no need to do it all at once."],
		["mood_stressed_4", "Ngồi xuống uống trà với mình một chút đã.", "Sit down and have tea with me for a moment."],
		["mood_stressed_5", "Bạn đã làm tốt hơn bạn nghĩ đó.", "You're doing better than you think."],
		["mood_stressed_6", "Để mình mở nhạc nhẹ cho đầu óc thư giãn nha.", "Let me play soft music so your mind can relax."],
	],
	"visitor_cat": [
		["visitor_cat_1", "Ơ, bé mèo ghé vườn mình ngủ trưa kìa, nhẹ thôi nha.", "Oh, a kitty came to nap in our garden, let's be quiet."],
		["visitor_cat_2", "Bé mèo thích tấm thảm với ghế êm nhà mình đó.", "The kitty likes our rug and comfy seat."],
		["visitor_cat_3", "Bé mèo cuộn tròn ngủ rồi, dễ thương chưa.", "The kitty curled up and fell asleep, so cute."],
		["visitor_cat_4", "Suỵt, bé mèo đang rửa mặt kìa.", "Shh, the kitty is washing its face."],
		["visitor_cat_5", "Bé mèo nhìn mình chớp mắt, chắc là chào đó.", "The kitty blinked at me, I think that's hello."],
		["visitor_cat_6", "Mình để dành cho bé mèo một góc thảm ấm nha.", "I'll save a warm corner of the rug for the kitty."],
	],
	"visitor_rabbit": [
		["visitor_rabbit_1", "Có bé thỏ ghé ăn cỏ nè, chắc tại vườn mình nhiều cây.", "A bunny came to nibble the grass, it must like our plants."],
		["visitor_rabbit_2", "Bé thỏ dễ thương quá, bạn thân yêu nhìn kìa!", "The bunny is so cute, look, dear!"],
		["visitor_rabbit_3", "Bé thỏ vẫy tai kìa, chắc đang vui.", "The bunny is twitching its ears, it must be happy."],
		["visitor_rabbit_4", "Mình có củ cà rốt nhỏ, để dành cho bé thỏ.", "I have a little carrot saved for the bunny."],
		["visitor_rabbit_5", "Bé thỏ nhảy lò cò quanh chậu cây, buồn cười ghê.", "The bunny is hopping around the plants, so funny."],
		["visitor_rabbit_6", "Nhẹ nhàng thôi nha, bé thỏ hay giật mình lắm.", "Gently now, bunnies startle easily."],
	],
	"visitor_bird": [
		["visitor_bird_1", "Ơ, có bạn chim ghé vườn mình kìa!", "Oh, a little bird is visiting our garden!"],
		["visitor_bird_2", "Suỵt, nhẹ thôi, bạn chim đang kiếm ăn đó.", "Shh, the little bird is looking for food."],
		["visitor_bird_3", "Bạn chim hót một bài cho tụi mình nghe kìa.", "The little bird is singing a song for us."],
		["visitor_bird_4", "Mình rắc ít hạt hướng dương cho bạn chim nha.", "I'll scatter some sunflower seeds for the bird."],
		["visitor_bird_5", "Bạn chim đậu trên cành ngó vào phòng mình đó.", "The bird is perched on a branch peeking into our room."],
		["visitor_bird_6", "Lông bạn chim óng ánh dưới nắng đẹp ghê.", "The bird's feathers shimmer so nicely in the sun."],
	],
	"moment_cat": [
		["moment_cat_1", "Để mình vuốt bé mèo một chút nha, nhẹ nhẹ thôi.", "Let me pet the kitty a little, gently."],
		["moment_cat_2", "Bé mèo kêu rừ rừ rồi kìa, thích ghê.", "The kitty is purring, it likes it."],
		["moment_cat_3", "Lông bé mèo mềm như mây luôn đó.", "The kitty's fur is soft as a cloud."],
	],
	"moment_rabbit": [
		["moment_rabbit_1", "Mình chia cho bé thỏ nửa củ cà rốt nè.", "I'll share half a carrot with the bunny."],
		["moment_rabbit_2", "Bé thỏ gặm cà rốt nghe rộp rộp, dễ thương quá.", "The bunny is crunching the carrot, so cute."],
		["moment_rabbit_3", "Ăn từ từ thôi bé ơi, còn nhiều mà.", "Slowly, little one, there's plenty."],
	],
	"moment_bird": [
		["moment_bird_1", "Suỵt, mình ngắm bạn chim một lát nha.", "Shh, let's watch the bird for a while."],
		["moment_bird_2", "Bạn chim nghiêng đầu nhìn mình kìa.", "The bird is tilting its head at me."],
		["moment_bird_3", "Mình đứng yên thôi, để bạn chim khỏi sợ.", "I'll stay still so the bird isn't scared."],
	],
	"streak": [
		["streak_1", "Mấy hôm nay ngày nào cũng gặp bạn, vui ghê.", "We've met every day lately, I love it."],
		["streak_2", "Gặp bạn đều đặn thế này, mình thấy yên tâm lắm.", "Seeing you this often makes me feel so safe."],
		["streak_3", "Ngày nào bạn cũng ghé, nhà mình ấm hẳn.", "You visit every day, our home feels so warm."],
		["streak_4", "Mình đánh dấu từng ngày gặp bạn vào lịch đó.", "I mark every day we meet on my calendar."],
		["streak_5", "Có bạn ghé mỗi ngày là niềm vui nhỏ của mình.", "Your daily visit is my little joy."],
		["streak_6", "Mình chờ giờ bạn ghé mỗi ngày luôn á.", "I look forward to your visit every day."],
	],
}

static func pool(name: String) -> Array:
	return POOLS.get(name, [])

## No-repeat shuffle bags (wave 1 fix): every pool deals its rows in a shuffled order and never
## repeats a line until the whole pool was heard; the first line of a new round is never the last
## line of the previous one. Before this, callers without an rng (RoomLife._line) always got row 0.
static var _bags := {}
static var _rng := RandomNumberGenerator.new()

static func reset_bags(seed := 0) -> void:
	_bags.clear()
	_rng.seed = seed if seed != 0 else 0xA5A1

## Index into a pool of [n] entries from the shuffle bag [key].
static func deal(key: String, n: int, rng: RandomNumberGenerator = null) -> int:
	if n <= 1:
		return 0
	var r := rng if rng != null else _rng
	var bag: Dictionary = _bags.get(key, {})
	var order: Array = bag.get("order", [])
	var i := int(bag.get("i", 0))
	var last := int(bag.get("last", -1))
	if order.size() != n or i >= n:
		order = range(n)
		for k in range(n - 1, 0, -1):
			var j := r.randi_range(0, k)
			var tmp = order[k]
			order[k] = order[j]
			order[j] = tmp
		if int(order[0]) == last:
			var tmp2 = order[0]
			order[0] = order[1]
			order[1] = tmp2
		i = 0
	var idx := int(order[i])
	_bags[key] = {"order": order, "i": i + 1, "last": idx}
	return idx

## Picks a line row [id, vi, en] from a pool through its no-repeat bag (rng optional, tests).
static func pick(name: String, rng: RandomNumberGenerator = null) -> Array:
	var rows: Array = pool(name)
	if rows.is_empty():
		return []
	if not _bags.has(name) and rows.size() > 1:
		_bags[name] = {"order": voiced_first(rows, rng), "i": 0, "last": -1}
	return rows[deal(name, rows.size(), rng)]

## Round E: pools grew to 6+ lines, most new ones without an Ami clip. The first round of a pool
## deals its voiced lines first (shuffled among themselves), so the approved voice is still heard.
static func voiced_first(rows: Array, rng: RandomNumberGenerator = null) -> Array:
	var r := rng if rng != null else _rng
	var v: Array = []
	var u: Array = []
	for i in rows.size():
		(v if has_voice(str(rows[i][0])) else u).append(i)
	for arr in [v, u]:
		for k in range(arr.size() - 1, 0, -1):
			var j := r.randi_range(0, k)
			var tmp = arr[k]
			arr[k] = arr[j]
			arr[j] = tmp
	return v + u

## Same bag logic for plain string tables (AsaController LINES_VI / LINES_EN).
static func pick_text(key: String, opts: Array, rng: RandomNumberGenerator = null) -> String:
	if opts.is_empty():
		return ""
	return str(opts[deal("txt:" + key, opts.size(), rng)])

static func text(row: Array, english := false) -> String:
	if row.size() < 3:
		return ""
	return str(row[2] if english else row[1])

static func say(name: String, english := false, rng: RandomNumberGenerator = null) -> Dictionary:
	var row := pick(name, rng)
	if row.is_empty():
		return {}
	return {"id": str(row[0]), "text": text(row, english)}

static func voice_path(id: String) -> String:
	return VOICE_DIR + id + ".ogg"

static func has_voice(id: String) -> bool:
	return id != "" and ResourceLoader.exists(voice_path(id))

static func all_ids() -> Array:
	var out := []
	for k in POOLS:
		for row in POOLS[k]:
			out.append(str(row[0]))
	return out

## Pool for a newly placed furniture category (falls back to the generic pool).
static func new_item_pool(category: String) -> String:
	var k := "new_" + category.to_upper()
	return k if POOLS.has(k) else "new_item"
