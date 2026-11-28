## AsaHome root: routes bridge messages (contract v1) to the room/editor/Asa layers.
## Kotlin is authoritative: this script only applies scene.load / scene.patch and sends request.*.
class_name AsaHomeMain
extends Node2D

signal host_hello(payload: Dictionary)
signal edit_mode_changed(payload: Dictionary)
signal request_result(payload: Dictionary)
signal asa_command(payload: Dictionary)
signal lifecycle_changed(state: String)

const HANDLED := ["host.hello", "host.ping", "host.presence", "scene.load", "scene.patch", "request.result",
	"edit.mode", "asa.command", "app.lifecycle", "camera.set", "shop.result", "host.reconnected", "life.update", "photo.result", "engine.error", "scene.life", "host.exit_ok"]
## Wave 1 perf: 30 fps while nothing moves, 60 fps for a moment after a touch, while Asa walks
## or the camera eases; plus Godot's low-processor mode (no redraw when nothing changed).
const FPS_IDLE := 30
const FPS_ACTIVE := 60
const ACTIVE_HOLD_S := 2.5

var client := BridgeClient.new()
var state := HomeSceneState.new()
var reduced_motion := false
var paused := false
var hello := {}

@onready var room: AsaRoom = $Room
@onready var camera: IsoCamera = $Camera
@onready var hud_label: Label = $HUD/Label

var _frame_ms := PackedFloat32Array()
var _frame_i := 0
var _perf_t := 0.0
var frames_over_33 := 0     # round E: frames slower than 33 ms (event.perf)
var _fps_frames := 0
var _fps_t := 0.0
var _last_fps := 0
var _crypto := Crypto.new()
var editor: FurnitureEditor = null   # Agent 04, Room/EditorOverlay
var entry_cover: EntryCover = null  # room-coloured cover until the first scene is drawn
var room_hud: RoomHud = null         # back / shop / inventory / balance / debug FPS
var room_companion: RoomCompanion = null   # P1: gift box, wishes, diary, bond reactions
var _status_t := 0.0
var home_sfx: HomeSfx = null
var home_bgm: HomeBgm = null
var _pending_hud_toast := ""
var room_shop: RoomShop = null       # in-room furniture shop (buy stays in Kotlin)
var room_fade: RoomFade = null         # short fade on room switch
var _room_fade_ready := false          # skip the first scene.load emit
var layout_size_override := Vector2.ZERO  # tests / 20:9 review
var room_ambient: RoomAmbient = null # day/night tint + lamp glow
var room_life: RoomLife = null # clock hands, shafts, curtain, taps
var room_surround: RoomSurround = null # sky + garden island around the room
var room_juice: RoomJuice = null     # place / buy / reward feedback (G3)
var room_garland: RoomGarland
var room_visitor: RoomVisitor          # Phase 2 C5: a little bird visits the garden
var overlay := OverlayArbiter.new()   # round I UX: one card at a time, fixed slots
var photo_mode: RoomPhotoMode = null  # G7 photo mode (saves inside the app only)
var room_guests: RoomGuests            # C5: a cat (rug + cushion seat) and a rabbit (3+ plants)
var room_shadows: RoomShadows = null # soft contact shadows under furniture (G1)
var room_traces: RoomTraces = null   # G4 lived-in details (book, blanket, cup, slippers)
var soundscape: RoomSoundscape = null # G8 ambient rain / birds / crickets (procedural)
var room_occlusion: RoomOcclusion = null # wave 1: fade furniture that covers Asa
var home_life: HomeLife = null           # wave 2: Kotlin-owned care / tasks / story / keepsakes
var care_menu: RoomCareMenu = null       # wave 2: tap Asa -> tea, cook, teddy, read, sit together
var taste_stays := 0                       # round G: stays doubled by a met taste (tests)
var room_round_j: RoomRoundJ = null      # review round J: Tết cards, the monthly project, rain frog, delight
var room_round_h: RoomRoundH = null      # round H: the week's recap card, album hints, weekly goal line
var room_round_f: RoomRoundF = null      # round F: naming prompt, guest treat / sit, story beats + choice
var room_decor_f: RoomDecorF = null      # round F: seasonal decor, finished-story keepsakes
var room_r2: RoomR2 = null              # review r2: checklist, care moments, proposals, gifts, away visits
var _shop_seen := {}                   # review r2: shop.result operationIds already handled (resends)
var coins := -1                      # read-only display value from the host (ADR-016)
var _was_paused := false
var _entry_marks := 0                # ASAHOME_ENTRY lines printed (first scene only)
var app_debug := false               # host.hello appDebug (Kotlin BuildConfig.DEBUG)
var _companion_started := false
var _active_t := 0.0
var fps_cap := FPS_IDLE
var resyncs_on_reconnect := 0
var guest_reactions := 0

## Entry profiling (vc19): a handful of timestamped lines on the first entry only, so a device
## logcat (tag "godot") shows where the engine side spends the time. ms since engine start.
func entry_mark(what: String) -> void:
	if _entry_marks >= 12:
		return
	_entry_marks += 1
	print("ASAHOME_ENTRY %s t=%d ms" % [what, Time.get_ticks_msec()])

func is_app_debug() -> bool:
	return app_debug or OS.is_debug_build()

var asa_strips_drained_on_exit := 0   # tests (round K TECH 7)
func _exit_tree() -> void:
	# Break the FakeTransport/plugin <-> BridgeClient signal cycle so headless tests exit clean.
	if client != null:
		client.detach()
	GuestSheets.drain_all()   # round H: guest strip loads left in flight by a release
	# round K TECH 7: Asa's own strip loads still in flight are drained too
	var c0 = asa_controller() if has_method("asa_controller") else null
	if c0 != null and c0.asa != null and c0.asa.sprites != null:
		asa_strips_drained_on_exit = c0.asa.sprites.drain_pending()
	TextureLedger.asa_bytes_fn = Callable()   # a static lambda bound to a freed main corrupts exit

func _ready() -> void:
	# round F UX: press state (squash + spring) on every button built anywhere at runtime
	get_tree().node_added.connect(func(n: Node) -> void:
		if n is BaseButton:
			UiKit.add_press(n))
	entry_mark("ready")
	_frame_ms.resize(300)
	if DisplayServer.get_name() != "headless":
		OS.low_processor_usage_mode = true
		Engine.max_fps = FPS_IDLE
	room.camera = camera
	camera.room = room
	room.assets.load_manifest()
	entry_mark("manifest")
	camera.fit_to(Iso.room_bounds(room.size))
	editor = FurnitureEditor.new()
	room.editor_overlay.add_child(editor)
	editor.setup(self)
	room.process_mode = Node.PROCESS_MODE_PAUSABLE
	camera.process_mode = Node.PROCESS_MODE_PAUSABLE
	process_mode = Node.PROCESS_MODE_ALWAYS
	hud_label.visible = false  # replaced by RoomHud.fps_label (debug builds)
	entry_cover = EntryCover.new()
	entry_cover.name = "EntryCover"
	add_child(entry_cover)
	home_sfx = HomeSfx.new()
	home_sfx.name = "HomeSfx"
	add_child(home_sfx)
	home_bgm = HomeBgm.new()
	home_bgm.name = "HomeBgm"
	home_bgm.main = self
	home_bgm.sfx = home_sfx
	add_child(home_bgm)
	room_hud = RoomHud.new()
	room_hud.name = "RoomHud"
	room_hud.sfx = home_sfx
	edit_mode_changed.connect(func(p: Dictionary):
		if room_hud != null:
			room_hud.set_edit_mode(bool(p.get("enabled", false)))
		_camera_for_edit(bool(p.get("enabled", false)))
	)
	add_child(room_hud)
	room_companion = RoomCompanion.new()
	room_companion.name = "RoomCompanion"
	add_child(room_companion)
	room_companion.setup(self)
	photo_mode = RoomPhotoMode.new()
	photo_mode.name = "RoomPhotoMode"
	photo_mode.main = self
	add_child(photo_mode)
	camera.double_tapped.connect(_on_double_tap)
	room_companion.open_gift.connect(func(): send_event("event.ui", {"action": "OPEN_GIFT"}))
	room_hud.gift_pressed.connect(func(): _open_companion("gift"))
	room_hud.wish_pressed.connect(func(): _open_companion("wish"))
	room_hud.care_pressed.connect(func(): open_care_menu(true))
	room_hud.settings_pressed.connect(func(): _open_companion("settings"))
	room_hud.tasks_pressed.connect(func(): if room_r2 != null: room_r2.open_checklist())
	room_hud.toast_blocker = toast_blocked
	room_hud.zoom_close = is_close_up
	room_hud.is_dark = func() -> bool: return room_ambient != null and str(room_ambient.lighting) in ["NIGHT", "NIGHT_SLEEP", "DUSK"]
	room_hud.focus_rects = focus_rects
	room_hud.world_rects = world_rects
	room_hud.diary_pressed.connect(func():
		# round I GAME 4: a waiting week's recap opens from the Nhật ký badge
		if room_round_h != null and room_round_h.recap_waiting():
			room_hud.set_more_open(false)
			room_round_h.open_from_badge()
		else:
			_open_companion("diary"))
	room_hud.back_pressed.connect(request_exit)
	room_hud.shop_pressed.connect(toggle_shop)
	room_hud.inventory_pressed.connect(toggle_inventory)
	room_shop = RoomShop.new()
	room_shop.name = "RoomShop"
	add_child(room_shop)
	room_shop.buy_pressed.connect(request_buy_furniture)
	room_shop.save_pressed.connect(set_saving_goal)
	room_shop.place_pressed.connect(request_place_furniture)
	room_shop.closed.connect(func(): room_hud.set_sheet(false))
	room_shop.opened.connect(func(): room_hud.set_sheet(true))
	room_fade = RoomFade.new()
	room_fade.name = "RoomFade"
	add_child(room_fade)
	room_ambient = RoomAmbient.new()
	room_ambient.name = "RoomAmbient"
	room_ambient.room = room
	add_child(room_ambient)
	room_life = RoomLife.new()
	room_life.name = "RoomLife"
	add_child(room_life)
	room_life.ambient = room_ambient
	room_life.setup(room)
	room_surround = RoomSurround.new()
	room_surround.setup(self)
	if room_surround.sky != null:
		room_surround.sky.avoid = func() -> Array:
			return room_hud.occupied_rects(false) if room_hud != null else []
	room_life.garden = room_surround.garden
	soundscape = RoomSoundscape.new()
	soundscape.name = "RoomSoundscape"
	soundscape.sfx = home_sfx
	soundscape.life = room_life
	add_child(soundscape)
	room_garland = RoomGarland.new()
	room_garland.name = "RoomGarland"
	room_garland.room = room
	room_garland.ambient = room_ambient
	room.add_child(room_garland)
	room_garland.set_effects([])
	room_decor_f = RoomDecorF.new()
	room_decor_f.name = "RoomDecorF"
	room_decor_f.room = room
	room_decor_f.garland = room_garland
	room.add_child(room_decor_f)
	# round G GAME 5: the Christmas star you place on the tree is kept by Kotlin (a flag)
	# round H TECH 3: the texture ledger reads Asa's strips from the live controller
	TextureLedger.asa_bytes_fn = func() -> int:
		var c0 = asa_controller()
		return c0.asa.sprites.strip_bytes() if c0 != null and c0.asa != null and c0.asa.sprites != null else 0
	room_decor_f.on_place_star = func(flag: String):
		overlay.season_moment(6.0)   # round I UX 1: the star is the subject; quiet cards wait
		if home_life != null and flag != "":
			home_life.set_local("flags", flag, "true")
		var c = asa_controller()
		if c != null and not c.away:
			c.say_pool("xmas_star")
	# review round J: the Tết tray (a fruit a day) and the mai vase the player places
	room_decor_f.on_tray = func():
		overlay.season_moment(5.0)
		if home_life != null:
			home_life.set_local("tet", "tray", "1")
		_feedback("tap")
	room_decor_f.on_vase = func(cell: String):
		overlay.season_moment(4.0)
		if home_life != null:
			home_life.set_local("tet", "vase", cell)
		_feedback("tap")
	# round H GAME 2: hanging today's ornament is a tap on the tree (Kotlin keeps the day)
	room_decor_f.on_hang = func():
		overlay.season_moment(6.0)
		if home_life != null:
			home_life.set_local("xmas", "hang", "1")
		_feedback("tap")
	room_visitor = RoomVisitor.new()
	room_visitor.name = "RoomVisitor"
	room_visitor.room = room
	room_visitor.ambient = room_ambient
	room_visitor.garden = room_surround.garden if room_surround != null else null
	room_visitor.on_landed = _on_visitor_landed
	room.add_child(room_visitor)
	room_guests = RoomGuests.new()
	room_guests.name = "RoomGuests"
	room_guests.room = room
	room_guests.ambient = room_ambient
	room_guests.garden = room_surround.garden if room_surround != null else null
	room_guests.on_arrived = _on_guest_arrived
	room_guests.on_left = _on_guest_left
	room_guests.on_seen = func(k: String, d: String): if home_life != null: home_life.set_local("guests", k, d)
	room.add_child(room_guests)
	room_juice = RoomJuice.new()
	room_juice.name = "RoomJuice"
	add_child(room_juice)
	room_juice.setup(self)
	room_shadows = RoomShadows.new()
	room_shadows.name = "RoomShadows"
	room_shadows.setup(room)
	room.scene_loaded.connect(func(_h, _r):
		if room_hud != null:
			room_hud.set_room_shape(room_screen_polygon())
		if room_ambient != null:
			room_ambient.room = room
			room_ambient._rebuild_glows()
		if room_life != null:
			room_life.setup(room)
		if room_shadows != null:
			room_shadows.rebuild()
		if room_shop != null and room != null:
			room_shop.set_catalog(room.assets))
	room.active_room_changed.connect(func(_id):
		if room_hud != null:
			room_hud.set_room_shape(room_screen_polygon())
		if not _room_fade_ready:
			_room_fade_ready = true
			return
		if room_fade != null:
			room_fade.reduced_motion = reduced_motion
			room_fade.play())
	room.scene_patched.connect(func(_r, _u, _x):
		if room_ambient != null:
			room_ambient._rebuild_glows()
		if room_life != null:
			room_life.rebuild()
		if room_shadows != null:
			room_shadows.rebuild())
	room_hud.style_toggle_pressed.connect(func(): hide_asa_speech())
	room_hud.outfit_pressed.connect(debug_cycle_outfit)
	room_hud.coins_pressed.connect(debug_grant_coins)
	room_hud.room_pressed.connect(func(room_id):
		_pending_hud_toast = "Đã chuyển phòng" if not str(hello.get("locale", "vi")).begins_with("en") else "Room switched"
		send_event("event.ui", {"action": "SWITCH_ROOM", "roomId": room_id}))
	room_hud.style_pressed.connect(func(style_id):
		_pending_hud_toast = "Đã đổi trang trí" if not str(hello.get("locale", "vi")).begins_with("en") else "Style updated"
		send_event("event.ui", {"action": "APPLY_STYLE", "styleId": style_id}))
	get_viewport().size_changed.connect(apply_screen_layout)
	apply_screen_layout()
	var asa_ctl := AsaController.install(self)  # Agent 05: Asa character (res://asa/**)
	if asa_ctl != null and camera != null:
		camera.art_scale_fn = asa_art_scale
		camera.reset_view()
	if asa_ctl != null and asa_ctl.speech != null:
		asa_ctl.speech.blocker = quiet_mode
		asa_ctl.speech.top_limit = speech_top
		asa_ctl.speech.zoomed_out = func() -> bool: return camera != null and not camera.companion and camera.zoom.x <= camera.fit_zoom * 1.15
		asa_ctl.speech.avoid = speech_avoid
		asa_ctl.speech.subject = func() -> Rect2:
			var f := focus_rects()
			return f[0] if not f.is_empty() else Rect2()
		asa_ctl.speech.hidden_by = bubbles_hidden
	if asa_ctl != null and asa_ctl.get("emote") != null:
		asa_ctl.emote.avoid = badge_avoid
		# review round N UX: the badge sits beside Asa (no badge x asa whitelist any more)
		asa_ctl.emote.subject = func() -> Rect2:
			var f := focus_rects()
			return f[0] if not f.is_empty() else Rect2()
	room_traces = RoomTraces.new()
	room_traces.name = "RoomTraces"
	add_child(room_traces)
	room_traces.setup(room, asa_ctl)
	room.scene_patched.connect(func(_r, _u, _x):
		if room_traces != null:
			room_traces.rebuild(int(asa_ctl.clock_hour)))
	room_occlusion = RoomOcclusion.new()
	room_occlusion.name = "RoomOcclusion"
	room_occlusion.setup(self)
	add_child(room_occlusion)
	home_life = HomeLife.new()
	home_life.name = "HomeLife"
	home_life.setup(self)
	add_child(home_life)
	care_menu = RoomCareMenu.new()
	care_menu.name = "RoomCareMenu"
	care_menu.setup(self)
	add_child(care_menu)
	room_r2 = RoomR2.new()
	room_r2.name = "RoomR2"
	room_r2.setup(self)
	add_child(room_r2)
	room_round_h = RoomRoundH.new()
	room_round_h.name = "RoomRoundH"
	room_round_h.setup(self)
	add_child(room_round_h)
	room_round_j = RoomRoundJ.new()
	room_round_j.name = "RoomRoundJ"
	room_round_j.setup(self)
	add_child(room_round_j)
	room_round_f = RoomRoundF.new()
	room_round_f.name = "RoomRoundF"
	room_round_f.setup(self)
	add_child(room_round_f)
	home_life.result.connect(room_round_f.on_result)
	home_life.result.connect(care_menu.on_result)
	home_life.result.connect(_on_life_result)
	home_life.result.connect(room_round_j.on_result)
	home_life.result.connect(room_r2.on_result)
	home_life.changed.connect(func(l):
		if room_companion != null:
			room_companion.apply_life(l)
		if room_hud != null:
			room_hud.set_life(l)
			room_hud.set_saving(l.get("saving", {}) if typeof(l.get("saving", {})) == TYPE_DICTIONARY else {})
			if room_companion != null:
				room_hud.set_mood(room_companion.mood_today())
		room_r2.on_life(l)
		if room_round_f != null:
			room_round_f.on_life(l)
		if room_round_h != null:
			room_round_h.on_life(l)
		if room_round_j != null:
			room_round_j.on_life(l)
		if room_decor_f != null:
			room_decor_f.apply_life(l)
			# round H GAME 2: ornaments come from taps on the tree now (the line comes with the result)
			# round G GAME 5: the 3-chapter Christmas mini story, one chapter told the day it opens
			_tell_xmas_chapter(room_decor_f.xmas)
		if room_r2 != null and room_r2.has_method("on_life_g"):
			room_r2.on_life_g(l))
	home_life.reconnecting_changed.connect(func(on: bool): if room_hud != null: room_hud.set_reconnecting(on))
	home_life.op_failed.connect(func(_a: String): if room_hud != null: room_hud.toast(room_r2._t()["op_failed"], 3.0))
	home_life.storage_warning.connect(func(): if room_hud != null and room_companion != null: room_hud.toast(room_companion._t()["set_storage"], 4.0))
	home_life.host_error.connect(func(_a: String): if room_hud != null: room_hud.toast(room_r2._t()["host_error"], 3.0))
	if room_hud != null:
		room_hud.on_flag_changed = func(k: String, v: bool): home_life.set_local("flags", k, "true" if v else "false")
	entry_mark("asa")
	client.message.connect(handle_message)
	_on_android = client.attach_platform()
	send_engine_ready()
	entry_mark("engine_ready_sent")

# ---------------------------------------------------------------- review r4: handshake retry

const READY_RETRY_S := 3.0
const READY_RETRY_MAX_S := 8.0
const READY_ERROR_S := 20.0
var _on_android := false
var handshake_done := false        # scene.load arrived
var hello_received := false
var ready_sent := 0               # attempt counter (sent as "attempt")
var ready_skipped := 0            # round E: resends not sent because host.hello already came
var _ready_wait := READY_RETRY_S
var _handshake_t := 0.0
var handshake_card: PanelContainer = null
var handshake_scrim: ColorRect = null

func send_engine_ready() -> void:
	ready_sent += 1
	client.send(BridgeProtocol.make(BridgeProtocol.ENGINE_READY, {
		"engine": "godot",
		"engineVersion": Engine.get_version_info()["string"],
		"platformBridge": _on_android,
		"attempt": ready_sent,
	}))

## engine.ready again every 3 s (x1.5 backoff, at most 8 s) until scene.load comes; after ~20 s
## a card says so, with "Thử lại".
func tick_handshake(delta: float) -> void:
	if handshake_done:
		return
	_handshake_t += delta
	_ready_wait -= delta
	if _ready_wait <= 0.0:
		# round E TECH: once host.hello came the host is connected: no more engine.ready (the host
		# coalesces repeats anyway); scene.load is on its way or comes from "Thử lại" (resync)
		if hello_received:
			ready_skipped += 1
		else:
			send_engine_ready()
		_ready_wait = minf(READY_RETRY_S * pow(1.5, float(maxi(1, ready_sent) - 1)), READY_RETRY_MAX_S)
	if _handshake_t >= READY_ERROR_S and (handshake_card == null or not handshake_card.visible):
		show_handshake_card()

func show_handshake_card() -> void:
	var vi := not str(hello.get("locale", "vi")).begins_with("en")
	if handshake_card == null:
		var layer := CanvasLayer.new()
		layer.name = "HandshakeLayer"
		layer.layer = 120   # round E: above every HUD layer, so the scrim dims the chips too
		add_child(layer)
		# round E UX: a scrim behind the card so the room underneath reads as paused
		handshake_scrim = ColorRect.new()
		handshake_scrim.name = "HandshakeScrim"
		handshake_scrim.color = Color(0.16, 0.1, 0.16, 0.5)
		handshake_scrim.mouse_filter = Control.MOUSE_FILTER_STOP
		handshake_scrim.set_anchors_preset(Control.PRESET_FULL_RECT)
		layer.add_child(handshake_scrim)
		handshake_card = PanelContainer.new()
		handshake_card.name = "HandshakeCard"
		var sb := StyleBoxFlat.new()
		sb.bg_color = Color(1, 0.98, 0.95)
		sb.set_corner_radius_all(18)
		for side in ["left", "right", "top", "bottom"]:
			sb.set("content_margin_" + side, 20)
		handshake_card.add_theme_stylebox_override("panel", sb)
		var v := VBoxContainer.new()
		v.add_theme_constant_override("separation", 12)
		var ic := HudIcon.make("heart", 44)
		ic.name = "Icon"
		ic.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
		v.add_child(ic)
		var tl := Label.new()
		tl.name = "Title"
		tl.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		tl.add_theme_font_size_override("font_size", ScreenLayout.type(21))
		tl.add_theme_color_override("font_color", RoomHud.HEAD_PINK)
		v.add_child(tl)
		var l := Label.new()
		l.name = "Msg"
		l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		l.add_theme_font_size_override("font_size", ScreenLayout.type(17))
		l.add_theme_color_override("font_color", Color(0.3, 0.22, 0.28))
		v.add_child(l)
		var b := Button.new()
		b.name = "Retry"
		b.custom_minimum_size = Vector2(ScreenLayout.touch(160.0), ScreenLayout.touch(48.0))
		b.size_flags_horizontal = Control.SIZE_SHRINK_CENTER
		b.add_theme_font_size_override("font_size", ScreenLayout.type(17))
		b.focus_mode = Control.FOCUS_NONE
		# the room's soft pink button (same as the checklist / micro-moment buttons)
		for k in ["font_color", "font_hover_color", "font_pressed_color"]:
			b.add_theme_color_override(k, RoomHud.INK)
		for st in ["normal", "hover", "pressed"]:
			var bs := StyleBoxFlat.new()
			bs.bg_color = Color(0.96, 0.76, 0.84) if st == "pressed" else Color(1, 0.86, 0.9)
			bs.set_corner_radius_all(20)
			bs.border_color = Color(0.9, 0.62, 0.72)
			bs.set_border_width_all(2)
			b.add_theme_stylebox_override(st, bs)
		b.pressed.connect(retry_handshake)
		v.add_child(b)
		handshake_card.add_child(v)
		layer.add_child(handshake_card)
	(handshake_card.find_child("Msg", true, false) as Label).text = "Chưa kết nối được với ứng dụng." if vi else "Couldn't reach the app."
	(handshake_card.find_child("Retry", true, false) as Button).text = "Thử lại" if vi else "Try again"
	(handshake_card.find_child("Title", true, false) as Label).text = "Asa đang đợi kết nối" if vi else "Asa is waiting to connect"
	if handshake_scrim != null:
		handshake_scrim.visible = true
	if room_hud != null:
		room_hud.toast("")              # the toast in flight goes away, the queue waits
	handshake_card.visible = true
	handshake_card.reset_size()
	var vs := get_viewport().get_visible_rect().size
	handshake_card.position = ((vs - handshake_card.get_combined_minimum_size()) * 0.5).floor()

func retry_handshake() -> void:
	if handshake_card != null:
		handshake_card.visible = false
		if handshake_scrim != null:
			handshake_scrim.visible = false
	_handshake_t = 0.0
	_ready_wait = READY_RETRY_S
	if hello_received and not handshake_done:
		client.send(BridgeProtocol.make("request.resync", {"reason": "handshake", "hello": true}))
	else:
		send_engine_ready()

func _handshake_finished() -> void:
	handshake_done = true
	if handshake_card != null:
		handshake_card.visible = false
		if handshake_scrim != null:
			handshake_scrim.visible = false

## Entry point for every decoded host envelope (also used directly by tests).
func handle_message(env: Dictionary) -> void:
	var t: String = env["type"]
	var p: Dictionary = env["payload"]
	if is_app_debug():
		print("ASAHOME host -> ", t)
	match t:
		"host.ping":
			pass  # answered by BridgeClient
		"host.presence":
			_take_coins(p)
			if room_hud != null:
				room_hud.apply_presence(p)
			if room_companion != null:
				room_companion.apply_presence(p)
		"host.reconnected":
			# wave 1 IPC: the main-process host came back (service restarted / rebound). Ask
			# for a full snapshot so nothing sent while it was gone is lost.
			resyncs_on_reconnect += 1
			client.send(BridgeProtocol.make("request.resync", {"reason": "reconnected", "dropped": int(p.get("dropped", 0)), "hello": hello_received}))
			if home_life != null:
				home_life.resend_pending()   # review r2: same op ids, Kotlin replays instead of doing twice
				home_life.on_host_reconnected()   # round H TECH 1: the life resync timer restarts on the new host
		"host.hello":
			entry_mark("hello_received")
			hello_received = true
			hello = p
			HomeClock.set_from_host(p)
			if home_life != null and p.has("life"):
				home_life.apply(p["life"])
			reduced_motion = bool(p.get("reducedMotion", false))
			camera.reduced_motion = reduced_motion
			UiFade.reduced_motion = reduced_motion
			if room_hud != null:
				room_hud.reduced_motion = reduced_motion
			if room_decor_f != null:
				room_decor_f.reduced_motion = reduced_motion
			entry_cover.reduced_motion = reduced_motion
			if room_ambient != null:
				room_ambient.reduced_motion = reduced_motion
			if room_fade != null:
				room_fade.reduced_motion = reduced_motion
			if room_juice != null:
				room_juice.reduced_motion = reduced_motion
			if room_visitor != null:
				room_visitor.reduced_motion = reduced_motion
			if room_guests != null:
				room_guests.reduced_motion = reduced_motion
			if room_surround != null:
				room_surround.sync()
			app_debug = bool(p.get("appDebug", false))
			room_hud.set_app_debug(app_debug)
			if home_sfx != null:
				home_sfx.set_enabled(bool(p.get("soundEnabled", true)))
			if home_bgm != null:
				home_bgm.set_sound(bool(p.get("soundEnabled", true)))
			var loc := str(p.get("locale", "vi"))
			if home_sfx != null:
				home_sfx.set_locale(loc)
			room_hud.set_locale(loc)
			room_shop.set_locale(loc)
			if room_r2 != null:
				room_r2.set_locale(loc)
			if room_round_f != null:
				room_round_f.english = loc.begins_with("en")
			if room_round_h != null:
				room_round_h.english = loc.begins_with("en")
			if room_round_j != null:
				room_round_j.english = loc.begins_with("en")
			if care_menu != null:
				care_menu.english = loc.begins_with("en")
			if room_companion != null:
				room_companion.set_locale(loc)
				room_companion.reduced_motion = reduced_motion
			_take_coins(p)
			host_hello.emit(p)
		"scene.load":
			_handshake_finished()
			_on_scene_load(env)
		"scene.patch":
			_on_scene_patch(p)
		"request.result":
			request_result.emit(p)
		"edit.mode":
			if room_hud != null:
				room_hud.set_edit_mode(bool(p.get("enabled", false)))
			edit_mode_changed.emit(p)
		"asa.command":
			asa_command.emit(p)
		"app.lifecycle":
			set_lifecycle(str(p.get("state", "")))
		"camera.set":
			camera.apply_camera_set(p)
		"shop.result":
			_on_shop_result(p)
		"life.update":
			if home_life != null:
				home_life.on_update(p)
		"scene.life":
			# round F TECH 3: the life half of a scene.load that was over the wire cap
			if home_life != null and p.has("life"):
				home_life.apply_full(p["life"], p.get("lifeRev"))
		"host.exit_ok":
			_exit_ok()
		"photo.result":
			if photo_mode != null:
				photo_mode.on_result(p)
		"engine.error":
			# review r4: the host could not answer engine.ready (failed twice): show the retry card now
			if str(p.get("code", "")) == "host_ready_failed" and not handshake_done:
				show_handshake_card()
			# round H TECH 1: the host had no life for a life-only resync: stop waiting, retry on the backoff
			# round I TECH 4: also life_io (the host's snapshot threw) and life_too_big (over the cap)
			if str(p.get("code", "")) in ["life_unavailable", "life_io", "life_too_big"] and home_life != null:
				home_life.on_life_error(str(env.get("replyTo", "")))
		_:
			client.send(BridgeProtocol.make(BridgeProtocol.ENGINE_ERROR, {"code": "unknown_type", "detail": t}, env["id"]))

func _on_scene_load(env: Dictionary) -> void:
	entry_mark("scene_load_received")
	HomeClock.set_from_host(env["payload"])
	if home_life != null and env["payload"].has("life"):
		home_life.apply_full(env["payload"]["life"], env["payload"].get("lifeRev"))
	var res := state.apply_load(env["payload"])
	if res != HomeSceneState.OK_:
		client.send(BridgeProtocol.make(BridgeProtocol.ENGINE_ERROR, {"code": res, "detail": "scene.load"}, env["id"]))
		return
	room.rebuild(state)
	entry_mark("scene_built")
	_take_coins(env["payload"])
	_take_rooms_and_styles(env["payload"])
	entry_cover.reveal()
	if _entry_marks < 12:
		RenderingServer.frame_post_draw.connect(func(): entry_mark("first_room_frame"), CONNECT_ONE_SHOT)
	client.send(BridgeProtocol.make("engine.scene_loaded", {"houseId": state.house_id, "revision": state.revision}, env["id"]))
	room.scene_loaded.emit(state.house_id, state.revision)
	room.layout_changed.emit()
	_take_ambient(env["payload"])
	if room_surround != null:
		room_surround.sync()
	if room_traces != null and room_traces.ctl != null:
		room_traces.rebuild(int(room_traces.ctl.clock_hour))
	_refresh_presence()
	if not _companion_started and camera_companion_default:
		_companion_started = true
		enter_companion_view(true)
	room_hud.maybe_show_tips()
	if room_hud.tips_done():
		_maybe_camera_hint()
	if env["payload"].has("presence"):
		room_hud.apply_presence(env["payload"]["presence"])
		if room_companion != null:
			room_companion.apply_presence(env["payload"]["presence"], true)
	_refresh_status()

func _on_scene_patch(p: Dictionary) -> void:
	var res := state.apply_patch(p)
	if res == HomeSceneState.STALE:
		client.send(BridgeProtocol.make("request.resync", {"reason": "revision_gap"}))
		return
	if res != HomeSceneState.OK_:
		client.send(BridgeProtocol.make(BridgeProtocol.ENGINE_ERROR, {"code": res, "detail": "scene.patch"}))
		client.send(BridgeProtocol.make("request.resync", {"reason": "invalid_patch"}))
		return
	room.apply_patch_nodes(p.get("upserts", []), p.get("removals", []))
	room.scene_patched.emit(state.revision, p.get("upserts", []), p.get("removals", []))
	room.layout_changed.emit()
	_refresh_presence()

## Landscape columns / portrait rows for the HUDs, camera keep-out insets, safe area (cutout).
var layout: ScreenLayout = null

func apply_screen_layout() -> void:
	var safe := ScreenLayout.current_safe_insets(get_viewport())
	var vs := get_viewport().get_visible_rect().size
	if layout_size_override != Vector2.ZERO:
		vs = layout_size_override
	layout = ScreenLayout.make(vs, safe[0], safe[1])
	room_hud.apply_layout(layout)
	if room_shop != null:
		room_shop.apply_layout(layout)
	if room_ambient != null:
		room_ambient.apply_layout(layout)
	if editor != null:
		editor.hud.apply_layout(layout)
		if room_hud != null and editor.hud != null:
			room_hud.arrange_button = editor.hud.btn_toggle
	if layout_size_override != Vector2.ZERO:
		camera.view_override = layout_size_override
	camera.inset_lt = layout.camera_inset_lt()
	camera.inset_rb = layout.camera_inset_rb()
	camera._refit()
	room_hud.set_room_shape(room_screen_polygon())

## Room floor + back walls in viewport coordinates at the current camera (HUD keeps clear of it).
func room_screen_polygon() -> PackedVector2Array:
	var out := PackedVector2Array()
	if room == null or camera == null:
		return out
	var vs: Vector2 = camera.view_size()
	for pt in Iso.floor_wall_polygon(room.size):
		out.append((pt - camera.position) * camera.zoom.x + vs * 0.5)
	return out

## Wave 1: the default view is the companion camera (close on Asa, gentle follow). Double-tap
## toggles the whole-room overview and back; the first time, a one-line hint explains it.
var camera_companion_default := true   # tests / previews can start in the overview
var _was_companion_before_edit := false

func asa_controller():
	return room.asa_layer.get_node_or_null("AsaController") if room != null and room.asa_layer != null else null

func enter_companion_view(snap := false) -> void:
	var ctl = asa_controller()
	if ctl == null or ctl.asa == null:
		return
	if snap:
		UiFade.mark("camera_snap_companion")
	camera.enter_companion(ctl.asa, snap)

func _on_double_tap(_p: Vector2) -> void:
	var ctl = asa_controller()
	if ctl == null or ctl.edit_mode or (room_companion != null and room_companion.is_open()):
		return
	if photo_mode != null and photo_mode.active:
		return
	if camera.companion:
		camera.enter_overview()
		if room_hud != null:
			room_hud.toast(room_hud.text_of("overview_hint"))
	else:
		enter_companion_view()

func _maybe_camera_hint() -> void:
	if room_hud == null or not camera.companion:
		return
	if room_hud.flag("camera_hint"):
		return
	room_hud.set_flag("camera_hint", true)
	room_hud.toast(room_hud.text_of("camera_hint"), 4.0)

func enter_photo_mode() -> void:
	if room_companion != null and room_companion.is_open():
		room_companion.close()
	if room_shop != null and room_shop.is_open():
		room_shop.close()
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room != null and room.asa_layer != null else null
	if ctl != null and ctl.edit_mode:
		return
	photo_mode.english = room_companion != null and room_companion.english
	photo_mode.enter()

func _open_companion(which: String) -> void:
	if room_shop != null and room_shop.is_open():
		room_shop.close()
	if room_hud != null:
		room_hud.close_style_panel()
	room_companion.open_card(which)

## A1: status chip countdown from AsaController.block_left_s (refreshed once a second).
## C2: fairy lights for every completed themed set (presence.sets[].done -> effect).
## Asa notices the garden visitor at most once per visit, only when she is free to talk.
func _on_visitor_landed() -> void:
	if room == null or room.asa_layer == null:
		return
	if room_guests != null and room_guests.mark_seen("bird") and room_companion != null:
		room_companion.queue_guest_photo("bird", room_visitor)
	var ctl = room.asa_layer.get_node_or_null("AsaController")
	if ctl == null or ctl.away or ctl.speech == null or ctl.speech.is_showing():
		return
	if room_companion != null and room_companion.is_open():
		return
	# review round K UX 10: the bird line only when the bird is actually on screen
	if not bird_on_screen():
		return
	ctl.say_pool("visitor_bird")
	bird_lines_said += 1
	if room_r2 != null:
		room_r2.queue_guest_moment("bird", 4.0)

## Round L: the BIRD (drawn at room_visitor.pos, not the node's origin) is in the free view (not
## under the HUD chips / dock), not faded out, and perched. Asa's line only then.
var bird_lines_said := 0   # tests / capture
func bird_on_screen() -> bool:
	if room_visitor == null or not is_instance_valid(room_visitor) or not room_visitor.is_visible_in_tree():
		return false
	if room_visitor.phase == "idle" or room_visitor.modulate.a < 0.1 or room_visitor.self_modulate.a < 0.1:
		return false
	var p: Vector2 = bird_screen_point()
	var view := room_hud.free_view() if room_hud != null else get_viewport().get_visible_rect().grow(-8.0)
	return view.has_point(p)

func bird_screen_point() -> Vector2:
	return room_visitor.get_global_transform_with_canvas() * (room_visitor.pos + Vector2(0, -10.0 * RoomVisitor.SCALE))

## A cat or rabbit settled in the garden: Asa notices (prewritten line, no voice) and the first
## visit ever is photographed for the album's guest row (on device only).
func _on_guest_arrived(kind: String, first: bool) -> void:
	if room_hud != null:
		room_hud.maybe_guest_tip.call_deferred()   # round G UX 10: the first guest's tip, once
	if room_companion != null:
		room_companion.queue_guest_photo(kind, room_guests) if first else null
	if room == null or room.asa_layer == null:
		return
	var ctl = room.asa_layer.get_node_or_null("AsaController")
	if ctl == null or ctl.away:
		return
	# wave 2: the guest is inside now; Asa turns to it, smiles, and you get a photo hint
	if ctl.asa != null and ctl.asa.mode == AsaCharacter.Mode.IDLE and ctl.asa.act_kind == "":   # (not out of the finish act)
		var d: Vector2 = Vector2(room_guests.spot_tile) - Vector2(ctl.asa.tile)
		if room_guests.spot_tile.x >= 0 and d.length() > 0.1:
			ctl.asa._set_facing(AsaFacing.from_vector(d, ctl.asa.facing))
	if ctl.emote != null:
		ctl.emote.pop("heart")
	if room_juice != null and room_guests != null:
		room_juice.sparkles(room_guests.head_point(), 12)   # round F juice: arrival particles
	guest_reactions += 1
	# round G GAME 1: this week's taste met (decor no lure asks for): the guest stays twice as long
	if room_round_f != null and room_guests != null and room_guests.kind == kind:
		var mult := room_round_f.taste_stay_mult(kind)
		if mult > 1.0:
			room_guests._stay *= mult
			taste_stays += 1
	if room_r2 != null:
		room_r2.queue_guest_moment(kind)
	if room_hud != null:
		# review round O P1 1: only while this guest is really here (movie ~6100: it showed after it left)
		room_hud.toast(room_hud.text_of("guest_photo"), 3.0, func() -> bool: return room_guests != null and str(room_guests.kind) == kind and str(room_guests.phase) in ["in", "stay"])
		# round F UX: the toast points at the guest (marker over it, or an edge arrow when off view)
		room_hud.point_at(func(): return room_guests.mark_point() if room_guests != null and room_guests.kind != "" else null)
	if first and room_round_f != null and room_round_f.offer_name(kind):
		return   # round F: name it at the first visit (Asa asks in her bubble, the field sits under it)
	if ctl.speech == null or ctl.speech.is_showing():
		return
	if room_companion != null and room_companion.is_open():
		return
	if work_wins("arrive:" + kind):
		return
	# round F: this week's taste, when the room has it, is what Asa remarks on
	var taste := room_round_f.taste_line(kind) if room_round_f != null else ""
	if taste != "" and guest_line_ok(taste):
		ctl.speech.say(taste, ctl.asa)
	else:
		ctl.say_pool("guest_%s_in" % kind if AsaLinesCtx.POOLS.has("guest_%s_in" % kind) or AsaLinesF.POOLS.has("guest_%s_in" % kind) else "visitor_" + kind)


## Review round N UX P1 5: a line about a guest is said only while that guest is here (the one
## visiting now, or the garden bird on screen): no kitty line during a puppy visit, no "ngắm bạn
## chim" with only the cat in the room.
var stale_guest_lines: Array = []   # tests
func guest_here(k: String) -> bool:
	if k == "bird" and bird_on_screen():
		return true
	return room_guests != null and room_guests.kind == k and room_guests.phase in ["in", "stay"]

## Review round P GAME P2: while Asa works on the project (the work line is up) the work line wins:
## a guest line is not said over it (counted in guest_lines_yielded for the tests).
var guest_lines_yielded: Array = []
func work_wins(what: String) -> bool:
	if room_round_j != null and room_round_j.working_now():
		guest_lines_yielded.append(what)
		return true
	return false

func guest_line_ok(line: String) -> bool:
	for k in RoomGuests.named_kinds(line):
		if not guest_here(k):
			stale_guest_lines.append([k, line])
			return false
	return true

func _on_guest_left(_kind: String) -> void:
	var ctl = asa_controller()
	# review round S GAME P2 7: no "Tạm biệt" while the keepsake card / the finale moment is up (the card is the one thing to read)
	var moment: bool = room_round_j != null and (room_round_j.finale_up() or room_round_j.gift_up())
	if ctl != null and not ctl.away and ctl.speech != null and not ctl.speech.is_showing() and not moment and randf() < 0.5 and not work_wins("bye"):
		ctl.say_pool("guest_bye")

## Wave 2: a care / story / local change came back from Kotlin. Keepsakes, goals and finished
## tasks get one short toast and a matching line; coins show through presence as before.
func _on_life_result(r: Dictionary) -> void:
	var ctl = asa_controller()
	_on_round_h_result(r, ctl)
	if room_round_h != null:
		room_round_h.on_result(r)   # round I GAME 4: the recap may open after the first care
	var ks: Array = r.get("justKeepsakes", [])
	var goals: Array = r.get("justGoals", [])
	if not ks.is_empty() and room_hud != null:
		room_hud.toast(room_hud.text_of("keepsake_new") % home_life.keepsake_name(str(ks[0]), room_hud._english), 3.0)
		if ctl != null:
			ctl.say_pool("keepsake")
	elif not goals.is_empty() and ctl != null:
		ctl.say_pool("goal")
	elif not (r.get("justTasks", []) as Array).is_empty() and ctl != null and str(r.get("care", "")) == "":
		ctl.say_pool("task_done")
	if room_companion != null and room_companion.is_open():
		room_companion._render()

## Round H GAME 2: the Christmas tree answers. A hung ornament: Asa's line (or that day's chapter);
## the star: +xu, bounce then shy, and the chapter-7 text. A refused hang shows Kotlin's count again.
var star_results := 0   # tests
func _on_round_h_result(r: Dictionary, ctl) -> void:
	var kind := str(r.get("kind", ""))
	if not bool(r.get("accepted", true)) and str(r.get("reason", "")) in ["hung_today", "full", "not_season"]:
		if room_decor_f != null and room_decor_f.hang_pending >= 0:
			room_decor_f.hang_rejected()
		return
	if kind == "xmas_hang":
		var story: Array = r.get("story", [])
		var n := int(r.get("chapter", 0))
		var key := "xc_%s_%d" % [HomeClock.date_string().substr(0, 4), n]
		if ctl != null and not ctl.away and ctl.speech != null:
			if story.size() >= 2 and room_hud != null and not room_hud.flag(key):
				room_hud.set_flag(key, true)
				xmas_chapters_told.append(n)
				ctl.speech.say("%s: %s" % [str(story[0]), str(story[1])], ctl.asa)
			elif str(r.get("line", "")) != "":
				ctl.speech.say(str(r["line"]), ctl.asa)
			ctl.asa.play_happy()
	elif kind == "xmas_star":
		star_results += 1
		var coins := int(r.get("coins", 0))
		if coins > 0 and room_hud != null:
			room_hud.toast(("+%d xu ✦" if not room_hud._english else "+%d coins ✦") % coins, 2.6)
		if ctl != null and not ctl.away:
			_bounce_then_shy(ctl)
			var story: Array = r.get("story", [])
			var key := "xc_%s_%d" % [HomeClock.date_string().substr(0, 4), int(r.get("chapter", 7))]
			if story.size() >= 2 and ctl.speech != null and room_hud != null and not room_hud.flag(key):
				room_hud.set_flag(key, true)
				xmas_chapters_told.append(int(r.get("chapter", 7)))
				ctl.speech.say("%s: %s" % [str(story[0]), str(story[1])], ctl.asa)

## Round H UX 7: a gentle close-up on guest moments and plays (eases back after).
const GUEST_ZOOM := 1.18
var guest_cam_on := false
var _guest_cam_prev := 0.0
var guest_close_ups := 0   # tests
func guest_close_up(on: bool) -> void:
	if camera == null or on == guest_cam_on or reduced_motion:
		return
	if on:
		if room_guests == null or room_guests.kind == "":
			return
		guest_cam_on = true
		guest_close_ups += 1
		_guest_cam_prev = camera.target_zoom
		var ctl = asa_controller()
		var at: Vector2 = room_guests.head_point()
		if ctl != null and ctl.asa != null:
			at = at.lerp(ctl.asa.get_global_transform_with_canvas() * Vector2(0, -40), 0.5)
		camera.close_up_in(GUEST_ZOOM, at)   # round K UX 5/6: capped at 1.4x, eased 0.35 s
	else:
		guest_cam_on = false
		camera.close_up_out()

## Round H UX 7: SFX + a short buzz for a skill beat (tap: a soft click; hit: a pop; perfect: sparkle).
var feedbacks: Array = []   # tests
func _feedback(kind: String) -> void:
	feedbacks.append(kind)
	if home_sfx == null:
		return
	match kind:
		"hit":
			home_sfx.play("pop", 18)
		"perfect":
			home_sfx.play("sparkle", 26)
		"line":
			home_sfx.play("toggle", 12)
		_:
			home_sfx.play("click", 10)

var bounce_shy_seq: Array = []   # tests: the one-shots played, in order
func _bounce_then_shy(ctl) -> void:
	bounce_shy_seq = [ctl.asa.play_delight()]   # review round J (art p8_v4): the star is a big win
	var tw := create_tween()
	tw.tween_interval(1.1)
	var wr: WeakRef = weakref(ctl)
	tw.tween_callback(func():
		var c2 = wr.get_ref()
		if c2 != null and is_instance_valid(c2.asa):
			bounce_shy_seq.append(c2.asa.play_shy()))

## Wave 2 care menu (called by AsaController after a tap; the dock heart forces it open).
func open_care_menu(force := false) -> bool:
	if care_menu == null or (photo_mode != null and photo_mode.active):
		return false
	if force and room_companion != null and room_companion.mood_is_bubble():
		room_companion.hide_mood_strip()
	if room_r2 != null and room_r2.is_busy():
		return false
	return care_menu.open()

## Review r2: toasts wait while a dialog, a menu or Asa's bubble is up.
## Review r3: photo and edit mode are quiet: no speech, guest bubbles or room toasts (toasts wait).
## Review round P UX P2: ONE HUD rule for close-ups vs overviews: in any close-up (a camera
## close-up the room opened, the guest close-up, a pinch past 1.3x the fit, a season moment) the top
## chips step aside; in the overview and the companion view they show. (The guest close-up kept
## them, the capture's tray close-up kept them, the pinch hid them.)
func is_close_up() -> bool:
	if camera != null and int(camera.get("close_ups_open")) > 0:
		return true
	return overlay != null and overlay.scene_busy() in ["close_up", "season"]

func quiet_mode() -> bool:
	if photo_mode != null and photo_mode.active:
		return true
	if room_round_f != null and room_round_f.play_up():
		return true   # round I UX 4: no toasts or ambient bubbles during a guest play
	var ctl = asa_controller()
	return ctl != null and ctl.edit_mode

## Round F UX: a modal (book, shop, handshake) or a choice panel is up -> world bubbles hide.
func modal_up() -> bool:
	if room_companion != null and room_companion.is_open():
		return true
	if room_shop != null and room_shop.has_method("is_open") and room_shop.is_open():
		return true
	if room_round_h != null and room_round_h.recap_up():
		return true
	if room_hud != null and room_hud.tip_panel != null and room_hud.tip_panel.visible:
		return true   # round H UX 1: an onboarding tip (with its scrim) holds the bubbles back
	if handshake_card != null and is_instance_valid(handshake_card) and handshake_card.is_visible_in_tree():
		return true
	if room_r2 != null and room_r2.is_checklist_open():
		return true
	return false

func choice_up() -> bool:
	if room_r2 != null and room_r2.has_method("choice_open") and room_r2.choice_open():
		return true
	if care_menu != null and care_menu.is_open():
		return true
	if room_round_f != null and room_round_f.story_card_up():
		return true   # round F: the story choice card (its question shows once, in the card)
	return false

func bubbles_hidden() -> bool:
	return modal_up() or choice_up()

## Screen rects of open panels (choice cards, sheets), which bubbles / badges must not cover.
func modal_rects() -> Array:
	var out: Array = []
	if room_r2 != null:
		for p in [room_r2.micro, room_r2.proposal]:
			if p != null and is_instance_valid(p) and p.is_visible_in_tree():
				out.append(p.get_global_rect())
	if room_round_f != null:
		for p in [room_round_f.story_card, room_round_f.guest_bar]:
			if p != null and is_instance_valid(p) and p.is_visible_in_tree():
				out.append(p.get_global_rect())
	return out

## Round F UX: world overlays for HUD placement (bubble, emote badge, saving sign).
var xmas_chapters_told: Array = []   # tests
func _tell_xmas_chapter(x: Dictionary) -> void:
	if room_hud == null or not bool(x.get("active", false)):
		return
	var ctl = asa_controller()
	if ctl == null or ctl.away or ctl.speech == null or ctl.speech.is_showing():
		return
	var yr := HomeClock.date_string().substr(0, 4)
	for c in x.get("chapters", []):
		if typeof(c) != TYPE_DICTIONARY:
			continue
		var key := "xc_%s_%d" % [yr, int(c.get("at", 0))]
		if room_hud.flag(key):
			continue
		room_hud.set_flag(key, true)
		xmas_chapters_told.append(int(c.get("at", 0)))
		ctl.speech.say("%s: %s" % [str(c.get("title", "")), str(c.get("text", ""))], ctl.asa)
		return

## Round G UX 12: in-room pins the speech bubble keeps off: the saving sign, the guest's action bar
## and the waiting Christmas star.
func pin_rects() -> Array:
	var out: Array = []
	if room_r2 != null and room_r2.has_method("saving_sign_rect"):
		var s: Rect2 = room_r2.saving_sign_rect()
		if s.has_area():
			out.append(s)
	if room_round_f != null and room_round_f.guest_bar_up():
		out.append(room_round_f.guest_bar.get_global_rect())
	if room_decor_f != null and room_decor_f.can_place_star():
		var sp: Vector2 = room_decor_f.get_global_transform_with_canvas() * room_decor_f.waiting_star_point()
		var r := ScreenLayout.dp(24.0)
		out.append(Rect2(sp - Vector2(r, r), Vector2(r, r) * 2.0))
	return out

## Round H UX 1: the emote / heart badge keeps out of the HUD, the toast, open panels and pins.
func badge_avoid() -> Array:
	if room_hud == null:
		return []
	var out: Array = room_hud.occupied_rects(false) + modal_rects() + pin_rects()
	for r in [room_hud.toast_rect(), room_hud.tier_rect()]:
		if (r as Rect2).has_area():
			out.append(r)
	if room_hud.tip_panel != null and room_hud.tip_panel.visible:
		out.append(room_hud.tip_panel.get_global_rect())
	if care_menu != null and care_menu.is_open():
		out.append(care_menu.panel.get_global_rect())
	# review round P leftover: the shop / inventory panel too (native shop_chips: shop x badge)
	if room_shop != null and room_shop.is_open() and room_shop.panel != null and room_shop.panel.is_visible_in_tree():
		out.append(room_shop.panel.get_global_rect())
	# review round N UX: the guest's body, the play card and the project / keepsake cards too
	out.append_array(card_rects())
	if room_guests != null and room_guests.has_method("body_rect"):
		var gb: Rect2 = room_guests.body_rect()
		if gb.has_area():
			out.append(gb)
	return out

## Review round N UX: the round-J / F cards on screen (project, keepsake, play), for the toast and
## the badge to keep off.
func card_rects() -> Array:
	var out: Array = []
	var cs: Array = []
	if room_round_j != null:
		cs.append(room_round_j.get("project_chip"))
		cs.append(room_round_j.get("gift_card"))
	if room_round_f != null:
		cs.append(room_round_f.get("play"))
		cs.append(room_round_f.get("watch_cue"))   # round N (1.83): the toast keeps off the watch pill too
	for c in cs:
		if c != null and is_instance_valid(c) and c is Control and (c as Control).is_visible_in_tree():
			out.append((c as Control).get_global_rect())
	return out

func world_rects() -> Array:
	var out: Array = []
	var ctl = asa_controller()
	if ctl != null and ctl.speech != null and ctl.speech.is_showing():
		out.append(ctl.speech.bubble_rect())
	if ctl != null and ctl.get("emote") != null and ctl.emote.has_method("badge_rect"):
		var e: Rect2 = ctl.emote.badge_rect()
		if e.has_area():
			out.append(e)
	if room_r2 != null and room_r2.has_method("saving_sign_rect"):
		var s: Rect2 = room_r2.saving_sign_rect()
		if s.has_area():
			out.append(s)
	# round G UX 6: the guest and its action bar are never covered either
	if room_guests != null and room_guests.has_method("screen_rect"):
		var gr: Rect2 = room_guests.screen_rect()
		if gr.has_area():
			out.append(gr)
	if room_round_f != null and room_round_f.guest_bar_up():
		out.append(room_round_f.guest_bar.get_global_rect())
	return out

## Review r3: speech bubbles stay under the status chip.
func speech_top() -> float:
	var top := 8.0
	if room_hud != null and room_hud.status_bar != null and room_hud.status_bar.visible:
		top = room_hud.status_bar.get_global_rect().end.y + 8.0
	# review round R: the project card docked in the HUD strip is HUD too: the bubble starts under it (it sat 15 px
	# over it); a limit rather than an avoid rect, so the bubble drops a little instead of flipping to the other side of Asa
	var pj = room_round_j
	if pj != null and pj.get("project_chip") != null and is_instance_valid(pj.project_chip) and pj.project_chip.visible and bool(pj.get("chip_docked")):
		top = maxf(top, (pj.project_chip as Control).get_global_rect().end.y + ScreenLayout.dp(6))
	return top

## Round E UX: screen rects of Asa and of the prop she is using (or walking to) right now.
func asa_art_scale() -> float:
	var ctl = asa_controller()
	if ctl == null or ctl.asa == null or ctl.asa.sprites == null:
		return 1.0
	return float(ctl.asa.sprites.display_scale)

func focus_rects() -> Array:
	var out: Array = []
	var ctl = asa_controller()
	if ctl == null or ctl.asa == null or not ctl.asa.is_visible_in_tree():
		return out
	var xf: Transform2D = ctl.asa.get_global_transform_with_canvas()
	var head: Vector2 = xf * ctl.asa.head_point()
	var feet: Vector2 = xf * Vector2.ZERO
	var h := maxf(24.0, feet.y - head.y)
	out.append(Rect2(Vector2(feet.x - h * 0.32, head.y - h * 0.12), Vector2(h * 0.64, h * 1.12)))
	var pid := ""
	if ctl.asa.has_method("interaction_placement"):
		pid = str(ctl.asa.interaction_placement())
	if pid != "" and room != null:
		var n = room.placement_node(pid)
		if n != null and is_instance_valid(n):
			var r: Rect2 = RoomGuests.furniture_rect(n)
			var pxf: Transform2D = n.get_parent().get_global_transform_with_canvas()
			var a: Vector2 = pxf * r.position
			var b: Vector2 = pxf * r.end
			out.append(Rect2(a, b - a).abs())
	return out

func toast_blocked() -> bool:
	if quiet_mode():
		return true
	# round E UX: nothing queues over the connection error card
	if handshake_card != null and handshake_card.visible:
		return true
	if room_companion != null and room_companion.is_open():
		return true
	if care_menu != null and care_menu.is_open():
		return true
	if room_r2 != null and room_r2.is_busy():
		return true
	if room_shop != null and room_shop.is_open():
		return true
	# review round M UX 2: a toast waits (queued) while a story / chapter / lì xì card is up (it showed
	# half-covered behind the card)
	if card_up():
		return true
	# review round O P1 1: the finish moment is the whole screen's moment: toasts wait until it ends
	if room_round_j != null and room_round_j.finale_up():
		return true
	var ctl = asa_controller()
	return ctl != null and ctl.speech != null and ctl.speech.is_showing()

func card_up() -> bool:
	if room_round_f != null and room_round_f.story_card_up():
		return true
	if room_round_j != null and (room_round_j.lixi_up() or room_round_j.chapter_up()):
		return true
	if room_round_h != null and room_round_h.recap_up():
		return true
	return false

## Review r2: tap to pet the staying guest (hearts, a line, haptic; the guest task counts here).
## Round E: pin (or unpin, same id again) the furniture item Asa is "saving for together".
func set_saving_goal(fid: String, nm: String, price: int) -> void:
	if home_life == null:
		return
	var cur: Dictionary = home_life.life.get("saving", {}) if typeof(home_life.life.get("saving", {})) == TYPE_DICTIONARY else {}
	if str(cur.get("id", "")) == fid:
		home_life.set_local("saving", "goal", "")
		if room_shop != null:
			room_shop.saving_id = ""
		return
	home_life.set_local("saving", "goal", "%s|%s|%d" % [fid, nm.replace("|", " "), price])
	if room_shop != null:
		room_shop.saving_id = fid
	var ctl = asa_controller()
	if ctl != null and ctl.speech != null and ctl.asa != null and not ctl.away:
		ctl.speech.say("Mình cùng để dành cho %s nha!" % nm, ctl.asa)

func pet_guest() -> bool:
	if room_guests == null or not room_guests.pet():
		return false
	if room_juice != null:
		room_juice.hearts(room_guests.top_point() - Vector2(0, ScreenLayout.dp(6)), 7)   # round G UX 6: above the head
	if home_sfx != null:
		home_sfx.play("pop")
	send_event("event.ui", {"action": "HAPTIC", "kind": "tap"})
	if home_life != null:
		home_life.pet_guest(str(room_guests.kind))
	var ctl = asa_controller()
	if ctl != null and not ctl.away and ctl.speech != null and not work_wins("pet"):
		ctl.say_pool("guest_pet")
	if ctl != null and not ctl.away and ctl.asa != null:
		ctl.asa.play_happy()   # round F: petting the guest makes her bounce
	return true

func apply_sets(sets: Array) -> void:
	if room_garland == null:
		return
	var fx: Array = []
	for s in sets:
		if typeof(s) == TYPE_DICTIONARY and bool(s.get("done", false)):
			fx.append(str(s.get("effect", "")))
	room_garland.reduced_motion = reduced_motion
	room_garland.set_effects(fx)

var _status_anim := ""
var _status_pos := Vector2.ZERO
var _status_walk_seen := false
## Review round N UX P1 5: the strip follows Asa's state the frame it changes (not up to 1 s late).
func _status_follow() -> void:
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room != null else null
	if ctl == null or ctl.asa == null:
		return
	if ctl.asa.sheet_state() != _status_anim:
		_refresh_status()

func _refresh_status() -> void:
	if room_hud == null or room == null:
		return
	var ctl = room.asa_layer.get_node_or_null("AsaController")
	if ctl == null:
		return
	var anim: String = ctl.asa.sheet_state() if ctl.asa != null else "idle"
	# review round N UX P1 5: "Asa đang đi" only while she really moves (a walk held by a dialog /
	# a blocked path stands still: she is at home)
	if anim == "walk" and ctl.asa != null and not ctl.away:
		var moved: bool = ctl.asa.pos_g.distance_to(_status_pos) > 0.02
		_status_pos = ctl.asa.pos_g
		if not moved and _status_walk_seen:
			anim = "idle"
		_status_walk_seen = true
	else:
		_status_walk_seen = false
		if ctl.asa != null:
			_status_pos = ctl.asa.pos_g
	_status_anim = ctl.asa.sheet_state() if ctl.asa != null else "idle"
	if room_companion != null and ctl.away:
		room_hud.set_status(room_companion.walk_status())
		room_hud.set_time_left(-1, false)
		return
	var status := RoomComfort.status_of(anim, str(ctl.schedule_slot), str(hello.get("locale", "vi")).begins_with("en"))
	# review round K: while a project runs, resting / at home (or just worked on it) shows the project
	# round L game P2 3: only while she is actually working on it (not every sit / idle)
	# review round O P1 1: during the finish moment the strip shows the finished line
	if room_round_j != null and room_round_j.finale_up() and room_round_j.finale_status() != "":
		room_hud.set_status(room_round_j.finale_status())
		room_hud.set_time_left(-1, false)
		return
	if room_round_j != null and room_round_j.working_now() and room_round_j.project_status() != "":
		room_hud.set_status(room_round_j.project_status())
		room_hud.set_time_left(-1, false)   # no countdown on the project line (it would push the count out)
		return
	room_hud.set_status(status)
	room_hud.set_time_left(ctl.block_minutes_left(), str(ctl.schedule_slot) == "WORK" and anim == "work")

func _take_coins(p: Dictionary) -> void:
	if p.has("coins"):
		coins = int(p["coins"])
		room_hud.set_coins(coins)
		if room_shop != null:
			room_shop.set_coins(coins)

func _take_rooms_and_styles(p: Dictionary) -> void:
	room_hud.set_rooms(p.get("rooms", []), str(p.get("activeRoomId", "")))
	room_hud.set_styles(p.get("styles", []))
	if room_shop != null:
		room_shop.set_items(p.get("shop", []))

func _take_ambient(p: Dictionary) -> void:
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room != null else null
	if ctl != null:
		ctl.apply_ambient(p)
	elif room_ambient != null:
		var hour := int(p.get("clockHour", -1))
		var lighting := str(p.get("lighting", "")).to_upper()
		if lighting == "" and hour >= 0:
			lighting = RoomAmbient.lighting_of(hour)
		if lighting != "":
			room_ambient.set_lighting(lighting)
		if room_surround != null:
			room_surround.sync()
		if room_life != null:
			room_life.set_ambient(lighting, hour, reduced_motion, str(hello.get("locale", "vi")))

## "‹ Về": tell the host, then quit; on Android the engine activity finishes and AsaLife resumes underneath.
## Round F TECH 2: exit handshake. The host drains its ordered queue (every op sent before the
## EXIT is written) and answers host.exit_ok; we quit then, or after EXIT_FALLBACK_S at the latest.
## Round G TECH: after the fallback we still wait while the host link has messages queued (the
## host may be reconnecting), up to EXIT_MAX_S in total, so nothing sent before EXIT is lost.
const EXIT_FALLBACK_S := 1.5
const EXIT_MAX_S := 3.0
var exit_waiting := false
var exit_t := 0.0
var exit_how := ""             # "ok" | "fallback" (tests)
var quit_enabled := true       # tests turn the real quit off
func request_exit() -> void:
	if exit_waiting:
		return
	exit_waiting = true
	exit_t = 0.0
	send_event("event.ui", {"action": "EXIT"})
	if not OS.has_feature("android") and client.transport == null:
		_finish_exit("ok")   # desktop preview without a host: nothing to wait for

func _exit_ok() -> void:
	if exit_waiting:
		_finish_exit("ok")

func tick_exit(delta: float) -> void:
	if not exit_waiting:
		return
	exit_t += delta
	if exit_t >= EXIT_MAX_S:
		_finish_exit("timeout" if outbox_size() > 0 else "fallback")
	elif exit_t >= EXIT_FALLBACK_S and outbox_size() == 0:
		_finish_exit("fallback")

## Messages the platform link still has to send (0 without a transport that reports it).
func outbox_size() -> int:
	var t = client.transport if client != null else null
	if t != null and is_instance_valid(t) and t.has_method("outboxSize"):
		return int(t.call("outboxSize"))
	return 0

func _finish_exit(how: String) -> void:
	exit_waiting = false
	exit_how = how
	if quit_enabled and OS.has_feature("android"):
		get_tree().quit.call_deferred()

func set_lifecycle(s: String) -> void:
	match s:
		"PAUSED":
			_was_paused = true
			paused = true
			get_tree().paused = true
			OS.low_processor_usage_mode = true
			if soundscape != null:
				soundscape.set_paused(true)
			if home_bgm != null:
				home_bgm.set_paused(true)
		"RESUMED":
			paused = false
			get_tree().paused = false
			OS.low_processor_usage_mode = DisplayServer.get_name() != "headless"
			if soundscape != null:
				soundscape.set_paused(false)
			if home_bgm != null:
				home_bgm.set_paused(false)
			if _was_paused and client.transport != null:
				# back from the AsaLife shop: refresh balance, inventory and layout from Kotlin
				client.send(BridgeProtocol.make("request.resync", {"reason": "resumed"}))
			_was_paused = false
		"LOW_MEMORY":
			release_memory()
	lifecycle_changed.emit(s)

## Review r2: on LOW_MEMORY keep only the current outfit's sheets and drop album textures.
const LOW_MEMORY_KEEP_STRIPS := 4   # review r3: LRU pose strips kept for the worn outfit
var memory_released := 0
func release_memory() -> int:
	var n := 0
	var ctl = asa_controller()
	if ctl != null and ctl.asa != null and ctl.asa.sprites != null:
		n += ctl.asa.sprites.release_except(str(ctl.asa.outfit), LOW_MEMORY_KEEP_STRIPS)
	if room_companion != null and not room_companion.is_open():
		n += room_companion.release_images()
	# round M tech P3 3: guest sheets of species not on screen, idle prop / seasonal / tea caches and
	# the 9-slice frames of cards that are not up; all reload lazily when next drawn
	n += release_guest_sheets()
	n += TextureLedger.release_idle()
	var ui_n := UiBars.release_unused()
	if ui_n > 0:
		_redraw_painted(self)   # a panel's recorded draw must not keep a freed texture: redraw fetches it again
	n += ui_n
	memory_released += 1
	return n

func _redraw_painted(n: Node) -> void:
	if n is CanvasItem and n.has_meta("painted") and str(n.get_meta("painted")) != "":
		(n as CanvasItem).queue_redraw()
	if n is Control and n.has_meta("gauge_tray"):
		(n as Control).queue_redraw()
	for c in n.get_children():
		_redraw_painted(c)

var guest_sheets_released := 0   # tests
func release_guest_sheets() -> int:
	var n := 0
	if room_guests != null and room_guests.gs != null:
		var here := str(room_guests.kind) if str(room_guests.phase) != "idle" else ""
		for k in RoomGuests.SHEET_KINDS:
			if k != here and room_guests.gs.has_kind(k):
				room_guests.gs.release(k)
				n += 1
	if room_visitor != null and room_visitor.gs != null and str(room_visitor.phase) == "idle" and room_visitor.gs.has_kind("bird"):
		room_visitor.gs.release("bird")
		n += 1
	guest_sheets_released += n
	return n

func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_PAUSED:
		set_lifecycle("PAUSED")
	elif what == NOTIFICATION_APPLICATION_RESUMED:
		set_lifecycle("RESUMED")

# ---------------------------------------------------------------- outgoing

## request.place|move|remove: fills operationId (UUID v4) and baseRevision. Returns operationId.
func send_request(type: String, payload: Dictionary) -> String:
	var p := payload.duplicate()
	if not p.has("operationId"):
		p["operationId"] = uuid_v4()
	if type != "request.resync" and not p.has("baseRevision"):
		p["baseRevision"] = state.revision
	client.send(BridgeProtocol.make(type, p))
	return str(p.get("operationId", ""))

func send_event(type: String, payload: Dictionary) -> void:
	client.send(BridgeProtocol.make(type, payload))

func uuid_v4() -> String:
	var b := _crypto.generate_random_bytes(16)
	b[6] = (b[6] & 0x0f) | 0x40
	b[8] = (b[8] & 0x3f) | 0x80
	var h := b.hex_encode()
	return "%s-%s-%s-%s-%s" % [h.substr(0, 8), h.substr(8, 4), h.substr(12, 4), h.substr(16, 4), h.substr(20, 12)]

# ---------------------------------------------------------------- perf

func _input(event: InputEvent) -> void:
	if event is InputEventScreenTouch or event is InputEventScreenDrag or event is InputEventMouseButton:
		_active_t = ACTIVE_HOLD_S

func is_active() -> bool:
	if _active_t > 0.0:
		return true
	if camera != null and (absf(camera.zoom.x - camera.target_zoom) > 0.002 or camera.position.distance_squared_to(camera.target_pos) > 1.0):
		return true
	var ctl = asa_controller() if room != null else null
	return ctl != null and ctl.asa != null and ctl.asa.mode == AsaCharacter.Mode.WALK

func _tick_fps_cap(delta: float) -> void:
	_active_t = maxf(0.0, _active_t - delta)
	fps_cap = FPS_ACTIVE if is_active() else FPS_IDLE
	if DisplayServer.get_name() != "headless" and Engine.max_fps != fps_cap:
		Engine.max_fps = fps_cap

func _process(delta: float) -> void:
	GuestSheets.poll_orphans()   # round K TECH 8: a left guest's loads finish in the background
	overlay.main = self
	overlay.tick(delta)
	# round I UX 5: the dock (and its tab, Khác…, Sắp xếp) hides under every modal sheet
	if room_hud != null:
		var sheet := (room_shop != null and room_shop.is_open()) or (room_companion != null and room_companion.is_open())
		if sheet != room_hud.sheet_open:
			room_hud.set_sheet(sheet)
	tick_exit(delta)
	tick_handshake(delta)
	_sync_garden_bird()
	if paused:
		return
	_tick_fps_cap(delta)
	_frame_ms[_frame_i % _frame_ms.size()] = delta * 1000.0
	if delta > 0.033:
		frames_over_33 += 1
	_frame_i += 1
	_fps_frames += 1
	_fps_t += delta
	_status_t += delta
	_status_follow()
	if _status_t >= 1.0:
		_status_t = 0.0
		_refresh_status()
		if soundscape != null and room_life != null:
			soundscape.set_time(room_life.lighting, room_life.clock_hour)
	if _fps_t >= 1.0:
		_last_fps = _fps_frames
		_fps_frames = 0
		_fps_t = 0.0
		room_hud.set_fps(_last_fps, int(Performance.get_monitor(Performance.RENDER_TOTAL_DRAW_CALLS_IN_FRAME)))
	_perf_t += delta
	if _perf_t >= 5.0 and is_app_debug() and client.transport != null:
		_perf_t = 0.0
		send_event("event.perf", perf_snapshot())

func perf_snapshot() -> Dictionary:
	var n := mini(_frame_i, _frame_ms.size())
	var arr := _frame_ms.slice(0, n)
	arr.sort()
	var p95 := arr[int(n * 0.95)] if n > 0 else 0.0
	var out := {"fps": _last_fps, "frameMsP95": snappedf(p95, 0.01),
		"memMb": snappedf(Performance.get_monitor(Performance.MEMORY_STATIC) / 1048576.0, 0.1),
		# review r4: GPU texture memory and loaded Asa strips (always-on LRU cap)
		"texMemMb": snappedf(Performance.get_monitor(Performance.RENDER_TEXTURE_MEM_USED) / 1048576.0, 0.1)}
	var ctl = asa_controller() if has_method("asa_controller") else null
	if ctl != null and ctl.asa != null and ctl.asa.sprites != null:
		out["strips"] = ctl.asa.sprites.loaded_count()
		out["stripDrops"] = ctl.asa.sprites.lru_drops
		# round E TECH: strip loads, the slowest one, and frames over 33 ms since start
		out["stripLoads"] = ctl.asa.sprites.strip_loads
		out["stripLoadMsMax"] = snappedf(ctl.asa.sprites.strip_load_ms_max, 0.1)
		out["stripBytes"] = ctl.asa.sprites.loaded_bytes()
	out["framesOver33"] = frames_over_33
	return out


func _camera_for_edit(on: bool) -> void:
	if on:
		_was_companion_before_edit = camera.companion
		if camera.companion:
			camera.enter_overview()
	elif _was_companion_before_edit:
		_was_companion_before_edit = false
		enter_companion_view()

## "Cửa hàng" stays in the room (does not send OPEN_SHOP / leave the engine).
func hide_asa_speech() -> void:
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room != null else null
	if ctl != null and ctl.speech != null:
		ctl.speech.clear()

func toggle_shop() -> void:
	hide_asa_speech()
	if room_shop == null:
		return
	if room_hud != null:
		room_hud.close_style_panel()
	if room_shop.is_inventory_open():
		room_shop.close()
	room_shop.toggle()

func toggle_inventory() -> void:
	hide_asa_speech()
	if room_shop == null:
		return
	if room_hud != null:
		room_hud.close_style_panel()
	if room_shop.is_open() and not room_shop.is_inventory_open():
		room_shop.close()
	room_shop.toggle_inventory()

func request_place_furniture(furniture_id: String) -> void:
	if furniture_id == "":
		return
	if room_shop != null:
		room_shop.close()
	if room_hud != null:
		var hint := "Chọn chỗ đặt trong phòng" if not str(hello.get("locale", "vi")).begins_with("en") else "Choose a spot in the room"
		room_hud.toast(hint)
	send_event("event.ui", {"action": "PLACE_FURNITURE", "furnitureId": furniture_id})

## Ask Kotlin to buy one copy. Purchases go through BuyFurnitureUseCase (wallet + inventory).
func request_buy_furniture(furniture_id: String) -> void:
	if furniture_id == "":
		return
	var p := {"action": "BUY_FURNITURE", "furnitureId": furniture_id, "quantity": 1, "operationId": uuid_v4()}
	send_event("event.ui", p)
	if home_life != null:
		home_life.track_op(str(p["operationId"]), p)   # review r2: resent with the same id if the host drops

func _on_shop_result(p: Dictionary) -> void:
	if room_shop == null:
		return
	var op := str(p.get("operationId", ""))
	if op != "":
		if home_life != null:
			home_life.ack_op(op)
		if _shop_seen.has(op):
			if p.has("coins"):
				_take_coins(p)
			return   # a resend's duplicate answer: no second toast / sound
		_shop_seen[op] = true
	if bool(p.get("accepted", false)):
		room_shop.close()
		if home_sfx != null:
			home_sfx.play("buy", 16)
		var bought := "Đã mua, hãy đặt vào phòng" if not str(hello.get("locale", "vi")).begins_with("en") else "Purchased, place it in the room"
		room_hud.toast(bought)
	else:
		room_shop.toast(str(p.get("reason", "invalid_operation")))
		if home_sfx != null:
			home_sfx.play("error", 20)
		if p.has("coins"):
			_take_coins(p)

## App-debug only (RoomHud "Đổi đồ (debug)"): cycle Asa's outfit DEFAULT -> PAJAMA -> OFFICE -> DEFAULT
## locally to preview the art. Gated by host.hello appDebug (Kotlin BuildConfig.DEBUG) or OS.is_debug_build()
## in the editor. Not persisted and not sent to Kotlin; the next scene.load restores Kotlin's outfit.
func debug_cycle_outfit() -> void:
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room != null else null
	if ctl == null or not is_app_debug():
		return
	var cur := str(ctl.asa.outfit)
	var nxt := "PAJAMA" if cur == "DEFAULT" else ("OFFICE" if cur == "PAJAMA" else "DEFAULT")
	ctl.asa.set_outfit(nxt)

## App-debug only (RoomHud "+500 xu (debug)"): ask Kotlin to credit the wallet. Kotlin
## refuses the grant unless host.hello appDebug is true, then replies with scene.load so
## the HUD balance refreshes. Gated here too so a release pack never sends the event.
func debug_grant_coins() -> void:
	if not is_app_debug():
		return
	send_event("event.ui", {"action": "DEBUG_GRANT_COINS"})

func greet_asa() -> void:
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room != null else null
	if ctl != null and ctl.has_method("maybe_greet"):
		ctl.maybe_greet()

func _refresh_presence() -> void:
	if room_hud == null or state == null:
		return
	var ctl = room.asa_layer.get_node_or_null("AsaController") if room != null else null
	var anim := "idle"
	var slot := ""
	if ctl != null:
		slot = str(ctl.schedule_slot)
		if ctl.asa != null:
			anim = ctl.asa.sheet_state()
	var shop: Array = room_shop._items if room_shop != null else []
	room_hud.refresh_presence(state, anim, slot, shop)
	_refresh_status()   # review round M P1 3: one owner of the status strip (the project line wins there)
	if _pending_hud_toast != "":
		room_hud.toast(_pending_hud_toast)
		_pending_hud_toast = ""

## Round H UX: Asa's bubble stays off the HUD, open panels, pins AND the visiting guest's body.
func speech_avoid() -> Array:
	if room_hud == null:
		return []
	var out: Array = room_hud.occupied_rects(false) + modal_rects() + pin_rects()
	if room_guests != null and room_guests.has_method("screen_rect"):
		var g: Rect2 = room_guests.screen_rect()
		if g.has_area():
			out.append(g)
	return out

## Review round O P3 9: one bird at a time: while a bird guest is in (visiting or playing), the
## garden bird outside is hidden (it read as the same bird in two places)
var garden_bird_hidden := false   # tests
func _sync_garden_bird() -> void:
	if room_visitor == null:
		return
	var inside := room_guests != null and str(room_guests.kind) == "bird"
	if inside == garden_bird_hidden:
		return
	garden_bird_hidden = inside
	room_visitor.visible = not inside
	if inside and str(room_visitor.phase) not in ["idle", "out"]:
		room_visitor.leave()
