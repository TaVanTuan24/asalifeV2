## G7 photo mode: the HUD steps aside, the camera eases in toward Asa, and a shutter button saves
## the room as a PNG inside the app (user://photos/, newest 30 kept). Nothing leaves the device:
## Wave 3 (t282): after a shot, "Lưu vào máy" saves it to the phone gallery (Pictures/AsaLife) and
## "Chia sẻ" opens the Android share sheet. Both are done by Kotlin in the main process (path checked,
## FileProvider for sharing); the engine only asks with the file path and shows the answer.
class_name RoomPhotoMode
extends CanvasLayer

const PHOTO_DIR := "user://photos/"
const KEEP := 30
const ZOOM_IN := 1.55            # relative to the fit zoom
const T_VI := {"hint": "Kéo để di chuyển, chụm hai ngón để thu phóng", "saved": "Đã lưu ảnh trong app", "close": "Xong",
	"save": "Lưu vào máy", "share": "Chia sẻ", "gallery_ok": "Đã lưu vào thư viện ảnh (Pictures/AsaLife)", "gallery_fail": "Chưa lưu được ảnh, thử lại sau nha",
	"permission": "Cần cho phép lưu ảnh trong Cài đặt của máy", "share_fail": "Chưa mở được chia sẻ, thử lại sau nha"}
const T_EN := {"hint": "Drag to move, pinch to zoom", "saved": "Photo saved in the app", "close": "Done",
	"save": "Save to phone", "share": "Share", "gallery_ok": "Saved to your gallery (Pictures/AsaLife)", "gallery_fail": "Couldn't save the photo, try again later",
	"permission": "Allow saving photos in the phone's Settings", "share_fail": "Couldn't open sharing, try again later"}

var main
var english := false
var photo_dir := PHOTO_DIR      # tests point this at a scratch folder
var active := false
var last_path := ""
var shots := 0
var root: Control
var btn_shutter: Button
var btn_close: Button
var btn_save: Button
var btn_share: Button
var export_requests: Array = []   # [action, path] (tests)
var last_result := {}
var hint: Label
var toast: Label
var flash: ColorRect
var _toast_t := 0.0
var _flash_t := 0.0
var _hud_was := true
var _edit_was := true
var _cam_companion_was := false

func _ready() -> void:
	layer = 60
	root = Control.new()
	root.name = "PhotoUi"
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(root)
	flash = ColorRect.new()
	flash.name = "Flash"
	flash.color = Color(1, 1, 1, 0)
	flash.set_anchors_preset(Control.PRESET_FULL_RECT)
	flash.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(flash)
	btn_shutter = Button.new()
	btn_shutter.name = "Shutter"
	btn_shutter.focus_mode = Control.FOCUS_NONE
	btn_shutter.custom_minimum_size = Vector2(88, 88)
	btn_shutter.size = Vector2(88, 88)
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 1, 1, 0.95) if st != "pressed" else Color(1, 0.86, 0.9)
		sb.border_color = Color(0.95, 0.6, 0.72)
		sb.set_border_width_all(6)
		sb.set_corner_radius_all(44)
		btn_shutter.add_theme_stylebox_override(st, sb)
	btn_shutter.pressed.connect(shoot)
	root.add_child(btn_shutter)
	btn_close = Button.new()
	btn_close.name = "Close"
	btn_close.focus_mode = Control.FOCUS_NONE
	btn_close.custom_minimum_size = Vector2(120, 56)
	btn_close.add_theme_font_size_override("font_size", 22)
	btn_close.add_theme_color_override("font_color", RoomHud.INK)
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 0.95, 0.96, 0.95)
		sb.set_corner_radius_all(28)
		sb.border_color = Color(0.9, 0.8, 0.84)
		sb.set_border_width_all(1)
		btn_close.add_theme_stylebox_override(st, sb)
	btn_close.pressed.connect(exit)
	root.add_child(btn_close)
	btn_save = _small_button("SaveGallery")
	btn_save.pressed.connect(func(): request_export("PHOTO_SAVE"))
	btn_share = _small_button("Share")
	btn_share.pressed.connect(func(): request_export("PHOTO_SHARE"))
	hint = Label.new()
	hint.name = "Hint"
	hint.add_theme_font_size_override("font_size", 18)
	hint.add_theme_color_override("font_color", Color.WHITE)
	hint.add_theme_color_override("font_outline_color", Color(0.3, 0.2, 0.25, 0.8))
	hint.add_theme_constant_override("outline_size", 6)
	hint.mouse_filter = Control.MOUSE_FILTER_IGNORE
	root.add_child(hint)
	toast = Label.new()
	toast.name = "Toast"
	toast.add_theme_font_size_override("font_size", 22)
	toast.add_theme_color_override("font_color", RoomHud.INK)
	var tsb := StyleBoxFlat.new()
	tsb.bg_color = Color(1, 0.97, 0.9, 0.96)
	tsb.set_corner_radius_all(18)
	for side in ["left", "right"]:
		tsb.set("content_margin_" + side, 18)
	for side in ["top", "bottom"]:
		tsb.set("content_margin_" + side, 8)
	toast.add_theme_stylebox_override("normal", tsb)
	toast.mouse_filter = Control.MOUSE_FILTER_IGNORE
	toast.visible = false
	root.add_child(toast)
	visible = false

func _t() -> Dictionary:
	return T_EN if english else T_VI

func _small_button(n: String) -> Button:
	var b := Button.new()
	b.name = n
	b.focus_mode = Control.FOCUS_NONE
	b.custom_minimum_size = Vector2(170, 56)
	b.add_theme_font_size_override("font_size", 20)
	b.add_theme_color_override("font_color", RoomHud.INK)
	for st in ["normal", "hover", "pressed"]:
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 0.97, 0.98, 0.96) if st != "pressed" else Color(1, 0.86, 0.9)
		sb.border_color = Color(0.9, 0.65, 0.74)
		sb.set_border_width_all(2)
		sb.set_corner_radius_all(22)
		b.add_theme_stylebox_override(st, sb)
	b.visible = false
	root.add_child(b)
	return b

## Wave 3: ask Kotlin to save the last photo to the gallery or to share it.
func request_export(action: String) -> void:
	if last_path == "":
		return
	var abs_path := ProjectSettings.globalize_path(last_path)
	export_requests.append([action, abs_path])
	if main != null and main.client != null:
		main.client.send(BridgeProtocol.make("event.ui", {"action": action, "path": abs_path}))

## host `photo.result` {action, ok, reason}
func on_result(p: Dictionary) -> void:
	last_result = p
	var t := _t()
	var ok := bool(p.get("ok", false))
	var reason := str(p.get("reason", ""))
	if str(p.get("action", "")) == "PHOTO_SAVE":
		toast.text = t["gallery_ok"] if ok else (t["permission"] if reason == "permission" else t["gallery_fail"])
	elif not ok:
		toast.text = t["share_fail"]
	else:
		return
	toast.visible = true
	_toast_t = 2.6
	_place()

func _view() -> Vector2:
	if main != null and main.layout != null:
		return main.layout.view
	return get_viewport().get_visible_rect().size if get_viewport() != null else Vector2(1280, 720)

func _place() -> void:
	var vs := _view()
	var t := _t()
	btn_close.text = t["close"]
	hint.text = t["hint"]
	btn_shutter.position = Vector2((vs.x - 88.0) * 0.5, vs.y - 88.0 - 28.0)
	btn_close.position = Vector2(vs.x - 120.0 - 24.0, 24.0)
	hint.reset_size()
	hint.position = Vector2((vs.x - hint.size.x) * 0.5, 28.0)
	toast.reset_size()
	toast.position = Vector2((vs.x - toast.size.x) * 0.5, vs.y - 88.0 - 28.0 - toast.size.y - 16.0)
	btn_save.text = t["save"]
	btn_share.text = t["share"]
	btn_save.position = Vector2(24.0, vs.y - 56.0 - 44.0)
	btn_share.position = Vector2(vs.x - 170.0 - 24.0, vs.y - 56.0 - 44.0)

func _edit_hud():
	if main == null or main.editor == null or not ("hud" in main.editor):
		return null
	return main.editor.hud

func enter() -> void:
	if active:
		return
	active = true
	visible = true
	if main != null:
		if main.room_hud != null:
			_hud_was = main.room_hud.visible
			main.room_hud.visible = false
		var eh = _edit_hud()
		if eh != null:
			_edit_was = eh.visible
			eh.visible = false
		if main.has_method("hide_asa_speech"):
			main.hide_asa_speech()
		var cam = main.camera
		var ctl = main.room.asa_layer.get_node_or_null("AsaController") if main.room != null and main.room.asa_layer != null else null
		if cam != null:
			_cam_companion_was = bool(cam.companion)
			cam.companion = false   # no follow while framing a photo
			cam.set_zoom_target(maxf(cam.fit_zoom * ZOOM_IN, cam.target_zoom))
			if ctl != null and ctl.asa != null:
				cam.target_pos = cam.clamp_pos(ctl.asa.position + Vector2(0, -60), cam.target_zoom)
			if cam.reduced_motion:
				cam._snap()
	_place()

func exit() -> void:
	if not active:
		return
	active = false
	visible = false
	toast.visible = false
	btn_save.visible = false
	btn_share.visible = false
	if main != null:
		if main.room_hud != null:
			main.room_hud.visible = _hud_was
		var eh = _edit_hud()
		if eh != null:
			eh.visible = _edit_was
		if main.camera != null:
			if _cam_companion_was and main.has_method("enter_companion_view"):
				main.enter_companion_view()
			else:
				main.camera.reset_view()

## Saves the current frame without the photo-mode buttons. Returns the path ("" when headless).
func shoot() -> String:
	if not active:
		return ""
	shots += 1
	var path := photo_dir + "asahome_%s_%d.png" % [HomeClock.datetime_string().replace(":", "").replace("-", "").replace("T", "_"), shots]
	last_path = path
	if get_viewport() == null or DisplayServer.get_name() == "headless":
		_after_shot(false)
		return ""
	root.visible = false
	await RenderingServer.frame_post_draw
	var img := get_viewport().get_texture().get_image()
	root.visible = true
	var ok := false
	if img != null and not img.is_empty():
		DirAccess.make_dir_recursive_absolute(photo_dir)
		ok = img.save_png(path) == OK
	_after_shot(ok)
	return path if ok else ""

func _after_shot(ok: bool) -> void:
	_flash_t = 0.0 if main != null and main.reduced_motion else 0.35
	if main != null and main.home_sfx != null:
		main.home_sfx.play("tip")
	btn_save.visible = ok
	btn_share.visible = ok
	if ok:
		prune()
		# wave 2: the photo index lives in Kotlin (task "photo", keepsakes, memory book)
		if main != null and main.get("home_life") != null:
			var g = main.room_guests
			var who: String = str(g.kind) if g != null and g.phase == "stay" else ""
			main.home_life.set_local("photos", last_path.get_file(), "%s|%s" % [HomeClock.date_string(), who])
	toast.text = _t()["saved"]
	toast.visible = true
	_toast_t = 2.2
	_place()

func photos() -> Array:
	var out: Array = []
	var d := DirAccess.open(photo_dir)
	if d == null:
		return out
	for f in d.get_files():
		if f.ends_with(".png"):
			out.append(f)
	out.sort()
	return out

func prune() -> void:
	var all := photos()
	for i in maxi(0, all.size() - KEEP):
		DirAccess.remove_absolute(ProjectSettings.globalize_path(photo_dir + str(all[i])))

func _process(delta: float) -> void:
	if _flash_t > 0.0:
		_flash_t = maxf(0.0, _flash_t - delta)
		flash.color.a = _flash_t / 0.35 * 0.8
	elif flash.color.a != 0.0:
		flash.color.a = 0.0
	if _toast_t > 0.0:
		_toast_t -= delta
		if _toast_t <= 0.0:
			toast.visible = false

func _unhandled_input(event: InputEvent) -> void:
	if active and event.is_action_pressed("ui_cancel"):
		exit()
		get_viewport().set_input_as_handled()
