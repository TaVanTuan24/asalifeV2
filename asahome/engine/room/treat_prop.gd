## Round H UX 5: the small things Asa and the guests share in the world (fish, carrot, millet,
## bone, seed, acorn, ball). No HudIcon glyphs in the world: until the painted props land
## (treat props are on the art list), each is a soft shaded drawing: a contact shadow, a body in
## two tones with a rim, and a highlight. Sizes are world px (the room zooms with the camera).
class_name TreatProp
extends Node2D

const KINDS := ["fish", "carrot", "millet", "bone", "seed", "acorn", "ball", "shrimp", "chicken", "lettuce", "berry"]
## Round K addendum 3: the species menus (mirror of Kotlin AsaHomeLifeRoundH.MENU; every kind must
## round-trip through make(), test_r11 + AsaHomeTreatKindsParityTest keep the two in step).
const SPECIES_MENU := {"cat": ["fish", "shrimp", "chicken"], "rabbit": ["carrot", "lettuce", "berry"], "bird": ["millet", "seed", "berry"], "puppy": ["bone", "carrot", "fish"], "hamster": ["seed", "carrot", "acorn"], "squirrel": ["acorn", "seed", "carrot"]}
var kind := "fish"
var size_px := 22.0
var shadow := true

## Round I art (approved): painted floor props (48x48, anchor [24,42] = the floor point), each
## with its own soft shadow layer drawn first. Drawn at ~0.7 so they sit beside the guest's feet.
const SPRITE_DIR := "res://assets/guest_props/"
const SPRITE_FILE := {"fish": "fish", "carrot": "carrot", "millet": "millet", "bone": "bone", "ball": "ball", "seed": "sunflower_seeds", "acorn": "acorn", "shrimp": "shrimp", "chicken": "chicken", "lettuce": "lettuce", "berry": "berry"}   # round L: lettuce / berry are code-drawn until painted
## A kind with no painted file falls back to its code-drawn _draw branch (shrimp / chicken did until
## guest_props v4, addendum 4). The art drops in under these names unchanged
## (then drop the kind from ART_PENDING; test_r9 checks both lists).
const ART_PENDING := ["lettuce", "berry"]   # round L P3 9: code-drawn until painted (shrimp + chicken painted in round K add. 4)
const SPRITE_ANCHOR := Vector2(24, 42)
const SPRITE_SCALE := 0.7
static var _sprites := {}    # kind -> [tex, shadow] (or [] when missing)

## Review round J TECH: soft-evict (props). Idle = no TreatProp node in the tree.
static var live := 0
static func sprites_idle() -> bool:
	return live <= 0 and not _sprites.is_empty()

static func release_sprites() -> void:
	for k in _sprites:
		for t in _sprites[k]:
			if t != null:
				TextureLedger.forget((t as Texture2D).resource_path)
	_sprites = {}

func _enter_tree() -> void:
	live += 1

func _exit_tree() -> void:
	live -= 1

static func sprite(k: String) -> Array:
	if _sprites.is_empty():
		TextureLedger.register_evictor("TreatProp", "props", TreatProp.sprites_idle, TreatProp.release_sprites)
	if not _sprites.has(k):
		var f := str(SPRITE_FILE.get(k, ""))
		var t := RoomXmasArt._tex_at(SPRITE_DIR + "guest_prop_%s.png" % f, "props") if f != "" else null
		var sh := RoomXmasArt._tex_at(SPRITE_DIR + "guest_prop_%s_shadow.png" % f, "props") if f != "" else null
		_sprites[k] = [t, sh] if t != null else []
	return _sprites[k]

## The world scale of the painted prop for this node (size_px 22 = 0.7).
func sprite_scale() -> float:
	return SPRITE_SCALE * size_px / 22.0

func uses_sprite() -> bool:
	return not sprite(kind).is_empty()

static func make(k: String, px := 22.0) -> TreatProp:
	var p := TreatProp.new()
	p.kind = k if k in KINDS else "seed"
	p.size_px = px
	p.name = "Treat_" + p.kind
	return p

func _ready() -> void:
	queue_redraw()

## Local box of the drawing (for overlap checks).
func local_rect() -> Rect2:
	if uses_sprite():
		var sc := sprite_scale()
		return Rect2(-SPRITE_ANCHOR * sc, Vector2(48, 48) * sc)
	var s := size_px
	return Rect2(Vector2(-s * 0.6, -s * 0.75), Vector2(s * 1.2, s * 1.0))

func _ellipse(c: Vector2, r: Vector2, col: Color, n := 18) -> void:
	var pts := PackedVector2Array()
	for i in n:
		var a := TAU * i / n
		pts.append(c + Vector2(cos(a) * r.x, sin(a) * r.y))
	draw_colored_polygon(pts, col)

func _soft(c: Vector2, r: Vector2, base: Color) -> void:
	# rim, body, lower shade, highlight: a soft shaded blob
	_ellipse(c, r + Vector2(1.2, 1.2), base.darkened(0.45))
	_ellipse(c, r, base)
	_ellipse(c + Vector2(0, r.y * 0.35), r * Vector2(0.92, 0.55), base.darkened(0.14))
	_ellipse(c + Vector2(-r.x * 0.3, -r.y * 0.38), r * Vector2(0.38, 0.26), base.lightened(0.45))

func _draw() -> void:
	var sp := sprite(kind)
	if not sp.is_empty():
		var sc := sprite_scale()
		draw_set_transform(Vector2.ZERO, 0.0, Vector2(sc, sc))
		if shadow and sp[1] != null:
			draw_texture(sp[1], -SPRITE_ANCHOR)
		draw_texture(sp[0], -SPRITE_ANCHOR)
		draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
		return
	var s := size_px
	if shadow:
		_ellipse(Vector2(0, s * 0.18), Vector2(s * 0.5, s * 0.14), Color(0.15, 0.1, 0.12, 0.22))
	match kind:
		"fish":
			var body := Color(0.62, 0.72, 0.86)
			draw_colored_polygon(PackedVector2Array([Vector2(s * 0.28, -s * 0.18), Vector2(s * 0.58, -s * 0.42), Vector2(s * 0.58, s * 0.06)]), body.darkened(0.25))
			_soft(Vector2(-s * 0.05, -s * 0.18), Vector2(s * 0.36, s * 0.2), body)
			_ellipse(Vector2(-s * 0.26, -s * 0.22), Vector2(s * 0.045, s * 0.045), Color(0.2, 0.2, 0.28))
		"shrimp":   # review round K (code placeholder)
			draw_arc(Vector2(0, -s * 0.2), s * 0.26, -PI * 0.1, PI * 1.1, 14, Color(0.98, 0.6, 0.48), maxf(2.0, s * 0.16))
			_ellipse(Vector2(s * 0.24, -s * 0.3), Vector2(s * 0.04, s * 0.04), Color(0.2, 0.2, 0.28))
		"chicken":
			_soft(Vector2(0, -s * 0.18), Vector2(s * 0.34, s * 0.2), Color(1.0, 0.95, 0.86))
			draw_line(Vector2(-s * 0.2, -s * 0.2), Vector2(s * 0.2, -s * 0.24), Color(0.9, 0.8, 0.68), maxf(1.0, s * 0.05))
		"carrot":
			var o := Color(0.97, 0.56, 0.22)
			draw_colored_polygon(PackedVector2Array([Vector2(-s * 0.2, -s * 0.42), Vector2(s * 0.2, -s * 0.42), Vector2(s * 0.03, s * 0.12), Vector2(-s * 0.03, s * 0.12)]), o.darkened(0.3))
			draw_colored_polygon(PackedVector2Array([Vector2(-s * 0.17, -s * 0.4), Vector2(s * 0.17, -s * 0.4), Vector2(0, s * 0.08)]), o)
			draw_colored_polygon(PackedVector2Array([Vector2(-s * 0.1, -s * 0.38), Vector2(-s * 0.02, -s * 0.38), Vector2(-s * 0.03, -s * 0.05)]), o.lightened(0.35))
			_soft(Vector2(-s * 0.08, -s * 0.52), Vector2(s * 0.08, s * 0.13), Color(0.4, 0.72, 0.38))
			_soft(Vector2(s * 0.08, -s * 0.54), Vector2(s * 0.08, s * 0.13), Color(0.34, 0.64, 0.34))
		"millet":
			var g := Color(0.93, 0.8, 0.45)
			draw_line(Vector2(0, s * 0.1), Vector2(s * 0.1, -s * 0.55), Color(0.6, 0.52, 0.3), maxf(1.0, s * 0.06))
			for i in 6:
				_soft(Vector2(s * (0.02 + i * 0.016) + (s * 0.07 if i % 2 == 0 else -s * 0.05), -s * (0.08 + i * 0.08)), Vector2(s * 0.08, s * 0.06), g)
		"bone":
			var b := Color(0.97, 0.92, 0.82)
			draw_rect(Rect2(Vector2(-s * 0.3, -s * 0.24), Vector2(s * 0.6, s * 0.14)), b.darkened(0.3))
			draw_rect(Rect2(Vector2(-s * 0.3, -s * 0.23), Vector2(s * 0.6, s * 0.12)), b)
			for x in [-0.36, 0.36]:
				for y in [-0.27, -0.1]:
					_soft(Vector2(s * x, s * y), Vector2(s * 0.11, s * 0.1), b)
		"seed":
			var sd := Color(0.42, 0.36, 0.3)
			for i in 3:
				var c := Vector2(s * (-0.2 + i * 0.2), -s * (0.12 + (i % 2) * 0.08))
				_soft(c, Vector2(s * 0.1, s * 0.16), sd)
				draw_line(c + Vector2(0, -s * 0.12), c + Vector2(0, s * 0.12), Color(0.85, 0.82, 0.74, 0.8), maxf(1.0, s * 0.03))
		"acorn":
			_soft(Vector2(0, -s * 0.12), Vector2(s * 0.22, s * 0.26), Color(0.74, 0.5, 0.28))
			_soft(Vector2(0, -s * 0.36), Vector2(s * 0.26, s * 0.12), Color(0.5, 0.36, 0.24))
			draw_line(Vector2(0, -s * 0.46), Vector2(s * 0.05, -s * 0.58), Color(0.42, 0.3, 0.2), maxf(1.0, s * 0.06))
		"lettuce":   # round L P3 9 (code placeholder until painted)
			for i in 3:
				var a := -0.5 + i * 0.5
				_soft(Vector2(s * a * 0.4, -s * (0.22 + (1 - absf(a)) * 0.08)), Vector2(s * 0.2, s * 0.17), Color(0.56, 0.8, 0.42).lightened(0.1 * i))
			draw_line(Vector2(0, -s * 0.06), Vector2(0, -s * 0.34), Color(0.86, 0.95, 0.74), maxf(1.0, s * 0.04))
		"berry":   # round L P3 9 (code placeholder until painted)
			for c in [Vector2(-0.16, -0.16), Vector2(0.14, -0.18), Vector2(-0.01, -0.34)]:
				_soft(Vector2(s * c.x, s * c.y), Vector2(s * 0.13, s * 0.13), Color(0.82, 0.22, 0.4))
				_ellipse(Vector2(s * (c.x - 0.04), s * (c.y - 0.04)), Vector2(s * 0.03, s * 0.03), Color(1, 0.8, 0.85))
			_soft(Vector2(0, -s * 0.46), Vector2(s * 0.1, s * 0.05), Color(0.36, 0.62, 0.32))
		"ball":
			_soft(Vector2(0, -s * 0.24), Vector2(s * 0.3, s * 0.3), Color(0.98, 0.5, 0.56))
			draw_arc(Vector2(0, -s * 0.24), s * 0.3, -0.6, 0.6, 10, Color(1, 0.95, 0.7), maxf(1.0, s * 0.07))
			draw_arc(Vector2(0, -s * 0.24), s * 0.3, PI - 0.6, PI + 0.6, 10, Color(1, 0.95, 0.7), maxf(1.0, s * 0.07))
