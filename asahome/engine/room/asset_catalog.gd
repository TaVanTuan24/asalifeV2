## Reads Agent 02's asset manifest (res://assets/manifest.json) and resolves sprite frames
## to atlas regions. Missing manifest/atlas -> has_sprite() false -> placeholders.
class_name AssetCatalog
extends RefCounted

const DEFAULT_PATH := "res://assets/manifest.json"

var ok := false
var manifest := {}
var atlases := {}     # key -> Texture2D, filled lazily on first use (vc19: entry time)
var atlas_files := {} # key -> path of every atlas the manifest lists
var lazy := true      # false = decode every atlas inside load_manifest (old behaviour, tests)
var sprites := {}
var furniture := {}   # id -> manifest furniture entry (incl. fixtures)
var base_dir := "res://assets"

func load_manifest(path: String = DEFAULT_PATH) -> bool:
	ok = false
	if not FileAccess.file_exists(path):
		return false
	var text := FileAccess.get_file_as_string(path)
	var data = JSON.parse_string(text)
	if typeof(data) != TYPE_DICTIONARY:
		push_warning("AsaHome: manifest is not an object: %s" % path)
		return false
	manifest = data
	base_dir = path.get_base_dir()
	sprites = data.get("sprites", {})
	for list_key in ["furniture", "fixtures"]:
		for f in data.get(list_key, []):
			if typeof(f) == TYPE_DICTIONARY and f.has("id"):
				furniture[f["id"]] = f
	atlases = {}
	atlas_files = {}
	for a in data.get("atlases", []):
		var file := base_dir.path_join(str(a.get("file", "")))
		if ResourceLoader.exists(file) or FileAccess.file_exists(file):
			atlas_files[str(a["key"])] = file
		else:
			push_warning("AsaHome: atlas missing %s" % file)
	ok = true
	if not lazy:
		for k in atlas_files:
			atlas(k)
	return true

## Atlas texture by key, decoded on first use: the entry only pays for the atlases its room
## shows (the starter room touches 3 of 8). Null if the file is missing or unreadable.
## Round I TECH 3: a dropped catalog forgets its atlases in the ledger.
func _notification(what: int) -> void:
	if what == NOTIFICATION_PREDELETE:   # inline: no method calls on a RefCounted being freed
		for key in atlases.keys():
			TextureLedger.forget(str(atlas_files.get(key, "")))

func release_atlases() -> void:
	for key in atlases.keys():
		TextureLedger.forget(str(atlas_files.get(key, "")))
	atlases.clear()

func atlas(key: String) -> Texture2D:
	if atlases.has(key):
		return atlases[key]
	var file: String = atlas_files.get(key, "")
	if file == "":
		return null
	var tex: Texture2D = null
	if ResourceLoader.exists(file):
		tex = load(file)
	elif FileAccess.file_exists(file):
		var img := Image.load_from_file(file)
		if img != null:
			tex = ImageTexture.create_from_image(img)
	if tex == null:
		push_warning("AsaHome: atlas unreadable %s" % file)
		atlas_files.erase(key)
		return null
	atlases[key] = tex
	TextureLedger.note("atlas", file, tex)   # round H TECH 3
	return tex

func has_sprite(key: String) -> bool:
	return ok and sprites.has(key) and atlas_files.has(str(sprites[key].get("atlas", "")))

## Returns {} if unavailable, else {texture, region:Rect2, anchor:Vector2}.
func frame(key: String, frame_key: String) -> Dictionary:
	if not has_sprite(key):
		return {}
	var s: Dictionary = sprites[key]
	var frames: Dictionary = s.get("frames", {})
	var fk := frame_key
	if not frames.has(fk):
		if frames.has("0"):
			fk = "0"
		else:
			return {}
	var r: Array = frames[fk]
	var anchors: Dictionary = s.get("anchors", {})
	var an = anchors.get(fk, s.get("anchor", [0, 0]))
	var tex := atlas(str(s["atlas"]))
	if tex == null:
		return {}
	return {
		"texture": tex,
		"region": Rect2(float(r[0]), float(r[1]), float(r[2]), float(r[3])),
		"anchor": Vector2(float(an[0]), float(an[1])),
	}

func furniture_meta(id: String) -> Dictionary:
	return furniture.get(id, {})
