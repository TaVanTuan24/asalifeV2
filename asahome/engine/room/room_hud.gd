## In-room HUD (G6 redesign, P1 slice). One bottom dock of hand-drawn icon buttons (Về, Cửa hàng,
## Kho đồ, Trang trí, Điều ước, Nhật ký, Quà) sits at the bottom right, under the editor column and
## clear of the room diamond. The balance is a coin jar at the top left; Asa's status, the friendship
## bar and small info chips run along the top. The old left column is gone, so the room gets that
## width back. Navigation is an `event.ui` request; Kotlin owns all screens.
class_name RoomHud
extends CanvasLayer

signal back_pressed()
signal shop_pressed()
signal inventory_pressed()
signal outfit_pressed()   # app-debug only (vc21): preview DEFAULT/PAJAMA/OFFICE on demand
signal coins_pressed()    # app-debug only (vc21): request Kotlin DEBUG_GRANT_COINS
signal room_pressed(room_id: String)
signal style_pressed(style_id: String)
signal style_toggle_pressed()
signal gift_pressed()     # P1 R1: open today's gift box
signal wish_pressed()     # P1 C1: Asa's wishes card
signal diary_pressed()    # P1 A4: Asa's diary
signal more_pressed()     # wave 1: dock expand / collapse
signal care_pressed()     # review r2: persistent care / heart button on the dock
signal settings_pressed() # review r2: Lời mời / Nhạc nền moved out of the journal
signal help_pressed()     # round H UX 6: replay the onboarding tips from Khác…
signal tasks_pressed()    # review r2: "Việc nhỏ x/3 · ước y/1" chip opens the checklist

const VI := {"back": "Về app", "care": "Chăm sóc", "settings": "Cài đặt", "tasks_chip": "Việc nhỏ %d/%d", "chain_chip": "truyện %d/%d", "reconnecting": "Đang kết nối lại…", "mood_word": "bạn thấy %s",
	"moods": {"happy": "vui", "ok": "bình thường", "tired": "mệt", "sad": "buồn", "stressed": "căng thẳng"}, "shop": "Cửa hàng", "inventory": "Kho đồ", "coins": "%s xu", "outfit": "Đổi đồ (debug)", "grant": "+500 xu (debug)", "style": "Trang trí",
	"wish": "Asa mong", "diary": "Nhật ký", "gift": "Quà", "help": "Hướng dẫn",
	"comfort": "Phòng ấm cúng %d điểm", "collection": "có %d trên %d món đồ", "got_it": "Đã hiểu",
	"tasks": "Nhiệm vụ %d/%d", "affection": "%s", "bond_next": "%d/%d", "bond_max": "Tối đa", "project": "Dự án: %s",
	"streak": "%d ngày bên nhau", "gift_today": "Quà hôm nay: +%d xu",
	"wish_done": "Điều ước thành sự thật: +%d xu", "bond_up": "Thân thiết hơn: %s, +%d xu", "welcome": "Mừng bạn về: +%d xu",
	"left_min": "còn %d phút", "left_hour": "còn %d giờ %d phút", "left_hour0": "còn %d giờ", "work_with": "Asa đang làm việc cùng bạn",
	"tip1": "Chạm vào Asa để trò chuyện với cô ấy.",
	"tip2": "Bấm Sắp xếp (góc phải) để dọn và đặt đồ.",
	"tip3": "Cửa hàng dùng xu AsaLife, không mua trong ứng dụng.",
	"tip_care": "Bấm Chăm sóc để pha trà, ôm gấu hay đọc sách cùng Asa.", "tip_tasks": "Chip Việc nhỏ là việc hôm nay, xong thì nhận xu.",
	"tip_guest": "Có bạn nhỏ ghé chơi! Chạm vào bạn ấy để chào và cho ăn.",
	"more": "Khác…", "less": "Thu gọn",
	"camera_hint": "Chạm đúp để xem cả phòng, chạm đúp lần nữa để lại gần Asa.",
	"guest_photo": "Có khách nhỏ ghé chơi. Chụp ảnh nhé!", "keepsake_new": "Kỷ niệm mới: %s",
	"overview_hint": "Đang xem cả phòng. Chạm đúp để lại gần Asa."}
const EN := {"back": "Back to app", "care": "Care", "settings": "Settings", "tasks_chip": "Tasks %d/%d", "chain_chip": "story %d/%d", "reconnecting": "Reconnecting…", "mood_word": "you feel %s",
	"moods": {"happy": "happy", "ok": "okay", "tired": "tired", "sad": "sad", "stressed": "stressed"}, "shop": "Shop", "inventory": "Items", "coins": "%s coins", "outfit": "Outfit (debug)", "grant": "+500 coins (debug)", "style": "Decor",
	"wish": "Wishes", "diary": "Diary", "gift": "Gift", "help": "Help",
	"comfort": "Cosy room, %d points", "collection": "%d of %d items", "got_it": "Got it",
	"tasks": "Tasks %d/%d", "affection": "%s", "bond_next": "%d/%d", "bond_max": "Max", "project": "Project: %s",
	"streak": "%d days together", "gift_today": "Today's gift: +%d coins",
	"wish_done": "Wish came true: +%d coins", "bond_up": "Closer now: %s, +%d coins", "welcome": "Welcome back: +%d coins",
	"left_min": "%d min left", "left_hour": "%d h %d min left", "left_hour0": "%d h left", "work_with": "Asa is working with you",
	"tip1": "Tap Asa to hear from her.",
	"tip2": "Use Arrange (right corner) to move and place furniture.",
	"tip3": "The shop spends your AsaLife coins, no in-app purchases.",
	"tip_care": "Tap Care to make tea, hug the teddy or read with Asa.", "tip_tasks": "The Tasks chip shows today's little jobs; finish them for coins.",
	"tip_guest": "A little friend is visiting! Tap them to say hi and give a treat.",
	"more": "Other…", "less": "Less",
	"camera_hint": "Double-tap to see the whole room, double-tap again to get close to Asa.",
	"guest_photo": "A little guest is in the room. Take a photo!", "keepsake_new": "New keepsake: %s",
	"overview_hint": "Whole room view. Double-tap to get close to Asa."}

const DOCK_BTN := Vector2(78, 70)
const DOCK_BTN_SHORT := Vector2(70, 60)
## Wave 1 readability: no HUD text below MIN_FONT canvas px (captions under icons: CAPTION_FONT),
## and every touch target at least 48 dp (ScreenLayout.dp) tall and wide.
const MIN_FONT := 16
const CAPTION_FONT := 14
## Review round M UX 5: one type scale. HUD chips top out at TYPE_CHIP; every card (story, chapter,
## lì xì) reads at least that big, titles a step above.
const TYPE_CHIP := 18
const TYPE_CARD := 18
const TYPE_CARD_TITLE := 21
## Review round N UX P2 6: the smallest text on a card (project, play, tea, guest bar) is at least
## 0.9x the HUD chip type (18 -> 17)
const TYPE_CARD_MIN := 17
const DOCK_COLLAPSE_S := 8.0
const FLAGS_PATH := "user://asahome_vc22.cfg"
## Round M tech P1: the one-time hints / tips file, injectable (the test runner points each suite at
## its own fresh file, so no run depends on a shared user://asahome_vc22.cfg left by another).
static var flags_path := FLAGS_PATH
const CHIP_H := 40.0
const INK := Color(0.3, 0.2, 0.36)

var root: Control
var dock: PanelContainer
var row: GridContainer          # dock buttons (review r2: wraps to two rows instead of covering the room)
var btn_back: Button
var btn_shop: Button
var btn_inventory: Button
var btn_help: Button
var btn_more_items: Button
var btn_style: Button
var btn_wish: Button
var btn_diary: Button
var btn_gift: Button
var gift_icon: HudIcon
var wish_icon: HudIcon
var gift_badge: Label
var wish_badge: Label
var jar_chip: PanelContainer
var coins_label: Label
var status_chip: PanelContainer
var status_label: Label
var bond_chip: PanelContainer
var affection_label: Label      # bond / affection level name
var bond_bar: ProgressBar
var bond_count: Label
var streak_label: Label
var comfort_label: Label
var tasks_label: Label
var project_badge: Label
var _chips := {}                # label -> chip panel
var tip_panel: PanelContainer
var tip_label: Label
var tip_got: Button
var toast_label: Label
var sfx: HomeSfx
var _toast_t := 0.0
var _tip_i := 0
var _english := false
var fps_label: Label
var btn_outfit: Button
var btn_coins: Button
var room_bar: HBoxContainer
var style_panel: VBoxContainer
var _rooms: Array = []
var _active_room := ""
var _styles: Array = []
var _edit_mode := false
var _pending_presence_toast := ""
var _style_open := false
var _texts := VI
var _coins := -1
var app_debug := false
var _layout: ScreenLayout = null
var room_shape := PackedVector2Array()   # room floor+walls in viewport coords (main, after camera fit)
var status_base := ""
var minutes_left := -1
var gift_waiting := false
## Round I GAME 4: the week's recap waits behind a badge on Nhật ký (never opens by itself).
var recap_waiting := false
var diary_badge: Label
var wishes_open := 0
var _bond := {}
var status_bar: PanelContainer   # wave 1: coin jar + bond + Asa status merged into one chip
var btn_more: Button
var more_badge: Label
var dock_expanded := true
## Review r3: at most 5 items in the dock (Về, Chăm sóc, Cửa hàng, Kho đồ, Thêm); Trang trí,
## Điều ước, Nhật ký, Quà and Cài đặt sit behind Thêm in [more_panel]. A chevron collapses it.
const DOCK_MAX := 5
var STABLE_MORE: Array = []   # round J: the Thêm buttons that keep their slot (set in _ready)
var more_panel: PanelContainer
var more_row: GridContainer
var more_open := false
var btn_collapse: Button
var _dock_idle_t := 0.0
var _want_vis := {}              # dock button -> wanted visibility when the dock is expanded
var touch_min := 48.0
var host_flags := {}             # wave 2: HUD flags mirrored from Kotlin (scene.load local.flags)
var btn_care: Button             # review r2
var btn_settings: Button         # review r2
var tasks_chip: Button           # review r2: "Việc nhỏ x/3 · ước y/1"
var chain_read := 0              # round H: the week's story chain
var chain_total := 0
var tasks_done := 0
var tasks_total := 0
var wish_done := 0
var mood_word := ""              # review r2: today's mood in the status chip
var reconnecting := false        # review r2: a life / shop action is waiting for the host
var toast_blocker: Callable      # review r2: main says when a dialog / menu / bubble is up
var _toast_queue: Array = []     # [text, seconds]
var _toast_wait := 0.0
var on_flag_changed: Callable    # main: forwards flag writes to Kotlin

func _ready() -> void:
	layer = 12
	root = Control.new()
	root.name = "RoomHudRoot"
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(root)
	# ---- bottom dock
	dock = PanelContainer.new()
	dock.name = "Dock"
	dock.mouse_filter = Control.MOUSE_FILTER_IGNORE
	dock.add_theme_stylebox_override("panel", _panel_box(Color(1, 0.97, 0.94, 0.9), 26, 8))
	root.add_child(dock)
	row = GridContainer.new()
	row.name = "NavRow"
	row.columns = 12
	row.add_theme_constant_override("h_separation", 10)
	row.add_theme_constant_override("v_separation", 4)
	row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	dock.add_child(row)
	btn_back = _dock_button("back", "home", back_pressed)
	btn_shop = _dock_button("shop", "bag", shop_pressed)
	btn_inventory = _dock_button("inventory", "box", inventory_pressed)
	btn_style = _dock_button("style", "brush", style_toggle_pressed)
	btn_wish = _dock_button("wish", "star", wish_pressed)
	btn_diary = _dock_button("diary", "book", diary_pressed)
	btn_gift = _dock_button("gift", "gift", gift_pressed)
	btn_care = _dock_button("care", "heart", care_pressed)
	btn_settings = _dock_button("settings", "gear", settings_pressed)
	# round H UX 6: Khác… holds Cài đặt, Nhật ký, Kho đồ (when the dock is collapsed) and Hướng dẫn
	btn_help = _dock_button("help", "help", help_pressed)
	btn_more_items = _dock_button("more_items", "box", inventory_pressed)
	help_pressed.connect(replay_tips)
	btn_more = _dock_button("more", "dots", more_pressed)
	more_badge = _badge(btn_more)
	more_pressed.connect(func(): set_more_open(not more_open))
	btn_collapse = Button.new()
	btn_collapse.name = "Btn_collapse"
	btn_collapse.focus_mode = Control.FOCUS_NONE
	# review r3 UX: an edge tab on top of the dock (touch_min square), not a grid cell
	for st in ["normal", "hover", "pressed"]:
		var tsb := _panel_box(Color(1, 0.97, 0.95, 0.95) if st != "pressed" else Color(1, 0.88, 0.92), 14, 4)
		tsb.corner_radius_bottom_left = 0
		tsb.corner_radius_bottom_right = 0
		btn_collapse.add_theme_stylebox_override(st, tsb)
	btn_collapse.custom_minimum_size = Vector2(48, 48)
	var chev := HudIcon.make("chevron_down", 28)
	chev.name = "Icon"
	btn_collapse.add_child(chev)
	btn_collapse.resized.connect(func(): chev.position = ((btn_collapse.size - chev.size) * 0.5).floor())
	btn_collapse.pressed.connect(func():
		_click()
		set_dock_expanded(not dock_expanded))
	gift_icon = btn_gift.get_node("Icon")
	wish_icon = btn_wish.get_node("Icon")
	gift_badge = _badge(btn_gift)
	wish_badge = _badge(btn_wish)
	diary_badge = _badge(btn_diary)
	style_toggle_pressed.connect(func(): _toggle_style_panel())
	for b in [btn_back, btn_care, btn_shop, btn_inventory, btn_settings, btn_help, btn_more_items]:
		_want_vis[b] = true
	for b in [btn_style, btn_wish, btn_diary, btn_gift]:
		_want_vis[b] = false
		b.visible = false
	root.add_child(btn_collapse)
	for b in [btn_back, btn_care, btn_shop, btn_inventory, btn_more]:
		row.add_child(b)
	more_panel = PanelContainer.new()
	more_panel.name = "MorePanel"
	more_panel.visible = false
	more_panel.mouse_filter = Control.MOUSE_FILTER_STOP
	more_panel.add_theme_stylebox_override("panel", _panel_box(Color(1, 0.97, 0.94, 0.96), 26, 8))
	root.add_child(more_panel)
	more_row = GridContainer.new()
	more_row.name = "MoreRow"
	more_row.columns = DOCK_MAX
	more_row.add_theme_constant_override("h_separation", 10)
	more_row.add_theme_constant_override("v_separation", 6)
	more_row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	more_panel.add_child(more_row)
	STABLE_MORE = [btn_diary, btn_style, btn_wish, btn_gift]
	for b in [btn_more_items, btn_diary, btn_style, btn_wish, btn_gift, btn_settings, btn_help]:
		more_row.add_child(b)
		b.pressed.connect(func(): set_more_open(false))
	# ---- top: coin jar, status, bond, info chips
	jar_chip = _chip_panel("JarChip")
	var jar_row := HBoxContainer.new()
	jar_row.add_theme_constant_override("separation", 4)
	jar_row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	jar_chip.add_child(jar_row)
	jar_row.add_child(HudIcon.make("jar", 34))
	coins_label = _label(22)
	coins_label.name = "Coins"
	coins_label.add_theme_constant_override("outline_size", 0)
	jar_row.add_child(coins_label)
	_chips[coins_label] = jar_chip
	status_label = _chip_label("Status", TYPE_CHIP)
	status_chip = _chips[status_label]
	bond_chip = _chip_panel("BondChip")
	var brow := HBoxContainer.new()
	brow.add_theme_constant_override("separation", 6)
	brow.mouse_filter = Control.MOUSE_FILTER_IGNORE
	bond_chip.add_child(brow)
	brow.add_child(HudIcon.make("heart", 26))
	var bcol := VBoxContainer.new()
	bcol.add_theme_constant_override("separation", 0)
	bcol.mouse_filter = Control.MOUSE_FILTER_IGNORE
	brow.add_child(bcol)
	affection_label = _label(MIN_FONT)
	affection_label.name = "Affection"
	affection_label.add_theme_constant_override("outline_size", 0)
	bcol.add_child(affection_label)
	bond_bar = ProgressBar.new()
	bond_bar.name = "BondBar"
	bond_bar.show_percentage = false
	bond_bar.custom_minimum_size = Vector2(120, 9)
	bond_bar.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var bg := StyleBoxFlat.new()
	bg.bg_color = Color(0.93, 0.87, 0.92)
	bg.set_corner_radius_all(5)
	var fill := StyleBoxFlat.new()
	fill.bg_color = HudIcon.PINK.darkened(0.05)
	fill.set_corner_radius_all(5)
	bond_bar.add_theme_stylebox_override("background", bg)
	bond_bar.add_theme_stylebox_override("fill", fill)
	bcol.add_child(bond_bar)
	bond_count = _label(CAPTION_FONT)
	bond_count.add_theme_constant_override("outline_size", 0)
	brow.add_child(bond_count)
	_chips[affection_label] = bond_chip
	streak_label = _chip_label("Streak", 16)
	comfort_label = _chip_label("Comfort", 16)
	tasks_label = _chip_label("Tasks", 16)
	project_badge = _chip_label("ProjectBadge", 16)
	for lab in [status_label, affection_label, streak_label, comfort_label, tasks_label, project_badge]:
		_set_shown(lab, false)
	_build_status_bar()
	_build_tasks_chip()
	_make_tip_panel()
	toast_label = _label(20)
	toast_label.name = "HudToast"
	toast_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	toast_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	toast_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	toast_label.add_theme_constant_override("outline_size", 0)
	toast_label.add_theme_color_override("font_color", Color(1, 1, 1))
	toast_label.add_theme_stylebox_override("normal", toast_style())
	toast_label.visible = false
	# review round J U5: the next queued toast peeks under the current one (same pill, stacked)
	toast_next = _label(17)
	toast_next.name = "HudToastNext"
	toast_next.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	toast_next.add_theme_constant_override("outline_size", 0)
	toast_next.add_theme_color_override("font_color", Color(1, 1, 1))
	toast_next.add_theme_stylebox_override("normal", toast_style())
	toast_next.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	toast_next.modulate.a = 0.82
	toast_next.visible = false
	root.add_child(toast_label)
	fps_label = _label(MIN_FONT)
	fps_label.name = "Fps"
	fps_label.visible = false
	fps_label.text = ""
	root.add_child(fps_label)
	btn_outfit = _button("outfit", outfit_pressed, 200)
	btn_outfit.visible = debug_enabled()
	root.add_child(btn_outfit)
	btn_coins = _button("grant", coins_pressed, 200)
	btn_coins.visible = debug_enabled()
	root.add_child(btn_coins)
	room_bar = HBoxContainer.new()
	room_bar.name = "RoomBar"
	room_bar.add_theme_constant_override("separation", 8)
	room_bar.mouse_filter = Control.MOUSE_FILTER_IGNORE
	root.add_child(room_bar)
	style_panel = VBoxContainer.new()
	style_panel.name = "StylePanel"
	style_panel.visible = false
	style_panel.add_theme_constant_override("separation", 6)
	root.add_child(style_panel)
	_refresh_texts()
	apply_layout(ScreenLayout.make(get_viewport().get_visible_rect().size))

# ---------------------------------------------------------------- building blocks

const CHIP_BG := Color(1, 0.97, 0.95, 0.92)   # round G UX 12: one chip style (status + Việc nhỏ)
func _panel_box(c: Color, radius: int, margin: int) -> StyleBoxFlat:
	var sb := StyleBoxFlat.new()
	sb.bg_color = c
	sb.set_corner_radius_all(radius)
	sb.border_color = Color(0.55, 0.42, 0.62, 0.55)
	sb.set_border_width_all(2)
	sb.content_margin_left = margin + 4
	sb.content_margin_right = margin + 4
	sb.content_margin_top = margin * 0.5
	sb.content_margin_bottom = margin * 0.5
	sb.shadow_color = Color(0.3, 0.15, 0.3, 0.12)
	sb.shadow_size = 4
	sb.shadow_offset = Vector2(0, 2)
	return sb

## Wave 1: one status chip. The jar, bond and status panels move inside one rounded panel with
## thin dividers; streak / comfort / tasks / project are no longer HUD pills (see journal_stats()).
func _build_status_bar() -> void:
	status_bar = PanelContainer.new()
	status_bar.name = "StatusBar"
	status_bar.mouse_filter = Control.MOUSE_FILTER_IGNORE
	status_bar.add_theme_stylebox_override("panel", _panel_box(CHIP_BG, 22, 8))
	root.add_child(status_bar)
	var hb := HBoxContainer.new()
	hb.name = "StatusRow"
	hb.add_theme_constant_override("separation", 10)
	hb.mouse_filter = Control.MOUSE_FILTER_IGNORE
	status_bar.add_child(hb)
	var first := true
	for chip in [jar_chip, bond_chip, status_chip]:
		if not first:
			var sep := ColorRect.new()
			sep.name = "Sep%d" % hb.get_child_count()   # unique: a second "Sep" was renamed and taken for a chip
			sep.set_meta("sep", true)
			sep.color = Color(0.55, 0.42, 0.62, 0.35)
			sep.custom_minimum_size = Vector2(2, 26)
			sep.size_flags_vertical = Control.SIZE_SHRINK_CENTER
			sep.mouse_filter = Control.MOUSE_FILTER_IGNORE
			hb.add_child(sep)
		first = false
		root.remove_child(chip)
		chip.add_theme_stylebox_override("panel", StyleBoxEmpty.new())
		chip.size_flags_vertical = Control.SIZE_SHRINK_CENTER
		hb.add_child(chip)
	_sync_separators()

## Review r2: the daily loop on the main HUD. Tapping it opens the checklist (RoomR2).
func _build_tasks_chip() -> void:
	tasks_chip = Button.new()
	tasks_chip.name = "TasksChip"
	tasks_chip.focus_mode = Control.FOCUS_NONE
	tasks_chip.add_theme_font_size_override("font_size", ScreenLayout.type(MIN_FONT))
	tasks_chip.add_theme_color_override("font_color", INK)
	tasks_chip.add_theme_color_override("font_hover_color", INK)
	tasks_chip.add_theme_color_override("font_pressed_color", INK)
	# round G UX 12: the same chip style as the status chip (cream, lavender border, radius 22)
	for st in ["normal", "hover", "pressed"]:
		var sb := _panel_box(CHIP_BG if st != "pressed" else CHIP_BG.darkened(0.08), 22, 8)
		tasks_chip.add_theme_stylebox_override(st, sb)
	tasks_chip.custom_minimum_size.y = ScreenLayout.dp(TOP_CHIP_DP)
	var ic := HudIcon.make("star", 26)
	ic.name = "Icon"
	tasks_chip.add_child(ic)
	tasks_chip.resized.connect(func(): ic.position = Vector2(10, (tasks_chip.size.y - ic.size.y) * 0.5))
	tasks_chip.pressed.connect(func():
		_click()
		tasks_pressed.emit())
	tasks_chip.visible = false
	root.add_child(tasks_chip)

## Review r2: "Việc nhỏ x/3 · ước y/1" from the Kotlin life snapshot.
func set_life(l: Dictionary) -> void:
	var tasks: Array = l.get("tasks", [])
	tasks_total = tasks.size()
	tasks_done = tasks.filter(func(t): return typeof(t) == TYPE_DICTIONARY and bool(t.get("done", false))).size()
	wish_done = 1 if bool((l.get("wish", {}) as Dictionary).get("done", false)) else 0
	# round H GAME 6: the story chain mid-week on the chip ("truyện 3/7")
	var q: Dictionary = l.get("quest", {}) if typeof(l.get("quest", {})) == TYPE_DICTIONARY else {}
	chain_read = int(q.get("read", 0))
	chain_total = int(q.get("total", 0))
	_render_tasks_chip()

func _render_tasks_chip() -> void:
	if tasks_chip == null:
		return
	tasks_chip.text = "      " + (_texts["tasks_chip"] % [tasks_done, maxi(tasks_total, 3)])
	if chain_total > 0 and chain_read < chain_total:
		tasks_chip.text += "  ·  " + (_texts.get("chain_chip", "%d/%d") % [chain_read, chain_total])
	tasks_chip.visible = tasks_total > 0 and not _edit_mode
	if _layout != null:
		_layout_top()

func tasks_chip_text() -> String:
	return tasks_chip.text.strip_edges() if tasks_chip != null else ""

## Review r2: a rounded pill (top centre, under the status chip).
## Review r3 UX: reward text colour with 4.5:1 or better on the cream cards.
const REWARD_GOLD := Color(0.541, 0.380, 0.086)   # #8A6116
const MUTED := Color(0.45, 0.40, 0.47)
## Round E UX: text colours on the cream card at 4.5:1 or better (test_r5 checks them).
const OK_GREEN := Color(0.184, 0.42, 0.27)      # wish done / lure met, 6.0:1
const HEAD_PINK := Color(0.55, 0.28, 0.42)      # section headers, 6.1:1
const HEAD_PLUM := Color(0.47, 0.34, 0.55)      # plum text, 5.6:1
const WARN_RED := Color(0.62, 0.26, 0.3)        # blocked note, 5.9:1

static func toast_style() -> StyleBoxFlat:
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(0.33, 0.22, 0.38, 0.9)
	sb.set_corner_radius_all(26)
	sb.content_margin_left = 22
	sb.content_margin_right = 22
	sb.content_margin_top = 10
	sb.content_margin_bottom = 10
	sb.shadow_color = Color(0.2, 0.1, 0.2, 0.18)
	sb.shadow_size = 6
	return sb

func _sync_separators() -> void:
	if status_bar == null:
		return
	var hb := status_bar.get_node("StatusRow")
	var kids := hb.get_children()
	# review r3: one separator between two shown chips, never two in a row or one at an end
	var seen_chip := false
	for i in kids.size():
		if kids[i].has_meta("sep"):
			kids[i].visible = false
	for i in kids.size():
		if kids[i].has_meta("sep") or not kids[i].visible:
			continue
		if seen_chip:
			for j in range(i - 1, -1, -1):
				if kids[j].has_meta("sep"):
					kids[j].visible = true
					break
		seen_chip = true

## Stats that used to be HUD pills, now shown in the journal (diary card) header.
func journal_stats() -> Array:
	var out: Array = []
	for lab in [streak_label, comfort_label, tasks_label, project_badge]:
		if lab != null and lab.text != "":
			out.append(lab.text)
	return out

func text_of(key: String) -> String:
	return str(_texts.get(key, key))

# ---------------------------------------------------------------- flags (one-time hints)

func flag(key: String) -> bool:
	if host_flags.has(key):
		return bool(host_flags[key])
	var cf := ConfigFile.new()
	if cf.load(RoomHud.flags_path) != OK:
		return false
	return bool(cf.get_value("flags", key, false))

func set_flag(key: String, value := true) -> void:
	host_flags[key] = value
	var cf := ConfigFile.new()
	cf.load(RoomHud.flags_path)
	cf.set_value("flags", key, value)
	cf.save(RoomHud.flags_path)
	if on_flag_changed.is_valid():
		on_flag_changed.call(key, value)

# ---------------------------------------------------------------- dock collapse

func _want(b: Button, on: bool) -> void:
	_want_vis[b] = on
	_apply_dock_visibility()

func wants(b: Button) -> bool:
	return bool(_want_vis.get(b, false))

func set_dock_expanded(on: bool) -> void:
	dock_expanded = on
	_dock_idle_t = 0.0
	if not on:
		more_open = false
	_apply_dock_visibility()
	if _layout != null:
		apply_layout(_layout)

## Review r3: the open Thêm panel (Trang trí, Điều ước, Nhật ký, Quà, Cài đặt).
func set_more_open(on: bool) -> void:
	more_open = on and not _edit_mode
	_dock_idle_t = 0.0
	_apply_dock_visibility()
	if _layout != null:
		_place_more_panel()

## Review r3: Collapsed: Về, Chăm sóc, Thêm and the chevron. Expanded: up to 5 (Về, Chăm sóc,
## Cửa hàng, Kho đồ, Thêm) + the chevron. The rest live behind Thêm; a dot on it when one waits.
func _apply_dock_visibility() -> void:
	if btn_more == null:
		return
	for b in _want_vis:
		var on: bool = _want_vis[b]
		if not dock_expanded and b.get_parent() == row:
			on = on and (b == btn_back or b == btn_care)
		if b.get_parent() == more_row:
			# review round J item 5: the Thêm panel keeps a stable item count; a feature that is
			# not open yet stays in its slot, dimmed and disabled, instead of reflowing the grid
			if b in STABLE_MORE:
				b.disabled = not on
				b.modulate.a = 1.0   # round K UX 7: a locked tile is drawn locked, not see-through
				on = true
			on = on and more_open and not _edit_mode
		if b == btn_more_items:
			on = on and not dock_expanded   # the dock's Kho đồ shows when expanded
		b.visible = on
	btn_more.visible = true
	btn_more.text = "" if dock_level >= 3 else _texts["more"]
	if dock_level >= 3:
		btn_more.set_meta("caption", _texts["more"])
		btn_more.tooltip_text = _texts["more"]
	var chev: HudIcon = btn_collapse.get_node("Icon")
	chev.kind = "chevron_down" if dock_expanded else "chevron_up"
	chev.queue_redraw()
	btn_collapse.tooltip_text = _texts["less"] if dock_expanded else _texts["more"]
	more_panel.visible = more_open and not _edit_mode and more_row.get_children().any(func(c): return bool(_want_vis.get(c, false)) or c in STABLE_MORE)
	_style_more_tiles()
	more_badge.visible = not more_open and (wishes_open > 0 or gift_waiting or recap_waiting)
	more_badge.text = "•"

## Review round K UX 7: the Thêm grid: ONE tile style for every item (same size, same soft tile),
## a locked one keeps its tile with a lock badge and muted ink; rows aligned (as many columns as
## makes the rows even, at most 4), and the grid never leaves the panel / the screen.
const MORE_COLS_MAX := 4
var more_locked: Array = []   # tests: the locked tiles
func _style_more_tiles() -> void:
	if more_row == null:
		return
	more_locked = []
	var tile := Vector2.ZERO
	for b in more_row.get_children():
		if not (b is Button):
			continue
		if not b.has_meta("tile"):
			b.set_meta("tile", true)
			for st in ["normal", "hover", "pressed", "disabled"]:
				var sb := StyleBoxFlat.new()
				sb.bg_color = {"normal": Color(1, 1, 1, 0.62), "hover": Color(1, 1, 1, 0.85), "pressed": Color(0.95, 0.88, 0.93, 0.95), "disabled": Color(0.93, 0.91, 0.92, 1.0)}[st]
				sb.border_color = Color(0.88, 0.8, 0.86, 1.0)
				sb.set_border_width_all(1)
				sb.set_corner_radius_all(16)
				sb.content_margin_top = 36
				sb.content_margin_bottom = 4
				sb.content_margin_left = 6
				sb.content_margin_right = 6
				(b as Button).add_theme_stylebox_override(st, sb)
			(b as Button).add_theme_color_override("font_disabled_color", Color(0.55, 0.5, 0.56))
			var lk := HudIcon.make("lock", 18)
			lk.name = "Lock"
			lk.visible = false
			b.add_child(lk)
			(b as Button).resized.connect(func(): lk.position = Vector2(b.size.x - 22, 4))
		var locked := (b as Button).disabled
		(b.get_node("Lock") as CanvasItem).visible = locked
		var ic := b.get_node_or_null("Icon") as CanvasItem
		if ic != null:
			ic.modulate.a = 0.45 if locked else 1.0
		if locked:
			more_locked.append(b)
		(b as Button).custom_minimum_size = DOCK_BTN
		if b.visible:
			tile = tile.max((b as Button).get_combined_minimum_size())
	for b in more_row.get_children():
		if b is Button:
			(b as Button).custom_minimum_size = tile.max(DOCK_BTN)

## Round O (1.83 capture): the More panel's 2 x 4 block (690 x 238) covered Asa / the cat on a short
## screen; wider rows (5, 6, 7 across: fewer rows, a lower panel) are tried until none is covered.
var more_force_cols := 0
func _more_cover() -> float:
	var keep: Array = []
	if world_rects.is_valid():
		keep.append_array(world_rects.call())
	if focus_rects.is_valid():
		var fr: Array = focus_rects.call()
		if not fr.is_empty():
			keep.append(fr[0])
	var c := 0.0
	var r := more_panel.get_global_rect()
	for k in keep:
		if (k as Rect2).has_area():
			c += r.intersection(k as Rect2).get_area()
	return c

func _place_more_panel() -> void:
	if more_panel == null or not more_panel.visible:
		return
	more_force_cols = 0
	_place_more_panel_c()
	if _more_cover() <= 0.0:
		return
	var best_cols := 0
	var best_c := _more_cover()
	for c in [5, 6, 7]:
		more_force_cols = c
		_place_more_panel_c()
		var cv := _more_cover()
		if cv < best_c - 0.5:
			best_c = cv
			best_cols = c
		if cv <= 0.0:
			return
	more_force_cols = best_cols
	_place_more_panel_c()

func _place_more_panel_c() -> void:
	var shown := more_row.get_children().filter(func(c): return c.visible).size()
	# round K UX 7: even rows (7 -> 4 + 3, 6 -> 3 + 3, 5 -> 3 + 2...), never wider than the screen
	var rows := int(ceil(float(shown) / float(MORE_COLS_MAX)))
	var cols := clampi(int(ceil(float(shown) / float(maxi(1, rows)))), 1, MORE_COLS_MAX)
	if more_force_cols > 0:
		cols = clampi(more_force_cols, cols, shown)
	var vx0: float = _layout.view.x if _layout != null else 1280.0
	var tw: float = (more_row.get_child(0) as Control).get_combined_minimum_size().x if more_row.get_child_count() > 0 else DOCK_BTN.x
	while cols > 1 and cols * (tw + 10.0) + 40.0 > vx0 - 16.0:
		cols -= 1
	more_row.columns = cols
	more_panel.reset_size()
	var sz := more_panel.get_combined_minimum_size()
	more_panel.size = sz
	var right := dock.position.x + dock.size.x
	var vx: float = _layout.view.x if _layout != null else 1280.0
	more_panel.position = Vector2(clampf(right - sz.x, 8.0, maxf(8.0, vx - sz.x - 8.0)), dock.position.y - sz.y - 10.0).floor()
	if btn_collapse != null and btn_collapse.visible and more_panel.get_global_rect().intersects(btn_collapse.get_global_rect()):
		more_panel.position.y = btn_collapse.position.y - sz.y - 8.0
	# review round M UX 10: the More panel slides along the dock (right, centre, left edge) so it never
	# covers a guest (the cat napping on the bed) or Asa; stays put when every spot covers one
	var keep: Array = []
	if world_rects.is_valid():
		keep.append_array(world_rects.call())
	if focus_rects.is_valid():
		var fr: Array = focus_rects.call()
		if not fr.is_empty():
			keep.append(fr[0])
	var y0 := more_panel.position.y
	var xs := [more_panel.position.x, (vx - sz.x) * 0.5, dock.position.x, 8.0 + ScreenLayout.dp(4)]
	more_moved = false
	for x in xs:
		var r := Rect2(Vector2(clampf(x, 8.0, maxf(8.0, vx - sz.x - 8.0)), y0), sz)
		var hit := false
		for k in keep:
			if (k as Rect2).has_area() and (k as Rect2).intersects(r):
				hit = true
				break
		if not hit:
			more_moved = r.position.x != more_panel.position.x
			more_panel.position = r.position.floor()
			return
	# review round N (1.83 capture): every spot on its row covers the cat or Asa: the spot on screen
	# that covers the least of them (and the HUD)
	var p0 := more_panel.position
	more_panel.position = place_best(p0, sz, Vector2(vx, get_viewport().get_visible_rect().size.y), keep).floor()
	more_moved = more_panel.position != p0

var more_moved := false   # tests

## Round O (1.83 capture): Asa walks / the cat settles after the More panel opened: it re-takes
## a spot when it now covers one of them (checked 4x a second; no move while nothing is covered).
var _more_recheck := 0.0
var more_rechecks := 0   # tests
func _tick_more(delta: float) -> void:
	if more_panel == null or not more_panel.visible:
		return
	_more_recheck -= delta
	if _more_recheck > 0.0:
		return
	_more_recheck = 0.25
	var keep: Array = []
	if world_rects.is_valid():
		keep.append_array(world_rects.call())
	if focus_rects.is_valid():
		var fr: Array = focus_rects.call()
		if not fr.is_empty():
			keep.append(fr[0])
	var r := more_panel.get_global_rect()
	for k in keep:
		if (k as Rect2).has_area() and (k as Rect2).intersects(r):
			more_rechecks += 1
			_place_more_panel()
			return

## Review round J U5: while the camera is zoomed in close or a season moment frames the
## Christmas tree (ornament / star), the top chips fade out so they never hide the tree top / star; they come back at the normal zoom.
var chips_zoom_hidden := false
var zoom_close: Callable   # main: the camera is zoomed in close (not the guest close-up)
## Review round K UX 11: the top-left chips (status, tasks, saving) are ONE group: they hide all
## together or none (zoom, season moment, modal), never some of them.
func top_chips() -> Array:
	var out: Array = []
	for c in [status_bar, tasks_chip, saving_chip]:
		if c != null and is_instance_valid(c):
			out.append(c)
	return out

func _tick_zoom_chips(delta: float) -> void:
	var hide: bool = zoom_close.is_valid() and bool(zoom_close.call())
	chips_zoom_hidden = hide
	var target := 0.0 if (hide or modal_open) else 1.0
	for c in top_chips():
		c.modulate.a = 0.0 if modal_open else move_toward(c.modulate.a, target, delta * 4.0)

func _process(delta: float) -> void:
	_tick_zoom_chips(delta)
	_tick_toast(delta)
	_tick_more(delta)
	_keep_toast_clear()
	_tick_tier(delta)
	_tick_coins(delta)
	_tick_pointer(delta)
	_tick_tip(delta)
	if dock_expanded and not _edit_mode and not _style_open and not (tip_panel != null and tip_panel.visible):
		_dock_idle_t += delta
		if _dock_idle_t >= DOCK_COLLAPSE_S and not more_open:
			set_dock_expanded(false)

func _chip_panel(nm: String) -> PanelContainer:
	var p := PanelContainer.new()
	p.name = nm
	p.mouse_filter = Control.MOUSE_FILTER_IGNORE
	p.add_theme_stylebox_override("panel", _panel_box(Color(1, 0.97, 0.95, 0.88), 18, 6))
	root.add_child(p)
	return p

func _chip_label(nm: String, fsize: int) -> Label:
	var p := _chip_panel(nm + "Chip")
	var l := _label(fsize)
	l.name = nm
	l.add_theme_constant_override("outline_size", 0)
	l.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	p.add_child(l)
	_chips[l] = p
	return l

func _set_shown(lab: Label, on: bool) -> void:
	if lab == null:
		return
	lab.visible = on
	if _chips.has(lab):
		_chips[lab].visible = on
		_sync_separators()

func _shown(lab: Label) -> bool:
	return lab != null and lab.visible and (not _chips.has(lab) or _chips[lab].visible)

func _dock_button(key: String, icon_kind: String, sig: Signal) -> Button:
	var b := Button.new()
	b.name = "Btn_" + key
	b.focus_mode = Control.FOCUS_NONE
	b.custom_minimum_size = DOCK_BTN
	b.add_theme_font_size_override("font_size", ScreenLayout.type(MIN_FONT))
	b.vertical_icon_alignment = VERTICAL_ALIGNMENT_TOP
	b.alignment = HORIZONTAL_ALIGNMENT_CENTER
	b.clip_text = false
	b.pressed.connect(func():
		_click()
		_dock_idle_t = 0.0
		sig.emit())
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 1, 1, 0.0) if st == "normal" else (Color(1, 1, 1, 0.5) if st == "hover" else Color(0.95, 0.88, 0.93, 0.9))
		sb.set_corner_radius_all(18)
		sb.content_margin_top = 36
		sb.content_margin_bottom = 0
		sb.content_margin_left = 6    # review r3: captions never touch the neighbour
		sb.content_margin_right = 6
		b.add_theme_stylebox_override(st, sb)
	b.add_theme_color_override("font_color", INK)
	b.add_theme_color_override("font_pressed_color", INK)
	b.add_theme_color_override("font_hover_color", INK)
	var ic := HudIcon.make(icon_kind, 36)
	ic.name = "Icon"
	b.add_child(ic)
	b.resized.connect(func(): ic.position = Vector2((b.size.x - ic.size.x) * 0.5, 4))
	return b

func _badge(b: Button) -> Label:
	var l := Label.new()
	l.name = "Badge"
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	l.add_theme_font_size_override("font_size", ScreenLayout.type(14))
	l.add_theme_color_override("font_color", Color(1, 1, 1))
	l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(0.92, 0.42, 0.52)
	sb.set_corner_radius_all(10)
	sb.content_margin_left = 5
	sb.content_margin_right = 5
	l.add_theme_stylebox_override("normal", sb)
	l.text = "!"
	l.visible = false
	b.add_child(l)
	b.resized.connect(func(): l.position = Vector2(b.size.x - 26, 0))
	return l

func _button(key: String, sig: Signal, w: float) -> Button:
	var b := Button.new()
	b.name = "Btn_" + key
	b.focus_mode = Control.FOCUS_NONE
	b.custom_minimum_size = Vector2(w, ScreenLayout.touch(48))
	b.add_theme_font_size_override("font_size", ScreenLayout.type(20))
	b.pressed.connect(func():
		_click()
		sig.emit())
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 1, 1, 0.92) if st != "pressed" else Color(0.9, 0.86, 0.92)
		sb.set_corner_radius_all(18)
		sb.border_color = Color(0.55, 0.42, 0.62, 0.7)
		sb.set_border_width_all(2)
		b.add_theme_stylebox_override(st, sb)
	b.add_theme_color_override("font_color", INK)
	return b

func _label(fsize: int) -> Label:
	var l := Label.new()
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	l.add_theme_font_size_override("font_size", ScreenLayout.type(fsize))
	l.add_theme_color_override("font_color", INK)
	l.add_theme_color_override("font_outline_color", Color(1, 1, 1, 0.95))
	l.add_theme_constant_override("outline_size", 6)
	return l

# ---------------------------------------------------------------- layout

## Room diamond (floor + back walls) in viewport coordinates; optional chips that would cover it hide.
func set_room_shape(poly: PackedVector2Array) -> void:
	var changed := poly != room_shape
	room_shape = poly
	if _layout != null:
		if changed:
			apply_layout(_layout)
		else:
			_layout_top()

func covers_room(r: Rect2) -> bool:
	if room_shape.size() < 3:
		return false
	var rect := PackedVector2Array([r.position, Vector2(r.end.x, r.position.y), r.end, Vector2(r.position.x, r.end.y)])
	return not Geometry2D.intersect_polygons(rect, room_shape).is_empty()

func _fit_dock(l: ScreenLayout, right: float) -> void:
	dock.reset_size()
	var dsz := dock.get_combined_minimum_size()
	dock.size = dsz
	dock.position = Vector2(maxf(l.left_column_x(), right - dsz.x), l.bottom_y() - dsz.y)

func _place_collapse_tab() -> void:
	btn_collapse.size = btn_collapse.custom_minimum_size
	btn_collapse.visible = dock.visible
	btn_collapse.position = Vector2(dock.position.x + 14.0, dock.position.y - btn_collapse.size.y + 2.0).floor()

## Review r3 UX: every HUD piece that other panels (care menu, micro-moments, bubbles) must not
## cover: status chip, tasks chip, dock + its chevron tab, the Thêm panel and Sắp xếp.
var arrange_button: Control = null   # main sets the editor's Sắp xếp toggle
## Round F UX: [world] adds the world-space overlays (speech bubble, emote badge, saving sign)
## and Asa / the prop. The bubble itself asks with world=false so it does not avoid itself.
func occupied_rects(world := true) -> Array:
	var out: Array = []
	if world and world_rects.is_valid():
		for r in world_rects.call():
			if r is Rect2 and (r as Rect2).has_area():
				out.append(r)
	if status_bar != null and status_bar.visible:
		out.append(status_rect())
	if tasks_chip != null and tasks_chip.visible:
		out.append(tasks_chip.get_global_rect())
	if dock != null and dock.is_visible_in_tree():
		out.append(dock_rect())
	if btn_collapse != null and btn_collapse.is_visible_in_tree():
		out.append(btn_collapse.get_global_rect())
	if more_panel != null and more_panel.is_visible_in_tree():
		out.append(more_panel.get_global_rect())
	if arrange_button != null and is_instance_valid(arrange_button) and arrange_button.is_visible_in_tree():
		out.append(arrange_button.get_global_rect())
	if saving_chip != null and saving_chip.visible:
		out.append(saving_chip.get_global_rect())
	# round E UX: what a panel acts on (Asa, the prop she uses) is never covered
	if world and focus_rects.is_valid():
		for r in focus_rects.call():
			if r is Rect2 and (r as Rect2).has_area():
				out.append(r)
	return out

## Round E UX: f() -> [Rect2] screen rects of Asa and the prop of the current moment (main).
var focus_rects: Callable
## Round F UX: f() -> [Rect2] world overlays: speech bubble, emote badge, saving sign (main).
var world_rects: Callable

## Round E UX: place a panel clear of the HUD and of Asa / the prop. When nothing fits beside
## them it becomes a bottom sheet above the dock (centred), so the room stays visible above it.
var sheet_fallbacks := 0
func place_panel(want: Vector2, sz: Vector2, view: Vector2) -> Vector2:
	var occ := occupied_rects()
	for tr in [tier_rect(), toast_rect()]:   # round H UX 1/6: panels keep off the tier slot and toast
		if (tr as Rect2).has_area():
			occ.append(tr)
	var p := place_clear(want, sz, occ, view)
	var r := Rect2(p, sz)
	var hit := false
	if focus_rects.is_valid():
		for f in focus_rects.call():
			if f is Rect2 and (f as Rect2).has_area() and r.intersects((f as Rect2).grow(4.0)):
				hit = true
	for o in occ:   # round H UX 1: covering a HUD piece (Sắp xếp, the tab) counts as a hit too
		if (o as Rect2).has_area() and r.intersects(o as Rect2):
			hit = true
	if not hit:
		return p
	sheet_fallbacks += 1
	var bottom := (dock_rect().position.y if dock != null and dock.is_visible_in_tree() else view.y) - 10.0
	if btn_collapse != null and btn_collapse.is_visible_in_tree():
		bottom = minf(bottom, btn_collapse.get_global_rect().position.y - 10.0)   # round H: above the tab
	var y := maxf(12.0, bottom - sz.y)
	# round H UX 1: slide the sheet sideways (or up) until it clears Asa, the prop and the guest
	var tries: Array = [Vector2(floor((view.x - sz.x) * 0.5), y), Vector2(12.0, y), Vector2(view.x - sz.x - 12.0, y)]
	for f in (focus_rects.call() if focus_rects.is_valid() else []):
		if f is Rect2 and (f as Rect2).has_area():
			var g: Rect2 = (f as Rect2).grow(10.0)
			tries.append(Vector2(g.end.x, y))
			tries.append(Vector2(g.position.x - sz.x, y))
			tries.append(Vector2(floor((view.x - sz.x) * 0.5), g.position.y - sz.y))
	var lo := Vector2(12.0, 12.0)
	var hi := (view - sz - Vector2(12.0, 12.0)).max(lo)
	for c in tries:
		var cc: Vector2 = (c as Vector2).clamp(lo, Vector2(hi.x, minf(hi.y, y)))
		var rr := Rect2(cc, sz)
		var clear := true
		for o in occ:
			if (o as Rect2).has_area() and rr.intersects((o as Rect2).grow(4.0)):
				clear = false
				break
		if clear:
			return cc.floor()
	sheet_overlaps += 1
	return least_cover(want, sz, occ, view, 12.0, 4.0)
var sheet_overlaps := 0   # tests: sheets that could not clear everything

## Round H UX 1: place_panel, then (when it still covers something) the spot on a coarse grid that
## covers the least of the HUD, Asa, the prop, the guest, the toast and the tier.
func place_best(want: Vector2, sz: Vector2, view: Vector2, extra: Array = []) -> Vector2:
	var p := place_panel(want, sz, view)
	var occ := occupied_rects()
	occ.append_array(extra)   # round K UX 4: e.g. the close-up subject (the Tết tray)
	for tr in [tier_rect(), toast_rect()]:
		if (tr as Rect2).has_area():
			occ.append(tr)
	var cost := func(at: Vector2) -> float:
		var r := Rect2(at, sz)
		var c := 0.0
		for o in occ:
			c += r.intersection((o as Rect2).grow(4.0)).get_area()
		return c
	if float(cost.call(p)) <= 0.0:
		return p
	return least_cover(p, sz, occ, view, 12.0, 4.0)

## Round H UX 1: the spot for a panel of [sz] that covers the least of [occ] (each grown by
## [pad]); ties go to the spot nearest [want]. Candidates: a coarse screen grid plus every
## position flush against an obstacle's edge, so a tight gap (between the chips and the tab) is found.
static func least_cover(want: Vector2, sz: Vector2, occ: Array, view: Vector2, margin := 12.0, pad := 4.0) -> Vector2:
	var lo := Vector2(margin, margin)
	var hi := (view - sz - Vector2(margin, margin)).max(lo)
	var xs: Array = [want.x, lo.x, hi.x]
	var ys: Array = [want.y, lo.y, hi.y]
	for i in 11:
		xs.append(lo.x + (hi.x - lo.x) * i / 10.0)
	for i in 7:
		ys.append(lo.y + (hi.y - lo.y) * i / 6.0)
	var grown: Array = []
	for o in occ:
		if (o as Rect2).has_area():
			var g: Rect2 = (o as Rect2).grow(pad)
			grown.append(g)
			xs.append(g.position.x - sz.x)
			xs.append(g.end.x)
			ys.append(g.position.y - sz.y)
			ys.append(g.end.y)
	var best := want.clamp(lo, hi)
	var best_c := INF
	var best_d := INF
	for x in xs:
		for y in ys:
			var at := Vector2(clampf(float(x), lo.x, hi.x), clampf(float(y), lo.y, hi.y))
			var r := Rect2(at, sz)
			var c := 0.0
			for g in grown:
				c += r.intersection(g as Rect2).get_area()
			var d := at.distance_squared_to(want)
			if c < best_c - 0.5 or (absf(c - best_c) <= 0.5 and d < best_d):
				best_c = c
				best_d = d
				best = at
	return best.floor()

## Review r3 UX: the nearest spot for a panel of [sz] (wanted at [want]) that clears every rect in
## [occupied] by [pad] and stays on screen; [want] when nothing fits.
static func place_clear(want: Vector2, sz: Vector2, occupied: Array, view: Vector2, pad := 10.0, margin := 12.0) -> Vector2:
	var lo := Vector2(margin, margin)
	var hi := (view - sz - Vector2(margin, margin)).max(lo)
	var clamp_v := func(v: Vector2) -> Vector2: return v.clamp(lo, hi)
	var hits := func(v: Vector2) -> bool:
		var r := Rect2(v, sz)
		for o in occupied:
			if (o as Rect2).has_area() and r.intersects((o as Rect2).grow(pad)):
				return true
		return false
	var start: Vector2 = clamp_v.call(want)
	if not hits.call(start):
		return start
	var cands: Array = []
	for o in occupied:
		var g: Rect2 = (o as Rect2).grow(pad)
		cands.append(Vector2(start.x, g.position.y - sz.y))
		cands.append(Vector2(start.x, g.end.y))
		cands.append(Vector2(g.position.x - sz.x, start.y))
		cands.append(Vector2(g.end.x, start.y))
	var best := start
	var best_d := INF
	for c in cands:
		var v: Vector2 = clamp_v.call(c)
		if hits.call(v):
			continue
		var d := v.distance_squared_to(want)
		if d < best_d:
			best_d = d
			best = v
	if best_d == INF:
		for c in cands:
			for o in occupied:
				var g: Rect2 = (o as Rect2).grow(pad)
				for c2 in [Vector2(c.x, g.position.y - sz.y), Vector2(c.x, g.end.y), Vector2(g.position.x - sz.x, c.y), Vector2(g.end.x, c.y)]:
					var v: Vector2 = clamp_v.call(c2)
					if not hits.call(v):
						var d := v.distance_squared_to(want)
						if d < best_d:
							best_d = d
							best = v
	return best

## Round E UX: dock shrink steps (0 = full captions ... DOCK_LEVELS-1 = icons only).
const DOCK_LEVELS := 4
var dock_level := 0
var _dock_base := DOCK_BTN

func _dock_buttons() -> Array:
	return [btn_back, btn_care, btn_shop, btn_inventory, btn_style, btn_wish, btn_diary, btn_gift, btn_settings, btn_help, btn_more_items, btn_more]

func _dock_compact(lvl: int, bsz: Vector2, short: bool) -> void:
	var gap: float = [10.0, 6.0, 4.0, 4.0][lvl]
	row.add_theme_constant_override("h_separation", int(round(ScreenLayout.dp(gap))))
	var w: float = maxf(touch_min, [bsz.x, bsz.x * 0.86, bsz.x * 0.74, touch_min][lvl])
	var h: float = bsz.y if lvl < 3 else touch_min
	var fs: int = (CAPTION_FONT if short else MIN_FONT) if lvl == 0 else CAPTION_FONT
	for b in _dock_buttons():
		if b == null or b.get_parent() != row:
			continue
		if lvl < 3:
			if b.has_meta("caption"):
				if b.text == "":
					b.text = str(b.get_meta("caption"))
				b.remove_meta("caption")
		elif b.text != "":
			b.set_meta("caption", b.text)
			b.tooltip_text = b.text
			b.text = ""
		b.custom_minimum_size = Vector2(w, h)
		b.add_theme_font_size_override("font_size", ScreenLayout.type(fs))
		for st in ["normal", "hover", "pressed"]:
			var sb = b.get_theme_stylebox(st)
			if sb is StyleBoxFlat:
				(sb as StyleBoxFlat).content_margin_top = 36 if lvl < 3 else 0
				(sb as StyleBoxFlat).content_margin_left = 6 if lvl == 0 else 2
				(sb as StyleBoxFlat).content_margin_right = 6 if lvl == 0 else 2
		var ic = b.get_node_or_null("Icon")
		if ic != null:
			ic.position = Vector2((w - ic.size.x) * 0.5, 4.0 if lvl < 3 else (h - ic.size.y) * 0.5)

## Round E UX: rows the dock uses right now (always 1).
func dock_rows() -> int:
	var shown := row.get_children().filter(func(c): return c.visible).size()
	return int(ceil(float(shown) / float(maxi(1, row.columns)))) if shown > 0 else 0

## Round E UX: the caption of a dock button even in icons-only mode.
func dock_caption(b: Button) -> String:
	return str(b.get_meta("caption", b.text))

func dock_rect() -> Rect2:
	return Rect2(dock.position, dock.size) if dock != null else Rect2()

func apply_layout(l: ScreenLayout) -> void:
	_layout = l
	var short := l.view.y < 640.0
	var bsz := DOCK_BTN_SHORT if short else DOCK_BTN
	touch_min = maxf(48.0, ScreenLayout.dp(48.0))
	bsz = Vector2(maxf(bsz.x, touch_min), maxf(bsz.y, touch_min))
	for b in [btn_back, btn_care, btn_shop, btn_inventory, btn_style, btn_wish, btn_diary, btn_gift, btn_settings, btn_help, btn_more_items, btn_more]:
		b.custom_minimum_size = bsz
		b.add_theme_font_size_override("font_size", ScreenLayout.type(CAPTION_FONT if short else MIN_FONT))
	# review r3: room between dock buttons (10 dp) and a touch-sized chevron
	row.add_theme_constant_override("h_separation", int(round(ScreenLayout.dp(10.0))))
	more_row.add_theme_constant_override("h_separation", int(round(ScreenLayout.dp(10.0))))
	btn_collapse.custom_minimum_size = Vector2(touch_min, touch_min)
	dock.visible = not _edit_mode
	_apply_dock_visibility()
	var right := l.view.x - l.safe_rb.x - ScreenLayout.PAD
	var shown := row.get_children().filter(func(c): return c.visible).size()
	# round E UX: the dock is always ONE row. When it would cover the room or run off screen it
	# shrinks step by step (tighter gaps, narrower buttons, smaller captions) and at last shows
	# icons only (the caption stays as tooltip); it never wraps to a second row.
	row.columns = maxi(1, shown)
	_dock_base = bsz
	dock_level = 0
	for lvl in range(0, DOCK_LEVELS):
		_dock_compact(lvl, bsz, short)
		_fit_dock(l, right)
		dock_level = lvl
		var d := dock_rect()
		if not covers_room(d) and d.position.x >= l.left_column_x() - 0.5:
			break
	_place_collapse_tab()
	room_bar.reset_size()
	room_bar.position = Vector2(maxf(l.left_column_x(), right - room_bar.get_combined_minimum_size().x), dock.position.y - 64.0)
	_layout_top()
	_layout_debug()
	_place_more_panel()
	var free_x := l.left_column_x()
	var free_w := maxf(280.0, l.right_column_x() - free_x - 16.0)
	if tip_panel != null:
		var below := status_rect().end.y if status_bar != null and status_bar.visible else l.top_y()
		if fps_label != null and fps_label.visible:
			below = maxf(below, fps_label.position.y + 28.0)
		tip_panel.position = Vector2(free_x, below + 14.0)
		tip_panel.size = Vector2(minf(520.0, free_w), 0)
		tip_panel.reset_size()
		_tip_placed_at = Vector2(-1e5, -1e5)
		if tip_panel.visible:
			_place_tip(true)
	_place_toast()
	_place_style_panel()

## Round L UX P2 6 / P3 5: the top chips share one height: the touch size (48 dp, the HUD audit's
## hit minimum, so above the 40 dp asked for the tappable chip).
const TOP_CHIP_DP := 48.0
func top_chip_h(content_h: float) -> float:
	return ceilf(maxf(maxf(content_h, CHIP_H + 8.0), maxf(touch_min, ScreenLayout.dp(TOP_CHIP_DP))))

## Wave 1 top strip: one status chip (jar, bond, Asa status) at the top left. Streak, comfort,
## tasks and project moved to the journal, so nothing else floats over the room.
func _layout_top() -> void:
	if _layout == null:
		return
	var l: ScreenLayout = _layout
	var x0 := l.left_column_x()
	var y0 := maxf(l.safe_lt.y + 8.0, 8.0)
	var x_max := l.right_column_x() - 12.0
	for lab in [streak_label, comfort_label, tasks_label, project_badge]:
		_set_shown(lab, false)
	_set_shown(status_label, status_label.text != "" and not _edit_mode)
	_set_shown(affection_label, affection_label.text != "" and not _edit_mode)
	_set_shown(coins_label, _coins >= 0)
	# round F UX: the status text has a fixed width and truncates with "…", so the HUD never jumps
	status_label.clip_text = true
	status_label.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	status_label.custom_minimum_size.x = status_text_w(x_max - x0)
	if status_full != "" or status_label.text == "":
		status_label.text = fit_status_text(status_full, status_label.custom_minimum_size.x)
	_sync_separators()
	status_bar.visible = _shown(coins_label) or _shown(status_label) or _shown(affection_label)
	status_bar.reset_size()
	var sz := status_bar.get_combined_minimum_size()
	if x0 + sz.x > x_max and _shown(affection_label):
		_set_shown(affection_label, false)   # narrow screens: the bond lives in the journal too
		_sync_separators()
		status_bar.reset_size()
		sz = status_bar.get_combined_minimum_size()
	# round L UX P2 6 / P3 5: both top chips one height, at least 40 dp (the tappable one a touch target)
	var tasks_h := 0.0
	if tasks_chip != null and tasks_chip.visible:
		tasks_chip.custom_minimum_size = Vector2.ZERO
		tasks_chip.reset_size()
		tasks_h = tasks_chip.get_combined_minimum_size().y
	sz.y = top_chip_h(maxf(sz.y, tasks_h))
	status_bar.position = Vector2(x0, y0)
	status_bar.size = sz
	var below_y := y0 + sz.y
	if tasks_chip != null and tasks_chip.visible:
		tasks_chip.custom_minimum_size = Vector2(0, sz.y if status_bar.visible else top_chip_h(tasks_h))
		tasks_chip.reset_size()
		var tsz := tasks_chip.get_combined_minimum_size()
		var tx := x0 + sz.x + 10.0 if status_bar.visible else x0
		if tx + tsz.x > x_max:
			tasks_chip.position = Vector2(x0, below_y + 8.0)
			below_y = tasks_chip.position.y + tsz.y
		else:
			tasks_chip.position = Vector2(tx, maxf(2.0, y0 + (sz.y - tsz.y) * 0.5))   # round H: the taller touch box never goes off the top
		tasks_chip.size = tsz
	# round E: the item Asa and you are saving for, under the status chip
	if saving_chip != null:
		saving_chip.visible = saving_text() != "" and not _edit_mode
		if saving_chip.visible:
			saving_label.text = saving_text()
			saving_chip.reset_size()
			var sy := below_y
			if tasks_chip != null and tasks_chip.visible:
				sy = maxf(sy, tasks_chip.position.y + tasks_chip.size.y)   # its touch box reaches lower
			saving_chip.position = Vector2(x0, sy + 8.0)
			saving_chip.size = saving_chip.get_combined_minimum_size()
			below_y = saving_chip.position.y + saving_chip.size.y
	if fps_label != null:
		fps_label.position = Vector2(x0 + 4.0, below_y + 6.0)

## Round E UX: while a book or dialog is open the top chips (status, tasks, saving) hide, so the
## modal never sits under or over them. They come back when it closes.
var modal_open := false
func set_modal(on: bool) -> void:
	if modal_open == on:
		return
	modal_open = on
	for c in top_chips():
		if c != null:
			c.modulate.a = 0.0 if on else (0.0 if chips_zoom_hidden else 1.0)
			c.mouse_filter = Control.MOUSE_FILTER_IGNORE if on else (Control.MOUSE_FILTER_STOP if c == tasks_chip else Control.MOUSE_FILTER_IGNORE)
	if not on and _layout != null:
		_layout_top()

## Round H UX 1/4: a full sheet (the shop) covers the dock: the dock, its tab, Khác… and Sắp xếp
## fade out under it (input is already taken by the sheet), so nothing peeks through its edges.
var sheet_open := false
func set_sheet(on: bool) -> void:
	sheet_open = on
	for c in [dock, btn_collapse, more_panel, arrange_button]:
		if c != null and is_instance_valid(c):
			(c as CanvasItem).modulate.a = 0.0 if on else 1.0
	if on:
		set_more_open(false)

func top_chips_hidden() -> bool:
	return modal_open

## Round E: "Cùng để dành" goal (life.saving {id, name, price}) and progress with the coins.
var saving := {}
var saving_chip: PanelContainer
var saving_label: Label

func set_saving(sv: Dictionary) -> void:
	saving = sv if typeof(sv) == TYPE_DICTIONARY else {}
	if saving_chip == null and root != null:
		saving_label = _chip_label("Saving", 17)
		saving_chip = _chips[saving_label]
		saving_chip.name = "SavingChip"
		saving_chip.add_theme_stylebox_override("panel", _panel_box(Color(1, 0.95, 0.97, 0.94), 18, 6))
	if _layout != null:
		_layout_top()

func saving_text() -> String:
	if saving.is_empty():
		return ""
	var price := int(saving.get("price", 0))
	var have := mini(maxi(_coins, 0), price) if price > 0 else maxi(_coins, 0)
	var nm := str(saving.get("name", ""))
	if price > 0 and _coins >= price:
		return ("♡ Đủ xu cho %s rồi!" if not english_ui() else "♡ Enough for %s!") % nm
	return ("♡ Cùng để dành: %s %d/%d" if not english_ui() else "♡ Saving for %s %d/%d") % [nm, have, price]

func english_ui() -> bool:
	return _texts.get("wish", "") == "Wishes"

func saving_rect() -> Rect2:
	return saving_chip.get_global_rect() if saving_chip != null and saving_chip.visible else Rect2()

func status_rect() -> Rect2:
	return Rect2(status_bar.position, status_bar.size) if status_bar != null and status_bar.visible else Rect2()

func _layout_debug() -> void:
	var l: ScreenLayout = _layout
	var y := l.bottom_y()
	for b in [btn_coins, btn_outfit]:
		if b != null and b.visible:
			var bh := ScreenLayout.touch(48)
			b.custom_minimum_size = Vector2(ScreenLayout.LEFT_W, bh)
			b.reset_size()
			y -= bh
			b.position = Vector2(l.left_column_x(), y)
			y -= 6.0

## Review r2: a pill anchored top centre, just under the status chip (and the tasks chip).
func _place_toast() -> void:
	if toast_label == null or _layout == null:
		return
	var l: ScreenLayout = _layout
	var tw_max := minf(ScreenLayout.w(620.0), l.view.x - 2.0 * (ScreenLayout.PAD + 24.0))
	# autowrap labels report a one-word minimum width: measure the line to size the pill
	var font := toast_label.get_theme_font("font")
	var fs := toast_label.get_theme_font_size("font_size")
	var text_w := font.get_string_size(toast_label.text, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x if font != null else tw_max
	var sb := toast_label.get_theme_stylebox("normal")
	var pad := sb.get_margin(SIDE_LEFT) + sb.get_margin(SIDE_RIGHT) if sb != null else 0.0
	# round E UX: measure the wrapped height at the final width (an autowrap Label measured at
	# size 0 wraps per character: the 822x2663 "empty slab"), then cap it.
	var w := minf(ceilf(text_w) + pad + 2.0, tw_max)
	var vpad := sb.get_margin(SIDE_TOP) + sb.get_margin(SIDE_BOTTOM) if sb != null else 0.0
	var text_h := fs * 1.4
	var lines := 1
	if font != null:
		# get_multiline_string_size only splits on "\n": word-wrap with a TextParagraph instead
		var para := TextParagraph.new()
		para.add_string(toast_label.text, font, fs)
		para.width = maxf(1.0, w - pad - 2.0)
		para.break_flags = TextServer.BREAK_MANDATORY | TextServer.BREAK_WORD_BOUND
		text_h = para.get_size().y
		lines = maxi(1, para.get_line_count())
		# review round R UX P2: a wrapped toast never leaves one short word alone on its last line
		# ("... Asa / vui lắm!"): the narrowest width that keeps the same line count evens the lines out.
		if lines > 1:
			var lo := 40.0
			var hi := w - pad - 2.0
			for _i in 14:
				var mid := (lo + hi) * 0.5
				para.width = mid
				if para.get_line_count() <= lines:
					hi = mid
				else:
					lo = mid
			var wn := ceilf(hi) + pad + 2.0
			if wn < w:
				w = wn
			para.width = maxf(1.0, w - pad - 2.0)
			text_h = para.get_size().y
			lines = maxi(1, para.get_line_count())
	var h_cap := toast_max_h()
	var sz := Vector2(w, minf(ceilf(text_h) + vpad + 2.0, h_cap))
	toast_label.custom_minimum_size = Vector2(w, 0)
	toast_label.clip_text = sz.y >= h_cap
	var cap_lines := maxi(1, int(floor((h_cap - vpad - 2.0) / toast_line_h() + 0.01)))
	toast_label.max_lines_visible = mini(lines, cap_lines)
	toast_label.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS if sz.y >= h_cap else TextServer.OVERRUN_NO_TRIMMING
	toast_label.size = sz
	var ty := l.top_y()
	if status_bar != null and status_bar.visible:
		ty = status_rect().end.y + 10.0
	if tasks_chip != null and tasks_chip.visible:
		ty = maxf(ty, tasks_chip.position.y + tasks_chip.size.y + 10.0)
	if saving_chip != null and saving_chip.visible:
		ty = maxf(ty, saving_chip.position.y + saving_chip.size.y + 10.0)
	# round H UX 1: clear of the bubble, the badge, Asa, the guest bar and the HUD
	var occ: Array = occupied_rects(true) if toast_label.visible else []
	if tier_rect().has_area():
		occ.append(tier_rect())
	if tip_panel != null and tip_panel.visible:
		occ.append(tip_panel.get_global_rect())
	var m = get_parent()
	if m != null and m.has_method("card_rects"):
		occ.append_array(m.card_rects())   # review round N UX: the project / keepsake / play cards
	toast_label.position = place_clear(Vector2(floor((l.view.x - sz.x) * 0.5), ty), sz, occ, l.view, 8.0, 8.0).floor()
	toast_label.size = sz

## Round E UX: a toast is at most 3 lines tall (and never over a fifth of the screen).
func toast_max_h() -> float:
	var fs := toast_label.get_theme_font_size("font_size") if toast_label != null else 20
	var sb := toast_label.get_theme_stylebox("normal") if toast_label != null else null
	var vpad := sb.get_margin(SIDE_TOP) + sb.get_margin(SIDE_BOTTOM) if sb != null else 0.0
	var view_h := _layout.view.y if _layout != null else 720.0
	var lh := toast_line_h()
	var n := clampi(int(floor((view_h * 0.2 - vpad - 2.0) / lh)), 1, 3)
	return float(n) * lh + vpad + 2.0

func toast_line_h() -> float:
	var fs := toast_label.get_theme_font_size("font_size") if toast_label != null else 20
	var font := toast_label.get_theme_font("font") if toast_label != null else null
	var ls := float(toast_label.get_theme_constant("line_spacing")) if toast_label != null else 3.0
	return (font.get_height(fs) if font != null else fs * 1.4) + ls

## Review round N tech P1 1: a panel that moved after the toast was placed (the guest bar when the
## Khác… panel opens, a bubble) pushes the toast on again (the overlap check found toast x guest_bar).
var toast_replaced := 0   # tests
func _keep_toast_clear() -> void:
	if toast_label == null or not toast_label.visible:
		return
	var tr := toast_rect()
	var occ: Array = occupied_rects(true)
	if tier_rect().has_area():
		occ.append(tier_rect())
	var m = get_parent()
	if m != null and m.has_method("card_rects"):
		occ.append_array(m.card_rects())
	for o in occ:
		var orr := o as Rect2
		if orr.has_area() and not orr.is_equal_approx(tr) and orr.intersects(tr):
			toast_replaced += 1
			_place_toast()
			return

func toast_rect() -> Rect2:
	return Rect2(toast_label.position, toast_label.size) if toast_label != null and toast_label.visible else Rect2()

## Style chips open upward from the dock, right-aligned with Trang trí.
func _place_style_panel() -> void:
	if style_panel == null:
		return
	var l: ScreenLayout = _layout if _layout != null else ScreenLayout.make(Vector2(1280, 720))
	style_panel.custom_minimum_size.y = 0
	style_panel.reset_size()
	var want := style_panel.get_combined_minimum_size()
	var bottom := (dock.position.y if dock != null else l.bottom_y()) - 8.0
	var max_h := maxf(56.0, bottom - l.top_y() - CHIP_H)
	if want.y > max_h + 0.5:
		style_panel.custom_minimum_size.y = max_h
		want.y = max_h
	var bx := btn_style.global_position.x if btn_style != null and btn_style.visible else l.right_column_x()
	var max_x := l.view.x - l.safe_rb.x - 16.0 - want.x
	var px := clampf(bx, l.left_column_x() + ScreenLayout.LEFT_W, maxf(l.left_column_x() + ScreenLayout.LEFT_W, max_x))
	style_panel.position = Vector2(px, bottom - want.y)
	style_panel.size = want

# ---------------------------------------------------------------- state

func set_locale(locale: String) -> void:
	_english = locale.begins_with("en")
	_texts = EN if _english else VI
	_refresh_texts()

## Round F juice: a reward ticks the counter up (0.7 s) with a little pop; spending or the first
## value set it at once. Reduced motion: no tick.
const COIN_TICK_S := 0.7
var reduced_motion := false
var coin_shown := -1.0
var _coin_from := 0.0
var _coin_t := -1.0
var coin_ticks := 0
func set_coins(v: int) -> void:
	var old := _coins
	_coins = v
	if old >= 0 and v > old and not reduced_motion and coins_label.is_inside_tree():
		_coin_from = coin_shown if coin_shown >= 0.0 else float(old)
		_coin_t = 0.0
		coin_ticks += 1
	else:
		_coin_t = -1.0
		coin_shown = float(v)
		coins_label.text = _texts["coins"] % _group(v)
	_set_shown(coins_label, v >= 0)
	if _layout != null:
		_layout_top()

## Round F UX: "Có khách nhỏ ghé chơi" points at the guest: a bouncing marker over it when it is in
## the free view, else an arrow on the edge of the free view pointing toward it (POINT_S seconds).
const POINT_S := 4.0
var pointer: Control
var _point_fn: Callable
var _point_t := 0.0
var pointer_offscreen := false
var pointer_at := Vector2.ZERO
func point_at(fn: Callable, secs := POINT_S) -> void:
	_point_fn = fn
	_point_t = secs
	if pointer == null:
		pointer = Control.new()
		pointer.name = "GuestPointer"
		pointer.mouse_filter = Control.MOUSE_FILTER_IGNORE
		pointer.draw.connect(_draw_pointer)
		root.add_child(pointer)
	pointer.visible = true
	_tick_pointer(0.0)

func free_view() -> Rect2:
	var view := root.get_viewport_rect().size if root.is_inside_tree() else Vector2(1280, 720)
	var top := status_rect().end.y + 8.0 if status_bar != null and status_bar.visible else 8.0
	var bot := dock_rect().position.y - 8.0 if dock != null and dock.is_visible_in_tree() else view.y - 8.0
	return Rect2(Vector2(12.0, top), Vector2(view.x - 24.0, maxf(40.0, bot - top)))

func _tick_pointer(delta: float) -> void:
	if pointer == null or not pointer.visible:
		return
	_point_t -= delta
	if _point_t <= 0.0 or not _point_fn.is_valid():
		pointer.visible = false
		return
	var p = _point_fn.call()
	if not (p is Vector2):
		pointer.visible = false
		return
	var fv := free_view()
	pointer_offscreen = not fv.grow(-24.0).has_point(p)
	pointer_at = p
	pointer.position = Vector2.ZERO
	pointer.size = root.get_viewport_rect().size if root.is_inside_tree() else Vector2(1280, 720)
	pointer.queue_redraw()

func _draw_pointer() -> void:
	var fv := free_view().grow(-ScreenLayout.dp(22.0))
	var r := ScreenLayout.dp(16.0)
	var pink := Color(0.93, 0.42, 0.58)
	var bob := 0.0 if reduced_motion else sin(Time.get_ticks_msec() / 160.0) * ScreenLayout.dp(4.0)
	if not pointer_offscreen:
		var c := pointer_at + Vector2(0, -ScreenLayout.dp(30.0) + bob)
		pointer.draw_colored_polygon(PackedVector2Array([c + Vector2(-r * 0.7, -r * 0.6), c + Vector2(r * 0.7, -r * 0.6), c + Vector2(0, r * 0.5)]), pink)
		return
	var ctr := fv.get_center()
	var d := (pointer_at - ctr)
	if d.length() < 1.0:
		return
	var dir := d.normalized()
	# where the ray from the centre leaves the free view
	var tx := (fv.size.x * 0.5) / maxf(absf(dir.x), 0.001)
	var ty := (fv.size.y * 0.5) / maxf(absf(dir.y), 0.001)
	var at := ctr + dir * minf(tx, ty) + dir * bob
	pointer.draw_circle(at, r * 1.25, Color(1, 0.97, 0.92, 0.95))
	pointer.draw_arc(at, r * 1.25, 0, TAU, 32, pink, maxf(1.0, ScreenLayout.dp(1.5)), true)
	var n := Vector2(-dir.y, dir.x)
	pointer.draw_colored_polygon(PackedVector2Array([at + dir * r * 0.8, at - dir * r * 0.5 + n * r * 0.6, at - dir * r * 0.5 - n * r * 0.6]), pink)

func _tick_coins(delta: float) -> void:
	if _coin_t < 0.0:
		return
	_coin_t += delta
	var k := clampf(_coin_t / COIN_TICK_S, 0.0, 1.0)
	coin_shown = lerpf(_coin_from, float(_coins), 1.0 - pow(1.0 - k, 3.0))
	coins_label.text = _texts["coins"] % _group(int(round(coin_shown)))
	coins_label.pivot_offset = coins_label.size * 0.5
	coins_label.scale = Vector2.ONE * (1.0 + 0.18 * sin(k * PI))
	if k >= 1.0:
		_coin_t = -1.0
		coins_label.scale = Vector2.ONE
		coins_label.text = _texts["coins"] % _group(_coins)

func set_fps(fps: int, draw_calls: int) -> void:
	if debug_enabled():
		fps_label.text = "FPS %d · draw %d" % [fps, draw_calls]
		fps_label.visible = true

func blocks(viewport_pos: Vector2) -> bool:
	for b in [btn_back, btn_care, btn_shop, btn_inventory, btn_outfit, btn_coins, btn_style, btn_wish, btn_diary, btn_gift, btn_settings, btn_help, btn_more_items, tasks_chip]:
		if b != null and b.is_visible_in_tree() and b.get_global_rect().has_point(viewport_pos):
			return true
	if dock != null and dock.is_visible_in_tree() and dock.get_global_rect().has_point(viewport_pos):
		return true
	if btn_collapse != null and btn_collapse.is_visible_in_tree() and btn_collapse.get_global_rect().has_point(viewport_pos):
		return true
	if more_panel != null and more_panel.is_visible_in_tree() and more_panel.get_global_rect().has_point(viewport_pos):
		return true
	if room_bar != null and room_bar.is_visible_in_tree():
		for c in room_bar.get_children():
			if c is Control and c.is_visible_in_tree() and c.get_global_rect().has_point(viewport_pos):
				return true
	if style_panel != null and style_panel.is_visible_in_tree() and style_panel.get_global_rect().has_point(viewport_pos):
		return true
	if tip_panel != null and tip_panel.is_visible_in_tree() and tip_panel.get_global_rect().has_point(viewport_pos):
		return true
	return false

static var preview_release := false   # capture scripts: show the HUD as a release build would

func debug_enabled() -> bool:
	if preview_release:
		return false
	return app_debug or OS.is_debug_build()

func set_app_debug(on: bool) -> void:
	app_debug = on
	var vis := debug_enabled()
	fps_label.visible = vis and fps_label.text.begins_with("FPS ") and not fps_label.text.begins_with("FPS –")
	btn_outfit.visible = vis
	btn_coins.visible = vis
	if _layout != null:
		_layout_debug()

func _refresh_texts() -> void:
	btn_back.text = _texts["back"]
	btn_care.text = _texts["care"]
	btn_settings.text = _texts["settings"]
	_render_tasks_chip()
	btn_shop.text = _texts["shop"]
	btn_inventory.text = _texts["inventory"]
	btn_more_items.text = _texts["inventory"]
	btn_help.text = _texts["help"]
	btn_outfit.text = _texts["outfit"]
	btn_coins.text = _texts["grant"]
	btn_style.text = _texts["style"]
	btn_wish.text = _texts["wish"]
	btn_diary.text = _texts["diary"]
	btn_gift.text = _texts["gift"]
	if dock_level >= 3 and _layout != null:
		_dock_compact(3, _dock_base, _layout.view.y < 640.0)
	if tip_got != null:
		tip_got.text = _texts["got_it"]
	set_coins(_coins)
	_render_status()

static func _group(v: int) -> String:
	var s := str(absi(v))
	var out := ""
	while s.length() > 3:
		out = "." + s.substr(s.length() - 3) + out
		s = s.substr(0, s.length() - 3)
	return ("-" if v < 0 else "") + s + out

## A1: "còn 25 phút" / "còn 1 giờ 20 phút" (empty when unknown).
func time_left_text(minutes: int) -> String:
	if minutes <= 0:
		return ""
	if minutes < 60:
		return _texts["left_min"] % minutes
	if minutes % 60 == 0:
		return _texts["left_hour0"] % (minutes / 60)
	return _texts["left_hour"] % [minutes / 60, minutes % 60]

func set_status(text: String) -> void:
	status_base = text
	_render_status()

## A1: the schedule countdown (whole minutes; <= 0 hides it). `working` swaps in "làm việc cùng bạn".
func set_time_left(minutes: int, working := false) -> void:
	minutes_left = minutes
	if working and minutes > 0:
		status_base = _texts["work_with"]
	_render_status()

## Round F UX: the fixed width of the status text (a share of the top row, never wider).
func status_text_w(row_w: float) -> float:
	return floorf(clampf(ScreenLayout.w(230.0), 80.0, maxf(80.0, row_w * 0.42)))

## Round I UX 3: a moment's own status ("Asa đang pha trà" while pouring); "" = the usual one.
var status_override := ""
func set_status_override(text: String) -> void:
	if text == status_override:
		return
	status_override = text
	_render_status()

var status_full := ""   # the status line before it is fitted to its chip

## Round L UX P2 6: [full] fitted to [w] px. A trailing count ("2/5") is never cut: the words before
## it shorten with "…" instead. Other lines keep the label's own ellipsis.
func fit_status_text(full: String, w: float) -> String:
	var font: Font = status_label.get_theme_font("font")
	var fs := status_label.get_theme_font_size("font_size")
	if font == null or full == "" or font.get_string_size(full, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x <= w:
		return full
	var re := RegEx.create_from_string("^(.*?)\\s+(\\d+/\\d+)$")
	var m := re.search(full)
	if m == null:
		return full
	var head := m.get_string(1)
	var tail := " " + m.get_string(2)
	while head.length() > 1:
		head = head.substr(0, head.length() - 1).strip_edges()
		var cand := head + "…" + tail
		if font.get_string_size(cand, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x <= w:
			return cand
	return m.get_string(2)

func _render_status() -> void:
	if status_label == null:
		return
	var t := status_base
	if status_override != "":
		t = status_override
	var left := time_left_text(minutes_left) if status_override == "" else ""
	if t != "" and left != "":
		t += " · " + left
	# review r3: the mood stays private to the mood strip; the status pill is about Asa only
	if reconnecting:
		t = _texts["reconnecting"]
	if t == status_full:
		return
	status_full = t
	status_label.text = t
	_set_shown(status_label, t != "" and not _edit_mode)
	if _layout != null:
		_layout_top()

## Review r2: Asa's status chip also says how you feel today (from the daily check-in).
func set_mood(m: String) -> void:
	mood_word = str((_texts["moods"] as Dictionary).get(m, ""))
	_render_status()

func set_reconnecting(on: bool) -> void:
	if on == reconnecting:
		return
	reconnecting = on
	_render_status()

func set_comfort(info: Dictionary) -> void:
	if info.is_empty():
		comfort_label.text = ""
		_set_shown(comfort_label, false)
		return
	comfort_label.text = "%s, %s" % [_texts["comfort"] % int(info.get("score", 0)), _texts["collection"] % [int(info.get("owned", 0)), int(info.get("catalog", 1))]]
	comfort_label.tooltip_text = str(info.get("tierEn" if _english else "tier", ""))
	_set_shown(comfort_label, true)
	if _layout != null:
		_layout_top()

func refresh_presence(state: HomeSceneState, anim: String, slot: String, shop: Array = []) -> void:
	if state == null:
		return
	var catalog: Array = []
	for id in state.catalog:
		var d: Dictionary = state.catalog[id].duplicate()
		d["furnitureId"] = id
		catalog.append(d)
	var places: Array = []
	for id in state.placements:
		places.append(state.placements[id])
	var ev := RoomComfort.evaluate(catalog, places, shop, state.active_room_id)
	set_comfort(ev)
	# review round M P1 3: the status strip is main._refresh_status's (the project line must not be
	# overwritten here); without main (unit tests) this still sets the plain status
	var m = get_parent()
	if m != null and m.has_method("_refresh_status"):
		return
	set_status(RoomComfort.status_of(anim, slot, _english))
	if minutes_left > 0 and slot == "WORK" and anim == "work":
		set_time_left(minutes_left, true)

func set_edit_mode(on: bool) -> void:
	if on:
		more_open = false
	_edit_mode = on
	if tasks_chip != null:
		tasks_chip.visible = tasks_total > 0 and not on
	if on:
		close_style_panel()
	_want(btn_style, _styles.any(func(s): return typeof(s) == TYPE_DICTIONARY and bool(s.get("unlocked", false))))
	if _layout != null:
		apply_layout(_layout)

## Bond (P1) wins over the older affection label; gift and wish buttons light up when waiting.
func apply_presence(p: Dictionary) -> void:
	if p.is_empty():
		return
	var tasks: Array = p.get("tasks", [])
	var done := 0
	for r in tasks:
		if typeof(r) == TYPE_DICTIONARY and bool(r.get("done", false)):
			done += 1
	tasks_label.text = "" if tasks.is_empty() else _texts["tasks"] % [done, tasks.size()]
	_bond = p.get("bond", {})
	var aff: Dictionary = p.get("affection", {})
	if not _bond.is_empty():
		affection_label.text = str(_bond.get("nameEn" if _english else "name", ""))
		var pts := int(_bond.get("points", 0))
		if _bond.has("nextAt"):
			bond_bar.max_value = float(_bond["nextAt"])
			bond_bar.value = float(pts)
			bond_count.text = _texts["bond_next"] % [pts, int(_bond["nextAt"])]
		else:
			bond_bar.max_value = 1.0
			bond_bar.value = 1.0
			bond_count.text = _texts["bond_max"]
	elif not aff.is_empty():
		affection_label.text = str(aff.get("labelEn" if _english else "label", ""))
		bond_bar.max_value = 100.0
		bond_bar.value = float(int(aff.get("score", 0)))
		bond_count.text = str(int(aff.get("score", 0)))
	else:
		affection_label.text = ""
	var streak: Dictionary = p.get("streak", {})
	streak_label.text = _texts["streak"] % int(streak.get("days", 0)) if int(streak.get("days", 0)) >= 2 else ""
	var projects: Array = p.get("projects", [])
	if projects.is_empty():
		project_badge.text = ""
	else:
		var first: Dictionary = projects[0]
		project_badge.text = _texts["project"] % str(first.get("name", first.get("id", "")))
	var gift: Dictionary = p.get("gift", {})
	if not gift.is_empty():
		set_gift_waiting(not bool(gift.get("claimedToday", false)))
	var wishes: Array = p.get("wishes", [])
	var open := 0
	for w in wishes:
		if typeof(w) == TYPE_DICTIONARY and not bool(w.get("done", false)):
			open += 1
	wishes_open = open
	_want(btn_wish, not wishes.is_empty())
	wish_badge.visible = open > 0
	wish_badge.text = str(open)
	wish_icon.glow = 0.0
	_want(btn_diary, p.has("diary"))
	# toasts for one-time news (the gift reveal itself is animated by RoomCompanion)
	var bits: Array[String] = []
	for r in tasks:
		if typeof(r) == TYPE_DICTIONARY and bool(r.get("justCompleted", false)):
			var nm := str(r.get("nameEn" if _english else "name", r.get("id", "")))
			bits.append("%s: +%d %s" % [nm, int(r.get("reward", 0)), "coins" if _english else "xu"])
	for r in p.get("achievements", []):
		if typeof(r) == TYPE_DICTIONARY and bool(r.get("justUnlocked", false)):
			var nm := str(r.get("nameEn" if _english else "name", r.get("id", "")))
			bits.append("%s: +%d %s" % [nm, int(r.get("reward", 0)), "coins" if _english else "xu"])
	for w in wishes:
		if typeof(w) == TYPE_DICTIONARY and bool(w.get("justDone", false)):
			bits.append(_texts["wish_done"] % int(w.get("reward", 0)))
	if _bond.has("justLeveled"):
		var lv := int(_bond["justLeveled"])
		bits.append(_texts["bond_up"] % [str(_bond.get("nameEn" if _english else "name", "")), _bond_reward(lv)])
	if bool(streak.get("welcomeBack", false)):
		bits.append(_texts["welcome"] % int(streak.get("welcomeAmount", 0)))
	if _layout != null:
		apply_layout(_layout)
	if not bits.is_empty():
		var msg := " · ".join(bits)
		if tip_panel != null and tip_panel.visible:
			_pending_presence_toast = msg
		else:
			toast(msg)

## Bond milestone reward table mirrors AsaHomeCompanion.BOND_LEVELS (Kotlin is authoritative; display only).
static func _bond_reward(level: int) -> int:
	return {2: 10, 3: 20, 4: 30, 5: 40, 6: 50, 7: 80}.get(level, 0)

func set_recap_waiting(on: bool) -> void:
	if recap_waiting == on:
		return
	recap_waiting = on
	if on:
		_want(btn_diary, true)
	if diary_badge != null:
		diary_badge.visible = on
	_apply_dock_visibility()

func set_gift_waiting(on: bool) -> void:
	gift_waiting = on
	_want(btn_gift, true)
	gift_badge.visible = on
	gift_icon.glow = 1.0 if on else 0.0
	gift_icon.dim = not on
	gift_icon.queue_redraw()

## Review r2: while a dialog, menu or bubble is up, toasts wait in a short queue (newest kept,
## at most 3) and show one after another once it closes.
## Round H UX 6: the tier result (Tốt / Rất tốt / Hoàn hảo) has its own slot under the status
## chip, so a toast never replaces it; the toast places itself clear of it.
var tier_label: Label
var _tier_t := 0.0
var tier_texts: Array = []      # tests
## Review round K UX 10: the tier label has a clear owner: it sits by whoever earned it (Asa for a
## care moment) instead of the top centre; [owner_at] returns that owner's head point on screen.
var tier_owner := ""
var _tier_owner_at: Callable
func show_tier_slot(text: String, seconds := 2.4, owner := "", owner_at := Callable()) -> void:
	tier_owner = owner
	_tier_owner_at = owner_at
	if text == "":
		return
	if tier_label == null:
		tier_label = _label(24)
		tier_label.name = "TierSlot"
		tier_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		tier_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
		tier_label.add_theme_constant_override("outline_size", 0)
		tier_label.add_theme_color_override("font_color", Color(0.36, 0.22, 0.40))
		var sb := toast_style()
		sb.bg_color = Color(1.0, 0.93, 0.70, 0.96)
		sb.border_color = Color(0.93, 0.62, 0.30, 0.9)
		sb.set_border_width_all(int(maxf(2.0, ScreenLayout.dp(2.0))))
		tier_label.add_theme_stylebox_override("normal", sb)
		tier_label.mouse_filter = Control.MOUSE_FILTER_IGNORE
		root.add_child(tier_label)
	tier_texts.append(text)
	tier_label.text = "★ " + text
	tier_label.visible = true
	_tier_t = seconds
	_place_tier()
	if toast_label != null and toast_label.visible:
		_place_toast()

func hide_tier() -> void:
	if tier_label != null:
		tier_label.visible = false

func tier_rect() -> Rect2:
	if tier_label == null or not tier_label.is_visible_in_tree():
		return Rect2()
	return tier_label.get_global_rect()

func _place_tier() -> void:
	if tier_label == null or not tier_label.visible:
		return
	tier_label.reset_size()
	var sz := tier_label.get_combined_minimum_size()
	var view := root.get_viewport_rect().size if root.is_inside_tree() else Vector2(1280, 720)
	var top := (status_rect().end.y if status_bar != null and status_bar.visible else 12.0) + ScreenLayout.dp(10.0)
	var occ: Array = _tier_occ()
	tier_label.size = sz
	var g := ScreenLayout.dp(10.0)   # review round J item 5: a real gap (it touched the bubble at 1.65)
	var want := Vector2((view.x - sz.x) * 0.5, top)
	if _tier_owner_at.is_valid():
		var p = _tier_owner_at.call()
		if p is Vector2:
			var hp := p as Vector2
			var lo := Vector2(8, top)
			var hi := view - sz - Vector2(8, 8)
			# above her head, else beside it (left / right), else the nearest clear spot
			# the owner's own box (the occupied rect holding the head point) sets "beside"
			var own := Rect2(hp - Vector2(ScreenLayout.dp(40.0), 0), Vector2(ScreenLayout.dp(80.0), 1))
			for o in occ:
				if (o as Rect2).has_point(hp):
					own = o
					break
			# beside her head first (her speech bubble opens ABOVE her head), then above
			var cands := [Vector2(own.position.x - sz.x - g - 1.0, hp.y - sz.y * 0.5),
				Vector2(own.end.x + g + 1.0, hp.y - sz.y * 0.5),
				Vector2(hp.x - sz.x * 0.5, own.position.y - sz.y - g - 1.0)]
			want = (cands[0] as Vector2).clamp(lo, hi)
			for c in cands:
				var cc := (c as Vector2).clamp(lo, hi)
				var r := Rect2(cc, sz).grow(g)
				var ok := true
				for o in occ:
					if r.intersects(o as Rect2):
						ok = false
						break
				if ok:
					tier_label.position = cc.floor()
					tier_places += 1
					_tier_off = tier_label.position - hp
					return
	tier_label.position = place_clear(want, sz, occ, view, g, 8.0).floor()
	tier_places += 1
	_tier_off = Vector2.INF
	if _tier_owner_at.is_valid():
		var hp2 = _tier_owner_at.call()
		if hp2 is Vector2:
			_tier_off = tier_label.position - (hp2 as Vector2)

var tier_places := 0   # tests
var tier_follows := 0  # tests
var _tier_off := Vector2.INF   # the pill's offset from its owner's head when placed
var _tier_recheck := 0.0
func _tier_occ() -> Array:
	var occ: Array = []
	for r in occupied_rects(true):
		if r is Rect2 and (r as Rect2).has_area():
			occ.append((r as Rect2).grow(ScreenLayout.dp(4.0)))
	if tip_panel != null and tip_panel.visible:
		occ.append(tip_panel.get_global_rect())
	return occ

## The label's box is clear of every bubble / panel by the gap (a bubble that opens later moves it).
func tier_clear() -> bool:
	var r := tier_rect()
	if not r.has_area():
		return true
	for o in _tier_occ():
		if r.intersects(o as Rect2):
			return false
	return true

func _tick_tier(delta: float) -> void:
	if tier_label == null or not tier_label.visible:
		return
	_tier_t -= delta
	if _tier_t <= 0.0:
		tier_label.visible = false
		return
	# round L UX P3 1: the pill moves with its owner (Asa walks / the camera eases), keeping its offset
	if _tier_owner_at.is_valid() and _tier_off != Vector2.INF:
		var p = _tier_owner_at.call()
		if p is Vector2:
			var view := root.get_viewport_rect().size if root.is_inside_tree() else Vector2(1280, 720)
			var top := (status_rect().end.y if status_bar != null and status_bar.visible else 12.0) + ScreenLayout.dp(10.0)
			var to: Vector2 = ((p as Vector2) + _tier_off).clamp(Vector2(8, top), (view - tier_label.size - Vector2(8, 8)).max(Vector2(8, top))).floor()
			if to.distance_to(tier_label.position) >= 1.0:
				tier_label.position = to
				tier_follows += 1
	_tier_recheck -= delta
	if _tier_recheck <= 0.0:
		_tier_recheck = 0.2
		if not tier_clear():
			_place_tier()

## Review round O P1 1: [valid] (optional) says whether the toast is still true when it finally
## shows (a guest toast queued behind a card must not show once the guest has gone).
func toast(text: String, seconds := 2.4, valid := Callable()) -> void:
	if text == "":
		toast_label.visible = false
		_toast_t = 0.0
		return
	if valid.is_valid() and not bool(valid.call()):
		toasts_stale += 1
		return
	if _toast_blocked() or (toast_label.visible and _toast_t > 0.6):
		if not _toast_queue.any(func(q): return q[0] == text):
			_toast_queue.append([text, seconds, valid])
			while _toast_queue.size() > TOAST_QUEUE_MAX:
				_toast_queue.pop_front()
		return
	_show_toast(text, seconds)
	_toast_valid = valid

## Round O: a held toast (behind the lì xì + chapter cards) is not pushed out by the coins / chapter
## toasts queued after it (3 dropped it).
const TOAST_QUEUE_MAX := 5
var toasts_stale := 0           # tests: toasts dropped because they stopped being true
var _toast_valid := Callable()   # the showing toast's check
## Review round P UX P2: at night (and dusk) the plum toast sank into the dark sky (the weekly-goal
## toast): it turns into a light pill (cream, plum text, a gold edge) there; plum by day.
var is_dark := Callable()     # main: the room is lit for the night / dusk
var toast_dark_style := false  # tests: the toast showing is the light (night) pill
static func toast_style_night() -> StyleBoxFlat:
	var sb := toast_style()
	sb.bg_color = Color(1.0, 0.96, 0.9, 0.97)
	sb.border_color = Color(0.93, 0.74, 0.36, 1.0)
	sb.set_border_width_all(2)
	sb.shadow_color = Color(0.0, 0.0, 0.0, 0.35)
	return sb
const TOAST_NIGHT_INK := Color(0.36, 0.2, 0.36)
func _sync_toast_style() -> void:
	var dark: bool = is_dark.is_valid() and bool(is_dark.call())
	if dark == toast_dark_style and toast_label.has_theme_stylebox_override("normal"):
		return
	toast_dark_style = dark
	toast_label.add_theme_stylebox_override("normal", toast_style_night() if dark else toast_style())
	toast_label.add_theme_color_override("font_color", TOAST_NIGHT_INK if dark else Color(1, 1, 1))

func _show_toast(text: String, seconds: float) -> void:
	_toast_valid = Callable()
	_sync_toast_style()
	toast_label.text = text
	toast_label.visible = true
	_toast_t = seconds
	_place_toast()
	if sfx != null:
		sfx.play("tip")

func _toast_blocked() -> bool:
	if not visible:
		return true
	return toast_blocker.is_valid() and bool(toast_blocker.call())

func pending_toasts() -> Array:
	return _toast_queue.map(func(q): return q[0])

var toast_next: Label
var toast_stacks := 0   # tests
func _sync_toast_next() -> void:
	if toast_next == null:
		return
	if toast_next.get_parent() == null and toast_label.get_parent() != null:
		toast_label.get_parent().add_child(toast_next)
	var show := toast_label.visible and not _toast_queue.is_empty() and not _toast_blocked()
	if show:
		var t := str(_toast_queue[0][0])
		if toast_next.text != t or not toast_next.visible:
			toast_stacks += 1
		toast_next.text = t
		var w := minf(toast_label.size.x * 0.92, toast_label.size.x)
		toast_next.custom_minimum_size = Vector2(w, 0)
		toast_next.size = Vector2(w, 0)
		toast_next.reset_size()
		toast_next.size.x = w
		toast_next.position = Vector2(toast_label.position.x + (toast_label.size.x - w) * 0.5, toast_label.position.y + toast_label.size.y + 6.0).floor()
	toast_next.visible = show

func _tick_toast(delta: float) -> void:
	if _toast_t > 0.0:
		_toast_t -= delta
		if _toast_blocked():
			# a dialog / photo / edit mode opened on top: this toast goes back to the front of the queue
			if toast_label.visible and _toast_t > 0.5 and not _toast_queue.any(func(q): return q[0] == toast_label.text):
				_toast_queue.push_front([toast_label.text, maxf(_toast_t, 1.6), _toast_valid])
				while _toast_queue.size() > TOAST_QUEUE_MAX:
					_toast_queue.pop_back()
			toast_label.visible = false
			_toast_t = 0.0
		elif _toast_t <= 0.0:
			toast_label.visible = false
	# round O P1 1: queued toasts that stopped being true (the guest left) are dropped, never shown
	for i in range(_toast_queue.size() - 1, -1, -1):
		var qv = _toast_queue[i][2] if (_toast_queue[i] as Array).size() > 2 else null
		if qv is Callable and (qv as Callable).is_valid() and not bool((qv as Callable).call()):
			_toast_queue.remove_at(i)
			toasts_stale += 1
	if toast_label.visible and _toast_valid.is_valid() and not bool(_toast_valid.call()):
		toast_label.visible = false
		_toast_t = 0.0
		toasts_stale += 1
	if not toast_label.visible and not _toast_queue.is_empty():
		_toast_wait += delta
		if _toast_wait >= 0.25 and not _toast_blocked():
			_toast_wait = 0.0
			var q: Array = _toast_queue.pop_front()
			_show_toast(str(q[0]), float(q[1]))
			_toast_valid = q[2] if q.size() > 2 and q[2] is Callable else Callable()
	_sync_toast_next()

# ---------------------------------------------------------------- rooms / styles

func set_rooms(rooms: Array, active_id: String) -> void:
	_rooms = rooms
	_active_room = active_id
	_rebuild_rooms()

func set_styles(styles: Array) -> void:
	_styles = styles
	var any_unlocked := false
	for s in _styles:
		if bool(s.get("unlocked", false)):
			any_unlocked = true
			break
	_want(btn_style, any_unlocked)
	if _layout != null:
		apply_layout(_layout)
	if not any_unlocked:
		_style_open = false
		style_panel.visible = false
	elif _style_open:
		_rebuild_styles()

func close_style_panel() -> void:
	_style_open = false
	if style_panel != null:
		style_panel.visible = false

func _toggle_style_panel() -> void:
	_style_open = not _style_open
	style_panel.visible = _style_open
	if _style_open:
		_rebuild_styles()
		var host = get_parent()
		if host != null and host.has_method("hide_asa_speech"):
			host.hide_asa_speech()

func _rebuild_rooms() -> void:
	for c in room_bar.get_children():
		c.queue_free()
	var visible_rooms: Array = []
	for r in _rooms:
		if typeof(r) == TYPE_DICTIONARY:
			visible_rooms.append(r)
	room_bar.visible = visible_rooms.size() > 1
	if not room_bar.visible:
		return
	for r in visible_rooms:
		var id := str(r.get("roomId", ""))
		var label := str(r.get("name", id))
		var b := _chip(label, id == _active_room)
		var captured := id
		b.pressed.connect(func():
			if captured != _active_room:
				room_pressed.emit(captured)
		)
		room_bar.add_child(b)
	room_bar.reset_size()
	if _layout != null:
		apply_layout(_layout)

func _rebuild_styles() -> void:
	for c in style_panel.get_children():
		style_panel.remove_child(c)
		c.queue_free()
	for s in _styles:
		if typeof(s) != TYPE_DICTIONARY or not bool(s.get("unlocked", false)):
			continue
		var id := str(s.get("id", ""))
		var label := str(s.get("name", id))
		if bool(s.get("applied", false)):
			label = "✓ " + label
		var b := _chip(label, bool(s.get("applied", false)))
		var captured := id
		b.pressed.connect(func():
			if not bool(s.get("applied", false)):
				style_pressed.emit(captured)
		)
		style_panel.add_child(b)
	style_panel.reset_size()
	_place_style_panel()

func _chip(text: String, selected: bool) -> Button:
	var b := Button.new()
	b.focus_mode = Control.FOCUS_NONE
	b.text = text
	# Round G UX 7: 52 design px was under 48 dp on dense phones (cpd 1.65 -> 79 px needed).
	b.custom_minimum_size = Vector2(ScreenLayout.touch(52), ScreenLayout.touch(52))
	b.add_theme_font_size_override("font_size", ScreenLayout.type(20))
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		if selected:
			sb.bg_color = UiKit.CHIP_ON if st != "pressed" else UiKit.CHIP_ON_PRESSED
			b.add_theme_color_override("font_color", Color(1, 1, 1))
		else:
			sb.bg_color = Color(1, 1, 1, 0.92) if st != "pressed" else Color(0.9, 0.86, 0.92)
			b.add_theme_color_override("font_color", INK)
		sb.set_corner_radius_all(18)
		sb.border_color = UiKit.CHIP_ON_BORDER if selected else Color(0.55, 0.42, 0.62, 0.7)
		sb.set_border_width_all(2)
		sb.content_margin_left = 14
		sb.content_margin_right = 14
		b.add_theme_stylebox_override(st, sb)
	return b

func _click() -> void:
	if sfx != null:
		sfx.play("click")

# ---------------------------------------------------------------- onboarding tips

func _make_tip_panel() -> void:
	tip_panel = PanelContainer.new()
	tip_panel.name = "TipPanel"
	tip_panel.visible = false
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 0.97, 0.99, 0.96)
	sb.set_corner_radius_all(18)
	sb.border_color = Color(0.55, 0.42, 0.62, 0.55)
	sb.set_border_width_all(2)
	sb.content_margin_left = 16
	sb.content_margin_right = 16
	sb.content_margin_top = 12
	sb.content_margin_bottom = 12
	tip_panel.add_theme_stylebox_override("panel", sb)
	var col := VBoxContainer.new()
	col.add_theme_constant_override("separation", 8)
	tip_panel.add_child(col)
	tip_label = _label(22)
	tip_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	tip_label.custom_minimum_size = Vector2(ScreenLayout.w(360), 0)   # round G UX 7: grows with the type
	col.add_child(tip_label)
	tip_got = Button.new()
	tip_got.name = "GotIt"
	tip_got.focus_mode = Control.FOCUS_NONE
	tip_got.text = "Đã hiểu"
	tip_got.custom_minimum_size = Vector2(maxf(ScreenLayout.w(140), ScreenLayout.touch(48)), ScreenLayout.touch(48))
	tip_got.add_theme_font_size_override("font_size", ScreenLayout.type(22))
	tip_got.add_theme_color_override("font_color", INK)
	for st in ["normal", "hover", "pressed"]:
		var tsb := StyleBoxFlat.new()
		tsb.bg_color = Color(1, 1, 1, 0.96) if st != "pressed" else Color(0.9, 0.86, 0.92)
		tsb.set_corner_radius_all(14)
		tsb.border_color = Color(0.55, 0.42, 0.62, 0.75)
		tsb.set_border_width_all(2)
		tip_got.add_theme_stylebox_override(st, tsb)
	tip_got.pressed.connect(_on_tip_got)
	col.add_child(tip_got)
	root.add_child(tip_panel)

## Round H UX 6: Khác… -> Hướng dẫn shows the step tips again.
var tips_replayed := 0
func replay_tips() -> void:
	set_more_open(false)
	tips_replayed += 1
	_tip_i = 0
	_show_tip()

func tips_done() -> bool:
	var cf := ConfigFile.new()
	if cf.load(RoomHud.flags_path) != OK:
		return false
	return bool(cf.get_value("tips", "done", false))

func maybe_show_tips() -> void:
	if tips_done():
		return
	_tip_i = 0
	_show_tip()

## Round G UX 10: step-by-step tips, each pointing at what it explains with a ring and an arrow:
## Asa, Care, the 'Việc nhỏ' chip, the first guest (skipped when none is in; shown once when the
## first guest arrives), Arrange, the shop. A step whose target is hidden is skipped.
const TIP_STEPS := ["tip1", "tip_care", "tip_tasks", "tip_guest", "tip2", "tip3"]
var tip_key := ""
var tip_target := Rect2()          # tests: the highlighted rect now (viewport)
var tip_highlight: Control
var tips_shown: Array = []         # tests: the steps shown, in order
var _tip_pulse := 0.0

func tip_target_for(key: String) -> Rect2:
	var p := get_parent()
	match key:
		"tip1":
			if p != null and p.has_method("focus_rects"):
				var fr: Array = p.focus_rects()
				return fr[0] if not fr.is_empty() else Rect2()
		"tip_care":
			return btn_care.get_global_rect() if btn_care != null and btn_care.is_visible_in_tree() else Rect2()
		"tip_tasks":
			return tasks_chip.get_global_rect() if tasks_chip != null and tasks_chip.is_visible_in_tree() else Rect2()
		"tip_guest":
			if p != null and p.get("room_guests") != null and p.room_guests.has_method("screen_rect"):
				return p.room_guests.screen_rect()
		"tip2":
			if arrange_button != null and is_instance_valid(arrange_button) and arrange_button.is_visible_in_tree():
				return arrange_button.get_global_rect()
		"tip3":
			return btn_shop.get_global_rect() if btn_shop != null and btn_shop.is_visible_in_tree() else Rect2()
	return Rect2()

func _show_tip() -> void:
	while _tip_i < TIP_STEPS.size() and TIP_STEPS[_tip_i] in ["tip_tasks", "tip_guest"] and not tip_target_for(TIP_STEPS[_tip_i]).has_area():
		_tip_i += 1
	if _tip_i >= TIP_STEPS.size():
		_finish_tips()
		return
	_open_tip(TIP_STEPS[_tip_i])

func _open_tip(key: String) -> void:
	tip_key = key
	tips_shown.append(key)
	tip_label.text = _texts[key]
	if tip_got != null:
		tip_got.text = _texts["got_it"]
	tip_panel.visible = true
	if key == "tip_guest":
		set_flag("tip_guest", true)
	_ensure_tip_highlight()
	_tick_tip(0.0)
	if sfx != null:
		sfx.play("tip")

## The first guest's tip, once, when it arrives after the first-run tips.
func maybe_guest_tip() -> bool:
	if not tips_done() or flag("tip_guest") or tip_panel.visible or not tip_target_for("tip_guest").has_area():
		return false
	_tip_i = TIP_STEPS.size()   # a single step: Got it closes it
	_open_tip("tip_guest")
	return true

func _ensure_tip_highlight() -> void:
	if tip_highlight != null:
		return
	tip_highlight = Control.new()
	tip_highlight.name = "TipHighlight"
	tip_highlight.mouse_filter = Control.MOUSE_FILTER_IGNORE
	tip_highlight.draw.connect(_draw_tip_highlight)
	root.add_child(tip_highlight)
	root.move_child(tip_panel, -1)

func _tick_tip(delta: float) -> void:
	if tip_highlight == null:
		return
	tip_highlight.visible = tip_panel != null and tip_panel.visible
	if not tip_highlight.visible:
		tip_target = Rect2()
		return
	_tip_pulse += delta
	tip_target = tip_target_for(tip_key)
	_place_tip()
	tip_highlight.position = Vector2.ZERO
	tip_highlight.size = root.get_viewport_rect().size if root.is_inside_tree() else Vector2(1280, 720)
	tip_highlight.queue_redraw()

## Round H UX 1: the tip sits next to what it explains (place_clear around the HUD, Asa, the
## guest and the target's ring), below it when there is room, else above / beside.
var _tip_placed_at := Vector2(-1e5, -1e5)
var tip_places := 0                 # tests
const TIP_ARROW_MAX_DP := 64.0
func _place_tip(force := false) -> void:
	if tip_panel == null or not tip_panel.visible:
		return
	var t := tip_target_for(tip_key)
	if not t.has_area():
		return
	if not force and t.get_center().distance_to(_tip_placed_at) < ScreenLayout.dp(16.0):
		return
	_tip_placed_at = t.get_center()
	tip_places += 1
	tip_panel.reset_size()
	var sz := tip_panel.get_combined_minimum_size().max(tip_panel.size)
	var view := root.get_viewport_rect().size if root.is_inside_tree() else Vector2(1280, 720)
	var ring := t.grow(ScreenLayout.dp(14.0))
	var occ: Array = occupied_rects()
	occ.append(ring)
	var gap := ScreenLayout.dp(28.0)
	var wants: Array = [
		Vector2(t.get_center().x - sz.x * 0.5, ring.end.y + gap),
		Vector2(t.get_center().x - sz.x * 0.5, ring.position.y - gap - sz.y),
		Vector2(ring.end.x + gap, t.get_center().y - sz.y * 0.5),
		Vector2(ring.position.x - gap - sz.x, t.get_center().y - sz.y * 0.5),
	]
	var best := Vector2.ZERO
	var best_d := INF
	for w in wants:
		var p := place_clear(w, sz, occ, view, 10.0, 12.0)
		var r := Rect2(p, sz)
		var clear := true
		for o in occ:
			if (o as Rect2).has_area() and r.intersects(o as Rect2):
				clear = false
				break
		var d := _rect_gap(r, ring) + (0.0 if clear else 1e5)
		if d < best_d:
			best_d = d
			best = p
	tip_far = best_d >= 1e5
	if tip_far:   # round H UX 1: nothing clear beside the ring: the spot that covers least
		best = least_cover(wants[0], sz, occ, view, 12.0, 0.0)
	tip_panel.position = best.floor()

## True when the tip could not sit beside its ring: the arrow then runs all the way to the ring.
var tip_far := false

static func _rect_gap(a: Rect2, b: Rect2) -> float:
	var dx := maxf(0.0, maxf(b.position.x - a.end.x, a.position.x - b.end.x))
	var dy := maxf(0.0, maxf(b.position.y - a.end.y, a.position.y - b.end.y))
	return Vector2(dx, dy).length()

## The arrow starts on the tip panel's edge closest to the target and ends on the ring; round H
## UX 1: a short arrow (at most 64 dp), starting at the panel.
func tip_arrow() -> PackedVector2Array:
	if not tip_target.has_area() or tip_panel == null:
		return PackedVector2Array()
	var pr := tip_panel.get_global_rect()
	var c := tip_target.get_center()
	var from := Vector2(clampf(c.x, pr.position.x + 16.0, pr.end.x - 16.0), clampf(c.y, pr.position.y, pr.end.y))
	if pr.has_point(c):
		return PackedVector2Array()
	var ring := tip_target.grow(ScreenLayout.dp(8.0))
	var to := Vector2(clampf(from.x, ring.position.x, ring.end.x), clampf(from.y, ring.position.y, ring.end.y))
	if to.distance_to(from) < 8.0:
		return PackedVector2Array()
	var cap := ScreenLayout.dp(TIP_ARROW_MAX_DP)
	if to.distance_to(from) > cap and not tip_far:
		to = from + (to - from).normalized() * cap
	return PackedVector2Array([from, to])

## Round H UX 1: the dim scrim around the target's ring (four rects; the ring stays bright).
const TIP_SCRIM := Color(0.10, 0.06, 0.14, 0.34)
func tip_scrim_rects(view: Vector2) -> Array:
	if not tip_target.has_area():
		return []
	var h := tip_target.grow(ScreenLayout.dp(8.0)).intersection(Rect2(Vector2.ZERO, view))
	return [Rect2(0, 0, view.x, h.position.y), Rect2(0, h.end.y, view.x, view.y - h.end.y),
		Rect2(0, h.position.y, h.position.x, h.size.y), Rect2(h.end.x, h.position.y, view.x - h.end.x, h.size.y)]

func _draw_tip_highlight() -> void:
	if not tip_target.has_area():
		return
	var pink := Color(0.93, 0.42, 0.58)
	for s in tip_scrim_rects(tip_highlight.size):
		if (s as Rect2).has_area():
			tip_highlight.draw_rect(s, TIP_SCRIM)
	var pulse := 0.0 if reduced_motion else (0.5 + 0.5 * sin(_tip_pulse * 4.0)) * ScreenLayout.dp(4.0)
	var ring := tip_target.grow(ScreenLayout.dp(8.0) + pulse)
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 1, 1, 0.0)
	sb.draw_center = false
	sb.border_color = pink
	sb.set_border_width_all(int(maxf(3.0, ScreenLayout.dp(3.0))))
	sb.set_corner_radius_all(int(ScreenLayout.dp(16.0)))
	sb.shadow_color = Color(1, 1, 1, 0.55)
	sb.shadow_size = int(ScreenLayout.dp(4.0))
	tip_highlight.draw_style_box(sb, ring)
	var a := tip_arrow()
	if a.size() == 2:
		var w := maxf(3.0, ScreenLayout.dp(3.0))
		tip_highlight.draw_line(a[0], a[1], Color(1, 1, 1, 0.9), w + 3.0, true)
		tip_highlight.draw_line(a[0], a[1], pink, w, true)
		var d: Vector2 = (a[1] - a[0]).normalized()
		var n := Vector2(-d.y, d.x)
		var h := ScreenLayout.dp(12.0)
		tip_highlight.draw_colored_polygon(PackedVector2Array([a[1], a[1] - d * h + n * h * 0.6, a[1] - d * h - n * h * 0.6]), pink)

func _on_tip_got() -> void:
	_click()
	_tip_i += 1
	_show_tip()

func _finish_tips() -> void:
	tip_panel.visible = false
	tip_key = ""
	if tip_highlight != null:
		tip_highlight.visible = false
	var cf := ConfigFile.new()
	cf.load(RoomHud.flags_path)
	cf.set_value("tips", "done", true)
	cf.save(RoomHud.flags_path)
	var p := get_parent()
	if p != null and p.has_method("greet_asa"):
		p.greet_asa()
	if _pending_presence_toast != "":
		toast(_pending_presence_toast)
		_pending_presence_toast = ""
