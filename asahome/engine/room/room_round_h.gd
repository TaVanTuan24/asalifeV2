## Review round H (game 7.0), the engine side of:
## - G6 the end-of-week recap card (life.recap: weekend = this week, Monday = last week), shown
##   once per week (Kotlin keeps flags recap_<week>), when nothing else is on screen;
## - G4 the album's "this week" hints (life.treats[].hint) and the weekly goal line (life.weekly).
class_name RoomRoundH
extends CanvasLayer

const T_VI := {"recap_title": "Tuần của mình", "recap_guests": "%d bạn nhỏ ghé chơi", "recap_care": "%d lần chăm sóc",
	"recap_chapters": "%d chương truyện", "recap_fav": "%d lần đúng món khoái khẩu", "recap_ks": "Kỷ niệm mới: %s", "recap_ok": "Cảm ơn bạn",
	"weekly": "Mục tiêu tuần: %s (%d/%d, +%d xu)", "fav_title": "Tuần này các bạn nhỏ thích"}
const T_EN := {"recap_title": "Our week", "recap_guests": "%d little friends visited", "recap_care": "%d care moments",
	"recap_chapters": "%d story chapters", "recap_fav": "%d favourite treats", "recap_ks": "New keepsakes: %s", "recap_ok": "Thank you",
	"weekly": "Weekly goal: %s (%d/%d, +%d coins)", "fav_title": "This week the little friends love"}

var main
var english := false
var recap: Dictionary = {}
var recap_card: PanelContainer
var recaps_shown: Array = []      # tests
var _wait := 2.0

func setup(p_main) -> void:
	main = p_main

func _ready() -> void:
	layer = 21

func _t() -> Dictionary:
	return T_EN if english else T_VI

func _life() -> Dictionary:
	return main.home_life.life if main != null and main.home_life != null else {}

func on_life(l: Dictionary) -> void:
	recap = l.get("recap", {}) if typeof(l.get("recap", {})) == TYPE_DICTIONARY else {}

func recap_due() -> bool:
	if recap.is_empty() or main == null or main.home_life == null:
		return false
	var flag := str(recap.get("flag", ""))
	return flag != "" and not main.home_life.flag(flag) and not recap_up()

func recap_up() -> bool:
	return recap_card != null and is_instance_valid(recap_card) and recap_card.visible

func _process(delta: float) -> void:
	if recap_up():
		_place()
		return
	if not recap_due():
		return
	_wait -= delta
	if _wait > 0.0:
		return
	if main.bubbles_hidden() or (main.room_r2 != null and main.room_r2.is_busy()) or (main.room_hud != null and main.room_hud.tip_panel != null and main.room_hud.tip_panel.visible):
		_wait = 2.0
		return
	show_recap()

## The card: the week in a few warm lines, then Asa's line.
func show_recap() -> bool:
	if recap.is_empty():
		return false
	var t := _t()
	if recap_card != null and is_instance_valid(recap_card):
		recap_card.queue_free()
	recap_card = main.room_r2._panel("RecapCard")
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", int(ScreenLayout.dp(8)))
	recap_card.add_child(box)
	var h: Label = main.room_r2._label(20, t["recap_title"])
	h.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	h.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
	box.add_child(h)
	var kinds: Array = recap.get("kinds", [])
	var rows: Array = [t["recap_guests"] % kinds.size(), t["recap_care"] % int(recap.get("care", 0)), t["recap_chapters"] % int(recap.get("chapters", 0))]
	if int(recap.get("fav", 0)) > 0:
		rows.append(t["recap_fav"] % int(recap.get("fav", 0)))
	var ks: Array = recap.get("keepsakes", [])
	if not ks.is_empty():
		rows.append(t["recap_ks"] % ", ".join(ks.map(func(x): return str(x))))
	for r in rows:
		var l: Label = main.room_r2._label(16, "• " + str(r))
		l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		l.custom_minimum_size.x = ScreenLayout.touch(300)
		box.add_child(l)
	var line: Label = main.room_r2._label(16, str(recap.get("line", "")))
	line.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	line.custom_minimum_size.x = ScreenLayout.touch(300)
	line.add_theme_color_override("font_color", RoomHud.HEAD_PLUM)
	box.add_child(line)
	var ok: Button = main.room_r2._button(t["recap_ok"], 200.0)
	ok.name = "RecapOk"
	ok.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
	ok.pressed.connect(close_recap)
	box.add_child(ok)
	add_child(recap_card)
	recap_card.visible = true
	recaps_shown.append(str(recap.get("week", "")))
	_place()
	var ctl = main.asa_controller()
	if ctl != null and ctl.asa != null:
		ctl.asa.play_happy()
	return true

func _place() -> void:
	if recap_card == null:
		return
	main.room_r2._place_center(recap_card)

func close_recap() -> void:
	if not recap_up():
		return
	recap_card.visible = false
	var flag := str(recap.get("flag", ""))
	if flag != "" and main.home_life != null:
		main.home_life._set_flag_local(flag, true)
		main.home_life.set_local("flags", flag, "true")

# ---------------------------------------------------------------- album hints + the weekly goal

## "Tuần này bé mèo đang mê cá khô" for each guest seen at least once (Kotlin's hint).
func album_hints() -> Array:
	var out: Array = []
	for e in _life().get("treats", []):
		if typeof(e) == TYPE_DICTIONARY and int(e.get("visits", 0)) > 0 and str(e.get("hint", "")) != "":
			out.append(str(e["hint"]))
	return out

func weekly_line() -> String:
	var w: Dictionary = _life().get("weekly", {}) if typeof(_life().get("weekly", {})) == TYPE_DICTIONARY else {}
	if w.is_empty():
		return ""
	return _t()["weekly"] % [str(w.get("nameEn" if english else "name", "")), int(w.get("have", 0)), int(w.get("need", 0)), int(w.get("coins", 0))]
