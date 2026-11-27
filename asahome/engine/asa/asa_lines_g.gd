## Review round G: line pools for the new guests' moments and treats, the skill tiers, the
## Christmas chain, New Year / Mid-Autumn and the story-choice echo. AsaLinesF.pick falls back here.
class_name AsaLinesG
extends RefCounted

const POOLS := {
	# Round H GAME 5: the moment variants unlocked at 3 / 10 / 25 visits (v1, v2; v0 is the old one)
	"moment_cat_v1": [
		["h_mcat1_1", "Bé mèo cuộn tròn ngủ cạnh Asa rồi. Mình ngồi im thêm chút nha.", "The kitty curled up asleep by Asa. Let's sit still a bit."],
		["h_mcat1_2", "Nghe tiếng rừ rừ đều đều, Asa cũng buồn ngủ theo.", "That steady purring makes Asa sleepy too."],
	],
	"moment_cat_v2": [
		["h_mcat2_1", "Bé mèo vồ trái banh hụt rồi, lại làm như không có gì.", "The kitty missed the ball and acts like nothing happened."],
		["h_mcat2_2", "Lần này bắt trúng banh! Bé mèo vểnh đuôi đi một vòng khoe.", "Got the ball this time! The kitty parades its tail up."],
	],
	"moment_rabbit_v1": [
		["h_mrab1_1", "Bé thỏ nhảy vòng quanh Asa ba vòng liền, vui quá trời.", "The bunny hops around Asa three times, so happy."],
		["h_mrab1_2", "Hai tai bé thỏ cụp xuống, là bé đang thấy yên tâm đó.", "The bunny's ears lie back: it feels safe."],
	],
	"moment_rabbit_v2": [
		["h_mrab2_1", "Bé thỏ gối đầu lên dép của Asa luôn rồi kìa.", "The bunny is resting its head on Asa's slipper."],
		["h_mrab2_2", "Asa vuốt nhẹ lưng bé, bé nhắm mắt lim dim.", "Asa strokes its back and it half-closes its eyes."],
	],
	"moment_bird_v1": [
		["h_mbrd1_1", "Bạn chim đậu lên bậu cửa, nghiêng đầu nhìn Asa.", "The bird lands on the sill and tilts its head at Asa."],
		["h_mbrd1_2", "Asa huýt sáo một câu, bạn chim hót đáp lại liền.", "Asa whistles a line and the bird answers right away."],
	],
	"moment_bird_v2": [
		["h_mbrd2_1", "Bạn chim ríu rít một tràng, như kể chuyện cho Asa nghe.", "The bird chirps away, like it is telling Asa a story."],
		["h_mbrd2_2", "Hôm nay bạn chim hót bài mới, Asa chưa nghe bao giờ.", "Today the bird sings a new song Asa has never heard."],
	],
	"moment_puppy_v1": [
		["h_mpup1_1", "Cún con lăn ra cho Asa gãi bụng nè.", "The puppy rolls over for a belly rub."],
		["h_mpup1_2", "Đuôi vẫy nhanh quá, chắc vui lắm ha.", "That tail is wagging so fast, it must be happy."],
	],
	"moment_puppy_v2": [
		["h_mpup2_1", "Cún con giấu bóng sau lưng, đợi Asa đi tìm.", "The puppy hides the ball behind it, waiting for Asa."],
		["h_mpup2_2", "Tìm thấy rồi! Cún con sủa một tiếng mừng rỡ.", "Found it! The puppy gives one happy bark."],
	],
	"moment_hamster_v1": [
		["h_mham1_1", "Bé hamster chạy vòng vòng quanh Asa, như đang đua vậy.", "The hamster runs circles around Asa like it's in a race."],
		["h_mham1_2", "Chạy xong bé ngồi rửa mặt, chăm chút ghê.", "After the run it washes its face, so neat."],
	],
	"moment_hamster_v2": [
		["h_mham2_1", "Bé hamster leo lên tay Asa, ấm ấm nhỏ xíu.", "The hamster climbs onto Asa's hand, tiny and warm."],
		["h_mham2_2", "Bé ngửi ngửi ngón tay Asa rồi ngồi luôn đó.", "It sniffs Asa's finger and just sits there."],
	],
	"moment_squirrel_v1": [
		["h_msq1_1", "Bé sóc quay lại đào đúng chậu hôm qua, nhớ giỏi thiệt.", "The squirrel digs in yesterday's pot, what a memory."],
		["h_msq1_2", "Bé ôm hạt dẻ bằng hai tay, nhìn Asa như cảm ơn.", "It hugs the acorn in both paws, like a thank-you."],
	],
	"moment_squirrel_v2": [
		["h_msq2_1", "Bé sóc để lại một hạt dẻ trước cửa cho Asa nè.", "The squirrel left an acorn at the door for Asa."],
		["h_msq2_2", "Asa cất hạt dẻ lên kệ, coi như quà của bạn nhỏ.", "Asa puts the acorn on the shelf, a little friend's gift."],
	],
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
