class_name OverlayArbiter
extends RefCounted
## Round I UX: one arbiter for the room's cards. Only ONE card shows at a time, chosen by
## priority; a lower card waits (parks) while a higher one is up or wants the screen. Each card
## gets ONE fixed slot when it is granted, which is not recomputed while it stays open (no
## jumping). Quiet cards (story choice, week recap) also wait while the scene itself is the
## subject: a camera close-up, a seasonal moment (Christmas hang / star, a rain spell starting)
## or photo mode.

const PRIORITY := {
	"tip": 100,      # onboarding tip (+ scrim)
	"sheet": 90,     # shop / inventory / album book / Khác… panel
	"care": 85,      # care menu
	"micro": 80,     # tea / cook / teddy micro-moment, proposal
	"play": 75,      # 3 s guest play
	"lixi": 65,      # review round J: Tết lì xì envelopes, then the Tết chapter
	"story": 60,     # story choice card
	"goal": 55,      # round I GAME 5: Monday's weekly goal pick (1 of 2)
	"recap": 50,     # end-of-week recap
}
## Cards that wait while the scene is the subject (close-up, seasonal moment, photo mode).
const QUIET := ["story", "goal", "recap"]

var main
var _want := {}          # id -> true while that card has something to show
var _slots := {}         # id -> [Vector2 view size, Vector2 pos]
var season_t := 0.0      # seconds left of a seasonal moment
var holds := 0           # tests: how often a card had to wait
var last_reason := ""

func _init(m = null) -> void:
	main = m

func tick(delta: float) -> void:
	season_t = maxf(0.0, season_t - delta)

## A seasonal moment (Christmas ornament / star, rain beginning): quiet cards wait [secs].
func season_moment(secs := 6.0) -> void:
	season_t = maxf(season_t, secs)

func want(id: String, on: bool) -> void:
	if on:
		_want[id] = true
	else:
		_want.erase(id)
		_slots.erase(id)

## Which cards are on screen now (from the real nodes).
func showing() -> Array:
	var out: Array = []
	if main == null:
		return out
	var hud = main.room_hud
	if hud != null and hud.tip_panel != null and hud.tip_panel.visible:
		out.append("tip")
	if (hud != null and (hud.more_open or hud.sheet_open)) or (main.room_companion != null and main.room_companion.is_open()) \
			or (main.room_shop != null and main.room_shop.is_open()):
		out.append("sheet")
	if main.care_menu != null and main.care_menu.is_open():
		out.append("care")
	if main.room_r2 != null:
		for p in [main.room_r2.micro, main.room_r2.proposal]:
			if p != null and is_instance_valid(p) and p.is_visible_in_tree():
				out.append("micro")
				break
	if main.room_round_f != null:
		if main.room_round_f.play_up():
			out.append("play")
		if main.room_round_f.story_card_up():
			out.append("story")
	if main.get("room_round_j") != null and (main.room_round_j.lixi_up() or main.room_round_j.chapter_up()):
		out.append("lixi")
	if main.room_round_h != null and main.room_round_h.recap_up():
		out.append("recap")
	if main.room_round_h != null and main.room_round_h.has_method("goal_up") and main.room_round_h.goal_up():
		out.append("goal")
	return out

## Why the scene holds quiet cards back ("" = it does not).
func scene_busy() -> String:
	if main == null:
		return ""
	if main.photo_mode != null and main.photo_mode.active:
		return "photo"
	if season_t > 0.0:
		return "season"
	if bool(main.get("guest_cam_on")):
		return "close_up"
	var cam = main.camera
	if cam != null and not cam.companion and cam.fit_zoom > 0.0 and cam.target_zoom > cam.fit_zoom * 1.3:
		return "close_up"
	return ""

## May card [id] be on screen now? Not while another card shows or a higher one is waiting.
func may_show(id: String) -> bool:
	var p: int = int(PRIORITY.get(id, 0))
	if id in QUIET:
		var why := scene_busy()
		if why != "":
			last_reason = why
			return false
	for o in showing():
		if o != id:
			last_reason = "showing:" + str(o)
			return false
	for o in _want.keys():
		if o != id and int(PRIORITY.get(o, 0)) > p and not (o in QUIET and scene_busy() != ""):
			last_reason = "waiting:" + str(o)
			return false
	last_reason = ""
	return true

## The card's fixed slot: chosen once (clear of the HUD, Asa, the guest) and kept while it
## is open; chosen again only when the view size changes or after [release].
func slot(id: String, sz: Vector2, view: Vector2, want_at: Vector2) -> Vector2:
	var s = _slots.get(id)
	if s is Array and (s[0] as Vector2).is_equal_approx(view):
		return s[1]
	var at := want_at
	if main != null and main.room_hud != null:
		at = main.room_hud.place_best(want_at, sz, view, subject_rects())
	_slots[id] = [view, at]
	return at

## Review round K UX 4: what the scene is about right now (the Tết fruit tray while Tết is on, the
## guest in its close-up): a card's slot keeps clear of these too.
func subject_rects() -> Array:
	var out: Array = []
	if main == null:
		return out
	var df = main.get("room_decor_f")
	if df != null and df.get("tray_node") != null and is_instance_valid(df.tray_node) and df.tray_node.is_visible_in_tree():
		out.append(df.tray_node.screen_rect())
		# review round M UX 11: in the tray close-up Asa stands by the tray: the lì xì / chapter card
		# keeps off her too (it covered her in r12)
		if main.has_method("focus_rects"):
			var fr: Array = main.focus_rects()
			if not fr.is_empty() and (fr[0] as Rect2).has_area():
				out.append(fr[0])
	if bool(main.get("guest_cam_on")) and main.room_guests != null and str(main.room_guests.kind) != "":
		var gr: Rect2 = main.room_guests.screen_rect()
		var gx: float = main.room_guests.head_point().x
		out.append(Rect2(gx - gr.size.x * 0.3, main.room_guests.head_point().y - gr.size.y * 0.1, gr.size.x * 0.6, gr.end.y - main.room_guests.head_point().y + gr.size.y * 0.1))
	return out

func has_slot(id: String) -> bool:
	return _slots.has(id)

func release(id: String) -> void:
	_slots.erase(id)
