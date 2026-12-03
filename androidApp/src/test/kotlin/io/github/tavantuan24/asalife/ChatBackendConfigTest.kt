package io.github.tavantuan24.asalife

import java.io.File
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test

class ChatBackendConfigTest {
    @Test
    fun debugChatBackendUrl_isHttp_andReleaseBlocksCleartext() {
        assertTrue(BuildConfig.CHAT_BACKEND_URL.startsWith("http://"))
        val manifest = repoFile("androidApp/src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android.permission.INTERNET"))
        assertTrue(manifest.contains("android:usesCleartextTraffic=\"false\""))
        val debugManifest = repoFile("androidApp/src/debug/AndroidManifest.xml").readText()
        assertTrue(debugManifest.contains("network_security_config"))
        val network = repoFile("androidApp/src/debug/res/xml/network_security_config.xml").readText()
        assertTrue(network.contains("<base-config cleartextTrafficPermitted=\"false\" />"))
        assertFalse(network.contains("<base-config cleartextTrafficPermitted=\"true\""))
        assertTrue(network.contains("<domain-config cleartextTrafficPermitted=\"true\">"))
        assertTrue(network.contains("10.0.2.2"))
        assertTrue(network.contains("13.237.70.220"))
        assertTrue(debugManifest.contains("android:usesCleartextTraffic=\"false\""))
        assertFalse(manifest.contains("10.0.2.2"))
    }

    private fun repoFile(relative: String): File {
        val candidates = listOf(File(relative), File("..", relative), File("../..", relative))
        return candidates.firstOrNull { it.isFile } ?: error("Missing $relative")
    }
}
