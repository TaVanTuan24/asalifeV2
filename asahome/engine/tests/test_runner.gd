## Headless test runner for the AsaHome engine.
## Run: godot --headless --path asahome/engine --script res://tests/test_runner.gd
## Optional: -- --suite=iso   (run one suite)
extends SceneTree

const SUITES := ["iso", "depth_sort", "scene_state", "scene_apply", "asa_spots", "asa_path", "asa_sprites", "asa_character", "grid_rules", "grid_parity", "editor_session", "editor_flow", "camera_fit", "room_hud", "asa_art", "screen_layout", "asa_sit", "asset_lazy", "asa_sleep_read", "asa_outfit", "room_shop", "asa_routine", "room_ambient", "asa_art_nits", "asa_work", "room_surround", "room_comfort", "asa_oneshot", "room_life", "p1_feel", "p1_companion", "p2_tea_voice", "p2_return", "p2_visitor", "p6_poses", "p6_cook", "p6_meal", "p7_outfits", "p8_life", "w1", "w2", "w3", "r2", "r3", "r4", "r5", "r6", "r7", "r8", "r9", "r10", "r11", "r12", "r13", "r14", "r15", "r16", "r17"]

var failures := 0
var passes := 0
var current := ""

func check(cond: bool, what: String) -> void:
	if cond:
		passes += 1
		print("PASS [%s] %s" % [current, what])
	else:
		failures += 1
		print("FAIL [%s] %s" % [current, what])

## Round M tech P1: every suite starts from a fresh install's hints file (none), its own path under
## user://test_flags/, never the shared user://asahome_vc22.cfg; suites that need the tour done say so.
const FLAGS_DIR := "user://test_flags"
func reset_flags(suite: String) -> void:
	DirAccess.make_dir_recursive_absolute(FLAGS_DIR)
	RoomHud.flags_path = "%s/%s.cfg" % [FLAGS_DIR, suite]
	if FileAccess.file_exists(RoomHud.flags_path):
		DirAccess.remove_absolute(RoomHud.flags_path)

## A returning player's hints file: the first-run tour is done (suites that check bubbles / bars
## that the tour holds back call this before they boot main).
func tour_done() -> void:
	var cf := ConfigFile.new()
	cf.load(RoomHud.flags_path)
	cf.set_value("tips", "done", true)
	cf.save(RoomHud.flags_path)

## Review round N tech P1 2: a per-suite watchdog (a hung await / a runtime error that stops the
## suite's coroutine) prints FAIL and quits 1.
const SUITE_TIMEOUT_S := 600.0
var _suite_serial := 0
func _watch(serial: int, s: String, limit: float) -> void:
	create_timer(limit, true, false, true).timeout.connect(func():
		if _suite_serial == serial:
			current = s
			check(false, "watchdog: suite %s did not finish in %d s" % [s, int(limit)])
			print("ENGINE_TEST passed=%d failures=%d" % [passes, failures])
			quit(1))

## Review round N tech P3 2: each suite starts without the previous suite's guests / album / mood /
## photos (user:// under the run's temp XDG_DATA_HOME).
const USER_DATA_FILES := ["user://guests.json", "user://mood.json"]
const USER_DATA_DIRS := ["user://album", "user://photos"]
var user_data_resets := 0
func reset_user_data(_suite: String) -> void:
	for f in USER_DATA_FILES:
		if FileAccess.file_exists(f):
			DirAccess.remove_absolute(f)
			user_data_resets += 1
	for d in USER_DATA_DIRS:
		var da := DirAccess.open(d)
		if da == null:
			continue
		for fn in da.get_files():
			da.remove(fn)
			user_data_resets += 1

func _initialize() -> void:
	_run.call_deferred()

## Review round O tech P3 3: per-suite floors (tests/suite_min_checks.json, ~90 % of the counts at
## round O); any suite not listed needs MIN_CHECKS_DEFAULT.
const MIN_CHECKS_DEFAULT := 3
func _min_checks() -> Dictionary:
	var p := "res://tests/suite_min_checks.json"
	var d = JSON.parse_string(FileAccess.get_file_as_string(p)) if FileAccess.file_exists(p) else null
	return d if d is Dictionary else {}

func _run() -> void:
	var only := PackedStringArray()   # review round J T1: --suite=r7,r8,r9 runs several
	var bad_suite_arg := ""
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--suite="):
			only = a.substr(8).split(",", false)
			if only.is_empty():
				bad_suite_arg = a   # review round O tech P3 2: "--suite=" names nothing
		elif a == "--suite" or a == "suite":
			bad_suite_arg = a      # ...and "--suite" without "="
	if bad_suite_arg != "":
		current = "runner"
		check(false, "bad suite argument '%s' (use --suite=<name>[,<name>...])" % bad_suite_arg)
		print("ENGINE_TEST passed=%d failures=%d" % [passes, failures])
		quit(2)
		return
	# review round O tech P3 1: the global RNG (randf / randi: room_juice particles, ...) is seeded
	# from ASAHOME_SEED like the guest RNG, and re-seeded per suite, so a suite's draws never depend
	# on which suites ran before it
	var base_seed := int(OS.get_environment("ASAHOME_SEED")) if OS.get_environment("ASAHOME_SEED").is_valid_int() else 1313
	var mins := _min_checks()
	print("ENGINE_TEXLOADER threaded=%s" % str(TexLoader.threaded()))
	# review round N tech P1 3: an unknown suite name is a failure (not a silent green run)
	for o in only:
		if not SUITES.has(o):
			current = o
			check(false, "unknown suite '%s'" % o)
	var limit := float(OS.get_environment("ASAHOME_SUITE_TIMEOUT_S")) if OS.get_environment("ASAHOME_SUITE_TIMEOUT_S") != "" else SUITE_TIMEOUT_S
	for s in SUITES:
		if not only.is_empty() and not only.has(s):
			continue
		current = s
		reset_flags(s)
		reset_user_data(s)
		# review round N tech P1 2: a suite that does not parse / load is a failure, never a hang
		var path := "res://tests/test_%s.gd" % s
		var scr = load(path) if ResourceLoader.exists(path) else null
		if scr == null or not (scr is GDScript) or not (scr as GDScript).can_instantiate():
			check(false, "suite %s failed to load (parse error?) %s" % [s, path])
			continue
		var suite = (scr as GDScript).new()
		if suite == null or not suite.has_method("run"):
			check(false, "suite %s has no run()" % s)
			continue
		_suite_serial += 1
		_watch(_suite_serial, s, limit)
		seed(base_seed + s.hash())
		var n0 := passes + failures
		await suite.run(self)
		_suite_serial += 1
		# review round O tech P3 3: a suite that ran fewer checks than its floor is a failure (a
		# check skipped by an early return / a missing node no longer passes silently)
		var ran := passes + failures - n0
		var need := int(mins.get(s, MIN_CHECKS_DEFAULT))
		print("ENGINE_SUITE %s checks=%d min=%d" % [s, ran, need])
		if ran < need:
			current = s
			check(false, "suite %s ran %d checks, fewer than its minimum %d (tests/suite_min_checks.json)" % [s, ran, need])
	# review round N tech P1 3: nothing passed is not green
	if passes == 0:
		current = "runner"
		check(false, "no checks passed (passed == 0)")
	print("ENGINE_TEST passed=%d failures=%d" % [passes, failures])
	GuestSheets.drain_all()   # round H: never quit with unfetched threaded loads
	print("ENGINE_TEXLOADER drained=%d" % TexLoader.drain_all())   # round N tech P1 1: every other one too
	# review round Q TECH P3: a leftover duplicate threaded request is a failure (the puppy dups are fixed)
	print("ENGINE_TEXLOADER dup_requests=%d" % TexLoader.dup_requests)
	if TexLoader.dup_requests != 0:
		current = "runner"
		check(false, "dup_requests=%d (must be 0)" % TexLoader.dup_requests)
	# round I TECH 2: nodes left outside the tree are leaks (they become ObjectDB leaks at exit)
	for c in root.get_children():
		c.queue_free()
	await process_frame
	await process_frame
	var orphans := int(Performance.get_monitor(Performance.OBJECT_ORPHAN_NODE_COUNT))
	print("ENGINE_ORPHANS %d" % orphans)
	if orphans > 0 and OS.get_cmdline_user_args().has("--orphans"):
		Node.print_orphan_nodes()
	# a click / pop still in the audio mixer holds its AudioStreamPlaybackWAV: let the mixer drop it
	AudioServer.set_bus_mute(0, true)
	await create_timer(0.3).timeout
	quit(1 if failures > 0 else 0)
