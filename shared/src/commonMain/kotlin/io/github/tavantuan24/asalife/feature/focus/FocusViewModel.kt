package io.github.tavantuan24.asalife.feature.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.tavantuan24.asalife.domain.focus.FocusPolicy
import io.github.tavantuan24.asalife.domain.focus.FocusSession
import io.github.tavantuan24.asalife.platform.NotificationConsent
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

enum class FocusAction { START, PAUSE, RESUME, CANCEL }

/** What the focus card draws. A null [session] means nothing is running or paused. */
data class FocusCardState(
    val session: FocusSession? = null,
    val remainingMillis: Long = FocusPolicy.DURATION_MILLIS,
)

class FocusViewModel(
    private val focus: FocusController,
    private val consent: NotificationConsent? = null,
) : ViewModel() {
    private val _state = MutableStateFlow(FocusCardState())
    val state: StateFlow<FocusCardState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            safely { focus.settle() }
            focus.observe().collectLatest { session ->
                if (session == null) {
                    _state.value = FocusCardState()
                    return@collectLatest
                }
                while (true) {
                    val remaining = FocusPolicy.remaining(session, focus.now())
                    _state.value = FocusCardState(session, remaining)
                    if (remaining == 0L) {
                        safely { focus.settle() }
                        break
                    }
                    if (!session.running) break
                    delay(remaining % 1_000L + 1L)
                }
            }
        }
    }

    fun onAction(action: FocusAction) {
        viewModelScope.launch {
            safely {
                when (action) {
                    FocusAction.START -> {
                        // Ask once where the system can prompt; the timer starts either way.
                        consent?.takeIf { !it.granted() && it.canPrompt() }?.request { }
                        focus.start()
                    }
                    FocusAction.PAUSE -> focus.pause()
                    FocusAction.RESUME -> focus.resume()
                    FocusAction.CANCEL -> focus.cancel()
                }
            }
        }
    }

    // A failed write leaves the stored session as it was; the card keeps showing that.
    private suspend fun safely(block: suspend () -> Unit) {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
        }
    }
}
