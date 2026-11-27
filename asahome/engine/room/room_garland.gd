## Phase 2 C2: a completed themed set strings fairy lights along the top of the back walls
## (procedural, no art files). Colours follow the completed sets; bulbs twinkle unless reduced
## motion is on and glow brighter at dusk / night.
class_name RoomGarland
extends Node2D

const PALETTES := {
	"fairy_pink": [Color(1.0, 0.62, 0.72), Color(1.0, 0.86, 0.6)],
	"fairy_warm": [Color(1.0, 0.84, 0.45), Color(1.0, 0.7, 0.45)],
	"fairy_lavender": [Color(0.8, 0.7, 1.0), Color(1.0, 0.78, 0.9)],
	"fairy_mint": [Color(0.6, 0.95, 0.8), Color(0.9, 1.0, 0.7)],
}
const DROP := 20.0        # below the wall top
const SAG := 13.0
const STRAND := 120.0
const BULB_GAP := 24.0

var room                  # AsaRoom
var ambient               # RoomAmbient (optional)
var reduced_motion := false
var effects: Array = []
var _t := 0.0

func _ready() -> void:
	z_index = AsaRoom.Z_WALL_ITEMS
	z_as_relative = true

func set_effects(e: Array) -> void:
	var clean: Array = []
	for x in e:
		if PALETTES.has(str(x)) and not clean.has(str(x)):
			clean.append(str(x))
	effects = clean
	visible = not effects.is_empty() and not suppressed
	queue_redraw()

## Round G: hidden while the Christmas light sprites hang on the same walls.
var suppressed := false
func set_suppressed(on: bool) -> void:
	suppressed = on
	visible = not effects.is_empty() and not suppressed

func bulb_count() -> int:
	return bulbs().size()

func _process(delta: float) -> void:
	if effects.is_empty() or reduced_motion:
		return
	_t += delta
	queue_redraw()

## Bulb positions (room-local) along both back-wall tops.
func bulbs() -> Array:
	var out: Array = []
	if room == null or effects.is_empty():
		return out
	var poly := Iso.floor_wall_polygon(room.size)
	var down := Vector2(0, DROP)
	for seg in [[poly[0], poly[1]], [poly[1], poly[2]]]:
		var a: Vector2 = seg[0] + down
		var b: Vector2 = seg[1] + down
		var n := maxi(1, int(round(a.distance_to(b) / STRAND)))
		for k in n:
			var p0 := a.lerp(b, float(k) / n)
			var p1 := a.lerp(b, float(k + 1) / n)
			var m := maxi(2, int(p0.distance_to(p1) / BULB_GAP))
			for j in range(1, m):
				var u := float(j) / m
				out.append(_sag(p0, p1, u))
	return out

func _sag(p0: Vector2, p1: Vector2, u: float) -> Vector2:
	return p0.lerp(p1, u) + Vector2(0, SAG * 4.0 * u * (1.0 - u))

func _draw() -> void:
	if room == null or effects.is_empty():
		return
	var poly := Iso.floor_wall_polygon(room.size)
	var down := Vector2(0, DROP)
	var wire := Color(0.36, 0.26, 0.3, 0.75)
	for seg in [[poly[0], poly[1]], [poly[1], poly[2]]]:
		var a: Vector2 = seg[0] + down
		var b: Vector2 = seg[1] + down
		var n := maxi(1, int(round(a.distance_to(b) / STRAND)))
		for k in n:
			var p0 := a.lerp(b, float(k) / n)
			var p1 := a.lerp(b, float(k + 1) / n)
			var pts := PackedVector2Array()
			for j in 13:
				pts.append(_sag(p0, p1, j / 12.0))
			draw_polyline(pts, wire, 1.6, true)
	var night: bool = ambient != null and str(ambient.lighting) in ["NIGHT", "DUSK"]
	var colors: Array = []
	for e in effects:
		colors.append_array(PALETTES[e])
	var i := 0
	for p in bulbs():
		var c: Color = colors[i % colors.size()]
		var tw := 1.0 if reduced_motion else 0.75 + 0.25 * sin(_t * 2.6 + i * 1.7)
		# round L UX P2 3: a soft radial halo (no hard-edged disc)
		var hr := (14.0 if night else 10.0)
		draw_texture_rect(halo_tex(), Rect2(p - Vector2(hr, hr), Vector2(hr, hr) * 2.0), false, Color(c, (0.55 if night else 0.3) * tw))
		draw_circle(p + Vector2(0, 2), 3.6, c.lightened(0.1 * tw))
		draw_circle(p + Vector2(-1, 1), 1.2, Color(1, 1, 1, 0.8))
		i += 1

## Round L UX P2 3: a white radial falloff (alpha 1 at the centre -> 0 at the edge, eased) shared
## by every bulb halo. Built from an Image (no lazily rendered texture: ready on first use).
const HALO_PX := 64
static var _halo: Texture2D = null
static func halo_tex() -> Texture2D:
	if _halo == null:
		var img := Image.create(HALO_PX, HALO_PX, false, Image.FORMAT_RGBA8)
		var c := (HALO_PX - 1) * 0.5
		for y in HALO_PX:
			for x in HALO_PX:
				var d := clampf(Vector2(x - c, y - c).length() / c, 0.0, 1.0)
				var a := pow(1.0 - d, 2.0)
				img.set_pixel(x, y, Color(1, 1, 1, a))
		_halo = ImageTexture.create_from_image(img)
	return _halo
