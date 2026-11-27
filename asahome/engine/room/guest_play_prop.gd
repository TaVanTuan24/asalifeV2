## Review round J (item 4 / UX U1): the guest play happens IN the room, beside the guest. Driven by
## the GuestPlay clock (its t / land_s / second beat), in the guest node's local (room) space:
##  ball (puppy, rabbit/hop uses the carrot): the approved ball floor prop rolls in from Asa's side,
##        lands on the beat, and the guest chases it a few px and back.
##  ribbon (cat): the approved ribbon v2 (8 frames at 8 fps, anchor [20,8] on the pivot) hangs
##        from the approved wand (tipAnchor [62,8]) and swings over the cat at scale 1.0 (the
##        manifest's scale); the cat paws up at the low point. Code-drawn only if the art is missing.
##  hop (rabbit) / whistle (bird) / wheel (hamster) / pots (squirrel): the guest hops along in
##        short arcs on the beat; music notes or the acorn as the small world cue.
## [offset()] is the guest's play offset (RoomGuests.play_off), [paw()] a 0..1 lift for the pose.
class_name GuestPlayProp
extends Node2D

var play: GuestPlay
var guest_pos := Vector2.ZERO
var side := 1.0                     # +1: the prop comes from the right of the guest (toward Asa)
var ball: TreatProp = null
var reduced_motion := false
var chases := 0                     # tests: frames the guest moved after the ball

static func make(p_play: GuestPlay, at: Vector2, p_side: float) -> GuestPlayProp:
	var n := GuestPlayProp.new()
	n.name = "GuestPlayProp"
	n.play = p_play
	n.guest_pos = at
	n.side = 1.0 if p_side >= 0.0 else -1.0
	if p_play.mode in ["ball", "hop", "pots"]:
		n.ball = TreatProp.make({"ball": "ball", "hop": "carrot", "pots": "acorn"}[p_play.mode], 22.0)
		n.add_child(n.ball)
	return n

func _t() -> float:
	return play.t if play != null and is_instance_valid(play) else 0.0

func _land() -> float:
	return play.land_s if play != null and is_instance_valid(play) else 1.5

func _process(_delta: float) -> void:
	if play == null or not is_instance_valid(play):
		return
	if ball != null:
		ball.position = ball_pos()
	queue_redraw()

## Where the floor prop is now (room-local).
func ball_pos() -> Vector2:
	var t := _t()
	var land := _land()
	match play.mode:
		"ball":
			var from := guest_pos + Vector2(70.0 * side, 6.0)
			var to := guest_pos + Vector2(-26.0 * side, 4.0)
			var u := clampf(t / land, 0.0, 1.0)
			var p := from.lerp(to, u)
			# round M P1 5: the fake-out dips the real ball toward the floor and back up
			p.y -= 34.0 * sin(PI * u) * (1.0 - 0.85 * play.fake_dip(t)) if not reduced_motion else 0.0
			if t > land:   # rolls on a little, the guest after it
				p += Vector2(-10.0 * side, 0) * clampf((t - land) / 0.5, 0.0, 1.0)
			return p
		"hop":
			# round M P1 5: the carrot bobs down on the fake-out (and the bunny does not hop for it)
			return guest_pos + Vector2(-30.0 * side, 4.0 + 8.0 * play.fake_dip(t))
		"pots":
			return guest_pos + Vector2(28.0 * side, 4.0)
	return guest_pos

## The guest's play offset now (room-local px): a chase, a paw lift or short hops.
func offset() -> Vector2:
	if play == null or not is_instance_valid(play) or reduced_motion:
		return Vector2.ZERO
	var t := _t()
	var land := _land()
	match play.mode:
		"ball":
			if t <= land:
				return Vector2(4.0 * side * sin(t * 9.0), 0)   # wiggles, ready
			var u := clampf((t - land) / 0.6, 0.0, 1.0)
			chases += 1
			return Vector2(-22.0 * side * sin(PI * u * 0.5), 0)
		"ribbon":
			return Vector2(0, -6.0 * paw())
		"hop", "whistle", "wheel":
			# round M P1 5: the hops follow the real beat (faster after the tempo change)
			var ph: float = play.beat_phase(t) if play.mode != "hop" else fmod(t, land / 2.0) / (land / 2.0)
			var hop := sin(PI * ph)
			var along := (t / maxf(0.1, GuestPlay.PLAY_S)) * 18.0
			return Vector2(along * -side, -10.0 * hop)
		"pots":
			return Vector2(0, -3.0 * absf(sin(t * 6.0)))
	return Vector2.ZERO

## Cat: 0..1 paw lift, highest as the ribbon swings to its low point.
func paw() -> float:
	if play == null or not is_instance_valid(play) or play.mode != "ribbon":
		return 0.0
	var land := _land()
	var a := sin(TAU * (_t() - land) / (land * 2.0) + PI * 0.5)
	return clampf(a, 0.0, 1.0)

## Review round J ART (approved): guest_play_items_v2.json (scale 1.0).
const RIBBON_DIR := "res://assets/guest_play/"
const RIBBON_ANCHOR := Vector2(20, 8)
const WAND_TIP := Vector2(62, 8)
const RIBBON_FPS := 8.0
const RIBBON_SCALE := 1.0
const PIVOT_UP := 104.0             # pivot above the guest's feet: the pompom (68 px down) meets the cat's head
static var _ribbon: Array = []      # 8 Texture2D (empty = missing -> code-drawn)
static var _wand: Texture2D = null
static var _ribbon_tried := false
var ribbon_sprites_drawn := 0       # tests

static var live := 0
static func ribbon_idle() -> bool:
	return live <= 0 and not _ribbon.is_empty()

static func release_ribbon() -> void:
	for t in _ribbon + [_wand]:
		if t != null:
			TextureLedger.forget((t as Texture2D).resource_path)
	_ribbon = []
	_wand = null
	_ribbon_tried = false

func _enter_tree() -> void:
	live += 1

func _exit_tree() -> void:
	live -= 1

static func ribbon_art() -> Array:
	if not _ribbon_tried:
		_ribbon_tried = true
		TextureLedger.register_evictor("GuestPlayRibbon", "props", GuestPlayProp.ribbon_idle, GuestPlayProp.release_ribbon)
		var fr: Array = []
		for i in 8:
			var t := RoomXmasArt._tex_at(RIBBON_DIR + "guest_play_ribbon_v2_f%d.png" % i, "props")
			if t != null:
				fr.append(t)
		_wand = RoomXmasArt._tex_at(RIBBON_DIR + "guest_play_ribbon_wand.png", "props")
		_ribbon = fr if fr.size() == 8 and _wand != null else []
	return _ribbon

func _swing_a(t: float) -> float:
	if reduced_motion:
		return 0.0
	# 0 at the low point (t = land_s), +-0.9 rad at the ends of the swing; round M P1 5: the
	# fake-out swings it down toward the low point for a moment
	return play.ribbon_angle(t) * (1.0 - play.fake_dip(t))

## Room-local pivot of the ribbon (the wand's tip).
## [ribbon_target] (room-local, set by RoomRoundF from the guest's drawn box): where the pompom
## hangs at the low point (the cat's face, a little toward Asa); the pivot is 68 px above it.
var ribbon_target := Vector2.INF
func ribbon_pivot() -> Vector2:
	if ribbon_target != Vector2.INF:
		return ribbon_target - Vector2(0, 68.0 * RIBBON_SCALE)
	return guest_pos + Vector2(26.0 * side, -PIVOT_UP)

## Review round M P1 5: the twists show in the room too: a "2" ring over the guest for the second
## beat (cat ribbon, rabbit hop, puppy ball) that fills as it comes, and amber "faster" chevrons
## by the guest once the tempo changed (bird, hamster).
var beat2_room := 0   # tests
var tempo_room := 0   # tests
func _room_cues(t: float) -> void:
	if not play.marks:
		return
	var over := guest_pos + Vector2(-22.0 * side, -58.0)
	if play.land2_s > 0.0 and play.mode in ["ball", "ribbon", "hop"] and t < play.land2_s + 0.3:
		beat2_room += 1
		var near := clampf(1.0 - absf(t - play.land2_s) / 0.6, 0.0, 1.0) if t > play.land_s else 0.0
		draw_circle(over, 9.0, Color(1, 1, 1, 0.92))
		draw_arc(over, 9.0, 0, TAU, 22, Color(0.95, 0.4, 0.6, 0.65 + near * 0.35), 2.2, true)
		if near > 0.0:
			draw_circle(over, 7.0 * near, Color(0.95, 0.4, 0.6, 0.85))
		draw_string(ThemeDB.fallback_font, over + Vector2(-3.6, 4.6), "2", HORIZONTAL_ALIGNMENT_LEFT, -1, 12, Color(0.5, 0.2, 0.32))
	if play.tempo_changed(t):
		tempo_room += 1
		for i in 2:
			var o := over + Vector2(i * 7.0, 0)
			draw_polyline(PackedVector2Array([o + Vector2(-4, -5), o + Vector2(1, 0), o + Vector2(-4, 5)]), GuestPlay.PULSE_FAST, 2.4, true)

func _draw() -> void:
	if play == null or not is_instance_valid(play):
		return
	var t := _t()
	_room_cues(t)
	match play.mode:
		"ribbon":
			var art := ribbon_art()
			if not art.is_empty():
				var pv := ribbon_pivot()
				var a := _swing_a(t)
				var fi := 0 if reduced_motion else int(floor(t * RIBBON_FPS)) % 8
				var sc := Vector2(RIBBON_SCALE, RIBBON_SCALE)
				draw_set_transform(pv, -a, sc)
				draw_texture(art[fi], -RIBBON_ANCHOR)
				# the wand: handle toward Asa (the manifest's handle is LEFT, tip on the pivot)
				draw_set_transform(pv, 0.0, Vector2(-side * RIBBON_SCALE, RIBBON_SCALE))
				draw_texture(_wand, -WAND_TIP)
				draw_set_transform_matrix(Transform2D.IDENTITY)
				ribbon_sprites_drawn += 1
				return
			# a wand held from Asa's side, a pink ribbon swinging over the cat
			var top := guest_pos + Vector2(30.0 * side, -74.0)
			var a := _swing_a(t)   # round M P2 6: the same phase as the sprite ribbon and the card
			var tip := top + Vector2(sin(a) * 30.0 - 18.0 * side, cos(a) * 46.0)
			draw_line(top + Vector2(16.0 * side, -10.0), top, Color(0.55, 0.38, 0.26), 3.0, true)
			var pts := PackedVector2Array()
			for i in 9:
				var u := i / 8.0
				pts.append(top.lerp(tip, u) + Vector2(sin(u * PI * 2.0 + t * 8.0) * 3.0, 0))
			draw_polyline(pts, Color(0.9, 0.42, 0.6), 3.0, true)
			draw_circle(tip, 4.0, Color(0.95, 0.6, 0.78))
			draw_circle(tip + Vector2(-1, -1), 1.4, Color(1, 0.88, 0.94))
		"whistle":
			var n := play.need_taps()   # round M P1 5: 4 notes on the double round
			for i in n:
				var u := fmod(t * 0.8 * (play.beat_s / play.beat_len(t)) + i / float(n), 1.0)
				var p := guest_pos + Vector2((10.0 + 14.0 * i) * side, -40.0 - 30.0 * u)
				var c := Color(0.45, 0.62, 0.86, 0.85 * (1.0 - u))
				draw_circle(p, 3.2, c)
				draw_line(p + Vector2(3, 0), p + Vector2(3, -9), c, 1.6)
		"wheel":
			var c2 := guest_pos + Vector2(26.0 * side, -18.0)
			draw_arc(c2, 16.0, 0, TAU, 28, Color(0.6, 0.5, 0.45), 3.0, true)
			for i in 6:
				var ang := TAU * i / 6.0 + t * 4.0
				draw_line(c2, c2 + Vector2(cos(ang), sin(ang)) * 15.0, Color(0.6, 0.5, 0.45, 0.8), 2.0)
