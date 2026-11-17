## Always-on in-room controls (Wave 3 device feedback): back to AsaLife, shop, inventory, coin balance,
## and a small FPS label in debug builds. Navigation is an `event.ui` request; Kotlin owns all screens.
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

const VI := {"back": "‹ Về", "shop": "Cửa hàng", "inventory": "Kho đồ", "coins": "Số dư: %s xu", "outfit": "Đổi đồ (debug)", "grant": "+500 xu (debug)", "style": "Trang trí",
	"comfort": "Mức ấm %d", "collection": "Đồ %d/%d", "got_it": "Đã hiểu",
	"tasks": "Nhiệm vụ %d/%d", "affection": "Thân %d · %s", "project": "Dự án:\n%s",
	"gift_today": "Quà hôm nay: +%d xu",
	"tip1": "Chạm vào Asa để trò chuyện với cô ấy.",
	"tip2": "Bấm Sắp xếp (góc phải) để dọn và đặt đồ.",
	"tip3": "Cửa hàng dùng xu AsaLife — không mua trong ứng dụng."}
const EN := {"back": "‹ Back", "shop": "Shop", "inventory": "Inventory", "coins": "Balance: %s coins", "outfit": "Outfit (debug)", "grant": "+500 coins (debug)", "style": "Decor",
	"comfort": "Comfort %d", "collection": "Items %d/%d", "got_it": "Got it",
	"tasks": "Tasks %d/%d", "affection": "Bond %d · %s", "project": "Project:\n%s",
	"gift_today": "Today's gift: +%d coins",
	"tip1": "Tap Asa to hear from her.",
	"tip2": "Use Arrange (right corner) to move and place furniture.",
	"tip3": "The shop spends your AsaLife coins — no in-app purchases."}

var root: Control
var row: BoxContainer
var btn_back: Button
var btn_shop: Button
var btn_inventory: Button
var coins_label: Label
var status_label: Label
var comfort_label: Label
var tasks_label: Label
var affection_label: Label
var project_badge: Label
var tip_panel: PanelContainer
var tip_label: Label
var tip_got: Button
var toast_label: Label
var sfx: HomeSfx
var _toast_t := 0.0
var _tip_i := 0
var _english := false
var fps_label: Label
var btn_outfit: Button   # debug-only outfit toggle (not persisted; Kotlin sets the real outfit)
var btn_coins: Button    # debug-only +coins cheat
var room_bar: HBoxContainer
var btn_style: Button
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
var _layout: ScreenLayout = null  # last apply_layout, used to place the style panel  # from host.hello appDebug (BuildConfig.DEBUG); OS.is_debug_build() is false in a release Godot pack even inside an app debug APK

func _ready() -> void:
	layer = 12
	root = Control.new()
	root.name = "RoomHudRoot"
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(root)
	row = BoxContainer.new()
	row.name = "NavRow"
	row.position = Vector2(16, 24)
	row.add_theme_constant_override("separation", 10)
	row.mouse_filter = Control.MOUSE_FILTER_IGNORE
	root.add_child(row)
	btn_back = _button("back", back_pressed, 118)
	btn_shop = _button("shop", shop_pressed, 160)
	btn_inventory = _button("inventory", inventory_pressed, 150)
	for b in [btn_back, btn_shop, btn_inventory]:
		row.add_child(b)
	coins_label = _label(22)
	coins_label.name = "Coins"
	coins_label.position = Vector2(24, 116)
	root.add_child(coins_label)
	status_label = _label(20)
	status_label.name = "Status"
	status_label.visible = false
	root.add_child(status_label)
	comfort_label = _label(18)
	comfort_label.name = "Comfort"
	comfort_label.visible = false
	comfort_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	root.add_child(comfort_label)
	tasks_label = _label(18)
	tasks_label.name = "Tasks"
	tasks_label.visible = false
	root.add_child(tasks_label)
	affection_label = _label(18)
	affection_label.name = "Affection"
	affection_label.visible = false
	root.add_child(affection_label)
	project_badge = _label(18)
	project_badge.name = "ProjectBadge"
	project_badge.visible = false
	root.add_child(project_badge)
	_make_tip_panel()
	toast_label = _label(24)
	toast_label.name = "HudToast"
	toast_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	toast_label.visible = false
	root.add_child(toast_label)
	fps_label = _label(16)
	fps_label.name = "Fps"
	fps_label.position = Vector2(24, 160)
	fps_label.visible = false
	fps_label.text = ""
	root.add_child(fps_label)
	btn_outfit = _button("outfit", outfit_pressed, 200)
	btn_outfit.add_theme_font_size_override("font_size", 22)
	btn_outfit.visible = debug_enabled()
	root.add_child(btn_outfit)
	btn_coins = _button("grant", coins_pressed, 200)
	btn_coins.add_theme_font_size_override("font_size", 22)
	btn_coins.visible = debug_enabled()
	root.add_child(btn_coins)
	btn_style = _button("style", style_toggle_pressed, 180)
	btn_style.add_theme_font_size_override("font_size", 28)
	style_toggle_pressed.connect(func(): _toggle_style_panel())
	btn_style.visible = false
	row.add_child(btn_style)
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

## Landscape: one column at the left (buttons stacked, then balance and FPS). Portrait: top row.

func _debug_footer_h(btn_h: float) -> float:
	var n := 0
	if btn_outfit != null and btn_outfit.visible:
		n += 1
	if btn_coins != null and btn_coins.visible:
		n += 1
	if n == 0:
		return 0.0
	return 8.0 + n * btn_h + (0.0 if n < 2 else 6.0)

func _layout_left_stack() -> void:
	if _layout == null or coins_label == null:
		return
	var l: ScreenLayout = _layout
	var x := l.left_column_x() + 8.0
	var col_w := (ScreenLayout.LEFT_W if l.landscape else 280.0) - 8.0
	var btn_w := ScreenLayout.LEFT_W if l.landscape else 200.0
	var short := l.view.y < 640.0
	var btn_h := 48.0 if short else 60.0
	var footer := _debug_footer_h(btn_h)
	var y_limit: float = l.bottom_y() - footer
	# Optional lines, dropped last-first when the column is short.
	# Re-show data-backed optional lines, then drop from the end if this height cannot fit them.
	if tasks_label != null and tasks_label.text != "":
		tasks_label.visible = true
	if affection_label != null and affection_label.text != "":
		affection_label.visible = true
	if project_badge != null and project_badge.text != "":
		project_badge.visible = true
	if fps_label != null and fps_label.text.begins_with("FPS "):
		fps_label.visible = debug_enabled()
	# At 720p only FPS may be dropped (debug). On shorter 20:9 also drop project / affection / tasks if needed.
	var optional: Array = [fps_label] if l.view.y >= 720.0 else [fps_label, project_badge, affection_label, tasks_label]
	var wanted: Array = []
	for lab in [coins_label, status_label, comfort_label, tasks_label, affection_label, project_badge, fps_label]:
		if lab != null and lab.visible:
			wanted.append(lab)
	var placed_y := 0.0
	while true:
		var tight := short or footer > 0.0
		var y: float = row.position.y + row.get_combined_minimum_size().y + (8.0 if tight else 14.0)
		var overflow := false
		for lab in wanted:
			lab.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
			lab.custom_minimum_size = Vector2(col_w, 0)
			lab.size = Vector2(col_w, 0)
			lab.position = Vector2(x, y)
			lab.reset_size()
			var sz: Vector2 = lab.get_combined_minimum_size()
			lab.size = Vector2(col_w, maxf(sz.y, 8.0))
			y += lab.size.y + (2.0 if tight else 4.0)
			if y > y_limit + 0.5:
				overflow = true
		placed_y = y
		if not overflow:
			break
		# At 720p, shrink the debug footer before dropping presence lines (project / FPS).
		if not short and btn_h > 48.0:
			btn_h = 48.0
			footer = _debug_footer_h(btn_h)
			y_limit = l.bottom_y() - footer
			continue
		var dropped := false
		for lab in optional:
			if lab in wanted:
				wanted.erase(lab)
				lab.visible = false
				dropped = true
				break
		if not dropped:
			break
	if btn_outfit != null and btn_outfit.visible:
		btn_outfit.custom_minimum_size = Vector2(btn_w, btn_h)
		btn_outfit.position = Vector2(l.left_column_x(), minf(placed_y + 6.0, l.bottom_y() - footer + 8.0))
		btn_outfit.reset_size()
		placed_y = btn_outfit.position.y + btn_h + 6.0
	if btn_coins != null and btn_coins.visible:
		btn_coins.custom_minimum_size = Vector2(btn_w if l.landscape else 220.0, btn_h)
		btn_coins.position = Vector2(l.left_column_x(), minf(placed_y, l.bottom_y() - btn_h))
		btn_coins.reset_size()

func _place_toast() -> void:
	if toast_label == null or _layout == null:
		return
	var l: ScreenLayout = _layout
	var free_x := l.left_column_x() + (ScreenLayout.LEFT_W + 24.0 if l.landscape else 16.0)
	var free_w := maxf(280.0, l.view.x - free_x - 24.0)
	var tw := minf(560.0, free_w)
	# Keep toasts in the upper sky band — never over the front fence / room floor.
	var ty := l.top_y() + 100.0
	if tip_panel != null and tip_panel.visible:
		ty = maxf(ty, tip_panel.position.y + tip_panel.get_combined_minimum_size().y + 12.0)
	# Stay above mid-screen (the island + fence live in the lower half).
	ty = minf(ty, l.view.y * 0.38)
	toast_label.position = Vector2(free_x, ty)
	toast_label.size = Vector2(tw, 48)

func apply_layout(l: ScreenLayout) -> void:
	var widths := {btn_back: 118.0, btn_shop: 160.0, btn_inventory: 150.0}
	row.vertical = l.landscape
	var nav_h := 72.0
	if l.view.y < 640.0:
		nav_h = 58.0
	elif l.landscape and debug_enabled() and l.view.y <= 720.0:
		nav_h = 64.0
	for b in [btn_back, btn_shop, btn_inventory]:
		b.custom_minimum_size = Vector2(ScreenLayout.LEFT_W, nav_h) if l.landscape else Vector2(widths[b], 80)
	row.position = Vector2(l.left_column_x(), l.top_y())
	row.reset_size()
	_layout = l
	_layout_left_stack()
	var free_x := l.left_column_x() + (ScreenLayout.LEFT_W + 24.0 if l.landscape else 16.0)
	var free_w := maxf(280.0, l.view.x - free_x - 24.0)
	if tip_panel != null:
		tip_panel.position = Vector2(free_x, l.top_y())
		tip_panel.size = Vector2(minf(520.0, free_w), 0)
		tip_panel.reset_size()
	_place_toast()
	var mid_x := l.left_column_x() + (ScreenLayout.LEFT_W + 16.0 if l.landscape else 0.0)
	var bar_y := l.bottom_y() - 72.0
	room_bar.position = Vector2(mid_x, bar_y)
	if l.landscape:
		var style_h := 58.0 if l.view.y < 640.0 else (64.0 if debug_enabled() and l.view.y <= 720.0 else 72.0)
		btn_style.custom_minimum_size = Vector2(ScreenLayout.LEFT_W, style_h)
	else:
		btn_style.custom_minimum_size = Vector2(160.0, 80)
	btn_style.reset_size()
	_place_style_panel()


## Sit the style list fully above "Trang trí". apply_layout often runs before the chips exist, so
## get_combined_minimum_size() is 0 and a downward-growing VBox would clip the last chip; call this
## again after _rebuild_styles. A left cutout inset is already in ScreenLayout.left_column_x().
func _place_style_panel() -> void:
	if style_panel == null:
		return
	var l: ScreenLayout = _layout if _layout != null else ScreenLayout.make(Vector2(1280, 720))
	style_panel.custom_minimum_size.y = 0
	style_panel.reset_size()
	var px := l.left_column_x() + (ScreenLayout.LEFT_W + 16.0 if l.landscape else 16.0)
	var py := btn_style.global_position.y if btn_style != null else l.top_y()
	var want := style_panel.get_combined_minimum_size()
	var max_h := maxf(56.0, l.bottom_y() - py - 8.0)
	if want.y > max_h + 0.5:
		style_panel.custom_minimum_size.y = max_h
		style_panel.size = Vector2(want.x, max_h)
		want = style_panel.get_combined_minimum_size()
	# Keep the list in the free area, to the right of the left column (never over status/comfort).
	var max_x := l.view.x - l.safe_rb.x - 16.0 - want.x
	style_panel.position = Vector2(minf(px, maxf(px, max_x)), py)

func set_locale(locale: String) -> void:
	_english = locale.begins_with("en")
	_texts = EN if _english else VI
	_refresh_texts()

func set_coins(v: int) -> void:
	_coins = v
	coins_label.visible = v >= 0
	coins_label.text = _texts["coins"] % _group(v)
	_layout_left_stack()

func set_fps(fps: int, draw_calls: int) -> void:
	if debug_enabled():
		fps_label.text = "FPS %d · draw %d" % [fps, draw_calls]
		fps_label.visible = true
		_layout_left_stack()

func blocks(viewport_pos: Vector2) -> bool:
	for b in [btn_back, btn_shop, btn_inventory, btn_outfit, btn_coins, btn_style]:
		if b != null and b.is_visible_in_tree() and b.get_global_rect().has_point(viewport_pos):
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


## Visible in the Godot editor (OS.is_debug_build) or when Kotlin says the app is a debug build.
func debug_enabled() -> bool:
	return app_debug or OS.is_debug_build()

func set_app_debug(on: bool) -> void:
	app_debug = on
	var vis := debug_enabled()
	fps_label.visible = vis and fps_label.text.begins_with("FPS ") and not fps_label.text.begins_with("FPS –")
	btn_outfit.visible = vis
	btn_coins.visible = vis

func _refresh_texts() -> void:
	btn_back.text = _texts["back"]
	btn_shop.text = _texts["shop"]
	btn_inventory.text = _texts["inventory"]
	btn_outfit.text = _texts["outfit"]
	btn_coins.text = _texts["grant"]
	btn_style.text = _texts["style"]
	if tip_got != null:
		tip_got.text = _texts["got_it"]
	set_coins(_coins)

static func _group(v: int) -> String:
	var s := str(absi(v))
	var out := ""
	while s.length() > 3:
		out = "." + s.substr(s.length() - 3) + out
		s = s.substr(0, s.length() - 3)
	return ("-" if v < 0 else "") + s + out

func _button(key: String, sig: Signal, w: float) -> Button:
	var b := Button.new()
	b.name = "Btn_" + key
	b.focus_mode = Control.FOCUS_NONE
	b.custom_minimum_size = Vector2(w, 80)
	b.add_theme_font_size_override("font_size", 28)
	b.pressed.connect(func():
		_click()
		sig.emit())
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 1, 1, 0.92) if st != "pressed" else Color(0.9, 0.86, 0.92)
		sb.set_corner_radius_all(22)
		sb.border_color = Color(0.55, 0.42, 0.62, 0.7)
		sb.set_border_width_all(2)
		b.add_theme_stylebox_override(st, sb)
	b.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	return b

func _label(size: int) -> Label:
	var l := Label.new()
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	l.add_theme_font_size_override("font_size", size)
	l.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	l.add_theme_color_override("font_outline_color", Color(1, 1, 1, 0.95))
	l.add_theme_constant_override("outline_size", 6)
	return l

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
	btn_style.visible = any_unlocked and not _edit_mode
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

func _rebuild_styles() -> void:
	for c in style_panel.get_children():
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
	b.custom_minimum_size = Vector2(0, 56)
	b.add_theme_font_size_override("font_size", 22)
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		if selected:
			sb.bg_color = Color(0.55, 0.42, 0.62, 0.95) if st != "pressed" else Color(0.45, 0.32, 0.52)
			b.add_theme_color_override("font_color", Color(1, 1, 1))
		else:
			sb.bg_color = Color(1, 1, 1, 0.92) if st != "pressed" else Color(0.9, 0.86, 0.92)
			b.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
		sb.set_corner_radius_all(18)
		sb.border_color = Color(0.55, 0.42, 0.62, 0.7)
		sb.set_border_width_all(2)
		b.add_theme_stylebox_override(st, sb)
	return b

func _click() -> void:
	if sfx != null:
		sfx.play("click")

func set_status(text: String) -> void:
	status_label.text = text
	status_label.visible = text != ""
	_layout_left_stack()

func set_comfort(info: Dictionary) -> void:
	if info.is_empty():
		comfort_label.visible = false
		return
	var tier: String = str(info.get("tierEn" if _english else "tier", ""))
	comfort_label.text = "%s\n%s\n%s" % [_texts["comfort"] % int(info.get("score", 0)), tier, _texts["collection"] % [int(info.get("owned", 0)), int(info.get("catalog", 1))]]
	comfort_label.visible = true
	_layout_left_stack()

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
	set_status(RoomComfort.status_of(anim, slot, _english))

func set_edit_mode(on: bool) -> void:
	_edit_mode = on
	if on:
		close_style_panel()
	btn_style.visible = not on and _styles.any(func(s): return typeof(s) == TYPE_DICTIONARY and bool(s.get("unlocked", false)))
	if _layout != null:
		apply_layout(_layout)

func apply_presence(p: Dictionary) -> void:
	if p.is_empty():
		return
	var tasks: Array = p.get("tasks", [])
	var done := 0
	for row in tasks:
		if typeof(row) == TYPE_DICTIONARY and bool(row.get("done", false)):
			done += 1
	if tasks_label != null:
		if tasks.is_empty():
			tasks_label.visible = false
		else:
			tasks_label.text = _texts["tasks"] % [done, tasks.size()]
			tasks_label.visible = true
	var aff: Dictionary = p.get("affection", {})
	if affection_label != null:
		if aff.is_empty():
			affection_label.visible = false
		else:
			var lab := str(aff.get("labelEn" if _english else "label", ""))
			affection_label.text = _texts["affection"] % [int(aff.get("score", 0)), lab]
			affection_label.visible = true
	var projects: Array = p.get("projects", [])
	if project_badge != null:
		if projects.is_empty():
			project_badge.visible = false
		else:
			var first: Dictionary = projects[0]
			project_badge.text = _texts["project"] % str(first.get("name", first.get("id", "")))
			project_badge.visible = true
	var bits: Array[String] = []
	var gift: Dictionary = p.get("gift", {})
	if bool(gift.get("justClaimed", false)):
		bits.append(_texts["gift_today"] % int(gift.get("amount", 0)))
	for row in tasks:
		if typeof(row) == TYPE_DICTIONARY and bool(row.get("justCompleted", false)):
			var nm := str(row.get("nameEn" if _english else "name", row.get("id", "")))
			bits.append("%s: +%d %s" % [nm, int(row.get("reward", 0)), "coins" if _english else "xu"])
	for row in p.get("achievements", []):
		if typeof(row) == TYPE_DICTIONARY and bool(row.get("justUnlocked", false)):
			var nm := str(row.get("nameEn" if _english else "name", row.get("id", "")))
			bits.append("%s: +%d %s" % [nm, int(row.get("reward", 0)), "coins" if _english else "xu"])
	_layout_left_stack()
	if not bits.is_empty():
		var msg := " · ".join(bits)
		if tip_panel != null and tip_panel.visible:
			_pending_presence_toast = msg
		else:
			toast(msg)

func toast(text: String, seconds := 2.4) -> void:
	toast_label.text = text
	toast_label.visible = text != ""
	_toast_t = seconds
	_place_toast()
	if sfx != null and text != "":
		sfx.play("tip")

func _process(delta: float) -> void:
	if _toast_t > 0.0:
		_toast_t -= delta
		if _toast_t <= 0.0:
			toast_label.visible = false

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
	tip_label = _label(24)
	tip_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	tip_label.custom_minimum_size = Vector2(360, 0)
	col.add_child(tip_label)
	tip_got = Button.new()
	tip_got.name = "GotIt"
	tip_got.focus_mode = Control.FOCUS_NONE
	tip_got.text = "Đã hiểu"
	tip_got.custom_minimum_size = Vector2(140, 48)
	tip_got.add_theme_font_size_override("font_size", 22)
	tip_got.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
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

func tips_done() -> bool:
	var cf := ConfigFile.new()
	if cf.load("user://asahome_vc22.cfg") != OK:
		return false
	return bool(cf.get_value("tips", "done", false))

func maybe_show_tips() -> void:
	if tips_done():
		return
	_tip_i = 0
	_show_tip()

func _show_tip() -> void:
	var keys := ["tip1", "tip2", "tip3"]
	if _tip_i >= keys.size():
		_finish_tips()
		return
	tip_label.text = _texts[keys[_tip_i]]
	if tip_got != null:
		tip_got.text = _texts["got_it"]
	tip_panel.visible = true
	if sfx != null:
		sfx.play("tip")

func _on_tip_got() -> void:
	_click()
	_tip_i += 1
	_show_tip()

func _finish_tips() -> void:
	tip_panel.visible = false
	var cf := ConfigFile.new()
	cf.load("user://asahome_vc22.cfg")
	cf.set_value("tips", "done", true)
	cf.save("user://asahome_vc22.cfg")
	var p := get_parent()
	if p != null and p.has_method("greet_asa"):
		p.greet_asa()
	if _pending_presence_toast != "":
		toast(_pending_presence_toast)
		_pending_presence_toast = ""

