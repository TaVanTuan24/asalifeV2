## Wave 2 (home review t282): tapping Asa opens a small care menu next to her: Pha trà, Nấu ăn,
## Ôm gấu, Đọc sách, Ngồi cùng. Kotlin owns cooldowns, bond points and tasks (HomeLife.care);
## the engine only plays the approved poses. A cooldown never costs anything: the button shows
## "lát nữa" and Asa answers kindly. Closes by itself after a few seconds or on any choice.
class_name RoomCareMenu
extends CanvasLayer

const AUTO_CLOSE_S := 7.0
const T_VI := {"later": "Lát nữa", "missing": "Cần thêm đồ", "close": "Đóng", "mins": "%d phút", "hours": "%d giờ %d phút"}
const T_EN := {"later": "Later", "missing": "Needs furniture", "close": "Close", "mins": "%d min", "hours": "%dh %dm"}
## Review fix: say what is missing, so the user knows what to place (the generic text stays as fallback).
const NEED_VI := {"tea": "Chưa pha được lúc này", "cook": "Cần bếp hoặc kệ bếp", "teddy": "Cần gấu bông", "read": "Cần kệ sách", "sit": "Cần ghế hoặc sofa"}
const NEED_EN := {"tea": "Not right now", "cook": "Needs a stove or counter", "teddy": "Needs a teddy", "read": "Needs a bookshelf", "sit": "Needs a chair or sofa"}
const ICONS := {"tea": "tea", "cook": "heart", "teddy": "heart", "read": "book", "sit": "heart"}

var main
var english := false
var panel: PanelContainer
var row: HFlowContainer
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
	row = HFlowContainer.new()
	row.add_theme_constant_override("h_separation", 8)
	row.add_theme_constant_override("v_separation", 8)
	panel.add_child(row)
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

func _fmt_left(s: float) -> String:
	var t: Dictionary = T_EN if english else T_VI
	var m := int(ceil(s / 60.0))
	if m >= 60:
		return t["hours"] % [m / 60, m % 60]
	return t["mins"] % m

func _build() -> void:
	for c in row.get_children():
		row.remove_child(c)
		c.queue_free()
	buttons.clear()
	var t: Dictionary = T_EN if english else T_VI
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
			label += "\n" + str((NEED_EN if english else NEED_VI).get(kind, t["missing"]))
		elif left > 0.0:
			label += "\n" + t["later"] + " · " + _fmt_left(left)
		b.text = label
		b.custom_minimum_size = Vector2(maxf(112.0, touch * 1.6), touch)
		b.add_theme_font_size_override("font_size", 17)
		b.add_theme_color_override("font_color", RoomHud.INK if block == "" and left <= 0.0 else Color(RoomHud.INK, 0.55))
		for st in ["normal", "hover", "pressed"]:
			var s2 := StyleBoxFlat.new()
			s2.bg_color = Color(1, 0.9, 0.93) if block == "" and left <= 0.0 else Color(0.96, 0.94, 0.94)
			s2.border_color = Color(0.9, 0.65, 0.74)
			s2.set_border_width_all(1)
			s2.set_corner_radius_all(18)
			s2.content_margin_left = 10
			s2.content_margin_right = 10
			b.add_theme_stylebox_override(st, s2)
		b.pressed.connect(choose.bind(kind))
		row.add_child(b)
		buttons[kind] = b

## A choice: missing furniture or cooldown answer kindly; otherwise Kotlin decides.
func choose(kind: String) -> void:
	chosen.append(kind)
	var ctl = _ctl()
	var life := _life()
	close()
	if ctl == null or life == null:
		return
	if ctl.care_block(kind) == "missing":
		ctl.say_pool("care_missing")
		return
	if life.cooldown_left(kind) > 0.0:
		ctl.say_pool("care_wait")
		return
	_pending = kind
	life.care(kind)

## HomeLife.result: play the pose when accepted, a kind line when not.
func on_result(r: Dictionary) -> void:
	var kind := str(r.get("care", ""))
	if kind == "" or kind != _pending:
		return
	_pending = ""
	var ctl = _ctl()
	if ctl == null:
		return
	if bool(r.get("accepted", false)):
		ctl.do_care(kind)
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
	# HFlow needs a width to flow into: one row of 5 on wide screens, 2 rows on narrow phones
	var want := 0.0
	for b in buttons.values():
		want += b.get_combined_minimum_size().x + 8.0
	row.custom_minimum_size.x = minf(want, vs.x - 64.0)
	panel.reset_size()
	var sz := panel.get_combined_minimum_size()
	sz.x = minf(sz.x, vs.x - 32.0)
	panel.size = sz
	var head: Vector2 = main.room_companion.mood_anchor() if main.room_companion != null else Vector2(-1, -1)
	var pos := Vector2((vs.x - sz.x) * 0.5, vs.y - sz.y - 140.0)
	if head.x >= 0.0:
		pos = Vector2(head.x - sz.x * 0.5, head.y - sz.y - 22.0)
	var top := 16.0
	if main.room_hud != null:
		top = maxf(top, main.room_hud.status_rect().end.y + 8.0)
	pos.x = clampf(pos.x, 16.0, maxf(16.0, vs.x - sz.x - 16.0))
	pos.y = clampf(pos.y, top, maxf(top, vs.y - sz.y - 16.0))
	panel.position = pos.floor()
	tail.visible = head.x >= 0.0 and head.y > pos.y + sz.y
	tail.position = Vector2(clampf(head.x, pos.x + 24.0, pos.x + sz.x - 24.0) - 12.0, pos.y + sz.y - 2.0)
	tail.queue_redraw()
