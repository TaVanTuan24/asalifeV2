## Round G: a fake transport that reports the platform outbox (AsaHomeBridgePlugin.outboxSize).
extends "res://tests/fake_transport.gd"

var queued := 0

func outboxSize() -> int:
	return queued
