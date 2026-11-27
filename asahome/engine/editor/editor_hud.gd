## Screen-space touch controls for the furniture editor (CanvasLayer above the debug HUD).
## Big buttons for phones: Rotate / Store / Cancel / Place, an Arrange|Done toggle, + Add item, a status line
## and an optional inventory tray (only when the host sends edit.mode.inventory).
class_name FurnitureEditorHud
extends CanvasLayer

signal rotate_pressed()
signal confirm_pressed()
signal cancel_pressed()
signal remove_pressed()
signal toggle_pressed()
signal add_pressed()
signal inventory_picked(furniture_id: String)

const BTN_H := 96.0

var strings := EditorStrings.new()
var root: Control
var bar: HBoxContainer
var status: Label
var btn_rotate: Button
var btn_remove: Button
var btn_cancel: Button
var btn_confirm: Button
var btn_toggle: Button
var btn_add: Button
var tray_scroll: ScrollContainer
var tray: HBoxContainer
var bottom: VBoxContainer
var grid: GridContainer        # landscape: the 4 action buttons as 2x2 in the right column
var landscape := false

func _ready() -> void:
	layer = 11
	root = Control.new()
	root.name = "EditorHudRoot"
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(root)

	btn_toggle = _button("toggle", toggle_pressed)
	btn_toggle.set_anchors_preset(Control.PRESET_TOP_RIGHT)
	btn_toggle.position = Vector2(-236, 24)
	btn_toggle.size = Vector2(212, 80)
	root.add_child(btn_toggle)
	btn_add = _button("add", add_pressed)
	btn_add.set_anchors_preset(Control.PRESET_TOP_RIGHT)
	btn_add.position = Vector2(-236, 116)
	btn_add.size = Vector2(212, 80)
	root.add_child(btn_add)

	bottom = VBoxContainer.new()
	bottom.name = "Bottom"
	bottom.set_anchors_preset(Control.PRESET_BOTTOM_WIDE)
	bottom.offset_top = -(BTN_H + 40 + 120 + 48)
	bottom.offset_bottom = -24
	bottom.offset_left = 16
	bottom.offset_right = -16
	bottom.mouse_filter = Control.MOUSE_FILTER_IGNORE
	bottom.alignment = BoxContainer.ALIGNMENT_END
	root.add_child(bottom)

	tray_scroll = ScrollContainer.new()
	tray_scroll.custom_minimum_size = Vector2(0, 112)
	tray_scroll.vertical_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	tray = HBoxContainer.new()
	tray.add_theme_constant_override("separation", 10)
	tray_scroll.add_child(tray)
	bottom.add_child(tray_scroll)

	status = Label.new()
	status.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	status.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	# review r3: the same rounded plum pill as the room toasts, at the toast size
	status.name = "StatusPill"
	status.add_theme_font_size_override("font_size", ScreenLayout.type(16))
	status.add_theme_color_override("font_color", Color.WHITE)
	status.add_theme_stylebox_override("normal", RoomHud.toast_style())
	status.visible = false
	status.mouse_filter = Control.MOUSE_FILTER_IGNORE
	# review r3 UX: the tip pill sits top centre over the sky, not down on the garden fence
	root.add_child(status)

	bar = HBoxContainer.new()
	bar.add_theme_constant_override("separation", 12)
	bar.alignment = BoxContainer.ALIGNMENT_CENTER
	bar.mouse_filter = Control.MOUSE_FILTER_IGNORE
	btn_rotate = _button("rotate", rotate_pressed)
	btn_remove = _button("remove", remove_pressed)
	btn_cancel = _button("cancel", cancel_pressed)
	btn_confirm = _button("confirm", confirm_pressed)
	for b in [btn_rotate, btn_remove, btn_cancel, btn_confirm]:
		b.custom_minimum_size = Vector2(150, BTN_H)
		b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		b.size_flags_stretch_ratio = 1.0
		b.clip_text = true
		b.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		bar.add_child(b)
	_style(btn_confirm, Color(0.62, 0.86, 0.7))
	_style(btn_remove, Color(0.98, 0.8, 0.74))
	bottom.add_child(bar)
	grid = GridContainer.new()
	grid.columns = 2
	grid.add_theme_constant_override("h_separation", 10)
	grid.add_theme_constant_override("v_separation", 10)
	grid.mouse_filter = Control.MOUSE_FILTER_IGNORE
	grid.visible = false
	bottom.add_child(grid)
	apply_layout(ScreenLayout.make(get_viewport().get_visible_rect().size))

## Landscape: everything in the right column (toggle, + add, tray, status, 2x2 actions) so the
## controls never cover the room. Portrait: toggle/add top-right, bar + tray along the bottom.
var _layout: ScreenLayout = null
var _editing := false

## Review r3 UX: edit-mode buttons are thumb-sized (72 dp design, never under 48 dp).
static func edit_h() -> float:
	return ScreenLayout.touch(72.0)

func apply_layout(l: ScreenLayout) -> void:
	_layout = l
	var shown := bar.visible or grid.visible
	landscape = l.landscape
	var right_x := l.right_column_x()
	if landscape:
		var eh := edit_h()
		for b in [btn_toggle, btn_add]:
			b.set_anchors_preset(Control.PRESET_TOP_LEFT)
			b.size = Vector2(ScreenLayout.RIGHT_W, eh)
		btn_toggle.position = Vector2(right_x, l.top_y())
		btn_add.position = Vector2(right_x, l.top_y() + eh + 10.0)
		bottom.set_anchors_preset(Control.PRESET_TOP_LEFT)
		bottom.position = Vector2(right_x, l.top_y() + 2.0 * (eh + 10.0))
		bottom.size = Vector2(ScreenLayout.RIGHT_W, l.bottom_y() - bottom.position.y)
		bottom.alignment = BoxContainer.ALIGNMENT_END
		tray_scroll.custom_minimum_size = Vector2(ScreenLayout.RIGHT_W, 104)
		_move_actions(grid)
		for b in [btn_rotate, btn_remove, btn_cancel, btn_confirm]:
			b.custom_minimum_size = Vector2((ScreenLayout.RIGHT_W - 10) / 2.0, edit_h())
			b.add_theme_font_size_override("font_size", ScreenLayout.type(19))
	else:
		for b in [btn_toggle, btn_add]:
			b.set_anchors_preset(Control.PRESET_TOP_RIGHT)
			b.size = Vector2(212, 80)
		btn_toggle.position = Vector2(l.view.x - l.safe_rb.x - 236, l.safe_lt.y + 24)
		btn_add.position = Vector2(l.view.x - l.safe_rb.x - 236, l.safe_lt.y + 116)
		bottom.set_anchors_preset(Control.PRESET_BOTTOM_WIDE)
		bottom.offset_top = -(BTN_H + 40 + 120 + 48) - l.safe_rb.y
		bottom.offset_bottom = -24 - l.safe_rb.y
		bottom.offset_left = 16 + l.safe_lt.x
		bottom.offset_right = -16 - l.safe_rb.x
		tray_scroll.custom_minimum_size = Vector2(0, 112)
		_move_actions(bar)
		for b in [btn_rotate, btn_remove, btn_cancel, btn_confirm]:
			b.custom_minimum_size = Vector2(150, maxf(BTN_H, edit_h()))
			b.add_theme_font_size_override("font_size", ScreenLayout.type(19))
	grid.visible = landscape and shown
	bar.visible = shown and not landscape
	size_toggle()
	_place_status()

const STATUS_MAX_W := 640.0
func _place_status() -> void:
	if status == null or _layout == null:
		return
	var font := status.get_theme_font("font")
	var fs := status.get_theme_font_size("font_size")
	var tw := font.get_string_size(status.text, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x if font != null else status.text.length() * 10.0
	var w := minf(ceilf(tw) + 48.0, ScreenLayout.w(STATUS_MAX_W))
	# review r4: a pill sized from the text, never from a stale wrap height (the label's own
	# minimum height can lag a frame behind its width and stretched the pill down the screen)
	var one_line := ceilf(tw) + 48.0 <= ScreenLayout.w(STATUS_MAX_W)
	status.autowrap_mode = TextServer.AUTOWRAP_OFF if one_line else TextServer.AUTOWRAP_WORD_SMART
	var sb := status.get_theme_stylebox("normal")
	var pad_y := sb.get_minimum_size().y if sb != null else 16.0
	var line_h := font.get_height(fs) if font != null else fs * 1.3
	var lines := 1.0 if one_line else ceilf(tw / maxf(1.0, w - 48.0))
	status.custom_minimum_size = Vector2(w, 0)
	status.size = Vector2(w, ceilf(lines * line_h + pad_y))
	var l := _layout
	var right := l.right_column_x() - 12.0 if landscape else l.view.x - 16.0
	var x := clampf((l.view.x - status.size.x) * 0.5, 16.0, maxf(16.0, right - status.size.x))
	status.position = Vector2(x, l.top_y() + 4.0).floor()

## Review r2: outside edit mode "Sắp xếp" is a dock-size chip (it grows back while editing).
const CHIP_W := 150.0
func size_toggle() -> void:
	var l := _layout
	if l == null:
		return
	var full_w: float = ScreenLayout.RIGHT_W if landscape else 212.0
	var full_h: float = edit_h()
	var w := full_w if _editing else minf(full_w, ScreenLayout.w(CHIP_W))
	var h := full_h if _editing else ScreenLayout.touch(52)
	btn_toggle.size = Vector2(w, h)
	btn_toggle.add_theme_font_size_override("font_size", ScreenLayout.type(19))   # review r3 UX: type scale
	if landscape:
		btn_toggle.position = Vector2(l.right_column_x() + (full_w - w), l.top_y())
	else:
		btn_toggle.position = Vector2(l.view.x - l.safe_rb.x - 24 - w, l.safe_lt.y + 24)

func _move_actions(target: Container) -> void:
	for b in [btn_rotate, btn_remove, btn_cancel, btn_confirm]:
		if b.get_parent() != target:
			if b.get_parent() != null:
				b.get_parent().remove_child(b)
			target.add_child(b)

## Container currently holding the action buttons (bar in portrait, grid in landscape).
func actions_visible() -> bool:
	return grid.visible if landscape else bar.visible

func _button(key: String, sig: Signal) -> Button:
	var b := Button.new()
	b.name = "Btn_" + key
	b.text = strings.t(key)
	b.focus_mode = Control.FOCUS_NONE
	b.add_theme_font_size_override("font_size", ScreenLayout.type(19))
	b.pressed.connect(func(): sig.emit())
	_style(b, Color(0.97, 0.9, 0.96))
	return b

func _style(b: Button, c: Color) -> void:
	for st in ["normal", "hover", "pressed", "disabled"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = c if st != "pressed" else c.darkened(0.12)
		if st == "disabled":
			sb.bg_color = Color(c, 0.45)
		sb.set_corner_radius_all(22)
		sb.border_color = Color(0.55, 0.42, 0.62, 0.7)
		sb.set_border_width_all(2)
		b.add_theme_stylebox_override(st, sb)
	b.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	b.add_theme_color_override("font_disabled_color", Color(0.3, 0.2, 0.36, 0.4))

func set_locale(locale: String) -> void:
	strings.set_locale(locale)

## True when a viewport point lies on a visible, interactive HUD control (editor ignores room input there).
func blocks(viewport_pos: Vector2) -> bool:
	if not visible:
		return false
	for b in [btn_rotate, btn_remove, btn_cancel, btn_confirm, btn_toggle, btn_add]:
		if b.is_visible_in_tree() and b.get_global_rect().has_point(viewport_pos):
			return true
	if landscape and bottom.get_global_rect().has_point(viewport_pos) and (tray_scroll.visible or grid.visible):
		return true  # the whole right column belongs to the editor in landscape
	return tray_scroll.is_visible_in_tree() and tray_scroll.get_global_rect().has_point(viewport_pos)

func refresh(s: FurnitureEditorSession, names: Callable) -> void:
	btn_toggle.text = strings.t("done" if s.enabled else "edit")
	if s.enabled != _editing:
		_editing = s.enabled
		size_toggle()
	btn_add.visible = s.enabled
	var g := s.has_ghost()
	bar.visible = s.enabled and g and not landscape
	grid.visible = s.enabled and g and landscape
	btn_rotate.disabled = not s.can_rotate()
	btn_confirm.disabled = not s.can_confirm()
	btn_cancel.disabled = s.is_pending()
	btn_remove.visible = g and s.ghost["mode"] == FurnitureEditorSession.MODE_MOVE
	btn_remove.disabled = not s.can_remove()
	if g and s.ghost["mode"] == FurnitureEditorSession.MODE_MOVE:
		btn_confirm.text = strings.t("move_confirm")
		var n := s.children_of(str(s.ghost["placementId"])).size()
		btn_remove.text = strings.t("remove") if n == 0 else strings.t("remove_with_children") % n
	else:
		btn_confirm.text = strings.t("confirm")
	status.text = status_text(s)
	status.visible = status.text != ""
	_place_status()
	tray_scroll.visible = s.enabled and s.has_inventory and not g
	if tray_scroll.visible:
		_fill_tray(s, names)

func status_text(s: FurnitureEditorSession) -> String:
	if not s.enabled:
		return ""
	if s.is_pending():
		return strings.t("saving")
	if not s.last_reject.is_empty():
		return strings.reason_text(str(s.last_reject["reason"]), str(s.last_reject.get("detail", "")))
	if not s.has_ghost():
		if s.last_success != "":
			return strings.t({"place": "placed", "move": "moved", "remove": "removed"}.get(s.last_success, "placed"))
		return strings.t("hint_edit")
	var v := s.validation
	if not bool(v.get("ok", false)):
		return strings.reason_text(str(v.get("reason", "")), str(v.get("detail", "")))
	if bool(v.get("unchanged", false)):
		return strings.t("unchanged")
	if not (v.get("warnings", []) as Array).is_empty():
		return strings.t("blocks_path")
	return strings.t("ok_here")

func _fill_tray(s: FurnitureEditorSession, names: Callable) -> void:
	var want := []
	for fid in s.inventory:
		want.append(str(fid))
	var have := []
	for c in tray.get_children():
		have.append(str(c.get_meta("fid", "")))
	if want == have:
		for c in tray.get_children():
			var fid := str(c.get_meta("fid"))
			c.text = "%s ×%d" % [names.call(fid), int(s.inventory[fid])]
			c.disabled = int(s.inventory[fid]) <= 0
		return
	for c in tray.get_children():
		tray.remove_child(c)
		c.queue_free()
	for fid in want:
		var b := Button.new()
		b.set_meta("fid", fid)
		b.focus_mode = Control.FOCUS_NONE
		b.custom_minimum_size = Vector2(170, 100)
		b.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		b.add_theme_font_size_override("font_size", ScreenLayout.type(16))
		_style(b, Color(1, 0.95, 0.9))
		b.text = "%s ×%d" % [names.call(fid), int(s.inventory[fid])]
		b.disabled = int(s.inventory[fid]) <= 0
		b.pressed.connect(func(): inventory_picked.emit(fid))
		tray.add_child(b)
