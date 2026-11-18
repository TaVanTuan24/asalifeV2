## Shared fixtures for the phase-1 slice tests / previews (shape of Kotlin AsaHomePresence.toJson()).
extends RefCounted

static func presence(gift_claimed := false, wish_done := false, welcome := false, today := "2026-11-18") -> Dictionary:
	return {
		"date": today,
		"gift": {"amount": 30 if gift_claimed else 0, "claimedToday": gift_claimed, "justClaimed": false, "rarity": "large"},
		"wishes": [
			{"id": "add_plant", "text": "Mình muốn có thêm một chậu cây xanh.", "textEn": "I'd love one more green plant.", "icon": "PLANT",
				"reward": 10, "done": wish_done, "justDone": false},
		],
		"bond": {"level": 3, "name": "Thân thiện", "nameEn": "Friendly", "points": 21, "nextAt": 30, "nextName": "Bạn thân",
			"nextUnlock": "Câu thoại mới", "nextUnlockEn": "New lines"},
		"streak": {"days": 4, "daysAway": 0, "welcomeBack": welcome, "welcomeAmount": 30 if welcome else 0},
		"lifeDoneToday": 3,
		"diary": [
			{"date": today, "lines": [
				{"vi": "Bạn ghé nhà thăm mình.", "en": "You came home to see me."},
				{"vi": "Bạn xong 3 việc trong ngày, mình tự hào lắm.", "en": "You finished 3 things today, I'm so proud."},
				{"vi": "Hộp quà hôm nay có 30 xu.", "en": "Today's gift box had 30 coins."},
			]},
			{"date": "2026-11-17", "lines": [
				{"vi": "Bạn ghé nhà thăm mình.", "en": "You came home to see me."},
				{"vi": "Điều ước thành sự thật: một chậu cây mới.", "en": "A wish came true: a new plant."},
			]},
		],
		"tasks": [
			{"id": "visit", "name": "Ghé nhà", "nameEn": "Visit", "reward": 10, "done": true, "justCompleted": false},
			{"id": "talk", "name": "Trò chuyện", "nameEn": "Talk", "reward": 10, "done": false, "justCompleted": false},
			{"id": "place", "name": "Đặt đồ", "nameEn": "Place", "reward": 15, "done": false, "justCompleted": false},
		],
		"affection": {"score": 50, "label": "Quen dần", "labelEn": "Getting close"},
		"achievements": [],
		"projects": [],
		"coinsGranted": 0,
	}

## host.presence after OPEN_GIFT (Kotlin: openGift -> presenceMessage with coins).
static func gift_opened(amount := 30, rarity := "large", coins := 1280) -> Dictionary:
	var p := presence(true)
	p["gift"] = {"amount": amount, "claimedToday": true, "justClaimed": true, "rarity": rarity}
	p["coins"] = coins
	p["coinsGranted"] = amount
	return p

## Phase 2 fields (Kotlin AsaHomePresence.toJson(): walk, sets, album, featured).
static func p2(walk_state := "none", minutes := 0, just_back := false, reading_done := false, today := "2026-11-18") -> Dictionary:
	var p := presence(true, false, false, today)
	p["walk"] = {"state": walk_state, "minutesLeft": minutes, "reward": 15, "justBack": just_back,
		"souvenir": {"id": "maple_leaf", "name": "một chiếc lá phong đỏ", "nameEn": "a red maple leaf", "icon": "leaf"}}
	p["sets"] = [
		{"id": "living", "name": "Phòng khách xinh", "nameEn": "Cosy living room", "effect": "fairy_pink", "owned": 3, "total": 5, "done": false, "justDone": false, "reward": 40,
			"items": [{"id": "sofa_pink", "name": "Sofa hồng", "owned": true}, {"id": "table_coffee_wood", "name": "Bàn trà gỗ", "owned": true},
				{"id": "rug_round_pink", "name": "Thảm tròn hồng", "owned": true}, {"id": "tv_modern", "name": "TV", "owned": false}, {"id": "radio_retro", "name": "Radio cổ", "owned": false}]},
		{"id": "reading", "name": "Góc đọc sách", "nameEn": "Reading nook", "effect": "fairy_warm", "owned": 4 if reading_done else 2, "total": 4, "done": reading_done, "justDone": reading_done, "reward": 40,
			"items": [{"id": "armchair_peach", "name": "Ghế bành đào", "owned": reading_done}, {"id": "bookshelf_open", "name": "Kệ sách", "owned": true},
				{"id": "books_stack", "name": "Chồng sách", "owned": reading_done}, {"id": "lamp_round_floor", "name": "Đèn cây tròn", "owned": true}]},
	]
	var album: Array = []
	for row in [["first_day", "Ngày đầu về nhà", "home", "2026-11-10"], ["first_gift", "Hộp quà đầu tiên", "gift", "2026-11-11"],
			["first_wish", "Điều ước đầu tiên", "star", ""], ["first_walk", "Lần đầu đi dạo", "leaf", today if just_back else ""],
			["week_together", "Một tuần bên nhau", "heart", ""], ["welcome_back", "Ngày bạn trở về", "heart", ""],
			["bond_3", "Thành bạn thân thiện", "heart", "2026-11-16"], ["bond_5", "Tri kỷ", "heart", ""], ["bond_7", "Mãi bên nhau", "heart", ""],
			["set_living", "Đủ bộ Phòng khách xinh", "box", ""], ["set_reading", "Đủ bộ Góc đọc sách", "box", today if reading_done else ""],
			["set_kitchen", "Đủ bộ Bếp ấm", "box", ""], ["set_dreamy", "Đủ bộ Phòng ngủ mộng mơ", "box", ""], ["set_work", "Đủ bộ Góc làm việc", "box", ""]]:
		var a := {"id": row[0], "title": row[1], "titleEn": row[1], "hint": "Một bí mật nhỏ", "hintEn": "A little secret", "icon": row[2]}
		if row[3] != "":
			a["date"] = row[3]
		album.append(a)
	p["album"] = album
	p["featured"] = ["armchair_peach", "books_stack", "tv_modern", "plant_potted"]
	p["coinsGranted"] = (15 if just_back else 0) + (40 if reading_done else 0)
	return p
