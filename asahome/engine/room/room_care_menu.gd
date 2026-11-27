## Wave 2 (home review t282): tapping Asa opens a small care menu next to her: Pha trà, Nấu ăn,
## Ôm gấu, Đọc sách, Ngồi cùng. Kotlin owns cooldowns, bond points and tasks (HomeLife.care);
## the engine only plays the approved poses. A cooldown never costs anything: the button shows
## "lát nữa" and Asa answers kindly. Closes by itself after a few seconds or on any choice.
class_name RoomCareMenu
extends CanvasLayer

const AUTO_CLOSE_S := 7.0
## Review r2: rounded, friendly times ("khoảng 1 tiếng nữa") and a 3+2 grid beside Asa.
const T_VI := {"title": "Chăm sóc Asa", "later": "Lát nữa", "missing": "Cần thêm đồ", "close": "Đóng", "mins": "khoảng %d phút nữa", "hour": "khoảng 1 tiếng nữa",
	"hours": "khoảng %d tiếng nữa", "soon": "sắp xong rồi"}
const T_EN := {"title": "Care for Asa", "later": "Later", "missing": "Needs furniture", "close": "Close", "mins": "about %d min", "hour": "about an hour",
	"hours": "about %d hours", "soon": "almost ready"}
const COLUMNS := 3
const DIM_ALPHA := 0.8
## Review fix: say what is missing, so the user knows what to place (the generic text stays as fallback).
const NEED_VI := {"tea": "Chưa pha được lúc này", "cook": "Cần bếp hoặc kệ bếp", "teddy": "Cần gấu bông", "read": "Cần kệ sách", "sit": "Cần ghế hoặc sofa"}
const NEED_EN := {"tea": "Not right now", "cook": "Needs a stove or counter", "teddy": "Needs a teddy", "read": "Needs a bookshelf", "sit": "Needs a chair or sofa"}
## Review r3: code-drawn HudIcon per choice (no emoji); a lock replaces it when furniture is missing.
const ICONS := {"tea": "tea", "cook": "pot", "teddy": "teddy", "read": "book", "sit": "cushion"}
static func icon_px() -> float:
	return ScreenLayout.dp(24.0)   # review r3 UX: 24 dp icons

var main
var english := false
var panel: PanelContainer
var title_label: Label
var btn_x: Button
var row: VBoxContainer             # review r3: rows of up to 3 equal-width buttons, centred (no empty cell)
var tail: Control
var buttons := {}                  # kind -> Button
var opened := 0
var chosen: Array = []             # kinds chosen (tests)
var _t := 0.0
var _pending := ""

func setup(p_main) -> void:
	main = p_main

func _ready() -> void:
	layer = 17
	panel = PanelContainer.new()
	panel.name = "CarePanel"
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1.0, 0.98, 0.96, 0.97)
	sb.border_color = Color(0.9, 0.7, 0.78)
	sb.set_border_width_all(2)
	sb.set_corner_radius_all(22)
	sb.content_margin_left = 12
	sb.content_margin_right = 12
	sb.content_margin_top = 10
	sb.content_margin_bottom = 10
	panel.add_theme_stylebox_override("panel", sb)
	# review r3 UX: a titled sheet above the dock (title, close control, rows of choices)
	var col := VBoxContainer.new()
	col.name = "CareCol"
	col.add_theme_constant_override("separation", 8)
	panel.add_child(col)
	var head := HBoxContainer.new()
	head.name = "CareHead"
	col.add_child(head)
	title_label = Label.new()
	title_label.name = "CareTitle"
	title_label.add_theme_font_size_override("font_size", ScreenLayout.type(19))
	title_label.add_theme_color_override("font_color", RoomHud.INK)
	title_label.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	title_label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	head.add_child(title_label)
	btn_x = Button.new()
	btn_x.name = "CareClose"
	btn_x.flat = true
	btn_x.focus_mode = Control.FOCUS_NONE
	btn_x.text = "✕"
	btn_x.add_theme_font_size_override("font_size", ScreenLayout.type(19))
	btn_x.add_theme_color_override("font_color", RoomHud.INK)
	btn_x.pressed.connect(close)
	head.add_child(btn_x)
	row = VBoxContainer.new()
	row.name = "CareGrid"
	row.add_theme_constant_override("separation", 8)
	col.add_child(row)
	panel.visible = false
	add_child(panel)
	tail = Control.new()
	tail.name = "CareTail"
	tail.size = Vector2(24, 14)
	tail.visible = false
	tail.draw.connect(func(): tail.draw_colored_polygon(PackedVector2Array([Vector2(0, 0), Vector2(24, 0), Vector2(12, 13)]), Color(1.0, 0.98, 0.96, 0.97)))
	add_child(tail)

func is_open() -> bool:
	return panel != null and panel.visible

func _ctl():
	return main.asa_controller() if main != null and main.has_method("asa_controller") else null

func _life() -> HomeLife:
	return main.home_life if main != null else null

func open() -> bool:
	var ctl = _ctl()
	if ctl == null or ctl.edit_mode or ctl.away:
		return false
	if main.room_companion != null and (main.room_companion.is_open() or main.room_companion.mood_is_bubble()):
		return false
	want_cols = COLUMNS
	if main != null and main.room_hud != null:
		main.room_hud.hide_tier()   # the menu is the next choice: the last result steps aside
	_build()
	panel.visible = true
	_t = AUTO_CLOSE_S
	opened += 1
	_place()
	return true

func close() -> void:
	if panel != null:
		panel.visible = false
	if tail != null:
		tail.visible = false

static func fmt_left(s: float, en := false) -> String:
	var t: Dictionary = T_EN if en else T_VI
	if s <= 60.0:
		return t["soon"]
	var m := int(ceil(s / 60.0))
	if m < 50:
		# 5-minute steps under an hour (at least 5)
		return t["mins"] % maxi(5, int(round(m / 5.0)) * 5)
	var h := int(round(m / 60.0))
	return t["hour"] if h <= 1 else t["hours"] % h

func _fmt_left(s: float) -> String:
	return fmt_left(s, english)

func _build() -> void:
	for c in row.get_children():
		row.remove_child(c)
		c.queue_free()
	buttons.clear()
	order.clear()
	var t: Dictionary = T_EN if english else T_VI
	title_label.text = t["title"]
	var tm: float = main.room_hud.touch_min if main != null and main.room_hud != null else 48.0
	btn_x.custom_minimum_size = Vector2(tm, tm)
	var life := _life()
	var ctl = _ctl()
	var touch: float = main.room_hud.touch_min if main != null and main.room_hud != null else 48.0
	# Review fix: ready choices first, then "later", then the ones that need furniture.
	var rows: Array = (life.care_rows() if life != null else []).duplicate()
	var rank := func(r) -> int:
		var k := str(r.get("id", ""))
		if ctl != null and ctl.care_block(k) == "missing":
			return 2
		return 1 if life.cooldown_left(k) > 0.0 else 0
	var ordered: Array = []
	for want in [0, 1, 2]:
		for r in rows:
			if rank.call(r) == want:
				ordered.append(r)
	for r in ordered:
		var kind := str(r.get("id", ""))
		var b := Button.new()
		b.name = "Care_" + kind
		var label := str(r.get("nameEn" if english else "name", kind))
		var left := life.cooldown_left(kind) if life != null else 0.0
		var block: String = ctl.care_block(kind) if ctl != null else "busy"
		if block == "missing":
			label = label + "\n" + str((NEED_EN if english else NEED_VI).get(kind, t["missing"]))
		elif left > 0.0:
			label = label + "\n" + _fmt_left(left)
		b.text = label
		b.alignment = HORIZONTAL_ALIGNMENT_LEFT
		var ic := HudIcon.make("lock" if block == "missing" else str(ICONS.get(kind, "heart")), icon_px())
		ic.name = "Icon"
		ic.dim = block != "" or left > 0.0
		b.add_child(ic)
		b.resized.connect(func(): ic.position = Vector2(10, (b.size.y - ic.size.y) * 0.5))
		b.custom_minimum_size = Vector2(maxf(ScreenLayout.w(128.0), touch * 2.0), maxf(touch, ScreenLayout.touch(56)))
		b.add_theme_font_size_override("font_size", ScreenLayout.type(16))
		var ink := RoomHud.INK if block == "" and left <= 0.0 else Color(RoomHud.INK, DIM_ALPHA)
		for fc in ["font_color", "font_hover_color", "font_pressed_color"]:
			b.add_theme_color_override(fc, ink)
		b.focus_mode = Control.FOCUS_NONE
		for st in ["normal", "hover", "pressed"]:
			var s2 := StyleBoxFlat.new()
			s2.bg_color = Color(1, 0.9, 0.93) if block == "" and left <= 0.0 else Color(0.96, 0.94, 0.94)
			s2.border_color = Color(0.9, 0.65, 0.74)
			s2.set_border_width_all(1)
			s2.set_corner_radius_all(18)
			s2.content_margin_left = 16 + icon_px()
			s2.content_margin_right = 10
			b.add_theme_stylebox_override(st, s2)
		b.pressed.connect(choose.bind(kind))
		buttons[kind] = b
		order.append(kind)
	# round G (art p8_v3): "Khen Asa", engine-only (no cooldown): she gets shy
	var cb := Button.new()
	cb.name = "Care_compliment"
	cb.text = "Khen Asa" if not english else "Compliment Asa"
	cb.focus_mode = Control.FOCUS_NONE
	cb.alignment = HORIZONTAL_ALIGNMENT_LEFT
	var cic := HudIcon.make("heart", icon_px())
	cic.name = "Icon"
	cb.add_child(cic)
	cb.resized.connect(func(): cic.position = Vector2(10, (cb.size.y - cic.size.y) * 0.5))
	cb.custom_minimum_size = Vector2(maxf(ScreenLayout.w(128.0), touch * 2.0), maxf(touch, ScreenLayout.touch(56)))
	cb.add_theme_font_size_override("font_size", ScreenLayout.type(16))
	for fc in ["font_color", "font_hover_color", "font_pressed_color"]:
		cb.add_theme_color_override(fc, RoomHud.INK)
	for st in ["normal", "hover", "pressed"]:
		var s3 := StyleBoxFlat.new()
		s3.bg_color = Color(1, 0.95, 0.97)
		s3.border_color = Color(0.93, 0.55, 0.7)
		s3.set_border_width_all(1)
		s3.set_corner_radius_all(18)
		s3.content_margin_left = 16 + icon_px()
		s3.content_margin_right = 10
		cb.add_theme_stylebox_override(st, s3)
	cb.pressed.connect(compliment)
	if compliment_row != null and is_instance_valid(compliment_row):
		compliment_row.get_parent().remove_child(compliment_row)
		compliment_row.queue_free()
		compliment_row = null
	compliment_btn = cb
	# round H UX 6: an even grid: the care buttons + "Khen Asa" in rows of 3 (6 = 3 + 3), every
	# cell as wide and as tall as the biggest one
	var cells: Array = []
	for k in order:
		cells.append(buttons[k])
	cells.append(cb)
	var cols := want_cols if cells.size() % want_cols == 0 else (COLUMNS if cells.size() % COLUMNS == 0 else 2)
	if cells.size() == 4:
		cols = 2
	var line: HBoxContainer = null
	for i in cells.size():
		if i % cols == 0:
			line = HBoxContainer.new()
			line.name = "CareRow%d" % (i / cols)
			line.alignment = BoxContainer.ALIGNMENT_CENTER
			line.add_theme_constant_override("separation", 8)
			row.add_child(line)
		line.add_child(cells[i])
	var bw := 0.0
	var bh := 0.0
	for b in cells:
		var m: Vector2 = (b as Button).get_combined_minimum_size()
		bw = maxf(bw, m.x)
		bh = maxf(bh, m.y)
	for b in cells:
		(b as Button).custom_minimum_size = Vector2(bw, bh)
	grid_cols = cols

var grid_cols := 3                 # tests
var want_cols := 3                 # round H: 2 when 3 across cannot clear Asa / the guest
var compliment_btn: Button = null
var compliment_row: HBoxContainer = null
func compliment() -> void:
	chosen.append("compliment")
	close()
	var ctl = _ctl()
	if ctl != null and ctl.has_method("compliment"):
		ctl.compliment()

## Review r3: the button order (ready, later, missing) for tests and previews.
var order: Array = []
func ordered_kinds() -> Array:
	return order.duplicate()

## A choice: missing furniture or cooldown answer kindly; otherwise Kotlin decides.
## `proposed`: Asa offered it herself (Kotlin lets it skip the cooldown, twice a day).
func choose(kind: String, proposed := false) -> void:
	chosen.append(kind)
	var ctl = _ctl()
	var life := _life()
	close()
	if ctl == null or life == null:
		return
	if ctl.care_block(kind) == "missing":
		ctl.say_pool("care_missing")
		return
	if life.cooldown_left(kind) > 0.0 and not proposed:
		suggest_other(kind)
		return
	# review r4: a proposal skips a cooldown only while proposals are left today; check BEFORE the
	# moment starts, so nobody plays a whole moment for a "no"
	if life.cooldown_left(kind) > 0.0 and proposed and life.proposals_left() <= 0:
		suggest_other(kind)
		return
	_pending = kind
	# Review r3: tea / cook / read play their touch moment first; CARE goes out when it ends.
	if main != null and main.room_r2 != null and main.room_r2.begin_micro(kind, proposed):
		ctl.do_care(kind)
		return
	life.care(kind, proposed)

## Review r2: on a cooldown Asa offers one she can do now (Kotlin's `suggest` wins when given).
func ready_other(kind: String) -> String:
	var ctl = _ctl()
	var life := _life()
	if life == null:
		return ""
	for r in life.care_rows():
		var k := str(r.get("id", ""))
		if k != kind and life.cooldown_left(k) <= 0.0 and (ctl == null or ctl.care_block(k) == ""):
			return k
	return ""

var suggested: Array = []          # tests

func suggest_other(kind: String, hint := "") -> void:
	var ctl = _ctl()
	if ctl == null:
		return
	var other := hint if hint != "" else ready_other(kind)
	if other == "" or ctl.speech == null:
		ctl.say_pool("care_wait")
		return
	suggested.append(other)
	var t: Dictionary = RoomR2.T_EN if english else RoomR2.T_VI
	ctl.speech.say(t["suggest"] % str((t["care_verb"] as Dictionary).get(other, other)), ctl.asa)
	if main != null and main.home_sfx != null:
		main.home_sfx.play("speech")

## HomeLife.result: play the pose when accepted, a kind line when not.
func on_result(r: Dictionary) -> void:
	var kind := str(r.get("care", ""))
	if kind == "" or kind != _pending:
		return
	_pending = ""
	var ctl = _ctl()
	if ctl == null:
		return
	if main.room_r2 != null and main.room_r2.on_care_answer(kind, r):
		# review r4: on_care_answer already said care_wait for a rejected moment (io or cooldown)
		if not bool(r.get("accepted", false)):
			if ctl.asa != null and ctl.asa.mode == AsaCharacter.Mode.POSE:
				ctl.asa.stop()
		return
	if bool(r.get("accepted", false)):
		ctl.do_care(kind)
		if main.room_r2 != null:
			main.room_r2.start_care(kind, r)
	elif str(r.get("reason", "")) == "cooldown":
		suggest_other(kind, str(r.get("suggest", "")))
	else:
		ctl.say_pool("care_wait")

func _process(delta: float) -> void:
	if not is_open():
		return
	_t -= delta
	if _t <= 0.0:
		close()
		return
	_place()

func _place() -> void:
	var vs: Vector2 = main.layout.view if main != null and main.layout != null else Vector2(1280, 720)
	panel.reset_size()
	var sz := panel.get_combined_minimum_size()
	sz.x = minf(sz.x, vs.x - 32.0)
	panel.size = sz
	var hud = main.room_hud if main != null else null
	# review r3 UX: anchored above the dock, right-aligned, tail down to Chăm sóc (thumb reach)
	var pos := Vector2((vs.x - sz.x) * 0.5, vs.y - sz.y - 140.0)
	var care_c := Vector2(-1, -1)
	if hud != null and hud.dock != null and hud.dock.is_visible_in_tree():
		var d: Rect2 = hud.dock_rect()
		# review r4: above the chevron tab too (it sits on the dock's top edge), so a taller dock
		# at a bigger cpd never pushes the sheet sideways away from Chăm sóc
		var top_y := d.position.y
		if hud.btn_collapse != null and hud.btn_collapse.is_visible_in_tree():
			top_y = minf(top_y, hud.btn_collapse.get_global_rect().position.y)
		pos = Vector2(d.end.x - sz.x, top_y - sz.y - 12.0)
		if hud.btn_care != null and hud.btn_care.is_visible_in_tree():
			var cr: Rect2 = hud.btn_care.get_global_rect()
			care_c = Vector2(cr.get_center().x, cr.position.y)
	var top := 16.0
	if hud != null:
		top = maxf(top, hud.status_rect().end.y + 8.0)
	pos.x = clampf(pos.x, 16.0, maxf(16.0, vs.x - sz.x - 16.0))
	pos.y = clampf(pos.y, top, maxf(top, vs.y - sz.y - 16.0))
	if hud != null:
		var o0: int = hud.sheet_overlaps
		pos = hud.place_panel(pos, sz, vs)
		if hud.sheet_overlaps > o0 and want_cols > 2:
			want_cols = 2
			_build()
			_place()
			return
	panel.position = pos.floor()
	tail.visible = care_c.x >= 0.0 and care_c.y > pos.y + sz.y
	tail.position = Vector2(clampf(care_c.x, pos.x + 24.0, pos.x + sz.x - 24.0) - 12.0, pos.y + sz.y - 2.0)
	tail.queue_redraw()
