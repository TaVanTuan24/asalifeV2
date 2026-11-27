extends RefCounted

const TestTiming = preload("res://tests/timing.gd")

func _o(items: Array) -> Array:
	return DepthSort.order(items)

func _it(id: String, r: Rect2, bias := 0) -> Dictionary:
	return {"id": id, "rect": r, "bias": bias}

func _before(order: Array, a: String, b: String) -> bool:
	return order.find(a) < order.find(b)

func run(t) -> void:
	# 1x1 boxes along the diagonal
	var o := _o([_it("c", Rect2(2, 2, 1, 1)), _it("a", Rect2(0, 0, 1, 1)), _it("b", Rect2(1, 1, 1, 1))])
	t.check(o == ["a", "b", "c"], "diagonal 1x1 back-to-front %s" % str(o))
	# Long sofa 3x1 at (0,3) vs a lamp at (2,2): lamp.y1=3 <= sofa.y0=3 -> lamp first.
	o = _o([_it("sofa", Rect2(0, 3, 3, 1)), _it("lamp", Rect2(2, 2, 1, 1))])
	t.check(_before(o, "lamp", "sofa"), "lamp (2,2) behind 3x1 sofa (0,3) %s" % str(o))
	# Classic failure of centre-sum keys: long bed 1x4 at (0,0) and box at (1,3).
	# centre sums: bed 0.5+2=2.5, box 1.5+3.5=5 -> fine; reverse case: box (1,0) vs bed 1x4 at (0,0): bed.x1=1<=1 -> bed first
	o = _o([_it("box", Rect2(1, 0, 1, 1)), _it("bed", Rect2(0, 0, 1, 4))])
	t.check(_before(o, "bed", "box"), "1x4 bed at x=0 drawn before box at (1,0) %s" % str(o))
	# Here centre-sum alone would be wrong: bed centre (0.5,2)=2.5 > box centre (1.5,0.5)=2.0
	t.check(Rect2(0, 0, 1, 4).get_center().x + Rect2(0, 0, 1, 4).get_center().y > 2.0, "case really defeats a centre-sum key")
	# Wide wardrobe 4x1 at (0,0) and chair at (2,1) in front
	o = _o([_it("chair", Rect2(2, 1, 1, 1)), _it("wardrobe", Rect2(0, 0, 4, 1))])
	t.check(_before(o, "wardrobe", "chair"), "4x1 wardrobe before chair in front %s" % str(o))
	# Asa (small fractional rect) walking between table 2x2 at (2,2) and bed at (5,2)
	var asa := Rect2(4.2, 2.7, 0.6, 0.6)
	o = _o([_it("bed", Rect2(5, 2, 2, 1)), _it("asa", asa), _it("table", Rect2(2, 2, 2, 2))])
	t.check(_before(o, "table", "asa") and _before(o, "asa", "bed"), "Asa between table and bed %s" % str(o))
	# Asa behind a 2x2 table (smaller y)
	o = _o([_it("table", Rect2(2, 2, 2, 2)), _it("asa", Rect2(2.7, 1.2, 0.6, 0.6))])
	t.check(_before(o, "asa", "table"), "Asa behind table drawn first %s" % str(o))
	# Asa in front of the table
	o = _o([_it("table", Rect2(2, 2, 2, 2)), _it("asa", Rect2(2.7, 4.1, 0.6, 0.6))])
	t.check(_before(o, "table", "asa"), "Asa in front of table drawn last %s" % str(o))
	# Overlap (sitting on chair): bias decides
	o = _o([_it("asa", Rect2(3.2, 3.2, 0.6, 0.6), 1), _it("chair", Rect2(3, 3, 1, 1))])
	t.check(o == ["chair", "asa"], "overlap: Asa bias +1 sits in front of chair %s" % str(o))
	o = _o([_it("asa", Rect2(3.2, 3.2, 0.6, 0.6), -1), _it("bed", Rect2(3, 3, 1, 1))])
	t.check(o == ["asa", "bed"], "overlap: Asa bias -1 goes under blanket %s" % str(o))
	# Pinwheel of four 2x1/1x2 pieces around (1,1) — must be a valid order for every separated pair
	var pin := [_it("A", Rect2(0, 0, 2, 1)), _it("B", Rect2(2, 0, 1, 2)), _it("C", Rect2(1, 2, 2, 1)), _it("D", Rect2(0, 1, 1, 2))]
	o = _o(pin)
	t.check(_valid(o, pin), "pinwheel order respects every pairwise constraint %s" % str(o))
	# Random non-overlapping layouts: verify all pairwise constraints, deterministic output
	var rng := RandomNumberGenerator.new()
	rng.seed = 20261116
	var all_ok := true
	var det_ok := true
	for trial in 200:
		var items := _random_layout(rng, 12, 12, 25)
		var ord := _o(items)
		if not _valid(ord, items):
			all_ok = false
		var shuffled := items.duplicate()
		shuffled.shuffle()
		if _o(shuffled) != ord:
			det_ok = false
	t.check(all_ok, "200 random 12x12 layouts (<=25 multi-tile pieces) satisfy all constraints")
	t.check(det_ok, "order is independent of input order")
	var big := _random_layout(rng, 12, 12, 60)
	# round M tech P2 2: through TestTiming (avg < 16 ms, the second-worst of 10 under the ceiling)
	var sort_ms := TestTiming.sample(func(): _o(big), 10)
	t.check(TestTiming.ok("depth sort of %d entities" % big.size(), sort_ms, 16.0, 40.0), "sorting %d entities: avg < 16 ms (re-sort only when dirty)" % big.size())

	# Explicit work-pose insertion (overrides bias / geometry)
	var base := ["lamp", "desk", "chair", "asa"]
	var es := DepthSort.apply_explicit(base, "asa", ["chair", "desk"], [])
	t.check(es == ["lamp", "desk", "chair", "asa"], "E/S: Asa inserted after chair and desk %s" % str(es))
	es = DepthSort.apply_explicit(["asa", "lamp", "chair", "desk"], "asa", ["chair", "desk"], [])
	t.check(es == ["lamp", "chair", "desk", "asa"], "E/S: Asa pulled after the later of chair/desk %s" % str(es))
	var wn := DepthSort.apply_explicit(["desk", "lamp", "chair", "asa"], "asa", ["desk"], ["chair"])
	t.check(wn == ["desk", "asa", "lamp", "chair"], "W/N: Asa after desk and before chair %s" % str(wn))
	wn = DepthSort.apply_explicit(["chair", "lamp", "desk", "asa"], "asa", ["desk"], ["chair"])
	t.check(wn == ["lamp", "desk", "asa", "chair"], "W/N: chair moved after the desk, Asa in between %s" % str(wn))
	t.check(DepthSort.apply_explicit(base, "ghost", ["desk"], []) == base, "unknown subject leaves the order unchanged")

func _valid(order: Array, items: Array) -> bool:
	for a in items:
		for b in items:
			if a == b:
				continue
			var ra: Rect2 = a["rect"]
			var rb: Rect2 = b["rect"]
			var a_behind := ra.end.x <= rb.position.x or ra.end.y <= rb.position.y
			var b_behind := rb.end.x <= ra.position.x or rb.end.y <= ra.position.y
			if a_behind and not b_behind and order.find(a["id"]) > order.find(b["id"]):
				return false
	return true

func _random_layout(rng: RandomNumberGenerator, w: int, h: int, n: int) -> Array:
	var occ := {}
	var out := []
	var tries := 0
	while out.size() < n and tries < 2000:
		tries += 1
		var fw := rng.randi_range(1, 3)
		var fh := rng.randi_range(1, 3)
		var x := rng.randi_range(0, w - fw)
		var y := rng.randi_range(0, h - fh)
		var free := true
		for yy in range(y, y + fh):
			for xx in range(x, x + fw):
				if occ.has(Vector2i(xx, yy)):
					free = false
		if not free:
			continue
		for yy in range(y, y + fh):
			for xx in range(x, x + fw):
				occ[Vector2i(xx, yy)] = true
		out.append(_it("p%d" % out.size(), Rect2(x, y, fw, fh)))
	return out
