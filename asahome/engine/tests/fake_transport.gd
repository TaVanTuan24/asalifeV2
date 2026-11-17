## Stand-in for the Android plugin singleton in headless tests.
extends RefCounted

signal host_message(text: String)

var received: Array[String] = []

func sendToHost(text: String) -> void:
	received.append(text)

func push(text: String) -> void:
	host_message.emit(text)
