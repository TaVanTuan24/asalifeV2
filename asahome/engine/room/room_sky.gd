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

## Review round M UX 1: the sky palette and the cloud tint ease over the room light's fade
## (RoomAmbient.LIGHT_FADE_S) instead of snapping (the mp4 jumped at each lighting change).
const FADE_S := RoomAmbient.LIGHT_FADE_S
var _pal_from: Array = []
var _pal_to: Array = []
var _pal_cur: Array = []
var _pal_t := 1.0
var _cloud_from := Color.WHITE
var _cloud_cur := Color(1, 1, 1, -1)
var _cloud_to := Color(1, 1, 1, -1)
var fades := 0   # tests
func _apply_palette() -> void:
	var target: Array = palette_now()
	if not _pal_to.is_empty() and target == _pal_to and _cloud_target() == _cloud_to:
		_push_palette()
		return
	if _pal_cur.is_empty() or reduced_motion:
		_pal_cur = target.duplicate()
		_pal_to = target.duplicate()
		_pal_t = 1.0
		_cloud_cur = _cloud_target()
	else:
		_pal_from = _pal_cur.duplicate()
		_pal_to = target.duplicate()
		_cloud_from = _cloud_cur
		_pal_t = 0.0
		fades += 1
	_cloud_to = _cloud_target()
	_push_palette()

func _push_palette() -> void:
	if _mat == null:
		return
	_mat.set_shader_parameter("top_color", _pal_cur[0])
	_mat.set_shader_parameter("mid_color", _pal_cur[1])
	_mat.set_shader_parameter("horizon_color", _pal_cur[2])
	_mat.set_shader_parameter("hill_color", _pal_cur[3])

func _tick_palette(delta: float) -> void:
	if _pal_t >= 1.0:
		return
	_pal_t = minf(1.0, _pal_t + delta / FADE_S)
	var u := 0.5 - 0.5 * cos(PI * _pal_t)   # sine in-out, like the room light's tween
	for i in _pal_cur.size():
		_pal_cur[i] = (_pal_from[i] as Color).lerp(_pal_to[i], u)
	_cloud_cur = _cloud_from.lerp(_cloud_target(), u)
	_push_palette()

## The palette on screen now (tests).
func palette_shown() -> Array:
	return _pal_cur

func _process(delta: float) -> void:
	_tick_palette(delta)
	if not reduced_motion:
		_t += delta
	_tick_rain_fade(delta)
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

## Review round J minor: f() -> [Rect2] HUD boxes (the Sắp xếp toggle, chips) the moon keeps off.
var avoid: Callable
const MOON_SPOTS := [Vector2(0.82, 0.16), Vector2(0.70, 0.13), Vector2(0.62, 0.20), Vector2(0.82, 0.30), Vector2(0.20, 0.16)]
var moon_spot := 0   # tests
func moon_point(vs: Vector2) -> Vector2:
	var occ: Array = avoid.call() if avoid.is_valid() else []
	for i in MOON_SPOTS.size():
		var p: Vector2 = MOON_SPOTS[i] * vs
		var disc := Rect2(p - Vector2(44, 44), Vector2(88, 88))
		var bad := false
		for o in occ:
			if o is Rect2 and (o as Rect2).has_area() and disc.intersects((o as Rect2).grow(8.0)):
				bad = true
				break
		if not bad:
			moon_spot = i
			return p
	moon_spot = 0
	return MOON_SPOTS[0] * vs

func _draw_moon(vs: Vector2) -> void:
	# Upper-right, above the typical room peak so it sits in the empty sky (clear of the HUD).
	var p := moon_point(vs)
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
	if _cloud_cur.a < 0.0:
		_cloud_cur = _cloud_target()
	return _cloud_cur

func _cloud_target() -> Color:
	if not raining:
		return Color(1, 1, 1, 0.82 if lighting == "DAY" or lighting == "DAWN" else (0.22 if lighting == "NIGHT" else 0.50))
	return Color(0.66, 0.68, 0.74, 0.92 if lighting != "NIGHT" else 0.45)

## Round I art (approved): painted clouds 01..04, a sun and a rain version each (identical alpha),
## crossfaded over ~2 s when a rain spell starts or ends. They are about twice the old atlas
## clouds, so the scales are halved. Round I fix (P2, pcloud_REPORT): every cloud wraps over
## (view width + its own width) and starts at -its width, so it never jumps mid-screen or pops in
## half-way at the left edge.
const CLOUD_DIR := "res://assets/sky_clouds/"
const CLOUD_SIZE := Vector2(340, 160)
const RAIN_FADE_S := 2.0
## [cloud index, start (share of the wrap), y (share of the view), scale, seconds per view width]
const CLOUD_SPECS := [[0, 0.08, 0.07, 0.48, 9.0], [1, 0.48, 0.05, 0.41, 13.0], [2, 0.78, 0.14, 0.35, 8.0]]
const RAIN_SPECS := [[3, 0.25, 0.12, 0.58, 18.0], [0, 0.62, 0.02, 0.55, 16.0]]
static var _cloud_tex := {}     # "01_sun" -> Texture2D
var rain_k := 0.0               # 0 = sun clouds, 1 = rain clouds (crossfade)
var clouds_drawn := 0           # tests

static func cloud_tex(i: int, weather: String) -> Texture2D:
	var key := "%02d_%s" % [i + 1, weather]
	if not _cloud_tex.has(key):
		_cloud_tex[key] = RoomXmasArt._tex_at(CLOUD_DIR + "sky_cloud_%s.png" % key, "backdrop")
	return _cloud_tex[key]

static func pane_tex(i: int, weather: String) -> Texture2D:
	var key := "%02d_%s_pane" % [i + 1, weather]
	if not _cloud_tex.has(key):
		_cloud_tex[key] = RoomXmasArt._tex_at(CLOUD_DIR + "sky_cloud_%s.png" % key, "backdrop")
	return _cloud_tex[key]

func _tick_rain_fade(delta: float) -> void:
	var goal := 1.0 if raining else 0.0
	if reduced_motion:
		rain_k = goal
	else:
		rain_k = move_toward(rain_k, goal, delta / RAIN_FADE_S)

## Screen x of a cloud: continuous, wrapping over (view width + cloud width), entering at -width.
static func cloud_x(start: float, period: float, t: float, view_w: float, w: float) -> float:
	var wrap := view_w + w
	return fposmod(start * wrap + t / maxf(0.1, period) * view_w, wrap) - w

## Every cloud this frame as [x, y, w, h, alpha] (tests: continuity).
func cloud_rects(vs: Vector2) -> Array:
	var out: Array = []
	var specs: Array = CLOUD_SPECS.duplicate()
	if rain_k > 0.0:
		specs.append_array(RAIN_SPECS)
	for i in specs.size():
		var s: Array = specs[i]
		var sz: Vector2 = CLOUD_SIZE * float(s[3])
		var t := 0.0 if reduced_motion else _t
		var x := cloud_x(float(s[1]), float(s[4]), t, vs.x, sz.x)
		var extra: bool = i >= CLOUD_SPECS.size()
		out.append([x, float(s[2]) * vs.y, sz.x, sz.y, rain_k if extra else 1.0, int(s[0])])
	return out

func _draw_clouds(vs: Vector2) -> void:
	# Stay in the upper band; the whole sky layer is behind the room, so clouds
	# only show in the empty corners / above the walls.
	var sun_a := 0.82 if lighting == "DAY" or lighting == "DAWN" else (0.22 if lighting == "NIGHT" else 0.50)
	var rain_a := 0.92 if lighting != "NIGHT" else 0.45
	clouds_drawn = 0
	for c in cloud_rects(vs):
		var r := Rect2(Vector2(c[0], c[1]), Vector2(c[2], c[3]))
		var k: float = rain_k
		var a: float = c[4]
		var sun := cloud_tex(int(c[5]), "sun")
		var rain := cloud_tex(int(c[5]), "rain")
		if sun == null or rain == null:
			soft_cloud(_fx, r, cloud_color(), int(c[5]))
			continue
		if k < 1.0:
			_fx.draw_texture_rect(sun, r, false, Color(1, 1, 1, sun_a * (1.0 - k) * a))
		if k > 0.0:
			_fx.draw_texture_rect(rain, r, false, Color(1, 1, 1, rain_a * k * a))
		clouds_drawn += 1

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
