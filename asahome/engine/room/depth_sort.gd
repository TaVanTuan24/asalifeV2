## Isometric painter's order for multi-tile footprints (scene API §4).
## A before B if A.x1 <= B.x0 or A.y1 <= B.y0. Non-separated pairs (overlap) fall back
## to key (cx+cy, bias, id). Kahn topological sort with that key as tie-break; cycles
## (only possible with overlapping rects) are broken by the smallest remaining key.
class_name DepthSort
extends RefCounted

const EPS := 0.0001

## items: Array of {id:String, rect:Rect2, bias:int}. Returns ids back-to-front.
static func order(items: Array) -> Array:
	var n := items.size()
	var keys := []
	keys.resize(n)
	for i in n:
		var r: Rect2 = items[i]["rect"]
		var c := r.get_center()
		keys[i] = [c.x + c.y, int(items[i].get("bias", 0)), str(items[i]["id"])]
	var succ := []
	succ.resize(n)
	var indeg := PackedInt32Array()
	indeg.resize(n)
	for i in n:
		succ[i] = []
	for i in n:
		for j in range(i + 1, n):
			var c := compare(items[i]["rect"], items[j]["rect"], keys[i], keys[j])
			if c < 0:
				succ[i].append(j); indeg[j] += 1
			elif c > 0:
				succ[j].append(i); indeg[i] += 1
	var done := PackedByteArray()
	done.resize(n)
	var out := []
	for _step in n:
		var best := -1
		for i in n:
			if done[i] == 0 and indeg[i] == 0 and (best < 0 or _key_less(keys[i], keys[best])):
				best = i
		if best < 0:
			# cycle: pick smallest key among the rest
			for i in n:
				if done[i] == 0 and (best < 0 or _key_less(keys[i], keys[best])):
					best = i
		done[best] = 1
		out.append(items[best]["id"])
		for j in succ[best]:
			indeg[j] -= 1
	return out

## -1: a behind b, 1: b behind a, 0 never (always ordered; key fallback).
static func compare(a: Rect2, b: Rect2, ka: Array, kb: Array) -> int:
	var a_behind := a.end.x <= b.position.x + EPS or a.end.y <= b.position.y + EPS
	var b_behind := b.end.x <= a.position.x + EPS or b.end.y <= a.position.y + EPS
	if a_behind and not b_behind:
		return -1
	if b_behind and not a_behind:
		return 1
	if a_behind and b_behind:
		return 0 # diagonal neighbours: screen footprints do not overlap, any order is correct
	return -1 if _key_less(ka, kb) else 1

## Place `subject` after every id in `after_ids` and before every id in `before_ids`.
## Overrides the geometric/bias order. If a "before" id currently sits at or before the
## last "after" id, it is moved just after that after-id, then subject is inserted
## immediately after the last after-id (desk, then Asa, then chair for W/N).
static func apply_explicit(order: Array, subject: String, after_ids: Array, before_ids: Array) -> Array:
	var ids := []
	var seen := false
	for id in order:
		if str(id) == subject:
			seen = true
			continue
		ids.append(id)
	if not seen:
		return order.duplicate()
	var afters := []
	for a in after_ids:
		if ids.has(a):
			afters.append(a)
	var befores := []
	for b in before_ids:
		if ids.has(b):
			befores.append(b)
	if afters.is_empty() and befores.is_empty():
		return order.duplicate()
	if not afters.is_empty() and not befores.is_empty():
		var last_after := 0
		for a in afters:
			last_after = maxi(last_after, ids.find(a))
		var to_move := []
		for b in befores:
			if ids.find(b) <= last_after:
				to_move.append(b)
		for b in to_move:
			ids.erase(b)
		last_after = 0
		for a in afters:
			last_after = maxi(last_after, ids.find(a))
		for i in to_move.size():
			ids.insert(last_after + 1 + i, to_move[i])
		last_after = 0
		for a in afters:
			last_after = maxi(last_after, ids.find(a))
		ids.insert(last_after + 1, subject)
		return ids
	if not afters.is_empty():
		var idx := 0
		for a in afters:
			idx = maxi(idx, ids.find(a))
		ids.insert(idx + 1, subject)
		return ids
	var idx := ids.size()
	for b in befores:
		var f: int = ids.find(b)
		if f >= 0:
			idx = mini(idx, f)
	ids.insert(idx, subject)
	return ids

static func _key_less(a: Array, b: Array) -> bool:
	if absf(a[0] - b[0]) > EPS:
		return a[0] < b[0]
	if a[1] != b[1]:
		return a[1] < b[1]
	return a[2] < b[2]
