## Wave 3 (home review t282): optional background music for the room. OFF by default: Godot does
## not take Android audio focus, so music only plays after the user turns it on (flag `bgm`, stored
## by Kotlin). Day and night loops, ducked under Asa's voice, paused when the app is paused.
## No tracks are bundled until the user approves candidates; with no files the toggle stays hidden.
class_name HomeBgm
extends Node

const TRACKS := {"day": "res://audio/bgm/day.ogg", "night": "res://audio/bgm/night.ogg"}
const BASE_DB := -16.0
const DUCK_DB := -30.0
const FADE_DB_S := 30.0

var main
var sfx: HomeSfx
var enabled := false          # user toggle (default off)
var sound_on := true          # host soundEnabled
var paused := false
var track := ""
var tracks := TRACKS.duplicate()   # tests point this at scratch files
var player: AudioStreamPlayer
var ducked := false

func _ready() -> void:
	player = AudioStreamPlayer.new()
	player.name = "Bgm"
	player.volume_db = -60.0
	add_child(player)

func _exit_tree() -> void:
	if player != null:
		player.stop()
		player.stream = null

func available() -> bool:
	for k in tracks:
		if ResourceLoader.exists(str(tracks[k])):
			return true
	return false

func want_track() -> String:
	var night := false
	if main != null and main.room_ambient != null and "lighting" in main.room_ambient:
		night = str(main.room_ambient.lighting).to_upper() == "NIGHT"
	else:
		var h := int(HomeClock.time_dict().get("hour", 12))
		night = h >= 19 or h < 6
	var k := "night" if night else "day"
	if not ResourceLoader.exists(str(tracks.get(k, ""))):
		k = "day" if k == "night" else "night"
	return k if ResourceLoader.exists(str(tracks.get(k, ""))) else ""

func should_play() -> bool:
	return enabled and sound_on and not paused and available()

func set_enabled(on: bool) -> void:
	enabled = on
	_refresh()

func set_sound(on: bool) -> void:
	sound_on = on
	_refresh()

func set_paused(p: bool) -> void:
	paused = p
	_refresh()

func _refresh() -> void:
	if not should_play():
		if player.playing:
			player.stop()
		track = ""
		return
	var k := want_track()
	if k == "" :
		return
	if k != track or not player.playing:
		var st = load(str(tracks[k]))
		if st == null:
			return
		if "loop" in st:
			st.loop = true
		player.stream = st
		player.volume_db = -40.0
		player.play()
		track = k

func _process(delta: float) -> void:
	if player == null or not player.playing:
		return
	ducked = sfx != null and sfx._voice != null and sfx._voice.playing
	var target := DUCK_DB if ducked else BASE_DB
	player.volume_db = move_toward(player.volume_db, target, FADE_DB_S * delta)
