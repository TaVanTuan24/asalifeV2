## Review round J (engine): the Tết chain's cards (lì xì: one of three envelopes, then the Tết chapter
## with its one choice) and Asa's Tết lines; Asa's monthly project (a small stage chip, and Asa working
## at it by herself in the project's hours with an existing prop + pose + emote); the rain frog in the
## garden; big wins play delight; the album moment's auto photo in the guest close-up.
class_name RoomRoundJ
extends CanvasLayer

const T_VI := {"lixi_title": "Lì xì đầu năm", "lixi_sub": "Bạn chọn một phong bao nha", "lixi_hint": "Chạm để mở", "lixi_got": "Asa được +%d xu!", "lixi_opening": "Đang mở…",
	"chapter_ok": "Ừ, mình cùng làm nha",
	"project": "Dự án của Asa: %s", "stage": "%s (%d/%d)", "coins": "+%d xu ✦", "gift": "Asa tặng bạn", "gift_ok": "Cảm ơn Asa"}
const T_EN := {"lixi_title": "New Year lucky money", "lixi_sub": "Pick an envelope", "lixi_hint": "Tap to open", "lixi_got": "Asa got +%d coins!", "lixi_opening": "Opening…",
	"chapter_ok": "Let's do it",
	"project": "Asa's project: %s", "stage": "%s (%d/%d)", "coins": "+%d coins ✦", "gift": "A gift from Asa", "gift_ok": "Thank you, Asa"}
## Review round Q ART P2 / UX P2: painted envelopes are 1.5× the old dp(96)×touch(120) hit target.
const ENV_SCALE := 1.5

var main
var english := false
var tet := {}
var project := {}
var rain_visitor := {}
var lixi_card: PanelContainer
var chapter_card: PanelContainer
var project_chip: PanelContainer
var frog: RainFrog = null
# tests
var lixi_picks: Array = []
var tet_choices: Array = []
var tet_lines_said: Array = []
var project_moves: Array = []
var work_sessions := 0
var delights := 0
var moment_photos: Array = []
var frog_taps := 0
var _chip_t := 0.0
var _work_status_t := 0.0
## Review round M P1 1 / P1 3: the live session after an open, and the project line that lasts as long
## as Asa's work interaction (not a fixed 90 s)
const LIVE_DELAY_S := 4.0
const WORK_LINE_MAX_S := 180.0   # a safety cap if the interaction never reports its end
const WORK_LINE_POSE_S := 8.0    # a pose with no furniture interaction (react / watering)
var _forced_day := ""
var _forced_pending := false
var _work_pid := ""
var forced_sessions := 0   # tests
var away_shown := ""     # review round L: "date|slots" of the away line already said
var away_said := ""
var _work_t := 0.0
var _said_day := ""
var _last_stage := -1
var _lixi_local := -1
var _choice_local := -1
## Review round K: a project slot runs once per (date, hour), not every 20 s through the hour.
var worked_slots := {}       # "date|hour" -> true (seeded from Kotlin's project.worked)
var slot_sends: Array = []   # tests: hours sent as LOCAL_SET project work
var project_prop: ProjectProp = null
## Review round K (game 6 / UX 4): the picked envelope opens and reveals the coins before the card
## closes (REVEAL_S after the result; at once with reduced motion); envelope sprites drop in later.
const REVEAL_S := 1.3
const ENV_DIR := "res://assets/tet_lixi/"   # lixi_envelope_<i>_<k>x.png / lixi_envelope_<i>_open_<k>x.png
var revealing := -1          # the envelope opening (-1: none)
var reveal_t := -1.0         # seconds left of the reveal once the coins are known
var reveal_coins := 0
var _reveal_story: Array = []
var reveals := 0             # tests
var envelope_sprites := 0    # tests: envelopes drawn from sprites

func setup(p_main) -> void:
	main = p_main

func _ready() -> void:
	layer = 21

func _t() -> Dictionary:
	return T_EN if english else T_VI

func _ctl():
	return main.asa_controller() if main != null else null

# ---------------------------------------------------------------- life
func on_life(l: Dictionary) -> void:
	tet = l.get("tet", {}) if typeof(l.get("tet", {})) == TYPE_DICTIONARY else {}
	project = l.get("project", {}) if typeof(l.get("project", {})) == TYPE_DICTIONARY else {}
	rain_visitor = l.get("rainVisitor", {}) if typeof(l.get("rainVisitor", {})) == TYPE_DICTIONARY else {}
	today_beat = l.get("today", {}) if typeof(l.get("today", {})) == TYPE_DICTIONARY else {}
	if tet.has("lixi"):
		_lixi_local = int(tet["lixi"])
	var st := int(project.get("stage", 0))
	if _last_stage < 0:
		_last_stage = st
	var today := HomeClock.date_string()
	for h in (project.get("worked", []) if project.get("worked") is Array else []):
		worked_slots["%s|%d" % [today, int(h)]] = true
	_sync_frog()
	sync_rug_trace()
	sync_project_prop()
	# review round L: Kotlin credited the slots that passed while the app was closed; Asa says so once
	var away := int(project.get("awaySlots", 0))
	var akey := "%s|%d" % [today, away]
	if away > 0 and akey != away_shown:
		away_shown = akey
		away_said = str(project.get("awayLineEn" if english else "awayLine", ""))
		if away_said != "":
			_say_away.call_deferred()
	# review round M P1 1: a once-a-day player sees Asa work: the current hour's slot (Kotlin left it to
	# us) is worked live a moment after the open; with no live slot, an open that credited slots plays
	# one forced session (no extra point) after the away line
	# review round N P1 3: a finish credited while the player was away is staged on this open
	if bool(project.get("finalePending", false)) and str(project.get("month", "")) not in finale_months:
		_finale_pending = true
		_work_t = minf(_work_t, LIVE_DELAY_S)
	var live := int(project.get("liveSlot", -1))
	if live >= 0 and not worked_slots.has("%s|%d" % [today, live]):
		_work_t = minf(_work_t, LIVE_DELAY_S)
		_live_pending = true
		_live_age = 0.0
	elif away > 0 and _forced_day != today and not bool(project.get("done", false)):
		_forced_day = today
		_forced_pending = true
		_forced_age = 0.0
		_work_t = minf(_work_t, LIVE_DELAY_S)
	elif bool(project.get("done", false)) and project.get("side") is Dictionary and not (project["side"] as Dictionary).is_empty() and _forced_day != today:
		# review round O P1 2: after the finish, the open-time session is the side project (once a
		# day; it waits for the finish moment when that is still to play)
		_forced_day = today
		_forced_pending = true
		_forced_age = 0.0
		_work_t = minf(_work_t, LIVE_DELAY_S)

func lixi_open() -> bool:
	return bool(tet.get("lixiOpen", false)) and _lixi_local < 0

func lixi_up() -> bool:
	return lixi_card != null and is_instance_valid(lixi_card) and lixi_card.visible

func chapter_up() -> bool:
	return chapter_card != null and is_instance_valid(chapter_card) and chapter_card.visible

func _process(delta: float) -> void:
	if main == null:
		return
	_tick_rug_trace(delta)
	_tick_herbs(delta)
	# review round R: a long hitch (one process_frame with delta of several seconds under load) must
	# not eat the whole display time and hide a docked card (r16 Q UX P2 failed that way on the threaded gate).
	_chip_t = maxf(0.0, _chip_t - minf(delta, 0.25))
	if project_chip != null and is_instance_valid(project_chip):
		# review round N UX P1 2: no project card while a dialog (naming a guest, a story card) is open
		# round O UX P2: at the finale one card (the keepsake), not three stacked
		project_chip.visible = _chip_t > 0.0 and not main.bubbles_hidden() and not dialog_open() and not finale_up()
		if project_chip.visible and not chip_docked:
			_chip_off_bubble()   # review round R UX P2: a docked card has ONE home; it never hops off the bubble
	_tick_lixi()
	_keep_off_subject(delta)
	_tick_reveal(delta)
	_tick_tet_line()
	var was_working := _work_status_t > 0.0
	# review round N P1 1: the line holds for as long as Asa really is on the work seat
	if _work_pid != "" and _posed_on(_ctl(), _work_pid):
		_work_status_t = maxf(_work_status_t, delta + 1.0)
	_work_status_t = maxf(0.0, _work_status_t - delta)
	if was_working and _work_status_t <= 0.0:
		_side_now = false
	if was_working and _work_status_t <= 0.0 and main.has_method("_refresh_status"):
		main._refresh_status()   # round L game P2 3: the project line leaves the strip with the work
	_tick_finale(delta)
	_tick_show(delta)
	_prop_vis()
	if _forced_pending:
		_forced_age += delta
	if _live_pending:
		_live_age += delta
	_work_t -= delta
	if _work_t <= 0.0:
		_work_t = 20.0
		if _finale_pending and _free_to_work() and play_finale():
			return
		if _forced_pending and (_finale_pending or finale_up()):
			_work_t = FORCED_RETRY_S   # round O P1 2: the side session comes after the finish moment
		elif _live_pending and not bool(project.get("done", false)):
			# round O: the open's live slot is not pushed out 20 s by a guest: retry every second,
			# and from LIVE_WITH_GUEST_S on Asa works alongside the guest (not in a play / r2 moment)
			if maybe_work() or (_live_age >= LIVE_WITH_GUEST_S and _free_but_guest() and maybe_work(false, true)):
				_live_pending = false
			elif _live_age > LIVE_GIVE_UP_S:
				_live_pending = false   # the hour went by (or the slot was worked): back to the 20 s beat
			else:
				_work_t = LIVE_RETRY_S
		elif not maybe_work() and _forced_pending:
			# review round N P2 7: a guest at the open no longer pushes the session out by 20 s steps:
			# retry every 5 s, and from FORCED_WITH_GUEST_S on Asa works alongside the guest scene
			# (not during a play or a busy r2 moment)
			if _free_to_work() or (_forced_age >= FORCED_WITH_GUEST_S and _free_but_guest()):
				_forced_pending = false
				forced_sessions += 1
				maybe_work(true)
			else:
				_work_t = FORCED_RETRY_S

## Round L: the lì xì / chapter card keeps off the scene's subject (the Tết tray) while it is up:
## the camera may still be easing or following Asa after the card took its slot, so the tray can
## slide under it; the card then re-takes a slot (a short glide, a snap with reduced motion).
const SUBJECT_CHECK_S := 0.2
var _subject_t := 0.0
var subject_moves := 0   # tests
func _keep_off_subject(delta: float) -> void:
	_subject_t -= delta
	if _subject_t > 0.0:
		return
	_subject_t = SUBJECT_CHECK_S
	var ov = main.get("overlay")
	if ov == null:
		return
	for pair in [[lixi_card, "lixi"], [chapter_card, "lixi"]]:   # (the chapter takes the lì xì slot)
		var card = pair[0]
		if card == null or not is_instance_valid(card) or not card.visible:
			continue
		var cr: Rect2 = (card as Control).get_global_rect()
		var hit := false
		for r in ov.subject_rects():
			if (r as Rect2).has_area() and cr.intersects((r as Rect2).grow(ScreenLayout.dp(6))):
				hit = true
		if not hit:
			continue
		ov.release(str(pair[1]))
		var vs: Vector2 = main.get_viewport().get_visible_rect().size
		var to: Vector2
		if main.room_round_f != null and main.room_round_f.has_method("clear_spot"):
			# review round R: the same picker as _place (the card's spot is one thing, not two systems)
			var bottom := vs.y - ScreenLayout.dp(16)
			if main.room_hud != null and main.room_hud.dock != null and main.room_hud.dock.is_visible_in_tree():
				bottom = minf(bottom, main.room_hud.dock.get_global_rect().position.y - ScreenLayout.dp(12))
			var w2 := Vector2(floor((vs.x - cr.size.x) * 0.5), floor(maxf(ScreenLayout.dp(16), bottom - cr.size.y)))
			to = _lixi_pick(cr.size, vs, w2, true)
		else:
			to = ov.slot(str(pair[1]), cr.size, vs, cr.position).floor()
		if to.is_equal_approx(cr.position):
			continue
		subject_moves += 1
		if bool(main.get("reduced_motion")) or not is_inside_tree():
			card.position = to
		else:
			create_tween().tween_property(card, "position", to, 0.18).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_OUT)

var lixi_hold := false   # round P UX P2: the capture's tray close-up keeps the card shut
func _tick_lixi() -> void:
	if lixi_up() or chapter_up() or lixi_hold:
		return
	var ov = main.get("overlay")
	if not lixi_open():
		if ov != null:
			ov.want("lixi", false)
		return
	if ov != null:
		ov.want("lixi", true)
		if not ov.may_show("lixi"):
			return
	if main.room_hud != null and not main.room_hud.tips_done():
		return
	if main.room_r2 != null and main.room_r2.is_busy():
		return
	show_lixi()

## Asa's Tết line once a day (the phase's pool: preparing, the eve, the first days).
func _tick_tet_line() -> void:
	var lines: Array = tet.get("lines", []) if tet.get("lines") is Array else []
	if lines.is_empty():
		return
	var d := HomeClock.date_string()
	if _said_day == d:
		return
	var ctl = _ctl()
	if ctl == null or ctl.away or ctl.speech == null or ctl.speech.is_showing() or main.bubbles_hidden():
		return
	_said_day = d
	var line := str(lines[abs(hash(d)) % lines.size()])
	tet_lines_said.append(line)
	ctl.speech.say(line, ctl.asa)

# ---------------------------------------------------------------- lì xì + the Tết chapter
func show_lixi() -> bool:
	var envs: Array = tet.get("envelopes", []) if tet.get("envelopes") is Array else []
	if envs.size() < 3:
		return false
	var t := _t()
	if lixi_card != null and is_instance_valid(lixi_card):
		lixi_card.queue_free()
	lixi_card = main.room_r2._panel("LixiCard")
	envelope_sprites = 0   # the sprites on THIS card (round P: the painted art is in, 3 per card)
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", int(ScreenLayout.dp(8)))
	lixi_card.add_child(box)
	var h: Label = main.room_r2._label(RoomHud.TYPE_CARD_TITLE, t["lixi_title"])
	h.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	h.name = "LixiTitle"
	h.add_theme_color_override("font_color", Color(0.72, 0.16, 0.14))
	box.add_child(h)
	var sub: Label = main.room_r2._label(RoomHud.TYPE_CARD, t["lixi_sub"])
	sub.name = "LixiSub"
	sub.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	box.add_child(sub)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", int(ScreenLayout.dp(10)))
	row.alignment = BoxContainer.ALIGNMENT_CENTER
	box.add_child(row)

	for i in envs.size():
		var e: Dictionary = envs[i]
		var b := Button.new()
		b.name = "Envelope%d" % i
		b.focus_mode = Control.FOCUS_NONE
		b.flat = true
		# review round Q ART P2: names stay off the sprite (tooltip / screen reader only)
		b.tooltip_text = str(e.get("nameEn" if english else "name", "")).replace("Phong bao ", "")
		b.text = ""
		b.custom_minimum_size = Vector2(ScreenLayout.dp(96.0 * ENV_SCALE), ScreenLayout.touch(120.0 * ENV_SCALE))
		b.pivot_offset = b.custom_minimum_size * 0.5
		_envelope_clear_style(b)
		b.pressed.connect(pick_lixi.bind(i))
		row.add_child(b)
	var hint: Label = main.room_r2._label(RoomHud.TYPE_CARD_MIN, t["lixi_hint"])
	hint.name = "LixiHint"
	hint.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	hint.add_theme_color_override("font_color", RoomHud.HEAD_PLUM)
	box.add_child(hint)
	_place(lixi_card, "lixi")
	# review round Q ART P2: tex_for after the card (and the buttons) are in the tree, so
	# screen_per_canvas sees the real stretch / density instead of always 1x.
	for i in envs.size():
		var b2 := lixi_card.find_child("Envelope%d" % i, true, false) as Button
		if b2 != null:
			_apply_envelope_art(b2, i, false)
	# art / 1.5× min size can grow the card after the first place; pick a clear spot again
	_place(lixi_card, "lixi")
	UiFade.fade_in(lixi_card, "lixi_card")   # review round R UX P1-c: it eases in (frame 8835 popped in)
	return true


## Empty button chrome (no red / gold StyleBoxFlat behind a painted envelope).
func _envelope_clear_style(b: Button) -> void:
	b.flat = true
	b.text = ""
	for stn in ["normal", "hover", "pressed", "disabled", "focus"]:
		b.add_theme_stylebox_override(stn, StyleBoxEmpty.new())

## The painted envelope (closed or open) for [b], picked at the node's real on-screen density.
func _apply_envelope_art(b: Button, i: int, open: bool) -> Texture2D:
	var base := "lixi_envelope_%d_open" % i if open else "lixi_envelope_%d" % i
	if UiBars.available(ENV_DIR, base).is_empty():
		return null
	# unit 120: the 1x art is 80×120; the button height is 1.5× touch(120)
	var tex: Texture2D = UiBars.tex_for(ENV_DIR, base, b.custom_minimum_size.y, 120.0, b)
	if tex == null:
		return null
	var spr := b.get_node_or_null("Sprite") as TextureRect
	if spr == null:
		spr = TextureRect.new()
		spr.name = "Sprite"
		spr.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
		spr.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
		spr.texture_filter = CanvasItem.TEXTURE_FILTER_LINEAR
		spr.mouse_filter = Control.MOUSE_FILTER_IGNORE
		spr.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
		b.add_child(spr)
	spr.texture = tex
	b.set_meta("painted", base)
	_envelope_clear_style(b)
	b.tooltip_text = b.tooltip_text if b.tooltip_text != "" else b.text
	b.text = ""
	if not open:
		envelope_sprites += 1
	return tex

var _lixi_last: Array = []   # [view, top-left, day]: round P UX P1 3, the card keeps its spot (round S: per Tết session)
func _place(card: PanelContainer, id: String) -> void:
	card.reparent(self)
	card.visible = true
	card.reset_size()
	var sz := card.get_combined_minimum_size()
	# after the 1.5× painted envelopes a layout pass can grow past the min size
	sz = Vector2(maxf(sz.x, card.size.x), maxf(sz.y, card.size.y))
	card.size = sz
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var want := ((vs - sz) * 0.5).floor()
	if card == lixi_card:
		# review round O UX P2: the lì xì card sits low (above the dock), off the bed and the tray
		var bottom := vs.y - ScreenLayout.dp(16)
		if main.room_hud != null and main.room_hud.dock != null and main.room_hud.dock.is_visible_in_tree():
			bottom = minf(bottom, main.room_hud.dock.get_global_rect().position.y - ScreenLayout.dp(12))
		want = Vector2(floor((vs.x - sz.x) * 0.5), floor(maxf(ScreenLayout.dp(16), bottom - sz.y)))
		# review round P UX P1 3: the name dialog's keep-off-Asa finder (it covered Asa in r15), over
		# a fixed list and the spot it had last time first, so it stays put across the Tết shots while
		# that is still clear. Round R: ONE picker (also used when the subject slides under the card),
		# bottom-left first, and the spot is remembered per view (a bubble passing over it never moves it).
		if main.room_round_f != null and main.room_round_f.has_method("clear_spot"):
			card.position = _lixi_pick(sz, vs, want)
			return
	card.position = (main.overlay.slot(id, sz, vs, want) if main.get("overlay") != null else want).floor()

## The lì xì / chapter card's spot: the remembered one while it stays clear of Asa / the subject / the HUD /
## the guest, else the first clear one of bottom-left, bottom-centre, bottom-right, then the top row (the same
## list every time, so the spot is the same in the Tết shots and at night). Returns the top-left.
func _lixi_pick(sz: Vector2, vs: Vector2, want: Vector2, forget := false) -> Vector2:
	var top: float = ScreenLayout.dp(16) + (main.room_hud.status_rect().end.y if main.room_hud != null and main.room_hud.has_method("status_rect") else 0.0)
	var cands := [Vector2(vs.x * 0.25 - sz.x * 0.5, want.y), want, Vector2(vs.x * 0.75 - sz.x * 0.5, want.y),
		Vector2(vs.x * 0.25 - sz.x * 0.5, top), Vector2(want.x, top), Vector2(vs.x * 0.75 - sz.x * 0.5, top)]
	var subj: Array = main.overlay.subject_rects() if main.get("overlay") != null else []
	var prefer: Vector2 = Vector2.INF
	# review round S TECH P2 1: the anchor is cached for the whole Tết session (this day, this view): the remembered spot is
	# kept whenever it is clear, including when the card is re-picked because a subject slid under it ([forget] no longer
	# discards it: the spot that is now blocked simply fails the clear test, a spot that is clear stays), so the product
	# (not the capture) keeps the card at one spot across the overview / close-up / night shots
	if _lixi_last.size() >= 3 and (_lixi_last[0] as Vector2).is_equal_approx(vs) and str(_lixi_last[2]) == HomeClock.date_string():
		prefer = _lixi_last[1]
	var at: Vector2 = main.room_round_f.clear_spot(sz, cands, subj, prefer, true)
	# review round R: the anchor is static (view, HUD, subject), but it must never sit on Asa herself: when she
	# stands under it at the moment the card opens, take the first spot that clears her (one deliberate move; the
	# new spot is then the remembered one, so the rest of the session keeps it)
	var fr: Array = main.focus_rects() if main.has_method("focus_rects") else []
	if not fr.is_empty() and (fr[0] as Rect2).has_area() and Rect2(at, sz).intersects((fr[0] as Rect2).grow(ScreenLayout.dp(6))):
		at = main.room_round_f.clear_spot(sz, cands, subj, Vector2.INF, false)
	_lixi_last = [vs, at, HomeClock.date_string()]
	return at

func pick_lixi(i: int) -> void:
	if _lixi_local >= 0:
		return
	_lixi_local = i
	lixi_picks.append(i)
	if main.home_life != null:
		main.home_life.set_local("tet", "lixi", str(i))
	# review round K (game 6): the envelope opens on the card (the others step back) and the
	# coins are revealed when Kotlin answers; the card closes after the reveal
	if lixi_up() and not bool(main.get("reduced_motion")):
		revealing = i
		reveal_t = -1.0
		_open_envelope(i)
		return
	_close_lixi()

## review round R UX P1-c: a card leaves with a short fade (the chapter card fades in over the same spot),
## not at once. Reduced motion / off-tree: gone now.
const CARD_FADE_OUT_S := 0.15
func _fade_out_card(card: Control) -> void:
	if card == null or not is_instance_valid(card):
		return
	if bool(main.get("reduced_motion")) or not card.is_inside_tree():
		card.visible = false
		return
	var tw := card.create_tween()
	tw.tween_property(card, "modulate:a", 0.0, CARD_FADE_OUT_S)
	tw.finished.connect(func():
		if is_instance_valid(card):
			card.visible = false
			card.modulate.a = 1.0)

func _close_lixi() -> void:
	revealing = -1
	reveal_t = -1.0
	if lixi_up():
		_fade_out_card(lixi_card)
	if main.get("overlay") != null:
		main.overlay.want("lixi", false)
		main.overlay.release("lixi")
		main.overlay.season_moment(4.0)
	if _reveal_story.size() >= 2:
		var st := _reveal_story
		_reveal_story = []
		show_chapter(str(st[0]), str(st[1]))

## The picked envelope lifts and its flap opens (a gold slip rises out of it); the others fade.
var envelopes_opened_painted := 0   # tests (round P ART)
func _open_envelope(i: int) -> void:
	var row := lixi_card.find_child("Envelope%d" % i, true, false) as Button
	if row == null:
		return
	for b in row.get_parent().get_children():
		(b as Button).disabled = true
		if b != row:
			b.create_tween().tween_property(b, "modulate:a", 0.35, 0.25)
	# review round Q ART P2: load the painted open variant (lixi_envelope_N_open_Kx) at the
	# in-tree density; never leave the closed sprite or a code-drawn gold slip over it.
	var painted_open := _apply_envelope_art(row, i, true) != null
	if painted_open:
		envelopes_opened_painted += 1
	row.set_meta("open", true)
	var tw := row.create_tween()
	tw.tween_property(row, "scale", Vector2(1.12, 1.12), 0.18).set_trans(Tween.TRANS_BACK).set_ease(Tween.EASE_OUT)
	# review round R UX P1-a: the open state is a result state. The hint and the "pick one" subtitle
	# go; the amount gets its own line in the hint's slot (never over the art or beside the hint).
	_result_state_begin(painted_open)
	if painted_open:
		return
	var slip := Control.new()
	slip.name = "Reveal"
	slip.mouse_filter = Control.MOUSE_FILTER_IGNORE
	slip.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	slip.clip_contents = true
	slip.set_meta("u", 0.0)
	slip.draw.connect(func():
		var u: float = slip.get_meta("u", 0.0)
		var w := slip.size.x
		var h := slip.size.y
		# the open flap (a darker triangle folded up) and a gold slip rising out of the envelope
		slip.draw_colored_polygon(PackedVector2Array([Vector2(w * 0.08, h * 0.2), Vector2(w * 0.92, h * 0.2), Vector2(w * 0.5, h * (0.2 - 0.22 * u))]), Color(0.6, 0.08, 0.08))
		var sh := h * 0.42
		var top: float = h * 0.2 - sh * u * 0.55
		top = maxf(0.0, top)
		slip.draw_rect(Rect2(w * 0.2, top, w * 0.6, sh), Color(1.0, 0.86, 0.42))
		slip.draw_rect(Rect2(w * 0.2, top, w * 0.6, sh), Color(0.8, 0.55, 0.14), false, maxf(1.0, ScreenLayout.dp(1.5)))
		var n := int(slip.get_meta("coins", 0))
		if n > 0:
			var f := ThemeDB.fallback_font
			var fs := ScreenLayout.type(RoomHud.TYPE_CARD)
			var s := "+%d" % n
			var sw := f.get_string_size(s, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x
			slip.draw_string(f, Vector2((w - sw) * 0.5, top + sh * 0.62), s, HORIZONTAL_ALIGNMENT_LEFT, -1, fs, Color(0.62, 0.12, 0.1)))
	row.add_child(slip)
	var t2 := slip.create_tween()   # round P: dies with the card (a re-shown card freed the slip mid-tween)
	t2.tween_method(func(v: float): slip.set_meta("u", v); slip.queue_redraw(), 0.0, 1.0, 0.45).set_delay(0.12)
	reveals += 1

func _tick_reveal(delta: float) -> void:
	if revealing < 0:
		return
	if not lixi_up():
		revealing = -1
		return
	if reveal_t > 0.0:
		reveal_t -= delta
		if reveal_t <= 0.0:
			_close_lixi()

## Kotlin's lì xì answer: the coins appear on the slip, then the card closes (chapter next).
func _reveal_result(coins: int, story: Array) -> bool:
	if revealing < 0 or not lixi_up():
		return false
	reveal_coins = coins
	_reveal_story = story
	var row := lixi_card.find_child("Envelope%d" % revealing, true, false)
	var slip = lixi_card.find_child("Reveal", true, false)
	if slip == null and row != null:
		slip = row.find_child("Reveal", false, false)
	if slip != null:
		slip.set_meta("coins", coins)
		if slip is Label:
			(slip as Label).text = _t()["coins"] % coins
			(slip as Label).modulate.a = 1.0
		slip.queue_redraw()
	# review round R UX P1-a: the title becomes the result; a money-slip sprite shows when art lands
	var title := lixi_card.find_child("LixiTitle", true, false) as Label
	if title != null:
		title.text = _t()["lixi_got"] % coins
	_result_slip_sprite()
	if is_inside_tree():
		_place(lixi_card, "lixi")
	reveal_t = REVEAL_S
	return true

## The money-slip art (assets/tet_lixi/lixi_money_slip_Nx.png) is optional: when it lands the open
## state shows it above the amount; without it nothing is drawn (no code-drawn slip over the art).
func money_slip_available() -> bool:
	return not UiBars.available(ENV_DIR, "lixi_money_slip").is_empty()

func _result_slip_sprite() -> void:
	if lixi_card == null or not is_instance_valid(lixi_card) or not money_slip_available():
		return
	if lixi_card.find_child("MoneySlip", true, false) != null:
		return
	var lab := lixi_card.find_child("Reveal", true, false) as Label
	if lab == null:
		return
	var spr := TextureRect.new()
	spr.name = "MoneySlip"
	spr.mouse_filter = Control.MOUSE_FILTER_IGNORE
	spr.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	spr.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	spr.custom_minimum_size = Vector2(0, ScreenLayout.dp(40))
	spr.texture = UiBars.tex_for(ENV_DIR, "lixi_money_slip", spr.custom_minimum_size.y, 40.0, spr)
	lab.get_parent().add_child(spr)
	lab.get_parent().move_child(spr, lab.get_index())

## Hint and subtitle out, the amount label in the hint's slot (its own line, empty until the answer).
func _result_state_begin(with_label := true) -> void:
	if lixi_card == null or not is_instance_valid(lixi_card):
		return
	var hint := lixi_card.find_child("LixiHint", true, false) as Label
	var sub := lixi_card.find_child("LixiSub", true, false) as Label
	if sub != null:
		sub.visible = false
	if hint == null:
		return
	hint.visible = false
	if not with_label or lixi_card.find_child("Reveal", true, false) != null:
		return
	var lab := Label.new()
	lab.name = "Reveal"
	lab.mouse_filter = Control.MOUSE_FILTER_IGNORE
	lab.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	lab.add_theme_color_override("font_color", Color(0.62, 0.12, 0.1))
	lab.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CARD_TITLE))
	# review round S UX P1-1: after the pick the band is not empty while Kotlin answers: a short waiting line
	# ("Đang mở…"), replaced by the amount when the result lands
	lab.text = str(_t()["lixi_opening"])
	lab.modulate.a = 1.0
	var parent := hint.get_parent()
	# the picked envelope scales to 1.12 about its centre: leave that room under it
	var gap := Control.new()
	gap.name = "RevealGap"
	gap.mouse_filter = Control.MOUSE_FILTER_IGNORE
	gap.custom_minimum_size = Vector2(0, ScreenLayout.dp(10))
	parent.add_child(gap)
	parent.move_child(gap, hint.get_index() + 1)
	parent.add_child(lab)
	parent.move_child(lab, hint.get_index() + 2)
	if is_inside_tree():
		_place(lixi_card, "lixi")

## The Tết chapter (4 sentences) and its one choice, after the envelope.
func show_chapter(title: String, text: String) -> bool:
	var ch: Dictionary = tet.get("chapter", {}) if typeof(tet.get("chapter", {})) == TYPE_DICTIONARY else {}
	var opts: Array = ch.get("options", []) if ch.get("options") is Array else []
	if chapter_card != null and is_instance_valid(chapter_card):
		chapter_card.queue_free()
	chapter_card = main.room_r2._panel("TetChapterCard")
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", int(ScreenLayout.dp(6)))
	chapter_card.add_child(box)
	var w := minf(ScreenLayout.dp(420), main.get_viewport().get_visible_rect().size.x * 0.42)
	var h: Label = main.room_r2._label(RoomHud.TYPE_CARD_TITLE, title if title != "" else str(ch.get("title", "")))
	h.add_theme_color_override("font_color", Color(0.72, 0.16, 0.14))
	box.add_child(h)
	var body: Label = main.room_r2._label(RoomHud.TYPE_CARD, text if text != "" else str(ch.get("text", "")))
	body.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	body.custom_minimum_size.x = w
	box.add_child(body)
	var ask: Label = main.room_r2._label(RoomHud.TYPE_CARD, str(ch.get("ask", "")))
	ask.add_theme_color_override("font_color", RoomHud.HEAD_PLUM)
	box.add_child(ask)
	var row := HBoxContainer.new()
	row.add_theme_constant_override("separation", int(ScreenLayout.dp(10)))
	row.alignment = BoxContainer.ALIGNMENT_CENTER
	box.add_child(row)
	for i in opts.size():
		var b: Button = main.room_r2._button(str(opts[i]), 0.0, i == 0)
		b.name = "TetOption%d" % i
		b.pressed.connect(pick_choice.bind(i))
		row.add_child(b)
	_place(chapter_card, "lixi")
	UiFade.fade_in(chapter_card, "tet_chapter")   # review round R UX P1-c: the swap from the lì xì card is a cross-fade
	return true

func pick_choice(i: int) -> void:
	if _choice_local >= 0:
		return
	_choice_local = i
	tet_choices.append(i)
	if main.home_life != null:
		main.home_life.set_local("tet", "choice", str(i))
	if chapter_up():
		chapter_card.visible = false
	if main.get("overlay") != null:
		main.overlay.release("lixi")

# ---------------------------------------------------------------- results
func on_result(r: Dictionary) -> void:
	var kind := str(r.get("kind", ""))
	var ctl = _ctl()
	if bool(r.get("big", false)) and ctl != null and ctl.asa != null and kind != "xmas_star":
		delights += 1
		ctl.asa.play_delight()
	match kind:
		"tet_tray", "tet_vase", "tet_choice", "rain_visit", "rain_moment":
			if not bool(r.get("accepted", true)):
				if kind == "tet_tray" and main.room_decor_f != null:
					main.room_decor_f.tray_rejected()
				return
			_say(str(r.get("line", "")))
			if kind == "tet_tray" and ctl != null and ctl.asa != null and not bool(r.get("big", false)):
				ctl.asa.play_happy()
		"tet_lixi":
			var coins := int(r.get("coins", 0))
			if coins > 0 and main.room_hud != null:
				main.room_hud.toast(_t()["coins"] % coins, 2.6)
			_say(str(r.get("line", "")))
			var story: Array = r.get("story", [])
			# review round K: the coins are revealed on the open envelope, the chapter after it
			if _reveal_result(coins, story):
				return
			if story.size() >= 2:
				show_chapter(str(story[0]), str(story[1]))
		"project_work":
			if bool(r.get("accepted", true)):
				_say(str(r.get("line", "")))
		"guest_moment":
			auto_photo(str(main.room_guests.kind) if main.room_guests != null else "", int(r.get("chapter", 0)))
	var pm := str(r.get("project", ""))
	if pm.begins_with("stage:") or pm == "done":
		project["stage"] = int(pm.substr(6)) if pm.begins_with("stage:") else int(project.get("stages", 5))
		sync_project_prop()
	if pm != "" and pm != "point":
		project_moves.append(pm)
		show_project_chip(5.0)
		if pm == "done":
			# review round N P1 3: the finish is a moment (Asa performs it, the finished prop, the
			# keepsake handed over, an album photo), not just the closing line
			project["done"] = true
			_finale_pending = true
			_work_t = minf(_work_t, 0.5)

func _say(line: String) -> void:
	var ctl = _ctl()
	if line == "" or ctl == null or ctl.away or ctl.speech == null:
		return
	if main.has_method("guest_line_ok") and not main.guest_line_ok(line):
		return   # review round N UX P1 5: about a guest that is not here
	ctl.speech.say(line, ctl.asa)

# ---------------------------------------------------------------- the monthly project
## Review round K: what the status strip says while a project runs and Asa is resting / at home
## ("Asa đang đan khăn len · 2/5"), else "".
func project_status() -> String:
	if project.is_empty():
		return ""
	if bool(project.get("done", false)):
		var sd: Dictionary = project.get("side", {}) if project.get("side") is Dictionary else {}
		var ss := str(sd.get("statusEn" if english else "status", ""))
		for pre in ["Asa đang ", "Asa is "]:
			if ss.begins_with(pre):
				ss = ss.substr(pre.length())
				break
		return ss.left(1).to_upper() + ss.substr(1) if _side_now and ss != "" else ""
	var s := str(project.get("statusEn" if english else "status", ""))
	if s == "":
		return ""
	# round L game P2 3: the pill is about Asa already: "Asa đang đan khăn len · 2/5" lost its count
	# to the ellipsis at 1.83; it reads "Đan khăn len 2/5" (the whole line fits the fixed width)
	for pre in ["Asa đang ", "Asa is ", "Asa "]:
		if s.begins_with(pre):
			s = s.substr(pre.length())
			break
	s = s.left(1).to_upper() + s.substr(1)
	return "%s %d/%d" % [s, int(project.get("stage", 1)), int(project.get("stages", 5))]

func _say_away() -> void:
	var ctl = _ctl()
	if ctl != null and ctl.speech != null and ctl.asa != null and away_said != "":
		ctl.speech.say(away_said, ctl.asa)
	show_project_chip(5.0)

# ---------------------------------------------------------------- review round P GAME P2: the guest trace
## The "today" beat remembers a guest ("... còn để lại hơi ấm trên thảm"): the rug shows it, pawprints
## (a feather for the bird) on its back-right quarter (the gift sits front-left), while that guest is
## not in the room. No rug: no trace (the line says "on the rug").
var rug_trace: Node2D = null
var rug_trace_kind := ""   # tests
var _rug_trace_t := 0.0
const PAW := Color(0.42, 0.3, 0.26, 0.55)
func sync_rug_trace() -> void:
	var who := str(today_beat.get("guest", "")) if str(today_beat.get("kind", "")) == "guest" else ""
	var rug = main.room_r2.rug_node() if main != null and main.get("room_r2") != null else null
	if who == "" or rug == null or main.room == null:
		if rug_trace != null and is_instance_valid(rug_trace):
			rug_trace.queue_free()
		rug_trace = null
		rug_trace_kind = ""
		return
	if rug_trace == null or not is_instance_valid(rug_trace):
		rug_trace = Node2D.new()
		rug_trace.name = "RugTrace"
		rug_trace.z_index = 19   # on the rug, under the gift, Asa and the furniture
		rug_trace.z_as_relative = true
		rug_trace.draw.connect(_draw_rug_trace.bind(rug_trace))
		var parent: Node = main.room.floor_decals if main.room.get("floor_decals") != null else main.room
		parent.add_child(rug_trace)
	rug_trace_kind = who
	rug_trace.set_meta("kind", who)
	rug_trace.position = Iso.grid_to_local(Vector2(rug.tile_rect.position) + Vector2(rug.tile_rect.size) * Vector2(0.72, 0.3))
	rug_trace.visible = not main.guest_here(who)
	rug_trace.queue_redraw()

func _tick_rug_trace(delta: float) -> void:
	_rug_trace_t -= delta
	if _rug_trace_t > 0.0:
		return
	_rug_trace_t = 0.5
	if rug_trace_kind != "" or rug_trace != null:
		sync_rug_trace()

func _draw_rug_trace(node: Node2D) -> void:
	if node == null or not is_instance_valid(node):
		return
	if str(node.get_meta("kind", "")) == "bird":
		# a small feather
		var pts := PackedVector2Array([Vector2(-9, 2), Vector2(-2, -3), Vector2(8, -4), Vector2(1, 1)])
		node.draw_colored_polygon(pts, Color(0.62, 0.74, 0.86, 0.85))
		node.draw_line(Vector2(-11, 3), Vector2(8, -4), Color(0.35, 0.4, 0.5, 0.8), 1.0)
		return
	# three pawprints walking across (iso-squashed): a pad and four toes each
	for i in 3:
		var c := Vector2(-14 + i * 12, 4 - i * 4 + (3 if i % 2 == 1 else 0))
		node.draw_set_transform(c, 0.0, Vector2(1.0, 0.6))
		node.draw_circle(Vector2.ZERO, 3.2, PAW)
		for t in 4:
			node.draw_circle(Vector2(-3.6 + t * 2.4, -4.2 - (0.8 if t in [1, 2] else 0.0)), 1.25, PAW)
	node.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	# a tuft of fur beside them
	for k in 3:
		node.draw_line(Vector2(18, 0) + Vector2(k * 1.6, 0), Vector2(20, -5) + Vector2(k * 1.8, 0), Color(0.86, 0.74, 0.6, 0.8), 1.0)

func working_now() -> bool:
	return _work_status_t > 0.0

## Review round K: a code-drawn prop per stage beside the project's furniture (yarn / scarf,
## pot / plant, sheet music, paper cranes). An approved sprite set can replace it later
## (ProjectProp.ART_DIR, project_<id>_<stage>.png).
func sync_project_prop() -> void:
	if main == null or main.get("room") == null or main.room == null:
		return
	var pid := str(project.get("id", ""))
	if pid == "":
		if project_prop != null and is_instance_valid(project_prop):
			project_prop.queue_free()
		project_prop = null
		return
	var place: String = main.room_round_f._placement_for(str(project.get("prop", ""))) if main.room_round_f != null else ""
	var node = main.room.placement_node(place) if place != "" else null
	if node == null:
		return
	if project_prop == null or not is_instance_valid(project_prop) or project_prop.get_parent() != node:
		if project_prop != null and is_instance_valid(project_prop):
			project_prop.queue_free()
		project_prop = ProjectProp.new()
		project_prop.name = "ProjectProp"
		_prop_want_last = -1
		node.add_child(project_prop)
	project_prop.project_id = pid
	project_prop.stage = int(project.get("stage", 1)) if not bool(project.get("done", false)) else int(project.get("stages", 5))
	project_prop.stages = int(project.get("stages", 5))
	project_prop.sub = int(project.get("sub", 0))
	project_prop.subs = int(project.get("subs", 0))
	_prop_vis()
	# review round N P1 3: once its moment played, the finished project stays on show
	if bool(project.get("done", false)) and (not bool(project.get("finalePending", false)) or str(project.get("month", "")) in finale_months):
		project_prop.finished = true
	project_prop.position = ProjectProp.anchor_for(node)
	project_prop.queue_redraw()

## Review round O UX P2: the project prop is on show only while Asa works at it, during the finish
## moment and while she shows you today's bit (not a permanent tray on the furniture)
var prop_always := false   # tests / captures of the prop itself
func prop_wanted() -> bool:
	return prop_always or (working_now() and not _side_now) or finale_up() or show_up()

## Edge-triggered: the tray is shown / put away when the wish changes (a capture's on / off toggle
## of the prop in between is left alone).
var _prop_want_last := -1
## review round R GAME P2 7: the herbs side project's pot (SidePot) beside the plant while she sows.
## review round S GAME P1: the placements of the ACTIVE side project's props (the spot she uses, and the plant the
## herb pot stands by): the occlusion rule never fades them (the pot is the plant's child: it would fade with it).
func side_prop_pids() -> Array:
	var out: Array = []
	if not _side_now:
		return out
	if side_spot != "":
		out.append(side_spot)
	if _side_id == "herbs" and main.room_round_f != null:
		var pid: String = main.room_round_f._placement_for("plant")
		if pid != "":
			out.append(pid)
	return out

var side_pot: SidePot = null
var side_pot_shown := 0   # tests: times it was shown
func _sync_side_pot() -> void:
	var on: bool = _side_now and _side_id == "herbs" and not finale_up()
	if not on:
		if side_pot != null and is_instance_valid(side_pot) and side_pot.is_wanted():
			side_pot.want(false, bool(main.get("reduced_motion")))
		return
	var pid: String = main.room_round_f._placement_for("plant") if main.room_round_f != null else ""
	var node = main.room.placement_node(pid) if pid != "" and main.room != null else null
	if node == null:
		return
	if side_pot == null or not is_instance_valid(side_pot) or side_pot.get_parent() != node:
		if side_pot != null and is_instance_valid(side_pot):
			side_pot.queue_free()
		side_pot = SidePot.new()
		side_pot.name = "SidePot"
		node.add_child(side_pot)
		var tr: Rect2i = node.tile_rect
		var o := Vector2(node.get("pos"))
		var r := Rect2(tr)
		side_pot.position = Iso.grid_to_local(Vector2(r.end.x + 0.3, r.get_center().y + 0.35) - o)
	side_pot.sprouts = clampi(1 + side_sessions % 3, 1, 3)
	side_pot.queue_redraw()
	if not side_pot.is_wanted():
		side_pot_shown += 1
		side_pot.want(true, bool(main.get("reduced_motion")))

func _prop_vis() -> void:
	_sync_side_pot()
	if project_prop == null or not is_instance_valid(project_prop):
		_prop_want_last = -1
		return
	var w := 1 if prop_wanted() else 0
	if w != _prop_want_last:
		_prop_want_last = w
		project_prop.visible = w == 1

# ---------------------------------------------------------------- P2 6: a visit shows today's bit
const SHOW_S := 6.0
const SHOW_WAIT_S := 3.0
var _show_day := ""
var _show_t := 0.0
var _show_wait := 0.0
var shows := 0            # tests
var today_beat := {}      # round O P2 4: Kotlin's "today" beat (guest memory / diary photo / weekly step)
var show_line := ""       # tests: what Asa said
var today_line := ""      # tests: the "today" beat said with it
func show_up() -> bool:
	return _show_t > 0.0

func _tick_show(delta: float) -> void:
	if _show_t > 0.0:
		_show_t = maxf(0.0, _show_t - delta)
		if _show_t <= 0.0:
			_prop_vis()
		return
	if project.is_empty() or _show_day == HomeClock.date_string():
		return
	if _forced_pending or _finale_pending or finale_up() or working_now() or dialog_open() or not _free_to_work():
		_show_wait = 0.0
		return
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or ctl.away or ctl.busy_loop():
		return
	_show_wait += delta
	if _show_wait >= SHOW_WAIT_S:
		show_today()

## Asa turns to you, shows the project tray with today's step lit, and says what is new (once a day).
func show_today() -> bool:
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or project.is_empty():
		return false
	_show_day = HomeClock.date_string()
	_show_wait = 0.0
	_show_t = SHOW_S
	shows += 1
	show_line = str(project.get("showEn" if english else "show", ""))
	today_line = str(today_beat.get("lineEn" if english else "line", ""))
	ctl.asa.facing = "S"
	ctl.asa.play_oneshot("wave")
	if ctl.emote != null:
		ctl.emote.pop("sparkle")
	if ctl.speech != null and show_line != "":
		ctl.speech.say(show_line, ctl.asa)
	if today_line != "" and main.room_hud != null:
		main.room_hud.toast(today_line, 4.0)
	_prop_vis()
	return true

func show_project_chip(secs := 4.0) -> bool:
	if project.is_empty():
		return false
	var t := _t()
	if project_chip == null or not is_instance_valid(project_chip):
		project_chip = main.room_r2._panel("ProjectChip")
		project_chip.reparent(self)
		var box := VBoxContainer.new()
		box.name = "Box"
		box.add_theme_constant_override("separation", int(ScreenLayout.dp(2)))
		project_chip.add_child(box)
		var l: Label = main.room_r2._label(RoomHud.TYPE_CARD_MIN, "")
		l.name = "Title"
		l.add_theme_color_override("font_color", RoomHud.HEAD_PLUM)
		box.add_child(l)
		var dots := ProjectDots.new()
		dots.name = "Dots"
		dots.custom_minimum_size = Vector2(ScreenLayout.dp(150), ScreenLayout.dp(14))
		box.add_child(dots)
		var s: Label = main.room_r2._label(RoomHud.TYPE_CARD_MIN, "")
		s.name = "Stage"
		box.add_child(s)
	var stage := int(project.get("stage", 1))
	var stages := int(project.get("stages", 5))
	var title_l0 := project_chip.get_node("Box/Title") as Label
	title_l0.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	title_l0.max_lines_visible = 2
	title_l0.text = str(project.get("nameEn" if english else "name", ""))   # Q UX P2: the full title (2 lines), not a short cut
	title_l0.custom_minimum_size.x = ScreenLayout.dp(140)
	(project_chip.get_node("Box/Stage") as Label).text = t["stage"] % [str(project.get("stageNameEn" if english else "stageName", "")), stage, stages]
	var dn: ProjectDots = project_chip.get_node("Box/Dots")
	dn.stage = stage
	dn.stages = stages
	dn.queue_redraw()
	project_chip.reset_size()
	project_chip.size = project_chip.get_combined_minimum_size()
	# under the tasks chip, top centre (clear of the dock and Asa)
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var y := ScreenLayout.dp(64)
	if main.room_hud != null and main.room_hud.tasks_chip != null:
		var cr: Rect2 = main.room_hud.tasks_chip.get_global_rect()
		y = cr.end.y + ScreenLayout.dp(6)
	var at := Vector2(floor((vs.x - project_chip.size.x) * 0.5), floor(y))
	# review round O UX P2: docked in the HUD strip, beside the tasks chip (same top edge), when it fits;
	# else collapsed (no title row: the dots + the stage line) and docked; else under the tasks chip
	chip_docked = false
	chip_collapsed = false
	(project_chip.get_node("Box/Title") as Label).visible = true
	project_chip.reset_size()
	project_chip.size = project_chip.get_combined_minimum_size()
	var dock := _chip_dock_spot(vs)
	var title_l := project_chip.get_node("Box/Title") as Label
	var full_title := title_l.text
	if dock == Vector2.INF:
		# review round P UX P2: folded, the card keeps a SHORT title (the project's name alone, at
		# most 16 characters) instead of losing its title row (at 1.83 it read as bare dots)
		title_l.text = short_title()
		project_chip.reset_size()
		project_chip.size = project_chip.get_combined_minimum_size()
		dock = _chip_dock_spot(vs)
		if dock == Vector2.INF:
			title_l.visible = false
			project_chip.reset_size()
			project_chip.size = project_chip.get_combined_minimum_size()
			dock = _chip_dock_spot(vs)
		if dock != Vector2.INF:
			chip_collapsed = true
		else:
			# review round Q UX P2: one home, docked in the HUD. Never float mid-room near Asa
			# (live_work). Sit just under the tasks chip when the strip itself is full.
			title_l.text = full_title
			title_l.visible = true
			title_l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
			title_l.max_lines_visible = 2
			project_chip.reset_size()
			project_chip.size = project_chip.get_combined_minimum_size()
			var tr2: Rect2 = main.room_hud.tasks_chip.get_global_rect()
			dock = Vector2(tr2.position.x, tr2.end.y + ScreenLayout.dp(6))
			chip_collapsed = true
	if dock != Vector2.INF:
		at = dock
		chip_docked = true
	# review round M wrap-up: the chip comes with Asa's away line; it never covers her bubble (the
	# r13 evening open showed it over the line's first row). A docked card stays docked.
	project_chip.position = at.floor()
	if not chip_docked:
		_chip_off_bubble()
	_chip_t = secs
	project_chip.visible = true
	return true

## Round P UX P2: the folded card's title: the project's name alone, cut at 16 characters.
const SHORT_TITLE_MAX := 16
func short_title() -> String:
	var n := str(project.get("nameEn" if english else "name", "")).strip_edges()
	if n.length() > SHORT_TITLE_MAX:
		n = n.substr(0, SHORT_TITLE_MAX - 1).strip_edges() + "…"
	return n

var chip_docked := false   # tests / captures: the project card sits in the HUD strip
var chip_collapsed := false   # ... folded to its dots + stage line to fit there

## The spot beside the tasks chip in the HUD strip that clears the strip's other pieces (status,
## Sắp xếp, the saving chip, the dock tab), or INF when the card does not fit there.
func _chip_dock_spot(vs: Vector2) -> Vector2:
	var hud = main.room_hud
	if hud == null or hud.tasks_chip == null or not hud.tasks_chip.is_visible_in_tree():
		return Vector2.INF
	var tr: Rect2 = hud.tasks_chip.get_global_rect()
	var blockers: Array = []
	for c in [hud.status_bar, hud.arrange_button, hud.saving_chip, hud.btn_collapse, hud.tasks_chip]:
		if c != null and is_instance_valid(c) and (c as Control).is_visible_in_tree():
			blockers.append((c as Control).get_global_rect().grow(ScreenLayout.dp(4)))
	var p := Vector2(tr.end.x + ScreenLayout.dp(8), tr.position.y)
	for pass_i in 6:
		var hit := false
		for b in blockers:
			if (b as Rect2).intersects(Rect2(p, project_chip.size)):
				p.x = (b as Rect2).end.x + ScreenLayout.dp(4)
				hit = true
		if not hit:
			break
	if p.x + project_chip.size.x > vs.x - ScreenLayout.dp(16):
		return Vector2.INF
	for b in blockers:
		if (b as Rect2).intersects(Rect2(p, project_chip.size)):
			return Vector2.INF
	return p.floor()
var kept_pose := 0   # tests: sessions that started on the seat Asa already used
func _posed_on(ctl, pid: String) -> bool:
	var a = ctl.asa if ctl != null else null
	return a != null and a.mode == AsaCharacter.Mode.POSE and str(a.interaction_placement()) == pid

func _interactive(pid: String) -> bool:
	var node = main.room.placement_node(pid) if main.room != null else null
	if node == null or not (node is FurnitureNode):
		return false
	return AsaWork.can_work(main.room, node) or not AsaSpots.world_spots(node.placement, node.def, node.meta).is_empty()

## The nearest usable seat (a chair first) within 2 tiles of [pid]'s furniture, else "".
func _seat_near(pid: String) -> String:
	var node = main.room.placement_node(pid) if main.room != null else null
	if node == null:
		return ""
	var r: Rect2i = node.tile_rect
	var best := ""
	var best_d := INF
	for n in main.room.placement_nodes():
		if not (n is FurnitureNode) or n == node or n.layer != "FLOOR" or not _interactive(str(n.placement_id)):
			continue
		var t: Rect2i = n.tile_rect
		var dx := maxi(0, maxi(r.position.x - t.end.x + 1, t.position.x - r.end.x + 1))
		var dy := maxi(0, maxi(r.position.y - t.end.y + 1, t.position.y - r.end.y + 1))
		var d := float(dx + dy) - (0.5 if str(n.furniture_id).begins_with("chair") else 0.0)
		if dx + dy <= 2 and d < best_d:
			best_d = d
			best = str(n.placement_id)
	return best

## The bubble is laid out a frame after the line starts: checked every frame while the chip shows.
var chip_moves := 0   # tests
func _chip_off_bubble() -> void:
	var ctl = _ctl()
	if ctl == null or main.room_hud == null:
		return
	var cr := Rect2(project_chip.position, project_chip.size)
	var keep := world_keep_out(ctl)
	for b in keep:
		if (b as Rect2).has_area() and cr.intersects(b as Rect2):
			var vs: Vector2 = main.get_viewport().get_visible_rect().size
			project_chip.position = main.room_hud.place_best(cr.position, cr.size, vs, keep).floor()
			chip_moves += 1
			return

## Review round N UX: what a round-J card keeps off in the world: Asa's bubble, Asa and the prop
## she uses (main.focus_rects), the guest's body.
func world_keep_out(ctl) -> Array:
	var out: Array = []
	if ctl != null and ctl.speech != null and ctl.speech.is_showing():
		out.append(ctl.speech.bubble_rect().grow(ScreenLayout.dp(6)))
	if main.has_method("focus_rects"):
		out.append_array(main.focus_rects())
	if main.room_guests != null and main.room_guests.has_method("body_rect"):
		var gb: Rect2 = main.room_guests.body_rect()
		if gb.has_area():
			out.append(gb)
	return out

const FORCED_RETRY_S := 5.0
const FORCED_WITH_GUEST_S := 20.0
const LIVE_WITH_GUEST_S := 5.0
const LIVE_RETRY_S := 1.0
const LIVE_GIVE_UP_S := 60.0
var _live_pending := false
var _live_age := 0.0
var _forced_age := 0.0
func _free_but_guest() -> bool:
	if main.room_r2 != null and main.room_r2.is_busy():
		return false
	return main.room_round_f == null or not main.room_round_f.play_up()

func _free_to_work() -> bool:
	if main.room_r2 != null and main.room_r2.is_busy():
		return false
	if main.room_guests != null and str(main.room_guests.kind) != "":
		return false
	if main.room_round_f != null and main.room_round_f.play_up():
		return false
	return true

## Review round M P1 3: Asa's controller reports her interactions; the project line ends with hers.
func on_interaction(pid: String, phase: String) -> void:
	if _work_pid != "" and pid == _work_pid and phase in ["FINISHED", "CANCELLED"]:
		_work_pid = ""
		_work_status_t = minf(_work_status_t, 0.01)   # ends next frame (and refreshes the strip)

## Asa works at it by herself in the project's hours (and when [force]): she goes to the prop,
## plays its pose and an emote, the chip shows its stage.
## Round O: Kotlin's hours arrive through JSON as floats ([10.0, 15.0, 19.0]); Array.has(19) is false
## for them (types differ), so no project hour ever matched over the bridge. Compare as ints.
static func hour_in(hours: Array, h: int) -> bool:
	for x in hours:
		if int(x) == h:
			return true
	return false

func maybe_work(force := false, with_guest := false) -> bool:
	if project.is_empty():
		return false
	# review round P leftover: already in a session (forced or live). A second call used to
	# INTERACT again, which toggles her off the seat and drops the project line (r16 1.83
	# work_block_line_held: the strip fell back to "Asa đang làm việc").
	if _work_pid != "" or working_now():
		return false
	# review round N P1 3: after the finish Asa keeps busy with her side project (no points)
	var side: Dictionary = project.get("side", {}) if project.get("side") is Dictionary else {}
	if bool(project.get("done", false)):
		return _side_work(side, force)
	var ctl = _ctl()
	if ctl == null or ctl.away or ctl.asa == null:
		return false
	var h := int(ctl.get("clock_hour")) if ctl.get("clock_hour") != null else -1
	var slot := "%s|%d" % [HomeClock.date_string(), h]
	if not force:
		var hours: Array = project.get("hours", []) if project.get("hours") is Array else []
		if not hour_in(hours, h) or worked_slots.has(slot):
			return false
		if not _free_to_work() and not (with_guest and _free_but_guest()):
			return false
	work_sessions += 1
	_side_now = false
	if not force:
		# review round K: Asa's own point for this slot (Kotlin keeps one per slot per day)
		worked_slots[slot] = true
		slot_sends.append(h)
		if main.home_life != null:
			main.home_life.set_local("project", "work", str(h))
	var prop := str(project.get("prop", ""))
	var pid: String = main.room_round_f._placement_for(prop) if main.room_round_f != null else ""
	_work_pid = ""
	_work_status_t = WORK_LINE_POSE_S
	match str(project.get("pose", "")):
		"water":
			if pid == "" or not ctl.go_water(pid, false, false):
				ctl.asa.play_oneshot("react")
		_:
			# review round M wrap-up: a prop on furniture Asa cannot use itself (the desk: its laptop is
			# worked from the chair) sends her to the seat beside it, so she visibly works at the prop
			var target := pid if pid == "" or _interactive(pid) else _seat_near(pid)
			if target != "":
				_work_pid = target
				_work_status_t = WORK_LINE_MAX_S
				# review round N P1 1: INTERACT on the placement Asa already poses on toggles her
				# off it (asa_character.interact); she simply keeps working there
				if not _posed_on(ctl, target):
					ctl.handle_command({"command": "INTERACT", "placementId": target})
				else:
					kept_pose += 1
			else:
				ctl.asa.play_oneshot("react")
	if main.has_method("_refresh_status"):
		main._refresh_status()   # round L game P2 3: the strip shows the project line at once
	if ctl.emote != null:
		ctl.emote.pop(str(project.get("emote", "sparkle")))
	show_project_chip(6.0)
	return true

# ---------------------------------------------------------------- the album moment's photo
## A moment unlocked: a gentle close-up on the guest and a photo of it (kept with the album).
func auto_photo(kind: String, step: int) -> String:
	if kind == "" or step <= 0:
		return ""
	if main.has_method("guest_close_up"):
		main.guest_close_up(true)
	# review round J U2: saved where the album looks for its moment tile (moment_<kind>_<index>)
	var comp = main.get("room_companion")
	var id := "moment_%s_%d" % [kind, step - 1]
	var path: String = comp.photo_path(id) if comp != null else "user://album/%s.png" % id
	moment_photos.append(path)
	if DisplayServer.get_name() == "headless" or get_viewport() == null:
		return path
	_grab_later(path, kind)
	return path

func _grab_later(path: String, kind: String, delay := 0.9) -> void:
	await get_tree().create_timer(delay).timeout
	if not is_inside_tree():
		return
	AsaCharacter.capture_still = true
	var hid := hide_hud_for_photo()   # review round K (game P3 10): the photo is the room, no HUD
	await RenderingServer.frame_post_draw
	await RenderingServer.frame_post_draw
	var img := get_viewport().get_texture().get_image()
	restore_hud(hid)
	AsaCharacter.capture_still = false
	if img != null and not img.is_empty():
		DirAccess.make_dir_recursive_absolute(path.get_base_dir())
		img.resize(int(img.get_width() / 3.0), int(img.get_height() / 3.0))
		img.save_png(path)
		if main.home_life != null:
			main.home_life.set_local("photos", path.get_file(), "%s|%s" % [HomeClock.date_string(), kind])
	if main.has_method("guest_close_up"):
		main.guest_close_up(false)

## Review round K (game P3 10): every UI CanvasLayer of main (the HUD, guest bar, cards, chips)
## is hidden for the moment's auto photo; returns what was hidden so it can come back.
var photo_hidden := 0   # tests
const PHOTO_UI_LAYER := 10   # UI layers (HUD 12, cards 16-21, bubbles 13-14); the light (5) stays
func hide_hud_for_photo() -> Array:
	var out: Array = []
	if main == null:
		return out
	for c in main.get_children():
		if c is CanvasLayer and (c as CanvasLayer).visible and (c as CanvasLayer).layer >= RoomRoundJ.PHOTO_UI_LAYER:
			(c as CanvasLayer).visible = false
			out.append(c)
	if main.room_hud != null and main.room_hud.visible and not out.has(main.room_hud):
		main.room_hud.visible = false
		out.append(main.room_hud)
	photo_hidden = out.size()
	return out

func restore_hud(hid: Array) -> void:
	for c in hid:
		if is_instance_valid(c):
			c.visible = true

# ---------------------------------------------------------------- the rain frog
func _sync_frog() -> void:
	var df = main.get("room_decor_f") if main != null else null
	if df == null:
		return
	if rain_visitor.is_empty():
		if frog != null and is_instance_valid(frog):
			frog.queue_free()
		frog = null
		return
	if frog == null or not is_instance_valid(frog):
		frog = RainFrog.new()
		frog.name = "RainFrog"
		frog.on_tap = func():
			frog_taps += 1
			if main.home_life != null:
				main.home_life.set_local("rainVisit", "frog", "1")
		df.add_child(frog)
	var poly: Array = df._poly()
	if poly.size() >= 4:
		frog.position = (poly[2] as Vector2).lerp(poly[3], 0.25) + Vector2(18, 26)
	frog.seen = bool(rain_visitor.get("seen", false))
	frog.queue_redraw()

class ProjectDots extends Control:
	var stage := 1
	var stages := 5
	func _draw() -> void:
		var r := size.y * 0.32
		for i in stages:
			var c := Vector2(r + i * (size.x - 2.0 * r) / maxf(1.0, stages - 1.0), size.y * 0.5)
			if i < stage:
				draw_circle(c, r, Color(0.9, 0.5, 0.62))
			else:
				draw_arc(c, r, 0, TAU, 16, Color(0.9, 0.5, 0.62, 0.6), maxf(1.5, r * 0.25))
			if i < stages - 1:
				var c2 := Vector2(r + (i + 1) * (size.x - 2.0 * r) / maxf(1.0, stages - 1.0), size.y * 0.5)
				draw_line(c + Vector2(r + 2, 0), c2 - Vector2(r + 2, 0), Color(0.9, 0.5, 0.62, 0.45), 1.5)

class RainFrog extends Node2D:
	var seen := false
	var on_tap: Callable
	var _t := 0.0
	func _process(delta: float) -> void:
		_t += delta
		queue_redraw()
	func rect_screen() -> Rect2:
		var x := get_global_transform_with_canvas()
		var a: Vector2 = x * Vector2(-22, -26)
		var b: Vector2 = x * Vector2(22, 6)
		return Rect2(a, b - a).abs()
	func _unhandled_input(ev: InputEvent) -> void:
		var pressed: bool = (ev is InputEventMouseButton and ev.pressed and ev.button_index == MOUSE_BUTTON_LEFT) or (ev is InputEventScreenTouch and ev.pressed)
		if pressed and rect_screen().grow(ScreenLayout.dp(8)).has_point(ev.position as Vector2):
			if on_tap.is_valid():
				on_tap.call()
			get_viewport().set_input_as_handled()
	func _draw() -> void:
		# a taro leaf over it, then a small painted green frog (code-drawn until the Asset art)
		var hop := absf(sin(_t * 1.6)) * 2.0 if not seen else 0.0
		draw_colored_polygon(PackedVector2Array([Vector2(-24, -22), Vector2(2, -34), Vector2(24, -20), Vector2(0, -16)]), Color(0.3, 0.55, 0.25))
		draw_line(Vector2(0, -16), Vector2(2, 0), Color(0.3, 0.48, 0.22), 2.0)
		var b := Vector2(0, -6 - hop)
		draw_circle(b + Vector2(0, 1), 8.6, Color(0.2, 0.42, 0.16))
		draw_circle(b, 8.0, Color(0.42, 0.7, 0.3))
		draw_circle(b + Vector2(-2, -2), 5.0, Color(0.52, 0.8, 0.38))
		for sx in [-4.0, 4.0]:
			draw_circle(b + Vector2(sx, -7), 2.8, Color(0.42, 0.7, 0.3))
			draw_circle(b + Vector2(sx, -7.4), 1.6, Color(1, 1, 1))
			draw_circle(b + Vector2(sx, -7.2), 0.9, Color(0.1, 0.1, 0.1))
		draw_arc(b + Vector2(0, -2), 3.0, 0.3, PI - 0.3, 8, Color(0.15, 0.3, 0.12), 1.0)


# ---------------------------------------------------------------- round N P1 3: the finish moment
const FINISH_ACTS := {"song": "sing", "cranes": "hang", "scarf": "wrap", "window_garden": "bloom", "kite": "show", "lantern": "show", "card": "show"}
const FINALE_S := 7.0       # round O P1 1: the least the moment lasts; it ends when "Cảm ơn Asa" is tapped
const FINALE_MAX_S := 90.0  # ...or after this long untouched (the player put the phone down)
var _finale_age := 0.0
var _finale_tapped := false
var finale_act := ""          # tests: the act Asa performs
var finale_months: Array = []    # months whose moment played (this run)
var _finale_pending := false
var _finale_t := 0.0
var finale_plays := 0            # tests
var finale_photo := ""           # tests: the album photo path of the last finale
var gift_card: PanelContainer = null
var _side_now := false
var _side_id := ""
var side_sessions := 0           # tests
var side_spot := ""              # tests: the placement the side project used

func dialog_open() -> bool:
	var rf = main.room_round_f if main != null else null
	return rf != null and (rf.name_prompt_up() or rf.story_card_up())

func finale_up() -> bool:
	return _finale_t > 0.0

## Round O P1 1: the strip's line during the moment (the finished stage: "Bài hát hoàn thành 5/5").
func finale_status() -> String:
	var n := str(project.get("stageNameEn" if english else "stageName", ""))
	var st := int(project.get("stages", 5))
	return "%s %d/%d" % [n, st, st] if n != "" else ""

## Round O P1 1: "Cảm ơn Asa" ends the moment (not before FINALE_S).
func finale_ok() -> void:
	_finale_tapped = true

## Asa performs the finished project where she worked on it, the finished prop shows, she hands the
## keepsake over and the album gets a photo; Kotlin hears LOCAL_SET project finale <month> once.
func play_finale() -> bool:
	if project.is_empty() or not bool(project.get("done", false)):
		_finale_pending = false
		return false
	var ctl = _ctl()
	if ctl == null or ctl.asa == null:
		return false
	var month := str(project.get("month", ""))
	UiFade.mark("finale_start")
	_finale_pending = false
	finale_months.append(month)
	finale_plays += 1
	_finale_t = FINALE_S
	_finale_age = 0.0
	_finale_tapped = false
	var f: Dictionary = project.get("finish", {}) if project.get("finish") is Dictionary else {}
	var pid_s := str(project.get("id", ""))
	var act := str(f.get("act", FINISH_ACTS.get(pid_s, "bloom")))
	sync_project_prop()
	if project_prop != null and is_instance_valid(project_prop):
		project_prop.finished = true
		project_prop.act = act
		project_prop.queue_redraw()
	var pid: String = main.room_round_f._placement_for(str(project.get("prop", ""))) if main.room_round_f != null else ""
	# review round O P1 1: Asa stands up (off the seat she worked on), turns to the camera and plays
	# the act for the whole moment (asa_character.play_act); the album photo is taken as it starts
	_work_pid = ""
	_work_status_t = 0.0
	_side_now = false
	finale_act = act
	# review round P GAME P1: she steps 1-2 tiles to a clear spot in front of the desk first (the
	# mai / the desk chair hid ~80 % of the moment), then plays the act there
	var clear := finale_spot()
	if clear != ctl.asa.tile and not bool(main.get("reduced_motion")):
		if ctl.asa.mode == AsaCharacter.Mode.POSE:
			ctl.asa._end_interaction("act")
		ctl.asa.walk_to(clear)
		_finale_goal = clear
		_finale_walk = act
		_finale_walk_t = FINALE_WALK_MAX_S
		finale_walks += 1
	else:
		if clear != ctl.asa.tile:
			ctl.asa.place_at(clear, "S")   # reduced motion: no walk, she is there
		ctl.asa.play_act(act, "S")
	if ctl.emote != null:
		ctl.emote.pop(str(f.get("emote", "sparkle")))
	# review round P GAME P2: a finale jingle and confetti over Asa (the moment had no sound / light)
	if main.home_sfx != null:
		main.home_sfx.play("finale", 30)
	# review round R UX P2: the confetti comes with the act (after the walk), not before it
	_finale_confetti_pending = true
	if _finale_walk == "":
		_finale_confetti_start()
	finale_fx += 1
	var line := str(f.get("lineEn" if english else "line", ""))
	_say(line if line != "" else str(project.get("closing", "")))
	_show_gift()
	finale_photo = _finale_photo(pid_s, month, _finale_walk == "")
	if main.home_life != null and month != "":
		main.home_life.set_local("project", "finale", month)
	if main.room_hud != null:
		main.room_hud.toast("")   # nothing stray over the moment (queued toasts wait: toast_blocked)
	if main.has_method("_refresh_status"):
		main._refresh_status()
	return true

var finale_fx := 0   # tests: jingle + confetti played
var _finale_confetti_pending := false
var _finale_confetti_t := 0.0
var _finale_confetti_gap := 0.0
const FINALE_CONFETTI_S := 2.4
func _finale_confetti_start() -> void:
	if not _finale_confetti_pending:
		return
	_finale_confetti_pending = false
	var ctl = _ctl()
	if main.room_juice == null or ctl == null or ctl.asa == null:
		return
	if ctl.speech != null:
		main.room_juice.avoid_rect = func(): return ctl.speech.bubble_rect()
	main.room_juice.confetti(_finale_confetti_at(), 40, ScreenLayout.dp(1.0))
	_finale_confetti_t = FINALE_CONFETTI_S
	_finale_confetti_gap = 0.0

func _finale_confetti_at() -> Vector2:
	var ctl = _ctl()
	return ctl.asa.get_global_transform_with_canvas() * ctl.asa.head_point() - Vector2(0, ScreenLayout.dp(10))

## a short trickle after the first burst, so a still taken a moment after the act starts still shows paper
func _tick_finale_confetti(delta: float) -> void:
	if _finale_confetti_t <= 0.0:
		return
	_finale_confetti_t -= delta
	_finale_confetti_gap -= delta
	var ctl = _ctl()
	if _finale_confetti_gap <= 0.0 and main.room_juice != null and ctl != null and ctl.asa != null:
		_finale_confetti_gap = 0.25
		main.room_juice.confetti(_finale_confetti_at(), 8, ScreenLayout.dp(1.0), false)
const FINALE_WALK_MAX_S := 3.0
const FINALE_CLEAR := 0.3           # a spot with <= 30 % of her covered keeps >= 70 % in view
var _finale_walk := ""
var _finale_goal := Vector2i(-1, -1)
var _finale_walk_t := 0.0
var finale_walks := 0               # tests
var finale_spot_cover := 0.0        # tests: the cover at the chosen spot

## Review round P GAME P1: the walkable tile within 2 of Asa where the fewest pieces in front
## cover her (her own tile when it is already clear; nearer wins a tie; never the door).
func finale_spot() -> Vector2i:
	var ctl = _ctl()
	var occ = main.get("room_occlusion")
	if ctl == null or ctl.asa == null or occ == null or main.room == null:
		return ctl.asa.tile if ctl != null and ctl.asa != null else Vector2i(-1, -1)
	var t0: Vector2i = ctl.asa.tile
	if ctl.asa.mode == AsaCharacter.Mode.POSE:
		var w: Vector2i = ctl.asa.pathfinder.nearest_walkable(t0)
		if w.x >= 0:
			t0 = w
	var c0: float = occ.cover_at(t0)
	finale_spot_cover = c0
	if c0 <= FINALE_CLEAR and main.room.is_walkable(t0):
		return t0
	var doors: Array = main.room.door_tiles()
	var best := t0
	var best_c := c0
	var best_d := 0
	for dy in range(-2, 3):
		for dx in range(-2, 3):
			var t := t0 + Vector2i(dx, dy)
			if t == t0 or not main.room.is_walkable(t) or doors.has(t):
				continue
			var plan: Dictionary = ctl.asa.pathfinder.plan(t0, t)
			if not bool(plan["reachable"]) or (plan["path"] as Array).size() > 5:
				continue
			var c: float = occ.cover_at(t)
			var d := maxi(absi(dx), absi(dy))
			# front of the desk first (toward the camera: larger x + y) when two spots are as clear
			if c < best_c - 0.02 or (absf(c - best_c) <= 0.02 and (d < best_d or (d == best_d and t.x + t.y > best.x + best.y))):
				best = t
				best_c = c
				best_d = d
	finale_spot_cover = best_c
	return best

func _tick_finale_walk(delta: float) -> void:
	if _finale_walk == "":
		return
	var ctl = _ctl()
	if ctl == null or ctl.asa == null:
		_finale_walk = ""
		return
	_finale_walk_t -= delta
	if not ctl.asa.is_walking() or _finale_walk_t <= 0.0:
		ctl.asa.play_act(_finale_walk, "S")
		_finale_walk = ""
		_finale_confetti_start()
		if _finale_photo_later != "" and DisplayServer.get_name() != "headless" and get_viewport() != null:
			_grab_later(_finale_photo_later, "", FINALE_PHOTO_S)
		_finale_photo_later = ""

func _finale_photo(pid_s: String, month: String, grab := true) -> String:
	var comp = main.get("room_companion")
	var id := "project_%s_%s" % [pid_s, month]
	var path: String = comp.photo_path(id) if comp != null else "user://album/%s.png" % id
	moment_photos.append(path)
	if grab and DisplayServer.get_name() != "headless" and get_viewport() != null:
		_grab_later(path, "", FINALE_PHOTO_S)
	elif not grab:
		_finale_photo_later = path   # round P: taken when the act starts (after her steps)
	return path
var _finale_photo_later := ""
const FINALE_PHOTO_S := 0.15
const OK_PINK := Color(0.9, 0.42, 0.58)   # round O P1 1: as the pose starts (two drawn frames in), not at 0.9 s

func _show_gift() -> void:
	var t := _t()
	var name := str(project.get("keepsakeNameEn" if english else "keepsakeName", ""))
	if name == "":
		return
	if gift_card == null or not is_instance_valid(gift_card):
		gift_card = main.room_r2._panel("GiftCard")
		var box := VBoxContainer.new()
		box.name = "Box"
		box.alignment = BoxContainer.ALIGNMENT_CENTER
		gift_card.add_child(box)
		for n in ["Title", "Name"]:
			var l := Label.new()
			l.name = n
			l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
			l.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CHIP if n == "Title" else RoomHud.TYPE_CHIP + 2))
			l.add_theme_color_override("font_color", Color(0.36, 0.24, 0.3))
			box.add_child(l)
		var ok := Button.new()
		ok.name = "Ok"
		ok.pressed.connect(finale_ok)
		# round O P1 1 / UX P2: a pink accent pill, its text at least the chips' size
		UiKit.style_primary(ok, int(ScreenLayout.touch(44) * 0.5))
		for st in ["normal", "hover", "pressed", "focus"]:
			var sb = ok.get_theme_stylebox(st)
			if sb is StyleBoxFlat:
				sb = (sb as StyleBoxFlat).duplicate()
				(sb as StyleBoxFlat).bg_color = OK_PINK.darkened(0.08) if st == "pressed" else OK_PINK
				(sb as StyleBoxFlat).border_color = OK_PINK.darkened(0.2)
				(sb as StyleBoxFlat).set_corner_radius_all(int(ScreenLayout.touch(44) * 0.5))
				ok.add_theme_stylebox_override(st, sb)
		for c in ["font_color", "font_hover_color", "font_pressed_color", "font_focus_color"]:
			ok.add_theme_color_override(c, Color.WHITE)
		ok.custom_minimum_size = Vector2(ScreenLayout.dp(150), ScreenLayout.touch(44))
		ok.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CHIP))
		box.add_child(ok)
		if gift_card.get_parent() != null:
			gift_card.reparent(self)
		else:
			add_child(gift_card)
	(gift_card.get_node("Box/Title") as Label).text = t["gift"]
	(gift_card.get_node("Box/Name") as Label).text = name
	(gift_card.get_node("Box/Ok") as Button).text = t["gift_ok"]
	gift_card.reset_size()
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	gift_card.position = Vector2(floor((vs.x - gift_card.size.x) * 0.5), floor(vs.y * 0.62 - gift_card.size.y * 0.5))
	_gift_placed = false
	_gift_off_world()
	gift_card.visible = true

## Review round N UX: the keepsake card keeps off Asa, the prop, the guest and the bubble (checked
## every frame while it shows: the bubble lands a frame later).
## Review round P GAME P3: the card keeps ONE position: it is placed once over a fixed list of
## spots, clear of Asa both where she stands and where the finale walk takes her (her keep-out
## rects shifted to the goal tile), and is not re-placed while she walks; later it moves only if
## something lands on it, to the first clear spot of the same list (its own spot first).
var gift_moves := 0   # tests: re-placements after the first
var _gift_placed := false
func _gift_cands(sz: Vector2, vs: Vector2) -> Array:
	var top: float = ScreenLayout.dp(16) + (main.room_hud.status_rect().end.y if main.room_hud != null and main.room_hud.has_method("status_rect") else 0.0)
	var low: float = floor(vs.y * 0.62 - sz.y * 0.5)
	var cx: float = floor((vs.x - sz.x) * 0.5)
	return [Vector2(cx, low), Vector2(cx, top), Vector2(floor(vs.x * 0.25 - sz.x * 0.5), low), Vector2(floor(vs.x * 0.75 - sz.x * 0.5), low),
		Vector2(floor(vs.x * 0.25 - sz.x * 0.5), top), Vector2(floor(vs.x * 0.75 - sz.x * 0.5), top)]

func _gift_keep() -> Array:
	var ctl = _ctl()
	var keep := world_keep_out(ctl)
	if _finale_walk != "" and _finale_goal.x >= 0 and ctl != null and ctl.asa != null:
		# where she will stand: the same rects moved by the walk's screen offset
		var xf: Transform2D = ctl.asa.get_global_transform_with_canvas()
		var parent_xf: Transform2D = (ctl.asa.get_parent() as Node2D).get_global_transform_with_canvas() if ctl.asa.get_parent() is Node2D else Transform2D.IDENTITY
		var d: Vector2 = parent_xf * Iso.grid_to_local(Vector2(_finale_goal) + Vector2(0.5, 0.5)) - xf.origin
		for r in keep.duplicate():
			keep.append(Rect2((r as Rect2).position + d, (r as Rect2).size))
	if project_chip != null and is_instance_valid(project_chip) and project_chip.visible:
		keep.append(project_chip.get_global_rect())
	if main.room_hud != null:
		keep.append_array(main.room_hud.occupied_rects(false))   # the dock and its collapse tab (r16 1.65: tab x gift)
	if main.has_method("card_rects"):   # and off the play card (the 1.65 capture: guest_play x gift)
		for c in main.card_rects():
			if gift_card != null and not (c as Rect2).is_equal_approx(gift_card.get_global_rect()):
				keep.append(c)
	return keep

func _gift_off_world() -> void:
	if gift_card == null or not is_instance_valid(gift_card) or main.room_hud == null:
		return
	if _gift_placed and _finale_walk != "":
		return   # placed for the walk's goal already: no slide while she walks
	var keep := _gift_keep()
	var sz := gift_card.size
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	var hits := func(q: Vector2) -> bool:
		for b in keep:
			if (b as Rect2).has_area() and Rect2(q, sz).intersects(b as Rect2):
				return true
		return false
	if _gift_placed and not hits.call(gift_card.position):
		return
	var cands := _gift_cands(sz, vs)
	var at: Vector2 = Vector2.INF
	for q in cands:
		if not hits.call(q):
			at = q
			break
	if at == Vector2.INF:
		# review round S TECH P2 2: nothing on the fixed list is clear (cpd 1.83: a guest walked in beside the card, every spot
		# hit something): the least-overlapping spot of the view, also when the card was already placed (it used to stay put,
		# on the guest, and the capture sent the guest away to hide it)
		at = main.room_hud.place_best(cands[0], sz, vs, keep).floor()
	if _gift_placed and not at.is_equal_approx(gift_card.position):
		gift_moves += 1
	gift_card.position = at
	_gift_placed = true

func gift_up() -> bool:
	return gift_card != null and is_instance_valid(gift_card) and gift_card.visible

func _tick_finale(delta: float) -> void:
	if _finale_t <= 0.0:
		return
	_tick_finale_walk(delta)
	_tick_finale_confetti(delta)
	# round O P1 1: the moment holds until "Cảm ơn Asa" (at least FINALE_S), then Asa's act ends
	_finale_age += delta
	if (_finale_tapped and _finale_age >= FINALE_S) or _finale_age >= FINALE_MAX_S:
		_finale_t = 0.0
		var ctl = _ctl()
		if ctl != null and ctl.asa != null:
			ctl.asa.end_act()
		if main.has_method("_refresh_status"):
			main._refresh_status()
	else:
		_finale_t = maxf(_finale_t, 1.0)
	if gift_card != null and is_instance_valid(gift_card):
		gift_card.visible = _finale_t > 0.0 and not dialog_open()
		if gift_card.visible:
			_gift_off_world()

var herbs_walks := 0   # tests: the herbs side project walked beside the plant
var _herbs_pid := ""
var _herbs_t := 0.0
const HERBS_RETRY_MAX_S := 6.0
func _tick_herbs(delta: float) -> void:
	if _herbs_pid == "":
		return
	_herbs_t -= delta
	var ctl = _ctl()
	if ctl == null or ctl.asa == null or _herbs_t <= 0.0:
		_herbs_pid = ""
		return
	if ctl.asa.mode == AsaCharacter.Mode.POSE:
		ctl.asa._end_interaction("act")
	if ctl.go_water(_herbs_pid, false, false):
		herbs_walks += 1
		_herbs_pid = ""

## A side-project session in a work hour after the finish (the status line, no points).
func _side_work(side: Dictionary, force: bool) -> bool:
	if side.is_empty() or finale_up() or _finale_pending:
		return false
	var ctl = _ctl()
	if ctl == null or ctl.asa == null:
		return false
	var h := int(ctl.get("clock_hour")) if ctl.get("clock_hour") != null else -1
	var slot := "side|%s|%d" % [HomeClock.date_string(), h]
	if not force:
		var hours: Array = side.get("hours", []) if side.get("hours") is Array else []
		if not hour_in(hours, h) or worked_slots.has(slot) or not _free_to_work():
			return false
		worked_slots[slot] = true
	side_sessions += 1
	_side_now = true
	_side_id = str(side.get("id", ""))
	var pid: String = main.room_round_f._placement_for(str(side.get("prop", ""))) if main.room_round_f != null else ""
	if str(side.get("pose", "")) == "water":
		# review round O P2 5: a watering side project (herbs by the plant): her own spot and pose
		_work_pid = ""
		_work_status_t = WORK_LINE_POSE_S
		# review round P GAME P3: she gets up first (a seat pose made go_water refuse, so she reacted
		# where she sat, away from the plant), walks beside the plant and faces it; a busy moment
		# retries for a few seconds instead of reacting in place
		if pid != "" and ctl.asa.mode == AsaCharacter.Mode.POSE:
			ctl.asa._end_interaction("act")
		if pid != "" and ctl.go_water(pid, false, false):
			herbs_walks += 1
		elif pid != "":
			_herbs_pid = pid
			_herbs_t = HERBS_RETRY_MAX_S
		else:
			ctl.asa.play_oneshot("react")
	else:
		var target := pid if pid == "" or _interactive(pid) else _seat_near(pid)
		_work_pid = target
		_work_status_t = WORK_LINE_MAX_S if target != "" else WORK_LINE_POSE_S
		if target != "" and not _posed_on(ctl, target):
			ctl.handle_command({"command": "INTERACT", "placementId": target})
		elif target == "":
			ctl.asa.play_oneshot("react")
	side_spot = pid
	if ctl.emote != null:
		ctl.emote.pop(str(side.get("emote", "sparkle")))
	_say(str(side.get("lineEn" if english else "line", "")))
	if main.has_method("_refresh_status"):
		main._refresh_status()
	return true
