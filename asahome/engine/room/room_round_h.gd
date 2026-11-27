## Review round H (game 7.0), the engine side of:
## - G6 the end-of-week recap card (life.recap: weekend = this week, Monday = last week), shown
##   once per week (Kotlin keeps flags recap_<week>), when nothing else is on screen;
## - G4 the album's "this week" hints (life.treats[].hint) and the weekly goal line (life.weekly).
class_name RoomRoundH
extends CanvasLayer

## Review round J minor: numbers and their nouns are joined by a no-break space.
const T_VI := {"recap_title": "Tuần của mình", "recap_guests": "%d bạn nhỏ ghé chơi", "recap_care": "%d lần chăm sóc",
	"recap_chapters": "%d chương truyện", "recap_fav": "%d lần đúng món khoái khẩu", "recap_ks": "Kỷ niệm mới: %s", "recap_ok": "Cảm ơn bạn", "recap_more": "và %d món nữa",
	"recap_next": "Tuần sau: %s", "recap_story": "đọc tiếp %s", "recap_stamp": "Tem tuần: %s",
	"weekly": "Mục tiêu tuần: %s (%d/%d, +%d xu)", "goal_title": "Tuần này mình cùng làm gì nhé?",
	"goal_reward": "Hoàn thành: tem tuần + mảnh %d/%d bộ %s", "goal_done": "Xong mục tiêu tuần ✦", "fav_title": "Tuần này các bạn nhỏ thích"}
const T_EN := {"recap_title": "Our week", "recap_guests": "%d little friends visited", "recap_care": "%d care moments",
	"recap_chapters": "%d story chapters", "recap_fav": "%d favourite treats", "recap_ks": "New keepsakes: %s", "recap_ok": "Thank you", "recap_more": "and %d more",
	"recap_next": "Next week: %s", "recap_story": "reading %s", "recap_stamp": "Week stamp: %s",
	"weekly": "Weekly goal: %s (%d/%d, +%d coins)", "goal_title": "What shall we do this week?",
	"goal_reward": "Done: the week's stamp + piece %d/%d of the %s", "goal_done": "Weekly goal done ✦", "fav_title": "This week the little friends love"}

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

## Round H UX 1 / round I UX 1: the recap asks main's OverlayArbiter: it waits while any other card
## is up (tip, sheet, care, micro, play, story) and while the scene is the subject (a camera
## close-up, a seasonal moment, photo mode); it parks and comes back to the SAME slot.
var recap_parked := false
func _blocked() -> bool:
	return main.get("overlay") != null and not main.overlay.may_show("recap")

## Round I GAME 4: the recap never opens by itself. It waits behind a badge on Nhật ký (the dock),
## and opens on its own only right after the session's first accepted care (the player is here and
## just did something), never in a session with a seasonal beat pending (the ornament / star /
## Tết step is the moment then; the badge stays).
var cares_this_session := 0
var _open_after_care := false
var auto_opens := 0      # tests
var badge_opens := 0     # tests

func recap_waiting() -> bool:
	return recap_due()

## A seasonal beat the player has not done yet this session (Christmas hang / star, the Tết chain).
func seasonal_pending() -> bool:
	if main == null:
		return false
	var df = main.get("room_decor_f")
	if df != null and (df.can_hang() or df.can_place_star()):
		return true
	if df != null and df.has_method("tet_step_pending") and df.tet_step_pending():
		return true
	return main.get("overlay") != null and main.overlay.scene_busy() == "season"

func on_result(r: Dictionary) -> void:
	if not bool(r.get("accepted", true)) or str(r.get("care", "")) == "":
		return
	cares_this_session += 1
	if cares_this_session == 1 and recap_due() and not seasonal_pending():
		_open_after_care = true
		_wait = 2.0

func open_from_badge() -> bool:
	if not recap_due():
		return false
	badge_opens += 1
	_open_after_care = false
	if main.get("overlay") != null:
		main.overlay.want("recap", true)
	return show_recap()

func _process(delta: float) -> void:
	if main != null and main.room_hud != null:
		main.room_hud.set_recap_waiting(recap_due())
	if main != null:
		_tick_goal()
	if recap_card != null and is_instance_valid(recap_card):
		if recap_card.visible and _blocked():
			recap_card.visible = false
			recap_parked = true
		elif recap_parked and not _blocked():
			recap_parked = false
			recap_card.visible = true
			_place()
	if recap_up():
		return
	if recap_parked:
		return
	if not recap_due() or not _open_after_care:
		return
	if seasonal_pending():
		_open_after_care = false   # never over a seasonal beat; the badge stays
		return
	_wait -= delta
	if _wait > 0.0:
		return
	if main.get("overlay") != null:
		main.overlay.want("recap", true)
	if main.bubbles_hidden() or _blocked() or (main.room_r2 != null and main.room_r2.is_busy()) or (main.room_hud != null and not main.room_hud.tips_done()):
		_wait = 2.0
		return
	_open_after_care = false
	auto_opens += 1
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
	box.add_theme_constant_override("separation", int(ScreenLayout.dp(5)))
	recap_card.add_child(box)
	var h: Label = main.room_r2._label(20, t["recap_title"])
	h.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	h.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
	box.add_child(h)
	var kinds: Array = recap.get("kinds", [])
	# round I GAME 4 / r9 fit: compact (the counts on one line, two keepsake names) so the card with
	# its "Tuần sau" line stays between the top HUD and the dock at every scale
	var counts: Array = [t["recap_guests"] % kinds.size(), t["recap_care"] % int(recap.get("care", 0)), t["recap_chapters"] % int(recap.get("chapters", 0))]
	if int(recap.get("fav", 0)) > 0:
		counts.append(t["recap_fav"] % int(recap.get("fav", 0)))
	var rows: Array = [" · ".join(counts)]
	var ks: Array = recap.get("keepsakes", [])
	if not ks.is_empty():
		var names: Array = ks.slice(0, 2).map(func(x): return str(x))
		if ks.size() > 2:
			names.append(t["recap_more"] % (ks.size() - 2))
		rows.append(t["recap_ks"] % ", ".join(names))
	for r in rows:
		var l: Label = main.room_r2._label(15, str(r))
		l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		l.custom_minimum_size.x = _card_w()
		box.add_child(l)
	# round I GAME 4: what comes next (the weekly goal, the story being read) and the week's stamp
	if str(recap.get("stamp", "")) != "":
		h.text = "%s · %s" % [t["recap_title"], str(recap.get("stampEn" if english else "stamp", recap.get("stamp", "")))]
	var nxt: Array = []
	if str(recap.get("nextGoal", "")) != "":
		nxt.append(t["recap_next"] % str(recap.get("nextGoalEn" if english else "nextGoal", recap.get("nextGoal", ""))))
	if str(recap.get("story", "")) != "":
		nxt.append(t["recap_story"] % str(recap.get("storyEn" if english else "story", recap.get("story", ""))))
	if not nxt.is_empty():
		var nl: Label = main.room_r2._label(15, " · ".join(nxt))
		nl.name = "RecapNext0"
		nl.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		nl.custom_minimum_size.x = _card_w()
		nl.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
		box.add_child(nl)
	var line: Label = main.room_r2._label(15, str(recap.get("line", "")))
	line.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	line.custom_minimum_size.x = _card_w()
	line.add_theme_color_override("font_color", RoomHud.HEAD_PLUM)
	box.add_child(line)
	var ok: Button = main.room_r2._button(t["recap_ok"], 200.0)
	ok.name = "RecapOk"
	ok.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
	ok.pressed.connect(close_recap)
	box.add_child(ok)
	recap_card.reparent(self)   # round I TECH 2: _panel() already parented it (no second add_child)
	recap_card.visible = true
	recaps_shown.append(str(recap.get("week", "")))
	_place()
	var ctl = main.asa_controller()
	if ctl != null and ctl.asa != null:
		ctl.asa.play_happy()
	return true

## Round H UX 1: wide enough that the card stays short on a landscape phone.
func _card_w() -> float:
	var vs: Vector2 = main.get_viewport().get_visible_rect().size if main != null and main.is_inside_tree() else Vector2(1280, 720)
	return clampf(vs.x * 0.36, ScreenLayout.touch(300), ScreenLayout.touch(520))

## Round I UX 1: ONE fixed slot (chosen when the card first shows, clear of the HUD, Asa and the
## guest), kept while it is open or parked: the card never jumps.
var places := 0   # tests: slot choices
func _place() -> void:
	if recap_card == null:
		return
	recap_card.reset_size()
	var sz := recap_card.get_combined_minimum_size()
	recap_card.size = sz
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var arb = main.get("overlay")
	if arb == null:
		main.room_r2._place_center(recap_card)
		return
	if not arb.has_slot("recap"):
		places += 1
	recap_card.position = arb.slot("recap", sz, vs, ((vs - sz) * 0.5).floor()).floor()

func close_recap() -> void:
	recap_parked = false
	if main.get("overlay") != null:
		main.overlay.want("recap", false)
	if not recap_up():
		return
	recap_card.visible = false
	if main.room_hud != null:
		main.room_hud.set_recap_waiting(false)
	var flag := str(recap.get("flag", ""))
	if flag != "" and main.home_life != null:
		main.home_life._set_flag_local(flag, true)
		main.home_life.set_local("flags", flag, "true")

# ---------------------------------------------------------------- album hints + the weekly goal

## "Tuần này bé mèo đang mê cá khô" for each guest seen at least once (Kotlin's hint).
func album_hints() -> Array:
	var out: Array = []
	for e in _life().get("treats", []):
		if typeof(e) == TYPE_DICTIONARY and str(e.get("hint", "")) != "":   # round I: every species
			out.append(str(e["hint"]))
	return out

func weekly_line() -> String:
	var w: Dictionary = _life().get("weekly", {}) if typeof(_life().get("weekly", {})) == TYPE_DICTIONARY else {}
	if w.is_empty():
		return ""
	return _t()["weekly"] % [str(w.get("nameEn" if english else "name", "")), int(w.get("have", 0)), int(w.get("need", 0)), int(w.get("coins", 0))]

# ---------------------------------------------------------------- round I GAME 5: the Monday pick
## Kotlin offers two goals a week (the guest goal and one from another system, rotating); on
## Monday a quiet card asks which one (through the arbiter: never over a tip, a sheet, a care, a
## play, a story card or the scene). The pick goes out as LOCAL_SET weekly/pick; until then the
## guest goal counts.
var goal_card: PanelContainer
var goal_picked_local := ""
var goal_parked := false
var goal_picks: Array = []   # tests

func goal_up() -> bool:
	return goal_card != null and is_instance_valid(goal_card) and goal_card.visible

func _weekly() -> Dictionary:
	var w = _life().get("weekly", {})
	return w if typeof(w) == TYPE_DICTIONARY else {}

func goal_pick_due() -> bool:
	var w := _weekly()
	return bool(w.get("pickOpen", false)) and str(w.get("picked", "")) == "" and goal_picked_local == "" \
		and (w.get("options", []) as Array).size() == 2

func _tick_goal() -> void:
	if goal_up():
		if main.get("overlay") != null and not main.overlay.may_show("goal"):
			goal_card.visible = false
			goal_parked = true
		return
	if goal_parked:
		if main.get("overlay") == null or main.overlay.may_show("goal"):
			goal_parked = false
			goal_card.visible = true
		return
	if not goal_pick_due():
		if main.get("overlay") != null:
			main.overlay.want("goal", false)
		return
	if main.get("overlay") != null:
		main.overlay.want("goal", true)
		if not main.overlay.may_show("goal"):
			return
	if main.room_hud != null and not main.room_hud.tips_done():
		return
	if main.room_r2 != null and main.room_r2.is_busy():
		return
	show_goal_pick()

func show_goal_pick() -> bool:
	var w := _weekly()
	var opts: Array = w.get("options", [])
	if opts.size() < 2:
		return false
	var t := _t()
	if goal_card != null and is_instance_valid(goal_card):
		goal_card.queue_free()
	goal_card = main.room_r2._panel("GoalPickCard")
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", int(ScreenLayout.dp(8)))
	goal_card.add_child(box)
	var h: Label = main.room_r2._label(18, t["goal_title"])
	h.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	h.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
	box.add_child(h)
	for o in opts:
		var od: Dictionary = o
		var b: Button = main.room_r2._button(str(od.get("nameEn" if english else "name", "")), 0.0)
		b.name = "Goal_" + str(od.get("id", ""))
		b.custom_minimum_size.x = _card_w()
		b.pressed.connect(pick_goal.bind(str(od.get("id", ""))))
		box.add_child(b)
	var st: Dictionary = w.get("set", {}) if typeof(w.get("set", {})) == TYPE_DICTIONARY else {}
	if not st.is_empty():
		var rl: Label = main.room_r2._label(14, t["goal_reward"] % [int(st.get("got", 0)) + 1, int(st.get("of", 4)), str(st.get("nameEn" if english else "name", ""))])
		rl.name = "GoalReward"
		rl.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		rl.custom_minimum_size.x = _card_w()
		rl.add_theme_color_override("font_color", RoomHud.HEAD_PLUM)
		box.add_child(rl)
	goal_card.reparent(self)
	goal_card.visible = true
	goal_card.reset_size()
	var sz := goal_card.get_combined_minimum_size()
	goal_card.size = sz
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	if main.get("overlay") != null:
		goal_card.position = main.overlay.slot("goal", sz, vs, ((vs - sz) * 0.5).floor()).floor()
	else:
		goal_card.position = ((vs - sz) * 0.5).floor()
	return true

func pick_goal(id: String) -> void:
	if id == "" or goal_picked_local != "":
		return
	goal_picked_local = id
	goal_picks.append(id)
	if main.home_life != null:
		main.home_life.set_local("weekly", "pick", id)
	if goal_up():
		goal_card.visible = false
	goal_parked = false
	if main.get("overlay") != null:
		main.overlay.want("goal", false)
		main.overlay.release("goal")
	var ctl = main.asa_controller()
	if ctl != null and ctl.asa != null:
		ctl.asa.play_happy()
