package io.github.tavantuan24.asalife.live2d

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLSurface
import android.view.Surface

/** One EGL context on its render thread. Window surfaces remain owned by their hosts. */
internal class Live2DEglContext {
    private var display = EGL14.EGL_NO_DISPLAY
    private var context = EGL14.EGL_NO_CONTEXT
    private var config: EGLConfig? = null
    private var currentSurface = EGL14.EGL_NO_SURFACE

    fun hasContext(): Boolean = context != EGL14.EGL_NO_CONTEXT

    fun start() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (display == EGL14.EGL_NO_DISPLAY) fail("eglGetDisplay")
        val version = IntArray(2)
        if (!EGL14.eglInitialize(display, version, 0, version, 1)) fail("eglInitialize")
        val attributes = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_STENCIL_SIZE, 0,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        if (!EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) || count[0] < 1) {
            fail("eglChooseConfig")
        }
        config = configs[0]
        val contextAttributes = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttributes, 0)
        if (!hasContext()) fail("eglCreateContext")
    }

    fun createWindow(surface: Surface): EGLSurface {
        val window = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
        if (window == EGL14.EGL_NO_SURFACE) fail("eglCreateWindowSurface")
        return window
    }

    fun createPbuffer(): EGLSurface {
        val attributes = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        val pbuffer = EGL14.eglCreatePbufferSurface(display, config, attributes, 0)
        if (pbuffer == EGL14.EGL_NO_SURFACE) fail("eglCreatePbufferSurface")
        return pbuffer
    }

    fun makeCurrent(surface: EGLSurface) {
        if (currentSurface == surface) return
        if (!EGL14.eglMakeCurrent(display, surface, surface, context)) fail("eglMakeCurrent")
        currentSurface = surface
    }

    fun swap(surface: EGLSurface) {
        if (!EGL14.eglSwapBuffers(display, surface)) fail("eglSwapBuffers")
    }

    fun destroySurface(surface: EGLSurface) {
        if (currentSurface == surface) unbind()
        EGL14.eglDestroySurface(display, surface)
    }

    fun release() {
        if (display == EGL14.EGL_NO_DISPLAY) return
        unbind()
        if (hasContext()) EGL14.eglDestroyContext(display, context)
        EGL14.eglTerminate(display)
        context = EGL14.EGL_NO_CONTEXT
        display = EGL14.EGL_NO_DISPLAY
    }

    private fun unbind() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        currentSurface = EGL14.EGL_NO_SURFACE
    }

    private fun fail(operation: String): Nothing = throw Live2DEglException(operation, EGL14.eglGetError())
}

internal class Live2DEglException(operation: String, val code: Int) :
    IllegalStateException("$operation 0x${Integer.toHexString(code)}")
