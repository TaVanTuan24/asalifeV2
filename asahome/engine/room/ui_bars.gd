## Review round J ART (approved): the hand-drawn UI bars (assets/ui_bars, ui_bars.json): the tea
## panel 9-slice, the tea saucer (replaces the pink disc), the guest panel 9-slice and the guest
## gauge tray 9-slice, each in 1x and 2x. 2x when the effective scale (cpd * scale, i.e.
## ScreenLayout.dp(1)) is above 1.5, else 1x (this rule wins over the json / README wording).
## Only the tea panel and the guest play panel use them; the shared RoomR2._panel() is unchanged.
class_name UiBars
extends RefCounted

const DIR := "res://assets/ui_bars/"
## texture margins (l, t, r, b) at 1x; 2x doubles them
const NINE := {"ui_tea_panel_9s": 28, "ui_guest_panel_9s": 18, "ui_guest_gauge_9s": 12}
static var _tex := {}   # "name|1x" -> Texture2D or null

static func eff_scale() -> float:
	return ScreenLayout.dp(1.0)

static func variant(scale := -1.0) -> String:
	var s := eff_scale() if scale < 0.0 else scale
	return "2x" if s > 1.5 else "1x"

static func tex(name: String, scale := -1.0) -> Texture2D:
	var key := "%s|%s" % [name, variant(scale)]
	if not _tex.has(key):
		_tex[key] = RoomXmasArt._tex_at(DIR + "%s_%s.png" % [name, variant(scale)], "props")
	return _tex[key]

## A StyleBoxTexture for 9-slice [name] with explicit content margins (canvas px).
static func box(name: String, content_lr: float, content_tb: float, scale := -1.0) -> StyleBoxTexture:
	var t := tex(name, scale)
	if t == null:
		return null
	var sb := StyleBoxTexture.new()
	sb.texture = t
	var m: float = float(NINE.get(name, 12)) * (2.0 if variant(scale) == "2x" else 1.0)
	sb.texture_margin_left = m
	sb.texture_margin_top = m
	sb.texture_margin_right = m
	sb.texture_margin_bottom = m
	sb.axis_stretch_horizontal = StyleBoxTexture.AXIS_STRETCH_MODE_STRETCH
	sb.axis_stretch_vertical = StyleBoxTexture.AXIS_STRETCH_MODE_STRETCH
	sb.content_margin_left = content_lr
	sb.content_margin_right = content_lr
	sb.content_margin_top = content_tb
	sb.content_margin_bottom = content_tb
	return sb

static func release() -> void:
	for k in _tex:
		var t = _tex[k]
		if t != null:
			TextureLedger.forget((t as Texture2D).resource_path)
	_tex = {}
