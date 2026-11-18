## Default camera view (device feedback t258): room fitted with ~8% margin, centred, a bit low in portrait;
## pinch/pan clamped; viewport resizes re-fit until the player touches the camera.
extends RefCounted

func _screen(cam: IsoCamera, w: Vector2) -> Vector2:
	return (w - cam.position) * cam.zoom.x + cam.view_size() * 0.5

func _room_rect(cam: IsoCamera) -> Rect2:
	var a := _screen(cam, cam.bounds.position)
	var b := _screen(cam, cam.bounds.end)
	return Rect2(a, b - a)

func run(t) -> void:
	var cam := IsoCamera.new()
	cam.reduced_motion = true
	t.root.add_child(cam)
	await t.process_frame

	# POCO F5 portrait: 1080x2400 px -> 720x1600 canvas units (stretch expand, base 720x1280)
	var vs := Vector2(720, 1600)
	cam.view_override = vs
	cam.fit_to(Iso.room_bounds(Vector2i(6, 6)))
	var r := _room_rect(cam)
	t.check(absf(r.size.x / vs.x - 0.84) < 0.005, "6x6 starter fills 84%% of the width (8%% margin each side): %.3f" % (r.size.x / vs.x))
	t.check(absf(r.get_center().x - vs.x * 0.5) < 0.5, "room centred horizontally")
	t.check(r.get_center().y > vs.y * 0.5 and r.get_center().y < vs.y * 0.62, "room centre a bit below the middle: %.0f of %.0f" % [r.get_center().y, vs.y])
	t.check(r.position.y >= vs.y * 0.08 - 0.5 and r.end.y <= vs.y * 0.92 + 0.5, "whole room inside the margins vertically")
	t.check(cam.auto_fit, "default view is auto-fit")

	# landscape / tablet: height-limited, centred both ways
	cam.view_override = Vector2(1600, 720)
	cam._refit()
	r = _room_rect(cam)
	var ky := 1.0 - IsoCamera.LAND_MARGIN_TOP - IsoCamera.LAND_MARGIN_BOTTOM
	t.check(absf(r.size.y / 720.0 - ky) < 0.005, "landscape (P2 fit): height-limited, %.0f%% of the height (was 84%%): %.3f" % [ky * 100.0, r.size.y / 720.0])
	t.check(absf(r.position.y - 720.0 * IsoCamera.LAND_MARGIN_TOP) < 0.5, "landscape: top margin kept for the coin jar row")
	t.check(r.get_center().x > 800.0 and r.end.x <= 1600.0 * (1.0 - IsoCamera.LAND_MARGIN_X) + 0.5, "landscape: room right of centre, inside the margin")

	# big room still fully visible
	cam.view_override = vs
	cam.fit_to(Iso.room_bounds(Vector2i(16, 12)))
	r = _room_rect(cam)
	t.check(r.position.x >= vs.x * 0.08 - 0.5 and r.end.x <= vs.x * 0.92 + 0.5, "villa 16x12 fits the width with margin")

	# surface resize (Android reports the real size after the first fit) re-fits while auto_fit
	cam.view_override = Vector2(720, 1280)
	cam.fit_to(Iso.room_bounds(Vector2i(6, 6)))
	cam.view_override = vs
	cam._refit()
	t.check(absf(_room_rect(cam).size.x / vs.x - 0.84) < 0.005, "resize while auto-fit re-fits the room")

	# pinch zoom in (two fingers apart) is clamped at MAX_ZOOM_FACTOR and stops auto-fit
	cam._on_touch(0, Vector2(300, 800), true)
	cam._on_touch(1, Vector2(420, 800), true)
	cam._on_drag(1, Vector2(540, 800))
	t.check(cam.zoom.x > cam.fit_zoom * 1.5, "pinch apart zooms in: %.2f > %.2f" % [cam.zoom.x, cam.fit_zoom])
	t.check(not cam.auto_fit, "pinch turns auto-fit off")
	cam._on_drag(1, Vector2(5000, 800))
	t.check(absf(cam.zoom.x - cam.max_zoom()) < 0.0001, "pinch clamped at max zoom")
	cam._on_touch(1, Vector2(5000, 800), false)
	cam._on_touch(0, Vector2(300, 800), false)

	# pan far away is clamped to the room (plus margin)
	cam._on_touch(0, Vector2(360, 800), true)
	cam._on_drag(0, Vector2(360 + 40, 800))
	cam._on_drag(0, Vector2(360 + 9000, 800 + 9000))
	cam._on_touch(0, Vector2(360 + 9000, 800 + 9000), false)
	var half := cam.view_size() / (2.0 * cam.zoom.x)
	var mx := vs.x * IsoCamera.FIT_MARGIN / cam.zoom.x
	var x_ok := cam.position.x - half.x >= cam.bounds.position.x - mx - 0.5 and cam.position.x + half.x <= cam.bounds.end.x + mx + 0.5
	var fits_y := cam.bounds.size.y + 2.0 * vs.y * IsoCamera.FIT_MARGIN / cam.zoom.x <= 2.0 * half.y
	var y_ok := absf(cam.position.y - cam.home_pos(cam.zoom.x).y) < 0.5 if fits_y else cam.position.y - half.y >= cam.bounds.position.y - vs.y * IsoCamera.FIT_MARGIN / cam.zoom.x - 0.5
	t.check(x_ok and y_ok, "pan clamped to the room (+margin): %s" % str(cam.position))

	# pinch out below fit is clamped at MIN_ZOOM_FACTOR; resize no longer resets the player's view
	cam.set_zoom_target(0.01)
	cam._snap()
	t.check(absf(cam.zoom.x - cam.min_zoom()) < 0.0001, "zoom out clamped at min zoom")
	cam.view_override = Vector2(720, 1500)
	cam._refit()
	t.check(not cam.auto_fit and absf(cam.target_zoom - cam.min_zoom()) < 0.0001, "after player zoom, resize keeps the player's zoom (clamped)")
	cam.reset_view()
	t.check(cam.auto_fit and absf(cam.zoom.x - cam.fit_zoom) < 0.0001, "reset_view returns to the fitted default")
	cam.queue_free()
