package io.github.tavantuan24.asalife.data.repository

internal actual fun workerWasInterrupted(): Boolean = Thread.currentThread().isInterrupted
