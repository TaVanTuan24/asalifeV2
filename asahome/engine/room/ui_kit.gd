## Round F UX: one style kit for every runtime-built control (cream + pink + plum), plus the
## press-state juice and an audit used by the tests and the capture check:
##  - primary buttons: filled pink, plum text; secondary: outlined cream, plum text, 2 px border;
##    grey only when disabled;
##  - LineEdit: cream fill, pink border, plum text, deeper pink focus border, >= 48 dp tall;
##  - every control >= 48 dp hit area, every text >= 12 sp.
class_name UiKit
extends RefCounted

const PLUM := Color(0.3, 0.2, 0.36)
const CREAM := Color(1.0, 0.97, 0.92)
const PINK := Color(1.0, 0.86, 0.9)
const PINK_PRESSED := Color(0.96, 0.76, 0.84)
const PINK_BORDER := Color(0.9, 0.62, 0.72)
const PINK_FOCUS := Color(0.86, 0.4, 0.58)
const GREY := Color(0.93, 0.92, 0.93)
## Review round J minor: ONE colour for a selected chip / tab (shop filters, album tabs, styles)
const CHIP_ON := Color(0.93, 0.48, 0.62)
const CHIP_ON_PRESSED := Color(0.84, 0.38, 0.54)
const CHIP_ON_BORDER := Color(0.62, 0.26, 0.42)
const GREY_INK := Color(0.3, 0.2, 0.36, 0.45)
const MIN_SP := 12.0
const HIT_DP := 48.0

static func _box(bg: Color, border: Color, bw: int, radius: int) -> StyleBoxFlat:
	var sb := StyleBoxFlat.new()
	sb.bg_color = bg
	sb.border_color = border
	sb.set_border_width_all(bw)
	sb.set_corner_radius_all(radius)
	sb.content_margin_left = 14
	sb.content_margin_right = 14
	sb.content_margin_top = 6
	sb.content_margin_bottom = 6
	return sb

static func _inks(b: Button, ink: Color) -> void:
	for k in ["font_color", "font_hover_color", "font_pressed_color", "font_focus_color", "font_hover_pressed_color"]:
		b.add_theme_color_override(k, ink)
	b.add_theme_color_override("font_disabled_color", GREY_INK)

static func style_primary(b: Button, radius := 20) -> Button:
	_inks(b, PLUM)
	b.add_theme_stylebox_override("normal", _box(PINK, PINK_BORDER, 2, radius))
	b.add_theme_stylebox_override("hover", _box(PINK, PINK_FOCUS, 2, radius))
	b.add_theme_stylebox_override("pressed", _box(PINK_PRESSED, PINK_FOCUS, 2, radius))
	b.add_theme_stylebox_override("hover_pressed", _box(PINK_PRESSED, PINK_FOCUS, 2, radius))
	b.add_theme_stylebox_override("focus", StyleBoxEmpty.new())
	b.add_theme_stylebox_override("disabled", _box(GREY, Color(0.82, 0.8, 0.82), 2, radius))
	b.set_meta("ui_kit", "primary")
	return b

## Outlined cream, plum text, 2 px border ("Để sau", "Thôi", "Đóng").
static func style_secondary(b: Button, radius := 20) -> Button:
	_inks(b, PLUM)
	b.add_theme_stylebox_override("normal", _box(CREAM, PLUM, 2, radius))
	b.add_theme_stylebox_override("hover", _box(CREAM, PINK_FOCUS, 2, radius))
	b.add_theme_stylebox_override("pressed", _box(PINK, PLUM, 2, radius))
	b.add_theme_stylebox_override("hover_pressed", _box(PINK, PLUM, 2, radius))
	b.add_theme_stylebox_override("focus", StyleBoxEmpty.new())
	b.add_theme_stylebox_override("disabled", _box(GREY, Color(0.82, 0.8, 0.82), 2, radius))
	b.set_meta("ui_kit", "secondary")
	return b

static func style_line_edit(e: LineEdit, font_px := 18) -> LineEdit:
	var n := _box(CREAM, PINK_BORDER, 2, 14)
	var f := _box(CREAM, PINK_FOCUS, 3, 14)
	for sb in [n, f]:
		sb.content_margin_left = 40   # room for the pencil icon
	e.add_theme_stylebox_override("normal", n)
	e.add_theme_stylebox_override("focus", f)
	e.add_theme_stylebox_override("read_only", n)
	e.add_theme_color_override("font_color", PLUM)
	e.add_theme_color_override("font_placeholder_color", Color(PLUM, 0.55))
	e.add_theme_color_override("caret_color", PINK_FOCUS)
	e.add_theme_color_override("selection_color", Color(PINK_FOCUS, 0.3))
	e.add_theme_font_size_override("font_size", ScreenLayout.type(font_px))
	e.custom_minimum_size.y = maxf(e.custom_minimum_size.y, ScreenLayout.touch(52))
	var pen := Label.new()
	pen.name = "Pencil"
	pen.text = "✎"
	pen.mouse_filter = Control.MOUSE_FILTER_IGNORE
	pen.add_theme_color_override("font_color", PINK_FOCUS)
	pen.add_theme_font_size_override("font_size", ScreenLayout.type(19))
	pen.set_anchors_and_offsets_preset(Control.PRESET_CENTER_LEFT)
	pen.position.x = 12
	e.add_child(pen)
	e.set_meta("ui_kit", "line_edit")
	return e

## A caption above a field ("Đặt tên"), then the field.
static func captioned(caption: String, field: Control) -> VBoxContainer:
	var v := VBoxContainer.new()
	v.add_theme_constant_override("separation", 4)
	var l := Label.new()
	l.name = "Caption"
	l.text = caption
	l.add_theme_font_size_override("font_size", ScreenLayout.caption())
	l.add_theme_color_override("font_color", PLUM)
	v.add_child(l)
	v.add_child(field)
	return v

## Press state on every button: a quick squash on press, a spring back on release.
static func add_press(b: BaseButton) -> void:
	if b.has_meta("press_juice"):
		return
	b.set_meta("press_juice", true)
	var squash := func(down: bool) -> void:
		if not is_instance_valid(b) or not b.is_inside_tree():
			return
		b.pivot_offset = b.size * 0.5
		var tw := b.create_tween()
		tw.tween_property(b, "scale", Vector2(0.94, 0.94) if down else Vector2.ONE, 0.07 if down else 0.16) \
			.set_trans(Tween.TRANS_BACK if not down else Tween.TRANS_QUAD).set_ease(Tween.EASE_OUT)
	b.button_down.connect(squash.bind(true))
	b.button_up.connect(squash.bind(false))

## Minimum text size in canvas px for this screen (12 sp).
static func min_font_px() -> float:
	return floorf(MIN_SP * maxf(ScreenLayout.canvas_per_dp(), 1.0))

static func hit_px() -> float:
	return ScreenLayout.dp(HIT_DP) - 0.5

## The control's hit area: its rect grown by any "hit_pad" meta (an invisible margin).
static func hit_rect(c: Control) -> Rect2:
	var r := c.get_global_rect()
	if c.has_meta("hit_pad"):
		r = r.grow(float(c.get_meta("hit_pad")))
	return r

## Audit every visible control under [root]; returns a list of "problem" strings.
static func audit(root: Node, check_style := true) -> Array:
	var out: Array = []
	_audit(root, out, check_style)
	return out

static func _audit(n: Node, out: Array, check_style: bool) -> void:
	if n is CanvasItem and not (n as CanvasItem).visible:
		return
	if n is Control and (n as Control).is_visible_in_tree():
		var c := n as Control
		var path := (str(c.get_parent().name) + "/" if c.get_parent() != null else "") + str(c.name)
		if c is BaseButton or c is LineEdit:
			var hr := hit_rect(c)
			if (c is BaseButton and not (c as BaseButton).disabled) or c is LineEdit:
				if minf(hr.size.x, hr.size.y) < hit_px():
					out.append("hit %s '%s' %s" % [path, str(c.get("text")), str(hr.size)])
		if check_style:
			if c is Button and not c.has_theme_stylebox_override("normal") and not (c as Button).flat:
				out.append("style %s: default Button" % path)
			if c is Button and c.has_theme_stylebox_override("normal") and not c.has_theme_stylebox_override("pressed"):
				out.append("press %s: no pressed state" % path)
			if c is LineEdit and not c.has_theme_stylebox_override("focus"):
				out.append("style %s: default LineEdit" % path)
		if c is Label or c is Button or c is LineEdit:
			var txt := str(c.get("text"))
			if txt.strip_edges() != "":
				var fs := c.get_theme_font_size("font_size")
				if fs < min_font_px():
					out.append("text %s: %d px < 12 sp" % [path, fs])
	for ch in n.get_children():
		_audit(ch, out, check_style)

## Round I TECH 2: free [n] after [secs] with a tween bound to [n] itself, so nothing fires (and no
## lambda capture is reported freed) when the node or its owner goes away first.
static func free_later(n: Node, secs: float) -> void:
	if n == null or not is_instance_valid(n):
		return
	if not n.is_inside_tree():
		n.queue_free()
		return
	var tw := n.create_tween()
	tw.tween_interval(secs)
	tw.tween_callback(n.queue_free)

## Review round K: balanced wrapping. Text wider than [width] for [ctl]'s font is split into lines
## of similar width at word boundaries (no line holds a single word); [ctl] gets autowrap off for
## that text when the balanced lines fit, else word-smart autowrap as before.
static func balanced(text: String, ctl: Control, width: float) -> String:
	var font: Font = ctl.get_theme_font("font")
	var fs := ctl.get_theme_font_size("font_size")
	if font == null or text == "" or width <= 0.0:
		return text
	if ctl is Label:
		(ctl as Label).autowrap_mode = TextServer.AUTOWRAP_OFF
	var full := font.get_string_size(text, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x
	if full <= width:
		return text
	var words := text.split(" ", false)
	if words.size() < 4:
		if ctl is Label:
			(ctl as Label).autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		return text
	var n := int(ceil(full / width))
	while n <= 4:
		var out := _split_even(words, font, fs, n)
		var ok := true
		for line in out:
			if font.get_string_size(line, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x > width or line.split(" ", false).size() < 2:
				ok = false
		if ok:
			return "\n".join(out)
		n += 1
	if ctl is Label:
		(ctl as Label).autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	return text

## [words] into [n] lines whose widths are as even as a greedy cut by the running target allows.
static func _split_even(words: PackedStringArray, font: Font, fs: int, n: int) -> PackedStringArray:
	var total := font.get_string_size(" ".join(words), HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x
	var out := PackedStringArray()
	var cur := ""
	var done := 0.0
	for i in words.size():
		var cand := words[i] if cur == "" else cur + " " + words[i]
		var target := total * float(out.size() + 1) / float(n)
		var w_c := done + font.get_string_size(cand, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x
		if cur != "" and out.size() < n - 1 and w_c > target + font.get_string_size(words[i], HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x * 0.5:
			out.append(cur)
			done += font.get_string_size(cur + " ", HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x
			cur = words[i]
		else:
			cur = cand
	if cur != "":
		out.append(cur)
	return out
