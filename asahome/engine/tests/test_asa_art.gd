## Approved Asa art (t262, assets/asa/asa_sheets.json from asahome/assets/asa): 4 facings, own strip each
## (no mirroring), walk timing matches AsaCharacter.SPEED, sit, read and sleep have their own strips (vc19, approved 2026-11-17).
extends RefCounted

func run(t) -> void:
	var ss := AsaSpriteSet.load_descriptor()
	if not FileAccess.file_exists(AsaSpriteSet.DEFAULT_PATH):
		t.check(false, "res://assets/asa/asa_sheets.json missing (run scripts/asahome-export-engine.sh first)")
		return
	t.check(ss.ok, "descriptor loads: %s" % ss.error)
	var files := {}
	for f in ["E", "S", "W", "N"]:
		var idle := ss.clip("default", "idle", f)
		var walk := ss.clip("default", "walk", f)
		t.check(not idle.is_empty() and idle["frames"] == 6 and idle["texture"].get_width() == 6 * 144, "idle_%s: 6 frames x 144" % f)
		t.check(not walk.is_empty() and walk["frames"] == 8 and walk["texture"].get_width() == 8 * 144, "walk_%s: 8 frames x 144" % f)
		t.check(absf(AsaCharacter.SPEED / float(walk["fps"]) - 0.12) < 1e-6, "walk_%s: %.2f tile/frame at %.1f tiles/s, %s fps" % [f, AsaCharacter.SPEED / float(walk["fps"]), AsaCharacter.SPEED, walk["fps"]])
		files[idle["texture"]] = true
		files[walk["texture"]] = true
		var sit := ss.clip("default", "sit", f)
		t.check(not sit.is_empty() and sit["state"] == "sit" and sit["frames"] == 4 and sit["fps"] == 4.0 and sit["texture"].get_width() == 4 * 144, "sit_%s: 4 frames x 144 @ 4 fps (approved t264)" % f)
		t.check(sit.get("sortBias") == (1 if f in ["E", "S"] else -1), "sit_%s sortBias %s" % [f, str(sit.get("sortBias"))])
		files[sit["texture"]] = true
		var rd := ss.clip("default", "read", f)
		t.check(not rd.is_empty() and rd["state"] == "read" and rd["frames"] == 8 and rd["fps"] == 4.0 and rd["texture"].get_width() == 8 * 144 and not rd.has("sortBias"), "read_%s: 8 frames x 144 @ 4 fps, no sortBias (feet box)" % f)
		var sl := ss.clip("default", "sleep", f)
		t.check(not sl.is_empty() and sl["state"] == "sleep" and sl["frames"] == 4 and sl["fps"] == 2.0 and sl["texture"].get_width() == 4 * 144 and sl.get("sortBias") == 1, "sleep_%s: 4 frames x 144 @ 2 fps, sortBias +1" % f)
		files[rd["texture"]] = true
		files[sl["texture"]] = true
		t.check(ss.clip("office", "walk", f) == walk, "office outfit (no art yet) falls back to default walk_%s" % f)
	t.check(files.size() == 20, "20 distinct default strips (idle/walk/sit/read/sleep per facing, no mirroring); pajama: test_asa_outfit")
	t.check(ss.foot == Vector2(72, 128) and ss.cell == Vector2i(144, 144), "cell 144, foot anchor (72,128)")
