## Round H UX 1: the REAL pairwise overlap check. Every visible HUD piece, panel, bubble, toast,
## tier slot, guest bar, tip and badge, plus the world bodies (Asa, the prop she uses, the guest),
## is collected with its screen rect; every pair is tested. Bodies may overlap each other (Asa on
## the sofa, the guest beside her); nothing else may (review round N UX: no whitelisted pairs, the
## emote badge sits beside Asa's head, not on her).
class_name UiOverlap
extends RefCounted

const BODIES := ["asa", "prop", "guest"]
const ALLOWED := []   # review round N UX: every overlap fails
const TOL := 1.5

## [[name, Rect2, Node or null]] for what is on screen now.
static func collect(main) -> Array:
	var out: Array = []
	var hud = main.room_hud
	var add := func(n: String, r: Rect2, node = null) -> void:
		if r.has_area() and (node == null or _shown(node)):
			out.append([n, r, node])
	var ctl_add := func(n: String, c) -> void:
		if c != null and is_instance_valid(c) and (c as Control).is_visible_in_tree() and _shown(c):
			out.append([n, (c as Control).get_global_rect(), c])
	if hud != null:
		if hud.status_bar != null and hud.status_bar.visible:
			add.call("status", hud.status_rect(), hud.status_bar)
		ctl_add.call("tasks", hud.tasks_chip)
		if hud.dock != null and hud.dock.is_visible_in_tree():
			add.call("dock", hud.dock_rect(), hud.dock)
		ctl_add.call("tab", hud.btn_collapse)
		ctl_add.call("more", hud.more_panel)
		ctl_add.call("arrange", hud.arrange_button)
		ctl_add.call("saving_chip", hud.saving_chip)
		add.call("toast", hud.toast_rect(), hud.toast_label)
		add.call("tier", hud.tier_rect(), hud.tier_label)
		ctl_add.call("tip", hud.tip_panel)
	if main.room_round_f != null:
		ctl_add.call("guest_bar", main.room_round_f.guest_bar)
		ctl_add.call("story_card", main.room_round_f.story_card)
		var gp = main.room_round_f.get("play")
		if gp != null and is_instance_valid(gp) and gp is Control:
			ctl_add.call("guest_play", gp)
	# review round N UX: the project card, the keepsake (gift) card, the naming dialog and the watch cue
	var rj = main.get("room_round_j")
	if rj != null:
		ctl_add.call("project", rj.get("project_chip"))
		ctl_add.call("gift", rj.get("gift_card"))
	if main.room_round_f != null:
		ctl_add.call("name_prompt", main.room_round_f.get("name_prompt"))
		ctl_add.call("watch", main.room_round_f.get("watch_cue"))
	if main.room_r2 != null:
		ctl_add.call("micro", main.room_r2.micro)
		ctl_add.call("proposal", main.room_r2.proposal)
	if main.care_menu != null and main.care_menu.is_open():
		ctl_add.call("care", main.care_menu.panel)
	if main.room_shop != null and main.room_shop.is_open():
		ctl_add.call("shop", main.room_shop.panel)
	if main.room_round_h != null:
		ctl_add.call("recap", main.room_round_h.recap_card)
	var ctl = main.asa_controller()
	if ctl != null and ctl.speech != null and ctl.speech.is_showing():
		add.call("bubble", ctl.speech.bubble_rect(), ctl.speech.panel)
	if ctl != null and ctl.get("emote") != null and ctl.emote.has_method("badge_rect"):
		add.call("badge", ctl.emote.badge_rect())
	if main.room_r2 != null and main.room_r2.has_method("saving_sign_rect"):
		add.call("saving_sign", main.room_r2.saving_sign_rect())
	var fr: Array = main.focus_rects()
	for i in fr.size():
		add.call("asa" if i == 0 else "prop", fr[i])
	if main.room_guests != null and main.room_guests.has_method("body_rect"):
		add.call("guest", main.room_guests.body_rect())   # round K: the visible body, not the padded strip
	return out

## Faded to nothing (set_modal / set_sheet) counts as hidden.
static func _shown(c) -> bool:
	var n: Node = c
	while n != null and n is CanvasItem:
		if (n as CanvasItem).modulate.a < 0.02 or (n as CanvasItem).self_modulate.a < 0.02:
			return false
		n = n.get_parent()
	return true

static func _related(a, b) -> bool:
	if a == null or b == null or not (a is Node) or not (b is Node):
		return false
	return a == b or (a as Node).is_ancestor_of(b) or (b as Node).is_ancestor_of(a)

## ["a x b", ...] for every overlapping pair (and "a offscreen" for anything off the view).
static func pairs(items: Array, view := Vector2.ZERO) -> Array:
	var bad: Array = []
	for i in items.size():
		var a: Array = items[i]
		var ra: Rect2 = a[1]
		if view != Vector2.ZERO and not (a[0] in BODIES) and (ra.position.x < -0.5 or ra.position.y < -0.5 or ra.end.x > view.x + 0.5 or ra.end.y > view.y + 0.5):
			bad.append("%s offscreen %s" % [a[0], ra])
		for j in range(i + 1, items.size()):
			var b: Array = items[j]
			if a[0] in BODIES and b[0] in BODIES:
				continue
			if [a[0], b[0]] in ALLOWED or [b[0], a[0]] in ALLOWED:
				continue
			if _related(a[2], b[2]):
				continue
			var rb: Rect2 = b[1]
			if ra.grow(-TOL).intersects(rb.grow(-TOL)):
				bad.append("%s x %s" % [a[0], b[0]])
	return bad

static func check(main) -> Array:
	var vs: Vector2 = main.get_viewport().get_visible_rect().size
	return pairs(collect(main), vs)
