## Review round J ART (approved; ui_bars v2 1x/2x/3x at 21:34): hand-drawn UI pieces with density variants: the ui_bars set (tea
## panel 9-slice, tea saucer, guest panel 9-slice, guest gauge tray 9-slice) and the guest bar
## icons (heart, ball, fish, millet, bone, carrot, seed, acorn). Files are <base>_1x / _2x and an
## optional _3x (drops in later, no code change).
## The variant comes from the REAL on-screen size: the project stretches canvas_items, so a canvas
## px is stretch_scale screen px, and a dp is cpd canvas px. For a piece drawn at D canvas px from a
## 1x unit of U px, the screen needs D * screen_per_canvas px; the smallest variant whose texture
## has at least that many px wins, else the largest (no variant is upscaled when one fits).
## 9-slices are drawn through a scale transform so their borders keep their dp size whatever
## variant is chosen. Only the tea panel and the guest play panel use these; RoomR2._panel() is
## unchanged for the other panels.
class_name UiBars
extends RefCounted

const DIR := "res://assets/ui_bars/"
const ICON_DIR := "res://assets/guest_icons/"
const ICON_PX := 24          # 1x guest icon
const PLATE_PX := 180        # 1x tea saucer
## 9-slice texture margins at 1x (l = t = r = b); variant k multiplies them
const NINE := {"ui_tea_panel_9s": 28, "ui_guest_panel_9s": 18, "ui_guest_gauge_9s": 12}
const KS := [1, 2, 3, 4]   # round K UX 3: a 4x (tea cup) set is accepted too
static var _tex := {}        # path -> Texture2D (or null)
static var picks: Array = [] # tests / previews: [base, need px per 1x px, chosen k]

## Screen px per canvas px of [ci] (the stretch scale times any canvas / node scale).
static func screen_per_canvas(ci: CanvasItem) -> float:
	if ci == null or not ci.is_inside_tree():
		return 1.0
	var vp := ci.get_viewport()
	var s := vp.get_final_transform().get_scale().x if vp != null else 1.0
	return absf(ci.get_global_transform_with_canvas().get_scale().x) * s

static func _path(dir: String, base: String, k: int) -> String:
	return dir + "%s_%dx.png" % [base, k]

static var _avail := {}      # dir + base -> [k...] (looked up once per run)
static func available(dir: String, base: String) -> Array:
	var key := dir + base
	if _avail.has(key):
		return _avail[key]
	var out: Array = []
	for k in KS:
		if ResourceLoader.exists(_path(dir, base, k)):
			out.append(k)
	_avail[key] = out
	return out

## The smallest variant with >= [need] texture px per 1x px, else the largest there is (0: none).
static func pick_k(dir: String, base: String, need: float) -> int:
	var ks := available(dir, base)
	if ks.is_empty():
		return 0
	var k: int = ks.back()
	for c in ks:
		if float(c) >= need - 0.01:
			k = c
			break
	_note(base, need, k)
	return k

static func _note(base: String, need: float, k: int) -> void:
	for p in picks:
		if p[0] == base:
			p[1] = need
			p[2] = k
			return
	picks.append([base, need, k])

static var _used := {}        # round M tech P3 3: path -> the frame it was last drawn
static func tex_k(dir: String, base: String, k: int) -> Texture2D:
	var p := _path(dir, base, k)
	if not _tex.has(p):
		_tex[p] = RoomXmasArt._tex_at(p, "props") if k > 0 else null
	_used[p] = Engine.get_process_frames()
	return _tex[p]

## Round M tech P3 3 (LOW_MEMORY): drops the 9-slice textures not drawn in the last [frames]
## frames (a hidden card's frame); they load again on their next draw. Returns how many went.
static func release_unused(frames := 3) -> int:
	var now := Engine.get_process_frames()
	var n := 0
	for p in _tex.keys():
		if now - int(_used.get(p, -1000000)) > frames:
			if _tex[p] != null:
				TextureLedger.forget(str(p))
				n += 1
			_tex.erase(p)
			_used.erase(p)
	# review round N tech P2 1: the cached StyleBoxTexture of a dropped texture holds it too: drop
	# "name@k" whose texture went (or that was not drawn lately), else the texture never frees
	for key in _boxes.keys():
		var parts := str(key).split("@")
		var p2 := _path(DIR, parts[0], int(parts[1])) if parts.size() == 2 else ""
		if not _tex.has(p2):
			_boxes.erase(key)
			boxes_dropped += 1
	return n
static var boxes_dropped := 0   # tests

## The texture for a piece of [base] drawn [canvas_px] wide from a [unit_px] 1x texture on [ci].
static func tex_for(dir: String, base: String, canvas_px: float, unit_px: float, ci: CanvasItem) -> Texture2D:
	var need := canvas_px * screen_per_canvas(ci) / maxf(1.0, unit_px)
	return tex_k(dir, base, pick_k(dir, base, need))

static func icon(id: String, canvas_px: float, ci: CanvasItem) -> Texture2D:
	return tex_for(ICON_DIR, "guest_icon_" + id, canvas_px, ICON_PX, ci)

static func plate(canvas_px: float, ci: CanvasItem) -> Texture2D:
	return tex_for(DIR, "ui_tea_plate", canvas_px, PLATE_PX, ci)

## Round K TECH 6: one StyleBoxTexture per (name, k), built once (draw_nine runs every redraw).
static var _boxes := {}   # "name@k" -> StyleBoxTexture
static var boxes_built := 0   # tests
static func _nine_box(name: String, k: int) -> StyleBoxTexture:
	var key := "%s@%d" % [name, k]
	if _boxes.has(key):
		return _boxes[key]
	var t := tex_k(DIR, name, k)
	if t == null:
		return null
	boxes_built += 1
	var sb := StyleBoxTexture.new()
	sb.texture = t
	var m := float(int(NINE.get(name, 12)) * k)
	sb.texture_margin_left = m
	sb.texture_margin_top = m
	sb.texture_margin_right = m
	sb.texture_margin_bottom = m
	sb.axis_stretch_horizontal = StyleBoxTexture.AXIS_STRETCH_MODE_STRETCH
	sb.axis_stretch_vertical = StyleBoxTexture.AXIS_STRETCH_MODE_STRETCH
	_boxes[key] = sb
	return sb

## Draws 9-slice [name] into [rect] of [ci] with dp-sized borders (1x border m -> m dp), from the
## variant that is not upscaled on screen. Returns the variant used (0 = art missing).
static func draw_nine(ci: CanvasItem, name: String, rect: Rect2) -> int:
	var dp := ScreenLayout.dp(1.0)
	var k := pick_k(DIR, name, dp * screen_per_canvas(ci))
	var sb := _nine_box(name, k)
	if sb == null:
		return 0
	_used[_path(DIR, name, k)] = Engine.get_process_frames()   # round N tech P2 1: a cached box draw is a use
	var s := dp / float(k)   # canvas px per texture px
	ci.draw_set_transform(rect.position, 0.0, Vector2(s, s))
	ci.draw_style_box(sb, Rect2(Vector2.ZERO, rect.size / s))
	ci.draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	return k

## [panel] gets 9-slice [name] as its background (drawn under its children) and explicit content
## margins (canvas px). Returns false when the art is missing (the caller keeps its own style).
static func paint_panel(panel: Control, name: String, content_lr: float, content_tb: float) -> bool:
	if available(DIR, name).is_empty():
		return false
	var e := StyleBoxEmpty.new()
	e.content_margin_left = content_lr
	e.content_margin_right = content_lr
	e.content_margin_top = content_tb
	e.content_margin_bottom = content_tb
	panel.add_theme_stylebox_override("panel", e)
	panel.set_meta("painted", name)
	if not panel.has_meta("painted_cb"):
		panel.set_meta("painted_cb", true)
		panel.draw.connect(func():
			var n := str(panel.get_meta("painted", ""))
			if n != "":
				panel.set_meta("painted_k", draw_nine(panel, n, Rect2(Vector2.ZERO, panel.size))))
	panel.queue_redraw()
	return true

static func unpaint_panel(panel: Control, restore: StyleBox) -> void:
	panel.set_meta("painted", "")
	if restore != null:
		panel.add_theme_stylebox_override("panel", restore)
	panel.queue_redraw()

static func release() -> void:
	_boxes = {}
	for p in _tex:
		if _tex[p] != null:
			TextureLedger.forget(str(p))
	_tex = {}
