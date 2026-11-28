## In-room furniture shop (vc21): stays in the Godot room. Buy is requested from Kotlin
## (`event.ui BUY_FURNITURE`); this panel only displays the catalog and a toast.
class_name RoomShop
extends CanvasLayer

signal save_pressed(furniture_id: String, name: String, price: int)   # round E: "Cùng để dành"
const PAINTED_PANEL := "ui_guest_panel_9s"
var painted := false   # tests: the sheet wears the painted 9-slice
var saving_id := ""
signal buy_pressed(furniture_id: String)
signal place_pressed(furniture_id: String)
signal closed()
signal opened()   # round H: the HUD under the sheet steps aside

const VI := {
	"title": "Cửa hàng", "inv_title": "Kho đồ", "close": "Đóng", "buy": "Mua", "place": "Đặt",
	"all": "Tất cả", "affordable": "Mua được", "owned_filter": "Đã có",
	"price_up": "Giá ↑", "price_down": "Giá ↓",
	"owned": "Đã có %d", "stored": "trong kho %d", "in_room": "Đang trong phòng",
	"locked": "Chưa mở khóa", "cant_afford": "Không đủ xu",
	"coins": "%s xu", "empty": "Chưa có món nào.",
	"empty_cat": "Không có món trong mục này.",
	"empty_buy": "Không còn món nào mua được với số xu hiện tại.",
	"empty_owned": "Bạn chưa có món nào trong mục này.",
	"empty_inv": "Kho đồ trống. Ghé Cửa hàng để mua nhé.",
	"place_hint": "Chọn chỗ đặt trong phòng",
	"bought": "Đã mua, hãy đặt vào phòng",
	"insufficient_funds": "Không đủ xu",
	"tier_too_low": "Cần nhà lớn hơn",
	"needs_project": "Chưa mở khóa",
	"quantity_cap": "Đã có đủ món này",
	"already_owned": "Đã có đủ món này",
	"invalid_item": "Không mua được món này",
	"invalid_operation": "Không mua được, thử lại",
	"house_not_owned": "Chưa mở khóa",
	"today": "Hôm nay",
}
const EN := {
	"title": "Shop", "inv_title": "Inventory", "close": "Close", "buy": "Buy", "place": "Place",
	"all": "All", "affordable": "Affordable", "owned_filter": "Owned",
	"price_up": "Price ↑", "price_down": "Price ↓",
	"owned": "Owned %d", "stored": "%d in storage", "in_room": "In the room",
	"locked": "Locked", "cant_afford": "Can't afford",
	"coins": "%s coins", "empty": "Nothing here yet.",
	"empty_cat": "Nothing in this category.",
	"empty_buy": "Nothing you can buy with your coins right now.",
	"empty_owned": "You don't own anything in this category yet.",
	"empty_inv": "Inventory is empty. Visit the shop to buy something.",
	"place_hint": "Choose a spot in the room",
	"bought": "Bought, place it in the room",
	"insufficient_funds": "Not enough coins",
	"tier_too_low": "Needs a larger house",
	"needs_project": "Locked",
	"quantity_cap": "You already have enough",
	"already_owned": "You already have enough",
	"invalid_item": "Can't buy this",
	"invalid_operation": "Can't buy, try again",
	"house_not_owned": "Locked",
	"today": "Today",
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
const MIN_W_FRAC := 0.40      # round H UX 4: the shop is at least 40 % of the screen width
const CHIP_PAD_DP := 12.0
const THUMB_DP := 56.0
const THUMB_INSET_DP := 4.0
const TOAST_S := 2.4

var root: Control
var dimmer: ColorRect
var panel: Panel
var title_label: Label
var btn_close: Button
var coins_label: Label
var cat_bar: HBoxContainer
var filter_bar: HBoxContainer
var list: VBoxContainer
var empty_label: Label
var toast_label: Label
var _texts := VI
var _cats := CAT_VI
var _items: Array = []
var _coins := -1
var _category := ""
var _filter := ""       # "" | "affordable" | "owned"
var _sort := ""         # "" | "price_asc" | "price_desc"
var _mode := "shop"     # "shop" | "inventory"
var _open := false
var _assets = null      # AssetCatalog, optional thumbnails
var _toast_t := 0.0
var _layout: ScreenLayout = null
var featured: Array = []   # P4: today's picks (presence.featured), shown first with a "Hôm nay" tag

func set_featured(ids: Array) -> void:
	var clean: Array = []
	for x in ids:
		clean.append(str(x))
	if clean == featured:
		return
	featured = clean
	if _open:
		_rebuild()

func is_featured(it: Dictionary) -> bool:
	return _mode == "shop" and str(it.get("furnitureId", "")) in featured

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
	# round L UX P3 4: the painted UI style (the hand-drawn cream 9-slice of the guest / tea cards);
	# the flat box stays the fallback when the art is not staged
	painted = UiBars.paint_panel(panel, PAINTED_PANEL, 16.0, 12.0)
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
	title_label.add_theme_font_size_override("font_size", ScreenLayout.font(30))
	title_label.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	head.add_child(title_label)
	coins_label = Label.new()
	coins_label.add_theme_font_size_override("font_size", ScreenLayout.font(22))
	coins_label.add_theme_color_override("font_color", Color(0.45, 0.32, 0.52))
	head.add_child(coins_label)
	btn_close = _chip("", false)
	btn_close.name = "Btn_close"
	btn_close.pressed.connect(close)
	head.add_child(btn_close)
	var cat_scroll := ScrollContainer.new()
	cat_scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_SHOW_NEVER
	cat_scroll.vertical_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	cat_scroll.custom_minimum_size = Vector2(0, ScreenLayout.touch(56) + 4)   # round G UX 7: room for 48 dp chips
	col.add_child(cat_scroll)
	cat_fade = _edge_fade(cat_scroll, "CatFade")
	cat_bar = HBoxContainer.new()
	cat_bar.name = "Categories"
	cat_bar.add_theme_constant_override("separation", 6)
	cat_scroll.add_child(cat_bar)
	var filt_scroll := ScrollContainer.new()
	filt_scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_SHOW_NEVER
	filt_scroll.vertical_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	filt_scroll.custom_minimum_size = Vector2(0, ScreenLayout.touch(48))
	col.add_child(filt_scroll)
	filt_fade = _edge_fade(filt_scroll, "FilterFade")
	filter_bar = HBoxContainer.new()
	filter_bar.name = "Filters"
	filter_bar.add_theme_constant_override("separation", 6)
	filt_scroll.add_child(filter_bar)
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
	empty_label.add_theme_font_size_override("font_size", ScreenLayout.font(22))
	empty_label.add_theme_color_override("font_color", Color(0.45, 0.32, 0.52))
	empty_label.visible = false
	col.add_child(empty_label)
	toast_label = Label.new()
	toast_label.name = "Toast"
	toast_label.add_theme_font_size_override("font_size", ScreenLayout.font(22))
	# review round J U5: one toast style everywhere (the HUD pill)
	toast_label.add_theme_color_override("font_color", Color.WHITE)
	toast_label.add_theme_stylebox_override("normal", RoomHud.toast_style())
	toast_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	toast_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	toast_label.visible = false
	col.add_child(toast_label)
	visible = false
	_refresh_texts()

## Round H UX 4: a fade + small arrow on the right edge of a chip row that scrolls further.
var cat_fade: Control
var filt_fade: Control
func _edge_fade(sc: ScrollContainer, nm: String) -> Control:
	var fd := Control.new()
	fd.name = nm
	fd.mouse_filter = Control.MOUSE_FILTER_IGNORE
	fd.visible = false
	fd.set_meta("scroll", sc)
	panel.add_child(fd)   # not in the VBox: drawn over the row's right edge
	fd.draw.connect(func():
		var s := fd.size
		var bgc := Color(0.99, 0.97, 0.98)
		fd.draw_polygon(PackedVector2Array([Vector2(0, 0), Vector2(s.x, 0), Vector2(s.x, s.y), Vector2(0, s.y)]),
			PackedColorArray([Color(bgc, 0.0), Color(bgc, 1.0), Color(bgc, 1.0), Color(bgc, 0.0)]))
		var z := ScreenLayout.dp(1.0)
		var c := Vector2(s.x - 9.0 * z, s.y * 0.5)
		fd.draw_polyline(PackedVector2Array([c + Vector2(-4, -7) * z, c, c + Vector2(-4, 7) * z]), Color(0.45, 0.32, 0.52), 2.5 * z, true))
	return fd

func _sync_fades() -> void:
	for fd in [cat_fade, filt_fade]:
		if fd == null:
			continue
		var sc: ScrollContainer = fd.get_meta("scroll")
		var bar := sc.get_h_scroll_bar()
		var more := bar != null and bar.max_value - bar.page > sc.scroll_horizontal + 2.0
		var w := ScreenLayout.dp(36.0)
		var r := sc.get_global_rect()
		fd.visible = more and _open
		fd.global_position = Vector2(r.end.x - w, r.position.y)
		fd.size = Vector2(w, r.size.y)
		fd.queue_redraw()
		# round I UX 5: a chip cut by the edge (e.g. "Giường") hides until scrolled into view,
		# so no label is ever half under the fade / arrow
		var row: Node = sc.get_child(0) if sc.get_child_count() > 0 else null
		if row != null:
			for ch in row.get_children():
				if ch is Control:
					var cr := (ch as Control).get_global_rect()
					var cut: bool = fd.visible and cr.end.x > r.end.x - w + 1.0
					(ch as Control).modulate.a = 0.0 if cut else 1.0

## Tests: chips that are visible but cut by the scroll edge (must be none).
func clipped_chips() -> Array:
	var out: Array = []
	for fd in [cat_fade, filt_fade]:
		if fd == null:
			continue
		var sc: ScrollContainer = fd.get_meta("scroll")
		if sc.get_child_count() == 0:
			continue
		var r: Rect2 = sc.get_global_rect()
		var limit: float = r.end.x - (fd.size.x if fd.visible else 0.0)
		for ch in sc.get_child(0).get_children():
			if ch is Control and (ch as Control).modulate.a > 0.02:
				var cr := (ch as Control).get_global_rect()
				if cr.end.x > limit + 1.0 and cr.position.x < r.end.x:
					out.append(str((ch as Control).get("text")))
	return out

func fades_shown() -> Array:
	return [cat_fade != null and cat_fade.visible, filt_fade != null and filt_fade.visible]

func _process(delta: float) -> void:
	if _open:
		_sync_fades()
	if _toast_t <= 0.0:
		return
	_toast_t -= delta
	if _toast_t <= 0.0:
		toast_label.visible = false

func is_open() -> bool:
	return _open

func set_catalog(assets) -> void:
	_assets = assets
	if _open:
		_rebuild()

func is_inventory() -> bool:
	return _mode == "inventory"

func is_inventory_open() -> bool:
	return _open and _mode == "inventory"

func open() -> void:
	_mode = "shop"
	_open = true
	visible = true
	_rebuild()
	UiFade.fade_in(root, "shop")   # review round O UX P2: >= 6 frames in
	opened.emit()

func open_inventory() -> void:
	_mode = "inventory"
	_filter = ""
	_open = true
	visible = true
	_rebuild()
	UiFade.fade_in(root, "inventory")
	opened.emit()

func toggle_inventory() -> void:
	if _open and _mode == "inventory":
		close()
	else:
		open_inventory()

func close() -> void:
	if not _open:
		return
	_open = false
	visible = false
	UiFade.note("shop_close")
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
		w = minf(maxf(w, l.view.x * MIN_W_FRAC), l.view.x - l.safe_rb.x - ScreenLayout.PAD - left)   # round H UX 4: >= 40 %
		var x := l.view.x - l.safe_rb.x - ScreenLayout.PAD - w
		var y := l.top_y()
		var h := l.bottom_y() - y
		panel.position = Vector2(x, y)
		panel.size = Vector2(w, h)
		dimmer.position = Vector2.ZERO   # round I UX 5: the dimmer covers the whole view
		dimmer.size = l.view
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
	title_label.text = _texts["inv_title"] if _mode == "inventory" else _texts["title"]
	btn_close.text = _texts["close"]
	empty_label.text = _empty_text(0)
	set_coins(_coins)

func _matches(it: Dictionary) -> bool:
	if _category != "" and str(it.get("category", "")) != _category:
		return false
	if _mode == "inventory":
		return int(it.get("owned", 0)) > 0 or int(it.get("stored", 0)) > 0
	if _filter == "affordable":
		return bool(it.get("unlocked", true)) and _can_buy(it)
	if _filter == "owned":
		return int(it.get("owned", 0)) > 0
	return true

func _can_buy(it: Dictionary) -> bool:
	if not bool(it.get("unlocked", true)):
		return false
	if it.has("canBuy"):
		var flagged := bool(it.get("canBuy", false))
		if not flagged:
			return false
	if _coins >= 0 and int(it.get("price", 0)) > _coins:
		return false
	return true

func _empty_text(shown: int) -> String:
	if shown > 0:
		return _texts["empty"]
	if _mode == "inventory":
		return _texts["empty_inv"]
	if _filter == "affordable":
		return _texts["empty_buy"]
	if _filter == "owned":
		return _texts["empty_owned"]
	if _category != "":
		return _texts["empty_cat"]
	return _texts["empty"]

func _rebuild() -> void:
	for c in cat_bar.get_children():
		c.queue_free()
	for c in filter_bar.get_children():
		c.queue_free()
	for c in list.get_children():
		c.queue_free()
	_refresh_texts()
	var cats: Array = []
	for it in _items:
		if typeof(it) != TYPE_DICTIONARY:
			continue
		if _mode == "inventory" and int(it.get("owned", 0)) <= 0 and int(it.get("stored", 0)) <= 0:
			continue
		var cat := str(it.get("category", ""))
		if cat != "" and cat not in cats:
			cats.append(cat)
	_add_cat_chip("", _texts["all"])
	for cat in cats:
		_add_cat_chip(cat, str(_cats.get(cat, cat)))
	if _mode == "shop":
		_add_filter_chip("affordable", _texts["affordable"], true)
		_add_filter_chip("owned", _texts["owned_filter"], true)
	_add_sort_chip("price_asc", _texts["price_up"])
	_add_sort_chip("price_desc", _texts["price_down"])
	var rows: Array = []
	for it in _items:
		if typeof(it) != TYPE_DICTIONARY:
			continue
		if _matches(it):
			rows.append(it)
	if _sort == "price_asc":
		rows.sort_custom(func(a, b): return int(a.get("price", 0)) < int(b.get("price", 0)))
	elif _sort == "price_desc":
		rows.sort_custom(func(a, b): return int(a.get("price", 0)) > int(b.get("price", 0)))
	if _mode == "shop" and _sort == "" and not featured.is_empty():
		var top: Array = rows.filter(func(r): return is_featured(r))
		top.sort_custom(func(a, b): return featured.find(str(a.get("furnitureId", ""))) < featured.find(str(b.get("furnitureId", ""))))
		rows = top + rows.filter(func(r): return not is_featured(r))
	for it in rows:
		list.add_child(_item_row(it))
	empty_label.visible = rows.is_empty()
	empty_label.text = _empty_text(rows.size())
	list.visible = not rows.is_empty()

func _add_filter_chip(id: String, label: String, is_filter: bool) -> void:
	var selected := (_filter == id) if is_filter else (_sort == id)
	var b := _chip(label, selected)
	var captured := id
	b.pressed.connect(func():
		if is_filter:
			_filter = "" if _filter == captured else captured
		else:
			_sort = "" if _sort == captured else captured
		_rebuild()
	)
	filter_bar.add_child(b)

func _add_sort_chip(id: String, label: String) -> void:
	_add_filter_chip(id, label, false)

func _add_cat_chip(id: String, label: String) -> void:
	var b := _chip(label, id == _category)
	var captured := id
	b.pressed.connect(func():
		_category = captured
		_rebuild()
	)
	cat_bar.add_child(b)

func _thumb(it: Dictionary) -> Control:
	var wrap := ColorRect.new()
	wrap.name = "Thumb"
	var ts := ScreenLayout.dp(THUMB_DP)
	wrap.custom_minimum_size = Vector2(ts, ts)   # round H UX 4: uniform 56 dp thumbs
	wrap.size_flags_vertical = Control.SIZE_SHRINK_CENTER
	wrap.color = Color(0.96, 0.93, 0.97, 1)
	var fid := str(it.get("spriteKey", it.get("furnitureId", "")))
	if _assets != null and fid != "" and _assets.has_method("frame"):
		var fr: Dictionary = _assets.frame(fid, "0")
		if not fr.is_empty() and fr.get("texture") != null:
			var at := AtlasTexture.new()
			at.atlas = fr["texture"]
			at.region = fr["region"]
			var tr := TextureRect.new()
			tr.texture = at
			tr.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
			tr.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
			tr.set_anchors_preset(Control.PRESET_FULL_RECT)
			var ins := ScreenLayout.dp(THUMB_INSET_DP)   # a 4 dp inset inside the tile
			tr.offset_left = ins
			tr.offset_top = ins
			tr.offset_right = -ins
			tr.offset_bottom = -ins
			tr.name = "Art"
			wrap.add_child(tr)
	return wrap

func _item_row(it: Dictionary) -> Control:
	var row := PanelContainer.new()
	var bg := StyleBoxFlat.new()
	var owned := int(it.get("owned", 0))
	var stored := int(it.get("stored", 0))
	var unlocked := bool(it.get("unlocked", true))
	var afford := _can_buy(it)
	if _mode == "shop" and not unlocked:
		bg.bg_color = Color(0.94, 0.92, 0.95, 0.92)
	elif _mode == "shop" and not afford:
		bg.bg_color = Color(0.98, 0.93, 0.93, 0.94)
	elif owned > 0:
		bg.bg_color = Color(0.93, 0.96, 0.93, 0.95)
	elif is_featured(it):
		bg.bg_color = Color(1.0, 0.95, 0.82, 0.97)
	else:
		bg.bg_color = Color(1, 1, 1, 0.88)
	bg.set_corner_radius_all(16)
	bg.content_margin_left = 10
	bg.content_margin_right = 10
	bg.content_margin_top = 8
	bg.content_margin_bottom = 8
	row.add_theme_stylebox_override("panel", bg)
	var h := HBoxContainer.new()
	h.add_theme_constant_override("separation", 8)
	row.add_child(h)
	h.add_child(_thumb(it))
	var info := VBoxContainer.new()
	info.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	info.custom_minimum_size.x = 1.0
	info.clip_contents = true
	h.add_child(info)
	var name_l := Label.new()
	name_l.text = str(it.get("name", it.get("furnitureId", "")))
	if is_featured(it):
		name_l.text = "★ %s · %s" % [_texts["today"], name_l.text]
	row.name = "Item_" + str(it.get("furnitureId", ""))
	name_l.add_theme_font_size_override("font_size", ScreenLayout.font(22))
	name_l.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	name_l.name = "Title"
	name_l.autowrap_mode = TextServer.AUTOWRAP_OFF          # round H UX 4: one line, ellipsis
	name_l.clip_text = true
	name_l.text_overrun_behavior = TextServer.OVERRUN_TRIM_ELLIPSIS
	name_l.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	name_l.custom_minimum_size.x = 1.0
	info.add_child(name_l)
	var meta := Label.new()
	var bits: Array = []
	if _mode == "shop":
		bits.append(_texts["coins"] % _group(int(it.get("price", 0))))
	if owned > 0:
		bits.append(_texts["owned"] % owned)
	if stored > 0:
		bits.append(_texts["stored"] % stored)
	elif _mode == "inventory" and owned > 0 and stored <= 0:
		bits.append(_texts["in_room"])
	if not unlocked:
		bits.append(_texts["locked"])
	elif _mode == "shop" and not afford:
		bits.append(_texts["cant_afford"])
	meta.text = " · ".join(bits)
	meta.add_theme_font_size_override("font_size", ScreenLayout.font(16))
	meta.add_theme_color_override("font_color", Color(0.45, 0.32, 0.52))
	meta.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	info.add_child(meta)
	if _mode == "inventory":
		var place := _chip(_texts["place"], false)
		place.custom_minimum_size = Vector2(maxf(88, ScreenLayout.touch(48)), ScreenLayout.touch(48))
		place.disabled = stored <= 0
		if stored <= 0:
			place.modulate = Color(1, 1, 1, 0.55)
		var fid_p := str(it.get("furnitureId", ""))
		place.pressed.connect(func(): place_pressed.emit(fid_p))
		h.add_child(place)
	elif unlocked:
		var buy := _chip(_texts["buy"], false)
		buy.custom_minimum_size = Vector2(maxf(88, ScreenLayout.touch(48)), ScreenLayout.touch(48))
		if not afford:
			buy.modulate = Color(1, 1, 1, 0.7)
		var fid := str(it.get("furnitureId", ""))
		buy.pressed.connect(func(): buy_pressed.emit(fid))
		# round E: not enough coins yet: pin it and save for it together (tap again to unpin)
		if not afford or fid == saving_id:
			var sv := _chip("♡ Để dành" if fid != saving_id else "♥ Đang dành", fid == saving_id)
			sv.name = "Save_" + fid
			sv.tooltip_text = "Cùng để dành"
			sv.custom_minimum_size = Vector2(0, ScreenLayout.touch(48))
			sv.add_theme_font_size_override("font_size", ScreenLayout.font(16))
			var nm := str(it.get("name", fid))
			var pr := int(it.get("price", 0))
			sv.pressed.connect(func():
				save_pressed.emit(fid, nm, pr)
				call_deferred("_rebuild"))
			h.add_child(sv)
		h.add_child(buy)
	return row

func _chip(text: String, selected: bool) -> Button:
	var b := Button.new()
	b.focus_mode = Control.FOCUS_NONE
	b.text = text
	b.custom_minimum_size = Vector2(ScreenLayout.touch(48), ScreenLayout.touch(48))
	b.add_theme_font_size_override("font_size", ScreenLayout.font(20))
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		if selected:
			sb.bg_color = UiKit.CHIP_ON if st != "pressed" else UiKit.CHIP_ON_PRESSED
			b.add_theme_color_override("font_color", Color(1, 1, 1))
		else:
			sb.bg_color = Color(1, 1, 1, 0.92) if st != "pressed" else Color(0.9, 0.86, 0.92)
			b.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
		sb.set_corner_radius_all(16)
		sb.border_color = UiKit.CHIP_ON_BORDER if selected else Color(0.55, 0.42, 0.62, 0.7)
		sb.set_border_width_all(int(maxf(1.0, ScreenLayout.dp(1.5))))
		sb.content_margin_left = ScreenLayout.dp(CHIP_PAD_DP)    # round H UX 4: 12 dp chip padding
		sb.content_margin_right = ScreenLayout.dp(CHIP_PAD_DP)
		b.add_theme_stylebox_override(st, sb)
	return b

static func _group(v: int) -> String:
	var s := str(absi(v))
	var out := ""
	while s.length() > 3:
		out = "." + s.substr(s.length() - 3) + out
		s = s.substr(0, s.length() - 3)
	return ("-" if v < 0 else "") + s + out
