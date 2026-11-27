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
## Review r2: actions that change coins / progress carry an operation id. If the host does not
## answer in time the same message (same op) is sent again; Kotlin replays its stored answer, so a
## retry never pays twice. While waiting, the HUD shows "Đang kết nối lại…".
const OP_ACTIONS := ["CARE", "STORY_READ", "GUEST_PET", "GUEST_GIFT_OPEN", "LIFE_EVENT", "SHELF_SET", "MEMORY_OPEN", "INVITES_SET"]
## Review r4: LOCAL_SET carries an op id for the photo index (set_local photos); other sections are
## plain overwrites and stay op-less.
const OP_LOCAL_SECTIONS := ["photos", "storyChoice"]   # round F: the story choice is acked too
const OP_TIMEOUT_S := 4.0
## Review r3: the wait doubles per try (4 s, 8 s, 16 s = 28 s in all), in step with the engine
## process's rebind backoff (0.5 s doubling, capped at 30 s), so a slow rebind is not given up on.
const OP_TRIES := 4
const OP_TIMEOUT_MAX_S := 16.0
signal reconnecting_changed(on: bool)
signal op_failed(action: String)
## Review r3: Kotlin answered but could not save (reason "io"): not a disconnect.
signal host_error(action: String)
signal storage_warning
var storage_warned := false
var pending_ops := {}              # op -> {"payload", "t", "tries"}
var resends := 0
var reconnecting := false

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
	tick_ops(delta)
	tick_life_resync(delta)

func _send(action: String, payload: Dictionary) -> void:
	var p := payload.duplicate()
	p["action"] = action
	var with_op: bool = action in OP_ACTIONS or (action == "LOCAL_SET" and str(p.get("section", "")) in OP_LOCAL_SECTIONS)
	if with_op and from_host and not p.has("op"):
		p["op"] = main.uuid_v4() if main != null and main.has_method("uuid_v4") else str(Time.get_ticks_usec())
		pending_ops[p["op"]] = {"payload": p, "t": 0.0, "tries": 1}
	sent.append([action, p])
	if sent.size() > 100:
		sent = sent.slice(-100)
	if main != null and main.client != null:
		main.client.send(BridgeProtocol.make("event.ui", p))

## Resend overdue operations with the same op id; give up kindly after OP_TRIES.
func tick_ops(delta: float) -> void:
	if pending_ops.is_empty():
		_set_reconnecting(false)
		return
	if main != null and "paused" in main and main.paused:
		return
	var waiting := false
	for op in pending_ops.keys():
		var e: Dictionary = pending_ops[op]
		e["t"] = float(e["t"]) + delta
		if float(e["t"]) < op_timeout(int(e["tries"])):
			continue
		waiting = true
		if int(e["tries"]) >= OP_TRIES:
			pending_ops.erase(op)
			op_failed.emit(str((e["payload"] as Dictionary).get("action", "")))
			continue
		e["tries"] = int(e["tries"]) + 1
		e["t"] = 0.0
		resends += 1
		var p: Dictionary = e["payload"]
		sent.append([str(p.get("action", "")), p])
		if main != null and main.client != null:
			main.client.send(BridgeProtocol.make("event.ui", p))
	_set_reconnecting(waiting and not pending_ops.is_empty())

## Review r3: wait before resend number [tries] (1-based): 4 s, 8 s, 16 s.
static func op_timeout(tries: int) -> float:
	return minf(OP_TIMEOUT_S * pow(2.0, float(maxi(0, tries - 1))), OP_TIMEOUT_MAX_S)

func _set_reconnecting(on: bool) -> void:
	if on == reconnecting:
		return
	reconnecting = on
	reconnecting_changed.emit(on)

## Shop purchases (operationId) use the same wait / resend; Kotlin answers AlreadyPurchased.
func track_op(op: String, payload: Dictionary) -> void:
	if op != "" and from_host:
		pending_ops[op] = {"payload": payload, "t": 0.0, "tries": 1}

func ack_op(op: String) -> void:
	if pending_ops.has(op):
		pending_ops.erase(op)
		if pending_ops.is_empty():
			_set_reconnecting(false)

## The host came back (host.reconnected): send everything still waiting right away.
func resend_pending() -> void:
	for op in pending_ops.keys():
		pending_ops[op]["t"] = op_timeout(int(pending_ops[op]["tries"]))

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
	_sync_weather()
	# review r3 UX: the save-file warning is a one-time toast per session, not a settings line
	if storage_blocked() and not storage_warned:
		storage_warned = true
		storage_warning.emit()
	changed.emit(life)

## Review r4: Kotlin's weather for today and its guest rules (one source for both sides).
func _sync_weather() -> void:
	if main == null:
		return
	var w := str(life.get("weather", ""))
	if main.room_guests != null:
		if w in ["rain", "clear"]:
			main.room_guests.weather = w
		main.room_guests.set_rules(life.get("guestRules", {}))
	if w in ["rain", "clear"] and main.room_surround != null and main.room_surround.garden != null and str(main.room_surround.garden.weather) != w:
		main.room_surround.set_weather(w)

func souvenirs() -> Array:
	return life.get("souvenirs", [])

func season_pools() -> Array:
	return life.get("seasonPools", [])

## Round F TECH 3: life revisions. scene.load / scene.life carry the full life + lifeRev;
## life.update carries {rev, base, delta, removed}, applied only on top of our rev, else we ask
## for a resync. Round G TECH 3: that resync is life-only ({reason: life_rev, lifeOnly: true}),
## coalesced (one in flight); the host answers with scene.life only, never a scene.load + rebuild.
var life_rev := -1
var delta_applied := 0
var delta_gaps := 0
var life_resync_inflight := false
var life_resyncs_sent := 0
## Round H TECH 1: when the life-only resync went out and how long to wait for its scene.life.
## No answer in LIFE_RESYNC_TIMEOUT_S (lost, or the host restarted): the flag clears and it is
## asked again, the wait doubling up to LIFE_RESYNC_MAX_S. host.reconnected re-asks at once.
const LIFE_RESYNC_TIMEOUT_S := 3.0
const LIFE_RESYNC_MAX_S := 24.0
var life_resync_at := -1.0          # seconds (life clock) when the in-flight resync was sent
var life_resync_wait := LIFE_RESYNC_TIMEOUT_S
var life_resync_retries := 0
var life_resync_errors := 0
var life_resync_id := ""            # review round J T4: id of the life-only resync in flight
var life_errors_ignored := 0
var life_too_big_updates := 0
## Round I TECH 4: the wait after an engine.error was already doubled by on_life_error; the timer
## that ends it must not double it a second time (one doubling per attempt).
var _wait_from_error := false
var _life_clock := 0.0
var life_behind := false            # a gap is known and not yet healed by a full life
func apply_full(l: Dictionary, rev) -> void:
	if rev != null:
		life_rev = int(rev)
	_life_healed()
	apply(l)

func _life_healed() -> void:
	life_resync_inflight = false
	life_resync_at = -1.0
	life_resync_wait = LIFE_RESYNC_TIMEOUT_S
	_wait_from_error = false
	life_behind = false

func _ask_life_resync() -> void:
	life_behind = true
	if life_resync_inflight:
		return
	life_resync_inflight = true
	life_resync_at = _life_clock
	life_resyncs_sent += 1
	if main != null and main.get("client") != null:
		var env := BridgeProtocol.make("request.resync", {"reason": "life_rev", "lifeOnly": true, "hello": true})
		life_resync_id = str(env.get("id", ""))
		main.client.send(env)

## Called every frame (and by tests with a fake delta): times out a lost life-only resync.
func tick_life_resync(delta: float) -> void:
	_life_clock += delta
	if not life_resync_inflight or life_resync_at < 0.0:
		return
	if _life_clock - life_resync_at >= life_resync_wait:
		life_resync_inflight = false
		life_resync_retries += 1
		if _wait_from_error:
			_wait_from_error = false   # round I TECH 4: already doubled by on_life_error
		else:
			life_resync_wait = minf(life_resync_wait * 2.0, LIFE_RESYNC_MAX_S)
		_ask_life_resync()

## host.reconnected: a resync in flight went to the old host. main sends a full resync now (its
## scene.load carries the life); restart the timer on it, so a lost answer is retried life-only.
func on_host_reconnected() -> void:
	if life_resync_inflight or life_behind:
		life_resync_inflight = true
		life_resync_at = _life_clock
		life_resync_wait = LIFE_RESYNC_TIMEOUT_S

## engine.error life_unavailable / life_io / life_too_big: the host has no life to send; stop waiting, retry on the backoff.
func on_life_error(reply_to: String = "") -> void:
	# review round J T4: only an answer to OUR life-only resync moves the backoff (a stray or old
	# error, e.g. to a full resync, is ignored, so too-big cannot loop the timer)
	if reply_to != "" and reply_to != life_resync_id:
		life_errors_ignored += 1
		return
	life_resync_errors += 1
	# the answer came (an error): the timer restarts with a doubled wait, then it asks again
	life_resync_inflight = true
	life_resync_at = _life_clock
	life_resync_wait = minf(life_resync_wait * 2.0, LIFE_RESYNC_MAX_S)
	_wait_from_error = true

## The life a life.update leads to ({} when it does not fit our revision).
func _life_from(p: Dictionary) -> Dictionary:
	if p.has("life"):
		if p.has("lifeRev"):
			life_rev = int(p["lifeRev"])
		_life_healed()
		return p["life"]
	if not p.has("delta"):
		# review round J T2: an over-cap life.update carries its result only (error life_too_big):
		# our base is gone on the host, so ask for a (trimmed) life-only resync
		if str(p.get("error", "")) == "life_too_big":
			life_too_big_updates += 1
			_ask_life_resync()
		return {}
	if int(p.get("base", -2)) != life_rev or life.is_empty():
		delta_gaps += 1
		_ask_life_resync()
		return {}
	var merged := life.duplicate()
	for k in p.get("removed", []):
		merged.erase(str(k))
	var d: Dictionary = p["delta"]
	for k in d:
		merged[k] = d[k]
	life_rev = int(p.get("rev", life_rev + 1))
	delta_applied += 1
	return merged

func on_update(p: Dictionary) -> void:
	p = p.duplicate()
	p["life"] = _life_from(p)
	var op := str(p.get("op", ""))
	if op != "" and pending_ops.has(op):
		pending_ops.erase(op)
		if pending_ops.is_empty():
			_set_reconnecting(false)
	elif op != "":
		# a late duplicate answer to an op we already handled: refresh state, no second effect
		apply(p.get("life", {}))
		return
	last_result = p.get("result", {})
	apply(p.get("life", {}))
	if str(last_result.get("reason", "")) == "io":
		host_error.emit(str(last_result.get("care", "")))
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
	if push and comp.has_legacy_moods():
		comp.drop_legacy_moods()   # review r2: imported once, the old engine file goes away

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
	g.take_host(host)
	if push and g.has_legacy():
		g.drop_legacy()   # review r2: imported once, the old engine file goes away

func _sync_flags(push: bool) -> void:
	var hud = main.room_hud if main != null else null
	if hud == null:
		return
	var host: Dictionary = life.get("flags", {})
	for k in host:
		hud.host_flags[k] = bool(host[k])
	if push:
		var cf := ConfigFile.new()
		if cf.load(RoomHud.flags_path) == OK and cf.has_section("flags"):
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

## Wave 3: visit invites (Kotlin schedules or cancels the worker). Review r4: the engine activity
## holds this message, asks Android 13+ for POST_NOTIFICATIONS and forwards it after the answer,
## so the host sees the real permission (the engine no longer asks on its own: one prompt).
func set_invites(on: bool) -> void:
	_set_flag_local("invites", on)
	_send("INVITES_SET", {"on": on})

## Wave 3: room music toggle (stored as a plain flag; default off).
func set_bgm(on: bool) -> void:
	_set_flag_local("bgm", on)
	set_local("flags", "bgm", "true" if on else "false")
	if main != null and main.home_bgm != null:
		main.home_bgm.set_enabled(on)

## Review r3: Kotlin could not read its file and is not saving for now (shown as a soft note).
func storage_blocked() -> bool:
	return str(life.get("storage", "ok")) == "blocked"

## Review r3: open this app's notification settings (Android) when invites are blocked.
func open_notification_settings() -> void:
	_send("OPEN_NOTIFICATION_SETTINGS", {})

## Review r2: false when the phone blocks notifications (Kotlin says so in life.notifyAllowed).
func notify_allowed() -> bool:
	return bool(life.get("notifyAllowed", true))

## Review r2: tap to pet a guest (the guest task counts only here), the sparkle gift a guest
## left on the rug, and "Lúc bạn vắng…" seen.
func pet_guest(kind: String) -> void:
	_send("GUEST_PET", {"kind": kind})

func open_guest_gift(kind: String, milestone: int) -> void:
	_send("GUEST_GIFT_OPEN", {"kind": kind, "milestone": milestone})

func away_seen() -> void:
	_send("AWAY_SEEN", {})

func gifts() -> Array:
	return life.get("gifts", [])

func away() -> Array:
	return life.get("away", [])

func proposals_left() -> int:
	return int(life.get("proposalsLeft", 0)) if from_host else 2

## Care menu choice. With a host Kotlin decides (cooldown, bond, task); offline it is local.
## `proposed`: Asa suggested it herself (accepting skips the cooldown, twice a day).
## Review r3: [quality] (perfect | ok) and [choice] (the picked book) come from the micro-moment,
## which now plays before this request, so Kotlin's roll can use them.
func care(kind: String, proposed := false, quality := "", choice := "") -> void:
	if from_host:
		var p := {"kind": kind, "raining": main != null and main.room_life != null and main.room_life.raining()}
		if proposed:
			p["proposed"] = true
		if quality != "":
			p["quality"] = quality
		if choice != "":
			p["choice"] = choice
		_send("CARE", p)
		return
	if proposed:
		_local_cool[kind] = 0.0
	var ok := float(_local_cool.get(kind, 0.0)) <= 0.0
	if ok:
		_local_cool[kind] = LOCAL_COOLDOWN_S
	last_result = {"accepted": ok, "care": kind, "reason": "" if ok else "cooldown", "justTasks": [], "justKeepsakes": [], "justGoals": [], "coins": 0, "moment": "normal" if ok else ""}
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
