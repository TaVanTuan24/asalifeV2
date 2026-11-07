package io.github.tavantuan24.asalife.overlay

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import io.github.tavantuan24.asalife.alarm.AlarmEventReceiver
import io.github.tavantuan24.asalife.fixtures.TestAsaLifeApplication
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = TestAsaLifeApplication::class)
class FloatingAsaManifestTest {
    @Test
    fun manifest_declaresSpecialUseOverlay_andNoAccessibilityService() {
        val context = ApplicationProvider.getApplicationContext<TestAsaLifeApplication>()
        val manager = context.packageManager
        val permissions = manager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions
            ?.toSet()
            .orEmpty()
        assertTrue(permissions.contains("android.permission.SYSTEM_ALERT_WINDOW"))
        assertTrue(permissions.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE"))
        assertFalse(permissions.contains("android.permission.BIND_ACCESSIBILITY_SERVICE"))
        val service = manager.getServiceInfo(
            ComponentName(context, FloatingAsaService::class.java),
            PackageManager.GET_META_DATA,
        )
        assertFalse(service.exported)
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, service.foregroundServiceType)
        if (Build.VERSION.SDK_INT >= 31) {
            val subtype = specialUseSubtype(manager, context)
            assertTrue(subtype.isNotBlank())
        }
        val accessibility = manager.queryIntentServices(
            Intent("android.accessibilityservice.AccessibilityService"),
            PackageManager.MATCH_ALL,
        )
        assertTrue(accessibility.none { it.serviceInfo?.packageName == context.packageName })
        val declared = manager.getPackageInfo(context.packageName, PackageManager.GET_SERVICES).services.orEmpty()
        assertTrue(declared.none { it.permission == "android.permission.BIND_ACCESSIBILITY_SERVICE" })
        assertTrue(manifestServices().none { it == "android.permission.BIND_ACCESSIBILITY_SERVICE" })
        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        ).forEach { action ->
            val receivers = manager.queryBroadcastReceivers(Intent(action), PackageManager.MATCH_ALL)
                .filter { it.activityInfo.packageName == context.packageName }
                .map { it.activityInfo.name }
                .sorted()
            val expected = if (action == Intent.ACTION_BOOT_COMPLETED) {
                listOf(
                    "androidx.work.impl.background.systemalarm.RescheduleReceiver",
                    AlarmEventReceiver::class.java.name,
                ).sorted()
            } else {
                listOf(AlarmEventReceiver::class.java.name)
            }
            assertEquals(expected, receivers)
        }
    }

    private fun specialUseSubtype(manager: PackageManager, context: TestAsaLifeApplication): String {
        val fromPackageManager = runCatching {
            manager.getProperty(
                "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE",
                ComponentName(context, FloatingAsaService::class.java),
            ).string
        }.getOrNull()
        if (!fromPackageManager.isNullOrBlank()) return fromPackageManager
        val manifest = manifestFile()
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifest)
        val properties = document.getElementsByTagName("property")
        for (index in 0 until properties.length) {
            val node = properties.item(index)
            val name = node.attributes?.getNamedItem("android:name")?.nodeValue
            if (name == "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE") {
                return node.attributes?.getNamedItem("android:value")?.nodeValue.orEmpty()
            }
        }
        return ""
    }

    private fun manifestServices(): List<String?> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifestFile())
        val services = document.getElementsByTagName("service")
        return List(services.length) { index ->
            services.item(index).attributes?.getNamedItem("android:permission")?.nodeValue
        }
    }

    private fun manifestFile(): File {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("androidApp/src/main/AndroidManifest.xml"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("AndroidManifest.xml was not found from ${File(".").absolutePath}")
    }
}
