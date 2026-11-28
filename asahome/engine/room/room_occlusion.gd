## Wave 1: furniture drawn in front of Asa that covers a good part of her body fades to ~50 % (review r2) with a pink silhouette of Asa on top,
## so a wardrobe or shelf never hides her. Only nodes this script faded are touched, never in
## edit mode (the editor dims its own target), never the furniture she is posing on, rugs or
## wall items. Checked 10 times a second, eased per frame.
class_name RoomOcclusion
extends Node

## Review round O UX P1 C: one rule for every occluder (furniture or the Tết mai), whatever Asa is
## doing: the piece stays opaque (no see-through desk / chair / vase) and only Asa's own silhouette
## is cut out of it: her frame is drawn over it in her real colours (no tinted glow / halo disc).
## Review round P UX P1 2 / GAME P1: the one rule now FADES the piece in front of her (the mai
## vase, a chair / desk / plant in front of her feet) to ~35 % as well, with her silhouette on top:
## the cut-out alone still read as "Asa behind the mai" in six shots.
const FADE_ALPHA := 0.35
const SILHOUETTE := Color(1.0, 1.0, 1.0, 0.94)
const COVER_MIN := 0.08       # fraction of Asa's body box a piece must cover to cut her out (round O: one low rule)
const CHECK_S := 0.1
const EASE := 6.0             # review round M UX 6: eased over ~0.4 s (was a quick snap)
const COVER_KEEP := 0.05      # ...and a piece already covering stays so until clearly uncovered (no flicker)

var main
var _t := 0.0
var _target := {}             # FurnitureNode -> target alpha (only nodes we touch)
var silhouette: Node2D = null  # review r2: tinted copy of Asa's frame drawn above the faded piece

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
		if not (n is FurnitureNode) or n.layer != "FLOOR" or n.is_walkable():
			continue
		# round O UX P1 C: the seat she poses on is skipped, except a chair (its back drawn over her
		# at the desk hid half of her: she is cut out of it like any other piece)
		if str(n.placement_id) == own and not str(n.furniture_id).begins_with("chair_"):
			continue
		if n.z_index <= asa.z_index or n.get_parent() != asa.get_parent():
			continue
		var cut := furniture_rect(n).intersection(body)
		var need := COVER_KEEP if _covering.has(n) else COVER_MIN
		if cut.get_area() >= area * need:
			out.append(n)
	# review round N P2 6: tall decor that is not furniture (the Tết mai vase) fades too when it
	# stands in front of Asa (its base lower on screen than her feet) and covers her
	for d in get_tree().get_nodes_in_group(DECOR_GROUP) if is_inside_tree() else []:
		if not (d is Node2D) or not (d as Node2D).is_visible_in_tree() or not d.has_method("occluder_rect"):
			continue
		if _decor_base_y(d) <= asa.global_position.y + 0.5:
			continue
		var cut2: Rect2 = (d.occluder_rect() as Rect2).intersection(body)
		if cut2.get_area() > 0.0:   # round O: the same rule in every state (any cover cuts her out)
			out.append(d)
	return out

const DECOR_GROUP := "asa_occluder"

## Round P: a decor piece's depth on screen (the vase answers its tile centre: it is drawn at the
## tile's top corner, so a mai on the tile in front of Asa's tile is in front of her).
static func _decor_base_y(d) -> float:
	if d.has_method("depth_y"):
		return float(d.depth_y())
	return (d as Node2D).global_position.y

## Round P: the seat Asa sits on (the desk chair) stays opaque (she is cut out of it: a 35 % chair
## under her read as floating); everything else in front of her fades to FADE_ALPHA.
func alpha_for(n) -> float:
	var ctl = main.asa_controller() if main != null and main.has_method("asa_controller") else null
	if n is FurnitureNode and ctl != null and ctl.asa != null and str(n.placement_id) == ctl.asa.interaction_placement():
		return 1.0
	return FADE_ALPHA

## Review round P GAME P1: the part of Asa's body box that pieces in front of her would cover if
## she stood on [t] (furniture whose base is lower on screen than her feet, the mai vase), 0..1.
func cover_at(t: Vector2i) -> float:
	var ctl = main.asa_controller() if main != null and main.has_method("asa_controller") else null
	if ctl == null or ctl.asa == null or main.room == null:
		return 1.0
	var asa: AsaCharacter = ctl.asa
	var feet: Vector2 = asa.get_parent().to_global(Iso.grid_to_local(Vector2(t) + Vector2(0.5, 0.5))) if asa.get_parent() is Node2D else Iso.grid_to_local(Vector2(t) + Vector2(0.5, 0.5))
	var body := Rect2(feet + Vector2(-28, -108), Vector2(56, 116))
	var cuts: Array = []
	for n in main.room.placement_nodes():
		if not (n is FurnitureNode) or n.layer != "FLOOR" or n.is_walkable():
			continue
		var fr := furniture_rect(n)
		if fr.end.y > feet.y + 2.0 and fr.intersects(body):
			cuts.append(fr.intersection(body))
	for d in get_tree().get_nodes_in_group(DECOR_GROUP) if is_inside_tree() else []:
		if d is Node2D and (d as Node2D).is_visible_in_tree() and d.has_method("occluder_rect") and _decor_base_y(d) > feet.y + 0.5:
			var r: Rect2 = d.occluder_rect()
			if r.intersects(body):
				cuts.append(r.intersection(body))
	return _union_frac(body, cuts)

static func _union_frac(body: Rect2, cuts: Array) -> float:
	if cuts.is_empty() or body.get_area() <= 0.0:
		return 0.0
	var step := 4.0
	var tot := 0
	var hit := 0
	var y := body.position.y + step * 0.5
	while y < body.end.y:
		var x := body.position.x + step * 0.5
		while x < body.end.x:
			tot += 1
			for c in cuts:
				if (c as Rect2).has_point(Vector2(x, y)):
					hit += 1
					break
			x += step
		y += step
	return float(hit) / float(maxi(1, tot))

## Review round P GAME P1: how much of Asa's body box is left in view: the part not under an
## occluder drawn at more than half alpha (a faded piece shows her; the silhouette is not counted).
func visible_fraction() -> float:
	var ctl = main.asa_controller() if main != null and main.has_method("asa_controller") else null
	if ctl == null or ctl.asa == null or not ctl.asa.is_visible_in_tree():
		return 0.0
	var body := asa_body_rect(ctl.asa)
	var area := body.get_area()
	if area <= 0.0:
		return 0.0
	var covered := 0.0
	var cuts: Array = []
	for n in occluders():
		var a: float = (n as CanvasItem).modulate.a
		var r: Rect2 = (n.occluder_rect() if n.has_method("occluder_rect") else furniture_rect(n)).intersection(body)
		if a > 0.5 and r.has_area():
			cuts.append(r)
	return 1.0 - _union_frac(body, cuts)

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
		_covering.clear()
		for n in now:
			_covering[n] = true
		for n in _target.keys():
			if not is_instance_valid(n):
				_target.erase(n)
			elif not now.has(n):
				_target[n] = 1.0
		for n in now:
			_target[n] = alpha_for(n)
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
	sync_silhouette()

## Review r2: keeps the silhouette above the faded furniture (hidden when nothing is faded).
func sync_silhouette() -> void:
	var ctl = main.asa_controller() if main != null and main.has_method("asa_controller") else null
	var f := faded()
	if ctl == null or ctl.asa == null or f.is_empty() or not ctl.asa.is_visible_in_tree():
		if silhouette != null and is_instance_valid(silhouette):
			silhouette.visible = false
		return
	var asa: AsaCharacter = ctl.asa
	if silhouette == null or not is_instance_valid(silhouette):
		silhouette = Node2D.new()
		silhouette.name = "AsaSilhouette"
		silhouette.draw.connect(_draw_silhouette)
	if silhouette.get_parent() != asa.get_parent():
		if silhouette.get_parent() != null:
			silhouette.get_parent().remove_child(silhouette)
		asa.get_parent().add_child(silhouette)
	var z := asa.z_index
	for n in f:
		z = maxi(z, n.z_index)
	silhouette.z_index = mini(z + 1, RenderingServer.CANVAS_ITEM_Z_MAX)
	silhouette.position = asa.position
	silhouette.visible = true
	silhouette.queue_redraw()

func _draw_silhouette() -> void:
	var ctl = main.asa_controller() if main != null and main.has_method("asa_controller") else null
	if ctl == null or ctl.asa == null:
		return
	var asa: AsaCharacter = ctl.asa
	var c := asa.current_clip()
	if c.is_empty() or asa.sprites == null:
		return
	var s: float = asa.sprites.display_scale
	var reg := AsaSpriteSet.frame_region(c, asa.frame_index())
	var off := asa.sit_offset() if str(c.get("state", "")) in ["sit", "work"] else (asa.sleep_offset() if str(c.get("state", "")) == "sleep" else Vector2.ZERO)
	var r := Rect2(off - c["anchor"] * s, reg.size * s)
	silhouette.draw_texture_rect_region(c["texture"], r, reg, SILHOUETTE)

func restore_all() -> void:
	for n in _target.keys():
		if is_instance_valid(n):
			n.modulate.a = 1.0
	_target.clear()
	_covering.clear()
	if silhouette != null and is_instance_valid(silhouette):
		silhouette.visible = false

var _covering := {}   # round O: the pieces Asa is cut out of right now
func faded() -> Array:
	return _covering.keys().filter(func(n): return is_instance_valid(n))
