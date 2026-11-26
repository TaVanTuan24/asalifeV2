## Wave 2 (home review t282): the engine side of the Kotlin-owned life state (care, rotating
## tasks, weekly story, keepsakes, goals, memory book, and the mood / guests / HUD flags / photo
## index that used to live only in engine files). Kotlin is authoritative: every change is an
## `event.ui` (CARE, STORY_READ, LOCAL_SET, SHELF_SET, MEMORY_OPEN) and the answer is
## `life.update`. The old user:// files stay as an offline cache (desktop previews, no host).
class_name HomeLife
extends Node

signal changed(life: Dictionary)
signal result(r: Dictionary)

const LOCAL_COOLDOWN_S := 60.0     # offline previews only (no host): a short local cooldown

var main
var life := {}                     # last snapshot from Kotlin
var from_host := false
var sent: Array = []               # [action, payload] (tests)
var imported := 0                  # local entries pushed to Kotlin once (migration)
var _local_cool := {}              # offline: kind -> seconds left
var last_result := {}

func setup(p_main) -> void:
	main = p_main

func _process(delta: float) -> void:
	for k in _local_cool.keys():
		_local_cool[k] = maxf(0.0, float(_local_cool[k]) - delta)

func _send(action: String, payload: Dictionary) -> void:
	var p := payload.duplicate()
	p["action"] = action
	sent.append([action, p])
	if sent.size() > 100:
		sent = sent.slice(-100)
	if main != null and main.client != null:
		main.client.send(BridgeProtocol.make("event.ui", p))

# ---------------------------------------------------------------- incoming

## host.hello / scene.load / life.update carry `life`; caches follow it, local-only data is pushed once.
func apply(l: Dictionary) -> void:
	if l.is_empty():
		return
	var first := not from_host
	life = l
	from_host = true
	_sync_mood(first)
	_sync_guests(first)
	_sync_flags(first)
	if main != null and main.home_bgm != null:
		main.home_bgm.set_enabled(flag("bgm"))
	_sync_photos(first)
	changed.emit(life)

func on_update(p: Dictionary) -> void:
	last_result = p.get("result", {})
	apply(p.get("life", {}))
	result.emit(last_result)

func _sync_mood(push: bool) -> void:
	var comp = main.room_companion if main != null else null
	if comp == null:
		return
	var host: Dictionary = life.get("mood", {})
	var local: Dictionary = comp._moods()
	if push:
		for k in local:
			if not host.has(k):
				set_local("mood", str(k), str(local[k]))
				imported += 1
	var merged := local.duplicate()
	for k in host:
		merged[k] = host[k]
	comp._save_moods(merged)

func _sync_guests(push: bool) -> void:
	var g = main.room_guests if main != null else null
	if g == null:
		return
	var host: Dictionary = life.get("guests", {})
	if push:
		for k in g.seen:
			if not host.has(k):
				set_local("guests", str(k), "import")
				imported += 1
	var changed_any := false
	for k in host:
		if not g.seen.has(k):
			g.seen[k] = str(host[k])
			changed_any = true
	if changed_any:
		g.save_seen()

func _sync_flags(push: bool) -> void:
	var hud = main.room_hud if main != null else null
	if hud == null:
		return
	var host: Dictionary = life.get("flags", {})
	for k in host:
		hud.host_flags[k] = bool(host[k])
	if push:
		var cf := ConfigFile.new()
		if cf.load(RoomHud.FLAGS_PATH) == OK and cf.has_section("flags"):
			for k in cf.get_section_keys("flags"):
				if not host.has(k):
					set_local("flags", k, "true" if bool(cf.get_value("flags", k, false)) else "false")
					imported += 1

func _sync_photos(push: bool) -> void:
	if not push or main == null or main.photo_mode == null:
		return
	var ids := {}
	for ph in life.get("photos", []):
		ids[str(ph.get("id", ""))] = true
	for f in main.photo_mode.photos():
		if not ids.has(str(f)):
			set_local("photos", str(f), "%s||import" % HomeClock.date_string())
			imported += 1

# ---------------------------------------------------------------- outgoing

func set_local(section: String, key: String, value: String) -> void:
	_send("LOCAL_SET", {"section": section, "key": key, "value": value})

func flag(key: String) -> bool:
	return bool(life.get("flags", {}).get(key, false))

func _set_flag_local(key: String, on: bool) -> void:
	var f: Dictionary = life.get("flags", {}).duplicate()
	f[key] = on
	life["flags"] = f

## Wave 3: visit invites (Kotlin schedules or cancels the worker). Asks Android for the
## notification permission first when turning on.
func set_invites(on: bool) -> void:
	if on and OS.get_name() == "Android":
		OS.request_permission("android.permission.POST_NOTIFICATIONS")
	_set_flag_local("invites", on)
	_send("INVITES_SET", {"on": on})

## Wave 3: room music toggle (stored as a plain flag; default off).
func set_bgm(on: bool) -> void:
	_set_flag_local("bgm", on)
	set_local("flags", "bgm", "true" if on else "false")
	if main != null and main.home_bgm != null:
		main.home_bgm.set_enabled(on)

## Care menu choice. With a host Kotlin decides (cooldown, bond, task); offline it is local.
func care(kind: String) -> void:
	if from_host:
		_send("CARE", {"kind": kind, "raining": main != null and main.room_life != null and main.room_life.raining()})
		return
	var ok := float(_local_cool.get(kind, 0.0)) <= 0.0
	if ok:
		_local_cool[kind] = LOCAL_COOLDOWN_S
	last_result = {"accepted": ok, "care": kind, "reason": "" if ok else "cooldown", "justTasks": [], "justKeepsakes": [], "justGoals": [], "coins": 0}
	result.emit(last_result)

## Whitelisted in-room moment for today's tasks (Kotlin ignores anything else).
func event(ev: String) -> void:
	_send("LIFE_EVENT", {"event": ev})

func read_chapter() -> void:
	_send("STORY_READ", {})

func set_shelf(ids: Array) -> void:
	_send("SHELF_SET", {"ids": ids})

func open_memory(month: String) -> void:
	_send("MEMORY_OPEN", {"month": month})

# ---------------------------------------------------------------- reads

func care_rows() -> Array:
	var rows: Array = life.get("care", [])
	if not rows.is_empty():
		return rows
	return [{"id": "tea", "name": "Pha trà", "nameEn": "Make tea"}, {"id": "cook", "name": "Nấu ăn", "nameEn": "Cook"},
		{"id": "teddy", "name": "Ôm gấu", "nameEn": "Teddy hug"}, {"id": "read", "name": "Đọc sách", "nameEn": "Read"},
		{"id": "sit", "name": "Ngồi cùng", "nameEn": "Sit together"}]

func cooldown_left(kind: String) -> float:
	if not from_host:
		return float(_local_cool.get(kind, 0.0))
	for r in life.get("care", []):
		if str(r.get("id", "")) == kind:
			return float(r.get("cooldownLeftS", 0))
	return 0.0

func quest() -> Dictionary:
	return life.get("quest", {})

func keepsake_name(id: String, english := false) -> String:
	for k in life.get("keepsakes", []):
		if str(k.get("id", "")) == id:
			return str(k.get("nameEn" if english else "name", id))
	return id
