package io.github.tavantuan24.asalife.live2d

import com.live2d.sdk.cubism.framework.motion.IParameterProvider
import io.github.tavantuan24.asalife.tts.MouthShape
import io.github.tavantuan24.asalife.tts.SpeechMouth

/** Feeds [SpeechMouth] into Cubism's lip sync, smoothed per frame. Runs on the GL thread. */
class SpeechMouthProvider : IParameterProvider {
    private var value = 0f

    override fun update(): Boolean = update(0f)

    override fun update(deltaTimeSeconds: Float): Boolean {
        value = MouthShape.smooth(value, SpeechMouth.target(), deltaTimeSeconds)
        return true
    }

    override fun getParameter(): Float = value
}
