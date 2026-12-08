package io.github.tavantuan24.asalife.live2d

import com.live2d.sdk.cubism.framework.id.CubismId
import com.live2d.sdk.cubism.framework.model.CubismModel
import com.live2d.sdk.cubism.framework.motion.ACubismUpdater
import com.live2d.sdk.cubism.framework.motion.CubismUpdateOrder
import io.github.tavantuan24.asalife.tts.MouthShape
import io.github.tavantuan24.asalife.tts.SpeechMouth

/**
 * While Asa speaks, her voice owns the mouth: it overrides what the motion and the expression set (exp_happy
 * and exp_surprised open it), then hands the mouth back when she stops. Runs on the GL thread after expressions.
 */
class SpeechMouthUpdater(
    private val ids: List<CubismId>,
    /** ParamMouthOpenY at full loudness: 1 for Hiyori, [MouthShape.ASA_MAX_OPEN] for Asa. */
    private val maxOpen: Float,
) : ACubismUpdater(CubismUpdateOrder.LIP_SYNC) {
    private var level = 0f
    private var weight = 0f

    override fun onLateUpdate(model: CubismModel?, deltaTimeSeconds: Float) {
        if (model == null) return
        val target = SpeechMouth.target()
        level = MouthShape.smooth(level, target ?: 0f, deltaTimeSeconds)
        weight = MouthShape.handover(weight, target != null, deltaTimeSeconds)
        if (weight < 0.001f) return
        for (id in ids) model.setParameterValue(id, level * maxOpen, weight)
    }
}
