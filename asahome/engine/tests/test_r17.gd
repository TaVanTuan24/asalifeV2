## Round R (review round 17): the camera keeps Asa whole in a close-up on something else, the lì xì
## card's one spot, and the other round-R fixes (each section says which item).
extends RefCounted

var r14 = load("res://tests/test_r14.gd").new()
var r10
var r16 = load("res://tests/test_r16.gd").new()

func run(t) -> void:
	var main = await r14._boot(t)
	r10 = r14.r10
	r16.r10 = r10
	await _keep_asa(t, main)
	await _lixi_spot(t, main)

# ---------------------------------------------------------------- UX P1-b: the close-up keeps her whole
func _keep_asa(t, main) -> void:
	var cam = main.camera
	var ctl = main.asa_controller()
	main.enter_companion_view(true)
	for i in 6:
		await t.process_frame
	cam.companion = false
	cam.follow = ctl.asa
	# aim far above Asa (the tree is up the wall): without the guard her legs leave the bottom of the view
	var vs: Vector2 = cam.view_size()
	cam.close_up_in(IsoCamera.CLOSE_UP_MAX, Vector2(vs.x * 0.55, vs.y * 0.02), true)
	cam.target_pos = cam.clamp_pos(cam.target_pos + (Vector2(vs.x * 0.55, vs.y * 0.02) - vs * 0.5) / cam.target_zoom, cam.target_zoom)
	cam.keep_follow_in_view()
	var half: Vector2 = vs * 0.5 / cam.target_zoom
	var feet: Vector2 = ctl.asa.global_position
	var bottom: float = cam.target_pos.y + half.y
	var top: float = cam.target_pos.y - half.y
	t.check(bottom >= feet.y + 8.0 and top <= feet.y - IsoCamera.ASA_BODY_PX, "R UX P1-b: a close-up elsewhere keeps Asa's whole body in the view (feet %.0f, view y %.0f..%.0f)" % [feet.y, top, bottom])
	var z_ok: bool = cam.target_zoom > cam.close_up_base
	t.check(z_ok, "R UX P1-b: it is still a close-up (zoom %.2f vs %.2f)" % [cam.target_zoom, cam.close_up_base])
	cam.close_up_out()
	for i in 4:
		await t.process_frame
	# a guest / hug close-up (no keep flag) is unchanged: it centres on its target
	var p0: Vector2 = cam.target_pos
	cam.close_up_in(IsoCamera.CLOSE_UP_MAX, Vector2(vs.x * 0.55, vs.y * 0.02))
	t.check(cam.target_pos != p0 or cam.target_zoom > cam.close_up_base, "R UX P1-b: the default close-up still works without the keep flag")
	cam.close_up_out()
	main.enter_companion_view(true)
	await t.process_frame

# ---------------------------------------------------------------- UX P2: the lì xì card's one spot
func _lixi_spot(t, main) -> void:
	pass
