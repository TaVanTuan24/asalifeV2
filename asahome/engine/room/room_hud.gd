## Always-on in-room controls (Wave 3 device feedback): back to AsaLife, shop, inventory, coin balance,
## and a small FPS label in debug builds. Navigation is an `event.ui` request; Kotlin owns all screens.
class_name RoomHud
extends CanvasLayer

signal back_pressed()
signal shop_pressed()
signal inventory_pressed()
signal outfit_pressed()   # app-debug only (vc21): preview DEFAULT/PAJAMA/OFFICE on demand
signal coins_pressed()    # app-debug only (vc21): request Kotlin DEBUG_GRANT_COINS

const VI := {"back": "‹ Về", "shop": "Cửa hàng", "inventory": "Kho đồ", "coins": "Số dư: %s xu", "outfit": "Đổi đồ (debug)", "grant": "+500 xu (debug)"}
const EN := {"back": "‹ Back", "shop": "Shop", "inventory": "Inventory", "coins": "Balance: %s coins", "outfit": "Outfit (debug)", "grant": "+500 coins (debug)"}

var root: Control
var row: BoxContainer
var btn_back: Button
var btn_shop: Button
var btn_inventory: Button
var coins_label: Label
var fps_label: Label
var btn_outfit: Button   # debug-only outfit toggle (not persisted; Kotlin sets the real outfit)
var btn_coins: Button    # debug-only +coins cheat
var _texts := VI
var _coins := -1
var app_debug := false  # from host.hello appDebug (BuildConfig.DEBUG); OS.is_debug_build() is false in a release Godot pack even inside an app debug APK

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
	coins_label = _label(28)
	coins_label.name = "Coins"
	coins_label.position = Vector2(24, 116)
	root.add_child(coins_label)
	fps_label = _label(20)
	fps_label.name = "Fps"
	fps_label.position = Vector2(24, 160)
	fps_label.visible = debug_enabled()
	fps_label.text = "FPS –"
	root.add_child(fps_label)
	btn_outfit = _button("outfit", outfit_pressed, 200)
	btn_outfit.add_theme_font_size_override("font_size", 22)
	btn_outfit.visible = debug_enabled()
	root.add_child(btn_outfit)
	btn_coins = _button("grant", coins_pressed, 200)
	btn_coins.add_theme_font_size_override("font_size", 22)
	btn_coins.visible = debug_enabled()
	root.add_child(btn_coins)
	_refresh_texts()
	apply_layout(ScreenLayout.make(get_viewport().get_visible_rect().size))

## Landscape: one column at the left (buttons stacked, then balance and FPS). Portrait: top row.
func apply_layout(l: ScreenLayout) -> void:
	var widths := {btn_back: 118.0, btn_shop: 160.0, btn_inventory: 150.0}
	row.vertical = l.landscape
	for b in [btn_back, btn_shop, btn_inventory]:
		b.custom_minimum_size = Vector2(ScreenLayout.LEFT_W, 72) if l.landscape else Vector2(widths[b], 80)
	row.position = Vector2(l.left_column_x(), l.top_y())
	row.reset_size()
	var below := l.top_y() + (3 * 72 + 2 * 10 + 14 if l.landscape else 80 + 12)
	coins_label.position = Vector2(l.left_column_x() + 8, below)
	fps_label.position = Vector2(l.left_column_x() + 8, below + 44)
	btn_outfit.custom_minimum_size = Vector2(ScreenLayout.LEFT_W if l.landscape else 200.0, 60)
	btn_outfit.position = Vector2(l.left_column_x(), below + 80)
	btn_outfit.reset_size()
	btn_coins.custom_minimum_size = Vector2(ScreenLayout.LEFT_W if l.landscape else 220.0, 60)
	btn_coins.position = Vector2(l.left_column_x(), below + 148)
	btn_coins.reset_size()

func set_locale(locale: String) -> void:
	_texts = EN if locale.begins_with("en") else VI
	_refresh_texts()

func set_coins(v: int) -> void:
	_coins = v
	coins_label.visible = v >= 0
	coins_label.text = _texts["coins"] % _group(v)

func set_fps(fps: int, draw_calls: int) -> void:
	if fps_label.visible:
		fps_label.text = "FPS %d · draw %d" % [fps, draw_calls]

func blocks(viewport_pos: Vector2) -> bool:
	for b in [btn_back, btn_shop, btn_inventory, btn_outfit, btn_coins]:
		if b.is_visible_in_tree() and b.get_global_rect().has_point(viewport_pos):
			return true
	return false


## Visible in the Godot editor (OS.is_debug_build) or when Kotlin says the app is a debug build.
func debug_enabled() -> bool:
	return app_debug or OS.is_debug_build()

func set_app_debug(on: bool) -> void:
	app_debug = on
	var vis := debug_enabled()
	fps_label.visible = vis
	btn_outfit.visible = vis
	btn_coins.visible = vis

func _refresh_texts() -> void:
	btn_back.text = _texts["back"]
	btn_shop.text = _texts["shop"]
	btn_inventory.text = _texts["inventory"]
	btn_outfit.text = _texts["outfit"]
	btn_coins.text = _texts["grant"]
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
	b.pressed.connect(func(): sig.emit())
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
