## Review round F (game 6.7 + decisions t286u), the engine side of:
## - naming a guest at its first visit: Asa asks in her bubble, a themed field sits under it;
## - one more guest interaction while it stays: a treat, or Asa sits with it;
## - this week's guest taste (from Kotlin's guestTastes), remarked on when the room has it;
## - story beats (2 per story: Asa goes to a prop and plays an existing pose) and the one
##   remembered story choice (a choice card after its chapter).
## The room side (seasonal decor, finished-story keepsakes) is RoomDecorF.
class_name RoomRoundF
extends CanvasLayer

const T_VI := {"name_btn": "Đặt tên", "later": "Để sau", "name_hint": "Tên cho bé…", "treat": "Cho ăn vặt", "sit": "Ngồi cạnh bé",
	"choice_later": "Để sau", "kind": {"cat": "mèo", "rabbit": "thỏ", "bird": "chim", "puppy": "cún", "hamster": "hamster", "squirrel": "sóc"}}
const T_EN := {"name_btn": "Name", "later": "Later", "name_hint": "A name…", "treat": "Give a treat", "sit": "Sit together",
	"choice_later": "Later", "kind": {"cat": "kitty", "rabbit": "bunny", "bird": "bird", "puppy": "puppy", "hamster": "hamster", "squirrel": "squirrel"}}
## Beat prop -> furniture id prefixes (the first placed match is used).
const PROP_PREFIX := {"bookshelf": ["bookshelf_"], "bed": ["bed_"], "plant": ["plant_"], "window": ["window_"],
	"door": ["door_", "rug_doormat"], "table": ["table_", "desk_"], "sofa": ["sofa_", "armchair_", "bench_"],
	"rug": ["rug_"], "kitchen": ["stove_", "kitchen_", "counter_"]}

var main
var english := false
var name_prompt: PanelContainer
var name_kind := ""
var story_card: PanelContainer
var guest_bar: HBoxContainer
var offered: Array = []            # tests
var named: Array = []
var dodged_asa := 0               # tests: the naming prompt stepped off Asa
var treats := 0
var sits_with := 0
var _guest_done := {}              # "treat" / "sit" used for this stay
var _stay_key := ""
var beats_run: Array = []
var choices_sent: Array = []
var tastes_said: Array = []
var _beats: Array = []
var _story := ""

func setup(p_main) -> void:
	main = p_main

func _t() -> Dictionary:
	return T_EN if english else T_VI

func _ready() -> void:
	layer = 19

func _life() -> Dictionary:
	return main.home_life.life if main != null and main.home_life != null else {}

func _ctl():
	return main.asa_controller() if main != null and main.has_method("asa_controller") else null

func _view() -> Vector2:
	return get_viewport().get_visible_rect().size if get_viewport() != null else Vector2(1280, 720)

# ---------------------------------------------------------------- naming at the first visit

## Asa asks in her bubble; the field + buttons sit right under the bubble. False when it cannot.
func offer_name(kind: String) -> bool:
	var ctl = _ctl()
	if ctl == null or ctl.speech == null or ctl.away or kind == "" or kind in offered:
		return false
	if main.modal_up():
		return false
	offered.append(kind)
	name_kind = kind
	var nm := str((_t()["kind"] as Dictionary).get(kind, kind))
	ctl.say_pool("guest_name_ask", [nm])
	if name_prompt == null:
		_build_name_prompt()
	var le: LineEdit = name_prompt.find_child("NameField", true, false)
	le.text = ""
	name_prompt.visible = true
	place_name_prompt()
	return true

func name_prompt_up() -> bool:
	return name_prompt != null and name_prompt.visible

func _build_name_prompt() -> void:
	var t := _t()
	name_prompt = PanelContainer.new()
	name_prompt.name = "NamePrompt"
	var sb := StyleBoxFlat.new()
	sb.bg_color = UiKit.CREAM
	sb.border_color = UiKit.PINK_BORDER
	sb.set_border_width_all(2)
	sb.set_corner_radius_all(18)
	sb.set_content_margin_all(ScreenLayout.dp(10))
	name_prompt.add_theme_stylebox_override("panel", sb)
	var v := VBoxContainer.new()
	v.add_theme_constant_override("separation", int(ScreenLayout.dp(8)))
	name_prompt.add_child(v)
	var le := LineEdit.new()
	le.name = "NameField"
	le.max_length = 16
	le.placeholder_text = str(t["name_hint"])
	le.custom_minimum_size = Vector2(ScreenLayout.w(240), ScreenLayout.touch(52))
	UiKit.style_line_edit(le, ScreenLayout.type(17))
	le.text_submitted.connect(func(txt): submit_name(txt))
	v.add_child(UiKit.captioned(str(t["name_btn"]), le))
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", int(ScreenLayout.dp(10)))
	row.alignment = BoxContainer.ALIGNMENT_END
	var later := Button.new()
	later.name = "Later"
	later.text = str(t["later"])
	later.custom_minimum_size = Vector2(ScreenLayout.touch(96), ScreenLayout.touch(48))
	later.add_theme_font_size_override("font_size", ScreenLayout.type(16))
	UiKit.style_secondary(later, 18)
	UiKit.add_press(later)
	later.pressed.connect(func(): close_name_prompt())
	row.add_child(later)
	var ok := Button.new()
	ok.name = "NameOk"
	ok.text = str(t["name_btn"])
	ok.custom_minimum_size = Vector2(ScreenLayout.touch(96), ScreenLayout.touch(48))
	ok.add_theme_font_size_override("font_size", ScreenLayout.type(16))
	UiKit.style_primary(ok, 18)
	UiKit.add_press(ok)
	ok.pressed.connect(func(): submit_name(le.text))
	row.add_child(ok)
	v.add_child(row)
	add_child(name_prompt)

## Under the bubble (clamped to the view); above Asa when the bubble is not showing.
func place_name_prompt() -> void:
	if name_prompt == null or not name_prompt.visible:
		return
	name_prompt.reset_size()
	var sz := name_prompt.get_combined_minimum_size()
	name_prompt.size = sz
	var ctl = _ctl()
	var vs := _view()
	var at := Vector2((vs.x - sz.x) * 0.5, vs.y * 0.3)
	if ctl != null and ctl.speech != null and ctl.speech.is_showing():
		var br: Rect2 = ctl.speech.bubble_rect()
		at = Vector2(br.get_center().x - sz.x * 0.5, br.end.y + ScreenLayout.dp(8))
	var m := ScreenLayout.dp(12)
	# round F UX: never over Asa herself nor the HUD (dock, chips); under the bubble first (centred,
	# then the roomier side of Asa), beside the bubble only when nothing under it is clear.
	var block: Array = []
	var asa_r := Rect2()
	var fr: Array = main.focus_rects() if main != null and main.has_method("focus_rects") else []
	if not fr.is_empty():
		asa_r = (fr[0] as Rect2).grow(ScreenLayout.dp(6))
		block.append(asa_r)
	if main != null and main.room_hud != null:
		block.append_array(main.room_hud.occupied_rects(false))
	var br := Rect2()
	if ctl != null and ctl.speech != null and ctl.speech.is_showing():
		br = ctl.speech.bubble_rect()
		block.append(br)
	var cands: Array = [at]
	if asa_r.has_area():
		var right := Vector2(asa_r.end.x + m, at.y)
		var left := Vector2(asa_r.position.x - sz.x - m, at.y)
		if vs.x - asa_r.end.x >= asa_r.position.x:
			cands.append_array([right, left])
		else:
			cands.append_array([left, right])
	if br.has_area():
		cands.append_array([Vector2(br.end.x + m, br.position.y), Vector2(br.position.x - sz.x - m, br.position.y)])
	var pick: Vector2 = Vector2.INF
	for c in cands:
		var q := Vector2(clampf(c.x, m, vs.x - sz.x - m), clampf(c.y, m, vs.y - sz.y - m))
		var ok := true
		for r in block:
			if (r as Rect2).has_area() and Rect2(q, sz).intersects(r as Rect2):
				ok = false
				break
		if ok:
			pick = q
			break
	if pick == Vector2.INF:
		pick = Vector2(clampf(at.x, m, vs.x - sz.x - m), clampf(at.y, m, vs.y - sz.y - m))
	if pick != Vector2(clampf(at.x, m, vs.x - sz.x - m), clampf(at.y, m, vs.y - sz.y - m)):
		dodged_asa += 1
	at = pick
	name_prompt.position = at

func submit_name(raw: String) -> void:
	var kind := name_kind
	close_name_prompt()
	if kind == "" or raw.strip_edges() == "":
		return
	named.append([kind, raw.strip_edges()])
	if main.room_companion != null:
		main.room_companion.set_guest_name(kind, raw)
	var ctl = _ctl()
	if ctl != null:
		ctl.say_pool("guest_named", [raw.strip_edges().substr(0, 16)])

func close_name_prompt() -> void:
	if name_prompt != null:
		name_prompt.visible = false
	name_kind = ""

# ---------------------------------------------------------------- treat / sit with the guest

func _guest_staying() -> bool:
	var g = main.room_guests if main != null else null
	return g != null and g.phase == "stay" and g.kind != ""

func _process(_delta: float) -> void:
	if name_prompt_up():
		place_name_prompt()
	_tick_guest_bar()

func _tick_guest_bar() -> void:
	var show: bool = _guest_staying() and not main.bubbles_hidden() and not name_prompt_up() and not story_card_up()
	if main != null and main.room_r2 != null and main.room_r2.is_busy():
		show = false
	if show:
		var key := "%s|%d" % [main.room_guests.kind, int(main.room_guests.visits.get(main.room_guests.kind, 0))]
		if key != _stay_key:
			_stay_key = key
			_guest_done = {}
		show = not (_guest_done.has("treat") and _guest_done.has("sit"))
	if not show:
		if guest_bar != null:
			guest_bar.visible = false
		return
	if guest_bar == null:
		_build_guest_bar()
	guest_bar.visible = true
	(guest_bar.get_node("Treat") as Button).disabled = _guest_done.has("treat")
	(guest_bar.get_node("Sit") as Button).disabled = _guest_done.has("sit")
	guest_bar.reset_size()
	var sz := guest_bar.get_combined_minimum_size()
	var head: Vector2 = main.room_guests.head_point()
	var vs := _view()
	var at := head + Vector2(-sz.x * 0.5, ScreenLayout.dp(30))
	var m := ScreenLayout.dp(12)
	at.x = clampf(at.x, m, vs.x - sz.x - m)
	at.y = clampf(at.y, m, vs.y - sz.y - ScreenLayout.dp(96))
	guest_bar.position = at

func guest_bar_up() -> bool:
	return guest_bar != null and guest_bar.visible

func _build_guest_bar() -> void:
	var t := _t()
	guest_bar = HBoxContainer.new()
	guest_bar.name = "GuestBar"
	guest_bar.add_theme_constant_override("separation", int(ScreenLayout.dp(10)))
	for id in ["treat", "sit"]:
		var b := Button.new()
		b.name = "Treat" if id == "treat" else "Sit"
		b.text = ("🍪 " if id == "treat" else "♥ ") + str(t[id])
		b.custom_minimum_size = Vector2(ScreenLayout.touch(112), ScreenLayout.touch(48))
		b.add_theme_font_size_override("font_size", ScreenLayout.type(15))
		UiKit.style_secondary(b, 18)
		UiKit.add_press(b)
		b.pressed.connect(give_treat if id == "treat" else sit_with_guest)
		guest_bar.add_child(b)
	add_child(guest_bar)

func give_treat() -> bool:
	if not _guest_staying() or _guest_done.has("treat"):
		return false
	_guest_done["treat"] = true
	treats += 1
	var g = main.room_guests
	g._stay += 15.0   # a treat makes it stay a little longer
	if main.room_juice != null:
		main.room_juice.sparkles(g.head_point(), 8)
	var ctl = _ctl()
	if ctl != null:
		ctl.say_pool("treat")
		if ctl.emote != null:
			ctl.emote.pop("heart")
	if main.home_life != null:
		main.home_life.event("treat")
	return true

func sit_with_guest() -> bool:
	if not _guest_staying() or _guest_done.has("sit"):
		return false
	_guest_done["sit"] = true
	sits_with += 1
	var g = main.room_guests
	g._stay += 20.0
	var ctl = _ctl()
	if ctl != null and ctl.asa != null and g.spot_tile.x >= 0:
		var to := Vector2i(g.spot_tile.x + 1, g.spot_tile.y)
		if ctl.asa.has_method("walk_to"):
			ctl.asa.walk_to(to)
		ctl.say_pool("sit_guest")
	if main.home_life != null:
		main.home_life.event("treat")
	return true

# ---------------------------------------------------------------- guest tastes

## Asa's remark when this week's taste is met by the room (Kotlin's guestTastes), else "".
func taste_line(kind: String) -> String:
	for tt in _life().get("guestTastes", []):
		if typeof(tt) == TYPE_DICTIONARY and str(tt.get("kind", "")) == kind and bool(tt.get("met", false)):
			var line := str(tt.get("line", ""))
			if line != "":
				tastes_said.append(kind)
			return line
	return ""

# ---------------------------------------------------------------- story beats and the choice

func on_life(l: Dictionary) -> void:
	var q: Dictionary = l.get("quest", {}) if typeof(l.get("quest", {})) == TYPE_DICTIONARY else {}
	_story = str(q.get("story", ""))
	_beats = q.get("beats", []) if q.get("beats") is Array else []
	maybe_story_choice(q)

func on_result(r: Dictionary) -> void:
	var ch := int(r.get("chapter", 0))
	if ch <= 0 or not bool(r.get("accepted", true)):
		return
	for b in _beats:
		if typeof(b) == TYPE_DICTIONARY and int(b.get("chapter", 0)) == ch:
			run_beat(b)
			return

## Asa goes to the prop and plays the pose (an existing interaction); speech-only without the prop.
func run_beat(b: Dictionary) -> String:
	var prop := str(b.get("prop", ""))
	var pose := str(b.get("pose", "idle"))
	beats_run.append([_story, int(b.get("chapter", 0)), prop, pose])
	var ctl = _ctl()
	if ctl == null:
		return ""
	var pid := _placement_for(prop)
	var how := "say"
	if pid != "":
		match pose:
			"water":
				how = "water" if ctl.go_water(pid, false, false) else "say"
			"cook":
				how = "cook" if ctl.go_cook(pid, false) else "say"
			_:
				ctl.handle_command({"command": "INTERACT", "placementId": pid})
				how = "interact"
	if how == "say" and ctl.asa != null:
		ctl.asa.play_oneshot("react")
	ctl.say_pool("story_beat")
	return how

func _placement_for(prop: String) -> String:
	if main == null or main.room == null:
		return ""
	for n in main.room.placement_nodes():
		if n is FurnitureNode:
			for pre in PROP_PREFIX.get(prop, []):
				if str(n.furniture_id).begins_with(str(pre)):
					return str(n.placement_id)
	return ""

func story_card_up() -> bool:
	return story_card != null and story_card.visible

## After the choice's chapter has been read and nothing is picked yet: a card with the options.
func maybe_story_choice(q: Dictionary) -> bool:
	var c = q.get("choice", {})
	if typeof(c) != TYPE_DICTIONARY or c.is_empty() or c.has("picked") or _story == "":
		if story_card != null and story_card.visible and typeof(c) == TYPE_DICTIONARY and c.has("picked"):
			story_card.visible = false
		return false
	if int(q.get("read", 0)) < int(c.get("at", 99)) or main.modal_up() or story_card_up():
		return false
	if _story in choices_sent.map(func(x): return x[0]):
		return false
	_build_story_card(str(c.get("ask", "")), c.get("options", []))
	return true

func _build_story_card(ask: String, options: Array) -> void:
	if story_card != null:
		story_card.queue_free()
	story_card = PanelContainer.new()
	story_card.name = "StoryChoice"
	var sb := StyleBoxFlat.new()
	sb.bg_color = UiKit.CREAM
	sb.border_color = UiKit.PINK_BORDER
	sb.set_border_width_all(2)
	sb.set_corner_radius_all(22)
	sb.set_content_margin_all(ScreenLayout.dp(16))
	story_card.add_theme_stylebox_override("panel", sb)
	var v := VBoxContainer.new()
	v.add_theme_constant_override("separation", int(ScreenLayout.dp(10)))
	story_card.add_child(v)
	var l := Label.new()
	l.name = "Ask"
	l.text = ask
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	l.custom_minimum_size = Vector2(ScreenLayout.w(420), 0)
	l.add_theme_font_size_override("font_size", ScreenLayout.type(18))
	l.add_theme_color_override("font_color", UiKit.PLUM)
	v.add_child(l)
	for i in options.size():
		var b := Button.new()
		b.name = "Option%d" % i
		b.text = str(options[i])
		b.custom_minimum_size = Vector2(ScreenLayout.w(420), ScreenLayout.touch(48))
		b.add_theme_font_size_override("font_size", ScreenLayout.type(16))
		UiKit.style_primary(b, 18)
		UiKit.add_press(b)
		b.pressed.connect(pick_story_option.bind(i))
		v.add_child(b)
	var later := Button.new()
	later.name = "Later"
	later.text = str(_t()["choice_later"])
	later.custom_minimum_size = Vector2(ScreenLayout.w(420), ScreenLayout.touch(48))
	later.add_theme_font_size_override("font_size", ScreenLayout.type(16))   # same type as the options
	UiKit.style_secondary(later, 18)
	UiKit.add_press(later)
	later.pressed.connect(func(): story_card.visible = false; choices_sent.append([_story, -1]))
	v.add_child(later)
	add_child(story_card)
	story_card.reset_size()
	var sz := story_card.get_combined_minimum_size()
	story_card.size = sz
	story_card.position = ((_view() - sz) * 0.5).max(Vector2(16, 16))
	place_story_card()

## Round F UX: centred, then nudged up / sideways off the HUD (dock, its toggle, the chips).
func place_story_card() -> void:
	if story_card == null:
		return
	var vs := _view()
	var sz := story_card.size
	var m := ScreenLayout.dp(12)
	var hud_r: Array = main.room_hud.occupied_rects(false) if main != null and main.room_hud != null else []
	var at := ((vs - sz) * 0.5).max(Vector2(m, m))
	var top := m
	for r in hud_r:
		if (r as Rect2).has_area() and (r as Rect2).position.y < vs.y * 0.25:
			top = maxf(top, (r as Rect2).end.y + m)
	for i in 4:
		var hit: Rect2 = Rect2()
		for r in hud_r:
			if (r as Rect2).has_area() and Rect2(at, sz).intersects(r as Rect2):
				hit = r
				break
		if not hit.has_area():
			break
		if hit.position.y > vs.y * 0.5:
			at.y = maxf(top, hit.position.y - m - sz.y)
		else:
			at.y = hit.end.y + m
		if Rect2(at, sz).intersects(hit):
			at.x = maxf(m, hit.position.x - m - sz.x)
	story_card.position = at

func pick_story_option(i: int) -> void:
	choices_sent.append([_story, i])
	if story_card != null:
		story_card.visible = false
	if main.home_life != null:
		main.home_life.set_local("storyChoice", _story, str(i))
	var ctl = _ctl()
	if ctl != null:
		ctl.say_pool("story_choice")
