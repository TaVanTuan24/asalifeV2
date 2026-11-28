## P1 slice companion layer: the gift box card (R1), Asa's wishes card (C1), the diary book (A4)
## and the friendship / streak / welcome-back reactions (P1, R2). Kotlin owns every number; this
## node only shows `presence` and asks for `event.ui OPEN_GIFT`. Asa's reactions go through
## AsaController.say_pool so the prewritten lines and the (future) Ami voice clips stay in one place.
class_name RoomCompanion
extends CanvasLayer

signal open_gift()

const LINE_GAP := 3.4
const RARITY_VI := {"small": "Quà nhỏ xinh", "medium": "Quà dễ thương", "large": "Quà lớn!", "jackpot": "Quà đặc biệt!!"}
const RARITY_EN := {"small": "A little gift", "medium": "A sweet gift", "large": "A big gift!", "jackpot": "A special gift!!"}
const T_VI := {"gift_title": "Quà hôm nay", "gift_ready": "Asa để dành cho bạn một hộp quà.", "gift_open": "Mở quà",
	"gift_opening": "Đang mở…", "gift_done": "Hôm nay bạn đã mở quà rồi: +%d xu.\nMai ghé nhà nhé, lại có quà mới.", "close": "Đóng",
	"wish_title": "Asa mong…", "wish_hint": "Mỗi ngày Asa mong một điều nhỏ. Làm cùng Asa là thành sự thật, không có hạn chót.",
	"wish_done": "Đã thành sự thật", "reward": "+%d xu",
	"bond": "Thân thiết: %s", "bond_next": "Còn %d điểm tới %s", "bond_unlock": "Mốc kế mở: %s", "bond_max": "Hai bạn đã thân nhất rồi.",
	"diary_title": "Sổ tay của Asa", "diary_title_7": "Sổ tay của Asa", "diary_empty": "Chào Asa một câu để mở trang đầu tiên.", "diary_cta": "Ghé chào Asa",
	"settings_title": "Cài đặt nhà Asa", "set_invites": "Lời mời ghé nhà", "set_bgm": "Nhạc nền trong phòng", "set_note": "Tối đa 2 lời mời mỗi ngày, không gửi từ 22 giờ đến 8 giờ.", "set_blocked": "Máy đang chặn thông báo của AsaLife. Bật lại để nhận lời mời.", "set_open": "Mở cài đặt", "set_storage": "Asa chưa đọc được sổ lưu trên máy. Asa sẽ tự thử lại, đồ của bạn vẫn còn nguyên.",
	"return_title": "Hôm nay Asa đã…", "return_ok": "Ghé chơi thôi", "pages_title": "Trang bí mật", "season": "Mùa thân thiết %d", "season_next": "Còn %d điểm tới mùa %d",
	"lures_title": "Cách mời khách", "lure_met": "Đã đủ", "souvenirs_title": "Quà lưu niệm của khách", "guest_row": "%s · đã ghé %d/%d lần · lần %d có quà", "guest_row_done": "%s · đã ghé %d lần", "lure_visits": "%d lần ghé", "lure_next": "quà ở lần %d", "lure_kind": {"cat": "Bé mèo", "rabbit": "Bé thỏ", "bird": "Bạn chim"}, "today": "Hôm nay", "yesterday": "Hôm qua",
	"weekday": ["Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật"],
	"mood_q": "Hôm nay bạn thấy thế nào?", "mood_later": "Để sau", "mood_hint": "Chỉ lưu trên máy, không chấm điểm. Bỏ qua cũng được nha.", "mood_happy": "Vui", "mood_ok": "Bình thường", "mood_tired": "Mệt", "mood_sad": "Buồn", "mood_stressed": "Căng thẳng", "tab_diary": "Nhật ký", "tab_album": "Album", "tab_sets": "Bộ đồ", "album_title": "Album ký ức", "album_count": "Đã có %d/%d khoảnh khắc", "photo_btn": "Chụp ảnh", "photos_count": "Ảnh đã chụp: %d (lưu trong app)", "guests_title": "Khách ghé chơi", "guest_bird": "Bạn chim", "guest_cat": "Bé mèo", "guest_rabbit": "Bé thỏ", "guests_hint": "Mèo thích thảm và ghế êm, thỏ thích từ 3 chậu cây, chim ghé ban ngày khi trời tạnh, cún cần thảm chùi chân và ghế dài, hamster thích kệ sách có sách lúc chiều tối, sóc cần cửa sổ và 2 chậu cây.",
	"sets_title": "Bộ đồ theo chủ đề", "set_done": "Đã đủ bộ", "set_missing": "Còn thiếu: %s", "sets_hint": "Đủ bộ được +%d xu và đèn dây trong phòng.",
	"walk_title": "Asa đi dạo về", "walk_body": "Asa mang về %s cho bạn.", "walk_away": "Asa đi dạo · khoảng %d phút nữa về", "today_pick": "Hôm nay"}
const T_EN := {"gift_title": "Today's gift", "gift_ready": "Asa saved a gift box for you.", "gift_open": "Open",
	"gift_opening": "Opening…", "gift_done": "You opened today's gift: +%d coins.\nCome back tomorrow for a new one.", "close": "Close",
	"wish_title": "Asa wishes…", "wish_hint": "Each day Asa wishes for one small thing. Do it together, no deadline.",
	"wish_done": "Came true", "reward": "+%d coins",
	"bond": "Friendship: %s", "bond_next": "%d points to %s", "bond_unlock": "Next unlock: %s", "bond_max": "You two are as close as can be.",
	"diary_title": "Asa's notebook", "diary_title_7": "Asa's notebook", "diary_empty": "Say hi to Asa to start the first page.", "diary_cta": "Say hi to Asa",
	"settings_title": "Asa's home settings", "set_invites": "Visit invites", "set_bgm": "Room music", "set_note": "At most 2 a day, never between 22:00 and 08:00.", "set_blocked": "Your phone blocks AsaLife notifications. Turn them on to get invites.", "set_open": "Open settings", "set_storage": "Asa couldn't read her saved notebook. She will try again; your things are safe.",
	"return_title": "Today Asa…", "return_ok": "Let's visit", "pages_title": "Secret pages", "season": "Friendship season %d", "season_next": "%d points to season %d",
	"lures_title": "How to invite guests", "lure_met": "Ready", "souvenirs_title": "Guest souvenirs", "guest_row": "%s · visited %d/%d · gift at visit %d", "guest_row_done": "%s · visited %d times", "lure_visits": "%d visits", "lure_next": "gift at visit %d", "lure_kind": {"cat": "Kitty", "rabbit": "Bunny", "bird": "Little bird"}, "today": "Today", "yesterday": "Yesterday",
	"weekday": ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"],
	"mood_q": "How are you feeling today?", "mood_later": "Later", "mood_hint": "Saved on this device only, no score. Skipping is fine.", "mood_happy": "Happy", "mood_ok": "Okay", "mood_tired": "Tired", "mood_sad": "Sad", "mood_stressed": "Stressed", "tab_diary": "Diary", "tab_album": "Album", "tab_sets": "Sets", "album_title": "Memory album", "album_count": "%d/%d moments", "photo_btn": "Take a photo", "photos_count": "Your photos: %d (saved in the app)", "guests_title": "Garden guests", "guest_bird": "Little bird", "guest_cat": "Kitty", "guest_rabbit": "Bunny", "guests_hint": "Cats like a rug and a comfy seat, bunnies like 3+ plants, birds come by day when it is dry, puppies need a doormat and a bench, hamsters like a bookshelf with books in the evening, squirrels need a window and 2 plants.",
	"sets_title": "Themed sets", "set_done": "Complete", "set_missing": "Missing: %s", "sets_hint": "A full set gives +%d coins and fairy lights in the room.",
	"walk_title": "Asa is back from her walk", "walk_body": "Asa brought you %s.", "walk_away": "Asa is out for a walk · back in about %d min", "today_pick": "Today"}

var main
var english := false
var reduced_motion := false
var presence := {}
var mode := ""                     # "", gift, wish, diary
var diary_page := 0                # 0 = newest day
var dimmer: ColorRect
var card: PanelContainer
var title_label: Label
var body: VBoxContainer
var footer: HBoxContainer
var body_scroll: ScrollContainer
var tabs_bar: HBoxContainer        # review r3: book tabs sit above the scroll, never scroll away
var scroll_fade: Control           # review r3: soft fade at the bottom while more is below
var reread_id := ""                # review r3: a finished story opened again from Sưu tập
const PLUM := Color(0.55, 0.42, 0.62)
const CARD_BG := Color(1, 0.97, 0.93, 0.98)
var btn_close: Button
var btn_action: Button
var btn_prev: Button
var btn_next: Button
var gift_art: GiftBoxArt
var reveal_label: Label
var _queue: Array = []             # [pool, fmt] lines waiting for Asa
var _line_t := 0.0
var _said := {}                    # once-per-session reactions
var _opening := false
var last_reveal := {}              # tests: {amount, rarity}
var _place_again := false
var last_used := ""                # placement Asa went to after a wish came true (tests)
var coin_flights := 0
const BOOK_MODES := ["diary", "album", "sets", "story", "collect"]
## Wave 2 texts (Vietnamese first, no dashes).
const W2_VI := {"tab_story": "Truyện", "tab_collect": "Sưu tập", "story_title": "Truyện tuần: %s", "story_progress": "Đã đọc %d/%d chương. Đọc hết được +%d xu và một món trưng bày.",
	"story_read": "Đọc chương tiếp", "story_locked": "Chăm sóc Asa hoặc làm một việc nhỏ để mở chương tiếp (tối đa %d chương mỗi ngày).",
	"story_day_full": "Hôm nay đã đọc đủ %d chương rồi. Mai mình đọc tiếp nha.", "story_progress_paid": "Đã đọc %d/%d chương. Xu truyện tuần này bạn nhận rồi, cứ đọc cho vui nha.",
	"finale_title": "Vừa đọc xong: %s", "reread_title": "Truyện đã đọc", "reread_none": "Đọc hết một truyện, truyện sẽ nằm ở đây để đọc lại.", "reread_back": "‹ Sưu tập", "story_done": "Đã đọc hết truyện tuần này. Tuần sau có truyện mới nha.",
	"tasks_today": "Việc hôm nay", "collect_title": "Sổ sưu tập", "shelf": "Kệ kỷ niệm", "shelf_empty": "Chưa có món nào. Kỷ niệm đầu tiên sẽ nằm ở đây.",
	"keepsakes": "Kỷ niệm %d/%d", "goals": "Mục tiêu thân thiết %d/%d", "memory": "Sổ kỷ niệm tháng %s", "memory_line": "%d ngày ghé, %d lần chăm sóc, %d ảnh, %d lần khách ghé, %d truyện",
	"memory_open": "Mở sổ", "keepsake_date": "Có từ %s", "memory_none": "Sổ kỷ niệm sẽ có trang đầu tiên sau vài ngày bên Asa.", "placeholder": "(hình tạm)"}
const W2_EN := {"tab_story": "Story", "tab_collect": "Collection", "story_title": "Weekly story: %s", "story_progress": "%d/%d chapters read. Finish it for +%d coins and a display item.",
	"story_read": "Read next chapter", "story_locked": "Care for Asa or finish a small task to open the next chapter (%d chapters a day at most).",
	"story_day_full": "You read %d chapters today. More tomorrow.", "story_progress_paid": "%d/%d chapters read. This week's story coins are already yours, read for fun.",
	"finale_title": "Just finished: %s", "reread_title": "Stories read", "reread_none": "Finish a story and it will wait here to be read again.", "reread_back": "‹ Collection", "story_done": "You finished this week's story. A new one comes next week.",
	"tasks_today": "Today", "collect_title": "Collection book", "shelf": "Keepsake shelf", "shelf_empty": "Nothing yet. Your first keepsake will sit here.",
	"keepsakes": "Keepsakes %d/%d", "goals": "Friendship goals %d/%d", "memory": "Memory book %s", "memory_line": "%d visits, %d care moments, %d photos, %d guests, %d stories",
	"memory_open": "Open", "keepsake_date": "Since %s", "memory_none": "The memory book gets its first page after a few days with Asa.", "placeholder": "(placeholder)"}
## New art is not drawn here: keepsake icons are simple placeholders until Asa Asset art is approved.
const ART_PLACEHOLDER := true
var life := {}
const ALBUM_DIR := "user://album/"
var album_dir := ALBUM_DIR        # tests point this at a scratch folder
var walk_left_s := -1.0            # seconds until Asa should be back (Kotlin decides; we only ask)
var walk_checks := 0
var _walk_check_t := 0.0
var _walk_card_t := -1.0
var _walk_fly := 0
var photos_taken: Array = []
var _photo_queue: Array = []
var _photo_t := 0.0
const MOODS := ["happy", "ok", "tired", "sad", "stressed"]
const COZY_MOODS := ["tired", "sad", "stressed"]
const MOOD_PATH := "user://mood.json"
var mood_path := MOOD_PATH         # A5: {date: mood}, last 14 days, on device only
var mood_strip: PanelContainer      # A5: small chooser shown when you tap Asa (once a day)
var mood_offer := DisplayServer.get_name() != "headless"   # headless suites keep the old tap behaviour unless they opt in
var _strip_t := 0.0
const STRIP_TIME := 14.0
var _guest_shots: Array = []       # [id, node] first visit of a garden guest, photographed once

func _w2() -> Dictionary:
	return W2_EN if english else W2_VI

func apply_life(l: Dictionary) -> void:
	life = l

func _home_life():
	return main.home_life if main != null and main.get("home_life") != null else null

func _t() -> Dictionary:
	return T_EN if english else T_VI

func _ready() -> void:
	layer = 16
	var root := Control.new()
	root.name = "CompanionRoot"
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(root)
	dimmer = ColorRect.new()
	dimmer.name = "Dimmer"
	dimmer.color = Color(0.22, 0.12, 0.22, 0.28)
	dimmer.set_anchors_preset(Control.PRESET_FULL_RECT)
	dimmer.mouse_filter = Control.MOUSE_FILTER_STOP
	dimmer.visible = false
	dimmer.gui_input.connect(func(ev):
		if ev is InputEventMouseButton and ev.pressed and not _opening:
			close())
	root.add_child(dimmer)
	card = PanelContainer.new()
	card.name = "CompanionCard"
	card.visible = false
	card.mouse_filter = Control.MOUSE_FILTER_STOP
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 0.97, 0.93, 0.98)
	sb.set_corner_radius_all(26)
	sb.border_color = Color(0.55, 0.42, 0.62, 0.6)
	sb.set_border_width_all(3)
	for side in ["left", "right"]:
		sb.set("content_margin_" + side, 26)
	sb.content_margin_top = 18
	sb.content_margin_bottom = 18
	sb.shadow_color = Color(0.3, 0.15, 0.3, 0.2)
	sb.shadow_size = 10
	card.add_theme_stylebox_override("panel", sb)
	root.add_child(card)
	var col := VBoxContainer.new()
	col.add_theme_constant_override("separation", 12)
	card.add_child(col)
	title_label = _label(28)
	title_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	col.add_child(title_label)
	tabs_bar = HBoxContainer.new()
	tabs_bar.name = "Tabs"
	tabs_bar.alignment = BoxContainer.ALIGNMENT_CENTER
	tabs_bar.add_theme_constant_override("separation", 8)
	tabs_bar.visible = false
	col.add_child(tabs_bar)
	body = VBoxContainer.new()
	body.name = "Body"
	body.add_theme_constant_override("separation", 10)
	# review round M UX 7: the body fills the card's width, so centred headers / grids are centred
	# in the card (it shrank to its widest row and sat left of the card's middle)
	body.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	# review r2: wider dialogs can get tall on phones; the body scrolls instead of leaving the screen
	body_scroll = ScrollContainer.new()
	body_scroll.name = "BodyScroll"
	body_scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	body_scroll.add_child(body)
	col.add_child(body_scroll)
	_style_scrollbar(body_scroll)
	scroll_fade = Control.new()
	scroll_fade.name = "ScrollFade"
	scroll_fade.mouse_filter = Control.MOUSE_FILTER_IGNORE
	scroll_fade.visible = false
	scroll_fade.draw.connect(func():
		var h := scroll_fade.size.y
		var bands := 12
		for i in bands:
			var a := float(i + 1) / float(bands)
			scroll_fade.draw_rect(Rect2(0, h * float(i) / float(bands), scroll_fade.size.x, h / float(bands) + 1.0), Color(CARD_BG, a * a * 0.95)))
	body_scroll.add_child(scroll_fade, false, Node.INTERNAL_MODE_BACK)
	body_scroll.get_v_scroll_bar().value_changed.connect(func(_v): _update_fade())
	body_scroll.resized.connect(_update_fade)
	footer = HBoxContainer.new()
	footer.alignment = BoxContainer.ALIGNMENT_CENTER
	footer.add_theme_constant_override("separation", 12)
	col.add_child(footer)
	btn_prev = _button("‹", 64)
	btn_prev.name = "Prev"
	btn_prev.pressed.connect(func(): _turn(1))
	btn_action = _button("", 200)
	btn_action.name = "Action"
	btn_action.pressed.connect(_on_action)
	btn_close = _button("", 150)
	btn_close.name = "Close"
	btn_close.pressed.connect(close)
	btn_next = _button("›", 64)
	btn_next.name = "Next"
	btn_next.pressed.connect(func(): _turn(-1))
	for b in [btn_prev, btn_action, btn_close, btn_next]:
		footer.add_child(b)
	mood_strip = PanelContainer.new()
	mood_strip.name = "MoodStrip"
	mood_strip.visible = false
	mood_strip.mouse_filter = Control.MOUSE_FILTER_STOP
	var msb := StyleBoxFlat.new()
	msb.bg_color = Color(1, 0.97, 0.93, 0.97)
	msb.set_corner_radius_all(22)
	msb.border_color = Color(0.55, 0.42, 0.62, 0.5)
	msb.set_border_width_all(2)
	for side in ["left", "right"]:
		msb.set("content_margin_" + side, 16)
	for side in ["top", "bottom"]:
		msb.set("content_margin_" + side, 10)
	mood_strip.add_theme_stylebox_override("panel", msb)
	root.add_child(mood_strip)
	var tail := Control.new()
	tail.name = "MoodTail"
	tail.mouse_filter = Control.MOUSE_FILTER_IGNORE
	tail.custom_minimum_size = Vector2(24, 16)
	tail.size = Vector2(24, 16)
	tail.visible = false
	tail.draw.connect(func():
		tail.draw_colored_polygon(PackedVector2Array([Vector2(0, 0), Vector2(24, 0), Vector2(12, 16)]), msb.bg_color)
		tail.draw_polyline(PackedVector2Array([Vector2(0, 1), Vector2(12, 16), Vector2(24, 1)]), msb.border_color, maxf(1.0, ScreenLayout.dp(1.5)), true))
	root.add_child(tail)

func setup(p_main) -> void:
	main = p_main

func set_locale(loc: String) -> void:
	english = loc.begins_with("en")

func is_open() -> bool:
	return card != null and card.visible

func _ctl():
	if main == null or main.room == null:
		return null
	return main.room.asa_layer.get_node_or_null("AsaController")

# ---------------------------------------------------------------- presence

## `first` is true for the presence inside scene.load (a fresh visit); later host.presence updates
## carry the just-* flags for things that happened while the room was open.
func apply_presence(p: Dictionary, first := false) -> void:
	if p.is_empty():
		return
	presence = p
	apply_mood()
	var ctl = _ctl()
	var wishes: Array = p.get("wishes", [])
	var open_wish := false
	for w in wishes:
		if typeof(w) == TYPE_DICTIONARY and not bool(w.get("done", false)):
			open_wish = true
	if ctl != null:
		ctl.wish_open = open_wish
		var bnd: Dictionary = p.get("bond", {})
		if not bnd.is_empty():
			ctl.bond_level = int(bnd.get("level", 1))
	var gift: Dictionary = p.get("gift", {})
	var streak: Dictionary = p.get("streak", {})
	var bond: Dictionary = p.get("bond", {})
	if bool(gift.get("justClaimed", false)):
		_reveal(int(gift.get("amount", 0)), str(gift.get("rarity", "medium")))
	if first:
		if bool(streak.get("welcomeBack", false)):
			_once("welcome", "welcome_back")
		elif int(streak.get("days", 0)) >= 3:
			_once("streak", "streak")
		var n := int(p.get("lifeDoneToday", 0))
		if n > 0:
			_once("life", "life_done", [n])
		if not gift.is_empty() and not bool(gift.get("claimedToday", false)):
			_once("gift", "gift_box")
		if open_wish:
			_once("wish", "wish_new")
	for w in wishes:
		if typeof(w) == TYPE_DICTIONARY and bool(w.get("justDone", false)):
			_queue_line("wish_done", [], "heart")
			if ctl != null:
				last_used = ctl.use_wished_item(str(w.get("id", "")))
	# coins Kotlin granted while the room was open fly into the jar (the gift has its own burst)
	if not first and int(p.get("coinsGranted", 0)) > 0 and not bool(gift.get("justClaimed", false)):
		_fly_coins_from_asa(int(p.get("coinsGranted", 0)))
	if bond.has("justLeveled"):
		_queue_line("bond_up", [], "heart")
		# round G (art p8_v3): a new affection level makes her shy
		if ctl != null and ctl.has_method("react_shy"):
			ctl.react_shy("bond")
	_apply_walk(p.get("walk", {}), first)
	for s in p.get("sets", []):
		if typeof(s) == TYPE_DICTIONARY and bool(s.get("justDone", false)):
			_queue_line("set_done", [str(s.get("nameEn" if english else "name", ""))], "sparkle")
	_queue_photos(p)
	if main != null and main.has_method("apply_sets"):
		main.apply_sets(p.get("sets", []))
	if main != null and main.room_shop != null and p.has("featured"):
		main.room_shop.set_featured(p.get("featured", []))
	if is_open():
		_render()

# ---------------------------------------------------------------- phase 2: walk (C4 + R4)

func _apply_walk(w: Dictionary, first: bool) -> void:
	var ctl = _ctl()
	if w.is_empty() or ctl == null:
		return
	var st := str(w.get("state", "none"))
	if st == "away":
		walk_left_s = float(maxi(1, int(w.get("minutesLeft", 1)))) * 60.0
		_walk_check_t = 0.0
		ctl.go_out(first)
	else:
		walk_left_s = -1.0
		if ctl.away:
			ctl.come_back(first)
	if bool(w.get("justBack", false)):
		if ctl.away:
			ctl.come_back(first)
		_queue_line("walk_back", [], "heart")
		_walk_card_t = 2.2 if not reduced_motion else 0.2
		_walk_fly = int(w.get("reward", 0)) if first else 0

func walk_status() -> String:
	var ctl = _ctl()
	if ctl == null or not ctl.away:
		return ""
	return _t()["walk_away"] % maxi(1, int(ceil(maxf(walk_left_s, 0.0) / 60.0)))

func _tick_walk(delta: float) -> void:
	if _walk_card_t >= 0.0:
		_walk_card_t -= delta
		var ctl = _ctl()
		if _walk_card_t < 0.0:
			if is_open() or (ctl != null and ctl.walk_phase == "returning"):
				_walk_card_t = 0.5
			else:
				open_card("walk")
				if _walk_fly > 0:
					_fly_coins_from_asa(_walk_fly)
					_walk_fly = 0
	if walk_left_s < 0.0:
		return
	walk_left_s -= delta
	if walk_left_s <= 0.0:
		_walk_check_t -= delta
		if _walk_check_t <= 0.0:
			_walk_check_t = 60.0
			walk_checks += 1
			if main != null and main.has_method("send_event"):
				main.send_event("event.ui", {"action": "WALK_CHECK"})

# ---------------------------------------------------------------- phase 2: album photos (P2)

## A moment that happened today and has no photo yet is captured from the room (on device only,
## user://album/<id>.png, never uploaded).
func _queue_photos(p: Dictionary) -> void:
	var today := str(p.get("date", ""))
	for a in p.get("album", []):
		if typeof(a) != TYPE_DICTIONARY or str(a.get("date", "")) != today or today == "":
			continue
		var id := str(a.get("id", ""))
		if id == "" or has_photo(id) or id in _photo_queue:
			continue
		_photo_queue.append(id)
		_photo_t = 2.6

func photo_path(id: String) -> String:
	return album_dir + id + ".png"

func has_photo(id: String) -> bool:
	return FileAccess.file_exists(photo_path(id))

## First visit of a garden guest: take its photo for the album (on device only).
func queue_guest_photo(kind: String, node: Node2D) -> void:
	var id := "guest_" + kind
	if has_photo(id):
		return
	_guest_shots.append([id, node])

func _tick_guest_shots() -> void:
	if _guest_shots.is_empty() or is_open():
		return
	var it: Array = _guest_shots.pop_front()
	var node = it[1]
	var at = null
	if is_instance_valid(node) and node.visible and "pos" in node:
		at = Vector2i(node.get_global_transform_with_canvas() * (node.pos + Vector2(0, -20)))
	take_photo(str(it[0]), at)

func _tick_photos(delta: float) -> void:
	_tick_guest_shots()
	if _photo_queue.is_empty():
		return
	_photo_t -= delta
	if _photo_t > 0.0 or is_open():
		return
	var ctl = _ctl()
	if ctl != null and (ctl.edit_mode or ctl.walk_phase != ""):
		return
	take_photo(_photo_queue.pop_front())
	_photo_t = 0.6

func take_photo(id: String, at = null) -> bool:
	if get_viewport() == null or DisplayServer.get_name() == "headless":
		photos_taken.append(id)
		return false
	var img := get_viewport().get_texture().get_image()
	if img == null or img.is_empty():
		return false
	var ctl = _ctl()
	var c := img.get_size() / 2
	if at is Vector2i:
		c = at
	elif ctl != null and ctl.asa != null and ctl.asa.visible:
		c = Vector2i(ctl.asa.get_global_transform_with_canvas() * Vector2(0, -70))
	var w := mini(img.get_width(), 520)
	var h := mini(img.get_height(), 390)
	var r := Rect2i(clampi(c.x - w / 2, 0, img.get_width() - w), clampi(c.y - h / 2, 0, img.get_height() - h), w, h)
	var crop := img.get_region(r)
	crop.resize(240, 180, Image.INTERPOLATE_BILINEAR)
	DirAccess.make_dir_recursive_absolute(album_dir)
	var ok := crop.save_png(photo_path(id)) == OK
	if ok:
		photos_taken.append(id)
	return ok

func _once(key: String, pool: String, fmt: Array = []) -> void:
	if _said.has(key):
		return
	_said[key] = true
	_queue_line(pool, fmt)

func _queue_line(pool: String, fmt: Array = [], emote := "") -> void:
	_queue.append([pool, fmt, emote])

func pending_lines() -> Array:
	return _queue.map(func(q): return q[0])

func _process(delta: float) -> void:
	if _strip_t > 0.0:
		_strip_t -= delta
		if _strip_t <= 0.0:
			hide_mood_strip()
		elif mood_strip != null and mood_strip.visible:
			_place_strip()
	_tick_walk(delta)
	_tick_photos(delta)
	if scroll_fade != null and card != null and (card.visible != scroll_fade.visible or card.visible):
		var want := card.visible and more_below()
		if want != scroll_fade.visible or (want and scroll_fade.position.y != body_scroll.size.y - scroll_fade.size.y):
			_update_fade()
	if _line_t > 0.0:
		_line_t -= delta
		return
	if _queue.is_empty():
		return
	var ctl = _ctl()
	if ctl == null or ctl.edit_mode or ctl.paused or ctl.speech == null or ctl.away or ctl.walk_phase != "":
		return
	if main != null and main.room_hud != null and main.room_hud.tip_panel.visible:
		return
	if not ctl._greeted:
		return  # the greeting goes first
	if ctl.speech.is_showing():
		return
	var q: Array = _queue.pop_front()
	ctl.say_pool(q[0], q[1])
	if q[2] != "" and ctl.emote != null:
		ctl.emote.pop(q[2])
	_line_t = LINE_GAP

## Drain the line queue immediately (tests / previews).
func flush_lines() -> Array:
	var said: Array = []
	var ctl = _ctl()
	while not _queue.is_empty() and ctl != null:
		var q: Array = _queue.pop_front()
		said.append(ctl.say_pool(q[0], q[1]))
	return said

# ---------------------------------------------------------------- cards

func open_card(which: String) -> void:
	hide_mood_strip()
	mode = which
	diary_page = 0
	var was_up := card.visible
	card.visible = true
	dimmer.visible = true
	if not was_up:
		UiFade.fade_in(card, "book_" + which)   # review round O UX P2: >= 6 frames in
		UiFade.fade_in(dimmer, "dimmer")
	if main != null and main.room_hud != null:
		main.room_hud.set_modal(true)   # round E UX: the top chips step aside for the book
	if main != null and main.has_method("hide_asa_speech"):
		main.hide_asa_speech()
	_render()
	if which == "diary":
		_once("diary", "diary_open")
	elif which == "wish":
		_once("wish_card", "wish_card")

func close() -> void:
	mode = ""
	_opening = false
	hide_keepsake()
	release_images()
	if card != null:
		if card.visible:
			UiFade.note("book_close")
		card.visible = false
		dimmer.visible = false
	if main != null and main.room_hud != null:
		main.room_hud.set_modal(false)

func _clear_body() -> void:
	hide_keepsake()
	for c in body.get_children():
		body.remove_child(c)
		c.queue_free()
	gift_art = null
	reveal_label = null

func _render() -> void:
	_clear_body()
	var t := _t()
	btn_close.text = t["close"]
	btn_prev.visible = false
	btn_next.visible = false
	btn_action.visible = false
	btn_close.visible = true
	tabs_bar.visible = mode in BOOK_MODES
	if mode in BOOK_MODES:
		_render_tabs(t)
	match mode:
		"gift":
			_render_gift(t)
		"wish":
			_render_wish(t)
		"diary":
			_render_diary(t)
		"album":
			_render_album(t)
		"sets":
			_render_sets(t)
		"story":
			_render_story()
		"collect":
			_render_collect()
		"walk":
			_render_walk(t)
		"settings":
			_render_settings(t)
		"return":
			_render_return(t)
	if mode in BOOK_MODES:
		# review r3: one title for the whole notebook; each tab keeps its own small heading
		if mode != "diary" and title_label.text != t["diary_title"]:
			_section(title_label.text)
		title_label.text = t["diary_title"]
	if body_scroll != null:
		body_scroll.scroll_vertical = 0
	card.reset_size()
	_place()

func _place() -> void:
	var vs: Vector2 = get_viewport().get_visible_rect().size if get_viewport() != null else Vector2(1280, 720)
	if main != null and main.layout != null:
		vs = main.layout.view
	card.custom_minimum_size = Vector2.ZERO
	card.size = Vector2.ZERO
	if body_scroll != null:
		var bsz := body.get_combined_minimum_size()
		body_scroll.custom_minimum_size = Vector2(bsz.x, minf(bsz.y, _max_body_h()))
	card.reset_size()
	var sz := card.get_combined_minimum_size()
	card.size = sz
	card.position = ((vs - sz) * 0.5).floor().max(Vector2(16, 16))
	if mode == "return":
		_anchor_beside_asa(vs, sz)
	if not _place_again:
		_place_again = true
		call_deferred("_place")
	else:
		_place_again = false
		_update_fade()

## Review r3: the return card sits beside Asa (right side first), not over her, so it reads as
## Asa telling you about her day. Falls back to centre when Asa is not on screen.
var anchored_to_asa := false
func _anchor_beside_asa(vs: Vector2, sz: Vector2) -> void:
	anchored_to_asa = false
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or not is_instance_valid(ctl.asa):
		return
	var xf: Transform2D = ctl.asa.get_global_transform_with_canvas()
	var at: Vector2 = xf.origin
	if at.x < -50.0 or at.x > vs.x + 50.0:
		return
	var gap := 70.0 * clampf(xf.get_scale().x, 0.5, 2.0)
	var x := at.x + gap
	if x + sz.x > vs.x - 16.0:
		x = at.x - gap - sz.x
	var head: Vector2 = xf * (ctl.asa.head_point() if ctl.asa.has_method("head_point") else Vector2(0, -118))
	var y := head.y - 20.0
	card.position = Vector2(clampf(x, 16.0, maxf(16.0, vs.x - sz.x - 16.0)), clampf(y, 16.0, maxf(16.0, vs.y - sz.y - 16.0))).floor()
	anchored_to_asa = true

## Height left for the card body after title, footer and margins.
func _max_body_h() -> float:
	var vs: Vector2 = get_viewport().get_visible_rect().size if get_viewport() != null else Vector2(1280, 720)
	if main != null and main.layout != null:
		vs = main.layout.view
	var chrome := 36.0 + 12.0 * 2.0 + float(ScreenLayout.type(28)) * 1.4 + ScreenLayout.touch(56) + 32.0
	if tabs_bar != null and tabs_bar.visible:
		chrome += ScreenLayout.touch(48) + 12.0
	return maxf(160.0, vs.y - chrome)

func _render_gift(t: Dictionary) -> void:
	title_label.text = t["gift_title"]
	gift_art = GiftBoxArt.new()
	gift_art.name = "GiftArt"
	gift_art.custom_minimum_size = Vector2(200, 170)
	gift_art.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
	gift_art.reduced_motion = reduced_motion
	body.add_child(gift_art)
	reveal_label = _label(30)
	reveal_label.name = "Reveal"
	reveal_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	reveal_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	reveal_label.custom_minimum_size = Vector2(tw(), 0)
	body.add_child(reveal_label)
	var gift: Dictionary = presence.get("gift", {})
	var claimed := bool(gift.get("claimedToday", false))
	if claimed and not last_reveal.is_empty():
		gift_art.set_open(true)
		reveal_label.text = "%s\n%s" % [_rarity(str(last_reveal.get("rarity", "medium"))), t["reward"] % int(last_reveal.get("amount", 0))]
	elif claimed:
		gift_art.set_open(true)
		reveal_label.add_theme_font_size_override("font_size", ScreenLayout.type(20))
		reveal_label.text = t["gift_done"] % int(gift.get("amount", 0))
	else:
		reveal_label.add_theme_font_size_override("font_size", ScreenLayout.type(20))
		reveal_label.text = t["gift_ready"]
		btn_action.visible = true
		btn_action.disabled = _opening
		btn_action.text = t["gift_opening"] if _opening else t["gift_open"]

func _rarity(r: String) -> String:
	return (RARITY_EN if english else RARITY_VI).get(r, "")

func _on_action() -> void:
	if mode == "diary":
		# review r2: the empty notebook's CTA closes it and lets Asa say hi
		close()
		var ctl = _ctl()
		if ctl != null and ctl.has_method("_on_asa_tapped"):
			ctl._on_asa_tapped()
		return
	if mode == "return":
		close()
		return
	if mode == "album":
		if main != null and main.has_method("enter_photo_mode"):
			main.enter_photo_mode()
		return
	if mode == "gift" and not _opening:
		_opening = true
		btn_action.disabled = true
		btn_action.text = _t()["gift_opening"]
		if gift_art != null:
			gift_art.wiggle()
		open_gift.emit()

## host.presence with gift.justClaimed: lid pops, coins fly to the jar, Asa says a gift line.
func _reveal(amount: int, rarity: String) -> void:
	_opening = false
	last_reveal = {"amount": amount, "rarity": rarity}
	if mode != "gift":
		open_card("gift")
	else:
		_render()
	if gift_art != null:
		gift_art.set_open(true)
	if main != null and main.home_sfx != null:
		main.home_sfx.play("gift")
	if main != null and main.room_juice != null and gift_art != null:
		var from := gift_art.get_global_rect().get_center()
		var to := Vector2(40, 30)
		if main.room_hud != null and main.room_hud.jar_chip != null:
			to = main.room_hud.jar_chip.get_global_rect().get_center()
		main.room_juice.coins(from, to, clampi(amount / 3, 6, 18))
	_queue.push_front(["gift_open", [], "sparkle"])
	_line_t = 0.6

func _fly_coins_from_asa(amount: int) -> void:
	coin_flights += 1
	var ctl = _ctl()
	if main == null or main.room_juice == null or ctl == null or ctl.asa == null:
		return
	var from: Vector2 = ctl.asa.get_global_transform_with_canvas() * ctl.asa.head_point() if ctl.asa.has_method("head_point") else Vector2(400, 300)
	var to := Vector2(40, 30)
	if main.room_hud != null and main.room_hud.jar_chip != null:
		to = main.room_hud.jar_chip.get_global_rect().get_center()
	main.room_juice.coins(from, to, clampi(amount / 3, 4, 12))

## Round E: ONE wish list. With the life layer the card shows today's "Asa mong…" wish from
## Kotlin (life.wish); the C1 presence wishes only remain for an old host without it.
func wish_rows() -> Array:
	var rows: Array = []
	var lw: Dictionary = life.get("wish", {}) if typeof(life.get("wish", {})) == TYPE_DICTIONARY else {}
	if not lw.is_empty():
		rows.append({"id": str(lw.get("id", "")), "text": "Asa mong " + str(lw.get("name", "")), "textEn": "Asa wishes for " + str(lw.get("nameEn", "")),
			"reward": int(lw.get("reward", 0)), "done": bool(lw.get("done", false))})
		return rows
	for w in presence.get("wishes", []):
		if typeof(w) == TYPE_DICTIONARY:
			rows.append(w)
	return rows

func _render_wish(t: Dictionary) -> void:
	var lw0: Dictionary = life.get("wish", {}) if typeof(life.get("wish", {})) == TYPE_DICTIONARY else {}
	title_label.text = str(lw0.get("title", t["wish_title"])) if not english else t["wish_title"]
	for w in wish_rows():
		if typeof(w) != TYPE_DICTIONARY:
			continue
		var r := HBoxContainer.new()
		r.add_theme_constant_override("separation", 10)
		var ic := HudIcon.make("star" if not bool(w.get("done", false)) else "heart", 34)
		r.add_child(ic)
		var l := _label(21)
		l.text = str(w.get("textEn" if english else "text", ""))
		l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		l.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		l.custom_minimum_size = Vector2(tw() - 150.0, 0)
		r.add_child(l)
		var right := _label(18)
		right.text = t["wish_done"] if bool(w.get("done", false)) else t["reward"] % int(w.get("reward", 0))
		right.add_theme_color_override("font_color", RoomHud.OK_GREEN if bool(w.get("done", false)) else RoomHud.REWARD_GOLD)
		r.add_child(right)
		body.add_child(r)
	var hint := _label(16)
	hint.text = t["wish_hint"]
	hint.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	hint.custom_minimum_size = Vector2(tw(), 0)
	hint.modulate = Color(1, 1, 1, 0.8)
	body.add_child(hint)
	var bond: Dictionary = presence.get("bond", {})
	if not bond.is_empty():
		body.add_child(HSeparator.new())
		var bl := _label(19)
		bl.text = t["bond"] % str(bond.get("nameEn" if english else "name", ""))
		body.add_child(bl)
		var bar := ProgressBar.new()
		bar.show_percentage = false
		bar.custom_minimum_size = Vector2(0, 12)
		var bg := StyleBoxFlat.new()
		bg.bg_color = Color(0.93, 0.87, 0.92)
		bg.set_corner_radius_all(6)
		var fill := StyleBoxFlat.new()
		fill.bg_color = HudIcon.PINK.darkened(0.05)
		fill.set_corner_radius_all(6)
		bar.add_theme_stylebox_override("background", bg)
		bar.add_theme_stylebox_override("fill", fill)
		body.add_child(bar)
		var nl := _label(16)
		nl.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		nl.custom_minimum_size = Vector2(tw(), 0)
		if bond.has("nextAt"):
			bar.max_value = float(bond["nextAt"])
			bar.value = float(bond.get("points", 0))
			nl.text = t["bond_next"] % [int(bond["nextAt"]) - int(bond.get("points", 0)), str(bond.get("nextName", ""))]
			var un := str(bond.get("nextUnlockEn" if english else "nextUnlock", ""))
			if un != "":
				nl.text += "\n" + t["bond_unlock"] % un
		else:
			bar.max_value = 1.0
			bar.value = 1.0
			nl.text = t["bond_max"]
			# review r2: after level 7 the friendship keeps going in seasons of 60 points
			var season := int(life.get("season", 0))
			var pts := int(bond.get("points", 0))
			var next_at := 120 + 60 * (season + 1)
			if pts > 0:
				nl.text = (t["season"] % season + " · " if season > 0 else "") + t["season_next"] % [maxi(0, next_at - pts), season + 1]
		body.add_child(nl)

## Review r3: a thin plum scrollbar that matches the card (no default grey bar).
static func _style_scrollbar(sc: ScrollContainer) -> void:
	var vb := sc.get_v_scroll_bar()
	var track := StyleBoxFlat.new()
	track.bg_color = Color(PLUM, 0.10)
	track.set_corner_radius_all(4)
	track.content_margin_left = 3
	track.content_margin_right = 3
	var grab := StyleBoxFlat.new()
	grab.bg_color = Color(PLUM, 0.65)
	grab.set_corner_radius_all(4)
	grab.content_margin_left = 3
	grab.content_margin_right = 3
	var grab_hi := grab.duplicate()
	grab_hi.bg_color = Color(PLUM, 0.85)
	vb.add_theme_stylebox_override("scroll", track)
	vb.add_theme_stylebox_override("scroll_focus", track)
	vb.add_theme_stylebox_override("grabber", grab)
	vb.add_theme_stylebox_override("grabber_highlight", grab_hi)
	vb.add_theme_stylebox_override("grabber_pressed", grab_hi)
	vb.custom_minimum_size.x = 6

## True while there is more text below the visible part of the card body.
func more_below() -> bool:
	if body_scroll == null:
		return false
	var vb := body_scroll.get_v_scroll_bar()
	return vb.max_value - vb.page > 2.0 and vb.value < vb.max_value - vb.page - 2.0

func _update_fade() -> void:
	if scroll_fade == null:
		return
	var h := minf(44.0, body_scroll.size.y * 0.3)
	scroll_fade.position = Vector2(0, body_scroll.size.y - h)
	scroll_fade.size = Vector2(maxf(0.0, body_scroll.size.x - 10.0), h)
	scroll_fade.visible = card.visible and more_below()
	scroll_fade.queue_redraw()

## Review r3: the open book tab's own heading (the card title is always "Sổ tay của Asa").
func section_title() -> String:
	var h := body.get_node_or_null("SectionTitle") if body != null else null
	return (h as Label).text if h != null else ""

func _section(text: String) -> void:
	var h := _label(22)
	h.name = "SectionTitle"
	h.text = text
	h.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	h.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
	body.add_child(h)
	body.move_child(h, 0)

func _render_tabs(t: Dictionary) -> void:
	var row := tabs_bar
	for c in row.get_children():
		row.remove_child(c)
		c.queue_free()
	for m in BOOK_MODES:
		var b := _button(str(t.get("tab_" + m, _w2().get("tab_" + m, m))), 104)
		b.name = "Tab_" + m
		b.custom_minimum_size.y = ScreenLayout.touch(48)
		b.add_theme_font_size_override("font_size", ScreenLayout.type(19))
		# Wave 1 fix: the open tab used to be `disabled` (greyed, looked switched off). It is now a
		# filled, bordered "selected" chip and stays enabled (tapping it again does nothing).
		b.toggle_mode = true
		b.button_pressed = m == mode
		if m == mode:
			_style_selected_tab(b)
		var target: String = m
		b.pressed.connect(func(): switch_tab(target) if target != mode else null)
		row.add_child(b)

static func _style_selected_tab(b: Button) -> void:
	for st in ["normal", "hover", "pressed", "hover_pressed"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = UiKit.CHIP_ON
		sb.set_corner_radius_all(18)
		sb.border_color = UiKit.CHIP_ON_BORDER
		sb.set_border_width_all(3)
		b.add_theme_stylebox_override(st, sb)
	for c in ["font_color", "font_pressed_color", "font_hover_color", "font_hover_pressed_color"]:
		b.add_theme_color_override(c, Color(1, 1, 1))

func is_tab_selected(m: String) -> bool:
	var row := tabs_bar
	var b: Button = row.get_node_or_null("Tab_" + m) if row != null and row.visible else null
	return b != null and b.button_pressed and not b.disabled

func switch_tab(m: String) -> void:
	if not (m in BOOK_MODES):
		return
	mode = m
	diary_page = 0
	reread_id = ""
	_render()

func _render_album(t: Dictionary) -> void:
	title_label.text = t["album_title"]
	var slots: Array = presence.get("album", [])
	var have := slots.filter(func(a): return typeof(a) == TYPE_DICTIONARY and str(a.get("date", "")) != "").size()
	var total := slots.size()
	# round I UX 5 / GAME 3: the guests' moments and souvenirs count too (no more "0/0")
	var gc := guest_album_counts()
	have += int(gc[0])
	total += int(gc[1])
	album_counted = [have, total]
	var c := _album_head(18)
	c.name = "AlbumCount"
	c.text = t["album_count"] % [have, total]
	c.visible = total > 0
	c.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
	body.add_child(c)
	var grid := GridContainer.new()
	grid.name = "AlbumGrid"
	grid.columns = ALBUM_COLS   # round L UX P2 4: 3 per row, ~96 dp thumbnails
	grid.add_theme_constant_override("h_separation", int(ScreenLayout.dp(10)))
	grid.add_theme_constant_override("v_separation", int(ScreenLayout.dp(6.0 if album_short() else 10.0)))
	for a in slots:
		if typeof(a) == TYPE_DICTIONARY:
			grid.add_child(_album_tile(a, t))
	# review round M UX 7: the top grid is centred in the card like every other album grid
	var gcc := CenterContainer.new()
	gcc.name = "AlbumCenter"
	gcc.add_child(grid)
	body.add_child(gcc)
	_render_guests(t)
	if main != null and "photo_mode" in main and main.photo_mode != null:
		var pc := _label(14)
		pc.name = "PhotoCount"
		pc.text = t["photos_count"] % main.photo_mode.photos().size()
		pc.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		pc.add_theme_color_override("font_color", MUTED)
		body.add_child(pc)
		btn_action.visible = true
		btn_action.disabled = false
		btn_action.text = t["photo_btn"]
	var pad := Control.new()   # round I UX 5: room below the last line (the scroll fade no longer cuts it)
	pad.name = "BottomPad"
	pad.custom_minimum_size = Vector2(0, ScreenLayout.dp(28))
	body.add_child(pad)
	if album_short():
		_album_to_tiles()

## Round O UX P2: on a short screen the album opens scrolled to its first row of tiles (the heading and
## the count scroll away above; 1.5+ rows of tiles in view, the next row peeking). Scroll up for them.
func _album_to_tiles() -> void:
	await get_tree().process_frame
	await get_tree().process_frame
	if body_scroll == null or not is_inside_tree() or mode != "album":
		return
	for n in body.find_children("*", "GridContainer", true, false):
		var g := n as GridContainer
		if g.get_child_count() > 0 and g.is_visible_in_tree():
			var dy: float = g.get_child(0).get_global_rect().position.y - body_scroll.get_global_rect().position.y - ScreenLayout.dp(6)
			body_scroll.scroll_vertical = maxi(0, body_scroll.scroll_vertical + int(dy))
			return

## C5: the garden guests row. Seen = remembered on device the first time it visited.
func guest_slots() -> Array:
	var g = main.room_guests if main != null and "room_guests" in main else null
	var out: Array = []
	for k in RoomGuests.ALBUM_KINDS:
		var d := ""
		if g != null and g.seen.has(k):
			d = str(g.seen[k])
		out.append({"id": "guest_" + k, "kind": k, "date": d, "icon": "heart"})
	return out

## Round I GAME 3: [have, total] over every species from Kotlin's life.treats (ALBUM_KINDS):
## moment steps (3 / 10 / 25 visits, great plays count) and souvenirs.
func guest_album_counts() -> Array:
	var have := 0
	var total := 0
	for e in _treats():
		var seen := int(e.get("visits", 0)) + int(e.get("playGreats", 0))
		for at in e.get("momentAt", []):
			total += 1
			if seen >= int(at):
				have += 1
		for sv in e.get("souvenirs", []):
			if typeof(sv) == TYPE_DICTIONARY:
				total += 1
				if bool(sv.get("got", false)):
					have += 1
	return [have, total]

func _treats() -> Array:
	var out: Array = []
	if main != null and main.get("home_life") != null and main.home_life != null:
		for e in main.home_life.life.get("treats", []):
			if typeof(e) == TYPE_DICTIONARY:
				out.append(e)
	return out

const ALBUM_COLS := 3      # round L UX P2 4: 3 tiles per row

## Review round M UX 7: every album header (count, section titles, species names) is centred over
## its centred grid (the species names were left-aligned under centred titles).
func _album_head(px: int) -> Label:
	var l := _label(px)
	l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	l.set_meta("album_head", true)
	return l
const THUMB_DP := 96.0
const MOMENT_SHRINK_AT := 48
## Review round J U2: the species word for the album header when Kotlin has no name for it.
const GUEST_WORD := {"cat": "Bé mèo", "rabbit": "Bé thỏ", "bird": "Bạn chim", "puppy": "Cún con", "hamster": "Bé hamster", "squirrel": "Bé sóc"}
const GUEST_WORD_EN := {"cat": "Kitty", "rabbit": "Bunny", "bird": "Birdie", "puppy": "Puppy", "hamster": "Hamster", "squirrel": "Squirrel"}

static func guest_word(kind: String, en := false) -> String:
	return str((GUEST_WORD_EN if en else GUEST_WORD).get(kind, kind.capitalize()))
var album_counted := [0, 0]   # tests

## Round I GAME 3: one page row per species (all of Kotlin's ALBUM_KINDS): name + visits, the three
## moment steps (filled or a locked silhouette with the visit count) and its souvenirs.
func _render_species(t: Dictionary) -> bool:
	var es := _treats()
	if es.is_empty():
		return false
	var h := _album_head(16)
	h.name = "GuestsTitle"
	h.text = t["guests_title"]
	h.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	h.add_theme_color_override("font_color", Color(0.5, 0.4, 0.3))
	body.add_child(h)
	var box := VBoxContainer.new()
	box.name = "GuestAlbum"
	box.add_theme_constant_override("separation", int(ScreenLayout.dp(12)))
	body.add_child(box)
	for e in es:
		var kind := str(e.get("kind", ""))
		var sp := VBoxContainer.new()
		sp.name = "Species_" + kind
		sp.add_theme_constant_override("separation", int(ScreenLayout.dp(6)))
		box.add_child(sp)
		var seen := int(e.get("visits", 0)) + int(e.get("playGreats", 0))
		var nl := _album_head(15)
		nl.name = "Name"
		var nm := str(e.get("nameEn" if english else "name", ""))
		if nm == "" or nm == kind:
			nm = guest_word(kind, english)   # review round J U2: never the raw kind
		nl.text = "%s · %s" % [nm, ("%d visits" if english else "đã ghé %d lần") % int(e.get("visits", 0))]
		nl.add_theme_color_override("font_color", RoomHud.HEAD_PLUM)
		if sticker_owned(kind):
			# review round N P3 12: the species' sticker sits beside its name
			var hr := HBoxContainer.new()
			hr.name = "NameRow"
			hr.alignment = BoxContainer.ALIGNMENT_CENTER
			sp.add_child(hr)
			hr.add_child(nl)
			var st := _keepsake_icon("sticker_" + kind, true)
			st.name = "Sticker"
			hr.add_child(st)
		else:
			sp.add_child(nl)
		# review round J U2: the grid is centred in the card
		var cc := CenterContainer.new()
		cc.name = "MomentsCenter"
		sp.add_child(cc)
		var grid := GridContainer.new()
		grid.name = "Moments"
		grid.columns = ALBUM_COLS
		grid.add_theme_constant_override("h_separation", int(ScreenLayout.dp(10)))
		grid.add_theme_constant_override("v_separation", int(ScreenLayout.dp(6.0 if album_short() else 10.0)))
		cc.add_child(grid)
		# review round J G1: Kotlin's momentList decides (one rule) and carries the real date
		var ml: Array = e.get("momentList", []) if e.get("momentList") is Array else []
		var ats: Array = e.get("momentAt", [3, 10, 25])
		for i in ats.size():
			var at := int(ats[i])
			var got := seen >= at
			var date := ""
			var line := ""
			if i < ml.size() and typeof(ml[i]) == TYPE_DICTIONARY:
				got = bool(ml[i].get("got", got))
				date = str(ml[i].get("date", ""))
				line = str(ml[i].get("line", ""))
			grid.add_child(_album_tile({"id": "moment_%s_%d" % [kind, i], "icon": "heart", "got": got, "date": date, "line": line,
				"title": ("Moment %d" if english else "Khoảnh khắc %d") % (i + 1), "titleEn": "Moment %d" % (i + 1),
				"hint": "%d lần ghé" % at, "hintEn": "%d visits" % at, "silhouette": kind}, t))
		for sv in e.get("souvenirs", []):
			if typeof(sv) != TYPE_DICTIONARY:
				continue
			grid.add_child(_album_tile({"id": str(sv.get("id", "")), "icon": "gift", "got": bool(sv.get("got", false)), "date": str(sv.get("date", "")),
				"title": str(sv.get("name", "")), "titleEn": str(sv.get("nameEn", "")), "hint": "quà lưu niệm", "hintEn": "souvenir"}, t))
	_render_stamps(t)
	return true

func _render_guests(t: Dictionary) -> void:
	if _render_species(t):
		_render_week_hints(t)
		return
	var h := _album_head(16)
	h.name = "GuestsTitle"
	h.text = t["guests_title"]
	h.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	h.add_theme_color_override("font_color", Color(0.5, 0.4, 0.3))
	body.add_child(h)
	var row := HBoxContainer.new()
	row.name = "GuestRow"
	row.alignment = BoxContainer.ALIGNMENT_CENTER
	row.add_theme_constant_override("separation", 8)
	for a in guest_slots():
		var slot: Dictionary = a.duplicate()
		slot["title"] = t["guest_" + str(a["kind"])]
		slot["titleEn"] = slot["title"]
		row.add_child(_album_tile(slot, t))
	body.add_child(row)
	_render_week_hints(t)

## The hint line (all species' riddles + the weekly goal), with bottom padding so it is never cut.
func _render_week_hints(t: Dictionary) -> void:
	var hint := _label(14)
	hint.name = "GuestsHint"
	hint.text = t["guests_hint"]
	# round H GAME 4: this week's favourites (Kotlin's hints) and the weekly goal
	if main != null and main.get("room_round_h") != null:
		var extra: Array = main.room_round_h.album_hints()
		var wl: String = main.room_round_h.weekly_line()
		if wl != "":
			extra.append(wl)
		if not extra.is_empty():
			hint.text = "\n".join(extra)
			hint.name = "WeekHints"
	hint.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	hint.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	hint.add_theme_color_override("font_color", MUTED)
	body.add_child(hint)

## Review round J G2 / G3: the weekly stamps as an album page (real names) and the skill counters.
func _render_stamps(t: Dictionary) -> void:
	var life: Dictionary = main.home_life.life if main != null and main.get("home_life") != null and main.home_life != null else {}
	var stamps: Array = life.get("stamps", []) if life.get("stamps") is Array else []
	var sk: Dictionary = life.get("skills", {}) if typeof(life.get("skills", {})) == TYPE_DICTIONARY else {}
	if stamps.is_empty() and sk.is_empty():
		return
	var h := _album_head(16)
	h.name = "StampsTitle"
	h.text = "Stamps & skills" if english else "Tem tuần & tay nghề"
	h.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	h.add_theme_color_override("font_color", Color(0.5, 0.4, 0.3))
	body.add_child(h)
	if not stamps.is_empty():
		var cc := CenterContainer.new()
		body.add_child(cc)
		var g := GridContainer.new()
		g.name = "Stamps"
		g.columns = ALBUM_COLS
		g.add_theme_constant_override("h_separation", int(ScreenLayout.dp(10)))
		g.add_theme_constant_override("v_separation", int(ScreenLayout.dp(6.0 if album_short() else 10.0)))
		cc.add_child(g)
		for s in stamps:
			if typeof(s) != TYPE_DICTIONARY:
				continue
			g.add_child(_album_tile({"id": "stamp_" + str(s.get("week", "")), "icon": "star", "got": true, "date": "",
				"title": str(s.get("name", "")), "titleEn": str(s.get("nameEn", s.get("name", ""))), "hint": str(s.get("week", "")), "hintEn": str(s.get("week", ""))}, t))
	if not sk.is_empty():
		var l := _label(14)
		l.name = "Skills"
		var tea := int(sk.get("teaPerfect", 0))
		var dishes: Array = sk.get("dishes", []) if sk.get("dishes") is Array else []
		# round L game P2 7: progress toward the next reward, not only the totals
		var nxt := int(sk.get("teaNext", 0))
		var nn := str(sk.get("teaNextNameEn" if english else "teaNextName", ""))
		var tea_s := ("Perfect teas: %d" if english else "Trà hoàn hảo: %d") % tea
		if nxt > 0 and nn != "":
			tea_s = ("Perfect teas: %d/%d → %s" if english else "Trà hoàn hảo: %d/%d → %s") % [tea, nxt, nn]
		var step := int(sk.get("cookStep", 3))
		var cook_s := ("Perfect cooking: %d/%d → a new dish" if english else "Nấu ngon: %d/%d → món mới") % [int(sk.get("cookStreak", 0)), step]
		l.text = "%s\n%s · %s" % [tea_s, cook_s, ("dishes learned: %d" if english else "món đã học: %d") % dishes.size()]
		skills_text = l.text
		l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		l.add_theme_color_override("font_color", MUTED)
		body.add_child(l)

var skills_text := ""   # tests (round L P2 7)
## Round O UX P2: a short screen (under ALBUM_SHORT_DP dp tall, e.g. 1600x720 at 1.83 canvas/dp)
## gets flatter thumbnails and 2-row moment lines in the album grid.
const ALBUM_SHORT_DP := 460.0
func album_short() -> bool:
	if not is_inside_tree():
		return false
	return get_viewport().get_visible_rect().size.y / ScreenLayout.canvas_per_dp() < ALBUM_SHORT_DP

func _thumb_h() -> float:
	return 0.34 if album_short() else 0.75

## ... and wider tiles (3 across still fit), so a moment line wraps to 2-3 rows instead of 5-7.
func _thumb_w() -> float:
	return THUMB_DP * 1.5 if album_short() else THUMB_DP

func _album_tile(a: Dictionary, t: Dictionary) -> Control:
	var done := bool(a.get("got", str(a.get("date", "")) != ""))
	var tile := PanelContainer.new()
	tile.name = "Slot_" + str(a.get("id", ""))
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 0.99, 0.95) if done else Color(0.95, 0.93, 0.94)
	sb.set_corner_radius_all(12)
	sb.border_color = Color(0.9, 0.8, 0.7) if done else Color(0.85, 0.82, 0.86)
	sb.set_border_width_all(1)
	for side in ["left", "right", "top", "bottom"]:
		sb.set("content_margin_" + side, 4)
	tile.add_theme_stylebox_override("panel", sb)
	var col := VBoxContainer.new()
	col.add_theme_constant_override("separation", 2)
	tile.add_child(col)
	var id := str(a.get("id", ""))
	if done and has_photo(id):
		var tex := TextureRect.new()
		tex.name = "Photo"
		tex.texture = _album_texture(id)
		tex.custom_minimum_size = Vector2(ScreenLayout.dp(_thumb_w()), ScreenLayout.dp(_thumb_w() * _thumb_h()))
		tex.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		tex.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_COVERED
		col.add_child(tex)
	elif done and _moment_thumb(id) != null:
		# review round N P3 11: a moment earned before this install took photos shows a real thumbnail
		# (the guest's first-visit photo, else its sprite on a warm room-coloured card), not a heart
		var bg := PanelContainer.new()
		bg.name = "Thumb"
		var sbg := StyleBoxFlat.new()
		sbg.bg_color = Color(0.96, 0.88, 0.8)
		sbg.set_corner_radius_all(8)
		bg.add_theme_stylebox_override("panel", sbg)
		bg.custom_minimum_size = Vector2(ScreenLayout.dp(_thumb_w()), ScreenLayout.dp(_thumb_w() * _thumb_h()))
		var tr := TextureRect.new()
		tr.name = "Photo"
		tr.texture = _moment_thumb(id)
		tr.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		tr.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_COVERED if has_photo(_moment_kind_photo(id)) else TextureRect.STRETCH_KEEP_ASPECT_CENTERED
		tr.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
		bg.add_child(tr)
		col.add_child(bg)
	elif done:
		# review round J U2: a soft painted-style icon (no heavy outline) for an earned tile
		var si := SoftIcon.new()
		si.name = "SoftIcon"
		si.kind = str(a.get("icon", "heart"))
		si.custom_minimum_size = Vector2(ScreenLayout.dp(_thumb_w()), ScreenLayout.dp(_thumb_w() * _thumb_h()))
		col.add_child(si)
	else:
		var ic := HudIcon.make("lock", ScreenLayout.dp(40))
		ic.custom_minimum_size = Vector2(ScreenLayout.dp(_thumb_w()), ScreenLayout.dp(_thumb_w() * _thumb_h()))
		if str(a.get("silhouette", "")) != "":
			ic.name = "Silhouette"
		ic.dim = true
		col.add_child(ic)
	var l := _label(14)
	l.text = str(a.get("titleEn" if english else "title", "")) if done else "???"
	if not done:
		l.name = "Locked"
		l.add_theme_color_override("font_color", MUTED)   # review r2: locked slots read as muted
	l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	l.custom_minimum_size = Vector2(ScreenLayout.dp(_thumb_w()), 0)
	col.add_child(l)
	# review round K (game P3 10): an earned moment tile shows its moment line (Kotlin's momentList)
	var mline := str(a.get("line", ""))
	if done and mline != "":
		var ml := _label(13 if mline.length() <= MOMENT_SHRINK_AT else 12)
		ml.name = "MomentLine"
		# round L UX P2 4: the whole line, wrapped (no cap, no ellipsis); a long one shrinks a size
		ml.text = "“%s”" % mline
		ml.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		ml.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		ml.custom_minimum_size = Vector2(ScreenLayout.dp(_thumb_w()), 0)
		ml.add_theme_color_override("font_color", RoomHud.HEAD_PLUM)
		col.add_child(ml)
	if album_short() and done and str(a.get("date", "")) != "":
		# round O UX P2: on a short screen the date shares the title's row (1.5+ tile rows in view)
		l.text += " · " + _short_date(str(a.get("date", "")))
		return tile
	var s := _label(14)
	# review round J U2: the real date, or nothing (never a placeholder)
	s.text = _short_date(str(a.get("date", ""))) if done else str(a.get("hintEn" if english else "hint", ""))
	s.name = "Date" if done else "Hint"
	s.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	s.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	s.custom_minimum_size = Vector2(ScreenLayout.dp(_thumb_w()), 0)
	s.add_theme_color_override("font_color", Color(RoomHud.INK, 0.6))
	col.add_child(s)
	return tile

## Review r2: album thumbnails are cached while the book is open and dropped on LOW_MEMORY
## (and whenever the card closes), so off-screen images never pile up.
var _album_tex := {}

func _album_texture(id: String) -> Texture2D:
	if _album_tex.has(id):
		return _album_tex[id]
	var img := Image.load_from_file(ProjectSettings.globalize_path(photo_path(id)))
	var tex: Texture2D = ImageTexture.create_from_image(img) if img != null else null
	_album_tex[id] = tex
	return tex

## "moment_cat_1" -> "guest_cat" (the photo of that guest's first visit).
func _moment_kind_photo(id: String) -> String:
	if not id.begins_with("moment_"):
		return ""
	var rest := id.substr(7)
	var k := rest.substr(0, rest.rfind("_")) if rest.rfind("_") > 0 else rest
	return "guest_" + k

func _moment_thumb(id: String) -> Texture2D:
	var gp := _moment_kind_photo(id)
	if gp == "":
		return null
	if has_photo(gp):
		return _album_texture(gp)
	return _guest_sprite_tex(gp.substr(6))

func release_images() -> int:
	var n := _album_tex.size()
	_album_tex.clear()
	return n

func _short_date(d: String) -> String:
	var parts := d.split("-")
	if parts.size() != 3:
		return ""
	return ("%d/%d" % [int(parts[1]), int(parts[2])]) if english else ("%d/%d" % [int(parts[2]), int(parts[1])])

func _render_sets(t: Dictionary) -> void:
	title_label.text = t["sets_title"]
	var sets: Array = presence.get("sets", [])
	var reward := 40
	for s in sets:
		if typeof(s) != TYPE_DICTIONARY:
			continue
		reward = int(s.get("reward", reward))
		var row := VBoxContainer.new()
		row.name = "Set_" + str(s.get("id", ""))
		row.add_theme_constant_override("separation", 2)
		var head := HBoxContainer.new()
		head.add_theme_constant_override("separation", 8)
		var ic := HudIcon.make("star" if bool(s.get("done", false)) else "box", 26)
		head.add_child(ic)
		var name := _label(18)
		name.text = str(s.get("nameEn" if english else "name", ""))
		name.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		head.add_child(name)
		var cnt := _label(16)
		cnt.text = t["set_done"] if bool(s.get("done", false)) else "%d/%d" % [int(s.get("owned", 0)), int(s.get("total", 0))]
		head.add_child(cnt)
		row.add_child(head)
		var bar := ProgressBar.new()
		bar.show_percentage = false
		bar.custom_minimum_size = Vector2(tw(), 8)
		bar.max_value = maxf(1.0, float(s.get("total", 1)))
		bar.value = float(s.get("owned", 0))
		var fill := StyleBoxFlat.new()
		fill.bg_color = Color(0.98, 0.72, 0.78) if not bool(s.get("done", false)) else Color(0.70, 0.86, 0.72)
		fill.set_corner_radius_all(4)
		var bg := StyleBoxFlat.new()
		bg.bg_color = Color(0.93, 0.9, 0.92)
		bg.set_corner_radius_all(4)
		bar.add_theme_stylebox_override("fill", fill)
		bar.add_theme_stylebox_override("background", bg)
		row.add_child(bar)
		if not bool(s.get("done", false)):
			var miss: Array = []
			for it in s.get("items", []):
				if typeof(it) == TYPE_DICTIONARY and not bool(it.get("owned", false)):
					miss.append(str(it.get("name", "")))
			var m := _label(14)
			m.text = t["set_missing"] % ", ".join(miss)
			m.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
			m.custom_minimum_size = Vector2(tw(), 0)
			m.add_theme_color_override("font_color", Color(RoomHud.INK, 0.65))
			row.add_child(m)
		body.add_child(row)
	var hint := _label(14)
	hint.text = t["sets_hint"] % reward
	hint.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	hint.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	hint.custom_minimum_size = Vector2(tw(), 0)
	body.add_child(hint)

var last_walk_card := {}

func _render_walk(t: Dictionary) -> void:
	var w: Dictionary = presence.get("walk", {})
	var sv: Dictionary = w.get("souvenir", {})
	title_label.text = t["walk_title"]
	var ic := HudIcon.make(str(sv.get("icon", "leaf")), 120)
	ic.name = "Souvenir"
	ic.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
	body.add_child(ic)
	var l := _label(22)
	l.text = t["walk_body"] % str(sv.get("nameEn" if english else "name", ""))
	l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	l.custom_minimum_size = Vector2(tw(), 0)
	body.add_child(l)
	var r := _label(26)
	r.text = t["reward"] % int(w.get("reward", 0))
	r.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	r.add_theme_color_override("font_color", RoomHud.REWARD_GOLD)
	body.add_child(r)
	last_walk_card = {"souvenir": str(sv.get("id", "")), "reward": int(w.get("reward", 0))}

func diary_days() -> Array:
	var out: Array = []
	for d in presence.get("diary", []):
		if typeof(d) == TYPE_DICTIONARY and not (d.get("lines", []) as Array).is_empty():
			out.append(d)
	return out

func _turn(step: int) -> void:
	var n := diary_days().size()
	diary_page = clampi(diary_page + step, 0, maxi(0, n - 1))
	_render()

# ---------------------------------------------------------------- A5 mood check-in

func _today() -> String:
	var d := str(presence.get("date", ""))
	return d if d != "" else HomeClock.date_string()

## Review r2: the engine no longer persists moods. They live in memory, seeded from Kotlin
## (host.hello / life.update `life.mood`) and written only through LOCAL_SET. An old
## user://mood.json is read once, pushed to Kotlin by HomeLife and then deleted.
var _mood_mem := {}
var _mood_legacy_read := false

func _moods() -> Dictionary:
	_read_legacy_moods()
	var all := _mood_mem.duplicate()
	var hl = _home_life()
	if hl != null and hl.from_host:
		var host: Dictionary = hl.life.get("mood", {})
		for k in host:
			all[k] = str(host[k])
	return all

func _read_legacy_moods() -> void:
	if _mood_legacy_read:
		return
	_mood_legacy_read = true
	if not FileAccess.file_exists(mood_path):
		return
	var d = JSON.parse_string(FileAccess.get_file_as_string(mood_path))
	if typeof(d) == TYPE_DICTIONARY:
		for k in d:
			if not _mood_mem.has(k):
				_mood_mem[k] = str(d[k])

func has_legacy_moods() -> bool:
	return FileAccess.file_exists(mood_path)

## HomeLife calls this once the legacy entries went to Kotlin.
func drop_legacy_moods() -> void:
	if FileAccess.file_exists(mood_path):
		DirAccess.remove_absolute(ProjectSettings.globalize_path(mood_path))

func mood_today() -> String:
	return str(_moods().get(_today(), ""))

## Local only, no score, no coins: Asa answers with a prewritten line, and on a hard day the
## room dims warmly with the lamps on.
func set_mood(m: String) -> void:
	if not m in MOODS:
		return
	var all := _moods()
	all[_today()] = m
	if _home_life() != null:
		_home_life().set_local("mood", _today(), m)
	var keys := all.keys().filter(func(k): return not str(k).begins_with("_"))
	keys.sort()
	while keys.size() > 14:
		all.erase(keys.pop_front())
	_save_moods(all)
	hide_mood_strip()
	apply_mood()
	_queue.push_front(["mood_" + m, [], "heart" if m in ["happy", "ok"] else ""])
	_line_t = 0.0
	# round E: a low mood gets tea or sitting together offered right away
	if m in ["sad", "stressed"] and main != null and main.room_r2 != null:
		main.room_r2.offer_comfort()
	if mode == "diary":
		_render()

func apply_mood() -> void:
	if main != null and main.room_ambient != null:
		main.room_ambient.set_cozy(mood_today() in COZY_MOODS)

func _equal_chips(row: Control) -> void:
	var wmax := 0.0
	for c in row.get_children():
		(c as Control).custom_minimum_size.x = 0.0
	for c in row.get_children():
		wmax = maxf(wmax, (c as Control).get_combined_minimum_size().x)
	for c in row.get_children():
		(c as Control).custom_minimum_size.x = ceilf(wmax)

const MOOD_CHIP := Color(0.99, 0.87, 0.91)
const MOOD_CHIP_ON := Color(0.97, 0.7, 0.79)
const MOOD_LATER_INK := Color(0.42, 0.33, 0.47)

func _mood_box(t: Dictionary, with_later: bool) -> VBoxContainer:
	var box := VBoxContainer.new()
	box.name = "MoodCheck"
	box.add_theme_constant_override("separation", 4)
	var q := _label(18)
	q.text = t["mood_q"]
	q.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	q.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
	box.add_child(q)
	var row := HBoxContainer.new()
	row.name = "MoodRow"
	row.alignment = BoxContainer.ALIGNMENT_CENTER
	row.add_theme_constant_override("separation", 6)
	var cur := mood_today()
	var keys: Array = MOODS.duplicate()
	if with_later:
		keys.append("later")
	for m in keys:
		var b := Button.new()
		b.name = "Mood_" + m
		b.focus_mode = Control.FOCUS_NONE
		b.text = t["mood_" + m]
		b.custom_minimum_size = Vector2(0, ScreenLayout.touch(48))
		b.add_theme_font_size_override("font_size", ScreenLayout.type(17))
		# round E UX: solid ink (no see-through "later"), chips a touch deeper than the panel
		b.add_theme_color_override("font_color", RoomHud.INK if m != "later" else MOOD_LATER_INK)
		for st in ["normal", "hover", "pressed"]:
			var sb := StyleBoxFlat.new()
			sb.bg_color = MOOD_CHIP_ON if (m == cur or st == "pressed") else MOOD_CHIP
			sb.border_color = Color(0.78, 0.45, 0.58) if m == cur else Color(0.8, 0.62, 0.7)
			sb.set_border_width_all(2 if m == cur else 1)
			sb.set_corner_radius_all(22)
			sb.content_margin_left = 12
			sb.content_margin_right = 12
			b.add_theme_stylebox_override(st, sb)
		if m == "later":
			UiKit.style_secondary(b, 22)   # round F UX: outlined cream, plum text
			b.pressed.connect(skip_mood)
		else:
			b.pressed.connect(set_mood.bind(m))
		row.add_child(b)
	# round E UX: every mood chip has the same width (the widest caption), measured in the tree
	row.ready.connect(_equal_chips.bind(row), CONNECT_ONE_SHOT)
	box.add_child(row)
	var h := _label(14)
	h.text = t["mood_hint"]
	h.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	h.add_theme_color_override("font_color", MUTED)
	box.add_child(h)
	return box

func _render_mood(t: Dictionary) -> void:
	body.add_child(_mood_box(t, false))

## A5 entry from tapping Asa: once a day, only when nothing was chosen or skipped today.
## Returns true when the chooser was shown (Asa then asks the question herself).
func offer_mood() -> bool:
	if not mood_offer or mood_strip == null or is_open() or mood_strip.visible:
		return false
	if mood_today() != "" or _moods().get("_asked", "") == _today():
		return false
	for c in mood_strip.get_children():
		mood_strip.remove_child(c)
		c.queue_free()
	mood_strip.add_child(_mood_box(_t(), true))
	mood_strip.visible = true
	_strip_t = STRIP_TIME
	_place_strip()
	_mark_asked()
	return true

func _mark_asked() -> void:
	var all := _moods()
	all["_asked"] = _today()
	if _home_life() != null:
		_home_life().set_local("mood", "_asked", _today())
	_save_moods(all)

func _save_moods(all: Dictionary) -> void:
	_mood_mem = all.duplicate()   # memory only (review r2); Kotlin is written through LOCAL_SET

func skip_mood() -> void:
	hide_mood_strip()

func hide_mood_strip() -> void:
	if mood_strip != null:
		mood_strip.visible = false
		var tail: Control = mood_strip.get_node_or_null("../MoodTail")
		if tail != null:
			tail.visible = false
	_strip_t = 0.0

## Wave 1: the mood check-in is Asa's own speech bubble in the room (question + choices), placed
## above her head with a little tail pointing at her, following her while it is open.
func _place_strip() -> void:
	var vs: Vector2 = get_viewport().get_visible_rect().size if get_viewport() != null else Vector2(1280, 720)
	if main != null and main.layout != null:
		vs = main.layout.view
	mood_strip.reset_size()
	var sz := mood_strip.get_combined_minimum_size()
	mood_strip.size = sz
	var head := mood_anchor()
	var pos := Vector2(floor((vs.x - sz.x) * 0.5), vs.y - sz.y - 120.0)
	if head.x >= 0.0:
		pos = Vector2(head.x - sz.x * 0.5, head.y - sz.y - 22.0)
	var top := 16.0
	if main != null and main.room_hud != null:
		top = maxf(top, main.room_hud.status_rect().end.y + 8.0)
	pos.x = clampf(pos.x, 16.0, maxf(16.0, vs.x - sz.x - 16.0))
	pos.y = clampf(pos.y, top, maxf(top, vs.y - sz.y - 16.0))
	mood_strip.position = pos.floor()
	var tail: Control = mood_strip.get_node_or_null("../MoodTail")
	if tail != null:
		tail.visible = mood_strip.visible and head.x >= 0.0 and head.y > pos.y + sz.y
		tail.position = Vector2(clampf(head.x, pos.x + 24.0, pos.x + sz.x - 24.0) - 12.0, pos.y + sz.y - 3.0)

## Screen point just above Asa's head (or (-1, -1) when she is not in the room).
func mood_anchor() -> Vector2:
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or not ctl.asa.is_visible_in_tree() or ctl.away:
		return Vector2(-1, -1)
	return ctl.asa.get_global_transform_with_canvas() * ctl.asa.head_point()

func mood_is_bubble() -> bool:
	return mood_strip != null and mood_strip.visible and mood_anchor().x >= 0.0

func _render_diary(t: Dictionary) -> void:
	title_label.text = t["diary_title"]   # review r2: one title, "Sổ tay của Asa"
	var days := diary_days()
	# review r2: no paging arrows when there is nothing to page
	btn_prev.visible = days.size() > 1
	btn_next.visible = days.size() > 1
	btn_prev.disabled = diary_page >= days.size() - 1
	btn_next.disabled = diary_page <= 0
	# review r3 UX: the daily mood check-in comes first, right under the tabs
	var mood_shown := false
	if diary_page == 0 and mood_today() == "":
		_render_mood(t)
		mood_shown = true
	if days.is_empty():
		var has_today := not (return_card_today().get("items", []) as Array).is_empty() or not (life.get("pages", []) as Array).is_empty()
		if not has_today and not mood_shown:
			# a friendly empty page with one clear thing to do (only when nothing else is here)
			var ic := HudIcon.make("book", 56)
			ic.name = "EmptyIcon"
			ic.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
			body.add_child(ic)
		if not has_today:
			var e := _label(16)
			e.name = "DiaryEmpty"
			e.text = t["diary_empty"]
			e.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
			e.add_theme_color_override("font_color", MUTED)
			body.add_child(e)
		btn_action.visible = true
		btn_action.disabled = false
		btn_action.text = t["diary_cta"]
		_render_return_today()
		_render_pages()
		return
	var day: Dictionary = days[diary_page]
	var head := _label(20)
	head.name = "DayHead"
	head.text = date_heading(str(day.get("date", "")), str(presence.get("date", "")))
	head.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
	body.add_child(head)
	var page := PanelContainer.new()
	var psb := StyleBoxFlat.new()
	psb.bg_color = Color(1, 0.99, 0.95)
	psb.set_corner_radius_all(14)
	psb.border_color = Color(0.9, 0.8, 0.7)
	psb.set_border_width_all(1)
	psb.content_margin_left = 16
	psb.content_margin_right = 16
	psb.content_margin_top = 10
	psb.content_margin_bottom = 10
	page.add_theme_stylebox_override("panel", psb)
	var lines := VBoxContainer.new()
	lines.add_theme_constant_override("separation", 6)
	page.add_child(lines)
	for ln in day.get("lines", []):
		var l := _label(19)
		l.text = "♡ " + str((ln as Dictionary).get("en" if english else "vi", ""))
		l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		l.custom_minimum_size = Vector2(tw() - 34.0, 0)
		lines.add_child(l)
	body.add_child(page)
	if diary_page == 0:
		_render_journal_stats()
		_render_return_today()
		_render_pages()

## Wave 1: the stats that used to float over the room as HUD pills (streak, comfort, tasks,
## project) sit at the top of the journal's newest page instead.
func _render_journal_stats() -> void:
	if main == null or main.room_hud == null:
		return
	var stats: Array = main.room_hud.journal_stats()
	if stats.is_empty():
		return
	var flow := HFlowContainer.new()
	flow.name = "JournalStats"
	flow.custom_minimum_size = Vector2(tw(), 0)
	flow.add_theme_constant_override("h_separation", 8)
	flow.add_theme_constant_override("v_separation", 6)
	for st in stats:
		var chip := PanelContainer.new()
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 0.93, 0.95)
		sb.set_corner_radius_all(14)
		sb.content_margin_left = 10
		sb.content_margin_right = 10
		sb.content_margin_top = 4
		sb.content_margin_bottom = 4
		chip.add_theme_stylebox_override("panel", sb)
		var l := _label(16)
		l.text = str(st)
		chip.add_child(l)
		flow.add_child(chip)
	body.add_child(flow)

## Review r2: Lời mời / Nhạc nền moved out of the notebook into their own settings card (Thêm >
## Cài đặt). Real switches with a pink on-state; both default off. When the phone blocks
## notifications the invites switch is off and says so (Kotlin also stops the worker).
func _render_settings(t: Dictionary) -> void:
	title_label.text = t["settings_title"]
	if main == null or main.home_life == null:
		return
	var hl = main.home_life
	var blocked: bool = not hl.notify_allowed()
	var inv := make_switch("InvitesToggle", t["set_invites"], hl.flag("invites") and not blocked)
	inv.disabled = blocked and not hl.flag("invites")
	inv.toggled.connect(func(on: bool):
		hl.set_invites(on)
		_render())
	body.add_child(inv)
	var note := _wrap(15, t["set_blocked"] if blocked else t["set_note"], TEXT_W)
	note.name = "InvitesNote"
	note.add_theme_color_override("font_color", RoomHud.WARN_RED if blocked else MUTED)
	body.add_child(note)
	if blocked:
		# review r3: one tap to the phone's notification settings for AsaLife
		var ob := _button(t["set_open"], 220)
		ob.name = "OpenNotifySettings"
		ob.pressed.connect(func(): hl.open_notification_settings())
		body.add_child(ob)
	if main.home_bgm != null and main.home_bgm.available():
		var bg := make_switch("BgmToggle", t["set_bgm"], hl.flag("bgm"))
		bg.toggled.connect(func(on: bool):
			hl.set_bgm(on)
			_render())
		body.add_child(bg)

## A CheckButton switch: label on the left, pink track when on, at least 48 dp tall.
func make_switch(nm: String, text: String, on: bool) -> CheckButton:
	var c := CheckButton.new()
	c.name = nm
	c.text = text
	c.focus_mode = Control.FOCUS_NONE
	c.button_pressed = on
	c.custom_minimum_size = Vector2(tw(), ScreenLayout.touch(56))
	c.add_theme_font_size_override("font_size", ScreenLayout.type(20))
	for k in ["font_color", "font_pressed_color", "font_hover_color", "font_hover_pressed_color"]:
		c.add_theme_color_override(k, RoomHud.INK)
	c.add_theme_color_override("font_disabled_color", Color(RoomHud.INK, 0.5))
	var side := ScreenLayout.touch(40)
	c.add_theme_icon_override("checked", switch_icon(true, side))
	c.add_theme_icon_override("unchecked", switch_icon(false, side))
	c.add_theme_icon_override("checked_disabled", switch_icon(true, side, true))
	c.add_theme_icon_override("unchecked_disabled", switch_icon(false, side, true))
	for st in ["normal", "hover", "pressed", "hover_pressed", "disabled"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 0.95, 0.97) if st != "disabled" else Color(0.96, 0.94, 0.95)
		sb.set_corner_radius_all(18)
		sb.content_margin_left = 16
		sb.content_margin_right = 12
		c.add_theme_stylebox_override(st, sb)
	return c

## Code-drawn switch track (no art file): pink when on, grey when off.
static func switch_icon(on: bool, h: float, dim := false) -> ImageTexture:
	var hh := int(h * 0.62)
	var ww := int(hh * 1.8)
	var img := Image.create(ww, hh, false, Image.FORMAT_RGBA8)
	img.fill(Color(0, 0, 0, 0))
	var track := Color(0.93, 0.48, 0.62) if on else Color(0.8, 0.77, 0.8)
	if dim:
		track.a = 0.5
	var r := hh * 0.5
	for y in hh:
		for x in ww:
			var cx := clampf(float(x) + 0.5, r, float(ww) - r)
			var d := Vector2(float(x) + 0.5 - cx, float(y) + 0.5 - r).length()
			if d <= r:
				img.set_pixel(x, y, track)
	var knob_c := Vector2(float(ww) - r if on else r, r)
	for y in hh:
		for x in ww:
			var d := Vector2(float(x) + 0.5, float(y) + 0.5).distance_to(knob_c)
			if d <= r - 3.0:
				img.set_pixel(x, y, Color(1, 1, 1, 1.0 if not dim else 0.8))
	return ImageTexture.create_from_image(img)

## Review r2: "Hôm nay Asa đã…" (Kotlin builds it from the schedule and the clock, deterministic).
func return_card_today() -> Dictionary:
	var today := _today()
	for c in life.get("returnCards", []):
		if typeof(c) == TYPE_DICTIONARY and str(c.get("date", "")) == today:
			return c
	return {}

func _render_return(t: Dictionary) -> void:
	title_label.text = t["return_title"]
	var c := return_card_today()
	for it in c.get("items", []):
		var r := HBoxContainer.new()
		r.add_theme_constant_override("separation", 10)
		r.add_child(HudIcon.make("heart", 30))
		var l := _wrap(20, return_item_text(it), TEXT_W - 50.0)
		r.add_child(l)
		body.add_child(r)
	# review r3: one button only ("Ghé chơi thôi" also closes)
	btn_action.visible = true
	btn_action.disabled = false
	btn_action.text = t["return_ok"]
	btn_close.visible = false

## Review r3: Kotlin sends a clear line and an optional rainy twin; the engine knows the weather.
func raining() -> bool:
	return main != null and main.room_surround != null and main.room_surround.garden != null and main.room_surround.garden.rain_today()

func return_item_text(it: Dictionary) -> String:
	var src: Dictionary = it
	if raining() and typeof(it.get("rain")) == TYPE_DICTIONARY:
		src = it["rain"]
	return str(src.get("textEn" if english else "text", ""))

## The same card, recorded on today's notebook page.
func _render_return_today() -> void:
	var c := return_card_today()
	if (c.get("items", []) as Array).is_empty():
		return
	var t := _t()
	var box := VBoxContainer.new()
	box.name = "ReturnToday"
	var h := _label(18)
	h.text = t["return_title"]
	h.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
	box.add_child(h)
	for it in c.get("items", []):
		box.add_child(_wrap(17, "♡ " + return_item_text(it), TEXT_W))
	body.add_child(box)

## Secret and season pages unlocked by care moments and friendship seasons.
func _render_pages() -> void:
	var pages: Array = life.get("pages", [])
	if pages.is_empty():
		return
	var t := _t()
	var box := VBoxContainer.new()
	box.name = "SecretPages"
	var h := _label(18)
	h.text = t["pages_title"]
	h.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
	box.add_child(h)
	for pg in pages.slice(0, 3):
		var l := _wrap(16, "✦ %s: %s" % [str(pg.get("title", "")), str(pg.get("text", ""))], TEXT_W)
		box.add_child(l)
	body.add_child(box)

## "Hôm nay", "Hôm qua", else "Thứ Hai, 16/11".
func date_heading(date: String, today: String) -> String:
	var t := _t()
	if date == today:
		return t["today"]
	var d := Time.get_unix_time_from_datetime_string(date + "T00:00:00")
	var td := Time.get_unix_time_from_datetime_string(today + "T00:00:00") if today != "" else d
	if td - d == 86400:
		return t["yesterday"]
	var dt := Time.get_datetime_dict_from_unix_time(d)
	var wd: int = (int(dt["weekday"]) + 6) % 7   # Godot: Sunday = 0
	if english:
		return "%s, %d/%d" % [t["weekday"][wd], int(dt["month"]), int(dt["day"])]
	return "%s, %d/%d" % [t["weekday"][wd], int(dt["day"]), int(dt["month"])]

# ---------------------------------------------------------------- widgets

const TEXT_W := 470.0
const MUTED := Color(0.45, 0.40, 0.47)   # review r3 UX: 4.5:1 or better on the cream card   # review r2: locked "???" and hints

## Review r2: dialog text column, widened on dense phones (ScreenLayout.w).
func tw() -> float:
	return ScreenLayout.w(TEXT_W)

func _label(fsize: int) -> Label:
	var l := Label.new()
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	l.add_theme_font_size_override("font_size", ScreenLayout.type(fsize))
	l.add_theme_color_override("font_color", RoomHud.INK)
	return l

func _button(text: String, w: float) -> Button:
	var b := Button.new()
	b.focus_mode = Control.FOCUS_NONE
	b.text = text
	b.custom_minimum_size = Vector2(ScreenLayout.w(w) if w > 0.0 else 0.0, ScreenLayout.touch(56))
	b.add_theme_font_size_override("font_size", ScreenLayout.type(22))
	UiKit.style_primary(b, 18)
	b.pressed.connect(func():
		if main != null and main.home_sfx != null:
			main.home_sfx.play("click"))
	return b

# ---------------------------------------------------------------- wave 2: weekly story + collection

func _wrap(fsize: int, text: String, w := 560.0) -> Label:
	var l := _label(fsize)
	l.text = text
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	l.custom_minimum_size.x = ScreenLayout.w(w)
	return l

## Review r3 UX: a soft card section in the notebook body.
func _card(nm: String) -> VBoxContainer:
	var pc := PanelContainer.new()
	pc.name = nm
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 0.99, 0.96)
	sb.set_corner_radius_all(14)
	sb.border_color = Color(0.9, 0.82, 0.76)
	sb.set_border_width_all(1)
	for side in ["left", "right"]:
		sb.set("content_margin_" + side, 14)
	for side in ["top", "bottom"]:
		sb.set("content_margin_" + side, 10)
	pc.add_theme_stylebox_override("panel", sb)
	var v := VBoxContainer.new()
	v.name = "Box"
	v.add_theme_constant_override("separation", 6)
	v.custom_minimum_size.x = ScreenLayout.w(540)
	pc.add_child(v)
	body.add_child(pc)
	return v

## Review r3 UX: "Vừa đọc xong" is its own collapsible card above the current story.
var finale_collapsed := false
func _finale_card(f: Dictionary) -> void:
	var w := _w2()
	var box := _card("FinaleCard")
	var hb := Button.new()
	hb.name = "FinaleTitle"
	hb.flat = true
	hb.focus_mode = Control.FOCUS_NONE
	hb.alignment = HORIZONTAL_ALIGNMENT_LEFT
	hb.text = ("▸ " if finale_collapsed else "▾ ") + w["finale_title"] % str(f.get("nameEn" if english else "name", ""))
	hb.add_theme_font_size_override("font_size", ScreenLayout.type(19))
	for c in ["font_color", "font_hover_color", "font_pressed_color"]:
		hb.add_theme_color_override(c, Color(0.55, 0.3, 0.44))
	hb.custom_minimum_size.y = ScreenLayout.touch(48)
	hb.pressed.connect(func():
		finale_collapsed = not finale_collapsed
		_render())
	box.add_child(hb)
	if finale_collapsed:
		return
	var chs: Array = f.get("chapters", [])
	if not chs.is_empty():
		var last: Dictionary = chs[chs.size() - 1]
		var body_l := _wrap(17, "%s\n%s" % [str(last.get("titleEn" if english else "title", "")), str(last.get("textEn" if english else "text", ""))], 520)
		body_l.name = "FinaleText"
		box.add_child(body_l)

func _render_story() -> void:
	var w := _w2()
	var q: Dictionary = life.get("quest", {})
	title_label.text = w["story_title"] % str(q.get("nameEn" if english else "name", ""))
	var read := int(q.get("read", 0))
	var total := int(q.get("total", 7))
	# review r3: the story finished today stays on top until tomorrow (its last chapter)
	var fin := str(q.get("finishedToday", ""))
	if fin != "":
		for f in finished_stories():
			if str(f.get("id", "")) == fin:
				_finale_card(f)
	# review r3 UX: the current story in its own card, today's tasks in another (no mixed lists)
	var story_box := _card("StoryCard")
	var prog := _wrap(17, story_progress_text(q))
	prog.name = "StoryProgress"
	story_box.add_child(prog)
	var chapters: Array = q.get("chapters", [])
	for ch in chapters.slice(maxi(0, chapters.size() - 2)):
		var head := _label(19)
		head.text = str(ch.get("titleEn" if english else "title", ""))
		story_box.add_child(head)
		story_box.add_child(_wrap(17, str(ch.get("textEn" if english else "text", ""))))
	if read >= total:
		story_box.add_child(_wrap(17, w["story_done"]))
	elif not bool(q.get("canRead", false)) and int(q.get("readToday", 0)) >= int(q.get("perDay", 2)):
		var full := _wrap(15, w["story_day_full"] % int(q.get("perDay", 2)))
		full.name = "StoryLocked"
		full.add_theme_color_override("font_color", MUTED)
		story_box.add_child(full)
	elif bool(q.get("canRead", false)):
		var b := _button(w["story_read"], 260)
		b.name = "StoryRead"
		b.pressed.connect(func():
			if _home_life() != null:
				_home_life().read_chapter()
				var ctl = _ctl()
				if ctl != null:
					ctl.say_pool("story"))
		story_box.add_child(b)
	else:
		var hint := _wrap(15, w["story_locked"] % int(q.get("perDay", 2)))
		hint.name = "StoryLocked"
		hint.add_theme_color_override("font_color", MUTED)
		story_box.add_child(hint)
	var tasks: Array = life.get("tasks", (presence.get("tasks", []) as Array))
	if not tasks.is_empty():
		var task_box := _card("TasksCard")
		var th := _label(19)
		th.text = w["tasks_today"]
		task_box.add_child(th)
		for tk in tasks:
			var row := _label(17)
			row.name = "Task_" + str(tk.get("id", ""))
			row.text = "%s %s  +%d xu" % ["✓" if bool(tk.get("done", false)) else "○", str(tk.get("nameEn" if english else "name", "")), int(tk.get("reward", 0))]
			task_box.add_child(row)

## Review r3 UX: "Bé mèo · đã ghé 2/3 lần · lần 3 có quà", a progress bar, then how to invite.
func guest_row_text(lu: Dictionary) -> String:
	var t := _t()
	var k := str(lu.get("kind", ""))
	var nm := str((t["lure_kind"] as Dictionary).get(k, k))
	if str(lu.get("name", "")) != "":
		nm = "%s (%s)" % [str(lu.get("name", "")), nm]
	var v := int(lu.get("visits", 0))
	var nx := int(lu.get("next", 0))
	if nx > 0:
		return t["guest_row"] % [nm, v, nx, nx]
	return t["guest_row_done"] % [nm, v]

func guest_row(lu: Dictionary, met: bool) -> VBoxContainer:
	var t := _t()
	var k := str(lu.get("kind", ""))
	var v := VBoxContainer.new()
	v.name = "Lure_" + k
	v.add_theme_constant_override("separation", 4)
	var h := _label(16)
	h.name = "Head"
	h.text = guest_row_text(lu)
	v.add_child(h)
	var nx := int(lu.get("next", 0))
	var pb := ProgressBar.new()
	pb.name = "Progress"
	pb.show_percentage = false
	pb.min_value = 0
	pb.max_value = maxf(1.0, float(nx if nx > 0 else int(lu.get("visits", 0))))
	pb.value = float(int(lu.get("visits", 0)))
	pb.custom_minimum_size = Vector2(ScreenLayout.w(300), ScreenLayout.dp(8.0))
	pb.size_flags_horizontal = Control.SIZE_SHRINK_BEGIN
	var bg := StyleBoxFlat.new()
	bg.bg_color = Color(PLUM, 0.15)
	bg.set_corner_radius_all(4)
	var fg := StyleBoxFlat.new()
	fg.bg_color = Color(0.93, 0.48, 0.62)
	fg.set_corner_radius_all(4)
	pb.add_theme_stylebox_override("background", bg)
	pb.add_theme_stylebox_override("fill", fg)
	v.add_child(pb)
	var hint := _wrap(15, ("✓ %s: " % t["lure_met"] if met else "") + str(lu.get("textEn" if english else "text", "")), 540)
	hint.name = "Hint"
	hint.add_theme_color_override("font_color", MUTED if not met else RoomHud.OK_GREEN)
	v.add_child(hint)
	# round E: name the guest (saved in Kotlin, LOCAL_SET guest_names) once it has visited
	if int(lu.get("visits", 0)) > 0:
		var row := HBoxContainer.new()
		row.name = "NameRow"
		row.add_theme_constant_override("separation", 8)
		var le := LineEdit.new()
		le.name = "GuestName"
		le.max_length = 16
		le.text = str(lu.get("name", ""))
		le.placeholder_text = "Đặt tên cho bé…" if not english else "Name this guest…"
		le.custom_minimum_size = Vector2(ScreenLayout.w(260), ScreenLayout.touch(52))
		UiKit.style_line_edit(le, 17)   # round F UX: cream + pink, plum text, pink focus, ✎
		le.text_submitted.connect(func(txt): set_guest_name(k, txt))
		le.focus_exited.connect(func(): set_guest_name(k, le.text))
		row.add_child(UiKit.captioned("Đặt tên" if not english else "Name", le))
		v.add_child(row)
	# round E: the mini-story of every milestone reached (3 lines each)
	for st in lu.get("stories", []):
		if typeof(st) != TYPE_DICTIONARY:
			continue
		var sh := _label(15)
		sh.name = "StoryHead_%d" % int(st.get("milestone", 0))
		sh.text = ("Chuyện lần ghé thứ %d" if not english else "Visit %d story") % int(st.get("milestone", 0))
		sh.add_theme_color_override("font_color", RoomHud.HEAD_PLUM)
		v.add_child(sh)
		var sl := _wrap(15, "\n".join(st.get("lines", [])), 540)
		sl.name = "Story_%d" % int(st.get("milestone", 0))
		v.add_child(sl)
	return v

## Round E: a guest's name (letters, digits and spaces, 16 max; Kotlin cleans it again).
var names_set: Array = []          # tests
func set_guest_name(kind: String, raw: String) -> void:
	var clean := ""
	for ch in raw.strip_edges():
		if ch == " " or ch.to_upper() != ch.to_lower() or ch.is_valid_int():
			clean += ch
	clean = clean.strip_edges().substr(0, 16)
	var cur := ""
	for lu in life.get("lures", []):
		if typeof(lu) == TYPE_DICTIONARY and str(lu.get("kind", "")) == kind:
			cur = str(lu.get("name", ""))
	if clean == cur:
		return
	names_set.append([kind, clean])
	if _home_life() != null:
		_home_life().set_local("guest_names", kind, clean)

## Round E: the guest's name when the player gave one, else its kind word.
func guest_name(kind: String, fallback: String) -> String:
	for lu in life.get("lures", []):
		if typeof(lu) == TYPE_DICTIONARY and str(lu.get("kind", "")) == kind and str(lu.get("name", "")) != "":
			return str(lu.get("name", ""))
	return fallback

## Review r3: "Truyện đã đọc": every finished story can be opened again from Sưu tập.
func finished_stories() -> Array:
	return ((life.get("quest", {}) as Dictionary).get("finished", []) as Array).filter(func(f): return typeof(f) == TYPE_DICTIONARY)

func _render_reread_list(box: VBoxContainer) -> void:
	var w := _w2()
	var done := finished_stories()
	var h := _label(19)
	h.name = "RereadTitle"
	h.text = w["reread_title"]
	box.add_child(h)
	if done.is_empty():
		var e := _wrap(15, w["reread_none"], 540)
		e.add_theme_color_override("font_color", MUTED)
		box.add_child(e)
		return
	var flow := HFlowContainer.new()
	flow.name = "RereadList"
	flow.custom_minimum_size.x = ScreenLayout.w(540)
	flow.add_theme_constant_override("h_separation", 8)
	flow.add_theme_constant_override("v_separation", 8)
	for f in done:
		var b := _button("  %s  " % str(f.get("nameEn" if english else "name", "")), 150)
		b.name = "Reread_" + str(f.get("id", ""))
		b.add_theme_font_size_override("font_size", ScreenLayout.type(17))
		var id := str(f.get("id", ""))
		b.pressed.connect(func(): open_reread(id))
		flow.add_child(b)
	box.add_child(flow)

func open_reread(id: String) -> void:
	reread_id = id
	if mode != "collect":
		mode = "collect"
	_render()

func _render_reread() -> void:
	var w := _w2()
	var f: Dictionary = {}
	for x in finished_stories():
		if str(x.get("id", "")) == reread_id:
			f = x
	# review r3 UX: a small ghost "‹ Sưu tập" at the top left, not a big pink button
	var back := Button.new()
	back.name = "RereadBack"
	back.flat = true
	back.focus_mode = Control.FOCUS_NONE
	back.text = w["reread_back"]
	back.size_flags_horizontal = Control.SIZE_SHRINK_BEGIN
	back.custom_minimum_size = Vector2(ScreenLayout.touch(48) * 2.0, ScreenLayout.touch(48))   # round E UX: 48 dp
	back.add_theme_font_size_override("font_size", ScreenLayout.type(16))
	for c in ["font_color", "font_hover_color", "font_pressed_color"]:
		back.add_theme_color_override(c, Color(0.55, 0.3, 0.44))
	back.pressed.connect(func():
		reread_id = ""
		_render())
	body.add_child(back)
	var h := _label(22)
	h.name = "RereadName"
	h.text = str(f.get("nameEn" if english else "name", ""))
	body.add_child(h)
	for ch in f.get("chapters", []):
		var head := _label(19)
		head.text = str(ch.get("titleEn" if english else "title", ""))
		body.add_child(head)
		body.add_child(_wrap(17, str(ch.get("textEn" if english else "text", ""))))

## Review round N P3 12: "sticker_<kind>" keepsakes draw that guest (its idle frame).
func _sticker_tex(id: String) -> Texture2D:
	if not id.begins_with("sticker_"):
		return null
	return _guest_sprite_tex(id.substr(8))

func _guest_sprite_tex(k: String) -> Texture2D:
	var g = main.get("room_guests") if main != null else null
	if g == null or g.gs == null:
		return null
	if not g.gs.has_kind(k):
		g.gs.request(k, true)
	var sel: Dictionary = g.gs.strip_for(k, "idle" if g.gs.has_anim(k, "idle") else "walk", "S")
	if sel.is_empty() or (sel["strip"] as Dictionary).get("tex") == null:
		return null
	var at := AtlasTexture.new()
	at.atlas = sel["strip"]["tex"]
	at.region = Rect2(0, 0, float(g.gs.cell), float(g.gs.cell))
	return at

func sticker_owned(kind: String) -> bool:
	return str(_keepsake_info("sticker_" + kind).get("date", "")) != ""

func _keepsake_info(id: String) -> Dictionary:
	for k in life.get("keepsakes", []):
		if typeof(k) == TYPE_DICTIONARY and str(k.get("id", "")) == id:
			return k
	return {"id": id}

## Review r3 UX: keepsakes are Buttons; a tap opens a small detail popover (no id tooltip).
const KEEPSAKE_VISUAL_DP := 35.0
const KEEPSAKE_GAP_DP := 9.0
func _keepsake_icon(id: String, got: bool) -> Control:
	var c := Button.new()
	c.name = "Keepsake_" + (id if id != "" else "empty")
	c.flat = true
	c.focus_mode = Control.FOCUS_NONE
	# round F UX: ~35 dp visual inside a 48 dp hit area (slots sit KEEPSAKE_GAP_DP apart)
	var side := ScreenLayout.touch(48)
	c.custom_minimum_size = Vector2(side, side)
	c.disabled = id == ""
	c.set_meta("visual", ScreenLayout.dp(KEEPSAKE_VISUAL_DP))
	c.draw.connect(func():
		var ctr := c.size * 0.5
		var rad := ScreenLayout.dp(KEEPSAKE_VISUAL_DP) * 0.5
		var col := Color(0.98, 0.78, 0.84) if got else Color(0.9, 0.88, 0.88)
		c.draw_circle(ctr, rad, col)
		c.draw_arc(ctr, rad, 0, TAU, 32, Color(0.85, 0.6, 0.7) if got else Color(0.75, 0.72, 0.72), maxf(1.0, ScreenLayout.dp(1.5)), true)
		var stk := _sticker_tex(id) if got else null
		if stk != null:
			# review round N P3 12: a species sticker shows the guest itself, die-cut on white
			c.draw_circle(ctr, rad * 0.92, Color(1, 1, 1))
			c.draw_arc(ctr, rad * 0.92, 0, TAU, 32, Color(0.85, 0.6, 0.7), maxf(1.0, ScreenLayout.dp(1.5)), true)
			var sz := rad * 1.9
			c.draw_texture_rect(stk, Rect2(ctr - Vector2(sz, sz) * 0.5 + Vector2(0, -rad * 0.08), Vector2(sz, sz)), false)
		elif got:
			# placeholder glyph (no new art): a small star
			var pts := PackedVector2Array()
			for i in 10:
				var r := rad * (0.5 if i % 2 == 0 else 0.21)
				var a := -PI / 2 + TAU * float(i) / 10.0
				pts.append(ctr + Vector2(cos(a), sin(a)) * r)
			c.draw_colored_polygon(pts, Color(1, 0.95, 0.7))
		else:
			var qs := int(rad * 1.1)
			c.draw_string(ThemeDB.fallback_font, ctr + Vector2(-qs * 0.28, qs * 0.36), "?", HORIZONTAL_ALIGNMENT_LEFT, -1, qs, MUTED))
	if id != "":
		c.pressed.connect(func(): show_keepsake(id, got, c.get_global_rect()))
	return c

var keepsake_pop: PanelContainer
func show_keepsake(id: String, got: bool, at: Rect2) -> void:
	hide_keepsake()
	var w := _w2()
	var k := _keepsake_info(id)
	keepsake_pop = PanelContainer.new()
	keepsake_pop.name = "KeepsakePopover"
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 1, 1, 0.98)
	sb.set_corner_radius_all(14)
	sb.border_color = Color(PLUM, 0.6)
	sb.set_border_width_all(2)
	for side in ["left", "right", "top", "bottom"]:
		sb.set("content_margin_" + side, 12)
	keepsake_pop.add_theme_stylebox_override("panel", sb)
	var v := VBoxContainer.new()
	keepsake_pop.add_child(v)
	var n := _label(19)
	n.name = "Name"
	n.text = str(k.get("nameEn" if english else "name", "")) if got else "???"
	v.add_child(n)
	var hnt := _wrap(15, str(k.get("hintEn" if english else "hint", "")), 300)
	hnt.name = "Hint"
	v.add_child(hnt)
	if got and str(k.get("date", "")) != "":
		var d := _label(12)
		d.text = w["keepsake_date"] % _short_date(str(k.get("date", "")))
		d.add_theme_color_override("font_color", MUTED)
		v.add_child(d)
	keepsake_pop.mouse_filter = Control.MOUSE_FILTER_STOP
	keepsake_pop.gui_input.connect(func(ev):
		if ev is InputEventMouseButton and ev.pressed:
			hide_keepsake())
	card.get_parent().add_child(keepsake_pop)
	keepsake_pop.reset_size()
	var sz := keepsake_pop.get_combined_minimum_size()
	var vs: Vector2 = get_viewport().get_visible_rect().size
	var pos := Vector2(at.get_center().x - sz.x * 0.5, at.position.y - sz.y - 8.0)
	if pos.y < 8.0:
		pos.y = at.end.y + 8.0
	# review r4: inside the notebook card when it fits, else on screen
	var lo := Vector2(8, 8)
	var hi := (vs - sz - Vector2(8, 8)).max(lo)
	if card != null and card.is_visible_in_tree():
		var cr: Rect2 = card.get_global_rect().grow(-10.0)
		if cr.size.x >= sz.x:
			lo.x = maxf(lo.x, cr.position.x)
			hi.x = maxf(lo.x, minf(hi.x, cr.end.x - sz.x))
	keepsake_pop.position = pos.clamp(lo, hi).floor()

func hide_keepsake() -> void:
	if keepsake_pop != null and is_instance_valid(keepsake_pop):
		keepsake_pop.queue_free()
	keepsake_pop = null

## Review r3: no coin promise when this week's story coins are already paid.
func story_progress_text(q: Dictionary) -> String:
	var w := _w2()
	var read := int(q.get("read", 0))
	var total := int(q.get("total", 7))
	if bool(q.get("weekPaid", false)) or bool(q.get("rewarded", false)):
		return w["story_progress_paid"] % [read, total]
	return w["story_progress"] % [read, total, int(q.get("reward", 60))]

func _render_collect() -> void:
	var w := _w2()
	title_label.text = w["collect_title"]
	if reread_id != "":
		_render_reread()
		return
	# review r3: no scroll inside the scroll: the collection lays out straight in the card body
	var box := VBoxContainer.new()
	box.name = "CollectBox"
	box.add_theme_constant_override("separation", 8)
	box.custom_minimum_size.x = ScreenLayout.w(560)
	body.add_child(box)
	_render_reread_list(box)
	var ks: Array = life.get("keepsakes", [])
	var got := ks.filter(func(k): return k.has("date"))
	# shelf (6 slots)
	var sh := _label(19)
	sh.text = w["shelf"]   # review fix: the placeholder state is internal, never shown to the user
	box.add_child(sh)
	var shelf: Array = life.get("shelf", [])
	var srow := HBoxContainer.new()
	srow.name = "Shelf"
	srow.add_theme_constant_override("separation", int(ceilf(ScreenLayout.dp(KEEPSAKE_GAP_DP))))
	for i in 6:
		var id := str(shelf[i]) if i < shelf.size() else ""
		srow.add_child(_keepsake_icon(id, id != ""))
	box.add_child(srow)
	if shelf.is_empty():
		box.add_child(_wrap(15, w["shelf_empty"], 540))
	# keepsakes
	var kh := _label(19)
	kh.text = w["keepsakes"] % [got.size(), ks.size()]
	kh.name = "KeepsakeCount"
	box.add_child(kh)
	var grid := GridContainer.new()
	grid.name = "Keepsakes"
	grid.columns = 2
	grid.add_theme_constant_override("h_separation", int(ceilf(ScreenLayout.dp(KEEPSAKE_GAP_DP))) + 1)
	grid.add_theme_constant_override("v_separation", int(ceilf(ScreenLayout.dp(KEEPSAKE_GAP_DP))))
	for k in ks:
		var has: bool = k.has("date")
		var cell := HBoxContainer.new()
		cell.add_child(_keepsake_icon(str(k.get("id", "")), has))
		var txt := _wrap(15, "%s\n%s" % [str(k.get("nameEn" if english else "name", "")) if has else "???", str(k.get("hintEn" if english else "hint", ""))], 210)
		if not has:
			txt.add_theme_color_override("font_color", MUTED)
		cell.add_child(txt)
		grid.add_child(cell)
	box.add_child(grid)
	# review r4: souvenirs special guest visits brought
	var svs: Array = life.get("souvenirs", [])
	if not svs.is_empty():
		var svh := _label(19)
		svh.name = "SouvenirsTitle"
		svh.text = _t()["souvenirs_title"]
		box.add_child(svh)
		for sv in svs:
			var sl := _wrap(15, "• %s  (%s)" % [str(sv.get("nameEn" if english else "name", "")), _short_date(str(sv.get("date", "")))], 540)
			sl.name = "Souvenir_" + str(sv.get("id", ""))
			box.add_child(sl)
	# review r2: how to invite each guest (existing furniture), visits and the next gift
	var lures: Array = life.get("lures", [])
	if not lures.is_empty():
		var t := _t()
		var lh := _label(19)
		lh.name = "LuresTitle"
		lh.text = t["lures_title"]
		box.add_child(lh)
		var met: Array = main.room_guests.eligible() if main != null and main.room_guests != null else []
		for lu in lures:
			var k := str(lu.get("kind", ""))
			box.add_child(guest_row(lu, k in met))
	# goals
	var goals: Array = life.get("goals", [])
	var done := goals.filter(func(g): return g.has("date"))
	var gh := _label(19)
	gh.text = w["goals"] % [done.size(), goals.size()]
	gh.name = "GoalCount"
	box.add_child(gh)
	var names: Array = goals.map(func(g): return ("✓ " if g.has("date") else "○ ") + str(g.get("nameEn" if english else "name", "")))
	box.add_child(_wrap(15, "\n".join(names), 540))
	# memory book
	var mem: Array = life.get("memory", [])
	if mem.is_empty():
		box.add_child(_wrap(15, w["memory_none"], 540))
	else:
		var m: Dictionary = mem[0]
		var mh := _label(19)
		mh.name = "MemoryTitle"
		var parts := str(m.get("month", "")).split("-")
		mh.text = w["memory"] % ("%s/%s" % [parts[1], parts[0]] if parts.size() == 2 else str(m.get("month", "")))
		box.add_child(mh)
		box.add_child(_wrap(15, w["memory_line"] % [int(m.get("visits", 0)), int(m.get("care", 0)), int(m.get("photos", 0)), int(m.get("guests", 0)), int(m.get("stories", 0))], 540))
		if not bool(m.get("opened", false)):
			var ob := _button(w["memory_open"], 160)
			ob.name = "MemoryOpen"
			ob.pressed.connect(func():
				if _home_life() != null:
					_home_life().open_memory(str(m.get("month", ""))))
			box.add_child(ob)

## Review round J U2: a soft album icon: a pastel disc with a filled heart / gift / star, no outline.
class SoftIcon extends Control:
	var kind := "heart"
	func _draw() -> void:
		var c := size * 0.5
		var r := minf(size.x, size.y) * 0.34
		draw_circle(c, r, Color(1.0, 0.9, 0.92, 0.9))
		draw_circle(c + Vector2(-r * 0.25, -r * 0.3), r * 0.55, Color(1, 1, 1, 0.35))
		var col := Color(0.93, 0.55, 0.64)
		var s := r * 0.5
		match kind:
			"gift":
				col = Color(0.62, 0.74, 0.9)
				draw_rect(Rect2(c + Vector2(-s, -s * 0.5), Vector2(s * 2, s * 1.4)), col)
				draw_rect(Rect2(c + Vector2(-s * 1.1, -s * 0.85), Vector2(s * 2.2, s * 0.45)), col.lightened(0.15))
				draw_rect(Rect2(c + Vector2(-s * 0.15, -s * 0.85), Vector2(s * 0.3, s * 1.75)), Color(0.96, 0.75, 0.5))
			"star":
				col = Color(0.96, 0.78, 0.42)
				var pts := PackedVector2Array()
				for i in 10:
					var rr := s * (1.15 if i % 2 == 0 else 0.5)
					var ang := -PI / 2.0 + i * PI / 5.0
					pts.append(c + Vector2(cos(ang), sin(ang)) * rr)
				draw_colored_polygon(pts, col)
			_:
				draw_circle(c + Vector2(-s * 0.48, -s * 0.2), s * 0.56, col)
				draw_circle(c + Vector2(s * 0.48, -s * 0.2), s * 0.56, col)
				draw_colored_polygon(PackedVector2Array([c + Vector2(-s * 1.02, -s * 0.05), c + Vector2(s * 1.02, -s * 0.05), c + Vector2(0, s * 0.95)]), col)
				draw_circle(c + Vector2(-s * 0.62, -s * 0.38), s * 0.16, Color(1, 1, 1, 0.55))
