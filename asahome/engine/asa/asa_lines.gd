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
	],
	"new_PLANT": [
		["new_plant_1", "Cây xanh! Mình sẽ tưới mỗi sáng.", "A plant! I'll water it every morning."],
		["new_plant_2", "Màu lá này đúng gu mình luôn.", "This green is so my style."],
	],
	"new_SEATING": [
		["new_seat_1", "Chỗ ngồi mới, mình thử ngay nhé.", "A new seat, I'll try it right away."],
		["new_seat_2", "Ghế êm thế này đọc truyện là hết ý.", "Perfect seat for a long story."],
	],
	"new_LIGHT": [
		["new_light_1", "Đèn ấm quá, tối nay phòng sẽ đẹp lắm.", "Such warm light, tonight will be lovely."],
	],
	"new_STORAGE": [
		["new_storage_1", "Thêm chỗ cất sách rồi, vui ghê.", "More room for books, yay."],
	],
	"new_DECOR": [
		["new_decor_1", "Món này dễ thương quá trời.", "This is way too cute."],
	],
	"new_RUG": [
		["new_rug_1", "Thảm mềm ghê, mình muốn nằm lăn ra luôn.", "So soft, I want to roll around on it."],
	],
	"new_BED": [
		["new_bed_1", "Giường mới! Tối nay chắc ngủ ngon lắm.", "A new bed! I'll sleep so well tonight."],
	],
	"new_TABLE": [
		["new_table_1", "Có bàn rồi, đặt tách trà ở đây là xinh.", "A table! A teacup would look cute here."],
	],
	"new_ELECTRONICS": [
		["new_elec_1", "Ồ, đồ công nghệ. Bạn chỉ mình dùng nhé.", "Ooh, gadgets. Show me how it works?"],
	],
	"rain": [
		["rain_1", "Trời mưa rồi, ở trong nhà ấm thật.", "It's raining, so cozy inside."],
		["rain_2", "Mưa thế này hợp đọc truyện ghê.", "Perfect rain for reading."],
		["rain_3", "Mong là không có sấm… mình hơi sợ.", "Hope there's no thunder… I'm a bit scared."],
	],
	"morning": [
		["morning_1", "Chào buổi sáng! Hôm nay mình cùng cố gắng nhé.", "Good morning! Let's do our best today."],
		["morning_2", "Sáng rồi, pha trà thôi.", "Morning! Time for tea."],
	],
	"evening": [
		["evening_1", "Hôm nay bạn vất vả rồi.", "You worked hard today."],
		["evening_2", "Tối rồi, mình bật đèn cho ấm nha.", "It's evening, let me turn on the lamp."],
	],
	"tap_lamp_on": [["lamp_on_1", "Bật đèn lên, ấm hẳn.", "Lamp on, so warm."]],
	"tap_lamp_off": [["lamp_off_1", "Tắt đèn cho dịu mắt nhé.", "Lights off, easy on the eyes."]],
	"tap_radio_on": [["radio_on_1", "Nhạc nhẹ nào~", "A little music~"]],
	"tap_radio_off": [["radio_off_1", "Yên tĩnh một chút cũng hay.", "A bit of quiet is nice too."]],
	"tap_tv_on": [["tv_on_1", "Xem gì đây ta?", "What should we watch?"]],
	"tap_tv_off": [["tv_off_1", "Thôi, nghỉ mắt chút.", "Okay, eyes need a rest."]],
	"tap_tea": [["tea_1", "Trà còn nóng nè, thơm ghê.", "The tea is still warm, smells nice."]],
	"tap_plant": [
		["plant_1", "Cây xanh tươi quá.", "The plant looks happy."],
		["plant_2", "Mình nói chuyện với cây mỗi ngày đó.", "I talk to the plants every day."],
	],
	"tap_books": [["books_1", "Chồng truyện này mình đọc ba lần rồi.", "I've read this pile three times."]],
	"tap_teddy": [["teddy_1", "Gấu bông là bạn thân của mình.", "Teddy is my best buddy."]],
	"tap_bed": [["bed_1", "Giường êm lắm, nhưng chưa tới giờ ngủ.", "Comfy bed, but it's not bedtime yet."]],
	"life_done": [
		["life_done_1", "Bạn xong %d việc rồi! Mình tự hào về bạn.", "You finished %d things! I'm proud of you."],
		["life_done_2", "Hôm nay %d việc xong xuôi, giỏi quá.", "%d things done today, amazing."],
	],
	"welcome_back": [
		["welcome_back_1", "Bạn về rồi! Mình nhớ bạn lắm.", "You're back! I missed you."],
		["welcome_back_2", "Lâu rồi mới gặp, mình có quà cho bạn nè.", "Long time no see, I have a gift for you."],
	],
	"gift_box": [
		["gift_box_1", "Có hộp quà nè, mở thử đi!", "There's a gift box, open it!"],
	],
	"gift_open": [
		["gift_open_1", "Quà hôm nay đây, mong bạn thích.", "Here's today's gift, hope you like it."],
		["gift_open_2", "Tèn ten! Bất ngờ chưa.", "Ta-da! Surprise!"],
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
	],
	"greet_close": [
		["greet_close_1", "Bạn thân yêu về rồi! Mình nhớ bạn ghê.", "My dearest friend is back! I missed you."],
		["greet_close_2", "A, bạn thân của mình đây rồi.", "Ah, there's my best friend."],
	],
	"use_new": [
		["use_new_1", "Để mình thử liền nha!", "Let me try it right away!"],
	],
	"set_done": [
		["set_done_1", "Đủ bộ %s rồi! Phòng mình lung linh quá.", "The %s set is complete! The room is sparkling."],
	],
	"walk_out": [
		["walk_out_1", "Bạn xong việc rồi! Mình đi dạo một vòng nha.", "You finished something! I'll go for a little walk."],
	],
	"walk_back": [
		["walk_back_1", "Mình về rồi nè, có quà cho bạn!", "I'm back, I brought you something!"],
		["walk_back_2", "Đi dạo vui ghê, nhặt được món này cho bạn.", "Such a nice walk, I found this for you."],
	],
	"cook": [
		["cook_1", "Để mình chiên trứng cho bữa này nha!", "Let me fry an egg for this meal!"],
		["cook_2", "Thơm quá, sắp chín rồi nè.", "Smells so good, almost done."],
	],
	"mood_ask": [
		["mood_ask_1", "Hôm nay bạn thấy thế nào? Chọn giúp mình nha, bỏ qua cũng được.", "How are you feeling today? Pick one, or skip, that's fine too."],
	],
	"mood_happy": [
		["mood_happy_1", "Bạn vui là mình vui lây luôn á!", "If you're happy, I'm happy too!"],
	],
	"mood_ok": [
		["mood_ok_1", "Một ngày bình thường cũng dễ thương mà, mình ở đây nè.", "An ordinary day is nice too, I'm right here."],
	],
	"mood_tired": [
		["mood_tired_1", "Mệt rồi thì nghỉ chút nha, mình bật đèn ấm cho bạn.", "If you're tired, rest a bit, I'll turn on the warm lights."],
	],
	"mood_sad": [
		["mood_sad_1", "Mình ở đây với bạn nè, không cần nói gì cũng được.", "I'm here with you, you don't have to say anything."],
	],
	"mood_stressed": [
		["mood_stressed_1", "Hít thở sâu với mình nha, từ từ thôi.", "Take a deep breath with me, slowly."],
	],
	"visitor_cat": [
		["visitor_cat_1", "Ơ, bé mèo ghé vườn mình ngủ trưa kìa, nhẹ thôi nha.", "Oh, a kitty came to nap in our garden, let's be quiet."],
		["visitor_cat_2", "Bé mèo thích tấm thảm với ghế êm nhà mình đó.", "The kitty likes our rug and comfy seat."],
	],
	"visitor_rabbit": [
		["visitor_rabbit_1", "Có bé thỏ ghé ăn cỏ nè, chắc tại vườn mình nhiều cây.", "A bunny came to nibble the grass, it must like our plants."],
		["visitor_rabbit_2", "Bé thỏ dễ thương quá, bạn thân yêu nhìn kìa!", "The bunny is so cute, look, dear!"],
	],
	"visitor_bird": [
		["visitor_bird_1", "Ơ, có bạn chim ghé vườn mình kìa!", "Oh, a little bird is visiting our garden!"],
		["visitor_bird_2", "Suỵt, nhẹ thôi, bạn chim đang kiếm ăn đó.", "Shh, the little bird is looking for food."],
	],
	"streak": [
		["streak_1", "Mấy hôm nay ngày nào cũng gặp bạn, vui ghê.", "We've met every day lately, I love it."],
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
	return rows[deal(name, rows.size(), rng)]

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
