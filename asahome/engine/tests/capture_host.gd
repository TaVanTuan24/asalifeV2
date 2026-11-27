## Round G evidence: the capture harness used to run with no host at all, so every LOCAL_SET /
## CARE / PET op (sent with an op id because Kotlin is authoritative) waited for an answer that
## never came: after 4 s the status chip said "Đang kết nối lại…" and after the third resend
## (4 + 8 + 16 s) HomeLife gave up with the "Mất kết nối với ứng dụng" toast. This stand-in host
## acknowledges each op the way AsaHomeHostSession does (life.update {op, result.accepted}) and
## answers pings, so captures show what a phone shows.
extends RefCounted

signal host_message(text: String)

var received: Array[String] = []
var acked := 0
var _seq := 0

func sendToHost(text: String) -> void:
	received.append(text)
	var m = JSON.parse_string(text)
	if typeof(m) != TYPE_DICTIONARY:
		return
	var p: Dictionary = m.get("payload", {}) if typeof(m.get("payload", {})) == TYPE_DICTIONARY else {}
	var op := str(p.get("op", ""))
	if str(m.get("type", "")) == "event.ui" and op != "":
		acked += 1
		_reply.call_deferred("life.update", {"op": op, "result": {"accepted": true}}, str(m.get("id", "")))
	elif str(m.get("type", "")) == "event.ui" and str(p.get("action", "")) == "EXIT":
		_reply.call_deferred("host.exit_ok", {"ok": true}, str(m.get("id", "")))

func outboxSize() -> int:
	return 0

func _reply(type: String, payload: Dictionary, reply_to: String) -> void:
	_seq += 1
	host_message.emit(JSON.stringify({"v": 1, "id": "cap-%d" % _seq, "type": type, "replyTo": reply_to, "payload": payload}))
