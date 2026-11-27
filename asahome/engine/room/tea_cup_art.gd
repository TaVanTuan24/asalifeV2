## Round I art (approved): the tea cup v2 for the tea micro-moment. Canvas 96x128, anchor [39,126].
## Draw order: inner porcelain -> the tea fill, clipped to the inner mask (its row spans from the
## manifest) -> shell -> the target line (drawn from the mask spans at THIS cup's level, 0.70..0.85;
## the baked 78% line layer is not used) -> steam f0..f2 at 4 fps.
class_name TeaCupArt
extends RefCounted

const DIR := "res://assets/minigame/tea_cup/"
const MANIFEST := DIR + "tea_cup_items_v2.json"
const STEAM_FPS := 4.0

static var _cache: TeaCupArt = null

var ok := false
var inner: Texture2D
var shell: Texture2D
var steam: Array = []
var spans := {}            # row y -> Vector2i(x0, x1) inclusive
var top_y := 76
var bottom_edge := 113
var rows := 37
var anchor := Vector2(39, 126)
var centre := Vector2(39, 95)   # the inner's middle (what the gauge centres)
var body_w := 65.0
## Review round K UX 3: the tea fill is a smoothly filtered alpha mask (built once from the row
## spans at MASK_SS x, the wall edge interpolated between row centres) instead of one rect per row.
const MASK_SS := 4
var mask_tea: ImageTexture      # tea colour, light at the top to deep at the bottom, soft alpha edge
var mask_white: ImageTexture    # the same coverage in white (the tolerance band tint)
## Review round K UX 3: a 2x / 3x / 4x cup set drops in later as <name>_<k>x.png (UiBars.pick_k);
## the 1x is the v2 file itself. Coordinates stay in 1x canvas px.
var k := 1

## Review round J TECH: soft-evict (props): drop the cached cup and forget it in the ledger.
static func release_cache() -> void:
	if _cache == null:
		return
	for t in [_cache.inner, _cache.shell] + _cache.steam:
		if t != null:
			TextureLedger.forget((t as Texture2D).resource_path)
	_cache = null

## Review round J TECH: idle = only the cache itself holds the art (no node keeps it).
static func cache_idle() -> bool:
	return _cache != null and _cache.get_reference_count() <= 2

static func get_art(need := 1.0) -> TeaCupArt:
	if _cache == null:
		_cache = TeaCupArt.new()
		TextureLedger.register_evictor("TeaCupArt", "props", TeaCupArt.cache_idle, TeaCupArt.release_cache)
		_cache._load()
	var want := pick_k(need)
	if _cache.ok and want != _cache.k:
		_cache._load_k(want)
	return _cache

## The variant for [need] texture px per 1x px: 1 (the v2 files) or a <name>_<k>x set.
static func pick_k(need: float) -> int:
	var ks: Array = [1]
	for kk in UiBars.available(DIR, "tea_cup_inner_v2"):
		if int(kk) > 1 and ResourceLoader.exists(UiBars._path(DIR, "tea_cup_shell_v2", int(kk))):
			ks.append(int(kk))
	var out: int = ks.back()
	for kk in ks:
		if float(kk) >= need - 0.01:
			out = kk
			break
	UiBars._note("tea_cup", need, out)
	return out

func _name(base: String, kk: int) -> String:
	return DIR + base + ".png" if kk <= 1 else UiBars._path(DIR, base, kk)

func _load_k(kk: int) -> void:
	var i2 := RoomXmasArt._tex_at(_name("tea_cup_inner_v2", kk), "props")
	var s2 := RoomXmasArt._tex_at(_name("tea_cup_shell_v2", kk), "props")
	var st: Array = []
	for i in 3:
		var t := RoomXmasArt._tex_at(_name("tea_cup_steam_v2_f%d" % i, kk), "props")
		if t == null:
			t = RoomXmasArt._tex_at(_name("tea_cup_steam_v2_f%d" % i, 1), "props")
		st.append(t)
	if i2 == null or s2 == null:
		return
	inner = i2
	shell = s2
	steam = st
	k = kk

func _load() -> void:
	var d = JSON.parse_string(FileAccess.get_file_as_string(MANIFEST)) if FileAccess.file_exists(MANIFEST) else null
	if not d is Dictionary:
		return
	var inn: Dictionary = d.get("inner", {})
	top_y = int(inn.get("top_y", 76))
	bottom_edge = int(inn.get("bottom_edge_y", 113))
	rows = int(inn.get("height_rows", 37))
	var r: Array = inn.get("rect", [7, 76, 65, 37])
	body_w = float(r[2])
	centre = Vector2(float(r[0]) + float(r[2]) * 0.5, float(r[1]) + float(r[3]) * 0.5)
	var a: Array = d.get("anchor", [39, 126])
	anchor = Vector2(float(a[0]), float(a[1]))
	var sp: Dictionary = inn.get("spans_inclusive", {})
	for k in sp:
		spans[int(k)] = Vector2i(int(sp[k][0]), int(sp[k][1]))
	inner = RoomXmasArt._tex_at(DIR + "tea_cup_inner_v2.png", "props")
	shell = RoomXmasArt._tex_at(DIR + "tea_cup_shell_v2.png", "props")
	for i in 3:
		var t := RoomXmasArt._tex_at(DIR + "tea_cup_steam_v2_f%d.png" % i, "props")
		if t != null:
			steam.append(t)
	ok = inner != null and shell != null and steam.size() == 3 and not spans.is_empty()
	if ok:
		_build_walls()
		_measure_boxes()
		_build_masks()

## Left / right wall (1x canvas px, right edge exclusive) at canvas height [yf]. Review r11 UX P1-2:
## the manifest spans hold one value for runs of 3-7 rows, so interpolating row to row still left a
## stair; the wall now goes through the MIDDLE of each run (a piecewise-linear slope, no steps).
var _wl: PackedVector2Array = PackedVector2Array()   # (y, x) knots of the left wall
var _wr: PackedVector2Array = PackedVector2Array()   # (y, x) knots of the right wall (exclusive edge)
func _build_walls() -> void:
	_wl = _knots(0)
	_wr = _knots(1)

func _knots(side: int) -> PackedVector2Array:
	var out := PackedVector2Array()
	var y := top_y
	while y < bottom_edge:
		var v: int = span_at(y)[side]
		var e := y
		while e + 1 < bottom_edge and span_at(e + 1)[side] == v:
			e += 1
		var x := float(v) + (1.0 if side == 1 else 0.0)
		if out.is_empty():
			out.append(Vector2(float(top_y), x))
		out.append(Vector2((float(y) + float(e) + 1.0) * 0.5, x))
		y = e + 1
	if not out.is_empty():
		out.append(Vector2(float(bottom_edge), out[out.size() - 1].y))
	return out

static func _lerp_knots(k: PackedVector2Array, yf: float) -> float:
	if k.is_empty():
		return 0.0
	if yf <= k[0].x:
		return k[0].y
	for i in range(1, k.size()):
		if yf <= k[i].x:
			var u := (yf - k[i - 1].x) / maxf(0.0001, k[i].x - k[i - 1].x)
			return lerpf(k[i - 1].y, k[i].y, u)
	return k[k.size() - 1].y

func wall_at(yf: float) -> Vector2:
	if _wl.is_empty():
		_build_walls()
	return Vector2(_lerp_knots(_wl, yf), _lerp_knots(_wr, yf))

## Review r11 UX P1-2: the painted bounds of the whole set (shell + handle + steam), canvas px.
var shell_box := Rect2(3, 72, 90, 54)
var steam_box := Rect2(28, 7, 23, 63)
func _measure_boxes() -> void:
	var b := _alpha_box(shell)
	if b.size.x > 0:
		shell_box = b
	var sb := Rect2()
	for t in steam:
		var r := _alpha_box(t)
		if r.size.x > 0:
			sb = r if sb.size.x <= 0 else sb.merge(r)
	if sb.size.x > 0:
		steam_box = sb

static func _alpha_box(t: Texture2D) -> Rect2:
	if t == null:
		return Rect2()
	var im := t.get_image()
	if im == null:
		return Rect2()
	if im.is_compressed():
		im = im.duplicate()
		im.decompress()
	var sc := float(im.get_width()) / 96.0
	var r := im.get_used_rect()
	return Rect2(Vector2(r.position) / sc, Vector2(r.size) / sc)

func _build_masks() -> void:
	var ss := MASK_SS
	var w := 96 * ss
	var h := 128 * ss
	var tea := Image.create(w, h, false, Image.FORMAT_RGBA8)
	var wh := Image.create(w, h, false, Image.FORMAT_RGBA8)
	var light := Color(0.84, 0.56, 0.30)
	var deep := Color(0.62, 0.36, 0.17)
	for yy in range(top_y * ss, bottom_edge * ss):
		var yf := (float(yy) + 0.5) / float(ss)
		var wl := wall_at(yf) * float(ss)
		var kk := clampf((yf - float(top_y)) / maxf(1.0, float(bottom_edge - top_y)), 0.0, 1.0)
		var col := light.lerp(deep, kk)
		# the bottom row eases out too (no hard cut where the mask ends)
		var va := clampf(float(bottom_edge * ss - yy) / float(ss), 0.0, 1.0)
		for xx in range(maxi(0, floori(wl.x) - 1), mini(w, ceili(wl.y) + 1)):
			var cov := clampf(minf(float(xx) + 1.0, wl.y) - maxf(float(xx), wl.x), 0.0, 1.0) * va
			if cov > 0.0:
				tea.set_pixel(xx, yy, Color(col.r, col.g, col.b, cov))
				wh.set_pixel(xx, yy, Color(1, 1, 1, cov))
	mask_tea = ImageTexture.create_from_image(tea)
	mask_white = ImageTexture.create_from_image(wh)

## Draw rows [y_from, y_to) (fractional 1x canvas rows) of [mask] on [ci], canvas (0,0) at [o],
## canvas px scale [s], tinted [mod]; filtered linearly so the walls are smooth.
func draw_mask(ci: CanvasItem, mask: Texture2D, o: Vector2, s: float, y_from: float, y_to: float, mod := Color.WHITE) -> void:
	if mask == null or y_to <= y_from:
		return
	var ss := float(MASK_SS)
	ci.draw_texture_rect_region(mask, Rect2(o + Vector2(0, y_from * s), Vector2(96.0 * s, (y_to - y_from) * s)),
		Rect2(0, y_from * ss, 96.0 * ss, (y_to - y_from) * ss), mod, false, true)

## Canvas row of fill level [p] (0..1): rows >= this are tea (the manifest's fill rule).
func row_for(p: float) -> int:
	return bottom_edge - int(round(clampf(p, 0.0, 1.0) * rows))

## The mask span nearest row [y] (rows outside the inner clamp to its top / bottom).
func span_at(y: int) -> Vector2i:
	var yy := clampi(y, top_y, bottom_edge - 1)
	return spans.get(yy, Vector2i(int(centre.x), int(centre.x)))
