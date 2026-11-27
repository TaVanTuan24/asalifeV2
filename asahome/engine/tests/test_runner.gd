## Headless test runner for the AsaHome engine.
## Run: godot --headless --path asahome/engine --script res://tests/test_runner.gd
## Optional: -- --suite=iso   (run one suite)
extends SceneTree

const SUITES := ["iso", "depth_sort", "scene_state", "scene_apply", "asa_spots", "asa_path", "asa_sprites", "asa_character", "grid_rules", "grid_parity", "editor_session", "editor_flow", "camera_fit", "room_hud", "asa_art", "screen_layout", "asa_sit", "asset_lazy", "asa_sleep_read", "asa_outfit", "room_shop", "asa_routine", "room_ambient", "asa_art_nits", "asa_work", "room_surround", "room_comfort", "asa_oneshot", "room_life", "p1_feel", "p1_companion", "p2_tea_voice", "p2_return", "p2_visitor", "p6_poses", "p6_cook", "p6_meal", "p7_outfits", "p8_life", "w1", "w2", "w3", "r2", "r3", "r4", "r5", "r6", "r7", "r8", "r9", "r10", "r11", "r12", "r13", "r14"]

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

func _initialize() -> void:
	_run.call_deferred()

func _run() -> void:
	var only := PackedStringArray()   # review round J T1: --suite=r7,r8,r9 runs several
	for a in OS.get_cmdline_user_args():
		if a.begins_with("--suite="):
			only = a.substr(8).split(",", false)
	print("ENGINE_TEXLOADER threaded=%s" % str(TexLoader.threaded()))
	for s in SUITES:
		if not only.is_empty() and not only.has(s):
			continue
		current = s
		reset_flags(s)
		var suite = load("res://tests/test_%s.gd" % s).new()
		await suite.run(self)
	print("ENGINE_TEST passed=%d failures=%d" % [passes, failures])
	GuestSheets.drain_all()   # round H: never quit with unfetched threaded loads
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
