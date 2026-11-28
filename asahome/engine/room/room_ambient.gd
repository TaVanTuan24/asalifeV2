## Day/night tint and lamp glow, driven by the device clock (Kotlin `clockHour` / `lighting`).
## Overlay sits above the room and below the HUDs so buttons stay readable. Lamp glows sit above
## the overlay so they read as light sources at dusk and night. No motion of its own (reduced-motion
## only skips the optional glow pulse).
class_name RoomAmbient
extends CanvasLayer

const TINTS := {
	"DAWN": Color(1.0, 0.72, 0.55, 0.16),
	"DAY": Color(1, 1, 1, 0.0),
	"DUSK": Color(0.95, 0.48, 0.22, 0.22),
	"NIGHT": Color(0.12, 0.16, 0.38, 0.42),
	"NIGHT_SLEEP": Color(0.08, 0.10, 0.28, 0.52),
}

var overlay: ColorRect
var glow_layer: CanvasLayer
var lighting := "DAY"
var sleeping := false
var reduced_motion := false
var room: AsaRoom = null
var _pulse := 0.0
var _glows: Array = []  # {node: Node2D, furniture: FurnitureNode}
var season_overlay: ColorRect
var season_month := 0
var vignette: ColorRect             # G1 warm vignette (strength follows the time of day)
var cozy := false                   # A5: user said tired/sad/stressed today -> warm, dimmer room, lamps on
const COZY_TINT := Color(1.0, 0.62, 0.38, 0.14)
var lamps_off := {}                 # placementId -> true when the user tapped a lamp off (session only)
const VIGNETTE := {"DAWN": 0.26, "DAY": 0.20, "DUSK": 0.34, "NIGHT": 0.50}
const VIGNETTE_SHADER := """
shader_type canvas_item;
uniform vec4 tint : source_color = vec4(0.32, 0.18, 0.14, 1.0);
uniform float strength = 0.2;
uniform float aspect = 1.78;
void fragment() {
	vec2 uv = UV - vec2(0.5);
	uv.x *= aspect * 0.62;
	float d = length(uv);
	float a = smoothstep(0.42, 1.0, d) * strength;
	COLOR = vec4(tint.rgb, a);
}
"""
static var _glow_tex: Texture2D = null
static var _pool_tex: Texture2D = null

func _ready() -> void:
	layer = 5
	overlay = ColorRect.new()
	overlay.name = "Tint"
	overlay.mouse_filter = Control.MOUSE_FILTER_IGNORE
	overlay.set_anchors_preset(Control.PRESET_FULL_RECT)
	overlay.color = TINTS["DAY"]
	add_child(overlay)
	season_overlay = ColorRect.new()
	season_overlay.name = "SeasonTint"
	season_overlay.mouse_filter = Control.MOUSE_FILTER_IGNORE
	season_overlay.set_anchors_preset(Control.PRESET_FULL_RECT)
	season_overlay.color = Color(1, 1, 1, 0)
	add_child(season_overlay)
	set_season_month(int(HomeClock.date_dict().get("month", 0)))
	vignette = ColorRect.new()
	vignette.name = "Vignette"
	vignette.mouse_filter = Control.MOUSE_FILTER_IGNORE
	vignette.set_anchors_preset(Control.PRESET_FULL_RECT)
	var sh := Shader.new()
	sh.code = VIGNETTE_SHADER
	var mat := ShaderMaterial.new()
	mat.shader = sh
	vignette.material = mat
	add_child(vignette)
	_apply_vignette()
	glow_layer = CanvasLayer.new()
	glow_layer.name = "LampGlow"
	glow_layer.layer = 6
	add_child(glow_layer)

func apply_layout(_l: ScreenLayout) -> void:
	if vignette != null:
		vignette.set_anchors_preset(Control.PRESET_FULL_RECT)
		_apply_vignette()
	if overlay != null:
		overlay.set_anchors_preset(Control.PRESET_FULL_RECT)
	if season_overlay != null:
		season_overlay.set_anchors_preset(Control.PRESET_FULL_RECT)

func set_lighting(period: String, p_sleeping := sleeping) -> void:
	var key := period.to_upper()
	if not TINTS.has(key):
		key = "DAY"
	if key != lighting or p_sleeping != sleeping:
		UiFade.mark("lighting_%s" % key.to_lower())
	lighting = key
	sleeping = p_sleeping
	_apply_tint()
	_rebuild_glows()

func set_sleeping(on: bool) -> void:
	if sleeping == on:
		return
	sleeping = on
	_apply_tint()

func is_nightish() -> bool:
	return lighting == "NIGHT" or lighting == "DUSK"

## A5 mood check-in: dim the room warmly and light the lamps (no score, local only).
func set_cozy(on: bool) -> void:
	if cozy == on:
		return
	cozy = on
	_apply_tint()
	_rebuild_glows()

func lamps_lit() -> bool:
	return is_nightish() or cozy or raining   # review round J U4: a rainy day lights the lamps

func _apply_tint() -> void:
	var key := lighting
	if key == "NIGHT" and sleeping:
		key = "NIGHT_SLEEP"
	var c: Color = TINTS.get(key, TINTS["DAY"])
	if cozy:
		var a := c.a
		c = c.lerp(COZY_TINT, 0.6) if a > 0.0 else COZY_TINT
		c.a = maxf(a, 0.0) + COZY_TINT.a * 0.8
	if raining:
		# review round J U4: the grey wash is only outside (sky + garden); the room stays warm and
		# a touch dimmer, with the lamps on
		var a2 := c.a
		c = c.lerp(RAIN_TINT, 0.5) if a2 > 0.0 else RAIN_TINT
		c.a = clampf(maxf(a2, RAIN_TINT.a + maxf(a2, 0.0) * 0.5), 0.0, maxf(0.4, a2))   # never lightens the night
	_fade_overlay(c)
	_apply_vignette()

## Round L UX P2 2: the room light eases to its new tint (no hard switch); reduced motion snaps.
const LIGHT_FADE_S := 0.4
var light_fades := 0          # tests
var _overlay_tw: Tween = null
func _fade_overlay(c: Color) -> void:
	if _overlay_tw != null and _overlay_tw.is_valid():
		_overlay_tw.kill()
	if reduced_motion or not is_inside_tree() or overlay.color.is_equal_approx(c):
		overlay.color = c
		return
	light_fades += 1
	_overlay_tw = create_tween()
	_overlay_tw.tween_property(overlay, "color", c, LIGHT_FADE_S).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_IN_OUT)
	_overlay_tw.finished.connect(func(): UiFade.mark("lighting_settle"))
	target_tint = c

var target_tint := Color(0, 0, 0, 0)   # tests: where the fade is going
## The room light's tint as set (the fade's end while one runs).
func light_color() -> Color:
	return target_tint if _overlay_tw != null and _overlay_tw.is_valid() and _overlay_tw.is_running() else overlay.color

## Round G UX 11: rain cools and slightly dims the room's light.
const RAIN_TINT := Color(1.0, 0.84, 0.66, 0.08)   # review round J U4: warm inside (the grey is outside only)
var raining := false
func set_rain(on: bool) -> void:
	if raining == on:
		return
	raining = on
	_apply_tint()
	_rebuild_glows()

func vignette_strength() -> float:
	var v: float = VIGNETTE.get(lighting, 0.2)
	if lighting == "NIGHT" and sleeping:
		v += 0.08
	if cozy:
		v += 0.08
	if raining:
		v += 0.05
	return v

func _apply_vignette() -> void:
	if vignette == null or not (vignette.material is ShaderMaterial):
		return
	var m: ShaderMaterial = vignette.material
	m.set_shader_parameter("strength", vignette_strength())
	var vs := vignette.get_viewport_rect().size if vignette.is_inside_tree() else Vector2(16, 9)
	m.set_shader_parameter("aspect", vs.x / maxf(vs.y, 1.0))

## Tap on a lamp: toggle its glow (session only). Returns true when the lamp is now on.
func toggle_lamp(placement_id: String) -> bool:
	if lamps_off.has(placement_id):
		lamps_off.erase(placement_id)
	else:
		lamps_off[placement_id] = true
	_rebuild_glows()
	return not lamps_off.has(placement_id)

func lamp_on(placement_id: String) -> bool:
	return not lamps_off.has(placement_id)

func glow_count() -> int:
	return _glows.size()

func _process(delta: float) -> void:
	if not is_nightish() or reduced_motion:
		_pulse = 0.0
	else:
		_pulse += delta
	_sync_glow_positions()

## Round L UX P2 2: a lamp's glow fades in / out over GLOW_FADE_S instead of popping.
const GLOW_FADE_S := 0.3
var glow_fades := 0           # tests
func _rebuild_glows() -> void:
	var had := {}
	for g in _glows:
		var gn = g["node"]
		if is_instance_valid(gn):
			had[g["furniture"]] = true
			if reduced_motion or not is_inside_tree():
				gn.queue_free()
			else:
				glow_fades += 1
				var tw: Tween = gn.create_tween()
				tw.tween_property(gn, "modulate:a", 0.0, GLOW_FADE_S)
				tw.tween_callback(gn.queue_free)
	_glows.clear()
	if room == null or not lamps_lit():
		return
	for n in room.placement_nodes():
		if n is FurnitureNode and _is_lamp(n) and lamp_on(str(n.placement_id)):
			var glow := _make_glow(str(n.furniture_id))
			glow_layer.add_child(glow)
			if not reduced_motion and is_inside_tree():
				var a: float = glow.modulate.a
				glow.modulate.a = 0.0
				glow_fades += 1
				glow.create_tween().tween_property(glow, "modulate:a", a, GLOW_FADE_S)
			_glows.append({"node": glow, "furniture": n})
	_sync_glow_positions()

func _sync_glow_positions() -> void:
	var pulse := 1.0 if reduced_motion else 1.0 + 0.05 * sin(_pulse * 1.6) + 0.03 * sin(_pulse * 5.1) + 0.015 * sin(_pulse * 11.0)
	var night := lighting == "NIGHT"
	for g in _glows:
		var n: FurnitureNode = g["furniture"]
		var glow: Node2D = g["node"]
		if not is_instance_valid(n) or not is_instance_valid(glow):
			continue
		var xf := n.get_global_transform_with_canvas()
		var z := clampf(xf.get_scale().x, 0.2, 3.0)
		var head: float = glow.get_meta("head", 96.0)
		glow.global_position = xf.origin
		glow.scale = Vector2.ONE * z
		var bulb: Node2D = glow.get_node("Bulb")
		bulb.position = Vector2(0, -head)
		bulb.scale = Vector2.ONE * pulse * (1.15 if night else 0.85)
		var pool: Node2D = glow.get_node("Pool")
		# review round J minor: at night the light falls off over a wider pool around the lamp
		pool.scale = Vector2(1.0, 0.5) * (1.7 if night else 0.8) * pulse
		glow.visible = true

## Lamp light (G1): a warm additive halo at the bulb and an elliptical light pool on the floor.
func _make_glow(furniture_id := "") -> Node2D:
	var root := Node2D.new()
	root.z_as_relative = false
	root.z_index = 20
	var head := 100.0
	if furniture_id.begins_with("lamp_round_table"):
		head = 52.0
	elif furniture_id.begins_with("lamp_square_floor"):
		head = 104.0
	elif furniture_id.begins_with("lamp_wall"):
		head = 112.0
	root.set_meta("head", head)
	var add := CanvasItemMaterial.new()
	add.blend_mode = CanvasItemMaterial.BLEND_MODE_ADD
	var pool := Sprite2D.new()
	pool.name = "Pool"
	pool.texture = _pool_texture()
	pool.material = add
	pool.modulate = Color(1.0, 0.72, 0.38, 0.55)
	pool.position = Vector2(0, 4)
	root.add_child(pool)
	var bulb := Sprite2D.new()
	bulb.name = "Bulb"
	bulb.texture = _glow_texture()
	bulb.material = add
	bulb.modulate = Color(1.0, 0.80, 0.48, 0.85)
	root.add_child(bulb)
	return root

static func _radial(size: int, stops: PackedFloat32Array, cols: PackedColorArray) -> Texture2D:
	var gr := Gradient.new()
	gr.offsets = stops
	gr.colors = cols
	var t := GradientTexture2D.new()
	t.gradient = gr
	t.fill = GradientTexture2D.FILL_RADIAL
	t.fill_from = Vector2(0.5, 0.5)
	t.fill_to = Vector2(1.0, 0.5)
	t.width = size
	t.height = size
	return t

static func _glow_texture() -> Texture2D:
	if _glow_tex == null:
		_glow_tex = _radial(256, PackedFloat32Array([0.0, 0.12, 0.45, 1.0]),
			PackedColorArray([Color(1, 1, 0.92, 0.95), Color(1, 0.9, 0.7, 0.6), Color(1, 0.7, 0.4, 0.18), Color(1, 0.6, 0.3, 0.0)]))
	return _glow_tex

static func _pool_texture() -> Texture2D:
	if _pool_tex == null:
		_pool_tex = _radial(320, PackedFloat32Array([0.0, 0.5, 1.0]),
			PackedColorArray([Color(1, 0.85, 0.6, 0.55), Color(1, 0.7, 0.4, 0.22), Color(1, 0.6, 0.3, 0.0)]))
	return _pool_tex

static func _is_lamp(n: FurnitureNode) -> bool:
	var cat := str(n.meta.get("category", n.def.get("category", ""))).to_upper()
	if cat == "LIGHT":
		return true
	return str(n.furniture_id).begins_with("lamp")

static func lighting_of(hour: int) -> String:
	var h := posmod(hour, 24)
	if h >= 5 and h <= 6:
		return "DAWN"
	if h >= 7 and h <= 16:
		return "DAY"
	if h >= 17 and h <= 18:
		return "DUSK"
	return "NIGHT"

## Very light seasonal wash on top of day/night. November (current) is amber.
static func season_tint(month: int) -> Color:
	var m := posmod(month - 1, 12) + 1 if month > 0 else 0
	match m:
		12, 1, 2:
			return Color(0.70, 0.82, 1.0, 0.045)
		3, 4, 5:
			return Color(0.80, 1.0, 0.78, 0.035)
		6, 7, 8:
			return Color(1.0, 0.95, 0.70, 0.03)
		9, 10, 11:
			return Color(1.0, 0.72, 0.42, 0.05)
		_:
			return Color(1, 1, 1, 0)

func set_season_month(month: int) -> void:
	season_month = month
	if season_overlay != null:
		season_overlay.color = season_tint(month)
