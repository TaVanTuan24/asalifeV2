## Wave 1: furniture drawn in front of Asa that covers a good part of her body fades to ~35 %,
## so a wardrobe or shelf never hides her. Only nodes this script faded are touched, never in
## edit mode (the editor dims its own target), never the furniture she is posing on, rugs or
## wall items. Checked 10 times a second, eased per frame.
class_name RoomOcclusion
extends Node

const FADE_ALPHA := 0.35
const COVER_MIN := 0.22       # fraction of Asa's body box a sprite must cover to fade
const CHECK_S := 0.1
const EASE := 10.0

var main
var _t := 0.0
var _target := {}             # FurnitureNode -> target alpha (only nodes we touch)

func setup(p_main) -> void:
	main = p_main

static func asa_body_rect(asa: Node2D) -> Rect2:
	# feet at the origin; same torso box AsaCharacter.hits() uses (idle / walk / read)
	return Rect2(asa.global_position + Vector2(-28, -108), Vector2(56, 116))

static func furniture_rect(n: FurnitureNode) -> Rect2:
	if n.uses_sprite():
		var reg: Rect2 = n.frame["region"]
		return Rect2(n.global_position - n.frame["anchor"], reg.size)
	var r := Rect2(n.tile_rect)
	var a := Iso.grid_to_local(r.position)
	var b := Iso.grid_to_local(Vector2(r.end.x, r.position.y))
	var c := Iso.grid_to_local(r.end)
	var d := Iso.grid_to_local(Vector2(r.position.x, r.end.y))
	var lo := Vector2(minf(minf(a.x, b.x), minf(c.x, d.x)), minf(minf(a.y, b.y), minf(c.y, d.y)) - n.box_height)
	var hi := Vector2(maxf(maxf(a.x, b.x), maxf(c.x, d.x)), maxf(maxf(a.y, b.y), maxf(c.y, d.y)))
	return Rect2(n.get_parent().global_position + lo, hi - lo) if n.get_parent() != null else Rect2(lo, hi - lo)

## Furniture that should be faded right now (pure function of the scene, tests use it).
func occluders() -> Array:
	var out: Array = []
	if main == null or main.room == null:
		return out
	var ctl = main.asa_controller() if main.has_method("asa_controller") else null
	if ctl == null or ctl.asa == null or not ctl.asa.is_visible_in_tree() or ctl.away or ctl.edit_mode:
		return out
	var asa: AsaCharacter = ctl.asa
	var body := asa_body_rect(asa)
	var area := body.get_area()
	var own := asa.interaction_placement()
	for n in main.room.placement_nodes():
		if not (n is FurnitureNode) or n.layer != "FLOOR" or n.is_walkable() or str(n.placement_id) == own:
			continue
		if n.z_index <= asa.z_index or n.get_parent() != asa.get_parent():
			continue
		var cut := furniture_rect(n).intersection(body)
		if cut.get_area() >= area * COVER_MIN:
			out.append(n)
	return out

func _process(delta: float) -> void:
	if main == null or main.room == null:
		return
	_t += delta
	var ctl = main.asa_controller() if main.has_method("asa_controller") else null
	var editing: bool = ctl != null and ctl.edit_mode
	if editing:
		restore_all()
		return
	if _t >= CHECK_S:
		_t = 0.0
		var now := occluders()
		for n in _target.keys():
			if not is_instance_valid(n):
				_target.erase(n)
			elif not now.has(n):
				_target[n] = 1.0
		for n in now:
			_target[n] = FADE_ALPHA
	var k := 1.0 if (main.reduced_motion if "reduced_motion" in main else false) else 1.0 - exp(-EASE * delta)
	for n in _target.keys():
		if not is_instance_valid(n):
			_target.erase(n)
			continue
		var want: float = _target[n]
		n.modulate.a = lerpf(n.modulate.a, want, k)
		if want >= 1.0 and n.modulate.a > 0.995:
			n.modulate.a = 1.0
			_target.erase(n)

func restore_all() -> void:
	for n in _target.keys():
		if is_instance_valid(n):
			n.modulate.a = 1.0
	_target.clear()

func faded() -> Array:
	return _target.keys().filter(func(n): return is_instance_valid(n) and _target[n] < 1.0)
