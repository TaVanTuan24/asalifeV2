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
