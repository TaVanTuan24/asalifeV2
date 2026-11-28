## Tiny procedural UI sounds + a short haptic. No audio files to ship.
## Honours host.hello.soundEnabled (default true).
class_name HomeSfx
extends Node

var enabled := true
var haptic_enabled := true
var _player: AudioStreamPlayer
var _streams := {}
var _voice: AudioStreamPlayer
var last_voice := ""
var voice_locale_ok := true   # clips are Vietnamese (Ami); English UI stays on the speech blip
var voice_plays := 0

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
	_streams["pop"] = _chord([698.46, 1046.5], 0.10, 0.30)
	_streams["sparkle"] = _chord([1318.5, 1568.0, 2093.0], 0.24, 0.16)
	_streams["toggle"] = _pluck(587.33, 0.07, 0.26)
	_streams["gift"] = _chord([523.25, 659.25, 783.99, 1046.5], 0.42, 0.26)
	# review round P GAME P2: the project finale jingle (C-E-G-C up, then the chord)
	_streams["finale"] = _jingle([523.25, 659.25, 783.99, 1046.5], 0.11, 0.55, 0.30)
	_voice = AudioStreamPlayer.new()
	_voice.name = "Voice"
	add_child(_voice)

## Review r3 (exit leaks): stop and drop the players' streams so no AudioStreamWAV playback
## outlives the tree when the engine process exits mid-sound.
func _exit_tree() -> void:
	for pl in [_player, _voice]:
		if pl != null:
			pl.stop()
			pl.stream = null
	_streams.clear()

func set_enabled(on: bool) -> void:
	enabled = on
	if not on and _player != null and _player.playing:
		_player.stop()
	if not on and _voice != null and _voice.playing:
		_voice.stop()

func set_locale(loc: String) -> void:
	voice_locale_ok = not loc.begins_with("en")

var played: Array = []   # tests: the kinds asked for (last 32)
func play(kind: String, buzz_ms := 0) -> void:
	played.append(kind)
	if played.size() > 32:
		played.pop_front()
	if not enabled:
		return
	if _streams.has(kind) and _player != null:
		_player.stream = _streams[kind]
		_player.play()
	if buzz_ms > 0:
		haptic(buzz_ms)

## Pre-rendered offline Ami voice clip for an AsaLines id (res://voice/<id>.ogg). Returns false
## when sound is off or the clip is not shipped yet (callers then play the speech blip).
func play_voice(line_id: String) -> bool:
	if not enabled or not voice_locale_ok or line_id == "" or not AsaLines.has_voice(line_id):
		return false
	var st = load(AsaLines.voice_path(line_id))
	if st == null or _voice == null:
		return false
	_voice.stream = st
	_voice.play()
	last_voice = line_id
	voice_plays += 1
	return true

func haptic(ms: int = 14) -> void:
	if not enabled or not haptic_enabled or ms <= 0:
		return
	Input.vibrate_handheld(ms)

func _pluck(hz: float, dur: float, amp: float) -> AudioStreamWAV:
	return _pcm([hz], dur, amp)

func _chord(hzs: Array, dur: float, amp: float) -> AudioStreamWAV:
	return _pcm(hzs, dur, amp)

## A rising arpeggio (one note per [step] s) that ends on all notes held for [hold] s.
func _jingle(hzs: Array, step: float, hold: float, amp: float) -> AudioStreamWAV:
	var rate := 22050
	var total := step * hzs.size() + hold
	var n := int(total * rate)
	var bytes := PackedByteArray()
	bytes.resize(n * 2)
	for i in n:
		var t := float(i) / float(rate)
		var s := 0.0
		for k in hzs.size():
			var t0 := step * k
			if t < t0:
				continue
			var tt := t - t0
			s += sin(TAU * float(hzs[k]) * tt) * exp(-tt * 5.0)
		s = clampf(s / 2.0 * amp * (1.0 - float(i) / float(n)), -1.0, 1.0)
		var v := int(s * 32767.0)
		bytes[i * 2] = v & 255
		bytes[i * 2 + 1] = (v >> 8) & 255
	var stream := AudioStreamWAV.new()
	stream.format = AudioStreamWAV.FORMAT_16_BITS
	stream.mix_rate = rate
	stream.stereo = false
	stream.data = bytes
	return stream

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
