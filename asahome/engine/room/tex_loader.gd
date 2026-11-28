class_name TexLoader
extends RefCounted
## Round I wrap-up: threaded texture loads through one place. Godot 4.7's DUMMY renderer (headless
## tests, CI exports) keeps its texture RIDs in a non-thread-safe owner, so a worker-thread load racing
## a main-thread texture create can corrupt it ("Initializing already initialized RID" -> "Parameter
## "t" is null" + a leaked DummyTexture RID; the round H/I flake). Under the dummy renderer a request
## is queued instead and loaded synchronously on the main thread when collected (a frame or 3 ms later), so
## the pending / in-flight / poll() state machine is the same. Real renderers load on a worker thread.

static var queued: Dictionary = {}     # path -> [process frame, usec] of the request (dummy renderer only)
static var _dummy := -1

## Review round J T1: true when worker-thread loads are used (tests / reports).
static func threaded() -> bool:
	return not dummy()

static func dummy() -> bool:
	if _dummy < 0:
		_dummy = 1 if RenderingServer.get_current_rendering_driver_name() in ["dummy", ""] or DisplayServer.get_name() == "headless" else 0
		# review round J T1: ASAHOME_TEXLOADER_FORCE_THREAD=1 forces real worker-thread loads (for a
		# real-renderer run, e.g. xvfb + opengl3: scripts/asahome-engine-tests-threaded.sh)
		if OS.get_environment("ASAHOME_TEXLOADER_FORCE_THREAD") == "1":
			_dummy = 0
		elif OS.get_environment("ASAHOME_TEXLOADER_FORCE_THREAD") == "0":
			_dummy = 1
	return _dummy == 1

static func request(p: String, who := "") -> int:
	if dummy():
		if not ResourceLoader.exists(p):
			return ERR_FILE_NOT_FOUND
		if not queued.has(p):
			queued[p] = [Engine.get_process_frames(), Time.get_ticks_usec()]
		return OK
	# round N tech P1 1: one threaded request per path until it is fetched (a second request on a
	# path in flight adds a loader user that one fetch never releases: a leaked load token)
	if requested.has(p):
		dup_requests += 1
		# round O tech P1: where the duplicates come from (requester tag -> count, first paths)
		var key := "%s<-%s st%d" % [who.get_slice("#", 0) if who != "" else "?", str(requested[p]).get_slice("#", 0), ResourceLoader.load_threaded_get_status(p)]
		dup_by[key] = int(dup_by.get(key, 0)) + 1
		if dup_paths.size() < 12 and not dup_paths.has(p.get_file()):
			dup_paths.append(p.get_file())
			if OS.get_environment("ASAHOME_TEXLOADER_TRACE") == "1":
				print("TEXLOADER_DUP %s %s" % [p.get_file(), str(get_stack())])
		return OK
	var e := ResourceLoader.load_threaded_request(p, "Texture2D")
	if e == OK:
		requested[p] = who if who != "" else "?"
	return e

## Tests (round R tech 4): report IN_PROGRESS for every pending request so a real renderer, where a
## strip can finish before the next line, still exercises the sync-waits-for-in-flight path.
static var force_in_progress := false

static func status(p: String) -> int:
	if force_in_progress and (queued.has(p) or requested.has(p)):
		return ResourceLoader.THREAD_LOAD_IN_PROGRESS
	if dummy():
		if not queued.has(p):
			return ResourceLoader.THREAD_LOAD_INVALID_RESOURCE
		var q: Array = queued[p]
		var waited := Engine.get_process_frames() > int(q[0]) or Time.get_ticks_usec() - int(q[1]) > 3000
		return ResourceLoader.THREAD_LOAD_LOADED if waited else ResourceLoader.THREAD_LOAD_IN_PROGRESS
	return ResourceLoader.load_threaded_get_status(p)

## Blocks until loaded (like load_threaded_get).
static func fetch(p: String) -> Resource:
	if dummy():
		queued.erase(p)
		return ResourceLoader.load(p, "Texture2D")
	requested.erase(p)
	return ResourceLoader.load_threaded_get(p)

## Review round N tech P1 1: exit / test teardown: collect every threaded load never fetched (an
## unfetched load keeps its loader token: the RefCounted "leaked at exit" of the real-renderer run).
static var requested: Dictionary = {}   # path -> true while a threaded load is not fetched
static var dup_requests := 0   # tests
static var dup_by := {}        # "who<-first requester" -> count
static var dup_paths: Array = []
static func drain_all() -> int:
	var n := 0
	for p in requested.keys():
		if ResourceLoader.load_threaded_get_status(p) != ResourceLoader.THREAD_LOAD_INVALID_RESOURCE:
			ResourceLoader.load_threaded_get(p)
			n += 1
	requested.clear()
	queued.clear()
	print("ENGINE_TEXLOADER dup_requests=%d by=%s paths=%s" % [dup_requests, dup_by, dup_paths])
	return n
