## Wires AsaCharacter into AsaHomeMain: taps, asa.command, scene load/patch, lifecycle, reduced
## motion, edit mode, idle behaviour, and the contract events event.asa_state (<= 2 Hz) and
## event.interaction. Installed by one line in main.gd (AsaController.install(self)).
class_name AsaController
extends Node

const STATE_MIN_INTERVAL := 0.5      # event.asa_state throttle (contract: <= 2 Hz)
const IDLE_DELAY := Vector2(6.0, 14.0)
const WANDER_RADIUS := 4

var main                              # AsaHomeMain (duck-typed for tests)
var room
var asa: AsaCharacter
var paused := false
var edit_mode := false
var reduced_motion := false
var idle_enabled := true
var rng := RandomNumberGenerator.new()
var clock := 0.0                      # simulation seconds (stops while paused)

var _swallow_tap := false
var _last_state_t := -INF
var _state_pending := false
var _state_extra := {}
var _idle_t := 0.0
var _idle_next := 8.0
var _last_sent := {}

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
	asa = AsaCharacter.new()
	asa.setup(room, sprites)
	rng.seed = 0x5A5A
	_idle_next = rng.randf_range(IDLE_DELAY.x, IDLE_DELAY.y)
	reduced_motion = bool(main.reduced_motion)
	asa.set_reduced_motion(reduced_motion)
	asa.state_changed.connect(_on_state_changed)
	asa.interaction.connect(_on_interaction)
	asa.walk_planned.connect(_on_walk_planned)
	room.tile_tapped.connect(_on_tile_tapped)
	room.placement_tapped.connect(_on_placement_tapped)
	room.layout_changed.connect(_on_layout_changed)
	room.scene_loaded.connect(_on_scene_loaded)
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
	tick(delta)

func tick(delta: float) -> void:
	if paused or asa == null:
		return
	clock += delta
	asa.tick(delta)
	_tick_idle(delta)
	_flush_state()

# ---------------------------------------------------------------- input

func _on_placement_tapped(placement_id: String, _tile: Vector2i) -> void:
	if edit_mode or paused:
		return
	_idle_t = 0.0
	if asa.interact(placement_id):
		_swallow_tap = true   # AsaRoom emits tile_tapped right after placement_tapped

func _on_tile_tapped(t: Vector2i, _vp: Vector2) -> void:
	if _swallow_tap:
		_swallow_tap = false
		return
	if edit_mode or paused:
		return
	_idle_t = 0.0
	asa.walk_to(t)

## asa.command {command: WALK_TO|INTERACT|IDLE|SET_OUTFIT, target?, placementId?, outfit?}
func handle_command(p: Dictionary) -> void:
	_idle_t = 0.0
	match str(p.get("command", "")):
		"WALK_TO":
			asa.walk_to(Iso.parse_grid(p.get("target"), asa.tile))
		"INTERACT":
			var pid := str(p.get("placementId", ""))
			if not asa.interact(pid):
				_send("event.interaction", {"placementId": pid, "kind": "", "phase": "CANCELLED", "reason": "not_interactive"})
		"IDLE":
			asa.stop()
		"SET_OUTFIT":
			asa.set_outfit(str(p.get("outfit", "")))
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
	_queue_state({})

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

func _on_edit_mode(p: Dictionary) -> void:
	edit_mode = bool(p.get("enabled", false))
	_idle_t = 0.0

# ---------------------------------------------------------------- idle behaviour

## Every 6–14 s of uninterrupted IDLE: wander to a reachable tile within 4 steps (60 %) or look
## around (40 %). Off with reduced motion, in edit mode, while paused, posing or walking.
func _tick_idle(delta: float) -> void:
	if not idle_enabled or reduced_motion or edit_mode or asa.mode != AsaCharacter.Mode.IDLE:
		_idle_t = 0.0
		return
	_idle_t += delta
	if _idle_t < _idle_next:
		return
	_idle_t = 0.0
	_idle_next = rng.randf_range(IDLE_DELAY.x, IDLE_DELAY.y)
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
	asa._set_facing(AsaFacing.rotate(asa.facing, 1 if rng.randf() < 0.5 else -1))

# ---------------------------------------------------------------- events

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

func state_payload() -> Dictionary:
	return {"roomId": room.room_id, "pos": {"x": asa.tile.x, "y": asa.tile.y}, "facing": asa.facing, "anim": asa.anim}

func _send(type: String, payload: Dictionary) -> void:
	if main != null and main.has_method("send_event"):
		main.send_event(type, payload)
