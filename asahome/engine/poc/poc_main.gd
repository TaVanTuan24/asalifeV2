## Wave 0 PoC scene: draws a small isometric floor and round-trips bridge messages.
extends Node2D

var client := BridgeClient.new()
@onready var label: Label = $Label
var frames := 0
var elapsed := 0.0
var fps_text := ""

func _ready() -> void:
	client.message.connect(_on_message)
	var on_android := client.attach_platform()
	client.send(BridgeProtocol.make(BridgeProtocol.ENGINE_READY, {
		"engine": "godot",
		"engineVersion": Engine.get_version_info()["string"],
		"platformBridge": on_android,
	}))
	_log("engine.ready sent (bridge=%s)" % str(on_android))

func _on_message(env: Dictionary) -> void:
	_log("host -> %s %s" % [env["type"], JSON.stringify(env["payload"])])

func _process(delta: float) -> void:
	frames += 1
	elapsed += delta
	if elapsed >= 1.0:
		fps_text = "FPS %d" % frames
		frames = 0
		elapsed = 0.0
		label.text = fps_text + "\n" + label.text.get_slice("\n", 1) + "\n" + "\n".join(label.text.split("\n").slice(2))
	queue_redraw()

func _draw() -> void:
	var tile := Vector2(64, 32)
	var origin := Vector2(360, 420)
	for gy in range(8):
		for gx in range(8):
			var c := origin + Vector2((gx - gy) * tile.x / 2, (gx + gy) * tile.y / 2)
			var pts := PackedVector2Array([c, c + Vector2(tile.x / 2, tile.y / 2), c + Vector2(0, tile.y), c - Vector2(tile.x / 2, -tile.y / 2)])
			var shade := 0.93 if (gx + gy) % 2 == 0 else 0.86
			draw_colored_polygon(pts, Color(shade, shade * 0.92, shade * 0.97))

func _log(line: String) -> void:
	print("ASAHOME_POC ", line)
	var lines := label.text.split("\n")
	lines.append(line)
	if lines.size() > 12:
		lines = lines.slice(lines.size() - 12)
	label.text = "\n".join(lines)
