package io.github.tavantuan24.asalife.asahome.engine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BridgeEnvelopeTest {
    @Test
    fun roundTripsThroughWireForm() {
        val env = BridgeEnvelope("h-1", "host.ping", JsonObject(mapOf("nonce" to JsonPrimitive("abc"))), replyTo = "e-1")
        val decoded = assertIs<DecodeResult.Ok>(BridgeEnvelope.decode(env.encode())).envelope
        assertEquals(env, decoded)
    }

    @Test
    fun decodesTheExactJsonGodotProduces() {
        // Captured from: godot --headless --path asahome/engine (ASAHOME_BRIDGE_OUT line).
        val fromGodot = """{"id":"e-1","payload":{"engine":"godot","engineVersion":"4.7.2-stable (official)","platformBridge":false},"type":"engine.ready","v":1}"""
        val env = assertIs<DecodeResult.Ok>(BridgeEnvelope.decode(fromGodot)).envelope
        assertEquals("engine.ready", env.type)
        assertEquals("e-1", env.id)
    }

    @Test
    fun rejectsOtherVersionsAndGarbage() {
        assertEquals(DecodeResult.Rejected("unsupported_version"), BridgeEnvelope.decode("""{"v":2,"id":"a","type":"t"}"""))
        assertEquals(DecodeResult.Rejected("not_an_object"), BridgeEnvelope.decode("not json"))
        assertEquals(DecodeResult.Rejected("not_an_object"), BridgeEnvelope.decode("[1,2]"))
        assertEquals(DecodeResult.Rejected("missing_fields"), BridgeEnvelope.decode("""{"v":1,"type":"t"}"""))
        assertEquals(DecodeResult.Rejected("payload_not_object"), BridgeEnvelope.decode("""{"v":1,"id":"a","type":"t","payload":3}"""))
        assertEquals(DecodeResult.Rejected("too_large"), BridgeEnvelope.decode("x".repeat(BridgeEnvelope.MAX_WIRE_CHARS + 1)))
    }
}
