## Round H GAME 5: one short (3 s) play per species, from the guest bar ("Chơi cùng bé"):
##  puppy  "ball"   tap as the ball lands (a timing tap)
##  cat    "ribbon" tap as the ribbon swings to the bottom (a timing tap)
##  rabbit "hop"    tap as the carrot passes under the bunny (a timing tap)
##  bird   "whistle" whistle back three notes on the beat (rhythm)
##  hamster "wheel" spin the wheel three times on the beat (rhythm)
##  squirrel "pots" find the pot with the acorn (one of three; it peeks once at the start)
## Ends after PLAY_S (or once the taps are in) with a tier: great / good / ok, sent to Kotlin as
## LOCAL_SET guestPlay <kind> <tier> by RoomRoundF.
class_name GuestPlay
extends PanelContainer

signal finished(kind: String, tier: String)

const PLAY_S := 3.0
const BEAT_S := 0.6                 # default; round I GAME 1: each play draws 0.5-0.7 s from its seed
const WINDOW_S := 0.14
const LAND_S := 1.5                 # default; round I GAME 1: each play draws 1.1-1.9 s from its seed
const STROKE_DP := 3.0              # round I UX 4: every stroke >= 3 dp
const MODE := {"puppy": "ball", "cat": "ribbon", "rabbit": "hop", "bird": "whistle", "hamster": "wheel", "squirrel": "pots"}
const T_VI := {"ball": "Chạm khi bóng chạm đất", "ribbon": "Chạm khi ruy băng xuống thấp nhất", "hop": "Chạm khi cà rốt tới chỗ bé thỏ",
	"whistle": "Huýt sáo theo nhịp (%d lần)", "wheel": "Quay bánh xe theo nhịp (%d lần)", "pots": "Hạt dẻ ở chậu nào?"}
const T_EN := {"ball": "Tap as the ball lands", "ribbon": "Tap as the ribbon swings lowest", "hop": "Tap as the carrot reaches the bunny",
	"whistle": "Whistle on the beat (%d times)", "wheel": "Spin the wheel on the beat (%d times)", "pots": "Which pot hides the acorn?"}

var kind := ""
var mode := ""
var t := 0.0
var taps: Array = []                # seconds of each tap
var picked := -1
var acorn_pot := 0
var done := false
var tier := ""
var english := false
var gauge: Control
var reduced_motion := false
var on_beat_tap: Callable           # main feedback (SFX + haptic) on a good tap
var land_s := LAND_S
var beat_s := BEAT_S
## Review round J G3: the play grows with friendship (Kotlin's treats[].playLevel):
## level 1 (5+ visits) = a smaller window and a second beat (timing modes), level 2 (10+) =
## smaller again; the squirrel hides the acorn under 4 pots at level 2.
var level := 0
var land2_s := 0.0                  # the second beat (0 = none)
var pots := 3
## Review round J U1: the play waits (no clock) until the guest's strip is loaded.
var hold := false
## Review round K: rounds of one visit and the good+ run so far (the streak meter; rewards only)
const ROUNDS := 3
var round_i := 1
var streak := 0
## Review round K UX 2: the card is wide enough that the instruction takes 2 balanced lines
const CARD_DP := 250.0   # review round N UX P2 6: wider for the card type (>= 0.9x the chip)
var title_lines := 0   # tests

## Lines [l] shows at [width]: its explicit breaks, each wrapped by the font when autowrap is on.
static func title_line_count(l: Label, width: float) -> int:
	var font: Font = l.get_theme_font("font")
	var fs := l.get_theme_font_size("font_size")
	var n := 0
	for line in l.text.split("\n"):
		var w := font.get_string_size(line, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x
		n += maxi(1, int(ceil(w / maxf(width, 1.0)))) if l.autowrap_mode != TextServer.AUTOWRAP_OFF else 1
	return n

## Round L game P2 6: rounds 2 and 3 of a visit each get their own twist, per mode:
##  timing (ball / ribbon / hop): round 2 "double" (a second beat), round 3 "fake" (a fake-out
##    dip before the real moment: a tap there misses)
##  rhythm (whistle / wheel):      round 2 "double" (4 notes), round 3 "moving" (the tempo speeds
##    up after the second note)
##  pots:                           round 2 "double" (one more pot), round 3 "moving" (the acorn
##    hops to another pot during the peek)
const T_TWIST_VI := {"double": "Vòng 2: hai nhịp liền", "fake": "Vòng 3: coi chừng nhịp giả", "moving": "Vòng 3: nhịp đổi giữa chừng", "moving_pots": "Vòng 3: hạt dẻ chạy chỗ khác", "double_pots": "Vòng 2: thêm một chậu", "double_rhythm": "Vòng 2: thêm một nhịp"}
const T_TWIST_EN := {"double": "Round 2: a double beat", "fake": "Round 3: watch for the fake-out", "moving": "Round 3: the beat changes", "moving_pots": "Round 3: the acorn moves", "double_pots": "Round 2: one more pot", "double_rhythm": "Round 2: one more beat"}
var twist := ""
var fake_s := 0.0          # "fake": the fake dip's time
var shift_at := 0.0        # "moving" rhythm: the tempo shift's time
var beat2_s := 0.0         # ... the faster beat after it
var acorn_from := -1       # "moving" pots: where the acorn peeks first
static func make(p_kind: String, seed_i: int, p_english := false, p_level := 0, p_round := 1) -> GuestPlay:
	var g := GuestPlay.new()
	g.kind = p_kind
	g.mode = str(MODE.get(p_kind, "ball"))
	g.english = p_english
	g.level = clampi(p_level, 0, 2)
	g.pots = 4 if g.mode == "pots" and g.level >= 2 else 3
	g.acorn_pot = absi(seed_i) % g.pots
	var rng := RandomNumberGenerator.new()
	rng.seed = absi(seed_i) * 2654435761 + 17
	g.land_s = snappedf(rng.randf_range(1.1, 1.9), 0.01)
	g.beat_s = snappedf(rng.randf_range(0.5, 0.7), 0.01)
	if g.level >= 1 and g.mode in ["ball", "ribbon", "hop"]:
		g.land2_s = snappedf(g.land_s + rng.randf_range(0.8, 1.0), 0.01)
	g.round_i = clampi(p_round, 1, ROUNDS)
	g._apply_twist(rng)
	g.name = "GuestPlay"
	g._build()
	return g

func _apply_twist(rng: RandomNumberGenerator) -> void:
	var timing := mode in ["ball", "ribbon", "hop"]
	if round_i == 2:
		if mode == "pots":
			twist = "double_pots"
			pots = mini(4, pots + 1)
		else:
			twist = "double"
			if timing:
				# a second beat (closer than the level-1 one when that is already there)
				land2_s = snappedf(land_s + (0.55 if land2_s > 0.0 else rng.randf_range(0.8, 1.0)), 0.01)
	elif round_i == 3:
		if timing:
			twist = "fake"
			land_s = maxf(land_s, 1.3)
			fake_s = snappedf(land_s - 0.55, 0.01)
		elif mode == "pots":
			twist = "moving_pots"
			acorn_from = acorn_pot
			acorn_pot = (acorn_pot + 1 + rng.randi_range(0, pots - 2)) % pots
		else:
			twist = "moving"
			shift_at = beat_s * 2.0
			beat2_s = snappedf(beat_s * 0.75, 0.01)

## Review round M P1 5: the beat at [at] (0..1 phase) with the "moving" tempo change: the card's
## pulse, the guest's hops and the room cue all use this (the change is visible, not only scored).
func beat_phase(at: float) -> float:
	if mode in ["whistle", "wheel"] and twist == "moving" and at > shift_at and beat2_s > 0.0:
		return fmod(at - shift_at, beat2_s) / beat2_s
	return fmod(at, beat_s) / beat_s

func beat_len(at: float) -> float:
	return beat2_s if mode in ["whistle", "wheel"] and twist == "moving" and at > shift_at and beat2_s > 0.0 else beat_s

func tempo_changed(at: float) -> bool:
	return twist == "moving" and mode in ["whistle", "wheel"] and at > shift_at

## Review round M P1 5: the fake-out moves the REAL ball / carrot / ribbon: a 0..1 dip around
## fake_s (0 elsewhere), so the player sees it dip and come back up.
const FAKE_DIP_S := 0.22
## Captures only (capture_r13 pixel diffs): false draws the round without its twist marks, so a
## frame with them can be compared to one without (the twist is proven visible on the capture).
var marks := true
func fake_dip(at: float) -> float:
	if not marks:
		return 0.0
	if twist != "fake" or reduced_motion:
		return 0.0 if twist != "fake" else (1.0 if absf(at - fake_s) < FAKE_DIP_S * 0.5 else 0.0)
	var d := absf(at - fake_s)
	return clampf(1.0 - d / FAKE_DIP_S, 0.0, 1.0)

## Review round M P2 6: the ribbon's swing angle, the SAME phase as the room's (0 at the low point
## at land_s, +-0.9 at the ends); the card's mini ribbon was a quarter cycle off (+PI/2).
func ribbon_angle(at: float) -> float:
	return 0.9 * sin(TAU * (at - land_s) / (land_s * 2.0))

## Review round N P1 2: the rhythm modes' round 2 adds a 4th note (not a quick double beat), so
## its label says so; the title's count comes from need_taps().
func twist_text() -> String:
	var k := "double_rhythm" if twist == "double" and mode in ["whistle", "wheel"] else twist
	return str((T_TWIST_EN if english else T_TWIST_VI).get(k, ""))

func title_text() -> String:
	var raw := str((T_EN if english else T_VI).get(mode, ""))
	return raw % need_taps() if raw.contains("%d") else raw

const TIME_BAR_Y := 0.88
var tray_on := false   # review round J ART: the gauge tray 9-slice is there
var tray_k := 0        # tests: the tray variant last drawn
func _build() -> void:
	# review round J U1: a small painted-style frame next to the guest (warm paper, soft shadow,
	# a thin warm edge; no heavy outline), the play itself happens in the room (GuestPlayProp)
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1.0, 0.965, 0.92, 0.94)
	sb.border_color = Color(0.82, 0.66, 0.56, 0.7)
	sb.set_border_width_all(int(maxf(1.0, ScreenLayout.dp(1.5))))
	sb.set_corner_radius_all(int(ScreenLayout.dp(14)))
	sb.set_content_margin_all(ScreenLayout.dp(8))
	sb.shadow_color = Color(0.35, 0.22, 0.18, 0.18)
	sb.shadow_size = int(ScreenLayout.dp(6))
	sb.shadow_offset = Vector2(0, ScreenLayout.dp(2))
	# review round J ART: the hand-drawn guest card (UiBars 9-slice, content margin dp(8))
	# (variant from the real on-screen size, borders kept at their dp size: UiBars.draw_nine)
	add_theme_stylebox_override("panel", sb)
	UiBars.paint_panel(self, "ui_guest_panel_9s", ScreenLayout.dp(8), ScreenLayout.dp(8))
	tray_on = not UiBars.available(UiBars.DIR, "ui_guest_gauge_9s").is_empty()
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", int(ScreenLayout.dp(4)))
	add_child(box)
	var title := Label.new()
	title.name = "Title"
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.custom_minimum_size.x = ScreenLayout.touch(CARD_DP)
	# round L UX P2 5: the title holds to 2 lines (a size or two smaller before a 3rd line)
	var raw := title_text()
	for fs in [RoomHud.TYPE_CARD_MIN]:
		title.add_theme_font_size_override("font_size", ScreenLayout.type(fs))
		title.text = UiKit.balanced(raw, title, ScreenLayout.touch(CARD_DP))
		title_lines = title_line_count(title, ScreenLayout.touch(CARD_DP))
		if title_lines <= 2:
			break
	title.add_theme_color_override("font_color", Color(0.36, 0.24, 0.3))
	box.add_child(title)
	if twist != "":
		var tw := Label.new()
		tw.name = "Twist"
		tw.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		tw.add_theme_font_size_override("font_size", ScreenLayout.type(RoomHud.TYPE_CARD_MIN))
		tw.add_theme_color_override("font_color", Color(0.78, 0.34, 0.5))
		tw.text = twist_text()
		box.add_child(tw)
	gauge = Control.new()
	gauge.name = "Gauge"
	gauge.custom_minimum_size = Vector2(ScreenLayout.touch(CARD_DP), ScreenLayout.touch(72))
	gauge.mouse_filter = Control.MOUSE_FILTER_STOP
	gauge.draw.connect(_draw_gauge)
	gauge.gui_input.connect(_on_input)
	box.add_child(gauge)
	if mode == "pots":
		var row := HBoxContainer.new()
		row.name = "Pots"
		row.alignment = BoxContainer.ALIGNMENT_CENTER
		row.add_theme_constant_override("separation", int(ScreenLayout.dp(10)))
		for i in pots:
			var b := Button.new()
			b.name = "Pot_%d" % i
			b.text = ["A", "B", "C", "D"][i]
			b.custom_minimum_size = Vector2(ScreenLayout.touch(48), ScreenLayout.touch(48))
			UiKit.style_secondary(b, 16)
			b.pressed.connect(pick.bind(i))
			row.add_child(b)
		box.add_child(row)

func _process(delta: float) -> void:
	if done:
		return
	tick(delta)

func tick(delta: float) -> void:
	if done:
		return
	if hold:
		return
	t += delta
	if gauge != null:
		gauge.queue_redraw()
	var need := need_taps()
	if t >= maxf(PLAY_S, maxf(land_s, land2_s) + 0.6) or (mode != "pots" and taps.size() >= need and t >= (taps.back() as float) + 0.25) or (mode == "pots" and picked >= 0 and t >= 0.6):
		_finish()

func _on_input(ev: InputEvent) -> void:
	var down: bool = (ev is InputEventMouseButton and ev.pressed and ev.button_index == MOUSE_BUTTON_LEFT) or (ev is InputEventScreenTouch and ev.pressed)
	if down:
		tap()

## A tap on the play area (timing / rhythm modes).
func tap() -> bool:
	if done or mode == "pots":
		return false
	var need := need_taps()
	if taps.size() >= need or hold:
		return false
	taps.append(t)
	var good := tap_good(t)
	if good and on_beat_tap.is_valid():
		on_beat_tap.call()
	return good

## Review round J G3: the window narrows with the level (1.0 / 0.8 / 0.65).
func window_s() -> float:
	return WINDOW_S * [1.0, 0.8, 0.65][level]

func need_taps() -> int:
	if mode in ["whistle", "wheel"]:
		return 4 if twist == "double" else 3
	return 2 if land2_s > 0.0 else 1

func tap_good(at: float) -> bool:
	if mode in ["whistle", "wheel"]:
		if twist == "moving" and at > shift_at:
			var p2 := fmod(at - shift_at, beat2_s)
			return minf(p2, beat2_s - p2) <= window_s()
		var ph := fmod(at, beat_s)
		return minf(ph, beat_s - ph) <= window_s() and at > 0.2
	if twist == "fake" and absf(at - fake_s) < absf(at - land_s):
		return false   # fell for the fake-out
	var near := absf(at - land_s)
	if land2_s > 0.0:
		near = minf(near, absf(at - land2_s))
	return near <= window_s() * 1.5

func pick(i: int) -> void:
	if done or picked >= 0:
		return
	picked = i
	if i == acorn_pot and on_beat_tap.is_valid():
		on_beat_tap.call()

func result_tier() -> String:
	if mode == "pots":
		return "great" if picked == acorn_pot else ("good" if picked >= 0 else "ok")
	var good := taps.filter(func(x): return tap_good(float(x))).size()
	if mode in ["whistle", "wheel"]:
		return "great" if good >= need_taps() else ("good" if good >= 1 else "ok")
	if good >= need_taps():
		return "great"
	if good >= 1:
		return "good"
	return "good" if taps.size() > 0 else "ok"

func _finish() -> void:
	if done:
		return
	done = true
	tier = result_tier()
	finished.emit(kind, tier)

# ---------------------------------------------------------------- drawing (dp-scaled strokes)
func _draw_gauge() -> void:
	var z := ScreenLayout.dp(1.0)
	var sz := gauge.size
	var ground := sz.y * 0.82
	var sw := maxf(1.0, STROKE_DP * z)
	if tray_on:   # review round J ART: the inset paper tray under everything
		tray_k = UiBars.draw_nine(gauge, "ui_guest_gauge_9s", Rect2(Vector2.ZERO, sz))
	gauge.draw_line(Vector2(sz.x * 0.08, ground), Vector2(sz.x * 0.92, ground), Color(0.72, 0.6, 0.64), sw)
	# the time bar (review round J: at 0.88 h, inside the tray's bottom band)
	var tb := clampf(t / PLAY_S, 0.0, 1.0)
	gauge.draw_rect(Rect2(Vector2(sz.x * 0.08, sz.y * TIME_BAR_Y), Vector2(sz.x * 0.84 * (1.0 - tb), 4.0 * z)), Color(0.9, 0.55, 0.68, 0.6))
	_draw_rounds(sz, z)
	if twist == "fake" and absf(t - fake_s) < 0.25:
		_fake_ring(Vector2(sz.x * 0.36, ground), z)   # round L P2 6: the fake-out flashes a decoy ring
	var dip := fake_dip(t)   # round M P1 5: ...and the real ball / carrot / ribbon dips toward it
	match mode:
		"ball":
			# arcs in from the left and lands at land_s on the target
			var u := clampf(t / land_s, 0.0, 1.2)
			var x := lerpf(sz.x * 0.15, sz.x * 0.62, minf(u, 1.0))
			var y := ground - sz.y * 0.6 * sin(PI * minf(u, 1.0)) - 10 * z
			if u > 1.0:
				y = ground - 10 * z - sz.y * 0.12 * sin(PI * (u - 1.0) * 5.0)
			y = lerpf(y, ground - 10 * z, dip * 0.85)
			if dip > 0.0:
				fake_dips_drawn += 1
			_target(Vector2(sz.x * 0.62, ground), z)
			if land2_s > 0.0:
				_beat_dot(Vector2(sz.x * 0.82, ground), z, land2_s)
			_blob(Vector2(x, y), 10 * z, Color(0.98, 0.5, 0.56), z)
		"ribbon":
			var a := ribbon_angle(t) * (1.0 - dip)   # round M P2 6: in phase with the room's ribbon
			if dip > 0.0:
				fake_dips_drawn += 1
			var top := Vector2(sz.x * 0.5, sz.y * 0.08)
			var tip := top + Vector2(sin(a) * sz.y * 0.6, cos(a) * sz.y * 0.62)
			_target(Vector2(sz.x * 0.5, top.y + sz.y * 0.62), z)
			if land2_s > 0.0:
				_beat2_mark(Vector2(sz.x * 0.5, top.y + sz.y * 0.62), z)   # round M P1 5: the second beat
			gauge.draw_line(top, tip, Color(0.9, 0.42, 0.6), sw, true)
			_blob(tip, 6 * z, Color(0.95, 0.6, 0.78), z)
		"hop":
			var x2 := lerpf(sz.x * 0.1, sz.x * 0.9, clampf(t / (land_s * 2.0), 0.0, 1.0))
			if land2_s > 0.0 and t > land_s:   # round M P1 5: the carrot comes back for the second beat
				x2 = lerpf(sz.x * 0.9, sz.x * 0.5, clampf((t - land_s) / maxf(0.1, land2_s - land_s), 0.0, 1.0)) if t < land2_s else lerpf(sz.x * 0.5, sz.x * 0.2, clampf((t - land2_s) / 0.6, 0.0, 1.0))
			_target(Vector2(sz.x * 0.5, ground), z)
			if land2_s > 0.0:
				_beat2_mark(Vector2(sz.x * 0.5, ground), z)
			_blob(Vector2(sz.x * 0.5, ground - 20 * z), 12 * z, Color(0.96, 0.94, 0.94), z)   # the bunny
			var cy := ground - 6 * z + dip * 10.0 * z   # the fake-out: the carrot dips (a hop-like bob)
			if dip > 0.0:
				fake_dips_drawn += 1
			_blob(Vector2(x2, cy), 6 * z, Color(0.97, 0.56, 0.22), z)                          # the carrot
		"whistle", "wheel":
			# round M P1 5: the pulse follows the real beat (faster, and amber, after the tempo change)
			var ph := beat_phase(t)
			var pulse := maxf(0.0, 1.0 - ph * 3.0)
			var c := Vector2(sz.x * 0.5, sz.y * 0.45)
			var r := sz.y * 0.26
			var pc := PULSE_FAST if tempo_changed(t) else PULSE
			gauge.draw_arc(c, r + pulse * 6 * z, 0, TAU, 40, Color(pc, 0.35 + pulse * 0.5), sw)
			if tempo_changed(t):
				tempo_drawn += 1
				_fast_mark(c + Vector2(r + 14 * z, -r), z)
			if mode == "wheel":
				for i in 6:
					var ang := TAU * i / 6 + t * (2.0 + taps.size()) * (beat_s / beat_len(t))
					gauge.draw_line(c, c + Vector2(cos(ang), sin(ang)) * r, Color(0.6, 0.5, 0.45), sw)
			else:
				# round M UX 8 / P1 5: one music note per beat to whistle (4 on the double round)
				var n := need_taps() if marks else mini(need_taps(), 3)
				notes_drawn = n
				# wrap-up: spread across the card (they overlapped each other and the ring at 0.9 r)
				var step := maxf(r * (0.9 if n <= 3 else 0.7), sz.x * (0.17 if n <= 3 else 0.14))
				for i in n:
					_note(c + Vector2((i - (n - 1) * 0.5) * step, 2 * z), z, i < taps.size(), sw)
		"pots":
			for i in pots:
				var px := sz.x * (1.0 + i) / (pots + 1.0)
				var peek := (t < 0.8 and i == acorn_pot) if acorn_from < 0 else ((t < 0.45 and i == acorn_from) or (t >= 0.45 and t < 0.9 and i == acorn_pot))
				gauge.draw_rect(Rect2(Vector2(px - 18 * z, ground - 26 * z), Vector2(36 * z, 26 * z)), Color(0.78, 0.5, 0.36))
				gauge.draw_rect(Rect2(Vector2(px - 21 * z, ground - 30 * z), Vector2(42 * z, 7 * z)), Color(0.66, 0.4, 0.3))
				if peek or (picked >= 0 and i == acorn_pot):
					_blob(Vector2(px, ground - 36 * z), 7 * z, Color(0.74, 0.5, 0.28), z)

## Review round J G3: the second beat's small marker (fills as it comes).
## Review round K: the round / streak meter (top right): a filled heart per good round in a row,
## a ring for this round, a dot for the rounds still to come.
var rounds_drawn := 0   # tests
func _draw_rounds(sz: Vector2, z: float) -> void:
	rounds_drawn += 1
	var r := 4.0 * z
	for i in ROUNDS:
		var c := Vector2(sz.x - (ROUNDS - i) * 12.0 * z - 4.0 * z, 10.0 * z)
		if i < round_i - 1:
			gauge.draw_circle(c, r, Color(0.93, 0.42, 0.56) if i >= round_i - 1 - streak else Color(0.8, 0.72, 0.75))
		elif i == round_i - 1:
			gauge.draw_arc(c, r, 0.0, TAU, 16, Color(0.93, 0.42, 0.56), 1.5 * z, true)
		else:
			gauge.draw_circle(c, r * 0.5, Color(0.8, 0.72, 0.75))

var fake_drawn := 0   # tests
var fake_dips_drawn := 0   # tests (round M): frames the real ball / carrot / ribbon dipped
var tempo_drawn := 0       # tests (round M): frames the faster beat showed
var notes_drawn := 0       # tests (round M): note slots on the whistle card
var beat2_drawn := 0       # tests (round M): frames the second-beat marker showed
const PULSE := Color(0.9, 0.55, 0.68)
const PULSE_FAST := Color(0.95, 0.62, 0.2)
const NOTE_ON := Color(0.3, 0.52, 0.86)
const NOTE_OFF := Color(0.62, 0.58, 0.66)

## Round M UX 8: a music note (head + stem + flag), filled once whistled, a soft outline before.
func _note(c: Vector2, z: float, on: bool, sw: float) -> void:
	var col := NOTE_ON if on else NOTE_OFF
	var head := c + Vector2(-2 * z, 6 * z)
	gauge.draw_set_transform(head, -0.35, Vector2(1.25, 0.9))
	if on:
		gauge.draw_circle(Vector2.ZERO, 5 * z, col)
	else:
		gauge.draw_arc(Vector2.ZERO, 4.4 * z, 0, TAU, 20, col, maxf(1.0, sw * 0.6), true)
	gauge.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	var st := head + Vector2(4.6 * z, -1 * z)
	gauge.draw_line(st, st + Vector2(0, -16 * z), col, maxf(1.0, sw * 0.6), true)
	gauge.draw_line(st + Vector2(0, -16 * z), st + Vector2(6 * z, -10 * z), col, maxf(1.0, sw * 0.6), true)

## Round M P1 5: "faster" chevrons beside the pulse once the tempo changed.
func _fast_mark(p: Vector2, z: float) -> void:
	if not marks:
		return
	for i in 2:
		var o := p + Vector2(i * 6 * z, 0)
		gauge.draw_polyline(PackedVector2Array([o + Vector2(-3 * z, -4 * z), o + Vector2(1 * z, 0), o + Vector2(-3 * z, 4 * z)]), PULSE_FAST, maxf(1.0, 2.0 * z), true)

## Round M P1 5: the second beat's marker on the target: a "2" ring that fills as the second
## moment comes (and stays empty before the first).
func _beat2_mark(p: Vector2, z: float) -> void:
	if not marks:
		return
	beat2_drawn += 1
	var near := clampf(1.0 - absf(t - land2_s) / 0.6, 0.0, 1.0) if t > land_s else 0.0
	var q := p + Vector2(22 * z, -16 * z)
	gauge.draw_circle(q, 8 * z, Color(1, 1, 1, 0.9))
	gauge.draw_arc(q, 8 * z, 0, TAU, 20, Color(0.95, 0.4, 0.6, 0.6 + near * 0.4), maxf(1.0, 2.0 * z), true)
	if near > 0.0:
		gauge.draw_circle(q, 6 * z * near, Color(0.95, 0.4, 0.6, 0.85))
	var f: Font = get_theme_default_font()
	gauge.draw_string(f, q + Vector2(-3.5 * z, 4.5 * z), "2", HORIZONTAL_ALIGNMENT_LEFT, -1, int(11 * z), Color(0.5, 0.2, 0.32))
func _fake_ring(p: Vector2, z: float) -> void:
	fake_drawn += 1
	gauge.draw_arc(p, 12 * z, 0, TAU, 24, Color(0.6, 0.55, 0.6, 0.55), maxf(1.0, STROKE_DP * z * 0.7), true)

func _beat_dot(p: Vector2, z: float, at: float) -> void:
	var near := clampf(1.0 - absf(t - at) / 0.6, 0.0, 1.0)
	gauge.draw_arc(p, 9 * z, 0, TAU, 24, Color(0.95, 0.4, 0.6, 0.5 + near * 0.4), maxf(1.0, STROKE_DP * z), true)

## Round I UX 4: a full target ring with a soft glow that swells as the moment comes.
var ring_glow := 0.0   # tests
## Review round O tech P1: the glow is a pure function of the play's own clock [at] (its ticks),
## never of wall-clock time, so a test drives it with explicit ticks.
func glow_at(at: float) -> float:
	var d := absf(at - land_s)
	if land2_s > 0.0:
		d = minf(d, absf(at - land2_s))
	return clampf(1.0 - d / 0.6, 0.0, 1.0)

func _target(p: Vector2, z: float) -> void:
	var near := glow_at(t)
	ring_glow = near
	for i in 3:   # glow
		gauge.draw_circle(p, (18.0 + i * 5.0 + near * 4.0) * z, Color(1.0, 0.55, 0.72, (0.10 + near * 0.12) / (i + 1)))
	gauge.draw_arc(p, 14 * z, 0, TAU, 32, Color(0.95, 0.4, 0.6, 0.9), maxf(1.0, STROKE_DP * z), true)

func _blob(c: Vector2, r: float, col: Color, z: float) -> void:
	gauge.draw_circle(c + Vector2(0, r * 0.25), r * 1.05, col.darkened(0.35))
	gauge.draw_circle(c, r, col)
	gauge.draw_circle(c + Vector2(-r * 0.3, -r * 0.35), r * 0.3, col.lightened(0.45))
