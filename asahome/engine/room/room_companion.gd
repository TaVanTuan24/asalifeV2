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
	"wish_title": "Điều ước của Asa", "wish_hint": "Bày đồ hợp ý hoặc làm cùng Asa để điều ước thành sự thật. Không có hạn chót.",
	"wish_done": "Đã thành sự thật", "reward": "+%d xu",
	"bond": "Thân thiết: %s", "bond_next": "Còn %d điểm tới %s", "bond_unlock": "Mốc kế mở: %s", "bond_max": "Hai bạn đã thân nhất rồi.",
	"diary_title": "Nhật ký của Asa", "diary_title_7": "Nhật ký Mãi bên nhau của Asa", "diary_empty": "Nhật ký còn trống. Ở bên Asa hôm nay nhé.", "today": "Hôm nay", "yesterday": "Hôm qua",
	"weekday": ["Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật"]}
const T_EN := {"gift_title": "Today's gift", "gift_ready": "Asa saved a gift box for you.", "gift_open": "Open",
	"gift_opening": "Opening…", "gift_done": "You opened today's gift: +%d coins.\nCome back tomorrow for a new one.", "close": "Close",
	"wish_title": "Asa's wishes", "wish_hint": "Place something she'd like or spend time with her. No deadline.",
	"wish_done": "Came true", "reward": "+%d coins",
	"bond": "Friendship: %s", "bond_next": "%d points to %s", "bond_unlock": "Next unlock: %s", "bond_max": "You two are as close as can be.",
	"diary_title": "Asa's diary", "diary_title_7": "Asa's Always Together diary", "diary_empty": "The diary is still empty. Spend today with Asa.", "today": "Today", "yesterday": "Yesterday",
	"weekday": ["Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"]}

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
	body = VBoxContainer.new()
	body.name = "Body"
	body.add_theme_constant_override("separation", 10)
	col.add_child(body)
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
	if is_open():
		_render()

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
	if _line_t > 0.0:
		_line_t -= delta
		return
	if _queue.is_empty():
		return
	var ctl = _ctl()
	if ctl == null or ctl.edit_mode or ctl.paused or ctl.speech == null:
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
	mode = which
	diary_page = 0
	card.visible = true
	dimmer.visible = true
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
	if card != null:
		card.visible = false
		dimmer.visible = false

func _clear_body() -> void:
	for c in body.get_children():
		body.remove_child(c)
		c.queue_free()
	gift_art = null
	reveal_label = null

func _render() -> void:
	_clear_body()
	var t := _t()
	btn_close.text = t["close"]
	btn_prev.visible = mode == "diary"
	btn_next.visible = mode == "diary"
	btn_action.visible = false
	match mode:
		"gift":
			_render_gift(t)
		"wish":
			_render_wish(t)
		"diary":
			_render_diary(t)
	card.reset_size()
	_place()

func _place() -> void:
	var vs: Vector2 = get_viewport().get_visible_rect().size if get_viewport() != null else Vector2(1280, 720)
	if main != null and main.layout != null:
		vs = main.layout.view
	card.custom_minimum_size = Vector2.ZERO
	card.size = Vector2.ZERO
	card.reset_size()
	var sz := card.get_combined_minimum_size()
	card.size = sz
	card.position = ((vs - sz) * 0.5).floor().max(Vector2(16, 16))
	if not _place_again:
		_place_again = true
		call_deferred("_place")
	else:
		_place_again = false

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
	reveal_label.custom_minimum_size = Vector2(TEXT_W, 0)
	body.add_child(reveal_label)
	var gift: Dictionary = presence.get("gift", {})
	var claimed := bool(gift.get("claimedToday", false))
	if claimed and not last_reveal.is_empty():
		gift_art.set_open(true)
		reveal_label.text = "%s\n%s" % [_rarity(str(last_reveal.get("rarity", "medium"))), t["reward"] % int(last_reveal.get("amount", 0))]
	elif claimed:
		gift_art.set_open(true)
		reveal_label.add_theme_font_size_override("font_size", 20)
		reveal_label.text = t["gift_done"] % int(gift.get("amount", 0))
	else:
		reveal_label.add_theme_font_size_override("font_size", 20)
		reveal_label.text = t["gift_ready"]
		btn_action.visible = true
		btn_action.disabled = _opening
		btn_action.text = t["gift_opening"] if _opening else t["gift_open"]

func _rarity(r: String) -> String:
	return (RARITY_EN if english else RARITY_VI).get(r, "")

func _on_action() -> void:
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

func _render_wish(t: Dictionary) -> void:
	title_label.text = t["wish_title"]
	for w in presence.get("wishes", []):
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
		l.custom_minimum_size = Vector2(TEXT_W - 150.0, 0)
		r.add_child(l)
		var right := _label(18)
		right.text = t["wish_done"] if bool(w.get("done", false)) else t["reward"] % int(w.get("reward", 0))
		right.add_theme_color_override("font_color", Color(0.36, 0.6, 0.45) if bool(w.get("done", false)) else Color(0.7, 0.5, 0.15))
		r.add_child(right)
		body.add_child(r)
	var hint := _label(16)
	hint.text = t["wish_hint"]
	hint.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	hint.custom_minimum_size = Vector2(TEXT_W, 0)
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
		nl.custom_minimum_size = Vector2(TEXT_W, 0)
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
		body.add_child(nl)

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

func _render_diary(t: Dictionary) -> void:
	title_label.text = t["diary_title_7"] if int((presence.get("bond", {}) as Dictionary).get("level", 1)) >= 7 else t["diary_title"]
	var days := diary_days()
	btn_prev.disabled = diary_page >= days.size() - 1
	btn_next.disabled = diary_page <= 0
	if days.is_empty():
		var e := _label(20)
		e.text = t["diary_empty"]
		e.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		e.custom_minimum_size = Vector2(TEXT_W, 0)
		body.add_child(e)
		return
	var day: Dictionary = days[diary_page]
	var head := _label(20)
	head.text = date_heading(str(day.get("date", "")), str(presence.get("date", "")))
	head.add_theme_color_override("font_color", Color(0.62, 0.38, 0.5))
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
		l.custom_minimum_size = Vector2(TEXT_W - 34.0, 0)
		lines.add_child(l)
	body.add_child(page)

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

func _label(fsize: int) -> Label:
	var l := Label.new()
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	l.add_theme_font_size_override("font_size", fsize)
	l.add_theme_color_override("font_color", RoomHud.INK)
	return l

func _button(text: String, w: float) -> Button:
	var b := Button.new()
	b.focus_mode = Control.FOCUS_NONE
	b.text = text
	b.custom_minimum_size = Vector2(w, 56)
	b.add_theme_font_size_override("font_size", 22)
	b.add_theme_color_override("font_color", RoomHud.INK)
	b.add_theme_color_override("font_disabled_color", Color(RoomHud.INK, 0.4))
	for st in ["normal", "hover", "pressed", "disabled"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 0.86, 0.9) if st in ["normal", "hover"] else Color(0.94, 0.8, 0.86)
		if st == "disabled":
			sb.bg_color = Color(0.95, 0.93, 0.94)
		sb.set_corner_radius_all(18)
		sb.border_color = Color(0.55, 0.42, 0.62, 0.7)
		sb.set_border_width_all(2)
		b.add_theme_stylebox_override(st, sb)
	b.pressed.connect(func():
		if main != null and main.home_sfx != null:
			main.home_sfx.play("click"))
	return b
