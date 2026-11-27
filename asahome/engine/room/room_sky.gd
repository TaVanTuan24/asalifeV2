## Screen-space sky behind the isometric room: a soft gradient, faint distant hills,
## drifting clouds, and a moon + stars at night. Lives on a CanvasLayer below the room
## (and far below the HUD / cutout), so it never covers UI. Follows the existing
## day/dusk/night lighting; motion stops under reducedMotion.
class_name RoomSky
extends CanvasLayer

const ATLAS_PATH := "res://assets/surround/surround_atlas.webp"
var _ledger_noted := false
const CLOUD_A := Rect2(0, 540, 340, 160)
const CLOUD_B := Rect2(340, 540, 320, 150)
const MOON := Rect2(660, 540, 80, 80)

const PALETTES := {
	# theme -> {period: {top, mid, horizon, hill}}
	"cottage": {
		"DAWN": [Color(0.78, 0.68, 0.82), Color(0.96, 0.78, 0.74), Color(1.00, 0.84, 0.68), Color(0.70, 0.58, 0.62, 0.28)],
		"DAY": [Color(0.76, 0.84, 0.92), Color(0.93, 0.86, 0.86), Color(0.98, 0.86, 0.76), Color(0.68, 0.72, 0.62, 0.30)],
		"DUSK": [Color(0.42, 0.32, 0.58), Color(0.78, 0.42, 0.46), Color(0.96, 0.62, 0.40), Color(0.36, 0.26, 0.38, 0.40)],
		"NIGHT": [Color(0.22, 0.24, 0.42), Color(0.28, 0.26, 0.46), Color(0.36, 0.30, 0.50), Color(0.16, 0.16, 0.28, 0.45)],
	},
	"villa": {
		"DAWN": [Color(0.74, 0.72, 0.88), Color(0.98, 0.82, 0.68), Color(1.00, 0.88, 0.62), Color(0.68, 0.60, 0.52, 0.28)],
		"DAY": [Color(0.70, 0.84, 0.94), Color(0.94, 0.88, 0.82), Color(1.00, 0.90, 0.70), Color(0.62, 0.72, 0.58, 0.28)],
		"DUSK": [Color(0.36, 0.30, 0.58), Color(0.82, 0.44, 0.40), Color(1.00, 0.70, 0.38), Color(0.34, 0.24, 0.32, 0.42)],
		"NIGHT": [Color(0.18, 0.22, 0.44), Color(0.26, 0.26, 0.48), Color(0.40, 0.32, 0.50), Color(0.14, 0.16, 0.28, 0.45)],
	},
	"town": {
		"DAWN": [Color(0.72, 0.70, 0.82), Color(0.92, 0.78, 0.76), Color(0.98, 0.82, 0.72), Color(0.58, 0.58, 0.62, 0.32)],
		"DAY": [Color(0.72, 0.80, 0.90), Color(0.90, 0.86, 0.86), Color(0.94, 0.86, 0.80), Color(0.60, 0.64, 0.62, 0.32)],
		"DUSK": [Color(0.38, 0.34, 0.54), Color(0.70, 0.42, 0.48), Color(0.90, 0.58, 0.42), Color(0.32, 0.28, 0.36, 0.42)],
		"NIGHT": [Color(0.20, 0.22, 0.38), Color(0.26, 0.26, 0.42), Color(0.34, 0.30, 0.46), Color(0.14, 0.16, 0.24, 0.50)],
	},
}

var lighting := "DAY"
var theme := "cottage"
var reduced_motion := false
var atlas: Texture2D
var _bg: ColorRect
var _mat: ShaderMaterial
var _fx: Node2D
var _t := 0.0
var _stars: Array = []  # {uv: Vector2, r: float, phase: float}

func _ready() -> void:
	layer = -10
	follow_viewport_enabled = false
	_bg = ColorRect.new()
	_bg.name = "Gradient"
	_bg.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_bg.set_anchors_preset(Control.PRESET_FULL_RECT)
	_mat = ShaderMaterial.new()
	_mat.shader = _shader()
	_bg.material = _mat
	add_child(_bg)
	_fx = Node2D.new()
	_fx.name = "SkyFx"
	_fx.z_as_relative = false
	_fx.draw.connect(_draw_fx)
	add_child(_fx)
	atlas = _load_atlas()
	_stars = _make_stars()
	_apply_palette()

func _load_atlas() -> Texture2D:
	# Must use the imported resource — Image.load(res://*.webp) breaks inside the exported PCK.
	if ResourceLoader.exists(ATLAS_PATH):
		var t: Texture2D = load(ATLAS_PATH)
		if not _ledger_noted:
			_ledger_noted = true
			TextureLedger.note("backdrop", ATLAS_PATH, t)   # round H TECH 3 (shared by sky + garden: one entry, 2 refs)
		return t
	return null

func set_state(p_lighting: String, p_theme: String, p_reduced: bool) -> void:
	var key := p_lighting.to_upper()
	if key == "NIGHT_SLEEP":
		key = "NIGHT"
	if not PALETTES["cottage"].has(key):
		key = "DAY"
	lighting = key
	theme = p_theme if PALETTES.has(p_theme) else "cottage"
	reduced_motion = p_reduced
	_apply_palette()
	if _fx:
		_fx.queue_redraw()

## Round G UX 11: rain greys the palette and turns the clouds into heavier grey ones.
var raining := false
const RAIN_GREY := Color(0.62, 0.65, 0.70)
func set_rain(on: bool) -> void:
	if raining == on:
		return
	raining = on
	_apply_palette()
	if _fx:
		_fx.queue_redraw()

func palette_now() -> Array:
	var pal: Array = (PALETTES[theme][lighting] as Array).duplicate()
	if raining:
		for i in pal.size():
			var c: Color = pal[i]
			var a := c.a
			c = c.lerp(RAIN_GREY * (0.55 if lighting == "NIGHT" else 1.0), 0.55)
			c.a = a
			pal[i] = c
	return pal

func _apply_palette() -> void:
	if _mat == null:
		return
	var pal: Array = palette_now()
	_mat.set_shader_parameter("top_color", pal[0])
	_mat.set_shader_parameter("mid_color", pal[1])
	_mat.set_shader_parameter("horizon_color", pal[2])
	_mat.set_shader_parameter("hill_color", pal[3])

func _process(delta: float) -> void:
	if not reduced_motion:
		_t += delta
	if _fx:
		_fx.queue_redraw()

func _shader() -> Shader:
	var sh := Shader.new()
	sh.code = """shader_type canvas_item;
uniform vec4 top_color : source_color = vec4(0.76, 0.84, 0.92, 1.0);
uniform vec4 mid_color : source_color = vec4(0.93, 0.86, 0.86, 1.0);
uniform vec4 horizon_color : source_color = vec4(0.98, 0.86, 0.76, 1.0);
uniform vec4 hill_color : source_color = vec4(0.68, 0.72, 0.62, 0.30);
void fragment() {
	float y = UV.y;
	vec3 col = mix(top_color.rgb, mid_color.rgb, smoothstep(0.0, 0.40, y));
	col = mix(col, horizon_color.rgb, smoothstep(0.40, 0.90, y));
	float ridge = 0.76 + 0.035 * sin(UV.x * 6.6 + 0.4) + 0.018 * sin(UV.x * 14.0 + 1.1);
	float hill = smoothstep(ridge - 0.05, ridge + 0.01, y) * (1.0 - smoothstep(0.94, 1.02, y));
	col = mix(col, hill_color.rgb, hill * hill_color.a);
	COLOR = vec4(col, 1.0);
}
"""
	return sh

func _make_stars() -> Array:
	var out := []
	var rng := RandomNumberGenerator.new()
	rng.seed = 212507
	for i in 36:
		out.append({
			"uv": Vector2(rng.randf(), rng.randf() * 0.62),
			"r": rng.randf_range(0.7, 1.7),
			"phase": rng.randf() * TAU,
		})
	return out

func _view() -> Vector2:
	return get_viewport().get_visible_rect().size

func _draw_fx() -> void:
	var vs := _view()
	_fx.position = Vector2.ZERO
	if lighting == "NIGHT" or lighting == "DUSK":
		_draw_stars(vs)
		_draw_moon(vs)
	_draw_clouds(vs)

func _draw_stars(vs: Vector2) -> void:
	if lighting != "NIGHT":
		return
	for s in _stars:
		var p: Vector2 = s["uv"] * vs
		var tw := 1.0 if reduced_motion else 0.65 + 0.35 * sin(_t * 1.3 + s["phase"])
		var a := 0.55 * tw
		_fx.draw_circle(p, s["r"] * 1.6, Color(1.0, 0.96, 0.88, a * 0.35))
		_fx.draw_circle(p, s["r"], Color(1.0, 0.98, 0.94, a))

func _draw_moon(vs: Vector2) -> void:
	# Upper-right, above the typical room peak so it sits in the empty sky.
	var p := Vector2(vs.x * 0.82, vs.y * 0.16)
	var fade := 1.0 if lighting == "NIGHT" else 0.35
	_fx.draw_circle(p, 40.0, Color(1.0, 0.92, 0.75, 0.16 * fade))
	_fx.draw_circle(p, 26.0, Color(1.0, 0.94, 0.80, 0.22 * fade))
	if atlas != null:
		var r: Rect2 = MOON
		var dest := Rect2(p - Vector2(28, 28), Vector2(56, 56))
		_fx.draw_texture_rect_region(atlas, dest, r, Color(1, 1, 1, fade))
	else:
		_fx.draw_circle(p, 18.0, Color(1.0, 0.94, 0.80, 0.9 * fade))

func cloud_color() -> Color:
	if not raining:
		return Color(1, 1, 1, 0.82 if lighting == "DAY" or lighting == "DAWN" else (0.22 if lighting == "NIGHT" else 0.50))
	return Color(0.66, 0.68, 0.74, 0.92 if lighting != "NIGHT" else 0.45)

func _draw_clouds(vs: Vector2) -> void:
	# Stay in the upper band; the whole sky layer is behind the room, so clouds
	# only show in the empty corners / above the walls.
	var specs := [
		[CLOUD_A, 0.08, 0.07, 0.95, 9.0],
		[CLOUD_B, 0.48, 0.05, 0.82, 13.0],
		[CLOUD_A, 0.78, 0.14, 0.70, 8.0],
	]
	if raining:   # a low, heavier deck of rain clouds
		specs.append([CLOUD_B, 0.25, 0.12, 1.15, 18.0])
		specs.append([CLOUD_A, 0.62, 0.02, 1.10, 16.0])
	for s in specs:
		var region: Rect2 = s[0]
		var drift := 0.0 if reduced_motion else fposmod(_t / float(s[4]), 1.0)
		var ux := fposmod(float(s[1]) + drift, 1.20) - 0.10
		var p := Vector2(ux * vs.x, float(s[2]) * vs.y)
		var sc := float(s[3])
		var sz := region.size * sc
		var col := Color(1, 1, 1, 0.82 if lighting == "DAY" or lighting == "DAWN" else 0.50)
		if lighting == "NIGHT":
			col.a = 0.22
		if raining:
			col = cloud_color()
			soft_cloud(_fx, Rect2(p, sz), col, int(s[4]))   # round H UX 2: soft painted rain clouds
			soft_clouds += 1
		elif atlas != null:
			_fx.draw_texture_rect_region(atlas, Rect2(p, sz), region, col)

## Round H UX 2: a soft cloud: overlapping lobes, each a stack of faint discs (feathered edge,
## a slightly darker belly). No hard outline, no texture.
var soft_clouds := 0
static func soft_cloud(ci: CanvasItem, r: Rect2, col: Color, seed_i := 0) -> void:
	var lobes := [Vector2(0.18, 0.62), Vector2(0.36, 0.40), Vector2(0.56, 0.34), Vector2(0.76, 0.50), Vector2(0.50, 0.66), Vector2(0.86, 0.68)]
	var base_r := r.size.y * 0.42
	for i in lobes.size():
		var c: Vector2 = r.position + r.size * (lobes[i] as Vector2)
		var rr := base_r * (0.75 + 0.25 * fposmod(sin(float(i * 7 + seed_i)) * 43758.5, 1.0))
		for k in 5:
			var f := 1.0 - k * 0.16
			ci.draw_circle(c, rr * (1.18 - k * 0.09), Color(col.r, col.g, col.b, col.a * 0.16 * f))
	# a soft darker belly
	var belly := Color(col.r * 0.85, col.g * 0.86, col.b * 0.9, col.a * 0.18)
	ci.draw_circle(r.position + r.size * Vector2(0.5, 0.72), base_r * 1.1, belly)

## Round I TECH 3: forget the backdrop atlas when this layer goes.
func _exit_tree() -> void:
	if _ledger_noted:
		_ledger_noted = false
		TextureLedger.forget(ATLAS_PATH)
