## Round S verify (r19 previews): the r18 shots under the prefix r19_*.
extends "res://tests/capture_r18.gd"

func _initialize() -> void:
	super._initialize()
	prefix = "r19"
	out = "/tmp/r19"
