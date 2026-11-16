## AsaHome bridge protocol v1 (see docs/asahome/ASAHOME_API_CONTRACT.md).
## Pure functions only, so the headless test can exercise them without Android.
class_name BridgeProtocol
extends RefCounted

const VERSION := 1
const ENGINE_READY := "engine.ready"
const ENGINE_PONG := "engine.pong"
const ENGINE_ERROR := "engine.error"
const HOST_PING := "host.ping"
const HOST_HELLO := "host.hello"

static var _seq := 0

static func next_id() -> String:
	_seq += 1
	return "e-%d" % _seq

static func make(type: String, payload: Dictionary = {}, reply_to: String = "") -> Dictionary:
	var env := {"v": VERSION, "id": next_id(), "type": type, "payload": payload}
	if reply_to != "":
		env["replyTo"] = reply_to
	return env

static func encode(env: Dictionary) -> String:
	return JSON.stringify(env)

## Returns {"ok": true, "env": Dictionary} or {"ok": false, "error": String}.
static func decode(text: String) -> Dictionary:
	var json := JSON.new()
	if json.parse(text) != OK:
		return {"ok": false, "error": "not_an_object"}
	var parsed = json.data
	if typeof(parsed) != TYPE_DICTIONARY:
		return {"ok": false, "error": "not_an_object"}
	if not parsed.has("v") or int(parsed["v"]) != VERSION:
		return {"ok": false, "error": "unsupported_version"}
	if typeof(parsed.get("type")) != TYPE_STRING or typeof(parsed.get("id")) != TYPE_STRING:
		return {"ok": false, "error": "missing_fields"}
	if not parsed.has("payload"):
		parsed["payload"] = {}
	if typeof(parsed["payload"]) != TYPE_DICTIONARY:
		return {"ok": false, "error": "payload_not_object"}
	return {"ok": true, "env": parsed}
