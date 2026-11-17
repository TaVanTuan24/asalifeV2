## Tiny procedural UI sounds + a short haptic. No audio files to ship.
## Honours host.hello.soundEnabled (default true).
class_name HomeSfx
extends Node

var enabled := true
var haptic_enabled := true
var _player: AudioStreamPlayer
var _streams := {}

func _ready() -> void:
	_player = AudioStreamPlayer.new()
	_player.name = "Player"
	_player.volume_db = -6.0
	add_child(_player)
	_streams["click"] = _pluck(880.0, 0.06, 0.28)
	_streams["open"] = _pluck(660.0, 0.10, 0.32)
	_streams["buy"] = _chord([523.25, 659.25, 783.99], 0.22, 0.30)
	_streams["place"] = _pluck(392.0, 0.12, 0.34)
	_streams["error"] = _pluck(196.0, 0.16, 0.36)
	_streams["speech"] = _pluck(784.0, 0.08, 0.22)
	_streams["tip"] = _chord([523.25, 784.0], 0.16, 0.24)

func set_enabled(on: bool) -> void:
	enabled = on
	if not on and _player != null and _player.playing:
		_player.stop()

func play(kind: String, buzz_ms := 0) -> void:
	if not enabled:
		return
	if _streams.has(kind) and _player != null:
		_player.stream = _streams[kind]
		_player.play()
	if buzz_ms > 0:
		haptic(buzz_ms)

func haptic(ms: int = 14) -> void:
	if not enabled or not haptic_enabled or ms <= 0:
		return
	Input.vibrate_handheld(ms)

func _pluck(hz: float, dur: float, amp: float) -> AudioStreamWAV:
	return _pcm([hz], dur, amp)

func _chord(hzs: Array, dur: float, amp: float) -> AudioStreamWAV:
	return _pcm(hzs, dur, amp)

func _pcm(hzs: Array, dur: float, amp: float) -> AudioStreamWAV:
	var rate := 22050
	var n := maxi(int(dur * rate), 16)
	var bytes := PackedByteArray()
	bytes.resize(n * 2)
	var count := float(hzs.size())
	for i in n:
		var t := float(i) / float(rate)
		var env := exp(-t * 14.0) * (1.0 - float(i) / float(n))
		var s := 0.0
		for h in hzs:
			s += sin(TAU * float(h) * t)
		s = clampf(s / count * env * amp, -1.0, 1.0)
		var v := int(s * 32767.0)
		bytes[i * 2] = v & 255
		bytes[i * 2 + 1] = (v >> 8) & 255
	var stream := AudioStreamWAV.new()
	stream.format = AudioStreamWAV.FORMAT_16_BITS
	stream.mix_rate = rate
	stream.stereo = false
	stream.data = bytes
	return stream
