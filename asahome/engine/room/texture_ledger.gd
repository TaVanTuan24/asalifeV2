## Round H TECH 3: one ledger of the big resident textures, by kind: furniture / house / style
## atlases, the surround backdrop atlas, guest strips and Asa's strips. Callers note a texture
## when they keep it (by path, so a shared one counts once) and forget it when they drop it.
## Guest strips come from GuestSheets.resident (already counted per strip); Asa's strips from the
## live AsaSpriteSet. [report] is what the debug HUD and the tests read.
class_name TextureLedger
extends RefCounted

static var entries := {}    # path -> {"kind", "bytes", "refs"}
## Round I TECH 3: a total budget for the resident textures (atlases, backdrop, seasonal, guests, Asa).
## Over it, debug builds warn once (and the tests read [over_budget]); nothing is evicted silently.
const BUDGET_BYTES := 96 * 1024 * 1024
static var budget_bytes := BUDGET_BYTES
static var budget_warnings := 0
static var forgets := 0
const KINDS := ["atlas", "backdrop", "seasonal", "props", "guests", "asa"]
static var asa_bytes_fn: Callable   # main: the controller's AsaSpriteSet strips (loaded_bytes w/o guests)

static func bytes_of(t: Texture2D) -> int:
	return t.get_width() * t.get_height() * 4 if t != null else 0

## A holder keeps [t] (a second holder of the same path only adds a ref).
static func note(kind: String, path: String, t: Texture2D) -> void:
	if t == null or path == "":
		return
	var refs := int(entries[path].get("refs", 1)) + 1 if entries.has(path) else 1
	entries[path] = {"kind": kind, "bytes": bytes_of(t), "refs": refs}
	check_budget()

## A holder drops [path]; the entry goes when its last holder forgets it.
static func forget(path: String) -> void:
	if not entries.has(path):
		return
	forgets += 1
	var refs := int(entries[path].get("refs", 1)) - 1
	if refs <= 0:
		entries.erase(path)
	else:
		entries[path]["refs"] = refs

static func forget_kind(kind: String) -> int:
	var n := 0
	for p in entries.keys():
		if str(entries[p]["kind"]) == kind:
			entries.erase(p)
			n += 1
	forgets += n
	return n

static func over_budget() -> bool:
	return int(report()["total"]) > budget_bytes

## Review round J TECH: soft-evict. Over the budget, the idle caches go first (seasonal art, then
## props): a cache nobody holds (no node keeps its art) is released and forgets its entries; a
## cache in use is never touched. Each cache registers [idle] + [release] once (static Callables).
const EVICT_ORDER := ["seasonal", "props"]
static var evictors := {}       # name -> {"kind", "idle": Callable, "release": Callable}
static var soft_evicts := 0
static var _evicting := false

static func register_evictor(name: String, kind: String, idle: Callable, release: Callable) -> void:
	if not evictors.has(name):
		evictors[name] = {"kind": kind, "idle": idle, "release": release}

## Releases idle caches (seasonal first, then props) until the total fits; returns how many went.
static func soft_evict() -> int:
	if _evicting:
		return 0
	_evicting = true
	var n := 0
	for kind in EVICT_ORDER:
		for nm in evictors.keys():
			if not over_budget():
				break
			var e: Dictionary = evictors[nm]
			if str(e["kind"]) != kind or bytes(kind) <= 0:
				continue
			var idle: Callable = e["idle"]
			if idle.is_valid() and bool(idle.call()):
				(e["release"] as Callable).call()
				n += 1
	soft_evicts += n
	_evicting = false
	return n

## Round M tech P3 3 (LOW_MEMORY): every idle cache goes now (budget or not): seasonal art, props,
## the tea cup, the ribbon; a cache in use stays. They reload lazily on their next draw.
static func release_idle() -> int:
	var n := 0
	for nm in evictors.keys():
		var e: Dictionary = evictors[nm]
		var idle: Callable = e["idle"]
		if idle.is_valid() and bool(idle.call()):
			(e["release"] as Callable).call()
			n += 1
	return n

static func check_budget() -> bool:
	if over_budget():
		soft_evict()
	var over := over_budget()
	if over and budget_warnings == 0 and OS.is_debug_build():
		budget_warnings += 1
		push_warning("AsaHome: resident textures %d B over the %d B budget %s" % [int(report()["total"]), budget_bytes, str(report())])
	return over

static func bytes(kind: String) -> int:
	if kind == "guests":
		return GuestSheets.shared_bytes()
	if kind == "asa":
		return int(asa_bytes_fn.call()) if asa_bytes_fn.is_valid() else 0
	var n := 0
	for p in entries:
		if str(entries[p]["kind"]) == kind:
			n += int(entries[p]["bytes"])
	return n

static func report() -> Dictionary:
	var r := {}
	var total := 0
	for k in KINDS:
		r[k] = bytes(k)
		total += int(r[k])
	r["total"] = total
	return r
