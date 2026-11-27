## Wave 1: one time source. Kotlin sends its clock (host.hello / scene.load / SET_OUTFIT:
## nowEpochMs + utcOffsetMinutes, in the user's zone); every engine date or time reads this,
## so the day, the window sky and the garden weather all agree with AsaLife. Without a host
## (desktop previews, headless tests) it falls back to the system clock.
class_name HomeClock
extends RefCounted

static var _host_ms := -1.0
static var _host_ticks := 0
static var _offset_min := 0

static func set_from_host(p: Dictionary) -> bool:
	if not p.has("nowEpochMs"):
		return false
	_host_ms = float(p["nowEpochMs"])
	_host_ticks = Time.get_ticks_msec()
	_offset_min = int(p.get("utcOffsetMinutes", 0))
	return true

static func reset() -> void:
	_host_ms = -1.0

static func from_host() -> bool:
	return _host_ms >= 0.0

## Round E: epoch milliseconds (UTC), the host clock when there is one.
static func epoch_ms() -> int:
	if _host_ms >= 0.0:
		return int(_host_ms + float(Time.get_ticks_msec() - _host_ticks))
	return int(Time.get_unix_time_from_system() * 1000.0)

## Local (user zone) unix seconds.
static func local_unix() -> float:
	if _host_ms >= 0.0:
		return (_host_ms + float(Time.get_ticks_msec() - _host_ticks)) / 1000.0 + _offset_min * 60.0
	var tz: Dictionary = Time.get_time_zone_from_system()
	return Time.get_unix_time_from_system() + float(tz.get("bias", 0)) * 60.0

static func date_string() -> String:
	if _host_ms < 0.0:
		return Time.get_date_string_from_system()
	return Time.get_date_string_from_unix_time(int(local_unix()))

static func date_dict() -> Dictionary:
	if _host_ms < 0.0:
		return Time.get_date_dict_from_system()
	return Time.get_date_dict_from_unix_time(int(local_unix()))

static func time_dict() -> Dictionary:
	if _host_ms < 0.0:
		return Time.get_time_dict_from_system()
	return Time.get_time_dict_from_unix_time(int(local_unix()))

static func datetime_string() -> String:
	if _host_ms < 0.0:
		return Time.get_datetime_string_from_system()
	return Time.get_datetime_string_from_unix_time(int(local_unix()))
