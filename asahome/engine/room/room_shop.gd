## In-room furniture shop (vc21): stays in the Godot room. Buy is requested from Kotlin
## (`event.ui BUY_FURNITURE`); this panel only displays the catalog and a toast.
class_name RoomShop
extends CanvasLayer

signal buy_pressed(furniture_id: String)
signal closed()

const VI := {
	"title": "Cửa hàng", "close": "Đóng", "buy": "Mua", "all": "Tất cả",
	"owned": "Đã có %d", "stored": "trong kho %d", "locked": "Chưa mở khóa",
	"coins": "%s xu", "empty": "Chưa có món nào.",
	"bought": "Đã mua, hãy đặt vào phòng",
	"insufficient_funds": "Không đủ xu",
	"tier_too_low": "Cần nhà lớn hơn",
	"needs_project": "Chưa mở khóa",
	"quantity_cap": "Đã có đủ món này",
	"already_owned": "Đã có đủ món này",
	"invalid_item": "Không mua được món này",
	"invalid_operation": "Không mua được, thử lại",
	"house_not_owned": "Chưa mở khóa",
}
const EN := {
	"title": "Shop", "close": "Close", "buy": "Buy", "all": "All",
	"owned": "Owned %d", "stored": "%d in storage", "locked": "Locked",
	"coins": "%s coins", "empty": "Nothing here yet.",
	"bought": "Bought — place it in the room",
	"insufficient_funds": "Not enough coins",
	"tier_too_low": "Needs a larger house",
	"needs_project": "Locked",
	"quantity_cap": "You already have enough",
	"already_owned": "You already have enough",
	"invalid_item": "Can't buy this",
	"invalid_operation": "Can't buy, try again",
	"house_not_owned": "Locked",
}
const CAT_VI := {
	"BED": "Giường", "SEATING": "Ghế", "TABLE": "Bàn", "STORAGE": "Tủ",
	"DECOR": "Trang trí", "LIGHT": "Đèn", "PLANT": "Cây", "RUG": "Thảm",
	"WALL": "Tường", "ELECTRONICS": "Điện tử",
}
const CAT_EN := {
	"BED": "Beds", "SEATING": "Seating", "TABLE": "Tables", "STORAGE": "Storage",
	"DECOR": "Decor", "LIGHT": "Lights", "PLANT": "Plants", "RUG": "Rugs",
	"WALL": "Wall", "ELECTRONICS": "Electronics",
}
const PANEL_W := 400.0
const TOAST_S := 2.4

var root: Control
var dimmer: ColorRect
var panel: Panel
var title_label: Label
var btn_close: Button
var coins_label: Label
var cat_bar: HBoxContainer
var list: VBoxContainer
var empty_label: Label
var toast_label: Label
var _texts := VI
var _cats := CAT_VI
var _items: Array = []
var _coins := -1
var _category := ""
var _open := false
var _toast_t := 0.0
var _layout: ScreenLayout = null

func _ready() -> void:
	layer = 13
	root = Control.new()
	root.name = "ShopRoot"
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(root)
	dimmer = ColorRect.new()
	dimmer.name = "Dimmer"
	dimmer.color = Color(0.12, 0.08, 0.16, 0.35)
	dimmer.mouse_filter = Control.MOUSE_FILTER_STOP
	dimmer.gui_input.connect(func(ev):
		if ev is InputEventMouseButton and ev.pressed and ev.button_index == MOUSE_BUTTON_LEFT:
			close()
		elif ev is InputEventScreenTouch and ev.pressed:
			close()
	)
	root.add_child(dimmer)
	panel = Panel.new()
	panel.name = "Panel"
	panel.mouse_filter = Control.MOUSE_FILTER_STOP
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(0.99, 0.97, 0.98, 0.98)
	sb.set_corner_radius_all(24)
	sb.border_color = Color(0.55, 0.42, 0.62, 0.7)
	sb.set_border_width_all(2)
	sb.content_margin_left = 16
	sb.content_margin_right = 16
	sb.content_margin_top = 12
	sb.content_margin_bottom = 12
	panel.add_theme_stylebox_override("panel", sb)
	root.add_child(panel)
	var col := VBoxContainer.new()
	col.name = "Col"
	col.set_anchors_preset(Control.PRESET_FULL_RECT)
	col.offset_left = 16
	col.offset_right = -16
	col.offset_top = 12
	col.offset_bottom = -12
	col.add_theme_constant_override("separation", 8)
	panel.add_child(col)
	var head := HBoxContainer.new()
	head.add_theme_constant_override("separation", 8)
	col.add_child(head)
	title_label = Label.new()
	title_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	title_label.add_theme_font_size_override("font_size", 30)
	title_label.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	head.add_child(title_label)
	coins_label = Label.new()
	coins_label.add_theme_font_size_override("font_size", 22)
	coins_label.add_theme_color_override("font_color", Color(0.45, 0.32, 0.52))
	head.add_child(coins_label)
	btn_close = _chip("", false)
	btn_close.name = "Btn_close"
	btn_close.pressed.connect(close)
	head.add_child(btn_close)
	var cat_scroll := ScrollContainer.new()
	cat_scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_SHOW_NEVER
	cat_scroll.vertical_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	cat_scroll.custom_minimum_size = Vector2(0, 56)
	col.add_child(cat_scroll)
	cat_bar = HBoxContainer.new()
	cat_bar.name = "Categories"
	cat_bar.add_theme_constant_override("separation", 6)
	cat_scroll.add_child(cat_bar)
	var list_scroll := ScrollContainer.new()
	list_scroll.name = "ListScroll"
	list_scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	list_scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	col.add_child(list_scroll)
	list = VBoxContainer.new()
	list.name = "List"
	list.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	list.add_theme_constant_override("separation", 6)
	list_scroll.add_child(list)
	empty_label = Label.new()
	empty_label.add_theme_font_size_override("font_size", 22)
	empty_label.add_theme_color_override("font_color", Color(0.45, 0.32, 0.52))
	empty_label.visible = false
	col.add_child(empty_label)
	toast_label = Label.new()
	toast_label.name = "Toast"
	toast_label.add_theme_font_size_override("font_size", 22)
	toast_label.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	toast_label.add_theme_color_override("font_outline_color", Color(1, 1, 1, 0.95))
	toast_label.add_theme_constant_override("outline_size", 6)
	toast_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	toast_label.visible = false
	col.add_child(toast_label)
	visible = false
	_refresh_texts()

func _process(delta: float) -> void:
	if _toast_t <= 0.0:
		return
	_toast_t -= delta
	if _toast_t <= 0.0:
		toast_label.visible = false

func is_open() -> bool:
	return _open

func open() -> void:
	_open = true
	visible = true
	_rebuild()

func close() -> void:
	if not _open:
		return
	_open = false
	visible = false
	toast_label.visible = false
	_toast_t = 0.0
	closed.emit()

func toggle() -> void:
	if _open:
		close()
	else:
		open()

func set_locale(locale: String) -> void:
	var en := locale.begins_with("en")
	_texts = EN if en else VI
	_cats = CAT_EN if en else CAT_VI
	_refresh_texts()
	if _open:
		_rebuild()

func set_coins(v: int) -> void:
	_coins = v
	coins_label.visible = v >= 0
	coins_label.text = _texts["coins"] % _group(v) if v >= 0 else ""

func set_items(items: Array) -> void:
	_items = items
	if _open:
		_rebuild()

func toast(reason_or_text: String) -> void:
	if not _open and reason_or_text != "bought":
		# still show a brief toast on the closed panel by opening the label via a short flash
		# only "bought" is shown after close from main (optional)
		pass
	var text := str(_texts.get(reason_or_text, reason_or_text))
	if text == "":
		return
	toast_label.text = text
	toast_label.visible = true
	_toast_t = TOAST_S

func toast_bought() -> void:
	# Show after the panel closes: briefly reopen is noisy; leave a note via this label
	# if the shop is still open, otherwise the editor toast covers "placed".
	if _open:
		toast("bought")

func apply_layout(l: ScreenLayout) -> void:
	_layout = l
	if root == null:
		return
	var left := l.left_column_x()
	if l.landscape:
		var w := minf(PANEL_W, maxf(280.0, l.view.x - left - ScreenLayout.LEFT_W - 32.0))
		var x := l.view.x - l.safe_rb.x - ScreenLayout.PAD - w
		var y := l.top_y()
		var h := l.bottom_y() - y
		panel.position = Vector2(x, y)
		panel.size = Vector2(w, h)
		dimmer.position = Vector2(left + ScreenLayout.LEFT_W + 8.0, 0)
		dimmer.size = Vector2(l.view.x - dimmer.position.x, l.view.y)
	else:
		var w := l.view.x - l.safe_lt.x - l.safe_rb.x - 2.0 * ScreenLayout.PAD
		var h := minf(l.view.y * 0.55, l.bottom_y() - l.top_y() - 100.0)
		panel.position = Vector2(l.left_column_x(), l.bottom_y() - h)
		panel.size = Vector2(w, h)
		dimmer.position = Vector2.ZERO
		dimmer.size = l.view

func blocks(viewport_pos: Vector2) -> bool:
	if not _open or not visible:
		return false
	if panel.get_global_rect().has_point(viewport_pos):
		return true
	if dimmer.get_global_rect().has_point(viewport_pos):
		return true
	return false

func _refresh_texts() -> void:
	title_label.text = _texts["title"]
	btn_close.text = _texts["close"]
	empty_label.text = _texts["empty"]
	set_coins(_coins)

func _rebuild() -> void:
	for c in cat_bar.get_children():
		c.queue_free()
	for c in list.get_children():
		c.queue_free()
	var cats: Array = []
	for it in _items:
		if typeof(it) != TYPE_DICTIONARY:
			continue
		var cat := str(it.get("category", ""))
		if cat != "" and cat not in cats:
			cats.append(cat)
	_add_cat_chip("", _texts["all"])
	for cat in cats:
		_add_cat_chip(cat, str(_cats.get(cat, cat)))
	var shown := 0
	for it in _items:
		if typeof(it) != TYPE_DICTIONARY:
			continue
		if _category != "" and str(it.get("category", "")) != _category:
			continue
		list.add_child(_item_row(it))
		shown += 1
	empty_label.visible = shown == 0
	list.visible = shown > 0

func _add_cat_chip(id: String, label: String) -> void:
	var b := _chip(label, id == _category)
	var captured := id
	b.pressed.connect(func():
		_category = captured
		_rebuild()
	)
	cat_bar.add_child(b)

func _item_row(it: Dictionary) -> Control:
	var row := PanelContainer.new()
	var bg := StyleBoxFlat.new()
	bg.bg_color = Color(1, 1, 1, 0.88)
	bg.set_corner_radius_all(16)
	bg.content_margin_left = 12
	bg.content_margin_right = 12
	bg.content_margin_top = 8
	bg.content_margin_bottom = 8
	row.add_theme_stylebox_override("panel", bg)
	var h := HBoxContainer.new()
	h.add_theme_constant_override("separation", 8)
	row.add_child(h)
	var info := VBoxContainer.new()
	info.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	h.add_child(info)
	var name_l := Label.new()
	name_l.text = str(it.get("name", it.get("furnitureId", "")))
	name_l.add_theme_font_size_override("font_size", 22)
	name_l.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	name_l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	info.add_child(name_l)
	var meta := Label.new()
	var bits: Array = []
	bits.append(_texts["coins"] % _group(int(it.get("price", 0))))
	var owned := int(it.get("owned", 0))
	var stored := int(it.get("stored", 0))
	if owned > 0:
		bits.append(_texts["owned"] % owned)
	if stored > 0:
		bits.append(_texts["stored"] % stored)
	if not bool(it.get("unlocked", true)):
		bits.append(_texts["locked"])
	meta.text = " · ".join(bits)
	meta.add_theme_font_size_override("font_size", 16)
	meta.add_theme_color_override("font_color", Color(0.45, 0.32, 0.52))
	info.add_child(meta)
	if bool(it.get("unlocked", true)):
		var buy := _chip(_texts["buy"], false)
		buy.custom_minimum_size = Vector2(88, 48)
		if not bool(it.get("canBuy", true)) and str(it.get("reason", "")) == "insufficient_funds":
			buy.modulate = Color(1, 1, 1, 0.7)
		var fid := str(it.get("furnitureId", ""))
		buy.pressed.connect(func(): buy_pressed.emit(fid))
		h.add_child(buy)
	return row

func _chip(text: String, selected: bool) -> Button:
	var b := Button.new()
	b.focus_mode = Control.FOCUS_NONE
	b.text = text
	b.custom_minimum_size = Vector2(0, 48)
	b.add_theme_font_size_override("font_size", 20)
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		if selected:
			sb.bg_color = Color(0.55, 0.42, 0.62, 0.95) if st != "pressed" else Color(0.45, 0.32, 0.52)
			b.add_theme_color_override("font_color", Color(1, 1, 1))
		else:
			sb.bg_color = Color(1, 1, 1, 0.92) if st != "pressed" else Color(0.9, 0.86, 0.92)
			b.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
		sb.set_corner_radius_all(16)
		sb.border_color = Color(0.55, 0.42, 0.62, 0.7)
		sb.set_border_width_all(2)
		b.add_theme_stylebox_override(st, sb)
	return b

static func _group(v: int) -> String:
	var s := str(absi(v))
	var out := ""
	while s.length() > 3:
		out = "." + s.substr(s.length() - 3) + out
		s = s.substr(0, s.length() - 3)
	return ("-" if v < 0 else "") + s + out
