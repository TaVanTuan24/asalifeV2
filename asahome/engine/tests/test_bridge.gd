## Run: godot --headless --path asahome/engine --script res://tests/test_bridge.gd
extends SceneTree

var failures := 0

func check(cond: bool, what: String) -> void:
	if cond:
		print("PASS ", what)
	else:
		failures += 1
		print("FAIL ", what)

func _initialize() -> void:
	var FakeTransport = load("res://tests/fake_transport.gd")
	var t = FakeTransport.new()
	var client := BridgeClient.new()
	client.attach(t)

	client.send(BridgeProtocol.make(BridgeProtocol.ENGINE_READY, {"engine": "godot"}))
	check(t.received.size() == 1, "engine.ready reaches transport")
	var ready := BridgeProtocol.decode(t.received[0])
	check(ready["ok"] and ready["env"]["type"] == "engine.ready" and int(ready["env"]["v"]) == 1, "engine.ready is a v1 envelope")

	t.push('{"v":1,"id":"h-1","type":"host.ping","payload":{"nonce":"abc","n":3}}')
	check(t.received.size() == 2, "host.ping produces one reply")
	var pong := BridgeProtocol.decode(t.received[1])
	check(pong["ok"] and pong["env"]["type"] == "engine.pong", "reply type engine.pong")
	check(pong["ok"] and pong["env"].get("replyTo") == "h-1", "reply correlates replyTo")
	check(pong["ok"] and pong["env"]["payload"].get("nonce") == "abc", "payload echoed")

	t.push('{"v":2,"id":"h-2","type":"host.ping","payload":{}}')
	var err := BridgeProtocol.decode(t.received[2])
	check(err["ok"] and err["env"]["type"] == "engine.error" and err["env"]["payload"]["code"] == "unsupported_version", "rejects protocol v2")

	t.push('not json')
	var err2 := BridgeProtocol.decode(t.received[3])
	check(err2["ok"] and err2["env"]["payload"]["code"] == "not_an_object", "rejects malformed json")

	t = null
	print("BRIDGE_TEST failures=%d" % failures)
	quit(1 if failures > 0 else 0)
