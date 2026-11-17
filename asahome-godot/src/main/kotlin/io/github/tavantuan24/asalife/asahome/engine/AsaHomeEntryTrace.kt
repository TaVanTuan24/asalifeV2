package io.github.tavantuan24.asalife.asahome.engine

import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.util.Log

/**
 * Entry profiling (vc19). A few logcat lines, tag [TAG], on the way into AsaHome, all on the
 * system-wide [SystemClock.elapsedRealtime] clock so the main process (tap) and the ":asahome"
 * process (engine) line up: `adb logcat -s AsaHomeEntry godot:I`. The engine adds its own
 * `ASAHOME_ENTRY` lines (tag godot, ms since engine start). Logs only; no behaviour depends on it.
 */
object AsaHomeEntryTrace {
    const val TAG = "AsaHomeEntry"
    const val EXTRA_TAP_ELAPSED = "asahome.entry.tapElapsed"

    @Volatile private var tapElapsed = 0L
    @Volatile private var marks = 0

    /** Engine process: remember the tap time carried in the launch intent (0 = unknown). */
    fun begin(tapElapsedRealtime: Long) {
        tapElapsed = tapElapsedRealtime
        marks = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            mark("process_start", Process.getStartElapsedRealtime())
        }
    }

    fun mark(what: String, at: Long = SystemClock.elapsedRealtime()) {
        if (marks >= MAX_MARKS) return
        marks++
        val sinceTap = if (tapElapsed > 0) "+${at - tapElapsed} ms since tap" else "(no tap time)"
        Log.i(TAG, "$what $sinceTap pid=${Process.myPid()}")
    }

    /** Cheap envelope type sniff for the first few messages (no full decode on the hot path). */
    fun typeOf(json: String): String? = TYPE.find(json)?.groupValues?.get(1)

    private const val MAX_MARKS = 16
    private val TYPE = Regex("\"type\"\\s*:\\s*\"([a-z_.]+)\"")
}
