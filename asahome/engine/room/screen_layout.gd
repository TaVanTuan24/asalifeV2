## Screen layout for the room view (vc18: AsaHome runs in sensorLandscape on phones).
## All values are viewport (canvas) units. Landscape (G6, P1 slice): no left column any more; the
## coin jar and info chips float in the top margin, the icon dock sits bottom right under the editor
## column, and the camera fits the room between the left edge and the editor column. Portrait (desktop previews, tablets that ignore the lock): top row + bottom bar.
## Safe-area insets (display cutout, gesture bar) are added on every side.
class_name ScreenLayout
extends RefCounted

const PAD := 16.0
const LEFT_W := 200.0      # width of the debug buttons / toast offset (the nav column itself is gone)
const RIGHT_W := 260.0     # editor column

var view := Vector2(1280, 720)
var landscape := true
var safe_lt := Vector2.ZERO   # left/top safe inset
var safe_rb := Vector2.ZERO   # right/bottom safe inset

static func make(p_view: Vector2, p_safe_lt := Vector2.ZERO, p_safe_rb := Vector2.ZERO) -> ScreenLayout:
	var l := ScreenLayout.new()
	l.view = p_view
	l.landscape = p_view.x >= p_view.y
	l.safe_lt = p_safe_lt
	l.safe_rb = p_safe_rb
	return l

## Review r2: previews force the POCO F5 value (about 1.65) so desktop captures match the phone.
static var forced_cpd := 0.0
const MIN_SP := 14.0       # body text never below 14 sp
const CAPTION_SP := 12.0   # captions (font sizes of 14 canvas px or less) never below 12 sp

## Canvas units per Android dp (wave 1, 48 dp touch targets). 1.0 on desktop / headless.
static func canvas_per_dp() -> float:
	if forced_cpd > 0.0:
		return forced_cpd
	if DisplayServer.get_name() == "headless" or not OS.has_feature("mobile"):
		return 1.0
	var dpi := float(DisplayServer.screen_get_dpi())
	var win := Vector2(DisplayServer.window_get_size())
	if dpi <= 0.0 or win.x <= 0.0 or win.y <= 0.0:
		return 1.0
	var base := Vector2(float(ProjectSettings.get_setting("display/window/size/viewport_width", 1280)),
		float(ProjectSettings.get_setting("display/window/size/viewport_height", 720)))
	var scale := minf(win.x / base.x, win.y / base.y)
	return clampf((dpi / 160.0) / maxf(scale, 0.1), 1.0, 2.2)

static func dp(v: float) -> float:
	return v * canvas_per_dp()

## Review r2: UI growth factor for widths and fonts on dense phones (half of canvas_per_dp's
## extra, so a 1280x720 canvas still fits its cards). 1.0 on desktop / headless.
static func ui_scale() -> float:
	return lerpf(1.0, canvas_per_dp(), 0.5)

## Review r2: every font size goes through here. Design sizes grow with ui_scale(), and nothing
## is smaller than 14 sp (captions, i.e. design sizes of 14 or less: 12 sp).
static func font(px: float) -> int:
	var min_sp := CAPTION_SP if px <= 14.0 else MIN_SP
	return int(round(maxf(px * ui_scale(), min_sp * canvas_per_dp())))

## Review r3 UX: one type scale in sp (title 20, section 17, body 14, caption 12). Older design
## sizes map onto it: 26+ title, 19+ section, 15+ body, smaller = caption.
const TITLE_SP := 20.0
const SECTION_SP := 17.0
const BODY_SP := 14.0
static func type_sp(px: float) -> float:
	if px >= 26.0:
		return TITLE_SP
	if px >= 19.0:
		return SECTION_SP
	if px >= 15.0:
		return BODY_SP
	return CAPTION_SP

static func type(px: float) -> int:
	return int(round(type_sp(px) * maxf(canvas_per_dp(), 1.0) * desktop_boost()))

## On desktop / headless (1 canvas unit per dp) the 1280x720 canvas is viewed larger than a phone,
## so the scale is shown a little bigger there; phones get exactly sp x canvas_per_dp.
static func desktop_boost() -> float:
	return 1.0 if canvas_per_dp() > 1.0 else 1.25

static func title() -> int: return type(26)
static func section() -> int: return type(19)
static func body() -> int: return type(16)
static func caption() -> int: return type(12)

## Review r2: a design width grown like the fonts (dialogs, text columns).
static func w(px: float) -> float:
	return round(px * ui_scale())

## Review r2: a touch target side, never under 48 dp.
static func touch(px := 48.0) -> float:
	return maxf(px, dp(48.0))

## Safe-area insets of the current window in viewport units (zero on desktop/headless).
static func current_safe_insets(vp: Viewport) -> Array:
	var none := [Vector2.ZERO, Vector2.ZERO]
	if not OS.has_feature("mobile") or DisplayServer.get_name() == "headless":
		return none
	var win := Vector2(DisplayServer.window_get_size())
	if win.x <= 0.0 or win.y <= 0.0:
		return none
	var safe := Rect2(DisplayServer.get_display_safe_area())
	var wpos := Vector2(DisplayServer.window_get_position())
	var k := vp.get_visible_rect().size / win
	var lt := (safe.position - wpos).max(Vector2.ZERO) * k
	var rb := ((wpos + win) - safe.end).max(Vector2.ZERO) * k
	return [lt, rb]

## Camera keep-out insets: the room is fitted inside view minus these.
func camera_inset_lt() -> Vector2:
	if landscape:
		return safe_lt + Vector2(PAD, 0)
	return safe_lt
func camera_inset_rb() -> Vector2:
	if landscape:
		return safe_rb + Vector2(PAD + RIGHT_W + PAD, 0)
	return safe_rb

func left_column_x() -> float: return safe_lt.x + PAD
func top_y() -> float: return safe_lt.y + PAD
func right_column_x() -> float: return view.x - safe_rb.x - PAD - RIGHT_W
func bottom_y() -> float: return view.y - safe_rb.y - PAD
