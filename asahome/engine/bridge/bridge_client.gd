## Engine side of the bridge. The transport is the Android plugin singleton
## "AsaHomeBridge" (signal host_message(String), method sendToHost(String)),
## or any object with the same shape in tests.
class_name BridgeClient
extends RefCounted

signal message(env: Dictionary)

const SINGLETON := "AsaHomeBridge"

var transport: Object = null
var sent: Array[String] = []
const SENT_KEEP := 200            # wave 1: the debug/test log of sent envelopes is capped
var sent_total := 0

func attach(t: Object) -> void:
	detach()
	transport = t
	if t != null and t.has_signal("host_message"):
		t.connect("host_message", _on_host_message)

func detach() -> void:
	if transport != null and is_instance_valid(transport) and transport.has_signal("host_message"):
		if transport.is_connected("host_message", _on_host_message):
			transport.disconnect("host_message", _on_host_message)
	transport = null

func attach_platform() -> bool:
	if Engine.has_singleton(SINGLETON):
		attach(Engine.get_singleton(SINGLETON))
		return true
	return false

func send(env: Dictionary) -> void:
	var text := BridgeProtocol.encode(env)
	sent.append(text)
	sent_total += 1
	if sent.size() > SENT_KEEP:
		sent = sent.slice(sent.size() - SENT_KEEP)
	if transport != null:
		transport.call("sendToHost", text)
	else:
		print("ASAHOME_BRIDGE_OUT ", text)

func _on_host_message(text: String) -> void:
	var res := BridgeProtocol.decode(text)
	if not res["ok"]:
		send(BridgeProtocol.make(BridgeProtocol.ENGINE_ERROR, {"code": res["error"]}))
		return
	var env: Dictionary = res["env"]
	if env["type"] == BridgeProtocol.HOST_PING:
		send(BridgeProtocol.make(BridgeProtocol.ENGINE_PONG, env["payload"], env["id"]))
	message.emit(env)
