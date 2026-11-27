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
const BEAT_S := 0.6
const WINDOW_S := 0.14
const LAND_S := 1.5                 # ball / ribbon / carrot: the moment to tap
const MODE := {"puppy": "ball", "cat": "ribbon", "rabbit": "hop", "bird": "whistle", "hamster": "wheel", "squirrel": "pots"}
const T_VI := {"ball": "Chạm khi bóng chạm đất", "ribbon": "Chạm khi dải ruy băng xuống thấp nhất", "hop": "Chạm khi cà rốt tới chỗ bé thỏ",
	"whistle": "Huýt sáo theo nhịp (3 lần)", "wheel": "Quay bánh xe theo nhịp (3 lần)", "pots": "Hạt dẻ ở chậu nào?"}
const T_EN := {"ball": "Tap as the ball lands", "ribbon": "Tap as the ribbon swings lowest", "hop": "Tap as the carrot reaches the bunny",
	"whistle": "Whistle on the beat (3 times)", "wheel": "Spin the wheel on the beat (3 times)", "pots": "Which pot hides the acorn?"}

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

static func make(p_kind: String, seed_i: int, p_english := false) -> GuestPlay:
	var g := GuestPlay.new()
	g.kind = p_kind
	g.mode = str(MODE.get(p_kind, "ball"))
	g.english = p_english
	g.acorn_pot = absi(seed_i) % 3
	g.name = "GuestPlay"
	g._build()
	return g

func _build() -> void:
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1.0, 0.97, 0.95, 0.96)
	sb.border_color = Color(0.86, 0.62, 0.72)
	sb.set_border_width_all(int(maxf(1.0, ScreenLayout.dp(2.0))))
	sb.set_corner_radius_all(int(ScreenLayout.dp(18)))
	sb.set_content_margin_all(ScreenLayout.dp(12))
	add_theme_stylebox_override("panel", sb)
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", int(ScreenLayout.dp(8)))
	add_child(box)
	var title := Label.new()
	title.name = "Title"
	title.text = str((T_EN if english else T_VI).get(mode, ""))
	title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	title.add_theme_font_size_override("font_size", ScreenLayout.type(16))
	title.add_theme_color_override("font_color", Color(0.36, 0.24, 0.3))
	box.add_child(title)
	gauge = Control.new()
	gauge.name = "Gauge"
	gauge.custom_minimum_size = Vector2(ScreenLayout.touch(220), ScreenLayout.touch(110))
	gauge.mouse_filter = Control.MOUSE_FILTER_STOP
	gauge.draw.connect(_draw_gauge)
	gauge.gui_input.connect(_on_input)
	box.add_child(gauge)
	if mode == "pots":
		var row := HBoxContainer.new()
		row.name = "Pots"
		row.alignment = BoxContainer.ALIGNMENT_CENTER
		row.add_theme_constant_override("separation", int(ScreenLayout.dp(10)))
		for i in 3:
			var b := Button.new()
			b.name = "Pot_%d" % i
			b.text = ["A", "B", "C"][i]
			b.custom_minimum_size = Vector2(ScreenLayout.touch(64), ScreenLayout.touch(48))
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
	t += delta
	if gauge != null:
		gauge.queue_redraw()
	var need := 3 if mode in ["whistle", "wheel"] else 1
	if t >= PLAY_S or (mode != "pots" and taps.size() >= need and t >= (taps.back() as float) + 0.25) or (mode == "pots" and picked >= 0 and t >= 0.6):
		_finish()

func _on_input(ev: InputEvent) -> void:
	var down: bool = (ev is InputEventMouseButton and ev.pressed and ev.button_index == MOUSE_BUTTON_LEFT) or (ev is InputEventScreenTouch and ev.pressed)
	if down:
		tap()

## A tap on the play area (timing / rhythm modes).
func tap() -> bool:
	if done or mode == "pots":
		return false
	var need := 3 if mode in ["whistle", "wheel"] else 1
	if taps.size() >= need:
		return false
	taps.append(t)
	var good := tap_good(t)
	if good and on_beat_tap.is_valid():
		on_beat_tap.call()
	return good

func tap_good(at: float) -> bool:
	if mode in ["whistle", "wheel"]:
		var ph := fmod(at, BEAT_S)
		return minf(ph, BEAT_S - ph) <= WINDOW_S and at > 0.2
	return absf(at - LAND_S) <= WINDOW_S * 1.5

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
		return "great" if good >= 3 else ("good" if good >= 1 else "ok")
	if good >= 1:
		return "great"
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
	gauge.draw_line(Vector2(sz.x * 0.08, ground), Vector2(sz.x * 0.92, ground), Color(0.72, 0.6, 0.64), maxf(1.0, 2.0 * z))
	# the time bar
	var tb := clampf(t / PLAY_S, 0.0, 1.0)
	gauge.draw_rect(Rect2(Vector2(sz.x * 0.08, sz.y * 0.94), Vector2(sz.x * 0.84 * (1.0 - tb), 3.0 * z)), Color(0.9, 0.55, 0.68, 0.6))
	match mode:
		"ball":
			# arcs in from the left and lands at LAND_S on the target
			var u := clampf(t / LAND_S, 0.0, 1.2)
			var x := lerpf(sz.x * 0.15, sz.x * 0.62, minf(u, 1.0))
			var y := ground - sz.y * 0.6 * sin(PI * minf(u, 1.0)) - 10 * z
			if u > 1.0:
				y = ground - 10 * z - sz.y * 0.12 * sin(PI * (u - 1.0) * 5.0)
			_target(Vector2(sz.x * 0.62, ground), z)
			_blob(Vector2(x, y), 10 * z, Color(0.98, 0.5, 0.56), z)
		"ribbon":
			var a := sin(TAU * (t - LAND_S) / (LAND_S * 2.0) + PI * 0.5) * 0.9
			var top := Vector2(sz.x * 0.5, sz.y * 0.08)
			var tip := top + Vector2(sin(a) * sz.y * 0.6, cos(a) * sz.y * 0.62)
			_target(Vector2(sz.x * 0.5, top.y + sz.y * 0.62), z)
			gauge.draw_line(top, tip, Color(0.9, 0.42, 0.6), maxf(1.0, 3.0 * z), true)
			_blob(tip, 6 * z, Color(0.95, 0.6, 0.78), z)
		"hop":
			var x2 := lerpf(sz.x * 0.1, sz.x * 0.9, clampf(t / (LAND_S * 2.0), 0.0, 1.0))
			_target(Vector2(sz.x * 0.5, ground), z)
			_blob(Vector2(sz.x * 0.5, ground - 20 * z), 12 * z, Color(0.96, 0.94, 0.94), z)   # the bunny
			_blob(Vector2(x2, ground - 6 * z), 6 * z, Color(0.97, 0.56, 0.22), z)              # the carrot
		"whistle", "wheel":
			var ph := fmod(t, BEAT_S) / BEAT_S
			var pulse := maxf(0.0, 1.0 - ph * 3.0)
			var c := Vector2(sz.x * 0.5, sz.y * 0.45)
			var r := sz.y * 0.26
			gauge.draw_arc(c, r + pulse * 6 * z, 0, TAU, 40, Color(0.9, 0.55, 0.68, 0.35 + pulse * 0.5), maxf(1.0, 3.0 * z))
			if mode == "wheel":
				for i in 6:
					var ang := TAU * i / 6 + t * (2.0 + taps.size())
					gauge.draw_line(c, c + Vector2(cos(ang), sin(ang)) * r, Color(0.6, 0.5, 0.45), maxf(1.0, 2.0 * z))
			else:
				for i in 3:
					var on := i < taps.size()
					_blob(c + Vector2((i - 1) * r * 0.9, 0), 7 * z, Color(0.5, 0.75, 0.95) if on else Color(0.85, 0.85, 0.9), z)
		"pots":
			for i in 3:
				var px := sz.x * (0.25 + i * 0.25)
				var peek := t < 0.8 and i == acorn_pot
				gauge.draw_rect(Rect2(Vector2(px - 18 * z, ground - 26 * z), Vector2(36 * z, 26 * z)), Color(0.78, 0.5, 0.36))
				gauge.draw_rect(Rect2(Vector2(px - 21 * z, ground - 30 * z), Vector2(42 * z, 7 * z)), Color(0.66, 0.4, 0.3))
				if peek or (picked >= 0 and i == acorn_pot):
					_blob(Vector2(px, ground - 36 * z), 7 * z, Color(0.74, 0.5, 0.28), z)

func _target(p: Vector2, z: float) -> void:
	gauge.draw_arc(p, 14 * z, PI, TAU, 16, Color(0.95, 0.4, 0.6, 0.8), maxf(1.0, 2.5 * z))

func _blob(c: Vector2, r: float, col: Color, z: float) -> void:
	gauge.draw_circle(c + Vector2(0, r * 0.25), r * 1.05, col.darkened(0.35))
	gauge.draw_circle(c, r, col)
	gauge.draw_circle(c + Vector2(-r * 0.3, -r * 0.35), r * 0.3, col.lightened(0.45))
