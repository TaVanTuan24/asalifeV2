## Review round O UX P2: shop, album (book) and play cards come in over >= 6 frames (a short alpha
## fade at 30 fps) instead of popping. Every opening is logged when [log_events] is on (the movie
## capture: "PANEL <frame> <name>" lines; scripts/asahome-frame-diff.py exempts them).
class_name UiFade
extends RefCounted

const FADE_S := 0.24   # 7 frames at 30 fps
static var log_events := false

## Review round P tech P1 3 / UX P1 4: a scene change the engine makes at once (a lighting switch,
## a camera snap, a guest popping in or out, Asa set down on a tile, the decor rebuilt) is logged
## as "TRANSITION <frame> <reason>" at the frame it starts, so the movie frame-diff attributes it
## from the log (no growing exemption list).
static var last_reason := ""   # tests: the last mark, even when log_events is off
static func mark(reason: String) -> void:
	last_reason = reason
	if log_events:
		print("TRANSITION %d %s" % [Engine.get_frames_drawn(), reason])
static var count := 0
static var reduced_motion := false

static func fade_in(node: CanvasItem, name: String, secs := FADE_S) -> void:
	if node == null or not is_instance_valid(node) or not node.is_inside_tree():
		return
	count += 1
	if log_events:
		print("PANEL %d %s" % [Engine.get_frames_drawn(), name])
	if reduced_motion:
		node.modulate.a = 1.0
		return
	var tw_key := "_ui_fade_tw"
	if node.has_meta(tw_key):
		var old = node.get_meta(tw_key)
		if old is Tween and (old as Tween).is_valid():
			(old as Tween).kill()
	node.modulate.a = 0.0
	var tw := node.create_tween()
	tw.tween_property(node, "modulate:a", 1.0, secs).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_OUT)
	node.set_meta(tw_key, tw)

static func note(name: String) -> void:
	if log_events:
		print("PANEL %d %s" % [Engine.get_frames_drawn(), name])
