package io.github.tavantuan24.asalife.data.local

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

internal suspend fun <T> AsaLifeDatabase.inImmediate(block: suspend () -> T): T =
    useWriterConnection { connection ->
        connection.immediateTransaction {
            block()
        }
    }

internal fun Throwable.isUniqueConstraint(): Boolean {
    var current: Throwable? = this
    while (current != null) {
        val message = current.message.orEmpty()
        if (message.contains("UNIQUE constraint failed", ignoreCase = true)) {
            return true
        }
        current = current.cause
    }
    return false
}

@OptIn(ExperimentalUuidApi::class)
internal fun String.isCanonicalUuid(): Boolean =
    try {
        val parsed = Uuid.parse(this)
        parsed.toString().equals(this, ignoreCase = true)
    } catch (_: IllegalArgumentException) {
        false
    }

internal fun Long.canCredit(amount: Long): Boolean =
    amount > 0 && this <= Long.MAX_VALUE - amount
