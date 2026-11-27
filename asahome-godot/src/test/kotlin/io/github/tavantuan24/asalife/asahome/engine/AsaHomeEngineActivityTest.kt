package io.github.tavantuan24.asalife.asahome.engine

import android.content.ComponentName
import android.content.ComponentCallbacks2
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.godotengine.godot.GodotLib
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/** The Godot native library cannot load on the JVM: its static initializer is skipped (native calls are no-ops). */
@Implements(GodotLib::class)
class ShadowGodotLib {
    companion object {
        @JvmStatic
        @Implementation
        fun __staticInitializer__() = Unit
    }
}

/** GodotPlugin's static initializer reflects over GL classes that android-all does not ship. */
@Implements(org.godotengine.godot.plugin.GodotPlugin::class)
class ShadowGodotPlugin {
    companion object {
        @JvmStatic
        @Implementation
        fun __staticInitializer__() = Unit
    }
}

/** Review round 3: basic AsaHomeEngineActivity lifecycle (bind, register, queue, unbind, no rebind after destroy). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [ShadowGodotLib::class, ShadowGodotPlugin::class], instrumentedPackages = ["org.godotengine.godot"])
class AsaHomeEngineActivityTest {
    @Test
    fun create_bindsAndRegisters_lifecycleIsSafe_destroyUnbindsAndStopsRebinds() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val host = FlakyBinder(okCalls = 100)
        val component = ComponentName(app, AsaHomeHostService::class.java)
        shadowOf(app).setComponentNameAndServiceForBindService(component, host)
        val controller = Robolectric.buildActivity(AsaHomeEngineActivity::class.java).create()
        shadowOf(Looper.getMainLooper()).idle()
        val bound = shadowOf(app).boundServiceConnections
        assertEquals(1, bound.size, "binds the host service in onCreate")
        assertEquals(1, host.registers, "registers its reply messenger once connected")
        controller.start().resume()
        controller.get().onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW)
        controller.pause().stop()
        // the binding dies: a rebind is scheduled with backoff
        bound.single().onBindingDied(component)
        controller.destroy()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(60))
        assertTrue(shadowOf(app).unboundServiceConnections.isNotEmpty(), "unbinds on destroy")
        assertEquals(1, host.registers, "no rebind or register after destroy")
    }
}
