## vc19 entry time: atlases are decoded on first use, not inside load_manifest.
extends RefCounted

func run(t) -> void:
	var cat := AssetCatalog.new()
	t.check(cat.load_manifest(), "manifest loads")
	t.check(cat.atlases.is_empty() and cat.atlas_files.size() == 10, "no atlas decoded at load (10 known incl. bunk + footboard overlays) %d" % cat.atlases.size())
	t.check(cat.has_sprite("sofa_pink") and cat.atlases.is_empty(), "has_sprite answers from the manifest without decoding")
	var f := cat.frame("door_pastel_wood", "1")
	t.check(not f.is_empty() and f["texture"] is Texture2D and cat.atlases.keys() == ["fixtures_painted_a"], "first frame() decodes only its atlas %s" % str(cat.atlases.keys()))
	t.check(cat.frame("door_pastel_wood", "0")["texture"] == f["texture"], "second use reuses the decoded atlas")
	var eager := AssetCatalog.new()
	eager.lazy = false
	eager.load_manifest()
	t.check(eager.atlases.size() == 10, "lazy=false decodes all 10 (old behaviour)")
	var bad := AssetCatalog.new()
	bad.load_manifest()
	bad.atlas_files["fixtures_painted_a"] = "res://assets/atlases/does_not_exist.webp"
	t.check(bad.frame("door_pastel_wood", "0").is_empty() and not bad.has_sprite("door_pastel_wood"), "unreadable atlas -> empty frame, sprite falls back to placeholder")
