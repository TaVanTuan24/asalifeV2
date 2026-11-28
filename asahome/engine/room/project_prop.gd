## Review round K: Asa's monthly project in the world: a small code-drawn prop per stage next to
## the project's furniture, so the project is visible without the chip. Placeholders until the
## approved art arrives (ART_DIR/project_<id>_<stage>.png is used when it exists).
class_name ProjectProp
extends Node2D

const ART_DIR := "res://assets/project_props/"
var project_id := ""
var stage := 1
var stages := 5
## Review round N P1 3: the finished project on show after its finish moment (a soft glow, the act's
## finishing touch: the crane string hung up, the scarf folded, the song's second sheet, the bloom)
var finished := false
var act := ""
## Review round O P2 4: a visible sub-stage about every 4 points: beads on the tray's front rim,
## one filled per sub-step (the prop changes between the five stages)
var sub := 0
var subs := 0
const BEAD := Color(0.95, 0.62, 0.3)
const BEAD_OFF := Color(0.42, 0.3, 0.24, 0.45)
func _beads() -> void:
	if subs <= 0 or finished:
		return
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
	var n := subs + 1
	for i in n:
		var x := (float(i) - float(n - 1) * 0.5) * 7.0 * READ_SCALE * 0.62
		var c := Vector2(x, 6.4 * READ_SCALE)
		draw_circle(c, 2.6 * READ_SCALE * 0.62, TRAY_RIM)
		draw_circle(c, 2.0 * READ_SCALE * 0.62, BEAD if i <= sub else BEAD_OFF)
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE * READ_SCALE)

## Review round P GAME P2: each sub-step adds a piece ON the prop you can see (not only the 2.5 px
## beads): a knitted row, a leaf / petal, a note, a folded paper square, a star; ~4.4 px each, on
## the tray's right half. sub_pieces() = how many are drawn (tests).
const SUB_PIECE_R := 2.2   # local units (x READ_SCALE on screen)
func sub_pieces() -> int:
	return 0 if (subs <= 0 or finished) else clampi(sub, 0, subs)
func _sub_detail() -> void:
	var n := sub_pieces()
	for i in n:
		var c := Vector2(6.5 + float(i % 2) * 3.6, -1.5 - float(i >> 1) * 4.2)
		match project_id:
			"scarf":
				draw_rect(Rect2(c + Vector2(-2.6, -1.4), Vector2(5.2, 2.8)), SCARF.lightened(0.1 * (i % 2)))
				draw_line(c + Vector2(-2.6, 0), c + Vector2(2.6, 0), SCARF_ROW, 0.8)
			"window_garden":
				var lc := Color(0.45, 0.72, 0.4) if i % 2 == 0 else Color(1, 0.62, 0.74)
				draw_colored_polygon(PackedVector2Array([c + Vector2(-SUB_PIECE_R, 0), c + Vector2(0, -SUB_PIECE_R), c + Vector2(SUB_PIECE_R, 0), c + Vector2(0, SUB_PIECE_R * 0.7)]), lc)
				draw_line(c + Vector2(-SUB_PIECE_R, 0), c + Vector2(SUB_PIECE_R, 0), INK, 0.6)
			"song":
				draw_circle(c + Vector2(0, 1), 1.5, INK)
				draw_line(c + Vector2(1.4, 1), c + Vector2(1.4, -3), INK, 0.8)
				draw_line(c + Vector2(1.4, -3), c + Vector2(2.8, -2), INK, 0.8)
			"cranes":
				var pc := Color(1, 0.75, 0.8) if i % 2 == 0 else Color(0.75, 0.85, 1)
				draw_rect(Rect2(c - Vector2.ONE * SUB_PIECE_R, Vector2.ONE * SUB_PIECE_R * 2.0), pc)
				draw_line(c - Vector2.ONE * SUB_PIECE_R, c + Vector2.ONE * SUB_PIECE_R, INK, 0.6)
			_:
				var sp := PackedVector2Array()
				for j in 10:
					sp.append(c + Vector2.from_angle(TAU * j / 10.0 - PI / 2.0) * (SUB_PIECE_R if j % 2 == 0 else SUB_PIECE_R * 0.45))
				draw_colored_polygon(sp, GOLD)

## Round L game P2 4: the prop reads from stage 1 (drawn at READ_SCALE on a soft base) and sits at
## the far END of its furniture (the last tile of the longer side), not at the seat where Asa sits
## or works. A painted set drops in as ART_DIR/project_<id>_<stage>.png (bottom-centre anchored,
## drawn at 1/ART_K so a 2x/3x painting keeps this size).
const READ_SCALE := 2.0   # round M P1 4: bigger, on a cream tray with a dark rim
const ART_K := 2.0
static func anchor_for(node) -> Vector2:
	var h: float = node.surface_height() if node.has_method("surface_height") else 0.0
	var lift := -maxf(h, 6.0) - 2.0
	var tr = node.get("tile_rect")
	if tr is Rect2i and (tr as Rect2i).size != Vector2i.ZERO:
		var r := Rect2(tr as Rect2i)
		var o := Vector2(node.get("pos"))
		var c := r.get_center()
		# the end of the longer side (a 1x1 thing: just past its right corner)
		var end := Vector2(r.end.x - 0.15, c.y) if r.size.x >= r.size.y else Vector2(c.x, r.end.y - 0.15)
		if r.size.x <= 1.0 and r.size.y <= 1.0:
			end = c + Vector2(0.62, 0.0)
		# the node's origin is the top corner of its first tile (FurnitureNode: Iso.tile_top(pos))
		return Iso.grid_to_local(end - o) + Vector2(0.0, lift)
	return Vector2(22.0, lift)

func art() -> Texture2D:
	var p := ART_DIR + "project_%s_%d.png" % [project_id, stage]
	return load(p) as Texture2D if ResourceLoader.exists(p) else null

func _draw() -> void:
	var t := art()
	if t != null:
		var sz := Vector2(t.get_size()) / ART_K
		draw_texture_rect(t, Rect2(-Vector2(sz.x * 0.5, sz.y), sz), false)
		return
	# round M P1 4: a cream tray with a dark rim under the prop so it reads on any furniture (the
	# pink yarn sank into the pink sofa); the props themselves use colours away from the sofa's pink
	draw_set_transform(Vector2(0, 2), 0.0, Vector2(1.0, 0.42))
	draw_circle(Vector2(0, 4), 14.0 * READ_SCALE, Color(0.2, 0.12, 0.16, 0.22))   # shadow
	draw_circle(Vector2.ZERO, 13.0 * READ_SCALE, TRAY_RIM if not finished else GOLD_RIM)   # round O: a gold rim when done
	draw_circle(Vector2.ZERO, 11.6 * READ_SCALE, TRAY)
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE * READ_SCALE)
	var k := clampi(stage, 1, stages)
	if finished:
		k = stages
		draw_set_transform(Vector2(0, -10), 0.0, Vector2.ONE)
		draw_circle(Vector2.ZERO, 22.0 * READ_SCALE, Color(1, 0.93, 0.7, 0.16))
		for i in 6:
			var a := TAU * float(i) / 6.0 + 0.3
			var c := Vector2.from_angle(a) * 17.0 * READ_SCALE
			draw_line(c + Vector2(-3, 0), c + Vector2(3, 0), Color(1, 0.85, 0.45, 0.9), 2.0)
			draw_line(c + Vector2(0, -3), c + Vector2(0, 3), Color(1, 0.85, 0.45, 0.9), 2.0)
		draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE * READ_SCALE)
		# review round O P1 1: the finished piece is its own drawing, not stage 5 with a glow
		match project_id:
			"scarf":
				_scarf_done()
			"window_garden":
				_garden_done()
			"song":
				_song_done()
			"cranes":
				_cranes_done()
			"kite", "lantern", "card":
				_seasonal(5)
				_bow(Vector2(0, -24))
			_:
				_sheets(k)
		return
	match project_id:
		"scarf":
			_yarn(k)
		"window_garden":
			_plant(k)
		"song":
			_sheets(k)
		"cranes":
			_cranes(k)
		"kite", "lantern", "card":
			_seasonal(k)
	_sub_detail()
	_beads()

const INK := Color(0.3, 0.2, 0.26, 0.95)
const TRAY := Color(0.99, 0.95, 0.84)
const TRAY_RIM := Color(0.42, 0.3, 0.24)
const YARN := Color(0.24, 0.62, 0.6)        # teal (round M: not pink on the pink sofa)
const YARN_HI := Color(0.62, 0.88, 0.84)
const SCARF := Color(0.32, 0.7, 0.66)
const SCARF_ROW := Color(0.18, 0.48, 0.46)
func _yarn(k: int) -> void:
	# a ball of yarn, then a scarf growing from the needles
	draw_circle(Vector2(-6, -6), 6.0, YARN)
	draw_arc(Vector2(-6, -6), 6.0, 0.0, TAU, 18, INK, 1.2, true)
	draw_arc(Vector2(-6, -6), 3.5, 0.6, 2.6, 8, YARN_HI, 1.0, true)
	# stage 1 already has the needles and a first row (the project is started, not just a ball)
	if k == 1:
		draw_rect(Rect2(2, -10, 7, 3), SCARF)
		draw_line(Vector2(0, -14), Vector2(10, -8), Color(0.75, 0.6, 0.45), 1.4)
		draw_line(Vector2(11, -14), Vector2(1, -8), Color(0.75, 0.6, 0.45), 1.4)
	if k >= 2:
		var len := 4.0 + 5.0 * float(k - 1)
		draw_rect(Rect2(2, -10, 7, len), SCARF)
		for i in int(len / 3.0):
			draw_line(Vector2(2, -9 + i * 3.0), Vector2(9, -9 + i * 3.0), SCARF_ROW, 1.0)
		draw_line(Vector2(0, -14), Vector2(10, -8), Color(0.75, 0.6, 0.45), 1.4)
		draw_line(Vector2(11, -14), Vector2(1, -8), Color(0.75, 0.6, 0.45), 1.4)

func _plant(k: int) -> void:
	# a pot, a sprout, leaves, a bud, a flower
	draw_colored_polygon(PackedVector2Array([Vector2(-6, -8), Vector2(6, -8), Vector2(4, 0), Vector2(-4, 0)]), Color(0.84, 0.52, 0.4))
	draw_line(Vector2(-6, -8), Vector2(6, -8), INK, 1.2)
	draw_rect(Rect2(-5, -9, 10, 1.5), Color(0.45, 0.32, 0.25))   # soil
	if k == 1:
		draw_line(Vector2(0, -9), Vector2(0, -12), Color(0.38, 0.6, 0.32), 1.5)   # a seedling at once
		draw_circle(Vector2(1.5, -12.5), 1.6, Color(0.45, 0.72, 0.4))
	if k >= 2:
		draw_line(Vector2(0, -8), Vector2(0, -8 - 3.0 * k), Color(0.38, 0.6, 0.32), 1.5)
	if k >= 3:
		draw_circle(Vector2(-3, -14), 2.5, Color(0.45, 0.72, 0.4))
		draw_circle(Vector2(3, -16), 2.5, Color(0.45, 0.72, 0.4))
	if k >= 4:
		draw_circle(Vector2(0, -8 - 3.0 * k), 2.2, Color(0.98, 0.7, 0.78) if k == 4 else Color(1, 0.55, 0.68))
	if k >= 5:
		for i in 5:
			draw_circle(Vector2(0, -23) + Vector2.from_angle(TAU * i / 5.0) * 3.0, 2.0, Color(1, 0.72, 0.8))

func _sheets(k: int) -> void:
	# a sheet of music; more notes per stage, a second sheet at the end
	var n := mini(k, 4)
	draw_rect(Rect2(-8, -14, 14, 12), Color(1, 0.98, 0.93))
	draw_rect(Rect2(-8, -14, 14, 12), INK, false, 1.0)
	for i in 3:
		draw_line(Vector2(-7, -11 + i * 3), Vector2(5, -11 + i * 3), Color(0.6, 0.55, 0.6, 0.7), 0.8)
	for i in n:
		draw_circle(Vector2(-5 + i * 3, -8 - (i % 2) * 3), 1.2, INK)
	if k >= 5:
		draw_rect(Rect2(-2, -17, 14, 12), Color(1, 0.96, 0.9))
		draw_rect(Rect2(-2, -17, 14, 12), INK, false, 1.0)

func _cranes(k: int) -> void:
	# paper cranes, one more per stage, strung at the end
	var cols := [Color(1, 0.75, 0.8), Color(0.75, 0.85, 1), Color(1, 0.92, 0.65), Color(0.78, 0.95, 0.8), Color(0.9, 0.8, 1)]
	for i in mini(k, 5):
		var c := Vector2(-10 + i * 6, -4 - (i % 2) * 2)
		draw_colored_polygon(PackedVector2Array([c + Vector2(-3, 0), c + Vector2(0, -4), c + Vector2(3, 0), c + Vector2(0, 1)]), cols[i])
		draw_polyline(PackedVector2Array([c + Vector2(-3, 0), c + Vector2(0, -4), c + Vector2(3, 0)]), INK, 0.8)
	if k >= 4:
		draw_line(Vector2(-12, -9), Vector2(16, -9), Color(0.7, 0.55, 0.5), 0.8)

# ---------------------------------------------------------------- review round O P1 1: finished pieces
const GOLD := Color(0.95, 0.74, 0.25)
const GOLD_RIM := Color(0.78, 0.56, 0.16)
const BOW := Color(0.9, 0.32, 0.42)
func _bow(c: Vector2) -> void:
	draw_colored_polygon(PackedVector2Array([c, c + Vector2(-4, -2.5), c + Vector2(-4, 2.5)]), BOW)
	draw_colored_polygon(PackedVector2Array([c, c + Vector2(4, -2.5), c + Vector2(4, 2.5)]), BOW)
	draw_circle(c, 1.2, BOW.darkened(0.2))

func _scarf_done() -> void:
	# the scarf folded in three with its fringe, a bow on top (no yarn ball, no needles)
	for i in 3:
		var y := -4.0 - i * 4.0
		draw_rect(Rect2(-9, y - 3.5, 18, 4), SCARF if i % 2 == 0 else SCARF.lightened(0.12))
		draw_line(Vector2(-9, y + 0.5), Vector2(9, y + 0.5), SCARF_ROW, 0.8)
	for i in 6:
		draw_line(Vector2(-8 + i * 3, 0.5), Vector2(-8 + i * 3, 3.5), SCARF_ROW, 1.0)
	_bow(Vector2(0, -15.5))

func _garden_done() -> void:
	# a full pot in bloom: three flowers, leaves, a ribbon on the pot
	draw_colored_polygon(PackedVector2Array([Vector2(-8, -8), Vector2(8, -8), Vector2(6, 0), Vector2(-6, 0)]), Color(0.84, 0.52, 0.4))
	draw_rect(Rect2(-7, -6, 14, 2), BOW)
	for i in 3:
		var x := -5.0 + i * 5.0
		var h := 14.0 + (i % 2) * 5.0
		draw_line(Vector2(x, -8), Vector2(x, -8 - h), Color(0.38, 0.6, 0.32), 1.4)
		draw_circle(Vector2(x - 2, -8 - h * 0.5), 2.0, Color(0.45, 0.72, 0.4))
		for j in 5:
			draw_circle(Vector2(x, -8 - h) + Vector2.from_angle(TAU * j / 5.0) * 2.6, 1.8, [Color(1, 0.62, 0.74), Color(1, 0.86, 0.45), Color(0.8, 0.7, 1)][i])
		draw_circle(Vector2(x, -8 - h), 1.2, GOLD)

func _song_done() -> void:
	# the song bound as a little open songbook, a gold ribbon and gold notes rising
	draw_colored_polygon(PackedVector2Array([Vector2(-12, -14), Vector2(0, -12), Vector2(0, 0), Vector2(-12, -2)]), Color(1, 0.98, 0.93))
	draw_colored_polygon(PackedVector2Array([Vector2(12, -14), Vector2(0, -12), Vector2(0, 0), Vector2(12, -2)]), Color(1, 0.96, 0.9))
	draw_polyline(PackedVector2Array([Vector2(-12, -14), Vector2(0, -12), Vector2(12, -14), Vector2(12, -2), Vector2(0, 0), Vector2(-12, -2), Vector2(-12, -14)]), INK, 1.0)
	draw_line(Vector2(0, -12), Vector2(0, 0), INK, 0.8)
	for i in 4:
		draw_line(Vector2(-10, -10 + i * 2.5), Vector2(-2, -9.4 + i * 2.5), Color(0.6, 0.55, 0.6, 0.7), 0.6)
		draw_line(Vector2(2, -9.4 + i * 2.5), Vector2(10, -10 + i * 2.5), Color(0.6, 0.55, 0.6, 0.7), 0.6)
	draw_line(Vector2(1, -12), Vector2(3, 3), GOLD, 1.6)
	for i in 3:
		var c := Vector2(-8 + i * 8, -19 - (i % 2) * 4)
		draw_circle(c, 1.8, GOLD)
		draw_line(c + Vector2(1.6, 0), c + Vector2(1.6, -5), GOLD, 1.0)

func _cranes_done() -> void:
	# the crane string hung from a little stick: five cranes in a column, tall (not the flat row)
	draw_line(Vector2(-10, -30), Vector2(10, -30), Color(0.55, 0.4, 0.3), 1.6)
	draw_line(Vector2(0, -30), Vector2(0, -2), Color(0.7, 0.55, 0.5), 0.7)
	var cols := [Color(1, 0.75, 0.8), Color(0.75, 0.85, 1), Color(1, 0.92, 0.65), Color(0.78, 0.95, 0.8), Color(0.9, 0.8, 1)]
	for i in 5:
		var c := Vector2(0, -26 + i * 5.5)
		draw_colored_polygon(PackedVector2Array([c + Vector2(-4, 0), c + Vector2(0, -3), c + Vector2(4, 0), c + Vector2(0, 1.5)]), cols[i])
		draw_polyline(PackedVector2Array([c + Vector2(-4, 0), c + Vector2(0, -3), c + Vector2(4, 0)]), INK, 0.7)
	_bow(Vector2(0, -30))

# ---------------------------------------------------------------- review round O P3 8: seasonal projects
func _seasonal(k: int) -> void:
	match project_id:
		"kite":
			# sky-blue paper, then the frame, the sail, the tail with bows
			if k <= 1:
				draw_rect(Rect2(-8, -6, 16, 5), Color(0.55, 0.78, 0.95))
				draw_rect(Rect2(-8, -6, 16, 5), INK, false, 0.8)
				return
			var top := Vector2(0, -24)
			var pts := PackedVector2Array([top, Vector2(9, -14), Vector2(0, -2), Vector2(-9, -14)])
			if k >= 3:
				draw_colored_polygon(pts, Color(0.5, 0.75, 0.95))
				draw_colored_polygon(PackedVector2Array([top, Vector2(9, -14), Vector2(0, -14)]), Color(0.98, 0.6, 0.55))
			pts.append(top)
			draw_polyline(pts, INK, 0.9)
			draw_line(top, Vector2(0, -2), Color(0.6, 0.45, 0.3), 1.0)
			draw_line(Vector2(-9, -14), Vector2(9, -14), Color(0.6, 0.45, 0.3), 1.0)
			if k >= 4:
				var prev := Vector2(0, -2)
				for i in 3:
					var c := Vector2(4 + i * 3 - (i % 2) * 4, 2 + i * 1.5)
					draw_line(prev, c, INK, 0.7)
					_bowlet(c)
					prev = c
		"lantern":
			# ten sticks, the five-point star frame, red cellophane, gold tassels
			if k <= 1:
				for i in 5:
					draw_line(Vector2(-9 + i * 4, -2), Vector2(-7 + i * 4, -12), Color(0.75, 0.6, 0.38), 1.2)
				return
			var c := Vector2(0, -14)
			var pts := PackedVector2Array()
			for i in 10:
				pts.append(c + Vector2.from_angle(-PI / 2.0 + TAU * i / 10.0) * (11.0 if i % 2 == 0 else 5.0))
			if k >= 3:
				draw_colored_polygon(pts, Color(0.95, 0.32, 0.3, 0.92))
				draw_circle(c, 3.0, Color(1, 0.9, 0.55, 0.9))
			pts.append(pts[0])
			draw_polyline(pts, Color(0.62, 0.45, 0.25), 1.1)
			draw_line(c + Vector2(0, 5), Vector2(0, 0), Color(0.6, 0.45, 0.3), 1.0)
			if k >= 4:
				for i in [0, 4]:
					var tip: Vector2 = pts[i * 2]
					draw_line(tip, tip + Vector2(0, 5), GOLD, 1.4)
		"card":
			# a folded red card, the tree on its front, colour, glitter
			draw_colored_polygon(PackedVector2Array([Vector2(-10, -20), Vector2(0, -22), Vector2(0, 0), Vector2(-10, -2)]), Color(0.86, 0.26, 0.3))
			draw_colored_polygon(PackedVector2Array([Vector2(0, -22), Vector2(10, -20), Vector2(10, -2), Vector2(0, 0)]), Color(0.95, 0.38, 0.4))
			draw_polyline(PackedVector2Array([Vector2(-10, -20), Vector2(0, -22), Vector2(10, -20), Vector2(10, -2), Vector2(0, 0), Vector2(-10, -2), Vector2(-10, -20)]), INK, 0.9)
			if k >= 2:
				var tree := PackedVector2Array([Vector2(5, -18), Vector2(9, -6), Vector2(1, -6)])
				draw_colored_polygon(tree, Color(0.3, 0.62, 0.38) if k >= 3 else Color(1, 0.96, 0.9))
				tree.append(tree[0])
				draw_polyline(tree, INK, 0.7)
			if k >= 3:
				for c in [Vector2(4, -10), Vector2(6.5, -8), Vector2(5, -13)]:
					draw_circle(c, 0.9, GOLD)
			if k >= 4:
				for i in 7:
					draw_circle(Vector2(-8 + (i * 5) % 17, -18 + (i * 7) % 16), 0.6, Color(1, 0.95, 0.7))

func _bowlet(c: Vector2) -> void:
	draw_colored_polygon(PackedVector2Array([c, c + Vector2(-2, -1.2), c + Vector2(-2, 1.2)]), BOW)
	draw_colored_polygon(PackedVector2Array([c, c + Vector2(2, -1.2), c + Vector2(2, 1.2)]), BOW)
