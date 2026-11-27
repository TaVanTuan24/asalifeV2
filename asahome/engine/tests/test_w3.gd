## Wave 3 (home review t282): gallery save / share requests, photo.result toasts, visit-invite
## toggle (opt-in, Kotlin schedules), room music (off by default, hidden until tracks ship,
## ducked under voice), and the out-of-pajamas stretch kept.
extends RefCounted

var tr

func _push(type: String, payload: Dictionary) -> void:
	tr.push(JSON.stringify({"v": 1, "id": "t-%d" % randi(), "type": type, "payload": payload}))

func _sent_actions(main) -> Array:
	var out: Array = []
	for s in main.client.sent:
		var d = JSON.parse_string(s)
		if typeof(d) == TYPE_DICTIONARY and str(d.get("type", "")) == "event.ui":
			out.append(d["payload"])
	return out

func run(t) -> void:
	var main = load("res://main.tscn").instantiate()
	t.root.add_child(main)
	await t.process_frame
	tr = load("res://tests/fake_transport.gd").new()
	main.client.attach(tr)
	_push("host.hello", {"protocol": 1, "locale": "vi", "reducedMotion": false, "soundEnabled": true, "authoritative": "kotlin", "coins": 100,
		"nowEpochMs": 1795665600000.0, "utcOffsetMinutes": 420})
	main.room_hud._finish_tips()
	var p: Dictionary = DemoScene.starter(930)
	p["clockHour"] = 14
	p["lighting"] = "DAY"
	p["scheduleSlot"] = ""
	p["life"] = {"date": "2026-11-26", "flags": {}, "photos": [], "mood": {}, "guests": {}}
	_push("scene.load", p)
	await t.process_frame
	var ctl: AsaController = main.asa_controller()
	ctl.idle_enabled = false
	ctl.routine_enabled = false
	ctl._greeted = true

	# ------------------------------------------------ photo save / share
	var pm: RoomPhotoMode = main.photo_mode
	t.check(main.HANDLED.has("photo.result"), "photo: photo.result is a handled host message")
	pm.enter()
	t.check(not pm.btn_save.visible and not pm.btn_share.visible, "photo: save / share hidden before a shot")
	pm.last_path = "user://photos/asahome_20261126_140000_1.png"
	pm.btn_save.visible = true
	pm.btn_share.visible = true
	t.check(pm.btn_save.text == "Lưu" and pm.btn_share.text == "Chia sẻ" and pm.btn_save.get_parent() == pm.btn_share.get_parent(), "photo: Vietnamese labels (%s / %s)" % [pm.btn_save.text, pm.btn_share.text])
	t.check(pm.btn_save.custom_minimum_size.y >= 48.0, "photo: buttons are at least 48 dp tall")
	var n0 := _sent_actions(main).size()
	pm.request_export("PHOTO_SAVE")
	pm.request_export("PHOTO_SHARE")
	var sent: Array = _sent_actions(main).slice(n0)
	t.check(sent.size() == 2 and sent[0]["action"] == "PHOTO_SAVE" and sent[1]["action"] == "PHOTO_SHARE", "photo: save and share go to Kotlin (%s)" % str(sent))
	t.check(sent.size() == 2 and str(sent[0]["path"]).begins_with("/") and str(sent[0]["path"]).ends_with("asahome_20261126_140000_1.png"), "photo: an absolute path to the engine's own photo is sent")
	_push("photo.result", {"action": "PHOTO_SAVE", "ok": true, "reason": ""})
	await t.process_frame
	t.check(pm.toast.visible and pm.toast.text == "Đã lưu ảnh vào máy" and not "/" in pm.toast.text, "photo: saved toast is friendly, no path (%s)" % pm.toast.text)
	_push("photo.result", {"action": "PHOTO_SAVE", "ok": false, "reason": "permission"})
	await t.process_frame
	t.check("Cài đặt" in pm.toast.text, "photo: permission refusal explains where to allow it (%s)" % pm.toast.text)
	_push("photo.result", {"action": "PHOTO_SHARE", "ok": false, "reason": "io"})
	await t.process_frame
	t.check("chia sẻ" in pm.toast.text, "photo: share failure is kind (%s)" % pm.toast.text)
	var dash := false
	for k in RoomPhotoMode.T_VI:
		dash = dash or "—" in str(RoomPhotoMode.T_VI[k]) or "–" in str(RoomPhotoMode.T_VI[k])
	t.check(not dash, "photo: no dashes in the Vietnamese copy")
	pm.exit()
	t.check(not pm.btn_save.visible, "photo: leaving photo mode hides the buttons")
	pm.last_path = ""
	n0 = _sent_actions(main).size()
	pm.request_export("PHOTO_SAVE")
	t.check(_sent_actions(main).size() == n0, "photo: nothing is sent without a photo")

	# ------------------------------------------------ invites toggle
	var hl: HomeLife = main.home_life
	t.check(not hl.flag("invites"), "invites: off by default")
	# review r2: the toggles moved from the diary to settings (Thêm -> Cài đặt), as switches
	main.room_companion.open_card("diary")
	await t.process_frame
	t.check(main.room_companion.body.find_child("InvitesToggle", true, false) == null, "review r2: the diary no longer holds the settings")
	main.room_companion.close()
	main.room_hud.settings_pressed.emit()
	await t.process_frame
	t.check(main.room_companion.mode == "settings", "review r2: the dock's Cài đặt opens the settings card")
	var inv: CheckButton = main.room_companion.body.find_child("InvitesToggle", true, false)
	t.check(inv != null and not inv.button_pressed, "invites: settings shows the switch, off (%s)" % (inv.text if inv != null else "missing"))
	var note: Label = main.room_companion.body.find_child("InvitesNote", true, false)
	t.check(note != null and "22 giờ" in note.text and "2 lời mời" in note.text, "invites: limits and quiet hours explained")
	n0 = _sent_actions(main).size()
	inv.button_pressed = true
	await t.process_frame
	var inv_sent: Array = _sent_actions(main).slice(n0).filter(func(a): return a["action"] == "INVITES_SET")
	t.check(inv_sent.size() == 1 and bool(inv_sent[0]["on"]), "invites: turning on asks Kotlin (INVITES_SET on)")
	var inv2: CheckButton = main.room_companion.body.find_child("InvitesToggle", true, false)
	t.check(inv2 != null and inv2.button_pressed, "invites: switch now reads on")
	var bgt: CheckButton = main.room_companion.body.find_child("BgmToggle", true, false)
	t.check(bgt != null and not bgt.button_pressed and "Nhạc nền" in bgt.text, "music: approved tracks ship, so the switch shows (off)")
	main.room_companion.close()

	# ------------------------------------------------ music
	var bgm: HomeBgm = main.home_bgm
	t.check(bgm != null and not bgm.enabled, "music: off by default")
	t.check(bgm.available() and not bgm.should_play() and not bgm.player.playing, "music: approved day / night loops bundled, still silent until turned on")
	t.check(ResourceLoader.exists("res://audio/bgm/day.ogg") and ResourceLoader.exists("res://audio/bgm/night.ogg"), "music: day.ogg and night.ogg in the pack")
	var dl = load("res://audio/bgm/day.ogg")
	t.check(dl != null and "loop" in dl, "music: the day track is an OGG stream that can loop (HomeBgm turns loop on)")
	t.check(FileAccess.file_exists("res://audio/bgm/CREDITS.md") or FileAccess.file_exists(ProjectSettings.globalize_path("res://audio/bgm/CREDITS.md")), "music: CC0 credits kept next to the tracks")
	var vp := AsaLinesCtx.voice_priority()
	var voiced := vp.filter(func(id): return AsaLines.has_voice(id))
	t.check(voiced.size() == 62, "voice: all 62 approved Ami lines are bundled (%d)" % voiced.size())
	# a scratch stream stands in for an approved track
	var gen := AudioStreamWAV.new()
	gen.format = AudioStreamWAV.FORMAT_16_BITS
	gen.mix_rate = 22050
	gen.data = PackedByteArray()
	gen.data.resize(22050 * 2)
	gen.loop_mode = AudioStreamWAV.LOOP_FORWARD
	gen.loop_end = 22050
	ResourceSaver.save(gen, "user://test_w3_day.tres")
	bgm.tracks = {"day": "user://test_w3_day.tres", "night": "user://missing_night.tres"}
	t.check(bgm.available() and bgm.want_track() == "day", "music: a missing night loop falls back to day")
	t.check(not bgm.player.playing, "music: available but still off until the user turns it on")
	hl.set_bgm(true)
	t.check(bgm.enabled and bgm.player.playing, "music: plays after the user turns it on")
	t.check(_sent_actions(main).any(func(a): return a["action"] == "LOCAL_SET" and a["key"] == "bgm" and a["value"] == "true"), "music: the choice is stored by Kotlin")
	bgm.player.volume_db = HomeBgm.BASE_DB
	main.home_sfx._voice.stream = gen
	main.home_sfx._voice.play()
	for i in 30:
		bgm._process(0.05)
	t.check(bgm.ducked and bgm.player.volume_db < HomeBgm.BASE_DB - 6.0, "music: ducks under Asa's voice (%.1f dB)" % bgm.player.volume_db)
	main.home_sfx._voice.stop()
	bgm.set_paused(true)
	t.check(not bgm.player.playing, "music: stops when the app pauses")
	bgm.set_paused(false)
	t.check(bgm.player.playing, "music: resumes with the app")
	bgm.set_sound(false)
	t.check(not bgm.player.playing, "music: app sound off silences it")
	hl.set_bgm(false)
	bgm.set_sound(true)
	t.check(not bgm.player.playing, "music: off stays off")
	bgm.tracks = HomeBgm.TRACKS.duplicate()
	bgm.set_enabled(true)
	t.check(bgm.player.playing and bgm.player.stream != null and bgm.player.stream.loop, "music: the bundled track plays looped (%s)" % bgm.track)
	bgm.set_enabled(false)
	DirAccess.remove_absolute(ProjectSettings.globalize_path("user://test_w3_day.tres"))

	# ------------------------------------------------ review fixes
	t.check(RoomCareMenu.NEED_VI["cook"] == "Cần bếp hoặc kệ bếp" and RoomCareMenu.NEED_VI.size() == 5, "care: a missing choice says what to place")
	main.open_care_menu()
	var order: Array = []
	for k in main.care_menu.ordered_kinds():
		order.append("Care_" + str(k))
	var seen_blocked := false
	var sorted_ok := true
	for n in order:
		var k := str(n).trim_prefix("Care_")
		var blocked: bool = ctl.care_block(k) != "" or main.home_life.cooldown_left(k) > 0.0
		if blocked:
			seen_blocked = true
		elif seen_blocked:
			sorted_ok = false
	t.check(sorted_ok, "care: ready choices come first (%s)" % str(order))
	main.care_menu.close()
	RoomHud.preview_release = true
	t.check(not main.room_hud.debug_enabled(), "hud: preview mode shows the release HUD")
	RoomHud.preview_release = false

	# ------------------------------------------------ stretch kept
	ctl.asa.set_outfit("PAJAMA")
	_push("asa.command", {"command": "SET_OUTFIT", "outfit": "DEFAULT"})
	await t.process_frame
	t.check(ctl._pending_stretch > 0.0 or ctl.stretch_count > 0, "stretch: out of pajamas still queues the morning stretch")
	main.queue_free()
	await t.process_frame
