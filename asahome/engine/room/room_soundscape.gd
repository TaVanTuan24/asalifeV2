## G8 ambient sound (procedural, no audio files, nothing licensed): soft rain when the garden
## rains, morning birds 5 to 10 h, crickets at night. One quiet looped player; follows the sound
## setting (Hiệu ứng âm thanh / soundEnabled) and stops while the app is paused. Background music
## is not included (needs a music source decision).
class_name RoomSoundscape
extends Node

const RATE := 22050
const VOLUME_DB := -22.0

var sfx: HomeSfx = null
var life: RoomLife = null       # raining()
var lighting := "DAY"
var clock_hour := 12
var paused := false
var current := ""               # "" | rain | birds | crickets
var _player: AudioStreamPlayer
var _streams := {}

func _ready() -> void:
	_player = AudioStreamPlayer.new()
	_player.name = "Ambient"
	_player.volume_db = VOLUME_DB
	add_child(_player)

func _exit_tree() -> void:
	if _player != null:
		_player.stop()
		_player.stream = null

## Which bed fits now ("" = silence). Rain wins; birds in the morning; crickets at night.
func pick() -> String:
	if sfx == null or not sfx.enabled or paused:
		return ""
	if life != null and life.raining():
		return "rain"
	if lighting.begins_with("NIGHT") or clock_hour >= 20 or clock_hour < 5:
		return "crickets"
	if clock_hour >= 5 and clock_hour < 10:
		return "birds"
	return ""

func refresh() -> void:
	var want := pick()
	if want == current and (want == "" or (_player != null and _player.playing)):
		return
	current = want
	if _player == null:
		return
	if want == "":
		_player.stop()
		return
	_player.stream = stream(want)
	_player.play()

func set_time(p_lighting: String, hour: int) -> void:
	if p_lighting != "":
		lighting = p_lighting.to_upper()
	if hour >= 0:
		clock_hour = hour
	refresh()

func set_paused(on: bool) -> void:
	paused = on
	refresh()

func stream(kind: String) -> AudioStreamWAV:
	if not _streams.has(kind):
		match kind:
			"rain":
				_streams[kind] = _rain()
			"birds":
				_streams[kind] = _birds()
			_:
				_streams[kind] = _crickets()
	return _streams[kind]

func _wav(samples: PackedFloat32Array) -> AudioStreamWAV:
	var bytes := PackedByteArray()
	bytes.resize(samples.size() * 2)
	for i in samples.size():
		var v := int(clampf(samples[i], -1.0, 1.0) * 32767.0)
		bytes[i * 2] = v & 255
		bytes[i * 2 + 1] = (v >> 8) & 255
	var st := AudioStreamWAV.new()
	st.format = AudioStreamWAV.FORMAT_16_BITS
	st.mix_rate = RATE
	st.stereo = false
	st.data = bytes
	st.loop_mode = AudioStreamWAV.LOOP_FORWARD
	st.loop_begin = 0
	st.loop_end = samples.size()
	return st

## 3 s of soft low-passed noise with sparse drips; the loop seam is cross-faded.
func _rain() -> AudioStreamWAV:
	var rng := RandomNumberGenerator.new()
	rng.seed = 11
	var n := RATE * 3
	var out := PackedFloat32Array()
	out.resize(n)
	var lp := 0.0
	for i in n:
		lp += (rng.randf_range(-1.0, 1.0) - lp) * 0.18
		out[i] = lp * 0.55
	for d in 26:
		var at := rng.randi_range(0, n - 900)
		var hz := rng.randf_range(1800.0, 3200.0)
		for j in 700:
			out[at + j] += sin(TAU * hz * float(j) / RATE) * exp(-float(j) / 110.0) * 0.18
	return _wav(_seam(out, 2000))

## 6 s: a few two-note chirps and trills with silence between.
func _birds() -> AudioStreamWAV:
	var rng := RandomNumberGenerator.new()
	rng.seed = 5
	var n := RATE * 6
	var out := PackedFloat32Array()
	out.resize(n)
	for c in 7:
		var at := rng.randi_range(0, n - RATE / 2)
		var base := rng.randf_range(2600.0, 3800.0)
		var notes := rng.randi_range(2, 5)
		for k in notes:
			var start := at + k * int(RATE * 0.085)
			var len := int(RATE * 0.06)
			for j in len:
				var u := float(j) / float(len)
				var hz := base * (1.0 + 0.25 * u if k % 2 == 0 else 1.2 - 0.2 * u)
				if start + j < n:
					out[start + j] += sin(TAU * hz * float(j) / RATE) * sin(PI * u) * 0.32
	return _wav(_seam(out, 400))

## 4 s: pulsed high chirps of two crickets.
func _crickets() -> AudioStreamWAV:
	var n := RATE * 4
	var out := PackedFloat32Array()
	out.resize(n)
	for i in n:
		var t := float(i) / RATE
		var a := 0.5 + 0.5 * sin(TAU * 30.0 * t)
		var gate1 := 1.0 if fmod(t, 0.9) < 0.32 else 0.0
		var gate2 := 1.0 if fmod(t + 0.41, 1.3) < 0.26 else 0.0
		out[i] = (sin(TAU * 4400.0 * t) * gate1 * a + sin(TAU * 4800.0 * t) * gate2 * a * 0.7) * 0.10
	return _wav(_seam(out, 800))

static func _seam(a: PackedFloat32Array, fade: int) -> PackedFloat32Array:
	var n := a.size()
	for i in fade:
		var u := float(i) / float(fade)
		a[i] = a[i] * u + a[n - fade + i] * (1.0 - u)
	a.resize(n - fade)
	return a
