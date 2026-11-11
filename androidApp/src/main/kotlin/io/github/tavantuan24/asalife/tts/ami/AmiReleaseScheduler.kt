package io.github.tavantuan24.asalife.tts.ami

/**
 * When the Asa voice sessions (about 600 MB) are let go. Moving between
 * screens inside the app never releases them. Going to the background
 * releases them only after [graceMs], so a quick trip to another app or the
 * lock screen does not cost a reload; coming back cancels that. Memory
 * pressure from the system releases them at once (when idle).
 */
internal class AmiReleaseScheduler(
    private val graceMs: Long,
    private val post: (Runnable, Long) -> Unit,
    private val cancel: (Runnable) -> Unit,
    private val release: () -> Unit,
) {
    private val task = Runnable {
        pending = false
        release()
    }

    var pending = false
        private set

    fun onBackground() {
        if (pending) return
        pending = true
        post(task, graceMs)
    }

    fun onForeground() {
        if (!pending) return
        pending = false
        cancel(task)
    }

    fun onTrimMemory(level: Int) {
        if (!amiShouldReleaseOnTrim(level)) return
        onForeground()
        release()
    }
}

/** RUNNING_CRITICAL (15) while visible, or BACKGROUND (40) and above while in the background. */
internal fun amiShouldReleaseOnTrim(level: Int): Boolean = level == TRIM_RUNNING_CRITICAL || level >= TRIM_BACKGROUND

internal const val AMI_RELEASE_GRACE_MS = 60_000L
private const val TRIM_RUNNING_CRITICAL = 15
private const val TRIM_BACKGROUND = 40
