## Short Vietnamese (or English) speech bubble when the user taps Asa.
class_name AsaSpeech
extends CanvasLayer

const HOLD := 2.6

var label: Label
var panel: PanelContainer
var _t := 0.0
var _follow: Node2D = null
## Review r3: [blocker] (photo / edit mode) mutes speech; [top_limit] keeps the bubble under the
## status chip. The tail points at the head; zoomed out, the bubble sits beside Asa instead.
var blocker: Callable
var top_limit: Callable
var zoomed_out: Callable     # main: the camera is at (or near) the whole-room fit
var tail: Control
var suppressed := 0
var beside := false
var tail_tip := Vector2.ZERO
const BG := Color(1, 1, 1, 0.96)
const BORDER := Color(0.55, 0.42, 0.62, 0.7)
const ZOOMED_OUT := 0.7

func _ready() -> void:
	layer = 18   # review round Q: above RoomJuice (17) so finale confetti sits behind the bubble
	panel = PanelContainer.new()
	panel.name = "Bubble"
	panel.visible = false
	panel.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var sb := StyleBoxFlat.new()
	sb.bg_color = Color(1, 1, 1, 0.96)
	sb.set_corner_radius_all(18)
	sb.border_color = Color(0.55, 0.42, 0.62, 0.7)
	sb.set_border_width_all(2)
	sb.content_margin_left = 14
	sb.content_margin_right = 14
	sb.content_margin_top = 8
	sb.content_margin_bottom = 8
	panel.add_theme_stylebox_override("panel", sb)
	add_child(panel)
	label = Label.new()
	label.mouse_filter = Control.MOUSE_FILTER_IGNORE
	label.add_theme_font_size_override("font_size", ScreenLayout.font(24))
	label.add_theme_color_override("font_color", Color(0.3, 0.2, 0.36))
	label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	label.custom_minimum_size = Vector2(80, 0)
	panel.add_child(label)
	tail = Control.new()
	tail.name = "Tail"
	tail.mouse_filter = Control.MOUSE_FILTER_IGNORE
	tail.visible = false
	tail.draw.connect(_draw_tail)
	add_child(tail)

func is_showing() -> bool:
	return panel != null and panel.visible

func blocked() -> bool:
	return blocker.is_valid() and bool(blocker.call())

func say(text: String, follow: Node2D = null) -> void:
	if text == "":
		clear()
		return
	if blocked():
		suppressed += 1
		return
	_follow = follow
	said = text
	label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	label.text = text
	var w := bubble_width(text)
	if w >= MAX_W:
		# round L UX P3 2: a long line breaks into even lines (each 2+ words; no lone "kỹ." at the end)
		var bal := UiKit.balanced(text, label, MAX_W)
		if bal != text:
			label.text = bal
			w = 80.0
			for line in bal.split("\n"):
				w = maxf(w, bubble_width(line))
	label.custom_minimum_size = Vector2(w, 0)
	label.size = Vector2.ZERO
	panel.visible = true
	_t = HOLD
	_place()
	# review round R tech 2: the bubble faded in (it popped in the same frame the guest landed and the
	# bar appeared: m_full2 frame 1932, the one leftover snap). UiFade logs PANEL speech at this frame.
	UiFade.fade_in(panel, "speech")
	if tail != null and tail.visible and not UiFade.reduced_motion:
		tail.modulate.a = 0.0
		var tw: Tween = tail.create_tween()
		tw.tween_property(tail, "modulate:a", 1.0, UiFade.FADE_S).set_trans(Tween.TRANS_SINE).set_ease(Tween.EASE_OUT)

var said := ""   # the line as spoken (label.text may carry the balanced breaks)

## One line up to MAX_W, then wrap (fixes the one-word-per-line column).
const MAX_W := 360.0
func bubble_width(text: String) -> float:
	var font := label.get_theme_font("font")
	var fs := label.get_theme_font_size("font_size")
	var w := font.get_string_size(text, HORIZONTAL_ALIGNMENT_LEFT, -1, fs).x if font != null else text.length() * 12.0
	return clampf(ceilf(w) + 4.0, 80.0, MAX_W)

func clear() -> void:
	_t = 0.0
	_follow = null
	if panel != null:
		panel.visible = false
	if tail != null:
		tail.visible = false

func _process(delta: float) -> void:
	if not is_showing():
		return
	_t -= delta
	if _t <= 0.0 or blocked():
		clear()
		return
	_place()

## Round F UX: [avoid] -> [Rect2] HUD rects the bubble must stay off; [subject] -> Rect2 of the
## speaker (the bubble never covers it); [hidden_by] -> true while a modal or choice panel is up.
var avoid: Callable
var subject: Callable
var hidden_by: Callable
var side := "above"            # above | right | left | below (where the bubble went)
var hidden_count := 0
var searched := 0   # tests: placements that needed the view search

func bubble_rect() -> Rect2:
	return panel.get_global_rect() if is_showing() else Rect2()

func _place() -> void:
	if _follow == null or not is_instance_valid(_follow):
		return
	if hidden_by.is_valid() and bool(hidden_by.call()):
		hidden_count += 1
		clear()
		return
	var xf: Transform2D = _follow.get_global_transform_with_canvas()
	var head: Vector2 = _follow.head_point() if _follow.has_method("head_point") else Vector2(0, -118)
	var vp: Vector2 = xf * head
	panel.reset_size()
	var sz := panel.size
	var k := clampf(xf.get_scale().x, 0.3, 2.0)
	var view := get_viewport().get_visible_rect().size
	var top := 8.0
	if top_limit.is_valid():
		top = maxf(top, float(top_limit.call()))
	var subj := Rect2(vp - Vector2(20, 6) * k, Vector2(40, 60) * k)
	if subject.is_valid():
		var sr = subject.call()
		if sr is Rect2 and (sr as Rect2).has_area():
			subj = sr
	# review round S UX P2 3: her hair pokes above the body box: the bubble keeps a gap from the head too (the
	# clamped top row used to sit its bottom edge on her hair)
	subj = subj.merge(Rect2(vp.x - 24.0 * k, vp.y - 34.0 * k, 48.0 * k, 64.0 * k))   # (head_point is the head's centre: her hair tops it by ~30k)
	var hud: Array = avoid.call() if avoid.is_valid() else []
	var gap := 14.0 * k + 8.0
	var sidegap := 10.0 + 6.0 * k
	var cands := {
		"above": Vector2(vp.x - sz.x * 0.5, minf(vp.y, subj.position.y) - sz.y - gap),
		"right": Vector2(subj.end.x + sidegap, vp.y - sz.y * 0.5),
		"left": Vector2(subj.position.x - sidegap - sz.x, vp.y - sz.y * 0.5),
		"below": Vector2(vp.x - sz.x * 0.5, subj.end.y + gap),
	}
	var far: bool = bool(zoomed_out.call()) if zoomed_out.is_valid() else k < ZOOMED_OUT
	var order := ["right", "left", "above", "below"] if far else ["above", "right", "left", "below"]
	var lo := Vector2(8.0, top)
	var hi := (view - sz - Vector2(8.0, 8.0)).max(lo)
	var pick := ""
	var pos := Vector2.ZERO
	for o in order:
		var c: Vector2 = (cands[o] as Vector2).clamp(lo, hi)
		var r := Rect2(c, sz)
		if r.intersects(subj.grow(-2.0)):
			continue
		var bad := false
		for h in hud:
			if h is Rect2 and (h as Rect2).has_area() and r.intersects(h as Rect2):
				bad = true
				break
		if bad:
			continue
		pick = o
		pos = c
		break
	if pick == "":
		# review round N UX P1 1: no side is free: search the view for the nearest spot off every
		# reserved zone (the guest bar's dock, cards, the HUD); else the least overlap
		pick = order[0]
		var want: Vector2 = (cands[pick] as Vector2).clamp(lo, hi)
		pos = want
		var best_cost := INF
		var step := maxf(24.0, sz.y * 0.33)
		# the grid plus every zone's edges (a free gap narrower than the step is still found)
		var xs: Array = [lo.x, hi.x]
		var ys: Array = [lo.y, hi.y]
		var gx := lo.x
		while gx <= hi.x + 0.5:
			xs.append(gx)
			gx += step
		var gy := lo.y
		while gy <= hi.y + 0.5:
			ys.append(gy)
			gy += step
		for h in hud:
			if h is Rect2 and (h as Rect2).has_area():
				var hr := h as Rect2
				xs.append_array([hr.end.x + 4.0, hr.position.x - sz.x - 4.0])
				ys.append_array([hr.end.y + 4.0, hr.position.y - sz.y - 4.0])
		for y in ys:
			if y < lo.y - 0.5 or y > hi.y + 0.5:
				continue
			for x in xs:
				if x < lo.x - 0.5 or x > hi.x + 0.5:
					continue
				var r2 := Rect2(Vector2(x, y), sz)
				var over := 0.0
				for h in hud:
					if h is Rect2 and (h as Rect2).has_area():
						over += r2.intersection(h as Rect2).get_area()
				over += r2.intersection(subj.grow(-2.0)).get_area() * 0.5
				var cost := over * 1000.0 + Vector2(x, y).distance_to(want)
				if cost < best_cost:
					best_cost = cost
					pos = Vector2(x, y)
		var c2 := pos + sz * 0.5
		pick = "above" if c2.y < vp.y - sz.y * 0.25 else ("below" if c2.y > vp.y + sz.y * 0.5 else ("right" if c2.x > vp.x else "left"))
		searched += 1
	side = pick
	beside = pick == "right" or pick == "left"
	panel.position = pos.floor()
	tail_tip = vp
	tail.position = Vector2.ZERO
	tail.size = view
	tail.visible = true
	tail.queue_redraw()

## Which edge of the bubble faces the speaker (bottom / top / left / right).
func tail_edge() -> String:
	var r := Rect2(panel.position, panel.size)
	if tail_tip.y >= r.end.y:
		return "bottom"
	if tail_tip.x <= r.position.x:
		return "left"
	if tail_tip.x >= r.end.x:
		return "right"
	return "top"

## Review r3 + round F: a small tail from the edge that faces the speaker, pointing at the head.
func _draw_tail() -> void:
	var r := Rect2(panel.position, panel.size)
	var base_c: Vector2
	var a: Vector2
	var b: Vector2
	var w := 11.0
	match tail_edge():
		"bottom", "top":
			var bot := tail_edge() == "bottom"
			var bx := clampf(tail_tip.x, r.position.x + 22.0, r.end.x - 22.0)
			base_c = Vector2(bx, (r.end.y - 1.0) if bot else (r.position.y + 1.0))
			a = base_c + Vector2(-w, 0)
			b = base_c + Vector2(w, 0)
		_:
			var left := tail_edge() == "left"
			var by := clampf(tail_tip.y, r.position.y + 16.0, r.end.y - 16.0)
			base_c = Vector2(r.position.x + 1.0 if left else r.end.x - 1.0, by)
			a = base_c + Vector2(0, -w)
			b = base_c + Vector2(0, w)
	var tip := tail_tip
	var d := tip - base_c
	if d.length() > 26.0:
		tip = base_c + d.normalized() * 26.0
	tail.draw_colored_polygon(PackedVector2Array([a, tip, b]), BG)
	tail.draw_polyline(PackedVector2Array([a, tip, b]), BORDER, maxf(1.0, ScreenLayout.dp(1.5)), true)

## Round F: the tail's tip direction (unit vector) and whether it points at the speaker's head.
func tail_points_at_speaker() -> bool:
	var r := Rect2(panel.position, panel.size)
	var c := r.get_center()
	match tail_edge():
		"bottom": return tail_tip.y >= r.end.y
		"top": return tail_tip.y <= r.position.y
		"left": return tail_tip.x <= r.position.x
		_: return tail_tip.x >= r.end.x and c.x < tail_tip.x
