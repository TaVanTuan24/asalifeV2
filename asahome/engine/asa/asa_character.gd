## Asa inside AsaHome: movement, interaction state machine, depth registration and drawing.
## Engine-internal; driven by AsaController (bridge/tap wiring). Kotlin stays authoritative:
## this node never writes persistent data, it only emits signals that the controller turns
## into contract events (event.asa_state / event.interaction).
##
## Modes: IDLE -> WALK (path) -> IDLE, or WALK toward an interaction spot -> POSE (SLEEP/SIT/READ/WORK).
## Time only advances through tick(delta) (called by the controller's _process, or by tests).
class_name AsaCharacter
extends Node2D

signal state_changed(anim: String, facing: String, tile: Vector2i)
signal interaction(placement_id: String, kind: String, phase: String, reason: String)
signal walk_planned(requested: Vector2i, goal: Vector2i, reachable: bool)
signal arrived(tile: Vector2i)

enum Mode { IDLE, WALK, POSE }

const SPEED := 1.2                 # tiles per second, constant along the path (user decision 2026-11-16, was 2.2)
const FEET_HALF := 0.3             # feet box half-size in tiles (scene API §4)
const POSE_TIMEOUT := {"SIT": 45.0, "READ": 45.0, "WORK": 45.0, "SLEEP": 0.0}   # 0 = until interrupted
const ON_FURNITURE := ["SIT", "SLEEP", "WORK"]  # poses drawn on the furniture (depth = furniture rect + bias)
const PLACEHOLDER_LIFT := {"SLEEP": 30.0}  # placeholder capsule only (no sleep clip); SIT uses the seat height
## Sit art draws the seat surface ART_SEAT_PX above the seat-cell centre; each seat shifts the sprite
## by -(seatHeightPx - ART_SEAT_PX) (manifest furniture `seatHeightPx`, sprite spec §1.4).
const ART_SEAT_PX := 30.0
## Sit depth tie-break vs the furniture when the clip has no `sortBias`: E/S are drawn after the
## seat (+1), W/N before it (-1) so the backrest covers her lower back (sit art v2).
const LOOP_ONESHOTS := ["teddy", "cook"]  # looping floor poses played through the one-shot slot (P6 teddy)
const SIT_BIAS_DEFAULT := {"E": 1, "S": 1, "W": -1, "N": -1}
const OUTFIT_COLORS := {"DEFAULT": Color(0.98, 0.66, 0.76), "PAJAMA": Color(0.78, 0.72, 0.96),
	"OFFICE": Color(0.62, 0.80, 0.95)}

var room                          # AsaRoom (duck-typed: size, is_walkable, placement_node, update_entity_rect)
var sprites: AsaSpriteSet = null
var pathfinder := AsaPathfinder.new()
var outfit := "DEFAULT"
var mode: Mode = Mode.IDLE
var facing := "S"
var anim := "IDLE"
var pos_g := Vector2(0.5, 0.5)    # float grid position of the feet (tile centre = t + 0.5)
var tile := Vector2i.ZERO         # logical tile (last reached / spot tile while posing)
var reduced_motion := false
var speed := SPEED
var pose_timeout := POSE_TIMEOUT.duplicate()

var _wps: Array[Vector2] = []
var _wp_i := 0
var _walk_target := Vector2i.ZERO
var _ix := {}                     # active interaction {placementId, kind, spot, sig}
var _pose_t := 0.0
var _anim_t := 0.0
var _oneshot := ""
var _oneshot_hold := 0.45
var _frame_key := ""
var _depth_sig := []
## Wave 1 idle life by code (no new art): a slow breath, a short head tilt and a tap squash,
## applied as a transform around the feet. All off with reduced motion.
const BREATH_HZ := 0.28
const BREATH_AMP := 0.012
const SQUASH_TIME := 0.30          # review r2: a soft pop 1.0 -> 1.06 in 0.15 s and back
const POP_SCALE := 0.06
## Review r2: photo capture holds the first frame (no half-blink) unless she is walking.
static var capture_still := false
const TILT_TIME := 1.3
const TILT_RAD := 0.045
var life_t := 0.0
var _squash_t := 0.0
var _tilt_t := 0.0
var _tilt_dir := 1.0
var _hop_t := 0.0

func setup(p_room, p_sprites: AsaSpriteSet = null) -> void:
	room = p_room
	sprites = p_sprites
	name = "Asa"
	pathfinder.set_from_room(room)
	room.add_entity(self, depth_rect(), 0)
	_update_depth(true)

# ---------------------------------------------------------------- queries

func is_walking() -> bool:
	return mode == Mode.WALK

func is_posing() -> bool:
	return mode == Mode.POSE

func interaction_placement() -> String:
	return str(_ix.get("placementId", ""))

func path_tiles() -> Array[Vector2i]:
	var out: Array[Vector2i] = []
	for i in range(_wp_i, _wps.size()):
		out.append(Vector2i(floori(_wps[i].x), floori(_wps[i].y)))
	return out

## Tile-space depth rect (scene API §4): feet box, or the furniture rect while sitting/sleeping
## (and while reading: the adjacent feet box is geometrically behind the shelf at some rotations,
## so bias would be ignored; sharing the shelf rect lets us draw her in front at every rotation).
func depth_rect() -> Rect2:
	if mode == Mode.POSE and str(_ix.get("pose", "")) == "READ" and _ix.has("rect"):
		return Rect2(_ix["rect"])
	if mode == Mode.POSE and _ix.get("onFurniture", false):
		return Rect2(_ix["rect"])
	return Rect2(pos_g - Vector2(FEET_HALF, FEET_HALF), Vector2(FEET_HALF * 2.0, FEET_HALF * 2.0))

func depth_bias() -> int:
	if mode == Mode.POSE and str(_ix.get("pose", "")) == "WORK":
		return 0  # explicit chair/desk order in depth_order() overrides sortBias
	if mode == Mode.POSE and str(_ix.get("pose", "")) == "READ":
		return 1  # always in front of the shelf, every rotation
	if not (mode == Mode.POSE and _ix.get("onFurniture", false)):
		return 0
	var pose := str(_ix.get("pose", ""))
	if pose == "SIT" and _ix.has("sitBias"):
		return int(_ix["sitBias"])      # per-rotation override (L-sofas at r2/r3 sit in front)
	var c := current_clip()
	if str(c.get("state", "")) == pose.to_lower() and c.has("sortBias"):
		return int(c["sortBias"])       # sit E/S +1, W/N -1; sleep +1 (asa_sheets.json)
	if pose == "SIT":
		return int(SIT_BIAS_DEFAULT.get(facing, 1))
	return 1

## Seat surface height of the furniture Asa sits on (px above the seat-cell centre).
func seat_height() -> float:
	return float(_ix.get("seatHeightPx", ART_SEAT_PX))

## Draw offset of the sit sprite: seat height correction plus the per-seat nudge (narrow seats).
func sit_offset() -> Vector2:
	if not (mode == Mode.POSE and _ix.get("onFurniture", false) and str(_ix.get("pose", "")) in ["SIT", "WORK"]):
		return Vector2.ZERO
	return Vector2(0, -(seat_height() - ART_SEAT_PX)) + Vector2(_ix.get("seatNudge", Vector2.ZERO))

## Draw offset of the sleep sprite (bunk hair under the upper-rail, etc.).
func sleep_offset() -> Vector2:
	if not (mode == Mode.POSE and _ix.get("onFurniture", false) and str(_ix.get("pose", "")) == "SLEEP"):
		return Vector2.ZERO
	return Vector2(_ix.get("sleepNudge", Vector2.ZERO))

## Local point just above Asa's head (emote bubbles, juice sparkles). Feet at the origin.
func head_point() -> Vector2:
	if _oneshot == "teddy":
		return Vector2(0, -84)
	if mode == Mode.POSE and str(_ix.get("pose", "")) == "SLEEP":
		return Vector2(14, -44) + sleep_offset()
	if mode == Mode.POSE and str(_ix.get("pose", "")) in ["SIT", "WORK"]:
		return Vector2(0, -92) + sit_offset()
	return Vector2(0, -118)

## True when [viewport_pos] hits Asa's body. Uses a tight torso box, not the 144 px cell
## (that cell is mostly padding and would swallow taps on neighbouring furniture).
func hits(viewport_pos: Vector2) -> bool:
	var local := get_global_transform_with_canvas().affine_inverse() * viewport_pos
	var body := Rect2(Vector2(-28, -108), Vector2(56, 116))  # idle / walk / read, feet at origin
	if mode == Mode.POSE and str(_ix.get("pose", "")) == "SLEEP":
		body = Rect2(Vector2(-52, -36), Vector2(104, 70))
	elif mode == Mode.POSE and str(_ix.get("pose", "")) in ["SIT", "WORK"]:
		body = Rect2(Vector2(-32, -86) + sit_offset(), Vector2(64, 90))
	elif _oneshot == "teddy":
		body = Rect2(Vector2(-38, -86), Vector2(76, 96))   # seated on the floor, knees past the feet
	return body.has_point(local)

func oneshot_state() -> String:
	return _oneshot

## Play a one-shot clip (wave/react) if the exact strip exists and Asa is not on furniture.
## Returns false when the clip is absent so callers can keep speech-only fallback.
func play_oneshot(state: String, hold := 0.45) -> bool:
	var st := state.to_lower()
	if st == "" or mode == Mode.POSE or sprites == null or not sprites.ok or act_kind != "":
		return false
	if sprites.exact_clip(outfit, st, facing).is_empty():
		return false
	_oneshot = st
	_oneshot_hold = hold
	_anim_t = 0.0
	_update_frame()
	return true

## Round F (asa_sheets_p8_v1, md5 7ba4fb23): the happy bounce, 8 frames at 8 fps played once;
## f0 and f7 are idle f0, so it lands straight back on idle (no hold). Reduced motion or an outfit
## without the strip: the react / wave one-shot instead.
var bounces := 0
func play_happy() -> String:
	if not reduced_motion and play_oneshot("bounce", 0.0):
		bounces += 1
		return "bounce"
	if play_oneshot("react"):
		return "react"
	if play_oneshot("wave"):
		return "wave"
	return ""

## Round G (asa_sheets_p8_v3, md5 297efd64): the shy reaction, shoulders up and hands clasped,
## 8 frames at 8 fps played once; f0 and f7 are idle f0, so it returns straight to idle.
## Reduced motion (or an outfit without the strip): the react pose instead.
var shies := 0
func play_shy() -> String:
	if not reduced_motion and play_oneshot("shy", 0.0):
		shies += 1
		return "shy"
	if play_oneshot("react"):
		return "react"
	if play_oneshot("wave"):
		return "wave"
	return ""

## Round J (asa_sheets_p8_v4): delight, both small fists up ("yay"), 8 frames at 8 fps once;
## f0 and f7 are idle f0. For the big wins: a perfect micro-moment / tea, the Christmas star, lì xì,
## a finished monthly project. Reduced motion (or no strip): react, then wave.
var delights := 0
func play_delight() -> String:
	if not reduced_motion and play_oneshot("delight", 0.0):
		delights += 1
		return "delight"
	if play_oneshot("react"):
		return "react"
	if play_oneshot("wave"):
		return "wave"
	return ""

# ---------------------------------------------------------------- review round O P1 1: act poses
## The finish moment's act, held for the whole moment: Asa stands (off any seat), faces [f] (the
## camera: S) and loops the in-pose frames of an existing strip (no dedicated art yet), with a small
## code-drawn act prop on top: sing (delight, hands up; the note emote loops), hang (stretch, an arm
## up holding the crane string), wrap (shy, hands at the chest; the scarf), bloom (water).
const ACTS := {"sing": ["delight", 2, 5], "hang": ["stretch", 2, 6], "wrap": ["shy", 2, 5], "bloom": ["water", 2, 7], "show": ["wave", 2, 5]}   # round O P3 8: a seasonal piece held up
var act_kind := ""
var act_t := 0.0
func play_act(kind: String, f := "S") -> bool:
	var a: Array = ACTS.get(kind, ACTS["sing"])
	if mode == Mode.POSE:
		_end_interaction("act")   # she stands up beside the seat she was on
	elif mode == Mode.WALK:
		_wps.resize(_wp_i)
		mode = Mode.IDLE
		_cancel_approach("act")
		pos_g = Vector2(tile) + Vector2(0.5, 0.5)
	_set_facing(f)
	_set_anim("IDLE", true)
	act_kind = kind if ACTS.has(kind) else "sing"
	act_t = 0.0
	_oneshot = str(a[0])
	_oneshot_hold = 0.0
	_anim_t = 0.0
	_frame_key = ""
	_update_frame()
	return not current_clip().is_empty()

func end_act() -> void:
	if act_kind == "":
		return
	act_kind = ""
	clear_oneshot()

## The frame of the act loop: ping-pong over the strip's in-pose frames (f0 / last are idle).
func _act_frame(c: Dictionary) -> int:
	var a: Array = ACTS.get(act_kind, ACTS["sing"])
	var lo := mini(int(a[1]), int(c["frames"]) - 1)
	var hi := mini(int(a[2]), int(c["frames"]) - 1)
	if reduced_motion or capture_still or hi <= lo:
		return lo
	var n := hi - lo
	var i := int(floor(_anim_t * float(c["fps"]) * 0.6)) % (2 * n)
	return lo + (i if i <= n else 2 * n - i)

## Act props over the sprite (code-drawn): the crane string, the scarf; sing has its note emote.
func _draw_act(dst: Rect2) -> void:
	var w := dst.size.x
	var top := dst.position
	match act_kind:
		"wrap":
			var y := top.y + dst.size.y * 0.47
			var cx := top.x + w * 0.5
			var col := Color(0.86, 0.3, 0.38)
			draw_rect(Rect2(Vector2(cx - w * 0.14, y), Vector2(w * 0.28, w * 0.06)), col)
			draw_rect(Rect2(Vector2(cx + w * 0.04, y + w * 0.04), Vector2(w * 0.06, w * 0.16)), col.darkened(0.1))
			for i in 3:
				draw_line(Vector2(cx - w * 0.12 + i * w * 0.09, y), Vector2(cx - w * 0.12 + i * w * 0.09, y + w * 0.06), Color(1, 0.85, 0.85), 1.5)
		"show":
			# round O P3 8: the seasonal piece held up beside her (a little gold-rimmed card / star)
			var c := Vector2(top.x + w * 0.7, top.y + dst.size.y * 0.3 + sin(act_t * 2.0) * 1.5)
			var pts := PackedVector2Array()
			for i in 10:
				pts.append(c + Vector2.from_angle(-PI / 2.0 + TAU * i / 10.0) * (w * (0.09 if i % 2 == 0 else 0.04)))
			draw_colored_polygon(pts, Color(0.98, 0.42, 0.36))
			pts.append(pts[0])
			draw_polyline(pts, Color(0.78, 0.56, 0.16), 1.4)
		"sing":
			# round O P1 1: notes float up beside her while she sings (a visible, distinct pose)
			for i in 3:
				var ph := fmod(act_t * 0.5 + i / 3.0, 1.0)
				var nx := top.x + w * (0.78 if i % 2 == 0 else 0.16) + sin(act_t * 2.0 + i) * 2.0
				var ny := top.y + dst.size.y * (0.34 - ph * 0.2) - i * 3.0
				var r := w * 0.045
				var nc := Color(0.55, 0.36, 0.62, clampf(1.6 - ph * 1.4, 0.4, 1.0))
				draw_circle(Vector2(nx, ny + r * 3.2), r, nc)
				draw_line(Vector2(nx + r * 0.9, ny + r * 3.0), Vector2(nx + r * 0.9, ny), nc, maxf(1.5, r * 0.45))
				draw_line(Vector2(nx + r * 0.9, ny), Vector2(nx + r * 2.6, ny + r * 1.2), nc, maxf(1.5, r * 0.45))
		"hang":
			var hx := top.x + w * 0.66
			var hy := top.y + dst.size.y * 0.12
			draw_line(Vector2(hx, hy), Vector2(hx, hy + dst.size.y * 0.42), Color(0.55, 0.42, 0.36), 1.2)
			var cols := [Color(0.95, 0.55, 0.6), Color(0.6, 0.75, 0.95), Color(0.98, 0.85, 0.45)]
			for i in 3:
				var c := Vector2(hx, hy + dst.size.y * (0.12 + i * 0.12))
				var sw := sin(act_t * 2.0 + i) * 2.0
				draw_colored_polygon(PackedVector2Array([c + Vector2(-7 + sw, 0), c + Vector2(0, -4), c + Vector2(7 + sw, 0), c + Vector2(0, 3)]), cols[i])

func is_delighted() -> bool:
	return _oneshot == "delight"

func is_shy() -> bool:
	return _oneshot == "shy"

func is_bouncing() -> bool:
	return _oneshot == "bounce"

func clear_oneshot() -> void:
	act_kind = ""
	if _oneshot == "":
		return
	_oneshot = ""
	_anim_t = 0.0
	_update_frame()

func _oneshot_finished() -> bool:
	if act_kind != "":
		return false   # round O: the act holds until end_act()
	if _oneshot == "" or sprites == null:
		return true
	var c := sprites.exact_clip(outfit, _oneshot, facing)
	if c.is_empty():
		return true
	if bool(c.get("loop", false)):
		return false
	var frames := maxi(int(c.get("frames", 1)), 1)
	var fps := maxf(float(c.get("fps", 8.0)), 0.01)
	return _anim_t >= (float(frames) / fps) + _oneshot_hold

func sheet_state() -> String:
	if _oneshot != "":
		return _oneshot
	match mode:
		Mode.WALK:
			return "walk"
		Mode.POSE:
			var p := str(_ix.get("pose", "")).to_lower()
			return p if p in AsaSpriteSet.STATES else "idle"
	return "idle"

# ---------------------------------------------------------------- commands

## Put Asa on a tile (snapped to the nearest walkable one). Ends any interaction.
func place_at(t: Vector2i, f := "") -> void:
	if t != tile:
		UiFade.mark("asa_place")
	clear_oneshot()
	_end_interaction("relocated")
	_wps.clear()
	_wp_i = 0
	var w := pathfinder.nearest_walkable(t)
	if w.x < 0:
		w = Vector2i(clampi(t.x, 0, maxi(pathfinder.size.x - 1, 0)), clampi(t.y, 0, maxi(pathfinder.size.y - 1, 0)))
	tile = w
	pos_g = Vector2(w) + Vector2(0.5, 0.5)
	if AsaFacing.is_valid(f):
		facing = f
	mode = Mode.IDLE
	position = Iso.grid_to_local(pos_g + work_visual_shift())
	_set_anim("IDLE", true)
	_update_depth(true)

## Walk toward a tile. Unreachable/blocked targets go to the closest reachable tile
## (walk_planned reports reachable=false). Returns the plan dictionary.
func walk_to(target: Vector2i) -> Dictionary:
	if act_kind != "":
		end_act()   # round O: walking off ends the act
	if _oneshot in LOOP_ONESHOTS:
		clear_oneshot()   # a looping floor pose (teddy) ends when she gets up to walk
	_end_interaction("interrupted")
	_walk_target = target
	var plan := pathfinder.plan(_replan_start(), target)
	walk_planned.emit(target, plan["goal"], plan["reachable"])
	_set_path(plan["path"])
	return plan

## Walk to a placement's (rotated) approach spot and play its pose. Tapping the furniture Asa
## is already posing on makes her get up. Returns false when the placement is not interactive
## or no spot is reachable (CANCELLED/unreachable is emitted for the latter, ADR-007).
## [allow_work] false: a desk chair is just a seat (meal / evening sit), not the desk-work pose.
func interact(placement_id: String, allow_work := true) -> bool:
	if _oneshot in LOOP_ONESHOTS:
		clear_oneshot()
	if mode == Mode.POSE and interaction_placement() == placement_id:
		_end_interaction("toggled")
		return true
	var node = room.placement_node(placement_id)
	if node == null:
		return false
	var spots := AsaSpots.world_spots(node.placement, node.def, node.meta)
	if AsaWork.can_work(room, node):
		spots = AsaWork.work_spots(room, node)
		if not allow_work:
			# a desk chair used as a plain seat: same side / back approach (its default
			# approach tile is the desk), but the SIT pose facing the desk, no desk work
			var plain := []
			for sp in spots:
				var d: Dictionary = (sp as Dictionary).duplicate()
				d["pose"] = "SIT"
				d["deskSeat"] = true
				plain.append(d)
			spots = plain
	if spots.is_empty():
		return false
	var kind := str(spots[0]["kind"])
	_end_interaction("interrupted")
	var best := _best_spot(spots)
	if best.is_empty():
		interaction.emit(placement_id, kind, "CANCELLED", "unreachable")
		return false
	var spot: Dictionary = best["spot"]
	_ix = {"placementId": placement_id, "kind": kind, "spot": spot, "pose": str(spot["pose"]),
		"rect": node.tile_rect, "sig": _placement_sig(node), "onFurniture": false}
	var sh = node.def.get("seatHeightPx", node.meta.get("seatHeightPx"))
	if sh != null:
		_ix["seatHeightPx"] = float(sh)
	# narrow seats: per-rotation screen-px nudge that centres her hips on the painted cushion
	var nudge = node.meta.get("seatNudgePx")
	var rot := int(node.placement.get("rotation", 0)) & 3
	if typeof(nudge) == TYPE_ARRAY and nudge.size() == 4 and typeof(nudge[rot]) == TYPE_ARRAY and nudge[rot].size() == 2:
		_ix["seatNudge"] = Vector2(float(nudge[rot][0]), float(nudge[rot][1]))
	var sb = node.meta.get("sitBias")
	if typeof(sb) == TYPE_ARRAY and sb.size() == 4:
		_ix["sitBias"] = int(sb[rot])
	var sn = node.meta.get("sleepNudgePx")
	if typeof(sn) == TYPE_ARRAY and sn.size() == 4 and typeof(sn[rot]) == TYPE_ARRAY and sn[rot].size() == 2:
		_ix["sleepNudge"] = Vector2(float(sn[rot][0]), float(sn[rot][1]))
	# beds: painted r2/r3 keep the pillow at the back like r0/r1, so the sleep clip facing comes
	# from the manifest per rotation (`sleepFacing`) instead of the approach side
	var sf = node.meta.get("sleepFacing")
	if typeof(sf) == TYPE_ARRAY and sf.size() == 4 and AsaFacing.is_valid(str(sf[rot])):
		_ix["sleepFacing"] = str(sf[rot])
	_walk_target = spot["tile"]
	_set_path(best["path"])
	return true

## Stop: leave a pose (FINISHED) or cancel an approach (CANCELLED) and stop at the next tile centre.
func stop() -> void:
	if _oneshot in LOOP_ONESHOTS:
		clear_oneshot()
	_end_interaction("stopped")
	if mode == Mode.WALK and _wp_i < _wps.size():
		_wps.resize(_wp_i + 1)

var _last_draw: Array = []   # [texture, dst, region] of the last frame drawn (held while loading)
var held_frames := 0

func set_outfit(o: String) -> void:
	var u := o.to_upper()
	if u == "" or u == outfit:
		return
	outfit = u
	if sprites != null and sprites.ok:
		sprites.release_except(u)   # wave 1 perf: only the worn outfit + default stay in memory
		sprites.pin_outfit(u)       # round E: idle + walk of the worn outfit never leave the LRU
		sprites.prefetch_pinned()
	if _oneshot != "" and not has_own_clip(_oneshot):
		clear_oneshot()   # never borrow another outfit's one-shot strip
	_frame_key = ""
	queue_redraw()

## True when the current outfit has its own strip for [state] (no fallback to the default outfit).
func has_own_clip(state: String, f := "") -> bool:
	if sprites == null or not sprites.ok:
		return false
	var clips: Dictionary = sprites.outfits.get(sprites.outfit_key(outfit), {})
	return clips.has(sprites.clip_key(state, f if AsaFacing.is_valid(f) else facing))

func set_reduced_motion(on: bool) -> void:
	reduced_motion = on
	_frame_key = ""
	queue_redraw()

## Re-read walkability after scene.load/scene.patch and re-plan mid-walk.
func on_layout_changed() -> void:
	pathfinder.set_from_room(room)
	if not _ix.is_empty():
		var node = room.placement_node(interaction_placement())
		var moved: bool = node == null or _placement_sig(node) != _ix["sig"]
		if mode == Mode.POSE:
			if moved:
				_end_interaction("layout_changed")
		elif moved:
			if node == null:
				_cancel_approach("removed")
			else:
				var pid := interaction_placement()
				_cancel_approach("moved", false)
				if not interact(pid):
					stop()
				return
		else:
			var best := _best_spot([_ix["spot"]])
			if best.is_empty():
				_cancel_approach("unreachable")
			else:
				_set_path(best["path"])
				return
	if mode == Mode.WALK and _ix.is_empty():
		var plan := pathfinder.plan(_replan_start(), _walk_target)
		walk_planned.emit(_walk_target, plan["goal"], plan["reachable"])
		_set_path(plan["path"])
	elif mode == Mode.IDLE and not pathfinder.walkable(tile):
		place_at(tile, facing)

# ---------------------------------------------------------------- simulation

func tick(delta: float) -> void:
	_anim_t += delta
	if act_kind != "":
		act_t += delta
		queue_redraw()
	if _oneshot != "" and _oneshot_finished():
		clear_oneshot()
	match mode:
		Mode.WALK:
			if reduced_motion:
				_jump_to_goal()
			else:
				_advance(delta)
		Mode.POSE:
			_pose_t += delta
			var limit := float(pose_timeout.get(str(_ix.get("pose", "")), 0.0))
			if limit > 0.0 and _pose_t >= limit:
				_end_interaction("timeout")
			elif str(_ix.get("pose", "")) == "WORK":
				_apply_work_visuals()
	position = Iso.grid_to_local(pos_g + work_visual_shift())
	_update_depth()
	_update_frame()
	_tick_life(delta)

func _tick_life(delta: float) -> void:
	if reduced_motion:
		return
	life_t += delta
	if _squash_t > 0.0:
		_squash_t = maxf(0.0, _squash_t - delta)
	if _tilt_t > 0.0:
		_tilt_t = maxf(0.0, _tilt_t - delta)
	if _hop_t > 0.0:
		_hop_t = maxf(0.0, _hop_t - delta)
	if breathing() or _squash_t > 0.0 or _tilt_t > 0.0 or _hop_t > 0.0:
		queue_redraw()

func breathing() -> bool:
	return not reduced_motion and mode != Mode.WALK and sheet_state() in ["idle", "sit", "read", "work", "sleep", "teddy"]

## Tap juice: a quick squash-and-stretch (returns false with reduced motion).
func squash() -> bool:
	if reduced_motion:
		return false
	_squash_t = SQUASH_TIME
	queue_redraw()
	return true

## A short curious head tilt (whole body, around the feet, a few degrees).
func tilt(dir := 1.0) -> bool:
	if reduced_motion or mode == Mode.WALK:
		return false
	_tilt_t = TILT_TIME
	_tilt_dir = signf(dir) if dir != 0.0 else 1.0
	queue_redraw()
	return true

## A tiny happy hop in place (idle only).
func hop() -> bool:
	if reduced_motion or mode != Mode.IDLE:
		return false
	_hop_t = 0.42
	queue_redraw()
	return true

## Scale / rotation / lift of the body right now (feet stay put).
func life_transform() -> Dictionary:
	var sc := Vector2.ONE
	var rot := 0.0
	var lift := 0.0
	if reduced_motion:
		return {"scale": sc, "rot": rot, "lift": lift}
	if breathing():
		var b := sin(life_t * TAU * BREATH_HZ) * BREATH_AMP
		sc = Vector2(1.0 - b * 0.4, 1.0 + b)
	if _squash_t > 0.0:
		var k := 1.0 - _squash_t / SQUASH_TIME          # 0 -> 1
		sc *= Vector2.ONE * (1.0 + sin(k * PI) * POP_SCALE)
	if _tilt_t > 0.0:
		var k2 := 1.0 - _tilt_t / TILT_TIME
		rot = sin(k2 * PI) * TILT_RAD * _tilt_dir
	if _hop_t > 0.0:
		var k3 := 1.0 - _hop_t / 0.42
		lift = sin(k3 * PI) * 9.0
	return {"scale": sc, "rot": rot, "lift": lift}

func _advance(delta: float) -> void:
	var remaining := speed * delta
	while remaining > 1e-9 and _wp_i < _wps.size():
		var target := _wps[_wp_i]
		var d := target - pos_g
		var dist := d.length()
		if dist > 1e-9:
			_set_facing(AsaFacing.from_vector(d, facing))
		if dist <= remaining:
			pos_g = target
			remaining -= dist
			_wp_i += 1
			_set_tile(Vector2i(floori(target.x), floori(target.y)))
		else:
			pos_g += d / dist * remaining
			remaining = 0.0
	if _wp_i >= _wps.size():
		_on_arrived()

## Reduced motion (a11y, sprite spec §2.2): no walking at all. Asa appears at the goal tile on the next
## tick, facing along the last path segment, then arrives normally (interaction poses still start).
## A held walk frame sliding across the floor would read as gliding, so we never show it.
func _jump_to_goal() -> void:
	if _wp_i < _wps.size():
		var last := _wps[-1]
		var prev := _wps[-2] if _wps.size() >= 2 else pos_g
		if last.distance_to(prev) > 1e-9:
			_set_facing(AsaFacing.from_vector(last - prev, facing))
		pos_g = last
		_set_tile(Vector2i(floori(last.x), floori(last.y)))
		_wp_i = _wps.size()
	_on_arrived()

func _on_arrived() -> void:
	_wps.clear()
	_wp_i = 0
	if not _ix.is_empty() and tile == _ix["spot"]["tile"]:
		_enter_pose()
		return
	if not _ix.is_empty():
		_cancel_approach("unreachable")
	mode = Mode.IDLE
	_set_anim("IDLE")
	arrived.emit(tile)

func _enter_pose() -> void:
	var spot: Dictionary = _ix["spot"]
	var pose := str(_ix["pose"])
	var seat: Vector2i = spot["tile"] + AsaFacing.vec(spot["facing"])
	if pose == "WORK" or bool(spot.get("deskSeat", false)):
		var chair0 = room.placement_node(interaction_placement())
		seat = AsaWork.seat_tile_of(chair0)
	var on_furn: bool = pose in ON_FURNITURE and (_ix["rect"] as Rect2i).has_point(seat)
	_ix["onFurniture"] = on_furn
	mode = Mode.POSE
	_pose_t = 0.0
	if on_furn:
		var r := Rect2(_ix["rect"])
		# SLEEP lies centred on the bed along its long axis; SIT / WORK use the seat cell
		pos_g = r.get_center() if pose == "SLEEP" else Vector2(seat) + Vector2(0.5, 0.5)
		_ix["axis"] = Vector2(1, 0) if r.size.x >= r.size.y else Vector2(0, 1)
		if pose == "WORK":
			var chair = room.placement_node(interaction_placement())
			seat = AsaWork.seat_tile_of(chair)
			pos_g = Vector2(seat) + Vector2(0.5, 0.5)
			_set_facing(AsaWork.sit_facing_of(chair))     # always faces the desk, not the approach
			_prepare_work(chair)
		elif bool(spot.get("deskSeat", false)):
			_set_facing(AsaWork.sit_facing_of(room.placement_node(interaction_placement())))
		elif pose == "SLEEP" and _ix.has("sleepFacing"):
			_set_facing(_ix["sleepFacing"])               # head on the painted pillow (manifest)
		else:
			_set_facing(AsaFacing.opposite(spot["facing"]))  # turns around and sits / lies down
	else:
		_set_facing(spot["facing"])                       # faces the furniture (READ, others)
	position = Iso.grid_to_local(pos_g + work_visual_shift())
	_set_anim(pose if pose in AsaSpots.POSE_KINDS or pose == "WORK" else "USE")
	if pose == "WORK":
		_apply_work_visuals()
	_update_depth(true)
	interaction.emit(_ix["placementId"], _ix["kind"], "STARTED", "")

## Leaves a pose (FINISHED) or cancels an approach (CANCELLED). No-op without an interaction.
func _end_interaction(reason: String) -> void:
	if _ix.is_empty():
		return
	if mode != Mode.POSE:
		_cancel_approach(reason)
		return
	var ix := _ix
	if str(ix.get("pose", "")) == "WORK":
		_clear_work_visuals(ix)
	_ix = {}
	var spot_tile: Vector2i = ix["spot"]["tile"]
	var back := spot_tile if pathfinder.walkable(spot_tile) else pathfinder.nearest_walkable(spot_tile)
	if back.x < 0:
		back = tile
	tile = back
	pos_g = Vector2(back) + Vector2(0.5, 0.5)
	position = Iso.grid_to_local(pos_g + work_visual_shift())
	mode = Mode.IDLE
	_set_facing(ix["spot"]["facing"])
	_set_anim("IDLE", true)
	_update_depth(true)
	interaction.emit(ix["placementId"], ix["kind"], "FINISHED", reason)

func _cancel_approach(reason: String, emit_event := true) -> void:
	if _ix.is_empty() or mode == Mode.POSE:
		return
	var ix := _ix
	_ix = {}
	if emit_event:
		interaction.emit(ix["placementId"], ix["kind"], "CANCELLED", reason)

## Best reachable spot: shortest path, then declaration order. {} if none.
func _best_spot(spots: Array) -> Dictionary:
	var start := _replan_start()
	var best := {}
	for s in spots:
		var t: Vector2i = s["tile"]
		if not pathfinder.walkable(t):
			continue
		var p := pathfinder.find_path(start, t)
		if p.is_empty():
			continue
		if best.is_empty() or p.size() < (best["path"] as Array).size():
			best = {"spot": s, "path": p}
	return best

## Tile to plan from: the tile under Asa's feet if walkable, else the last reached tile,
## else the nearest walkable tile.
func _replan_start() -> Vector2i:
	if mode == Mode.POSE:
		return tile
	var under := Vector2i(floori(pos_g.x), floori(pos_g.y))
	if pathfinder.walkable(under):
		return under
	if pathfinder.walkable(tile):
		return tile
	return pathfinder.nearest_walkable(under)

func _set_path(path: Array[Vector2i]) -> void:
	_wps.clear()
	_wp_i = 0
	for t in path:
		_wps.append(Vector2(t) + Vector2(0.5, 0.5))
	# Already standing on (or moving along the first segment of) the path: skip its first point
	# so a re-plan does not make Asa step back.
	if _wps.size() >= 1 and pos_g.distance_to(_wps[0]) < 1e-6:
		_wp_i = 1
	elif _wps.size() >= 2 and _on_segment(pos_g, _wps[0], _wps[1]):
		_wp_i = 1
	if _wp_i >= _wps.size():
		if _wps.size() > 0:
			_set_tile(Vector2i(floori(_wps[-1].x), floori(_wps[-1].y)))
		_wps.clear()
		_wp_i = 0
		mode = Mode.WALK
		_on_arrived()
		return
	mode = Mode.WALK
	_set_anim("WALK")

static func _on_segment(p: Vector2, a: Vector2, b: Vector2) -> bool:
	var ab := b - a
	var l2 := ab.length_squared()
	if l2 < 1e-12:
		return false
	var t := (p - a).dot(ab) / l2
	return t > 0.0 and t < 1.0 and (a + ab * t).distance_to(p) < 1e-4

static func _placement_sig(node) -> Array:
	return [node.tile_rect, node.rotation_q, node.furniture_id]

# ---------------------------------------------------------------- state + depth + frames

func _set_tile(t: Vector2i) -> void:
	if t != tile:
		tile = t
		state_changed.emit(anim, facing, tile)

func _set_facing(f: String) -> void:
	if f != facing and AsaFacing.is_valid(f):
		facing = f
		state_changed.emit(anim, facing, tile)
		queue_redraw()

func _set_anim(a: String, force := false) -> void:
	if a != anim or force:
		anim = a
		_anim_t = 0.0
		_frame_key = ""
		state_changed.emit(anim, facing, tile)
		queue_redraw()

## Re-registers the depth rect only when its relation to integer-aligned rects can change
## (floor/ceil of its edges) or the pose changes; DepthSort re-sorts lazily once per frame.
func _update_depth(force := false) -> void:
	if room == null:
		return
	var r := depth_rect()
	var b := depth_bias()
	var sig := [floori(r.position.x), ceili(r.end.x), floori(r.position.y), ceili(r.end.y), b, mode]
	if force or sig != _depth_sig:
		_depth_sig = sig
		room.update_entity_rect(self, r, b)

## Tile-space shift toward the desk while working (visual only; pos_g / tile stay on the seat).
func work_visual_shift() -> Vector2:
	if mode != Mode.POSE or str(_ix.get("pose", "")) != "WORK":
		return Vector2.ZERO
	return Vector2(AsaFacing.vec(facing)) * float(_ix.get("workOffsetTiles", AsaWork.OFFSET_DEFAULT))

## Explicit painter's order vs the chair she sits on and the desk she faces (overrides sortBias).
func depth_order() -> Dictionary:
	if mode != Mode.POSE or str(_ix.get("pose", "")) != "WORK" or room == null:
		return {}
	var depth: Dictionary = _ix.get("workDepth", AsaWork.default_depth(facing))
	var chair = room.placement_node(interaction_placement())
	var desk = room.placement_node(str(_ix.get("deskId", "")))
	var after := []
	var before := []
	for token in depth.get("after", []):
		if str(token) == "chair" and chair != null:
			after.append(chair)
		elif str(token) == "desk" and desk != null:
			after.append(desk)
	for token in depth.get("before", []):
		if str(token) == "chair" and chair != null:
			before.append(chair)
		elif str(token) == "desk" and desk != null:
			before.append(desk)
	if after.is_empty() and before.is_empty():
		return {}
	return {"after": after, "before": before}

func _prepare_work(chair) -> void:
	var desk = AsaWork.desk_at(room, AsaWork.front_tile_of(chair))
	if desk != null:
		_ix["deskId"] = str(desk.placement_id)
	var wc := sprites.exact_clip(outfit, "work", facing) if sprites != null and sprites.ok else {}
	_ix["workOffsetTiles"] = float(wc.get("workOffsetTiles", AsaWork.OFFSET_DEFAULT))
	_ix["workDepth"] = (wc["depth"] as Dictionary).duplicate(true) if wc.has("depth") else AsaWork.default_depth(facing)

func _apply_work_visuals() -> void:
	if room == null:
		return
	var chair = room.placement_node(interaction_placement())
	if chair != null and chair.has_method("set_visual_offset_tiles"):
		chair.set_visual_offset_tiles(work_visual_shift())
	# review round Q UX P2: keep the laptop (or any desk-surface prop) visible during a work
	# session — hiding it left the desk bare in work_block_session. The chair still follows her.
	var desk = room.placement_node(str(_ix.get("deskId", "")))
	for n in AsaWork.laptops_on_desk(room, desk):
		n.visible = true
	_ix["hiddenLaptops"] = []

func _clear_work_visuals(ix: Dictionary) -> void:
	if room == null:
		return
	var chair = room.placement_node(str(ix.get("placementId", "")))
	if chair != null and chair.has_method("set_visual_offset_tiles"):
		chair.set_visual_offset_tiles(Vector2.ZERO)
	for pid in ix.get("hiddenLaptops", []):
		var n = room.placement_node(str(pid))
		if n != null:
			n.visible = true

func current_clip() -> Dictionary:
	if sprites == null or not sprites.ok:
		return {}
	if _oneshot != "":
		var exact := sprites.exact_clip(outfit, _oneshot, facing)
		if not exact.is_empty():
			return exact
	return sprites.clip(outfit, sheet_state(), facing)

func frame_index() -> int:
	if reduced_motion or (capture_still and mode != Mode.WALK):
		return 0
	var c := current_clip()
	if c.is_empty():
		return int(floor(_anim_t * 8.0)) if mode == Mode.WALK else 0
	if act_kind != "":
		return _act_frame(c)
	return AsaSpriteSet.frame_index(c, _anim_t)

func _update_frame() -> void:
	var key := "%s|%s|%s|%d" % [outfit, sheet_state(), facing, frame_index()]
	if key != _frame_key:
		_frame_key = key
		queue_redraw()

func _draw() -> void:
	var lt := life_transform()
	if lt["scale"] != Vector2.ONE or lt["rot"] != 0.0 or lt["lift"] != 0.0:
		draw_set_transform(Vector2(0, -lt["lift"]), lt["rot"], lt["scale"])
	var c := current_clip()
	if not c.is_empty() and c.get("texture") != null:
		var i := frame_index()
		var s := sprites.display_scale
		var reg := AsaSpriteSet.frame_region(c, i)
		var off := sit_offset() if str(c.get("state", "")) in ["sit", "work"] else (sleep_offset() if str(c.get("state", "")) == "sleep" else Vector2.ZERO)
		var dst := Rect2(off - c["anchor"] * s, reg.size * s)
		draw_texture_rect_region(c["texture"], dst, reg)
		_last_draw = [c["texture"], dst, reg]
		if act_kind != "":
			_draw_act(dst)
		return
	if not c.is_empty() and _last_draw.size() == 3 and _last_draw[0] != null:
		# round E: the new strip is still loading on a thread: keep the last frame up
		held_frames += 1
		draw_texture_rect_region(_last_draw[0], _last_draw[1], _last_draw[2])
		return
	_draw_placeholder()

## Neutral pastel capsule (not Asa art): body + head, a dot marking the facing, pose shapes.
func _draw_placeholder() -> void:
	var body: Color = OUTFIT_COLORS.get(outfit, OUTFIT_COLORS["DEFAULT"])
	var head := Color(1.0, 0.88, 0.82)
	var ink := Color(0.40, 0.30, 0.40, 0.85)
	var dir := Iso.grid_to_local(Vector2(AsaFacing.vec(facing))).normalized()
	var st := sheet_state()
	var on_furn: bool = mode == Mode.POSE and _ix.get("onFurniture", false)
	var lift := 0.0
	if on_furn:
		lift = seat_height() if str(_ix.get("pose", "")) in ["SIT", "WORK"] else float(PLACEHOLDER_LIFT.get(str(_ix.get("pose", "")), 0.0))
	_ellipse(Vector2(0, 0), Vector2(22, 9), Color(0.35, 0.25, 0.35, 0.22))
	if st == "sleep":
		var axis := Iso.grid_to_local(_ix.get("axis", Vector2(1, 0))).normalized()
		if axis.y < 0.0:
			axis = -axis
		var base := Vector2(0, -lift - 12)
		_capsule(base - axis * 26.0, base + axis * 18.0, 13.0, body)
		draw_circle(base + axis * 30.0 + Vector2(0, -4), 13.0, head)
		draw_circle(base + axis * 30.0 + Vector2(0, -4) + dir * 6.0, 2.2, ink)
		return
	var bob := 0.0
	if mode == Mode.WALK and not reduced_motion:
		bob = -absf(sin(_anim_t * TAU * 1.6)) * 4.0
	var foot := Vector2(0, -lift + bob)
	var body_h := 52.0 if st in ["sit", "work"] else 88.0
	var top := foot + Vector2(0, -body_h)
	_capsule(foot + Vector2(0, -16), top, 19.0, body)
	var head_c := top + Vector2(0, -22)
	draw_circle(head_c, 20.0, head)
	var front := facing == "E" or facing == "S"
	draw_circle(head_c + dir * 12.0, 3.2 if front else 5.0, ink if front else body.darkened(0.25))
	if st == "read":
		var bk := top + Vector2(0, 30) + dir * 20.0
		draw_rect(Rect2(bk - Vector2(9, 7), Vector2(18, 14)), Color(0.55, 0.78, 0.70))

func _capsule(a: Vector2, b: Vector2, r: float, col: Color) -> void:
	draw_line(a, b, col, r * 2.0)
	draw_circle(a, r, col)
	draw_circle(b, r, col)

func _ellipse(c: Vector2, r: Vector2, col: Color) -> void:
	var pts := PackedVector2Array()
	for i in 20:
		var a := TAU * i / 20.0
		pts.append(c + Vector2(cos(a) * r.x, sin(a) * r.y))
	draw_colored_polygon(pts, col)
