## Reads Agent 02's asset manifest (res://assets/manifest.json) and resolves sprite frames
## to atlas regions. Missing manifest/atlas -> has_sprite() false -> placeholders.
class_name AssetCatalog
extends RefCounted

const DEFAULT_PATH := "res://assets/manifest.json"

var ok := false
var manifest := {}
var atlases := {}     # key -> Texture2D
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
	for a in data.get("atlases", []):
		var file := base_dir.path_join(str(a.get("file", "")))
		var tex: Texture2D = null
		if ResourceLoader.exists(file):
			tex = load(file)
		elif FileAccess.file_exists(file):
			var img := Image.load_from_file(file)
			if img != null:
				tex = ImageTexture.create_from_image(img)
		if tex != null:
			atlases[a["key"]] = tex
		else:
			push_warning("AsaHome: atlas missing %s" % file)
	ok = true
	return true

func has_sprite(key: String) -> bool:
	return ok and sprites.has(key) and atlases.has(sprites[key].get("atlas", ""))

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
	return {
		"texture": atlases[s["atlas"]],
		"region": Rect2(float(r[0]), float(r[1]), float(r[2]), float(r[3])),
		"anchor": Vector2(float(an[0]), float(an[1])),
	}

func furniture_meta(id: String) -> Dictionary:
	return furniture.get(id, {})
