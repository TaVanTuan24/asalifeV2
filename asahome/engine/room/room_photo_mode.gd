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
const T_VI := {"hint": "Kéo để di chuyển, chụm hai ngón để thu phóng", "saved": "Đã chụp, ảnh lưu trong app", "close": "Xong",
	"save": "Lưu", "share": "Chia sẻ", "gallery_ok": "Đã lưu ảnh vào máy", "gallery_fail": "Chưa lưu được ảnh, thử lại sau nha",
	"permission": "Cần cho phép lưu ảnh trong Cài đặt của máy", "share_fail": "Chưa chia sẻ được ảnh, thử lại sau nha"}
const T_EN := {"hint": "Drag to move, pinch to zoom", "saved": "Photo taken, kept in the app", "close": "Done",
	"save": "Save", "share": "Share", "gallery_ok": "Photo saved to your phone", "gallery_fail": "Couldn't save the photo, try again later",
	"permission": "Allow saving photos in the phone's Settings", "share_fail": "Couldn't share the photo, try again later"}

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
	# review r3: a camera glyph so the round button reads as "take a photo"
	var cam_icon := HudIcon.make("camera", 44)
	cam_icon.name = "CameraGlyph"
	cam_icon.position = Vector2(22, 22)
	btn_shutter.add_child(cam_icon)
	btn_shutter.tooltip_text = ""
	root.add_child(btn_shutter)
	btn_close = Button.new()
	btn_close.name = "Close"
	btn_close.focus_mode = Control.FOCUS_NONE
	btn_close.custom_minimum_size = Vector2(ScreenLayout.w(120), ScreenLayout.touch(56))
	btn_close.add_theme_font_size_override("font_size", ScreenLayout.font(22))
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
	_build_shot_card()
	hint = Label.new()
	hint.name = "Hint"
	hint.add_theme_font_size_override("font_size", ScreenLayout.font(18))
	hint.add_theme_color_override("font_color", Color.WHITE)
	# review r2: a dark translucent pill instead of outlined text
	hint.add_theme_stylebox_override("normal", RoomHud.toast_style())
	hint.mouse_filter = Control.MOUSE_FILTER_IGNORE
	root.add_child(hint)
	toast = Label.new()
	toast.name = "Toast"
	toast.add_theme_font_size_override("font_size", ScreenLayout.font(22))
	toast.add_theme_color_override("font_color", Color.WHITE)
	toast.add_theme_stylebox_override("normal", RoomHud.toast_style())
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
	b.custom_minimum_size = Vector2(ScreenLayout.w(170), ScreenLayout.touch(56))
	b.add_theme_font_size_override("font_size", ScreenLayout.font(20))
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

## Review r3 UX: after a shot, a small card next to the shutter: the thumbnail with Lưu and
## Chia sẻ side by side (the buttons used to sit in the two bottom corners).
var shot_card: PanelContainer
var shot_thumb: TextureRect
const THUMB_W := 200.0
func _build_shot_card() -> void:
	shot_card = PanelContainer.new()
	shot_card.name = "ShotCard"
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 0.98, 0.97, 0.97)
	sb.set_corner_radius_all(18)
	sb.border_color = Color(0.9, 0.65, 0.74)
	sb.set_border_width_all(2)
	for side in ["left", "right", "top", "bottom"]:
		sb.set("content_margin_" + side, 10)
	shot_card.add_theme_stylebox_override("panel", sb)
	shot_card.visible = false
	var col := VBoxContainer.new()
	col.add_theme_constant_override("separation", 8)
	shot_card.add_child(col)
	shot_thumb = TextureRect.new()
	shot_thumb.name = "Thumb"
	shot_thumb.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	shot_thumb.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	shot_thumb.custom_minimum_size = Vector2(ScreenLayout.w(THUMB_W), ScreenLayout.w(THUMB_W) * 0.45)
	col.add_child(shot_thumb)
	var row := HBoxContainer.new()
	row.name = "ShotButtons"
	row.add_theme_constant_override("separation", 8)
	col.add_child(row)
	for b in [btn_save, btn_share]:
		root.remove_child(b)
		b.custom_minimum_size = Vector2(ScreenLayout.w(96), ScreenLayout.touch(48))
		b.size_flags_horizontal = Control.SIZE_EXPAND_FILL
		row.add_child(b)
	root.add_child(shot_card)

func _show_shot_card(img: Image) -> void:
	if img != null and not img.is_empty():
		var t := img.duplicate() as Image
		var w := int(ScreenLayout.w(THUMB_W))
		t.resize(w, maxi(1, int(float(w) * float(img.get_height()) / maxf(1.0, float(img.get_width())))), Image.INTERPOLATE_BILINEAR)
		shot_thumb.texture = ImageTexture.create_from_image(t)
		shot_thumb.custom_minimum_size = Vector2(t.get_width(), t.get_height())
	shot_card.visible = true
	_place()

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
	btn_close.reset_size()
	btn_close.position = Vector2(vs.x - btn_close.size.x - 24.0, 24.0)
	hint.reset_size()
	hint.position = Vector2((vs.x - hint.size.x) * 0.5, 28.0)
	toast.reset_size()
	# review r2: top centre pill (under the hint), never over the shutter
	toast.position = Vector2((vs.x - toast.size.x) * 0.5, hint.position.y + hint.size.y + 12.0)
	btn_save.text = t["save"]
	btn_share.text = t["share"]
	if shot_card != null:
		shot_card.reset_size()
		var cs := shot_card.get_combined_minimum_size()
		shot_card.size = cs
		# right of the shutter, bottom aligned with it
		shot_card.position = Vector2(minf(btn_shutter.position.x + 88.0 + 24.0, vs.x - cs.x - 16.0), vs.y - cs.y - 20.0).floor()
	hint.visible = active and not toast.visible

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
			# review r2: frame Asa at the companion zoom
			cam.set_zoom_target(cam.companion_zoom())
			if ctl != null and ctl.asa != null:
				cam.target_pos = cam.clamp_pos(ctl.asa.position + Vector2(0, -IsoCamera.ASA_BODY_PX * IsoCamera.FOLLOW_LIFT), cam.target_zoom)
			if cam.reduced_motion:
				cam._snap()
	btn_save.visible = false
	btn_share.visible = false
	toast.visible = false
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
	AsaCharacter.capture_still = true   # review r2: no half-blink in a photo
	await RenderingServer.frame_post_draw
	var img := get_viewport().get_texture().get_image()
	AsaCharacter.capture_still = false
	root.visible = true
	var ok := false
	if img != null and not img.is_empty():
		DirAccess.make_dir_recursive_absolute(photo_dir)
		ok = await save_png_async(img, path)
	_after_shot(ok)
	if ok:
		_show_shot_card(img)
	return path if ok else ""

## Review r4: PNG encoding (tens of ms for a 2400x1080 frame) runs on the WorkerThreadPool, the
## frame keeps drawing. Only the grab above needs the main thread.
var encoding := false
func save_png_async(img: Image, path: String) -> bool:
	var res := [ERR_BUSY]
	encoding = true
	var task := WorkerThreadPool.add_task(func() -> void: res[0] = img.save_png(path), false, "asahome_photo_png")
	while not WorkerThreadPool.is_task_completed(task):
		if is_inside_tree():
			await get_tree().process_frame
		else:
			break
	WorkerThreadPool.wait_for_task_completion(task)
	encoding = false
	return int(res[0]) == OK

## Review r4: the Kotlin photo index follows the files kept on disk (newest KEEP).
func sync_index() -> void:
	if main != null and main.get("home_life") != null:
		main.home_life.set_local("photos_keep", "", ",".join(PackedStringArray(photos())))

func _after_shot(ok: bool) -> void:
	_flash_t = 0.0 if main != null and main.reduced_motion else 0.35
	if main != null and main.home_sfx != null:
		main.home_sfx.play("tip")
	btn_save.visible = ok
	btn_share.visible = ok
	if ok:
		var trimmed := prune()
		# wave 2: the photo index lives in Kotlin (task "photo", keepsakes, memory book)
		if main != null and main.get("home_life") != null:
			var g = main.room_guests
			var who: String = str(g.kind) if g != null and g.phase == "stay" else ""
			if who == "" and near_window():
				who = "window"
			main.home_life.set_local("photos", last_path.get_file(), "%s|%s" % [HomeClock.date_string(), who])
			if trimmed > 0:
				sync_index()
	toast.text = _t()["saved"]
	toast.visible = true
	_toast_t = 2.2
	_place()

## Review r2: Asa standing next to a window piece (the "photo by the window" event).
func near_window() -> bool:
	if main == null or main.room == null:
		return false
	var ctl = main.asa_controller() if main.has_method("asa_controller") else null
	if ctl == null or ctl.asa == null:
		return false
	var at := Iso.local_to_tile(ctl.asa.position)
	for n in main.room.placement_nodes():
		if n is FurnitureNode and str(n.furniture_id).begins_with("window_"):
			var r: Rect2i = n.tile_rect.grow(2)
			if r.has_point(at):
				return true
	return false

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

func prune() -> int:
	var all := photos()
	var n := maxi(0, all.size() - KEEP)
	for i in n:
		DirAccess.remove_absolute(ProjectSettings.globalize_path(photo_dir + str(all[i])))
	return n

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
	# review r3: one pill at a time at the top: the hint steps aside while a toast shows
	if hint != null:
		hint.visible = active and not toast.visible

func _unhandled_input(event: InputEvent) -> void:
	if active and event.is_action_pressed("ui_cancel"):
		exit()
		get_viewport().set_input_as_handled()
