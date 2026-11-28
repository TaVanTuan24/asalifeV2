## Wires AsaCharacter into AsaHomeMain: taps, asa.command, scene load/patch, lifecycle, reduced
## motion, edit mode, idle behaviour, schedule-driven routine, tap-to-talk, and the contract
## events event.asa_state (<= 2 Hz) and event.interaction. Installed by one line in main.gd (AsaController.install(self)).
class_name AsaController
extends Node

const STATE_MIN_INTERVAL := 0.5      # event.asa_state throttle (contract: <= 2 Hz)
const IDLE_DELAY := Vector2(6.0, 14.0)
const IDLE_DELAY_WATCHED := Vector2(3.0, 7.0)   # wave 1: livelier while the player is looking
const WATCH_WINDOW := 30.0                      # seconds after the last touch that count as "watched"
const WANDER_RADIUS := 4

var main                              # AsaHomeMain (duck-typed for tests)
var room
var asa: AsaCharacter
var paused := false
var edit_mode := false
var reduced_motion := false
var idle_enabled := true
var routine_enabled := true           # follow the app schedule (sleep / read / sit) when set
var schedule_slot := ""               # FloatingAsaSlot wire name; empty = no routine
var clock_hour := -1
var care_done := 0                        # wave 2: care moments Asa played (tests)
var locale := "vi"
var speech: AsaSpeech = null
var emote: AsaEmote = null
var wish_open := false                # an open Asa wish (presence) shows "!" while she idles
var _pending_notice := ""             # new item placed during edit mode; noticed on exit
var last_line_id := ""                # AsaLines id of the last spoken line (voice hook / tests)
var block_left_s := -1.0              # A1: seconds left in the current schedule block (-1 = unknown)
var _block_slot := ""
var blocks_celebrated := 0
var bond_level := 1                   # P1 friendship level from presence (unlocks hobby lines, pet-name greeting)
var rng := RandomNumberGenerator.new()
var clock := 0.0                      # simulation seconds (stops while paused)

var _swallow_tap := false
var _greeted := false
var _last_state_t := -INF
var _state_pending := false
var _state_extra := {}
var _idle_t := 0.0
var _idle_next := 8.0
var _last_sent := {}
var _user_override_t := 0.0
var _last_vp := Vector2.ZERO
var _highlighted := ""
var watch_t := 999.0                  # seconds since the player last touched the room
var mini_actions := 0                 # wave 1 idle mini-actions done (tests)
var taps := 0

static func install(p_main) -> AsaController:
	var c := AsaController.new()
	c.name = "AsaController"
	c.main = p_main
	p_main.room.asa_layer.add_child(c)
	c.attach()
	return c

func attach(sprites: AsaSpriteSet = null) -> void:
	room = main.room
	process_priority = -10            # move Asa before AsaRoom._process re-sorts depth
	if sprites == null:
		sprites = AsaSpriteSet.load_descriptor()
	# round E TECH: strips load on a worker thread in the app (tests stay synchronous)
	if sprites != null:
		sprites.threaded = OS.has_feature("android")
	asa = AsaCharacter.new()
	asa.setup(room, sprites)
	if sprites != null and sprites.ok:
		sprites.pin_outfit(asa.outfit)
		sprites.prefetch_pinned()
	rng.seed = 0x5A5A
	_idle_next = rng.randf_range(IDLE_DELAY.x, IDLE_DELAY.y)
	reduced_motion = bool(main.reduced_motion)
	asa.set_reduced_motion(reduced_motion)
	asa.state_changed.connect(_on_state_changed)
	asa.interaction.connect(_on_interaction)
	asa.walk_planned.connect(_on_walk_planned)
	room.tile_tapped.connect(_on_tile_tapped)
	room.placement_tapped.connect(_on_placement_tapped)
	room.pointer_pressed.connect(func(_t, vp):
		_last_vp = vp
		watch_t = 0.0)
	room.layout_changed.connect(_on_layout_changed)
	room.scene_loaded.connect(_on_scene_loaded)
	speech = AsaSpeech.new()
	speech.name = "AsaSpeech"
	add_child(speech)
	emote = AsaEmote.new()
	emote.name = "AsaEmote"
	add_child(emote)
	emote.asa = asa
	emote.speech = speech
	emote.reduced_motion = reduced_motion
	main.asa_command.connect(handle_command)
	main.lifecycle_changed.connect(_on_lifecycle)
	main.host_hello.connect(_on_hello)
	main.edit_mode_changed.connect(_on_edit_mode)

## Debug path overlay (previews / debug builds only; never on by default).
func show_path_debug(on: bool) -> void:
	var n: Node = room.asa_layer.get_node_or_null("AsaPathDebug")
	if on and n == null:
		n = AsaPathDebug.new()
		n.name = "AsaPathDebug"
		(n as AsaPathDebug).asa = asa
		room.asa_layer.add_child(n)
	elif not on and n != null:
		n.queue_free()

func _process(delta: float) -> void:
	# round E: collect threaded strip loads, then redraw with the new strip
	if asa != null and asa.sprites != null and asa.sprites.pending_count() > 0:
		if asa.sprites.poll() > 0:
			asa._frame_key = ""
			asa.queue_redraw()
	tick_long_press(delta)
	tick(delta)

func tick(delta: float) -> void:
	if paused or asa == null:
		return
	clock += delta
	watch_t += delta
	asa.tick(delta)
	_tick_walk()
	if away:
		_flush_state()
		return
	_tick_block(delta)
	_tick_routine(delta)
	_tick_tea(delta)
	_tick_p6(delta)
	_tick_idle(delta)
	_flush_state()
	if emote != null:
		var amb := "" if edit_mode else AsaEmote.ambient_for(asa.sheet_state(), wish_open and asa.mode == AsaCharacter.Mode.IDLE)
		if asa.act_kind != "":   # review round O P1 1: the act's looping emote (singing: notes)
			amb = {"sing": "note", "hang": "sparkle", "wrap": "heart", "bloom": "sparkle", "show": "sparkle"}.get(asa.act_kind, "sparkle")
		if amb == "" and not edit_mode and asa.mode == AsaCharacter.Mode.IDLE and main != null and main.room_hud != null and main.room_hud.gift_waiting:
			amb = "gift"   # wave 1: a clear gift icon over her head while today's box waits
		emote.set_ambient(amb)
	if main != null and main.room_ambient != null:
		main.room_ambient.set_sleeping(asa.sheet_state() == "sleep")

# ---------------------------------------------------------------- input

func _on_placement_tapped(placement_id: String, _tile: Vector2i, vp := Vector2.ZERO) -> void:
	if vp != Vector2.ZERO:
		_last_vp = vp
	if edit_mode or paused:
		return
	if _r2_tap(_last_vp):
		_swallow_tap = true
		return
	# Tapping the furniture Asa is already using still toggles her off it (contract).
	# A hit on Asa otherwise is a speech bubble, not a new walk.
	var posing_here := asa.mode == AsaCharacter.Mode.POSE and asa.interaction_placement() == placement_id
	if _asa_hit(_last_vp) and not posing_here:
		_on_asa_tapped()
		_swallow_tap = true
		return
	_idle_t = 0.0
	_user_override_t = USER_OVERRIDE
	if asa.interact(placement_id):
		_swallow_tap = true   # AsaRoom emits tile_tapped right after placement_tapped
		return
	var furn = room.placement_nodes().filter(func(n): return n is FurnitureNode and str(n.placement_id) == placement_id)
	var fid := str(furn[0].furniture_id) if not furn.is_empty() else ""
	if main != null and main.room_life != null and fid != "":
		var res: Dictionary = main.room_life.tap_placement(furn[0]) if main.room_life.has_method("tap_placement") else {}
		var line: String = str(res.get("text", "")) if not res.is_empty() else main.room_life.tap(fid, clock_hour)
		if line != "":
			if main.room_hud != null:
				main.room_hud.toast(line)
			if main.home_sfx != null:
				main.home_sfx.play("toggle" if bool(res.get("toggled", false)) else "click")
				last_line_id = str(res.get("id", ""))
				main.home_sfx.play_voice(last_line_id)
			if fid.begins_with("table_coffee") or fid.begins_with("coffee_machine"):
				go_have_tea(placement_id)
			elif fid.begins_with("plant_"):
				go_water(placement_id, false)
			elif fid.begins_with("teddy_bear"):
				go_teddy(placement_id, false)
			elif fid.begins_with("kitchen_stove") or fid.begins_with("kitchen_cabinet"):
				go_cook(placement_id, false)
			if emote != null and bool(res.get("on", false)):
				emote.pop("note" if fid.begins_with("radio") else "sparkle")
			_swallow_tap = true

func _on_tile_tapped(t: Vector2i, vp: Vector2) -> void:
	_last_vp = vp
	if _swallow_tap:
		_swallow_tap = false
		return
	if edit_mode or paused:
		return
	if _r2_tap(vp):
		return
	if _asa_hit(vp):
		_on_asa_tapped()
		return
	_idle_t = 0.0
	_user_override_t = USER_OVERRIDE
	asa.walk_to(t)

## Review r2: the guest's sparkle gift and petting the guest win over walking (Asa still wins
## over the guest when both are under the finger).
func _r2_tap(vp: Vector2) -> bool:
	if main == null or vp == Vector2.ZERO:
		return false
	if main.get("room_r2") != null and main.room_r2.gift_hits(vp):
		return main.room_r2.open_gift()
	if main.get("room_guests") != null and main.room_guests.hits(vp) and not _asa_hit(vp):
		return main.pet_guest()
	# review r4: an away trace (paw prints, feather) is tappable
	if main.get("room_traces") != null and main.get("room_r2") != null and not _asa_hit(vp):
		var g: String = main.room_traces.away_trace_at(vp)
		if g != "":
			return main.room_r2.tap_trace(g)
	return false

## asa.command {command: WALK_TO|INTERACT|IDLE|SET_OUTFIT, target?, placementId?, outfit?}
func handle_command(p: Dictionary) -> void:
	_idle_t = 0.0
	var cmd := str(p.get("command", ""))
	if cmd in ["WALK_TO", "INTERACT", "IDLE"]:
		_user_override_t = USER_OVERRIDE
	match cmd:
		"WALK_TO":
			asa.walk_to(Iso.parse_grid(p.get("target"), asa.tile))
		"INTERACT":
			var pid := str(p.get("placementId", ""))
			if not asa.interact(pid):
				_send("event.interaction", {"placementId": pid, "kind": "", "phase": "CANCELLED", "reason": "not_interactive"})
		"IDLE":
			asa.stop()
		"SET_OUTFIT":
			var was := asa.outfit
			asa.set_outfit(str(p.get("outfit", "")))
			if was == "PAJAMA" and asa.outfit != "PAJAMA":
				_pending_stretch = 0.4   # P6/P7: out of pajamas (into default or office), a morning stretch
			apply_ambient(p)
			_queue_state({})
		"SET_AMBIENT":
			apply_ambient(p)
			_queue_state({})
		_:
			_send("engine.error", {"code": "invalid_command", "detail": str(p.get("command", ""))})

# ---------------------------------------------------------------- scene

func _on_scene_loaded(_house: String, _rev: int) -> void:
	asa.pathfinder.set_from_room(room)
	var a: Dictionary = main.state.asa
	asa.set_outfit(str(a.get("outfit", "DEFAULT")))
	var t := Vector2i(-1, -1)
	if str(a.get("roomId", "")) == room.room_id and a.has("pos"):
		t = Iso.parse_grid(a["pos"])
	elif not room.door_tiles().is_empty():
		t = room.door_tiles()[0]           # Asa enters the active room through its first door
	else:
		t = room.size / 2
	asa.place_at(t, str(a.get("facing", "S")))
	_idle_t = 0.0
	_user_override_t = 0.0
	if a.has("scheduleSlot") or a.has("clockHour"):
		apply_ambient(a)
	_queue_state({})
	_try_routine(true)
	call_deferred("maybe_greet")

func _on_layout_changed() -> void:
	asa.on_layout_changed()

func _on_lifecycle(s: String) -> void:
	match s:
		"PAUSED":
			paused = true
		"RESUMED":
			paused = false
			_idle_t = 0.0

func _on_hello(p: Dictionary) -> void:
	reduced_motion = bool(p.get("reducedMotion", false))
	asa.set_reduced_motion(reduced_motion)
	if emote != null:
		emote.reduced_motion = reduced_motion
	locale = str(p.get("locale", "vi"))
	if main != null and main.room_ambient != null:
		main.room_ambient.reduced_motion = reduced_motion
	if main != null and main.room_surround != null:
		main.room_surround.set_reduced_motion(reduced_motion)
	apply_ambient(p)

func _on_edit_mode(p: Dictionary) -> void:
	edit_mode = bool(p.get("enabled", false))
	_idle_t = 0.0
	if edit_mode:
		_user_override_t = 0.0
		end_teddy()
		end_cook()
		_act_goal = Vector2i(-1, -1)
		_clear_highlight()
		if speech != null:
			speech.clear()
		if emote != null:
			emote.clear()
	elif _pending_notice != "":
		var pid := _pending_notice
		_pending_notice = ""
		var n = room.placement_node(pid) if room != null else null
		if n != null:
			call_deferred("notice_new_item", n)

# ---------------------------------------------------------------- idle behaviour

## Every 6–14 s of uninterrupted IDLE: wander to a reachable tile within 4 steps (60 %) or look
## around (40 %). Off with reduced motion, in edit mode, while paused, posing or walking.
func _tick_idle(delta: float) -> void:
	if busy_loop():
		_idle_t = 0.0
		return
	if not idle_enabled or reduced_motion or edit_mode or asa.mode != AsaCharacter.Mode.IDLE:
		_idle_t = 0.0
		return
	_idle_t += delta
	if _idle_t < _idle_next:
		return
	_idle_t = 0.0
	var watched := is_watched()
	_idle_next = rng.randf_range(IDLE_DELAY_WATCHED.x, IDLE_DELAY_WATCHED.y) if watched else rng.randf_range(IDLE_DELAY.x, IDLE_DELAY.y)
	if _tea_cool <= 0.0 and schedule_slot in TEA_SLOTS and can_tea() and rng.randf() < TEA_CHANCE:
		if go_have_tea() or (schedule_slot != "" and sip_tea()):
			return
	if _water_cool <= 0.0 and is_morning() and asa.has_own_clip("water", "S") and rng.randf() < WATER_CHANCE:
		if go_water("", true, false):   # review r3: her own idle watering is not the user's task
			return
	if _cook_cool <= 0.0 and is_meal_time() and schedule_slot == "" and asa.has_own_clip("cook", "S") and rng.randf() < COOK_CHANCE:
		if go_cook():
			return
	if _teddy_cool <= 0.0 and schedule_slot in TEDDY_SLOTS and asa.has_own_clip("teddy", "S") and rng.randf() < TEDDY_CHANCE:
		if go_teddy():
			return
	if rng.randf() < 0.6:
		var reach := asa.pathfinder.reachable_from(asa.tile)
		var options: Array[Vector2i] = []
		for c in reach:
			if reach[c] >= 2 and reach[c] <= WANDER_RADIUS:
				options.append(c)
		options.sort()
		if not options.is_empty():
			asa.walk_to(options[rng.randi_range(0, options.size() - 1)])
			return
	if watched and mini_action(rng.randi_range(0, 4)):
		return
	asa._set_facing(AsaFacing.rotate(asa.facing, 1 if rng.randf() < 0.5 else -1))

func is_watched() -> bool:
	return watch_t < WATCH_WINDOW

## Wave 1 idle mini-actions by code (approved clips only): look at you with a head tilt, a little
## hop with a note, a thinking bubble, a wave, or a sparkle. Returns false when nothing fit.
func mini_action(kind: int) -> bool:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE or reduced_motion:
		return false
	var done := false
	match kind:
		0:
			face_player()
			done = asa.tilt(1.0 if rng.randf() < 0.5 else -1.0)
		1:
			done = asa.hop()
			if done and emote != null:
				emote.pop("note")
		2:
			if emote != null:
				emote.pop("think")
				done = true
		3:
			face_player()
			done = asa.play_oneshot("wave")
		_:
			if emote != null:
				emote.pop("sparkle")
				done = true
	if done:
		mini_actions += 1
	return done

## Turn to the camera (S or E, whichever is closer to her current facing).
func face_player() -> void:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE:
		return
	asa._set_facing("E" if asa.facing in ["E", "N"] else "S")


# ---------------------------------------------------------------- Phase 2 walk (C4 + R4)

## Kotlin says Asa is out for a walk (the first AsaLife task of the day). She walks to the door and
## disappears with the existing walk clip; when Kotlin says she is back she steps in from the door.
var away := false
var walk_phase := ""                  # "", leaving, out, returning
var walks_out := 0
var walks_back := 0

func door_tile() -> Vector2i:
	var doors: Array = room.door_tiles() if room != null else []
	if not doors.is_empty():
		return doors[0]
	return Vector2i(0, 0)

func go_out(instant := false) -> void:
	if away or asa == null:
		return
	away = true
	walks_out += 1
	_tea_goal = Vector2i(-1, -1)
	_act_goal = Vector2i(-1, -1)
	end_teddy()
	end_cook()
	if speech != null:
		speech.clear()
	if emote != null:
		emote.clear()
	if instant or reduced_motion or edit_mode:
		asa.walk_to(asa.tile)   # ends any pose
		asa.visible = false
		walk_phase = "out"
		return
	say_pool("walk_out")
	asa.walk_to(door_tile())
	walk_phase = "leaving"

func come_back(instant := false) -> void:
	if not away or asa == null:
		return
	away = false
	walks_back += 1
	var d := door_tile()
	asa.walk_to(asa.tile)
	asa.place_at(d, "S")
	asa.visible = true
	_greeted = true   # the souvenir moment replaces the greeting
	_user_override_t = USER_OVERRIDE   # the schedule routine waits until the souvenir moment is over
	if instant or reduced_motion:
		walk_phase = ""
		return
	var inside := Vector2i(clampi(d.x + 2, 0, room.size.x - 1), clampi(d.y, 0, room.size.y - 1)) if room != null else d
	asa.walk_to(inside)
	walk_phase = "returning"

func _tick_walk() -> void:
	match walk_phase:
		"leaving":
			if asa.mode != AsaCharacter.Mode.WALK:
				asa.visible = false
				walk_phase = "out"
		"returning":
			if asa.mode != AsaCharacter.Mode.WALK:
				walk_phase = ""
				asa.play_oneshot("wave") or asa.play_oneshot("react")
				if emote != null:
					emote.pop("heart")

# ---------------------------------------------------------------- P6 tea (approved t277u)

## Every outfit (default P6; pajama / office P7, 18:11 +07), 10 f @ 8 fps one-shot, E/S/W/N, no mirror. At idle in a free / break slot
## Asa walks next to a tea prop and sips; without a prop she sips where she stands during a break.
## Tapping a tea table sends her there too.
const TEA_PROPS := ["table_coffee", "coffee_machine", "table_round", "table_cloth"]
const TEA_SLOTS := ["", "REST_DAY", "EVENING", "MEAL_EAT", "HEALTH"]
const TEA_COOLDOWN := 45.0
const TEA_CHANCE := 0.35
var tea_count := 0
var _tea_cool := 15.0
var _tea_goal := Vector2i(-1, -1)
var _tea_prop := ""
var tea_arrivals := 0   # tests: round H UX 3 Asa reached the tea table
var _tea_wait := 0.0

func can_tea() -> bool:
	if asa == null or asa.sprites == null or not asa.sprites.ok:
		return false
	var clips: Dictionary = asa.sprites.outfits.get(asa.sprites.outfit_key(asa.outfit), {})
	return clips.has(asa.sprites.clip_key("tea", asa.facing))

func tea_props() -> Array:
	if room == null:
		return []
	return room.placement_nodes().filter(func(n):
		if not (n is FurnitureNode):
			return false
		var fid := str(n.furniture_id)
		for p in TEA_PROPS:
			if fid.begins_with(p):
				return true
		return false)

## Review round P GAME P3: the true centre of a tile rect (Rect2i.get_center() rounds down to a
## tile corner: a 1x1 plant straight S of her read as "W", so she watered facing away from it).
static func rect_mid(r: Rect2i) -> Vector2:
	return Vector2(r.position) + Vector2(r.size) * 0.5

func _face_node(node) -> void:
	if node == null or asa == null:
		return
	var d: Vector2 = rect_mid(node.tile_rect) - (Vector2(asa.tile) + Vector2(0.5, 0.5))
	if d.length() > 0.1:
		asa._set_facing(AsaFacing.from_vector(d, asa.facing))

## Sip in place (facing [node] when given). Returns false when not possible right now.
func sip_tea(node = null) -> bool:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE or edit_mode or paused:
		return false
	_face_node(node)
	if not can_tea() or not asa.play_oneshot("tea", 0.3):
		return false
	tea_count += 1
	if main != null and main.get("room_traces") != null:
		main.room_traces.on_tea(node)   # G4: a cup stays on the table
	_tea_cool = TEA_COOLDOWN
	_idle_t = 0.0
	if emote != null:
		emote.pop("heart")
	if rng.randf() < 0.4:
		say_pool("tap_tea")
	return true

## Walk next to the nearest reachable tea prop ([placement_id] forces one) and sip there.
func go_have_tea(placement_id := "", force := false) -> bool:
	if asa == null or (not force and (asa.mode != AsaCharacter.Mode.IDLE or not can_tea())) or (force and asa.mode == AsaCharacter.Mode.POSE):
		return false
	var props := tea_props()
	if placement_id != "":
		props = props.filter(func(n): return str(n.placement_id) == placement_id)
	if props.is_empty():
		return false
	var reach := asa.pathfinder.reachable_from(asa.tile)
	var best := Vector2i(-1, -1)
	var best_node = null
	var best_d := 1 << 30
	for n in props:
		var r: Rect2i = n.tile_rect
		for x in range(r.position.x - 1, r.end.x + 1):
			for y in range(r.position.y - 1, r.end.y + 1):
				var c := Vector2i(x, y)
				if r.has_point(c) or (x != r.position.x - 1 and x != r.end.x and y != r.position.y - 1 and y != r.end.y):
					continue
				if (x == r.position.x - 1 or x == r.end.x) and (y == r.position.y - 1 or y == r.end.y):
					continue   # no diagonal corners: she should stand beside it
				if reach.has(c) and int(reach[c]) < best_d:
					best_d = int(reach[c])
					best = c
					best_node = n
	if best_node == null:
		return false
	_tea_prop = str(best_node.placement_id)
	if best == asa.tile:
		return sip_tea(best_node)
	_tea_goal = best
	_tea_wait = 0.25
	asa.walk_to(best)
	return true

func _tick_tea(delta: float) -> void:
	_tea_cool -= delta
	if _tea_goal.x < 0 or asa == null:
		return
	_tea_wait -= delta
	if asa.mode == AsaCharacter.Mode.WALK or _tea_wait > 0.0:
		return
	var goal := _tea_goal
	_tea_goal = Vector2i(-1, -1)
	if asa.mode == AsaCharacter.Mode.IDLE and asa.tile == goal:
		var tn = room.placement_node(_tea_prop) if room != null else null
		if not sip_tea(tn):
			_face_node(tn)   # round H UX 3: at the table for the pour, facing it
		tea_arrivals += 1

# ---------------------------------------------------------------- P6 stretch / water / teddy (approved t278u)

## Every outfit has its own strips (default P6; pajama / office P7, 18:11 +07). An outfit without a
## strip would keep the old behaviour (wave at block end, a line on a plant / teddy tap).
## stretch: 10 f @ 8 fps one-shot (end of a work / health block, after waking, out of pajamas).
## water:   10 f @ 8 fps one-shot beside a plant (morning idle, tap a plant, a new plant).
## teddy:   6 f @ 5 fps loop, floor sit hugging the teddy in free time (beside the teddy prop,
##          which is hidden while she holds it; else on a rug or a quiet floor tile).
const WATER_CHANCE := 0.4
const WATER_COOLDOWN := 60.0
const TEDDY_SLOTS := ["", "REST_DAY", "EVENING", "HEALTH"]
const TEDDY_CHANCE := 0.25
const TEDDY_COOLDOWN := 90.0
const TEDDY_TIME := Vector2(18.0, 30.0)
var stretch_count := 0
var water_count := 0
var teddy_count := 0
var teddy_on := false
var teddy_hidden := ""                 # placement id of the teddy prop she picked up
var _teddy_t := 0.0
var _teddy_cool := 30.0
var _water_cool := 10.0
var _pending_stretch := -1.0
var _pending_water := ""
var _pending_water_t := 0.0
var _act_goal := Vector2i(-1, -1)
var _act_kind := ""
var _act_prop := ""
var _act_face := ""
var _act_speak := true
var _act_user := true        # review r3: who started this act (idle watering does not count)
var idle_waters := 0         # tests
var _act_wait := 0.0

func is_morning() -> bool:
	return clock_hour >= 5 and clock_hour < 11 and schedule_slot not in ["SLEEP", "NIGHT", "REST_NIGHT", "WORK"]

func stretch() -> bool:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE or edit_mode or paused or busy_loop():
		return false
	if not asa.has_own_clip("stretch") or not asa.play_oneshot("stretch", 0.3):
		return false
	stretch_count += 1
	_idle_t = 0.0
	if emote != null:
		emote.pop("sparkle")
	return true

func plant_props() -> Array:
	if room == null:
		return []
	return room.placement_nodes().filter(func(n): return n is FurnitureNode and str(n.furniture_id).begins_with("plant_") and n.layer != "WALL")

func teddy_props() -> Array:
	if room == null:
		return []
	return room.placement_nodes().filter(func(n): return n is FurnitureNode and str(n.furniture_id).begins_with("teddy_bear") and n.visible)

## Nearest reachable tile beside (not diagonal to) one of [props]. {} when none.
func _beside(props: Array, placement_id := "") -> Dictionary:
	if placement_id != "":
		props = props.filter(func(n): return str(n.placement_id) == placement_id)
	if props.is_empty() or asa == null:
		return {}
	var reach := asa.pathfinder.reachable_from(asa.tile)
	var best := {}
	var best_d := 1 << 30
	for n in props:
		var r: Rect2i = n.tile_rect
		for x in range(r.position.x - 1, r.end.x + 1):
			for y in range(r.position.y - 1, r.end.y + 1):
				var c := Vector2i(x, y)
				var side_x := x == r.position.x - 1 or x == r.end.x
				var side_y := y == r.position.y - 1 or y == r.end.y
				if r.has_point(c) or side_x == side_y:
					continue   # inside, or a diagonal corner
				if reach.has(c) and int(reach[c]) < best_d:
					best_d = int(reach[c])
					best = {"tile": c, "node": n}
	return best

## Water the plant (facing [node]). speak=false when the tap already showed a plant line.
## Review r3: [by_user] = a user-routed path (tap a plant, "Làm ngay"); only that counts the task.
func water_plant(node = null, speak := true, by_user := true) -> bool:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE or edit_mode or paused or busy_loop():
		return false
	if _act_face != "" and _act_kind == "water":
		asa._set_facing(_act_face)
	else:
		_face_node(node)
	if not asa.has_own_clip("water") or not asa.play_oneshot("water", 0.3):
		return false
	water_count += 1
	_water_cool = WATER_COOLDOWN
	if by_user and main != null and main.get("home_life") != null:
		main.home_life.event("water")   # wave 2: counts for today's "water a plant" task
	if not by_user:
		idle_waters += 1
	_idle_t = 0.0
	if emote != null:
		emote.pop("sparkle")
	if speak and rng.randf() < 0.5:
		say_pool("tap_plant")
	return true

func go_water(placement_id := "", speak := true, by_user := true) -> bool:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE or not asa.has_own_clip("water", "S") or busy_loop():
		return false
	var b := _beside(plant_props(), placement_id)
	if b.is_empty():
		return false
	_act_user = by_user
	# review round Q GAME P3: face the plant (open_1905_side was watering in S, back to the pot)
	var d: Vector2 = rect_mid(b["node"].tile_rect) - (Vector2(b["tile"]) + Vector2(0.5, 0.5))
	var face := AsaFacing.from_vector(d, "S") if d.length() > 0.1 else "S"
	return _go_act("water", b["tile"], str(b["node"].placement_id), face, speak)

## Floor tiles in front of [c] on screen (+x, +y, +x+y) must be free so no furniture is drawn over
## her knees and she never sorts behind something she visually sits in front of. Rugs and other
## walkable floor items are decals under every entity, so they are fine (and preferred).
func _front_clear(c: Vector2i, ignore: Rect2i = Rect2i()) -> bool:
	if room == null:
		return false
	for d in [Vector2i(1, 0), Vector2i(0, 1), Vector2i(1, 1)]:
		var t: Vector2i = c + d
		if ignore.has_point(t):
			continue
		if room.in_bounds(t) and not room.is_walkable(t):
			return false
	return true

func _on_rug(c: Vector2i) -> bool:
	if room == null:
		return false
	for n in room.placement_nodes():
		if n is FurnitureNode and str(n.furniture_id).begins_with("rug_") and n.tile_rect.has_point(c):
			return true
	return false

## Where she sits with the teddy: {tile, facing, prop}. Beside the teddy prop when there is one
## (front tiles may include the prop: it is hidden while she holds it), else a rug tile, else a
## quiet floor tile away from the door. Faces S or E (the views that read best on the floor).
func teddy_spot(placement_id := "") -> Dictionary:
	if room == null or asa == null:
		return {}
	var reach := asa.pathfinder.reachable_from(asa.tile)
	var doors: Array = room.door_tiles()
	var props := teddy_props()
	if placement_id != "":
		props = props.filter(func(n): return str(n.placement_id) == placement_id)
	var best := {}
	var best_s := INF
	for c in reach:
		if doors.has(c):
			continue
		var prop = null
		var score := float(reach[c]) * 0.15
		var ignore := Rect2i()
		if not props.is_empty():
			var near := false
			for n in props:
				var r: Rect2i = n.tile_rect
				var gx := maxi(maxi(r.position.x - c.x, c.x - (r.end.x - 1)), 0)
				var gy := maxi(maxi(r.position.y - c.y, c.y - (r.end.y - 1)), 0)
				if gx + gy == 1:
					near = true
					prop = n
					ignore = r
					break
			if not near:
				score += 10.0
		if not _front_clear(c, ignore):
			continue
		if not _on_rug(c):
			score += 2.0
		if score < best_s:
			best_s = score
			var f := "S"
			if prop != null:
				var d: Vector2 = rect_mid(prop.tile_rect) - (Vector2(c) + Vector2(0.5, 0.5))
				f = "E" if d.x > absf(d.y) * 0.5 and d.x > 0.0 else "S"
			best = {"tile": c, "facing": f, "prop": str(prop.placement_id) if prop != null else ""}
	return best

func go_teddy(placement_id := "", speak := true) -> bool:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE or busy_loop() or edit_mode or paused:
		return false
	if not asa.has_own_clip("teddy", "S"):
		return false
	var spot := teddy_spot(placement_id)
	if spot.is_empty():
		return false
	_act_face = str(spot["facing"])
	return _go_act("teddy", spot["tile"], str(spot["prop"]), _act_face, speak)

func start_teddy(prop_id := "", f := "S", speak := true) -> bool:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE or busy_loop() or edit_mode or paused:
		return false
	asa._set_facing(f)
	if not asa.has_own_clip("teddy") or not asa.play_oneshot("teddy", 0.0):
		return false
	teddy_on = true
	teddy_count += 1
	_teddy_t = rng.randf_range(TEDDY_TIME.x, TEDDY_TIME.y)
	_teddy_cool = TEDDY_COOLDOWN
	_idle_t = 0.0
	_user_override_t = maxf(_user_override_t, _teddy_t)   # the schedule routine lets her sit a while
	if prop_id != "" and room != null:
		var n = room.placement_node(prop_id)
		if n != null:
			n.visible = false    # she is holding it now
			teddy_hidden = prop_id
	if emote != null:
		emote.pop("heart")
	if speak:
		say_pool("tap_teddy")
	_queue_state({})
	return true

func end_teddy() -> void:
	if teddy_hidden != "" and room != null:
		var n = room.placement_node(teddy_hidden)
		if n != null:
			n.visible = true
	teddy_hidden = ""
	if not teddy_on:
		return
	teddy_on = false
	if asa != null and asa.oneshot_state() == "teddy":
		asa.clear_oneshot()
	_queue_state({})

func _go_act(kind: String, tile: Vector2i, prop: String, f: String, speak: bool) -> bool:
	_act_kind = kind
	_act_prop = prop
	_act_face = f
	_act_speak = speak
	if tile == asa.tile:
		_do_act()
		return true
	_act_goal = tile
	_act_wait = 0.25
	asa.walk_to(tile)
	return true

func _do_act() -> void:
	var node = room.placement_node(_act_prop) if room != null and _act_prop != "" else null
	match _act_kind:
		"water":
			water_plant(node, _act_speak, _act_user)
			_act_user = true
		"teddy":
			start_teddy(_act_prop, _act_face if _act_face != "" else "S", _act_speak)
		"cook":
			start_cook(_act_prop, _act_speak)

func _tick_p6(delta: float) -> void:
	_water_cool -= delta
	_tick_cook(delta)
	if not teddy_on:
		_teddy_cool -= delta
	if teddy_on:
		if asa.oneshot_state() != "teddy" or asa.mode != AsaCharacter.Mode.IDLE:
			end_teddy()          # interrupted (walk, routine, outfit change, relocation)
		else:
			_teddy_t -= delta
			# round E UX: the hug pose stays held with the teddy while the hug moment is open
			if main != null and main.get("room_r2") != null and main.room_r2 != null and main.room_r2.micro_kind == "teddy":
				_teddy_t = maxf(_teddy_t, 1.5)
			if _teddy_t <= 0.0:
				end_teddy()
				stretch()        # getting up from the floor
	if _pending_stretch >= 0.0:
		_pending_stretch -= delta
		if _pending_stretch < 0.0:
			if asa.mode == AsaCharacter.Mode.WALK:
				_pending_stretch = 0.1   # still stepping off the bed / chair
			else:
				stretch()
	if _pending_water != "":
		_pending_water_t -= delta
		if _pending_water_t <= 0.0:
			var pid := _pending_water
			_pending_water = ""
			go_water(pid, false)
	if _act_goal.x < 0:
		return
	_act_wait -= delta
	if asa.mode == AsaCharacter.Mode.WALK or _act_wait > 0.0:
		return
	var goal := _act_goal
	_act_goal = Vector2i(-1, -1)
	if asa.mode == AsaCharacter.Mode.IDLE and asa.tile == goal:
		_do_act()

# ---------------------------------------------------------------- P6 cook (approved t280u 14:08 +07)

## Every outfit (default P6; pajama / office P7), 12 f @ 8 fps loop (frying an egg; no stove in the sprite).
## Where: the free tile in front of a stove (front = E at rotation 0, turning clockwise), else in
## front of a kitchen cabinet (counter). The tile must be walkable, reachable and not a door.
## When: the MEAL_EAT schedule slot (once per slot, then she sits to eat as before), free time at
## meal hours (11-13 h, 17-19 h; 35 % on an idle beat, 3 min cooldown), or a tap on the stove.
## How long: 16-24 s, then the loop ends on its own. Pajama / office keep the old behaviour.
const COOK_PROPS := ["kitchen_stove", "kitchen_cabinet"]
const COOK_FRONT0 := "E"
const COOK_CHANCE := 0.35
const COOK_COOLDOWN := 180.0
const COOK_TIME := Vector2(16.0, 24.0)
var cook_on := false
var cook_count := 0
var cook_prop := ""
var _cook_t := 0.0
var _cook_cool := 20.0
var _meal_cooked := false

func busy_loop() -> bool:
	return teddy_on or cook_on or (asa != null and asa.act_kind != "")   # round O: the finish act holds

func is_meal_time() -> bool:
	return (clock_hour >= 11 and clock_hour < 13) or (clock_hour >= 17 and clock_hour < 19)

func cook_props() -> Array:
	if room == null:
		return []
	var out: Array = []
	for pref in COOK_PROPS:   # stoves first, then counters
		for n in room.placement_nodes():
			if n is FurnitureNode and n.layer != "WALL" and str(n.furniture_id).begins_with(pref):
				out.append(n)
	return out

## Side of the prop she works at (stove door / counter front).
static func cook_front(node) -> String:
	return AsaSpots.rotate_facing(COOK_FRONT0, int(node.placement.get("rotation", 0)))

## {tile, facing, prop} for the first prop whose front tile is free and reachable. {} when none.
func cook_spot(placement_id := "") -> Dictionary:
	if room == null or asa == null:
		return {}
	var reach := asa.pathfinder.reachable_from(asa.tile)
	var doors: Array = room.door_tiles()
	for n in cook_props():
		if placement_id != "" and str(n.placement_id) != placement_id:
			continue
		var front := cook_front(n)
		var r: Rect2i = n.tile_rect
		var v := AsaFacing.vec(front)
		var c := Vector2i(r.position.x + (r.size.x if v.x > 0 else (-1 if v.x < 0 else 0)), r.position.y + (r.size.y if v.y > 0 else (-1 if v.y < 0 else 0)))
		if not room.in_bounds(c) or not room.is_walkable(c) or doors.has(c) or not reach.has(c):
			continue
		return {"tile": c, "facing": AsaFacing.opposite(front), "prop": str(n.placement_id)}
	return {}

func go_cook(placement_id := "", speak := true) -> bool:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE or busy_loop() or edit_mode or paused:
		return false
	if not asa.has_own_clip("cook", "S"):
		return false
	var spot := cook_spot(placement_id)
	if spot.is_empty():
		return false
	return _go_act("cook", spot["tile"], str(spot["prop"]), str(spot["facing"]), speak)

func start_cook(prop_id := "", speak := true) -> bool:
	if asa == null or asa.mode != AsaCharacter.Mode.IDLE or busy_loop() or edit_mode or paused:
		return false
	var node = room.placement_node(prop_id) if room != null and prop_id != "" else null
	if node != null:
		asa._set_facing(AsaFacing.opposite(cook_front(node)))
	if not asa.has_own_clip("cook") or not asa.play_oneshot("cook", 0.0):
		return false
	cook_on = true
	cook_count += 1
	cook_prop = prop_id
	_cook_t = rng.randf_range(COOK_TIME.x, COOK_TIME.y)
	_cook_cool = COOK_COOLDOWN
	_idle_t = 0.0
	_user_override_t = maxf(_user_override_t, _cook_t)
	if speak:
		say_pool("cook")
	_queue_state({})
	return true

func end_cook() -> void:
	if not cook_on:
		return
	cook_on = false
	cook_prop = ""
	if asa != null and asa.oneshot_state() == "cook":
		asa.clear_oneshot()
	if schedule_slot == "MEAL_EAT":
		_meal_cooked = true
		_user_override_t = 0.0   # the routine takes her to a seat to eat
	_queue_state({})

func _tick_cook(delta: float) -> void:
	if not cook_on:
		_cook_cool -= delta
		return
	if asa.oneshot_state() != "cook" or asa.mode != AsaCharacter.Mode.IDLE:
		end_cook()           # interrupted (walk, tap elsewhere, outfit change, relocation)
		return
	_cook_t -= delta
	if _cook_t <= 0.0:
		end_cook()
		if emote != null:
			emote.pop("heart")

# ---------------------------------------------------------------- schedule routine + speech

const USER_OVERRIDE := 20.0
const LINES_VI := {
	"SLEEP": ["Ngủ ngon…", "Đừng đánh thức mình nha…"],
	"SIT": ["Mình ngồi nghỉ một chút.", "Ghế này êm thật."],
	"READ": ["Cuốn này hay nè.", "Mình đọc thêm một chút nhé."],
	"WALK": ["Mình đang đi đây!", "Chờ mình một tí nha."],
	"NIGHT": ["Buồn ngủ quá…", "Mình muốn lên giường rồi."],
	"WAKE": ["Chào buổi sáng!", "Mình mới thức dậy."],
	"WORK": ["Mình đang trong giờ làm việc.", "Lát nữa mình nghỉ nha."],
	"MEAL_EAT": ["Đến giờ ăn rồi.", "Mình đói quá!"],
	"MEAL_NAP": ["Ăn xong mình tranh thủ ngủ một chút."],
	"EVENING": ["Buổi tối rồi, mình thư giãn chút.", "Một buổi tối yên tĩnh quá."],
	"REST_DAY": ["Hôm nay mình được nghỉ.", "Mình ngồi đọc sách chút nhé."],
	"REST_NIGHT": ["Đêm nay mình nghỉ sớm.", "Mình đi ngủ đây."],
	"HEALTH": ["Mình đang chăm sóc sức khoẻ.", "Mình nghỉ ngơi một tẹo."],
	"IDLE": ["Chào bạn!", "Có gì không?", "Mình ở đây nè."],
	"GREET": ["Chào bạn, mình ở nhà nè!", "Về nhà vui quá, cảm ơn bạn đã ghé."],
	"GREET_NIGHT": ["Buổi tối rồi, mình sắp nghỉ nha.", "Chào bạn, tối nay ở nhà với mình nha."],
}
const LINES_EN := {
	"SLEEP": ["Night night…", "Don't wake me, okay?"],
	"SIT": ["Just sitting for a bit.", "This seat is comfy."],
	"READ": ["This one is good.", "I'll read a little more."],
	"WALK": ["On my way!", "Wait for me."],
	"NIGHT": ["So sleepy…", "I want to go to bed."],
	"WAKE": ["Good morning!", "I just woke up."],
	"WORK": ["I'm in work hours.", "I'll rest later."],
	"MEAL_EAT": ["It's meal time.", "I'm hungry!"],
	"MEAL_NAP": ["A short nap after eating."],
	"EVENING": ["Evening already — time to unwind.", "Such a quiet evening."],
	"REST_DAY": ["It's a rest day.", "I'll read for a bit."],
	"REST_NIGHT": ["I'll turn in early tonight.", "Going to sleep now."],
	"HEALTH": ["Taking care of myself.", "A little rest."],
	"IDLE": ["Hi there!", "Need something?", "I'm right here."],
	"GREET": ["Hi, I'm home!", "Nice to see you back."],
	"GREET_NIGHT": ["Evening already — I'm winding down.", "Stay in with me tonight?"],
}

func apply_ambient(p: Dictionary) -> void:
	HomeClock.set_from_host(p)
	if p.has("scheduleSlot") or p.has("slot"):
		schedule_slot = str(p.get("scheduleSlot", p.get("slot", ""))).to_upper()
	if p.has("clockHour"):
		clock_hour = int(p["clockHour"])
	if p.has("scheduleMinutesLeft"):
		block_left_s = maxf(-1.0, float(p["scheduleMinutesLeft"]) * 60.0)
		_block_slot = schedule_slot
	elif _block_slot != schedule_slot:
		block_left_s = -1.0
	var lighting := str(p.get("lighting", "")).to_upper()
	if lighting == "" and clock_hour >= 0:
		lighting = RoomAmbient.lighting_of(clock_hour)
	if lighting != "" and main != null and main.room_ambient != null:
		main.room_ambient.set_lighting(lighting, asa != null and asa.sheet_state() == "sleep")
	if main != null and main.room_surround != null:
		main.room_surround.sync()
	if main != null and main.room_life != null:
		var loc: String = locale if locale != "" else str(main.hello.get("locale", "vi") if main.hello else "vi")
		main.room_life.set_ambient(lighting if lighting != "" else (main.room_ambient.lighting if main.room_ambient else "DAY"), clock_hour, reduced_motion, loc)
	_try_routine(true)

## A1: whole minutes left in the current block (rounded up), -1 when Kotlin did not say.
func block_minutes_left() -> int:
	if block_left_s <= 0.0:
		return -1
	return int(ceil(block_left_s / 60.0))

func _tick_block(delta: float) -> void:
	if block_left_s <= 0.0:
		return
	block_left_s -= delta
	if block_left_s > 0.0:
		return
	block_left_s = -1.0
	if _block_slot in ["WORK", "HEALTH"]:
		celebrate_block()

## End of a work / health block: Asa waves, sparkles and cheers (no new pose needed).
func celebrate_block() -> void:
	blocks_celebrated += 1
	var stretched := false
	if asa != null and not edit_mode and asa.has_own_clip("stretch", "S"):
		# P6/P7: "Vươn vai chút nào" with the approved stretch (every outfit has its own strip)
		end_teddy()
		end_cook()
		if asa.mode == AsaCharacter.Mode.POSE:
			asa.stop()
			_pending_stretch = 0.25
			stretched = true
		else:
			stretched = stretch()
	if asa != null and not edit_mode and not stretched:
		asa.play_oneshot("wave") or asa.play_oneshot("react")
	if emote != null:
		emote.pop("sparkle")
	if not edit_mode:
		if stretched:
			say_line("block_done", "block_done_1")
		else:
			say_pool("block_done")

func set_schedule(slot: String, hour: int = -1) -> void:
	if slot.to_upper() != schedule_slot:
		_meal_cooked = false
		if cook_on and slot.to_upper() != "MEAL_EAT":
			end_cook()
	schedule_slot = slot.to_upper()
	if hour >= 0:
		clock_hour = hour
	_try_routine(true)

func _asa_hit(vp: Vector2) -> bool:
	return asa != null and not away and vp != Vector2.ZERO and asa.hits(vp)

## Wave 1 tap juice: squash, a little heart burst, a pop and a light haptic (Kotlin vibrates).
func tap_juice() -> void:
	taps += 1
	if asa != null:
		asa.squash()
	if main != null:
		if main.room_juice != null and main.room_juice.has_method("hearts") and asa != null:
			main.room_juice.hearts(asa.get_global_transform_with_canvas() * asa.head_point())
		if main.home_sfx != null:
			main.home_sfx.play("pop")
		if main.home_sfx == null or main.home_sfx.enabled:
			_send("event.ui", {"action": "HAPTIC", "kind": "tap"})

func _on_asa_tapped() -> void:
	if long_fired:
		long_fired = false   # the release of a long-press is not a tap
		return
	_idle_t = 0.0
	_user_override_t = USER_OVERRIDE
	watch_t = 0.0
	face_player()
	tap_juice()
	if cook_on:
		# she keeps cooking; a heart and a cooking line instead of stopping
		if emote != null:
			emote.pop("heart")
		say_pool("cook")
		_send("event.interaction", {"kind": "TALK", "phase": "STARTED", "placementId": ""})
		return
	if teddy_on:
		# she keeps hugging the teddy; a heart and the teddy line instead of getting up
		if emote != null:
			emote.pop("heart")
		say_pool("tap_teddy")
		_send("event.interaction", {"kind": "TALK", "phase": "STARTED", "placementId": ""})
		return
	if asa != null:
		asa.play_oneshot("react") or asa.play_oneshot("wave")
	if emote != null:
		emote.pop("heart")
	# A5: the first tap of the day asks how you feel (local, skippable, no score)
	if speech != null and main != null and main.room_companion != null and main.room_companion.offer_mood():
		voice_only("mood_ask")   # wave 1: the question is in her in-room bubble, no second bubble
		_send("event.interaction", {"kind": "TALK", "phase": "STARTED", "placementId": ""})
		return
	if speech != null:
		var r := rng.randf()
		if bond_level >= 2 and r < 0.25:
			say_pool("hobby")
		elif r < 0.7:
			say_pool(context_pool())   # wave 2: hour / weekday / outfit / weather lines
		else:
			speech.say(_speech_line(), asa)
			if main != null and main.home_sfx != null:
				main.home_sfx.play("speech", 10)
	_send("event.interaction", {"kind": "TALK", "phase": "STARTED", "placementId": ""})
	# round F GAME (less checklist): a tap is a reaction and a line; the care menu opens from a
	# long-press on Asa or the dock. The second tap of a session shows that hint once.
	session_taps += 1
	if session_taps == 2 and main != null and main.room_hud != null and not care_hint_shown:
		care_hint_shown = true
		main.room_hud.toast("Nhấn giữ Asa (hoặc nút Chăm sóc) để chăm sóc nha" if not locale.begins_with("en") else "Long-press Asa (or Care) to take care of her", 2.6)

# ---------------------------------------------------------------- round G: the shy reaction (art p8_v3)
## A compliment, a guest's first name, the end of a hug or a new bond level make Asa shy:
## the shy one-shot (react with reduced motion), a blush-pink heart and, when asked, a line.
var shy_reasons: Array = []        # tests: why she was shy, in order
func react_shy(reason: String, pool := "", fmt: Array = []) -> String:
	shy_reasons.append(reason)
	var how := ""
	if asa != null:
		how = asa.play_shy()
	if emote != null:
		emote.pop("heart")
	if pool != "" and speech != null:
		say_pool(pool, fmt)
	return how

## Round G: "Khen Asa" in the care menu (engine-only: no cooldown, no coins).
var compliments := 0
func compliment() -> String:
	compliments += 1
	_idle_t = 0.0
	_user_override_t = USER_OVERRIDE
	face_player()
	return react_shy("compliment", "complimented")

# ---------------------------------------------------------------- round F: long-press -> care menu
const LONG_PRESS_S := 0.5
var session_taps := 0
var care_hint_shown := false
var long_presses := 0
var long_fired := false
var _lp_t := -1.0
var _lp_pos := Vector2.ZERO

func _input(ev: InputEvent) -> void:
	if edit_mode or paused or away or asa == null:
		return
	if ev is InputEventScreenTouch or (ev is InputEventMouseButton and ev.button_index == MOUSE_BUTTON_LEFT):
		if ev.pressed:
			if (not (ev is InputEventScreenTouch) or ev.index == 0) and _asa_hit(ev.position):
				_lp_t = 0.0
				_lp_pos = ev.position
				long_fired = false
		else:
			_lp_t = -1.0
	elif (ev is InputEventScreenDrag or ev is InputEventMouseMotion) and _lp_t >= 0.0:
		if ev.position.distance_to(_lp_pos) > ScreenLayout.dp(14.0):
			_lp_t = -1.0

func tick_long_press(delta: float) -> void:
	if _lp_t < 0.0:
		return
	_lp_t += delta
	if _lp_t >= LONG_PRESS_S:
		_lp_t = -1.0
		long_press_asa()

func long_press_asa() -> bool:
	long_fired = true
	long_presses += 1
	face_player()
	if asa != null:
		asa.squash()
	if main != null and main.home_sfx != null and (main.home_sfx.enabled):
		_send("event.ui", {"action": "HAPTIC", "kind": "tap"})
	if main != null and main.has_method("open_care_menu"):
		return main.open_care_menu(true)
	return false

func maybe_greet() -> void:
	if _greeted or edit_mode or paused or speech == null or asa == null or away:
		return
	if main != null and main.room_hud != null and main.room_hud.tip_panel != null and main.room_hud.tip_panel.visible:
		return
	_greeted = true
	if asa != null:
		asa.play_oneshot("wave") or asa.play_oneshot("react")
	# round E memory: Kotlin's arrival callback (yesterday's mood, the last thing bought, the last
	# guest, the last story, days away, a remembered preference) is the greeting, once a day.
	# Round F: the callback outranks the seasonal event line and the season pools.
	var cb := callback_line()
	if cb != "":
		callback_said = cb
		greet_kind = "callback"
		speech.say(cb, asa)
		if main != null and main.home_sfx != null:
			main.home_sfx.play("speech")
		return
	# round F: a seasonal event (Tết, rainy season, Christmas) line
	var ev_line := event_line()
	if ev_line != "":
		greet_kind = "event"
		speech.say(ev_line, asa)
		if main != null and main.home_sfx != null:
			main.home_sfx.play("speech")
		return
	# review r4: an unlocked season line pool really gets used when you come home
	var has_season: bool = main != null and main.get("home_life") != null and main.home_life != null and not main.home_life.season_pools().is_empty()
	var sl := season_line() if has_season and rng.randf() < 0.4 else ""
	if sl != "":
		greet_kind = "season"
		speech.say(sl, asa)
		if main != null and main.home_sfx != null:
			main.home_sfx.play("speech")
		return
	greet_kind = "plain"
	if bond_level >= 5:
		say_pool("greet_close")
		return
	# G5: the garden's in-game rain (no real weather source on device) gets a rain line
	if main != null and main.room_life != null and main.room_life.raining() and schedule_slot not in ["SLEEP"]:
		say_pool("rain")
		return
	# A6: morning / evening greetings come from the voiced AsaLines pools
	if clock_hour >= 5 and clock_hour < 11 and schedule_slot not in ["SLEEP"]:
		say_pool("morning")
		return
	if clock_hour >= 17 and clock_hour < 22 and schedule_slot not in ["SLEEP", "REST_NIGHT"]:
		say_pool("evening")
		return
	speech.say(_greet_line(), asa)
	if main != null and main.home_sfx != null:
		main.home_sfx.play("speech")

var callback_said := ""
var greet_kind := ""

## Round F: a line from today's seasonal event (life.event.lines), no repeats until all were said.
func event_line() -> String:
	if main == null or main.get("home_life") == null or main.home_life == null:
		return ""
	var ev = main.home_life.life.get("event", {})
	if typeof(ev) != TYPE_DICTIONARY or ev.is_empty():
		return ""
	var opts: Array = ev.get("linesEn" if locale.begins_with("en") else "lines", [])
	if opts.is_empty():
		return ""
	return AsaLines.pick_text("event:" + str(ev.get("id", "")), opts, rng)

## Round E: today's callback text from life.callback ("" when none, English, or already said today).
func callback_line() -> String:
	if locale.begins_with("en") or main == null or main.get("home_life") == null or main.home_life == null:
		return ""
	var c = main.home_life.life.get("callback", {})
	if typeof(c) != TYPE_DICTIONARY:
		return ""
	var t := str(c.get("text", ""))
	if t == "" or (main.room_hud != null and main.room_hud.flag("cb_" + HomeClock.date_string())):
		return ""
	if main.room_hud != null and main.room_hud.has_method("set_flag"):
		main.room_hud.set_flag("cb_" + HomeClock.date_string(), true)
	return t

func context_pool() -> String:
	var raining: bool = main != null and main.room_life != null and main.room_life.raining()
	var wd := int(HomeClock.date_dict().get("weekday", 1))   # Godot: 0 = Sunday
	var iso := 7 if wd == 0 else wd
	var h := clock_hour if clock_hour >= 0 else int(HomeClock.time_dict().get("hour", 12))
	return AsaLinesCtx.context_pool(h, iso, asa.outfit if asa != null else "DEFAULT", raining, rng)

# ---------------------------------------------------------------- wave 2 care menu

## What the care action needs in this room right now ("" = can do it, else a reason key).
func care_block(kind: String) -> String:
	if asa == null or edit_mode or paused or away:
		return "busy"
	match kind:
		"tea":
			return "" if can_tea() else "missing"
		"cook":
			return "" if not cook_props().is_empty() else "missing"
		"teddy":
			return "" if not teddy_props().is_empty() or teddy_spot().size() > 0 else "missing"
		"read":
			return "" if _first_kind("READ") != "" else "missing"
		"sit":
			return "" if not seat_candidates().is_empty() else "missing"
	return "missing"

## Plays an accepted care moment with the approved poses. Returns true when Asa started it.
func do_care(kind: String) -> bool:
	if asa == null:
		return false
	_user_override_t = USER_OVERRIDE
	_idle_t = 0.0
	if asa.mode == AsaCharacter.Mode.POSE:
		if cook_on:
			end_cook()
		elif teddy_on:
			end_teddy()
		else:
			asa.stop()
	var ok := false
	match kind:
		"tea":
			ok = go_have_tea("", true) or sip_tea()   # round H UX 3: she walks to the tea table
			if emote != null:
				emote.pop("tea")
		"cook":
			ok = go_cook("", false)
		"teddy":
			ok = go_teddy("", false)
		"read":
			var pid := _first_kind("READ")
			ok = pid != "" and asa.interact(pid)
			if emote != null:
				emote.pop("book")
		"sit":
			for seat in seat_candidates():
				if asa.interact(seat, false):
					ok = true
					break
			if emote != null:
				emote.pop("heart")
	if ok:
		care_done += 1
		say_pool("care_" + kind)
	return ok

## Review r4: a line from the season pools Kotlin unlocked (life.seasonPools), no repeats until
## each was said ("" when none is unlocked).
func season_line() -> String:
	if main == null or main.get("home_life") == null or main.home_life == null:
		return ""
	var en := locale.begins_with("en")
	var opts: Array = []
	for p in main.home_life.season_pools():
		if typeof(p) == TYPE_DICTIONARY:
			opts.append_array(p.get("linesEn" if en else "lines", []))
	if opts.is_empty():
		return ""
	return AsaLines.pick_text("season" + locale, opts, rng)

func _greet_line() -> String:
	var table: Dictionary = LINES_EN if locale.begins_with("en") else LINES_VI
	var night := schedule_slot in ["SLEEP", "REST_NIGHT"] or (clock_hour >= 20 or (clock_hour >= 0 and clock_hour < 6))
	var key := "GREET_NIGHT" if night else "GREET"
	var opts: Array = table.get(key, table.get("IDLE", ["Chào bạn!"]))
	if opts.is_empty():
		return "Chào bạn!" if not locale.begins_with("en") else "Hi there!"
	return AsaLines.pick_text(key + locale, opts, rng)

func _speech_line() -> String:
	var table: Dictionary = LINES_EN if locale.begins_with("en") else LINES_VI
	var keys: Array = []
	var st := asa.sheet_state() if asa != null else "idle"
	if st in ["sleep", "sit", "read", "work"]:
		keys.append(st.to_upper())
	elif asa != null and asa.mode == AsaCharacter.Mode.WALK:
		keys.append("WALK")
	if schedule_slot != "":
		keys.append(schedule_slot)
	keys.append("IDLE")
	for k in keys:
		if table.has(k) and not (table[k] as Array).is_empty():
			var opts: Array = table[k]
			return AsaLines.pick_text(str(k) + locale, opts, rng)
	return "Chào bạn!" if not locale.begins_with("en") else "Hi there!"

func _tick_routine(delta: float) -> void:
	if _user_override_t > 0.0:
		_user_override_t = maxf(0.0, _user_override_t - delta)
	_try_routine(false)

func _try_routine(force: bool) -> void:
	if not routine_enabled or edit_mode or paused or asa == null or schedule_slot == "":
		return
	if asa.act_kind != "":
		return   # review round O P1 1: no routine pulls her out of the finish act
	if _user_override_t > 0.0 and not force:
		return
	# force=true is used on schedule changes: still honour a live user override
	if _user_override_t > 0.0:
		return
	var want := _desired_activity()
	if want == "COOK":
		if not cook_on and not (_act_kind == "cook" and _act_goal.x >= 0):
			if asa.mode == AsaCharacter.Mode.POSE:
				asa.stop()
			if asa.mode == AsaCharacter.Mode.IDLE:
				go_cook()
		return
	if want == "WAKE":
		if asa.mode == AsaCharacter.Mode.POSE and asa.sheet_state() == "sleep":
			asa.stop()
			_pending_stretch = 0.4   # P6: a stretch after waking (only if the outfit has one)
		return
	if want == "":
		return
	if _already_doing(want):
		return
	if want == "SIT":
		# leisure / meal sit: best seat first (dining chair, sofa, armchair; desk chair last and
		# never as desk work), falling back to the next one when a seat is unreachable
		for seat in seat_candidates():
			if asa.interact(seat, false):
				return
		return
	var pid := _pick_placement(want)
	if pid != "":
		asa.interact(pid)

func _desired_activity() -> String:
	match schedule_slot:
		"NIGHT", "REST_NIGHT", "SLEEP":
			return "SLEEP"
		"MEAL_NAP":
			return "SLEEP" if _first_kind("SLEEP") != "" else "SIT"
		"WAKE":
			return "WAKE"
		"EVENING", "REST_DAY", "HEALTH":
			if _first_kind("READ") != "":
				return "READ"
			return "SIT" if _first_kind("SIT") != "" else ""
		"WORK":
			if _first_work_desk_chair() != "":
				return "WORK"
			return "SIT_DESK" if _first_desk_chair() != "" else ""
		"MEAL_EAT":
			if not _meal_cooked and asa != null and asa.has_own_clip("cook", "S") and not cook_spot().is_empty():
				return "COOK"     # P6: she fries an egg first, then sits down to eat
			return "SIT" if _first_kind("SIT") != "" else ""
		_:
			return ""

func _already_doing(want: String) -> bool:
	var pid := asa.interaction_placement()
	if want == "WORK":
		var chair := _first_work_desk_chair()
		return chair != "" and pid == chair and (asa.sheet_state() == "work" or asa.mode == AsaCharacter.Mode.WALK)
	if want == "SIT_DESK":
		var desk := _first_desk_chair()
		return desk != "" and pid == desk and (asa.sheet_state() == "sit" or asa.mode == AsaCharacter.Mode.WALK)
	if pid == "":
		return false
	if asa.sheet_state() == want.to_lower():
		return true
	if asa.mode == AsaCharacter.Mode.WALK:
		return str(asa._ix.get("kind", "")) == want
	return false

const DINING_TABLES := ["table_round", "table_cloth", "table_dining"]

## SIT seats ranked for a meal / free-time sit: a chair beside a dining table (0), a sofa / armchair /
## bench (1, 0.5 with a coffee table in front), other chairs (2), desk chairs last (3).
## Unreachable seats are skipped by the caller (interact returns false), so order is only a preference.
func seat_candidates() -> Array:
	if room == null:
		return []
	var tables: Array = room.placement_nodes().filter(func(m): return m is FurnitureNode and m.layer == "FLOOR" and DINING_TABLES.any(func(t): return str(m.furniture_id).begins_with(t)))
	var scored: Array = []
	for n in room.placement_nodes():
		if n == null or not (n is FurnitureNode):
			continue
		var spots := AsaSpots.world_spots(n.placement, n.def, n.meta)
		if spots.is_empty() or str(spots[0]["kind"]) != "SIT":
			continue
		var fid := str(n.furniture_id)
		var ft := AsaWork.front_tile_of(n)
		var front_fid := ""
		for m in room.placement_nodes():
			if m != n and m is FurnitureNode and m.layer == "FLOOR" and m.tile_rect.has_point(ft):
				front_fid = str(m.furniture_id)
		var score := 2.0
		if AsaWork.is_desk_chair(fid):
			score = 3.0
		elif fid.begins_with("sofa") or fid.begins_with("armchair") or fid.begins_with("bench"):
			score = 0.5 if front_fid.begins_with("table_coffee") else 1.0
			# C3: among comfy seats she likes the one next to a plant (Asa loves plants)
			if room.placement_nodes().any(func(m): return m is FurnitureNode and str(m.furniture_id).begins_with("plant_") and _near(n.tile_rect, m.tile_rect)):
				score -= 0.25
		elif tables.any(func(tb): return _touches(n.tile_rect, tb.tile_rect)):
			score = 0.0
		scored.append([score, str(n.placement_id)])
	scored.sort_custom(func(a, b): return a[0] < b[0] or (a[0] == b[0] and a[1] < b[1]))
	return scored.map(func(x): return x[1])

## Within one tile of each other (corners count), not overlapping.
static func _near(a: Rect2i, b: Rect2i) -> bool:
	return not a.intersects(b) and a.grow(1).intersects(b)

static func _touches(a: Rect2i, b: Rect2i) -> bool:
	var gx := maxi(maxi(b.position.x - a.end.x, a.position.x - b.end.x), 0)
	var gy := maxi(maxi(b.position.y - a.end.y, a.position.y - b.end.y), 0)
	if gx + gy != 0 or a.intersects(b):
		return false
	var edge_x := b.position.x == a.end.x or a.position.x == b.end.x
	var edge_y := b.position.y == a.end.y or a.position.y == b.end.y
	return not (edge_x and edge_y)   # side by side, not corner to corner

func _pick_placement(want: String) -> String:
	if want == "SIT":
		var seats := seat_candidates()
		return str(seats[0]) if not seats.is_empty() else ""
	if want == "WORK":
		return _first_work_desk_chair()
	if want == "SIT_DESK":
		return _first_desk_chair()
	return _first_kind(want)

func _first_kind(kind: String) -> String:
	if room == null:
		return ""
	for n in room.placement_nodes():
		if n == null:
			continue
		var spots := AsaSpots.world_spots(n.placement, n.def, n.meta)
		if not spots.is_empty() and str(spots[0]["kind"]) == kind:
			return str(n.placement_id)
	return ""

func _first_work_desk_chair() -> String:
	if room == null:
		return ""
	for n in room.placement_nodes():
		if n != null and AsaWork.can_work(room, n):
			return str(n.placement_id)
	return ""

func _first_desk_chair() -> String:
	if room == null:
		return ""
	for n in room.placement_nodes():
		if n == null:
			continue
		var id := str(n.furniture_id)
		if id.begins_with("chair_desk") or id.begins_with("chair_office"):
			var spots := AsaSpots.world_spots(n.placement, n.def, n.meta)
			if not spots.is_empty():
				return str(n.placement_id)
	return ""

func _highlight(pid: String) -> void:
	_clear_highlight()
	var n = room.placement_node(pid) if room != null else null
	if n != null and n.has_method("set_highlight"):
		# review round K UX 8: no green footprint outline outside edit mode, a soft glow instead
		n.set_highlight("glow")
		_highlighted = pid

func _clear_highlight() -> void:
	if _highlighted != "" and room != null:
		var n = room.placement_node(_highlighted)
		if n != null and n.has_method("set_highlight"):
			n.set_highlight("")
	_highlighted = ""

# ---------------------------------------------------------------- events


## A freshly placed item (RoomJuice): Asa turns toward it, pops an emote and says a
## category line. During edit mode the reaction waits until the editor closes.
func notice_new_item(node) -> void:
	if node == null or not is_instance_valid(node) or asa == null:
		return
	if edit_mode:
		_pending_notice = str(node.placement_id)
		return
	if paused:
		return
	if asa.mode != AsaCharacter.Mode.POSE:
		var d: Vector2 = rect_mid(node.tile_rect) - (Vector2(asa.tile) + Vector2(0.5, 0.5))
		if d.length() > 0.1:
			asa._set_facing(AsaFacing.from_vector(d, asa.facing))
		asa.play_oneshot("react") or asa.play_oneshot("wave")
	if emote != null:
		emote.pop("sparkle" if str(node.meta.get("category", "")) in ["DECOR", "LIGHT", "PLANT"] else "heart")
	var cat := str(node.meta.get("category", node.def.get("category", "")))
	var said := say_pool(AsaLines.new_item_pool(cat))
	if str(node.furniture_id).begins_with("plant_") and said == "new_plant_1":
		_pending_water = str(node.placement_id)   # "Mình sẽ tưới mỗi sáng": she waters it right away
		_pending_water_t = 3.0
	_user_override_t = maxf(_user_override_t, 4.0)
	_idle_t = 0.0

## C1 "Asa dùng ngay": after a wish comes true, Asa goes to the newest matching item and uses it
## (sit / read / sleep when it is interactive), otherwise turns to it with a sparkle.
const WISH_CATEGORIES := {"add_plant": ["PLANT"], "add_light": ["LIGHT"], "add_seat": ["SEATING"], "add_decor": ["DECOR", "WALL"],
	"add_rug": ["RUG"], "add_storage": ["STORAGE"], "add_table": ["TABLE"]}

func use_wished_item(wish_id: String) -> String:
	if asa == null or room == null or edit_mode or main == null or main.room_juice == null:
		return ""
	var cats: Array = WISH_CATEGORIES.get(wish_id, [])
	if cats.is_empty():
		return ""
	var ids: Array = main.room_juice.recent_new.duplicate()
	ids.reverse()
	for pid in ids:
		var node = room.placement_node(str(pid))
		if node == null:
			continue
		var cat := str(node.meta.get("category", node.def.get("category", "")))
		var lay := str(node.layer)
		if cat in cats or (lay in cats):
			_user_override_t = USER_OVERRIDE
			if asa.interact(str(pid)):
				return str(pid)
			var d: Vector2 = rect_mid(node.tile_rect) - (Vector2(asa.tile) + Vector2(0.5, 0.5))
			if d.length() > 0.1 and asa.mode != AsaCharacter.Mode.POSE:
				asa._set_facing(AsaFacing.from_vector(d, asa.facing))
			if emote != null:
				emote.pop("sparkle")
			return str(pid)
	return ""

## Speak a line from an AsaLines pool (speech bubble + optional Ami voice clip). Returns the id.
func say_pool(pool_name: String, fmt: Array = []) -> String:
	var line := AsaLines.say(pool_name, locale.begins_with("en"), rng)
	if line.is_empty():
		line = AsaLinesCtx.say(pool_name, locale.begins_with("en"), rng)   # wave 2 context lines
	if line.is_empty() or speech == null:
		return ""
	var text := str(line["text"])
	if not fmt.is_empty() and "%" in text:
		text = text % fmt
	speech.say(text, asa)
	last_line_id = str(line["id"])
	if main != null and main.home_sfx != null:
		if not main.home_sfx.play_voice(last_line_id):
			main.home_sfx.play("speech")
	return last_line_id

## Plays a pool line's voice clip (or the speech blip) without a speech bubble. Returns the id.
func voice_only(pool_name: String) -> String:
	var line := AsaLines.say(pool_name, locale.begins_with("en"), rng)
	if line.is_empty():
		line = AsaLinesCtx.say(pool_name, locale.begins_with("en"), rng)
	if line.is_empty():
		return ""
	last_line_id = str(line["id"])
	if main != null and main.home_sfx != null:
		if not main.home_sfx.play_voice(last_line_id):
			main.home_sfx.play("speech")
	return last_line_id

## Speak one specific line [id] of [pool_name] (falls back to a random line of the pool).
func say_line(pool_name: String, id: String) -> String:
	for row in AsaLines.pool(pool_name):
		if str(row[0]) == id and speech != null:
			speech.say(AsaLines.text(row, locale.begins_with("en")), asa)
			last_line_id = id
			if main != null and main.home_sfx != null:
				if not main.home_sfx.play_voice(id):
					main.home_sfx.play("speech")
			return id
	return say_pool(pool_name)

func _on_state_changed(_anim: String, _facing: String, _tile: Vector2i) -> void:
	_queue_state({})

func _on_walk_planned(requested: Vector2i, goal: Vector2i, reachable: bool) -> void:
	if not reachable:
		# additive optional fields on event.asa_state (contract §2: unknown fields are ignored)
		_queue_state({"reachable": false, "target": {"x": requested.x, "y": requested.y},
			"goal": {"x": goal.x, "y": goal.y}})

func _on_interaction(pid: String, kind: String, phase: String, reason: String) -> void:
	var p := {"placementId": pid, "kind": kind, "phase": phase}
	if reason != "":
		p["reason"] = reason   # additive optional field
	_send("event.interaction", p)
	if phase == "STARTED":
		_highlight(pid)
		if main != null and main.has_method("_refresh_presence"):
			main._refresh_presence()
	elif phase in ["FINISHED", "CANCELLED"]:
		_clear_highlight()
		# review round M P1 3: the project line ends with Asa's work interaction
		var rj = main.get("room_round_j") if main != null else null
		if rj != null and rj.has_method("on_interaction"):
			rj.on_interaction(pid, phase)
	_queue_state({})

func _queue_state(extra: Dictionary) -> void:
	_state_pending = true
	_state_extra.merge(extra, true)
	_flush_state()

func _flush_state() -> void:
	if not _state_pending or paused or room == null or room.room_id == "":
		return
	if clock - _last_state_t < STATE_MIN_INTERVAL - 1e-6:
		return
	var p := state_payload()
	p.merge(_state_extra, true)
	_state_pending = false
	_state_extra = {}
	if p == _last_sent:
		return
	_last_state_t = clock
	_last_sent = p
	_send("event.asa_state", p)
	if main != null and main.has_method("_refresh_presence"):
		main._refresh_presence()

func state_payload() -> Dictionary:
	return {"roomId": room.room_id, "pos": {"x": asa.tile.x, "y": asa.tile.y}, "facing": asa.facing, "anim": asa.anim}

func _send(type: String, payload: Dictionary) -> void:
	if main != null and main.has_method("send_event"):
		main.send_event(type, payload)
