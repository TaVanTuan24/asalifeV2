## Review round G: line pools for the new guests' moments and treats, the skill tiers, the
## Christmas chain, New Year / Mid-Autumn and the story-choice echo. AsaLinesF.pick falls back here.
class_name AsaLinesG
extends RefCounted

const POOLS := {
	# GAME 2: in-room moments with Asa (the first three have moment_cat / _rabbit / _bird)
	"moment_puppy": [
		["g_mpup_1", "Bắt nè cún ơi! Ném nhẹ thôi nha.", "Catch, puppy! A gentle throw."],
		["g_mpup_2", "Cún con tha bóng về rồi, giỏi ghê!", "The puppy brought the ball back, good job!"],
		["g_mpup_3", "Thêm một lần nữa nha, lần này xa hơn chút.", "One more time, a bit further."],
	],
	"moment_hamster": [
		["g_mham_1", "Một hạt hướng dương cho bé nè, cầm chắc nha.", "A sunflower seed for you, hold it tight."],
		["g_mham_2", "Bé nhét hạt vào má rồi, má phồng như bánh bao.", "Into the cheek it goes, puffy as a bun."],
		["g_mham_3", "Ăn từ từ thôi, Asa còn để dành nhiều lắm.", "Slowly, Asa saved plenty more."],
	],
	"moment_squirrel": [
		["g_msq_1", "Bé sóc giấu hạt dẻ vào chậu cây kìa, suỵt.", "The squirrel is hiding an acorn in the pot, shh."],
		["g_msq_2", "Asa giả vờ không thấy chỗ bé giấu đâu nha.", "Asa will pretend not to see the hiding spot."],
		["g_msq_3", "Mai bé quay lại tìm hạt dẻ là vui lắm đó.", "Tomorrow it'll come back for the acorn, such fun."],
	],
	# GAME 2: each species its own treat (replaces the cookie for all)
	"treat_cat": [
		["g_tcat_1", "Một miếng cá nhỏ cho bé mèo nè, ăn từ từ nha.", "A little piece of fish for the kitty, slowly now."],
		["g_tcat_2", "Bé mèo liếm mép rồi, chắc ngon lắm.", "The kitty is licking its lips, must be tasty."],
	],
	"treat_rabbit": [
		["g_trab_1", "Một khoanh cà rốt cho bé thỏ nè.", "A slice of carrot for the bunny."],
		["g_trab_2", "Rộp rộp, bé thỏ gặm ngon lành ghê.", "Crunch crunch, the bunny loves it."],
	],
	"treat_bird": [
		["g_tbird_1", "Vài hạt kê cho bạn chim nè.", "A few millet seeds for the bird."],
		["g_tbird_2", "Bạn chim mổ lách tách, nghe vui tai ghê.", "Peck peck, such a cheerful sound."],
	],
	"treat_puppy": [
		["g_tpup_1", "Một cục xương gặm cho cún con nè.", "A chew bone for the puppy."],
		["g_tpup_2", "Cún con vẫy đuôi tít mù luôn, thích quá trời.", "The puppy's tail is a blur, it loves it."],
	],
	"treat_hamster": [
		["g_tham_1", "Hạt hướng dương nè, nhét má đi bé.", "Sunflower seeds, fill those cheeks."],
		["g_tham_2", "Bé hamster ôm hạt bằng hai tay, dễ thương xỉu.", "Holding the seed with both paws, too cute."],
	],
	"treat_squirrel": [
		["g_tsq_1", "Một hạt dẻ to cho bé sóc nè.", "A big acorn for the squirrel."],
		["g_tsq_2", "Bé sóc ôm hạt dẻ chạy đi giấu liền.", "Off it runs to hide the acorn."],
	],
	# GAME 3: three visible skill tiers (tốt / rất tốt / hoàn hảo)
	"skill_good": [
		["g_sk_good_1", "Tốt lắm! Lần sau mình làm tròn hơn nha.", "Good! Next time even smoother."],
		["g_sk_good_2", "Được rồi nè, cũng ngon đó.", "There we go, not bad at all."],
	],
	"skill_great": [
		["g_sk_great_1", "Rất tốt! Tay bạn khéo ghê.", "Great! You have skilful hands."],
		["g_sk_great_2", "Gần hoàn hảo luôn đó, Asa phục bạn.", "Almost perfect, Asa is impressed."],
	],
	"skill_perfect": [
		["g_sk_perf_1", "Hoàn hảo! Chuẩn từng nhịp luôn.", "Perfect! Right on every beat."],
		["g_sk_perf_2", "Trời ơi hoàn hảo, Asa muốn nhảy cẫng lên nè!", "Perfect! Asa wants to jump for joy!"],
	],
	# GAME 5: Christmas chain, New Year, Mid-Autumn
	"xmas_ornament": [
		["g_xo_1", "Hôm nay treo thêm một quả châu đỏ nè.", "One more red bauble today."],
		["g_xo_2", "Một ngôi sao giấy nhỏ lên cành thông nha.", "A little paper star on the branch."],
		["g_xo_3", "Thêm một chiếc chuông bạc, leng keng ghê.", "A silver bell, jingle jingle."],
	],
	"xmas_star": [
		["g_xs_1", "Ngôi sao trên đỉnh rồi! Cây thông của mình đẹp nhất xóm.", "The star is on top! Our tree is the prettiest."],
	],
	"newyear": [
		["g_ny_1", "Chúc mừng năm mới! Năm nay mình cùng nhau nha.", "Happy New Year! Together again this year."],
	],
	"midautumn": [
		["g_ma_1", "Trăng rằm tròn ghê, mình ngắm trăng nha.", "The full moon is so round, let's watch it."],
	],
	# art p8_v3: the shy reaction (a compliment, a guest's first name, the end of a hug, a bond level)
	"complimented": [
		["g_cp_1", "Ơ... bạn nói vậy Asa ngại lắm đó.", "Oh... you're making me blush."],
		["g_cp_2", "Hihi, cảm ơn bạn nha. Asa vui ghê.", "Hehe, thank you. That makes me so happy."],
		["g_cp_3", "Bạn khen hoài Asa đỏ mặt mất.", "Keep saying that and I'll turn red."],
		["g_cp_4", "Thật hả? Vậy mai Asa cũng cố nha.", "Really? Then I'll do my best tomorrow too."],
	],
	"shy_name": [
		["g_sn_1", "Tên %s dễ thương ghê, Asa ngại thay bạn ấy luôn.", "%s is such a cute name, I'm blushing for them."],
	],
	"shy_hug": [
		["g_sh_1", "Ôm xong rồi... Asa hơi ngại xíu.", "That was a nice hug... I'm a little shy now."],
	],
	# GAME 4: next week's greeting remembers the pick
	"story_recall": [
		["g_sr_1", "Asa vẫn nhớ lựa chọn của bạn trong truyện tuần trước đó.", "Asa still remembers your pick in last week's story."],
	],
}

static func pick(pool_name: String, rng: RandomNumberGenerator = null) -> Array:
	var rows: Array = POOLS.get(pool_name, [])
	if rows.is_empty():
		return []
	return rows[AsaLines.deal("g:" + pool_name, rows.size(), rng)]
