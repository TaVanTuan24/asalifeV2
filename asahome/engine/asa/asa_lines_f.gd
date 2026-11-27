## Review round F: new line pools (Vietnamese first). AsaLinesCtx.pick falls back here.
class_name AsaLinesF
extends RefCounted

const POOLS := {
	"guest_puppy_in": [
		["f_pup_1", "Cún con ghé chơi nè! Đuôi vẫy tít luôn.", "The puppy's here! Its tail won't stop wagging."],
		["f_pup_2", "Ơ cún con, lại đây Asa xoa đầu nào.", "Oh puppy, come here for a head pat."],
	],
	"guest_hamster_in": [
		["f_ham_1", "Bé hamster lon ton tới rồi, má phồng ghê.", "The hamster scurried in, cheeks all puffy."],
		["f_ham_2", "Suỵt, bé hamster đang tìm hạt đó.", "Shh, the hamster is looking for seeds."],
	],
	"guest_squirrel_in": [
		["f_sq_1", "Bé sóc nhảy vào rồi nè, đuôi xù to ghê!", "The squirrel hopped in, what a fluffy tail!"],
		["f_sq_2", "Suỵt, bé sóc đang ôm hạt dẻ kìa.", "Shh, the squirrel is hugging an acorn."],
	],
	"tea_overfill": [
		["f_over_1", "Ối, tràn ra đĩa rồi! Thôi coi như trà mời luôn cái đĩa.", "Oops, it spilled! Guess the saucer gets tea too."],
		["f_over_2", "Đầy quá trời, Asa phải húp một ngụm trước nè.", "So full! Asa has to sip a bit first."],
		["f_over_3", "Trà tràn ly là trà nhiều tình cảm đó nha.", "An overflowing cup means extra love, right?"],
	],
	"guest_name_ask": [
		["f_name_1", "Bé %s mới tới nè! Mình đặt tên cho bé nha?", "A new little %s! Shall we give it a name?"],
	],
	"guest_named": [
		["f_named_1", "%s! Tên hay ghê, bé thích lắm đó.", "%s! What a lovely name, it likes it."],
		["f_named_2", "Từ nay gọi bé là %s nha.", "From now on it's %s."],
	],
	"treat": [
		["f_treat_1", "Một miếng bánh nhỏ cho bé nè, ăn từ từ nha.", "A tiny treat for you, eat slowly."],
		["f_treat_2", "Bé ăn ngon lành ghê, Asa vui lây.", "It's munching away, Asa is happy too."],
		["f_treat_3", "Ăn xong rồi ngủ một giấc cho khỏe nha.", "Have a nap after your snack."],
	],
	"sit_guest": [
		["f_sitg_1", "Asa ngồi cạnh bé một chút nha, yên bình ghê.", "Asa sits by the little guest a while, so peaceful."],
		["f_sitg_2", "Ngồi với bé thế này, Asa quên hết mệt.", "Sitting like this, Asa forgets being tired."],
	],
	"story_beat": [
		["f_beat_1", "Đoạn truyện này làm Asa muốn thử ngay nè.", "This part makes Asa want to try it right now."],
		["f_beat_2", "Giống trong truyện ghê, bạn thấy không?", "Just like in the story, see?"],
		["f_beat_3", "Asa diễn lại một chút cho bạn xem nha.", "Asa acts it out a little for you."],
	],
	"story_choice": [
		["f_choice_1", "Asa sẽ nhớ lựa chọn này của bạn đó.", "Asa will remember your choice."],
	],
	"note": [
		["f_note_1", "Asa để lại một mẩu giấy nhỏ cho bạn nè.", "Asa left you a little note."],
	],
}

static func pick(pool_name: String, rng: RandomNumberGenerator = null) -> Array:
	var rows: Array = POOLS.get(pool_name, [])
	if rows.is_empty():
		return AsaLinesG.pick(pool_name, rng)   # round G pools
	return rows[AsaLines.deal("f:" + pool_name, rows.size(), rng)]
