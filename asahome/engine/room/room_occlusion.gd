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
const COVER_MIN := 0.12       # fraction of Asa's body box a piece must cover to cut her out (round O: one low rule; round S: 0.08 -> 0.12)
const CHECK_S := 0.1
const EASE := 6.0             # review round M UX 6: eased over ~0.4 s (was a quick snap)
const COVER_KEEP := 0.08      # ...and a piece already covering stays so until clearly uncovered (no flicker)
const FEET_BAND := 22.0       # review round S GAME P1: the soles do not count (a coffee table's back corner under her feet is not covering her)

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
	var side_prop_pids: Array = main.room_round_j.side_prop_pids() if main.get("room_round_j") != null and main.room_round_j.has_method("side_prop_pids") else []
	for n in main.room.placement_nodes():
		if not (n is FurnitureNode) or n.layer != "FLOOR" or n.is_walkable():
			continue
		# round O UX P1 C: the seat she poses on is skipped, except a chair (its back drawn over her
		# at the desk hid half of her: she is cut out of it like any other piece)
		if str(n.placement_id) == own and not str(n.furniture_id).begins_with("chair_"):
			continue
		if n.z_index <= asa.z_index or n.get_parent() != asa.get_parent():
			continue
		# review round S GAME P1: the active side project's prop (the plant she waters / the pot beside it) is never faded
		if side_prop_pids.has(str(n.placement_id)):
			continue
		# only the part of her above the soles counts: the sofa / table touching her feet never fades
		var upper := Rect2(body.position, Vector2(body.size.x, maxf(1.0, body.size.y - FEET_BAND)))
		var cut := furniture_rect(n).intersection(upper)
		var need := COVER_KEEP if _covering.has(n) else COVER_MIN
		# review round R GAME P2 6: only REAL overlap counts. The sprite's bounding box has empty corners
		# (a coffee table's transparent top corners faded it with Asa a tile away); the cut is the
		# area of its opaque pixels inside her body box.
		if cut.get_area() >= area * need and opaque_cut_area(n, cut) >= area * need:
			out.append(n)
	# review round N P2 6 / Q GAME P1: tall decor (the Tết mai) fades when it is drawn over Asa
	# and covers her. Draw order is DepthSort / z_index (the same source as the renderer), not
	# the vase's tile-centre screen Y (that left the mai opaque on a same-depth diagonal).
	if main.room != null and main.room.get("_sort_dirty"):
		main.room.resort_now()
	for d in get_tree().get_nodes_in_group(DECOR_GROUP) if is_inside_tree() else []:
		if not (d is Node2D) or not (d as Node2D).is_visible_in_tree() or not d.has_method("occluder_rect"):
			continue
		if not _drawn_in_front(d, asa, asa.depth_rect()):
			continue
		var cut2: Rect2 = (d.occluder_rect() as Rect2).intersection(body)
		if cut2.get_area() > 0.0:   # round O: the same rule in every state (any cover cuts her out)
			out.append(d)
	return out

const DECOR_GROUP := "asa_occluder"
const OPAQUE_STEP := 3
const OPAQUE_ALPHA := 0.25
## review round S TECH P2 5: the cpu copies of the sprites are an LRU with a byte budget (one 4096 sheet is 64 MB as
## RGBA8: unbounded, a long session with many furniture sheets only grew), freed when the scene is left.
const IMG_BUDGET_BYTES := 24 * 1024 * 1024
var _imgs := {}   # texture instance id -> Image (cpu copy, read once); dictionary order = least recently used first
var _img_bytes := 0
var img_loads := 0       # tests: cpu copies read
var img_evictions := 0   # tests

func image_cache_bytes() -> int:
	return _img_bytes

func image_cache_count() -> int:
	return _imgs.size()

## The cpu copy of [tex] (null when unreadable), touched as most recently used; the oldest copies go when the budget
## is exceeded (the one just read always stays).
func _image_for(tex) -> Image:
	if tex == null:
		return null
	var key: int = tex.get_instance_id()
	if _imgs.has(key):
		var cached = _imgs[key]
		_imgs.erase(key)
		_imgs[key] = cached
		return cached
	var im: Image = tex.get_image() if tex.has_method("get_image") else null
	img_loads += 1
	_imgs[key] = im
	if im != null and not im.is_empty():
		_img_bytes += im.get_data().size()
	while _img_bytes > IMG_BUDGET_BYTES and _imgs.size() > 1:
		var old_key = _imgs.keys()[0]
		if old_key == key:
			break
		var old = _imgs[old_key]
		if old != null and not old.is_empty():
			_img_bytes -= old.get_data().size()
		_imgs.erase(old_key)
		img_evictions += 1
	return im

func clear_images() -> void:
	_imgs.clear()
	_img_bytes = 0

func _exit_tree() -> void:
	clear_images()

## Area (px) of [n]'s OPAQUE pixels inside [cut] (the sprite's box ∩ Asa's body box); [cut]'s own area
## when the piece has no readable sprite (a drawn box, a test fake).
func opaque_cut_area(n, cut: Rect2) -> float:
	if not (n is FurnitureNode) or not n.uses_sprite() or not n.frame.has("texture"):
		return cut.get_area()
	var tex = n.frame["texture"]
	if tex == null:
		return cut.get_area()
	var img: Image = _image_for(tex)
	if img == null or img.is_empty():
		return cut.get_area()
	var reg: Rect2 = n.frame["region"]
	var origin: Vector2 = n.global_position - n.frame["anchor"]
	var hit := 0
	var y := cut.position.y
	while y < cut.end.y:
		var x := cut.position.x
		while x < cut.end.x:
			var px := Vector2(x, y) - origin
			if px.x >= 0.0 and px.y >= 0.0 and px.x < reg.size.x and px.y < reg.size.y:
				var ix := int(reg.position.x + px.x)
				var iy := int(reg.position.y + px.y)
				if ix < img.get_width() and iy < img.get_height() and img.get_pixel(ix, iy).a >= OPAQUE_ALPHA:
					hit += 1
			x += OPAQUE_STEP
		y += OPAQUE_STEP
	return float(hit * OPAQUE_STEP * OPAQUE_STEP)

## Round P: a decor piece's depth on screen (the vase answers its tile centre: it is drawn at the
## tile's top corner, so a mai on the tile in front of Asa's tile is in front of her).
static func _decor_base_y(d) -> float:
	if d.has_method("depth_y"):
		return float(d.depth_y())
	return (d as Node2D).global_position.y

## Tile-space footprint used by DepthSort / AsaRoom.resort_now (one source for cover and draw order).
func _item_depth_rect(n) -> Rect2:
	if n != null and n.has_method("depth_rect"):
		return n.depth_rect()
	if n is FurnitureNode:
		return Rect2((n as FurnitureNode).tile_rect)
	if main != null and main.room != null:
		var info: Dictionary = main.room._entity_info.get(n, {}) if "_entity_info" in main.room else {}
		if not info.is_empty() and info.has("rect"):
			return info["rect"]
	return Rect2()

static func _sort_key(r: Rect2, bias := 0, id := "x") -> Array:
	var c := r.get_center()
	return [c.x + c.y, bias, id]

## True when [n] is (or would be) painted over Asa at [asa_rect] (tile space).
## Unordered pairs (DepthSort.compare == 0, a same x+y diagonal) still count: a tall mai covers her
## even when the sorter leaves the order to the id tie-break.
func _drawn_in_front(n, asa, asa_rect: Rect2) -> bool:
	if n == null or asa == null:
		return false
	var fr := _item_depth_rect(n)
	if fr.has_area() and asa_rect.has_area():
		# one depth source: a piece in front, or unordered on the same x+y diagonal (compare == 0).
		# A tall mai on that diagonal covers her even when the sorter's id tie-break put her z_index on top.
		var c := DepthSort.compare(fr, asa_rect, _sort_key(fr, 0, "f"), _sort_key(asa_rect, 0, "a"))
		if c >= 0:
			return true
	# live pose: an explicit sort (desk / chair) may still paint n over her
	if n.get_parent() == asa.get_parent() and asa.get_parent() != null and asa_rect == asa.depth_rect() and n.z_index > asa.z_index:
		return true
	# no tile footprint (a test fake, a loose occluder): screen Y, as the old decor rule
	if (not fr.has_area()) and n is Node2D:
		return (n as Node2D).global_position.y > (asa as Node2D).global_position.y
	return false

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
	var asa_rect := Rect2(Vector2(t) + Vector2(0.5 - AsaCharacter.FEET_HALF, 0.5 - AsaCharacter.FEET_HALF), Vector2(AsaCharacter.FEET_HALF * 2.0, AsaCharacter.FEET_HALF * 2.0))
	for n in main.room.placement_nodes():
		if not (n is FurnitureNode) or n.layer != "FLOOR" or n.is_walkable():
			continue
		if not _drawn_in_front(n, asa, asa_rect):
			continue
		var fr := furniture_rect(n)
		if fr.intersects(body):
			cuts.append(fr.intersection(body))
	for d in get_tree().get_nodes_in_group(DECOR_GROUP) if is_inside_tree() else []:
		if d is Node2D and (d as Node2D).is_visible_in_tree() and d.has_method("occluder_rect") and _drawn_in_front(d, asa, asa_rect):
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
## Review round Q GAME P1: a pixel measure of the real shot: Asa's opaque sprite pixels that are
## still in view (not covered by a piece painted in front with alpha > 0.5). Does not skip by
## occluders() or an already-faded alpha alone — an opaque mai the sorter drew over her counts.
func visible_fraction() -> float:
	var ctl = main.asa_controller() if main != null and main.has_method("asa_controller") else null
	if ctl == null or ctl.asa == null or not ctl.asa.is_visible_in_tree():
		return 0.0
	var asa: AsaCharacter = ctl.asa
	if main.room != null and main.room.get("_sort_dirty"):
		main.room.resort_now()
	var pts: Array = _asa_sprite_points(asa)
	var front: Array = _nodes_in_front(asa)
	if pts.is_empty():
		# no sprite (headless without a sheet): the body-box sample, still using in-front pieces
		var body := asa_body_rect(asa)
		var cuts: Array = []
		for n in front:
			if (n as CanvasItem).modulate.a <= 0.5:
				continue
			var r: Rect2 = (n.occluder_rect() if n.has_method("occluder_rect") else furniture_rect(n)).intersection(body)
			if r.has_area():
				cuts.append(r)
		return 1.0 - _union_frac(body, cuts)
	var hit := 0
	for p in pts:
		var covered := false
		for n in front:
			if _opaque_at(n, p):
				covered = true
				break
		if not covered:
			hit += 1
	return float(hit) / float(pts.size())

## Opaque sprite pixels of Asa, in global canvas space (stepped).
func _asa_sprite_points(asa: AsaCharacter) -> Array:
	var c := asa.current_clip()
	if c.is_empty() or asa.sprites == null or not c.has("texture"):
		return []
	var tex: Texture2D = c["texture"]
	var img := tex.get_image() if tex != null else null
	if img == null:
		return []
	var s: float = asa.sprites.display_scale
	var reg := AsaSpriteSet.frame_region(c, asa.frame_index())
	var off := asa.sit_offset() if str(c.get("state", "")) in ["sit", "work"] else (asa.sleep_offset() if str(c.get("state", "")) == "sleep" else Vector2.ZERO)
	var origin: Vector2 = asa.global_position + off - (c["anchor"] as Vector2) * s
	var step := 3
	var out: Array = []
	var x0 := int(reg.position.x)
	var y0 := int(reg.position.y)
	var x1 := int(reg.end.x)
	var y1 := int(reg.end.y)
	var y := y0
	while y < y1:
		var x := x0
		while x < x1:
			if x >= 0 and y >= 0 and x < img.get_width() and y < img.get_height() and img.get_pixel(x, y).a > 0.5:
				out.append(origin + Vector2(x - x0, y - y0) * s)
			x += step
		y += step
	return out

func _nodes_in_front(asa: AsaCharacter) -> Array:
	var out: Array = []
	var ar := asa.depth_rect()
	if main != null and main.room != null:
		for n in main.room.placement_nodes():
			if n is FurnitureNode and n.layer == "FLOOR" and not n.is_walkable() and _drawn_in_front(n, asa, ar):
				out.append(n)
	if is_inside_tree():
		for d in get_tree().get_nodes_in_group(DECOR_GROUP):
			if d is Node2D and (d as Node2D).is_visible_in_tree() and d.has_method("occluder_rect") and _drawn_in_front(d, asa, ar):
				out.append(d)
	return out

func _opaque_at(n, p: Vector2) -> bool:
	if n == null or not is_instance_valid(n) or not (n is CanvasItem):
		return false
	if (n as CanvasItem).modulate.a <= 0.5:
		return false
	var r: Rect2 = n.occluder_rect() if n.has_method("occluder_rect") else furniture_rect(n)
	if not r.has_point(p):
		return false
	# review round R tech P3: a sprite piece covers Asa only where it has pixels (its transparent corners
	# are not an occluder); a decor piece with no sprite keeps its rect
	return sprite_pixel_at(n, p)

## True when [n]'s sprite has an opaque pixel at canvas point [p] (true when it has no readable sprite).
func sprite_pixel_at(n, p: Vector2) -> bool:
	if not (n is FurnitureNode) or not n.uses_sprite() or not n.frame.has("texture"):
		return true
	var tex = n.frame["texture"]
	if tex == null:
		return true
	var img: Image = _image_for(tex)
	if img == null or img.is_empty():
		return true
	var reg: Rect2 = n.frame["region"]
	var q: Vector2 = p - (n.global_position - n.frame["anchor"])
	if q.x < 0.0 or q.y < 0.0 or q.x >= reg.size.x or q.y >= reg.size.y:
		return false
	var ix := int(reg.position.x + q.x)
	var iy := int(reg.position.y + q.y)
	return ix < img.get_width() and iy < img.get_height() and img.get_pixel(ix, iy).a >= OPAQUE_ALPHA

func _process(delta: float) -> void:
	if main == null or main.room == null:
		if not _imgs.is_empty():
			clear_images()   # the scene is gone: its sprite copies go with it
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
