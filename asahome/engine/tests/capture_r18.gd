## Review round R (r18 previews): the r17 shots under the prefix r18_*.
extends "res://tests/capture_r17.gd"

func _initialize() -> void:
	super._initialize()
	prefix = "r18"
	out = "/tmp/r18"
