## Review round 2 (t283u): the daily loop and the "moments" layer, all code-drawn (no new art).
##   checklist   "Việc nhỏ x/3 · ước y/1" chip -> today's tasks + the no-coin wish, "Làm ngay"
##   micro       a 3-5 s touch moment before a care outcome: hold to pour tea, tap in rhythm to
##               stir, pick 1 of 3 books (teddy / sit go straight to the outcome)
##   outcomes    Kotlin rolls normal / special / secret; special = rare line + room trace,
##               secret = a diary page unlocks
##   proposals   once or twice a session Asa offers a care moment (accepting skips the cooldown)
##   gifts       a guest's milestone gift sparkles on the rug until tapped
##   away        "Lúc bạn vắng…" message + paw prints for visits computed by Kotlin offline
##   return      "Hôm nay Asa đã…" card once a day
## Kotlin stays authoritative: everything here only shows `life` and asks with event.ui.
class_name RoomR2
extends CanvasLayer

const MICRO_MAX_S := 5.0
const MICRO_MIN_S := 3.0
const POUR_S := 1.6
const BEAT_S := 0.6
## Round G GAME 3: +-0.11 s (a 0.22 s window, was 0.1) measured after TOUCH_LATENCY_S (a tap lands
## that much after the finger meant it); a miss drops one hit instead of resetting; 8 s per stir turn.
const BEAT_WINDOW := 0.11
const TOUCH_LATENCY_S := 0.04
const STIR_TURN_S := 8.0
const TEA_PERFECT := 0.03          # within 0.03 of the line = hoàn hảo, within TEA_TOL = rất tốt
const HUG_BEAT_WINDOW := 0.15      # release within this of the heartbeat = hoàn hảo
const READ_GLOW_S := 0.9           # (round G; round H: the book is picked first, then a page turn)
## Round H GAME 1: read = pick a book, then turn the page on the beat (a page pulse every BEAT_S);
## the page turn within BEAT_WINDOW = hoàn hảo, else rất tốt; no turn in READ_PAGE_MAX_S = rất tốt.
const READ_PAGE_MAX_S := 3.6
## Round H GAME 1: per-moment tea: pour speed within ±20 % and the line between 0.70 and 0.85
## (seeded by the day and the cup count); a release is read TOUCH_LATENCY_S early (the finger
## lifted before the event arrived), so the cup stops where the player let go.
const TEA_LINE_MIN := 0.70
const TEA_LINE_MAX := 0.85
const POUR_VARY := 0.2
const TIERS := ["good", "great", "perfect"]
const TEA_LINE := 0.78             # round F GAME: stop pouring at the line on the cup
const TEA_TOL := 0.07
const TEA_MIN_POUR := 0.15
const HUG_ZOOM := 1.3              # round F art: closer camera while Asa hugs (hides the teddy swap)
const REVEAL_S := 0.6
const STIR_HITS := 4
const PROPOSE_FIRST_S := 45.0
const PROPOSE_GAP_S := 150.0
const PROPOSE_SHOW_S := 10.0
const MICRO_KINDS := ["tea", "cook", "read", "teddy", "sit"]
const HUG_S := 1.8                 # review r4: hold this long to fill the heart meter
const TALK_POOLS := ["hobby", "now", "weather"]   # review r4: sit offers 3 topics from existing pools
const T_VI := {"list_title": "Việc nhỏ hôm nay", "do_now": "Làm ngay", "done": "Xong", "done_label": "✓ Đã xong", "close": "Đóng", "reward": "+%d xu",
	"perfect": "Hoàn hảo! Asa vui lắm", "wish_row": "Asa mong %s", "wish_free": "để Asa vui",
	"cancel": "Thôi", "pour_p": "Đã rót %d%%", "stir_p": "Khuấy %d/%d lần", "pick_p": "Chạm vào một cuốn",
	"notice_trace": "Có dấu vết khách nhỏ đó, chạm vào xem nha", "no_guest_now": "Bé khách chưa ghé, lát nữa Asa gọi bạn nha",
	"notes": ["Mẩu giấy của Asa: Hôm nay nhớ uống đủ nước nha.", "Mẩu giấy của Asa: Asa để dành cho bạn một chỗ ngồi êm.", "Mẩu giấy của Asa: Bạn làm tốt lắm rồi, nghỉ chút nha.", "Mẩu giấy của Asa: Cây ngoài cửa sổ vừa ra lá mới.", "Mẩu giấy của Asa: Tối nay mình đọc truyện cùng nhau nha."],
	"summon": "%s sắp ghé đó, đợi chút nha", "host_error": "Asa chưa lưu được, thử lại sau nha",
	"pour": "Giữ để rót, thả tay ở vạch",
	"tier_good": "Tốt!", "tier_great": "Rất tốt!", "tier_perfect": "Hoàn hảo!", "hug_g": "Thả tay theo nhịp tim", "read_g": "Chọn một cuốn sách", "page_g": "Lật trang đúng nhịp", "stir": "Chạm theo nhịp để khuấy", "pick": "Chọn một cuốn sách cùng đọc",
	"books": ["Truyện cổ tích", "Sách về cây", "Thơ buổi tối"],
	"hug": "Giữ để ôm gấu thật chặt", "hug_p": "Ôm chặt %d%%", "talk": "Mình nói chuyện gì nhỉ?", "talk_p": "Chạm vào một chuyện",
	"topics": ["Sở thích của Asa", "Bây giờ thế nào", "Thời tiết hôm nay"],
	"guest_trace": {"cat": "Dấu chân bé mèo còn trên sàn nè.", "rabbit": "Bé thỏ để lại mấy dấu chân nhỏ xíu.", "bird": "Bạn chim để quên một chiếc lông nè.", "puppy": "Cún con để lại dấu chân lấm tấm nè.", "hamster": "Bé hamster rơi mấy vỏ hạt hướng dương nè.", "gift": "Có một món quà nhỏ ai để lại nè.", "squirrel": "Bé sóc làm rơi một vỏ hạt dẻ nè."},
	"trace_hint": "Nhìn trên sàn kìa.",
	"souvenir": "Khách đặc biệt! %s mang tặng: %s",
	"special": "Khoảnh khắc đặc biệt: kỷ niệm thêm ấm áp", "secret": "Mở khóa trang sổ tay bí mật: %s",
	"yes": "Được nè", "later": "Để sau", "propose": "Mình %s cùng nhau nhé?",
	"suggest": "Việc này để lát nữa nha. Hay mình %s?", "away": "Lúc bạn vắng, %s đã ghé chơi đó.", "and": " và ",
	"gift": "%s để lại quà: +%d xu", "gift_weekly": "Quà cuối tuần vì đón 3 bạn nhỏ: +%d xu", "gift_taste": "%s thích món đồ tuần này, để lại quà: +%d xu", "no_guest": "Chưa có khách. %s", "no_plant": "Đặt một chậu cây để cùng tưới nha.",
	"op_failed": "Mất kết nối với ứng dụng, thử lại sau nha",
	"guests": {"cat": "bé mèo", "rabbit": "bé thỏ", "bird": "bạn chim", "puppy": "cún con", "hamster": "bé hamster", "squirrel": "bé sóc"},
	"care_verb": {"tea": "pha trà", "cook": "nấu một món", "teddy": "ôm gấu bông", "read": "đọc sách", "sit": "ngồi cạnh nhau"}}
const T_EN := {"list_title": "Today's little tasks", "do_now": "Do it", "done": "Done", "done_label": "✓ Done", "close": "Close", "reward": "+%d coins",
	"perfect": "Perfect! Asa is so happy", "wish_row": "Asa wishes for %s", "wish_free": "just for Asa",
	"cancel": "Not now", "pour_p": "Poured %d%%", "stir_p": "Stirred %d/%d", "pick_p": "Tap a book",
	"notice_trace": "A little guest left a trace, tap it", "no_guest_now": "No guest yet, Asa will call you later",
	"notes": ["Asa's note: Remember to drink some water today.", "Asa's note: I saved you a comfy seat.", "Asa's note: You're doing great, take a little rest.", "Asa's note: The tree by the window has a new leaf.", "Asa's note: Let's read a story together tonight."],
	"summon": "%s is on the way, wait a moment", "host_error": "Asa couldn't save that, try again later",
	"pour": "Hold to pour, let go at the line",
	"tier_good": "Good!", "tier_great": "Great!", "tier_perfect": "Perfect!", "hug_g": "Let go on the heartbeat", "read_g": "Pick a book", "page_g": "Turn the page on the beat", "stir": "Tap in rhythm to stir", "pick": "Pick a book to read together",
	"books": ["Fairy tales", "A plant book", "Evening poems"],
	"hug": "Hold to give the teddy a big hug", "hug_p": "Hug %d%%", "talk": "What shall we talk about?", "talk_p": "Tap a topic",
	"topics": ["Asa's hobbies", "How it's going", "Today's weather"],
	"guest_trace": {"cat": "The kitty's paw prints are still on the floor.", "rabbit": "The bunny left tiny footprints.", "bird": "The bird left a feather behind.", "puppy": "The puppy left muddy little paw prints.", "hamster": "The hamster dropped some sunflower shells.", "gift": "Someone left a little gift.", "squirrel": "The squirrel dropped an acorn shell."},
	"trace_hint": "Look at the floor.",
	"souvenir": "A special guest! %s brought: %s",
	"special": "A special moment: a warmer keepsake", "secret": "Secret notebook page unlocked: %s",
	"yes": "Sure", "later": "Later", "propose": "Shall we %s together?",
	"suggest": "Let's do that a bit later. How about we %s?", "away": "While you were away, %s came to visit.", "and": " and ",
	"gift": "%s left a gift: +%d coins", "gift_weekly": "Weekend gift for hosting 3 friends: +%d coins", "gift_taste": "%s loved this week's decor and left a gift: +%d coins", "no_guest": "No guest yet. %s", "no_plant": "Place a plant to water together.",
	"op_failed": "Lost the connection to the app, try again later",
	"guests": {"cat": "the kitty", "rabbit": "the bunny", "bird": "the little bird", "puppy": "the puppy", "hamster": "the hamster", "squirrel": "the squirrel"},
	"care_verb": {"tea": "make tea", "cook": "cook something", "teddy": "hug the teddy", "read": "read", "sit": "sit together"}}

var main
var english := false
var dimmer: ColorRect
var checklist: PanelContainer
var list_box: VBoxContainer
var micro: PanelContainer
var micro_box: VBoxContainer
var gauge: Control
var proposal: PanelContainer
var gift_node: Node2D
# micro state
var micro_kind := ""
var micro_t := 0.0
var micro_progress := 0.0
var micro_hits := 0
var micro_holding := false
var micro_choice := -1
var micro_result := {}
## Review r3: the micro-moment now plays BEFORE the CARE request (so its quality and the picked
## book reach Kotlin). While [micro_waiting] the result is not known yet.
var micro_waiting := false
var micro_proposed := false
var awaiting_care := ""            # CARE sent from a finished micro, answer pending
var micro_progress_label: Label
var _hug_wait := 0.0
var talks: Array = []              # review r4 tests: pools Asa answered from in the sit talk
var normal_lines: Array = []       # review r4 tests: line ids said after a normal outcome
var care_waits := 0                # review r4 tests: care_wait said after a rejected moment
var cancels := 0
var sent_quality: Array = []       # tests: [kind, quality, choice]
var _beat_t := 0.0
var _beat_flash := 0.0
# proposals
var proposals_made := 0
var proposal_kind := ""
var _propose_t := 0.0
var _proposal_left := 0.0
# once-per-session flags
var away_shown := false
var return_shown := false
var _away_wait := -1.0
var _return_wait := -1.0
# tests / previews
var outcomes: Array = []           # [kind, moment]
var routes: Array = []             # actions routed from the checklist
var haptics := 0
var gift_opened: Array = []

func _t() -> Dictionary:
	return T_EN if english else T_VI

func setup(p_main) -> void:
	main = p_main

func set_locale(loc: String) -> void:
	english = loc.begins_with("en")

func _ready() -> void:
	layer = 18
	dimmer = ColorRect.new()
	dimmer.name = "R2Dimmer"
	dimmer.color = Color(0.22, 0.12, 0.22, 0.28)
	dimmer.set_anchors_preset(Control.PRESET_FULL_RECT)
	dimmer.mouse_filter = Control.MOUSE_FILTER_STOP
	dimmer.visible = false
	dimmer.gui_input.connect(func(ev):
		if ev is InputEventMouseButton and ev.pressed:
			close_checklist())
	add_child(dimmer)
	checklist = _panel("Checklist")
	list_box = VBoxContainer.new()
	list_box.add_theme_constant_override("separation", 8)
	checklist.add_child(list_box)
	micro = _panel("Micro")
	micro_flat = micro.get_theme_stylebox("panel")
	micro_box = VBoxContainer.new()
	micro_box.add_theme_constant_override("separation", 8)
	micro_box.alignment = BoxContainer.ALIGNMENT_CENTER
	micro.add_child(micro_box)
	proposal = _panel("Proposal")

## Review round J ART: the tea moment's panel is the hand-drawn tea card (UiBars 9-slice, content
## margins 18 / 12 set explicitly); cook / teddy / the other panels keep the shared flat style.
var micro_flat: StyleBox = null
var micro_styled := ""   # tests: "tea" while the painted card is on
func _style_micro(kind: String) -> void:
	if micro == null:
		return
	# the variant is chosen from the real on-screen size when the card draws (UiBars.draw_nine)
	if kind == "tea" and UiBars.paint_panel(micro, "ui_tea_panel_9s", 18.0, 12.0):
		micro_styled = "tea"
	elif micro_styled != "":
		UiBars.unpaint_panel(micro, micro_flat)
		micro_styled = ""

func _panel(nm: String) -> PanelContainer:
	var p := PanelContainer.new()
	p.name = nm
	p.visible = false
	p.mouse_filter = Control.MOUSE_FILTER_STOP
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 0.97, 0.95, 0.98)
	sb.set_corner_radius_all(24)
	sb.border_color = Color(0.9, 0.65, 0.74, 0.9)
	sb.set_border_width_all(2)
	sb.content_margin_left = 18
	sb.content_margin_right = 18
	sb.content_margin_top = 12
	sb.content_margin_bottom = 12
	sb.shadow_color = Color(0.3, 0.15, 0.3, 0.18)
	sb.shadow_size = 8
	p.add_theme_stylebox_override("panel", sb)
	add_child(p)
	return p

func _label(px: int, text := "") -> Label:
	var l := Label.new()
	l.text = text
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	l.add_theme_font_size_override("font_size", ScreenLayout.type(px))
	l.add_theme_color_override("font_color", RoomHud.INK)
	return l

func _button(text: String, w := 0.0, on := true) -> Button:
	var b := Button.new()
	b.text = text
	b.focus_mode = Control.FOCUS_NONE
	b.custom_minimum_size = Vector2(ScreenLayout.w(w) if w > 0.0 else 0.0, ScreenLayout.touch(52))
	b.add_theme_font_size_override("font_size", ScreenLayout.type(19))
	# round F UX: secondary ("Để sau", "Thôi") is outlined cream with plum text; grey = disabled only
	if on:
		UiKit.style_primary(b)
	else:
		UiKit.style_secondary(b)
	b.pressed.connect(func():
		if main != null and main.home_sfx != null:
			main.home_sfx.play("click"))
	return b

func _view() -> Vector2:
	if main != null and main.layout != null:
		return main.layout.view
	return get_viewport().get_visible_rect().size if get_viewport() != null else Vector2(1280, 720)

func _ctl():
	return main.asa_controller() if main != null and main.has_method("asa_controller") else null

func _life() -> Dictionary:
	return main.home_life.life if main != null and main.home_life != null else {}

func is_busy() -> bool:
	return (checklist != null and checklist.visible) or (micro != null and micro.visible) or (proposal != null and proposal.visible)

func haptic() -> void:
	haptics += 1
	if main != null and (main.home_sfx == null or main.home_sfx.enabled):
		main.send_event("event.ui", {"action": "HAPTIC", "kind": "done"})

# ---------------------------------------------------------------- checklist

func open_checklist() -> void:
	if main != null and main.room_companion != null and main.room_companion.is_open():
		main.room_companion.close()
	if main != null and main.care_menu != null:
		main.care_menu.close()
	_build_checklist()
	dimmer.visible = true
	checklist.visible = true
	_place_center(checklist)
	if main != null and main.has_method("hide_asa_speech"):
		main.hide_asa_speech()

func close_checklist() -> void:
	checklist.visible = false
	dimmer.visible = false

func is_checklist_open() -> bool:
	return checklist != null and checklist.visible

func _build_checklist() -> void:
	for c in list_box.get_children():
		list_box.remove_child(c)
		c.queue_free()
	var t := _t()
	var title := _label(26, t["list_title"])
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	list_box.add_child(title)
	var l := _life()
	var tasks: Array = l.get("tasks", [])
	if tasks.is_empty() and main != null and main.room_companion != null:
		tasks = main.room_companion.presence.get("tasks", [])
	for tk in tasks:
		if typeof(tk) != TYPE_DICTIONARY:
			continue
		var done := bool(tk.get("done", false))
		list_box.add_child(_row("Task_" + str(tk.get("id", "")), ("✓ " if done else "○ ") + str(tk.get("nameEn" if english else "name", "")),
			t["reward"] % int(tk.get("reward", 0)), done, str(tk.get("action", "none"))))
	var w: Dictionary = l.get("wish", {})
	if not w.is_empty():
		list_box.add_child(HSeparator.new())
		var done := bool(w.get("done", false))
		var wr := int(w.get("reward", 0))
		list_box.add_child(_row("Wish", ("✓ " if done else "♡ ") + t["wish_row"] % str(w.get("nameEn" if english else "name", "")),
			t["reward"] % wr if wr > 0 else t["wish_free"], done, str(w.get("action", "none"))))
	var close := _button(t["close"], 150.0)
	close.name = "Close"
	close.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
	close.pressed.connect(close_checklist)
	list_box.add_child(close)

func _row(nm: String, text: String, right: String, done: bool, action: String) -> HBoxContainer:
	var t := _t()
	var r := HBoxContainer.new()
	r.name = nm
	r.add_theme_constant_override("separation", 12)
	var l := _label(19, text)
	l.custom_minimum_size.x = ScreenLayout.w(330)
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	l.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	if done:
		l.add_theme_color_override("font_color", RoomHud.OK_GREEN)
	r.add_child(l)
	var rl := _label(16, right)
	rl.add_theme_color_override("font_color", RoomHud.REWARD_GOLD if not done else Color(0.29, 0.48, 0.35))
	rl.size_flags_vertical = Control.SIZE_SHRINK_CENTER
	r.add_child(rl)
	if done:
		# review r3 UX: a finished row is a quiet label, not a greyed button
		var dl := _label(16, t["done_label"])
		dl.name = "DoneLabel"
		dl.add_theme_color_override("font_color", RoomHud.OK_GREEN)
		dl.size_flags_vertical = Control.SIZE_SHRINK_CENTER
		dl.custom_minimum_size.x = ScreenLayout.w(130.0)
		dl.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		r.add_child(dl)
		return r
	var b := _button(t["do_now"], 130.0, true)
	b.name = "Do"
	b.disabled = action == "none"
	b.pressed.connect(route.bind(action))
	r.add_child(b)
	return r

## "Làm ngay": go straight to the thing that completes the task.
func route(action: String) -> void:
	routes.append(action)
	close_checklist()
	var ctl = _ctl()
	var t := _t()
	if action.begins_with("care_"):
		if main.care_menu != null:
			main.care_menu.choose(action.substr(5))
		return
	match action:
		"talk":
			if ctl != null:
				ctl._on_asa_tapped()
		"arrange":
			if main.editor != null and not main.editor.session.enabled:
				main.editor.toggle_edit()
		"photo":
			main.enter_photo_mode()
		"water":
			if ctl == null or not ctl.go_water():
				main.room_hud.toast(t["no_plant"])
		"pet":
			var g = main.room_guests
			if g != null and g.phase == "stay":
				main.pet_guest()
			elif g != null and g.has_method("can_summon") and g.can_summon():
				# round F: "Làm ngay" never summons a guest any more (the pet task only shows with one)
				main.room_hud.toast(t["no_guest_now"], 3.0)
			else:
				var hint := ""
				for lu in _life().get("lures", []):
					if str(lu.get("kind", "")) == "cat":
						hint = str(lu.get("textEn" if english else "text", ""))
				main.room_hud.toast(t["no_guest"] % hint, 3.2)
		"story":
			main._open_companion("story")
		"notice":
			notice()

## Round F: the "notice" task (replaces "Ghé nhà"): point at a guest's trace when one is there
## (tapping it completes the task), otherwise Asa leaves a little note that completes it.
var notes_read := 0
func notice() -> String:
	var t := _t()
	if main.room_traces != null and main.room_traces.first_away_point() != null:
		if main.room_hud != null:
			main.room_hud.point_at(func(): return main.room_traces.first_away_point())
			main.room_hud.toast(t["notice_trace"], 3.0)
		return "trace"
	var notes: Array = t["notes"]
	var line := str(notes[(HomeClock.date_string().hash() & 0x7fffffff) % notes.size()])
	var ctl = _ctl()
	if ctl != null and ctl.speech != null and not ctl.away:
		ctl.speech.say(line, ctl.asa)
	elif main.room_hud != null:
		main.room_hud.toast(line, 3.0)
	notes_read += 1
	if main.home_life != null:
		main.home_life.event("notice")
	_sparkle_asa(3)
	return "note"

static func _cap(x: String) -> String:
	return x.substr(0, 1).to_upper() + x.substr(1) if x != "" else x

func _place_center(p: Control) -> void:
	var vs := _view()
	p.reset_size()
	var sz := p.get_combined_minimum_size()
	p.size = sz
	var pos := ((vs - sz) * 0.5).max(Vector2(16, 16))
	# review r4: centred in the free band between the top chips and the dock / chevron tab
	var hud = main.room_hud if main != null else null
	if hud != null:
		var top: float = hud.status_rect().end.y + 8.0 if hud.status_bar != null and hud.status_bar.visible else 16.0
		var bottom := vs.y - 16.0
		if hud.dock != null and hud.dock.is_visible_in_tree():
			bottom = minf(bottom, hud.dock_rect().position.y - 8.0)
		if hud.btn_collapse != null and hud.btn_collapse.is_visible_in_tree():
			bottom = minf(bottom, hud.btn_collapse.get_global_rect().position.y - 8.0)
		if bottom - top >= sz.y:
			pos.y = top + (bottom - top - sz.y) * 0.5
		pos = hud.place_panel(pos, sz, vs)
	p.position = pos.floor()

# ---------------------------------------------------------------- task completion juice

## Called with every life.update result (after RoomCareMenu.on_result).
func on_result(r: Dictionary) -> void:
	if not (r.get("justTasks", []) as Array).is_empty():
		haptic()
		if main != null and main.room_hud != null and main.room_hud.tasks_chip != null:
			var chip: Button = main.room_hud.tasks_chip
			if main.room_juice != null and chip.visible:
				main.room_juice.hearts(chip.get_global_rect().get_center(), 6)
				if main.room_hud.jar_chip != null and int(r.get("coins", 0)) > 0:
					main.room_juice.coins(chip.get_global_rect().get_center(), main.room_hud.jar_chip.get_global_rect().get_center(), 6)
	var gift: Dictionary = r.get("gift", {})
	if not gift.is_empty() and bool(gift.get("opened", false)):
		_on_gift_opened(gift)
	# round H: the tree's chapters are told by main; round L UX P3 3: the Tết chapter has its own
	# card (title + text), so the bubble does not repeat its title
	if not (r.get("story", []) as Array).is_empty() and not str(r.get("kind", "")) in ["xmas_hang", "xmas_star", "tet_lixi"]:
		show_story(r.get("story", []))
	on_souvenir(r)
	if is_checklist_open():
		_build_checklist()
		_place_center(checklist)

# ---------------------------------------------------------------- care micro-interactions

## Accepted care [kind]: a short touch moment, then the outcome Kotlin rolled.
func start_care(kind: String, r: Dictionary) -> void:
	micro_result = r
	if not kind in MICRO_KINDS or (main != null and main.reduced_motion):
		_finish_outcome(kind, r)
		return
	micro_kind = kind
	_style_micro(kind)
	micro_t = 0.0
	micro_progress = 0.0
	micro_hits = 0
	micro_choice = -1
	micro_holding = false
	tea_stopped = false
	stir_misses = 0
	hug_on_beat = false
	hug_released = false
	read_on_glow = false
	read_page_t = -1.0
	read_turned = false
	stir_last_beat = -99
	tea_line_buzzed = false
	if kind == "tea":
		_seed_tea()
	reveal_t = -1.0
	_beat_t = 0.0
	_build_micro()
	micro.visible = true
	if kind == "tea":
		face_tea_table()
	_place_micro()

## Round H GAME 1: this cup's line and pour speed, from the day and the cup count.
func _seed_tea() -> void:
	tea_cups += 1
	var hx := ("%s|tea|%d" % [HomeClock.date_string(), tea_cups]).sha256_text()
	var a := float(hx.substr(0, 4).hex_to_int()) / 65535.0
	var b := float(hx.substr(4, 4).hex_to_int()) / 65535.0
	tea_line = snappedf(lerpf(TEA_LINE_MIN, TEA_LINE_MAX, a), 0.01)
	pour_s = POUR_S * lerpf(1.0 - POUR_VARY, 1.0 + POUR_VARY, b)

## Round G UX 9: Asa turns to the tea table (nearest table / kitchen / coffee piece) while she pours.
const TEA_TABLE_PREFIX := ["table_", "coffee_", "kitchen_", "side_table_", "desk_"]
var tea_faced := ""
func face_tea_table() -> String:
	tea_faced = ""
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or main == null or main.room == null:
		return ""
	var best: Variant = null
	var bd := INF
	for n in main.room.placement_nodes():
		if not n is FurnitureNode:
			continue
		var fid := str(n.furniture_id)
		if not TEA_TABLE_PREFIX.any(func(p): return fid.begins_with(p)):
			continue
		var centre := Vector2(n.tile_rect.position) + Vector2(n.tile_rect.size) * 0.5
		var d := centre.distance_to(Vector2(ctl.asa.tile))
		if d < bd:
			bd = d
			best = n
	if best == null:
		return ""
	var to := Vector2(best.tile_rect.position) + Vector2(best.tile_rect.size) * 0.5 - Vector2(ctl.asa.tile) - Vector2(0.5, 0.5)
	if to.length() > 0.1 and ctl.asa.has_method("_set_facing"):
		ctl.asa._set_facing(AsaFacing.from_vector(to, ctl.asa.facing))
	tea_faced = str(best.furniture_id)
	return tea_faced

## Review r3: a care with a touch moment starts here, before Kotlin is asked. The pose plays,
## the moment runs, and only then CARE goes out with its quality and choice.
func begin_micro(kind: String, proposed := false) -> bool:
	if not kind in MICRO_KINDS or (main != null and main.reduced_motion):
		return false
	micro_waiting = true
	micro_proposed = proposed
	_hug_wait = 0.0
	# review round J U5: a stale line (e.g. about the puppy) never hangs over the minigame
	var c0 = _ctl()
	if c0 != null and c0.speech != null:
		c0.speech.clear()
	start_care(kind, {})
	micro_waiting = true
	return true

## Review r3: "Thôi" ends the moment with nothing sent (no cooldown, no penalty).
func cancel_micro() -> void:
	if not micro_active():
		return
	cancels += 1
	micro.visible = false
	var k := micro_kind
	micro_kind = ""
	micro_waiting = false
	hug_camera(false)
	var ctl = _ctl()
	if ctl != null and ctl.asa != null and ctl.asa.mode == AsaCharacter.Mode.POSE:
		ctl.asa.stop()
	if main != null and main.care_menu != null and main.care_menu._pending == k:
		main.care_menu._pending = ""

## Round G GAME 3: three visible tiers, "good" (tốt) / "great" (rất tốt) / "perfect" (hoàn hảo);
## "ok" = the skill part was missed (still a kind outcome).
func micro_quality() -> String:
	match micro_kind:
		"sit":
			return "ok"   # round H GAME 1: a talk has no skill, so no tier
		"read":
			if micro_choice < 0:
				return "ok"
			return "perfect" if read_turned and read_on_glow else "great"
		"cook":
			if micro_hits >= STIR_HITS:
				return "perfect" if stir_misses == 0 else ("great" if stir_misses <= 2 else "good")
			return "good" if micro_hits >= 2 else "ok"
		"tea":
			var dl := absf(micro_progress - tea_line)
			if dl <= TEA_PERFECT:
				return "perfect"
			if tea_result() == "line":
				return "great"
			if tea_result() == "under" and micro_progress >= 0.5 or tea_result() == "over" and micro_progress <= 1.0:
				return "good"
			return "ok"
		"teddy":
			if micro_progress < 0.5:
				return "ok"
			if micro_progress < 0.999:
				return "good"
			return "perfect" if hug_on_beat else "great"
		_:
			return "perfect" if micro_progress >= 0.999 else "ok"

## Round G: the glowing book right now (read's light skill).
func glow_book() -> int:
	return int(floor(micro_t / READ_GLOW_S)) % 3

## Round G: how far (s) the heart is from its beat (the hug pulses at BEAT_S).
func heart_beat_off() -> float:
	var ph := fmod(_beat_t, BEAT_S)
	return minf(ph, BEAT_S - ph)

## Round F GAME: where the pour stopped: "line" (at the line), "under", or "over" (spilled).
func tea_result() -> String:
	if micro_progress > tea_line + TEA_TOL:
		return "over"
	if micro_progress >= tea_line - TEA_TOL:
		return "line"
	return "under"

func _progress_text() -> String:
	var t := _t()
	match micro_kind:
		"tea":
			return t["pour_p"] % int(round(micro_progress * 100.0))
		"cook":
			return t["stir_p"] % [micro_hits, STIR_HITS]
		"teddy":
			return t["hug_p"] % int(round(micro_progress * 100.0))
		"sit":
			return t["talk_p"]
		_:
			return t["pick_p"]

func micro_active() -> bool:
	return micro != null and micro.visible

## Round F UX: a choice panel (pick a book, a talk reply, a proposal) is open -> world bubbles hide,
## so the question shows once, in the panel.
func choice_open() -> bool:
	if micro_active() and micro_kind in ["read", "sit"]:
		return true
	return proposal != null and is_instance_valid(proposal) and proposal.visible

func _build_micro() -> void:
	for c in micro_box.get_children():
		micro_box.remove_child(c)
		c.queue_free()
	var t := _t()
	var title := _label(20, t[{"tea": "pour", "cook": "stir", "read": "read_g", "teddy": "hug_g", "sit": "talk"}[micro_kind]])
	title.name = "MicroTitle"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	micro_box.add_child(title)
	if micro_kind == "sit" and not current_talk().is_empty():
		# round E: a two-step exchange from Kotlin (life.talks): Asa asks, you pick a reply, she answers
		var tk := current_talk()
		title.text = str(tk.get("ask", ""))
		title.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		title.custom_minimum_size.x = ScreenLayout.touch(300)
		_add_micro_footer(false)
		var rrow := VBoxContainer.new()
		rrow.name = "Replies"
		rrow.add_theme_constant_override("separation", 8)
		var reps: Array = tk.get("replies", [])
		for i in reps.size():
			var rb := _button(str((reps[i] as Dictionary).get("text", "")), 300.0)
			rb.name = "Reply_%d" % i
			rb.pressed.connect(pick_reply.bind(i))
			rrow.add_child(rb)
		micro_box.add_child(rrow)
		micro_box.move_child(micro_box.get_node("MicroFooter"), -1)
		return
	if micro_kind == "sit":
		# review r4: three talk topics, Asa answers from her existing line pools
		_add_micro_footer(false)
		var trow := VBoxContainer.new()
		trow.name = "Topics"
		trow.add_theme_constant_override("separation", 8)
		for i in 3:
			var tb := _button(str(t["topics"][i]), 260.0)
			tb.name = "Topic_%d" % i
			tb.pressed.connect(pick_topic.bind(i))
			trow.add_child(tb)
		micro_box.add_child(trow)
		micro_box.move_child(micro_box.get_node("MicroFooter"), -1)
		return
	if micro_kind == "read":
		_add_micro_footer(false)
		var row := HBoxContainer.new()
		row.name = "Books"
		row.add_theme_constant_override("separation", 10)
		var tints := [Color(0.98, 0.72, 0.78), Color(0.7, 0.86, 0.72), Color(0.72, 0.78, 0.96)]
		for i in 3:
			var b := _button(str(t["books"][i]), 150.0)
			b.name = "Book_%d" % i
			var ic := HudIcon.make("book", 30)
			ic.modulate = tints[i]
			b.icon = null
			b.add_child(ic)
			b.custom_minimum_size.y = ScreenLayout.touch(96)
			for st in ["normal", "hover", "pressed", "disabled"]:
				var sbx: StyleBoxFlat = (b.get_theme_stylebox(st) as StyleBoxFlat).duplicate()
				sbx.content_margin_top = 44
				sbx.content_margin_bottom = 8
				b.add_theme_stylebox_override(st, sbx)
			b.resized.connect(func(): ic.position = Vector2((b.size.x - ic.size.x) * 0.5, 6))
			b.pressed.connect(pick_book.bind(i))
			row.add_child(b)
		micro_box.add_child(row)
		micro_box.move_child(micro_box.get_node("MicroFooter"), -1)
		return
	gauge = Control.new()
	gauge.name = "Gauge"
	var gs := maxf(ScreenLayout.touch(124), ScreenLayout.dp(GAUGE_TEA_DP)) if micro_kind == "tea" else ScreenLayout.touch(124)
	gauge.custom_minimum_size = Vector2(gs, gs)   # round H UX 3: the tea gauge is >= 180 dp
	gauge.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
	gauge.mouse_filter = Control.MOUSE_FILTER_STOP
	if micro_kind == "tea":
		# review round K UX 3: the steam stays under the title (clipped to the gauge, inside the
		# card) and the tea mask is filtered linearly
		gauge.clip_contents = true
		gauge.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
	gauge.draw.connect(_draw_gauge)
	gauge.gui_input.connect(_on_gauge_input)
	micro_box.add_child(gauge)
	_add_micro_footer(true)

## Review r3: progress text and a "Thôi" button under every moment.
func _add_micro_footer(progress: bool) -> void:
	var foot := VBoxContainer.new()
	foot.name = "MicroFooter"
	foot.add_theme_constant_override("separation", 6)
	micro_progress_label = _label(17, _progress_text())
	micro_progress_label.name = "MicroProgress"
	micro_progress_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	micro_progress_label.visible = progress
	foot.add_child(micro_progress_label)
	var c := _button(_t()["cancel"], 120.0, false)
	c.name = "MicroCancel"
	c.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
	c.pressed.connect(cancel_micro)
	foot.add_child(c)
	micro_box.add_child(foot)

func _on_gauge_input(ev: InputEvent) -> void:
	var down := false
	var up := false
	if ev is InputEventMouseButton and ev.button_index == MOUSE_BUTTON_LEFT:
		down = ev.pressed
		up = not ev.pressed
	elif ev is InputEventScreenTouch:
		down = ev.pressed
		up = not ev.pressed
	if micro_kind == "tea" or micro_kind == "teddy":
		if down:
			hold(true)
		elif up:
			hold(false)
	elif micro_kind == "cook" and down:
		stir_tap()
	elif micro_kind == "read" and down:
		page_turn()

## Tea: hold to pour (POUR_S of holding fills the cup). Teddy (round G): hold to fill the heart,
## then let go on the heartbeat.
func hold(on: bool) -> void:
	micro_holding = on
	if not on and micro_kind == "tea" and micro_progress >= TEA_MIN_POUR:
		# round H GAME 1: the finger lifted ~TOUCH_LATENCY_S before the release reached us
		micro_progress = maxf(TEA_MIN_POUR, micro_progress - TOUCH_LATENCY_S / pour_s)
		tea_stopped = true
	if not on and micro_kind == "teddy" and micro_progress >= 0.5:
		hug_on_beat = micro_progress >= 0.999 and heart_beat_off() <= HUG_BEAT_WINDOW
		hug_released = true

var hug_on_beat := false
var hug_released := false
var read_on_glow := false           # round H: "the page turned on the beat"
var read_page_t := -1.0             # round H: seconds since the book was picked (-1 = picking)
var read_turned := false
var tea_line := TEA_LINE            # round H: this cup's line
var pour_s := POUR_S                # round H: this cup's pour time (full cup)
var tea_cups := 0
var tea_line_buzzed := false
var stir_last_beat := -99           # round H: the beat that already took a hit

var tea_stopped := false
var stir_misses := 0

## Cook: a tap within BEAT_WINDOW of the beat (after the touch latency) counts; a miss drops one.
func stir_tap() -> bool:
	var tt := _beat_t - TOUCH_LATENCY_S
	var phase := fmod(tt + BEAT_S * 4.0, BEAT_S)
	var near := minf(phase, BEAT_S - phase) <= BEAT_WINDOW
	if near:
		# round H GAME 1: at most one hit per beat (a second tap on the same beat does nothing)
		var beat := int(round(tt / BEAT_S))
		if beat == stir_last_beat:
			return false
		stir_last_beat = beat
		micro_hits += 1
		_beat_flash = 0.25
		_beat_feedback("hit")
	else:
		stir_misses += 1
		micro_hits = maxi(0, micro_hits - 1)
	if gauge != null:
		gauge.queue_redraw()
	return near

## Read: one of three books (round H: no glow; the skill is the page turn that follows).
func pick_book(i: int) -> void:
	if micro_choice >= 0:
		return
	micro_choice = i
	micro_progress = 0.5
	read_page_t = 0.0
	_beat_t = 0.0
	last_book = i   # round F GAME: Kotlin keeps it (prefs "read_book"); later lines refer to it
	if micro_box != null:
		_build_page_turn()

## Round H GAME 1: the open book; its page pulses on the beat; tap it (the gauge) to turn.
func _build_page_turn() -> void:
	var books := micro_box.find_child("Books", true, false)
	if books != null:
		books.visible = false
	var title := micro_box.find_child("MicroTitle", true, false) as Label
	if title != null:
		title.text = str(_t().get("page_g", "Lật trang theo nhịp"))
	gauge = Control.new()
	gauge.name = "Gauge"
	gauge.custom_minimum_size = Vector2(ScreenLayout.touch(180), ScreenLayout.touch(130))
	gauge.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
	gauge.mouse_filter = Control.MOUSE_FILTER_STOP
	gauge.draw.connect(_draw_page)
	gauge.gui_input.connect(_on_gauge_input)
	micro_box.add_child(gauge)
	var foot := micro_box.get_node_or_null("MicroFooter")
	if foot != null:
		micro_box.move_child(foot, -1)

## The page turn: on the beat (after the touch latency) = hoàn hảo.
func page_turn() -> bool:
	if micro_kind != "read" or read_page_t < 0.0 or read_turned:
		return false
	var phase := fmod(_beat_t - TOUCH_LATENCY_S + BEAT_S * 4.0, BEAT_S)
	read_on_glow = minf(phase, BEAT_S - phase) <= BEAT_WINDOW
	read_turned = true
	micro_progress = 1.0
	_beat_flash = 0.3
	_beat_feedback("hit" if read_on_glow else "tap")
	if gauge != null:
		gauge.queue_redraw()
	return read_on_glow

func _draw_page() -> void:
	if gauge == null:
		return
	var z := ScreenLayout.dp(1.0)
	var sz := gauge.size
	var c := sz * 0.5
	var w := minf(sz.x * 0.42, sz.y * 0.62)
	var h := w * 1.2
	var cover := Color(0.86, 0.5, 0.58) if last_book != 1 else Color(0.5, 0.72, 0.56)
	if last_book == 2:
		cover = Color(0.55, 0.62, 0.9)
	gauge.draw_rect(Rect2(c - Vector2(w + 4 * z, h * 0.5 + 4 * z), Vector2(w * 2 + 8 * z, h + 8 * z)), cover)
	var paper := Color(1.0, 0.97, 0.9)
	gauge.draw_rect(Rect2(c - Vector2(w, h * 0.5), Vector2(w, h)), paper)
	# the right page pulses on the beat (grows a hair, warms) until it is turned
	var ph := fmod(_beat_t, BEAT_S) / BEAT_S
	var pulse := 0.0 if read_turned else maxf(0.0, 1.0 - ph * 3.0)
	var turn := 1.0 if read_turned else 0.0
	var rp := Rect2(c + Vector2(0, -h * 0.5 - pulse * 3 * z), Vector2(w * (1.0 - 0.9 * turn) + pulse * 3 * z, h + pulse * 6 * z))
	gauge.draw_rect(rp, paper.lerp(Color(1.0, 0.86, 0.6), pulse * 0.6))
	for i in 5:
		var y := c.y - h * 0.32 + i * h * 0.15
		gauge.draw_line(Vector2(c.x - w * 0.85, y), Vector2(c.x - w * 0.15, y), Color(0.55, 0.5, 0.5, 0.5), maxf(1.0, 1.5 * z))
	gauge.draw_line(Vector2(c.x, c.y - h * 0.5), Vector2(c.x, c.y + h * 0.5), Color(0.5, 0.36, 0.36), maxf(1.0, 2.0 * z))
	if _beat_flash > 0.0:
		gauge.draw_arc(c, w * 1.15, 0, TAU, 40, Color(1, 0.85, 0.4, _beat_flash * 2.0), maxf(1.0, 3.0 * z))

## Round H UX 7: SFX + a short buzz on a skill beat (main owns the sounds).
var beat_feedbacks: Array = []   # tests
func _beat_feedback(kind: String) -> void:
	beat_feedbacks.append(kind)
	if main != null and main.has_method("_feedback"):
		main._feedback(kind)
	elif main != null and main.home_sfx != null:
		main.home_sfx.play("pop")

var last_book := -1

## Review r4: sit: one of three talk topics; Asa answers from an existing pool (hobby, the hour,
## the weather) right away.
func pick_topic(i: int) -> void:
	if micro_choice >= 0:
		return
	micro_choice = i
	micro_progress = 1.0
	var pool := topic_pool(i)
	talks.append(pool)
	var ctl = _ctl()
	if ctl != null:
		ctl.say_pool(pool)

## Round E: today's sit exchanges from Kotlin; each sit this session takes the next one.
var sits_done := 0
var talk_choice := ""
var talk_answers: Array = []        # tests: answers Asa gave

func current_talk() -> Dictionary:
	var talks_l: Array = _life().get("talks", [])
	if talks_l.is_empty():
		return {}
	var t = talks_l[sits_done % talks_l.size()]
	return t if typeof(t) == TYPE_DICTIONARY else {}

func pick_reply(i: int) -> void:
	if micro_choice >= 0:
		return
	var tk := current_talk()
	var reps: Array = tk.get("replies", [])
	if i < 0 or i >= reps.size():
		return
	micro_choice = i
	micro_progress = 1.0
	talk_choice = "%s:%d" % [str(tk.get("id", "")), i]
	var ans := str((reps[i] as Dictionary).get("answer", ""))
	talk_answers.append(ans)
	var ctl = _ctl()
	if ctl != null and ctl.speech != null and ctl.asa != null and ans != "":
		ctl.speech.say(ans, ctl.asa)

func topic_pool(i: int) -> String:
	match TALK_POOLS[clampi(i, 0, 2)]:
		"hobby":
			return "hobby"
		"now":
			var h: int = int(_ctl().clock_hour) if _ctl() != null else 12
			return AsaLinesCtx.hour_pool(h)
		_:
			var rain: bool = main != null and main.room_life != null and main.room_life.raining()
			return "w_rain" if rain else "w_clear"

var saucers_drawn := 0   # tests
func _draw_gauge() -> void:
	var c := gauge.size * 0.5
	var z := ScreenLayout.dp(1.0)
	var r := minf(c.x, c.y) - 3.0 * z
	# review round J ART: the tea saucer (UiBars) instead of the pink disc
	var plate: Texture2D = UiBars.plate(gauge.size.x, gauge) if micro_kind == "tea" else null
	if plate != null:
		gauge.draw_texture_rect(plate, Rect2(Vector2.ZERO, gauge.size), false)
		saucers_drawn += 1
	else:
		gauge.draw_circle(c, r, Color(1, 0.93, 0.95))
	if micro_kind != "tea":
		gauge.draw_arc(c, r, 0, TAU, 48, Color(0.9, 0.7, 0.78), 2.0 * z, true)
	if micro_kind == "teddy":
		# review r4: a heart meter that fills while you hold
		gauge.draw_arc(c, r - 5.0 * z, -PI / 2.0, -PI / 2.0 + TAU * micro_progress, 48, Color(0.93, 0.42, 0.56), 6.0 * z, true)
		var hs := r * 0.5
		var pts := PackedVector2Array()
		for i in 40:
			var a := TAU * float(i) / 40.0
			var x := 16.0 * pow(sin(a), 3)
			var y := -(13.0 * cos(a) - 5.0 * cos(2 * a) - 2.0 * cos(3 * a) - cos(4 * a))
			pts.append(c + Vector2(x, y) * hs / 16.0)
		gauge.draw_colored_polygon(pts, Color(0.98, 0.86, 0.9))
		var top_y := c.y - hs
		var bot_y := c.y + hs
		var fill_y := lerpf(bot_y, top_y, micro_progress)
		var filled := PackedVector2Array()
		for p in pts:
			filled.append(Vector2(p.x, maxf(p.y, fill_y)))
		gauge.draw_colored_polygon(filled, Color(0.93, 0.42, 0.56))
		# round F juice: a reveal when the ring completes (expanding ring + rays)
		if reveal_t >= 0.0:
			var u := clampf(reveal_t / REVEAL_S, 0.0, 1.0)
			gauge.draw_arc(c, r * (1.0 + 0.35 * u), 0, TAU, 48, Color(1.0, 0.84, 0.4, 1.0 - u), (4.0 * (1.0 - u) + 1.0) * z, true)
			for i in 8:
				var a := TAU * float(i) / 8.0 + 0.2
				gauge.draw_line(c + Vector2.from_angle(a) * r * (0.7 + 0.4 * u), c + Vector2.from_angle(a) * r * (0.9 + 0.5 * u), Color(1, 0.9, 0.55, 1.0 - u), 2.0 * z, true)
		return
	if micro_kind == "tea":
		_draw_cup(c, r)   # round H UX 3: no progress ring: the cup itself fills
	else:
		var beat := 1.0 - fmod(_beat_t, BEAT_S) / BEAT_S
		gauge.draw_circle(c, r * (0.35 + 0.35 * beat), Color(0.98, 0.72, 0.8, 0.5 + 0.3 * beat))
		if _beat_flash > 0.0:
			gauge.draw_arc(c, r - 3.0 * z, 0, TAU, 48, Color(1, 0.84, 0.4, _beat_flash * 4.0), 4.0 * z, true)
		for i in STIR_HITS:
			var a := -PI / 2.0 + TAU * float(i) / float(STIR_HITS)
			gauge.draw_circle(c + Vector2.from_angle(a) * (r - 9.0 * z), 4.0 * z, Color(0.93, 0.48, 0.62) if i < micro_hits else Color(0.85, 0.82, 0.85))

## Round G UX 9: a nicer code-drawn tea cup (rounded porcelain, saucer, steam) and a thick,
## high-contrast target line with end ticks. A sprite from Asa Asset replaces it when it lands.
const CUP_OUTLINE := Color(0.36, 0.24, 0.40)
const GAUGE_TEA_DP := 180.0
func _draw_cup(c: Vector2, r: float) -> void:
	# review round K UX 3: the cup set's variant from the real on-screen size (1x .. 4x)
	var art := TeaCupArt.get_art(r * 1.55 / 65.0 * UiBars.screen_per_canvas(gauge))
	if art.ok:
		_draw_cup_art(art, c, r)
		return
	# round H UX 3: the cup fills most of the gauge; every stroke is in dp
	var z := ScreenLayout.dp(1.0)
	var w := r * 1.50
	var h := r * 1.18
	var top := c.y - h * 0.52
	var body := PackedVector2Array([Vector2(c.x - w * 0.5, top), Vector2(c.x + w * 0.5, top), Vector2(c.x + w * 0.40, top + h * 0.80),
		Vector2(c.x + w * 0.24, top + h), Vector2(c.x - w * 0.24, top + h), Vector2(c.x - w * 0.40, top + h * 0.80)])
	cup_frac = w / (2.0 * r)   # the cup spans this share of the gauge
	# saucer
	gauge.draw_set_transform(Vector2(c.x, top + h + 2.0 * z), 0.0, Vector2(1.0, 0.24))
	gauge.draw_circle(Vector2.ZERO, w * 0.66, Color(0.98, 0.95, 0.97))
	gauge.draw_arc(Vector2.ZERO, w * 0.66, 0, TAU, 32, CUP_OUTLINE, 1.5 * z / 0.24 * 0.24, true)
	gauge.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	gauge.draw_colored_polygon(body, Color(1, 1, 1))
	# tea fill, clipped to the body
	var fill := minf(micro_progress, 1.0)
	var fy := top + h * (1.0 - fill)
	var tea := PackedVector2Array()
	for p in body:
		tea.append(Vector2(p.x, maxf(p.y, fy)))
	gauge.draw_colored_polygon(tea, Color(0.76, 0.5, 0.28))
	gauge.draw_line(Vector2(c.x - w * 0.44, maxf(fy, top) + 0.5 * z), Vector2(c.x + w * 0.44, maxf(fy, top) + 0.5 * z), Color(0.88, 0.66, 0.42), 1.5 * z, true)
	var outline := body.duplicate()
	outline.append(body[0])
	gauge.draw_polyline(outline, CUP_OUTLINE, 2.0 * z, true)
	# round I UX 3: a pale porcelain rim (no pink band across the cup) + handle
	gauge.draw_line(Vector2(c.x - w * 0.49, top + 1.5 * z), Vector2(c.x + w * 0.49, top + 1.5 * z), Color(1.0, 0.96, 0.97, 0.9), 2.0 * z, true)
	cup_rim_pale = true
	gauge.draw_arc(Vector2(c.x + w * 0.47, top + h * 0.40), h * 0.20, -PI / 2.0, PI / 2.0, 12, CUP_OUTLINE, 2.5 * z, true)
	# steam
	if micro_progress > 0.2:
		for k in 2:
			var sx := c.x - w * 0.12 + k * w * 0.24
			var pts := PackedVector2Array()
			for i in 6:
				pts.append(Vector2(sx + sin(micro_t * 3.0 + i + k) * 2.0 * z, top - 4.0 * z - i * 3.0 * z))
			gauge.draw_polyline(pts, Color(1, 1, 1, 0.7), 1.5 * z, true)
	# target line: thick dark under-stroke + bright pink, a notch at each side of the cup
	var ly := top + h * (1.0 - tea_line)
	var x0 := c.x - w * 0.56
	var x1 := c.x + w * 0.56
	# round I UX 3: a soft tolerance band behind the line (where a pour still counts as good)
	var band_hi := top + h * (1.0 - minf(1.0, tea_line + TEA_TOL))
	var band_lo := top + h * (1.0 - maxf(0.0, tea_line - TEA_TOL))
	tea_band = Rect2(Vector2(c.x - w * 0.50, band_hi), Vector2(w, band_lo - band_hi))
	gauge.draw_rect(tea_band, Color(1.0, 0.55, 0.72, 0.20))
	gauge.draw_line(Vector2(c.x - w * 0.50, band_hi), Vector2(c.x + w * 0.50, band_hi), Color(1.0, 0.55, 0.72, 0.35), 1.0 * z, true)
	gauge.draw_line(Vector2(c.x - w * 0.50, band_lo), Vector2(c.x + w * 0.50, band_lo), Color(1.0, 0.55, 0.72, 0.35), 1.0 * z, true)
	gauge.draw_line(Vector2(x0, ly), Vector2(x1, ly), Color(0.2, 0.1, 0.18), 4.0 * z, true)
	gauge.draw_line(Vector2(x0, ly), Vector2(x1, ly), Color(1.0, 0.3, 0.55), 2.5 * z, true)
	for ex in [x0, x1]:
		var d := -1.0 if ex == x0 else 1.0
		gauge.draw_colored_polygon(PackedVector2Array([Vector2(ex + 5.0 * z * d, ly - 5.0 * z), Vector2(ex, ly), Vector2(ex + 5.0 * z * d, ly + 5.0 * z)]), Color(1.0, 0.3, 0.55))
	tea_line_px = 2.5 * z
	tea_notch = true
	if micro_progress > tea_line + TEA_TOL:
		gauge.draw_circle(Vector2(c.x + w * 0.5, top + h + 1.0 * z), 3.0 * z, Color(0.76, 0.5, 0.28, 0.85))
	cup_drawn = body.size()

## Round I art: the painted cup v2. The fill is drawn row by row inside the mask spans (a warm
## gradient, lighter toward the surface, with a bright surface highlight); the target line and the
## tolerance band come from the spans at this cup's level (never a shifted layer).
var cup_art_drawn := 0
var tea_fill_rows := 0       # tests: rows of tea drawn
var tea_line_row := -1       # tests: the canvas row of the target line
var steam_frame := -1        # tests
var tea_fill_masked := 0     # tests (round K UX 3): the fill came from the filtered mask
func _draw_cup_art(art: TeaCupArt, c: Vector2, r: float) -> void:
	var z := ScreenLayout.dp(1.0)
	# review r11 UX P1-2: the whole painted set (shell + handle) fits the gauge's width, centred on
	# its own box (the handle is no longer hard-clipped at the card's inner edge); the shell sits a
	# little low so the steam has room to fade out above it
	var sb: Rect2 = art.shell_box
	var s := minf((r * 1.55) / art.body_w, (2.0 * r * CUP_FIT_W) / maxf(1.0, sb.size.x))
	var o := Vector2(c.x - (sb.position.x + sb.size.x * 0.5) * s, c.y + r * CUP_LOW - (sb.position.y + sb.size.y * 0.5) * s)
	cup_box = Rect2(o + sb.position * s, sb.size * s)
	var to_g := func(p: Vector2) -> Vector2: return o + p * s
	cup_frac = art.body_w * s / (2.0 * r)
	gauge.draw_texture_rect(art.inner, Rect2(o, Vector2(96, 128) * s), false)
	# review round K UX 3: the tea is the smoothly filtered alpha mask, cut at a FRACTIONAL level
	# (it rises continuously, no row steps); the walls are interpolated, not row spans
	var fill := minf(micro_progress, 1.0)
	var y0 := art.row_for(fill)
	var yf := float(art.bottom_edge) - clampf(fill, 0.0, 1.0) * float(art.rows)
	tea_fill_rows = art.bottom_edge - maxi(y0, art.top_y)
	tea_fill_masked = 0
	if art.mask_tea != null:
		art.draw_mask(gauge, art.mask_tea, o, s, maxf(yf, float(art.top_y)), float(art.bottom_edge))
		tea_fill_masked += 1
	if fill > 0.02 and yf >= float(art.top_y):
		var wl := art.wall_at(yf + 0.5)
		# surface highlight: a pale antialiased line across the wall at this level and a short glint
		gauge.draw_line(to_g.call(Vector2(wl.x + 0.6, yf + 0.5)), to_g.call(Vector2(wl.y - 0.6, yf + 0.5)), Color(0.97, 0.80, 0.55, 0.9), maxf(1.0, s), true)
		gauge.draw_line(to_g.call(Vector2(wl.x + 6, yf + 2)), to_g.call(Vector2(wl.x + 18, yf + 2)), Color(1, 0.93, 0.80, 0.7), maxf(1.0, s * 0.8), true)
	# tolerance band (from the spans), under the shell
	var hi_row := art.row_for(minf(1.0, tea_line + TEA_TOL))
	var lo_row := art.row_for(maxf(0.0, tea_line - TEA_TOL))
	var bsp := art.span_at(hi_row)
	tea_band = Rect2(to_g.call(Vector2(bsp.x, hi_row)), Vector2(bsp.y - bsp.x + 1, lo_row - hi_row) * s)
	art.draw_mask(gauge, art.mask_white, o, s, float(hi_row), float(lo_row), Color(1.0, 0.55, 0.72, 0.16))
	gauge.draw_texture_rect(art.shell, Rect2(o, Vector2(96, 128) * s), false)
	cup_rim_pale = true
	# target line: across the mask span at this cup's row, notches just outside the cup wall
	var ly_row := art.row_for(tea_line)
	tea_line_row = ly_row
	var lsp := art.span_at(ly_row)
	var ly: float = (to_g.call(Vector2(0, ly_row)) as Vector2).y
	var x0: float = (to_g.call(Vector2(lsp.x, 0)) as Vector2).x
	var x1: float = (to_g.call(Vector2(lsp.y + 1, 0)) as Vector2).x
	gauge.draw_line(Vector2(x0, ly), Vector2(x1, ly), Color(0.2, 0.1, 0.18, 0.9), 4.0 * z, true)
	gauge.draw_line(Vector2(x0, ly), Vector2(x1, ly), Color(1.0, 0.3, 0.55), 2.5 * z, true)
	for ex in [x0, x1]:
		var d := -1.0 if ex == x0 else 1.0
		gauge.draw_colored_polygon(PackedVector2Array([Vector2(ex + 7.0 * z * d, ly - 5.0 * z), Vector2(ex + 2.0 * z * d, ly), Vector2(ex + 7.0 * z * d, ly + 5.0 * z)]), Color(1.0, 0.3, 0.55))
	tea_line_px = 2.5 * z
	tea_notch = true
	# steam f0..f2 at 4 fps once there is tea
	if micro_progress > 0.2:
		steam_frame = int(floor(micro_t * TeaCupArt.STEAM_FPS)) % 3
		steam_alpha_top = _draw_steam_faded(art.steam[steam_frame], art, o, s, z)
	if micro_progress > tea_line + TEA_TOL:
		gauge.draw_circle(to_g.call(Vector2(art.anchor.x + 30, art.anchor.y - 8)), 3.0 * z, Color(0.76, 0.5, 0.28, 0.85))
	cup_drawn = 6
	cup_art_drawn += 1

## Review r11 UX P1-2: the steam is drawn in thin bands whose alpha eases in just above the rim and
## out to 0 before the gauge's top edge (no flat cut where the clip ends). Returns the alpha of the
## topmost band that still lies inside the gauge (tests: ~0).
const CUP_FIT_W := 0.98
const CUP_LOW := 0.30
const STEAM_BANDS := 24
var cup_box := Rect2()          # tests: the painted cup set in gauge space
var steam_alpha_top := -1.0     # tests
func _draw_steam_faded(tex: Texture2D, art: TeaCupArt, o: Vector2, s: float, z: float) -> float:
	var sb: Rect2 = art.steam_box
	var y_top := sb.position.y
	var y_bot := sb.end.y
	var lim := 3.0 * z                                   # gauge px: fully gone by here
	var rim_y := o.y + art.shell_box.position.y * s      # the shell's top
	var vis_top := maxf(o.y + y_top * s, lim)
	var span := maxf(1.0, rim_y - vis_top)
	var tw := float(tex.get_width()) / 96.0
	var step := (y_bot - y_top) / float(STEAM_BANDS)
	for i in STEAM_BANDS:
		var a0 := y_top + step * float(i)
		var gy := o.y + (a0 + step * 0.5) * s
		if gy + step * s < 0.0:
			continue
		var up := clampf((gy - lim) / (span * 0.55), 0.0, 1.0)          # fades out toward the top
		var down := clampf((rim_y - gy) / maxf(1.0, 6.0 * z), 0.0, 1.0) # eases in above the rim
		var al := smoothstep(0.0, 1.0, up) * down
		if al <= 0.001:
			continue
		gauge.draw_texture_rect_region(tex, Rect2(Vector2(o.x, o.y + a0 * s), Vector2(96.0 * s, step * s)),
			Rect2(0, a0 * tw, 96.0 * tw, step * tw), Color(1, 1, 1, al), false, true)
	# the alpha at the topmost band inside the gauge
	var top_in := maxf(0.0, o.y + y_top * s)
	return smoothstep(0.0, 1.0, clampf((top_in + step * s * 0.5 - lim) / (span * 0.55), 0.0, 1.0)) if top_in < rim_y else 0.0

var _tea_place_t := 0.0
var cup_frac := 0.0              # tests: the cup's box / the gauge's box
var tea_notch := false
var tea_line_px := 0.0           # tests: the target line's width
var cup_drawn := 0
var cup_rim_pale := false
var tea_band := Rect2()          # tests: the tolerance band (gauge space)

func tick_micro(delta: float) -> void:
	if not micro_active():
		if main != null and main.room_hud != null and main.room_hud.status_override != "":
			main.room_hud.set_status_override("")
		return
	# round E UX: the hug moment's clock starts when Asa holds the teddy (up to 8 s of walking)
	if micro_kind == "teddy" and not hugging_now() and _hug_wait < 8.0:
		_hug_wait += delta
		_place_micro()
		return
	if micro_kind == "tea":
		_tea_place_t -= delta
		if _tea_place_t <= 0.0:
			_tea_place_t = 0.25
			_place_micro()
	micro_t += delta
	_beat_t += delta
	_beat_flash = maxf(0.0, _beat_flash - delta)
	if reveal_t >= 0.0:
		reveal_t += delta
		if reveal_t >= REVEAL_S:
			reveal_t = -1.0
	if micro_kind == "tea" and main != null and main.room_hud != null:   # round I UX 3
		main.room_hud.set_status_override(("Asa is making tea" if main.room_hud._english else "Asa đang pha trà") if not tea_stopped else "")
	if micro_kind == "tea" and micro_holding:
		micro_progress = minf(1.12, micro_progress + delta / pour_s)
		if micro_progress >= 1.12:
			tea_stopped = true   # kept pouring: it spills over
		if not tea_line_buzzed and micro_progress >= tea_line - TEA_PERFECT:
			tea_line_buzzed = true   # round H UX 7: a tick + buzz as the tea reaches the line
			_beat_feedback("line")
	elif micro_kind == "teddy" and micro_holding and hugging_now():
		hug_camera(true)
		var was := micro_progress
		micro_progress = minf(1.0, micro_progress + delta / HUG_S)
		if was < 1.0 and micro_progress >= 1.0:
			hug_complete()
	elif micro_kind == "teddy" and micro_progress >= 1.0:
		hug_camera(true)
	elif micro_kind == "cook":
		micro_progress = float(micro_hits) / float(STIR_HITS)
	if micro_kind == "read" and read_page_t >= 0.0:
		read_page_t += delta
	if gauge != null:
		gauge.queue_redraw()
	if micro_progress_label != null and is_instance_valid(micro_progress_label):
		micro_progress_label.text = _progress_text()
	var complete := micro_progress >= 1.0 and micro_t >= minf(MICRO_MIN_S, 1.2 if micro_kind in ["read", "sit"] else MICRO_MIN_S)
	if micro_kind == "tea":
		complete = tea_stopped
	elif micro_kind == "read":
		# round H: done once the page is turned (a beat later), or after READ_PAGE_MAX_S
		complete = read_page_t >= 0.0 and ((read_turned and _beat_flash <= 0.0) or read_page_t >= READ_PAGE_MAX_S)
	elif micro_kind == "teddy":
		complete = hug_released   # round G: the hug ends when you let go (on the heartbeat is best)
	var max_s := STIR_TURN_S if micro_kind == "cook" else MICRO_MAX_S
	if micro_kind == "read" and read_page_t >= 0.0:
		max_s = maxf(max_s, micro_t - read_page_t + READ_PAGE_MAX_S + 0.1)
	if micro_kind == "teddy" and micro_progress >= 1.0:
		max_s = MICRO_MAX_S + 2.0   # 2 s more to find the beat
	if complete or micro_t >= max_s:
		finish_micro()
	else:
		_place_micro()

## Round E UX: the heart fills only while Asa really holds the teddy (not while she walks to it).
## Without the hug clip (tests, old art) it fills as before.
var tea_overfills := 0
var reveal_t := -1.0
var hug_reveals := 0
var hug_cam_on := false
var _hug_cam_prev := 0.0

## Round F art: the held teddy is part of Asa's hug strip and cannot be rescaled to the prop, so
## the camera moves closer (HUG_ZOOM) while she hugs, centred on her; it eases back after.
func hug_camera(on: bool) -> void:
	if main == null or main.camera == null or on == hug_cam_on:
		return
	var cam = main.camera
	var ctl = _ctl()
	if on:
		if ctl == null or ctl.asa == null:
			return
		hug_cam_on = true
		_hug_cam_prev = cam.target_zoom
		var at: Vector2 = ctl.asa.get_global_transform_with_canvas() * (ctl.asa.head_point() * 0.5)
		cam.close_up_in(HUG_ZOOM, at)   # round K UX 5/6: capped at 1.4x, eased 0.35 s
	else:
		hug_cam_on = false
		cam.close_up_out()

## Round F juice: the hug ring completes: a reveal on the ring, sparkles, Asa squashes and settles.
func hug_complete() -> void:
	hug_reveals += 1
	reveal_t = 0.0
	if main != null and main.room_juice != null and gauge != null and is_instance_valid(gauge):
		main.room_juice.sparkles(gauge.get_global_rect().get_center(), 14)
	if main != null and main.home_sfx != null:
		main.home_sfx.play("pop")
	_sparkle_asa(8)
	var ctl = _ctl()
	if ctl != null and ctl.asa != null and not (main != null and main.reduced_motion):
		if ctl.asa.has_method("squash"):
			ctl.asa.squash()
		else:
			squash(ctl.asa)

## A squash-and-settle on a node (keeps its own scale).
static func squash(n: Node2D) -> void:
	if n == null or not n.is_inside_tree():
		return
	var base := n.scale
	if n.has_meta("squash_base"):
		base = n.get_meta("squash_base")
	n.set_meta("squash_base", base)
	var tw := n.create_tween()
	tw.tween_property(n, "scale", base * Vector2(1.1, 0.9), 0.08).set_ease(Tween.EASE_OUT)
	tw.tween_property(n, "scale", base * Vector2(0.96, 1.05), 0.12)
	tw.tween_property(n, "scale", base, 0.2).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)

func hugging_now() -> bool:
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or not ctl.asa.has_own_clip("teddy"):
		return true
	if bool(ctl.teddy_on) or _hug_wait >= 8.0:
		return true
	# still walking to the teddy: wait for her to sit with it
	return not (str(ctl._act_kind) == "teddy" and ctl._act_goal.x >= 0)

func finish_micro() -> void:
	if not micro_active():
		return
	micro.visible = false
	var k := micro_kind
	hug_camera(false)
	if main != null and main.room_hud != null:
		main.room_hud.set_status_override("")
	if k == "tea" and tea_result() == "over":
		tea_overfills += 1
		var c0 = _ctl()
		if c0 != null:
			c0.say_pool("tea_overfill")   # round F GAME: a funny line instead of "perfect"
	if micro_waiting:
		# review r3: now ask Kotlin, with how the moment went and which book
		var q := micro_quality()
		var choice := ""
		if k == "read" and micro_choice >= 0:
			choice = ["fairy", "plant", "poem"][clampi(micro_choice, 0, 2)]
		elif k == "sit" and talk_choice != "":
			choice = talk_choice
			talk_choice = ""
			sits_done += 1
		elif k == "sit" and micro_choice >= 0:
			choice = TALK_POOLS[clampi(micro_choice, 0, 2)]
		micro_kind = ""
		micro_waiting = false
		awaiting_care = k
		last_quality = q
		sent_quality.append([k, q, choice])
		if main != null and main.home_life != null:
			main.home_life.care(k, micro_proposed, q, choice)
		return
	micro_kind = ""
	_finish_outcome(k, micro_result)

## Review r3: the answer to a CARE sent after its micro-moment (the pose already played).
func on_care_answer(kind: String, r: Dictionary) -> bool:
	if awaiting_care == "" or kind != awaiting_care:
		return false
	awaiting_care = ""
	if bool(r.get("accepted", false)):
		_finish_outcome(kind, r)
	else:
		# review r4: an io or cooldown answer after the moment gets a kind line, never silence
		care_waits += 1
		var ctl = _ctl()
		if ctl != null:
			ctl.say_pool("care_wait")
	return true

var last_quality := ""
var perfect_shows := 0              # tests
var pref_lines := 0                 # round F tests: remembered-preference lines said

## Round E: a perfect moment (full cup, every stir on the beat, a book picked...) gets a visible
## pose and emote: Asa's happy one-shot, a big heart emote and a ring of hearts.
## Round G GAME 3: each tier is visible: its own toast, line and a bounce (a bigger one for perfect).
var tier_shows: Array = []          # tests
func show_tier(q: String) -> void:
	if not q in TIERS:
		return
	tier_shows.append(q)
	if q == "perfect":
		show_perfect()
		return
	var ctl = _ctl()
	if ctl != null:
		if ctl.asa != null:
			ctl.asa.play_happy()
		if ctl.emote != null:
			ctl.emote.pop("note" if q == "good" else "heart")
	_sparkle_asa(4 if q == "good" else 9)
	if main != null and main.room_hud != null:
		main.room_hud.show_tier_slot(str(_t().get("tier_" + q, "")), 2.2, "asa", _asa_head_screen)

func show_perfect() -> void:
	perfect_shows += 1
	var ctl = _ctl()
	if ctl != null:
		if ctl.asa != null:
			ctl.asa.play_delight()   # round J (art p8_v4): delight on a perfect micro-moment (react / wave fallback)
		if ctl.emote != null:
			ctl.emote.pop("heart")
	_sparkle_asa(14)
	if main != null and main.room_hud != null:
		main.room_hud.show_tier_slot(_t().get("perfect", "Hoàn hảo! Asa vui lắm"), 2.4, "asa", _asa_head_screen)

## Review round K UX 10: Asa's head on screen (the tier label's owner; her heart emote is there too).
func _asa_head_screen():
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or not ctl.asa.is_visible_in_tree():
		return null
	return ctl.asa.get_global_transform_with_canvas() * ctl.asa.head_point()

func _finish_outcome(kind: String, r: Dictionary) -> void:
	var moment := str(r.get("moment", "normal"))
	outcomes.append([kind, moment])
	if last_quality in TIERS:
		var q := last_quality
		last_quality = ""
		show_tier(q)
	var ctl = _ctl()
	# round G (art p8_v3): the end of a hug makes her shy (replaces the tier bounce)
	if kind == "teddy" and ctl != null and ctl.has_method("react_shy"):
		ctl.react_shy("hug")
	var t := _t()
	haptic()
	match moment:
		"special":
			var line := str(r.get("line", ""))
			if ctl != null and ctl.speech != null and line != "":
				ctl.speech.say(line, ctl.asa)
			if main.room_traces != null:
				main.room_traces.add_moment(kind)
			_sparkle_asa()
			main.room_hud.toast(t["special"], 3.0)
		"secret":
			var title := str(r.get("page", ""))
			for pg in _life().get("pages", []):
				if str(pg.get("id", "")) == str(r.get("page", "")):
					title = str(pg.get("title", title))
			_sparkle_asa()
			if ctl != null and ctl.emote != null:
				ctl.emote.pop("sparkle")
			main.room_hud.toast(t["secret"] % title, 3.6)
		_:
			# review r4: a normal outcome always gets a short line (no repeats until the pool is
			# used up, AsaLines.deal) and a few hearts
			# round F memory: the tea care remembers how you like your tea (Kotlin's r.talk)
			var pref := str(r.get("talk", "")) if kind == "tea" else ""
			if ctl != null and pref != "" and ctl.speech != null:
				ctl.speech.say(pref, ctl.asa)
				normal_lines.append("pref_tea")
				pref_lines += 1
			elif ctl != null:
				var id: String = ctl.say_pool("care_" + kind)
				if id != "":
					normal_lines.append(id)
			# round F: a good (non-perfect) care moment ends on the happy bounce too
			if ctl != null and ctl.asa != null and not ctl.asa.is_bouncing() and kind != "teddy" and kind != "sit":
				ctl.asa.play_happy()
			_sparkle_asa(5)

func _sparkle_asa(n := 8) -> void:
	var ctl = _ctl()
	if main.room_juice == null or ctl == null or ctl.asa == null:
		return
	var at: Vector2 = ctl.asa.get_global_transform_with_canvas() * ctl.asa.head_point()
	main.room_juice.hearts(at, n)

func _place_micro() -> void:
	var vs := _view()
	micro.reset_size()
	var sz := micro.get_combined_minimum_size()
	micro.size = sz
	var ctl = _ctl()
	var pos := Vector2((vs.x - sz.x) * 0.5, vs.y - sz.y - 120.0)
	if ctl != null and ctl.asa != null and ctl.asa.is_visible_in_tree():
		# beside Asa (right, else left), level with her chest, so she and the room stay visible
		var xf: Transform2D = ctl.asa.get_global_transform_with_canvas()
		var head: Vector2 = xf * ctl.asa.head_point()
		var feet: Vector2 = xf * Vector2.ZERO
		var gap := ScreenLayout.dp(60.0)
		var mid_y := (head.y + feet.y) * 0.5 - sz.y * 0.5
		if feet.x + gap + sz.x <= vs.x - 16.0:
			pos = Vector2(feet.x + gap, mid_y)
		elif feet.x - gap - sz.x >= 16.0:
			pos = Vector2(feet.x - gap - sz.x, mid_y)
		else:
			pos = Vector2(feet.x - sz.x * 0.5, feet.y + 16.0)
	var top := 16.0
	if main != null and main.room_hud != null:
		top = maxf(top, main.room_hud.status_rect().end.y + 8.0)
	pos.x = clampf(pos.x, 16.0, maxf(16.0, vs.x - sz.x - 16.0))
	pos.y = clampf(pos.y, top, maxf(top, vs.y - sz.y - 16.0))
	# round H UX 3: the tea panel sits beside the tea table, never over it
	var tr := tea_table_rect() if micro_kind == "tea" else Rect2()
	if tr.has_area():
		var g := ScreenLayout.dp(24.0)
		pos = Vector2(tr.end.x + g, tr.get_center().y - sz.y * 0.5)
		if pos.x + sz.x > vs.x - 16.0:
			pos = Vector2(tr.position.x - g - sz.x, pos.y)
		pos.x = clampf(pos.x, 16.0, maxf(16.0, vs.x - sz.x - 16.0))
		pos.y = clampf(pos.y, top, maxf(top, vs.y - sz.y - 16.0))
	# review r3 UX: never over the status chip, tasks chip, dock / chevron or Sắp xếp
	if main != null and main.room_hud != null:
		pos = main.room_hud.place_panel(pos, sz, vs)
		if tr.has_area() and Rect2(pos, sz).intersects(tr.grow(ScreenLayout.dp(8.0))):
			var occ: Array = main.room_hud.occupied_rects()
			occ.append(tr.grow(ScreenLayout.dp(12.0)))
			pos = RoomHud.place_clear(pos, sz, occ, vs)
	micro.position = pos.floor()

## Round H UX 3: the tea table Asa walks to (the controller's pick), else the nearest one.
func tea_table_node():
	var ctl = _ctl()
	if ctl != null and str(ctl.get("_tea_prop")) != "" and main != null and main.room != null:
		var n = main.room.placement_node(str(ctl._tea_prop))
		if n != null and is_instance_valid(n):
			return n
	if main == null or main.room == null or tea_faced == "":
		return null
	for n in main.room.placement_nodes():
		if n is FurnitureNode and str(n.furniture_id) == tea_faced:
			return n
	return null

func tea_table_rect() -> Rect2:
	var n = tea_table_node()
	return RoomGuests.furniture_rect(n) if n != null else Rect2()

# ---------------------------------------------------------------- proposals

func _can_propose() -> bool:
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or ctl.away or ctl.edit_mode or ctl.paused or not ctl._greeted:
		return false
	if ctl.asa.mode == AsaCharacter.Mode.WALK or ctl.walk_phase != "":
		return false
	if is_busy() or (main.care_menu != null and main.care_menu.is_open()):
		return false
	if main.room_companion != null and (main.room_companion.is_open() or main.room_companion.mood_strip.visible):
		return false
	if main.photo_mode != null and main.photo_mode.active:
		return false
	if main.room_hud != null and main.room_hud.tip_panel != null and main.room_hud.tip_panel.visible:
		return false
	return true

## Which care Asa offers: one she can do now, preferring one that is waiting on a cooldown
## (the offer skips it), else any ready one.
func pick_proposal() -> String:
	var ctl = _ctl()
	var hl = main.home_life
	if ctl == null or hl == null:
		return ""
	var waiting: Array = []
	var ready: Array = []
	for r in hl.care_rows():
		var k := str(r.get("id", ""))
		if ctl.care_block(k) != "":
			continue
		if hl.cooldown_left(k) > 0.0:
			waiting.append(k)
		else:
			ready.append(k)
	if not waiting.is_empty():
		return waiting[proposals_made % waiting.size()]
	if not ready.is_empty():
		return ready[proposals_made % ready.size()]
	return ""

func tick_proposals(delta: float) -> void:
	if proposal.visible:
		_proposal_left -= delta
		_place_proposal()
		if _proposal_left <= 0.0:
			decline_proposal()
		return
	if main == null or main.home_life == null:
		return
	if proposals_made >= mini(2, main.home_life.proposals_left()):
		return
	if not _can_propose():
		return
	_propose_t += delta
	var need := PROPOSE_FIRST_S if proposals_made == 0 else PROPOSE_GAP_S
	if _propose_t >= need:
		propose()

func propose(kind := "") -> bool:
	if kind == "":
		kind = pick_proposal()
	if kind == "":
		_propose_t = 0.0
		return false
	proposal_kind = kind
	proposals_made += 1
	_propose_t = 0.0
	_proposal_left = PROPOSE_SHOW_S
	for c in proposal.get_children():
		proposal.remove_child(c)
		c.queue_free()
	var t := _t()
	var col := VBoxContainer.new()
	col.add_theme_constant_override("separation", 8)
	proposal.add_child(col)
	var q := _label(19, t["propose"] % str((t["care_verb"] as Dictionary).get(kind, kind)))
	q.name = "Question"
	q.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	col.add_child(q)
	var row := HBoxContainer.new()
	row.alignment = BoxContainer.ALIGNMENT_CENTER
	row.add_theme_constant_override("separation", 10)
	var yes := _button(t["yes"], 120.0)
	yes.name = "Yes"
	yes.pressed.connect(accept_proposal)
	var no := _button(t["later"], 120.0, false)
	no.name = "Later"
	no.pressed.connect(decline_proposal)
	row.add_child(yes)
	row.add_child(no)
	col.add_child(row)
	proposal.visible = true
	var ctl = _ctl()
	if ctl != null:
		ctl.voice_only("care_menu")
		if ctl.speech != null:
			ctl.speech.clear()
	_place_proposal()
	return true

## Round E: after "Buồn" or "Căng thẳng" Asa offers tea (or sitting together) at once, through
## the proposal card (it skips the cooldown like any proposal). Shown after her mood line.
var comfort_offers := 0
func offer_comfort() -> String:
	var ctl = _ctl()
	var kind := ""
	for k in ["tea", "sit"]:
		if ctl == null or ctl.care_block(k) == "":
			kind = k
			break
	if kind == "":
		return ""
	comfort_offers += 1
	if is_inside_tree() and not (main != null and main.get("headless_now") == true):
		get_tree().create_timer(2.2).timeout.connect(func(): propose(kind))
	else:
		propose(kind)
	return kind

func accept_proposal() -> void:
	var k := proposal_kind
	proposal.visible = false
	proposal_kind = ""
	if k != "" and main.care_menu != null:
		main.care_menu.choose(k, true)

func decline_proposal() -> void:
	proposal.visible = false
	proposal_kind = ""

func _place_proposal() -> void:
	var vs := _view()
	proposal.reset_size()
	var sz := proposal.get_combined_minimum_size()
	proposal.size = sz
	var head: Vector2 = main.room_companion.mood_anchor() if main.room_companion != null else Vector2(-1, -1)
	var pos := Vector2((vs.x - sz.x) * 0.5, vs.y - sz.y - 140.0)
	if head.x >= 0.0:
		pos = Vector2(head.x - sz.x * 0.5, head.y - sz.y - 22.0)
	var top := 16.0
	if main.room_hud != null:
		top = maxf(top, main.room_hud.status_rect().end.y + 8.0)
	pos.x = clampf(pos.x, 16.0, maxf(16.0, vs.x - sz.x - 16.0))
	pos.y = clampf(pos.y, top, maxf(top, vs.y - sz.y - 16.0))
	if main.room_hud != null:
		pos = main.room_hud.place_panel(pos, sz, vs)   # round E: never over Asa or the HUD
	proposal.position = pos.floor()

# ---------------------------------------------------------------- guest gifts on the rug

func rug_node() -> Node2D:
	if main == null or main.room == null:
		return null
	for n in main.room.placement_nodes():
		if n is FurnitureNode and str(n.furniture_id).begins_with("rug_") and str(n.furniture_id) != "rug_doormat":
			return n
	return null

## Shows (or hides) the sparkle gift for the first unopened guest gift.
func sync_gift() -> void:
	var gifts: Array = main.home_life.gifts() if main != null and main.home_life != null else []
	if gifts.is_empty():
		if gift_node != null and is_instance_valid(gift_node):
			gift_node.queue_free()
		gift_node = null
		return
	var g: Dictionary = gifts[0]
	if gift_node == null or not is_instance_valid(gift_node):
		gift_node = Node2D.new()
		gift_node.name = "GuestGift"
		gift_node.z_index = 20      # above the rug, under Asa and the furniture
		gift_node.z_as_relative = true
		gift_node.draw.connect(_draw_gift)
		var parent: Node = main.room.floor_decals if main.room.floor_decals != null else main.room
		parent.add_child(gift_node)
	gift_node.set_meta("gift", g)
	var rug := rug_node()
	if rug != null:
		# the rug's front-left quarter, so Asa standing in the middle never hides it
		gift_node.position = Iso.grid_to_local(Vector2(rug.tile_rect.position) + Vector2(rug.tile_rect.size) * Vector2(0.2, 0.8))
	else:
		var d: Array = main.room.door_tiles()
		var tile: Vector2i = d[0] + Vector2i(1, 1) if not d.is_empty() else Vector2i(2, 2)
		gift_node.position = Iso.tile_center(tile)
	gift_node.queue_redraw()

func gift_hits(vp: Vector2) -> bool:
	if gift_node == null or not is_instance_valid(gift_node) or not gift_node.is_visible_in_tree():
		return false
	var at: Vector2 = gift_node.get_global_transform_with_canvas() * Vector2(0, -14)
	var k: float = gift_node.get_global_transform_with_canvas().get_scale().x
	return at.distance_to(vp) <= 30.0 * k + ScreenLayout.dp(10.0)

func open_gift() -> bool:
	if gift_node == null or not is_instance_valid(gift_node):
		return false
	var g: Dictionary = gift_node.get_meta("gift", {})
	if g.is_empty():
		return false
	main.home_life.open_guest_gift(str(g.get("kind", "")), int(g.get("milestone", 0)))
	return true

## Round E: a guest milestone's 3-line mini-story, told by Asa one line at a time.
var stories_told: Array = []
func show_story(lines: Array) -> void:
	stories_told.append(lines)
	var ctl = _ctl()
	if ctl == null or ctl.speech == null or ctl.asa == null:
		return
	for i in lines.size():
		var line := str(lines[i])
		if i == 0:
			ctl.speech.say(line, ctl.asa)
		elif is_inside_tree():
			var wr: WeakRef = weakref(ctl)   # round I TECH 2: no lambda capture of a node that may be freed
			get_tree().create_timer(2.8 * i).timeout.connect(func():
				var c2 = wr.get_ref()
				if c2 != null and c2.speech != null:
					c2.speech.say(line, c2.asa))

# ---------------------------------------------------------------- round E: saving note

## A little paper note pinned on the left wall: what Asa and you are saving for.
var saving_note: Node2D
func sync_saving_note(sv: Dictionary) -> void:
	if main == null or main.room == null:
		return
	if sv.is_empty():
		if saving_note != null and is_instance_valid(saving_note):
			saving_note.queue_free()
		saving_note = null
		return
	if saving_note == null or not is_instance_valid(saving_note):
		saving_note = Node2D.new()
		saving_note.name = "SavingNote"
		saving_note.z_index = AsaRoom.Z_ENTITIES - 1
		saving_note.z_as_relative = true
		saving_note.draw.connect(_draw_saving_note)
		main.room.add_child(saving_note)
	saving_note.set_meta("name", str(sv.get("name", "")))
	saving_note.position = Iso.grid_to_local(Vector2(0.0, 1.4)) + Vector2(0, SIGN_LIFTS[0])
	place_saving_sign()
	saving_note.queue_redraw()

## Round F UX: the sign is an icon (heart over a sofa glyph), no text. It sits on the left wall
## and steps down the wall when its screen box would enter the HUD safe band (status / chips).
const SIGN_R := 15.0
const SIGN_LIFTS := [-118.0, -96.0, -76.0, -58.0]
var sign_moves := 0
func saving_sign_rect() -> Rect2:
	if saving_note == null or not is_instance_valid(saving_note) or not saving_note.is_visible_in_tree():
		return Rect2()
	var xf := saving_note.get_global_transform_with_canvas()
	var a := xf * Vector2(-SIGN_R - 2, -SIGN_R - 2)
	var b := xf * Vector2(SIGN_R + 2, SIGN_R + 2)
	return Rect2(a, b - a).abs()

func hud_band() -> Array:
	var out: Array = []
	if main == null or main.room_hud == null:
		return out
	var view: Vector2 = main.get_viewport().get_visible_rect().size
	out.append(Rect2(0, 0, view.x, main.speech_top()))
	out.append_array(main.room_hud.occupied_rects(false))
	return out

func place_saving_sign() -> void:
	if saving_note == null or not is_instance_valid(saving_note):
		return
	# round F UX: a choice card / sheet is up: the sign steps aside (no world icon over a card)
	if main != null and main.has_method("bubbles_hidden") and main.bubbles_hidden():
		saving_note.visible = false
		return
	var base := Iso.grid_to_local(Vector2(0.0, 1.4))
	var band := hud_band()
	for lift in SIGN_LIFTS:
		var p: Vector2 = base + Vector2(0, lift)
		if saving_note.position != p:
			saving_note.position = p
		var r := saving_sign_rect()
		var clear := true
		for h in band:
			if (h as Rect2).has_area() and r.intersects(h as Rect2):
				clear = false
				break
		if clear:
			saving_note.visible = true
			return
	sign_moves += 1
	saving_note.visible = false   # nowhere clear on the wall at this framing: hide rather than collide

func _draw_saving_note() -> void:
	var n := saving_note
	var r := SIGN_R
	n.draw_circle(Vector2.ZERO, r + 2.0, Color(0.93, 0.42, 0.56, 0.9))
	n.draw_circle(Vector2.ZERO, r, Color(1.0, 0.96, 0.86))
	# sofa glyph
	var ink := Color(0.45, 0.28, 0.48)
	n.draw_rect(Rect2(Vector2(-8, 1), Vector2(16, 5)), ink)          # seat
	n.draw_rect(Rect2(Vector2(-7, -3), Vector2(14, 4)), ink)         # back
	n.draw_rect(Rect2(Vector2(-10, -1), Vector2(3, 7)), ink)         # arms
	n.draw_rect(Rect2(Vector2(7, -1), Vector2(3, 7)), ink)
	n.draw_rect(Rect2(Vector2(-8, 6), Vector2(2, 2)), ink)           # feet
	n.draw_rect(Rect2(Vector2(6, 6), Vector2(2, 2)), ink)
	# heart above
	var hc := Vector2(0, -8)
	var pink := Color(0.93, 0.36, 0.52)
	n.draw_circle(hc + Vector2(-2.2, 0), 2.6, pink)
	n.draw_circle(hc + Vector2(2.2, 0), 2.6, pink)
	n.draw_colored_polygon(PackedVector2Array([hc + Vector2(-4.6, 0.8), hc + Vector2(4.6, 0.8), hc + Vector2(0, 5.4)]), pink)

# ---------------------------------------------------------------- round E: Asa and a guest

## One small moment per guest visit: Asa pets the cat, shares a carrot with the rabbit, watches the
## bird. Queued a few seconds after the guest settles; plays only when Asa is free.
const MOMENT_DELAY_S := 5.0
var guest_moments: Array = []      # tests: kinds played
var _moment_kind := ""
var moments_dropped := 0   # review round N UX P1 5 (tests)
var _moment_wait := -1.0
var _moment_walking := false
var carrot: Node2D

func queue_guest_moment(kind: String, delay := MOMENT_DELAY_S) -> void:
	# round G GAME 2: the puppy, hamster and squirrel get their own moment too
	if not kind in ["cat", "rabbit", "bird", "puppy", "hamster", "squirrel"]:
		return
	_moment_kind = kind
	_moment_wait = delay

func _tick_moment(delta: float) -> void:
	if _moment_wait < 0.0 or _moment_walking:
		return
	_moment_wait -= delta
	if _moment_wait > 0.0:
		return
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or ctl.away or ctl.edit_mode or is_busy() or ctl.asa.mode != AsaCharacter.Mode.IDLE:
		_moment_wait = 3.0   # try again soon
		return
	var k := _moment_kind
	if k == "bird":
		_moment_wait = -1.0
		# review round N UX P1 5: "ngắm bạn chim" only while the bird is still on screen
		if main != null and main.has_method("bird_on_screen") and not main.bird_on_screen():
			moments_dropped += 1
			return
		play_guest_moment("bird")
		return
	var g = main.room_guests if main != null else null
	if g == null or g.kind != k or g.phase != "stay" or g.spot_tile.x < 0:
		_moment_wait = -1.0
		return
	var next := _beside(g.spot_tile, ctl.asa.tile)
	if next.x < 0 or Vector2(next - ctl.asa.tile).length() < 0.5:
		_moment_wait = -1.0
		play_guest_moment(k)
		return
	_moment_walking = true
	ctl.asa.arrived.connect(_on_moment_arrived.bind(k), CONNECT_ONE_SHOT)
	ctl.asa.walk_to(next)
	# never wait forever on a walk that got interrupted
	if is_inside_tree():
		get_tree().create_timer(8.0).timeout.connect(func(): _moment_walking = false)

func _on_moment_arrived(_tile: Vector2i, k: String) -> void:
	_moment_walking = false
	_moment_wait = -1.0
	play_guest_moment(k)

## A walkable tile next to [t] (closest to Asa), or (-1, -1).
func _beside(t: Vector2i, from: Vector2i) -> Vector2i:
	var best := Vector2i(-1, -1)
	var bd := 1e9
	var ctl = _ctl()
	for d in [Vector2i(1, 0), Vector2i(0, 1), Vector2i(-1, 0), Vector2i(0, -1)]:
		var n: Vector2i = t + d
		if n == from:
			return n
		if ctl != null and ctl.asa != null and ctl.asa.pathfinder != null and ctl.asa.pathfinder.has_method("walkable") and not ctl.asa.pathfinder.walkable(n):
			continue
		if main.room != null and (n.x < 0 or n.y < 0 or n.x >= main.room.size.x or n.y >= main.room.size.y):
			continue
		var dd := Vector2(n - from).length()
		if dd < bd:
			bd = dd
			best = n
	return best

## Round H GAME 5: which moment plays: Kotlin unlocks variants at 3 / 10 / 25 visits
## (life.treats[].moments = 1..4); they take turns by visit count.
var moment_variants: Array = []     # tests: [kind, variant]
func moment_variant(kind: String) -> int:
	var n := 1
	var visits := 0
	for e in _life().get("treats", []):
		if typeof(e) == TYPE_DICTIONARY and str(e.get("kind", "")) == kind:
			n = clampi(int(e.get("moments", 1)), 1, 3)
			visits = int(e.get("visits", 0))
	return visits % n

func play_guest_moment(kind: String) -> void:
	var ctl = _ctl()
	if ctl == null or ctl.asa == null:
		return
	guest_moments.append(kind)
	var v := moment_variant(kind)
	moment_variants.append([kind, v])
	# round H UX 7: a gentle close-up on the moment, eased back after
	if main != null and main.has_method("guest_close_up") and kind != "bird":
		main.guest_close_up(true)
		if is_inside_tree():
			get_tree().create_timer(2.8).timeout.connect(func(): if main != null: main.guest_close_up(false))
	var g = main.room_guests if main != null else null
	# review round J minor: Asa faces the guest in every variant too (the line talks about it)
	if kind in ["cat", "rabbit", "puppy", "hamster", "squirrel"] and g != null and g.spot_tile.x >= 0:
		var d: Vector2 = Vector2(g.spot_tile) - Vector2(ctl.asa.tile)
		if d.length() > 0.1:
			ctl.asa._set_facing(AsaFacing.from_vector(d, ctl.asa.facing))
	if v > 0:
		_play_variant(kind, v, ctl)
		return
	match kind:
		"cat":
			ctl.asa.play_happy()
			if g != null:
				g.pet()
				if main.room_juice != null:
					main.room_juice.hearts(g.head_point(), 6)
		"rabbit":
			ctl.asa.play_happy()
			_show_carrot()
			if g != null:
				g.pet()
		"bird":
			if ctl.emote != null:
				ctl.emote.pop("note")
		# round G GAME 2: puppy ball toss, hamster sunflower seed, squirrel hides an acorn
		"puppy":
			ctl.asa.play_happy()
			_moment_prop("ball", true)
			if g != null:
				g.pet()
		"hamster":
			ctl.asa.play_happy()
			_moment_prop("seed", false)
			if g != null:
				g.pet()
		"squirrel":
			ctl.asa.play_happy()
			_moment_prop("acorn", false, true)
			if g != null:
				g.pet()
	if main != null and main.home_sfx != null:
		main.home_sfx.play("pop")
	if main == null or not main.has_method("guest_here") or main.guest_here(kind):   # round N UX P1 5
		ctl.say_pool("moment_" + kind)

## Round H GAME 5: variants 1 / 2 (a different beat, prop and line for each species).
func _play_variant(kind: String, v: int, ctl) -> void:
	var g = main.room_guests if main != null else null
	match [kind, v]:
		["cat", 1], ["rabbit", 2], ["hamster", 2]:
			ctl.asa.play_shy()   # quiet closeness
			if ctl.emote != null:
				ctl.emote.pop("heart")
		["cat", 2]:
			ctl.asa.play_happy()
			_moment_prop("ball", true)
		["rabbit", 1], ["puppy", 1], ["hamster", 1]:
			ctl.asa.play_happy()
			if main.room_juice != null and g != null:
				main.room_juice.hearts(g.head_point(), 8)
		["puppy", 2]:
			ctl.asa.play_happy()
			_moment_prop("ball", false, true)
		["squirrel", 1], ["squirrel", 2]:
			ctl.asa.play_happy()
			_moment_prop("acorn", false, v == 1)
		_:
			if ctl.emote != null:
				ctl.emote.pop("note")
	if g != null and kind != "bird":
		g.pet()
	if main != null and main.home_sfx != null:
		main.home_sfx.play("pop")
	if main == null or not main.has_method("guest_here") or main.guest_here(kind):   # round N UX P1 5
		ctl.say_pool("moment_%s_v%d" % [kind, v])

## Round G: a drawn prop for a guest moment. [toss] = arcs from Asa to the guest (the ball);
## [hide] = the squirrel tucks it down out of sight (the acorn) at the end.
var moment_props: Array = []
var moment_prop: Node2D = null   # round H UX 5: a soft drawn TreatProp, no HUD glyph in the world
func _moment_prop(icon: String, toss := false, hide := false) -> void:
	var g = main.room_guests if main != null else null
	var ctl = _ctl()
	if g == null or ctl == null or ctl.asa == null:
		return
	moment_props.append(icon)
	if moment_prop != null and is_instance_valid(moment_prop):
		moment_prop.queue_free()
	moment_prop = TreatProp.make(icon, 20.0)
	moment_prop.name = "Moment_" + icon
	var at: Vector2 = g.pos + Vector2(-30 * g._face, -2)
	g.add_child(moment_prop)
	moment_prop.position = at
	if not is_inside_tree():
		return
	var n := moment_prop
	if toss and not reduced_motion():
		var from: Vector2 = g.to_local(ctl.asa.get_global_transform() * Vector2(0, -60))
		n.position = from
		var tw := create_tween()
		tw.tween_method(func(t: float):
			if is_instance_valid(n):
				n.position = from.lerp(at, t) + Vector2(0, -80.0 * sin(PI * t)), 0.0, 1.0, 0.7)
	elif hide and not reduced_motion():
		var tw2 := create_tween()
		tw2.tween_interval(1.6)
		tw2.tween_property(n, "position", at + Vector2(0, 14), 0.5)
		tw2.parallel().tween_property(n, "modulate:a", 0.0, 0.5)
	UiKit.free_later(n, 4.0)

func reduced_motion() -> bool:
	var ctl = _ctl()
	return ctl != null and ctl.get("reduced_motion") == true

## A code-drawn carrot between Asa and the bunny for a few seconds.
func _show_carrot() -> void:
	var g = main.room_guests if main != null else null
	if g == null:
		return
	if carrot != null and is_instance_valid(carrot):
		carrot.queue_free()
	carrot = TreatProp.make("carrot", 22.0)
	carrot.name = "Carrot"
	carrot.position = g.pos + Vector2(-26 * g._face, 4)
	g.add_child(carrot)
	if is_inside_tree():
		var c := carrot
		UiKit.free_later(c, 4.0)

func _on_gift_opened(g: Dictionary) -> void:
	gift_opened.append(g)
	var t := _t()
	var from := Vector2(400, 300)
	if gift_node != null and is_instance_valid(gift_node):
		from = gift_node.get_global_transform_with_canvas() * Vector2(0, -14)
	if main.room_juice != null and main.room_hud != null and main.room_hud.jar_chip != null:
		main.room_juice.coins(from, main.room_hud.jar_chip.get_global_rect().get_center(), 8)
	var who := str((t["guests"] as Dictionary).get(str(g.get("kind", "")), ""))
	var gm := int(g.get("milestone", 0))
	# round G: the weekend gift (3 species this week) and a met taste's small gift have their own text
	if str(g.get("kind", "")) == "weekly":
		main.room_hud.toast(str(t.get("gift_weekly", "%d")) % int(g.get("coins", 0)), 3.0)
	elif gm >= 1000000 and t.has("gift_taste"):
		main.room_hud.toast(str(t["gift_taste"]) % [who.capitalize() if not english else who, int(g.get("coins", 0))], 3.0)
	else:
		main.room_hud.toast(t["gift"] % [who.capitalize() if not english else who, int(g.get("coins", 0))], 3.0)
	haptic()
	var gc = _ctl()
	if gc != null and gc.asa != null and not gc.away:
		gc.asa.play_happy()   # round F: a gift makes her bounce

func _draw_gift() -> void:
	var tt := float(Time.get_ticks_msec()) / 1000.0
	var n := gift_node
	n.draw_set_transform(Vector2(0, 2), 0.0, Vector2(1.0, 0.35))
	n.draw_circle(Vector2.ZERO, 16.0, Color(0, 0, 0, 0.14))
	n.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	var bob := sin(tt * 3.0) * 2.0
	var box := Rect2(Vector2(-12, -22 + bob), Vector2(24, 20))
	n.draw_rect(box, Color(0.98, 0.72, 0.8))
	n.draw_rect(Rect2(box.position + Vector2(-2, -5), Vector2(28, 7)), Color(0.95, 0.56, 0.68))
	n.draw_rect(Rect2(Vector2(-2, box.position.y - 5), Vector2(4, 25)), Color(1, 0.92, 0.6))
	n.draw_circle(Vector2(-4, box.position.y - 7), 4.0, Color(1, 0.92, 0.6))
	n.draw_circle(Vector2(4, box.position.y - 7), 4.0, Color(1, 0.92, 0.6))
	for i in 4:
		var a := tt * 1.6 + TAU * float(i) / 4.0
		var p := Vector2(cos(a) * 22.0, -16.0 + sin(a) * 10.0)
		var s := 3.0 + 2.0 * absf(sin(tt * 4.0 + i))
		var pts := PackedVector2Array()
		for j in 8:
			var aa := TAU * j / 8.0
			pts.append(p + Vector2.from_angle(aa) * (s if j % 2 == 0 else s * 0.35))
		n.draw_colored_polygon(pts, Color(1, 0.88, 0.45, 0.9))

# ---------------------------------------------------------------- away visits + return card

## On every life snapshot: queue the away message and the return card once per session.
func on_life(l: Dictionary) -> void:
	sync_gift()
	sync_saving_note(l.get("saving", {}) if typeof(l.get("saving", {})) == TYPE_DICTIONARY else {})
	# round E: the guaranteed live meeting: a guest Kotlin says is napping here is already in the room
	var nap: Dictionary = l.get("napping", {}) if typeof(l.get("napping", {})) == TYPE_DICTIONARY else {}
	if not nap.is_empty() and main != null and main.room_guests != null:
		var until := int(nap.get("untilMs", 0))
		if until <= 0 or until > HomeClock.epoch_ms():
			main.room_guests.arrive_napping(str(nap.get("kind", "")), until, HomeClock.epoch_ms())
	# review r3: guests come sooner while the guest task or the pet wish is still open today
	if main != null and main.room_guests != null and main.room_guests.has_method("set_eager"):
		main.room_guests.set_eager(guest_wanted(l))
	if not away_shown and not (l.get("away", []) as Array).is_empty() and _away_wait < 0.0:
		_away_wait = 2.5
	if not return_shown and _return_wait < 0.0 and main != null and main.room_companion != null:
		var c: Dictionary = main.room_companion.return_card_today()
		var seen: bool = main.room_hud != null and main.room_hud.flag("return_" + str(c.get("date", "")))
		if not (c.get("items", []) as Array).is_empty() and not seen:
			_return_wait = 1.5

static func guest_wanted(l: Dictionary) -> bool:
	for tk in l.get("tasks", []):
		if typeof(tk) == TYPE_DICTIONARY and str(tk.get("id", "")) == "guest" and not bool(tk.get("done", false)):
			return true
	var w: Dictionary = l.get("wish", {})
	return str(w.get("action", "")) == "pet" and not bool(w.get("done", false))

func away_text(kinds: Array) -> String:
	var t := _t()
	var names: Array = []
	for k in kinds:
		var nm := str((t["guests"] as Dictionary).get(k, k))
		if not nm in names:
			names.append(nm)
	# review r4: the greeting points at the traces they left
	return t["away"] % (t["and"] as String).join(names) + " " + str(t["trace_hint"])

func show_away() -> bool:
	var kinds: Array = []
	for a in main.home_life.away():
		kinds.append(str(a.get("kind", "")))
	if kinds.is_empty():
		return false
	away_shown = true
	_away_wait = -1.0
	var msg := away_text(kinds)
	var ctl = _ctl()
	if ctl != null and ctl.speech != null and not ctl.away:
		ctl.speech.say(msg, ctl.asa)
		if main.home_sfx != null:
			main.home_sfx.play("speech")
	else:
		main.room_hud.toast(msg, 3.6)
	# review r4: a tappable trace per guest: paw prints to the rug, tiny bunny prints to a plant,
	# a feather by the door
	if main.room_traces != null and main.room != null:
		var d: Array = main.room.door_tiles()
		var from: Vector2i = d[0] if not d.is_empty() else Vector2i(0, 0)
		var rug := rug_node()
		var mid := Vector2i(main.room.size.x / 2, main.room.size.y / 2)
		for k in kinds:
			match k:
				"cat":
					main.room_traces.add_paws(from, rug.tile_rect.get_center() if rug != null else mid, "cat")
				"rabbit":
					main.room_traces.add_paws(from, mid + Vector2i(1, 1), "rabbit")
				"bird":
					main.room_traces.add_feather(from + Vector2i(1, 0))
	main.home_life.away_seen()
	return true

var trace_taps: Array = []          # review r4 tests

## Review r4: tapping an away trace: Asa tells whose it is, a few hearts, the trace clears.
func tap_trace(guest: String) -> bool:
	if guest == "":
		return false
	trace_taps.append(guest)
	var t := _t()
	var line := str((t["guest_trace"] as Dictionary).get(guest, (t["guest_trace"] as Dictionary)["gift"]))
	var ctl = _ctl()
	if ctl != null and ctl.speech != null and not ctl.away:
		ctl.speech.say(line, ctl.asa)
	elif main.room_hud != null:
		main.room_hud.toast(line, 3.0)
	if main.room_traces != null:
		main.room_traces.clear_away_trace(guest)
	if main.home_life != null:
		main.home_life.event("notice")   # round F: noticing a trace completes today's first task
	_sparkle_asa(4)
	haptic()
	return true

## Review r4: a special visit's souvenir (Kotlin rolled it): a toast and hearts.
func on_souvenir(r: Dictionary) -> bool:
	var id := str(r.get("souvenir", ""))
	if id == "" or main == null or main.home_life == null:
		return false
	var t := _t()
	for sv in main.home_life.souvenirs():
		if str(sv.get("id", "")) == id:
			var who := str((t["guests"] as Dictionary).get(str(sv.get("kind", "")), ""))
			main.room_hud.toast(t["souvenir"] % [who.substr(0, 1).to_upper() + who.substr(1), str(sv.get("nameEn" if english else "name", id))], 3.6)
			_sparkle_asa(6)
			return true
	return false

func show_return_card() -> bool:
	if main.room_companion == null:
		return false
	var c: Dictionary = main.room_companion.return_card_today()
	if (c.get("items", []) as Array).is_empty():
		return false
	return_shown = true
	_return_wait = -1.0
	main.room_companion.open_card("return")
	if main.room_hud != null:
		main.room_hud.set_flag("return_" + str(c.get("date", "")))
	return true

func _tick_once(delta: float) -> void:
	var ctl = _ctl()
	var free: bool = ctl != null and ctl._greeted and not is_busy() and not (main.room_companion != null and main.room_companion.is_open()) \
		and not (main.room_hud != null and main.room_hud.tip_panel != null and main.room_hud.tip_panel.visible)
	if _return_wait >= 0.0 and free:
		_return_wait -= delta
		if _return_wait < 0.0:
			show_return_card()
			return
	if _away_wait >= 0.0 and free and ctl.speech != null and not ctl.speech.is_showing():
		_away_wait -= delta
		if _away_wait < 0.0:
			show_away()

func _process(delta: float) -> void:
	if main == null or (("paused" in main) and main.paused):
		return
	tick_micro(delta)
	tick_proposals(delta)
	_tick_once(delta)
	_tick_moment(delta)
	place_saving_sign()
	if gift_node != null and is_instance_valid(gift_node):
		gift_node.queue_redraw()
