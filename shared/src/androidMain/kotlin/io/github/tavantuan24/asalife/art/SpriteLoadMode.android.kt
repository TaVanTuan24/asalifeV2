package io.github.tavantuan24.asalife.art

/** Set by the Gradle test tasks. Production leaves the property unset. */
internal actual fun spriteLoadsBlockForTests(): Boolean =
    System.getProperty("asalife.sprites.blockLoads") == "true"
