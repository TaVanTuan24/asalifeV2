package io.github.tavantuan24.asalife.feature.onboarding

object WizardMotion {
    const val SLIDE_DURATION_MILLIS = 250

    fun durationMillis(reducedMotion: Boolean): Int = if (reducedMotion) 0 else SLIDE_DURATION_MILLIS

    /**
     * Horizontal enter offset as a sign of the full width.
     * Forward enters from the right. Back enters from the left.
     * Reduced motion does not slide.
     */
    fun enterSlideSign(forward: Boolean, reducedMotion: Boolean): Int = when {
        reducedMotion -> 0
        forward -> 1
        else -> -1
    }
}
