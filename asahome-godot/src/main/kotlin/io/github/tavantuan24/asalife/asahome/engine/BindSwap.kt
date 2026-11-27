package io.github.tavantuan24.asalife.asahome.engine

/**
 * Round E: rebinding binds the NEW connection first and unbinds the old one only after that bind
 * was accepted, so the host service never drops to zero bindings (which would destroy it and lose
 * its state) between the two calls. Callbacks from an old connection are ignored by generation.
 */
internal class BindSwap<C : Any>(
    private val make: (gen: Int) -> C,
    private val bind: (C) -> Boolean,
    private val unbind: (C) -> Unit,
) {
    var current: C? = null
        private set
    var gen = 0
        private set
    var swaps = 0
        private set

    /** First bind (or a bind after [release]). */
    fun bindFirst(): Boolean = rebind()

    /** Binds a fresh connection, then lets the old one go. On a refused bind the old one stays. */
    fun rebind(): Boolean {
        val g = gen + 1
        val c = make(g)
        val ok = runCatching { bind(c) }.getOrDefault(false)
        if (!ok) {
            runCatching { unbind(c) }   // Android wants an unbind even for a refused bind
            return false
        }
        val old = current
        current = c
        gen = g
        if (old != null) {
            swaps++
            runCatching { unbind(old) }
        }
        return true
    }

    fun isCurrent(g: Int): Boolean = g == gen && current != null

    fun release() {
        current?.let { runCatching { unbind(it) } }
        current = null
        gen++
    }
}
