package io.github.tavantuan24.asalife.art

internal actual fun spriteLoadsBlockForTests(): Boolean {
    val classpath = System.getProperty("java.class.path").orEmpty()
    return classpath.contains("robolectric")
}
