package io.github.tavantuan24.asalife.asahome.engine

import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.SignalInfo
import org.godotengine.godot.plugin.UsedByGodot

/**
 * Godot singleton "AsaHomeBridge". GDScript calls [sendToHost]; Kotlin calls
 * [postToEngine], which emits the "host_message" signal on the render thread.
 * Registered as a host plugin by [AsaHomeEngineActivity], not via manifest metadata.
 */
class AsaHomeBridgePlugin(
    godot: Godot,
    private val onEngineMessage: (String) -> Unit,
) : GodotPlugin(godot) {
    override fun getPluginName(): String = NAME

    override fun getPluginSignals(): Set<SignalInfo> = setOf(HOST_MESSAGE)

    @UsedByGodot
    fun sendToHost(json: String) {
        onEngineMessage(json)
    }

    fun postToEngine(json: String) {
        emitSignal(HOST_MESSAGE.name, json)
    }

    companion object {
        const val NAME = "AsaHomeBridge"
        val HOST_MESSAGE = SignalInfo("host_message", String::class.java)
    }
}
