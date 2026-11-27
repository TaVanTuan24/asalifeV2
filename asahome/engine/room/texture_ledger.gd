## Round H TECH 3: one ledger of the big resident textures, by kind: furniture / house / style
## atlases, the surround backdrop atlas, guest strips and Asa's strips. Callers note a texture
## when they keep it (by path, so a shared one counts once) and forget it when they drop it.
## Guest strips come from GuestSheets.resident (already counted per strip); Asa's strips from the
## live AsaSpriteSet. [report] is what the debug HUD and the tests read.
class_name TextureLedger
extends RefCounted

static var entries := {}    # path -> {"kind", "bytes"}
static var asa_bytes_fn: Callable   # main: the controller's AsaSpriteSet strips (loaded_bytes w/o guests)

static func bytes_of(t: Texture2D) -> int:
	return t.get_width() * t.get_height() * 4 if t != null else 0

static func note(kind: String, path: String, t: Texture2D) -> void:
	if t == null or path == "":
		return
	entries[path] = {"kind": kind, "bytes": bytes_of(t)}

static func forget(path: String) -> void:
	entries.erase(path)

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
	for k in ["atlas", "backdrop", "guests", "asa"]:
		r[k] = bytes(k)
		total += int(r[k])
	r["total"] = total
	return r
