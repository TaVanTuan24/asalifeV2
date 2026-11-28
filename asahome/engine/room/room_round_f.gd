## Review round F (game 6.7 + decisions t286u), the engine side of:
## - naming a guest at its first visit: Asa asks in her bubble, a themed field sits under it;
## - one more guest interaction while it stays: a treat, or Asa sits with it;
## - this week's guest taste (from Kotlin's guestTastes), remarked on when the room has it;
## - story beats (2 per story: Asa goes to a prop and plays an existing pose) and the one
##   remembered story choice (a choice card after its chapter).
## The room side (seasonal decor, finished-story keepsakes) is RoomDecorF.
class_name RoomRoundF
extends CanvasLayer

const T_VI := {"name_btn": "Đặt tên", "later": "Để sau", "name_hint": "Tên cho bé…", "treat": "Cho ăn vặt", "sit": "Ngồi cạnh bé", "play": "Chơi cùng bé",
	"choice_later": "Để sau", "kind": {"cat": "mèo", "rabbit": "thỏ", "bird": "chim", "puppy": "cún", "hamster": "hamster", "squirrel": "sóc"}}
const T_EN := {"name_btn": "Name", "later": "Later", "name_hint": "A name…", "treat": "Give a treat", "sit": "Sit together", "play": "Play",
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
var guest_bar: BoxContainer   # round K UX 1: vertical (2 rows) or not (1 row)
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

const DIALOG_LAYER := 30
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
	# review round N UX P1 2: a dialog sits on the top layer (above the project / gift cards)
	var dl := CanvasLayer.new()
	dl.name = "DialogLayer"
	dl.layer = DIALOG_LAYER
	add_child(dl)
	dl.add_child(name_prompt)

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
	# review round O: never over the guest being named either (r15 name dialog shot: over the puppy)
	var gq = main.room_guests if main != null else null
	if gq != null and str(gq.kind) != "" and gq.has_method("screen_rect"):
		var gr: Rect2 = gq.screen_rect()
		if gr.has_area():
			block.append(gr.grow(ScreenLayout.dp(6)))
	# round O (1.83 capture): nor over Asa's emote badge (name_prompt x badge)
	if ctl != null and ctl.get("emote") != null and ctl.emote.has_method("badge_rect"):
		var bdg: Rect2 = ctl.emote.badge_rect()
		if bdg.has_area():
			block.append(bdg.grow(ScreenLayout.dp(4)))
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
	# round O: the free corners of the view's middle band as the last resort before overlapping
	cands.append_array([Vector2(m, vs.y * 0.3), Vector2(vs.x - sz.x - m, vs.y * 0.3), Vector2(m, vs.y * 0.55), Vector2(vs.x - sz.x - m, vs.y * 0.55)])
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
		# round O (1.83 capture): no candidate is clear: the clear spot nearest the preferred one,
		# scanned over the whole view (a coarse grid), before overlapping anything
		var want := Vector2(clampf(at.x, m, vs.x - sz.x - m), clampf(at.y, m, vs.y - sz.y - m))
		var best := INF
		var step := ScreenLayout.dp(6.0)
		var tight := ScreenLayout.dp(4.0)   # the scan keeps a smaller gap than the first pass (6 dp)
		var yy := m
		while yy <= vs.y - sz.y - m + 0.5:
			var xx := m
			while xx <= vs.x - sz.x - m + 0.5:
				var q2 := Vector2(xx, yy)
				var clear := true
				for r in block:
					if (r as Rect2).has_area() and Rect2(q2, sz).intersects((r as Rect2).grow(-tight)):
						clear = false
						break
				if clear and q2.distance_to(want) < best:
					best = q2.distance_to(want)
					pick = q2
				xx += step
			yy += step
	if pick == Vector2.INF:
		if OS.get_environment("ASAHOME_NAME_DEBUG") == "1":
			print("NAME_PROMPT_NO_SPOT sz=%s view=%s blocks=%s" % [sz, vs, str(block)])
		pick = Vector2(clampf(at.x, m, vs.x - sz.x - m), clampf(at.y, m, vs.y - sz.y - m))
	if pick != Vector2(clampf(at.x, m, vs.x - sz.x - m), clampf(at.y, m, vs.y - sz.y - m)):
		dodged_asa += 1
	at = pick
	name_prompt.position = at

## Review round P UX P1 3: the name dialog's keep-off-Asa spot finder for any card: blocks Asa, the
## HUD panels, the guest, Asa's emote badge, her bubble (+ [extra]); tries [cands] in order (a
## clear [prefer] first: the card keeps its spot across shots), then scans the whole view on a 6 dp
## grid (blocks shrunk by 4 dp) for the clear spot nearest cands[0]. Returns the top-left.
var clear_spot_scans := 0   # tests
func clear_spot(sz: Vector2, cands: Array, extra: Array = [], prefer := Vector2.INF, static_only := false) -> Vector2:
	var vs := _view()
	var m := ScreenLayout.dp(12)
	var ctl = _ctl()
	# review round R UX: the preferred (remembered) spot only has to stay clear of what stays put (Asa, the
	# subject, the HUD, the guest). Her moving bubble and emote badge are "soft": they decide a fresh pick
	# but never make the card hop away from its spot (that was the 3-4 px / spot-to-spot jitter).
	var block: Array = extra.duplicate()
	var soft: Array = []
	var fr: Array = main.focus_rects() if main != null and main.has_method("focus_rects") else []
	# review round R tech 3: static_only = a spot that is a pure function of the view, the HUD and the
	# scene's subject (the lì xì card's ONE anchor for the whole Tết session): no Asa, no guest.
	if not fr.is_empty() and not static_only:
		block.append((fr[0] as Rect2).grow(ScreenLayout.dp(6)))
	if main != null and main.room_hud != null:
		block.append_array(main.room_hud.occupied_rects(false))
	var gq = main.room_guests if main != null else null
	if gq != null and not static_only and str(gq.kind) != "" and gq.has_method("screen_rect"):
		var gr: Rect2 = gq.screen_rect()
		if gr.has_area():
			block.append(gr.grow(ScreenLayout.dp(6)))
	if not static_only and ctl != null and ctl.get("emote") != null and ctl.emote.has_method("badge_rect"):
		var bdg: Rect2 = ctl.emote.badge_rect()
		if bdg.has_area():
			soft.append(bdg.grow(ScreenLayout.dp(4)))
	if not static_only and ctl != null and ctl.speech != null and ctl.speech.is_showing():
		soft.append(ctl.speech.bubble_rect())
	var fit := func(c: Vector2) -> Vector2:
		return Vector2(clampf(c.x, m, maxf(m, vs.x - sz.x - m)), clampf(c.y, m, maxf(m, vs.y - sz.y - m))).floor()
	var clear_in := func(q: Vector2, tight: float, list: Array) -> bool:
		for r in list:
			if (r as Rect2).has_area() and Rect2(q, sz).intersects((r as Rect2).grow(-tight)):
				return false
		return true
	var clear := func(q: Vector2, tight: float) -> bool:
		return clear_in.call(q, tight, block) and clear_in.call(q, tight, soft)
	if prefer != Vector2.INF:
		var qp: Vector2 = fit.call(prefer)
		if clear_in.call(qp, 0.0, block):
			return qp
	var order: Array = []
	if prefer != Vector2.INF:
		order.append(prefer)
	order.append_array(cands)
	for c in order:
		var q: Vector2 = fit.call(c)
		if clear.call(q, 0.0):
			return q
	clear_spot_scans += 1
	var want: Vector2 = fit.call(cands[0] if not cands.is_empty() else (vs - sz) * 0.5)
	var pick := Vector2.INF
	var best := INF
	var step := ScreenLayout.dp(6.0)
	var yy := m
	while yy <= vs.y - sz.y - m + 0.5:
		var xx := m
		while xx <= vs.x - sz.x - m + 0.5:
			var q2 := Vector2(xx, yy)
			if q2.distance_to(want) < best and clear.call(q2, ScreenLayout.dp(4.0)):
				best = q2.distance_to(want)
				pick = q2
			xx += step
		yy += step
	if pick == Vector2.INF and not static_only:
		# review round S verify: no spot clears everything (a wide painted-envelope card in the middle of the view with the dock
		# at the corner): the card may then cover a HUD panel's edge, but never Asa or the guest: the nearest spot clear of
		# those two (it used to fall back to the first candidate, on top of her)
		var hard: Array = []
		if not fr.is_empty():
			hard.append((fr[0] as Rect2).grow(ScreenLayout.dp(6)))
		if gq != null and str(gq.kind) != "" and gq.has_method("screen_rect"):
			var gr2: Rect2 = gq.screen_rect()
			if gr2.has_area():
				hard.append(gr2.grow(ScreenLayout.dp(6)))
		var best2 := INF
		yy = m
		while yy <= vs.y - sz.y - m + 0.5:
			var xx2 := m
			while xx2 <= vs.x - sz.x - m + 0.5:
				var q3 := Vector2(xx2, yy)
				if q3.distance_to(want) < best2 and clear_in.call(q3, ScreenLayout.dp(4.0), hard):
					best2 = q3.distance_to(want)
					pick = q3
				xx2 += step
			yy += step
	return (pick if pick != Vector2.INF else want).floor()

func submit_name(raw: String) -> void:
	var kind := name_kind
	close_name_prompt()
	if kind == "" or raw.strip_edges() == "":
		return
	var first_name := named.filter(func(n): return str(n[0]) == kind).is_empty()
	named.append([kind, raw.strip_edges()])
	if main.room_companion != null:
		main.room_companion.set_guest_name(kind, raw)
	var ctl = _ctl()
	if ctl != null:
		ctl.say_pool("guest_named", [raw.strip_edges().substr(0, 16)])
		# round G (art p8_v3): naming a guest for the first time makes Asa shy
		if first_name and ctl.has_method("react_shy"):
			ctl.react_shy("name")

func close_name_prompt() -> void:
	if name_prompt != null:
		name_prompt.visible = false
	name_kind = ""

# ---------------------------------------------------------------- treat / sit with the guest

func _guest_staying() -> bool:
	var g = main.room_guests if main != null else null
	return g != null and g.phase == "stay" and g.kind != ""

var _story_place_t := 0.0
func _process(_delta: float) -> void:
	if name_prompt_up():
		place_name_prompt()
	_park_story_card()   # round I UX: the card keeps ONE slot while open (no re-placing)
	_tick_guest_bar()
	_tick_play_hold(_delta)
	_tick_clue2(_delta)
	if play_up():
		place_play()

func _tick_guest_bar() -> void:
	var show: bool = _guest_staying() and not main.bubbles_hidden() and not name_prompt_up() and not story_card_up()
	if main != null and main.room_r2 != null and main.room_r2.is_busy():
		show = false
	# round H UX 1: an onboarding tip owns the screen while it is open
	if main != null and main.room_hud != null and main.room_hud.tip_panel != null and main.room_hud.tip_panel.visible:
		show = false
	if play_up():
		show = false
	if show:
		var key := "%s|%d" % [main.room_guests.kind, int(main.room_guests.visits.get(main.room_guests.kind, 0))]
		if key != _stay_key:
			_stay_key = key
			_guest_done = {}
			play_round = 1
			play_streak = 0
			_play_stay = key
			_sync_play_chip()
			_bar_kind = ""
			_clue_pending = true
		show = not (_guest_done.has("treat") and _guest_done.has("sit") and _guest_done.has("play"))
	if not show:
		if guest_bar != null:
			guest_bar.visible = false
		if bar_tail != null:
			bar_tail.visible = false
		return
	if guest_bar == null:
		_build_guest_bar()
	var kind := str(main.room_guests.kind)
	if kind != _bar_kind:
		_fill_guest_bar(kind)
	# Round G UX 6: off screen -> no bar; the HUD points at the guest from the edge instead.
	var gr: Rect2 = main.room_guests.screen_rect()
	var vs := _view()
	if gr.has_area() and not Rect2(Vector2.ZERO, vs).intersects(gr):
		guest_bar.visible = false
		if bar_tail != null:
			bar_tail.visible = false
		if not guest_offscreen:
			guest_offscreen = true
			if main.room_hud != null:
				main.room_hud.point_at(func(): return main.room_guests.head_point() if main.room_guests != null and main.room_guests.kind != "" else null)
		return
	guest_offscreen = false
	# review round Q: tween the bar in (the r16 movie popped it on at frame 8411)
	if not guest_bar.visible:
		guest_bar.visible = true
		if not bool(main.get("reduced_motion") if main != null else false):
			# review round R tech 2: mark the start of the fade (bar_settle still logs when it ends)
			UiFade.note("guest_bar")
			guest_bar.modulate.a = 0.0
			var tw: Tween = guest_bar.create_tween()
			tw.tween_property(guest_bar, "modulate:a", 1.0, 0.35).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_OUT)
			tw.finished.connect(func(): UiFade.mark("bar_settle"))
		else:
			guest_bar.modulate.a = 1.0
	else:
		guest_bar.visible = true
	var treats_row := guest_bar.get_node("Treats")
	for b in treats_row.get_children():
		(b as Button).disabled = _guest_done.has("treat")
	(guest_bar.get_node("Acts/Sit") as Button).disabled = _guest_done.has("sit")
	(guest_bar.get_node("Acts/Play") as Button).disabled = _guest_done.has("play")
	_fade_used_chips()
	# review round K UX 1: always bottom-left (one row of 5 chips when it fits, else 2 rows at the
	# left edge), at every density
	guest_bar.position = layout_bar(vs, gr)
	guest_bar_side = "dock"
	guest_bar_below = false
	if bar_tail != null:
		bar_tail.visible = false
	_sync_fed(kind)
	if _clue_pending:
		_clue_pending = false
		give_clue(kind)

const BAR_INSET_DP := 24.0
var bar_spot := ""                   # tests: "bottom_left" / "left_mid" / "free"
## Review round K UX 1: one row of all chips if it fits in the left 62 % of the screen, else two
## rows aligned to the left edge; then the fixed bottom-left spot. Returns the bar's position.
const BAR_ROW_FRAC := 0.62
const BAR_DOCK_GAP_DP := 16.0          # review round P UX P1 1: the bar ends >= 16 dp before the dock
## Review round P UX P1 1: the guest bar's ONE zone: the bottom-left of the screen, from the left
## inset to 16 dp before the dock's left edge (the dock sits bottom-right), above the bottom inset.
func bar_zone(vs: Vector2) -> Rect2:
	var inset := ScreenLayout.dp(BAR_INSET_DP)
	var right := vs.x * BAR_ROW_FRAC
	var hud = main.room_hud
	if hud != null and hud.dock != null and hud.dock.is_visible_in_tree():
		var dr: Rect2 = hud.dock_rect()
		if dr.has_area() and dr.end.y > vs.y * 0.6 and dr.position.x > vs.x * 0.3:
			right = minf(right, dr.position.x - ScreenLayout.dp(BAR_DOCK_GAP_DP))
	var top := _hud_top() + inset * 0.5
	return Rect2(inset, top, maxf(0.0, right - inset), maxf(0.0, vs.y - inset - top))

var bar_mode := ""                    # tests: "row" / "rows" / "compact" / "compact_rows"
## Review round K UX 1 / round P UX P1 1: one row of all chips if it fits the zone, else two rows,
## else the compact bar (treats folded); always at the left edge inside bar_zone (bottom-left first,
## then up the left edge when Asa / the guest stand there). Returns the bar's position.
func layout_bar(vs: Vector2, gr := Rect2()) -> Vector2:
	var zone := bar_zone(vs)
	var keep_open := _treats_open and bar_compact   # (the compact bar's treats row, opened by a tap)
	var modes: Array = ["compact"] if keep_open else ["row", "rows", "compact"]
	for bottom_only in [true, false]:
		var got = _bar_try(modes, keep_open, zone, vs, gr, bottom_only)
		if got != null:
			return got
	var best = _bar_best
	# nothing is clear: the narrowest layout, kept inside the zone (never over the dock / an edge)
	if best == null:
		return guest_bar.position
	var mode2: String = best[2]
	var sz2 := _bar_measure(mode2, keep_open)
	bar_mode = mode2
	var p: Vector2 = best[0]
	p.x = clampf(p.x, zone.position.x, maxf(zone.position.x, zone.end.x - sz2.x))
	p.y = clampf(p.y, zone.position.y, maxf(zone.position.y, zone.end.y - sz2.y))
	return p.floor()

## The bar's size for [mode] ("row": both rows side by side, "rows": stacked, "compact": treats
## folded; [wrap_w] > 0 caps each flow row at that width so its chips wrap onto more lines).
func _bar_measure(mode: String, keep_open: bool, wrap_w := 0.0) -> Vector2:
	var compact := mode.begins_with("compact")
	if compact:
		_treats_open = keep_open
	_set_compact(compact)
	# fed today: no treats row and no "treats" fold (as _sync_fed shows it), so it is not measured
	var kind := str(main.room_guests.kind) if main.room_guests != null else ""
	if kind != "" and fed_today(kind):
		guest_bar.get_node("Treats").visible = false
		var fold = guest_bar.get_node("Acts").get_node_or_null("Fold")
		if fold != null:
			fold.visible = false
	guest_bar.vertical = (mode != "row") or (compact and _treats_open)
	for rn in ["Treats", "Acts"]:
		var row := guest_bar.get_node(rn) as Control
		row.custom_minimum_size.x = 0.0
		if wrap_w > 0.0 and row.visible:
			var nat := 0.0
			var cs := row.get_children()
			for c in cs:
				if (c as Control).visible:
					nat += (c as Control).get_combined_minimum_size().x + ScreenLayout.dp(8)
			row.custom_minimum_size.x = minf(maxf(0.0, nat - ScreenLayout.dp(8)), wrap_w)
		else:
			var nat2 := 0.0
			for c in row.get_children():
				if (c as Control).visible:
					nat2 += (c as Control).get_combined_minimum_size().x + ScreenLayout.dp(8)
			row.custom_minimum_size.x = maxf(0.0, nat2 - ScreenLayout.dp(8))   # one line: the full width
		row.size.x = maxf(row.custom_minimum_size.x, row.get_combined_minimum_size().x)
		row.notification(Container.NOTIFICATION_SORT_CHILDREN)   # the flow's height for this width, now
		row.update_minimum_size()
	guest_bar.reset_size()
	var sz := guest_bar.get_combined_minimum_size()
	guest_bar.size = sz
	return sz

var _bar_best = null
## One pass of layout_bar: the first layout (row, 2 rows, compact) that fits the zone at a clear spot.
func _bar_try(modes: Array, keep_open: bool, zone: Rect2, vs: Vector2, gr: Rect2, bottom_only: bool):
	if bottom_only:
		_bar_best = null
	for mode in modes:
		var sz := _bar_measure(mode, keep_open)
		if sz.x > zone.size.x + 0.5 and mode != "compact" and mode != "compact_rows":
			continue
		var at := fixed_bar_pos(sz, vs, gr, bottom_only)
		if OS.get_environment("ASAHOME_BAR_DEBUG") == "1":
			print("BAR_DEBUG try ", mode, " bottom_only=", bottom_only, " sz=", sz, " at=", at, " spot=", bar_spot)
		if bar_spot != "free" and at.x + sz.x <= zone.end.x + 0.5:
			bar_mode = mode
			return at
		# review round P UX P1 1: wrap the rows to the room left of what blocks the bottom-left spot
		if bottom_only and mode != "row":
			var w := sz.x
			for it in 4:
				var lim := _bar_wrap_limit(Rect2(Vector2(zone.position.x, zone.end.y - sz.y), sz), gr)
				if lim < 0.0 or lim >= w - 0.5:
					break
				w = floorf(lim)
				sz = _bar_measure(mode, keep_open, w)
				if OS.get_environment("ASAHOME_BAR_DEBUG") == "1":
					var parts := []
					for c in guest_bar.get_children():
						parts.append("%s:%s:%s" % [c.name, (c as Control).visible, (c as Control).get_combined_minimum_size()])
					print("BAR_DEBUG wrap w=", w, " sz=", sz, " ", parts)
				if sz.x > w + 1.5:
					break   # a single chip is wider than the room left
				at = fixed_bar_pos(sz, vs, gr, true)
				if bar_spot != "free" and at.x + sz.x <= zone.end.x + 0.5:
					bar_mode = mode + "_wrap"
					return at
		if not bottom_only and (_bar_best == null or sz.x < (_bar_best[1] as Vector2).x):
			_bar_best = [at, sz, mode]
	return null

## The widest the bar at [r] may be so Asa / the guest / a HUD panel it hits stay clear (-1: none hit).
func _bar_wrap_limit(r: Rect2, gr: Rect2) -> float:
	var lim := -1.0
	var hits: Array = []
	var fr: Array = main.focus_rects() if main.has_method("focus_rects") else []
	if not fr.is_empty():
		hits.append((fr[0] as Rect2).grow(ScreenLayout.dp(6)))
	if gr.has_area() and main.room_guests != null:
		var gx: float = main.room_guests.head_point().x
		hits.append(Rect2(gx - gr.size.x * 0.3, gr.position.y, gr.size.x * 0.6, gr.size.y))
	var tall := Rect2(r.position.x, r.position.y - r.size.y * 2.0, r.size.x, r.size.y * 3.0)   # (it grows taller as it wraps)
	for h in hits:
		var hr := h as Rect2
		if hr.intersects(tall) and hr.position.x > r.position.x + ScreenLayout.dp(60):
			var w := hr.position.x - ScreenLayout.dp(8) - r.position.x
			lim = w if lim < 0.0 else minf(lim, w)
	return lim

func fixed_bar_pos(sz: Vector2, vs: Vector2, gr: Rect2, bottom_only := false) -> Vector2:
	var inset := ScreenLayout.dp(BAR_INSET_DP)
	var bottom := vs.y - inset
	var occ: Array = []
	if main.room_hud != null:
		var own := guest_bar.get_global_rect() if guest_bar != null else Rect2()
		for r in main.room_hud.occupied_rects(false):   # round K UX 1: HUD panels only
			if not (r as Rect2).is_equal_approx(own):
				occ.append(r)
	# round O UX B (1.83 capture): the project chip is a HUD panel too (guest_bar x project)
	var rjc = main.get("room_round_j")
	if rjc != null:
		var chip = rjc.get("project_chip")
		if chip is Control and is_instance_valid(chip) and (chip as Control).is_visible_in_tree():
			occ.append((chip as Control).get_global_rect().grow(ScreenLayout.dp(4)))
	# review round K UX 1: the spot is fixed (bottom-left, else left-middle, both at the left edge);
	# HUD panels, Asa and the guest's BODY (not its padded sprite rect) move it up the left edge
	var block: Array = []
	var fr: Array = main.focus_rects() if main.has_method("focus_rects") else []
	if not fr.is_empty():
		block.append((fr[0] as Rect2).grow(ScreenLayout.dp(6)))
	# round K wrap-up: the prop Asa uses (sofa, bed, desk) too, but only as a preference: when it
	# blocks every left-edge spot the bar stays at the edge rather than float into the room
	var props: Array = fr.slice(1)
	props.append_array(door_avoid_rects())   # review round N UX P1 4: the bar prefers to keep off the door too
	if gr.has_area() and main.room_guests != null:
		var gx: float = main.room_guests.head_point().x
		block.append(Rect2(gx - gr.size.x * 0.3, gr.position.y, gr.size.x * 0.6, gr.size.y))
	# above whatever HUD panel sits in the bottom-left column (the dock)
	var x := inset
	for o in occ:
		var orr := o as Rect2
		if orr.has_area() and orr.position.x < x + sz.x and orr.end.x > x and orr.end.y > vs.y * 0.6:
			bottom = minf(bottom, orr.position.y - ScreenLayout.dp(10))
	var cands := {"bottom_left": Vector2(x, bottom - sz.y), "left_mid": Vector2(x, floor((vs.y - sz.y) * 0.5)),
		"left_high": Vector2(x, _hud_top() + inset * 0.5)}
	# review round O P2 7: the right edge too (above the dock), and while Asa works on the left half
	# the bar docks on the right, away from her
	var xr := vs.x - inset - sz.x
	var bottom_r := vs.y - inset
	for o in occ:
		var orr := o as Rect2
		if orr.has_area() and orr.position.x < xr + sz.x and orr.end.x > xr and orr.end.y > vs.y * 0.6:
			bottom_r = minf(bottom_r, orr.position.y - ScreenLayout.dp(10))
	cands["right_mid"] = Vector2(xr, floor((vs.y - sz.y) * 0.5))
	cands["bottom_right"] = Vector2(xr, bottom_r - sz.y)
	cands["right_high"] = Vector2(xr, _hud_top() + inset * 0.5)
	# review round P UX P1 1: the bar keeps to its one zone (the left edge, bottom-left first); the
	# right-edge spots of round O moved it to a new place at each density
	var order := ["bottom_left", "left_mid", "left_high"]
	# review round P UX P1 1: the bottom-left spot only moves for Asa / the guest / a HUD panel
	# (a prop or the door behind the bar does not send it up the edge onto the door)
	var passes: Array = [[block + occ, ["bottom_left"]]]
	if not bottom_only:
		passes = [[block + occ, ["bottom_left"]], [block + props + occ, ["left_mid", "left_high"]], [block + occ, ["left_mid", "left_high"]]]
	for pz in passes:
		var blockers: Array = pz[0]
		for k in pz[1]:
			var c: Vector2 = cands[k]
			var rr := Rect2(c, sz)
			var ok := c.y >= _hud_top() + inset * 0.5 - 0.5   # round N: left_high sits exactly there (float)
			for b in blockers:
				if ok and (b as Rect2).has_area() and rr.intersects(b as Rect2):
					ok = false
					if OS.get_environment("ASAHOME_BAR_DEBUG") == "1":
						print("BAR_DEBUG ", k, " ", rr, " blocked by ", b, " (block ", block, " occ ", occ, ")")
			if ok:
				bar_spot = k
				return c.floor()
	bar_spot = "free"
	if bottom_only:
		bar_free_cost = INF
		return cands["bottom_left"].floor()
	# review round N (1.83 capture): no left-edge spot is clear, so take the spot that covers the
	# least of Asa, the guest, the props and the HUD (place_panel alone landed on Asa)
	if main.room_hud == null:
		return cands["bottom_left"].floor()
	var keep: Array = []
	for i in 6:   # HUD, Asa and the guest weigh most (the bar may graze a prop before it covers them)
		keep.append_array(block)
		keep.append_array(occ)   # (not the toast: it re-places itself off the bar)
	keep.append_array(props)
	if main.has_method("card_rects"):
		for c in main.card_rects():
			if not (c as Rect2).is_equal_approx(guest_bar.get_global_rect() if guest_bar != null else Rect2()):
				keep.append(c)
	# the HUD's own rects (its toast is left out: the toast moves off the bar)
	if main.room_hud.tier_rect().has_area():
		keep.append(main.room_hud.tier_rect())
	var at: Vector2 = RoomHud.least_cover(cands["bottom_left"], sz, keep, vs, 12.0, 4.0).floor()
	var cost_at := func(p: Vector2) -> float:   # the toast is not counted: it moves off the bar
		var c := 0.0
		for b in keep:
			c += Rect2(p, sz).intersection((b as Rect2).grow(4.0)).get_area()
		return c
	bar_free_cost = cost_at.call(at)
	# review round N (1.83): no flip-flop with the toast (it moved off the bar, the bar off it):
	# a free spot is kept while it is no worse than the new one
	if _free_last_sz == sz and _free_last.x >= 0.0:
		var c_last: float = cost_at.call(_free_last)
		if c_last <= bar_free_cost + 1.0:
			at = _free_last
			bar_free_cost = c_last
	_free_last = at
	_free_last_sz = sz
	return at
var bar_free_cost := 0.0
var _free_last := Vector2(-1, -1)
var _free_last_sz := Vector2.ZERO

## Review round J U3: "đã cho ăn hôm nay" (Kotlin's treats[].fedToday or a treat this stay).
const FED_VI := "Đã cho ăn hôm nay"
const FED_EN := "Fed today"
func fed_today(kind: String) -> bool:
	return _guest_done.has("treat") or bool(treat_entry(kind).get("fedToday", false))

func _sync_fed(kind: String) -> void:
	var fed := fed_today(kind)
	var tr := guest_bar.get_node("Treats")
	# review round P: a compact bar keeps its treats folded (this showed them again after the layout
	# measured the folded bar: the 1.83 capture had the chips over the puppy)
	tr.visible = not fed and ((not bar_compact) or _treats_open)
	var lab: Label = guest_bar.get_node_or_null("Fed")
	if lab == null:
		lab = Label.new()
		lab.name = "Fed"
		lab.text = FED_EN if english else FED_VI
		lab.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		lab.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CARD_MIN))
		lab.add_theme_color_override("font_color", UiKit.PLUM)
		guest_bar.add_child(lab)
		guest_bar.move_child(lab, 0)
	lab.visible = fed

## Round I UX 2: a small tail from the bar to the guest it acts on (the bar is anchored beside
## the guest; no tail when a panel pushed it far away).
var bar_tail: Control = null
var bar_tail_pts := PackedVector2Array()
var bar_back := Rect2()
func _sync_bar_tail(br: Rect2, top: Vector2, gr: Rect2) -> void:
	if bar_tail == null:
		bar_tail = Control.new()
		bar_tail.name = "GuestBarTail"
		bar_tail.mouse_filter = Control.MOUSE_FILTER_IGNORE
		bar_tail.draw.connect(func():
			if bar_back.has_area():   # a soft backing card behind the chips
				var sb := StyleBoxFlat.new()
				sb.bg_color = Color(UiKit.CREAM, 0.92)
				sb.border_color = UiKit.PINK_BORDER
				sb.set_border_width_all(int(maxf(2.0, ScreenLayout.dp(2.0))))
				sb.set_corner_radius_all(int(ScreenLayout.dp(18)))
				bar_tail.draw_style_box(sb, bar_back)
			if bar_tail_pts.size() == 3:
				bar_tail.draw_colored_polygon(bar_tail_pts, UiKit.CREAM)
				bar_tail.draw_polyline(PackedVector2Array([bar_tail_pts[0], bar_tail_pts[2], bar_tail_pts[1]]), UiKit.PLUM, maxf(2.0, ScreenLayout.dp(2.0)), true))
		add_child(bar_tail)
		move_child(bar_tail, 0)
	bar_tail.position = Vector2.ZERO
	bar_tail.size = _view()
	br = br.grow(ScreenLayout.dp(6))
	var to := top if not guest_bar_below else Vector2(top.x, gr.end.y if gr.has_area() else top.y)
	if guest_bar_side == "above":
		to = top
	var w := ScreenLayout.dp(10)
	var reach := ScreenLayout.dp(64)
	var pts := PackedVector2Array()
	if to.y >= br.end.y and to.y - br.end.y < reach:   # bar above the guest
		var x := clampf(to.x, br.position.x + ScreenLayout.dp(28), br.end.x - ScreenLayout.dp(28))
		var tip_y := minf(to.y - ScreenLayout.dp(4), br.end.y + ScreenLayout.dp(12))
		pts = PackedVector2Array([Vector2(x - w, br.end.y - 1.0), Vector2(x + w, br.end.y - 1.0), Vector2(x, tip_y)])
	elif to.y <= br.position.y and br.position.y - to.y < reach:   # bar below the guest
		var x2 := clampf(to.x, br.position.x + ScreenLayout.dp(28), br.end.x - ScreenLayout.dp(28))
		var tip_y2 := maxf(to.y + ScreenLayout.dp(4), br.position.y - ScreenLayout.dp(12))
		pts = PackedVector2Array([Vector2(x2 - w, br.position.y + 1.0), Vector2(x2 + w, br.position.y + 1.0), Vector2(x2, tip_y2)])
	var gc: Rect2 = gr if gr.has_area() else Rect2(top, Vector2.ONE)
	if pts.is_empty() and guest_bar_side == "right" and gc.end.x <= br.position.x and br.position.x - gc.end.x < reach:
		var y := clampf(gc.get_center().y, br.position.y + ScreenLayout.dp(20), br.end.y - ScreenLayout.dp(20))
		pts = PackedVector2Array([Vector2(br.position.x + 1.0, y - w), Vector2(br.position.x + 1.0, y + w), Vector2(maxf(gc.end.x + ScreenLayout.dp(4), br.position.x - ScreenLayout.dp(12)), y)])
	elif pts.is_empty() and guest_bar_side == "left" and gc.position.x >= br.end.x and gc.position.x - br.end.x < reach:
		var y2 := clampf(gc.get_center().y, br.position.y + ScreenLayout.dp(20), br.end.y - ScreenLayout.dp(20))
		pts = PackedVector2Array([Vector2(br.end.x - 1.0, y2 - w), Vector2(br.end.x - 1.0, y2 + w), Vector2(minf(gc.position.x - ScreenLayout.dp(4), br.end.x + ScreenLayout.dp(12)), y2)])
	bar_tail_pts = pts
	bar_back = br
	bar_tail.visible = guest_bar != null and guest_bar.visible
	bar_tail.queue_redraw()

func bar_tail_shown() -> bool:
	return bar_tail != null and bar_tail.visible and bar_tail_pts.size() == 3

## Round I GAME 2: no literal hint. When the bar first shows for a stay the guest sniffs at the
## treats (a little lean + a sniff puff by the chips) and Asa says Kotlin's riddle about this week's
## favourite; a wrong treat brings Kotlin's softer second clue (its line).
var _clue_pending := false
var clues_said: Array = []          # tests: [kind, riddle]
var sniffs := 0
## Round L game P2 5: the first clue is only the guest's behaviour (a sniff, NO lean toward the
## answer); after CLUE2_WAIT_S without a treat Asa says Kotlin's clue2 and only then the guest
## leans toward its favourite on the floor.
const CLUE2_WAIT_S := 12.0
var clue2_wait := -1.0
var clue2_said := 0                  # tests
func give_clue(kind: String) -> bool:
	var e := treat_entry(kind)
	var clue := str(e.get("clueEn" if english else "clue", ""))
	_sniff(false)
	clue2_wait = CLUE2_WAIT_S if str(e.get("clue2En" if english else "clue2", "")) != "" else -1.0
	if clue == "":
		return false
	var ctl = _ctl()
	if ctl == null or ctl.speech == null or ctl.away:
		return false
	clues_said.append([kind, clue])
	ctl.speech.say(clue, ctl.asa)
	return true

## The second hint: its own text (never the first clue again), then the lean.
func give_clue2(kind: String) -> bool:
	clue2_wait = -1.0
	if not _guest_staying() or _guest_done.has("treat"):
		return false
	var e := treat_entry(kind)
	var c2 := str(e.get("clue2En" if english else "clue2", ""))
	if c2 == "":
		return false
	var ctl = _ctl()
	if ctl != null and ctl.speech != null and not ctl.away:
		ctl.speech.say(c2, ctl.asa)
	clues_said.append([kind, c2])
	clue2_said += 1
	_sniff(true)
	return true

func _tick_clue2(delta: float) -> void:
	if clue2_wait < 0.0:
		if watch_cue != null and is_instance_valid(watch_cue) and watch_cue.visible:
			watch_cue.visible = false
		return
	if not _guest_staying() or _guest_done.has("treat"):
		clue2_wait = -1.0
		_sync_watch_cue()
		return
	clue2_wait -= delta
	if clue2_wait <= 0.0:
		give_clue2(str(main.room_guests.kind))
	_sync_watch_cue()

## Review round M P2 7: after a wrong first treat the treats come back for one more try, the guest
## now leaning toward its favourite (the clue2 behaviour).
var retries := 0   # tests
func treat_retry() -> void:
	if not _guest_staying():
		return
	_guest_done.erase("treat")
	retries += 1
	clue2_wait = -1.0
	clue2_said += 1
	_sniff(true)
	_bar_kind = ""   # rebuild the chips (enabled again)
	_tick_guest_bar()

## Review round M P2 7: a small "watch the guest…" cue while clue2's wait runs (the 12 s are not dead).
const T_WATCH_VI := "Để ý bé làm gì nè…"
const T_WATCH_EN := "Watch what it does…"
var watch_cue: Label = null
const WATCH_BG := Color(0.42, 0.24, 0.36, 0.96)
const WATCH_FG := Color(1, 1, 1)
func _sync_watch_cue() -> void:
	var on := clue2_wait > 0.0 and guest_bar != null and guest_bar.visible and not _guest_done.has("treat")
	if on and watch_cue == null:
		watch_cue = Label.new()
		watch_cue.name = "WatchCue"
		watch_cue.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CHIP))
		# review round O UX P3: white on a deep plum pill (the cream pill read low-contrast on the floor)
		watch_cue.add_theme_color_override("font_color", WATCH_FG)
		# review round N P3 9 / UX P2 6: a pill behind the cue (it read faint on the floor)
		var pill := StyleBoxFlat.new()
		pill.bg_color = WATCH_BG
		pill.border_color = Color(1, 0.92, 0.95, 0.95)
		pill.set_border_width_all(1)
		pill.set_corner_radius_all(int(ScreenLayout.dp(12)))
		pill.content_margin_left = ScreenLayout.dp(10)
		pill.content_margin_right = ScreenLayout.dp(10)
		pill.content_margin_top = ScreenLayout.dp(3)
		pill.content_margin_bottom = ScreenLayout.dp(3)
		watch_cue.add_theme_stylebox_override("normal", pill)
		watch_cue.size_flags_horizontal = Control.SIZE_SHRINK_BEGIN
		guest_bar.add_child(watch_cue)
		guest_bar.move_child(watch_cue, 0)
	if watch_cue != null and is_instance_valid(watch_cue):
		watch_cue.text = T_WATCH_EN if english else T_WATCH_VI
		# a soft breathing alpha so the eye goes to the guest, not the text
		# review round N P3 9: never below 0.7
		var a := 0.94 + 0.06 * sin(Time.get_ticks_msec() / 1000.0 * 2.4)
		watch_cue.modulate = Color(1, 1, 1, a if on else 0.0)
		watch_cue.visible = on

func watch_cue_up() -> bool:
	return watch_cue != null and is_instance_valid(watch_cue) and watch_cue.visible

var option_props: Array = []        # review round J G4: the offered treats on the floor
var sniff_target := -1               # tests: the option the guest leaned toward
func _sniff(lean := false) -> void:
	var g = main.room_guests
	if g == null or g.kind == "":
		return
	sniffs += 1
	# review round J G4: the clue is observed: the offered treats lie on the floor in front of the
	# guest and it sniffs toward one of them (Kotlin's treats[].sniff = the favourite's index)
	for n in option_props:
		if is_instance_valid(n):
			n.queue_free()
	option_props = []
	var opts := treat_options(str(g.kind))
	var half: float = g.guest_rect_at(g.pos).size.x * 0.5
	for i in opts.size():
		var pn := TreatProp.make(str(opts[i]), 20.0)
		pn.name = "Option_" + str(opts[i])
		var ox := (float(i) - (opts.size() - 1) * 0.5) * 34.0
		pn.position = g.pos + Vector2(ox - half * 0.2, 22.0 + absf(ox) * 0.12)
		g.add_child(pn)
		option_props.append(pn)
		if is_inside_tree():
			UiKit.free_later(pn, 6.0)
	sniff_target = int(treat_entry(str(g.kind)).get("sniff", -1)) if lean else -1
	if sniff_target >= 0 and sniff_target < option_props.size() and g.has_method("lean_toward"):
		g.lean_toward((option_props[sniff_target] as Node2D).position, 1.4)
	if main.room_juice != null and guest_bar != null:
		var row := guest_bar.get_node_or_null("Treats")
		if row != null and row.get_child_count() > 0:
			var c: Control = row.get_child(0)
			main.room_juice.sparkles(c.get_global_rect().get_center(), 3)
	if main.room_juice != null:   # a sniff puff at the guest's nose too
		main.room_juice.sparkles(g.head_point(), 2)

var guest_offscreen := false
var guest_bar_below := false
var guest_bar_side := "above"   # round I UX 2: above / below / right / left of the guest, or free
var _bar_kind := ""
const TREAT_ICON := {"cat": "fish", "rabbit": "carrot", "bird": "millet", "puppy": "bone", "hamster": "seed", "squirrel": "acorn"}

## The status chips' bottom edge (the bar never sits under them).
func _hud_top() -> float:
	var y := 0.0
	if main != null and main.room_hud != null:
		for r in main.room_hud.occupied_rects(false):
			if (r as Rect2).has_area() and (r as Rect2).position.y < _view().y * 0.2:
				y = maxf(y, (r as Rect2).end.y)
	return y

func guest_bar_up() -> bool:
	return guest_bar != null and guest_bar.visible

## Round H GAME 4: this guest's entry in Kotlin's life.treats (options, hint, visits, moments).
func treat_entry(kind: String) -> Dictionary:
	for e in _life().get("treats", []):
		if typeof(e) == TYPE_DICTIONARY and str(e.get("kind", "")) == kind:
			return e
	return {}

## The 2-3 treats offered to [kind] (ids); one of them is this week's favourite.
func treat_options(kind: String) -> Array:
	var out: Array = []
	for o in treat_entry(kind).get("options", []):
		if typeof(o) == TYPE_DICTIONARY:
			out.append(str(o.get("id", "")))
	if out.is_empty():
		out = [str(TREAT_ICON.get(kind, "seed"))]
	return out.slice(0, 3)

func _treat_name(kind: String, id: String) -> String:
	var n := id
	for o in treat_entry(kind).get("options", []):
		if typeof(o) == TYPE_DICTIONARY and str(o.get("id", "")) == id:
			n = str(o.get("nameEn" if english else "name", id))
	# review round J U3: chip labels in sentence case like "Ngồi cạnh bé" / "Chơi cùng bé"
	return n.substr(0, 1).to_upper() + n.substr(1)

## Round H GAME 4/5: two rows. Treats: the 2-3 options (an active choice; the album hints the
## week's favourite). Acts: "Ngồi cạnh bé" (bond + a talk) and "Chơi cùng bé" (the 3 s play).
func _build_guest_bar() -> void:
	guest_bar = BoxContainer.new()
	guest_bar.vertical = true
	guest_bar.name = "GuestBar"
	guest_bar.add_theme_constant_override("separation", int(ScreenLayout.dp(8)))
	# review round P UX P1 1: flow rows, so the bar can wrap to the width left of Asa / the guest
	# in its bottom-left zone (one line per row at full width, as before)
	var tr := HFlowContainer.new()
	tr.name = "Treats"
	tr.alignment = FlowContainer.ALIGNMENT_BEGIN   # round K UX 1: rows start at the left edge
	tr.add_theme_constant_override("h_separation", int(ScreenLayout.dp(8)))
	tr.add_theme_constant_override("v_separation", int(ScreenLayout.dp(8)))
	guest_bar.add_child(tr)
	var acts := HFlowContainer.new()
	acts.name = "Acts"
	acts.alignment = FlowContainer.ALIGNMENT_BEGIN
	acts.add_theme_constant_override("h_separation", int(ScreenLayout.dp(8)))
	acts.add_theme_constant_override("v_separation", int(ScreenLayout.dp(8)))
	guest_bar.add_child(acts)
	var t := _t()
	for id in ["sit", "play"]:
		var b := _bar_button(str(t[id]), "heart" if id == "sit" else "ball")
		b.name = "Sit" if id == "sit" else "Play"
		b.pressed.connect(sit_with_guest if id == "sit" else play_with_guest)
		acts.add_child(b)
	add_child(guest_bar)

## Round I UX 2: labelled pill chips. No ellipsis overrun (it drops the text from the minimum
## size, so the chips showed only their icons): the chip is as wide as icon + label.
const CHIP_OFF_A := 0.45
## Review round K UX 1: a used chip is a SOLID faded pill (opaque pale background, faded label and
## icon), not the whole chip at alpha 0.45 over the room.
const CHIP_OFF_BG := Color(0.94, 0.91, 0.9, 1.0)
const CHIP_OFF_BORDER := Color(0.8, 0.74, 0.76, 1.0)
const CHIP_OFF_INK := Color(0.62, 0.55, 0.6, 1.0)
func _fade_used_chips() -> void:
	for b in guest_bar.get_node("Treats").get_children() + guest_bar.get_node("Acts").get_children():
		var off := (b as Button).disabled
		(b as Control).modulate = Color.WHITE
		var ic := (b as Node).get_node_or_null("Icon") as CanvasItem
		if ic != null:
			ic.modulate = Color(1, 1, 1, CHIP_OFF_A) if off else Color.WHITE

func _bar_button(text: String, icon: String) -> Button:
	var b := Button.new()
	b.text = text
	b.custom_minimum_size = Vector2(ScreenLayout.touch(96), ScreenLayout.touch(48))
	b.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CARD_MIN))
	b.text_overrun_behavior = TextServer.OVERRUN_NO_TRIMMING
	b.clip_text = false
	UiKit.style_secondary(b, int(ScreenLayout.touch(48) * 0.5))   # a pill
	UiKit.add_press(b)
	var isz := ScreenLayout.dp(24)
	# review round J ART: the hand-drawn guest bar icon (UiBars picks the variant from the real
	# on-screen size once the chip is in the tree); the code-drawn HudIcon stays as the fallback
	var ic: Control
	if not UiBars.available(UiBars.ICON_DIR, "guest_icon_" + icon).is_empty():
		var tr := TextureRect.new()
		tr.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		tr.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
		tr.size = Vector2(isz, isz)
		tr.mouse_filter = Control.MOUSE_FILTER_IGNORE
		tr.set_meta("icon_id", icon)
		tr.texture = UiBars.icon(icon, isz, null)
		tr.ready.connect(func(): tr.texture = UiBars.icon(icon, isz, tr))
		ic = tr
	else:
		ic = HudIcon.make(icon, isz)
		# round K addendum 3: shrimp / chicken draw in the painted icons' style until their art lands
		ic.set_meta("placeholder", icon in HudIcon.PAINTED_PLACEHOLDER)
	ic.name = "Icon"
	b.add_child(ic)
	for st in ["normal", "hover", "pressed", "disabled"]:
		var sb = b.get_theme_stylebox(st)
		if sb is StyleBox:
			sb = (sb as StyleBox).duplicate()
			sb.content_margin_left = maxf(sb.content_margin_left, 0.0) + isz + ScreenLayout.dp(10)
			sb.content_margin_right = maxf(sb.content_margin_right, ScreenLayout.dp(14))
			if st == "disabled" and sb is StyleBoxFlat:
				(sb as StyleBoxFlat).bg_color = CHIP_OFF_BG
				(sb as StyleBoxFlat).border_color = CHIP_OFF_BORDER
			b.add_theme_stylebox_override(st, sb)
	b.add_theme_color_override("font_disabled_color", CHIP_OFF_INK)
	b.resized.connect(func(): ic.position = Vector2(ScreenLayout.dp(10), (b.size.y - isz) * 0.5).floor())
	return b

## Review round O P2 7: the compact guest bar (1.83: no edge spot clears Asa, the guest and the HUD).
var bar_compact := false
var _treats_open := false
var compact_uses := 0   # tests
func _set_compact(on: bool) -> void:
	if guest_bar == null:
		return
	var acts := guest_bar.get_node("Acts")
	var fold: Button = acts.get_node_or_null("Fold")
	if on and fold == null:
		var kind := str(main.room_guests.kind) if main.room_guests != null else ""
		var opts: Array = treat_options(kind) if kind != "" else []
		fold = _bar_button(str(_t()["treat"]), str(opts[0]) if not opts.is_empty() else "heart")
		fold.name = "Fold"
		fold.pressed.connect(func():
			_treats_open = not _treats_open
			_set_compact(true))
		acts.add_child(fold)
		acts.move_child(fold, 0)
	if on and not bar_compact:
		compact_uses += 1
	bar_compact = on
	if not on:
		_treats_open = false
	if fold != null:
		fold.visible = on
		fold.disabled = _guest_done.has("treat")
	guest_bar.get_node("Treats").visible = (not on) or _treats_open

func _fill_guest_bar(kind: String) -> void:
	_bar_kind = kind
	var old_fold = guest_bar.get_node("Acts").get_node_or_null("Fold")
	if old_fold != null:
		old_fold.free()   # its icon is the previous guest's treat
	bar_compact = false
	_treats_open = false
	var tr := guest_bar.get_node("Treats")
	for c in tr.get_children():
		tr.remove_child(c)
		c.queue_free()
	for id in treat_options(kind):
		var b := _bar_button(_treat_name(kind, id), id)
		b.name = "Treat_" + id
		b.pressed.connect(give_treat.bind(id))
		tr.add_child(b)

## A treat for the staying guest; [id] one of its options (default: the first).
func give_treat(id := "") -> bool:
	if not _guest_staying() or _guest_done.has("treat"):
		return false
	var g = main.room_guests
	var kind := str(g.kind)
	if id == "":
		id = treat_options(kind)[0]
	_guest_done["treat"] = true
	_treats_open = false
	treats += 1
	for n in option_props:   # review round J G4: the offered treats make way for the one given
		if is_instance_valid(n):
			n.queue_free()
	option_props = []
	treat_given = id
	g._stay += 15.0   # a treat makes it stay a little longer
	if main.room_juice != null:
		main.room_juice.sparkles(g.head_point(), 8)
	_show_treat(kind, id)
	var ctl = _ctl()
	if ctl != null and ctl.emote != null:
		ctl.emote.pop("heart")
	if main.home_life != null:
		# round H GAME 4: Kotlin says if it is this week's favourite (souvenir + its special line)
		main.home_life.set_local("treat", kind, id)
	elif ctl != null:
		var pool := "treat_" + kind
		ctl.say_pool(pool if AsaLinesG.POOLS.has(pool) else "treat")
	return true

var treat_given := ""
var treat_node: Node2D = null
var treats_shown: Array = []
## The treat, drawn beside the guest for a few seconds.
func _show_treat(kind: String, id := "") -> void:
	var g = main.room_guests
	if g == null:
		return
	if treat_node != null and is_instance_valid(treat_node):
		treat_node.queue_free()
	var icon := id if id != "" else str(TREAT_ICON.get(kind, "seed"))
	treats_shown.append(icon)
	treat_node = TreatProp.make(icon, 22.0)   # round H UX 5: a soft drawn prop, not a HUD glyph
	treat_node.name = "Treat_" + icon
	# review round J U3: in front of the guest's feet and to its side, never under it (0.7 scale art)
	var half: float = g.guest_rect_at(g.pos).size.x * 0.5 if g.has_method("guest_rect_at") else 30.0
	treat_node.position = g.pos + Vector2(-(half + 14.0) * g._face, 10.0)
	g.add_child(treat_node)
	if is_inside_tree():
		var n := treat_node
		UiKit.free_later(n, 4.0)   # round I TECH 2: a node-bound tween (no lambda over a freed node)

## Round H GAME 5: "Ngồi cạnh bé": bond (inside the daily care cap) and that guest's talk opens.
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
	if main.home_life != null:
		main.home_life.set_local("guestSit", str(g.kind), "1")
	elif ctl != null:
		ctl.say_pool("sit_guest")
	return true

## Round H GAME 5: the 3 s play for this species.
var play: GuestPlay = null
var plays_done: Array = []          # tests: [kind, tier]
func play_up() -> bool:
	return play != null and is_instance_valid(play) and play.visible and not play.done

## Review round K: 2-3 rounds a visit with a streak meter (rewards only; Kotlin caps plays a day)
var play_round := 1
var play_streak := 0
var _play_stay := ""
func play_with_guest() -> bool:
	if not _guest_staying() or _guest_done.has("play") or play_up():
		return false
	if _play_stay != _stay_key:
		_play_stay = _stay_key
		play_round = 1
		play_streak = 0
	if play_round >= GuestPlay.ROUNDS:
		_guest_done["play"] = true
	var g = main.room_guests
	g._stay += 15.0
	if play != null and is_instance_valid(play):
		play.queue_free()
	play = GuestPlay.make(str(g.kind), int(g.visits.get(g.kind, 0)) + HomeClock.date_string().hash(), english, play_level(str(g.kind)), play_round)
	play.reduced_motion = main.reduced_motion if main.get("reduced_motion") != null else false
	play.round_i = play_round
	play.streak = play_streak
	play.on_beat_tap = func():
		if main.has_method("_feedback"):
			main._feedback("hit")
		# round L game P3 12: no pet here any more: the guest reacts once Kotlin accepts the play
	play.finished.connect(_on_play_done)
	add_child(play)
	UiFade.fade_in(play, "play_" + str(g.kind))   # review round O UX P2: >= 6 frames in
	# review round J U1: the play runs IN the room next to the guest (no close-up): a world prop
	# (ball / ribbon / hops) and the small painted gauge beside the guest. It waits for the guest's
	# strip to load, the guest wakes (the napping cat too) and Asa turns toward it.
	_start_world_play(g)
	place_play()
	var ctl = _ctl()
	if ctl != null and ctl.speech != null:
		ctl.speech.clear()
	asa_faced = face_guest()
	return true

## Review round J G3: Kotlin's play level for this guest (treats[].playLevel: 0 / 1 at 5+ / 2 at 10+ visits).
func play_level(kind: String) -> int:
	for tt in _life().get("treats", []):
		if typeof(tt) == TYPE_DICTIONARY and str(tt.get("kind", "")) == kind:
			return int(tt.get("playLevel", 0))
	return 0

var play_prop: GuestPlayProp = null
var play_waits := 0                  # tests: plays that waited for the guest's strip
var play_sync_loads := 0             # review round L: plays whose strip had to load synchronously
var _play_wait_t := 0.0
const PLAY_TEX_WAIT_S := 1.5
func _start_world_play(g) -> void:
	if play_prop != null and is_instance_valid(play_prop):
		play_prop.queue_free()
	var ctl = _ctl()
	var side := 1.0
	if ctl != null and ctl.asa != null:
		side = 1.0 if ctl.asa.position.x >= g.pos.x else -1.0
	play_prop = GuestPlayProp.make(play, g.pos, side)
	play_prop.reduced_motion = play.reduced_motion
	if g.has_method("guest_rect_at"):
		var gr: Rect2 = g.guest_rect_at(g.pos)
		if gr.has_area():
			# the pompom at the guest's head (the drawn box has transparent margins; the head point is exact)
			play_prop.ribbon_target = g.pos + Vector2(4.0 * side, -24.0 * RoomGuests.SCALE - float(g.get("nap_lift") if g.get("nap_lift") != null else 0.0))
	g.add_child(play_prop)
	g.play_prop = play_prop
	g.playing = true
	g.napping_live = false
	g.queue_redraw()
	# hold the clock until the strip is in (a lazy species may still be loading)
	var gs = g.get("gs")
	if gs != null and gs.known(str(g.kind)) and not gs.loaded_kind(str(g.kind)):
		gs.request(str(g.kind))
		play.hold = true
		play_waits += 1
		_play_wait_t = 0.0

func _end_world_play() -> void:
	var g = main.room_guests if main != null else null
	if g != null:
		g.playing = false
		g.play_prop = null
		g.play_off = Vector2.ZERO
		g.queue_redraw()
	if play_prop != null and is_instance_valid(play_prop):
		play_prop.queue_free()
	play_prop = null

func _tick_play_hold(delta: float) -> void:
	if not play_up() or not play.hold:
		return
	_play_wait_t += delta
	var g = main.room_guests
	var gs = g.get("gs") if g != null else null
	if gs != null and not gs.loaded_kind(str(g.kind)) and (_play_wait_t >= PLAY_TEX_WAIT_S or gs.deferred.has(str(g.kind))):
		# review round L UX P1-1: never play with an invisible guest. A load still in flight after the
		# wait, or one deferred by the texture cap (another species holds it), loads right now.
		gs.request(str(g.kind), true)
		play_sync_loads += 1
		g.queue_redraw()
	if gs == null or gs.loaded_kind(str(g.kind)) or _play_wait_t >= PLAY_TEX_WAIT_S:
		play.hold = false

## Round I UX 4: Asa looks at the guest she plays with (screen direction -> her facing).
var asa_faced := ""
func face_guest() -> String:
	var ctl = _ctl()
	var g = main.room_guests
	if ctl == null or ctl.asa == null or g == null or g.kind == "":
		return ""
	var a: Vector2 = ctl.asa.get_global_transform_with_canvas().origin
	var d: Vector2 = g.head_point() - a
	var f := ("E" if d.x > 0.0 else "S") if d.y >= -ScreenLayout.dp(10) else ("N" if d.x > 0.0 else "W")
	if ctl.asa.mode == AsaCharacter.Mode.IDLE and ctl.asa.has_method("_set_facing"):
		ctl.asa._set_facing(f)
	return f

var play_near := false   # tests: placed right beside the guest (not moved by the HUD)
var play_side := ""   # tests: "guest" (the guest's side of Asa) / "other"
var play_over_prop := false   # tests: placed in the second pass (over the prop Asa uses)
func place_play() -> void:
	if not play_up():
		return
	play.reset_size()
	var sz := play.get_combined_minimum_size()
	var vs := _view()
	var gr: Rect2 = main.room_guests.screen_rect() if main.room_guests != null else Rect2()
	# review round J U1: small, BESIDE the guest (the side away from Asa), clear of the play itself
	var want := (vs - sz) * 0.5
	if gr.has_area():
		# review round K UX 2: on the GUEST's side (away from Asa), hugging the guest's body (the
		# sprite rect is padded, so its visible half-width is about a third of the rect)
		var gx: float = main.room_guests.head_point().x
		var ctl = main.asa_controller()
		var ax: float = ctl.asa.get_global_transform_with_canvas().origin.x if ctl != null and ctl.asa != null else vs.x * 0.5
		var away := 1.0 if gx >= ax else -1.0
		var half := gr.size.x * 0.32
		var gap := ScreenLayout.dp(10)
		var y := clampf(gr.get_center().y - sz.y * 0.5, ScreenLayout.dp(8), vs.y - sz.y - ScreenLayout.dp(8))
		var fr: Array = main.focus_rects() if main.has_method("focus_rects") else []
		var asa_r: Rect2 = fr[0] if not fr.is_empty() else Rect2()
		var hy: float = main.room_guests.head_point().y
		# the guest's side, the other side (each level with the guest, then raised, then lowered:
		# round L UX P2 5, a guest by the wall or near Asa still gets its gauge beside it), then
		# just above the guest's head
		var gside := gx + half + gap if away > 0.0 else gx - half - gap - sz.x
		var oside := gx - half - gap - sz.x if away > 0.0 else gx + half + gap
		var lo := ScreenLayout.dp(8)
		var hi := vs.y - sz.y - ScreenLayout.dp(8)
		var y_up := clampf(gr.position.y - sz.y * 0.35, lo, hi)
		var y_dn := clampf(gr.end.y - sz.y * 0.65, lo, hi)
		var cands := [Vector2(gside, y), Vector2(oside, y), Vector2(gside, y_up), Vector2(gside, y_dn),
			Vector2(oside, y_up), Vector2(oside, y_dn),
			Vector2(clampf(gx - sz.x * 0.5, lo, vs.x - sz.x - lo), minf(hy, main.room_guests.body_rect().position.y) - sz.y - gap)]
		# above, leaning to either side (one edge over the guest), when the centred one hits Asa
		var top_y := minf(hy, main.room_guests.body_rect().position.y) - sz.y - gap
		for lean_x in [gx + half - sz.x, gx - half]:
			cands.append(Vector2(clampf(lean_x, lo, vs.x - sz.x - lo), top_y))
		want = cands[0]
		var view := Rect2(Vector2.ZERO, vs).grow(-ScreenLayout.dp(8))
		var occ: Array = main.room_hud.occupied_rects(false) if main.room_hud != null else []
		var found := false
		guest_side_blocked = false
		# round L UX P2 5: the prop Asa uses is a preference (like the guest bar, round K wrap-up):
		# a second pass may cover it, never Asa, the guest or the treats
		var all_c: Array = []
		for c in cands:
			all_c.append([c, true])
		for c in cands:
			all_c.append([c, false])
		for cc in all_c:
			var c: Vector2 = cc[0]
			var r := Rect2(c, sz)
			var ok := view.encloses(r) and not (asa_r.has_area() and r.intersects(asa_r))
			# round K wrap-up: also clear of the prop Asa uses and of the guest's own body
			# review round N UX P1 4: the door is a hard keep-out (every pass, every scale)
			for b in (fr.slice(1) if cc[1] else []) + door_avoid_rects() + [main.room_guests.body_rect()] + play_avoid_rects():
				if ok and (b as Rect2).has_area() and (b as Rect2).intersects(r):
					ok = false
			for o in occ:
				if ok and (o as Rect2).has_area() and (o as Rect2).intersects(r):
					ok = false
			if not ok and cands.find(c) in [0, 2, 3]:
				for dr in door_avoid_rects():
					if (dr as Rect2).intersects(r):
						guest_side_blocked = true   # round N UX P1 4: the door took the guest's side
			if ok:
				want = c
				found = true
				play_over_prop = not cc[1]
				break
		var ci := cands.find(want)
		play_side = "above" if ci >= 6 else ("guest" if ci in [0, 2, 3] else "other")
		if found:
			play.position = want.floor()
			play_near = true
			return
		# review round N UX P1 4: nothing beside the guest is clear: the nearest clear spot on a grid
		var keep: Array = door_avoid_rects() + [main.room_guests.body_rect()] + play_avoid_rects() + occ
		if asa_r.has_area():
			keep.append(asa_r)
		var step := maxf(ScreenLayout.dp(16), sz.y * 0.33)
		var best := Vector2.INF
		var best_d := INF
		# first still on the guest's side (its column, any height), then the other side, then anywhere
		for col in [gside, oside]:
			var y2 := view.position.y
			while y2 + sz.y <= view.end.y:
				var r2 := Rect2(Vector2(col, y2), sz)
				var clear2 := view.encloses(r2)
				for b in keep:
					if clear2 and (b as Rect2).has_area() and (b as Rect2).intersects(r2):
						clear2 = false
				var d2 := absf(y2 - y)
				if clear2 and d2 < best_d:
					best_d = d2
					best = Vector2(col, y2)
				y2 += step
			if best != Vector2.INF:
				play_grid += 1
				play.position = best.floor()
				play_near = true
				play_side = "guest" if col == gside else "other"
				return
			if col == gside:
				guest_side_blocked = true   # the door / HUD fill the guest's column at every height
		var yy := view.position.y
		while yy + sz.y <= view.end.y:
			var xx := view.position.x
			while xx + sz.x <= view.end.x:
				var r := Rect2(Vector2(xx, yy), sz)
				var clear := true
				for b in keep:
					if (b as Rect2).has_area() and (b as Rect2).intersects(r):
						clear = false
						break
				if clear:
					var d := Vector2(xx, yy).distance_to(cands[0])
					if d < best_d:
						best_d = d
						best = Vector2(xx, yy)
				xx += step
			yy += step
		if best != Vector2.INF:
			play_grid += 1
			play.position = best.floor()
			play_near = best_d < sz.x * 2.0
			play_side = "grid"
			return
	play_near = false
	play.position = (main.room_hud.place_panel(want, sz, vs) if main.room_hud != null else want).floor()

## Round L UX P2 5: the floor props the gauge keeps off (the treat given, the offered treats), on screen.
func play_avoid_rects() -> Array:
	var out: Array = []
	for n in option_props + [treat_node]:
		if n != null and is_instance_valid(n) and (n as Node2D).is_visible_in_tree() and n.has_method("local_rect"):
			var lr: Rect2 = n.local_rect()
			var xf: Transform2D = (n as Node2D).get_global_transform_with_canvas()
			var a: Vector2 = xf * lr.position
			var b: Vector2 = xf * lr.end
			out.append(Rect2(a.min(b), (b - a).abs()).grow(ScreenLayout.dp(4)))
	return out

var play_grid := 0   # review round N UX P1 4 (tests)
var guest_side_blocked := false   # tests: no clear spot in the guest's column (door / HUD)
## Review round M UX 4 + round N UX P1 4: the door's box on screen; the gauge never covers it.
func door_avoid_rects() -> Array:
	if main.room != null and main.room.has_method("door_screen_rects"):
		return main.room.door_screen_rects()
	return []

func _on_play_done(kind: String, tier: String) -> void:
	plays_done.append([kind, tier])
	if play != null and is_instance_valid(play):
		play.visible = false
		play.queue_free()
	_end_world_play()
	# review round K: no optimistic pet either; the guest reacts once Kotlin accepts the play.
	# review round J T3: no optimistic hearts / happy: Kotlin's answer (guest_play / _great, or
	# not_here / played_enough) decides in _on_guest_result
	_play_pending = kind
	_play_pending_tier = tier
	play_streak = play_streak + 1 if tier != "ok" else 0
	var sent := "%s|%d|%d" % [tier, play_round, play_streak]
	play_round += 1
	_sync_play_chip()
	if main.home_life != null:
		main.home_life.set_local("guestPlay", kind, sent)

## The play chip reads "Chơi tiếp (2/3)" between rounds.
func _sync_play_chip() -> void:
	if guest_bar == null:
		return
	var b := guest_bar.get_node_or_null("Acts/Play") as Button
	if b == null:
		return
	var base := str(_t()["play"])
	b.text = base if play_round <= 1 or play_round > GuestPlay.ROUNDS else ("%s (%d/%d)" % [("Chơi tiếp" if not english else "Play again"), play_round, GuestPlay.ROUNDS])

## Round H: Kotlin's answers to the guest bar (the line is the one it chose).
var guest_lines: Array = []         # tests: [kind, line]
var _play_pending := ""
var _play_pending_tier := ""
var play_rejects: Array = []        # tests: reasons Kotlin refused a play for
const PLAY_REJECT_LINE := {"not_here": "Ơ, bé đi mất rồi. Lần sau mình chơi tiếp nha.", "played_enough": "Hôm nay bé chơi đủ rồi, để bé nghỉ chút nha."}
const PLAY_REJECT_LINE_EN := {"not_here": "Oh, the little one has gone. Next time!", "played_enough": "That's enough play for today, let it rest."}
func _on_guest_result(r: Dictionary) -> bool:
	var k := str(r.get("kind", ""))
	var reason := str(r.get("reason", ""))
	if _play_pending != "" and not bool(r.get("accepted", true)) and reason in ["not_here", "played_enough"]:
		play_rejects.append(reason)
		_play_pending = ""
		if reason == "played_enough":
			_guest_done["play"] = true
		var c0 = _ctl()
		var rl := str((PLAY_REJECT_LINE_EN if english else PLAY_REJECT_LINE).get(reason, ""))
		if c0 != null and c0.speech != null and not c0.away and rl != "":
			c0.speech.say(rl, c0.asa)
		return true
	if k in ["guest_play", "guest_play_great"] and _play_pending != "":
		var g0 = main.room_guests
		var c1 = _ctl()
		if g0 != null and g0.kind == _play_pending:
			g0.pet()   # review round K: the guest's reaction waits for Kotlin's yes
		if g0 != null and g0.kind == _play_pending and main.room_juice != null and k == "guest_play":
			main.room_juice.hearts(g0.head_point(), 8 if _play_pending_tier == "great" else 4)
		if c1 != null and c1.asa != null and _play_pending_tier != "ok":
			c1.asa.play_happy()
		_play_pending = ""
	# review round M P2 7: a wrong first treat: Kotlin's line (with clue2) and a second try
	if k == "treat_retry":
		var cr = _ctl()
		var ln := str(r.get("line", ""))
		guest_lines.append([k, ln])
		if cr != null and cr.speech != null and ln != "" and not cr.away and main.guest_line_ok(ln) and not main.work_wins(k):
			cr.speech.say(ln, cr.asa)
		treat_retry()
		return true
	if not k in ["treat_fav", "treat", "guest_sit", "guest_play", "guest_play_great"]:
		return false
	var ctl = _ctl()
	var line := str(r.get("line", ""))
	guest_lines.append([k, line])
	if ctl != null and ctl.speech != null and line != "" and not ctl.away and main.guest_line_ok(line) and not main.work_wins(k):
		ctl.speech.say(line, ctl.asa)
	if k == "treat_fav":
		if ctl != null and ctl.asa != null:
			ctl.asa.play_happy()
		if main.room_juice != null and main.room_guests != null and main.room_guests.kind != "":
			main.room_juice.hearts(main.room_guests.head_point(), 10)
	if k == "guest_play_great" and main.room_juice != null and main.room_guests != null and main.room_guests.kind != "":
		main.room_juice.hearts(main.room_guests.head_point(), 12)   # round I GAME 1: a great play counts
	if k == "guest_sit" and str(r.get("talk", "")) != "" and ctl != null and ctl.emote != null:
		ctl.emote.pop("note")   # a new talk about this guest waits in "Ngồi cùng"
	return true

# ---------------------------------------------------------------- guest tastes

## Round G GAME 1: x2 stay when this week's taste is met (Kotlin's guestTastes stayMult), else 1.
func taste_stay_mult(kind: String) -> float:
	for tt in _life().get("guestTastes", []):
		if typeof(tt) == TYPE_DICTIONARY and str(tt.get("kind", "")) == kind and bool(tt.get("met", false)):
			return float(tt.get("stayMult", 2.0))
	return 1.0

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
	if _on_guest_result(r):
		return
	if str(r.get("kind", "")) in ["xmas_hang", "xmas_star"]:
		return   # round H: those chapters are the Christmas story, not a story beat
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

## Round H UX 1: the story choice steps aside while another panel is open (care menu, Khác…, the
## shop, a tip, the recap, a care moment) and comes back when it closes; it never sits under them.
var story_parked := false
func _story_blocked() -> bool:
	if main == null:
		return false
	if main.get("overlay") != null:   # round I UX: one card at a time, by priority (OverlayArbiter)
		return not main.overlay.may_show("story")
	return false

func _park_story_card() -> void:
	if story_card == null or not is_instance_valid(story_card):
		return
	if story_card.visible and _story_blocked():
		story_card.visible = false
		story_parked = true
	elif story_parked and not _story_blocked():
		story_parked = false
		story_card.visible = true
		if _story_slot_view != _view():
			place_story_card()

func story_card_up() -> bool:
	return story_card != null and story_card.visible

## After the choice's chapter has been read and nothing is picked yet: a card with the options.
## Round G GAME 4: three stories have a second choice at chapter 5 ("choice2", key "<id>#2").
var _card_key := ""
func maybe_story_choice(q: Dictionary) -> bool:
	if _story == "":
		return false
	for which in ["choice", "choice2"]:
		var c = q.get(which, {})
		if typeof(c) != TYPE_DICTIONARY or c.is_empty():
			continue
		var key := _story if which == "choice" else str(c.get("key", _story + "#2"))
		if c.has("picked"):
			if story_card != null and story_card.visible and _card_key == key:
				story_card.visible = false
			continue
		if int(q.get("read", 0)) < int(c.get("at", 99)) or main.modal_up() or story_card_up():
			return false
		if key in choices_sent.map(func(x): return x[0]):
			continue
		_card_key = key
		_build_story_card(str(c.get("ask", "")), c.get("options", []))
		return true
	return false

## Round I UX minor: the story card is smaller (340 wide, tighter margins and rows).
const STORY_W := 340.0
func _build_story_card(ask: String, options: Array) -> void:
	if story_card != null:
		story_card.queue_free()
	story_parked = false
	story_card = PanelContainer.new()
	story_card.name = "StoryChoice"
	var sb := StyleBoxFlat.new()
	sb.bg_color = UiKit.CREAM
	sb.border_color = UiKit.PINK_BORDER
	sb.set_border_width_all(2)
	sb.set_corner_radius_all(22)
	sb.set_content_margin_all(ScreenLayout.dp(12))   # round I: a smaller card
	story_card.add_theme_stylebox_override("panel", sb)
	var v := VBoxContainer.new()
	v.add_theme_constant_override("separation", int(ScreenLayout.dp(6)))
	story_card.add_child(v)
	var l := Label.new()
	l.name = "Ask"
	l.text = ask
	l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	l.custom_minimum_size = Vector2(ScreenLayout.w(STORY_W), 0)
	l.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CARD))
	l.add_theme_color_override("font_color", UiKit.PLUM)
	v.add_child(l)
	for i in options.size():
		var b := Button.new()
		b.name = "Option%d" % i
		b.text = str(options[i])
		b.custom_minimum_size = Vector2(ScreenLayout.w(STORY_W), ScreenLayout.touch(48))
		b.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CARD))
		UiKit.style_primary(b, 18)
		UiKit.add_press(b)
		b.pressed.connect(pick_story_option.bind(i))
		v.add_child(b)
	var later := Button.new()
	later.name = "Later"
	later.text = str(_t()["choice_later"])
	later.custom_minimum_size = Vector2(ScreenLayout.w(STORY_W), ScreenLayout.touch(48))
	later.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CARD))   # same type as the options
	UiKit.style_secondary(later, 18)
	UiKit.add_press(later)
	later.pressed.connect(func(): story_card.visible = false; choices_sent.append([_card_key, -1]))
	v.add_child(later)
	add_child(story_card)
	story_card.reset_size()
	var sz := story_card.get_combined_minimum_size()
	story_card.size = sz
	story_card.position = ((_view() - sz) * 0.5).max(Vector2(16, 16))
	place_story_card()

## Round F UX: centred, then nudged up / sideways off the HUD (dock, its toggle, the chips).
## Round G UX 8: Asa (and the item she talks about) is an obstacle too: the card takes the first
## candidate spot (centre, then left / right of Asa, then above / below) that covers nothing.
var story_dodged_asa := false
var _story_slot_view := Vector2.ZERO
var story_places := 0   # tests: slot choices (one per card unless the view changes)
func place_story_card() -> void:
	if story_card == null:
		return
	var vs := _view()
	var sz := story_card.size
	var m := ScreenLayout.dp(12)
	var obstacles: Array = []
	if main != null and main.room_hud != null:
		for r in main.room_hud.occupied_rects(true):   # round H: the guest, bubbles, badge too
			if (r as Rect2).has_area():
				obstacles.append(r)
		for r in [main.room_hud.toast_rect(), main.room_hud.tier_rect()]:
			if (r as Rect2).has_area():
				obstacles.append(r)
		if main.room_hud.tip_panel != null and main.room_hud.tip_panel.visible:
			obstacles.append(main.room_hud.tip_panel.get_global_rect())
	var asa_rects: Array = main.focus_rects() if main != null and main.has_method("focus_rects") else []
	for r in asa_rects:
		obstacles.append((r as Rect2).grow(m))
	# review round J item 5: at large text scales (1.65) the full card cannot clear Asa and the
	# guest anywhere; it then shrinks (0.86, 0.74) before it accepts covering anyone
	# review round N (1.83 capture): shrinking broke the type rule (card glyphs below the chip's),
	# so first try narrower cards at full type (text wraps, the card grows down), each also with
	# the tight-gap search; scaling stays the last resort
	var best := Vector2.ZERO
	var best_cost := INF
	var used_scale := 1.0
	var used_w := 1.0
	for variant in STORY_VARIANTS:
		var wf: float = variant[0]
		var s: float = variant[1]
		_story_width(wf)
		sz = story_card.size * s
		var r := _story_try(vs, sz, m, obstacles, asa_rects)
		if r[1] > 0.0:
			var lc := RoomHud.least_cover(((vs - sz) * 0.5).max(Vector2(m, m)), sz, obstacles, vs, m, 0.0)
			var lcost := 0.0
			for o in obstacles:
				lcost += Rect2(lc, sz).intersection(o as Rect2).get_area()
			if lcost < r[1]:
				r = [lc, lcost]
		if r[1] < best_cost - 0.5:
			best_cost = r[1]
			best = r[0]
			used_scale = s
			used_w = wf
		if best_cost <= 0.0:
			break
	_story_width(used_w)
	sz = story_card.size * used_scale
	story_card.scale = Vector2(used_scale, used_scale)
	story_scale = used_scale
	story_card.position = best.floor()
	_story_slot_view = vs
	story_places += 1
	story_dodged_asa = not asa_rects.is_empty() and not Rect2(story_card.position, sz).intersects(asa_rects[0])
	story_rect_now = Rect2(story_card.position, sz)

const STORY_SCALES := [1.0, 0.86, 0.74]
const STORY_VARIANTS := [[1.0, 1.0], [0.84, 1.0], [0.72, 1.0], [1.0, 0.86], [1.0, 0.74]]
var story_width := 1.0   # tests: the width factor used
func _story_width(wf: float) -> void:
	story_width = wf
	var w := ScreenLayout.w(STORY_W) * wf
	for c in story_card.find_children("*", "Control", true, false):
		if (c is Label or c is Button) and (c as Control).custom_minimum_size.x > 0.0:
			(c as Control).custom_minimum_size.x = w
			if c is Button:
				(c as Button).autowrap_mode = TextServer.AUTOWRAP_WORD_SMART if wf < 1.0 else (c as Button).autowrap_mode
	story_card.reset_size()
	story_card.size = story_card.get_combined_minimum_size()
var story_scale := 1.0
var story_rect_now := Rect2()   # tests: the placed (scaled) card box

func _story_try(vs: Vector2, sz: Vector2, m: float, obstacles: Array, asa_rects: Array) -> Array:
	var centre := ((vs - sz) * 0.5).max(Vector2(m, m))
	var cands: Array = [centre]
	if not asa_rects.is_empty():
		var a: Rect2 = asa_rects[0]
		cands.append(Vector2(a.position.x - m * 2.0 - sz.x, centre.y))
		cands.append(Vector2(a.end.x + m * 2.0, centre.y))
		cands.append(Vector2(centre.x, a.position.y - m * 2.0 - sz.y))
		cands.append(Vector2(centre.x, a.end.y + m * 2.0))
	cands.append(Vector2(m, centre.y))
	cands.append(Vector2(vs.x - sz.x - m, centre.y))
	cands.append(Vector2(centre.x, m * 6.0))
	cands.append(Vector2(m, m * 6.0))
	cands.append(Vector2(vs.x - sz.x - m, m * 6.0))
	var best := centre
	var best_cost := INF
	for c in cands:
		var at := (c as Vector2).clamp(Vector2(m, m), (vs - sz - Vector2(m, m)).max(Vector2(m, m)))
		var rr := Rect2(at, sz)
		var cost := 0.0
		for o in obstacles:
			cost += rr.intersection(o as Rect2).get_area()
		if cost < best_cost - 0.5:
			best_cost = cost
			best = at
		if cost <= 0.0:
			break
	return [best, best_cost]

func pick_story_option(i: int) -> void:
	var key := _card_key if _card_key != "" else _story
	choices_sent.append([key, i])
	if story_card != null:
		story_card.visible = false
	if main.home_life != null:
		main.home_life.set_local("storyChoice", key, str(i))
	var ctl = _ctl()
	if ctl != null:
		ctl.say_pool("story_choice")
